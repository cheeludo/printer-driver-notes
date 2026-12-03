package com.beckytidus.girlfriendmod.client.render;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

@Environment(EnvType.CLIENT)
public class GirlfriendRenderState extends AvatarRenderState {
    public int emote;
    /** Ticks the current emote has been playing, with partial tick. */
    public float emoteTime;
    public boolean sitting;
    public boolean sulking;
    /** Resting pose layer (sit, sulk) and action layer (emotes, interactions), sampled for this frame. */
    public final AnimChannel.Layer baseLayer = new AnimChannel.Layer();
    public final AnimChannel.Layer actionLayer = new AnimChannel.Layer();
    /** Love-meter squeeze, played on top of everything. */
    public final AnimChannel.Layer pulseLayer = new AnimChannel.Layer();
    /** 0..1: how pressed-in her bust/rear are this frame. */
    public float squish;
    /** Hair swing (radians, + = the ends swing back), sideways swing, and the land/jump squash (+ = squashed). */
    public float hairSwingX, hairSwingZ, landSquash;
    /** Her flowing skirt: how long (pixels, 0 = none), which layer it's painted on, how full, its flare round the hem and its twist. */
    public int skirtLength, skirtLayer;
    /** A tie-front top's knot this frame (drawn as real cloth under her bust). */
    public boolean knot;
    /** What she's wearing this frame (for the skirt). */
    public String skirtLook = "";
    public float skirtFullness, skirtTwist;
    public final float[] skirtFlare = new float[com.beckytidus.girlfriendmod.anim.SkirtMotion.SPOKES];
    /** Current interaction stage (for body parts it shows/hides), or null. */
    public InteractionDef.Stage stage;
    /** Her figure sliders, 0..2. */
    public float bustSize;
    public float rearSize;
    /** Her bust and rear shapes (content.FigureShapes). */
    public int bustShape, rearShape, bellyShape;
    /** Her hands and feet (0 blocky, 1 shaped) and nail polish (FigureShapes.NAILS index, 0 none). */
    public int handsFeet = 1, nailColor, jewelry;
    /** Her curves (FigureModel). */
    public float hipsSize = 1, waistSize = 1, thighSize = 1;
    /** Live eyes (EyeLayer): which eyes are open (1 = image-left eye, 2 = image-right), iris positions in eye cells, the plain skin to sample. */
    public int eyeMask;
    /** Little pink hearts over her eyes during scenes; pulse 0..1 (stronger while you hold her close with Shift). */
    public boolean heartEyes;
    public float heartPulse;
    /** In a menu: how far you've dragged her around. */
    public float previewSpin;
    public float irisL, irisR, irisY;
    public net.minecraft.resources.Identifier eyeTexture;
}
