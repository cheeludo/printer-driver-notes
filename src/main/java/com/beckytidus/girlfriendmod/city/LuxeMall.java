package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.shop.Shop;
import com.beckytidus.girlfriendmod.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * The Luxe: a three-storey luxury mall (48 shop fronts round a glass-roofed atrium with a fountain, escalators, a
 * food court and a cinema up top) and, next door, Prestige Motors: a glass showroom and a lot full of cars. Every
 * boutique has a counter with a bell: ring it to shop (for you, or for her).
 *
 * <p>From the corner (x east, z south): the boulevard along z 8; the mall from x 20 to 239, z 24 to 131 (shops 27 wide
 * along the north and south walls, the galleria between); the dealership from x 250; the car park south of the mall.
 */
public final class LuxeMall {
    public static final int W = 300, D = 230;
    static final int MX0 = 20, MX1 = 239, MZ0 = 24, MZ1 = 131, STOREY = 8, UNIT = 27, DEPTH = 20;
    static final int AX0 = 50, AX1 = 209, AZ0 = 55, AZ1 = 100; // the atrium (open through all three floors)
    public static BlockPos lastOrigin;
    public static int lastGround, parked;

    private LuxeMall() {
    }

    private static BlockState mc(String n) {
        return Districts.state(n);
    }

    /** One shop unit: floor 0..2, north (0) or south (1) row, slot 0..7, what it is. */
    public record Unit(int floor, int side, int slot, String store) {
        int x0() {
            return MX0 + 1 + slot * UNIT;
        }

        int x1() {
            return x0() + UNIT - 2;
        }

        int z0() {
            return side == 0 ? MZ0 + 1 : MZ1 - DEPTH;
        }

        int z1() {
            return side == 0 ? MZ0 + DEPTH : MZ1 - 1;
        }

        /** The front (the galleria side). */
        int front() {
            return side == 0 ? z1() : z0();
        }

        /** The back wall's inside face, where the counter goes. */
        int back() {
            return side == 0 ? z0() + 3 : z1() - 3;
        }
    }

    /** Every unit: the boutiques (store ids), the entrances ("entrance"), the food court ("food") and the cinema ("cinema"). */
    public static List<Unit> units() {
        List<Unit> out = new ArrayList<>();
        String[] retail = {"jewelry", "fashion", "shoes", "accessories", "flowers", "sweets", "phones"};
        int k = 0;
        for (int f = 0; f < 3; f++) for (int side = 0; side < 2; side++) for (int s = 0; s < 8; s++) {
            String what;
            if (f == 0 && side == 0 && s == 4) what = "entrance";
            else if (f == 0 && side == 1 && s == 3) what = "entrance";
            else if (f == 2 && side == 1 && s <= 3) what = "food";
            else if (f == 2 && side == 1) what = "cinema";
            else what = retail[k++ % retail.length];
            out.add(new Unit(f, side, s, what));
        }
        return out;
    }

    /** The shop counters, for {@link ShopServer} (absolute boxes, one per boutique). */
    public static List<ShopServer.Counter> counters(BlockPos o) {
        List<ShopServer.Counter> out = new ArrayList<>();
        for (Unit u : units()) {
            if (Shop.store(u.store) == null) continue;
            int y = o.getY() + u.floor * STOREY;
            out.add(new ShopServer.Counter(u.store, new BlockPos(o.getX() + u.x0(), y, o.getZ() + Math.min(u.z0(), u.z1())),
                new BlockPos(o.getX() + u.x1(), y + STOREY - 1, o.getZ() + Math.max(u.z0(), u.z1()))));
        }
        // the dealership's sales desk
        out.add(new ShopServer.Counter("cars", new BlockPos(o.getX() + 250, o.getY(), o.getZ() + 24), new BlockPos(o.getX() + 296, o.getY() + 10, o.getZ() + 66)));
        return out;
    }

    public static void build(ServerLevel level, ServerPlayer p, BlockPos origin, Consumer<Integer> progress, Runnable done) {
        int x0 = origin.getX(), z0 = origin.getZ();
        int g = Districts.ground(level, origin, W, D);
        lastOrigin = new BlockPos(x0, g, z0);
        lastGround = g;
        List<Consumer<BuildQueue.Builder>> steps = new ArrayList<>();
        Districts.flatten(steps, level, x0, z0, W, D, g, 50, mc("smooth_stone"));
        steps.add(b -> outside(b, x0, z0, g));
        steps.add(b -> shell(b, x0, z0, g));
        for (int f = 0; f < 3; f++) {
            int ff = f;
            steps.add(b -> {
                for (Unit u : units()) if (u.floor == ff) unit(b, x0, z0, g, u);
            });
        }
        steps.add(b -> atrium(b, x0, z0, g));
        steps.add(b -> dealership(b, x0, z0, g));
        BuildQueue.Job job = BuildQueue.submit(level, steps, progress, null);
        job.done = () -> {
            parked = cars(level, x0, z0, g);
            ShopServer.forgetAll();
            BlockPos spawn = new BlockPos(x0 + MX0 + 4 * UNIT + 14, g + 1, z0 + 15);
            Districts.save(level, "mall", spawn, 0f, lastOrigin);
            if (done != null) done.run();
        };
    }

    // ---------------------------------------------------------------- outside

    private static void outside(BuildQueue.Builder b, int x0, int z0, int g) {
        Roads.Style st = new Roads.Style();
        st.rails = false;
        st.lampEvery = 12;
        st.edge = mc("smooth_quartz");
        Roads.lay(b, Roads.line(x0, z0 + 8, x0 + W - 1, z0 + 8, d -> g), 12, st);
        // the forecourt: pale stone, planters with palms of birch, a walk up to the grand entrance
        for (int x = x0 + MX0; x <= x0 + MX1; x++) for (int z = z0 + 15; z < z0 + MZ0; z++)
            b.set(x, g, z, (x + z) % 2 == 0 ? mc("smooth_quartz") : mc("polished_diorite"));
        for (int x = x0 + MX0 + 6; x <= x0 + MX1 - 6; x += 18) planter(b, x, g, z0 + 19);
        // the car park, south of the mall: lines, lamps, little islands of grass
        for (int x = x0 + MX0; x <= x0 + MX1; x++) for (int z = z0 + MZ1 + 8; z <= z0 + D - 8; z++) {
            int lx = x - x0 - MX0, lz = z - z0 - MZ1 - 8;
            boolean line = lx % 4 == 0 && lz % 22 != 10 && lz % 22 != 11 && lz % 22 != 12 && lz % 22 != 9;
            b.set(x, g, z, line ? mc("white_concrete") : mc("gray_concrete"));
        }
        for (int x = x0 + MX0 + 10; x <= x0 + MX1 - 10; x += 30) for (int z = z0 + MZ1 + 18; z <= z0 + D - 12; z += 22) {
            for (int y = g + 1; y <= g + 6; y++) b.set(x, y, z, mc("black_concrete"));
            b.set(x, g + 7, z, mc("sea_lantern"));
        }
        // a lane from the boulevard down the west side to the car park
        for (int x = x0 + 4; x <= x0 + 15; x++) for (int z = z0 + 14; z <= z0 + D - 8; z++) b.set(x, g, z, (x == x0 + 9 || x == x0 + 10) && z % 6 < 3 ? mc("yellow_concrete") : mc("black_concrete"));
    }

    private static void planter(BuildQueue.Builder b, int x, int g, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(x + dx, g + 1, z + dz, mc("smooth_quartz"));
        b.set(x, g + 1, z, mc("grass_block"));
        for (int y = g + 2; y <= g + 6; y++) b.set(x, y, z, mc("stripped_birch_log"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if (Math.abs(dx) + Math.abs(dz) <= 3 && (dx != 0 || dz != 0)) b.set(x + dx, g + 6 + (Math.abs(dx) + Math.abs(dz) >= 3 ? -1 : 0), z + dz, CityBuilder.leaves("jungle_leaves"));
        b.set(x, g + 7, z, CityBuilder.leaves("jungle_leaves"));
    }

    // ---------------------------------------------------------------- the building

    private static void shell(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + MX0, bx = x0 + MX1, az = z0 + MZ0, bz = z0 + MZ1, top = g + 3 * STOREY;
        // floors (with the atrium cut out above the ground) and the roof
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
            boolean atrium = x >= x0 + AX0 && x <= x0 + AX1 && z >= z0 + AZ0 && z <= z0 + AZ1;
            b.set(x, g, z, ((x + z) & 1) == 0 ? mc("polished_diorite") : mc("smooth_quartz"));
            for (int f = 1; f < 3; f++) b.set(x, g + f * STOREY, z, atrium ? CityBuilder.AIR : ((x / 3 + z / 3) & 1) == 0 ? mc("polished_diorite") : mc("smooth_quartz"));
            b.set(x, top, z, atrium ? mc("glass") : mc("quartz_block"));
            for (int f = 1; f < 3; f++) if (!atrium) b.set(x, g + f * STOREY - 1, z, (x % 6 == 0 && z % 6 == 0) ? mc("sea_lantern") : mc("smooth_quartz"));
            if (!atrium && x % 6 == 0 && z % 6 == 0) b.set(x, top - 1, z, mc("sea_lantern"));
        }
        // the outside walls: cream stone, tall windows on the upper floors, a gold band under the roof
        for (int y = g + 1; y < top; y++) {
            int ly = (y - g) % STOREY;
            for (int x = ax; x <= bx; x++) for (int z : new int[]{az, bz}) {
                boolean win = y > g + STOREY && ly >= 2 && ly <= 6 && (x - ax) % 9 >= 2 && (x - ax) % 9 <= 6;
                b.set(x, y, z, win ? mc("light_blue_stained_glass") : ly == 0 ? mc("chiseled_quartz_block") : mc("quartz_bricks"));
            }
            for (int z = az; z <= bz; z++) for (int x : new int[]{ax, bx}) {
                boolean win = y > g + STOREY && ly >= 2 && ly <= 6 && (z - az) % 9 >= 2 && (z - az) % 9 <= 6;
                b.set(x, y, z, win ? mc("light_blue_stained_glass") : ly == 0 ? mc("chiseled_quartz_block") : mc("quartz_bricks"));
            }
        }
        for (int x = ax - 1; x <= bx + 1; x++) {
            b.set(x, top, az - 1, mc("gold_block"));
            b.set(x, top, bz + 1, mc("gold_block"));
            b.set(x, top + 1, az - 1, mc("quartz_slab[type=bottom]"));
            b.set(x, top + 1, bz + 1, mc("quartz_slab[type=bottom]"));
        }
        for (int z = az - 1; z <= bz + 1; z++) {
            b.set(ax - 1, top, z, mc("gold_block"));
            b.set(bx + 1, top, z, mc("gold_block"));
        }
        // the galleria ends: big glass doors east and west
        int mz = z0 + (AZ0 + AZ1) / 2;
        for (int z = mz - 4; z <= mz + 4; z++) for (int y = g + 1; y <= g + 6; y++) {
            b.set(ax, y, z, y <= g + 4 ? CityBuilder.AIR : mc("glass"));
            b.set(bx, y, z, y <= g + 4 ? CityBuilder.AIR : mc("glass"));
        }
        // the name, high on the front, and on the back
        int cx = x0 + MX0 + 4 * UNIT + 13;
        for (int x = cx - 18; x <= cx + 18; x++) for (int y = top + 1; y <= top + 9; y++) {
            b.set(x, y, az, mc("quartz_block"));
            b.set(x, y, bz, mc("quartz_block"));
        }
        Districts.sign(b, "THE LUXE", cx, top + 8, az - 1, Direction.NORTH, 1, mc("gold_block"));
        Districts.sign(b, "THE LUXE", cx, top + 8, bz + 1, Direction.SOUTH, 1, mc("gold_block"));
        // a canopy over the grand entrance
        for (int x = cx - 8; x <= cx + 8; x++) for (int z = az - 6; z < az; z++) b.set(x, g + 6, z, mc("glass"));
        for (int x = cx - 8; x <= cx + 8; x++) b.set(x, g + 6, az - 7, mc("gold_block"));
        for (int y = g + 1; y <= g + 5; y++) for (int x : new int[]{cx - 8, cx + 8}) b.set(x, y, az - 6, mc("quartz_pillar"));
    }

    /** Colours and the short name over the door for each kind of unit. */
    private static String[] look(String store) {
        return switch (store) {
            case "jewelry" -> new String[]{"GEMS", "yellow", "gold_block", "black_concrete"};
            case "fashion" -> new String[]{"VELVET", "magenta", "purple_wool", "white_concrete"};
            case "shoes" -> new String[]{"SOLE", "light_blue", "light_blue_terracotta", "white_concrete"};
            case "accessories" -> new String[]{"GLOSS", "purple", "amethyst_block", "white_concrete"};
            case "flowers" -> new String[]{"PETAL", "lime", "moss_block", "white_concrete"};
            case "sweets" -> new String[]{"SUGAR", "pink", "pink_terracotta", "white_concrete"};
            case "phones" -> new String[]{"PIXEL", "cyan", "cyan_terracotta", "black_concrete"};
            case "food" -> new String[]{"FOOD", "orange", "orange_terracotta", "white_concrete"};
            case "cinema" -> new String[]{"CINEMA", "red", "red_wool", "black_concrete"};
            default -> new String[]{"", "white", "smooth_quartz", "white_concrete"};
        };
    }

    private static void unit(BuildQueue.Builder b, int x0, int z0, int g, Unit u) {
        int base = g + u.floor * STOREY, ax = x0 + u.x0(), bx = x0 + u.x1(), front = z0 + u.front(), back = z0 + u.back();
        int za = z0 + Math.min(u.z0(), u.z1()), zb = z0 + Math.max(u.z0(), u.z1());
        int dir = u.side == 0 ? 1 : -1; // from the back toward the front
        String[] lk = look(u.store);
        int cx = x0 + (u.x0() + u.x1()) / 2;
        // walls between units
        for (int y = base + 1; y < base + STOREY - 1; y++) for (int z = za; z <= zb; z++) {
            b.set(ax - 1, y, z, mc("quartz_bricks"));
            b.set(bx + 1, y, z, mc("quartz_bricks"));
        }
        if (u.store.equals("entrance")) {
            // a tall passage straight through, lined with gold
            for (int z = za; z <= zb; z++) for (int x = ax; x <= bx; x++) {
                b.set(x, base, z, (x == ax || x == bx) ? mc("gold_block") : (z & 1) == 0 ? mc("white_glazed_terracotta") : mc("smooth_quartz"));
                for (int y = base + 1; y < base + STOREY - 1; y++) b.set(x, y, z, CityBuilder.AIR);
            }
            int outer = u.side == 0 ? z0 + MZ0 : z0 + MZ1;
            for (int x = ax + 2; x <= bx - 2; x++) for (int y = base + 1; y <= base + 5; y++) b.set(x, y, outer, CityBuilder.AIR);
            for (int x = ax + 2; x <= bx - 2; x++) b.set(x, base + 6, outer, mc("glass"));
            return;
        }
        // the floor of the shop
        for (int x = ax; x <= bx; x++) for (int z = za; z <= zb; z++)
            b.set(x, base, z, u.store.equals("cinema") ? mc("red_wool")
                : u.store.equals("jewelry") ? (((x + z) & 1) == 0 ? mc("black_concrete") : mc("white_concrete"))
                : u.store.equals("phones") ? mc("light_gray_concrete") : mc("smooth_quartz"));
        // lights: lamps in the ceiling, and (hidden) light at head height, so every shop is bright, day or night
        if (!u.store.equals("cinema")) {
            for (int x = ax + 2; x <= bx - 1; x += 4) for (int z = za + 2; z <= zb - 1; z += 4) b.set(x, base + STOREY - 1, z, mc("pearlescent_froglight"));
            // (above the displays and rails, away from the back wall's shelves)
            for (int x = ax + 1; x <= bx - 1; x += 3) for (int z = za + 3; z <= zb - 3; z += 3) b.set(x, base + 5, z, mc("light[level=15]"));
        }
        // the shopfront: glass with a door, a band with the name above
        for (int x = ax; x <= bx; x++) {
            for (int y = base + 1; y <= base + 2; y++) b.set(x, y, front, Math.abs(x - cx) <= 2 ? CityBuilder.AIR : mc("glass"));
            for (int y = base + 3; y <= base + STOREY - 1; y++) b.set(x, y, front, mc(lk[3]));
        }
        Districts.sign(b, lk[0], cx, base + STOREY - 1, front + dir, u.side == 0 ? Direction.SOUTH : Direction.NORTH, 1, mc(lk[1] + "_concrete"));
        // the back wall, in the shop's colour
        int wall = u.side == 0 ? za : zb;
        for (int x = ax; x <= bx; x++) for (int y = base + 1; y < base + STOREY - 1; y++) b.set(x, y, wall, mc(lk[2]));
        switch (u.store) {
            case "food" -> {
                // tables and stools, a long counter of cakes and drinks
                for (int x = ax + 3; x <= bx - 3; x += 5) for (int z = za + 6; z <= zb - 4; z += 5) {
                    b.set(x, base + 1, z, mc("oak_fence"));
                    b.set(x, base + 2, z, mc("white_carpet"));
                    for (int[] s : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(x + s[0], base + 1, z + s[1], mc("quartz_slab[type=bottom]"));
                }
                for (int x = ax + 1; x <= bx - 1; x++) {
                    b.set(x, base + 1, back, mc("orange_terracotta"));
                    if (x % 3 == 0) b.set(x, base + 2, back, mc("cake"));
                    else if (x % 3 == 1) b.set(x, base + 2, back, mc("flower_pot"));
                }
                return;
            }
            case "cinema" -> {
                // a dark room: the screen on the back wall, rows of seats rising toward the front
                for (int x = ax + 1; x <= bx - 1; x++) for (int y = base + 2; y <= base + 6; y++) b.set(x, y, wall, mc("white_concrete"));
                for (int row = 0; row < 4; row++) {
                    int z = back + dir * (5 + row * 3);
                    for (int x = ax + 2; x <= bx - 2; x++) {
                        if (x == cx) continue;
                        b.set(x, base + 1 + row / 2, z, mc("red_wool"));
                        b.set(x, base + 2 + row / 2, z, mc("red_carpet"));
                        b.set(x, base + 2 + row / 2, z - dir, mc("red_wool"));
                    }
                }
                return;
            }
            default -> {
            }
        }
        // the counter with its bell, at the back
        for (int x = cx - 4; x <= cx + 4; x++) b.set(x, base + 1, back, mc("polished_blackstone_bricks"));
        for (int x = cx - 4; x <= cx + 4; x++) b.set(x, base + 2, back, x == cx ? mc("bell[attachment=floor,facing=" + (u.side == 0 ? "south" : "north") + "]") : mc("smooth_quartz_slab[type=bottom]"));
        // the displays
        Random r = new Random(ax * 7L + base);
        switch (u.store) {
            case "jewelry" -> {
                for (int x = ax + 2; x <= bx - 2; x += 4) for (int z : new int[]{back + dir * 6, back + dir * 11}) {
                    b.set(x, base + 1, z, mc("polished_blackstone"));
                    b.set(x, base + 2, z, mc(r.nextInt(3) == 0 ? "diamond_block" : r.nextInt(2) == 0 ? "gold_block" : "emerald_block"));
                    b.set(x, base + 3, z, mc("glass"));
                }
                b.set(ax + 1, base + 5, wall + dir, mc("lantern[hanging=true]"));
            }
            case "fashion" -> {
                String[] col = {"pink", "white", "black", "red", "light_blue", "purple", "yellow"};
                for (int z = back + dir * 6; z != front - dir * 2; z += dir * 4) {
                    for (int x = ax + 2; x <= bx - 2; x++) {
                        b.set(x, base + 4, z, mc("iron_chain[axis=x]"));
                        if ((x & 1) == 0) {
                            String c = col[r.nextInt(col.length)];
                            b.set(x, base + 3, z, mc(c + "_wool"));
                            b.set(x, base + 2, z, mc(c + "_carpet"));
                        }
                    }
                    for (int y = base + 1; y <= base + 4; y++) {
                        b.set(ax + 1, y, z, mc("gold_block"));
                        b.set(bx - 1, y, z, mc("gold_block"));
                    }
                }
                // mirrors by the back
                for (int y = base + 1; y <= base + 4; y++) b.set(ax + 1, y, back, mc("glass"));
            }
            case "shoes" -> {
                for (int lvl = 0; lvl < 4; lvl++) for (int x = ax + 1; x <= bx - 1; x++) {
                    b.set(x, base + 1 + lvl, wall + dir, mc("spruce_slab[type=bottom]"));
                }
                for (int x = ax + 3; x <= bx - 3; x += 6) for (int z : new int[]{back + dir * 7, back + dir * 12}) {
                    b.set(x, base + 1, z, mc("white_wool"));
                    b.set(x + 1, base + 1, z, mc("white_wool"));
                    b.set(x, base + 2, z, mc(r.nextBoolean() ? "black_carpet" : "red_carpet"));
                }
            }
            case "accessories" -> {
                for (int x = ax + 2; x <= bx - 2; x += 3) for (int z : new int[]{back + dir * 6, back + dir * 10, back + dir * 14}) {
                    b.set(x, base + 1, z, mc("quartz_pillar"));
                    b.set(x, base + 2, z, mc(r.nextBoolean() ? "brown_wool" : r.nextBoolean() ? "black_wool" : "pink_wool"));
                }
            }
            case "flowers" -> {
                String[] fl = {"potted_poppy", "potted_pink_tulip", "potted_blue_orchid", "potted_allium", "potted_cornflower", "potted_oxeye_daisy", "potted_lily_of_the_valley", "potted_red_tulip"};
                for (int x = ax + 1; x <= bx - 1; x++) for (int z : new int[]{back + dir * 5, back + dir * 9, back + dir * 13}) {
                    if ((x & 1) == 1) continue;
                    b.set(x, base + 1, z, mc("spruce_planks"));
                    b.set(x, base + 2, z, mc(fl[r.nextInt(fl.length)]));
                }
                for (int x = ax + 1; x <= bx - 1; x++) b.set(x, base + 5, wall + dir, CityBuilder.leaves("azalea_leaves"));
            }
            case "sweets" -> {
                for (int x = ax + 2; x <= bx - 2; x += 2) for (int z : new int[]{back + dir * 6, back + dir * 10}) {
                    b.set(x, base + 1, z, mc("white_terracotta"));
                    b.set(x, base + 2, z, mc(r.nextInt(3) == 0 ? "cake" : r.nextBoolean() ? "pink_candle_cake" : "glass"));
                }
                for (int x = ax + 1; x <= bx - 1; x++) b.set(x, base + 5, wall + dir, mc((x & 1) == 0 ? "pink_wool" : "white_wool"));
            }
            case "phones" -> {
                // a long table of phones (lit screens) and big screens on the walls
                for (int x = ax + 3; x <= bx - 3; x++) for (int z : new int[]{back + dir * 7, back + dir * 12}) {
                    b.set(x, base + 1, z, mc("white_concrete"));
                    b.set(x, base + 2, z, (x & 1) == 0 ? mc("black_carpet") : mc("light_gray_carpet"));
                }
                for (int x = ax + 2; x <= bx - 2; x++) for (int y = base + 3; y <= base + 5; y++) b.set(x, y, wall + dir, (x + y) % 5 == 0 ? mc("sea_lantern") : mc("black_stained_glass"));
            }
            default -> {
            }
        }
    }

    private static void atrium(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + AX0, bx = x0 + AX1, az = z0 + AZ0, bz = z0 + AZ1;
        // glass rails round the hole on the upper floors
        for (int f = 1; f < 3; f++) {
            int y = g + f * STOREY + 1;
            for (int x = ax - 1; x <= bx + 1; x++) {
                b.set(x, y, az - 1, mc("glass_pane[east=true,west=true]"));
                b.set(x, y, bz + 1, mc("glass_pane[east=true,west=true]"));
                b.set(x, y - 1, az - 1, mc("gold_block"));
                b.set(x, y - 1, bz + 1, mc("gold_block"));
            }
            for (int z = az - 1; z <= bz + 1; z++) {
                b.set(ax - 1, y, z, mc("glass_pane[north=true,south=true]"));
                b.set(bx + 1, y, z, mc("glass_pane[north=true,south=true]"));
                b.set(ax - 1, y - 1, z, mc("gold_block"));
                b.set(bx + 1, y - 1, z, mc("gold_block"));
            }
        }
        // the fountain in the middle: a big round basin, a pillar, water spilling down
        int fx = x0 + (AX0 + AX1) / 2, fz = z0 + (AZ0 + AZ1) / 2;
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 9.4) continue;
            b.set(fx + dx, g, fz + dz, mc("light_blue_concrete"));
            b.set(fx + dx, g + 1, fz + dz, r > 8.4 ? mc("smooth_quartz") : mc("water"));
        }
        for (int y = g + 1; y <= g + 7; y++) b.set(fx, y, fz, mc("quartz_pillar"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) + Math.abs(dz) <= 3) b.set(fx + dx, g + 7, fz + dz, mc("smooth_quartz_slab[type=bottom]"));
        b.set(fx, g + 8, fz, mc("water"));
        // palms in planters round the atrium floor
        for (int[] c : new int[][]{{-40, -12}, {40, -12}, {-40, 12}, {40, 12}, {-70, 0}, {70, 0}}) planter(b, fx + c[0], g, fz + c[1]);
        // benches
        for (int x = ax + 4; x <= bx - 4; x += 12) for (int z : new int[]{az + 2, bz - 2}) {
            b.set(x, g + 1, z, mc("spruce_stairs[facing=" + (z == az + 2 ? "north" : "south") + "]"));
            b.set(x + 1, g + 1, z, mc("spruce_stairs[facing=" + (z == az + 2 ? "north" : "south") + "]"));
        }
        // escalators: two from the atrium floor up to the first-floor balconies, two in the galleria up to the second floor
        escalatorZ(b, fx - 30, az + 7, g, -1);
        escalatorZ(b, fx + 30, bz - 7, g, 1);
        escalatorX(b, ax + 10, z0 + MZ0 + DEPTH + 4, g + STOREY, 1);
        escalatorX(b, bx - 10, z0 + MZ1 - DEPTH - 5, g + STOREY, -1);
    }

    /** Eight steps (2 wide) climbing toward -z (dir -1) or +z, from the floor at {@code from} to the next one, ending on its edge. */
    private static void escalatorZ(BuildQueue.Builder b, int x, int z, int from, int dir) {
        String face = dir > 0 ? "south" : "north";
        for (int s = 0; s < STOREY; s++) for (int dx = 0; dx < 2; dx++) {
            int zz = z + dir * s;
            for (int y = from + 1; y <= from + s; y++) b.set(x + dx, y, zz, mc("smooth_quartz"));
            b.set(x + dx, from + 1 + s, zz, mc("quartz_stairs[facing=" + face + "]"));
            for (int y = from + 2 + s; y <= from + s + 4; y++) b.set(x + dx, y, zz, CityBuilder.AIR);
        }
        for (int s = 0; s < STOREY; s++) {
            b.set(x - 1, from + 2 + s, z + dir * s, mc("glass_pane[north=true,south=true]"));
            b.set(x + 2, from + 2 + s, z + dir * s, mc("glass_pane[north=true,south=true]"));
        }
        // step off onto the floor above (through its rail)
        for (int dx = 0; dx < 2; dx++) {
            int zz = z + dir * STOREY;
            b.set(x + dx, from + STOREY, zz, mc("smooth_quartz"));
            for (int y = from + STOREY + 1; y <= from + STOREY + 3; y++) b.set(x + dx, y, zz, CityBuilder.AIR);
        }
    }

    /** Eight steps (2 wide) climbing toward +x (dir 1) or -x across the floor at {@code from}, through a hole in the one above. */
    private static void escalatorX(BuildQueue.Builder b, int x, int z, int from, int dir) {
        String face = dir > 0 ? "east" : "west";
        for (int s = 0; s < STOREY; s++) for (int dz = 0; dz < 2; dz++) {
            int xx = x + dir * s;
            for (int y = from + 1; y <= from + s; y++) b.set(xx, y, z + dz, mc("smooth_quartz"));
            b.set(xx, from + 1 + s, z + dz, mc("quartz_stairs[facing=" + face + "]"));
            for (int y = from + 2 + s; y <= Math.max(from + s + 4, from + STOREY + 2); y++) if (y != from + 1 + s) b.set(xx, y, z + dz, CityBuilder.AIR);
        }
        for (int s = -1; s <= STOREY; s++) {
            b.set(x + dir * s, from + 2 + Math.max(0, s), z - 1, mc("glass_pane[east=true,west=true]"));
            b.set(x + dir * s, from + 2 + Math.max(0, s), z + 2, mc("glass_pane[east=true,west=true]"));
            // and a rail round the hole upstairs
            b.set(x + dir * s, from + STOREY + 1, z - 1, mc("glass_pane[east=true,west=true]"));
            b.set(x + dir * s, from + STOREY + 1, z + 2, mc("glass_pane[east=true,west=true]"));
        }
        for (int dz = 0; dz < 2; dz++) b.set(x - dir, from + STOREY + 1, z + dz, mc("glass_pane[north=true,south=true]"));
    }

    // ---------------------------------------------------------------- Prestige Motors

    private static void dealership(BuildQueue.Builder b, int x0, int z0, int g) {
        int ax = x0 + 250, bx = x0 + 296, az = z0 + 24, bz = z0 + 66, h = 11;
        // the showroom: a glass box on black steel, polished floor, a turntable podium, the sales desk
        for (int x = ax; x <= bx; x++) for (int z = az; z <= bz; z++) {
            b.set(x, g, z, ((x + z) & 1) == 0 ? mc("polished_blackstone") : mc("polished_deepslate"));
            b.set(x, g + h, z, (x - ax) % 6 == 3 && (z - az) % 6 == 3 ? mc("sea_lantern") : mc("black_concrete"));
        }
        for (int y = g + 1; y < g + h; y++) {
            for (int x = ax; x <= bx; x++) for (int z : new int[]{az, bz}) b.set(x, y, z, (x - ax) % 8 == 0 ? mc("black_concrete") : mc("glass"));
            for (int z = az; z <= bz; z++) for (int x : new int[]{ax, bx}) b.set(x, y, z, (z - az) % 8 == 0 ? mc("black_concrete") : mc("glass"));
        }
        for (int x = ax + 2; x <= bx - 2; x += 3) for (int z = az + 2; z <= bz - 2; z += 3) b.set(x, g + 4, z, mc("light[level=15]"));
        // big doors to the lot (south) and the boulevard (north)
        for (int x = ax + 18; x <= ax + 28; x++) for (int y = g + 1; y <= g + 4; y++) {
            b.set(x, y, bz, CityBuilder.AIR);
            b.set(x, y, az, CityBuilder.AIR);
        }
        // the podium
        int px = ax + 23, pz = az + 21;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (Math.hypot(dx, dz) <= 4.4) b.set(px + dx, g, pz + dz, mc("smooth_quartz"));
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (Math.abs(Math.hypot(dx, dz) - 4.6) < 0.5) b.set(px + dx, g, pz + dz, mc("gold_block"));
        // the desk with its bell
        for (int x = bx - 10; x <= bx - 3; x++) b.set(x, g + 1, az + 4, mc("white_concrete"));
        b.set(bx - 6, g + 2, az + 4, mc("bell[attachment=floor,facing=south]"));
        for (int x = bx - 10; x <= bx - 3; x += 7) b.set(x, g + 2, az + 4, mc("lantern"));
        // the name on the roof
        for (int x = ax + 3; x <= bx - 3; x++) for (int y = g + h + 1; y <= g + h + 7; y++) b.set(x, y, az + 1, mc("black_concrete"));
        Districts.sign(b, "PRESTIGE", x0 + 273, g + h + 6, az, Direction.NORTH, 1, mc("white_concrete"));
        // the lot: rows of bays, flags on poles, a little office for test drives
        for (int x = ax - 2; x <= bx + 2; x++) for (int z = bz + 2; z <= z0 + D - 8; z++) {
            int lx = x - ax, lz = z - bz - 2;
            b.set(x, g, z, lx % 5 == 0 && lz % 24 < 9 && lz % 24 > 0 || lx % 5 == 0 && lz % 24 > 12 && lz % 24 < 22 ? mc("white_concrete") : mc("gray_concrete"));
        }
        String[] flags = {"red", "white", "blue", "yellow", "black"};
        for (int z = bz + 6; z <= z0 + D - 10; z += 12) for (int x : new int[]{ax - 4, bx + 3}) {
            for (int y = g + 1; y <= g + 7; y++) b.set(x, y, z, mc("iron_bars"));
            b.set(x, g + 8, z, mc(flags[Math.floorMod(z / 12, flags.length)] + "_wool"));
            b.set(x, g + 7, z + 1, mc(flags[Math.floorMod(z / 12 + 1, flags.length)] + "_wool"));
        }
    }

    // ---------------------------------------------------------------- cars

    /** Cars on display (showroom and lot) and in the car park. */
    private static int cars(ServerLevel level, int x0, int z0, int g) {
        int n = 0;
        Random r = new Random(x0 * 17L + z0);
        DyeColor[] col = {DyeColor.RED, DyeColor.BLACK, DyeColor.WHITE, DyeColor.BLUE, DyeColor.PINK, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.PURPLE, DyeColor.ORANGE, DyeColor.LIGHT_BLUE, DyeColor.GRAY};
        List<EntityType<CarEntity>> kinds = List.of(EntityRegistry.SPORTS_CAR, EntityRegistry.MUSCLE_CAR, EntityRegistry.CAR, EntityRegistry.VAN, EntityRegistry.GT_CAR);
        int ax = x0 + 250, bz = z0 + 66;
        // the showroom: the star of the show on the podium, five more round it
        n += put(level, EntityRegistry.GT_CAR, ax + 23.5, g + 1, z0 + 24 + 21.5, 135, DyeColor.ORANGE) ? 1 : 0; // (the race car, in papaya)
        double[][] show = {{8, 10, 150}, {38, 10, 210}, {8, 32, 30}, {38, 32, 330}, {23, 36, 0}};
        for (int i = 0; i < show.length; i++)
            n += put(level, kinds.get(i % kinds.size()), ax + show[i][0] + 0.5, g + 1, z0 + 24 + show[i][1] + 0.5, (float) show[i][2], col[Math.floorMod(i * 3 + 1, col.length)]) ? 1 : 0;
        // the lot: rows of every model in every colour, nose out
        for (int row = 0; row < 6; row++) for (int k = 0; k < 9; k++) {
            int lz = bz + 2 + (row / 2) * 24 + (row % 2 == 0 ? 4 : 17);
            if (lz > z0 + D - 10) continue;
            float yaw = row % 2 == 0 ? 0 : 180;
            n += put(level, kinds.get((row + k) % kinds.size()), ax + k * 5 + 2.5, g + 1, lz + 0.5, yaw, col[Math.floorMod(row * 9 + k, col.length)]) ? 1 : 0;
        }
        // shoppers' cars in the car park
        for (int k = 0; k < 24; k++) {
            if (r.nextInt(3) == 0) continue;
            int bay = k % 12, row = k / 12;
            n += put(level, kinds.get(r.nextInt(kinds.size())), x0 + MX0 + 2 + bay * 16 + 0.5, g + 1, z0 + MZ1 + 8 + 4 + row * 22 + 0.5, row == 0 ? 180 : 0, col[r.nextInt(col.length)]) ? 1 : 0;
        }
        return n;
    }

    private static boolean put(ServerLevel level, EntityType<CarEntity> type, double x, double y, double z, float yaw, DyeColor c) {
        CarEntity car = new CarEntity(type, level);
        car.snapTo(x, y, z, yaw, 0);
        car.setColor(c);
        return level.addFreshEntity(car);
    }
}
