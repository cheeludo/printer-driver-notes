package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets you build in peace: once you've placed or broken 10+ blocks in two minutes, and until 90 quiet seconds pass, she keeps chit-chat and
 * questions to herself (unless you just talked to her). Also: no hostile mobs appear inside her work areas.
 */
public final class BuildPeace {
    private static final long QUIET_MS = 90_000, CHAT_MS = 30_000, WINDOW_MS = 120_000;
    /** Fewer blocks than this in two minutes isn't "building" (a torch, a quick fix). */
    private static final int MIN_BLOCKS = 10;
    private static final Map<UUID, java.util.ArrayDeque<Long>> BUILT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> CHATTED = new ConcurrentHashMap<>();

    private BuildPeace() {
    }

    public static void register() {
        // no breaking or placing blocks while a scene is playing
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !com.beckytidus.girlfriendmod.interaction.InteractionSession.inScene(player));
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) ->
            !level.isClientSide() && com.beckytidus.girlfriendmod.interaction.InteractionSession.inScene(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
            !level.isClientSide() && com.beckytidus.girlfriendmod.interaction.InteractionSession.inScene(player)
                && player.getItemInHand(hand).getItem() instanceof BlockItem ? InteractionResult.FAIL : InteractionResult.PASS);
        // sneak + axe on a log, with her near: carve your initials in a heart (instead of stripping the log)
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!player.isShiftKeyDown() || !player.getItemInHand(hand).is(net.minecraft.tags.ItemTags.AXES)) return InteractionResult.PASS;
            if (!level.getBlockState(hit.getBlockPos()).is(net.minecraft.tags.BlockTags.LOGS) || !hit.getDirection().getAxis().isHorizontal()) return InteractionResult.PASS;
            if (level.isClientSide()) return com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(level, player, 8) != null ? InteractionResult.SUCCESS : InteractionResult.PASS;
            return player instanceof net.minecraft.server.level.ServerPlayer sp
                && com.beckytidus.girlfriendmod.interaction.LoveSpots.carve(sp, (net.minecraft.server.level.ServerLevel) level, hit.getBlockPos(), hit.getDirection())
                ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        // only real building counts: crops, seeds, flowers, torches and other things you walk through don't
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!state.getCollisionShape(level, pos).isEmpty()) markBuild(player);
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack held = player.getItemInHand(hand);
            if (level.isClientSide()) return InteractionResult.PASS;
            if (held.is(ItemRegistry.BUILDING_CHALK)) markBuild(player);
            else if (held.getItem() instanceof BlockItem bi && !bi.getBlock().defaultBlockState().getCollisionShape(level, hit.getBlockPos()).isEmpty()) markBuild(player);
            return InteractionResult.PASS;
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!(entity instanceof Mob mob) || !(entity instanceof Enemy) || mob.isPersistenceRequired() || mob.hasCustomName()) return;
            if (inHerArea(level, mob)) Later.run(1, () -> {
                if (!mob.isRemoved() && !mob.isPersistenceRequired()) mob.discard();
            });
        });
    }

    public static void markBuild(Player p) {
        long now = System.currentTimeMillis();
        java.util.ArrayDeque<Long> q = BUILT.computeIfAbsent(p.getUUID(), k -> new java.util.ArrayDeque<>());
        synchronized (q) {
            q.addLast(now);
            while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) q.removeFirst();
            while (q.size() > 64) q.removeFirst();
        }
    }

    public static void markChat(Player p) {
        CHATTED.put(p.getUUID(), System.currentTimeMillis());
    }

    /** You're building and haven't just been talking to her. */
    public static boolean building(Player p) {
        long now = System.currentTimeMillis();
        if (now - CHATTED.getOrDefault(p.getUUID(), 0L) < CHAT_MS) return false;
        java.util.ArrayDeque<Long> q = BUILT.get(p.getUUID());
        if (q == null) return false;
        synchronized (q) {
            if (q.isEmpty() || now - q.peekLast() > QUIET_MS) return false;
            int n = 0;
            for (long t : q) if (now - t <= WINDOW_MS) n++;
            return n >= MIN_BLOCKS;
        }
    }

    private static boolean inHerArea(ServerLevel level, Mob mob) {
        long col = GirlFriendEntity.column(mob.getBlockX(), mob.getBlockZ());
        for (GirlFriendEntity gf : level.getEntitiesOfClass(GirlFriendEntity.class, mob.getBoundingBox().inflate(160), GirlFriendEntity::hasZone)) {
            if (gf.getZone().contains(col)) return true;
        }
        return false;
    }
}
