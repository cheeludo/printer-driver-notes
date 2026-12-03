package com.beckytidus.girlfriendmod.city;

/**
 * The rules of the wanted level, street-game style (pure numbers, tested in LogicTest; {@link Wanted} applies them):
 * <ul>
 * <li>Small stuff (bumping a car, a red light) only counts if a police car sees it, and never makes more than one star.
 * Nobody around: bump three cars inside a minute and someone calls it in (one star).</li>
 * <li>Going after the police is what raises it: ramming a police car is two stars, and it climbs with every ram (three
 * at 4, four at 8, five at 14). Taking a police car is two stars.</li>
 * <li>The police have to see you: a police car in range with a clear line to you. While they do, they know where you
 * are. When they lose sight of you, the stars flash and they search round where they last saw you. Get out of that
 * circle and stay unseen long enough, and they give up. Hiding inside the circle works too, just slower.</li>
 * <li>No dying: if they stop you, you're busted and let off.</li>
 * </ul>
 */
public final class WantedRules {
    private WantedRules() {}

    /** Bumps within a minute (with no police around) before someone calls it in. */
    public static final int REPORTS = 3;
    /** How long (ticks) a bump counts toward a call-in. */
    public static final int REPORT_WINDOW = 1200;
    /** Rams on police cars for each star past two: {3 stars, 4 stars, 5 stars}. */
    public static final int[] RAMS = {4, 8, 14};

    /** After something small (a bump, a red light). */
    public static int afterMinor(int stars, boolean copSaw) {
        return copSaw ? Math.max(stars, 1) : stars;
    }

    /** After a bump nobody official saw, with this many bumps in the last minute. */
    public static int afterReports(int stars, int recentBumps) {
        return stars == 0 && recentBumps >= REPORTS ? 1 : stars;
    }

    /** After ramming a police car (this many rams so far in this chase). */
    public static int afterCopHit(int stars, int rams) {
        int s = rams >= RAMS[2] ? 5 : rams >= RAMS[1] ? 4 : rams >= RAMS[0] ? 3 : 2;
        return Math.max(stars, s);
    }

    /** Taking a police car. */
    public static int afterStealingPoliceCar(int stars) {
        return Math.max(stars, 2);
    }

    /** How far a police car sees you from (blocks), more alert the more stars. */
    public static double sightRange(int stars) {
        return 36 + 6 * stars;
    }

    /** The search area's radius round where they last saw you (blocks). */
    public static double searchRadius(int stars) {
        return 60 + 40 * stars;
    }

    /** Ticks out of sight (outside the search area) to lose them. */
    public static int loseTicks(int stars, int base, int perStar) {
        return (base + perStar * stars) * 20;
    }

    /** How fast the lose-them clock runs: full speed outside the search area, a quarter inside it, stopped when seen. */
    public static double evadeRate(boolean seen, double fromLastSeen, int stars) {
        if (seen) return 0;
        return fromLastSeen > searchRadius(stars) ? 1.0 : 0.25;
    }

    /** Police cars after you. */
    public static int cops(int stars) {
        return stars <= 0 ? 0 : Math.min(5, stars + 1);
    }

    /** The police cars' cruising speed in a chase (blocks a tick). */
    public static double copSpeed(int stars) {
        return 0.46 + stars * 0.05;
    }
}
