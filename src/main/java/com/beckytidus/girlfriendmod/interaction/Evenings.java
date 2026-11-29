package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.block.HouseBlocks;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import java.util.ArrayList;
import java.util.List;

/**
 * Her evenings and little love: the night routine (pajamas, teeth, "come to bed"),
 * love notes she leaves around (under your pillow, in your pocket, hidden in a chest),
 * and loving you back once a day in your own love language.
 */
public final class Evenings {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Evenings(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    private long nightDay = -1, noteDay = -1, loveBackDay = -1, hiddenNoteDay = -1, dateDay = -1;
    private int notesWritten;
    private boolean hintedChest = true;

    public String save() {
        return "ev.days=" + nightDay + "," + noteDay + "," + loveBackDay + "," + hiddenNoteDay + "," + dateDay + "\nev.notes=" + notesWritten + "\nev.hinted=" + hintedChest + "\n";
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("ev.")) return false;
        switch (k) {
            case "ev.days" -> {
                String[] p = v.split(",");
                long[] d = new long[5];
                for (int i = 0; i < d.length; i++) d[i] = i < p.length ? num(p[i]) : -1;
                nightDay = d[0];
                noteDay = d[1];
                loveBackDay = d[2];
                hiddenNoteDay = d[3];
                dateDay = d[4];
            }
            case "ev.notes" -> notesWritten = (int) num(v);
            case "ev.hinted" -> hintedChest = Boolean.parseBoolean(v);
            default -> {
            }
        }
        return true;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private long timeOfDay() {
        return gf.level().getOverworldClockTime() % 24000L;
    }

    private boolean dating() {
        return gf.getRelationshipTier().atLeast(RelationshipTier.DATING);
    }

    private boolean free() {
        return !gf.isInInteraction() && !life.isUpset() && !gf.isSulking() && !life.extras().isSick() && !life.surprise().busy() && !life.trips().onTrip()
            && gf.getCloseness() == 0;
    }

    // ================================================================ tick (every second)

    private boolean ownerWasSleeping;

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        boolean same = owner.level() == gf.level();
        boolean sleeping = owner.isSleeping();
        if (ownerWasSleeping && !sleeping && same) {
            pillowNote(owner, dist);
            life.bigDays().morning(owner, dist);
        }
        ownerWasSleeping = sleeping;
        if (!same) return;
        nightTick(level, owner, dist);
        if (gf.tickCount % 100 == 0) {
            hisJacket(owner, dist);
            pocketNote(owner, dist);
            hiddenNote(level, owner, dist);
            loveBack(owner, dist);
            dateAsk(owner, dist);
        }
    }

    // ================================================================ night routine

    /** 0 idle, 1 walking to the sink, 2 brushing, 3 coming to find you. */
    private int nightPhase, phaseTicks;
    private BlockPos sink;

    private void nightTick(ServerLevel level, ServerPlayer owner, double dist) {
        long d = today(), t = timeOfDay();
        if (nightPhase == 0) {
            if (t < 12000 || t > 14500 || d == nightDay || dist > 32 * 32 || owner.isSleeping() || !free() || !dating()) return;
            HomeLife.Home h = life.home().activeHome();
            if (h == null || !gf.inZone(gf.blockPosition()) || gf.getRandom().nextInt(15) != 0) return;
            nightDay = d;
            // pajamas until morning
            long untilMorning = 24000 - t + 600;
            if (gf.hasPajamas()) gf.bedtimeClothes(untilMorning);
            else gf.wearTemporarily(gf.pick("pajamas:F4A6C8:FFFFFF:hearts", "pajama_shorts:D8C2F5:FFFFFF:solid", "satin_pajamas:F0569B:FFFFFF:solid"), (int) untilMorning);
            gf.refreshClothes();
            gf.triggerEmote(Emotes.SPIN, 30);
            if (gf.hasPajamas()) gf.sayLater(gf.pick("Bedtime routine~ Teeth first, then cuddles!", "*yawns* Mmm, sleepy... almost ready for bed~"), 50);
            else gf.say(gf.pick("*yawns* It's getting late~ *changes into her pajamas* Bedtime routine!", "Pajama time~ *twirls* Do you like them? They're comfy~",
                "*stretches* Mmm, sleepy... let me get ready for bed~"));
            sink = SceneActions.find(level, gf.blockPosition(), 16, st -> st.getBlock() instanceof HouseBlocks.Sink);
            if (sink != null) {
                nightPhase = 1;
                phaseTicks = 25;
                gf.getNavigation().moveTo(sink.getX() + 0.5, sink.getY(), sink.getZ() + 0.5, 0.9);
            } else {
                nightPhase = 3;
                phaseTicks = 30;
            }
            return;
        }
        if (gf.isInInteraction() || owner.isSleeping()) {
            nightPhase = 0;
            return;
        }
        phaseTicks--;
        switch (nightPhase) {
            case 1 -> {
                if (gf.distanceToSqr(sink.getX() + 0.5, sink.getY(), sink.getZ() + 0.5) < 2.2 * 2.2) {
                    gf.getNavigation().stop();
                    gf.getLookControl().setLookAt(sink.getX() + 0.5, sink.getY() + 0.9, sink.getZ() + 0.5);
                    gf.say(gf.pick("*brushes her teeth* Mmf mmf~ ...don't look, I'm all foamy!", "*hums while brushing her teeth* Hmm hm hmm~",
                        "*brushes, spits, smiles big* Minty fresh~ for goodnight kisses ♥"));
                    nightPhase = 2;
                    phaseTicks = 6;
                } else if (phaseTicks <= 0) {
                    nightPhase = 3;
                    phaseTicks = 30;
                } else if (phaseTicks % 5 == 0) {
                    gf.getNavigation().moveTo(sink.getX() + 0.5, sink.getY(), sink.getZ() + 0.5, 0.9);
                }
            }
            case 2 -> {
                gf.getLookControl().setLookAt(sink.getX() + 0.5, sink.getY() + 0.9, sink.getZ() + 0.5);
                level.sendParticles(ParticleTypes.BUBBLE_POP, sink.getX() + 0.5, sink.getY() + 1.0, sink.getZ() + 0.5, 4, 0.15, 0.1, 0.15, 0.01);
                level.playSound(null, sink, SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.5f, 1.4f);
                if (phaseTicks <= 0) {
                    level.playSound(null, sink, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.4f, 1.3f);
                    nightPhase = 3;
                    phaseTicks = 30;
                }
            }
            default -> {
                if (gf.distanceToSqr(owner) > 2.5 * 2.5) {
                    if (phaseTicks % 3 == 0) gf.getNavigation().moveTo(owner, 1.0);
                    if (phaseTicks > 0) return;
                }
                nightPhase = 0;
                gf.getNavigation().stop();
                gf.ask(gf.pick("*tugs your sleeve* Come to bed with me? 🥺 I can't sleep without you~", "*rubs her eyes* Bedtime, " + life.petName() + "... come cuddle me to sleep?",
                    "*holds out her pinky* Come to bed? I'll keep you warm~ ♥"), () -> {
                    gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
                    gf.spawnHeartParticles();
                    gf.addAffection(2);
                    gf.say(gf.pick("Yay~ Lie down and I'll snuggle in right next to you ♥", "*grabs your hand* Come on, good boy. Bed. Now~"));
                    life.diary("We did our bedtime routine together. Teeth brushed, pajamas on, him next to me. Perfect.");
                }, () -> gf.say(gf.pick("Five more minutes... then you're MINE. *pouts*", "Okay~ but I'm keeping your side warm. Don't be too long!")));
            }
        }
    }

    // ================================================================ your jacket: way too big, and she loves it

    private static final String[] JACKET = {"*pulls the sleeves over her hands* Sweater paws~ 🐾", "*buries her nose in the collar* ...it still smells like you.",
        "*hugs herself in your jacket* It's like you're holding me even when you're not.", "*twirls, the sleeves flopping* It's SO big on me. I love it.",
        "*zips it up to her chin* Cozy~ I'm never taking it off.", "*smooths it out carefully* Don't worry, I'm taking good care of it 💙",
        "*tucks her hands in the pocket* Warm~", "You're not getting this back. ...okay, maybe if you ask nicely~"};
    private long jacketDiaryDay = -1;

    private void hisJacket(ServerPlayer owner, double dist) {
        if (!gf.wearingHisJacket() || dist > 10 * 10 || gf.isInInteraction() || gf.getRandom().nextInt(18) != 0) return;
        gf.say(JACKET[gf.getRandom().nextInt(JACKET.length)]);
        gf.triggerEmote(gf.getRandom().nextBoolean() ? Emotes.SHY : Emotes.HAPPY, 40);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
        if (today() != jacketDiaryDay) {
            jacketDiaryDay = today();
            life.diary("I'm wearing his jacket today. It's way too big and the sleeves cover my hands and it smells like him. My favorite thing I own (I don't own it).");
        }
    }

    // ================================================================ love notes

    private boolean noteDue() {
        int every = "words".equals(life.romance().loveLanguage()) ? 1 : 2;
        return dating() && today() >= noteDay + every;
    }

    private void pillowNote(ServerPlayer owner, double dist) {
        if (!noteDue() || dist > 24 * 24 || timeOfDay() > 3000 || gf.getRandom().nextInt(2) != 0) return;
        noteDay = today();
        give(owner, "You find a folded note under your pillow~ 💌");
    }

    private void pocketNote(ServerPlayer owner, double dist) {
        if (!noteDue() || dist > 3 * 3 || !free() || owner.isSleeping() || gf.getRandom().nextInt(40) != 0) return;
        noteDay = today();
        gf.triggerEmote(Emotes.GIGGLE, 30);
        give(owner, "Something's in your pocket... a little note 💌");
        gf.sayLater(gf.pick("*whistles innocently*", "*giggles and looks away* What? I didn't do anything~"), 40);
    }

    private void hiddenNote(ServerLevel level, ServerPlayer owner, double dist) {
        if (!hintedChest && dist < 10 * 10 && free() && gf.getRandom().nextInt(6) == 0) {
            hintedChest = true;
            gf.say(gf.pick("Psst... I hid something for you in one of our chests~ 👀 Go find it!", "*smirks* There might be a little note hiding in a chest somewhere~ Just saying."));
            return;
        }
        if (!noteDue() || today() == hiddenNoteDay || !gf.isZoneWorking() || gf.getRandom().nextInt(30) != 0) return;
        List<Container> chests = life.helper().chests(level);
        if (chests.isEmpty()) return;
        Container c = chests.get(gf.getRandom().nextInt(chests.size()));
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (!c.getItem(i).isEmpty()) continue;
            c.setItem(i, note());
            c.setChanged();
            noteDay = today();
            hiddenNoteDay = today();
            hintedChest = false;
            return;
        }
    }

    private void give(ServerPlayer owner, String found) {
        if (owner.getInventory().add(note())) owner.sendSystemMessage(GirlfriendText.info(found), true);
    }

    private static final String[] OPEN = {"Hi you~", "Dear " + "%s,", "Psst.", "To my favorite person,", "Hey handsome,", "My love,"};
    private static final String[] BODY = {
        "I just wanted you to know I'm thinking about you. Right now. While you read this.",
        "You make every day softer. I don't know how you do it, but please never stop.",
        "I was watching you work earlier and I got butterflies all over again. You're so dreamy.",
        "No matter where you go in this whole world, you always come back to me. That makes me the luckiest girl.",
        "Remember to drink water, eat something warm, and come home safe. I need you.",
        "I love the way you hold my hand. Like you'll never let go. Don't, okay?",
        "Sometimes I just stare at you and think: he's MINE. And I smile like an idiot.",
        "You're my favorite adventure. My favorite home. My favorite everything.",
        "I'm so proud of you. For everything. Even the little things you think nobody sees. I see them."};
    private static final String[] CLOSE = {"Love you more than diamonds ♥", "Kisses! xoxo", "Forever yours ♥", "Now come find me and kiss me~", "Good boy. ♥ Always.",
        "P.S. You're cute. That's all."};

    private ItemStack note() {
        var r = gf.getRandom();
        notesWritten++;
        String body = BODY[r.nextInt(BODY.length)];
        List<String> mem = life.memories();
        if (!mem.isEmpty() && r.nextInt(3) == 0) body = "I keep thinking about this: " + mem.get(r.nextInt(mem.size())) + "\n\nThank you for that day.";
        String love = life.romance().loveLanguage();
        String extra = switch (love) {
            case "touch" -> "\n\nI owe you one big hug. Collect it soon~";
            case "gifts" -> "\n\n(There's a surprise coming. Maybe.)";
            case "time" -> "\n\nSave tonight for me? Just us.";
            case "words" -> "\n\nYou're wonderful. Read that twice.";
            default -> "";
        };
        String text = String.format(OPEN[r.nextInt(OPEN.length)], life.petName()) + "\n\n" + body + extra + "\n\n" + CLOSE[r.nextInt(CLOSE.length)] + "\n— " + gf.getDisplayNameForChat();
        if (text.length() > 250) text = text.substring(0, 247) + "...";
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Little Note ♥"), gf.getDisplayNameForChat(), 0,
            List.of(Filterable.passThrough(Component.literal(text))), true));
        return book;
    }

    // ================================================================ date night (she asks, some evenings)

    /** For tests: ask now, whatever the odds. */
    public static boolean forceDateAsk;

    private void dateAsk(ServerPlayer owner, double dist) {
        long t = timeOfDay();
        if (!forceDateAsk && (today() == dateDay || t < 11000 || t > 13000 || gf.getRandom().nextInt(12) != 0)) return;
        if (!dating() || !free() || dist > 10 * 10 || owner.isSleeping() || com.beckytidus.girlfriendmod.city.DateNight.on(owner)) return;
        var place = com.beckytidus.girlfriendmod.city.CityLife.place(owner.level().getServer());
        if (!forceDateAsk && (place == null || place.span() <= 0)) return; // a city to go out in
        forceDateAsk = false;
        dateDay = today();
        gf.ask(gf.pick("Date night? I already know where I want to go~", "Take me out tonight? I'll pick the place!", "It's a pretty evening... date night?"),
            () -> owner.sendSystemMessage(com.beckytidus.girlfriendmod.util.GirlfriendText.info(com.beckytidus.girlfriendmod.city.DateNight.start(owner))),
            () -> gf.say(gf.pick("Okay, another night then~", "Hmph. Fine. Tomorrow!")));
    }

    // ================================================================ loving you back in your love language

    private void loveBack(ServerPlayer owner, double dist) {
        String love = life.romance().loveLanguage();
        if (love.isEmpty() || life.romance().loveTotal() < 40 || today() == loveBackDay || dist > 5 * 5 || !free() || owner.isSleeping()
            || gf.getMoodLevel() < 40 || timeOfDay() > 12000 || gf.getRandom().nextInt(30) != 0) return;
        loveBackDay = today();
        switch (love) {
            case "touch" -> {
                if (com.beckytidus.girlfriendmod.util.ModSettings.autoScenes && gf.isFollowingOwner() && gf.level().canSeeSky(owner.blockPosition()) && com.beckytidus.girlfriendmod.interaction.Closeness.start(gf, owner, Closeness.HAND) == null) {
                    gf.sayLater(gf.pick("I just wanted to hold your hand~ That's all ♥", "*squeezes your hand* You like this, right? I know you do~"), 40);
                } else {
                    gf.say(gf.pick("C'mere~ *wraps her arms around you* I know you love hugs~", "*sneaks up and hugs you from behind* Got you~ ♥"));
                    life.affectionAuto(owner, "hug");
                }
            }
            case "gifts" -> {
                gf.say(gf.pick("I made you something~ because I know you love little surprises ♥", "*hides something behind her back* Close your eyes~ ...okay, open!"));
                life.giveHandmadeGift(owner);
            }
            case "time" -> gf.ask(gf.pick("Can we just... sit together for a bit? No adventures, just us~ 🥺", "Spend some time with me? I'll cuddle you~"),
                () -> life.affection(owner, "cuddle"), () -> gf.say("Okay... later then. I'm saving you a spot~"));
            default -> {
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
                gf.say(gf.pick("Hey. You're amazing. I mean it. I'm so lucky you're mine ♥", "I'm proud of you, you know that? You're so good to me, good boy~",
                    "Just so you know... you're the best thing that ever happened to me."));
                give(owner, "She tucks a little note into your hand 💌");
            }
        }
        life.diary("I loved him back the way he loves: " + switch (love) {
            case "touch" -> "a big hug.";
            case "gifts" -> "a little present.";
            case "time" -> "time, just us.";
            default -> "sweet words.";
        });
    }
}
