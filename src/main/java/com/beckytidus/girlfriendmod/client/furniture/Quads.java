package com.beckytidus.girlfriendmod.client.furniture;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** Little helpers for drawing furniture by hand: quads, boxes and beams between two points. Every face is two-sided. */
public final class Quads {
    private Quads() {
    }

    public static void vertex(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    /** A quad through four corners (in order around it), seen from both sides. */
    public static void quad(PoseStack.Pose p, VertexConsumer vc, float[] a, float[] b, float[] c, float[] d, float u0, float v0, float u1, float v1, int color, int light) {
        Vector3f n = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]).cross(new Vector3f(d[0] - a[0], d[1] - a[1], d[2] - a[2]));
        if (n.lengthSquared() < 1e-12f) n.set(0, 1, 0);
        n.normalize();
        vertex(p, vc, a[0], a[1], a[2], u0, v0, color, light, n.x, n.y, n.z);
        vertex(p, vc, b[0], b[1], b[2], u0, v1, color, light, n.x, n.y, n.z);
        vertex(p, vc, c[0], c[1], c[2], u1, v1, color, light, n.x, n.y, n.z);
        vertex(p, vc, d[0], d[1], d[2], u1, v0, color, light, n.x, n.y, n.z);
        vertex(p, vc, d[0], d[1], d[2], u1, v0, color, light, -n.x, -n.y, -n.z);
        vertex(p, vc, c[0], c[1], c[2], u1, v1, color, light, -n.x, -n.y, -n.z);
        vertex(p, vc, b[0], b[1], b[2], u0, v1, color, light, -n.x, -n.y, -n.z);
        vertex(p, vc, a[0], a[1], a[2], u0, v0, color, light, -n.x, -n.y, -n.z);
    }

    /** An axis-aligned box; textures are mapped by size (1 block = the whole texture), like block models. */
    public static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        float sx = Math.min(1, x1 - x0), sy = Math.min(1, y1 - y0), sz = Math.min(1, z1 - z0); // stretched past one block: no texture wrapping
        quad(p, vc, new float[]{x0, y1, z0}, new float[]{x0, y1, z1}, new float[]{x1, y1, z1}, new float[]{x1, y1, z0}, 0, 0, sx, sz, color, light);
        quad(p, vc, new float[]{x0, y0, z1}, new float[]{x0, y0, z0}, new float[]{x1, y0, z0}, new float[]{x1, y0, z1}, 0, 0, sx, sz, color, light);
        quad(p, vc, new float[]{x0, y1, z1}, new float[]{x0, y0, z1}, new float[]{x1, y0, z1}, new float[]{x1, y1, z1}, 0, 0, sx, sy, color, light);
        quad(p, vc, new float[]{x1, y1, z0}, new float[]{x1, y0, z0}, new float[]{x0, y0, z0}, new float[]{x0, y1, z0}, 0, 0, sx, sy, color, light);
        quad(p, vc, new float[]{x1, y1, z1}, new float[]{x1, y0, z1}, new float[]{x1, y0, z0}, new float[]{x1, y1, z0}, 0, 0, sz, sy, color, light);
        quad(p, vc, new float[]{x0, y1, z0}, new float[]{x0, y0, z0}, new float[]{x0, y0, z1}, new float[]{x0, y1, z1}, 0, 0, sz, sy, color, light);
    }

    /** A square beam of width {@code w} from point a to point b (ropes, slanted legs). */
    public static void beam(PoseStack.Pose p, VertexConsumer vc, float ax, float ay, float az, float bx, float by, float bz, float w, int color, int light) {
        Vector3f d = new Vector3f(bx - ax, by - ay, bz - az);
        float len = d.length();
        if (len < 1e-4f) return;
        d.div(len);
        Vector3f up = Math.abs(d.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f s1 = new Vector3f(d).cross(up).normalize().mul(w / 2);
        Vector3f s2 = new Vector3f(d).cross(s1).normalize().mul(w / 2);
        float[][] ring = new float[4][];
        float[][] ring2 = new float[4][];
        float[][] sgn = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int i = 0; i < 4; i++) {
            float ox = s1.x * sgn[i][0] + s2.x * sgn[i][1], oy = s1.y * sgn[i][0] + s2.y * sgn[i][1], oz = s1.z * sgn[i][0] + s2.z * sgn[i][1];
            ring[i] = new float[]{ax + ox, ay + oy, az + oz};
            ring2[i] = new float[]{bx + ox, by + oy, bz + oz};
        }
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            quad(p, vc, ring[i], ring2[i], ring2[j], ring[j], 0, 0, Math.min(1, w), Math.min(1, len), color, light);
        }
    }
}
