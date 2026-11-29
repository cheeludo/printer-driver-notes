package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** A gas station: a lit canopy over two pump islands, and a little shop with drinks machines and snacks behind it. */
final class GasStation {
    private GasStation() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    static void build(BuildQueue.Builder b, int x0, int z0, int g) {
        int C = CityBuilder.CELL;
        for (int x = x0; x < x0 + C; x++) for (int z = z0; z < z0 + C; z++) {
            b.set(x, g, z, z < z0 + 16 ? mc("gray_concrete") : mc("smooth_stone"));
            for (int y = g + 1; y <= g + 8; y++) b.set(x, y, z, CityBuilder.AIR);
        }
        // the canopy on four posts, lights underneath, a red band round the edge
        for (int x = x0 + 3; x <= x0 + 22; x++) for (int z = z0 + 3; z <= z0 + 13; z++) {
            boolean edge = x == x0 + 3 || x == x0 + 22 || z == z0 + 3 || z == z0 + 13;
            b.set(x, g + 6, z, edge ? mc("red_concrete") : mc("white_concrete"));
            b.set(x, g + 5, z, !edge && (x - x0) % 3 == 0 && (z - z0) % 3 == 0 ? mc("sea_lantern") : CityBuilder.AIR);
            if (edge) b.set(x, g + 5, z, mc("red_concrete"));
        }
        for (int[] c : new int[][]{{6, 6}, {19, 6}, {6, 10}, {19, 10}}) for (int y = 1; y <= 4; y++) b.set(x0 + c[0], g + y, z0 + c[1], mc("white_concrete"));
        // two pump islands, three pumps each
        for (int iz : new int[]{6, 10}) {
            for (int x = x0 + 8; x <= x0 + 17; x++) b.set(x, g + 1, z0 + iz, mc("smooth_stone_slab"));
            for (int x = x0 + 9; x <= x0 + 16; x += 3) {
                b.set(x, g + 1, z0 + iz, mc("red_concrete"));
                b.set(x, g + 2, z0 + iz, mc("white_concrete"));
                b.set(x, g + 3, z0 + iz, mc("red_concrete"));
                b.set(x + 1, g + 2, z0 + iz, mc("iron_bars"));
            }
        }
        // the shop: glass front toward the pumps
        for (int x = x0 + 4; x <= x0 + 21; x++) for (int z = z0 + 17; z <= z0 + 24; z++) {
            boolean edge = x == x0 + 4 || x == x0 + 21 || z == z0 + 17 || z == z0 + 24;
            for (int y = g + 1; y <= g + 4; y++) {
                if (!edge) continue;
                boolean front = z == z0 + 17 && y <= g + 3 && x > x0 + 4 && x < x0 + 21;
                boolean door = z == z0 + 17 && (x == x0 + 12 || x == x0 + 13) && y <= g + 2;
                b.set(x, y, z, door ? CityBuilder.AIR : front ? mc("glass") : y == g + 4 ? mc("red_concrete") : mc("white_concrete"));
            }
            b.set(x, g + 5, z, mc("white_concrete"));
            if (!edge && (x - x0) % 4 == 0 && (z - z0) % 3 == 0) b.set(x, g + 4, z, mc("sea_lantern"));
        }
        Ads.billboardOnLegs(b, x0 + 13, g + 5, z0 + 21, Direction.NORTH, 1, 1);
        String[][] kit = {{"wall_shelf", "6", "23", "N"}, {"wall_shelf", "8", "23", "N"}, {"wall_shelf", "10", "23", "N"}, {"fridge", "19", "23", "N"},
            {"fridge", "18", "23", "N"}, {"kitchen_counter", "15", "20", "W"}, {"kitchen_counter", "15", "21", "W"}, {"coffee_maker", "16", "23", "N"},
            {"vending_machine", "8", "16", "S"}, {"vending_machine", "17", "16", "S"}, {"potted_plant", "5", "18", "N"}};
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
    }
}
