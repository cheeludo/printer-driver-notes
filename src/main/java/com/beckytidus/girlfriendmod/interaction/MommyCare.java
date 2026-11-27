package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The mommy side: patching you up, packing you a lunch for caves, and being proud of your finds. */
public final class MommyCare {
    private final GirlFriendEntity gf;
    private long firstAidReadyAt;
    private long lastLunchDay = -1;
    private final int[] lastCounts = {-1, -1, -1, -1};
    private static final Item[] PROUD = {Items.DIAMOND, Items.EMERALD, Items.ANCIENT_DEBRIS, Items.NETHERITE_INGOT};

    public MommyCare(GirlFriendEntity gf) {
        this.gf = gf;
    }

    /** Called every tick on the server. */
    public void tick() {
        if (gf.tickCount % 40 != 0 || gf.isInInteraction() || gf.isSulking()) return;
        if (!(gf.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != gf.level()) return;
        double dist = gf.distanceToSqr(owner);
        long now = gf.getWorldTime();
        if (dist < 6 * 6 && gf.getTarget() == null) firstAid(owner, now);
        if (dist < 16 * 16) packedLunch(owner, now);
        if (dist < 24 * 24) pride(owner);
    }

    private void firstAid(ServerPlayer owner, long now) {
        if (now < firstAidReadyAt || owner.getHealth() > owner.getMaxHealth() * 0.5f) return;
        firstAidReadyAt = now + 2400;
        owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 140, 1));
        gf.getNavigation().moveTo(owner, 1.1);
        gf.triggerEmote(Emotes.HUG, 40);
        gf.say(gf.pick("Oh no, baby, you're hurt! Come here, let me patch you up~ *kisses it better*",
            "Sit still! *wraps a bandage around you* There... better?",
            "What did you DO? *sighs and fixes you up* You scare me sometimes, you know that?",
            "Shh, I've got you. *gently cleans your scrapes* All better soon~"));
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY() + 1.2, owner.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
    }

    private void packedLunch(ServerPlayer owner, long now) {
        long day = now / 24000L;
        if (day == lastLunchDay || owner.getY() > 40 || gf.level().canSeeSky(owner.blockPosition())) return;
        lastLunchDay = day;
        ItemStack lunch = new ItemStack(Items.BREAD, 3);
        lunch.set(DataComponents.ITEM_NAME, Component.literal("Packed Lunch ♥"));
        gf.giveToOwner(lunch);
        // torches from her pockets, if she has any
        var pockets = gf.getStorage();
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            ItemStack s = pockets.getItem(i);
            if (s.is(Items.TORCH)) {
                gf.giveToOwner(s.split(Math.min(16, s.getCount())));
                break;
            }
        }
        gf.say(gf.pick("Wait! Before you go down there, I packed you a lunch~ Be careful, okay?",
            "Caves again? Take this. *hands you a lunch* And come back in one piece!",
            "I made you something for the mines~ Eat it, don't just carry it around!"));
    }

    private long quietUntil = -1;

    /** She just handed him something (or he took it from her pockets): don't cheer for treasure she gave him herself. */
    public void gaveHim() {
        quietUntil = gf.getWorldTime() + 1200;
    }

    private void pride(ServerPlayer owner) {
        boolean quiet = gf.getWorldTime() < quietUntil;
        for (int i = 0; i < PROUD.length; i++) {
            int n = 0;
            var inv = owner.getInventory();
            for (int k = 0; k < inv.getContainerSize(); k++) {
                ItemStack st = inv.getItem(k);
                // gifts from her carry a name ("100 Days Diamonds", "Pirate Diamond"...): those aren't his finds
                if (st.is(PROUD[i]) && !st.has(DataComponents.ITEM_NAME) && !st.has(DataComponents.CUSTOM_NAME)) n += st.getCount();
            }
            int before = lastCounts[i];
            lastCounts[i] = n;
            if (quiet || before < 0 || n <= before) continue;
            gf.triggerEmote(Emotes.CHEER, 40);
            gf.say(switch (i) {
                case 0 -> gf.pick("DIAMONDS?! Look at you! I'm so proud of you~", "*gasps* You found diamonds! That's my clever baby!");
                case 1 -> gf.pick("Ooh, emeralds! Shiny and smart, that's you~", "An emerald! You're so good at this~");
                case 2 -> gf.pick("Ancient debris?! You're incredible!", "You found the rarest stuff! I'm telling everyone~");
                default -> gf.pick("NETHERITE! *squeals* My hero!", "You made netherite?! I'm so proud I could cry~");
            });
            if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, gf.getX(), gf.getY() + 2, gf.getZ(), 10, 0.4, 0.4, 0.4, 0.0);
            if (i <= 3) com.beckytidus.girlfriendmod.phone.PhoneServer.postFromHer(gf, owner, switch (i) {
                case 0 -> "MY partner just found DIAMONDS 💎 I'm so proud 😭💕 #richlove";
                case 1 -> "Emeralds!! My clever cutie 💚";
                case 2 -> "Ancient debris?! They're basically a legend 🔥";
                default -> "NETHERITE. That's my partner. Mine. 💪♥";
            });
            return;
        }
    }
}
