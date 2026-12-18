package dev.ryanhcode.sable.mixin.sublevel_render;

import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder;
import dev.ryanhcode.sable.sublevel.render.SubLevelCogwheelRenderPolicy;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerCogwheelMixin {
    // The first state load after fluid tessellation is getRenderShape(). At this point
    // the real block entity, occlusion and fluid have already been handled. Change
    // only the terrain state shared by vanilla and Fabric's subsequent model hooks.
    @ModifyVariable(method = "compile", ordinal = 0, at = @At(value = "LOAD", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V")))
    private BlockState sable$selectPlotTerrainModel(
            final BlockState state,
            @Local(argsOnly = true) final RenderSectionRegion region,
            @Local(argsOnly = true) final SectionPos section,
            @Local(ordinal = 2) final BlockPos blockPos
    ) {
        if (!SubLevelCogwheelRenderPolicy.isStandaloneKinetic(state) || state.getRenderShape() != RenderShape.MODEL) {
            return state;
        }
        final SubLevelContainer container = ((SubLevelContainerHolder) region).sable$getPlotContainer();
        if (container == null || container.getPlot(section.x(), section.z()) == null) return state;
        return SubLevelCogwheelRenderPolicy.terrainState(state, region.getBlockEntity(blockPos));
    }
}
