package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.command.GirlFriendCommand;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.Closeness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Playing at the sports park. Throw a ball (a snowball) into a football goal, down through a basketball rim, into a
 * hockey net, over the crossbar between the uprights, or through the strike zone from the mound; shoot arrows at the
 * archery targets; run a lap of the 400 m track or swim a length of the 50 m pool against the clock. She cheers for
 * you. On the ice, she takes your hand and skates with you. Ring the bell at any field for balls (or arrows, at the range).
 */
public final class Sports {
    /** A place to score: the sport, what it's called, the box a ball has to pass through, and whether it has to be falling. */
    public record Target(String sport, String call, AABB box, boolean downward) {
    }

    /** Your day's tally and records. */
    public static final class Card {
        public final Map<String, Integer> scored = new HashMap<>();
        public int strikes, archery, laps, lengths;
        public double bestLap, bestLength;
        int lapState;
        long lapStart, swimStart = -1;
        double lastX = Double.NaN, lastZ = Double.NaN;
        public boolean onIce;
        /** When you stepped onto the ice (she has a few seconds to take your hand, if she was busy right then). */
        public long iceSince = -1;

        int add(String sport) {
            return scored.merge(sport, 1, Integer::sum);
        }
    }

    private static final Map<UUID, Card> CARDS = new HashMap<>();
    private static final Map<Integer, Vec3> LAST = new HashMap<>();
    private static final Set<Integer> DONE = new HashSet<>();
    private static List<Target> targets = List.of();
    private static BlockPos origin;
    private static long checkedAt = -1000;
    /** For the tests. */
    public static int goals, skates;
    public static String lastCall = "", lastCheer = "";

    private Sports() {
    }

    public static void forgetAll() {
        CARDS.clear();
        LAST.clear();
        DONE.clear();
        targets = List.of();
        origin = null;
        checkedAt = -1000;
    }

    public static Card card(ServerPlayer p) {
        return CARDS.computeIfAbsent(p.getUUID(), u -> new Card());
    }

    private static void refresh(MinecraftServer server) {
        if (server.getTickCount() - checkedAt < 200) return;
        checkedAt = server.getTickCount();
        origin = Districts.origin(server, "sports");
        targets = origin == null ? List.of() : SportsPark.targets(origin);
    }

    public static void tick(MinecraftServer server) {
        refresh(server);
        if (origin == null) return;
        ServerLevel level = server.overworld();
        boolean anyone = false;
        AABB park = SportsPark.bounds(origin);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level && park.contains(p.position())) anyone = true;
        if (!anyone) {
            LAST.clear();
            return;
        }
        balls(level, park);
        if (server.getTickCount() % 2 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level && park.contains(p.position())) player(level, p);
    }

    // ---------------------------------------------------------------- balls and arrows

    private static void balls(ServerLevel level, AABB park) {
        Set<Integer> seen = new HashSet<>();
        for (Entity e : level.getEntities((Entity) null, park, e -> e.getType() == EntityTypes.SNOWBALL || e.getType() == EntityTypes.ARROW || e.getType() == EntityTypes.SPECTRAL_ARROW)) {
            int id = e.getId();
            seen.add(id);
            Vec3 now = e.position(), prev = LAST.put(id, now);
            if (prev == null || DONE.contains(id)) continue;
            ServerPlayer owner = e instanceof TraceableEntity t && t.getOwner() instanceof ServerPlayer sp ? sp : null;
            if (owner == null) continue;
            if (e.getType() != EntityTypes.SNOWBALL) {
                // an arrow that has stopped: in a target?
                if (now.distanceToSqr(prev) < 1.0E-4 && hitTarget(level, now)) {
                    DONE.add(id);
                    int lx = (int) Math.floor(now.x) - origin.getX() - SportsPark.ARCH_X;
                    int pts = lx >= 65 ? 40 : lx >= 45 ? 20 : lx >= 26 ? 10 : 5;
                    Card c = card(owner);
                    c.archery += pts;
                    goals++;
                    lastCall = "Bullseye! +" + pts;
                    owner.sendSystemMessage(Component.literal("🏹 Hit at " + Math.max(lx, 0) + " m! +" + pts + " (" + c.archery + " points today)").withColor(0xFFE8C86A), true);
                    cheer(owner, "archery", pts >= 20);
                }
                continue;
            }
            Vec3 next = now.add(e.getDeltaMovement());
            for (Target t : targets) {
                if (t.downward && now.y >= prev.y && e.getDeltaMovement().y >= 0) continue;
                boolean in = t.box.contains(now) || t.box.clip(prev, now).isPresent();
                if (!in) {
                    // about to go in this tick (a ball that hits the net goes before we'd see it inside): nothing in the way?
                    var entry = t.box.clip(now, next);
                    if (entry.isPresent()) {
                        var block = level.clip(new net.minecraft.world.level.ClipContext(now, entry.get(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, e));
                        in = block.getType() == net.minecraft.world.phys.HitResult.Type.MISS;
                    }
                }
                if (!in) continue;
                DONE.add(id);
                scored(owner, t);
                break;
            }
        }
        LAST.keySet().retainAll(seen);
        DONE.retainAll(seen);
    }

    private static boolean hitTarget(ServerLevel level, Vec3 at) {
        BlockPos c = BlockPos.containing(at);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos q = c.offset(dx, dy, dz);
            if (level.getBlockState(q).is(Blocks.TARGET) && new AABB(q).inflate(0.35).contains(at)) return true;
        }
        return false;
    }

    /** A score: tell you, count it, and she cheers. */
    public static void scored(ServerPlayer p, Target t) {
        Card c = card(p);
        goals++;
        String call = t.call;
        if (t.sport.equals("baseball")) {
            c.strikes++;
            int k = (c.strikes - 1) % 3 + 1;
            call = k == 3 ? "Strike three! You struck him out!" : "Strike " + k + "!";
            if (k == 3) c.add("baseball");
        } else c.add(t.sport);
        lastCall = call;
        String icon = switch (t.sport) {
            case "soccer" -> "⚽";
            case "basketball" -> "🏀";
            case "hockey" -> "🏒";
            case "football" -> "🏈";
            default -> "⚾";
        };
        int n = c.scored.getOrDefault(t.sport, 0);
        p.sendSystemMessage(Component.literal(icon + " " + call + (t.sport.equals("baseball") ? "" : "  (" + n + " today)")).withColor(0xFF7EE8A0), true);
        cheer(p, t.sport, t.sport.equals("baseball") ? call.startsWith("Strike three") : true);
    }

    /** She cheers you on (when she's there to see it). */
    static void cheer(ServerPlayer p, String sport, boolean big) {
        GirlFriendEntity gf = GirlFriendCommand.findMine(p);
        if (gf == null || gf.distanceToSqr(p) > 64 * 64 || gf.isInInteraction()) return;
        if (!big && gf.getRandom().nextInt(3) != 0) return;
        String line = switch (sport) {
            case "soccer" -> gf.pick("GOOOAL! *jumps up and down* Did you see that?! That was MY boyfriend!", "Top corner! Who taught you that?", "*screams* YES! Good boy!", "Again, again! The keeper didn't even move.");
            case "basketball" -> gf.pick("Nothing but net~", "Swish! Okay, show-off.", "*claps* You're so cool when you do that.", "Teach me! No, wait, do it again first.");
            case "hockey" -> gf.pick("*bangs on the glass* GOAL!", "He shoots, he scores~", "My hockey boy! Good boy~");
            case "football" -> gf.pick("It's good! *does a cheerleader kick* ...Don't laugh.", "Three points for my favourite!", "Right between the posts~");
            case "baseball" -> gf.pick("Strikeout! *fist pump* Nobody can hit you!", "That pitch was filthy~", "You've got an arm on you, mister.");
            case "archery" -> gf.pick("Bullseye?! *gasps* You're like a prince in a movie.", "Okay, that was really hot.", "Robin Hood who? Good boy~");
            case "track" -> gf.pick("*runs up and hugs you* You're so fast!", "That was a great lap! You're all sweaty though. *hugs you anyway*", "I timed you too! ...I forgot to press start. You were amazing, though.");
            case "pool" -> gf.pick("*holds out a towel* Fifty metres! Like an Olympic swimmer.", "You swim so nicely. Good boy~", "Race me next time? I'll lose, but race me.");
            default -> gf.pick("Yay!", "That's my boy!");
        };
        lastCheer = line;
        gf.say(line);
        gf.triggerEmote(Emotes.CHEER, 40);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 60);
    }

    // ---------------------------------------------------------------- on foot: the track, the pool, the ice

    private static void player(ServerLevel level, ServerPlayer p) {
        Card c = card(p);
        double lx = p.getX() - origin.getX(), lz = p.getZ() - origin.getZ();
        long now = level.getGameTime();
        // the track: start/finish at the end of the home straight (the south side, running east)
        double fx = SportsPark.SCX + Math.floor(SportsPark.TRACK_L) + 0.5;
        double off = SportsPark.trackOffset(lx, lz);
        boolean onTrack = off >= -0.5 && off <= SportsPark.LANES + 0.5 && p.getY() < origin.getY() + 3;
        if (onTrack && !Double.isNaN(c.lastX)) {
            boolean crossFinish = lz > SportsPark.SCZ && c.lastX < fx && lx >= fx && lx - c.lastX < 4;
            boolean crossBack = lz < SportsPark.SCZ && c.lastX > SportsPark.SCX && lx <= SportsPark.SCX && c.lastX - lx < 4;
            if (crossBack && c.lapState == 1) c.lapState = 2;
            if (crossFinish) {
                if (c.lapState == 2) lap(p, c, (now - c.lapStart) / 20.0);
                c.lapState = 1;
                c.lapStart = now;
                if (c.laps == 0 && c.lapState == 1) p.sendSystemMessage(Component.literal("⏱ Lap started: once round the track and back over the line.").withColor(0xFFB8A9BE), true);
            }
        }
        c.lastX = lx;
        c.lastZ = lz;
        // the pool: from the west wall to the east wall, in the water all the way
        AABB pool = SportsPark.pool(origin);
        if (p.isInWater() && pool.contains(p.position())) {
            if (lx < SportsPark.POOL_X + 1.6) c.swimStart = now;
            else if (c.swimStart >= 0 && lx > SportsPark.POOL_X + SportsPark.POOL_W - 1.6) {
                swum(p, c, (now - c.swimStart) / 20.0);
                c.swimStart = -1;
            }
        } else c.swimStart = -1;
        // the ice: she skates with you, hand in hand
        boolean onIce = SportsPark.rink(origin).contains(p.position()) && level.getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ())).is(Blocks.ICE);
        GirlFriendEntity gf = GirlFriendCommand.findMine(p);
        if (onIce) {
            p.addEffect(new MobEffectInstance(MobEffects.SPEED, 12, 0, true, false));
            if (gf != null && !gf.isInInteraction() && gf.distanceToSqr(p) < 20 * 20) { // (at the rink with you, even a little way back)
                if (gf.getCloseness() == Closeness.HAND && gf.getClosenessPartner() == p.getId()) {
                    gf.setCloseness(Closeness.SKATE, p.getId());
                    skates++;
                } else if ((!c.onIce || now - c.iceSince < 100) && gf.getCloseness() == Closeness.NONE && !gf.isSulking()) {
                    if (gf.distanceToSqr(p) > 5 * 5) {
                        // a few blocks behind you: she skates over to you first (the moment to take your hand waits for her);
                        // told to wait, or sitting down, she stays put
                        if (gf.isFollowingOwner() && !gf.isSitting()) {
                            if (now % 10 == 0 || gf.getNavigation().isDone()) gf.getNavigation().moveTo(p, 1.3);
                            if (c.iceSince != -1000) c.iceSince = now;
                        }
                    } else if (Closeness.start(gf, p, Closeness.SKATE) == null) {
                        skates++;
                        c.iceSince = -1000; // (once she's skated with you, letting go on the ice is up to you)
                    }
                }
            }
        } else if (gf != null && gf.getCloseness() == Closeness.SKATE && gf.getClosenessPartner() == p.getId()) {
            gf.setCloseness(Closeness.HAND, p.getId()); // off the ice: still holding hands
        }
        if (onIce && !c.onIce && c.iceSince != -1000) c.iceSince = now;
        if (!onIce) c.iceSince = -1;
        c.onIce = onIce;
    }

    private static void lap(ServerPlayer p, Card c, double secs) {
        if (secs < 10) return;
        c.laps++;
        boolean best = c.bestLap == 0 || secs < c.bestLap;
        if (best) c.bestLap = secs;
        lastCall = String.format(Locale.ROOT, "Lap %.1f s", secs);
        p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "⏱ 400 m in %.1f s%s", secs, best ? "  (your best!)" : "  (best %.1f s)".formatted(c.bestLap))).withColor(0xFFE8C86A));
        cheer(p, "track", true);
    }

    private static void swum(ServerPlayer p, Card c, double secs) {
        if (secs < 3) return;
        c.lengths++;
        boolean best = c.bestLength == 0 || secs < c.bestLength;
        if (best) c.bestLength = secs;
        lastCall = String.format(Locale.ROOT, "50 m %.1f s", secs);
        p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "🏊 50 m in %.1f s%s", secs, best ? "  (your best!)" : "")).withColor(0xFF58C8F0));
        cheer(p, "pool", true);
    }

    // ---------------------------------------------------------------- kit and the scoreboard

    /** Ringing a bell in the park: balls (arrows and a bow at the range, pucks at the rink). True if it was ours. */
    public static boolean bell(ServerPlayer p, BlockPos at) {
        MinecraftServer server = p.level().getServer();
        refresh(server);
        if (origin == null || !SportsPark.bounds(origin).contains(Vec3.atCenterOf(at))) return false;
        if (SportsPark.archery(origin).contains(Vec3.atCenterOf(at))) {
            if (!p.getInventory().contains(new ItemStack(Items.BOW))) give(p, new ItemStack(Items.BOW));
            give(p, new ItemStack(Items.ARROW, 32));
            p.sendSystemMessage(Component.literal("🏹 A bow and 32 arrows. Targets at 18, 30, 50 and 70 m: 5, 10, 20 and 40 points.").withColor(0xFFE8C86A));
            return true;
        }
        boolean rink = new AABB(origin.getX() + SportsPark.ARENA_X0, origin.getY(), origin.getZ() + SportsPark.ARENA_Z0,
            origin.getX() + SportsPark.ARENA_X1, origin.getY() + 16, origin.getZ() + SportsPark.ARENA_Z1).contains(Vec3.atCenterOf(at));
        ItemStack balls = new ItemStack(Items.SNOWBALL, 16);
        balls.set(DataComponents.CUSTOM_NAME, Component.literal(rink ? "Puck" : "Ball"));
        give(p, balls);
        p.sendSystemMessage(Component.literal(rink ? "🏒 Skates on, 16 pucks. Shoot them into the nets; hold her hand on the ice."
            : "⚽ 16 balls. Throw them into a goal, through a hoop, between the uprights, or pitch strikes from the mound.").withColor(0xFF7EE8A0));
        return true;
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    /** Your scores, in chat. */
    public static void summary(ServerPlayer p) {
        Card c = card(p);
        p.sendSystemMessage(Component.literal("🏟 Today at the sports park").withColor(0xFF7EE8A0));
        String[][] rows = {{"soccer", "⚽ Goals"}, {"basketball", "🏀 Baskets"}, {"hockey", "🏒 Hockey goals"}, {"football", "🏈 Field goals"}, {"baseball", "⚾ Strikeouts"}};
        StringBuilder sb = new StringBuilder();
        for (String[] r : rows) sb.append(r[1]).append(' ').append(c.scored.getOrDefault(r[0], 0)).append("   ");
        p.sendSystemMessage(Component.literal(sb.toString().trim()));
        p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "🏹 Archery %d pts   ⏱ Laps %d%s   🏊 Lengths %d%s", c.archery, c.laps,
            c.bestLap > 0 ? String.format(Locale.ROOT, " (best %.1f s)", c.bestLap) : "", c.lengths,
            c.bestLength > 0 ? String.format(Locale.ROOT, " (best %.1f s)", c.bestLength) : "")));
        if (Districts.origin(p.level().getServer(), "sports") == null)
            p.sendSystemMessage(Component.literal("No sports park yet: build one from the travel menu (K).").withColor(0xFFB8A9BE));
        else p.sendSystemMessage(Component.literal("Ring the bell at any field for balls.").withColor(0xFFB8A9BE));
    }
}
