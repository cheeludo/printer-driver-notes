package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.ArrayList;
import java.util.List;

/**
 * A photoshoot: she changes into a few looks and strikes poses, you take the pictures with your camera.
 * After the last look she picks her favorite and posts it.
 */
public final class Photoshoot {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Photoshoot(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    private static final String[][] LOOKS = {
        {"sundress:F4A6C8:FFFFFF:dots;hair_bow:F0569B:FFFFFF:solid", "Look one: cute and sweet~ 🌸"},
        {"crop_top:1E1E22:FFFFFF:solid;skirt:1E1E22:FFFFFF:solid;thigh_high_fishnets:1E1E22:FFFFFF:solid", "Look two: a little edgy~ 🖤"},
        {"sweetheart_corset_dress:A81E3C:FFFFFF:solid;heart_choker:F0569B:FFFFFF:solid", "Look three: date night 💋"},
        {"lace_camisole:FFFFFF:FFFFFF:solid;skirt:D8C2F5:FFFFFF:solid", "Look four: soft and dreamy~ ☁️"},
        {"athletic_tank:F0569B:FFFFFF:solid;skirt:FFFFFF:FFFFFF:solid", "Look five: sporty girlfriend~ 🎾"}};
    private static final int[] POSES = {Emotes.HAPPY, Emotes.SHY, Emotes.KISS, Emotes.LEAN, Emotes.HIDE_FACE, Emotes.SPIN, Emotes.GIGGLE, Emotes.CHEER, Emotes.WAVE};
    private static final String[] POSE_LINES = {"*hand on her hip* Like this?", "*looks over her shoulder* Get my good side~", "*blows a kiss at the camera* 💋",
        "*leans forward and winks*", "*covers her face, then peeks* Hehe~", "*twirls* Did you get it?!", "*giggles* Stop making me laugh!", "*jumps* Action shot!",
        "*waves at the camera* Hi, future us~", "*bites her lip* ...how's this one?", "*tucks her hair behind her ear*"};

    private ServerPlayer you;
    private int look = -1, shotsThisLook, poseTicks, idleTicks;
    private final List<String> captions = new ArrayList<>();
    private int[] order;
    private long lastShootDay = -10, askedDay = -1;

    public boolean active() {
        return look >= 0;
    }

    /** Start a photoshoot (asked in chat, or she suggests it when you hold the camera). */
    public String start(ServerPlayer player) {
        if (active()) return "We're already shooting, silly~ Take the picture! 📸";
        if (gf.isInInteraction()) return "One sec~";
        you = player;
        captions.clear();
        order = new int[]{0, 1, 2, 3, 4};
        for (int i = order.length - 1; i > 0; i--) {
            int j = gf.getRandom().nextInt(i + 1), t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        look = 0;
        lastShootDay = GameCalendar.day(gf.level());
        if (gf.isFollowingOwner()) gf.toggle();
        gf.getNavigation().stop();
        boolean hasCam = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(ItemRegistry.CAMERA)) hasCam = true;
        if (!hasCam) player.getInventory().add(new net.minecraft.world.item.ItemStack(ItemRegistry.CAMERA));
        wearLook();
        return gf.pick("PHOTOSHOOT!! 📸 *squeals* Okay okay, I'll change, you take the pictures~ (" + (hasCam ? "use your camera" : "here, take my camera") + ")",
            "Ooh, a photoshoot? I'm SO ready. *runs to change* Get your camera, photographer~");
    }

    private void wearLook() {
        String[] l = LOOKS[order[Math.floorMod(look, order.length)]];
        String sig = look == 4 ? FriendEntity.randomEverydayOutfit(gf.getRandom()) : l[0];
        gf.wearTemporarily(sig, 6000);
        gf.refreshClothes();
        shotsThisLook = 0;
        idleTicks = 0;
        ((ServerLevel) gf.level()).sendParticles(ParticleTypes.CLOUD, gf.getX(), gf.getY() + 1, gf.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        gf.level().playSound(null, gf.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.8f, 1.2f);
        gf.sayLater(look == 4 ? "Last look: just me, everyday me~ ♥" : l[1], 20);
        pose();
    }

    private void pose() {
        poseTicks = 0;
        if (you != null) gf.getLookControl().setLookAt(you);
        gf.triggerEmote(POSES[gf.getRandom().nextInt(POSES.length)], 200);
        gf.setExpression(gf.getRandom().nextBoolean() ? GirlFriendEntity.FACE_WINK : GirlFriendEntity.FACE_BLUSH, 120);
    }

    /** Every second. */
    public void tick() {
        if (!active()) return;
        if (you == null || !you.isAlive() || you.level() != gf.level() || you.distanceToSqr(gf) > 24 * 24 || gf.isInInteraction()) {
            stop(false);
            return;
        }
        gf.getNavigation().stop();
        gf.getLookControl().setLookAt(you);
        if (++poseTicks >= 9) pose(); // she holds a pose, then tries a new one
        if (++idleTicks >= 90) stop(true); // you wandered off: wrap it up
    }

    /** You took a picture near her. */
    public void photoTaken(String caption) {
        if (!active()) return;
        captions.add(caption);
        idleTicks = 0;
        shotsThisLook++;
        if (shotsThisLook == 1) {
            gf.say(POSE_LINES[gf.getRandom().nextInt(POSE_LINES.length)]);
            pose();
            return;
        }
        look++;
        if (look >= 5) {
            stop(true);
            return;
        }
        gf.say(gf.pick("Okay, next outfit! *runs off* Don't go anywhere~", "Ooh, I have the PERFECT next look~ one sec!", "*already pulling off her top* Turn around! ...or don't~"));
        wearLook();
    }

    private void stop(boolean finished) {
        look = -1;
        gf.wearTemporarily("", 0);
        gf.refreshClothes();
        if (!finished || captions.isEmpty() || you == null) {
            if (you != null && !captions.isEmpty()) gf.say("Photoshoot's over~ Thanks, photographer ♥");
            you = null;
            return;
        }
        gf.triggerEmote(Emotes.CHEER, 40);
        gf.say(gf.pick("*scrolls through the pictures* Oh my gosh, we're SO good at this~ I'm posting my favorite!",
            "That was so fun!! *looks at the photos* This one. This one's going on my feed ♥"));
        PhoneServer.postFromHer(gf, you, gf.pick("Photoshoot with my favorite photographer 📸💕", "He takes the best pictures of me~ ✨ #photoshoot",
            "New pics!! My boyfriend has talent 😍📸"));
        life.diary("We had a photoshoot! " + captions.size() + " pictures. I changed outfits " + Math.min(5, captions.size() / 2 + 1) + " times~");
        gf.addAffection(3);
        life.romance().love("time");
        you = null;
    }

    /** She noticed you holding the camera: maybe she wants a photoshoot (once a day). */
    public void noticeCamera(ServerPlayer owner) {
        long d = GameCalendar.day(gf.level());
        if (active() || d == askedDay || d - lastShootDay < 2 || gf.isInInteraction() || owner.distanceToSqr(gf) > 6 * 6 || gf.getRandom().nextInt(4) != 0) return;
        askedDay = d;
        gf.ask(gf.pick("Ooh, is that the camera? 📸 Photoshoot?! Please please please~", "*poses* You're holding the camera... are we doing a photoshoot?"),
            () -> gf.sayUrgent(start(owner)), () -> gf.say("Aww~ okay. Candids only then! *strikes a pose anyway*"));
    }
}
