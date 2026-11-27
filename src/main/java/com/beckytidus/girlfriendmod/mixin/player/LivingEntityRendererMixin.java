package com.beckytidus.girlfriendmod.mixin.player;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.client.anim.PlayerAnimHolder;
import com.beckytidus.girlfriendmod.client.anim.PoseApplier;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whole-body ("root") movement for players in an interaction: lean, kneel, lie down, spin... */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<S extends LivingEntityRenderState> {
    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;scale(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", shift = At.Shift.AFTER),
        require = 0
    )
    private void girlfriendMod$rootTransform(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (!(state instanceof PlayerAnimHolder holder)) return;
        AnimChannel.Layer layer = holder.girlfriendMod$getLayer();
        AnimChannel.Layer pulse = holder.girlfriendMod$getPulseLayer();
        if (layer != null || pulse != null) PoseApplier.applyRoot(poseStack, layer, pulse);
    }

    /** No name tags floating over anyone during an interaction (or while she poses for a selfie). */
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true, require = 0)
    private void girlfriendMod$hideNamesInScenes(CallbackInfoReturnable<Boolean> cir) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (com.beckytidus.girlfriendmod.client.interaction.InteractionClient.current(mc) != null || com.beckytidus.girlfriendmod.client.extra.SelfieClient.busy()
            || com.beckytidus.girlfriendmod.client.extra.CameraClient.busy())
            cir.setReturnValue(false);
    }
}
