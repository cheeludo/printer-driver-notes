package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.anim.SkirtMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

/**
 * A real skirt round her hips: a ring of cloth hanging from just above her hip line, each of its SPOKES swung out by
 * its own flare (from {@link SkirtMotion}), curving out more toward the hem like a bell, lagging a little as she turns,
 * soft pleats at the hem, and pushed forward by her legs as she walks or sits. Dressed from her own (clothed) skin:
 * the picture of the skirt on her legs, wrapped round. Both sides are drawn (the inside a little darker, like the
 * lining). Body model pixels: +x = her left, +y = down, +z = her back.
 */
@Environment(EnvType.CLIENT)
public final class SkirtModel {
    private SkirtModel() {
    }

    /** Where the skirt starts (body pixels down from her shoulders): just above her hip line. */
    public static final float TOP = 11f;
    private static final int ROWS = 4, N = SkirtMotion.SPOKES;

    /**
     * Draws it. length: how far down her legs it reaches (pixels); layer: 0 = painted on her skin layer, 1 = the outer
     * layer; legR / legL: how her legs are swung (radians, - = forward).
     */
    public static void draw(PoseStack.Pose pose, VertexConsumer vc, FigureModel.Shape s, int length, int layer, float fullness, float[] flare, float twist,
                            float legR, float legL, int light, int overlay) {
        float total = length + (12f - TOP) + 0.6f;
        float rx = FigureModel.width(TOP, s) / 2 + 0.3f, rzFront = 2.3f, rzBack = 2.4f + 1.45f * s.rear();
        float clear = 0.08f + 0.06f * Math.max(0, s.thighs() - 1);
        // each spoke's points from the waist down to the hem
        float[][][] p = new float[N + 1][ROWS + 1][];
        for (int j = 0; j <= N; j++) {
            int jj = j % N;
            double th = Math.toRadians(jj * 360.0 / N + twist);
            float sn = (float) Math.sin(th), cs = (float) Math.cos(th);
            // round the waist: wider at her sides, deeper at the back (over her rear)
            float x = rx * sn, z = -cs * (cs > 0 ? rzFront : rzBack), y = TOP;
            float nl = (float) Math.hypot(sn, cs);
            float nx = sn / nl, nz = -cs / nl;
            // her legs push the cloth: forward ones the front, back ones the back (the leg on that side most)
            float push = 0;
            for (int side = 0; side < 2; side++) {
                float leg = side == 0 ? legR : legL;
                float sideness = 0.55f + 0.45f * (side == 0 ? -sn : sn);
                if (cs > 0) push = Math.max(push, Math.max(0, -leg) * cs * sideness);
                else push = Math.max(push, Math.max(0, leg) * -cs * sideness * 0.8f);
            }
            float a = Math.max(clear, Math.min(1.45f, flare[jj] + Math.min(1.45f, push * 0.95f)));
            p[j][0] = new float[]{x, y, z};
            for (int k = 1; k <= ROWS; k++) {
                // a bell: it swings out more toward the hem
                float ak = a * (0.55f + 0.45f * k / ROWS);
                float seg = total / ROWS;
                x += nx * (float) Math.sin(ak) * seg;
                z += nz * (float) Math.sin(ak) * seg;
                y += (float) Math.cos(ak) * seg;
                float pleat = (jj % 2 == 1 ? -0.28f : 0.12f) * fullness * k / ROWS;
                p[j][k] = new float[]{x + nx * pleat, y, z + nz * pleat};
            }
        }
        Vector3f n = new Vector3f();
        for (int j = 0; j < N; j++) {
            float a0 = j * 360f / N, a1 = (j + 1) * 360f / N;
            float[] face = face(a0, layer);
            float u0 = face[0] + (face[1] - face[0]) * (a0 - face[3]) / (face[4] - face[3]);
            float u1 = face[0] + (face[1] - face[0]) * (a1 - face[3]) / (face[4] - face[3]);
            float v0 = face[2];
            for (int k = 0; k < ROWS; k++) {
                float va = v0 + length * (float) k / ROWS, vb = v0 + length * (float) (k + 1) / ROWS;
                float[] A = p[j][k], B = p[j + 1][k], C = p[j + 1][k + 1], D = p[j][k + 1];
                // facing out: from the panel's two edges
                float ex = C[0] - A[0], ey = C[1] - A[1], ez = C[2] - A[2], fx = D[0] - B[0], fy = D[1] - B[1], fz = D[2] - B[2];
                float cx = ey * fz - ez * fy, cy = ez * fx - ex * fz, cz = ex * fy - ey * fx;
                // outside (her clothes' own colours), then the inside, a shade darker
                // (going round toward her left, then down, the cross product points in: so out is the other way)
                quad(pose, vc, n, light, overlay, -1, -cx, -cy, -cz, A, B, C, D, u0, va, u1, va, u1, vb, u0, vb);
                quad(pose, vc, n, light, overlay, 0xFFB4B4B4, cx, cy, cz, A, D, C, B, u0, va, u0, vb, u1, vb, u1, va);
            }
        }
    }

    /**
     * Which face of her legs' picture dresses the part of the skirt at angle a (degrees, 0 = front, 90 = her left):
     * {u at its start, u at its end, v at the top, the angle it starts at, the angle it ends at}.
     */
    static float[] face(float a, int layer) {
        // her left leg: the skin layer's picture is at (16, 48), the outer layer's at (0, 48); her right leg's at (0, 16) and (0, 32)
        float lu = layer == 1 ? 0 : 16, rv = layer == 1 ? 36 : 20;
        if (a < 45) return new float[]{lu + 4, lu + 8, 52, 0, 45};        // front, her left half
        if (a < 135) return new float[]{lu + 8, lu + 12, 52, 45, 135};    // her left side
        if (a < 180) return new float[]{lu + 12, lu + 16, 52, 135, 180};  // back, her left half
        if (a < 225) return new float[]{12, 16, rv, 180, 225};             // back, her right half
        if (a < 315) return new float[]{0, 4, rv, 225, 315};               // her right side
        return new float[]{4, 8, rv, 315, 360};                            // front, her right half
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int color, float nx, float ny, float nz,
                             float[] a, float[] b, float[] c, float[] d, float au, float av, float bu, float bv, float cu, float cv, float du, float dv) {
        pose.transformNormal(nx, ny, nz, n);
        if (n.lengthSquared() < 1e-12f) n.set(0, 1, 0);
        n.normalize();
        vertex(pose, vc, n, light, overlay, color, a, au, av);
        vertex(pose, vc, n, light, overlay, color, b, bu, bv);
        vertex(pose, vc, n, light, overlay, color, c, cu, cv);
        vertex(pose, vc, n, light, overlay, color, d, du, dv);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, int color, float[] p, float u, float v) {
        vc.addVertex(pose, p[0] / 16f, p[1] / 16f, p[2] / 16f).setColor(color).setUv(u / 64f, v / 64f).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }
}
