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

    private static net.minecraft.client.player.RemotePlayer lens;
    private static net.minecraft.world.entity.Entity cameraWas;

    /**
     * Every tick: while a picture camera is in charge, the game looks out of a stand-in "lens" at that spot (the way
     * her selfies do), not just from a moved camera. The game decides what to draw around whatever it's looking out
     * of: a moved camera alone left far landmarks out of the pictures, though they showed through your own eyes.
     */
    public static void tick(net.minecraft.client.Minecraft mc) {
        if (active && mc.level != null && mc.player != null && !SelfieClient.busy()) {
            if (lens == null || lens.level() != mc.level) {
                lens = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "lens"));
                lens.setId(-0x5E1F1D); // never added to the world
            }
            Vec3 p = pos;
            lens.setPos(p.x, p.y - lens.getEyeHeight(), p.z);
            lens.setYRot(yaw);
            lens.setXRot(pitch);
            lens.setYHeadRot(yaw);
            lens.xo = lens.getX();
            lens.yo = lens.getY();
            lens.zo = lens.getZ();
            lens.yRotO = yaw;
            lens.xRotO = pitch;
            if (mc.getCameraEntity() != lens) {
                cameraWas = mc.getCameraEntity();
                mc.setCameraEntity(lens);
            }
        } else if (lens != null) {
            if (mc.getCameraEntity() == lens) mc.setCameraEntity(cameraWas != null && !cameraWas.isRemoved() ? cameraWas : mc.player);
            lens = null;
            cameraWas = null;
        }
    }

    private ShotCamera() {
    }
}
