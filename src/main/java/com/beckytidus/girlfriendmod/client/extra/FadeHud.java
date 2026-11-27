package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Full-screen fade to black and back, used to hide teleports in scenes. */
@Environment(EnvType.CLIENT)
public final class FadeHud {
    private static long start = -1;
    private static int out, hold, in;
    private static int color;

    private FadeHud() {
    }

    /** A quick white camera flash. */
    public static void flash() {
        start(1, 1, 6);
        color = 0xFFFFFF;
    }

    public static void start(int fadeOut, int stay, int fadeIn) {
        color = 0;
        out = Math.max(1, fadeOut);
        hold = Math.max(0, stay);
        in = Math.max(1, fadeIn);
        start = System.currentTimeMillis();
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (start < 0) return;
        float t = (System.currentTimeMillis() - start) / 50f; // in ticks
        float a;
        if (t < out) a = t / out;
        else if (t < out + hold) a = 1;
        else if (t < out + hold + in) a = 1 - (t - out - hold) / in;
        else {
            start = -1;
            return;
        }
        int alpha = Math.round(Math.clamp(a, 0f, 1f) * 255);
        Minecraft mc = Minecraft.getInstance();
        graphics.fill(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), alpha << 24 | color);
    }
}
