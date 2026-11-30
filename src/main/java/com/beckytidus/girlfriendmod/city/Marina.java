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
 * The beach and marina: a boardwalk with palm trees and lamps, a wide sandy beach with umbrellas, towels and loungers,
 * a lifeguard tower, a volleyball net, the sea (a big calm bay) with three wooden piers, rowing boats tied up, and a
 * white party yacht moored at the middle pier (a deck with a hot tub, a cabin, a sundeck up top, pink lights).
 *
 * <p>Layout from the corner (x east, z south): boardwalk z 0..5, beach z 6..27, the bay z 28..99, 140 wide.
 */
public final class Marina {
    public static final int W = 140, D = 100;
    public static BlockPos lastOrigin, lastSpawn, lastYacht;
    public static int lastGround;

    private Marina() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    /** Where it goes so you arrive on the boardwalk, looking out to sea. */
    public static BlockPos originFor(BlockPos player) {
        return new BlockPos(player.getX() - W / 2, player.getY(), player.getZ() - 2);
    }

    public static void build(ServerLevel level, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        level.getChunk((x0 + W / 2) >> 4, z0 >> 4);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + W / 2, z0 + 2) - 1;
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        lastSpawn = new BlockPos(x0 + W / 2, g + 1, z0 + 2);
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        for (int sx = 0; sx < W; sx += 20) {
            int a = sx;
            steps.add(b -> ground(b, level, x0 + a, z0, Math.min(20, W - a), g));
        }
        steps.add(b -> boardwalk(b, x0, z0, g));
        steps.add(b -> beach(b, x0, z0, g));
        steps.add(b -> piers(b, x0, z0, g));
        steps.add(b -> yacht(b, x0 + 62, z0 + 52, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            boats(level, x0, z0, g);
            save(level);
            if (done != null) done.run();
        };
    }

    /** One stripe: clear the air, then sand for the beach and water (four deep, sand under it) for the bay. */
    private static void ground(BuildQueue.Builder b, ServerLevel level, int xa, int z0, int w, int g) {
        for (int x = xa; x < xa + w; x++) {
            for (int z = z0 - 2; z < z0 + D; z++) {
                level.getChunk(x >> 4, z >> 4);
                for (int y = g + 1; y <= g + 20; y++) b.set(x, y, z, CityBuilder.AIR);
                int lz = z - z0;
                if (lz < 28) {
                    b.set(x, g, z, lz < 6 ? mc("stripped_oak_wood") : mc("sand"));
                    b.set(x, g - 1, z, mc("sandstone"));
                } else {
                    // the bay gets deeper away from the shore
                    int depth = Math.max(0, Math.min(Math.min(5, 1 + (lz - 28) / 6), g - level.getMinY() - 2)); // (never through the bottom of the world)
                    for (int y = g - depth; y <= g; y++) b.set(x, y, z, mc("water"));
                    b.set(x, g - depth - 1, z, mc("sand"));
                }
            }
        }
    }

    private static void palm(BuildQueue.Builder b, int x, int z, int g, int h) {
        for (int y = 1; y <= h; y++) b.set(x + (y > h - 2 ? 1 : 0), g + y, z, mc("jungle_log"));
        int tx = x + 1, ty = g + h + 1;
        BlockState leaf = mc("jungle_leaves").trySetValue(BlockStateProperties.PERSISTENT, true);
        b.set(tx, ty, z, leaf);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int k = 1; k <= 3; k++) b.set(tx + d.getStepX() * k, ty - (k == 3 ? 1 : 0), z + d.getStepZ() * k, leaf);
        }
        b.set(tx + 1, ty - 1, z + 1, mc("cocoa").trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
    }

    private static void boardwalk(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int x = x0; x < x0 + W; x++) {
            if ((x - x0) % 12 == 4) {
                for (int y = 1; y <= 3; y++) b.set(x, g + y, z0 + 5, mc("spruce_fence"));
                b.set(x, g + 4, z0 + 5, mc("lantern"));
            }
            if ((x - x0) % 16 == 10) palm(b, x, z0 + 1, g, 6 + (x % 3));
            if ((x - x0) % 16 == 2) {
                // a bench facing the sea
                b.set(x, g + 1, z0 + 3, CityBuilder.facing(mc("spruce_stairs"), Direction.NORTH));
                b.set(x + 1, g + 1, z0 + 3, CityBuilder.facing(mc("spruce_stairs"), Direction.NORTH));
            }
        }
        // drinks machines and a little beach bar hut
        BlockState vend = CityBuilder.mod("vending_machine");
        if (vend != null) {
            b.set(x0 + 30, g + 1, z0 + 1, CityBuilder.facing(vend, Direction.NORTH));
            b.set(x0 + 110, g + 1, z0 + 1, CityBuilder.facing(vend, Direction.NORTH));
        }
        int hx = x0 + 84;
        for (int dx = 0; dx < 7; dx++) {
            b.set(hx + dx, g + 1, z0 + 3, mc("bamboo_block"));
            b.set(hx + dx, g + 4, z0 + 2, mc("pink_wool"));
            b.set(hx + dx, g + 4, z0 + 3, mc("white_wool"));
            b.set(hx + dx, g + 4, z0 + 4, mc("pink_wool"));
        }
        for (int y = 1; y <= 3; y++) {
            b.set(hx, g + y, z0 + 4, mc("bamboo_fence"));
            b.set(hx + 6, g + y, z0 + 4, mc("bamboo_fence"));
        }
        BlockState stool = CityBuilder.mod("bar_stool");
        if (stool != null) for (int dx = 1; dx < 6; dx += 2) b.set(hx + dx, g + 1, z0 + 4, CityBuilder.facing(stool, Direction.NORTH));
    }

    private static void beach(BuildQueue.Builder b, int x0, int z0, int g) {
        String[] umbrella = {"pink_wool", "light_blue_wool", "yellow_wool", "lime_wool", "magenta_wool"};
        int k = 0;
        for (int x = x0 + 6; x < x0 + W - 6; x += 13) {
            int z = z0 + 12 + (k % 2) * 6;
            for (int y = 1; y <= 3; y++) b.set(x, g + y, z, mc("birch_fence"));
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(x + dx, g + 4, z + dz, mc(umbrella[Math.floorMod(k + Math.abs(dx + dz), umbrella.length)]));
            // two towels
            for (int dz = 1; dz <= 2; dz++) {
                b.set(x - 2, g + 1, z + dz, mc((k % 2 == 0 ? "pink" : "light_blue") + "_carpet"));
                b.set(x + 2, g + 1, z + dz, mc((k % 2 == 0 ? "white" : "yellow") + "_carpet"));
            }
            k++;
        }
        BlockState lounger = CityBuilder.mod("pool_lounger");
        if (lounger != null) for (int x = x0 + 12; x < x0 + W - 12; x += 13) b.set(x, g + 1, z0 + 22, CityBuilder.facing(lounger, Direction.SOUTH));
        // the lifeguard tower
        int lx = x0 + 100, lz = z0 + 16;
        for (int[] c : new int[][]{{0, 0}, {3, 0}, {0, 3}, {3, 3}}) for (int y = 1; y <= 4; y++) b.set(lx + c[0], g + y, lz + c[1], mc("stripped_birch_log"));
        for (int dx = 0; dx <= 3; dx++) for (int dz = 0; dz <= 3; dz++) {
            b.set(lx + dx, g + 5, lz + dz, mc("birch_planks"));
            b.set(lx + dx, g + 8, lz + dz, mc("red_concrete"));
        }
        for (int dx = 0; dx <= 3; dx++) {
            b.set(lx + dx, g + 6, lz, mc("white_concrete"));
            b.set(lx + dx, g + 6, lz + 3, mc("birch_fence"));
        }
        for (int y = 6; y <= 7; y++) {
            b.set(lx, y + g, lz + 1, mc("birch_fence"));
            b.set(lx + 3, y + g, lz + 1, mc("birch_fence"));
        }
        for (int y = 1; y <= 4; y++) b.set(lx + 4, g + y, lz + 1, mc("ladder").trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        // a volleyball net
        int vx = x0 + 30, vz = z0 + 14;
        for (int y = 1; y <= 3; y++) {
            b.set(vx, g + y, vz, mc("spruce_fence"));
            b.set(vx + 8, g + y, vz, mc("spruce_fence"));
        }
        for (int dx = 1; dx < 8; dx++) b.set(vx + dx, g + 3, vz, mc("white_wool"));
        // shells and a sandcastle
        b.set(x0 + 60, g + 1, z0 + 24, mc("sandstone_wall"));
        b.set(x0 + 61, g + 1, z0 + 24, mc("sandstone"));
        b.set(x0 + 62, g + 1, z0 + 24, mc("sandstone_wall"));
        b.set(x0 + 61, g + 2, z0 + 24, mc("sandstone_wall"));
    }

    private static void piers(BuildQueue.Builder b, int x0, int z0, int g) {
        for (int px : new int[]{20, 70, 120}) {
            for (int z = z0 + 26; z < z0 + 26 + 40; z++) {
                for (int dx = -1; dx <= 1; dx++) b.set(x0 + px + dx, g + 1, z, mc("spruce_planks"));
                if ((z - z0) % 6 == 0) {
                    for (int dx : new int[]{-2, 2}) {
                        for (int y = g - 3; y <= g + 2; y++) b.set(x0 + px + dx, y, z, mc("spruce_log"));
                    }
                    b.set(x0 + px - 2, g + 3, z, mc("lantern"));
                }
            }
        }
    }

    /** A white party yacht, bow to the south, moored along the middle pier. (cx, cz) is the middle of the stern. */
    static void yacht(BuildQueue.Builder b, int cx, int cz, int g) {
        int L = 34;
        BlockState hull = mc("white_concrete"), stripe = mc("blue_concrete"), deck = mc("birch_planks"), glass = mc("light_blue_stained_glass"),
            dark = mc("black_stained_glass"), pink = mc("pink_concrete"), rail = mc("glass_pane"), lamp = mc("pearlescent_froglight");
        lastYacht = new BlockPos(cx, g + 3, cz + 10);
        for (int u = 0; u < L; u++) {
            // beam: full width at the back, narrowing to the bow
            int half = u < L - 12 ? 5 : Math.max(0, 5 - (u - (L - 12)) / 2);
            for (int v = -half; v <= half; v++) {
                boolean side = Math.abs(v) == half;
                for (int y = g - 2; y <= g + 1; y++) b.set(cx + v, y, cz + u, side ? (y == g ? stripe : hull) : (y < g + 1 ? hull : CityBuilder.AIR));
                b.set(cx + v, g + 2, cz + u, side ? rail : deck);
                if (side && u % 4 == 0) b.set(cx + v, g + 3, cz + u, lamp);
            }
        }
        // the main cabin (u 6..20), tinted windows, a door at the back
        for (int u = 6; u <= 20; u++) for (int v = -4; v <= 4; v++) {
            boolean wall = Math.abs(v) == 4 || u == 6 || u == 20;
            for (int y = g + 3; y <= g + 5; y++) {
                if (!wall) {
                    b.set(cx + v, y, cz + u, CityBuilder.AIR);
                    continue;
                }
                boolean door = u == 6 && Math.abs(v) <= 1 && y <= g + 4;
                b.set(cx + v, y, cz + u, door ? CityBuilder.AIR : y == g + 4 && !(u == 6) ? dark : hull);
            }
            b.set(cx + v, g + 6, cz + u, Math.abs(v) == 4 ? rail : deck); // the sundeck
        }
        // up top: a hot tub, loungers and a little helm with a pink canopy
        for (int u = 8; u <= 11; u++) for (int v = -2; v <= 1; v++) {
            boolean rim = u == 8 || u == 11 || v == -2 || v == 1;
            b.set(cx + v, g + 7, cz + u, rim ? mc("smooth_quartz") : mc("water"));
            if (!rim) b.set(cx + v, g + 6, cz + u, mc("sea_lantern"));
        }
        BlockState lounger = CityBuilder.mod("pool_lounger");
        if (lounger != null) for (int v = -3; v <= 3; v += 3) b.set(cx + v, g + 7, cz + 15, CityBuilder.facing(lounger, Direction.SOUTH));
        for (int v = -2; v <= 2; v++) {
            b.set(cx + v, g + 10, cz + 18, pink);
            b.set(cx + v, g + 10, cz + 19, pink);
        }
        for (int y = g + 7; y <= g + 9; y++) {
            b.set(cx - 2, y, cz + 19, mc("iron_bars"));
            b.set(cx + 2, y, cz + 19, mc("iron_bars"));
        }
        b.set(cx, g + 7, cz + 19, mc("dark_oak_fence"));
        // a stairway up from the back deck, and the swim platform
        for (int k = 0; k < 4; k++) b.set(cx + 3, g + 3 + k, cz + 2 + k, CityBuilder.facing(mc("birch_stairs"), Direction.SOUTH));
        for (int v = -4; v <= 4; v++) b.set(cx + v, g + 1, cz - 1, deck);
        // her name on the stern... well, a heart
        b.set(cx - 1, g, cz - 1, pink);
        b.set(cx + 1, g, cz - 1, pink);
        b.set(cx, g - 1, cz - 1, pink);
        // inside: couches and a table
        BlockState couch = CityBuilder.mod("couch"), table = CityBuilder.mod("coffee_table");
        if (couch != null) for (int u = 9; u <= 13; u++) b.set(cx - 3, g + 3, cz + u, CityBuilder.facing(couch, Direction.EAST));
        if (table != null) b.set(cx - 1, g + 3, cz + 11, table);
        // the mast with a pink flag, string lights to the bow
        for (int y = g + 7; y <= g + 13; y++) b.set(cx, y, cz + 24, mc("iron_bars"));
        b.set(cx + 1, g + 13, cz + 24, pink);
        b.set(cx + 2, g + 13, cz + 24, pink);
        for (int u = 25; u < L - 2; u += 2) b.set(cx, g + 13 - (u - 24) / 2, cz + u, lamp);
    }

    /** Rowing boats tied up along the piers (she'll climb into yours). */
    private static void boats(ServerLevel level, int x0, int z0, int g) {
        int[][] spots = {{17, 40}, {23, 50}, {117, 40}, {123, 48}};
        for (int[] s : spots) {
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(s[0] < 60 ? "cherry_boat" : "birch_boat"));
            var boat = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (boat == null) continue;
            boat.snapTo(x0 + s[0] + 0.5, g + 0.5, z0 + s[1] + 0.5, 180f, 0f);
            level.addFreshEntity(boat);
        }
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_marina.txt");
    }

    public static void save(ServerLevel level) {
        if (lastSpawn == null) return;
        try {
            Files.writeString(file(level.getServer()), lastSpawn.getX() + " " + lastSpawn.getY() + " " + lastSpawn.getZ());
        } catch (Exception ignored) {
        }
    }

    public static BlockPos load(MinecraftServer server) {
        try {
            String[] p = Files.readString(file(server)).trim().split("\\s+");
            return new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        } catch (Exception e) {
            return null;
        }
    }
}
