package com.beckytidus.girlfriendmod.talk;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads what you typed: slang and contractions, what kind of thing you said (a greeting, a question about her,
 * something about yourself...), what it's about, and the things you named. Plain Java, no Minecraft, so it can be
 * tested on its own.
 */
public final class Understand {
    public enum Act {
        GREETING, FAREWELL, GOODNIGHT, GOODMORNING, THANKS, APOLOGY, LOVE, MISS, KISS, HUG, COMPLIMENT, INSULT, FLIRT, LAUGH,
        YES, NO, MAYBE, HOW_ARE_YOU, WHAT_DOING, HER_DAY, HER_FAV, DO_YOU_LIKE, ARE_YOU, WHERE_ARE_YOU, WHAT_TIME, DO_YOU_LOVE_ME,
        WHAT_WANT, WHAT_DO, WHO_ARE_YOU, TELL_SECRET, TELL_JOKE, TELL_ABOUT_YOU, TELL_SOMETHING, WHY, OPINION, REMEMBER, WHAT_MY_FAV,
        WHAT_KNOW_ME, I_FEEL, I_LIKE, I_HATE, MY_FAV, I_DID, I_WILL, MY_NAME, BORED, PRAISE_ME, QUESTION, SHORT, CALL_HER, JEALOUS,
        PROMISE, CHEER_UP,
        // the way he talks to her
        GOOD_GIRL, BEG, CANT_SLEEP, THINKING_OF_YOU, IN_BED, WISH_CLOSER, NICKNAME, STAY, NEED_YOU, PROUD_OF_HER, ASK_SWEET, AWW,
        EMOJI_LOVE, PROTECT_HER, WHAT_ARE_WE, IM_BACK, HE_BUSY, WORTH_IT, SING, STORY, DREAM_ME, ALL_YOURS, SAY_MY_NAME, ASK_CLINGY,
        HEART_RACE, CANT_WAIT, MY_GIRL, TALK_LATER, FOREVER, HOLD_HAND, PLAY_HAIR, LISTEN_HER, HEAR_VOICE, TIRED_OF_DAY, WORKING_HARD,
        MISS_TOUCH, FAVORITE_PERSON, LUCKY, SHY_HIM, TEASE_HER, BAD_DAY, GOOD_DAY, SORRY_LATE
    }

    /** What we understood of one message. */
    public static final class Parsed {
        public final String raw;
        public final String text;
        public final Set<Act> acts = EnumSet.noneOf(Act.class);
        /** The thing a question or statement is about ("do you like {x}", "my favorite food is {x}"), cleaned up. */
        public String object = "";
        /** For favorites: the category ("color", "food"...). */
        public String category = "";
        /** His writing style in this message. */
        public boolean tilde, stretched, heartEmoji, pleadEmoji, lowercase;
        /** For feelings: the feeling word ("tired", "sad"...). */
        public String feeling = "";
        public final List<String> topics = new ArrayList<>();
        /** Things named that she knows about: "diamond", "creeper", "pizza"... with their kind. */
        public final Map<String, String> things = new LinkedHashMap<>();
        public int sentiment;
        public boolean question;
        public boolean aboutHer;
        public boolean aboutMe;
        public boolean negated;
        public int words;

        Parsed(String raw, String text) {
            this.raw = raw;
            this.text = text;
        }

        public boolean is(Act a) {
            return acts.contains(a);
        }

        public String thing(String kind) {
            for (Map.Entry<String, String> e : things.entrySet()) if (e.getValue().equals(kind)) return e.getKey();
            return "";
        }

        @Override
        public String toString() {
            return acts + " obj=" + object + " cat=" + category + " feel=" + feeling + " topics=" + topics + " things=" + things + " sent=" + sentiment + (question ? " ?" : "");
        }
    }

    // ---------------------------------------------------------------- normalising

    private static final String[][] SLANG = {
        {"u", "you"}, {"ya", "you"}, {"yu", "you"}, {"ur", "your"}, {"youre", "you are"}, {"you're", "you are"}, {"r", "are"}, {"im", "i am"}, {"i'm", "i am"},
        {"ive", "i have"}, {"i've", "i have"}, {"id", "i would"}, {"i'd", "i would"}, {"ill", "i will"}, {"i'll", "i will"}, {"dont", "do not"}, {"don't", "do not"},
        {"doesnt", "does not"}, {"doesn't", "does not"}, {"didnt", "did not"}, {"didn't", "did not"}, {"cant", "can not"}, {"can't", "can not"}, {"cannot", "can not"},
        {"wont", "will not"}, {"won't", "will not"}, {"isnt", "is not"}, {"isn't", "is not"}, {"arent", "are not"}, {"aren't", "are not"}, {"wasnt", "was not"},
        {"wasn't", "was not"}, {"whats", "what is"}, {"what's", "what is"}, {"wats", "what is"}, {"wat", "what"}, {"wut", "what"}, {"hows", "how is"}, {"how's", "how is"},
        {"wheres", "where is"}, {"where's", "where is"}, {"thats", "that is"}, {"that's", "that is"}, {"its", "it is"}, {"it's", "it is"}, {"lets", "let us"},
        {"let's", "let us"}, {"gonna", "going to"}, {"wanna", "want to"}, {"gotta", "got to"}, {"kinda", "kind of"}, {"sorta", "sort of"}, {"pls", "please"},
        {"plz", "please"}, {"plss", "please"}, {"thx", "thanks"}, {"ty", "thanks"}, {"tysm", "thanks"}, {"thanx", "thanks"}, {"bc", "because"}, {"cuz", "because"},
        {"coz", "because"}, {"cause", "because"}, {"rn", "right now"}, {"tbh", "honestly"}, {"ngl", "honestly"}, {"idk", "i do not know"}, {"idc", "i do not care"},
        {"wyd", "what are you doing"}, {"wbu", "what about you"}, {"hbu", "how about you"}, {"hru", "how are you"}, {"wya", "where are you"},
        {"ily", "i love you"}, {"ilysm", "i love you so much"}, {"luv", "love"}, {"lov", "love"}, {"bby", "baby"}, {"babe", "baby"}, {"gn", "good night"},
        {"gm", "good morning"}, {"nite", "night"}, {"goodnight", "good night"}, {"goodmorning", "good morning"}, {"mornin", "morning"}, {"tmrw", "tomorrow"},
        {"tmr", "tomorrow"}, {"2day", "today"}, {"2nite", "tonight"}, {"b4", "before"}, {"ppl", "people"}, {"sry", "sorry"}, {"srry", "sorry"}, {"soz", "sorry"},
        {"ok", "okay"}, {"k", "okay"}, {"kk", "okay"}, {"okk", "okay"}, {"okie", "okay"}, {"yea", "yeah"}, {"ye", "yeah"}, {"yah", "yeah"}, {"ya'll", "you all"},
        {"nah", "no"}, {"nope", "no"}, {"naw", "no"}, {"yep", "yes"}, {"yup", "yes"}, {"fav", "favorite"}, {"fave", "favorite"}, {"favourite", "favorite"},
        {"colour", "color"}, {"bf", "boyfriend"}, {"gf", "girlfriend"}, {"omw", "on my way"}, {"brb", "be right back"}, {"np", "no problem"}, {"tho", "though"},
        {"bout", "about"}, {"abt", "about"}, {"w/", "with"}, {"sum", "some"}, {"smth", "something"}, {"sth", "something"}, {"ik", "i know"}, {"iirc", "i think"},
        {"imo", "i think"}, {"cus", "because"}, {"y", "why"}, {"n", "and"}, {"da", "the"}, {"teh", "the"}, {"luvs", "loves"}, {"lil", "little"}, {"hun", "honey"},
    };
    private static final Map<String, String> SLANG_MAP = new LinkedHashMap<>();

    static {
        for (String[] s : SLANG) SLANG_MAP.put(s[0], s[1]);
    }

    /** Lower case, slang spelled out, repeated letters squashed ("hiiii" -> "hii"), punctuation spaced. */
    public static String normalise(String raw) {
        String s = raw.toLowerCase(Locale.ROOT).replace('’', '\'').replace('‘', '\'');
        s = s.replaceAll("([a-z])\\1{2,}", "$1$1");
        s = s.replaceAll("[\"“”]", " ");
        StringBuilder out = new StringBuilder();
        for (String w : s.split("\\s+")) {
            if (w.isEmpty()) continue;
            String core = w.replaceAll("^[^a-z0-9'<]+|[^a-z0-9'?!.]+$", "");
            String trail = w.substring(Math.min(w.length(), w.indexOf(core) + core.length()));
            String bare = core.replaceAll("[?!.]+$", "");
            String punct = core.substring(bare.length());
            String rep = SLANG_MAP.getOrDefault(bare, bare);
            if (out.length() > 0) out.append(' ');
            out.append(rep).append(punct).append(trail.replaceAll("[a-z0-9]", ""));
        }
        return out.toString().replaceAll("\\s+", " ").trim();
    }

    // ---------------------------------------------------------------- vocabulary

    /** Things she can recognise, by kind. */
    public static final Map<String, String> VOCAB = new LinkedHashMap<>();

    private static void vocab(String kind, String... words) {
        for (String w : words) VOCAB.put(w, kind);
    }

    static {
        vocab("color", "red", "blue", "green", "yellow", "purple", "pink", "black", "white", "orange", "brown", "gray", "grey", "cyan", "teal", "lavender",
            "gold", "silver", "magenta", "lime", "navy", "turquoise", "beige", "maroon", "violet", "indigo", "rainbow", "baby blue", "dark blue", "light blue");
        vocab("food", "pizza", "pasta", "burger", "burgers", "steak", "sushi", "tacos", "taco", "ice cream", "cake", "cookies", "cookie", "chocolate", "bread",
            "chicken", "fries", "salad", "soup", "ramen", "noodles", "rice", "pancakes", "waffles", "eggs", "bacon", "sandwich", "apple", "apples", "carrots",
            "potatoes", "fish", "salmon", "pie", "pumpkin pie", "candy", "donuts", "donut", "cereal", "mac and cheese", "spaghetti", "curry", "dumplings",
            "hot dogs", "nachos", "burritos", "melon", "watermelon", "strawberries", "berries", "sweet berries", "honey", "cheese", "milk", "coffee", "tea", "boba");
        vocab("animal", "cat", "cats", "dog", "dogs", "wolf", "wolves", "fox", "foxes", "bunny", "bunnies", "rabbit", "rabbits", "horse", "horses", "panda",
            "pandas", "parrot", "parrots", "axolotl", "axolotls", "bee", "bees", "frog", "frogs", "turtle", "turtles", "dolphin", "dolphins", "cow", "cows", "pig",
            "pigs", "sheep", "chicken", "chickens", "llama", "llamas", "goat", "goats", "camel", "camels", "sniffer", "armadillo", "armadillos", "otter", "bird", "birds",
            "hamster", "penguin", "penguins", "owl", "owls", "deer", "bear", "bears", "polar bear", "polar bears", "ocelot", "allay", "allays");
        vocab("mob", "creeper", "creepers", "zombie", "zombies", "skeleton", "skeletons", "spider", "spiders", "enderman", "endermen", "witch", "witches",
            "phantom", "phantoms", "slime", "slimes", "blaze", "blazes", "ghast", "ghasts", "piglin", "piglins", "warden", "wither", "ender dragon", "dragon",
            "pillager", "pillagers", "ravager", "drowned", "guardian", "guardians", "shulker", "shulkers", "silverfish", "vex", "evoker", "breeze", "creaking", "hoglin");
        vocab("ore", "diamond", "diamonds", "emerald", "emeralds", "iron", "gold ore", "netherite", "ancient debris", "coal", "copper", "redstone", "lapis",
            "amethyst", "quartz");
        vocab("place", "nether", "the end", "end", "ocean", "beach", "desert", "jungle", "forest", "mountains", "mountain", "snow", "taiga", "swamp", "village",
            "cave", "caves", "mineshaft", "stronghold", "temple", "mansion", "monument", "plains", "meadow", "cherry grove", "mushroom island", "badlands",
            "savanna", "river", "lake", "home", "house", "base", "bed", "kitchen", "garden", "farm", "pool", "hot spring");
        vocab("activity", "mining", "building", "fishing", "farming", "exploring", "fighting", "swimming", "sleeping", "cooking", "dancing", "singing", "reading",
            "drawing", "painting", "gaming", "games", "video games", "music", "movies", "shopping", "walking", "running", "flying", "riding", "trading",
            "enchanting", "brewing", "redstone", "speedrunning", "hiking", "camping", "stargazing", "cuddling", "kissing", "sleep", "naps", "napping", "school",
            "work", "homework", "studying", "anime", "sports", "football", "soccer", "basketball", "baseball", "gym", "working out", "coding", "modding", "minecraft");
        vocab("season", "spring", "summer", "autumn", "fall", "winter");
        vocab("time", "morning", "afternoon", "evening", "night", "midnight", "sunrise", "sunset", "dawn", "dusk");
        vocab("weather", "rain", "rainy", "storm", "storms", "thunder", "sun", "sunny", "snowy", "clouds", "cloudy", "wind");
        vocab("flower", "rose", "roses", "tulip", "tulips", "sunflower", "sunflowers", "lily", "lilies", "daisy", "daisies", "orchid", "orchids", "poppy",
            "poppies", "lilac", "peony", "cherry blossom", "cherry blossoms", "dandelion", "cornflower", "torchflower");
        vocab("music", "pop", "rock", "rap", "hip hop", "country", "jazz", "classical", "lofi", "lo-fi", "metal", "edm", "kpop", "k-pop", "r&b", "indie", "punk");
    }

    /** Feelings you might tell her about, and whether they're good. */
    public static final Map<String, Integer> FEELINGS = new LinkedHashMap<>();

    static {
        for (String w : new String[]{"tired", "sleepy", "exhausted", "sad", "down", "upset", "lonely", "bored", "sick", "stressed", "anxious", "scared",
            "nervous", "angry", "mad", "annoyed", "frustrated", "hungry", "starving", "cold", "hurt", "depressed", "overwhelmed", "dead", "burnt out", "burned out",
            "awful", "terrible", "bad", "meh", "not okay", "not good", "not great", "not well"})
            FEELINGS.put(w, -1);
        for (String w : new String[]{"happy", "good", "great", "fine", "okay", "excited", "amazing", "awesome", "fantastic", "wonderful", "relaxed", "calm",
            "chill", "proud", "loved", "better", "pumped", "hyped", "blessed", "content", "alright", "well", "lucky", "grateful", "full", "warm", "cozy"})
            FEELINGS.put(w, 1);
    }

    private static final Pattern WORD_SPLIT = Pattern.compile("[^a-z0-9&'\\-]+");

    // ---------------------------------------------------------------- the patterns

    private static Pattern p(String regex) {
        return Pattern.compile(regex);
    }

    private static final Pattern GREETING = p("^(hi+|hey+|hello+|heya|hiya|yo|sup|howdy|hai|helo|ello|hola|greetings|what is up|wassup|whats up)\\b");
    private static final Pattern FAREWELL = p("\\b(bye+|goodbye|see you|see ya|cya|gotta go|got to go|i have to go|i need to go|leaving now|later babe|talk later|ttyl|i am off|heading out|be right back|brb)\\b");
    private static final Pattern GOODNIGHT = p("\\b(good night|night night|sleep well|sweet dreams|going to bed|going to sleep|time for bed|i am going to sleep|bedtime)\\b");
    private static final Pattern GOODMORNING = p("\\b(good morning|morning( baby| babe| love| beautiful| cutie)?$|rise and shine|i am awake|just woke up|woke up)\\b");
    private static final Pattern THANKS = p("\\b(thanks|thank you|thank u|appreciate (it|you)|you are the best|youre the best|you are a lifesaver)\\b");
    private static final Pattern APOLOGY = p("\\b(sorry|my bad|forgive me|apologi[sz]e|i messed up|my fault)\\b");
    private static final Pattern LOVE = p("\\b(i love you|love you|i adore you|i am in love with you|<3|♥|❤|i love u)\\b|<3|♥|❤");
    private static final Pattern MISS = p("\\b(i miss(ed)? you|missed you|miss you|missing you)\\b");
    private static final Pattern KISS = p("\\b(kiss|kisses|smooch|mwah|muah|peck|make out)\\b|😘|💋");
    private static final Pattern HUG = p("\\b(hug|hugs|cuddle|cuddles|snuggle|hold me|hold you|come here)\\b|🤗");
    private static final Pattern COMPLIMENT = p("\\b(you are|you look|you seem|you are so|so|very|really|such a)\\s*(so |really |very |super |extremely |the most )?"
        + "(pretty|beautiful|cute|gorgeous|hot|sexy|adorable|lovely|stunning|amazing|perfect|sweet|smart|funny|kind|cool|awesome|the best|precious|angel|cutie|beauty|attractive|fine)\\b"
        + "|\\b(cutie|beautiful|gorgeous|hottie|angel|sweetheart|cutiepie|beauty)$|\\bnice (outfit|hair|dress|shoes|clothes|eyes|smile|body|look)\\b|\\b(love|like) your (outfit|hair|dress|shoes|clothes|eyes|smile|body|look|voice|laugh)\\b");
    private static final Pattern INSULT = p("\\b(you are (so |really )?(ugly|stupid|dumb|annoying|useless|boring|weird|fat|lame|mean|bad)|shut up|i hate you|go away|leave me alone|you suck|stupid|idiot|dumbass|loser)\\b");
    private static final Pattern FLIRT = p("\\b(you are mine|be mine|marry me|wanna date|want to date|date me|you are hot|you are sexy|come to bed|in bed|take you|kiss you|wink|😏|😉|;\\))\\b|😏|😉|;\\)");
    private static final Pattern LAUGH = p("^(lol+|lmao+|lmfao|haha+|hehe+|xd+|rofl|ha+|heh|😂|🤣)+[!.]*$|\\b(lol|lmao|haha+|hehe+)\\b|😂|🤣");
    private static final Pattern YES = p("^(yes+|yeah+|yea|yep|yup|sure|okay|of course|ofc|definitely|absolutely|totally|uh huh|mhm|mm hm|for sure|let us go|let us do it|i guess so|i think so|right|true|correct|exactly|always|y)\\b|^(i do|i am|i have|i did|i will)[!.~]*$");
    private static final Pattern NO = p("^(no+|nope|nah|not really|not now|never|no way|not at all|negative|n)\\b|^(i do not|i am not|i have not|i did not)[!.~]*$");
    private static final Pattern MAYBE = p("^(maybe|perhaps|possibly|idk|i do not know|not sure|i am not sure|hmm+|eh+|kind of|sort of|depends)\\b");
    private static final Pattern HOW_ARE_YOU = p("\\b(how are you|how you doing|how are you doing|how is it going|how have you been|how do you feel|how are things|you okay|are you okay|you good|are you good|you alright|are you alright|how is my (girl|baby|love|princess)|how is your (day|morning|evening|night) going)\\b");
    private static final Pattern WHAT_DOING = p("\\b(what are you doing|what you doing|what are you up to|what you up to|what is up with you|watcha doing|whatcha doing|what are you thinking)\\b|^(you up|are you up|you awake|are you awake|still up|you there|are you there)[?!]*$");
    private static final Pattern HER_DAY = p("\\b(how was your day|what did you do( today)?|how was your (morning|afternoon|evening|night)|did you have a good day|what did you get up to|anything happen|did anything happen|what have you been doing)\\b");
    private static final Pattern HER_FAV = p("\\bwhat is your favorite ([a-z ]{2,20}?)(\\?|$| to | in | of |!)|\\byour favorite ([a-z ]{2,20}?)(\\?|$)|\\bwhat (kind of|type of) ([a-z ]{2,20}) do you like\\b");
    private static final Pattern DO_YOU_LIKE = p("\\b(do you|you) (like|love|enjoy|hate|want|prefer) ([a-z0-9 '\\-]{2,30}?)(\\?|$| or |!)");
    private static final Pattern ARE_YOU = p("^(are you|you are|r you) ([a-z ]{2,20}?)(\\?|$)");
    private static final Pattern WHERE_ARE_YOU = p("\\b(where are you|where you at|where did you go|where are u)\\b");
    private static final Pattern WHAT_TIME = p("\\b(what time is it|what is the time|is it (day|night|morning|late)|what day is it)\\b");
    private static final Pattern DO_YOU_LOVE_ME = p("\\b(do you (love|like|miss|need|want) me|do you still love me|am i (your|the) (favorite|only|one|everything)|how much do you love me|you love me|are you mine|will you stay)\\b");
    private static final Pattern WHAT_WANT = p("\\b(what do you want|what would you like|what are you in the mood for|do you want anything|what do you need|anything you want)\\b");
    private static final Pattern WHAT_DO = p("\\b(what should we do|what do you want to do|what can we do|any ideas|i do not know what to do|what now|what next|where should we go|wanna do something|want to do something)\\b");
    private static final Pattern WHO_ARE_YOU = p("\\b(who are you|what is your name|tell me your name)\\b|^what are you[?!]*$");
    private static final Pattern TELL_SECRET = p("\\b(tell me a secret|any secrets|what is your secret|tell me something nobody knows)\\b");
    private static final Pattern TELL_JOKE = p("\\b(tell me a joke|say something funny|make me laugh|know any jokes|tell a joke)\\b");
    private static final Pattern TELL_ABOUT_YOU = p("\\b(tell me about (yourself|you)|who are you really|describe yourself|what are you like)\\b");
    private static final Pattern TELL_SOMETHING = p("\\b(tell me something|say something|talk to me|entertain me|speak to me|i want to talk|let us talk|can we talk)\\b");
    private static final Pattern WHY = p("^(why|why\\?|how come|but why|why not|what do you mean|wdym|really\\?|for real\\?|seriously\\?)\\b");
    private static final Pattern OPINION = p("\\bwhat do you think (of|about) ([a-z0-9 '\\-]{2,30}?)(\\?|$)|\\bhow do you feel about ([a-z0-9 '\\-]{2,30}?)(\\?|$)");
    private static final Pattern REMEMBER = p("\\b(do you remember|remember when|remember that|you remember|our first|our memories|best memory|favorite memory)\\b");
    private static final Pattern WHAT_MY_FAV = p("\\bwhat is my favorite ([a-z ]{2,20}?)(\\?|$)|\\bdo you know my favorite ([a-z ]{2,20}?)(\\?|$)");
    private static final Pattern WHAT_KNOW_ME = p("\\b(what do you know about me|tell me about me|what do you like about me|what do you love about me|why do you love me|what is my name|who am i)\\b");
    private static final Pattern I_FEEL = p("\\b(i am|i feel|i am feeling|feeling|i am so|i am really|i am kind of|i am a bit|i am a little|i feel so|i am just|i am very)( not)?( so| really| very| super| kind of| a bit| a little| pretty| just)? "
        + "(burnt out|burned out|not okay|not good|not great|not well|[a-z]+)\\b");
    private static final Pattern I_LIKE = p("\\bi (really |actually |also |kind of |totally |just )?(like|love|enjoy|adore) ([a-z0-9 '\\-]{2,30}?)(\\.|!|$| and | but | so | because )");
    private static final Pattern I_HATE = p("\\bi (really |kind of |just |totally )?(hate|do not like|can not stand|dislike) ([a-z0-9 '\\-]{2,30}?)(\\.|!|$| and | but | so | because )");
    private static final Pattern MY_FAV = p("\\bmy favorite ([a-z ]{2,20}?) is ([a-z0-9 '\\-&]{2,30}?)(\\.|!|$| and | but | because )|\\bmy favorite is ([a-z0-9 '\\-&]{2,30}?)(\\.|!|$)");
    private static final Pattern I_DID = p("\\bi (just |finally |already )?(found|killed|beat|built|made|got|mined|crafted|caught|tamed|explored|finished|won|lost|died|bought|broke|fixed|cooked|planted|discovered|saw|went to|visited) ([a-z0-9 '\\-]{1,30}?)(\\.|!|$| and | but | so | today| earlier)");
    private static final Pattern I_WILL = p("\\b(i am going to|i will|i am gonna|i need to|i have to|i want to|i should|i plan to|i am about to|going to go) ([a-z0-9 '\\-]{2,30}?)(\\.|!|$| and | but | so | today| later| tomorrow)");
    private static final Pattern MY_NAME = p("\\b(my name is|call me|i am called|you can call me) ([a-z][a-z0-9 ]{1,15}?)(\\.|!|$| and )");
    private static final Pattern BORED = p("\\b(i am bored|so bored|bored|nothing to do|boring)\\b");
    private static final Pattern PRAISE_ME = p("\\b(am i (a )?good boy|am i doing (good|well|okay)|did i do (good|well|okay)|are you proud( of me)?|good boy\\?|look what i (did|made|built|found))\\b");
    private static final Pattern JEALOUS = p("\\b(other girl|another girl|other girls|she is cute|she is pretty|she is hot|my ex|i met a girl|her friend|your friend is cute|ruby is|ivy is|valerie)\\b");
    private static final Pattern PROMISE = p("\\b(i promise|promise me|pinky promise|forever|always be with you|never leave|i will never leave|will you marry|marry me)\\b");
    private static final Pattern CHEER_UP = p("\\b(cheer up|do not be sad|it is okay|it will be okay|do not cry|i am here for you|it is fine|do not worry)\\b");
    private static final Pattern CALL_HER = p("^(baby|babe|honey|love|sweetie|darling|princess|cutie|beautiful|hun|sweetheart|my love|wifey|wife|girlfriend|mommy|mama|hey you)[!.?~ ]*$");

    private static final Pattern GOOD_GIRL = p("\\b(good girl|my good girl|such a good girl|what a good girl|best girl|good girlfriend)\\b");
    private static final Pattern BEG = p("\\b(please+|pleaase|pleease|pleasee|pls+|plz+|pretty please|pwease|pweese)\\b");
    private static final Pattern CANT_SLEEP = p("\\b(can not sleep|cant sleep|can't sleep|i can not fall asleep|not sleepy|still awake|up late|insomnia|keeps me up|keep me up|kept me up)\\b");
    private static final Pattern THINKING_OF_YOU = p("\\b(thinking (about|of) you|thought (about|of) you|you are on my mind|can not stop thinking|cant stop thinking|you are all i think about|always thinking about you)\\b");
    private static final Pattern IN_BED = p("\\b(in bed|snuggled|under the covers|in my blankets|laying down|lying down|cozy in bed|tucked in|in my bed)\\b");
    private static final Pattern WISH_CLOSER = p("\\b(why can not you|why cant you|i wish you (were|could)|wish you were here|i want you here|hear your heartbeat|next to me|sleep with me|lay with me|lie with me|be here with me|hold you for real|if only you were real|why are you not here)\\b");
    private static final Pattern NICKNAME = p("\\bcan i call you ([a-z]{2,15})\\b|\\bi will call you ([a-z]{2,15})\\b|\\byour nickname is ([a-z]{2,15})\\b");
    private static final Pattern STAY = p("\\b(stay with me|do not leave|dont leave|don't leave|stay here|stay right here|never go|do not go|stay a little longer|stay forever)\\b");
    private static final Pattern NEED_YOU = p("\\b(i need you|need you so|i need my girl|need you right now|i need a hug|i need you here)\\b");
    private static final Pattern PROUD_OF_HER = p("\\b(proud of you|so proud|you did so good|you did great|you are doing (so )?(good|great|amazing)|good job|great job|well done)\\b");
    private static final Pattern ASK_SWEET = p("\\b((text|send|tell|say|give) me something (sweet|cute|nice|loving)|say something sweet|be sweet to me|sweet talk me|tell me (something )?nice|tell me you love me|say you love me|make me smile)\\b");
    private static final Pattern AWW = p("^(a+w+|aw+|awh+|aww+ ?w*|omg|oh my god|stop+ (it)?|you are so sweet|that is so sweet|thats so sweet|my heart)[!.~ ♥💙🥺❤]*$");
    private static final Pattern EMOJI_LOVE = p("^[💙❤💕💖💗💓💞🥺🥰😍😘♥😊☺ ~<3]+$");
    private static final Pattern PROTECT_HER = p("\\b(i will protect you|i'll protect you|i got you|i've got you|you are safe|you're safe|i will keep you safe|nobody will hurt you|no one will hurt you|i am here)\\b");
    private static final Pattern WHAT_ARE_WE = p("\\b(what are we|are we dating|are we together|am i your boyfriend|are you my girlfriend|will you be my girlfriend|be my girlfriend|official)\\b");
    private static final Pattern IM_BACK = p("^(i am back|im back|i'm back|back+|i am home|im home|i'm home|home+|i have returned|i'm here|i am here now|guess who is back)[!.~ ♥💙]*$");
    private static final Pattern HE_BUSY = p("\\b(i am busy|im busy|i'm busy|i am working|at work|doing homework|studying|have to work|trying to get (a lot of )?things done|getting things done|so much to do)\\b");
    private static final Pattern WORTH_IT = p("\\b(worth it|so worth it|worth every|money'?s worth|worth the money)\\b");
    private static final Pattern SING = p("\\b(sing (to |for )?me|sing me|sing a song|can you sing)\\b");
    private static final Pattern STORY = p("\\b(tell me a story|bedtime story|story time|read me a story)\\b");
    private static final Pattern DREAM_ME = p("\\b(do you dream about me|dream (about|of) me|did you dream|what did you dream)\\b");
    private static final Pattern ALL_YOURS = p("\\b(i am (all )?yours|im (all )?yours|i'm (all )?yours|yours forever|only yours|i belong to you)\\b");
    private static final Pattern SAY_MY_NAME = p("\\b(say my name|what is my name|do you know my name)\\b");
    private static final Pattern ASK_CLINGY = p("\\b(be (more )?clingy|be jealous|talk to me (super )?(clingy|jealous|sweet)|get jealous|i like when you are (clingy|jealous))\\b");
    private static final Pattern HEART_RACE = p("\\b(my heart (races|is racing|beats|is beating|skips|melts|is melting|is pounding)|butterflies|you make my heart|heart races|heart is racing)\\b");
    private static final Pattern CANT_WAIT = p("\\b(can not wait to (see|talk to|hold) you|cant wait to (see|talk to|hold) you|can't wait to (see|talk to|hold) you|see you tomorrow|talk to you tomorrow|until tomorrow)\\b");
    private static final Pattern MY_GIRL = p("\\b(my girl|my sweet girl|my princess|my baby|my everything|my queen|my angel|my wife|my love)\\b");
    private static final Pattern FOREVER = p("\\b(forever and ever|forever and always|for the rest of my life|till the end|until the end|always and forever)\\b");
    private static final Pattern HOLD_HAND = p("\\b(hold my hand|holding hands|hold your hand|take my hand)\\b");
    private static final Pattern PLAY_HAIR = p("\\b(play with (my|your) hair|brush (my|your) hair|braid (my|your) hair|touch your hair)\\b");
    private static final Pattern LISTEN_HER = p("\\b(tell me (about it|everything)|i am listening|im listening|i'm listening|what is wrong|whats wrong|what's wrong|talk to me about it|you can tell me)\\b");
    private static final Pattern HEAR_VOICE = p("\\b(your voice|hear you|hear your voice|call me|voice call|facetime)\\b");
    private static final Pattern TIRED_OF_DAY = p("\\b(long day|rough day|exhausting day|tired from work|worn out|so tired today)\\b");
    private static final Pattern WORKING_HARD = p("\\b(working hard|grinding|been grinding|hard at work|been building all day|been mining all day)\\b");
    private static final Pattern MISS_TOUCH = p("\\b(miss your (touch|hugs|kisses|lips|arms|warmth|hands)|want to hold you|wanna hold you|want to kiss you|wanna kiss you|want to cuddle|wanna cuddle)\\b");
    private static final Pattern FAVORITE_PERSON = p("\\b(my favorite person|favorite human|favorite girl|you are my favorite|ur my favorite|my person)\\b");
    private static final Pattern LUCKY = p("\\b(so lucky|lucky to have you|i am lucky|blessed to have you|luckiest)\\b");
    private static final Pattern SHY_HIM = p("\\b(stop (it )?you are making me blush|you are making me blush|making me blush|i am blushing|im blushing|i'm blushing|shut up (you|u) are cute|you are embarrassing me)\\b");
    private static final Pattern TEASE_HER = p("\\b(you are so silly|silly girl|dork|goofball|weirdo|nerd|you are a dork)\\b");
    private static final Pattern BAD_DAY = p("\\b(bad day|worst day|today sucked|today was awful|today was bad|terrible day|everything went wrong)\\b");
    private static final Pattern GOOD_DAY = p("\\b(good day|great day|amazing day|best day|today was great|today was good|today was amazing)\\b");
    private static final Pattern SORRY_LATE = p("\\b(sorry i was gone|sorry for being gone|sorry i took so long|sorry i am late|sorry im late|sorry for leaving|sorry i left)\\b");

    private static final Pattern NEGATION = p("\\b(not|never|no|do not|does not|did not|is not|are not|can not|will not)\\b");
    private static final String[] POSITIVE = {"love", "like", "happy", "great", "good", "awesome", "amazing", "nice", "fun", "beautiful", "cute", "yay", "best",
        "perfect", "excited", "glad", "wonderful", "sweet", "proud", "win", "won", "found", "cool", "lol", "haha", "♥", "<3"};
    private static final String[] NEGATIVE = {"hate", "sad", "bad", "awful", "terrible", "angry", "mad", "tired", "died", "lost", "hurt", "sick", "bored",
        "annoying", "stupid", "ugh", "worst", "boring", "scared", "lonely", "cry", "crying", "upset", "stressed", "broke", "fail", "failed"};

    private Understand() {
    }

    public static Parsed read(String raw) {
        String text = normalise(raw);
        Parsed p = new Parsed(raw, text);
        String bare = text.replaceAll("[!.~]+$", "").trim();
        p.words = bare.isEmpty() ? 0 : bare.split("\\s+").length;
        p.question = raw.contains("?") || bare.matches("^(what|who|where|when|why|how|which|do|does|did|are|is|can|could|would|will|should|have|has|am|wanna|want to)\\b.*");
        p.aboutHer = bare.matches(".*\\b(you|your|yourself)\\b.*");
        p.aboutMe = bare.matches(".*\\b(i|my|me|myself|mine)\\b.*");
        p.negated = NEGATION.matcher(bare).find();
        if (p.words <= 2) p.acts.add(Act.SHORT);

        check(p, bare, GREETING, Act.GREETING);
        check(p, bare, FAREWELL, Act.FAREWELL);
        check(p, bare, GOODNIGHT, Act.GOODNIGHT);
        check(p, bare, GOODMORNING, Act.GOODMORNING);
        check(p, bare, THANKS, Act.THANKS);
        check(p, bare, APOLOGY, Act.APOLOGY);
        if (LOVE.matcher(text).find() && !bare.matches(".*\\bdo you love\\b.*")) p.acts.add(Act.LOVE);
        check(p, bare, MISS, Act.MISS);
        if (KISS.matcher(text).find()) p.acts.add(Act.KISS);
        if (HUG.matcher(text).find()) p.acts.add(Act.HUG);
        check(p, bare, COMPLIMENT, Act.COMPLIMENT);
        check(p, bare, INSULT, Act.INSULT);
        if (FLIRT.matcher(text).find()) p.acts.add(Act.FLIRT);
        if (LAUGH.matcher(text).find()) p.acts.add(Act.LAUGH);
        if (p.words <= 6) {
            check(p, bare, YES, Act.YES);
            if (!p.is(Act.YES)) check(p, bare, NO, Act.NO);
            if (!p.is(Act.YES) && !p.is(Act.NO)) check(p, bare, MAYBE, Act.MAYBE);
        }
        check(p, bare, HOW_ARE_YOU, Act.HOW_ARE_YOU);
        check(p, bare, WHAT_DOING, Act.WHAT_DOING);
        check(p, bare, HER_DAY, Act.HER_DAY);
        check(p, bare, WHERE_ARE_YOU, Act.WHERE_ARE_YOU);
        check(p, bare, WHAT_TIME, Act.WHAT_TIME);
        check(p, bare, DO_YOU_LOVE_ME, Act.DO_YOU_LOVE_ME);
        check(p, bare, WHAT_WANT, Act.WHAT_WANT);
        check(p, bare, WHAT_DO, Act.WHAT_DO);
        check(p, bare, WHO_ARE_YOU, Act.WHO_ARE_YOU);
        check(p, bare, TELL_SECRET, Act.TELL_SECRET);
        check(p, bare, TELL_JOKE, Act.TELL_JOKE);
        check(p, bare, TELL_ABOUT_YOU, Act.TELL_ABOUT_YOU);
        if (!p.is(Act.TELL_SECRET) && !p.is(Act.TELL_JOKE) && !p.is(Act.TELL_ABOUT_YOU)) check(p, bare, TELL_SOMETHING, Act.TELL_SOMETHING);
        if (p.words <= 4) check(p, bare, WHY, Act.WHY);
        check(p, bare, REMEMBER, Act.REMEMBER);
        check(p, bare, WHAT_KNOW_ME, Act.WHAT_KNOW_ME);
        check(p, bare, BORED, Act.BORED);
        check(p, bare, PRAISE_ME, Act.PRAISE_ME);
        check(p, bare, JEALOUS, Act.JEALOUS);
        check(p, bare, PROMISE, Act.PROMISE);
        check(p, bare, CHEER_UP, Act.CHEER_UP);
        check(p, bare, CALL_HER, Act.CALL_HER);
        check(p, bare, GOOD_GIRL, Act.GOOD_GIRL);
        if (BEG.matcher(bare).find() || raw.toLowerCase(Locale.ROOT).matches(".*\\bp+l+e+a+s+e+.*") && raw.matches(".*([a-zA-Z])\\1{2,}.*")) p.acts.add(Act.BEG);
        check(p, bare, CANT_SLEEP, Act.CANT_SLEEP);
        check(p, bare, THINKING_OF_YOU, Act.THINKING_OF_YOU);
        check(p, bare, IN_BED, Act.IN_BED);
        check(p, bare, WISH_CLOSER, Act.WISH_CLOSER);
        check(p, bare, STAY, Act.STAY);
        check(p, bare, NEED_YOU, Act.NEED_YOU);
        check(p, bare, PROUD_OF_HER, Act.PROUD_OF_HER);
        check(p, bare, ASK_SWEET, Act.ASK_SWEET);
        check(p, bare, AWW, Act.AWW);
        if (EMOJI_LOVE.matcher(raw.strip()).find()) p.acts.add(Act.EMOJI_LOVE);
        check(p, bare, PROTECT_HER, Act.PROTECT_HER);
        check(p, bare, WHAT_ARE_WE, Act.WHAT_ARE_WE);
        check(p, bare, IM_BACK, Act.IM_BACK);
        check(p, bare, HE_BUSY, Act.HE_BUSY);
        check(p, bare, WORTH_IT, Act.WORTH_IT);
        check(p, bare, SING, Act.SING);
        check(p, bare, STORY, Act.STORY);
        check(p, bare, DREAM_ME, Act.DREAM_ME);
        check(p, bare, ALL_YOURS, Act.ALL_YOURS);
        check(p, bare, SAY_MY_NAME, Act.SAY_MY_NAME);
        check(p, bare, ASK_CLINGY, Act.ASK_CLINGY);
        check(p, bare, HEART_RACE, Act.HEART_RACE);
        check(p, bare, CANT_WAIT, Act.CANT_WAIT);
        check(p, bare, MY_GIRL, Act.MY_GIRL);
        check(p, bare, FOREVER, Act.FOREVER);
        check(p, bare, HOLD_HAND, Act.HOLD_HAND);
        check(p, bare, PLAY_HAIR, Act.PLAY_HAIR);
        check(p, bare, LISTEN_HER, Act.LISTEN_HER);
        check(p, bare, HEAR_VOICE, Act.HEAR_VOICE);
        check(p, bare, TIRED_OF_DAY, Act.TIRED_OF_DAY);
        check(p, bare, WORKING_HARD, Act.WORKING_HARD);
        check(p, bare, MISS_TOUCH, Act.MISS_TOUCH);
        check(p, bare, FAVORITE_PERSON, Act.FAVORITE_PERSON);
        check(p, bare, LUCKY, Act.LUCKY);
        check(p, bare, SHY_HIM, Act.SHY_HIM);
        check(p, bare, TEASE_HER, Act.TEASE_HER);
        check(p, bare, BAD_DAY, Act.BAD_DAY);
        check(p, bare, GOOD_DAY, Act.GOOD_DAY);
        check(p, bare, SORRY_LATE, Act.SORRY_LATE);
        {
            Matcher nm = NICKNAME.matcher(bare);
            if (nm.find()) {
                p.acts.add(Act.NICKNAME);
                p.object = clean(first(nm, 1, 2, 3));
            }
        }
        // how he writes (for her to mirror it)
        p.tilde = raw.contains("~");
        p.stretched = raw.matches("(?s).*([a-zA-Z])\\1{2,}.*");
        p.heartEmoji = raw.matches("(?s).*(💙|❤|💕|💖|🥰|😍|♥|<3).*");
        p.pleadEmoji = raw.contains("🥺");
        p.lowercase = raw.equals(raw.toLowerCase(Locale.ROOT)) && raw.matches("(?s).*[a-z].*");

        Matcher m;
        if ((m = WHAT_MY_FAV.matcher(bare)).find()) {
            p.acts.add(Act.WHAT_MY_FAV);
            p.category = category(first(m, 1, 2));
        }
        if (!p.is(Act.WHAT_MY_FAV) && (m = HER_FAV.matcher(bare)).find()) {
            p.acts.add(Act.HER_FAV);
            p.category = category(first(m, 1, 3, 5));
        }
        if ((m = DO_YOU_LIKE.matcher(bare)).find() && !p.is(Act.DO_YOU_LOVE_ME) && !bare.matches(".*\\b(want to|wanna)\\b.*")) {
            String obj = clean(m.group(3));
            if (!obj.isEmpty() && !obj.matches("me|it|that|this|him|her|them|us")) {
                p.acts.add(Act.DO_YOU_LIKE);
                p.object = obj;
                if (m.group(2).equals("hate")) p.negated = true;
            }
        }
        if ((m = OPINION.matcher(bare)).find()) {
            p.acts.add(Act.OPINION);
            p.object = clean(first(m, 2, 4));
        }
        if ((m = ARE_YOU.matcher(bare)).find() && !p.is(Act.HOW_ARE_YOU)) {
            String adj = clean(m.group(2));
            if (!adj.isEmpty() && adj.split(" ").length <= 3 && !bare.startsWith("you are")) {
                p.acts.add(Act.ARE_YOU);
                p.object = adj;
            }
        }
        if ((m = MY_FAV.matcher(bare)).find()) {
            p.acts.add(Act.MY_FAV);
            p.category = category(m.group(1) == null ? "" : m.group(1));
            p.object = clean(first(m, 2, 4));
        }
        if (!p.is(Act.MY_FAV) && (m = I_LIKE.matcher(bare + ".")).find() && !bare.matches(".*\\bi love you\\b.*")) {
            String obj = clean(m.group(3));
            if (!obj.isEmpty() && !obj.matches("you|it|that|this|her|him|them|it here")) {
                p.acts.add(Act.I_LIKE);
                p.object = obj;
            }
        }
        if ((m = I_HATE.matcher(bare + ".")).find()) {
            String obj = clean(m.group(3));
            if (!obj.isEmpty() && !obj.matches("you|it")) {
                p.acts.add(Act.I_HATE);
                p.object = obj;
            } else if (obj.equals("you")) p.acts.add(Act.INSULT);
        }
        if ((m = I_FEEL.matcher(bare)).find()) {
            String f = m.group(4);
            if (FEELINGS.containsKey(f)) {
                p.acts.add(Act.I_FEEL);
                p.feeling = f;
                boolean not = m.group(2) != null;
                if (not) p.feeling = FEELINGS.get(f) > 0 ? "not " + f : "fine";
            }
        }
        if (p.feeling.isEmpty()) {
            for (Map.Entry<String, Integer> e : FEELINGS.entrySet()) {
                if (bare.matches("^(so |really |very |super |kind of |a bit |a little |pretty |just )?" + Pattern.quote(e.getKey()) + "( af| as hell| lol| today| rn| right now)?$")) {
                    p.acts.add(Act.I_FEEL);
                    p.feeling = e.getKey();
                }
            }
        }
        if ((m = I_DID.matcher(bare + ".")).find()) {
            p.acts.add(Act.I_DID);
            p.object = p.object.isEmpty() ? clean(m.group(2) + " " + m.group(3)) : p.object;
        }
        if ((m = I_WILL.matcher(bare + ".")).find() && !p.is(Act.FAREWELL) && !p.is(Act.GOODNIGHT)) {
            String what = clean(m.group(2));
            if (!what.isEmpty() && !what.matches("say|tell you|be honest|kiss you|hug you")) {
                p.acts.add(Act.I_WILL);
                if (p.object.isEmpty()) p.object = what;
            }
        }
        if ((m = MY_NAME.matcher(bare + ".")).find()) {
            p.acts.add(Act.MY_NAME);
            p.object = clean(m.group(2));
        }
        if (p.question && p.acts.stream().noneMatch(a -> a.name().startsWith("WHAT") || a.name().startsWith("HOW") || a.name().startsWith("DO_") || a.name().startsWith("ARE")
            || a.name().startsWith("WHERE") || a.name().startsWith("HER_") || a.name().startsWith("WHO") || a == Act.OPINION || a == Act.WHY || a == Act.PRAISE_ME))
            p.acts.add(Act.QUESTION);

        // things named
        String padded = " " + bare.replaceAll("[?!.,~]", " ") + " ";
        for (Map.Entry<String, String> e : VOCAB.entrySet()) {
            if (padded.contains(" " + e.getKey() + " ")) p.things.putIfAbsent(e.getKey(), e.getValue());
        }
        // sentiment
        int s = 0;
        for (String w : WORD_SPLIT.split(text)) {
            for (String pw : POSITIVE) if (w.equals(pw)) s++;
            for (String nw : NEGATIVE) if (w.equals(nw)) s--;
        }
        if (text.contains("<3") || text.contains("♥")) s++;
        if (p.negated && s != 0) s = -s / 2;
        p.sentiment = Integer.signum(s);
        return p;
    }

    private static void check(Parsed p, String text, Pattern pattern, Act act) {
        if (pattern.matcher(text).find()) p.acts.add(act);
    }

    private static String first(Matcher m, int... groups) {
        for (int g : groups) if (g <= m.groupCount() && m.group(g) != null) return m.group(g);
        return "";
    }

    /** "the color" -> "color", "kind of food" -> "food", "animal ever" -> "animal". */
    public static String category(String raw) {
        String c = clean(raw).replaceAll("^(kind of|type of|sort of) ", "").replaceAll(" (ever|in the world|of all time|thing|things)$", "").trim();
        return switch (c) {
            case "colour", "colors" -> "color";
            case "foods", "meal", "dish", "snack", "thing to eat", "dessert", "drink" -> c.equals("dessert") ? "dessert" : c.equals("drink") ? "drink" : "food";
            case "animals", "pet", "pets", "creature" -> "animal";
            case "mobs", "monster", "monsters" -> "mob";
            case "song", "songs", "band", "singer", "artist", "genre" -> "music";
            case "movie", "movies", "show", "shows", "film", "anime" -> "movie";
            case "game", "games", "video game" -> "game";
            case "flowers", "plant" -> "flower";
            case "biome", "biomes", "place", "places", "spot" -> "place";
            case "time of day", "time" -> "time";
            case "seasons" -> "season";
            case "block", "blocks" -> "block";
            case "hobby", "hobbies", "thing to do", "activity" -> "hobby";
            case "ore", "ores", "gem", "gems" -> "ore";
            default -> c;
        };
    }

    /** Trims filler off a captured phrase: "the creepers" -> "creepers", "playing minecraft with you" stays. */
    public static String clean(String s) {
        if (s == null) return "";
        String c = s.trim().replaceAll("[?!.,~]+$", "").replaceAll("^(the|a|an|some|my|your|to|really|so|very|just|also|actually) ", "").trim();
        c = c.replaceAll(" (too|though|lol|haha|ok|okay|a lot|so much|very much|honestly)$", "").trim();
        return c.length() > 40 ? c.substring(0, 40).trim() : c;
    }
}
