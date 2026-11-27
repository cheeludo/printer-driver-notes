package com.beckytidus.girlfriendmod.client.furniture;

import com.beckytidus.girlfriendmod.block.CarvedInitialsBlock;
import com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** The carved heart on the bark, with your initials scratched inside it. */
@Environment(EnvType.CLIENT)
public class CarvedInitialsRenderer implements BlockEntityRenderer<CarvedInitialsBlockEntity, CarvedInitialsRenderer.State> {
    private static final Identifier HEART = Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/block/carved_heart.png");

    public static class State extends BlockEntityRenderState {
        String text = "";
        Direction facing = Direction.NORTH;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CarvedInitialsBlockEntity be, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.text = be.text;
        state.facing = be.getBlockState().hasProperty(CarvedInitialsBlock.FACING) ? be.getBlockState().getValue(CarvedInitialsBlock.FACING) : Direction.NORTH;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        // turn so local -z points away from the trunk (toward you), then sit on the bark
        pose.mulPose(new org.joml.Matrix4f().rotationY((float) Math.toRadians(-state.facing.toYRot() + 180)));
        pose.translate(0, 0, 0.5 - 0.01);
        float s = 6f / 16f;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(HEART), (p, vc) -> {
            Quads.vertex(p, vc, s, -s, 0, 0, 1, -1, light, 0, 0, -1);
            Quads.vertex(p, vc, -s, -s, 0, 1, 1, -1, light, 0, 0, -1);
            Quads.vertex(p, vc, -s, s, 0, 1, 0, -1, light, 0, 0, -1);
            Quads.vertex(p, vc, s, s, 0, 0, 0, -1, light, 0, 0, -1);
        });
        if (!state.text.isEmpty()) {
            Font font = Minecraft.getInstance().font;
            var seq = Component.literal(state.text).getVisualOrderText();
            float w = font.width(seq);
            pose.pushPose();
            pose.translate(0, 0.02, -0.005);
            float k = 0.0125f;
            pose.scale(-k, -k, k);
            collector.submitText(pose, -w / 2f, -4f, seq, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFF3B2414, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
