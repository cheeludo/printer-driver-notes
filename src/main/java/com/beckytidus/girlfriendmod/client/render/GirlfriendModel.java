package com.beckytidus.girlfriendmod.client.render;

import com.beckytidus.girlfriendmod.client.anim.PoseApplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Player model driven by the JSON animations (see GirlFriendEntityRenderer for which ones play). */
@Environment(EnvType.CLIENT)
public class GirlfriendModel extends PlayerModel {
    private final ModelPart[] bones;

    public GirlfriendModel(ModelPart root) {
        super(root, true);
        this.bones = new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg};
    }

    @Override
    public void setupAnim(AvatarRenderState avatar) {
        super.setupAnim(avatar);
        // her curvy figure (FigureModel, drawn by BodyPartLayer) replaces the plain body and legs
        boolean figure = avatar instanceof GirlfriendRenderState;
        body.skipDraw = figure;
        jacket.skipDraw = figure;
        rightLeg.skipDraw = figure;
        leftLeg.skipDraw = figure;
        rightPants.skipDraw = figure;
        leftPants.skipDraw = figure;
        // shaped hands: her arms are drawn by BodyPartLayer too (HandsFeet), the plain ones not
        boolean hands = figure && ((GirlfriendRenderState) avatar).handsFeet == 1;
        rightArm.skipDraw = hands;
        leftArm.skipDraw = hands;
        rightSleeve.skipDraw = hands;
        leftSleeve.skipDraw = hands;
        if (!(avatar instanceof GirlfriendRenderState state)) return;
        PoseApplier.applyBones(bones, state.baseLayer, state.actionLayer, state.pulseLayer);
    }
}
