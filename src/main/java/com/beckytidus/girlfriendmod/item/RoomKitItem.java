package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.List;

/**
 * Furnishes a whole room at once: right-click the floor and the furniture appears in front of you, in a 7 x 6 area
 * (3 blocks to each side, 1 to 6 blocks ahead). Only empty spots on solid floor are used, so nothing gets broken.
 */
public class RoomKitItem extends Item {
    /**
     * One piece: block id, right / up / forward from where you clicked, and its turn: 0 = its front faces you,
     * 2 = faces away from you, 1 = faces your left, 3 = faces your right. bed = a two-block bed whose head points away from you.
     */
    public record Piece(String id, int right, int up, int fwd, int turn, String color, boolean bed) {
        static Piece of(String id, int right, int up, int fwd, int turn) {
            return new Piece(id.contains(":") ? id : "girlfriend-mod:" + id, right, up, fwd, turn, null, false);
        }

        static Piece colored(String id, int right, int up, int fwd, int turn, String color) {
            return new Piece("girlfriend-mod:" + id, right, up, fwd, turn, color, false);
        }

        static Piece bed(String id, int right, int fwd) {
            return new Piece(id, right, 0, fwd, 0, null, true);
        }
    }

    public final String room;
    private final List<Piece> pieces;

    public RoomKitItem(Properties properties, String room, List<Piece> pieces) {
        super(properties);
        this.room = room;
        this.pieces = pieces;
    }

    public List<Piece> pieces() {
        return pieces;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockPos origin = context.getClickedFace() == Direction.UP ? context.getClickedPos().above() : context.getClickedPos().relative(context.getClickedFace());
        int placed = place((ServerLevel) level, origin, player.getDirection());
        if (placed == 0) {
            player.sendSystemMessage(GirlfriendText.info("No room here. Clear a 7 x 6 space in front of you with a flat floor."));
            return InteractionResult.FAIL;
        }
        level.playSound(null, origin, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
        LAST.put(player.getUUID(), new Undo(level.dimension(), List.copyOf(lastPlaced), level.getGameTime(), this, !player.getAbilities().instabuild));
        player.sendSystemMessage(GirlfriendText.info("Your " + room + " is set up: " + placed + " of " + pieces.size() + " pieces"
            + (placed < pieces.size() ? " (some spots were taken or had no floor)." : ". Right-click pieces with dye or planks to restyle them."))
            .append(net.minecraft.network.chat.Component.literal("  [Undo]").withStyle(st -> st.withColor(0xFF7EB6).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/girlfriend undo"))
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(net.minecraft.network.chat.Component.literal("Pick the whole room back up (2 minutes)"))))));
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }

    private static Direction turn(Direction forward, int turn) {
        Direction d = forward;
        for (int i = 0; i < (turn & 3); i++) d = d.getClockWise();
        return d;
    }

    /** The last room each player set down, so "[Undo]" can pick it back up. */
    private record Undo(net.minecraft.resources.ResourceKey<Level> dim, List<BlockPos> blocks, long at, RoomKitItem kit, boolean refund) {
    }

    private static final java.util.Map<java.util.UUID, Undo> LAST = new java.util.HashMap<>();
    /** Every block the last place() put down (bed heads too). */
    private static final List<BlockPos> lastPlaced = new ArrayList<>();

    /** /girlfriend undo: takes the last room kit you set down back up (within 2 minutes) and gives the kit back. Returns pieces removed, or -1. */
    public static int undo(net.minecraft.server.level.ServerPlayer player) {
        Undo u = LAST.get(player.getUUID());
        ServerLevel level = player.level() instanceof ServerLevel sl ? sl : null;
        if (u == null || level == null || !level.dimension().equals(u.dim()) || level.getGameTime() - u.at() > 2400) {
            player.sendSystemMessage(GirlfriendText.info("Nothing to undo (only the last room kit, within 2 minutes)."));
            return -1;
        }
        LAST.remove(player.getUUID());
        int removed = 0;
        for (BlockPos pos : u.blocks()) {
            BlockState st = level.getBlockState(pos);
            if (st.isAir()) continue;
            Identifier id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
            if (!id.getNamespace().equals(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID) && !(st.getBlock() instanceof BedBlock)
                && u.kit().pieces.stream().noneMatch(p -> p.id().equals(id.toString()))) continue; // something you put there since
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            removed++;
        }
        for (BlockPos pos : u.blocks()) level.updateNeighborsAt(pos, Blocks.AIR);
        if (u.refund()) {
            net.minecraft.world.item.ItemStack back = new net.minecraft.world.item.ItemStack(u.kit());
            if (!player.getInventory().add(back)) level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), back));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1f, 1f);
        player.sendSystemMessage(GirlfriendText.info("Picked the " + u.kit().room + " back up (" + removed + " pieces)" + (u.refund() ? ". The kit is back in your inventory." : ".")));
        return removed;
    }

    /** Places every piece that fits; returns how many went down. */
    public int place(ServerLevel level, BlockPos origin, Direction forward) {
        Direction right = forward.getClockWise();
        List<BlockPos> done = new ArrayList<>();
        lastPlaced.clear();
        // floor pieces first so things that stand on them have something under them
        List<Piece> order = new ArrayList<>(pieces);
        order.sort((a, b) -> Integer.compare(a.up(), b.up()));
        for (Piece p : order) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(p.id()));
            if (block == Blocks.AIR) continue;
            BlockPos pos = origin.relative(right, p.right()).relative(forward, p.fwd()).above(p.up());
            if (!level.getBlockState(pos).canBeReplaced()) continue;
            if (p.up() == 0 && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            if (p.bed()) {
                BlockPos head = pos.relative(forward);
                if (!level.getBlockState(head).canBeReplaced() || !level.getBlockState(head.below()).isFaceSturdy(level, head.below(), Direction.UP)) continue;
                BlockState foot = block.defaultBlockState().setValue(BedBlock.FACING, forward).setValue(BedBlock.PART, BedPart.FOOT);
                level.setBlock(pos, foot, 3);
                level.setBlock(head, foot.setValue(BedBlock.PART, BedPart.HEAD), 3);
                done.add(pos);
                lastPlaced.add(pos);
                lastPlaced.add(head);
                continue;
            }
            BlockState state = block.defaultBlockState();
            state = withFacing(state, turn(forward, p.turn()));
            if (p.color() != null) state = withColor(state, p.color());
            level.setBlock(pos, state, 3);
            done.add(pos);
            lastPlaced.add(pos);
        }
        // couches, counters and rugs join up with their neighbours
        for (BlockPos pos : done) {
            BlockState st = level.getBlockState(pos);
            BlockState shaped = Block.updateFromNeighbourShapes(st, level, pos);
            if (shaped != st) level.setBlock(pos, shaped, 3);
        }
        return done.size();
    }

    @SuppressWarnings("unchecked")
    private static BlockState withFacing(BlockState state, Direction d) {
        Property<?> prop = state.getBlock().getStateDefinition().getProperty("facing");
        if (prop instanceof EnumProperty<?> ep && ep.getValueClass() == Direction.class && ep.getPossibleValues().contains(d)) {
            return state.setValue((EnumProperty<Direction>) ep, d);
        }
        return state;
    }

    @SuppressWarnings("unchecked")
    private static BlockState withColor(BlockState state, String color) {
        Property<?> prop = state.getBlock().getStateDefinition().getProperty("color");
        DyeColor dye = DyeColor.byName(color, null);
        if (dye != null && prop instanceof EnumProperty<?> ep && ep.getValueClass() == DyeColor.class) {
            return state.setValue((EnumProperty<DyeColor>) ep, dye);
        }
        return state;
    }

    // ------------------------------------------------------------------ the rooms

    public static List<Piece> livingRoom() {
        List<Piece> l = new ArrayList<>();
        for (int x = -1; x <= 1; x++) l.add(Piece.of("couch", x, 0, 6, 0));
        l.add(Piece.of("side_table", -2, 0, 6, 0));
        l.add(Piece.colored("lava_lamp", -2, 1, 6, 0, "purple"));
        l.add(Piece.of("side_table", 2, 0, 6, 0));
        l.add(Piece.of("potted_plant", 2, 1, 6, 0));
        l.add(Piece.of("floor_lamp", -3, 0, 6, 0));
        l.add(Piece.colored("big_plant", 3, 0, 6, 0, "white"));
        for (int x = -1; x <= 1; x++) l.add(Piece.of("coffee_table", x, 0, 4, 0));
        l.add(Piece.of("fruit_bowl", 0, 1, 4, 0));
        for (int x = -1; x <= 1; x++) l.add(Piece.colored("rug", x, 0, 3, 0, "white"));
        l.add(Piece.colored("armchair", -3, 0, 4, 3, "light_gray"));
        l.add(Piece.colored("armchair", 3, 0, 4, 1, "light_gray"));
        l.add(Piece.of("tv", 0, 0, 1, 2));
        l.add(Piece.of("tv_console", -1, 0, 1, 2));
        l.add(Piece.of("tv_console", 1, 0, 1, 2));
        l.add(Piece.of("speaker", -2, 0, 1, 2));
        l.add(Piece.of("speaker", 2, 0, 1, 2));
        l.add(Piece.of("bookcase", -3, 0, 2, 3));
        l.add(Piece.colored("pillow_pile", 3, 0, 2, 1, "pink"));
        return l;
    }

    public static List<Piece> bedroom() {
        List<Piece> l = new ArrayList<>();
        l.add(Piece.bed("minecraft:pink_bed", 0, 5));
        l.add(Piece.bed("minecraft:pink_bed", 1, 5));
        l.add(Piece.of("nightstand", -1, 0, 6, 0));
        l.add(Piece.colored("lava_lamp", -1, 1, 6, 0, "pink"));
        l.add(Piece.of("nightstand", 2, 0, 6, 0));
        l.add(Piece.colored("plushie", 2, 1, 6, 0, "brown"));
        for (int x = 0; x <= 1; x++) l.add(Piece.colored("rug", x, 0, 3, 0, "pink"));
        l.add(Piece.of("dresser", -3, 0, 4, 3));
        l.add(Piece.colored("jewelry_box", -3, 1, 4, 3, "purple"));
        l.add(Piece.of("laundry_hamper", -3, 0, 6, 3));
        l.add(Piece.colored("pillow_pile", -3, 0, 2, 3, "magenta"));
        l.add(Piece.colored("bunny_plush", -2, 0, 1, 2, "white"));
        l.add(Piece.of("vanity", 3, 0, 5, 1));
        l.add(Piece.of("desk", 3, 0, 2, 1));
        l.add(Piece.colored("desk_chair", 2, 0, 2, 3, "pink"));
        l.add(Piece.of("figurine_shelf", 3, 0, 3, 1));
        l.add(Piece.colored("dollhouse", 3, 0, 1, 1, "pink"));
        l.add(Piece.of("snow_globe", 3, 1, 3, 1));
        return l;
    }

    public static List<Piece> kitchen() {
        List<Piece> l = new ArrayList<>();
        l.add(Piece.of("fridge", -3, 0, 6, 0));
        l.add(Piece.colored("modern_counter", -2, 0, 6, 0, "white"));
        l.add(Piece.colored("dishwasher", -1, 0, 6, 0, "white"));
        l.add(Piece.of("kitchen_sink", 0, 0, 6, 0));
        l.add(Piece.colored("modern_counter", 1, 0, 6, 0, "white"));
        l.add(Piece.of("stove", 2, 0, 6, 0));
        l.add(Piece.colored("modern_counter", 3, 0, 6, 0, "white"));
        l.add(Piece.of("coffee_maker", -2, 1, 6, 0));
        l.add(Piece.colored("stand_mixer", 1, 1, 6, 0, "pink"));
        l.add(Piece.of("knife_block", 3, 1, 6, 0));
        l.add(Piece.of("range_hood", 2, 1, 6, 0));
        l.add(Piece.colored("wall_oven", 3, 0, 4, 1, "white"));
        for (int x = -1; x <= 1; x++) l.add(Piece.colored("kitchen_island", x, 0, 3, 0, "light_blue"));
        l.add(Piece.of("fruit_bowl", 0, 1, 3, 0));
        l.add(Piece.of("toaster", 1, 1, 3, 0));
        l.add(Piece.colored("bar_stool", -1, 0, 2, 2, "white"));
        l.add(Piece.colored("bar_stool", 1, 0, 2, 2, "white"));
        l.add(Piece.of("pot_rack", 0, 2, 3, 0));
        return l;
    }

    public static List<Piece> garage() {
        List<Piece> l = new ArrayList<>();
        l.add(Piece.of("garage_shelf", -3, 0, 6, 0));
        l.add(Piece.of("garage_shelf", -2, 0, 6, 0));
        l.add(Piece.of("workbench", -1, 0, 6, 0));
        l.add(Piece.of("workbench", 0, 0, 6, 0));
        l.add(Piece.of("pegboard", -1, 1, 6, 0));
        l.add(Piece.of("pegboard", 0, 1, 6, 0));
        l.add(Piece.colored("tool_chest", 1, 0, 6, 0, "red"));
        l.add(Piece.colored("toolbox", 1, 1, 6, 0, "red"));
        l.add(Piece.colored("tool_chest", 2, 0, 6, 0, "black"));
        l.add(Piece.colored("oil_drum", 3, 0, 6, 0, "blue"));
        l.add(Piece.colored("oil_drum", 3, 0, 5, 0, "red"));
        l.add(Piece.of("tire_stack", 3, 0, 3, 0));
        l.add(Piece.of("tire_stack", -3, 0, 3, 0));
        l.add(Piece.colored("toolbox", -3, 0, 4, 3, "yellow"));
        return l;
    }
}
