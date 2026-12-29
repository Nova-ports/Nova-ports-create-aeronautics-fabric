package dev.simulated_team.simulated.mixin.sable_render;

import com.zurrtum.create.AllBlocks;
import com.zurrtum.create.client.flywheel.api.visualization.BlockEntityVisualizer;
import com.zurrtum.create.client.flywheel.lib.visualization.VisualizationHelper;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VisualizationHelper.class, remap = false)
public abstract class LargeCogwheelVisualizationMixin {
    @Inject(method = "getVisualizer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lcom/zurrtum/create/client/flywheel/api/visualization/BlockEntityVisualizer;",
            at = @At("HEAD"), cancellable = true)
    private static void simulated$useBufferedPlotModels(
            final BlockEntity blockEntity,
            final CallbackInfoReturnable<BlockEntityVisualizer<?>> cir
    ) {
        if (!(blockEntity.getLevel() instanceof ClientLevel)) return;
        if (blockEntity.getBlockState().is(AllBlocks.LARGE_COGWHEEL)) {
            // Create Fly 6.0.9-4's LargeCogVisual can be invisible while still
            // suppressing its working block-entity renderer. Opt out of both
            // instancing and suppression for this one block in the client world.
            cir.setReturnValue(null);
            return;
        }

        // Flywheel's world instances cannot follow a plot. Let Sable submit the
        // complete vanilla chest model (including its animated lid and latch)
        // and the small cog through the transformed block entity pass.
        if ((blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity
                || blockEntity.getBlockState().is(AllBlocks.COGWHEEL))
                && simulated$isInPlot(blockEntity)) {
            cir.setReturnValue(null);
        }
    }

    // Creation-time guard: Flywheel adds visuals when the chunk loads, which can
    // happen before the sub-level is registered client-side, so getContaining()
    // alone misses plot chests and a static Flywheel copy (its lid never updates
    // at plot coordinates) ends up drawn next to the animated vanilla chest.
    // The plot-grid bounds check is pure math and works before registration.
    @Inject(method = "tryAddBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void simulated$blockPlotVisuals(final BlockEntity blockEntity,
            final CallbackInfoReturnable<Boolean> cir) {
        if (blockEntity.getLevel() instanceof ClientLevel
                && (blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity
                || blockEntity.getBlockState().is(AllBlocks.COGWHEEL))
                && simulated$isInPlot(blockEntity)) {
            cir.setReturnValue(false);
        }
    }

    private static boolean simulated$isInPlot(final BlockEntity blockEntity) {
        if (Sable.HELPER.getContaining(blockEntity) != null) {
            return true;
        }
        final SubLevelContainer container = SubLevelContainer.getContainer((ClientLevel) blockEntity.getLevel());
        return container != null && container.inBounds(blockEntity.getBlockPos());
    }
}
