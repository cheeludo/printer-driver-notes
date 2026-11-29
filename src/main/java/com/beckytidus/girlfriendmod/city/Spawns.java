package com.beckytidus.girlfriendmod.city;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Putting a district's cars, animals and boats into the world. A district is built far from you, where the chunks are
 * loaded for blocks but not for entities yet; an entity added there never shows up in your game (you can't see it or
 * get in it). So each one waits here until its spot is properly loaded (you come near), then it's added. Anything
 * still waiting when the world closes is added then, so it's saved with its chunk.
 */
public final class Spawns {
    private static final List<Entity> PENDING = new ArrayList<>();
    /** For the tests. */
    public static int added;

    private Spawns() {
    }

    /** Adds it now if its spot is loaded for entities, or as soon as it is. True unless the world refused it. */
    public static boolean add(ServerLevel level, Entity e) {
        if (level.isPositionEntityTicking(e.blockPosition())) {
            boolean ok = level.addFreshEntity(e);
            if (ok) added++;
            return ok;
        }
        synchronized (PENDING) {
            PENDING.add(e);
        }
        return true;
    }

    public static int pending() {
        synchronized (PENDING) {
            return PENDING.size();
        }
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 5) return;
        synchronized (PENDING) {
            if (PENDING.isEmpty()) return;
            for (Iterator<Entity> it = PENDING.iterator(); it.hasNext(); ) {
                Entity e = it.next();
                if (!(e.level() instanceof ServerLevel level) || level.getServer() != server) {
                    it.remove();
                    continue;
                }
                if (!level.isPositionEntityTicking(e.blockPosition())) continue;
                it.remove();
                if (level.addFreshEntity(e)) added++;
            }
        }
    }

    /** The world is closing: add whatever is still waiting, so it's saved with its chunk (and there next time). */
    public static void flush(MinecraftServer server) {
        synchronized (PENDING) {
            for (Entity e : PENDING) if (e.level() instanceof ServerLevel level && level.getServer() == server) level.addFreshEntity(e);
            PENDING.clear();
        }
    }

    public static void forgetAll() {
        synchronized (PENDING) {
            PENDING.clear();
        }
    }
}
