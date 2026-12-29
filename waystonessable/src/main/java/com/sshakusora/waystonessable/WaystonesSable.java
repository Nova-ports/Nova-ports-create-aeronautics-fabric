package com.sshakusora.waystonessable;

import com.mojang.logging.LogUtils;
import com.sshakusora.waystonessable.assembly.WaystoneAssemblyConnections;
import com.sshakusora.waystonessable.teleport.SubLevelRemovalPayload;
import com.sshakusora.waystonessable.teleport.TeleportMotionPayload;
import dev.ryanhcode.sable.fabric.event.FabricSableSubLevelContainerReadyEvent;
import net.blay09.mods.balm.Balmstrap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

public final class WaystonesSable implements ModInitializer {
    public static final String MOD_ID = "waystonessable";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        final WaystonesSableRuntime runtime = new WaystonesSableRuntime();
        PayloadTypeRegistry.clientboundPlay().register(TeleportMotionPayload.TYPE, TeleportMotionPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SubLevelRemovalPayload.TYPE, SubLevelRemovalPayload.STREAM_CODEC);
        Balmstrap.onRuntimeAvailable(runtime::register);
        FabricSableSubLevelContainerReadyEvent.EVENT.register(runtime::onContainerReady);
        ServerLifecycleEvents.SERVER_STARTING.register(runtime::onServerStarting);
        ServerLifecycleEvents.SERVER_STARTED.register(runtime::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(runtime::onServerStopping);
        ServerTickEvents.END_SERVER_TICK.register(runtime::onServerTick);
        if (FabricLoader.getInstance().isModLoaded("create")) {
            WaystoneAssemblyConnections.register();
        }
    }

    public static Identifier asResource(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
