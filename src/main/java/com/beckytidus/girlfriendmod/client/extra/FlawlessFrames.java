package com.beckytidus.girlfriendmod.client.extra;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Sodium (on his PC) draws the world its own way: it builds what's in view a little at a time and decides what to
 * draw from its own list, so a picture camera moved somewhere new (a postcard lens, a selfie) could snap the frame
 * before the landmark - and the two of you - were drawn there (found Dec 5: postcards of an empty square). Sodium
 * offers the "flawless frames" switch for exactly this (made for replay / screenshot mods): while it's on, every frame
 * is finished before it's shown. Sodium hands us the switch through the "frex_flawless_frames" entry point; without
 * Sodium nothing calls this and {@link #set} does nothing.
 */
public final class FlawlessFrames implements Consumer<Function<String, Consumer<Boolean>>> {
    private static volatile Consumer<Boolean> handle;
    private static boolean on;
    /** For tests: whether a renderer gave us the switch, and how many times pictures turned it on. */
    public static volatile int turnedOn;

    @Override
    public void accept(Function<String, Consumer<Boolean>> provider) {
        handle = provider.apply("girlfriend-mod pictures");
    }

    public static boolean available() {
        return handle != null;
    }

    public static boolean isOn() {
        return on;
    }

    /** On while a picture camera is in charge; off again after. */
    public static void set(boolean want) {
        Consumer<Boolean> h = handle;
        if (h == null || want == on) return;
        on = want;
        if (want) turnedOn++;
        try {
            h.accept(want);
        } catch (RuntimeException ignored) {
        }
    }
}
