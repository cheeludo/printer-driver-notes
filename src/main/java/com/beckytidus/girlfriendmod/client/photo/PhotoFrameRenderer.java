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
        int tileW = 1, tileH = 1, tileX, tileY;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PhotoFrameBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.photo = be.photo;
        state.tileW = be.tileW;
        state.tileH = be.tileH;
        state.tileX = be.tileX;
        state.tileY = be.tileY;
        state.facing = be.getBlockState().hasProperty(PhotoFrameBlock.FACING) ? be.getBlockState().getValue(PhotoFrameBlock.FACING) : Direction.NORTH;
    }

    /** A flat quad facing out of the frame: (xl,yt) top-left as you see it (local +x is your left) with uv (u0,v0). */
    private static void quad(com.mojang.blaze3d.vertex.PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer vc, float xl, float xr, float yb, float yt,
                             float u0, float v0, float u1, float v1, float back, int light) {
        float z = back;
        vc.addVertex(p, xl, yb, z).setColor(-1).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xr, yb, z).setColor(-1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xr, yt, z).setColor(-1).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xl, yt, z).setColor(-1).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        PhotoTextures.Loaded tex = PhotoTextures.get(state.photo);
        if (tex == null) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot() + 180)));
        int light = state.lightCoords;
        float aspect = tex.width() / (float) Math.max(1, tex.height());
        if (state.tileW > 1 || state.tileH > 1) {
            // one piece of a photo spread over a wall of frames: edge to edge, in front of the frame borders, so the
            // pieces meet up into one big picture; any space the photo doesn't fill is black
            pose.translate(0, 0, 0.5 - 2.05 / 16.0);
            float W = state.tileW, H = state.tileH;
            float iw = W, ih = W / aspect;
            if (ih > H) {
                ih = H;
                iw = H * aspect;
            }
            float ix0 = (W - iw) / 2, iy0 = (H - ih) / 2, ix1 = ix0 + iw, iy1 = iy0 + ih;
            float cx0 = Math.max(ix0, state.tileX), cx1 = Math.min(ix1, state.tileX + 1f);
            float cy0 = Math.max(iy0, state.tileY), cy1 = Math.min(iy1, state.tileY + 1f);
            final float tx = state.tileX, ty = state.tileY;
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(net.minecraft.resources.Identifier.withDefaultNamespace("textures/block/black_concrete.png")), (p, vc) ->
                quad(p, vc, 0.5f, -0.5f, -0.5f, 0.5f, 0, 0, 1, 1, 0.001f, light));
            if (cx1 > cx0 && cy1 > cy0) {
                // wall coords (x right, y down) -> this block (local +x is your left, +y up)
                float lx0 = 0.5f - (cx0 - tx), lx1 = 0.5f - (cx1 - tx), ly0 = 0.5f - (cy0 - ty), ly1 = 0.5f - (cy1 - ty);
                float u0 = (cx0 - ix0) / iw, u1 = (cx1 - ix0) / iw, v0 = (cy0 - iy0) / ih, v1 = (cy1 - iy0) / ih;
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex.id()), (p, vc) -> quad(p, vc, lx0, lx1, ly1, ly0, u0, v0, u1, v1, 0, light));
            }
            pose.popPose();
            return;
        }
        // the photo plane sits just in front of the frame's backing (the frame hangs on the wall behind)
        pose.translate(0, 0, 0.5 - 1.05 / 16.0);
        float maxW = 13f / 16f, maxH = 13f / 16f;
        float w = maxW, h = maxW / aspect;
        if (h > maxH) {
            h = maxH;
            w = maxH * aspect;
        }
        float x0 = -w / 2, x1 = w / 2, y0 = -h / 2, y1 = h / 2;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(tex.id()), (p, vc) -> {
            vc.addVertex(p, x1, y0, 0).setColor(-1).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x0, y0, 0).setColor(-1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x0, y1, 0).setColor(-1).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
            vc.addVertex(p, x1, y1, 0).setColor(-1).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        });
        pose.popPose();
    }
}
