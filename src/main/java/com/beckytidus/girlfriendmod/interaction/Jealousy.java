package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.villager.Villager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Real jealousy. It builds up quietly (villagers, trading, her friends, other girls in chat, ignored texts, long
 * absences) and when it boils over she comes to you and says it to your face: teary, unsure, "am I enough?". You
 * comfort her in chat (or hug her) and she slowly lets herself believe you, then melts completely. Your own words go in
 * her diary and she brings them back up later.
 */
public final class Jealousy {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Jealousy(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    private int meter;
    private String cause = "";
    private long cooldownUntil = -1;
    private String treasured = "";
    private long treasuredDay = -1, recallDay = -1;

    // the confrontation itself
    private boolean confronting;
    private long startedAt;
    private int needed, comfort, hurt, step;
    private final List<String> heard = new ArrayList<>();
    // the melt / afterglow
    private int meltTick = -1;
    private long glowUntil = -1;
    private int villagerSecs, friendSecs, tradeSecs;

    public String save() {
        return "jl.meter=" + meter + "\njl.cause=" + cause + "\njl.cd=" + cooldownUntil + "\njl.words=" + treasured.replace('\n', ' ')
            + "\njl.wordsDay=" + treasuredDay + "\njl.recall=" + recallDay + "\n";
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("jl.")) return false;
        try {
            switch (k) {
                case "jl.meter" -> meter = Integer.parseInt(v);
                case "jl.cause" -> cause = v;
                case "jl.cd" -> cooldownUntil = Long.parseLong(v);
                case "jl.words" -> treasured = v;
                case "jl.wordsDay" -> treasuredDay = Long.parseLong(v);
                case "jl.recall" -> recallDay = Long.parseLong(v);
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    public boolean confronting() {
        return confronting;
    }

    public int meter() {
        return meter;
    }

    /** Calms everything down (tests). */
    public void reset() {
        confronting = false;
        meter = 0;
        meltTick = -1;
    }

    /** Test hook: she boils over right now. */
    public void testConfront(ServerPlayer owner) {
        meter = 100;
        cause = "friend";
        start(owner);
    }

    public String treasured() {
        return treasured;
    }

    /** Something made her jealous. */
    public void bump(int amount, String why) {
        if (confronting || amount <= 0) return;
        meter = Math.min(100, meter + amount);
        if (amount >= 10 || cause.isEmpty()) cause = why;
    }

    private long now() {
        return gf.level().getGameTime();
    }

    private String pet() {
        return life.petName();
    }

    private String he() {
        return gf.getOwnerName();
    }

    // ================================================================ building up (every second)

    void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (!gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) return;
        if (confronting) {
            confrontTick(level, owner, dist);
            return;
        }
        if (now() < glowUntil) afterglow(owner, dist);
        boolean nearVillager = !level.getEntitiesOfClass(Villager.class, owner.getBoundingBox().inflate(3)).isEmpty();
        villagerSecs = nearVillager ? villagerSecs + 1 : Math.max(0, villagerSecs - 1);
        if (villagerSecs > 0 && villagerSecs % 30 == 0) bump(6, "villagers");
        boolean nearFriend = !level.getEntitiesOfClass(FriendEntity.class, owner.getBoundingBox().inflate(4)).isEmpty();
        friendSecs = nearFriend ? friendSecs + 1 : Math.max(0, friendSecs - 1);
        if (friendSecs > 0 && friendSecs % 20 == 0) bump(8, "friend");
        boolean trading = owner.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu;
        tradeSecs = trading ? tradeSecs + 1 : 0;
        if (tradeSecs > 0 && tradeSecs % 15 == 0) bump(5, "villagers");
        // it fades on its own, faster when you're right next to her
        if (gf.tickCount % 600 == 0) meter = Math.max(0, meter - (dist < 6 * 6 ? 3 : 1));
        if (meter >= 75 && now() > cooldownUntil && dist < 16 * 16 && !gf.isInInteraction() && !life.isUpset() && !owner.isSleeping()
            && !gf.isSleeping() && !GirlFriendEntity.ownerBusy(owner)) start(owner);
        recall(owner, dist);
    }

    /** Called every tick, for the melt (heartbeats, hugs, the words coming out one at a time). */
    void fastTick(ServerLevel level) {
        if (meltTick < 0) return;
        if (!(gf.getOwner() instanceof ServerPlayer owner) || owner.level() != gf.level()) {
            meltTick = -1;
            return;
        }
        int t = meltTick++;
        if (t % 18 == 0 && t < 160) {
            float vol = t < 80 ? 0.9f : 0.6f;
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.NEUTRAL, vol, 1.25f);
        }
        if (t % 6 == 0 && t < 200) {
            level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 1.6, gf.getZ(), 2 + (t < 60 ? 3 : 1), 0.45, 0.4, 0.45, 0.0);
            gf.getLookControl().setLookAt(owner);
        }
        if (t < 120 && gf.distanceToSqr(owner) > 1.6 * 1.6 && t % 10 == 0) gf.getNavigation().moveTo(owner, 1.2);
        String pet = pet();
        String last = heard.isEmpty() ? "you love me" : heard.get(heard.size() - 1);
        switch (t) {
            case 0 -> {
                gf.triggerEmote(Emotes.HUG, 120);
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 1200);
                gf.sayUrgent(gf.pick("*her lip trembles... and then she throws herself into your arms and holds on SO tight*",
                    "*breaks down and buries her face in your chest, squeezing you like she'll never let go*",
                    "*crashes into you, arms around your neck, shaking a little*"));
            }
            case 50 -> gf.sayUrgent(gf.pick("I felt that. I really, really felt that, " + pet + "... *presses your hand over her heart* Feel how fast it's going? That's you. That's all you.",
                "*takes your hand and holds it against her chest* Can you feel it? It's racing... you did that. Your words did that.",
                "*whispers into your shoulder* ...I felt it. All the way down. Nobody's ever made me feel this safe."));
            case 110 -> {
                gf.triggerEmote(Emotes.CRY, 40);
                gf.sayUrgent(gf.pick("I'm sorry I got so jealous... I just love you so much it scares me. Like, what if I lost you? I can't even think about it.",
                    "*sniffles and laughs at the same time* Look at me, crying all over you... it's happy crying now, I promise.",
                    "I know it's silly. I know you're mine. Sometimes I just need to hear it... thank you for saying it, " + pet + "."));
            }
            case 170 -> {
                gf.triggerEmote(Emotes.KISS, 40);
                gf.sayUrgent(gf.pick("*kisses you softly* ...\"" + last + "\". I'm keeping that forever. Say it one more time? I just want to hear it again~",
                    "*pulls back just enough to look at you, eyes still wet* ...okay. I believe you. *kisses you* I'm yours too. Only yours.",
                    "*kisses your cheek, then your other cheek, then your lips* Mine. My " + pet + ". Nobody else's. ♥"));
            }
            case 240 -> {
                gf.triggerEmote(Emotes.SWOON, 40);
                gf.say(gf.pick("*keeps holding your hand like she's scared you'll float away* ...I'm not letting go for a while. Deal with it~",
                    "*leans her head on you, all soft and quiet* ...I love you. I love you. Okay I'll stop. ...I love you.",
                    "Can we just stay like this? Just a little longer? 🥺💙"));
                meltTick = -1;
            }
            default -> {
            }
        }
    }

    // ================================================================ the confrontation

    private void start(ServerPlayer owner) {
        confronting = true;
        startedAt = now();
        needed = 6 + (meter > 90 ? 2 : 0);
        comfort = 0;
        hurt = 0;
        step = 0;
        heard.clear();
        gf.getNavigation().moveTo(owner, 1.25);
        gf.triggerEmote(Emotes.CROSS_ARMS, 60);
        gf.setSulkTicks(0);
        String pet = pet();
        gf.sayUrgent(switch (cause) {
            case "villagers" -> gf.pick("Hey. ...Can we talk? Like, actually talk. *won't quite look at you*",
                "*walks right up to you, arms crossed, eyes shiny* We need to talk. Now. Please.");
            case "friend" -> gf.pick("*grabs your sleeve, not playful this time* ...Why were you standing so close to her?",
                "*stands in front of you, blocking your way* I saw you with her. Don't say it was nothing.");
            case "other_girl" -> gf.pick("Who is she? *voice cracking* ...Who is she, " + pet + "?",
                "*stops dead* ...You're talking about another girl. To ME. *her eyes fill up*");
            case "texts" -> gf.pick("I texted you and texted you... and you didn't answer. Were you with someone?",
                "*holding her phone, screen still lit with her unanswered texts* ...Why didn't you write back?");
            case "away" -> gf.pick("You were gone SO long. Where were you? ...Who were you with?",
                "*runs up to you, then stops short* ...You left me alone for ages. Did you even think about me?");
            default -> gf.pick("*walks up to you, quiet* ...Can I be honest? I'm really jealous right now. And it hurts.",
                "*tugs your hand to make you look at her* I need to say something and I need you to listen.");
        });
        life.diary("I got so jealous today I couldn't hold it in anymore. I went and told him.");
    }

    private void confrontTick(ServerLevel level, ServerPlayer owner, double dist) {
        long since = now() - startedAt;
        if (dist > 3 * 3 && dist < 24 * 24) gf.getNavigation().moveTo(owner, 1.2);
        gf.getLookControl().setLookAt(owner);
        // she keeps talking, one line every few seconds, until you say something
        if (comfort == 0 && heard.isEmpty() && since % 60 == 0 && step < 4) {
            String pet = pet();
            gf.sayUrgent(switch (step++) {
                case 0 -> gf.pick("I see how they look at you. I see how YOU look at them. And I just stand there like... am I not enough?",
                    "It's like... everyone gets a piece of you, and I'm just waiting my turn. That's how it feels.",
                    "Am I being crazy? Tell me if I'm being crazy. ...But it doesn't FEEL crazy, " + pet + ".");
                case 1 -> {
                    gf.triggerEmote(Emotes.CRY, 40);
                    yield gf.pick("*wipes her eyes with her sleeve* Sorry. I didn't want to cry. I just... I love you so much, and I'm scared.",
                        "*voice small* What if one day you find someone better? Someone who's not... me?");
                }
                case 2 -> gf.pick("Please say something. *tiny voice* ...Do you still want me? Only me?",
                    "Just tell me the truth. Am I yours? Are you mine?");
                default -> gf.pick("*looks at the ground, waiting*", "*sniffles, still waiting for you to say something*");
            });
            if (step == 3) gf.asks().askNow(owner, "Is it still only me? 🥺", () -> comfort(owner, "only you, always", 3), () -> wounded(owner, "...", 3));
        }
        // ignoring her doesn't make it go away
        if (since > 20 * 180 || dist > 32 * 32) {
            confronting = false;
            cooldownUntil = now() + 24000;
            meter = 40;
            life.startArgument("jealous", owner);
        }
    }

    private static final Pattern GOOD_BIG = Pattern.compile("only (you|u)|you'?re the only|ur the only|nobody else|no one else|noone else|no other (girl|one)|"
        + "i'?m (all )?yours|im (all )?yours|all yours|never leave|not going anywhere|never going anywhere|i choose you|i chose you|"
        + "(you'?re|ur|you are) (more than )?enough|(you'?re|ur|you are) (my )?everything|my whole (world|heart)|marry you|forever|"
        + "i'?d never|i would never|don'?t want anyone|dont want anyone|only want you|only love you|only one i (love|want)|"
        + "you have nothing to worry|nothing to be jealous|they mean nothing|she means nothing|(you'?re|ur) mine and i'?m yours");
    private static final Pattern GOOD = Pattern.compile("i love (you|u)|ily|love you|i'?m sorry|im sorry|sorry baby|my girl|good girl|"
        + "(you'?re|ur|you are) (so )?(beautiful|pretty|gorgeous|perfect|amazing|cute)|i promise|promise|come here|"
        + "i'?m here|im here|it'?s okay|its okay|it'?s ok|don'?t cry|dont cry|i'?ve got you|ive got you|hug|kiss|"
        + "baby|babe|mel|my love|sweetheart|princess|i need you|i miss(ed)? you|you'?re mine|ur mine|💙|❤|♥|💕|🥺");
    private static final Pattern BAD = Pattern.compile("whatever|calm down|you'?re crazy|ur crazy|overreact|so dramatic|being dramatic|stop it|"
        + "shut up|annoying|leave me alone|get over it|not a big deal|chill|relax|who cares|idc|i don'?t care|so what");

    /** Something he said in chat while she's confronting him. Returns true if she took it as part of the talk. */
    public boolean hear(ServerPlayer owner, String raw) {
        if (!confronting) return false;
        String t = raw.toLowerCase(Locale.ROOT);
        int big = count(GOOD_BIG, t), small = count(GOOD, t), bad = count(BAD, t);
        if (bad > 0 && big == 0) {
            wounded(owner, raw, bad * 2);
            return true;
        }
        int pts = big * 3 + Math.min(3, small);
        if (raw.contains("~")) pts++;
        if (raw.length() > 60) pts++; // he took the time to really say it
        if (pts <= 0) {
            gf.sayUrgent(gf.pick("*searches your face* ...that's not what I need to hear right now, " + pet() + ".",
                "...okay but do you still love me? *voice wobbling*", "*sniffles* Just tell me I'm the only one. Please."));
            return true;
        }
        comfort(owner, raw, pts);
        return true;
    }

    /** A hug or a kiss in the middle of it says a lot. */
    public void touched(String id) {
        if (!confronting || !(gf.getOwner() instanceof ServerPlayer owner)) return;
        comfort(owner, id.contains("kiss") ? "*kissed me*" : "*held me*", 3);
    }

    private static int count(Pattern p, String t) {
        var m = p.matcher(t);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    private void comfort(ServerPlayer owner, String words, int pts) {
        if (!confronting) return;
        comfort += pts;
        if (!words.startsWith("*")) heard.add(words.strip());
        String pet = pet();
        gf.getLookControl().setLookAt(owner);
        if (comfort >= needed) {
            melt(owner);
            return;
        }
        float done = comfort / (float) needed;
        if (done < 0.4f) {
            gf.triggerEmote(Emotes.SIGH, 30);
            gf.sayUrgent(gf.pick("*sniffles* ...you mean that? You're not just saying it?", "*looks up at you, eyes still wet* ...say it again. Slower.",
                "*hugs herself* I want to believe you so bad, " + pet + "...", "...really? *tiny voice* Even when I get like this?"));
        } else {
            gf.triggerEmote(Emotes.SHY, 30);
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
            gf.sayUrgent(gf.pick("*her arms uncross, slowly* ...only me? Really really?", "*steps a little closer* Keep talking... it's working. *sniff*",
                "*a tiny smile breaks through the tears* ...you big dummy. Say more.", "*reaches for your hand but doesn't quite take it yet* ...promise?",
                "*wipes her eyes* Okay... okay. I think I'm starting to feel it. Don't stop."));
        }
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 1 + pts / 2, 0.3, 0.2, 0.3, 0.0);
    }

    private void wounded(ServerPlayer owner, String words, int pain) {
        hurt += pain;
        needed += pain;
        gf.triggerEmote(Emotes.CRY, 50);
        gf.sayUrgent(gf.pick("*flinches like you hit her* ...wow. Okay.", "*tears spill over* That's... that's not what I needed you to say.",
            "*turns half away, hugging herself* Do you even care that I'm hurting right now?", "...I'm not being crazy. I'm being SCARED. There's a difference."));
        if (hurt >= 6) {
            confronting = false;
            cooldownUntil = now() + 24000;
            meter = 50;
            life.diary("I told him I was jealous and he brushed me off. I cried in my corner.");
            life.startArgument("jealous", owner);
        }
    }

    private void melt(ServerPlayer owner) {
        confronting = false;
        meter = 0;
        cause = "";
        cooldownUntil = now() + 24000L * 2;
        glowUntil = now() + 9000;
        meltTick = 0;
        gf.asks().cancel(owner, true);
        gf.addAffection(15);
        gf.setMoodLevel(gf.getMoodLevel() + 40);
        gf.addRelationship(3, true);
        life.romance().love("words");
        String best = heard.isEmpty() ? "" : heard.stream().max((a, b) -> Integer.compare(score(a), score(b))).orElse("");
        if (!best.isEmpty()) {
            treasured = best.length() > 120 ? best.substring(0, 120) : best;
            treasuredDay = com.beckytidus.girlfriendmod.util.GameCalendar.day(gf.level());
        }
        life.diary(best.isEmpty() ? "He held me until I stopped crying. I've never felt so loved."
            : "I was so jealous and scared, and he said: \"" + treasured + "\". I melted. I've never felt so loved in my whole life.");
    }

    private static int score(String s) {
        String t = s.toLowerCase(Locale.ROOT);
        return count(GOOD_BIG, t) * 10 + count(GOOD, t) * 3 + Math.min(10, s.length() / 12);
    }

    // ================================================================ after

    private void afterglow(ServerPlayer owner, double dist) {
        if (meltTick >= 0 || dist > 8 * 8 || gf.getRandom().nextInt(70) != 0 || gf.isInInteraction()) return;
        String pet = pet();
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
        gf.say(gf.pick("*holds your hand a little tighter than usual* ...still thinking about what you said, " + pet + ".",
            "*keeps glancing at you and smiling* Hehe. Nothing~ just... you.", "*hugs your arm* My " + pet + ". Only mine. ♥",
            "Thank you for not getting mad at me earlier... you're so good to me.", "*rests her head on your shoulder* My heart still hasn't calmed down. Your fault~"));
    }

    /** Days later, she brings your words back up. */
    private void recall(ServerPlayer owner, double dist) {
        if (treasured.isEmpty() || dist > 6 * 6 || gf.isInInteraction() || gf.getRandom().nextInt(400) != 0) return;
        long d = com.beckytidus.girlfriendmod.util.GameCalendar.day(gf.level());
        if (d <= treasuredDay || d - recallDay < 3) return;
        recallDay = d;
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
        String line = gf.pick("You know what I think about at night? When you told me \"" + treasured + "\". Every time. 🥺💙",
            "*quietly* ...\"" + treasured + "\". I still have it memorized. Just so you know~",
            "Remember when I got all jealous and you said \"" + treasured + "\"? I think that's when I knew you were it for me.");
        if (gf.getRandom().nextInt(3) == 0) PhoneServer.textFromHer(owner, gf, line);
        else gf.say(line);
    }
}
