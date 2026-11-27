package com.beckytidus.girlfriendmod.mixin.player;

import com.beckytidus.girlfriendmod.client.anim.PlayerAnimHolder;
import com.beckytidus.girlfriendmod.client.anim.PlayerAnimTracker;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before a player's render state is filled in: work out their interaction animation (and face her). */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("HEAD"), require = 0)
    private void girlfriendMod$animate(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        PlayerAnimTracker.update(avatar, partialTick, (PlayerAnimHolder) state);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"), require = 0)
    private void girlfriendMod$jacket(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        com.beckytidus.girlfriendmod.client.extra.MyJacket.apply(avatar, state);
    }
}
