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
            race = f.length > 3 && f[3].equals("race");
            active = true;
        } catch (NumberFormatException e) {
            active = false;
        }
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
        if (!active || mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        if (mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity && Minimap.enabled) return;
        double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
        double world = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = net.minecraft.util.Mth.wrapDegrees(world - mc.player.getYRot());
        int idx = (int) Math.floorMod(Math.round(rel / 45.0), 8L);
        int d = (int) Math.hypot(dx, dz);
        String t = "📍 " + label + " · " + (d < 1000 ? d + "m" : String.format(java.util.Locale.ROOT, "%.1fkm", d / 1000.0)) + " " + ARROWS[idx];
        int w = mc.getWindow().getGuiScaledWidth(), tw = mc.font.width(t);
        int y = 6 + (mc.player.getActiveEffects().isEmpty() ? 0 : 26);
        g.fill(w - tw - 12, y - 2, w - 4, y + 10, 0x90000000);
        g.text(mc.font, t, w - tw - 8, y, 0xFFFF9FCF, false);
    }
}
