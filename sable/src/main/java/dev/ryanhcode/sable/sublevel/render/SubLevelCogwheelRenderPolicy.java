package dev.ryanhcode.sable.sublevel.render;

import dev.ryanhcode.sable.api.client.SubLevelBlockEntityRenderRegistry;
import dev.ryanhcode.sable.api.client.SubLevelStaticModelSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * On a plot the standalone shaft and both plain cogwheels draw their rotating parts dynamically.
 * Optional brackets still belong to terrain; encased shafts and third-party blocks are untouched.
 * The original policy name and cogwheel predicate are kept for compatibility.
 */
public final class SubLevelCogwheelRenderPolicy {
    private static final Identifier SHAFT = Identifier.fromNamespaceAndPath("create", "shaft");
    private static final Identifier SMALL = Identifier.fromNamespaceAndPath("create", "cogwheel");
    private static final Identifier LARGE = Identifier.fromNamespaceAndPath("create", "large_cogwheel");

    private SubLevelCogwheelRenderPolicy() {
    }

    public static boolean isPlainCogwheel(final BlockState state) {
        if (!state.hasBlockEntity()) return false;
        return isCogwheelId(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    public static boolean isStandaloneKinetic(final BlockState state) {
        if (!state.hasBlockEntity()) return false;
        final Identifier name = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return SHAFT.equals(name) || isCogwheelId(name);
    }

    private static boolean isCogwheelId(final Identifier name) {
        return SMALL.equals(name) || LARGE.equals(name);
    }

    /** Select just the attachment for terrain; the rotating assembly is rendered as a block entity. */
    public static BlockState terrainState(final BlockState state, final BlockEntity blockEntity) {
        if (!hasDynamicRenderer(blockEntity)) return state;
        if (blockEntity instanceof final SubLevelStaticModelSource source) {
            final BlockState part = source.sable$getStaticPartState();
            return part != null ? part : Blocks.AIR.defaultBlockState();
        }
        // Older combinations without the attachment hook keep pre-existing behaviour.
        return isPlainCogwheel(state) ? Blocks.AIR.defaultBlockState() : state;
    }

    public static boolean hasDynamicRenderer(final BlockEntity blockEntity) {
        return blockEntity != null && !blockEntity.isRemoved()
                && SubLevelBlockEntityRenderRegistry.hasRenderer(blockEntity.getType());
    }
}
