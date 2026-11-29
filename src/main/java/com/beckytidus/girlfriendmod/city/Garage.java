package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Pink Customs: a garage with a wide open bay, the customs pad inside (drive on, stop, and the menu opens: paint,
 * neon underglow, horn), tool chests, tyres and a lift, pink neon, and its animated sign over the door.
 * One lot (26 x 26), open to the street on its south side.
 */
public final class Garage {
    public static BlockPos lastDriveway, lastPad;

    private Garage() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    static void build(BuildQueue.Builder b, int x0, int z0, int g) {
        BlockState floor = mc("smooth_stone"), wall = mc("light_gray_concrete"), white = mc("white_concrete"), pink = mc("pink_concrete"),
            lamp = mc("sea_lantern"), neon = mc("pearlescent_froglight"), drive = mc("gray_concrete"), line = mc("white_concrete");
        for (int x = x0; x < x0 + CityBuilder.CELL; x++) for (int z = z0; z < z0 + CityBuilder.CELL; z++) {
            b.set(x, g, z, z >= z0 + 20 ? ((x == x0 + 15 || x == x0 + 16) && (z - z0) % 2 == 0 ? line : drive) : floor);
            for (int y = g + 1; y <= g + 9; y++) b.set(x, y, z, CityBuilder.AIR);
        }
        for (int x = x0 + 2; x <= x0 + 23; x++) {
            for (int z = z0 + 3; z <= z0 + 19; z++) {
                boolean edge = x == x0 + 2 || x == x0 + 23 || z == z0 + 3 || z == z0 + 19;
                for (int y = g + 1; y <= g + 6; y++) {
                    if (!edge) continue;
                    boolean door = z == z0 + 19 && x >= x0 + 12 && x <= x0 + 19 && y <= g + 4; // clear of the street trees and lamps out front
                    b.set(x, y, z, door ? CityBuilder.AIR : y == g + 3 ? pink : (y == g + 2 && z != z0 + 19 && (x + z) % 3 == 0 ? mc("glass") : wall));
                }
                b.set(x, g + 7, z, edge ? pink : (x - x0) % 4 == 1 && (z - z0) % 4 == 1 ? lamp : white);
                if (!edge && (z == z0 + 4 || x == x0 + 3 || x == x0 + 22)) b.set(x, g + 6, z, neon); // neon strip round the walls
            }
        }
        // the customs pad, 4 x 6, in the middle of the bay
        BlockState pad = CityBuilder.mod("customs_pad");
        if (pad != null) for (int x = x0 + 14; x <= x0 + 17; x++) for (int z = z0 + 9; z <= z0 + 14; z++) b.set(x, g + 1, z, pad);
        lastPad = new BlockPos(x0 + 15, g + 1, z0 + 11);
        // the sign over the door
        Ads.board(b, "billboard", x0 + 16, g + 5, z0 + 20, Direction.SOUTH, 4);
        // a lift with a car-shaped space, tyres, tools, shelves, oil drums
        for (int y = 1; y <= 4; y++) {
            b.set(x0 + 4, g + y, z0 + 6, mc("iron_block"));
            b.set(x0 + 8, g + y, z0 + 6, mc("iron_block"));
        }
        for (int x = x0 + 4; x <= x0 + 8; x++) b.set(x, g + 4, z0 + 6, mc("yellow_concrete"));
        String[][] kit = {{"tool_chest", "4", "17", "N"}, {"tool_chest", "5", "17", "N"}, {"workbench", "21", "6", "W"}, {"pegboard", "21", "8", "W"},
            {"tire_stack", "20", "17", "N"}, {"tire_stack", "21", "17", "N"}, {"oil_drum", "21", "15", "W"}, {"garage_shelf", "17", "4", "S"},
            {"garage_shelf", "16", "4", "S"}, {"toolbox", "21", "10", "W"}, {"vending_machine", "3", "12", "W"}, {"bar_stool", "6", "12", "S"}};
        for (String[] k : kit) {
            BlockState st = CityBuilder.mod(k[0]);
            if (st == null) continue;
            Direction d = switch (k[3]) {
                case "N" -> Direction.NORTH;
                case "S" -> Direction.SOUTH;
                case "E" -> Direction.EAST;
                default -> Direction.WEST;
            };
            b.set(x0 + Integer.parseInt(k[1]), g + 1, z0 + Integer.parseInt(k[2]), CityBuilder.facing(st, d));
        }
        // a couple of street lamps by the driveway
        for (int x : new int[]{x0 + 10, x0 + 21}) {
            for (int y = 1; y <= 3; y++) b.set(x, g + y, z0 + 23, mc("andesite_wall"));
            b.set(x, g + 4, z0 + 23, mc("lantern"));
        }
        lastDriveway = new BlockPos(x0 + 16, g + 1, z0 + 23);
    }

    /** A garage on its own (no city): built where you stand, the bay opening to the south. */
    public static void buildHere(ServerLevel level, BlockPos at, Runnable done) {
        int x0 = at.getX() - 16, z0 = at.getZ() - 23;
        level.getChunk(at.getX() >> 4, at.getZ() >> 4);
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        steps.add(b -> {
            CityBuilder.materials();
            build(b, x0, z0, g);
        });
        BuildQueue.Job job = BuildQueue.submit(level, steps, null, null);
        job.done = () -> {
            save(level);
            done.run();
        };
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_garage.txt");
    }

    public static void save(ServerLevel level) {
        if (lastDriveway == null) return;
        try {
            Files.writeString(file(level.getServer()), lastDriveway.getX() + " " + lastDriveway.getY() + " " + lastDriveway.getZ());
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
