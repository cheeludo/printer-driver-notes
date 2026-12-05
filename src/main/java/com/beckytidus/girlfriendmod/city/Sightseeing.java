package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhonePayloads;
import com.beckytidus.girlfriendmod.anim.Emotes;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The World Tour's photo spots, on the server side. Ring the bell on a spot's camera and you two are put on the spot
 * side by side, facing the camera, the landmark behind you; she strikes a pose and says something about the place;
 * your game takes the picture from the camera and it goes in your phone's Pics as a postcard ({@code ScenicPhoto}).
 * Every spot you've had a picture at is stamped in your passport ({@code /girlfriend passport}).
 */
public final class Sightseeing {
    /** A spot in a built city. */
    public record At(WorldTour.City city, WorldTour.Spot spot, BlockPos origin) {
        public int y() {
            return origin.getY() + spot.dy();
        }

        /** Where the bell is: on top of the camera's tripod. */
        public BlockPos bell() {
            int[] c = spot.camera(WorldTour.CAMERA_DIST);
            return new BlockPos(origin.getX() + c[0], y() + 3, origin.getZ() + c[1]);
        }

        /** The middle of the square you stand on (your feet). */
        public Vec3 stand() {
            return new Vec3(origin.getX() + spot.x() + 0.5, y() + 1, origin.getZ() + spot.z() + 0.5);
        }

        public String key() {
            return city.id() + "/" + spot.name();
        }
    }

    /** One photo being taken: she's held in her place until the picture's done. */
    private record Hold(UUID gf, Vec3 at, float yaw, int[] ticks) {
    }

    private static List<At> cache;
    private static Path cacheRoot;
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    /**
     * She stays on the spot for the picture as long as your game may wait to take it (it waits until everything is
     * drawn: up to a minute on a slow machine), or until you walk off.
     */
    static final int HOLD_TICKS = 2 * 600 + 60; // (ScenicPhoto.MAX_WAIT is 600; that class is only in your game)
    /** For tests: the last spot rung, and how it went. */
    public static volatile String lastRing = "";
    public static volatile Vec3 lastCamera, lastTarget;

    /** The picture's lens: this far in front of you (just in front of the tripod, so the tripod isn't in it), this high above your feet. */
    public static final double LENS_DIST = 6.5, LENS_UP = 1.7, AIM_UP = 3.2;

    private static final String[] POSES_LINES = {
        "*leans her head on your shoulder* Okay, smile~",
        "*arm around your waist* Get the {place} in!",
        "*peace sign* Say cheese!",
        "*kisses your cheek right as it clicks* Hehe, gotcha~",
        "*hugs your arm* This one's going on my wall.",
        "*stands on her tiptoes* Is my hair okay? ...take it!",
        "*points behind us* Make sure it's all in the picture!",
        "*laughs* You blinked, I know you did~",
    };

    private Sightseeing() {
    }

    /** Forget the cached spots (a city was just built). */
    public static String lastRung() {
        return lastRing;
    }

    public static synchronized void forgetAll() {
        cache = null;
    }

    /** Every spot in every city you've built. */
    public static synchronized List<At> all(MinecraftServer server) {
        Path root = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        if (cache != null && root.equals(cacheRoot)) return cache;
        cacheRoot = root;
        List<At> out = new ArrayList<>();
        for (WorldTour.City c : WorldTour.CITIES) {
            BlockPos o = Districts.origin(server, c.id());
            if (o == null) continue;
            for (WorldTour.Spot s : c.spots()) out.add(new At(c, s, o));
        }
        cache = out;
        return out;
    }

    public static At atBell(MinecraftServer server, BlockPos bell) {
        for (At a : all(server)) if (a.bell().equals(bell)) return a;
        return null;
    }

    /** A bell was rung: if it's a photo spot's, takes the picture. */
    public static boolean bell(ServerPlayer p, BlockPos pos) {
        At a = atBell(p.level().getServer(), pos);
        if (a == null) return false;
        take(p, a);
        return true;
    }

    /** Puts you two on the spot and has your game take the picture. */
    public static void take(ServerPlayer p, At a) {
        ServerLevel level = (ServerLevel) p.level();
        level.playSound(null, a.bell(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.5f, 1.8f);
        float face = a.spot().yaw();
        double r = Math.toRadians(face);
        // side by side, across the square (the camera sees you on the left, her on the right)
        Vec3 side = new Vec3(Math.cos(r), 0, Math.sin(r)).scale(0.55);
        Vec3 mid = a.stand();
        Vec3 you = mid.subtract(side), her = mid.add(side);
        p.teleportTo(level, you.x, you.y, you.z, Set.of(), face, -4, true);
        GirlFriendEntity gf = herNear(level, p);
        String place = a.city().place();
        if (gf != null) {
            gf.stopRiding();
            gf.getNavigation().stop();
            gf.teleportTo(her.x, her.y, her.z);
            gf.setYRot(face);
            gf.setYHeadRot(face);
            gf.setYBodyRot(face);
            HOLDS.put(p.getUUID(), new Hold(gf.getUUID(), her, face, new int[]{HOLD_TICKS}));
            int[] poses = {Emotes.HAPPY, Emotes.LEAN, Emotes.KISS, Emotes.CHEER, Emotes.WAVE, Emotes.GIGGLE};
            gf.triggerEmote(poses[gf.getRandom().nextInt(poses.length)], 60);
            gf.setExpression(gf.getRandom().nextBoolean() ? GirlFriendEntity.FACE_WINK : GirlFriendEntity.FACE_BLUSH, 80);
            gf.say(POSES_LINES[gf.getRandom().nextInt(POSES_LINES.length)].replace("{place}", a.spot().name().toLowerCase(Locale.ROOT)));
        }
        // the lens: just in front of the tripod, looking at the two of you and a little up (the landmark behind)
        Vec3 lens = mid.add(Vec3.directionFromRotation(0, face).scale(LENS_DIST)).add(0, LENS_UP, 0);
        Vec3 aim = mid.add(0, AIM_UP, 0);
        lastCamera = lens;
        lastTarget = aim;
        String cam = String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f", lens.x, lens.y, lens.z, aim.x, aim.y, aim.z);
        String caption = "📍 " + a.spot().name() + ", " + place;
        ServerPlayNetworking.send(p, new PhonePayloads.Message("__scenic__", caption, cam, (gf == null ? "solo" : "with:" + gf.getId())
            + String.format(Locale.ROOT, "@%.2f,%.2f", mid.x, mid.z)));
        boolean first = stamp(p, a);
        int have = stamps(p).size(), total = WorldTour.spotCount();
        lastRing = a.key() + " her=" + (gf != null) + " first=" + first;
        if (first) {
            p.sendSystemMessage(Component.literal("📸 " + a.spot().name() + " (" + place + "): stamped in your passport, " + have + "/" + total + " spots.").withColor(0xFF8FD3FF));
            if (gf != null) {
                gf.addAffection(1);
                if (cityCount(p, a.city()) == 1) gf.life().diary("We went to " + place + " today! Our first picture there: " + a.spot().name() + ".");
            }
        }
        GirlfriendMod.LOGGER.info("[sightseeing] {} at {} (her={}, first={})", p.getName().getString(), a.key(), gf != null, first);
    }

    /** Yours, the nearest within 256 (if you ran on ahead, she comes over for the picture). */
    private static GirlFriendEntity herNear(ServerLevel level, ServerPlayer p) {
        // (every one of yours in the world, not just a box round you: one that was just moved here isn't always in the box's lists yet)
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, p.getBoundingBox().inflate(256),
            g -> !(g instanceof FriendEntity) && !g.isRemoved() && p.getUUID().equals(g.getOwnerUUID())))
            if (g.distanceToSqr(p) < 256 * 256 && (best == null || g.distanceToSqr(p) < best.distanceToSqr(p))) best = g;
        return best;
    }

    /** Keeps her in her place while the picture is taken. */
    public static void tick(MinecraftServer server) {
        if (HOLDS.isEmpty()) return;
        HOLDS.entrySet().removeIf(e -> {
            Hold h = e.getValue();
            if (--h.ticks()[0] <= 0) return true;
            // (you walked off: the picture's been taken, she's free again)
            var you = server.getPlayerList().getPlayer(e.getKey());
            if (you == null || (h.ticks()[0] < HOLD_TICKS - 100 && you.position().distanceToSqr(h.at()) > 4 * 4)) return true;
            for (ServerLevel l : server.getAllLevels()) {
                if (l.getEntity(h.gf()) instanceof GirlFriendEntity g) {
                    g.getNavigation().stop();
                    if (g.position().distanceToSqr(h.at()) > 0.04) g.teleportTo(h.at().x, h.at().y, h.at().z);
                    g.setYRot(h.yaw());
                    g.setYBodyRot(h.yaw());
                    g.setYHeadRot(h.yaw());
                    return false;
                }
            }
            return true;
        });
    }

    // ---------------------------------------------------------------- the passport

    private static Path passportFile(ServerPlayer p) {
        return p.level().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_passport_" + p.getUUID() + ".txt");
    }

    /** The spots you've had a picture at ("city/spot"). */
    public static Set<String> stamps(ServerPlayer p) {
        Set<String> out = new LinkedHashSet<>();
        try {
            Path f = passportFile(p);
            if (Files.exists(f)) for (String l : Files.readAllLines(f)) if (!l.isBlank()) out.add(l.trim());
        } catch (Exception ignored) {
        }
        return out;
    }

    private static boolean stamp(ServerPlayer p, At a) {
        Set<String> s = stamps(p);
        if (!s.add(a.key())) return false;
        try {
            Files.write(passportFile(p), s);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("[sightseeing] could not save the passport", e);
        }
        return true;
    }

    private static int cityCount(ServerPlayer p, WorldTour.City c) {
        int n = 0;
        for (String k : stamps(p)) if (k.startsWith(c.id() + "/")) n++;
        return n;
    }

    /** Your passport, in chat: every city, how many of its spots you've been pictured at, and which are left. */
    public static void passport(ServerPlayer p) {
        Set<String> have = stamps(p);
        MinecraftServer server = p.level().getServer();
        p.sendSystemMessage(Component.literal("🛂 Passport: " + have.size() + "/" + WorldTour.spotCount() + " photo spots").withColor(0xFF8FD3FF));
        for (WorldTour.City c : WorldTour.CITIES) {
            int n = 0;
            List<String> left = new ArrayList<>();
            for (WorldTour.Spot s : c.spots()) {
                if (have.contains(c.id() + "/" + s.name())) n++;
                else left.add(s.name());
            }
            boolean built = Districts.origin(server, c.id()) != null;
            String line = c.label() + "  " + n + "/" + c.spots().size() + (n == c.spots().size() ? "  ✔ all done" : built ? "  (still: " + String.join(", ", left) + ")" : "  (not built yet: K, Districts)");
            p.sendSystemMessage(Component.literal(line).withColor(n == c.spots().size() ? 0xFF8BE08B : built ? 0xFFE6E6E6 : 0xFF9A9A9A));
        }
    }
}
