package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.entity.CarEntity;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Courier jobs: /girlfriend job (or the travel menu) while you're in a car in the city. A package goes in the trunk and
 * a shop somewhere in the city is pinned on your map with a timer. Get there in time and you're paid in emeralds (more
 * the faster you were, a bonus every third one in a row), and the next job comes straight in. Run out the clock and the
 * customer cancels. Same command again to clock off.
 */
public final class Courier {
    record Job(Vec3 drop, String shop, long deadline, int chain) {
    }

    private static final Map<UUID, Job> JOBS = new HashMap<>();
    /** Still on shift between jobs (the next one is on its way). */
    private static final Map<UUID, Integer> SHIFT = new HashMap<>();
    private static final Random R = new Random();
    static final String[] SHOPS = {"Pixel Pizza", "Moonbeam Florist", "Kitty Café", "Neon Noodles", "Sugarcube Bakery", "Velvet Records", "Starlight Laundry",
        "Cherry Tech Repair", "Bubble Tea Bar", "Lucky Paws Pet Shop", "Glitter Nails", "Cloud Nine Books", "Midnight Tacos", "Rosebud Tailors"};
    static final String[] PARCELS = {"a pizza (still hot)", "a big bouquet", "a box of cupcakes", "a mystery parcel", "a record crate", "a phone in for repair",
        "bubble tea, extra pearls", "a very fancy hat", "a fish tank (careful!)", "a birthday cake"};
    /** For tests. */
    public static int delivered, failed, lastPay;

    private Courier() {
    }

    public static void forgetAll() {
        JOBS.clear();
        SHIFT.clear();
    }

    public static boolean working(ServerPlayer p) {
        return JOBS.containsKey(p.getUUID()) || SHIFT.containsKey(p.getUUID());
    }

    /** For tests: where the current package goes. */
    public static Vec3 drop(ServerPlayer p) {
        Job j = JOBS.get(p.getUUID());
        return j == null ? null : j.drop();
    }

    /** Starts a shift (or ends it). Returns what to tell you. */
    public static String start(ServerPlayer p) {
        if (working(p)) {
            JOBS.remove(p.getUUID());
            SHIFT.remove(p.getUUID());
            send(p, null, "", 0);
            return "Clocked off. Nice work today.";
        }
        if (!(p.getVehicle() instanceof CarEntity)) return "Courier jobs need wheels: get in a car first.";
        Traffic.Grid gr = Traffic.grid(p.level().getServer());
        if (gr == null) return "Courier jobs run around the city: build one first.";
        String r = next(p, 0);
        if (r == null) return "No deliveries going from here: drive into the city first.";
        her(p, "A delivery job? I'll navigate!", "Ooh, we're couriers now. I'll hold the package~", "Teamwork! You drive, I'll read the map.");
        return r;
    }

    /** The next job: a shop on a street 50-220 blocks away, with time to get there. */
    static String next(ServerPlayer p, int chain) {
        if (!(p.level() instanceof ServerLevel level)) return null;
        Traffic.Grid gr = Traffic.grid(level.getServer());
        if (gr == null || !Wanted.inCity(gr, p)) return null;
        double y = gr.g() + 1;
        Vec3 best = null;
        for (int tries = 0; tries < 60 && best == null; tries++) {
            int k = R.nextInt(gr.size() + 1), m = R.nextInt(gr.size() + 1), dir = R.nextInt(4);
            if (!Traffic.street(level, gr, k, m, dir)) continue;
            Vec3 a = Traffic.exit(dir, gr.jx(k), gr.jz(m), y), b = Traffic.entry(dir, gr.jx(k + Traffic.DX[dir]), gr.jz(m + Traffic.DZ[dir]), y);
            Vec3 at = a.add(b).scale(0.5);
            double d = Math.hypot(at.x - p.getX(), at.z - p.getZ());
            if (d < (tries < 40 ? 50 : 25) || d > 220) continue;
            best = at;
        }
        if (best == null) return null;
        double d = Math.hypot(best.x - p.getX(), best.z - p.getZ());
        int secs = (int) (25 + d / 5);
        String shop = SHOPS[R.nextInt(SHOPS.length)], parcel = PARCELS[R.nextInt(PARCELS.length)];
        JOBS.put(p.getUUID(), new Job(best, shop, level.getGameTime() + secs * 20L, chain));
        SHIFT.remove(p.getUUID());
        send(p, best, shop, secs);
        return "📦 Deliver " + parcel + " to " + shop + ": " + (int) d + "m, " + secs + "s. Follow the pin.";
    }

    private static void send(ServerPlayer p, Vec3 at, String shop, int secs) {
        String data = at == null ? "" : at.x + "|" + at.z + "|📦 " + shop + "|job:" + secs;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Message("__gps__", "", "", data));
    }

    private static void her(ServerPlayer p, String... lines) {
        Entity v = p.getVehicle();
        if (v == null) return;
        for (Entity e : v.getPassengers())
            if (e instanceof GirlFriendEntity g && !(g instanceof FriendEntity)) g.say(lines[g.getRandom().nextInt(lines.length)]);
    }

    public static void tick(MinecraftServer server) {
        if (JOBS.isEmpty() || server.getTickCount() % 5 != 0) return;
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            Job j = JOBS.get(p.getUUID());
            if (j == null || !(p.level() instanceof ServerLevel level)) continue;
            long now = level.getGameTime();
            if (level != server.overworld()) {
                // (the city's in the overworld: no deliveries from the Nether, but the clock still runs)
                if (now <= j.deadline()) continue;
            }
            if (server.getTickCount() % 20 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, j.drop().x, j.drop().y + 1, j.drop().z, 3, 0.6, 0.8, 0.6, 0.01);
            Entity you = p.getVehicle() != null ? p.getVehicle() : p;
            if (level == server.overworld() && Math.hypot(you.getX() - j.drop().x, you.getZ() - j.drop().z) < 7) {
                // delivered!
                JOBS.remove(p.getUUID());
                long left = Math.max(0, j.deadline() - now) / 20;
                int chain = j.chain() + 1;
                int pay = (int) Math.min(9, 2 + left / 8) + (chain % 3 == 0 ? 3 : 0);
                ItemStack em = new ItemStack(Items.EMERALD, pay);
                if (!p.getInventory().add(em)) p.spawnAtLocation(level, em);
                delivered++;
                lastPay = pay;
                level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1f, 1.4f);
                level.playSound(null, p.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 0.8f, 1.1f);
                p.sendSystemMessage(Component.literal("📦 Delivered to " + j.shop() + " with " + left + "s to spare: +" + pay + " emeralds"
                    + (chain % 3 == 0 ? " (streak bonus!)" : "") + ". Next job coming up... (/girlfriend job to clock off)").withColor(0x8CF5A0));
                her(p, "Delivered! We make a great team.", "Ding dong, delivery~ They loved it.", "Tip money! Dinner's on you tonight~",
                    chain >= 3 ? "Three in a row! We're the best couriers in town." : "Next one! Go go go~");
                send(p, null, "", 0);
                SHIFT.put(p.getUUID(), chain);
                com.beckytidus.girlfriendmod.util.Later.run(60, () -> {
                    if (!SHIFT.containsKey(p.getUUID()) || p.isRemoved()) return;
                    String r = next(p, chain);
                    if (r == null) {
                        SHIFT.remove(p.getUUID());
                        p.sendSystemMessage(Component.literal("📦 No more deliveries out here: shift over.").withColor(0xFF7EB6));
                    } else p.sendSystemMessage(Component.literal(r).withColor(0xFFE08A));
                });
            } else if (now > j.deadline()) {
                JOBS.remove(p.getUUID());
                failed++;
                send(p, null, "", 0);
                p.sendSystemMessage(Component.literal("📦 Too late: " + j.shop() + " cancelled the order. (/girlfriend job for another)").withColor(0xFF7EB6));
                her(p, "Aww, so close. Next time!", "They cancelled? Rude. We were almost there!", "It's okay, I still think you're a great driver.");
            }
        }
    }

    /** For tests: the clock runs out now. */
    public static void rush(ServerPlayer p) {
        Job j = JOBS.get(p.getUUID());
        if (j != null) JOBS.put(p.getUUID(), new Job(j.drop(), j.shop(), p.level().getGameTime() - 1, j.chain()));
    }

    /** The spot as a block (tests). */
    public static BlockPos dropBlock(ServerPlayer p) {
        Vec3 d = drop(p);
        return d == null ? null : BlockPos.containing(d);
    }
}
