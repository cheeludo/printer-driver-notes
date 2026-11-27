package com.beckytidus.girlfriendmod.mixin.player;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.client.anim.PlayerAnimHolder;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements PlayerAnimHolder {
    @Unique
    private AnimChannel.Layer girlfriendMod$layer;

    @Unique
    private InteractionDef.Stage girlfriendMod$stage;

    @Unique
    private AnimChannel.Layer girlfriendMod$pulseLayer;

    @Override
    public AnimChannel.Layer girlfriendMod$getPulseLayer() {
        return girlfriendMod$pulseLayer;
    }

    @Override
    public void girlfriendMod$setPulseLayer(AnimChannel.Layer layer) {
        this.girlfriendMod$pulseLayer = layer;
    }

    @Override
    public InteractionDef.Stage girlfriendMod$getStage() {
        return girlfriendMod$stage;
    }

    @Override
    public void girlfriendMod$setStage(InteractionDef.Stage stage) {
        this.girlfriendMod$stage = stage;
    }

    @Override
    public AnimChannel.Layer girlfriendMod$getLayer() {
        return girlfriendMod$layer;
    }

    @Override
    public void girlfriendMod$setLayer(AnimChannel.Layer layer) {
        this.girlfriendMod$layer = layer;
    }
}
