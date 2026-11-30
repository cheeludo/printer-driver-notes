package com.beckytidus.girlfriendmod.mixin.player;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a picture camera is looking (ShotCamera), the "inside a block / on fire / underwater" overlays of your own
 * eyes don't belong in it: the picture is taken from somewhere else, so they're left out.
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectMixin {
    @Inject(method = "renderScreenEffect", at = @At("HEAD"), cancellable = true, require = 0)
    private void girlfriendMod$noOverlayForPictures(CallbackInfo ci) {
        if (com.beckytidus.girlfriendmod.client.extra.ShotCamera.active) {
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.overlaysSkipped++;
            ci.cancel();
        }
    }
}
