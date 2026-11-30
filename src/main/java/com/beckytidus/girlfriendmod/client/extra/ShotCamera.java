package com.beckytidus.girlfriendmod.client.extra;

import net.minecraft.world.phys.Vec3;

/** A fixed camera spot for automated scene pictures (third person, so you're still drawn). Off unless set. */
public final class ShotCamera {
    public static volatile boolean active;
    public static volatile Vec3 pos = Vec3.ZERO;
    public static volatile float yaw, pitch;
    /** Frames drawn so far (counted by the camera, once a frame): pictures wait for enough of them. */
    public static volatile long frames;

    private ShotCamera() {
    }
}
