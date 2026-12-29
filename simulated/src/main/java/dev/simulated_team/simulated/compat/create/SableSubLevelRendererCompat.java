package dev.simulated_team.simulated.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Registers explicitly selected legacy block-entity renderers with Sable
 * without creating a compile-time dependency on Sable's newer client API.
 */
public final class SableSubLevelRendererCompat {
    private SableSubLevelRendererCompat() {
    }

    public static void registerLegacyRenderers(final Logger logger, final BlockEntityType<?>... blockEntityTypes) {
        try {
            final Class<?> registry = Class.forName("dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry");
            final Class<?> rendererType = Class.forName("dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry$Renderer");
            final Method register = registry.getMethod("register", BlockEntityType.class, rendererType);

            for (final BlockEntityType<?> blockEntityType : blockEntityTypes) {
                registerLegacyRenderer(register, rendererType, blockEntityType);
            }
        } catch (final ReflectiveOperationException e) {
            logger.debug("Sable immediate block-entity renderer hook is unavailable", e);
        }
    }

    private static void registerLegacyRenderer(final Method register, final Class<?> rendererType,
                                               final BlockEntityType<?> blockEntityType)
            throws ReflectiveOperationException {
        final Object proxy = Proxy.newProxyInstance(
                SableSubLevelRendererCompat.class.getClassLoader(),
                new Class<?>[]{rendererType},
                (ignoredProxy, method, args) -> {
                    if ("render".equals(method.getName()) && args != null && args.length == 6) {
                        renderRegisteredLegacyRenderer(
                                (BlockEntity) args[0],
                                (float) args[1],
                                (PoseStack) args[2],
                                (MultiBufferSource) args[3],
                                (int) args[4],
                                (int) args[5]
                        );
                    }
                    return null;
                }
        );
        register.invoke(null, blockEntityType, proxy);
    }

    // Render thread only (invoked from Sable's immediate render pass). The
    // dispatcher instance changes on resource reload, which invalidates the cache.
    private static Object cachedDispatcher;
    private static final Map<BlockEntityType<?>, Object> RENDERER_CACHE = new IdentityHashMap<>();

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void renderRegisteredLegacyRenderer(final BlockEntity blockEntity, final float partialTick,
                                                       final PoseStack poseStack, final MultiBufferSource bufferSource,
                                                       final int light, final int overlay) {
        final Object dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        if (dispatcher != cachedDispatcher) {
            cachedDispatcher = dispatcher;
            RENDERER_CACHE.clear();
        }
        Object registeredRenderer = RENDERER_CACHE.get(blockEntity.getType());
        if (registeredRenderer == null && !RENDERER_CACHE.containsKey(blockEntity.getType())) {
            registeredRenderer = ((net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher) dispatcher)
                    .getRenderer(blockEntity);
            RENDERER_CACHE.put(blockEntity.getType(), registeredRenderer);
        }
        if (registeredRenderer instanceof final SmartBlockEntityRenderer<?> renderer) {
            ((SmartBlockEntityRenderer) renderer).renderExplicitlyInSubLevel(
                    blockEntity, partialTick, poseStack, bufferSource, light, overlay);
        }
    }
}
