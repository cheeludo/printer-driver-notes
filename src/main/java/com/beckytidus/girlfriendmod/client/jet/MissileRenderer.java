package com.beckytidus.girlfriendmod.client.jet;

import com.beckytidus.girlfriendmod.client.furniture.Quads;
import com.beckytidus.girlfriendmod.jet.MissileEntity;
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

/** A heat-seeker: a slim white body, a dark seeker head, four fins and a bright motor glow at the back. */
@Environment(EnvType.CLIENT)
public class MissileRenderer extends EntityRenderer<MissileEntity, MissileRenderer.State> {
    private static final Identifier WHITE = Identifier.withDefaultNamespace("textures/block/white_concrete.png"),
        DARK = Identifier.withDefaultNamespace("textures/block/gray_concrete.png"), FIRE = Identifier.withDefaultNamespace("textures/block/orange_concrete.png");

    public static class State extends EntityRenderState {
        float yaw, pitch;
    }

    public MissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MissileEntity m, State s, float pt) {
        super.extractRenderState(m, s, pt);
        s.yaw = Mth.rotLerp(pt, m.yRotO, m.getYRot());
        s.pitch = Mth.lerp(pt, m.xRotO, m.getXRot());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
        int light = s.lightCoords;
        pose.pushPose();
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-s.yaw)));
        pose.mulPose(new org.joml.Matrix4f().rotationX((float) Math.toRadians(s.pitch)));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(WHITE), (p, vc) -> {
            Quads.box(p, vc, -0.09f, -0.09f, -0.9f, 0.09f, 0.09f, 0.7f, -1, light);
            Quads.box(p, vc, -0.3f, -0.02f, -0.9f, 0.3f, 0.02f, -0.6f, -1, light);
            Quads.box(p, vc, -0.02f, -0.3f, -0.9f, 0.02f, 0.3f, -0.6f, -1, light);
        });
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(DARK), (p, vc) -> Quads.box(p, vc, -0.07f, -0.07f, 0.7f, 0.07f, 0.07f, 0.95f, -1, light));
        c.submitCustomGeometry(pose, RenderTypes.entityCutout(FIRE), (p, vc) -> Quads.box(p, vc, -0.07f, -0.07f, -1.3f, 0.07f, 0.07f, -0.9f, 0xFFFFB060, 0xF000F0));
        pose.popPose();
        super.submit(s, pose, c, camera);
    }
}
