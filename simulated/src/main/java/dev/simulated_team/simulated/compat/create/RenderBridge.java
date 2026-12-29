package dev.simulated_team.simulated.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

public final class RenderBridge {
    private static final ThreadLocal<Boolean> DISCOVERING_LAYERS =
            ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<RenderType> ACTIVE_LAYER = new ThreadLocal<>();
    // Reused layer-discovery sets (render thread; nested submits borrow another).
    private static final ThreadLocal<ArrayDeque<LinkedHashSet<RenderType>>> LAYER_SET_POOL =
            ThreadLocal.withInitial(ArrayDeque::new);

    // Discovered layers per renderer+block-entity type+block state (+ an optional
    // renderer-supplied discriminator for state the block state does not capture).
    // Render thread only. Discovery runs the legacy renderer once into a discarding
    // buffer and every replay runs it again, so caching the layer set halves the
    // legacy render work. Empty sets are never cached (a renderer that draws
    // nothing today may draw tomorrow), and a replay that requests a layer outside
    // the cached set invalidates the entry so the next submit re-discovers.
    private static final Map<LayerCacheKey, List<RenderType>> LAYER_CACHE = new HashMap<>();
    private static final int LAYER_CACHE_MAX = 8192;

    public record LayerCacheKey(Object owner, BlockEntityType<?> type, BlockState state, Object discriminator) {
    }

    private static final VertexConsumer DISCARDING_CONSUMER = new VertexConsumer() {
        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int red, final int green, final int blue, final int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int color) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(final float lineWidth) {
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }
    };

    private RenderBridge() {
    }

    public static boolean isDiscoveringLayers() {
        return DISCOVERING_LAYERS.get();
    }

    public static boolean isReplayingLayer() {
        return ACTIVE_LAYER.get() != null;
    }

    public static boolean isReplayingLayer(final RenderType layer) {
        return ACTIVE_LAYER.get() == layer;
    }

    public static void submit(final PoseStack poseStack, final SubmitNodeCollector queue, final BiConsumer<PoseStack, MultiBufferSource> renderer) {
        submit(poseStack, queue, renderer, null);
    }

    public static void submit(final PoseStack poseStack, final SubmitNodeCollector queue, final BiConsumer<PoseStack, MultiBufferSource> renderer, final LayerCacheKey cacheKey) {
        if (cacheKey != null) {
            final List<RenderType> cached = LAYER_CACHE.get(cacheKey);
            if (cached != null) {
                submitLayers(poseStack, queue, renderer, cached, cacheKey);
                return;
            }
        }
        final ArrayDeque<LinkedHashSet<RenderType>> pool = LAYER_SET_POOL.get();
        LinkedHashSet<RenderType> layers = pool.poll();
        if (layers == null) {
            layers = new LinkedHashSet<>();
        }
        final LinkedHashSet<RenderType> usedLayers = layers;
        DISCOVERING_LAYERS.set(true);
        try {
            renderer.accept(new PoseStack(), layer -> {
                usedLayers.add(layer);
                return DISCARDING_CONSUMER;
            });
        } catch (RuntimeException | Error e) {
            usedLayers.clear();
            pool.offer(usedLayers);
            throw e;
        } finally {
            DISCOVERING_LAYERS.remove();
        }
        layers = usedLayers;

        if (cacheKey != null && !layers.isEmpty()) {
            if (LAYER_CACHE.size() >= LAYER_CACHE_MAX) {
                LAYER_CACHE.clear();
            }
            final List<RenderType> discovered = List.copyOf(layers);
            LAYER_CACHE.put(cacheKey, discovered);
            try {
                submitLayers(poseStack, queue, renderer, discovered, cacheKey);
            } finally {
                layers.clear();
                pool.offer(layers);
            }
            return;
        }

        try {
            submitLayers(poseStack, queue, renderer, layers, null);
        } finally {
            layers.clear();
            pool.offer(layers);
        }
    }

    private static void submitLayers(final PoseStack poseStack, final SubmitNodeCollector queue, final BiConsumer<PoseStack, MultiBufferSource> renderer, final Collection<RenderType> layers, final LayerCacheKey cacheKey) {
        for (final RenderType layer : layers) {
            queue.submitCustomGeometry(poseStack, layer, (pose, consumer) -> {
                final PoseStack legacyPose = new PoseStack();
                // Preserve the submitted normal matrix as well as the position matrix.
                // Rebuilding it from the position matrix folds Ponder's large uniform
                // GUI scale into the normals, making legacy geometry render too dark.
                legacyPose.last().set(pose);
                final RenderType previousLayer = ACTIVE_LAYER.get();
                ACTIVE_LAYER.set(layer);
                try {
                    renderer.accept(legacyPose, requestedLayer -> {
                        if (cacheKey != null && !layers.contains(requestedLayer)) {
                            // The renderer asked for a layer discovery did not see
                            // (state changed since): drop the stale entry so the
                            // next submit re-discovers the full set.
                            LAYER_CACHE.remove(cacheKey, layers);
                        }
                        return layer.equals(requestedLayer) ? consumer : DISCARDING_CONSUMER;
                    });
                } finally {
                    if (previousLayer != null) {
                        ACTIVE_LAYER.set(previousLayer);
                    } else {
                        ACTIVE_LAYER.remove();
                    }
                }
            });
        }
    }
}
