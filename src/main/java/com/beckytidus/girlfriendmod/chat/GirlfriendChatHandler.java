package com.beckytidus.girlfriendmod.chat;

import com.beckytidus.girlfriendmod.dialogue.DelayedChatReply;
import com.beckytidus.girlfriendmod.dialogue.DialogueData;
import com.beckytidus.girlfriendmod.dialogue.FollowUps;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

public final class GirlfriendChatHandler {
    private static final double RESPONSE_RANGE = 24.0;
    /** Unprompted replies are rate limited so she doesn't answer every single message. */
    private static final int REPLY_COOLDOWN_TICKS = 30;
    private static final Pattern AFFECTION = Pattern.compile("(?<![a-z])(i love you|ily|love you|<3|i missed you|you're cute|youre cute)(?![a-z])");
    private static final Map<UUID, Integer> LAST_REPLY = new WeakHashMap<>();
    private static final Pattern YES = Pattern.compile("^(yes+|yeah+|yea|yep|yup|sure|ok(ay)?|of course|ofc|let'?s (do it|go)|come here|y)\\b");
    private static final Pattern OTHER_GIRL = Pattern.compile("\\b(other girls?|another girl|this girl|that girl|some girl|a girl at|my ex|she'?s (so )?(cute|pretty|hot)|i met a girl|her friend is cute)\\b");
    /** He's sad: she comes to hold him (and checks on him later). */
    public static final Pattern SAD = Pattern.compile("\\b(i'?m (so |really |kinda |pretty )?(sad|down|depressed|stressed|upset|lonely|not ok(ay)?|crying|hurting)|i feel (so |really )?(sad|down|bad|awful|terrible|lonely|empty|like crying)|(bad|rough|hard|terrible|awful|shit(ty)?) day|i want to cry|not doing (so )?(well|good|great)|i'?m having a hard time|everything sucks)\\b");
    private static final Pattern BUCKET = Pattern.compile("\\b(bucket ?list)\\b");
    private static final Pattern NO = Pattern.compile("^(no+|nope|nah|not now|later|maybe later|n)\\b");

    private GirlfriendChatHandler() {
    }

    public static void register() {
        ServerMessageEvents.CHAT_MESSAGE.register(GirlfriendChatHandler::onChatMessage);
    }

    private static void onChatMessage(PlayerChatMessage message, ServerPlayer sender, ChatType.Bound params) {
        String content = message.signedContent().toLowerCase(Locale.ROOT).trim();
        if (content.isEmpty()) return;
        com.beckytidus.girlfriendmod.util.BuildPeace.markChat(sender);
        // she's confronting him about being jealous: everything he says goes to her
        for (GirlFriendEntity hurt : sender.level().getEntitiesOfClass(GirlFriendEntity.class, sender.getBoundingBox().inflate(RESPONSE_RANGE),
            g -> g.isOwnedBy(sender) && g.life().jealousy().confronting())) {
            String raw = message.signedContent();
            sender.level().getServer().execute(() -> hurt.life().jealousy().hear(sender, raw));
            return;
        }
        if (OTHER_GIRL.matcher(content).find()) {
            for (GirlFriendEntity g : sender.level().getEntitiesOfClass(GirlFriendEntity.class, sender.getBoundingBox().inflate(RESPONSE_RANGE), g -> g.isOwnedBy(sender)))
                sender.level().getServer().execute(() -> g.life().jealousy().bump(30, "other_girl"));
        }
        if (SAD.matcher(content).find()) {
            for (GirlFriendEntity g : sender.level().getEntitiesOfClass(GirlFriendEntity.class, sender.getBoundingBox().inflate(RESPONSE_RANGE * 2), g -> g.isOwnedBy(sender)))
                sender.level().getServer().execute(() -> g.life().sweet().comfort(sender));
        }
        if (BUCKET.matcher(content).find()) {
            for (GirlFriendEntity g : sender.level().getEntitiesOfClass(GirlFriendEntity.class, sender.getBoundingBox().inflate(RESPONSE_RANGE), g -> g.isOwnedBy(sender))) {
                sender.level().getServer().execute(() -> {
                    g.giveToOwner(g.life().sweet().bucketBook());
                    g.say(g.pick("*hands you our little book* Here's our bucket list~ " + g.life().sweet().doneCount() + " done so far! 💕", "Our bucket list! *flips it open* Let's do the next one soon~"));
                });
                return;
            }
        }
        if (content.contains("sorry") || content.contains("forgive me") || content.contains("apologi")) {
            for (GirlFriendEntity upset : sender.level().getEntitiesOfClass(GirlFriendEntity.class, sender.getBoundingBox().inflate(RESPONSE_RANGE),
                g -> g.isOwnedBy(sender) && (g.isSulking() || g.life().isUpset()))) {
                sender.level().getServer().execute(() -> upset.makeUp("sorry"));
                return;
            }
        }
        List<GirlFriendEntity> nearby = sender.level().getEntitiesOfClass(
            GirlFriendEntity.class,
            sender.getBoundingBox().inflate(RESPONSE_RANGE),
            g -> g.isOwnedBy(sender) && !g.isSulking()
        );
        if (nearby.isEmpty()) return;

        // Talking to one girlfriend by name only gets her attention.
        GirlFriendEntity gf = nearby.stream()
            .filter(g -> !g.getPlayerCustomName().isEmpty() && Pattern.compile("(?<![a-z])" + Pattern.quote(g.getPlayerCustomName().toLowerCase(Locale.ROOT)) + "(?![a-z])").matcher(content).find())
            .findFirst()
            .orElseGet(() -> nearby.stream().min(Comparator.comparingDouble(g -> g.distanceToSqr(sender))).orElseThrow());
        boolean addressed = !gf.getPlayerCustomName().isEmpty() && content.contains(gf.getPlayerCustomName().toLowerCase(Locale.ROOT));

        // she asked for something (craving): a yes / no answers her
        if (!gf.getPendingAsk().isEmpty()) {
            if (YES.matcher(content).find()) {
                sender.level().getServer().execute(() -> gf.getCraving().accept(sender));
                return;
            }
            if (NO.matcher(content).find()) {
                sender.level().getServer().execute(() -> gf.getCraving().decline());
                return;
            }
        }

        // she asked you something: a short yes / no answers her question (unless her talking brain is waiting on it)
        String question = gf.recentQuestion();
        long talkNow = com.beckytidus.girlfriendmod.util.GameCalendar.day((net.minecraft.server.level.ServerLevel) gf.level()) * 24000L
            + gf.level().getOverworldClockTime() % 24000L;
        boolean brainWaiting = !com.beckytidus.girlfriendmod.talk.Mind.of(gf.getUUID()).pending(talkNow).isEmpty();
        if (!brainWaiting && !question.isEmpty() && content.split("\\s+").length <= 4) {
            boolean yes = YES.matcher(content).find();
            boolean no = !yes && NO.matcher(content).find();
            if (yes || no) {
                gf.clearQuestion();
                String reply = FollowUps.answer(gf, question, yes);
                sender.level().getServer().execute(() -> gf.triggerEmote(yes ? com.beckytidus.girlfriendmod.anim.Emotes.HAPPY : com.beckytidus.girlfriendmod.anim.Emotes.NOD, 24));
                DelayedChatReply.schedule(sender, gf, reply);
                return;
            }
        }

        // trips together: "let's go on a trip to the beach", "let's go home"
        {
            com.beckytidus.girlfriendmod.interaction.Trips.Kind trip = com.beckytidus.girlfriendmod.interaction.Trips.wanted(content);
            if (trip != null) {
                sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().trips().plan(sender, trip)));
                return;
            }
            if (gf.life().trips().onTrip() && content.matches(".*\\b(go home|going home|head home|end the trip|trip is over|lets go back|let's go back)\\b.*")) {
                sender.level().getServer().execute(() -> gf.life().trips().goHome(sender));
                return;
            }
        }
        // "call me a good boy"
        if (content.matches(".*\\b(call me (a |your )?good boy|am i (a |your )?good boy|say (i'?m|im) (a |your )?good boy|good boy\\?|who'?s (a |your )?good boy)\\b.*")) {
            sender.level().getServer().execute(() -> {
                gf.say(gf.pick("You're a good boy~ *pats your head*", "Who's my good boy? You are~", "Such a good boy. *smiles up at you*", "Good boy. ...why are you grinning like that? Hehe.",
                    "*boops your nose* Good boy~", "The best boy. My good boy.", "Mhm. Good boy. Now come here.", "*ruffles your hair* Gooood boy~"));
                gf.setExpression(com.beckytidus.girlfriendmod.entity.GirlFriendEntity.FACE_BLUSH, 80);
            });
            return;
        }
        // making out: standing anywhere, or leaning over the seats when you're sitting together
        if (content.matches(".*\\b(make ?out|making out|makeout|kiss me (properly|for real|like you mean it|the way i like it|how i like it)|come (here and )?kiss me|let'?s kiss)\\b.*")) {
            sender.level().getServer().execute(() -> com.beckytidus.girlfriendmod.interaction.Makeout.start(gf, sender));
            return;
        }
        // big days: our love tree, her birthday, the scrapbook, fireworks
        if (content.matches(".*\\bplant\\b.*\\btree\\b.*|.*\\blove tree\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().bigDays().plantTree(sender)));
            return;
        }
        if (content.matches(".*\\bhappy (birthday|bday)\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().bigDays().wishHappyBirthday(sender)));
            return;
        }
        if (content.matches(".*\\bwhen'?s your birthday\\b.*|.*\\byour birthday\\b.*\\?.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent("My birthday's " + gf.life().bigDays().herBirthdayText() + "!! 🎂 Write it down~ hehe"));
            return;
        }
        if (content.matches(".*\\bour map\\b.*|.*\\bmap of (our|the) places\\b.*|.*\\bplaces we'?ve been\\b.*")) {
            sender.level().getServer().execute(() -> {
                gf.giveToOwner(gf.life().bigDays().ourMap(sender));
                gf.sayUrgent("*unrolls a map* I marked every place we've been together~ 🗺️💕 Hang it on our wall?");
            });
            return;
        }
        if (content.matches(".*\\bscrap ?book\\b.*|.*\\bour memories\\b.*")) {
            sender.level().getServer().execute(() -> {
                gf.giveToOwner(gf.life().bigDays().scrapbook(sender));
                gf.sayUrgent("*hands you a little book* I've been keeping a scrapbook of us~ 📖💕");
            });
            return;
        }
        if (content.matches(".*\\b(fireworks?)\\b.*") && content.matches(".*\\b(watch|show|let'?s|light|set off)\\b.*")) {
            sender.level().getServer().execute(() -> gf.life().bigDays().startFireworks((net.minecraft.server.level.ServerLevel) gf.level(), sender, false));
            return;
        }
        // matching outfits
        if (content.matches(".*\\b(matching|couple'?s?) (outfits?|clothes|shirts?)\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().cozy().sewMatching(sender)));
            return;
        }
        // your jacket: "wear my jacket" / "can I have my jacket back"
        if (content.matches(".*\\bjacket\\b.*") && content.matches(".*\\b(back|return|give it back|give me my|can i have my|want my)\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.returnHisJacket()));
            return;
        }
        if (content.matches(".*\\b(wear|take|have|put on|borrow|here'?s|here is)\\b.*\\bmy jacket\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.wearHisJacket()));
            return;
        }
        // a photoshoot: "let's do a photoshoot", "photo shoot?"
        if (content.matches(".*\\b(photo ?shoot|model for me|pose for me)\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().photoshoot().start(sender)));
            return;
        }
        // skating together at the rink
        if (content.matches(".*\\b(skate with me|let'?s (go )?skat\\w*|ice ?skat\\w*|go skating|wanna skate)\\b.*")) {
            sender.level().getServer().execute(() -> {
                var o = com.beckytidus.girlfriendmod.city.Districts.origin(sender.level().getServer(), "sports");
                boolean there = o != null && com.beckytidus.girlfriendmod.city.SportsPark.rink(o).inflate(6).contains(sender.position());
                if (!there) {
                    gf.sayUrgent(gf.pick("Ice skating?! Yes! Take me to the rink at the sports park~", "I've always wanted to skate with you. The ice arena at the sports park, let's go!"));
                    return;
                }
                String why = com.beckytidus.girlfriendmod.interaction.Closeness.start(gf, sender, com.beckytidus.girlfriendmod.interaction.Closeness.SKATE);
                if (why != null) gf.sayUrgent(why);
            });
            return;
        }
        // shopping: the list of shops (and she gets a little flustered)
        if (content.matches(".*\\b(let'?s go shopping|take you shopping|go shopping|wanna go shopping|buy you something|shopping spree|spoil you)\\b.*")) {
            sender.level().getServer().execute(() -> {
                gf.sayUrgent(gf.pick("Shopping? With you? *tries not to look too excited* ...You don't have to buy me anything, okay? Just looking.",
                    "Hmm, okay, but I'm paying for my own things. ...Probably.", "*eyes light up, then she shakes her head* No spoiling me. ...Maybe a little."));
                com.beckytidus.girlfriendmod.shop.ShopServer.directory(sender);
            });
            return;
        }
        // holding hands, carrying her, piggyback rides
        {
            int close = -1;
            if (content.matches(".*\\b(hold (my|your|hands)|hold hands|take my hand|gimme your hand|give me your hand|wanna hold hands|holding hands)\\b.*")) close = com.beckytidus.girlfriendmod.interaction.Closeness.HAND;
            else if (content.matches(".*\\b(piggy ?back|hop on my back|get on my back|jump on my back)\\b.*")) close = com.beckytidus.girlfriendmod.interaction.Closeness.PIGGYBACK;
            else if (content.matches(".*\\b(princess carry|carry you|let me carry|pick you up|i'?ll carry|bridal carry|sweep you off)\\b.*")) close = com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS;
            else if (gf.getCloseness() != 0 && content.matches(".*\\b(let go|put you down|get down|hop off|you can get down)\\b.*")) close = 0;
            if (close >= 0) {
                int mode = close;
                sender.level().getServer().execute(() -> {
                    if (mode == 0) com.beckytidus.girlfriendmod.interaction.Closeness.stop(gf, sender, true);
                    else {
                        String why = com.beckytidus.girlfriendmod.interaction.Closeness.start(gf, sender, mode);
                        if (why != null) gf.sayUrgent(why);
                    }
                });
                return;
            }
        }
        if (content.matches(".*\\b(sunset spot|spot for sunsets|spot for the sunset|our sunset)\\b.*") && content.matches(".*\\b(this|here|our|is)\\b.*")) {
            sender.level().getServer().execute(() -> gf.setSunsetSpot(sender));
            return;
        }
        if (content.matches(".*\\b(mining trip|go mining|go mine|go on a mining)\\b.*")) {
            sender.level().getServer().execute(() -> gf.sayUrgent(gf.life().chores().startTrip()));
            return;
        }
        {
            String low2 = content;
            sender.level().getServer().execute(() -> gf.life().romance().onWords(sender, low2));
            if (gf.life().romance().isBadDay() && low2.matches(".*\\b(are you ok|you ok|you okay|are you okay|whats wrong|what's wrong|are you alright|you alright|what happened|are you sad)\\b.*")) return;
        }
        if (content.contains("where") && content.matches(".*where.{0,6} (my|the|our|all my|all the|all our) .*")) {
            sender.level().getServer().execute(() -> {
                String found = gf.life().extras().findItem(content);
                if (found != null) gf.sayUrgent(found);
            });
            if (content.matches(".*where.{0,6} (my|the|our|all my|all the|all our) [a-z _]+\\??")) return;
        }

        // "where are we": she says (the place, or the land and roughly where) - it used to be "That's a mystery~"
        if (com.beckytidus.girlfriendmod.util.GirlfriendText.WHERE_ARE_WE.matcher(content).matches()) {
            sender.level().getServer().execute(() -> gf.sayReply(whereWeAre(gf, sender)));
            LAST_REPLY.put(gf.getUUID(), sender.level().getServer().getTickCount());
            return;
        }

        // "take a selfie": she takes one of you two (it used to get a line about her phone)
        if (com.beckytidus.girlfriendmod.util.GirlfriendText.SELFIE.matcher(content).matches()) {
            sender.level().getServer().execute(() -> {
                if (gf.isInInteraction() || gf.distanceTo(sender) > 8 || gf.level() != sender.level()) {
                    gf.sayReply(gf.pick("Come here first, silly~ I want us both in it!", "Get over here and we'll take one~"));
                    return;
                }
                gf.sayReply(gf.pick("Selfie time~ squeeze in! *holds the phone up*", "Okay okay, smile! 3... 2... 1~", "Ooh yes, get close~ *leans her head on your shoulder*"));
                com.beckytidus.girlfriendmod.interaction.SceneActions.selfie(gf, sender, "Us~ ");
            });
            LAST_REPLY.put(gf.getUUID(), sender.level().getServer().getTickCount());
            return;
        }

        String command = DialogueData.commandIn(content);
        if (command != null && (addressed || nearby.size() == 1)) {
            boolean wantFollow = "follow".equals(command);
            if (gf.isFollowingOwner() != wantFollow) {
                sender.level().getServer().execute(gf::toggle);
                return;
            }
            // already doing it: she says so (instead of an answer to something else)
            sender.level().getServer().execute(() -> gf.sayReply(wantFollow
                ? gf.pick("I'm right here~ not going anywhere.", "Already right behind you, silly~", "Lead the way, I'm with you.")
                : gf.pick("I'm staying put~ come back for me, okay?", "Not moving an inch. Promise~", "Still here, waiting for you~")));
            return;
        }

        int now = sender.level().getServer().getTickCount();
        boolean affectionate = AFFECTION.matcher(content).find();
        Integer last = LAST_REPLY.get(gf.getUUID());
        // she answers everything you say to her; only rapid-fire messages get folded into one answer
        if (!addressed && !affectionate && last != null && now - last < REPLY_COOLDOWN_TICKS && nearby.size() > 1) return;

        float roll = sender.level().getRandom().nextFloat();
        if (gf.roleplay().active()) {
            String rp = gf.roleplay().reply(content, roll);
            if (rp != null) {
                if (!rp.isEmpty()) {
                    LAST_REPLY.put(gf.getUUID(), now);
                    DelayedChatReply.schedule(sender, gf, rp);
                }
                return;
            }
        }
        LAST_REPLY.put(gf.getUUID(), now);
        String raw = message.signedContent();
        sender.level().getServer().execute(() -> {
            com.beckytidus.girlfriendmod.talk.Brain.Reply reply = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, sender).reply(raw, false);
            if (reply.isEmpty()) return;
            int emote = com.beckytidus.girlfriendmod.anim.Emotes.byName(reply.emote);
            if (emote != com.beckytidus.girlfriendmod.anim.Emotes.NONE && !gf.isInInteraction()) gf.triggerEmote(emote, 30);
            if (reply.mood != 0) gf.setMoodLevel(gf.getMoodLevel() + reply.mood);
            if (reply.affection > 0) gf.addAffection(reply.affection);
            if (reply.emote.equals("shy")) gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
            DelayedChatReply.scheduleTyped(sender, gf, reply.joined());
        });
    }


    /** Where you two are, the way she'd say it. */
    static String whereWeAre(com.beckytidus.girlfriendmod.entity.GirlFriendEntity gf, ServerPlayer p) {
        var server = p.level().getServer();
        net.minecraft.core.BlockPos at = p.blockPosition();
        String place = com.beckytidus.girlfriendmod.city.Here.placeAt(server, at);
        if (place != null) {
            String name = com.beckytidus.girlfriendmod.city.Here.nameOf(place);
            return gf.pick("We're at " + name + "~", "This is " + name + "! *looks around happily*", name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + name.substring(1) + ", silly~ with you.");
        }
        String dim = p.level().dimension().toString();
        if (dim.contains("the_nether")) return gf.pick("The Nether. It's way too hot... stay close to me.", "We're in the Nether! Let's not stay long, okay?");
        if (dim.contains("the_end")) return gf.pick("The End... it's so quiet out here. Hold my hand.", "We're in the End! Don't fall off anything, please.");
        String biome = ((net.minecraft.server.level.ServerLevel) p.level()).getBiome(at).getRegisteredName();
        biome = biome.substring(biome.indexOf(':') + 1).replace('_', ' ');
        String around = "around " + at.getX() + ", " + at.getZ();
        return gf.pick("Somewhere in the " + biome + ", " + around + "~ wherever it is, I'm with you.",
            "Out in the " + biome + "! " + around.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + around.substring(1) + ", if you need it.",
            "The " + biome + "~ (" + at.getX() + ", " + at.getZ() + ") Pretty, isn't it?");
    }
}
