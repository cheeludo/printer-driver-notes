package com.beckytidus.girlfriendmod.client.jet;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.HeliEntity;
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
 * The helicopter: a rounded pink-and-white cabin with a big bubble windscreen, two seats, a slim tail boom with a fin
 * and a spinning tail rotor, landing skids, and four main blades that spin up when you fly. Faces +z in its own space.
 */
@Environment(EnvType.CLIENT)
public class HeliRenderer extends EntityRenderer<HeliEntity, HeliRenderer.State> {
    private static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier PINK = vanilla("pink_concrete"), WHITE = vanilla("white_concrete"), DARK = vanilla("gray_concrete"), BLACK = vanilla("black_concrete"),
        GLASS = vanilla("light_blue_stained_glass"), SEAT = vanilla("black_wool"), METAL = vanilla("iron_block"), RED = vanilla("red_concrete"), GREEN = vanilla("lime_concrete"),
        HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png");
    private static final int GLOW = 0xF000F0;

    public static class State extends EntityRenderState {
        float yaw, tilt, bank, rotor, spin;
        boolean engine;
    }

    public HeliRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.6f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(HeliEntity h, State s, float pt) {
        super.extractRenderState(h, s, pt);
        s.yaw = Mth.rotLerp(pt, h.yRotO, h.getYRot());
        s.tilt = Mth.lerp(pt, h.tiltO, h.tilt);
        s.bank = Mth.lerp(pt, h.bankO, h.bank);
        s.rotor = Mth.lerp(pt, h.rotorO, h.rotor);
        s.spin = h.rotorSpeed;
        s.engine = h.engineOn();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.translate(0, 0.9, 0);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.tilt)));
        pose.mulPose(new org.joml.Matrix4f().rotationZ((float) Math.toRadians(s.bank)));
        pose.translate(0, -0.9, 0);
        // ---- the cabin: white underneath, pink on top, rounded with stepped boxes
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            Quads.box(p, vc, -0.85f, 0.35f, -0.9f, 0.85f, 0.75f, 1.2f, -1, light);
            Quads.box(p, vc, -0.7f, 0.3f, -0.8f, 0.7f, 0.35f, 1.1f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(PINK), (p, vc) -> {
            Quads.box(p, vc, -0.85f, 0.75f, -0.9f, 0.85f, 1.55f, -0.1f, -1, light);         // the back of the cabin
            Quads.box(p, vc, -0.75f, 1.55f, -0.85f, 0.75f, 1.75f, 0.4f, -1, light);         // roof
            Quads.box(p, vc, -0.35f, 1.75f, -0.5f, 0.35f, 1.95f, 0.1f, -1, light);          // engine housing
            Quads.box(p, vc, -0.2f, 0.85f, -3.3f, 0.2f, 1.2f, -0.9f, -1, light);            // tail boom
            Quads.box(p, vc, -0.05f, 1.2f, -3.35f, 0.05f, 1.9f, -2.9f, -1, light);          // fin
            Quads.box(p, vc, -0.6f, 0.95f, -3.0f, 0.6f, 1.02f, -2.7f, -1, light);           // tailplane
        });
        // ---- the bubble windscreen and the seats inside
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            for (float x : new float[]{-0.42f, 0.42f}) {
                Quads.box(p, vc, x - 0.28f, 0.75f, 0.2f, x + 0.28f, 0.85f, 0.75f, -1, light);
                Quads.box(p, vc, x - 0.28f, 0.85f, 0.05f, x + 0.28f, 1.45f, 0.2f, -1, light);
            }
            Quads.box(p, vc, -0.7f, 0.75f, 1.05f, 0.7f, 1.0f, 1.2f, -1, light);             // the dash
        });
        c.submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLASS), (p, vc) -> {
            Quads.box(p, vc, -0.85f, 0.75f, -0.1f, 0.85f, 1.55f, 1.2f, 0xB0FFFFFF, light);
            Quads.box(p, vc, -0.7f, 0.5f, 1.2f, 0.7f, 1.45f, 1.55f, 0xB0FFFFFF, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                float x = side * 0.07f;
                Quads.quad(p, vc, new float[]{x, 1.75f, -3.05f}, new float[]{x, 1.3f, -3.05f}, new float[]{x, 1.3f, -3.3f}, new float[]{x, 1.75f, -3.3f}, 0, 0, 1, 1, -1, light);
            }
        });
        // ---- skids
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(METAL), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                float x = side * 0.8f;
                Quads.box(p, vc, x - 0.05f, 0.0f, -1.1f, x + 0.05f, 0.08f, 1.4f, -1, light);
                Quads.box(p, vc, x - 0.04f, 0.08f, 0.8f, x + 0.04f, 0.35f, 0.88f, -1, light);
                Quads.box(p, vc, x - 0.04f, 0.08f, -0.6f, x + 0.04f, 0.35f, -0.52f, -1, light);
            }
            Quads.box(p, vc, -0.05f, 1.95f, -0.25f, 0.05f, 2.15f, -0.15f, -1, light);       // the mast
        });
        // ---- nav lights: red left, green right, blinking white on the tail
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(RED), (p, vc) -> Quads.box(p, vc, 0.84f, 1.1f, 0.3f, 0.9f, 1.18f, 0.4f, -1, s.engine ? GLOW : light));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GREEN), (p, vc) -> Quads.box(p, vc, -0.9f, 1.1f, 0.3f, -0.84f, 1.18f, 0.4f, -1, s.engine ? GLOW : light));
        // ---- the main rotor: four long blades round the mast
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            float a0 = (float) Math.toRadians(s.rotor * 40);
            for (int k = 0; k < 4; k++) {
                float a = a0 + k * (float) Math.PI / 2;
                float ex = (float) Math.cos(a) * 3.4f, ez = (float) Math.sin(a) * 3.4f - 0.2f;
                Quads.beam(p, vc, 0, 2.15f, -0.2f, ex, 2.12f, ez, 0.16f, -1, light);
            }
            // the tail rotor, spinning on its side
            float t = (float) Math.toRadians(s.rotor * 90);
            for (int k = 0; k < 2; k++) {
                float a = t + k * (float) Math.PI;
                Quads.beam(p, vc, 0.12f, 1.45f, -3.2f, 0.12f, 1.45f + (float) Math.sin(a) * 0.55f, -3.2f + (float) Math.cos(a) * 0.55f, 0.08f, -1, light);
            }
        });
        pose.popPose();
        super.submit(s, pose, c, camera);
    }
}
