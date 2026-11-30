package com.beckytidus.girlfriendmod.client.extra;

import net.minecraft.world.phys.Vec3;

/** A fixed camera spot for automated scene pictures (third person, so you're still drawn). Off unless set. */
public final class ShotCamera {
    public static volatile boolean active;
    public static volatile Vec3 pos = Vec3.ZERO;
    public static volatile float yaw, pitch;
    /** Frames drawn so far (counted by the camera, once a frame): pictures wait for enough of them. */
    public static volatile long frames;

    private static boolean cullOff, cullWas = true;

    /**
     * While a picture camera is in charge, the game draws everything in front of it (its "draw only what's seen through
     * gaps" shortcut works from where you stand, and hid far landmarks from the camera); back to normal after.
     */
    public static void cull(net.minecraft.client.Minecraft mc) {
        if (active && !cullOff) {
            cullWas = RenderReady.smartCull(mc, false);
            cullOff = true;
        } else if (!active && cullOff) {
            RenderReady.smartCull(mc, cullWas);
            cullOff = false;
        }
    }

    private ShotCamera() {
    }
}
