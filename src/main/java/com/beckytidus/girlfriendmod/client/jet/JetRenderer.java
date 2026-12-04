package com.beckytidus.girlfriendmod.client.jet;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.JetEntity;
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
 * The fighter: a twin-tail, two-seat jet in navy gray, drawn from boxes. Long pointed nose, a bubble canopy with two
 * seats, swept wings, wide intakes, two engines whose nozzles glow (and flame on the afterburner), a pink heart on
 * each tail, and landing gear that folds away once it's flying. It faces +z in its own space; pitch and bank tilt it.
 */
@Environment(EnvType.CLIENT)
public class JetRenderer extends EntityRenderer<JetEntity, JetRenderer.State> {
    private static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier BODY = vanilla("light_gray_concrete"), DARK = vanilla("gray_concrete"), BLACK = vanilla("black_concrete"),
        GLASS = vanilla("light_blue_stained_glass"), SEAT = vanilla("black_wool"), NOZZLE = vanilla("iron_block"), FLAME = vanilla("orange_concrete"),
        WHITE = vanilla("white_concrete"), HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png"), PINK = vanilla("pink_concrete");
    private static final int GLOW = 0xF000F0;

    /** The colour a wreck is drawn in (multiplied over its textures): charred. */
    public static final int WRECK_TINT = 0xFF4A423A;

    public static class State extends EntityRenderState {
        float yaw, pitch, roll, throttle;
        boolean burner, gearDown, wrecked;
    }

    public JetRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 2.5f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(JetEntity jet, State s, float pt) {
        super.extractRenderState(jet, s, pt);
        s.yaw = Mth.rotLerp(pt, jet.yRotO, jet.getYRot());
        s.pitch = Mth.lerp(pt, jet.xRotO, jet.getXRot());
        s.roll = Mth.lerp(pt, jet.rollO, jet.roll);
        s.throttle = jet.throttle();
        s.burner = jet.burner();
        s.wrecked = jet.wrecked();
        s.gearDown = (!jet.airborne || jet.onGround()) && !s.wrecked;
        if (s.wrecked) { // belly down in the dirt, nose dug in, a wing low
            s.pitch = 5;
            s.roll = 9;
            s.burner = false;
            s.throttle = 0;
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        // a wreck is charred black-brown all over (the paint burnt off), sits on its belly and has lost its canopy
        final int t = s.wrecked ? WRECK_TINT : -1;
        pose.pushPose();
        pose.translate(0, s.wrecked ? 0.5 : 1.0, 0);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.pitch)));
        pose.mulPose(new org.joml.Matrix4f().rotationZ((float) Math.toRadians(s.roll)));
        // ---- fuselage: a long body, the nose tapering to a point, the spine behind the canopy
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(BODY), (p, vc) -> {
            Quads.box(p, vc, -0.75f, -0.5f, -4.2f, 0.75f, 0.45f, 3.4f, t, light);          // main body
            Quads.box(p, vc, -0.55f, -0.38f, 3.4f, 0.55f, 0.35f, 4.6f, t, light);          // forward body
            Quads.box(p, vc, -0.38f, -0.26f, 4.6f, 0.38f, 0.22f, 5.5f, t, light);          // nose
            Quads.box(p, vc, -0.2f, -0.12f, 5.5f, 0.2f, 0.1f, 6.1f, t, light);             // nose tip
            Quads.box(p, vc, -0.45f, 0.45f, -2.8f, 0.45f, 0.75f, 0.6f, t, light);          // spine
            // intakes either side
            Quads.box(p, vc, -1.55f, -0.55f, -1.2f, -0.75f, 0.25f, 2.0f, t, light);
            Quads.box(p, vc, 0.75f, -0.55f, -1.2f, 1.55f, 0.25f, 2.0f, t, light);
            // swept wings: a few slabs, each further back and shorter, so the leading edge sweeps
            for (int k = 0; k < 5; k++) {
                float out0 = 1.5f + k * 0.9f, out1 = out0 + 0.9f, front = 1.4f - k * 0.75f, back = -1.8f - k * 0.35f;
                Quads.box(p, vc, out0, -0.15f, back, out1, 0.0f, front, t, light);
                Quads.box(p, vc, -out1, -0.15f, back, -out0, 0.0f, front, t, light);
            }
            // tailplanes
            for (int k = 0; k < 3; k++) {
                float out0 = 1.4f + k * 0.7f, out1 = out0 + 0.7f, front = -3.0f - k * 0.45f;
                Quads.box(p, vc, out0, -0.25f, -4.6f, out1, -0.12f, front, t, light);
                Quads.box(p, vc, -out1, -0.25f, -4.6f, -out0, -0.12f, front, t, light);
            }
            // twin tails, canted out a little
            for (int side : new int[]{-1, 1}) {
                for (int k = 0; k < 4; k++) {
                    float y0 = 0.45f + k * 0.5f, y1 = y0 + 0.5f, front = -2.2f - k * 0.45f;
                    float x = side * (1.05f + k * 0.08f);
                    Quads.box(p, vc, x - 0.07f, y0, -4.4f - k * 0.1f, x + 0.07f, y1, front, t, light);
                }
            }
        });
        // ---- dark details: intake mouths, nose radome tip, walkway lines
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(BLACK), (p, vc) -> {
            Quads.box(p, vc, -1.5f, -0.5f, 1.98f, -0.8f, 0.2f, 2.02f, t, light);
            Quads.box(p, vc, 0.8f, -0.5f, 1.98f, 1.5f, 0.2f, 2.02f, t, light);
            Quads.box(p, vc, -0.21f, -0.13f, 6.08f, 0.21f, 0.11f, 6.2f, t, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.76f, -0.51f, -4.2f, 0.76f, -0.45f, 3.4f, t, light);         // a darker belly
            for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 6.0f - 0.25f, -0.16f, -3.4f, side * 6.0f + 0.25f, 0.01f, -2.9f, t, light); // wingtip
        });
        // ---- cockpit: two seats in tandem under a bubble canopy
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            for (float z : new float[]{2.1f, 0.9f}) {
                Quads.box(p, vc, -0.3f, 0.35f, z - 0.35f, 0.3f, 0.45f, z + 0.25f, t, light);
                Quads.box(p, vc, -0.3f, 0.45f, z - 0.45f, 0.3f, 1.2f, z - 0.32f, t, light);
            }
        });
        if (!s.wrecked) c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLASS), (p, vc) -> {
            Quads.box(p, vc, -0.48f, 0.45f, 0.4f, 0.48f, 1.35f, 2.9f, 0xCCFFFFFF, light);
            Quads.box(p, vc, -0.4f, 0.45f, 2.9f, 0.4f, 1.0f, 3.5f, 0xCCFFFFFF, light);
        });
        // ---- engines: nozzles that glow with the throttle, flames on the afterburner
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(NOZZLE), (p, vc) -> {
            for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 0.55f - 0.42f, -0.5f, -5.0f, side * 0.55f + 0.42f, 0.32f, -4.2f, t, light);
        });
        int glow = s.throttle > 0.05f || s.burner ? GLOW : light;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(FLAME), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                Quads.box(p, vc, side * 0.55f - 0.3f, -0.4f, -5.04f, side * 0.55f + 0.3f, 0.22f, -5.0f, 0xFFFFB060, glow);
                if (s.burner) {
                    float len = 1.6f + (float) Math.random() * 0.6f;
                    Quads.box(p, vc, side * 0.55f - 0.22f, -0.32f, -5.0f - len, side * 0.55f + 0.22f, 0.14f, -5.0f, 0xFFFF8A30, GLOW);
                }
            }
        });
        // ---- a pink heart on each tail, a pink stripe down the spine
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                float x = side * 1.22f + side * 0.08f;
                Quads.quad(p, vc, new float[]{x, 2.0f, -3.2f}, new float[]{x, 1.2f, -3.2f}, new float[]{x, 1.2f, -4.0f}, new float[]{x, 2.0f, -4.0f}, 0, 0, 1, 1, t, light);
            }
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(PINK), (p, vc) -> Quads.box(p, vc, -0.1f, 0.75f, -2.8f, 0.1f, 0.77f, 0.4f, t, light));
        // ---- landing gear when it's on the ground
        if (s.gearDown) {
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
                Quads.beam(p, vc, 0, -0.5f, 3.8f, 0, -1.0f, 3.8f, 0.08f, t, light);
                Quads.beam(p, vc, -1.2f, -0.5f, -0.8f, -1.3f, -1.0f, -0.8f, 0.1f, t, light);
                Quads.beam(p, vc, 1.2f, -0.5f, -0.8f, 1.3f, -1.0f, -0.8f, 0.1f, t, light);
            });
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(BLACK), (p, vc) -> {
                Quads.box(p, vc, -0.1f, -1.0f, 3.65f, 0.1f, -0.7f, 3.95f, t, light);
                Quads.box(p, vc, -1.45f, -1.0f, -0.98f, -1.15f, -0.62f, -0.62f, t, light);
                Quads.box(p, vc, 1.15f, -1.0f, -0.98f, 1.45f, -0.62f, -0.62f, t, light);
            });
        }
        pose.popPose();
        super.submit(s, pose, c, camera);
    }
}
