package dev.eriksonn.aeronautics.gametest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LevelExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@SuppressWarnings("UnstableApiUsage")
public final class PlotCollisionGameTests {
    private static ServerSubLevel assemble(GameTestHelper helper, BlockPos relative, BlockState state) {
        final BlockPos world = helper.absolutePos(relative);
        helper.setBlock(relative, state);
        return SubLevelAssemblyHelper.assembleBlocks(helper.getLevel(), world, List.of(world), new BoundingBox3i(world, world));
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void collisionReadsOnlyItsOwnResidentGeometry(final GameTestHelper helper) {
        final var own = assemble(helper, new BlockPos(2, 3, 2), Blocks.CHEST.defaultBlockState());
        final var other = assemble(helper, new BlockPos(5, 3, 2), Blocks.STONE.defaultBlockState());
        final LevelPlot plot = own.getPlot();
        final BlockGetter view = plot.collisionBlocks();
        final BlockPos chest = plot.getCenterBlock();
        final BlockPos stone = other.getPlot().getCenterBlock();
        final var level = helper.getLevel();
        try {
            helper.assertTrue(view.getBlockState(chest).is(Blocks.CHEST) && view.getBlockEntity(chest) instanceof ChestBlockEntity,
                    Component.literal("Lost loaded block or block entity"));
            helper.assertTrue(other.getPlot().collisionBlocks().getBlockState(stone).is(Blocks.STONE)
                    && view.getBlockState(stone).isAir(), Component.literal("Another plot leaked into the collision shape"));
            final BlockPos neighbor = chest.east(16);
            final ChunkPos neighborChunk = ChunkPos.containing(neighbor);
            if (plot.getChunk(plot.toLocal(neighborChunk)) == null) plot.newEmptyChunk(neighborChunk);
            level.setBlockAndUpdate(neighbor, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
            helper.assertTrue(view.getBlockState(neighbor).is(Blocks.OAK_SLAB) && view.getFluidState(neighbor).is(FluidTags.WATER),
                    Component.literal("Lost block or fluid in another resident chunk of the same plot"));
            final BlockPos absent = plot.getChunkMin().getMiddleBlockPosition(chest.getY());
            final ChunkPos local = plot.toLocal(ChunkPos.containing(absent));
            helper.assertTrue(plot.getChunkHolder(local) == null, Component.literal("Fixture is not a hole in the plot"));
            final int count = plot.getLoadedChunks().size();
            helper.assertTrue(view.getBlockState(absent).isAir() && view.getFluidState(absent).isEmpty()
                    && view.getBlockEntity(absent) == null && plot.getChunkHolder(local) == null
                    && plot.getLoadedChunks().size() == count, Component.literal("A collision probe populated a plot hole"));
            helper.assertTrue(view.getBlockState(chest.atY(view.getMinY() - 1)).isAir()
                    && view.getBlockState(chest.atY(view.getMaxY() + 1)).isAir(), Component.literal("Invalid build height"));
        } finally {
            own.markRemoved();
            other.markRemoved();
        }
        helper.assertTrue(view.getBlockState(chest).isAir(), Component.literal("Removed plot still supplied collision geometry"));
        helper.succeed();
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void collisionScratchIsPrivateToEachTickThread(final GameTestHelper helper) {
        final var own = assemble(helper, new BlockPos(3, 3, 3), Blocks.CHEST.defaultBlockState());
        final var plot = own.getPlot();
        final var view = plot.collisionBlocks();
        final var chest = plot.getCenterBlock();
        final var miss = plot.getChunkMin().getMiddleBlockPosition(chest.getY());
        final LevelExtension level = (LevelExtension) helper.getLevel();
        final var serverScratch = level.sable$getJOMLSink();
        helper.assertTrue(serverScratch == level.sable$getJOMLSink(), Component.literal("Scratch not reused on server thread"));
        final var read = new CompletableFuture<Boolean>();
        Thread.ofPlatform().daemon().name("plot-collision-read-test").start(() -> {
            try {
                final var workerScratch = level.sable$getJOMLSink();
                read.complete(workerScratch != serverScratch && workerScratch == level.sable$getJOMLSink()
                        && view.getBlockState(chest).is(Blocks.CHEST) && view.getBlockEntity(chest) == null
                        && view.getBlockState(miss).isAir());
            } catch (Throwable t) {
                read.completeExceptionally(t);
            }
        });
        // Do not block the server's event loop waiting for the worker.
        helper.succeedWhen(() -> {
            helper.assertTrue(read.isDone(), Component.literal("Worker read not yet complete"));
            helper.assertTrue(read.join(), Component.literal("Worker scratch or loaded-only collision view was incorrect"));
            own.markRemoved();
        });
    }

    @GameTest(maxTicks = 60, skyAccess = true)
    public void fishLandsOnAssembledStone(final GameTestHelper helper) {
        final BlockPos origin = new BlockPos(3, 3, 3);
        final var ship = assemble(helper, origin, Blocks.STONE.defaultBlockState());
        helper.runAfterDelay(2, () -> {
            final var fish = helper.spawn(EntityType.COD, origin.above(2));
            try {
                fish.setNoAi(true);
                fish.setNoGravity(true);
                fish.setDeltaMovement(Vec3.ZERO);
                final var top = ship.logicalPose().transformPosition(Vec3.atCenterOf(ship.getPlot().getCenterBlock()).add(0, .5, 0));
                fish.setPos(top.add(0, .4, 0));
                fish.move(MoverType.SELF, new Vec3(0, -.7, 0));
                helper.assertTrue(fish.onGround() && Math.abs(fish.getY() - top.y) < .15,
                        Component.literal("Fish failed to land on assembled stone: offset=" + (fish.getY() - top.y)));
            } finally {
                fish.discard();
                ship.markRemoved();
            }
            helper.succeed();
        });
    }
}
