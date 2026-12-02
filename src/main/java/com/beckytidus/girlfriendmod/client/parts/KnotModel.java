package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/**
 * A tied knot of real cloth under her bust (a tie-front top): a round knot in the middle with the fabric wrapping round
 * it in folds, two flaps fanning up and out toward her cups, and two short ends hanging down over her middle. It sits
 * right under her bust whatever its size and shape (painted or round), on the front of her body, and takes the top's
 * own fabric from a swatch on her side ({@link #SWATCH}), so it's always the colour she's wearing it in.
 * <p>
 * Model pixels on the body bone: +x her left, +y down, -z forward (her front is at z -2). The layout is pure arithmetic
 * ({@link #centre}, {@link #pieces}) and tested on its own.
 */
public final class KnotModel {
    /** The swatch of the top's fabric the knot is textured from: u0, v0, u1, v1 (skin pixels). */
    public static final float[] SWATCH = {17.15f, 22.6f, 17.85f, 23.4f};
    /** For tests: knots drawn. */
    public static volatile long drawn;

    private KnotModel() {
    }

    /** Whether the look has a piece with a knot (its signature, as in her clothes). */
    public static boolean knotIn(String look) {
        if (look == null || look.isEmpty()) return false;
        for (String enc : look.split(";")) {
            Clothing.Piece pc = Clothing.Piece.decode(enc);
            ClothingDef d = pc == null ? null : pc.def();
            if (d != null && d.knot) return true;
        }
        return false;
    }

    /**
     * Where the knot's middle goes: {y, z}. Right under her bust: the painted bust's lower edge (the same arithmetic
     * ClothesTextures.paintBust uses for her size and shape), or under the round shapes when they're on.
     */
    public static float[] centre(float bust, float[] painted, boolean round) {
        float k = Math.max(0.5f, bust);
        float y;
        if (round) {
            float sw = k <= 2 ? k : 2 + (k - 2) * 0.85f;
            float ry = 0.7f + 0.19f * sw;
            y = 6.0f * ry - 0.3f;
        } else {
            float bcy = 22.4f + 0.45f * k + painted[2], ry = (1.3f + 0.5f * k) * painted[1];
            y = bcy + ry - 20f + 0.2f;
        }
        y = Math.max(4.8f, Math.min(7.2f, y));
        return new float[]{y, -2f - KNOT[2] - 0.03f}; // (its back just touching her)
    }

    /**
     * The pieces, each a tube along a curve: {x0,y0,z0, x1,y1,z1, x2,y2,z2, x3,y3,z3, width at start, width at end,
     * depth at start, depth at end} (a cubic curve, the cloth's width across it and its thickness), relative to the
     * knot's middle.
     */
    public static float[][] pieces() {
        float[][] out = new float[4][];
        int i = 0;
        for (int s : new int[]{-1, 1}) {
            // a flap fanning up and out toward the cup, lying on her
            out[i++] = new float[]{s * 0.55f, -0.15f, 0f, s * 1.35f, -1.0f, 0.05f, s * 2.0f, -1.5f, 0.25f, s * 2.6f, -1.7f, 0.5f, 0.85f, 0.5f, 0.42f, 0.18f};
            // an end hanging down over her middle, a little flared and turned out
            out[i++] = new float[]{s * 0.35f, 0.45f, -0.05f, s * 0.85f, 1.5f, -0.2f, s * 1.05f, 2.55f, 0.05f, s * 1.45f, 3.4f, 0.2f, 0.62f, 0.86f, 0.3f, 0.2f};
        }
        return out;
    }

    /** The middle of the knot: an ellipsoid, its radii. */
    public static final float[] KNOT = {1.2f, 0.92f, 0.72f};

    static float[] bez(float[] p, float t) {
        float u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, d = t * t * t;
        return new float[]{a * p[0] + b * p[3] + c * p[6] + d * p[9], a * p[1] + b * p[4] + c * p[7] + d * p[10], a * p[2] + b * p[5] + c * p[8] + d * p[11]};
    }

    /** Draws it: at (0, y, z) on her body (pixels), the cloth from the skin texture's swatch. */
    public static void draw(PoseStack.Pose pose, VertexConsumer vc, float y, float z, int light, int overlay) {
        drawn++;
        Vector3f n = new Vector3f();
        // the flaps and ends first (the knot's middle goes over where they start)
        for (float[] p : pieces()) tube(pose, vc, n, p, 0, y, z, light, overlay);
        // the middle: the fabric wrapping round it in folds (soft creases running round), darker underneath
        int rings = 10, slices = 18;
        for (int r = 0; r < rings; r++) {
            for (int s = 0; s < slices; s++) {
                float t0 = (float) Math.PI * r / rings, t1 = (float) Math.PI * (r + 1) / rings;
                float p0 = 2f * (float) Math.PI * s / slices, p1 = 2f * (float) Math.PI * (s + 1) / slices;
                knotVertex(pose, vc, n, t0, p0, y, z, light, overlay);
                knotVertex(pose, vc, n, t1, p0, y, z, light, overlay);
                knotVertex(pose, vc, n, t1, p1, y, z, light, overlay);
                knotVertex(pose, vc, n, t0, p1, y, z, light, overlay);
            }
        }
    }

    private static void knotVertex(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, float theta, float phi, float y, float z, int light, int overlay) {
        float ux = (float) (Math.sin(theta) * Math.cos(phi)), uy = (float) -Math.cos(theta), uz = (float) (Math.sin(theta) * Math.sin(phi));
        // the folds: the cloth bunched round the knot, a little lumpy
        float fold = 1f + 0.08f * (float) Math.sin(theta * 5 + phi * 2);
        float px = ux * KNOT[0] * fold, py = y + uy * KNOT[1] * fold, pz = z + uz * KNOT[2];
        pose.transformNormal(ux, uy, uz, n);
        n.normalize();
        float b = 0.78f + 0.22f * Math.max(0f, -uz) - 0.16f * Math.max(0f, uy) - 0.12f * (float) Math.pow(Math.abs(Math.sin(theta * 5 + phi * 2)), 6);
        vertex(pose, vc, n, px, py, pz, (float) (phi / (2 * Math.PI)), (float) (theta / Math.PI), b, light, overlay);
    }

    /** One piece: a flattened tube along its curve, capped at the end, softly shaded (lighter where it faces out). */
    private static void tube(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, float[] p, float x0, float y0, float z0, int light, int overlay) {
        int steps = 10, around = 12;
        float[][][] ring = new float[steps + 1][around][];
        float[][][] nrm = new float[steps + 1][around][];
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float[] c = bez(p, t), c2 = bez(p, Math.min(1f, t + 0.02f)), c1 = bez(p, Math.max(0f, t - 0.02f));
            float tx = c2[0] - c1[0], ty = c2[1] - c1[1], len = Math.max(1e-4f, (float) Math.hypot(tx, ty));
            tx /= len;
            ty /= len;
            // across the cloth (in her front's plane) and its thickness (toward / away from her)
            float ax = -ty, ay = tx;
            float w = (p[12] + (p[13] - p[12]) * t) / 2, d = (p[14] + (p[15] - p[14]) * t) / 2;
            for (int j = 0; j < around; j++) {
                float a = 2f * (float) Math.PI * j / around, ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                // a slight crease down its middle on the outside, like folded fabric
                float crease = 1f - 0.18f * (float) Math.pow(Math.max(0, -sa), 8) * (float) Math.pow(Math.abs(ca) < 0.3f ? 1 : 0, 1);
                ring[i][j] = new float[]{x0 + c[0] + ax * w * ca, y0 + c[1] + ay * w * ca, z0 + c[2] + d * sa * crease};
                nrm[i][j] = new float[]{ax * ca / Math.max(0.05f, w), ay * ca / Math.max(0.05f, w), sa / Math.max(0.05f, d)};
            }
        }
        for (int i = 0; i < steps; i++)
            for (int j = 0; j < around; j++) {
                int j1 = (j + 1) % around;
                corner(pose, vc, n, ring[i][j], nrm[i][j], (float) j / around, (float) i / steps, light, overlay);
                corner(pose, vc, n, ring[i + 1][j], nrm[i + 1][j], (float) j / around, (float) (i + 1) / steps, light, overlay);
                corner(pose, vc, n, ring[i + 1][j1], nrm[i + 1][j1], (float) (j + 1) / around, (float) (i + 1) / steps, light, overlay);
                corner(pose, vc, n, ring[i][j1], nrm[i][j1], (float) (j + 1) / around, (float) i / steps, light, overlay);
            }
        // the cut end, closed
        float[] e = bez(p, 1f);
        float[] tip = {x0 + e[0], y0 + e[1], z0 + e[2]};
        for (int j = 0; j < around; j += 2) {
            int j1 = (j + 1) % around, j2 = (j + 2) % around;
            float[] up = {0, 0, -1};
            corner(pose, vc, n, tip, up, 0.5f, 1f, light, overlay);
            corner(pose, vc, n, ring[steps][j], up, 0.4f, 1f, light, overlay);
            corner(pose, vc, n, ring[steps][j1], up, 0.5f, 1f, light, overlay);
            corner(pose, vc, n, ring[steps][j2], up, 0.6f, 1f, light, overlay);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, float[] q, float[] nn, float fu, float fv, int light, int overlay) {
        pose.transformNormal(nn[0], nn[1], nn[2], n);
        n.normalize();
        float len = (float) Math.sqrt(nn[0] * nn[0] + nn[1] * nn[1] + nn[2] * nn[2]);
        float facing = len < 1e-4f ? 1f : -nn[2] / len, down = len < 1e-4f ? 0f : nn[1] / len;
        float b = 0.76f + 0.24f * Math.max(0f, facing) - 0.14f * Math.max(0f, down);
        vertex(pose, vc, n, q[0], q[1], q[2], fu, fv, b, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, float x, float y, float z, float fu, float fv, float b, int light, int overlay) {
        float u = (SWATCH[0] + (SWATCH[2] - SWATCH[0]) * Math.min(1f, Math.max(0f, fu))) / 64f, v = (SWATCH[1] + (SWATCH[3] - SWATCH[1]) * Math.min(1f, Math.max(0f, fv))) / 64f;
        int g = Math.round(Math.max(0.5f, Math.min(1f, b)) * 255);
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(0xFF000000 | g << 16 | g << 8 | g).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }
}
