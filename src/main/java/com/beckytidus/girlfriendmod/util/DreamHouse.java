package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem;
import com.beckytidus.girlfriendmod.item.RoomKitItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * "/girlfriend dreamhouse": one big furnished house with every piece of furniture in the mod put where it belongs,
 * so you can see how it all works together. Nine rooms in a 3 x 3 grid under a glass roof (daylight inside, and you
 * can look in from above), a yard out the back with the pool, hot spring, patio and farm, and a front lawn. Anything
 * that has no spot yet goes on the "everything else" row on the front lawn, so nothing is ever left out.
 *
 * <pre>
 *            north (front door)
 *   kitchen   | living   | game room
 *   bedroom   | billiards| bathroom
 *   garage    | her room | master bedroom
 *            south (sliding door to the yard)
 * </pre>
 */
public final class DreamHouse {
    private DreamHouse() {
    }

    /** House size: 3 rooms of 11 x 11 inside, walls between. */
    public static final int ROOM = 11, SIZE = 3 * (ROOM + 1), H = 5;
    public static final int KITCHEN = 0, LIVING = 1, GAMES = 2, BEDROOM = 3, BILLIARDS = 4, BATH = 5, GARAGE = 6, HER_ROOM = 7, MASTER = 8;
    public static final String[] ROOM_NAMES = {"kitchen", "living room", "game room", "bedroom", "billiards & casino", "bathroom", "garage", "her room", "master bedroom"};

    /** Where the last house was built (north-west corner, floor level), for tests and screenshots. */
    public static BlockPos lastOrigin;
    public static int lastPlaced, lastTotal;
    public static List<String> lastMissing = List.of();

    private enum On { FLOOR, TOP, WALL, CEILING }

    private static final class Ctx {
        final ServerLevel level;
        final ServerPlayer player;
        final BlockPos o;
        final Set<Block> used = new LinkedHashSet<>();

        Ctx(ServerLevel level, ServerPlayer player, BlockPos o) {
            this.level = level;
            this.player = player;
            this.o = o;
        }

        /** A room's inside north-west corner at floor level. */
        BlockPos room(int r) {
            return o.offset(1 + (r % 3) * (ROOM + 1), 0, 1 + (r / 3) * (ROOM + 1));
        }

        BlockPos at(int r, int lx, int lz, int up) {
            return room(r).offset(lx, up, lz);
        }

        /** Puts one piece with its front facing {@code front}. */
        void put(int r, int lx, int lz, int up, String id, Direction front, On on) {
            place(at(r, lx, lz, up), id, front, on);
        }

        void put(int r, int lx, int lz, String id, Direction front) {
            put(r, lx, lz, 0, id, front, On.FLOOR);
        }

        void place(BlockPos pos, String id, Direction front, On on) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id.contains(":") ? id : GirlfriendMod.MOD_ID + ":" + id));
            if (block == Blocks.AIR) {
                GirlfriendMod.LOGGER.warn("[dream house] no block {}", id);
                return;
            }
            if (!level.getBlockState(pos).canBeReplaced()) return;
            used.add(block);
            // like a player would: click the floor / the thing under it / the wall behind it / the ceiling
            if (block.asItem() instanceof BlockItem item) {
                BlockPos click;
                Direction face;
                switch (on) {
                    case WALL -> { click = pos.relative(front.getOpposite()); face = front; }
                    case CEILING -> { click = pos.above(); face = Direction.DOWN; }
                    default -> { click = pos.below(); face = Direction.UP; }
                }
                Direction look = front.getOpposite();
                player.snapTo(pos.getX() + 0.5, pos.getY() + 40, pos.getZ() + 0.5, look.toYRot(), 0);
                player.setYRot(look.toYRot());
                player.setYHeadRot(look.toYRot());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                Vec3 hitAt = Vec3.atCenterOf(click).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
                try {
                    item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hitAt, face, click, false)));
                } catch (RuntimeException e) {
                    GirlfriendMod.LOGGER.warn("[dream house] {} didn't place like a player: {}", id, e.toString());
                }
                if (level.getBlockState(pos).is(block)) return;
            }
            level.setBlock(pos, withFacing(block.defaultBlockState(), front.getOpposite()), 3);
        }

        void kit(String room, BlockPos origin, Direction forward) {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, room + "_kit"));
            if (!(item instanceof RoomKitItem rk)) {
                GirlfriendMod.LOGGER.warn("[dream house] no {} kit", room);
                return;
            }
            int n = rk.place(level, origin, forward);
            for (RoomKitItem.Piece p : rk.pieces()) used.add(BuiltInRegistries.BLOCK.getValue(Identifier.parse(p.id())));
            GirlfriendMod.LOGGER.info("[dream house] {} kit: {} of {} pieces", room, n, rk.pieces().size());
        }

        void set(BlockPos p, BlockState s) {
            level.setBlock(p, s, 2);
        }
    }

    /** A vanilla block by name (some coloured blocks have no field of their own in 26.3). */
    private static Block mc(String name) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
        return b == Blocks.AIR ? Blocks.STONE_BRICKS : b;
    }

    @SuppressWarnings("unchecked")
    private static BlockState withFacing(BlockState state, Direction d) {
        Property<?> prop = state.getBlock().getStateDefinition().getProperty("facing");
        if (prop instanceof EnumProperty<?> ep && ep.getValueClass() == Direction.class && ep.getPossibleValues().contains(d)) {
            return state.setValue((EnumProperty<Direction>) ep, d);
        }
        return state;
    }

    /**
     * Places pieces of furniture the way a player would (so beds, couches and wall pieces come out whole and facing
     * right), then puts the player back where they were. Each entry: {x, y, z, facing ordinal (2-5), on (0 floor, 1 top, 2 wall)} and an id.
     */
    public static int placeLikePlayer(ServerLevel level, ServerPlayer player, List<int[]> spots, List<String> ids) {
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        float pyaw = player.getYRot();
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND).copy();
        Ctx c = new Ctx(level, player, BlockPos.ZERO);
        for (int i = 0; i < spots.size(); i++) {
            int[] sp = spots.get(i);
            On on = sp[4] == 1 ? On.TOP : sp[4] == 2 ? On.WALL : On.FLOOR;
            c.place(new BlockPos(sp[0], sp[1], sp[2]), ids.get(i), Direction.from3DDataValue(sp[3]), on);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.snapTo(px, py, pz, pyaw, 0);
        return c.used.size();
    }

    /** Builds the house with its north-west corner at {@code o} (o = floor level). Returns where to stand (inside the front door). */
    public static BlockPos build(ServerLevel level, ServerPlayer player, BlockPos o) {
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        float pyaw = player.getYRot();
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND).copy();
        Ctx c = new Ctx(level, player, o);
        shell(c);
        furnish(c);
        yard(c);
        leftovers(c);
        TestWorld.kitChests(level, c.at(LIVING, 1, 1, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.snapTo(px, py, pz, pyaw, 0);
        lastOrigin = o;
        GirlfriendMod.LOGGER.info("[dream house] built at {}: {} of {} furniture blocks placed{}", o, lastPlaced, lastTotal,
            lastMissing.isEmpty() ? "" : ", missing " + lastMissing);
        return c.at(LIVING, 5, 1, 0);
    }

    /** Builds it around you, moves her in and puts you inside the front door. */
    public static void buildAndMoveIn(ServerLevel level, ServerPlayer player) {
        BlockPos o = player.blockPosition().offset(-SIZE / 2, 0, 8);
        BlockPos stand = build(level, player, o);
        player.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        player.setYRot(0);
        GirlFriendEntity gf = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(256), g -> player.getUUID().equals(g.getOwnerUUID()))) gf = g;
        if (gf == null) gf = GirlFriendSummonerItem.summon(level, player);
        if (gf != null) {
            BlockPos her = new Ctx(level, player, o).at(LIVING, 5, 3, 0);
            if (gf.isPassenger()) gf.stopRiding();
            gf.teleportTo(her.getX() + 0.5, her.getY(), her.getZ() + 0.5);
        }
    }

    // ------------------------------------------------------------------ walls, floors, roof

    private static void shell(Ctx c) {
        BlockPos o = c.o;
        // clear the plot: house, front lawn and back yard
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-6, -5, -16), o.offset(SIZE + 6, H + 6, SIZE + 26))) {
            int y = p.getY() - o.getY();
            c.set(p, y < -1 ? Blocks.DIRT.defaultBlockState() : y == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        Block[] floors = {Blocks.SMOOTH_QUARTZ, Blocks.OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.BIRCH_PLANKS, mc("green_wool"),
            mc("white_concrete"), Blocks.SMOOTH_STONE, mc("pink_wool"), Blocks.SPRUCE_PLANKS};
        for (int x = 0; x <= SIZE; x++) {
            for (int z = 0; z <= SIZE; z++) {
                int r = Math.min(x / (ROOM + 1), 2) + 3 * Math.min(z / (ROOM + 1), 2);
                c.set(o.offset(x, -1, z), floors[r].defaultBlockState());
                boolean outer = x == 0 || z == 0 || x == SIZE || z == SIZE;
                boolean inner = x % (ROOM + 1) == 0 || z % (ROOM + 1) == 0;
                if (outer || inner) {
                    for (int y = 0; y < H; y++) {
                        boolean along = (z == 0 || z == SIZE) ? x % (ROOM + 1) != 0 : z % (ROOM + 1) != 0; // not where an inside wall meets it
                        boolean window = outer && y >= 1 && y <= 2 && along && (x + z) % 3 != 0;
                        c.set(o.offset(x, y, z), window ? Blocks.GLASS.defaultBlockState() : mc("white_terracotta").defaultBlockState());
                    }
                }
                // glass roof with four lights over each room
                c.set(o.offset(x, H, z), ((x % (ROOM + 1) == 3 || x % (ROOM + 1) == 9) && (z % (ROOM + 1) == 3 || z % (ROOM + 1) == 9)) ? Blocks.GLOWSTONE.defaultBlockState()
                    : (outer || inner) ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.GLASS.defaultBlockState());
            }
        }
        // doorways between rooms, 3 wide and 3 tall (not between the garage and her room)
        for (int r = 0; r < 9; r++) {
            int cx = r % 3, cz = r / 3;
            BlockPos in = c.room(r);
            if (cx < 2 && r != GARAGE) for (int dz = 4; dz <= 6; dz++) for (int y = 0; y < 3; y++) c.set(in.offset(ROOM, y, dz), Blocks.AIR.defaultBlockState());
            if (cz < 2) for (int dx = 4; dx <= 6; dx++) for (int y = 0; y < 3; y++) c.set(in.offset(dx, y, ROOM), Blocks.AIR.defaultBlockState());
        }
        // front door into the living room, the garage door, and a path
        for (int dx = 4; dx <= 6; dx++) for (int y = 0; y < 3; y++) c.set(c.at(LIVING, dx, -1, y), Blocks.AIR.defaultBlockState());
        for (int dz = 3; dz <= 7; dz++) for (int y = 0; y < 3; y++) c.set(c.at(GARAGE, -1, dz, y), Blocks.AIR.defaultBlockState());
        for (int z = -14; z < 0; z++) for (int dx = 4; dx <= 6; dx++) c.set(c.at(LIVING, dx, z - 1, -1), Blocks.GRAVEL.defaultBlockState());
        for (int x = -6; x < 0; x++) for (int dz = 3; dz <= 7; dz++) c.set(c.at(GARAGE, x, dz, -1), Blocks.SMOOTH_STONE.defaultBlockState());
    }

    // ------------------------------------------------------------------ the rooms

    private static void furnish(Ctx c) {
        Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST;

        // kitchen: the kit along the north wall, a dining table in the south half, counters on the west wall
        c.kit("kitchen", c.at(KITCHEN, 5, 7, 0), N);
        c.put(KITCHEN, 5, 9, "dinner_table", N);
        c.put(KITCHEN, 4, 9, "dining_chair", E);
        c.put(KITCHEN, 6, 9, "dining_chair", W);
        c.put(KITCHEN, 5, 10, "dining_chair", N);
        c.put(KITCHEN, 5, 9, 1, "plate", N, On.TOP);
        c.put(KITCHEN, 0, 2, "kitchen_counter", E);
        c.put(KITCHEN, 0, 3, "kitchen_counter", E);
        c.put(KITCHEN, 0, 2, 1, "microwave", E, On.TOP);
        c.put(KITCHEN, 0, 8, "cabinet", E);
        c.put(KITCHEN, 0, 9, 2, "wall_shelf", E, On.WALL);
        c.put(KITCHEN, 10, 9, "piggy_bank", W);

        // living room: the kit facing the TV, a fireplace, piano, tree and things on the walls
        c.kit("living_room", c.at(LIVING, 5, 3, 0), S);
        c.put(LIVING, 10, 9, "fireplace", W);
        c.put(LIVING, 0, 9, "piano", E);
        c.put(LIVING, 0, 1, "christmas_tree", E);
        c.put(LIVING, 9, 1, "rocking_chair", S);
        c.put(LIVING, 5, 6, 4, "ceiling_fan", S, On.CEILING);
        c.put(LIVING, 1, 0, 2, "wall_art", S, On.WALL);
        c.put(LIVING, 9, 0, 2, "wall_clock", S, On.WALL);
        c.put(LIVING, 8, 0, 1, "curtains", S, On.WALL);
        c.put(LIVING, 2, 0, 3, "fairy_lights", S, On.WALL);
        c.put(LIVING, 3, 0, 1, "light_switch", S, On.WALL);
        c.put(LIVING, 7, 0, 2, "photo_frame", S, On.WALL);

        // game room: a gaming setup, arcade cabinets, a jukebox and karaoke
        c.put(GAMES, 1, 0, "gaming_desk", S);
        c.put(GAMES, 1, 0, 1, "gaming_monitor", S, On.TOP);
        c.put(GAMES, 2, 0, "gaming_pc", S);
        c.put(GAMES, 1, 1, "gaming_chair", N);
        c.put(GAMES, 6, 0, "arcade_cabinet", S);
        c.put(GAMES, 7, 0, "arcade_cabinet", S);
        c.put(GAMES, 4, 2, "game_table", S);
        c.put(GAMES, 8, 4, "gaming_table", W);
        c.put(GAMES, 3, 8, "beanbag", N);
        c.put(GAMES, 6, 8, "beanbag", N);
        c.put(GAMES, 5, 10, 2, "wall_tv", N, On.WALL);
        c.put(GAMES, 9, 8, "karaoke_mic", W);
        c.put(GAMES, 10, 1, "love_jukebox", W);
        c.put(GAMES, 10, 8, "amplifier", W);
        c.put(GAMES, 10, 9, "subwoofer", W);
        c.put(GAMES, 10, 10, "speaker", W);

        // bedroom: the kit, closets, a mirror and her keepsakes
        c.kit("bedroom", c.at(BEDROOM, 5, 10, 0), N);
        c.put(BEDROOM, 0, 1, "closet", E);
        c.put(BEDROOM, 0, 2, "closet", E);
        c.put(BEDROOM, 10, 1, "mirror", W);
        c.put(BEDROOM, 0, 4, 2, "calendar", E, On.WALL);
        c.put(BEDROOM, 10, 9, "love_letter_drawer", W);
        c.put(BEDROOM, 0, 9, "cat_tree", E);
        c.put(BEDROOM, 1, 0, 2, "curtains", S, On.WALL);

        // billiards & casino: a full pool table, blackjack, roulette and slots
        c.put(BILLIARDS, 2, 2, "pool_table", N);
        c.put(BILLIARDS, 8, 8, "blackjack_table", S);
        c.put(BILLIARDS, 8, 2, "roulette_table", W);
        c.put(BILLIARDS, 10, 1, "slot_machine", W);
        c.put(BILLIARDS, 10, 9, "slot_machine", W);
        c.put(BILLIARDS, 10, 10, "slot_machine", W);

        // bathroom
        c.put(BATH, 10, 1, "toilet", W);
        c.put(BATH, 10, 3, "bathroom_sink", W);
        c.put(BATH, 10, 8, "mirror", W);
        c.put(BATH, 0, 1, "shower", E);
        c.put(BATH, 0, 9, "bathtub", E);
        c.put(BATH, 1, 10, "towel_rack", N);
        c.put(BATH, 7, 9, "hot_tub", N);
        c.put(BATH, 0, 3, 2, "wall_shelf", E, On.WALL);

        // garage: the kit along the east wall, room for a car, a big door on the west
        c.kit("garage", c.at(GARAGE, 4, 5, 0), E);

        // her room: hobbies and collections
        c.put(HER_ROOM, 1, 1, "easel", E);
        c.put(HER_ROOM, 0, 8, "sewing_table", E);
        c.put(HER_ROOM, 9, 0, "photo_booth", S);
        c.put(HER_ROOM, 1, 0, 2, "photo_frame", S, On.WALL);
        c.put(HER_ROOM, 9, 9, "telescope", N);
        c.put(HER_ROOM, 0, 5, "crystal_display", E);
        c.put(HER_ROOM, 0, 5, 2, "love_sign", E, On.WALL);
        c.put(HER_ROOM, 2, 9, "present", N);
        c.put(HER_ROOM, 0, 2, "figurine_shelf", E);
        c.put(HER_ROOM, 7, 9, "beanbag", N);

        // master bedroom: a double bed against the south wall
        c.put(MASTER, 4, 9, "double_bed", N); // head against the south wall
        c.put(MASTER, 5, 9, "double_bed", N);
        c.put(MASTER, 3, 10, "nightstand", N);
        c.put(MASTER, 6, 10, "nightstand", N);
        c.put(MASTER, 3, 10, 1, "lava_lamp", N, On.TOP);
        c.put(MASTER, 10, 1, "closet", W);
        c.put(MASTER, 10, 2, "closet", W);
        c.put(MASTER, 10, 8, "vanity", W);
        c.put(MASTER, 1, 1, "dresser", E);
        c.put(MASTER, 9, 9, "rocking_chair", N);
        c.put(MASTER, 4, 10, 3, "fairy_lights", N, On.WALL);
        c.put(MASTER, 0, 3, 1, "light_switch", E, On.WALL);

        // a light panel in every room (the switches by the doors turn them on and off)
        for (int r = 0; r < 9; r++) c.put(r, 5, 5, H - 1, "light_panel", S, On.CEILING);
        // a sunroof over the living room
        c.set(c.at(LIVING, 5, 7, H), Blocks.AIR.defaultBlockState());
        c.place(c.at(LIVING, 5, 7, H), "sunroof", Direction.SOUTH, On.FLOOR);
    }

    // ------------------------------------------------------------------ outside

    private static void yard(Ctx c) {
        BlockPos o = c.o;
        Direction N = Direction.NORTH, S = Direction.SOUTH, E = Direction.EAST, W = Direction.WEST;
        // the sliding glass door out of her room to the back yard
        BlockPos door = c.at(HER_ROOM, 5, ROOM, 0);
        for (int dx = -1; dx <= 2; dx++) for (int y = 0; y < 3; y++) c.set(door.offset(dx, y, 0), Blocks.AIR.defaultBlockState());
        c.place(door, "sliding_glass_door", S, On.FLOOR);
        for (int dx = -1; dx <= 2; dx++) for (int y = 0; y < 3; y++) {
            BlockPos p = door.offset(dx, y, 0);
            if (c.level.getBlockState(p).isAir() && !(dx == 0 || dx == 1) ) c.set(p, mc("white_terracotta").defaultBlockState());
        }
        int yz = SIZE + 1; // first row of the yard
        // a patio right outside the door
        for (int x = 12; x <= 24; x++) for (int z = yz; z < yz + 5; z++) c.set(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
        c.place(o.offset(14, 0, yz + 2), "patio_set", N, On.FLOOR);
        c.place(o.offset(22, 0, yz + 1), "bbq_grill", N, On.FLOOR);
        c.place(o.offset(22, 0, yz + 3), "fire_pit", N, On.FLOOR);
        c.place(o.offset(25, 0, yz + 1), "porch_swing", N, On.FLOOR);
        // the swimming pool, 3 deep, with loungers
        BlockPos pool = o.offset(18, -1, yz + 11);
        for (BlockPos p : BlockPos.betweenClosed(pool.offset(-5, -4, -4), pool.offset(5, 0, 4))) {
            boolean rim = Math.abs(p.getX() - pool.getX()) == 5 || Math.abs(p.getZ() - pool.getZ()) == 4 || p.getY() == pool.getY() - 4;
            c.set(p, rim ? Blocks.QUARTZ_BLOCK.defaultBlockState() : Blocks.WATER.defaultBlockState());
        }
        for (int i = 0; i < 3; i++) c.place(o.offset(15 + i * 3, 0, yz + 6), "pool_lounger", S, On.FLOOR);
        // the hot spring, with its stone at the bottom
        BlockPos spring = o.offset(5, -1, yz + 10);
        for (BlockPos p : BlockPos.betweenClosed(spring.offset(-3, -3, -3), spring.offset(3, 0, 3))) {
            boolean rim = Math.abs(p.getX() - spring.getX()) == 3 || Math.abs(p.getZ() - spring.getZ()) == 3 || p.getY() == spring.getY() - 3;
            c.set(p, rim ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
        }
        c.place(spring.offset(0, -2, 0), "hot_spring_stone", N, On.FLOOR);
        // a lawn corner: picnic blanket, hammock, garden arch, wedding arch
        c.place(o.offset(30, 0, yz + 8), "picnic_blanket", N, On.FLOOR);
        c.place(o.offset(32, 0, yz + 13), "hammock", W, On.FLOOR);
        c.place(o.offset(18, 0, yz + 18), "garden_arch", N, On.FLOOR);
        c.place(o.offset(30, 0, yz + 18), "wedding_arch", N, On.FLOOR);
        c.place(o.offset(6, 0, yz + 2), "grow_light", N, On.FLOOR);
        // a ripe farm by the grow light
        BlockPos farm = o.offset(6, -1, yz + 18);
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        for (int x = -3; x <= 3; x++) for (int z = -2; z <= 2; z++) {
            BlockPos p = farm.offset(x, 0, z);
            if (x == 0 && z == 0) { c.set(p, Blocks.WATER.defaultBlockState()); continue; }
            c.set(p, Blocks.FARMLAND.defaultBlockState());
            Block crop = crops[Math.floorMod(x + 3, crops.length)];
            BlockState st = crop.defaultBlockState();
            if (crop instanceof CropBlock cb) st = cb.getStateForAge(cb.getMaxAge());
            c.set(p.above(), st);
        }
        // the front: mailbox by the path, a heart post with a love lock, carved initials
        BlockPos front = c.at(LIVING, 5, -1, 0);
        c.place(front.offset(3, 0, -6), "mailbox", N, On.FLOOR);
        c.place(front.offset(-6, 0, -4), "heart_post", N, On.FLOOR);
        c.place(front.offset(-6, 1, -4), "love_lock", N, On.TOP);
        c.place(front.offset(-4, 0, -4), "carved_initials", N, On.FLOOR);
        c.place(front.offset(4, 0, -2), "porch_swing", N, On.FLOOR);
        c.place(front.offset(-3, 0, -2), "potted_plant", N, On.FLOOR);
        c.place(front.offset(3, 0, -2), "big_plant", N, On.FLOOR);
    }

    /** Every mod block that has an item but no spot yet goes in a row on the front lawn, so nothing is ever left out. */
    private static void leftovers(Ctx c) {
        List<String> rest = new ArrayList<>();
        List<Block> all = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(GirlfriendMod.MOD_ID) || !(block.asItem() instanceof BlockItem)) continue;
            all.add(block);
            if (!c.used.contains(block)) rest.add(id.getPath());
        }
        int i = 0;
        for (String id : rest) {
            c.place(c.o.offset(2 + (i % 16) * 2, 0, -12 + (i / 16) * 2), id, Direction.NORTH, On.FLOOR);
            i++;
        }
        // count what is really standing somewhere in the plot
        Set<Block> seen = new java.util.HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(c.o.offset(-6, -4, -16), c.o.offset(SIZE + 6, H + 2, SIZE + 26))) seen.add(c.level.getBlockState(p).getBlock());
        List<String> missing = new ArrayList<>();
        for (Block b : all) if (!seen.contains(b)) missing.add(BuiltInRegistries.BLOCK.getKey(b).getPath());
        lastTotal = all.size();
        lastPlaced = all.size() - missing.size();
        lastMissing = missing;
        if (!rest.isEmpty()) GirlfriendMod.LOGGER.info("[dream house] on the 'everything else' row: {}", rest);
    }
}
