package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/**
 * A multi-level parking garage on a 26 x 26 lot that you can drive all the way up: the way in is on the south side, and
 * ramps zig-zag up (the east lane climbs north, the west lane climbs south, a block up every four), each landing on the
 * next deck with the next ramp waiting across the aisle. Concrete decks with painted bays and lights, pillars, low walls,
 * an elevator up the middle, a big P on the front, cars parked about, and an open roof deck with lamps.
 *
 * <p>From the corner (x east, z south): the west lane x 1..6, the bays x 8..17, the east lane x 19..24; the ramps run
 * z 4..19, the aisles are z 0..3 and 20..25. Deck k is at ground + 4k.
 */
public final class ParkingGarage {
    public static final int SIZE = 26, STOREY = 4;

    private ParkingGarage() {
    }

    private static BlockState mc(String n) {
        return Districts.mc(n);
    }

    /** The ramp's surface height (above deck k) at z, for ramp k; 0 where there's no ramp. */
    static int rampRise(int k, int lz) {
        if (lz < 4 || lz > 19) return 0;
        // even ramps climb northward (from z 19 to 4), odd ones southward (from 4 to 19)
        int along = k % 2 == 0 ? 19 - lz : lz - 4;
        return 1 + along / 4;
    }

    static boolean eastLane(int lx) {
        return lx >= 19 && lx <= 24;
    }

    static boolean westLane(int lx) {
        return lx >= 1 && lx <= 6;
    }

    /** Builds one with {@code decks} levels above the ground floor (the top one open to the sky). */
    static void build(BuildQueue.Builder b, int x0, int z0, int g, int decks) {
        BlockState slab = mc("light_gray_concrete"), line = mc("white_concrete"), wall = mc("gray_concrete"), pillar = mc("smooth_stone"),
            yellow = mc("yellow_concrete"), lamp = mc("sea_lantern"), guard = mc("light_gray_stained_glass");
        // clear the lot
        for (int x = x0; x < x0 + SIZE; x++) for (int z = z0; z < z0 + SIZE; z++) for (int y = g + 1; y <= g + STOREY * decks + 6; y++) b.set(x, y, z, CityBuilder.AIR);
        for (int k = 0; k <= decks; k++) {
            int y = g + k * STOREY;
            for (int lx = 0; lx < SIZE; lx++) {
                for (int lz = 0; lz < SIZE; lz++) {
                    int x = x0 + lx, z = z0 + lz;
                    // the hole in this deck where the ramp from below comes up
                    boolean hole = k > 0 && lz >= 4 && lz <= 19 && ((k - 1) % 2 == 0 ? eastLane(lx) : westLane(lx)) && rampRise(k - 1, lz) < STOREY;
                    if (hole) continue;
                    BlockState s = slab;
                    // painted bays in the middle, a yellow line along the aisles, arrows of a sort on the lanes
                    if (lx >= 8 && lx <= 17 && lz >= 4 && lz <= 19 && (lz - 4) % 3 == 0 && lx != 12 && lx != 13) s = line;
                    if ((lz == 3 || lz == 20) && lx >= 7 && lx <= 18) s = yellow;
                    b.set(x, y, z, s);
                    // the edge: a low wall with a gap at the way in (ground floor, south side, the east lane)
                    boolean edge = lx == 0 || lx == SIZE - 1 || lz == 0 || lz == SIZE - 1;
                    boolean wayIn = k == 0 && lz == SIZE - 1 && eastLane(lx);
                    if (edge && !wayIn) {
                        // two full blocks high (the top one glass), so a car can't hop it: they step up a block at a time
                        b.set(x, y + 1, z, wall);
                        b.set(x, y + 2, z, guard);
                    }
                }
            }
            // ramp k (to the next deck): solid steps, one block up every four
            if (k < decks) {
                for (int lz = 4; lz <= 19; lz++) {
                    int rise = rampRise(k, lz);
                    for (int lx = 0; lx < SIZE; lx++) {
                        if (k % 2 == 0 ? !eastLane(lx) : !westLane(lx)) continue;
                        b.set(x0 + lx, y + rise, z0 + lz, (lz + rise) % 4 == 0 ? yellow : slab);
                        // (the ramp hangs from the deck above: nothing under it but air, and the deck below)
                    }
                    // walls along both sides of the ramp, so you can't drive off it: solid on the outside, a rail on the inside once it's up off the deck
                    int outer = k % 2 == 0 ? SIZE - 1 : 0, inner = k % 2 == 0 ? 18 : 7;
                    for (int yy = y + 1; yy <= y + rise + 1; yy++) b.set(x0 + outer, yy, z0 + lz, wall);
                    b.set(x0 + outer, y + rise + 2, z0 + lz, guard);
                    if (rise >= 2) {
                        b.set(x0 + inner, y + rise + 1, z0 + lz, wall);
                        b.set(x0 + inner, y + rise + 2, z0 + lz, guard);
                    }
                    // and round the hole it comes up through on the deck above
                    int up = y + STOREY;
                    if (rise < STOREY) {
                        b.set(x0 + inner, up + 1, z0 + lz, wall);
                        b.set(x0 + inner, up + 2, z0 + lz, guard);
                    }
                }
                int up = y + STOREY, end = k % 2 == 0 ? 20 : 3;
                for (int lx = 0; lx < SIZE; lx++) {
                    if (k % 2 == 0 ? !eastLane(lx) : !westLane(lx)) continue;
                    b.set(x0 + lx, up + 1, z0 + end, wall);
                    b.set(x0 + lx, up + 2, z0 + end, guard);
                }
            }
            // pillars between the lanes and the bays, and lights under the deck above
            if (k < decks) {
                for (int lz : new int[]{4, 11, 19}) for (int lx : new int[]{7, 18}) for (int yy = y + 1; yy < y + STOREY; yy++) b.set(x0 + lx, yy, z0 + lz, pillar);
                for (int lz : new int[]{1, 22}) for (int lx : new int[]{7, 18}) for (int yy = y + 1; yy < y + STOREY; yy++) b.set(x0 + lx, yy, z0 + lz, pillar);
                for (int lx = 9; lx <= 16; lx += 7) for (int lz = 6; lz <= 18; lz += 6) b.set(x0 + lx, y + STOREY, z0 + lz, lamp);
            }
            // the elevator up the middle of the bays (a pad on every deck)
            BlockState pad = CityBuilder.mod("elevator");
            if (pad != null) b.set(x0 + 12, y + 1, z0 + 12, pad);
        }
        // lamps on the roof deck
        int roof = g + decks * STOREY;
        for (int[] c : new int[][]{{2, 2}, {23, 2}, {2, 23}, {23, 23}, {12, 23}}) {
            for (int yy = roof + 1; yy <= roof + 4; yy++) b.set(x0 + c[0], yy, z0 + c[1], mc("polished_blackstone_wall"));
            b.set(x0 + c[0], roof + 5, z0 + c[1], lamp);
        }
        // a big blue P on the front (south), over the way in
        for (int x = x0 + 8; x <= x0 + 17; x++) for (int y = g + 5; y <= g + 15 && y < roof; y++) b.set(x, y, z0 + SIZE - 1, mc("blue_concrete"));
        Districts.sign(b, "P", x0 + 12, Math.min(g + 13, roof - 1), z0 + SIZE, Direction.SOUTH, 2, mc("white_concrete"));
        // a stripe of arrows into the way in
        for (int lz = SIZE - 1; lz < SIZE + 1; lz++) for (int lx = 19; lx <= 24; lx++) b.set(x0 + lx, g, z0 + lz, lx == 21 || lx == 22 ? mc("white_concrete") : mc("black_concrete"));
    }

    /** Cars parked in the bays (some empty). Returns how many. */
    static int parkCars(ServerLevel level, int x0, int z0, int g, int decks, Random r) {
        int n = 0;
        for (int k = 0; k <= decks; k++) {
            for (int lz = 5; lz <= 18; lz += 3) {
                for (int side = 0; side < 2; side++) {
                    if (r.nextInt(10) < 4) continue;
                    var type = switch (r.nextInt(6)) {
                        case 0 -> com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR;
                        case 1 -> com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN;
                        case 2 -> com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR;
                        default -> com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR;
                    };
                    CarEntity car = new CarEntity(type, level);
                    double x = x0 + (side == 0 ? 10.5 : 15.5), z = z0 + lz + 0.5;
                    car.snapTo(x, g + k * STOREY + 1, z, side == 0 ? 90 : -90, 0);
                    car.setColor(DyeColor.values()[r.nextInt(DyeColor.values().length)]);
                    if (level.addFreshEntity(car)) n++;
                }
            }
        }
        return n;
    }

    /** Where to start to drive up: on the ground floor, at the bottom of the first ramp, facing it. */
    public static BlockPos rampFoot(int x0, int z0, int g) {
        return new BlockPos(x0 + 21, g + 1, z0 + 22);
    }
}
