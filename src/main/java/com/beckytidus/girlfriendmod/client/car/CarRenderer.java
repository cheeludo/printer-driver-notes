package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.entity.CarEntity;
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
import net.minecraft.world.item.DyeColor;

/**
 * The little convertible, drawn from boxes: a rounded body in its paint colour, chrome bumpers, a windshield,
 * two white seats, a steering wheel that turns with you, front wheels that steer and all four wheels rolling.
 * The car faces +z in its own space.
 */
@Environment(EnvType.CLIENT)
public class CarRenderer extends EntityRenderer<CarEntity, CarRenderer.State> {
    private static Identifier vanilla(String n) {
        return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
    }

    private static final Identifier TIRE = vanilla("black_concrete"), CHROME = vanilla("iron_block"), SEAT = vanilla("white_wool"), DARK = vanilla("gray_concrete"),
        GLASS = vanilla("glass"), LIGHT = vanilla("white_concrete"), TAIL = vanilla("red_concrete"), HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/heart_sign.png");
    private static final int GLOW = 0xF000F0;

    public static class State extends EntityRenderState {
        float yaw, spin, steer;
        DyeColor color = DyeColor.PINK;
        boolean hasDriver;
    }

    public CarRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 1.1f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CarEntity car, State state, float pt) {
        super.extractRenderState(car, state, pt);
        state.yaw = Mth.rotLerp(pt, car.yRotO, car.getYRot());
        state.spin = Mth.lerp(pt, car.wheelSpinO, car.wheelSpin);
        state.steer = Mth.lerp(pt, car.steerO, car.steer);
        state.color = car.getColor();
        state.hasDriver = car.getControllingPassenger() != null;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        Identifier paint = vanilla(s.color.getSerializedName() + "_concrete");
        // ---- body: a low tub with a rounded nose and tail
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(paint), (p, vc) -> {
            Quads.box(p, vc, -0.82f, 0.22f, -1.38f, 0.82f, 0.52f, 1.38f, -1, light);         // the floor pan / lower body
            Quads.box(p, vc, -0.8f, 0.52f, 0.45f, 0.8f, 0.78f, 1.32f, -1, light);           // hood
            Quads.box(p, vc, -0.72f, 0.52f, 1.32f, 0.72f, 0.72f, 1.44f, -1, light);         // nose
            Quads.box(p, vc, -0.8f, 0.52f, -1.32f, 0.8f, 0.76f, -0.62f, -1, light);         // trunk
            Quads.box(p, vc, -0.72f, 0.52f, -1.44f, 0.72f, 0.7f, -1.32f, -1, light);        // tail
            Quads.box(p, vc, -0.82f, 0.52f, -0.62f, -0.7f, 0.82f, 0.45f, -1, light);        // left door
            Quads.box(p, vc, 0.7f, 0.52f, -0.62f, 0.82f, 0.82f, 0.45f, -1, light);          // right door
            // fenders over the wheels
            for (float z : new float[]{-0.95f, 0.95f})
                for (float x : new float[]{-0.86f, 0.86f}) Quads.box(p, vc, x - 0.06f, 0.5f, z - 0.3f, x + 0.06f, 0.56f, z + 0.3f, -1, light);
        });
        // ---- chrome: bumpers, door handles, the windshield frame
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -0.78f, 0.3f, 1.42f, 0.78f, 0.4f, 1.5f, -1, light);
            Quads.box(p, vc, -0.78f, 0.3f, -1.5f, 0.78f, 0.4f, -1.42f, -1, light);
            Quads.box(p, vc, -0.84f, 0.7f, 0.05f, -0.82f, 0.73f, 0.2f, -1, light);
            Quads.box(p, vc, 0.82f, 0.7f, 0.05f, 0.84f, 0.73f, 0.2f, -1, light);
            Quads.beam(p, vc, -0.76f, 0.78f, 0.45f, -0.7f, 1.18f, 0.32f, 0.04f, -1, light);
            Quads.beam(p, vc, 0.76f, 0.78f, 0.45f, 0.7f, 1.18f, 0.32f, 0.04f, -1, light);
            Quads.beam(p, vc, -0.7f, 1.18f, 0.32f, 0.7f, 1.18f, 0.32f, 0.04f, -1, light);
        });
        // ---- windshield
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(GLASS), (p, vc) ->
            Quads.quad(p, vc, new float[]{-0.72f, 1.17f, 0.33f}, new float[]{-0.74f, 0.79f, 0.45f}, new float[]{0.74f, 0.79f, 0.45f}, new float[]{0.72f, 1.17f, 0.33f}, 0, 0, 1, 1, -1, light));
        // ---- the cabin: dashboard, seats (driver on the left = +x), the steering wheel
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> {
            Quads.box(p, vc, -0.7f, 0.52f, 0.3f, 0.7f, 0.8f, 0.45f, -1, light);             // dash
            Quads.box(p, vc, -0.7f, 0.22f, -0.62f, 0.7f, 0.3f, 0.45f, -1, light);           // floor
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(SEAT), (p, vc) -> {
            for (float x : new float[]{-0.36f, 0.36f}) {
                Quads.box(p, vc, x - 0.25f, 0.3f, -0.45f, x + 0.25f, 0.42f, 0.12f, -1, light);   // cushion
                Quads.box(p, vc, x - 0.25f, 0.42f, -0.6f, x + 0.25f, 1.0f, -0.46f, -1, light);   // back
                Quads.box(p, vc, x - 0.13f, 1.0f, -0.6f, x + 0.13f, 1.12f, -0.5f, -1, light);    // headrest
            }
        });
        pose.pushPose();
        pose.translate(0.36f, 0.86f, 0.3f);
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(-62)));
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 80)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> {
            float r = 0.13f, w = 0.025f;
            for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                Quads.beam(p, vc, (float) Math.cos(a0) * r, 0, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0, (float) Math.sin(a1) * r, w, -1, light);
            }
            Quads.beam(p, vc, -r, 0, 0, r, 0, 0, w * 0.8f, -1, light);
            Quads.beam(p, vc, 0, 0, 0, 0, -0.18f, 0, 0.03f, -1, light); // the column
        });
        pose.popPose();
        // ---- lights (headlights glow) and a little heart on the hood
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(LIGHT), (p, vc) -> {
            Quads.box(p, vc, -0.62f, 0.56f, 1.43f, -0.42f, 0.66f, 1.46f, 0xFFFFF6D8, GLOW);
            Quads.box(p, vc, 0.42f, 0.56f, 1.43f, 0.62f, 0.66f, 1.46f, 0xFFFFF6D8, GLOW);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TAIL), (p, vc) -> {
            Quads.box(p, vc, -0.64f, 0.56f, -1.46f, -0.44f, 0.64f, -1.43f, -1, s.hasDriver ? GLOW : light);
            Quads.box(p, vc, 0.44f, 0.56f, -1.46f, 0.64f, 0.64f, -1.43f, -1, s.hasDriver ? GLOW : light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) ->
            Quads.quad(p, vc, new float[]{-0.15f, 0.785f, 1.1f}, new float[]{-0.15f, 0.785f, 0.8f}, new float[]{0.15f, 0.785f, 0.8f}, new float[]{0.15f, 0.785f, 1.1f}, 0, 0, 1, 1, -1, light));
        // ---- wheels: front ones steer, all of them roll
        for (float z : new float[]{-0.95f, 0.95f}) {
            for (float x : new float[]{-0.8f, 0.8f}) {
                pose.pushPose();
                pose.translate(x, 0.24f, z);
                if (z > 0) pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(s.steer * 22)));
                pose.mulPose(new org.joml.Matrix4f().rotationX(s.spin));
                wheel(pose, c, light);
                pose.popPose();
            }
        }
        pose.popPose();
        super.submit(s, pose, c, camera);
    }

    private static void wheel(PoseStack pose, SubmitNodeCollector c, int light) {
        float r = 0.24f, hw = 0.1f;
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(TIRE), (p, vc) -> tire(p, vc, r, hw, light));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(CHROME), (p, vc) -> {
            Quads.box(p, vc, -hw - 0.005f, -0.1f, -0.1f, hw + 0.005f, 0.1f, 0.1f, -1, light);
            Quads.box(p, vc, -hw - 0.01f, -0.03f, -0.16f, hw + 0.01f, 0.03f, 0.16f, -1, light); // spokes (they show the roll)
        });
    }

    /** An octagonal tire around the x axis. */
    private static void tire(PoseStack.Pose p, VertexConsumer vc, float r, float hw, int light) {
        for (int i = 0; i < 8; i++) {
            double a0 = i * Math.PI / 4 + Math.PI / 8, a1 = a0 + Math.PI / 4;
            float y0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, y1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            Quads.quad(p, vc, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{hw, y1, z1}, new float[]{hw, y0, z0}, 0, 0, 1, 0.2f, -1, light);
            Quads.quad(p, vc, new float[]{-hw, 0, 0}, new float[]{-hw, y0, z0}, new float[]{-hw, y1, z1}, new float[]{-hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
            Quads.quad(p, vc, new float[]{hw, 0, 0}, new float[]{hw, y0, z0}, new float[]{hw, y1, z1}, new float[]{hw, 0, 0}, 0, 0, 0.3f, 0.3f, -1, light);
        }
    }
}
