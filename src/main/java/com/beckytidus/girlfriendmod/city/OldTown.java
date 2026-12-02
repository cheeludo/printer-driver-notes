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
 * Altenburg: an old walled town. A stone wall right round it with round towers and a gatehouse on each side; inside,
 * cobbled lanes between tall timber-framed houses (white plaster, dark beams, steep red roofs, flower boxes), the
 * market square with its fountain and striped stalls, the cathedral with two spires, a river crossing the town under
 * an arched stone bridge with a mill and its turning wheel, and up on the hill in the north-east corner the castle:
 * curtain walls, corner towers with pointed roofs, the keep, flags. From the corner: x east, z south.
 */
public final class OldTown {
    public static final int W = 480, D = 420, WALL = 12, RIVER_Z = 300;
    /** The square, the cathedral, the castle hill. */
    static final int SQ_X = 200, SQ_Z = 170, SQ = 60, CA_X = 120, CA_Z = 120, CS_X = 370, CS_Z = 90, HILL_R = 70;
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int houses, towers, stalls, flowerBoxes;

    private OldTown() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** The castle hill's height at a spot (flat on top under the castle). */
    public static int hill(int lx, int lz) {
        double d = Math.hypot(lx - CS_X, lz - CS_Z);
        if (d < 42) return 16;
        if (d < HILL_R) return (int) Math.round(16 * (1 - (d - 42) / (HILL_R - 42.0)));
        return 0;
    }

    static boolean river(int lx, int lz) {
        double c = RIVER_Z + 8 * Math.sin(lx * 0.02);
        return Math.abs(lz - c) < 9;
    }

    /** The lanes: a grid of cobbled streets inside the walls (and the main street from gate to gate). */
    static boolean lane(int lx, int lz) {
        if (lx < WALL + 2 || lx > W - WALL - 3 || lz < WALL + 2 || lz > D - WALL - 3) return false;
        if (Math.abs(lx - W / 2) <= 3 || Math.abs(lz - 230) <= 3) return true;              // the main streets, gate to gate
        return Math.floorMod(lx - 20, 48) < 5 || Math.floorMod(lz - 20, 44) < 5;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        houses = towers = stalls = flowerBoxes = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 60, mc("grass_block"));
        for (int sx = 0; sx < W; sx += 20) {
            int a = sx;
            steps.add(b -> {
                for (int lx = a; lx < Math.min(W, a + 20); lx++) for (int lz = 0; lz < D; lz++) ground(b, x0, z0, g, lx, lz);
            });
        }
        steps.add(b -> walls(b, x0, z0, g));
        steps.add(b -> houses(b, x0, z0, g));
        steps.add(b -> square(b, x0, z0, g));
        steps.add(b -> cathedral(b, x0 + CA_X, z0 + CA_Z, g));
        steps.add(b -> castle(b, x0, z0, g));
        steps.add(b -> bridgeAndMill(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            Districts.save(level, "altenburg", new BlockPos(x0 + W / 2, g + 1, z0 + D - 6), 180f, lastOrigin);
            if (done != null) done.run();
        };
    }

    static void ground(BuildQueue.Builder b, int x0, int z0, int g, int lx, int lz) {
        int x = x0 + lx, z = z0 + lz, h = hill(lx, lz);
        if (h > 0) {
            for (int y = g; y < g + h; y++) b.set(x, y, z, mc("stone"));
            b.set(x, g + h, z, mc("grass_block"));
            return;
        }
        if (river(lx, lz)) {
            double c = RIVER_Z + 8 * Math.sin(lx * 0.02);
            boolean bank = Math.abs(lz - c) > 7;
            for (int y = g - 3; y <= g; y++) b.set(x, y, z, bank ? mc("stone_bricks") : y == g ? CityBuilder.AIR : mc("water"));
            if (!bank) b.set(x, g - 4, z, mc("gravel"));
            return;
        }
        if (lane(lx, lz)) {
            long hh = Countryside.hash(lx, lz);
            b.set(x, g, z, mc(hh % 5 == 0 ? "mossy_cobblestone" : hh % 3 == 0 ? "stone" : "cobblestone"));
            return;
        }
        b.set(x, g, z, mc("grass_block"));
    }

    /** The town wall: stone, crenellated, a walk along the top, round towers every so often, a gatehouse on each side. */
    static void walls(BuildQueue.Builder b, int x0, int z0, int g) {
        int h = 12;
        for (int lx = 0; lx < W; lx++)
            for (int lz = 0; lz < D; lz++) {
                boolean onWall = lx < WALL / 2 || lx >= W - WALL / 2 || lz < WALL / 2 || lz >= D - WALL / 2;
                if (!onWall) continue;
                boolean gate = Math.abs(lx - W / 2) <= 3 && (lz < WALL || lz >= D - WALL) || Math.abs(lz - 230) <= 3 && (lx < WALL || lx >= W - WALL);
                boolean water = river(lx, lz);
                boolean outer = lx == 0 || lx == W - 1 || lz == 0 || lz == D - 1;
                int x = x0 + lx, z = z0 + lz, base = g + hill(lx, lz);
                for (int y = base + 1; y <= base + h; y++) {
                    if (gate && y <= base + 6) {
                        b.set(x, y, z, CityBuilder.AIR);
                        continue;
                    }
                    if (water && y <= base + 3) continue; // (the river goes under the wall in an arch)
                    b.set(x, y, z, mc(Countryside.hash(lx * 3, y + lz) % 7 == 0 ? "mossy_stone_bricks" : "stone_bricks"));
                }
                if (outer && Math.floorMod(lx + lz, 2) == 0) b.set(x, base + h + 1, z, mc("stone_brick_wall"));
            }
        // round towers at the corners and every 80 along
        for (int lx = 3; lx < W; lx += 79) for (int lz : new int[]{3, D - 4}) if (Math.abs(lx - W / 2) > 20) tower(b, x0 + lx, z0 + lz, g + hill(lx, lz), 6, h + 8);
        for (int lz = 82; lz < D - 40; lz += 79) for (int lx : new int[]{3, W - 4}) if (Math.abs(lz - 230) > 20) tower(b, x0 + lx, z0 + lz, g + hill(lx, lz), 6, h + 8);
        // the gatehouses: twin towers either side of each gate, a portcullis half up
        int[][] gates = {{W / 2, 3}, {W / 2, D - 4}, {3, 230}, {W - 4, 230}};
        for (int[] gt : gates) {
            boolean alongX = gt[1] == 3 || gt[1] == D - 4;
            for (int s : new int[]{-8, 8}) tower(b, x0 + gt[0] + (alongX ? s : 0), z0 + gt[1] + (alongX ? 0 : s), g + hill(gt[0], gt[1]), 4, h + 12);
            for (int k = -3; k <= 3; k++) b.set(x0 + gt[0] + (alongX ? k : 0), g + 6, z0 + gt[1] + (alongX ? 0 : k), mc("iron_bars"));
        }
    }

    /** A round tower with a pointed slate roof and arrow slits. */
    static void tower(BuildQueue.Builder b, int cx, int cz, int base, int r, int h) {
        for (int y = base + 1; y <= base + h; y++)
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.4) continue;
                    boolean shell = d > r - 1.2;
                    if (!shell && y < base + h) {
                        b.set(cx + dx, y, cz + dz, CityBuilder.AIR);
                        continue;
                    }
                    boolean slit = shell && (y - base) % 6 == 3 && (dx == 0 || dz == 0);
                    b.set(cx + dx, y, cz + dz, slit ? CityBuilder.AIR : mc("stone_bricks"));
                }
        for (int k = 0; k <= r + 3; k++) {
            int rr = r + 1 - k * (r + 1) / (r + 3);
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) if (Math.hypot(dx, dz) <= rr + 0.4 && Math.hypot(dx, dz) > rr - 1.2)
                b.set(cx + dx, base + h + 1 + k, cz + dz, mc("deepslate_tiles"));
        }
        b.set(cx, base + h + r + 5, cz, mc("lightning_rod"));
        towers++;
    }

    /** The houses: tall timber-framed ones in rows along the lanes, three or four storeys, steep red roofs. */
    static void houses(BuildQueue.Builder b, int x0, int z0, int g) {
        Random r = new Random(13);
        String[] plaster = {"white_concrete", "white_terracotta", "yellow_terracotta", "light_gray_concrete", "pink_terracotta"};
        String[] beams = {"dark_oak_log", "spruce_log", "stripped_dark_oak_log"};
        String[] roofs = {"red_terracotta", "brown_terracotta", "deepslate_tiles"};
        for (int lx = WALL + 4; lx + 10 < W - WALL - 2; lx += 11)
            for (int lz = WALL + 4; lz + 10 < D - WALL - 2; lz += 11) {
                if (taken(lx, lz, 10)) continue;
                int w = 9 + r.nextInt(2), d = 9 + r.nextInt(2), floors = 3 + r.nextInt(2), base = g + hill(lx, lz);
                if (base > g) continue;
                BlockState wall = mc(plaster[r.nextInt(plaster.length)]), beam = mc(beams[r.nextInt(beams.length)]);
                String roof = roofs[r.nextInt(roofs.length)];
                for (int dx = 0; dx < w; dx++)
                    for (int dz = 0; dz < d; dz++) {
                        boolean ex = dx == 0 || dx == w - 1, ez = dz == 0 || dz == d - 1;
                        b.set(x0 + lx + dx, g, z0 + lz + dz, mc("oak_planks"));
                        if (!ex && !ez) continue;
                        for (int y = g + 1; y <= g + floors * 4; y++) {
                            int fy = (y - g - 1) % 4, c = ex ? dz : dx;
                            boolean frame = (ex && ez) || fy == 3 || c % 4 == 0 || (fy == 1 && c % 4 == 2 && false);
                            boolean win = fy == 1 && c % 4 == 2;
                            b.set(x0 + lx + dx, y, z0 + lz + dz, frame ? beam : win ? mc("glass_pane") : wall);
                            if (frame && fy < 3 && c % 4 == 0 && (c / 4 + fy) % 2 == 1 && !(ex && ez)) b.set(x0 + lx + dx, y, z0 + lz + dz, wall); // (the cross bracing)
                        }
                    }
                // the steep roof, along x
                int top = g + floors * 4;
                for (int k = 0; k <= d / 2; k++)
                    for (int dx = -1; dx <= w; dx++) {
                        b.set(x0 + lx + dx, top + 1 + k, z0 + lz + k, mc(roof));
                        b.set(x0 + lx + dx, top + 1 + k, z0 + lz + d - 1 - k, mc(roof));
                        if (dx == 0 || dx == w - 1) for (int z = lz + k + 1; z < lz + d - 1 - k; z++) b.set(x0 + lx + dx, top + 1 + k, z0 + z, wall);
                    }
                // flower boxes under the first floor's windows, a door
                for (int dx = 2; dx < w - 1; dx += 4) {
                    b.set(x0 + lx + dx, g + 5, z0 + lz + d, mc("spruce_trapdoor[half=top,facing=south]"));
                    b.set(x0 + lx + dx, g + 6, z0 + lz + d, mc(r.nextBoolean() ? "potted_red_tulip" : "potted_pink_tulip"));
                    flowerBoxes++;
                }
                for (int y = g + 1; y <= g + 2; y++) b.set(x0 + lx + w / 2, y, z0 + lz + d - 1, mc("spruce_door[half=" + (y == g + 1 ? "lower" : "upper") + ",facing=south]"));
                houses++;
            }
    }

    /** Is a house here in the way of a lane, the square, the cathedral, the castle hill, the river or the walls? */
    static boolean taken(int lx, int lz, int s) {
        for (int dx = -1; dx <= s; dx += Math.max(1, s / 3))
            for (int dz = -1; dz <= s; dz += Math.max(1, s / 3))
                if (lane(lx + dx, lz + dz) || river(lx + dx, lz + dz) || hill(lx + dx, lz + dz) > 0) return true;
        if (lx + s > SQ_X - 4 && lx < SQ_X + SQ + 4 && lz + s > SQ_Z - 4 && lz < SQ_Z + SQ + 4) return true;
        if (lx + s > CA_X - 6 && lx < CA_X + 34 && lz + s > CA_Z - 30 && lz < CA_Z + 70) return true;
        return Math.abs(lz + s / 2 - RIVER_Z) < 26 && Math.abs(lx + s / 2 - 330) < 30; // (the mill)
    }

    /** The market square: paved, a fountain in the middle, a ring of striped stalls, the town's name on a board. */
    static void square(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lx = SQ_X; lx < SQ_X + SQ; lx++) for (int lz = SQ_Z; lz < SQ_Z + SQ; lz++)
            b.set(x0 + lx, g, z0 + lz, mc(Math.floorMod(lx - SQ_X - SQ / 2, 8) == 0 || Math.floorMod(lz - SQ_Z - SQ / 2, 8) == 0 ? "stone_bricks" : "polished_andesite"));
        int cx = x0 + SQ_X + SQ / 2, cz = z0 + SQ_Z + SQ / 2;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double d = Math.hypot(dx, dz);
            if (d <= 5.4) b.set(cx + dx, g + 1, cz + dz, mc(d > 4.4 ? "stone_bricks" : "water"));
        }
        for (int y = g + 2; y <= g + 6; y++) b.set(cx, y, cz, mc(y == g + 6 ? "gold_block" : "stone_brick_wall"));
        String[] stripes = {"red", "blue", "green", "yellow", "orange", "white"};
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI * 2 / 10;
            int sx = cx + (int) Math.round(Math.cos(a) * 20), sz = cz + (int) Math.round(Math.sin(a) * 20);
            for (int dx = -2; dx <= 2; dx++) {
                b.set(sx + dx, g + 1, sz, mc("spruce_planks"));
                for (int dz = -2; dz <= 2; dz++) b.set(sx + dx, g + 4, sz + dz, mc((dx + 2) % 2 == 0 ? stripes[k % stripes.length] + "_wool" : "white_wool"));
            }
            for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) for (int y = g + 1; y <= g + 3; y++) b.set(sx + c[0], y, sz + c[1], mc("spruce_fence"));
            b.set(sx, g + 2, sz, mc(k % 3 == 0 ? "pumpkin" : k % 3 == 1 ? "melon" : "hay_block"));
            stalls++;
        }
        Districts.sign(b, "ALTENBURG", cx, g + 12, z0 + SQ_Z - 1, Direction.SOUTH, 1, mc("gold_block"));
        for (int dx = -20; dx <= 20; dx++) for (int y = g + 8; y <= g + 13; y++) b.set(cx + dx, y, z0 + SQ_Z - 2, mc(y == g + 8 || y == g + 13 ? "dark_oak_planks" : "white_concrete"));
    }

    /** The cathedral: a long nave with buttresses and tall pointed windows, two spires at the west end, a rose window. */
    static void cathedral(BuildQueue.Builder b, int x, int z, int g) {
        int w = 28, d = 70, h = 24;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < d; dz++) {
                boolean edge = dx == 0 || dx == w - 1 || dz == 0 || dz == d - 1;
                b.set(x + dx, g, z + dz, mc("polished_andesite"));
                for (int y = g + 1; y <= g + h && edge; y++) {
                    boolean win = (dx == 0 || dx == w - 1) && dz % 8 >= 3 && dz % 8 <= 4 && y > g + 4 && y < g + h - 3;
                    b.set(x + dx, y, z + dz, win ? mc(y % 3 == 0 ? "purple_stained_glass" : "blue_stained_glass") : mc("stone_bricks"));
                }
                // the roof: steep, dark slate
                int k = Math.min(dx, w - 1 - dx);
                b.set(x + dx, g + h + 1 + k, z + dz, mc("deepslate_tiles"));
            }
        // buttresses along both sides
        for (int dz = 2; dz < d; dz += 8) for (int s : new int[]{-1, w}) for (int y = g + 1; y <= g + h - 4; y++)
            for (int t = 0; t < 3; t++) if (y <= g + h - 4 - t * 4) b.set(x + (s < 0 ? -1 - t : w + t), y, z + dz, mc("stone_bricks"));
        // the two spires over the front (south end), the rose window and the door between them
        for (int sx : new int[]{3, w - 4}) {
            for (int y = g + 1; y <= g + h + 18; y++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
                if (Math.abs(dx) == 3 || Math.abs(dz) == 3) b.set(x + sx + dx, y, z + d - 1 + dz, mc("stone_bricks"));
            for (int k = 0; k <= 20; k++) {
                int rr = 4 - k / 5;
                for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) if (Math.abs(dx) == rr || Math.abs(dz) == rr)
                    b.set(x + sx + dx, g + h + 19 + k, z + d - 1 + dz, mc("deepslate_tiles"));
            }
            b.set(x + sx, g + h + 41, z + d - 1, mc("gold_block"));
        }
        int rz = z + d - 1, rcx = x + w / 2, rcy = g + h - 6;
        for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) {
            double rr = Math.hypot(dx, dy);
            if (rr <= 5.3) b.set(rcx + dx, rcy + dy, rz, mc(rr < 1.5 ? "yellow_stained_glass" : (int) (Math.atan2(dy, dx) * 4) % 2 == 0 ? "red_stained_glass" : "blue_stained_glass"));
        }
        for (int dx = -2; dx <= 2; dx++) for (int y = g + 1; y <= g + 6; y++) b.set(rcx + dx, y, rz, y == g + 6 && Math.abs(dx) == 2 ? mc("stone_bricks") : CityBuilder.AIR);
        // pews inside
        for (int dz = 6; dz < d - 10; dz += 3) for (int dx = 3; dx < w - 3; dx++) if (Math.abs(dx - w / 2) > 1) b.set(x + dx, g + 1, z + dz, mc("dark_oak_stairs[facing=south]"));
        towers += 2;
    }

    /** The castle on its hill: curtain walls with a walk, four corner towers, the keep with its flag, the courtyard. */
    static void castle(BuildQueue.Builder b, int x0, int z0, int g) {
        int base = g + 16, cx = x0 + CS_X, cz = z0 + CS_Z, r = 30;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                boolean edge = Math.abs(dx) == r || Math.abs(dz) == r || Math.abs(dx) == r - 1 || Math.abs(dz) == r - 1;
                b.set(cx + dx, base, cz + dz, mc(edge ? "stone_bricks" : (dx + dz) % 5 == 0 ? "gravel" : "cobblestone"));
                if (!edge) continue;
                boolean gate = dz == r || dz == r - 1 ? Math.abs(dx) <= 2 : false;
                for (int y = base + 1; y <= base + 14; y++) if (!(gate && y <= base + 6)) b.set(cx + dx, y, cz + dz, mc("stone_bricks"));
                if ((Math.abs(dx) == r || Math.abs(dz) == r) && Math.floorMod(dx + dz, 2) == 0) b.set(cx + dx, base + 15, cz + dz, mc("stone_brick_wall"));
            }
        for (int[] c : new int[][]{{-r, -r}, {r, -r}, {-r, r}, {r, r}}) tower(b, cx + c[0], cz + c[1], base, 5, 22);
        // the keep: a tall square tower in the middle with a flag
        for (int y = base + 1; y <= base + 34; y++) for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++)
            if (Math.abs(dx) == 8 || Math.abs(dz) == 8) b.set(cx + dx, y, cz + dz, (y - base) % 7 == 4 && (dx == 0 || dz == 0) ? mc("glass_pane") : mc("stone_bricks"));
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) if ((Math.abs(dx) == 8 || Math.abs(dz) == 8) && Math.floorMod(dx + dz, 2) == 0) b.set(cx + dx, base + 35, cz + dz, mc("stone_bricks"));
        for (int y = base + 35; y <= base + 44; y++) b.set(cx, y, cz, mc("spruce_fence"));
        for (int dx = 1; dx <= 5; dx++) for (int y = base + 41; y <= base + 44; y++) b.set(cx + dx, y, cz, mc(y >= base + 43 ? "red_wool" : "yellow_wool"));
        // the road up the hill to the gate (south)
        for (int lz = CS_Z + r + 1; lz < CS_Z + HILL_R + 4; lz++) for (int w = -3; w <= 3; w++) {
            int lx = CS_X + w;
            b.set(x0 + lx, g + hill(lx, lz), z0 + lz, mc("cobblestone"));
        }
        towers++;
    }

    /** The stone bridge over the river (on the main street), and the mill by the water with its big wheel. */
    static void bridgeAndMill(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int lz = RIVER_Z - 16; lz <= RIVER_Z + 16; lz++) {
            double c = RIVER_Z + 8 * Math.sin((W / 2.0) * 0.02);
            int rise = (int) Math.round(3 * Math.max(0, 1 - Math.abs(lz - c) / 14));
            for (int w = -4; w <= 4; w++) {
                b.set(x0 + W / 2 + w, g + rise, z0 + lz, mc(Math.abs(w) == 4 ? "stone_bricks" : "cobblestone"));
                if (Math.abs(w) == 4) b.set(x0 + W / 2 + w, g + rise + 1, z0 + lz, mc("stone_brick_wall"));
                for (int y = g - 3; y < g + rise; y++) if (!river(W / 2 + w, lz) || Math.abs(lz - c) > 5) b.set(x0 + W / 2 + w, y, z0 + lz, mc("stone_bricks"));
            }
        }
        int mx = x0 + 320, mz = z0 + RIVER_Z - 30;
        for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 14; dz++) for (int y = g + 1; y <= g + 8; y++) {
            boolean edge = dx == 0 || dx == 15 || dz == 0 || dz == 13;
            if (edge) b.set(mx + dx, y, mz + dz, mc(y <= g + 3 ? "cobblestone" : y == g + 5 && dx % 4 == 2 ? "glass_pane" : "white_concrete"));
        }
        for (int k = 0; k <= 7; k++) for (int dx = -1; dx <= 16; dx++) {
            b.set(mx + dx, g + 9 + k, mz + k, mc("red_terracotta"));
            b.set(mx + dx, g + 9 + k, mz + 13 - k, mc("red_terracotta"));
        }
        // the wheel, standing in the water on the mill's river side
        int wx = mx + 8, wy = g + 4, wz = mz + 16;
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI / 12;
            for (int t = 0; t <= 6; t++) {
                int yy = wy + (int) Math.round(Math.sin(a) * t), xx = wx + (int) Math.round(Math.cos(a) * t);
                if (t == 6 || k % 3 == 0) {
                    b.set(xx, yy, wz, mc("spruce_planks"));
                    b.set(xx, yy, wz + 1, mc(t == 6 ? "spruce_planks" : "spruce_fence"));
                }
            }
        }
    }
}
