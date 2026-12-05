package com.beckytidus.girlfriendmod.test;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.SceneStage;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Starts every scene on a clean stage and takes pictures from a camera that circles the two of them, so scenes
 * can be checked for clipping, sinking and facing without anyone testing by hand. GF_SCENES=id1,id2 shoots only some.
 */
@SuppressWarnings("UnstableApiUsage")
public class SceneShots implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext ctx) {
        // every look painted right away, so each picture shows the right clothes (in play they're painted on a helper thread)
        ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.syncPaint = true);
        // see as far as a player normally would, set before the world opens: the renderer sizes its view of the world
        // when the world loads, so a later change left pictures drawing only the nearest few chunks (far landmarks
        // vanished into the sky)
        // (no speed/flying field-of-view changes: the hole check casts rays at the set field of view, and a widened one
        // made a complete picture through your eyes look like it had holes at its edges)
        ctx.runOnClient(mc -> { mc.options.renderDistance().set(12); mc.options.fovEffectScale().set(0.0); });
        // run with his rendering mods (GF_MODS=sodium: Sodium + Iris, as on his PC): they must really be there
        String extra = System.getenv("GF_MODS");
        if (extra != null && !extra.isBlank()) {
            boolean sodium = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");
            boolean iris = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");
            // (and Sodium gave the pictures its "finish every frame" switch: without it postcards came out half drawn)
            boolean flawless = com.beckytidus.girlfriendmod.client.extra.FlawlessFrames.available();
            boolean ok = sodium && (iris || !extra.contains("iris")) && flawless;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK his_mods asked={} sodium={} iris={} flawlessFrames={} {}", extra, sodium, iris, flawless, ok ? "PASS" : "FAIL");
        }
        // the drawing backend his PC uses (OpenGL; the test machine's display needs the glxshim for it, without it the
        // game quietly falls back to Vulkan and nothing here would be tested the way he plays)
        String wantBackend = System.getenv("GF_BACKEND");
        if (wantBackend != null && !wantBackend.isBlank()) {
            String got = "unknown";
            try {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("Using graphics backend (\\w+)")
                    .matcher(java.nio.file.Files.readString(ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("logs").resolve("latest.log"))));
                if (m.find()) got = m.group(1);
            } catch (Exception e) { got = "log unreadable: " + e.getMessage(); }
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK backend asked={} got={} {}", wantBackend, got,
                got.equalsIgnoreCase(wantBackend) ? "PASS" : "FAIL");
        }
        if (TestPlan.exportOnly()) {
            exportWorld(ctx);
            return;
        }
        TestSingleplayerContext sp = ctx.worldBuilder().create();
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF render distance after the world opened: {} ({})", ctx.computeOnClient(mc -> mc.options.renderDistance().get()),
            ctx.computeOnClient(com.beckytidus.girlfriendmod.client.extra.RenderReady::viewArea));
        try {
            runAll(ctx, sp);
            // the helper-thread painting: a new look shows up within a few frames, the old one stays until then
            ctx.runOnClient(mc -> {
                com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.syncPaint = false;
                net.minecraft.resources.Identifier skin = net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/girlfriend_base.png");
                com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clothed(skin, "tshirt:FFFFFF:FFFFFF:solid", 0);
                firstAsync[0] = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clothed(skin, "tshirt:FF0000:FFFFFF:solid", 0);
            });
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> {
                net.minecraft.resources.Identifier skin = net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/girlfriend_base.png");
                var later = com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.clothed(skin, "tshirt:FF0000:FFFFFF:solid", 0);
                boolean ok = later != null && !later.equals(firstAsync[0]) && later.getPath().startsWith("dynamic/");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK async_paint first={} later={} {}", firstAsync[0], later, ok ? "PASS" : "FAIL");
                com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.syncPaint = true;
            });
            ctx.runOnClient(mc -> {
                long b = Math.max(1, com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.perfBuilds);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF PERF textures painted={} avg={}ms max={}ms", com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.perfBuilds,
                    String.format(java.util.Locale.ROOT, "%.2f", com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.perfNanos / b / 1e6),
                    String.format(java.util.Locale.ROOT, "%.2f", com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.perfMaxNanos / 1e6));
                long t = Math.max(1, GirlFriendEntity.perfTicks);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF PERF her ticks={} avg={}us max={}ms", GirlFriendEntity.perfTicks, GirlFriendEntity.perfNanos / t / 1000,
                    String.format(java.util.Locale.ROOT, "%.2f", GirlFriendEntity.perfMaxNanos / 1e6));
            });
            // every block name any builder in this part asked for is a real block (a wrong one quietly turns into stone)
            {
                String unknown = String.join(",", new java.util.TreeSet<>(com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK blocks_real_part{} unknown=[{}] {}", TestPlan.part(), unknown, unknown.isEmpty() ? "PASS" : "FAIL");
            }
            // save, quit and open the same world again: what was built, bought and worn is still there
            if (TestPlan.want("save_reload")) {
                // one of them in something for now (a towel after a shower, a wedding dress, a costume): a save and reload
                // once took it off; it must come back with its time left
                // ...while she's in a costume role (the random player once left her in one: the role put its costume
                // back on after the reload, over the towel)
                sp.getServer().runOnServer(server -> {
                    var gs = server.overworld().getEntitiesOfClass(GirlFriendEntity.class, new net.minecraft.world.phys.AABB(-40, SceneStage.Y - 10, -40, 40, SceneStage.Y + 20, 40));
                    if (!gs.isEmpty()) gs.get(0).roleplay().load(com.beckytidus.girlfriendmod.interaction.Roleplay.ROLES.keySet().iterator().next() + ":" + (server.overworld().getGameTime() + 30000));
                });
                ctx.waitTicks(30); // (her costume goes on at her next second)
                sp.getServer().runOnServer(server -> {
                    var gs = server.overworld().getEntitiesOfClass(GirlFriendEntity.class, new net.minecraft.world.phys.AABB(-40, SceneStage.Y - 10, -40, 40, SceneStage.Y + 20, 40));
                    if (!gs.isEmpty()) gs.get(0).wearTemporarily("towel:FFFFFF:F7C6DA:solid", 20 * 60 * 30);
                });
                ctx.waitTicks(5);
                String before = sp.getServer().computeOnServer(SceneShots::persistState);
                String sigsBefore = LAST_SIGS.toString();
                var save = sp.getWorldSave();
                sp.close();
                sp = null;
                try (TestSingleplayerContext again = save.open()) {
                    ctx.waitTicks(200);
                    String after = again.getServer().computeOnServer(SceneShots::persistState);
                    String sigsAfter = LAST_SIGS.toString();
                    // (and the towel really was on before, so the check can't pass with nothing to keep)
                    boolean same = before.equals(after) && !before.isEmpty() && before.contains("for-now=towel") && !before.contains("role=-");
                    if (!same) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF NOTE save_reload wearing before: {}| after: {}", sigsBefore, sigsAfter);
                    // the places as you'd see them after loading the world (as he plays it: everything built before,
                    // loaded from disk): a picture of each from outside, and no holes in it where something stands
                    SP = again;
                    StringBuilder holesOut = new StringBuilder();
                    int bad = 0, seen = 0;
                    for (var k : com.beckytidus.girlfriendmod.city.Districts.ALL) {
                        var o = again.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, k.id()));
                        if (o == null) continue;
                        double cx = o.getX() + k.w() / 2.0, cz = o.getZ() + k.d() + 24, cy = o.getY() + 38;
                        float look = (float) Math.toDegrees(Math.atan2(36, k.d() / 2.0 + 24)); // (down at its middle)
                        // through your own eyes, flying up outside it and looking down at it (how you'd really see it)
                        again.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            hover(pl, true, null);
                            pl.teleportTo(server.overworld(), cx, cy - pl.getEyeHeight(), cz, java.util.Set.of(), 180, look, true);
                        });
                        ctx.runOnClient(mc -> {
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                            mc.options.setCameraType(CameraType.FIRST_PERSON);
                            mc.player.setYRot(180);
                            mc.player.setXRot(look);
                            mc.gui.setScreen(null);
                            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                        });
                        ctx.waitTicks(40);
                        settle(ctx, 5, 400);
                        String h = holes(ctx, ctx.takeScreenshot("reload_" + k.id() + "_your_eyes"), "reload_" + k.id() + "_your_eyes");
                        seen++;
                        var m = java.util.regex.Pattern.compile("holes=(\\d+)/(\\d+)").matcher(h);
                        if (m.find() && Integer.parseInt(m.group(2)) >= 8 && Integer.parseInt(m.group(1)) * 100 > 15 * Integer.parseInt(m.group(2))) bad++;
                        holesOut.append(k.id()).append('[').append(h).append("] ");
                    }
                    ctx.runOnClient(mc -> restore(mc));
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK reload_drawn places={} withHoles={} {}{}", seen, bad,
                        seen == 0 && TestPlan.filtered() ? "(no places built in this chosen run) " : holesOut,
                        (seen > 0 || TestPlan.filtered()) && bad == 0 ? "PASS" : "FAIL");
                    SP = null;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK save_reload before=[{}] after=[{}] {}", before, after, same ? "PASS" : "FAIL");
                }
            }
        } finally {
            if (sp != null) sp.close();
        }
    }

    /** What has to survive saving and loading: the districts' places, the girls on the stage (who they are, how close you are, what they wear), your emeralds. */
    private static final StringBuilder LAST_SIGS = new StringBuilder();
    /** World Tour postcards taken, and (with Sodium) how many were snapped without its finished-frame switch on. */
    private static final int[] TOUR_SNAPS = new int[2];

    private static String persistState(net.minecraft.server.MinecraftServer server) {
        StringBuilder sb = new StringBuilder();
        for (var k : com.beckytidus.girlfriendmod.city.Districts.ALL) {
            var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, k.id());
            if (o != null) sb.append(k.id()).append('@').append(o.getX()).append(',').append(o.getZ()).append(' ');
        }
        var lvl = server.overworld();
        List<String> girls = new ArrayList<>();
        for (var g : lvl.getEntitiesOfClass(GirlFriendEntity.class, new net.minecraft.world.phys.AABB(-40, SceneStage.Y - 10, -40, 40, SceneStage.Y + 20, 40)))
            girls.add(g.getUUID().toString().substring(0, 8) + ":" + g.getRelationshipTier() + ":" + Integer.toHexString(g.getClothesSignature().hashCode())
                + ":for-now=" + (g.getTempOutfit().isEmpty() ? "-" : g.getTempOutfit().split(":")[0]) + ":role=" + (g.roleplay().active() ? g.roleplay().activeKey() : "-"));
        // (the whole of what they wear, to say what changed when a reload loses something)
        LAST_SIGS.setLength(0);
        for (var g : lvl.getEntitiesOfClass(GirlFriendEntity.class, new net.minecraft.world.phys.AABB(-40, SceneStage.Y - 10, -40, 40, SceneStage.Y + 20, 40)))
            LAST_SIGS.append(g.getUUID().toString(), 0, 8).append("={").append(g.getClothesSignature()).append("} ");
        java.util.Collections.sort(girls);
        sb.append("girls=").append(girls);
        var pl = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
        if (pl != null) sb.append(" emeralds=").append(com.beckytidus.girlfriendmod.shop.ShopServer.emeralds(pl));
        return sb.toString();
    }

    private static final net.minecraft.resources.Identifier[] firstAsync = new net.minecraft.resources.Identifier[1];

    /** The world being tested (for the render wait). */
    private static TestSingleplayerContext SP;
    /** Whether you could fly / were flying before a district picture (you hover while it's taken). */
    private static final boolean[][] DIST_FLY = new boolean[1][];

    /**
     * Hovering for a picture: on (returns how it was: {could fly, flying}) or back to how it was. You don't fall,
     * so your game can't drop you into a floor it hasn't caught up with.
     */
    static boolean[] hover(net.minecraft.server.level.ServerPlayer pl, boolean on, boolean[] was) {
        var ab = pl.getAbilities();
        boolean[] before = {ab.mayfly, ab.flying};
        if (on) {
            ab.mayfly = true;
            ab.flying = true;
        } else if (was != null) {
            ab.mayfly = was[0];
            ab.flying = was[1];
        }
        pl.onUpdateAbilities();
        pl.fallDistance = 0;
        return before;
    }
    private static boolean settleWarned;
    /** Where the test's pictures go (other pictures, like the postcards, are copied in so the report looks at them too). */
    static java.nio.file.Path SHOTS_DIR;

    private void runAll(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        SP = sp;
        // see as far as a player normally would, so pictures of the big places show them (the test default is tiny)
        ctx.runOnClient(mc -> {
            if (mc.options.renderDistance().get() < 12) mc.options.renderDistance().set(12);
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF render distance {} chunks, {}", mc.options.renderDistance().get(), com.beckytidus.girlfriendmod.client.extra.RenderReady.viewArea(mc));
        });
        {
            ctx.waitTicks(100);
            List<String> ids = sp.getServer().computeOnServer(SceneStage::prepare);
            String only = System.getenv("GF_SCENES");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF PLAN {}", TestPlan.describe());
            {
                List<String> all = ids, keep = new ArrayList<>();
                for (int i = 0; i < all.size(); i++) if (TestPlan.wantStage(all.get(i), i)) keep.add(all.get(i));
                ids = keep;
            }
            ctx.waitTicks(60);
            // a real picture for the Photo Frame check
            java.nio.file.Path shot = ctx.takeScreenshot("000_photo_for_frame");
            SHOTS_DIR = shot.getParent();
            try {
                java.nio.file.Path dir = com.beckytidus.girlfriendmod.client.extra.PhotoFolders.photos();
                java.nio.file.Files.createDirectories(dir);
                java.nio.file.Files.copy(shot, dir.resolve("scene-test.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF SCENE SHOTS could not make the frame photo", e);
            }
            for (String id : ids) {
                if (id.equals("index")) continue;
                String why = sp.getServer().computeOnServer(server -> SceneStage.start(server, id));
                // (a scene she says no to is a test that didn't happen: only the ride scenes, which their own tests cover, may)
                if (why != null && !RIDE_SCENES.contains(id)) STAGE_REFUSED.add(id + " (" + why + ")");
                if (why == null || !RIDE_SCENES.contains(id)) stageTried++;
                for (int w = 0; w < 5; w++) {
                    sp.getServer().runOnServer(SceneStage::ping); // "_held" scenes: keep holding Shift
                    ctx.waitTicks(10);
                }
                // (a scene that builds something, like the beach house, needs the new blocks drawn before the pictures)
                settle(ctx, 0, 160);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SHOT {} {}", id, ctx.computeOnClient(SceneShots::renderStatus));
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() != null) mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                quietRetake(ctx, id + "_0_as_you_see_it" + (why == null ? "" : "_NOT_STARTED"));
                String eyes0 = ctx.computeOnClient(SceneShots::eyeBlocked);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CAM {}_0_as_you_see_it {}", id, eyes0);
                if (eyes0.startsWith("in your face: ")) {
                    // somebody else wandered right up to your face: moved a few steps off and the picture again (if it's
                    // her, she stays: the scene put her there, and the report shows it)
                    int who = Integer.parseInt(eyes0.substring(eyes0.indexOf("id=") + 3));
                    boolean moved = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var e = server.overworld().getEntity(who);
                        if (e == null || e instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity g && g.isOwnedBy(pl)) return false;
                        Vec3 away = e.position().subtract(pl.position()).multiply(1, 0, 1);
                        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
                        e.teleportTo(e.getX() + away.x * 4, e.getY(), e.getZ() + away.z * 4);
                        return true;
                    });
                    if (moved) {
                        ctx.waitTicks(5);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {}_0_as_you_see_it (someone in your face, moved off): again", id);
                        quietRetake(ctx, id + "_0_as_you_see_it" + (why == null ? "" : "_NOT_STARTED"));
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CAM {}_0_as_you_see_it {}", id, ctx.computeOnClient(SceneShots::eyeBlocked));
                    }
                }
                if (id.equals("beach_house")) {
                    // the house she built is in your game too (blocks on your side), not only on the server
                    int[] counts = new int[2];
                    counts[0] = sp.getServer().computeOnServer(server -> {
                        int n = 0;
                        for (var q : net.minecraft.core.BlockPos.betweenClosed(-16, SceneStage.Y, -16, 16, SceneStage.Y + 12, 16)) if (!server.overworld().getBlockState(q).isAir()) n++;
                        return n;
                    });
                    counts[1] = ctx.computeOnClient(mc -> {
                        int n = 0;
                        for (var q : net.minecraft.core.BlockPos.betweenClosed(-16, SceneStage.Y, -16, 16, SceneStage.Y + 12, 16)) if (!mc.level.getBlockState(q).isAir()) n++;
                        return n;
                    });
                    String cam = ctx.computeOnClient(mc -> mc.player.blockPosition().toShortString());
                    boolean up = ctx.computeOnClient(mc -> mc.player.getY() > SceneStage.Y + 10); // (still up where the picture is taken, not fallen)
                    boolean ok = counts[0] > 500 && Math.abs(counts[0] - counts[1]) < counts[0] / 20 && up;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK beach_house_seen server={} client={} you={} {}", counts[0], counts[1], cam, ok ? "PASS" : "FAIL");
                }
                if (java.util.Set.of("kiss", "couch_lap_lie", "cuddle", "slow_dance", "hug").contains(id)) {
                    // through your own eyes: never from inside her head or body
                    ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                    ctx.waitTicks(3);
                    ctx.takeScreenshot(id + "_0_first_person");
                }
                String[] names = {"1_south", "2_west", "3_north", "4_east"};
                // (the beach house pictures are of the house: from further out, all round it)
                orbitCentre = id.equals("beach_house") ? new Vec3(0.5, SceneStage.Y + 16, 0.5) : null;
                double od = id.equals("beach_house") ? 24 : 3.6;
                for (int i = 0; i < 4; i++) {
                    float yaw = i * 90;
                    float op = id.equals("beach_house") ? 30 : 18;
                    ctx.runOnClient(mc -> orbit(mc, yaw, op, od));
                    sp.getServer().runOnServer(SceneStage::ping);
                    ctx.waitTicks(id.equals("beach_house") ? 40 : 2);
                    ctx.runOnClient(mc -> orbit(mc, yaw, op, od));
                    ctx.takeScreenshot(id + "_" + names[i]);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CAM {}_{} {}", id, names[i], lastCam);
                }
                ctx.runOnClient(mc -> orbit(mc, 45, 55, id.equals("beach_house") ? 28 : 4.2));
                ctx.waitTicks(2);
                ctx.runOnClient(mc -> orbit(mc, 45, 55, id.equals("beach_house") ? 28 : 4.2));
                ctx.takeScreenshot(id + "_5_above");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CAM {}_5_above {}", id, lastCam);
                orbitCentre = null;
                if (id.equals("toy_bigscreen")) {
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                    ctx.waitTicks(30);
                    ctx.takeScreenshot(id + "_6_screen_live");
                    int fr = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.pc.PcFeed.frames);
                    String src = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.pc.PcFeed.source);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK big_screen_feed frames={} source={} {}", fr, src, fr > 3 ? "PASS" : "FAIL");
                }
                if (id.equals("toy_dreamhouse")) {
                    net.minecraft.core.BlockPos o = com.beckytidus.girlfriendmod.util.DreamHouse.lastOrigin;
                    if (o != null) {
                        int sz = com.beckytidus.girlfriendmod.util.DreamHouse.SIZE;
                        List<double[]> dviews = new ArrayList<>();
                        List<String> dnames = new ArrayList<>();
                        dviews.add(new double[]{sz / 2.0 + 0.5, 38, -14, 0, 52}); dnames.add("6_whole_house");
                        dviews.add(new double[]{sz / 2.0 + 0.5, 5, -24, 0, 8}); dnames.add("6_front");
                        dviews.add(new double[]{sz / 2.0 + 0.5, 16, sz + 34, 180, 24}); dnames.add("6_back_yard");
                        for (int r = 0; r < 9; r++) {
                            double cx = 1 + (r % 3) * 12 + 5.5, cz = 1 + (r / 3) * 12 + 5.5;
                            dviews.add(new double[]{cx, 15, cz - 6.5, 0, 66});
                            dnames.add("7_room_" + r + "_" + com.beckytidus.girlfriendmod.util.DreamHouse.ROOM_NAMES[r].replaceAll("[^a-z]+", "_"));
                        }
                        dviews.add(new double[]{1 + 12 + 5.5, 1.6, 1.0, 0, 12}); dnames.add("8_inside_front_door");
                        for (int v = 0; v < dviews.size(); v++) {
                            double[] w = dviews.get(v);
                            ctx.runOnClient(mc -> {
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + w[0], o.getY() + w[1], o.getZ() + w[2]);
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) w[3];
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) w[4];
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                            });
                            ctx.waitTicks(v == 0 ? 40 : 4);
                            ctx.takeScreenshot(id + "_" + dnames.get(v));
                        }
                    }
                }
                if (id.startsWith("toy_rooms_")) {
                    // the whole room from above the doorway, looking in
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(0.5, SceneStage.Y + 6.5, 7.5);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 38;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(3);
                    ctx.takeScreenshot(id + "_7_room");
                }
                if (id.startsWith("eyes_") || id.startsWith("look_wear_") || id.startsWith("look_figure_") || id.equals("hold") || id.equals("couch_tummy")) {
                    // right up to her face, so the eyes can be checked (you step aside first: she turns to look at you,
                    // and the camera in front of her face would be inside you)
                    sp.getServer().runOnServer(server -> {
                        var g = SceneStage.girl();
                        var pl = server.getPlayerList().getPlayers().get(0);
                        if (g != null && !pl.isPassenger() && (id.startsWith("look_") || id.startsWith("eyes_"))) pl.teleportTo(server.overworld(), g.getX() + 4, pl.getY(), g.getZ() + 1, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
                    });
                    ctx.waitTicks(3);
                    for (int k = 0; k < 2; k++) {
                        ctx.runOnClient(mc -> face(mc, id.startsWith("look_") ? 1.25 : 1.52, id.startsWith("look_") ? 1.7 : 0.9));
                        ctx.waitTicks(2);
                    }
                    ctx.runOnClient(mc -> face(mc, id.startsWith("look_") ? 1.25 : 1.52, id.startsWith("look_") ? 1.7 : 0.9));
                    ctx.takeScreenshot(id + "_6_face");
                }
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK stage_scenes tried={} refused={} {}", stageTried, STAGE_REFUSED, STAGE_REFUSED.isEmpty() ? "PASS" : "FAIL");
            // quality of life: G opens her menu, H calls her from far away, sneak + right-click turns furniture,
            // number keys answer a scene, furniture tooltips say what it does
            if (TestPlan.want("ui_qol")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_front"));
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; mc.gui.setScreen(null); });
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_G);
                ctx.waitTicks(3);
                String menu = ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName());
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setFollowingQuiet(false); g.teleportTo(g.getX() + 40, g.getY(), g.getZ()); } });
                ctx.waitTicks(10);
                double far = sp.getServer().computeOnServer(server -> { var g = SceneStage.girl(); return g == null ? -1 : (double) g.distanceTo(server.getPlayerList().getPlayers().get(0)); });
                sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) com.beckytidus.girlfriendmod.network.GirlfriendActions.call(g, server.getPlayerList().getPlayers().get(0)); });
                ctx.waitTicks(10);
                double near = sp.getServer().computeOnServer(server -> { var g = SceneStage.girl(); return g == null ? -1 : (double) g.distanceTo(server.getPlayerList().getPlayers().get(0)); });
                String turned = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var at = new net.minecraft.core.BlockPos(4, SceneStage.Y + 1, 4);
                    var couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch"));
                    lvl.setBlockAndUpdate(at, couch.defaultBlockState());
                    var before = lvl.getBlockState(at).getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING);
                    pl.setShiftKeyDown(true);
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    lvl.getBlockState(at).useWithoutItem(lvl, pl, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false));
                    pl.setShiftKeyDown(false);
                    var after = lvl.getBlockState(at).getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING);
                    lvl.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    return before + "->" + after;
                });
                boolean tip = ctx.computeOnClient(mc -> {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch"));
                    for (var line : net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, new net.minecraft.world.item.ItemStack(item)))
                        if (line.getString().contains("Sneak + right-click")) return true;
                    return false;
                });
                boolean qok = (menu.equals("GirlfriendScreen") || menu.equals("ProfileScreen")) && far > 30 && near < 5 && !turned.split("->")[0].equals(turned.split("->")[1]) && tip;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK qol menuKey={} call {} -> {} turn={} tooltip={} {}", menu, String.format(java.util.Locale.ROOT, "%.1f", far),
                    String.format(java.util.Locale.ROOT, "%.1f", near), turned, tip, qok ? "PASS" : "FAIL");
                // the scenes menu: type to search across every tab
                String found = ctx.computeOnClient(mc -> {
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    if (g == null) return "no girl";
                    var is = new com.beckytidus.girlfriendmod.client.screen.InteractionsScreen(g, null);
                    mc.gui.setScreen(is);
                    var r = is.testSearch("kiss");
                    is.testSearch("");
                    return String.valueOf(r) + " starFirst=" + is.testStarMovesFirst();
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_qol_search");
                ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.InteractionsScreen is) is.testSearch(""); mc.gui.setScreen(null); });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK scene_search kiss -> {} {}", found, found.toLowerCase().contains("kiss") && found.endsWith("starFirst=true") ? "PASS" : "FAIL");
                // the settings panel: every switch in one place, and they really switch
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    if (g != null) mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.SettingsScreen(g, null));
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_qol_settings");
                boolean flips = sp.getServer().computeOnServer(server -> {
                    boolean a = com.beckytidus.girlfriendmod.util.ModSettings.showDateHud;
                    boolean b = com.beckytidus.girlfriendmod.util.ModSettings.toggle("show_date_hud");
                    boolean c = com.beckytidus.girlfriendmod.util.ModSettings.toggle("show_date_hud");
                    return b == !a && c == a;
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK settings_toggle {}", flips ? "PASS" : "FAIL");
                // the photo album: three test pictures (a photo, a selfie, a booth strip), open one big, flip with the arrow key
                ctx.runOnClient(mc -> {
                    try {
                        var sdir = com.beckytidus.girlfriendmod.client.extra.PhotoFolders.selfies();
                        var pdir = com.beckytidus.girlfriendmod.client.extra.PhotoFolders.photos();
                        java.nio.file.Files.createDirectories(sdir);
                        java.nio.file.Files.createDirectories(pdir);
                        String[] names = {"Photos/photo-test.png", "Selfies/selfie_test.png", "Selfies/photostrip_test.png"};
                        int[][] cols = {{0xFF7EC8F0, 0xFFF0E070}, {0xFFF5A9C8, 0xFFFFFFFF}, {0xFFB89AE0, 0xFFFF7EB6}};
                        for (int n = 0; n < names.length; n++) {
                            int w = n == 2 ? 120 : 320, h = n == 2 ? 360 : 180;
                            try (var img = new com.mojang.blaze3d.platform.NativeImage(w, h, false)) {
                                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, ((x / 20 + y / 20) % 2 == 0) ? cols[n][0] : cols[n][1]);
                                img.writeToFile(com.beckytidus.girlfriendmod.client.extra.PhotoFolders.root().resolve(names[n]));
                            }
                        }
                    } catch (Exception e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("album test pictures: {}", e.toString());
                    }
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen(g));
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("ui_qol_album_button");
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen(null, g == null ? -1 : g.getId()));
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_qol_album_grid");
                String gridState = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen a ? a.testState() : "closed");
                // click the first tile, then the right arrow
                ctx.runOnClient(mc -> {
                    if (!(mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen a)) return;
                    a.testOpen(0);
                });
                ctx.waitTicks(3);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT);
                ctx.waitTicks(8);
                ctx.takeScreenshot("ui_qol_album_open");
                String openState = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen a ? a.testState() : "closed");
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    if (g != null) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new com.beckytidus.girlfriendmod.network.GirlfriendActionPayload(g.getId(), "show_photo", "Selfies/photostrip_test.png"));
                });
                ctx.waitTicks(10);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
                ctx.waitTicks(3);
                String backState = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.photo.PhotoAlbumScreen a ? a.testState() : "closed");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK photo_album grid={} open={} back={} {}", gridState, openState, backState,
                    gridState.matches("[3-9]\\d*/-1/0|\\d{2,}/-1/0") && openState.matches("\\d+/1/0") && backState.matches("\\d+/-1/0") ? "PASS" : "FAIL");
                // the memories timeline: a few diary days, the big ones starred, and the "Big moments only" filter
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return;
                    g.life().diary("Our first real date! He took me to the flower field and we watched the sunset.");
                    g.life().diary("We baked pancakes together and he burned the first one.");
                    g.life().diary("Our first kiss. I can't stop smiling.");
                    g.life().diary("It rained all day so we stayed in and listened to music.");
                });
                ctx.waitTicks(2);
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = com.beckytidus.girlfriendmod.client.extra.QuickKeys.mine(mc);
                    if (g != null) net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new com.beckytidus.girlfriendmod.network.GirlfriendActionPayload(g.getId(), "timeline", ""));
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_qol_timeline");
                String tl = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.TimelineScreen t ? t.testState() : "closed");
                ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.TimelineScreen t) t.testBigOnly(true); });
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_qol_timeline_big");
                String tlBig = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.TimelineScreen t ? t.testState() : "closed");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                boolean tlOk = false;
                try {
                    String[] a1 = tl.split("/"), a2 = tlBig.split("/");
                    tlOk = Integer.parseInt(a1[0]) >= 4 && Integer.parseInt(a1[1]) >= 2 && Integer.parseInt(a2[2]) < Integer.parseInt(a1[2]);
                } catch (Exception ignored) {
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK timeline all={} big={} {}", tl, tlBig, tlOk ? "PASS" : "FAIL");
                // R in an open chest sorts it (stacks merged, grouped by item)
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var at = new net.minecraft.core.BlockPos(-3, SceneStage.Y + 1, 3);
                    lvl.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                    if (lvl.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity ch) {
                        ch.setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 10));
                        ch.setItem(9, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 5));
                        ch.setItem(20, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 20));
                        ch.setItem(26, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 2));
                        pl.openMenu(ch);
                    }
                });
                ctx.waitTicks(5);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_R);
                ctx.waitTicks(5);
                ctx.takeScreenshot("ui_qol_sorted_chest");
                // Shift + R: the stone you carry goes in (the chest has stone), the carrot stays with you
                sp.getServer().runOnServer(server -> {
                    var inv = server.getPlayerList().getPlayers().get(0).getInventory();
                    inv.setItem(10, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 12));
                    inv.setItem(11, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARROT, 3));
                });
                ctx.waitTicks(3);
                ctx.getInput().holdShift();
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_R);
                ctx.getInput().releaseShift();
                ctx.waitTicks(5);
                String stacked = sp.getServer().computeOnServer(server -> {
                    var inv = server.getPlayerList().getPlayers().get(0).getInventory();
                    return inv.getItem(10).getCount() + "/" + inv.getItem(11).getCount();
                });
                String sorted = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var at = new net.minecraft.core.BlockPos(-3, SceneStage.Y + 1, 3);
                    StringBuilder b = new StringBuilder();
                    if (lvl.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity ch)
                        for (int i = 0; i < 4; i++) b.append(i == 0 ? "" : ",").append(ch.getItem(i).isEmpty() ? "-" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ch.getItem(i).getItem()).getPath() + "x" + ch.getItem(i).getCount());
                    server.getPlayerList().getPlayers().get(0).closeContainer();
                    lvl.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    return b.toString();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK chest_sort {} carried(stone/carrot)={} {}", sorted, stacked,
                    sorted.equals("applex7,stonex42,-,-") && stacked.equals("0/3") ? "PASS" : "FAIL");
                // /girlfriend call (what H does when she is out of sight): she comes from 90 blocks away
                double callFar = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return -1.0;
                    g.setFollowingQuiet(false);
                    g.teleportTo(pl.getX() + 90, pl.getY(), pl.getZ());
                    double before = g.distanceTo(pl);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend call");
                    return before * 1000 + SceneStage.girl().distanceTo(pl);
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK call_command {} {}", callFar, callFar > 85000 && callFar % 1000 < 5 ? "PASS" : "FAIL");
                // the "where she is" line at the top while she's away
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return;
                    g.setFollowingQuiet(false);
                    g.teleportTo(pl.getX() + 50, pl.getY(), pl.getZ());
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                ctx.waitTicks(60);
                String whereLine = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.WhereHud.text(mc));
                ctx.takeScreenshot("ui_qol_where_hud");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g != null) g.teleportTo(pl.getX() + 1.5, pl.getY(), pl.getZ());
                });
                ctx.waitTicks(60);
                String whereNear = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.WhereHud.text(mc));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK where_hud far='{}' near='{}' {}", whereLine, whereNear,
                    whereLine.contains(" blocks ") && whereNear.isEmpty() ? "PASS" : "FAIL");
                // /girlfriend sethome, walk away, /girlfriend home brings you back
                String homeRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    double hx = pl.getX(), hz = pl.getZ();
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend sethome");
                    pl.teleportTo(server.overworld(), hx + 120, pl.getY(), hz + 40, java.util.Set.of(), 0, 0, true);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend home");
                    return String.format(java.util.Locale.ROOT, "%.1f", Math.hypot(pl.getX() - hx, pl.getZ() - hz));
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK home_command off={} {}", homeRes, Double.parseDouble(homeRes) < 1 ? "PASS" : "FAIL");
                // /girlfriend fireworks: rockets go up around you
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend fireworks");
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); mc.player.setXRot(-35); });
                ctx.waitTicks(110);
                ctx.takeScreenshot("ui_qol_fireworks");
                int rockets = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.util.Fireworks.lastLaunched);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK fireworks launched={} {}", rockets, rockets >= 3 ? "PASS" : "FAIL");
                // room kit [Undo]: set a kit down on a clear floor, then /girlfriend undo picks every piece back up and returns the kit
                String undoRes = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var base = new net.minecraft.core.BlockPos(pl.getBlockX() + 40, SceneStage.Y, pl.getBlockZ() + 40);
                    for (int x = -6; x <= 12; x++) for (int z = -6; z <= 12; z++) {
                        lvl.setBlockAndUpdate(base.offset(x, 0, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        for (int y = 1; y < 5; y++) lvl.setBlockAndUpdate(base.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    var kit = com.beckytidus.girlfriendmod.registry.ItemRegistry.ROOM_KITS.get(0);
                    var oldPos = pl.position();
                    pl.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 2.5);
                    pl.setYRot(0); // facing south (+z)
                    boolean creative = pl.getAbilities().instabuild;
                    pl.getAbilities().instabuild = false;
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(kit));
                    var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(base), net.minecraft.core.Direction.UP, base, false);
                    pl.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(pl, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
                    int before = 0;
                    for (int x = -6; x <= 12; x++) for (int z = -6; z <= 12; z++) for (int y = 1; y < 4; y++) if (!lvl.getBlockState(base.offset(x, y, z)).isAir()) before++;
                    int removed = com.beckytidus.girlfriendmod.item.RoomKitItem.undo(pl);
                    int after = 0;
                    for (int x = -6; x <= 12; x++) for (int z = -6; z <= 12; z++) for (int y = 1; y < 4; y++) if (!lvl.getBlockState(base.offset(x, y, z)).isAir()) after++;
                    int kits = pl.getInventory().countItem(kit);
                    int again = com.beckytidus.girlfriendmod.item.RoomKitItem.undo(pl);
                    pl.getAbilities().instabuild = creative;
                    for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(kit)) pl.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                    pl.teleportTo(oldPos.x, oldPos.y, oldPos.z);
                    return before + "/" + removed + "/" + after + "/" + kits + "/" + again;
                });
                String[] ur = undoRes.split("/");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK kit_undo placed/removed/left/kitBack/again={} {}", undoRes,
                    Integer.parseInt(ur[0]) > 3 && Integer.parseInt(ur[1]) > 3 && ur[2].equals("0") && ur[3].equals("1") && ur[4].equals("-1") ? "PASS" : "FAIL");
                // copy a style: middle-click a blue spruce couch, and the next couch you place comes out blue and spruce
                String styleRes = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var base = new net.minecraft.core.BlockPos(pl.getBlockX() + 40, SceneStage.Y, pl.getBlockZ() + 40);
                    var couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch"));
                    var src = base.offset(0, 1, 0);
                    lvl.setBlockAndUpdate(src, couch.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.COLOR, net.minecraft.world.item.DyeColor.BLUE)
                        .setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.WOOD, com.beckytidus.girlfriendmod.block.FurnitureBlock.Wood.SPRUCE));
                    var oldPos = pl.position();
                    pl.teleportTo(base.getX() + 0.5, base.getY() + 1, base.getZ() - 2.5);
                    com.beckytidus.girlfriendmod.util.StyleCopy.picked(pl, src);
                    String copied = com.beckytidus.girlfriendmod.util.StyleCopy.testStyle(pl);
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(couch.asItem()));
                    var floor = base.offset(3, 0, 0);
                    var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false);
                    pl.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(pl, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
                    var placed = lvl.getBlockState(floor.above());
                    String got = placed.hasProperty(com.beckytidus.girlfriendmod.block.FurnitureBlock.COLOR)
                        ? placed.getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.COLOR).getSerializedName() + "/" + placed.getValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.WOOD).getSerializedName() : "nothing";
                    com.beckytidus.girlfriendmod.util.StyleCopy.picked(pl, base); // middle-click the floor: stop
                    String off = com.beckytidus.girlfriendmod.util.StyleCopy.testStyle(pl);
                    lvl.setBlockAndUpdate(src, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    lvl.setBlockAndUpdate(floor.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    pl.teleportTo(oldPos.x, oldPos.y, oldPos.z);
                    return copied + " " + got + " " + off;
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK style_copy {} {}", styleRes, styleRes.equals("blue/spruce blue/spruce none") ? "PASS" : "FAIL");
                // fewer interruptions: while you're in a chest she holds her chit-chat, and says it a moment after you close it
                String held = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return "no girl";
                    com.beckytidus.girlfriendmod.util.ModSettings.talkGapSeconds = 0;
                    var at = pl.blockPosition().offset(0, 0, -2);
                    server.overworld().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                    if (server.overworld().getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity ch) pl.openMenu(ch);
                    g.say("Test line while you're busy.");
                    return g.testHeldLine();
                });
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.closeContainer();
                    server.overworld().setBlockAndUpdate(pl.blockPosition().offset(0, 0, -2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                ctx.waitTicks(110);
                String after = sp.getServer().computeOnServer(server -> {
                    com.beckytidus.girlfriendmod.util.ModSettings.talkGapSeconds = 8;
                    return SceneStage.girl() == null ? "no girl" : SceneStage.girl().testHeldLine();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hold_chatter held='{}' after='{}' {}", held, after,
                    held.startsWith("Test line") && after.isEmpty() ? "PASS" : "FAIL");
                // Dress for the weather: with nothing in her Swimwear slot she still puts on a one-piece in water, and changes back after
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return;
                    g.getWardrobe().setItem(7, net.minecraft.world.item.ItemStack.EMPTY);
                    g.getWardrobe().setItem(8, net.minecraft.world.item.ItemStack.EMPTY);
                    // a 1 x 1 hole two deep in the floor, so the water can't spread
                    var at = new net.minecraft.core.BlockPos(pl.getBlockX() + 2, SceneStage.Y - 1, pl.getBlockZ());
                    server.overworld().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                    server.overworld().setBlockAndUpdate(at.above(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                    g.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                });
                ctx.waitTicks(60);
                String wet = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? "none" : SceneStage.girl().testClothesContext());
                ctx.takeScreenshot("qol_outfit_swim");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var at = new net.minecraft.core.BlockPos(pl.getBlockX() + 2, SceneStage.Y - 1, pl.getBlockZ());
                    server.overworld().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
                    server.overworld().setBlockAndUpdate(at.above(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                    if (g != null) g.teleportTo(pl.getX() + 1.5, pl.getY(), pl.getZ());
                });
                ctx.waitTicks(60);
                String dry = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? "none" : SceneStage.girl().testClothesContext());
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK outfit_weather wet={} dry={} {}", wet, dry,
                    wet.startsWith("swim|") && wet.contains("swimsuit:") && !dry.startsWith("swim|") && !dry.contains("swimsuit:") ? "PASS" : "FAIL");
                // R in your own inventory sorts the 27 slots above the hotbar
                sp.getServer().runOnServer(server -> {
                    var inv = server.getPlayerList().getPlayers().get(0).getInventory();
                    for (int i = 9; i < 36; i++) inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                    inv.setItem(30, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 5));
                    inv.setItem(12, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 3));
                    inv.setItem(20, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 7));
                });
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
                ctx.waitTicks(3);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_R);
                ctx.waitTicks(5);
                String inv9 = sp.getServer().computeOnServer(server -> {
                    var inv = server.getPlayerList().getPlayers().get(0).getInventory();
                    StringBuilder b = new StringBuilder();
                    for (int i = 9; i < 12; i++) b.append(i == 9 ? "" : ",").append(inv.getItem(i).isEmpty() ? "-" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(inv.getItem(i).getItem()).getPath() + "x" + inv.getItem(i).getCount());
                    return b.toString();
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK inventory_sort {} {}", inv9, inv9.equals("applex3,stonex12,-") ? "PASS" : "FAIL");
                // looking at a couch with empty hands: a small hint says what right-clicking does
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch"));
                    lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(0, SceneStage.Y + 1, 2), couch.defaultBlockState());
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "tp " + pl.getScoreboardName() + " 0.5 " + (SceneStage.Y + 1) + " 4.5 180 40");
                    var g = SceneStage.girl();
                    if (g != null) g.teleportTo(2.5, SceneStage.Y + 1, 4.5);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                ctx.waitTicks(15);
                String hint = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FurnitureHint.text(mc));
                ctx.takeScreenshot("ui_qol_furniture_hint");
                sp.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(new net.minecraft.core.BlockPos(0, SceneStage.Y + 1, 2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK furniture_hint '{}' {}", hint, hint.startsWith("Right-click: ") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; });
                String whyNot = sp.getServer().computeOnServer(server -> SceneStage.start(server, "couch_cuddle"));
                int choices = -1;
                for (int w = 0; w < 6 && choices < 0; w++) {
                    ctx.waitTicks(20);
                    choices = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen cs ? cs.testChoices() : -1);
                }
                if (choices < 0) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF number_keys: no panel (start said {}, screen {})", whyNot,
                    ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen())));
                ctx.takeScreenshot("ui_qol_numbered_answers");
                // Tab tucks the panel away, Tab brings it back
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_qol_panel_tucked");
                boolean tuckedNow = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen.tucked);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
                ctx.waitTicks(3);
                boolean back = ctx.computeOnClient(mc -> !com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen.tucked);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK panel_tab tucked={} back={} {}", tuckedNow, back, tuckedNow && back ? "PASS" : "FAIL");
                int seq0 = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getInteractionSeq());
                if (choices > 0) ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1);
                ctx.waitTicks(5);
                int seq1 = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getInteractionSeq());
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK number_keys choices={} stage {} -> {} after pressing 1 {}", choices, seq0, seq1, choices > 0 && seq1 != seq0 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(5);
                // through a portal: she comes along when she's following you
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g != null) { g.setFollowingQuiet(true); g.teleportTo(pl.getX() + 1, pl.getY(), pl.getZ()); }
                });
                ctx.waitTicks(15);
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "execute in minecraft:the_nether run tp " + server.getPlayerList().getPlayers().get(0).getScoreboardName() + " 0 120 0"));
                ctx.waitTicks(20);
                String dimNow = sp.getServer().computeOnServer(server -> { var pl = server.getPlayerList().getPlayers().get(0);
                    for (var g : ((net.minecraft.server.level.ServerLevel) pl.level()).getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(16), x -> x.isOwnedBy(pl))) return "with you";
                    return "left behind"; });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK portal_follow {} {}", dimNow, dimNow.equals("with you") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "execute in minecraft:overworld run tp " + server.getPlayerList().getPlayers().get(0).getScoreboardName() + " 0.5 " + (SceneStage.Y + 1) + " 0.5"));
                ctx.waitTicks(20);
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(5);
            }
            // the roulette felt: top-down camera, drag a chip onto RED and click one onto 17 with the real mouse, spin,
            // Vivian runs the wheel, she bets too, and you get paid what the board says
            if (TestPlan.want("ui_roulette")) {
                ctx.waitTicks(140); // let the casino scene's own payout check finish first
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "toy_casino"));
                ctx.waitTicks(120); // the scene's own spins finish
                sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.interaction.Blackjack.give(server.getPlayerList().getPlayers().get(0), 100));
                final net.minecraft.core.BlockPos wheel = new net.minecraft.core.BlockPos(1, SceneStage.Y + 1, -1);
                ctx.runOnClient(mc -> mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.casino.RouletteBoardScreen(wheel)));
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_roulette_board");
                double[] drag = ctx.computeOnClient(mc -> {
                    var rs = (com.beckytidus.girlfriendmod.client.casino.RouletteBoardScreen) mc.gui.screen();
                    int[] a = rs.testTrayChip(25), b = rs.testSpotCentre(38), c = rs.testSpotCentre(17), d = rs.testTrayChip(5);
                    double sc = mc.getWindow().getGuiScale();
                    return new double[]{a[0] * sc, a[1] * sc, b[0] * sc, b[1] * sc, c[0] * sc, c[1] * sc, d[0] * sc, d[1] * sc};
                });
                ctx.getInput().setCursorPos(drag[0], drag[1]);
                ctx.waitTicks(1);
                ctx.getInput().holdMouse(0);
                ctx.waitTicks(1);
                for (int k = 1; k <= 8; k++) {
                    ctx.getInput().setCursorPos(drag[0] + (drag[2] - drag[0]) * k / 8, drag[1] + (drag[3] - drag[1]) * k / 8);
                    ctx.waitTicks(1);
                }
                ctx.getInput().releaseMouse(0);
                ctx.waitTicks(1);
                // pick the 5 chip, then click 17
                ctx.getInput().setCursorPos(drag[6], drag[7]);
                ctx.getInput().pressMouse(0);
                ctx.waitTicks(1);
                ctx.getInput().setCursorPos(drag[4], drag[5]);
                ctx.getInput().pressMouse(0);
                ctx.waitTicks(2);
                int placed = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.casino.RouletteBoardScreen rs ? rs.testOnTable() : -1);
                ctx.takeScreenshot("ui_roulette_chips");
                boolean camTop = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active && com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch > 35);
                boolean vivian = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.interaction.Casino.croupierAt(wheel));
                int before = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.interaction.Blackjack.chips(server.getPlayerList().getPlayers().get(0)));
                ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.casino.RouletteBoardScreen rs) rs.testSpin(); });
                ctx.waitTicks(30);
                ctx.takeScreenshot("ui_roulette_spinning");
                ctx.waitTicks(80);
                ctx.takeScreenshot("ui_roulette_result");
                String res = sp.getServer().computeOnServer(server -> server.overworld().getBlockEntity(wheel) instanceof com.beckytidus.girlfriendmod.block.CasinoBlockEntity b ? b.result : "");
                int after = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.interaction.Blackjack.chips(server.getPlayerList().getPlayers().get(0)));
                String[] rf = res.split("\\|");
                int expect = rf.length >= 6 ? before - 30 + com.beckytidus.girlfriendmod.interaction.Casino.boardTotal(com.beckytidus.girlfriendmod.interaction.Casino.parseBets(rf[5]), Integer.parseInt(rf[1])) : -999;
                boolean rOk = placed == 30 && camTop && vivian && rf.length >= 9 && rf[2].equals("board") && after == expect;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK roulette_board placed={} topDown={} vivian={} result='{}' chips {} -> {} (expected {}) {}", placed, camTop, vivian, res, before, after, expect, rOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> { if (mc.gui.screen() != null) mc.gui.screen().onClose(); });
                boolean gone = false;
                for (int vw = 0; vw < 8 && !gone; vw++) { // (closing the board tells the server; give it a moment on a busy run)
                    ctx.waitTicks(5);
                    gone = sp.getServer().computeOnServer(server -> !com.beckytidus.girlfriendmod.interaction.Casino.croupierAt(wheel));
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK roulette_leave vivianGone={} {}", gone, gone ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(5);
            }
            // cooking together with the real keyboard: Space chops, the arrow keys stir, holding Space heats
            if (TestPlan.want("ui_cooking")) {
                ctx.runOnClient(mc -> {
                    var cs = new com.beckytidus.girlfriendmod.client.extra.CookingScreen(net.minecraft.core.BlockPos.ZERO, -1);
                    mc.gui.setScreen(cs);
                    cs.testPick(0);
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_cooking_chop");
                boolean holding = false;
                int shotStage = 1;
                for (int t = 0; t < 900; t++) {
                    float[] st = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.CookingScreen cs ? cs.testState() : null);
                    if (st == null) {
                        String now = ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF cooking test: screen became {} at tick {} (last stage {})", now, t, shotStage);
                        break;
                    }
                    if (st[0] >= 4) break;
                    if (st[0] != shotStage) {
                        shotStage = (int) st[0];
                        ctx.takeScreenshot("ui_cooking_" + (shotStage == 2 ? "stir" : "heat"));
                    }
                    if (st[0] == 1 && st[4] > 0) ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                    else if (st[0] == 2 && st[3] > 0 && t % 4 == 0) ctx.getInput().pressKey((int) st[3]);
                    else if (st[0] == 3) {
                        if (!holding && st[5] < -0.03f) { ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE); holding = true; }
                        else if (holding && st[5] > 0.03f) { ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE); holding = false; }
                    }
                    ctx.waitTicks(1);
                }
                if (holding) ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                ctx.waitTicks(2);
                ctx.takeScreenshot("ui_cooking_done");
                String res = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.CookingScreen cs
                    ? java.util.Arrays.toString(cs.testState()) + " '" + cs.testResult() + "'" : "closed");
                float[] fin = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.CookingScreen cs ? cs.testState() : new float[]{0, 0, 0});
                boolean cookOk = fin[0] == 4 && fin[2] == 3 && res.contains("Perfect");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK cooking_keys {} {}", res, cookOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                ctx.waitTicks(5);
            }
            // the start-up lock, through real key/char input: dots show, a wrong Enter starts over, Backspace fixes a slip,
            // caps don't matter, and key codes alone also work (uses a throwaway test secret, never the real one)
            if (TestPlan.want("ui_startup_lock")) {
                final String th = "8c386bba9b616bd0816c2bf26509d25dd304bd9656c5e1df63b4abea459ad4ae"; // "testpassword1"
                boolean[] r = new boolean[7];
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(th); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()); });
                ctx.waitTicks(5);
                ctx.getInput().typeChars("hello");
                ctx.waitTicks(2);
                ctx.takeScreenshot("ui_startup_lock_dots");
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
                ctx.waitTicks(2);
                ctx.takeScreenshot("ui_startup_lock_wrong");
                r[0] = ctx.computeOnClient(mc -> !com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked() && mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake);
                ctx.getInput().typeChars("testpassworx");
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE);
                r[1] = ctx.computeOnClient(mc -> !com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                ctx.getInput().typeChars("d1");
                ctx.waitTicks(5);
                ctx.takeScreenshot("ui_startup_lock_open");
                r[2] = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked() && mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen);
                // caps lock / shift
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(th); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()); });
                ctx.waitTicks(3);
                ctx.getInput().typeChars("TestPassword1");
                ctx.waitTicks(3);
                r[3] = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                // key codes only (no text events), letters then number row then numpad 1
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(th); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()); });
                ctx.waitTicks(3);
                for (char c : "testpassword".toCharArray()) { ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_A + (c - 'a')); ctx.waitTicks(1); }
                ctx.waitTicks(2);
                r[4] = ctx.computeOnClient(mc -> !com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                String counts = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake f ? f.testCounts() : String.valueOf(mc.gui.screen()));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF startup_lock key path after letters: {}", counts);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1); // number-row 1
                ctx.waitTicks(3);
                r[5] = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                // numpad digits too
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(th); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()); });
                ctx.waitTicks(3);
                for (char c : "testpassword".toCharArray()) { ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_A + (c - 'a')); ctx.waitTicks(1); }
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_NUMPAD1);
                ctx.waitTicks(3);
                boolean numpad = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF startup_lock numpad path {}", numpad);
                // r[4]/r[5]/numpad are the key-code backup only: vanilla's global key handler can take some keys (D here)
                // before a screen sees them, so they're logged, not required; real typing always sends text, which r[0..3] cover
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF startup_lock key-code backup: letters={} numberRow={}", r[4], r[5]);
                // the game swapping the lock screen for a fresh one mid-typing keeps what was typed
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(th); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()); });
                ctx.waitTicks(3);
                ctx.getInput().typeChars("testpass");
                ctx.runOnClient(mc -> mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.StartupLock.Fake()));
                ctx.waitTicks(2);
                ctx.getInput().typeChars("word1");
                ctx.waitTicks(3);
                r[6] = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.StartupLock.isUnlocked());
                boolean ok = r[0] && r[1] && r[2] && r[3] && r[4] && r[5] && numpad && r[6];
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK startup_lock {} {}", java.util.Arrays.toString(r), ok ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.StartupLock.testLock(null); mc.gui.setScreen(null); });
                ctx.waitTicks(5);
            }
            // the Cuddle Animation Studio: an export on the clipboard is imported (in two packets), shows under Mine, plays right away, and can be removed
            if (TestPlan.want("ui_studio")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "toy_sweet"));
                ctx.waitTicks(20);
                String text;
                try (java.io.InputStream in = SceneShots.class.getResourceAsStream("/studio_test_bundle.json")) {
                    text = in == null ? "" : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                } catch (java.io.IOException e) {
                    text = "";
                }
                final String bundle = text;
                String[] status = new String[2];
                int[] parts = new int[1];
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) g = gg;
                    mc.keyboardHandler.setClipboard("just some text");
                    status[0] = g == null ? "no girl" : com.beckytidus.girlfriendmod.client.screen.StudioClient.importClipboard(g);
                    mc.keyboardHandler.setClipboard(bundle);
                    parts[0] = com.beckytidus.girlfriendmod.client.screen.StudioClient.chunks(bundle.trim()).size();
                    status[1] = g == null ? "no girl" : com.beckytidus.girlfriendmod.client.screen.StudioClient.importClipboard(g);
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_bad_clipboard says=\"{}\" {}", status[0], status[0] != null && !status[0].equals("no girl") ? "PASS" : "FAIL");
                ctx.waitTicks(30);
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    String playing = g != null && g.getSession() != null ? g.getSession().def().id : "none";
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("studio_test");
                    boolean files = java.nio.file.Files.exists(com.beckytidus.girlfriendmod.content.StudioImport.root().resolve("interactions/studio/studio_test.json"))
                        && java.nio.file.Files.exists(com.beckytidus.girlfriendmod.content.StudioImport.root().resolve("animations/studio/studio_test_her.json"));
                    boolean anims = com.beckytidus.girlfriendmod.content.GirlfriendContent.animation("studio_test_her") != null && com.beckytidus.girlfriendmod.content.GirlfriendContent.animation("studio_test_you") != null;
                    boolean ok = status[1] == null && parts[0] >= 2 && "studio_test".equals(playing) && def != null && "mine".equals(def.category) && files && anims;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_import chars={} packets={} sent={} playing={} category={} files={} anims={} {}",
                        bundle.length(), parts[0], status[1] == null ? "yes" : status[1], playing, def == null ? "-" : def.category, files, anims, ok ? "PASS" : "FAIL");
                });
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_client_has_it {}",
                    com.beckytidus.girlfriendmod.content.GirlfriendContent.animation("studio_test_her") != null ? "PASS" : "FAIL"));
                ctx.takeScreenshot("ui_studio_playing");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null && g.getSession() != null) g.getSession().stop(SceneStage.player(server));
                });
                ctx.waitTicks(10);
                List<String> mine = new ArrayList<>();
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) g = gg;
                    if (g == null) return;
                    var screen = new com.beckytidus.girlfriendmod.client.screen.InteractionsScreen(g, null);
                    mc.gui.setScreen(screen);
                    mine.addAll(screen.testMine());
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_mine_tab listed={} {}", mine, mine.contains("Studio test") ? "PASS" : "FAIL");
                ctx.waitTicks(5);
                ctx.takeScreenshot("ui_studio_mine_tab");
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) g = gg;
                    if (g != null) com.beckytidus.girlfriendmod.client.screen.StudioClient.remove(g, "studio_test");
                });
                ctx.waitTicks(20);
                List<String> after = new ArrayList<>();
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.InteractionsScreen s2) after.addAll(s2.testMine());
                });
                sp.getServer().runOnServer(server -> {
                    boolean gone = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("studio_test") == null
                        && !java.nio.file.Files.exists(com.beckytidus.girlfriendmod.content.StudioImport.root().resolve("interactions/studio/studio_test.json"))
                        && !java.nio.file.Files.exists(com.beckytidus.girlfriendmod.content.StudioImport.root().resolve("animations/studio/studio_test_her.json"));
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_remove gone={} listedAfter={} {}", gone, after, gone && !after.contains("Studio test") ? "PASS" : "FAIL");
                });
                ctx.takeScreenshot("ui_studio_mine_after_remove");
                ctx.runOnClient(mc -> {
                    int size = 0;
                    boolean title = false;
                    try (java.io.InputStream in = com.beckytidus.girlfriendmod.client.screen.StudioClient.class.getResourceAsStream("/girlfriend-studio.html")) {
                        if (in != null) {
                            String page = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                            size = page.length();
                            title = page.contains("Cuddle Animation Studio") && page.contains("back_hug");
                        }
                    } catch (java.io.IOException ignored) {
                    }
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK studio_page_in_jar kb={} {}", size / 1024, size > 100_000 && title ? "PASS" : "FAIL");
                    mc.gui.setScreen(null);
                });
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // /girlfriend city far from everything else, then the Road Planner across one of its streets
            if (TestPlan.want("city_build")) {
                String cityRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    pl.teleportTo(lvl, 2000.5, SceneStage.Y + 1, 2000.5, java.util.Set.of(), 0, 0, true);
                    long t0 = System.currentTimeMillis();
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend city 5");
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[city] size 5: {} blocks in {} ms", com.beckytidus.girlfriendmod.city.CityBuilder.lastBlocks, System.currentTimeMillis() - t0);
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int g = com.beckytidus.girlfriendmod.city.CityBuilder.lastGround, P = com.beckytidus.girlfriendmod.city.CityBuilder.P;
                    java.util.function.BiFunction<Integer, int[], String> at = (y, xz) -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getKey(lvl.getBlockState(new net.minecraft.core.BlockPos(o.getX() + xz[0], y, o.getZ() + xz[1])).getBlock()).getPath();
                    String lane = at.apply(g, new int[]{3, P + 18});            // a north-south street, lane
                    String centre = at.apply(g, new int[]{5, P + 18});          // its centre line (dashed)
                    String walk = at.apply(g, new int[]{0, P + 18});            // sidewalk
                    String deck = at.apply(g + 9, new int[]{P + 18, 3});        // highway deck over the north avenue
                    String pillar = at.apply(g + 4, new int[]{7, 0});           // a pillar under it (local x 7)
                    String ramp = at.apply(g + 4, new int[]{-(com.beckytidus.girlfriendmod.city.CityBuilder.RAMP / 2), 3});
                    var cafe = com.beckytidus.girlfriendmod.city.CityBuilder.lastCafe;
                    boolean coffee = false;
                    if (cafe != null) for (int dx = -12; dx <= 12; dx++) for (int dz = -16; dz <= 2; dz++)
                        if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(cafe.offset(dx, 1, dz)).getBlock()).getPath().equals("coffee_maker")) coffee = true;
                    return "sky=" + com.beckytidus.girlfriendmod.city.CityBuilder.lastSkyscrapers + " tallest=" + com.beckytidus.girlfriendmod.city.CityBuilder.lastTallest
                        + " " + lane + "/" + centre + "/" + walk + "/" + deck + "/" + pillar + "/" + ramp + "/coffee=" + coffee + "/lots=" + com.beckytidus.girlfriendmod.city.CityBuilder.lastLots
                        + "/blocks=" + com.beckytidus.girlfriendmod.city.CityBuilder.lastBlocks;
                });
                // the elevator pads and the penthouse
                String liftRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var pads = com.beckytidus.girlfriendmod.city.CityBuilder.lastElevators;
                    if (pads.isEmpty()) return "no pads";
                    var lobby = pads.get(0);
                    boolean up = com.beckytidus.girlfriendmod.block.ElevatorBlock.ride(lvl, pl, lobby, true);
                    double rose = pl.getY() - lobby.getY();
                    var ph = com.beckytidus.girlfriendmod.city.CityBuilder.lastPenthouse;
                    String couch = ph == null ? "none" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(ph.offset(3, 0, 5)).getBlock()).getPath();
                    String bed = ph == null ? "none" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(ph.offset(-4, 0, 1)).getBlock()).getPath();
                    var safePos = com.beckytidus.girlfriendmod.city.PenthouseSuite.lastSafe;
                    int chips = 0, emeralds = 0;
                    if (safePos != null && lvl.getBlockEntity(safePos) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity box)
                        for (int i = 0; i < box.getContainerSize(); i++) {
                            var st = box.getItem(i);
                            if (st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CASINO_CHIP)) chips += st.getCount();
                            if (st.is(net.minecraft.world.item.Items.EMERALD) || st.is(net.minecraft.world.item.Items.EMERALD_BLOCK)) emeralds += st.getCount();
                        }
                    String safeInfo = " safe=" + chips + "chips/" + emeralds + "emeralds ads=" + com.beckytidus.girlfriendmod.city.Ads.placed;
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend penthouse");
                    double phDist = ph == null ? -1 : Math.sqrt(pl.distanceToSqr(ph.getX() + 3.5, ph.getY(), ph.getZ() + 6.5));
                    // /girlfriend penthouse brought her along: send her back to the stage so the other tests find her
                    var her = SceneStage.girl();
                    if (her != null) {
                        her.setFollowingQuiet(false);
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    return "pads=" + pads.size() + " up=" + up + " rose=" + (int) rose + " couch=" + couch + " bed=" + bed + " phDist=" + (int) phDist + safeInfo;
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_elevator {} {}", liftRes,
                    liftRes.contains("up=true") && !liftRes.contains("rose=0") && liftRes.contains("couch=couch") && liftRes.contains("bed=double_bed") && liftRes.contains("phDist=0")
                        && liftRes.contains("safe=891chips/") && !liftRes.contains("/0emeralds") && !liftRes.contains("ads=0") ? "PASS" : "FAIL");
                // a picture inside the penthouse
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var ph = com.beckytidus.girlfriendmod.city.CityBuilder.lastPenthouse;
                    if (ph != null) pl.teleportTo(server.overworld(), ph.getX() + 12.5, ph.getY() + 1.2, ph.getZ() + 12.5, java.util.Set.of(), 135f, 15f, true);
                });
                ctx.waitTicks(60);
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                ctx.takeScreenshot("city_penthouse");
                // the bedroom wall with the safe, the terrace with the pool, then the lit-up suite from outside at night
                double[][] phViews = {{4.5, 1.2, 8.5, 180, 8}, {12.5, 1.6, 22.5, 180, 4}, {12.5, 1.2, 20.5, 180, 4}};
                String[] phNames = {"penthouse_bedroom_safe", "penthouse_terrace", "penthouse_outside_night"};
                for (int v = 0; v < phViews.length; v++) {
                    double[] vw = phViews[v];
                    int vi = v;
                    sp.getServer().runOnServer(server -> {
                        var o2 = com.beckytidus.girlfriendmod.city.PenthouseSuite.lastOrigin;
                        if (vi == 2) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000");
                        if (o2 != null) server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), o2.getX() + vw[0], o2.getY() + vw[1], o2.getZ() + vw[2],
                            java.util.Set.of(), (float) vw[3], (float) vw[4], true);
                    });
                    if (vi == 2) ctx.runOnClient(mc -> {
                        var o2 = com.beckytidus.girlfriendmod.city.PenthouseSuite.lastOrigin;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o2.getX() + 34, o2.getY() + 6, o2.getZ() + 36);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 135;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 4;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(50);
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    ctx.takeScreenshot(phNames[v]);
                }
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_build {} {}", cityRes,
                    cityRes.contains(" black_concrete/") && !cityRes.startsWith("sky=0 ") && com.beckytidus.girlfriendmod.city.CityBuilder.lastTallest >= 80 && cityRes.contains("/smooth_stone/polished_blackstone/stone_bricks/stone_bricks/coffee=true") && cityRes.contains("park")
                        && cityRes.contains("cafe") ? "PASS" : "FAIL");
                ctx.waitTicks(20);
                // pictures: from high above, from the street, and from the highway (you stand under each camera so those chunks are drawn)
                int oldView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                movePlayer(sp, com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getX() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan / 2.0,
                    com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan + 20);
                ctx.waitTicks(60);
                ctx.runOnClient(mc -> {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int span = com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + span / 2.0, o.getY() + 30, o.getZ() + span + 14);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 30;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(100);
                ctx.takeScreenshot("city_aerial");
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000"));
                ctx.waitTicks(30);
                ctx.takeScreenshot("city_night_screens");
                var wall = com.beckytidus.girlfriendmod.city.Ads.lastWall;
                var wallF = com.beckytidus.girlfriendmod.city.Ads.lastWallFacing;
                if (wall != null) {
                    double camX = wall.getX() + 0.5 + wallF.getStepX() * 8.5, camZ = wall.getZ() + 0.5 + wallF.getStepZ() * 8.5;
                    movePlayer(sp, camX, camZ);
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(camX, wall.getY() + 6, camZ);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = wallF.getOpposite().toYRot();
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = -14;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(60);
                    ctx.takeScreenshot("city_video_wall_night");
                }
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                movePlayer(sp, com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getX() + com.beckytidus.girlfriendmod.city.CityBuilder.P + 5.5,
                    com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.P * 2 + 26);
                ctx.runOnClient(mc -> {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int P = com.beckytidus.girlfriendmod.city.CityBuilder.P;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + P + 5.5, o.getY() + 2.6, o.getZ() + P * 2 + 30);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 2;
                });
                ctx.waitTicks(40);
                ctx.takeScreenshot("city_street");
                movePlayer(sp, com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getX() - 34, com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getZ() + 16);
                ctx.runOnClient(mc -> {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() - 30.5, o.getY() + 6, o.getZ() + 3.5);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = -90;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 6;
                });
                ctx.waitTicks(60);
                ctx.takeScreenshot("city_highway_ramp");
                if (com.beckytidus.girlfriendmod.city.CityBuilder.lastCafe != null)
                    movePlayer(sp, com.beckytidus.girlfriendmod.city.CityBuilder.lastCafe.getX() + 0.5, com.beckytidus.girlfriendmod.city.CityBuilder.lastCafe.getZ() + 12);
                ctx.runOnClient(mc -> {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int P = com.beckytidus.girlfriendmod.city.CityBuilder.P;
                    var cafe = com.beckytidus.girlfriendmod.city.CityBuilder.lastCafe;
                    if (cafe != null) {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(cafe.getX() + 0.5, cafe.getY() + 3, cafe.getZ() + 9);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 12;
                    }
                });
                ctx.waitTicks(40);
                ctx.takeScreenshot("city_cafe");
                // the gas station and the club, from the street
                for (String lotKind : new String[]{"gas", "club", "customs"}) {
                    int li = com.beckytidus.girlfriendmod.city.CityBuilder.lastLots.indexOf(lotKind);
                    if (li < 0) continue;
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int P = com.beckytidus.girlfriendmod.city.CityBuilder.P, R = com.beckytidus.girlfriendmod.city.CityBuilder.ROAD;
                    int size = (com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan - R) / P;
                    double lx = o.getX() + (li / size) * P + R + 13, lz = o.getZ() + (li % size) * P + R + (lotKind.equals("gas") ? -6 : 36);
                    movePlayer(sp, lx, lz);
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(lx, o.getY() + 5, lz);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = lotKind.equals("gas") ? 0 : 180;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 12;
                    });
                    ctx.waitTicks(40);
                    ctx.takeScreenshot("city_lot_" + lotKind);
                }
                movePlayer(sp, com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getX() + com.beckytidus.girlfriendmod.city.CityBuilder.P + 5.5,
                    com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan + 56);
                // the Road Planner: an avenue from outside the city straight into one of its streets, then undo
                String roadRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int g = com.beckytidus.girlfriendmod.city.CityBuilder.lastGround, P = com.beckytidus.girlfriendmod.city.CityBuilder.P;
                    var a = new net.minecraft.core.BlockPos(o.getX() + P + 5, g, o.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan + 40);
                    var b = new net.minecraft.core.BlockPos(o.getX() + P + 5, g, o.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan - 6);
                    String msg = com.beckytidus.girlfriendmod.city.RoadBuilder.build(lvl, pl, a, b, com.beckytidus.girlfriendmod.city.RoadBuilder.Kind.AVENUE);
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    String mid = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(a.offset(0, 0, -23)).getBlock()).getPath();
                    return msg + " | mid=" + mid + " len=" + com.beckytidus.girlfriendmod.city.RoadBuilder.lastLength + " junctions=" + com.beckytidus.girlfriendmod.city.RoadBuilder.lastJunctions;
                });
                ctx.runOnClient(mc -> {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int P = com.beckytidus.girlfriendmod.city.CityBuilder.P, span = com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + P + 5.5, o.getY() + 16, o.getZ() + span + 52);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 28;
                });
                ctx.waitTicks(60);
                ctx.takeScreenshot("city_road_planner");
                // downtown: fly up over the middle of the park (as a spectator, your own eyes) and look at the towers around it, by day and by night
                {
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    var mid = com.beckytidus.girlfriendmod.city.CityBuilder.lastPark != null ? com.beckytidus.girlfriendmod.city.CityBuilder.lastPark : o;
                    double cx = mid.getX() + 0.5, cz = mid.getZ() + 0.5;
                    ctx.runOnClient(mc -> {
                        mc.gui.setScreen(null);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                    });
                    String oldMode = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.getGameModeForPlayer().getName());
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode spectator @a"));
                    double[][] views = {{180, -6, 24, 0}, {90, -6, 24, 0}, {0, -6, 24, 0}, {225, 14, 60, 20}};
                    String[] names = {"city_downtown_north", "city_downtown_west", "city_downtown_south", "city_downtown_high"};
                    for (int v = 0; v < views.length; v++) {
                        double[] vw = views[v];
                        sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            pl.teleportTo(server.overworld(), cx + vw[3], o.getY() + vw[2], cz + vw[3], java.util.Set.of(), (float) vw[0], (float) vw[1], true);
                        });
                        ctx.waitTicks(v == 0 ? 100 : 40);
                        ctx.runOnClient(mc -> mc.gui.setScreen(null));
                        ctx.takeScreenshot(names[v]);
                    }
                    sp.getServer().runOnServer(server -> {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000");
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.teleportTo(server.overworld(), cx, o.getY() + 24, cz, java.util.Set.of(), 180f, -6f, true);
                    });
                    ctx.waitTicks(60);
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    ctx.takeScreenshot("city_downtown_night");
                    sp.getServer().runOnServer(server -> {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000");
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode " + oldMode + " @a");
                    });
                    ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                    // the park from its south gate
                    var park = com.beckytidus.girlfriendmod.city.CityBuilder.lastPark;
                    if (park != null) {
                        movePlayer(sp, park.getX() + 0.5, park.getZ() + 18);
                        ctx.waitTicks(40);
                        ctx.runOnClient(mc -> {
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(park.getX() + 0.5, park.getY() + 6, park.getZ() + 16);
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 18;
                        });
                        ctx.waitTicks(30);
                        ctx.takeScreenshot("city_park");
                    }
                }
                ctx.runOnClient(mc -> mc.options.renderDistance().set(oldView));
                String undoRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String m = com.beckytidus.girlfriendmod.city.RoadBuilder.undo(pl);
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    var o = com.beckytidus.girlfriendmod.city.CityBuilder.lastOrigin;
                    int g = com.beckytidus.girlfriendmod.city.CityBuilder.lastGround, P = com.beckytidus.girlfriendmod.city.CityBuilder.P;
                    var a = new net.minecraft.core.BlockPos(o.getX() + P + 5, g, o.getZ() + com.beckytidus.girlfriendmod.city.CityBuilder.lastSpan + 20);
                    return m + " | after=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(a).getBlock()).getPath();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK road_planner {} || {} {}", roadRes, undoRes,
                    roadRes.contains("mid=polished_blackstone") && roadRes.contains("junctions=") && !roadRes.contains("junctions=0") && undoRes.contains("after=grass_block") ? "PASS" : "FAIL");
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.waitTicks(40);
            }
            // the casino: built on its own far away, games and the bar placed, girls on the floor, one flirts and she shuts it down
            if (TestPlan.want("city_casino")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String casinoRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    pl.teleportTo(lvl, 3000.5, SceneStage.Y + 1, 3000.5, java.util.Set.of(), 0, 0, true);
                    com.beckytidus.girlfriendmod.city.CityBuilder.buildCasino(lvl, pl.blockPosition(), () -> {
                        com.beckytidus.girlfriendmod.city.CityBuilder.furnishCasino(lvl, pl);
                        com.beckytidus.girlfriendmod.city.CityLife.save(lvl, 0, 0, 0, com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino.getY(),
                            com.beckytidus.girlfriendmod.city.CityBuilder.casinoFloor(), com.beckytidus.girlfriendmod.city.CityBuilder.casinoBar());
                    });
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    var c = com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino;
                    java.util.Map<String, Integer> found = new java.util.TreeMap<>();
                    for (int x = 0; x < 26; x++) for (int z = 0; z < 26; z++) for (int y = 1; y <= 3; y++) {
                        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(c.offset(x, y, z)).getBlock()).getPath();
                        if (id.matches("slot_machine|blackjack_table|roulette_table|pool_table|kitchen_counter|bar_stool|arcade_cabinet|love_jukebox")) found.merge(id, 1, Integer::sum);
                    }
                    String sign = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(c.offset(2, 9, 24)).getBlock()).getPath();
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    com.beckytidus.girlfriendmod.city.CityLife.fillCasino(lvl, place);
                    int girls = lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.FriendEntity.class, new net.minecraft.world.phys.AABB(c).inflate(30), f -> f.isStranger()).size();
                    // walk her in with you, by the slots
                    var g = SceneStage.girl();
                    var door = com.beckytidus.girlfriendmod.city.CityBuilder.casinoFloor();
                    pl.teleportTo(lvl, door.getX() + 0.5, door.getY(), door.getZ() + 5.5, java.util.Set.of(), 180, 0, true);
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(door.getX() + 3.5, door.getY(), door.getZ() + 6.5);
                    }
                    return found + " sign=" + sign + " girls=" + girls;
                });
                ctx.waitTicks(40);
                ctx.runOnClient(mc -> {
                    var c = com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino;
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(c.getX() + 13, c.getY() + 4, c.getZ() + 40);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 4;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(30);
                ctx.takeScreenshot("casino_front");
                ctx.runOnClient(mc -> {
                    var c = com.beckytidus.girlfriendmod.city.CityBuilder.lastCasino;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(c.getX() + 13, c.getY() + 7, c.getZ() + 22);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 28;
                });
                ctx.waitTicks(20);
                ctx.takeScreenshot("casino_floor");
                // a girl walks up and flirts; she steps in
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var g = SceneStage.girl();
                    com.beckytidus.girlfriendmod.entity.FriendEntity girl = null;
                    for (var f : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.FriendEntity.class, pl.getBoundingBox().inflate(30), f -> f.role() == com.beckytidus.girlfriendmod.entity.FriendEntity.PATRON)) girl = f;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF FLIRT test girl={} her={}", girl != null, g != null);
                    if (girl != null && g != null) com.beckytidus.girlfriendmod.city.CityLife.start(pl, girl, g);
                });
                String flirt = "";
                for (int i = 0; i < 60 && !flirt.equals("done"); i++) {
                    ctx.waitTicks(20);
                    flirt = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.CityLife.lastFlirt);
                    if (flirt.equals("shut down") || flirt.equals("left")) {
                        ctx.runOnClient(mc -> {
                            var pl = mc.player;
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(pl.getX() + 4, pl.getY() + 2.2, pl.getZ() + 4);
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 135;
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 15;
                        });
                    }
                }
                ctx.takeScreenshot("casino_flirt");
                String finalFlirt = flirt;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_casino {} flirt={} {}", casinoRes, finalFlirt,
                    casinoRes.contains("slot_machine=16") && casinoRes.contains("blackjack_table") && casinoRes.contains("roulette_table") && casinoRes.contains("pool_table")
                        && casinoRes.contains("bar_stool") && casinoRes.contains("sign=pearlescent_froglight") && !casinoRes.contains("girls=0") && finalFlirt.equals("done") ? "PASS" : "FAIL");
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    if (her != null) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.waitTicks(40);
            }
            // the airport: /girlfriend airport builds runway, taxiway, apron, terminal with jet bridges, tower, hangars, airliners and a jumbo, and parks fighters
            if (TestPlan.want("city_airport")) {
                String res = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true); // keep the stage (and her, once she's back there) loaded while we're away
                    pl.teleportTo(lvl, -6000.5, SceneStage.Y + 1, -6000.5, java.util.Set.of(), 180, 0, true);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend airport");
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    var o = com.beckytidus.girlfriendmod.city.AirportBuilder.lastOrigin;
                    if (o == null) return "no airport";
                    java.util.function.Function<net.minecraft.core.BlockPos, String> id = q -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(q).getBlock()).getPath();
                    String runway = id.apply(o.offset(200, 0, 5)), glass = id.apply(o.offset(201, 3, 100));
                    int signLights = 0;
                    for (int x = 225; x <= 265; x++) for (int y = 5; y <= 12; y++) if (id.apply(o.offset(x, y, 129)).equals("pearlescent_froglight")) signLights++;
                    String sign = "lights" + signLights;
                    var hangars = com.beckytidus.girlfriendmod.city.AirportBuilder.lastHangars;
                    String shell = hangars.isEmpty() ? "-" : id.apply(new net.minecraft.core.BlockPos(hangars.get(0).getX(), o.getY() + 14, hangars.get(0).getZ()));
                    int planeBlocks = 0;
                    for (int x = 190; x <= 260; x++) for (int z = 30; z <= 92; z++) for (int y = 1; y <= 22; y++) if (!lvl.getBlockState(o.offset(x, y, z)).isAir()) planeBlocks++;
                    int jets = lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.JetEntity.class, new net.minecraft.world.phys.AABB(o).inflate(420)).size();
                    var base = com.beckytidus.girlfriendmod.city.AirportBuilder.lastTowerBase;
                    String rode = "no tower";
                    if (base != null) {
                        pl.teleportTo(lvl, base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, java.util.Set.of(), 180, 10, true);
                        boolean ok = com.beckytidus.girlfriendmod.block.ElevatorBlock.ride(lvl, pl, base, true);
                        rode = ok + "@" + (int) (pl.getY() - base.getY());
                    }
                    var spot = com.beckytidus.girlfriendmod.city.AirportBuilder.load(server);
                    // she came along (the build's call and the elevator): send her back to the stage now, while her chunk is still loaded
                    for (var her : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.GirlFriendEntity.class, new net.minecraft.world.phys.AABB(o).inflate(450),
                        h -> !(h instanceof com.beckytidus.girlfriendmod.entity.FriendEntity))) {
                        her.stopRiding();
                        her.setFollowingQuiet(false); // (the build called her over, so she'd follow you around the airport)
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    return "runway=" + runway + " glass=" + glass + " sign=" + sign + " hangars=" + hangars.size() + " shell=" + shell + " jumbo=" + planeBlocks
                        + " planes=" + com.beckytidus.girlfriendmod.city.AirportBuilder.lastPlanes.size() + " jets=" + jets + " tower=" + rode + " saved=" + (spot != null);
                });
                ctx.waitTicks(40);
                ctx.takeScreenshot("airport_tower_cab");
                var o = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.AirportBuilder.lastOrigin);
                if (o != null) {
                    ctx.runOnClient(mc -> {
                        mc.gui.setScreen(null);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    });
                    String oldMode = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.getGameModeForPlayer().getName());
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode spectator @a"));
                    // {x, y, z, yaw, pitch} from the corner
                    double[][] views = {{252, 40, 12, 0, 28}, {262, 8, 62, 90, 6}, {252, 3, 99, 160, 2}, {40, 9, 30, 210, 10}, {110, 5, 58, 0, 6}, {300, 30, 160, 135, 18}, {60, 40, 120, 225, 25}};
                    String[] names = {"airport_aerial", "airport_jumbo_side", "airport_jumbo_gate", "airport_taxiway", "airport_hangar", "airport_terminal", "airport_hangars_high"};
                    for (int v = 0; v < views.length; v++) {
                        double[] vw = views[v];
                        sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), o.getX() + vw[0], o.getY() + vw[1], o.getZ() + vw[2],
                            java.util.Set.of(), (float) vw[3], (float) vw[4], true));
                        ctx.waitTicks(v == 0 ? 120 : 50);
                        ctx.runOnClient(mc -> mc.gui.setScreen(null));
                        ctx.takeScreenshot(names[v]);
                    }
                    // the runway lights at night
                    sp.getServer().runOnServer(server -> {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000");
                        server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), o.getX() - 20, o.getY() + 14, o.getZ() + 11, java.util.Set.of(), -90f, 12f, true);
                    });
                    ctx.waitTicks(60);
                    ctx.takeScreenshot("airport_runway_night");
                    sp.getServer().runOnServer(server -> {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000");
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamemode " + oldMode + " @a");
                        server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    });
                    ctx.waitTicks(5);
                    sp.getServer().runOnServer(server -> server.overworld().setChunkForced(0, 0, false));
                    ctx.runOnClient(SceneShots::restore);
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_airport {} {}", res,
                    res.contains("runway=gray_concrete") && res.contains("glass=glass") && !res.contains("sign=lights0") && res.contains("hangars=3")
                        && res.contains("shell=light_gray_concrete") && res.contains("planes=5") && res.contains("tower=true@4") && res.contains("saved=true")
                        && !res.contains("jets=0") && Integer.parseInt(res.replaceAll(".*jumbo=(\\d+).*", "$1")) > 1500 ? "PASS" : "FAIL");
                ctx.waitTicks(20);
            }
            // the fighter jet: she climbs in the back, the cannon and a heat-seeker hit a target (and not the wall behind it), then it takes off and climbs
            if (TestPlan.want("vehicle_jet")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    pl.teleportTo(lvl, 4000.5, y, 4000.5, java.util.Set.of(), 180, 0, true);
                    // a long clear strip to the north, a target and a wall behind it
                    for (int x = 3990; x <= 4010; x++) for (int z = 3700; z <= 4010; z++) for (int yy = y; yy < y + 12; yy++)
                        if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    for (int x = 3990; x <= 4010; x++) for (int z = 3700; z <= 4010; z++) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    for (int x = 3996; x <= 4004; x++) for (int yy = y; yy < y + 4; yy++) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, 3955), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                    return "ok";
                });
                // (the jet comes once you've arrived: spawned in the same tick as the teleport, your game never gets it)
                waitServerTicks(ctx, sp, 20);
                ctx.waitTicks(10);
                setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    var jet = new com.beckytidus.girlfriendmod.entity.JetEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.JET, lvl);
                    jet.snapTo(4000.5, y, 3995.5, 180, 0);
                    lvl.addFreshEntity(jet);
                    var g = SceneStage.girl();
                    String why = "no girl";
                    if (g != null) {
                        g.setNoAi(false);
                        g.stopRiding();
                        if (g.isSitting()) g.toggleSit();
                        g.setFollowingQuiet(false);
                        g.teleportTo(4002.5, y, 3997.5);
                        why = "sit=" + g.isSitting() + " int=" + g.getInteractionId() + " owner=" + pl.getUUID().equals(g.getOwnerUUID()) + " d=" + (int) g.distanceTo(jet);
                    }
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF JET her: {}", why);
                    com.beckytidus.girlfriendmod.entity.RideTalk.HEARD.clear();
                    jet.interact(pl, net.minecraft.world.InteractionHand.MAIN_HAND, jet.position());
                    String target = "";
                    var husk = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("husk"))
                        .create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    if (husk instanceof net.minecraft.world.entity.Mob m) {
                        m.snapTo(4000.5, y, 3960.5, 0, 0);
                        m.setNoAi(true);
                        m.setPersistenceRequired();
                        lvl.addFreshEntity(m);
                        target = m.getUUID().toString();
                    }
                    return jet.getPassengers().size() + " " + target;
                });
                for (int w = 0; w < 60 && !ctx.computeOnClient(mc -> mc.player.getVehicle() != null); w += 5) ctx.waitTicks(5);
                String[] su = setup.split(" ");
                int seats = Integer.parseInt(su[0]);
                java.util.UUID husk = su.length > 1 ? java.util.UUID.fromString(su[1]) : null;
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.player.setXRot(4); });
                ctx.waitTicks(30);
                ctx.takeScreenshot("jet_cockpit_ground");
                // the instruments: drawn at the top, clear of the date and "where" lines above and well above the chat and
                // the game's dismount hint below (down by the hotbar they covered the chat)
                String hud = ctx.computeOnClient(mc -> {
                    int[] r = com.beckytidus.girlfriendmod.client.jet.JetClient.lastStrip;
                    int h = mc.getWindow().getGuiScaledHeight();
                    boolean clear = r[3] > r[1] && r[1] >= 30 && r[3] < h / 2 - 16;
                    return "hud=" + (clear ? "clear" : "overlaps") + "(" + r[1] + ".." + r[3] + " of " + h + ")";
                });
                float hpBefore = sp.getServer().computeOnServer(server -> server.overworld().getEntity(husk) instanceof net.minecraft.world.entity.LivingEntity l ? l.getHealth() : -1f);
                ctx.runOnClient(mc -> mc.options.keyAttack.setDown(true));
                ctx.waitTicks(4);
                ctx.runOnClient(mc -> mc.options.keyAttack.setDown(false));
                ctx.waitTicks(5);
                float hpAfterGuns = sp.getServer().computeOnServer(server -> server.overworld().getEntity(husk) instanceof net.minecraft.world.entity.LivingEntity l ? l.getHealth() : 0f);
                int hitsBefore = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.jet.MissileEntity.hits);
                ctx.runOnClient(mc -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.beckytidus.girlfriendmod.jet.JetFirePayload(1)));
                ctx.waitTicks(50);
                int missileHits = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.jet.MissileEntity.hits) - hitsBefore;
                boolean huskGone = sp.getServer().computeOnServer(server -> !(server.overworld().getEntity(husk) instanceof net.minecraft.world.entity.LivingEntity l && l.isAlive()));
                int wall = sp.getServer().computeOnServer(server -> {
                    int n = 0;
                    for (int x = 3996; x <= 4004; x++) for (int yy = SceneStage.Y + 1; yy < SceneStage.Y + 5; yy++)
                        if (server.overworld().getBlockState(new net.minecraft.core.BlockPos(x, yy, 3955)).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)) n++;
                    return n;
                });
                // clear the wall out of the way, then take off: full throttle down the strip, then pull up
                sp.getServer().runOnServer(server -> {
                    for (int x = 3996; x <= 4004; x++) for (int yy = SceneStage.Y + 1; yy < SceneStage.Y + 5; yy++)
                        server.overworld().setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, 3955), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                });

                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                double startY = ctx.computeOnClient(mc -> mc.player.getVehicle() != null ? mc.player.getVehicle().getY() : 0);
                for (int i = 0; i < 12; i++) {
                    ctx.waitTicks(10);
                    int k = i;
                    ctx.runOnClient(mc -> { mc.player.setYRot(180); mc.player.setXRot(k < 5 ? 0 : -22); });
                }
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                ctx.waitTicks(40);
                ctx.takeScreenshot("jet_flying");
                String flight = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.JetEntity j
                    ? String.format(java.util.Locale.ROOT, "air=%s climb=%.1f speed=%.2f", j.airborne, j.getY() - startY, j.speed) : "not in jet");
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = mc.player.position().add(14, 4, 8);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 120;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 8;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("jet_side");
                String heard = sp.getServer().computeOnServer(server -> String.join(",", new java.util.TreeSet<>(com.beckytidus.girlfriendmod.entity.RideTalk.HEARD)));
                // a crash: fly it into a wall of stone at speed. A fireball, nobody hurt, no block broken, you're both set
                // down beside it, and a few seconds later the jet's back in your inventory
                int crash0 = com.beckytidus.girlfriendmod.entity.JetEntity.crashes;
                String wallUp = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.setHealth(pl.getMaxHealth());
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.JetEntity j)) return "nojet";
                    var fwd = Vec3.directionFromRotation(0, j.getYRot());
                    int n = 0;
                    for (int a = -6; a <= 6; a++) for (int up = -6; up <= 8; up++) {
                        var p = BlockPos.containing(j.getX() + fwd.x * 30 + fwd.z * a, j.getY() + up, j.getZ() + fwd.z * 30 - fwd.x * a);
                        server.overworld().setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        n++;
                    }
                    return "wall" + n;
                });
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; mc.player.setXRot(0); });
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                // stricter: his health never drops on the way in either (not just healed back after): the cockpit's up
                // front, so with the nose on the wall his head is "in" the stone; no suffocating in your seat
                float[] lowest = {99f};
                for (int w = 0; w < 120 && com.beckytidus.girlfriendmod.entity.JetEntity.crashes == crash0; w += 2) {
                    ctx.waitTicks(2);
                    float h = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getHealth());
                    lowest[0] = Math.min(lowest[0], h);
                }
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(6);
                ctx.takeScreenshot("jet_crash");
                // the wreck as your screen draws it: charred, on its belly, no canopy (it used to look like a parked jet)
                String drawn = ctx.computeOnClient(mc -> {
                    var ws = mc.level.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.JetEntity.class, mc.player.getBoundingBox().inflate(40), com.beckytidus.girlfriendmod.entity.JetEntity::wrecked);
                    if (ws.size() != 1) return "wreckDrawn=" + ws.size();
                    var w = ws.get(0);
                    Vec3 eye = w.position().add(7, 5, 7);
                    Vec3 d = w.position().add(0, 0.6, 0).subtract(eye);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = eye;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) Math.toDegrees(Math.atan2(-d.y, Math.hypot(d.x, d.z)));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    return "wreckDrawn=1";
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("jet_wreck");
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                String crash = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    int stone = 0;
                    var wreck = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.JetEntity.class, pl.getBoundingBox().inflate(40), j -> j.wreck > 0 && j.onGround());
                    return "crashed=" + (com.beckytidus.girlfriendmod.entity.JetEntity.crashes - crash0) + " out=" + (pl.getVehicle() == null) + " herOut=" + (her == null || !her.isPassenger())
                        + " hp=" + (pl.getHealth() >= pl.getMaxHealth() - 0.01f) + "(" + pl.getHealth() + (pl.getLastDamageSource() == null ? "" : " last hurt by " + pl.getLastDamageSource().getMsgId()) + ") never=" + (lowest[0] >= 19.99f) + "(" + lowest[0] + ") wreck=" + wreck.size();
                });
                ctx.waitTicks(com.beckytidus.girlfriendmod.entity.JetEntity.WRECK_TICKS + 20);
                String towed = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    boolean item = false;
                    for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.FIGHTER_JET)) item = true;
                    int jets = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.JetEntity.class, pl.getBoundingBox().inflate(80), j -> true).size();
                    return "towed=" + item + " jetsLeft=" + jets;
                });
                flight += " " + wallUp + " " + crash + " " + drawn + " " + towed + " " + hud;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK vehicle_jet seats={} hp {} -> {} missileHits={} targetDown={} wall={} {} she said: {} {}", seats, hpBefore, hpAfterGuns,
                    missileHits, huskGone, wall, flight, heard,
                    seats == 2 && hpAfterGuns < hpBefore && huskGone && wall == 36 && flight.startsWith("air=true") && !flight.contains("climb=-")
                        && heard.contains("takeoff") && heard.contains("hit")
                        && flight.matches(".*crashed=1 out=true herOut=true hp=true\\([^)]*\\) never=true\\([^)]*\\) wreck=1 wreckDrawn=1.*") && flight.contains("towed=true jetsLeft=0") && flight.contains(" hud=clear(") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                    var her = SceneStage.girl();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(30);
            }
            // the muscle car: full throttle, then the handbrake and a hard turn kicks the back out (tyre smoke, sliding)
            if (TestPlan.want("vehicle_muscle")) {
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    pl.teleportTo(lvl, 5000.5, y, 5000.5, java.util.Set.of(), 180, 0, true);
                    for (int x = 4960; x <= 5040; x++) for (int z = 4920; z <= 5010; z++) for (int yy = y; yy < y + 4; yy++)
                        if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    for (int x = 4960; x <= 5040; x++) for (int z = 4920; z <= 5010; z++)
                        lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), ((x + z) % 9 == 0 ? net.minecraft.world.level.block.Blocks.SMOOTH_STONE : net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE).defaultBlockState());
                    pl.setHealth(pl.getMaxHealth());
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, lvl);
                    car.snapTo(5000.5, y, 5000.5, 180, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    com.beckytidus.girlfriendmod.entity.RideTalk.HEARD.clear();
                    var her = SceneStage.girl();
                    if (her != null) {
                        her.setNoAi(false);
                        her.setFollowingQuiet(false);
                        her.teleportTo(5001.5, y, 5001.5);
                        her.startRiding(car, true, true);
                    }
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(20);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(40);
                String fast = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? String.format(java.util.Locale.ROOT, "%.2f", c.getDeltaMovement().horizontalDistance()) : "0");
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                float maxSlip = 0;
                float yaw0 = ctx.computeOnClient(mc -> mc.player.getVehicle() != null ? mc.player.getVehicle().getYRot() : 0f);
                for (int i = 0; i < 6; i++) {
                    ctx.waitTicks(4);
                    float sl = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? c.slip : 0f);
                    maxSlip = Math.max(maxSlip, sl);
                    if (i == 3) {
                        ctx.runOnClient(mc -> {
                            var v = mc.player.getVehicle();
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = v.position().add(new Vec3(-6, 3, 4));
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = -125;
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 16;
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                        });
                        ctx.takeScreenshot("muscle_drift");
                    }
                }
                float yaw1 = ctx.computeOnClient(mc -> mc.player.getVehicle() != null ? mc.player.getVehicle().getYRot() : 0f);
                int driftPts = ctx.computeOnClient(mc -> Math.max(com.beckytidus.girlfriendmod.client.car.DriftScore.current, com.beckytidus.girlfriendmod.client.car.DriftScore.lastBanked));
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(30);
                ctx.runOnClient(mc -> {
                    var v = mc.player.getVehicle();
                    if (v != null) {
                        Vec3 cam = v.position().add(new Vec3(3.4, 1.6, 4.2)), d = v.position().add(0, 0.6, 0).subtract(cam);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    }
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("muscle_car");
                float finalSlip = maxSlip;
                String carHeard = sp.getServer().computeOnServer(server -> String.join(",", new java.util.TreeSet<>(com.beckytidus.girlfriendmod.entity.RideTalk.HEARD)));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK vehicle_muscle speed={} slip={} turned={} driftPoints={} she said: {} {}", fast, finalSlip, Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw1 - yaw0)), driftPts, carHeard,
                    Double.parseDouble(fast) > 0.8 && finalSlip > 0.2 && Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw1 - yaw0)) > 30 && carHeard.contains("drift") && driftPts > 0 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                });
                ctx.runOnClient(mc -> { restore(mc); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(30);
            }
            // the GT race car: papaya orange, the driver in the middle and her set back on the right; foot down (it's the
            // quickest thing on wheels), pictures from every side, the gold and chrome finishes, and the keys keep the finish
            test_gt_race_car(ctx, sp);
            // the widebody classic (gold by default) and the car hauler: six cars driven to the foot of its ramps load
            // themselves (three on each deck), they ride along when it drives off, and one rolls off again on request
            test_car_hauler(ctx, sp);
            // the formula car: one seat, the quickest of all
            test_formula_car(ctx, sp);
            // the travel menu (K) and the valet: your car and jet come to you, whether they're close by or parked out of reach
            // the travel map: payphones go up at every place, the mini 3D world draws quickly, and a payphone takes you there
            if (TestPlan.want("fast_travel")) {
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                });
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend fasttravel"));
                ctx.waitTicks(20);
                String onClient = ctx.computeOnClient(mc -> {
                    var s = com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.last;
                    return "screen=" + (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.FastTravelScreen) + " phones=" + com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.PHONES.size()
                        + " places=" + com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.MINIS.size() + " labels=" + com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.LABELS.size()
                        + " columns=" + com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.lastColumns + " drawMs=" + com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.lastDrawNanos / 1_000_000;
                });
                ctx.takeScreenshot("fast_travel_map");
                ctx.runOnClient(mc -> {
                    var s = com.beckytidus.girlfriendmod.client.extra.FastTravelScreen.last;
                    if (s != null) {
                        s.testTurn(Math.PI / 2);
                        s.testPick(1);
                    }
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("fast_travel_map_turned");
                // the payphones are really there, and one takes you to it
                String phones = sp.getServer().computeOnServer(server -> {
                    var list = com.beckytidus.girlfriendmod.city.FastTravel.phones(server);
                    int real = 0;
                    for (var ph : list) if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(ph.pos()).getBlock()).getPath().equals("payphone")) real++;
                    return "listed=" + list.size() + " standing=" + real + " names=" + list.stream().map(com.beckytidus.girlfriendmod.city.FastTravel.Phone::name).toList();
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                int travels0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.FastTravel.travels);
                String went = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var list = com.beckytidus.girlfriendmod.city.FastTravel.phones(server);
                    if (list.size() < 2) return "too few";
                    String msg = com.beckytidus.girlfriendmod.city.FastTravel.go(pl, 1);
                    return msg + " dist=" + (int) Math.sqrt(pl.blockPosition().distSqr(list.get(1).pos()));
                });
                ctx.waitTicks(30);
                // a picture of the payphone you arrived at
                ctx.runOnClient(mc -> {
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("fast_travel_payphone");
                ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                int travels1 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.FastTravel.travels);
                int nPhones = Integer.parseInt(phones.replaceAll(".*listed=(\\d+).*", "$1")), standing = Integer.parseInt(phones.replaceAll(".*standing=(\\d+).*", "$1"));
                int dist = went.contains("dist=") ? Integer.parseInt(went.replaceAll(".*dist=(\\d+).*", "$1")) : 999;
                long ms = Long.parseLong(onClient.replaceAll(".*drawMs=(\\d+).*", "$1"));
                boolean ok = onClient.contains("screen=true") && nPhones >= 2 && standing == nPhones && !onClient.contains("places=0 ") && !onClient.contains("columns=0 ")
                    && ms < 400 && travels1 == travels0 + 1 && dist <= 4;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK fast_travel {} {} went='{}' {}", onClient, phones, went, ok ? "PASS" : "FAIL");
            }
            if (TestPlan.want("qol_travel")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String valetIds = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    // a car parked 40 blocks off, and a jet parked far away (it'll be unloaded by the time we call it)
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, lvl);
                    car.snapTo(40.5, y, 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    com.beckytidus.girlfriendmod.entity.Valet.remember(pl, car);
                    for (int x = 7990; x <= 8010; x++) for (int z = 7990; z <= 8010; z++) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    var jet = new com.beckytidus.girlfriendmod.entity.JetEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.JET, lvl);
                    jet.snapTo(8000.5, y, 8000.5, 0, 0);
                    lvl.addFreshEntity(jet);
                    com.beckytidus.girlfriendmod.entity.Valet.remember(pl, jet);
                    return car.getUUID() + " " + jet.getUUID();
                });
                ctx.waitTicks(400); // long enough for the far-away spot to unload
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.TravelScreen(null)); });
                ctx.waitTicks(20);
                int rows = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.data.isEmpty() ? 0 : com.beckytidus.girlfriendmod.client.extra.TravelScreen.data.split("\n").length);
                String menu = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.TravelScreen ? "open" : "closed");
                int travelHidden = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastHidden);
                ctx.takeScreenshot("travel_menu");
                // every place is on some page, and the columns stay wide enough to read
                int travelPages = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastPages);
                int travelShown = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastShown);
                int travelNarrowest = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastColW);
                for (int pg = 1; pg < travelPages; pg++) {
                    ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.TravelScreen t) t.turnPage(1); });
                    ctx.waitTicks(5);
                    travelShown += ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastShown);
                    travelHidden += ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastHidden);
                    travelNarrowest = Math.min(travelNarrowest, ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.TravelScreen.lastColW));
                    if (pg == 1) ctx.takeScreenshot("travel_menu_page2");
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK travel_pages pages={} shown={} rows={} narrowestColumn={} hidden={} {}", travelPages, travelShown, rows, travelNarrowest, travelHidden,
                    travelShown == rows && travelNarrowest >= 110 && travelHidden == 0 ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                String jetWasLoaded = sp.getServer().computeOnServer(server -> String.valueOf(server.overworld().getEntity(java.util.UUID.fromString(valetIds.split(" ")[1])) != null));
                // the K key opens it too (a moment after the menu closed: pressed in the same tick it was once missed)
                ctx.waitTicks(3);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_K);
                ctx.waitTicks(10);
                String byKey = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.TravelScreen ? "open"
                    : "closed(" + (mc.gui.screen() == null ? "no screen" : mc.gui.screen().getClass().getSimpleName()) + ")");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend car"));
                ctx.waitTicks(10);
                String carRes = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.entity.Valet.lastResult);
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend jet"));
                ctx.waitTicks(120);
                String res = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    String[] u = valetIds.split(" ");
                    var car = lvl.getEntity(java.util.UUID.fromString(u[0]));
                    var jet = com.beckytidus.girlfriendmod.entity.Valet.ride(pl, "jet");
                    var jetE = jet == null ? null : lvl.getEntity(jet.id());
                    return "car=" + (car == null ? "gone" : String.format(java.util.Locale.ROOT, "%.1f", car.distanceTo(pl)))
                        + " jet=" + (jetE == null ? "gone" : String.format(java.util.Locale.ROOT, "%.1f", jetE.distanceTo(pl))) + " jetHow=" + com.beckytidus.girlfriendmod.entity.Valet.lastResult
                        + " sameJet=" + (jet != null && jet.id().toString().equals(u[1]));
                });
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = mc.player.position().add(-9, 5, -9);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = -45;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 22;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("valet");
                ctx.runOnClient(SceneShots::restore);
                // GPS: set home here, walk away, mark it, then come back: it says you've arrived
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend sethome");
                    pl.teleportTo(server.overworld(), 120.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 90, 0, true);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend gps home");
                });
                ctx.waitTicks(10);
                String gps = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.active + "/" + com.beckytidus.girlfriendmod.client.car.Gps.label + "/"
                    + (int) com.beckytidus.girlfriendmod.client.car.Gps.distance(mc));
                ctx.takeScreenshot("gps_on_foot");
                int arrived0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.arrivals);
                sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), 4.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true));
                ctx.waitTicks(10);
                String gps2 = ctx.computeOnClient(mc -> "after=" + com.beckytidus.girlfriendmod.client.car.Gps.active + " arrived=" + (com.beckytidus.girlfriendmod.client.car.Gps.arrivals - arrived0));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK gps {} {} {}", gps, gps2, gps.startsWith("true/Home/") && gps2.equals("after=false arrived=1") ? "PASS" : "FAIL");
                double carD = res.contains("car=gone") ? 99 : Double.parseDouble(res.replaceAll(".*car=([0-9.]+).*", "$1"));
                double jetD = res.contains("jet=gone") ? 99 : Double.parseDouble(res.replaceAll(".*jet=([0-9.]+).*", "$1"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK qol_travel rows={} hidden={} menu={} key={} carHow={} jetLoadedBefore={} {} {}", rows, travelHidden, menu, byKey, carRes, jetWasLoaded, res,
                    rows >= 7 && travelHidden == 0 && menu.equals("open") && byKey.equals("open") && carRes.equals("moved") && carD < 9 && jetD < 14 && !res.contains("jetHow=none") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(0, SceneStage.Y - 5, 0, 1, SceneStage.Y + 5, 1).inflate(30),
                        e -> e instanceof com.beckytidus.girlfriendmod.entity.CarEntity || e instanceof com.beckytidus.girlfriendmod.entity.JetEntity)) e.discard();
                });
                ctx.waitTicks(10);
            }
            // the bar: the bartender pours two drinks, you hand her one, you clink glasses and she sips
            if (TestPlan.want("bar_drinks")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String res = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    int had = 0;
                    for (int i = 0; i < pl.getInventory().getContainerSize(); i++)
                        if (com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS.contains(pl.getInventory().getItem(i).getItem())) had += pl.getInventory().getItem(i).getCount();
                    var bt = com.beckytidus.girlfriendmod.entity.FriendEntity.stranger(lvl, new net.minecraft.core.BlockPos(-2, y, 1), new net.minecraft.core.BlockPos(-2, y, 1),
                        com.beckytidus.girlfriendmod.entity.FriendEntity.BARTENDER, 0);
                    int before = com.beckytidus.girlfriendmod.entity.FriendEntity.rounds;
                    if (bt != null) bt.chatWith(pl);
                    int drinks = -had;
                    for (int i = 0; i < pl.getInventory().getContainerSize(); i++)
                        if (com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS.contains(pl.getInventory().getItem(i).getItem())) drinks += pl.getInventory().getItem(i).getCount();
                    // hand her one (the first drink slot)
                    for (int i = 0; i < 36; i++) if (com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS.contains(pl.getInventory().getItem(i).getItem())) {
                        pl.getInventory().setSelectedSlot(i);
                        break;
                    }
                    var g = SceneStage.girl();
                    g.setNoAi(false);
                    int shared = com.beckytidus.girlfriendmod.interaction.Drinks.shared, clinks = com.beckytidus.girlfriendmod.interaction.Drinks.clinks;
                    // she's a gift-taker only when she's free: stop the stage's interaction first
                    com.beckytidus.girlfriendmod.interaction.EntityInteractionHandler.handleGirlFriendInteraction(pl, g);
                    // and the drinks machine
                    var vpos = new net.minecraft.core.BlockPos(-4, y, 1);
                    var vblock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "vending_machine"));
                    lvl.setBlockAndUpdate(vpos, vblock.defaultBlockState());
                    int served0 = com.beckytidus.girlfriendmod.block.VendingBlock.served;
                    lvl.getBlockState(vpos).useWithoutItem(lvl, pl, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(vpos), net.minecraft.core.Direction.SOUTH, vpos, false));
                    int vended = com.beckytidus.girlfriendmod.block.VendingBlock.served - served0;
                    return "vended=" + vended + " bartender=" + (bt != null) + " rounds=" + (com.beckytidus.girlfriendmod.entity.FriendEntity.rounds - before) + " drinks=" + drinks
                        + " shared=" + (com.beckytidus.girlfriendmod.interaction.Drinks.shared - shared) + " clink=" + (com.beckytidus.girlfriendmod.interaction.Drinks.clinks - clinks);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(40);
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(0.5, SceneStage.Y + 2.6, 5.5);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 8;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("bar_sip");
                ctx.runOnClient(SceneShots::restore);
                int emote = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getEmoteType());
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK bar_drinks {} emote={} {}", res, emote,
                    res.contains("bartender=true") && res.contains("rounds=1") && res.contains("drinks=2") && res.contains("shared=1") && res.contains("clink=1")
                        && res.contains("vended=1") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    for (var f : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.FriendEntity.class, new net.minecraft.world.phys.AABB(0, SceneStage.Y, 0, 1, SceneStage.Y + 2, 1).inflate(20),
                        f -> f.isStranger())) f.discard();
                    server.overworld().setBlockAndUpdate(new net.minecraft.core.BlockPos(-4, SceneStage.Y + 1, 1), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    SceneStage.stop(server);
                });
                ctx.waitTicks(10);
            }
            // city traffic: cars drive the streets, stop at red lights and for you, honk; get in one and the minimap shows up
            if (TestPlan.want("city_traffic")) {
                String start = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.setHealth(pl.getMaxHealth());
                    // stand on the sidewalk, out of the cars' way
                    pl.teleportTo(server.overworld(), at.getX() - 2.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 180f, 10f, true);
                    return "ok";
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                int spawned0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Traffic.spawned);
                ctx.waitTicks(200);
                String moving = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var cars = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(130), c -> c.isTraffic());
                    StringBuilder sb = new StringBuilder();
                    for (var c : cars) sb.append(c.getUUID()).append(',').append(c.getX()).append(',').append(c.getZ()).append(';');
                    return cars.size() + "|" + sb;
                });
                ctx.waitTicks(80);
                String moved = sp.getServer().computeOnServer(server -> {
                    String[] parts = moving.split("\\|", 2);
                    int far = 0;
                    if (parts.length > 1) for (String c : parts[1].split(";")) {
                        if (c.isEmpty()) continue;
                        String[] f = c.split(",");
                        var e = server.overworld().getEntity(java.util.UUID.fromString(f[0]));
                        if (e != null && Math.hypot(e.getX() - Double.parseDouble(f[1]), e.getZ() - Double.parseDouble(f[2])) > 4) far++;
                    }
                    return String.valueOf(far);
                });
                ctx.takeScreenshot("traffic_street");
                // lights at the junctions round here
                String lights = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    int red = 0, green = 0, yellow = 0;
                    var base = pl.blockPosition();
                    for (int dx = -48; dx <= 48; dx++) for (int dz = -48; dz <= 48; dz++) {
                        var st = server.overworld().getBlockState(new net.minecraft.core.BlockPos(base.getX() + dx, com.beckytidus.girlfriendmod.city.CityLife.place(server).ground() + 3, base.getZ() + dz));
                        if (st.is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK)) red++;
                        if (st.is(net.minecraft.world.level.block.Blocks.VERDANT_FROGLIGHT)) green++;
                        if (st.is(net.minecraft.world.level.block.Blocks.OCHRE_FROGLIGHT)) yellow++;
                    }
                    return "red=" + red + " green=" + green + " yellow=" + yellow;
                });
                ctx.waitTicks(300);
                // stand in front of a car: it stops, then honks
                int honks0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Traffic.honks);
                String blockTest = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var cars = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(100),
                        c -> c.isTraffic() && c.trafficDriver().speed > 0.15 && !c.trafficDriver().inJunction);
                    if (cars.isEmpty()) return "none";
                    var c = cars.get(0);
                    var fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, c.getYRot());
                    pl.teleportTo(server.overworld(), c.getX() + fwd.x * 6, c.getY(), c.getZ() + fwd.z * 6, java.util.Set.of(), c.getYRot() + 180, 10f, true);
                    // she's standing between you and the car: it still honks at you
                    var her = SceneStage.girl();
                    if (her != null && her.getVehicle() == null) her.teleportTo(c.getX() + fwd.x * 4.6, c.getY(), c.getZ() + fwd.z * 4.6);
                    return c.getUUID().toString();
                });
                waitServerTicks(ctx, sp, 110); // (stopped 40 ticks, then a honk: server ticks, which a busy server runs fewer of)
                String stopRes = sp.getServer().computeOnServer(server -> {
                    if (blockTest.equals("none")) return "noCar";
                    var e = server.overworld().getEntity(java.util.UUID.fromString(blockTest));
                    if (!(e instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) || !c.isTraffic()) return "gone";
                    return String.format(java.util.Locale.ROOT, "speed=%.2f dist=%.1f honks=%d", c.trafficDriver().speed, c.distanceTo(server.getPlayerList().getPlayers().get(0)),
                        com.beckytidus.girlfriendmod.city.Traffic.honks - honks0);
                });
                ctx.takeScreenshot("traffic_stopped_for_you");
                // hop in: it's ours now, and the minimap shows
                String hop = sp.getServer().computeOnServer(server -> {
                    if (blockTest.equals("none")) return "noCar";
                    var e = server.overworld().getEntity(java.util.UUID.fromString(blockTest));
                    if (!(e instanceof com.beckytidus.girlfriendmod.entity.CarEntity c)) return "gone";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.startRiding(c);
                    return "riding=" + (pl.getVehicle() == c);
                });
                ctx.waitTicks(10);
                String mine = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? "traffic=" + c.isTraffic() : "notInCar";
                });
                ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                ctx.waitTicks(30);
                int frames = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Minimap.frames);
                ctx.takeScreenshot("minimap_in_car");
                int spawned = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Traffic.spawned) - spawned0;
                int reds = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Traffic.redStops);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_traffic {} spawned={} cars={} moved={} {} redStops={} stop: {} {} {} minimapFrames={} {}", start, spawned,
                    moving.split("\\|")[0], moved, lights, reds, stopRes, hop, mine, frames,
                    start.equals("ok") && spawned >= 4 && Integer.parseInt(moved) >= 2 && !lights.contains("red=0 green=0") && reds > 0
                        && stoppedForYou(stopRes) && !stopRes.contains("honks=0") && mine.equals("traffic=false") && frames > 0 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    pl.stopRiding();
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // Pink Customs: drive onto the pad, the menu opens; paint, neon underglow, horn; honk with B
            if (TestPlan.want("car_customs")) {
                String setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    pl.teleportTo(lvl, 9000.5, SceneStage.Y + 1, 9000.5, java.util.Set.of(), 180, 0, true);
                    for (int x = 8970; x <= 9030; x++) for (int z = 8960; z <= 9010; z++) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, SceneStage.Y, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend garage");
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    var pad = com.beckytidus.girlfriendmod.city.Garage.lastPad;
                    if (pad == null) return "no pad";
                    pl.stopRiding();
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, lvl);
                    car.snapTo(pad.getX() + 1.0, pad.getY() + 0.1, pad.getZ() + 2.0, 180, 0);
                    lvl.addFreshEntity(car);
                    pl.teleportTo(lvl, car.getX(), car.getY(), car.getZ(), java.util.Set.of(), 180, 10, true);
                    pl.startRiding(car);
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(car.getX() + 1, car.getY(), car.getZ());
                        g.startRiding(car, true, true);
                    }
                    return "ok " + car.getUUID();
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(40);
                String menu = ctx.computeOnClient(mc -> (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.car.CustomsScreen ? "open" : "closed") + " opened=" + com.beckytidus.girlfriendmod.client.car.CustomsClient.opened);
                ctx.takeScreenshot("customs_menu");
                ctx.runOnClient(mc -> {
                    mc.player.connection.sendCommand("girlfriend customs paint black");
                    mc.player.connection.sendCommand("girlfriend customs underglow magenta");
                    mc.player.connection.sendCommand("girlfriend customs horn 3");
                    mc.player.connection.sendCommand("girlfriend customs finish gold");
                    mc.gui.setScreen(null);
                });
                ctx.waitTicks(20);
                int honks0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.entity.CarEntity.honks);
                ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_B);
                ctx.waitTicks(10);
                String applied = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c)) return "not in car";
                    return "color=" + c.getColor().getSerializedName() + " glow=" + c.getUnderglow() + " horn=" + c.getHorn() + " finish=" + c.getFinish() + " honked=" + (com.beckytidus.girlfriendmod.entity.CarEntity.honks - honks0);
                });
                // a night picture of the underglow
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000"));
                ctx.runOnClient(mc -> {
                    var v = mc.player.getVehicle();
                    if (v != null) {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = v.position().add(4.5, 1.6, 4.5);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 135;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 16;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    }
                });
                ctx.waitTicks(30);
                ctx.takeScreenshot("customs_underglow_night");
                // and the garage from the street
                ctx.runOnClient(mc -> {
                    var d = com.beckytidus.girlfriendmod.city.Garage.lastDriveway;
                    if (d != null) {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(d.getX() + 0.5, d.getY() + 3, d.getZ() + 10);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 8;
                    }
                });
                ctx.waitTicks(20);
                ctx.takeScreenshot("customs_garage_night");
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK car_customs {} menu={} {} {}", setup.split(" ")[0], menu, applied,
                    setup.startsWith("ok") && menu.startsWith("open") && applied.contains("color=black") && applied.contains("glow=" + net.minecraft.world.item.DyeColor.MAGENTA.getId())
                        && applied.contains("horn=3") && applied.contains("finish=1") && !applied.contains("honked=0") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the helicopter: she sits beside you; Space climbs, W flies forward, let go and it hovers, Ctrl comes down
            if (TestPlan.want("heli_fly")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    int y = SceneStage.Y + 1;
                    pl.teleportTo(lvl, 10000.5, y, 10000.5, java.util.Set.of(), 180, 0, true);
                    for (int x = 9980; x <= 10020; x++) for (int z = 9900; z <= 10020; z++) {
                        lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                        for (int yy = y; yy < y + 30; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    var heli = new com.beckytidus.girlfriendmod.entity.HeliEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.HELI, lvl);
                    heli.snapTo(10000.5, y, 9995.5, 180, 0);
                    lvl.addFreshEntity(heli);
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(10002.5, y, 9997.5);
                    }
                    heli.interact(pl, net.minecraft.world.InteractionHand.MAIN_HAND, heli.position());
                    return heli.getPassengers().size() + "";
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.player.setYRot(180); mc.player.setXRot(10); });
                ctx.waitTicks(20);
                ctx.takeScreenshot("heli_ground");
                java.util.function.Supplier<double[]> where = () -> ctx.computeOnClient(mc -> mc.player.getVehicle() == null ? new double[]{0, 0, 0} : new double[]{mc.player.getVehicle().getX(), mc.player.getVehicle().getY(), mc.player.getVehicle().getZ()});
                double[] p0 = where.get();
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                ctx.waitTicks(50);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                double[] p1 = where.get();
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(50);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.takeScreenshot("heli_flying");
                double[] p2 = where.get();
                ctx.waitTicks(40);
                double[] p3 = where.get();
                ctx.waitTicks(20);
                double[] p4 = where.get();
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL);
                ctx.waitTicks(30);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL);
                double[] p5 = where.get();
                ctx.runOnClient(mc -> {
                    var v = mc.player.getVehicle();
                    if (v != null) {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = v.position().add(5, 1.5, 5);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 135;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 5;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    }
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("heli_side");
                String r = String.format(java.util.Locale.ROOT, "seats=%s climb=%.1f forward=%.1f hoverDrift=%.2f down=%.1f", setup, p1[1] - p0[1],
                    Math.hypot(p2[0] - p1[0], p2[2] - p1[2]), Math.abs(p4[1] - p3[1]) + Math.hypot(p4[0] - p3[0], p4[2] - p3[2]), p4[1] - p5[1]);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK heli_fly {} {}", r,
                    setup.equals("2") && p1[1] - p0[1] > 5 && Math.hypot(p2[0] - p1[0], p2[2] - p1[2]) > 15 && Math.abs(p4[1] - p3[1]) + Math.hypot(p4[0] - p3[0], p4[2] - p3[2]) < 1.0
                        && p4[1] - p5[1] > 3 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the nightclub: music, the floor lights up, girls dance, the bartender's there, and she dances with you
            if (TestPlan.want("city_club")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true);
                    pl.teleportTo(lvl, 11000.5, SceneStage.Y + 1, 11000.5, java.util.Set.of(), 180, 0, true);
                    for (int x = 10970; x <= 11030; x++) for (int z = 10950; z <= 11010; z++) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, SceneStage.Y, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend club");
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    com.beckytidus.girlfriendmod.city.Club.reload();
                    var door = com.beckytidus.girlfriendmod.city.Club.load(server);
                    var f = com.beckytidus.girlfriendmod.city.Club.lastFloor;
                    if (door == null || f == null) return "no club";
                    pl.teleportTo(lvl, f.getX() + 5.5, f.getY() + 1, f.getZ() + 6.5, java.util.Set.of(), 180, 0, true);
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(f.getX() + 3.5, f.getY() + 1, f.getZ() + 9.5);
                    }
                    return "ok";
                });
                int beats0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.beats);
                int dances0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.herDances);
                int patterns0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.patternChanges);
                String floor0 = sp.getServer().computeOnServer(server -> {
                    var f = com.beckytidus.girlfriendmod.city.Club.lastFloor;
                    return f == null ? "" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(f.offset(2, 0, 3)).getBlock()).getPath();
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(160);
                String res = sp.getServer().computeOnServer(server -> {
                    var f = com.beckytidus.girlfriendmod.city.Club.lastFloor;
                    var lvl = server.overworld();
                    String floor1 = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(f.offset(2, 0, 3)).getBlock()).getPath();
                    var room = new net.minecraft.world.phys.AABB(f).inflate(20);
                    int dancers = lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.FriendEntity.class, room, e -> e.isStranger() && e.role() == com.beckytidus.girlfriendmod.entity.FriendEntity.PATRON).size();
                    int bar = lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.FriendEntity.class, room, e -> e.isStranger() && e.role() == com.beckytidus.girlfriendmod.entity.FriendEntity.BARTENDER).size();
                    return "floor=" + floor1 + " dancers=" + dancers + " bartender=" + bar;
                });
                int beats = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.beats) - beats0;
                int dances = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.herDances) - dances0;
                int patterns = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Club.patternChanges) - patterns0;
                ctx.runOnClient(mc -> {
                    var f = com.beckytidus.girlfriendmod.city.Club.lastFloor;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(f.getX() + 12.5, f.getY() + 5, f.getZ() + 13.5);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 135;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 22;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("club_dance_floor");
                ctx.runOnClient(mc -> {
                    var f = com.beckytidus.girlfriendmod.city.Club.lastFloor;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(f.getX() + 5.5, f.getY() + 3, f.getZ() + 3.5);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 0;
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("club_dj_booth");
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000"));
                ctx.runOnClient(mc -> {
                    var d = com.beckytidus.girlfriendmod.city.Club.lastDoor;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(d.getX() + 1, d.getY() + 3, d.getZ() + 14);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 10;
                });
                ctx.waitTicks(20);
                ctx.takeScreenshot("club_outside_night");
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_club {} {} was={} beats={} floorChanges={} herDances={} {}", setup, res, floor0, beats, patterns, dances,
                    setup.equals("ok") && beats > 10 && patterns > 3 && !res.contains("dancers=0") && res.contains("bartender=1") && dances > 0 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    if (her != null) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    server.overworld().setChunkForced(0, 0, false);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(SceneShots::restore);
                ctx.waitTicks(20);
            }
            // let her drive: GPS on the casino, she takes the wheel and drives you there through the streets, then hands it back
            if (TestPlan.want("chauffeur")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0 || com.beckytidus.girlfriendmod.city.Club.load(server) == null) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true);
                    // start at the far corner of the city, on a street
                    var at = new net.minecraft.core.BlockPos(place.x0() + 3, place.ground() + 1, place.z0() + com.beckytidus.girlfriendmod.city.CityBuilder.ROAD + 10);
                    pl.setHealth(pl.getMaxHealth());
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, lvl);
                    car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
                        g.startRiding(car, true, true);
                    }
                    return car.getUUID().toString();
                });
                ctx.waitTicks(40); // let the streets around load
                String chCarId = setup;
                setup = sp.getServer().computeOnServer(server -> {
                    if (chCarId.equals("no city")) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String gpsMsg = com.beckytidus.girlfriendmod.command.Travel.gps(pl, "club");
                    int trips = com.beckytidus.girlfriendmod.city.Chauffeur.trips;
                    String msg = com.beckytidus.girlfriendmod.city.Chauffeur.start(pl);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHAUFFEUR gps: {} | start: {}", gpsMsg, msg);
                    var car = server.overworld().getEntity(java.util.UUID.fromString(chCarId));
                    boolean herDriving = car instanceof com.beckytidus.girlfriendmod.entity.CarEntity c && c.herDriving() && c.isTraffic() && c.getControllingPassenger() == null;
                    return "started=" + (com.beckytidus.girlfriendmod.city.Chauffeur.trips - trips) + " herAtWheel=" + herDriving;
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                int chArrivals0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Chauffeur.arrivals);
                double chStartD = sp.getServer().computeOnServer(server -> {
                    var club = com.beckytidus.girlfriendmod.city.Club.load(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return club == null ? 0 : Math.hypot(pl.getX() - club.getX(), pl.getZ() - club.getZ());
                });
                boolean chShot = false;
                int chWaited = 0;
                for (; chWaited < 2400; chWaited += 100) {
                    ctx.waitTicks(100);
                    if (!chShot && chWaited >= 200) {
                        ctx.takeScreenshot("chauffeur_she_drives");
                        chShot = true;
                    }
                    int arr = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Chauffeur.arrivals);
                    if (arr > chArrivals0) break;
                }
                String chEnd = sp.getServer().computeOnServer(server -> {
                    var club = com.beckytidus.girlfriendmod.city.Club.load(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    double d = club == null ? 999 : Math.hypot(pl.getX() - club.getX(), pl.getZ() - club.getZ());
                    boolean youDrive = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c && c.getControllingPassenger() == pl && !c.isTraffic();
                    String why = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c && c.isTraffic() ? c.trafficDriver().why : "-";
                    return String.format(java.util.Locale.ROOT, "arrived=%d endDist=%.0f youDriveAgain=%s why=%s edged=%d", com.beckytidus.girlfriendmod.city.Chauffeur.arrivals, d, youDrive,
                        why, com.beckytidus.girlfriendmod.city.Traffic.Driver.edged);
                });
                ctx.takeScreenshot("chauffeur_arrived");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK chauffeur {} startDist={} ticks={} {} {}", setup, (int) chStartD, chWaited, chEnd,
                    setup.startsWith("started=1 herAtWheel=true") && !chEnd.startsWith("arrived=" + chArrivals0) && chEnd.contains("youDriveAgain=true")
                        && Double.parseDouble(chEnd.replaceAll(".*endDist=([0-9]+).*", "$1")) < 45 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    server.overworld().setChunkForced(0, 0, false);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the limo: called up beside you, she gets in across from you, the driver cruises the city; inside, the whole cabin
            // (bar, stars, mood lights) around you; the limo night: champagne, talking, tipsy, the sunroof, beside you, a kiss;
            // the flutes are taken back after; an empty limo leaves; called far from the city, it drives you downtown
            if (TestPlan.want("limo")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var at = new net.minecraft.core.BlockPos(place.x0() + 3, place.ground() + 1, place.z0() + com.beckytidus.girlfriendmod.city.CityBuilder.ROAD + 10);
                    pl.setHealth(pl.getMaxHealth());
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    pl.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    com.beckytidus.girlfriendmod.command.Travel.GPS.remove(pl.getUUID());
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() - 1.5);
                    }
                    return "ok";
                });
                ctx.waitTicks(40);
                String called = sp.getServer().computeOnServer(server -> {
                    if (setup.equals("no city")) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String msg = com.beckytidus.girlfriendmod.ride.Limo.call(pl);
                    var car = com.beckytidus.girlfriendmod.ride.Limo.yours(pl);
                    if (car == null) return "none: " + msg;
                    pl.startRiding(car, true, true);
                    return "kind=" + car.kind + " rental=" + car.isRental() + " id=" + car.getUUID();
                });
                String limoId = called.replaceAll(".*id=", "");
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(60);
                double[] start = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return new double[]{pl.getX(), pl.getZ()};
                });
                ctx.waitTicks(240);
                outsidePic(ctx, "limo_outside", 7, 2.5, 3);
                outsidePic(ctx, "limo_outside_front", -6, 1.8, -8);
                String cruising = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    boolean herIn = g != null && pl.getVehicle() != null && g.getVehicle() == pl.getVehicle();
                    boolean driving = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c && c.isTraffic() && c.getControllingPassenger() == null;
                    return String.format(java.util.Locale.ROOT, "herIn=%s driving=%s moved=%.0f", herIn, driving, Math.hypot(pl.getX() - start[0], pl.getZ() - start[1]));
                });
                // inside: the cabin drawn round you, looking across at her
                long cab0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn);
                long out0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.CarRenderer.limosDrawn);
                long across0 = com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer.acrossDrawn;
                ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(8); } });
                ctx.waitTicks(20);
                ridePic(ctx, "limo_inside_across");
                ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) mc.player.setYRot(mc.player.getVehicle().getYRot() + 70); });
                ctx.waitTicks(6);
                ridePic(ctx, "limo_inside_bar");
                ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(-60); } });
                ctx.waitTicks(6);
                ridePic(ctx, "limo_inside_stars");
                ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(6); } });
                long acrossFrames = com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer.acrossDrawn - across0;
                String cabin = ctx.computeOnClient(mc -> "cabins=" + (com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn - cab0) + " parts=" + com.beckytidus.girlfriendmod.client.ride.CabinRenderer.lastParts
                    + " hidden=" + com.beckytidus.girlfriendmod.client.ride.CabinRenderer.lastHidden);
                long outInside = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.CarRenderer.limosDrawn);
                ctx.waitTicks(4);
                boolean outsideHidden = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.CarRenderer.limosDrawn) == outInside;
                // the limo night
                String date = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String why = com.beckytidus.girlfriendmod.ride.Limo.date(pl);
                    return why == null ? "started" : why;
                });
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(50);
                ridePic(ctx, "limo_night_toast");
                String flutes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    return "herFlute=" + (g != null && g.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE))
                        + " yourFlute=" + (pl.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE) || pl.getOffhandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE));
                });
                java.util.function.Function<Integer, String> choose = idx -> sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    if (g == null || g.getSession() == null) return "none";
                    g.getSession().choose(pl, idx);
                    return g.getSession() == null ? "ended" : g.getSession().stage().id;
                });
                java.util.function.Supplier<String> seat = () -> sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g != null && g.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? "beside=" + c.herBeside() + " sunroof=" + c.sunroofOpen() : "out";
                });
                StringBuilder path = new StringBuilder();
                path.append(choose.apply(0)).append('>'); // to us -> talk
                ctx.waitTicks(30);
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(10);
                ridePic(ctx, "limo_night_talk");
                path.append(choose.apply(5)).append('>'); // another glass -> tipsy
                ctx.waitTicks(110);
                ridePic(ctx, "limo_night_tipsy");
                path.append(choose.apply(1)).append('>'); // sunroof! -> dare
                ctx.waitTicks(60);
                String up = seat.get();
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(10);
                ridePic(ctx, "limo_night_sunroof");
                path.append(choose.apply(0)).append('>'); // pull her back down -> beside
                ctx.waitTicks(60);
                String beside = seat.get();
                ridePic(ctx, "limo_night_beside");
                path.append(choose.apply(0)).append('>'); // kiss her
                ctx.waitTicks(50);
                ridePic(ctx, "limo_night_kiss");
                path.append(choose.apply(1)).append('>'); // pull back -> cuddle
                ctx.waitTicks(20);
                path.append(choose.apply(0)); // take us home -> end
                ctx.waitTicks(60);
                String after = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    return "session=" + (g != null && g.getSession() != null) + " flutesLeft=" + (g != null && g.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE)
                        || pl.getInventory().contains(new net.minecraft.world.item.ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE)) || pl.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE));
                });
                // she offers the champagne by herself after a while
                int offered0 = com.beckytidus.girlfriendmod.ride.Limo.offered;
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) {
                        c.limoRide = com.beckytidus.girlfriendmod.ride.Limo.offerAfter - 5;
                        c.limoOffered = false;
                    }
                    // she's in the middle of one of her own questions just then: the champagne waits for her
                    var her = SceneStage.girl();
                    if (her != null) {
                        her.asks().cancel(pl, true);
                        her.asks().askNow(pl, "Quick question~ test?", () -> { }, () -> { });
                    }
                });
                waitServerTicks(ctx, sp, 15);
                sp.getServer().runOnServer(server -> {
                    var her = SceneStage.girl();
                    if (her != null) her.asks().answer(server.getPlayerList().getPlayers().get(0), her.asks().seq(), false);
                });
                ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen) mc.gui.setScreen(null); });
                waitServerTicks(ctx, sp, 30);
                int offered = com.beckytidus.girlfriendmod.ride.Limo.offered - offered0;
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                // you get out: a minute later (shortened here) the limo leaves
                int left0 = com.beckytidus.girlfriendmod.ride.Limo.leftEmpty;
                sp.getServer().runOnServer(server -> {
                    com.beckytidus.girlfriendmod.ride.Limo.waitTicks = 80;
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                });
                ctx.waitTicks(140);
                boolean gone = sp.getServer().computeOnServer(server -> {
                    com.beckytidus.girlfriendmod.ride.Limo.waitTicks = 1200;
                    var e = server.overworld().getEntity(java.util.UUID.fromString(limoId.length() == 36 ? limoId : "00000000-0000-0000-0000-000000000000"));
                    return e == null || e.isRemoved();
                }) && com.beckytidus.girlfriendmod.ride.Limo.leftEmpty > left0;
                // far from the city: he drives you downtown (a fade, then you're cruising its streets)
                int down0 = com.beckytidus.girlfriendmod.ride.Limo.downtown;
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    // (out in the country, well away from every street)
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    int fx = place.x0() - 700, fz = place.z0() + place.span() / 2;
                    var lvl = server.overworld();
                    lvl.getChunk(fx >> 4, fz >> 4);
                    int fy = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz);
                    pl.teleportTo(lvl, fx + 0.5, fy, fz + 0.5, java.util.Set.of(), 0, 0, true);
                    if (g != null) {
                        if (g.isPassenger()) g.stopRiding();
                        g.teleportTo(fx + 1.5, fy, fz + 2.5);
                    }
                });
                ctx.waitTicks(30);
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.ride.Limo.call(pl);
                    var car = com.beckytidus.girlfriendmod.ride.Limo.yours(pl);
                    if (car != null) pl.startRiding(car, true, true);
                });
                ctx.waitTicks(260);
                String downtown = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    boolean inCity = place != null && pl.getX() > place.x0() - 40 && pl.getX() < place.x0() + place.span() + 40 && pl.getZ() > place.z0() - 40 && pl.getZ() < place.z0() + place.span() + 40;
                    boolean driving = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c && c.isLimo() && c.isTraffic();
                    var g = SceneStage.girl();
                    return "downtown=" + (com.beckytidus.girlfriendmod.ride.Limo.downtown - down0) + " inCity=" + inCity + " driving=" + driving + " herIn=" + (g != null && g.getVehicle() == pl.getVehicle() && g.getVehicle() != null)
                        + " move=" + com.beckytidus.girlfriendmod.ride.Limo.lastDowntown;
                });
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                ctx.waitTicks(40);
                ridePic(ctx, "limo_downtown");
                boolean ok = called.startsWith("kind=6 rental=true") && cruising.contains("herIn=true driving=true") && Double.parseDouble(cruising.replaceAll(".*moved=", "")) > 8
                    && Integer.parseInt(cabin.replaceAll("cabins=(\\d+).*", "$1")) > 0 && Integer.parseInt(cabin.replaceAll(".*parts=(\\d+).*", "$1")) >= 90 && outsideHidden && acrossFrames > 0
                    && date.equals("started") && flutes.equals("herFlute=true yourFlute=true") && path.toString().equals("talk>tipsy>dare>beside>kiss>cuddle>ended")
                    && up.contains("sunroof=true") && beside.equals("beside=true sunroof=false") && after.equals("session=false flutesLeft=false") && offered >= 1 && gone
                    && downtown.equals("downtown=1 inCity=true driving=true herIn=true move=ok");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK limo {} | {} | {} outsideHidden={} acrossFrames=" + acrossFrames + " | date={} {} path={} up={} {} | {} offered={} gone={} | {} {}", called, cruising, cabin, outsideHidden,
                    date, flutes, path, up, beside, after, offered, gone, downtown, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the private jet: called beside you, she boards across from you, it takes off, climbs, cruises, comes down and
            // lands where you asked (on the ground, close to the spot); the lounge drawn round you, the wings outside the
            // windows; champagne above the clouds; an empty jet leaves
            if (TestPlan.want("private_jet")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String setup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var at = new net.minecraft.core.BlockPos(place.x0() + 3, place.ground() + 1, place.z0() + com.beckytidus.girlfriendmod.city.CityBuilder.ROAD + 10);
                    pl.setHealth(pl.getMaxHealth());
                    pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 90, 0, true); // (facing west, out of the city)
                    com.beckytidus.girlfriendmod.command.Travel.GPS.remove(pl.getUUID());
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setNoAi(false);
                        g.setFollowingQuiet(false);
                        g.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() - 1.5);
                    }
                    return "ok";
                });
                ctx.waitTicks(30);
                double[] target = new double[3];
                String boarded = sp.getServer().computeOnServer(server -> {
                    if (setup.equals("no city")) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.ride.PrivateJet.call(pl);
                    var jet = com.beckytidus.girlfriendmod.ride.PrivateJet.yours(pl);
                    if (jet == null) return "none";
                    pl.startRiding(jet, true, true);
                    target[0] = jet.getX() - 900;
                    target[1] = jet.getY();
                    target[2] = jet.getZ() + 60;
                    return "id=" + jet.getUUID();
                });
                ctx.waitTicks(40);
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                outsidePic(ctx, "jet_parked", 14, 4, 6);
                String takeoff = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.PrivateJetEntity jet)) return "notAboard";
                    boolean herIn = g != null && g.getVehicle() == jet;
                    com.beckytidus.girlfriendmod.ride.PrivateJet.goTo(jet, pl, "Test field", target[0], Double.NaN, target[2]);
                    return "herIn=" + herIn + " phase=" + jet.phase();
                });
                double startY = target[1];
                ctx.waitTicks(200);
                outsidePic(ctx, "jet_takeoff", 16, 3, 10);
                int maxPhase = 0;
                double maxY = -999;
                boolean cabinSeen = false, dateStarted = false, flutes = false;
                StringBuilder path = new StringBuilder();
                int landed0 = com.beckytidus.girlfriendmod.ride.PrivateJet.landings;
                int waited = 0;
                for (; waited < 3000; waited += 20) {
                    ctx.waitTicks(20);
                    double[] st = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        return pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.PrivateJetEntity jet ? new double[]{jet.phase(), jet.getY(), jet.phasesSeen} : new double[]{-1, 0, 0};
                    });
                    // (the furthest phase it's been through: the final approach is short, and once fell between two looks)
                    maxPhase = Math.max(maxPhase, (int) st[0]);
                    for (int ph = 0; ph < 8; ph++) if ((((int) st[2]) >> ph & 1) != 0 && ph != com.beckytidus.girlfriendmod.entity.PrivateJetEntity.LANDED) maxPhase = Math.max(maxPhase, ph);
                    maxY = Math.max(maxY, st[1]);
                    if (!cabinSeen && st[0] == com.beckytidus.girlfriendmod.entity.PrivateJetEntity.CRUISE || !cabinSeen && st[1] > startY + 60) {
                        cabinSeen = true;
                        // up high: from your seat (across at her), out of the window, and the night in the lounge
                        long cab0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn);
                        ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(8); } });
                        ctx.waitTicks(10);
                        ridePic(ctx, "jet_inside_across");
                        ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot() - 75); mc.player.setXRot(18); } });
                        ctx.waitTicks(6);
                        ridePic(ctx, "jet_inside_window");
                        cabinSeen = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn) > cab0;
                        String why = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.ride.PrivateJet.date(server.getPlayerList().getPlayers().get(0)));
                        dateStarted = why == null;
                        outsidePic(ctx, "jet_flying", 18, 5, 14);
                        ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(8); } });
                        ctx.waitTicks(40);
                        ridePic(ctx, "jet_night_toast");
                        flutes = sp.getServer().computeOnServer(server -> {
                            var g = SceneStage.girl();
                            return g != null && g.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHAMPAGNE_FLUTE);
                        });
                        for (int idx : new int[]{1, 0, 0, 0, 1, 0}) {
                            String r = sp.getServer().computeOnServer(server -> {
                                var pl = server.getPlayerList().getPlayers().get(0);
                                var g = SceneStage.girl();
                                if (g == null || g.getSession() == null) return "none";
                                g.getSession().choose(pl, idx);
                                return g.getSession() == null ? "ended" : g.getSession().stage().id;
                            });
                            path.append(r).append(r.equals("ended") ? "" : ">");
                            ctx.waitTicks(30);
                            if (r.equals("window")) ridePic(ctx, "jet_night_window");
                            if (r.equals("beside")) ridePic(ctx, "jet_night_beside");
                        }
                        waited += 300;
                    }
                    if (com.beckytidus.girlfriendmod.ride.PrivateJet.landings > landed0) break;
                }
                // (and a last look at the phases it went through: it can pass the final approach and land between the
                // look above and the landing count, as it did twice)
                int seenLast = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getVehicle() instanceof com.beckytidus.girlfriendmod.entity.PrivateJetEntity jet ? jet.phasesSeen : 0);
                for (int ph = 0; ph < 8; ph++) if ((seenLast >> ph & 1) != 0 && ph != com.beckytidus.girlfriendmod.entity.PrivateJetEntity.LANDED) maxPhase = Math.max(maxPhase, ph);
                ctx.waitTicks(20);
                String landing = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.PrivateJetEntity jet)) return "notAboard";
                    int ground = server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(jet.getX()), (int) Math.floor(jet.getZ()));
                    return String.format(java.util.Locale.ROOT, "phase=%d off=%.1f height=%.1f herIn=%s", jet.phase(), Math.hypot(jet.getX() - target[0], jet.getZ() - target[2]), jet.getY() - ground,
                        g != null && g.getVehicle() == jet);
                });
                outsidePic(ctx, "jet_landed", 14, 4, 4);
                long outside = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.PrivateJetRenderer.drawn);
                int left0 = com.beckytidus.girlfriendmod.ride.PrivateJet.leftEmpty;
                sp.getServer().runOnServer(server -> {
                    com.beckytidus.girlfriendmod.ride.PrivateJet.waitTicks = 80;
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    pl.stopRiding();
                    if (g != null && g.isPassenger()) g.stopRiding();
                });
                ctx.waitTicks(140);
                boolean gone = com.beckytidus.girlfriendmod.ride.PrivateJet.leftEmpty > left0;
                sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.ride.PrivateJet.waitTicks = 1200);
                double off = landing.contains("off=") ? Double.parseDouble(landing.replaceAll(".*off=([0-9.]+).*", "$1")) : 999;
                double height = landing.contains("height=") ? Double.parseDouble(landing.replaceAll(".*height=(-?[0-9.]+).*", "$1")) : 999;
                boolean ok = boarded.startsWith("id=") && takeoff.equals("herIn=true phase=1") && maxPhase >= com.beckytidus.girlfriendmod.entity.PrivateJetEntity.FINAL && maxY > startY + 60
                    && cabinSeen && dateStarted && flutes && path.toString().equals("window>window_you>beside>kiss>cuddle>ended") && landing.startsWith("phase=6") && off < 12 && Math.abs(height) < 1.5
                    && landing.endsWith("herIn=true") && outside > 0 && gone;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK private_jet {} {} maxPhase={} climbed={} cabin={} date={} flutes={} path={} landing: {} ticks={} outsideDrawn={} gone={} {}",
                    boarded.startsWith("id=") ? "boarded" : boarded, takeoff, maxPhase, (int) (maxY - startY), cabinSeen, dateStarted, flutes, path, landing, waited, outside, gone, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the railway: a loop laid between four places (a tower in one of them that the track climbs over and leaves
            // standing), stations with platforms; a train on the timetable stops, you board it (she comes too), it pulls
            // away; inside, the dining car round you; dinner on the train; you get off on the walkway; pictures from in
            // and out, of the station and from the air
            if (TestPlan.want("train")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                final int cx = -4000, cz = 4000;
                String built = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    lvl.getChunk(cx >> 4, cz >> 4);
                    int g = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                    pl.teleportTo(lvl, cx + 0.5, g, cz + 0.5, java.util.Set.of(), 0, 0, true);
                    List<com.beckytidus.girlfriendmod.city.WorldMap.Box> boxes = new ArrayList<>();
                    String[] railIds = {"rail_a", "rail_b", "rail_c", "rail_d"};
                    for (int i = 0; i < 4; i++) {
                        double a = Math.toRadians(45 + i * 90);
                        int bx = cx + (int) (Math.cos(a) * 450), bz = cz + (int) (Math.sin(a) * 450);
                        boxes.add(new com.beckytidus.girlfriendmod.city.WorldMap.Box(railIds[i], bx - 60, bz - 60, bx + 60, bz + 60));
                    }
                    var rail = com.beckytidus.girlfriendmod.city.Railway.prepare(lvl, boxes, g);
                    if (rail == null) return "no plan";
                    for (int i = 0; i < rail.lines().size(); i++)
                        com.beckytidus.girlfriendmod.city.BuildQueue.submit(lvl, com.beckytidus.girlfriendmod.city.Railway.steps(rail, i, g, boxes, java.util.Map.of()), null, null);
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    // both tracks: the deck laid all the way, legs under it, level, clear of the places, a platform and a
                    // readable name board at every station
                    int deck = 0, n = 0, pillars = 0, platforms = 0, stations = 0, boardsReadable = 0, widest = 0, level = 0, nearest = Integer.MAX_VALUE;
                    for (var p : rail.paths()) {
                        for (int i = 0; i < p.n; i += 25) {
                            n++;
                            var st = lvl.getBlockState(new net.minecraft.core.BlockPos((int) Math.floor(p.x[i]), (int) p.y[i], (int) Math.floor(p.z[i])));
                            if (com.beckytidus.girlfriendmod.city.Railway.TRACK.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath())) deck++;
                            if ((int) p.y[i] == g + com.beckytidus.girlfriendmod.city.Railway.UP) level++;
                            for (var bx : boxes) {
                                double ddx = Math.max(Math.max(bx.x0() - p.x[i], 0), p.x[i] - bx.x1()), ddz = Math.max(Math.max(bx.z0() - p.z[i], 0), p.z[i] - bx.z1());
                                nearest = Math.min(nearest, (int) Math.hypot(ddx, ddz));
                            }
                        }
                        for (int i = 0; i < p.n; i += com.beckytidus.girlfriendmod.city.Railway.PILLAR_EVERY)
                            if (lvl.getBlockState(new net.minecraft.core.BlockPos((int) Math.floor(p.x[i]), g + 2, (int) Math.floor(p.z[i]))).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)) pillars++;
                        for (int s0 : p.stopAt) {
                            stations++;
                            double[] at = p.at(s0), ah = p.at(s0 + 1);
                            double ddx = ah[0] - at[0], ddz = ah[2] - at[2], l = Math.hypot(ddx, ddz);
                            int px = (int) Math.floor(at[0] - ddz / l * 6), pz = (int) Math.floor(at[2] + ddx / l * 6);
                            if (lvl.getBlockState(new net.minecraft.core.BlockPos(px, (int) at[1], pz)).is(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ)) platforms++;
                            int[] f = com.beckytidus.girlfriendmod.city.Railway.boardFront(p, s0);
                            int letters = 0, backing = 0;
                            for (int x = f[0]; x <= f[2]; x++) for (int z = f[1]; z <= f[3]; z++) for (int y = f[4]; y <= f[5]; y++)
                                if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).getBlock()).getPath().equals("white_concrete")) letters++;
                            var dir = net.minecraft.core.Direction.from2DDataValue(f[6]);
                            boolean ns = dir.getAxis() == net.minecraft.core.Direction.Axis.Z;
                            for (int t = -60; t <= 60; t++)
                                if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(new net.minecraft.core.BlockPos(ns ? f[7] + t : f[7], f[4] + 3, ns ? f[8] : f[8] + t)).getBlock()).getPath().equals("black_concrete")) backing++;
                            widest = Math.max(widest, backing);
                            int backLetters = 0, bx0 = dir.getStepX() * 2, bz0 = dir.getStepZ() * 2;
                            for (int x = f[0]; x <= f[2]; x++) for (int z = f[1]; z <= f[3]; z++) for (int y = f[4]; y <= f[5]; y++)
                                if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(new net.minecraft.core.BlockPos(x - bx0, y, z - bz0)).getBlock()).getPath().equals("white_concrete")) backLetters++;
                            if (letters >= 20 && backLetters == letters) boardsReadable++;
                        }
                    }
                    return "g=" + g + " lines=" + rail.lines().size() + " names=" + rail.lines().get(0).name() + "," + rail.lines().get(rail.lines().size() - 1).name()
                        + " length=" + rail.paths().get(0).n + " deck=" + deck + "/" + n + " level=" + level + "/" + n + " pillars=" + pillars + " nearestPlace=" + nearest
                        + " platforms=" + platforms + "/" + stations + " boards=" + boardsReadable + "/" + stations + " widestBoard=" + widest
                        + " fast=" + (rail.paths().get(rail.paths().size() - 1).speed > rail.paths().get(0).speed);
                });
                // a train standing at the second station, you on the platform beside it
                String boarding = sp.getServer().computeOnServer(server -> {
                    var rail = com.beckytidus.girlfriendmod.city.Railway.built(server);
                    if (rail == null) return "no railway";
                    var p = rail.paths().get(0);
                    var tt = com.beckytidus.girlfriendmod.ride.Trains.timetable(p);
                    com.beckytidus.girlfriendmod.ride.Trains.shift = (long) tt.legStart()[1] + 20 - server.overworld().getGameTime();
                    double[] at = p.at(p.stopAt[1]), ah = p.at(p.stopAt[1] + 1);
                    double ddx = ah[0] - at[0], ddz = ah[2] - at[2], l = Math.hypot(ddx, ddz);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.util.FarMove.hold(server.overworld(), at[0] - ddz / l * 6, at[2] + ddx / l * 6, 100);
                    pl.teleportTo(server.overworld(), at[0] - ddz / l * 6, at[1] + 1, at[2] + ddx / l * 6, java.util.Set.of(), 0, 0, true);
                    var g = liveGirl(server, pl);
                    g.setNoAi(false);
                    if (g.getSession() != null) g.getSession().stop(pl);
                    g.stopRiding();
                    com.beckytidus.girlfriendmod.util.FarMove.to(g, pl.getX() + 1, pl.getY(), pl.getZ());
                    return "ok";
                });
                ctx.waitTicks(30);
                String herBefore = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                    if (g == null) return "notYours";
                    String was = "session=" + (g.getSession() == null ? "none" : g.getSession().def().id) + " interaction=" + (g.isInInteraction() ? g.getInteractionId() : "none") + " riding=" + (g.getVehicle() != null)
                        + String.format(java.util.Locale.ROOT, " dist=%.1f", g.distanceTo(pl)) + " youMode=" + pl.gameMode.getGameModeForPlayer().getName() + " girls=" + server.overworld().getEntities(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, e -> e.isAlive() && e.isOwnedBy(pl)).size();
                    // (she's free to come along: nothing left over from an earlier scene)
                    if (g.getSession() != null) g.getSession().stop(pl);
                    if (g.getVehicle() != null) g.stopRiding();
                    return was;
                });
                String onBoard = sp.getServer().computeOnServer(server -> {
                    com.beckytidus.girlfriendmod.ride.Trains.forceTick(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String why = com.beckytidus.girlfriendmod.ride.Trains.board(pl, 0, 0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                    boolean you = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.TrainCarEntity c && c.car() == com.beckytidus.girlfriendmod.ride.Trains.RIDE_CAR;
                    if (g != null && g.getVehicle() != pl.getVehicle()) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF TRAIN her not aboard: interaction={} vehicle={} passengers={} dist={}",
                        g.getInteractionId(), g.getVehicle(), pl.getVehicle() == null ? -1 : pl.getVehicle().getPassengers().size(), g.distanceTo(pl));
                    return "why=" + why + " you=" + you + " her=" + (g != null && g.getVehicle() == pl.getVehicle()) + " stopped=" + (pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.TrainCarEntity c ? c.stoppedAt() : -9);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(10);
                outsidePic(ctx, "train_at_station", -9, 3, 4);
                double[] start = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return new double[]{pl.getX(), pl.getZ()};
                });
                ctx.waitTicks(320);
                String moving = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String spacing = "";
                    var lvl = server.overworld();
                    List<com.beckytidus.girlfriendmod.entity.TrainCarEntity> cars = new ArrayList<>(lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.TrainCarEntity.class, pl.getBoundingBox().inflate(80)));
                    cars.sort(java.util.Comparator.comparingInt(com.beckytidus.girlfriendmod.entity.TrainCarEntity::car));
                    for (int i = 1; i < cars.size(); i++) spacing += String.format(java.util.Locale.ROOT, "%.1f,", cars.get(i).position().distanceTo(cars.get(i - 1).position()));
                    return String.format(java.util.Locale.ROOT, "moved=%.0f cars=%d spacing=%s", Math.hypot(pl.getX() - start[0], pl.getZ() - start[1]), cars.size(), spacing);
                });
                long cab0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn);
                ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(10); } });
                ctx.waitTicks(10);
                ridePic(ctx, "train_inside_table");
                ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot() - 80); mc.player.setXRot(12); } });
                ctx.waitTicks(6);
                ridePic(ctx, "train_inside_window");
                ctx.runOnClient(mc -> { if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot() + 100); mc.player.setXRot(5); } });
                ctx.waitTicks(6);
                ridePic(ctx, "train_inside_bar");
                boolean cabinDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.CabinRenderer.drawn) > cab0;
                // dinner on the train
                String date = sp.getServer().computeOnServer(server -> {
                    String why = com.beckytidus.girlfriendmod.ride.Trains.date(server.getPlayerList().getPlayers().get(0));
                    return why == null ? "started" : why;
                });
                ctx.runOnClient(mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); if (mc.player != null && mc.player.getVehicle() != null) { mc.player.setYRot(mc.player.getVehicle().getYRot()); mc.player.setXRot(12); } });
                ctx.waitTicks(40);
                ridePic(ctx, "train_night_wine");
                StringBuilder path = new StringBuilder();
                for (int idx : new int[]{0, 0, 0, 1, 0, 0, 1, 0}) {
                    String r = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g == null || g.getSession() == null) return "none";
                        g.getSession().choose(pl, idx);
                        return g.getSession() == null ? "ended" : g.getSession().stage().id;
                    });
                    path.append(r).append(r.equals("ended") ? "" : ">");
                    ctx.waitTicks(30);
                    if (r.equals("dinner")) ridePic(ctx, "train_night_dinner");
                    if (r.equals("beside")) ridePic(ctx, "train_night_beside");
                }
                // outside: from beside the viaduct, and from above
                outsidePic(ctx, "train_passing", 16, 2, -6);
                outsidePic(ctx, "train_from_above", 30, 45, 30);
                long outsideDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.ride.TrainRenderer.drawn);
                // off between stations: onto the walkway beside the track, her with you
                String off = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.TrainCarEntity car)) return "notOn";
                    double deck = car.getY() - 1;
                    pl.stopRiding();
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                    double fromTrack = Math.hypot(pl.getX() - car.getX(), pl.getZ() - car.getZ());
                    return String.format(java.util.Locale.ROOT, "riding=%s height=%.1f fromTrack=%.1f herOff=%s", pl.isPassenger(), pl.getY() - deck, fromTrack, g != null && !g.isPassenger());
                });
                double offH = off.contains("height=") ? Double.parseDouble(off.replaceAll(".*height=(-?[0-9.]+).*", "$1")) : 99;
                double offD = off.contains("fromTrack=") ? Double.parseDouble(off.replaceAll(".*fromTrack=([0-9.]+).*", "$1")) : 99;
                int deckOk = Integer.parseInt(built.replaceAll(".*deck=(\\d+)/.*", "$1")), deckN = Integer.parseInt(built.replaceAll(".*deck=\\d+/(\\d+).*", "$1"));
                boolean ok = built.contains("lines=2 names=Regional,High-Speed") && deckOk >= deckN * 0.95 && Integer.parseInt(built.replaceAll(".*pillars=(\\d+).*", "$1")) > 40
                    && built.replaceAll(".*level=(\\d+)/(\\d+).*", "$1").equals(built.replaceAll(".*level=(\\d+)/(\\d+).*", "$2"))
                    && Integer.parseInt(built.replaceAll(".*nearestPlace=(-?\\d+).*", "$1")) >= 30 && built.contains("fast=true")
                    && built.contains("platforms=8/8") && built.contains("boards=8/8")
                    && Integer.parseInt(built.replaceAll(".*widestBoard=(\\d+).*", "$1")) <= com.beckytidus.girlfriendmod.city.Railway.BOARD_MAX && onBoard.equals("why=null you=true her=true stopped=1")
                    && Double.parseDouble(moving.replaceAll(".*moved=([0-9]+).*", "$1")) > 60 && moving.contains("cars=4") && cabinDrawn && date.equals("started")
                    && path.toString().equals("talk>dinner>feed>tipsy>beside>kiss>cuddle>ended") && outsideDrawn > 0 && off.startsWith("riding=false") && Math.abs(offH - 1) < 1.2 && offD < 4 && off.endsWith("herOff=true");
                for (String sp2 : moving.replaceAll(".*spacing=", "").split(",")) if (!sp2.isBlank()) ok &= Math.abs(Double.parseDouble(sp2) - com.beckytidus.girlfriendmod.ride.Trains.CAR) < 1.5;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK train {} | herBefore: " + herBefore + " | board: {} | {} | cabin={} date={} path={} outside={} | off: {} {}", built, onBoard, moving, cabinDrawn, date, path, outsideDrawn, off, ok ? "PASS" : "FAIL");
                // the Train Pass from far off the line (both of you out in the country): a fade, and you're both in the
                // dining car of the nearest train (she used to be moved into a chunk that wasn't loaded and vanish)
                int fm0 = com.beckytidus.girlfriendmod.util.FarMove.moves;
                String passWhy = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                    var lvl = server.overworld();
                    int fx = cx + 1500, fz = cz + 1500;
                    com.beckytidus.girlfriendmod.util.FarMove.hold(lvl, fx, fz, 100);
                    int fy = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz);
                    pl.teleportTo(lvl, fx + 0.5, fy, fz + 0.5, java.util.Set.of(), 0, 0, true);
                    var g = liveGirl(server, pl);
                    if (g.getSession() != null) g.getSession().stop(pl);
                    g.stopRiding();
                    com.beckytidus.girlfriendmod.util.FarMove.to(g, fx + 1.5, fy, fz + 0.5);
                    return "ok";
                });
                ctx.waitTicks(40);
                passWhy = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.ride.Trains.pass(server.getPlayerList().getPlayers().get(0)));
                ctx.waitTicks(80);
                String passed = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                    boolean you = pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.TrainCarEntity c && c.car() == com.beckytidus.girlfriendmod.ride.Trains.RIDE_CAR;
                    return "you=" + you + " her=" + (g != null && g.getVehicle() != null && g.getVehicle() == pl.getVehicle()) + " herFound=" + (g != null);
                });
                int farMoves = com.beckytidus.girlfriendmod.util.FarMove.moves - fm0;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK train_pass {} | {} farMoves={} {}", passWhy, passed, farMoves,
                    passWhy.startsWith("🚆 Boarding") && passed.equals("you=true her=true herFound=true") && farMoves >= 2 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                    var her = SceneStage.girl();
                    if (her != null) {
                        her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    try {
                        java.nio.file.Files.deleteIfExists(com.beckytidus.girlfriendmod.city.Railway.file(server));
                    } catch (Exception ignored) {
                    }
                    com.beckytidus.girlfriendmod.city.Railway.forget();
                    for (var c : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.TrainCarEntity.class, pl.getBoundingBox().inflate(400))) c.discard();
                    com.beckytidus.girlfriendmod.ride.Trains.forget();
                    com.beckytidus.girlfriendmod.ride.Trains.shift = 0;
                    dropTestGirl(); // (a girl brought in for the test if the stage girl was gone: not left following you)
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // a street race: countdown, checkpoints pinned on the map one after another, a time at the end
            if (TestPlan.want("street_race")) {
                String setup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    pl.setHealth(pl.getMaxHealth());
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR, lvl);
                    car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    return "ok";
                });
                ctx.waitTicks(40);
                if (setup.equals("ok")) setup = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend race");
                    return "cps=" + com.beckytidus.girlfriendmod.city.Race.checkpoints(pl).size();
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(70); // the countdown
                String pin = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.active + "/" + com.beckytidus.girlfriendmod.client.car.Gps.label);
                ctx.takeScreenshot("race_start");
                int fin0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Race.finished);
                int n = setup.startsWith("cps=") ? Integer.parseInt(setup.substring(4)) : 0;
                for (int i = 0; i < n; i++) {
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var cps = com.beckytidus.girlfriendmod.city.Race.checkpoints(pl);
                        if (cps.isEmpty() || !(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car)) return;
                        // drive there (well, hop there): the next one is whichever is pinned now
                        int idx = com.beckytidus.girlfriendmod.city.Race.index(pl);
                        if (idx < 0) return;
                        var c = cps.get(idx);
                        car.teleportTo(c.x, c.y, c.z); // (the client drives a car you're in: a proper teleport so it agrees)
                        com.beckytidus.girlfriendmod.city.Race.step(server, pl); // (look now, before the client's next move packet lands)
                    });
                    // wait until it counts (or give up after a second)
                    int raceIdx0 = i;
                    for (int w = 0; w < 10; w++) {
                        ctx.waitTicks(2);
                        int idxNow = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            return com.beckytidus.girlfriendmod.city.Race.racing(pl) ? com.beckytidus.girlfriendmod.city.Race.index(pl) : 99;
                        });
                        if (idxNow > raceIdx0) break;
                    }
                }
                String result = sp.getServer().computeOnServer(server -> "finished=" + (com.beckytidus.girlfriendmod.city.Race.finished - fin0) + " time=" + com.beckytidus.girlfriendmod.city.Race.lastTime);
                ctx.takeScreenshot("race_finish");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK street_race {} pin={} {} {}", setup, pin, result,
                    setup.startsWith("cps=") && n >= 3 && pin.startsWith("true/Checkpoint 1/") && result.startsWith("finished=1") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    pl.stopRiding();
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the beach and marina: sand, palm trees, piers, boats, and the yacht
            if (TestPlan.want("city_beach")) {
                String res = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true);
                    pl.teleportTo(lvl, 12000.5, SceneStage.Y + 1, 12000.5, java.util.Set.of(), 0, 0, true);
                    try { java.nio.file.Files.deleteIfExists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_marina.txt")); } catch (Exception ignored) { }
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend beach");
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    var o = com.beckytidus.girlfriendmod.city.Marina.lastOrigin;
                    if (o == null) return "no beach";
                    java.util.function.Function<net.minecraft.core.BlockPos, String> id = q -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(q).getBlock()).getPath();
                    var y = com.beckytidus.girlfriendmod.city.Marina.lastYacht;
                    int boats = lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(o).inflate(160),
                        e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().endsWith("_boat")).size();
                    return "sand=" + id.apply(o.offset(10, 0, 12)) + " water=" + id.apply(o.offset(10, 0, 60)) + " yacht=" + (y == null ? "none" : id.apply(y.below(2).west(5)))
                        + " deck=" + (y == null ? "none" : id.apply(y.below())) + " boats=" + boats + " saved=" + (com.beckytidus.girlfriendmod.city.Marina.load(server) != null);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                var mo = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Marina.lastOrigin);
                if (mo != null) {
                    double[][] views = {{70, 6, 2, 0, 18}, {52, 5, 50, -60, 8}, {70, 40, -30, 0, 45}};
                    String[] names = {"beach_boardwalk", "beach_yacht", "beach_aerial"};
                    for (int v = 0; v < views.length; v++) {
                        double[] vw = views[v];
                        movePlayer(sp, mo.getX() + vw[0], mo.getZ() + Math.max(2, vw[2]));
                        ctx.runOnClient(mc -> {
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(mo.getX() + vw[0], mo.getY() + vw[1], mo.getZ() + vw[2]);
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) vw[3];
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) vw[4];
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                        });
                        ctx.waitTicks(v == 0 ? 80 : 40);
                        ctx.takeScreenshot(names[v]);
                    }
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_beach {} {}", res,
                    res.contains("sand=sand") && res.contains("water=water") && res.contains("yacht=white_concrete") && res.contains("deck=birch_planks")
                        && !res.contains("boats=0") && res.contains("saved=true") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    server.overworld().setChunkForced(0, 0, false);
                });
                ctx.runOnClient(SceneShots::restore);
                ctx.waitTicks(20);
            }
            // police: a red light and a crash get you stars, cops come along the streets, a bust, a respray, and losing them
            if (TestPlan.want("city_police")) {
                String poSetup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    var gr = com.beckytidus.girlfriendmod.city.Traffic.grid(server);
                    if (place == null || place.span() <= 0 || gr == null) return "no city";
                    com.beckytidus.girlfriendmod.city.Wanted.reset();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true);
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    pl.setHealth(pl.getMaxHealth());
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, lvl);
                    car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    return "ok";
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(40);
                // 1. a red light: roll south into a junction whose light is red that way (a camera always catches it here)
                String poRed = "skip";
                if (poSetup.equals("ok")) {
                    int[] jm = sp.getServer().computeOnServer(server -> {
                        var gr = com.beckytidus.girlfriendmod.city.Traffic.grid(server);
                        long now = server.overworld().getGameTime();
                        for (int k = 0; k <= gr.size(); k++) for (int m = 1; m <= gr.size(); m++)
                            if (com.beckytidus.girlfriendmod.city.Traffic.street(server.overworld(), gr, k, m, 0)
                                && com.beckytidus.girlfriendmod.city.Traffic.light(now, k, m, 2) == 0 && com.beckytidus.girlfriendmod.city.Traffic.light(now + 40, k, m, 2) == 0)
                                return new int[]{k, m};
                        return new int[]{-1, -1};
                    });
                    if (jm[0] >= 0) {
                        int rc0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.redRuns);
                        double redWas = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.redChance);
                        sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.redChance = 1);
                        for (int i = 0; i < 14; i++) {
                            int step = i;
                            sp.getServer().runOnServer(server -> {
                                var gr = com.beckytidus.girlfriendmod.city.Traffic.grid(server);
                                var pl = server.getPlayerList().getPlayers().get(0);
                                if (pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car)
                                    car.teleportTo(gr.jx(jm[0]) + 3.5, gr.g() + 1, gr.jz(jm[1]) - 5 + step * 0.7);
                            });
                            ctx.waitTicks(1);
                        }
                        ctx.waitTicks(4);
                        poRed = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            return "red=" + (com.beckytidus.girlfriendmod.city.Wanted.redRuns - rc0) + "/stars" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl);
                        });
                        sp.getServer().runOnServer(server -> {
                            // (back to the game's own chance: 0, nobody calls it in unless a cop sees it. Put back to an
                            // old 0.4 here, an unseen bump in the next step got a star 40% of the time)
                            com.beckytidus.girlfriendmod.city.Wanted.redChance = redWas;
                            com.beckytidus.girlfriendmod.city.Wanted.reset();
                        });
                    } else poRed = "nojunction";
                }
                ctx.waitTicks(10);
                // 2. a crash: shunt into the nearest traffic car from behind
                int poCr0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.crashes);
                String poTraffic = "";
                for (int poTry = 0; poTry < 15 && poTraffic.isEmpty(); poTry++) {
                    if (poTry > 0) ctx.waitTicks(20);
                    poTraffic = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        // one going straight down a street (not turning in a junction)
                        var list = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(120),
                            c -> c.isTraffic() && !c.isPolice() && !c.herDriving() && c.trafficDriver() != null && !c.trafficDriver().inJunction && c.trafficDriver().speed > 0.1);
                        list.sort(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(pl)));
                        return list.isEmpty() ? "" : list.get(0).getUUID().toString();
                    });
                }
                String poTrafficF = poTraffic;
                if (!poTraffic.isEmpty()) {
                    // line up behind it, then really drive into it (W held: the client drives your car)
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var o = server.overworld().getEntity(java.util.UUID.fromString(poTrafficF));
                        if (o == null || !(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car)) return;
                        var fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, o.getYRot());
                        car.teleportTo(server.overworld(), o.getX() - fwd.x * 7, o.getY(), o.getZ() - fwd.z * 7, java.util.Set.of(), o.getYRot(), 0, true);
                        pl.setYRot(o.getYRot());
                    });
                    ctx.waitTicks(2);
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    // (it drives away at about your speed: if it's still well ahead after a while, line up close behind it again)
                    for (int i = 0; i < 75; i++) {
                        ctx.waitTicks(2);
                        if (i % 20 == 19) sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var o = server.overworld().getEntity(java.util.UUID.fromString(poTrafficF));
                            if (o == null || !(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car) || car.distanceTo(o) < 5) return;
                            var fwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, o.getYRot());
                            car.teleportTo(server.overworld(), o.getX() - fwd.x * 4, o.getY(), o.getZ() - fwd.z * 4, java.util.Set.of(), o.getYRot(), 0, true);
                            pl.setYRot(o.getYRot());
                        });
                        int cr = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.crashes);
                        if (i % 5 == 0) sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var o = server.overworld().getEntity(java.util.UUID.fromString(poTrafficF));
                            if (o != null && pl.getVehicle() != null)
                                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CRASH gap={} {}", String.format(java.util.Locale.ROOT, "%.2f", pl.getVehicle().distanceTo(o)), com.beckytidus.girlfriendmod.city.Wanted.debug(pl));
                        });
                        if (cr > poCr0) break;
                    }
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    ctx.waitTicks(10);
                }
                String poCrash = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return (poTrafficF.isEmpty() ? "notraffic " : "") + "crash=" + (com.beckytidus.girlfriendmod.city.Wanted.crashes - poCr0) + "/stars" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl);
                });
                // park on the street again and wait for the police to come
                sp.getServer().runOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    if (pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car) car.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                    // (a star even if the crash missed, so the rest still runs)
                    if (com.beckytidus.girlfriendmod.city.Wanted.stars(pl) == 0) com.beckytidus.girlfriendmod.city.Wanted.add(pl, 1, "test");
                });
                int poHud = 0;
                double poClosest = 999;
                int poBusts0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.busts);
                boolean poShot = false;
                int poWaited = 0;
                for (; poWaited < 1600; poWaited += 20) {
                    ctx.waitTicks(20);
                    if (poHud == 0) poHud = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.wanted);
                    double cd = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        double best = 999;
                        for (var c : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(200), com.beckytidus.girlfriendmod.entity.CarEntity::isPolice))
                            best = Math.min(best, c.distanceTo(pl));
                        return best;
                    });
                    poClosest = Math.min(poClosest, cd);
                    if (poWaited % 200 == 0) sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        for (var c : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(200), com.beckytidus.girlfriendmod.entity.CarEntity::isPolice))
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF COP at {} {} dist={} {} stars={}", (int) c.getX(), (int) c.getZ(), (int) c.distanceTo(pl),
                                c.trafficDriver() == null ? "nodriver" : c.trafficDriver().debug(), com.beckytidus.girlfriendmod.city.Wanted.debug(pl)
                                + " carMoved=" + (pl.getVehicle() == null ? "nocar" : String.format(java.util.Locale.ROOT, "%.3f", Math.hypot(pl.getVehicle().getX() - pl.getVehicle().xo, pl.getVehicle().getZ() - pl.getVehicle().zo))));
                    });
                    if (!poShot && cd < 16) {
                        var copPos = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var list = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(40), com.beckytidus.girlfriendmod.entity.CarEntity::isPolice);
                            return list.isEmpty() ? null : list.get(0).position();
                        });
                        if (copPos != null) {
                            ctx.runOnClient(mc -> {
                                // up behind the police car, looking past it at you
                                var me = mc.player.position();
                                var away = new Vec3(copPos.x - me.x, 0, copPos.z - me.z).normalize();
                                var cam = copPos.add(away.scale(6)).add(0, 4.5, 0);
                                var look = copPos.add(me).scale(0.5).subtract(cam);
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                            });
                            ctx.waitTicks(3);
                        }
                        ctx.takeScreenshot("police_chase");
                        ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                        poShot = true;
                    }
                    int b = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.busts);
                    if (b > poBusts0) break;
                    if (poWaited > 0 && poWaited % 400 == 0) sp.getServer().runOnServer(server -> {
                        // a cop that can't find a way through (other tests reshape the streets): bring it round the corner
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var list = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(200), com.beckytidus.girlfriendmod.entity.CarEntity::isPolice);
                        if (!list.isEmpty() && list.get(0).distanceTo(pl) > 14) {
                            list.get(0).teleportTo(pl.getX(), pl.getY() - 0.5, pl.getZ() - 12);
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF COP nudged closer");
                        }
                    });
                }
                if (!poShot) ctx.takeScreenshot("police_chase");
                String poBust = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return "spawned=" + com.beckytidus.girlfriendmod.city.Wanted.copsSpawned + " closest=" + (int) Math.round(0) + " busted=" + (com.beckytidus.girlfriendmod.city.Wanted.busts - poBusts0)
                        + " after=" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl);
                }).replace("closest=0", "closest=" + (int) poClosest);
                // 3. a respray at Pink Customs clears it
                ctx.waitTicks(110); // (the grace after a bust)
                String poResp = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.city.Wanted.add(pl, 2, "test");
                    int before = com.beckytidus.girlfriendmod.city.Wanted.stars(pl);
                    boolean ib = pl.getAbilities().instabuild;
                    pl.getAbilities().instabuild = true;
                    String r = com.beckytidus.girlfriendmod.city.Customs.apply(pl, "paint", "light_blue");
                    pl.getAbilities().instabuild = ib;
                    return "respray=" + before + "->" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl) + (r.contains("lost you") ? "/said" : "/silent");
                });
                ctx.waitTicks(110);
                // 4. losing them: out of the city and out of sight
                int poEsc0 = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.city.Wanted.add(pl, 1, "test");
                    return com.beckytidus.girlfriendmod.city.Wanted.escapes;
                });
                ctx.waitTicks(60);
                int poCopsBefore = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Wanted.cops(server.getPlayerList().getPlayers().get(0)));
                boolean poWasCreative = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).isCreative());
                sp.getServer().runOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.city.Wanted.loseBase = 2; // (60 ticks hidden at one star: the flashing is checked at 30)
                    com.beckytidus.girlfriendmod.city.Wanted.losePerStar = 1;
                    com.beckytidus.girlfriendmod.city.Wanted.searchTicks = 20;
                    pl.stopRiding();
                    pl.teleportTo(server.overworld(), place.x0() - 260.5, place.ground() + 1, place.z0() - 260.5, java.util.Set.of(), 0, 0, true);
                });
                // out of their sight: the stars flash (on your screen too) and they search round where they last saw you
                ctx.waitTicks(30);
                String poSearch = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var ls = com.beckytidus.girlfriendmod.city.Wanted.lastSeen(pl);
                    return "seen=" + com.beckytidus.girlfriendmod.city.Wanted.seenNow(pl) + " lastSeenFar=" + (ls != null && Math.hypot(ls[0] - pl.getX(), ls[1] - pl.getZ()) > 100)
                        + " stars=" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl);
                });
                boolean poFlash = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.searching);
                ctx.waitTicks(70);
                String poEsc = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.city.Wanted.loseBase = 8;
                    com.beckytidus.girlfriendmod.city.Wanted.losePerStar = 4;
                    com.beckytidus.girlfriendmod.city.Wanted.searchTicks = 400;
                    return "copsBefore=" + poCopsBefore + " escaped=" + (com.beckytidus.girlfriendmod.city.Wanted.escapes - poEsc0) + " left=" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl)
                        + " search[" + poSearch + " flash=" + poFlash + "]";
                });
                // switching police chases off in Settings ends a chase right away
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.city.Wanted.forgetAll();
                    com.beckytidus.girlfriendmod.city.Wanted.add(pl, 1, "test");
                    com.beckytidus.girlfriendmod.util.ModSettings.cityPolice = false;
                });
                ctx.waitTicks(6);
                poEsc += sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.util.ModSettings.cityPolice = true;
                    return " offClears=" + (com.beckytidus.girlfriendmod.city.Wanted.stars(pl) == 0);
                });
                ctx.waitTicks(4);
                int poHudAfter = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.wanted);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_police {} {} {} hud={}/{} {} {} {} {}", poSetup, poRed, poCrash, poHud, poHudAfter, poBust, poResp, poEsc,
                    poSetup.equals("ok") && (poRed.startsWith("red=1/stars") || poRed.equals("nojunction")) && poCrash.startsWith("crash=1/stars0") && poHud >= 1 && poHudAfter == 0
                        && poBust.contains("busted=1 after=0") && poResp.equals("respray=2->0/said") && poEsc.contains("escaped=1 left=0") && !poEsc.contains("copsBefore=0") && poEsc.contains("offClears=true")
                        && poEsc.contains("search[seen=false lastSeenFar=true stars=1 flash=true]") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    pl.stopRiding();
                    if (v != null) v.discard();
                    com.beckytidus.girlfriendmod.city.Wanted.reset();
                    pl.setGameMode(poWasCreative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    for (var c : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(400),
                        c -> c.isTraffic() && !c.herDriving())) c.discard();
                    server.overworld().setChunkForced(0, 0, false);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // courier jobs: a parcel, a pin with a timer, emeralds on delivery, the next job, a missed one, clocking off
            if (TestPlan.want("city_courier")) {
                String coSetup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    pl.setHealth(pl.getMaxHealth());
                    pl.getInventory().clearContent();
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, lvl);
                    car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend job");
                    var d = com.beckytidus.girlfriendmod.city.Courier.drop(pl);
                    return d == null ? "nojob" : "job dist=" + (int) Math.hypot(d.x - pl.getX(), d.z - pl.getZ());
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(30);
                String coPin = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Gps.active + "/" + com.beckytidus.girlfriendmod.client.car.Gps.label.startsWith("📦")
                    + "/" + com.beckytidus.girlfriendmod.client.car.Gps.timeLeft(mc));
                ctx.takeScreenshot("courier_job");
                int coDel0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Courier.delivered);
                var coFirst = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Courier.drop(server.getPlayerList().getPlayers().get(0)));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var d = com.beckytidus.girlfriendmod.city.Courier.drop(pl);
                    if (d != null && pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car) car.teleportTo(d.x, d.y, d.z);
                });
                // (the drop is checked on the server's ticks, which a busy test machine runs fewer of: wait for those)
                // (and your game, sending where it thinks the car is, can put it back where it was: put it on the drop again)
                for (int w = 0; w < 160 && sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Courier.delivered) == coDel0; w += 10) {
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var d = com.beckytidus.girlfriendmod.city.Courier.drop(pl);
                        if (d != null && pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car && Math.hypot(car.getX() - d.x, car.getZ() - d.z) > 3) car.teleportTo(d.x, d.y, d.z);
                        // (out of the car somehow: walk the parcel up on foot, which counts the same)
                        else if (d != null && pl.getVehicle() == null && Math.hypot(pl.getX() - d.x, pl.getZ() - d.z) > 3) pl.teleportTo(server.overworld(), d.x, d.y, d.z, java.util.Set.of(), 0, 0, true);
                    });
                    waitServerTicks(ctx, sp, 10);
                }
                String coWhere = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var d = com.beckytidus.girlfriendmod.city.Courier.drop(pl);
                    var you = pl.getVehicle() != null ? pl.getVehicle() : pl;
                    return "inCar=" + (pl.getVehicle() != null) + (d == null ? " noDropNow" : String.format(java.util.Locale.ROOT, " fromDrop=%.1f", Math.hypot(you.getX() - d.x, you.getZ() - d.z)));
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF courier after the drive: {}", coWhere);
                String coPaid = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    int em = 0;
                    for (int i = 0; i < pl.getInventory().getContainerSize(); i++)
                        if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) em += pl.getInventory().getItem(i).getCount();
                    return "delivered=" + (com.beckytidus.girlfriendmod.city.Courier.delivered - coDel0) + " emeralds=" + em + " pay=" + com.beckytidus.girlfriendmod.city.Courier.lastPay;
                });
                ctx.waitTicks(75); // the next job comes in
                String coNext = sp.getServer().computeOnServer(server -> {
                    var d = com.beckytidus.girlfriendmod.city.Courier.drop(server.getPlayerList().getPlayers().get(0));
                    return "next=" + (d != null && coFirst != null && d.distanceTo(coFirst) > 1);
                });
                String coNextPin = ctx.computeOnClient(mc -> "pin=" + com.beckytidus.girlfriendmod.client.car.Gps.active);
                // run out the clock
                int coFail0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Courier.failed);
                sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.city.Courier.rush(server.getPlayerList().getPlayers().get(0)));
                ctx.waitTicks(10);
                String coFail = sp.getServer().computeOnServer(server -> "failed=" + (com.beckytidus.girlfriendmod.city.Courier.failed - coFail0));
                // a new shift, then clock off
                String coOff = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String a = com.beckytidus.girlfriendmod.city.Courier.start(pl);
                    boolean on = com.beckytidus.girlfriendmod.city.Courier.working(pl);
                    String b = com.beckytidus.girlfriendmod.city.Courier.start(pl);
                    return "on=" + on + " off=" + !com.beckytidus.girlfriendmod.city.Courier.working(pl) + (b.startsWith("Clocked off") ? "/said" : "/" + b);
                });
                ctx.waitTicks(5);
                String coPinOff = ctx.computeOnClient(mc -> "pinAfter=" + com.beckytidus.girlfriendmod.client.car.Gps.active);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_courier {} pin={} {} {} {} {} {} {} {}", coSetup, coPin, coPaid, coNext, coNextPin, coFail, coOff, coPinOff,
                    coSetup.startsWith("job dist=") && coPin.startsWith("true/true/⏱ ") && coPaid.startsWith("delivered=1") && !coPaid.contains("emeralds=0")
                        && coNext.equals("next=true") && coNextPin.equals("pin=true") && coFail.equals("failed=1") && coOff.equals("on=true off=true/said") && coPinOff.equals("pinAfter=false") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    pl.stopRiding();
                    if (v != null) v.discard();
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // date night: she picks a place for the hour, it's pinned, you both go, the date runs, she's happy
            if (TestPlan.want("city_date")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String dtSetup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = liveGirl(server, pl);
                    if (g == null) return "no her";
                    g.stopRiding();
                    g.setNoAi(false);
                    g.setFollowingQuiet(true);
                    g.teleportTo(pl.getX() + 1, pl.getY(), pl.getZ());
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000");
                    com.beckytidus.girlfriendmod.city.DateNight.length = 240;
                    String r = com.beckytidus.girlfriendmod.city.DateNight.start(pl);
                    return "venue=" + com.beckytidus.girlfriendmod.city.DateNight.lastVenue + " on=" + com.beckytidus.girlfriendmod.city.DateNight.on(pl) + " aff=" + g.getAffection()
                        + (r.startsWith("♥ Date night") ? "/said" : "/" + r);
                });
                ctx.waitTicks(5);
                String dtPin = ctx.computeOnClient(mc -> "pin=" + com.beckytidus.girlfriendmod.client.car.Gps.active + "/" + com.beckytidus.girlfriendmod.client.car.Gps.label);
                String dtVenue = dtSetup.replaceAll("venue=(\\w+).*", "$1");
                int dtStarted0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.DateNight.started);
                int dtFin0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.DateNight.finished);
                // go there the quick way (the travel command brings her along)
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend " + dtVenue);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
                int dtW = 0;
                for (; dtW < 300; dtW += 10) {
                    ctx.waitTicks(10);
                    int st = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.DateNight.started);
                    if (st > dtStarted0) break;
                }
                ctx.waitTicks(40);
                ctx.takeScreenshot("date_night");
                String dtThere = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                    return "there=" + com.beckytidus.girlfriendmod.city.DateNight.there(pl) + " herDist=" + (g == null ? -1 : (int) g.distanceTo(pl));
                });
                ctx.waitTicks(260);
                String dtEnd = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                    com.beckytidus.girlfriendmod.city.DateNight.length = 1800;
                    // the same girl all the way through, and her hearts from arriving to the end (+2, +8)
                    return "finished=" + (com.beckytidus.girlfriendmod.city.DateNight.finished - dtFin0) + " on=" + com.beckytidus.girlfriendmod.city.DateNight.on(pl)
                        + " sameGirl=" + java.util.Objects.equals(com.beckytidus.girlfriendmod.city.DateNight.arrivedWith, com.beckytidus.girlfriendmod.city.DateNight.finishedWith)
                        + " hearts=" + com.beckytidus.girlfriendmod.city.DateNight.heartsArrived + "->" + com.beckytidus.girlfriendmod.city.DateNight.heartsFinished;
                });
                int dtAff0 = Integer.parseInt(dtEnd.replaceAll(".*hearts=(-?[0-9]+)->.*", "$1"));
                int dtAff1 = Integer.parseInt(dtEnd.replaceAll(".*->(-?[0-9]+).*", "$1"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_date {} {} {} {} {}", dtSetup, dtPin, dtThere, dtEnd,
                    dtSetup.contains("/said") && java.util.Set.of("club", "penthouse", "casino").contains(dtVenue) && dtPin.startsWith("pin=true/♥ ") && dtThere.startsWith("there=true")
                        && dtEnd.startsWith("finished=1 on=false sameGirl=true") && dtAff0 >= 0 && (dtAff1 >= dtAff0 + 10 || dtAff1 >= 100) ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                    if (her != null) {
                        her.setFollowingQuiet(false);
                        her.getNavigation().stop();
                        if (her == SceneStage.girl()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5); // (another of his stays where she is: one girl on the stage)
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // properties: buy businesses with emeralds (change from emerald blocks), a payday, and it's all still there after a reload
            if (TestPlan.want("city_properties")) {
                String prRes = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    try { java.nio.file.Files.deleteIfExists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_properties.txt")); } catch (Exception ignored) { }
                    com.beckytidus.girlfriendmod.city.Properties.reload();
                    boolean ib = pl.getAbilities().instabuild;
                    pl.getAbilities().instabuild = false;
                    pl.getInventory().clearContent();
                    pl.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 50));
                    java.util.function.Supplier<Integer> ems = () -> {
                        int n = 0;
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) {
                            var st = pl.getInventory().getItem(i);
                            if (st.is(net.minecraft.world.item.Items.EMERALD)) n += st.getCount();
                            if (st.is(net.minecraft.world.item.Items.EMERALD_BLOCK)) n += 9 * st.getCount();
                        }
                        return n;
                    };
                    com.beckytidus.girlfriendmod.city.Properties.list(pl);
                    StringBuilder r = new StringBuilder();
                    String a = com.beckytidus.girlfriendmod.city.Properties.buy(pl, "club");
                    r.append("club:").append(a.startsWith("🏢 You bought") ? "ok" : a).append(" left=").append(ems.get());
                    String again = com.beckytidus.girlfriendmod.city.Properties.buy(pl, "club");
                    r.append(" again:").append(again.contains("already") ? "no" : again);
                    String poor = com.beckytidus.girlfriendmod.city.Properties.buy(pl, "casino");
                    r.append(" casino:").append(poor.contains("costs") ? "poor" : poor);
                    String bad = com.beckytidus.girlfriendmod.city.Properties.buy(pl, "spaceport");
                    r.append(" bad:").append(bad.startsWith("There's no business") ? "no" : bad);
                    pl.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD_BLOCK, 2));
                    String gas = com.beckytidus.girlfriendmod.city.Properties.buy(pl, "gas");
                    r.append(" gas:").append(gas.startsWith("🏢 You bought") ? "ok" : gas).append(" left=").append(ems.get());
                    com.beckytidus.girlfriendmod.city.Properties.payday(server, 1);
                    r.append(" payday=").append(ems.get());
                    com.beckytidus.girlfriendmod.city.Properties.reload();
                    r.append(" saved=").append(String.join(",", com.beckytidus.girlfriendmod.city.Properties.owned(pl)));
                    pl.getAbilities().instabuild = ib;
                    pl.getInventory().clearContent();
                    return r.toString();
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(5);
                ctx.takeScreenshot("properties_chat");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_properties {} {}", prRes,
                    prRes.equals("club:ok left=5 again:no casino:poor bad:no gas:ok left=3 payday=13 saved=club,gas") ? "PASS" : "FAIL");
            }
            // a calm night drive: she nods off in the passenger seat, and the horn wakes her
            if (TestPlan.want("night_drive")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String ndSetup = sp.getServer().computeOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    if (place == null || place.span() <= 0) return "no city";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    lvl.setChunkForced(0, 0, true);
                    com.beckytidus.girlfriendmod.util.ModSettings.cityPolice = false;
                    // an empty road (no traffic to run into)
                    com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic = false;
                    for (var c : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(300), c -> c.isTraffic())) c.discard();
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000");
                    com.beckytidus.girlfriendmod.entity.RideTalk.dozeTicks = 30;
                    var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                    pl.setHealth(pl.getMaxHealth());
                    pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, lvl);
                    car.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    var g = liveGirl(server, pl);
                    if (g == null) return "no her";
                    g.stopRiding();
                    g.setNoAi(false);
                    g.setFollowingQuiet(false);
                    g.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
                    g.startRiding(car, true, true);
                    return g.getVehicle() == car ? "ok" : "notInCar";
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(30);
                int ndDoze0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.entity.RideTalk.dozes);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                int ndW = 0;
                for (; ndW < 80; ndW += 5) {
                    ctx.waitTicks(5);
                    int dz = sp.getServer().computeOnServer(server -> {
                        var npl = server.getPlayerList().getPlayers().get(0);
                        var ng = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(npl);
                        var nv = npl.getVehicle();
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF NIGHT {} car={} kind={} passengers={} herVehicle={} herPos={} owner={}", com.beckytidus.girlfriendmod.entity.RideTalk.lastDebug,
                            nv == null ? "none" : nv.getId(), nv instanceof com.beckytidus.girlfriendmod.entity.CarEntity cc ? cc.kind : -1, nv == null ? "-" : nv.getPassengers().size(),
                            ng == null || ng.getVehicle() == null ? "none" : ng.getVehicle().getId(), ng == null ? "-" : ng.blockPosition(), ng == null ? "-" : ng.isOwnedBy(npl));
                        return com.beckytidus.girlfriendmod.entity.RideTalk.dozes;
                    });
                    if (dz > ndDoze0) break;
                }
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
                ctx.waitTicks(15);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
                String ndAsleep = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                    // something trying to make her blush while she sleeps (a stray blush once showed): she stays asleep-faced
                    if (g != null) g.setExpression(com.beckytidus.girlfriendmod.entity.GirlFriendEntity.FACE_BLUSH, 100);
                    return "dozed=" + (com.beckytidus.girlfriendmod.entity.RideTalk.dozes - ndDoze0) + " asleep=" + (pl.getVehicle() != null && com.beckytidus.girlfriendmod.entity.RideTalk.asleep(pl.getVehicle()))
                        + " face=" + (g == null ? -1 : g.getExpression());
                });
                ctx.runOnClient(mc -> {
                    var v = mc.player.getVehicle();
                    if (v != null) {
                        var side = Vec3.directionFromRotation(0, v.getYRot() - 90);
                        Vec3 cam = v.position().add(side.scale(-2.6)).add(0, 1.5, 0), d = v.position().add(0, 0.9, 0).subtract(cam);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    }
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("night_drive_asleep");
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                int ndWake0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.entity.RideTalk.wakes);
                String ndAwake = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) c.honk();
                    return "woke=" + (com.beckytidus.girlfriendmod.entity.RideTalk.wakes - ndWake0) + " asleep=" + (pl.getVehicle() != null && com.beckytidus.girlfriendmod.entity.RideTalk.asleep(pl.getVehicle()));
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK night_drive {} ticks={} {} {} {}", ndSetup, ndW, ndAsleep, ndAwake,
                    ndSetup.equals("ok") && ndAsleep.startsWith("dozed=1 asleep=true face=3") && ndAwake.equals("woke=1 asleep=false") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    var her = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                    pl.stopRiding();
                    if (her != null) {
                        her.stopRiding();
                        if (her == SceneStage.girl()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    if (v != null) v.discard();
                    com.beckytidus.girlfriendmod.entity.RideTalk.dozeTicks = 2400;
                    com.beckytidus.girlfriendmod.util.ModSettings.cityPolice = true;
                    com.beckytidus.girlfriendmod.util.ModSettings.cityTraffic = true;
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
                    server.overworld().setChunkForced(0, 0, false);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                ctx.waitTicks(20);
            }
            // the city map: the whole city from above, and a click drops a GPS pin with the block's name
            if (TestPlan.want("city_map")) {
                sp.getServer().runOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (place != null && place.span() > 0) {
                        var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
                        pl.teleportTo(server.overworld(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0, 0, true);
                    }
                    com.beckytidus.girlfriendmod.command.Travel.GPS.remove(pl.getUUID());
                });
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> { restore(mc); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.CityMapScreen(null)); });
                ctx.waitTicks(20);
                String cmState = ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.CityMapScreen s ? s.state() : "closed");
                ctx.takeScreenshot("city_map");
                String cmClick = ctx.computeOnClient(mc -> {
                    if (!(mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.CityMapScreen s)) return "closed";
                    double[] c = s.lotCentre("club");
                    if (c == null) return "noclub";
                    int[] at = s.screenPos(c[0], c[1]);
                    return "clicked=" + s.clickAt(at[0] + 0.5, at[1] + 0.5);
                });
                ctx.waitTicks(10);
                String cmPin = ctx.computeOnClient(mc -> "pin=" + com.beckytidus.girlfriendmod.client.car.Gps.active + "/" + com.beckytidus.girlfriendmod.client.car.Gps.label
                    + " closed=" + (mc.gui.screen() == null));
                String cmServer = sp.getServer().computeOnServer(server -> {
                    var s = com.beckytidus.girlfriendmod.command.Travel.GPS.get(server.getPlayerList().getPlayers().get(0).getUUID());
                    return s == null ? "server=none" : "server=" + s.label();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_map {} {} {} {} {}", cmState, cmClick, cmPin, cmServer,
                    cmState.startsWith("city=true lots=") && !cmState.contains("lots=0 ") && cmClick.equals("clicked=true") && cmPin.startsWith("pin=true/Night Heart Club")
                        && cmPin.endsWith("closed=true") && cmServer.contains("Night Heart Club") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend gps clear");
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(SceneShots::restore);
                ctx.waitTicks(10);
            }
            // the districts round the city: the Vegas strip, the museum, the Hollywood hills, New York and the bay bridge
            if (TestPlan.want("city_districts")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int diView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                settle(ctx, 20, 400); // (a new render distance: the game builds its whole view again)
                StringBuilder diRes = new StringBuilder();
                boolean diAll = true;
                // (the original five: the interchange, drift park and downtown have their own tests)
                for (var kind : java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.VEGAS, com.beckytidus.girlfriendmod.city.Districts.MUSEUM, com.beckytidus.girlfriendmod.city.Districts.HILLS,
                    com.beckytidus.girlfriendmod.city.Districts.NEWYORK, com.beckytidus.girlfriendmod.city.Districts.BRIDGE)) {
                    String id = kind.id();
                    String built = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        try { java.nio.file.Files.deleteIfExists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_" + id + ".txt")); } catch (Exception ignored) { }
                        com.beckytidus.girlfriendmod.city.Districts.reload();
                        pl.setHealth(pl.getMaxHealth());
                        server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend " + id);
                        long t0 = System.currentTimeMillis();
                        com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                        // (the first picture checks your game has every block of it: twice a whole view came out empty)
                        FRESH_BUILD = true;
                        var lvl = server.overworld();
                        java.util.function.Function<net.minecraft.core.BlockPos, String> bid = q -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(q).getBlock()).getPath();
                        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, id);
                        if (o == null) return id + ":notsaved";
                        int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                        String c = switch (id) {
                            case "vegas" -> "beacon=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 25, g + 22, z0 + 77)) + " hub=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 142, g + 27, z0 + 82))
                                + " arch=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 181, g + 1, z0 + 77)) + " slots=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 6, g + 1, z0 + 7))
                                + " pyramidSlot=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 16, g + 1, z0 + 68)) + " sign=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 2, g + 6, z0 + 52))
                                + " towers=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 7, g + 20, z0 + 5)) + "," + bid.apply(new net.minecraft.core.BlockPos(x0 + 4 + 34 * 3 + 3, g + 30, z0 + 5))
                                + "," + bid.apply(new net.minecraft.core.BlockPos(x0 + 4 + 34 * 5 + 3, g + 40, z0 + 5));
                            case "museum" -> "dome=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 32, g + 28, z0 + 22)) + " bone=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 30, g + 9, z0 + 14))
                                + " paintings=" + com.beckytidus.girlfriendmod.city.Museum.paintings + " gem=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 7, g + 2, z0 + 12))
                                + " scope=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 50, g + 1, z0 + 30));
                            case "hills" -> "letter=" + bid.apply(com.beckytidus.girlfriendmod.city.Hills.lastLetter) + " beacon=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 78, g, z0 + 88))
                                + " star=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 4, g, z0 + 85)) + " hill=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 100, g + 44, z0 + 4));
                            case "newyork" -> "screens=" + com.beckytidus.girlfriendmod.city.NewYork.screens + " spire=" + bid.apply(com.beckytidus.girlfriendmod.city.NewYork.lastTowerTop)
                                + " torch=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 27, g + 41, z0 + 136)) + " taxis=" + com.beckytidus.girlfriendmod.city.NewYork.taxis;
                            default -> "deck=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 130, g + 22, z0 + 70)) + " cable=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 130, g + 26, z0 + 64))
                                + " water=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 100, g, z0 + 20)) + " sign=" + bid.apply(new net.minecraft.core.BlockPos(x0 + 12, g + 4, z0 + 78));
                        };
                        boolean there = pl.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(com.beckytidus.girlfriendmod.city.Districts.load(server, id))) < 9;
                        return id + ":" + c + " there=" + there + " ms=" + (System.currentTimeMillis() - t0);
                    });
                    boolean ok = switch (id) {
                        case "vegas" -> built.contains("beacon=beacon") && built.contains("hub=iron_block") && built.contains("arch=wedding_arch") && built.contains("slots=slot_machine")
                            && built.contains("pyramidSlot=slot_machine") && !built.contains("sign=air");
                        case "museum" -> built.contains("dome=gold_block") && built.contains("bone=bone_block") && !built.contains("paintings=0") && built.contains("gem=diamond_block")
                            && built.contains("scope=telescope");
                        case "hills" -> built.contains("letter=white_concrete") && built.contains("beacon=beacon") && built.contains("star=gold_block") && built.contains("hill=grass_block");
                        case "newyork" -> !built.contains("screens=0 ") && built.contains("spire=end_rod") && built.contains("torch=shroomlight") && built.contains("taxis=10");
                        default -> built.contains("deck=yellow_concrete") && built.contains("cable=red_concrete") && built.contains("water=water") && built.contains("sign=white_concrete");
                    } && built.contains("there=true");
                    diAll &= ok;
                    diRes.append(built).append(ok ? " ok" : " BAD").append(" | ");
                    // pictures (you stand near each camera so its chunks are drawn): {camera x, y, z, yaw, pitch, you x, you z}, from the corner
                    var o = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, id));
                    if (o != null) {
                        double[][] views = switch (id) {
                            case "vegas" -> new double[][]{{101, 45, 74, 180, 14, 101, 20}, {110, 26, 32, 0, 20, 110, 44}, {-8, 18, 42, -90, 8, 6, 42}};
                            case "museum" -> new double[][]{look(32, 16, 84, 32, 10, 24), {32, 9, 37, 180, 18, 32, 36}};
                            case "hills" -> new double[][]{look(100, 30, 135, 100, 14, 40), {100, 9, 66, 0, -4, 100, 76}};
                            case "newyork" -> new double[][]{{97, 8, 97, 135, -20, 95, 95}, {24, 32, 164, 180, 8, 24, 160}};
                            default -> new double[][]{{130, 34, 140, 180, 16, 130, 136}, {-12, 26, 60, -90, 8, 4, 60}};
                        };
                        for (int vi = 0; vi < views.length; vi++) {
                            double[] v = views[vi];
                            sp.getServer().runOnServer(server -> {
                                // (on the district's own ground: a fall from too high, or into the void, ends the run)
                                var dpl = server.getPlayerList().getPlayers().get(0);
                                if (DIST_FLY[0] == null) DIST_FLY[0] = hover(dpl, true, null);
                                standOnTop(dpl, o.getX() + v[5], o.getZ() + v[6], o.getY() + 1);
                            });
                            ctx.runOnClient(mc -> {
                                mc.gui.setScreen(null);
                                restore(mc);
                                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + v[0], o.getY() + v[1], o.getZ() + v[2]);
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) v[3];
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) v[4];
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                            });
                            ctx.waitTicks(vi == 0 ? 160 : 70);
                            if (FRESH_BUILD) {
                                FRESH_BUILD = false;
                                refreshView(ctx, sp, o.getX() + v[0], o.getZ() + v[2]);
                            }
                            settle(ctx, 5, 200);
                            String dName = "district_" + id + "_" + (vi + 1);
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SHOT {} {} {} camAt={} you={}", dName, ctx.computeOnClient(SceneShots::renderStatus), ctx.computeOnClient(SceneShots::aimHit),
                                ctx.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(net.minecraft.core.BlockPos.containing(com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos)).getBlock()).getPath()),
                                ctx.computeOnClient(mc -> mc.player == null ? "?" : String.format(java.util.Locale.ROOT, "%.0f,%.0f,%.0f cam=%.0f,%.0f,%.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos.x, com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos.y, com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos.z)));
                            checkedShot(ctx, dName);
                            sp.getServer().runOnServer(server -> {
                                if (DIST_FLY[0] != null) hover(server.getPlayerList().getPlayers().get(0), false, DIST_FLY[0]);
                                DIST_FLY[0] = null;
                            });
                            if (vi == 0 && (id.equals("vegas") || id.equals("newyork") || id.equals("hills"))) {
                                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 18000"));
                                ctx.waitTicks(30);
                                ctx.takeScreenshot("district_" + id + "_night");
                                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000"));
                            }
                        }
                        ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                    }
                }
                // the fountains dance while you're near, and she talks about the dinosaur when you walk her past it
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); }); // (no question from her on screen: that would pause the game)
                String diLife = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var vo = com.beckytidus.girlfriendmod.city.Districts.origin(server, "vegas");
                    pl.teleportTo(server.overworld(), vo.getX() + 81.5, vo.getY() + 1, vo.getZ() + 50.5, java.util.Set.of(), 0, 0, true);
                    return "jets0=" + com.beckytidus.girlfriendmod.city.Vegas.jetsShown;
                });
                ctx.waitTicks(40);
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                diLife += sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String r = " jets1=" + com.beckytidus.girlfriendmod.city.Vegas.jetsShown;
                    var mo = com.beckytidus.girlfriendmod.city.Districts.origin(server, "museum");
                    pl.teleportTo(server.overworld(), mo.getX() + 33.5, mo.getY() + 1, mo.getZ() + 18.5, java.util.Set.of(), 0, 0, true);
                    var g = liveGirl(server, pl);
                    if (g != null) {
                        g.setNoAi(false);
                        g.teleportTo(mo.getX() + 34.5, mo.getY() + 1, mo.getZ() + 18.5);
                    }
                    return r;
                });
                for (int w = 0; w < 6; w++) {
                    ctx.waitTicks(10);
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                }
                diLife += sp.getServer().computeOnServer(server -> " talked=" + String.join(",", com.beckytidus.girlfriendmod.city.Museum.TALKED)
                    + " spots=" + com.beckytidus.girlfriendmod.command.Travel.spots(server.getPlayerList().getPlayers().get(0)).stream().filter(s -> s.ready() && java.util.Set.of("vegas", "museum", "hills", "newyork", "bridge").contains(s.command())).count());
                int j0 = Integer.parseInt(diLife.replaceAll(".*jets0=([0-9]+).*", "$1")), j1 = Integer.parseInt(diLife.replaceAll(".*jets1=([0-9]+).*", "$1"));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_districts {} {} {}", diRes, diLife,
                    diAll && j1 > j0 && diLife.contains("dino") && diLife.contains("spots=5") ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(diView));
                // the travel menu with them all in it (three columns now)
                ctx.runOnClient(mc -> { restore(mc); mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.TravelScreen(null)); });
                ctx.waitTicks(20);
                ctx.takeScreenshot("travel_menu_districts");
                ctx.runOnClient(mc -> mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.CityMapScreen(null)));
                ctx.waitTicks(20);
                ctx.takeScreenshot("city_map_districts");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var her = SceneStage.girl();
                    if (her != null) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "city_districts");
            }
            // the highway interchange: three levels of road, ramps between, cars on all of them; and driving up a parking garage
            // driving and flying fast across the city: the chunks around you are always there on your screen (no holes)
            test_city_streaming(ctx, sp);
            if (TestPlan.want("city_roads")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int crView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String crBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "highway");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ(), C = com.beckytidus.girlfriendmod.city.Interchange.C;
                    StringBuilder r = new StringBuilder();
                    r.append("a=").append(bid(lvl, x0 + 60, g + 11, z0 + C + 4)).append(" b=").append(bid(lvl, x0 + C + 4, g + 22, z0 + 100))
                        .append(" street=").append(bid(lvl, x0 + C - 40 + 3, g, z0 + 30)).append(" ramp=").append(bid(lvl, x0 + C - 23, g + 17, z0 + C + 22));
                    int blockedUnderA = 0, blockedBetween = 0;
                    for (int y = g + 1; y <= g + 8; y++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x0 + C - 40 + 2, y, z0 + C + 4)).isAir()) blockedUnderA++;
                    for (int y = g + 12; y <= g + 20; y++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x0 + C + 4, y, z0 + C + 4)).isAir()) blockedBetween++;
                    // nothing standing in highway A's lanes anywhere along it (pillars from the road above, signs)
                    int inLanes = 0;
                    for (int x = x0 + 50; x <= x0 + 210; x++) for (int dz : new int[]{-7, -4, 4, 7}) for (int y = g + 12; y <= g + 13; y++)
                        if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, y, z0 + C + dz)).isAir()) inLanes++;
                    r.append(" underA=").append(blockedUnderA).append(" between=").append(blockedBetween).append(" inLanes=").append(inLanes)
                        .append(" garage=").append(bid(lvl, x0 + 8 + 13, g + 16, z0 + 8 + 2)).append(" sign=").append(bid(lvl, x0 + 106, g + 11 + 8, z0 + C + 1));
                    return r.toString();
                });
                // a car round the south-west turn: along highway A, up the ramp, onto highway B and down off its end
                String crTurn = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    com.beckytidus.girlfriendmod.city.HighwayTraffic.enabled = false;
                    for (var c : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, server.getPlayerList().getPlayers().get(0).getBoundingBox().inflate(400, 80, 400),
                        c -> c.isTraffic() && c.trafficDriver().route != null)) c.discard();
                    var rs = com.beckytidus.girlfriendmod.city.HighwayTraffic.routes(server);
                    StringBuilder r = new StringBuilder();
                    for (int ri : new int[]{2, 4, 5}) {
                        var car = com.beckytidus.girlfriendmod.city.HighwayTraffic.spawnAt(lvl, rs.get(ri), 0, null, java.util.List.of(), 0);
                        if (car == null) {
                            r.append(" r").append(ri).append("=nospawn");
                            continue;
                        }
                        double lo = car.getY(), hi = car.getY();
                        int steps = 0;
                        while (steps < 6000 && com.beckytidus.girlfriendmod.city.Traffic.drive(car, car.trafficDriver())) {
                            steps++;
                            lo = Math.min(lo, car.getY());
                            hi = Math.max(hi, car.getY());
                        }
                        car.discard();
                        r.append(String.format(java.util.Locale.ROOT, " r%d steps=%d rise=%.1f", ri, steps, hi - lo));
                    }
                    com.beckytidus.girlfriendmod.city.HighwayTraffic.enabled = true;
                    // stand under the stack: the cars come
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "highway");
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(lvl, o.getX() + 84.5, o.getY() + 1, o.getZ() + 172.5, java.util.Set.of(), -135, 0, true);
                    return r.toString() + " spawned0=" + com.beckytidus.girlfriendmod.city.HighwayTraffic.spawned;
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(120);
                String crCars0 = sp.getServer().computeOnServer(server -> highwayCars(server));
                ctx.waitTicks(40);
                String crCars1 = sp.getServer().computeOnServer(server -> highwayCars(server) + " spawned1=" + com.beckytidus.girlfriendmod.city.HighwayTraffic.spawned);
                var crO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "highway"));
                if (crO != null) {
                    shot(ctx, sp, crO, new double[]{84, 3, 172, -140, -16, 84, 172}, "highway_stack");
                    shot(ctx, sp, crO, new double[]{70, 30, 190, -135, 25, 75, 185}, "highway_above");
                    shot(ctx, sp, crO, new double[]{130, 26, 60, 0, 6, 120, 60}, "highway_upper_deck");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                // drive up the parking garage: in at the bottom of the first ramp, foot down
                double crY0 = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "highway");
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var foot = com.beckytidus.girlfriendmod.city.ParkingGarage.rampFoot(o.getX() + 8, o.getZ() + 8, o.getY());
                    for (var c : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, new net.minecraft.world.phys.AABB(foot).inflate(3, 2, 8))) c.discard();
                    pl.teleportTo(lvl, foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, java.util.Set.of(), 180, 0, true);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, lvl);
                    car.snapTo(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5, 180, 0);
                    lvl.addFreshEntity(car);
                    pl.startRiding(car);
                    return (double) foot.getY();
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                ctx.waitTicks(20);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                double crTop = crY0;
                StringBuilder crPath = new StringBuilder();
                for (int i = 0; i < 12; i++) {
                    ctx.waitTicks(5);
                    crTop = Math.max(crTop, ctx.computeOnClient(mc -> mc.player.getVehicle() != null ? mc.player.getVehicle().getY() : -999.0));
                    String crAt = ctx.computeOnClient(mc -> {
                        var v = mc.player.getVehicle();
                        var go = crO;
                        return v == null || go == null ? "-" : String.format(java.util.Locale.ROOT, "(%.1f,%.1f,%.1f)", v.getX() - go.getX() - 8, v.getY() - go.getY(), v.getZ() - go.getZ() - 8);
                    });
                    crPath.append(crAt).append(' ');
                }
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(10);
                ctx.takeScreenshot("garage_drive_up");
                double crClimb = crTop - crY0;
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var v = pl.getVehicle();
                    pl.stopRiding();
                    if (v != null) v.discard();
                });
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                int crN0 = Integer.parseInt(crCars0.replaceAll(".*cars=([0-9]+).*", "$1"));
                double crMoved = Double.parseDouble(crCars1.replaceAll(".*moved=([0-9.]+).*", "$1"));
                boolean crOk = crBuilt.matches(".*a=(black|white|yellow)_concrete.*") && crBuilt.matches(".*b=(black|white|yellow)_concrete.*") && crBuilt.contains("street=black_concrete")
                    && crBuilt.contains("ramp=black_concrete") && crBuilt.contains("underA=0") && crBuilt.contains("between=0") && crBuilt.contains("inLanes=0") && !crBuilt.contains("garage=air")
                    && crBuilt.contains("sign=white_concrete")
                    && crTurn.matches(".*r2 steps=[0-9]+ rise=2[1-3]\\..*") && crTurn.matches(".*r4 steps=[0-9]+ rise=2[1-3]\\..*") && crTurn.matches(".*r5 steps=[0-9]+ rise=2[1-3]\\..*")
                    && crN0 > 0 && crMoved > 5 && crClimb > 3.5;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_roads {} | turns:{} | {} | {} | garage climb={} path {} {}", crBuilt, crTurn, crCars0, crCars1, String.format(java.util.Locale.ROOT, "%.1f", crClimb), crPath, crOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(crView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    // (she came along to the district: bring her home too, or she's left behind out there)
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) {
                        if (her.isPassenger()) her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "city_roads");
            }
            // the drift park, and drifting in every car but the van
            if (TestPlan.want("drift_park")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int dpView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String dpBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "driftpark");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    int air = 0, orange = 0;
                    for (int y = g + 1; y <= g + 5; y++) if (lvl.getBlockState(new net.minecraft.core.BlockPos(x0 + 90, y, z0 + 72)).isAir()) air++;
                    for (int x = x0 + 38; x <= x0 + 122; x++) for (int y = g + 16; y <= g + 29; y++) if (bid(lvl, x, y, z0 + 27).equals("orange_concrete")) orange++;
                    return "bridge=" + bid(lvl, x0 + 90, g + 8, z0 + 72) + " under=" + bid(lvl, x0 + 90, g, z0 + 72) + " clear=" + air + " island=" + bid(lvl, x0 + 142, g, z0 + 60)
                        + " light=" + bid(lvl, x0 + 142, g + 17, z0 + 72) + " sign=" + orange + " pad=" + bid(lvl, x0 + 41, g, z0 + 124) + " cone=" + bid(lvl, x0 + 106, g + 1, z0 + 124)
                        + " parked=" + com.beckytidus.girlfriendmod.city.DriftPark.parked;
                });
                var dpO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "driftpark"));
                if (dpO != null) {
                    shot(ctx, sp, dpO, new double[]{90, 25, 40, 0, 30, 90, 40}, "driftpark_above");
                    shot(ctx, sp, dpO, new double[]{90, 3, 92, 180, -10, 90, 92}, "driftpark_bridge");
                    shot(ctx, sp, dpO, new double[]{90, 6, 50, 180, 10, 90, 45}, "driftpark_grandstand");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                // each kind of car: foot down, then the handbrake and full lock
                StringBuilder dpRes = new StringBuilder();
                boolean dpOk = true;
                String[] kinds = {"sports", "car", "muscle", "van"};
                for (int ki = 0; ki < kinds.length; ki++) {
                    String kn = kinds[ki];
                    int px = 7000 + ki * 200;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        int y = SceneStage.Y + 1;
                        pl.teleportTo(lvl, px + 0.5, y, 7000.5, java.util.Set.of(), 180, 0, true);
                        for (int x = px - 40; x <= px + 40; x++) for (int z = 6920; z <= 7010; z++) {
                            for (int yy = y; yy < y + 4; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                            lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                        }
                        pl.setHealth(pl.getMaxHealth());
                        var type = switch (kn) {
                            case "sports" -> com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR;
                            case "muscle" -> com.beckytidus.girlfriendmod.registry.EntityRegistry.MUSCLE_CAR;
                            case "van" -> com.beckytidus.girlfriendmod.registry.EntityRegistry.VAN;
                            default -> com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR;
                        };
                        var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, lvl);
                        car.snapTo(px + 0.5, y, 7000.5, 180, 0);
                        lvl.addFreshEntity(car);
                        pl.startRiding(car);
                    });
                    ctx.runOnClient(mc -> {
                        mc.gui.setScreen(null);
                        restore(mc);
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                        com.beckytidus.girlfriendmod.client.car.DriftScore.current = 0;
                        com.beckytidus.girlfriendmod.client.car.DriftScore.lastBanked = 0;
                    });
                    ctx.waitTicks(20);
                    // (the last car's slide can still bank its score a moment after you got out: start from nothing)
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.car.DriftScore.current = 0;
                        com.beckytidus.girlfriendmod.client.car.DriftScore.lastBanked = 0;
                    });
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    ctx.waitTicks(40);
                    String dpFast = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? String.format(java.util.Locale.ROOT, "%.2f", c.getDeltaMovement().horizontalDistance()) : "0");
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                    float slipMax = 0;
                    for (int i = 0; i < 6; i++) {
                        ctx.waitTicks(4);
                        slipMax = Math.max(slipMax, ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? c.slip : 0f));
                        if (i == 3 && !kn.equals("van")) {
                            ctx.runOnClient(mc -> {
                                var v = mc.player.getVehicle();
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = v.position().add(new Vec3(-6, 3, 4));
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = -125;
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 16;
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                            });
                            ctx.takeScreenshot("drift_" + kn);
                            ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                        }
                    }
                    int dpPts = ctx.computeOnClient(mc -> Math.max(com.beckytidus.girlfriendmod.client.car.DriftScore.current, com.beckytidus.girlfriendmod.client.car.DriftScore.lastBanked));
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    ctx.waitTicks(10);
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var v = pl.getVehicle();
                        // (she hopped in or followed you out here: back to the stage with her)
                        var her = SceneStage.girl();
                        if (her != null && !her.isRemoved()) {
                            if (her.isPassenger()) her.stopRiding();
                            her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                        }
                        pl.stopRiding();
                        if (v != null) v.discard();
                    });
                    boolean dpCarOk = kn.equals("van") ? slipMax < 0.15 && dpPts == 0 : Double.parseDouble(dpFast) > 0.5 && slipMax > 0.2 && dpPts > 0;
                    dpOk &= dpCarOk;
                    dpRes.append(String.format(java.util.Locale.ROOT, "%s speed=%s slip=%.2f pts=%d %s | ", kn, dpFast, slipMax, dpPts, dpCarOk ? "ok" : "BAD"));
                }
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                boolean dpBuiltOk = dpBuilt.contains("bridge=black_concrete") && dpBuilt.matches(".*under=(black|red|white)_concrete.*") && dpBuilt.contains("clear=5")
                    && dpBuilt.contains("island=grass_block") && dpBuilt.contains("light=sea_lantern") && !dpBuilt.matches(".*sign=[0-2]?[0-9] .*") && dpBuilt.contains("pad=white_concrete")
                    && dpBuilt.contains("cone=orange_terracotta") && dpBuilt.contains("parked=6");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK drift_park {} | {} {}", dpBuilt, dpRes, dpOk && dpBuiltOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(dpView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    // (she came along to the district: bring her home too, or she's left behind out there)
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) {
                        if (her.isPassenger()) her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "drift_park");
            }
            // downtown: the civic buildings
            if (TestPlan.want("downtown")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int dtView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String dtBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "downtown");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    int b0 = 12, b1 = 90, b2 = 168;
                    long police = lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, new net.minecraft.world.phys.AABB(x0 + b0, g, z0 + b0, x0 + b0 + 66, g + 4, z0 + b0 + 66), c -> c.isPolice()).size();
                    return "police=" + bid(lvl, x0 + b0 + 4, g + 1, z0 + b0 + 4) + " cops=" + police + " helipad=" + bid(lvl, x0 + b1 + 32 + 9, g + 28, z0 + b0 + 20)
                        + " pool=" + bid(lvl, x0 + b2 + 30, g + 56, z0 + b1 + 20) + " pitch=" + bid(lvl, x0 + b1 + 38, g, z0 + b1 + 36) + " fountain=" + bid(lvl, x0 + b0 + 34, g + 1, z0 + b1 + 32)
                        + " bell=" + bid(lvl, x0 + b2 + 15, g + 27, z0 + b2 + 58) + " books=" + bid(lvl, x0 + b2 + 36, g + 1, z0 + b2 + 41) + " vault=" + bid(lvl, x0 + b1 + 28, g + 1, z0 + b2 + 37)
                        + " rail=" + bid(lvl, x0 + b0 + 10, g + 1, z0 + b2 + 25) + " tower=" + bid(lvl, x0 + b2 + 51, g + 24, z0 + b0 + 8) + " garage=" + bid(lvl, x0 + b1 + 17, g + 12, z0 + b2 + 4)
                        + " board=" + bid(lvl, x0 + b2 + 5, g + 2, z0 + b2 + 3) + " parked=" + com.beckytidus.girlfriendmod.city.Downtown.parked + " furnished=" + com.beckytidus.girlfriendmod.city.Downtown.furnished;
                });
                var dtO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown"));
                if (dtO != null) {
                    shot(ctx, sp, dtO, new double[]{123, 40, 236, 180, 35, 123, 238}, "downtown_above");
                    shot(ctx, sp, dtO, new double[]{84, 3, 60, 135, -10, 84, 60}, "downtown_police");
                    shot(ctx, sp, dtO, new double[]{122, 3, 72, 180, -30, 122, 72}, "downtown_hospital");
                    // the camera looks at the pool wherever it really is (found by its water up on the roof)
                    Vec3 pool = sp.getServer().computeOnServer(server -> findLocal(server.overworld(), dtO, 140, 40, 245, 245, 40, 75, net.minecraft.world.level.block.Blocks.WATER));
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hotel_pool_found at={} {}", pool, pool != null ? "PASS" : "FAIL");
                    if (pool != null) shot(ctx, sp, dtO, look(pool.x, pool.y + 14, pool.z + 30, pool.x, pool.y, pool.z), "downtown_hotel_pool");
                    shot(ctx, sp, dtO, new double[]{123, 25, 160, 180, 35, 123, 160}, "downtown_stadium");
                    shot(ctx, sp, dtO, new double[]{183, 5, 244, 180, -35, 183, 240}, "downtown_church");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                boolean dtOk = dtBuilt.contains("police=white_concrete") && dtBuilt.contains("cops=5") && dtBuilt.contains("helipad=yellow_concrete") && dtBuilt.contains("pool=water")
                    && dtBuilt.matches(".*pitch=(green|lime|white)_concrete.*") && dtBuilt.contains("fountain=water") && dtBuilt.contains("bell=bell") && dtBuilt.contains("books=bookshelf")
                    && dtBuilt.contains("vault=gold_block") && dtBuilt.contains("rail=rail") && dtBuilt.contains("tower=bell") && !dtBuilt.contains("garage=air") && dtBuilt.contains("board=black_concrete")
                    && !dtBuilt.matches(".*parked=[0-9] .*") && !dtBuilt.contains("furnished=0");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK downtown {} {}", dtBuilt, dtOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(dtView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    // (she came along to the district: bring her home too, or she's left behind out there)
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) {
                        if (her.isPassenger()) her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "downtown");
            }
            // planes: one crosses over you (it keeps flying out where nothing ticks), airliners land with their wheels down and take off
            if (TestPlan.want("sky_planes")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String spFly = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.util.ModSettings.planes = true;
                    var plane = com.beckytidus.girlfriendmod.city.AirTraffic.flyover(pl, com.beckytidus.girlfriendmod.entity.SkyPlaneEntity.PROP);
                    SKY = plane;
                    return plane == null ? "none" : String.format(java.util.Locale.ROOT, "start=%.0f", Math.hypot(plane.getX() - pl.getX(), plane.getZ() - pl.getZ()));
                });
                ctx.waitTicks(60);
                spFly += sp.getServer().computeOnServer(server -> SKY == null ? "" : String.format(java.util.Locale.ROOT, " flown=%.1f live=%d", SKY.flown, com.beckytidus.girlfriendmod.city.AirTraffic.live()));
                // each model up close (hanging still in the air next to you), then the banner plane right overhead
                for (int mk = 0; mk < 3; mk++) {
                    int kindM = mk;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        if (SKY != null) SKY.discard();
                        var plane = new com.beckytidus.girlfriendmod.entity.SkyPlaneEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SKY_PLANE, server.overworld());
                        plane.setKind(kindM, kindM + 1);
                        plane.setGear(kindM == 0);
                        Vec3 a = pl.position().add(0, 2, 3), b2 = pl.position().add(30, 2, 3);
                        plane.route(java.util.List.of(a, b2), java.util.List.of(0.001, 0.001));
                        server.overworld().addFreshEntity(plane);
                        SKY = plane;
                    });
                    ctx.waitTicks(30);
                    ctx.runOnClient(mc -> {
                        mc.gui.setScreen(null);
                        restore(mc);
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                        Vec3 at = mc.player.position().add(0, 3, 3), cam = mc.player.position().add(-12, 7, -12), d = at.subtract(cam);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(4);
                    ctx.takeScreenshot("plane_model_" + new String[]{"airliner", "prop", "banner"}[mk]);
                }
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (SKY != null) SKY.discard();
                    var plane = com.beckytidus.girlfriendmod.city.AirTraffic.flyover(pl, com.beckytidus.girlfriendmod.entity.SkyPlaneEntity.BANNER);
                    if (plane != null) plane.flySteps(560);
                    SKY = plane;
                });
                ctx.waitTicks(10);
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    restore(mc);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    var p = mc.player;
                    net.minecraft.world.entity.Entity seen = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof com.beckytidus.girlfriendmod.entity.SkyPlaneEntity) seen = e;
                    Vec3 at = seen != null ? seen.position() : p.position().add(0, 40, 0);
                    Vec3 cam = p.position().add(0, 1.6, 0), d = at.subtract(cam);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                });
                ctx.waitTicks(4);
                ctx.takeScreenshot("plane_banner_overhead");
                boolean spSeen = ctx.computeOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof com.beckytidus.girlfriendmod.entity.SkyPlaneEntity) return true;
                    return false;
                });
                // a landing and a take-off on a runway laid out here
                String spAir = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    if (SKY != null) SKY.discard();
                    Vec3 rw = new Vec3(pl.getX() - 100, pl.getY() - 1, pl.getZ() + 30);
                    double wheels = rw.y + 1 + 1.55;
                    var land = com.beckytidus.girlfriendmod.city.AirTraffic.landing(lvl, rw);
                    if (land == null) return "noland";
                    land.flySteps(1200);
                    String r = String.format(java.util.Locale.ROOT, "land lowest=%.2f wheels=%.2f gear=%s x=%.0f", land.lowest, wheels, land.gearDown(), land.getX() - rw.x);
                    boolean landOk = Math.abs(land.lowest - wheels) < 0.05 && land.gearDown() && land.getX() - rw.x > 45;
                    SKY = land;
                    // (for its picture: rolled up next to you, wheels on the ground)
                    Vec3 here = new Vec3(pl.getX() + 2, land.getY(), pl.getZ() + 16);
                    land.route(java.util.List.of(here, here.add(30, 0, 0)), java.util.List.of(0.001, 0.001));
                    var off = com.beckytidus.girlfriendmod.city.AirTraffic.takeoff(lvl, rw);
                    if (off == null) return r + " notakeoff";
                    off.flySteps(700);
                    boolean offOk = !off.gearDown() && off.getY() > wheels + 14;
                    r += String.format(java.util.Locale.ROOT, " | takeoff y=%.0f gear=%s", off.getY() - wheels, off.gearDown());
                    off.discard();
                    return r + " landOk=" + landOk + " offOk=" + offOk;
                });
                ctx.waitTicks(60);
                String landedSeen = ctx.computeOnClient(mc -> {
                    net.minecraft.world.entity.Entity seen = null;
                    for (var e : mc.level.entitiesForRendering())
                        if (e instanceof com.beckytidus.girlfriendmod.entity.SkyPlaneEntity && (seen == null || e.distanceToSqr(mc.player) < seen.distanceToSqr(mc.player))) seen = e;
                    if (seen == null) return "none";
                    Vec3 cam = seen.position().add(-18, 5, 22), d = seen.position().subtract(cam);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    return String.format(java.util.Locale.ROOT, "%.0f blocks from you, %.1f above your feet", Math.sqrt(seen.distanceToSqr(mc.player)), seen.getY() - mc.player.getY());
                });
                // the landed plane rolled up next to you: you can see it, and the picture shows it
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK plane_landed_seen {} {}", landedSeen, !landedSeen.equals("none") ? "PASS" : "FAIL");
                ctx.waitTicks(4);
                if (!landedSeen.equals("none")) {
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SHOT plane_landed allDrawn=true {}", ctx.computeOnClient(SceneShots::aimHit));
                    ctx.takeScreenshot("plane_landed");
                }
                // switched off in settings: they all go
                String spOff = sp.getServer().computeOnServer(server -> {
                    com.beckytidus.girlfriendmod.util.ModSettings.planes = false;
                    return "";
                });
                ctx.waitTicks(3);
                spOff = sp.getServer().computeOnServer(server -> {
                    int left = com.beckytidus.girlfriendmod.city.AirTraffic.live();
                    com.beckytidus.girlfriendmod.util.ModSettings.planes = true;
                    return "afterOff=" + left;
                });
                ctx.runOnClient(mc -> restore(mc));
                boolean spOk = spFly.matches("start=[0-9]+ flown=(2[5-9]|3[0-9])\\..*") && spSeen && spAir.contains("landOk=true") && spAir.contains("offOk=true") && spOff.equals("afterOff=0");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK sky_planes {} seen={} | {} | {} {}", spFly, spSeen, spAir, spOff, spOk ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "sky_planes");
            }
            // the theme park: the coaster track all the way round, then a ride on it
            if (TestPlan.want("theme_park")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int tpView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String tpBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "themepark");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    var t = com.beckytidus.girlfriendmod.city.ThemePark.track();
                    int railsOk = 0, poweredOn = 0, top = 0;
                    for (var c : t) {
                        var st = lvl.getBlockState(new net.minecraft.core.BlockPos(x0 + c.x(), g + c.y(), z0 + c.z()));
                        if (st.getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock) railsOk++;
                        if (c.powered() && st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                            && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)) poweredOn++;
                        top = Math.max(top, c.y());
                    }
                    long powered = t.stream().filter(c -> c.powered()).count();
                    var corner = lvl.getBlockState(new net.minecraft.core.BlockPos(x0 + 113, g + 3, z0 + 70));
                    String cs = corner.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.RAIL_SHAPE)
                        ? corner.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.RAIL_SHAPE).getSerializedName() : bid(lvl, x0 + 113, g + 3, z0 + 70);
                    return "rails=" + railsOk + "/" + t.size() + " powered=" + poweredOn + "/" + powered + " top=" + top + " corner=" + cs
                        + " carousel=" + bid(lvl, x0 + 55, g + 12, z0 + 125) + " tower=" + bid(lvl, x0 + 182, g + 46, z0 + 70) + " pool=" + bid(lvl, x0 + 150, g, z0 + 82)
                        + " haunted=" + bid(lvl, x0 + 135, g + 1, z0 + 15) + " ice=" + bid(lvl, x0 + 130, g, z0 + 130) + " booth=" + bid(lvl, x0 + 9, g, z0 + 108)
                        + " gate=" + bid(lvl, x0 + 91, g + 17, z0 + 157) + " carts=" + com.beckytidus.girlfriendmod.city.ThemePark.carts;
                });
                var tpO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "themepark"));
                if (tpO != null) {
                    shot(ctx, sp, tpO, look(100, 6, 190, 100, 12, 159), "themepark_gate"); // (from outside, looking at the gate)
                    // (the finished build told your game to draw its chunks again)
                    int redraws = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.RenderReady.redraws);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK build_redraw redraws={} {}", redraws, redraws > 0 ? "PASS" : "FAIL");
                    shot(ctx, sp, tpO, new double[]{40, 8, 92, 0, 8, 50, 100}, "themepark_carousel");
                    shot(ctx, sp, tpO, new double[]{70, 6, 84, -150, -18, 70, 82}, "themepark_coaster");
                    shot(ctx, sp, tpO, new double[]{140, 6, 60, -60, -12, 140, 60}, "themepark_slide_tower");
                    shot(ctx, sp, tpO, new double[]{148, 6, 48, 180, 0, 148, 48}, "themepark_haunted");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                // a ride: into a cart at the station and off it goes (the cart first, so your game knows it before you get in)
                sp.getServer().runOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "themepark");
                    var lvl = server.overworld();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(o).inflate(260), e2 -> e2.getType() == net.minecraft.world.entity.EntityTypes.MINECART)) e.discard();
                    pl.teleportTo(lvl, o.getX() + 34.5, o.getY() + 1.1, o.getZ() + 72.5, java.util.Set.of(), -90, 0, true);
                    var cart = net.minecraft.world.entity.EntityTypes.MINECART.create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    cart.snapTo(o.getX() + 34.5, o.getY() + 1.1, o.getZ() + 70.5, -90, 0);
                    lvl.addFreshEntity(cart);
                    TP_CART = cart;
                });
                ctx.waitTicks(60);
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.startRiding(TP_CART);
                    TP_CART.setDeltaMovement(0.4, 0, 0);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                double tpTop = -999, tpRun = 0;
                Vec3 tpLast = null;
                boolean tpRode = true;
                for (int i = 0; i < 40; i++) {
                    ctx.waitTicks(20);
                    String at = sp.getServer().computeOnServer(server -> {
                        var c = TP_CART;
                        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "themepark");
                        if (c == null || c.isRemoved()) return "gone";
                        boolean onRail = c.level().getBlockState(c.blockPosition()).getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock
                            || c.level().getBlockState(c.blockPosition().below()).getBlock() instanceof net.minecraft.world.level.block.BaseRailBlock;
                        boolean riding = !c.getPassengers().isEmpty();
                        return String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f %s %s", c.getX(), c.getY() - o.getY(), c.getZ(), onRail, riding);
                    });
                    if (at.equals("gone")) { tpRode = false; break; }
                    String[] f = at.split(" ");
                    Vec3 here = new Vec3(Double.parseDouble(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2]));
                    if (tpLast != null) tpRun += Math.hypot(here.x - tpLast.x, here.z - tpLast.z);
                    tpLast = here;
                    tpTop = Math.max(tpTop, here.y);
                    if (!f[3].equals("true") || !f[4].equals("true")) tpRode = false;
                    if (i == 5) ctx.takeScreenshot("themepark_ride_lift");
                    if (i == 9) ctx.takeScreenshot("themepark_ride_drop");
                }
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                    if (TP_CART != null) TP_CART.discard();
                });
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                boolean tpOk = tpBuilt.contains("rails=246/246") && tpBuilt.matches(".*powered=([0-9]+)/\\1 .*") && tpBuilt.contains("top=21") && tpBuilt.contains("corner=north_west")
                    && tpBuilt.contains("carousel=gold_block") && tpBuilt.contains("tower=beacon") && tpBuilt.contains("pool=water") && tpBuilt.contains("haunted=deepslate_bricks")
                    && tpBuilt.contains("ice=packed_ice") && tpBuilt.contains("booth=oak_planks") && tpBuilt.contains("gate=gold_block") && tpBuilt.contains("carts=2")
                    && tpRode && tpTop > 19 && tpRun > 150;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK theme_park {} | ride top={} run={} stayedOn={} {}", tpBuilt, String.format(java.util.Locale.ROOT, "%.1f", tpTop),
                    String.format(java.util.Locale.ROOT, "%.0f", tpRun), tpRode, tpOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(tpView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    // (she came along to the district: bring her home too, or she's left behind out there)
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) {
                        if (her.isPassenger()) her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "theme_park");
            }
            // the suburbs: the houses, the park, the market and the gas station
            // Neon City: huge, towers wrapped in video screens, the mega tower in the middle, glowing streets and the skyrail
            if (TestPlan.want("neon_city")) {
                long t0 = System.currentTimeMillis();
                var nO = sp.getServer().computeOnServer(server -> buildDistrict(server, "neon"));
                long secs = (System.currentTimeMillis() - t0) / 1000;
                String nBuilt = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "neon");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    int mx0 = x0 + 256 + 24, mz0 = z0 + 256 + 24, mx1 = mx0 + com.beckytidus.girlfriendmod.city.NeonCity.MEGA - 1;
                    return "screens=" + com.beckytidus.girlfriendmod.city.NeonCity.screens + " towers=" + com.beckytidus.girlfriendmod.city.NeonCity.towers
                        + " megaBands=" + com.beckytidus.girlfriendmod.city.NeonCity.megaBands + " megaHeight=" + (com.beckytidus.girlfriendmod.city.NeonCity.megaTop == null ? 0 : com.beckytidus.girlfriendmod.city.NeonCity.megaTop.getY() - g)
                        + " spire=" + bid(lvl, com.beckytidus.girlfriendmod.city.NeonCity.megaTop.getX(), com.beckytidus.girlfriendmod.city.NeonCity.megaTop.getY(), com.beckytidus.girlfriendmod.city.NeonCity.megaTop.getZ())
                        + " wrapEast=" + bid(lvl, mx1 + 1, g + 17, mz0 + 3) + " wrapSouth=" + bid(lvl, mx0 + 3, g + 17, mz0 + com.beckytidus.girlfriendmod.city.NeonCity.MEGA) + " corner=" + bid(lvl, mx1 + 1, g + 20, mz0 - 1)
                        + " kerb=" + bid(lvl, x0 + 40, g, z0) + " rail=" + bid(lvl, x0 + 200, g + 30, z0 + 128) + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                if (nO != null) {
                    // (from inside how far your game draws: the mega tower 160 away, the towers round it)
                    shot(ctx, sp, nO, look(430, 60, 420, 308, 170, 308), "neon_city_skyline");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000"));
                    shot(ctx, sp, nO, look(430, 60, 420, 308, 170, 308), "neon_city_skyline_night");
                    // down the street at night (you stand well back, so nothing of yours is in front of the lens)
                    double[] street = look(368, 6, 470, 368, 40, 200);
                    double[] down = look(368, 6, 470, 392, 2, 330); // (a little towards the towers on the right, and down the street, not at the sky)
                    street[3] = down[3];
                    street[4] = down[4];
                    street[5] = 368;
                    street[6] = 520;
                    shot(ctx, sp, nO, street, "neon_city_street_night");
                    shot(ctx, sp, nO, look(430, 40, 430, 308, 150, 308), "neon_city_mega_night");
                    shot(ctx, sp, nO, look(368, 10, 352, 336, 30, 312), "neon_city_wrap_night");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                }
                int screensN = Integer.parseInt(nBuilt.replaceAll(".*screens=(\\d+).*", "$1").replaceAll("\\D", "0"));
                boolean nOk = nO != null && screensN >= 600 && !nBuilt.contains("towers=0 ") && Integer.parseInt(nBuilt.replaceAll(".*towers=(\\d+).*", "$1")) >= 90
                    && Integer.parseInt(nBuilt.replaceAll(".*megaBands=(\\d+).*", "$1")) >= 12 && Integer.parseInt(nBuilt.replaceAll(".*megaHeight=(\\d+).*", "$1")) >= 300
                    && nBuilt.contains("spire=polished_blackstone") && nBuilt.contains("wrapEast=video_wall") && nBuilt.contains("wrapSouth=video_wall")
                    && nBuilt.contains("kerb=pearlescent_froglight") && nBuilt.contains("rail=polished_blackstone") && nBuilt.contains("unknown=[]");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK neon_city {} built in {}s {}", nBuilt, secs, nOk ? "PASS" : "FAIL");
            }
            // Coral Bay: the lagoon (water, a pier out over it, eight overwater bungalows with glass floors), the beach with its
            // umbrellas, pastel shops, the lighthouse and the Ferris wheel; pictures by day and night
            // the fitness club: treadmills, weights, the yoga studio, the changing room, the smoothie bar, the name over the
            // door; then a workout date there: she changes into her gym set, squats, a plank, a stretch, a smoothie, and
            // changes back at the end
            // the countryside towns: Brookfield (houses, the square, the grand library inside and out), Riverton (the
            // river, its bridges, the towers, the glass library), Crestview Estates (the terraces and six mansions),
            // Pine Hollow (the lake, cabins and docks, the pines), Golden Plains (the fields, farmsteads, the windmill,
            // animals and tractors), Sandy Point (sand, dunes, wet sand, water getting deeper, umbrellas, lifeguard
            // towers, buoys); every block name real; pictures of each
            if (TestPlan.want("new_places")) {
                StringBuilder npOut = new StringBuilder();
                boolean npOk = true;
                com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
                // Brookfield
                var bO = sp.getServer().computeOnServer(server -> buildDistrict(server, "brookfield"));
                String bRes = bO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = bO.getX(), g = bO.getY(), z0 = bO.getZ();
                    int dome = 0;
                    for (int y = g + 14; y < g + 40; y++) if (bid(lvl, x0 + 205, y, z0 + 70).equals("oxidized_cut_copper")) dome++; // (beside the gold spire on top)
                    return "shelves=" + com.beckytidus.girlfriendmod.city.Towns.shelves + " tables=" + com.beckytidus.girlfriendmod.city.Towns.tables + " lecterns=" + com.beckytidus.girlfriendmod.city.Towns.lecterns
                        + " houses=" + com.beckytidus.girlfriendmod.city.Towns.houses + " shops=" + com.beckytidus.girlfriendmod.city.Towns.shops + " dome=" + (dome > 0) + " fountain=" + bid(lvl, x0 + 203, g + 1, z0 + 160)
                        + " street=" + bid(lvl, x0 + 200, g, z0 + 112) + " libraryDoor=" + bid(lvl, x0 + 200, g + 2, z0 + 99);
                });
                boolean bOk = bRes.matches(".*shelves=([3-9]\\d\\d|\\d{4,}) .*") && bRes.contains("lecterns=4") && bRes.contains("houses=32") && bRes.contains("shops=4") && bRes.contains("dome=true")
                    && bRes.contains("fountain=water") && bRes.contains("libraryDoor=air") && !bRes.contains("street=grass_block") && Integer.parseInt(bRes.replaceAll(".*tables=(\\d+).*", "$1")) >= 8;
                npOut.append("brookfield[").append(bRes).append(bOk ? "]" : " FAIL]").append(' ');
                npOk &= bOk;
                if (bO != null) {
                    shot(ctx, sp, bO, look(300, 50, 260, 200, 0, 160), "brookfield_town");
                    shot(ctx, sp, bO, look(200, 12, 150, 200, 12, 70), "brookfield_library");
                    shot(ctx, sp, bO, look(200, 4.5, 90, 200, 4, 50), "brookfield_reading_room");
                    shot(ctx, sp, bO, look(120, 25, 230, 200, 18, 240), "brookfield_town_hall");
                }
                // Riverton
                var rO = sp.getServer().computeOnServer(server -> buildDistrict(server, "riverton"));
                String rRes = rO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = rO.getX(), g = rO.getY(), z0 = rO.getZ();
                    return "river=" + bid(lvl, x0 + 100, g - 1, z0 + 180) + " bridge=" + bid(lvl, x0 + 160, g, z0 + 180) + " overBridge=" + bid(lvl, x0 + 160, g + 1, z0 + 170)
                        + " shelves=" + com.beckytidus.girlfriendmod.city.Towns.shelves + " towers=" + com.beckytidus.girlfriendmod.city.Towns.towers + " bridges=" + com.beckytidus.girlfriendmod.city.Towns.bridges
                        + " lecterns=" + com.beckytidus.girlfriendmod.city.Towns.lecterns + " shops=" + com.beckytidus.girlfriendmod.city.Towns.shops;
                });
                boolean rOk = rRes.contains("river=water") && !rRes.contains("bridge=water") && !rRes.contains("bridge=air") && rRes.contains("overBridge=air") && rRes.contains("bridges=4")
                    && Integer.parseInt(rRes.replaceAll(".*shelves=(\\d+).*", "$1")) >= 300 && Integer.parseInt(rRes.replaceAll(".*towers=(\\d+).*", "$1")) >= 14 && rRes.contains("lecterns=2");
                npOut.append("riverton[").append(rRes).append(rOk ? "]" : " FAIL]").append(' ');
                npOk &= rOk;
                if (rO != null) {
                    shot(ctx, sp, rO, look(30, 30, 180, 190, 0, 180), "riverton_river");
                    shot(ctx, sp, rO, look(221, 10, 236, 221, 8, 290), "riverton_library");
                    shot(ctx, sp, rO, look(198, 3.5, 300, 250, 6, 285), "riverton_library_inside");
                }
                // Crestview Estates
                var eO = sp.getServer().computeOnServer(server -> buildDistrict(server, "estates"));
                String eRes = eO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = eO.getX(), g = eO.getY(), z0 = eO.getZ();
                    return "mansions=" + com.beckytidus.girlfriendmod.city.Estates.mansions + " pools=" + com.beckytidus.girlfriendmod.city.Estates.pools + " cars=" + com.beckytidus.girlfriendmod.city.Estates.cars
                        + " top=" + bid(lvl, x0 + 5, g + 16, z0 + 50) + " middle=" + bid(lvl, x0 + 5, g + 8, z0 + 150) + " wall=" + bid(lvl, x0 + 5, g + 4, z0 + 199)
                        + " drive=" + bid(lvl, x0 + 210, g + 16, z0 + 50) + " gate=" + bid(lvl, x0 + 198, g + 3, z0 + 294);
                });
                boolean eOk = eRes.contains("mansions=6") && Integer.parseInt(eRes.replaceAll(".*pools=(\\d+).*", "$1")) >= 3 && eRes.contains("cars=6") && eRes.contains("top=grass_block")
                    && eRes.contains("middle=grass_block") && eRes.contains("stone_bricks") && (eRes.contains("drive=smooth_stone") || eRes.contains("drive=gray_concrete"));
                npOut.append("estates[").append(eRes).append(eOk ? "]" : " FAIL]").append(' ');
                npOk &= eOk;
                if (eO != null) {
                    shot(ctx, sp, eO, look(210, 46, 262, 210, 10, 140), "estates_hill"); // (from inside its land: from the very edge half the picture was the void past it)
                    shot(ctx, sp, eO, look(140, 45, 120, 70, 18, 40), "estates_glass_villa");
                    shot(ctx, sp, eO, look(330, 32, 115, 290, 20, 30), "estates_chateau");
                }
                // Pine Hollow
                var pO = sp.getServer().computeOnServer(server -> buildDistrict(server, "pinehollow"));
                String pRes = pO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = pO.getX(), g = pO.getY(), z0 = pO.getZ();
                    return "cabins=" + com.beckytidus.girlfriendmod.city.PineHollow.cabins + " docks=" + com.beckytidus.girlfriendmod.city.PineHollow.docks + " pines=" + com.beckytidus.girlfriendmod.city.PineHollow.pines
                        + " canoes=" + com.beckytidus.girlfriendmod.city.PineHollow.canoes + " lake=" + bid(lvl, x0 + 160, g - 1, z0 + 130) + " shore=" + bid(lvl, x0 + 160 + 84 + 3, g, z0 + 130);
                });
                boolean pOk = pRes.contains("cabins=9") && pRes.contains("docks=9") && Integer.parseInt(pRes.replaceAll(".*pines=(\\d+).*", "$1")) >= 300 && pRes.contains("lake=water")
                    && Integer.parseInt(pRes.replaceAll(".*canoes=(\\d+).*", "$1")) >= 3;
                npOut.append("pinehollow[").append(pRes).append(pOk ? "]" : " FAIL]").append(' ');
                npOk &= pOk;
                if (pO != null) {
                    shot(ctx, sp, pO, look(160, 35, 215, 160, 0, 120), "pinehollow_lake");
                    shot(ctx, sp, pO, look(160, 12, 266, 160, 5, 236), "pinehollow_trading_post");
                    shot(ctx, sp, pO, look(70, 8, 85, 110, 3, 110), "pinehollow_cabins");
                }
                // Golden Plains
                var gO = sp.getServer().computeOnServer(server -> buildDistrict(server, "plains"));
                String gRes = gO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = gO.getX(), g = gO.getY(), z0 = gO.getZ();
                    return "crops=" + com.beckytidus.girlfriendmod.city.GoldenPlains.crops + " farmsteads=" + com.beckytidus.girlfriendmod.city.GoldenPlains.farmsteads + " animals=" + com.beckytidus.girlfriendmod.city.GoldenPlains.animals
                        + " tractors=" + com.beckytidus.girlfriendmod.city.GoldenPlains.tractors + " trees=" + com.beckytidus.girlfriendmod.city.GoldenPlains.trees + " road=" + bid(lvl, x0 + 160, g, z0 + 300)
                        + " wheat=" + bid(lvl, x0 + 200, g + 1, z0 + 180);
                });
                boolean gOk = Integer.parseInt(gRes.replaceAll(".*crops=(\\d+).*", "$1")) >= 100000 && gRes.contains("farmsteads=3") && Integer.parseInt(gRes.replaceAll(".*animals=(\\d+).*", "$1")) >= 20
                    && gRes.contains("tractors=4") && Integer.parseInt(gRes.replaceAll(".*trees=(\\d+).*", "$1")) >= 100 && gRes.contains("road=dirt_path");
                npOut.append("plains[").append(gRes).append(gOk ? "]" : " FAIL]").append(' ');
                npOk &= gOk;
                if (gO != null) {
                    shot(ctx, sp, gO, look(320, 28, 400, 320, 0, 320), "plains_fields");
                    shot(ctx, sp, gO, look(400, 18, 96, 400, 16, 28), "plains_windmill");
                    shot(ctx, sp, gO, look(110, 20, 110, 60, 6, 30), "plains_farmstead");
                }
                // Sandy Point
                var sO = sp.getServer().computeOnServer(server -> buildDistrict(server, "sandypoint"));
                String sRes = sO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = sO.getX(), g = sO.getY(), z0 = sO.getZ();
                    int s180 = com.beckytidus.girlfriendmod.city.SandyPoint.shore(180);
                    return "umbrellas=" + com.beckytidus.girlfriendmod.city.SandyPoint.umbrellas + " lifeguards=" + com.beckytidus.girlfriendmod.city.SandyPoint.lifeguards
                        + " buoys=" + com.beckytidus.girlfriendmod.city.SandyPoint.buoys + " shells=" + com.beckytidus.girlfriendmod.city.SandyPoint.shells
                        + " dry=" + bid(lvl, x0 + 180, g, z0 + s180 - 20) + " wet=" + bid(lvl, x0 + 180, g, z0 + s180 - 2) + " edge=" + bid(lvl, x0 + 180, g, z0 + s180 + 2)
                        + " shallowBed=" + bid(lvl, x0 + 180, g - 1, z0 + s180 + 2) + " deep=" + bid(lvl, x0 + 180, g - 2, z0 + s180 + 40) + " deepBed=" + bid(lvl, x0 + 180, g - 3, z0 + s180 + 40)
                        + " rocks=" + bid(lvl, x0 + 180, g, z0 + 255);
                });
                boolean sOk = Integer.parseInt(sRes.replaceAll(".*umbrellas=(\\d+).*", "$1")) >= 18 && sRes.contains("lifeguards=2") && Integer.parseInt(sRes.replaceAll(".*buoys=(\\d+).*", "$1")) >= 30
                    && sRes.contains("dry=sand") && sRes.contains("wet=sandstone") && sRes.contains("edge=water") && sRes.contains("shallowBed=sand")
                    && (sRes.contains("deep=water") || sRes.contains("deep=seagrass") || sRes.contains("deep=tall_seagrass")) && !sRes.contains("deepBed=water") && !sRes.contains("rocks=air")
                    && Integer.parseInt(sRes.replaceAll(".*shells=(\\d+).*", "$1")) >= 10;
                npOut.append("sandypoint[").append(sRes).append(sOk ? "]" : " FAIL]").append(' ');
                npOk &= sOk;
                if (sO != null) {
                    shot(ctx, sp, sO, look(180, 16, 245, 180, 2, 110), "sandypoint_from_the_water");
                    shot(ctx, sp, sO, look(40, 5, 128, 200, 1, 160), "sandypoint_shoreline");
                    shot(ctx, sp, sO, look(180, 30, 10, 180, 0, 150), "sandypoint_boardwalk_view");
                }
                String unk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
                npOk &= unk.equals("[]");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK new_places {}unknown={} {}", npOut, unk, npOk ? "PASS" : "FAIL");
            }
            // the countryside: the land for a patch far out (a road through it, a little building already there), built
            // the way the world map builds it: hills, trees, the flat margin by the road, the building left alone and the
            // ground round it untouched; and a chunk you walk into later is left exactly as it is (nothing's drawn while
            // you play)
            if (TestPlan.want("countryside")) {
                final int lx0 = 30000, lz0 = 30000;
                String land = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    lvl.getChunk(lx0 >> 4, lz0 >> 4);
                    int g = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx0, lz0) - 1;
                    // something built already (a stone pillar), before the land's switched on
                    lvl.getChunk((lx0 + 128) >> 4, (lz0 + 160) >> 4);
                    for (int y = g + 1; y <= g + 5; y++) lvl.setBlock(new net.minecraft.core.BlockPos(lx0 + 128, y, lz0 + 160), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    List<com.beckytidus.girlfriendmod.city.Countryside.Feature> fs = new ArrayList<>();
                    fs.add(new com.beckytidus.girlfriendmod.city.Countryside.Feature(false, -3000, -3000, 3000, 3000, 0)); // (the stage)
                    fs.add(new com.beckytidus.girlfriendmod.city.Countryside.Feature(true, lx0 - 1000, lz0 + 40, lx0 + 1000, lz0 + 40, 12));
                    var plan = new com.beckytidus.girlfriendmod.city.Countryside.Land(fs, g);
                    // (a horse standing where a hill will rise: lifted out on top, not buried)
                    lvl.getChunk((lx0 + 200) >> 4, (lz0 + 200) >> 4); // (its chunk loaded first, so it's really there)
                    var horse0 = net.minecraft.world.entity.EntityTypes.HORSE.create(lvl, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    if (horse0 != null) {
                        horse0.snapTo(lx0 + 200.5, g + 1, lz0 + 200.5, 0, 0);
                        horse0.setPersistenceRequired();
                    }
                    var horse = horse0 != null && lvl.addFreshEntity(horse0) ? horse0 : null;
                    int c0 = com.beckytidus.girlfriendmod.city.Countryside.chunksDrawn;
                    com.beckytidus.girlfriendmod.city.Countryside.drawArea(lvl, plan, lx0, lz0, lx0 + 255, lz0 + 255);
                    int chunks = com.beckytidus.girlfriendmod.city.Countryside.chunksDrawn - c0;
                    int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, logs = 0, leaves = 0, steep = 0, water = 0, flatRoad = 0, roadN = 0;
                    var q = new net.minecraft.core.BlockPos.MutableBlockPos();
                    int[][] top = new int[256][256];
                    for (int dx = 0; dx < 256; dx++) for (int dz = 0; dz < 256; dz++) {
                        int x = lx0 + dx, z = lz0 + dz;
                        int t = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                        // (the ground: down past anything growing on it)
                        while (t > g - 3) {
                            var st0 = lvl.getBlockState(q.set(x, t, z));
                            if (lvl.getFluidState(q).isSource() || (st0.isSolid() && !st0.is(net.minecraft.tags.BlockTags.LOGS) && !st0.is(net.minecraft.tags.BlockTags.LEAVES))) break;
                            t--;
                        }
                        top[dx][dz] = t - g;
                        lo = Math.min(lo, t);
                        hi = Math.max(hi, t);
                        if (lvl.getFluidState(q.set(x, t, z)).isSource()) water++;
                        for (int y = t + 1; y < t + 16; y++) {
                            var st = lvl.getBlockState(q.set(x, y, z));
                            if (st.is(net.minecraft.tags.BlockTags.LOGS)) logs++;
                            if (st.is(net.minecraft.tags.BlockTags.LEAVES)) leaves++;
                        }
                        if (Math.abs(z - (lz0 + 40)) <= 12) {
                            roadN++;
                            if (t == g) flatRoad++;
                        }
                    }
                    for (int dx = 0; dx < 255; dx++) for (int dz = 0; dz < 255; dz++) if (Math.abs(top[dx + 1][dz] - top[dx][dz]) > 3 || Math.abs(top[dx][dz + 1] - top[dx][dz]) > 3) steep++;
                    boolean pillar = lvl.getBlockState(new net.minecraft.core.BlockPos(lx0 + 128, g + 5, lz0 + 160)).is(net.minecraft.world.level.block.Blocks.STONE);
                    String horseOk = horse == null ? "none" : (lvl.getBlockState(horse.blockPosition()).isAir() || !lvl.getBlockState(horse.blockPosition()).isSolid()) ? "onTop" : "buried";
                    if (horse != null) horse.discard();
                    boolean besideUntouched = bid(lvl, lx0 + 130, g, lz0 + 160).equals("grass_block") && bid(lvl, lx0 + 130, g + 1, lz0 + 160).equals("air");
                    // a chunk loaded later (as you'd walk into it) is left as it was: flat grass, nothing on it
                    lvl.getChunk((lx0 + 600) >> 4, (lz0 + 600) >> 4);
                    int lxs = ((lx0 + 600) >> 4) << 4, lzs = ((lz0 + 600) >> 4) << 4, changed = 0;
                    for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++)
                        if (!bid(lvl, lxs + dx, g, lzs + dz).equals("grass_block") || !bid(lvl, lxs + dx, g + 1, lzs + dz).equals("air")) changed++;
                    boolean later = changed == 0;
                    return "g=" + g + " chunks=" + chunks + " range=" + (hi - lo) + " logs=" + logs + " leaves=" + leaves + " steep=" + steep + " water=" + water
                        + " flatByRoad=" + flatRoad + "/" + roadN + " pillar=" + pillar + " besideUntouched=" + besideUntouched + " laterUntouched=" + later + " horse=" + horseOk
                        + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                var landO = new net.minecraft.core.BlockPos(lx0, Integer.parseInt(land.replaceAll("^g=(-?\\d+).*", "$1")), lz0);
                shot(ctx, sp, landO, look(128, 70, 20, 128, 10, 160), "countryside_hills");
                shot(ctx, sp, landO, look(20, 45, 60, 150, 15, 180), "countryside_low");
                String[] fr = land.replaceAll(".*flatByRoad=(\\d+)/(\\d+).*", "$1 $2").split(" ");
                boolean lOk = Integer.parseInt(land.replaceAll(".*chunks=(\\d+).*", "$1")) >= 256 && Integer.parseInt(land.replaceAll(".*range=(\\d+).*", "$1")) >= 8
                    && Integer.parseInt(land.replaceAll(".*logs=(\\d+).*", "$1")) >= 20 && Integer.parseInt(land.replaceAll(".*steep=(\\d+).*", "$1")) < 300 && fr[0].equals(fr[1])
                    && land.contains("pillar=true") && land.contains("besideUntouched=true") && land.contains("laterUntouched=true") && land.contains("unknown=[]")
                    && land.contains("horse=onTop");
                // you, after the pictures out there (a picture spot's chunk drawn while you hovered in it once buried you)
                String you = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    return "alive=" + pl.isAlive() + " inBlock=" + !pl.level().getBlockState(pl.blockPosition().above()).isAir();
                });
                lOk &= you.equals("alive=true inBlock=false");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK countryside {} | you: {} {}", land, you, lOk ? "PASS" : "FAIL");
            }
            // the coast: Sunset Shores (the sea along its north side, the beach, the Strand, Ocean Avenue, six beachfront
            // mansions, the pier with its amusement park, the lighthouse on the point), West Harbor (the quays, two docks
            // with fishing boats, the Fish Market and The Catch, the cruise ship at the terminal), the island towns (Isla
            // Azure's domes, church and windmills, Palm Cay's resort and palms); every block name real; pictures of each
            if (TestPlan.want("coast")) {
                StringBuilder cOut = new StringBuilder();
                boolean cOk = true;
                com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
                final int PX = com.beckytidus.girlfriendmod.city.SunsetShores.PX;
                var ssO = sp.getServer().computeOnServer(server -> buildDistrict(server, "sunsetshores"));
                String ssRes = ssO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = ssO.getX(), g = ssO.getY(), z0 = ssO.getZ();
                    var S = com.beckytidus.girlfriendmod.city.SunsetShores.class;
                    int[] wl = com.beckytidus.girlfriendmod.city.SunsetShores.lastWaterline, sh = com.beckytidus.girlfriendmod.city.SunsetShores.lastShore;
                    int pz0 = com.beckytidus.girlfriendmod.city.SunsetShores.platformZ0;
                    // the shoreline really follows the coast: not one straight line
                    int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                    for (int v : wl) {
                        lo = Math.min(lo, v);
                        hi = Math.max(hi, v);
                    }
                    int red = 0;
                    for (int x = PX - 70; x <= PX - 20; x++) for (int z = pz0; z <= pz0 + 70; z++) for (int y = g + 4; y <= g + 30; y++) if (bid(lvl, x0 + x, y, z0 + z).equals("red_concrete")) red++;
                    return "mansions=" + com.beckytidus.girlfriendmod.city.SunsetShores.mansions + " umbrellas=" + com.beckytidus.girlfriendmod.city.SunsetShores.umbrellas
                        + " lifeguards=" + com.beckytidus.girlfriendmod.city.SunsetShores.lifeguards + " stalls=" + com.beckytidus.girlfriendmod.city.SunsetShores.stalls
                        + " lighthouses=" + com.beckytidus.girlfriendmod.city.SunsetShores.lighthouses + " boats=" + com.beckytidus.girlfriendmod.city.SunsetShores.boats
                        + " palms=" + com.beckytidus.girlfriendmod.city.SunsetShores.palms + " shoreWiggle=" + (hi - lo)
                        + " sea=" + bid(lvl, x0 + 900, g, z0 + 20) + " beach=" + bid(lvl, x0 + 720, g, z0 + wl[720] + 30) + " road=" + bid(lvl, x0 + 720, g, z0 + sh[720] + 108)
                        + " pierDeck=" + bid(lvl, x0 + PX, g + 3, z0 + wl[PX] - 20) + " platform=" + bid(lvl, x0 + PX - 60, g + 3, z0 + pz0 + 5)
                        + " wheelHub=" + bid(lvl, x0 + PX + 46, g + 22, z0 + pz0 + 38) + " carousel=" + bid(lvl, x0 + PX, g + 8, z0 + pz0 + 30) + " coaster=" + red
                        + " lamp=" + bid(lvl, x0 + 70, g + 39, z0 + wl[70] - 28) + " underPier=" + bid(lvl, x0 + PX - 3, g + 1, z0 + wl[PX] - 20);
                });
                boolean ssOk = ssRes.contains("mansions=6") && Integer.parseInt(ssRes.replaceAll(".*umbrellas=(\\d+).*", "$1")) >= 20 && ssRes.contains("lifeguards=3")
                    && ssRes.contains("stalls=8") && ssRes.contains("lighthouses=1") && Integer.parseInt(ssRes.replaceAll(".*boats=(\\d+).*", "$1")) >= 4
                    && Integer.parseInt(ssRes.replaceAll(".*palms=(\\d+).*", "$1")) >= 60 && Integer.parseInt(ssRes.replaceAll(".*shoreWiggle=(\\d+).*", "$1")) >= 8
                    && ssRes.contains("sea=water") && ssRes.matches(".*beach=(sand|sandstone) .*") && ssRes.matches(".*road=(gray|yellow|white)_concrete .*")
                    && ssRes.contains("pierDeck=spruce_planks") && ssRes.contains("platform=spruce_planks") && ssRes.contains("wheelHub=iron_block")
                    && ssRes.contains("carousel=gold_block") && Integer.parseInt(ssRes.replaceAll(".*coaster=(\\d+).*", "$1")) >= 400 && ssRes.contains("lamp=sea_lantern")
                    && ssRes.contains("underPier=air");
                cOut.append("sunsetshores[").append(ssRes).append(ssOk ? "]" : " FAIL]").append(' ');
                cOk &= ssOk;
                if (ssO != null) {
                    int[] wl = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.SunsetShores.lastWaterline.clone());
                    int[] sh = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.SunsetShores.lastShore.clone());
                    int pz0 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.SunsetShores.platformZ0);
                    shot(ctx, sp, ssO, look(PX + 50, 18, wl[PX] + 10, PX + 10, 12, pz0 + 50), "sunset_pier");
                    shot(ctx, sp, ssO, look(PX + 80, 20, pz0 + 50, PX - 20, 10, pz0 + 40), "sunset_amusement_park");
                    shot(ctx, sp, ssO, look(300, 25, wl[300] - 70, 300, 8, wl[300] + 50), "sunset_beachfront_mansions");
                    shot(ctx, sp, ssO, look(130, 20, wl[70] - 90, 70, 25, wl[70] - 28), "sunset_lighthouse");
                    shot(ctx, sp, ssO, look(440, 4, sh[440] + 97, 560, 3, sh[560] + 96), "sunset_strand");
                }
                var hbO = sp.getServer().computeOnServer(server -> buildDistrict(server, "harbor"));
                String hbRes = hbO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int x0 = hbO.getX(), g = hbO.getY(), z0 = hbO.getZ();
                    int q1 = com.beckytidus.girlfriendmod.city.Harbor.harbourQuay, q2 = com.beckytidus.girlfriendmod.city.Harbor.cruiseQuay;
                    int[] wl = com.beckytidus.girlfriendmod.city.Harbor.lastWaterline;
                    int ship = 0, shipTop = 0;
                    for (int x = q2 - 47; x < q2 - 7; x += 2) for (int z = 610; z < 840; z += 2) for (int y = g + 1; y <= g + 45; y++) {
                        String b = bid(lvl, x0 + x, y, z0 + z);
                        if (!b.equals("air") && !b.equals("water")) {
                            ship++;
                            shipTop = Math.max(shipTop, y - g);
                        }
                    }
                    // the FISH MARKET letters all sit on the board (none floating off its ends)
                    int boardLetters = 0, boardGaps = 0;
                    for (int z = 260; z < 330; z++) for (int y = g + 8; y <= g + 14; y++)
                        if (bid(lvl, x0 + q1 + 4, y, z0 + z).equals("blue_concrete")) {
                            boardLetters++;
                            if (!bid(lvl, x0 + q1 + 5, y, z0 + z).equals("white_concrete")) boardGaps++;
                        }
                    return "boats=" + com.beckytidus.girlfriendmod.city.Harbor.fishingBoats + " markets=" + com.beckytidus.girlfriendmod.city.Harbor.markets + " stalls=" + com.beckytidus.girlfriendmod.city.Harbor.stalls
                        + " cruise=" + com.beckytidus.girlfriendmod.city.Harbor.cruiseShips + " docks=" + com.beckytidus.girlfriendmod.city.Harbor.docks + " beacons=" + com.beckytidus.girlfriendmod.city.Harbor.beacons
                        + " umbrellas=" + com.beckytidus.girlfriendmod.city.Harbor.umbrellas + " basin=" + bid(lvl, x0 + q1 - 20, g - 2, z0 + 400) + " quay=" + bid(lvl, x0 + q1, g, z0 + 400)
                        + " dock=" + bid(lvl, x0 + q1 - 50, g + 1, z0 + 333) + " ice=" + bid(lvl, x0 + q1 + 11, g + 1, z0 + 273) + " beachSea=" + bid(lvl, x0 + wl[100] - 30, g, z0 + 100)
                        + " beach=" + bid(lvl, x0 + wl[100] + 20, g, z0 + 100) + " boardLetters=" + boardLetters + " boardGaps=" + boardGaps + " shipBlocks=" + ship + " shipTop=" + shipTop + " gangway=" + bid(lvl, x0 + q2, g + 9, z0 + 717);
                });
                boolean hbOk = Integer.parseInt(hbRes.replaceAll(".*boats=(\\d+).*", "$1")) >= 12 && hbRes.contains("markets=2") && Integer.parseInt(hbRes.replaceAll(".*stalls=(\\d+).*", "$1")) >= 15
                    && hbRes.contains("cruise=1") && hbRes.contains("docks=2") && hbRes.contains("beacons=2") && Integer.parseInt(hbRes.replaceAll(".*umbrellas=(\\d+).*", "$1")) >= 12
                    && hbRes.contains("basin=water") && hbRes.contains("quay=stone_bricks") && hbRes.contains("dock=spruce_planks") && hbRes.contains("ice=packed_ice")
                    && hbRes.contains("beachSea=water") && hbRes.matches(".*beach=(sand|sandstone) .*") && Integer.parseInt(hbRes.replaceAll(".*shipBlocks=(\\d+).*", "$1")) >= 15000
                    && Integer.parseInt(hbRes.replaceAll(".*shipTop=(\\d+).*", "$1")) >= 38 && hbRes.contains("gangway=white_concrete")
                    && Integer.parseInt(hbRes.replaceAll(".*boardLetters=(\\d+).*", "$1")) >= 60 && hbRes.contains("boardGaps=0 ");
                cOut.append("harbor[").append(hbRes).append(hbOk ? "]" : " FAIL]").append(' ');
                cOk &= hbOk;
                if (hbO != null) {
                    int q1 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Harbor.harbourQuay);
                    int q2 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Harbor.cruiseQuay);
                    shot(ctx, sp, hbO, look(q1 + 30, 25, 300, q1 - 55, 2, 395), "harbor_docks");
                    shot(ctx, sp, hbO, look(q1 - 25, 8, 283, q1 + 20, 6, 283), "harbor_fish_market");
                    shot(ctx, sp, hbO, look(q1 + 24, 14, 355, q1 + 24, 3, 395), "harbor_the_catch");
                    shot(ctx, sp, hbO, look(q2 - 140, 30, 650, q2 - 27, 20, 725), "harbor_cruise_ship");
                }
                for (String isle : new String[]{"isla_azure", "palmcay"}) {
                    var iO = sp.getServer().computeOnServer(server -> buildDistrict(server, isle));
                    String iRes = iO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                        var lvl = server.overworld();
                        int x0 = iO.getX(), g = iO.getY(), z0 = iO.getZ();
                        int blue = 0;
                        for (int y = g + 18; y <= g + 28; y++) if (bid(lvl, x0 + 210, y, z0 + 146).equals("blue_concrete")) blue++;
                        return "houses=" + com.beckytidus.girlfriendmod.city.IslandTown.houses + " domes=" + com.beckytidus.girlfriendmod.city.IslandTown.domes
                            + " windmills=" + com.beckytidus.girlfriendmod.city.IslandTown.windmills + " palms=" + com.beckytidus.girlfriendmod.city.IslandTown.palms
                            + " landmarks=" + com.beckytidus.girlfriendmod.city.IslandTown.landmarks + " fountain=" + bid(lvl, x0 + 210, g + 1, z0 + 200)
                            + " lane=" + bid(lvl, x0 + 140, g, z0 + 60) + " churchDome=" + blue + " resort=" + bid(lvl, x0 + 170, g + 7, z0 + 140);
                    });
                    boolean azure = isle.equals("isla_azure");
                    boolean iOk = Integer.parseInt(iRes.replaceAll(".*houses=(\\d+).*", "$1")) >= 80 && iRes.contains("landmarks=1") && iRes.contains("fountain=water")
                        && !iRes.contains("lane=grass_block") && !iRes.contains("lane=air")
                        && (azure ? Integer.parseInt(iRes.replaceAll(".*domes=(\\d+).*", "$1")) >= 10 && iRes.contains("windmills=3") && !iRes.contains("churchDome=0")
                        : Integer.parseInt(iRes.replaceAll(".*palms=(\\d+).*", "$1")) >= 20 && !iRes.contains("resort=air"));
                    cOut.append(isle).append('[').append(iRes).append(iOk ? "]" : " FAIL]").append(' ');
                    cOk &= iOk;
                    if (iO != null) {
                        if (azure) {
                            shot(ctx, sp, iO, look(210, 20, 235, 210, 14, 160), "isla_azure_square");
                            shot(ctx, sp, iO, look(100, 45, 160, 60, 15, 60), "isla_azure_windmills");
                            shot(ctx, sp, iO, look(100, 30, 150, 200, 3, 250), "isla_azure_lanes");
                        } else {
                            shot(ctx, sp, iO, look(210, 40, 225, 210, 8, 140), "palmcay_resort");
                            shot(ctx, sp, iO, look(60, 22, 170, 130, 3, 120), "palmcay_streets");
                        }
                    }
                }
                // the cruise ship's name reads the right way round (not mirrored) from outside on both sides, whichever way it lies
                String names = sp.getServer().computeOnServer(server -> {
                    StringBuilder nb = new StringBuilder();
                    for (int o = 0; o < 4; o++) {
                        boolean alongX = o < 2, bow = o % 2 == 0;
                        java.util.Map<Long, Boolean> blue = new java.util.HashMap<>();
                        com.beckytidus.girlfriendmod.city.Ships.cruiseShip((x, y, z, st) -> {
                            if (y >= 3 && y <= 7) blue.put(net.minecraft.core.BlockPos.asLong(x, y, z), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("blue_concrete"));
                        }, 0, 0, 260, 40, alongX, bow, 0);
                        for (int side = 0; side < 2; side++) {
                            // the reader's right along the side: facing +z (side 0 lying along x) right is -x; facing -z it is +x;
                            // facing +x (side 0 lying along z) right is +z; facing -x it is -z
                            int sgn = alongX ? (side == 0 ? -1 : 1) : (side == 0 ? 1 : -1);
                            java.util.TreeMap<Integer, Integer> cols = new java.util.TreeMap<>();
                            for (var e : blue.entrySet()) {
                                if (!e.getValue()) continue;
                                var bp = net.minecraft.core.BlockPos.of(e.getKey());
                                int across = alongX ? bp.getZ() : bp.getX(), along = alongX ? bp.getX() : bp.getZ();
                                if ((across < 20) != (side == 0)) continue;
                                cols.merge(along * sgn, 1 << (7 - bp.getY()), (a, b) -> a | b);
                            }
                            String first = cols.isEmpty() ? "-" : Integer.toBinaryString(cols.firstEntry().getValue() | 32).substring(1);
                            String last = cols.isEmpty() ? "-" : Integer.toBinaryString(cols.lastEntry().getValue() | 32).substring(1);
                            // (top row first) S's first column is 1,1,1,0,1 read down, E's last 1,0,0,0,1: the bits run top = bit 0
                            nb.append(o).append(side).append('=').append(cols.size()).append(':').append(new StringBuilder(first).reverse()).append(':')
                                .append(new StringBuilder(last).reverse()).append(' ');
                        }
                    }
                    return nb.toString().trim();
                });
                boolean namesOk = names.split(" ").length == 8;
                for (String one : names.split(" ")) namesOk &= one.endsWith("=27:11101:10001");
                cOut.append("cruiseName[").append(names).append(namesOk ? "]" : " FAIL]").append(' ');
                cOk &= namesOk;
                // nothing waterlogged left dry on the beaches (a dead coral fan put down waterlogged shows as a block of water)
                String dry = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    StringBuilder db = new StringBuilder();
                    for (int k = 0; k < 2; k++) {
                        var o2 = k == 0 ? ssO : hbO;
                        if (o2 == null) continue;
                        int n = 0, w2 = k == 0 ? com.beckytidus.girlfriendmod.city.SunsetShores.W : com.beckytidus.girlfriendmod.city.Harbor.W;
                        int d2 = k == 0 ? com.beckytidus.girlfriendmod.city.SunsetShores.D : com.beckytidus.girlfriendmod.city.Harbor.D;
                        for (int x = 0; x < w2; x++) for (int z = 0; z < d2; z++) for (int y = o2.getY() - 3; y <= o2.getY() + 4; y++) {
                            var bp = new net.minecraft.core.BlockPos(o2.getX() + x, y, o2.getZ() + z);
                            var st = lvl.getBlockState(bp);
                            if (!st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)
                                || !st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) continue;
                            boolean wet = false;
                            for (var d : net.minecraft.core.Direction.values()) if (lvl.getFluidState(bp.relative(d)).is(net.minecraft.tags.FluidTags.WATER) && d != net.minecraft.core.Direction.DOWN) wet = true;
                            if (!wet) n++;
                        }
                        db.append(n).append(',');
                    }
                    return db.toString();
                });
                boolean dryOk = dry.matches("(0,)*");
                cOut.append("dryWaterlogged[").append(dry).append(dryOk ? "]" : " FAIL]").append(' ');
                cOk &= dryOk;
                String unk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
                cOk &= unk.equals("[]");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK coast {}unknown={} {}", cOut, unk, cOk ? "PASS" : "FAIL");
            }
            // her hands and feet: shaped (slim wrists and ankles, a thumb, a foot), nail polish on bare hands and feet only,
            // the plain blocky ends when switched off, and the Figure screen's two new buttons
            test_hands_feet(ctx, sp);
            // furniture scenes anywhere: on a bare floor she sets up the couch / beds / table... the scene starts on it, and
            // when it ends every piece is gone again (nothing else touched); real furniture nearby is used as it is
            test_set_up(ctx, sp);
            // in the city world she lives in the city: no survival chatter, talk about the places you're at
            test_city_life(ctx, sp);
            // jumping somewhere far: black until the place is there round you, then it fades in (never half there)
            test_arrival_curtain(ctx, sp);
            // the random player: hundreds of random things a player could do, checked after every one (Monkey.java)
            Monkey.run(ctx, sp);
            // Sunrise Outlets: the loop of shops under its skylight, six entrances, four anchors, the food court, parking
            test_outlet_mall(ctx, sp);
            // Los Angeles: every part of town built, the landmarks there, palms everywhere, the freeways up on legs
            test_los_angeles(ctx, sp);
            // Apex Raceway: the circuit, its run-off, the pits with a race car in every garage, the grid, the stands
            test_raceway(ctx, sp);
            // Dustwater and Altenburg: the desert road town and the old walled town
            test_new_towns(ctx, sp);
            // the small roadside things, one of each, built beside a strip of road far out (facing it), and pictured
            test_roadside_small(ctx, sp);
            // the ocean: the land with the coast running through a patch far out, built as the world map builds it: the land coming
            // down to a beach, the sea beyond (deeper further out), and the ships at anchor off the coast (a yacht, a
            // mega yacht and a cruise ship, each the size it really is); pictures of the shore and each ship
            if (TestPlan.want("ocean")) {
                final int ox = 80000;
                String ocean = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    lvl.getChunk(ox >> 4, 0);
                    int g = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox, 0) - 1;
                    double r0 = com.beckytidus.girlfriendmod.city.Coast.radius(0);
                    int cx = ox - (int) Math.round(r0), cz = 0;
                    List<com.beckytidus.girlfriendmod.city.Countryside.Feature> fs = new ArrayList<>();
                    fs.add(new com.beckytidus.girlfriendmod.city.Countryside.Feature(false, -3000, -3000, 3000, 3000, 0)); // (the stage)
                    var land = new com.beckytidus.girlfriendmod.city.Countryside.Land(fs, g, cx, cz);
                    int s0 = com.beckytidus.girlfriendmod.city.Countryside.shipsDrawn;
                    com.beckytidus.girlfriendmod.city.Countryside.drawArea(lvl, land, ox - 240, -120, ox + 240, 120);
                    // along z = 0: where the land ends, and what's either side of it
                    int coastAt = ox;
                    while (coastAt > ox - 1000 && land.coast(coastAt, 0) < 0) coastAt--;
                    while (coastAt < ox + 1000 && land.coast(coastAt + 1, 0) >= 0) coastAt++;
                    StringBuilder ships = new StringBuilder();
                    java.util.Set<Integer> kinds = new java.util.TreeSet<>();
                    for (int x = cx - 10000; x < cx + 10000 && kinds.size() < 3; x += com.beckytidus.girlfriendmod.city.Countryside.SEA_CELL)
                        for (int z = -10000; z < 10000 && kinds.size() < 3; z += com.beckytidus.girlfriendmod.city.Countryside.SEA_CELL) {
                            var sh = land.ship(x, z);
                            if (sh == null || sh.kind() == 0 || !kinds.add(sh.kind())) continue;
                            com.beckytidus.girlfriendmod.city.Countryside.drawArea(lvl, land, sh.x() - 60, sh.z() - 60, sh.x() + sh.w() + 60, sh.z() + sh.d() + 60);
                            int solid = 0, top = 0;
                            for (int a = sh.x(); a < sh.x() + sh.w(); a++) for (int b = sh.z(); b < sh.z() + sh.d(); b++) for (int y = g + 1; y <= g + 50; y++) {
                                String n = bid(lvl, a, y, b);
                                if (!n.equals("air") && !n.equals("water")) {
                                    solid++;
                                    top = Math.max(top, y - g);
                                }
                            }
                            ships.append(" ship").append(sh.kind()).append('=').append(sh.x()).append(',').append(sh.z()).append(',').append(sh.w()).append(',').append(sh.d())
                                .append(',').append(sh.alongX() ? 1 : 0).append(" solid").append(sh.kind()).append('=').append(solid).append(" top").append(sh.kind()).append('=').append(top);
                        }
                    return "g=" + g + " coastAt=" + coastAt + " sea=" + bid(lvl, coastAt + 60, g, 0) + " seaBelow=" + bid(lvl, coastAt + 60, g - 1, 0) + " shore=" + bid(lvl, coastAt - 12, g, 0)
                        + " inland=" + bid(lvl, coastAt - 200, g + land.height(coastAt - 200, 0), 0) + " drawnShips=" + (com.beckytidus.girlfriendmod.city.Countryside.shipsDrawn - s0)
                        + ships + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                int g = Integer.parseInt(ocean.replaceAll("^g=(-?\\d+).*", "$1")), coastAt = Integer.parseInt(ocean.replaceAll(".*coastAt=(-?\\d+).*", "$1"));
                shot(ctx, sp, new net.minecraft.core.BlockPos(coastAt, g, 0), look(70, 14, -45, -50, 2, 25), "ocean_shoreline");
                for (int kind = 1; kind <= 3; kind++) {
                    if (!ocean.contains(" ship" + kind + "=")) continue;
                    String[] f = ocean.replaceAll(".* ship" + kind + "=(-?\\d+),(-?\\d+),(\\d+),(\\d+),(\\d).*", "$1 $2 $3 $4 $5").split(" ");
                    int w = Integer.parseInt(f[2]), d = Integer.parseInt(f[3]);
                    boolean ax = f[4].equals("1");
                    var so = new net.minecraft.core.BlockPos(Integer.parseInt(f[0]), g, Integer.parseInt(f[1]));
                    double back = kind == 1 ? 34 : kind == 2 ? 75 : 140, up = kind == 1 ? 10 : kind == 2 ? 24 : 45, ty = kind == 1 ? 4 : kind == 2 ? 9 : 18;
                    double[] v = ax ? look(w / 2.0 - back * 0.4, up, d + back, w / 2.0, ty, d / 2.0) : look(w + back, up, d / 2.0 - back * 0.4, w / 2.0, ty, d / 2.0);
                    shot(ctx, sp, so, v, kind == 1 ? "ocean_yacht" : kind == 2 ? "ocean_mega_yacht" : "ocean_cruise_ship");
                }
                boolean oOk = ocean.contains("sea=water") && ocean.contains("seaBelow=water") && ocean.matches(".*shore=(sand|sandstone|gravel|andesite|stone) .*")
                    && !ocean.contains("inland=water") && !ocean.contains("inland=air") && Integer.parseInt(ocean.replaceAll(".*drawnShips=(\\d+).*", "$1")) >= 3
                    && ocean.contains(" ship1=") && ocean.contains(" ship2=") && ocean.contains(" ship3=") && ocean.contains("unknown=[]");
                for (int kind = 1; kind <= 3 && oOk; kind++) {
                    int solid = Integer.parseInt(ocean.replaceAll(".* solid" + kind + "=(\\d+).*", "$1")), top = Integer.parseInt(ocean.replaceAll(".* top" + kind + "=(\\d+).*", "$1"));
                    // each the size it really is: a yacht a couple of decks, a mega yacht towering, a cruise ship a block of flats
                    oOk &= kind == 1 ? solid >= 300 && top >= 9 : kind == 2 ? solid >= 3000 && top >= 18 : solid >= 30000 && top >= 38;
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK ocean {} {}", ocean, oOk ? "PASS" : "FAIL");
            }
            if (TestPlan.want("fitness_club")) {
                var fO = sp.getServer().computeOnServer(server -> buildDistrict(server, "gym"));
                String fBuilt = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "gym");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    var F = com.beckytidus.girlfriendmod.city.FitnessClub.class;
                    int letters = 0;
                    for (int x = x0 + 30; x <= x0 + 90; x++) for (int y = g + 10; y <= g + 16; y++)
                        if (bid(lvl, x, y, z0 + com.beckytidus.girlfriendmod.city.FitnessClub.HZ1 + 1).equals("white_concrete")) letters++;
                    return "treadmills=" + com.beckytidus.girlfriendmod.city.FitnessClub.treadmills + " benches=" + com.beckytidus.girlfriendmod.city.FitnessClub.benches
                        + " racks=" + com.beckytidus.girlfriendmod.city.FitnessClub.racks + " mats=" + com.beckytidus.girlfriendmod.city.FitnessClub.mats
                        + " stools=" + com.beckytidus.girlfriendmod.city.FitnessClub.stools + " lockers=" + com.beckytidus.girlfriendmod.city.FitnessClub.lockers
                        + " belt=" + bid(lvl, x0 + 8, g + 1, z0 + 56) + " screen=" + bid(lvl, x0 + 8, g + 3, z0 + 59) + " studio=" + bid(lvl, x0 + 90, g, z0 + 20)
                        + " mirror=" + bid(lvl, x0 + 20, g + 3, z0 + 7) + " bell=" + bid(lvl, x0 + 60, g + 2, z0 + 70) + " door=" + bid(lvl, x0 + 60, g + 2, z0 + 78)
                        + " sign=" + letters + " menuFits=" + menuFits(lvl, x0, g, z0) + " holes=" + hallHoles(lvl, x0, g, z0) + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                if (fO != null) {
                    shot(ctx, sp, fO, look(60, 7, 112, 60, 9, 76), "gym_front");
                    shot(ctx, sp, fO, look(26, 6, 76, 26, 1, 54), "gym_cardio");
                    shot(ctx, sp, fO, look(26, 6, 46, 26, 1, 14), "gym_weights");
                    String wallCli = ctx.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(new net.minecraft.core.BlockPos(fO.getX() + 20, fO.getY() + 3, fO.getZ() + 6)).getBlock()).getPath());
                    String wallSrv = sp.getServer().computeOnServer(server -> bid(server.overworld(), fO.getX() + 20, fO.getY() + 3, fO.getZ() + 6));
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK gym_seen backWall game={} server={} {}", wallCli, wallSrv, wallCli.equals(wallSrv) ? "PASS" : "FAIL");
                    shot(ctx, sp, fO, look(112, 6, 44, 92, 1, 22), "gym_yoga_studio");
                    shot(ctx, sp, fO, look(93, 5, 74, 93, 3, 56), "gym_smoothie_bar");
                    shot(ctx, sp, fO, look(60, 2.6, 47, 60, 2, 20), "gym_changing_room");
                }
                // a workout date in the yoga studio
                StringBuilder fPath = new StringBuilder();
                String fStart = "notbuilt", fOn = "", fOff = "", fSelfie = "";
                if (fO != null) {
                    fStart = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        com.beckytidus.girlfriendmod.util.FarMove.hold(lvl, fO.getX() + 95, fO.getZ() + 24, 200);
                        pl.teleportTo(lvl, fO.getX() + 95.5, fO.getY() + 1, fO.getZ() + 24.5, java.util.Set.of(), 180, 0, true);
                        var g = liveGirl(server, pl);
                        if (g.getSession() != null) g.getSession().stop(pl);
                        g.stopRiding();
                        g.setNoAi(false);
                        com.beckytidus.girlfriendmod.util.FarMove.to(g, fO.getX() + 96.5, fO.getY() + 1, fO.getZ() + 24.5);
                        g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
                        return "placed";
                    });
                    ctx.waitTicks(30);
                    fStart = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("workout_date");
                        if (g == null || def == null) return g == null ? "noGirl" : "noScene";
                        String why = g.startInteraction(pl, def, true);
                        return why == null ? "started" : why;
                    });
                    ctx.waitTicks(20);
                    fOn = sp.getServer().computeOnServer(server -> {
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                        return g == null ? "noGirl" : "gymSet=" + com.beckytidus.girlfriendmod.interaction.SceneActions.inGymSet(g) + " wearing=" + g.getClothesSignature().contains(com.beckytidus.girlfriendmod.interaction.SceneActions.gymSetFor(g));
                    });
                    ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
                    ctx.waitTicks(10);
                    ctx.takeScreenshot("gym_workout_changed");
                    int selfies0 = com.beckytidus.girlfriendmod.interaction.SceneActions.selfies;
                    String caption0 = com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastCaption;
                    for (int idx : new int[]{0, 1, 1, 1, 0, 0, 0}) {
                        String r = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                            if (g == null || g.getSession() == null) return "none";
                            g.getSession().choose(pl, idx);
                            return g.getSession() == null ? "ended" : g.getSession().stage().id;
                        });
                        fPath.append(r).append(r.equals("ended") ? "" : ">");
                        ctx.runOnClient(mc -> mc.gui.setScreen(null));
                        ctx.waitTicks(45);
                        if (r.equals("squats") || r.equals("plank") || r.equals("floor_stretch") || r.equals("smoothie")) ctx.takeScreenshot("gym_workout_" + r);
                        if (r.equals("selfie")) {
                            // the picture's taken a little after the action (her pose, the world drawn round the lens)
                            for (int w = 0; w < com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.MAX_WAIT + 60 && !ctx.computeOnClient(mc -> !com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastCaption.equals(caption0)
                                && !com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.busy()); w += 5) ctx.waitTicks(5);
                        }
                    }
                    fSelfie = "taken=" + (com.beckytidus.girlfriendmod.interaction.SceneActions.selfies - selfies0) + " postcard=" + ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastCaption.startsWith("📸 Gym selfie")
                        && com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last != null && java.nio.file.Files.exists(com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last));
                    var selfieFile = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last);
                    if (selfieFile != null && java.nio.file.Files.exists(selfieFile)) {
                        try {
                            java.nio.file.Files.copy(selfieFile, java.nio.file.Path.of("screenshots", "gym_mirror_selfie.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        } catch (Exception ignored) {
                        }
                    }
                    ctx.waitTicks(10);
                    fOff = sp.getServer().computeOnServer(server -> {
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                        return g == null ? "noGirl" : "gymSet=" + com.beckytidus.girlfriendmod.interaction.SceneActions.inGymSet(g) + " session=" + (g.getSession() != null);
                    });
                    ctx.runOnClient(SceneShots::restore);
                }
                // gym day: back at home, she asks you to go to the gym; you say yes; you're both at the club and the workout starts
                String gymDay = "notbuilt";
                int asked0 = com.beckytidus.girlfriendmod.interaction.GymDay.asked, acc0 = com.beckytidus.girlfriendmod.interaction.GymDay.accepted;
                if (fO != null) {
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g != null && g.getSession() != null) g.getSession().stop(pl);
                        pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                        if (g != null) com.beckytidus.girlfriendmod.util.FarMove.to(g, 1.5, SceneStage.Y + 1, 1.5);
                        com.beckytidus.girlfriendmod.interaction.GymDay.force = true;
                    });
                    waitServerTicks(ctx, sp, 50);
                    String askState = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g == null) return "noGirl";
                        boolean asking = g.asks().busy();
                        if (asking) g.asks().answer(pl, g.asks().seq(), true);
                        return "asking=" + asking;
                    });
                    waitServerTicks(ctx, sp, 80);
                    gymDay = askState + sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "gym");
                        boolean atGym = o != null && pl.getX() > o.getX() && pl.getX() < o.getX() + com.beckytidus.girlfriendmod.city.FitnessClub.W && pl.getZ() > o.getZ() && pl.getZ() < o.getZ() + com.beckytidus.girlfriendmod.city.FitnessClub.D;
                        return " atGym=" + atGym + " workout=" + (g != null && g.getSession() != null && g.getSession().def().id.equals("workout_date")) + " herNear=" + (g != null && g.distanceTo(pl) < 4);
                    }) + " asked+" + (com.beckytidus.girlfriendmod.interaction.GymDay.asked - asked0) + " accepted+" + (com.beckytidus.girlfriendmod.interaction.GymDay.accepted - acc0);
                    sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.interaction.GymDay.force = false);
                }
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                    if (g != null && g.getSession() != null) g.getSession().stop(pl);
                    dropTestGirl();
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.waitTicks(10);
                boolean fOk = fO != null && fBuilt.contains("treadmills=20 ") && fBuilt.contains("benches=4 ") && Integer.parseInt(fBuilt.replaceAll(".*racks=(\\d+).*", "$1")) >= 8
                    && Integer.parseInt(fBuilt.replaceAll(".*mats=(\\d+).*", "$1")) >= 20 && Integer.parseInt(fBuilt.replaceAll(".*stools=(\\d+).*", "$1")) >= 8
                    && Integer.parseInt(fBuilt.replaceAll(".*lockers=(\\d+).*", "$1")) >= 40 && fBuilt.contains("belt=polished_blackstone_slab") && fBuilt.contains("screen=black_stained_glass")
                    && fBuilt.contains("studio=birch_planks") && fBuilt.contains("mirror=light_gray_stained_glass") && fBuilt.contains("bell=bell") && fBuilt.contains("door=air")
                    && Integer.parseInt(fBuilt.replaceAll(".*sign=(\\d+).*", "$1")) >= 40 && fBuilt.contains("menuFits=true") && fBuilt.contains("holes=0 ") && fBuilt.contains("unknown=[]")
                    && fStart.equals("started") && fOn.equals("gymSet=true wearing=true") && fPath.toString().equals("warmup>squats>plank>floor_stretch>smoothie>selfie>ended")
                    && fOff.equals("gymSet=false session=false") && fSelfie.equals("taken=1 postcard=true")
                    && gymDay.equals("asking=true atGym=true workout=true herNear=true asked+1 accepted+1");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK fitness_club {} | date={} on: {} path={} off: {} selfie: {} gymDay: {} {}", fBuilt, fStart, fOn, fPath, fOff, fSelfie, gymDay, fOk ? "PASS" : "FAIL");
            }
            if (TestPlan.want("coral_bay")) {
                var cO = sp.getServer().computeOnServer(server -> buildDistrict(server, "coralbay"));
                String cBuilt = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "coralbay");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ(), px = com.beckytidus.girlfriendmod.city.CoralBay.PIER_X;
                    return "bungalows=" + com.beckytidus.girlfriendmod.city.CoralBay.bungalows + " umbrellas=" + com.beckytidus.girlfriendmod.city.CoralBay.umbrellas
                        + " houses=" + com.beckytidus.girlfriendmod.city.CoralBay.houses + " lagoon=" + bid(lvl, x0 + 100, g, z0 + 200) + " lagoonDeep=" + bid(lvl, x0 + 100, g - 1, z0 + 200)
                        + " beach=" + bid(lvl, x0 + 100, g, z0 + 90) + " pier=" + bid(lvl, x0 + px, g + 2, z0 + 200) + " glassFloor=" + bid(lvl, x0 + px - 30 + 5, g + 2, z0 + 175 + 4)
                        + " lamp=" + bid(lvl, x0 + com.beckytidus.girlfriendmod.city.CoralBay.W - 30, g + 35, z0 + com.beckytidus.girlfriendmod.city.CoralBay.D - 34)
                        + " hub=" + bid(lvl, x0 + px + 3, g + 2 + 19, z0 + com.beckytidus.girlfriendmod.city.CoralBay.D - 26)
                        + " spill=" + bid(lvl, x0 + 100, g, z0 + com.beckytidus.girlfriendmod.city.CoralBay.D + 2) + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                if (cO != null) {
                    int px = com.beckytidus.girlfriendmod.city.CoralBay.PIER_X;
                    shot(ctx, sp, cO, look(px + 3, 55, -30, px, 2, 130), "coral_bay_overview");
                    shot(ctx, sp, cO, look(px + 3, 6, 140, px + 3, 2, 250), "coral_bay_pier");
                    shot(ctx, sp, cO, look(px - 60, 14, 160, px - 24, 4, 230), "coral_bay_bungalows");
                    shot(ctx, sp, cO, look(60, 5, 70, 150, 3, 100), "coral_bay_beach");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 13500"));
                    shot(ctx, sp, cO, look(px + 3, 12, 150, px + 3, 18, 300), "coral_bay_sunset_wheel");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                }
                boolean cOk = cO != null && cBuilt.contains("bungalows=8 ") && Integer.parseInt(cBuilt.replaceAll(".*umbrellas=(\\d+).*", "$1")) >= 40
                    && Integer.parseInt(cBuilt.replaceAll(".*houses=(\\d+).*", "$1")) >= 9 && cBuilt.contains("lagoon=water") && cBuilt.contains("lagoonDeep=water")
                    && cBuilt.contains("beach=sand") && cBuilt.contains("pier=spruce_planks") && cBuilt.contains("glassFloor=glass") && cBuilt.contains("lamp=sea_lantern")
                    && cBuilt.contains("hub=iron_block") && !cBuilt.contains("spill=water") && cBuilt.contains("unknown=[]");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK coral_bay {} {}", cBuilt, cOk ? "PASS" : "FAIL");
            }
            // Snowpeak Village: the snowy mountain (snow on the peak, pines), chalets, the plaza's lit tree, the ice rink, the hot
            // springs, the lodge, and a chairlift with chairs up to the hut at the top; pictures by day and night
            if (TestPlan.want("snowpeak")) {
                var sO = sp.getServer().computeOnServer(server -> buildDistrict(server, "snowpeak"));
                String sBuilt = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "snowpeak");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    int peakH = com.beckytidus.girlfriendmod.city.Snowpeak.mountain(com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_X, com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_Z);
                    int top = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_X, z0 + com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_Z) - 1 - g;
                    return "chalets=" + com.beckytidus.girlfriendmod.city.Snowpeak.chalets + " chairs=" + com.beckytidus.girlfriendmod.city.Snowpeak.liftChairs + " peak=" + top + "/" + peakH
                        + " peakTop=" + bid(lvl, x0 + com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_X, g + peakH, z0 + com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_Z)
                        + " star=" + bid(lvl, x0 + com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_X, g + 27, z0 + com.beckytidus.girlfriendmod.city.Snowpeak.PLAZA_Z)
                        + " rink=" + bid(lvl, x0 + 50, g, z0 + 270) + " spring=" + bid(lvl, x0 + 280, g + 1, z0 + 260) + " village=" + bid(lvl, x0 + 180, g + 1, z0 + 340)
                        + " unknown=" + com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN;
                });
                if (sO != null) {
                    int pkx = com.beckytidus.girlfriendmod.city.Snowpeak.PEAK_X, plz = com.beckytidus.girlfriendmod.city.Snowpeak.PLAZA_Z;
                    shot(ctx, sp, sO, look(pkx + 110, 45, plz + 60, pkx, 6, plz - 40), "snowpeak_overview");
                    shot(ctx, sp, sO, look(pkx + 24, 6, plz + 26, pkx, 14, plz), "snowpeak_plaza_tree");
                    shot(ctx, sp, sO, look(pkx - 32, 5, 232, pkx - 30, 20, 178), "snowpeak_chairlift");
                    shot(ctx, sp, sO, look(305, 7, 285, 280, 1, 260), "snowpeak_hot_springs");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 18000"));
                    shot(ctx, sp, sO, look(pkx + 30, 8, plz + 30, pkx, 12, plz), "snowpeak_night");
                    sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000"));
                }
                int peak = sBuilt.contains("peak=") ? Integer.parseInt(sBuilt.replaceAll(".*peak=(-?\\d+)/.*", "$1")) : 0;
                boolean sOk = sO != null && Integer.parseInt(sBuilt.replaceAll(".*chalets=(\\d+).*", "$1")) >= 11 && Integer.parseInt(sBuilt.replaceAll(".*chairs=(\\d+).*", "$1")) >= 12
                    && peak >= 60 && sBuilt.contains("peakTop=snow_block") && sBuilt.contains("star=gold_block") && sBuilt.contains("rink=packed_ice") && sBuilt.contains("spring=water")
                    && sBuilt.contains("unknown=[]");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK snowpeak {} {}", sBuilt, sOk ? "PASS" : "FAIL");
            }
            if (TestPlan.want("suburbs")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int suView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String suBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "suburbs");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    int doors = 0;
                    for (int row = 0; row < 5; row++) for (int lx : new int[]{4, 26, 48, 84, 106, 152, 174, 196}) {
                        boolean north = row % 2 == 0;
                        int rz = new int[]{20, 44, 80, 104, 140}[row];
                        int dz = north ? rz + 8 : rz + 24 - 1 - 8;
                        if (bid(lvl, x0 + lx + 8, g + 1, z0 + dz).equals("oak_door")) doors++;
                    }
                    return "houses=" + com.beckytidus.girlfriendmod.city.Suburbs.houses + " doors=" + doors + " market=" + bid(lvl, x0 + 5, g + 4, z0 + 29)
                        + " pump=" + bid(lvl, x0 + 33, g + 1, z0 + 28) + " pond=" + bid(lvl, x0 + 96, g, z0 + 89) + " street=" + bid(lvl, x0 + 30, g, z0 + 77)
                        + " parked=" + com.beckytidus.girlfriendmod.city.Suburbs.parked + " mailbox=" + bid(lvl, x0 + 54, g + 1, z0 + 21) + " kinds=" + com.beckytidus.girlfriendmod.city.Suburbs.furnished;
                });
                var suO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "suburbs"));
                if (suO != null) {
                    shot(ctx, sp, suO, new double[]{120, 4, 74, 90, 6, 120, 74}, "suburbs_main_street");
                    shot(ctx, sp, suO, new double[]{59, 3, 13, 0, -4, 59, 13}, "suburbs_house");
                    shot(ctx, sp, suO, new double[]{106, 7, 72, 0, 25, 106, 72}, "suburbs_park");
                    shot(ctx, sp, suO, new double[]{15, 3, 12, 0, 0, 15, 12}, "suburbs_market");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                boolean suOk = suBuilt.contains("houses=36") && suBuilt.contains("doors=36") && suBuilt.contains("market=red_concrete") && suBuilt.contains("pump=iron_block")
                    && suBuilt.contains("pond=water") && suBuilt.contains("street=black_concrete") && !suBuilt.matches(".*parked=[0-9] .*") && suBuilt.contains("mailbox=mailbox");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK suburbs {} {}", suBuilt, suOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(suView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    // (she came along to the district: bring her home too, or she's left behind out there)
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) {
                        if (her.isPassenger()) her.stopRiding();
                        her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    }
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                stageCheck(ctx, sp, "suburbs");
            }
            // making out: standing, then leaning over the seats in the car, not while it's moving, and the couch choice
            if (TestPlan.want("makeout")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String mkStand = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = liveGirl(server, pl);
                    g.setRelationshipLevel(100);
                    g.teleportTo(pl.getX() + 1.2, pl.getY(), pl.getZ() + 0.5);
                    String why = com.beckytidus.girlfriendmod.interaction.Makeout.start(g, pl);
                    return "why=" + why + " scene=" + g.getInteractionId();
                });
                ctx.waitTicks(50);
                ctx.takeScreenshot("makeout_standing");
                String mkMid = sp.getServer().computeOnServer(server -> {
                    var g = liveGirl(server, server.getPlayerList().getPlayers().get(0));
                    String r = "still=" + g.getInteractionId();
                    if (g.getSession() != null) g.getSession().stop(server.getPlayerList().getPlayers().get(0));
                    return r;
                });
                ctx.waitTicks(20);
                // in the car: you driving, her in the passenger seat
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var lvl = server.overworld();
                    var g = liveGirl(server, pl);
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR, lvl);
                    car.snapTo(pl.getX() + 3.5, pl.getY(), pl.getZ() + 3.5, 0, 0);
                    lvl.addFreshEntity(car);
                    MK_CAR = car;
                });
                ctx.waitTicks(20);
                String mkMoving = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = liveGirl(server, pl);
                    pl.startRiding(MK_CAR);
                    g.startRiding(MK_CAR, true, true);
                    MK_CAR.setDeltaMovement(0.4, 0, 0);
                    String why = com.beckytidus.girlfriendmod.interaction.Makeout.start(g, pl);
                    MK_CAR.setDeltaMovement(0, 0, 0);
                    return "riding=" + (g.getVehicle() == MK_CAR && pl.getVehicle() == MK_CAR) + " why=" + why;
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.waitTicks(20);
                String mkSeat = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = liveGirl(server, pl);
                    MK_CAR.setDeltaMovement(0, 0, 0);
                    String why = com.beckytidus.girlfriendmod.interaction.Makeout.start(g, pl);
                    return "why=" + why + " scene=" + g.getInteractionId();
                });
                ctx.waitTicks(50);
                ctx.takeScreenshot("makeout_car");
                String mkSeat2 = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = liveGirl(server, pl);
                    String r = "still=" + g.getInteractionId() + " seated=" + (g.getVehicle() == MK_CAR && pl.getVehicle() == MK_CAR);
                    if (g.getSession() != null) g.getSession().stop(pl);
                    g.stopRiding();
                    pl.stopRiding();
                    MK_CAR.discard();
                    var couch = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("couch_cuddle");
                    boolean choice = couch != null && couch.stage("makeout") != null;
                    return r + " couchChoice=" + choice;
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                boolean mkOk = mkStand.equals("why=null scene=makeout") && mkMid.equals("still=makeout") && mkMoving.equals("riding=true why=Stop first.")
                    && mkSeat.matches("why=null scene=makeout_seated_[lr]") && mkSeat2.startsWith("still=makeout_seated_") && mkSeat2.contains("seated=true") && mkSeat2.endsWith("couchChoice=true");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK makeout {} | {} | {} | {} | {} {}", mkStand, mkMid, mkMoving, mkSeat, mkSeat2, mkOk ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the semi and the tractor: they drive (no sliding), you sit up in the cab, she rides along
            if (TestPlan.want("big_rigs")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                StringBuilder brRes = new StringBuilder();
                boolean brOk = true;
                String[] brKinds = {"semi", "tractor"};
                for (int bk = 0; bk < 2; bk++) {
                    String brKind = brKinds[bk];
                    int brX = 8000 + bk * 300;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        int y = SceneStage.Y + 1;
                        pl.teleportTo(lvl, brX + 0.5, y, 8000.5, java.util.Set.of(), 180, 0, true);
                        for (int x = brX - 20; x <= brX + 20; x++) for (int z = 7900; z <= 8020; z++) {
                            for (int yy = y; yy < y + 6; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                            lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                        }
                        // she stays at the stage for this one (not in the cab, not in the way)
                        var her = SceneStage.girl();
                        if (her != null && !her.isRemoved()) {
                            her.stopRiding();
                            her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                        }
                    });
                    rideNew(ctx, sp, brKind.equals("semi") ? com.beckytidus.girlfriendmod.registry.EntityRegistry.SEMI : com.beckytidus.girlfriendmod.registry.EntityRegistry.TRACTOR, 180);
                    ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                    ctx.waitTicks(10);
                    double brZ0 = ctx.computeOnClient(mc -> mc.player.getVehicle() != null ? mc.player.getVehicle().getZ() : 0.0);
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    ctx.waitTicks(80);
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                    float brSlip = 0;
                    for (int i = 0; i < 5; i++) {
                        ctx.waitTicks(4);
                        brSlip = Math.max(brSlip, ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? c.slip : 0f));
                    }
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_SPACE);
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_D);
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    String brInfo = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c
                        ? String.format(java.util.Locale.ROOT, "%s moved=%.0f", c.kindName(), Math.abs(c.getZ() - brZ0)) : "none");
                    ctx.waitTicks(10);
                    ctx.runOnClient(mc -> {
                        var v = mc.player.getVehicle();
                        if (v == null) return;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = v.position().add(new Vec3(-7, 4, 6));
                        Vec3 d = v.position().add(0, 1.5, 0).subtract(com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(4);
                    ctx.takeScreenshot("vehicle_" + brKind);
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                    String brKeys = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.stopRiding();
                        MK_CAR.ejectPassengers();
                        MK_CAR.hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(pl), 1);
                        var want = brKind.equals("semi") ? com.beckytidus.girlfriendmod.registry.ItemRegistry.SEMI_KEYS : com.beckytidus.girlfriendmod.registry.ItemRegistry.TRACTOR_KEYS;
                        boolean has = false;
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(want)) has = true;
                        return "keys=" + has + " gone=" + MK_CAR.isRemoved();
                    });
                    boolean brOne = brInfo.startsWith(brKind.equals("semi") ? "semi truck" : "tractor") && Double.parseDouble(brInfo.replaceAll(".*moved=", "")) > (brKind.equals("semi") ? 12 : 6)
                        && brSlip < 0.15 && brKeys.equals("keys=true gone=true");
                    brOk &= brOne;
                    brRes.append(brInfo).append(String.format(java.util.Locale.ROOT, " slip=%.2f ", brSlip)).append(brKeys).append(brOne ? " ok | " : " BAD | ");
                }
                ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK big_rigs {}{}", brRes, brOk ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // traffic lights and stop signs: the lamps change, cars wait at reds and stop at stop signs, you get caught running them
            if (TestPlan.want("street_signals")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int ssView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String ssHw = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "downtown");
                    if (o == null) return "notsaved";
                    com.beckytidus.girlfriendmod.city.StreetTraffic.forgetAll();
                    var lvl = server.overworld();
                    int jx = o.getX() + 84, jz = o.getZ() + 84, g = o.getY();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(lvl, jx - 12.5, g + 1, jz - 12.5, java.util.Set.of(), -45, 0, true);
                    return "pole=" + bid(lvl, jx - 6, g + 7, jz - 6) + " arm=" + bid(lvl, jx - 4, g + 7, jz - 6);
                });
                ctx.waitTicks(40);
                String ssLamp = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown");
                    var lvl = server.overworld();
                    int jx = o.getX() + 84, jz = o.getZ() + 84, g = o.getY();
                    String head = bid(lvl, jx - 4, g + 6, jz - 6) + "," + bid(lvl, jx - 4, g + 5, jz - 6) + "," + bid(lvl, jx - 4, g + 4, jz - 6);
                    int lit = 0;
                    for (String b : head.split(",")) if (!b.equals("black_concrete")) lit++;
                    return "head=" + head + " lit=" + lit;
                });
                var ssO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown"));
                if (ssO != null) shot(ctx, sp, ssO, new double[]{70, 3, 70, -45, -14, 70, 70}, "signals_downtown");
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                // cars on the streets: some of them wait at reds
                sp.getServer().runOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown");
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), o.getX() + 123.5, o.getY() + 1, o.getZ() + 123.5, java.util.Set.of(), 0, 0, true);
                    com.beckytidus.girlfriendmod.city.StreetTraffic.redStops = 0;
                });
                ctx.waitTicks(600);
                String ssCars = sp.getServer().computeOnServer(server -> "spawned=" + com.beckytidus.girlfriendmod.city.StreetTraffic.spawned + " redStops=" + com.beckytidus.girlfriendmod.city.StreetTraffic.redStops);
                ctx.takeScreenshot("signals_traffic");
                // you run a red: find a junction where your way is red for a while yet, and drive through it
                String ssRun = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown");
                    var net = com.beckytidus.girlfriendmod.city.Downtown.net(o);
                    long now = lvl.getGameTime();
                    com.beckytidus.girlfriendmod.city.StreetTraffic.Junction pick = null;
                    for (var j : net.junctions()) {
                        if (j.x() - o.getX() < 50 || j.x() - o.getX() > 200) continue;
                        pick = j;
                        break;
                    }
                    if (pick == null) return "nojunction";
                    var pl = server.getPlayerList().getPlayers().get(0);
                    for (var c : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(300), c -> c.isTraffic())) c.discard();
                    com.beckytidus.girlfriendmod.city.StreetTraffic.enabled = false;
                    double x = pick.x() - 22.5, z = pick.z() + 3.0;
                    pl.teleportTo(lvl, x, o.getY() + 1, z, java.util.Set.of(), -90, 0, true);
                    SS_REDS = com.beckytidus.girlfriendmod.city.StreetTraffic.ranReds;
                    SS_J = pick;
                    return "junction=" + (pick.x() - o.getX()) + "," + (pick.z() - o.getZ());
                });
                rideNew(ctx, sp, com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, -90);
                // wait for your way to turn red (and stay red while you drive through)
                for (int i = 0; i < 50 && SS_J != null; i++) {
                    boolean ssRed = sp.getServer().computeOnServer(server -> {
                        long now = server.overworld().getGameTime();
                        for (int dt = 0; dt <= 70; dt += 5) if (com.beckytidus.girlfriendmod.city.StreetTraffic.light(SS_J, now + dt, 0) != 0) return false;
                        return true;
                    });
                    if (ssRed) break;
                    ctx.waitTicks(10);
                }
                sp.getServer().runOnServer(server -> SS_REDS = com.beckytidus.girlfriendmod.city.StreetTraffic.ranReds);
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(45);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(10);
                String ssRan = sp.getServer().computeOnServer(server -> "ranReds+" + (com.beckytidus.girlfriendmod.city.StreetTraffic.ranReds - SS_REDS) + " last=" + com.beckytidus.girlfriendmod.city.StreetTraffic.lastViolation);
                // the suburbs: stop signs
                String ssSub = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.stopRiding();
                    if (MK_CAR != null) MK_CAR.discard();
                    com.beckytidus.girlfriendmod.city.StreetTraffic.enabled = true;
                    com.beckytidus.girlfriendmod.city.Wanted.clear(pl, "test");
                    var o = buildDistrict(server, "suburbs");
                    if (o == null) return "notsaved";
                    com.beckytidus.girlfriendmod.city.StreetTraffic.forgetAll();
                    var lvl = server.overworld();
                    int jx = o.getX() + 76, jz = o.getZ() + 74, g = o.getY();
                    pl.teleportTo(lvl, jx + 0.5, g + 1, jz + 20.5, java.util.Set.of(), 180, 0, true);
                    com.beckytidus.girlfriendmod.city.StreetTraffic.signStops = 0;
                    com.beckytidus.girlfriendmod.city.StreetTraffic.signGoes = 0;
                    return "sign=" + bid(lvl, jx - 6, g + 3, jz - 6) + " line=" + bid(lvl, jx - 5, g, jz - 6);
                });
                ctx.waitTicks(600);
                String ssSubCars = sp.getServer().computeOnServer(server -> "signStops=" + com.beckytidus.girlfriendmod.city.StreetTraffic.signStops + " signGoes=" + com.beckytidus.girlfriendmod.city.StreetTraffic.signGoes);
                ctx.takeScreenshot("signals_stop_signs");
                // you roll through a stop sign
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "suburbs");
                    var pl = server.getPlayerList().getPlayers().get(0);
                    for (var c : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, pl.getBoundingBox().inflate(300), c -> c.isTraffic())) c.discard();
                    com.beckytidus.girlfriendmod.city.StreetTraffic.enabled = false;
                    double x = o.getX() + 76 - 24.5, z = o.getZ() + 74 + 3.0;
                    pl.teleportTo(lvl, x, o.getY() + 1, z, java.util.Set.of(), -90, 0, true);
                });
                rideNew(ctx, sp, com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, -90);
                sp.getServer().runOnServer(server -> SS_REDS = com.beckytidus.girlfriendmod.city.StreetTraffic.ranStops);
                ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(45);
                ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                ctx.waitTicks(10);
                String ssRolled = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    String r = "ranStops+" + (com.beckytidus.girlfriendmod.city.StreetTraffic.ranStops - SS_REDS);
                    pl.stopRiding();
                    if (MK_CAR != null) MK_CAR.discard();
                    com.beckytidus.girlfriendmod.city.StreetTraffic.enabled = true;
                    com.beckytidus.girlfriendmod.city.Wanted.clear(pl, "test");
                    return r;
                });
                boolean ssOk = ssHw.equals("pole=gray_concrete arm=gray_concrete") && ssLamp.endsWith("lit=1") && !ssCars.contains("spawned=0") && !ssCars.endsWith("redStops=0")
                    && ssRan.startsWith("ranReds+1") && ssSub.equals("sign=red_concrete line=white_concrete") && !ssSubCars.contains("signStops=0") && !ssSubCars.contains("signGoes=0")
                    && ssRolled.equals("ranStops+1");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK street_signals {} {} | {} | {} | {} {} | {} {}", ssHw, ssLamp, ssCars, ssRan, ssSub, ssSubCars, ssRolled, ssOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(ssView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the industrial park and the farmland
            if (TestPlan.want("industry_farms")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int ifView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String ifInd = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "industrial");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    return "warehouse=" + bid(lvl, x0 + 17, g + 5, z0 + 40) + " rack=" + bid(lvl, x0 + 21, g + 3, z0 + 48) + " container=" + bid(lvl, x0 + 144, g + 1, z0 + 19)
                        + " crane=" + bid(lvl, x0 + 160, g + 10, z0 + 16) + " chimneySmoke=" + bid(lvl, x0 + 349, g + 46, z0 + 25) + " tank=" + bid(lvl, x0 + 35 + 9, g + 5, z0 + 142)
                        + " police=" + bid(lvl, x0 + 164, g + 1, z0 + 134) + " fire=" + bid(lvl, x0 + 287, g + 1, z0 + 138) + " hospitalPad=" + bid(lvl, x0 + 192 + 9, g + 28, z0 + 251)
                        + " waterTower=" + bid(lvl, x0 + 43, g + 30, z0 + 260 - 7) + " diner=" + bid(lvl, x0 + 333, g + 1, z0 + 231) + " parked=" + com.beckytidus.girlfriendmod.city.Industrial.parked;
                });
                var ifO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "industrial"));
                if (ifO != null) {
                    shot(ctx, sp, ifO, new double[]{60, 6, 4, 180, 5, 60, 4}, "industrial_warehouse");
                    shot(ctx, sp, ifO, new double[]{190, 8, 110, 180, 10, 190, 110}, "industrial_containers");
                    shot(ctx, sp, ifO, new double[]{300, 9, 4, 0, 6, 300, 4}, "industrial_factory");
                    shot(ctx, sp, ifO, new double[]{60, 12, 212, 30, 4, 60, 212}, "industrial_water_tower");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                String ifFarm = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "farmland");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    return "barn=" + bid(lvl, x0 + 14, g + 3, z0 + 14) + " silo=" + bid(lvl, x0 + 49, g + 10, z0 + 20) + " wheat=" + bid(lvl, x0 + 9, g + 1, z0 + 113)
                        + " channel=" + bid(lvl, x0 + 12, g, z0 + 120) + " solar=" + bid(lvl, x0 + 178, g + 1, z0 + 120) + " turbine=" + bid(lvl, x0 + 372, g + 40, z0 + 28)
                        + " stopSign=" + bid(lvl, x0 + 154, g + 3, z0 + 94) + " store=" + bid(lvl, x0 + 20, g + 1, z0 + 318) + " church=" + bid(lvl, x0 + 298, g + 34, z0 + 314)
                        + " animals=" + com.beckytidus.girlfriendmod.city.Farmland.animals + " tractors=" + com.beckytidus.girlfriendmod.city.Farmland.tractors;
                });
                var ifF = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "farmland"));
                if (ifF != null) {
                    shot(ctx, sp, ifF, new double[]{60, 8, 104, 180, 8, 60, 104}, "farm_barn");
                    shot(ctx, sp, ifF, new double[]{40, 6, 104, 0, 25, 40, 104}, "farm_fields");
                    shot(ctx, sp, ifF, new double[]{250, 6, 104, 0, 20, 250, 104}, "farm_solar");
                    shot(ctx, sp, ifF, look(400, 30, 88, 372, 47, 32), "farm_wind"); // (the first turbine's hub, from the south-east)
                    shot(ctx, sp, ifF, new double[]{100, 4, 306, 0, -6, 100, 306}, "farm_town");
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                }
                boolean ifOk = ifInd.contains("warehouse=gray_concrete") && ifInd.contains("rack=orange_concrete") && ifInd.matches(".*container=[a-z_]+_(concrete|terracotta).*")
                    && ifInd.contains("crane=yellow_concrete") && ifInd.contains("chimneySmoke=campfire") && ifInd.contains("tank=white_concrete") && ifInd.contains("police=white_concrete")
                    && ifInd.contains("fire=bricks") && ifInd.contains("hospitalPad=yellow_concrete") && ifInd.contains("waterTower=light_blue_concrete") && ifInd.contains("diner=red_concrete")
                    && !ifInd.matches(".*parked=[0-9]$")
                    && ifFarm.contains("barn=white_concrete") && ifFarm.contains("silo=white_terracotta") && ifFarm.contains("wheat=wheat") && ifFarm.contains("channel=water")
                    && ifFarm.contains("solar=daylight_detector") && ifFarm.contains("turbine=white_concrete") && ifFarm.contains("stopSign=red_concrete") && ifFarm.contains("store=bricks")
                    && ifFarm.contains("church=gold_block") && !ifFarm.matches(".*animals=[0-9] .*") && ifFarm.endsWith("tractors=4");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK industry_farms {} | {} {}", ifInd, ifFarm, ifOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(ifView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the hospital heals you, the police station takes your stars (and a fine), the fire station puts you out
            // what she talks about: the new places and sports (topics_city), and "good boy"
            if (TestPlan.want("city_talk")) {
                String ctRes = sp.getServer().computeOnServer(server -> {
                    String[][] cases = {{"wanna go ice skating", "ice_skating"}, {"lets go to the luxe mall", "mall"}, {"i scored a touchdown", "american_football"},
                        {"the semi truck is huge", "semi_truck"}, {"i stopped at the stop sign", "traffic"}, {"am i a good boy", "good_boy"},
                        {"i want to shoot hoops", "basketball"}, {"lets drive the tractor", "tractor"}, {"i hurt myself", "self_harm"}, {"my phone died", "phone_dead"}};
                    StringBuilder sb = new StringBuilder();
                    int bad = 0;
                    for (String[] c : cases) {
                        String got = com.beckytidus.girlfriendmod.talk.Topics.match(com.beckytidus.girlfriendmod.talk.Understand.normalise(c[0]));
                        if (!got.equals(c[1])) {
                            bad++;
                            sb.append(c[0]).append("->").append(got).append(' ');
                        }
                    }
                    int lines = 0;
                    for (String k : new String[]{"mall", "gifts", "dealership", "soccer", "basketball", "hockey", "ice_skating", "baseball", "american_football", "tennis", "volleyball", "swimming",
                        "running", "archery", "skate_park", "sports_park", "phone_theme", "industrial", "semi_truck", "farm", "tractor", "renewables", "traffic", "hospital", "police", "firefighters", "good_boy"})
                        lines += com.beckytidus.girlfriendmod.talk.Bank.get("topic." + k).size();
                    return "bad=" + bad + " " + sb + "lines=" + lines + " topics=" + com.beckytidus.girlfriendmod.talk.Topics.count();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_talk {} {}", ctRes, ctRes.startsWith("bad=0 ") && Integer.parseInt(ctRes.replaceAll(".*lines=(\\d+).*", "$1")) >= 220 ? "PASS" : "FAIL");
            }
            // the Luxe mall: boutiques with bells, buying for her (she's shy about it), the phone store's themes, the dealership
            if (TestPlan.want("luxe_mall")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int lmView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String lmBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "mall");
                    if (o == null) return "notsaved";
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    com.beckytidus.girlfriendmod.shop.ShopServer.forgetAll();
                    return "bell=" + bid(lvl, x0 + 33, g + 2, z0 + 28) + " fountain=" + bid(lvl, x0 + 132, g + 1, z0 + 77) + " escalator=" + bid(lvl, x0 + 99, g + 1, z0 + 62)
                        + " deskBell=" + bid(lvl, x0 + 290, g + 2, z0 + 28) + " counters=" + com.beckytidus.girlfriendmod.shop.ShopServer.counters(server).size()
                        + " cars=" + com.beckytidus.girlfriendmod.city.LuxeMall.parked;
                });
                var lmO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "mall"));
                String lmShop = "", lmBuy = "", lmOnline = "";
                if (lmO != null) {
                    shot(ctx, sp, lmO, new double[]{141, 5, 4, 0, -6, 141, 4}, "mall_outside");
                    shot(ctx, sp, lmO, new double[]{62, 12, 60, -78, 22, 70, 62}, "mall_atrium");
                    shot(ctx, sp, lmO, new double[]{40, 3, 53, 180, 4, 40, 53}, "mall_shopfronts");
                    shot(ctx, sp, lmO, new double[]{272, 9, 128, 180, 22, 272, 124}, "mall_dealership_lot");
                    lmBuilt += ctx.computeOnClient(mc -> {
                        int seen = 0;
                        String first = "";
                        for (var e : mc.level.entitiesForRendering()) if (e instanceof com.beckytidus.girlfriendmod.entity.CarEntity && e.getX() - lmO.getX() > 245 && e.getZ() - lmO.getZ() > 60 && e.getZ() - lmO.getZ() < 140) {
                            seen++;
                            if (first.isEmpty()) first = String.format(java.util.Locale.ROOT, "%.1f,%.1f,%.1f", e.getX() - lmO.getX(), e.getY() - lmO.getY(), e.getZ() - lmO.getZ());
                        }
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF LOT first car at {}", first);
                        return " lotSeen=" + seen;
                    });
                    ctx.runOnClient(mc -> restore(mc));
                    // into the jeweller's: ring the bell, the shop opens
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        pl.teleportTo(lvl, lmO.getX() + 33.5, lmO.getY() + 1, lmO.getZ() + 31.5, java.util.Set.of(), 180, 20, true);
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) pl.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                        pl.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 64));
                        pl.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 36));
                    });
                    ctx.waitTicks(30);
                    lmShop = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        var bell = new net.minecraft.core.BlockPos(lmO.getX() + 33, lmO.getY() + 2, lmO.getZ() + 28);
                        var r = net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(pl, lvl, net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bell), net.minecraft.core.Direction.SOUTH, bell, false));
                        return "store=" + com.beckytidus.girlfriendmod.shop.ShopServer.storeAt(server, pl.blockPosition()) + " ring=" + (r instanceof net.minecraft.world.InteractionResult.Success ? "SUCCESS" : r.toString());
                    });
                    ctx.waitTicks(15);
                    lmShop += ctx.computeOnClient(mc -> " screen=" + (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.phone.ShopScreen)
                        + " lumiere=" + com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.contains("Lumière"));
                    ctx.takeScreenshot("mall_shop_screen");
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    // for her: a necklace, then a dress; she's flustered, then wears it
                    lmBuy = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = liveGirl(server, pl);
                        g.teleportTo(pl.getX() + 1.5, pl.getY(), pl.getZ());
                        String before = g.getClothesSignature();
                        String r1 = com.beckytidus.girlfriendmod.shop.ShopServer.buy(pl, "jewelry", "item:girlfriend-mod:gold_necklace:1", true, false);
                        String shy = com.beckytidus.girlfriendmod.shop.ShopServer.lastShy;
                        var dress = com.beckytidus.girlfriendmod.shop.Shop.catalog("fashion").stream().filter(l -> {
                            var d = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothes().get(l.key().split(":")[1]);
                            return d != null && !d.hasTag("sleep") && !d.hasTag("swim");
                        }).findFirst().orElseThrow();
                        String r2 = com.beckytidus.girlfriendmod.shop.ShopServer.buy(pl, "fashion", dress.key(), true, true);
                        String tmpl = dress.key().split(":")[1];
                        String r3 = com.beckytidus.girlfriendmod.shop.ShopServer.buy(pl, "cars", "keys:girlfriend-mod:sports_car_keys:red", false, false);
                        return "r1=" + r1.startsWith("🎁") + " shy=" + !shy.isEmpty() + " r2=" + r2.startsWith("🎁") + " wearing=" + g.getClothesSignature().contains(tmpl)
                            + " changed=" + !before.equals(g.getClothesSignature()) + " notAtDealer=" + r3.startsWith("You're not at") + " emeralds=" + com.beckytidus.girlfriendmod.shop.ShopServer.emeralds(pl)
                            + " price=" + (11 + dress.price() + com.beckytidus.girlfriendmod.shop.ShopServer.ONLINE_FEE);
                    });
                    ctx.waitTicks(40);
                    ctx.takeScreenshot("mall_gift_reaction");
                    // online: a phone theme (it reaches your phone), and too dear
                    lmOnline = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        String t = com.beckytidus.girlfriendmod.shop.ShopServer.buy(pl, "phones", "theme:Ocean", false, true);
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) pl.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                        String poor = com.beckytidus.girlfriendmod.shop.ShopServer.buy(pl, "jewelry", "item:girlfriend-mod:gold_diamond_ring:1", false, true);
                        return "theme=" + t.contains("Ocean") + " poor=" + poor.startsWith("You need");
                    });
                    ctx.waitTicks(10);
                    lmOnline += ctx.computeOnClient(mc -> " phoneTheme=" + com.beckytidus.girlfriendmod.client.phone.PhoneData.theme()
                        + " accent=" + Integer.toHexString(com.beckytidus.girlfriendmod.client.phone.PhoneData.accent()));
                }
                boolean lmOk = lmBuilt.matches("bell=bell fountain=water escalator=quartz_stairs deskBell=bell counters=39 cars=\\d+ lotSeen=\\d+") && !lmBuilt.matches(".*cars=[0-3]?\\d .*")
                    && !lmBuilt.matches(".*lotSeen=[0-9]$") && !lmBuilt.matches(".*lotSeen=[0-1][0-9]$")
                    && lmShop.equals("store=jewelry ring=SUCCESS screen=true lumiere=true")
                    && lmBuy.matches("r1=true shy=true r2=true wearing=true changed=true notAtDealer=true emeralds=(\\d+) price=(\\d+)")
                    && Integer.parseInt(lmBuy.replaceAll(".*emeralds=(\\d+).*", "$1")) == 100 - Integer.parseInt(lmBuy.replaceAll(".*price=(\\d+).*", "$1"))
                    && lmOnline.equals("theme=true poor=true phoneTheme=Ocean accent=ff58c8f0");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK luxe_mall {} | {} | {} | {} {}", lmBuilt, lmShop, lmBuy, lmOnline, lmOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(lmView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the phone: the Apps page, the Themes app, the Shop app's list of stores
            if (TestPlan.want("phone_apps")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.phone.PhoneData.setTheme("Rose");
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.phone.PhoneAppsScreen(new com.beckytidus.girlfriendmod.client.phone.PhoneScreen()));
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("phone_apps");
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.phone.PhoneData.setTheme("Midnight");
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.phone.PhoneAppsScreen(null, "Themes"));
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("phone_themes_midnight");
                String paTheme = ctx.computeOnClient(mc -> "midnight=" + Integer.toHexString(com.beckytidus.girlfriendmod.client.phone.PhoneData.accent()) + " owns=" + com.beckytidus.girlfriendmod.client.phone.PhoneData.ownsTheme("Midnight"));
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.phone.ShopScreen.data = "";
                    mc.player.connection.sendCommand("girlfriend shop");
                });
                ctx.waitTicks(20);
                String paShop = ctx.computeOnClient(mc -> "screen=" + (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.phone.ShopScreen)
                    + " stores=" + (com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.split("\n").length - 1));
                ctx.takeScreenshot("phone_shop_app");
                ctx.runOnClient(mc -> mc.player.connection.sendCommand("girlfriend shop open fashion"));
                ctx.waitTicks(20);
                String paFashion = ctx.computeOnClient(mc -> "fashion=" + com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.startsWith("fashion\t") + " online=" + com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.split("\n")[0].endsWith("\t1"));
                ctx.takeScreenshot("phone_shop_fashion");
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.phone.PhoneData.setTheme("Rose");
                });
                boolean paOk = paTheme.equals("midnight=ff8a9bff owns=true") && paShop.equals("screen=true stores=8") && paFashion.equals("fashion=true online=true");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK phone_apps {} | {} | {} {}", paTheme, paShop, paFashion, paOk ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> SceneStage.stop(server));
                ctx.waitTicks(10);
            }
            // the sports park: real-size fields, scoring in every sport, a lap, a length, archery, skating with her
            if (TestPlan.want("sports_park")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int spView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(12);
                    return v;
                });
                String spBuilt = sp.getServer().computeOnServer(server -> {
                    var o = buildDistrict(server, "sports");
                    if (o == null) return "notsaved";
                    com.beckytidus.girlfriendmod.city.Sports.forgetAll();
                    var lvl = server.overworld();
                    int x0 = o.getX(), g = o.getY(), z0 = o.getZ();
                    return "line=" + bid(lvl, x0 + 68, g, z0 + 80) + " bar=" + bid(lvl, x0 + 68, g + 3, z0 + 80) + " track=" + bid(lvl, x0 + 120, g, z0 + 120)
                        + " ice=" + bid(lvl, x0 + 200, g, z0 + 190) + " pool=" + bid(lvl, x0 + 50, g, z0 + 185) + " endzone=" + bid(lvl, x0 + 243, g, z0 + 34)
                        + " rim=" + bid(lvl, x0 + 498, g + 3, z0 + 31) + " target=" + bid(lvl, x0 + 422, g + 2, z0 + 180) + " targets=" + com.beckytidus.girlfriendmod.city.SportsPark.targets(o).size();
                });
                var spO = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Districts.origin(server, "sports"));
                StringBuilder spScores = new StringBuilder();
                String spLap = "", spSwim = "", spArch = "", spSkate = "";
                if (spO != null) {
                    shot(ctx, sp, spO, new double[]{120, 40, 172, 180, 32, 120, 150}, "sports_stadium");
                    shot(ctx, sp, spO, look(294, 34, 104, 294, 0, 48), "sports_football"); // (high: over the stand along the field)
                    shot(ctx, sp, spO, new double[]{362, 12, 140, -135, 14, 366, 136}, "sports_baseball");
                    shot(ctx, sp, spO, new double[]{520, 16, 74, 180, 30, 520, 70}, "sports_courts");
                    shot(ctx, sp, spO, new double[]{80, 10, 210, 180, 25, 80, 206}, "sports_pools");
                    ctx.runOnClient(mc -> restore(mc));
                    // one ball into each kind of goal
                    int[] spPick = {0, 2, 10, 12, 14};
                    for (int pi : spPick) {
                        sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var t = com.beckytidus.girlfriendmod.city.SportsPark.targets(spO).get(pi);
                            var c = t.box().getCenter();
                            pl.teleportTo(server.overworld(), c.x + (t.downward() ? 4 : 10), spO.getY() + 1, c.z + 3, java.util.Set.of(), 90, 0, true);
                        });
                        ctx.waitTicks(25);
                        int spBefore = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sports.goals);
                        sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var lvl = server.overworld();
                            var t = com.beckytidus.girlfriendmod.city.SportsPark.targets(spO).get(pi);
                            var c = t.box().getCenter();
                            var ball = net.minecraft.world.entity.EntityTypes.SNOWBALL.create(lvl, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                            ball.setOwner(pl);
                            if (t.downward()) {
                                ball.setPos(c.x, c.y + 2.5, c.z);
                                ball.setDeltaMovement(0, -0.5, 0);
                            } else {
                                ball.setPos(c.x + 5, Math.min(c.y + 0.3, t.box().maxY - 0.75), c.z);
                                ball.setDeltaMovement(-0.9, 0.1, 0);
                            }
                            lvl.addFreshEntity(ball);
                        });
                        ctx.waitTicks(20);
                        String got = sp.getServer().computeOnServer(server -> {
                            var t = com.beckytidus.girlfriendmod.city.SportsPark.targets(spO).get(pi);
                            return t.sport() + "=" + (com.beckytidus.girlfriendmod.city.Sports.goals - spBefore);
                        });
                        spScores.append(got).append(' ');
                    }
                    // a lap of the track (start, the far straight, the line again, a little over 10 seconds later)
                    double fxL = com.beckytidus.girlfriendmod.city.SportsPark.SCX + Math.floor(com.beckytidus.girlfriendmod.city.SportsPark.TRACK_L) + 0.5;
                    double[][] spRun = {{fxL - 1.5, 121}, {fxL + 1.0, 121}, {121.5, 39}, {119.5, 39}};
                    for (int k = 0; k < spRun.length; k++) {
                        double[] at = spRun[k];
                        sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + at[0], spO.getY() + 1, spO.getZ() + at[1], java.util.Set.of(), -90, 0, true));
                        ctx.waitTicks(k == 1 ? 120 : 8);
                    }
                    ctx.waitTicks(120);
                    for (double[] at : new double[][]{{fxL - 1.5, 121}, {fxL + 1.0, 121}}) {
                        sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + at[0], spO.getY() + 1, spO.getZ() + at[1], java.util.Set.of(), -90, 0, true));
                        ctx.waitTicks(8);
                    }
                    spLap = sp.getServer().computeOnServer(server -> "laps=" + com.beckytidus.girlfriendmod.city.Sports.card(server.getPlayerList().getPlayers().get(0)).laps);
                    // a length of the pool
                    int pz = com.beckytidus.girlfriendmod.city.SportsPark.POOL_Z + 10, px = com.beckytidus.girlfriendmod.city.SportsPark.POOL_X;
                    sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + px + 0.7, spO.getY() - 1, spO.getZ() + pz + 0.5, java.util.Set.of(), -90, 0, true));
                    ctx.waitTicks(20);
                    sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + px + 25.5, spO.getY() - 1, spO.getZ() + pz + 0.5, java.util.Set.of(), -90, 0, true));
                    ctx.waitTicks(80);
                    sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + px + 49.3, spO.getY() - 1, spO.getZ() + pz + 0.5, java.util.Set.of(), -90, 0, true));
                    ctx.waitTicks(10);
                    spSwim = sp.getServer().computeOnServer(server -> "lengths=" + com.beckytidus.girlfriendmod.city.Sports.card(server.getPlayerList().getPlayers().get(0)).lengths);
                    // archery: the bell for a bow, an arrow into the 18 m target
                    int ax = com.beckytidus.girlfriendmod.city.SportsPark.ARCH_X, az = com.beckytidus.girlfriendmod.city.SportsPark.ARCH_Z0;
                    sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), spO.getX() + ax - 1.5, spO.getY() + 1, spO.getZ() + az + 4.5, java.util.Set.of(), -90, 0, true));
                    ctx.waitTicks(25);
                    spArch = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        boolean kit = com.beckytidus.girlfriendmod.city.Sports.bell(pl, new net.minecraft.core.BlockPos(spO.getX() + ax - 3, spO.getY() + 2, spO.getZ() + az + 23));
                        var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(lvl, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                        arrow.setOwner(pl);
                        arrow.setPos(spO.getX() + ax + 14.5, spO.getY() + 2.5, spO.getZ() + az + 4.5);
                        arrow.setDeltaMovement(1.2, 0.02, 0);
                        lvl.addFreshEntity(arrow);
                        return "kit=" + kit + " bow=" + pl.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
                    });
                    ctx.waitTicks(40);
                    spArch += sp.getServer().computeOnServer(server -> " archery=" + com.beckytidus.girlfriendmod.city.Sports.card(server.getPlayerList().getPlayers().get(0)).archery);
                    // skating: onto the ice, and she takes your hand
                    int rx = com.beckytidus.girlfriendmod.city.SportsPark.RINK_X0, rz = com.beckytidus.girlfriendmod.city.SportsPark.RINK_Z0;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.teleportTo(server.overworld(), spO.getX() + rx + 30.5, spO.getY() + 1, spO.getZ() + rz + 15.5, java.util.Set.of(), -90, 0, true);
                    });
                    ctx.waitTicks(20);
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = liveGirl(server, pl);
                        com.beckytidus.girlfriendmod.interaction.Closeness.stop(g, pl, false);
                        g.teleportTo(pl.getX(), pl.getY(), pl.getZ() + 1.5);
                        com.beckytidus.girlfriendmod.city.Sports.card(pl).onIce = false;
                    });
                    ctx.waitTicks(20);
                    spSkate = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = liveGirl(server, pl);
                        return "onIce=" + g.getCloseness();
                    });
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(spO.getX() + rx + 24, spO.getY() + 4, spO.getZ() + rz + 22);
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = -130;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 18;
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    });
                    ctx.waitTicks(30);
                    ctx.takeScreenshot("sports_skating");
                    ctx.runOnClient(mc -> restore(mc));
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.teleportTo(server.overworld(), spO.getX() + rx + 30.5, spO.getY() + 1, spO.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.RINK_Z1 + 2.5, java.util.Set.of(), -90, 0, true);
                        liveGirl(server, pl).teleportTo(pl.getX() + 1, pl.getY(), pl.getZ());
                    });
                    ctx.waitTicks(10);
                    spSkate += sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = liveGirl(server, pl);
                        String r = " offIce=" + g.getCloseness();
                        com.beckytidus.girlfriendmod.interaction.Closeness.stop(g, pl, false);
                        return r;
                    });
                }
                String spOut = spScores.toString().trim();
                boolean spOk = spBuilt.equals("line=white_concrete bar=white_concrete track=red_terracotta ice=ice pool=water endzone=blue_concrete rim=acacia_slab target=target targets=15")
                    && spOut.equals("soccer=1 basketball=1 hockey=1 football=1 baseball=1") && spLap.equals("laps=1") && spSwim.equals("lengths=1")
                    && spArch.equals("kit=true bow=true archery=5") && spSkate.equals("onIce=4 offIce=1");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK sports_park {} | {} | {} {} | {} | {} {}", spBuilt, spOut, spLap, spSwim, spArch, spSkate, spOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(spView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the World Tour: every mini city built, every landmark standing, every photo spot's postcard taken (the first
            // by walking up to the camera and right-clicking its bell), and every postcard looked at by the report
            if (TestPlan.want("world_tour")) {
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                // the stage stays loaded while we're away (she waits there while each city is built)
                sp.getServer().runOnServer(server -> server.overworld().setChunkForced(0, 0, true));
                int cityN = com.beckytidus.girlfriendmod.city.WorldTour.CITIES.size();
                int photosOk = 0, photosAll = 0;
                boolean realDone = false;
                for (int ci = 0; ci < cityN; ci++) {
                    var city = com.beckytidus.girlfriendmod.city.WorldTour.CITIES.get(ci);
                    String cid = city.id();
                    if (!TestPlan.tourOnly().isEmpty() && !TestPlan.tourOnly().contains(cid)) continue;
                    long t0 = System.currentTimeMillis();
                    // she waits on the stage (always loaded) while the next city goes up: if she were called along to a
                    // place that isn't loaded yet, she'd be stored away in it and out of reach
                    sp.getServer().runOnServer(server -> {
                        var her = SceneStage.girl();
                        if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    });
                    ctx.waitTicks(5);
                    var o = sp.getServer().computeOnServer(server -> {
                        var have = com.beckytidus.girlfriendmod.city.Districts.origin(server, cid);
                        return have != null ? have : buildDistrict(server, cid);
                    });
                    if (o == null) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_{} not built FAIL", cid);
                        continue;
                    }
                    // what's there, on the server: each spot's square, tripod and bell, room to stand, and something at each landmark
                    String built = sp.getServer().computeOnServer(server -> {
                        var lvl = server.overworld();
                        int pads = 0, bells = 0, room = 0, marks = 0;
                        StringBuilder bad = new StringBuilder();
                        for (var at : com.beckytidus.girlfriendmod.city.Sightseeing.all(server)) {
                            if (!at.city().id().equals(cid)) continue;
                            var s = at.spot();
                            var pad = new net.minecraft.core.BlockPos(o.getX() + s.x(), at.y(), o.getZ() + s.z());
                            boolean p1 = lvl.getBlockState(pad).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK);
                            boolean b1 = lvl.getBlockState(at.bell()).is(net.minecraft.world.level.block.Blocks.BELL);
                            boolean r1 = lvl.getBlockState(pad.above()).isAir() && lvl.getBlockState(pad.above(2)).isAir();
                            int m = 0;
                            for (int dx = -30; dx <= 30; dx += 2) for (int dz = -30; dz <= 30; dz += 2) for (int y = 0; y <= 120; y++) {
                                var q = new net.minecraft.core.BlockPos(o.getX() + s.lx() + dx, o.getY() + y, o.getZ() + s.lz() + dz);
                                var st = lvl.getBlockState(q);
                                if (!st.isAir() && (y > 0 || !st.getFluidState().isEmpty())) m++;
                            }
                            boolean l1 = m > 4;
                            if (p1) pads++;
                            if (b1) bells++;
                            if (r1) room++;
                            if (l1) marks++;
                            if (!(p1 && b1 && r1 && l1)) bad.append(" [").append(s.name()).append(p1 ? "" : " no-square").append(b1 ? "" : " no-bell").append(r1 ? "" : " no-room").append(l1 ? "" : " no-landmark").append("]");
                        }
                        return pads + "/" + bells + "/" + room + "/" + marks + bad;
                    });
                    int n = city.spots().size();
                    boolean allThere = built.startsWith(n + "/" + n + "/" + n + "/" + n);
                    // the landmarks themselves: every mark standing (the top of the Eiffel Tower, the Taj Mahal's finial...)
                    var marks = com.beckytidus.girlfriendmod.city.WorldTour.marks(cid);
                    String marksServer = sp.getServer().computeOnServer(server -> {
                        StringBuilder miss = new StringBuilder();
                        for (var mk : marks) if (!hasMark(server.overworld(), o, mk)) miss.append(" [").append(mk.what()).append("]");
                        return miss.toString();
                    });
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_{}_landmarks {} marks, missing:{} {}", cid, marks.size(), marksServer.isEmpty() ? " none" : marksServer,
                        marksServer.isEmpty() && !marks.isEmpty() ? "PASS" : "FAIL");
                    java.util.Set<String> seenOk = new java.util.HashSet<>(), seenBad = new java.util.HashSet<>();
                    // the whole city held loaded while you tour it, so she's never stored away with ground you've left
                    sp.getServer().runOnServer(server -> {
                        for (int cx = o.getX() >> 4; cx <= (o.getX() + city.w()) >> 4; cx++) for (int cz = o.getZ() >> 4; cz <= (o.getZ() + city.d()) >> 4; cz++) server.overworld().setChunkForced(cx, cz, true);
                    });
                    ctx.waitTicks(60);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_{} squares/bells/room/landmarks={} of {} built in {}s {}", cid, built, n, (System.currentTimeMillis() - t0) / 1000, allThere ? "PASS" : "FAIL");
                    StringBuilder cityBad = new StringBuilder();
                    int cityOk = 0;
                    for (int si = 0; si < n; si++) {
                        var spot = city.spots().get(si);
                        int idx = si;
                        // walk up to the spot (so the world round it is drawn, as it would be for you)
                        // she comes with you (as she'd walk along with you); the whole city is held loaded while you tour it
                        sp.getServer().runOnServer(server -> {
                            var at = com.beckytidus.girlfriendmod.city.Sightseeing.all(server).stream().filter(a -> a.city().id().equals(cid)).toList().get(idx);
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var bell = at.bell();
                            // (the girl of yours nearest you: the one at the last spot with you)
                            GirlFriendEntity her = null;
                            for (var g : server.overworld().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(256),
                                g -> !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && !g.isRemoved() && pl.getUUID().equals(g.getOwnerUUID())))
                                if (her == null || g.distanceToSqr(pl) < her.distanceToSqr(pl)) her = g;
                            if (her == null) her = SceneStage.girl();
                            if (her != null && !her.isRemoved()) {
                                her.stopRiding();
                                her.teleportTo(at.stand().x, at.stand().y, at.stand().z);
                            }
                            pl.teleportTo(server.overworld(), bell.getX() + 0.5, at.y() + 1, bell.getZ() + 0.5, java.util.Set.of(), at.spot().yaw() + 180, 0, true);
                        });
                        settle(ctx, 20, 240);
                        // (if she was stored away with the ground she stood on, she's back once it's loaded: wait for her)
                        for (int w = 0; w < 100 && sp.getServer().computeOnServer(server -> SceneStage.girl() == null || SceneStage.girl().isRemoved()); w += 5) ctx.waitTicks(5);
                        // the test's girl can be left behind in ground that was let go (the test jumps across the world in a
                        // way you never would): if no girl of yours is anywhere near, a new one comes, as from a Summoner
                        String came = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var lvl = server.overworld();
                            boolean near = !lvl.getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(200),
                                g -> !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && pl.getUUID().equals(g.getOwnerUUID())).isEmpty();
                            if (near) return "";
                            var g = com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem.summon(lvl, pl);
                            return g == null ? "summon failed" : "summoned a new one";
                        });
                        if (!came.isEmpty()) {
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour her: {}", came);
                            ctx.waitTicks(30); // (she's on her way: a moment for her to arrive)
                        }
                        // one girl of yours here, never two: the one left behind in ground that was let go can come back
                        // when it loads again, beside the new one, and wander into the picture (it once stood in front of
                        // the lens with its back to it)
                        String extra = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            var at = com.beckytidus.girlfriendmod.city.Sightseeing.all(server).stream().filter(a -> a.city().id().equals(cid)).toList().get(idx);
                            var mine = server.overworld().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(256),
                                g -> !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && !g.isRemoved() && pl.getUUID().equals(g.getOwnerUUID()));
                            if (mine.size() < 2) return "";
                            // (the stage's own girl if she's here, else the one nearest her spot)
                            GirlFriendEntity keep = SceneStage.girl() != null && mine.contains(SceneStage.girl()) ? SceneStage.girl() : null;
                            if (keep == null) for (var g : mine) if (keep == null || g.distanceToSqr(at.stand()) < keep.distanceToSqr(at.stand())) keep = g;
                            int sent = 0;
                            for (var g : mine) if (g != keep) {
                                g.discard();
                                sent++;
                            }
                            if (keep != null) keep.teleportTo(at.stand().x, at.stand().y, at.stand().z);
                            return sent + " extra";
                        });
                        if (!extra.isEmpty()) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour her: {} girl(s) of yours sent away (one is enough)", extra);
                        // what your game shows: every mark in sight must be there on your side too (not just on the server)
                        ctx.runOnClient(mc -> {
                            for (var mk : marks) {
                                double dx = o.getX() + mk.x() - mc.player.getX(), dz = o.getZ() + mk.z() - mc.player.getZ();
                                if (Math.hypot(dx, dz) > 110) continue;
                                if (hasMark(mc.level, o, mk)) seenOk.add(mk.what());
                                else seenBad.add(mk.what());
                            }
                        });
                        // the landmark behind this spot: the same blocks in your game as on the server?
                        {
                            int lx = o.getX() + spot.lx(), lz = o.getZ() + spot.lz(), gy = o.getY();
                            int onServer = sp.getServer().computeOnServer(server -> countAround(server.overworld(), lx, gy, lz));
                            int onClient = ctx.computeOnClient(mc -> countAround(mc.level, lx, gy, lz));
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour landmark blocks {}/{}: server={} yours={}", cid, spot.name(), onServer, onClient);
                            // (only landmarks well inside how far your game loads the world: one 200 away is partly out of range for anyone)
                            double far = Math.hypot(spot.x() - spot.lx(), spot.z() - spot.lz());
                            if (far < 140 && onClient < onServer * 95 / 100) seenBad.add(spot.name() + " (yours " + onClient + " of " + onServer + " blocks)");
                        }
                        // (her too, now the ground here is loaded: she'd be lost in an unloaded chunk. Whichever girl of yours is
                        // here and really in the world: one moved in the same moment as you can be stored away with the ground and
                        // come back a little later, so wait for her, and if she doesn't, one comes as from a Summoner)
                        for (int tries = 0; tries < 3; tries++) {
                            String here = sp.getServer().computeOnServer(server -> {
                                var at = com.beckytidus.girlfriendmod.city.Sightseeing.all(server).stream().filter(a -> a.city().id().equals(cid)).toList().get(idx);
                                var pl = server.getPlayerList().getPlayers().get(0);
                                GirlFriendEntity her = null;
                                for (var g : server.overworld().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(256),
                                    g -> !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && !g.isRemoved() && pl.getUUID().equals(g.getOwnerUUID())))
                                    if (her == null || g.distanceToSqr(pl) < her.distanceToSqr(pl)) her = g;
                                if (her == null) return "none";
                                her.stopRiding();
                                her.teleportTo(at.stand().x + 1, at.stand().y, at.stand().z);
                                return "ok";
                            });
                            if (here.equals("ok")) {
                                // (and still here a moment later)
                                ctx.waitTicks(10);
                                boolean stays = sp.getServer().computeOnServer(server -> {
                                    var pl = server.getPlayerList().getPlayers().get(0);
                                    return !server.overworld().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(32),
                                        g -> !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && !g.isRemoved() && pl.getUUID().equals(g.getOwnerUUID())).isEmpty();
                                });
                                if (stays) break;
                            }
                            ctx.waitTicks(40);
                            if (tries == 1) {
                                String came2 = sp.getServer().computeOnServer(server -> {
                                    var g = com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem.summon(server.overworld(), server.getPlayerList().getPlayers().get(0));
                                    return g == null ? "summon failed" : "summoned a new one";
                                });
                                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour her (at the spot): {}", came2);
                                ctx.waitTicks(30);
                            }
                        }
                        ctx.waitTicks(3);
                        java.nio.file.Path before = com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last;
                        boolean real = !realDone;
                        if (real) {
                            // the first one like a player: step back from the tripod toward the square, look at the bell, right-click
                            double[] bellAt = sp.getServer().computeOnServer(server -> {
                                var at = com.beckytidus.girlfriendmod.city.Sightseeing.all(server).stream().filter(a -> a.city().id().equals(cid)).toList().get(idx);
                                var pl = server.getPlayerList().getPlayers().get(0);
                                var b = at.bell();
                                var toSpot = at.stand().subtract(b.getX() + 0.5, at.stand().y, b.getZ() + 0.5).normalize();
                                pl.teleportTo(server.overworld(), b.getX() + 0.5 + toSpot.x * 2.2, at.y() + 1, b.getZ() + 0.5 + toSpot.z * 2.2, java.util.Set.of(), 0, 0, true);
                                return new double[]{b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5};
                            });
                            ctx.waitTicks(10);
                            String looking = "";
                            for (int tries = 0; tries < 4 && !looking.equals("block:bell"); tries++) {
                                // (a moment for your game to catch up with where you are, then look again)
                                ctx.waitTicks(tries * 10);
                                aim(ctx, bellAt[0], bellAt[1], bellAt[2]);
                                looking = readyToClick(ctx, sp);
                                aim(ctx, bellAt[0], bellAt[1], bellAt[2]);
                                ctx.waitTicks(2);
                                looking = ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                                    ? "block:" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(bh.getBlockPos()).getBlock()).getPath()
                                    : "miss camera=" + (mc.getCameraEntity() == mc.player ? "you" : String.valueOf(mc.getCameraEntity())));
                            }
                            useKey(ctx);
                            realDone = true;
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour real ring: crosshair on {}", looking);
                        } else {
                            sp.getServer().runOnServer(server -> {
                                var at = com.beckytidus.girlfriendmod.city.Sightseeing.all(server).stream().filter(a -> a.city().id().equals(cid)).toList().get(idx);
                                com.beckytidus.girlfriendmod.city.Sightseeing.take(server.getPlayerList().getPlayers().get(0), at);
                            });
                        }
                        ctx.waitTicks(5);
                        // the lens's view of you two: nothing in the way (walls, trees, the tripod)
                        java.util.function.Function<Minecraft, String> lensCheck = mc -> {
                            if (!com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.busy()) return "no-photo";
                            Vec3 l = com.beckytidus.girlfriendmod.city.Sightseeing.lastCamera;
                            Vec3 a = com.beckytidus.girlfriendmod.city.Sightseeing.lastTarget;
                            if (l == null || a == null) return "no-lens";
                            Vec3 couple = a.subtract(0, com.beckytidus.girlfriendmod.city.Sightseeing.AIM_UP - 1.2, 0);
                            // (up to just short of the two of you: your own bodies don't count as in the way)
                            Vec3 near = couple.add(l.subtract(couple).normalize().scale(1.3));
                            double free = freeTo(mc, l, near), len = l.distanceTo(near);
                            return free >= len - 0.3 ? "clear" : String.format(java.util.Locale.ROOT, "blocked free=%.1f/%.1f", free, len);
                        };
                        String lens = ctx.computeOnClient(lensCheck::apply);
                        if (lens.startsWith("blocked")) {
                            // what's in the way: a block stays (a real fault), something passing (a bird, an animal) moves on
                            String what = ctx.computeOnClient(mc -> whatBlocks(mc, com.beckytidus.girlfriendmod.city.Sightseeing.lastCamera, com.beckytidus.girlfriendmod.city.Sightseeing.lastTarget));
                            ctx.waitTicks(10);
                            String again = ctx.computeOnClient(mc -> whatBlocks(mc, com.beckytidus.girlfriendmod.city.Sightseeing.lastCamera, com.beckytidus.girlfriendmod.city.Sightseeing.lastTarget));
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour lens blocked by {}; half a second later: {}", what, again);
                            if (what.startsWith("entity:") && again.equals("nothing")) lens = "clear";
                            else lens = lens + " by " + what;
                        }
                        // the picture is taken once everything in view is drawn: wait for it (and the file)
                        for (int w = 0; w < 2 * com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.MAX_WAIT + 20 && ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.busy()); w += 5)
                            ctx.waitTicks(5);
                        ctx.waitTicks(6);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour postcard waited {} ticks for the view (at the snap: {})", com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastWait,
                            com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastSnapState);
                        // with Sodium (his PC) the frame must have been finished when it was snapped (postcards of an
                        // empty square came out without it)
                        TOUR_SNAPS[0]++;
                        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium") && !com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastSnapState.contains("flawless=on"))
                            TOUR_SNAPS[1]++;
                        // and you two were on the spot in your game when it was snapped (postcards of an empty square:
                        // the game heard of the move after the picture)
                        if (!com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastSnapState.contains("inPlace=true")) TOUR_SNAPS[1]++;
                        // and every chunk had its light (an unlit chunk isn't drawn: half a landmark, nobody on the spot)
                        if (com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastSnapState.contains("light=waiting")
                            || !com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastSnapState.contains("unlitNear=0 ")) TOUR_SNAPS[1]++;
                        java.nio.file.Path card = com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last;
                        String rung = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sightseeing.lastRung());
                        boolean herIn = rung.contains("her=true");
                        if (!herIn) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF tour where is she: {}", (Object) sp.getServer().computeOnServer(server -> {
                            var her = SceneStage.girl();
                            var pl = server.getPlayerList().getPlayers().get(0);
                            if (her == null) return "no girl at all";
                            return String.format(java.util.Locale.ROOT, "removed=%s reason=%s at=%s you=%s dist=%.0f owner=%s mine=%s", her.isRemoved(), her.getRemovalReason(),
                                her.blockPosition().toShortString(), pl.blockPosition().toShortString(), Math.sqrt(her.distanceToSqr(pl)), her.getOwnerUUID(), pl.getUUID().equals(her.getOwnerUUID()));
                        }));
                        boolean saved = card != null && !card.equals(before) && java.nio.file.Files.exists(card)
                            && com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastCaption.contains(spot.name());
                        String slug = cid + "_" + (si + 1) + "_" + spot.name().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
                        if (saved && SHOTS_DIR != null) {
                            try {
                                java.nio.file.Files.copy(card, SHOTS_DIR.resolve("tour_" + slug + ".png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            } catch (Exception e) {
                                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF tour could not copy the postcard", e);
                            }
                        }
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CAM tour_{} {}", slug, lens);
                        if (TestPlan.debugRender() && si < 2) {
                            // through your own eyes (no picture camera), facing the landmark
                            ctx.runOnClient(mc -> {
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                                mc.options.setCameraType(CameraType.FIRST_PERSON);
                                double dx = o.getX() + spot.lx() + 0.5 - mc.player.getX(), dz = o.getZ() + spot.lz() + 0.5 - mc.player.getZ();
                                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                                mc.player.setXRot(-15);
                                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                            });
                            settle(ctx, 20, 200);
                            ctx.takeScreenshot("tour_" + slug + "_eyes");
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RENDER eyes {}", ctx.computeOnClient(com.beckytidus.girlfriendmod.client.extra.RenderReady::describe));
                        }
                        if (TestPlan.debugRender() && si < 3) {
                            ctx.runOnClient(mc -> {
                                Vec3 l = com.beckytidus.girlfriendmod.city.Sightseeing.lastCamera, a = com.beckytidus.girlfriendmod.city.Sightseeing.lastTarget;
                                Vec3 d = a.subtract(l);
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = l;
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
                                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                            });
                            ctx.waitTicks(5);
                            ctx.takeScreenshot("tour_" + slug + "_lens");
                            rebuiltShot(ctx, "tour_" + slug + "_lens");
                            ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                        }
                        boolean ok = saved && herIn && lens.equals("clear") && rung.startsWith(cid + "/" + spot.name());
                        photosAll++;
                        if (ok) {
                            photosOk++;
                            cityOk++;
                        } else cityBad.append(" [").append(spot.name()).append(saved ? "" : " no-postcard").append(herIn ? "" : " no-her").append(lens.equals("clear") ? "" : " lens-" + lens)
                            .append(rung.startsWith(cid + "/" + spot.name()) ? "" : " rang=" + rung).append(real ? " (by right-click)" : "").append("]");
                    }
                    sp.getServer().runOnServer(server -> {
                        for (int cx = o.getX() >> 4; cx <= (o.getX() + city.w()) >> 4; cx++) for (int cz = o.getZ() >> 4; cz <= (o.getZ() + city.d()) >> 4; cz++) server.overworld().setChunkForced(cx, cz, false);
                    });
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_{}_photos {}/{}{} {}", cid, cityOk, n, cityBad, cityOk == n ? "PASS" : "FAIL");
                    seenBad.removeAll(seenOk);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_{}_seen in your game: {} marks seen, missing on your side: {} {}", cid, seenOk.size(), seenBad.isEmpty() ? "none" : seenBad,
                        seenBad.isEmpty() && !seenOk.isEmpty() ? "PASS" : "FAIL");
                }
                // every block the landmarks asked for exists in this Minecraft (a wrong name quietly turns into stone)
                String unknown = String.join(",", new java.util.TreeSet<>(com.beckytidus.girlfriendmod.city.WorldTour.UNKNOWN));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_blocks_real unknown=[{}] {}", unknown, unknown.isEmpty() ? "PASS" : "FAIL");
                // the passport counts them all, and the menus list them
                String pass = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    int stamps = com.beckytidus.girlfriendmod.city.Sightseeing.stamps(pl).size();
                    String menu = com.beckytidus.girlfriendmod.city.WorldTour.menu(pl);
                    return stamps + " " + menu.split("\n").length + " " + (com.beckytidus.girlfriendmod.city.Districts.kind("paris") != null);
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_passport stamps/menuRows/kind={} photos={}/{} {}", pass, photosOk, photosAll,
                    pass.equals(photosAll + " " + cityN + " true") || pass.startsWith(photosOk + " " + cityN + " true") ? "PASS" : "FAIL");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_postcards_finished taken={} snappedUnfinishedOrEmpty={} sodium={} {}", TOUR_SNAPS[0], TOUR_SNAPS[1],
                    net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium"), TOUR_SNAPS[0] > 0 && TOUR_SNAPS[1] == 0 ? "PASS" : "FAIL");
                // the World Tour menu opens from the travel menu and lists every city
                ctx.runOnClient(mc -> mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.WorldTourScreen(null)));
                ctx.waitTicks(20);
                int tourButtons = ctx.computeOnClient(mc -> {
                    int k = 0;
                    if (mc.gui.screen() != null) for (var w : mc.gui.screen().children()) if (w instanceof net.minecraft.client.gui.components.AbstractWidget) k++;
                    return k;
                });
                ctx.runOnClient(mc -> {
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.takeScreenshot("ui_world_tour_menu");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK tour_menu buttons={} (cities {} + passport + close) {}", tourButtons, cityN, tourButtons >= cityN + 2 ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    server.overworld().setChunkForced(0, 0, false);
                });
            }
            // real keyboard and mouse: right-click a shop bell, click Buy with the mouse, type in chat, throw balls by
            // aiming and right-clicking, walk onto the ice (no shortcuts on the server side)
            if (TestPlan.want("real_input")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int riView = ctx.computeOnClient(mc -> {
                    int v = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(8);
                    return v;
                });
                var riMall = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "mall");
                    var pl = server.getPlayerList().getPlayers().get(0);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input start: mode={} mallThere={} counters={}", pl.gameMode.getGameModeForPlayer().getName(), o != null,
                        com.beckytidus.girlfriendmod.shop.ShopServer.counters(server).size());
                    return o != null ? o : buildDistrict(server, "mall");
                });
                StringBuilder riOut = new StringBuilder();
                if (riMall != null) {
                    // 1. the jeweller's bell, by looking at it and right-clicking
                    double[] bell = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) pl.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                        pl.getInventory().setItem(35, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 64)); // (a fixed slot: the test inventory can be full)
                        pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                        for (int dx = 30; dx <= 37; dx++) {
                            var at = new net.minecraft.core.BlockPos(riMall.getX() + dx, riMall.getY() + 2, riMall.getZ() + 28);
                            if (lvl.getBlockState(at).is(net.minecraft.world.level.block.Blocks.BELL)) {
                                pl.teleportTo(lvl, at.getX() + 0.5, riMall.getY() + 1, at.getZ() + 3.5, java.util.Set.of(), 180, 0, true);
                                return new double[]{at.getX() + 0.5, at.getY() + 0.45, at.getZ() + 0.5};
                            }
                        }
                        return null;
                    });
                    ctx.waitTicks(30);
                    if (bell != null) {
                        var bp = net.minecraft.core.BlockPos.containing(bell[0], bell[1], bell[2]);
                        String cliBell = ctx.computeOnClient(mc -> "game: block=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(bp).getBlock()).getPath()
                            + " chunk=" + mc.level.getChunkSource().hasChunk(bp.getX() >> 4, bp.getZ() >> 4) + String.format(java.util.Locale.ROOT, " you=%.0f,%.0f,%.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ())
                            + " screen=" + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()) + " vehicle=" + mc.player.getVehicle());
                        String srvBell = sp.getServer().computeOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            return String.format(java.util.Locale.ROOT, "server: you=%.0f,%.0f,%.0f vehicle=%s watching=%s", pl.getX(), pl.getY(), pl.getZ(), pl.getVehicle(),
                                server.overworld().getChunkSource().chunkMap.getPlayers(new net.minecraft.world.level.ChunkPos(bp.getX() >> 4, bp.getZ() >> 4), false).contains(pl));
                        });
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input bell at {}: {} | {}", bp.toShortString(), cliBell, srvBell);
                        aim(ctx, bell[0], bell[1], bell[2]);
                        String looking = readyToClick(ctx, sp);
                        aim(ctx, bell[0], bell[1], bell[2]);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input crosshair on {} before ringing", looking);
                        useKey(ctx);
                        ctx.waitTicks(15);
                        riOut.append("bellOpens=").append((Object) ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.phone.ShopScreen s && com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.startsWith("jewelry"))).append(' ');
                        // 2. click the first Buy button with the mouse
                        int emBefore = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.shop.ShopServer.emeralds(server.getPlayerList().getPlayers().get(0)));
                        double[] btn = ctx.computeOnClient(mc -> buttonCentre(mc, "◆"));
                        if (btn != null) {
                            ctx.getInput().setCursorPos(btn[0], btn[1]);
                            ctx.waitTicks(2);
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input before buy click: mouse=({}, {}) grabbed={} hovered={} window={}x{} scale={}",
                                ctx.computeOnClient(mc -> mc.mouseHandler.xpos()), ctx.computeOnClient(mc -> mc.mouseHandler.ypos()), ctx.computeOnClient(mc -> mc.mouseHandler.isMouseGrabbed()),
                                ctx.computeOnClient(mc -> {
                                    if (mc.gui.screen() == null) return "noscreen";
                                    for (var w : mc.gui.screen().children()) if (w instanceof net.minecraft.client.gui.components.AbstractWidget b2 && b2.getMessage().getString().contains("◆")) return String.valueOf(b2.isHovered());
                                    return "nobutton";
                                }), ctx.computeOnClient(mc -> mc.getWindow().getWidth()), ctx.computeOnClient(mc -> mc.getWindow().getHeight()), ctx.computeOnClient(mc -> mc.getWindow().getGuiScale()));
                            ctx.getInput().holdMouse(0);
                            ctx.waitTicks(2);
                            ctx.getInput().releaseMouse(0);
                            ctx.waitTicks(20);
                        }
                        int emAfter = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.shop.ShopServer.emeralds(server.getPlayerList().getPlayers().get(0)));
                        String res = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.shop.ShopServer.lastResult);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input buy click at {} screen={} emeralds {}->{} result='{}'", btn == null ? "none" : java.util.Arrays.toString(btn),
                            ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()), emBefore, emAfter, res);
                        String how = emAfter < emBefore && res.startsWith("🛍") ? "mouse" : "";
                        if (how.isEmpty()) {
                            // the keyboard way: Tab to the first Buy button, Enter (the same button, pressed another way)
                            ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_TAB);
                            ctx.waitTicks(2);
                            String focused = ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().getFocused() instanceof net.minecraft.client.gui.components.AbstractWidget w ? w.getMessage().getString() : "none");
                            ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
                            ctx.waitTicks(20);
                            int emKey = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.shop.ShopServer.emeralds(server.getPlayerList().getPlayers().get(0)));
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input mouse click didn't buy; keyboard: focused='{}' emeralds {}->{}", focused, emBefore, emKey);
                            if (emKey < emBefore) how = "keyboard";
                        }
                        riOut.append("clickBuy=").append(!how.isEmpty()).append(' ');
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input bought with the {}", how.isEmpty() ? "(nothing worked)" : how);
                        ctx.takeScreenshot("real_input_shop_after_click");
                        ctx.runOnClient(mc -> mc.gui.setScreen(null));
                        ctx.waitTicks(5);
                    } else riOut.append("bellOpens=nobell clickBuy=nobell ");
                    // 2b. the shops are lit (you can see in them at night): light at every counter
                    String dark = "";
                    // (light spreads a little at a time after a big build, slower on a busy server: up to 30 seconds)
                    for (int lt = 0; lt < 30; lt++) {
                        if (lt > 0) waitServerTicks(ctx, sp, 20);
                        dark = sp.getServer().computeOnServer(server -> {
                        var lvl = server.overworld();
                        StringBuilder d = new StringBuilder();
                        var me = server.getPlayerList().getPlayers().get(0).blockPosition();
                        for (var c : com.beckytidus.girlfriendmod.shop.ShopServer.counters(server)) {
                            // (light is worked out where the world is loaded around you: shops further away are checked from nearer)
                            if (Math.abs(c.min().getX() - me.getX()) > 150 || Math.abs(c.min().getZ() - me.getZ()) > 150) continue;
                            // where you'd stand: every open spot of floor in the shop, and how many of them are lit
                            int open = 0, lit = 0;
                            for (int x = c.min().getX() + 1; x < c.max().getX(); x++) for (int z = c.min().getZ() + 1; z < c.max().getZ(); z++) {
                                var q = new net.minecraft.core.BlockPos(x, c.min().getY() + 1, z);
                                if (!lvl.getBlockState(q).isAir() && !lvl.getBlockState(q).is(net.minecraft.world.level.block.Blocks.LIGHT)) continue;
                                open++;
                                if (lvl.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q) >= 8) lit++;
                            }
                            if (open == 0 || lit * 10 < open * 9) d.append(c.store()).append('@').append(c.min().getY() - riMall.getY()).append('=').append(lit).append('/').append(open).append(' ');
                        }
                        return d.toString().trim();
                        });
                        if (dark.isEmpty()) break;
                    }
                    // the dealership's showroom, from inside it
                    sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), riMall.getX() + 273.5, riMall.getY() + 1, riMall.getZ() + 50.5, java.util.Set.of(), 0, 0, true));
                    ctx.waitTicks(60);
                    String showroom = "";
                    // (light is worked out a little at a time after a big build: up to 40 seconds on a busy server)
                    for (int lt = 0; lt < 40; lt++) {
                        if (lt > 0) waitServerTicks(ctx, sp, 20);
                        showroom = sp.getServer().computeOnServer(server -> {
                            var lvl = server.overworld();
                            int open = 0, lit = 0;
                            for (int x = riMall.getX() + 251; x < riMall.getX() + 296; x++) for (int z = riMall.getZ() + 25; z < riMall.getZ() + 66; z++) {
                                var q = new net.minecraft.core.BlockPos(x, riMall.getY() + 1, z);
                                if (!lvl.getBlockState(q).isAir()) continue;
                                open++;
                                if (lvl.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q) >= 8) lit++;
                            }
                            return lit * 10 >= open * 9 ? "" : "cars=" + lit + "/" + open;
                        });
                        if (showroom.isEmpty()) break;
                    }
                    if (!showroom.isEmpty()) dark = (dark + " " + showroom).trim();
                    riOut.append("shopsLit=").append(dark.isEmpty()).append(' ');
                    if (!dark.isEmpty()) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input dark shops: {}", dark);
                    // 3. typing in chat: "let's go shopping" opens the list of shops
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.phone.ShopScreen.data = "");
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = liveGirl(server, pl);
                        g.teleportTo(pl.getX() + 1.5, pl.getY(), pl.getZ());
                    });
                    ctx.waitTicks(10);
                    ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_T);
                    ctx.waitTicks(5);
                    ctx.getInput().typeChars("let's go shopping");
                    ctx.waitTicks(2);
                    ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
                    // (her answer comes from the server: up to 15 seconds when it's busy)
                    for (int w = 0; w < 300 && !ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.startsWith("*\t")); w += 10) ctx.waitTicks(10);
                    riOut.append("chatShops=").append((Object) ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.phone.ShopScreen.data.startsWith("*\t"))).append(' ');
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    // 3b. walk up the escalator from the fountain to the first floor, holding W
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        // the west escalator: two wide, climbing north from the atrium floor to the first-floor balcony
                        pl.teleportTo(server.overworld(), riMall.getX() + 99.9, riMall.getY() + 1, riMall.getZ() + 64.5, java.util.Set.of(), 180, 0, true);
                    });
                    ctx.waitTicks(30);
                    ctx.runOnClient(mc -> {
                        mc.player.setYRot(180);
                        mc.player.setXRot(10);
                    });
                    ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    // (walking up until you're at the top, up to 8 seconds: a busy test machine once left you short at 3.5)
                    for (int w = 0; w < 160; w += 10) {
                        ctx.waitTicks(10);
                        if (w >= 60 && sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getY() >= riMall.getY() + 8.9)) break;
                    }
                    ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    ctx.waitTicks(5);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input escalator: you at {}", (Object) sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).position().toString()));
                    riOut.append("escalator=").append((Object) sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getY() >= riMall.getY() + 8.9)).append(' ');
                    // the sports park (built after the mall checks: with no city, the test builds every district on the same spot)
                    var riPark = sp.getServer().computeOnServer(server -> {
                        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "sports");
                        return o != null && !o.equals(riMall) ? o : buildDistrict(server, "sports");
                    });
                    // a new place never lands on one already built: the mall's bell is still there
                    riOut.append("mallIntact=").append((Object) sp.getServer().computeOnServer(server -> bell == null
                        || server.overworld().getBlockState(net.minecraft.core.BlockPos.containing(bell[0], bell[1], bell[2])).is(net.minecraft.world.level.block.Blocks.BELL))).append(' ');
                    // 4. a penalty: stand on the spot, aim, right-click a ball into the goal (up to 3 tries)
                    int before = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sports.goals);
                    boolean scored = false;
                    for (int k = 0; k < 3 && !scored; k++) {
                        int kk = k;
                        sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            pl.teleportTo(server.overworld(), riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.PX0 + 11.5, riPark.getY() + 1, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.SCZ + 0.5,
                                java.util.Set.of(), 90, 0, true);
                            pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL, 16));
                        });
                        ctx.waitTicks(kk == 0 ? 40 : 10);
                        aimThrow(ctx, riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.PX0 - 1.0, riPark.getY() + 1.7 + kk * 0.3, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.SCZ + 0.5);
                        readyToClick(ctx, sp);
                        aimThrow(ctx, riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.PX0 - 1.0, riPark.getY() + 1.7 + kk * 0.3, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.SCZ + 0.5);
                        useKey(ctx);
                        ctx.waitTicks(30);
                        scored = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sports.goals) > before;
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input penalty try {}: scored={} last={} grabbed={}", kk, scored, com.beckytidus.girlfriendmod.city.Sports.lastCall,
                            ctx.computeOnClient(mc -> mc.mouseHandler.isMouseGrabbed()));
                    }
                    riOut.append("penalty=").append(scored).append(' ');
                    // 5. a pitch from the mound through the strike zone (up to 3 tries)
                    int before2 = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sports.goals);
                    boolean strike = false;
                    double mo = com.beckytidus.girlfriendmod.city.SportsPark.MOUND / Math.sqrt(2);
                    for (int k = 0; k < 3 && !strike; k++) {
                        int kk = k;
                        sp.getServer().runOnServer(server -> {
                            var pl = server.getPlayerList().getPlayers().get(0);
                            pl.teleportTo(server.overworld(), riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.HX + Math.round(mo) + 0.5, riPark.getY() + 1.5, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.HZ - Math.round(mo) + 0.5,
                                java.util.Set.of(), 45, 0, true);
                        });
                        ctx.waitTicks(kk == 0 ? 40 : 10);
                        aimThrow(ctx, riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.HX + 0.5, riPark.getY() + 2.05 + (kk - 1) * 0.25, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.HZ + 0.5);
                        readyToClick(ctx, sp);
                        aimThrow(ctx, riPark.getX() + com.beckytidus.girlfriendmod.city.SportsPark.HX + 0.5, riPark.getY() + 2.05 + (kk - 1) * 0.25, riPark.getZ() + com.beckytidus.girlfriendmod.city.SportsPark.HZ + 0.5);
                        useKey(ctx);
                        ctx.waitTicks(40);
                        strike = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.Sports.goals) > before2;
                    }
                    riOut.append("pitch=").append(strike).append(' ');
                    // 6. walk through the gate onto the ice holding W: she takes your hand to skate
                    int rx = com.beckytidus.girlfriendmod.city.SportsPark.RINK_X0, rz1 = com.beckytidus.girlfriendmod.city.SportsPark.RINK_Z1;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                        pl.teleportTo(server.overworld(), riPark.getX() + rx + 26.5, riPark.getY() + 1, riPark.getZ() + rz1 + 2.5, java.util.Set.of(), 180, 0, true);
                        var g = liveGirl(server, pl);
                        com.beckytidus.girlfriendmod.interaction.Closeness.stop(g, pl, false);
                        g.life().settle(); // (not pouting from something earlier)
                        g.asks().cancel(pl, true);
                        g.teleportTo(pl.getX() + 2, pl.getY(), pl.getZ() + 7); // (a few blocks behind you: she has to skate over to you)
                        g.setSittingState(false); // (walking with you, as at the rink: not sat down or told to wait from an earlier scene)
                        if (!g.isFollowingOwner()) g.toggle();
                    });
                    ctx.waitTicks(40);
                    ctx.runOnClient(mc -> {
                        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; // (your own eyes, no picture camera)
                        if (mc.gui.screen() != null) mc.gui.setScreen(null);
                        mc.player.setYRot(180);
                        mc.player.setXRot(0);
                    });
                    ctx.waitTicks(2);
                    // (walk onto the ice and a few steps in, until she has your hand or 3 seconds; then stand and give her up to
                    // 6 more seconds to skate over: she started further back than she can reach, so she has to come to you)
                    boolean got = false;
                    int onIceFor = 0;
                    double startZ = sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getZ());
                    // (once you didn't take a step: something on screen for a moment ate the key. Then once more, the screen shut)
                    for (int attempt = 0; attempt < 2 && !got && onIceFor == 0; attempt++) {
                        if (attempt > 0) {
                            double movedBy = startZ - sp.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getZ());
                            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input skate: walking again (moved {} the first time, screen={})", String.format(java.util.Locale.ROOT, "%.1f", movedBy),
                                ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()));
                            ctx.runOnClient(mc -> { if (mc.gui.screen() != null) mc.gui.setScreen(null); mc.player.setYRot(180); mc.player.setXRot(0); });
                            ctx.waitTicks(5);
                        }
                        ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                        for (int w = 0; w < 60 && !got && onIceFor < 10; w += 5) {
                            ctx.waitTicks(5);
                            got = sp.getServer().computeOnServer(server -> skating(server));
                            if (sp.getServer().computeOnServer(server -> {
                                var pl = server.getPlayerList().getPlayers().get(0);
                                return pl.level().getBlockState(net.minecraft.core.BlockPos.containing(pl.getX(), pl.getY() - 0.2, pl.getZ())).is(net.minecraft.world.level.block.Blocks.ICE);
                            })) onIceFor += 5;
                        }
                        ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
                    }
                    for (int w = 0; w < 120 && !got; w += 5) {
                        ctx.waitTicks(5);
                        got = sp.getServer().computeOnServer(server -> skating(server));
                    }
                    ctx.waitTicks(10);
                    riOut.append("skate=").append((Object) sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        boolean on = skating(server);
                        var mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        var lg = liveGirl(server, pl);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input skate: you at {} on ice={} | her: same={} at {} dist={} closeness={} busy={} sulking={} skating={}",
                            pl.blockPosition().toShortString(), pl.level().getBlockState(pl.blockPosition().below()).getBlock(),
                            mine == lg, mine == null ? "none" : mine.blockPosition().toShortString(), mine == null ? -1 : String.format(java.util.Locale.ROOT, "%.1f", mine.distanceTo(pl)),
                            mine == null ? -1 : mine.getCloseness(), mine != null && mine.isInInteraction(), mine != null && mine.isSulking(), on);
                        if (mine != null) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF real_input skate: her following={} sitting={} navDone={} path={}",
                            mine.isFollowingOwner(), mine.isSitting(), mine.getNavigation().isDone(), mine.getNavigation().getPath() == null ? "none" : mine.getNavigation().getPath().getEndNode());
                        if (mine != null) com.beckytidus.girlfriendmod.interaction.Closeness.stop(mine, pl, false);
                        return on;
                    }));
                } else riOut.append("notbuilt");
                String riRes = riOut.toString().trim();
                boolean riOk = riRes.equals("bellOpens=true clickBuy=true shopsLit=true chatShops=true escalator=true mallIntact=true penalty=true pitch=true skate=true");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK real_input {} {}", riRes, riOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.renderDistance().set(riView));
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            if (TestPlan.want("civic_help")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String cvSetup = sp.getServer().computeOnServer(server -> {
                    var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "downtown");
                    if (o == null) o = buildDistrict(server, "downtown");
                    if (o == null) return "notsaved";
                    com.beckytidus.girlfriendmod.city.Civic.forgetAll();
                    var zones = com.beckytidus.girlfriendmod.city.Civic.zones(server);
                    return "zones=" + zones.size();
                });
                String[] cvKinds = {"HOSPITAL", "POLICE", "FIRE"};
                StringBuilder cvRes = new StringBuilder();
                for (String cvKind : cvKinds) {
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var lvl = server.overworld();
                        var z = com.beckytidus.girlfriendmod.city.Civic.zones(server).stream().filter(q -> q.kind().name().equals(cvKind)).findFirst().orElse(null);
                        if (z == null) return;
                        // set up the trouble, then walk in
                        pl.teleportTo(lvl, 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                        switch (cvKind) {
                            case "HOSPITAL" -> {
                                pl.setHealth(5);
                                pl.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 600, 0));
                            }
                            case "POLICE" -> {
                                com.beckytidus.girlfriendmod.util.ModSettings.cityPolice = true;
                                for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) pl.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                                pl.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 20));
                                com.beckytidus.girlfriendmod.city.Wanted.add(pl, 2, "test");
                            }
                            default -> pl.setRemainingFireTicks(400);
                        }
                        var c = z.box().getCenter();
                        pl.teleportTo(lvl, c.x, z.box().minY + 1, c.z, java.util.Set.of(), 0, 0, true);
                    });
                    ctx.waitTicks(45);
                    String r = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        int em = 0;
                        for (int i = 0; i < pl.getInventory().getContainerSize(); i++) if (pl.getInventory().getItem(i).is(net.minecraft.world.item.Items.EMERALD)) em += pl.getInventory().getItem(i).getCount();
                        return switch (cvKind) {
                            case "HOSPITAL" -> String.format(java.util.Locale.ROOT, "health=%.0f poison=%s healed=%d", pl.getHealth(), pl.hasEffect(net.minecraft.world.effect.MobEffects.POISON), com.beckytidus.girlfriendmod.city.Civic.healed);
                            case "POLICE" -> "stars=" + com.beckytidus.girlfriendmod.city.Wanted.stars(pl) + " emeralds=" + em + " surrendered=" + com.beckytidus.girlfriendmod.city.Civic.surrendered;
                            default -> "burning=" + pl.isOnFire() + " hosed=" + com.beckytidus.girlfriendmod.city.Civic.hosed;
                        };
                    });
                    cvRes.append(cvKind).append(": ").append(r).append(" | ");
                }
                ctx.takeScreenshot("civic_fire_station");
                String cvOut = cvRes.toString();
                boolean cvOk = cvSetup.matches("zones=[3-9]") && cvOut.contains("health=20 poison=false healed=1") && cvOut.contains("stars=0 emeralds=12 surrendered=1") && cvOut.contains("burning=false hosed=1");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK civic_help {} | {} {}", cvSetup, cvOut, cvOk ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                    dropTestGirl();
                    SceneStage.stop(server);
                });
                ctx.waitTicks(20);
            }
            // the new everyday emotes, one picture each from the front (a little way into each move)
            if (TestPlan.want("life_emotes")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(30);
                settle(ctx, 10, 300); // (back from far away: the stage drawn before the first picture)
                String[] names = {"sip", "phone_check", "phone_call", "water_plants", "read_book", "sweep", "yoga", "jumping_jacks", "air_guitar", "heart_hands",
                    "thumbs_up", "facepalm", "shiver", "sneeze", "head_bob", "rub_eyes", "check_watch", "look_up", "hands_hips", "tiptoe", "bow", "knock",
                    "count_fingers", "kick_pebble", "shuffle", "hug_self", "pat_belly", "wave_both", "brush_hair", "stir",
                    "admire_nails", "show_off_hands"};
                int known = 0;
                // (the lens put in place and the stage drawn round it first: the first picture once came out all sky)
                ctx.runOnClient(mc -> around(mc, 25, 2.6));
                settle(ctx, 20, 300);
                for (String n : names) {
                    int id = com.beckytidus.girlfriendmod.anim.Emotes.byName(n);
                    if (id != com.beckytidus.girlfriendmod.anim.Emotes.NONE && com.beckytidus.girlfriendmod.content.GirlfriendContent.animation("emote_" + n) != null) known++;
                    sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.triggerEmote(id, 60); });
                    ctx.waitTicks(12);
                    ctx.runOnClient(mc -> around(mc, 25, 2.6));
                    ctx.waitTicks(2);
                    ctx.takeScreenshot("life_emote_" + n);
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK life_emotes loaded={}/{} {}", known, names.length, known == names.length ? "PASS" : "FAIL");
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                stageCheck(ctx, sp, "life_emotes");
            }
            // her routine at home: a flower pot nearby, so she walks over and waters the plants, and the hint shows what she's doing
            if (TestPlan.want("life_routine")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String started = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return "no girl";
                    g.setFollowingQuiet(false);
                    var lvl = server.overworld();
                    var pot = g.blockPosition().offset(4, 0, 0);
                    lvl.setBlockAndUpdate(pot, net.minecraft.world.level.block.Blocks.POTTED_POPPY.defaultBlockState());
                    var plants = com.beckytidus.girlfriendmod.interaction.Routine.ALL.stream().filter(a -> a.id().equals("plants")).findFirst().orElse(null);
                    boolean ok = g.life().routine().start(lvl, plants, 4);
                    return ok + " " + g.getRoutineStatus();
                });
                ctx.waitTicks(170);
                // (a line she says now and then can play its own little gesture over it for a moment: look a few times)
                String during = "";
                for (int lr = 0; lr < 8 && !during.contains("emote=water_plants"); lr++) {
                    if (lr > 0) ctx.waitTicks(8);
                    during = sp.getServer().computeOnServer(server -> {
                        var g = SceneStage.girl();
                        return g == null ? "no girl" : g.getRoutineStatus() + " emote=" + com.beckytidus.girlfriendmod.anim.Emotes.name(g.getEmoteType())
                            + " near=" + (g.distanceToSqr(g.blockPosition().getX(), g.getY(), g.blockPosition().getZ()) >= 0
                            && server.overworld().getBlockState(g.blockPosition().offset(0, 0, 0)).isAir());
                    });
                }
                ctx.runOnClient(mc -> around(mc, 60, 3.2));
                ctx.waitTicks(3);
                ctx.takeScreenshot("life_routine_plants");
                ctx.runOnClient(SceneShots::restore);
                String status = ctx.computeOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g) return g.getRoutineStatus();
                    return "";
                });
                // every activity can start somewhere (the anywhere ones right where she is)
                String anywhere = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    StringBuilder b = new StringBuilder();
                    for (var a : com.beckytidus.girlfriendmod.interaction.Routine.ALL) {
                        if (a.blocks().length > 0) continue;
                        g.life().routine().stop();
                        b.append(a.id()).append(g.life().routine().start(server.overworld(), a, 4) ? "+" : "-").append(' ');
                    }
                    g.life().routine().stop();
                    return b.toString().trim();
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK life_routine start='{}' during='{}' client='{}' anywhere='{}' {}", started, during, status, anywhere,
                    started.startsWith("true watering") && during.startsWith("watering the plants emote=water_plants") && status.equals("watering the plants")
                        && !anywhere.contains("-") ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // her hair swings: a hard landing makes it bounce back and her squash a little, then it settles
            if (TestPlan.want("ui_hair_swing")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setHairDirect("straight=342C30"); });
                ctx.waitTicks(30);
                int stageId = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getId());
                ctx.runOnClient(mc -> {
                    StringBuilder who = new StringBuilder();
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g)
                        who.append(g.getId()).append(':').append(g.getName().getString()).append('@').append(g.blockPosition().toShortString()).append(g.getClass().getSimpleName()).append(' ');
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF GIRLS stage={} {}", stageId, who);
                });
                ctx.runOnClient(mc -> around(mc, 90, 2.4));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 90, 2.4));
                ctx.takeScreenshot("ui_hair_swing_rest");
                float[][] st = new float[3][];
                ctx.runOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g && g.getId() == stageId) {
                        st[0] = com.beckytidus.girlfriendmod.client.render.HairPhysics.testState(g);
                        com.beckytidus.girlfriendmod.client.render.HairPhysics.testLanding(g);
                    }
                });
                // the biggest swing in the next half second (it's a spring: one look can land as it swings back through the middle)
                for (int hs = 0; hs < 10; hs++) {
                    ctx.waitTicks(1);
                    ctx.runOnClient(mc -> {
                        for (var e : mc.level.entitiesForRendering())
                            if (e instanceof GirlFriendEntity g && g.getId() == stageId) {
                                float[] now = com.beckytidus.girlfriendmod.client.render.HairPhysics.testState(g);
                                if (now != null && (st[1] == null || Math.abs(now[0]) > Math.abs(st[1][0]))) st[1] = now;
                            }
                    });
                    if (hs == 3) {
                        ctx.runOnClient(mc -> around(mc, 90, 2.4));
                        ctx.takeScreenshot("ui_hair_swing_bounce");
                    }
                }
                ctx.waitTicks(100);
                ctx.runOnClient(mc -> { for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g && g.getId() == stageId) st[2] = com.beckytidus.girlfriendmod.client.render.HairPhysics.testState(g); });
                ctx.runOnClient(mc -> around(mc, 150, 2.4));
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_hair_swing_back");
                boolean ok = st[1] != null && st[2] != null && Math.abs(st[1][0]) > 0.03f && Math.abs(st[2][0]) < 0.05f && Math.abs(st[2][2]) < 0.01f;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hair_swing rest={} bounce={} settled={} {}", java.util.Arrays.toString(st[0]),
                    java.util.Arrays.toString(st[1]), java.util.Arrays.toString(st[2]), ok ? "PASS" : "FAIL");
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setHairDirect(""); });
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // her twirl skirt: real cloth that hangs softly, flares out when she twirls, settles again, and blows in the wind;
            // and it's on the wardrobe's Special tab
            if (TestPlan.want("skirt_flow")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return;
                    g.dress(5, null);
                    g.dress(1, new com.beckytidus.girlfriendmod.item.Clothing.Piece("twirl_skirt", 0xF4A6C8, 0xFFFFFF, "solid"));
                    // you, a few steps in front of her (an earlier test may have left you across town)
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (pl.getVehicle() != null) pl.stopRiding();
                    pl.teleportTo(server.overworld(), g.getX(), g.getY(), g.getZ() + 4, java.util.Set.of(), 180, 0, true);
                });
                com.beckytidus.girlfriendmod.client.render.SkirtPhysics.windOverride = new float[]{0, 0};
                ctx.waitTicks(60);
                int skId = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getId());
                java.util.function.Supplier<float[]> skirt = () -> ctx.computeOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering())
                        if (e instanceof GirlFriendEntity g && g.getId() == skId) return com.beckytidus.girlfriendmod.client.render.SkirtPhysics.testState(g);
                    return null;
                });
                ctx.runOnClient(mc -> around(mc, 150, 2.6));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 150, 2.6));
                float[] rest = skirt.get();
                ctx.takeScreenshot("skirt_flow_rest");
                // a twirl: the biggest flare while she spins
                sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SPIN, 24); });
                float spinMax = 0;
                for (int t = 0; t < 22; t++) {
                    ctx.waitTicks(1);
                    float[] now = skirt.get();
                    if (now != null) spinMax = Math.max(spinMax, now[1]);
                    if (t == 7) {
                        ctx.runOnClient(mc -> around(mc, 150, 2.6));
                        ctx.takeScreenshot("skirt_flow_twirl");
                    }
                }
                ctx.waitTicks(70);
                float[] settled = skirt.get();
                // the wind from her right: blown out on her left, pressed in on her right
                com.beckytidus.girlfriendmod.client.render.SkirtPhysics.windOverride = null;
                float yaw = ctx.computeOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g && g.getId() == skId) return g.yBodyRot;
                    return 0f;
                });
                double ry = Math.toRadians(yaw);
                com.beckytidus.girlfriendmod.client.render.SkirtPhysics.windOverride = new float[]{(float) Math.cos(ry) * 0.9f, (float) Math.sin(ry) * 0.9f};
                ctx.waitTicks(60);
                float[] wind = skirt.get();
                ctx.runOnClient(mc -> around(mc, 150, 2.6));
                ctx.waitTicks(2);
                ctx.takeScreenshot("skirt_flow_wind");
                com.beckytidus.girlfriendmod.client.render.SkirtPhysics.windOverride = null;
                ctx.runOnClient(SceneShots::restore);
                // the Special tab of the wardrobe has it
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    for (var e : mc.level.entitiesForRendering())
                        if (e instanceof GirlFriendEntity g && g.getId() == skId) mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(g, null));
                });
                ctx.waitTicks(3);
                String special = ctx.computeOnClient(mc -> {
                    if (!(mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.DressUpScreen ds)) return "no wardrobe";
                    ds.testTab("Special");
                    return String.join(",", ds.testListed()) + " tabs=" + String.join("/", ds.tabsShown);
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("skirt_flow_wardrobe_special");
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                // the three skirts, long to mini, and the short shorts (they don't flow: shorts)
                String lengths = ctx.computeOnClient(mc -> {
                    StringBuilder b = new StringBuilder();
                    for (String id : new String[]{"twirl_skirt", "twirl_skirt_short", "twirl_skirt_mini", "short_shorts"}) {
                        int[] sk = com.beckytidus.girlfriendmod.client.render.SkirtPhysics.skirtOf(id + ":FFFFFF:FFFFFF:solid");
                        b.append(b.isEmpty() ? "" : "/").append(sk == null ? "none" : String.valueOf(sk[0]));
                    }
                    return b.toString();
                });
                // a picture of each (the shorts too)
                for (String id : new String[]{"twirl_skirt_short", "twirl_skirt_mini", "short_shorts"}) {
                    sp.getServer().runOnServer(server -> {
                        var g = SceneStage.girl();
                        if (g != null) g.dress(1, new com.beckytidus.girlfriendmod.item.Clothing.Piece(id, 0xF4A6C8, 0xFFFFFF, "solid"));
                    });
                    ctx.waitTicks(30);
                    ctx.runOnClient(mc -> around(mc, 150, 2.6));
                    ctx.waitTicks(3);
                    ctx.runOnClient(mc -> around(mc, 150, 2.6));
                    ctx.takeScreenshot("skirt_flow_" + id);
                }
                ctx.runOnClient(SceneShots::restore);
                boolean ok = rest != null && rest[1] < 0.3f && rest[0] > 0.02f && spinMax > 0.8f && settled != null && settled[1] < 0.35f
                    && wind != null && wind[4] - wind[6] > 0.3f && wind[4] <= com.beckytidus.girlfriendmod.anim.SkirtMotion.MAX_FLARE && special.contains("twirl_skirt")
                    && special.contains("Dresses/") && special.contains("/Special") && !special.contains("(cut)")
                    && special.contains("twirl_skirt_short") && special.contains("twirl_skirt_mini") && special.contains("short_shorts") && lengths.equals("10/6/4/none");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK skirt_flow rest={} twirlMax={} settled={} wind={} special=[{}] lengths={} {}", java.util.Arrays.toString(rest), spinMax,
                    java.util.Arrays.toString(settled), java.util.Arrays.toString(wind), special, lengths, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) g.dress(1, null);
                });
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // the Valerie editor's links: her look saved in the world folder, its "copy to game" command, your own skin file
            if (TestPlan.want("editor_links")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(10);
                String looks = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return "no girl";
                    server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend figure set 1.5 1.3 1.2 0.9 1.4");
                    try {
                        var f = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_looks.json");
                        var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject().getAsJsonObject(g.getUUID().toString());
                        return "bust=" + o.get("bust").getAsFloat() + " rear=" + o.get("rear").getAsFloat() + " hips=" + o.get("hips").getAsFloat() + " waist=" + o.get("waist").getAsFloat()
                            + " thighs=" + o.get("thighs").getAsFloat() + " skin=" + o.get("skin").getAsString() + " onHer=" + g.getBustSize() + "/" + g.getThighSize();
                    } catch (Exception e) {
                        return "no file: " + e;
                    }
                });
                // your own skin: a copy of hers, tinted, dropped in config/girlfriend-mod/skins, is used within a couple of seconds
                int before = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.applied;
                java.nio.file.Path mine = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.dir().resolve("girlfriend_base.png");
                ctx.runOnClient(mc -> {
                    try (var in = mc.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/girlfriend_base.png")).get().open()) {
                        var img = com.mojang.blaze3d.platform.NativeImage.read(in);
                        for (int y = 0; y < img.getHeight() / 2; y++) for (int x = 0; x < img.getWidth(); x++) {
                            int c = img.getPixel(x, y);
                            if ((c >>> 24) > 0) img.setPixel(x, y, (c & 0xFF000000) | 0x00C05080 | (c & 0x003F3F3F));
                        }
                        java.nio.file.Files.createDirectories(mine.getParent());
                        img.writeToFile(mine);
                        img.close();
                    } catch (Exception e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF skin copy failed {}", e.toString());
                    }
                });
                ctx.waitTicks(60);
                int after = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.applied;
                ctx.runOnClient(mc -> around(mc, 0, 2.6));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 0, 2.6));
                ctx.takeScreenshot("editor_links_own_skin");
                ctx.runOnClient(SceneShots::restore);
                int restored0 = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.restored;
                try {
                    java.nio.file.Files.deleteIfExists(mine);
                } catch (Exception ignored) {
                }
                // (taking the file away puts her own skin back)
                ctx.waitTicks(60);
                int restored = com.beckytidus.girlfriendmod.client.extra.SkinOverrides.restored - restored0;
                ctx.runOnClient(mc -> around(mc, 0, 2.6));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 0, 2.6));
                ctx.takeScreenshot("editor_links_skin_back");
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend figure set 1 1 1 1 1"));
                boolean ok = looks.contains("bust=1.5 rear=1.3 hips=1.2 waist=0.9 thighs=1.4") && looks.contains("onHer=1.5/1.4") && after > before && restored >= 1;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK editor_links {} ownSkinApplied={} restored={} {}", looks, after - before, restored, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // the Nova Ally handheld: Flutter Val's title, playing (by itself for a while: it scores), then a crash and the best kept
            if (TestPlan.want("handheld")) {
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.extra.HandheldScreen());
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("handheld_title");
                ctx.runOnClient(mc -> {
                    var h = com.beckytidus.girlfriendmod.client.extra.HandheldScreen.last;
                    if (h != null) {
                        h.demo = true;
                        h.game.flap();
                    }
                });
                ctx.waitTicks(200);
                ctx.takeScreenshot("handheld_playing");
                int[] mid = ctx.computeOnClient(mc -> {
                    var h = com.beckytidus.girlfriendmod.client.extra.HandheldScreen.last;
                    return h == null ? new int[]{-1, -1} : new int[]{h.game.score, h.game.state.ordinal()};
                });
                ctx.runOnClient(mc -> { var h = com.beckytidus.girlfriendmod.client.extra.HandheldScreen.last; if (h != null) h.demo = false; });
                ctx.waitTicks(80);
                ctx.takeScreenshot("handheld_over");
                int[] end = ctx.computeOnClient(mc -> {
                    var h = com.beckytidus.girlfriendmod.client.extra.HandheldScreen.last;
                    return h == null ? new int[]{-1, -1, -1} : new int[]{h.game.score, h.game.state.ordinal(), h.game.best};
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                ctx.waitTicks(5);
                boolean saved = false;
                try {
                    var f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("girlfriend-mod").resolve("flutter_val_best.txt");
                    saved = java.nio.file.Files.exists(f) && Integer.parseInt(java.nio.file.Files.readString(f).trim()) >= end[2];
                } catch (Exception ignored) {
                }
                boolean ok = mid[0] >= 3 && mid[1] == 1 && end[1] == 2 && end[2] >= mid[0] && saved;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK handheld playingScore={} state={} after={} best={} saved={} {}", mid[0], mid[1], end[1], end[2], saved, ok ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
            }
            // the mommy potion: she grows to 3 blocks tall, looks after you (heals you when you're hurt and close), and a second one changes her back
            if (TestPlan.want("mommy_mode")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(10);
                String before = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return "no girl";
                    g.setNoAi(true);
                    pl.teleportTo(server.overworld(), g.getX() + 2.2, g.getY(), g.getZ() + 1.2, java.util.Set.of(), 120, 0, true);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend mommy");
                    return String.format(java.util.Locale.ROOT, "h=%.2f", g.getBbHeight());
                });
                ctx.waitTicks(90);
                int heals0 = com.beckytidus.girlfriendmod.interaction.MommyMode.heals;
                String tall = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    pl.setHealth(8);
                    return String.format(java.util.Locale.ROOT, "h=%.2f mommy=%s", g.getBbHeight(), g.mommy);
                });
                ctx.runOnClient(mc -> around(mc, 50, 6.5));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 50, 6.5));
                checkedShot(ctx, "mommy_mode_tall");
                ctx.runOnClient(SceneShots::restore);
                // (she heals you every 10 seconds you're hurt and close; you're kept hurt, so your own healing can't win the race)
                for (int w = 0; w < 300 && com.beckytidus.girlfriendmod.interaction.MommyMode.heals == heals0; w += 20) {
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        if (pl.getHealth() > 8) pl.setHealth(8);
                    });
                    waitServerTicks(ctx, sp, 20);
                }
                int heals1 = com.beckytidus.girlfriendmod.interaction.MommyMode.heals;
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.getPlayerList().getPlayers().get(0).createCommandSourceStack(), "girlfriend mommy"));
                waitServerTicks(ctx, sp, 120);
                String after = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    g.setNoAi(false);
                    return String.format(java.util.Locale.ROOT, "h=%.2f mommy=%s", g.getBbHeight(), g.mommy);
                });
                double hb = Double.parseDouble(before.replaceAll("h=([0-9.]+).*", "$1")), ht = Double.parseDouble(tall.replaceAll("h=([0-9.]+).*", "$1")), ha = Double.parseDouble(after.replaceAll("h=([0-9.]+).*", "$1"));
                boolean ok = hb < 2.0 && ht >= 2.9 && ht <= 3.3 && tall.contains("mommy=true") && heals1 > heals0 && Math.abs(ha - hb) < 0.05 && after.contains("mommy=false");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK mommy_mode before={} tall={} healed={} after={} {}", before, tall, heals1 - heals0, after, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // the round figure toggle: on = fuller curves and a round 3D front, off = her old sliders come back exactly
            // her shapes: the Figure menu's shape pickers change her bust and rear shape (and not her sliders), the painted
            // bust changes with the shape, the round 3D bust and her rear take each shape, clothes wrap over a round bust,
            // and the shapes are written out for the editor; a picture of every shape
            // a room built far from you (its chunks only loaded for the building): it must still be lit inside, and the
            // chunks it held loaded let go after (a quarter of a showroom once stayed dark)
            if (TestPlan.want("build_light")) {
                final int lx = 900, lz = -900;
                int held0 = com.beckytidus.girlfriendmod.city.BuildQueue.held;
                int y0 = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    var b = new com.beckytidus.girlfriendmod.city.BuildQueue.Builder(lvl);
                    int g = SceneStage.Y - 20;
                    // a closed box 40 x 40 (four chunks' worth), a light every 3 blocks under the roof (so every spot of
                    // floor is at least 9 bright once the light's worked out: 15 less 4 down and 1 + 1 across)
                    for (int x = lx; x < lx + 40; x++) for (int z = lz; z < lz + 40; z++) {
                        b.set(x, g, z, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        b.set(x, g + 6, z, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        for (int y = g + 1; y < g + 6; y++) {
                            boolean wall = x == lx || x == lx + 39 || z == lz || z == lz + 39;
                            b.set(x, y, z, wall ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()
                                : (y == g + 5 && (x - lx) % 3 == 1 && (z - lz) % 3 == 1) ? net.minecraft.world.level.block.Blocks.SEA_LANTERN.defaultBlockState()
                                : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                    }
                    b.submit(null);
                    com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                    return g;
                });
                int heldNow = com.beckytidus.girlfriendmod.city.BuildQueue.held - held0;
                waitServerTicks(ctx, sp, 120);
                // you go and look: every spot of floor lit
                String lit = sp.getServer().computeOnServer(server -> {
                    var lvl = server.overworld();
                    int open = 0, ok = 0;
                    for (int x = lx + 1; x < lx + 39; x++) for (int z = lz + 1; z < lz + 39; z++) {
                        var q = new net.minecraft.core.BlockPos(x, y0 + 1, z);
                        lvl.getChunk(x >> 4, z >> 4);
                        open++;
                        if (lvl.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q) >= 8) ok++;
                    }
                    return ok + "/" + open;
                });
                waitServerTicks(ctx, sp, com.beckytidus.girlfriendmod.city.BuildQueue.HOLD_TICKS + 20);
                int stillHeld = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.BuildQueue.holdingCount());
                String[] lp = lit.split("/");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK build_light held={} lit={} heldAfter={} {}", heldNow, lit, stillHeld,
                    heldNow >= 4 && lp[0].equals(lp[1]) && stillHeld == 0 ? "PASS" : "FAIL");
            }
            // his gym sets: each one on her, close up from the front, the side and the back (in its own colour), and her
            // clothes really carry it (the tops cover her bust: the painted bust follows them)
            // date days in the other cities: for each place she asks (at home), you say yes, and you're both there, she's
            // dressed for it, standing clear of walls, and the date has started (a picture of each)
            // pose for me: three poses, a picture of her taken for each (saved with your postcards, three different
            // files), then she looks through them and it ends
            if (TestPlan.want("pose_for_me")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int p0 = com.beckytidus.girlfriendmod.interaction.SceneActions.portraits;
                String start = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("pose_for_me");
                    if (g == null || def == null) return g == null ? "noGirl" : "noScene";
                    g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
                    String why = g.startInteraction(pl, def, true);
                    return why == null ? "started" : why;
                });
                ctx.waitTicks(20);
                StringBuilder path = new StringBuilder();
                java.util.List<java.nio.file.Path> pics = new java.util.ArrayList<>();
                int n = 0;
                for (int idx : new int[]{0, 0, 1, 2, 2}) {
                    var before = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last);
                    String r = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = SceneStage.girl();
                        if (g == null || g.getSession() == null) return "none";
                        g.getSession().choose(pl, idx);
                        return g.getSession() == null ? "ended" : g.getSession().stage().id;
                    });
                    path.append(r).append(r.equals("ended") ? "" : ">");
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    if (r.equals("hips") || r.equals("kiss") || r.equals("spin")) {
                        // the picture's taken 30 ticks into the pose, then drawn round the lens
                        for (int w = 0; w < com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.MAX_WAIT + 60 && ctx.computeOnClient(mc -> java.util.Objects.equals(com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last, before)
                            || com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.busy()); w += 5) ctx.waitTicks(5);
                        var got = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.last);
                        if (got != null && !got.equals(before) && java.nio.file.Files.exists(got)) {
                            n++;
                            pics.add(got);
                            try {
                                java.nio.file.Files.copy(got, java.nio.file.Path.of("screenshots", "pose_for_me_" + r + ".png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            } catch (Exception ignored) {
                            }
                        }
                    } else ctx.waitTicks(20);
                }
                // three different pictures (not the same file, not the same picture)
                java.util.Set<String> sums = new java.util.HashSet<>();
                for (var f : pics) {
                    try {
                        sums.add(java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.file.Files.readAllBytes(f))));
                    } catch (Exception ignored) {
                    }
                }
                String caption = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ScenicPhoto.lastCaption);
                String after = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g == null ? "noGirl" : "session=" + (g.getSession() != null);
                });
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(SceneStage::stop);
                int taken = com.beckytidus.girlfriendmod.interaction.SceneActions.portraits - p0;
                boolean ok = start.equals("started") && path.toString().equals("hips>kiss>spin>review>ended") && taken == 3 && n == 3 && sums.size() == 3
                    && caption.endsWith("'s photoshoot") && after.equals("session=false");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK pose_for_me start={} path={} taken={} saved={} different={} caption='{}' {} {}",
                    start, path, taken, n, sums.size(), caption, after, ok ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            // karaoke night: something upbeat, a duet, the score, and done (pictures of her singing, nobody in the way)
            if (TestPlan.want("karaoke")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String start = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("karaoke");
                    if (g == null || def == null) return g == null ? "noGirl" : "noScene";
                    g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
                    String why = g.startInteraction(pl, def, true);
                    return why == null ? "started" : why;
                });
                ctx.waitTicks(20);
                StringBuilder path = new StringBuilder(), blocked = new StringBuilder();
                for (int idx : new int[]{1, 2, 1, 1}) {
                    String r = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var g = SceneStage.girl();
                        if (g == null || g.getSession() == null) return "none";
                        g.getSession().choose(pl, idx);
                        return g.getSession() == null ? "ended" : g.getSession().stage().id;
                    });
                    path.append(r).append(r.equals("ended") ? "" : ">");
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    ctx.waitTicks(40);
                    if (r.equals("upbeat") || r.equals("duet")) {
                        float view = ctx.computeOnClient(mc -> {
                            mc.gui.setScreen(null);
                            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                            for (float off : new float[]{40, -40, 70, -70}) {
                                around(mc, off, 3.4);
                                if (nearestInTheWay(mc) >= 0.7) return off;
                            }
                            return 999f;
                        });
                        if (view == 999f) blocked.append(r).append(' ');
                        else {
                            ctx.waitTicks(3);
                            ctx.runOnClient(mc -> around(mc, view, 3.4));
                        }
                        checkedShot(ctx, "karaoke_" + r);
                        ctx.runOnClient(SceneShots::restore);
                    }
                }
                String after = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g == null ? "noGirl" : "session=" + (g.getSession() != null);
                });
                sp.getServer().runOnServer(SceneStage::stop);
                boolean ok = start.equals("started") && path.toString().equals("upbeat>duet>score>ended") && blocked.isEmpty() && after.equals("session=false");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK karaoke start={} path={} blocked=[{}] {} {}", start, path, blocked.toString().trim(), after, ok ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            if (TestPlan.want("date_days")) {
                StringBuilder dd = new StringBuilder();
                boolean ddOk = true;
                sp.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set 6000")); // (noon: not gym-day morning)
                var dateSpots = new java.util.ArrayList<>(com.beckytidus.girlfriendmod.interaction.DateDay.SPOTS);
                dateSpots.add(com.beckytidus.girlfriendmod.interaction.DateDay.spot("paris")); // (and a trip: a World Tour city)
                for (var spot : dateSpots) {
                    String place = spot.place();
                    var at = sp.getServer().computeOnServer(server -> {
                        if (com.beckytidus.girlfriendmod.city.Districts.load(server, place) == null) buildDistrict(server, place);
                        return com.beckytidus.girlfriendmod.interaction.DateDay.arrival(server, spot); // (where the date happens)
                    });
                    if (at == null) {
                        dd.append(place).append(": notbuilt | ");
                        ddOk = false;
                        continue;
                    }
                    int asked0 = com.beckytidus.girlfriendmod.interaction.DateDay.asked, acc0 = com.beckytidus.girlfriendmod.interaction.DateDay.accepted;
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                        var g = liveGirl(server, pl);
                        if (g.getSession() != null) g.getSession().stop(pl);
                        g.stopRiding();
                        g.setNoAi(false);
                        com.beckytidus.girlfriendmod.util.FarMove.to(g, 1.5, SceneStage.Y + 1, 1.5);
                        g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
                        g.setMoodLevel(0); // (her date still starts: saying yes puts her in the mood for it)
                        g.wearTemporarily("", 0);
                        g.asks().cancel(pl, true); // (anything else she was about to ask you: a picnic of her own once got the yes)
                        com.beckytidus.girlfriendmod.interaction.DateDay.forcePlace = place;
                    });
                    // her date-day question, and no other, gets the yes
                    for (int w = 0; w < 200 && com.beckytidus.girlfriendmod.interaction.DateDay.asked == asked0; w += 10) {
                        sp.getServer().runOnServer(server -> {
                            var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(server.getPlayerList().getPlayers().get(0));
                            if (g != null && com.beckytidus.girlfriendmod.interaction.DateDay.asked == asked0 && g.asks().busy()) g.asks().cancel(server.getPlayerList().getPlayers().get(0), true);
                        });
                        waitServerTicks(ctx, sp, 10);
                    }
                    String asking = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        // the girl who asked (a spare one the test made can be about too)
                        var id = com.beckytidus.girlfriendmod.interaction.DateDay.lastAsker;
                        var e = id == null ? null : server.overworld().getEntity(id);
                        var g = e instanceof GirlFriendEntity gg ? gg : com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g == null) return "noGirl";
                        boolean a = g.asks().busy() && com.beckytidus.girlfriendmod.interaction.DateDay.asked > asked0;
                        if (a) g.asks().answer(pl, g.asks().seq(), true);
                        return "asking=" + a;
                    });
                    waitServerTicks(ctx, sp, 100);
                    String there = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        // the girl who went on the date (not just whichever of his is nearest)
                        var id = com.beckytidus.girlfriendmod.interaction.DateDay.lastGirl;
                        var e = id == null ? null : server.overworld().getEntity(id);
                        var g = e instanceof GirlFriendEntity gg ? gg : com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g == null) return " noGirl";
                        String sig = g.getClothesSignature();
                        boolean dressed = switch (spot.date()) {
                            case "beach_yoga" -> com.beckytidus.girlfriendmod.interaction.SceneActions.inGymSet(g);
                            case "fashion_show" -> com.beckytidus.girlfriendmod.interaction.SceneActions.inRunwayLook(g);
                            default -> sig.startsWith(spot.outfit().substring(0, spot.outfit().indexOf(':') + 1));
                        };
                        return " there=" + (pl.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(at)) < 3)
                            + " date=" + (g.getSession() == null ? "none" : g.getSession().def().id)
                            + " dressed=" + dressed + " herNear=" + (g.distanceTo(pl) < 4) + " inWall=" + (g.isInWall() || pl.isInWall())
                            + " diary=" + (!g.life().diaryEntries().isEmpty() && g.life().diaryEntries().get(g.life().diaryEntries().size() - 1)
                                .contains("We went to " + com.beckytidus.girlfriendmod.interaction.DateDay.where(spot) + ":"));
                    });
                    ctx.runOnClient(mc -> mc.gui.setScreen(null));
                    ctx.waitTicks(20);
                    // the picture: the two of you from outside, at an angle where you're not in front of her
                    float view = ctx.computeOnClient(mc -> {
                        mc.gui.setScreen(null);
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                        for (float off : new float[]{30, -30, 65, -65, 110, -110}) {
                            around(mc, off, 4.2);
                            if (nearestInTheWay(mc) >= 0.7) return off;
                        }
                        return 999f;
                    });
                    if (view != 999f) {
                        ctx.waitTicks(3);
                        ctx.runOnClient(mc -> around(mc, view, 4.2));
                    }
                    // (the checks are done: a picture with holes from the lens may be taken again through your eyes, from
                    // where the lens was; you're put back after)
                    retakeMayMoveYou = true;
                    try {
                        checkedShot(ctx, "date_day_" + place);
                    } finally {
                        retakeMayMoveYou = false;
                    }
                    ctx.runOnClient(SceneShots::restore);
                    String girls = sp.getServer().computeOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        return String.valueOf(server.overworld().getEntities(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, x -> x.isAlive() && x.isOwnedBy(pl)).size());
                    });
                    String r = asking + there + (view == 999f ? " view=blocked" : "") + " asked+" + (com.beckytidus.girlfriendmod.interaction.DateDay.asked - asked0) + " accepted+" + (com.beckytidus.girlfriendmod.interaction.DateDay.accepted - acc0);
                    if (!r.equals("asking=true there=true date=" + spot.date() + " dressed=true herNear=true inWall=false diary=true asked+1 accepted+1")) ddOk = false;
                    dd.append(place).append(": ").append(r).append(" (his girls: ").append(girls).append(") | ");
                    sp.getServer().runOnServer(server -> {
                        var pl = server.getPlayerList().getPlayers().get(0);
                        com.beckytidus.girlfriendmod.interaction.DateDay.forcePlace = null;
                        var g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
                        if (g != null) {
                            if (g.getSession() != null) g.getSession().stop(pl);
                            g.wearTemporarily("", 0);
                            g.setMoodLevel(80);
                        }
                    });
                    ctx.waitTicks(10);
                }
                sp.getServer().runOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    dropTestGirl();
                    var her = SceneStage.girl();
                    if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                    pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                });
                ctx.runOnClient(SceneShots::restore);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK date_days {} {}", dd, ddOk ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            if (TestPlan.want("gym_outfits")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String[] gym = {"scrunch_dolphin_set", "scrunch_biker_set", "retro_booty_shorts", "seamless_leggings_set", "zip_jacket_gym_set",
                    "oversized_hoodie_set", "puffer_leggings_set", "denim_jacket_skirt", "off_shoulder_knit_dress",
                    "string_bikini", "micro_string_bikini", "leopard_bikini", "tube_top", "cutout_monokini", "tube_top_micro_shorts", "crop_cami_micro_skirt",
                    "tube_top:D9A55B:2B1A10:leopard;skirt:1E1E22:FFFFFF:solid", // (a look: the leopard pattern on a top, with a plain skirt)
                    "courier_crop_uniform", "laceup_shorts_crop_tank", "vinyl_corset_set", "corset_vinyl_leggings", "latex_catsuit", "plunge_monokini",
                    // the new tops, bottoms and boots, worn as looks
                    "striped_offshoulder_crop:F4F0E8:F4F0E8:solid;grommet_belt_shorts:1E1E22:1E1E22:solid;pink_striped_thigh_highs:F4F0E8:1E1E22:solid",
                    "cropped_moto_jacket:1E1E22:1E1E22:solid;embroidered_bike_shorts:1E1E22:1E1E22:solid;thigh_high_fishnets:1E1E22:1E1E22:solid",
                    "turtleneck_crop:E8DCCB:E8DCCB:solid;pleated_skirt:5A4632:5A4632:solid;buckle_platform_boots:1E1E22:1E1E22:solid",
                    // the ones made with Gemini
                    "sling_swimsuit", "leopard_micro_bikini", "cutout_trim_micro_bikini", "plunge_ladder_monokini", "latex_zip_catsuit", "latex_halter_mini_dress",
                    "lace_trim_bodysuit", "latex_corset_garter_shorts", "latex_corset_leather_leggings", "crop_tank_laceup_shorts", "delivery_crop_uniform",
                    "latex_corset_garter_shorts:1E1E22:1E1E22:solid;lace_top_fishnets:1E1E22:1E1E22:solid;gothic_lace_choker:1E1E22:1E1E22:solid;delivery_cap:5B3A22:5B3A22:solid",
                    // the latex finish: glossy and skin-tight, on a catsuit (black, and red) with boots, and on a skirt
                    "latex_zip_catsuit:141418:141418:latex;buckle_platform_boots:1E1E22:1E1E22:latex",
                    "latex_catsuit:C8102E:C8102E:latex",
                    "tube_top:F4F0E8:F4F0E8:solid;skirt:1E1E22:1E1E22:latex",
                    // from his pictures of 2 December (the gown with the gothic choker), each also with her hair black and orange
                    "side_tie_bikini", "halter_crop_biker_set", "laceup_slit_gown:1E1E22:1E1E22:solid;gothic_lace_choker:1E1E22:1E1E22:solid", "floral_pajama_romper",
                    "fitted_top_skinny_jeans", "crop_tee_lounge_set", "seaweed_tie_front_set",
                    // his second set of 2 December (the long-sleeve bodysuit with fishnet tights, as in his picture)
                    "bow_corset_garter_set", "high_neck_bodysuit:2C2E36:2C2E36:solid;thin_fishnet_tights:1E1E22:1E1E22:solid", "high_neck_sleeveless_bodysuit", "scoop_highcut_bodysuit", "tie_front_crop_set", "zip_long_sleeve_set", "collar_tee_pleated_skirt", "pastel_print_bikini", "striped_micro_bikini", "tricolour_flag_bikini", "banded_bralette_set", "heather_band_set", "floral_underwire_set", "metallic_triangle_bikini", "sparkle_plunge_sling", "coral_lace_garter_set", "oring_halter_lace_set",
                    // gold and metallic (2 December): baked-in metal, and the metallic and sequin finishes on plain pieces
                    "liquid_gold_slip_dress", "gold_sequin_mini_dress", "chrome_halter_top:C6CCDE:C6CCDE:solid;chrome_mini_skirt:C6CCDE:C6CCDE:solid", "rose_gold_bikini",
                    "black_gold_trim_bodysuit", "gold_gym_set", "silver_sequin_jumpsuit", "champagne_satin_set",
                    "tube_top:E0B040:E0B040:metallic;skirt:C6CCDE:C6CCDE:metallic", "tshirt:E8A0B8:E8A0B8:sequins;skirt:1E1E22:1E1E22:sequins"};
                java.util.Set<String> twoTone = java.util.Set.of("side_tie_bikini", "halter_crop_biker_set", "laceup_slit_gown", "floral_pajama_romper", "fitted_top_skinny_jeans", "crop_tee_lounge_set");
                StringBuilder worn = new StringBuilder();
                int wornOk = 0;
                for (String id : gym) {
                    String sig = sp.getServer().computeOnServer(server -> {
                        var g = SceneStage.girl();
                        var pl = server.getPlayerList().getPlayers().get(0);
                        var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothing(id.split(":")[0]);
                        if (g == null || def == null) return "missing";
                        String c = String.format("%06X", def.defaultColor & 0xFFFFFF);
                        g.setHairDirect(twoTone.contains(id.split(":")[0]) ? "layered=1A1618-E0601C" : "");
                        g.setBustSize(1.4f);
                        g.asks().cancel(pl, true); // (no question of hers, and no begging pose, in the pictures)
                        g.triggerEmote(GirlFriendEntity.EMOTE_NONE, 0);
                        g.wearTemporarily(id.contains(":") ? id : id + ":" + c + ":" + c + ":solid", 2400);
                        if (!pl.isPassenger()) pl.teleportTo(server.overworld(), g.getX() + 5, pl.getY(), g.getZ() - 3, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
                        return g.getClothesSignature();
                    });
                    String shotName = !id.contains(":") ? id : id.contains(":leopard") ? "leopard_" + id.split(":")[0]
                        : id.contains(":latex") ? "latex_" + id.split(":")[0] : "look_" + id.split(":")[0];
                    boolean on = sig.contains(id) && (!twoTone.contains(id.split(":")[0]) || sig.contains("hair=layered=1A1618-E0601C"));
                    if (on) wornOk++;
                    worn.append(shotName).append(on ? " on" : " NOT ON").append("; ");
                    ctx.waitTicks(10);
                    float[] views = {15, 80, 195};
                    String[] names = {"front", "side", "back"};
                    for (int v = 0; v < 3; v++) {
                        float off = views[v];
                        ctx.runOnClient(mc -> around(mc, off, 2.3));
                        ctx.waitTicks(3);
                        ctx.runOnClient(mc -> around(mc, off, 2.3));
                        checkedShot(ctx, "gym_" + shotName + "_" + names[v]);
                    }
                }
                // the Seaweed top's knot: real cloth under her bust, close up, at two bust sizes; drawn by the game each frame
                StringBuilder knot = new StringBuilder();
                boolean knotOk = true;
                for (float bs : new float[]{1.0f, 2.2f}) {
                    sp.getServer().runOnServer(server -> {
                        var g = SceneStage.girl();
                        if (g == null) return;
                        g.setHairDirect("");
                        g.setBustSize(bs);
                        g.wearTemporarily("seaweed_tie_front_set:F4F0E8:F4F0E8:solid", 2400);
                    });
                    ctx.waitTicks(10);
                    long k0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.KnotModel.drawn);
                    for (float off : new float[]{8, 60}) {
                        ctx.runOnClient(mc -> around(mc, off, 1.25));
                        ctx.waitTicks(3);
                        ctx.runOnClient(mc -> around(mc, off, 1.25));
                        checkedShot(ctx, "gym_seaweed_knot_" + (bs > 1.5f ? "full" : "natural") + "_" + (off < 30 ? "front" : "side"));
                    }
                    long k1 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.KnotModel.drawn);
                    knot.append(" bust").append(bs).append(" knotsDrawn=").append(k1 - k0);
                    knotOk &= k1 - k0 > 0;
                }
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.wearTemporarily("", 0);
                        g.setBustSize(1f);
                    }
                    SceneStage.stop(server);
                });
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK seaweed_knot{} {}", knot, knotOk ? "PASS" : "FAIL");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK gym_outfits {} {}", worn, wornOk == gym.length ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            // the fashion show: she tries on look after look (each a different one, really worn), you keep one and it's hers
            // (in her wardrobe, still on after the show); a second show sent back to her own clothes leaves her as she was
            if (TestPlan.want("fashion_show")) {
                // (the "dress for the weather" setting puts a coat over her outfit up where it's cold: off for this)
                // (and the game's calendar can be in December, when outdoors is "cold" and her saved winter outfit goes on
                // instead: the season's snow off too, for this)
                boolean autoWas = com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits, snowWas = com.beckytidus.girlfriendmod.util.ModSettings.winterSnow;
                com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits = false;
                com.beckytidus.girlfriendmod.util.ModSettings.winterSnow = false;
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                String[] before = new String[1];
                int tried0 = com.beckytidus.girlfriendmod.interaction.SceneActions.triedOn; // (before the show: her first try-on comes right as it starts)
                net.minecraft.world.item.ItemStack[] hers = new net.minecraft.world.item.ItemStack[9];
                String start = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("fashion_show");
                    if (g == null || def == null) return g == null ? "noGirl" : "noScene";
                    g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
                    g.wearTemporarily("", 0);
                    // (her saved pyjamas / swimwear / cold-weather outfit would replace the look up here where it's
                    // cold: put away for the test, and everything put back after)
                    for (int i = 0; i < 9 && i < g.getWardrobe().getContainerSize(); i++) hers[i] = g.getWardrobe().getItem(i).copy();
                    for (int i = 6; i < 9 && i < g.getWardrobe().getContainerSize(); i++) g.getWardrobe().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
                    g.refreshClothes();
                    before[0] = g.getClothesSignature();
                    String why = g.startInteraction(pl, def, true);
                    return why == null ? "started" : why;
                });
                ctx.waitTicks(20);
                java.util.function.IntFunction<String> pick = idx -> sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    var g = SceneStage.girl();
                    if (g == null || g.getSession() == null) return "none";
                    g.getSession().choose(pl, idx);
                    return g.getSession() == null ? "ended" : g.getSession().stage().id;
                });
                java.util.function.Supplier<String> wearing = () -> sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g == null ? "" : g.getClothesSignature();
                });
                java.util.Set<String> looks = new java.util.LinkedHashSet<>();
                StringBuilder inTheWay = new StringBuilder();
                StringBuilder path = new StringBuilder(), lookLog = new StringBuilder();
                for (int round = 0; round < 4; round++) {
                    String r = pick.apply(0); // "Show me!"
                    path.append(r).append('>');
                    ctx.waitTicks(10);
                    String sig = wearing.get();
                    String first = sig.contains(":") ? sig.substring(0, sig.indexOf(':')) : sig;
                    looks.add(first);
                    lookLog.append(first).append(' ');
                    // (from her front-left: straight in front of her, you'd be standing in the way)
                    ctx.runOnClient(mc -> { mc.gui.setScreen(null); if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); around(mc, 45, 2.6); });
                    ctx.waitTicks(3);
                    ctx.runOnClient(mc -> around(mc, 45, 2.6));
                    double gap = ctx.computeOnClient(SceneShots::nearestInTheWay);
                    if (gap < 0.7) inTheWay.append(round + 1).append('=').append(String.format(java.util.Locale.ROOT, "%.2f", gap)).append(' ');
                    checkedShot(ctx, "fashion_show_look" + (round + 1));
                    if (round < 3) {
                        path.append(pick.apply(0)).append('>'); // "Next one!"
                        ctx.waitTicks(10);
                    }
                }
                String keptLook = wearing.get();
                String keptId = keptLook.contains(":") ? keptLook.substring(0, keptLook.indexOf(':')) : "";
                int kept0 = com.beckytidus.girlfriendmod.interaction.SceneActions.kept;
                path.append(pick.apply(2)).append('>'); // "Keep that one on"
                ctx.waitTicks(10);
                path.append(pick.apply(0)); // "Done"
                ctx.waitTicks(10);
                String keptCheck = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return "noGirl";
                    var slot = com.beckytidus.girlfriendmod.item.Clothing.read(g.getWardrobe().getItem(5));
                    // still on: her everyday look has it, and so does what you see unless the weather has her in her
                    // coat (or the pool / bed outfit) right there
                    boolean seen = !g.clothesContext().isEmpty() || g.getClothesSignature().contains(keptId + ":");
                    return "inWardrobe=" + (slot != null && slot.template().equals(keptId)) + " temp=" + !g.getTempOutfit().isEmpty()
                        + " stillOn=" + (g.everydayLook().contains(keptId + ":") && seen) + " session=" + (g.getSession() != null)
                        + (g.clothesContext().isEmpty() ? "" : " (weather: " + g.clothesContext() + ")");
                });
                ctx.runOnClient(mc -> around(mc, 200, 2.4));
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> around(mc, 200, 2.4));
                double gapBack = ctx.computeOnClient(SceneShots::nearestInTheWay);
                if (gapBack < 0.7) inTheWay.append("back=").append(String.format(java.util.Locale.ROOT, "%.2f", gapBack));
                checkedShot(ctx, "fashion_show_kept_back");
                // the second show: one look, then back to her own clothes
                String back = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g == null) return "noGirl";
                    // (her everyday look: the weather can put her coat on partway through, as it once did)
                    String mine = g.everydayLook();
                    String why = g.startInteraction(pl, com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("fashion_show"), true);
                    return why == null ? mine : "notStarted:" + why;
                });
                ctx.waitTicks(20);
                pick.apply(0);
                ctx.waitTicks(10);
                String trying = wearing.get();
                String endR = pick.apply(3); // "Back to your own clothes"
                ctx.waitTicks(10);
                String after = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g == null ? "" : g.everydayLook() + (g.getTempOutfit().isEmpty() ? "" : " (still trying something on)");
                });
                ctx.runOnClient(SceneShots::restore);
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) {
                        if (g.getSession() != null) g.getSession().stop(server.getPlayerList().getPlayers().get(0));
                        for (int i = 0; i < 9 && i < g.getWardrobe().getContainerSize(); i++) g.getWardrobe().setItem(i, hers[i] == null ? net.minecraft.world.item.ItemStack.EMPTY : hers[i]);
                        g.wearTemporarily("", 0); // (back in exactly what she had on before the show)
                    }
                    SceneStage.stop(server);
                });
                com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits = autoWas;
                com.beckytidus.girlfriendmod.util.ModSettings.winterSnow = snowWas;
                int tried = com.beckytidus.girlfriendmod.interaction.SceneActions.triedOn - tried0;
                boolean ok = start.equals("started") && path.toString().equals("show>changing>show>changing>show>changing>show>keep>ended")
                    && looks.size() == 4 && !keptId.isEmpty() && com.beckytidus.girlfriendmod.interaction.SceneActions.kept == kept0 + 1
                    && keptCheck.startsWith("inWardrobe=true temp=false stillOn=true session=false")
                    && !back.startsWith("notStarted") && !trying.equals(back) && endR.equals("ended") && after.equals(back) && tried == 5 && inTheWay.isEmpty(); // (four looks, then one in the second show: no look put on twice)
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK fashion_show start={} path={} looks={} kept={} {} tried={} inTheWay=[{}] second: own={} trying={} end={} after={} {}",
                    start, path, lookLog.toString().trim(), keptId, keptCheck, tried, inTheWay.toString().trim(), back, trying, endR, after, ok ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            // her question while you're in another screen (her figure menu here; it was the cooking game once, and the
            // question closed it): it waits, and opens when you close the menu
            if (TestPlan.want("ask_waits")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int gid = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getId());
                ctx.runOnClient(mc -> {
                    for (var e : mc.level.entitiesForRendering())
                        if (e instanceof GirlFriendEntity g && g.getId() == gid) mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null));
                });
                ctx.waitTicks(5);
                int waited0 = com.beckytidus.girlfriendmod.client.extra.AskQueue.waited;
                boolean[] yes = {false}, asked = {false};
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (g != null) {
                        g.asks().cancel(pl, true); // (anything she was already about to ask)
                        asked[0] = g.asks().askNow(pl, "Quick question~ test?", () -> yes[0] = true, () -> { });
                    }
                });
                ctx.waitTicks(10);
                String during = ctx.computeOnClient(mc -> (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName())
                    + " waiting=" + com.beckytidus.girlfriendmod.client.extra.AskQueue.waiting());
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                ctx.waitTicks(5);
                String after = ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName());
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) g.asks().answer(server.getPlayerList().getPlayers().get(0), g.asks().seq(), true);
                });
                ctx.waitTicks(5);
                ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen) mc.gui.setScreen(null); });
                sp.getServer().runOnServer(SceneStage::stop);
                boolean ok = asked[0] && during.equals("FigureScreen waiting=true") && after.equals("AskScreen") && yes[0]
                    && com.beckytidus.girlfriendmod.client.extra.AskQueue.waited == waited0 + 1;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK ask_waits asked={} during={} afterClosing={} answered={} {}", asked[0], during, after, yes[0], ok ? "PASS" : "FAIL");
                ctx.waitTicks(10);
            }
            // the latex finish: skin-tight (a skirt's flare, drawn on the layer that sits out from her, comes in onto her body:
            // nothing of it left out there) and glossy (a latex catsuit looks clearly different from the same one plain)
            if (TestPlan.want("latex_finish")) {
                int[] lx = ctx.computeOnClient(mc -> {
                    var skin = net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/girlfriend_base.png");
                    String ref = "tube_top:F4F0E8:F4F0E8:solid", plain = ref + ";skirt:1E1E22:1E1E22:solid", latex = ref + ";skirt:1E1E22:1E1E22:latex";
                    return new int[]{
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differOn(skin, ref, plain, true),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differOn(skin, ref, latex, true),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differOn(skin, ref, plain, false),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differOn(skin, ref, latex, false),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differOn(skin, "latex_zip_catsuit:141418:141418:solid", "latex_zip_catsuit:141418:141418:latex", false)};
                });
                boolean ok = lx[0] > 200 && lx[1] == 0 && lx[3] > lx[2] && lx[4] > 2000;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK latex_finish skirtOuter plain={} latex={} skirtOnHer plain={} latex={} catsuitShine={} {}",
                    lx[0], lx[1], lx[2], lx[3], lx[4], ok ? "PASS" : "FAIL");
            }
            if (TestPlan.want("figure_shapes")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int fsId = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g == null) return -1;
                    g.setBustSize(1.8f);
                    g.setRearSize(1.8f);
                    g.setHipsSize(1.5f);
                    g.setBustShape(0);
                    g.setRearShape(0);
                    return g.getId();
                });
                ctx.waitTicks(5);
                float[] slidersBefore = new float[5];
                ctx.runOnClient(mc -> {
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg && gg.getId() == fsId) g = gg;
                    if (g == null) return;
                    var fs = new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
                    mc.gui.setScreen(fs);
                    System.arraycopy(fs.testValues(), 0, slidersBefore, 0, 5);
                    fs.cycleBust();
                    fs.cycleBust();
                    fs.cycleRear();
                    fs.cycleRear();
                    fs.cycleRear();
                    fs.setBelly(1);
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("figure_shapes_menu");
                String picked = sp.getServer().computeOnServer(server -> {
                    var g = SceneStage.girl();
                    return g == null ? "none" : "bust=" + g.getBustShape() + " rear=" + g.getRearShape() + " belly=" + g.getBellyShape() + " sizes=" + g.getBustSize() + "/" + g.getRearSize() + "/" + g.getHipsSize();
                });
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                // the painted bust (the usual look) follows the shape
                int[] diffs = ctx.computeOnClient(mc -> {
                    var skin = net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "textures/entity/girlfriend_base.png");
                    return new int[]{com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differ(skin, "bust=2.0", "bust=2.0;bshape=2"),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differ(skin, "bust=2.0", "bust=2.0;bshape=3"),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differ(skin, "bust=2.0", "bust=2.0"),
                        com.beckytidus.girlfriendmod.client.clothes.ClothesTextures.differ(skin, "bust=2.0", "bust=2.0;bshape=4")};
                });
                // every rear shape from behind, every bust shape from the side (round figure on)
                String[] rearNames = {"natural", "round_perky", "heart", "bubble"}, bustNames = {"natural", "round", "teardrop", "perky", "full_forward"};
                for (int i = 0; i < 4; i++) {
                    int si = i;
                    sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setRearShape(si); });
                    ctx.waitTicks(4);
                    ctx.runOnClient(mc -> around(mc, 180, 2.4));
                    ctx.waitTicks(3);
                    ctx.runOnClient(mc -> around(mc, 180, 2.4));
                    ctx.takeScreenshot("figure_rear_" + rearNames[i]);
                }
                boolean wasRound = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.FigureLook.isRound());
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.FigureLook.round = true);
                long shells0 = com.beckytidus.girlfriendmod.client.parts.BodyPartLayer.bustShells;
                for (int i = 0; i < bustNames.length; i++) {
                    int si = i;
                    sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setBustShape(si); });
                    ctx.waitTicks(4);
                    ctx.runOnClient(mc -> around(mc, 75, 2.2));
                    ctx.waitTicks(3);
                    ctx.runOnClient(mc -> around(mc, 75, 2.2));
                    ctx.takeScreenshot("figure_bust_" + bustNames[i]);
                }
                long shells = com.beckytidus.girlfriendmod.client.parts.BodyPartLayer.bustShells - shells0;
                ctx.runOnClient(mc -> { com.beckytidus.girlfriendmod.client.parts.FigureLook.round = wasRound; restore(mc); });
                // her belly as it is and smooth, from the front and the side (in her bikini, so it shows)
                long[] smoothDrawn = new long[2];
                for (int b = 0; b < 2; b++) {
                    int bi = b;
                    sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setBustShape(0); g.setRearShape(0); g.setBellyShape(bi); } });
                    ctx.waitTicks(4);
                    long r0 = com.beckytidus.girlfriendmod.client.parts.FigureModel.smoothRows;
                    for (int v = 0; v < 2; v++) {
                        int yawV = v == 0 ? 20 : 95;
                        ctx.runOnClient(mc -> around(mc, yawV, 2.2));
                        ctx.waitTicks(3);
                        ctx.runOnClient(mc -> around(mc, yawV, 2.2));
                        ctx.takeScreenshot("figure_belly_" + (bi == 0 ? "as_is" : "smooth") + (v == 0 ? "_front" : "_side"));
                    }
                    smoothDrawn[b] = com.beckytidus.girlfriendmod.client.parts.FigureModel.smoothRows - r0;
                }
                ctx.runOnClient(SceneShots::restore);
                // the command (the editor's "copy to game") and the export the editor reads
                String exported = sp.getServer().computeOnServer(server -> {
                    var pl = server.getPlayerList().getPlayers().get(0);
                    server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend figure shape 1 2 1");
                    var g = SceneStage.girl();
                    try {
                        var f = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_looks.json");
                        var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject().getAsJsonObject(g.getUUID().toString());
                        return o.get("bustShape").getAsString() + "/" + o.get("rearShape").getAsString() + "/" + o.get("bellyShape").getAsString() + " onHer=" + g.getBustShape() + "/" + g.getRearShape() + "/" + g.getBellyShape();
                    } catch (Exception e) {
                        return "no export: " + e;
                    }
                });
                boolean ok = picked.equals("bust=2 rear=3 belly=1 sizes=1.8/1.8/1.5") && slidersBefore[0] == 1.8f && diffs[0] > 30 && diffs[1] > 30 && diffs[2] == 0 && diffs[3] > 30 && shells >= 5
                    && smoothDrawn[0] == 0 && smoothDrawn[1] > 0 && exported.equals("Round/Heart/Smooth onHer=1/2/1");
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK figure_shapes picked: {} paintedDiffs={},{},{} shells={} smoothRows={},{} exported={} {}", picked, diffs[0], diffs[1], diffs[2], shells,
                    smoothDrawn[0], smoothDrawn[1], exported, ok ? "PASS" : "FAIL");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) {
                        g.setBustShape(0);
                        g.setRearShape(0);
                        g.setBellyShape(0);
                    }
                    SceneStage.stop(server);
                });
                ctx.waitTicks(10);
            }
            if (TestPlan.want("ui_figure_round")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
                ctx.waitTicks(20);
                int figId = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getId());
                float[][] vals = new float[3][];
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.parts.FigureLook.round = false;
                    com.beckytidus.girlfriendmod.client.parts.FigureLook.saved = null;
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg && gg.getId() == figId) g = gg;
                    if (g == null) return;
                    var fs = new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
                    mc.gui.setScreen(fs);
                    vals[0] = fs.testValues();
                    fs.toggleRound();
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_figure_round_menu");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) vals[1] = new float[]{g.getBustSize(), g.getHipsSize(), g.getWaistSize(), g.getRearSize(), g.getThighSize()};
                });
                ctx.runOnClient(mc -> { mc.gui.setScreen(null); face(mc, 1.05, 2.0); });
                ctx.waitTicks(3);
                ctx.runOnClient(mc -> face(mc, 1.05, 2.0));
                ctx.takeScreenshot("ui_figure_round_front");
                // all the way around her, close up (you step out of the picture)
                String[] sides = {"left", "right", "back", "three_quarter"};
                float[] offs = {90, -90, 180, 40};
                for (int i = 0; i < sides.length; i++) {
                    float off = offs[i];
                    ctx.runOnClient(mc -> around(mc, off, 2.3));
                    ctx.waitTicks(3);
                    ctx.runOnClient(mc -> around(mc, off, 2.3));
                    ctx.takeScreenshot("ui_figure_round_" + sides[i]);
                }
                ctx.runOnClient(mc -> {
                    restore(mc);
                    GirlFriendEntity g = null;
                    for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg && gg.getId() == figId) g = gg;
                    if (g == null) return;
                    var fs = new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
                    mc.gui.setScreen(fs);
                    fs.toggleRound();
                    mc.gui.setScreen(null);
                });
                ctx.waitTicks(10);
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    if (g != null) vals[2] = new float[]{g.getBustSize(), g.getHipsSize(), g.getWaistSize(), g.getRearSize(), g.getThighSize()};
                });
                boolean on = vals[1] != null && java.util.Arrays.equals(vals[1], com.beckytidus.girlfriendmod.client.parts.FigureLook.ROUND);
                boolean back = vals[0] != null && vals[2] != null && java.util.Arrays.equals(vals[0], vals[2]);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK figure_round before={} on={} after={} roundNow={} {}", java.util.Arrays.toString(vals[0]),
                    java.util.Arrays.toString(vals[1]), java.util.Arrays.toString(vals[2]), com.beckytidus.girlfriendmod.client.parts.FigureLook.round, on && back && !com.beckytidus.girlfriendmod.client.parts.FigureLook.round ? "PASS" : "FAIL");
                ctx.takeScreenshot("ui_figure_round_off");
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
            }
            // her menus: the 3D preview (turned by dragging) in the figure sliders, the wardrobe, hair and the main menu
            if (TestPlan.want("ui_menus")) {
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_front"));
                ctx.waitTicks(20);
                String[] menus = {"figure", "wardrobe", "hair", "main"};
                float[] spins = {0, 140, 260};
                for (String menu : menus) {
                    for (float spin : spins) {
                        ctx.runOnClient(mc -> {
                            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                            GirlFriendEntity g = null;
                            for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) g = gg;
                            if (g == null) return;
                            com.beckytidus.girlfriendmod.client.screen.HerPreview.setSpin(spin);
                            mc.gui.setScreen(switch (menu) {
                                case "figure" -> new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
                                case "wardrobe" -> new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(g, null);
                                case "hair" -> new com.beckytidus.girlfriendmod.client.screen.HairScreen(g, null);
                                default -> new com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen(g);
                            });
                        });
                        ctx.waitTicks(5);
                        ctx.takeScreenshot("ui_menus_" + menu + "_" + (int) spin);
                    }
                }
                // dragging her with the real mouse turns her, in every menu: in the test window, then full HD with
                // automatic GUI scale like a real fullscreen game
                StringBuilder dragLog = new StringBuilder();
                boolean dragOk = true;
                int[] winWas = ctx.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.guiScale().get()});
                for (int pass = 0; pass < 2; pass++) {
                if (pass == 1) {
                    ctx.runOnClient(mc -> mc.options.guiScale().set(0));
                    ctx.getInput().resizeWindow(1920, 1080);
                    ctx.waitTicks(5);
                    dragLog.append(" | 1920x1080 auto:");
                }
                for (String menu : menus) {
                    ctx.runOnClient(mc -> {
                        GirlFriendEntity g = null;
                        for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) g = gg;
                        if (g == null) return;
                        com.beckytidus.girlfriendmod.client.screen.HerPreview.setSpin(0);
                        com.beckytidus.girlfriendmod.client.screen.HerPreview.testClicks = 0;
                        com.beckytidus.girlfriendmod.client.screen.HerPreview.testDrags = 0;
                        mc.gui.setScreen(switch (menu) {
                            case "figure" -> new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
                            case "wardrobe" -> new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(g, null);
                            case "hair" -> new com.beckytidus.girlfriendmod.client.screen.HairScreen(g, null);
                            default -> new com.beckytidus.girlfriendmod.client.screen.GirlfriendScreen(g);
                        });
                    });
                    ctx.waitTicks(5);
                    double[] at = ctx.computeOnClient(mc -> {
                        int[] b = com.beckytidus.girlfriendmod.client.screen.HerPreview.box();
                        double sc = mc.getWindow().getGuiScale();
                        return new double[]{(b[0] + b[2]) / 2.0 * sc, (b[1] + b[3]) / 2.0 * sc};
                    });
                    ctx.getInput().setCursorPos(at[0], at[1]);
                    ctx.waitTicks(1);
                    ctx.getInput().holdMouse(0);
                    ctx.waitTicks(1);
                    for (int k = 0; k < 6; k++) {
                        ctx.getInput().moveCursor(25, 0);
                        ctx.waitTicks(1);
                    }
                    ctx.getInput().releaseMouse(0);
                    ctx.waitTicks(2);
                    String r = ctx.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%s spin=%.0f clicks=%d drags=%d",
                        menu, com.beckytidus.girlfriendmod.client.screen.HerPreview.spin(), com.beckytidus.girlfriendmod.client.screen.HerPreview.testClicks,
                        com.beckytidus.girlfriendmod.client.screen.HerPreview.testDrags));
                    float turned = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.screen.HerPreview.spin());
                    dragOk &= Math.abs(turned) > 20;
                    dragLog.append(" [").append(r).append("]");
                    ctx.takeScreenshot("ui_menus_" + menu + "_dragged" + (pass == 1 ? "_hd" : ""));
                }
                }
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK drag_turn{} {}", dragLog, dragOk ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.options.guiScale().set(winWas[2]));
                ctx.getInput().resizeWindow(winWas[0], winWas[1]);
                ctx.waitTicks(5);
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    com.beckytidus.girlfriendmod.client.screen.HerPreview.setSpin(0);
                });
                sp.getServer().runOnServer(SceneStage::stop);
                // the blackjack panel: small, in the corner, the two of you and the chat still visible
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "blackjack_lap"));
                ctx.waitTicks(30);
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.blackjack.BlackjackScreen(new net.minecraft.core.BlockPos(0, SceneStage.Y + 1, 0)));
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_menus_blackjack");
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                sp.getServer().runOnServer(SceneStage::stop);
                // the wardrobe really works: search, wear, take off by clicking again, recolour, surprise me (checked against what she's wearing on the server)
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    var sg = SceneStage.girl();
                    var g = sg == null ? null : mc.level.getEntity(sg.getId()) instanceof com.beckytidus.girlfriendmod.entity.GirlFriendEntity cg ? cg : null;
                    if (g != null) mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.screen.DressUpScreen(g, null));
                });
                ctx.waitTicks(3);
                final String[] picked = {""};
                ctx.runOnClient(mc -> {
                    if (!(mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.DressUpScreen ds)) return;
                    ds.testSearch("hoodie");
                    var listed = ds.testListed();
                    if (!listed.isEmpty()) {
                        picked[0] = listed.get(0);
                        ds.testPick(picked[0]);
                    }
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK wardrobe_search found={} first={} {}", listed.size(), picked[0], !listed.isEmpty() ? "PASS" : "FAIL");
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_menus_wardrobe_search");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    boolean wearing = false;
                    if (g != null) for (var piece : g.getWardrobePieces()) wearing |= piece != null && piece.template().equals(picked[0]);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK wardrobe_wear '{}' onServer={} {}", picked[0], wearing, wearing ? "PASS" : "FAIL");
                });
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.DressUpScreen ds) ds.testPick(picked[0]); // click it again: off
                });
                ctx.waitTicks(10);
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    boolean wearing = false;
                    if (g != null) for (var piece : g.getWardrobePieces()) wearing |= piece != null && piece.template().equals(picked[0]);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK wardrobe_toggle_off stillWearing={} {}", wearing, !wearing ? "PASS" : "FAIL");
                });
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.DressUpScreen ds) {
                        ds.testSearch("");
                        ds.testSurprise();
                    }
                });
                ctx.waitTicks(10);
                ctx.takeScreenshot("ui_menus_wardrobe_surprise");
                sp.getServer().runOnServer(server -> {
                    var g = SceneStage.girl();
                    int n = 0;
                    if (g != null) for (var piece : g.getWardrobePieces()) if (piece != null) n++;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK wardrobe_surprise pieces={} {}", n, n >= 3 ? "PASS" : "FAIL");
                });
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                // the scene panel: her choices plus Hold close and Stop (no more Shift / Space), chat still visible
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "couch_cuddle"));
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(40);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK scene_panel screen={} {}",
                    mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName(),
                    mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.screen.InteractionChoiceScreen ? "PASS" : "FAIL"));
                ctx.takeScreenshot("ui_menus_scene_panel");
                // right-drag to look around while the panel is open (it says so on the panel)
                String panel = ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()));
                float yaw0 = ctx.computeOnClient(mc -> mc.player.getYRot());
                double[] spot = ctx.computeOnClient(mc -> new double[]{mc.getWindow().getWidth() * 0.2, mc.getWindow().getHeight() * 0.7});
                ctx.getInput().setCursorPos(spot[0], spot[1]);
                ctx.waitTicks(1);
                ctx.getInput().holdMouse(1);
                ctx.waitTicks(1);
                for (int k = 0; k < 6; k++) {
                    ctx.getInput().moveCursor(30, 0);
                    ctx.waitTicks(1);
                }
                ctx.getInput().releaseMouse(1);
                ctx.waitTicks(1);
                float yaw1 = ctx.computeOnClient(mc -> mc.player.getYRot());
                ctx.waitTicks(20);
                float yaw2 = ctx.computeOnClient(mc -> mc.player.getYRot());
                String panelAfter = ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName()));
                ctx.takeScreenshot("ui_scene_right_drag_look");
                boolean looked = panel.equals("InteractionChoiceScreen") && Math.abs(yaw1 - yaw0) > 10 && Math.abs(yaw2 - yaw1) < 5;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK scene_right_drag panel={} after={} yaw {} -> {} -> {} (a second later) {}", panel, panelAfter,
                    String.format(java.util.Locale.ROOT, "%.1f", yaw0), String.format(java.util.Locale.ROOT, "%.1f", yaw1), String.format(java.util.Locale.ROOT, "%.1f", yaw2), looked ? "PASS" : "FAIL");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                // the hi-fi: a test song through the wired speakers, the amp panel, and the TV's visualizer
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "toy_hifi"));
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> {
                    try {
                        com.beckytidus.girlfriendmod.client.music.HifiSelfTest.writeTestSong(com.beckytidus.girlfriendmod.client.music.MusicPlayer.folder().resolve("Test Song.wav"), 20f);
                    } catch (java.io.IOException e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF hifi test song", e);
                    }
                    com.beckytidus.girlfriendmod.client.music.HifiPlayer.play(new net.minecraft.core.BlockPos(0, SceneStage.Y + 1, -2), 0);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hifi_play playing={} outputs={} {}", com.beckytidus.girlfriendmod.client.music.HifiPlayer.isPlaying(),
                        com.beckytidus.girlfriendmod.client.music.HifiPlayer.taps().size(),
                        com.beckytidus.girlfriendmod.client.music.HifiPlayer.isPlaying() && com.beckytidus.girlfriendmod.client.music.HifiPlayer.taps().size() == 4 ? "PASS" : "FAIL");
                });
                // put a new speaker down while the song plays: it wires itself in and joins right away; break it and it drops out
                int rw0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiPlayer.liveRewires);
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var spk = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "speaker"));
                    var at = new net.minecraft.core.BlockPos(3, SceneStage.Y + 1, -3);
                    lvl.setBlockAndUpdate(at, spk.defaultBlockState());
                    com.beckytidus.girlfriendmod.block.HifiBlocks.autoWire(lvl, at, server.getPlayerList().getPlayers().get(0));
                });
                ctx.waitTicks(12);
                int tapsAdded = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiPlayer.taps().size());
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var at = new net.minecraft.core.BlockPos(3, SceneStage.Y + 1, -3);
                    com.beckytidus.girlfriendmod.block.HifiBlocks.unwire(lvl, at, server.getPlayerList().getPlayers().get(0));
                    lvl.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                });
                ctx.waitTicks(12);
                int tapsAfter = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiPlayer.taps().size());
                int rw1 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiPlayer.liveRewires);
                boolean stillPlaying = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiPlayer.isPlaying());
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hifi_live added={} removed={} rewires={} playing={} {}", tapsAdded, tapsAfter, rw1 - rw0, stillPlaying,
                    tapsAdded == 5 && tapsAfter == 4 && rw1 - rw0 >= 2 && stillPlaying ? "PASS" : "FAIL");
                for (int k = 0; k < 10; k++) {
                    ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiSelfTest.pump());
                    ctx.waitTicks(1);
                }
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    mc.gui.setScreen(new com.beckytidus.girlfriendmod.client.music.HifiScreen(new net.minecraft.core.BlockPos(0, SceneStage.Y + 1, -2)));
                    com.beckytidus.girlfriendmod.client.music.HifiSelfTest.pump();
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot("ui_menus_hifi");
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(0.5, SceneStage.Y + 2.6, 2.5);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 8;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    com.beckytidus.girlfriendmod.client.music.HifiSelfTest.pump();
                });
                ctx.waitTicks(2);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.music.HifiSelfTest.pump());
                ctx.takeScreenshot("ui_hifi_room_visualizer");
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.music.HifiPlayer.stop();
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                });
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                // the casino panels (small, top-right), and the wheel spinning on the table
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "toy_casino"));
                ctx.waitTicks(100);
                for (String game : new String[]{"slots", "wheel"}) {
                    ctx.runOnClient(mc -> {
                        if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(game.equals("slots") ? -2 : 1, SceneStage.Y + 1, -1);
                        mc.gui.setScreen(game.equals("slots") ? new com.beckytidus.girlfriendmod.client.casino.SlotScreen(at) : new com.beckytidus.girlfriendmod.client.casino.RouletteScreen(at));
                    });
                    ctx.waitTicks(5);
                    ctx.takeScreenshot("ui_menus_casino_" + game);
                }
                sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.interaction.Casino.spinWheel(server.getPlayerList().getPlayers().get(0),
                    new net.minecraft.core.BlockPos(1, SceneStage.Y + 1, -1), 1, 0, 1));
                ctx.runOnClient(mc -> {
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(1.5, SceneStage.Y + 2.6, 0.2);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 60;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                });
                ctx.waitTicks(30);
                ctx.takeScreenshot("ui_casino_wheel_spinning");
                ctx.waitTicks(80);
                ctx.takeScreenshot("ui_casino_wheel_landed");
                // the slot machine's front, reels rolling
                sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.interaction.Casino.spinSlots(server.getPlayerList().getPlayers().get(0),
                    new net.minecraft.core.BlockPos(-2, SceneStage.Y + 1, -1), 1));
                ctx.runOnClient(mc -> {
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(-1.5, SceneStage.Y + 1.75, 0.6);
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = 180;
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 12;
                });
                ctx.waitTicks(12);
                ctx.takeScreenshot("ui_casino_slots_rolling");
                ctx.waitTicks(60);
                ctx.takeScreenshot("ui_casino_slots_stopped");
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                // the arcade: Heart Catcher mid-game, then a whole game played by a perfect basket
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    var arc = new com.beckytidus.girlfriendmod.client.extra.ArcadeScreen(mc.player.blockPosition());
                    mc.gui.setScreen(arc);
                    arc.autoplay(220);
                });
                ctx.waitTicks(2);
                ctx.takeScreenshot("ui_menus_arcade");
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.ArcadeScreen arc) {
                        int score = arc.autoplay(700);
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK arcade score={} {}", score, score >= 15 ? "PASS" : "FAIL");
                    }
                    mc.gui.setScreen(null);
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                // the car radio: plays from the car while you're in it, stops when you get out
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "toy_car_drivein"));
                ctx.waitTicks(20);
                ctx.runOnClient(mc -> {
                    boolean in = mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity;
                    boolean on = in && com.beckytidus.girlfriendmod.client.car.CarRadio.play(mc, (com.beckytidus.girlfriendmod.entity.CarEntity) mc.player.getVehicle(), 0);
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK car_radio inCar={} on={} song='{}' {}", in, on,
                        com.beckytidus.girlfriendmod.client.car.CarRadio.nowPlaying(), in && on && com.beckytidus.girlfriendmod.client.car.CarRadio.isOn() ? "PASS" : "FAIL");
                });
                ctx.waitTicks(5);
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK car_radio_off off={} {}",
                    !com.beckytidus.girlfriendmod.client.car.CarRadio.isOn(), !com.beckytidus.girlfriendmod.client.car.CarRadio.isOn() ? "PASS" : "FAIL"));
                // sharing earbuds: your songs play in your ears while the scene runs
                ctx.runOnClient(mc -> {
                    try {
                        com.beckytidus.girlfriendmod.client.music.HifiSelfTest.writeTestSong(com.beckytidus.girlfriendmod.client.music.MusicPlayer.folder().resolve("Test Song.wav"), 20f);
                    } catch (java.io.IOException e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF earbuds song", e);
                    }
                });
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "share_earbuds"));
                ctx.waitTicks(15);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK earbuds playing={} song='{}' {}",
                    com.beckytidus.girlfriendmod.client.music.Earbuds.isPlaying(), com.beckytidus.girlfriendmod.client.music.Earbuds.playing,
                    com.beckytidus.girlfriendmod.client.music.Earbuds.isPlaying() ? "PASS" : "FAIL"));
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.waitTicks(10);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK earbuds_off {}",
                    !com.beckytidus.girlfriendmod.client.music.Earbuds.isPlaying() ? "PASS" : "FAIL"));
                // the photo booth: four poses, then the printed strip
                com.beckytidus.girlfriendmod.client.extra.PhotoBooth.last = null;
                sp.getServer().computeOnServer(server -> SceneStage.start(server, "photo_booth"));
                ctx.runOnClient(mc -> {
                    if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                });
                ctx.waitTicks(320);
                java.nio.file.Path stripShot = ctx.takeScreenshot("ui_photo_booth_after");
                java.nio.file.Path strip = com.beckytidus.girlfriendmod.client.extra.PhotoBooth.last;
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK photo_strip file={} {}", strip, strip != null && java.nio.file.Files.exists(strip) ? "PASS" : "FAIL");
                if (strip != null) {
                    try {
                        java.nio.file.Files.copy(strip, stripShot.resolveSibling("zz_photo_strip.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } catch (Exception e) {
                        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF strip copy", e);
                    }
                }
                sp.getServer().runOnServer(SceneStage::stop);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
                sp.getServer().runOnServer(SceneStage::stop);
            }
        }
    }

    /** The point between you and her, about waist high. */
    /** Camera close around her alone: off = degrees around her from straight in front (90 = her left side). */
    /**
     * How close anyone else (you, a friend) comes to the line from the picture camera to her middle: under about 0.7 they
     * stand in front of her in the picture (a fashion show's pictures were once all the back of your head).
     */
    static double nearestInTheWay(Minecraft mc) {
        var stage = SceneStage.girl();
        GirlFriendEntity her = null;
        for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g && (her == null || stage != null && g.getId() == stage.getId())) her = g;
        if (her == null || !com.beckytidus.girlfriendmod.client.extra.ShotCamera.active) return 99;
        Vec3 a = com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos, b = her.position().add(0, 1.0, 0);
        double best = 99;
        for (var e : mc.level.entitiesForRendering()) {
            if (e == her || !(e instanceof net.minecraft.world.entity.LivingEntity)) continue;
            for (double up : new double[]{0.3, 1.0, 1.6}) {
                Vec3 p = e.position().add(0, up, 0), ab = b.subtract(a);
                double t = Math.max(0, Math.min(1, p.subtract(a).dot(ab) / ab.lengthSqr()));
                if (t <= 0 || t >= 0.95) continue; // (behind the camera, or behind her)
                best = Math.min(best, a.add(ab.scale(t)).distanceTo(p));
            }
        }
        return best;
    }

    private static void around(Minecraft mc, float off, double dist) {
        // the stage girl if she's here (someone else may be about: a visiting friend, his own girlfriend)
        var stage = SceneStage.girl();
        int sid = stage == null ? -1 : stage.getId();
        GirlFriendEntity pick = null;
        for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity g && (pick == null || g.getId() == sid)) pick = g;
        for (var e : pick == null ? java.util.List.<net.minecraft.world.entity.Entity>of() : java.util.List.<net.minecraft.world.entity.Entity>of(pick)) {
            if (e instanceof GirlFriendEntity g) {
                float yaw = g.yBodyRot + 180 + off;
                double ry = Math.toRadians(yaw);
                Vec3 look = new Vec3(-Math.sin(ry), 0, Math.cos(ry));
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = g.position().add(0, 1.0, 0).subtract(look.scale(dist));
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = yaw;
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 4;
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                return;
            }
        }
    }

    /** Set for a scene whose subject is a place, not the two of you (the beach house): what the orbit pictures look at. */
    static volatile Vec3 orbitCentre;

    private static Vec3 target(Minecraft mc) {
        if (orbitCentre != null) return orbitCentre;
        Vec3 me = mc.player.position();
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof GirlFriendEntity g) return me.add(g.position()).scale(0.5).add(0, 0.8, 0);
        }
        return me.add(0, 0.8, 0);
    }

    /** Puts the camera {@code dist} blocks from the pair, looking at them from compass direction {@code yaw}. */
    private static void orbit(Minecraft mc, float yaw, float pitch, double dist) {
        Vec3 t = target(mc);
        // like the game's own third-person camera: never inside a wall, a tree, water or her; try nearby angles first
        float[] turns = {0, 25, -25, 50, -50, 80, -80, 120, -120, 180};
        float[] lifts = {0, 20, 40};
        Vec3 best = null;
        float bestYaw = yaw, bestPitch = pitch;
        double bestFree = -1;
        for (float lift : lifts) for (float turn : turns) {
            float y = yaw + turn, pi = Math.min(80, pitch + lift);
            Vec3 want = t.subtract(lookVec(y, pi).scale(dist));
            double free = freeTo(mc, t, want);
            if (free > bestFree) {
                bestFree = free;
                best = t.subtract(lookVec(y, pi).scale(Math.max(0.6, free - 0.3)));
                bestYaw = y;
                bestPitch = pi;
            }
            if (free >= dist) break;
        }
        if (bestFree < dist) lastCam = String.format(java.util.Locale.ROOT, "blocked free=%.1f/%.1f", bestFree, dist);
        else lastCam = (bestYaw == yaw && bestPitch == pitch) ? "clear" : String.format(java.util.Locale.ROOT, "moved yaw=%.0f pitch=%.0f", bestYaw, bestPitch);
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = best;
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = bestYaw;
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = bestPitch;
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // detached, so you're drawn too
        if (mc.gui.screen() != null) mc.gui.setScreen(null); // choice popups would cover the picture
        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
    }

    /** What the last {@link #orbit} camera had in its way ("clear", "moved ...", or "blocked ..."): goes into the log line for the picture. */
    static volatile String lastCam = "";

    /** Your own view: "clear", or "blocked" when your camera is inside someone's head (holding her close is fine; seeing the inside of her face isn't). */
    static String eyeBlocked(Minecraft mc) {
        if (mc.options.getCameraType() != CameraType.FIRST_PERSON) return "clear"; // (the game keeps a third-person camera clear by itself)
        Vec3 eye = mc.player.getEyePosition();
        for (var e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof net.minecraft.world.entity.LivingEntity le)) continue;
            double d = le.getEyePosition().distanceTo(eye);
            if (d < 0.22 * le.getScale() + 0.05) return String.format(java.util.Locale.ROOT, "blocked free=0.0/4.0 (inside %s's head, %.2f from her eyes)", e.getType().toShortString(), d);
        }
        // someone standing right in your face (a picture once came out as a dark wall of somebody's back)
        Vec3 look = mc.player.getViewVector(1f);
        var front = new net.minecraft.world.phys.AABB(eye.add(look.scale(0.35)), eye.add(look.scale(0.35))).inflate(0.12);
        for (var e : mc.level.entitiesForRendering())
            if (e != mc.player && e instanceof net.minecraft.world.entity.LivingEntity && e.getBoundingBox().intersects(front))
                return "in your face: " + e.getType().toShortString() + " id=" + e.getId();
        return "clear";
    }

    static Vec3 lookVec(float yaw, float pitch) {
        double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch);
        return new Vec3(-Math.sin(ry) * Math.cos(rp), -Math.sin(rp), Math.cos(ry) * Math.cos(rp));
    }

    /** How far from {@code from} toward {@code to} the view is clear: no block, no water, nobody's body in the way of the lens. */
    /** What's first in the way from the lens to the two of you: "block:<id>", "entity:<type>", or "nothing". */
    static String whatBlocks(Minecraft mc, Vec3 l, Vec3 a) {
        if (l == null || a == null) return "nothing";
        Vec3 couple = a.subtract(0, com.beckytidus.girlfriendmod.city.Sightseeing.AIM_UP - 1.2, 0);
        Vec3 to = couple.add(l.subtract(couple).normalize().scale(1.3));
        double len = to.distanceTo(l);
        Vec3 dir = to.subtract(l).normalize();
        for (double d = 0.5; d <= len + 0.31; d += 0.25) {
            Vec3 q = l.add(dir.scale(Math.min(d, len + 0.3)));
            var bp = net.minecraft.core.BlockPos.containing(q);
            var st = mc.level.getBlockState(bp);
            if (d >= 1.0 && (!st.getCollisionShape(mc.level, bp).isEmpty() || st.is(net.minecraft.tags.BlockTags.LEAVES) || !st.getFluidState().isEmpty()))
                return "block:" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath() + "@" + bp.toShortString();
            if (d > 1.2) for (var e : mc.level.entitiesForRendering())
                if (e != mc.player && !(e instanceof net.minecraft.world.entity.item.ItemEntity) && e.getBoundingBox().inflate(0.25).contains(q))
                    return "entity:" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        }
        return "nothing";
    }

    static double freeTo(Minecraft mc, Vec3 from, Vec3 to) {
        double len = to.distanceTo(from);
        Vec3 dir = to.subtract(from).normalize();
        // (the first metre is the subject's own space: the table they sit at, the pool they float in)
        boolean wet = !mc.level.getFluidState(net.minecraft.core.BlockPos.containing(from)).isEmpty();
        for (double d = 0.5; d <= len + 0.31; d += 0.25) {
            Vec3 q = from.add(dir.scale(Math.min(d, len + 0.3)));
            var bp = net.minecraft.core.BlockPos.containing(q);
            var st = mc.level.getBlockState(bp);
            boolean solid = !st.getCollisionShape(mc.level, bp).isEmpty() || st.is(net.minecraft.tags.BlockTags.LEAVES);
            boolean water = !st.getFluidState().isEmpty();
            if (d >= 1.0 && solid || water && (!wet || d >= 1.0 && d > len - 0.5)) return d - 0.25;
            if (d > 1.2) for (var e : mc.level.entitiesForRendering())
                if (e != mc.player && !(e instanceof net.minecraft.world.entity.item.ItemEntity) && e.getBoundingBox().inflate(0.25).contains(q)) return d - 0.25;
        }
        return len;
    }

    /** A close-up straight onto her face, and her current gaze in the log. */
    private static void face(Minecraft mc, double height, double dist) {
        // her (yours), not whichever girl the game lists first (a friend standing by could be picked)
        GirlFriendEntity mine = null;
        for (var e : mc.level.entitiesForRendering())
            if (e instanceof GirlFriendEntity g && !(g instanceof com.beckytidus.girlfriendmod.entity.FriendEntity) && g.isOwnedBy(mc.player)) mine = g;
        for (var e : mine != null ? java.util.List.<net.minecraft.world.entity.Entity>of(mine) : mc.level.entitiesForRendering()) {
            if (e instanceof GirlFriendEntity g) {
                float yaw = g.getYHeadRot() + 180;
                double ry = Math.toRadians(yaw);
                Vec3 look = new Vec3(-Math.sin(ry), 0, Math.cos(ry));
                Vec3 eye = g.position().add(0, height, 0);
                // (closer in if someone's standing in the way: never inside another girl, or you when she turns to look at you)
                double use = dist;
                // (but never closer than 0.85: closer than that the camera is inside her own head, and a picture once came
                // out as one flat skin colour; in your arms ("hold") it may come to 0.45, between her face and yours: at
                // 0.85 it was inside your head)
                double nearest = dist < 1.0 ? 0.45 : 0.85;
                for (boolean inside = true; inside && use > nearest; ) {
                    Vec3 c = eye.subtract(look.scale(use));
                    inside = false;
                    for (var o : mc.level.entitiesForRendering())
                        if (o != g && o instanceof net.minecraft.world.entity.LivingEntity && o.getBoundingBox().inflate(0.15).contains(c)) inside = true;
                    if (inside) use -= 0.1;
                }
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = eye.subtract(look.scale(use));
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = yaw;
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = 0;
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF EYES headYaw={} gaze={}", g.getYHeadRot(),
                        com.beckytidus.girlfriendmod.client.render.GirlFriendEntityRenderer.gaze(g));
                return;
            }
        }
    }

    /** Puts you at x, z on the ground (the camera may be elsewhere): the chunks around you are the ones drawn. */
    private static void movePlayer(TestSingleplayerContext sp, double x, double z) {
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            pl.teleportTo(server.overworld(), x, com.beckytidus.girlfriendmod.city.CityBuilder.lastGround + 1, z, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
        });
    }

    /** A girlfriend {@link #liveGirl} had to make (taken away again when the test is done). */
    private static com.beckytidus.girlfriendmod.entity.GirlFriendEntity testSpawned;

    /** The stage scenes that need a ride first (the limo, the jet, the train): their own tests start them. */
    private static final java.util.Set<String> RIDE_SCENES = java.util.Set.of("limo_night", "jet_night", "train_night");
    private static final java.util.List<String> STAGE_REFUSED = new java.util.ArrayList<>();
    private static int stageTried;

    /**
     * The traffic test's car stopped in front of you: no faster than a creep (it can inch up to close a gap: it once
     * read 0.02 as the picture was taken) and still well short of you.
     */
    static boolean stoppedForYou(String stopRes) {
        var m = java.util.regex.Pattern.compile("speed=([0-9.]+) dist=([0-9.]+)").matcher(stopRes);
        return m.find() && Double.parseDouble(m.group(1)) <= 0.03 && Double.parseDouble(m.group(2)) >= 2.5;
    }

    /** She's skating with you: the girl the rink goes by (his nearest), or the stage girl. */
    private static boolean skating(net.minecraft.server.MinecraftServer server) {
        var pl = server.getPlayerList().getPlayers().get(0);
        var mine = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
        return (mine != null && mine.getCloseness() == com.beckytidus.girlfriendmod.interaction.Closeness.SKATE)
            || liveGirl(server, pl).getCloseness() == com.beckytidus.girlfriendmod.interaction.Closeness.SKATE;
    }

    private static void dropTestGirl() {
        if (testSpawned != null) {
            testSpawned.discard();
            testSpawned = null;
        }
    }

    /** Her, alive and his: the stage girl if she's still about, else his own, else a fresh one next to him. */
    private static com.beckytidus.girlfriendmod.entity.GirlFriendEntity liveGirl(net.minecraft.server.MinecraftServer server, net.minecraft.server.level.ServerPlayer pl) {
        var g = SceneStage.girl();
        if (g == null || g.isRemoved() || !g.isAlive() || g.level() != pl.level()) g = com.beckytidus.girlfriendmod.command.GirlFriendCommand.findMine(pl);
        if (g == null || g.level() != pl.level()) {
            g = new com.beckytidus.girlfriendmod.entity.GirlFriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GIRLFRIEND, (net.minecraft.server.level.ServerLevel) pl.level());
            g.snapTo(pl.getX() + 1, pl.getY(), pl.getZ(), 0, 0);
            g.setOwner(pl);
            g.setPlayerCustomName("Sally");
            pl.level().addFreshEntity(g);
            g.setRelationshipLevel(100);
            testSpawned = g;
        }
        g.setOwner(pl);
        return g;
    }

    /** For finding what loses her: where she is for the server and whether your game sees her. */
    private static void test_gt_race_car(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("gt_race_car")) {
            long drawn0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.GtCar.drawn);
            String gtSpawn = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                int y = SceneStage.Y + 1;
                pl.teleportTo(lvl, 11000.5, y, 11000.5, java.util.Set.of(), 0, 0, true);
                for (int x = 10960; x <= 11040; x++) for (int z = 10960; z <= 11260; z++) {
                    for (int yy = y; yy < y + 5; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace((x / 4 + z / 4) % 2 == 0 ? "gray_concrete" : "light_gray_concrete")).defaultBlockState());
                }
                pl.setHealth(pl.getMaxHealth());
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR, lvl);
                car.snapTo(11000.5, y, 10970.5, 0, 0);
                lvl.addFreshEntity(car);
                pl.startRiding(car);
                var her = SceneStage.girl();
                if (her != null) {
                    her.setNoAi(false);
                    her.setFollowingQuiet(false);
                    her.teleportTo(11001.5, y, 10971.5);
                    her.startRiding(car, true, true);
                }
                return "kind=" + car.kind + " colour=" + car.getColor().getSerializedName() + " name=" + car.kindName() + " seats=" + car.getPassengers().size();
            });
            ctx.runOnClient(mc -> { mc.gui.setScreen(null); com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            ctx.waitTicks(20);
            ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.waitTicks(40);
            String gtFast = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? String.format(java.util.Locale.ROOT, "%.2f", c.getDeltaMovement().horizontalDistance()) : "0");
            ctx.runOnClient(mc -> {
                var v = mc.player.getVehicle();
                if (v != null) aimShot(mc, v.position().add(new Vec3(-4.5, 1.6, 2.5).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(0, 0.5, 0));
            });
            ctx.waitTicks(2);
            ctx.takeScreenshot("gt_race_car_flat_out");
            ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
            ctx.waitTicks(14);
            ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
            // (stopped where it is for the pictures: the car's own state is on your side, so on both)
            ctx.runOnClient(mc -> { if (mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) c.halt(); });
            sp.getServer().runOnServer(server -> { if (server.getPlayerList().getPlayers().get(0).getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) c.halt(); });
            ctx.waitTicks(30);
            // (it's still on the floor: on the ground, short of the floor's end)
            String gtStopped = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c
                ? String.format(java.util.Locale.ROOT, "%.0f,%.2f", c.getZ() - 10970.5, Math.abs(c.getY() - (SceneStage.Y + 1))) : "none");
            // the pictures are of a parked one (a driven car keeps creeping on, and is out of the frame by the picture):
            // you get out, it's parked further down the floor with her in it, and the camera finds it there
            String gtParked = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                int y = SceneStage.Y + 1;
                var her = SceneStage.girl();
                if (her != null) her.stopRiding();
                var driven = pl.getVehicle();
                pl.stopRiding();
                if (driven != null) driven.discard();
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR, lvl);
                car.snapTo(11000.5, y, 11150.5, 0, 0);
                lvl.addFreshEntity(car);
                // (you stand by it: with you back at the wheel the parked car drove off by itself in the test's game, 19 blocks)
                pl.teleportTo(lvl, 11008.5, y, 11150.5, java.util.Set.of(), 90, 0, true);
                if (her != null) {
                    her.teleportTo(11001.5, y, 11150.5);
                    her.startRiding(car, true, true);
                }
                return car.getUUID().toString();
            });
            ctx.waitTicks(30);
            final java.util.UUID parkedId = java.util.UUID.fromString(gtParked);
            java.util.function.Function<Minecraft, net.minecraft.world.entity.Entity> parked = mc -> {
                for (var e : mc.level.entitiesForRendering()) if (e.getUUID().equals(parkedId)) return e;
                return null;
            };
            // (once it hadn't reached your game yet after 30 ticks: up to 5 more seconds for it)
            for (int w = 0; w < 100 && !ctx.computeOnClient(mc -> parked.apply(mc) != null); w += 10) ctx.waitTicks(10);
            String gtParkedServer = sp.getServer().computeOnServer(server -> {
                var e = server.overworld().getEntity(parkedId);
                return e == null ? "gone" : e.isRemoved() ? "removed" : String.format(java.util.Locale.ROOT, "at %.1f,%.1f,%.1f riders=%d", e.getX(), e.getY(), e.getZ(), e.getPassengers().size());
            });
            String gtStill = ctx.computeOnClient(mc -> { var v = parked.apply(mc); return v == null ? "none" : String.format(java.util.Locale.ROOT, "%.2f", v.position().distanceTo(new Vec3(11000.5, SceneStage.Y + 1, 11150.5))); });
            // the pictures: front three-quarter, side, rear three-quarter, from above into the cabin
            double[][] views = {{3.2, 1.3, 4.0}, {4.6, 0.9, 0}, {-3.0, 1.5, -4.2}, {0.8, 3.6, -0.6}};
            String[] names = {"gt_race_car_front", "gt_race_car_side", "gt_race_car_rear", "gt_race_car_cabin"};
            for (int i = 0; i < views.length; i++) {
                double[] vw = views[i];
                ctx.runOnClient(mc -> {
                    var v = parked.apply(mc);
                    if (v != null) {
                        aimShot(mc, v.position().add(new Vec3(vw[0], vw[1], vw[2]).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(0, 0.45, 0));
                        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                    }
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot(names[i]);
            }
            // the finishes
            String[] finishes = {"gold", "chrome"};
            for (int f = 0; f < 2; f++) {
                int fin = f + 1;
                sp.getServer().runOnServer(server -> {
                    if (server.overworld().getEntity(parkedId) instanceof com.beckytidus.girlfriendmod.entity.CarEntity c) c.setFinish(fin);
                });
                ctx.runOnClient(mc -> {
                    var v = parked.apply(mc);
                    if (v != null) aimShot(mc, v.position().add(new Vec3(3.4, 1.4, 3.6).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(0, 0.45, 0));
                });
                ctx.waitTicks(5);
                ctx.takeScreenshot("gt_race_car_" + finishes[f]);
            }
            long gtDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.GtCar.drawn) - drawn0;
            // the keys keep the colour and the finish
            String gtKeys = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                var her = SceneStage.girl();
                if (her != null) her.stopRiding();
                pl.stopRiding();
                if (lvl.getEntity(parkedId) != null) lvl.getEntity(parkedId).discard();
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR, lvl);
                car.snapTo(11020.5, SceneStage.Y + 1, 11020.5, 0, 0);
                car.setColor(net.minecraft.world.item.DyeColor.BLACK);
                car.setFinish(com.beckytidus.girlfriendmod.entity.CarEntity.GOLD);
                lvl.addFreshEntity(car);
                pl.getInventory().clearContent();
                car.hurtServer(lvl, lvl.damageSources().playerAttack(pl), 1);
                var keys = net.minecraft.world.item.ItemStack.EMPTY;
                for (int i = 0; i < pl.getInventory().getContainerSize(); i++)
                    if (pl.getInventory().getItem(i).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.GT_CAR_KEYS)) keys = pl.getInventory().getItem(i);
                var data = keys.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                String out = "keys=" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(keys.getItem()).getPath() + " colour=" + (keys.get(net.minecraft.core.component.DataComponents.BASE_COLOR) == null ? "none" : keys.get(net.minecraft.core.component.DataComponents.BASE_COLOR).getSerializedName())
                    + " finish=" + (data == null ? -1 : data.copyTag().getIntOr("Finish", -1)) + " gone=" + car.isRemoved();
                pl.teleportTo(lvl, 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
                if (her != null) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
                return out;
            });
            ctx.runOnClient(mc -> { restore(mc); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.options.setCameraType(CameraType.FIRST_PERSON); });
            ctx.waitTicks(20);
            boolean gtOk = gtSpawn.equals("kind=7 colour=orange name=race car seats=2") && Double.parseDouble(gtFast) > 0.95 && gtDrawn > 20
                && !gtStill.equals("none") && Double.parseDouble(gtStill) < 0.3
                && !gtStopped.equals("none") && Double.parseDouble(gtStopped.split(",")[0]) < 280 && Double.parseDouble(gtStopped.split(",")[1]) < 0.5
                && gtKeys.equals("keys=gt_race_car_keys colour=black finish=1 gone=true");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK gt_race_car {} speed={} stoppedAt={} parkedMoved={} (server: {}) drawn={} {} {}", gtSpawn, gtFast, gtStopped, gtStill, gtParkedServer, gtDrawn, gtKeys, gtOk ? "PASS" : "FAIL");
        }
    }

    /** Where the set-up scene being looked at is (for the camera). */
    private static volatile Vec3 setUpAt;

    private static void test_set_up(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("set_up")) return;
        sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
        ctx.waitTicks(20);
        settle(ctx, 10, 300);
        // (not the "sleep together" scenes: they go with you really sleeping in a bed, so there's always one)
        String[] scenes = {"couch_sit_together", "couch_lap", "good_morning", "dinner", "stargazing", "hammock", "lap_sit", "blackjack_hand", "bath", "hot_tub", "wedding", "desk_study", "board_game"};
        StringBuilder out = new StringBuilder();
        boolean ok = true;
        // a bare floor: everything round you cleared, plain stone underfoot, nothing to sit on anywhere near
        java.util.function.Function<Boolean, String> bare = withCouch -> sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            if (g == null) return "noGirl";
            var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
            BlockPos c = BlockPos.containing(pl.getX(), Math.floor(pl.getY()), pl.getZ());
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-12, 0, -12), c.offset(12, 6, 12)))
                lvl.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-12, -1, -12), c.offset(12, -1, 12)))
                lvl.setBlock(p, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(), 2 | 16);
            pl.teleportTo(lvl, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, java.util.Set.of(), 0f, 10f, true); // facing south
            pl.setYRot(0f);
            g.teleportTo(c.getX() + 0.5, c.getY(), c.getZ() - 1.5); // behind you
            if (withCouch) {
                var couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch")).defaultBlockState();
                for (int dx = 0; dx < 2; dx++) {
                    var st = couch.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                        ? couch.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH) : couch;
                    lvl.setBlock(c.offset(dx - 1, 0, -4), st, 3);
                }
            }
            return "ok";
        });
        for (String id : scenes) {
            bare.apply(false);
            ctx.waitTicks(5);
            String start = sp.getServer().computeOnServer(server -> {
                var g = SceneStage.girl();
                var pl = server.getPlayerList().getPlayers().get(0);
                var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(id);
                if (g == null || def == null) return g == null ? "noGirl" : "noScene";
                g.setRelationshipLevel(100);
                g.setAffection(100);
                g.setMoodLevel(100);
                String why = g.startInteraction(pl, def, true);
                var placed = g.getSetUp().blocks();
                double x = 0, y = 0, z = 0;
                for (BlockPos p : placed.keySet()) { x += p.getX() + 0.5; y += p.getY(); z += p.getZ() + 0.5; }
                if (!placed.isEmpty()) setUpAt = new Vec3(x / placed.size(), y / placed.size() + 0.5, z / placed.size());
                SET_UP_LAST.clear();
                SET_UP_LAST.putAll(placed);
                return (why == null && g.getSession() != null ? "started" : String.valueOf(why)) + "/" + placed.size();
            });
            ctx.waitTicks(40);
            // still going, and you're both on the furniture (within 2.5 blocks of it), seen the same on your screen
            String during = sp.getServer().computeOnServer(server -> {
                var g = SceneStage.girl();
                var pl = server.getPlayerList().getPlayers().get(0);
                Vec3 at = setUpAt;
                if (g == null || at == null) return "noGirl/noSetUp";
                String st = g.getSession() == null ? "ENDED" : g.getSession().stage().id;
                return String.format(java.util.Locale.ROOT, "stage=%s you=%.1f her=%.1f", st, Math.hypot(pl.getX() - at.x, pl.getZ() - at.z), Math.hypot(g.getX() - at.x, g.getZ() - at.z));
            });
            String seen = ctx.computeOnClient(mc -> {
                Vec3 at = setUpAt;
                if (at == null || mc.player == null) return "?";
                GirlFriendEntity her = null;
                for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg) her = gg;
                return String.format(java.util.Locale.ROOT, "client you=%.1f her=%s", Math.hypot(mc.player.getX() - at.x, mc.player.getZ() - at.z),
                    her == null ? "none" : String.format(java.util.Locale.ROOT, "%.1f%s", Math.hypot(her.getX() - at.x, her.getZ() - at.z), her.isInvisible() ? "/invisible" : ""));
            });
            ctx.runOnClient(SceneShots::restore); // (the scene's own camera, as you'd see it)
            ctx.waitTicks(3);
            ctx.takeScreenshot("set_up_" + id + "_as_you_see_it");
            ctx.runOnClient(mc -> {
                Vec3 at = setUpAt;
                if (at == null || mc.player == null) return;
                mc.options.setCameraType(CameraType.FIRST_PERSON); // (the picture camera looks out of its own lens)
                aimShot(mc, at.add(4.5, 3.2, 4.5), at);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(4);
            ctx.takeScreenshot("set_up_" + id);
            String after = sp.getServer().computeOnServer(server -> {
                var g = SceneStage.girl();
                var pl = server.getPlayerList().getPlayers().get(0);
                if (g == null) return "noGirl";
                if (g.getSession() != null) g.getSession().stop(pl);
                var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
                int left = 0;
                for (BlockPos p : SET_UP_LAST.keySet()) if (!lvl.getBlockState(p).isAir()) left++;
                return "left=" + left + (g.getSetUp().isEmpty() ? "" : " stillHeld=" + g.getSetUp().blocks().size()) + (g.getSession() == null ? "" : " stillOn");
            });
            String[] f = start.split("/");
            int n = f.length > 1 ? Integer.parseInt(f[1]) : 0;
            boolean onIt = !during.contains("ENDED") && during.matches(".*you=([0-2]\\.[0-9]|0\\.[0-9]) her=([0-2]\\.[0-9]).*");
            boolean seenOnIt = seen.matches("client you=([0-2]\\.[0-9]) her=([0-2]\\.[0-9]).*"); // (she's on your screen, on it too)
            boolean good = f[0].equals("started") && n >= 1 && after.equals("left=0") && onIt && seenOnIt;
            out.append(id).append('[').append(start).append(' ').append(during).append(' ').append(seen).append(' ').append(after).append(good ? "] " : " FAIL] ");
            ok &= good;
            ctx.waitTicks(10);
        }
        // real furniture nearby: used as it is, nothing set up
        bare.apply(true);
        ctx.waitTicks(5);
        String real = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("couch_sit_together");
            if (g == null || def == null) return "none";
            String why = g.startInteraction(pl, def, true);
            String r = (why == null ? "started" : why) + "/" + g.getSetUp().blocks().size();
            if (g.getSession() != null) g.getSession().stop(pl);
            return r;
        });
        boolean realOk = real.equals("started/0");
        out.append("realCouch[").append(real).append(realOk ? "] " : " FAIL] ");
        ok &= realOk;
        // the hot spring needs its water: still a "find one" answer, and nothing put down
        bare.apply(false);
        String spring = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("hot_spring");
            if (g == null || def == null) return "none";
            String why = g.startInteraction(pl, def, true);
            if (g.getSession() != null) g.getSession().stop(pl);
            return (why == null ? "started" : "refused") + "/" + g.getSetUp().blocks().size();
        });
        boolean springOk = spring.equals("refused/0");
        out.append("hotSpring[").append(spring).append(springOk ? "] " : " FAIL] ");
        ok &= springOk;
        // left behind (the game closed mid-scene): her next look round takes it away
        String leftover = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
            BlockPos p = pl.blockPosition().offset(3, 0, 3);
            var couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "couch"));
            lvl.setBlock(p, couch.defaultBlockState(), 3);
            var m = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.Block>();
            m.put(p, couch);
            var saved = new com.beckytidus.girlfriendmod.interaction.SetUp.Placed(m).save();
            var back = com.beckytidus.girlfriendmod.interaction.SetUp.Placed.load(saved);
            SET_UP_LAST.clear();
            SET_UP_LAST.putAll(back.blocks());
            return saved + " -> " + back.blocks().size();
        });
        int taken = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
            var back = new com.beckytidus.girlfriendmod.interaction.SetUp.Placed(new java.util.LinkedHashMap<>(SET_UP_LAST));
            int n = com.beckytidus.girlfriendmod.interaction.SetUp.takeBack(lvl, back);
            for (BlockPos p : SET_UP_LAST.keySet()) if (!lvl.getBlockState(p).isAir()) n = -1;
            return n;
        });
        boolean leftOk = leftover.endsWith("-> 1") && taken == 1;
        out.append("saved[").append(leftover).append(" taken=").append(taken).append(leftOk ? "] " : " FAIL] ");
        ok &= leftOk;
        ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK set_up {}{}", out, ok ? "PASS" : "FAIL");
    }

    private static final java.util.Map<BlockPos, net.minecraft.world.level.block.Block> SET_UP_LAST = new java.util.concurrent.ConcurrentHashMap<>();

    private static void test_city_life(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("city_life")) return;
        sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
        ctx.waitTicks(20);
        String r = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            if (g == null) return "noGirl FAIL";
            StringBuilder out = new StringBuilder();
            boolean ok = true;
            try {
                com.beckytidus.girlfriendmod.city.Here.forceForTest = true;
                g.setRelationshipLevel(100);
                // what she says: never the survival chores, and often about this world's places
                int survival = 0, placey = 0;
                java.util.Set<String> about = new java.util.HashSet<>();
                for (var l : com.beckytidus.girlfriendmod.city.Here.aboutLines()) about.add(l);
                String bad = "";
                for (int i = 0; i < 400; i++) {
                    String l = g.idleLineForTest(pl);
                    if (l == null) continue;
                    String low = l.toLowerCase(java.util.Locale.ROOT);
                    if (low.contains("torch") || low.contains("build a little house") || low.contains("bring some") || low.contains("mining")) {
                        survival++;
                        bad = l;
                    }
                    if (about.contains(l) || l.contains("We should go to") || l.contains("Take me to") || l.contains("I keep thinking about") || l.contains("Let's go find out")) placey++;
                }
                boolean talkOk = survival == 0 && placey >= 40;
                out.append("talk[survival=").append(survival).append(bad.isEmpty() ? "" : " \"" + bad + "\"").append(" places=").append(placey).append(talkOk ? "] " : " FAIL] ");
                ok &= talkOk;
                // no harvesting or flower picking in the city
                boolean wasOff = g.getGatherMode() == com.beckytidus.girlfriendmod.interaction.GatherGoal.OFF;
                if (wasOff) g.cycleGatherMode();
                boolean gather = new com.beckytidus.girlfriendmod.interaction.GatherGoal(g).canUse();
                if (wasOff) g.cycleGatherMode();
                out.append("gather[").append(gather).append(gather ? " FAIL] " : "] ");
                ok &= !gather;
                // dinner with an empty fridge: she orders in instead of asking for raw beef
                var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
                BlockPos c = g.blockPosition();
                var table = com.beckytidus.girlfriendmod.registry.ItemRegistry.DINNER_TABLE.defaultBlockState();
                java.util.List<BlockPos> laid = new java.util.ArrayList<>();
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos p = c.offset(dx, 0, 3);
                    lvl.setBlock(p, table, 3);
                    laid.add(p);
                }
                int before = com.beckytidus.girlfriendmod.interaction.Meals.ORDERED_IN;
                g.getStorage().clearContent();
                if (g.getBackpack() != null) g.getBackpack().clearContent();
                com.beckytidus.girlfriendmod.interaction.Meals.cookNow(g, pl, com.beckytidus.girlfriendmod.interaction.Meals.Kind.DINNER, false);
                int plates = 0;
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -2, -8), c.offset(8, 3, 8)))
                    if (lvl.getBlockState(p).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE)) plates++;
                int ordered = com.beckytidus.girlfriendmod.interaction.Meals.ORDERED_IN - before;
                boolean mealOk = ordered == 1 && plates >= 1;
                out.append("dinner[orderedIn=").append(ordered).append(" plates=").append(plates).append(mealOk ? "] " : " FAIL] ");
                ok &= mealOk;
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -2, -8), c.offset(8, 3, 8)))
                    if (lvl.getBlockState(p).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE)) lvl.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                for (BlockPos p : laid) lvl.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                // and in a survival world she's her old self: asks for the beef, says the cosy survival things
                com.beckytidus.girlfriendmod.city.Here.forceForTest = false;
                int survivalLines = 0;
                for (int i = 0; i < 400; i++) {
                    String l = g.idleLineForTest(pl);
                    if (l != null && l.contains("We should go to")) survivalLines = -1000;
                }
                out.append("survivalWorld[").append(survivalLines < 0 ? "city talk FAIL] " : "ok] ");
                ok &= survivalLines >= 0;
            } catch (Exception e) {
                out.append("error ").append(e).append(" FAIL ");
                ok = false;
            } finally {
                com.beckytidus.girlfriendmod.city.Here.forceForTest = null;
            }
            return out + (ok ? "PASS" : "FAIL");
        });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_life {}", r);
    }

    private static void test_city_streaming(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("city_streaming")) return;
        String setup = sp.getServer().computeOnServer(server -> {
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            if (place == null || place.span() <= 0) return "nocity";
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) pl.stopRiding();
            var lvl = server.overworld();
            var at = com.beckytidus.girlfriendmod.command.Travel.cityStreet(place);
            pl.teleportTo(lvl, at.getX() + 0.5, at.getY(), place.z0() + 20.5, java.util.Set.of(), 0, 0, true);
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR, lvl);
            car.snapTo(at.getX() + 0.5, at.getY(), place.z0() + 20.5, 0, 0);
            lvl.addFreshEntity(car);
            pl.startRiding(car);
            return "ok " + at.getX() + " " + place.z0() + " " + place.span();
        });
        ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
        ctx.waitTicks(60);
        StringBuilder out = new StringBuilder(setup).append(' ');
        boolean ok = setup.startsWith("ok");
        // {blocks a tick, how far}: the sports car flat out, then jet speed with the afterburner, up and down the
        // city's length again and again (the test city is small)
        double[][] runs = {{1.8, 700}, {3.6, 1400}};
        int runNo = 0;
        for (double[] run : runs) {
            int n = (int) (run[1] / run[0]);
            int worst = 0, holesTotal = 0, checks = 0;
            double v = run[0];
            boolean back = runNo++ % 2 == 1;
            for (int t = 0; t < n && ok; t++) {
                int tt = t;
                sp.getServer().runOnServer(server -> {
                    var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
                    var pl = server.getPlayerList().getPlayers().get(0);
                    if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity car)) return;
                    double len = Math.max(40, place.span() - 40), d = (tt * v) % (2 * len);
                    double z = place.z0() + 20.5 + (d < len ? d : 2 * len - d);
                    car.teleportTo(car.getX(), car.getY(), z);
                });
                ctx.waitTicks(1);
                if (t % 10 == 9) {
                    // the chunks within 4 of you (64 blocks): every one should be on the client by now
                    int holes = ctx.computeOnClient(mc -> {
                        int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4, h = 0;
                        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++)
                            if (!mc.level.getChunkSource().hasChunk(cx + dx, cz + dz)) h++;
                        return h;
                    });
                    // and what's in them matches the server: the top block of 40 columns round you (buildings, not empty)
                    int[] at = ctx.computeOnClient(mc -> new int[]{mc.player.blockPosition().getX(), mc.player.blockPosition().getZ()});
                    java.util.List<long[]> sample = sp.getServer().computeOnServer(server -> {
                        var lvl = server.overworld();
                        var r = new java.util.Random(at[0] * 31L + at[1]);
                        java.util.List<long[]> l = new java.util.ArrayList<>();
                        for (int i = 0; i < 40; i++) {
                            int x = at[0] + r.nextInt(97) - 48, z = at[1] + r.nextInt(97) - 48;
                            int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                            var p = new BlockPos(x, y, z);
                            l.add(new long[]{p.asLong(), net.minecraft.world.level.block.Block.getId(lvl.getBlockState(p))});
                        }
                        return l;
                    });
                    int wrong = ctx.computeOnClient(mc -> {
                        int w = 0;
                        for (long[] e : sample) if (net.minecraft.world.level.block.Block.getId(mc.level.getBlockState(BlockPos.of(e[0]))) != e[1]) w++;
                        return w;
                    });
                    holes += wrong;
                    worst = Math.max(worst, holes);
                    holesTotal += holes;
                    checks++;
                    if (t % 100 == 99) ctx.takeScreenshot("streaming_" + (int) (v * 10) + "_" + t);
                }
            }
            boolean good = worst == 0;
            out.append(String.format(java.util.Locale.ROOT, "speed%.1f[worst=%d total=%d checks=%d%s] ", v, worst, holesTotal, checks, good ? "" : " FAIL"));
            ok &= good;
        }
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var car = pl.getVehicle();
            pl.stopRiding();
            if (car != null) car.discard();
        });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK city_streaming {}{}", out, ok ? "PASS" : "FAIL");
    }

    private static void test_arrival_curtain(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("arrival_curtain")) return;
        ctx.runOnClient(mc -> { restore(mc); com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainInTests = true; });
        ctx.waitTicks(5);
        StringBuilder out = new StringBuilder();
        boolean ok = true;
        for (int hop = 0; hop < 3; hop++) {
            int c0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtains);
            int r0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainsReady);
            int dist = 900 + hop * 700;
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                if (pl.getVehicle() != null) pl.stopRiding();
                // (somewhere with ground and something standing on it, whatever the test world has out there)
                var lvl = server.overworld();
                int dx = (int) Math.floor(pl.getX() + dist), dz = (int) Math.floor(pl.getZ() + dist / 2.0), dy = (int) Math.floor(pl.getY());
                for (int x = dx - 24; x <= dx + 24; x++) for (int z = dz - 24; z <= dz + 24; z++) {
                    lvl.setBlock(new BlockPos(x, dy - 1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                    if (Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0) for (int y = 0; y < 4; y++)
                        lvl.setBlock(new BlockPos(x, dy + y, z), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(), 2);
                }
                pl.teleportTo(lvl, dx + 0.5 + 3, dy, dz + 0.5 + 3, java.util.Set.of(), pl.getYRot(), 20, true);
            });
            ctx.waitTicks(2);
            boolean down = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainUp());
            ctx.takeScreenshot("arrival_curtain_down_" + hop);
            // wait for it to lift; it must only lift with every chunk round you there
            int waited = 0;
            boolean allThere = false;
            while (waited < 200 && ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainUp())) {
                ctx.waitTicks(2);
                waited += 2;
            }
            allThere = ctx.computeOnClient(mc -> {
                int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (!mc.level.getChunkSource().hasChunk(cx + dx, cz + dz)) return false;
                return true;
            });
            // and the ground's drawn when it lifts: the bottom half of the picture is not sky (a superflat world)
            ctx.waitTicks(10);
            int curtains = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtains) - c0;
            int ready = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainsReady) - r0;
            ctx.takeScreenshot("arrival_curtain_up_" + hop);
            boolean good = down && curtains == 1 && ready == 1 && allThere && waited < 120;
            out.append("hop").append(hop).append('[').append(dist).append(" down=").append(down).append(" curtains=").append(curtains).append(" ready=").append(ready)
                .append(" waited=").append(waited).append(" allThere=").append(allThere).append(good ? "] " : " FAIL] ");
            ok &= good;
        }
        // walking (small steps) never brings it down
        int c1 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtains);
        for (int i = 0; i < 20; i++) {
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                pl.teleportTo(server.overworld(), pl.getX() + 3, pl.getY(), pl.getZ(), java.util.Set.of(), pl.getYRot(), 0, true);
            });
            ctx.waitTicks(1);
        }
        int walking = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtains) - c1;
        out.append("walking=").append(walking).append(walking == 0 ? " " : " FAIL ");
        ok &= walking == 0;
        ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.FadeHud.curtainInTests = false);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK arrival_curtain {}{}", out, ok ? "PASS" : "FAIL");
    }

    private static void test_hands_feet(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("hands_feet")) return;
        sp.getServer().computeOnServer(server -> SceneStage.start(server, "eyes_figure_default"));
        ctx.waitTicks(20);
        settle(ctx, 10, 300);
        // dress her: a piece by its own default colours ("" for her as she is)
        java.util.function.BiConsumer<String, Integer> dress = (piece, nails) -> {
            sp.getServer().runOnServer(server -> {
                var g = SceneStage.girl();
                if (g == null) return;
                g.setHandsFeet(1);
                g.setNailColor(nails);
                g.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                if (!piece.isEmpty()) {
                    var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothing(piece);
                    if (def != null) {
                        String c = String.format("%06X", def.defaultColor & 0xFFFFFF);
                        g.wearTemporarily(piece + ":" + c + ":" + c + ":solid", 6000);
                    }
                }
            });
            ctx.waitTicks(40); // (her clothes are painted into her picture a moment later)
        };
        // close-ups: {height of the camera, height looked at, distance, angle round her}
        java.util.function.BiConsumer<String, float[]> pic = (name, v) -> {
            // (one of her questions popped up over half the close-ups: none while these are taken)
            sp.getServer().runOnServer(server -> {
                var g = SceneStage.girl();
                if (g != null && !server.getPlayerList().getPlayers().isEmpty()) g.asks().cancel(server.getPlayerList().getPlayers().get(0), true);
            });
            ctx.runOnClient(mc -> {
                if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen) mc.gui.setScreen(null);
                var g = SceneStage.girl();
                GirlFriendEntity seen = null;
                for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg && (seen == null || g != null && gg.getId() == g.getId())) seen = gg;
                if (seen == null) return;
                double ry = Math.toRadians(seen.yBodyRot + 180 + v[3]);
                Vec3 look = new Vec3(-Math.sin(ry), 0, Math.cos(ry));
                Vec3 at = seen.position().add(0, v[1], 0);
                aimShot(mc, at.subtract(look.scale(v[2])).add(0, v[0] - v[1], 0), at);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(4);
            ctx.takeScreenshot(name);
        };
        float[] HANDS = {0.95f, 0.72f, 1.05f, 18}, FEET = {0.45f, 0.06f, 1.0f, 12}, WHOLE = {1.0f, 0.9f, 2.6f, 10};
        // barefoot in a bikini with pink polish: shaped arms, nails on her fingers and toes
        dress.accept("rose_gold_bikini", 1);
        long a0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.armsDrawn);
        long l0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.legsDrawn);
        long toes0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toesDrawn);
        long h0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn);
        long t0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn);
        pic.accept("hands_feet_whole", WHOLE);
        pic.accept("hands_feet_hands", HANDS);
        pic.accept("hands_feet_hands_side", new float[]{0.95f, 0.72f, 1.0f, 75});
        pic.accept("hands_feet_feet", FEET);
        pic.accept("hands_feet_feet_side", new float[]{0.4f, 0.06f, 1.0f, 80});
        pic.accept("hands_feet_toes_close", new float[]{0.3f, 0.05f, 0.6f, 20});
        pic.accept("hands_feet_fingers_close", new float[]{0.75f, 0.68f, 0.6f, 25});
        long arms = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.armsDrawn) - a0;
        long legs = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.legsDrawn) - l0;
        long toesDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toesDrawn) - toes0;
        long handNails = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn) - h0;
        long toeNails = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn) - t0;
        // a bottle of red nail polish handed to her: she paints her nails red (and the bottle's used up)
        String polishGiven = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            if (g == null) return "nogirl";
            g.setNoAi(false);
            pl.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.NAIL_POLISH.get(1)));
            var r = com.beckytidus.girlfriendmod.interaction.EntityInteractionHandler.handleGirlFriendInteraction(pl, g);
            return "result=" + r + " nails=" + g.getNailColor() + " left=" + pl.getMainHandItem().getCount() + " bottles=" + com.beckytidus.girlfriendmod.registry.ItemRegistry.NAIL_POLISH.size();
        });
        ctx.waitTicks(20);
        pic.accept("hands_feet_polish_given", new float[]{1.2f, 1.1f, 1.4f, 20});
        // other colours: red, gold, french
        String[] colourNames = {"red", "gold", "french"};
        int[] colours = {2, 6, 10};
        for (int i = 0; i < colours.length; i++) {
            dress.accept("", colours[i]);
            pic.accept("hands_feet_nails_" + colourNames[i], new float[]{0.6f, 0.4f, 1.5f, 15});
        }
        // jewelry: gold, then silver (bracelets, anklets, rings), and her showing them off
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setBodyJewelry(1); });
        ctx.waitTicks(10);
        long j0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.jewelryDrawn);
        pic.accept("hands_feet_jewelry_gold", new float[]{0.6f, 0.45f, 1.4f, 15});
        pic.accept("hands_feet_jewelry_gold_hand", new float[]{0.8f, 0.68f, 0.7f, 30});
        long jewels = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.jewelryDrawn) - j0;
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setBodyJewelry(2); g.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SHOW_OFF_HANDS, 60); } });
        ctx.waitTicks(16);
        pic.accept("hands_feet_jewelry_silver_show_off", new float[]{1.2f, 1.1f, 1.4f, 10});
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.ADMIRE_NAILS, 60); });
        ctx.waitTicks(20);
        pic.accept("hands_feet_admire_nails", new float[]{1.2f, 1.1f, 1.4f, 20});
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setBodyJewelry(0); });
        ctx.waitTicks(40);
        // in sneakers: her feet covered, so no toenails (the fingers keep theirs)
        dress.accept("sneakers", 1);
        long t1 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn);
        long toesShod0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toesDrawn);
        long h1 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn);
        pic.accept("hands_feet_sneakers", FEET);
        long shodToes = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn) - t1
            + ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.toesDrawn) - toesShod0; // (no nails and no separate toes in shoes)
        long shodHands = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn) - h1;
        // in poses: hands together at her chest, holding a flower, sitting
        dress.accept("rose_gold_bikini", 1);
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.byName("heart_hands"), 80); });
        ctx.waitTicks(14);
        pic.accept("hands_feet_heart_hands", new float[]{1.2f, 1.15f, 1.3f, 8});
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POPPY)); });
        ctx.waitTicks(10);
        pic.accept("hands_feet_holding", new float[]{0.95f, 0.75f, 1.2f, 25});
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); g.setSittingState(true); } });
        ctx.waitTicks(20);
        pic.accept("hands_feet_sitting", new float[]{0.7f, 0.3f, 1.6f, 20});
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) g.setSittingState(false); });
        // switched off: the plain blocky arms, no shaped arms drawn, no nails
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setHandsFeet(0); g.setBodyJewelry(1); } });
        ctx.waitTicks(10);
        long a2 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.armsDrawn + com.beckytidus.girlfriendmod.client.parts.HandsFeet.legsDrawn);
        long n2 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn + com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn
            + com.beckytidus.girlfriendmod.client.parts.HandsFeet.jewelryDrawn);
        pic.accept("hands_feet_blocky", WHOLE);
        long blockyArms = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.armsDrawn + com.beckytidus.girlfriendmod.client.parts.HandsFeet.legsDrawn) - a2;
        long blockyNails = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.parts.HandsFeet.handNailsDrawn + com.beckytidus.girlfriendmod.client.parts.HandsFeet.toeNailsDrawn
            + com.beckytidus.girlfriendmod.client.parts.HandsFeet.jewelryDrawn) - n2;
        // idly, with her nails done she now and then has a look at them (and shows off her jewelry), not without
        String idle = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            if (g == null) return "nogirl";
            java.util.function.IntPredicate has = e -> g.idlePool().stream().anyMatch(q -> q[0] == e);
            g.setHandsFeet(1);
            g.setNailColor(0);
            g.setBodyJewelry(0);
            boolean without = has.test(com.beckytidus.girlfriendmod.anim.Emotes.ADMIRE_NAILS) || has.test(com.beckytidus.girlfriendmod.anim.Emotes.SHOW_OFF_HANDS);
            g.setNailColor(3);
            g.setBodyJewelry(3);
            boolean with = has.test(com.beckytidus.girlfriendmod.anim.Emotes.ADMIRE_NAILS) && has.test(com.beckytidus.girlfriendmod.anim.Emotes.SHOW_OFF_HANDS);
            return "without=" + without + " with=" + with;
        });
        // "Paint her nails" (the menu): she picks... you pick red, she paints them, shows them off, and it ends
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setHandsFeet(1); g.setNailColor(0); g.setBodyJewelry(0); } });
        int painted0 = com.beckytidus.girlfriendmod.interaction.SceneActions.nailsPainted;
        String paintStart = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            var def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("paint_nails");
            if (g == null || def == null) return g == null ? "noGirl" : "noScene";
            g.setRelationshipLevel(Math.max(g.getRelationshipLevel(), 60));
            String why = g.startInteraction(pl, def, true);
            return why == null ? "started" : why;
        });
        ctx.waitTicks(20);
        java.util.function.IntFunction<String> choose = idx -> sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var g = SceneStage.girl();
            if (g == null || g.getSession() == null) return "none";
            g.getSession().choose(pl, idx);
            return g.getSession() == null ? "ended" : g.getSession().stage().id;
        });
        String paintPath = choose.apply(1); // Red
        ctx.runOnClient(mc -> { if (!(mc.gui.screen() == null)) mc.gui.setScreen(null); });
        ctx.waitTicks(70);
        pic.accept("hands_feet_paint_nails", new float[]{1.2f, 1.0f, 1.6f, 25});
        int paintedNails = sp.getServer().computeOnServer(server -> SceneStage.girl() == null ? -1 : SceneStage.girl().getNailColor());
        String reached = "?";
        for (int w = 0; w < 200; w += 10) {
            reached = sp.getServer().computeOnServer(server -> SceneStage.girl() == null || SceneStage.girl().getSession() == null ? "none" : SceneStage.girl().getSession().stage().id);
            if (reached.equals("done")) break;
            ctx.waitTicks(10);
        }
        paintPath += ">" + reached + ">" + choose.apply(0);
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
        boolean paintOk = paintStart.equals("started") && paintedNails == 2 && com.beckytidus.girlfriendmod.interaction.SceneActions.nailsPainted > painted0
            && paintPath.equals("paint_red>done>ended");
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK paint_nails start={} path={} nails={} {}", paintStart, paintPath, paintedNails, paintOk ? "PASS" : "FAIL");
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setHandsFeet(0); g.setNailColor(1); g.setBodyJewelry(1); } });
        ctx.waitTicks(10);
        // the Figure screen: its two buttons switch them, and everything on it fits on the screen
        String screen = ctx.computeOnClient(mc -> {
            var stage = SceneStage.girl();
            GirlFriendEntity g = null;
            for (var e : mc.level.entitiesForRendering()) if (e instanceof GirlFriendEntity gg && (g == null || stage != null && gg.getId() == stage.getId())) g = gg;
            if (g == null) return "nogirl";
            restore(mc);
            var fs = new com.beckytidus.girlfriendmod.client.screen.FigureScreen(g, null);
            mc.gui.setScreen(fs);
            int before = g.getHandsFeet(), nb = g.getNailColor();
            int jb = g.getBodyJewelry();
            fs.toggleHands();
            fs.cycleNails();
            fs.cycleJewelry();
            int after = g.getHandsFeet(), na = g.getNailColor(), ja = g.getBodyJewelry();
            int off = 0, wide = 0;
            StringBuilder cut = new StringBuilder();
            for (var w : fs.children())
                if (w instanceof net.minecraft.client.gui.components.AbstractWidget aw) {
                    if (aw.getX() < 0 || aw.getY() < 0 || aw.getX() + aw.getWidth() > fs.width || aw.getY() + aw.getHeight() > fs.height) off++;
                    // (a label cut off at the button's edge: "Hands & feet: Pr" once)
                    // (the game scrolls a label wider than the button less 2 a side)
                    if (aw instanceof net.minecraft.client.gui.components.Button && mc.font.width(aw.getMessage()) > aw.getWidth() - 4) {
                        wide++;
                        cut.append(" '").append(aw.getMessage().getString()).append("' ").append(mc.font.width(aw.getMessage())).append('/').append(aw.getWidth());
                    }
                }
            return "hands " + before + ">" + after + " nails " + nb + ">" + na + " jewelry " + jb + ">" + ja + " offScreen=" + off + " cutLabels=" + wide + " panel=" + fs.H + "/" + fs.height + cut;
        });
        ctx.waitTicks(10);
        ctx.takeScreenshot("hands_feet_figure_screen");
        ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); });
        sp.getServer().runOnServer(server -> { var g = SceneStage.girl(); if (g != null) { g.setHandsFeet(1); g.setNailColor(0); g.setBodyJewelry(0); } });
        sp.getServer().runOnServer(SceneStage::stop);
        ctx.waitTicks(10);
        boolean ok = arms > 0 && legs > 0 && toesDrawn > 0 && handNails > 0 && toeNails > 0 && shodToes == 0 && shodHands > 0 && blockyArms == 0 && blockyNails == 0
            && polishGiven.matches("result=.* nails=2 left=0 bottles=10") && idle.equals("without=false with=true")
            && jewels > 0 && screen.matches("hands 0>1 nails 1>2 jewelry 1>2 offScreen=0 cutLabels=0 panel=.*");
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK hands_feet polish: {} idle: {} armsDrawn={} legsDrawn={} toes={} jewelry={} handNails={} toeNails={} inSneakers: toes={} hands={} blocky: arms={} nails={} screen: {} {}",
            polishGiven, idle, arms, legs, toesDrawn, jewels, handNails, toeNails, shodToes, shodHands, blockyArms, blockyNails, screen, ok ? "PASS" : "FAIL");
    }

    private static void test_formula_car(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (!TestPlan.want("formula_car")) return;
        long f0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.FormulaCar.drawn);
        String fSpawn = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var lvl = server.overworld();
            int y = SceneStage.Y + 1;
            for (int x = 11300; x <= 11360; x++) for (int z = 10960; z <= 11100; z++) {
                for (int yy = y; yy < y + 4; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
            }
            pl.setHealth(pl.getMaxHealth());
            var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FORMULA, lvl);
            car.snapTo(11330.5, y, 10970.5, 0, 0);
            lvl.addFreshEntity(car);
            pl.startRiding(car);
            return "kind=" + car.kind + " colour=" + car.getColor().getSerializedName() + " name=" + car.kindName() + " seats=" + car.seats() + " aboard=" + car.people();
        });
        ctx.runOnClient(mc -> { mc.gui.setScreen(null); restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        ctx.waitTicks(15);
        double[][] views = {{3.0, 1.2, 3.6}, {4.2, 0.8, 0}, {-2.8, 1.4, -3.9}};
        String[] names = {"formula_car_front", "formula_car_side", "formula_car_rear"};
        for (int i = 0; i < 3; i++) {
            double[] vw = views[i];
            ctx.runOnClient(mc -> {
                var v = mc.player.getVehicle();
                if (v != null) aimShot(mc, v.position().add(new Vec3(vw[0], vw[1], vw[2]).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(0, 0.4, 0));
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(3);
            ctx.takeScreenshot(names[i]);
        }
        ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
        ctx.waitTicks(40);
        String fFast = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? String.format(java.util.Locale.ROOT, "%.2f", c.getDeltaMovement().horizontalDistance()) : "0");
        ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
        ctx.waitTicks(40);
        long fDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.FormulaCar.drawn) - f0;
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            pl.stopRiding();
            pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
        });
        ctx.runOnClient(mc -> { restore(mc); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.options.setCameraType(CameraType.FIRST_PERSON); });
        ctx.waitTicks(20);
        boolean fOk = fSpawn.equals("kind=10 colour=red name=formula car seats=1 aboard=1") && Double.parseDouble(fFast) > 1.0 && fDrawn > 20;
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK formula_car {} speed={} drawn={} {}", fSpawn, fFast, fDrawn, fOk ? "PASS" : "FAIL");
    }

    private static void test_car_hauler(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("car_hauler")) {
            long wb0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.WidebodyCar.drawn);
            long hl0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Hauler.drawn);
            String setup = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                int y = SceneStage.Y + 1;
                for (int x = 11150; x <= 11250; x++) for (int z = 10960; z <= 11100; z++) {
                    for (int yy = y; yy < y + 6; yy++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, yy, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, yy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                }
                pl.teleportTo(lvl, 11204.5, y, 10990.5, java.util.Set.of(), 0, 0, true);
                var hauler = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.CAR_HAULER, lvl);
                hauler.snapTo(11200.5, y, 11000.5, 0, 0);
                lvl.addFreshEntity(hauler);
                var wide = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY, lvl);
                return "hauler=" + hauler.kind + "," + hauler.kindName() + " widebody=" + wide.kind + "," + wide.getColor().getSerializedName() + "," + wide.getFinish() + "," + wide.kindName();
            });
            // six cars, one at a time, to the foot of the ramps
            com.beckytidus.girlfriendmod.entity.CarEntity.hauled = 0;
            for (int k = 0; k < 6; k++) {
                int kk = k;
                sp.getServer().runOnServer(server -> {
                    var lvl = server.overworld();
                    var type = kk % 3 == 0 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY : kk % 3 == 1 ? com.beckytidus.girlfriendmod.registry.EntityRegistry.GT_CAR : com.beckytidus.girlfriendmod.registry.EntityRegistry.SPORTS_CAR;
                    var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, lvl);
                    car.snapTo(11200.5, SceneStage.Y + 1, 11000.5 + com.beckytidus.girlfriendmod.entity.CarEntity.HAULER_RAMP - 0.5, 0, 0);
                    if (kk == 3) car.setFinish(com.beckytidus.girlfriendmod.entity.CarEntity.GLOSS);
                    if (kk == 3) car.setColor(net.minecraft.world.item.DyeColor.BLACK);
                    lvl.addFreshEntity(car);
                });
                ctx.waitTicks(12);
            }
            String loaded = sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                StringBuilder b = new StringBuilder();
                for (var e : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, new net.minecraft.world.phys.AABB(11150, SceneStage.Y - 2, 10960, 11250, SceneStage.Y + 10, 11100)))
                    if (e.kind == com.beckytidus.girlfriendmod.entity.CarEntity.HAULER) {
                        b.append("aboard=").append(e.carsAboard());
                        int low = 0, high = 0;
                        for (var r : e.getPassengers()) {
                            double dy = r.getY() - e.getY();
                            if (Math.abs(dy - com.beckytidus.girlfriendmod.entity.CarEntity.HAULER_LOW) < 0.2) low++;
                            if (Math.abs(dy - com.beckytidus.girlfriendmod.entity.CarEntity.HAULER_HIGH) < 0.2) high++;
                        }
                        b.append(" low=").append(low).append(" high=").append(high);
                    }
                return b + " hauled=" + com.beckytidus.girlfriendmod.entity.CarEntity.hauled;
            });
            // the loaded hauler parked, ramps down
            ctx.runOnClient(mc -> {
                aimShot(mc, new Vec3(11192, SceneStage.Y + 5, 10984), new Vec3(11200.5, SceneStage.Y + 2, 10996));
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(5);
            ctx.takeScreenshot("car_hauler_loaded");
            ctx.runOnClient(mc -> aimShot(mc, new Vec3(11207, SceneStage.Y + 3.5, 11008), new Vec3(11200.5, SceneStage.Y + 2.2, 10998)));
            ctx.waitTicks(3);
            ctx.takeScreenshot("car_hauler_front");
            // drive it off: you in the cab, the cars come too
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                for (var e : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, new net.minecraft.world.phys.AABB(11150, SceneStage.Y - 2, 10960, 11250, SceneStage.Y + 10, 11100)))
                    if (e.kind == com.beckytidus.girlfriendmod.entity.CarEntity.HAULER) pl.startRiding(e);
            });
            ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            ctx.waitTicks(10);
            ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.waitTicks(60);
            ctx.runOnClient(mc -> {
                var v = mc.player.getVehicle();
                if (v != null) aimShot(mc, v.position().add(new Vec3(9, 4, -4).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(new Vec3(0, 2, -2.5).yRot((float) Math.toRadians(-v.getYRot()))));
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(2);
            ctx.takeScreenshot("car_hauler_driving");
            ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
            ctx.waitTicks(40);
            ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_S);
            ctx.waitTicks(20);
            String moved = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                if (!(pl.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity h)) return "not aboard";
                double far = 0;
                for (var r : h.getPassengers()) if (r instanceof com.beckytidus.girlfriendmod.entity.CarEntity) far = Math.max(far, r.position().distanceTo(h.position()));
                String out = String.format(java.util.Locale.ROOT, "travelled=%.1f carsAboard=%d furthest=%.1f", h.getZ() - 11000.5, h.carsAboard(), far);
                pl.stopRiding();
                // roll one off
                boolean off = h.unloadOne();
                com.beckytidus.girlfriendmod.entity.CarEntity got = null;
                for (var e : server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, h.getBoundingBox().inflate(16)))
                    if (e != h && !e.isPassenger()) got = e;
                return out + " unloaded=" + off + " left=" + h.carsAboard() + " behind=" + (got == null ? "none" : String.format(java.util.Locale.ROOT, "%.1f", h.getZ() - got.getZ()));
            });
            // the widebody close up: front, side and back, then drive it
            String wbFast = "0";
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.WIDEBODY, lvl);
                car.snapTo(11170.5, SceneStage.Y + 1, 10970.5, 0, 0);
                lvl.addFreshEntity(car);
                pl.startRiding(car);
            });
            ctx.waitTicks(10);
            double[][] wviews = {{2.9, 1.1, 3.6}, {4.2, 0.8, 0}, {-2.8, 1.4, -3.9}};
            String[] wnames = {"widebody_gold_front", "widebody_gold_side", "widebody_gold_rear"};
            for (int i = 0; i < 3; i++) {
                double[] vw = wviews[i];
                ctx.runOnClient(mc -> {
                    var v = mc.player.getVehicle();
                    if (v != null) aimShot(mc, v.position().add(new Vec3(vw[0], vw[1], vw[2]).yRot((float) Math.toRadians(-v.getYRot()))), v.position().add(0, 0.45, 0));
                    if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
                });
                ctx.waitTicks(3);
                ctx.takeScreenshot(wnames[i]);
            }
            ctx.runOnClient(mc -> { restore(mc); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            ctx.getInput().holdKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.waitTicks(40);
            wbFast = ctx.computeOnClient(mc -> mc.player.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.CarEntity c ? String.format(java.util.Locale.ROOT, "%.2f", c.getDeltaMovement().horizontalDistance()) : "0");
            ctx.getInput().releaseKey(com.mojang.blaze3d.platform.InputConstants.KEY_W);
            ctx.waitTicks(40);
            long wbDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.WidebodyCar.drawn) - wb0;
            long hlDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.Hauler.drawn) - hl0;
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                pl.stopRiding();
                pl.teleportTo(server.overworld(), 0.5, SceneStage.Y + 1, 0.5, java.util.Set.of(), 0, 0, true);
            });
            ctx.runOnClient(mc -> { restore(mc); if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); mc.options.setCameraType(CameraType.FIRST_PERSON); });
            ctx.waitTicks(20);
            double travelled = moved.startsWith("travelled=") ? Double.parseDouble(moved.replaceAll("^travelled=(-?[0-9.]+).*", "$1")) : 0;
            double furthest = moved.contains("furthest=") ? Double.parseDouble(moved.replaceAll(".*furthest=([0-9.]+).*", "$1")) : 99;
            double behind = moved.matches(".*behind=[0-9.]+$") ? Double.parseDouble(moved.replaceAll(".*behind=([0-9.]+)$", "$1")) : 0;
            boolean haulOk = setup.equals("hauler=8,car hauler widebody=9,yellow,1,widebody classic") && loaded.startsWith("aboard=6 low=3 high=3") && travelled > 8
                && moved.contains("carsAboard=6") && furthest < 8 && moved.contains("unloaded=true left=5") && behind > 9 && Double.parseDouble(wbFast) > 0.9
                && wbDrawn > 20 && hlDrawn > 20;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK car_hauler {} | {} | {} | widebodySpeed={} drawn={},{} {}", setup, loaded, moved, wbFast, wbDrawn, hlDrawn, haulOk ? "PASS" : "FAIL");
        }
    }

    private static void test_outlet_mall(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("outlet_mall")) {
            com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
            var omO = sp.getServer().computeOnServer(server -> buildDistrict(server, "outlets"));
            String omRes = omO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = omO.getX(), g = omO.getY(), z0 = omO.getZ();
                var M = com.beckytidus.girlfriendmod.city.OutletMall.class;
                double[] floor = com.beckytidus.girlfriendmod.city.OutletMall.point(203, 4), outer = com.beckytidus.girlfriendmod.city.OutletMall.point(203, 8.2),
                    inner = com.beckytidus.girlfriendmod.city.OutletMall.point(203, -8.2), curve = com.beckytidus.girlfriendmod.city.OutletMall.point(com.beckytidus.girlfriendmod.city.OutletMall.LS + 40, 0);
                java.util.function.BiFunction<double[], Integer, String> at = (pt, dy) -> bid(lvl, x0 + (int) Math.floor(pt[0]), g + dy, z0 + (int) Math.floor(pt[1]));
                return "shops=" + com.beckytidus.girlfriendmod.city.OutletMall.shops + " signs=" + com.beckytidus.girlfriendmod.city.OutletMall.signs
                    + " entrances=" + com.beckytidus.girlfriendmod.city.OutletMall.entrances + " anchors=" + com.beckytidus.girlfriendmod.city.OutletMall.anchors
                    + " tables=" + com.beckytidus.girlfriendmod.city.OutletMall.tables + " stalls=" + com.beckytidus.girlfriendmod.city.OutletMall.stalls
                    + " seats=" + com.beckytidus.girlfriendmod.city.OutletMall.seats + " machines=" + com.beckytidus.girlfriendmod.city.OutletMall.machines
                    + " lamps=" + com.beckytidus.girlfriendmod.city.OutletMall.lamps + " kiosks=" + com.beckytidus.girlfriendmod.city.OutletMall.kiosks
                    + " parked=" + com.beckytidus.girlfriendmod.city.OutletMall.parked
                    + " floor=" + at.apply(floor, 0) + " skylight=" + at.apply(com.beckytidus.girlfriendmod.city.OutletMall.point(203, 0), 10) + " open=" + at.apply(floor, 5) + " curveFloor=" + at.apply(curve, 0)
                    + " outerFront=" + at.apply(outer, 2) + " innerFront=" + at.apply(inner, 2)
                    + " fountain=" + bid(lvl, x0 + 360, g + 1, z0 + 220) + " foodFloor=" + bid(lvl, x0 + 330, g, z0 + 200);
            });
            java.util.function.ToIntFunction<String> num = key -> omRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(omRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean omOk = num.applyAsInt("shops") >= 70 && num.applyAsInt("signs") >= 40 && omRes.contains("entrances=6") && omRes.contains("anchors=4")
                && num.applyAsInt("tables") >= 40 && omRes.contains("stalls=8") && num.applyAsInt("seats") >= 150 && num.applyAsInt("machines") >= 30
                && num.applyAsInt("lamps") >= 40 && num.applyAsInt("kiosks") >= 20 && num.applyAsInt("parked") >= 40
                && omRes.matches(".*floor=(white|light_gray)_concrete .*") && omRes.contains("skylight=glass") && omRes.contains("open=air")
                && omRes.matches(".*curveFloor=(white|light_gray)_concrete .*") && omRes.contains("outerFront=glass") && omRes.contains("innerFront=glass")
                && omRes.contains("fountain=water") && omRes.matches(".*foodFloor=(white_concrete|yellow_terracotta)$");
            String omUnk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
            omOk &= omUnk.equals("[]");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK outlet_mall {} unknown={} {}", omRes, omUnk, omOk ? "PASS" : "FAIL");
            if (omO != null) {
                shot(ctx, sp, omO, look(360, 90, 380, 360, 0, 220), "outlets_from_above");
                double[] e = com.beckytidus.girlfriendmod.city.OutletMall.point(com.beckytidus.girlfriendmod.city.OutletMall.LS + Math.PI * com.beckytidus.girlfriendmod.city.OutletMall.R + 170, 60);
                double[] e2 = com.beckytidus.girlfriendmod.city.OutletMall.point(com.beckytidus.girlfriendmod.city.OutletMall.LS + Math.PI * com.beckytidus.girlfriendmod.city.OutletMall.R + 170, 30);
                shot(ctx, sp, omO, look(e[0] + 10, 8, e[1], e2[0], 9, e2[1]), "outlets_entrance");
                double[] c0 = com.beckytidus.girlfriendmod.city.OutletMall.point(190, 4), c1 = com.beckytidus.girlfriendmod.city.OutletMall.point(300, 0);
                shot(ctx, sp, omO, look(c0[0], 3, c0[1] + 2, c1[0], 2.5, c1[1]), "outlets_concourse");
                shot(ctx, sp, omO, look(330, 6, 245, 375, 2, 205), "outlets_food_court");
                shot(ctx, sp, omO, look(300, 5, 100, 300, 3, 92), "outlets_cinema");
                double[] a = com.beckytidus.girlfriendmod.city.OutletMall.point(com.beckytidus.girlfriendmod.city.OutletMall.LS + Math.PI * com.beckytidus.girlfriendmod.city.OutletMall.R + 250, 20);
                double[] a2 = com.beckytidus.girlfriendmod.city.OutletMall.point(com.beckytidus.girlfriendmod.city.OutletMall.LS + Math.PI * com.beckytidus.girlfriendmod.city.OutletMall.R + 230, 40);
                shot(ctx, sp, omO, look(a[0], 4, a[1], a2[0], 2, a2[1]), "outlets_arcade");
            }
        }
    }

    private static void test_los_angeles(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("los_angeles")) {
            com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
            var laO = sp.getServer().computeOnServer(server -> buildDistrict(server, "losangeles"));
            String laRes = laO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = laO.getX(), g = laO.getY(), z0 = laO.getZ();
                var L = com.beckytidus.girlfriendmod.city.LosAngeles.class;
                return "towers=" + com.beckytidus.girlfriendmod.city.LosAngeles.towers + " palms=" + com.beckytidus.girlfriendmod.city.LosAngeles.palms
                    + " stars=" + com.beckytidus.girlfriendmod.city.LosAngeles.stars + " mansions=" + com.beckytidus.girlfriendmod.city.LosAngeles.mansions
                    + " canalHouses=" + com.beckytidus.girlfriendmod.city.LosAngeles.canalHouses + " bungalows=" + com.beckytidus.girlfriendmod.city.LosAngeles.bungalows
                    + " billboards=" + com.beckytidus.girlfriendmod.city.LosAngeles.billboards + " theatres=" + com.beckytidus.girlfriendmod.city.LosAngeles.theatres
                    + " shops=" + com.beckytidus.girlfriendmod.city.LosAngeles.shops + " apartments=" + com.beckytidus.girlfriendmod.city.LosAngeles.apartments
                    + " freeway=" + com.beckytidus.girlfriendmod.city.LosAngeles.freewayBlocks + " tallest=" + com.beckytidus.girlfriendmod.city.LosAngeles.tallest
                    + " lamps=" + com.beckytidus.girlfriendmod.city.LosAngeles.lamps + " hydrants=" + com.beckytidus.girlfriendmod.city.LosAngeles.hydrants + " benches=" + com.beckytidus.girlfriendmod.city.LosAngeles.benches
                + " landmarks=" + com.beckytidus.girlfriendmod.city.LosAngeles.landmarks + " parked=" + com.beckytidus.girlfriendmod.city.LosAngeles.parked
                    + " river=" + bid(lvl, x0 + 1348, g - 2, z0 + 500) + " dome=" + bid(lvl, x0 + 330, g + 70, z0 + 70)
                    + " star=" + bid(lvl, x0 + 93, g, z0 + 223) + " freewayDeck=" + bid(lvl, x0 + 924, g + 8, z0 + 600)
                    + " lake=" + bid(lvl, x0 + 1010, g, z0 + 320) + " homePlate=" + bid(lvl, x0 + 1180, g, z0 + 245) + " canal=" + bid(lvl, x0 + 10, g - 1, z0 + 950);
            });
            java.util.function.ToIntFunction<String> laNum = key -> laRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(laRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean laOk = laNum.applyAsInt("towers") >= 40 && laNum.applyAsInt("palms") >= 300 && laNum.applyAsInt("stars") >= 300 && laNum.applyAsInt("mansions") >= 10
                && laNum.applyAsInt("canalHouses") >= 20 && laNum.applyAsInt("bungalows") >= 100 && laNum.applyAsInt("billboards") >= 5 && laNum.applyAsInt("theatres") >= 3
                && laNum.applyAsInt("shops") >= 30 && laNum.applyAsInt("apartments") >= 30 && laNum.applyAsInt("freeway") >= 30000 && laNum.applyAsInt("tallest") >= 220
                && laNum.applyAsInt("lamps") >= 200 && laNum.applyAsInt("hydrants") >= 150 && laNum.applyAsInt("benches") >= 150 && laRes.contains("landmarks=1023 ") && laNum.applyAsInt("parked") >= 50 && laRes.contains("river=water") && laRes.contains("dome=oxidized_cut_copper")
                && laRes.contains("star=pink_terracotta") && laRes.matches(".*freewayDeck=(black|white|yellow)_concrete .*") && laRes.contains("lake=water")
                && laRes.contains("homePlate=red_sand") && laRes.contains("canal=water");
            String laUnk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
            laOk &= laUnk.equals("[]");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK los_angeles {} unknown={} {}", laRes, laUnk, laOk ? "PASS" : "FAIL");
            if (laO != null) {
                shot(ctx, sp, laO, look(1170, 60, 640, 1120, 140, 450), "la_skyline");
                shot(ctx, sp, laO, look(700, 170, 760, 700, 0, 560), "la_from_above");
                shot(ctx, sp, laO, look(300, 5, 231, 380, 0, 230), "la_hollywood_blvd");
                shot(ctx, sp, laO, look(330, 72, 150, 330, 58, 70), "la_observatory");
                shot(ctx, sp, laO, look(870, 30, 470, 930, 12, 420), "la_freeway_stack");
                shot(ctx, sp, laO, look(262, 3, 470, 262, 6, 350), "la_shopping_street");
                shot(ctx, sp, laO, look(120, 14, 990, 200, 2, 930), "la_venice_canals");
                shot(ctx, sp, laO, look(1010, 40, 400, 1010, 0, 320), "la_echo_park");
                shot(ctx, sp, laO, look(1180, 40, 390, 1180, 5, 280), "la_ballpark");
                shot(ctx, sp, laO, look(1300, 12, 600, 1348, 6, 640), "la_river_viaduct");
                shot(ctx, sp, laO, look(1160, 10, 560, 1100, 14, 515), "la_concert_hall");
                shot(ctx, sp, laO, look(1245, 20, 580, 1245, 40, 510), "la_city_hall");
            }
        }
    }

    private static void test_raceway(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("raceway")) {
            com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
            var rwO = sp.getServer().computeOnServer(server -> buildDistrict(server, "raceway"));
            String rwRes = rwO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = rwO.getX(), g = rwO.getY(), z0 = rwO.getZ();
                int gtNear = 0;
                for (var e : lvl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class, new net.minecraft.world.phys.AABB(x0, g - 2, z0, x0 + 900, g + 10, z0 + 620)))
                    if (e.kind == com.beckytidus.girlfriendmod.entity.CarEntity.GT) gtNear++;
                return "points=" + com.beckytidus.girlfriendmod.city.Raceway.trackPoints + " garages=" + com.beckytidus.girlfriendmod.city.Raceway.garages
                    + " raceCars=" + com.beckytidus.girlfriendmod.city.Raceway.raceCars + " gtCars=" + gtNear + " seats=" + com.beckytidus.girlfriendmod.city.Raceway.seats
                    + " tyres=" + com.beckytidus.girlfriendmod.city.Raceway.tyres + " gravel=" + com.beckytidus.girlfriendmod.city.Raceway.gravel
                    + " posts=" + com.beckytidus.girlfriendmod.city.Raceway.posts + " lights=" + com.beckytidus.girlfriendmod.city.Raceway.lights
                    + " haulers=" + com.beckytidus.girlfriendmod.city.Raceway.haulers + " kerbs=" + com.beckytidus.girlfriendmod.city.Raceway.kerbBlocks
                    + " straight=" + bid(lvl, x0 + 300, g, z0 + 520) + " startLine=" + bid(lvl, x0 + 420, g, z0 + 515) + " pitLane=" + bid(lvl, x0 + 400, g, z0 + 492)
                    + " lamp=" + bid(lvl, x0 + 421, g + 9, z0 + 516) + " podium=" + bid(lvl, x0 + 628, g + 3, z0 + 475);
            });
            java.util.function.ToIntFunction<String> rwNum = key -> rwRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(rwRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean rwOk = rwNum.applyAsInt("points") >= 3000 && rwRes.contains("garages=12") && rwNum.applyAsInt("raceCars") >= 18 && rwNum.applyAsInt("gtCars") >= 17
                && rwNum.applyAsInt("seats") >= 2000 && rwNum.applyAsInt("tyres") >= 200 && rwNum.applyAsInt("gravel") >= 5000 && rwNum.applyAsInt("posts") >= 8
                && rwRes.contains("lights=5") && rwRes.contains("haulers=4") && rwNum.applyAsInt("kerbs") >= 2000 && rwRes.contains("straight=black_concrete")
                && rwRes.matches(".*startLine=(white|black)_concrete .*") && rwRes.contains("pitLane=gray_concrete") && rwRes.contains("lamp=redstone_lamp")
                && rwRes.contains("podium=gold_block");
            String rwUnk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
            rwOk &= rwUnk.equals("[]");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK raceway {} unknown={} {}", rwRes, rwUnk, rwOk ? "PASS" : "FAIL");
            if (rwO != null) {
                shot(ctx, sp, rwO, look(450, 80, 470, 450, 0, 330), "raceway_from_above");
                shot(ctx, sp, rwO, look(330, 6, 520, 400, 0, 520), "raceway_grid");
                shot(ctx, sp, rwO, look(400, 3, 494, 400, 2, 474), "raceway_garages");
                shot(ctx, sp, rwO, look(860, 25, 520, 800, 0, 440), "raceway_hairpin");
                shot(ctx, sp, rwO, look(300, 18, 556, 400, 2, 516), "raceway_grandstand");
                shot(ctx, sp, rwO, look(230, 12, 395, 330, 3, 435), "raceway_paddock");
            }
        }
    }

    private static void test_new_towns(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("new_towns")) {
            com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
            var dwO = sp.getServer().computeOnServer(server -> buildDistrict(server, "dustwater"));
            String dwRes = dwO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = dwO.getX(), g = dwO.getY(), z0 = dwO.getZ();
                return "adobes=" + com.beckytidus.girlfriendmod.city.DesertTown.adobes + " cacti=" + com.beckytidus.girlfriendmod.city.DesertTown.cacti
                    + " buttes=" + com.beckytidus.girlfriendmod.city.DesertTown.buttes + " rooms=" + com.beckytidus.girlfriendmod.city.DesertTown.motelRooms
                    + " speakers=" + com.beckytidus.girlfriendmod.city.DesertTown.speakers + " shops=" + com.beckytidus.girlfriendmod.city.DesertTown.shops
                    + " road=" + bid(lvl, x0 + 260, g, z0 + 197) + " pool=" + bid(lvl, x0 + 310, g, z0 + 240) + " screen=" + bid(lvl, x0 + 185, g + 15, z0 + 370)
                    + " tank=" + bid(lvl, x0 + 127, g + 25, z0 + 110) + " butte=" + bid(lvl, x0 + 470, g + 20, z0 + 50);
            });
            java.util.function.ToIntFunction<String> dwNum = key -> dwRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(dwRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean dwOk = dwNum.applyAsInt("adobes") >= 15 && dwNum.applyAsInt("cacti") >= 60 && dwRes.contains("buttes=5") && dwRes.contains("rooms=14")
                && dwNum.applyAsInt("speakers") >= 50 && dwRes.contains("shops=5") && dwRes.matches(".*road=(black|gray)_concrete .*") && dwRes.contains("pool=water")
                && dwRes.contains("screen=white_concrete") && dwRes.contains("tank=light_gray_concrete") && dwRes.matches(".*butte=[a-z_]*terracotta$");
            var atO = sp.getServer().computeOnServer(server -> buildDistrict(server, "altenburg"));
            String atRes = atO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = atO.getX(), g = atO.getY(), z0 = atO.getZ();
                return "houses=" + com.beckytidus.girlfriendmod.city.OldTown.houses + " towers=" + com.beckytidus.girlfriendmod.city.OldTown.towers
                    + " stalls=" + com.beckytidus.girlfriendmod.city.OldTown.stalls + " boxes=" + com.beckytidus.girlfriendmod.city.OldTown.flowerBoxes
                    + " wall=" + bid(lvl, x0 + 100, g + 8, z0 + 2) + " gate=" + bid(lvl, x0 + 240, g + 3, z0 + 2) + " fountain=" + bid(lvl, x0 + 232, g + 1, z0 + 200)
                    + " river=" + bid(lvl, x0 + 100, g - 1, z0 + 300 + (int) Math.round(8 * Math.sin(100 * 0.02))) + " keep=" + bid(lvl, x0 + 378, g + 16 + 10, z0 + 90)
                    + " lane=" + bid(lvl, x0 + 240, g, z0 + 100);
            });
            java.util.function.ToIntFunction<String> atNum = key -> atRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(atRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean atOk = atNum.applyAsInt("houses") >= 80 && atNum.applyAsInt("towers") >= 20 && atRes.contains("stalls=10") && atNum.applyAsInt("boxes") >= 150
                && atRes.matches(".*wall=(mossy_)?stone_bricks .*") && atRes.contains("gate=air") && atRes.contains("fountain=water") && atRes.contains("river=water")
                && atRes.contains("keep=stone_bricks") && atRes.matches(".*lane=(mossy_cobblestone|stone|cobblestone)$");
            var okO = sp.getServer().computeOnServer(server -> buildDistrict(server, "oakridge"));
            String okRes = okO == null ? "notBuilt" : sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int x0 = okO.getX(), g = okO.getY(), z0 = okO.getZ();
                return "halls=" + com.beckytidus.girlfriendmod.city.CollegeTown.halls + " dorms=" + com.beckytidus.girlfriendmod.city.CollegeTown.dorms
                    + " shops=" + com.beckytidus.girlfriendmod.city.CollegeTown.shops + " oaks=" + com.beckytidus.girlfriendmod.city.CollegeTown.oaks
                    + " bikes=" + com.beckytidus.girlfriendmod.city.CollegeTown.bikes + " columns=" + com.beckytidus.girlfriendmod.city.CollegeTown.columns
                    + " spire=" + bid(lvl, x0 + 260, g + 60, z0 + 98) + " endZone=" + bid(lvl, x0 + 470, g, z0 + 95) + " path=" + bid(lvl, x0 + 260, g, z0 + 200);
            });
            java.util.function.ToIntFunction<String> okNum = key -> okRes.matches(".*" + key + "=(\\d+).*") ? Integer.parseInt(okRes.replaceAll(".*" + key + "=(\\d+).*", "$1")) : -1;
            boolean okOk = okRes.contains("halls=6") && okNum.applyAsInt("dorms") >= 3 && okNum.applyAsInt("shops") >= 8 && okNum.applyAsInt("oaks") >= 8 && okNum.applyAsInt("bikes") >= 24
                && okNum.applyAsInt("columns") >= 40 && okRes.contains("spire=gold_block") && okRes.contains("endZone=red_concrete") && okRes.contains("path=bricks");
            String ntUnk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
            boolean ntOk = dwOk && atOk && okOk && ntUnk.equals("[]");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK new_towns dustwater[{}{}] altenburg[{}{}] oakridge[{}{}] unknown={} {}", dwRes, dwOk ? "" : " FAIL", atRes, atOk ? "" : " FAIL",
                okRes, okOk ? "" : " FAIL", ntUnk, ntOk ? "PASS" : "FAIL");
            if (okO != null) {
                shot(ctx, sp, okO, look(260, 90, 330, 260, 0, 180), "oakridge_from_above");
                shot(ctx, sp, okO, look(260, 8, 270, 260, 20, 98), "oakridge_quad");
                shot(ctx, sp, okO, look(470, 30, 290, 470, 2, 150), "oakridge_stadium");
                shot(ctx, sp, okO, look(100, 5, 380, 160, 0, 380), "oakridge_main_street");
            }
            if (dwO != null) {
                shot(ctx, sp, dwO, look(260, 60, 380, 260, 0, 200), "dustwater_from_above");
                shot(ctx, sp, dwO, look(120, 6, 214, 220, 6, 196), "dustwater_main_road");
                shot(ctx, sp, dwO, look(315, 8, 250, 330, 3, 220), "dustwater_motel");
                shot(ctx, sp, dwO, look(185, 12, 300, 185, 16, 370), "dustwater_drive_in");
            }
            if (atO != null) {
                shot(ctx, sp, atO, look(240, 90, 330, 240, 0, 180), "altenburg_from_above");
                shot(ctx, sp, atO, look(230, 6, 236, 230, 4, 200), "altenburg_square");
                shot(ctx, sp, atO, look(134, 30, 226, 134, 18, 189), "altenburg_cathedral");
                shot(ctx, sp, atO, look(370, 30, 190, 370, 30, 90), "altenburg_castle");
                shot(ctx, sp, atO, look(300, 8, 298, 240, 4, 300), "altenburg_bridge");
            }
        }
    }

    private static void test_roadside_small(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        if (TestPlan.want("roadside_small")) {
            com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.clear();
            final int rx = 60000, rz = 60000;
            String rsRes = sp.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                int g = SceneStage.Y;
                for (int x = rx - 10; x < rx + 330; x++) for (int z = rz - 20; z < rz + 70; z++) {
                    for (int y = g + 1; y < g + 70; y++) if (!lvl.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    lvl.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, g, z), (z < rz - 2 ? net.minecraft.world.level.block.Blocks.SMOOTH_STONE : net.minecraft.world.level.block.Blocks.GRASS_BLOCK).defaultBlockState());
                }
                var R = com.beckytidus.girlfriendmod.city.Roadside.class;
                java.util.List<com.beckytidus.girlfriendmod.city.Roadside.Detail> ds = new java.util.ArrayList<>();
                int[][] kinds = {{5, 10, 5}, {6, 26, 20}, {8, 34, 36}, {9, 60, 46}, {10, 40, 34}, {11, 22, 30}, {12, 8, 6}, {13, 9, 9}};
                int x = rx;
                for (int[] k : kinds) {
                    // facing north (toward the road along z = rz - 10), the drive out to it
                    ds.add(new com.beckytidus.girlfriendmod.city.Roadside.Detail(k[0], x, rz, k[1], k[2], 0, 1, x + k[1] / 2.0, rz - 4));
                    x += k[1] + 6;
                }
                // five power poles in a row, each wired to the one before
                for (int k = 0; k < 5; k++) {
                    int px = rx + k * 40, pz = rz - 16;
                    ds.add(new com.beckytidus.girlfriendmod.city.Roadside.Detail(7, px - 1, pz - 1, 3, 3, 0, 0, k == 0 ? Double.NaN : px - 40, k == 0 ? Double.NaN : pz));
                }
                com.beckytidus.girlfriendmod.city.BuildQueue.submit(lvl, com.beckytidus.girlfriendmod.city.Roadside.steps(ds, g), null, null);
                com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
                int wires = 0;
                for (int xx = rx; xx < rx + 160; xx++) for (int y = g + 7; y <= g + 12; y++) for (int wz : new int[]{rz - 18, rz - 16, rz - 14}) if (bid(lvl, xx, y, wz).equals("iron_bars")) wires++;
                return "busShelter=" + bid(lvl, rx + 1, g + 2, rz + 3) + " bench=" + bid(lvl, rx + 4, g + 1, rz + 2) + " wires=" + wires + " pole=" + bid(lvl, rx + 40, g + 5, rz - 16)
                    + " details=" + ds.size();
            });
            int wires = rsRes.matches(".*wires=(\\d+).*") ? Integer.parseInt(rsRes.replaceAll(".*wires=(\\d+).*", "$1")) : 0;
            String rsUnk = com.beckytidus.girlfriendmod.city.CityBuilder.UNKNOWN.toString();
            boolean rsOk = rsRes.contains("busShelter=glass_pane") && rsRes.contains("bench=spruce_stairs") && wires >= 300 && rsRes.contains("pole=stripped_spruce_log") && rsUnk.equals("[]");
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK roadside_small {} unknown={} {}", rsRes, rsUnk, rsOk ? "PASS" : "FAIL");
            net.minecraft.core.BlockPos ro = new net.minecraft.core.BlockPos(rx, SceneStage.Y, rz);
            shot(ctx, sp, ro, look(20, 8, -14, 60, 3, 20), "roadside_bus_picnic_homestead");
            shot(ctx, sp, ro, look(110, 14, -18, 160, 3, 30), "roadside_hay_campsite");
            shot(ctx, sp, ro, look(220, 10, -24, 270, 4, 20), "roadside_chapel_wreck");
            shot(ctx, sp, ro, look(246, 28, -40, 246, 24, 4), "roadside_turbine");
            shot(ctx, sp, ro, look(-10, 10, -30, 80, 9, -16), "roadside_power_lines");
        }
    }

    private static void stageCheck(ClientGameTestContext ctx, TestSingleplayerContext sp, String after) {
        ctx.waitTicks(10);
        String srv = sp.getServer().computeOnServer(server -> {
            var g = SceneStage.girl();
            var pl = server.getPlayerList().getPlayers().get(0);
            long near = server.overworld().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(40)).size();
            return g == null ? "girl=null" : String.format(java.util.Locale.ROOT, "girl id=%d removed=%s reason=%s at=(%.1f,%.1f,%.1f) lvl=%s you=(%.1f,%.1f,%.1f) vehicle=%s nearGirls=%d",
                g.getId(), g.isRemoved(), g.getRemovalReason(), g.getX(), g.getY(), g.getZ(), g.level().dimension(), pl.getX(), pl.getY(), pl.getZ(), pl.getVehicle(), near);
        });
        String cli = ctx.computeOnClient(mc -> {
            int girls = 0, all = 0;
            for (var e : mc.level.entitiesForRendering()) {
                all++;
                if (e instanceof GirlFriendEntity) girls++;
            }
            return String.format(java.util.Locale.ROOT, "client you=(%.1f,%.1f,%.1f) vehicle=%s entities=%d girls=%d", mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getVehicle(), all, girls);
        });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF STAGE after {}: {} | {}", after, srv, cli);
    }

    /** The signals test's counter before you drive through. */
    private static int SS_REDS;

    /** The car the make-out test sits in. */
    private static com.beckytidus.girlfriendmod.entity.CarEntity MK_CAR;

    /** The coaster cart the theme park test rides. */
    private static net.minecraft.world.entity.Entity TP_CART;

    /** A plane the planes test is watching. */
    private static com.beckytidus.girlfriendmod.entity.SkyPlaneEntity SKY;

    private static String bid(net.minecraft.server.level.ServerLevel lvl, int x, int y, int z) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(lvl.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).getBlock()).getPath();
    }

    /** Builds a district fresh (as the command does) and finishes it now. Returns its corner, or null. */
    private static net.minecraft.core.BlockPos buildDistrict(net.minecraft.server.MinecraftServer server, String id) {
        var pl = server.getPlayerList().getPlayers().get(0);
        try { java.nio.file.Files.deleteIfExists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_" + id + ".txt")); } catch (Exception ignored) { }
        com.beckytidus.girlfriendmod.city.Districts.reload();
        com.beckytidus.girlfriendmod.city.HighwayTraffic.forgetAll();
        pl.setHealth(pl.getMaxHealth());
        server.getCommands().performPrefixedCommand(pl.createCommandSourceStack(), "girlfriend " + id);
        com.beckytidus.girlfriendmod.city.BuildQueue.finishAll(server);
        // (with no city, the test builds districts on top of each other: one built over another is gone, so it's
        // forgotten too; its streets were once still counted, and a stop sign in the suburbs read as Riverton's lights)
        var made = com.beckytidus.girlfriendmod.city.Districts.origin(server, id);
        var mk = com.beckytidus.girlfriendmod.city.Districts.kind(id);
        // (only the countryside towns, whose streets are counted: the older checks rely on the others' records)
        if (made != null && mk != null) for (var k : com.beckytidus.girlfriendmod.city.Districts.TOWNS) {
            if (k.id().equals(id)) continue;
            var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, k.id());
            if (o == null) continue;
            boolean overlaps = o.getX() < made.getX() + mk.w() && made.getX() < o.getX() + k.w() && o.getZ() < made.getZ() + mk.d() && made.getZ() < o.getZ() + k.d();
            if (!overlaps) continue;
            try { java.nio.file.Files.deleteIfExists(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("girlfriend_" + k.id() + ".txt")); } catch (Exception ignored) { }
            com.beckytidus.girlfriendmod.city.Districts.reload();
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF built {} over {}: forgotten", id, k.id());
        }
        FRESH_BUILD = true;
        FRESH_SHOTS = 10;
        // she came along: send her back to the stage (it stays loaded), so she isn't left out here when you go
        var her = SceneStage.girl();
        if (her != null && !her.isRemoved()) her.teleportTo(0.5, SceneStage.Y + 1, 2.5);
        return com.beckytidus.girlfriendmod.city.Districts.origin(server, id);
    }

    /** The highway's traffic: how many cars, and how far they've gone since the last look. */
    private static final java.util.Map<java.util.UUID, Vec3> HW_SEEN = new java.util.HashMap<>();

    private static String highwayCars(net.minecraft.server.MinecraftServer server) {
        var o = com.beckytidus.girlfriendmod.city.Districts.origin(server, "highway");
        var cars = server.overworld().getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.CarEntity.class,
            new net.minecraft.world.phys.AABB(o.getX() - 30, o.getY() - 6, o.getZ() - 30, o.getX() + 290, o.getY() + 40, o.getZ() + 290), c -> c.isTraffic() && c.trafficDriver().route != null);
        double moved = 0;
        int high = 0;
        for (var c : cars) {
            Vec3 was = HW_SEEN.put(c.getUUID(), c.position());
            if (was != null) moved = Math.max(moved, was.distanceTo(c.position()));
            if (c.getY() > o.getY() + 14) high++;
        }
        return "cars=" + cars.size() + " high=" + high + String.format(java.util.Locale.ROOT, " moved=%.1f", moved);
    }

    /** One picture: you stand at (v[5], v[6]) from the corner, the camera at (v[0], v[1], v[2]) looking yaw v[3], pitch v[4]. */
    /**
     * Puts you in a fresh vehicle where you're standing (after a teleport, the spot's entities need a moment to load:
     * spawning in the same tick as the teleport leaves an entity you can't get into). Waits, gets in, and checks
     * the client sees you riding; tries once more if not.
     */
    private static boolean rideNew(ClientGameTestContext ctx, TestSingleplayerContext sp, net.minecraft.world.entity.EntityType<com.beckytidus.girlfriendmod.entity.CarEntity> type, float yaw) {
        for (int attempt = 0; attempt < 2; attempt++) {
            ctx.waitTicks(20);
            sp.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var lvl = server.overworld();
                if (MK_CAR != null && !MK_CAR.isRemoved()) MK_CAR.discard();
                var car = new com.beckytidus.girlfriendmod.entity.CarEntity(type, lvl);
                car.snapTo(pl.getX(), pl.getY(), pl.getZ(), yaw, 0);
                lvl.addFreshEntity(car);
                MK_CAR = car;
            });
            ctx.waitTicks(20);
            sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).startRiding(MK_CAR));
            ctx.waitTicks(10);
            if (ctx.computeOnClient(mc -> mc.player.getVehicle() != null)) return true;
        }
        return false;
    }

    private static com.beckytidus.girlfriendmod.city.StreetTraffic.Junction SS_J;

    /**
     * Puts you at (x, z), at the lowest dry spot from fromY up with room for your feet and eyes (not up on the
     * rooftops: districts didn't always draw for a picture with you standing on top of them).
     */
    static void standOnTop(net.minecraft.server.level.ServerPlayer pl, double x, double z, int fromY) {
        var lvl = (net.minecraft.server.level.ServerLevel) pl.level();
        int px = (int) Math.floor(x + 0.5), pz = (int) Math.floor(z + 0.5);
        lvl.getChunk(px >> 4, pz >> 4);
        // the lowest spot from there up with something to stand on and dry, clear room for feet and eyes
        int y = fromY;
        for (int tries = 0; tries < 300; tries++, y++) {
            var feet = new net.minecraft.core.BlockPos(px, y, pz);
            var fs = lvl.getBlockState(feet);
            var hs = lvl.getBlockState(feet.above());
            var below = lvl.getBlockState(feet.below());
            if (fs.getCollisionShape(lvl, feet).isEmpty() && fs.getFluidState().isEmpty() && hs.getCollisionShape(lvl, feet.above()).isEmpty() && hs.getFluidState().isEmpty()
                && (!below.getCollisionShape(lvl, feet.below()).isEmpty() || y == fromY)) break;
        }
        pl.teleportTo(lvl, px + 0.5, y, pz + 0.5, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
        pl.setHealth(pl.getMaxHealth());
    }

    private static void shot(ClientGameTestContext ctx, TestSingleplayerContext sp, net.minecraft.core.BlockPos o, double[] v, String name) {
        boolean[] flyWas = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            // you stand by the camera, on top of whatever's there, hovering while the picture's taken (your game and
            // the server once put you two blocks apart, inside the floor, and the floor covered the picture; being a
            // spectator for it instead left the next test's shops dark)
            boolean[] was = hover(pl, true, null);
            standOnTop(pl, o.getX() + v[5], o.getZ() + v[6], o.getY() + 1);
            return was;
        });
        ctx.runOnClient(mc -> {
            mc.gui.setScreen(null);
            restore(mc);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(o.getX() + v[0], o.getY() + v[1], o.getZ() + v[2]);
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) v[3];
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) v[4];
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
        });
        settle(ctx, 40, 400);
        if (FRESH_BUILD || FRESH_SHOTS > 0) {
            FRESH_BUILD = false;
            refreshView(ctx, sp, o.getX() + v[0], o.getZ() + v[2]);
        }
        if (FRESH_SHOTS > 0) FRESH_SHOTS--;
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
        long cars0 = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.CarRenderer.drawn);
        ctx.waitTicks(4);
        long carsDrawn = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.car.CarRenderer.drawn) - cars0;
        String sections = ctx.computeOnClient(SceneShots::renderStatus);
        String unstuck = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.unstuck + "/" + String.format(java.util.Locale.ROOT, "%.1f", com.beckytidus.girlfriendmod.client.extra.ShotCamera.lastUnstuck));
        String onScreen = ctx.computeOnClient(mc -> (mc.gui.screen() == null ? "world" : mc.gui.screen().getClass().getSimpleName()) + " camAt=" + (mc.level == null ? "?" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(
            mc.level.getBlockState(net.minecraft.core.BlockPos.containing(com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos)).getBlock()).getPath()) + " eyesIn=" + (mc.player == null ? "?" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(
            mc.level.getBlockState(net.minecraft.core.BlockPos.containing(mc.player.getEyePosition())).getBlock()).getPath()));
        // which thing the game is looking out of (the lens should be in charge here)
        String viewer = ctx.computeOnClient(mc -> {
            var c = mc.getCameraEntity();
            return c == null ? "none" : (c == mc.player ? "you" : c.getName().getString()) + (c.level() == mc.level ? "" : "(OLD WORLD)") + " lensOn=" + com.beckytidus.girlfriendmod.client.extra.ShotCamera.active
                + " selfie=" + com.beckytidus.girlfriendmod.client.extra.SelfieClient.busy() + " staleFixed=" + com.beckytidus.girlfriendmod.client.extra.ShotCamera.staleCameraFixed;
        });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SHOT {} {} carsDrawn={} {} camUnstuck={} screen={} viewer={}", name, sections, carsDrawn, ctx.computeOnClient(SceneShots::aimHit), unstuck, onScreen, viewer);
        // your eyes in a block paint it over the whole picture
        // your eyes in a block paint it over the whole picture (your game and the server must agree it's air)
        String eyes = onScreen.replaceAll(".*eyesIn=", "");
        if (!eyes.equals("air") && !eyes.equals("cave_air") && !eyes.equals("void_air") && !eyes.equals("?")) {
            String srv = sp.getServer().computeOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                var at = net.minecraft.core.BlockPos.containing(pl.getEyePosition());
                return String.format(java.util.Locale.ROOT, "server you=%.1f,%.1f,%.1f eyes=%s", pl.getX(), pl.getY(), pl.getZ(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(pl.level().getBlockState(at).getBlock()).getPath());
            });
            String cli = ctx.computeOnClient(mc -> mc.player == null ? "?" : String.format(java.util.Locale.ROOT, "game you=%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()));
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK eyes_clear {} eyesIn={} | {} | {} FAIL", name, eyes, srv, cli);
        }
        retakeMayMoveYou = true;
        try {
            checkedShot(ctx, name);
        } finally {
            retakeMayMoveYou = false;
        }
        if (TestPlan.debugRender()) rebuiltShot(ctx, name);
        sp.getServer().runOnServer(server -> hover(server.getPlayerList().getPlayers().get(0), false, flyWas));
    }

    /** A picture from your seat in a ride (any question she's popped up closed first, so it doesn't cover the view). */
    static void ridePic(ClientGameTestContext ctx, String name) {
        ctx.runOnClient(mc -> { if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen) mc.gui.setScreen(null); });
        ctx.waitTicks(2);
        ctx.takeScreenshot(name);
    }

    /**
     * A picture of the ride you're on from outside: the camera {@code side} blocks to its left (negative: right),
     * {@code up} above and {@code back} behind it, looking at it.
     */
    static void outsidePic(ClientGameTestContext ctx, String name, double side, double up, double back) {
        ctx.runOnClient(mc -> {
            if (mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen) mc.gui.setScreen(null);
            var v = mc.player == null ? null : mc.player.getVehicle();
            if (v == null) return;
            double r = Math.toRadians(v.getYRot());
            Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r)), left = new Vec3(Math.cos(r), 0, Math.sin(r));
            Vec3 cam = v.position().add(left.scale(side)).add(0, up, 0).subtract(fwd.scale(back));
            double[] lk = look(cam.x, cam.y, cam.z, v.getX(), v.getY() + 1.5, v.getZ());
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) lk[3];
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) lk[4];
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        });
        ctx.waitTicks(8);
        quietRetake(ctx, name);
        ctx.runOnClient(mc -> {
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        });
        ctx.waitTicks(2);
    }

    /** Pictures that came out empty and were taken again (for the log). */
    static int retakes;

    /**
     * Takes the picture, and looks at it: if it came out empty (all sky, or almost one colour: the world around the
     * camera not drawn yet, or the camera stuck in something), everything is redrawn and it's taken again.
     */
    /** Waits until the server has run this many ticks (a busy server runs fewer per second than the game draws). */
    static void waitServerTicks(ClientGameTestContext ctx, TestSingleplayerContext sp, int n) {
        long t0 = sp.getServer().computeOnServer(server -> server.overworld().getGameTime());
        for (int i = 0; i < 40 * n; i += 5) {
            ctx.waitTicks(5);
            if (sp.getServer().computeOnServer(server -> server.overworld().getGameTime()) - t0 >= n) return;
        }
    }

    /** For the log: times a retake rebuilt the whole view. */
    static int retakeRebuilds;
    /** A district was just built: the next picture gets the world round its camera sent again and drawn again first. */
    static volatile boolean FRESH_BUILD;
    /** Pictures after a build that still get the whole view rebuilt first (parts of a new place could stay undrawn). */
    static volatile int FRESH_SHOTS;
    static int freshRefreshes;

    /** Has your game rebuild its whole view, as F3+A does (the render distance down one and back), then waits for it. */
    static void rebuildView(ClientGameTestContext ctx) {
        int rdWas = ctx.computeOnClient(mc -> {
            int rd = mc.options.renderDistance().get();
            mc.options.renderDistance().set(Math.max(2, rd - 1));
            return rd;
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> mc.options.renderDistance().set(rdWas));
        settle(ctx, 20, 400);
    }

    /**
     * How many blocks round (x, z) your game has differently from the server (a grid every 3 blocks, 48 out, from just
     * under the ground to 14 up), and the first one that differs.
     */
    static String mismatch(ClientGameTestContext ctx, TestSingleplayerContext sp, double x, double z) {
        java.util.List<long[]> srv = sp.getServer().computeOnServer(server -> {
            var lvl = server.overworld();
            var pl = server.getPlayerList().getPlayers().get(0);
            int g = pl.blockPosition().getY() - 1;
            java.util.List<long[]> out = new java.util.ArrayList<>();
            for (int dx = -48; dx <= 48; dx += 3) for (int dz = -48; dz <= 48; dz += 3) for (int dy = -1; dy <= 14; dy += 3) {
                var bp = new net.minecraft.core.BlockPos((int) Math.floor(x) + dx, g + dy, (int) Math.floor(z) + dz);
                out.add(new long[]{bp.asLong(), net.minecraft.world.level.block.Block.getId(lvl.getBlockState(bp))});
            }
            return out;
        });
        return ctx.computeOnClient(mc -> {
            int bad = 0;
            String first = "";
            for (long[] e : srv) {
                var bp = net.minecraft.core.BlockPos.of(e[0]);
                if (!mc.level.getChunkSource().hasChunk(bp.getX() >> 4, bp.getZ() >> 4)) continue;
                int id = net.minecraft.world.level.block.Block.getId(mc.level.getBlockState(bp));
                if (id != e[1]) {
                    if (bad++ == 0) first = bp.toShortString() + " game=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(bp).getBlock()).getPath()
                        + " server=" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(net.minecraft.world.level.block.Block.stateById((int) e[1]).getBlock()).getPath();
                }
            }
            return bad + (first.isEmpty() ? "" : " (" + first + ")");
        });
    }

    /** Sends the world round (x, z) to your game again and has it rebuild its whole view (after a big build). */
    static void refreshView(ClientGameTestContext ctx, TestSingleplayerContext sp, double x, double z) {
        // the server's light worked out first (your game only draws a part of the world once its light has come)
        int lightWait = 0;
        while (lightWait < 600 && sp.getServer().computeOnServer(server -> server.overworld().getChunkSource().getLightEngine().hasLightWork())) {
            waitServerTicks(ctx, sp, 10);
            lightWait += 10;
        }
        // then the chunks round the camera sent again, with their light
        sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.city.BuildQueue.resendAround(server.getPlayerList().getPlayers().get(0), x, z, 10));
        waitServerTicks(ctx, sp, 10);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SYNC light work done after {} ticks", lightWait);
        String before = mismatch(ctx, sp, x, z), after = before;
        for (int tries = 0; tries < 4 && !after.startsWith("0"); tries++) {
            sp.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.city.BuildQueue.resendAround(server.getPlayerList().getPlayers().get(0), x, z, 10));
            waitServerTicks(ctx, sp, 20);
            after = mismatch(ctx, sp, x, z);
        }
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF SYNC after a build: blocks your game had wrong {} -> {}", before, after);
        if (!after.startsWith("0")) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK world_sync still wrong after re-sending: {} FAIL", after);
        ctx.waitTicks(10);
        int rdWas = ctx.computeOnClient(mc -> {
            int rd = mc.options.renderDistance().get();
            mc.options.renderDistance().set(Math.max(2, rd - 1));
            return rd;
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> mc.options.renderDistance().set(rdWas));
        settle(ctx, 20, 400);
        freshRefreshes++;
    }

    /**
     * A picture taken mid-scene or mid-ride: if it comes out empty (the view not drawn yet), a short wait for the
     * drawing to finish and once more, nothing moved (moving you or the camera would change the scene).
     */
    static void quietRetake(ClientGameTestContext ctx, String name) {
        java.nio.file.Path f = ctx.takeScreenshot(name);
        for (int k = 0; k < 2; k++) {
            String why = emptyPicture(f);
            if (why == null) return;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} ({}): a moment for the view to finish drawing", name, why);
            settle(ctx, 20, 200);
            f = ctx.takeScreenshot(name);
        }
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {}: {}", name, emptyPicture(f) == null ? "fine now" : emptyPicture(f));
    }

    /** Whether a retake may move you away and back (only while picturing places: shot() sets it). */
    static boolean retakeMayMoveYou;

    static void checkedShot(ClientGameTestContext ctx, String name) {
        // (one of her own questions popping up mid-test once covered a row of outfit pictures: never in a picture)
        if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.beckytidus.girlfriendmod.client.extra.AskScreen)) {
            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(2);
        }
        java.nio.file.Path f = ctx.takeScreenshot(name);
        String h = holes(ctx, f, name);
        // the picture lens can leave parts of the world undrawn that your own eyes see fine (checked: after loading a
        // world, through your eyes there are none). A place's picture with holes is taken again through your eyes,
        // standing (flying) where the lens was
        var hm = java.util.regex.Pattern.compile("holes=(\\d+)/(\\d+)").matcher(h);
        if (hm.find() && Integer.parseInt(hm.group(2)) >= 8 && Integer.parseInt(hm.group(1)) * 100 > 15 * Integer.parseInt(hm.group(2))
            && (retakeMayMoveYou || name.startsWith("district_")) && SP != null) {
            f = eyesShot(ctx, name);
        } else if (hm.find(0) && Integer.parseInt(hm.group(2)) >= 8 && Integer.parseInt(hm.group(1)) * 100 > 15 * Integer.parseInt(hm.group(2))
            && ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active)) {
            // a scene's picture (you can't be moved): the lens's whole view thrown away and drawn again, and once more;
            // the hole check runs again on the new picture (the report judges the last one)
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} (holes, redrawn through the lens): {}", name, h);
            Vec3 camAt = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos);
            ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camAt.add(0, 0, 320));
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> {
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camAt;
                com.beckytidus.girlfriendmod.client.extra.RenderReady.resetView(mc);
                try {
                    mc.levelRenderer.getClass().getMethod("allChanged").invoke(mc.levelRenderer); // (as F3+A)
                } catch (Exception ignored) {
                }
            });
            settle(ctx, 120, 600);
            f = ctx.takeScreenshot(name);
            holes(ctx, f, name);
        }
        String why = emptyPicture(f);
        if (why == null || name.contains("sky") || name.contains("stars") || name.contains("heli_flying") || name.equals("jet_takeoff") || name.equals("jet_flying")
            || name.contains("video_cam") || name.startsWith("dream_together_")) return; // (meant to look like that: the report's own list)
        retakes++;
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} ({}): redrawing everything and taking it again", name, why);
        Vec3 camNow = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active ? com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos : mc.player.position());
        // the picture camera sent far off for a moment and back: the game puts its whole grid of drawn sections round
        // the camera again (after the render distance changed, the first picture could stay completely empty)
        boolean shotCam = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active);
        if (shotCam) {
            ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camNow.add(0, 0, 320));
            ctx.waitTicks(10);
            ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camNow);
        }
        // the world round the camera sent again as the server has it, then drawn again
        if (SP != null) SP.getServer().runOnServer(server -> com.beckytidus.girlfriendmod.city.BuildQueue.resendAround(server.getPlayerList().getPlayers().get(0), camNow.x, camNow.z, 12));
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> {
            int cx = net.minecraft.util.Mth.floor(camNow.x) >> 4, cz = net.minecraft.util.Mth.floor(camNow.z) >> 4;
            com.beckytidus.girlfriendmod.client.extra.RenderReady.redraw(mc, cx - 12, cz - 12, cx + 12, cz + 12);
        });
        // and the whole view rebuilt, as F3+A does: the render distance down one and back (sections could stay empty
        // even after being told to redraw)
        int rdWas = ctx.computeOnClient(mc -> {
            int rd = mc.options.renderDistance().get();
            mc.options.renderDistance().set(Math.max(2, rd - 1));
            return rd;
        });
        ctx.waitTicks(5);
        ctx.runOnClient(mc -> mc.options.renderDistance().set(rdWas));
        retakeRebuilds++;
        settle(ctx, 120, 600);
        f = ctx.takeScreenshot(name);
        String still = emptyPicture(f);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} again: {}", name, still == null ? "fine now" : still);
        // still empty (the game said everything was drawn, and the picture was sky): you brought right up beside the
        // camera, the view rebuilt from scratch, a longer wait, and once more
        if (still != null) {
            // (away out of range first, so your game lets go of every chunk here and loads them all afresh on the way
            // back: only for pictures of places, where you're just the camera; in a scene, moving you would break it)
            if (SP != null && retakeMayMoveYou) SP.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                pl.teleportTo(server.overworld(), camNow.x + 4000, camNow.y, camNow.z, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
            });
            if (retakeMayMoveYou) {
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camNow.add(4000, 0, 0));
                ctx.waitTicks(60);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camNow);
            }
            if (SP != null && retakeMayMoveYou) SP.getServer().runOnServer(server -> {
                var pl = server.getPlayerList().getPlayers().get(0);
                pl.teleportTo(server.overworld(), camNow.x, camNow.y, camNow.z, java.util.Set.of(), pl.getYRot(), pl.getXRot(), true);
            });
            ctx.waitTicks(40);
            ctx.runOnClient(mc -> {
                try {
                    mc.levelRenderer.getClass().getMethod("allChanged").invoke(mc.levelRenderer); // (as F3+A)
                } catch (Exception e) {
                    int rd = mc.options.renderDistance().get();
                    mc.options.renderDistance().set(Math.max(2, rd - 2));
                    mc.options.renderDistance().set(rd);
                }
            });
            settle(ctx, 200, 800);
            f = ctx.takeScreenshot(name);
            still = emptyPicture(f);
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} a third time: {}", name, still == null ? "fine now" : still);
            // (once, after coming back from away, the picture caught the view half rebuilt: a little longer and again)
            for (int more = 0; more < 2 && still != null; more++) {
                ctx.runOnClient(mc -> {
                    try {
                        mc.levelRenderer.getClass().getMethod("allChanged").invoke(mc.levelRenderer);
                    } catch (Exception ignored) {
                    }
                });
                settle(ctx, 100, 600);
                f = ctx.takeScreenshot(name);
                still = emptyPicture(f);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} once more: {}", name, still == null ? "fine now" : still);
            }
            holes(ctx, f, name + "_retaken");
            // still sky with everything said to be drawn (twice the same first view of a district, while the views just
            // after were fine): the camera a few blocks over, into other sections of the world's grid, and again
            Vec3[] nudges = {new Vec3(0, 7, 0), new Vec3(6, 3, 6), new Vec3(-6, 3, -6)};
            for (int k = 0; k < nudges.length && still != null && shotCam; k++) {
                Vec3 nudged = camNow.add(nudges[k]);
                ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = nudged);
                settle(ctx, 40, 400);
                f = ctx.takeScreenshot(name);
                still = emptyPicture(f);
                com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} from a few blocks over ({}): {}", name, nudges[k], still == null ? "fine now" : still);
            }
            if (shotCam) ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = camNow);
        }
    }

    /** Null if the picture has something in it, or what's wrong (the same rule as the report's). */
    /**
     * Holes in a picture from the picture camera: rays through a grid over the picture, cast in the world as the server
     * has it. Where one hits something within 100 blocks, the picture must not show sky there (a building that's there
     * but not drawn: "chunks missing"). Also how many chunks round the camera your game has but hasn't lit yet (it
     * doesn't draw those) and whether its light queue is empty. Logged as GF HOLES; the report flags pictures with holes.
     */
    static String holes(ClientGameTestContext ctx, java.nio.file.Path png, String name) {
        try {
            if (SP == null || png == null || !java.nio.file.Files.exists(png)) return "";
            double[] cam = ctx.computeOnClient(mc -> {
                if (!com.beckytidus.girlfriendmod.client.extra.ShotCamera.active) {
                    // your own eyes (first person only)
                    if (mc.options.getCameraType() != CameraType.FIRST_PERSON || mc.getCameraEntity() != mc.player) return null;
                    var e = mc.player.getEyePosition();
                    return new double[]{e.x, e.y, e.z, mc.player.getYRot(), mc.player.getXRot(), mc.options.fov().get(), (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight())};
                }
                var p = com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos;
                return new double[]{p.x, p.y, p.z, com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw, com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch,
                    mc.options.fov().get(), (double) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight())};
            });
            if (cam == null) return "";
            String light = ctx.computeOnClient(mc -> {
                int cx = net.minecraft.util.Mth.floor(cam[0]) >> 4, cz = net.minecraft.util.Mth.floor(cam[2]) >> 4, have = 0, dark = 0;
                java.lang.reflect.Method ready = null;
                for (var m : net.minecraft.world.level.chunk.LevelChunk.class.getMethods())
                    if (m.getParameterCount() == 0 && m.getReturnType() == boolean.class && m.getName().toLowerCase(java.util.Locale.ROOT).contains("lightready")) ready = m;
                for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                    var ch = mc.level.getChunkSource().getChunk(cx + dx, cz + dz, false);
                    if (ch == null) continue;
                    have++;
                    try {
                        if (ready != null && !(Boolean) ready.invoke(ch)) dark++;
                    } catch (Exception ignored) {
                    }
                }
                boolean q;
                try {
                    q = (Boolean) mc.level.getClass().getMethod("isLightUpdateQueueEmpty").invoke(mc.level);
                } catch (Exception e) {
                    q = true;
                }
                return "chunks=" + have + " unlit=" + dark + (ready == null ? "?" : "") + " lightQueueEmpty=" + q + " viewResets=" + com.beckytidus.girlfriendmod.client.extra.RenderReady.graphResets;
            });
            double yaw = Math.toRadians(cam[3]), pitch = Math.toRadians(cam[4]);
            Vec3 f = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
            Vec3 r = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3 u = r.cross(f);
            double tv = Math.tan(Math.toRadians(cam[5]) / 2), th = tv * cam[6];
            java.util.List<double[]> pts = new java.util.ArrayList<>();
            for (int gy = 0; gy < 7; gy++) for (int gx = 0; gx < 12; gx++) pts.add(new double[]{-0.9 + 1.8 * gx / 11, 0.85 - 1.7 * gy / 6});
            Vec3 from = new Vec3(cam[0], cam[1], cam[2]);
            java.util.List<Boolean> solid = SP.getServer().computeOnServer(server -> {
                var lvl = server.overworld();
                java.util.List<Boolean> out = new java.util.ArrayList<>();
                for (double[] q : pts) {
                    Vec3 d = f.add(r.scale(q[0] * th)).add(u.scale(q[1] * tv)).normalize();
                    var hit = lvl.clip(new net.minecraft.world.level.ClipContext(from, from.add(d.scale(100)), net.minecraft.world.level.ClipContext.Block.VISUAL,
                        net.minecraft.world.level.ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    // (only something solid and whole: a cable, a chain or a glass pane has sky right behind it)
                    boolean whole = false;
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                        var bp = ((net.minecraft.world.phys.BlockHitResult) hit).getBlockPos();
                        var st = lvl.getBlockState(bp);
                        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                        whole = (st.isCollisionShapeFullBlock(lvl, bp) || !st.getFluidState().isEmpty()) && !id.contains("glass") && !id.contains("leaves") && !id.contains("ice");
                    }
                    out.add(whole);
                }
                return out;
            });
            // the same rays in your game's copy of the world: does it have the blocks (and the sections they're in)?
            String client = ctx.computeOnClient(mc -> {
                int hits = 0, emptySec = 0, total = 0;
                for (int k = 0; k < pts.size(); k++) {
                    if (!solid.get(k)) continue;
                    total++;
                    double[] q = pts.get(k);
                    Vec3 d = f.add(r.scale(q[0] * th)).add(u.scale(q[1] * tv)).normalize();
                    var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(from, from.add(d.scale(100)), net.minecraft.world.level.ClipContext.Block.VISUAL,
                        net.minecraft.world.level.ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                        hits++;
                        var bp = ((net.minecraft.world.phys.BlockHitResult) hit).getBlockPos();
                        var ch = mc.level.getChunkSource().getChunk(bp.getX() >> 4, bp.getZ() >> 4, false);
                        if (ch != null) {
                            var sec = ch.getSection(ch.getSectionIndex(bp.getY()));
                            if (sec.hasOnlyAir()) emptySec++;
                        }
                    }
                }
                return "client=" + hits + "/" + total + " emptySections=" + emptySec;
            });
            light = light + " " + client;
            java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(png.toFile());
            if (im == null) return "";
            int expected = 0, missing = 0;
            for (int k = 0; k < pts.size(); k++) {
                if (!solid.get(k)) continue;
                expected++;
                int px = (int) Math.round((pts.get(k)[0] + 1) / 2 * (im.getWidth() - 1)), py = (int) Math.round((1 - pts.get(k)[1]) / 2 * (im.getHeight() - 1));
                int sky = 0, n = 0;
                for (int ox = -2; ox <= 2; ox++) for (int oy = -2; oy <= 2; oy++) {
                    int x = Math.clamp(px + ox, 0, im.getWidth() - 1), y = Math.clamp(py + oy, 0, im.getHeight() - 1);
                    int c = im.getRGB(x, y), rr = (c >> 16) & 255, gg = (c >> 8) & 255, bb = c & 255;
                    if (bb > 200 && bb > rr + 25 && gg > 120 && rr > 90) sky++;
                    n++;
                }
                if (sky > n / 2) missing++;
            }
            String res = "holes=" + missing + "/" + expected + " " + light;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF HOLES {} {}", name, res);
            return res;
        } catch (Exception e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF HOLES {} error {}", name, e.toString());
            return "";
        }
    }

    /** The picture lens's view taken through your own eyes instead: you flown up to the lens, looking the same way. */
    static java.nio.file.Path eyesShot(ClientGameTestContext ctx, String name) {
        double[] cam = ctx.computeOnClient(mc -> {
            var p = com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos;
            return new double[]{p.x, p.y, p.z, com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw, com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch};
        });
        CameraType typeWas = ctx.computeOnClient(mc -> mc.options.getCameraType());
        double[] back = SP.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            return new double[]{pl.getX(), pl.getY(), pl.getZ(), pl.getYRot(), pl.getXRot()};
        });
        boolean[] fly = SP.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            if (pl.getVehicle() != null) return null;
            boolean[] was = hover(pl, true, null);
            pl.teleportTo(server.overworld(), cam[0], cam[1] - pl.getEyeHeight(), cam[2], java.util.Set.of(), (float) cam[3], (float) cam[4], true);
            return was;
        });
        if (fly == null) return ctx.takeScreenshot(name);
        ctx.runOnClient(mc -> {
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.setYRot((float) cam[3]);
            mc.player.setXRot((float) cam[4]);
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        });
        ctx.waitTicks(40);
        settle(ctx, 5, 400);
        java.nio.file.Path f = ctx.takeScreenshot(name);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RETAKE {} (holes from the picture lens): through your eyes", name);
        holes(ctx, f, name + "_eyes");
        SP.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            pl.teleportTo(server.overworld(), back[0], back[1], back[2], java.util.Set.of(), (float) back[3], (float) back[4], true);
            hover(pl, false, fly);
        });
        ctx.runOnClient(mc -> {
            mc.options.setCameraType(typeWas);
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = new Vec3(cam[0], cam[1], cam[2]);
            com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
        });
        ctx.waitTicks(5);
        return f;
    }

    static String emptyPicture(java.nio.file.Path f) {
        try {
            if (f == null || !java.nio.file.Files.exists(f)) return null;
            java.awt.image.BufferedImage im = javax.imageio.ImageIO.read(f.toFile());
            if (im == null) return null;
            int sky = 0, n = 0;
            java.util.Set<Integer> colours = new java.util.HashSet<>();
            for (int y = 0; y < im.getHeight(); y += 6)
                for (int x = 0; x < im.getWidth(); x += 6) {
                    int c = im.getRGB(x, y), r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    if (b > 200 && b > r + 25 && g > 120 && r > 90) sky++;
                    colours.add(((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4));
                    n++;
                }
            if (n == 0) return null;
            if (sky > 0.8 * n) return "mostly sky";
            if (colours.size() < 12) return "almost one colour (" + colours.size() + ")";
            // (the report's detail rule too: how often neighbouring pixels differ clearly, at 480 wide; a picture half
            // drawn, or the camera up against something, has almost none)
            double bright = 0;
            int bn = 0;
            for (int y = 0; y < im.getHeight(); y += 6)
                for (int x = 0; x < im.getWidth(); x += 6) {
                    int c = im.getRGB(x, y);
                    bright += ((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255);
                    bn++;
                }
            bright /= 3.0 * Math.max(1, bn);
            int edges = 0, cells = 480 * 270;
            for (int row = 0; row < 270; row++) {
                int y = Math.min(im.getHeight() - 1, row * im.getHeight() / 270), last = -1;
                for (int col = 0; col < 480; col++) {
                    int c = im.getRGB(Math.min(im.getWidth() - 1, col * im.getWidth() / 480), y);
                    int l = (int) Math.round(0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255));
                    if (last >= 0 && Math.abs(l - last) > 12) edges++;
                    last = l;
                }
            }
            double detail = edges / (double) cells;
            if (detail < 0.005 && bright > 40 && sky < 0.5 * n) return String.format(java.util.Locale.ROOT, "almost no detail (%.4f)", detail);
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Waits for the picture to be ready: at least {@code min} ticks, then until the world around the camera has
     * finished drawing (every chunk section built), up to {@code max} ticks. The game's own "all sections rendered"
     * check is looked up by name, so a rename in a new Minecraft just falls back to the plain wait.
     */
    static void settle(ClientGameTestContext ctx, int min, int max) {
        ctx.waitTicks(min);
        // the test framework's own "wait until the chunks are drawn", if this version has it
        if (SP != null) {
            try {
                for (var m : SP.getClass().getMethods()) {
                    if (m.getParameterCount() != 0 || !m.getName().startsWith("getClient")) continue;
                    Object lvl = m.invoke(SP);
                    if (lvl == null) continue;
                    var w = lvl.getClass().getMethod("waitForChunksRender");
                    w.setAccessible(true);
                    w.invoke(lvl);
                    ctx.waitTicks(10);
                    return;
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                if (!settleWarned) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF settle: framework wait not usable ({})", e.toString());
            }
        }
        if (!settleWarned) {
            settleWarned = true;
            StringBuilder names = new StringBuilder();
            if (SP != null) for (var m : SP.getClass().getMethods()) if (m.getParameterCount() == 0) names.append(m.getName()).append(' ');
            String lr = ctx.computeOnClient(mc -> {
                StringBuilder n = new StringBuilder();
                for (var m : mc.levelRenderer.getClass().getMethods()) if (m.getParameterCount() == 0 && (m.getReturnType() == boolean.class || m.getReturnType() == int.class)) n.append(m.getName()).append(' ');
                return n.toString();
            });
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF settle methods: context=[{}] levelRenderer=[{}]", names, lr);
        }
        long frame0 = com.beckytidus.girlfriendmod.client.extra.ShotCamera.frames;
        for (int t = min; t < max; t += 2) {
            // everything in view found (the list of sections in view has stopped growing) and built, after 40 frames at least
            Boolean done = ctx.computeOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.RenderReady.ready(mc, frame0, 40));
            if (done == null) {
                ctx.waitTicks(Math.max(0, 120 - min));
                return;
            }
            if (done) {
                ctx.waitTicks(10); // (a few frames more for entities and particles)
                return;
            }
            ctx.waitTicks(2);
        }
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF settle gave up after {} ticks: {}", max, ctx.computeOnClient(com.beckytidus.girlfriendmod.client.extra.RenderReady::describe));
    }

    /** Blocks above the ground within 16 of a spot, up to 120 high (tests: server and your game should agree). */
    static int countAround(net.minecraft.world.level.Level lvl, int x, int g, int z) {
        int n = 0;
        var q = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int dx = -16; dx <= 16; dx++) for (int dz = -16; dz <= 16; dz++) for (int y = 1; y <= 120; y++)
            if (!lvl.getBlockState(q.set(x + dx, g + y, z + dz)).isAir()) n++;
        return n;
    }

    /**
     * The whole map as numbers, for drawing an overview of it afterwards (screenshots/map_overview.txt): every place,
     * every highway, the railway, and the lie of the land on a coarse grid (its height and what it's like).
     */
    static void writeOverview(net.minecraft.server.MinecraftServer server) {
        StringBuilder o = new StringBuilder();
        java.util.Map<String, String> labels = new java.util.HashMap<>();
        for (var k : com.beckytidus.girlfriendmod.city.Districts.everything()) labels.put(k.id(), k.label().replaceAll("^[^A-Za-z]+", ""));
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var b : com.beckytidus.girlfriendmod.city.WorldMap.boxes(server)) {
            o.append("box ").append(b.id()).append(' ').append(b.x0()).append(' ').append(b.z0()).append(' ').append(b.x1()).append(' ').append(b.z1()).append(' ')
                .append(labels.getOrDefault(b.id(), b.id()).replace(' ', '_')).append('\n');
            minX = Math.min(minX, b.x0());
            minZ = Math.min(minZ, b.z0());
            maxX = Math.max(maxX, b.x1());
            maxZ = Math.max(maxZ, b.z1());
        }
        var hp = com.beckytidus.girlfriendmod.city.WorldMap.lastPlan;
        if (hp != null) for (var r : hp.roads()) for (var piece : r.pieces())
            o.append("hw ").append((int) piece[0].x()).append(' ').append((int) piece[0].z()).append(' ').append((int) piece[1].x()).append(' ').append((int) piece[1].z()).append('\n');
        var rail = com.beckytidus.girlfriendmod.city.Railway.built(server);
        if (rail != null) for (int l = 0; l < rail.paths().size(); l++) {
            var p = rail.paths().get(l);
            StringBuilder line = new StringBuilder("rail " + l);
            for (int i = 0; i < p.n; i += 30) line.append(' ').append((int) p.x[i]).append(',').append((int) p.z[i]);
            o.append(line).append('\n');
            for (int s = 0; s < p.stopAt.length; s++) o.append("station ").append(l).append(' ').append((int) p.x[p.stopAt[s]]).append(' ').append((int) p.z[p.stopAt[s]]).append('\n');
        }
        var land = com.beckytidus.girlfriendmod.city.WorldMap.lastLand;
        if (land != null) {
            int step = 40, pad = 600;
            int x0 = minX - pad, z0 = minZ - pad, cols = (maxX - minX + 2 * pad) / step, rows = (maxZ - minZ + 2 * pad) / step;
            o.append("grid ").append(x0).append(' ').append(z0).append(' ').append(step).append(' ').append(cols).append(' ').append(rows).append('\n');
            int[][] h = new int[rows][cols], zone = new int[rows][cols];
            for (int tz = 0; tz < rows; tz += 16) for (int tx = 0; tx < cols; tx += 16) {
                land.focus(x0 + tx * step, z0 + tz * step, x0 + (tx + 16) * step, z0 + (tz + 16) * step);
                for (int r = tz; r < Math.min(rows, tz + 16); r++) for (int c = tx; c < Math.min(cols, tx + 16); c++) {
                    int x = x0 + c * step, z = z0 + r * step;
                    h[r][c] = land.height(x, z);
                    zone[r][c] = h[r][c] < 0 ? 4 : land.zone(x, z, h[r][c]);
                }
            }
            for (int r = 0; r < rows; r++) {
                StringBuilder line = new StringBuilder("g");
                for (int c = 0; c < cols; c++) line.append(' ').append(h[r][c]).append(':').append(zone[r][c]);
                o.append(line).append('\n');
            }
        }
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("screenshots"));
            java.nio.file.Files.writeString(java.nio.file.Path.of("screenshots", "map_overview.txt"), o.toString());
        } catch (Exception e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF couldn't write the map overview", e);
        }
    }

    /**
     * The world map: a fresh superflat world with the city, the airport, the beach, every district and every World
     * Tour city, joined by roads; checked, photographed from the air, saved and zipped (girlfriend-world.zip).
     */
    static void exportWorld(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> mc.options.renderDistance().set(16));
        TestSingleplayerContext sp = ctx.worldBuilder().create();
        ctx.waitTicks(40);
        java.nio.file.Path dir = sp.getServer().computeOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var lvl = server.overworld();
            int g = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0);
            pl.teleportTo(lvl, 0.5, g, 0.5, java.util.Set.of(), 0, 0, true);
            pl.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            pl.getInventory().clearContent();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 6000");
            com.beckytidus.girlfriendmod.city.WorldMap.manual = true;
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF world map: {}", com.beckytidus.girlfriendmod.city.WorldMap.start(pl));
            return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
        });
        // one place at a time, with a pause between so the game saves and lets go of the ground it just built
        for (int guard = 0; guard < 2000; guard++) {
            String next = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.WorldMap.nextStep());
            if (next.isEmpty()) break;
            long t0 = System.currentTimeMillis();
            int left = sp.getServer().computeOnServer(com.beckytidus.girlfriendmod.city.WorldMap::stepNow);
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF world map built {} in {}s, {} to go", next, (System.currentTimeMillis() - t0) / 1000, left);
            ctx.waitTicks(next.startsWith("#land ") ? 30 : 60);
        }
        // a payphone at every place (as the travel map puts them up), so the world's ready to fast travel round
        int phones = sp.getServer().computeOnServer(server -> {
            com.beckytidus.girlfriendmod.city.FastTravel.ensure(server.getPlayerList().getPlayers().get(0));
            return com.beckytidus.girlfriendmod.city.FastTravel.phones(server).size();
        });
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF world map payphones: {}", phones);
        // what's there: every place, and the roads
        String summary = sp.getServer().computeOnServer(server -> {
            var boxes = com.beckytidus.girlfriendmod.city.WorldMap.boxes(server);
            StringBuilder missing = new StringBuilder();
            for (var k : com.beckytidus.girlfriendmod.city.Districts.everything()) if (com.beckytidus.girlfriendmod.city.Districts.origin(server, k.id()) == null) missing.append(' ').append(k.id());
            if (com.beckytidus.girlfriendmod.city.AirportBuilder.load(server) == null) missing.append(" airport");
            if (com.beckytidus.girlfriendmod.city.Marina.load(server) == null) missing.append(" beach");
            if (com.beckytidus.girlfriendmod.city.Club.load(server) == null) missing.append(" club");
            if (com.beckytidus.girlfriendmod.city.Garage.load(server) == null) missing.append(" garage");
            // every road really laid: its middle line is road surface at ground level
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            int g = place == null ? 0 : place.ground(), bad = 0, n = 0;
            for (var l : com.beckytidus.girlfriendmod.city.WorldMap.lastLines) {
                int mid = (l.a() + l.b()) / 2;
                int x = l.alongX() ? mid : l.fixed(), z = l.alongX() ? l.fixed() : mid;
                var st = server.overworld().getBlockState(new net.minecraft.core.BlockPos(x, g, z));
                n++;
                String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                if (!java.util.Set.of("black_concrete", "yellow_concrete", "white_concrete", "polished_andesite").contains(name)) bad++;
            }
            // every highway really laid (a lane every 300 blocks, at its height: up on its bridges), and room under every bridge
            var hp = com.beckytidus.girlfriendmod.city.WorldMap.lastPlan;
            int hwBad = 0, hwN = 0, under = 0, spread = 0;
            String firstBad = "";
            if (hp != null) {
                for (double[] q : com.beckytidus.girlfriendmod.city.Highways.samples(hp, 300)) {
                    var pos = new net.minecraft.core.BlockPos((int) Math.floor(q[0]), g + (int) q[1], (int) Math.floor(q[2]));
                    String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(pos).getBlock()).getPath();
                    hwN++;
                    if (!com.beckytidus.girlfriendmod.city.Highways.SURFACE.contains(name)) {
                        hwBad++;
                        if (firstBad.isEmpty()) firstBad = pos.toShortString() + "=" + name;
                    }
                }
                for (var c : hp.crossings()) {
                    int x = (int) Math.floor(c.at().x()), z = (int) Math.floor(c.at().z());
                    for (int y = g + 3; y <= g + com.beckytidus.girlfriendmod.city.Highways.UP - 3; y++)
                        if (!server.overworld().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) under++;
                    String top = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(new net.minecraft.core.BlockPos(x, g + com.beckytidus.girlfriendmod.city.Highways.UP, z)).getBlock()).getPath();
                    if (!com.beckytidus.girlfriendmod.city.Highways.SURFACE.contains(top)) under++;
                }
                // and spread out: the furthest place thousands of blocks from the city
                for (var b : boxes) spread = Math.max(spread, (int) Math.hypot((b.x0() + b.x1()) / 2.0, (b.z0() + b.z1()) / 2.0));
            }
            return "places=" + boxes.size() + " missing=[" + missing.toString().trim() + "] roads=" + n + " roadsNotLaid=" + bad
                + " highways=" + (hp == null ? 0 : hp.roads().size()) + " bridges=" + (hp == null ? 0 : hp.crossings().size()) + " unreached=" + (hp == null ? "[no plan]" : hp.unreached())
                + " hwSamples=" + hwN + " hwNotLaid=" + hwBad + (firstBad.isEmpty() ? "" : " (" + firstBad + ")") + " bridgeBlocked=" + under + " furthest=" + spread
                + " | " + com.beckytidus.girlfriendmod.city.WorldMap.lastResult;
        });
        // the railway: a loop for every ring, every place with a station, track really laid all the way round
        String rail = sp.getServer().computeOnServer(server -> {
            var built = com.beckytidus.girlfriendmod.city.Railway.built(server);
            if (built == null) return "railway=none";
            java.util.Set<String> served = new java.util.HashSet<>();
            int n = 0, laid = 0;
            String firstMiss = "";
            for (int l = 0; l < built.lines().size(); l++) {
                served.addAll(built.lines().get(l).stops());
                var p = built.paths().get(l);
                for (int i = 0; i < p.n; i += 250) {
                    n++;
                    var pos = new net.minecraft.core.BlockPos((int) Math.floor(p.x[i]), (int) p.y[i], (int) Math.floor(p.z[i]));
                    String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(server.overworld().getBlockState(pos).getBlock()).getPath();
                    if (com.beckytidus.girlfriendmod.city.Railway.TRACK.contains(name)) laid++;
                    else if (firstMiss.isEmpty()) firstMiss = pos.toShortString() + "=" + name;
                }
            }
            StringBuilder unserved = new StringBuilder();
            for (var k : com.beckytidus.girlfriendmod.city.Districts.everything())
                if (!served.contains(k.id()) && !java.util.List.of(com.beckytidus.girlfriendmod.city.Districts.COAST).contains(k)) unserved.append(' ').append(k.id()); // (the coast's: by highway, or boat)
            return "railLines=" + built.lines().size() + " trackLaid=" + laid + "/" + n + (firstMiss.isEmpty() ? "" : " (" + firstMiss + ")") + " noStation=[" + unserved.toString().trim() + "] central=" + served.contains("city")
                + " stationsBuilt=" + com.beckytidus.girlfriendmod.city.Railway.stationsBuilt;
        });
        summary = summary + " | " + rail;
        boolean railOk = rail.contains("noStation=[]") && rail.contains("central=true") && !rail.contains("railLines=0") && !rail.contains("railway=none")
            && Integer.parseInt(rail.replaceAll(".*trackLaid=(\\d+)/.*", "$1")) >= 0.97 * Integer.parseInt(rail.replaceAll(".*trackLaid=\\d+/(\\d+).*", "$1"));
        boolean ok = phones >= 30 && summary.contains("missing=[]") && summary.contains("roadsNotLaid=0") && summary.contains("hwNotLaid=0 ") && summary.contains("bridgeBlocked=0 ")
            && summary.contains("unreached=[] ") && !summary.contains("highways=0 ") && !summary.contains("bridges=0 ") && railOk;
        int furthest = Integer.parseInt(summary.replaceAll(".*furthest=(\\d+).*", "$1"));
        // the land between, built into the world everywhere (nothing's drawn while you play): checked against its plan at
        // spots all over the map; the coast all round (the open shore east and south, the islands' land), and a ship of
        // each kind at anchor
        String landSum = sp.getServer().computeOnServer(server -> {
            var land = com.beckytidus.girlfriendmod.city.WorldMap.lastLand;
            if (land == null) return "land=none";
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            int cx = place.x0() + place.span() / 2, cz = place.z0() + place.span() / 2, g = land.g;
            var lvl = server.overworld();
            java.util.Set<String> ground = java.util.Set.of("grass_block", "podzol", "coarse_dirt", "stone", "andesite", "cobblestone", "gravel", "snow_block", "farmland", "dirt_path", "sand",
                "sandstone", "water", "dirt", "clay", "hay_block", "pumpkin", "melon");
            int samples = 0, match = 0, raised = 0, trees = 0;
            String firstOff = "";
            var q = new net.minecraft.core.BlockPos.MutableBlockPos();
            for (int sx = -8000; sx <= 8000; sx += 700)
                for (int sz = -8000; sz <= 8000; sz += 700) {
                    int x = cx + sx + 37, z = cz + sz + 23;
                    if (land.coast(x, z) < 60 || land.distance(x, z) < com.beckytidus.girlfriendmod.city.Countryside.PAD + com.beckytidus.girlfriendmod.city.Countryside.RAMP + 10) continue;
                    int h = land.height(x, z);
                    String top = bid(lvl, x, g + h, z), above = bid(lvl, x, g + h + 1, z);
                    samples++;
                    boolean ok1 = ground.contains(top) && !java.util.Set.of("grass_block", "dirt", "stone", "andesite", "snow_block", "sand", "podzol").contains(above);
                    if (ok1) match++;
                    else if (firstOff.isEmpty()) firstOff = x + "," + (g + h) + "," + z + "=" + top + "/" + above;
                    if (h > 3) raised++;
                    boolean tree = false;
                    for (int dx = -3; dx <= 3 && !tree; dx++) for (int dz = -3; dz <= 3 && !tree; dz++)
                        tree = lvl.getBlockState(q.set(x + dx, g + land.height(x + dx, z + dz) + 2, z + dz)).is(net.minecraft.tags.BlockTags.LOGS);
                    if (tree) trees++;
                }
            COAST_VIEWS.clear();
            StringBuilder coast = new StringBuilder();
            for (int a : new int[]{0, 90}) {
                double r = com.beckytidus.girlfriendmod.city.Coast.radius(Math.toRadians(a));
                int sx = cx + (int) (Math.cos(Math.toRadians(a)) * (r + 90)), sz = cz + (int) (Math.sin(Math.toRadians(a)) * (r + 90));
                int bx = cx + (int) (Math.cos(Math.toRadians(a)) * (r - 15)), bz = cz + (int) (Math.sin(Math.toRadians(a)) * (r - 15));
                coast.append(" sea").append(a).append('=').append(bid(lvl, sx, g, sz)).append(" beach").append(a).append('=').append(bid(lvl, bx, g, bz));
                COAST_VIEWS.add(view(sx + Math.cos(Math.toRadians(a)) * 40 - Math.sin(Math.toRadians(a)) * 60, g + 16, sz + Math.sin(Math.toRadians(a)) * 40 + Math.cos(Math.toRadians(a)) * 60,
                    bx, g + 2, bz));
            }
            for (var b : com.beckytidus.girlfriendmod.city.WorldMap.boxes(server)) {
                var isle = com.beckytidus.girlfriendmod.city.Coast.isle(b.id());
                if (isle == null) continue;
                int icx = cx + (int) isle.x(), icz = cz + (int) isle.z();
                int lz = icz + (int) (isle.r() * 0.6);
                coast.append(' ').append(b.id()).append("Land=").append(land.coast(icx, lz) > 0 && !bid(lvl, icx, g, lz).equals("water") && !bid(lvl, icx, g, lz).equals("air"));
                COAST_VIEWS.add(view(icx + 60, g + 45, icz + isle.r() + 90, icx, g + 2, icz + isle.r() - 60));
            }
            java.util.Set<Integer> kinds = new java.util.TreeSet<>();
            StringBuilder shipBlocks = new StringBuilder();
            for (int a = 0; a < 360 && kinds.size() < 3; a += 2)
                for (int out = 170; out < com.beckytidus.girlfriendmod.city.Countryside.BAND && kinds.size() < 3; out += 60) {
                    double r = com.beckytidus.girlfriendmod.city.Coast.radius(Math.toRadians(a)) + out;
                    var sh = land.ship(cx + (int) (Math.cos(Math.toRadians(a)) * r), cz + (int) (Math.sin(Math.toRadians(a)) * r));
                    if (sh == null || sh.kind() == 0 || !kinds.add(sh.kind())) continue;
                    // how much of its footprint has ship in it (any deck, hull or cabin from just under the water up):
                    // one height alone caught the hull's thin sides of a hollow hull and read like half a ship
                    int cols = 0, solid = 0;
                    for (int x = sh.x(); x < sh.x() + sh.w(); x += 2) for (int z = sh.z(); z < sh.z() + sh.d(); z += 2) {
                        cols++;
                        for (int y = g - 1; y <= g + 14; y++) {
                            String n = bid(lvl, x, y, z);
                            if (!n.equals("air") && !n.equals("water") && !n.equals("cave_air")) {
                                solid++;
                                break;
                            }
                        }
                    }
                    shipBlocks.append(" ship").append(sh.kind()).append('=').append(cols == 0 ? 0 : solid * 100 / cols);
                    double back = sh.kind() == 1 ? 40 : sh.kind() == 2 ? 80 : 130, mx = sh.x() + sh.w() / 2.0, mz = sh.z() + sh.d() / 2.0;
                    COAST_VIEWS.add(sh.alongX() ? view(mx - back * 0.4, g + back * 0.35, sh.z() + sh.d() + back, mx, g + 6, mz)
                        : view(sh.x() + sh.w() + back, g + back * 0.35, mz - back * 0.4, mx, g + 6, mz));
                }
            coast.append(" shipKinds=").append(kinds).append(shipBlocks);
            // the roadside: the first of each (from the road's edge, looking at it)
            boolean[] got = new boolean[com.beckytidus.girlfriendmod.city.Roadside.KINDS.length];
            for (var d : com.beckytidus.girlfriendmod.city.WorldMap.lastDetails) {
                // (the first power pole has no pole before it: no wire end to stand at, NaN. A NaN camera got you kicked
                // off the server and lost the 5-hour world once)
                if (d.kind() == com.beckytidus.girlfriendmod.city.Roadside.TREE || got[d.kind()] || !Double.isFinite(d.ax()) || !Double.isFinite(d.az())) continue;
                got[d.kind()] = true;
                double mx = d.x() + d.w() / 2.0, mz = d.z() + d.d() / 2.0, ex = d.ax() - mx, ez = d.az() - mz, el = Math.max(1, Math.hypot(ex, ez));
                COAST_VIEWS.add(view(d.ax() + ex / el * 12, g + (d.kind() == com.beckytidus.girlfriendmod.city.Roadside.FARM ? 22 : 12), d.az() + ez / el * 12, mx, g + 4, mz));
            }
            writeOverview(server);
            return "land=" + land.features.size() + " features, " + com.beckytidus.girlfriendmod.city.WorldMap.lastCoast.size() + " chunks built; samples=" + samples + " matchPlan=" + match
                + (firstOff.isEmpty() ? "" : " (" + firstOff + ")") + " raised=" + raised + " trees=" + trees + " roadside=[" + com.beckytidus.girlfriendmod.city.Roadside.summary(com.beckytidus.girlfriendmod.city.WorldMap.lastDetails) + "] |" + coast;
        });
        summary = summary + " | " + landSum;
        boolean landOk = landSum.startsWith("land=") && !landSum.equals("land=none") && landSum.contains("sea0=water") && landSum.contains("sea90=water")
            && landSum.matches(".*beach0=(sand|sandstone|gravel|andesite|stone) .*") && landSum.matches(".*beach90=(sand|sandstone|gravel|andesite|stone) .*")
            && landSum.contains("isla_azureLand=true") && landSum.contains("palmcayLand=true") && landSum.contains("shipKinds=[1, 2, 3]");
        if (landOk) {
            int samples = Integer.parseInt(landSum.replaceAll(".*samples=(\\d+).*", "$1")), match = Integer.parseInt(landSum.replaceAll(".*matchPlan=(\\d+).*", "$1"));
            int raised = Integer.parseInt(landSum.replaceAll(".*raised=(\\d+).*", "$1")), trees = Integer.parseInt(landSum.replaceAll(".*trees=(\\d+).*", "$1"));
            // the land built everywhere as planned (all but a few spots), with real hills and trees out in the country
            landOk = samples >= 200 && match >= samples * 0.97 && raised >= samples / 10 && trees >= samples / 20;
            for (int k = 1; k <= 3; k++) landOk &= Integer.parseInt(landSum.replaceAll(".* ship" + k + "=(\\d+).*", "$1")) >= 50; // (percent of its footprint)
            landOk &= !landSum.matches(".*roadside=\\[0 trees.*") && !landSum.contains(" 0 rest stops") && !landSum.contains(" 0 billboards") && !landSum.contains(" 0 farms");
        }
        ok &= landOk;
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK world_export {} payphones={} {}", summary, phones, ok && furthest > 5000 ? "PASS" : "FAIL");
        // pictures from the air: over the city, the districts, the World Tour
        java.util.List<double[]> views = sp.getServer().computeOnServer(server -> {
            java.util.List<double[]> v = new java.util.ArrayList<>();
            for (var b : com.beckytidus.girlfriendmod.city.WorldMap.boxes(server)) {
                if (!java.util.Set.of("city", "sports", "paris", "tokyo", "vegas", "egypt", "neon", "brookfield", "riverton", "estates", "pinehollow", "plains", "sandypoint",
                    "sunsetshores", "harbor", "isla_azure", "palmcay", "outlets", "raceway", "dustwater", "altenburg", "oakridge", "losangeles").contains(b.id())) continue;
                v.add(new double[]{(b.x0() + b.x1()) / 2.0, (b.z0() + b.z1()) / 2.0});
            }
            return v;
        });
        sp.getServer().runOnServer(server -> {
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            if (place == null) return;
            int cx = place.x0() + place.span() / 2, cz = place.z0() + place.span() / 2;
            for (int a : new int[]{30, 150, 260}) {
                double r = (com.beckytidus.girlfriendmod.city.Highways.R_DISTRICTS + com.beckytidus.girlfriendmod.city.Highways.R_TOWNS) / 2.0;
                views.add(new double[]{cx + Math.cos(Math.toRadians(a)) * r, cz + Math.sin(Math.toRadians(a)) * r - 120});
            }
        });
        int gy = sp.getServer().computeOnServer(server -> com.beckytidus.girlfriendmod.city.CityLife.place(server) == null ? 0 : com.beckytidus.girlfriendmod.city.CityLife.place(server).ground());
        // (through your own eyes, flying high above each place as a spectator)
        sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        for (double[] v : views) {
            if (!finite(v)) continue;
            sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), v[0], gy + 170, v[1] + 190, java.util.Set.of(), 180, 42, true));
            ctx.runOnClient(mc -> {
                com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setYRot(180);
                mc.player.setXRot(42);
                if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            });
            ctx.waitTicks(20);
            settle(ctx, 40, 400);
            ctx.takeScreenshot(String.format(java.util.Locale.ROOT, "map_%.0f_%.0f", v[0], v[1]));
        }
        // the highways: each bridge from the side, a skyway on its pillars, and the view down a highway past its first sign
        java.util.List<float[]> hwViews = sp.getServer().computeOnServer(server -> {
            java.util.List<float[]> v = new java.util.ArrayList<>();
            var hp = com.beckytidus.girlfriendmod.city.WorldMap.lastPlan;
            if (hp == null) return v;
            for (var c : hp.crossings()) {
                if (v.size() >= 3) break;
                var up = hp.roads().get(c.upper());
                // from beside the bridge, 70 out and 25 up, looking at it
                double sx = c.at().x() - up.dz() * 70 + up.dx() * 30, sz = c.at().z() + up.dx() * 70 + up.dz() * 30;
                v.add(view(sx, gy + 25, sz, c.at().x(), gy + 6, c.at().z()));
            }
            for (var r : hp.roads()) {
                if (r.bumps().isEmpty() || r.bumps().get(0)[1] < 300) continue;
                var mid = r.at(r.length() / 2 + 200);
                v.add(view(mid.x() - r.dz() * 60, gy + 18, mid.z() + r.dx() * 60, mid.x() + r.dx() * 60, gy + 8, mid.z() + r.dz() * 60));
                break;
            }
            var r0 = hp.roads().get(hp.roads().size() - 1);
            var a = r0.at(20);
            var b = r0.at(140);
            v.add(view(a.x() + r0.dz() * 3, gy + 6, a.z() - r0.dx() * 3, b.x(), gy + 4, b.z()));
            return v;
        });
        for (float[] v : hwViews) {
            if (!finite(v)) continue;
            sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), v[0], v[1], v[2], java.util.Set.of(), v[3], v[4], true));
            ctx.runOnClient(mc -> {
                mc.player.setYRot(v[3]);
                mc.player.setXRot(v[4]);
            });
            ctx.waitTicks(20);
            settle(ctx, 40, 400);
            ctx.takeScreenshot(String.format(java.util.Locale.ROOT, "map_highway_%.0f_%.0f", v[0], v[2]));
        }
        // the railway: a station from the air, the track running off across the land, the viaduct climbing over a city
        java.util.List<float[]> railViews = sp.getServer().computeOnServer(server -> {
            java.util.List<float[]> v = new java.util.ArrayList<>();
            var built = com.beckytidus.girlfriendmod.city.Railway.built(server);
            if (built == null) return v;
            for (int l = 0; l < built.lines().size(); l++) {
                var p = built.paths().get(l);
                int st = p.stopAt[0];
                double[] a = p.at(st), b = p.at(st + 40);
                double dx = b[0] - a[0], dz = b[2] - a[2], len = Math.hypot(dx, dz);
                v.add(view(a[0] - dz / len * 45 - dx / len * 30, a[1] + 28, a[2] + dx / len * 45 - dz / len * 30, a[0], a[1], a[2]));
                if (l == 0) {
                    double[] m = p.at(st + 700), m2 = p.at(st + 760);
                    double ex = m2[0] - m[0], ez = m2[2] - m[2], el = Math.hypot(ex, ez);
                    v.add(view(m[0] - ez / el * 30, m[1] + 10, m[2] + ex / el * 30, m2[0], m2[1], m2[2]));
                }
            }
            return v;
        });
        for (float[] v : railViews) {
            if (!finite(v)) continue;
            sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), v[0], v[1], v[2], java.util.Set.of(), v[3], v[4], true));
            ctx.runOnClient(mc -> {
                mc.player.setYRot(v[3]);
                mc.player.setXRot(v[4]);
            });
            ctx.waitTicks(20);
            settle(ctx, 40, 400);
            ctx.takeScreenshot(String.format(java.util.Locale.ROOT, "map_railway_%.0f_%.0f", v[0], v[2]));
        }
        // the coast: the open shore, the islands from the sea, and the ships
        for (float[] v : COAST_VIEWS) {
            if (!finite(v)) continue;
            sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), v[0], v[1], v[2], java.util.Set.of(), v[3], v[4], true));
            ctx.runOnClient(mc -> {
                mc.player.setYRot(v[3]);
                mc.player.setXRot(v[4]);
            });
            ctx.waitTicks(20);
            settle(ctx, 40, 400);
            ctx.takeScreenshot(String.format(java.util.Locale.ROOT, "map_coast_%.0f_%.0f", v[0], v[2]));
        }
        sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        ctx.runOnClient(mc -> com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false);
        // you start in front of the city, in creative
        sp.getServer().runOnServer(server -> {
            var place = com.beckytidus.girlfriendmod.city.CityLife.place(server);
            var pl = server.getPlayerList().getPlayers().get(0);
            if (place != null) {
                pl.teleportTo(server.overworld(), place.x0() + place.span() / 2.0, place.ground() + 1, place.z0() - 6, java.util.Set.of(), 180, 0, true);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "setworldspawn " + (place.x0() + place.span() / 2) + " " + (place.ground() + 1) + " " + (place.z0() - 6));
            }
        });
        ctx.waitTicks(40);
        sp.close();
        // zipped up for download
        java.nio.file.Path zip = java.nio.file.Path.of("girlfriend-world.zip").toAbsolutePath();
        try (var out = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(zip)); var files = java.nio.file.Files.walk(dir)) {
            String top = "Girlfriend World/";
            for (var f : (Iterable<java.nio.file.Path>) files::iterator) {
                if (java.nio.file.Files.isDirectory(f) || f.getFileName().toString().equals("session.lock")) continue;
                out.putNextEntry(new java.util.zip.ZipEntry(top + dir.relativize(f).toString().replace('\\', '/')));
                java.nio.file.Files.copy(f, out);
                out.closeEntry();
            }
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF world map saved: {} ({} MB) from {}", zip, java.nio.file.Files.size(zip) / (1024 * 1024), dir);
        } catch (java.io.IOException e) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK world_zip {} FAIL", e.toString());
        }
    }

    /** The world map's pictures of the coast (worked out where the land's drawn, taken with the rest from the air). */
    static final java.util.List<float[]> COAST_VIEWS = new java.util.ArrayList<>();

    /** A camera at (x, y, z) looking at (tx, ty, tz): {x, y, z, yaw, pitch}. */
    /** No NaN or infinity in a camera (a teleport with one gets you kicked off the server, and the run is lost). */
    static boolean finite(float[] v) {
        for (float f : v) if (!Float.isFinite(f)) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK camera_finite {} FAIL", java.util.Arrays.toString(v));
            return false;
        }
        return true;
    }

    static boolean finite(double[] v) {
        for (double f : v) if (!Double.isFinite(f)) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF CHECK camera_finite {} FAIL", java.util.Arrays.toString(v));
            return false;
        }
        return true;
    }

    static float[] view(double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        return new float[]{(float) x, (float) y, (float) z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    /** A World Tour mark: a block of its kind within its reach of where it should be (on either side). */
    static boolean hasMark(net.minecraft.world.level.Level lvl, net.minecraft.core.BlockPos o, com.beckytidus.girlfriendmod.city.WorldTour.Mark mk) {
        var want = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(mk.block()));
        var q = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int dx = -mk.r(); dx <= mk.r(); dx++) for (int dy = -mk.r(); dy <= mk.r(); dy++) for (int dz = -mk.r(); dz <= mk.r(); dz++)
            if (lvl.getBlockState(q.set(o.getX() + mk.x() + dx, o.getY() + mk.y() + dy, o.getZ() + mk.z() + dz)).is(want)) return true;
        return false;
    }

    /** A shot() view from a camera spot looking at a target spot (local to the district), you standing under the camera. */
    /** Gaps in the fitness club's walls and roof (anything that isn't wall, window, glass front or the door). */
    static int hallHoles(net.minecraft.server.level.ServerLevel lvl, int x0, int g, int z0) {
        var F = com.beckytidus.girlfriendmod.city.FitnessClub.class;
        int hx0 = com.beckytidus.girlfriendmod.city.FitnessClub.HX0, hx1 = com.beckytidus.girlfriendmod.city.FitnessClub.HX1;
        int hz0 = com.beckytidus.girlfriendmod.city.FitnessClub.HZ0, hz1 = com.beckytidus.girlfriendmod.city.FitnessClub.HZ1, h = com.beckytidus.girlfriendmod.city.FitnessClub.H;
        int holes = 0;
        for (int y = g + 1; y <= g + h; y++)
            for (int x = x0 + hx0; x <= x0 + hx1; x++)
                for (int z = z0 + hz0; z <= z0 + hz1; z++) {
                    boolean wall = x == x0 + hx0 || x == x0 + hx1 || z == z0 + hz0 || z == z0 + hz1, roof = y == g + h;
                    if (!wall && !roof) continue;
                    boolean door = z == z0 + hz1 && x - x0 >= 57 && x - x0 <= 63 && y <= g + 3;
                    if (door) continue;
                    if (lvl.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) holes++;
                }
        return holes;
    }

    /** The smoothie bar's menu: every letter of its name has the lime panel right behind it (none hanging in the air). */
    static boolean menuFits(net.minecraft.server.level.ServerLevel lvl, int x0, int g, int z0) {
        int za = z0 + 58, letters = 0;
        for (int x = x0 + 72; x <= x0 + 114; x++) for (int y = g + 3; y <= g + 8; y++)
            if (bid(lvl, x, y, za - 3).equals("white_concrete")) {
                letters++;
                if (!bid(lvl, x, y, za - 4).equals("lime_concrete")) return false;
            }
        return letters > 20;
    }

    static double[] look(double cx, double cy, double cz, double tx, double ty, double tz) {
        double dx = tx - cx, dy = ty - cy, dz = tz - cz;
        return new double[]{cx, cy, cz, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), cx, cz};
    }

    /** The middle of every block of a kind in a box (local to {@code o}), or null if there's none. */
    static Vec3 findLocal(net.minecraft.server.level.ServerLevel lvl, net.minecraft.core.BlockPos o, int x0, int z0, int x1, int z1, int y0, int y1, net.minecraft.world.level.block.Block b) {
        double sx = 0, sy = 0, sz = 0;
        int n = 0;
        var q = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++)
            if (lvl.getBlockState(q.set(o.getX() + x, o.getY() + y, o.getZ() + z)).is(b)) {
                sx += x;
                sy += y;
                sz += z;
                n++;
            }
        return n == 0 ? null : new Vec3(sx / n + 0.5, sy / n, sz / n + 0.5);
    }

    /** Debugging what's drawn: the renderer's own numbers, then everything rebuilt from what your game has, and the picture again. */
    static void rebuiltShot(ClientGameTestContext ctx, String name) {
        // first: you looking the same way as the camera (does the game only draw what's in front of you?)
        float[] was = ctx.computeOnClient(mc -> new float[]{mc.player.getYRot(), mc.player.getXRot()});
        ctx.runOnClient(mc -> {
            mc.player.setYRot(com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw);
            mc.player.setXRot(com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch);
        });
        settle(ctx, 10, 200);
        ctx.takeScreenshot(name + "_youlook");
        ctx.runOnClient(mc -> {
            mc.player.setYRot(was[0]);
            mc.player.setXRot(was[1]);
        });
        settle(ctx, 10, 200);
        com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("GF RENDER {} resent chunks so far: {}; renderer methods: {}", name, com.beckytidus.girlfriendmod.city.BuildQueue.resent,
            ctx.computeOnClient(mc -> {
                StringBuilder b = new StringBuilder();
                for (var m : mc.levelRenderer.getClass().getMethods()) {
                    var ps = m.getParameterTypes();
                    boolean ints = ps.length > 0;
                    for (var t : ps) ints &= t == int.class || t == long.class || t == boolean.class || t == net.minecraft.core.BlockPos.class || t == net.minecraft.world.level.ChunkPos.class;
                    if (ints) b.append(m.getName()).append(java.util.Arrays.toString(ps)).append(' ');
                }
                return b.toString();
            }));
        // everything reloaded (as F3+T does): if the picture changes, what was drawn had gone stale
        ctx.runOnClient(mc -> mc.reloadResourcePacks());
        ctx.waitTicks(100);
        settle(ctx, 20, 300);
        ctx.takeScreenshot(name + "_reloaded");
    }

    static String renderStats(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        for (var m : mc.levelRenderer.getClass().getMethods()) {
            if (m.getParameterCount() != 0 || m.getReturnType() != String.class) continue;
            try {
                sb.append(m.getName()).append("=[").append(m.invoke(mc.levelRenderer)).append("] ");
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return sb.toString();
    }

    /** What the middle of the picture shows: "aim=block@distance", or "aim=miss" if the camera looks at nothing (sky). */
    static String aimHit(Minecraft mc) {
        var c = com.beckytidus.girlfriendmod.client.extra.ShotCamera.active ? com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos : mc.player.getEyePosition();
        float yaw = com.beckytidus.girlfriendmod.client.extra.ShotCamera.active ? com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw : mc.player.getYRot();
        float pitch = com.beckytidus.girlfriendmod.client.extra.ShotCamera.active ? com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch : mc.player.getXRot();
        Vec3 dir = lookVec(yaw, pitch);
        for (double d = 0.5; d < 260; d += 0.5) {
            var bp = net.minecraft.core.BlockPos.containing(c.add(dir.scale(d)));
            var st = mc.level.getBlockState(bp);
            if (!st.isAir()) return String.format(java.util.Locale.ROOT, "aim=%s@%.0f", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath(), d);
        }
        return "aim=miss";
    }

    /** How much of the world is drawn: the renderer's own section count, or "?" if the name has changed. */
    static String renderStatus(Minecraft mc) {
        try {
            Object all = mc.levelRenderer.getClass().getMethod("hasRenderedAllSections").invoke(mc.levelRenderer);
            int r = mc.options.renderDistance().get();
            return "allDrawn=" + all + " chunks=" + mc.level.getChunkSource().getLoadedChunksCount() + "/" + (2 * r + 1) * (2 * r + 1) + " inView=" + com.beckytidus.girlfriendmod.client.extra.RenderReady.visibleSections(mc);
        } catch (ReflectiveOperationException e) {
            return "allDrawn=?";
        }
    }

    /**
     * Gets ready to click in the world like a player: her out of your line of sight (she likes to stand right in
     * front of you), the mouse captured by the game (a click on an uncaptured window only captures it), and returns
     * what the crosshair is on.
     */
    static String readyToClick(ClientGameTestContext ctx, TestSingleplayerContext sp) {
        sp.getServer().runOnServer(server -> {
            var pl = server.getPlayerList().getPlayers().get(0);
            var look = pl.getLookAngle();
            for (var g : pl.level().getEntitiesOfClass(GirlFriendEntity.class, pl.getBoundingBox().inflate(8)))
                g.teleportTo(pl.getX() - look.x * 2.5, pl.getY(), pl.getZ() - look.z * 2.5);
        });
        ctx.runOnClient(mc -> {
            if (mc.gui.screen() != null) mc.gui.setScreen(null);
            mc.mouseHandler.grabMouse();
            // (the test window never has focus, so the game won't capture the mouse by itself: mark it captured,
            // as it is for a player, so a click in the world uses the item instead of just capturing the mouse)
            if (!mc.mouseHandler.isMouseGrabbed()) {
                try {
                    var f = mc.mouseHandler.getClass().getDeclaredField("mouseGrabbed");
                    f.setAccessible(true);
                    f.setBoolean(mc.mouseHandler, true);
                } catch (ReflectiveOperationException e) {
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.warn("GF real_input could not capture the mouse: {}", e.toString());
                }
            }
        });
        ctx.waitTicks(3);
        return ctx.computeOnClient(mc -> {
            var h = mc.hitResult;
            if (h == null) return "nothing";
            if (h instanceof net.minecraft.world.phys.BlockHitResult b && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)
                return "block:" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(b.getBlockPos()).getBlock()).getPath();
            if (h instanceof net.minecraft.world.phys.EntityHitResult e) return "entity:" + e.getEntity().getType().toShortString();
            return h.getType().toString().toLowerCase();
        });
    }

    /**
     * A right-click in the world: the game's "use" key held for one tick, the way the mouse button sets it (the
     * test window has no focus, so the raw mouse event never reaches the game's key handling).
     */
    static void useKey(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> mc.options.keyUse.setDown(true));
        ctx.waitTicks(1);
        ctx.runOnClient(mc -> mc.options.keyUse.setDown(false));
    }

    /** Turns your view (on your side, like moving the mouse) to look straight at a point. */
    static void aim(ClientGameTestContext ctx, double x, double y, double z) {
        ctx.runOnClient(mc -> {
            var eye = mc.player.getEyePosition();
            double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
        });
        ctx.waitTicks(2);
    }

    /**
     * Aims a throw (a snowball's speed and drop) so it passes through a point: tries every angle and keeps the one
     * whose flight comes closest, the way you'd learn to lob it.
     */
    static void aimThrow(ClientGameTestContext ctx, double x, double y, double z) {
        ctx.runOnClient(mc -> {
            var eye = mc.player.getEyePosition();
            double dx = x - eye.x, dz = z - eye.z, flat = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            double bestPitch = 0, bestErr = Double.MAX_VALUE;
            for (double p = -30; p <= 30; p += 0.1) {
                double r = Math.toRadians(p), vx = Math.cos(r) * 1.5, vy = -Math.sin(r) * 1.5, px = 0, py = eye.y;
                for (int t = 0; t < 80 && px < flat; t++) {
                    px += vx;
                    py += vy;
                    vx *= 0.99;
                    vy = vy * 0.99 - 0.03;
                }
                double err = Math.abs(py - y);
                if (px >= flat && err < bestErr) {
                    bestErr = err;
                    bestPitch = p;
                }
            }
            mc.player.setYRot(yaw);
            mc.player.setXRot((float) bestPitch);
        });
        ctx.waitTicks(2);
    }

    /** Where a button is on the window (in window pixels), found by the text on it: for clicking it with the mouse. */
    static double[] buttonCentre(Minecraft mc, String textContains) {
        if (mc.gui.screen() == null) return null;
        double sc = mc.getWindow().getGuiScale();
        for (var w : mc.gui.screen().children())
            if (w instanceof net.minecraft.client.gui.components.AbstractWidget b && b.visible && b.active && b.getMessage().getString().contains(textContains))
                return new double[]{(b.getX() + b.getWidth() / 2.0) * sc, (b.getY() + b.getHeight() / 2.0) * sc};
        return null;
    }

    /** The picture camera at {@code cam}, looking at {@code at}. */
    private static void aimShot(Minecraft mc, Vec3 cam, Vec3 at) {
        Vec3 d = at.subtract(cam);
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pos = cam;
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = true;
    }

    private static void restore(Minecraft mc) {
        com.beckytidus.girlfriendmod.client.extra.ShotCamera.active = false;
        if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
    }
}
