package com.sshakusora.waystonessable.teleport;

import com.sshakusora.waystonessable.WaystonesSable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Sent after the vanilla teleport packet; ordinary position corrections do not reset Sable motion.
 */
public record TeleportMotionPayload(Identifier dimension, int entityId, UUID entityUuid,
                                    Vec3 worldPosition, @Nullable UUID subLevelId,
                                    Vec3 localAnchor) implements CustomPacketPayload {
    public static final Type<TeleportMotionPayload> TYPE = new Type<>(WaystonesSable.asResource("teleport_motion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeleportMotionPayload> STREAM_CODEC =
            StreamCodec.ofMember(TeleportMotionPayload::write, TeleportMotionPayload::read);

    public static TeleportMotionPayload forEntity(final Entity entity, final @Nullable UUID subLevelId,
                                                  final Vec3 localAnchor) {
        return new TeleportMotionPayload(entity.level().dimension().identifier(), entity.getId(), entity.getUUID(),
                entity.position(), subLevelId, localAnchor);
    }

    private void write(final RegistryFriendlyByteBuf buffer) {
        buffer.writeIdentifier(dimension);
        buffer.writeVarInt(entityId);
        buffer.writeUUID(entityUuid);
        Vec3.STREAM_CODEC.encode(buffer, worldPosition);
        buffer.writeBoolean(subLevelId != null);
        if (subLevelId != null) {
            buffer.writeUUID(subLevelId);
            Vec3.STREAM_CODEC.encode(buffer, localAnchor);
        }
    }

    private static TeleportMotionPayload read(final RegistryFriendlyByteBuf buffer) {
        final Identifier dimension = buffer.readIdentifier();
        final int entityId = buffer.readVarInt();
        final UUID entityUuid = buffer.readUUID();
        final Vec3 worldPosition = Vec3.STREAM_CODEC.decode(buffer);
        final boolean hasSubLevel = buffer.readBoolean();
        return new TeleportMotionPayload(dimension, entityId, entityUuid, worldPosition,
                hasSubLevel ? buffer.readUUID() : null, hasSubLevel ? Vec3.STREAM_CODEC.decode(buffer) : Vec3.ZERO);
    }

    public static void handle(final TeleportMotionPayload payload, final Entity entity) {
        if (entity != null && entity.getUUID().equals(payload.entityUuid)) {
            TeleportMotion.arrive(entity, payload.subLevelId, payload.localAnchor);
            if (TeleportMotion.isRemoteClientEntity(entity)) {
                // Entity tracker teleport packets arrive on a later tick for remote entities.
                // Discard an in-progress lerp to the source instead of letting it undo the reset.
                entity.snapTo(payload.worldPosition);
                if (entity.getInterpolation() != null) {
                    entity.getInterpolation().cancel();
                }
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
