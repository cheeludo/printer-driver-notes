package com.beckytidus.girlfriendmod.client.car;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Your GPS mark (set from the travel menu's 📍 buttons): a pink marker on the minimap while you drive, and a small
 * line in the top-right corner when you're on foot, with the distance and an arrow. It clears itself when you get there.
 */
@Environment(EnvType.CLIENT)
public final class Gps {
    public static boolean active;
    public static double x, z;
    public static String label = "";
    /** A race checkpoint rather than a place: no "you've arrived" (the server moves it on). */
    public static boolean race;
    /** For tests. */
    public static int arrivals;
    /** Your wanted stars (0-5), from the server. */
    public static int wanted;
    /** The police lost sight of you: the stars flash, and they're searching round here (x, z, radius). */
    public static boolean searching;
    public static double searchX, searchZ, searchR;

    /** "3" or "3,search,x,z,r". */
    public static void setWanted(String s) {
        try {
            String[] f = s.split(",");
            wanted = Integer.parseInt(f[0].trim());
            searching = f.length >= 5 && f[1].equals("search");
            if (searching) {
                searchX = Double.parseDouble(f[2]);
                searchZ = Double.parseDouble(f[3]);
                searchR = Double.parseDouble(f[4]);
            }
            if (wanted == 0) searching = false;
        } catch (RuntimeException ignored) {
        }
    }

    /** The stars' colour now: steady gold while they see you, flashing while they search. */
    public static int starColor() {
        if (!searching) return 0xFFFFD54A;
        return (System.currentTimeMillis() / 350) % 2 == 0 ? 0xFFFFD54A : 0xFF6B5A2A;
    }
    /** A courier job's deadline (client game time), or 0. */
    public static long timerEnd;
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private Gps() {
    }

    public static void set(String data) {
        if (data == null || data.isEmpty()) {
            active = false;
            return;
        }
        String[] f = data.split("\\|", 4);
        try {
            x = Double.parseDouble(f[0]);
            z = Double.parseDouble(f[1]);
            label = f.length > 2 ? f[2] : "";
            race = f.length > 3 && (f[3].equals("race") || f[3].startsWith("job"));
            timerEnd = 0;
            if (f.length > 3 && f[3].startsWith("job:") && Minecraft.getInstance().level != null)
                timerEnd = Minecraft.getInstance().level.getGameTime() + Long.parseLong(f[3].substring(4)) * 20;
            active = true;
        } catch (NumberFormatException e) {
            active = false;
        }
    }

    /** "0:42" left on a courier job, or "" (no timer). */
    public static String timeLeft(Minecraft mc) {
        if (timerEnd == 0 || mc.level == null) return "";
        long t = Math.max(0, timerEnd - mc.level.getGameTime()) / 20;
        return String.format(java.util.Locale.ROOT, "⏱ %d:%02d", t / 60, t % 60);
    }

    /** The label as shown: with the time left on a job. */
    public static String shown(Minecraft mc) {
        String t = timeLeft(mc);
        return t.isEmpty() ? label : label + " " + t;
    }

    public static double distance(Minecraft mc) {
        return mc.player == null ? 0 : Math.hypot(x - mc.player.getX(), z - mc.player.getZ());
    }

    public static void tick(Minecraft mc) {
        if (!active || mc.player == null || race) return;
        if (distance(mc) < 14) {
            active = false;
            arrivals++;
            mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.6f);
            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal("📍 You've arrived: " + label).withColor(0xFF7EB6));
        }
    }

    /** The on-foot line (top right). In a car the minimap shows the mark instead. */
    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        if (mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity && Minimap.enabled) return;
        int w0 = mc.getWindow().getGuiScaledWidth(), y0 = 6 + (mc.player.getActiveEffects().isEmpty() ? 0 : 26);
        if (wanted > 0) {
            // the stars, under the GPS line (or in its place)
            String st = com.beckytidus.girlfriendmod.city.Wanted.starText(wanted);
            int sw = mc.font.width(st), sy = y0 + (active ? 14 : 0);
            g.fill(w0 - sw - 12, sy - 2, w0 - 4, sy + 10, 0x90000000);
            g.text(mc.font, st, w0 - sw - 8, sy, starColor(), false);
        }
        if (!active) return;
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        double world = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = net.minecraft.util.Mth.wrapDegrees(world - mc.player.getYRot());
        int idx = (int) Math.floorMod(Math.round(rel / 45.0), 8L);
        int d = (int) Math.hypot(dx, dz);
        String t = "📍 " + shown(mc) + " · " + (d < 1000 ? d + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000.0)) + " " + ARROWS[idx];
        int w = mc.getWindow().getGuiScaledWidth(), tw = mc.font.width(t);
        int y = 6 + (mc.player.getActiveEffects().isEmpty() ? 0 : 26);
        g.fill(w - tw - 12, y - 2, w - 4, y + 10, 0x90000000);
        g.text(mc.font, t, w - tw - 8, y, 0xFFFF9FCF, false);
    }
}
