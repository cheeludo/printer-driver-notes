package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.interaction.InteractionClient;
import com.beckytidus.girlfriendmod.client.phone.PhoneData;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The photo booth: during each of the four poses the camera looks back at the two of you from the booth, snaps a
 * frame (no HUD, a click), and at the end the four frames are printed as one photo strip: saved to your selfies and
 * sent to your phone's Pics.
 */
@Environment(EnvType.CLIENT)
public final class PhotoBooth {
    private static final int SNAP_AT = 44, FW = 240, FH = 180, PAD = 10, FOOTER = 34;
    private static final NativeImage[] FRAMES = new NativeImage[4];
    private static int seq = Integer.MIN_VALUE, stageTicks, shots;
    private static boolean snapping;
    private static CameraType typeWas;
    /** Where the last strip was saved (tests). */
    public static volatile Path last;

    private PhotoBooth() {
    }

    public static void tick(Minecraft mc) {
        GirlFriendEntity gf = InteractionClient.current(mc);
        if (gf == null || !"photo_booth".equals(gf.getInteractionId())) {
            if (shots > 0) finish(mc, gf);
            seq = Integer.MIN_VALUE;
            return;
        }
        if (gf.getInteractionSeq() != seq) {
            seq = gf.getInteractionSeq();
            stageTicks = 0;
            if ("smile".equals(gf.getInteractionStage())) clear();
        }
        stageTicks++;
        if (stageTicks == SNAP_AT - 3 && shots < 4) {
            // look back at you two from the booth's camera
            // from the booth's own camera (the booth block in front of you two), looking at your faces; not from
            // where you happen to be looking, which put the camera behind you when you'd turned around
            Vec3 mid = mc.player.position().add(gf.position()).scale(0.5);
            Vec3 cam = boothCamera(mc, mid);
            if (cam == null) {
                Vec3 look = Vec3.directionFromRotation(0, gf.yBodyRot);
                cam = mid.add(look.scale(1.55)).add(0, 1.45, 0);
            }
            Vec3 faces = mid.add(0, 1.35, 0);
            Vec3 d = faces.subtract(cam);
            ShotCamera.pos = cam;
            ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            ShotCamera.pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            ShotCamera.active = true;
            snapping = true;
            typeWas = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (mc.gui.screen() != null) mc.gui.setScreen(null);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        }
        if (stageTicks == SNAP_AT && snapping) {
            int slot = shots++;
            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
                FRAMES[slot] = frame(image);
                image.close();
            });
            if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8f, 1.9f);
        }
        if (stageTicks == SNAP_AT + 2 && snapping) {
            snapping = false;
            ShotCamera.active = false;
            if (typeWas != null) mc.options.setCameraType(typeWas);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            if (shots >= 4) finish(mc, gf);
        }
    }

    /** The lens of the nearest photo booth: its front face, at head height. Null if there's no booth close by. */
    static Vec3 boothCamera(Minecraft mc, Vec3 mid) {
        net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(mid);
        net.minecraft.world.level.block.Block booth = com.beckytidus.girlfriendmod.registry.ItemRegistry.PHOTO_BOOTH;
        net.minecraft.core.BlockPos best = null;
        double bestD = 9;
        for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-3, -1, -3), c.offset(3, 1, 3))) {
            if (!mc.level.getBlockState(p).is(booth)) continue;
            double dd = Vec3.atBottomCenterOf(p).distanceToSqr(mid.x, p.getY(), mid.z);
            if (dd < bestD) {
                bestD = dd;
                best = p.immutable();
            }
        }
        if (best == null) return null;
        Vec3 centre = Vec3.atBottomCenterOf(best).add(0, 1.45, 0);
        Vec3 toYou = new Vec3(mid.x - centre.x, 0, mid.z - centre.z);
        if (toYou.lengthSqr() < 1e-4) return centre;
        return centre.add(toYou.normalize().scale(0.55));
    }

    private static void clear() {
        for (int i = 0; i < FRAMES.length; i++) {
            if (FRAMES[i] != null) FRAMES[i].close();
            FRAMES[i] = null;
        }
        shots = 0;
    }

    /** The middle of the screenshot at 4:3, scaled to one frame of the strip. */
    private static NativeImage frame(NativeImage full) {
        int w = full.getWidth(), h = full.getHeight();
        int cw = Math.min(w, h * 4 / 3), ch = cw * 3 / 4;
        int x0 = (w - cw) / 2, y0 = (h - ch) / 2;
        NativeImage out = new NativeImage(FW, FH, false);
        for (int y = 0; y < FH; y++) for (int x = 0; x < FW; x++) out.setPixel(x, y, full.getPixel(x0 + x * cw / FW, y0 + y * ch / FH));
        return out;
    }

    /** Prints the strip: white paper, four frames, a pink footer with little hearts. */
    private static void finish(Minecraft mc, GirlFriendEntity gf) {
        int n = 0;
        for (NativeImage f : FRAMES) if (f != null) n++;
        if (n == 0) {
            clear();
            return;
        }
        int w = FW + 2 * PAD, h = PAD + n * (FH + PAD) + FOOTER;
        NativeImage strip = new NativeImage(w, h, false);
        int white = 0xFFFFFBF7, pink = 0xFFF28CB8, light = 0xFFFFD6E8;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) strip.setPixel(x, y, y >= h - FOOTER ? pink : white);
        int y = PAD;
        for (NativeImage f : FRAMES) {
            if (f == null) continue;
            for (int fy = 0; fy < FH; fy++) for (int fx = 0; fx < FW; fx++) strip.setPixel(PAD + fx, y + fy, f.getPixel(fx, fy));
            y += FH + PAD;
        }
        // three little hearts in the footer
        int[][] heart = {{0, 1, 1, 0, 1, 1, 0}, {1, 1, 1, 1, 1, 1, 1}, {1, 1, 1, 1, 1, 1, 1}, {0, 1, 1, 1, 1, 1, 0}, {0, 0, 1, 1, 1, 0, 0}, {0, 0, 0, 1, 0, 0, 0}};
        for (int k = 0; k < 3; k++) {
            int hx = w / 2 - 40 + k * 34, hy = h - FOOTER + 8;
            for (int r = 0; r < heart.length; r++)
                for (int c = 0; c < heart[r].length; c++)
                    if (heart[r][c] == 1) for (int s = 0; s < 3; s++) for (int t = 0; t < 3; t++) strip.setPixel(hx + c * 3 + s, hy + r * 3 + t, k == 1 ? 0xFFFFFFFF : light);
        }
        clear();
        String name = "photostrip_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png";
        String from = gf == null ? "Her" : gf.getDisplayNameForChat();
        Thread t = new Thread(() -> {
            try {
                Path dir = SelfieClient.dir();
                Files.createDirectories(dir);
                strip.writeToFile(dir.resolve(name));
                last = dir.resolve(name);
                mc.execute(() -> {
                    PhoneData.addPhoto(from, "Our photo strip 📸💕", name);
                    if (mc.player != null) {
                        mc.player.sendSystemMessage(Component.literal("📸 Photo strip printed! It's in your phone's Pics.").withColor(0xFF9FD0));
                        mc.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1f, 1.2f);
                    }
                });
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend] photo strip: {}", e.getMessage());
            } finally {
                strip.close();
            }
        }, "girlfriend-photo-strip");
        t.setDaemon(true);
        t.start();
    }
}
