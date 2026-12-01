package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Big builds (the city, roads) placed a slice at a time so the game never freezes. A job is a list of steps; each
 * step fills a small batch of blocks (one city block, a stretch of highway...) only when the one before it is down,
 * so even a huge city never sits in memory all at once. Up to {@link #PER_TICK} blocks go down per server tick.
 */
public final class BuildQueue {
    public static final int PER_TICK = 20_000;

    /** One build: its steps, the batch being placed now, and what to do when it's all down. */
    public static final class Job {
        final ServerLevel level;
        final Iterator<Consumer<Builder>> steps;
        final int stepCount;
        int stepsDone;
        long[] pos = new long[0];
        BlockState[] states = new BlockState[0];
        int size, next;
        long placedTotal;
        /** Every chunk this job changed (sent again to players once it's done). */
        final java.util.Set<Long> chunks = new java.util.HashSet<>();
        Runnable done;
        Consumer<Integer> progress;
        int lastPercent = -1;

        Job(ServerLevel level, List<Consumer<Builder>> steps) {
            this.level = level;
            this.steps = steps.iterator();
            this.stepCount = steps.size();
        }

        /** Blocks placed so far. */
        public long placed() {
            return placedTotal;
        }

        public int percent() {
            return stepCount == 0 ? 100 : stepsDone * 100 / stepCount;
        }

        /** Moves the next step's blocks in; false when there are no steps left. */
        boolean refill() {
            while (steps.hasNext()) {
                Builder b = new Builder(level);
                steps.next().accept(b);
                stepsDone++;
                if (b.size() == 0) continue;
                pos = new long[b.size()];
                states = new BlockState[b.size()];
                size = 0;
                next = 0;
                for (var e : b.blocks.entrySet()) {
                    pos[size] = e.getKey();
                    states[size] = e.getValue();
                    size++;
                }
                return true;
            }
            return false;
        }
    }

    /** Collects blocks for one batch; the last write to a spot wins. */
    public static final class Builder {
        private final ServerLevel level;
        private final java.util.LinkedHashMap<Long, BlockState> blocks = new java.util.LinkedHashMap<>();

        public Builder(ServerLevel level) {
            this.level = level;
        }

        public ServerLevel level() {
            return level;
        }

        public void set(int x, int y, int z, BlockState st) {
            if (st == null) return;
            long k = BlockPos.asLong(x, y, z);
            blocks.remove(k); // re-inserted at the end, so later layers go down after earlier ones
            blocks.put(k, st);
        }

        public void set(BlockPos p, BlockState st) {
            set(p.getX(), p.getY(), p.getZ(), st);
        }

        public BlockState get(int x, int y, int z) {
            return blocks.get(BlockPos.asLong(x, y, z));
        }

        public int size() {
            return blocks.size();
        }

        /** Queues these blocks as a one-step job. */
        public Job submit(Runnable done) {
            Builder self = this;
            Job j = new Job(level, List.of(b -> b.blocks.putAll(self.blocks)));
            j.done = done;
            JOBS.add(j);
            return j;
        }
    }

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    private BuildQueue() {
    }

    /** Queues a job made of steps; {@code progress} hears the percentage now and then. */
    public static Job submit(ServerLevel level, List<Consumer<Builder>> steps, Consumer<Integer> progress, Runnable done) {
        Job j = new Job(level, steps);
        j.progress = progress;
        j.done = done;
        JOBS.add(j);
        return j;
    }

    public static boolean busy() {
        return !JOBS.isEmpty();
    }

    public static void tick(MinecraftServer server) {
        resend(server);
        release(server);
        int budget = PER_TICK;
        long start = System.nanoTime();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        while (budget > 0 && !JOBS.isEmpty() && System.nanoTime() - start < 40_000_000L) {
            Job j = JOBS.peek();
            if (j.next >= j.size && !j.refill()) {
                JOBS.poll();
                RESEND.add(new Resend(j.level, j.chunks, server.getTickCount() + 40));
                if (j.progress != null) j.progress.accept(100);
                if (j.done != null) {
                    try {
                        j.done.run();
                    } catch (Exception e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[city] after-build step failed", e);
                    }
                }
                // (the travel map's miniature of whatever place this was)
                try {
                    FastTravel.touched(j.level, j.chunks);
                } catch (Exception e) {
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[city] travel map update failed", e);
                }
                continue;
            }
            while (budget > 0 && j.next < j.size) {
                m.set(j.pos[j.next]);
                // send to players, no neighbour reactions: posts stay posts, water stays put while we build
                long ck = (long) (m.getX() >> 4) & 0xFFFFFFFFL | ((long) (m.getZ() >> 4) & 0xFFFFFFFFL) << 32;
                // a chunk nobody's near is held loaded while it's built and a little after: put away too soon,
                // its light was never worked out (a quarter of a showroom stayed dark)
                j.chunks.add(ck);
                hold(j.level, ck, m, server.getTickCount());
                j.level.setBlock(m, j.states[j.next], 2 | 16);
                j.next++;
                j.placedTotal++;
                budget--;
            }
            int pct = j.percent();
            if (j.progress != null && pct / 5 != j.lastPercent / 5 && pct < 100) {
                j.lastPercent = pct;
                j.progress.accept(pct);
            }
        }
    }

    /**
     * A finished build's chunks, sent to the players who can see them a couple of seconds later (once the light is
     * worked out). Block changes in chunks the server isn't ticking (past the simulation distance, or just built) are
     * not sent on their own, so without this a landmark could stay invisible until you went away and came back.
     */
    private record Resend(ServerLevel level, java.util.Set<Long> chunks, int at) {
    }

    private static final java.util.List<Resend> RESEND = new java.util.ArrayList<>();
    /** For tests: chunks sent again so far. */
    public static volatile int resent;

    /** Chunks the builder is holding loaded, and the tick it last put a block in each. */
    private static final java.util.Map<ServerLevel, java.util.Map<Long, Integer>> HELD = new java.util.HashMap<>();
    /** How long after its last block a held chunk is let go (its light worked out by then). */
    public static final int HOLD_TICKS = 200;
    /** For tests: chunks held loaded for building so far, and let go of again. */
    public static volatile int held, released;

    /** True while the builder is still holding chunks loaded for their light. */
    public static boolean holding() {
        return HELD.values().stream().anyMatch(m -> !m.isEmpty());
    }

    /** How many chunks are held right now. */
    public static int holdingCount() {
        return HELD.values().stream().mapToInt(java.util.Map::size).sum();
    }

    private static void hold(ServerLevel level, long ck, BlockPos at, int now) {
        var mine = HELD.computeIfAbsent(level, k -> new java.util.HashMap<>());
        if (mine.containsKey(ck)) {
            mine.put(ck, now);
            return;
        }
        if (level.isPositionEntityTicking(new BlockPos((at.getX() & ~15) + 8, at.getY(), (at.getZ() & ~15) + 8))) return; // (someone's near: it's loaded anyway)
        level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        mine.put(ck, now);
        held++;
    }

    /** Lets go of every held chunk now (the server is stopping). */
    public static void releaseAll(MinecraftServer server) {
        for (var e : HELD.entrySet()) {
            for (long k : e.getValue().keySet()) {
                e.getKey().setChunkForced((int) k, (int) (k >>> 32), false);
                released++;
            }
            e.getValue().clear();
        }
        HELD.clear();
    }

    /** Past this many held chunks (a long road across the map), the oldest go after MIN_HOLD ticks instead. */
    public static final int MAX_HELD = 256, MIN_HOLD = 40;

    static void release(MinecraftServer server) {
        int now = server.getTickCount();
        for (var e : HELD.entrySet()) {
            var mine = e.getValue();
            for (var it = mine.entrySet().iterator(); it.hasNext(); ) {
                var c = it.next();
                if (now - c.getValue() < HOLD_TICKS) continue;
                it.remove();
                long k = c.getKey();
                e.getKey().setChunkForced((int) k, (int) (k >>> 32), false);
                released++;
            }
            // too many held (they all tick while held, which slows a big build right down): the oldest go early, once
            // they've had a couple of seconds for their light
            if (mine.size() > MAX_HELD) {
                var old = mine.entrySet().stream().filter(c -> now - c.getValue() >= MIN_HOLD)
                    .sorted(java.util.Map.Entry.comparingByValue()).limit(mine.size() - MAX_HELD).map(java.util.Map.Entry::getKey).toList();
                for (long k : old) {
                    mine.remove(k);
                    e.getKey().setChunkForced((int) k, (int) (k >>> 32), false);
                    released++;
                    releasedEarly++;
                }
            }
        }
    }

    /** For tests: held chunks let go early because too many were held. */
    public static volatile int releasedEarly;

    static void resend(MinecraftServer server) {
        if (RESEND.isEmpty()) return;
        for (var it = RESEND.iterator(); it.hasNext(); ) {
            Resend r = it.next();
            if (server.getTickCount() < r.at()) continue;
            it.remove();
            send(r);
        }
    }

    /** One finished build's chunks to the players who can see them, and their game told to draw that area again. */
    private static void send(Resend r) {
        var map = r.level().getChunkSource().chunkMap;
        java.util.Map<net.minecraft.server.level.ServerPlayer, int[]> drawn = new java.util.HashMap<>();
        for (long c : r.chunks()) {
            int cx = (int) c, cz = (int) (c >>> 32);
            var players = map.getPlayers(new net.minecraft.world.level.ChunkPos(cx, cz), false);
            if (players.isEmpty()) continue;
            var chunk = r.level().getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            var packet = new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, r.level().getLightEngine(), null, null);
            for (var pl : players) {
                pl.connection.send(packet);
                int[] b = drawn.computeIfAbsent(pl, k -> new int[]{cx, cz, cx, cz});
                b[0] = Math.min(b[0], cx);
                b[1] = Math.min(b[1], cz);
                b[2] = Math.max(b[2], cx);
                b[3] = Math.max(b[3], cz);
            }
            resent++;
        }
        for (var e : drawn.entrySet()) {
            int[] b = e.getValue();
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(e.getKey(),
                new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__redraw__", b[0] + " " + b[1] + " " + b[2] + " " + b[3], "", ""));
        }
    }

    /**
     * Sends a player every chunk they can see within r chunks of (x, z) again, as the server has it now, and has
     * their game draw that area again. (After a lot of building at once, their game can still have the old ground.)
     * Returns how many chunks were sent.
     */
    public static int resendAround(net.minecraft.server.level.ServerPlayer pl, double x, double z, int r) {
        if (!(pl.level() instanceof ServerLevel level)) return 0;
        var map = level.getChunkSource().chunkMap;
        int cx0 = net.minecraft.util.Mth.floor(x) >> 4, cz0 = net.minecraft.util.Mth.floor(z) >> 4, sent = 0;
        for (int cx = cx0 - r; cx <= cx0 + r; cx++)
            for (int cz = cz0 - r; cz <= cz0 + r; cz++) {
                if (!map.getPlayers(new net.minecraft.world.level.ChunkPos(cx, cz), false).contains(pl)) continue;
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                pl.connection.send(new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
                sent++;
            }
        if (sent > 0) net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(pl,
            new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__redraw__", (cx0 - r) + " " + (cz0 - r) + " " + (cx0 + r) + " " + (cz0 + r), "", ""));
        resent += sent;
        return sent;
    }

    /** Test hook: finishes every job right now. */
    public static void finishAll(MinecraftServer server) {
        while (!JOBS.isEmpty()) tick(server);
        // and the finished chunks sent straight away to whoever can see them (the usual re-send, once the light is
        // worked out, still follows): a test moving on at once would otherwise look at the old ground
        for (Resend r : RESEND) send(r);
    }
}
