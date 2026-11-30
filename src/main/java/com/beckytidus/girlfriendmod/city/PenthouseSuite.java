package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The penthouse: a glass suite built across the whole top of the tallest tower. Double-height living room with a giant
 * screen, an L-shaped couch, a pool table and a bar; an open kitchen; the bedroom with a walk-in closet and a wall safe
 * full of casino chips and emeralds; and a terrace with an infinity pool, a hot tub and loungers. The elevator comes up
 * into the middle of it, and there's a helipad on the roof.
 *
 * <p>Local coordinates: lx and lz run 0..23 across the lot (x east, z south), the floor slab is at F.
 */
public final class PenthouseSuite {
    /** The suite's north-west corner on the floor slab, for furnishing it and finding the safe. */
    public static BlockPos lastOrigin;
    public static BlockPos lastSafe;
    public static java.util.UUID lastHeli;
    static final int S = 24;

    private PenthouseSuite() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    /** Clears the tower's crown and builds the suite on top. (x0, z0) is the lot corner, F the roof the suite stands on. */
    static void build(BuildQueue.Builder b, int lotX, int lotZ, int F) {
        int ox = lotX + 1, oz = lotZ + 1;
        lastOrigin = new BlockPos(ox, F, oz);
        BlockState air = CityBuilder.AIR, glass = mc("glass"), frame = mc("black_concrete"), white = mc("white_concrete"),
            quartz = mc("smooth_quartz"), dark = mc("polished_blackstone"), wood = mc("dark_oak_planks"), light = mc("sea_lantern"),
            deck = mc("stripped_birch_wood"), pink = mc("pink_concrete"), neon = mc("pearlescent_froglight");
        // clear the crown (spire or helipad) and anything above
        for (int lx = -1; lx <= S; lx++) for (int lz = -1; lz <= S; lz++) for (int y = F; y <= F + 40; y++) b.set(ox + lx, y, oz + lz, air);
        // the floor slab over the whole lot (it hangs out past the tower: very dramatic)
        for (int lx = 0; lx < S; lx++) {
            for (int lz = 0; lz < S; lz++) {
                boolean rim = lx == 0 || lz == 0 || lx == S - 1 || lz == S - 1;
                BlockState st = rim ? dark : lz >= 16 ? deck : lx <= 8 ? wood : quartz;
                b.set(ox + lx, F, oz + lz, st);
                b.set(ox + lx, F - 1, oz + lz, rim ? frame : white); // the underside
            }
        }
        // the glass box: lx 1..22, lz 1..15, six blocks tall inside, black frames every four blocks
        for (int lx = 1; lx <= 22; lx++) {
            for (int lz = 1; lz <= 15; lz++) {
                boolean wall = lx == 1 || lx == 22 || lz == 1 || lz == 15;
                for (int y = F + 1; y <= F + 6; y++) {
                    if (!wall) continue;
                    boolean post = (lx == 1 || lx == 22) && lz % 4 == 1 || (lz == 1 || lz == 15) && lx % 4 == 1;
                    b.set(ox + lx, y, oz + lz, post || y == F + 6 ? frame : glass);
                }
                // the ceiling, with lights in a grid
                b.set(ox + lx, F + 7, oz + lz, !wall && lx % 4 == 3 && lz % 4 == 3 ? light : white);
            }
        }
        // a pink neon line all the way round the roof edge, glowing corners
        for (int lx = 1; lx <= 22; lx++) for (int lz : new int[]{1, 15}) b.set(ox + lx, F + 8, oz + lz, pink);
        for (int lz = 1; lz <= 15; lz++) for (int lx : new int[]{1, 22}) b.set(ox + lx, F + 8, oz + lz, pink);
        for (int[] c : new int[][]{{1, 1}, {22, 1}, {1, 15}, {22, 15}}) b.set(ox + c[0], F + 8, oz + c[1], neon);
        // the feature wall (north, middle): black, a giant screen, glazed art either side
        for (int lx = 8; lx <= 15; lx++) for (int y = F + 1; y <= F + 6; y++) b.set(ox + lx, y, oz + 1, frame);
        Ads.board(b, "billboard", ox + 12, F + 2, oz + 2, Direction.SOUTH, 3);
        String[] art = {"magenta_glazed_terracotta", "pink_glazed_terracotta", "light_blue_glazed_terracotta", "purple_glazed_terracotta"};
        for (int y = 0; y < 3; y++) {
            b.set(ox + 7, F + 2 + y, oz + 2, mc(art[Math.floorMod(y, 4)]));
            b.set(ox + 16, F + 2 + y, oz + 2, mc(art[Math.floorMod(y + 2, 4)]));
        }
        // the wall safe in the bedroom wall, set into a black panel
        for (int lx = 3; lx <= 5; lx++) for (int y = F + 1; y <= F + 4; y++) b.set(ox + lx, y, oz + 1, frame);
        BlockState safe = CityBuilder.facing(CityBuilder.mod("wall_safe"), Direction.NORTH);
        if (safe != null) {
            b.set(ox + 4, F + 2, oz + 1, safe);
            lastSafe = new BlockPos(ox + 4, F + 2, oz + 1);
        }
        // the bedroom: a glass partition with a gap to walk through
        for (int lz = 9; lz <= 14; lz++) if (lz != 11 && lz != 12) for (int y = F + 1; y <= F + 3; y++) b.set(ox + 9, y, oz + lz, mc("glass"));
        // the walk-in closet: a dark wood nook in the south-west corner
        for (int lx = 2; lx <= 5; lx++) for (int y = F + 1; y <= F + 3; y++) b.set(ox + lx, y, oz + 10, lx == 4 ? air : mc("dark_oak_planks"));
        // doors out to the terrace (the middle of the south wall slides open)
        for (int lx = 10; lx <= 13; lx++) for (int y = F + 1; y <= F + 3; y++) b.set(ox + lx, y, oz + 15, air);
        // the terrace: glass railing, the infinity pool, the hot tub's glow, a parasol
        for (int lx = 0; lx < S; lx++) b.set(ox + lx, F + 1, oz + S - 1, mc("glass_pane"));
        for (int lz = 16; lz < S; lz++) {
            b.set(ox, F + 1, oz + lz, mc("glass_pane"));
            b.set(ox + S - 1, F + 1, oz + lz, mc("glass_pane"));
        }
        for (int lx = 2; lx <= 13; lx++) {
            for (int lz = 18; lz <= 21; lz++) {
                b.set(ox + lx, F - 1, oz + lz, mc("light_blue_concrete"));
                b.set(ox + lx, F, oz + lz, mc("water"));
                b.set(ox + lx, F - 2, oz + lz, frame);
            }
            b.set(ox + lx, F, oz + 22, mc("light_blue_stained_glass")); // the infinity edge
            b.set(ox + lx, F - 1, oz + 22, mc("light_blue_stained_glass"));
        }
        for (int lz = 18; lz <= 21; lz++) {
            b.set(ox + 1, F - 1, oz + lz, frame);
            b.set(ox + 14, F - 1, oz + lz, frame);
        }
        for (int k = 3; k <= 12; k += 3) b.set(ox + k, F - 1, oz + 20, mc("sea_lantern")); // pool lights
        // a parasol and a little planter wall
        for (int y = 1; y <= 3; y++) b.set(ox + 20, F + y, oz + 21, mc("birch_fence"));
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) b.set(ox + 20 + dx, F + 4, oz + 21 + dz, mc("pink_wool"));
        for (int lx = 16; lx <= 21; lx++) {
            b.set(ox + lx, F + 1, oz + 16, mc("moss_block"));
            b.set(ox + lx, F + 2, oz + 16, lx % 2 == 0 ? mc("flowering_azalea") : mc("azalea"));
        }
        // the elevator comes up into the living room
        BlockState pad = CityBuilder.mod("elevator");
        if (pad != null) b.set(lotX + 9, F, lotZ + 9, pad);
        // the roof: a helipad
        int hx = ox + 11, hz = oz + 8;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
            if (dx * dx + dz * dz <= 25) b.set(hx + dx, F + 8, hz + dz, dx * dx + dz * dz >= 20 ? mc("yellow_concrete") : mc("gray_concrete"));
        for (int dz = -2; dz <= 2; dz++) {
            b.set(hx - 2, F + 8, hz + dz, white);
            b.set(hx + 2, F + 8, hz + dz, white);
        }
        b.set(hx - 1, F + 8, hz, white);
        b.set(hx, F + 8, hz, white);
        b.set(hx + 1, F + 8, hz, white);
        for (int[] c : new int[][]{{-5, 0}, {5, 0}, {0, -5}, {0, 5}}) b.set(hx + c[0], F + 9, hz + c[1], mc("ochre_froglight"));
    }

    /** Where you arrive (in the living room, behind the couch). */
    public static BlockPos spawn() {
        return lastOrigin == null ? null : lastOrigin.offset(12, 1, 8);
    }

    /** Puts the furniture in (like a player placing each piece) and fills the safe. Returns how many kinds went in. */
    public static int furnish(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        BlockPos o = lastOrigin;
        if (o == null) return 0;
        List<int[]> spots = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        int N = Direction.NORTH.get3DDataValue(), Sd = Direction.SOUTH.get3DDataValue(), E = Direction.EAST.get3DDataValue(), W = Direction.WEST.get3DDataValue();
        java.util.function.BiConsumer<int[], String> add = (a, id) -> {
            int up = a.length > 3 ? a[3] : 0;
            spots.add(new int[]{o.getX() + a[0], o.getY() + 1 + up, o.getZ() + a[1], a[2], up});
            ids.add(id);
        };
        // living room: an L-shaped couch facing the big screen, a coffee table on a rug, armchairs, lamps, plants
        for (int lx = 10; lx <= 14; lx++) add.accept(new int[]{lx, 7, N}, "couch");
        add.accept(new int[]{15, 6, W}, "couch");
        add.accept(new int[]{15, 5, W}, "couch");
        add.accept(new int[]{12, 5, N}, "rug");
        add.accept(new int[]{12, 4, N}, "coffee_table");
        add.accept(new int[]{9, 5, E}, "armchair");
        add.accept(new int[]{9, 7, Sd}, "floor_lamp");
        add.accept(new int[]{16, 7, Sd}, "big_plant");
        add.accept(new int[]{8, 2, Sd}, "big_plant");
        add.accept(new int[]{12, 3, N}, "tv_console");
        // the games corner and the piano
        add.accept(new int[]{12, 11, N}, "pool_table");
        add.accept(new int[]{16, 14, N}, "arcade_cabinet");
        add.accept(new int[]{17, 14, N}, "arcade_cabinet");
        add.accept(new int[]{14, 14, N}, "piano");
        add.accept(new int[]{10, 14, N}, "love_jukebox");
        // kitchen: counters along the east glass, an island, fridge and stove
        add.accept(new int[]{21, 2, W}, "fridge");
        for (int lz = 3; lz <= 6; lz++) add.accept(new int[]{21, lz, W}, "modern_counter");
        add.accept(new int[]{21, 7, W}, "stove");
        add.accept(new int[]{21, 4, W, 1}, "coffee_maker");
        add.accept(new int[]{18, 4, W}, "kitchen_island");
        add.accept(new int[]{18, 5, W}, "kitchen_island");
        add.accept(new int[]{17, 4, E}, "bar_stool");
        add.accept(new int[]{17, 5, E}, "bar_stool");
        // the bar: counters with stools, a fruit bowl
        for (int lx = 17; lx <= 20; lx++) add.accept(new int[]{lx, 10, Sd}, "kitchen_counter");
        for (int lx = 17; lx <= 20; lx++) add.accept(new int[]{lx, 11, N}, "bar_stool");
        add.accept(new int[]{18, 10, Sd, 1}, "fruit_bowl");
        // the bedroom: bed, nightstands, vanity and mirror; the closet behind
        add.accept(new int[]{5, 3, Sd}, "double_bed");
        add.accept(new int[]{3, 3, Sd}, "nightstand");
        add.accept(new int[]{7, 3, Sd}, "nightstand");
        add.accept(new int[]{2, 6, E}, "vanity");
        add.accept(new int[]{2, 8, E}, "dresser");
        add.accept(new int[]{3, 13, N}, "dresser");
        add.accept(new int[]{2, 12, E}, "jewelry_box");
        add.accept(new int[]{5, 13, N}, "laundry_hamper");
        add.accept(new int[]{2, 14, E}, "big_plant");
        // finishing touches: a fireplace in the bedroom, art and plants, a telescope at the window
        add.accept(new int[]{8, 5, W}, "fireplace");
        add.accept(new int[]{19, 2, Sd}, "wall_art");
        add.accept(new int[]{20, 13, N}, "big_plant");
        add.accept(new int[]{21, 14, N}, "telescope");
        add.accept(new int[]{11, 9, N}, "side_table");
        // the terrace: loungers by the pool, the hot tub, a fire pit
        for (int lx = 3; lx <= 11; lx += 2) add.accept(new int[]{lx, 17, Sd}, "pool_lounger");
        add.accept(new int[]{17, 19, N}, "hot_tub");
        add.accept(new int[]{21, 18, W}, "fire_pit");
        add.accept(new int[]{15, 21, N}, "patio_set");
        int kinds = com.beckytidus.girlfriendmod.util.DreamHouse.placeLikePlayer(level, player, spots, ids);
        fillSafe(level);
        // and a helicopter on the helipad
        var heli = new com.beckytidus.girlfriendmod.entity.HeliEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.HELI, level);
        heli.snapTo(o.getX() + 11.5, o.getY() + 9, o.getZ() + 8.5, 180f, 0f);
        if (level.addFreshEntity(heli)) lastHeli = heli.getUUID();
        return kinds;
    }

    /** Stacks and stacks of chips and emeralds. */
    public static int fillSafe(ServerLevel level) {
        if (lastSafe == null || !(level.getBlockEntity(lastSafe) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity box)) return 0;
        int n = 0;
        java.util.List<ItemStack> loot = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) loot.add(new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.CASINO_CHIP, 99));
        for (int i = 0; i < 8; i++) loot.add(new ItemStack(Items.EMERALD, 64));
        for (int i = 0; i < 4; i++) loot.add(new ItemStack(Items.EMERALD_BLOCK, 64));
        loot.add(new ItemStack(Items.DIAMOND, 32));
        loot.add(new ItemStack(Items.GOLD_INGOT, 64));
        for (int i = 0; i < loot.size() && i < box.getContainerSize(); i++) {
            box.setItem(i, loot.get(i));
            n++;
        }
        box.setChanged();
        return n;
    }
}
