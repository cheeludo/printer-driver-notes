package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A small grey line under the crosshair while you look at furniture you can use with her: "Right-click: Cuddle on the
 * couch". Only with empty hands and with her close by, so it stays out of the way.
 */
@Environment(EnvType.CLIENT)
public final class FurnitureHint {
    public static boolean enabled = true;
    private static net.minecraft.core.BlockPos lookingAt;
    private static long since;

    private FurnitureHint() {
    }

    /** What the hint says right now ("" = nothing). */
    public static String text(Minecraft mc) {
        if (!enabled || mc.player == null || mc.level == null || mc.gui.screen() != null || !mc.player.getMainHandItem().isEmpty()) return "";
        HitResult hit = mc.hitResult;
        // looking at her while she's busy at home: what she's up to
        if (hit instanceof net.minecraft.world.phys.EntityHitResult eh && eh.getEntity() instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity g
            && !g.getRoutineStatus().isEmpty()) return g.getDisplayNameForChat() + " · " + g.getRoutineStatus();
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) {
            lookingAt = null;
            return "";
        }
        var st = mc.level.getBlockState(bh.getBlockPos());
        if (!(st.getBlock() instanceof FurnitureBlock fb) || fb.sitId() == null) {
            lookingAt = null;
            return "";
        }
        if (!bh.getBlockPos().equals(lookingAt)) {
            lookingAt = bh.getBlockPos().immutable();
            since = System.currentTimeMillis();
        }
        if (System.currentTimeMillis() - since < 400) return ""; // only once you actually look at it
        if (QuickKeys.mine(mc) == null || QuickKeys.mine(mc).distanceToSqr(mc.player) > 24 * 24) return "";
        InteractionDef def = GirlfriendContent.interaction(fb.sitId());
        if (def == null) return "";
        return "Right-click: " + def.name;
    }

    public static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        String t = text(mc);
        if (t.isEmpty()) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        g.text(mc.font, t, w / 2 - mc.font.width(t) / 2, h / 2 + 12, 0xD0E8D8F0, true);
    }
}
