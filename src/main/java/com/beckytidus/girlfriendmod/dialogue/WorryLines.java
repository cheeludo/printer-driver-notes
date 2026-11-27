package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.world.entity.player.Player;

/** Pouty, worried fussing when you're low on health or food. */
public final class WorryLines {
    private WorryLines() {
    }

    /** A line to say right now, or null if you're doing fine. */
    public static String check(GirlFriendEntity gf, Player owner) {
        if (owner.isCreative() || owner.isSpectator()) return null;
        float health = owner.getHealth() / owner.getMaxHealth();
        int food = owner.getFoodData().getFoodLevel();
        String you = gf.callName(owner);
        if (health <= 0.3f && food <= 6) {
            return gf.pick("Hurt AND starving?! Baby, sit down and eat something right now. *pouts*",
                "Nope. No more adventuring until you eat and heal up. I mean it!",
                "You're scaring me... food, then bandages, then hugs. In that order!",
                "*grabs your face* Look at me. Eat. Rest. Please?");
        }
        if (health <= 0.3f) {
            return gf.pick("Hey! You're hurt! Come here right now. *pouts*",
                "Babe, you're gonna die if you keep fighting like that! Rest a sec!",
                "No, no, no, you're all banged up! Stay behind me for a bit, okay?",
                "*puffs cheeks* You promised you'd be careful!",
                "If you get hurt any more I'm going to cry. Real tears. Heal up!",
                "Hearts low, " + you + "! Eat something golden or let's go home~");
        }
        if (food <= 6) {
            return gf.pick("You're going to pass out if you don't eat, baby! *pouts*",
                "I hear your tummy from here! Eat something, please~",
                "Hey! When's the last time you ate? Don't make me spoon-feed you!",
                "*holds out her hands* Snack. Now. For you, not me!",
                "Starving yourself isn't cute, silly! ...Okay you're still cute. But EAT.",
                "You're gonna faint and I'll have to carry you! Eat something, " + you + "~");
        }
        return null;
    }
}
