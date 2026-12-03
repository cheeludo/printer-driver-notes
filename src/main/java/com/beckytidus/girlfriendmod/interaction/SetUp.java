package com.beckytidus.girlfriendmod.interaction;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scenes that need furniture (a couch, two beds, a long table...) work anywhere: when there's none nearby, she sets the
 * furniture up in front of you for the scene and it's taken away again when the scene ends (only blocks that were empty
 * air are used, and only the blocks it placed are taken back).
 */
public final class SetUp {
    private SetUp() {}

    /** Anchors that can't be faked with a block: the pool's edge, a hot spring (needs its water). */
    public static boolean canSetUp(InteractionDef.Anchor a) {
        return a != null && !a.edge && !a.block.contains("hot_spring");
    }

    /** The block to put down for an anchor ("#minecraft:beds" → a white bed, stairs → an oak chair...). */
    public static Block blockFor(InteractionDef.Anchor a) {
        String b = a.block;
        if (b.equals("#minecraft:beds")) b = "minecraft:white_bed";
        else if (b.equals("#minecraft:stairs")) b = "minecraft:oak_stairs";
        else if (b.equals("#minecraft:slabs")) b = "minecraft:oak_slab";
        if (b.startsWith("#")) return null;
        Identifier id = Identifier.tryParse(b);
        return id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }

    /** How many pieces and where, relative to the first: {along the row (to its right), rows forward}. */
    public static int[][] pieces(InteractionDef.Anchor a) {
        List<int[]> out = new ArrayList<>();
        int length = Math.max(a.minLength, a.doubleBed ? 2 : 1);
        int depth = a.minDepth;
        for (int d = 0; d < depth; d++) for (int i = 0; i < length; i++) out.add(new int[]{i, d});
        return out.toArray(new int[0][]);
    }

    /** What a set-up placed: each block and what it was (so only those are taken back). */
    public record Placed(Map<BlockPos, Block> blocks) {
        public boolean isEmpty() {
            return blocks.isEmpty();
        }

        public String save() {
            StringBuilder s = new StringBuilder();
            for (var e : blocks.entrySet()) {
                if (!s.isEmpty()) s.append(';');
                s.append(e.getKey().asLong()).append('=').append(BuiltInRegistries.BLOCK.getKey(e.getValue()));
            }
            return s.toString();
        }

        public static Placed load(String s) {
            Map<BlockPos, Block> m = new LinkedHashMap<>();
            if (s != null) for (String part : s.split(";")) {
                int eq = part.indexOf('=');
                if (eq < 0) continue;
                try {
                    Identifier id = Identifier.tryParse(part.substring(eq + 1));
                    Block b = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
                    if (b != null) m.put(BlockPos.of(Long.parseLong(part.substring(0, eq))), b);
                } catch (NumberFormatException ignored) {
                }
            }
            return new Placed(m);
        }
    }

    /** Spots to try, nearest in front of you first. */
    static List<BlockPos> candidates(BlockPos you, Direction facing) {
        List<BlockPos> out = new ArrayList<>();
        Direction[] dirs = {facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
        for (int dist = 2; dist <= 3; dist++) for (Direction d : dirs) for (int dy : new int[]{0, 1, -1}) out.add(you.relative(d, dist).above(dy));
        return out;
    }

    /**
     * Puts the anchor's furniture down near you so the scene can find it. Returns what was placed (empty if there was no
     * room anywhere nearby).
     */
    public static Placed place(ServerPlayer player, InteractionDef.Anchor a) {
        Placed none = new Placed(new LinkedHashMap<>());
        if (!canSetUp(a) || !(player.level() instanceof ServerLevel level)) return none;
        Block block = blockFor(a);
        if (block == null || block == Blocks.AIR) return none;
        Direction facing = player.getDirection();
        for (BlockPos p : candidates(player.blockPosition(), facing)) {
            if (!roomAt(level, p)) continue;
            Map<BlockPos, BlockState> before = snapshot(level, p);
            boolean ok = putDown(level, player, block, p, facing);
            if (ok) {
                BlockState first = level.getBlockState(p);
                Direction f = first.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? first.getValue(BlockStateProperties.HORIZONTAL_FACING) : facing;
                for (int[] piece : pieces(a)) {
                    if (piece[0] == 0 && piece[1] == 0) continue;
                    BlockPos q = p.relative(f.getClockWise(), piece[0]).relative(f.getOpposite(), piece[1]);
                    if (!roomAt(level, q) || !putDown(level, player, block, q, facing)) {
                        ok = false;
                        break;
                    }
                }
            }
            Placed placed = diff(level, before);
            if (ok && InteractionSession.findFurniture(player, a) != null) return placed;
            takeBack(level, placed);
        }
        return none;
    }

    /** Empty air (no water) with solid ground under it and head room. */
    static boolean roomAt(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!s.isAir() || !level.getFluidState(p).isEmpty()) return false;
        if (!level.getBlockState(p.above()).isAir()) return false;
        if (!level.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(p)).isEmpty()) return false;
        return level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    private static boolean putDown(ServerLevel level, ServerPlayer player, Block block, BlockPos p, Direction facing) {
        if (block.asItem() instanceof BlockItem item) {
            ItemStack stack = new ItemStack(item);
            BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(p), Direction.UP, p.below(), false);
            BlockPlaceContext ctx = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
            if (!ctx.getClickedPos().equals(p)) return false;
            return item.place(ctx).consumesAction() && level.getBlockState(p).is(block);
        }
        BlockState st = block.defaultBlockState();
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        return level.setBlock(p, st, 3);
    }

    private static final int R = 8;

    private static Map<BlockPos, BlockState> snapshot(ServerLevel level, BlockPos p) {
        Map<BlockPos, BlockState> m = new LinkedHashMap<>();
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-R, -1, -R), p.offset(R, 3, R))) m.put(q.immutable(), level.getBlockState(q));
        return m;
    }

    private static Placed diff(ServerLevel level, Map<BlockPos, BlockState> before) {
        Map<BlockPos, Block> placed = new LinkedHashMap<>();
        for (var e : before.entrySet()) {
            BlockState now = level.getBlockState(e.getKey());
            if (e.getValue().isAir() && !now.isAir()) placed.put(e.getKey(), now.getBlock());
        }
        return new Placed(placed);
    }

    /** Takes back the set-up furniture (only blocks that are still what was put there), and food left on it. */
    public static int takeBack(ServerLevel level, Placed placed) {
        int n = 0;
        var it = placed.blocks().entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            BlockPos p = e.getKey();
            if (!level.isLoaded(p)) continue; // its chunk isn't loaded: taken back when it is
            it.remove();
            BlockState above = level.getBlockState(p.above());
            if (above.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE) && !placed.blocks().containsKey(p.above()))
                level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2 | 16 /* clients, no shape updates (no drops) */);
            if (!level.getBlockState(p).is(e.getValue())) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 /* clients, no shape updates (no drops) */);
            n++;
        }
        return n;
    }
}
