package com.beckytidus.girlfriendmod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Big builds (the city, roads) placed a slice at a time so the game never freezes: up to {@link #PER_TICK} blocks per
 * server tick, then a callback when a job is done.
 */
public final class BuildQueue {
    public static final int PER_TICK = 24_000;

    /** One build: its blocks in order and what to do when they're all down. */
    public static final class Job {
        final ServerLevel level;
        final long[] pos;
        final BlockState[] states;
        int size, next;
        Runnable done;

        Job(ServerLevel level, int capacity) {
            this.level = level;
            this.pos = new long[capacity];
            this.states = new BlockState[capacity];
        }

        public int size() {
            return size;
        }

        public int placed() {
            return next;
        }
    }

    /** Collects blocks for one job; the last write to a spot wins. */
    public static final class Builder {
        private final ServerLevel level;
        private final java.util.LinkedHashMap<Long, BlockState> blocks = new java.util.LinkedHashMap<>();

        public Builder(ServerLevel level) {
            this.level = level;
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

        public Job submit(Runnable done) {
            Job j = new Job(level, blocks.size());
            for (var e : blocks.entrySet()) {
                j.pos[j.size] = e.getKey();
                j.states[j.size] = e.getValue();
                j.size++;
            }
            j.done = done;
            JOBS.add(j);
            return j;
        }
    }

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    private BuildQueue() {
    }

    public static boolean busy() {
        return !JOBS.isEmpty();
    }

    public static void tick(MinecraftServer server) {
        int budget = PER_TICK;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        while (budget > 0 && !JOBS.isEmpty()) {
            Job j = JOBS.peek();
            while (budget > 0 && j.next < j.size) {
                m.set(j.pos[j.next]);
                // send to players, no neighbour reactions: posts stay posts, water stays put while we build
                j.level.setBlock(m, j.states[j.next], 2 | 16);
                j.next++;
                budget--;
            }
            if (j.next >= j.size) {
                JOBS.poll();
                if (j.done != null) {
                    try {
                        j.done.run();
                    } catch (Exception e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("[city] after-build step failed", e);
                    }
                }
            }
        }
    }

    /** Test hook: finishes every job right now. */
    public static void finishAll(MinecraftServer server) {
        while (!JOBS.isEmpty()) tick(server);
    }

    public static List<Job> jobs() {
        return new ArrayList<>(JOBS);
    }
}
