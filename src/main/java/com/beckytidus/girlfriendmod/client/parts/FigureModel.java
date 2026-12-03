package com.beckytidus.girlfriendmod.client.parts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

/**
 * Her curvy figure, drawn instead of the plain body and legs: an hourglass torso (from his block build: under her
 * chest the waist pinches in, then the hips flare out), a round two-lobed rear, and thighs that flow out of the hips.
 * Everything is textured from her own skin (and the outer layer on top), stretched row by row so the art follows
 * the shape. Model pixels: +x = her left, +y = DOWN, +z = BACK; the front faces -z.
 *
 * Sliders (1 = the default, gentle curves): hips (how wide), waist (how pinched), rear (how round), thighs (how full).
 */
@Environment(EnvType.CLIENT)
public final class FigureModel {
    private FigureModel() {
    }

    /** His build, from right under her chest (top) down to her hips: widths in blocks, 9 = her normal width. */
    private static final float[] PROFILE = {9, 9, 7, 5, 5, 5, 7, 9, 11, 13, 13, 15, 15, 15, 15, 15};
    /** The build covers body rows 4..12 (above that is her chest, full width). */
    private static final float BUILD_TOP = 4f, BUILD_ROW = 0.5f;
    private static final int ROWS = 24, COLS = 8;

    /** belly: 0 her belly as it is, 1 smooth (content.FigureShapes.BELLY). */
    /** For tests: torso rows drawn with a smooth belly's rounded corners. */
    public static volatile long smoothRows;

    public record Shape(float hips, float waist, float rear, float thighs, int belly) {
        public Shape(float hips, float waist, float rear, float thighs) {
            this(hips, waist, rear, thighs, 0);
        }
    }

    /** Her width (in pixels) at body row y (0 = shoulders, 12 = hips). */
    public static float width(float y, Shape s) {
        float rel = 1f;
        float c0 = BUILD_TOP + BUILD_ROW / 2;
        float[] prof = s.belly == 1 ? com.beckytidus.girlfriendmod.content.FigureShapes.SMOOTH_PROFILE : PROFILE;
        if (y > c0) {
            float t = (y - c0) / BUILD_ROW;
            int i = (int) Math.floor(t);
            if (i >= prof.length - 1) rel = prof[prof.length - 1] / 9f;
            else {
                float f = t - i;
                if (s.belly == 1) {
                    // a smooth curve through the points (Catmull-Rom): no corners anywhere along her waist
                    float a = prof[Math.max(0, i - 1)], b = prof[i], c = prof[i + 1], d = prof[Math.min(prof.length - 1, i + 2)];
                    rel = 0.5f * (2 * b + (c - a) * f + (2 * a - 5 * b + 4 * c - d) * f * f + (3 * b - a - 3 * c + d) * f * f * f) / 9f;
                } else rel = (prof[i] * (1 - f) + prof[i + 1] * f) / 9f;
            }
        }
        return 8f * (1 + (rel - 1) * (rel > 1 ? 0.56f * s.hips : 0.6f * s.waist));
    }

    /** How far her back sticks out at (x, y): two round lobes low on her back. */
    private static float rear(float x, float y, float halfWidth, Shape s) {
        if (s.rear <= 0.001f) return 0;
        float xr = Math.abs(x) / Math.max(0.5f, halfWidth);
        float a = (xr - 0.5f) / 0.5f, b = (y - 9.6f) / 1.9f;
        float v = 1 - a * a - b * b;
        return v <= 0 ? 0 : 1.1f * s.rear * (float) Math.sqrt(v);
    }

    // ================================================================ torso

    /** Draws her torso. outer: the jacket layer (inflated a little, outer-layer texture). */
    public static void torso(PoseStack.Pose pose, VertexConsumer vc, Shape s, boolean outer, int light, int overlay) {
        torso(pose, vc, s, outer, false, light, overlay);
    }

    /** noBack: leave out the outer layer's back (the swinging hair panel takes its place). */
    public static void torso(PoseStack.Pose pose, VertexConsumer vc, Shape s, boolean outer, boolean noBack, int light, int overlay) {
        boolean back = !(outer && noBack);
        float in = outer ? 0.25f : 0f;
        int V = outer ? 32 : 16;
        float[][] zb = new float[ROWS][COLS], zf = new float[ROWS][COLS];
        float[] w = new float[ROWS];
        for (int k = 0; k < ROWS; k++) {
            float y0 = 12f * k / ROWS, y1 = 12f * (k + 1) / ROWS, yc = (y0 + y1) / 2;
            w[k] = width(yc, s);
            float round = s.belly == 1 ? com.beckytidus.girlfriendmod.content.FigureShapes.bellyBlend(yc) : 0f;
            if (round > 0 && !outer) smoothRows++;
            for (int i = 0; i < COLS; i++) {
                float xc = -w[k] / 2 + (i + 0.5f) * w[k] / COLS;
                zb[k][i] = 2 + rear(xc, yc, w[k] / 2, s) - round * com.beckytidus.girlfriendmod.content.FigureShapes.BACK_ROUND[i];
                zf[k][i] = -2 + round * com.beckytidus.girlfriendmod.content.FigureShapes.FRONT_ROUND[i];
            }
        }
        Vector3f n = new Vector3f();
        for (int k = 0; k < ROWS; k++) {
            float y0 = 12f * k / ROWS, y1 = 12f * (k + 1) / ROWS;
            float v0 = V + 4 + y0, v1 = V + 4 + y1;
            float yy0 = k == 0 ? y0 - in : y0, yy1 = k == ROWS - 1 ? y1 + in : y1;
            float cw = w[k] / COLS;
            for (int i = 0; i < COLS; i++) {
                float x0 = -w[k] / 2 + i * cw, x1 = x0 + cw;
                if (i == 0) x0 -= in;
                if (i == COLS - 1) x1 += in;
                float z0 = zf[k][i] - in, z1 = zb[k][i] + in;
                float fu = 16 + 4 + i, bu = 16 + 4 + 8 + 4 + (7 - i);
                // front and back (a smooth belly's outer columns turn a little to the side, so the light rounds them too)
                float side = i < COLS / 2 ? -1 : 1, turn = zf[k][i] + 2;
                quad(pose, vc, n, light, overlay, side * Math.min(0.8f, turn), 0, -1, x0, yy0, z0, x1, yy0, z0, x1, yy1, z0, x0, yy1, z0, fu, v0, fu + 1, v0, fu + 1, v1, fu, v1);
                // steps between front columns of different depth (a smooth belly's rounded corners): her front texture
                if (i < COLS - 1 && Math.abs(zf[k][i] - zf[k][i + 1]) > 0.01f) {
                    boolean deeper = zf[k][i] > zf[k][i + 1]; // this column sits further back: the step faces it, toward her middle's side
                    float zA = Math.min(zf[k][i], zf[k][i + 1]) - in, zB = Math.max(zf[k][i], zf[k][i + 1]) - in;
                    float u = deeper ? fu + 1 : fu;
                    if (deeper) quad(pose, vc, n, light, overlay, -1, 0, 0, x1, yy0, zB, x1, yy0, zA, x1, yy1, zA, x1, yy1, zB, u, v0, u + 0.5f, v0, u + 0.5f, v1, u, v1);
                    else quad(pose, vc, n, light, overlay, 1, 0, 0, x1, yy0, zA, x1, yy0, zB, x1, yy1, zB, x1, yy1, zA, u, v0, u + 0.5f, v0, u + 0.5f, v1, u, v1);
                }
                if (back) quad(pose, vc, n, light, overlay, 0, 0, 1, x1, yy0, z1, x0, yy0, z1, x0, yy1, z1, x1, yy1, z1, bu, v0, bu + 1, v0, bu + 1, v1, bu, v1);
                // her sides
                if (i == 0) quad(pose, vc, n, light, overlay, -1, 0, 0, x0, yy0, z1, x0, yy0, z0, x0, yy1, z0, x0, yy1, z1, 16, v0, 20, v0, 20, v1, 16, v1);
                if (i == COLS - 1) quad(pose, vc, n, light, overlay, 1, 0, 0, x1, yy0, z0, x1, yy0, z1, x1, yy1, z1, x1, yy1, z0, 28, v0, 32, v0, 32, v1, 28, v1);
                // steps between columns of different depth (the rear's curve): the back texture of the deeper one
                if (back && i < COLS - 1 && Math.abs(zb[k][i] - zb[k][i + 1]) > 0.01f) {
                    boolean mine = zb[k][i] > zb[k][i + 1];
                    float zLo = Math.min(zb[k][i], zb[k][i + 1]) + in, zHi = Math.max(zb[k][i], zb[k][i + 1]) + in;
                    float u = mine ? bu : 16 + 4 + 8 + 4 + (6 - i);
                    float sx = x1;
                    if (mine) quad(pose, vc, n, light, overlay, 1, 0, 0, sx, yy0, zLo, sx, yy0, zHi, sx, yy1, zHi, sx, yy1, zLo, u, v0, u + 1, v0, u + 1, v1, u, v1);
                    else quad(pose, vc, n, light, overlay, -1, 0, 0, sx, yy0, zHi, sx, yy0, zLo, sx, yy1, zLo, sx, yy1, zHi, u, v0, u + 1, v0, u + 1, v1, u, v1);
                }
                // top and bottom: real ones at her shoulders / hips, thin strips of her front elsewhere (ledges; not on the see-through outer layer)
                if (k == 0) quad(pose, vc, n, light, overlay, 0, -1, 0, x0, yy0, z1, x1, yy0, z1, x1, yy0, z0, x0, yy0, z0, fu, V, fu + 1, V, fu + 1, V + 4, fu, V + 4);
                else if (!outer) quad(pose, vc, n, light, overlay, 0, -1, 0, x0, yy0, z1, x1, yy0, z1, x1, yy0, z0, x0, yy0, z0, fu, v0, fu + 1, v0, fu + 1, v0 + 0.5f, fu, v0 + 0.5f);
                float du = 16 + 4 + 8 + i;
                if (k == ROWS - 1) quad(pose, vc, n, light, overlay, 0, 1, 0, x0, yy1, z0, x1, yy1, z0, x1, yy1, z1, x0, yy1, z1, du, V, du + 1, V, du + 1, V + 4, du, V + 4);
                else if (!outer) quad(pose, vc, n, light, overlay, 0, 1, 0, x0, yy1, z0, x1, yy1, z0, x1, yy1, z1, x0, yy1, z1, fu, v1 - 0.5f, fu + 1, v1 - 0.5f, fu + 1, v1, fu, v1);
            }
        }
    }

    // ================================================================ her rear: two smooth rounds

    /**
     * Two round shapes low on her back, about as far out as the old stepped rear (a little more), reaching just past
     * her hip line onto the tops of her thighs. Textured from the back of her body (so pants and skirts show on them).
     */
    public static com.beckytidus.girlfriendmod.content.BodyPart.Sphere[] rearLobes(Shape s) {
        return rearLobes(s, false);
    }

    /**
     * Her rear as two round shapes. {@code fromLegs}: dressed from the top of the back of her legs (pants, shorts, a
     * skirt) when she wears separate bottoms; otherwise from her hips' band of the body (a bikini bottom, a dress).
     */
    public static com.beckytidus.girlfriendmod.content.BodyPart.Sphere[] rearLobes(Shape s, boolean fromLegs) {
        return rearLobes(s, fromLegs, 0);
    }

    /** As above, in one of her rear shapes (content.FigureShapes: natural, round and perky, heart, bubble). */
    public static com.beckytidus.girlfriendmod.content.BodyPart.Sphere[] rearLobes(Shape s, boolean fromLegs, int style) {
        if (s.rear <= 0.02f) return new com.beckytidus.girlfriendmod.content.BodyPart.Sphere[0];
        float[] st = com.beckytidus.girlfriendmod.content.FigureShapes.rear(style);
        float halfW = width(10.2f, s) / 2;
        // fuller and lower: as wide as her hips, coming down over the tops of her thighs, round from every side
        float rx = Math.min(halfW * 0.55f * st[0], halfW * 0.62f), cxp = Math.min(halfW * 0.44f * st[4], halfW - rx); // stays within her hips, so nothing shows from the front
        float ry = (3.0f + 0.4f * s.rear) * st[1], cy = 14.2f - ry + st[3];
        float out = 1.4f * s.rear * st[2];
        float rz = Math.min((1.8f + 1.0f * s.rear) * st[2], (2f + out + 1.4f) / 2f), cz = 2f + out - rz;   // and never comes through her front
        if (fromLegs) return new com.beckytidus.girlfriendmod.content.BodyPart.Sphere[]{
            new com.beckytidus.girlfriendmod.content.BodyPart.Sphere(new float[]{cxp, cy, cz}, new float[]{rx, ry, rz}, 28f, 52f, 4f, 5f, true, 16),
            new com.beckytidus.girlfriendmod.content.BodyPart.Sphere(new float[]{-cxp, cy, cz}, new float[]{rx, ry, rz}, 12f, 20f, 4f, 5f, true, 16)};
        float v = 20f + Math.max(0f, cy - ry), vh = Math.min(2 * ry, 32f - v);
        return new com.beckytidus.girlfriendmod.content.BodyPart.Sphere[]{
            new com.beckytidus.girlfriendmod.content.BodyPart.Sphere(new float[]{cxp, cy, cz}, new float[]{rx, ry, rz}, 32f, v, 4f, vh, true, 16),
            new com.beckytidus.girlfriendmod.content.BodyPart.Sphere(new float[]{-cxp, cy, cz}, new float[]{rx, ry, rz}, 36f, v, 4f, vh, true, 16)};
    }

    private static final java.util.Map<net.minecraft.resources.Identifier, Boolean> BOTTOMS = new java.util.HashMap<>();

    /**
     * Does this skin wear separate bottoms (the tops of her legs a different colour from her back above)? Then her rear
     * takes the pants' colours; otherwise the hip band's (bikini, dress, bare legs). Worked out once per texture.
     */
    public static boolean separateBottoms(net.minecraft.resources.Identifier tex) {
        Boolean known = BOTTOMS.get(tex);
        if (known != null) return known;
        boolean r = false;
        try {
            var t = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(tex);
            if (t instanceof net.minecraft.client.renderer.texture.DynamicTexture dt && dt.getPixels() != null) {
                var img = dt.getPixels();
                int k = Math.max(1, img.getWidth() / 64);
                int[] back = avg(img, 33 * k, 25 * k, 39 * k, 28 * k), leg = avg(img, 12 * k, 20 * k, 16 * k, 23 * k);
                int d = Math.abs(back[0] - leg[0]) + Math.abs(back[1] - leg[1]) + Math.abs(back[2] - leg[2]);
                r = d > 60;
            } else return false; // not painted yet: ask again later
        } catch (Exception ignored) {
        }
        if (BOTTOMS.size() > 256) BOTTOMS.clear();
        BOTTOMS.put(tex, r);
        return r;
    }

    static int[] avg(com.mojang.blaze3d.platform.NativeImage img, int x0, int y0, int x1, int y1) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = y0; y < y1 && y < img.getHeight(); y++)
            for (int x = x0; x < x1 && x < img.getWidth(); x++) {
                int c = img.getPixel(x, y); // ARGB
                if ((c >>> 24) < 128) continue;
                r += c >> 16 & 0xFF;
                g += c >> 8 & 0xFF;
                b += c & 0xFF;
                n++;
            }
        return n == 0 ? new int[]{0, 0, 0} : new int[]{(int) (r / n), (int) (g / n), (int) (b / n)};
    }

    // ================================================================ hair down her back

    /**
     * The outer layer's back (her long hair) as one panel hanging from her shoulders, tipped back just enough to clear
     * her rear, and swung by {@code swingX} (back) and {@code swingZ} (sideways). Textured from the same pixels.
     */
    public static void hairPanel(PoseStack.Pose pose, VertexConsumer vc, Shape s, float swingX, float swingZ, int light, int overlay) {
        float rest = (float) Math.atan2(1.25f * s.rear + 0.5f, 10.2f);
        float ax = Math.max(rest - 0.04f, rest + swingX), az = swingZ;
        float cx = (float) Math.cos(ax), sxn = (float) Math.sin(ax), cz = (float) Math.cos(az), szn = (float) Math.sin(az);
        float half = 4.25f, z0 = 2.25f;
        float[][] p = new float[13 * 9][];
        for (int k = 0; k <= 12; k++) {
            for (int i = 0; i <= 8; i++) {
                float x = -half + i * (2 * half / 8), y = k;
                float y1 = y * cx, z1 = y * sxn;                 // swing back around her shoulders
                float x2 = x * cz - y1 * szn, y2 = x * szn + y1 * cz;   // and sideways
                p[k * 9 + i] = new float[]{x2, y2, z0 + z1};
            }
        }
        Vector3f n = new Vector3f();
        float nx = -szn * sxn, ny = -sxn * cz, nz = cx;          // roughly the panel's outward normal
        for (int k = 0; k < 12; k++) {
            float v0 = 36 + k, v1 = v0 + 1;
            for (int i = 0; i < 8; i++) {
                float[] a = p[k * 9 + i], b = p[k * 9 + i + 1], c = p[(k + 1) * 9 + i + 1], d = p[(k + 1) * 9 + i];
                float u0 = 32 + (7 - i), u1 = u0 + 1;           // the back of the body's outer layer, mirrored like the torso's back
                quad(pose, vc, n, light, overlay, nx, ny, nz, b[0], b[1], b[2], a[0], a[1], a[2], d[0], d[1], d[2], c[0], c[1], c[2],
                    u0, v0, u1, v0, u1, v1, u0, v1);
                quad(pose, vc, n, light, overlay, -nx, -ny, -nz, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2],
                    u1, v0, u0, v0, u0, v1, u1, v1);
            }
        }
    }

    // ================================================================ legs

    /**
     * One leg (in the leg bone's space: x -2..2, y 0..12). side: -1 her right leg (outer side -x), +1 her left.
     * The thigh starts as wide as her hips and tapers to the knee.
     */
    public static void leg(PoseStack.Pose pose, VertexConsumer vc, Shape s, int side, boolean outer, int light, int overlay) {
        leg(pose, vc, s, side, outer, false, light, overlay);
    }

    /** {@code foot}: a shaped foot at the bottom (a slim ankle, the heel, the toes reaching forward: HandsFeet.foot). */
    public static void leg(PoseStack.Pose pose, VertexConsumer vc, Shape s, int side, boolean outer, boolean foot, int light, int overlay) {
        leg(pose, vc, s, side, outer, foot, true, light, overlay);
    }

    /** {@code toes}: separate toes on the foot (bare feet; in shoes the foot ends in one rounded toe). */
    public static void leg(PoseStack.Pose pose, VertexConsumer vc, Shape s, int side, boolean outer, boolean foot, boolean toes, int light, int overlay) {
        float in = outer ? 0.25f : 0f;
        int U = side < 0 ? 0 : (outer ? 0 : 16), V = side < 0 ? (outer ? 32 : 16) : 48;
        float hipHalf = width(11.75f, s) / 2;
        float flare = Math.max(0, hipHalf - 3.9f);
        float t = s.thighs;
        Vector3f n = new Vector3f();
        if (foot) {
            // the shaped leg: one smooth surface from the hip to the sole (each row slants from its top outline to its
            // bottom one, no steps), and the foot at the bottom
            for (int k = 0; k < ROWS; k++) {
                float y0 = 12f * k / ROWS, y1 = 12f * (k + 1) / ROWS;
                float[] A = legOutline(s, side, y0, in), B = legOutline(s, side, y1, in);
                float yy0 = k == 0 ? y0 - in : y0, yy1 = k == ROWS - 1 ? y1 + in : y1;
                HandsFeet.frustum(pose, vc, n, light, overlay, A, B, yy0, yy1, U, 4, 4, V + 4 + y0, V + 4 + y1);
                if (k == 0) quad(pose, vc, n, light, overlay, 0, -1, 0, A[0], yy0, A[3], A[1], yy0, A[3], A[1], yy0, A[2], A[0], yy0, A[2], U + 4, V, U + 8, V, U + 8, V + 4, U + 4, V + 4);
                if (k == ROWS - 1) octagon(pose, vc, n, light, overlay, 1, yy1, B[0], B[1], B[2], B[3], B[4], U + 8, V, U + 12, V + 4);
            }
            if (!outer && toes) HandsFeet.drawToes(pose, vc, side, U, V, light, overlay);
            HandsFeet.legsDrawn++;
            return;
        }
        for (int k = 0; k < ROWS; k++) {
            float y0 = 12f * k / ROWS, y1 = 12f * (k + 1) / ROWS, yc = (y0 + y1) / 2;
            float taper = yc < 7 ? (float) Math.pow(1 - yc / 7, 1.4) : 0;
            float full = yc < 10 ? (float) Math.sin(Math.PI * yc / 10) : 0;
            float out = flare * taper + 0.55f * t * full * (yc < 5 ? Math.max(taper, 0.6f) : 1);
            float inner = 0.22f * t * full;
            float front = 0.35f * t * full, back = 0.4f * t * full + 0.5f * s.rear * Math.max(0, 1 - yc / 3.5f);
            float x0 = side < 0 ? -2 - out : -2 - inner, x1 = side < 0 ? 2 + inner : 2 + out;
            x0 -= in;
            x1 += in;
            float z0 = -2 - front - in, z1 = 2 + back + in;
            float yy0 = k == 0 ? y0 - in : y0, yy1 = k == ROWS - 1 ? y1 + in : y1;
            float v0 = V + 4 + y0, v1 = V + 4 + y1;
            // rounded: the four corners are cut at an angle (more on her full thighs, a little all the way down)
            float c = Math.min(Math.min(x1 - x0, z1 - z0) * 0.3f, 0.45f + 0.7f * t * full);
            float d = 0.7071f;
            float cu = 4 * c / Math.max(0.01f, x1 - x0), cw = 4 * c / Math.max(0.01f, z1 - z0);   // how much texture each corner takes
            quad(pose, vc, n, light, overlay, 0, 0, -1, x0 + c, yy0, z0, x1 - c, yy0, z0, x1 - c, yy1, z0, x0 + c, yy1, z0, U + 4 + cu, v0, U + 8 - cu, v0, U + 8 - cu, v1, U + 4 + cu, v1);
            quad(pose, vc, n, light, overlay, 0, 0, 1, x1 - c, yy0, z1, x0 + c, yy0, z1, x0 + c, yy1, z1, x1 - c, yy1, z1, U + 12 + cu, v0, U + 16 - cu, v0, U + 16 - cu, v1, U + 12 + cu, v1);
            quad(pose, vc, n, light, overlay, -1, 0, 0, x0, yy0, z1 - c, x0, yy0, z0 + c, x0, yy1, z0 + c, x0, yy1, z1 - c, U + cw, v0, U + 4 - cw, v0, U + 4 - cw, v1, U + cw, v1);
            quad(pose, vc, n, light, overlay, 1, 0, 0, x1, yy0, z0 + c, x1, yy0, z1 - c, x1, yy1, z1 - c, x1, yy1, z0 + c, U + 8 + cw, v0, U + 12 - cw, v0, U + 12 - cw, v1, U + 8 + cw, v1);
            // the cut corners: front-left, front-right, back-right, back-left
            quad(pose, vc, n, light, overlay, -d, 0, -d, x0, yy0, z0 + c, x0 + c, yy0, z0, x0 + c, yy1, z0, x0, yy1, z0 + c, U + 4 - cw, v0, U + 4 + cu, v0, U + 4 + cu, v1, U + 4 - cw, v1);
            quad(pose, vc, n, light, overlay, d, 0, -d, x1 - c, yy0, z0, x1, yy0, z0 + c, x1, yy1, z0 + c, x1 - c, yy1, z0, U + 8 - cu, v0, U + 8 + cw, v0, U + 8 + cw, v1, U + 8 - cu, v1);
            quad(pose, vc, n, light, overlay, d, 0, d, x1, yy0, z1 - c, x1 - c, yy0, z1, x1 - c, yy1, z1, x1, yy1, z1 - c, U + 12 - cw, v0, U + 12 + cu, v0, U + 12 + cu, v1, U + 12 - cw, v1);
            quad(pose, vc, n, light, overlay, -d, 0, d, x0 + c, yy0, z1, x0, yy0, z1 - c, x0, yy1, z1 - c, x0 + c, yy1, z1, U + 16 - cu, v0, U + 16, v0, U + 16, v1, U + 16 - cu, v1);
            if (k == 0) quad(pose, vc, n, light, overlay, 0, -1, 0, x0, yy0, z1, x1, yy0, z1, x1, yy0, z0, x0, yy0, z0, U + 4, V, U + 8, V, U + 8, V + 4, U + 4, V + 4);
            else if (!outer) octagon(pose, vc, n, light, overlay, -1, yy0, x0, x1, z0, z1, c, U + 4, v0, U + 8, v0 + 0.5f);
            if (k == ROWS - 1) quad(pose, vc, n, light, overlay, 0, 1, 0, x0, yy1, z0, x1, yy1, z0, x1, yy1, z1, x0, yy1, z1, U + 8, V, U + 12, V, U + 12, V + 4, U + 8, V + 4);
            else if (!outer) octagon(pose, vc, n, light, overlay, 1, yy1, x0, x1, z0, z1, c, U + 4, v1 - 0.5f, U + 8, v1);
        }
    }

    /**
     * The shaped leg's outline at height y (0 hip .. 12 sole): {x0, x1, z0, z1, corner}. The same curves as the plain
     * leg's rows (the hip flare, full thighs, the rear), then HandsFeet.foot's ankle, heel and toes.
     */
    static float[] legOutline(Shape s, int side, float y, float in) {
        float hipHalf = width(11.75f, s) / 2;
        float flare = Math.max(0, hipHalf - 3.9f);
        float t = s.thighs;
        float yc = Math.clamp(y, 0f, 12f);
        float taper = yc < 7 ? (float) Math.pow(1 - yc / 7, 1.4) : 0;
        float full = yc < 10 ? (float) Math.sin(Math.PI * yc / 10) : 0;
        float out = flare * taper + 0.55f * t * full * (yc < 5 ? Math.max(taper, 0.6f) : 1);
        float inner = 0.22f * t * full;
        float front = 0.35f * t * full, back = 0.4f * t * full + 0.5f * s.rear * Math.max(0, 1 - yc / 3.5f);
        float x0 = side < 0 ? -2 - out : -2 - inner, x1 = side < 0 ? 2 + inner : 2 + out;
        float[] f = HandsFeet.foot(yc);
        x0 += f[0] - in;
        x1 -= f[0] - in;
        float z0 = -2 - front - f[2] - in, z1 = 2 + back - f[1] + in;
        float c = Math.min(Math.min(x1 - x0, z1 - z0) * 0.3f, 0.45f + 0.7f * t * full);
        if (f[3] > 0) c = Math.min(Math.min(x1 - x0, z1 - z0) * 0.42f, Math.max(c, f[3]));
        return new float[]{x0, x1, z0, z1, c};
    }

    /** A flat ledge between two rows of a rounded leg: the same cut-corner outline (three strips), facing up (-1) or down (1). */
    static void octagon(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int dir, float y,
                                float x0, float x1, float z0, float z1, float c, float u0, float v0, float u1, float v1) {
        float[][] r = {{x0 + c, x1 - c, z0, z1}, {x0, x0 + c, z0 + c, z1 - c}, {x1 - c, x1, z0 + c, z1 - c}};
        for (float[] q : r) {
            if (q[1] - q[0] < 0.001f || q[3] - q[2] < 0.001f) continue;
            if (dir < 0) quad(pose, vc, n, light, overlay, 0, -1, 0, q[0], y, q[3], q[1], y, q[3], q[1], y, q[2], q[0], y, q[2], u0, v0, u1, v0, u1, v1, u0, v1);
            else quad(pose, vc, n, light, overlay, 0, 1, 0, q[0], y, q[2], q[1], y, q[2], q[1], y, q[3], q[0], y, q[3], u0, v0, u1, v0, u1, v1, u0, v1);
        }
    }

    // ================================================================ one textured quad (pixels; uv in skin pixels of 64)

    static void quad(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float au, float av, float bu, float bv, float cu, float cv, float du, float dv) {
        pose.transformNormal(nx, ny, nz, n);
        n.normalize();
        vertex(pose, vc, n, light, overlay, ax, ay, az, au, av);
        vertex(pose, vc, n, light, overlay, bx, by, bz, bu, bv);
        vertex(pose, vc, n, light, overlay, cx, cy, cz, cu, cv);
        vertex(pose, vc, n, light, overlay, dx, dy, dz, du, dv);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(-1).setUv(u / 64f, v / 64f).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }
}
