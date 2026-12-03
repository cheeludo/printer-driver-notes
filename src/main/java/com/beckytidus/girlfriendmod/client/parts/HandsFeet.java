package com.beckytidus.girlfriendmod.client.parts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

/**
 * Her hands and feet, shaped instead of the plain square ends of her arms and legs (FigureShapes.HANDS, "Pretty"):
 * <ul>
 * <li>an arm that slims to the wrist, a flatter hand that widens a little across the palm and tapers to the
 * fingertips, rounded corners, and a small thumb on the inner front edge;</li>
 * <li>a foot: the leg slims to the ankle, then the heel and the toes reaching forward with a rounded toe end
 * (worked into FigureModel.leg through {@link #foot});</li>
 * <li>nail polish (FigureShapes.NAILS) as small glossy nails on the fingertips, the thumb and the toes, only where
 * her hands or feet are bare (shoes, socks and gloves hide it).</li>
 * </ul>
 * Everything is textured from her own skin (and the outer layer), so clothes painted on her arms and legs follow the
 * shape. Model pixels like FigureModel: +x = her left, +y = DOWN, +z = BACK; the front faces -z. Arm space as the
 * game's slim arm: y -2 (shoulder) .. 10 (fingertips), 3 wide, 4 deep.
 */
@Environment(EnvType.CLIENT)
public final class HandsFeet {
    private HandsFeet() {
    }

    private static final int ROWS = 24;
    /** For tests: arms and feet drawn the shaped way, and nails drawn. */
    public static volatile long armsDrawn, legsDrawn, handNailsDrawn, toeNailsDrawn;

    private static float smooth(float a, float b, float x) {
        float t = Math.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    // ================================================================ the foot

    /**
     * The foot at leg row centre {@code yc} (0 hip .. 12 sole): {x pulled in each side, back pulled in, front pushed
     * forward, corner rounding}. The calf slims to the ankle round y 9.6, then the foot: a heel at the back and the toes
     * reaching ~1.5 pixels forward at the sole, rounded at the toe end.
     */
    public static float[] foot(float yc) {
        float ankle = smooth(8.0f, 9.6f, yc) * (1 - smooth(9.8f, 10.6f, yc));
        float footRows = smooth(9.9f, 11.2f, yc);
        float inX = 0.38f * ankle + 0.12f * footRows;
        float inBack = 0.5f * ankle + 0.05f * footRows;
        float toe = 1.6f * smooth(10.1f, 11.8f, yc);
        float round = yc > 10.1f ? 0.4f + 0.25f * smooth(10.6f, 11.8f, yc) : 0f;
        return new float[]{inX, inBack, toe, round};
    }

    /** Where the toes end at the sole (how far in front of the leg's front), for the nails. */
    static final float TOE_TIP = 1.6f * 0.99f;

    // ================================================================ the arm and hand

    /** The arm's half width and half depth at arm row centre {@code yc} (-2 shoulder .. 10 fingertips), and its corner. */
    static float[] arm(float yc) {
        float hw = 1.5f, hd = 2f;
        float wrist = smooth(4.2f, 7.1f, yc);                 // the forearm slims to the wrist
        hw -= 0.24f * wrist;
        hd -= 0.52f * wrist;
        float palm = smooth(7.2f, 8.3f, yc);                  // across the palm a touch wider, and flatter
        hw += 0.16f * palm;
        hd -= 0.3f * palm;
        float fingers = smooth(8.4f, 10f, yc);                // then the fingers taper to their tips
        hw -= 0.42f * fingers;
        hd -= 0.3f * fingers;
        float corner = 0.32f + 0.2f * smooth(6.5f, 9.5f, yc);
        return new float[]{hw, hd, Math.min(corner, Math.min(hw, hd) * 0.85f)};
    }

    /**
     * One shaped arm in the arm bone's space. side: -1 her right arm, +1 her left. outer: the sleeve layer (a quarter
     * pixel out, like the game's). The base and the outer layer take the same shape.
     */
    public static void arm(PoseStack.Pose pose, VertexConsumer vc, int side, boolean outer, int light, int overlay) {
        float in = outer ? 0.25f : 0f;
        int U = side < 0 ? 40 : (outer ? 48 : 32), V = side < 0 ? (outer ? 32 : 16) : 48;
        float cx = side < 0 ? -0.5f : 0.5f;
        Vector3f n = new Vector3f();
        // one smooth surface: each row slants from its top outline to its bottom one (no steps)
        for (int k = 0; k < ROWS; k++) {
            float y0 = -2 + 12f * k / ROWS, y1 = -2 + 12f * (k + 1) / ROWS;
            float[] A = armOutline(cx, y0, in), B = armOutline(cx, y1, in);
            float yy0 = k == 0 ? y0 - in : y0, yy1 = k == ROWS - 1 ? y1 + in : y1;
            frustum(pose, vc, n, light, overlay, A, B, yy0, yy1, U, 4, 3, V + 4 + (y0 + 2), V + 4 + (y1 + 2));
            if (k == 0) FigureModel.quad(pose, vc, n, light, overlay, 0, -1, 0, A[0], yy0, A[3], A[1], yy0, A[3], A[1], yy0, A[2], A[0], yy0, A[2], U + 4, V, U + 7, V, U + 7, V + 4, U + 4, V + 4);
            if (k == ROWS - 1) octagonCap(pose, vc, n, light, overlay, yy1, B[0], B[1], B[2], B[3], B[4], U + 7, V, U + 10, V + 4);
        }
        if (!outer) thumb(pose, vc, n, side, U, V, light, overlay);
        armsDrawn++;
    }

    private static float[] armOutline(float cx, float y, float in) {
        float[] a = arm(Math.clamp(y, -2f, 10f));
        return new float[]{cx - a[0] - in, cx + a[0] + in, -a[1] - in, a[1] + in, a[2]};
    }

    /** The thumb's box, in arm space: {x0, x1, y0, y1, z0, z1}. On the inner front edge of the hand (towards her body). */
    static float[] thumbBox(int side) {
        float cx = side < 0 ? -0.5f : 0.5f;
        float[] a = arm(8.0f);
        // her right arm is on her right (-x): her body, and the thumb's side, is +x of it
        float edge = side < 0 ? cx + a[0] : cx - a[0];
        // (pointing forward, the way a hanging hand's thumb does, only a little past the edge: not into her hip)
        float x0 = side < 0 ? edge - 0.6f : edge - 0.15f, x1 = side < 0 ? edge + 0.15f : edge + 0.6f;
        return new float[]{x0, x1, 7.3f, 9.0f, -a[1] - 0.55f, -a[1] + 0.45f};
    }

    private static void thumb(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int side, int U, int V, int light, int overlay) {
        float[] b = thumbBox(side);
        // skin from the front of the hand (a pixel of it), so it matches her hand (and a glove, if she has one painted)
        float u0 = U + 5, u1 = U + 5.6f, t0 = V + 4 + 9.6f, t1 = V + 4 + 10.4f;
        box(pose, vc, n, light, overlay, b[0], b[1], b[2], b[3], b[4], b[5], u0, t0, u1, t1);
    }

    // ================================================================ nails

    /**
     * Polished nails: three on each hand's fingertips (on the front), one on the thumb, and five on each foot's toes
     * (a bigger one for the big toe, on the inside). {@code hands}/{@code feet}: only where they're bare.
     * {@code legPose}: called once per limb, in that limb's space. rgb: the polish.
     */
    public static void handNails(PoseStack.Pose pose, VertexConsumer vc, int side, int rgb, int light, int overlay) {
        Vector3f n = new Vector3f();
        float cx = side < 0 ? -0.5f : 0.5f;
        float[] a = arm(9.6f);
        // (across the flat front only, not out over the rounded corners)
        float half = a[0] - a[2] * 0.75f, each = (2 * half - 2 * 0.12f) / 3;
        float z = -a[1] - 0.04f;
        for (int i = 0; i < 3; i++) {
            float x0 = cx - half + i * (each + 0.12f);
            nail(pose, vc, n, light, overlay, rgb, x0, x0 + each, 9.25f, 9.9f, z);
        }
        float[] t = thumbBox(side);
        nail(pose, vc, n, light, overlay, rgb, t[0] + 0.15f, t[1] - 0.15f, 8.35f, 8.95f, t[4] - 0.04f);
        handNailsDrawn++;
    }

    /** The toenails, in the leg's space (the leg's front is at z -2 before the toes reach forward). */
    public static void toeNails(PoseStack.Pose pose, VertexConsumer vc, int side, int rgb, int light, int overlay) {
        Vector3f n = new Vector3f();
        float[] f = foot(11.75f);
        float x0 = -2 + f[0] + f[3] * 0.8f, x1 = 2 - f[0] - f[3] * 0.8f, z = -2 - f[2] - 0.04f;
        // the big toe on the inside (her right foot's inside is +x)
        boolean bigRight = side < 0;
        float span = x1 - x0, big = span * 0.3f, small = (span - big - 4 * 0.08f) / 4;
        float x = x0;
        for (int i = 0; i < 5; i++) {
            boolean isBig = bigRight ? i == 4 : i == 0;
            float wdt = isBig ? big : small;
            // (on the toe end's last row only: the rows above it step back, a nail across them would float)
            float top = isBig ? 11.5f : 11.56f;
            nail(pose, vc, n, light, overlay, rgb, x, x + wdt, top, 11.94f, z);
            x += wdt + 0.08f;
        }
        toeNailsDrawn++;
    }

    private static void nail(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int rgb, float x0, float x1, float y0, float y1, float z) {
        int col = 0xFF000000 | rgb;
        // a glossy line along the top (lighter)
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        int hi = 0xFF000000 | Math.min(255, r + 70) << 16 | Math.min(255, g + 70) << 8 | Math.min(255, b + 70);
        float yMid = y0 + (y1 - y0) * 0.3f;
        flat(pose, vc, n, light, overlay, hi, x0, x1, y0, yMid, z);
        flat(pose, vc, n, light, overlay, col, x0, x1, yMid, y1, z);
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int argb, float x0, float x1, float y0, float y1, float z) {
        pose.transformNormal(0, 0, -1, n);
        n.normalize();
        v(pose, vc, n, light, overlay, argb, x1, y0, z, 1, 0);
        v(pose, vc, n, light, overlay, argb, x0, y0, z, 0, 0);
        v(pose, vc, n, light, overlay, argb, x0, y1, z, 0, 1);
        v(pose, vc, n, light, overlay, argb, x1, y1, z, 1, 1);
    }

    private static void v(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int argb, float x, float y, float z, float u, float vv) {
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(argb).setUv(u, vv).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }

    // ================================================================ bare or covered

    private static final java.util.Map<net.minecraft.resources.Identifier, int[]> BARE = new java.util.HashMap<>();

    /**
     * Are her hands / her feet bare on this skin (the fronts of her fingertips and toes the colour of her face, with
     * nothing on the outer layer over them)? {hands, feet} as 1/0. Worked out once per texture (and again while it's
     * not painted yet).
     */
    public static int[] bare(net.minecraft.resources.Identifier tex) {
        int[] known = BARE.get(tex);
        if (known != null) return known;
        int[] r = {0, 0};
        try {
            var mc = net.minecraft.client.Minecraft.getInstance();
            var t = mc.getTextureManager().getTexture(tex);
            com.mojang.blaze3d.platform.NativeImage img = null, own = null;
            if (t instanceof net.minecraft.client.renderer.texture.DynamicTexture dt && dt.getPixels() != null) img = dt.getPixels();
            else {
                // a skin straight from the mod's files (her, undressed): read the picture itself
                var res = mc.getResourceManager().getResource(tex);
                if (res.isPresent()) try (var in = res.get().open()) {
                    own = com.mojang.blaze3d.platform.NativeImage.read(in);
                    img = own;
                }
            }
            if (img != null) {
                int k = Math.max(1, img.getWidth() / 64);
                int[] face = skinTone(img, k);
                // fingertips: the bottom pixel row of each arm's front (right arm 44..47, left arm 36..39)
                boolean hands = skin(img, k, 44, 31, 47, face) && skin(img, k, 36, 63, 39, face) && clear(img, k, 44, 47, 47) && clear(img, k, 52, 63, 55);
                // toes: the bottom pixel row of each leg's front (right 4..8, left 20..24), nothing on the outer layer
                boolean feet = skin(img, k, 4, 31, 8, face) && skin(img, k, 20, 63, 24, face) && clear(img, k, 4, 47, 8) && clear(img, k, 4, 63, 8);
                r = new int[]{hands ? 1 : 0, feet ? 1 : 0};
                if (own != null) own.close();
            } else return r; // not painted yet: ask again later
        } catch (Exception ignored) {
        }
        if (BARE.size() > 256) BARE.clear();
        BARE.put(tex, r);
        return r;
    }

    private static boolean skin(com.mojang.blaze3d.platform.NativeImage img, int k, int x0, int y, int x1, int[] face) {
        int[] c = FigureModel.avg(img, x0 * k, y * k, x1 * k, (y + 1) * k);
        return Math.abs(c[0] - face[0]) + Math.abs(c[1] - face[1]) + Math.abs(c[2] - face[2]) < 75;
    }

    /**
     * Her skin's colour: the commonest light colour on her face (eyes, brows, lips and hair round the edge are the
     * smaller part of it). An average of a corner of the face once caught her hair instead.
     */
    static int[] skinTone(com.mojang.blaze3d.platform.NativeImage img, int k) {
        java.util.Map<Integer, long[]> buckets = new java.util.HashMap<>();
        for (int y = 8 * k; y < 16 * k && y < img.getHeight(); y++)
            for (int x = 8 * k; x < 16 * k && x < img.getWidth(); x++) {
                int c = img.getPixel(x, y);
                if ((c >>> 24) < 128) continue;
                int r = c >> 16 & 0xFF, g = c >> 8 & 0xFF, b = c & 0xFF;
                if (r + g + b < 240) continue;
                long[] acc = buckets.computeIfAbsent((r / 24) << 16 | (g / 24) << 8 | b / 24, q -> new long[4]);
                acc[0] += r;
                acc[1] += g;
                acc[2] += b;
                acc[3]++;
            }
        long[] best = null;
        for (long[] acc : buckets.values()) if (best == null || acc[3] > best[3]) best = acc;
        return best == null ? new int[]{-999, -999, -999} : new int[]{(int) (best[0] / best[3]), (int) (best[1] / best[3]), (int) (best[2] / best[3])};
    }

    /** Nothing (or next to nothing) painted on the outer layer over this row. */
    private static boolean clear(com.mojang.blaze3d.platform.NativeImage img, int k, int x0, int y, int x1) {
        int solid = 0, all = 0;
        for (int yy = y * k; yy < (y + 1) * k && yy < img.getHeight(); yy++)
            for (int xx = x0 * k; xx < x1 * k && xx < img.getWidth(); xx++) {
                all++;
                if ((img.getPixel(xx, yy) >>> 24) >= 128) solid++;
            }
        return all == 0 || solid * 4 < all;
    }

    // ================================================================ shapes

    /** One row of a rounded box: four sides and four cut corners, textured like a box of depth d and width w. */
    static void ring(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x0, float x1, float z0, float z1, float yy0, float yy1,
                     float c, int U, int d, int w, float v0, float v1) {
        float dd = 0.7071f;
        float cu = w * c / Math.max(0.01f, x1 - x0), cw = d * c / Math.max(0.01f, z1 - z0);
        float F = U + d, R = U + d + w, B = U + 2 * d + w, E = U + 2 * d + 2 * w;
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, -1, x0 + c, yy0, z0, x1 - c, yy0, z0, x1 - c, yy1, z0, x0 + c, yy1, z0, F + cu, v0, R - cu, v0, R - cu, v1, F + cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, 1, x1 - c, yy0, z1, x0 + c, yy0, z1, x0 + c, yy1, z1, x1 - c, yy1, z1, B + cu, v0, E - cu, v0, E - cu, v1, B + cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -1, 0, 0, x0, yy0, z1 - c, x0, yy0, z0 + c, x0, yy1, z0 + c, x0, yy1, z1 - c, U + cw, v0, F - cw, v0, F - cw, v1, U + cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 1, 0, 0, x1, yy0, z0 + c, x1, yy0, z1 - c, x1, yy1, z1 - c, x1, yy1, z0 + c, R + cw, v0, B - cw, v0, B - cw, v1, R + cw, v1);
        if (c <= 0.001f) return;
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, -dd, x0, yy0, z0 + c, x0 + c, yy0, z0, x0 + c, yy1, z0, x0, yy1, z0 + c, F - cw, v0, F + cu, v0, F + cu, v1, F - cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, -dd, x1 - c, yy0, z0, x1, yy0, z0 + c, x1, yy1, z0 + c, x1 - c, yy1, z0, R - cu, v0, R + cw, v0, R + cw, v1, R - cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, dd, x1, yy0, z1 - c, x1 - c, yy0, z1, x1 - c, yy1, z1, x1, yy1, z1 - c, B - cw, v0, B + cu, v0, B + cu, v1, B - cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, dd, x0 + c, yy0, z1, x0, yy0, z1 - c, x0, yy1, z1 - c, x0 + c, yy1, z1, E - cu, v0, E, v0, E, v1, E - cu, v1);
    }

    /**
     * One row of a rounded shape whose outline changes from top {@code A} to bottom {@code B} (each {x0, x1, z0, z1,
     * corner}): four slanted sides and four cut corners, textured like a box of depth d and width w (the corners take
     * their share of the texture from the row's middle).
     */
    static void frustum(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float[] A, float[] B, float yy0, float yy1,
                        int U, int d, int w, float v0, float v1) {
        float dd = 0.7071f;
        float xw = (A[1] - A[0] + B[1] - B[0]) / 2, zw = (A[3] - A[2] + B[3] - B[2]) / 2, c = (A[4] + B[4]) / 2;
        float cu = w * c / Math.max(0.01f, xw), cw = d * c / Math.max(0.01f, zw);
        float F = U + d, R = U + d + w, Bk = U + 2 * d + w, E = U + 2 * d + 2 * w;
        float ax0 = A[0], ax1 = A[1], az0 = A[2], az1 = A[3], ac = A[4], bx0 = B[0], bx1 = B[1], bz0 = B[2], bz1 = B[3], bc = B[4];
        // front, back, -x side, +x side
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, -1, ax0 + ac, yy0, az0, ax1 - ac, yy0, az0, bx1 - bc, yy1, bz0, bx0 + bc, yy1, bz0, F + cu, v0, R - cu, v0, R - cu, v1, F + cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, 1, ax1 - ac, yy0, az1, ax0 + ac, yy0, az1, bx0 + bc, yy1, bz1, bx1 - bc, yy1, bz1, Bk + cu, v0, E - cu, v0, E - cu, v1, Bk + cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -1, 0, 0, ax0, yy0, az1 - ac, ax0, yy0, az0 + ac, bx0, yy1, bz0 + bc, bx0, yy1, bz1 - bc, U + cw, v0, F - cw, v0, F - cw, v1, U + cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 1, 0, 0, ax1, yy0, az0 + ac, ax1, yy0, az1 - ac, bx1, yy1, bz1 - bc, bx1, yy1, bz0 + bc, R + cw, v0, Bk - cw, v0, Bk - cw, v1, R + cw, v1);
        // the cut corners: front-left, front-right, back-right, back-left
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, -dd, ax0, yy0, az0 + ac, ax0 + ac, yy0, az0, bx0 + bc, yy1, bz0, bx0, yy1, bz0 + bc, F - cw, v0, F + cu, v0, F + cu, v1, F - cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, -dd, ax1 - ac, yy0, az0, ax1, yy0, az0 + ac, bx1, yy1, bz0 + bc, bx1 - bc, yy1, bz0, R - cu, v0, R + cw, v0, R + cw, v1, R - cu, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, dd, ax1, yy0, az1 - ac, ax1 - ac, yy0, az1, bx1 - bc, yy1, bz1, bx1, yy1, bz1 - bc, Bk - cw, v0, Bk + cu, v0, Bk + cu, v1, Bk - cw, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, dd, ax0 + ac, yy0, az1, ax0, yy0, az1 - ac, bx0, yy1, bz1 - bc, bx0 + bc, yy1, bz1, E - cu, v0, E, v0, E, v1, E - cu, v1);
    }

    /** The flat end under the fingertips: the rounded outline, all of it (base and outer layer). */
    private static void octagonCap(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float y, float x0, float x1, float z0, float z1, float c,
                                   float u0, float v0, float u1, float v1) {
        FigureModel.octagon(pose, vc, n, light, overlay, 1, y, x0, x1, z0, z1, c, u0, v0, u1, v1);
    }

    /** A small box (all six sides) with one patch of texture. */
    static void box(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x0, float x1, float y0, float y1, float z0, float z1,
                    float u0, float v0, float u1, float v1) {
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, 1, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -1, 0, 0, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, u0, v0, u1, v0, u1, v1, u0, v1);
    }
}
