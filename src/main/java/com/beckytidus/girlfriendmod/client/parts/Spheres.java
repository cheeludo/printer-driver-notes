package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.content.BodyPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.joml.Vector3f;

/** Draws smooth, skin-textured ellipsoids as entity quads (pixel units, model space: +y down, +z back). */
@Environment(EnvType.CLIENT)
final class Spheres {
    private Spheres() {
    }

    /**
     * @param squish 0..1: flatten toward the body and spread out to the sides (pressed against someone)
     * @param bodyZ  z of the body's middle in this part's space (the side it flattens toward)
     */
    static void draw(PoseStack.Pose pose, VertexConsumer vc, BodyPart.Sphere s, int light, int overlay, float squish, float bodyZ) {
        draw(pose, vc, s, light, overlay, squish, bodyZ, 0f);
    }

    /**
     * @param shade 0..~1.3: soft shading so the shape reads as full and round (darker underneath and in the
     *              middle crease, lighter on top); grows with her figure size
     */
    static void draw(PoseStack.Pose pose, VertexConsumer vc, BodyPart.Sphere s, int light, int overlay, float squish, float bodyZ, float shade) {
        draw(pose, vc, s, light, overlay, squish, bodyZ, shade, 1f);
    }

    /** @param pullX 0..1: moves the centre toward the middle (1 = where the part file puts it) */
    static void draw(PoseStack.Pose pose, VertexConsumer vc, BodyPart.Sphere s, int light, int overlay, float squish, float bodyZ, float shade, float pullX) {
        float[] c = s.center().clone();
        c[0] *= pullX;
        float[] r = s.radius().clone();
        if (squish > 0.001f) {
            float q = Math.min(1f, squish);
            float rz = r[2] * (1f - 0.5f * q);
            float toward = Math.signum(bodyZ - c[2]);
            c[2] += toward * (r[2] - rz);
            c[0] += Math.signum(c[0]) * q * r[0] * 0.45f;
            r[0] *= 1f + 0.2f * q;
            r[1] *= 1f + 0.1f * q;
            r[2] = rz;
        }
        int rings = s.segments();
        int slices = s.segments() * 2;
        Vector3f n = new Vector3f();
        for (int i = 0; i < rings; i++) {
            double t0 = Math.PI * i / rings, t1 = Math.PI * (i + 1) / rings;
            for (int k = 0; k < slices; k++) {
                double p0 = 2 * Math.PI * k / slices, p1 = 2 * Math.PI * (k + 1) / slices;
                // counter-clockwise when seen from outside
                vertex(pose, vc, s, c, r, t0, p0, light, overlay, n, shade);
                vertex(pose, vc, s, c, r, t1, p0, light, overlay, n, shade);
                vertex(pose, vc, s, c, r, t1, p1, light, overlay, n, shade);
                vertex(pose, vc, s, c, r, t0, p1, light, overlay, n, shade);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, BodyPart.Sphere s, float[] c, float[] r, double theta, double phi, int light, int overlay, Vector3f n, float shade) {
        // unit sphere: y from -1 (top) to 1 (bottom); x/z around
        float ux = (float) (Math.sin(theta) * Math.cos(phi));
        float uy = (float) -Math.cos(theta);
        float uz = (float) (Math.sin(theta) * Math.sin(phi));
        float x = c[0] + ux * r[0];
        float y = c[1] + uy * r[1];
        float z = c[2] + uz * r[2];
        // planar projection of the skin rectangle onto the sphere (front view; flipped for the back)
        float fx = s.flipX() ? (1 - ux) / 2 : (ux + 1) / 2;
        float u = (s.u() + fx * s.uw()) / 64f;
        float v = (s.v() + (uy + 1) / 2 * s.vh()) / 64f;
        pose.transformNormal(ux / r[0], uy / r[1], uz / r[2], n);
        n.normalize();
        int color = -1;
        if (shade > 0.001f) {
            float dark = 0;
            if (uy > 0) dark += 0.30f * (float) Math.pow(uy, 1.6); // the soft shadow underneath
            float inner = -Math.signum(c[0]) * ux; // toward her middle: the crease between the two
            if (inner > 0 && Math.abs(c[0]) > 0.5f) dark += 0.16f * inner * inner;
            if (uz > 0.2f) dark += 0.10f * (uz - 0.2f); // where it meets her body
            float lightTop = uy < 0 && uz < 0 ? 0.06f * (-uy) * (-uz) : 0; // a little shine on top
            float b = Math.max(0.55f, Math.min(1f, 1f - dark * shade + lightTop * shade - 0.04f * shade));
            int v8 = Math.round(b * 255);
            color = 0xFF000000 | v8 << 16 | v8 << 8 | v8;
        }
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(color).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }
}
