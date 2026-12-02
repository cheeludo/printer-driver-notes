package com.beckytidus.girlfriendmod.ride;

import com.beckytidus.girlfriendmod.city.Railway;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.entity.TrainCarEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * The trains: every line has trains running round it on a timetable worked out from the clock, so where a train is
 * never depends on whether anyone's watching. Only the trains near a player are actually in the world (four
 * carriages each: the engine, the dining car you ride in, two coaches); the rest are just a time on the timetable.
 * Each one speeds up out of a station, runs at {@link #SPEED}, slows down into the next and waits {@link #DWELL}.
 * <p>
 * Ride: right-click any carriage (you go to the dining car, she comes with you), or use a Train Pass anywhere (you're
 * on the nearest train). Get off at a station and you're down in the street; get off between stations and you're on
 * the track's walkway.
 */
public final class Trains {
    public static final double SPEED = 1.4, ACCEL = 0.012, CAR = 9.5, LENGTH = 4 * CAR;
    public static final int DWELL = 200, CARS = 4, RIDE_CAR = 1;
    /** For tests. */
    public static int spawned, boarded, stops, offered;
    public static int offerAfter = 500;
    /** Time added to the clock (tests skip ahead with it). */
    public static long shift;

    private Trains() {
    }

    // ---------------------------------------------------------------- the timetable

    /** One line's timetable: when each leg starts (from the start of the round), and how long the round is. */
    public record Timetable(double[] legStart, double[] legLength, double period, int trains) {
    }

    private static final Map<Railway.Path, Timetable> TABLES = new java.util.IdentityHashMap<>();

    /** Time to run d blocks from a standstill to a standstill: up to speed, along, back down. */
    public static double runTime(double d) {
        return runTime(d, SPEED);
    }

    /** The same at another top speed (the high-speed train's): it speeds up and slows down harder in proportion. */
    public static double runTime(double d, double speed) {
        double acc = accel(speed), ramp = speed * speed / acc; // (distance to speed up and slow down again)
        if (d >= ramp) return d / speed + speed / acc;
        return 2 * Math.sqrt(d / acc);
    }

    static double accel(double speed) {
        return ACCEL * Math.max(1, speed / SPEED);
    }

    /** How far it's got, t ticks into a run of d blocks. */
    public static double runDistance(double d, double t) {
        return runDistance(d, t, SPEED);
    }

    public static double runDistance(double d, double t, double speed) {
        double acc = accel(speed), ramp = speed * speed / acc, T = runTime(d, speed);
        if (t <= 0) return 0;
        if (t >= T) return d;
        if (d >= ramp) {
            double ta = speed / acc;
            if (t < ta) return 0.5 * acc * t * t;
            if (t < T - ta) return 0.5 * acc * ta * ta + speed * (t - ta);
            double left = T - t;
            return d - 0.5 * acc * left * left;
        }
        double half = T / 2;
        if (t < half) return 0.5 * acc * t * t;
        double left = T - t;
        return d - 0.5 * acc * left * left;
    }

    public static Timetable timetable(Railway.Path p) {
        return TABLES.computeIfAbsent(p, path -> {
            int m = path.stopAt.length;
            int[] order = path.stopAt.clone();
            double[] start = new double[m], len = new double[m];
            double t = 0;
            for (int i = 0; i < m; i++) {
                double d = Math.floorMod(order[(i + 1) % m] - order[i], path.n);
                if (d == 0) d = path.n;
                start[i] = t;
                len[i] = d;
                t += DWELL + runTime(d, path.speed);
            }
            int trains = Math.max(1, (int) Math.round(path.n / 5000.0));
            return new Timetable(start, len, t, trains);
        });
    }

    /** Where train k of a line is at time t: {distance along the track of its front, stopped at stop i or -1, speed}. */
    public static double[] where(Railway.Path p, int k, long t) {
        Timetable tt = timetable(p);
        double tm = ((t + k * tt.period() / tt.trains()) % tt.period() + tt.period()) % tt.period();
        int m = tt.legStart().length;
        int i = m - 1;
        for (int q = 0; q < m; q++) if (tt.legStart()[q] > tm) {
            i = q - 1;
            break;
        }
        if (i < 0) i = 0;
        double into = tm - tt.legStart()[i];
        // the train stands centred on the platform: its front a little past the stop
        double front = p.stopAt[i] + LENGTH / 2;
        if (into < DWELL) return new double[]{front, i, 0};
        double run = into - DWELL, d = runDistance(tt.legLength()[i], run, p.speed);
        double v = runDistance(tt.legLength()[i], run + 1, p.speed) - d;
        return new double[]{front + d, -1, v};
    }

    public static long now(MinecraftServer server) {
        return server.overworld().getGameTime() + shift;
    }

    // ---------------------------------------------------------------- trains in the world near players

    private static final Map<String, TrainCarEntity[]> LIVE = new HashMap<>();

    static String key(int line, int k) {
        return line + ":" + k;
    }

    /** A carriage claims its place (or is told it's a stray to go). */
    public static boolean claim(TrainCarEntity car) {
        TrainCarEntity[] set = LIVE.computeIfAbsent(key(car.line(), car.train()), x -> new TrainCarEntity[CARS]);
        int c = car.car();
        if (c < 0 || c >= CARS) return false;
        if (set[c] != null && set[c] != car && !set[c].isRemoved()) return false;
        set[c] = car;
        return true;
    }

    /** Every second: trains near players come into the world, far ones (with nobody aboard) leave it. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 7) return;
        var built = Railway.built(server);
        if (built == null) return;
        ServerLevel level = server.overworld();
        long t = now(server);
        for (int l = 0; l < built.paths().size(); l++) {
            Railway.Path p = built.paths().get(l);
            Timetable tt = timetable(p);
            for (int k = 0; k < tt.trains(); k++) {
                double[] w = where(p, k, t);
                double[] pos = p.at(w[0]);
                boolean near = false;
                for (ServerPlayer sp : server.getPlayerList().getPlayers())
                    if (sp.level() == level && Math.hypot(sp.getX() - pos[0], sp.getZ() - pos[2]) < 220) near = true;
                TrainCarEntity[] set = LIVE.computeIfAbsent(key(l, k), x -> new TrainCarEntity[CARS]);
                boolean riders = false;
                for (TrainCarEntity c : set) if (c != null && !c.isRemoved() && !c.getPassengers().isEmpty()) riders = true;
                if (near || riders) {
                    for (int c = 0; c < CARS; c++) {
                        if (set[c] != null && !set[c].isRemoved()) continue;
                        TrainCarEntity car = new TrainCarEntity(EntityRegistry.TRAIN_CAR, level);
                        car.setup(l, k, c);
                        car.follow(p, t);
                        set[c] = car;
                        level.addFreshEntity(car);
                        spawned++;
                    }
                } else {
                    for (int c = 0; c < CARS; c++) {
                        if (set[c] != null) set[c].discard();
                        set[c] = null;
                    }
                }
            }
        }
    }

    /** Forget the worked-out timetables (tests: after changing a track's speed). */
    public static void forgetTables() {
        TABLES.clear();
    }

    /** Forget every live carriage (a new world). */
    public static void forget() {
        LIVE.clear();
        TABLES.clear();
    }

    // ---------------------------------------------------------------- riding

    static GirlFriendEntity her(Entity v) {
        for (Entity e : v.getPassengers()) if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) return g;
        return null;
    }

    /** You're on: into the dining car of this train (she comes too). */
    public static String board(ServerPlayer p, int line, int k) {
        TrainCarEntity[] set = LIVE.get(key(line, k));
        if (set == null || set[RIDE_CAR] == null || set[RIDE_CAR].isRemoved()) return "That train isn't here.";
        TrainCarEntity car = set[RIDE_CAR];
        if (p.getVehicle() == car) return "You're on it~";
        p.stopRiding();
        p.teleportTo((ServerLevel) car.level(), car.getX(), car.getY() + 1, car.getZ(), java.util.Set.of(), car.getYRot(), 0, false);
        if (!p.startRiding(car, true, true)) return "It's full.";
        boarded++;
        car.ride = 0;
        GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        if (g != null && g.getVehicle() != car && car.getPassengers().size() < 2 && !g.isInInteraction()) {
            g.stopRiding();
            g.teleportTo(car.getX(), car.getY() + 1, car.getZ());
            if (g.startRiding(car, true, true))
                g.say(g.pick("*slides into the booth across from you* A dining car! With little lamps! Okay this is the most romantic thing ever.",
                    "*presses her hands to the window* We're so high up! Look at the tracks going on forever!", "All aboard~ *squeezes your hand* Where are we going? Don't tell me. Surprise me."));
        }
        var built = Railway.built(p.level().getServer());
        String name = built == null ? "the train" : built.lines().get(line).name();
        p.sendSystemMessage(Component.literal("🚆 All aboard the " + name + ". Get off at a station (Shift) and you're down in its streets.").withColor(0xE8D9B0), true);
        return null;
    }

    /** The Train Pass: onto the train nearest you, wherever you are (a fade, and you're in the dining car). */
    public static String pass(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        var built = Railway.built(server);
        if (built == null) return "There's no railway in this world yet (/girlfriend rails lays one).";
        if (p.getVehicle() instanceof TrainCarEntity) return "You're already on a train~";
        long t = now(server);
        int bl = -1, bk = -1;
        double bd = Double.MAX_VALUE;
        double[] bpos = null;
        for (int l = 0; l < built.paths().size(); l++) {
            Railway.Path path = built.paths().get(l);
            for (int k = 0; k < timetable(path).trains(); k++) {
                double[] pos = path.at(where(path, k, t)[0] - CAR * RIDE_CAR);
                double d = Math.hypot(pos[0] - p.getX(), pos[2] - p.getZ());
                if (d < bd) {
                    bd = d;
                    bl = l;
                    bk = k;
                    bpos = pos;
                }
            }
        }
        if (bpos == null) return "No trains are running.";
        final int line = bl, k = bk;
        final double[] at = bpos;
        com.beckytidus.girlfriendmod.network.FadePayload.send(p, 10, 20, 16);
        GirlFriendEntity g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
        com.beckytidus.girlfriendmod.util.Later.run(12, () -> {
            if (p.hasDisconnected()) return;
            p.stopRiding();
            com.beckytidus.girlfriendmod.util.FarMove.hold(server.overworld(), at[0], at[2], 100);
            p.teleportTo(server.overworld(), at[0], at[1] + 2, at[2], java.util.Set.of(), p.getYRot(), 0, false);
            if (g != null && g.isAlive()) {
                g.stopRiding();
                com.beckytidus.girlfriendmod.util.FarMove.to(g, at[0], at[1] + 2, at[2]);
            }
            // (the train comes into the world now you're by it; then you're aboard)
            com.beckytidus.girlfriendmod.util.Later.run(25, () -> {
                forceTick(server);
                String why = board(p, line, k);
                if (why != null) p.sendSystemMessage(Component.literal("🚆 " + why).withColor(0xE8D9B0), true);
            });
        });
        return "🚆 Boarding the " + built.lines().get(line).name() + "...";
    }

    /** Brings trains into the world now (not waiting for the next second). */
    public static void forceTick(MinecraftServer server) {
        var built = Railway.built(server);
        if (built == null) return;
        ServerLevel level = server.overworld();
        long t = now(server);
        for (int l = 0; l < built.paths().size(); l++) {
            Railway.Path p = built.paths().get(l);
            for (int k = 0; k < timetable(p).trains(); k++) {
                double[] pos = p.at(where(p, k, t)[0]);
                boolean near = false;
                for (ServerPlayer sp : server.getPlayerList().getPlayers())
                    if (sp.level() == level && Math.hypot(sp.getX() - pos[0], sp.getZ() - pos[2]) < 220) near = true;
                if (!near) continue;
                TrainCarEntity[] set = LIVE.computeIfAbsent(key(l, k), x -> new TrainCarEntity[CARS]);
                for (int c = 0; c < CARS; c++) {
                    if (set[c] != null && !set[c].isRemoved()) continue;
                    TrainCarEntity car = new TrainCarEntity(EntityRegistry.TRAIN_CAR, level);
                    car.setup(l, k, c);
                    car.follow(p, t);
                    set[c] = car;
                    level.addFreshEntity(car);
                    spawned++;
                }
            }
        }
    }

    /** Where you're put when you get off: at a station, down in the street; between stations, on the walkway. */
    public static Vec3 getOff(TrainCarEntity car, Entity who) {
        MinecraftServer server = car.level().getServer();
        var built = server == null ? null : Railway.built(server);
        if (built != null && car.stoppedAt() >= 0 && car.line() < built.lines().size()) {
            var line = built.lines().get(car.line());
            String id = line.stops().get(car.stoppedAt());
            BlockPos street = street(server, id);
            if (street != null) return Vec3.atBottomCenterOf(street);
        }
        Vec3 side = new Vec3(-2.2, 0, 0).yRot(-car.getYRot() * ((float) Math.PI / 180F));
        return car.position().add(side);
    }

    /** A place's street-level arrival spot. */
    public static BlockPos street(MinecraftServer server, String id) {
        if (id.equals("city")) {
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            return place == null || place.span() <= 0 ? null : com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
        }
        return com.beckytidus.girlfriendmod.city.Districts.load(server, id);
    }

    /** Every tick, for the dining car with you in it: she offers dinner after a while. */
    public static void riding(TrainCarEntity car) {
        ServerPlayer p = null;
        for (Entity e : car.getPassengers()) if (e instanceof ServerPlayer sp) p = sp;
        if (p == null) {
            car.ride = 0;
            return;
        }
        car.ride++;
        GirlFriendEntity g = her(car);
        if (g != null && car.ride == offerAfter && !g.isInInteraction() && !g.asks().busy()) {
            offered++;
            final ServerPlayer you = p;
            g.asks().askNow(p, g.pick("*opens the little menu on the table* They have a candlelit dinner menu. And wine. Pleeease? 🍷",
                "Dinner on a train, watching the world go by... want to? 🍷", "*taps the wine list* I know exactly what we're having. Dinner?"), () -> {
                String why = date(you);
                if (why != null) you.sendSystemMessage(Component.literal(why).withColor(0xE8D9B0), true);
            }, () -> g.say(g.pick("Okay~ we'll just watch the view then. *leans her head on the window*", "Later! *steals a breadstick*")));
        }
    }

    /** Dinner on the train (train_night). Null if it started, or why not. */
    public static String date(ServerPlayer p) {
        if (!(p.getVehicle() instanceof TrainCarEntity car)) return "Get on a train with her first (a Train Pass, or right-click a train).";
        GirlFriendEntity g = her(car);
        if (g == null) {
            GirlFriendEntity mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(p);
            if (mine == null || mine.distanceTo(car) > 24 || car.getPassengers().size() >= 2) return "She needs to be on the train with you.";
            mine.teleportTo(car.getX(), car.getY() + 1, car.getZ());
            mine.startRiding(car, true, true);
            g = mine;
        }
        var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("train_night");
        if (def == null) return "Missing scene.";
        return g.startInteraction(p, def, true);
    }
}
