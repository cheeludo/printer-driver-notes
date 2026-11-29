package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * New York: two wide avenues crossing at a square walled in by screens (video walls and billboards stacked up every
 * building facing it), glowing red steps to sit on, a skyline of towers, the tall art-deco tower with its spire, the
 * green statue with her torch on a big pedestal, a subway entrance, and yellow taxis at the curb.
 *
 * <p>Layout from the corner (x east, z south): the avenues x 76..92 and z 76..92, four blocks of buildings round them.
 */
public final class NewYork {
    public static final int W = 170, D = 170;
    public static BlockPos lastOrigin, lastTowerTop;
    public static int lastGround, screens, taxis;

    private NewYork() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        screens = 0;
        int maxY = level.getMaxY() - 3;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("smooth_stone"));
        steps.add(b -> avenues(b, x0, z0, g));
        // the four buildings round the square, all screens
        steps.add(b -> screenTower(b, x0 + 40, z0 + 40, x0 + 72, z0 + 72, g, 70, new Direction[]{Direction.EAST, Direction.SOUTH}, 0));
        steps.add(b -> screenTower(b, x0 + 96, z0 + 50, x0 + 122, z0 + 72, g, 56, new Direction[]{Direction.WEST, Direction.SOUTH}, 1));
        steps.add(b -> screenTower(b, x0 + 44, z0 + 96, x0 + 72, z0 + 122, g, 62, new Direction[]{Direction.EAST, Direction.NORTH}, 2));
        steps.add(b -> screenTower(b, x0 + 96, z0 + 96, x0 + 128, z0 + 126, g, 84, new Direction[]{Direction.WEST, Direction.NORTH}, 3));
        steps.add(b -> artDeco(b, x0 + 134, z0 + 32, g, maxY));
        steps.add(b -> statue(b, x0 + 24, z0 + 136, g));
        steps.add(b -> redSteps(b, x0 + 134, z0 + 96, g));
        steps.add(b -> subway(b, x0 + 30, z0 + 95, g));
        // the rest of the skyline
        Random r = new Random(origin.asLong());
        int[][] blocks = {{2, 2, 72, 72}, {96, 2, 167, 72}, {2, 96, 72, 167}, {96, 96, 167, 167}};
        for (int[] bl : blocks) {
            for (int cx = bl[0]; cx + 12 <= bl[2]; cx += 16) {
                for (int cz = bl[1]; cz + 12 <= bl[3]; cz += 16) {
                    if (taken(cx, cz)) continue;
                    int fx = cx, fz = cz, h = 24 + r.nextInt(60), pal = r.nextInt(5);
                    steps.add(b -> filler(b, x0 + fx, z0 + fz, g, Math.min(h, maxY - g - 2), pal));
                }
            }
        }
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            taxis(level, x0, z0, g);
            BlockPos spawn = new BlockPos(x0 + 95, g + 1, z0 + 95);
            Districts.save(level, "newyork", spawn, 135f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Spots already used by the named buildings, the statue's park, the steps and the subway. */
    private static boolean taken(int cx, int cz) {
        int[][] used = {{38, 38, 74, 74}, {94, 48, 124, 74}, {42, 94, 74, 124}, {94, 94, 130, 128}, {104, 2, 167, 64}, {2, 106, 60, 167}, {130, 94, 167, 120},
            {66, 66, 100, 100}, {26, 92, 36, 104}};
        for (int[] u : used) if (cx + 13 >= u[0] && cx <= u[2] && cz + 13 >= u[1] && cz <= u[3]) return true;
        return false;
    }

    private static void avenues(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int i = 0; i < W; i++) {
            for (int k = 76; k <= 92; k++) {
                BlockState ns = k == 84 ? mc("yellow_concrete") : (k == 80 || k == 88) && Math.floorMod(i, 6) < 3 ? mc("white_concrete") : mc("black_concrete");
                b.set(x0 + k, g, z0 + i, ns);
                b.set(x0 + i, g, z0 + k, ns);
            }
            b.set(x0 + 75, g, z0 + i, mc("polished_andesite"));
            b.set(x0 + 93, g, z0 + i, mc("polished_andesite"));
            b.set(x0 + i, g, z0 + 75, mc("polished_andesite"));
            b.set(x0 + i, g, z0 + 93, mc("polished_andesite"));
        }
        // the junction itself: plain asphalt with zebra crossings on all four sides
        for (int x = 76; x <= 92; x++) for (int z = 76; z <= 92; z++) b.set(x0 + x, g, z0 + z, mc("black_concrete"));
        for (int k = 76; k <= 92; k += 2) for (int d = 0; d < 3; d++) {
            b.set(x0 + k, g, z0 + 71 + d, mc("white_concrete"));
            b.set(x0 + k, g, z0 + 95 + d, mc("white_concrete"));
            b.set(x0 + 71 + d, g, z0 + k, mc("white_concrete"));
            b.set(x0 + 95 + d, g, z0 + k, mc("white_concrete"));
        }
        // street lamps
        for (int i = 4; i < W; i += 14) {
            if (i > 66 && i < 100) continue;
            for (int[] at : new int[][]{{74, i}, {94, i}, {i, 74}, {i, 94}}) {
                for (int y = 1; y <= 5; y++) b.set(x0 + at[0], g + y, z0 + at[1], mc("polished_blackstone_wall"));
                b.set(x0 + at[0], g + 6, z0 + at[1], mc("sea_lantern"));
            }
        }
    }

    /** A building whose faces toward the square are covered in screens and billboards, stacked up its height. */
    private static void screenTower(BuildQueue.Builder b, int ax, int az, int bx, int bz, int g, int h, Direction[] faces, int seed) {
        BlockState wall = mc(seed % 2 == 0 ? "gray_concrete" : "light_gray_concrete"), glass = mc(seed % 2 == 0 ? "gray_stained_glass" : "cyan_stained_glass");
        for (int y = g + 1; y <= g + h; y++) Districts.walls(b, ax, y, az, bx, y, bz, (y - g) % 4 == 0 ? wall : glass);
        Districts.box(b, ax, g + h + 1, az, bx, g + h + 1, bz, wall);
        for (int x = ax; x <= bx; x += 4) b.set(x, g + h + 2, az, mc("red_concrete"));
        int ad = seed;
        for (Direction f : faces) {
            boolean ew = f.getAxis() == Direction.Axis.X;
            int plane = f == Direction.EAST ? bx + 1 : f == Direction.WEST ? ax - 1 : f == Direction.SOUTH ? bz + 1 : az - 1;
            int from = ew ? az : ax, to = ew ? bz : bx;
            // video walls (8 wide, 16 tall) up the face, billboards (6 x 3) between them
            for (int y = g + 6; y + 16 <= g + h; y += 20) {
                for (int c = from + 6; c + 4 <= to; c += 11) {
                    int cx = ew ? plane : c, cz = ew ? c : plane;
                    if (Ads.board(b, "video_wall", cx, y, cz, f, ad++)) screens++;
                }
                for (int c = from + 4; c + 3 <= to; c += 9) {
                    int cx = ew ? plane : c, cz = ew ? c : plane;
                    if (Ads.board(b, "billboard", cx, y + 17, cz, f, ad++)) screens++;
                }
            }
        }
    }

    /** The tall art-deco tower: setbacks, piers and windows, a lit crown and a spire. */
    private static void artDeco(BuildQueue.Builder b, int cx, int cz, int g, int maxY) {
        int[][] tiers = {{22, 40}, {16, 90}, {11, 130}, {7, 158}, {4, 172}};
        int bottom = g + 1;
        for (int[] t : tiers) {
            int r = t[0], top = Math.min(g + t[1], maxY - 25);
            for (int y = bottom; y <= top; y++) {
                for (int k = -r; k <= r; k++) {
                    BlockState st = Math.floorMod(k, 3) == 0 || (y - g) % 6 == 0 ? mc("light_gray_concrete") : mc("gray_stained_glass");
                    b.set(cx + k, y, cz - r, st);
                    b.set(cx + k, y, cz + r, st);
                    b.set(cx - r, y, cz + k, st);
                    b.set(cx + r, y, cz + k, st);
                }
            }
            Districts.box(b, cx - r, top + 1, cz - r, cx + r, top + 1, cz + r, mc("smooth_stone"));
            for (int k = -r; k <= r; k += 2) {
                b.set(cx + k, top + 2, cz - r, mc("sea_lantern"));
                b.set(cx + k, top + 2, cz + r, mc("sea_lantern"));
                b.set(cx - r, top + 2, cz + k, mc("sea_lantern"));
                b.set(cx + r, top + 2, cz + k, mc("sea_lantern"));
            }
            bottom = top + 2;
        }
        int spire = Math.min(bottom + 22, maxY);
        for (int y = bottom; y <= spire; y++) b.set(cx, y, cz, y == spire ? mc("end_rod") : y < bottom + 4 ? mc("light_gray_concrete") : mc("iron_bars"));
        lastTowerTop = new BlockPos(cx, spire, cz);
        // a grand entrance on the avenue side
        for (int x = cx - 3; x <= cx + 3; x++) for (int y = g + 1; y <= g + 6; y++) b.set(x, y, cz + 22, y == g + 6 ? mc("gold_block") : CityBuilder.AIR);
    }

    /** The green statue: robes, a crown of spikes, a torch held high, a tablet, on a stepped stone pedestal in a little park. */
    private static void statue(BuildQueue.Builder b, int sx, int sz, int g) {
        for (int x = sx - 20; x <= sx + 20; x++) for (int z = sz - 20; z <= sz + 20; z++) b.set(x, g, z, (x + z) % 9 == 0 ? mc("moss_block") : mc("grass_block"));
        for (int k = 0; k < 4; k++) Districts.box(b, sx - 7 + k, g + 1 + k * 3, sz - 7 + k, sx + 7 - k, g + 3 + k * 3, sz + 7 - k, mc("stone_bricks"));
        BlockState cu = mc("waxed_oxidized_copper");
        int base = g + 13;
        // the robe: wide at the bottom, narrowing up to the shoulders
        for (int y = 0; y < 18; y++) {
            int r = y < 6 ? 3 : y < 14 ? 2 : 1;
            Districts.box(b, sx - r, base + y, sz - r, sx + r, base + y, sz + r, cu);
        }
        // shoulders and head
        Districts.box(b, sx - 3, base + 16, sz - 1, sx + 3, base + 17, sz + 1, cu);
        Districts.box(b, sx - 1, base + 18, sz - 1, sx + 1, base + 20, sz + 1, cu);
        // the crown's spikes
        for (int[] d : new int[][]{{0, -2}, {-2, -1}, {2, -1}, {-2, 1}, {2, 1}, {0, 2}, {-1, -2}, {1, -2}}) b.set(sx + d[0], base + 21, sz + d[1], cu);
        // the right arm up with the torch (east side), the left holding the tablet
        for (int y = base + 16; y <= base + 26; y++) b.set(sx + 3, y, sz, cu);
        b.set(sx + 3, base + 27, sz, mc("gold_block"));
        b.set(sx + 3, base + 28, sz, mc("shroomlight"));
        b.set(sx + 3, base + 29, sz, mc("ochre_froglight"));
        Districts.box(b, sx - 4, base + 10, sz - 1, sx - 4, base + 14, sz, cu);
        // lights on the pedestal
        for (int[] c : new int[][]{{-7, -7}, {7, -7}, {-7, 7}, {7, 7}}) b.set(sx + c[0], g + 4, sz + c[1], mc("sea_lantern"));
    }

    /** Red glowing steps to sit on and watch the screens. */
    private static void redSteps(BuildQueue.Builder b, int rx, int rz, int g) {
        for (int k = 0; k < 8; k++) {
            int z = rz + 2 + k * 2;
            for (int x = rx; x < rx + 26; x++) {
                for (int y = g + 1; y <= g + 1 + k; y++) {
                    b.set(x, y, z, y == g + 1 + k ? mc("red_stained_glass") : mc("shroomlight"));
                    b.set(x, y, z + 1, y == g + 1 + k ? mc("red_stained_glass") : mc("shroomlight"));
                }
            }
        }
    }

    /** A subway entrance: railings, stairs down, two green globes. */
    private static void subway(BuildQueue.Builder b, int sx, int sz, int g) {
        int deep = Math.max(1, Math.min(4, g - b.level().getMinY() - 2));
        for (int k = 0; k < deep; k++) for (int x = sx - 1; x <= sx + 1; x++) {
            b.set(x, g - k, sz + k, CityBuilder.facing(mc("stone_brick_stairs"), Direction.NORTH));
            for (int y = g - k + 1; y <= g; y++) b.set(x, y, sz + k, CityBuilder.AIR);
        }
        Districts.box(b, sx - 1, g - deep, sz + deep, sx + 1, g - deep, sz + deep + 2, mc("smooth_stone"));
        for (int k = 0; k <= deep; k++) {
            b.set(sx - 2, g + 1, sz + k, mc("iron_bars"));
            b.set(sx + 2, g + 1, sz + k, mc("iron_bars"));
        }
        for (int x : new int[]{sx - 2, sx + 2}) {
            b.set(x, g + 2, sz, mc("polished_blackstone_wall"));
            b.set(x, g + 3, sz, mc("lime_stained_glass"));
            b.set(x, g + 4, sz, mc("glowstone"));
        }
    }

    private static void filler(BuildQueue.Builder b, int ax, int az, int g, int h, int pal) {
        String[][] p = {{"stone_bricks", "gray_stained_glass"}, {"bricks", "light_blue_stained_glass"}, {"light_gray_concrete", "cyan_stained_glass"},
            {"smooth_sandstone", "brown_stained_glass"}, {"deepslate_tiles", "black_stained_glass"}};
        BlockState wall = mc(p[pal][0]), glass = mc(p[pal][1]);
        int bx = ax + 12, bz = az + 12;
        for (int y = g + 1; y <= g + h; y++) {
            boolean floor = (y - g) % 4 == 0;
            for (int k = 0; k <= 12; k++) {
                BlockState st = floor || k % 4 == 0 ? wall : glass;
                b.set(ax + k, y, az, st);
                b.set(ax + k, y, bz, st);
                b.set(ax, y, az + k, st);
                b.set(bx, y, az + k, st);
            }
        }
        Districts.box(b, ax, g + h + 1, az, bx, g + h + 1, bz, wall);
        b.set(ax + 6, g + h + 2, az + 6, mc("red_concrete"));
        // a lit window here and there
        for (int y = g + 3; y < g + h; y += 4) b.set(ax + 2 + (y % 3) * 4, y, bz, mc("ochre_froglight"));
    }

    /** Yellow taxis parked along the avenues. */
    private static void taxis(ServerLevel level, int x0, int z0, int g) {
        taxis = 0;
        int[][] spots = {{12, 77, 90}, {30, 77, 90}, {48, 77, 90}, {110, 91, -90}, {128, 91, -90}, {150, 91, -90}, {77, 20, 0}, {77, 120, 0}, {91, 40, 180}, {91, 150, 180}};
        for (int[] s : spots) {
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, level);
            car.snapTo(x0 + s[0] + 0.5, g + 1, z0 + s[1] + 0.5, s[2], 0);
            car.setColor(DyeColor.YELLOW);
            if (level.addFreshEntity(car)) taxis++;
        }
    }
}
