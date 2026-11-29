package com.beckytidus.girlfriendmod.client.jet;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.SkyPlaneEntity;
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
 * Planes in the sky: a big twin-engine airliner (white with a coloured stripe and tail, a row of windows, navigation
 * lights and a blinking red beacon), a little high-wing prop plane, and the same towing a long white banner with hearts.
 * Everything is drawn from a white texture tinted to each colour. Faces +z in its own space.
 */
@Environment(EnvType.CLIENT)
public class SkyPlaneRenderer extends EntityRenderer<SkyPlaneEntity, SkyPlaneRenderer.State> {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png"),
        HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png");
    private static final int GLOW = 0xF000F0;
    /** Liveries: stripe and tail colours. */
    private static final int[][] LIVERY = {{0xFFFF6FB0, 0xFFFF4F9A}, {0xFF3C7DDB, 0xFF234E9A}, {0xFF8E4BC4, 0xFF6A2FA0}, {0xFFE0393E, 0xFFB01E24}, {0xFF2BB673, 0xFF1A8A55}};

    public static class State extends EntityRenderState {
        float yaw, pitch, bank, prop, age;
        int kind, livery;
        boolean gear;
    }

    public SkyPlaneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SkyPlaneEntity e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        s.yaw = Mth.rotLerp(pt, e.yRotO, e.getYRot());
        s.pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
        s.bank = Mth.lerp(pt, e.bankO, e.bank);
        s.prop = Mth.lerp(pt, e.propO, e.prop);
        s.kind = e.kind();
        s.livery = Math.floorMod(e.livery(), LIVERY.length);
        s.gear = e.gearDown();
        s.age = e.tickCount + pt;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.pitch)));
        pose.mulPose(new org.joml.Matrix4f().rotationZ((float) Math.toRadians(s.bank)));
        if (s.kind == SkyPlaneEntity.AIRLINER) airliner(s, pose, c);
        else prop(s, pose, c, s.kind == SkyPlaneEntity.BANNER);
        pose.popPose();
        super.submit(s, pose, c, camera);
    }

    private static void airliner(State s, PoseStack pose, SubmitNodeCollector c) {
        int light = Math.max(s.lightCoords, 0xA000A0); // (lit by the sky even where the ground below is dark)
        int stripe = LIVERY[s.livery][0], tail = LIVERY[s.livery][1];
        boolean blink = ((int) (s.age / 10)) % 2 == 0;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            int white = 0xFFF4F4F6, belly = 0xFFD8DADF, grey = 0xFF8A8F98, dark = 0xFF2A2E36;
            // the fuselage, the nose and the tail cone
            Quads.box(p, vc, -1.3f, 0f, -10f, 1.3f, 2.6f, 10f, white, light);
            Quads.box(p, vc, -1.25f, -0.05f, -9.5f, 1.25f, 0.3f, 9.5f, belly, light);
            Quads.box(p, vc, -1.1f, 0.2f, 10f, 1.1f, 2.3f, 11.4f, white, light);
            Quads.box(p, vc, -0.8f, 0.5f, 11.4f, 0.8f, 1.9f, 12.4f, white, light);
            Quads.box(p, vc, -0.4f, 0.8f, 12.4f, 0.4f, 1.5f, 12.9f, white, light);
            Quads.box(p, vc, -0.9f, 0.8f, 11.0f, 0.9f, 1.6f, 11.45f, dark, light);       // cockpit windows
            Quads.box(p, vc, -1.1f, 0.6f, -12f, 1.1f, 2.6f, -10f, white, light);
            Quads.box(p, vc, -0.7f, 1.2f, -13.5f, 0.7f, 2.5f, -12f, white, light);
            // the stripe and the windows down each side
            for (float x : new float[]{-1.31f, 1.31f}) {
                float x0 = Math.min(x, x + Math.signum(x) * 0.02f), x1 = Math.max(x, x + Math.signum(x) * 0.02f);
                Quads.box(p, vc, x0, 1.0f, -10f, x1, 1.35f, 10f, stripe, light);
                for (float z = -9f; z < 9.5f; z += 0.9f) Quads.box(p, vc, x0, 1.6f, z, x1, 1.95f, z + 0.45f, dark, light);
            }
            // wings, swept back, with the engines underneath
            for (int side : new int[]{-1, 1}) {
                for (int k = 0; k < 4; k++) {
                    float a = 1.3f + k * 2.6f, b = a + 2.6f, back = k * 0.9f;
                    float x0 = side > 0 ? a : -b, x1 = side > 0 ? b : -a;
                    Quads.box(p, vc, x0, 0.55f, -1.5f - back, x1, 0.8f, 2.6f - back - k * 0.35f, white, light);
                }
                Quads.box(p, vc, side * 4.2f - 0.65f, -0.6f, 0.2f, side * 4.2f + 0.65f, 0.6f, 3.4f, grey, light);   // engine
                Quads.box(p, vc, side * 4.2f - 0.5f, -0.45f, 3.4f, side * 4.2f + 0.5f, 0.45f, 3.5f, dark, light);
                Quads.box(p, vc, side * 4.2f - 0.15f, 0.55f, 0.6f, side * 4.2f + 0.15f, 0.6f, 2.2f, grey, light);  // pylon
                // the tailplane
                Quads.box(p, vc, side > 0 ? 0.7f : -4.6f, 1.6f, -13f, side > 0 ? 4.6f : -0.7f, 1.8f, -11.6f, white, light);
            }
            // the fin, in the tail colour
            for (int k = 0; k < 5; k++)
                Quads.box(p, vc, -0.18f, 2.6f + k * 0.9f, -13.2f + k * 0.35f, 0.18f, 3.5f + k * 0.9f, -10.8f + k * 0.1f, tail, light);
            // the landing gear, when it's down
            if (s.gear) {
                Quads.box(p, vc, -0.15f, -1.1f, 9.0f, 0.15f, 0f, 9.3f, grey, light);
                Quads.box(p, vc, -0.3f, -1.4f, 8.9f, 0.3f, -1.0f, 9.4f, dark, light);
                for (float x : new float[]{-1.6f, 1.6f}) {
                    Quads.box(p, vc, x - 0.15f, -1.2f, -0.6f, x + 0.15f, 0.5f, -0.3f, grey, light);
                    Quads.box(p, vc, x - 0.35f, -1.55f, -1.0f, x + 0.35f, -1.1f, 0.1f, dark, light);
                }
            }
        });
        // lights: red on the left wingtip, green on the right, white on the tail, a red beacon blinking on top and below
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            Quads.box(p, vc, 11.4f, 0.5f, -4.4f, 11.8f, 0.9f, -4.0f, 0xFFFF2A2A, GLOW);
            Quads.box(p, vc, -11.8f, 0.5f, -4.4f, -11.4f, 0.9f, -4.0f, 0xFF2AFF5A, GLOW);
            Quads.box(p, vc, -0.2f, 1.6f, -13.7f, 0.2f, 2.0f, -13.5f, 0xFFFFFFFF, GLOW);
            if (blink) {
                Quads.box(p, vc, -0.25f, 2.6f, 1.0f, 0.25f, 2.85f, 1.5f, 0xFFFF2020, GLOW);
                Quads.box(p, vc, -0.25f, -0.3f, 1.0f, 0.25f, -0.05f, 1.5f, 0xFFFF2020, GLOW);
            }
        });
    }

    private static void prop(State s, PoseStack pose, SubmitNodeCollector c, boolean banner) {
        int light = Math.max(s.lightCoords, 0xA000A0);
        int body = LIVERY[s.livery][0];
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            int white = 0xFFF4F4F6, dark = 0xFF2A2E36, grey = 0xFF8A8F98;
            Quads.box(p, vc, -0.45f, 0f, -3.2f, 0.45f, 0.95f, 2.2f, white, light);           // fuselage
            Quads.box(p, vc, -0.46f, 0.3f, -3.0f, 0.46f, 0.5f, 2.2f, body, light);           // stripe
            Quads.box(p, vc, -0.4f, 0.1f, 2.2f, 0.4f, 0.85f, 2.9f, body, light);             // cowling
            Quads.box(p, vc, -0.42f, 0.7f, 0.6f, 0.42f, 1.15f, 1.6f, 0xFF9CC8F0, light);     // windscreen
            Quads.box(p, vc, -5.2f, 1.15f, 0.2f, 5.2f, 1.3f, 1.5f, white, light);            // the high wing
            Quads.box(p, vc, -5.2f, 1.14f, 0.2f, -4.4f, 1.31f, 1.5f, body, light);
            Quads.box(p, vc, 4.4f, 1.14f, 0.2f, 5.2f, 1.31f, 1.5f, body, light);
            for (float x : new float[]{-1.4f, 1.4f}) Quads.beam(p, vc, x * 0.3f, 0.2f, 1.0f, x, 1.15f, 0.8f, 0.06f, grey, light); // struts
            Quads.box(p, vc, -1.6f, 0.55f, -3.3f, 1.6f, 0.65f, -2.6f, white, light);         // tailplane
            Quads.box(p, vc, -0.06f, 0.6f, -3.3f, 0.06f, 1.7f, -2.6f, body, light);          // fin
            Quads.box(p, vc, -0.06f, -0.45f, 1.0f, 0.06f, 0f, 1.2f, grey, light);           // gear
            for (float x : new float[]{-0.6f, 0.6f}) Quads.box(p, vc, x - 0.08f, -0.55f, 0.6f, x + 0.08f, 0f, 0.9f, dark, light);
        });
        // the propeller, spinning
        pose.pushPose();
        pose.translate(0, 0.48f, 2.95f);
        pose.mulPose(new org.joml.Matrix4f().rotationZ(s.prop));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            Quads.box(p, vc, -0.08f, -0.08f, 0f, 0.08f, 0.08f, 0.15f, 0xFF2A2E36, light);
            Quads.box(p, vc, -0.06f, -0.9f, 0.05f, 0.06f, 0.9f, 0.1f, 0xFF3A3A40, light);
        });
        pose.popPose();
        if (!banner) return;
        // the banner on its tow rope: white, pink border, a row of hearts, rippling a little
        float wave = (float) Math.sin(s.age * 0.3f) * 0.25f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            Quads.beam(p, vc, 0, 0.2f, -3.2f, 0, 0.6f, -9f, 0.03f, 0xFF8A8F98, light);
            Quads.box(p, vc, -0.03f + wave, -0.6f, -21f, 0.03f + wave, 1.8f, -9f, 0xFFFFFFFF, light);
            Quads.box(p, vc, -0.04f + wave, 1.6f, -21f, 0.04f + wave, 1.8f, -9f, 0xFFFF6FB0, light);
            Quads.box(p, vc, -0.04f + wave, -0.6f, -21f, 0.04f + wave, -0.4f, -9f, 0xFFFF6FB0, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) -> {
            for (float z = -20f; z <= -10.5f; z += 2.4f)
                for (float side : new float[]{-0.05f, 0.05f}) {
                    float x = side + wave;
                    if (side > 0) Quads.quad(p, vc, new float[]{x, 1.4f, z}, new float[]{x, -0.2f, z}, new float[]{x, -0.2f, z + 1.6f}, new float[]{x, 1.4f, z + 1.6f}, 0, 0, 1, 1, -1, light);
                    else Quads.quad(p, vc, new float[]{x, 1.4f, z + 1.6f}, new float[]{x, -0.2f, z + 1.6f}, new float[]{x, -0.2f, z}, new float[]{x, 1.4f, z}, 0, 0, 1, 1, -1, light);
                }
        });
    }
}
