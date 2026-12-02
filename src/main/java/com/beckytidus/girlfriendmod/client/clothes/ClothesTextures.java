package com.beckytidus.girlfriendmod.client.clothes;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Paints her clothes onto a copy of her skin (like a dress-up doll) and registers it as a texture.
 * Her hair lives on the skin's outer layer: clothes never paint over an opaque outer-layer pixel or
 * her head unless the piece says "over_hair". Render thread only.
 */
@Environment(EnvType.CLIENT)
public final class ClothesTextures {
    private static final int MAX_CACHED = 128;
    /** How many outfit textures were painted and how long it took (for the build's performance check). */
    public static long perfBuilds, perfNanos, perfMaxNanos;
    /** Face flags for {@link #clothed(Identifier, String, int)}. */
    public static final int EYES_CLOSED = 1, WINK = 2, BLUSH = 4;
    /** Where her eyes look, in face bits 3-4: 1 = to her right, 2 = to her left, 3 = into the distance (0 = at you, her normal look). */
    public static final int GAZE_SHIFT = 3;
    /** Her irises are drawn live by the EyeLayer (smooth eye contact): the texture only gets empty eye whites. */
    public static final int BLANK_IRIS = 1 << 5;
    private static final Map<String, Identifier> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static final Map<String, NativeImage> TEMPLATES = new HashMap<>();
    private static final Map<Identifier, NativeImage> BASES = new HashMap<>();
    private static int contentVersion = -1;
    private static int counter;

    private ClothesTextures() {
    }

    /** The texture to draw her with: her skin plus clothes, or the plain skin if there's nothing to add or it can't be read. */
    public static Identifier clothed(Identifier skin, String signature) {
        return clothed(skin, signature, 0);
    }

    /** Her skin + clothes + facial expression (closed eyes, wink, blush). */
    public static Identifier clothed(Identifier skin, String signature, int face) {
        if (signature == null) signature = "";
        if (signature.isEmpty() && face == 0) return skin;
        if (contentVersion != GirlfriendContent.version()) {
            contentVersion = GirlfriendContent.version();
            clear();
        }
        String key = skin + "|" + signature + "|" + face;
        Identifier cached = CACHE.get(key);
        if (cached != null) {
            LAST.put(skin, cached);
            return cached;
        }
        // a new look: painted on a helper thread so the game doesn't stutter; until it's ready she keeps her last look
        Identifier last = LAST.get(skin);
        if (last != null && !syncPaint) {
            java.util.concurrent.CompletableFuture<NativeImage> job = PENDING.get(key);
            if (job == null) {
                final String sig = signature;
                PENDING.put(key, java.util.concurrent.CompletableFuture.supplyAsync(() -> timedPaint(skin, sig, face), PAINTER));
                return last;
            }
            if (!job.isDone()) return last;
            PENDING.remove(key);
            NativeImage img = job.getNow(null);
            Identifier made = img == null ? skin : register(img);
            remember(key, made, skin);
            return made;
        }
        Identifier made;
        NativeImage img = timedPaint(skin, signature, face);
        made = img == null ? skin : register(img);
        remember(key, made, skin);
        return made;
    }

    /** Tests turn this on so every look is painted right away. */
    public static boolean syncPaint;
    private static final Map<Identifier, Identifier> LAST = new HashMap<>();
    private static final Map<String, java.util.concurrent.CompletableFuture<NativeImage>> PENDING = new HashMap<>();
    private static final java.util.concurrent.ExecutorService PAINTER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "girlfriend-clothes-painter");
        t.setDaemon(true);
        return t;
    });

    private static NativeImage timedPaint(Identifier skin, String signature, int face) {
        long t0 = System.nanoTime();
        try {
            return paintImage(skin, signature, face);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.warn("[girlfriend clothes] painting failed", e);
            return null;
        } finally {
            long d = System.nanoTime() - t0;
            perfBuilds++;
            perfNanos += d;
            perfMaxNanos = Math.max(perfMaxNanos, d);
        }
    }

    private static void remember(String key, Identifier made, Identifier skin) {
        LAST.put(skin, made);
        CACHE.put(key, made);
        if (CACHE.size() > MAX_CACHED) {
            Iterator<Map.Entry<String, Identifier>> it = CACHE.entrySet().iterator();
            Map.Entry<String, Identifier> eldest = it.next();
            if (!eldest.getValue().equals(skin) && !LAST.containsValue(eldest.getValue()) && eldest.getValue().getNamespace().equals(GirlfriendMod.MOD_ID) && eldest.getValue().getPath().startsWith("dynamic/")) {
                Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            }
            it.remove();
        }
    }

    private static Identifier build(Identifier skin, String signature, int face) {
        NativeImage out = paintImage(skin, signature, face);
        return out == null ? skin : register(out);
    }

    private static Identifier register(NativeImage out) {
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dynamic/clothed_" + (counter++));
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "girlfriend clothes", out));
        return id;
    }

    /** Paints her look into a new image (null if there's nothing to change). Safe off the render thread. */
    private static synchronized NativeImage paintImage(Identifier skin, String signature, int face) {
        NativeImage base = base(skin);
        if (base == null) return null;
        int w = base.getWidth(), h = base.getHeight();
        NativeImage out = new NativeImage(w, h, true);
        out.copyFrom(base);
        // under clothes she's bare: swap in "<skin>_bare.png" wherever a top / bottom / outfit covers (keeps underwear elsewhere)
        boolean coverTop = false, coverBottom = false;
        for (String enc : signature.isEmpty() ? new String[0] : signature.split(";")) {
            Clothing.Piece pc = Clothing.Piece.decode(enc);
            ClothingDef d = pc == null ? null : pc.def();
            if (d == null) continue;
            if (d.slot.equals("top") || d.slot.equals("outfit")) coverTop = true;
            if (d.slot.equals("bottom") || d.slot.equals("outfit")) coverBottom = true;
        }
        NativeImage bare = coverTop || coverBottom ? base(bareOf(skin)) : null;
        if (bare != null && bare.getWidth() == w && bare.getHeight() == h) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int zone = zone(x * 64 / w, y * 64 / h);
                    if ((zone == 1 && coverTop) || (zone == 2 && coverBottom)) out.setPixel(x, y, bare.getPixel(x, y));
                }
            }
        }
        // her hairstyle and hair colour ("hair=style=RRGGBB" in the signature)
        String hairStyle = null;
        int hairColor = -1, hairEnds = -1;
        for (String enc : signature.isEmpty() ? new String[0] : signature.split(";")) {
            if (!enc.startsWith("hair=")) continue;
            String[] hp = enc.split("=", -1);
            hairStyle = hp.length > 1 ? hp[1] : "original";
            try {
                int[] cs = hairColors(hp.length > 2 ? hp[2] : "");
                hairColor = cs[0];
                hairEnds = cs[1];
            } catch (NumberFormatException ignored) {
            }
        }
        float bust = 0;
        int bustShape = 0;
        for (String enc : signature.isEmpty() ? new String[0] : signature.split(";")) {
            try {
                if (enc.startsWith("bust=")) bust = Float.parseFloat(enc.substring(5));
                if (enc.startsWith("bshape=")) bustShape = Integer.parseInt(enc.substring(7));
            } catch (NumberFormatException ignored) {
            }
        }
        NativeImage hairBase = base;
        boolean any = false;
        if (hairStyle != null && applyHair(out, hairStyle, hairColor, hairEnds)) {
            any = true;
            hairBase = new NativeImage(w, h, true);
            hairBase.copyFrom(out);
        }
        int expr = face & 7, gaze = (face >> GAZE_SHIFT) & 3;
        any |= expr != 0 && (drawnFace(out, skin, expr) || paintFace(out, expr));
        if ((face & BLANK_IRIS) != 0) any |= blankIrises(out);
        else if (gaze != 0 && (expr & (EYES_CLOSED | WINK)) == 0) any |= applyGaze(out, gaze);
        NativeImage beforeClothes = null;
        if (bust > 0) {
            beforeClothes = new NativeImage(w, h, true);
            beforeClothes.copyFrom(out);
        }
        for (String enc : signature.isEmpty() ? new String[0] : signature.split(";")) {
            Clothing.Piece piece = Clothing.Piece.decode(enc);
            ClothingDef def = piece == null ? null : piece.def();
            NativeImage t = def == null ? null : template(def.texture);
            if (t == null) continue;
            any = true;
            paint(out, hairBase, t, piece, def.overHair);
        }
        if (beforeClothes != null) {
            paintBust(out, beforeClothes, bust, bustShape);
            beforeClothes.close();
            any = true;
        }
        if (hairBase != base) hairBase.close();
        if (!any) {
            out.close();
            return null;
        }
        return out;
    }

    /**
     * For tests: how many pixels differ between her skin painted with two signatures, counting only her body and limbs
     * (outer false) or only the layer that sits out from them (outer true). -1 if it couldn't paint.
     */
    public static int differOn(Identifier skin, String a, String b, boolean outer) {
        NativeImage ia = paintImage(skin, a, 0), ib = paintImage(skin, b, 0);
        if (ia == null || ib == null || ia.getWidth() != ib.getWidth() || ia.getHeight() != ib.getHeight()) {
            if (ia != null) ia.close();
            if (ib != null) ib.close();
            return -1;
        }
        int n = 0, w = ia.getWidth(), h = ia.getHeight();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int sx = x * 64 / w, sy = y * 64 / h;
                boolean onOuter = Clothing.onOuterLayer(sx, sy), onBody = Clothing.outerOf(sx, sy) != null;
                if ((outer ? onOuter : onBody) && ia.getPixel(x, y) != ib.getPixel(x, y)) n++;
            }
        ia.close();
        ib.close();
        return n;
    }

    /** For tests: how many pixels differ between her skin painted with two signatures (-1 if it couldn't paint). */
    public static int differ(Identifier skin, String a, String b) {
        NativeImage ia = paintImage(skin, a, 0), ib = paintImage(skin, b, 0);
        if (ia == null || ib == null || ia.getWidth() != ib.getWidth() || ia.getHeight() != ib.getHeight()) {
            if (ia != null) ia.close();
            if (ib != null) ib.close();
            return -1;
        }
        int n = 0;
        for (int y = 0; y < ia.getHeight(); y++) for (int x = 0; x < ia.getWidth(); x++) if (ia.getPixel(x, y) != ib.getPixel(x, y)) n++;
        ia.close();
        ib.close();
        return n;
    }

    private static void paint(NativeImage out, NativeImage base, NativeImage t, Clothing.Piece piece, boolean overHair) {
        int w = out.getWidth(), h = out.getHeight();
        int tw = t.getWidth(), th = t.getHeight();
        // latex is skin-tight: what the piece draws on the layer that sits out from her is drawn on her body instead
        boolean tight = piece.pattern().equals("latex");
        for (int y = 0; y < h; y++) {
            int sy = y * 64 / h;
            for (int x = 0; x < w; x++) {
                int sx = x * 64 / w;
                if (tight && Clothing.onOuterLayer(sx, sy)) continue;
                int tp = t.getPixel(x * tw / w, y * th / h);
                int ta = (tp >>> 24) & 0xFF;
                if (ta == 0 && tight) {
                    int[] o = Clothing.outerOf(sx, sy);
                    if (o != null) {
                        int ox = x + (o[0] - sx) * w / 64, oy = y + (o[1] - sy) * h / 64;
                        tp = t.getPixel(ox * tw / w, oy * th / h);
                        ta = (tp >>> 24) & 0xFF;
                    }
                }
                if (ta == 0) continue;
                if (!overHair && (isHead(sx, sy) || (isOuterLayer(sx, sy) && ((base.getPixel(x, y) >>> 24) & 0xFF) > 0))) continue;
                int r = (tp >> 16) & 0xFF, g = (tp >> 8) & 0xFF, b = tp & 0xFF;
                if (Math.abs(r - g) < 4 && Math.abs(g - b) < 4) {
                    int c = Clothing.patternColor(piece, x * 64.0 / w, y * 64.0 / h);
                    String pat = piece.pattern();
                    if (tight || pat.equals("metallic") || pat.equals("sequins")) {
                        double fx = x * 64.0 / w, fy = y * 64.0 / h;
                        int lc = tight ? Clothing.latexShade(c, r, fx, fy) : pat.equals("metallic") ? Clothing.metallicShade(c, r, fx, fy) : Clothing.sequinShade(c, r, fx, fy);
                        r = (lc >> 16) & 0xFF;
                        g = (lc >> 8) & 0xFF;
                        b = lc & 0xFF;
                    } else {
                        r = ((c >> 16) & 0xFF) * r / 255;
                        g = ((c >> 8) & 0xFF) * g / 255;
                        b = (c & 0xFF) * b / 255;
                    }
                }
                int under = out.getPixel(x, y);
                if (ta < 255 && ((under >>> 24) & 0xFF) > 0) {
                    int ua = (under >>> 24) & 0xFF;
                    r = (r * ta + ((under >> 16) & 0xFF) * (255 - ta)) / 255;
                    g = (g * ta + ((under >> 8) & 0xFF) * (255 - ta)) / 255;
                    b = (b * ta + (under & 0xFF) * (255 - ta)) / 255;
                    ta = Math.max(ta, ua);
                }
                out.setPixel(x, y, (ta << 24) | (r << 16) | (g << 8) | b);
            }
        }
    }

    /**
     * Her bust, painted (her shape stays flat): the chest of whatever she's wearing (or her bare skin's own drawing)
     * is magnified a little around the middle, then shaded like two soft domes (light on top, a curved crease
     * underneath, a line between). Size 1 is her own drawing; bigger sizes grow and deepen it. Clothes get the full
     * shading, bare skin a softer one.
     */
    private static void paintBust(NativeImage out, NativeImage skinOnly, float k, int shape) {
        float[] sh = com.beckytidus.girlfriendmod.content.FigureShapes.paintedBust(shape);
        int w = out.getWidth();
        float sc = w / 64f;
        NativeImage src = new NativeImage(w, out.getHeight(), true);
        src.copyFrom(out);
        float s = 0.17f * (k - 1);
        float cx = 24f, cy = 22.9f, bigX = 4.3f, bigY = 3.0f + 0.55f * Math.max(0, k - 1);
        float amt = Math.min(1f, 0.35f + 0.45f * (k - 1));
        if (amt < 0) amt = 0;
        float rx = (1.75f + 0.18f * k) * sh[0], ry = (1.3f + 0.5f * k) * sh[1], bcy = 22.4f + 0.45f * k + sh[2];
        for (int layer = 0; layer < 2; layer++) {
            int dy = layer == 0 ? 0 : 16; // her body (y 20..31) and the jacket layer over it (y 36..47)
            int x0 = Math.round(20 * sc), x1 = Math.round(28 * sc) - 1, y0 = Math.round((20 + dy) * sc), y1 = Math.round((32 + dy) * sc) - 1;
            for (int py = y0; py <= y1; py++) {
                for (int px = x0; px <= x1; px++) {
                    if (layer == 1 && src.getPixel(px, py) == skinOnly.getPixel(px, py)) continue; // her own hair / outer layer: leave it
                    float u = (px + 0.5f) / sc, v = (py + 0.5f) / sc - dy;
                    int sx = px, sy = py;
                    float ex = (u - cx) / bigX, ey = (v - cy) / bigY, d = (float) Math.sqrt(ex * ex + ey * ey);
                    if (d < 1 && s != 0) {
                        float fac = 1 - s * (1 - d) * (1 - d);
                        sx = Math.clamp((int) ((cx + (u - cx) * fac) * sc), x0, x1);
                        sy = Math.clamp((int) ((cy + (v - cy) * fac + dy) * sc), y0, y1);
                    }
                    int p = src.getPixel(sx, sy);
                    if (layer == 1 && p == skinOnly.getPixel(sx, sy)) {
                        sx = px;
                        sy = py;
                        p = src.getPixel(px, py);
                    }
                    if (((p >>> 24) & 0xFF) == 0) {
                        out.setPixel(px, py, p);
                        continue;
                    }
                    boolean clothed = layer == 1 || p != skinOnly.getPixel(sx, sy);
                    float f = 0;
                    for (float bx : new float[]{24 - rx * 0.98f, 24 + rx * 0.98f}) {
                        float e1 = (u - bx) / rx, e2 = (v - bcy) / ry, dd = (float) Math.sqrt(e1 * e1 + e2 * e2);
                        if (dd < 1) {
                            float hy = (v - (bcy - ry * 0.35f)) / ry;
                            f += 0.14f * Math.max(0, 1 - (float) Math.sqrt(e1 * e1 + hy * hy) * 1.7f); // light on top
                            if (e2 > 0.3f) f -= 0.10f * (e2 - 0.3f) / 0.7f;
                        }
                        if (dd > 0.82f && dd < 1.18f && e2 > 0.15f)
                            f -= 0.30f * (1 - Math.abs(dd - 1) / 0.18f) * Math.min(1, (e2 - 0.15f) / 0.4f); // the curve underneath
                    }
                    for (float bx : new float[]{24 - rx * 0.98f, 24 + rx * 0.98f}) { // the round tops, on the outside
                        float e1 = (u - bx) / rx, e2 = (v - bcy) / ry, dd = (float) Math.sqrt(e1 * e1 + e2 * e2);
                        if (dd > 0.86f && dd < 1.12f && e2 < -0.05f && (u - 24) * (bx - 24) > 0)
                            f -= 0.16f * (1 - Math.abs(dd - 0.99f) / 0.13f) * Math.min(1, (-e2 - 0.05f) / 0.3f);
                    }
                    float mid = Math.abs(u - 24f);
                    if (mid < 0.7f && v > bcy - ry * 0.5f && v < bcy + ry * 0.8f) f -= 0.20f * (1 - mid / 0.7f); // the line between
                    f *= amt * (clothed ? 1f : 0.5f);
                    if (!clothed) f = Math.max(f, 0); // her bare skin already has her own shading: just a little shine
                    int a = (p >>> 24) & 0xFF, r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
                    if (f < 0) { // shadows go a little warm, not grey
                        float m = 1 + f;
                        r = clamp(r * m + 8 * -f);
                        g = clamp(g * m);
                        b = clamp(b * m);
                    } else if (f > 0) {
                        r = clamp(r + (255 - r) * f);
                        g = clamp(g + (255 - g) * f);
                        b = clamp(b + (255 - b) * f);
                    }
                    out.setPixel(px, py, a << 24 | r << 16 | g << 8 | b);
                }
            }
        }
        src.close();
    }

    /** Closes her eyes (or one), or adds a blush, by finding her eyes on the face automatically. */
    private static boolean paintFace(NativeImage out, int face) {
        int s = out.getWidth() / 64;
        if (s < 1) return false;
        int[] skinTone = average(out, s, 10, 14, 13, 15, 140);
        int[] hairTone = average(out, s, 10, 8, 13, 8, 0);
        if (skinTone == null) return false;
        boolean[][] eye = new boolean[16][16];
        int[] bottom = {-1, -1};
        for (int y = 11; y <= 14; y++) {
            for (int x = 9; x <= 14; x++) {
                boolean isEye;
                if (s >= 4) {
                    // HD faces: look at 9 spots in the texel, so an eye that doesn't cover the exact centre still counts
                    int hits = 0;
                    for (int sy = 1; sy <= 3; sy++) for (int sx = 1; sx <= 3; sx++) {
                        int q = out.getPixel(x * s + sx * s / 4, y * s + sy * s / 4);
                        if (((q >>> 24) & 0xFF) != 0 && dist(q, skinTone) > 70 && (hairTone == null || dist(q, hairTone) > 45)) hits++;
                    }
                    isEye = hits >= 4;
                } else {
                    int p = out.getPixel(x * s + s / 2, y * s + s / 2);
                    isEye = ((p >>> 24) & 0xFF) != 0 && dist(p, skinTone) > 70 && (hairTone == null || dist(p, hairTone) > 45);
                }
                if (!isEye) continue;
                eye[x][y] = true;
                int half = x <= 11 ? 0 : 1;
                bottom[half] = Math.max(bottom[half], y);
            }
        }
        boolean changed = false;
        int skinArgb = 0xFF000000 | (skinTone[0] << 16) | (skinTone[1] << 8) | skinTone[2];
        if ((face & (EYES_CLOSED | WINK)) != 0) {
            // eyelids: the eye becomes skin with a thin lash line low in the eye (sub-texel on HD skins)
            for (int x = 9; x <= 14; x++) {
                int half = x <= 11 ? 0 : 1;
                if ((face & EYES_CLOSED) == 0 && half == 0) continue; // wink: only her left eye (right side of the face texture)
                for (int y = 11; y <= 14; y++) {
                    if (!eye[x][y]) continue;
                    fill(out, s, x, y, skinArgb);
                    if (y == bottom[half]) {
                        if (s >= 4) fillPart(out, s, x, y, 0.45f, 0.72f, 0xFF4A3438);
                        else fill(out, s, x, y, 0xFF4A3438);
                    }
                    changed = true;
                }
            }
        }
        if ((face & BLUSH) != 0) {
            // soft pink low on the cheeks, under the outer half of each eye and a little lower than the eyes, so it reads as blushing
            int row = Math.min(15, Math.max(bottom[0], bottom[1]) + 1);
            if (row < 12) row = 14;
            for (int x : new int[]{9, 10, 13, 14}) {
                for (int yy = row; yy <= Math.min(15, row + 1); yy++) {
                    int p = out.getPixel(x * s + s / 2, yy * s + s / 2);
                    if (dist(p, skinTone) > 60 || eye[x][yy]) continue;
                    float from = s >= 4 ? (yy == row ? 0.45f : 0f) : 0f, to = s >= 4 ? (yy == row ? 1f : 0.55f) : 1f;
                    if (s < 4 && yy != row + 1 && row < 15) continue; // low-res skins: one texel, a row lower
                    blendPart(out, s, x, yy, from, to, 0xFFFF8FA8, 0.32f);
                    changed = true;
                }
            }
        }
        if ((face & BLUSH) != 0 && s >= 4) {
            // anime blush lines: three little "///" strokes on each cheek (HD skins only)
            int row = Math.min(15, Math.max(bottom[0], bottom[1]) + 1);
            if (row < 12) row = 14;
            int top = row * s + Math.round(0.45f * s), bot = Math.min(16 * s, (row + 1) * s + Math.round(0.55f * s));
            for (int cx : new int[]{9, 13}) {
                for (int k = 0; k < 3; k++) {
                    int sx = cx * s + Math.round((2 + k * 5) * s / 8f);
                    int n = Math.round(s * 0.75f);
                    for (int i = 0; i < n; i++) {
                        int py = bot - 2 - i;
                        for (int t = 0; t < Math.max(1, s / 8 * 2) && py >= top; t++) {
                            int px = sx + i + t;
                            if (px >= (cx + 2) * s) continue;
                            int p = out.getPixel(px, py);
                            if (((p >>> 24) & 0xFF) == 0 || dist(p, skinTone) > 120) continue;
                            out.setPixel(px, py, 0xFFD44C6C);
                        }
                    }
                }
            }
        }
        return changed;
    }

    private static int[] average(NativeImage img, int s, int x0, int y0, int x1, int y1, int minLum) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            int p = img.getPixel(x * s + s / 2, y * s + s / 2);
            if (((p >>> 24) & 0xFF) == 0) continue;
            int pr = (p >> 16) & 0xFF, pg = (p >> 8) & 0xFF, pb = p & 0xFF;
            if ((pr + pg + pb) / 3 < minLum) continue;
            r += pr; g += pg; b += pb; n++;
        }
        return n == 0 ? null : new int[]{(int) (r / n), (int) (g / n), (int) (b / n)};
    }

    private static int dist(int p, int[] c) {
        return Math.abs(((p >> 16) & 0xFF) - c[0]) + Math.abs(((p >> 8) & 0xFF) - c[1]) + Math.abs((p & 0xFF) - c[2]);
    }

    /** Fills rows from..to (0-1) of a texel. */
    private static void fillPart(NativeImage img, int s, int x, int y, float from, float to, int argb) {
        int y0 = Math.round(from * s), y1 = Math.max(y0 + 1, Math.round(to * s));
        for (int dy = y0; dy < y1 && dy < s; dy++) for (int dx = 0; dx < s; dx++) img.setPixel(x * s + dx, y * s + dy, argb);
    }

    /** Tints rows from..to (0-1) of a texel toward a colour. */
    private static void blendPart(NativeImage img, int s, int x, int y, float from, float to, int argb, float amount) {
        int y0 = Math.round(from * s), y1 = Math.max(y0 + 1, Math.round(to * s));
        int tr = (argb >> 16) & 0xFF, tg = (argb >> 8) & 0xFF, tb = argb & 0xFF;
        for (int dy = y0; dy < y1 && dy < s; dy++) for (int dx = 0; dx < s; dx++) {
            int p = img.getPixel(x * s + dx, y * s + dy);
            int a = (p >>> 24) & 0xFF;
            if (a == 0) continue;
            int r = (int) (((p >> 16) & 0xFF) * (1 - amount) + tr * amount), g = (int) (((p >> 8) & 0xFF) * (1 - amount) + tg * amount), b = (int) ((p & 0xFF) * (1 - amount) + tb * amount);
            img.setPixel(x * s + dx, y * s + dy, (a << 24) | (r << 16) | (g << 8) | b);
        }
    }

    private static void fill(NativeImage img, int s, int x, int y, int argb) {
        for (int dy = 0; dy < s; dy++) for (int dx = 0; dx < s; dx++) img.setPixel(x * s + dx, y * s + dy, argb);
    }

    /**
     * Skins can ship their own closed eyes ("<skin>_eyes_closed.png", same size): copy its eye area (head front,
     * texels 8-15 x 11-15) for blinks and winks, then add the usual blush on top. Returns false if there's none.
     */
    private static boolean drawnFace(NativeImage out, Identifier skin, int face) {
        if ((face & (EYES_CLOSED | WINK)) == 0) return false;
        String path = skin.getPath();
        NativeImage closed = base(Identifier.fromNamespaceAndPath(skin.getNamespace(),
            path.endsWith(".png") ? path.substring(0, path.length() - 4) + "_eyes_closed.png" : path + "_eyes_closed"));
        if (closed == null || closed.getWidth() != out.getWidth() || closed.getHeight() != out.getHeight()) return false;
        int s = out.getWidth() / 64;
        int from = (face & EYES_CLOSED) != 0 ? 8 * s : 12 * s; // wink: only her left eye (right side of the face texture)
        for (int y = 11 * s; y < 16 * s; y++) for (int x = from; x < 16 * s; x++) out.setPixel(x, y, closed.getPixel(x, y));
        if ((face & BLUSH) != 0) paintFace(out, BLUSH);
        return true;
    }

    // her open eyes on the 128 grid of the head (4 px cells at 512): one row, four cells each, iris = dark + light pair
    private static final int EYE_ROW = 29, L0 = 18, R0 = 26;
    private static final int IRIS_DARK = 0x624236, IRIS_LIGHT = 0x946C5C, WHITE_EDGE = 0xE3D9D2, WHITE = 0xF0F0EE;

    /**
     * Moves her irises inside her eyes: 1 = to her right (image left), 2 = to her left (image right), 3 = straight ahead
     * into the distance. Only for her own eyes (checked by colour); false if these aren't them.
     */
    private static boolean applyGaze(NativeImage out, int gaze) {
        int c = out.getWidth() / 128;
        if (c < 1) return false;
        if (!near(cell(out, c, L0 + 2), IRIS_DARK) || !near(cell(out, c, L0 + 3), IRIS_LIGHT) || !near(cell(out, c, R0 + 1), IRIS_DARK)
            || !near(cell(out, c, R0), IRIS_LIGHT) || !near(cell(out, c, L0 + 1), WHITE)) return false;
        int left = gaze == 1 ? 0 : gaze == 2 ? 2 : 1;   // iris start inside the left eye's 4 cells (normal look: 2)
        int right = gaze == 1 ? 0 : gaze == 2 ? 2 : 1;  // ... and the right eye's (normal look: 0)
        for (int i = 0; i < 4; i++) {
            int lc = i == left ? IRIS_DARK : i == left + 1 ? IRIS_LIGHT : (i == 0 || i == 3 ? WHITE_EDGE : WHITE);
            int rc = i == right ? IRIS_LIGHT : i == right + 1 ? IRIS_DARK : (i == 0 || i == 3 ? WHITE_EDGE : WHITE);
            fillCell(out, c, L0 + i, lc);
            fillCell(out, c, R0 + i, rc);
        }
        return true;
    }

    /** True if this skin has her own eyes (so the EyeLayer can move her irises smoothly). */
    private static final Map<Identifier, Boolean> LIVE_EYES = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean liveEyes(Identifier skin) {
        Boolean known = LIVE_EYES.get(skin);
        if (known != null) return known;
        boolean v = liveEyesNow(skin);
        LIVE_EYES.put(skin, v);
        return v;
    }

    private static synchronized boolean liveEyesNow(Identifier skin) {
        NativeImage img = base(skin);
        if (img == null || img.getWidth() != img.getHeight() || img.getWidth() < 128) return false;
        int c = img.getWidth() / 128;
        return near(cell(img, c, L0 + 2), IRIS_DARK) && near(cell(img, c, L0 + 3), IRIS_LIGHT) && near(cell(img, c, R0 + 1), IRIS_DARK)
            && near(cell(img, c, R0), IRIS_LIGHT) && near(cell(img, c, L0 + 1), WHITE);
    }

    /** Where her eye cells are on the 128 grid: row, left eye's first column, right eye's first column. */
    public static final int EYE_GRID_ROW = EYE_ROW, EYE_GRID_L = L0, EYE_GRID_R = R0;
    /** Her irises' cells in her plain skin (dark, light) for each eye, on the 128 grid. */
    public static final int IRIS_L_DARK = L0 + 2, IRIS_L_LIGHT = L0 + 3, IRIS_R_LIGHT = R0, IRIS_R_DARK = R0 + 1;

    /** Paints her eyes as plain whites (each eye on its own, so a wink's closed eye is left alone). */
    private static boolean blankIrises(NativeImage out) {
        int c = out.getWidth() / 128;
        if (c < 1) return false;
        boolean any = false;
        if (near(cell(out, c, L0 + 2), IRIS_DARK) && near(cell(out, c, L0 + 1), WHITE)) {
            for (int i = 0; i < 4; i++) fillCell(out, c, L0 + i, i == 0 ? WHITE_EDGE : WHITE);
            any = true;
        }
        if (near(cell(out, c, R0 + 1), IRIS_DARK) && near(cell(out, c, R0 + 2), WHITE)) {
            for (int i = 0; i < 4; i++) fillCell(out, c, R0 + i, i == 3 ? WHITE_EDGE : WHITE);
            any = true;
        }
        return any;
    }

    private static int cell(NativeImage out, int c, int col) {
        return out.getPixel(col * c + c / 2, EYE_ROW * c + c / 2) & 0xFFFFFF;
    }

    private static void fillCell(NativeImage out, int c, int col, int rgb) {
        for (int y = EYE_ROW * c; y < EYE_ROW * c + c; y++)
            for (int x = col * c; x < col * c + c; x++) out.setPixel(x, y, 0xFF000000 | rgb);
    }

    private static boolean near(int a, int b) {
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF), dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF), db = (a & 0xFF) - (b & 0xFF);
        return Math.abs(dr) + Math.abs(dg) + Math.abs(db) < 40;
    }

    /** Hairstyle templates are 64x64, grey = hair (grey 200 = the hair colour itself), coloured pixels (ties) kept. */
    public static final java.util.List<String> HAIR_STYLES = java.util.List.of("original", "twintails", "ponytail", "bob", "straight", "layered", "waves", "long_layers");

    /**
     * Lays a hairstyle over the skin: her hat layer and the body's outer layer are cleared, then the template is
     * painted in the hair colour. "original" keeps her own hair and only recolours it. Her face is never touched,
     * apart from recolouring the fringe. False if nothing changed.
     */
    private static boolean applyHair(NativeImage out, String style, int color, int ends) {
        int w = out.getWidth(), h = out.getHeight();
        int s = Math.max(1, w / 64);
        // her own hair colour, from the top of her head
        int[] ref = average(out, s, 8, 0, 15, 7, 0);
        if (ref == null) return false;
        int cr = color >= 0 ? (color >> 16) & 0xFF : ref[0], cg = color >= 0 ? (color >> 8) & 0xFF : ref[1], cb = color >= 0 ? color & 0xFF : ref[2];
        if (style.equals("original") || !HAIR_STYLES.contains(style)) {
            if (color < 0) return false;
            float refLum = lum(ref[0], ref[1], ref[2]);
            if (refLum < 1) return false;
            for (int y = 0; y < h; y++) {
                int ty = y / s;
                for (int x = 0; x < w; x++) {
                    int tx = x / s;
                    int p = out.getPixel(x, y);
                    if (((p >>> 24) & 0xFF) == 0) continue;
                    boolean hair = (ty < 16 && tx >= 32) || (ty >= 32 && ty < 48 && tx >= 16 && tx < 40)
                        || (ty < 8 && tx >= 8 && tx < 16) || (ty >= 8 && ty < 16 && (tx < 8 || (tx >= 16 && tx < 32)));
                    if (!hair && ty >= 8 && ty < 16 && tx >= 8 && tx < 16) {
                        boolean fringe = ty < 11 || tx == 8 || tx == 15;
                        hair = fringe && dist(p, ref) < 115;
                    }
                    if (!hair) continue;
                    float k = lum((p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF) / refLum;
                    int c = ends < 0 ? (cr << 16) | (cg << 8) | cb : twoTone(color, ends, tx, ty);
                    out.setPixel(x, y, (p & 0xFF000000) | (clamp(((c >> 16) & 0xFF) * k) << 16) | (clamp(((c >> 8) & 0xFF) * k) << 8) | clamp((c & 0xFF) * k));
                }
            }
            return true;
        }
        NativeImage t = base(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/hair/" + style + ".png"));
        if (t == null) return false;
        int tw = t.getWidth(), th = t.getHeight();
        float refLum = lum(ref[0], ref[1], ref[2]);
        for (int y = 0; y < h; y++) {
            int ty = y / s;
            for (int x = 0; x < w; x++) {
                int tx = x / s;
                // clear her own hat-layer hair and the hair on her body's outer layer
                if ((ty < 16 && tx >= 32) || (ty >= 32 && ty < 48 && tx >= 16 && tx < 40)) out.setPixel(x, y, 0);
                boolean face = ty >= 8 && ty < 16 && tx >= 8 && tx < 16;
                if (face) {
                    // the fringe on her face takes the new colour too
                    int p = out.getPixel(x, y);
                    boolean fringe = (ty < 11 || tx == 8 || tx == 15) && dist(p, ref) < 115;
                    if (fringe && color >= 0 && refLum >= 1) {
                        float k = lum((p >> 16) & 0xFF, (p >> 8) & 0xFF, p & 0xFF) / refLum;
                        int c = ends < 0 ? (cr << 16) | (cg << 8) | cb : twoTone(color, ends, tx, ty);
                        out.setPixel(x, y, (p & 0xFF000000) | (clamp(((c >> 16) & 0xFF) * k) << 16) | (clamp(((c >> 8) & 0xFF) * k) << 8) | clamp((c & 0xFF) * k));
                    }
                    continue;
                }
                int tp = t.getPixel(x * tw / w, y * th / h);
                if (((tp >>> 24) & 0xFF) == 0) continue;
                int r = (tp >> 16) & 0xFF, g = (tp >> 8) & 0xFF, b = tp & 0xFF;
                if (Math.abs(r - g) < 3 && Math.abs(g - b) < 3) {
                    float k = r / 200f;
                    int c = ends < 0 ? (cr << 16) | (cg << 8) | cb : twoTone(color, ends, tx, ty);
                    r = clamp(((c >> 16) & 0xFF) * k);
                    g = clamp(((c >> 8) & 0xFF) * k);
                    b = clamp((c & 0xFF) * k);
                }
                out.setPixel(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
        }
        return true;
    }

    /**
     * Her hair's colours from the look ("RRGGBB", or two-tone "RRGGBB-RRGGBB": the roots, then the ends), as {colour,
     * ends}; -1 for none (her natural colour, or one colour all over).
     */
    public static int[] hairColors(String enc) {
        int[] out = {-1, -1};
        if (enc == null || enc.isEmpty()) return out;
        String[] f = enc.split("-");
        try {
            out[0] = Integer.parseInt(f[0], 16);
            if (f.length > 1 && f[1].length() == 6) out[1] = Integer.parseInt(f[1], 16);
        } catch (NumberFormatException e) {
            return new int[]{-1, -1};
        }
        return out;
    }

    /**
     * Two-tone hair: the roots' colour on the top of her head, blending down into the ends' colour by her jaw, and the
     * ends' colour all down the long strands on her back and shoulders (texel x, y on the 64 skin).
     */
    public static int twoTone(int roots, int ends, int tx, int ty) {
        float t;
        if (ty >= 32) t = 1f;                          // the strands on her body's outer layer: the ends
        else if (ty < 8) t = 0f;                        // the top of her head
        else t = Math.max(0f, Math.min(1f, (ty - 10.5f) / 4f)); // the sides and back of her head: roots, then the ends
        t = t * t * (3 - 2 * t);
        int r = Math.round(((roots >> 16) & 0xFF) * (1 - t) + ((ends >> 16) & 0xFF) * t);
        int g = Math.round(((roots >> 8) & 0xFF) * (1 - t) + ((ends >> 8) & 0xFF) * t);
        int b = Math.round((roots & 0xFF) * (1 - t) + (ends & 0xFF) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static float lum(int r, int g, int b) {
        return r * 0.3f + g * 0.59f + b * 0.11f;
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    private static Identifier bareOf(Identifier skin) {
        String path = skin.getPath();
        return Identifier.fromNamespaceAndPath(skin.getNamespace(), path.endsWith(".png") ? path.substring(0, path.length() - 4) + "_bare.png" : path + "_bare");
    }

    /** Inner-layer zones: 1 = chest (covered by tops), 2 = hips and legs (covered by bottoms), 0 = elsewhere. */
    private static int zone(int x, int y) {
        if (x >= 16 && x < 40 && y >= 16 && y < 32) {
            if (y < 20) return x < 28 ? 1 : 2;
            return y < 28 ? 1 : 2;
        }
        if (x < 16 && y >= 16 && y < 32) return 2;
        if (x >= 16 && x < 32 && y >= 48) return 2;
        return 0;
    }

    /** Head (both layers): her face and hair. */
    private static boolean isHead(int x, int y) {
        return y < 16;
    }

    /** The skin's outer layer (jacket, sleeves, pants legs), where her hair strands are. */
    private static boolean isOuterLayer(int x, int y) {
        if (y >= 32 && y < 48) return x < 56;           // right leg, jacket, right sleeve
        return y >= 48 && (x < 16 || x >= 48);          // left leg / left sleeve outer layers
    }

    private static NativeImage base(Identifier skin) {
        if (BASES.containsKey(skin)) return BASES.get(skin);
        NativeImage img = null;
        // your own edit of her skin (config/girlfriend-mod/skins/<name>.png) comes first
        java.nio.file.Path mine = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.file(skin);
        if (mine != null) {
            try (InputStream in = Files.newInputStream(mine)) {
                img = NativeImage.read(in);
                BASES.put(skin, img);
                return img;
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend clothes] could not read your skin {}", mine, e);
            }
        }
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(skin);
        if (res.isPresent()) {
            try (InputStream in = res.get().open()) {
                img = NativeImage.read(in);
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("[girlfriend clothes] could not read skin {}", skin, e);
            }
        }
        BASES.put(skin, img);
        return img;
    }

    /** A clothing template: resource packs / the mod first, then config/girlfriend-mod/clothes/&lt;name&gt;.png. */
    public static synchronized NativeImage template(String name) {
        if (TEMPLATES.containsKey(name)) return TEMPLATES.get(name);
        NativeImage img = null;
        Identifier id = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "textures/clothes/" + name.toLowerCase(Locale.ROOT) + ".png");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(id);
        try {
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    img = NativeImage.read(in);
                }
            } else {
                Path file = FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod").resolve("clothes").resolve(name + ".png");
                if (Files.isRegularFile(file)) {
                    try (InputStream in = Files.newInputStream(file)) {
                        img = NativeImage.read(in);
                    }
                }
            }
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[girlfriend clothes] could not read clothing texture {}", name, e);
        }
        TEMPLATES.put(name, img);
        return img;
    }

    public static synchronized void clear() {
        PENDING.clear();
        LAST.clear();
        LIVE_EYES.clear();
        for (Identifier id : CACHE.values()) {
            if (id.getNamespace().equals(GirlfriendMod.MOD_ID) && id.getPath().startsWith("dynamic/")) Minecraft.getInstance().getTextureManager().release(id);
        }
        CACHE.clear();
        for (NativeImage img : TEMPLATES.values()) if (img != null) img.close();
        TEMPLATES.clear();
        for (NativeImage img : BASES.values()) if (img != null) img.close();
        BASES.clear();
    }
}
