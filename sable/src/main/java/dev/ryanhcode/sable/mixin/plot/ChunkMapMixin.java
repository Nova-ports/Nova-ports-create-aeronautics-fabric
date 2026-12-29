package dev.ryanhcode.sable.mixin.plot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Hooks into getPlayers so that packets sent regarding plot chunks are also sent to players tracking the sub-level containing the plot.
 */
@Mixin(ChunkMap.class)
public class ChunkMapMixin {

    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "getPlayers", at = @At("HEAD"), cancellable = true)
    private void sable$getPlayers(final ChunkPos chunkPos, final boolean bl, final CallbackInfoReturnable<List<ServerPlayer>> cir) {
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);
        assert container != null;

        if (container.inBounds(chunkPos)) {
            final List<ServerPlayer> players = container.getPlayersTracking(chunkPos);
            cir.setReturnValue(players);
        }
    }

    // PORT-NOTE(mc26.1): saveChunkIfNeeded gained a `long now` parameter.
    @Inject(method = "saveChunkIfNeeded", at = @At("HEAD"), cancellable = true)
    private void sable$saveChunkIfNeeded(final ChunkHolder chunkHolder, final long now, final CallbackInfoReturnable<Boolean> cir) {
        if (chunkHolder instanceof PlotChunkHolder) {
            cir.setReturnValue(false);
        }
    }

    /**
     * Instead of only letting the server stop when the updating chunk map is empty, we stop when it is empty of **plot chunks**, because plot chunks do not unload through vanilla means.
     * TODO: Remove when plot chunks are unloaded with their plots
     */
    @Redirect(method = "hasWork", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectLinkedOpenHashMap;isEmpty()Z", ordinal = 1, remap = false))
    private boolean sable$hasWork(final Long2ObjectLinkedOpenHashMap<ChunkHolder> updatingChunkMap) {
        return !updatingChunkMap.values().stream().anyMatch(chunkHolder -> !(chunkHolder instanceof PlotChunkHolder));
    }

    @ModifyReturnValue(method = "isChunkTracked", at = @At(value = "RETURN"))
    private boolean sable$isChunkTracked(boolean original, final ServerPlayer serverPlayer, final int x, final int z) {
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);
        assert container != null;

        final LevelPlot plot = container.getPlot(new ChunkPos(x, z));
        if (plot != null) {
            final ServerSubLevel subLevel = (ServerSubLevel) plot.getSubLevel();
            if (subLevel.getTrackingPlayers().contains(serverPlayer.getGameProfile().id())) {
                return true;
            }
            // mc26.1: entities leaving a sub-level (pushed off the deck, knocked
            // out of tracking by a lost collision) keep plot chunk coordinates
            // server-side. Membership-only tracking then untracks them forever:
            // the server sends a remove packet and the client entity is gone
            // until relog, even though the entity still exists in the world.
            // Keep tracking plot entities for any player near the sub-level's
            // world bounds so transitions out of the plot stay tracked.
            final double range = dev.ryanhcode.sable.SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble();
            final dev.ryanhcode.sable.companion.math.BoundingBox3dc bounds = subLevel.boundingBox();
            final net.minecraft.world.phys.Vec3 playerPos = serverPlayer.position();
            return playerPos.x >= bounds.minX() - range && playerPos.x <= bounds.maxX() + range
                    && playerPos.y >= bounds.minY() - range && playerPos.y <= bounds.maxY() + range
                    && playerPos.z >= bounds.minZ() - range && playerPos.z <= bounds.maxZ() + range;
        }

        // mc26.1: vanilla untracks entities in chunks whose packets are still
        // pending, which flaps constantly while the player moves (chunk loads
        // churn around the player). Entities near the player - boats and items
        // that fell off a sub-level live in world chunks - repeatedly vanish
        // until relog. If the chunk is inside the player's tracking view, keep
        // tracking regardless of pending state.
        if (!original && serverPlayer.getChunkTrackingView().contains(x, z)) {
            return true;
        }

        return original;
    }

    @Inject(method = "anyPlayerCloseEnoughForSpawning", at = @At("HEAD"), cancellable = true)
    private void sable$anyPlayerCloseEnoughForSpawning(final ChunkPos chunkPos, final CallbackInfoReturnable<Boolean> cir) {
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);
        assert container != null;

        if (container.inBounds(chunkPos)) {
            final LevelPlot plot = container.getPlot(chunkPos);
            if (plot != null) {
                final ServerSubLevel subLevel = (ServerSubLevel) plot.getSubLevel();
                cir.setReturnValue(!subLevel.getTrackingPlayers().isEmpty());
            }
        }
    }

}
