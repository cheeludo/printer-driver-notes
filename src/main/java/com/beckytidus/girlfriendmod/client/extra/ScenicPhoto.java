package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.client.phone.PhoneData;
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
 * A World Tour photo spot's picture: when you ring a spot's camera, the server sends where the lens is; this puts the
 * view there (no HUD) while she poses, takes the picture, and prints it as a postcard (white border, a coloured band
 * with a stamp) into your phone's Pics.
 */
@Environment(EnvType.CLIENT)
public final class ScenicPhoto {
    /** Ticks between the bell and the click: she gets into her pose, the world around the lens is drawn. */
    public static final int SNAP_AT = 30;
    private static final int W = 960, H = 640, BORDER = 22, BAND = 58;
    private static String caption, from;
    private static Vec3 lens, aim;
    private static int ticks = -1;
    private static long frame0;
    /** Never wait longer than this for the world to be drawn (ticks). */
    /**
     * The longest a picture waits for the view to be drawn (30 s). On a gaming PC that's never reached; on a slow
     * machine (the software-drawn test machine with Sodium) 10 s wasn't enough and postcards came out half drawn.
     */
    public static final int MAX_WAIT = 600;
    private static CameraType typeWas;
    private static boolean hudWas;
    /** The last postcard saved (tests). */
    public static volatile Path last;
    public static volatile String lastCaption = "";

    private ScenicPhoto() {
    }

    /** From the server: caption, "lens x y z aim x y z", and who's in it ("with:<entity id>" or "solo"). */
    public static void request(String text, String cam, String who) {
        Minecraft mc = Minecraft.getInstance();
        String[] v = cam.trim().split("\\s+");
        if (v.length < 6 || mc.player == null) return;
        try {
            lens = new Vec3(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]));
            aim = new Vec3(Double.parseDouble(v[3]), Double.parseDouble(v[4]), Double.parseDouble(v[5]));
        } catch (NumberFormatException e) {
            return;
        }
        caption = text;
        from = "Postcards";
        herId = -1;
        spot = null;
        redrawn = false;
        // ("...@x,z": where the server put you two for it, a World Tour photo spot)
        int at = who.indexOf('@');
        if (at >= 0) {
            try {
                String[] xz = who.substring(at + 1).split(",");
                spot = new Vec3(Double.parseDouble(xz[0]), 0, Double.parseDouble(xz[1]));
            } catch (RuntimeException ignored) {
            }
            who = who.substring(0, at);
        }
        if (who.startsWith("with:") && mc.level != null) {
            try {
                herId = Integer.parseInt(who.substring(5));
                var e = mc.level.getEntity(herId);
                if (e != null) from = e.getName().getString();
            } catch (NumberFormatException ignored) {
            }
        }
        if (ticks < 0) {
            typeWas = mc.options.getCameraType();
            hudWas = mc.gui.hud.isHidden();
        }
        ticks = 0;
        frame0 = ShotCamera.frames;
        snapped = -1;
    }

    private static int snapped = -1;
    private static int herId = -1;

    /**
     * You (and she, if she's in it) are on the spot in your game: the server puts you both there, but your game hears
     * of it a moment later (longer when it's busy, and she may come from far off, so your game has to be told she's
     * there at all). A picture snapped before that was a postcard of an empty square.
     */
    static boolean inPlace(Minecraft mc) {
        if (spot == null) return true; // (a picture where nobody was moved: a selfie, her photoshoot)
        if (mc.player == null || mc.level == null) return false;
        if (horizontal(mc.player.position(), spot) > 3.0 || !drawable(mc, mc.player)) return false;
        if (herId < 0) return true;
        var her = mc.level.getEntity(herId);
        return her != null && horizontal(her.position(), spot) <= 3.0 && drawable(mc, her);
    }

    /**
     * She's among what your game draws (not just known to it): right after the ground round her is sent again (a
     * build just finished there), your game knows where she is but leaves her out of the picture for a moment.
     */
    static boolean drawable(Minecraft mc, net.minecraft.world.entity.Entity e) {
        for (var x : mc.level.entitiesForRendering()) if (x == e) return true;
        return false;
    }

    private static Vec3 spot;
    private static boolean redrawn;

    /** For tests: where the lens, you and she are in your game at the snap, and whether her part of the world is drawn. */
    static String where(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(java.util.Locale.ROOT, "lens=%.1f,%.1f,%.1f aim=%.1f,%.1f,%.1f", lens.x, lens.y, lens.z, aim.x, aim.y, aim.z));
        if (mc.player != null) sb.append(String.format(java.util.Locale.ROOT, " you=%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        var her = herId < 0 || mc.level == null ? null : mc.level.getEntity(herId);
        if (her != null) {
            sb.append(String.format(java.util.Locale.ROOT, " her=%.1f,%.1f,%.1f", her.getX(), her.getY(), her.getZ()));
            sb.append(" herDrawable=").append(drawable(mc, her)).append(" youDrawable=").append(mc.player != null && drawable(mc, mc.player));
            sb.append(" cam=").append(mc.getCameraEntity() == null ? "none" : mc.getCameraEntity().getName().getString());
            // (how many entities the last frame drew, as the F3 screen counts them)
            for (Class<?> c = mc.levelRenderer.getClass(); c != null && c != Object.class; c = c.getSuperclass())
                for (var f : c.getDeclaredFields()) {
                    if (f.getType() != int.class || !f.getName().toLowerCase(java.util.Locale.ROOT).contains("entit")) continue;
                    try {
                        f.setAccessible(true);
                        sb.append(' ').append(f.getName()).append('=').append(f.getInt(mc.levelRenderer));
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
        } else sb.append(" her=none");
        return sb.toString();
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
    /** For tests: how many ticks the last picture waited for the world to be drawn. */
    public static volatile int lastWait;
    /** For tests: how the renderer stood the moment the last picture was taken (Sodium: its frames-finished switch). */
    public static volatile String lastSnapState = "";

    public static boolean busy() {
        return ticks >= 0;
    }

    public static void tick(Minecraft mc) {
        if (ticks < 0) return;
        if (mc.player == null || mc.level == null) {
            ticks = -1;
            ShotCamera.active = false;
            return;
        }
        Vec3 d = aim.subtract(lens);
        ShotCamera.pos = lens;
        ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        ShotCamera.pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        ShotCamera.active = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (mc.gui.screen() != null) mc.gui.setScreen(null);
        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        ticks++;
        // she's in her pose by SNAP_AT; then wait until everything in view is drawn (far landmarks come in last)
        // (and you two are really there in your game: see inPlace; the frames count again from when you are)
        // (the chunks round the spot lit and so drawn: see RenderReady.ready)
        boolean here = inPlace(mc) && RenderReady.unlitAround(mc, aim.x, aim.z, 4) == 0;
        if (!here) frame0 = ShotCamera.frames;
        // once you're there: everything round the spot drawn again from what your game has now. A landmark built a
        // moment before (or ground sent again) could still be drawn from the old, empty picture of those chunks, with
        // nothing waiting to be redrawn - half a tower, and the two of you left out with it
        if (here && !redrawn) {
            redrawn = true;
            int cx = net.minecraft.util.Mth.floor(aim.x) >> 4, cz = net.minecraft.util.Mth.floor(aim.z) >> 4;
            RenderReady.redraw(mc, cx - 6, cz - 6, cx + 6, cz + 6);
            RenderReady.resetView(mc);
            frame0 = ShotCamera.frames;
        }
        if (snapped < 0 && ticks >= SNAP_AT && ((here && RenderReady.ready(mc, frame0, 40)) || ticks >= (here ? MAX_WAIT : 2 * MAX_WAIT))) {
            snapped = ticks;
            lastWait = ticks;
            lastSnapState = RenderReady.describe(mc) + " why=" + RenderReady.why.replace(' ', '_') + " inPlace=" + here + " redrawn=" + redrawn + " unlitNear=" + RenderReady.unlitAround(mc, aim.x, aim.z, 4) + " " + where(mc);
            String cap = caption, who = from;
            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
                try {
                    save(mc, image, cap, who);
                } catch (Exception ex) {
                    GirlfriendMod.LOGGER.warn("[girlfriend postcard] could not save the picture", ex);
                    image.close();
                }
            });
            mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8f, 1.6f);
        }
        if (snapped >= 0 && ticks >= snapped + 2) {
            ticks = -1;
            ShotCamera.active = false;
            if (typeWas != null) mc.options.setCameraType(typeWas);
            if (mc.gui.hud.isHidden() != hudWas) mc.gui.hud.toggle();
            FadeHud.flash();
        }
    }

    /** The postcard: the middle of the picture at 3:2, a white border, a coloured band along the bottom with a stamp. Takes the image. */
    private static void save(Minecraft mc, NativeImage full, String cap, String who) throws Exception {
        int w = full.getWidth(), h = full.getHeight();
        int cw = Math.min(w, h * 3 / 2), ch = cw * 2 / 3;
        int x0 = (w - cw) / 2, y0 = (h - ch) / 2;
        int iw = W - 2 * BORDER, ih = H - 2 * BORDER - BAND;
        NativeImage card = new NativeImage(W, H, false);
        int paper = 0xFFF7FBFF;
        int band = bandColour(cap);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) card.setPixel(x, y, paper);
        // the picture (cropped to fit the window, no stretching)
        double scale = Math.max((double) iw / cw, (double) ih / ch);
        int sw = (int) (iw / scale), sh = (int) (ih / scale);
        int sx = x0 + (cw - sw) / 2, sy = y0 + (ch - sh) / 2;
        for (int y = 0; y < ih; y++) for (int x = 0; x < iw; x++)
            card.setPixel(BORDER + x, BORDER + y, full.getPixel(Math.min(w - 1, sx + x * sw / iw), Math.min(h - 1, sy + y * sh / ih)));
        full.close();
        // the band, and a little stamp at its right end (a perforated square with a heart)
        int by = H - BORDER - BAND + 8;
        for (int y = by; y < H - BORDER; y++) for (int x = BORDER; x < W - BORDER; x++) card.setPixel(x, y, band);
        int stx = W - BORDER - 56, sty = by + 6, ss = BAND - 20;
        for (int y = 0; y < ss; y++) for (int x = 0; x < ss; x++) {
            boolean edge = x < 3 || y < 3 || x >= ss - 3 || y >= ss - 3;
            boolean perf = edge && ((x + y) / 3) % 2 == 0;
            card.setPixel(stx + x, sty + y, perf ? band : 0xFFFFFFFF);
        }
        int hc = stx + ss / 2, hm = sty + ss / 2;
        for (int y = -8; y <= 8; y++) for (int x = -9; x <= 9; x++) {
            double u = x / 9.0, v = -y / 8.0 + 0.25;
            double q = u * u + v * v - 1;
            if (q * q * q - u * u * v * v * v <= 0) card.setPixel(hc + x, hm + y, band);
        }
        Path dir = SelfieClient.dir();
        Files.createDirectories(dir);
        String name = "postcard_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".png";
        card.writeToFile(dir.resolve(name));
        card.close();
        last = dir.resolve(name);
        lastCaption = cap;
        mc.execute(() -> {
            PhoneData.addPhoto(who, cap, name);
            SelfieHud.show(name, who, cap);
            if (mc.player != null)
                mc.player.sendSystemMessage(Component.literal("[Phone] Postcard saved: " + com.beckytidus.girlfriendmod.util.GirlfriendText.clean(cap)).withColor(0xFF8FD3FF));
        });
    }

    /** A colour per city (from the caption's place), from a set that reads well with white. */
    static int bandColour(String cap) {
        int[] c = {0xFF2F6FB5, 0xFFD2475B, 0xFF2E9E6E, 0xFFE09A2B, 0xFF7A4FC2, 0xFF1F8FA3, 0xFFC2507A, 0xFF4F7A2E};
        String place = cap == null ? "" : cap.substring(cap.lastIndexOf(',') + 1).trim();
        return c[Math.floorMod(place.hashCode(), c.length)];
    }
}
