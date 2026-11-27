package com.beckytidus.girlfriendmod.anim;

/**
 * One frame of an animation: for every bone, whether it is driven and to what.
 * Rotations are degrees in Minecraft's model convention; positions are pixels
 * (1/16 block) with +x = her left, +y = up, +z = forward.
 */
public final class PoseSample {
    public final boolean[] hasRot = new boolean[Bone.COUNT];
    public final boolean[] hasPos = new boolean[Bone.COUNT];
    public final boolean[] additive = new boolean[Bone.COUNT];
    public final float[][] rot = new float[Bone.COUNT][3];
    public final float[][] pos = new float[Bone.COUNT][3];
    public float[] rootPivot = new float[3];

    public void clear() {
        for (int i = 0; i < Bone.COUNT; i++) {
            hasRot[i] = false;
            hasPos[i] = false;
            additive[i] = false;
        }
    }
}
