package com.beckytidus.girlfriendmod.talk;

import com.beckytidus.girlfriendmod.talk.Understand.Act;
import com.beckytidus.girlfriendmod.talk.Understand.Parsed;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Her side of the conversation. Reads what you said, looks at what she knows (you, herself, the world, what you
 * two said a minute ago), and puts a reply together from her line bank: a reaction, the answer, and sometimes a
 * question back. Also her unprompted thoughts and texts. No Minecraft in here; {@link World} is her eyes.
 */
public final class Brain {
    /** What she says (one or more messages) and how it makes her feel. */
    public static final class Reply {
        public final List<String> lines = new ArrayList<>();
        public String emote = "";
        public int mood, affection;
        /** She asked you something and is waiting on the answer. */
        public boolean asked;

        public boolean isEmpty() {
            return lines.isEmpty();
        }

        public String joined() {
            return String.join(" ", lines);
        }

        @Override
        public String toString() {
            return joined() + (emote.isEmpty() ? "" : "  [" + emote + "]");
        }
    }

    /** Questions she asks you: id -> {fact key, kind of answer expected ("" = anything), type (open / yn / either)}. */
    public static final Map<String, String[]> QUESTIONS = new LinkedHashMap<>();

    static {
        q("fav_color", "fav_color", "color", "open");
        q("fav_food", "fav_food", "food", "open");
        q("fav_animal", "fav_animal", "animal", "open");
        q("fav_season", "fav_season", "season", "open");
        q("fav_place", "fav_place", "place", "open");
        q("fav_music", "fav_music", "", "open");
        q("fav_movie", "fav_movie", "", "open");
        q("fav_game", "fav_game", "", "open");
        q("fav_flower", "fav_flower", "flower", "open");
        q("fav_time", "fav_time", "time", "open");
        q("fav_mob", "fav_mob", "mob", "open");
        q("worst_mob", "worst_mob", "mob", "open");
        q("hobby", "hobby", "", "open");
        q("dream", "dream", "", "open");
        q("dream_trip", "dream_trip", "", "open");
        q("fear", "fear", "", "open");
        q("best_memory", "best_memory", "", "open");
        q("love_about_me", "love_about_me", "", "open");
        q("cats_dogs", "cats_dogs", "animal", "either");
        q("morning_night", "morning_night", "time", "either");
        q("sweet_salty", "sweet_salty", "", "either");
        q("beach_mountains", "beach_mountains", "place", "either");
        q("first_crush", "first_crush", "", "open");
        q("comfort", "comfort", "", "open");
        q("superpower", "superpower", "", "open");
        q("kids_name", "kids_name", "", "open");
        q("his_name", "name", "", "open");
        q("his_feeling", "", "", "feeling");
        q("his_day", "", "", "feeling");
        q("cuddle_yn", "likes_cuddles", "", "yn");
        q("dance_yn", "can_dance", "", "yn");
        q("cook_yn", "can_cook", "", "yn");
        q("jealous_yn", "gets_jealous", "", "yn");
        q("pda_yn", "likes_pda", "", "yn");
        // deeper ones, for real conversations
        q("smile_today", "smile_today", "", "open");
        q("together_wish", "together_wish", "", "open");
        q("dream_house", "dream_house", "", "open");
        q("date_idea", "date_idea", "", "open");
        q("first_thought", "first_thought", "", "open");
        q("proud_of", "proud_of", "", "open");
        q("on_mind", "on_mind", "", "open");
        q("fav_us", "fav_us", "", "open");
        q("love_song", "love_song", "", "open");
        q("slept_yn", "slept_well", "", "yn");
        q("missed_yn", "missed_her", "", "yn");
        q("forever_yn", "forever", "", "yn");
    }

    private static void q(String id, String fact, String kind, String type) {
        QUESTIONS.put(id, new String[]{fact, kind, type});
    }

    private final World w;
    private final Mind m;
    private final Random r;

    public Brain(World world, Mind mind) {
        this.w = world;
        this.m = mind;
        this.r = world.random();
        m.lastTier = w.tier();
        m.lastMood = w.mood();
    }

    // ================================================================ replying to you

    public Reply reply(String message, boolean texting) {
        Parsed p = Understand.read(message);
        lastParsed = p;
        lastTopic = "";
        // if he's hurting, that comes before anything else (even an answer to her last question)
        String urgent = Topics.match(p.text);
        if (urgent.equals("self_harm") || urgent.equals("insecure")) {
            Reply care = new Reply();
            lastTopic = urgent;
            m.clearPending();
            if (say(care, "topic." + urgent)) return finish(care, texting);
        }
        Reply out = new Reply();
        String pending = m.pending(w.time() + w.day() * 24000L);
        m.heard(p.text);
        for (String t : p.things.keySet()) m.topic(t);

        // the same thing over and over
        if (p.words > 1 && m.heardCount(p.text) >= 3 && !p.is(Act.LOVE) && !p.is(Act.MISS)) {
            say(out, "repeat");
            return finish(out, texting);
        }
        // answering her question
        m.sinceAsk++;
        if (!pending.isEmpty() && looksLikeAnswer(p, pending)) {
            if (answer(out, pending, p)) return finish(out, texting);
        }
        m.clearPending();

        Act main = mainAct(p);
        boolean greeted = false;
        if (p.is(Act.GREETING) && main != Act.GREETING && main != null) {
            greeted = say(out, "greet.short");
        }
        // everyday topics (talk/topics_*.txt): when what he said is about something but no special act fits
        String topic = Topics.match(p.text);
        lastTopic = topic;
        boolean softMain = main != null && SOFT.contains(main) && !p.aboutHer && p.words >= 4;
        if (!topic.isEmpty() && (main == null || GENERIC.contains(main) || softMain || topic.equals("self_harm") || topic.equals("insecure"))) {
            if (say(out, "topic." + topic + "." + tierKey(), "topic." + topic)) {
                if (!HEAVY.contains(topic) && !out.asked && !endsWithQuestion(out) && out.lines.size() < 3 && !greeted) maybeTail(out, p, main);
                return finish(out, texting);
            }
        }
        handle(out, main, p);
        if (out.isEmpty()) fallback(out, p);
        // he said two sweet things at once ("i'm snuggled in bed thinking about you"): she answers both
        if (out.lines.size() < 2 && main != null) {
            for (Act a : PRIORITY) {
                if (a == main || !HIS.contains(a) || !p.is(a)) continue;
                his(out, a);
                break;
            }
        }

        // sometimes a question back, if she didn't just ask one
        if (!out.asked && !endsWithQuestion(out) && out.lines.size() < 3 && !greeted) maybeTail(out, p, main);
        return finish(out, texting);
    }

    /** Acts too general to beat an everyday topic ("i went fishing today" is about fishing first). */
    private static final java.util.EnumSet<Act> GENERIC = java.util.EnumSet.of(Act.QUESTION, Act.SHORT, Act.I_DID, Act.I_WILL, Act.TELL_SOMETHING,
        Act.OPINION, Act.WHY, Act.YES, Act.NO, Act.MAYBE, Act.LAUGH, Act.WHAT_DO);
    /** Acts set off by a loose word ("this morning", "so cute") that a clear topic beats when he isn't talking about her. */
    private static final java.util.EnumSet<Act> SOFT = java.util.EnumSet.of(Act.COMPLIMENT, Act.GOODMORNING, Act.GREETING, Act.FLIRT, Act.TELL_ABOUT_YOU);
    /** Hard topics: she just answers, no cheerful question tacked on after. */
    private static final java.util.Set<String> HEAVY = java.util.Set.of("self_harm", "insecure", "sad", "loss", "lonely", "anxious", "hurt", "overwhelmed",
        "scared", "nightmare", "stress", "angry", "job_hunt", "car_trouble", "sick", "tired", "argument");
    /** The topic the last message matched (for tests). */
    public String lastTopic = "";

    private static final Act[] PRIORITY = {
        Act.INSULT, Act.APOLOGY, Act.SORRY_LATE, Act.GOODNIGHT, Act.GOODMORNING, Act.FAREWELL, Act.NICKNAME, Act.WHAT_ARE_WE, Act.DO_YOU_LOVE_ME, Act.PROMISE,
        Act.JEALOUS, Act.MY_NAME, Act.WHAT_MY_FAV, Act.WHAT_KNOW_ME, Act.MY_FAV, Act.IM_BACK, Act.HOW_ARE_YOU, Act.HER_DAY, Act.WHAT_DOING, Act.HER_FAV,
        Act.OPINION, Act.DO_YOU_LIKE, Act.ARE_YOU, Act.WHERE_ARE_YOU, Act.WHAT_TIME, Act.WHAT_WANT, Act.WHAT_DO, Act.WHO_ARE_YOU, Act.TELL_SECRET,
        Act.TELL_JOKE, Act.TELL_ABOUT_YOU, Act.REMEMBER, Act.PRAISE_ME, Act.ASK_SWEET, Act.SING, Act.STORY, Act.DREAM_ME, Act.SAY_MY_NAME, Act.ASK_CLINGY,
        Act.WISH_CLOSER, Act.CANT_SLEEP, Act.BAD_DAY, Act.GOOD_DAY, Act.TIRED_OF_DAY, Act.HE_BUSY, Act.WORKING_HARD, Act.NEED_YOU, Act.STAY, Act.LISTEN_HER,
        Act.HEAR_VOICE, Act.I_FEEL, Act.BORED, Act.I_DID, Act.I_WILL, Act.I_HATE, Act.I_LIKE, Act.MISS_TOUCH, Act.MISS, Act.LOVE, Act.ALL_YOURS, Act.FOREVER,
        Act.HEART_RACE, Act.THINKING_OF_YOU, Act.IN_BED, Act.CANT_WAIT, Act.PROUD_OF_HER, Act.PROTECT_HER, Act.LUCKY, Act.FAVORITE_PERSON, Act.GOOD_GIRL,
        Act.MY_GIRL, Act.WORTH_IT, Act.HOLD_HAND, Act.PLAY_HAIR, Act.SHY_HIM, Act.TEASE_HER, Act.KISS, Act.HUG, Act.COMPLIMENT, Act.FLIRT, Act.CHEER_UP,
        Act.THANKS, Act.TELL_SOMETHING, Act.GREETING, Act.CALL_HER, Act.BEG, Act.AWW, Act.EMOJI_LOVE, Act.WHY, Act.LAUGH, Act.YES, Act.NO, Act.MAYBE,
        Act.QUESTION
    };

    /** The ways he talks to her that have their own lines ("his.<act>" in his.txt). */
    private static final java.util.EnumSet<Act> HIS = java.util.EnumSet.of(Act.GOOD_GIRL, Act.BEG, Act.CANT_SLEEP, Act.THINKING_OF_YOU, Act.IN_BED,
        Act.WISH_CLOSER, Act.STAY, Act.NEED_YOU, Act.PROUD_OF_HER, Act.ASK_SWEET, Act.AWW, Act.EMOJI_LOVE, Act.PROTECT_HER, Act.WHAT_ARE_WE, Act.IM_BACK,
        Act.HE_BUSY, Act.WORTH_IT, Act.SING, Act.STORY, Act.DREAM_ME, Act.ALL_YOURS, Act.ASK_CLINGY, Act.HEART_RACE, Act.CANT_WAIT, Act.MY_GIRL,
        Act.FOREVER, Act.HOLD_HAND, Act.PLAY_HAIR, Act.LISTEN_HER, Act.HEAR_VOICE, Act.TIRED_OF_DAY, Act.WORKING_HARD, Act.MISS_TOUCH, Act.FAVORITE_PERSON,
        Act.LUCKY, Act.SHY_HIM, Act.TEASE_HER, Act.BAD_DAY, Act.GOOD_DAY, Act.SORRY_LATE);

    private static String hisKey(Act a) {
        return "his." + a.name().toLowerCase(java.util.Locale.ROOT);
    }

    private void his(Reply out, Act a) {
        String k = hisKey(a), t = tierKey();
        if (!say(out, k + "." + t + "." + moodKey(), k + "." + t, k)) return;
        switch (a) {
            case GOOD_GIRL, SHY_HIM, MY_GIRL, FAVORITE_PERSON -> {
                out.emote = "shy";
                out.affection = 1;
            }
            case NEED_YOU, STAY, WISH_CLOSER, CANT_SLEEP, BAD_DAY, TIRED_OF_DAY, PROTECT_HER -> {
                out.emote = "hug";
                out.affection = 1;
            }
            case MISS_TOUCH, ALL_YOURS, FOREVER, HEART_RACE -> {
                out.emote = w.tier() >= 2 ? "kiss" : "shy";
                out.affection = 2;
            }
            case PROUD_OF_HER, GOOD_DAY, AWW, EMOJI_LOVE, LUCKY, THINKING_OF_YOU -> {
                out.emote = "happy";
                out.affection = 1;
            }
            default -> {
            }
        }
    }

    private static Act mainAct(Parsed p) {
        for (Act a : PRIORITY) if (p.is(a)) return a;
        return null;
    }

    private static final java.util.EnumSet<Act> OWN = java.util.EnumSet.of(Act.GREETING, Act.FAREWELL, Act.GOODNIGHT, Act.GOODMORNING, Act.THANKS, Act.APOLOGY,
        Act.LOVE, Act.MISS, Act.KISS, Act.HUG, Act.COMPLIMENT, Act.INSULT, Act.FLIRT, Act.HOW_ARE_YOU, Act.WHAT_DOING, Act.HER_DAY, Act.HER_FAV, Act.DO_YOU_LIKE,
        Act.ARE_YOU, Act.WHERE_ARE_YOU, Act.WHAT_TIME, Act.DO_YOU_LOVE_ME, Act.WHAT_WANT, Act.WHAT_DO, Act.WHO_ARE_YOU, Act.TELL_SECRET, Act.TELL_JOKE,
        Act.TELL_ABOUT_YOU, Act.TELL_SOMETHING, Act.OPINION, Act.REMEMBER, Act.WHAT_MY_FAV, Act.WHAT_KNOW_ME, Act.I_DID, Act.I_WILL, Act.MY_NAME, Act.PRAISE_ME,
        Act.JEALOUS, Act.PROMISE, Act.CHEER_UP, Act.CALL_HER, Act.BORED, Act.NICKNAME, Act.SAY_MY_NAME, Act.GOOD_GIRL, Act.ASK_SWEET, Act.WISH_CLOSER,
        Act.CANT_SLEEP, Act.NEED_YOU, Act.STAY, Act.WHAT_ARE_WE, Act.IM_BACK, Act.MISS_TOUCH, Act.ALL_YOURS, Act.DREAM_ME, Act.SING, Act.STORY);

    /** Is this your answer to her question, or something new you're saying? */
    private static boolean looksLikeAnswer(Parsed p, String pending) {
        String[] q = QUESTIONS.get(pending);
        if (q == null) return false;
        String kind = q[1], type = q[2];
        if (type.equals("feeling")) return p.is(Act.I_FEEL) || ((p.is(Act.YES) || p.is(Act.NO) || p.sentiment != 0) && p.words <= 5 && !p.question);
        if (type.equals("yn")) return (p.is(Act.YES) || p.is(Act.NO) || p.is(Act.MAYBE)) && p.words <= 6;
        if (!kind.isEmpty() && !p.thing(kind).isEmpty() && !p.question) return true;
        if (p.is(Act.MY_FAV) || p.is(Act.I_LIKE)) return true;
        if (p.question) return false;
        for (Act a : p.acts) if (OWN.contains(a)) return false;
        return p.words <= 6;
    }

    /** A question to her shouldn't count as the answer to hers. */
    private static boolean isOwnQuestion(Parsed p) {
        return p.question && (p.is(Act.HOW_ARE_YOU) || p.is(Act.WHAT_DOING) || p.is(Act.HER_FAV) || p.is(Act.DO_YOU_LIKE) || p.is(Act.HER_DAY)
            || p.is(Act.WHAT_TIME) || p.is(Act.WHERE_ARE_YOU) || p.is(Act.WHO_ARE_YOU) || p.is(Act.OPINION));
    }

    private void handle(Reply out, Act a, Parsed p) {
        if (a == null) return;
        String tierKey = tierKey();
        switch (a) {
            case INSULT -> {
                say(out, "insult." + tierKey, "insult");
                out.mood = -8;
                out.emote = "pout";
            }
            case APOLOGY -> say(out, "sorry");
            case GOODNIGHT -> {
                say(out, "night." + tierKey, "night");
                out.emote = "hug";
            }
            case GOODMORNING -> say(out, "morning." + tierKey, "morning");
            case FAREWELL -> say(out, w.together() ? "bye." + tierKey : "bye.text", "bye");
            case DO_YOU_LOVE_ME -> {
                say(out, "loveme." + tierKey, "loveme");
                out.affection = 1;
            }
            case PROMISE -> say(out, "promise." + tierKey, "promise");
            case JEALOUS -> {
                say(out, "jealous");
                out.emote = "pout";
            }
            case MY_NAME -> {
                String name = cap(p.object);
                m.facts.put("name", name);
                say(out, vars("answer", name), "react.name");
            }
            case WHAT_MY_FAV -> recallFav(out, p.category);
            case WHAT_KNOW_ME -> knowMe(out, p);
            case MY_FAV -> {
                String cat = p.category.isEmpty() ? lastCategory() : p.category;
                if (!cat.isEmpty() && !p.object.isEmpty()) {
                    m.facts.put("fav_" + cat, p.object);
                    reactFav(out, cat, p.object);
                }
            }
            case HOW_ARE_YOU -> howAreYou(out);
            case HER_DAY -> herDay(out);
            case WHAT_DOING -> whatDoing(out);
            case HER_FAV -> herFav(out, p.category.isEmpty() ? lastCategory() : p.category);
            case OPINION, DO_YOU_LIKE -> opinion(out, p.object, p.negated && a == Act.DO_YOU_LIKE);
            case ARE_YOU -> areYou(out, p.object);
            case WHERE_ARE_YOU -> {
                if (w.together() || w.herRoutine().isEmpty() || !say(out, vars("x", w.herRoutine()), "where.routine"))
                    say(out, w.together() ? "where.here" : "where." + w.herActivity(), "where.home");
            }
            case WHAT_TIME -> say(out, vars("clock", clock()), "time.answer");
            case WHAT_WANT -> {
                ensureWant();
                say(out, vars("want", m.want), "want.say");
            }
            case WHAT_DO -> suggest(out);
            case WHO_ARE_YOU -> say(out, "who");
            case TELL_SECRET -> say(out, "secret." + tierKey, "secret");
            case TELL_JOKE -> say(out, "joke");
            case TELL_ABOUT_YOU -> aboutMe(out);
            case REMEMBER -> remember(out);
            case PRAISE_ME -> praise(out);
            case I_FEEL -> feeling(out, p.feeling);
            case BORED -> {
                say(out, "bored");
                suggest(out);
            }
            case I_DID -> did(out, p);
            case I_WILL -> will(out, p);
            case I_HATE -> {
                m.dislikes.add(p.object);
                m.likes.remove(p.object);
                String kind = Understand.VOCAB.getOrDefault(p.object, "");
                say(out, vars("x", p.object), "react.hate." + kind, "react.hate");
            }
            case I_LIKE -> {
                m.likes.add(p.object);
                m.dislikes.remove(p.object);
                likeReaction(out, p.object);
            }
            case MISS -> {
                say(out, w.together() ? "miss.together." + tierKey : "miss.apart." + tierKey, "miss");
                out.affection = 1;
            }
            case LOVE -> {
                say(out, "love." + tierKey + "." + moodKey(), "love." + tierKey, "love");
                out.affection = 2;
                out.emote = w.tier() >= 2 ? "kiss" : "shy";
            }
            case KISS -> {
                say(out, "kiss." + tierKey, "kiss");
                out.affection = 1;
            }
            case HUG -> {
                say(out, "hug." + tierKey, "hug");
                out.affection = 1;
            }
            case COMPLIMENT -> {
                sayMix(out, new HashMap<>(), "compliment." + tierKey, "compliment");
                out.affection = 1;
                out.emote = "shy";
                if (r.nextInt(3) == 0) say(out, "compliment.back");
            }
            case FLIRT -> say(out, "flirt." + tierKey, "flirt");
            case CHEER_UP -> say(out, "cheered");
            case THANKS -> sayMix(out, new HashMap<>(), "thanks." + tierKey, "thanks");
            case TELL_SOMETHING -> {
                if (r.nextBoolean()) think(out, thoughtKeys(!w.together()));
                else say(out, "something");
            }
            case GREETING -> greet(out);
            case CALL_HER -> say(out, "called." + tierKey, "called");
            case WHY -> say(out, "why");
            case LAUGH -> say(out, "laugh");
            case YES -> say(out, "yes.loose");
            case NO -> say(out, "no.loose");
            case MAYBE -> say(out, "maybe.loose");
            case QUESTION -> question(out, p);
            case NICKNAME -> {
                String nick = cap(p.object);
                m.facts.put("nick", nick);
                say(out, vars("answer", nick), "his.nickname." + tierKey, "his.nickname");
                out.emote = "shy";
                out.affection = 1;
            }
            case SAY_MY_NAME -> {
                String n = m.facts.getOrDefault("name", w.hisName());
                say(out, vars("answer", n), "his.say_my_name");
                out.emote = "shy";
            }
            default -> {
                if (HIS.contains(a)) his(out, a);
            }
        }
    }

    // ---------------------------------------------------------------- answers to her questions

    private static final java.util.regex.Pattern REQUEST = java.util.regex.Pattern.compile(
        "^(let'?s|lets|let us|can we|could we|wanna|want to|do you want|should we|will you|would you|please|take|go|come|wait|follow|stay|stop|kiss|hug|tell me|where are|where am|what time)\\b.*");
    private static final java.util.Set<Act> NOT_ANSWERS = java.util.EnumSet.of(Act.GREETING, Act.FAREWELL, Act.GOODNIGHT, Act.GOODMORNING,
        Act.KISS, Act.HUG, Act.TELL_JOKE, Act.WHERE_ARE_YOU, Act.WHAT_TIME, Act.HOW_ARE_YOU, Act.DO_YOU_LOVE_ME, Act.CALL_HER, Act.SORRY_LATE);

    /** A request, a greeting or a goodbye: not an answer to the question she asked (logic test). */
    public static boolean notAnAnswer(Parsed p) {
        if (REQUEST.matcher(p.text.strip().toLowerCase(java.util.Locale.ROOT)).matches()) return true;
        for (Act a : p.acts) if (NOT_ANSWERS.contains(a)) return true;
        return false;
    }

    private boolean answer(Reply out, String id, Parsed p) {
        String[] q = QUESTIONS.get(id);
        if (q == null) return false;
        String fact = q[0], kind = q[1], type = q[2];
        m.clearPending();
        if (type.equals("feeling")) {
            String f = p.feeling;
            if (f.isEmpty()) {
                if (p.is(Act.YES) || p.sentiment > 0) f = "good";
                else if (p.is(Act.NO) || p.sentiment < 0) f = "bad";
            }
            if (f.isEmpty()) return false;
            feeling(out, f);
            return true;
        }
        if (type.equals("yn")) {
            boolean yes = p.is(Act.YES) || (p.sentiment > 0 && !p.is(Act.NO));
            boolean no = p.is(Act.NO) || p.negated;
            if (!yes && !no) {
                if (p.is(Act.MAYBE)) {
                    say(out, "qr." + id + ".maybe", "qr.maybe");
                    return true;
                }
                return false;
            }
            m.facts.put(fact, yes ? "yes" : "no");
            say(out, "qr." + id + (yes ? ".yes" : ".no"), yes ? "qr.yes" : "qr.no");
            return true;
        }
        // something else entirely ("let's go on a date" after "if we had a song, what would it be?" became the song):
        // a request, a greeting or a goodbye isn't an answer; she lets her question go and answers that instead
        if (notAnAnswer(p)) return false;
        String ans = extractAnswer(p, kind);
        if (ans.isEmpty() || isDodge(p)) {
            if (p.is(Act.QUESTION) || p.question) return false;
            say(out, "qr." + id + ".dodge", "qr.dodge");
            return true;
        }
        if (ans.equals("you") || ans.equals("you obviously")) {
            say(out, "qr.you");
            out.affection = 1;
            return true;
        }
        if (!fact.isEmpty()) m.facts.put(fact, id.equals("his_name") ? cap(ans) : ans);
        Map<String, String> v = vars("answer", id.equals("his_name") ? cap(ans) : ans);
        String cat = id.startsWith("fav_") ? id.substring(4) : "";
        if (!cat.isEmpty() && same(her(cat)[0], ans)) {
            say(out, v, "match");
            out.affection = 1;
        } else say(out, v, "qr." + id, "qr.open");
        if (!cat.isEmpty() && r.nextInt(3) == 0 && !same(her(cat)[0], ans)) say(out, hersVars(cat), "mine");
        return true;
    }

    private static final Pattern FILLER = Pattern.compile("^(i think|i guess|probably|maybe|definitely|honestly|hmm+|um+|uh+|well|oh|it is|it would be|that would be|i would say|i would have to say|i say|i like|i love|i prefer|my favorite is|my favorite|mine is|has to be|gotta be|easy|obviously|of course|definitely|prob|def)[,! ]+");

    private static String extractAnswer(Parsed p, String kind) {
        if (!kind.isEmpty()) {
            String t = p.thing(kind);
            if (!t.isEmpty()) return t;
        }
        if (!p.object.isEmpty() && (p.is(Act.MY_FAV) || p.is(Act.I_LIKE))) return p.object;
        String s = p.text.replaceAll("[?!.~]+$", "").trim();
        for (int i = 0; i < 4; i++) s = FILLER.matcher(s).replaceFirst("").trim();
        s = Understand.clean(s);
        String[] words = s.split("\\s+");
        if (words.length > 6) s = String.join(" ", java.util.Arrays.copyOf(words, 6));
        return s.matches(".*\\b(you|your)\\b.*") && words.length <= 2 ? "you" : s;
    }

    private static boolean isDodge(Parsed p) {
        return p.text.matches("^(i do not know|idk|no idea|not sure|i do not have one|none|nothing|no|i can not decide|dunno|pass|skip|guess)[!.?~ ]*$");
    }

    // ---------------------------------------------------------------- about her

    /** Her favorite in a category and why: profile first, else fixed by her seed from the fav.* lists. */
    public String[] her(String cat) {
        String prof = switch (cat) {
            case "color" -> w.profile("color");
            case "food" -> w.profile("food");
            case "hobby" -> w.profile("hobby");
            default -> "";
        };
        List<String> opts = Bank.get("fav." + cat);
        if (!prof.isBlank()) {
            for (String o : opts) if (same(o.split("\\|")[0], prof)) return o.split("\\|", 2);
            return new String[]{prof.trim(), ""};
        }
        if (opts.isEmpty()) return new String[]{"", ""};
        int i = (int) Math.floorMod(w.seed() * 31 + cat.hashCode(), (long) opts.size());
        String[] f = opts.get(i).split("\\|", 2);
        return f.length == 2 ? f : new String[]{f[0], ""};
    }

    private Map<String, String> hersVars(String cat) {
        String[] h = her(cat);
        return vars("fav", h[0], "reason", h[1], "cat", catWord(cat));
    }

    private void herFav(Reply out, String cat) {
        if (cat.isEmpty() || !Bank.has("fav." + cat)) {
            say(out, vars("cat", catWord(cat)), "fav.unknown");
            return;
        }
        String[] h = her(cat);
        say(out, vars("fav", h[0], "reason", h[1], "cat", catWord(cat)), h[1].isEmpty() ? "her.fav.short" : "her.fav");
        String his = m.facts.getOrDefault("fav_" + cat, "");
        if (his.isEmpty() && QUESTIONS.containsKey("fav_" + cat)) {
            say(out, vars("cat", catWord(cat)), "ask.back.fav");
            m.ask("fav_" + cat, w.day(), now());
            out.asked = true;
        } else if (!his.isEmpty()) say(out, vars("answer", his, "cat", catWord(cat)), same(his, h[0]) ? "match.known" : "his.known");
    }

    private void opinion(Reply out, String x, boolean askedHate) {
        if (x.isEmpty()) {
            say(out, "opinion.vague");
            return;
        }
        String kind = Understand.VOCAB.getOrDefault(x, kindOf(x));
        Map<String, String> v = vars("x", pretty(x));
        if (x.matches("me|you|us")) {
            say(out, "loveme." + tierKey(), "loveme");
            return;
        }
        String cat = kindToCat(kind);
        if (!cat.isEmpty() && same(her(cat)[0], x)) {
            say(out, vars("x", pretty(x), "cat", catWord(cat), "reason", her(cat)[1]), "op.fav");
            return;
        }
        if (Bank.get("hate").stream().anyMatch(h -> same(h, x))) {
            say(out, v, "op.hate." + kind, "op.hate");
            return;
        }
        int h = (int) Math.floorMod(w.seed() * 17 + x.hashCode(), 100L);
        if (kind.equals("mob")) h = h < 25 ? h : 85;
        String verdict = h < 60 ? "like" : h < 80 ? "kinda" : "dislike";
        say(out, v, "op." + verdict + "." + kind, "op." + verdict);
        if (m.likes.contains(x) && verdict.equals("like")) say(out, v, "op.shared");
        else if (m.dislikes.contains(x) && verdict.equals("like")) say(out, v, "op.clash");
    }

    private void areYou(Reply out, String adj) {
        String a = adj.replaceAll("^(so|really|still|very|a little|kind of) ", "");
        String state = switch (a) {
            case "happy", "okay", "ok", "good", "fine", "alright", "well" -> w.mood() >= 45 ? "yes" : "no";
            case "sad", "upset", "mad", "angry", "lonely", "annoyed" -> w.mood() < 40 || (a.equals("lonely") && !w.together()) ? "yes" : "no";
            case "tired", "sleepy" -> isNight() ? "yes" : "no";
            case "hungry" -> r.nextBoolean() ? "yes" : "no";
            case "jealous" -> "tease";
            case "real", "alive", "an ai", "a robot", "a bot", "human" -> "real";
            case "mine", "my girlfriend", "my girl", "my wife" -> "mine";
            case "single", "taken" -> "taken";
            case "busy" -> w.herActivity().matches("cook|farm|tidy|animals|protect|busy") ? "yes" : "no";
            case "cold", "warm", "hot" -> "temp";
            case "cute", "pretty", "beautiful" -> "cute";
            default -> "";
        };
        if (state.isEmpty()) {
            say(out, vars("x", a), "areyou.generic");
            return;
        }
        say(out, vars("x", a), "areyou." + a + "." + state, "areyou." + state, "areyou.generic");
    }

    private void howAreYou(Reply out) {
        String mood = feelKey();
        say(out, "her.feel." + mood, "her.feel.okay");
        if (!m.herDay.isEmpty() && m.herDayOf == w.day() && r.nextInt(3) == 0) say(out, vars("herday", herDayText(2)), "her.day.short");
        if (!m.pending(now()).isEmpty()) return;
        say(out, "ask.back.feel");
        m.ask("his_feeling", w.day(), now());
        out.asked = true;
    }

    private void herDay(Reply out) {
        if (m.herDay.isEmpty() || m.herDayOf != w.day()) {
            say(out, w.together() ? "her.day.together" : "her.day.empty", "her.day.empty");
        } else say(out, vars("herday", herDayText(3)), "her.day");
        if (r.nextBoolean()) {
            say(out, "ask.back.day");
            m.ask("his_day", w.day(), now());
            out.asked = true;
        }
    }

    private void whatDoing(Reply out) {
        if (!w.herRoutine().isEmpty() && say(out, vars("x", w.herRoutine()), "her.doing.routine")) return;
        if (w.together()) {
            String his = w.hisActivity();
            say(out, vars("doing", his), "her.doing.with." + his, "her.doing.with");
        } else say(out, "her.doing." + w.herActivity(), "her.doing.home");
    }

    private void aboutMe(Reply out) {
        String[] color = her("color"), food = her("food"), hobby = her("hobby");
        say(out, vars("color", color[0], "food", food[0], "hobby", hobby[0], "flower", her("flower")[0], "season", her("season")[0]), "about.me");
    }

    private void suggest(Reply out) {
        ensureWant();
        List<String> keys = new ArrayList<>();
        if (isNight()) keys.add("suggest.night");
        else if (isSunset()) keys.add("suggest.sunset");
        else keys.add("suggest.day");
        if (w.weather().equals("rain") || w.weather().equals("thunder")) keys.add(0, "suggest.rain");
        if (w.weather().equals("snow")) keys.add(0, "suggest.snow");
        if (!w.dimension().equals("overworld")) keys.add(0, "suggest." + w.dimension());
        keys.add("suggest.want");
        keys.add("suggest");
        say(out, vars("want", m.want), keys.toArray(new String[0]));
    }

    private void remember(Reply out) {
        List<String> mem = w.memories();
        if (mem.isEmpty()) {
            say(out, "remember.none");
            return;
        }
        String one = mem.get(r.nextInt(mem.size()));
        String heard = m.heard.isEmpty() ? "" : m.heard.peekLast();
        for (String cand : mem) {
            for (String word : heard.split("\\W+")) {
                if (word.length() > 3 && !word.matches("remember|when|that|with|what|your|first|time") && cand.toLowerCase(Locale.ROOT).contains(word)) one = cand;
            }
            if (heard.contains("first") && cand.toLowerCase(Locale.ROOT).contains("first") && heard.split("first")[1].trim().split(" ")[0].length() > 2
                && cand.toLowerCase(Locale.ROOT).contains(heard.split("first")[1].trim().split(" ")[0])) one = cand;
        }
        say(out, vars("memory", memoryText(one)), "remember");
    }

    private void praise(Reply out) {
        String deed = hisDayDeed();
        if (!deed.isEmpty()) say(out, vars("deed", deed), "praise.deed");
        else say(out, "praise");
        out.emote = "happy";
        out.affection = 1;
    }

    private void knowMe(Reply out, Parsed p) {
        if (p.text.contains("name") && p.text.contains("my")) {
            String n = m.facts.getOrDefault("name", "");
            say(out, vars("answer", n.isEmpty() ? w.hisName() : n), "recall.name");
            return;
        }
        if (p.text.matches(".*\\b(what do you (like|love) about me|why do you love me)\\b.*")) {
            say(out, "love.about.you");
            return;
        }
        List<String> facts = new ArrayList<>();
        for (Map.Entry<String, String> e : m.facts.entrySet()) {
            if (e.getValue().isEmpty() || e.getValue().equals("yes") || e.getValue().equals("no")) continue;
            String k = e.getKey();
            if (k.startsWith("fav_")) facts.add("your favorite " + catWord(k.substring(4)) + " is " + e.getValue());
            else if (k.equals("dream")) facts.add("you dream about " + e.getValue());
            else if (k.equals("hobby")) facts.add("you love " + e.getValue());
            else if (k.equals("fear")) facts.add("you're scared of " + e.getValue());
        }
        for (String l : m.likes) if (facts.size() < 6 && !m.facts.containsValue(l)) facts.add("you like " + l);
        for (String d : m.dislikes) if (facts.size() < 7) facts.add("you hate " + d);
        if (facts.isEmpty()) {
            say(out, "know.nothing");
            return;
        }
        Collections.shuffle(facts, r);
        List<String> few = facts.subList(0, Math.min(3, facts.size()));
        String list = few.size() == 1 ? few.get(0) : String.join(", ", few.subList(0, few.size() - 1)) + " and " + few.get(few.size() - 1);
        say(out, vars("facts", list), "know.me");
    }

    private void recallFav(Reply out, String cat) {
        String v = m.facts.getOrDefault("fav_" + cat, "");
        if (v.isEmpty()) {
            for (String l : m.likes) if (kindToCat(Understand.VOCAB.getOrDefault(l, "")).equals(cat)) v = l;
        }
        if (!v.isEmpty()) {
            say(out, vars("answer", v, "cat", catWord(cat)), "recall.fav");
            return;
        }
        say(out, vars("cat", catWord(cat)), "recall.fav.unknown");
        if (QUESTIONS.containsKey("fav_" + cat)) {
            m.ask("fav_" + cat, w.day(), now());
            out.asked = true;
        }
    }

    private void reactFav(Reply out, String cat, String x) {
        if (same(her(cat)[0], x)) {
            say(out, vars("answer", x), "match");
            out.affection = 1;
            return;
        }
        say(out, vars("answer", x, "cat", catWord(cat)), "qr.fav_" + cat, "react.fav");
        if (r.nextBoolean()) say(out, hersVars(cat), "mine");
    }

    private void likeReaction(Reply out, String x) {
        String kind = Understand.VOCAB.getOrDefault(x, "");
        String cat = kindToCat(kind);
        if (!cat.isEmpty() && same(her(cat)[0], x)) {
            say(out, vars("answer", x), "match");
            return;
        }
        say(out, vars("x", x), "react.like." + kind, "react.like");
    }

    // ---------------------------------------------------------------- your feelings and your day

    private void feeling(Reply out, String f) {
        int good = Understand.FEELINGS.getOrDefault(f, f.startsWith("not ") ? -1 : 0);
        List<String> keys = new ArrayList<>();
        if (f.matches("tired|sleepy|exhausted") && isNight()) keys.add("feel.tired.night");
        if (f.matches("hungry|starving") && w.hisHunger() < 0.5f) keys.add("feel.hungry.low");
        if (f.matches("hurt") && w.hisHealth() < 0.5f) keys.add("feel.hurt.low");
        if (f.matches("sad|down|upset|lonely|depressed|awful|terrible|not okay|not good|bad|not well|not great|burnt out|burned out|overwhelmed|stressed|anxious"))
            out.emote = "hug";
        keys.add("feel." + f.replace(' ', '_'));
        keys.add(good > 0 ? "feel.good" : good < 0 ? "feel.bad" : "feel.okay");
        say(out, vars("feeling", f), keys.toArray(new String[0]));
        if (good < 0) out.mood = -1;
    }

    private void did(Reply out, Parsed p) {
        String x = p.object;
        String ore = p.thing("ore"), mob = p.thing("mob");
        if (x.startsWith("died") || p.text.matches(".*\\bi (just )?died\\b.*")) {
            say(out, "did.died");
            out.emote = "hug";
        } else if (!ore.isEmpty()) say(out, vars("x", ore), "did.ore." + ore.replaceAll("s$", ""), "did.ore");
        else if (!mob.isEmpty() && x.matches("(killed|beat|defeated) .*")) say(out, vars("x", mob), "did.kill." + mob.replaceAll("s$", ""), "did.kill");
        else if (x.matches("(built|made|crafted|finished|fixed) .*")) say(out, vars("x", x.replaceFirst("^\\w+ ", "")), "did.build");
        else if (x.matches("(won|beat) .*")) say(out, vars("x", x.replaceFirst("^\\w+ ", "")), "did.win");
        else if (x.matches("lost .*")) say(out, vars("x", x.replaceFirst("^\\w+ ", "")), "did.lose");
        else if (x.matches("(tamed|caught) .*")) say(out, vars("x", x.replaceFirst("^\\w+ ", "")), "did.tame");
        else say(out, vars("x", x), "did.generic");
        out.affection = Math.max(out.affection, 1);
    }

    private void will(Reply out, Parsed p) {
        String act = p.thing("activity");
        String place = p.thing("place");
        if (!act.isEmpty()) say(out, vars("x", act), "will." + act, "will.activity");
        else if (!place.isEmpty()) say(out, vars("x", pretty(place)), "will.place." + place, "will.place");
        else say(out, vars("x", p.object.replaceFirst("^go ", "")), "will.generic");
    }

    private void greet(Reply out) {
        String t = timeKey();
        if (!say(out, "greet." + t + "." + tierKey())) sayMix(out, new HashMap<>(), "greet." + t, "greet." + tierKey(), "greet");
    }

    private void question(Reply out, Parsed p) {
        if (!p.things.isEmpty()) {
            Map.Entry<String, String> e = p.things.entrySet().iterator().next();
            say(out, vars("x", e.getKey()), "unknownq." + e.getValue(), "unknownq.thing");
        } else say(out, "unknownq");
    }

    private void fallback(Reply out, Parsed p) {
        // her older topic lines (diamonds, rain, creepers...) for variety
        if (r.nextInt(3) == 0) {
            String topic = w.topicLine(p.text);
            if (topic != null && !topic.isBlank() && !m.usedToday(topic, w.day())) {
                m.use(topic, w.day());
                out.lines.add(topic);
                return;
            }
        }
        if (!p.things.isEmpty()) {
            Map.Entry<String, String> e = p.things.entrySet().iterator().next();
            say(out, vars("x", pretty(e.getKey())), "thing." + e.getValue(), "thing");
            return;
        }
        if (p.sentiment > 0) say(out, "listen.good");
        else if (p.sentiment < 0) say(out, "listen.bad");
        else say(out, w.together() ? "listen" : "listen.text", "listen");
    }

    /** A question back, a little affection, or nothing. */
    private void maybeTail(Reply out, Parsed p, Act main) {
        int roll = r.nextInt(100);
        if (main == Act.INSULT || main == Act.GOODNIGHT || main == Act.FAREWELL) return;
        boolean affectionate = main == Act.LOVE || main == Act.MISS || main == Act.KISS || main == Act.HUG || main == Act.COMPLIMENT || main == Act.DO_YOU_LOVE_ME
            || main == Act.FLIRT || main == Act.PROMISE;
        if (roll < 12 && !affectionate && w.tier() >= 1 && m.pending(now()).isEmpty() && m.sinceAsk >= 4) {
            String id = nextQuestion();
            if (!id.isEmpty()) {
                say(out, "q." + id);
                m.ask(id, w.day(), now());
                out.asked = true;
                return;
            }
        }
        if (roll < 30 && w.tier() >= 2 && !affectionate) say(out, "tail.love." + tierKey(), "tail.love");
    }

    // ================================================================ thinking out loud

    /** Something she says on her own: what you're doing, the world, a question about you, a memory, her feelings. */
    /** One line from the first of these keys that has one (slots filled), or "". */
    public String line(String... keys) {
        Reply out = new Reply();
        say(out, keys);
        return out.joined();
    }

    public Reply thought(boolean texting) {
        Reply out = new Reply();
        think(out, thoughtKeys(texting));
        return finish(out, texting);
    }

    /** Says the first of these thought keys that works. */
    private void think(Reply out, List<String> keys) {
        Map<String, String> v = thoughtVars();
        for (String k : keys) {
            if (k.startsWith("q.")) {
                if (say(out, k)) {
                    m.ask(k.substring(2), w.day(), now());
                    out.asked = true;
                    return;
                }
                continue;
            }
            if (k.equals("recall")) {
                if (v.containsKey("factkey") && say(out, v, "recall." + v.get("factkey"), "recall.generic")) return;
                continue;
            }
            if (say(out, v, k)) {
                if (k.equals("mem")) m.asked.put("_memory", w.day());
                return;
            }
        }
    }

    /** Candidate keys for an unprompted line, best first (shuffled by weight). */
    private List<String> thoughtKeys(boolean texting) {
        List<String[]> weighted = new ArrayList<>();
        String his = w.hisActivity();
        String pre = texting ? "text." : "";
        if (!his.isEmpty() && Bank.has(pre + "obs." + his)) weighted.add(new String[]{pre + "obs." + his, texting ? "30" : "34"});
        if (texting) {
            if (Bank.has("text.her." + w.herActivity())) weighted.add(new String[]{"text.her." + w.herActivity(), "26"});
            weighted.add(new String[]{"text.miss." + tierKey(), "16"});
        } else {
            for (String env : envKeys()) weighted.add(new String[]{env, "9"});
        }
        String q = nextQuestion();
        if (!q.isEmpty() && w.tier() >= 1 && m.pending(now()).isEmpty()) weighted.add(new String[]{"q." + q, texting ? "12" : "16"});
        if (!m.facts.isEmpty() || !m.likes.isEmpty()) weighted.add(new String[]{"recall", "9"});
        weighted.add(new String[]{"inner." + feelKey(), "9"});
        if (!m.herDay.isEmpty() && m.herDayOf == w.day()) weighted.add(new String[]{"inner.herday", "6"});
        weighted.add(new String[]{"inner.want", "5"});
        weighted.add(new String[]{"inner.random", "8"});
        if (!texting) {
            long t = w.time() % 24000L;
            String part = t < 6000 ? "morning" : t < 11000 ? "afternoon" : t < 14000 ? "evening" : "night";
            weighted.add(new String[]{"musing." + part, "7"});
            weighted.add(new String[]{"musing.any", "7"});
        }
        weighted.add(new String[]{"inner.us." + tierKey(), "8"});
        if (w.tier() >= 3) weighted.add(new String[]{"inner.future", "4"});
        weighted.add(new String[]{"inner.worry", "3"});
        // her big memories come up rarely: at most once a day, and not often then
        Long memDay = m.asked.get("_memory");
        if (!w.memories().isEmpty() && (memDay == null || memDay < w.day()) && r.nextInt(3) == 0) weighted.add(new String[]{"mem", "3"});
        String deed = hisDayDeed();
        if (!deed.isEmpty()) weighted.add(new String[]{"obs.hisday", "6"});
        // weighted shuffle
        List<String> out = new ArrayList<>();
        List<String[]> pool = new ArrayList<>(weighted);
        while (!pool.isEmpty()) {
            int total = 0;
            for (String[] e : pool) total += Integer.parseInt(e[1]);
            int roll = r.nextInt(Math.max(1, total));
            for (int i = 0; i < pool.size(); i++) {
                roll -= Integer.parseInt(pool.get(i)[1]);
                if (roll < 0) {
                    out.add(pool.remove(i)[0]);
                    break;
                }
            }
        }
        // recall picks a fact
        return out;
    }

    private List<String> envKeys() {
        List<String> k = new ArrayList<>();
        String wx = w.weather();
        if (!wx.equals("clear")) k.add("obs.weather." + wx);
        if (isSunset()) k.add("obs.sunset");
        if (isNight()) k.add("obs.night");
        if (w.time() < 1500) k.add("obs.dawn");
        if (!w.dimension().equals("overworld")) k.add("obs." + w.dimension());
        if (w.underground()) k.add("obs.underground");
        if (w.hisHealth() < 0.4f) k.add("obs.hurt");
        if (w.hisHunger() < 0.35f) k.add("obs.hungry");
        if (!w.nearbyMob().isEmpty()) k.add("obs.mob");
        if (Bank.has("obs.biome." + w.biome())) k.add("obs.biome." + w.biome());
        return k;
    }

    private Map<String, String> thoughtVars() {
        Map<String, String> v = new HashMap<>();
        ensureWant();
        v.put("want", m.want);
        v.put("mob", w.nearbyMob());
        v.put("biome", w.biome());
        if (!m.herDay.isEmpty()) v.put("herday", herDayText(2));
        String deed = hisDayDeed();
        if (!deed.isEmpty()) v.put("deed", deed);
        List<String> mem = w.memories();
        if (!mem.isEmpty()) v.put("memory", memoryText(mem.get(r.nextInt(mem.size()))));
        // a fact about you for recall lines
        List<String> keys = new ArrayList<>(m.facts.keySet());
        keys.removeIf(k -> m.facts.get(k).isEmpty() || m.facts.get(k).matches("yes|no"));
        Collections.shuffle(keys, r);
        if (!keys.isEmpty()) {
            String k = keys.get(0);
            v.put("fact", m.facts.get(k));
            v.put("factkey", k);
        } else if (!m.likes.isEmpty()) {
            List<String> l = new ArrayList<>(m.likes);
            v.put("fact", l.get(r.nextInt(l.size())));
            v.put("factkey", "like");
        }
        return v;
    }

    /** A question she hasn't asked yet (or not for a long time). */
    private String nextQuestion() {
        List<String> ids = new ArrayList<>();
        for (String id : QUESTIONS.keySet()) {
            if (id.equals("his_feeling") || id.equals("his_day")) continue;
            if (id.equals("his_name") && !m.facts.getOrDefault("name", "").isEmpty()) continue;
            if (id.matches("first_crush|kids_name|love_about_me|pda_yn") && w.tier() < 3) continue;
            if (!Bank.has("q." + id)) continue;
            Long when = m.asked.get(id);
            String fact = QUESTIONS.get(id)[0];
            if (when != null && (w.day() - when < 20 || !m.facts.getOrDefault(fact, "").isEmpty())) continue;
            ids.add(id);
        }
        if (ids.isEmpty()) return "";
        return ids.get(r.nextInt(ids.size()));
    }

    // ================================================================ lines

    private static final Pattern SLOT = Pattern.compile("\\{([a-z_:]+)}");

    /** Say the first line that fits from these keys (all lines pooled, shuffled; unused-today lines first). */
    private boolean say(Reply out, String... keys) {
        return say(out, new HashMap<>(), keys);
    }

    private boolean say(Reply out, Map<String, String> vars, String... keys) {
        // the most specific key wins; the next ones are backups once its lines are used up today
        String fallback = null;
        for (String k : keys) {
            List<String> pool = new ArrayList<>(MIX.containsKey(k) ? MIX.get(k) : Bank.get(k));
            Collections.shuffle(pool, r);
            for (String line : pool) {
                String filled = fill(line, vars);
                if (filled == null) continue;
                if (!m.usedToday(line, w.day()) && !out.lines.contains(filled)) {
                    m.use(line, w.day());
                    out.lines.add(filled);
                    return true;
                }
                if (fallback == null) fallback = filled;
            }
        }
        if (fallback != null && !out.lines.contains(fallback)) {
            out.lines.add(fallback);
            return true;
        }
        return false;
    }

    /** Like say, but all keys' lines are pooled together (for variety). */
    private boolean sayMix(Reply out, Map<String, String> vars, String... keys) {
        List<String> merged = new ArrayList<>();
        for (String k : keys) merged.addAll(Bank.get(k));
        if (merged.isEmpty()) return false;
        String tmp = "\u0000mix";
        MIX.put(tmp, merged);
        try {
            return say(out, vars, tmp);
        } finally {
            MIX.remove(tmp);
        }
    }

    private static final Map<String, List<String>> MIX = new HashMap<>();

    /** Fill {slots}; null if a slot can't be filled. "a|b" alternatives inside (( )) pick one. */
    private String fill(String line, Map<String, String> vars) {
        Matcher mm = SLOT.matcher(line);
        StringBuilder b = new StringBuilder();
        while (mm.find()) {
            String v = slot(mm.group(1), vars);
            if (v == null || v.isEmpty()) return null;
            mm.appendReplacement(b, Matcher.quoteReplacement(v));
        }
        mm.appendTail(b);
        String s = b.toString();
        // ((a|b|c)) -> one of them
        Matcher alt = Pattern.compile("\\(\\(([^()]*)\\)\\)").matcher(s);
        StringBuilder c = new StringBuilder();
        while (alt.find()) {
            String[] opts = alt.group(1).split("\\|");
            alt.appendReplacement(c, Matcher.quoteReplacement(opts[r.nextInt(opts.length)]));
        }
        alt.appendTail(c);
        String done = c.toString().replaceAll("\\s{2,}", " ").trim();
        Matcher sent = Pattern.compile("((?<!\\.)[.!?~] )([a-z])").matcher(done);
        StringBuilder d2 = new StringBuilder();
        while (sent.find()) sent.appendReplacement(d2, Matcher.quoteReplacement(sent.group(1) + sent.group(2).toUpperCase(Locale.ROOT)));
        sent.appendTail(d2);
        done = d2.toString();
        if (!done.isEmpty() && Character.isLowerCase(done.charAt(0))) done = Character.toUpperCase(done.charAt(0)) + done.substring(1);
        return done;
    }

    private String slot(String name, Map<String, String> vars) {
        if (vars.containsKey(name)) return vars.get(name);
        if (name.startsWith("her:")) return her(name.substring(4))[0];
        if (name.startsWith("fact:")) return m.facts.getOrDefault(name.substring(5), "");
        return switch (name) {
            case "pet" -> w.pet();
            case "name" -> w.herName();
            case "you" -> {
                String n = m.facts.getOrDefault("name", "");
                yield !n.isEmpty() && r.nextBoolean() ? n : w.hisName();
            }
            case "time" -> timeWord();
            case "biome" -> w.biome();
            case "clock" -> clock();
            case "mob" -> w.nearbyMob();
            case "want" -> {
                ensureWant();
                yield m.want;
            }
            case "herday" -> m.herDay.isEmpty() ? "" : herDayText(2);
            case "deed" -> hisDayDeed();
            case "like" -> m.likes.isEmpty() ? "" : new ArrayList<>(m.likes).get(r.nextInt(m.likes.size()));
            case "fav" -> "";
            default -> null;
        };
    }

    private Parsed lastParsed;

    /**
     * She picks up how he talks: his little "~", stretched words ("pleaaase"), his 💙 and 🥺. She keeps a count of his
     * habits (so it sticks over time) and answers in the same voice.
     */
    private void mirror(Reply out) {
        Parsed p = lastParsed;
        lastParsed = null;
        if (p == null || out.lines.isEmpty()) return;
        habit("tilde", p.tilde);
        habit("stretch", p.stretched);
        habit("heart", p.heartEmoji);
        habit("plead", p.pleadEmoji);
        int tilde = habitLevel("tilde"), stretch = habitLevel("stretch"), heart = habitLevel("heart"), plead = habitLevel("plead");
        int last = out.lines.size() - 1;
        String l = out.lines.get(last);
        if ((p.tilde || tilde >= 2) && !l.endsWith("~") && !l.endsWith("?") && r.nextInt(3) != 0)
            l = l.replaceAll("[.!]+$", "") + "~";
        if ((p.stretched || stretch >= 3) && r.nextInt(3) == 0) l = stretchOne(l);
        if ((p.heartEmoji || heart >= 3) && !l.matches("(?s).*(💙|❤|♥|💕).*") && r.nextInt(2) == 0) l = l + " 💙";
        else if ((p.pleadEmoji || plead >= 3) && !l.contains("🥺") && r.nextInt(4) == 0) l = l + " 🥺";
        out.lines.set(last, l);
        // his nickname for her, now and then
        String nick = m.facts.getOrDefault("nick", "");
        if (!nick.isEmpty() && r.nextInt(30) == 0 && out.lines.size() < 3) out.lines.add(pick("Your " + nick + " loves you~", "...I like it when you call me " + nick + ". Just saying~"));
    }

    private String pick(String... o) {
        return o[r.nextInt(o.length)];
    }

    private void habit(String k, boolean used) {
        int n = 0;
        try {
            n = Integer.parseInt(m.facts.getOrDefault("style_" + k, "0"));
        } catch (NumberFormatException ignored) {
        }
        n = used ? Math.min(20, n + 2) : Math.max(0, n - 1);
        m.facts.put("style_" + k, String.valueOf(n));
    }

    private int habitLevel(String k) {
        try {
            return Integer.parseInt(m.facts.getOrDefault("style_" + k, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static final String[][] STRETCH = {{"\\bso\\b", "sooo"}, {"\\bplease\\b", "pleeease"}, {"\\bhi\\b", "hiii"}, {"\\byou\\b", "youuu"},
        {"\\bbaby\\b", "babyyy"}, {"\\bmine\\b", "miiine"}, {"\\bokay\\b", "okaaay"}, {"\\bmuch\\b", "muuuch"}, {"\\bcute\\b", "cuuute"}, {"\\byay\\b", "yaaay"}};

    private String stretchOne(String l) {
        int start = r.nextInt(STRETCH.length);
        for (int i = 0; i < STRETCH.length; i++) {
            String[] st = STRETCH[(start + i) % STRETCH.length];
            String n = l.replaceFirst(st[0], st[1]);
            if (!n.equals(l)) return n;
        }
        return l;
    }

    private Reply finish(Reply out, boolean texting) {
        if (out.isEmpty()) return out;
        mirror(out);
        for (String l : out.lines) m.said(l);
        if (texting) {
            List<String> t = new ArrayList<>();
            for (String l : out.lines) {
                String s = Texting.style(l, r);
                if (!s.isBlank()) t.add(s);
            }
            out.lines.clear();
            out.lines.addAll(t);
        }
        return out;
    }

    private boolean endsWithQuestion(Reply out) {
        return !out.lines.isEmpty() && out.lines.get(out.lines.size() - 1).replaceAll("[~♥ !.]+$", "").endsWith("?");
    }

    // ---------------------------------------------------------------- helpers

    private long now() {
        return w.day() * 24000L + w.time();
    }

    private static Map<String, String> vars(String... kv) {
        Map<String, String> v = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) v.put(kv[i], kv[i + 1] == null ? "" : kv[i + 1]);
        return v;
    }

    private String tierKey() {
        int t = w.tier();
        return t <= 1 ? "low" : t <= 3 ? "mid" : "high";
    }

    private String moodKey() {
        int mo = w.mood();
        return mo >= 70 ? "happy" : mo >= 40 ? "ok" : "low";
    }

    /** How she feels: happy, okay, low, lonely, clingy, sleepy. */
    private String feelKey() {
        if (w.mood() < 35) return "low";
        if (!w.together() && w.tier() >= 2) return "lonely";
        if (isNight() && w.time() > 17000) return "sleepy";
        if (w.clingy()) return "clingy";
        return w.mood() >= 70 ? "happy" : "okay";
    }

    private String timeKey() {
        long t = w.time();
        if (t >= 23000 || t < 6000) return "morning";
        if (t < 11500) return "afternoon";
        if (t < 13500) return "evening";
        return "night";
    }

    private String timeWord() {
        return switch (timeKey()) {
            case "morning" -> "this morning";
            case "afternoon" -> "this afternoon";
            case "evening" -> "this evening";
            default -> "tonight";
        };
    }

    private boolean isNight() {
        long t = w.time();
        return t >= 13000 && t < 23000;
    }

    private boolean isSunset() {
        long t = w.time();
        return t >= 11500 && t < 13000;
    }

    /** "about 7 in the evening". */
    private String clock() {
        long t = w.time();
        int hour = (int) ((t / 1000 + 6) % 24);
        int h12 = hour % 12 == 0 ? 12 : hour % 12;
        String part = hour < 5 ? "at night" : hour < 12 ? "in the morning" : hour < 17 ? "in the afternoon" : hour < 21 ? "in the evening" : "at night";
        return (t % 1000 < 250 ? "" : "almost ") + (t % 1000 < 250 ? h12 : (h12 % 12) + 1) + " " + part;
    }

    private void ensureWant() {
        if (m.want.isEmpty() || m.wantDay != w.day()) {
            List<String> wants = Bank.get("wants");
            if (wants.isEmpty()) return;
            m.want = wants.get(r.nextInt(wants.size()));
            m.wantDay = w.day();
        }
    }

    /** "cooked, then watered the crops, then watched TV". */
    private String herDayText(int max) {
        List<String> parts = new ArrayList<>();
        int from = Math.max(0, m.herDay.size() - max);
        for (int i = from; i < m.herDay.size(); i++) {
            List<String> ph = Bank.get("herday." + m.herDay.get(i));
            if (!ph.isEmpty()) parts.add(ph.get(r.nextInt(ph.size())));
        }
        if (parts.isEmpty()) return "";
        if (parts.size() == 1) return parts.get(0);
        return String.join(", then ", parts.subList(0, parts.size() - 1)) + ", and then " + parts.get(parts.size() - 1);
    }

    /** Something you did today worth bringing up: "mined 140 blocks", "beat 12 monsters", "found 3 diamonds". */
    private String hisDayDeed() {
        long d = w.day();
        int dia = m.his(d, "diamonds"), mobs = m.his(d, "mobs"), mined = m.his(d, "mined"), built = m.his(d, "built"), died = m.his(d, "died"), wood = m.his(d, "wood");
        if (dia > 0) return "found " + (dia == 1 ? "a diamond" : dia + " diamonds");
        if (mobs >= 5) return "beat " + mobs + " monsters";
        if (built >= 40) return "placed " + built + " blocks building";
        if (mined >= 60) return "mined " + mined + " blocks";
        if (wood >= 20) return "chopped " + wood + " logs";
        if (died > 0) return "survived even after dying " + (died == 1 ? "once" : died + " times");
        return "";
    }

    private String lastCategory() {
        for (String t : m.topics) {
            String k = kindToCat(Understand.VOCAB.getOrDefault(t, ""));
            if (!k.isEmpty()) return k;
        }
        return "";
    }

    private static String kindToCat(String kind) {
        return switch (kind) {
            case "color", "food", "animal", "season", "flower", "place", "time", "music", "mob", "ore" -> kind;
            case "activity" -> "hobby";
            default -> "";
        };
    }

    private static String kindOf(String x) {
        for (Map.Entry<String, String> e : Understand.VOCAB.entrySet()) if (x.contains(e.getKey())) return e.getValue();
        return "";
    }

    private static String catWord(String cat) {
        return switch (cat) {
            case "place" -> "place";
            case "time" -> "time of day";
            case "music" -> "music";
            case "hobby" -> "thing to do";
            case "mob" -> "mob";
            default -> cat;
        };
    }

    private static boolean same(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
        String x = a.toLowerCase(Locale.ROOT).replaceAll("s$", "").trim(), y = b.toLowerCase(Locale.ROOT).replaceAll("s$", "").trim();
        return x.equals(y);
    }

    private static String cap(String s) {
        if (s.isEmpty()) return s;
        StringBuilder b = new StringBuilder();
        for (String part : s.split(" ")) {
            if (part.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return b.toString();
    }

    /** The first sentence of a diary line, without its ending: "Our first kiss!!! I can't stop smiling." -> "our first kiss". */
    private static String memoryText(String s) {
        String first = s.split("(?<=[.!?])\\s+")[0].replaceAll("[.!?~]+$", "").trim();
        return lowerFirst(first);
    }

    /** "nether" -> "the Nether". */
    private static String pretty(String x) {
        return switch (x) {
            case "nether", "the nether" -> "the Nether";
            case "end", "the end" -> "the End";
            default -> x;
        };
    }

    private static String lowerFirst(String s) {
        if (s.isEmpty()) return s;
        if (s.length() > 1 && Character.isUpperCase(s.charAt(1))) return s;
        if (s.startsWith("I ") || s.startsWith("I'")) return s;
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
