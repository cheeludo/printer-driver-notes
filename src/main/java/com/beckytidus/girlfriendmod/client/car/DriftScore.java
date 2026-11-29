package com.beckytidus.girlfriendmod.client.car;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Drift points in any car but the van (Space is the handbrake): slide it and a counter climbs at the top of the screen (faster the harder and quicker
 * you slide). Straighten out for a moment and the drift is banked; a big one and she cheers. Your best is remembered.
 */
@Environment(EnvType.CLIENT)
public final class DriftScore {
    public static int current, best, lastBanked;
    private static int calm, showBanked;
    /** For tests. */
    public static int banked;

    private DriftScore() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || !(mc.player.getVehicle() instanceof CarEntity car) || !car.slides() || car.getControllingPassenger() != mc.player) {
            if (current > 0) bank(mc);
            if (showBanked > 0) showBanked--;
            return;
        }
        double speed = Math.hypot(car.getX() - car.xo, car.getZ() - car.zo);
        if (car.slip > 0.3f && speed > 0.35) {
            current += (int) Math.round(car.slip * speed * 40);
            calm = 0;
        } else if (current > 0 && ++calm > 30) bank(mc);
        if (showBanked > 0) showBanked--;
    }

    private static void bank(Minecraft mc) {
        lastBanked = current;
        banked++;
        best = Math.max(best, current);
        showBanked = 60;
        if (current >= 1500 && mc.player != null) mc.player.connection.sendCommand("girlfriend drift " + current);
        current = 0;
        calm = 0;
    }

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) return;
        int w = mc.getWindow().getGuiScaledWidth();
        String t = null;
        int col = 0xFFFF7EB6;
        if (current > 0) t = "DRIFT  " + String.format(java.util.Locale.ROOT, "%,d", current);
        else if (showBanked > 0 && lastBanked > 0) {
            t = "+" + String.format(java.util.Locale.ROOT, "%,d", lastBanked) + (lastBanked >= best ? "   NEW BEST!" : "   best " + String.format(java.util.Locale.ROOT, "%,d", best));
            col = 0xFFFFE08A;
        }
        if (t == null) return;
        int tw = mc.font.width(t);
        int y = 44;
        g.fill(w / 2 - tw / 2 - 6, y - 3, w / 2 + tw / 2 + 6, y + 11, 0x90000000);
        g.text(mc.font, t, w / 2 - tw / 2, y, col, true);
    }
}
