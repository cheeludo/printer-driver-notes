package com.beckytidus.girlfriendmod.client.pc;

import com.beckytidus.girlfriendmod.block.BigScreenBlock;
import com.beckytidus.girlfriendmod.block.BigScreenBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** One panel of a big screen: its piece of your PC's monitor, edge to edge, lit up; or glossy black when it's off. */
@Environment(EnvType.CLIENT)
public class BigScreenRenderer implements BlockEntityRenderer<BigScreenBlockEntity, BigScreenRenderer.State> {
    private static final Identifier BLACK = Identifier.withDefaultNamespace("textures/block/black_concrete.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        boolean on;
        int monitor, tileW = 1, tileH = 1, tileX, tileY;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BigScreenBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.facing = be.getBlockState().hasProperty(BigScreenBlock.FACING) ? be.getBlockState().getValue(BigScreenBlock.FACING) : Direction.NORTH;
        state.on = be.on;
        state.monitor = be.monitor;
        state.tileW = be.tileW;
        state.tileH = be.tileH;
        state.tileX = be.tileX;
        state.tileY = be.tileY;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.on) return; // the block's own glossy black face
        PcFeed.Info feed = PcFeed.use(state.monitor);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot() + 180)));
        pose.translate(0, 0, 0.5 - 1.05 / 16.0);
        final int light = FULL_BRIGHT; // a screen glows
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(BLACK), (p, vc) -> quad(p, vc, 0.5f, -0.5f, -0.5f, 0.5f, 0, 0, 1, 1, 0.001f, light, 0xFF0A0A0C));
        if (feed != null) {
            float aspect = feed.width() / (float) Math.max(1, feed.height());
            float W = state.tileW, H = state.tileH;
            float iw = W, ih = W / aspect;
            if (ih > H) {
                ih = H;
                iw = H * aspect;
            }
            float ix0 = (W - iw) / 2, iy0 = (H - ih) / 2, ix1 = ix0 + iw, iy1 = iy0 + ih;
            float cx0 = Math.max(ix0, state.tileX), cx1 = Math.min(ix1, state.tileX + 1f);
            float cy0 = Math.max(iy0, state.tileY), cy1 = Math.min(iy1, state.tileY + 1f);
            if (cx1 > cx0 && cy1 > cy0) {
                float tx = state.tileX, ty = state.tileY;
                float lx0 = 0.5f - (cx0 - tx), lx1 = 0.5f - (cx1 - tx), ly0 = 0.5f - (cy0 - ty), ly1 = 0.5f - (cy1 - ty);
                float u0 = (cx0 - ix0) / iw, u1 = (cx1 - ix0) / iw, v0 = (cy0 - iy0) / ih, v1 = (cy1 - iy0) / ih;
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(feed.id()), (p, vc) -> quad(p, vc, lx0, lx1, ly1, ly0, u0, v0, u1, v1, 0, light, -1));
            }
        }
        pose.popPose();
    }

    /** A flat quad facing out (local +x is your left as you look at it). */
    static void quad(PoseStack.Pose p, VertexConsumer vc, float xl, float xr, float yb, float yt, float u0, float v0, float u1, float v1, float z, int light, int color) {
        vc.addVertex(p, xl, yb, z).setColor(color).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xr, yb, z).setColor(color).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xr, yt, z).setColor(color).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
        vc.addVertex(p, xl, yt, z).setColor(color).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, -1);
    }
}
