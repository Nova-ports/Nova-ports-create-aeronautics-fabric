package com.sshakusora.waystonessable;

import com.sshakusora.waystonessable.association.WaystoneBindingTracker;
import com.sshakusora.waystonessable.selection.SubLevelWaystoneGroup;
import com.sshakusora.waystonessable.selection.WaystoneSelectionMenuHandler;
import com.sshakusora.waystonessable.storage.SubLevelReadScheduler;
import com.sshakusora.waystonessable.storage.SubLevelRestorer;
import com.sshakusora.waystonessable.teleport.SubLevelTeleportHandler;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.blay09.mods.balm.platform.event.EventPhases;
import net.blay09.mods.waystones.api.event.BuildWaystoneSelectionMenuEvent;
import net.blay09.mods.waystones.api.event.CollectDefaultWaystoneGroupsEvent;
import net.blay09.mods.waystones.api.event.WaystoneInitializedEvent;
import net.blay09.mods.waystones.api.event.WaystoneRemovedEvent;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEntityEvent;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.blay09.mods.waystones.api.event.WaystoneUpdatedEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/**
 * Wires event adapters and owns their server-lifetime state.
 */
public final class WaystonesSableRuntime {
    private final WaystoneBindingTracker tracker = new WaystoneBindingTracker();
    private final SubLevelTeleportHandler teleports = new SubLevelTeleportHandler(tracker, new SubLevelRestorer());

    private final WaystoneSelectionMenuHandler selectionMenus = new WaystoneSelectionMenuHandler();

    public void register() {
        WaystoneInitializedEvent.EVENT.register(event -> tracker.onWaystoneChanged(event.waystone()));
        WaystoneUpdatedEvent.EVENT.register(event -> tracker.onWaystoneChanged(event.waystone()));
        WaystoneRemovedEvent.EVENT.register(event -> tracker.removeWaystone(event.waystone()));
        WaystoneTeleportEvent.Before.EVENT.register(EventPhases.LOWEST, teleports::startTeleport);
        WaystoneTeleportEvent.Prepare.EVENT.register(teleports::prepareTeleport);
        WaystoneTeleportEntityEvent.Pre.EVENT.register(EventPhases.LOWEST, teleports::prepareEntityTeleport);
        WaystoneTeleportEntityEvent.Post.EVENT.register(teleports::completeEntityTeleport);
        WaystoneTeleportEvent.Complete.EVENT.register(teleports::completeTeleport);
        BuildWaystoneSelectionMenuEvent.EVENT.register(selectionMenus::onBuildSelectionMenu);
        CollectDefaultWaystoneGroupsEvent.EVENT.register(SubLevelWaystoneGroup::collectDefaults);
    }

    public void onContainerReady(final Level level, final SubLevelContainer container) {
        if (container instanceof ServerSubLevelContainer serverContainer) {
            tracker.onContainerReady(serverContainer);
        }
    }

    public void onServerStarting(final MinecraftServer server) {
        // Containers become ready through Sable's own event; nothing to do here.
    }

    public void onServerStarted(final MinecraftServer server) {
        tracker.initializePendingContainers(server);
    }

    public void onServerStopping(final MinecraftServer server) {
        teleports.releaseServerState(server);
        SubLevelReadScheduler.release(server);
        tracker.releaseServerState(server);
    }

    public void onServerTick(final MinecraftServer server) {
        tracker.initializePendingContainers(server);
        tracker.processPendingBindings(server);
        SubLevelReadScheduler.tick(server);
    }
}
