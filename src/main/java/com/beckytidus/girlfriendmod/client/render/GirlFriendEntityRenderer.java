package com.beckytidus.girlfriendmod.client.render;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.client.anim.PoseApplier;
import com.beckytidus.girlfriendmod.client.parts.BodyPartLayer;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

@Environment(EnvType.CLIENT)
public class GirlFriendEntityRenderer extends HumanoidMobRenderer<GirlFriendEntity, AvatarRenderState, PlayerModel> {
    /** For tests: frames she was drawn sitting across from you in a ride. */
    public static volatile long acrossDrawn;
    private final EntityRendererProvider.Context ctx;

    public GirlFriendEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new GirlfriendModel(context.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5f);
        this.ctx = context;
        addLayer(new BodyPartLayer(this, true));
        addLayer(new com.beckytidus.girlfriendmod.client.parts.EyeLayer(this));
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new GirlfriendRenderState();
    }

    /** Her undressed skin by entity id, for the dress-up screen's preview. */
    /** Outfit to show for one photo (selfies), by entity id. */
    public static final java.util.Map<Integer, String> SELFIE_LOOK = new java.util.concurrent.ConcurrentHashMap<>();

    public static final java.util.Map<Integer, Identifier> PLAIN_SKINS = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void extractRenderState(GirlFriendEntity entity, AvatarRenderState avatar, float partialTick) {
        super.extractRenderState(entity, avatar, partialTick);
        GirlfriendRenderState state = (GirlfriendRenderState) avatar;
        ResolvableProfile profile = entity.getSkinProfile();
        if (profile != ResolvableProfile.Static.EMPTY && profile.name().isPresent()) {
            state.skin = ctx.getPlayerSkinRenderCache().getOrDefault(profile).playerSkin();
        } else {
            state.skin = builtInSkin(entity.getTextureVariant());
        }
        if (state.skin != null) PLAIN_SKINS.put(entity.getId(), state.skin.body().texturePath());
        // clothes and her expression are painted onto a copy of her skin (bust spheres pick them up too)
        String clothes = entity.getClothesSignature();
        int face = faceFlags(entity);
        if (com.beckytidus.girlfriendmod.client.extra.SelfieClient.posing(entity.getId())) face &= ~com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.EYES_CLOSED; // no blinking in photos
        String look = SELFIE_LOOK.get(entity.getId());
        state.previewSpin = 0;
        if (com.beckytidus.girlfriendmod.client.screen.HerPreview.yaw != null) {
            // drawn in a menu: turned the way you dragged her, maybe in the wardrobe's outfit
            // (the menu sets her body angle itself after this, so the turn is applied in scale())
            state.previewSpin = com.beckytidus.girlfriendmod.client.screen.HerPreview.yaw;
            String pv = com.beckytidus.girlfriendmod.client.screen.HerPreview.look;
            if (pv != null) {
                StringBuilder keep = new StringBuilder(pv);
                for (String enc : clothes.split(";")) if (enc.startsWith("hair=")) keep.append(keep.isEmpty() ? "" : ";").append(enc);
                look = keep.toString();
            }
        }
        if (look != null) { // dressed differently just for a selfie
            if (look.endsWith("#blush")) {
                look = look.substring(0, look.length() - 6);
                face |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.BLUSH;
            }
            clothes = look;
        }
        // her figure: shading painted on her chest (skin and clothes), bigger with the Bust size
        float bust = Math.round(Math.clamp(entity.getBustSize(), 0f, com.beckytidus.girlfriendmod.entity.GirlFriendEntity.MAX_FIGURE) * 4) / 4f;
        if (bust > 0) clothes = clothes.isEmpty() ? "bust=" + bust : clothes + ";bust=" + bust;
        if (bust > 0 && entity.getBustShape() != 0) clothes = clothes + ";bshape=" + entity.getBustShape();
        // her eyes: drawn live on top of the face so they can hold real eye contact (smooth, up/down too)
        state.eyeMask = 0;
        state.heartEyes = false;
        if (state.skin != null && com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.liveEyes(state.skin.body().texturePath())) {
            int open = (face & com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.EYES_CLOSED) != 0 ? 0
                : (face & com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.WINK) != 0 ? 1 : 3;
            face = (face & ~(3 << com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.GAZE_SHIFT)) | com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.BLANK_IRIS;
            state.eyeTexture = state.skin.body().texturePath();
            state.eyeMask = open;
            eyes(entity, state, partialTick);
            // in a scene: pink heart eyes, beating faster while you hold her close
            state.heartEyes = entity.isInInteraction() && com.beckytidus.girlfriendmod.client.screen.HerPreview.yaw == null;
            float beat = (entity.tickCount + partialTick) * (entity.isLoveHeld() ? 0.45f : 0.2f);
            state.heartPulse = (float) (0.5 + 0.5 * Math.sin(beat)) * (entity.isLoveHeld() ? 1f : 0.5f);
        }
        state.skirtLook = clothes;
        if ((!clothes.isEmpty() || face != 0) && state.skin != null) {
            Identifier plain = state.skin.body().texturePath();
            Identifier dressed = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clothed(plain, clothes, face);
            if (!dressed.equals(plain)) state.skin = new PlayerSkin(new ClientAsset.ResourceTexture(dressed, dressed), null, null, PlayerModelType.SLIM, true);
        }
        // carried: drawn right where you are this frame (no lag behind you while you walk)
        int close = entity.getCloseness();
        if ((close == com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS || close == com.beckytidus.girlfriendmod.interaction.Closeness.PIGGYBACK)
            && entity.level().getEntity(entity.getClosenessPartner()) instanceof net.minecraft.world.entity.player.Player you) {
            net.minecraft.world.phys.Vec3 at = you.getPosition(partialTick).add(com.beckytidus.girlfriendmod.interaction.Closeness.rideOffset(close, you.getViewYRot(partialTick)));
            state.x = at.x;
            state.y = at.y;
            state.z = at.z;
            state.bodyRot = you.getViewYRot(partialTick) + (close == com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS ? 90 : 0);
        }
        // sitting across from you in a limo, a jet or a train: she faces back down the cabin at you (the game would
        // otherwise turn every rider the way the vehicle faces)
        if (com.beckytidus.girlfriendmod.ride.Rides.across(entity)) {
            float facing = net.minecraft.util.Mth.rotLerp(partialTick, entity.getVehicle().yRotO, entity.getVehicle().getYRot()) + 180;
            float head = net.minecraft.util.Mth.rotLerp(partialTick, entity.yHeadRotO, entity.getYHeadRot());
            state.bodyRot = facing;
            state.yRot = net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(head - facing), -70, 70);
            acrossDrawn++;
        }
        state.emote = entity.getEmoteTicks() > 0 ? entity.getEmoteType() : GirlFriendEntity.EMOTE_NONE;
        float now = entity.tickCount + partialTick;
        state.emoteTime = now;
        state.sitting = entity.isSitting();
        state.sulking = entity.isSulking();

        // resting pose: sulking beats sitting; nothing while an interaction places her
        String base = null;
        if (!entity.isInInteraction() && entity.getCloseness() == com.beckytidus.girlfriendmod.interaction.Closeness.NONE) {
            if (entity.isSulking()) base = "state_sulk";
            else if (entity.isSitting()) base = "state_sit";
            else if (entity.walkAnimation.speed() < 0.05f) base = "state_idle";
        }
        entity.clientBaseAnim.update(base, 0, now);
        entity.clientBaseAnim.sample(now, state.baseLayer);

        // action: an interaction stage, otherwise the current emote
        String action = null;
        int key = 0;
        state.stage = null;
        state.bustSize = entity.getBustSize();
        state.rearSize = entity.getRearSize();
        state.bustShape = entity.getBustShape();
        state.rearShape = entity.getRearShape();
        state.bellyShape = entity.getBellyShape();
        state.handsFeet = entity.getHandsFeet();
        state.nailColor = entity.getNailColor();
        state.jewelry = entity.getBodyJewelry();
        state.hipsSize = entity.getHipsSize();
        state.waistSize = entity.getWaistSize();
        state.thighSize = entity.getThighSize();
        if (com.beckytidus.girlfriendmod.client.extra.SelfieClient.posing(entity.getId())) {
            action = "emote_selfie"; // striking a pose for the photo
            key = -7700;
        } else if (entity.isInInteraction()) {
            InteractionDef def = GirlfriendContent.interaction(entity.getInteractionId());
            InteractionDef.Stage stage = def == null ? null : def.stage(entity.getInteractionStage());
            state.stage = stage;
            if (stage != null) action = stage.girlfriendAnimation;
            key = entity.getInteractionSeq();
        } else if (com.beckytidus.girlfriendmod.client.car.CarClient.seatAnimation(entity, true) != null) {
            action = com.beckytidus.girlfriendmod.client.car.CarClient.seatAnimation(entity, true); // in your car: arm out the window (or snuggled up at the drive-in)
            key = -9100;
        } else if (entity.getCloseness() != com.beckytidus.girlfriendmod.interaction.Closeness.NONE
            && (entity.getCloseness() != com.beckytidus.girlfriendmod.interaction.Closeness.HAND || state.emote == GirlFriendEntity.EMOTE_NONE)) {
            // holding your hand / in your arms / on your back
            action = com.beckytidus.girlfriendmod.interaction.Closeness.animGirl(entity.getCloseness());
            key = -8800 - entity.getCloseness();
        } else if (state.emote != GirlFriendEntity.EMOTE_NONE) {
            action = Emotes.animationId(state.emote);
            key = entity.getEmoteSeq();
        }
        entity.clientActionAnim.update(action, key, now);
        entity.clientActionAnim.sample(now, state.actionLayer);

        // love meter: while Shift is held she stays pressed close, and her figure squishes flat
        boolean held = entity.isLoveHeld() && state.stage != null && state.stage.loveMeter;
        entity.clientPulseAnim.update(held ? state.stage.loveAnimationGirlfriend : null, 0, now);
        entity.clientPulseAnim.sample(now, state.pulseLayer);
        float dt = entity.clientSquishTime < 0 ? 0f : Math.clamp(now - entity.clientSquishTime, 0f, 5f);
        entity.clientSquishTime = now;
        entity.clientSquish += ((held ? 1f : 0f) - entity.clientSquish) * Math.min(1f, dt * 0.12f);
        float sq = state.stage == null ? 0f : state.stage.bustSquish;
        state.squish = Math.min(1f, sq + 0.65f * entity.clientSquish);
        HairPhysics.update(entity, state, now, partialTick);
        SkirtPhysics.update(entity, state, state.skirtLook, now, partialTick);
        state.knot = com.beckytidus.girlfriendmod.client.parts.KnotModel.knotIn(state.skirtLook);
    }

    /**
     * Where her irises sit this frame. Looking at you, she holds real eye contact: her irises follow your eyes exactly
     * (left/right and up/down) and turn in a little when you're close. Her glances away and wandering eyes from
     * {@link #gaze} still happen, and the irises glide between spots instead of jumping.
     */
    private static void eyes(GirlFriendEntity entity, GirlfriendRenderState state, float pt) {
        if (com.beckytidus.girlfriendmod.client.screen.HerPreview.yaw != null) {
            // in a menu she looks out at you
            state.irisL = 1.5f;
            state.irisR = 0.5f;
            state.irisY = 0;
            return;
        }
        int g = gaze(entity);
        float tx = 0, ty = 0, conv = 0.45f;
        boolean contact = false;
        net.minecraft.client.player.LocalPlayer you = net.minecraft.client.Minecraft.getInstance().player;
        if (g == 1) tx = 1;
        else if (g == 2) tx = -1;
        else if (g == 3) {
            conv = 0.1f;
            ty = -0.3f;
        } else if (you != null && you.level() == entity.level()) {
            net.minecraft.world.phys.Vec3 her = entity.getEyePosition(pt), me = you.getEyePosition(pt);
            double dx = me.x - her.x, dy = me.y - her.y, dz = me.z - her.z, hd = Math.sqrt(dx * dx + dz * dz), d = Math.sqrt(hd * hd + dy * dy);
            float headYaw = net.minecraft.util.Mth.rotLerp(pt, entity.yHeadRotO, entity.yHeadRot);
            float rel = net.minecraft.util.Mth.wrapDegrees((float) (net.minecraft.util.Mth.atan2(dz, dx) * (180F / Math.PI)) - 90F - headYaw);
            if (d < 16 && Math.abs(rel) < 110) {
                contact = true;
                tx = Math.clamp(rel / 48f, -1f, 1f);
                float pitchTo = (float) -Math.toDegrees(Math.atan2(dy, Math.max(0.01, hd)));
                ty = Math.clamp((pitchTo - entity.getViewXRot(pt)) / 32f, -1f, 1f);
                conv = (float) Math.clamp(1.4 / Math.max(0.5, d), 0.25, 1.0);
            }
        }
        float wantL = Math.clamp(1 - tx + conv, 0f, 2f), wantR = Math.clamp(1 - tx - conv, 0f, 2f), wantY = ty * 0.4f;
        float now = entity.tickCount + pt;
        float dt = entity.clientEyeTime < 0 ? 100f : Math.clamp(now - entity.clientEyeTime, 0f, 5f);
        entity.clientEyeTime = now;
        float k = 1f - (float) Math.exp(-dt * (contact ? 0.9f : 0.55f));
        entity.clientIrisL += (wantL - entity.clientIrisL) * k;
        entity.clientIrisR += (wantR - entity.clientIrisR) * k;
        entity.clientIrisY += (wantY - entity.clientIrisY) * k;
        state.irisL = entity.clientIrisL;
        state.irisR = entity.clientIrisR;
        state.irisY = entity.clientIrisY;
    }

    /** Blinking, sleepy eyes in bed, blushing while you hold her close, winks. */
    private static int faceFlags(GirlFriendEntity entity) {
        int flags = 0;
        int t = entity.tickCount;
        if (t >= entity.clientNextBlink) {
            entity.clientBlinkUntil = t + 3;
            entity.clientNextBlink = t + 60 + entity.getRandom().nextInt(100);
        }
        if (t < entity.clientBlinkUntil) flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.EYES_CLOSED;
        int expr = entity.getExpression();
        if (expr == GirlFriendEntity.FACE_BLUSH) flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.BLUSH;
        if (expr == GirlFriendEntity.FACE_WINK) flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.WINK;
        if (expr == GirlFriendEntity.FACE_SLEEPY) flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.EYES_CLOSED;
        flags |= gaze(entity) << com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.GAZE_SHIFT;
        if (entity.isInInteraction()) {
            InteractionDef def = GirlfriendContent.interaction(entity.getInteractionId());
            if (def != null) {
                if (def.untilOwnerWakes) flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.EYES_CLOSED;
                if (entity.isLoveHeld() || def.id.equals("kiss") || def.id.equals("hold") || def.id.equals("couch_lap_lie"))
                    flags |= com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.BLUSH;
            }
        }
        return flags;
    }

    /**
     * Her eyes: they follow you when you're near and in front of her (also during scenes and animations), glance away
     * now and then, and wander when you're not around. 0 = at you (her normal look), 1 = to her right, 2 = to her left,
     * 3 = off into the distance.
     */
    public static int gaze(GirlFriendEntity entity) {
        int t = entity.tickCount;
        if (t < entity.clientGazeUntil) return entity.clientGaze;
        net.minecraft.client.player.LocalPlayer you = net.minecraft.client.Minecraft.getInstance().player;
        var r = entity.getRandom();
        int g = 0;
        int hold = 6;
        boolean seesYou = false;
        if (you != null && you.level() == entity.level() && you.distanceToSqr(entity) < 14 * 14) {
            double dx = you.getX() - entity.getX(), dz = you.getZ() - entity.getZ();
            float toYou = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180F / Math.PI)) - 90F;
            float rel = net.minecraft.util.Mth.wrapDegrees(toYou - entity.getYHeadRot());
            if (Math.abs(rel) < 110) {
                seesYou = true;
                g = Math.abs(rel) <= 14 ? 0 : rel > 0 ? 1 : 2;
            }
        }
        if (seesYou) {
            // a shy little glance away now and then, then right back to you
            if (t >= entity.clientNextGlance) {
                entity.clientNextGlance = t + 80 + r.nextInt(160);
                if (r.nextInt(3) == 0) {
                    g = 1 + r.nextInt(3);
                    hold = 10 + r.nextInt(14);
                }
            }
        } else if (t >= entity.clientNextGlance) {
            // nobody to look at: her eyes wander
            entity.clientNextGlance = t + 30 + r.nextInt(70);
            int roll = r.nextInt(10);
            g = roll < 4 ? 0 : roll < 6 ? 1 : roll < 8 ? 2 : 3;
            hold = 20 + r.nextInt(40);
        } else g = entity.clientGaze;
        entity.clientGaze = g;
        entity.clientGazeUntil = t + hold;
        return g;
    }

    private static PlayerSkin builtInSkin(String variant) {
        String path = GirlfriendSkins.texturePath(variant);
        Identifier tex = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, path);
        return new PlayerSkin(new ClientAsset.ResourceTexture(tex), null, null, PlayerModelType.SLIM, true);
    }

    @Override
    protected void scale(AvatarRenderState state, PoseStack poseStack) {
        if (state instanceof GirlfriendRenderState g && g.previewSpin != 0) poseStack.rotateDegrees(com.mojang.math.Axis.YP, -g.previewSpin);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        if (state instanceof GirlfriendRenderState g && Math.abs(g.landSquash) > 0.002f) {
            // squash on landing, stretch on a jump (around her feet, so she stays on the ground)
            float s = g.landSquash;
            poseStack.scale(1 + s * 0.5f, 1 - s, 1 + s * 0.5f);
        }
        if (state instanceof GirlfriendRenderState g) PoseApplier.applyRoot(poseStack, g.baseLayer, g.actionLayer, g.pulseLayer);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return state.skin.body().texturePath();
    }
}
