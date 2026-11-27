package com.beckytidus.girlfriendmod.util;

import net.minecraft.world.level.Level;

/**
 * The in-game calendar: 12 months of 8 Minecraft days each (a 96-day year), starting Jan 1 of Year 1 on world day 0.
 * Holidays and your birthday are scaled into the 8-day months.
 */
public final class GameCalendar {
    public static final int DAYS_PER_MONTH = 8;
    public static final int MONTHS = 12;
    public static final int DAYS_PER_YEAR = DAYS_PER_MONTH * MONTHS;
    public static final String[] MONTH_NAMES = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    public static final String[] MONTH_FULL = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};

    private GameCalendar() {
    }

    /** Day number since the world began (0-based). */
    public static long day(Level level) {
        return Math.max(0, level.getOverworldClockTime() / 24000L);
    }

    public static int year(long day) {
        return (int) (day / DAYS_PER_YEAR) + 1;
    }

    /** 0 = January. */
    public static int month(long day) {
        return (int) ((day % DAYS_PER_YEAR) / DAYS_PER_MONTH);
    }

    /** 1..8 */
    public static int dayOfMonth(long day) {
        return (int) (day % DAYS_PER_MONTH) + 1;
    }

    public static long dayOf(int year, int month, int dom) {
        return (long) (year - 1) * DAYS_PER_YEAR + (long) month * DAYS_PER_MONTH + (dom - 1);
    }

    public static final String[] WEEKDAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    /** 0 = Monday ... 6 = Sunday (lazy Sundays!). */
    public static int dayOfWeek(long day) {
        return (int) (day % 7);
    }

    public static String format(long day) {
        return MONTH_NAMES[month(day)] + " " + dayOfMonth(day) + ", Year " + year(day);
    }

    public static String season(long day) {
        int m = month(day);
        return m == 11 || m <= 1 ? "Winter" : m <= 4 ? "Spring" : m <= 7 ? "Summer" : "Fall";
    }

    public static String seasonIcon(long day) {
        return switch (season(day)) {
            case "Winter" -> "❄";
            case "Spring" -> "✿";
            case "Summer" -> "☀";
            default -> "🍂";
        };
    }

    /** The holiday on this day, or null. */
    public static String holiday(long day) {
        int m = month(day), d = dayOfMonth(day);
        if (m == 0 && d == 1) return "New Year's Day";
        if (m == 1 && d == 4) return "Valentine's Day";
        if (m == 3 && d == 1) return "April Fools'";
        if (m == 9 && d == 8) return "Halloween";
        if (m == 10 && d == 7) return "Cozy Feast";
        if (m == 11 && d == 5) return "Christmas Eve";
        if (m == 11 && d == 6) return "Christmas";
        if (m == 11 && d == 8) return "New Year's Eve";
        return null;
    }

    /** A real "MM-DD" birthday scaled into the 8-day month. */
    public static int birthdayDayOfMonth(String mmdd) {
        try {
            int dd = Integer.parseInt(mmdd.substring(3, 5));
            return Math.max(1, Math.min(DAYS_PER_MONTH, (int) Math.ceil(dd * DAYS_PER_MONTH / 31.0)));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static int birthdayMonth(String mmdd) {
        try {
            return Integer.parseInt(mmdd.substring(0, 2)) - 1;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static boolean isBirthday(long day, String mmdd) {
        return mmdd != null && !mmdd.isEmpty() && month(day) == birthdayMonth(mmdd) && dayOfMonth(day) == birthdayDayOfMonth(mmdd);
    }
}
