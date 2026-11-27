package com.beckytidus.girlfriendmod.client.anim;

import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.ClientInteractions;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.entity.Avatar;

import java.util.HashMap;
import java.util.Map;

/** Client: plays the player's half of an interaction on their model. */
@Environment(EnvType.CLIENT)
public final class PlayerAnimTracker {
    private static final class Tracker {
        final AnimChannel channel = new AnimChannel();
        final AnimChannel.Layer layer = new AnimChannel.Layer();
        final AnimChannel pulseChannel = new AnimChannel();
        final AnimChannel.Layer pulseLayer = new AnimChannel.Layer();
    }

    private static final Map<Integer, Tracker> TRACKERS = new HashMap<>();

    private PlayerAnimTracker() {
    }

    /** Called while extracting a player's render state: fills in their animation layer and interaction stage. */
    public static void update(Avatar avatar, float partialTick, PlayerAnimHolder holder) {
        InteractionDef.Stage[] stageOut = new InteractionDef.Stage[1];
        int[] pulseOut = {Integer.MIN_VALUE};
        holder.girlfriendMod$setLayer(compute(avatar, partialTick, stageOut, pulseOut));
        holder.girlfriendMod$setStage(stageOut[0]);
        holder.girlfriendMod$setPulseLayer(pulse(avatar, partialTick, stageOut[0], pulseOut[0]));
    }

    /** The love-meter layer: held while Shift is held. pulse = 1 when held, 0 when not, MIN_VALUE when not in an interaction. */
    private static AnimChannel.Layer pulse(Avatar avatar, float partialTick, InteractionDef.Stage stage, int pulse) {
        Tracker t = TRACKERS.get(avatar.getId());
        if (t == null) return null;
        boolean held = stage != null && stage.loveMeter && stage.loveAnimationPlayer != null && pulse == 1;
        float now = avatar.tickCount + partialTick;
        t.pulseChannel.update(held ? stage.loveAnimationPlayer : null, 0, now);
        t.pulseChannel.sample(now, t.pulseLayer);
        return t.pulseLayer.isActive() ? t.pulseLayer : null;
    }

    private static AnimChannel.Layer compute(Avatar avatar, float partialTick, InteractionDef.Stage[] stageOut, int[] pulseOut) {
        int id = avatar.getId();
        String wanted = null;
        int key = 0;
        boolean lockYaw = false;
        float yaw = 0;
        int gfId = ClientInteractions.girlfriendFor(id);
        if (gfId >= 0) {
            if (avatar.level().getEntity(gfId) instanceof GirlFriendEntity gf && gf.isInInteraction() && gf.getInteractionPartner() == id) {
                InteractionDef def = GirlfriendContent.interaction(gf.getInteractionId());
                InteractionDef.Stage stage = def == null ? null : def.stage(gf.getInteractionStage());
                if (stage != null) wanted = stage.playerAnimation;
                stageOut[0] = stage;
                pulseOut[0] = gf.isLoveHeld() ? 1 : 0;
                key = gf.getInteractionSeq();
                lockYaw = def == null || def.movePlayer;
                yaw = gf.getInteractionPlayerYaw();
            } else {
                ClientInteractions.forget(id);
            }
        }
        if (wanted == null) {
            // in the car: hands on the wheel (and turning it), or riding along
            wanted = com.beckytidus.girlfriendmod.client.car.CarClient.seatAnimation(avatar, false);
            if (wanted != null) key = -9100 - wanted.length();
        }
        if (wanted == null) {
            // not in a scene: holding her hand, or carrying her
            for (GirlFriendEntity g : avatar.level().getEntitiesOfClass(GirlFriendEntity.class, avatar.getBoundingBox().inflate(4))) {
                if (g.getClosenessPartner() == id && g.getCloseness() != com.beckytidus.girlfriendmod.interaction.Closeness.NONE) {
                    wanted = com.beckytidus.girlfriendmod.interaction.Closeness.animPlayer(g.getCloseness());
                    key = -8800 - g.getCloseness();
                    break;
                }
            }
        }
        Tracker t = TRACKERS.get(id);
        if (t == null) {
            if (wanted == null && !lockYaw) return null;
            t = new Tracker();
            TRACKERS.put(id, t);
        }
        if (lockYaw) {
            // face her for the whole interaction
            avatar.yBodyRot = yaw;
            avatar.yBodyRotO = yaw;
        }
        float now = avatar.tickCount + partialTick;
        t.channel.update(wanted, key, now);
        t.channel.sample(now, t.layer);
        if (wanted == null && t.channel.isIdle()) {
            TRACKERS.remove(id);
            return null;
        }
        return t.layer.isActive() ? t.layer : null;
    }

    public static void clear() {
        TRACKERS.clear();
    }
}
