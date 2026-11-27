package com.beckytidus.girlfriendmod.util;

import net.minecraft.world.level.Level;

/**
 * Real seasons on the in-game calendar: it snows everywhere it can rain from December to the middle of January,
 * and summer days are hot. Updated every tick on both sides from the calendar.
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
        winter = ModSettings.winterSnow && (m == 11 || m == 0 && GameCalendar.dayOfMonth(d) <= 4);
        summer = m >= 5 && m <= 7;
    }
}
