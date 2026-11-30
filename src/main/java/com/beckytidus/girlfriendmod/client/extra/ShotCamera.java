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

    private static net.minecraft.client.player.RemotePlayer lens, you;
    public static final int STAND_IN_ID = -0x5E1F1C, YOU_ID = STAND_IN_ID;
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
            standIn(mc);
        } else if (lens != null) {
            if (mc.getCameraEntity() == lens) mc.setCameraEntity(cameraWas != null && !cameraWas.isRemoved() ? cameraWas : mc.player);
            lens = null;
            cameraWas = null;
            dropStandIn(mc);
        }
    }

    /**
     * The game doesn't draw you while it looks out of something else, so for the picture a stand-in of you (your
     * skin, your clothes, where you stand, how you face) is put in your place, and taken away after.
     */
    private static void standIn(net.minecraft.client.Minecraft mc) {
        var me = mc.player;
        if (you == null || you.level() != mc.level) {
            dropStandIn(mc);
            you = new net.minecraft.client.player.RemotePlayer(mc.level, me.getGameProfile());
            you.setId(YOU_ID);
            you.setUUID(java.util.UUID.randomUUID()); // (your skin comes from your profile; the world won't take a second you with your own id)
            mc.level.addEntity(you);
        }
        you.setPos(me.getX(), me.getY(), me.getZ());
        you.xo = me.getX();
        you.yo = me.getY();
        you.zo = me.getZ();
        you.setYRot(me.getYRot());
        you.setXRot(me.getXRot());
        you.yRotO = me.getYRot();
        you.xRotO = me.getXRot();
        you.setYHeadRot(me.getYHeadRot());
        you.yHeadRotO = me.getYHeadRot();
        you.yBodyRot = me.yBodyRot;
        you.yBodyRotO = me.yBodyRot;
        you.setPose(me.getPose());
        you.setShiftKeyDown(me.isShiftKeyDown());
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) you.setItemSlot(slot, me.getItemBySlot(slot).copy());
    }

    private static void dropStandIn(net.minecraft.client.Minecraft mc) {
        if (you != null && mc.level != null) mc.level.removeEntity(YOU_ID, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        you = null;
    }

    private ShotCamera() {
    }
}
