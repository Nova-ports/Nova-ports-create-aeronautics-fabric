package dev.ryanhcode.sable.api.client;

import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** An otherwise fully dynamic block entity can expose a stationary attachment for plot terrain. */
public interface SubLevelStaticModelSource {
    /** The actual oriented state to bake (e.g. a metal bracket), or null for no terrain geometry. */
    @Nullable BlockState sable$getStaticPartState();
}
