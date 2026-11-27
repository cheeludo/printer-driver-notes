package com.beckytidus.girlfriendmod.client.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Pink "Love" bar above the hotbar during cuddles: tap Shift to fill it. */
@Environment(EnvType.CLIENT)
public final class LoveMeterHud {
    private static final int W = 120;
    private static float shown;
    private static long bumpTime;

    private LoveMeterHud() {
    }

    public static void bump() {
        bumpTime = System.currentTimeMillis();
    }

    public static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.hud.isHidden() || mc.player == null) return;
        GirlFriendEntity gf = InteractionClient.current(mc);
        InteractionDef.Stage stage = InteractionClient.loveStage(gf);
        if (stage == null) {
            shown = 0;
            return;
        }
        float target = gf.getLoveMeter() / 100f;
        shown += (target - shown) * (target < shown ? 0.08f : 0.25f);
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int x0 = (w - W) / 2;
        int y = h - 86; // above the action bar text
        boolean pop = System.currentTimeMillis() - bumpTime < 150;

        String label = (pop ? "\u2665\u2665 " : "\u2665 ") + "Love";
        graphics.text(mc.font, label, x0, y - 11, 0xFFFF9FD0, true);
        String pct = Math.round(shown * 100) + "%";
        graphics.text(mc.font, pct, x0 + W - mc.font.width(pct), y - 11, 0xFFFFD6EC, true);

        graphics.fill(x0 - 1, y - 1, x0 + W + 1, y + 6, pop ? 0xFFFFC4E1 : 0xFFE37BB4);
        graphics.fill(x0, y, x0 + W, y + 5, 0xC0301826);
        int fill = Math.round(W * Math.clamp(shown, 0f, 1f));
        if (fill > 0) {
            graphics.fill(x0, y, x0 + fill, y + 5, 0xFFFF6FB5);
            graphics.fill(x0, y, x0 + fill, y + 2, 0xFFFFA6D3);
        }
        if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen) return; // the popup shows its own hint
        String hint = "Tap \u2665 Hold close to hold her";
        graphics.text(mc.font, hint, (w - mc.font.width(hint)) / 2, y + 8, 0xFFC9B6CF, true);
    }
}
