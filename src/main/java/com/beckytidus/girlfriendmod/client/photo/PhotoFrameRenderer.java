package com.beckytidus.girlfriendmod.client.photo;

import com.beckytidus.girlfriendmod.block.PhotoFrameBlock;
import com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Draws the chosen photo inside the frame, keeping its shape (wide photos get a little border top and bottom). */
@Environment(EnvType.CLIENT)
public class PhotoFrameRenderer implements BlockEntityRenderer<PhotoFrameBlockEntity, PhotoFrameRenderer.State> {
    public static class State extends BlockEntityRenderState {
        String photo = "";
        Direction facing = Direction.NORTH;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotoFrameBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.photo = be.photo;
        state.facing = be.getBlockState().hasProperty(PhotoFrameBlock.FACING) ? be.getBlockState().getValue(PhotoFrameBlock.FACING) : Direction.NORTH;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        PhotoTextures.Loaded tex = PhotoTextures.get(state.photo);
        if (tex == null) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot() + 180)));
        // the photo plane sits just in front of the frame's backing (the frame hangs on the wall behind)
        pose.translate(0, 0, 0.5 - 1.05 / 16.0);
        float maxW = 13f / 16f, maxH = 13f / 16f;
        float aspect = tex.width() / (float) Math.max(1, tex.height());
        float w = maxW, h = maxW / aspect;
        if (h > maxH) {
            h = maxH;
            w = maxH * aspect;
        }
        float x0 = -w / 2, x1 = w / 2, y0 = -h / 2, y1 = h / 2;
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex.id()), (p, vc) -> {
            vc.addVertex(p, x1, y0, 0).setColor(-1).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x0, y0, 0).setColor(-1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x0, y1, 0).setColor(-1).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x1, y1, 0).setColor(-1).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        });
        pose.popPose();
    }
}
