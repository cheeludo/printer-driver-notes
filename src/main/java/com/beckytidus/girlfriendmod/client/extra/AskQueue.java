package com.beckytidus.girlfriendmod.client.extra;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.client.Minecraft;

/**
 * Her yes/no questions on your side. One that comes while you're in another screen (a minigame, the shop, her
 * wardrobe, typing in chat) waits until you close it, instead of closing it on you. (A question there already is
 * replaced by the newer one.)
 */
public final class AskQueue {
    private static int entity = -1, seq;
    private static String question;
    /** For tests: questions that had to wait for a screen to close, and ones opened. */
    public static volatile int waited, opened;

    private AskQueue() {
    }

    public static void arrive(int entityId, int s, String q) {
        Minecraft mc = Minecraft.getInstance();
        if (q.equals("__close__")) {
            if (mc.gui.screen() instanceof AskScreen a && a.seq() == s) mc.gui.setScreen(null);
            if (question != null && seq == s) question = null;
            return;
        }
        entity = entityId;
        seq = s;
        question = q;
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof AskScreen)) waited++;
        tick(mc);
    }

    /** Opens the waiting question once no other screen is open. */
    public static void tick(Minecraft mc) {
        if (question == null || mc.level == null) return;
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof AskScreen)) return;
        if (!(mc.level.getEntity(entity) instanceof GirlFriendEntity gf)) {
            question = null;
            return;
        }
        String q = question;
        question = null;
        mc.gui.setScreen(new AskScreen(gf, seq, q));
        opened++;
        if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.5f);
    }

    public static boolean waiting() {
        return question != null;
    }
}
