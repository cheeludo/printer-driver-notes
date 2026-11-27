package com.beckytidus.girlfriendmod.client.furniture;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.block.HammockBlock;
import com.beckytidus.girlfriendmod.block.HammockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/**
 * The big hammock: two A-frames of wood at the ends, ropes down to spreader bars, and the cloth sagging low in
 * the middle (and a little up at its sides, like a real hammock).
 */
@Environment(EnvType.CLIENT)
public class HammockRenderer implements BlockEntityRenderer<HammockBlockEntity, HammockRenderer.State> {
    private static final Identifier ROPE = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/rope.png");
    private static final float END = 2.95f, CLOTH_END = 2.55f, HALF_W = 0.82f, POST_H = 2.35f;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        DyeColor color = DyeColor.PINK;
        FurnitureBlock.Wood wood = FurnitureBlock.Wood.OAK;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public void extractRenderState(HammockBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        var bs = be.getBlockState();
        if (bs.hasProperty(HammockBlock.FACING)) state.facing = bs.getValue(HammockBlock.FACING);
        if (bs.hasProperty(HammockBlock.COLOR)) state.color = bs.getValue(HammockBlock.COLOR);
        if (bs.hasProperty(HammockBlock.WOOD)) state.wood = bs.getValue(HammockBlock.WOOD);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        pose.pushPose();
        // to the middle of the 2x6; local +z runs along the length, +x across it
        Direction f = state.facing, cw = f.getClockWise();
        pose.translate(0.5 + cw.getStepX() * 0.5 + f.getStepX() * 2.5, 0, 0.5 + cw.getStepZ() * 0.5 + f.getStepZ() * 2.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-f.toYRot() + 180)));
        Identifier wool = Identifier.withDefaultNamespace("textures/block/" + state.color.getSerializedName() + "_wool.png");
        Identifier planks = Identifier.withDefaultNamespace("textures/block/" + state.wood.getSerializedName() + "_planks.png");
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(planks), (p, vc) -> {
            for (float z : new float[]{-END, END}) {
                float s = Math.signum(z);
                // an A-frame at each end: two slanted legs meeting at the top, a foot and a bar across
                for (float x : new float[]{-HALF_W - 0.12f, HALF_W + 0.12f}) {
                    Quads.beam(p, vc, x, 0, z + s * 0.35f, x, POST_H, z, 0.14f, -1, light);
                    Quads.beam(p, vc, x, 0, z - s * 0.25f, x, POST_H - 0.1f, z, 0.12f, -1, light);
                    Quads.box(p, vc, x - 0.09f, 0, z - s * 0.3f - 0.3f, x + 0.09f, 0.08f, z - s * 0.3f + 0.45f, -1, light);
                }
                Quads.box(p, vc, -HALF_W - 0.22f, POST_H - 0.12f, z - 0.07f, HALF_W + 0.22f, POST_H + 0.02f, z + 0.07f, -1, light);
                // the spreader bar holding the cloth open
                float y = (float) HammockBlock.clothHeight(CLOTH_END) + 0.02f, cz = s * CLOTH_END;
                Quads.box(p, vc, -HALF_W - 0.06f, y - 0.04f, cz - 0.04f, HALF_W + 0.06f, y + 0.04f, cz + 0.04f, -1, light);
            }
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ROPE), (p, vc) -> {
            for (float s : new float[]{-1, 1}) {
                float y = (float) HammockBlock.clothHeight(CLOTH_END) + 0.04f;
                for (float x : new float[]{-HALF_W, -HALF_W / 3, HALF_W / 3, HALF_W})
                    Quads.beam(p, vc, x, y, s * CLOTH_END, x * 0.15f, POST_H - 0.12f, s * END, 0.035f, -1, light);
            }
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(wool), (p, vc) -> cloth(p, vc, light));
        pose.popPose();
    }

    /** The cloth: a grid that sags along its length and curls up a little at its sides. */
    private static void cloth(PoseStack.Pose p, VertexConsumer vc, int light) {
        int nz = 24, nx = 8;
        float[][][] g = new float[nz + 1][nx + 1][];
        for (int i = 0; i <= nz; i++) {
            float z = -CLOTH_END + 2 * CLOTH_END * i / nz;
            float base = (float) HammockBlock.clothHeight(z);
            float curl = 0.14f * (1 - Math.abs(z) / CLOTH_END); // deeper in the middle, flat at the bars
            for (int j = 0; j <= nx; j++) {
                float x = -HALF_W + 2 * HALF_W * j / nx;
                float t = x / HALF_W;
                g[i][j] = new float[]{x, base + curl * t * t, z};
            }
        }
        for (int i = 0; i < nz; i++) {
            for (int j = 0; j < nx; j++) {
                float u0 = (j % 4) / 4f, u1 = u0 + 0.25f, v0 = (i % 4) / 4f, v1 = v0 + 0.25f; // a quarter block of wool per cell
                Quads.quad(p, vc, g[i][j], g[i + 1][j], g[i + 1][j + 1], g[i][j + 1], u0, v0, u1, v1, -1, light);
            }
        }
    }
}
