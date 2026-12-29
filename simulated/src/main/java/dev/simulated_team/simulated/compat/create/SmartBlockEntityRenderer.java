package dev.simulated_team.simulated.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry;
import dev.ryanhcode.sable.mixinterface.sublevel_render.SubLevelBlockEntityRenderExtension;
import dev.ryanhcode.sable.platform.SableLoaderPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class SmartBlockEntityRenderer<T extends net.minecraft.world.level.block.entity.BlockEntity>
        implements BlockEntityRenderer<T, SmartBlockEntityRenderer.RenderState<T>> {
    private final com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer<com.zurrtum.create.foundation.blockEntity.SmartBlockEntity,
            com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer.SmartRenderState> createRenderer;
    private static final boolean SODIUM_IMMEDIATE_PASS = SableLoaderPlatform.INSTANCE.isModLoaded("sodium");
    private boolean renderingInSubLevel;

    public SmartBlockEntityRenderer(final BlockEntityRendererProvider.Context context) {
        createRenderer = new com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer<>(context);
    }

    @Override
    public RenderState<T> createRenderState() {
        return new RenderState<>();
    }

    @Override
    public void extractRenderState(final T blockEntity, final RenderState<T> state, final float partialTicks, final Vec3 cameraPos,
                                   @Nullable final ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(blockEntity, state, crumblingOverlay);
        if (blockEntity instanceof final com.zurrtum.create.foundation.blockEntity.SmartBlockEntity smartBlockEntity) {
            createRenderer.extractRenderState(smartBlockEntity, state.createState, partialTicks, cameraPos, crumblingOverlay);
        }
        state.blockEntity = blockEntity;
        state.partialTicks = partialTicks;
        // Flywheel's world visuals do not carry Sable's moving plot transform.
        // Sodium already draws the registered parts in its own immediate pass.
        state.usePlotTransform = !SODIUM_IMMEDIATE_PASS && blockEntity.hasLevel()
                && blockEntity.getLevel() == Minecraft.getInstance().level
                && Sable.HELPER.getContaining(blockEntity) != null;
    }

    @Override
    public void submit(final RenderState<T> state, final PoseStack poseStack, final SubmitNodeCollector queue, final CameraRenderState cameraState) {
        if (state.blockEntity instanceof com.zurrtum.create.foundation.blockEntity.SmartBlockEntity) {
            createRenderer.submit(state.createState, poseStack, queue, cameraState);
        }
        if (state.blockEntity == null || state.blockEntity.isRemoved() || shouldSkipLegacyRender(state.blockEntity)) {
            return;
        }

        // With Sodium, Sable's immediate pass already draws plot block entities
        // registered with it (see SimulatedClient.registerSableImmediateRenderers).
        // Running the legacy bridge here as well rendered rope connectors, winches
        // and kinetica twice per frame. Standalone kinetics queued through the
        // normal dispatcher are the exception: the immediate pass skips those.
        if (SODIUM_IMMEDIATE_PASS
                && state.blockEntity.hasLevel()
                && state.blockEntity.getLevel() == Minecraft.getInstance().level
                && Sable.HELPER.getContaining(state.blockEntity) != null
                && SubLevelBlockEntityRenderRegistry.hasRenderer(state.blockEntity.getType())
                && !sable$hasQueuedKinetic(state.blockEntity)) {
            return;
        }

        // Use the same context for both layer discovery and deferred replay:
        // otherwise the Flywheel guard can hide every layer on the first pass.
        RenderBridge.submit(poseStack, queue, (legacyPose, buffers) -> {
            if (state.usePlotTransform) {
                renderExplicitlyInSubLevel(state.blockEntity, state.partialTicks, legacyPose,
                        buffers, state.lightCoords, OverlayTexture.NO_OVERLAY);
            } else {
                renderSafe(state.blockEntity, state.partialTicks, legacyPose,
                        buffers, state.lightCoords, OverlayTexture.NO_OVERLAY);
            }
        }, new RenderBridge.LayerCacheKey(this, state.blockEntity.getType(),
                state.blockEntity.getLevel() != null ? state.blockEntity.getBlockState() : null,
                layerCacheDiscriminator(state.blockEntity, state.partialTicks)));
    }

    /**
     * Extra key part for the RenderBridge layer cache, for renderers whose layer
     * set depends on block-entity state the block state does not capture
     * (shader-pack mode, signal strength, ...). Null when the block state is enough.
     */
    protected Object layerCacheDiscriminator(final T blockEntity, final float partialTicks) {
        return null;
    }

    protected boolean shouldSkipLegacyRender(final T blockEntity) {
        return false;
    }

    private static boolean sable$hasQueuedKinetic(final net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        return Minecraft.getInstance().levelRenderer instanceof final SubLevelBlockEntityRenderExtension extension
                && extension.sable$hasQueuedKinetic(blockEntity);
    }

    protected void renderSafe(final T blockEntity, final float partialTicks, final PoseStack poseStack,
                              final MultiBufferSource bufferSource, final int light, final int overlay) {
    }

    /**
     * Render moving geometry with the plot transform, either from the vanilla
     * submit queue or from Sable's opt-in Sodium immediate renderer.
     */
    public final void renderExplicitlyInSubLevel(final T blockEntity, final float partialTicks, final PoseStack poseStack,
                                                 final MultiBufferSource bufferSource, final int light, final int overlay) {
        final boolean previous = renderingInSubLevel;
        renderingInSubLevel = true;
        try {
            renderSafe(blockEntity, partialTicks, poseStack, bufferSource, light, overlay);
        } finally {
            renderingInSubLevel = previous;
        }
    }

    protected final boolean isRenderingInSubLevel() {
        return renderingInSubLevel;
    }

    public boolean shouldRenderOffScreen(final T blockEntity) {
        return shouldRenderOffScreen();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public static class RenderState<T extends net.minecraft.world.level.block.entity.BlockEntity> extends BlockEntityRenderState {
        private final com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer.SmartRenderState createState =
                new com.zurrtum.create.client.foundation.blockEntity.renderer.SmartBlockEntityRenderer.SmartRenderState();
        private T blockEntity;
        private float partialTicks;
        private boolean usePlotTransform;
    }
}
