package com.beckytidus.girlfriendmod.talk;

import java.util.List;
import java.util.Random;

/** What she can see and knows right now. The game fills it in; tests use a fake one. */
public interface World {
    String herName();

    /** A sweet name for you ("baby", "honey"...), or your nickname. */
    String pet();

    /** Your name as she says it. */
    String hisName();

    /** 0 = just met ... 5 = soulmates. */
    int tier();

    /** 0..100 */
    int mood();

    boolean clingy();

    long day();

    /** 0..24000, 0 = sunrise. */
    long time();

    /** "clear", "rain", "thunder", "snow" */
    String weather();

    /** "plains", "cherry grove"... */
    String biome();

    /** "overworld", "nether", "end" */
    String dimension();

    /** What you're doing: "mining", "chopping", "farming", "digging", "building", "fighting", "fishing", "swimming", "riding", "flying", "exploring", "resting", "sleeping", "" */
    String hisActivity();

    /** What she's doing: "cook", "farm", "tidy", "tv", "animals", "protect", "following", "home", "sleepy", "busy" */
    String herActivity();

    /** You're right by her. */
    boolean together();

    float hisHealth();

    float hisHunger();

    boolean underground();

    /** A hostile mob near you ("zombie"), or "". */
    String nearbyMob();

    /** Her diary and first-times, in her words. */
    List<String> memories();

    /** Her profile answers: color, food, hobby, birthday, love, nick. "" if not set. */
    String profile(String key);

    /** A number fixed for her, so her opinions stay the same. */
    long seed();

    Random random();

    /** One of her older topic lines for this message (diamonds, creepers, rain...), or null. */
    /** What she's doing at home right now ("watering the plants"), or "". */
    default String herRoutine() {
        return "";
    }

    default String topicLine(String text) {
        return null;
    }
}
