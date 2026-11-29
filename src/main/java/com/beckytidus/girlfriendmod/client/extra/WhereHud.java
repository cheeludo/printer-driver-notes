package com.beckytidus.girlfriendmod.client.extra;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A small line at the top of the screen while she's away from you: "♥ June · 120 blocks ↗ · watering the plants",
 * or "♥ June · in the Nether". Hidden when she's close. Turn it off in Settings.
 */
@Environment(EnvType.CLIENT)
public final class WhereHud {
    public static boolean enabled = true;
    private static String name = "", dimension = "", status = "";
    private static int x, y, z;
    private static long at;

    private WhereHud() {
    }

    public static void update(com.beckytidus.girlfriendmod.network.WherePayload p) {
        name = p.name();
        x = p.x();
        y = p.y();
        z = p.z();
        dimension = p.dimension();
        status = p.status();
        at = System.currentTimeMillis();
    }

    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    /** The line, or "" when there's nothing to show. */
    public static String text(Minecraft mc) {
        if (!enabled || name.isEmpty() || mc.player == null || mc.level == null) return "";
        if (System.currentTimeMillis() - at > 120_000) return ""; // nothing heard for two minutes
        String here = mc.level.dimension().toString();
        if (!here.equals(dimension)) {
            String world = dimension.substring(dimension.lastIndexOf(" / ") + 3).replace("]", "").replace("minecraft:", "");
            world = world.equals("the_nether") ? "the Nether" : world.equals("the_end") ? "the End" : world.equals("overworld") ? "the Overworld" : world.replace('_', ' ');
            return "♥ " + name + " · in " + world + (status.isEmpty() ? "" : " · " + status);
        }
        double dx = x + 0.5 - mc.player.getX(), dz = z + 0.5 - mc.player.getZ();
        int dist = (int) Math.sqrt(dx * dx + dz * dz);
        if (dist < 24) return "";
        // the arrow is relative to where you're facing
        double angle = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
        int idx = (int) Math.floorMod(Math.round(angle / 45.0), 8L);
        return "♥ " + name + " · " + dist + " blocks " + ARROWS[idx] + (status.isEmpty() ? "" : " · " + status);
    }

    /** True while the line is on screen (the card over her head moves below it). */
    public static boolean showing;

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        showing = false;
        if (mc.gui.screen() != null || mc.gui.hud.isHidden()) return;
        String t = text(mc);
        if (t.isEmpty()) return;
        showing = true;
        int w = mc.getWindow().getGuiScaledWidth();
        int tw = mc.font.width(t);
        // under the date line, so they never overlap on a narrow window
        int y = 19;
        g.fill(w / 2 - tw / 2 - 4, y - 2, w / 2 + tw / 2 + 4, y + 10, 0x80000000);
        g.text(mc.font, t, w / 2 - tw / 2, y, 0xFFFFB6D9, false);
    }
}
