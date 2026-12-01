package com.beckytidus.girlfriendmod.util;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Moving her (or a car) far away in one go. An entity moved into a chunk that isn't loaded yet gets packed away into
 * it, and she'd vanish; so the spot is held loaded for a few seconds while everyone arrives.
 */
public final class FarMove {
    /** For tests: moves done, and how many found their spot already loaded. */
    public static volatile int moves, alreadyLoaded;

    private FarMove() {
    }

    public static void to(Entity e, double x, double y, double z) {
        if (!(e.level() instanceof ServerLevel level)) {
            e.teleportTo(x, y, z);
            return;
        }
        hold(level, x, z, 100);
        e.teleportTo(x, y, z);
        moves++;
    }

    /** Keeps the chunk at (x, z) loaded for this many ticks (if it isn't already busy: then it stays as it is). */
    public static void hold(ServerLevel level, double x, double z, int ticks) {
        int cx = net.minecraft.util.Mth.floor(x) >> 4, cz = net.minecraft.util.Mth.floor(z) >> 4;
        if (level.isPositionEntityTicking(new net.minecraft.core.BlockPos(cx * 16 + 8, 64, cz * 16 + 8))) {
            alreadyLoaded++;
            return;
        }
        level.setChunkForced(cx, cz, true);
        level.getChunk(cx, cz);
        Later.run(ticks, () -> level.setChunkForced(cx, cz, false));
    }
}
