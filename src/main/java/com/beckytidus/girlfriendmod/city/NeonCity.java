package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Neon City: a huge cyberpunk downtown, 736 blocks across. A grid of glowing streets (purple kerbs, cyan centre lines,
 * lamp posts), a skyrail loop on pillars over the streets, and about a hundred dark glass towers with neon edges,
 * crowns and halos, getting taller toward the middle. Video screens wrap right round the towers in bands (the screens
 * meet at the corners, framed in light), and the mega tower in the middle, over 300 high, is screens nearly all the
 * way up. Lower buildings between them have rooftop billboards and neon names (all made up).
 *
 * <p>Layout from the corner (x east, z south): streets 16 wide every 120 blocks (at 0, 120, ... 720), the 36 blocks of
 * 104 between them; the mega tower fills the block from 256 to 360 both ways, the plaza where you arrive is the
 * crossing at 360..376.
 */
public final class NeonCity {
    public static final int W = 736, D = 736, STREET = 16, PITCH = 120, MEGA = 56;
    /** For tests: what the last build put up. */
    public static BlockPos lastOrigin, megaTop;
    public static int lastGround, screens, towers, wrapped, megaBands;

    private static final String[][] PALETTES = {
        // wall glass, band, mullion, neon edge, second neon
        {"black_stained_glass", "black_concrete", "gray_concrete", "pearlescent_froglight", "sea_lantern"},
        {"cyan_stained_glass", "black_concrete", "light_gray_concrete", "sea_lantern", "verdant_froglight"},
        {"purple_stained_glass", "black_concrete", "gray_concrete", "crying_obsidian", "pearlescent_froglight"},
        {"blue_stained_glass", "gray_concrete", "black_concrete", "sea_lantern", "pearlescent_froglight"},
        {"magenta_stained_glass", "black_concrete", "gray_concrete", "pearlescent_froglight", "ochre_froglight"},
        {"gray_stained_glass", "black_concrete", "polished_blackstone", "verdant_froglight", "sea_lantern"},
    };
    private static final String[] NAMES = {"NEON", "LUMEN", "VOLT", "NOVA", "ZERO", "KIRA", "HALO", "AURA", "PIXEL", "ORBIT", "SYNTH", "VEGA", "KOI", "NEXA"};

    private NeonCity() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        screens = towers = wrapped = megaBands = 0;
        int top = level.getMaxY() - 4;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 90, mc("polished_deepslate"));
        // the streets, one strip at a time
        for (int i = 0; i * PITCH < W; i++) {
            int s = i * PITCH;
            steps.add(b -> street(b, x0, z0, g, s, true));
            steps.add(b -> street(b, x0, z0, g, s, false));
        }
        // the blocks between them
        Random r = new Random(origin.asLong() ^ 0x9E0C17L);
        int n = (W - STREET) / PITCH;
        double mid = W / 2.0;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                int lx = i * PITCH + STREET, lz = j * PITCH + STREET;
                if (i == 2 && j == 2) {
                    steps.add(b -> mega(b, x0 + lx + (104 - MEGA) / 2, z0 + lz + (104 - MEGA) / 2, g, top));
                    continue;
                }
                double d = Math.hypot(lx + 52 - mid, lz + 52 - mid);
                // four spots in each block: towers, getting taller toward the middle, or a lower building with signs
                for (int ci = 0; ci < 2; ci++)
                    for (int cj = 0; cj < 2; cj++) {
                        int cx = lx + 4 + ci * 48, cz = lz + 4 + cj * 48;
                        int pal = r.nextInt(PALETTES.length), seed = r.nextInt();
                        if (r.nextInt(100) < 22) {
                            int h = 16 + r.nextInt(18), f = 20 + 4 * r.nextInt(3);
                            Direction face = ci == 0 ? Direction.WEST : Direction.EAST, face2 = cj == 0 ? Direction.NORTH : Direction.SOUTH;
                            steps.add(b -> lowBuilding(b, x0 + cx + (48 - f) / 2, z0 + cz + (48 - f) / 2, f, g, h, pal, seed, face, face2));
                        } else {
                            int f = new int[]{24, 32, 40}[r.nextInt(3)];
                            int hMax = (int) Math.max(60, 240 - d * 0.45);
                            int h = Math.min(top - g - 12, (int) (hMax * (0.55 + 0.45 * r.nextDouble())));
                            int bands = h > 150 ? 3 : h > 90 ? 2 : 1;
                            steps.add(b -> tower(b, x0 + cx + (48 - f) / 2, z0 + cz + (48 - f) / 2, f, g, h, pal, seed, bands));
                        }
                    }
            }
        // the skyrail: a loop over the second and sixth streets
        steps.add(b -> skyrail(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            BlockPos spawn = new BlockPos(x0 + 3 * PITCH + STREET / 2, g + 1, z0 + 3 * PITCH + STREET / 2);
            Districts.save(level, "neon", spawn, 135f, lastOrigin);
            if (done != null) done.run();
        };
    }

    // ---------------------------------------------------------------- streets

    /** One street (along x if {@code alongX}) at offset s: dark road, cyan centre dashes, glowing purple kerbs, lamps. */
    private static void street(BuildQueue.Builder b, int x0, int z0, int g, int s, boolean alongX) {
        for (int a = 0; a < W; a++)
            for (int o = 0; o < STREET; o++) {
                int x = alongX ? x0 + a : x0 + s + o, z = alongX ? z0 + s + o : z0 + a;
                BlockState st = mc("black_concrete");
                if (o == 0 || o == STREET - 1) st = a % 4 == 0 ? mc("pearlescent_froglight") : mc("purple_concrete");
                else if ((o == STREET / 2 - 1 || o == STREET / 2) && a % 10 < 5) st = a % 10 == 2 ? mc("sea_lantern") : mc("cyan_concrete");
                b.set(x, g, z, st);
            }
        // lamp posts on both sides, every 24 (not in the crossings)
        for (int a = 12; a < W; a += 24) {
            if (Math.floorMod(a, PITCH) < STREET) continue;
            for (int side : new int[]{-1, STREET}) {
                int x = alongX ? x0 + a : x0 + s + side, z = alongX ? z0 + s + side : z0 + a;
                for (int y = g + 1; y <= g + 5; y++) b.set(x, y, z, mc("polished_blackstone_wall"));
                b.set(x, g + 6, z, mc("sea_lantern"));
                b.set(x, g + 7, z, mc("end_rod"));
            }
        }
    }

    /** A loop of elevated rail 30 up, over the streets at 120 and 600, on pillars at the kerbs. */
    private static void skyrail(BuildQueue.Builder b, int x0, int z0, int g) {
        int lo = PITCH + STREET / 2, hi = 5 * PITCH + STREET / 2, y = g + 30;
        int[][] runs = {{lo, lo, hi, lo}, {hi, lo, hi, hi}, {hi, hi, lo, hi}, {lo, hi, lo, lo}};
        for (int[] run : runs) {
            int dx = Integer.signum(run[2] - run[0]), dz = Integer.signum(run[3] - run[1]);
            int len = Math.abs(run[2] - run[0]) + Math.abs(run[3] - run[1]);
            for (int t = 0; t <= len; t++) {
                int cx = x0 + run[0] + dx * t, cz = z0 + run[1] + dz * t;
                for (int o = -2; o <= 2; o++) {
                    int x = cx + (dz != 0 ? o : 0), z = cz + (dx != 0 ? o : 0);
                    b.set(x, y, z, Math.abs(o) == 2 ? mc("cyan_stained_glass") : mc("polished_blackstone"));
                    if (Math.abs(o) == 2) b.set(x, y + 1, z, mc("cyan_stained_glass_pane"));
                    if (t % 8 == 0 && o == 0) b.set(x, y - 1, z, mc("sea_lantern"));
                }
                // pillars at the kerbs every 32, with a beam across
                if (t % 32 == 16) {
                    for (int side : new int[]{-8, 7}) {
                        int x = cx + (dz != 0 ? side : 0), z = cz + (dx != 0 ? side : 0);
                        for (int yy = g + 1; yy < y; yy++) b.set(x, yy, z, mc("polished_blackstone"));
                    }
                    for (int o = -8; o <= 7; o++) b.set(cx + (dz != 0 ? o : 0), y - 1, cz + (dx != 0 ? o : 0), mc("polished_blackstone"));
                }
            }
        }
    }

    // ---------------------------------------------------------------- towers

    /**
     * A dark glass tower f square (f a multiple of 8) and h high: window bands, neon edges, a lit crown, a halo and an
     * antenna on top, and {@code bands} bands of video screens wrapped right round it.
     */
    private static void tower(BuildQueue.Builder b, int x0, int z0, int f, int g, int h, int pal, int seed, int bands) {
        String[] pl = PALETTES[pal];
        Random r = new Random(seed);
        int x1 = x0 + f - 1, z1 = z0 + f - 1;
        shell(b, x0, z0, x1, z1, g, h, pl);
        roof(b, x0, z0, x1, z1, g + h, pl, r);
        // the screens: bands spread up the tower, each 16 high
        List<Integer> at = new ArrayList<>();
        for (int k = 0; k < bands; k++) {
            int y = g + 12 + (int) ((h - 36) * (k + 0.5) / bands) - 8;
            if (y + 16 < g + h - 6) at.add(y);
        }
        for (int y : at) wrap(b, x0, z0, x1, z1, y, r.nextInt(3), pl[3]);
        towers++;
    }

    /** The walls: glass, a dark band every fourth floor, mullions, glowing corners, a lit lobby at the bottom. */
    private static void shell(BuildQueue.Builder b, int x0, int z0, int x1, int z1, int g, int h, String[] pl) {
        BlockState glass = mc(pl[0]), band = mc(pl[1]), mull = mc(pl[2]), neon = mc(pl[3]), neon2 = mc(pl[4]);
        for (int y = g + 1; y <= g + h; y++) {
            int fl = y - g;
            boolean crown = fl > h - 8;
            for (int x = x0; x <= x1; x++)
                for (int z : new int[]{z0, z1}) b.set(x, y, z, cell(x - x0, fl, x == x0 || x == x1, crown, glass, band, mull, neon, neon2));
            for (int z = z0 + 1; z < z1; z++)
                for (int x : new int[]{x0, x1}) b.set(x, y, z, cell(z - z0, fl, false, crown, glass, band, mull, neon, neon2));
        }
        // a floor every 24 (so it isn't see-through to the sky from below) and the lobby floor
        for (int y = g; y < g + h; y += 24)
            for (int x = x0 + 1; x < x1; x++)
                for (int z = z0 + 1; z < z1; z++) b.set(x, y, z, y == g ? mc("polished_blackstone") : band);
    }

    private static BlockState cell(int along, int fl, boolean corner, boolean crown, BlockState glass, BlockState band, BlockState mull, BlockState neon, BlockState neon2) {
        if (corner) return neon;
        if (fl <= 4) return fl == 4 ? neon2 : glass;                     // the lobby: glass, a strip of light over it
        if (crown) return fl % 2 == 0 ? neon2 : glass;                   // the crown: rings of light
        if (fl % 4 == 0) return band;
        if (along % 4 == 0) return mull;
        return glass;
    }

    /** The roof: dark, a neon halo just above the edge, and an antenna with a light on top. */
    private static void roof(BuildQueue.Builder b, int x0, int z0, int x1, int z1, int y, String[] pl, Random r) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) b.set(x, y, z, mc("black_concrete"));
        for (int x = x0 - 1; x <= x1 + 1; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++)
                if (x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1) b.set(x, y + 3, z, (x + z) % 2 == 0 ? mc(pl[3]) : mc(pl[0]));
        int ax = (x0 + x1) / 2, az = (z0 + z1) / 2, ah = 8 + r.nextInt(16);
        for (int k = 1; k <= ah; k++) b.set(ax, y + k, az, mc("iron_bars"));
        b.set(ax, y + ah + 1, az, mc("redstone_block"));
        b.set(ax, y + ah + 2, az, mc("end_rod"));
    }

    /**
     * Video screens right round the tower at height y (16 high): a row of 8-wide video walls on every face, a block
     * out from it, meeting at the corners, which are framed in light.
     */
    private static void wrap(BuildQueue.Builder b, int x0, int z0, int x1, int z1, int y, int ad, String light) {
        int f = x1 - x0 + 1;
        for (int k = 0; k < f / 8; k++) {
            int a = 8 * k;
            if (Ads.board(b, "video_wall", x0 + a + 4, y, z1 + 1, Direction.SOUTH, ad + k)) screens++;
            if (Ads.board(b, "video_wall", x0 + a + 3, y, z0 - 1, Direction.NORTH, ad + k + 1)) screens++;
            if (Ads.board(b, "video_wall", x1 + 1, y, z0 + a + 3, Direction.EAST, ad + k + 2)) screens++;
            if (Ads.board(b, "video_wall", x0 - 1, y, z0 + a + 4, Direction.WEST, ad + k)) screens++;
        }
        for (int yy = y - 1; yy <= y + 16; yy++)
            for (int[] c : new int[][]{{x0 - 1, z0 - 1}, {x1 + 1, z0 - 1}, {x0 - 1, z1 + 1}, {x1 + 1, z1 + 1}}) b.set(c[0], yy, c[1], mc(light));
        // a line of light along the top and bottom of the band
        for (int x = x0 - 1; x <= x1 + 1; x++)
            for (int z : new int[]{z0 - 1, z1 + 1}) {
                b.set(x, y - 1, z, mc(light));
                b.set(x, y + 16, z, mc(light));
            }
        for (int z = z0; z <= z1; z++)
            for (int x : new int[]{x0 - 1, x1 + 1}) {
                b.set(x, y - 1, z, mc(light));
                b.set(x, y + 16, z, mc(light));
            }
    }

    /** The mega tower in the middle: as tall as the world allows (over 300), screens wrapped round nearly all of it. */
    private static void mega(BuildQueue.Builder b, int x0, int z0, int g, int top) {
        String[] pl = PALETTES[2];
        int h = Math.min(330, top - g - 30);
        int x1 = x0 + MEGA - 1, z1 = z0 + MEGA - 1;
        shell(b, x0, z0, x1, z1, g, h, pl);
        roof(b, x0, z0, x1, z1, g + h, pl, new Random(7));
        // a spire
        int ax = (x0 + x1) / 2, az = (z0 + z1) / 2;
        for (int k = 1; k <= 22; k++) {
            b.set(ax, g + h + k, az, mc(k % 3 == 0 ? "sea_lantern" : "polished_blackstone"));
            if (k < 8) for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(ax + o[0], g + h + k, az + o[1], mc("polished_blackstone"));
        }
        megaTop = new BlockPos(ax, g + h + 22, az);
        int ad = 0;
        for (int y = g + 14; y + 16 < g + h - 10; y += 18) {
            wrap(b, x0, z0, x1, z1, y, ad++, (ad % 2 == 0) ? "pearlescent_froglight" : "sea_lantern");
            megaBands++;
        }
        // its name across the top band, on all four sides
        towers++;
        wrapped++;
    }

    // ---------------------------------------------------------------- lower buildings

    /** A lower building: dark walls, a lit shopfront, a billboard on the roof, and a neon name on two sides. */
    private static void lowBuilding(BuildQueue.Builder b, int x0, int z0, int f, int g, int h, int pal, int seed, Direction face, Direction face2) {
        String[] pl = PALETTES[pal];
        Random r = new Random(seed);
        int x1 = x0 + f - 1, z1 = z0 + f - 1;
        for (int y = g + 1; y <= g + h; y++)
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (!edge && y < g + h) continue;
                    BlockState st = y == g + h ? mc("black_concrete") : y <= g + 3 ? mc(pl[0]) : y == g + 4 ? mc(pl[3]) : (y - g) % 5 == 0 ? mc(pl[0]) : mc("gray_concrete");
                    b.set(x, y, z, st);
                }
        // a billboard on the roof, facing the street
        int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        Ads.billboardOnLegs(b, face.getAxis() == Direction.Axis.X ? (face == Direction.EAST ? x1 - 2 : x0 + 2) : cx, g + h + 1,
            face.getAxis() == Direction.Axis.Z ? (face == Direction.SOUTH ? z1 - 2 : z0 + 2) : cz, face, r.nextInt(6), 2);
        screens++;
        // a neon name on the street side
        String name = NAMES[r.nextInt(NAMES.length)];
        BlockState neon = mc(r.nextBoolean() ? "pearlescent_froglight" : r.nextBoolean() ? "sea_lantern" : "verdant_froglight");
        int plane = face2 == Direction.SOUTH ? z1 + 1 : z0 - 1;
        Districts.sign(b, name, cx, g + h - 3, plane, face2, 1, neon);
    }
}
