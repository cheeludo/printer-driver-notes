package com.beckytidus.girlfriendmod.client.parts;

import com.beckytidus.girlfriendmod.client.clothes.ClothesTextures;
import com.beckytidus.girlfriendmod.client.render.GirlfriendRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Vector3f;

/**
 * Her irises, drawn just in front of her face so they can sit anywhere inside her eyes (not only three spots baked
 * into the texture). The iris keeps its exact shape (her own dark + light iris pixels, sampled from her skin) and
 * slides smoothly; looking up or down it tucks a little under her lashes or lower lid.
 */
@Environment(EnvType.CLIENT)
public class EyeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public EyeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (!(state instanceof GirlfriendRenderState g) || g.eyeMask == 0 || g.eyeTexture == null) return;
        PlayerModel m = getParentModel();
        if (!m.head.visible) return;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
        float irisL = g.irisL, irisR = g.irisR, irisY = g.irisY;
        int mask = g.eyeMask;
        poseStack.pushPose();
        m.head.translateAndRotate(poseStack);
        if (!g.heartEyes) collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(g.eyeTexture), (pose, vc) -> {
            Vector3f n = new Vector3f();
            if ((mask & 1) != 0) {
                cell(pose, vc, n, light, overlay, ClothesTextures.EYE_GRID_L + irisL, irisY, ClothesTextures.IRIS_L_DARK);
                cell(pose, vc, n, light, overlay, ClothesTextures.EYE_GRID_L + irisL + 1, irisY, ClothesTextures.IRIS_L_LIGHT);
            }
            if ((mask & 2) != 0) {
                cell(pose, vc, n, light, overlay, ClothesTextures.EYE_GRID_R + irisR, irisY, ClothesTextures.IRIS_R_LIGHT);
                cell(pose, vc, n, light, overlay, ClothesTextures.EYE_GRID_R + irisR + 1, irisY, ClothesTextures.IRIS_R_DARK);
            }
        });
        if (g.heartEyes) {
            // little pink hearts in place of her pupils (they follow her gaze), a touch bigger on each heartbeat
            float grow = 1f + 0.14f * g.heartPulse;
            collector.order(3).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(HEART), (pose, vc) -> {
                Vector3f n = new Vector3f();
                float cy = (ClothesTextures.EYE_GRID_ROW + irisY) / 2f - 16 + 0.25f;
                if ((mask & 1) != 0) heart(pose, vc, n, light, overlay, (ClothesTextures.EYE_GRID_L + irisL + 1) / 2f - 12, cy, grow);
                if ((mask & 2) != 0) heart(pose, vc, n, light, overlay, (ClothesTextures.EYE_GRID_R + irisR + 1) / 2f - 12, cy, grow);
            });
        }
        poseStack.popPose();
    }

    private static final net.minecraft.resources.Identifier HEART = net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/effect/heart_eye.png");

    /** One heart (the heart particle's picture), centred on an eye, in skin pixels. */
    private static void heart(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float cx, float cy, float grow) {
        float hw = 0.6f * grow, hh = 0.55f * grow, z = -4.05f; // about the size of her pupil
        pose.transformNormal(0, 0, -1, n);
        n.normalize();
        int pink = 0xFFFFFFFF; // the picture is already pink
        hv(pose, vc, n, light, overlay, cx - hw, cy - hh, z, 0, 0, pink);
        hv(pose, vc, n, light, overlay, cx + hw, cy - hh, z, 1, 0, pink);
        hv(pose, vc, n, light, overlay, cx + hw, cy + hh, z, 1, 1, pink);
        hv(pose, vc, n, light, overlay, cx - hw, cy + hh, z, 0, 1, pink);
        hv(pose, vc, n, light, overlay, cx - hw, cy + hh, z, 0, 1, pink);
        hv(pose, vc, n, light, overlay, cx + hw, cy + hh, z, 1, 1, pink);
        hv(pose, vc, n, light, overlay, cx + hw, cy - hh, z, 1, 0, pink);
        hv(pose, vc, n, light, overlay, cx - hw, cy - hh, z, 0, 0, pink);
    }

    private static void hv(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x, float y, float z, float u, float v, int color) {
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(color).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }

    /** One iris cell at grid column col (128 grid of the skin), shifted dy cells down, clipped to her eye row. */
    private static void cell(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float col, float dy, int srcCol) {
        float row = ClothesTextures.EYE_GRID_ROW;
        float y0 = row + dy, y1 = y0 + 1, cy0 = Math.max(y0, row), cy1 = Math.min(y1, row + 1);
        if (cy1 - cy0 < 0.05f) return;
        // grid cells are half a skin pixel; the face's front spans skin x 8..16 -> model x -4..4, skin y 8..16 -> model y -8..0
        float x0 = col / 2f - 12, x1 = x0 + 0.5f, py0 = cy0 / 2f - 16, py1 = cy1 / 2f - 16, z = -4.02f;
        // sample a little inside the source cell so the edges never pick up neighbouring pixels
        float u0 = srcCol / 2f + 0.03f, u1 = srcCol / 2f + 0.47f;
        float v0 = (row + (cy0 - y0)) / 2f, v1 = (row + (cy1 - y0)) / 2f;
        v0 = Math.min(v0 + 0.015f, v1);
        v1 = Math.max(v1 - 0.015f, v0);
        pose.transformNormal(0, 0, -1, n);
        n.normalize();
        // both windings, so it shows whichever way the face is culled
        v(pose, vc, n, light, overlay, x0, py0, z, u0, v0);
        v(pose, vc, n, light, overlay, x1, py0, z, u1, v0);
        v(pose, vc, n, light, overlay, x1, py1, z, u1, v1);
        v(pose, vc, n, light, overlay, x0, py1, z, u0, v1);
        v(pose, vc, n, light, overlay, x0, py1, z, u0, v1);
        v(pose, vc, n, light, overlay, x1, py1, z, u1, v1);
        v(pose, vc, n, light, overlay, x1, py0, z, u1, v0);
        v(pose, vc, n, light, overlay, x0, py0, z, u0, v0);
    }

    private static void v(PoseStack.Pose pose, VertexConsumer vc, Vector3f n, int light, int overlay, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x / 16f, y / 16f, z / 16f).setColor(-1).setUv(u / 64f, v / 64f).setOverlay(overlay).setLight(light).setNormal(n.x(), n.y(), n.z());
    }
}
