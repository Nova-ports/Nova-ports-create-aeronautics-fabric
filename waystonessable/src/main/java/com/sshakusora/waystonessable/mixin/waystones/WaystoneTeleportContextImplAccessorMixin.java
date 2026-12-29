package com.sshakusora.waystonessable.mixin.waystones;

import com.sshakusora.waystonessable.teleport.WaystoneTeleportContextAccess;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.core.WaystoneTeleportContextImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = WaystoneTeleportContextImpl.class, remap = false)
public abstract class WaystoneTeleportContextImplAccessorMixin implements WaystoneTeleportContextAccess {
    @Shadow
    @Mutable
    private Waystone targetWaystone;

    @Shadow
    private boolean requirementsDirty;

    @Override
    public void waystonessable$setTargetWaystone(final Waystone waystone) {
        this.targetWaystone = waystone;
    }

    @Override
    public void waystonessable$setRequirementsDirty(final boolean dirty) {
        this.requirementsDirty = dirty;
    }
}
