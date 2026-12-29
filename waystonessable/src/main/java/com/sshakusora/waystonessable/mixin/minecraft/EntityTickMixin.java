package com.sshakusora.waystonessable.mixin.minecraft;

import com.sshakusora.waystonessable.teleport.TeleportMotion;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityTickMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void waystonessable$beforeTick(final CallbackInfo ci) {
        if (TeleportMotion.beforeEntityTick((Entity) (Object) this)) {
            ci.cancel();
        }
    }
}
