package com.beckytidus.girlfriendmod.client.ride;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.TrainCarEntity;
import com.beckytidus.girlfriendmod.ride.Cabin;
import com.beckytidus.girlfriendmod.ride.Trains;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * A train's carriages from outside: the streamlined engine (a rounded nose, the windscreen, a headlight, the line's
 * colour down its side) and the coaches (cream over dark green, a gold line, big windows, the line's colour stripe),
 * on bogies whose wheels turn. From inside the dining car, the car is drawn round you instead.
 */
@Environment(EnvType.CLIENT)
public class TrainRenderer extends EntityRenderer<TrainCarEntity, TrainRenderer.State> {
    private static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier CREAM = vanilla("white_terracotta"), GREEN = vanilla("green_concrete"), GOLD = vanilla("gold_block"), ROOF = vanilla("light_gray_concrete"),
        DARK = vanilla("black_concrete"), GLASS = vanilla("black_stained_glass"), LIGHT = vanilla("white_concrete"), METAL = vanilla("iron_block"), STRIPE = vanilla("white_concrete");
    private static final int GLOW = 0xF000F0;
    /** For tests. */
    public static volatile long drawn;

    public static class State extends EntityRenderState {
        float yaw, pitch, wheel, age, speed;
        int car, line;
        boolean cabin;
    }

    public TrainRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 2f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TrainCarEntity e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        s.yaw = Mth.rotLerp(pt, e.yRotO, e.getYRot());
        s.pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
        s.wheel = Mth.lerp(pt, e.wheelO, e.wheel);
        s.age = e.tickCount + pt;
        s.speed = e.speed;
        s.car = e.car();
        s.line = e.line();
        s.cabin = s.car == Trains.RIDE_CAR && CabinRenderer.riding(e);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        if (s.cabin) {
            Cabin cab = Cabin.train();
            int hidden = CabinRenderer.hidden(cab, camera.pos, s.x, s.y, s.z, s.yaw);
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
            CabinRenderer.draw(cab, pose, c, light, s.age, hidden, false);
            pose.popPose();
            super.submit(s, pose, c, camera);
            return;
        }
        drawn++;
        int stripe = 0xFF000000 | com.beckytidus.girlfriendmod.city.Railway.LINE_COLOURS[Math.min(s.line, com.beckytidus.girlfriendmod.city.Railway.LINE_COLOURS.length - 1)];
        float rock = (float) Math.sin(s.age * 0.35f) * Math.min(1, s.speed) * 0.6f;
        pose.pushPose();
        pose.translate(0, 1.6, 0);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.pitch)));
        pose.mulPose(new org.joml.Matrix4f().rotationZ((float) Math.toRadians(rock)));
        pose.translate(0, -1.6, 0);
        boolean engine = s.car == 0;
        float front = 4.5f, back = -4.5f;
        if (s.line == 1) {
            highSpeed(c, pose, engine, stripe, light);
            bogies(s, pose, c, light);
            pose.popPose();
            super.submit(s, pose, c, camera);
            return;
        }
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GREEN), (p, vc) -> {
            Quads.box(p, vc, -1.45f, 0.55f, back, 1.45f, 1.75f, engine ? 2.6f : front, 0xFF2E5A3E, light);
            if (engine) {
                // the nose: rounding down and in to a point
                Quads.box(p, vc, -1.4f, 0.55f, 2.6f, 1.4f, 1.6f, 3.6f, 0xFF2E5A3E, light);
                Quads.box(p, vc, -1.2f, 0.55f, 3.6f, 1.2f, 1.4f, 4.3f, 0xFF2E5A3E, light);
                Quads.box(p, vc, -0.85f, 0.55f, 4.3f, 0.85f, 1.15f, 4.8f, 0xFF2E5A3E, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CREAM), (p, vc) -> {
            if (engine) {
                Quads.box(p, vc, -1.45f, 1.75f, back, 1.45f, 3.5f, 1.2f, 0xFFF3E7D2, light);
                Quads.box(p, vc, -1.4f, 1.6f, 1.2f, 1.4f, 3.2f, 2.6f, 0xFFF3E7D2, light);
                Quads.box(p, vc, -1.3f, 1.4f, 2.6f, 1.3f, 2.6f, 3.6f, 0xFFF3E7D2, light);
            } else {
                // posts between the big windows
                for (float z : new float[]{-4.45f, -2.4f, 0f, 2.4f, 4.45f}) Quads.box(p, vc, -1.46f, 1.75f, z - 0.16f, 1.46f, 3.0f, z + 0.16f, 0xFFF3E7D2, light);
                Quads.box(p, vc, -1.45f, 3.0f, back, 1.45f, 3.5f, front, 0xFFF3E7D2, light);
            }
        });
        if (!engine) c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLASS), (p, vc) -> {
            Quads.box(p, vc, -1.44f, 1.75f, back + 0.1f, 1.44f, 3.0f, front - 0.1f, 0xB0FFFFFF, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            if (engine) {
                Quads.quad(p, vc, new float[]{-1.25f, 3.15f, 2.65f}, new float[]{-1.2f, 2.55f, 3.55f}, new float[]{1.2f, 2.55f, 3.55f}, new float[]{1.25f, 3.15f, 2.65f}, 0, 0, 1, 1, 0xFF1A2430, light);
                for (float x : new float[]{-1.46f, 1.45f}) Quads.box(p, vc, x, 2.2f, 1.4f, x + 0.01f, 2.9f, 2.4f, 0xFF1A2430, light);
            }
            // under the floor, the gangway at each end
            Quads.box(p, vc, -1.2f, 0.45f, back + 0.4f, 1.2f, 0.55f, front - 0.4f, -1, light);
            Quads.box(p, vc, -0.7f, 0.7f, back - 0.25f, 0.7f, 3.2f, back, -1, light);
            if (!engine) Quads.box(p, vc, -0.7f, 0.7f, front, 0.7f, 3.2f, front + 0.25f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
            Quads.box(p, vc, -1.465f, 1.7f, back, 1.465f, 1.76f, engine ? 2.6f : front, -1, light);
            if (engine) Quads.box(p, vc, -0.06f, 1.2f, 4.79f, 0.06f, 1.4f, 4.82f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(STRIPE), (p, vc) -> {
            Quads.box(p, vc, -1.47f, 1.05f, back, 1.47f, 1.25f, engine ? 2.6f : front, stripe, light);
            if (engine) {
                Quads.box(p, vc, -1.42f, 1.05f, 2.6f, 1.42f, 1.25f, 3.6f, stripe, light);
                Quads.box(p, vc, -1.22f, 1.05f, 3.6f, 1.22f, 1.25f, 4.32f, stripe, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(ROOF), (p, vc) -> {
            Quads.box(p, vc, -1.3f, 3.5f, back, 1.3f, 3.7f, engine ? 1.2f : front, -1, light);
            Quads.box(p, vc, -0.9f, 3.7f, back + 0.2f, 0.9f, 3.82f, (engine ? 1.2f : front) - 0.2f, -1, light);
        });
        if (engine) c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.3f, 0.75f, 4.8f, 0.3f, 1.0f, 4.84f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, -0.12f, 2.9f, 2.7f, 0.12f, 3.05f, 2.75f, 0xFFFFF6D8, GLOW);
        });
        bogies(s, pose, c, light);
        pose.popPose();
        super.submit(s, pose, c, camera);
    }

    /**
     * The high-speed train: sleek and white, a long pointed nose sloping down to the front on the engine, a dark band of
     * windows the whole length, the line's red down the side, a silver roof.
     */
    private static void highSpeed(SubmitNodeCollector c, PoseStack pose, boolean engine, int stripe, int light) {
        float back = -4.5f, front = 4.5f, body = engine ? 0.8f : front;
        int white = 0xFFF2F4F6, silver = 0xFFB8BEC6, glassCol = 0xFF1A2430;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -1.45f, 0.55f, back, 1.45f, 3.35f, body, white, light);
            if (engine) {
                // the nose: lower and narrower toward the front, in steps that read as one long slope
                float[][] nose = {{0.8f, 1.8f, 1.44f, 3.1f}, {1.8f, 2.7f, 1.4f, 2.7f}, {2.7f, 3.5f, 1.3f, 2.25f}, {3.5f, 4.2f, 1.12f, 1.8f}, {4.2f, 4.75f, 0.85f, 1.4f}, {4.75f, 5.05f, 0.5f, 1.05f}};
                for (float[] n : nose) Quads.box(p, vc, -n[2], 0.55f, n[0], n[2], n[3], n[1], white, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            // the windows, a dark band along both sides; the windscreen on the nose
            Quads.box(p, vc, -1.465f, 2.05f, back + 0.3f, 1.465f, 2.75f, body - (engine ? 0.1f : 0.3f), glassCol, light);
            if (engine) Quads.quad(p, vc, new float[]{-1.1f, 3.05f, 1.0f}, new float[]{-0.95f, 2.3f, 2.9f}, new float[]{0.95f, 2.3f, 2.9f}, new float[]{1.1f, 3.05f, 1.0f}, 0, 0, 1, 1, glassCol, light);
            Quads.box(p, vc, -1.2f, 0.45f, back + 0.4f, 1.2f, 0.55f, front - 0.4f, -1, light);
            Quads.box(p, vc, -0.7f, 0.7f, back - 0.25f, 0.7f, 3.2f, back, -1, light);
            if (!engine) Quads.box(p, vc, -0.7f, 0.7f, front, 0.7f, 3.2f, front + 0.25f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(STRIPE), (p, vc) -> {
            Quads.box(p, vc, -1.47f, 1.0f, back, 1.47f, 1.35f, body, stripe, light);
            Quads.box(p, vc, -1.47f, 1.9f, back, 1.47f, 1.98f, body, stripe, light);
            if (engine) {
                Quads.box(p, vc, -1.42f, 1.0f, 0.8f, 1.42f, 1.35f, 2.7f, stripe, light);
                Quads.box(p, vc, -1.32f, 1.0f, 2.7f, 1.32f, 1.3f, 3.5f, stripe, light);
                Quads.box(p, vc, -1.14f, 0.95f, 3.5f, 1.14f, 1.2f, 4.2f, stripe, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(METAL), (p, vc) -> {
            Quads.box(p, vc, -1.25f, 3.35f, back, 1.25f, 3.55f, engine ? 0.8f : front, silver, light);
            if (!engine) Quads.box(p, vc, -0.3f, 3.55f, -1.2f, 0.3f, 3.75f, 1.2f, silver, light); // (the pantograph's base)
        });
        if (engine) c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.75f, 0.85f, 4.5f, -0.45f, 1.05f, 4.78f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.45f, 0.85f, 4.5f, 0.75f, 1.05f, 4.78f, 0xFFFFF6D8, GLOW);
        });
    }

    private static void bogies(State s, PoseStack pose, SubmitNodeCollector c, int light) {
        // bogies: a frame and four wheels each, turning
        for (float bz : new float[]{-3.2f, 3.2f}) {
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> Quads.box(p, vc, -1.05f, 0.25f, bz - 1.0f, 1.05f, 0.45f, bz + 1.0f, -1, light));
            for (float wz : new float[]{bz - 0.6f, bz + 0.6f})
                for (float wx : new float[]{-0.95f, 0.95f}) {
                    pose.pushPose();
                    pose.translate(wx, 0.28f, wz);
                    pose.mulPose(new org.joml.Matrix4f().rotationX(s.wheel));
                    c.submitCustomGeometry(pose, RenderTypes.entityCutout(METAL), (p, vc) -> {
                        Quads.box(p, vc, -0.06f, -0.27f, -0.12f, 0.06f, 0.27f, 0.12f, -1, light);
                        Quads.box(p, vc, -0.06f, -0.12f, -0.27f, 0.06f, 0.12f, 0.27f, -1, light);
                    });
                    pose.popPose();
                }
        }
    }
}
