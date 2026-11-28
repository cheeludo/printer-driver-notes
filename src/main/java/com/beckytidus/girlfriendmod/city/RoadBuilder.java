package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Road Planner: a road from one point to another, laid for you. It runs straight, or with one turn when the points
 * aren't lined up; it climbs and drops smoothly with half-block slabs; it cuts through hills, fills small dips and
 * bridges deep ones on pillars; and where it meets a road that's already there it leaves a clean junction with
 * crosswalks instead of painting over it.
 */
public final class RoadBuilder {
    public enum Kind {
        STREET("Street", 9), AVENUE("Avenue", 13), HIGHWAY("Highway", 15), PATH("Country path", 3);

        public final String label;
        public final int width;

        Kind(String label, int width) {
            this.label = label;
            this.width = width;
        }

        public Kind next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public static final int MAX_LENGTH = 600;

    private record Undo(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, Map<Long, BlockState> before, long at) {
    }

    private static final Map<UUID, Undo> UNDO = new HashMap<>();
    /** For the tests: the last road's length, and how many junction steps it found. */
    public static int lastLength, lastJunctions, lastBlocks;

    private RoadBuilder() {
    }

    private static BlockState mc(String n) {
        return CityBuilder.mc(n);
    }

    /** Everything a road can be made of, so a new road knows when it's crossing an old one. */
    private static boolean roadBlock(BlockState st) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        return id.equals("polished_blackstone") || id.equals("polished_blackstone_slab") || id.equals("black_concrete") || id.equals("yellow_concrete")
            || id.equals("white_concrete") || id.equals("dirt_path") || id.equals("smooth_stone") || id.equals("smooth_stone_slab")
            || id.equals("polished_andesite");
    }

    /** The steps of the road's centre line: straight along the longer axis, then one turn toward the end. */
    static List<int[]> centreLine(BlockPos a, BlockPos b) {
        List<int[]> out = new ArrayList<>(); // {x, z, dirX, dirZ}
        int dx = Integer.signum(b.getX() - a.getX()), dz = Integer.signum(b.getZ() - a.getZ());
        boolean xFirst = Math.abs(b.getX() - a.getX()) >= Math.abs(b.getZ() - a.getZ());
        int x = a.getX(), z = a.getZ();
        if (xFirst) {
            for (; x != b.getX(); x += dx) out.add(new int[]{x, z, dx, 0});
            for (; z != b.getZ(); z += dz) out.add(new int[]{x, z, 0, dz});
        } else {
            for (; z != b.getZ(); z += dz) out.add(new int[]{x, z, 0, dz});
            for (; x != b.getX(); x += dx) out.add(new int[]{x, z, dx, 0});
        }
        out.add(new int[]{b.getX(), b.getZ(), out.isEmpty() ? 1 : out.get(out.size() - 1)[2], out.isEmpty() ? 0 : out.get(out.size() - 1)[3]});
        return out;
    }

    /** Lays the road (in slices, see BuildQueue). Returns a message for the player. */
    public static String build(ServerLevel level, ServerPlayer player, BlockPos a, BlockPos b, Kind kind) {
        List<int[]> line = centreLine(a, b);
        if (line.size() > MAX_LENGTH) return "That's too far for one road (" + line.size() + " blocks). Keep it under " + MAX_LENGTH + ".";
        int n = line.size(), half = kind.width / 2;
        // loaded, so the junction and terrain checks see the real blocks
        for (int[] c : line) for (int ox = -8; ox <= 8; ox += 16) for (int oz = -8; oz <= 8; oz += 16) level.getChunk((c[0] + ox) >> 4, (c[1] + oz) >> 4);
        // height along the road in half blocks, start to end
        int[] h2 = new int[n];
        for (int t = 0; t < n; t++) h2[t] = 2 * a.getY() + Math.round(2f * (b.getY() - a.getY()) * t / Math.max(1, n - 1));
        // where it meets an existing road: no paint there, crosswalks just before and after
        boolean[] junction = new boolean[n];
        for (int t = 0; t < n; t++) {
            int[] c = line.get(t);
            int y = h2[t] / 2;
            for (int k = -half; k <= half && !junction[t]; k++) {
                int x = c[0] - c[3] * k, z = c[1] + c[2] * k;
                for (int dy = -1; dy <= 1; dy++) if (roadBlock(level.getBlockState(new BlockPos(x, y + dy, z)))) junction[t] = true;
            }
        }
        int turn = -1;
        for (int t = 1; t < n; t++) if (line.get(t)[2] != line.get(t - 1)[2] || line.get(t)[3] != line.get(t - 1)[3]) turn = t;
        BuildQueue.Builder out = new BuildQueue.Builder(level);
        Map<Long, BlockState> before = new HashMap<>();
        int junctions = 0;
        for (int t = 0; t < n; t++) {
            int[] c = line.get(t);
            boolean junc = junction[t] || (turn >= 0 && Math.abs(t - turn) <= half);
            if (junction[t]) junctions++;
            boolean nearJunction = false;
            for (int s = 1; s <= 3; s++) {
                if (t - s >= 0 && junction[t - s]) nearJunction = true;
                if (t + s < n && junction[t + s]) nearJunction = true;
            }
            int y = h2[t] / 2;
            boolean slab = h2[t] % 2 == 1;
            for (int k = -half; k <= half; k++) {
                int x = c[0] - c[3] * k, z = c[1] + c[2] * k;
                // at the turn the two legs overlap: fill the corner square too
                column(level, out, before, kind, x, y, z, k, half, slab, junc, nearJunction && !junc, t);
                if (turn >= 0 && Math.abs(t - turn) <= half) {
                    int[] tc = line.get(turn);
                    for (int j = -half; j <= half; j++) column(level, out, before, kind, tc[0] + j, y, tc[1] + k, 0, half, slab, true, false, t);
                }
            }
            // streetlights along the edges, and on a highway's median
            if (t % 16 == 8 && !junc && kind != Kind.PATH) {
                int[][] spots = kind == Kind.HIGHWAY ? new int[][]{{0}} : new int[][]{{-half}, {half}};
                for (int[] sp : spots) {
                    int x = c[0] - c[3] * sp[0], z = c[1] + c[2] * sp[0];
                    int top = y + (slab ? 1 : 0);
                    int base = kind == Kind.HIGHWAY ? top + 2 : top + 1;
                    for (int yy = base; yy < base + 3; yy++) put(level, out, before, x, yy, z, mc("andesite_wall"));
                    put(level, out, before, x, base + 3, z, mc("lantern"));
                }
            }
            // pillars under a bridge every 10 steps
            if (t % 10 == 5) {
                for (int k : new int[]{-half + 1, half - 1}) {
                    int x = c[0] - c[3] * k, z = c[1] + c[2] * k;
                    int depth = 0;
                    while (depth < 80 && !solid(level, x, y - 2 - depth, z)) depth++;
                    if (depth > 3) for (int d = 0; d <= depth; d++) put(level, out, before, x, y - 1 - d, z, mc("stone_bricks"));
                }
            }
        }
        lastLength = n;
        lastJunctions = junctions;
        lastBlocks = out.size();
        UNDO.put(player.getUUID(), new Undo(level.dimension(), before, level.getGameTime()));
        out.submit(() -> {
        });
        return kind.label + " laid: " + n + " blocks long" + (junctions > 0 ? ", with a junction where it meets the other road" : "") + ".";
    }

    private static boolean solid(ServerLevel level, int x, int y, int z) {
        BlockState st = level.getBlockState(new BlockPos(x, y, z));
        return !st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty();
    }

    private static void put(ServerLevel level, BuildQueue.Builder out, Map<Long, BlockState> before, int x, int y, int z, BlockState st) {
        long key = BlockPos.asLong(x, y, z);
        before.putIfAbsent(key, level.getBlockState(new BlockPos(x, y, z)));
        out.set(x, y, z, st);
    }

    /** One column across the road: what's on top, air above, fill below (or a beam if it's a deep drop). */
    private static void column(ServerLevel level, BuildQueue.Builder out, Map<Long, BlockState> before, Kind kind, int x, int y, int z, int k, int half,
                               boolean slab, boolean junction, boolean crosswalk, int t) {
        int a = Math.abs(k);
        BlockState top;
        boolean edge = a == half;
        boolean barrier = kind == Kind.HIGHWAY && (edge || k == 0);
        switch (kind) {
            case PATH -> top = mc(a == half ? "coarse_dirt" : "dirt_path");
            case HIGHWAY -> {
                if (barrier) top = mc("polished_blackstone");
                else if (!junction && !slab && (a == 3) && Math.floorMod(t, 4) < 2) top = mc("white_concrete");
                else top = mc("polished_blackstone");
            }
            default -> {
                boolean walk = a >= half - 1;
                if (junction) top = mc("polished_blackstone");
                else if (walk) top = a == half - 1 ? mc("polished_andesite") : mc("smooth_stone");
                else if (crosswalk && !slab) top = Math.floorMod(k, 2) == 0 ? mc("white_concrete") : mc("polished_blackstone");
                else if (k == 0 && !slab && Math.floorMod(t, 6) < 3) top = mc("yellow_concrete");
                else top = mc("polished_blackstone");
            }
        }
        // half-block steps: a slab on top of the full block
        if (slab && !barrier) {
            BlockState s = kind == Kind.PATH ? mc("smooth_stone_slab") : (top.getBlock() == mc("smooth_stone").getBlock() || top.getBlock() == mc("polished_andesite").getBlock())
                ? mc("smooth_stone_slab") : mc("polished_blackstone_slab");
            put(level, out, before, x, y, z, kind == Kind.PATH ? mc("dirt") : mc("stone"));
            put(level, out, before, x, y + 1, z, s);
        } else put(level, out, before, x, y + (slab ? 1 : 0), z, top);
        int surface = y + (slab ? 1 : 0);
        // clear the way above (cuts through hills)
        for (int yy = surface + 1; yy <= surface + 6; yy++) {
            BlockState cur = level.getBlockState(new BlockPos(x, yy, z));
            if (!cur.isAir() && out.get(x, yy, z) == null) put(level, out, before, x, yy, z, CityBuilder.AIR);
        }
        if (barrier) put(level, out, before, x, surface + 1, z, mc("stone_brick_wall"));
        // fill small dips; deep ones get a beam under the deck (the pillars hold it up)
        int depth = 0;
        while (depth < 6 && !solid(level, x, y - 1 - depth, z)) depth++;
        if (depth <= 4) for (int d = 0; d < depth; d++) put(level, out, before, x, y - 1 - d, z, mc(kind == Kind.PATH ? "dirt" : "stone"));
        else put(level, out, before, x, y - 1, z, mc("stone_bricks"));
    }

    /** Takes the last road back up (within 5 minutes). */
    public static String undo(ServerPlayer player) {
        Undo u = UNDO.remove(player.getUUID());
        if (u == null || !(player.level() instanceof ServerLevel level) || !level.dimension().equals(u.dim()) || level.getGameTime() - u.at() > 6000)
            return "Nothing to undo (only your last road, within 5 minutes).";
        BuildQueue.Builder out = new BuildQueue.Builder(level);
        for (var e : u.before().entrySet()) out.set(BlockPos.of(e.getKey()), e.getValue());
        out.submit(() -> {
        });
        return "Road taken back up (" + u.before().size() + " blocks put back).";
    }
}
