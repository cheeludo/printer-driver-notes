package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.material.MapColor;

/** Camera: grab the frame (the part above the hotbar), turn it into map colours and send it to the server as a photo. */
@Environment(EnvType.CLIENT)
public final class CameraClient {
    private static int pending = -1;
    private static int[] palette;
    private static byte[] paletteIds;

    private CameraClient() {
    }

    private static boolean selfie;
    private static net.minecraft.client.CameraType cameraWas;
    private static boolean hudWas;

    /** Taking a photo right now: the HUD and name tags are hidden so the picture is clean. */
    public static boolean busy() {
        return pending >= 0 || pending == -2;
    }

    public static void capture(boolean selfieMode) {
        if (busy()) return;
        Minecraft mc = Minecraft.getInstance();
        selfie = selfieMode;
        pending = selfie ? 20 : 14; // give her a moment to pose
        hudWas = mc.gui.hud.isHidden();
        if (!hudWas) mc.gui.hud.toggle(); // no hotbar, chat or love meter in the picture
        if (selfie) {
            cameraWas = mc.options.getCameraType();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        }
    }

    public static void tick(Minecraft mc) {
        if (pending < 0) return;
        if (mc.player == null) {
            pending = -1;
            return;
        }
        pending--;
        if (pending > 0) return;
        pending = -2; // taking it now (stays "busy" until the picture is saved)
        String caption = (selfie ? "Selfie with " : "") + caption(mc);
        if (selfie && cameraWas != null) {
            net.minecraft.client.CameraType back = cameraWas;
            cameraWas = null;
            mc.execute(() -> mc.options.setCameraType(back));
        }
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            byte[] px;
            try {
                saveFull(image); // full quality, for Photo Frames
                px = convert(image);
            } finally {
                image.close();
                mc.execute(() -> {
                    pending = -1;
                    if (mc.gui.hud.isHidden() != hudWas) mc.gui.hud.toggle();
                });
            }
            mc.execute(() -> {
                ClientPlayNetworking.send(new PhonePayloads.Photo(px, caption));
                if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1f, 1.4f);
            });
        });
    }

    private static void saveFull(NativeImage image) {
        try {
            java.nio.file.Path dir = PhotoFolders.photos();
            java.nio.file.Files.createDirectories(dir);
            String name = "photo-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png";
            image.writeToFile(dir.resolve(name));
        } catch (Exception e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[girlfriend camera] could not save the full photo", e);
        }
    }

    private static String caption(Minecraft mc) {
        java.time.LocalDate d = java.time.LocalDate.now();
        String day = d.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " + d.getDayOfMonth();
        if (mc.level != null && mc.player != null) {
            for (GirlFriendEntity g : mc.level.getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(16))) {
                if (g.isOwnedBy(mc.player) && mc.player.hasLineOfSight(g)) return g.getDisplayNameForChat() + " · " + day;
            }
        }
        return day;
    }

    private static void buildPalette() {
        java.util.List<Integer> cols = new java.util.ArrayList<>();
        java.util.List<Byte> ids = new java.util.ArrayList<>();
        for (int id = 1; id < 64; id++) {
            MapColor c;
            try {
                c = MapColor.byId(id);
            } catch (RuntimeException e) {
                break;
            }
            if (c == null || c == MapColor.NONE) continue;
            for (int b = 0; b < 4; b++) {
                int packed = (id << 2) | b;
                cols.add(MapColor.getColorFromPackedId(packed));
                ids.add((byte) packed);
            }
        }
        palette = new int[cols.size()];
        paletteIds = new byte[ids.size()];
        for (int i = 0; i < palette.length; i++) {
            palette[i] = cols.get(i);
            paletteIds[i] = ids.get(i);
        }
    }

    /** Centre square of the screenshot -> 128x128, dithered to the map palette. */
    /** Any image -> 128x128 map colours (doesn't close it). */
    public static byte[] convertPhoto(NativeImage img) {
        return convert(img, 1f);
    }

    static byte[] convert(NativeImage img) {
        return convert(img, 0.76f); // the upper part of the screen (above the hotbar and chat)
    }

    static byte[] convert(NativeImage img, float frac) {
        if (palette == null) buildPalette();
        int w = img.getWidth(), h = img.getHeight(), usable = (int) (h * frac), side = Math.min(w, usable);
        int x0 = (w - side) / 2, y0 = (usable - side) / 2;
        float[][] r = new float[128][128], g = new float[128][128], b = new float[128][128];
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                int sr = 0, sg = 0, sb = 0, n = 0;
                for (int sy = 0; sy < 3; sy++) {
                    for (int sx = 0; sx < 3; sx++) {
                        int ix = x0 + (int) ((x + (sx + 0.5f) / 3f) * side / 128f), iy = y0 + (int) ((y + (sy + 0.5f) / 3f) * side / 128f);
                        int p = img.getPixel(Math.min(w - 1, ix), Math.min(h - 1, iy));
                        sr += (p >> 16) & 255;
                        sg += (p >> 8) & 255;
                        sb += p & 255;
                        n++;
                    }
                }
                r[y][x] = sr / (float) n;
                g[y][x] = sg / (float) n;
                b[y][x] = sb / (float) n;
            }
        }
        byte[] out = new byte[128 * 128];
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                float cr = clamp(r[y][x]), cg = clamp(g[y][x]), cb = clamp(b[y][x]);
                int best = 0;
                float bestD = Float.MAX_VALUE;
                for (int i = 0; i < palette.length; i++) {
                    int p = palette[i];
                    float dr = cr - ((p >> 16) & 255), dg = cg - ((p >> 8) & 255), db = cb - (p & 255);
                    float d = dr * dr * 0.3f + dg * dg * 0.59f + db * db * 0.11f;
                    if (d < bestD) {
                        bestD = d;
                        best = i;
                    }
                }
                out[x + y * 128] = paletteIds[best];
                int p = palette[best];
                float er = cr - ((p >> 16) & 255), eg = cg - ((p >> 8) & 255), eb = cb - (p & 255);
                spread(r, g, b, x + 1, y, er, eg, eb, 7 / 16f);
                spread(r, g, b, x - 1, y + 1, er, eg, eb, 3 / 16f);
                spread(r, g, b, x, y + 1, er, eg, eb, 5 / 16f);
                spread(r, g, b, x + 1, y + 1, er, eg, eb, 1 / 16f);
            }
        }
        return out;
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(255, v));
    }

    private static void spread(float[][] r, float[][] g, float[][] b, int x, int y, float er, float eg, float eb, float k) {
        if (x < 0 || x >= 128 || y >= 128) return;
        r[y][x] += er * k;
        g[y][x] += eg * k;
        b[y][x] += eb * k;
    }
}
