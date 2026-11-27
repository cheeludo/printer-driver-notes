package com.beckytidus.girlfriendmod.anim;

import java.util.Locale;

/**
 * Emote numbers synced from the server, and the animation each one plays
 * (animations/emote_&lt;name&gt;.json — drop a file with the same name in your config to restyle it).
 */
public final class Emotes {
    public static final int NONE = 0;
    public static final int CROUCH = 1;
    public static final int NOD = 2;
    public static final int HUG = 3;
    public static final int KISS = 4;
    public static final int DANCE = 5;
    public static final int WAVE = 6;
    public static final int HIGHFIVE = 7;
    public static final int POUT = 8;
    public static final int EAT = 9;
    public static final int HAPPY = 10;
    public static final int FOLLOW = 11;
    public static final int STAY = 12;
    public static final int SPIN = 13;
    public static final int OFFER = 14;
    public static final int CHEER = 15;
    public static final int BEG = 16;
    public static final int HEADPAT = 17;
    public static final int SHY = 18;
    public static final int SIT_DOWN = 19;
    public static final int STAND_UP = 20;
    public static final int UMBRELLA = 21;
    public static final int TREMBLE = 22;
    public static final int THROW = 23;
    public static final int SELFIE = 24;
    // the things she used to type as *actions*
    public static final int GIGGLE = 25;
    public static final int HUM = 26;
    public static final int LEAN = 27;
    public static final int HIDE_FACE = 28;
    public static final int THINK = 29;
    public static final int HAIR_TWIRL = 30;
    public static final int STRETCH = 31;
    public static final int YAWN = 32;
    public static final int POINT = 33;
    public static final int POKE = 34;
    public static final int BOUNCE = 35;
    public static final int WIGGLE = 36;
    public static final int PEEK = 37;
    public static final int CROSS_ARMS = 38;
    public static final int SHRUG = 39;
    public static final int GASP = 40;
    public static final int BLOW_KISS = 41;
    public static final int CRY = 42;
    public static final int CURTSY = 43;
    public static final int SALUTE = 44;
    public static final int CLAP = 45;
    public static final int FAN = 46;
    public static final int SIGH = 47;
    public static final int POSE = 48;
    public static final int STOMP = 49;
    public static final int SWOON = 50;
    public static final int FIDGET = 51;
    public static final int WRITE = 52;
    public static final int SING = 53;
    public static final int TILT = 54;
    public static final int HEAD_SHAKE = 55;
    public static final int LOOK_AROUND = 56;

    private static final String[] NAMES = {
        "none", "crouch", "nod", "hug", "kiss", "dance", "wave", "highfive", "pout", "eat",
        "happy", "follow", "stay", "spin", "offer", "cheer", "beg", "headpat", "shy", "sit_down", "stand_up", "umbrella", "tremble", "throw", "selfie",
        "giggle", "hum", "lean", "hide_face", "think", "hair_twirl", "stretch", "yawn", "point", "poke", "bounce", "wiggle", "peek", "cross_arms", "shrug", "gasp", "blow_kiss", "cry", "curtsy", "salute", "clap", "fan", "sigh", "pose", "stomp", "swoon", "fidget", "write", "sing", "tilt", "head_shake", "look_around"
    };

    private Emotes() {
    }

    public static String name(int emote) {
        return emote > 0 && emote < NAMES.length ? NAMES[emote] : null;
    }

    public static String animationId(int emote) {
        String n = name(emote);
        return n == null ? null : "emote_" + n;
    }

    /** Emote number for a name like "hug", or NONE. */
    public static int byName(String name) {
        if (name == null) return NONE;
        String n = name.trim().toLowerCase(Locale.ROOT);
        if (n.startsWith("emote_")) n = n.substring(6);
        for (int i = 1; i < NAMES.length; i++) if (NAMES[i].equals(n)) return i;
        return NONE;
    }
}
