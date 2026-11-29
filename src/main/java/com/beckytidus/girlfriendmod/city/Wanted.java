package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.ModSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Wanted stars, the city way. Crash into a traffic car or blow through a red light while you're driving and you get a
 * star (up to five); police cars (white, light bar, sirens) come after you along the streets, more of them the more
 * stars you have. Stay out of their sight long enough (or leave the city) and they give up; a fresh paint job at Pink
 * Customs loses them at once. Stop with a police car right next to you for a few seconds and you're busted: she talks
 * the officer out of it, and the stars are gone. Nothing is taken from you either way.
 */
public final class Wanted {
    private static final Random R = new Random();

    static final class Heat {
        int stars;
        long lastSeen, quietUntil, crashCool, gotAt;
        int still;
        double lastCd, lastV;
        double lastX = Double.NaN, lastZ;
        int lastJunction = -1;
        final List<CarEntity> cops = new ArrayList<>();
    }

    private static final Map<UUID, Heat> HEAT = new HashMap<>();
    /** For tests. */
    public static int crashes, redRuns, copsSpawned, busts, escapes, resprays;
    /** Seconds out of sight to lose them: base + per star. Tests shorten it. */
    public static int loseBase = 8, losePerStar = 4;
    /** How long they keep looking after you get a star, even with no police car near yet. */
    public static int searchTicks = 400;
    /** How often a red light you run (with no police around) gets you a star. */
    public static double redChance = 0.4;

    private Wanted() {
    }

    public static int stars(ServerPlayer p) {
        Heat h = HEAT.get(p.getUUID());
        return h == null ? 0 : h.stars;
    }

    public static int cops(ServerPlayer p) {
        Heat h = HEAT.get(p.getUUID());
        if (h == null) return 0;
        h.cops.removeIf(c -> !c.isAlive());
        return h.cops.size();
    }

    public static String starText(int n) {
        return "★".repeat(n) + "☆".repeat(Math.max(0, 5 - n));
    }

    /** More heat. */
    public static void add(ServerPlayer p, int n, String why) {
        if (!ModSettings.cityPolice) return;
        Heat h = HEAT.computeIfAbsent(p.getUUID(), u -> new Heat());
        long now = p.level().getGameTime();
        if (now < h.quietUntil) return; // just got off; a moment's grace
        int before = h.stars;
        h.stars = Math.min(5, h.stars + n);
        h.lastSeen = now;
        h.gotAt = now;
        if (h.stars == before) return;
        sync(p, h.stars);
        p.sendSystemMessage(Component.literal(starText(h.stars) + "  Wanted: " + why).withColor(0xFFD54A), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.9f, 0.7f);
        if (before == 0) her(p, "Uh oh. Was that a cop?!", "Babe! The police!", "Okay, don't panic. Drive normal. DRIVE NORMAL.", "We're outlaws now~ Go go go!");
        else her(p, "More of them?! Lose them!", "They're everywhere! Left, go left!", "This is the best date ever. Faster!");
    }

    /** Off the hook (busted, a respray, or lost them). */
    public static void clear(ServerPlayer p, String why) {
        Heat h = HEAT.remove(p.getUUID());
        if (h == null || h.stars == 0) return;
        for (CarEntity c : h.cops) if (c.isAlive()) c.discard();
        Heat calm = new Heat();
        calm.quietUntil = p.level().getGameTime() + 100;
        HEAT.put(p.getUUID(), calm);
        sync(p, 0);
        if (!why.isEmpty()) p.sendSystemMessage(Component.literal(why).withColor(0x8CF5A0), true);
    }

    /** At Pink Customs: new paint, new car as far as they know. */
    public static boolean respray(ServerPlayer p) {
        if (stars(p) == 0) return false;
        resprays++;
        clear(p, "☆☆☆☆☆  New paint: the cops lost you.");
        her(p, "Disguise complete. They'll never find us~", "New car, who dis?", "Hehe, smart. Now act natural.");
        return true;
    }

    /** The stars, for the HUD (minimap in a car, top-right on foot). */
    static void sync(ServerPlayer p, int stars) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__wanted__", "", "", String.valueOf(stars)));
    }

    private static void her(ServerPlayer p, String... lines) {
        if (p.getVehicle() == null) return;
        for (Entity e : p.getVehicle().getPassengers())
            if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) g.say(lines[g.getRandom().nextInt(lines.length)]);
    }

    // ---------------------------------------------------------------- noticing what you do

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 2 != 0) return;
        Traffic.Grid gr = Traffic.grid(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Heat h = HEAT.get(p.getUUID());
            // dead, gone to another dimension, or police switched off: the chase is over (quietly)
            if (h != null && h.stars > 0 && (!p.isAlive() || p.isSpectator() || p.level() != server.overworld() || !ModSettings.cityPolice)) {
                clear(p, "");
                continue;
            }
            CarEntity car = p.getVehicle() instanceof CarEntity c && c.getControllingPassenger() == p && !c.herDriving() ? c : null;
            if (car == null || gr == null || p.level() != server.overworld()) {
                if (h != null) {
                    h.lastX = Double.NaN;
                    if (h.stars > 0) chaseTick(p, h, gr, null);
                }
                continue;
            }
            if (h == null) HEAT.put(p.getUUID(), h = new Heat());
            ServerLevel level = (ServerLevel) p.level();
            double v = Double.isNaN(h.lastX) ? 0 : Math.hypot(car.getX() - h.lastX, car.getZ() - h.lastZ) / 2;
            double mx = car.getX() - h.lastX, mz = car.getZ() - h.lastZ;
            double impact = Math.max(v, h.lastV); // (you stop dead when you hit something: count how fast you were going just before)
            h.lastV = v;
            h.lastX = car.getX();
            h.lastZ = car.getZ();
            long now = level.getGameTime();
            // a crash: you went into a traffic car at speed
            if (impact > 0.28 && now > h.crashCool) {
                // (the cars are longer than their hit boxes: count it as a hit when the bodies meet, nose to tail or side by side)
                Vec3 face = Vec3.directionFromRotation(0, car.getYRot());
                for (CarEntity o : level.getEntitiesOfClass(CarEntity.class, car.getBoundingBox().inflate(3), o -> {
                    if (o == car || !o.isTraffic() || o.herDriving()) return false;
                    double rx = o.getX() - car.getX(), rz = o.getZ() - car.getZ();
                    double along = Math.abs(rx * face.x + rz * face.z), side = Math.abs(rx * face.z - rz * face.x);
                    return along < 3.7 && side < 1.9;
                })) {
                    var d = o.trafficDriver();
                    if (d != null) d.speed = 0;
                    level.playSound(null, car.getX(), car.getY(), car.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.5f, 1.4f);
                    h.crashCool = now + 40;
                    if (!o.isPolice()) {
                        crashes++;
                        add(p, 1, "hit a car");
                    } else add(p, 2, "rammed the police");
                    break;
                }
            }
            // a red light: rolling into a junction against the signal
            int jk = -1, jm = -1;
            int k = (int) Math.floor((car.getX() - gr.x0()) / CityBuilder.P), m = (int) Math.floor((car.getZ() - gr.z0()) / CityBuilder.P);
            if (k >= 0 && m >= 0 && k <= gr.size() && m <= gr.size()) {
                double ix = car.getX() - gr.jx(k), iz = car.getZ() - gr.jz(m);
                if (ix >= 0.5 && ix <= 10.5 && iz >= 0.5 && iz <= 10.5) {
                    jk = k;
                    jm = m;
                }
            }
            int junction = jk < 0 ? -1 : jk * 1000 + jm;
            if (junction >= 0 && junction != h.lastJunction && v > 0.22) {
                int dir = 0;
                double best = -9;
                for (int i = 0; i < 4; i++) {
                    double along = Traffic.DX[i] * mx + Traffic.DZ[i] * mz;
                    if (along > best) {
                        best = along;
                        dir = i;
                    }
                }
                // a police car nearby always sees it; otherwise a traffic camera catches it now and then
                if (Traffic.light(now, jk, jm, dir) == 0 && (copNear(level, car, 48) || R.nextDouble() < redChance)) {
                    redRuns++;
                    add(p, 1, "ran a red light");
                }
            }
            h.lastJunction = junction;
            if (h.stars > 0) chaseTick(p, h, gr, car);
        }
    }

    /** Outside the city (district streets): a police car nearby always sees it, a traffic camera sometimes does. */
    public static boolean sawViolation(ServerLevel level, ServerPlayer p, Entity car, String why) {
        if (!com.beckytidus.girlfriendmod.util.ModSettings.cityPolice) return false;
        if (!copNear(level, car, 48) && R.nextDouble() >= redChance) return false;
        add(p, 1, why);
        return true;
    }

    private static boolean copNear(ServerLevel level, Entity e, double r) {
        return !level.getEntitiesOfClass(CarEntity.class, e.getBoundingBox().inflate(r), CarEntity::isPolice).isEmpty();
    }

    /** While you're wanted: keep the right number of cops on you, notice when they lose you, and busts. */
    private static void chaseTick(ServerPlayer p, Heat h, Traffic.Grid gr, CarEntity car) {
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        h.cops.removeIf(c -> !c.isAlive());
        Entity you = p.getVehicle() != null ? p.getVehicle() : p;
        boolean seen = false;
        CarEntity closest = null;
        double cd = Double.MAX_VALUE;
        for (CarEntity c : h.cops) {
            double d = c.distanceTo(you);
            if (d < 64) seen = true;
            if (d < cd) {
                cd = d;
                closest = c;
            }
        }
        if (seen || now - h.gotAt < searchTicks) h.lastSeen = now; // (the first 20 seconds they're out looking for you anyway)
        // gone long enough: they give up
        if (now - h.lastSeen > (loseBase + losePerStar * h.stars) * 20L) {
            escapes++;
            her(p, "We lost them! Ha! You're amazing.", "Bye, officers~", "*laughing* My heart is pounding. That was so fun.");
            GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (g != null && g.distanceTo(p) < 24) com.beckytidus.girlfriendmod.phone.PhoneServer.postFromHer(g, p, h.stars >= 3 ? "We just outran half the city's police 😎🚓" : "Lost the cops. My getaway driver is the best 😎");
            clear(p, "☆☆☆☆☆  You lost them.");
            return;
        }
        // a bust: stopped with a police car right there
        h.lastCd = cd;
        if (closest != null && cd < 7.5 && (car == null || Math.hypot(car.getX() - car.xo, car.getZ() - car.zo) < 0.04)) h.still += 2;
        else h.still = Math.max(0, h.still - 2);
        if (h.still >= 60) {
            busts++;
            her(p, "Officer, he's with me~ *flutters lashes* ...We're good, he let us go.", "Sorry officer! It won't happen again. *whispers* It'll happen again.",
                "*smiles sweetly at the officer* ...A warning! We got off with a warning!");
            clear(p, "🚓 Busted! ...Let off with a warning.");
            p.level().playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1f, 0.5f);
            return;
        }
        // more cops when there are too few (only in the city)
        if (gr != null && level.getGameTime() % 20 == 0 && h.cops.size() < Math.min(4, h.stars) && inCity(gr, you)) {
            CarEntity c = spawnCop(level, gr, p, h.stars);
            if (c != null) h.cops.add(c);
        }
    }

    static boolean inCity(Traffic.Grid gr, Entity e) {
        int span = gr.size() * CityBuilder.P + CityBuilder.ROAD;
        return e.getX() > gr.x0() - 20 && e.getX() < gr.x0() + span + 20 && e.getZ() > gr.z0() - 20 && e.getZ() < gr.z0() + span + 20;
    }

    /** A police car on a street 30-70 blocks from you, already heading your way. */
    static CarEntity spawnCop(ServerLevel level, Traffic.Grid gr, ServerPlayer p, int stars) {
        double y = gr.g() + 1;
        for (int tries = 0; tries < 30; tries++) {
            int k = R.nextInt(gr.size() + 1), m = R.nextInt(gr.size() + 1), dir = R.nextInt(4);
            if (!Traffic.street(level, gr, k, m, dir)) continue;
            Vec3 a = Traffic.exit(dir, gr.jx(k), gr.jz(m), y), b = Traffic.entry(dir, gr.jx(k + Traffic.DX[dir]), gr.jz(m + Traffic.DZ[dir]), y);
            Vec3 at = a.add(b.subtract(a).scale(0.3 + R.nextDouble() * 0.4));
            double dist = Math.sqrt(p.distanceToSqr(at));
            if (dist < (tries < 20 ? 30 : 18) || dist > 75) continue;
            if (!level.hasChunkAt(BlockPos.containing(at))) continue;
            CarEntity car = new CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, level);
            float yaw = (float) Math.toDegrees(Math.atan2(-Traffic.DX[dir], Traffic.DZ[dir]));
            car.snapTo(at.x, y, at.z, yaw, 0);
            car.setColor(DyeColor.WHITE);
            car.setPolice(true);
            Traffic.Driver d = new Traffic.Driver(dir, k + Traffic.DX[dir], m + Traffic.DZ[dir], 0.46 + stars * 0.05);
            d.police = true;
            d.chase = p.getUUID();
            d.path.add(b);
            car.makeTraffic(d);
            if (!level.addFreshEntity(car)) return null;
            copsSpawned++;
            return car;
        }
        return null;
    }

    // ---------------------------------------------------------------- one police car's brain

    /** Drives a police car one tick. Returns its (possibly new) driver, or null to take it away. */
    public static Traffic.Driver chase(CarEntity cop, Traffic.Driver d) {
        if (!(cop.level() instanceof ServerLevel level)) return d;
        ServerPlayer target = level.getServer().getPlayerList().getPlayer(d.chase);
        if (target == null || target.level() != level || stars(target) == 0) return null;
        Traffic.Grid gr = Traffic.grid(level.getServer());
        if (gr == null) return null;
        Entity you = target.getVehicle() != null ? target.getVehicle() : target;
        double dist = Math.hypot(you.getX() - cop.getX(), you.getZ() - cop.getZ());
        if (dist > 170) return null;
        // the siren: two notes back and forth
        if (cop.tickCount % 12 == 0)
            level.playSound(null, cop.getX(), cop.getY(), cop.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 0.7f, cop.tickCount % 24 == 0 ? 1.4f : 1.0f);
        double y = gr.g() + 1;
        if (d.directCool > 0) d.directCool--;
        if (d.directCool == 0 && (dist < 14 || d.direct && dist < 22)) {
            // close: straight at you, stopping just behind
            d.direct = true;
            double want = dist < 4.5 ? 0 : Math.min(d.cruise, (dist - 4.5) * 0.09);
            d.speed += Math.clamp(want - d.speed, -0.08, 0.03);
            if (d.speed < 0.01 && want == 0) d.speed = 0;
            double dx = you.getX() - cop.getX(), dz = you.getZ() - cop.getZ(), len = Math.max(0.001, Math.hypot(dx, dz));
            Vec3 next = new Vec3(cop.getX() + dx / len * d.speed, y, cop.getZ() + dz / len * d.speed);
            BlockPos at = BlockPos.containing(next);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
                d.speed = 0; // a wall in the way
                next = cop.position();
                if (++d.stuck > 30 && dist > 7) {
                    // stuck on a lamp post or a tree: back to the streets for a bit
                    d.stuck = 0;
                    d.directCool = 80;
                }
            } else d.stuck = 0;
            float face = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float yaw = cop.getYRot() + net.minecraft.util.Mth.wrapDegrees(face - cop.getYRot()) * 0.3f;
            Vec3 moved = next.subtract(cop.position());
            cop.setPos(next.x, y, next.z);
            cop.setYRot(yaw);
            cop.setYHeadRot(yaw);
            cop.yBodyRot = yaw;
            cop.setDeltaMovement(new Vec3(moved.x, 0, moved.z));
            return d;
        }
        if (d.direct && (dist >= 14 || d.directCool > 0)) {
            // fell behind (or got stuck): back onto the nearest lane and the street map
            Traffic.Driver nd = Traffic.chauffeur(cop, you.getX(), you.getZ());
            if (nd == null) return null;
            nd.chauffeur = false;
            nd.police = true;
            nd.chase = d.chase;
            nd.cruise = d.cruise;
            nd.speed = d.speed;
            nd.directCool = d.directCool;
            d = nd;
        }
        // far: along the streets, re-aiming at the junction nearest you each time it picks a turn
        double bd = Double.MAX_VALUE;
        for (int k = 0; k <= gr.size(); k++) for (int m = 0; m <= gr.size(); m++) {
            double dd = Math.hypot(gr.jx(k) + 5.5 - you.getX(), gr.jz(m) + 5.5 - you.getZ());
            if (dd < bd) {
                bd = dd;
                d.destK = k;
                d.destM = m;
            }
        }
        d.tx = you.getX();
        d.tz = you.getZ();
        return Traffic.drive(cop, d) ? d : null;
    }

    /** For tests and logs. */
    public static String debug(ServerPlayer p) {
        Heat h = HEAT.get(p.getUUID());
        return h == null ? "none" : "stars" + h.stars + " still" + h.still + " cops" + h.cops.size() + (h.lastCd > 1e6 ? " cd-" : String.format(java.util.Locale.ROOT, " cd%.2f", h.lastCd))
            + " seenAgo" + (p.level().getGameTime() - h.lastSeen) + String.format(java.util.Locale.ROOT, " v%.2f", h.lastV);
    }

    public static void forgetAll() {
        HEAT.clear();
    }

    /** For tests: forget everyone's heat. */
    public static void reset() {
        for (Heat h : HEAT.values()) for (CarEntity c : h.cops) if (c.isAlive()) c.discard();
        HEAT.clear();
    }
}
