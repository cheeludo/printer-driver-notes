package com.beckytidus.girlfriendmod.client.ride;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.PrivateJetEntity;
import com.beckytidus.girlfriendmod.ride.Cabin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * The private jet from outside: a white business jet with a gold stripe and a navy cheat line, a long nose, a row of
 * round windows, swept wings with winglets, two engines on the tail and a T-tail with a heart on it; landing gear
 * and the stairs down when it's on the ground, wing lights blinking. From inside (you're aboard), the lounge is drawn
 * around you instead, and the wings stay outside the windows.
 */
@Environment(EnvType.CLIENT)
public class PrivateJetRenderer extends EntityRenderer<PrivateJetEntity, PrivateJetRenderer.State> {
    private static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier WHITE = vanilla("white_concrete"), GOLD = vanilla("gold_block"), NAVY = vanilla("blue_concrete"), METAL = vanilla("iron_block"),
        DARK = vanilla("black_concrete"), GRAY = vanilla("light_gray_concrete"), WINDOW = vanilla("light_blue_stained_glass"), TIRE = vanilla("black_concrete"),
        HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png"), RED = vanilla("red_concrete"), GREEN = vanilla("lime_concrete");
    private static final int GLOW = 0xF000F0;
    private static final float MID = 1.85f;
    /** For tests: jets drawn from outside. */
    public static volatile long drawn;

    public static class State extends EntityRenderState {
        float yaw, pitch, roll, age;
        int phase;
        boolean cabin;
    }

    public PrivateJetRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 3.5f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PrivateJetEntity jet, State s, float pt) {
        super.extractRenderState(jet, s, pt);
        s.yaw = Mth.rotLerp(pt, jet.yRotO, jet.getYRot());
        s.pitch = Mth.lerp(pt, jet.xRotO, jet.getXRot());
        s.roll = Mth.lerp(pt, jet.rollO, jet.roll);
        s.age = jet.tickCount + pt;
        s.phase = jet.phase();
        s.cabin = CabinRenderer.riding(jet);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        if (s.cabin) {
            Cabin cab = Cabin.jet();
            int hidden = CabinRenderer.hidden(cab, camera.pos, s.x, s.y, s.z, s.yaw);
            pose.pushPose();
            pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
            CabinRenderer.draw(cab, pose, c, light, s.age, hidden, false);
            wings(s, pose, c, light); // (out of the windows)
            pose.popPose();
            super.submit(s, pose, c, camera);
            return;
        }
        drawn++;
        pose.pushPose();
        pose.translate(0, MID, 0);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.pitch)));
        pose.mulPose(new org.joml.Matrix4f().rotationZ((float) Math.toRadians(s.roll)));
        pose.translate(0, -MID, 0);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            // the fuselage, rounded off by layering
            Quads.box(p, vc, -1.15f, 0.62f, -4.0f, 1.15f, 3.0f, 3.6f, -1, light);
            Quads.box(p, vc, -1.0f, 0.5f, -4.0f, 1.0f, 3.12f, 3.6f, -1, light);
            Quads.box(p, vc, -1.24f, 0.82f, -4.0f, 1.24f, 2.8f, 3.6f, -1, light);
            // the nose
            Quads.box(p, vc, -0.98f, 0.72f, 3.6f, 0.98f, 2.75f, 4.6f, -1, light);
            Quads.box(p, vc, -0.72f, 0.95f, 4.6f, 0.72f, 2.35f, 5.4f, -1, light);
            Quads.box(p, vc, -0.42f, 1.25f, 5.4f, 0.42f, 1.95f, 5.95f, -1, light);
            // the tail cone
            Quads.box(p, vc, -0.92f, 1.1f, -5.2f, 0.92f, 2.95f, -4.0f, -1, light);
            Quads.box(p, vc, -0.55f, 1.7f, -6.1f, 0.55f, 2.85f, -5.2f, -1, light);
            // the fin, leaning back, and the T-tail on top
            for (int k = 0; k < 5; k++) {
                float y0 = 2.9f + k * 0.4f, z1 = -4.9f - k * 0.28f;
                Quads.box(p, vc, -0.1f, y0, z1 - 1.5f + k * 0.12f, 0.1f, y0 + 0.42f, z1, -1, light);
            }
            Quads.box(p, vc, -2.3f, 4.85f, -6.9f, 2.3f, 5.0f, -6.05f, -1, light);
        });
        wings(s, pose, c, light);
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
            Quads.box(p, vc, -1.255f, 1.5f, -4.0f, 1.255f, 1.58f, 3.6f, -1, light);
            Quads.box(p, vc, -0.99f, 1.5f, 3.6f, 0.99f, 1.58f, 4.6f, -1, light);
            Quads.box(p, vc, -0.12f, 4.4f, -6.5f, 0.12f, 4.48f, -5.3f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(NAVY), (p, vc) -> {
            Quads.box(p, vc, -1.255f, 1.36f, -4.0f, 1.255f, 1.46f, 3.6f, -1, light);
            Quads.box(p, vc, -0.99f, 1.36f, 3.6f, 0.99f, 1.46f, 4.6f, -1, light);
            Quads.box(p, vc, -0.11f, 3.3f, -6.3f, 0.11f, 3.9f, -5.4f, -1, light);
        });
        // a row of round windows each side, and the cockpit's
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            for (int i = 0; i < 8; i++) {
                float z = -2.75f + i * 0.72f;
                for (float x : new float[]{-1.255f, 1.245f}) {
                    Quads.box(p, vc, x, 1.75f, z - 0.15f, x + 0.01f, 2.25f, z + 0.15f, 0xFF2A3440, light);
                    Quads.box(p, vc, x, 1.82f, z - 0.19f, x + 0.01f, 2.18f, z + 0.19f, 0xFF2A3440, light);
                }
            }
            Quads.quad(p, vc, new float[]{-0.9f, 2.72f, 3.65f}, new float[]{-0.68f, 2.3f, 4.55f}, new float[]{0.68f, 2.3f, 4.55f}, new float[]{0.9f, 2.72f, 3.65f}, 0, 0, 1, 1, 0xFF1D2733, light);
            for (float x : new float[]{-0.985f, 0.975f})
                Quads.box(p, vc, x, 2.2f, 3.7f, x + 0.01f, 2.55f, 4.4f, 0xFF1D2733, light);
            // engine intakes
            for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 1.75f - 0.32f, 2.27f, -2.66f, side * 1.75f + 0.32f, 2.88f, -2.6f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GRAY), (p, vc) -> {
            // the door outline, front left
            Quads.box(p, vc, 1.245f, 0.75f, 2.35f, 1.26f, 2.62f, 2.4f, -1, light);
            Quads.box(p, vc, 1.245f, 0.75f, 3.15f, 1.26f, 2.62f, 3.2f, -1, light);
            Quads.box(p, vc, 1.245f, 2.6f, 2.35f, 1.26f, 2.65f, 3.2f, -1, light);
            // the engines on the tail
            for (int side : new int[]{-1, 1}) {
                Quads.box(p, vc, side * 1.75f - 0.36f, 2.22f, -4.5f, side * 1.75f + 0.36f, 2.94f, -2.62f, -1, light);
                Quads.box(p, vc, side * 1.25f - 0.12f, 2.45f, -4.0f, side * 1.25f + 0.12f, 2.7f, -3.1f, -1, light); // pylon
            }
        });
        int strobe = ((int) (s.age / 10) % 4 == 0) ? GLOW : light;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(METAL), (p, vc) -> {
            for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 1.75f - 0.26f, 2.32f, -4.62f, side * 1.75f + 0.26f, 2.84f, -4.5f, 0xFFFFC890, s.phase == 0 ? light : GLOW);
            Quads.box(p, vc, -0.05f, 4.95f, -6.6f, 0.05f, 5.05f, -6.5f, -1, strobe);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                float x = side * 0.105f;
                Quads.quad(p, vc, new float[]{x, 4.3f, -5.6f}, new float[]{x, 3.6f, -5.6f}, new float[]{x, 3.6f, -6.3f}, new float[]{x, 4.3f, -6.3f}, 0, 0, 1, 1, -1, light);
            }
        });
        // on the ground: wheels down and the stairs out of the door
        if (s.phase == PrivateJetEntity.PARKED || s.phase == PrivateJetEntity.LANDED || s.phase == PrivateJetEntity.TAKEOFF || s.phase == PrivateJetEntity.FINAL) {
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(METAL), (p, vc) -> {
                Quads.box(p, vc, -0.06f, 0.25f, 3.95f, 0.06f, 0.75f, 4.05f, -1, light);
                for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 1.0f - 0.07f, 0.25f, -0.55f, side * 1.0f + 0.07f, 0.65f, -0.45f, -1, light);
            });
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
                Quads.box(p, vc, -0.14f, 0f, 3.85f, 0.14f, 0.3f, 4.15f, -1, light);
                for (int side : new int[]{-1, 1}) Quads.box(p, vc, side * 1.0f - 0.18f, 0f, -0.68f, side * 1.0f + 0.18f, 0.36f, -0.32f, -1, light);
            });
        }
        if (s.phase == PrivateJetEntity.PARKED || s.phase == PrivateJetEntity.LANDED) {
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
                for (int k = 0; k < 5; k++) {
                    float x0 = 1.26f + k * 0.28f, y1 = 0.82f - k * 0.17f;
                    Quads.box(p, vc, x0, y1 - 0.06f, 2.45f, x0 + 0.3f, y1, 3.1f, -1, light);
                }
            });
            c.submitCustomGeometry(pose, RenderTypes.entityCutout(GOLD), (p, vc) -> {
                Quads.beam(p, vc, 1.26f, 1.7f, 2.45f, 2.6f, 0.9f, 2.45f, 0.04f, -1, light);
                Quads.beam(p, vc, 1.26f, 1.7f, 3.1f, 2.6f, 0.9f, 3.1f, 0.04f, -1, light);
            });
        }
        pose.popPose();
        super.submit(s, pose, c, camera);
    }

    /** The wings (with winglets, and a light on each tip: red on the left, green on the right). */
    private static void wings(State s, PoseStack pose, SubmitNodeCollector c, int light) {
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            for (int side : new int[]{-1, 1}) {
                for (int k = 0; k < 5; k++) {
                    float x0 = 1.1f + k * 0.9f, x1 = x0 + 0.92f, front = 1.2f - k * 0.38f, back = -1.3f - k * 0.2f;
                    Quads.box(p, vc, side > 0 ? x0 : -x1, 0.92f, back, side > 0 ? x1 : -x0, 1.06f, front, -1, light);
                }
                float tip = 1.1f + 5 * 0.9f;
                Quads.box(p, vc, side > 0 ? tip - 0.08f : -tip, 1.0f, -2.4f, side > 0 ? tip : -tip + 0.08f, 1.95f, -1.6f, -1, light);
            }
        });
        int blink = ((int) (s.age / 8) % 3 == 0) ? GLOW : light;
        float tip = 1.1f + 5 * 0.9f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(RED), (p, vc) -> Quads.box(p, vc, tip - 0.1f, 1.95f, -2.1f, tip + 0.02f, 2.05f, -1.9f, -1, blink));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GREEN), (p, vc) -> Quads.box(p, vc, -tip - 0.02f, 1.95f, -2.1f, -tip + 0.1f, 2.05f, -1.9f, -1, blink));
    }
}
