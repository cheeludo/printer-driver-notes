package com.beckytidus.girlfriendmod.client.furniture;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.block.HifiBlocks;
import com.beckytidus.girlfriendmod.block.HifiOutputBlockEntity;
import com.beckytidus.girlfriendmod.client.music.HifiAudio;
import com.beckytidus.girlfriendmod.client.music.HifiPlayer;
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
 * The hi-fi moving: speaker and subwoofer cones pump with the music, and a wall TV that's on and wired to a playing
 * amp shows a bar visualizer over its picture.
 */
@Environment(EnvType.CLIENT)
public class HifiRenderer implements BlockEntityRenderer<HifiOutputBlockEntity, HifiRenderer.State> {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private static final Identifier CONE = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/speaker_cone.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        String kind = "";
        boolean lit;
        float level;
        final float[] bands = new float[8];
        boolean playing;
        float time;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true; // the TV is wider than its block
    }

    @Override
    public void extractRenderState(HifiOutputBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        var bs = be.getBlockState();
        if (bs.getBlock() instanceof HifiBlocks.WallTv) {
            state.kind = "tv";
            state.facing = bs.getValue(HifiBlocks.WallTv.FACING);
            state.lit = bs.getValue(HifiBlocks.WallTv.LIT);
        } else {
            state.kind = bs.getBlock() instanceof HifiBlocks.Subwoofer ? "sub" : "speaker";
            if (bs.hasProperty(FurnitureBlock.FACING)) state.facing = bs.getValue(FurnitureBlock.FACING);
        }
        HifiAudio.Tap tap = HifiPlayer.tapAt(be.getBlockPos());
        state.playing = tap != null;
        // ease the level so the cone moves smoothly between audio buffers
        float target = tap == null ? 0 : tap.level;
        state.level = target;
        if (tap != null) System.arraycopy(tap.bands, 0, state.bands, 0, state.bands.length);
        else java.util.Arrays.fill(state.bands, 0);
        state.time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() + partialTick);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot() + 180)));
        pose.translate(-0.5, 0, -0.5);
        int light = state.lightCoords;
        switch (state.kind) {
            case "tv" -> {
                if (state.lit && state.playing) visualizer(state, pose, collector);
                else if (state.lit) pcScreen(pose, collector); // on, no music: it shows your PC's monitor
            }
            case "sub" -> {
                // one big cone on the front (south side of the north-facing model), a little in front of the coloured ring
                // (at the same depth as the ring it flickered or vanished, depending on which way the sub faced)
                float push = state.level * 0.09f;
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CONE), (p, vc) -> cone(p, vc, 2.5f, 1.5f, 13.5f, 12.5f, 15.2f, push, light));
            }
            default -> {
                // tweeter and woofer
                float push = state.level * 0.05f;
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CONE), (p, vc) -> {
                    cone(p, vc, 4f, 2f, 12f, 10f, 13.05f, push, light);          // woofer
                    cone(p, vc, 6.2f, 11.2f, 9.8f, 14.8f, 13.05f, push * 0.4f, light); // tweeter
                });
            }
        }
        pose.popPose();
    }

    /** A round speaker cone on the front (south) face, in pixels; it pushes out by {@code push} blocks with the beat. */
    private static void cone(PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer vc, float x0, float y0, float x1, float y1, float z, float push, int light) {
        float a = x0 / 16, b = y0 / 16, c = x1 / 16, d = y1 / 16, zz = z / 16 + push;
        // the face, the whole cone texture on it (left = low x as seen from the front)
        Quads.quad(p, vc, new float[]{c, d, zz}, new float[]{c, b, zz}, new float[]{a, b, zz}, new float[]{a, d, zz}, 0, 0, 1, 1, -1, light);
    }

    /** Your PC's monitor on the TV (fitted into the screen, black bars if the shapes differ). */
    private static void pcScreen(PoseStack pose, SubmitNodeCollector collector) {
        com.beckytidus.girlfriendmod.client.pc.PcFeed.Info feed = com.beckytidus.girlfriendmod.client.pc.PcFeed.use(0);
        if (feed == null) return;
        float x0 = -13 / 16f, x1 = 29 / 16f, y0 = -2 / 16f, y1 = 21 / 16f, z = 13.68f / 16;
        float sw = x1 - x0, sh = y1 - y0, aspect = feed.width() / (float) Math.max(1, feed.height());
        float w = sw, h = sw / aspect;
        if (h > sh) {
            h = sh;
            w = sh * aspect;
        }
        float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
        float a = cx - w / 2, b = cx + w / 2, c = cy - h / 2, d = cy + h / 2;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) ->
            Quads.quad(p, vc, new float[]{x0, y1, z + 0.001f}, new float[]{x0, y0, z + 0.001f}, new float[]{x1, y0, z + 0.001f}, new float[]{x1, y1, z + 0.001f}, 0, 0, 1, 1, 0xFF050507, FULL_BRIGHT));
        // the screen faces north here (you look at it going south): your left is +x, so u runs from b to a
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(feed.id()), (p, vc) ->
            Quads.quad(p, vc, new float[]{b, d, z}, new float[]{b, c, z}, new float[]{a, c, z}, new float[]{a, d, z}, 0, 0, 1, 1, -1, FULL_BRIGHT));
    }

    /** Bars over the screen (the screen faces north in the model, at z = 13.8 px, from x -13..29 px and y -2..21 px). */
    private static void visualizer(State state, PoseStack pose, SubmitNodeCollector collector) {
        float x0 = -13 / 16f, x1 = 29 / 16f, y0 = -2 / 16f, y1 = 21 / 16f, z = 13.7f / 16;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            // dim the picture behind the bars
            Quads.quad(p, vc, new float[]{x0, y1, z + 0.002f}, new float[]{x0, y0, z + 0.002f}, new float[]{x1, y0, z + 0.002f}, new float[]{x1, y1, z + 0.002f},
                0, 0, 1, 1, 0xFF140C1E, FULL_BRIGHT);
            int n = state.bands.length * 2;
            float gap = 0.02f, w = (x1 - x0 - gap) / n;
            for (int i = 0; i < n; i++) {
                float v = state.bands[Math.min(state.bands.length - 1, i / 2)];
                v = Math.max(0.04f, Math.min(1, v * (0.85f + 0.3f * (float) Math.sin(state.time * 0.35f + i))));
                float bx0 = x0 + gap + i * w, bx1 = bx0 + w - gap, top = y0 + 0.04f + v * (y1 - y0 - 0.1f);
                float t = i / (float) (n - 1);
                int col = 0xFF000000 | ((int) (245 - 90 * t) << 16) | ((int) (120 + 40 * t) << 8) | (int) (200 + 55 * t);
                Quads.quad(p, vc, new float[]{bx0, top, z}, new float[]{bx0, y0 + 0.04f, z}, new float[]{bx1, y0 + 0.04f, z}, new float[]{bx1, top, z}, 0, 0, 1, 1, col, FULL_BRIGHT);
                // a little peak cap
                Quads.quad(p, vc, new float[]{bx0, top + 0.035f, z}, new float[]{bx0, top + 0.015f, z}, new float[]{bx1, top + 0.015f, z}, new float[]{bx1, top + 0.035f, z}, 0, 0, 1, 1, 0xFFFFFFFF, FULL_BRIGHT);
            }
        });
    }
}
