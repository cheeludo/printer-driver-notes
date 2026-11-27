package com.beckytidus.girlfriendmod.client.interaction;

import com.beckytidus.girlfriendmod.client.anim.PlayerAnimTracker;
import com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.ClientInteractions;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.player.Player;

/** Client tick: camera, movement lock and the choice popup while you're in an interaction. */
@Environment(EnvType.CLIENT)
public final class InteractionClient {
    private static int activeGirlfriend = -1;
    private static CameraType savedCamera;
    private static int lastChoiceSeq = Integer.MIN_VALUE;
    private static int loveSeq = Integer.MIN_VALUE;

    /** The girlfriend you're in an interaction with right now, or null. */
    public static GirlFriendEntity current(Minecraft mc) {
        Player player = mc.player;
        if (player == null || mc.level == null) return null;
        int id = ClientInteractions.girlfriendFor(player.getId());
        if (id >= 0 && mc.level.getEntity(id) instanceof GirlFriendEntity g && g.isInInteraction() && g.getInteractionPartner() == player.getId()) return g;
        return null;
    }

    /** The current stage, if it has a love meter. */
    public static InteractionDef.Stage loveStage(GirlFriendEntity gf) {
        if (gf == null) return null;
        InteractionDef def = GirlfriendContent.interaction(gf.getInteractionId());
        InteractionDef.Stage stage = def == null ? null : def.stage(gf.getInteractionStage());
        return stage != null && stage.loveMeter ? stage : null;
    }

    private static boolean lastHeld;
    private static int holdPing;

    /** Is the sneak key physically held down right now (even while we keep it from crouching)? */
    private static boolean shiftHeld(Minecraft mc) {
        try {
            com.mojang.blaze3d.platform.InputConstants.Key key = com.mojang.blaze3d.platform.InputConstants.getKey(mc.options.keyShift.saveString());
            return key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD && com.mojang.blaze3d.platform.InputConstants.isKeyDown(key.getValue());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Start of every client tick: in a love-meter stage, holding Shift holds her close (instead of crouching); Space lets go. */
    public static void startTick(Minecraft mc) {
        GirlFriendEntity gf = current(mc);
        InteractionDef.Stage stage = loveStage(gf);
        if (stage == null) {
            loveSeq = Integer.MIN_VALUE;
            lastHeld = false;
            return;
        }
        boolean fresh = loveSeq != gf.getInteractionSeq();
        loveSeq = gf.getInteractionSeq();
        boolean letGo = false;
        while (mc.options.keyShift.consumeClick()) {
            // presses are handled through the held state below
        }
        while (mc.options.keyJump.consumeClick()) letGo = true;
        mc.options.keyShift.setDown(false);
        mc.options.keyJump.setDown(false);
        boolean screenOk = mc.gui.screen() == null || mc.gui.screen() instanceof InteractionChoiceScreen;
        boolean held = screenOk && shiftHeld(mc);
        if (fresh) {
            lastHeld = false;
            if (!held) return;
        }
        if (letGo && mc.gui.screen() == null) {
            ClientPlayNetworking.send(new GirlfriendActionPayload(gf.getId(), "interaction_stop", ""));
            return;
        }
        if (held != lastHeld || (held && ++holdPing % 10 == 0)) {
            ClientPlayNetworking.send(new GirlfriendActionPayload(gf.getId(), "love", held ? "1" : "0"));
            if (held && !lastHeld) LoveMeterHud.bump();
        }
        lastHeld = held;
    }

    private static int stareTicks;
    private static int stareCooldown;

    public static void tick(Minecraft mc) {
        Player player = mc.player;
        if (player != null && mc.gui.screen() == null) {
            if (stareCooldown > 0) stareCooldown--;
            if (mc.crosshairPickEntity instanceof GirlFriendEntity g && g.isOwnedBy(player) && !g.isInInteraction() && g.distanceToSqr(player) < 5 * 5) {
                if (++stareTicks >= 100 && stareCooldown == 0) {
                    stareCooldown = 2400;
                    stareTicks = 0;
                    ClientPlayNetworking.send(new GirlfriendActionPayload(g.getId(), "stare", ""));
                }
            } else {
                stareTicks = 0;
            }
        }
        if (player == null || mc.level == null) {
            activeGirlfriend = -1;
            savedCamera = null;
            ClientInteractions.clear();
            PlayerAnimTracker.clear();
            return;
        }
        GirlFriendEntity gf = null;
        int id = ClientInteractions.girlfriendFor(player.getId());
        if (id >= 0 && mc.level.getEntity(id) instanceof GirlFriendEntity g && g.isInInteraction() && g.getInteractionPartner() == player.getId()) gf = g;

        if (gf == null) {
            if (activeGirlfriend != -1) end(mc);
            return;
        }
        InteractionDef def = GirlfriendContent.interaction(gf.getInteractionId());
        if (def == null) return;
        if (activeGirlfriend != gf.getId()) {
            activeGirlfriend = gf.getId();
            savedCamera = mc.options.getCameraType();
            CameraType wanted = switch (def.camera) {
                case "third_person_front", "front" -> CameraType.THIRD_PERSON_FRONT;
                case "third_person_back", "back", "third_person" -> CameraType.THIRD_PERSON_BACK;
                case "first_person", "first" -> CameraType.FIRST_PERSON;
                default -> null;
            };
            if (wanted != null) mc.options.setCameraType(wanted);
        }
        if (def.lockMovement && def.movePlayer) {
            for (KeyMapping key : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump, mc.options.keySprint}) {
                key.setDown(false);
            }
        }
        InteractionDef.Stage stage = def.stage(gf.getInteractionStage());
        if (stage != null && !stage.choices.isEmpty() && lastChoiceSeq != gf.getInteractionSeq() && mc.gui.screen() == null) {
            lastChoiceSeq = gf.getInteractionSeq();
            mc.gui.setScreen(new InteractionChoiceScreen(gf, def, stage));
        }
    }

    private static void end(Minecraft mc) {
        activeGirlfriend = -1;
        if (savedCamera != null) mc.options.setCameraType(savedCamera);
        savedCamera = null;
        if (mc.gui.screen() instanceof InteractionChoiceScreen) mc.gui.setScreen(null);
    }
}
