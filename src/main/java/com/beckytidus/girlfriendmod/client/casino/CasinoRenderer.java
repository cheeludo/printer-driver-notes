package com.beckytidus.girlfriendmod.client.casino;

import com.beckytidus.girlfriendmod.block.CasinoBlockEntity;
import com.beckytidus.girlfriendmod.block.CasinoBlocks;
import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.interaction.Casino;
import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.world.phys.Vec3;

/**
 * The casino machines moving: the slot machine's three reels roll and stop one by one behind its glass, and the
 * roulette wheel spins with the ball running the other way until it drops into the winning pocket.
 */
@Environment(EnvType.CLIENT)
public class CasinoRenderer implements BlockEntityRenderer<CasinoBlockEntity, CasinoRenderer.State> {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private static final Identifier WOOD = Identifier.withDefaultNamespace("textures/block/dark_oak_planks.png");
    private static final Identifier GOLD = Identifier.withDefaultNamespace("textures/block/gold_block.png");

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        boolean slots;
        float t = 1e6f;
        final int[] reels = {6, 6, 6};
        int number = 0;
        int seq;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CasinoBlockEntity be, State s, float pt, Vec3 cam, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, s, crumbling);
        var bs = be.getBlockState();
        s.slots = bs.getBlock() instanceof CasinoBlocks.SlotMachine;
        if (bs.hasProperty(FurnitureBlock.FACING)) s.facing = bs.getValue(FurnitureBlock.FACING);
        s.t = CasinoClient.elapsed(be, pt);
        s.seq = be.seq;
        String[] f = be.parts();
        if (f.length >= 2 && f[0].equals("slots")) {
            String[] r = f[1].split(",");
            for (int i = 0; i < 3 && i < r.length; i++) s.reels[i] = parse(r[i]);
        } else if (f.length >= 2 && f[0].equals("wheel")) s.number = parse(f[1]);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.facing.toYRot() + 180)));
        pose.translate(-0.5, 0, -0.5);
        if (s.slots) reels(s, pose, c);
        else wheel(s, pose, c);
        pose.popPose();
    }

    /** The reels behind the glass (front = south side of the north-facing model, at z = 14 px, window x 3..13, y 8..13). */
    private static void reels(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = 0xF000F0; // lit from inside
        float z = 14.06f / 16, y0 = 8.2f / 16, y1 = 12.8f / 16, n = Casino.SYMBOLS.length;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SlotScreen.SYMBOLS), (p, vc) -> {
            for (int i = 0; i < 3; i++) {
                float x0 = (3.3f + i * 3.3f) / 16, x1 = x0 + 3.0f / 16;
                float stop = 18 + i * 12;
                float scroll = s.t < stop ? s.t * 0.9f + i * 2.3f : 0;
                float center = s.reels[i] - scroll; // in symbols
                // show 1.4 symbols, centred on the result (the strip holds the symbols twice, so this never runs off its end)
                float p0 = center - 0.2f;
                p0 = p0 - (float) Math.floor(p0 / n) * n;
                float v0 = p0 / (2 * n), v1 = (p0 + 1.4f) / (2 * n);
                Quads.quad(p, vc, new float[]{x0, y1, z}, new float[]{x0, y0, z}, new float[]{x1, y0, z}, new float[]{x1, y1, z}, 0, v0, 1, v1, -1, light);
            }
        });
    }

    /** The wheel, on the right of the table top (centre x 10.5, z 8 px, y 14 px; the model faces north, you stand at the south). */
    private static void wheel(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = s.lightCoords;
        float cx = 10.5f / 16, cy = 14.3f / 16, cz = 8f / 16, r = 4.6f / 16, rin = 2.4f / 16;
        int pockets = Casino.WHEEL_ORDER.length;
        float t = Math.min(1, s.t / Casino.WHEEL_TICKS);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        float wheelAngle = (float) (ease * Math.PI * 6 + s.seq * 1.3); // spins, slows down
        int pocket = 0;
        for (int i = 0; i < pockets; i++) if (Casino.WHEEL_ORDER[i] == s.number) pocket = i;
        float slot = (float) (2 * Math.PI / pockets);
        // the ball runs the other way, then falls into its pocket
        float ballRel = pocket * slot + slot / 2 + (float) ((1 - ease) * -Math.PI * 10);
        float ballR = t < 0.7f ? r + 0.01f : r - (r - (rin + r) / 2) * Math.min(1, (t - 0.7f) / 0.2f);
        pose.pushPose();
        pose.translate(cx, cy, cz);
        pose.mulPose(new org.joml.Matrix4f().rotationY(wheelAngle));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            for (int i = 0; i < pockets; i++) {
                int num = Casino.WHEEL_ORDER[i];
                int col = num == 0 || num == Casino.DOUBLE_ZERO ? 0xFF1E8A3C : Casino.RED.contains(num) ? 0xFFC0303A : 0xFF1C1C1E;
                double a0 = i * slot, a1 = a0 + slot;
                float[] o0 = {(float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r}, o1 = {(float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r};
                float[] i0 = {(float) Math.cos(a0) * rin, 0, (float) Math.sin(a0) * rin}, i1 = {(float) Math.cos(a1) * rin, 0, (float) Math.sin(a1) * rin};
                Quads.quad(p, vc, i0, o0, o1, i1, 0, 0, 1, 1, col, light);
                // a gold fret between pockets
                Quads.beam(p, vc, i0[0], 0.004f, i0[2], o0[0], 0.004f, o0[2], 0.006f, 0xFFE7C25A, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WOOD), (p, vc) -> {
            // the cone in the middle and the turret
            Quads.box(p, vc, -rin, -0.01f, -rin, rin, 0.03f, rin, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
            Quads.box(p, vc, -0.02f, 0.03f, -0.02f, 0.02f, 0.09f, 0.02f, -1, light);
            Quads.beam(p, vc, -0.07f, 0.08f, 0, 0.07f, 0.08f, 0, 0.015f, -1, light);
            Quads.beam(p, vc, 0, 0.08f, -0.07f, 0, 0.08f, 0.07f, 0.015f, -1, light);
        });
        // the ball (it rides on the wheel once it lands, so it's drawn in the wheel's frame)
        float bx = (float) Math.cos(ballRel) * ballR, bz = (float) Math.sin(ballRel) * ballR, bs = 0.022f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> Quads.box(p, vc, bx - bs, 0.006f, bz - bs, bx + bs, 0.006f + 2 * bs, bz + bs, 0xFFFFFFFF, light));
        pose.popPose();
    }

    private static int parse(String v) {
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
