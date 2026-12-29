package com.sshakusora.waystonessable.mixin.waystones;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.sshakusora.waystonessable.spatial.WaystoneWorldPositionResolver;
import dev.ryanhcode.sable.Sable;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.core.WaystoneTeleportContextImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashMap;
import java.util.Optional;

/**
 * The rule variable "distance" must measure to the waystone's visible world
 * position, not its Sable plot coordinates.
 */
@Mixin(value = WaystoneTeleportContextImpl.class, remap = false)
public abstract class WaystoneTeleportContextDistanceMixin {
    @Shadow
    private Entity entity;

    @Shadow
    private Waystone targetWaystone;

    @ModifyReturnValue(method = "getVariable", at = @At("RETURN"))
    private Optional<Object> waystonessable$sableDistance(final Optional<Object> original, final String path) {
        if (!"distance".equals(path)) {
            return original;
        }
        if (!targetWaystone.isValid()) {
            return Optional.of(0f);
        }
        return Optional.of((float) Math.sqrt(entity.distanceToSqr(worldCenter(entity, targetWaystone))));
    }

    private static Vec3 worldCenter(final Entity entity, final Waystone waystone) {
        final Vec3 center = waystone.getPos().getCenter();
        final Level level = entity.level();
        if (!level.isClientSide()) {
            final var server = level.getServer();
            return server == null ? center
                    : WaystoneWorldPositionResolver.resolve(server, waystone, new HashMap<>()).orElse(center);
        }
        if (!level.dimension().equals(waystone.getDimension())) {
            return center;
        }
        return Sable.HELPER.projectOutOfSubLevel(level, center);
    }
}
