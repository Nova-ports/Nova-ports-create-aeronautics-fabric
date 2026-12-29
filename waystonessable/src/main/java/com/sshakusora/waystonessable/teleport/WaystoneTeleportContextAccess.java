package com.sshakusora.waystonessable.teleport;

import net.blay09.mods.waystones.api.Waystone;

/**
 * Mutable teleport-target bridge for WaystoneTeleportContextImpl.
 */
public interface WaystoneTeleportContextAccess {
    void waystonessable$setTargetWaystone(Waystone waystone);

    void waystonessable$setRequirementsDirty(boolean dirty);

    static void retarget(final net.blay09.mods.waystones.api.WaystoneTeleportContext context, final Waystone waystone) {
        final WaystoneTeleportContextAccess access = (WaystoneTeleportContextAccess) (Object) context;
        access.waystonessable$setTargetWaystone(waystone);
        access.waystonessable$setRequirementsDirty(true);
    }
}
