package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Hand her a drink from the bar: she sips it with you, and if you've got one too, you clink glasses first. */
public final class Drinks {
    /** For tests. */
    public static int shared, clinks;

    private Drinks() {
    }

    public static void share(GirlFriendEntity gf, ServerPlayer player, ItemStack stack) {
        if (gf.isInInteraction()) return;
        String name = stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        boolean pair = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (ItemRegistry.DRINKS.contains(player.getInventory().getItem(i).getItem())) pair = true;
        gf.getLookControl().setLookAt(player);
        ServerLevel level = (ServerLevel) gf.level();
        double hx = (gf.getX() + player.getX()) / 2, hz = (gf.getZ() + player.getZ()) / 2, hy = gf.getY() + 1.4;
        if (pair) {
            clinks++;
            gf.triggerEmote(Emotes.byName("heart_hands") > 0 ? Emotes.byName("heart_hands") : Emotes.WAVE, 24);
            gf.say(gf.pick("Cheers! To us~", "*clink* To us.", "Cheers, handsome.", "To many more nights like this~"));
            level.playSound(null, gf.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.9f, 1.8f);
            level.sendParticles(ParticleTypes.HEART, hx, hy, hz, 3, 0.2, 0.15, 0.2, 0.01);
            com.beckytidus.girlfriendmod.util.Later.run(26, () -> sip(gf, name));
        } else {
            gf.say(gf.pick("Ooh, " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(name) + "! For me? Thank you~", "You remembered I love these~", "*takes it with both hands* Thank you, love."));
            sip(gf, name);
        }
        shared++;
        gf.addAffection(2);
        if (shared == 1 || gf.getRandom().nextInt(6) == 0)
            gf.life().diary("We had drinks together. " + (pair ? "We clinked glasses and he looked at me the whole time." : "He brought me " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(name) + " without me even asking."));
    }

    private static void sip(GirlFriendEntity gf, String name) {
        if (!gf.isAlive()) return;
        gf.triggerEmote(Emotes.SIP, 80);
        gf.level().playSound(null, gf.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.NEUTRAL, 0.6f, 1.2f);
        com.beckytidus.girlfriendmod.util.Later.run(90, () -> {
            if (gf.isAlive()) gf.say(gf.pick("Mmm, so good.", "That's perfect.", "Okay, that's my new favorite.", "Best " + name + " in the city~"));
        });
    }
}
