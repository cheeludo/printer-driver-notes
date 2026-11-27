package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.Random;

/**
 * Dreaming together: when you fall asleep with her right beside you, the night fades into a shared dream (a starry
 * sky, a pink moon, little floating islands, and the two of you holding hands) until morning.
 */
@Environment(EnvType.CLIENT)
public final class DreamHud {
    private DreamHud() {
    }

    private static final String[] DREAMS = {"You dream of floating islands... and her hand in yours.", "In your dream, she shows you a sky full of pink stars.",
        "You dream of a quiet beach. She's laughing, and she won't let go of your arm.", "You dream that you're dancing on a cloud with her.",
        "She's in your dream too. \"Don't wake up yet~ stay with me.\""};
    private static long sentForDay = -1;

    /** Client tick: note in the log when a dream would show (pictures hide the HUD). */
    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || !mc.player.isSleeping() || mc.player.getSleepTimer() != 60) return;
        for (GirlFriendEntity e : mc.level.getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(3)))
            if (e.isOwnedBy(mc.player)) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK dream ready: asleep beside her PASS");
    }

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.isSleeping()) return;
        GirlFriendEntity her = null;
        for (GirlFriendEntity e : mc.level.getEntitiesOfClass(GirlFriendEntity.class, mc.player.getBoundingBox().inflate(3))) if (e.isOwnedBy(mc.player)) her = e;
        if (her == null) return;
        float t = (mc.player.getSleepTimer() + 0f - 12) / 40f;
        if (t <= 0) return;
        float a = Math.min(1f, t);
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        long day = mc.level.getOverworldClockTime() / 24000L;
        Random r = new Random(day * 31 + 7);
        // the sky
        g.fillGradient(0, 0, w, h, argb(a, 0x1A1440), argb(a, 0x5A2E6E));
        long time = mc.level.getGameTime();
        for (int i = 0; i < 90; i++) {
            int sx = r.nextInt(w), sy = r.nextInt(h * 2 / 3);
            boolean tw = ((time / 6 + i) % 9) == 0;
            int c = i % 5 == 0 ? 0xFFB6D9 : 0xFFF6E0;
            g.fill(sx, sy, sx + (tw ? 2 : 1), sy + (tw ? 2 : 1), argb(a, c));
        }
        // the pink moon
        int mx = w * 3 / 4, my = h / 5, mr = Math.max(10, h / 14);
        for (int dy = -mr; dy <= mr; dy++) {
            int dx = (int) Math.sqrt(mr * mr - dy * dy);
            g.fill(mx - dx, my + dy, mx + dx, my + dy + 1, argb(a, 0xFFC2DE));
        }
        // floating islands, bobbing a little
        float bob = (float) Math.sin((time + 0f) / 20.0) * 3;
        island(g, a, w / 6, (int) (h * 0.62f + bob), w / 7);
        island(g, a, w * 2 / 3, (int) (h * 0.5f - bob), w / 9);
        int cx = w / 2, cy = (int) (h * 0.7f + bob * 0.5f);
        island(g, a, cx - w / 8, cy, w / 4);
        // the two of you, holding hands
        int s = Math.max(2, h / 120);
        person(g, a, cx - 5 * s, cy - 18 * s, s, 0x1A1A1A, 0x1E5AA8, 0x111114);   // you: black hair, blue jacket
        person(g, a, cx + 1 * s, cy - 17 * s, s, 0x8A6E64, 0xF4A6C8, 0xF4A6C8);   // her: brown hair, pink dress
        g.fill(cx - s, cy - 10 * s, cx + 2 * s, cy - 9 * s, argb(a, 0xF3D5C8)); // hands
        // a little heart above you
        heart(g, a, cx - s, cy - 24 * s - (int) Math.abs(bob), s);
        String line = DREAMS[(int) Math.floorMod(day, DREAMS.length)];
        if (a >= 1f) g.centeredText(mc.font, line, w / 2, h - 40, 0xFFFFE6F2);
        if (a >= 1f && sentForDay != day) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF DREAM drawing the dream (she's beside you)");
            sentForDay = day;
            ClientPlayNetworking.send(new GirlfriendActionPayload(her.getId(), "dream", ""));
        }
    }

    private static int argb(float a, int rgb) {
        return ((int) (a * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void island(GuiGraphicsExtractor g, float a, int x, int y, int w) {
        g.fill(x, y, x + w, y + 4, argb(a, 0x7BC86C));
        g.fill(x, y + 4, x + w, y + 9, argb(a, 0x8A5A3C));
        g.fill(x + w / 6, y + 9, x + w * 5 / 6, y + 14, argb(a, 0x6E4630));
        g.fill(x + w / 3, y + 14, x + w * 2 / 3, y + 19, argb(a, 0x5A3828));
        g.fill(x + w * 2 / 5, y - 6, x + w * 2 / 5 + 3, y, argb(a, 0xF0569B)); // a flower
    }

    private static void person(GuiGraphicsExtractor g, float a, int x, int y, int s, int hair, int top, int legs) {
        g.fill(x, y, x + 4 * s, y + 4 * s, argb(a, 0xF3D5C8));              // face
        g.fill(x, y, x + 4 * s, y + s, argb(a, hair));                        // hair
        g.fill(x - s / 2, y + s, x, y + 5 * s, argb(a, hair));
        g.fill(x, y + 4 * s, x + 4 * s, y + 10 * s, argb(a, top));            // body
        g.fill(x - s, y + 4 * s, x, y + 9 * s, argb(a, top));                 // arms
        g.fill(x + 4 * s, y + 4 * s, x + 5 * s, y + 9 * s, argb(a, top));
        g.fill(x + s / 2, y + 10 * s, x + 2 * s, y + 16 * s, argb(a, legs));  // legs
        g.fill(x + 2 * s, y + 10 * s, x + 3 * s + s / 2, y + 16 * s, argb(a, legs));
    }

    private static void heart(GuiGraphicsExtractor g, float a, int x, int y, int s) {
        int c = argb(a, 0xFF5C9A);
        g.fill(x, y, x + 2 * s, y + 2 * s, c);
        g.fill(x + 3 * s, y, x + 5 * s, y + 2 * s, c);
        g.fill(x - s / 2, y + s, x + 5 * s + s / 2, y + 3 * s, c);
        g.fill(x + s, y + 3 * s, x + 4 * s, y + 4 * s, c);
        g.fill(x + 2 * s, y + 4 * s, x + 3 * s, y + 5 * s, c);
    }
}
