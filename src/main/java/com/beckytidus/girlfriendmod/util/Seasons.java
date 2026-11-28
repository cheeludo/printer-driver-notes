package com.beckytidus.girlfriendmod.util;

import net.minecraft.world.level.Level;

/**
 * Real seasons on the in-game calendar: it snows everywhere it can rain in December (only), and summer days are hot.
 * From January on, the leftover snow melts away around players in places that are normally too warm for it. Updated every tick on both sides from the calendar.
 */
public final class Seasons {
    /** Snow season (biomes that normally rain get snow instead). */
    public static volatile boolean winter;
    /** June to August. */
    public static volatile boolean summer;
    /** Set while asking a biome what it would normally do (bypasses the winter override). */
    public static final ThreadLocal<Boolean> BYPASS = ThreadLocal.withInitial(() -> false);

    private Seasons() {
    }

    public static void update(Level level) {
        if (level == null) return;
        long d = GameCalendar.day(level);
        int m = GameCalendar.month(d);
        winter = ModSettings.winterSnow && m == 11;
        summer = m >= 5 && m <= 7;
        if (!winter && level instanceof net.minecraft.server.level.ServerLevel sl && sl.getGameTime() % 10 == 0) meltAround(sl);
    }

    /** Outside winter: melt the season's leftover snow near players (only where the biome wouldn't snow on its own). */
    public static int meltAround(net.minecraft.server.level.ServerLevel level) {
        int melted = 0;
        var r = level.getRandom();
        for (var player : level.players()) {
            for (int i = 0; i < 48; i++) {
                int x = player.getBlockX() + r.nextInt(97) - 48, z = player.getBlockZ() + r.nextInt(97) - 48;
                if (!level.hasChunkAt(new net.minecraft.core.BlockPos(x, player.getBlockY(), z))) continue;
                net.minecraft.core.BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, new net.minecraft.core.BlockPos(x, 0, z)).below();
                if (!(level.getBlockState(top).getBlock() instanceof net.minecraft.world.level.block.SnowLayerBlock)) continue;
                boolean cold;
                BYPASS.set(true);
                try {
                    cold = level.getBiome(top).value().coldEnoughToSnow(top, level.getSeaLevel());
                } finally {
                    BYPASS.set(false);
                }
                if (!cold) {
                    level.removeBlock(top, false);
                    melted++;
                }
            }
        }
        return melted;
    }
}
