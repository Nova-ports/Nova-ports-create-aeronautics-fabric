package com.sshakusora.waystonessable.client;

import com.sshakusora.waystonessable.teleport.SubLevelRemovalPayload;
import com.sshakusora.waystonessable.teleport.TeleportMotionPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;

public final class WaystonesSableClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(TeleportMotionPayload.TYPE, (payload, context) -> {
            final var level = context.player().level();
            if (!level.dimension().identifier().equals(payload.dimension())) {
                return;
            }
            final Entity entity = level.getEntity(payload.entityId());
            context.client().execute(() -> TeleportMotionPayload.handle(payload, entity));
        });
        ClientPlayNetworking.registerGlobalReceiver(SubLevelRemovalPayload.TYPE, (payload, context) -> {
            final var player = context.player();
            context.client().execute(() -> SubLevelRemovalPayload.handle(payload, player.level()));
        });
    }
}
