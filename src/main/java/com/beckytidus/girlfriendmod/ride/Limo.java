package com.beckytidus.girlfriendmod.ride;

import com.beckytidus.girlfriendmod.city.Traffic;
import com.beckytidus.girlfriendmod.command.Travel;
import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Rent a limo: the Limo Service Card (or /girlfriend limo) brings a long black limo with a driver up beside you. Climb
 * in the back (she gets in across from you), and the driver takes you to your GPS mark, or just cruises the city's
 * streets for as long as you like. Far from the city, he drives you downtown first. Inside: cream leather, a bar,
 * a starry ceiling, mood lights, a sunroof. After a little while she pulls the champagne out of the ice (the limo
 * night: see limo_night.json). Get out and, a minute later, the limo leaves.
 */
public final class Limo {
    /** For tests. */
    public static int called, rides, downtown, arrivals, offered, leftEmpty;
    /** How long an empty hired limo waits for you before it leaves (ticks). */
    public static int waitTicks = 1200;
    /** When she offers the champagne (ticks after you both sit down). */
    public static int offerAfter = 300;

    private Limo() {
    }

    static GirlFriendEntity her(CarEntity car) {
        for (Entity e : car.getPassengers()) if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) return g;
        return null;
    }

    static ServerPlayer you(CarEntity car) {
        for (Entity e : car.getPassengers()) if (e instanceof ServerPlayer sp) return sp;
        return null;
    }

    /** Your limo already out, if any. */
    public static CarEntity yours(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return null;
        for (CarEntity c : level.getEntitiesOfClass(CarEntity.class, p.getBoundingBox().inflate(256), c -> c.isRental() && p.getUUID().equals(c.hiredBy))) return c;
        return null;
    }

    /** Calls a limo for you. Returns what to tell you. */
    public static String call(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return "";
        if (p.getVehicle() instanceof CarEntity c && c.isLimo()) return "You're already in it~";
        CarEntity old = yours(p);
        if (old != null) old.discard(); // (one at a time: the old one goes, the new one pulls up right here)
        // a clear spot a few blocks to your side, on the ground, facing the way you're looking
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 side = new Vec3(-look.z, 0, look.x);
        Vec3 at = null;
        for (double off : new double[]{3.5, -3.5, 5.5, -5.5, 8, -8}) {
            Vec3 c = p.position().add(side.scale(off));
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(c));
            if (Math.abs(top.getY() - p.getY()) > 3) continue;
            boolean clear = true;
            for (int dz = -4; dz <= 4 && clear; dz++)
                for (int dy = 0; dy <= 2 && clear; dy++) {
                    BlockPos q = BlockPos.containing(c.add(look.scale(dz))).atY(top.getY() + dy);
                    if (!level.getBlockState(q).getCollisionShape(level, q).isEmpty()) clear = false;
                }
            if (clear) {
                at = new Vec3(c.x, top.getY(), c.z);
                break;
            }
        }
        if (at == null) at = p.position();
        CarEntity car = new CarEntity(EntityRegistry.LIMO, level);
        car.snapTo(at.x, at.y, at.z, p.getYRot(), 0);
        car.setYRot(p.getYRot());
        car.setRental(true);
        car.hiredBy = p.getUUID();
        level.addFreshEntity(car);
        level.playSound(null, car.getX(), car.getY(), car.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.8f, 0.8f);
        called++;
        GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        if (g != null && g.distanceTo(p) < 24)
            g.say(g.pick("A LIMO?! *grabs your arm* Are you serious right now?!", "Ohhh fancy~ Is this for me? For us? 😳", "*gasps* Okay, I'm officially underdressed. Let's go anyway!"));
        return "🥂 Your limo is here. Right-click it to get in the back. It goes to your GPS mark, or the driver just cruises the city.";
    }

    /** Every tick, for a limo (server). */
    public static void tick(CarEntity car) {
        if (!(car.level() instanceof ServerLevel level) || !car.isRental()) return;
        ServerPlayer p = you(car);
        GirlFriendEntity g = her(car);
        if (p == null) {
            car.limoRide = 0;
            car.limoOffered = false;
            if (car.isTraffic()) car.clearTraffic();
            car.setRental(true); // (keeps the driver at the wheel)
            if (++car.limoIdle >= waitTicks) {
                if (g != null) g.stopRiding();
                leftEmpty++;
                level.playSound(null, car.getX(), car.getY(), car.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 0.6f, 0.6f);
                car.discard();
            }
            return;
        }
        car.limoIdle = 0;
        if (car.limoRide++ == 0) rides++;
        // she gets in with you if she's around
        if (g == null && car.limoRide % 10 == 1) {
            GirlFriendEntity mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (mine != null && mine.distanceTo(car) < 24 && !mine.isInInteraction() && mine.getVehicle() == null && car.getPassengers().size() < 2) {
                mine.teleportTo(car.getX(), car.getY(), car.getZ());
                if (mine.startRiding(car, true, true)) {
                    g = mine;
                    g.say(g.pick("*slides in across from you and crosses her legs* So... where are you taking me?", "*sinks into the leather* Oh my gosh. It has a BAR.",
                        "*looks up* There are STARS on the ceiling! Okay, I live here now."));
                }
            }
        }
        // the driver: off once you're both in (or after a few seconds if she's not with you)
        if (!car.isTraffic() && car.limoRide >= (g != null ? 40 : 100) && !waitingAtStop(car)) drive(car, p, level);
        if (car.isTraffic()) {
            var d = car.trafficDriver();
            if (!Traffic.drive(car, d)) {
                car.clearTraffic();
                car.setRental(true);
            } else if (d.done) {
                // there: pull up at the curb and wait (stay in and he'll start cruising again)
                arrivals++;
                car.clearTraffic();
                car.setRental(true);
                car.limoParkedAt = level.getGameTime();
                Travel.GPS.remove(p.getUUID());
                p.sendSystemMessage(Component.literal("🥂 You're here. Shift to get out, or stay in and he'll cruise.").withColor(0xE8D9B0), true);
                if (g != null) g.say(g.pick("We're here already? *pouts* That went too fast.", "Door to door~ I could get used to this.", "*fixes her hair* How do I look? Okay. Let's make an entrance."));
            }
        }
        // after a little while, the champagne
        // (from then on, as soon as she's free: one of her own questions at that moment once meant no champagne at all)
        if (g != null && !car.limoOffered && car.limoRide >= offerAfter && !g.isInInteraction() && !g.asks().busy()) {
            car.limoOffered = true;
            offered++;
            final GirlFriendEntity her = g;
            her.asks().askNow(p, her.pick("*pulls a bottle out of the ice and wiggles it at you* Champagne? 🥂", "Soooo... that bar isn't just for decoration, right? Champagne?",
                "*taps the ice bucket* Pop it? Pop it. Let's pop it."), () -> {
                String why = date(p);
                if (why != null) p.sendSystemMessage(Component.literal(why).withColor(0xE8D9B0), true);
            }, () -> her.say(her.pick("Okay okay, sober limo ride. Very classy of us~", "Later then~ *steals a cherry from the bar*")));
        }
    }

    private static boolean waitingAtStop(CarEntity car) {
        return car.limoParkedAt > 0 && car.level().getGameTime() - car.limoParkedAt < 300;
    }

    /** The driver pulls away: to your GPS mark, or cruising. Far from the streets he takes you downtown first. */
    private static void drive(CarEntity car, ServerPlayer p, ServerLevel level) {
        var grid = Traffic.grid(level.getServer());
        if (grid == null) {
            if (car.limoRide == 100) p.sendSystemMessage(Component.literal("🥂 There's no city in this world for him to drive around, so he keeps the engine running. The bar's still open~").withColor(0xE8D9B0), true);
            return;
        }
        var mark = Travel.GPS.get(p.getUUID());
        double tx = mark != null ? mark.x() : car.getX(), tz = mark != null ? mark.z() : car.getZ();
        var d = Traffic.chauffeur(car, tx, tz);
        if (d != null) {
            d.cruise = 0.34;
            d.wander = mark == null;
            car.makeTraffic(d);
            return;
        }
        if (car.limoRide != 100) return;
        // too far from the streets: a fade, and you're cruising downtown
        downtown++;
        GirlFriendEntity g = her(car);
        com.beckytidus.girlfriendmod.network.FadePayload.send(p, 10, 16, 16);
        p.sendSystemMessage(Component.literal("🥂 \"Downtown, sir.\"").withColor(0xE8D9B0), true);
        com.beckytidus.girlfriendmod.util.Later.run(12, () -> {
            if (car.isRemoved() || p.hasDisconnected()) { lastDowntown = "gone before the move"; return; }
            car.ejectPassengers();
            double cx = grid.jx(grid.size() / 2) + 5.5, cz = grid.jz(grid.size() / 2) + 5.5;
            // keep downtown loaded while everyone arrives (a car moved into an unloaded chunk gets put away)
            int chx = net.minecraft.util.Mth.floor(cx) >> 4, chz = net.minecraft.util.Mth.floor(cz) >> 4;
            level.setChunkForced(chx, chz, true);
            level.getChunk(chx, chz);
            car.snapTo(cx, grid.g() + 1, cz, car.getYRot(), 0);
            var nd = Traffic.chauffeur(car, cx, cz, 1e9);
            if (nd == null) { level.setChunkForced(chx, chz, false); lastDowntown = "no street downtown"; return; }
            nd.cruise = 0.34;
            nd.wander = true;
            if (g != null) g.teleportTo(car.getX(), car.getY(), car.getZ());
            p.teleportTo(level, car.getX(), car.getY(), car.getZ(), java.util.Set.of(), p.getYRot(), p.getXRot(), false);
            boardDowntown(car, p, g, nd, level, chx, chz, 0);
        });
    }

    /** Last downtown transfer, for the tests: "ok" or what went wrong. */
    public static String lastDowntown = "";

    /** Back in after the move (tries again for a few seconds if the car or you aren't there yet). */
    private static void boardDowntown(CarEntity car, ServerPlayer p, GirlFriendEntity g, Traffic.Driver nd, ServerLevel level, int chx, int chz, int tries) {
        com.beckytidus.girlfriendmod.util.Later.run(6, () -> {
            if (car.isRemoved() || p.hasDisconnected()) { level.setChunkForced(chx, chz, false); lastDowntown = "gone after the move"; return; }
            if (p.getVehicle() != car) {
                if (p.distanceToSqr(car) > 16) p.teleportTo(level, car.getX(), car.getY(), car.getZ(), java.util.Set.of(), p.getYRot(), p.getXRot(), false);
                p.startRiding(car, true, true);
            }
            if (g != null && g.isAlive() && g.getVehicle() != car) {
                if (g.distanceToSqr(car) > 16) g.teleportTo(car.getX(), car.getY(), car.getZ());
                g.startRiding(car, true, true);
            }
            boolean in = p.getVehicle() == car && (g == null || !g.isAlive() || g.getVehicle() == car);
            if (!in && tries < 10) { boardDowntown(car, p, g, nd, level, chx, chz, tries + 1); return; }
            level.setChunkForced(chx, chz, false);
            if (p.getVehicle() == car) car.makeTraffic(nd);
            lastDowntown = in ? "ok" : "couldn't get back in (you=" + (p.getVehicle() == car) + ")";
        });
    }

    /** The limo night (champagne, talking, getting flirty). Null if it started, or why not. */
    public static String date(ServerPlayer p) {
        if (!(p.getVehicle() instanceof CarEntity car) || !car.isLimo()) return "Get in the back of a limo with her first (Limo Service Card).";
        GirlFriendEntity g = her(car);
        if (g == null) {
            GirlFriendEntity mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (mine == null || mine.distanceTo(car) > 24 || car.getPassengers().size() >= 2) return "She needs to be in the limo with you.";
            mine.teleportTo(car.getX(), car.getY(), car.getZ());
            mine.startRiding(car, true, true);
            g = mine;
        }
        var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("limo_night");
        if (def == null) return "Missing scene.";
        return g.startInteraction(p, def, true);
    }
}
