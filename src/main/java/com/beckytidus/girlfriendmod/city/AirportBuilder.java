package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A whole airport on flat ground: a long runway with markings and lights, a taxiway, a big apron, a glass terminal
 * with jet bridges, a control tower (elevator to the cab), three hangars with fighter jets you can fly, and airliners
 * plus a jumbo jet parked at the gates (block-built, a generic white livery with a pink heart on the tail).
 *
 * <p>Layout, in blocks from the corner (x east, z south): runway z 0..22, taxiway z 38..48, apron z 48..100,
 * hangars x 25..124 z 70..110, terminal x 150..330 z 100..128, tower at x 352..356 z 112..116, road z 134..144.
 */
public final class AirportBuilder {
    public static final int W = 400, D = 152;
    public static final int[] GATES = {170, 225, 280, 325};
    public static final int[] HANGARS = {25, 60, 95};

    /** The corner of the last airport built this session, its ground level, the spawn spot and the tower pads. */
    public static BlockPos lastOrigin, lastSpawn, lastTowerBase, lastTowerTop;
    public static int lastGround;
    public static final List<BlockPos> lastHangars = new ArrayList<>();
    public static final List<BlockPos> lastPlanes = new ArrayList<>();

    private AirportBuilder() {
    }

    static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    /** Where the airport's corner goes so you stand on the apron between two gates, looking out at the runway. */
    public static BlockPos originFor(BlockPos player) {
        return new BlockPos(player.getX() - 252, player.getY(), player.getZ() - 94);
    }

    public static BuildQueue.Job build(ServerLevel level, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        final int x0 = origin.getX(), z0 = origin.getZ();
        level.getChunk((x0 + W / 2) >> 4, (z0 + D / 2) >> 4);
        final int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + W / 2, z0 + D / 2) - 1;
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        lastSpawn = new BlockPos(x0 + 252, g + 1, z0 + 94);
        lastHangars.clear();
        lastPlanes.clear();
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        // clear anything standing on the site (and fill any holes), a stripe at a time
        for (int sx = 0; sx < W; sx += 40) {
            final int a = sx;
            steps.add(b -> {
                for (int x = x0 + a; x < Math.min(x0 + W, x0 + a + 40); x++) {
                    for (int z = z0 - 4; z < z0 + D + 4; z++) {
                        level.getChunk(x >> 4, z >> 4);
                        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                        for (int y = g + 1; y < Math.min(top, g + 90); y++) b.set(x, y, z, CityBuilder.AIR);
                        if (top <= g) for (int y = Math.max(top, g - 3); y <= g; y++) b.set(x, y, z, mc("grass_block"));
                    }
                }
            });
        }
        steps.add(b -> runway(b, x0, z0, g));
        steps.add(b -> taxiway(b, x0, z0, g));
        steps.add(b -> apron(b, x0, z0, g));
        steps.add(b -> terminal(b, x0, z0, g));
        for (int gx : GATES) steps.add(b -> jetBridge(b, x0 + gx, z0, g));
        steps.add(b -> tower(b, x0, z0, g));
        for (int hx : HANGARS) steps.add(b -> hangar(b, x0 + hx, z0 + 70, g));
        steps.add(b -> landside(b, x0, z0, g));
        // the planes at the gates: an airliner, the jumbo, two more airliners, and one waiting on the taxiway
        steps.add(b -> plane(b, x0 + GATES[0], g, z0 + 88, Direction.SOUTH, false));
        steps.add(b -> plane(b, x0 + GATES[1], g, z0 + 89, Direction.SOUTH, true));
        steps.add(b -> plane(b, x0 + GATES[2], g, z0 + 88, Direction.SOUTH, false));
        steps.add(b -> plane(b, x0 + GATES[3], g, z0 + 88, Direction.SOUTH, false));
        steps.add(b -> plane(b, x0 + 60, g, z0 + 43, Direction.WEST, false));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            save(level);
            if (done != null) done.run();
        };
        return job;
    }

    // ---------------------------------------------------------------- the airfield

    private static void runway(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState tar = mc("gray_concrete"), white = mc("white_concrete"), edge = mc("sea_lantern"), green = mc("verdant_froglight"),
            red = mc("redstone_lamp"), grass = mc("grass_block");
        int rx0 = x0 + 10, rx1 = x0 + 390, rz0 = z0, rz1 = z0 + 22, mid = z0 + 11;
        for (int x = rx0; x <= rx1; x++) {
            for (int z = rz0; z <= rz1; z++) {
                int lx = x - rx0, lz = z - rz0;
                BlockState st = tar;
                boolean end = lx < 14 || x > rx1 - 14;
                if (z == mid && !end && Math.floorMod(lx, 12) < 6) st = white;                        // centre line dashes
                if (lx >= 2 && lx < 12 && (lz % 3 != 0) && lz >= 2 && lz <= 20) st = white; // piano keys
                if (x > rx1 - 14 && x <= rx1 - 2 && lz >= 2 && lz <= 20 && (lz % 3 != 0)) st = white;
                if ((lx >= 60 && lx <= 72 || x <= rx1 - 60 && x >= rx1 - 72) && (lz >= 5 && lz <= 7 || lz >= 15 && lz <= 17)) st = white; // aiming marks
                if (lz == 1 || lz == 21) st = white;                                                  // edge lines
                if ((lz == 0 || lz == 22) && Math.floorMod(lx, 8) == 0) st = edge;                    // edge lights
                if ((lx == 0 || x == rx1) && lz % 2 == 0) st = lx == 0 ? green : green;               // threshold lights
                b.set(x, g, z, st);
            }
        }
        // approach lights out past both ends, in the grass
        for (int k = 1; k <= 8; k++) {
            for (int dz = -2; dz <= 2; dz += 2) {
                b.set(rx0 - k, g, mid + dz, k % 2 == 0 ? edge : grass);
                b.set(rx1 + Math.min(k, 9), g, mid + dz, k % 2 == 0 ? edge : grass);
            }
        }
        b.set(rx0 - 1, g, mid, red);
        // a windsock by the runway
        int wx = x0 + 120, wz = z0 + 30;
        for (int y = 1; y <= 6; y++) b.set(wx, g + y, wz, mc("andesite_wall"));
        b.set(wx + 1, g + 6, wz, mc("orange_wool"));
        b.set(wx + 2, g + 6, wz, mc("white_wool"));
        b.set(wx + 3, g + 6, wz, mc("orange_wool"));
    }

    private static void taxiway(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState tar = mc("gray_concrete"), yellow = mc("yellow_concrete"), blue = mc("blue_concrete");
        int tz0 = z0 + 38, tz1 = z0 + 48;
        for (int x = x0 + 20; x <= x0 + 380; x++) {
            for (int z = tz0; z <= tz1; z++) {
                BlockState st = tar;
                if (z == tz0 + 5) st = yellow;
                if ((z == tz0 || z == tz1) && Math.floorMod(x - x0, 10) == 0) st = blue;
                b.set(x, g, z, st);
            }
        }
        // three links across to the runway
        for (int cx : new int[]{25, 200, 375}) {
            for (int x = x0 + cx - 5; x <= x0 + cx + 5; x++) {
                for (int z = z0 + 23; z < tz0; z++) b.set(x, g, z, x == x0 + cx ? yellow : tar);
            }
            // a hold line in front of the runway
            for (int x = x0 + cx - 5; x <= x0 + cx + 5; x++) b.set(x, g, z0 + 26, yellow);
        }
    }

    private static void apron(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState pad = mc("light_gray_concrete"), yellow = mc("yellow_concrete");
        for (int x = x0 + 20; x <= x0 + 380; x++) {
            for (int z = z0 + 49; z <= z0 + 100; z++) {
                BlockState st = pad;
                for (int gx : GATES) if (x == x0 + gx && z >= z0 + 52) st = yellow;          // lead-in lines to each gate
                if (z == z0 + 99 && Math.floorMod(x - x0, 4) < 2) st = yellow;               // the stop bar along the terminal
                b.set(x, g, z, st);
            }
        }
        // in front of the hangars, the lead-in lines
        for (int hx : HANGARS) for (int z = z0 + 49; z < z0 + 70; z++) b.set(x0 + hx + 15, g, z, yellow);
    }

    // ---------------------------------------------------------------- the terminal

    private static void terminal(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState white = mc("white_concrete"), glass = mc("light_blue_stained_glass"), clear = mc("glass"), floor = mc("smooth_quartz"),
            light = mc("pearlescent_froglight"), pink = mc("pink_concrete"), stripe = mc("light_gray_concrete");
        int tx0 = x0 + 145, tx1 = x0 + 345, tz0 = z0 + 100, tz1 = z0 + 128;
        for (int x = tx0; x <= tx1; x++) {
            int roof = g + 13 + (int) Math.round(2 * Math.sin((x - tx0) / 18.0)); // a gently waving roof
            for (int z = tz0; z <= tz1; z++) {
                b.set(x, g, z, (Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0) ? stripe : floor);
                boolean wallX = x == tx0 || x == tx1, wallZ = z == tz0 || z == tz1;
                for (int y = g + 1; y < roof; y++) {
                    if (wallX || wallZ) {
                        BlockState st;
                        if (wallZ && !wallX) {
                            boolean mullion = Math.floorMod(x - tx0, 5) == 0;
                            st = y == g + 7 ? white : mullion ? white : (z == tz0 ? clear : glass);   // floor-to-ceiling glass
                        } else st = (y >= g + 3 && y <= g + 10 && Math.floorMod(z, 3) != 0) ? glass : white;
                        b.set(x, y, z, st);
                    } else b.set(x, y, z, CityBuilder.AIR);
                }
                b.set(x, roof, z, (wallX || wallZ) ? pink : white);
                b.set(x, roof + 1, z, wallZ || wallX ? white : CityBuilder.AIR);
                if (!wallX && !wallZ && Math.floorMod(x - tx0, 7) == 3 && Math.floorMod(z - tz0, 7) == 3) b.set(x, roof, z, light);
            }
        }
        // the doors out to the road (landside) and the gate doors (airside, by each jet bridge)
        for (int x = x0 + 241; x <= x0 + 249; x++) for (int y = g + 1; y <= g + 4; y++) b.set(x, y, tz1, CityBuilder.AIR);
        for (int x = x0 + 250; x <= x0 + 253; x++) for (int y = g + 1; y <= g + 3; y++) b.set(x, y, tz0, CityBuilder.AIR); // to the apron
        // seats facing the windows at every gate, a check-in hall along the back, departure boards, plants
        BlockState seat = CityBuilder.facing(mc("quartz_stairs"), Direction.SOUTH), table = mc("pink_glazed_terracotta");
        for (int gx : GATES) {
            for (int row = 0; row < 3; row++) {
                int z = tz0 + 6 + row * 3;
                for (int k = -6; k <= 6; k++) if (k != 0) b.set(x0 + gx + k, g + 1, z, seat);
            }
            // a gate desk and a sign
            b.set(x0 + gx + 3, g + 1, tz0 + 2, white);
            b.set(x0 + gx + 4, g + 1, tz0 + 2, white);
            b.set(x0 + gx + 3, g + 2, tz0 + 2, mc("pink_carpet"));
            for (int k = -2; k <= 2; k++) {
                b.set(x0 + gx + k, g + 8, tz0 + 1, mc("black_concrete"));
                b.set(x0 + gx + k, g + 9, tz0 + 1, k % 2 == 0 ? mc("ochre_froglight") : mc("black_concrete"));
            }
        }
        for (int x = tx0 + 10; x <= tx1 - 10; x += 16) {
            if (x > x0 + 233 && x < x0 + 257) continue;
            for (int k = 0; k < 6; k++) b.set(x + k, g + 1, tz1 - 6, k == 0 || k == 5 ? pink : white);       // check-in counters
            for (int k = 0; k < 6; k++) b.set(x + k, g + 2, tz1 - 6, k == 0 || k == 5 ? CityBuilder.AIR : mc("white_carpet"));
            for (int k = 0; k < 6; k++) for (int y = 5; y <= 7; y++)                                        // departure boards
                b.set(x + k, g + y, tz1 - 1, (y == 6 && k % 2 == 1) ? mc("ochre_froglight") : mc("black_concrete"));
        }
        for (int x = tx0 + 4; x <= tx1 - 4; x += 12) {
            b.set(x, g + 1, tz0 + 16, mc("moss_block"));
            b.set(x, g + 2, tz0 + 16, mc("azalea"));
        }
        // drinks machines along the back wall
        BlockState vend = CityBuilder.mod("vending_machine");
        if (vend != null) for (int x = tx0 + 20; x <= tx1 - 20; x += 40) b.set(x, g + 1, tz1 - 2, CityBuilder.facing(vend, Direction.SOUTH));
        // a little café in the middle, under a pink awning
        int cx = x0 + 245, cz = tz0 + 16;
        for (int x = cx - 4; x <= cx + 4; x++) {
            b.set(x, g + 1, cz, x == cx - 4 || x == cx + 4 ? pink : white);
            b.set(x, g + 4, cz, mc("pink_wool"));
        }
        for (int k : new int[]{-3, 0, 3}) {
            b.set(cx + k, g + 1, cz + 3, table);
            b.set(cx + k - 1, g + 1, cz + 3, CityBuilder.facing(mc("oak_stairs"), Direction.EAST));
        }
        // AIRPORT in pink lights over the landside doors
        String[] letters = {
            "010101111111111", // A
            "111010010010111", // I
            "110101110101101", // R
            "110101110100100", // P
            "111101101101111", // O
            "110101110101101", // R
            "111010010010010", // T
        };
        int sx = x0 + 245 - (letters.length * 4) / 2, sx2 = x0 + 295;
        for (int li = 0; li < letters.length; li++)
            for (int row = 0; row < 5; row++)
                for (int col = 0; col < 3; col++)
                    if (letters[li].charAt(row * 3 + col) == '1') b.set(sx + li * 4 + col, g + 11 - row, tz1 + 1, light);
        // the same over the airside glass, readable from the apron
        for (int li = 0; li < letters.length; li++)
            for (int row = 0; row < 5; row++)
                for (int col = 0; col < 3; col++)
                    if (letters[li].charAt(row * 3 + col) == '1') b.set(sx2 + (letters.length - 1 - li) * 4 + (2 - col), g + 8 - row, tz0 - 1, mc("pink_concrete"));
    }

    /** A jet bridge from the terminal out to the plane's front door (on its left, which is east for a plane facing south). */
    private static void jetBridge(BuildQueue.Builder b, int gx, int z0, int g) {
        BlockState wall = mc("light_gray_concrete"), glass = mc("glass_pane"), floor = mc("gray_carpet");
        int bx0 = gx + 5, bx1 = gx + 7, y0 = g + 5;
        for (int z = z0 + 90; z < z0 + 100; z++) {
            for (int x = bx0 - 1; x <= bx1 + 1; x++) {
                b.set(x, y0, z, wall);
                b.set(x, y0 + 4, z, wall);
                for (int y = y0 + 1; y <= y0 + 3; y++) {
                    if (x == bx0 - 1 || x == bx1 + 1) b.set(x, y, z, y == y0 + 2 ? glass : wall);
                    else b.set(x, y, z, y == y0 + 1 ? floor : CityBuilder.AIR);
                }
            }
        }
        // the cab end against the fuselage and a leg down to its wheels
        for (int y = y0 + 1; y <= y0 + 3; y++) b.set(bx0 - 1, y, z0 + 92, CityBuilder.AIR);
        for (int y = g + 1; y < y0; y++) {
            b.set(gx + 6, y, z0 + 92, mc("andesite_wall"));
        }
        b.set(gx + 5, g + 1, z0 + 92, mc("black_concrete"));
        b.set(gx + 7, g + 1, z0 + 92, mc("black_concrete"));
        // the doorway into the terminal at bridge height, and stairs down inside
        for (int x = bx0; x <= bx1; x++) for (int y = y0 + 1; y <= y0 + 3; y++) b.set(x, y, z0 + 100, CityBuilder.AIR);
        for (int k = 0; k < 5; k++) {
            for (int x = bx0; x <= bx1; x++) {
                b.set(x, y0 - k, z0 + 101 + k, CityBuilder.facing(mc("smooth_quartz_stairs"), Direction.NORTH));
                for (int y = y0 - k + 1; y <= y0 + 3; y++) b.set(x, y, z0 + 101 + k, CityBuilder.AIR);
            }
        }
    }

    // ---------------------------------------------------------------- the tower and the hangars

    private static void tower(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState white = mc("white_concrete"), glass = mc("light_blue_stained_glass"), dark = mc("gray_concrete");
        int cx = x0 + 354, cz = z0 + 114, top = g + 40;
        for (int y = g; y <= top; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    BlockState st = y == g ? mc("smooth_stone") : edge ? (dx == 0 && Math.floorMod(y, 4) == 0 ? glass : white) : CityBuilder.AIR;
                    b.set(cx + dx, y, cz + dz, st);
                }
            }
        }
        for (int y = g + 1; y <= g + 3; y++) b.set(cx, y, cz + 2, CityBuilder.AIR); // the door (landside)
        // the cab: wider, all glass, a dark band and a roof with a beacon and an antenna
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                boolean rim = Math.abs(dx) == 5 || Math.abs(dz) == 5;
                b.set(cx + dx, top, cz + dz, dark);
                for (int y = top + 1; y <= top + 4; y++) b.set(cx + dx, y, cz + dz, rim ? glass : CityBuilder.AIR);
                b.set(cx + dx, top + 5, cz + dz, rim ? white : (Math.abs(dx) == 3 && Math.abs(dz) == 3) ? mc("sea_lantern") : dark);
                b.set(cx + dx, top + 6, cz + dz, Math.abs(dx) <= 3 && Math.abs(dz) <= 3 ? white : CityBuilder.AIR);
            }
        }
        b.set(cx, top + 7, cz, mc("redstone_lamp"));
        for (int y = top + 7; y <= top + 11; y++) b.set(cx + 2, y, cz + 2, mc("lightning_rod"));
        b.set(cx, top + 6, cz, mc("sea_lantern"));
        // consoles around the window and a chair
        for (int dx = -4; dx <= 4; dx++) b.set(cx + dx, top + 1, cz - 4, mc("light_gray_concrete"));
        b.set(cx, top + 1, cz - 3, CityBuilder.facing(mc("dark_oak_stairs"), Direction.SOUTH));
        // an elevator from the bottom to the cab
        BlockState pad = CityBuilder.mod("elevator");
        if (pad != null) {
            b.set(cx, g, cz, pad);
            b.set(cx, top, cz, pad);
            lastTowerBase = new BlockPos(cx, g, cz);
            lastTowerTop = new BlockPos(cx, top, cz);
        }
    }

    /** A rounded hangar (open at the north end), big doors pushed back to the sides, lights inside. */
    private static void hangar(BuildQueue.Builder b, int hx, int hz, int g) {
        BlockState shell = mc("light_gray_concrete"), pink = mc("pink_concrete"), floor = mc("smooth_stone"), yellow = mc("yellow_concrete");
        int w = 31, d = 40;
        double cx = hx + (w - 1) / 2.0, r = (w - 1) / 2.0 + 0.5;
        int[] top = new int[w];
        for (int i = 0; i < w; i++) top[i] = (int) Math.floor(0.85 * Math.sqrt(Math.max(0, r * r - (hx + i - cx) * (hx + i - cx)))) + 1;
        for (int i = 0; i < w; i++) {
            int x = hx + i;
            int lo = Math.min(top[i], Math.min(i > 0 ? top[i - 1] : 0, i < w - 1 ? top[i + 1] : 0));
            for (int z = hz; z < hz + d; z++) {
                b.set(x, g, z, (i == 15 && z > hz + 2) ? yellow : floor);
                for (int y = 1; y <= top[i]; y++) {
                    boolean onShell = y >= lo;
                    BlockState st = CityBuilder.AIR;
                    if (onShell) st = (z == hz || z == hz + d - 1) ? pink : shell;
                    else if (z == hz + d - 1) st = shell;                                            // the back wall
                    else if (z == hz && (i < 4 || i >= w - 4)) st = mc("iron_block");               // the doors, slid aside
                    b.set(x, g + y, z, st);
                }
            }
        }
        // lights hanging down the middle and a workbench at the back
        for (int z = hz + 4; z < hz + d - 2; z += 6) {
            b.set(hx + 15, g + top[15] - 1, z, mc("iron_chain"));
            b.set(hx + 15, g + top[15] - 2, z, mc("lantern").setValue(BlockStateProperties.HANGING, true));
            b.set(hx + 8, g + top[8] - 1, z, mc("lantern").setValue(BlockStateProperties.HANGING, true));
            b.set(hx + 22, g + top[22] - 1, z, mc("lantern").setValue(BlockStateProperties.HANGING, true));
        }
        for (int k = 3; k <= 8; k++) b.set(hx + k, g + 1, hz + d - 2, k % 3 == 0 ? mc("smithing_table") : mc("crafting_table"));
        for (int k = 22; k <= 27; k++) b.set(hx + k, g + 1, hz + d - 2, mc("red_concrete"));                 // tool chests
        lastHangars.add(new BlockPos(hx + 15, g + 1, hz + 18));
    }

    private static void landside(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState tar = mc("black_concrete"), white = mc("white_concrete"), walk = mc("smooth_stone");
        for (int x = x0 + 140; x <= x0 + 350; x++) {
            for (int z = z0 + 129; z <= z0 + 150; z++) {
                BlockState st;
                if (z <= z0 + 133) st = walk;
                else if (z <= z0 + 144) st = (z == z0 + 139 && Math.floorMod(x, 6) < 3) ? white : tar;
                else st = (Math.floorMod(x - x0, 4) == 0) ? white : tar;                              // parking bays
                b.set(x, g, z, st);
            }
            if (Math.floorMod(x - x0, 14) == 0) {                                                       // street lights
                for (int y = 1; y <= 4; y++) b.set(x, g + y, z0 + 131, mc("andesite_wall"));
                b.set(x, g + 5, z0 + 131, mc("lantern"));
            }
        }
        // trees along the front
        for (int x = x0 + 146; x <= x0 + 334; x += 18) if (x < x0 + 236 || x > x0 + 254) CityBuilder.tree(b, x, z0 + 132, g, "cherry", 5);
    }

    // ---------------------------------------------------------------- the planes

    /**
     * A block-built airliner (or the jumbo with four engines and an upper deck). Nose at (nx, nz), pointing {@code dir};
     * gear on the ground at {@code g}. White body, a pink cheat line and tail with a white heart, grey engines.
     */
    static void plane(BuildQueue.Builder b, int nx, int g, int nz, Direction dir, boolean jumbo) {
        int L = jumbo ? 58 : 40;
        double R = jumbo ? 3.6 : 2.6;
        double cu = 3 + R;                                // fuselage centre height above the ground
        int span = jumbo ? 30 : 19;
        BlockState white = mc("white_concrete"), belly = mc("light_gray_concrete"), pink = mc("pink_concrete"), win = mc("light_blue_stained_glass"),
            cockpit = mc("black_stained_glass"), engine = mc("light_gray_concrete"), intake = mc("black_concrete"), wing = mc("white_concrete"),
            wheel = mc("black_concrete"), strut = mc("andesite_wall"), heart = mc("white_concrete"), dark = mc("gray_concrete");
        int fx = dir.getStepX(), fz = dir.getStepZ();      // forward
        int sx = -fz, sz = fx;                             // a side
        // local (d back from the nose, s across, u up) to the world
        java.util.function.BiConsumer<int[], BlockState> put = (p, st) -> b.set(nx - fx * p[0] + sx * p[1], g + p[2], nz - fz * p[0] + sz * p[1], st);
        lastPlanes.add(new BlockPos(nx, g, nz));
        // the body: radius along its length (round nose, tapering upswept tail)
        for (int d = 0; d < L; d++) {
            double rr = R, cc = cu;
            if (d < 6) rr = R * Math.sqrt(Math.max(0.05, 1 - Math.pow((6 - d) / 6.5, 2)));
            int tail = L - 12;
            if (d > tail) {
                double t = (d - tail) / 12.0;
                rr = R - (R - 0.9) * t;
                cc = cu + (R - 0.9) * t;
            }
            for (int s = (int) -Math.ceil(R + 2); s <= Math.ceil(R + 2); s++) {
                for (int u = 1; u <= (int) Math.ceil(cu + R + 5); u++) {
                    double du = u - cc, ds = s;
                    boolean in = ds * ds + du * du <= rr * rr;
                    boolean deck = false;
                    if (jumbo && d >= 3 && d <= 24) {                                       // the hump of the upper deck
                        double hr = 2.4 * (d < 7 ? Math.sqrt(Math.max(0.1, (d - 2) / 5.0)) : d > 18 ? Math.max(0.2, 1 - (d - 18) / 6.5) : 1);
                        double hu = u - (cc + 2.2);
                        deck = ds * ds + hu * hu <= hr * hr;
                        in |= deck;
                    }
                    if (!in) continue;
                    double rel = du / rr;
                    boolean surfaceSide = ds * ds + du * du > (rr - 1.1) * (rr - 1.1) || deck;
                    BlockState st = rel < -0.45 ? belly : white;
                    if (Math.abs(rel + 0.1) < 0.2 && surfaceSide && Math.abs(s) >= 1) st = pink;                     // the cheat line
                    if (Math.abs(rel - 0.28) < 0.17 && Math.abs(Math.abs(ds) - rr) < 1.0 && d >= 7 && d <= L - 13 && d % 2 == 0) st = win; // windows
                    if (deck && Math.abs(u - (cc + 2.6)) < 0.6 && Math.abs(s) >= 2 && d >= 7 && d <= 20 && d % 2 == 0) st = win;
                    if (d >= 1 && d <= 3 && rel > 0.1 && rel < 0.65 && !jumbo) st = cockpit;                         // the cockpit glass
                    if (jumbo && d >= 3 && d <= 5 && u - (cc + 2.2) > -0.5 && u - (cc + 2.2) < 1.5) st = cockpit;
                    put.accept(new int[]{d, s, u}, st);
                }
            }
        }
        // the doors (left side, front and back)
        for (int dd : new int[]{6, L - 14}) for (int u = (int) Math.round(cu - 1); u <= Math.round(cu + 1); u++)
            put.accept(new int[]{dd, (int) Math.round(R), u}, dark);
        // the wings: low, swept, tapering, with winglets
        int root = (int) (L * 0.36), wu = (int) Math.round(cu - R + 1);
        for (int s = 1; s <= span; s++) {
            int lead = root + (int) Math.round(s * 0.55);
            int chord = Math.max(2, (int) Math.round((jumbo ? 11 : 8) - s * (jumbo ? 0.28 : 0.3)));
            for (int side : new int[]{1, -1}) {
                for (int d = lead; d < lead + chord; d++) put.accept(new int[]{d, side * s, wu}, wing);
                if (s == span) for (int u = 1; u <= 2; u++) put.accept(new int[]{lead + chord - 2, side * s, wu + u}, pink);
                if (s == span) put.accept(new int[]{lead, side * s, wu}, mc("red_concrete"));                      // nav lights
            }
        }
        // engines under the wings
        int[] engines = jumbo ? new int[]{8, 16} : new int[]{6};
        for (int es : engines) {
            int lead = root + (int) Math.round(es * 0.55) - 4;
            for (int side : new int[]{1, -1}) {
                for (int d = lead; d < lead + (jumbo ? 7 : 6); d++) {
                    for (int a = -1; a <= 1; a++) {
                        for (int c = -1; c <= 1; c++) {
                            BlockState st = (d == lead && a == 0 && c == 0) ? intake : (d == lead + (jumbo ? 6 : 5) && a == 0 && c == 0) ? dark : engine;
                            if (d == lead + 1 && a == 0 && c == 0) st = intake;
                            put.accept(new int[]{d, side * es + a, wu - 2 + c}, st);
                        }
                    }
                }
                put.accept(new int[]{lead + 3, side * es, wu}, mc("light_gray_concrete"));                          // the pylon
            }
        }
        // the tail: a pink fin with a white heart, and the stabilisers
        int finBase = (int) Math.round(cu + R - 0.5), finH = jumbo ? 11 : 8;
        for (int h = 0; h <= finH; h++) {
            int lead = L - 13 + (int) Math.round(h * 0.7);
            for (int d = lead; d <= Math.min(L, lead + Math.max(3, 9 - h / 2)); d++) put.accept(new int[]{d, 0, finBase + h}, pink);
        }
        String[] heartRows = {"01010", "11111", "11111", "01110", "00100"};
        int hd = L - 5, hu = finBase + finH - 3;
        for (int row = 0; row < 5; row++)
            for (int col = 0; col < 5; col++)
                if (heartRows[row].charAt(col) == '1') put.accept(new int[]{hd - 2 + col, 0, hu - row}, heart);
        int stabU = (int) Math.round(cu + 0.5), stabSpan = jumbo ? 10 : 7;
        for (int s = 1; s <= stabSpan; s++) {
            int lead = L - 7 + (int) Math.round(s * 0.5);
            for (int side : new int[]{1, -1}) for (int d = lead; d < Math.min(L + 1, lead + Math.max(2, 5 - s / 2)); d++) put.accept(new int[]{d, side * s, stabU}, white);
        }
        // landing gear: one under the nose, two (or four) mains under the wings
        int bottom = (int) Math.round(cu - R);
        java.util.function.BiConsumer<Integer, Integer> gear = (d, s) -> {
            put.accept(new int[]{d, s, 1}, wheel);
            put.accept(new int[]{d + 1, s, 1}, wheel);
            for (int u = 2; u <= bottom; u++) put.accept(new int[]{d, s, u}, strut);
        };
        gear.accept(4, 0);
        int mainD = root + 4;
        for (int s : jumbo ? new int[]{2, -2, 4, -4} : new int[]{2, -2}) gear.accept(mainD + (Math.abs(s) > 2 ? 3 : 0), s);
    }

    // ---------------------------------------------------------------- remembering it

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_airport.txt");
    }

    public static void save(ServerLevel level) {
        if (lastSpawn == null) return;
        try {
            Files.writeString(file(level.getServer()), level.dimension().toString().replace(' ', '_') + " " + lastSpawn.getX() + " " + lastSpawn.getY() + " " + lastSpawn.getZ());
        } catch (Exception ignored) {
        }
    }

    /** Where you stand on the apron, or null if there's no airport in this world. */
    public static BlockPos load(MinecraftServer server) {
        try {
            String[] p = Files.readString(file(server)).trim().split("\\s+");
            return new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
        } catch (Exception e) {
            return null;
        }
    }

    /** Parks a fighter in each hangar (nose out to the apron) and two out front, ready to fly. Returns how many. */
    public static int parkFighters(ServerLevel level) {
        int n = 0;
        List<BlockPos> spots = new ArrayList<>(lastHangars);
        if (lastOrigin != null) {
            spots.add(lastOrigin.offset(128, 1, 58));
            spots.add(lastOrigin.offset(140, 1, 58));
        }
        if (lastOrigin != null) {
            var heli = new com.beckytidus.girlfriendmod.entity.HeliEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.HELI, level);
            heli.snapTo(lastOrigin.getX() + 365.5, lastOrigin.getY() + 1, lastOrigin.getZ() + 85.5, 180f, 0f);
            if (level.addFreshEntity(heli)) n++;
        }
        for (BlockPos p : spots) {
            var jet = new com.beckytidus.girlfriendmod.entity.JetEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.JET, level);
            jet.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 180f, 0f);
            jet.setYBodyRot(180f);
            jet.setYHeadRot(180f);
            if (level.addFreshEntity(jet)) n++;
        }
        return n;
    }
}
