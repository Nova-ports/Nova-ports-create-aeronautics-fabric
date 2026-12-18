package dev.ryanhcode.sable.mixinterface.sublevel_render;

import dev.ryanhcode.sable.sublevel.render.SubLevelCogwheelRenderPolicy;
import dev.ryanhcode.sable.sublevel.render.SubLevelRenderVisibility;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public interface SubLevelBlockEntityRenderExtension {

    default void sable$extractSubLevelBlockEntities(
            Camera camera, float partialTick, LevelRenderState levelRenderState
    ) {
        this.sable$extractSubLevelBlockEntities(camera, partialTick, levelRenderState, null);
    }

    void sable$extractSubLevelBlockEntities(
            Camera camera,
            float partialTick,
            LevelRenderState levelRenderState,
            @Nullable SubLevelRenderVisibility visibility
    );

    /** True only when this view queued this exact standalone kinetic block entity. */
    boolean sable$hasQueuedKinetic(BlockEntity blockEntity);

    /** Compatibility with the original cogwheel-only query. */
    default boolean sable$hasQueuedCogwheel(BlockEntity blockEntity) {
        return blockEntity != null && SubLevelCogwheelRenderPolicy.isPlainCogwheel(blockEntity.getBlockState())
                && this.sable$hasQueuedKinetic(blockEntity);
    }
}
