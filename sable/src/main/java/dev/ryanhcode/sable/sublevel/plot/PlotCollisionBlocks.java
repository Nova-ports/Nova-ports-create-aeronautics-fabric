package dev.ryanhcode.sable.sublevel.plot;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * Geometry of a single physical plot. Probing past its geometry (including from
 * a block's collision-shape implementation) must not load a world/neighbor plot chunk.
 * This view has no mutable last-chunk cache shared by entity tick workers.
 */
record PlotCollisionBlocks(LevelPlot plot) implements BlockGetter {
    @Override
    public BlockState getBlockState(final BlockPos pos) {
        final LevelChunk chunk = this.plot.loadedChunkAt(pos);
        return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(final BlockPos pos) {
        final LevelChunk chunk = this.plot.loadedChunkAt(pos);
        return chunk == null ? Fluids.EMPTY.defaultFluidState() : chunk.getFluidState(pos);
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(final BlockPos pos) {
        final LevelChunk chunk = this.plot.loadedChunkAt(pos);
        if (chunk == null || chunk.isOutsideBuildHeight(pos)) return null;
        // Match Level.getBlockEntity: do not access or create live block entities on server workers.
        if (chunk.getLevel() instanceof ServerLevel server && !server.getServer().isSameThread()) return null;
        return chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE);
    }

    @Override
    public int getHeight() {
        return this.plot.getSubLevel().getLevel().getHeight();
    }

    @Override
    public int getMinY() {
        return this.plot.getSubLevel().getLevel().getMinY();
    }
}
