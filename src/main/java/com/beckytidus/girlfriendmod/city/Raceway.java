package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Apex Raceway: a full road-racing circuit. A long main straight with the starting grid and the lights gantry over
 * it, a hairpin, a chicane, fast sweepers round the back; red and white kerbs on every corner, gravel traps and tyre
 * walls on the outside of them, marshal posts. The pit lane beside the main straight, twelve garages behind it with a
 * race car in each (GT cars in their team colours, a gold one), tool chests and tyre stacks, the control tower, the
 * podium; the paddock behind with the car haulers; grandstands along the straight and at the hairpin.
 * <p>
 * The track is a closed smooth curve through fixed points (from the corner: x east, z south).
 */
public final class Raceway {
    public static final int W = 900, D = 620, TRACK = 16, PIT_Z = 494, STRAIGHT_Z = 520, PIT_X0 = 220, PIT_X1 = 600, GARAGES = 12;
    /** The corners the track passes through, in order (it closes back on the first). */
    static final double[][] POINTS = {{150, 520}, {420, 520}, {660, 520}, {790, 490}, {830, 400}, {760, 330}, {640, 360}, {590, 410}, {520, 390}, {480, 300},
        {540, 200}, {720, 160}, {820, 100}, {760, 50}, {560, 60}, {320, 80}, {150, 130}, {120, 220}, {220, 270}, {250, 350}, {140, 400}, {80, 460}};
    public static BlockPos lastOrigin;
    /** For tests. */
    public static int trackPoints, garages, raceCars, seats, tyres, gravel, posts, lights, haulers, kerbBlocks;

    private Raceway() {
    }

    private static BlockState mc(String n) {
        return n.indexOf('[') >= 0 ? Districts.state(n) : Districts.mc(n);
    }

    /** The track's middle line: a closed Catmull-Rom curve through the points, about two points a block. */
    public static List<Vec3> track(double ox, double oz, double y) {
        List<Vec3> out = new ArrayList<>();
        int n = POINTS.length;
        for (int i = 0; i < n; i++) {
            double[] p0 = POINTS[Math.floorMod(i - 1, n)], p1 = POINTS[i], p2 = POINTS[(i + 1) % n], p3 = POINTS[(i + 2) % n];
            double len = Math.hypot(p2[0] - p1[0], p2[1] - p1[1]);
            int steps = Math.max(4, (int) Math.ceil(len * 2));
            for (int k = 0; k < steps; k++) {
                double t = k / (double) steps, t2 = t * t, t3 = t2 * t;
                double x = 0.5 * (2 * p1[0] + (-p0[0] + p2[0]) * t + (2 * p0[0] - 5 * p1[0] + 4 * p2[0] - p3[0]) * t2 + (-p0[0] + 3 * p1[0] - 3 * p2[0] + p3[0]) * t3);
                double z = 0.5 * (2 * p1[1] + (-p0[1] + p2[1]) * t + (2 * p0[1] - 5 * p1[1] + 4 * p2[1] - p3[1]) * t2 + (-p0[1] + 3 * p1[1] - 3 * p2[1] + p3[1]) * t3);
                out.add(new Vec3(ox + x, y, oz + z));
            }
        }
        out.add(out.get(0));
        out.add(out.get(1)); // (closing the loop: the last piece points the right way)
        return out;
    }

    /** How sharply the track turns at point i (radians per block, signed: + to the left). */
    static double bend(List<Vec3> t, int i) {
        int n = t.size() - 2;
        Vec3 a = t.get(Math.floorMod(i - 6, n)), b = t.get(Math.floorMod(i, n)), c = t.get(Math.floorMod(i + 6, n));
        double a1 = Math.atan2(b.z - a.z, b.x - a.x), a2 = Math.atan2(c.z - b.z, c.x - b.x), d = a2 - a1;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d / Math.max(1, a.distanceTo(c));
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        trackPoints = garages = raceCars = seats = tyres = gravel = posts = lights = haulers = kerbBlocks = 0;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 30, mc("grass_block"));
        List<Vec3> t = track(x0, z0, g);
        trackPoints = t.size();
        // the run-off first (gravel traps and tyre walls outside the corners), then the track over it
        steps.add(b -> runoff(b, t, g));
        steps.add(b -> {
            Roads.Style st = new Roads.Style();
            st.kerbs = true;
            st.rails = false;
            st.centre = mc("black_concrete");
            st.lane = mc("black_concrete");
            st.surface = mc("black_concrete");
            st.lampEvery = 0;
            st.lanesEachWay = 1;
            Roads.lay(b, t, TRACK, st);
        });
        steps.add(b -> kerbs(b, t, g));
        steps.add(b -> grid(b, x0, z0, g));
        steps.add(b -> pits(b, x0, z0, g));
        steps.add(b -> grandstands(b, x0, z0, g, t));
        steps.add(b -> marshals(b, t, g));
        steps.add(b -> paddock(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            spawnCars(level, x0, z0, g);
            Districts.save(level, "raceway", new BlockPos(x0 + 400, g + 1, z0 + PIT_Z - 2), 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    /** Outside every corner: a wide gravel trap, then a wall of stacked tyres (black, with a white one every so often). */
    static void runoff(BuildQueue.Builder b, List<Vec3> t, int g) {
        int n = t.size() - 2;
        for (int i = 0; i < n; i++) {
            double k = bend(t, i);
            if (Math.abs(k) < 0.008) continue;
            Vec3 p = t.get(i), q = t.get((i + 1) % n);
            Vec3 d = new Vec3(q.x - p.x, 0, q.z - p.z).normalize();
            Vec3 left = new Vec3(d.z, 0, -d.x); // (the outside of a left turn is on the right)
            Vec3 out = k > 0 ? left.scale(-1) : left;
            for (double o = TRACK / 2.0 + 2; o <= TRACK / 2.0 + 16; o += 0.5) {
                int x = (int) Math.floor(p.x + out.x * o), z = (int) Math.floor(p.z + out.z * o);
                if (o < TRACK / 2.0 + 15) {
                    b.set(x, g, z, mc("gravel"));
                    gravel++;
                } else if (i % 2 == 0) {
                    for (int y = g + 1; y <= g + 2; y++) b.set(x, y, z, mc((i / 2) % 6 == 0 ? "white_concrete" : "black_wool"));
                    tyres++;
                }
            }
        }
    }

    /** Red and white kerbs on the inside and outside of every corner (the lay() shoulder is red and white too). */
    static void kerbs(BuildQueue.Builder b, List<Vec3> t, int g) {
        int n = t.size() - 2;
        for (int i = 0; i < n; i++) {
            if (Math.abs(bend(t, i)) < 0.008) continue;
            Vec3 p = t.get(i), q = t.get((i + 1) % n);
            Vec3 d = new Vec3(q.x - p.x, 0, q.z - p.z).normalize(), side = new Vec3(-d.z, 0, d.x);
            for (double o : new double[]{-TRACK / 2.0 - 1, -TRACK / 2.0 - 0.5, TRACK / 2.0 + 0.5, TRACK / 2.0 + 1}) {
                int x = (int) Math.floor(p.x + side.x * o), z = (int) Math.floor(p.z + side.z * o);
                b.set(x, g, z, mc((i / 4) % 2 == 0 ? "red_concrete" : "white_concrete"));
                kerbBlocks++;
            }
        }
    }

    /** The starting grid on the main straight (white boxes, staggered), the start line, the lights gantry over it. */
    static void grid(BuildQueue.Builder b, int x0, int z0, int g) {
        int line = 420;
        for (int z = STRAIGHT_Z - TRACK / 2 + 1; z <= STRAIGHT_Z + TRACK / 2 - 1; z++) b.set(x0 + line, g, z0 + z, mc(Math.floorMod(z, 2) == 0 ? "white_concrete" : "black_concrete"));
        for (int k = 0; k < 10; k++) {
            int x = line - 8 - k * 9, z = STRAIGHT_Z + (k % 2 == 0 ? -4 : 4);
            for (int dz = -2; dz <= 2; dz++) b.set(x0 + x, g, z0 + z + dz, mc("white_concrete"));
            b.set(x0 + x - 1, g, z0 + z - 2, mc("white_concrete"));
            b.set(x0 + x - 1, g, z0 + z + 2, mc("white_concrete"));
        }
        // the gantry: two legs, a beam, five pairs of red lights
        for (int z : new int[]{STRAIGHT_Z - TRACK / 2 - 2, STRAIGHT_Z + TRACK / 2 + 2}) for (int y = g + 1; y <= g + 9; y++) b.set(x0 + line + 2, y, z0 + z, mc("gray_concrete"));
        for (int z = STRAIGHT_Z - TRACK / 2 - 2; z <= STRAIGHT_Z + TRACK / 2 + 2; z++) for (int y = g + 8; y <= g + 10; y++) b.set(x0 + line + 2, y, z0 + z, mc("black_concrete"));
        for (int k = 0; k < 5; k++) {
            b.set(x0 + line + 1, g + 9, z0 + STRAIGHT_Z - 4 + k * 2, mc("redstone_lamp[lit=true]"));
            lights++;
        }
        Districts.sign(b, "APEX RACEWAY", z0 + STRAIGHT_Z, g + 14, x0 + line + 2, Direction.WEST, 1, mc("white_concrete"));
        for (int z = STRAIGHT_Z - 24; z <= STRAIGHT_Z + 24; z++) for (int y = g + 11; y <= g + 15; y++) if (Math.abs(z - STRAIGHT_Z) > TRACK / 2 + 2 || y > g + 10) b.set(x0 + line + 3, y, z0 + z, mc("red_concrete"));
    }

    /** The pit lane, the pit wall, twelve garages with their doors open on the lane, the control tower, the podium. */
    static void pits(BuildQueue.Builder b, int x0, int z0, int g) {
        // the pit lane (a strip beside the straight, inside it), its white lines, the pit wall between
        for (int x = PIT_X0 - 40; x < PIT_X1 + 40; x++) {
            for (int z = PIT_Z - 6; z <= PIT_Z + 3; z++) b.set(x0 + x, g, z0 + z, mc(z == PIT_Z - 6 || z == PIT_Z + 3 ? "white_concrete" : "gray_concrete"));
            if (x >= PIT_X0 - 20 && x < PIT_X1 + 20) for (int y = g + 1; y <= g + 2; y++) b.set(x0 + x, y, z0 + PIT_Z + 5, mc(y == g + 2 && x % 10 < 5 ? "red_concrete" : "white_concrete"));
        }
        // the garages: one long building, a door on the lane for each, team colours over them
        String[] teams = {"orange", "light_blue", "red", "lime", "white", "black", "yellow", "purple", "green", "blue", "pink", "gray"};
        int gw = (PIT_X1 - PIT_X0) / GARAGES;
        int za = PIT_Z - 30, zb = PIT_Z - 7;
        for (int x = PIT_X0; x < PIT_X1; x++)
            for (int z = za; z <= zb; z++) {
                int k = (x - PIT_X0) / gw, u = (x - PIT_X0) % gw;
                boolean wall = u == 0 || z == za || x == PIT_X1 - 1;
                boolean front = z == zb;
                b.set(x0 + x, g, z0 + z, mc(u == 0 ? "gray_concrete" : "light_gray_concrete"));
                for (int y = g + 1; y <= g + 12; y++) {
                    BlockState st = CityBuilder.AIR;
                    if (y <= g + 6) {
                        if (wall) st = mc("white_concrete");
                        else if (front) st = u > 2 && u < gw - 2 && y <= g + 5 ? CityBuilder.AIR : mc(teams[k % teams.length] + "_concrete");
                    } else if (y == g + 7) st = mc("smooth_stone");
                    else if (y <= g + 11) st = wall || front ? (front ? mc("glass") : mc("white_concrete")) : CityBuilder.AIR; // the hospitality floor
                    else st = mc("smooth_stone_slab");
                    b.set(x0 + x, y, z0 + z, st);
                }
                // inside each garage: tool chests on the back wall, tyre stacks, lights
                if (!wall && z == za + 1 && u % 3 == 1) {
                    b.set(x0 + x, g + 1, z0 + z, mc("red_concrete"));
                    b.set(x0 + x, g + 2, z0 + z, mc("iron_trapdoor"));
                }
                if (!wall && z == za + 3 && (u == 1 || u == gw - 2)) for (int y = g + 1; y <= g + 4; y++) b.set(x0 + x, y, z0 + z, mc("black_wool"));
                if (!wall && (z - za) % 6 == 3 && u == gw / 2) b.set(x0 + x, g + 6, z0 + z, mc("sea_lantern"));
            }
        garages = GARAGES;
        // the control tower at the end, glass all round its top
        int tx = PIT_X1 + 8, tz = PIT_Z - 20;
        for (int y = g + 1; y <= g + 26; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
            if (Math.abs(dx) == 5 || Math.abs(dz) == 5) b.set(x0 + tx + dx, y, z0 + tz + dz, mc(y > g + 20 ? "light_blue_stained_glass" : "white_concrete"));
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) b.set(x0 + tx + dx, g + 27, z0 + tz + dz, mc("smooth_stone_slab"));
        // the podium on the paddock side of the tower: 2, 1, 3
        int px = PIT_X1 + 24, pz = PIT_Z - 20;
        for (int k = 0; k < 3; k++) {
            int h = k == 1 ? 3 : k == 0 ? 2 : 1;
            for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) for (int y = g + 1; y <= g + h; y++)
                b.set(x0 + px + k * 3 + dx, y, z0 + pz + dz, mc(k == 1 ? "gold_block" : k == 0 ? "iron_block" : "copper_block"));
        }
    }

    /** Grandstands: long stepped rows of coloured seats under a roof, along the main straight and at the hairpin. */
    static void grandstands(BuildQueue.Builder b, int x0, int z0, int g, List<Vec3> t) {
        String[] colours = {"red", "white", "blue"};
        // along the straight (south of it)
        stand(b, x0 + 200, z0 + STRAIGHT_Z + TRACK / 2 + 6, 420, 12, g, colours, true);
        // at the hairpin (east, outside the run-off)
        stand(b, x0 + 868, z0 + 380, 120, 10, g, colours, false);
    }

    /** A stand of `rows` rows, `len` long, rising away from the track (south, or east). */
    static void stand(BuildQueue.Builder b, int x, int z, int len, int rows, int g, String[] colours, boolean alongX) {
        for (int i = 0; i < len; i++)
            for (int r = 0; r < rows; r++) {
                int px = alongX ? x + i : x + r * 2, pz = alongX ? z + r * 2 : z + i;
                for (int y = g + 1; y <= g + r + 1; y++) {
                    b.set(px, y, pz, mc("light_gray_concrete"));
                    b.set(px + (alongX ? 0 : 1), y, pz + (alongX ? 1 : 0), mc("light_gray_concrete"));
                }
                if (i % 2 == 0) {
                    String c = colours[(i / 20 + r) % colours.length];
                    b.set(px, g + r + 2, pz + (alongX ? 1 : 0), mc(c + "_concrete"));
                    seats++;
                }
            }
        // the roof on posts
        int top = g + rows + 8;
        for (int i = 0; i < len; i++)
            for (int r = 0; r < rows * 2 + 2; r++) {
                int px = alongX ? x + i : x + r, pz = alongX ? z + r : z + i;
                b.set(px, top + r / 4, pz, mc("white_concrete"));
                if (i % 20 == 0 && r == rows * 2 + 1) for (int y = g + 1; y < top + r / 4; y++) b.set(px, y, pz, mc("gray_concrete"));
            }
    }

    /** Marshal posts (little orange huts with a flag) beside the track every so often. */
    static void marshals(BuildQueue.Builder b, List<Vec3> t, int g) {
        int n = t.size() - 2;
        for (int i = 60; i < n; i += 260) {
            Vec3 p = t.get(i), q = t.get((i + 1) % n);
            Vec3 d = new Vec3(q.x - p.x, 0, q.z - p.z).normalize(), side = new Vec3(-d.z, 0, d.x);
            double sgn = bend(t, i) > 0 ? 1 : -1; // (on the inside of the bend)
            int x = (int) Math.floor(p.x + side.x * sgn * (TRACK / 2.0 + 5)), z = (int) Math.floor(p.z + side.z * sgn * (TRACK / 2.0 + 5));
            for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) {
                for (int y = g + 1; y <= g + 3; y++) if (dx != 1 || dz != 1 || y == g + 3) b.set(x + dx, y, z + dz, mc(y == g + 3 ? "white_concrete" : "orange_concrete"));
            }
            for (int y = g + 4; y <= g + 6; y++) b.set(x, y, z, mc("iron_bars"));
            b.set(x, g + 6, z + 1, mc("yellow_wool"));
            posts++;
        }
    }

    /** The paddock behind the garages: tarmac, motorhomes for the teams, and the haulers (spawned once it's built). */
    static void paddock(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = PIT_X0 - 20; x < 500; x++) for (int z = PIT_Z - 74; z < PIT_Z - 31; z++) b.set(x0 + x, g, z0 + z, mc(Math.floorMod(z, 12) == 0 && Math.floorMod(x, 4) < 2 ? "white_concrete" : "gray_concrete"));
        String[] teams = {"orange", "light_blue", "red", "lime", "white", "black"};
        for (int k = 0; k < 5; k++) {
            int x = PIT_X0 + 10 + k * 54, z = PIT_Z - 72;
            for (int dx = 0; dx < 22; dx++) for (int dz = 0; dz < 9; dz++) for (int y = g + 1; y <= g + 7; y++) {
                boolean edge = dx == 0 || dx == 21 || dz == 0 || dz == 8;
                if (edge || y == g + 7) b.set(x0 + x + dx, y, z0 + z + dz, mc(y >= g + 3 && y <= g + 5 && dz == 8 && dx > 1 && dx < 20 ? "glass" : y == g + 6 ? teams[k] + "_concrete" : "white_concrete"));
            }
            for (int dx = 2; dx < 20; dx++) b.set(x0 + x + dx, g + 4, z0 + z + 10, mc(teams[k] + "_wool")); // the awning
        }
    }

    /** The race cars in the garages (GT cars in team colours, one gold), more on the grid, the haulers in the paddock. */
    static void spawnCars(ServerLevel level, int x0, int z0, int g) {
        DyeColor[] team = {DyeColor.ORANGE, DyeColor.LIGHT_BLUE, DyeColor.RED, DyeColor.LIME, DyeColor.WHITE, DyeColor.BLACK, DyeColor.YELLOW, DyeColor.PURPLE,
            DyeColor.GREEN, DyeColor.BLUE, DyeColor.PINK, DyeColor.GRAY};
        int gw = (PIT_X1 - PIT_X0) / GARAGES;
        for (int k = 0; k < GARAGES; k++) {
            var type = k == 6 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY : com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR;
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, level);
            car.snapTo(x0 + PIT_X0 + k * gw + gw / 2.0, g + 1, z0 + PIT_Z - 16, 0, 0);
            car.setColor(team[k]);
            if (k == 3) car.setFinish(com.beckytidus.girlfriendmod.entity.CarEntity.GOLD);
            if (level.addFreshEntity(car)) raceCars++;
        }
        // the front of the grid, waiting to go
        for (int k = 0; k < 6; k++) {
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR, level);
            car.snapTo(x0 + 420 - 8 - k * 9 - 2.5, g + 1, z0 + STRAIGHT_Z + (k % 2 == 0 ? -4 : 4) + 0.5, 270, 0);
            car.setColor(team[(k * 5) % team.length]);
            if (level.addFreshEntity(car)) raceCars++;
        }
        // formula cars at the back of the grid
        for (int k = 6; k < 10; k++) {
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FORMULA, level);
            car.snapTo(x0 + 420 - 8 - k * 9 - 2.5, g + 1, z0 + STRAIGHT_Z + (k % 2 == 0 ? -4 : 4) + 0.5, 270, 0);
            car.setColor(team[(k * 7) % team.length]);
            if (level.addFreshEntity(car)) raceCars++;
        }
        // the haulers, side by side in the paddock
        for (int k = 0; k < 4; k++) {
            var h = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR_HAULER, level);
            h.snapTo(x0 + PIT_X0 + 30 + k * 60 + 0.5, g + 1, z0 + PIT_Z - 46.5, 90, 0);
            h.setColor(team[k]);
            if (level.addFreshEntity(h)) haulers++;
        }
    }
}
