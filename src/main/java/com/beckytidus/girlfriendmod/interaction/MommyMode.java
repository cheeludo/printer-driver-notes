package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mommy mode, from the mommy potion: she grows to 3 blocks tall over a few seconds and looks after you for ten
 * minutes (sweet words now and then, head pats, a little healing when you're close, a snack sometimes). Another potion,
 * or the time running out, and she shrinks back. Wholesome: caring, not anything more.
 */
public final class MommyMode {
    /** Her size in mommy mode: about 3 blocks tall (she's about 1.7 normally). */
    public static final double SCALE = 1.78;
    public static final int LASTS = 12000;
    /** For tests. */
    public static int pats, heals, snacks;

    private MommyMode() {
    }

    public static boolean on(GirlFriendEntity g) {
        return g.mommy;
    }

    /** She drinks it (or a second one changes her back). Returns what to tell you. */
    public static String drink(GirlFriendEntity g, ServerPlayer p) {
        ServerLevel level = (ServerLevel) g.level();
        level.playSound(null, g.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.NEUTRAL, 1f, 1f);
        if (g.mommy) {
            stop(g, true);
            return "She's back to her usual size.";
        }
        g.mommy = true;
        g.mommyUntil = level.getGameTime() + LASTS;
        g.triggerEmote(Emotes.SPIN, 24);
        g.say(g.pick("*sips* ...oh! Oh my. Everything's so small~ Come here, sweetheart.", "*drinks it all* Mmm, strawberry... *grows* Whoa! Look at you, all tiny. Mommy's got you~",
            "*glug glug* ...hehe, I'm so tall! Come here, little one, let me look at you."));
        level.sendParticles(ParticleTypes.HEART, g.getX(), g.getY() + 2.5, g.getZ(), 12, 0.6, 0.8, 0.6, 0.02);
        level.sendParticles(ParticleTypes.WITCH, g.getX(), g.getY() + 1, g.getZ(), 30, 0.5, 1, 0.5, 0.05);
        g.life().diary("I drank a funny pink potion and grew so tall! He's so little now. I'm going to look after him.");
        return "Mommy mode for 10 minutes. Give her another potion to change her back.";
    }

    public static void stop(GirlFriendEntity g, boolean sayIt) {
        g.mommy = false;
        g.mommyUntil = 0;
        if (sayIt) g.say(g.pick("*shrinks back down* Whew! Back to normal~ ...I kind of liked being tall.", "Aww, it wore off. *pokes you* You're my size again."));
    }

    /** Every tick on the server: her size easing toward where it should be, and looking after you. */
    public static void tick(GirlFriendEntity g) {
        if (!(g.level() instanceof ServerLevel level)) return;
        var attr = g.getAttribute(Attributes.SCALE);
        if (attr != null) {
            double want = g.mommy ? SCALE : 1.0, now = attr.getBaseValue();
            if (Math.abs(want - now) > 0.002) attr.setBaseValue(now + (want - now) * 0.06);
            else if (now != want) attr.setBaseValue(want);
        }
        if (!g.mommy) return;
        long t = level.getGameTime();
        if (t > g.mommyUntil) {
            stop(g, true);
            return;
        }
        if (!(g.getOwner() instanceof ServerPlayer you) || you.level() != level || g.isInInteraction()) return;
        double d = g.distanceTo(you);
        // now and then: something sweet, and a head pat when you're close
        if (t % 700 == 123 && d < 10) {
            g.say(g.pick("Come here, sweetheart. Mommy's got you~", "Did you eat today? You have to look after yourself, okay?", "*pats your head* Such a good job today.",
                "Stay close to me, little one. It's a big world out there.", "Drink some water, okay? I worry about you.", "*scoops you into a big hug* There we go. All better.",
                "You look tired. Rest a bit, I'll keep watch.", "Mommy's so proud of you~", "Who's my good boy? You are~"));
            if (d < 4) {
                g.triggerEmote(Emotes.HEADPAT, 40);
                pats++;
            }
        }
        // close by: she keeps you healthy
        if (t % 200 == 7 && d < 5 && you.getHealth() < you.getMaxHealth()) {
            you.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, true));
            level.sendParticles(ParticleTypes.HEART, you.getX(), you.getY() + 2, you.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
            heals++;
        }
        // and a snack every couple of minutes
        if (t % 2400 == 1200 && d < 6) {
            ItemStack snack = new ItemStack(g.getRandom().nextBoolean() ? Items.COOKIE : Items.SWEET_BERRIES, 2);
            if (!you.getInventory().add(snack)) you.drop(snack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            g.say(g.pick("Here, I packed you a snack~", "Open up! ...okay, okay, you can hold it yourself.", "Snack time, sweetheart."));
            snacks++;
        }
    }

    /** Is a player small next to her right now (for anything that wants to know). */
    public static boolean tall(GirlFriendEntity g, Player p) {
        return g.mommy;
    }
}
