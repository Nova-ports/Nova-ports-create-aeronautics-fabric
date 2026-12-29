package dev.ryanhcode.sable.mixin.explosion;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.AbstractWindCharge;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.List;
import java.util.Optional;
import java.util.Set;

// PORT-NOTE(mc26.1): Explosion became an interface; the block-explosion algorithm now lives in
// ServerExplosion (explode() -> calculateExplodedPositions(), double x/y/z -> Vec3 center,
// Level -> ServerLevel). Local capture order/types in calculateExplodedPositions are unchanged.
@Mixin(ServerExplosion.class)
public class ExplosionMixin {


    @Shadow
    @Final
    private ServerLevel level;

    @Shadow
    @Final
    private Vec3 center;

    @Shadow
    @Final
    private ExplosionDamageCalculator damageCalculator;

    @Shadow @Final private @Nullable Entity source;

    @Inject(method = "calculateExplodedPositions", at = @At("HEAD"))
    private void sable$preExplode(final CallbackInfoReturnable<List<BlockPos>> cir, @Share("explodedSet") final LocalRef<Set<BlockPos>> explodedSet) {
        explodedSet.set(new ObjectOpenHashSet<>());
    }

    // ServerLevelMixin projects the explosion center out of sub-levels into world
    // space, but entity bounding boxes stay in plot space (tens of millions of
    // blocks away). Vanilla's clip handles the mismatch, but Lithium's
    // replacement raycast in this method marches block-by-block between the two
    // spaces, creating a chunk per step until the watchdog kills the server.
    // Bring the center into the entity's space before the raycast runs.
    @WrapMethod(method = "getSeenPercent")
    private static float sable$projectSeenPercentCenter(final Vec3 center, final Entity entity, final Operation<Float> original) {
        final SubLevel entitySubLevel = Sable.HELPER.getContaining(entity.level(), entity.position());
        final Vec3 localCenter;
        if (entitySubLevel != null) {
            if (Sable.HELPER.getContaining(entity.level(), center) == entitySubLevel) {
                return original.call(center, entity);
            }
            final Vec3 worldCenter = Sable.HELPER.projectOutOfSubLevel(entity.level(), center);
            localCenter = entitySubLevel.logicalPose().transformPositionInverse(worldCenter);
        } else if (Sable.HELPER.getContaining(entity.level(), center) != null) {
            localCenter = Sable.HELPER.projectOutOfSubLevel(entity.level(), center);
        } else {
            return original.call(center, entity);
        }

        // Belt and braces: a residual space mismatch must never send the
        // raycast across the level one chunk creation at a time.
        if (localCenter.distanceToSqr(entity.position()) > 1_000_000.0D) {
            return 0.0F;
        }
        return original.call(localCenter, entity);
    }

    @Inject(method = "calculateExplodedPositions", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ExplosionDamageCalculator;getBlockExplosionResistance(Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Ljava/util/Optional;"), locals = LocalCapture.CAPTURE_FAILHARD)
    private void sable$redirectBlockExplosionResistance(final CallbackInfoReturnable<List<BlockPos>> cir,
                                                        final Set<BlockPos> set,
                                                        final int i,
                                                        final int j,
                                                        final int k,
                                                        final int l,
                                                        final double d0,
                                                        final double d1,
                                                        final double d2,
                                                        final double d3,
                                                        float f,
                                                        final double d4,
                                                        final double d6,
                                                        final double d8,
                                                        final float f1,
                                                        BlockPos blockpos,
                                                        BlockState blockstate,
                                                        FluidState fluidstate,
                                                        @Local(ordinal = 0) final LocalFloatRef fReference,
                                                        @Share("explodedSet") final LocalRef<Set<BlockPos>> explodedSet) {
        final Explosion self = (Explosion) (Object) this;

        if (explodedSet.get() == null) {
            explodedSet.set(new ObjectOpenHashSet<>());
        }

        if (!blockstate.isAir()) {
            return;
        }

        final BoundingBox3d globalBounds = new BoundingBox3d(blockpos);
        final Iterable<SubLevel> subLevels = Sable.HELPER.getAllIntersecting(this.level, globalBounds);
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);

        for (final SubLevel subLevel : subLevels) {
            final Pose3d pose = subLevel.logicalPose();
            final Vec3 localRayPosition = pose.transformPositionInverse(new Vec3(d4, d6, d8));
            final Vec3 localExplosionPosition = pose.transformPositionInverse(this.center);

            blockpos = BlockPos.containing(localRayPosition);
            blockstate = this.level.getBlockState(blockpos);
            fluidstate = this.level.getFluidState(blockpos);

            final boolean canExplodeBefore = f > 0.0;

            final Optional<Float> optional = this.damageCalculator.getBlockExplosionResistance(self, this.level, blockpos, blockstate, fluidstate);
            if (optional.isPresent()) {
                f -= (optional.get() + 0.3F) * 0.3F;
            }

            if (f > 0.0F && this.damageCalculator.shouldBlockExplode(self, this.level, blockpos, blockstate, f)) {
                set.add(blockpos);
            }

            final boolean wind = (this.source instanceof AbstractWindCharge || this.damageCalculator == AbstractWindCharge.EXPLOSION_DAMAGE_CALCULATOR) && !blockstate.isAir();
            if (canExplodeBefore && (f < 0.0f || wind) && explodedSet.get().add(blockpos)) {
                explodedSet.get().add(blockpos);

                if (subLevel instanceof final ServerSubLevel serverSubLevel && container instanceof final ServerSubLevelContainer serverContainer) {
                    final SubLevelPhysicsSystem physicsSystem = serverContainer.physicsSystem();
                    final RigidBodyHandle handle = physicsSystem == null ? null : physicsSystem.getPhysicsHandle(serverSubLevel);

                    if (handle != null) {
                        final Vec3 pos = blockpos.getCenter();
                        final Vec3 delta = pos.subtract(localExplosionPosition);
                        // A zero-length delta would normalize to NaN and poison the physics body.
                        if (delta.lengthSqr() > 1.0E-8) {
                            handle.applyImpulseAtPoint(pos, delta.normalize().scale(5.0));
                        }
                    }
                }
            }
        }

        fReference.set(f);
    }
}
