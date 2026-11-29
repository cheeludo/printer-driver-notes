package com.beckytidus.girlfriendmod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Remembers the last car and the last jet each player drove, and brings it to them on request
 * (/girlfriend car, /girlfriend jet, or the travel menu). If it's parked somewhere unloaded, its chunk is loaded for a moment
 * so the very same vehicle (cargo, colour and all) comes to you; only if that fails is a fresh one made (and the old one
 * quietly removed whenever it next loads).
 */
public final class Valet {
    /** One remembered vehicle: which entity, what type, and where it was last seen. */
    public record Ride(UUID id, String type, String dim, double x, double y, double z) {
    }

    private static final Map<String, Ride> RIDES = new HashMap<>();  // "<player uuid>|car" or "|jet"
    private static final Set<UUID> RETIRED = new HashSet<>();
    private static Path loadedFrom;
    /** For tests: what the last recall did ("moved", "loaded", "new", "none"). */
    public static String lastResult = "";

    private Valet() {
    }

    public static String slot(Entity vehicle) {
        return vehicle instanceof JetEntity ? "jet" : "car";
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_vehicles.txt");
    }

    private static void load(MinecraftServer server) {
        Path f = file(server);
        if (f.equals(loadedFrom)) return;
        loadedFrom = f;
        RIDES.clear();
        RETIRED.clear();
        try {
            for (String line : Files.readAllLines(f)) {
                String[] p = line.trim().split(" ");
                if (p.length == 2 && p[0].equals("retired")) RETIRED.add(UUID.fromString(p[1]));
                else if (p.length == 7) RIDES.put(p[0], new Ride(UUID.fromString(p[1]), p[2], p[3], Double.parseDouble(p[4]), Double.parseDouble(p[5]), Double.parseDouble(p[6])));
            }
        } catch (Exception ignored) {
        }
    }

    private static void save(MinecraftServer server) {
        StringBuilder b = new StringBuilder();
        for (var e : RIDES.entrySet()) {
            Ride r = e.getValue();
            b.append(e.getKey()).append(' ').append(r.id()).append(' ').append(r.type()).append(' ').append(r.dim()).append(' ')
                .append(String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", r.x(), r.y(), r.z())).append('\n');
        }
        for (UUID u : RETIRED) b.append("retired ").append(u).append('\n');
        try {
            Files.writeString(file(server), b.toString());
        } catch (Exception ignored) {
        }
    }

    /** Called by cars and jets now and then while someone drives them (and once more when they get out). */
    public static void remember(ServerPlayer driver, Entity vehicle) {
        MinecraftServer server = driver.level().getServer();
        load(server);
        String key = driver.getUUID() + "|" + slot(vehicle);
        Ride old = RIDES.get(key);
        Ride now = new Ride(vehicle.getUUID(), net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).toString(),
            dimName(vehicle.level()), vehicle.getX(), vehicle.getY(), vehicle.getZ());
        RIDES.put(key, now);
        // only write when something real changed (a new vehicle, or it moved a fair way)
        if (old == null || !old.id().equals(now.id()) || old.dim().equals(now.dim()) && Math.abs(old.x() - now.x()) + Math.abs(old.z() - now.z()) > 24)
            save(server);
    }

    /** A vehicle that was replaced by a fresh one while it was unloaded: it removes itself when it loads again. */
    public static boolean retired(Entity vehicle) {
        if (!(vehicle.level() instanceof ServerLevel sl)) return false;
        load(sl.getServer());
        if (!RETIRED.remove(vehicle.getUUID())) return false;
        save(sl.getServer());
        return true;
    }

    public static Ride ride(ServerPlayer player, String slot) {
        load(player.level().getServer());
        return RIDES.get(player.getUUID() + "|" + slot);
    }

    static String dimName(net.minecraft.world.level.Level level) {
        return level.dimension().toString().replace(' ', '_');
    }

    private static ServerLevel levelOf(MinecraftServer server, String dim) {
        for (ServerLevel l : server.getAllLevels()) if (dimName(l).equals(dim)) return l;
        return null;
    }

    /**
     * Brings your car (or jet) to you. {@code done} gets a line to show you. Returns false straight away if there is
     * nothing remembered for that slot.
     */
    public static boolean recall(ServerPlayer player, String slot, java.util.function.Consumer<String> done) {
        Ride r = ride(player, slot);
        String what = slot.equals("jet") ? "jet" : "car";
        if (r == null) {
            lastResult = "none";
            return false;
        }
        MinecraftServer server = player.level().getServer();
        ServerLevel where = levelOf(server, r.dim());
        Entity found = where == null ? null : where.getEntity(r.id());
        if (found != null && found.isAlive() && found.level() != player.level()) {
            found.discard(); // in another dimension: a fresh one here instead
            found = null;
            where = null;
        }
        if (found != null && found.isAlive()) {
            bring(player, found);
            lastResult = "moved";
            done.accept("Your " + what + " is right here.");
            return true;
        }
        if (where == null) {
            fresh(player, r, slot, done);
            return true;
        }
        // parked somewhere unloaded: load that spot for a moment and fetch the very same one
        int cx = BlockPos.containing(r.x(), r.y(), r.z()).getX() >> 4, cz = BlockPos.containing(r.x(), r.y(), r.z()).getZ() >> 4;
        where.setChunkForced(cx, cz, true);
        done.accept("Bringing your " + what + " over...");
        fetch(player, r, slot, where, cx, cz, 0, done);
        return true;
    }

    private static void fetch(ServerPlayer player, Ride r, String slot, ServerLevel where, int cx, int cz, int tries, java.util.function.Consumer<String> done) {
        com.beckytidus.girlfriendmod.util.Later.run(10, () -> {
            Entity found = where.getEntity(r.id());
            if (found != null && found.isAlive()) {
                where.setChunkForced(cx, cz, false);
                bring(player, found);
                lastResult = "loaded";
                done.accept("Your " + (slot.equals("jet") ? "jet" : "car") + " is here.");
            } else if (tries < 8) {
                fetch(player, r, slot, where, cx, cz, tries + 1, done);
            } else {
                where.setChunkForced(cx, cz, false);
                RETIRED.add(r.id());
                fresh(player, r, slot, done);
            }
        });
    }

    /** Couldn't find it at all: a new one of the same kind, and the old one goes away whenever it turns up. */
    private static void fresh(ServerPlayer player, Ride r, String slot, java.util.function.Consumer<String> done) {
        EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(r.type()));
        Entity e = type == null ? null : type.create(player.level(), EntitySpawnReason.COMMAND);
        if (e == null) {
            lastResult = "none";
            done.accept("Couldn't find your " + slot + ".");
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        e.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        level.addFreshEntity(e);
        bring(player, e);
        RETIRED.add(r.id());
        remember(player, e);
        save(level.getServer());
        lastResult = "new";
        done.accept("Your " + (slot.equals("jet") ? "jet" : "car") + " is here.");
    }

    /** Parks it beside you, facing the way you're looking (in front of you if there's no room at the side). */
    private static void bring(ServerPlayer player, Entity vehicle) {
        vehicle.ejectPassengers();
        ServerLevel level = (ServerLevel) player.level();
        float yaw = player.getYRot();
        Vec3 fwd = Vec3.directionFromRotation(0, yaw), side = new Vec3(-fwd.z, 0, fwd.x);
        double gap = vehicle instanceof JetEntity ? 7 : 3.5;
        Vec3[] tries = {
            player.position().add(side.scale(gap)), player.position().add(side.scale(-gap)),
            player.position().add(fwd.scale(gap + 1)), player.position().add(fwd.scale(-gap - 1)), player.position()};
        for (Vec3 t : tries) {
            vehicle.snapTo(t.x, t.y, t.z, yaw, 0);
            if (level.noCollision(vehicle)) break;
        }
        vehicle.setYRot(yaw);
        vehicle.setDeltaMovement(Vec3.ZERO);
        if (vehicle instanceof net.minecraft.world.entity.LivingEntity l) {
            l.setYHeadRot(yaw);
            l.yBodyRot = yaw;
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, vehicle.getX(), vehicle.getY() + 0.5, vehicle.getZ(), 12, 1, 0.3, 1, 0.02);
        level.playSound(null, vehicle.blockPosition(), net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1.4f);
        if (player.level() instanceof ServerLevel) remember(player, vehicle);
    }
}
