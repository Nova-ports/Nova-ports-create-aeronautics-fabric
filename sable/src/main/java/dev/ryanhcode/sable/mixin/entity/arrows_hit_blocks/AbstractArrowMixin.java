package dev.ryanhcode.sable.mixin.entity.arrows_hit_blocks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes the delta movement that arrows get & the direction they face when they hit blocks
 */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin extends Entity {

    @Shadow
    public abstract boolean isInGround();

    public AbstractArrowMixin(final EntityType<?> entityType, final Level level) {
        super(entityType, level);
    }

    // The clip result must keep its plot location for block callbacks. Both
    // the entity search and the effects sweep, however, start in world space.
    @ModifyExpressionValue(method = "stepMoveAndHit", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/BlockHitResult;getLocation()Lnet/minecraft/world/phys/Vec3;"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getLocation()Lnet/minecraft/world/phys/Vec3;")
    }, require = 2)
    private Vec3 sable$flightEndpoint(final Vec3 endpoint,
                                      @Local(argsOnly = true) final BlockHitResult blockHit) {
        if (!endpoint.equals(blockHit.getLocation())) return endpoint;
        final SubLevel plot = Sable.HELPER.getContaining(this.level(), endpoint);
        if (plot == null || plot.getPlot().contains(this.position())) return endpoint;
        return plot.logicalPose().transformPosition(endpoint);
    }

    @Redirect(method = "onHitBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;setPos(Lnet/minecraft/world/phys/Vec3;)V"))
    private void sable$setPos(final AbstractArrow arrow, final Vec3 position,
                              @Local(argsOnly = true) final BlockHitResult blockHitResult) {
        // In 26.1.2 stepMoveAndHit already moved the arrow to the impact.
        // Never inverse-transform the current position or use a coordinate
        // difference as velocity. Vanilla zeros the velocity after setPos.
        final Vec3 hit = blockHitResult.getLocation();
        final SubLevel plot = Sable.HELPER.getContaining(this.level(), hit);
        if (plot == null) {
            arrow.setPos(position);
            return;
        }

        final Vec3 localVelocity = plot.logicalPose().transformNormalInverse(arrow.getDeltaMovement());
        if (plot instanceof ServerSubLevel serverPlot && !this.isInGround()) {
            final double impulseLengthSqr = localVelocity.lengthSqr();
            if (Double.isFinite(impulseLengthSqr) && impulseLengthSqr <= 100.0) {
                RigidBodyHandle.of(serverPlot).applyImpulseAtPoint(hit, localVelocity);
            }
        }
        final Vec3 direction = localVelocity.normalize();
        arrow.setPos(hit.subtract(direction.scale(0.05F)));
        if (direction.lengthSqr() > 0) {
            this.setXRot((float) Math.toDegrees(Mth.atan2(direction.y, direction.horizontalDistance())));
            this.setYRot((float) Math.toDegrees(Mth.atan2(direction.x, direction.z)));
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();
        }
    }

    @Inject(method = "startFalling", at = @At("TAIL"))
    private void sable$startFalling(final CallbackInfo ci) {
        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        
        if (subLevel != null) {
            EntitySubLevelUtil.kickEntity(subLevel, this);
        }
    }

    @Redirect(method = "shouldFall", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean sable$noCollision(final Level level, final AABB aabb) {
        final boolean original = level.noCollision(this, aabb);

        if (!original) return false;

        return CanFallAtleastHelper.canFallAtleastWithSubLevels(level, aabb) == null;
    }
}
