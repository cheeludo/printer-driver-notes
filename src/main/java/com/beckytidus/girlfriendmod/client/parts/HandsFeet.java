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
    public static volatile long armsDrawn, legsDrawn, toesDrawn, handNailsDrawn, toeNailsDrawn, jewelryDrawn;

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
        // a slender ankle, a narrow foot, and on her toes: the heel lifted off the ground (the lowest rows are only the
        // ball of the foot and the toes), as if in invisible heels
        // (slimmer again: "the feet seem a bit chubby": a narrower ankle and foot, a low instep, only the bottom of the
        // foot reaching forward)
        float ankle = smooth(7.2f, 9.4f, yc) * (1 - smooth(9.9f, 10.8f, yc));
        float footRows = smooth(9.9f, 11.2f, yc);
        float inX = 0.8f * ankle + 0.68f * footRows;
        float heelUp = TIPTOE * smooth(10.2f, 12.0f, yc);
        float inBack = 0.75f * ankle + 0.1f * footRows + heelUp;
        float toe = TOE_BODY * smooth(10.6f, 11.9f, yc);
        float round = yc > 10.1f ? 0.45f + 0.3f * smooth(10.6f, 11.8f, yc) : 0f;
        return new float[]{inX, inBack, toe, round};
    }

    /** How far her heel is lifted: how much of the foot's back the lowest rows leave out (she's on her toes). */
    static final float TIPTOE = 1.6f;

    /** How far the ball of the foot reaches in front of the leg at the sole; the toes go on from there. */
    static final float TOE_BODY = 1.0f;
    /** The toes from the inside out (big toe first): how far each reaches past the ball of the foot. */
    static final float[] TOE_LEN = {0.66f, 0.58f, 0.52f, 0.46f, 0.38f};

    /**
     * The toes of one foot, in the leg's space, big toe first: {x0, x1, zBack, zFront, yTop, yBottom} each. Side by
     * side across the front of the foot with small gaps, the big toe on the inside (her right foot's inside is +x).
     */
    public static float[][] toes(int side) {
        float[] f = foot(11.75f);
        // (a slender front: the toes close together, the big toe a little apart from the rest)
        float x0 = -2 + f[0] + f[3] * 0.3f, x1 = 2 - f[0] - f[3] * 0.3f, gap = 0.06f, bigGap = 0.1f;
        float span = x1 - x0, big = span * 0.28f, small = (span - big - bigGap - 3 * gap) / 4;
        float[][] out = new float[5][];
        float x = side < 0 ? x1 : x0; // start at the inside
        for (int i = 0; i < 5; i++) {
            float w = i == 0 ? big : small;
            float a = side < 0 ? x - w : x, b = side < 0 ? x : x + w;
            float yTop = i == 0 ? 11.35f : 11.47f + 0.03f * i; // (small, low toes: not chubby)
            float ball = -2 - foot(yTop + 0.2f)[2];
            out[i] = new float[]{a, b, ball + 0.3f, -2 - TOE_BODY - TOE_LEN[i], yTop, 12f};
            float g = i == 0 ? bigGap : gap;
            x = side < 0 ? a - g : b + g;
        }
        return out;
    }

    /**
     * Where the fingers' and toes' skin comes from, in the last pixel row of the hand / foot: the middle of it (the
     * edges of her skin's pixels carry dark lines, which once capped every toe in brown).
     */
    static final float[] PATCH = {11.3f, 11.7f};

    /** How much of a toe's length its very top keeps (a thin edge: a flat lid came out dark on every toe). */
    static final float TOE_LID = 0.12f;

    /** The hand's knuckles: the palm ends here and the fingers go on. */
    static final float KNUCKLES = 8.5f;
    /** The fingers from the inside out (index first, by the thumb): their lengths past the knuckles. */
    static final float[] FINGER_LEN = {1.3f, 1.5f, 1.4f, 1.1f};

    /**
     * The fingers of one hand, in arm space, index first: {x0, x1, zFront, zBack, yTop, yTip} each. Side by side
     * across the hand with small gaps, the index finger next to the thumb (on the inner side).
     */
    public static float[][] fingers(int side) {
        float cx = side < 0 ? -0.5f : 0.5f;
        float[] a = arm(KNUCKLES);
        // slim, round fingers (as deep as they're wide), side by side across the hand with small gaps
        float hx0 = cx - a[0] + 0.06f, hx1 = cx + a[0] - 0.06f, gap = 0.07f;
        float w = (hx1 - hx0 - 3 * gap) / 4;
        float[][] out = new float[4][];
        float x = side < 0 ? hx1 : hx0;
        for (int i = 0; i < 4; i++) {
            float x0 = side < 0 ? x - w : x, x1 = side < 0 ? x : x + w;
            float zc = -a[1] * 0.1f;
            out[i] = new float[]{x0, x1, zc - w * 0.52f, zc + w * 0.52f, KNUCKLES - 0.2f, KNUCKLES + FINGER_LEN[i]};
            x = side < 0 ? x0 - gap : x1 + gap;
        }
        return out;
    }

    // ================================================================ the arm and hand

    /** The arm's half width and half depth at arm row centre {@code yc} (-2 shoulder .. 10 fingertips), and its corner. */
    static float[] arm(float yc) {
        float hw = 1.5f, hd = 2f;
        float wrist = smooth(3.8f, 7.0f, yc);                 // the forearm slims to a slender wrist
        hw -= 0.42f * wrist;
        hd -= 1.08f * wrist;
        float palm = smooth(7.1f, 8.2f, yc);                  // the hand: a touch wider than the wrist, and thin
        hw += 0.1f * palm;
        hd -= 0.32f * palm;
        float fingers = smooth(8.4f, 10f, yc);                // (past the knuckles: the fingers' taper)
        hw -= 0.22f * fingers;
        hd -= 0.08f * fingers;
        float corner = 0.36f + 0.16f * smooth(6.5f, 9.5f, yc);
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
        // one smooth surface down to the knuckles: each row slants from its top outline to its bottom one (no steps)
        int rows = Math.round((KNUCKLES + 2) * 2); // half a pixel each
        for (int k = 0; k < rows; k++) {
            float y0 = -2 + 0.5f * k, y1 = -2 + 0.5f * (k + 1);
            float[] A = armOutline(cx, y0, in), B = armOutline(cx, y1, in);
            float yy0 = k == 0 ? y0 - in : y0, yy1 = y1;
            frustum(pose, vc, n, light, overlay, A, B, yy0, yy1, U, 4, 3, V + 4 + (y0 + 2), V + 4 + (y1 + 2));
            if (k == 0) FigureModel.quad(pose, vc, n, light, overlay, 0, -1, 0, A[0], yy0, A[3], A[1], yy0, A[3], A[1], yy0, A[2], A[0], yy0, A[2], U + 4, V, U + 7, V, U + 7, V + 4, U + 4, V + 4);
            if (k == rows - 1) octagonCap(pose, vc, n, light, overlay, yy1, B[0], B[1], B[2], B[3], B[4], U + 7, V, U + 10, V + 4);
        }
        if (!outer) {
            thumb(pose, vc, n, side, U, V, light, overlay);
            // the fingers, each its own: tapering to a rounded tip, skin from the front of the hand where it sits
            float[] a = arm(KNUCKLES);
            float hx0 = cx - a[0], span = 2 * a[0];
            for (float[] f : fingers(side)) {
                // (from the middle of the hand's last pixel row: the edges of her skin's pixels carry dark lines)
                float um = U + 4 + 3 * ((f[0] + f[1]) / 2 - hx0) / span, uh = Math.min(0.3f, 1.5f * (f[1] - f[0]) / span);
                digit(pose, vc, n, light, overlay, f[0], f[1], f[2], f[3], f[4], f[5], true, um - uh, um + uh, V + 4 + PATCH[0], V + 4 + PATCH[1]);
            }
        }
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
        float x0 = side < 0 ? edge - 0.42f : edge - 0.08f, x1 = side < 0 ? edge + 0.08f : edge + 0.42f;
        return new float[]{x0, x1, 7.4f, 8.9f, -a[1] - 0.42f, -a[1] + 0.12f};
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
        for (float[] f : fingers(side)) {
            float len = f[5] - f[4], w = f[1] - f[0];
            float[] o = digitOutline(f[0], f[1], f[2], f[3], 0.62f, true);
            nail(pose, vc, n, light, overlay, rgb, o[0] + w * 0.16f, o[1] - w * 0.16f, f[4] + len * 0.62f, f[4] + len * 0.9f, o[2] - 0.03f);
        }
        float[] t = thumbBox(side);
        nail(pose, vc, n, light, overlay, rgb, t[0] + 0.15f, t[1] - 0.15f, 8.35f, 8.95f, t[4] - 0.04f);
        handNailsDrawn++;
    }

    /** The toenails, in the leg's space: one on the front of each toe, the big toe's the biggest. */
    public static void toeNails(PoseStack.Pose pose, VertexConsumer vc, int side, int rgb, int light, int overlay) {
        Vector3f n = new Vector3f();
        for (float[] t : toes(side)) {
            float w = t[1] - t[0];
            float ya = t[4] + 0.3f, yb = 11.75f;
            float[] o = digitOutline(t[0], t[1], t[3], t[2], 1f, false);
            // in four pieces down the toe's sloping front (one flat nail cut into the curve and showed only its rim)
            for (int k = 0; k < 4; k++) {
                float y0 = ya + (yb - ya) * k / 4, y1 = ya + (yb - ya) * (k + 1) / 4;
                nailPiece(pose, vc, n, light, overlay, k == 0 ? lighter(rgb) : rgb, o[0] + w * 0.16f, o[1] - w * 0.16f, y0, y1, toeFront(t, y0) - 0.05f, toeFront(t, y1) - 0.05f);
            }
        }
        toeNailsDrawn++;
    }
    private static void nail(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int rgb, float x0, float x1, float y0, float y1, float z) {
        nail(pose, vc, n, light, overlay, rgb, x0, x1, y0, y1, z, z);
    }

    /** A nail on a sloping front: at zTop where it starts (y0), zBottom where it ends (y1). */
    private static void nail(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int rgb, float x0, float x1, float y0, float y1, float zTop, float zBottom) {
        int col = 0xFF000000 | rgb;
        // a glossy line along the top (lighter)
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        int hi = 0xFF000000 | Math.min(255, r + 70) << 16 | Math.min(255, g + 70) << 8 | Math.min(255, b + 70);
        float yMid = y0 + (y1 - y0) * 0.3f, zMid = zTop + (zBottom - zTop) * 0.3f;
        flat(pose, vc, n, light, overlay, hi, x0, x1, y0, yMid, zTop, zMid);
        flat(pose, vc, n, light, overlay, col, x0, x1, yMid, y1, zMid, zBottom);
    }

    private static int lighter(int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        return Math.min(255, r + 70) << 16 | Math.min(255, g + 70) << 8 | Math.min(255, b + 70);
    }

    private static void nailPiece(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int rgb, float x0, float x1, float y0, float y1, float z0, float z1) {
        flat(pose, vc, n, light, overlay, 0xFF000000 | rgb, x0, x1, y0, y1, z0, z1);
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int argb, float x0, float x1, float y0, float y1, float z0, float z1) {
        pose.transformNormal(0, 0, -1, n);
        n.normalize();
        v(pose, vc, n, light, overlay, argb, x1, y0, z0, 1, 0);
        v(pose, vc, n, light, overlay, argb, x0, y0, z0, 0, 0);
        v(pose, vc, n, light, overlay, argb, x0, y1, z1, 0, 1);
        v(pose, vc, n, light, overlay, argb, x1, y1, z1, 1, 1);
    }

    private static void v(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int argb, float x, float y, float z, float u, float vv) {
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(argb).setUv(u, vv).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }

    // ================================================================ jewelry

    /** Where the bracelet sits on the wrist, the anklet on the ankle, and the ring on the ring finger (along it). */
    static final float BRACELET_Y = 6.75f, ANKLET_Y = 9.45f, RING_T = 0.22f;

    /** The bracelet's outline round the wrist: a little bigger than the wrist all round, {x0, x1, z0, z1, corner}. */
    static float[] braceletOutline(int side) {
        float cx = side < 0 ? -0.5f : 0.5f;
        float[] a = armOutline(cx, BRACELET_Y, 0.14f);
        a[4] = Math.min(a[4] + 0.1f, Math.min(a[1] - a[0], a[3] - a[2]) * 0.45f);
        return a;
    }

    /** The ring's outline round the ring finger (the third from the thumb). */
    static float[] ringOutline(int side) {
        float[] f = fingers(side)[2];
        float[] o = digitOutline(f[0], f[1], f[2], f[3], RING_T, true);
        o[0] -= 0.07f;
        o[1] += 0.07f;
        o[2] -= 0.07f;
        o[3] += 0.07f;
        o[4] = Math.min(o[4] + 0.05f, Math.min(o[1] - o[0], o[3] - o[2]) * 0.45f);
        return o;
    }

    /** A bracelet on the wrist and a ring on the ring finger, in arm space (rgb: gold, silver...). */
    public static void handJewelry(PoseStack.Pose pose, VertexConsumer vc, int side, int rgb, int light, int overlay) {
        Vector3f n = new Vector3f();
        band(pose, vc, n, light, overlay, braceletOutline(side), BRACELET_Y - 0.22f, BRACELET_Y + 0.22f, rgb);
        float[] f = fingers(side)[2];
        float y = f[4] + (f[5] - f[4]) * RING_T;
        band(pose, vc, n, light, overlay, ringOutline(side), y - 0.14f, y + 0.14f, rgb);
        jewelryDrawn++;
    }

    /** A thin anklet round the ankle, in the leg's space (needs her figure for the ankle's outline). */
    public static void anklet(PoseStack.Pose pose, VertexConsumer vc, FigureModel.Shape s, int side, int rgb, int light, int overlay) {
        Vector3f n = new Vector3f();
        float[] o = FigureModel.legOutline(s, side, ANKLET_Y, 0.12f);
        o[4] = Math.min(o[4] + 0.1f, Math.min(o[1] - o[0], o[3] - o[2]) * 0.45f);
        band(pose, vc, n, light, overlay, o, ANKLET_Y - 0.13f, ANKLET_Y + 0.13f, rgb);
        jewelryDrawn++;
    }

    /** A band round an outline from y0 to y1: its eight sides, a bright top edge, and its top and bottom rims. */
    private static void band(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float[] o, float y0, float y1, int rgb) {
        int col = 0xFF000000 | rgb, hi = 0xFF000000 | lighter(rgb);
        float ym = y0 + (y1 - y0) * 0.4f;
        float x0 = o[0], x1 = o[1], z0 = o[2], z1 = o[3], c = o[4];
        float[][] ring = {{x0 + c, z0}, {x1 - c, z0}, {x1, z0 + c}, {x1, z1 - c}, {x1 - c, z1}, {x0 + c, z1}, {x0, z1 - c}, {x0, z0 + c}};
        for (int i = 0; i < 8; i++) {
            float[] a = ring[i], b = ring[(i + 1) % 8];
            float ex = b[0] - a[0], ez = b[1] - a[1], len = (float) Math.sqrt(ex * ex + ez * ez);
            if (len < 1e-4f) continue;
            // outward: the edge turned a quarter (the ring goes clockwise seen from above in these axes)
            float nx = ez / len, nz = -ex / len;
            side(pose, vc, n, light, overlay, hi, a, b, y0, ym, nx, nz);
            side(pose, vc, n, light, overlay, col, a, b, ym, y1, nx, nz);
        }
    }

    private static void side(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int argb, float[] a, float[] b, float y0, float y1, float nx, float nz) {
        pose.transformNormal(nx, 0, nz, n);
        n.normalize();
        // both faces (so it shows however it's turned): one way round, then the other
        v(pose, vc, n, light, overlay, argb, a[0], y0, a[1], 0, 0);
        v(pose, vc, n, light, overlay, argb, b[0], y0, b[1], 1, 0);
        v(pose, vc, n, light, overlay, argb, b[0], y1, b[1], 1, 1);
        v(pose, vc, n, light, overlay, argb, a[0], y1, a[1], 0, 1);
        v(pose, vc, n, light, overlay, argb, a[0], y1, a[1], 0, 1);
        v(pose, vc, n, light, overlay, argb, b[0], y1, b[1], 1, 1);
        v(pose, vc, n, light, overlay, argb, b[0], y0, b[1], 1, 0);
        v(pose, vc, n, light, overlay, argb, a[0], y0, a[1], 0, 0);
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

    /**
     * A finger's (or toe's) outline part way along it (t 0 at its root, 1 at its tip): {x0, x1, zFront, zBack, corner}.
     * A finger narrows a little and rounds off at the tip; a toe's top slopes down to the front (shorter at the top).
     */
    static float[] digitOutline(float x0, float x1, float zf, float zb, float t, boolean finger) {
        float cx = (x0 + x1) / 2, w = (x1 - x0) / 2, d = (zb - zf) / 2, cz = (zf + zb) / 2;
        float sw, sd;
        if (finger) {
            float tip = smooth(0.7f, 1f, t);
            sw = 1 - 0.1f * t - 0.3f * tip;
            sd = 1 - 0.1f * t - 0.25f * tip;
        } else {
            sw = 0.86f + 0.14f * t;
            sd = 1f;
        }
        float hw = w * sw, hd = d * sd;
        if (!finger) cz = zb - hd; // (a toe keeps its back in the foot)
        float c = Math.min(hw, hd) * (finger ? 0.45f + 0.3f * smooth(0.7f, 1f, t) : 0.5f);
        return new float[]{cx - hw, cx + hw, cz - hd, cz + hd, c};
    }

    /**
     * One finger or toe: rounded, a few rows from its root to its tip, closed at both ends, all of it textured from
     * one patch of her skin (u0..u1, v0..v1). Finger: y runs down from its root (yTop) to its tip (yTip). Toe: its top
     * at yTop is shorter than its sole (it slopes down to the tip), passed as zFront the front at the sole.
     */
    static void digit(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x0, float x1, float zf, float zb,
                      float yTop, float yTip, boolean finger, float u0, float u1, float v0, float v1) {
        int steps = 4;
        float[] prev = null;
        float prevY = yTop;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps, y = yTop + (yTip - yTop) * t;
            float[] o;
            if (finger) o = digitOutline(x0, x1, zf, zb, t, true);
            else {
                // a toe: from its top (short, sloping) to its sole (full length)
                float zFront = toeFront(new float[]{x0, x1, zb, zf, yTop, yTip}, y);
                // (the toe's top as a short slope up from the front to a thin edge, not a flat lid: a flat lid on top
                // came out dark brown on every toe)
                if (i == 0) zFront = zb + (zf - zb) * TOE_LID;
                o = digitOutline(x0, x1, zFront, zb, t, false);
            }
            if (prev != null) blob(pose, vc, n, light, overlay, prev, o, prevY, y, u0, u1, v0 + (v1 - v0) * (i - 1) / steps, v0 + (v1 - v0) * i / steps);
            else FigureModel.octagon(pose, vc, n, light, overlay, -1, y, o[0], o[1], o[2], o[3], o[4], u0, v0, u1, v0 + (v1 - v0) / steps);
            prev = o;
            prevY = y;
        }
        FigureModel.octagon(pose, vc, n, light, overlay, 1, yTip, prev[0], prev[1], prev[2], prev[3], prev[4], u0, v1 - (v1 - v0) / steps, u1, v1);
    }

    /** A row between two outlines (each {x0, x1, z0, z1, corner}), every side textured from the same patch. */
    private static void blob(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float[] A, float[] B, float yy0, float yy1,
                             float u0, float u1, float v0, float v1) {
        float dd = 0.7071f;
        float ax0 = A[0], ax1 = A[1], az0 = A[2], az1 = A[3], ac = A[4], bx0 = B[0], bx1 = B[1], bz0 = B[2], bz1 = B[3], bc = B[4];
        float um = (u0 + u1) / 2;
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, -1, ax0 + ac, yy0, az0, ax1 - ac, yy0, az0, bx1 - bc, yy1, bz0, bx0 + bc, yy1, bz0, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 0, 0, 1, ax1 - ac, yy0, az1, ax0 + ac, yy0, az1, bx0 + bc, yy1, bz1, bx1 - bc, yy1, bz1, u0, v0, u1, v0, u1, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -1, 0, 0, ax0, yy0, az1 - ac, ax0, yy0, az0 + ac, bx0, yy1, bz0 + bc, bx0, yy1, bz1 - bc, u0, v0, um, v0, um, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, 1, 0, 0, ax1, yy0, az0 + ac, ax1, yy0, az1 - ac, bx1, yy1, bz1 - bc, bx1, yy1, bz0 + bc, um, v0, u1, v0, u1, v1, um, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, -dd, ax0, yy0, az0 + ac, ax0 + ac, yy0, az0, bx0 + bc, yy1, bz0, bx0, yy1, bz0 + bc, u0, v0, um, v0, um, v1, u0, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, -dd, ax1 - ac, yy0, az0, ax1, yy0, az0 + ac, bx1, yy1, bz0 + bc, bx1 - bc, yy1, bz0, um, v0, u1, v0, u1, v1, um, v1);
        FigureModel.quad(pose, vc, n, light, overlay, dd, 0, dd, ax1, yy0, az1 - ac, ax1 - ac, yy0, az1, bx1 - bc, yy1, bz1, bx1, yy1, bz1 - bc, um, v0, u1, v0, u1, v1, um, v1);
        FigureModel.quad(pose, vc, n, light, overlay, -dd, 0, dd, ax0 + ac, yy0, az1, ax0, yy0, az1 - ac, bx0, yy1, bz1 - bc, bx0 + bc, yy1, bz1, u0, v0, um, v0, um, v1, u0, v1);
    }

    /** Where a toe's front is at height y (it slopes back towards its top). t: {x0, x1, zBack, zFront, yTop, yBottom}. */
    static float toeFront(float[] t, float y) {
        float u = Math.clamp((y - t[4]) / (t[5] - t[4]), 0f, 1f);
        return t[2] + (t[3] - t[2]) * (0.55f + 0.45f * smooth(0f, 0.6f, u));
    }

    /** The toes of one foot (in the leg's space), each from the patch of skin at the front of the leg's foot. */
    public static void drawToes(PoseStack.Pose pose, VertexConsumer vc, int side, int U, int V, int light, int overlay) {
        Vector3f n = new Vector3f();
        for (float[] t : toes(side)) {
            // (from the middle of the foot's last pixel row: the edges of her skin's pixels carry dark lines, which
            // once capped every toe in brown)
            float um = U + 4 + ((t[0] + t[1]) / 2 + 2), uh = Math.min(0.3f, (t[1] - t[0]) / 3);
            digit(pose, vc, n, light, overlay, t[0], t[1], t[3], t[2], t[4], t[5], false, um - uh, um + uh, V + 4 + PATCH[0], V + 4 + PATCH[1]);
        }
        toesDrawn++;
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
