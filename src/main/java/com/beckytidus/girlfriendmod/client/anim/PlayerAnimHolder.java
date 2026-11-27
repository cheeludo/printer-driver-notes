package com.beckytidus.girlfriendmod.client.anim;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;

/** Added to AvatarRenderState by a mixin: the interaction animation for this player this frame (or null). */
public interface PlayerAnimHolder {
    AnimChannel.Layer girlfriendMod$getLayer();

    void girlfriendMod$setLayer(AnimChannel.Layer layer);

    /** Love-meter squeeze on top of the interaction animation, or null. */
    AnimChannel.Layer girlfriendMod$getPulseLayer();

    void girlfriendMod$setPulseLayer(AnimChannel.Layer layer);

    /** The interaction stage this player is in (for body parts shown during it), or null. */
    InteractionDef.Stage girlfriendMod$getStage();

    void girlfriendMod$setStage(InteractionDef.Stage stage);
}
