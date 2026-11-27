package com.beckytidus.girlfriendmod.mixin.player;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.client.anim.PlayerAnimHolder;
import com.beckytidus.girlfriendmod.client.anim.PoseApplier;
import com.beckytidus.girlfriendmod.client.render.GirlfriendRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

/** After vanilla posed a player: apply their interaction animation on top. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> {
    protected PlayerModelMixin(ModelPart root, Function<Identifier, RenderType> renderType) {
        super(root, renderType);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"), require = 0)
    private void girlfriendMod$applyInteraction(AvatarRenderState state, CallbackInfo ci) {
        if (state instanceof GirlfriendRenderState || !(state instanceof PlayerAnimHolder holder)) return;
        AnimChannel.Layer layer = holder.girlfriendMod$getLayer();
        AnimChannel.Layer pulse = holder.girlfriendMod$getPulseLayer();
        if (layer == null && pulse == null) return;
        PoseApplier.applyBones(new ModelPart[]{this.head, this.body, this.rightArm, this.leftArm, this.rightLeg, this.leftLeg}, layer, pulse);
    }
}
