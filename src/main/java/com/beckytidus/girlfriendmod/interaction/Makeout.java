package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.entity.RelationshipTier;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Making out, wherever you are: standing (anywhere: the beach, the street, in the rain, in the water) it's the
 * arms-round-the-neck scene; sitting side by side in a car (or anything with two seats) you both lean over the seats.
 * On the couch it's a choice in the cuddle. Kissing only.
 */
public final class Makeout {
    private Makeout() {
    }

    /** Which one fits where you are, or why not (null if it started). */
    public static String start(GirlFriendEntity gf, ServerPlayer you) {
        String why = begin(gf, you);
        if (why != null) you.sendSystemMessage(GirlfriendText.info(why), true);
        return why;
    }

    private static String begin(GirlFriendEntity gf, ServerPlayer you) {
        if (!gf.isOwnedBy(you)) return gf.getDisplayNameForChat() + " only does that with her person.";
        if (!gf.getRelationshipTier().atLeast(RelationshipTier.DATING)) {
            gf.say(gf.pick("W-wait! *blushes* Let's go on a few more dates first~", "*hides her face* Slow down, mister~ Ask me out properly first!"));
            return "You two need to be dating first.";
        }
        if (gf.isInInteraction()) {
            // already in a scene: the couch cuddle has its own make-out choice
            return gf.getInteractionId().equals("couch_cuddle") ? "Pick \"Make out\" in the couch menu~" : "Finish what you're doing together first~";
        }
        Entity seat = you.getVehicle();
        if (seat != null) {
            if (gf.getVehicle() != seat) {
                gf.say(gf.pick("Scoot over, I'm getting in~", "*taps on the window* Let me in first!"));
                return "She needs to be sitting with you.";
            }
            if (seat.getDeltaMovement().horizontalDistance() > 0.06) {
                gf.say(gf.pick("Eyes on the road!! Pull over first~ 😳", "*laughs* Not while you're driving! Stop the car first~"));
                return "Stop first.";
            }
            // which side of you she's sitting on
            double rad = Math.toRadians(you.getYRot());
            double rx = -Math.cos(rad), rz = -Math.sin(rad);
            boolean right = (gf.getX() - you.getX()) * rx + (gf.getZ() - you.getZ()) * rz >= 0;
            var def = GirlfriendContent.interaction(right ? "makeout_seated_r" : "makeout_seated_l");
            if (def == null) return "Missing scene.";
            return gf.startInteraction(you, def, true);
        }
        if (gf.distanceToSqr(you) > 8 * 8) {
            gf.say(gf.pick("Come here first~", "*holds her arms out* Then come HERE~"));
            return "Get closer to her first.";
        }
        if (gf.isPassenger()) gf.stopRiding(); // (she hops out to you)
        var def = GirlfriendContent.interaction("makeout");
        if (def == null) return "Missing scene.";
        return gf.startInteraction(you, def, true);
    }
}
