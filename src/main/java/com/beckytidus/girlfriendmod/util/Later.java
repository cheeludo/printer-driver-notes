package com.beckytidus.girlfriendmod.util;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

/** Runs things a few server ticks from now (e.g. after a fade to black). */
public final class Later {
    private record Job(long at, Runnable run) {
    }

    private static final List<Job> JOBS = new ArrayList<>();
    private static long now;

    private Later() {
    }

    public static void run(int ticks, Runnable r) {
        synchronized (JOBS) {
            JOBS.add(new Job(now + Math.max(1, ticks), r));
        }
    }

    public static void tick(MinecraftServer server) {
        now++;
        List<Job> due = new ArrayList<>();
        synchronized (JOBS) {
            JOBS.removeIf(j -> {
                if (j.at() > now) return false;
                due.add(j);
                return true;
            });
        }
        for (Job j : due) {
            try {
                j.run().run();
            } catch (RuntimeException e) {
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.error("Delayed task failed", e);
            }
        }
    }
}
