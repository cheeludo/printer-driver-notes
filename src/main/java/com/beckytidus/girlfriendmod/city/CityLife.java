package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Life in the city, women only: girls out for the evening at the casino and the bar, a bartender, and girls walking
 * the streets when you're downtown. Now and then one walks up to you and flirts. If your girlfriend is with you she
 * steps right in, tells her you're taken, and gets a little jealous (and a lot clingy) afterwards.
 */
public final class CityLife {
    /** What the world folder remembers about the city: where it is, the casino floor and the bar. */
    public record Place(String dim, int x0, int z0, int span, int ground, BlockPos casino, BlockPos bar) {
        boolean inCity(double x, double z) {
            return span > 0 && x >= x0 && x < x0 + span && z >= z0 && z < z0 + span;
        }
    }

    private static Place place;
    private static Path placeFile;
    public static final int PATRONS = 6, PASSERSBY = 4;

    private CityLife() {
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_city.txt");
    }

    public static Place place(MinecraftServer server) {
        Path f = file(server);
        if (!f.equals(placeFile)) {
            placeFile = f;
            place = null;
            try {
                String[] p = Files.readString(f).trim().split("\\s+");
                place = new Place(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                    p[5].equals("-") ? null : new BlockPos(Integer.parseInt(p[5]), Integer.parseInt(p[6]), Integer.parseInt(p[7])),
                    p.length > 8 && !p[8].equals("-") ? new BlockPos(Integer.parseInt(p[8]), Integer.parseInt(p[9]), Integer.parseInt(p[10])) : null);
            } catch (Exception ignored) {
            }
        }
        return place;
    }

    public static void save(ServerLevel level, int x0, int z0, int span, int ground, BlockPos casino, BlockPos bar) {
        Place old = place(level.getServer());
        if (casino == null && old != null) {
            casino = old.casino();
            bar = old.bar();
        }
        if (span == 0 && old != null && old.span() > 0) { // a lone casino doesn't forget the city
            x0 = old.x0();
            z0 = old.z0();
            span = old.span();
            ground = old.ground();
        }
        place = new Place(level.dimension().toString(), x0, z0, span, ground, casino, bar);
        String c = casino == null ? "- - -" : casino.getX() + " " + casino.getY() + " " + casino.getZ();
        String b = bar == null ? "- - -" : bar.getX() + " " + bar.getY() + " " + bar.getZ();
        try {
            Files.writeString(file(level.getServer()), place.dim().replace(' ', '_') + " " + x0 + " " + z0 + " " + span + " " + ground + " " + c + " " + b);
        } catch (Exception ignored) {
        }
    }

    // ---------------------------------------------------------------- filling the casino and the streets

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 7) return;
        Place p = place(server);
        if (p == null) return;
        for (ServerPlayer pl : server.getPlayerList().getPlayers()) {
            if (!(pl.level() instanceof ServerLevel level) || !level.dimension().toString().replace(' ', '_').equals(p.dim())) continue;
            if (p.casino() != null && pl.distanceToSqr(p.casino().getX(), p.casino().getY(), p.casino().getZ()) < 40 * 40) fillCasino(level, p);
            else if (p.inCity(pl.getX(), pl.getZ()) && pl.getY() < p.ground() + 8) fillStreets(level, pl, p);
            flirts(level, pl);
        }
    }

    private static List<FriendEntity> strangers(ServerLevel level, BlockPos around, double r, int role) {
        return level.getEntitiesOfClass(FriendEntity.class, new net.minecraft.world.phys.AABB(around).inflate(r), f -> f.role() == role);
    }

    public static void fillCasino(ServerLevel level, Place p) {
        BlockPos c = p.casino();
        var rnd = level.getRandom();
        if (p.bar() != null && strangers(level, c, 24, FriendEntity.BARTENDER).isEmpty())
            FriendEntity.stranger(level, p.bar(), p.bar(), FriendEntity.BARTENDER, 0);
        int have = strangers(level, c, 24, FriendEntity.PATRON).size();
        for (int i = have; i < PATRONS; i++) {
            BlockPos at = c.offset(rnd.nextInt(15) - 7, 0, rnd.nextInt(13) - 6);
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir()) at = c;
            FriendEntity.stranger(level, at, c, FriendEntity.PATRON, 9);
        }
    }

    static void fillStreets(ServerLevel level, ServerPlayer pl, Place p) {
        var rnd = level.getRandom();
        int have = strangers(level, pl.blockPosition(), 40, FriendEntity.PASSERBY).size();
        for (int i = have; i < PASSERSBY && i < have + 1; i++) {
            // somewhere on a street 14 - 30 blocks away, out of the way of where you're looking
            for (int tries = 0; tries < 12; tries++) {
                double a = rnd.nextDouble() * Math.PI * 2, d = 14 + rnd.nextDouble() * 16;
                int x = (int) Math.floor(pl.getX() + Math.cos(a) * d), z = (int) Math.floor(pl.getZ() + Math.sin(a) * d);
                if (!p.inCity(x, z)) continue;
                BlockPos ground = new BlockPos(x, p.ground(), z);
                String under = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(ground).getBlock()).getPath();
                if (!(under.equals("smooth_stone") || under.equals("polished_andesite") || under.equals("polished_diorite") || under.equals("dirt_path"))) continue;
                if (!level.getBlockState(ground.above()).isAir() || !level.getBlockState(ground.above(2)).isAir()) continue;
                FriendEntity.stranger(level, ground.above(), ground.above(), FriendEntity.PASSERBY, 14);
                break;
            }
        }
    }

    // ---------------------------------------------------------------- flirting, and her shutting it down

    private static final class Flirt {
        UUID girl, gf;
        int stage, ticks;
    }

    private static final Map<UUID, Flirt> FLIRTS = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    /** For the tests: how the last flirt went ("started", "shut down", "left"). */
    public static String lastFlirt = "";
    public static int flirtsShutDown;

    private static final String[] FLIRT = {
        "Hey there~ I haven't seen you around here before. Buy a girl a drink?",
        "Is this seat taken? ...Or is that seat taken? *smiles*",
        "You've got a really nice smile, you know that?",
        "Feeling lucky tonight? Because I think I just got lucky~",
        "Hi! I'm {her}. You look like you'd be fun to play blackjack with.",
        "Nice outfit. Did you dress up just for me?",
        "Come dance with me? Just one song~",
        "I couldn't help noticing you from across the room. Hi~",
        "You come here often? I could get used to seeing you.",
        "Want to split a basket of fries and tell me about yourself?"};
    private static final String[] SHUT_DOWN = {
        "*steps between you two* Hi. He's taken. Very taken. By me.",
        "Excuse me? That's MY boyfriend you're smiling at. Bye now~",
        "*loops her arm through yours* Sorry, sweetie, he's spoken for.",
        "Oh no no no. *grabs your hand* He's mine. Go find your own~",
        "*crosses her arms* Nice try. He already has the best girlfriend in this city.",
        "Hiii, I'm the girlfriend. *smiles way too sweetly* Was there something you needed?",
        "*pulls you close* Mine. Thank you for understanding~",
        "Cute line. He's not interested. Right, {pet}? *squeezes your hand hard*"};
    private static final String[] RETREAT = {
        "Oh! Sorry, I didn't know. You two are cute together~",
        "Okay, okay! Message received. Have a nice night!",
        "Lucky girl. Bye~",
        "Whoops. My bad! *waves and backs away*",
        "Didn't mean anything by it! Enjoy your evening, you two."};
    private static final String[] AFTER = {
        "*still holding your arm* ...You weren't going to say yes, right? Good. ♥",
        "Hmph. Girls around here have no shame. You're mine, okay? Say it.",
        "*pouts* I'm not jealous. I'm just... standing really close to you now. For a while.",
        "Sorry, I got a little territorial. But you ARE mine~ *kisses your cheek*",
        "Next time someone flirts with you, just point at me. I'll handle it.",
        "*hugs your arm tighter* Nobody gets to look at you like that except me.",
        "Ugh. She was pretty, too. ...You think I'm prettier, right? Right?"};

    private static String fill(String line, FriendEntity girl, GirlFriendEntity gf) {
        return line.replace("{her}", girl.getDisplayNameForChat()).replace("{pet}", gf != null ? gf.petName() : "babe");
    }

    static void flirts(ServerLevel level, ServerPlayer pl) {
        Flirt f = FLIRTS.get(pl.getUUID());
        if (f == null) {
            long now = level.getGameTime();
            Long next = NEXT.get(pl.getUUID());
            if (next == null) {
                NEXT.put(pl.getUUID(), now + 400 + level.getRandom().nextInt(600));
                return;
            }
            if (now < next) return;
            GirlFriendEntity gf = herNear(level, pl);
            if (gf == null || gf.isInInteraction()) return;
            FriendEntity girl = null;
            double best = 22 * 22;
            for (FriendEntity c : level.getEntitiesOfClass(FriendEntity.class, pl.getBoundingBox().inflate(22),
                c -> c.role() == FriendEntity.PATRON || c.role() == FriendEntity.PASSERBY)) {
                double d = c.distanceToSqr(pl);
                if (d < best) {
                    best = d;
                    girl = c;
                }
            }
            if (girl == null) return;
            start(pl, girl, gf);
            return;
        }
        step(level, pl, f);
    }

    /** Test hook and the real start: this girl walks up to him. */
    public static void start(ServerPlayer pl, FriendEntity girl, GirlFriendEntity gf) {
        Flirt f = new Flirt();
        f.girl = girl.getUUID();
        f.gf = gf.getUUID();
        f.stage = 1;
        FLIRTS.put(pl.getUUID(), f);
        girl.busyTicks = 600;
        lastFlirt = "started";
    }

    private static GirlFriendEntity herNear(ServerLevel level, ServerPlayer pl) {
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(24),
            g -> !(g instanceof FriendEntity) && pl.getUUID().equals(g.getOwnerUUID()))) return g;
        return null;
    }

    private static void step(ServerLevel level, ServerPlayer pl, Flirt f) {
        FriendEntity girl = level.getEntity(f.girl) instanceof FriendEntity g ? g : null;
        GirlFriendEntity gf = level.getEntity(f.gf) instanceof GirlFriendEntity g ? g : null;
        if (girl == null || gf == null || girl.distanceToSqr(pl) > 40 * 40) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("Flirt called off at stage {}: girl={} gf={}", f.stage, girl != null, gf != null);
            if (!lastFlirt.equals("done")) lastFlirt = "called off";
            end(level, pl);
            return;
        }
        f.ticks += 40;
        girl.busyTicks = 200;
        switch (f.stage) {
            case 1 -> { // she walks up to you
                girl.getNavigation().moveTo(pl, 0.7);
                if (girl.distanceToSqr(pl) < 2.6 * 2.6 || f.ticks > 400) {
                    girl.getNavigation().stop();
                    girl.getLookControl().setLookAt(pl);
                    girl.triggerEmote(Emotes.HAIR_TWIRL, 40);
                    girl.say(fill(FLIRT[level.getRandom().nextInt(FLIRT.length)], girl, gf));
                    f.stage = 2;
                    f.ticks = 0;
                }
            }
            case 2 -> { // your girlfriend notices and comes straight over
                gf.getNavigation().moveTo(pl.getX() + (girl.getX() - pl.getX()) * 0.5, pl.getY(), pl.getZ() + (girl.getZ() - pl.getZ()) * 0.5, 1.0);
                if (f.ticks >= 40 && (gf.distanceToSqr(pl) < 3 * 3 || f.ticks > 160)) {
                    gf.getNavigation().stop();
                    gf.getLookControl().setLookAt(girl);
                    gf.triggerEmote(Emotes.HANDS_HIPS, 50);
                    gf.say(fill(SHUT_DOWN[level.getRandom().nextInt(SHUT_DOWN.length)], girl, gf));
                    gf.life().jealousy().bump(6, "a girl at the " + (CityLife.place(level.getServer()) != null ? "casino" : "city") + " flirted with you");
                    flirtsShutDown++;
                    lastFlirt = "shut down";
                    f.stage = 3;
                    f.ticks = 0;
                }
            }
            case 3 -> { // the other girl backs off
                if (f.ticks >= 40) {
                    girl.getLookControl().setLookAt(gf);
                    girl.triggerEmote(Emotes.WAVE, 30);
                    girl.say(fill(RETREAT[level.getRandom().nextInt(RETREAT.length)], girl, gf));
                    double dx = girl.getX() - pl.getX(), dz = girl.getZ() - pl.getZ(), len = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                    girl.getNavigation().moveTo(girl.getX() + dx / len * 10, girl.getY(), girl.getZ() + dz / len * 10, 0.7);
                    girl.busyTicks = 120;
                    f.stage = 4;
                    f.ticks = 0;
                    lastFlirt = "left";
                }
            }
            default -> { // and she's all yours again (very much so)
                if (f.ticks >= 40) {
                    gf.getLookControl().setLookAt(pl);
                    gf.triggerEmote(Emotes.HUG, 40);
                    level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 5, 0.3, 0.3, 0.3, 0);
                    gf.say(fill(AFTER[level.getRandom().nextInt(AFTER.length)], girl, gf));
                    gf.life().diary("A girl flirted with him tonight. I made it VERY clear he's mine. ...He held my hand the whole way home, though.");
                    end(level, pl);
                    lastFlirt = "done";
                }
            }
        }
    }

    private static void end(ServerLevel level, ServerPlayer pl) {
        FLIRTS.remove(pl.getUUID());
        NEXT.put(pl.getUUID(), level.getGameTime() + 1800 + level.getRandom().nextInt(2400)); // a minute and a half to three and a half
    }
}
