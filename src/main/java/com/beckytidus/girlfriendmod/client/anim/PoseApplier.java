package com.beckytidus.girlfriendmod.client.anim;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.anim.Bone;
import com.beckytidus.girlfriendmod.anim.PoseSample;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;

/** Writes sampled animation layers onto model parts (bones) and the pose stack (root). Render thread only. */
@Environment(EnvType.CLIENT)
public final class PoseApplier {
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final int PARTS = 6; // every Bone except ROOT

    // [bone][rx, ry, rz, x, y, z]; rotations radians for parts, degrees for the root
    private static final float[][] cur = new float[Bone.COUNT][6];
    private static final float[][] from = new float[Bone.COUNT][6];
    private static final float[][] to = new float[Bone.COUNT][6];

    private PoseApplier() {
    }

    /** parts in Bone order: head, body, right arm, left arm, right leg, left leg. Layers apply bottom to top. */
    public static void applyBones(ModelPart[] parts, AnimChannel.Layer... layers) {
        boolean any = false;
        for (AnimChannel.Layer l : layers) any |= l != null && l.isActive();
        if (!any) return;
        for (int i = 0; i < PARTS; i++) {
            ModelPart p = parts[i];
            float[] c = cur[i];
            c[0] = p.xRot;
            c[1] = p.yRot;
            c[2] = p.zRot;
            c[3] = p.x;
            c[4] = p.y;
            c[5] = p.z;
        }
        for (AnimChannel.Layer layer : layers) {
            if (layer == null || !layer.isActive()) continue;
            for (int i = 0; i < PARTS; i++) {
                compose(cur[i], layer.hasFrom ? layer.fromSample : null, i, from[i], DEG);
                compose(cur[i], layer.hasTo ? layer.toSample : null, i, to[i], DEG);
                lerp(from[i], to[i], layer.weight, cur[i]);
            }
        }
        for (int i = 0; i < PARTS; i++) {
            ModelPart p = parts[i];
            float[] c = cur[i];
            p.xRot = c[0];
            p.yRot = c[1];
            p.zRot = c[2];
            p.x = c[3];
            p.y = c[4];
            p.z = c[5];
        }
    }

    /** How far the animations are turning her whole body round right now (degrees), without drawing anything. */
    public static float rootYaw(AnimChannel.Layer... layers) {
        int r = Bone.ROOT.ordinal();
        float[] c = new float[6], f = new float[6], t = new float[6];
        for (AnimChannel.Layer layer : layers) {
            if (layer == null || !layer.isActive()) continue;
            compose(c, layer.hasFrom ? layer.fromSample : null, r, f, 1f);
            compose(c, layer.hasTo ? layer.toSample : null, r, t, 1f);
            lerp(f, t, layer.weight, c);
        }
        return c[1];
    }

    /** Moves/rotates the whole body. Call with the pose stack in model space (inside LivingEntityRenderer#scale). */
    public static void applyRoot(PoseStack poseStack, AnimChannel.Layer... layers) {
        int r = Bone.ROOT.ordinal();
        float[] c = cur[r];
        java.util.Arrays.fill(c, 0f);
        float[] pivot = null;
        for (AnimChannel.Layer layer : layers) {
            if (layer == null || !layer.isActive()) continue;
            compose(c, layer.hasFrom ? layer.fromSample : null, r, from[r], 1f);
            compose(c, layer.hasTo ? layer.toSample : null, r, to[r], 1f);
            lerp(from[r], to[r], layer.weight, c);
            PoseSample dominant = layer.hasTo && (layer.weight >= 0.5f || !layer.hasFrom) ? layer.toSample : layer.hasFrom ? layer.fromSample : null;
            if (dominant != null && (dominant.hasRot[r] || dominant.hasPos[r])) pivot = dominant.rootPivot;
        }
        boolean rotates = c[0] != 0 || c[1] != 0 || c[2] != 0;
        if (!rotates && c[3] == 0 && c[4] == 0 && c[5] == 0) return;
        poseStack.translate(c[3] / 16f, c[4] / 16f, c[5] / 16f);
        if (rotates) {
            float px = 0, py = 0, pz = 0;
            if (pivot != null) {
                px = pivot[0] / 16f;
                py = -pivot[1] / 16f;
                pz = -pivot[2] / 16f;
            }
            poseStack.translate(px, py, pz);
            if (c[2] != 0) poseStack.rotateDegrees(Axis.ZP, c[2]);
            if (c[1] != 0) poseStack.rotateDegrees(Axis.YP, c[1]);
            if (c[0] != 0) poseStack.rotateDegrees(Axis.XP, c[0]);
            poseStack.translate(-px, -py, -pz);
        }
    }

    /** base + sample -> out. Positions are converted from (left, up, forward) to model space (x, -y, -z). */
    private static void compose(float[] base, PoseSample s, int bone, float[] out, float rotScale) {
        System.arraycopy(base, 0, out, 0, 6);
        if (s == null) return;
        if (s.hasRot[bone]) {
            float[] rot = s.rot[bone];
            for (int k = 0; k < 3; k++) out[k] = (s.additive[bone] ? base[k] : 0f) + rot[k] * rotScale;
        }
        if (s.hasPos[bone]) {
            float[] pos = s.pos[bone];
            out[3] = base[3] + pos[0];
            out[4] = base[4] - pos[1];
            out[5] = base[5] - pos[2];
        }
    }

    private static void lerp(float[] a, float[] b, float w, float[] out) {
        for (int k = 0; k < 6; k++) out[k] = a[k] + (b[k] - a[k]) * w;
    }
}
