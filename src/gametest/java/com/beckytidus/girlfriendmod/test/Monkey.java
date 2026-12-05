package com.beckytidus.girlfriendmod.test;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.network.GirlfriendActionPayload;
import com.beckytidus.girlfriendmod.util.SceneStage;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The random player ("monkey"): hundreds of random things a player could really do, one after another, with checks after
 * every one. Her menu (the same packets the menu sends), interactions started and answered at random and stopped half
 * way, every item used on her, in the air and on the ground, talking to her, /girlfriend commands, every vehicle got in,
 * driven with random keys and left, walking off, day and night, hitting her, a zombie turning up. Fixed seeds, so a bug
 * it finds comes back the same way.
 *
 * After every step: nothing new in the game log that's an error or an exception (or "An unexpected error occurred"),
 * you're alive and not stuck in a wall, she's there, alive, not stuck in a wall and not lost, an interaction never runs
 * on for minutes, the number of things round you doesn't run away. Each problem is logged as "GF MONKEY BUG" with the
 * step that caused it; the check passes only with none.
 */
final class Monkey {
    private Monkey() {
    }

    /** Steps per seed, and the seeds (GF_MONKEY_SEEDS=1,2,3 to choose others). */
    static final int STEPS = 150;
    static final long[] SEEDS = seeds();

    private static long[] seeds() {
        // "monkey_44" in the list of tests: just that seed
        var named = TestPlan.namedLike("monkey_");
        if (!named.isEmpty()) return named.stream().filter(x -> x.matches("-?\\d+")).mapToLong(Long::parseLong).toArray();
        String s = System.getenv("GF_MONKEY_SEEDS");
        if (s == null || s.isBlank()) return new long[]{11, 22, 33, 44};
        return java.util.Arrays.stream(s.split(",")).map(String::trim).filter(x -> x.matches("-?\\d+")).mapToLong(Long::parseLong).toArray();
    }

    /** Where it plays: open flat ground well away from the stage and the city. */
    static final int AT_X = 1600, AT_Z = -1600;

    /** Things said to her (questions, nonsense, very long, emoji, other languages, numbers). */
    static final String[] SAY = {"hi", "I love you", "what do you want to do?", "are you hungry", "let's go on a date", "you look beautiful",
        "where are we", "I'm sad", "tell me a joke", "do you want to dance", "kiss me", "go home", "wait here", "follow me", "what time is it",
        "asdfghjkl", "?", "!!!!", "❤❤❤", "te quiero", "1234567890", "lol", "can we drive somewhere", "I'm tired", "good night", "good morning",
        "what's your name", "I'm leaving", "never mind", "say something", "x".repeat(240), "let's get married", "I'm sorry", "are you mad at me",
        "take a selfie", "sing for me", "how are you", "the police are after me", "fly the jet", "nice car"};

    /** Her menu buttons that don't need anything else (the same packets her menu sends). */
    static final String[] MENU = {"hug", "kiss", "headpat", "highfive", "dance", "makeout", "follow", "sit", "stare", "zone_job", "wish_skip",
        "gather", "gifts", "dream", "forgive", "date", "date_cancel", "places", "backpack", "homes", "timeline", "diary", "inventory", "wardrobe",
        "call", "follow_far", "interaction_stop"};

    /** /girlfriend commands that are real buttons-without-arguments for a player (nothing that wipes or builds the world). */
    static final String[] COMMANDS = {"girlfriend mood", "girlfriend stats", "girlfriend relationship", "girlfriend scores", "girlfriend where",
        "girlfriend list", "girlfriend phone", "girlfriend map", "girlfriend gps", "girlfriend passport", "girlfriend properties", "girlfriend gifts",
        "girlfriend wanted", "girlfriend horn", "girlfriend call", "girlfriend job", "girlfriend date", "girlfriend limo", "girlfriend privatejet",
        "girlfriend jet", "girlfriend car", "girlfriend letherdrive", "girlfriend fireworks", "girlfriend shop", "girlfriend random",
        "girlfriend fasttravel", "girlfriend travel", "girlfriend go", "girlfriend home", "girlfriend sethome", "girlfriend tour", "girlfriend name Sally",
        "girlfriend interact hug", "girlfriend interact nonsense", "girlfriend figure shape 1.2 1.1", "girlfriend gpsat 10 10", "girlfriend customs paint red",
        "girlfriend race", "girlfriend drift", "girlfriend mommy"};

    /** Items that build whole rooms or houses or need a place picked over several clicks: used rarely. */
    static boolean bigBuild(String id) {
        return id.endsWith("_kit") || id.contains("blueprint") || id.equals("road_planner") || id.equals("area_brush") || id.equals("area_ruler")
            || id.equals("building_chalk");
    }

    /** The girl the checks last found (to tell what happened if she's gone). */
    static GirlFriendEntity lastHer;

    /** What the random player spawned (vehicles, zombies): taken away again now and then and at the end. */
    static final java.util.Set<java.util.UUID> SPAWNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // ---- what the checks found
    static final Map<String, Integer> BUGS = new LinkedHashMap<>();
    static int bugLines;
    private static long logPos;
    private static Path logFile;

    static void bug(long seed, int step, String what, String problem) {
        String key = problem.replaceAll("\\d+(\\.\\d+)?", "#");
        if (key.length() > 160) key = key.substring(0, 160);
        BUGS.merge(key, 1, Integer::sum);
        if (bugLines++ < 400) GirlfriendMod.LOGGER.info("GF MONKEY BUG seed {} step {} ({}): {}", seed, step, what, problem);
    }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("monkey") && TestPlan.namedLike("monkey_").isEmpty()) return;
        logFile = ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("logs").resolve("latest.log"));
        // the log reader must see errors: write one on purpose and look for it
        newLogProblems();
        GirlfriendMod.LOGGER.error("GF MONKEY selftest: an error line the reader must see");
        ctx.waitTicks(5);
        List<String> self = newLogProblems();
        boolean readerWorks = self.stream().anyMatch(l -> l.contains("GF MONKEY selftest"));
        // what it changes for the whole game, put back after (the tests after it once all came out as sky)
        boolean[] settingsWas = settings();
        int chatterWas = com.beckytidus.girlfriendmod.config.GirlfriendConfig.get().chatter;
        double[] youWere = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            return new double[]{pl.getX(), pl.getY(), pl.getZ(), pl.getYRot(), pl.getXRot(), pl.getAbilities().mayfly ? 1 : 0, pl.getAbilities().flying ? 1 : 0};
        });
        int steps = 0;
        for (long seed : SEEDS) steps += runSeed(ctx, sp, seed);
        // found by the random player (seed 44): you die far from where you respawn, and she's put away with her part of
        // the world, left behind. Now she picks up your things and then catches up with you.
        String bailOut = bailOut(ctx, sp);
        String afterDeath = afterDeath(ctx, sp);
        respawnIfDead(ctx, sp);

        sp.getServer().runOnServer(server -> {
            boolean[] now = settings();
            for (int i = 0; i < SETTING_KEYS.length; i++) if (now[i] != settingsWas[i]) com.beckytidus.girlfriendmod.util.ModSettings.toggle(SETTING_KEYS[i]);
            com.beckytidus.girlfriendmod.config.GirlfriendConfig.get().chatter = chatterWas;
            com.beckytidus.girlfriendmod.config.GirlfriendConfig.save();
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) pl.stopRiding();
            // (her rescue as you went down started a hold scene: its camera and buttons stayed up over the next tests'
            // pictures, which all came out as sky)
            var g = her(server);
            if (g != null) {
                if (g.getSession() != null) g.getSession().stop(pl);
                if (g.isPassenger()) g.stopRiding();
                if (g.getCloseness() != 0) com.beckytidus.girlfriendmod.interaction.Closeness.stop(g, pl, false);
            }
            pl.setHealth(pl.getMaxHealth());
            // (back where you were, hovering as you were: it may be up in the air; dying and coming back took the flying
            // away and you once fell to your death right there)
            pl.getAbilities().mayfly = youWere[5] > 0;
            pl.getAbilities().flying = youWere[6] > 0;
            pl.onUpdateAbilities();
            // (and if you weren't flying, on the ground there: the floor you stood on may be gone by now - the last
            // test's grass patch was - and you fell to your death)
            double y = youWere[6] > 0 ? youWere[1] : ground(server.overworld(), net.minecraft.util.Mth.floor(youWere[0]), net.minecraft.util.Mth.floor(youWere[2])).getY();
            pl.teleportTo(server.overworld(), youWere[0], y, youWere[2], java.util.Set.of(), (float) youWere[3], (float) youWere[4], true);
            pl.resetFallDistance();
        });
        ctx.waitTicks(40);
        respawnIfDead(ctx, sp);
        ctx.runOnClient(mc -> {
            if (mc.gui.screen() != null) mc.gui.setScreen(null);
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            try {
                mc.levelRenderer.getClass().getMethod("allChanged").invoke(mc.levelRenderer); // (the whole view drawn afresh, as F3+A)
            } catch (Exception ignored) {
            }
        });
        SceneShots.settle(ctx, 60, 400);
        // and it leaves the game as it found it: no scene running, no screen open, you looking out of your own eyes
        boolean noScene = sp.getServer().computeOnServer(server -> {
            var g = her(server);
            return g == null || (g.getSession() == null && !g.isPassenger() && g.getCloseness() == 0);
        });
        String clean = ctx.computeOnClient(mc -> mc.gui.screen() == null && mc.getCameraEntity() == mc.player
            && mc.options.getCameraType() == net.minecraft.client.CameraType.FIRST_PERSON ? "yes" : "no(screen=" + mc.gui.screen() + " camera=" + mc.getCameraEntity() + ")") + (noScene ? "" : " SCENE STILL RUNNING");
        StringBuilder top = new StringBuilder();
        BUGS.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(30).forEach(e -> top.append("\n  ").append(e.getValue()).append("x ").append(e.getKey()));
        GirlfriendMod.LOGGER.info("GF MONKEY summary: {} distinct problems{}", BUGS.size(), top);
        boolean ok = readerWorks && BUGS.isEmpty() && steps >= STEPS * SEEDS.length * 9 / 10 && afterDeath.startsWith("ok") && clean.equals("yes") && bailOut.startsWith("ok");
        GirlfriendMod.LOGGER.info("GF CHECK monkey seeds={} steps={} logReader={} bugs={} distinct={} afterDeath={} bailOut={} leftClean={} {}", SEEDS.length, steps, readerWorks, bugLines, BUGS.size(), afterDeath, bailOut, clean, ok ? "PASS" : "FAIL");
    }

    /** Chat lines seen in the log since talk() last cleared them, and problems read but not handed out yet. */
    static final List<String> CHAT_SEEN = new ArrayList<>();
    static final List<String> PENDING = new ArrayList<>();

    /** Everything wrong in the log since the last call (including what talk() read meanwhile). */
    static List<String> drainProblems() {
        List<String> out = new ArrayList<>(PENDING);
        PENDING.clear();
        out.addAll(newLogProblems());
        return out;
    }

    /** Dead (on the server or on your screen): Respawn, as a player clicks it, again until you're really back. */
    static void respawnIfDead(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        for (int k = 0; k < 10; k++) {
            boolean dead = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).isDeadOrDying())
                || ctx.computeOnClient(mc -> mc.player == null || mc.player.isDeadOrDying() || mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen);
            if (!dead) return;
            ctx.runOnClient(mc -> {
                if (mc.player != null && (mc.player.isDeadOrDying() || mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen)) {
                    mc.player.respawn();
                    mc.gui.setScreen(null);
                }
            });
            ctx.waitTicks(20);
        }
    }

    static final String[] SETTING_KEYS = {"show_date_hud", "winter_snow", "summer_heat", "live_video_call", "auto_scenes", "auto_outfits", "city_traffic", "city_police", "planes"};

    static boolean[] settings() {
        var M = com.beckytidus.girlfriendmod.util.ModSettings.class;
        return new boolean[]{com.beckytidus.girlfriendmod.util.ModSettings.showDateHud, com.beckytidus.girlfriendmod.util.ModSettings.winterSnow,
            com.beckytidus.girlfriendmod.util.ModSettings.summerHeat, com.beckytidus.girlfriendmod.util.ModSettings.liveVideoCall,
            com.beckytidus.girlfriendmod.util.ModSettings.autoScenes, com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits,
            com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic, com.beckytidus.girlfriendmod.util.ModSettings.cityPolice,
            com.beckytidus.girlfriendmod.util.ModSettings.planes};
    }

    /**
     * Getting out high up (found by seed 44: a scene started in a private jet in flight and you fell to your death): in
     * each flying thing 60 blocks up, you get out (as a scene starting would take you out): you're set down on the
     * ground below, unhurt.
     */
    static String bailOut(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        StringBuilder out = new StringBuilder();
        boolean ok = true;
        for (String kind : new String[]{"private_jet", "helicopter", "fighter_jet"}) {
            String res = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                ServerLevel lvl = server.overworld();
                if (pl.getVehicle() != null) pl.stopRiding();
                BlockPos g = ground(lvl, AT_X + 40, AT_Z + 40);
                var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", kind));
                Entity v = type.create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (v == null) return "not made";
                v.snapTo(g.getX() + 0.5, g.getY() + 60, g.getZ() + 0.5, 0, 0);
                v.setNoGravity(true);
                SPAWNED.add(v.getUUID());
                lvl.addFreshEntity(v);
                pl.setHealth(pl.getMaxHealth());
                pl.teleportTo(lvl, v.getX(), v.getY(), v.getZ(), java.util.Set.of(), 0, 0, true);
                return pl.startRiding(v, true, true) ? "in" : "not in";
            });
            ctx.waitTicks(10);
            String after = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                pl.stopRiding();
                return "out";
            });
            ctx.waitTicks(60);
            String land = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                BlockPos g = ground(server.overworld(), pl.getBlockX(), pl.getBlockZ());
                String r = "y+" + Math.round(pl.getY() - g.getY()) + " hp=" + pl.getHealth() + (pl.isDeadOrDying() ? " DEAD" : "");
                for (Entity e : server.overworld().getEntities((Entity) null, pl.getBoundingBox().inflate(120), e -> SPAWNED.contains(e.getUUID()))) e.discard();
                return r;
            });
            respawnIfDead(ctx, sp);
            boolean good = res.equals("in") && land.startsWith("y+0 hp=20.0");
            ok &= good;
            out.append(kind).append('[').append(res).append(' ').append(land).append(good ? "" : " BAD").append("] ");
        }
        return (ok ? "ok " : "FAIL ") + out.toString().trim();
    }

    /** You die out at the play spot (her rescue used up first), respawn far away: she gets your things and comes to you. */
    static String afterDeath(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        String set = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            ServerLevel lvl = server.overworld();
            if (pl.getVehicle() != null) pl.stopRiding();
            BlockPos top = ground(lvl, AT_X, AT_Z);
            pl.teleportTo(lvl, AT_X + 0.5, top.getY(), AT_Z + 0.5, java.util.Set.of(), 0, 0, true);
            var g = her(server);
            if (g == null) return "no her";
            if (g.getSession() != null) g.getSession().stop(pl);
            if (g.isPassenger()) g.stopRiding();
            if (g.isSitting()) g.toggleSit();
            g.setFollowingQuiet(true);
            g.teleportTo(AT_X + 2.5, top.getY(), AT_Z + 0.5);
            pl.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            return "ok";
        });
        if (!set.equals("ok")) return set;
        ctx.waitTicks(20);
        int caught0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.interaction.OwnerEvents.caughtUp);
        for (int k = 0; k < 3; k++) {
            boolean dead = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                if (!pl.isDeadOrDying()) pl.hurtServer((ServerLevel) pl.level(), pl.damageSources().lava(), 1000f);
                return pl.isDeadOrDying();
            });
            if (dead) break;
            ctx.waitTicks(12); // (past the moment after a hit when you can't be hurt again)
        }
        ctx.waitTicks(30);
        respawnIfDead(ctx, sp);
        String where = "";
        int t = 0;
        for (; t < 600; t += 20) {
            ctx.waitTicks(20);
            where = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var g = her(server);
                if (g == null) return "gone";
                if (g.level() != pl.level()) return "other world";
                return String.valueOf(Math.round(g.distanceTo(pl)));
            });
            if (where.matches("\\d+") && Integer.parseInt(where) <= 24) break;
        }
        int caught = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.interaction.OwnerEvents.caughtUp) - caught0;
        String spawnDist = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            return String.valueOf(Math.round(Math.hypot(pl.getX() - AT_X, pl.getZ() - AT_Z)));
        });
        boolean ok = where.matches("\\d+") && Integer.parseInt(where) <= 24;
        ctx.takeScreenshot("monkey_after_death");
        return (ok ? "ok" : "FAIL") + "(respawned " + spawnDist + " from where you died, she's " + where + (where.matches("\\d+") ? " away" : "") + " after " + t + " ticks, caughtUp=" + caught + ")";
    }

    /** New lines in the game log since the last look that are errors, exceptions or failed commands. */
    static List<String> newLogProblems() {
        List<String> out = new ArrayList<>();
        try {
            if (logFile == null || !Files.exists(logFile)) return out;
            long size = Files.size(logFile);
            if (size < logPos) logPos = 0;
            if (size == logPos) return out;
            try (var ch = java.nio.channels.FileChannel.open(logFile)) {
                ch.position(logPos);
                var buf = java.nio.ByteBuffer.allocate((int) Math.min(4_000_000, size - logPos));
                while (buf.hasRemaining() && ch.read(buf) > 0) {
                }
                logPos += buf.position();
                String text = new String(buf.array(), 0, buf.position(), java.nio.charset.StandardCharsets.UTF_8);
                for (String line : text.split("\n")) {
                    if (line.contains("[CHAT]")) CHAT_SEEN.add(line);
                    if (line.contains("GF MONKEY BUG") || line.contains("GF CHECK")) continue;
                    boolean bad = line.contains("/ERROR]") || line.contains("An unexpected error occurred")
                        || line.matches("^(?:Caused by: )?[a-z][\\w.$]*(?:Exception|Error)(?::.*)?$")
                        || (line.contains("/WARN]") && (line.contains("Exception") || line.contains("Failed to handle packet") || line.contains("Error executing")));
                    if (bad && !noise(line)) out.add(line.length() > 300 ? line.substring(0, 300) : line);
                }
            }
        } catch (Exception e) {
            out.add("log reader: " + e);
        }
        return out;
    }

    /** Lines the test machine itself always prints (no sound card, no network), not the mod. */
    static boolean noise(String line) {
        return line.contains("OpenAL") || line.contains("Failed to open audio") || line.contains("sound engine") || line.contains("UnknownHostException")
            || line.contains("Failed to fetch") || line.contains("realms") || line.contains("Realms") || line.contains("telemetry")
            || line.contains("Couldn't connect") || line.contains("ConnectException") || line.contains("Failed to verify authentication")
            || line.contains("Yggdrasil") || line.contains("MinecraftSessionService");
    }

    /** The ground at x, z (the chunk loaded first: an unloaded one reads as the bottom of the world). */
    static BlockPos ground(ServerLevel lvl, int x, int z) {
        lvl.getChunk(x >> 4, z >> 4);
        return lvl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
    }

    private static GirlFriendEntity her(MinecraftServer server) {
        var pl = server.getPlayerList().getPlayers().get(0);
        var g = SceneStage.girl();
        if (g == null || g.isRemoved() || !g.isAlive() || g.level() != pl.level()) g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
        return g;
    }

    private static int runSeed(ClientGameTestContext ctx, TestSingleplayerContext sp, long seed) {
        Random r = new Random(seed);
        List<String> interactions = sp.getServer().computeOnServer(server -> new ArrayList<>(new java.util.TreeSet<>(com.beckytidus.girlfriendmod.content.GirlfriendContent.interactions().keySet())));
        List<String> items = sp.getServer().computeOnServer(server -> {
            List<String> l = new ArrayList<>();
            for (var id : BuiltInRegistries.ITEM.keySet()) if (id.getNamespace().equals("girlfriend-mod")) l.add(id.getPath());
            java.util.Collections.sort(l);
            return l;
        });
        List<String> vehicles = List.of("car", "sports_car", "van", "muscle_car", "semi_truck", "tractor", "limo", "gt_race_car", "car_hauler", "widebody", "formula_car", "fighter_jet", "helicopter", "private_jet", "sky_plane");
        // a fresh start: you and her on open ground, both well, she follows
        String setup = sp.getServer().computeOnServer(server -> {
            try {
                SceneStage.stop(server);
                var pl = server.getPlayerList().getPlayers().get(0);
                ServerLevel lvl = server.overworld();
                if (pl.getVehicle() != null) pl.stopRiding();
                BlockPos top = ground(lvl, AT_X, AT_Z);
                pl.teleportTo(lvl, AT_X + 0.5, top.getY(), AT_Z + 0.5, java.util.Set.of(), 0, 0, true);
                pl.setHealth(pl.getMaxHealth());
                pl.getFoodData().setFoodLevel(20);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1000");
                var g = her(server);
                if (g == null) {
                    g = new GirlFriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, lvl);
                    g.snapTo(AT_X + 2.5, top.getY(), AT_Z + 0.5, 0, 0);
                    g.setOwner(pl);
                    g.setPlayerCustomName("Sally");
                    lvl.addFreshEntity(g);
                }
                if (g.getSession() != null) g.getSession().stop(pl);
                if (g.getVehicle() != null) g.stopRiding();
                g.setOwner(pl);
                g.setNoAi(false);
                if (g.isSitting()) g.toggleSit();
                g.setFollowingQuiet(true);
                g.teleportTo(AT_X + 2.5, top.getY(), AT_Z + 0.5);
                g.setHealth(g.getMaxHealth());
                g.setRelationshipLevel(80);
                return "ok";
            } catch (Exception e) {
                return "setup crashed: " + e;
            }
        });
        if (!setup.equals("ok")) {
            bug(seed, 0, "setup", setup);
            return 0;
        }
        ctx.waitTicks(20);
        newLogProblems(); // (from here on)
        int[] inSession = {0}, leftOver = {0};
        boolean[] expectDeath = {false};
        int[] herWall = {0}, youWall = {0};
        int done = 0;
        for (int step = 1; step <= STEPS; step++) {
            String what;
            int roll = r.nextInt(100);
            final int st = step;
            try {
                expectDeath[0] = false;
                if (roll < 19) what = menu(ctx, sp, r, interactions);
                else if (roll < 34) what = interaction(ctx, sp, r, interactions);
                else if (roll < 45) what = item(ctx, sp, r, items);
                else if (roll < 50) what = vanillaItem(ctx, sp, r);
                else if (roll < 58) what = talk(ctx, sp, r, seed, step);
                else if (roll < 64) what = command(ctx, r);
                else if (roll < 73) what = vehicle(ctx, sp, r, vehicles);
                else if (roll < 78) what = walk(ctx, sp, r);
                else if (roll < 81) what = time(ctx, sp, r);
                else if (roll < 84) what = figure(ctx, sp, r);
                else if (roll < 89) what = spam(ctx, sp, r, interactions);
                else if (roll < 92) what = farTrip(ctx, sp, r);
                else if (roll < 94) what = hitHer(ctx, sp);
                else if (roll < 96) what = zombie(ctx, sp, r);
                else if (roll < 98) what = die(ctx, sp, expectDeath);
                else what = waitAround(ctx, r);
            } catch (Throwable t) {
                what = "crashed";
                bug(seed, step, "step", "the step itself threw " + t);
                releaseKeys(ctx);
            }
            final String w = what;
            GirlfriendMod.LOGGER.info("GF MONKEY seed {} step {}: {}", seed, step, what);
            // a screen it opened: drawn for a moment (drawing errors show), then closed again
            ctx.waitTicks(2 + r.nextInt(10));
            boolean screenOpen = ctx.computeOnClient(mc -> mc.gui.screen() != null);
            if (screenOpen) {
                ctx.waitTicks(5);
                ctx.runOnClient(mc -> {
                    if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
                    else mc.gui.setScreen(null);
                });
                ctx.waitTicks(2);
            }
            // the checks
            for (String l : drainProblems()) bug(seed, st, w, "log: " + l);
            List<String> found = new ArrayList<>(sp.getServer().computeOnServer(server -> check(server, inSession, herWall, youWall, leftOver)));
            // (on purpose: lava, or a zombie it brought: you respawn and carry on; her daily rescue is used up after one)
            boolean died = found.stream().anyMatch(f -> f.startsWith("you died"));
            found.removeIf(f -> f.startsWith("you died") && (expectDeath[0] || f.contains("by zombie")));
            for (String f : found) bug(seed, st, w, f);
            if (step % 20 == 0) {
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                ctx.takeScreenshot("monkey_" + seed + "_" + step);
            }
            done++;
            // a dead or stuck state ends this seed (the rest would only repeat it)
            if (died || found.stream().anyMatch(f -> f.startsWith("she's gone") || f.contains("fell out of the world"))) {
                recover(ctx, sp);
                ctx.waitTicks(20);
            }
        }
        cleanup(ctx, sp);
        return done;
    }

    /** What must always be true. */
    private static List<String> check(MinecraftServer server, int[] inSession, int[] herWall, int[] youWall, int[] leftOver) {
        List<String> out = new ArrayList<>();
        try {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.isDeadOrDying() || pl.getHealth() <= 0) {
                var src = pl.getLastDamageSource();
                String by = src == null ? "?" : src.getMsgId() + (src.getEntity() == null ? "" : " by " + BuiltInRegistries.ENTITY_TYPE.getKey(src.getEntity().getType()).getPath());
                out.add("you died (" + by + ")");
            }
            if (!Double.isFinite(pl.getX() + pl.getY() + pl.getZ())) out.add("your position isn't a number");
            if (pl.getY() < pl.level().getMinY()) out.add("you fell out of the world");
            if (pl.isInWall() && pl.getVehicle() == null) {
                if (++youWall[0] >= 2) out.add("you're stuck inside a block at " + pl.blockPosition());
            } else youWall[0] = 0;
            if (pl.getVehicle() != null && pl.getVehicle().isRemoved()) out.add("you're riding something that's gone");
            var g = her(server);
            if (g == null) {
                // what happened to her: the one we saw last, and every girl the game has
                String what = "never seen";
                if (lastHer != null) what = "last seen: removed=" + lastHer.isRemoved() + " reason=" + lastHer.getRemovalReason() + " alive=" + lastHer.isAlive()
                    + " health=" + lastHer.getHealth() + " hurtBy=" + (lastHer.getLastDamageSource() == null ? "-" : lastHer.getLastDamageSource().getMsgId())
                    + " owner=" + (lastHer.getOwnerUUID() == null ? "none" : lastHer.getOwnerUUID().equals(pl.getUUID()) ? "you" : "someone else")
                    + " at " + lastHer.blockPosition() + " in " + lastHer.level().dimension().toString();
                int all = 0;
                for (ServerLevel l : server.getAllLevels()) all += l.getEntities(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, e -> true).size();
                out.add("she's gone (no girlfriend of yours anywhere; " + all + " girls in the game; " + what + "; you " + (pl.isDeadOrDying() ? "dead" : "alive") + ")");
                return out;
            }
            lastHer = g;
            if (!g.isAlive()) out.add("she's dead");
            if (!Double.isFinite(g.getX() + g.getY() + g.getZ())) out.add("her position isn't a number");
            if (g.getY() < g.level().getMinY()) out.add("she fell out of the world");
            boolean sitting = g.isPassenger() || g.isSitting() || g.getSession() != null;
            if (g.isInWall() && !sitting) {
                if (++herWall[0] >= 2) out.add("she's stuck inside a block at " + g.blockPosition() + " (" + g.level().getBlockState(BlockPos.containing(g.getEyePosition())).getBlock() + ")");
            } else herWall[0] = 0;
            if (g.level() == pl.level() && g.isFollowingOwner() && !sitting && g.getVehicle() == null && pl.getVehicle() == null && g.distanceTo(pl) > 120)
                out.add("she's following but " + Math.round(g.distanceTo(pl)) + " blocks away");
            if (g.getSession() != null) {
                if ((inSession[0] += 1) > 90) out.add("an interaction has run for over 90 steps (" + g.getSession() + ")");
            } else inSession[0] = 0;
            // furniture she set up for a scene that's over: taken back within a few steps
            if (g.getSession() == null && !g.getSetUp().isEmpty()) {
                if (++leftOver[0] >= 3) out.add("furniture she set up is still there with no scene running");
            } else leftOver[0] = 0;
            if (g.getRelationshipLevel() < 0 || g.getRelationshipLevel() > 100) out.add("relationship out of range: " + g.getRelationshipLevel());
            if (g.getAffection() < 0 || g.getAffection() > 100) out.add("affection out of range: " + g.getAffection());
            if (g.getMoodLevel() < 0 || g.getMoodLevel() > 100) out.add("mood out of range: " + g.getMoodLevel());
            int things = pl.level().getEntities((Entity) null, pl.getBoundingBox().inflate(96), e -> !(e instanceof ServerPlayer)).size();
            if (things > 400) out.add(things + " things round you (something keeps spawning)");
            if (g.getVehicle() != null && g.getVehicle().isRemoved()) out.add("she's riding something that's gone");
        } catch (Exception e) {
            out.add("the check itself threw " + e);
        }
        return out;
    }

    // ---- the actions

    private static int herId(TestSingleplayerContext sp) {
        return sp.getServer().computeOnServer(server -> {
            var g = her(server);
            return g == null ? -1 : g.getId();
        });
    }

    private static void send(ClientGameTestContext ctx, int id, String action, String arg) {
        ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new GirlfriendActionPayload(id, action, arg)));
    }

    /** She's nearby for a menu (you walk up to her, as you would to open it). */
    private static void walkUpToHer(TestSingleplayerContext sp) {
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var g = her(server);
            if (g == null || pl.getVehicle() != null || g.distanceTo(pl) < 6) return;
            if (g.level() != pl.level()) return;
            pl.teleportTo((ServerLevel) g.level(), g.getX() + 2, g.getY(), g.getZ(), java.util.Set.of(), pl.getYRot(), 0, true);
        });
    }

    private static String menu(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, List<String> interactions) {
        walkUpToHer(sp);
        int id = herId(sp);
        int k = r.nextInt(10);
        String action, arg = "";
        if (k == 0) {
            action = "closeness";
            arg = String.valueOf(r.nextInt(4));
        } else if (k == 1) {
            action = "modset";
            arg = new String[]{"show_date_hud", "winter_snow", "summer_heat", "live_video_call", "auto_scenes", "auto_outfits", "city_traffic", "city_police", "planes"}[r.nextInt(9)];
        } else if (k == 2) {
            action = "chatter";
            arg = String.valueOf(r.nextInt(4));
        } else if (k == 3) {
            action = new String[]{"outfit_save", "outfit_wear", "outfit_edit"}[r.nextInt(3)];
            arg = switch (action) {
                case "outfit_save" -> "day|Monkey " + r.nextInt(5);
                case "outfit_wear" -> String.valueOf(r.nextInt(6));
                default -> r.nextInt(6) + "|" + new String[]{"update", "delete", "rename|Fancy", "day|morning"}[r.nextInt(4)];
            };
        } else if (k == 4) {
            action = "dress";
            arg = r.nextInt(8) + "|"; // a piece taken off
        } else if (k == 5) {
            action = new String[]{"arcade", "dance_done", "checkers", "radio", "music"}[r.nextInt(5)];
            arg = switch (action) {
                case "arcade" -> String.valueOf(r.nextInt(4));
                case "dance_done" -> String.valueOf(r.nextInt(101));
                case "checkers" -> r.nextBoolean() ? "you" : "her";
                case "radio" -> new String[]{"pop", "jazz", "off", "lofi"}[r.nextInt(4)];
                default -> r.nextBoolean() ? "" : "Love Song|" + BlockPos.ZERO.asLong();
            };
        } else {
            action = MENU[r.nextInt(MENU.length)];
        }
        send(ctx, id, action, arg);
        return "menu " + action + (arg.isEmpty() ? "" : " " + arg);
    }

    private static String interaction(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, List<String> interactions) {
        walkUpToHer(sp);
        int id = herId(sp);
        boolean busy = sp.getServer().computeOnServer(server -> {
            var g = her(server);
            return g != null && g.getSession() != null;
        });
        if (busy && r.nextInt(3) > 0) {
            // in the middle of one: answer something, say you love it, or stop it
            int k = r.nextInt(4);
            if (k == 0) {
                send(ctx, id, "interaction_stop", "");
                return "interaction stopped";
            }
            if (k == 1) {
                send(ctx, id, "love", "");
                return "interaction love";
            }
            String c = String.valueOf(r.nextInt(5));
            send(ctx, id, "interaction_choice", c);
            return "interaction choice " + c;
        }
        String which = r.nextInt(12) == 0 ? "makeout" : interactions.get(r.nextInt(interactions.size()));
        send(ctx, id, "interact", which);
        // sometimes left running for a while (its steps go by)
        if (r.nextInt(3) == 0) ctx.waitTicks(40 + r.nextInt(120));
        return "interaction " + which;
    }

    private static String item(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, List<String> items) {
        String id = items.get(r.nextInt(items.size()));
        if (bigBuild(id) && r.nextInt(4) > 0) id = "plushie";
        String fid = id;
        int how = r.nextInt(3);
        walkUpToHer(sp);
        String res = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", fid));
            ItemStack stack = new ItemStack(item);
            pl.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var g = her(server);
            try {
                if (how == 0 && g != null && g.distanceTo(pl) < 6) return "on her: " + pl.interactOn(g, InteractionHand.MAIN_HAND, new Vec3(0, g.getBbHeight() * 0.6, 0));
                if (how == 1) return "in the air: " + pl.gameMode.useItem(pl, pl.level(), stack, InteractionHand.MAIN_HAND);
                BlockPos below = pl.blockPosition().below();
                Vec3 look = Vec3.directionFromRotation(0, pl.getYRot());
                BlockPos ground = BlockPos.containing(pl.getX() + look.x * 2, pl.getY() - 1, pl.getZ() + look.z * 2);
                if (pl.level().getBlockState(ground).isAir()) ground = below;
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), net.minecraft.core.Direction.UP, ground, false);
                return "on the ground: " + pl.gameMode.useItemOn(pl, pl.level(), stack, InteractionHand.MAIN_HAND, hit);
            } catch (Exception e) {
                return "THREW " + e;
            }
        });
        if (res.startsWith("THREW")) throw new IllegalStateException("using " + id + " threw: " + res);
        return "item " + id + " " + res;
    }

    /** Said to her: when she's close, free and not sulking, she answers (in a few seconds: she "types"). */
    private static String talk(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, long seed, int step) {
        String line = SAY[r.nextInt(SAY.length)];
        String name = sp.getServer().computeOnServer(server -> {
            var g = her(server);
            var pl = server.getPlayerList().getPlayers().get(0);
            if (g == null || g.level() != pl.level() || g.distanceTo(pl) > 16 || g.isSulking() || g.getSession() != null || g.isPassenger() || pl.isPassenger()
                || g.life().jealousy().confronting()) return "";
            return g.getDisplayNameForChat();
        });
        PENDING.addAll(newLogProblems());
        CHAT_SEEN.clear();
        int selfies0 = com.beckytidus.girlfriendmod.interaction.SceneActions.selfies;
        ctx.runOnClient(mc -> mc.player.connection.sendChat(line));
        boolean answered = false;
        String answer = "";
        for (int t = 0; t < 10 && !answered; t++) {
            ctx.waitTicks(15);
            PENDING.addAll(newLogProblems());
            for (String l : CHAT_SEEN)
                if (!name.isEmpty() && l.contains("\u2665 " + name + ":")) {
                    answered = true;
                    answer = l.substring(l.indexOf("\u2665 " + name + ":"));
                }
        }
        // what she said makes sense for what was said (the random player found "where are we" -> "That's a mystery~",
        // "take a selfie" -> a line about her phone, "I'm leaving" -> "Tell me more, nya~")
        if (answered && line.equals("where are we") && !answer.matches("(?i).*(around -?\\d|we're at|this is|nether|the end|, silly).*"))
            bug(seed, step, "said \"where are we\"", "\"where are we\" got: " + answer);
        if (answered && line.equals("take a selfie") && com.beckytidus.girlfriendmod.interaction.SceneActions.selfies == selfies0 && !answer.matches("(?i).*(come here|get over here).*"))
            bug(seed, step, "said \"take a selfie\"", "\"take a selfie\" took none: " + answer);
        if (answered && line.equals("I'm leaving") && answer.matches("(?i).*tell me more.*"))
            bug(seed, step, "said \"I'm leaving\"", "\"I'm leaving\" got the role's filler: " + answer);
        if (answered && answer.matches("(?i).*\\b(falling for him|his arms|he makes me|he's mine)\\b.*"))
            bug(seed, step, "said \"" + line + "\"", "she talked about you as \"him\" to your face: " + answer);
        String shortLine = line.length() > 30 ? line.substring(0, 30) + "..." : line;
        // "wait here" / "follow me" do what they say
        if (!name.isEmpty() && (line.equals("wait here") || line.equals("follow me"))) {
            boolean want = line.equals("follow me");
            boolean following = sp.getServer().computeOnServer(server -> {
                var g = her(server);
                return g != null && g.isFollowingOwner();
            });
            if (following != want) bug(seed, step, "said \"" + line + "\"", "said \"" + line + "\" but she's " + (following ? "still following" : "still waiting"));
        }
        if (!name.isEmpty() && !answered) bug(seed, step, "said \"" + shortLine + "\"", "she didn't answer \"" + shortLine + "\" (close by, free, not sulking)");
        return "said \"" + shortLine + "\"" + (name.isEmpty() ? " (she's busy or away)" : answered ? "" : " NO ANSWER");
    }

    private static String command(ClientGameTestContext ctx, Random r) {
        String c = COMMANDS[r.nextInt(COMMANDS.length)];
        ctx.runOnClient(mc -> mc.player.connection.sendCommand(c));
        ctx.waitTicks(10);
        return "/" + c;
    }

    private static String vehicle(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, List<String> vehicles) {
        String kind = vehicles.get(r.nextInt(vehicles.size()));
        boolean herToo = r.nextBoolean();
        String got = sp.getServer().computeOnServer(server -> {
            try {
                var pl = server.getPlayerList().getPlayers().get(0);
                if (pl.getVehicle() != null) pl.stopRiding();
                var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", kind));
                if (type == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", kind))) return "THREW no entity type " + kind;
                ServerLevel lvl = (ServerLevel) pl.level();
                Entity v = type.create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (v == null) return "not made";
                Vec3 fwd = Vec3.directionFromRotation(0, pl.getYRot());
                BlockPos top = ground(lvl, net.minecraft.util.Mth.floor(pl.getX() + fwd.x * 5), net.minecraft.util.Mth.floor(pl.getZ() + fwd.z * 5));
                v.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, pl.getYRot(), 0);
                SPAWNED.add(v.getUUID());
                lvl.addFreshEntity(v);
                boolean in = pl.startRiding(v);
                var g = her(server);
                if (herToo && g != null && g.getSession() == null) g.startRiding(v); // (only if there's a seat: the formula car has one)
                return in ? "in" : "couldn't get in";
            } catch (Exception e) {
                return "THREW " + e;
            }
        });
        if (got.startsWith("THREW")) throw new IllegalStateException(kind + ": " + got);
        // driven / flown with random keys for a while
        int[] keys = {InputConstants.KEY_W, InputConstants.KEY_A, InputConstants.KEY_S, InputConstants.KEY_D, InputConstants.KEY_SPACE};
        StringBuilder held = new StringBuilder();
        for (int burst = 0; burst < 3 + r.nextInt(4); burst++) {
            int key = keys[r.nextInt(keys.length)];
            held.append(key == InputConstants.KEY_W ? 'W' : key == InputConstants.KEY_A ? 'A' : key == InputConstants.KEY_S ? 'S' : key == InputConstants.KEY_D ? 'D' : '_');
            float yaw = r.nextFloat() * 360, pitch = r.nextFloat() * 50 - 30;
            ctx.runOnClient(mc -> {
                mc.player.setYRot(yaw);
                mc.player.setXRot(pitch);
            });
            ctx.getInput().holdKey(key);
            ctx.waitTicks(10 + r.nextInt(30));
            ctx.getInput().releaseKey(key);
        }
        // and out again (or left sitting in it for the next step)
        if (r.nextInt(4) > 0) {
            ctx.getInput().holdKey(InputConstants.KEY_LSHIFT);
            ctx.waitTicks(3);
            ctx.getInput().releaseKey(InputConstants.KEY_LSHIFT);
        }
        ctx.waitTicks(10);
        // old ones taken away now and then (as you would park and forget them)
        if (r.nextInt(3) == 0) sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            for (Entity e : ((ServerLevel) pl.level()).getEntities((Entity) null, pl.getBoundingBox().inflate(300), e -> SPAWNED.contains(e.getUUID())))
                if (e.getPassengers().isEmpty()) e.discard();
        });
        return "vehicle " + kind + " " + got + (herToo ? " with her" : "") + " keys " + held;
    }

    private static String walk(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        int dx = r.nextInt(81) - 40, dz = r.nextInt(81) - 40;
        String res = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) pl.stopRiding();
            ServerLevel lvl = (ServerLevel) pl.level();
            int x = Math.clamp(pl.getBlockX() + dx, AT_X - 150, AT_X + 150), z = Math.clamp(pl.getBlockZ() + dz, AT_Z - 150, AT_Z + 150);
            BlockPos top = ground(lvl, x, z);
            pl.teleportTo(lvl, x + 0.5, top.getY(), z + 0.5, java.util.Set.of(), pl.getYRot(), 0, true);
            return x + "," + z;
        });
        // a little walking about, with a jump or two
        ctx.getInput().holdKey(InputConstants.KEY_W);
        if (r.nextBoolean()) ctx.getInput().holdKey(InputConstants.KEY_SPACE);
        ctx.waitTicks(20 + r.nextInt(40));
        releaseKeys(ctx);
        ctx.waitTicks(40); // (she catches up)
        return "walked off to " + res;
    }

    private static String time(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        String c = new String[]{"time set 1000", "time set 13000", "time set 18000", "time set 23500", "weather rain", "weather clear", "weather thunder"}[r.nextInt(7)];
        sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c));
        ctx.waitTicks(20);
        return c;
    }

    private static String figure(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        walkUpToHer(sp);
        String[] keys = {"bust", "rear", "hips", "waist", "thighs", "bust_shape", "rear_shape", "belly_shape", "hands_feet", "nail_color", "jewelry"};
        String k = keys[r.nextInt(keys.length)];
        String arg = r.nextInt(4) == 0 ? k + (r.nextBoolean() ? "+" : "-")
            : k + "=" + (k.endsWith("_shape") || k.equals("hands_feet") || k.equals("nail_color") || k.equals("jewelry") ? String.valueOf(r.nextInt(12) - 1)
            : String.format(java.util.Locale.ROOT, "%.2f", r.nextFloat() * 2.5f - 0.2f));
        send(ctx, herId(sp), "figure", arg);
        return "figure " + arg;
    }

    private static String hitHer(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        walkUpToHer(sp);
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var g = her(server);
            if (g != null && g.distanceTo(pl) < 6) pl.attack(g);
        });
        ctx.waitTicks(10);
        return "hit her";
    }

    private static String zombie(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            ServerLevel lvl = (ServerLevel) pl.level();
            var z = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (z == null) return;
            BlockPos top = ground(lvl, net.minecraft.util.Mth.floor(pl.getX() + 6), net.minecraft.util.Mth.floor(pl.getZ() + 3));
            z.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 0, 0);
            SPAWNED.add(z.getUUID());
            lvl.addFreshEntity(z);
        });
        ctx.waitTicks(60);
        // (the fight's over: it goes again, so it can't kill you later while the next steps are about something else)
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            for (Entity e : ((ServerLevel) pl.level()).getEntities((Entity) null, pl.getBoundingBox().inflate(200), e -> e.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE && SPAWNED.contains(e.getUUID()))) e.discard();
        });
        return "a zombie turned up";
    }

    /** Vanilla things a player has: given to her, fed to her, used near her, thrown at her. */
    private static String vanillaItem(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        String[] ids = {"bread", "cake", "cookie", "poppy", "dandelion", "name_tag", "lead", "water_bucket", "lava_bucket", "flint_and_steel", "bone", "emerald",
            "diamond", "egg", "snowball", "golden_apple", "milk_bucket", "saddle", "shears", "red_bed", "torch", "book", "carrot", "diamond_sword", "bow"};
        String id = ids[r.nextInt(ids.length)];
        int how = r.nextInt(3);
        walkUpToHer(sp);
        String res = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id));
            ItemStack stack = new ItemStack(item);
            if (id.equals("name_tag")) stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Bella"));
            pl.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var g = her(server);
            try {
                if (g != null && g.distanceTo(pl) < 6) pl.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, g.getEyePosition());
                if (how == 0 && g != null && g.distanceTo(pl) < 6) return "on her: " + pl.interactOn(g, InteractionHand.MAIN_HAND, new Vec3(0, g.getBbHeight() * 0.6, 0));
                if (how == 1) return "used: " + pl.gameMode.useItem(pl, pl.level(), stack, InteractionHand.MAIN_HAND);
                BlockPos at = g != null ? g.blockPosition().below() : pl.blockPosition().below();
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), net.minecraft.core.Direction.UP, at, false);
                return "at her feet: " + pl.gameMode.useItemOn(pl, pl.level(), stack, InteractionHand.MAIN_HAND, hit);
            } catch (Exception e) {
                return "THREW " + e;
            }
        });
        if (res.startsWith("THREW")) throw new IllegalStateException("using " + id + " threw: " + res);
        ctx.waitTicks(30);
        // (lava or fire left at her feet: put out again, as you would)
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            ServerLevel lvl = (ServerLevel) pl.level();
            for (BlockPos q : BlockPos.betweenClosed(pl.blockPosition().offset(-8, -3, -8), pl.blockPosition().offset(8, 4, 8))) {
                var st = lvl.getBlockState(q);
                if (st.is(net.minecraft.world.level.block.Blocks.LAVA) || st.is(net.minecraft.world.level.block.Blocks.FIRE) || st.is(net.minecraft.world.level.block.Blocks.WATER))
                    lvl.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        });
        return "vanilla " + id + " " + res;
    }

    /** The same button pressed again and again as fast as a player can (double starts, races). */
    private static String spam(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r, List<String> interactions) {
        walkUpToHer(sp);
        int id = herId(sp);
        String action, arg = "";
        int k = r.nextInt(4);
        if (k == 0) {
            action = "interact";
            arg = interactions.get(r.nextInt(interactions.size()));
        } else if (k == 1) {
            action = new String[]{"hug", "kiss", "dance", "follow", "sit", "date", "gather"}[r.nextInt(7)];
        } else if (k == 2) {
            action = "closeness";
            arg = String.valueOf(1 + r.nextInt(3));
        } else {
            action = new String[]{"wardrobe", "inventory", "timeline", "places"}[r.nextInt(4)];
        }
        int times = 6 + r.nextInt(10);
        String a = action, b = arg;
        ctx.runOnClient(mc -> {
            for (int i = 0; i < times; i++) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new GirlfriendActionPayload(id, a, b));
        });
        ctx.waitTicks(20);
        return "spammed " + action + (arg.isEmpty() ? "" : " " + arg) + " x" + times;
    }

    /** Off somewhere far (her part of the world unloads), a while there, then back. */
    private static String farTrip(ClientGameTestContext ctx, TestSingleplayerContext sp, Random r) {
        boolean herWaits = r.nextBoolean();
        String res = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var g = her(server);
            if (pl.getVehicle() != null) pl.stopRiding();
            if (herWaits && g != null && g.isFollowingOwner() && g.getSession() == null && !g.isPassenger()) g.toggle(); // "wait here"
            ServerLevel lvl = server.overworld();
            BlockPos far = ground(lvl, AT_X + 700, AT_Z + 300);
            pl.teleportTo(lvl, far.getX() + 0.5, far.getY(), far.getZ() + 0.5, java.util.Set.of(), pl.getYRot(), 0, true);
            return g == null ? "?" : g.isFollowingOwner() ? "she follows" : "she waits";
        });
        ctx.waitTicks(100 + r.nextInt(100));
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            ServerLevel lvl = server.overworld();
            BlockPos home = ground(lvl, AT_X, AT_Z);
            pl.teleportTo(lvl, AT_X + 0.5, home.getY(), AT_Z + 0.5, java.util.Set.of(), pl.getYRot(), 0, true);
        });
        ctx.waitTicks(80);
        // she's there again (her part of the world loaded back with her in it; in a scene when you left, she was left
        // at it: she's found once her part of the world has loaded again, a few seconds)
        for (int w = 0; w < 10 && sp.getServer().computeOnServer(server -> her(server) == null); w++) ctx.waitTicks(20);
        String back = sp.getServer().computeOnServer(server -> {
            var g = her(server);
            var pl = server.getPlayerList().getPlayers().get(0);
            if (g == null) return "NOT FOUND";
            if (!g.isFollowingOwner()) g.toggle(); // (follow again)
            return Math.round(g.distanceTo(pl)) + " away";
        });
        if (back.equals("NOT FOUND")) throw new IllegalStateException("after a trip away and back, she's not there (" + res + ")");
        ctx.waitTicks(60); // (told to follow again: she catches up)
        return "trip away and back (" + res + "), she's " + back;
    }

    /** You die (a fall, lava): her rescue the first time, then for real; respawn and carry on. */
    private static String die(ClientGameTestContext ctx, TestSingleplayerContext sp, boolean[] expectDeath) {
        expectDeath[0] = true;
        String res = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) pl.stopRiding();
            pl.hurtServer((ServerLevel) pl.level(), pl.damageSources().lava(), 1000f);
            return pl.isDeadOrDying() ? "died" : "saved";
        });
        ctx.waitTicks(20);
        boolean dead = res.equals("died") || ctx.computeOnClient(mc -> mc.player != null && mc.player.isDeadOrDying());
        if (dead) {
            respawnIfDead(ctx, sp);
            ctx.waitTicks(20);
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                ServerLevel lvl = server.overworld();
                BlockPos home = ground(lvl, AT_X, AT_Z);
                pl.teleportTo(lvl, AT_X + 0.5, home.getY(), AT_Z + 0.5, java.util.Set.of(), pl.getYRot(), 0, true);
            });
            ctx.waitTicks(60);
            // she's still yours after you come back
            String after = sp.getServer().computeOnServer(server -> {
                var g = her(server);
                var pl = server.getPlayerList().getPlayers().get(0);
                return g == null ? "NOT FOUND" : g.isOwnedBy(pl) ? "ok" : "NOT YOURS";
            });
            if (!after.equals("ok")) throw new IllegalStateException("after dying and coming back: " + after);
        }
        return "you were hurt badly (" + res + (dead ? ", respawned" : "") + ")";
    }

    private static String waitAround(ClientGameTestContext ctx, Random r) {
        ctx.waitTicks(100 + r.nextInt(300));
        return "just waited";
    }

    private static void releaseKeys(ClientGameTestContext ctx) {
        for (int k : new int[]{InputConstants.KEY_W, InputConstants.KEY_A, InputConstants.KEY_S, InputConstants.KEY_D, InputConstants.KEY_SPACE, InputConstants.KEY_LSHIFT})
            ctx.getInput().releaseKey(k);
    }

    /** After a death or losing her: back on your feet, her by you (so the rest of the run still tests something). */
    private static void recover(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        // dead: the death screen's Respawn, as a player would
        respawnIfDead(ctx, sp);
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.isDeadOrDying()) pl.setHealth(pl.getMaxHealth());
            ServerLevel lvl = server.overworld();
            BlockPos top = ground(lvl, AT_X, AT_Z);
            if (pl.getVehicle() != null) pl.stopRiding();
            pl.teleportTo(lvl, AT_X + 0.5, top.getY(), AT_Z + 0.5, java.util.Set.of(), pl.getYRot(), 0, true);
            var g = her(server);
            if (g == null) {
                g = new GirlFriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, (ServerLevel) pl.level());
                g.snapTo(pl.getX() + 1, pl.getY(), pl.getZ(), 0, 0);
                g.setOwner(pl);
                g.setPlayerCustomName("Sally");
                pl.level().addFreshEntity(g);
            }
        });
    }

    private static void cleanup(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        releaseKeys(ctx);
        ctx.runOnClient(mc -> {
            if (mc.gui.screen() != null) mc.gui.setScreen(null);
        });
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) pl.stopRiding();
            var g = her(server);
            if (g != null) {
                if (g.getSession() != null) g.getSession().stop(pl);
                if (g.getVehicle() != null) g.stopRiding();
            }
            for (Entity e : ((ServerLevel) pl.level()).getEntities((Entity) null, pl.getBoundingBox().inflate(400), e -> SPAWNED.contains(e.getUUID()))) e.discard();
            pl.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1000");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        });
        ctx.waitTicks(20);
    }
}
