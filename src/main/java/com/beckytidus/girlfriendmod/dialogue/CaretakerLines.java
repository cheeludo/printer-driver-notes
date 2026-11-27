package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.world.entity.player.Player;

/** Lines for her doting caretaker ("mommy") personality, unlocked at a deep bond (see config). */
public final class CaretakerLines {
    private CaretakerLines() {
    }

    public static String idle(GirlFriendEntity gf, Player owner) {
        String you = gf.callName(owner);
        return gf.pick(
            "Did you drink any water today, baby? Go on, I'll wait.",
            "Come here, your hair's all messy. *fixes it* There. Perfect.",
            "You worked so hard today. I'm so proud of you, sweetheart.",
            "Who's my favorite person in the whole world? You are~",
            "Remember to take breaks, okay? Mommy's orders.",
            "I packed extra snacks in case you get hungry. Just say the word.",
            "Let me look at you... no scratches? Good. Keep it that way.",
            "You don't have to be strong all the time. I've got you.",
            "If anything scares you, you hide behind me. Got it, honey?",
            "Have I told you today how good you are? Because you are.",
            "Stay close to me, sweetheart. I like knowing where you are~",
            "*brushes dirt off your shoulder* Look at you, my little adventurer.",
            "Every time you come back to me safe, my whole heart relaxes.",
            "I'm making you a proper dinner tonight. No arguments, " + you + ".",
            "Let mommy take care of you for a bit, okay? You deserve it."
        );
    }

    public static String bedtime(GirlFriendEntity gf) {
        return gf.pick(
            "Bedtime, sweetheart. *tucks the blanket around you* Sweet dreams~",
            "Close your eyes, baby. I'll keep watch. Nothing's getting near you.",
            "*kisses your forehead* Sleep tight. I'll be right here when you wake up.",
            "You did so well today. Rest now, honey. Mommy's proud of you.",
            "Snuggle in~ I'll hum you something soft until you fall asleep."
        );
    }

    /** Softer, doting version of her worrying when you're low on health or food. */
    public static String worry(GirlFriendEntity gf, Player owner) {
        if (owner.isCreative() || owner.isSpectator()) return null;
        float health = owner.getHealth() / owner.getMaxHealth();
        int food = owner.getFoodData().getFoodLevel();
        if (health <= 0.3f && food <= 6) {
            return gf.pick("Oh, baby, look at you... hurt and hungry. Sit. Eat. Mommy's taking care of this.",
                "That's it, no more adventuring today. Food, rest, cuddles. In that order, sweetheart.");
        }
        if (health <= 0.3f) {
            return gf.pick("Come here, baby, let me look at you. Oh, you're all banged up...",
                "Sweetheart, you're scaring me. Stay behind me until you're healed, okay?",
                "Shh, shh, I've got you. Eat something golden and rest for mommy, please?",
                "No more fighting, honey. Let me handle the next one.");
        }
        if (food <= 6) {
            return gf.pick("You're going to pass out if you don't eat, baby. Here, I packed you something.",
                "Tummy's empty again? Come here, sweetheart, eat this for me.",
                "Honey, when did you last eat? Mommy brought snacks~",
                "Eat up, baby. You can't take care of anything on an empty stomach.");
        }
        return null;
    }
}
