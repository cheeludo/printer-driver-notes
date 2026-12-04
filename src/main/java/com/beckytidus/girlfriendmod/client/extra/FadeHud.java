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

    // ---------------------------------------------------------------- arriving somewhere far

    /** Black while the place you just jumped to comes in (so you never see it half there), at most this long. */
    public static final long CURTAIN_MAX_MS = 6000;
    /** How far round you (chunks) has to be there before the curtain lifts. */
    public static final int CURTAIN_RADIUS = 3;
    private static long curtainStart = -1, curtainLift = -1, chunksAt = -1;
    private static double lastX = Double.NaN, lastZ;
    private static Object lastLevel;
    /** For tests: curtains drawn, and how many lifted because everything was there (not on the time limit). */
    public static volatile int curtains, curtainsReady;
    /** The picture tests turn it on to test it. */
    public static volatile boolean curtainInTests;

    public static boolean curtainUp() {
        return curtainStart >= 0;
    }

    /** Every client tick: a jump of more than 64 blocks (travel, payphones, a scene moving you) brings the curtain down. */
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            lastX = Double.NaN;
            curtainStart = -1;
            return;
        }
        double x = mc.player.getX(), z = mc.player.getZ();
        boolean on = curtainInTests || System.getProperty("fabric.client.gametest") == null; // (the picture tests jump about all the time)
        if (on && !Double.isNaN(lastX) && lastLevel == mc.level && Math.hypot(x - lastX, z - lastZ) > 64) {
            curtainStart = System.currentTimeMillis();
            curtainLift = -1;
            chunksAt = -1;
            RenderReady.resetView(mc);
            curtains++;
        }
        lastX = x;
        lastZ = z;
        lastLevel = mc.level;
        if (curtainStart >= 0 && curtainLift < 0) {
            boolean ready = true;
            int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
            for (int dx = -CURTAIN_RADIUS; dx <= CURTAIN_RADIUS && ready; dx++)
                for (int dz = -CURTAIN_RADIUS; dz <= CURTAIN_RADIUS && ready; dz++)
                    if (!mc.level.getChunkSource().hasChunk(cx + dx, cz + dz)) ready = false;
            long now = System.currentTimeMillis();
            if (ready && chunksAt < 0) chunksAt = now;
            // all there, then drawn: the game says every section in view is built, or (far ones can take a while) a
            // second and a half has gone by since they all arrived (the near ones are built first)
            if (ready && now - curtainStart > 250 && (RenderReady.allCompiled(mc) || now - chunksAt > 1500)) {
                curtainLift = now + 200;
                curtainsReady++;
            } else if (now - curtainStart > CURTAIN_MAX_MS) curtainLift = now;
        }
        if (curtainLift >= 0 && System.currentTimeMillis() > curtainLift + 400) curtainStart = -1;
    }

    private static void curtain(GuiGraphicsExtractor graphics) {
        if (curtainStart < 0) return;
        long now = System.currentTimeMillis();
        float a = curtainLift < 0 || now < curtainLift ? 1f : 1f - (now - curtainLift) / 400f;
        int alpha = Math.round(Math.clamp(a, 0f, 1f) * 255);
        if (alpha <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        graphics.fill(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), alpha << 24);
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        curtain(graphics);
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
