package dev.ryanhcode.sable.mixin.entity.entity_tracking;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public class TrackedEntityMixin {

    @Shadow
    private Entity entity;

    // mc26.1: updatePlayer computes player.position().subtract(entity.position()).
    // Redirecting position() only reliably rewrites one of the two invokes, so
    // plot-space entities kept an astronomical distance and were untracked
    // (remove packet) seconds after appearing. Wrap the subtraction itself and
    // project both operands into world space.
    @WrapOperation(method = "updatePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;subtract(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 sable$trackSubLevelEntities(final Vec3 playerPos, final Vec3 entityPos, final Operation<Vec3> original) {
        final Level level = this.entity.level();
        return project(level, playerPos).subtract(project(level, entityPos));
    }

    private static Vec3 project(final Level level, final Vec3 pos) {
        final SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        return subLevel != null ? subLevel.logicalPose().transformPosition(pos) : pos;
    }
}
