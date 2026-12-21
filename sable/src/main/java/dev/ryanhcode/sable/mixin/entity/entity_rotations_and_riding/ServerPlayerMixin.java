package dev.ryanhcode.sable.mixin.entity.entity_rotations_and_riding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @WrapOperation(method = "startRiding", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V"))
    private void sable$adjustTeleportPacket(final ServerGamePacketListenerImpl instance, final PositionMoveRotation change, final Set<Relative> relatives, final Operation<Void> original) {
        // startRiding positions the passenger before teleporting. positionRider
        // normally projects the seat already. A custom mount may still return
        // a plot position, so only project a target inside that mount's plot.
        final Entity vehicle = ((ServerPlayer) (Object) this).getVehicle();
        final SubLevel plot = vehicle == null ? null : Sable.HELPER.getContaining(vehicle);
        if (plot != null && plot.getPlot().contains(change.position())) {
            final Vec3 world = plot.logicalPose().transformPosition(change.position());
            original.call(instance, new PositionMoveRotation(world, change.deltaMovement(),
                    change.yRot(), change.xRot()), relatives);
            return;
        }
        original.call(instance, change, relatives);
    }
}
