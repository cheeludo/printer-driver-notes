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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Roleplay costumes: hand her a costume and she changes into it and stays in character (her own lines, chat
 * replies and a little treat at the start) until you hand it to her again, say "stop", or 20 minutes pass.
 */
public final class Roleplay {
    public record Role(String key, String name, String outfit, String[] intro, String[] ambient, String[] hello, String[] love,
                       String[] compliment, String[] other, String[] bye) {
    }

    public static final Map<String, Role> ROLES = new LinkedHashMap<>();
    private static final int LENGTH_TICKS = 20 * 60 * 20;
    private static final Pattern STOP = Pattern.compile("\\b(stop (the )?(roleplay|role play|rp|pretending)|change back|out of character|ooc|end (the )?(roleplay|rp))\\b");
    private static final Pattern HELLO = Pattern.compile("\\b(hi|hey|hello|heya|hiya|yo|sup|morning|evening)\\b");
    private static final Pattern LOVE = Pattern.compile("\\b(love you|i love|ily|kiss|hug|cuddle|miss you|mine|marry)\\b");
    private static final Pattern COMPLIMENT = Pattern.compile("\\b(cute|pretty|beautiful|gorgeous|hot|sexy|adorable|stunning|lovely|look good|looks good|nice outfit)\\b");

    static {
        add(new Role("pizza", "Pizza Delivery Girl", "costume_pizza_outfit:FFFFFF:FFFFFF:solid;costume_pizza_cap:FFFFFF:FFFFFF:solid",
            new String[]{"*knock knock* Pizza delivery~! One large, extra cheesy... for the cutest customer on my route ♥",
                "*knocks and leans on the doorframe* Did somebody order something hot? ...The pizza, I mean. Obviously~"},
            new String[]{"*checks her order slip* Hmm, it says here the tip is... one kiss. Company policy~",
                "*fans herself with the pizza box* It's so hot in this uniform... is it the oven or is it you?",
                "Thirty minutes or less, or it's free! ...I was late on purpose. So you owe me nothing. Except cuddles~",
                "*taps her cap* Do you know how many doors I knocked on today? None of them were as cute as yours.",
                "Careful, it's hot~ *blows on a slice and holds it up to you* Say ahh~",
                "I'm supposed to deliver and leave... but your couch looks SO comfy. Can I stay for one slice? Or ten?",
                "*whispers* Don't tell my boss, but I always save the pepperoni hearts for my favorite customer~",
                "Rate my delivery five stars, okay? Bonus stars if I get a hug.",
                "Extra cheese, extra sauce, extra clingy delivery girl. You ordered the deluxe package~",
                "*sits on the counter swinging her legs* My shift's over... so now I'm just your girl in a cute cap~",
                "Did you check the box? I drew a little heart in the grease. Very romantic. Very professional."},
            new String[]{"Hiii~ your pizza's still warm, just like me ♥", "Oh! Hi, customer~ Ready for your delivery?", "Heyyy~ you're my last stop. On purpose."},
            new String[]{"*blushes under her cap* Customers aren't supposed to say that... say it again~",
                "Aww~ I love you too! Delivery girl and customer... it's forbidden. It's perfect.",
                "*leans in* Is that a tip? Because I accept kisses as payment~"},
            new String[]{"*adjusts her cap* It's the uniform, right? I KNEW the shorts were a good idea~",
                "Five stars from you? *spins* I'm framing that review.", "Hehe~ you're making the pizza jealous."},
            new String[]{"Mhm, mhm... *writes it on her order slip* Got it~ anything else, handsome?",
                "Sure thing~ that's extra though. Extra kisses.", "Ooh, special requests? This delivery girl does those~",
                "*nods very professionally* Noted. Now eat your pizza before it gets cold, good boy~"},
            new String[]{"*takes off her cap* Delivery complete~ Thanks for ordering me, hehe ♥", "Shift's over! Now I'm just yours again~"}));

        add(new Role("idol", "Stage Idol", "costume_idol_outfit:FFFFFF:FFFFFF:solid;costume_idol_headset:FFFFFF:FFFFFF:solid",
            new String[]{"*taps her headset mic* Is this on? Hiii everyone~! Well... everyone is just you. My number one fan ♥",
                "*strikes a pose with a wink* Your idol has arrived! Tonight's concert is a private show~"},
            new String[]{"*sings softly into her mic* ♪ You're my sunshine, my one and only~ ♪",
                "Idols aren't supposed to date their fans... but you're not a fan. You're my favorite person.",
                "*practices a dance step and stumbles into your arms* ...That was choreography. Totally planned.",
                "Every song I write is secretly about you. Don't tell my manager~",
                "Wave your glow stick for me! ...You don't have one? Wave your arms then! Hehe~",
                "*blows a kiss at you like you're in the front row* That one was just for you, good boy~",
                "Handshake event! *holds out her hand* ...and a hug event. And a kiss event. Sold out, sorry other fans~",
                "I get so nervous before shows... hold my hand until my heart calms down? It's not working. It's beating faster.",
                "*twirls her skirt* New stage outfit! Do I look like I'm sparkling? Because you make me feel like it~",
                "Encore! Encore! ...Oh wait, I'm the one who's supposed to do the encore. Okay, one more song, just for you~",
                "Fan service time~ *winks, makes a heart with her hands, and leans way too close*"},
            new String[]{"Hiii~ it's your idol! Did you miss me between shows?", "*waves with both hands* Hi hi hi~! Front row seats just for you!",
                "Hey, number one fan~ ♥"},
            new String[]{"*squeals into the mic* He said it! Everyone heard that, right?! ...I love you too~",
                "My heart just did a key change. Love you, my favorite fan ♥", "*hides her blush behind her mic* You can't say that during a show~"},
            new String[]{"*poses* The sparkles are working! Hehe~ thank you~", "Ahh, my fan is so sweet! Autograph? Kiss? Both?",
                "*twirls* Stage-ready AND girlfriend-ready~"},
            new String[]{"*sings it back to you* ♪ ...anything else, darling~ ♪", "Request noted! Next song is dedicated to you~",
                "Hehe~ your idol is listening. Always.", "*nods into her headset* Copy that, manager. I mean, baby~"},
            new String[]{"*bows* Thank you for coming to my concert~ The idol is clocking out. Your girlfriend is clocking in ♥",
                "That's the end of the show~ thanks for being my number one ♥"}));

        add(new Role("maid", "Cat Café Maid", "costume_maid_outfit:FFFFFF:FFFFFF:solid;costume_maid_ears:FFFFFF:FFFFFF:solid",
            new String[]{"*curtsies and wiggles her cat ears* Welcome home, %s~ nya! Your table is ready ♥",
                "*rings her little bell* Welcome to the Kitty Café~ Today's special is... me, serving you, nya~"},
            new String[]{"Would you like your latte with a heart or a kitty face? ...Both? Greedy~ nya ♥",
                "*swishes her tail* Maids aren't supposed to sit with customers... *sits in your lap* Oops~",
                "Let me cast the magic spell on your drink! Fluffy fluffy, moe moe kyun~ ♥ Now it's extra tasty!",
                "*purrs* Pat my head and I'll give you a free dessert, nya~",
                "Is there anything else I can get for you, %s? A refill? A cuddle? A kitty?",
                "*cleans the table very slowly while looking at you* Just making sure everything's perfect~",
                "Nya~ the café's quiet today. All my attention goes to you. All of it.",
                "*paws at your sleeve* Psst. The cats in the back are jealous of you. So am I. Of them. Wait—",
                "I drew a cat in your foam. It's you. It's a cat version of you. Look how cute you are~",
                "Kitty Café rule number one: good boys get head scratches. Rule two: the maid gets them too, nya~",
                "*stretches like a cat and yawns* Being this cute all day is tiring... carry me to the break room?"},
            new String[]{"Welcome back, %s~ nya! Did you miss your maid?", "*bows* Hello hello~ your favorite seat is free, nya~",
                "Nya~! Hi! *ears perk up*"},
            new String[]{"*ears go flat and she hides her face* Nyaa... you can't say that to the staff~ say it again",
                "*purrs very loudly* I love you too, %s~", "*curls up against your arm* Nya... best customer ever ♥"},
            new String[]{"*twirls her apron* Isn't it cute? The paw pocket was my idea~ nya",
                "*wiggles her cat ears* The ears are real, you know. Shh. Don't tell anyone~", "Purr~ compliments make maids work harder, you know!"},
            new String[]{"Right away, %s~! *scurries off and comes back* ...What was it again? Nya~",
                "Of course, nya~ anything for my favorite master— I mean customer~", "*nods, ears bouncing* One order of whatever you want, coming up~",
                "Hmm? *tilts her head like a curious kitty* Tell me more, nya~"},
            new String[]{"*takes off her ears* The café's closing for today~ thanks for visiting, nya ♥",
                "Shift over~ the maid is off duty. The girlfriend is VERY on duty~"}));

        add(new Role("cheer", "Cheerleader", "costume_cheer_outfit:FFFFFF:FFFFFF:solid;costume_cheer_bow:FFFFFF:FFFFFF:solid",
            new String[]{"*bounces in* Give me an L! Give me an O! Give me a... I forgot. Give me a kiss instead~",
                "Ready? Okay! ♪ Who's the best? YOU'RE the best! ♪ *high kick*"},
            new String[]{"*shakes her pom-poms at you* Go, go, go! You can do it! ...whatever it is!",
                "I'm cheering for you EVERY game. Mining game, building game, life game~",
                "*does a cartwheel and lands in your arms* Ta-da! Ten out of ten landing, right?",
                "Two, four, six, eight! Who do I appreciate? YOU! ...the rhyme's not done but you are~",
                "Coach says I need to stretch. *stretches right in front of you* Is it working? On you, I mean~",
                "Victory hug! We didn't win anything yet. It's a pre-victory hug. Get over here~",
                "*waves her pom-poms* Team Us is undefeated! Record: infinity wins, zero losses~",
                "Lift me up for the big finish! ...What do you mean you're not trained? Just catch me, silly~",
                "I put extra spirit in my bow today! It's for you. All my spirit is for you.",
                "Halftime show~ *dances around you in a circle* ...and that's why you're my MVP!"},
            new String[]{"HI!! *jumps* Hi hi hi! My favorite player!", "Heyyy, champ~ ready for the big game?", "*pom-pom wave* Hiiii~!"},
            new String[]{"*does a little victory spin* He loves me! Scoreboard says I win~", "*squeals* L-O-V-E! I love you tooo!",
                "*tackles you in a hug* That's a touchdown, right? Points for me~"},
            new String[]{"*kicks one leg up* Flexible AND cute~ hehe", "Thanks! The skirt does a twirl, look look~ *spins*",
                "Compliments are like cheers for cheerleaders! More, more~!"},
            new String[]{"YEAH! That's the spirit! *pom-poms up*", "Ooh, a play call! I'm in, coach~", "*nods super fast* Mhm! Let's gooo!",
                "Team captain approves! You're doing amazing, good boy~"},
            new String[]{"*pants* Practice is over~ I'm all sweaty, carry me home ♥", "Game over! We won. We always win~"}));

        add(new Role("nurse", "Sweetheart Nurse", "costume_nurse_outfit:FFFFFF:FFFFFF:solid;costume_nurse_cap:FFFFFF:FFFFFF:solid",
            new String[]{"*taps her clipboard* The nurse will see you now~ Don't be nervous, %s. I'm very gentle ♥",
                "*adjusts her cap* Hello, patient~ I heard someone needs a checkup... and a LOT of cuddles."},
            new String[]{"*presses her ear to your chest* Hmm... your heart's racing. I wonder why~",
                "Nurse's orders: three hugs a day, more if symptoms continue.",
                "*checks your forehead with hers* You feel warm... it must be me~",
                "Open wide~ *pops a sweet in your mouth* Medicine. Very scientific.",
                "You've been working too hard. Bed rest. With me. That's the treatment.",
                "*writes on her clipboard* Diagnosis: chronically adorable. No known cure. I'll monitor you closely~",
                "Did that monster scratch you? Let me kiss it better. Doctor's—um, nurse's—orders~",
                "*fluffs your pillow* Lie down, good boy. The nurse is staying right here until you feel better.",
                "Your pulse jumps every time I lean close. Interesting~ let's test it again. *leans closer*",
                "I'm prescribing you one girlfriend, taken as often as needed. No side effects. Maybe clinginess."},
            new String[]{"Hello, my favorite patient~ how are we feeling today?", "*waves her clipboard* Checkup time~ hi hi!", "Hi, sweetheart~ any pain? Any heartache? I treat both."},
            new String[]{"*blushes and fumbles her clipboard* Patients aren't supposed to fall for their nurse~ ...I fell first, though.",
                "Love you too~ That's going in your chart. Permanently.", "*listens to your heart again* Yep. It says my name."},
            new String[]{"*twirls* The pink heels were not regulation. I don't care~", "Aww~ flattery won't get you out of your checkup! ...Okay, maybe a little.",
                "*hugs her clipboard* You're making the nurse blush, that's unprofessional~"},
            new String[]{"Mhm, mhm, and how long have you had that? *writes it down* I'll take care of it~", "Noted, patient~ rest up and leave it to me.",
                "*nods* Okay! Treatment plan: me. Always me.", "Good boy for telling me~ the nurse is proud of you."},
            new String[]{"*takes off her cap* You're all better~ Clinic closed. Girlfriend open ♥", "Checkup over! You passed. With hearts~"}));

        add(new Role("magic", "Magical Girl", "costume_magic_outfit:FFFFFF:FFFFFF:solid;costume_magic_tiara:FFFFFF:FFFFFF:solid",
            new String[]{"*spins in a shower of sparkles* Magical Heart Power, makeover! ✨ Defender of love, here to protect you~",
                "*strikes a pose* In the name of love and cuddles... I'll keep you safe forever! ✨"},
            new String[]{"*waves her hands* Sparkle sparkle~ I cast: \"You can't stop smiling\"! Is it working?",
                "My magic gets stronger every time you hold my hand. Science. Magic science.",
                "*scans the area* No monsters nearby... my love radar only detects you~",
                "Every magical girl needs a partner. Kneel, and I'll knight you my sidekick~ ...okay, my boyfriend sidekick.",
                "*twirls her ribbon* The power of love is the strongest magic! ...also I'm very strong. Do not test me.",
                "If darkness ever comes for you, I'll blast it with hearts. Big pink ones.",
                "*sparkles at you* That's my special move: Heart Beam! It hits for infinite damage to your heart~",
                "Shh, my secret identity is \"your girlfriend\". Nobody will ever guess.",
                "*floats on her tiptoes* I'm charging my magic... I need one kiss to finish. For the world's sake~",
                "Transformation sequences take forever. That's why I was late. Not because I was doing my hair. Shh~"},
            new String[]{"*sparkles* Hello, my beloved sidekick~", "Your magical girl is here! Hi hi~ ✨", "*lands from a little hop* Hiii~ did you summon me?"},
            new String[]{"*her tiara glows* Your love powers me up! Love you too ♥", "*clutches her heart gem* That's the strongest spell anyone's ever cast on me~",
                "*bursts into sparkles* Critical hit! I love you so much~"},
            new String[]{"*twirls* The ribbons! The gold! The heart gem! I KNOW~", "Magical girl approved~ *sparkles*", "Hehe~ my transformation was worth it then~"},
            new String[]{"Understood, partner! *salutes with her wand*", "By the power of love... yes! I'll do it~", "*nods heroically* Mission accepted, sidekick~",
                "My magic says you're a very good boy. The magic is never wrong."},
            new String[]{"*sparkles fade* Transformation over~ Same girl, same love ♥", "*bows* The magical girl rests... your girlfriend wakes up for cuddles~"}));
    }

    private static void add(Role r) {
        ROLES.put(r.key(), r);
    }

    private final GirlFriendEntity gf;
    private String active = "";
    private long until;
    private int nextLine = 600;
    private boolean restore;
    private final Deque<String> recent = new ArrayDeque<>();

    public Roleplay(GirlFriendEntity gf) {
        this.gf = gf;
    }

    public boolean active() {
        return !active.isEmpty() && ROLES.containsKey(active);
    }

    public String activeKey() {
        return active;
    }

    public String save() {
        return active() ? active + ":" + until : "";
    }

    public void load(String s) {
        String[] f = s.split(":");
        if (f.length == 2 && ROLES.containsKey(f[0])) {
            active = f[0];
            try {
                until = Long.parseLong(f[1]);
                restore = true;
            } catch (NumberFormatException e) {
                active = "";
            }
        }
    }

    /** Handing her a costume: start that role, or stop if it's the one she's playing. */
    public void toggle(ServerPlayer player, String key) {
        Role role = ROLES.get(key);
        if (role == null) return;
        if (key.equals(active)) {
            stop(true);
            return;
        }
        if (gf.isInInteraction() || gf.isSleeping()) {
            gf.say("Not now, silly~ after this!");
            return;
        }
        active = key;
        until = gf.level().getGameTime() + LENGTH_TICKS;
        recent.clear();
        gf.getNavigation().stop();
        gf.say(gf.pick("Ooh, a costume? *gasps* Don't look~! *runs off to change*", "For me?! Wait right there, I'll be right back~ *hides behind you to change*",
            "*grabs it and grins* Give me ten seconds~ no peeking! ...okay, a little peeking."));
        gf.triggerEmote(Emotes.SPIN, 40);
        com.beckytidus.girlfriendmod.util.Later.run(50, () -> {
            if (!key.equals(active) || !gf.isAlive()) return;
            gf.wearTemporarily(role.outfit(), LENGTH_TICKS);
            gf.triggerEmote(Emotes.HAPPY, 30);
            gf.setExpression(GirlFriendEntity.FACE_WINK, 40);
            gf.sayUrgent(fill(pickFrom(role.intro())));
            treat(player, role);
            nextLine = 500 + gf.getRandom().nextInt(400);
        });
    }

    public void stop(boolean byYou) {
        if (!active()) {
            active = "";
            return;
        }
        Role role = ROLES.get(active);
        active = "";
        gf.wearTemporarily("", 0);
        gf.triggerEmote(Emotes.SPIN, 24);
        gf.say(fill(pickFrom(role.bye())));
    }

    /** Every second, from her tick. */
    public void tick() {
        if (!active()) return;
        if (gf.level().getGameTime() > until || gf.isSleeping()) {
            stop(false);
            return;
        }
        if (restore) {
            restore = false;
            // (a world saved before what she wears for now was saved with her: the costume back on. Now it comes back by
            // itself, and whatever she had on over it - a towel after a shower - stays on: putting the costume back
            // took it off after a reload, found by the save_reload test after the random player left her in a role)
            if (gf.getTempOutfit().isEmpty())
                gf.wearTemporarily(ROLES.get(active).outfit(), (int) Math.max(20, until - gf.level().getGameTime()));
        }
        if (gf.isInInteraction()) return;
        nextLine -= 20;
        if (nextLine <= 0 && gf.getOwner() instanceof ServerPlayer owner && owner.distanceToSqr(gf) < 16 * 16) {
            nextLine = 900 + gf.getRandom().nextInt(1200);
            gf.say(fill(pickFrom(ROLES.get(active).ambient())));
            if (active.equals("magic") && gf.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.END_ROD, gf.getX(), gf.getY() + 1.2, gf.getZ(), 12, 0.4, 0.6, 0.4, 0.02);
            if (active.equals("idol") && gf.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.NOTE, gf.getX(), gf.getY() + 2.1, gf.getZ(), 4, 0.5, 0.2, 0.5, 1);
        }
    }

    /** Her in-character answer to something you said in chat, or null to let her normal replies handle it. */
    public String reply(String content, float roll) {
        if (!active()) return null;
        String low = content.toLowerCase(Locale.ROOT);
        if (STOP.matcher(low).find()) {
            gf.level().getServer().execute(() -> stop(true));
            return "";
        }
        Role r = ROLES.get(active);
        if (LOVE.matcher(low).find()) return fill(pickFrom(r.love()));
        if (COMPLIMENT.matcher(low).find()) return fill(pickFrom(r.compliment()));
        if (HELLO.matcher(low).find()) return fill(pickFrom(r.hello()));
        // a real question or something she understands ("where are we", "tell me a joke", "take a selfie") gets her real
        // answer: only small talk gets the role's little filler line (it used to answer everything with "Tell me more, nya~")
        if (!smallTalk(content)) return null;
        return roll < 0.7f ? fill(pickFrom(r.other())) : null;
    }

    private static final java.util.Set<com.beckytidus.girlfriendmod.talk.Understand.Act> SMALL = java.util.EnumSet.of(
        com.beckytidus.girlfriendmod.talk.Understand.Act.SHORT, com.beckytidus.girlfriendmod.talk.Understand.Act.LAUGH,
        com.beckytidus.girlfriendmod.talk.Understand.Act.YES, com.beckytidus.girlfriendmod.talk.Understand.Act.NO,
        com.beckytidus.girlfriendmod.talk.Understand.Act.MAYBE, com.beckytidus.girlfriendmod.talk.Understand.Act.AWW,
        com.beckytidus.girlfriendmod.talk.Understand.Act.EMOJI_LOVE);

    /** Is this just small talk (her role's filler line can answer it), not a question or something she understands? */
    public static boolean smallTalk(String content) {
        var p = com.beckytidus.girlfriendmod.talk.Understand.read(content);
        if (p.question || content.trim().endsWith("?") || !p.topics.isEmpty()) return false;
        // (leaving, goodbyes, things she should do: "I'm leaving" got "Tell me more, nya~")
        if (content.toLowerCase(java.util.Locale.ROOT).matches(".*\\b(leav\\w*|bye|goodbye|good ?night|gotta go|got to go|going|wait|follow|stay|come|stop|help|sorry|love|miss)\\b.*")) return false;
        // (a topic she has things to say about: "take a selfie", "the police are after me")
        if (!com.beckytidus.girlfriendmod.talk.Topics.match(com.beckytidus.girlfriendmod.talk.Understand.normalise(content)).isEmpty()) return false;
        for (var a : p.acts) if (!SMALL.contains(a)) return false;
        return true;
    }

    /** The little treat each role gives you when she starts. */
    private void treat(ServerPlayer player, Role role) {
        if (player.isRemoved()) return;
        switch (role.key()) {
            case "pizza" -> give(player, named(new ItemStack(Items.PUMPKIN_PIE, 2), "Hot Pizza Slice ♥"));
            case "maid" -> give(player, named(new ItemStack(Items.HONEY_BOTTLE), "Kitty Latte ♥"));
            case "idol" -> give(player, named(new ItemStack(Items.PAPER), "Signed Photo (To my #1 fan ♥)"));
            case "cheer" -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 2400, 0));
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 2400, 0));
            }
            case "nurse" -> {
                player.heal(player.getMaxHealth());
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 0));
            }
            case "magic" -> {
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 1));
                if (gf.level() instanceof ServerLevel sl)
                    sl.sendParticles(ParticleTypes.END_ROD, gf.getX(), gf.getY() + 1, gf.getZ(), 40, 0.6, 0.9, 0.6, 0.05);
            }
            default -> {
            }
        }
    }

    private static ItemStack named(ItemStack s, String name) {
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    private String fill(String line) {
        return line.replace("%s", gf.life().petName());
    }

    /** A random line, not one of the last few she said. */
    private String pickFrom(String[] lines) {
        String pick = lines[0];
        for (int i = 0; i < 8; i++) {
            pick = lines[gf.getRandom().nextInt(lines.length)];
            if (!recent.contains(pick)) break;
        }
        recent.addLast(pick);
        while (recent.size() > 6) recent.removeFirst();
        return pick;
    }
}
