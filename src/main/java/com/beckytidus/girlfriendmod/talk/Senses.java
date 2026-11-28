package com.beckytidus.girlfriendmod.talk;

import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What you've been doing lately (mining, chopping, fighting...), and your day's tally for her to bring up. */
public final class Senses {
    private record Last(long tick, String what) {
    }

    private static final Map<UUID, Last> BREAK = new HashMap<>();
    private static final Map<UUID, Long> FIGHT = new HashMap<>();

    private Senses() {
    }

    public static void init() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return;
            String kind = kind(state);
            if (kind.isEmpty()) return;
            BREAK.put(sp.getUUID(), new Last(sl.getGameTime(), kind));
            long day = GameCalendar.day(sl);
            String tally = switch (kind) {
                case "mining" -> "mined";
                case "chopping" -> "wood";
                case "farming" -> "harvest";
                default -> "dug";
            };
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            for (Mind m : Mind.ofOwner(sp.getUUID())) {
                m.hisDid(day, tally, 1);
                if (id.endsWith("diamond_ore")) m.hisDid(day, "diamonds", 1);
                if (id.endsWith("emerald_ore")) m.hisDid(day, "emeralds", 1);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) {
                for (Mind m : Mind.ofOwner(p.getUUID())) m.hisDid(GameCalendar.day((ServerLevel) p.level()), "died", 1);
                return;
            }
            if (entity instanceof net.minecraft.world.entity.monster.Enemy && source.getEntity() instanceof ServerPlayer hero) {
                FIGHT.put(hero.getUUID(), hero.level().getGameTime());
                for (Mind m : Mind.ofOwner(hero.getUUID())) m.hisDid(GameCalendar.day((ServerLevel) hero.level()), "mobs", 1);
            }
        });
    }

    private static String kind(BlockState s) {
        if (s.is(BlockTags.LOGS)) return "chopping";
        if (s.is(BlockTags.CROPS)) return "farming";
        if (s.is(BlockTags.MINEABLE_WITH_PICKAXE)) return "mining";
        if (s.is(BlockTags.MINEABLE_WITH_SHOVEL)) return "digging";
        return "";
    }

    /** "mining", "chopping", "farming", "digging", "building", "fighting", "fishing", "swimming", "riding", "flying", "exploring", "resting", "sleeping". */
    public static String activity(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (p.isSleeping()) return "sleeping";
        if (p.isFallFlying()) return "flying";
        if (p.isPassenger()) return "riding";
        if (p.fishing != null) return "fishing";
        Long f = FIGHT.get(p.getUUID());
        if ((f != null && now - f < 200) || (p.getLastHurtMob() != null && now - p.getLastHurtMobTimestamp() < 100)) return "fighting";
        Last b = BREAK.get(p.getUUID());
        if (b != null && now - b.tick() < 300) return b.what();
        if (com.beckytidus.girlfriendmod.util.BuildPeace.building(p)) return "building";
        if (p.isInWater() && p.isSwimming()) return "swimming";
        String under = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(p.blockPosition().below()).getBlock()).getPath();
        if (under.equals("black_concrete") || under.equals("polished_blackstone") || under.equals("yellow_concrete") || under.equals("polished_blackstone_slab")) return "city";
        double speed = p.getDeltaMovement().horizontalDistanceSqr();
        if (speed > 0.01) return "exploring";
        return "resting";
    }
}
