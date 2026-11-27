package com.beckytidus.girlfriendmod.dialogue;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class DelayedChatReply {
    private static final int TYPING_DELAY_TICKS = 30;
    private static final List<PendingReply> pending = new ArrayList<>();

    public static void schedule(ServerPlayer player, GirlFriendEntity gf, String message) {
        schedule(player, gf, message, true);
    }

    public static void schedule(ServerPlayer player, GirlFriendEntity gf, String message, boolean runChatResponse) {
        scheduleIn(player, gf, message, runChatResponse, TYPING_DELAY_TICKS);
    }

    /** She "types" for a moment first: longer replies take a little longer. */
    public static void scheduleTyped(ServerPlayer player, GirlFriendEntity gf, String message) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        // talking grows the relationship, but not faster than once every ten seconds
        int now = server.getTickCount();
        boolean counts = now - LAST_COUNTED.getOrDefault(gf.getUUID(), -10_000) >= 200;
        if (counts) LAST_COUNTED.put(gf.getUUID(), now);
        scheduleIn(player, gf, message, counts, Math.min(90, 18 + message.length() / 3));
    }

    private static final java.util.Map<java.util.UUID, Integer> LAST_COUNTED = new java.util.HashMap<>();

    public static void scheduleIn(ServerPlayer player, GirlFriendEntity gf, String message, boolean runChatResponse, int delay) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        pending.add(new PendingReply(server.getTickCount() + delay, player, gf, message, runChatResponse));
    }

    public static void sendImmediate(ServerPlayer player, GirlFriendEntity gf, String message, boolean runChatResponse) {
        if (player.hasDisconnected() || !gf.isAlive()) return;
        if (gf.level() != player.level()) return;
        gf.sayReply(message);
        if (runChatResponse) gf.onChatResponse();
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        Iterator<PendingReply> it = pending.iterator();
        while (it.hasNext()) {
            PendingReply p = it.next();
            if (now >= p.dueTick) {
                it.remove();
                if (p.player.hasDisconnected() || !p.gf.isAlive()) continue;
                if (p.gf.level() != p.player.level()) continue;
                p.gf.sayReply(p.message);
                if (p.runChatResponse) p.gf.onChatResponse();
            }
        }
    }

    private record PendingReply(int dueTick, ServerPlayer player, GirlFriendEntity gf, String message, boolean runChatResponse) {}
}
