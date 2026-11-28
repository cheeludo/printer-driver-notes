package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sweet everyday things: a real good-morning text when you log in, comfort when you're sad, a bedtime story, popcorn
 * for movie night, a picnic basket, a blanket fort on rainy days, sticky notes around the house, ice skating in winter,
 * and your couple's bucket list (a book she keeps, ticking off dates as you do them).
 */
public final class Sweet {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Sweet(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    // ================================================================ save / load ("sw.")

    private String lastRealDay = "";
    private long picnicDay = -10, fortDay = -10, noteDay = -10, skateDay = -10, storyDay = -10;
    private long comfortUntil = -1, comfortAskAt = -1;
    private final java.util.Set<String> done = new java.util.LinkedHashSet<>();

    public String save() {
        return "sw.arc=" + arcadeYou + "," + arcadeHer + "\nsw.rom=" + breakfastDay + "," + letterDay + "," + rainDanceDay + "," + (gaveJar ? 1 : 0) + "," + lanternDay + "," + (gaveRing ? 1 : 0) + "\nsw.song=" + ourSong.replace("\n", " ") + "\nsw.kiss=" + lastKissDay + "," + kissStreak + "\nsw.real=" + lastRealDay + "\nsw.days=" + picnicDay + "," + fortDay + "," + noteDay + "," + skateDay + "," + storyDay
            + "\nsw.done=" + String.join(",", done) + "\n";
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("sw.")) return false;
        try {
            switch (k) {
                case "sw.real" -> lastRealDay = v;
                case "sw.song" -> ourSong = v;
                case "sw.kiss" -> {
                    String[] p = v.split(",");
                    lastKissDay = Long.parseLong(p[0]);
                    kissStreak = Integer.parseInt(p[1]);
                }
                case "sw.rom" -> {
                    String[] p = v.split(",");
                    breakfastDay = Long.parseLong(p[0]);
                    letterDay = Long.parseLong(p[1]);
                    rainDanceDay = Long.parseLong(p[2]);
                    gaveJar = p[3].equals("1");
                    if (p.length > 5) {
                        lanternDay = Long.parseLong(p[4]);
                        gaveRing = p[5].equals("1");
                    }
                }
                case "sw.arc" -> {
                    String[] p = v.split(",");
                    arcadeYou = Integer.parseInt(p[0]);
                    arcadeHer = Integer.parseInt(p[1]);
                }
                case "sw.days" -> {
                    String[] p = v.split(",");
                    picnicDay = Long.parseLong(p[0]);
                    fortDay = Long.parseLong(p[1]);
                    noteDay = Long.parseLong(p[2]);
                    skateDay = Long.parseLong(p[3]);
                    storyDay = Long.parseLong(p[4]);
                }
                case "sw.done" -> {
                    done.clear();
                    for (String s : v.split(",")) if (!s.isBlank()) done.add(s);
                }
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    private long today() {
        return com.beckytidus.girlfriendmod.util.GameCalendar.day(gf.level());
    }

    private String pet() {
        return life.petName();
    }

    private void ask(ServerPlayer owner, String q, Runnable yes, Runnable no) {
        gf.asks().ask(owner, q, yes, no);
    }

    private boolean free(ServerPlayer owner, double dist) {
        return dist < 10 * 10 && !gf.isInInteraction() && !life.isUpset() && !gf.isSleeping() && !owner.isSleeping() && !gf.asks().busy();
    }

    // ================================================================ every second

    private boolean helloChecked;

    private net.minecraft.world.phys.Vec3 lastOwnerPos;
    private int stillSeconds;
    private long lastLean;

    /** You've been standing still a while (reading, building, AFK): she comes over and leans on you. */
    private void idleLean(ServerLevel level, ServerPlayer owner, double dist) {
        boolean still = lastOwnerPos != null && lastOwnerPos.distanceToSqr(owner.position()) < 0.01;
        lastOwnerPos = owner.position();
        stillSeconds = still ? stillSeconds + 1 : 0;
        if (stillSeconds < 40 || level.getGameTime() - lastLean < 20 * 60 * 6 || !free(owner, dist) || dist > 12 * 12) return;
        lastLean = level.getGameTime();
        gf.getNavigation().moveTo(owner, 0.9);
        com.beckytidus.girlfriendmod.util.Later.run(60, () -> {
            if (!gf.isAlive() || gf.distanceToSqr(owner) > 3 * 3) return;
            gf.getLookControl().setLookAt(owner);
            gf.triggerEmote(Emotes.LEAN, 80);
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
            gf.say(gf.pick("*leans her head on your shoulder* ...don't mind me~", "*wraps her arms around your arm* I'm just gonna stay here.",
                "*rests her chin on your shoulder* Whatcha doing? ...mind if I watch?", "*quietly holds your hand while you work*"));
        });
    }

    void tick(ServerLevel level, ServerPlayer owner, double dist) {
        hideTick(level, owner);
        idleLean(level, owner, dist);
        if (!helloChecked) {
            helloChecked = true;
            realHello(owner);
        }
        if (!gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) return;
        long t = level.getOverworldClockTime() % 24000, d = today();
        // she checks on you after you said you were sad
        if (comfortAskAt > 0 && level.getGameTime() >= comfortAskAt) {
            comfortAskAt = -1;
            if (dist < 16 * 16) ask(owner, gf.pick("Hey... *takes your hand* are you feeling any better now, " + pet() + "? 🥺", "*peeks at you* How's your heart doing? Better?"),
                () -> gf.say(gf.pick("Good~ *squeezes you* I'm so glad. I'm always here, okay?", "Yay... *kisses your cheek* That's all I wanted.")),
                () -> {
                    gf.say(gf.pick("Okay... then I'm not letting go yet. *holds you tight* We'll get through it together.", "That's okay. *wraps you up* Take all the time you need. I'm right here."));
                    life.affectionAuto(owner, "hug");
                });
        }
        if (level.getGameTime() < comfortUntil && dist > 3 * 3 && dist < 20 * 20 && gf.tickCount % 40 == 0) gf.getNavigation().moveTo(owner, 1.1);
        if (gf.getRandom().nextInt(6) != 0) return;
        romanticTick(level, owner, dist);
        surpriseTick(level, owner, dist);
        boolean outside = level.canSeeSky(owner.blockPosition());
        // picnic at midday in nice weather
        if (t > 5000 && t < 8000 && outside && !level.isRaining() && d - picnicDay >= 4 && free(owner, dist) && gf.getRandom().nextInt(20) == 0) {
            picnicDay = d;
            ask(owner, gf.pick("I packed us a picnic basket~ 🧺 Picnic with me? Pleeease?", "*holds up a basket* Sandwiches, cookies, and me. Picnic? 🥪💕"),
                () -> picnic(owner), () -> gf.say(gf.pick("Aww... okay, I'll save it for later~", "*pouts and hugs the basket* Fine. More cookies for me.")));
            return;
        }
        // a blanket fort when it rains and you're home
        if (level.isRaining() && !outside && d - fortDay >= 3 && free(owner, dist) && gf.getRandom().nextInt(12) == 0) {
            fortDay = d;
            ask(owner, gf.pick("It's raining~ ☔ Let's build a blanket fort! Pleeeease?", "*drags every blanket in the house over* Blanket fort. Now. Don't argue~"),
                () -> blanketFort(level, owner), () -> gf.say("Okay... I'll build a tiny one just for me then. Hmph~"));
            return;
        }
        // ice skating when it's cold and there's ice nearby
        if (d - skateDay >= 3 && free(owner, dist) && gf.getRandom().nextInt(10) == 0 && nearIce(level, owner.blockPosition()) != null) {
            skateDay = d;
            ask(owner, gf.pick("Ooh, the ice is frozen! ⛸️ Skate with me? Hold my hand so I don't fall~", "Ice skating date?! *bounces* I'll probably fall. You'll catch me, right?"),
                () -> life.affection(owner, "ice_skating"), () -> gf.say("Aww... okay. I'll just slide around in my socks then~"));
            return;
        }
        // sticky notes around the house, now and then
        if (d - noteDay >= 2 && !outside && dist < 24 * 24 && gf.getRandom().nextInt(30) == 0) {
            if (stickyNote(level)) noteDay = d;
        }
    }

    /** You turned on the car radio: she sings along (and dances in her seat). */
    public void radio(ServerPlayer owner, String song) {
        if (song.isBlank() || gf.getRandom().nextInt(3) == 0 && !song.equals(lastRadio)) return;
        lastRadio = song;
        gf.say(gf.pick("*turns it up* \"" + song + "\"!! I LOVE this one~ 🎶", "*sings along way too loud* 🎤💕", "*dances in her seat* Road trip playlist~",
            "*holds your hand on the gear stick and hums* ♪"));
        gf.triggerEmote(Emotes.DANCE, 40);
        check(owner, "road_trip");
    }

    private String lastRadio = "";

    /** The printed photo strip you get to keep (the picture itself goes to your phone). */
    public ItemStack photoStrip() {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Photo Strip ♥"));
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("You and " + gf.getDisplayNameForChat() + ", four poses").withColor(0xFFC2DE),
            Component.literal(com.beckytidus.girlfriendmod.util.GameCalendar.format(today())).withColor(0xB9A9C0))));
        return s;
    }

    /** In the hot tub (or hot spring) while the hi-fi plays: every so often she melts into you. */
    public void hotTubMusic(ServerPlayer owner, String song) {
        check(owner, "hot_tub_music");
        gf.say(gf.pick("*sinks into the bubbles with you* Mmm... our song~ 🎶", "*rests her head on your shoulder and hums along to " + song + "*",
            "Warm water, music, you... I'm never getting out. 💕", "*splashes you a tiny bit* Dance with me in here~"));
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 1.4, gf.getZ(), 3, 0.3, 0.2, 0.3, 0);
        gf.setMoodLevel(gf.getMoodLevel() + 3);
    }

    // ================================================================ the arcade: Heart Catcher high scores

    private int arcadeYou, arcadeHer;

    /** You finished a game of Heart Catcher: she cheers, then takes her turn and tries to beat you. */
    public void arcade(ServerPlayer owner, int score) {
        score = Math.max(0, Math.min(999, score));
        boolean best = score > arcadeYou;
        if (best) arcadeYou = score;
        check(owner, "arcade");
        gf.say(best ? gf.pick("NEW HIGH SCORE! " + score + "!! *claps* Okay okay, my turn~", score + "?! Show-off~ *cracks her knuckles* Move over.")
            : gf.pick(score + " points! Not bad~ My turn!", "Aww, " + score + ". Let me show you how it's done~"));
        int target = Math.max(arcadeYou, arcadeHer);
        int hers = Math.max(3, target - 6 + gf.getRandom().nextInt(14)); // sometimes she wins, sometimes not
        final int you = score;
        com.beckytidus.girlfriendmod.util.Later.run(80, () -> {
            if (!gf.isAlive()) return;
            gf.triggerEmote(hers > you ? Emotes.CHEER : Emotes.POUT, 40);
            if (hers > arcadeHer) arcadeHer = hers;
            gf.say(hers > you ? gf.pick("*slams the button* " + hers + "!!! I WIN! 🏆 Loser buys milkshakes~", hers + "! Beat you~ *sticks her tongue out*")
                : gf.pick("*slumps* Only " + hers + "... you win. Kiss for the champion? 💕", hers + "... rigged machine! Rematch. Now."));
        });
    }

    public int[] arcadeBests() {
        return new int[]{arcadeYou, arcadeHer};
    }

    // ================================================================ breakfast in bed, the jar of reasons, love letters, dancing in the rain

    private long breakfastDay = -10, letterDay = -10, rainDanceDay = -10;
    private boolean gaveJar;

    /** Some mornings (every few days) she brings you breakfast in bed. */
    public boolean breakfastInBed(ServerPlayer owner) {
        long d = today();
        if (d - breakfastDay < 3 || gf.distanceToSqr(owner) > 12 * 12) return false;
        breakfastDay = d;
        com.beckytidus.girlfriendmod.util.Later.run(120, () -> {
            if (!gf.isAlive()) return;
            gf.giveToOwner(named(Items.COOKIE, 4, "Heart Pancakes ♥"));
            gf.giveToOwner(named(Items.SWEET_BERRIES, 6, "Strawberries"));
            gf.giveToOwner(named(Items.HONEY_BOTTLE, 1, "Orange Juice"));
            gf.say(gf.pick("*tiptoes in with a tray* Breakfast in bed~ ☀️ Heart pancakes for my heart!", "Surprise!! *sets a tray on your lap* I made everything. Even the juice. Kind of.",
                "*sits on the edge of the bed* Open wide~ *feeds you a strawberry* 🍓"));
            life.diary("I made him breakfast in bed. He looked so cute and sleepy.");
            check(owner, "breakfast");
        });
        return true;
    }

    private static final String[] REASONS = {"the way you say my name", "how you always come back to me", "your laugh. I'd do anything to hear it", "how safe I feel when you hold me",
        "you build me the prettiest things", "you notice the little things", "you never let me walk home alone", "your sleepy voice in the morning",
        "how you look at me when you think I'm not looking", "you make every day feel like an adventure", "you're kind, even when nobody's watching",
        "you hold my hand like you're scared to lose it", "you let me steal your hoodie", "you're my favorite place to be", "you dance with me even when you're tired",
        "the way you say goodnight", "you make me braver", "you're silly with me", "you protect me from creepers (my hero)", "you listen. Really listen.",
        "every star I've wished on led to you", "you're patient with me", "you make me feel beautiful", "your hugs fix everything", "you share your cookies",
        "you remember my favorite things", "your heartbeat", "you're you. That's the whole reason, really."};

    /** The Jar of Reasons: one reason she loves you per day. */
    public String reasonOfTheDay() {
        long d = today();
        return REASONS[(int) Math.floorMod(d * 7 + gf.getUUID().hashCode(), REASONS.length)];
    }

    public ItemStack reasonsJar() {
        ItemStack jar = new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.REASONS_JAR);
        jar.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Reasons " + gf.getDisplayNameForChat() + " loves you.").withColor(0xFFC2DE),
            Component.literal("Right-click: today's reason").withColor(0xB9A9C0))));
        return jar;
    }

    /** A love letter she wrote you (a little different every time). */
    public ItemStack loveLetter() {
        String pet = pet();
        String[] opens = {"My dearest " + pet + ",", "Hi " + pet + "~", "To my favorite person,", "Dear " + pet + " (yes, you),"};
        String[] middles = {"I was thinking about you again. Okay, I'm always thinking about you. Today it was " + reasonOfTheDay() + ".",
            "Do you remember our first kiss? I do. I replay it when I can't sleep.", "Some days I can't believe you're mine. Then you smile at me and I believe it.",
            "If I could keep one moment forever, it would be any moment with you in it.", "I hope you know how loved you are. Like, SO loved. Too much loved. Infinity loved."};
        String[] closes = {"Forever yours,", "All my love (all of it),", "Kisses,", "Your girl,"};
        var r = gf.getRandom();
        String page1 = opens[r.nextInt(opens.length)] + "\n\n" + middles[r.nextInt(middles.length)];
        String page2 = middles[r.nextInt(middles.length)] + "\n\n" + closes[r.nextInt(closes.length)] + "\n" + gf.getDisplayNameForChat() + " ♥";
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("A Love Letter ♥"), gf.getDisplayNameForChat(), 0,
            List.of(Filterable.passThrough(Component.literal(page1)), Filterable.passThrough(Component.literal(page2))), true));
        return book;
    }

    /** Evening surprises: a love letter every few days, the jar of reasons once, dancing in the rain. */
    private void romanticTick(ServerLevel level, ServerPlayer owner, double dist) {
        long t = level.getOverworldClockTime() % 24000, d = today();
        if (!gaveJar && gf.getRelationshipTier().atLeast(RelationshipTier.DATING) && dist < 6 * 6 && free(owner, dist) && gf.getRandom().nextInt(40) == 0) {
            gaveJar = true;
            gf.giveToOwner(reasonsJar());
            gf.say(gf.pick("*hands you a little jar full of folded notes* Every one is a reason I love you. One a day, okay? No cheating~ 💕",
                "I made you something... *shy* a jar of reasons. Open one every day."));
            return;
        }
        if (t > 12000 && t < 14000 && d - letterDay >= 4 && dist < 8 * 8 && free(owner, dist) && gf.getRandom().nextInt(30) == 0) {
            letterDay = d;
            gf.giveToOwner(loveLetter());
            gf.say(gf.pick("*slips an envelope into your pocket* Don't read it in front of me!! ...okay, read it. 💌", "I wrote you something~ *hides her face*"));
            check(owner, "love_letter");
            return;
        }
        if (level.isRaining() && !level.isThundering() && level.canSeeSky(owner.blockPosition()) && level.canSeeSky(gf.blockPosition()) && d != rainDanceDay && dist < 8 * 8
            && free(owner, dist) && gf.getRandom().nextInt(25) == 0) {
            rainDanceDay = d;
            ask(owner, gf.pick("*holds her hand out in the rain* ...dance with me? Right here? 🌧️💕", "It's raining~ Let's dance in it! Like in the movies!"),
                () -> rainDance(owner), () -> gf.say("Aww... okay, let's get inside. *holds your hand and runs*"));
        }
    }

    public String rainDance(ServerPlayer owner) {
        InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("rain_dance");
        if (def == null) return "no rain_dance";
        String why = gf.startInteraction(owner, def, true);
        if (why == null) check(owner, "rain_dance");
        return why;
    }

    // ================================================================ the kiss streak

    private long lastKissDay = -10;
    private int kissStreak;

    /** Test: pretend the last kiss was yesterday. */
    public void testYesterdayKiss() {
        lastKissDay = today() - 1;
    }

    public int kissStreak() {
        return kissStreak;
    }

    /** A kiss today keeps the streak going (one a day counts); she celebrates the milestones. */
    public void kissed(ServerPlayer owner) {
        long d = today();
        if (d == lastKissDay) return;
        kissStreak = d - lastKissDay == 1 ? kissStreak + 1 : 1;
        lastKissDay = d;
        String msg = switch (kissStreak) {
            case 3 -> "Three days of kisses in a row~ 💋 Don't you dare break the streak!";
            case 7 -> "A whole WEEK of kisses! 💋x7 *gives you a rose* I'm keeping count, you know.";
            case 14 -> "Two weeks straight!! You're the best kisser in all of Minecraft. Officially.";
            case 30 -> "THIRTY DAYS. A month of kisses. *happy tears* I love you so much it's silly.";
            default -> null;
        };
        if (msg == null) return;
        gf.say(msg);
        if (kissStreak == 7) gf.giveToOwner(named(Items.POPPY, 1, "A Rose for My Kisser ♥"));
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 8, 0.5, 0.3, 0.5, 0);
        check(owner, "kiss_streak");
    }

    // ================================================================ our song

    private String ourSong = "";

    public String ourSongTitle() {
        return ourSong;
    }

    /** The first song you two hear together becomes "our song"; when it plays again she lights up. Returns true if she reacted. */
    public boolean ourSong(ServerPlayer owner, String title) {
        if (title.isBlank()) return false;
        if (ourSong.isEmpty()) {
            ourSong = title;
            com.beckytidus.girlfriendmod.util.Later.run(200, () -> gf.say(gf.pick("You know what? \"" + title + "\" is our song now. I decided. 💕",
                "*hums* ...this is the first song we ever listened to together. It's ours now~")));
            com.beckytidus.girlfriendmod.util.Later.run(600, () -> {
                if (!gf.isAlive()) return;
                ItemStack tape = new ItemStack(Items.MUSIC_DISC_CAT);
                tape.set(DataComponents.CUSTOM_NAME, Component.literal("Our Mixtape ♥"));
                tape.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Track 1: " + title).withColor(0xFFC2DE),
                    Component.literal("Track 2-12: songs that remind me of you").withColor(0xB9A9C0))));
                gf.giveToOwner(tape);
                gf.say("I made you a mixtape~ 💿 Track one is OUR song. The rest is just... you.");
            });
            return false;
        }
        if (!ourSong.equals(title)) return false;
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 160);
        gf.say(gf.pick("*gasps* IT'S OUR SONG!! 💕 Dance with me!", "Our song~ *grabs your hands and sways*", "*eyes go soft* ...you put on our song."));
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 6, 0.4, 0.3, 0.4, 0);
        check(owner, "our_song");
        com.beckytidus.girlfriendmod.util.Later.run(60, () -> {
            InteractionDef dance = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("slow_dance");
            if (dance != null && gf.isAlive() && !gf.isInInteraction() && gf.distanceToSqr(owner) < 10 * 10)
                ask(owner, "Slow dance with me? It's OUR song~ 🥺💕", () -> gf.startInteraction(owner, dance, true), () -> gf.say("*sways by herself, smiling at you*"));
        });
        return true;
    }

    // ================================================================ hide and seek, sky lanterns, a promise ring

    private long hideUntil = -1, lanternDay = -10;
    private BlockPos hideSpot;
    private boolean gaveRing;

    public boolean hiding() {
        return hideSpot != null;
    }

    public BlockPos hideSpot() {
        return hideSpot;
    }

    /** "You count, I hide!" She finds a spot 8-18 blocks away, out of your sight if she can, and giggles now and then. */
    public void hideAndSeek(ServerPlayer owner) {
        gf.say(gf.pick("Close your eyes and count to ten! No peeking~ 🙈", "Okay okay, you're it! Count to ten! ...slowly!"));
        com.beckytidus.girlfriendmod.util.Later.run(100, () -> {
            if (!gf.isAlive() || !(gf.level() instanceof ServerLevel level)) return;
            BlockPos spot = findHideSpot(level, owner);
            if (spot == null) {
                gf.say("Hmm... there's nowhere to hide here! Let's play somewhere with more stuff~");
                return;
            }
            hideSpot = spot;
            hideUntil = level.getGameTime() + 20 * 180;
            gf.setFollowingQuiet(false);
            gf.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            gf.getNavigation().stop();
            owner.sendSystemMessage(Component.literal("🙈 Ready or not... find her! (She's within 18 blocks)").withColor(0xFF9FD0));
        });
    }

    /** Test: hide right now, have him walk up, and see if she's found. Returns "spot|found". */
    public String testHideAndFind(ServerLevel level, ServerPlayer owner) {
        BlockPos spot = findHideSpot(level, owner);
        if (spot == null) return "none|false";
        hideSpot = spot;
        hideUntil = level.getGameTime() + 2000;
        gf.setFollowingQuiet(false);
        gf.teleportTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        hideTick(level, owner);
        boolean stillHidden = hiding();
        owner.teleportTo(spot.getX() + 1.5, spot.getY(), spot.getZ() + 0.5);
        hideTick(level, owner);
        return spot.toShortString() + "|" + (stillHidden && !hiding());
    }

    private static boolean nearGlass(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 2, 3))) {
            String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getPath();
            if (path.contains("glass")) return true;
        }
        return false;
    }

    private BlockPos findHideSpot(ServerLevel level, ServerPlayer owner) {
        BlockPos best = null;
        var r = gf.getRandom();
        for (int i = 0; i < 60; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 8 + r.nextDouble() * 10;
            BlockPos col = owner.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            for (int dy = 4; dy >= -4; dy--) {
                BlockPos p = col.above(dy);
                if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                boolean hidden = level.clip(new net.minecraft.world.level.ClipContext(owner.getEyePosition(), net.minecraft.world.phys.Vec3.atCenterOf(p.above()),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, owner)).getType() != net.minecraft.world.phys.HitResult.Type.MISS;
                if (hidden) return p;
                if (best == null) best = p;
                break;
            }
        }
        return best;
    }

    private void hideTick(ServerLevel level, ServerPlayer owner) {
        if (hideSpot == null) return;
        gf.getNavigation().stop();
        if (gf.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(hideSpot)) > 4) gf.teleportTo(hideSpot.getX() + 0.5, hideSpot.getY(), hideSpot.getZ() + 0.5);
        if (gf.getEmoteTicks() <= 0) gf.triggerEmote(Emotes.CROUCH, 60);
        if (gf.distanceToSqr(owner) < 2.5 * 2.5) {
            hideSpot = null;
            gf.setFollowingQuiet(true);
            gf.say(gf.pick("EEK! You found me!! 💕 *jumps into your arms*", "Nooo, how did you find me so fast?! ...kiss for the winner~", "*giggles* Found! Okay, your turn to hide! ...just kidding, hold me."));
            check(owner, "hide_seek");
            InteractionDef hug = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("jump_hug");
            if (hug != null && com.beckytidus.girlfriendmod.util.ModSettings.autoScenes) gf.startInteraction(owner, hug, true);
            else life.affectionAuto(owner, "hug");
            return;
        }
        if (level.getGameTime() > hideUntil) {
            hideSpot = null;
            gf.setFollowingQuiet(true);
            gf.say("*pops out* I'm over heeere~! You'll never be a detective, " + pet() + ". Hehe 💕");
            return;
        }
        if (gf.getRandom().nextInt(6) == 0) {
            level.playSound(null, gf.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.NEUTRAL, 0.35f, 1.8f);
            if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("*muffled giggle*", "*hic*... shh!", "*tiny giggle from somewhere*"));
        }
    }

    /** Sky lanterns at night: you light them together, make wishes, and watch them float away. */
    public void skyLanterns(ServerPlayer owner) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        lanternDay = today();
        gf.say(gf.pick("*lights a little paper lantern and hands you one* Make a wish... then let go~ 🏮", "Ready? One, two, three... let go! ✨"));
        for (int k = 0; k < 12; k++) {
            int kk = k;
            com.beckytidus.girlfriendmod.util.Later.run(10 + k * 15, () -> {
                double x = (gf.getX() + owner.getX()) / 2 + (kk % 3 - 1) * 0.6, z = (gf.getZ() + owner.getZ()) / 2 + (kk % 2) * 0.5;
                for (int h = 0; h < 18; h++) {
                    level.sendParticles(ParticleTypes.FLAME, x, owner.getY() + 1.8 + h * 0.9, z, 1, 0.05, 0.05, 0.05, 0.0);
                    level.sendParticles(ParticleTypes.END_ROD, x + 0.1, owner.getY() + 1.9 + h * 0.9, z, 1, 0.08, 0.08, 0.08, 0.0);
                }
            });
        }
        com.beckytidus.girlfriendmod.util.Later.run(120, () -> gf.say(gf.pick("What did you wish for? ...don't tell me! I'll tell you mine though: you. Forever. 💕",
            "Look at them float... like little stars we made ourselves.", "*leans on your shoulder* I wished we'd do this every year.")));
        life.diary("We let sky lanterns go tonight. I wished for him. I always do.");
        check(owner, "lanterns");
    }

    /** After a week together she gives you a promise ring. */
    public void promiseRing(ServerPlayer owner) {
        gaveRing = true;
        ItemStack ring = ItemRegistry_ring();
        ring.set(DataComponents.CUSTOM_NAME, Component.literal("Promise Ring ♥"));
        ring.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("\"I promise to always choose you.\"").withColor(0xFFC2DE),
            Component.literal("— " + gf.getDisplayNameForChat()).withColor(0xB9A9C0))));
        gf.giveToOwner(ring);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
        gf.say(gf.pick("*takes your hand, nervous* I... got you something. A promise ring. It means I choose you. Every day. 💍💕",
            "*slides a little ring onto your finger* It's a promise. That I'm yours, and I'm staying. ...okay I'm gonna cry now."));
        life.diary("I gave him a promise ring today. My hands were shaking.");
        check(owner, "promise");
    }

    private static ItemStack ItemRegistry_ring() {
        for (var it : com.beckytidus.girlfriendmod.registry.ItemRegistry.JEWELRY)
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath().equals("gold_ring")) return new ItemStack(it);
        return new ItemStack(Items.GOLD_NUGGET);
    }

    private long dinnerDay = -10;

    /** You come home late after being out a while: she made dinner (every few days). Returns true if she did. */
    public boolean welcomeDinner(ServerPlayer owner, long awayTicks) {
        long t = gf.level().getOverworldClockTime() % 24000, d = today();
        if (awayTicks < 20 * 60 * 3 || t < 11500 || t > 18000 || d - dinnerDay < 3) return false;
        dinnerDay = d;
        com.beckytidus.girlfriendmod.util.Later.run(40, () -> {
            if (!gf.isAlive()) return;
            gf.giveToOwner(named(Items.COOKED_BEEF, 2, "Her Homemade Steak ♥"));
            gf.giveToOwner(named(Items.BAKED_POTATO, 2, "Garlic Potatoes"));
            gf.giveToOwner(named(Items.PUMPKIN_PIE, 1, "Dessert (I made it heart-shaped)"));
            gf.say(gf.pick("You're home!! I made dinner~ 🍽️ Sit, sit! I lit candles and everything.", "*takes your coat* Welcome home~ Dinner's ready. I made your favorite. 💕",
                "Finally! The food was getting cold... *kisses you* ...okay, I was getting cold. Eat with me?"));
            if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 4, 0.4, 0.2, 0.4, 0);
            life.diary("I made him dinner for when he got home. He ate everything.");
            check(owner, "home_dinner");
        });
        return true;
    }

    private long windowDay = -10, warmDay = -10, angelDay = -10, flowerDay = -10, snowmanDay = -10, sunsetDay = -10;

    private boolean askScene(ServerPlayer owner, String id, String question, String no) {
        InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(id);
        if (def == null) return false;
        ask(owner, question, () -> gf.startInteraction(owner, def, true), () -> gf.say(no));
        return true;
    }

    private static int countNear(ServerLevel level, BlockPos at, int r, java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState> what) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -1, -r), at.offset(r, 1, r))) if (what.test(level.getBlockState(p))) n++;
        return n;
    }

    /** She rolls up a snowman in front of you: two snowballs and a head, a carrot nose and a little heart (in item frames, so nothing breaks). */
    public BlockPos buildSnowman(ServerLevel level, ServerPlayer owner) {
        net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(0, owner.getYRot());
        for (int tries = 0; tries < 6; tries++) {
            BlockPos base = BlockPos.containing(owner.getX() + look.x * (2.5 + tries * 0.5), owner.getY(), owner.getZ() + look.z * (2.5 + tries * 0.5));
            boolean room = level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP);
            for (int dy = 0; dy < 3 && room; dy++) room = level.getBlockState(base.above(dy)).canBeReplaced();
            if (!room) continue;
            for (int dy = 0; dy < 3; dy++) level.setBlock(base.above(dy), Blocks.SNOW_BLOCK.defaultBlockState(), 3);
            Direction face = Direction.fromYRot(owner.getYRot()).getOpposite();
            frame(level, base.above(2).relative(face), face, new ItemStack(Items.CARROT), "Nose");
            frame(level, base.above(1).relative(face), face, named(Items.POPPY, 1, "Her heart ♥"), null);
            level.sendParticles(ParticleTypes.SNOWFLAKE, base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5, 30, 0.6, 1, 0.6, 0.02);
            return base;
        }
        return null;
    }

    private static void frame(ServerLevel level, BlockPos at, Direction face, ItemStack item, String name) {
        if (!level.getBlockState(at).canBeReplaced()) return;
        net.minecraft.world.entity.decoration.ItemFrame f = new net.minecraft.world.entity.decoration.ItemFrame(level, at, face);
        if (!f.survives()) return;
        f.setItem(item);
        f.setInvisible(true);
        level.addFreshEntity(f);
    }

    public void snowman(ServerPlayer owner) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        gf.say(gf.pick("Let's build a snowman!! ⛄ You roll the bottom, I'll do the head~", "*already rolling a snowball* Snowman time!"));
        com.beckytidus.girlfriendmod.util.Later.run(100, () -> {
            BlockPos at = buildSnowman(level, owner);
            if (at == null) {
                gf.say("Hmm, not enough room here. Somewhere flatter?");
                return;
            }
            gf.say(gf.pick("Ta-da!! Meet Mr. Snowy~ I gave him a heart so he can love us back ⛄❤️", "He's perfect! He has a carrot nose and a heart. Just like you. ...okay, not the carrot."));
            check(owner, "snowman");
            life.diary("We built a snowman today. I gave him a heart.");
        });
    }

    /** Van parked at sunset: sit in the back with the doors open and watch it go down. */
    public String vanSunset(ServerPlayer owner, com.beckytidus.girlfriendmod.entity.CarEntity van) {
        InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("van_sunset");
        if (def == null) return "no van_sunset";
        owner.stopRiding();
        gf.stopRiding();
        net.minecraft.world.phys.Vec3 spot = van.position().add(new net.minecraft.world.phys.Vec3(-0.3, 0.45, -1.8).yRot(-van.getYRot() * ((float) Math.PI / 180F)));
        String why = gf.startInteractionAt(owner, def, spot, van.getYRot() + 180);
        if (why == null) check(owner, "van_sunset");
        return why;
    }

    private void surpriseTick(ServerLevel level, ServerPlayer owner, double dist) {
        long t = level.getOverworldClockTime() % 24000, d = today();
        // raining and you're inside by a window: watch it together
        if (level.isRaining() && !level.canSeeSky(owner.blockPosition()) && d != windowDay && dist < 6 * 6 && free(owner, dist) && nearGlass(level, owner.blockPosition())
            && gf.getRandom().nextInt(20) == 0) {
            windowDay = d;
            InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("rain_window");
            if (def != null) ask(owner, gf.pick("*presses her nose to the window* Look at the rain~ Hold me while we watch? 🌧️", "Come watch the rain with me? Pleeease?"),
                () -> gf.startInteraction(owner, def, true), () -> gf.say("Okay~ *watches it alone, humming*"));
            return;
        }
        boolean cold = level.getBiome(owner.blockPosition()).value().coldEnoughToSnow(owner.blockPosition(), level.getSeaLevel());
        int snow = cold ? countNear(level, owner.blockPosition(), 3, st -> st.is(Blocks.SNOW) || st.is(Blocks.SNOW_BLOCK)) : 0;
        if (snow >= 6 && t < 12000 && d != angelDay && dist < 6 * 6 && free(owner, dist) && gf.getRandom().nextInt(25) == 0) {
            angelDay = d;
            askScene(owner, "snow_angels", gf.pick("Snow angels!! Come on, lie down with me~ ❄️", "*grabs your hand* Snow angel contest. Now."), "Fine~ I'll make one alone. *flops*");
            return;
        }
        if (snow >= 6 && d - snowmanDay >= 3 && dist < 6 * 6 && free(owner, dist) && gf.getRandom().nextInt(25) == 0) {
            snowmanDay = d;
            ask(owner, gf.pick("Do you wanna build a snowmaaan~? ⛄", "Let's build a snowman together!"), () -> snowman(owner), () -> gf.say("Okay okay... *throws a snowball at you instead*"));
            return;
        }
        if (t > 1000 && t < 11000 && d != flowerDay && dist < 6 * 6 && free(owner, dist) && gf.getRandom().nextInt(25) == 0
            && countNear(level, owner.blockPosition(), 3, st -> st.is(net.minecraft.tags.BlockTags.SMALL_FLOWERS)) >= 5) {
            flowerDay = d;
            askScene(owner, "flower_field", gf.pick("So many flowers~ 🌸 Lie down in them with me?", "*twirls in the flowers* Let's lie here and watch the clouds!"), "Aww, okay~ *picks you a flower anyway*");
            return;
        }
        // in the snow with cold hands
        if (level.getBiome(owner.blockPosition()).value().coldEnoughToSnow(owner.blockPosition(), level.getSeaLevel()) && d != warmDay && dist < 6 * 6 && free(owner, dist)
            && gf.getRandom().nextInt(25) == 0) {
            warmDay = d;
            InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("warm_hands");
            if (def != null) ask(owner, gf.pick("Your hands look so cold! Give them here~ 🥶", "Brrr! Let me warm your hands up?"), () -> gf.startInteraction(owner, def, true),
                () -> gf.say("Okay, but put them in your pockets at least!"));
            return;
        }
        if (!gaveRing && gf.getRelationshipTier().atLeast(RelationshipTier.DATING) && life.daysTogether() >= 7 && dist < 5 * 5 && free(owner, dist) && gf.getRandom().nextInt(40) == 0) {
            promiseRing(owner);
            return;
        }
        if (t > 13500 && t < 18000 && d - lanternDay >= 5 && level.canSeeSky(owner.blockPosition()) && !level.isRaining() && dist < 8 * 8 && free(owner, dist) && gf.getRandom().nextInt(30) == 0) {
            lanternDay = d;
            ask(owner, gf.pick("*pulls two paper lanterns out of her bag* Sky lanterns? Let's make wishes~ 🏮", "It's such a clear night... wanna light lanterns with me?"),
                () -> skyLanterns(owner), () -> gf.say("Okay~ I'll save them for another night."));
            return;
        }
        if (t > 1000 && t < 11000 && !hiding() && dist < 10 * 10 && free(owner, dist) && gf.getRandom().nextInt(400) == 0)
            ask(owner, gf.pick("Hide and seek? I'll hide, you seek~ 🙈", "Let's play hide and seek! Bet you can't find me~"), () -> hideAndSeek(owner),
                () -> gf.say("Boo, no fun~ *pokes you*"));
    }

    // ================================================================ car dates: the drive-in, and stargazing on the hood

    private int parked;
    private net.minecraft.world.phys.Vec3 lastCarPos;
    private long driveInDay = -10, hoodDay = -10;

    /** Every tick while she rides in your car. */
    public void carTick(ServerLevel level, ServerPlayer owner, com.beckytidus.girlfriendmod.entity.CarEntity car) {
        boolean still = lastCarPos != null && lastCarPos.distanceToSqr(car.position()) < 0.0004;
        lastCarPos = car.position();
        parked = still ? parked + 1 : 0;
        if (!still && car.isDriveIn()) car.setDriveIn(false);
        if (parked < 60 || parked % 20 != 0) return;
        BlockPos tv = litTvAhead(level, car);
        if (tv != null && !car.isDriveIn()) {
            car.setDriveIn(true);
            gf.say(gf.pick("*gasps* A drive-in movie!! *scoots over and snuggles into you* 🎬💕", "Ooh, it's starting! *leans her head on your shoulder*",
                "Best seats in the house~ *steals your arm and wraps it around her*"));
            if (today() != driveInDay) {
                driveInDay = today();
                popcorn(owner);
                check(owner, "drive_in");
            }
            return;
        }
        if (tv == null && car.isDriveIn()) car.setDriveIn(false);
        long st = level.getOverworldClockTime() % 24000;
        if (car.kind == 2 && tv == null && st > 11200 && st < 12800 && parked >= 100 && today() != sunsetDay && !gf.asks().busy()) {
            sunsetDay = today();
            ask(owner, gf.pick("Look at the sunset~ 🌅 Open the back doors and watch it with me?", "Can we sit in the back of the van and watch the sun go down? Pleeease?"),
                () -> vanSunset(owner, car), () -> gf.say("*leans on your shoulder and watches from here*"));
            return;
        }
        long t = level.getOverworldClockTime() % 24000;
        if (tv == null && t > 13500 && t < 22500 && parked >= 200 && today() != hoodDay && !gf.asks().busy() && level.canSeeSky(car.blockPosition().above())) {
            hoodDay = today();
            ask(owner, gf.pick("Look at all the stars... ✨ Wanna lie on the hood with me and watch them?", "*points up* Let's lie on the hood and stargaze~ Pleeease?"),
                () -> hoodStargaze(owner, car), () -> gf.say("Okay~ I'll just look at them from here then. *holds your hand*"));
        }
    }

    private BlockPos litTvAhead(ServerLevel level, com.beckytidus.girlfriendmod.entity.CarEntity car) {
        net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(0, car.getYRot());
        BlockPos c = car.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-16, -3, -16), c.offset(16, 8, 16))) {
            var st = level.getBlockState(p);
            boolean lit = st.getBlock() instanceof com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv && st.getValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.LIT)
                || st.getBlock() instanceof com.beckytidus.girlfriendmod.block.TvBlock && st.getValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT);
            if (!lit) continue;
            net.minecraft.world.phys.Vec3 to = net.minecraft.world.phys.Vec3.atCenterOf(p).subtract(car.position());
            double d = to.horizontalDistance();
            if (d > 2 && (to.x * look.x + to.z * look.z) / d > 0.6) return p.immutable();
        }
        return null;
    }

    /** Out of the car and up onto the hood, leaning back on the windshield, side by side. */
    public String hoodStargaze(ServerPlayer owner, com.beckytidus.girlfriendmod.entity.CarEntity car) {
        InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("car_stargaze");
        if (def == null) return "no car_stargaze";
        car.setDriveIn(false);
        owner.stopRiding();
        gf.stopRiding();
        String why = gf.startInteractionAt(owner, def, car.hoodSpot(0.35, 1.05), car.getYRot());
        if (why == null) check(owner, "hood_stars");
        return why;
    }

    // ================================================================ a real good morning (your real clock)

    /** You joined the game: once per real day she texts you hello for the real time of day. */
    public void realHello(ServerPlayer owner) {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        String day = now.toLocalDate().toString();
        if (day.equals(lastRealDay)) return;
        lastRealDay = day;
        int h = now.getHour();
        String pet = pet();
        String text = h >= 5 && h < 12 ? gf.pick("Good morning, " + pet + "~ ☀️ Did you sleep okay? I missed you all night 🥺💕", "Morning, sleepyhead~ 💙 First thought of my day: you. As always.",
            "Rise and shine, my love~ ☀️ I made you a virtual coffee ☕ and a real kiss 💋")
            : h < 17 ? gf.pick("Hiii " + pet + "~ 💕 Good afternoon! I've been thinking about you all day.", "There you are~ 🥺 How's your day going so far?")
            : h < 22 ? gf.pick("Good evening, " + pet + "~ 🌙 Come relax with me after your long day 💙", "You're here~ *happy wiggle* Evenings are better with you 💕")
            : gf.pick("It's so late, " + pet + "... 🌙 Come cuddle, then sleep, okay? 🥺💙", "Night owl~ 🦉 I'll stay up with you. But not too long, you need sleep!");
        com.beckytidus.girlfriendmod.util.Later.run(60, () -> PhoneServer.textFromHer(owner, gf, text));
    }

    // ================================================================ comfort

    /** You told her you're sad, had a bad day, or feel down: she comes to you, holds you, and checks on you later. */
    public void comfort(ServerPlayer owner) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        comfortUntil = level.getGameTime() + 3600;
        comfortAskAt = level.getGameTime() + 2400;
        gf.getNavigation().moveTo(owner, 1.25);
        life.affectionAuto(owner, "hug");
        owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
        level.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY() + 1.6, owner.getZ(), 5, 0.4, 0.3, 0.4, 0.0);
        life.diary("He was sad today. I held him for a long time. I hope he knows how loved he is.");
    }

    // ================================================================ bedtime story

    private static final String[][] STORIES = {
        {"*snuggles in* Once upon a time, a boy built a little house in a big, blocky world...", "...and every night, a girl waited by the window for him to come home.",
            "When he finally did, she ran into his arms, and the whole world felt warm.", "*whispers* ...that's us, you know. The end~ Goodnight, my love 💙"},
        {"*yawns* Okay, story time~ There was a little bunny who wanted to see the stars...", "...so she hopped and hopped all the way up the tallest mountain.",
            "She got so tired. But a sweet boy carried her the rest of the way.", "And they counted stars until they fell asleep. *kisses your cheek* Sleep, cutie~"},
        {"*traces circles on your back* Once there was a girl who painted the sky every night...", "...pink and gold and purple, just so one boy would look up and smile.",
            "Every star was a kiss she couldn't give him yet.", "*softly* But now she can. *kisses you* Goodnight~"},
        {"Close your eyes~ There's a cozy cabin in the snow, with a fire crackling...", "...two mugs of hot cocoa, and one very big blanket.",
            "Someone's holding your hand. That's me.", "*hums softly until your breathing slows* ...sweet dreams, " + "baby 💤"}};

    private static final String[] PILLOW = {"*whispers in the dark* ...are you still awake? I just wanted to say I'm really happy.",
        "*traces circles on your arm* Can I tell you a secret? You're my favorite part of every day.",
        "*sleepy voice* if we had a little house by the sea... would you make me pancakes every sunday?", "*finds your hand under the blanket* ...goodnight. I love you. *already asleep*"};

    /** You went to bed with her near: she tells you a little story (or whispers pillow talk) while you fall asleep. */
    public void bedtimeStory(ServerPlayer owner) {
        long d = today();
        if (d == storyDay || gf.distanceToSqr(owner) > 12 * 12) return;
        storyDay = d;
        String[] s = gf.getRandom().nextBoolean() ? STORIES[gf.getRandom().nextInt(STORIES.length)]
            : new String[]{PILLOW[gf.getRandom().nextInt(PILLOW.length)], PILLOW[3]};
        for (int i = 0; i < s.length; i++) {
            String line = s[i];
            com.beckytidus.girlfriendmod.util.Later.run(30 + i * 70, () -> {
                if (gf.isAlive() && owner.isSleeping()) gf.say(line);
            });
        }
    }

    // ================================================================ movie night popcorn

    public void popcorn(ServerPlayer owner) {
        ItemStack bowl = new ItemStack(Items.MUSHROOM_STEW);
        bowl.set(DataComponents.CUSTOM_NAME, Component.literal("Bowl of Popcorn 🍿"));
        bowl.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Buttery. She'll steal some, obviously.").withColor(0xFFC2DE))));
        gf.giveToOwner(bowl);
        gf.say(gf.pick("*hands you a bowl* Popcorn~ 🍿 ...*immediately steals a handful*", "I made popcorn! Extra butter, because you deserve it 🍿💕"));
        com.beckytidus.girlfriendmod.util.Later.run(400, () -> {
            if (gf.isAlive() && gf.isInInteraction()) gf.say(gf.pick("*sneaks her hand into your popcorn* ...what? I'm not doing anything~", "*feeds you a piece of popcorn* Say aaah~"));
        });
    }

    // ================================================================ picnic

    private void picnic(ServerPlayer owner) {
        List<ItemStack> basket = new ArrayList<>(List.of(named(Items.BREAD, 3, "Little Sandwiches ♥"), named(Items.COOKIE, 8, "Heart Cookies ♥"),
            named(Items.APPLE, 4, "Shiny Apples"), named(Items.PUMPKIN_PIE, 1, "Homemade Pie ♥")));
        String fav = com.beckytidus.girlfriendmod.talk.Mind.of(gf.getUUID()).facts.getOrDefault("fav_food", "");
        if (!fav.isEmpty()) basket.add(named(Items.BAKED_POTATO, 2, "Your Favorite: " + fav + " ♥"));
        for (ItemStack s : basket) gf.giveToOwner(s);
        gf.say(gf.pick("*spreads out a blanket* Sit sit sit~ I packed everything, even your favorite! 🧺", "Picnic time! *hands you the basket* I made it all myself~ 💕"));
        life.affection(owner, "date_picnic");
        check(owner, "picnic");
    }

    private static ItemStack named(net.minecraft.world.item.Item item, int n, String name) {
        ItemStack s = new ItemStack(item, n);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    // ================================================================ blanket fort (temporary: it comes down by itself)

    private final List<BlockPos> fort = new ArrayList<>();

    private void blanketFort(ServerLevel level, ServerPlayer owner) {
        BlockPos c = gf.blockPosition();
        int placed = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos floor = c.offset(dx, 0, dz), roof = c.offset(dx, 2, dz);
                if (level.getBlockState(floor).isAir() && level.getBlockState(floor.below()).isFaceSturdy(level, floor.below(), Direction.UP)) {
                    level.setBlock(floor, (dx + dz) % 2 == 0 ? blk("pink_carpet").defaultBlockState() : blk("white_carpet").defaultBlockState(), 3);
                    fort.add(floor);
                    placed++;
                }
                if (level.getBlockState(roof).isAir()) {
                    level.setBlock(roof, (dx == 0 && dz == 0) ? blk("pink_wool").defaultBlockState() : blk("white_wool").defaultBlockState(), 3);
                    fort.add(roof);
                    placed++;
                }
            }
        }
        gf.say(gf.pick("*drapes blankets everywhere* Ta-da~ Our fort! Password is \"I love you\" 💕", "Get in, get in! *pulls you under the blankets* Best fort ever built~ ☔"));
        life.diary("We built a blanket fort while it rained. I never want to leave it.");
        check(owner, "blanket_fort");
        com.beckytidus.girlfriendmod.util.Later.run(10, () -> life.affection(owner, "storm_blanket"));
        // the fort comes down after a while (only blocks she put up, only if they're still hers)
        com.beckytidus.girlfriendmod.util.Later.run(6000, () -> takeDownFort(level));
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[girlfriend] blanket fort: {} blocks", placed);
    }

    /** Takes the fort down (also used by tests). Returns how many blocks it removed. */
    public int takeDownFort(ServerLevel level) {
        int n = 0;
        for (BlockPos p : fort) {
            var st = level.getBlockState(p);
            if (st.is(blk("pink_carpet")) || st.is(blk("white_carpet")) || st.is(blk("pink_wool")) || st.is(blk("white_wool"))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                n++;
            }
        }
        fort.clear();
        return n;
    }

    /** Test hook: build the fort right here. Returns how many blocks went up. */
    public int testFort(ServerLevel level, ServerPlayer owner) {
        int before = fort.size();
        blanketFort(level, owner);
        return fort.size() - before;
    }

    // ================================================================ sticky notes (an item frame holding a little note; nothing is broken)

    private static final String[] NOTES = {"You're my favorite person ♥", "Don't forget to eat~ I love you!", "I was here. I missed you. ♥", "Smile! You're loved 💕",
        "Come find me for a kiss~", "You + me = forever", "I'm so proud of you ♥", "Hug coupon: redeem anytime"};

    /** Puts a sticky note on a wall near her. Returns false if there was no good spot. */
    public boolean stickyNote(ServerLevel level) {
        BlockPos c = gf.blockPosition();
        for (int i = 0; i < 24; i++) {
            BlockPos p = c.offset(gf.getRandom().nextInt(9) - 4, 1, gf.getRandom().nextInt(9) - 4);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos wall = p.relative(d.getOpposite());
                if (!level.getBlockState(p).isAir() || !level.getBlockState(wall).isFaceSturdy(level, wall, d)) continue;
                if (!level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(p).inflate(0.5)).isEmpty()) continue;
                net.minecraft.world.entity.decoration.ItemFrame frame = new net.minecraft.world.entity.decoration.ItemFrame(level, p, d);
                if (!frame.survives()) continue;
                ItemStack note = new ItemStack(Items.PAPER);
                String text = NOTES[gf.getRandom().nextInt(NOTES.length)];
                note.set(DataComponents.CUSTOM_NAME, Component.literal("💌 " + text));
                note.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("— " + gf.getDisplayNameForChat()).withColor(0xFFC2DE))));
                frame.setItem(note);
                level.addFreshEntity(frame);
                return true;
            }
        }
        return false;
    }

    private static net.minecraft.world.level.block.Block blk(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id));
    }

    private static BlockPos nearIce(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -2, -8), at.offset(8, 1, 8)))
            if (level.getBlockState(p).is(Blocks.ICE) || level.getBlockState(p).is(Blocks.PACKED_ICE)) return p.immutable();
        return null;
    }

    // ================================================================ the couple's bucket list

    /** id -> what it says in the book. */
    public static final Map<String, String> BUCKET = new LinkedHashMap<>();

    static {
        BUCKET.put("slow_dance", "Slow dance together");
        BUCKET.put("stargazing", "Watch the stars");
        BUCKET.put("sunset", "Watch a whole sunset");
        BUCKET.put("picnic", "Have a picnic");
        BUCKET.put("movie_night", "Movie night with popcorn");
        BUCKET.put("blanket_fort", "Build a blanket fort");
        BUCKET.put("ice_skating", "Go ice skating");
        BUCKET.put("hot_spring", "Soak in a hot spring");
        BUCKET.put("spa_day", "Have a spa day");
        BUCKET.put("cook_together", "Cook dinner together");
        BUCKET.put("baking", "Bake cookies together");
        BUCKET.put("beach_day", "Spend a day at the beach");
        BUCKET.put("camping", "Go camping");
        BUCKET.put("fireworks", "Watch fireworks");
        BUCKET.put("love_tree", "Plant our love tree");
        BUCKET.put("pool", "Play pool");
        BUCKET.put("blackjack", "Play blackjack");
        BUCKET.put("casino_night", "Spin the roulette wheel");
        BUCKET.put("jackpot", "Hit a jackpot together");
        BUCKET.put("road_trip", "Go on a drive in our car");
        BUCKET.put("poolside", "Lounge by the pool");
        BUCKET.put("dance_party", "Dance to the hi-fi");
        BUCKET.put("kiss_streak", "Kiss every day for 3 days");
        BUCKET.put("our_song", "Hear our song again");
        BUCKET.put("home_dinner", "Come home to dinner");
        BUCKET.put("pillow_fight", "Have a pillow fight");
        BUCKET.put("snowman", "Build a snowman");
        BUCKET.put("snow_angels", "Make snow angels");
        BUCKET.put("flower_field", "Lie in a flower field");
        BUCKET.put("share_earbuds", "Share earbuds");
        BUCKET.put("van_sunset", "Watch a sunset from the van");
        BUCKET.put("hide_seek", "Play hide and seek");
        BUCKET.put("lanterns", "Let sky lanterns go");
        BUCKET.put("promise", "Make a promise ♥");
        BUCKET.put("breakfast", "Breakfast in bed");
        BUCKET.put("love_letter", "Get a love letter");
        BUCKET.put("rain_dance", "Dance in the rain");
        BUCKET.put("bar_night", "Carry her home from a bar night");
        BUCKET.put("drive_in", "Drive-in movie in our car");
        BUCKET.put("hood_stars", "Stargaze on the car's hood");
        BUCKET.put("arcade", "Play the arcade together");
        BUCKET.put("photo_booth", "Take a photo booth strip");
        BUCKET.put("hot_tub_music", "Hot tub date with music");
        BUCKET.put("matching", "Wear matching outfits");
        BUCKET.put("wedding", "Get married 💍");
    }

    /** Something on the list happened. She celebrates the first time. */
    public void check(ServerPlayer owner, String id) {
        if (!BUCKET.containsKey(id) || !done.add(id)) return;
        String what = BUCKET.get(id);
        gf.triggerEmote(Emotes.CHEER, 40);
        gf.say(gf.pick("*pulls out her little book* ✔️ \"" + what + "\"! Checked off~ " + done.size() + " down! 💕",
            "Bucket list: \"" + what + "\" ✔️ *does a happy dance* We're doing it, " + pet() + "!"));
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, gf.getX(), gf.getY() + 2, gf.getZ(), 10, 0.4, 0.3, 0.4, 0.0);
        if (done.size() == BUCKET.size()) gf.say("*tears up* ...we did EVERYTHING on our list. Okay. Time to write a new one. A longer one. 💕");
    }

    /** From an interaction id (or a few aliases), tick the list. */
    public void checkInteraction(ServerPlayer owner, String interactionId) {
        String id = switch (interactionId) {
            case "date_stargaze" -> "stargazing";
            case "date_picnic" -> "picnic";
            case "storm_blanket" -> null;
            default -> interactionId;
        };
        if (id != null) check(owner, id);
    }

    public boolean has(String id) {
        return done.contains(id);
    }

    public int doneCount() {
        return done.size();
    }

    /** Her little book with the list (✔ for the ones you've done). */
    public ItemStack bucketBook() {
        List<String> pages = new ArrayList<>();
        StringBuilder cur = new StringBuilder("💕 Our Bucket List 💕\n\n" + done.size() + " / " + BUCKET.size() + " done\n\n");
        for (var e : BUCKET.entrySet()) {
            String line = (done.contains(e.getKey()) ? "✔ " : "☐ ") + e.getValue() + "\n";
            if (cur.length() + line.length() > 230) {
                pages.add(cur.toString());
                cur = new StringBuilder();
            }
            cur.append(line);
        }
        pages.add(cur.toString());
        List<Filterable<Component>> fp = new ArrayList<>();
        for (String s : pages) fp.add(Filterable.passThrough(Component.literal(s)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Our Bucket List ♥"), gf.getDisplayNameForChat(), 0, fp, true));
        return book;
    }
}
