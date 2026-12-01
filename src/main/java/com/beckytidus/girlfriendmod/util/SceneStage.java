package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * A clean little stage for looking at scenes: a grass platform in the sky at noon, her own look, and each scene
 * started on freshly placed furniture. Used by the screenshot test (a real game client in CI).
 */
public final class SceneStage {
    public static final int Y = 140;
    private static final int R = 12;
    private static GirlFriendEntity gf;

    /** The scene girlfriend (tests). */
    public static GirlFriendEntity girl() {
        // she may have been carried through a portal (a new entity with the same id): find her again
        if (gf != null && gf.isRemoved() && gf.level() instanceof ServerLevel old) {
            for (ServerLevel l : old.getServer().getAllLevels()) {
                if (l.getEntity(gf.getUUID()) instanceof GirlFriendEntity again) {
                    gf = again;
                    break;
                }
            }
        }
        return gf;
    }

    private SceneStage() {
    }

    public static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    /** Builds the stage, moves you there and brings her in. Returns the ids of every scene to look at. */
    public static List<String> prepare(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer p = player(server);
        // the stage stays loaded while tests take you far away (to the districts and back), so she's still here after
        for (int cx = -1; cx <= 0; cx++) for (int cz = -1; cz <= 0; cz++) level.setChunkForced(cx, cz, true);
        clear(level, false);
        cmd(server, "time set 6000");
        cmd(server, "weather clear");
        tp(server, p, 0.5, Y + 1, 4.5, 180, 10);
        gf = new GirlFriendEntity(EntityRegistry.GIRLFRIEND, level);
        gf.snapTo(1.5, Y + 1, 4.5, 180, 0);
        gf.setOwner(p);
        gf.setPlayerCustomName("Sally");
        gf.setTextureVariant(GirlfriendSkins.BASE);
        level.addFreshEntity(gf);
        gf.setRelationshipLevel(100);
        gf.setMoodLevel(100);
        List<String> ids = new ArrayList<>(GirlfriendContent.interactions().keySet());
        for (InteractionDef d : GirlfriendContent.interactions().values()) if (d.anchor != null && d.anchor.minLength > 1) ids.add(d.id + "_2x3");
        ids.addAll(List.of("bed_kneel_held", "morning_spoon_held", "morning_tummy_held"));
        ids.add("photo_frame");
        ids.add("photo_wall");
        ids.add("talk_test");
        ids.addAll(List.of("eyes_front", "eyes_left", "eyes_right", "eyes_up", "eyes_glasses_blink", "eyes_figure_default", "eyes_figure_max", "eyes_figure_tee", "eyes_figure_off"));
        ids.add("check_bunny_sit");
        ids.addAll(List.of("close_hand", "close_princess", "close_piggy", "surprise_date", "love_spots", "check_video_cam", "trip_camp_beach", "trip_camp_snow"));
        ids.addAll(List.of("pool_break", "photoshoot", "check_cooking", "beach_house", "beach_house_inside"));
        ids.addAll(List.of("her_corner", "check_matching", "dream_together"));
        ids.addAll(List.of("love_tree", "fireworks", "check_big_days", "jealous_melt", "check_new_stuff"));
        ids.addAll(List.of("toy_sweet", "toy_hifi", "toy_casino", "toy_car", "toy_car_drivein", "toy_car_hood", "toy_more", "toy_vehicles", "toy_romance", "toy_winter", "toy_rooms_living_room", "toy_rooms_bedroom", "toy_rooms_kitchen", "toy_rooms_garage", "toy_dreamhouse", "toy_subs", "toy_bigscreen"));
        ids.addAll(List.of("holiday_christmas", "holiday_valentine", "holiday_birthday", "night_routine"));
        for (String h : new String[]{"twintails", "ponytail", "bob", "straight", "original=EC96B6", "twintails=E2C48C", "layered=342C30", "waves=1A1618", "long_layers=B01830"}) ids.add("look_hair_" + h);
        for (String r : com.beckytidus.girlfriendmod.interaction.Roleplay.ROLES.keySet()) ids.add("look_costume_" + r);
        for (String w : new String[]{"athletic_tank", "knit_scarf", "lace_camisole", "snow_bunny_outfit", "crystal_tiara", "reading_glasses", "thin_fishnet_tights", "thigh_high_fishnets", "sequin_slit_set", "gold_sequin_dress", "lace_crop_jeans", "gothic_print_tank", "black_sports_set", "crop_tank_white_shorts",
            "lace_balconette_set", "silk_chemise", "corset_garter_set", "ruffle_bandeau_bikini", "ring_halter_bikini", "cutout_swimsuit", "goth_velvet_gown", "goth_corset_skirt", "vampire_lace_dress",
            "satin_pajama_set", "lace_babydoll", "silk_kimono_robe", "cozy_knit_lounge_set", "midnight_slip_dress", "sequin_mini_dress", "cutout_bodycon_dress", "lace_bodysuit",
            "scrunch_dolphin_set", "scrunch_biker_set", "retro_booty_shorts", "seamless_leggings_set", "zip_jacket_gym_set",
            "oversized_hoodie_set", "puffer_leggings_set", "denim_jacket_skirt", "off_shoulder_knit_dress",
            "twirl_skirt", "twirl_skirt_short", "twirl_skirt_mini", "short_shorts", "tshirt", "pants", "swimsuit"}) ids.add("look_wear_" + w);
        ids.addAll(List.of("look_figure_max", "look_figure_mid", "look_figure_tee_max", "look_figure_tee_mid", "look_figure_default", "look_figure_off"));
        ids.addAll(List.of("meal_breakfast", "meal_lunch", "meal_dinner", "meal_breakfast_2x3", "zone_highlight", "plates_wash"));
        java.util.Collections.sort(ids);
        return ids;
    }

    private static boolean lookApplied;
    private static boolean eyesFrozen;

    private static void clear(ServerLevel level, boolean water) {
        for (BlockPos q : BlockPos.betweenClosed(-R, Y - 3, -R, R, Y + 8, R)) {
            int y = q.getY();
            boolean pool = water && Math.abs(q.getX()) <= 4 && Math.abs(q.getZ()) <= 4 && (y == Y || y == Y - 1);
            level.setBlock(q, pool ? Blocks.WATER.defaultBlockState()
                : y == Y ? Blocks.GRASS_BLOCK.defaultBlockState()
                : y < Y ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        // (the beach house picture's glass spot up in the air)
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlock(new BlockPos(dx, Y + 15, 30 + dz), Blocks.AIR.defaultBlockState(), 2);
    }

    /** Starts one scene on fresh furniture. Returns what happened (null if it started). */
    public static String start(MinecraftServer server, String id) {
        girl();
        ServerLevel level = server.overworld();
        ServerPlayer p = player(server);
        // (a fight that happened on its own between scenes, a jealous moment no one comforted, would leave her
        // pouting and saying no to every scene after it)
        gf.life().settle();
        if (lookApplied && !id.startsWith("look_")) {
            lookApplied = false;
            gf.setHairDirect("");
            gf.wearTemporarily("", 0);
        }
        if (eyesFrozen && !id.startsWith("eyes_")) {
            eyesFrozen = false;
            gf.setNoAi(false);
        }
        if (id.startsWith("eyes_")) {
            // her face up close: she stands still facing south, you stand in front or off to one side
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            gf.setHairDirect("");
            gf.wearTemporarily(id.equals("eyes_glasses_blink") ? "reading_glasses:3B4252:3B4252:solid" : "", id.equals("eyes_glasses_blink") ? 2400 : 0);
            if (id.startsWith("eyes_figure_")) {
                // her curvy figure, standing still: default, all the way up, off, and in a tee and skirt
                float f = id.endsWith("max") ? 2.5f : id.endsWith("off") ? 0f : 1f;
                gf.setBustSize(f);
                gf.setRearSize(f);
                gf.setHipsSize(f);
                gf.setWaistSize(f);
                gf.setThighSize(f);
                if (id.endsWith("tee")) gf.wearTemporarily("tshirt:F4A6C8:FFFFFF:solid;skirt:1E1E22:FFFFFF:solid", 2400);
                check = () -> {
                    gf.setBustSize(1f);
                    gf.setRearSize(1f);
                    gf.setHipsSize(1f);
                    gf.setWaistSize(1f);
                    gf.setThighSize(1f);
                };
            }
            gf.teleportTo(0.5, Y + 1, 0.5);
            gf.snapTo(0.5, Y + 1, 0.5, 0, 0);
            gf.setYHeadRot(0);
            gf.setYBodyRot(0);
            gf.setNoAi(true);
            eyesFrozen = true;
            double side = id.equals("eyes_left") ? 1.4 : id.equals("eyes_right") ? -1.4 : id.startsWith("eyes_figure_") ? 3.5 : 0;
            double px = 0.5 + side, pz = 2.3;
            float yaw = (float) (Math.atan2(0.5 - pz, 0.5 - px) * 180 / Math.PI) - 90f;
            if (id.equals("eyes_up")) {
                // you're up on a block: she looks up into your eyes
                level.setBlock(BlockPos.containing(px, Y + 1, pz), Blocks.STONE.defaultBlockState(), 3);
                tp(server, p, px, Y + 2, pz, yaw, 40);
            } else tp(server, p, px, Y + 1, pz, yaw, 12);
            // and act out a typed line, so the log shows it doesn't crash
            gf.setExpression(GirlFriendEntity.FACE_NONE, 0);
            if (id.equals("eyes_glasses_blink")) gf.setExpression(GirlFriendEntity.FACE_SLEEPY, 2400);
            else gf.sayUrgent("*giggles* Hi~ *hides her face*");
            return null;
        }
        if (id.startsWith("close_")) {
            // walking hand in hand / carrying her / piggyback
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            tp(server, p, 0.5, Y + 1, 0.5, 0, 10);
            gf.teleportTo(1.2, Y + 1, 0.5);
            int mode = id.equals("close_hand") ? com.beckytidus.girlfriendmod.interaction.Closeness.HAND
                : id.equals("close_princess") ? com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS : com.beckytidus.girlfriendmod.interaction.Closeness.PIGGYBACK;
            String cid = id;
            server.execute(() -> {
                String why = com.beckytidus.girlfriendmod.interaction.Closeness.start(gf, p, mode);
                GirlfriendMod.LOGGER.info("GF CHECK {} -> {} (riding={})", cid, why == null ? "started" : why, gf.isPassenger());
            });
            check = () -> {
                // holding hands: beside you (within 1.5); carried or on your back: right with you (within 1)
                double d = gf.position().subtract(p.position()).horizontalDistance();
                boolean ok = gf.getCloseness() == mode && d <= (mode == com.beckytidus.girlfriendmod.interaction.Closeness.HAND ? 1.5 : 1.0);
                GirlfriendMod.LOGGER.info("GF CHECK {} closeness={} riding={} dist={} {}", cid, gf.getCloseness(), gf.isPassenger(), String.format(java.util.Locale.ROOT, "%.2f", d), ok ? "PASS" : "FAIL");
                com.beckytidus.girlfriendmod.interaction.Closeness.stop(gf, p, false);
            };
            return null;
        }
        if (id.startsWith("trip_camp_")) {
            // arriving on a trip (outfit, souvenir) and the tent, campfire and camping scene
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            tp(server, p, 0.5, Y + 1, 0.5, 0, 10);
            gf.teleportTo(1.5, Y + 1, 0.5);
            gf.life().trips().testArriveAndCamp(level, p, id.endsWith("snow") ? com.beckytidus.girlfriendmod.interaction.Trips.Kind.SNOW : com.beckytidus.girlfriendmod.interaction.Trips.Kind.BEACH);
            check = () -> gf.life().trips().goHome(p);
            return null;
        }
        if (id.equals("check_video_cam")) {
            // the video call camera: a little room with a couch; the frame is saved as video_cam.png next to the pictures
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-4, Y + 1, -4, 4, Y + 4, 4)) {
                boolean wall = Math.abs(q.getX()) == 4 || Math.abs(q.getZ()) == 4;
                if (wall) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
            level.setBlock(new BlockPos(0, Y + 3, -3), Blocks.GLOWSTONE.defaultBlockState(), 2);
            level.setBlock(new BlockPos(2, Y + 1, -3), Blocks.BOOKSHELF.defaultBlockState(), 2);
            net.minecraft.world.level.block.Block couch = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "couch"));
            level.setBlockAndUpdate(new BlockPos(0, Y + 1, -2), couch.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
            level.setBlockAndUpdate(new BlockPos(-1, Y + 1, -2), couch.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
            gf.teleportTo(0.5, Y + 1, 0.5);
            boolean wasFollowing = gf.isFollowingOwner();
            gf.setFollowingQuiet(false);
            com.beckytidus.girlfriendmod.phone.VideoCam.sitForCall(gf);
            int[] px = com.beckytidus.girlfriendmod.phone.VideoCam.capture(gf);
            gf.setFollowingQuiet(wasFollowing);
            try {
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(com.beckytidus.girlfriendmod.phone.VideoCam.W, com.beckytidus.girlfriendmod.phone.VideoCam.H,
                    java.awt.image.BufferedImage.TYPE_INT_RGB);
                img.setRGB(0, 0, com.beckytidus.girlfriendmod.phone.VideoCam.W, com.beckytidus.girlfriendmod.phone.VideoCam.H, px, 0, com.beckytidus.girlfriendmod.phone.VideoCam.W);
                java.nio.file.Path out = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("video_cam.png");
                java.nio.file.Files.createDirectories(out.getParent());
                javax.imageio.ImageIO.write(img, "png", out.toFile());
                // the picture has her in it: not one flat colour (a blank or all-sky frame has very few colours)
                java.util.Set<Integer> colours = new java.util.HashSet<>();
                for (int c : px) colours.add(c & 0xF0F0F0);
                boolean ok = gf.isSitting() && colours.size() > 12;
                GirlfriendMod.LOGGER.info("GF CHECK video_cam saved {} sitting={} colours={} {}", out.getFileName(), gf.isSitting(), colours.size(), ok ? "PASS" : "FAIL");
            } catch (Exception e) {
                GirlfriendMod.LOGGER.warn("GF CHECK video_cam could not save: {} FAIL", e.toString());
            }
            tp(server, p, 0.5, Y + 1, 2.5, 180, 10);
            check = () -> gf.setSittingState(false);
            return null;
        }
        if (id.equals("love_spots")) {
            // a love lock on a fence and our initials carved in a tree
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (int y = 1; y <= 4; y++) level.setBlock(new BlockPos(-2, Y + y, 0), Blocks.OAK_LOG.defaultBlockState(), 3);
            for (int x = 1; x <= 3; x++) level.setBlock(new BlockPos(x, Y + 1, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
            level.setBlock(new BlockPos(2, Y + 1, 1), com.beckytidus.girlfriendmod.registry.ItemRegistry.LOVE_LOCK.defaultBlockState()
                .setValue(com.beckytidus.girlfriendmod.block.LoveLockBlock.FACING, Direction.SOUTH).setValue(com.beckytidus.girlfriendmod.block.LoveLockBlock.POST, true), 3);
            BlockPos carve = new BlockPos(-2, Y + 2, 1);
            level.setBlock(carve, com.beckytidus.girlfriendmod.registry.ItemRegistry.CARVED_INITIALS.defaultBlockState()
                .setValue(com.beckytidus.girlfriendmod.block.CarvedInitialsBlock.FACING, Direction.SOUTH), 3);
            if (level.getBlockEntity(carve) instanceof com.beckytidus.girlfriendmod.block.CarvedInitialsBlockEntity be) be.setText("B + S");
            tp(server, p, 0.5, Y + 1, 4.5, 180, 15);
            gf.teleportTo(1.5, Y + 1, 3.0);
            return null;
        }
        if (id.equals("her_corner") || id.equals("dream_together")) {
            // a little room: her corner decorated / the two of you asleep in bed (the dream)
            if (gf.getSession() != null) gf.getSession().stop(p);
            gf.stopRiding();
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-5, Y, -5, 5, Y + 4, 5)) {
                int x = q.getX(), y = q.getY(), z = q.getZ();
                boolean wall = (x == -5 || x == 5 || z == -5) && y > Y;
                if (y == Y) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
                else if (y == Y + 4 || wall) level.setBlock(q, Blocks.BIRCH_PLANKS.defaultBlockState(), 2);
            }
            if (id.equals("her_corner")) {
                int n = gf.life().cozy().testCorner(level, new BlockPos(-3, Y + 1, -3));
                tp(server, p, 1.5, Y + 1, 3.5, 135, 15);
                gf.teleportTo(0.5, Y + 1, 0.5);
                GirlfriendMod.LOGGER.info("GF CHECK her_corner placed={} {}", n, n >= 8 ? "PASS" : "FAIL");
                return null;
            }
            // two beds side by side, you in one: she lies down next to you and you dream together
            var bed = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("pink_bed"));
            for (int bx : new int[]{0, 1}) {
                net.minecraft.world.level.block.state.BlockState b = bed.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH);
                level.setBlock(new BlockPos(bx, Y + 1, 0), b.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
                level.setBlock(new BlockPos(bx, Y + 1, -1), b.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
            }
            // a lantern in each back corner: a dim, cosy room rather than a black box
            for (int lx : new int[]{-4, 4}) level.setBlock(new BlockPos(lx, Y + 1, -4), Blocks.LANTERN.defaultBlockState(), 3);
            cmd(server, "time set midnight");
            tp(server, p, 0.5, Y + 1, 1.5, 180, 10);
            gf.teleportTo(1.5, Y + 1, 1.5);
            p.startSleeping(new BlockPos(0, Y + 1, -1));
            gf.onOwnerSleep(p, new BlockPos(0, Y + 1, -1));
            check = () -> {
                GirlfriendMod.LOGGER.info("GF CHECK dream_together sleeping={} herSession={} {}", p.isSleeping(), gf.getSession() == null ? "none" : gf.getSession().def().id,
                    p.isSleeping() ? "PASS" : "FAIL");
                p.stopSleeping();
                if (gf.getSession() != null) gf.getSession().stop(p);
                cmd(server, "time set noon");
            };
            return null;
        }
        if (id.equals("love_tree")) {
            // our love tree, all grown up (with our initials)
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            gf.life().bigDays().growNow(level, new BlockPos(0, Y + 1, -2), 3);
            int n = gf.life().bigDays().treeBlockCount();
            tp(server, p, 0.5, Y + 2, 7.5, 180, 5);
            gf.teleportTo(1.5, Y + 1, 2.5);
            GirlfriendMod.LOGGER.info("GF CHECK love_tree blocks={} initials={} {}", n, level.getBlockState(new BlockPos(0, Y + 2, -1)).getBlock(), n > 30 ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("fireworks")) {
            // the fireworks festival at night
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            cmd(server, "time set 18000");
            tp(server, p, 0.5, Y + 1, 0.5, 180, -35);
            gf.teleportTo(1.5, Y + 1, 0.5);
            gf.life().bigDays().startFireworks(level, p, false);
            check = () -> cmd(server, "time set noon");
            return null;
        }
        if (id.equals("toy_car_drivein") || id.equals("toy_car_hood")) {
            // parked in front of a TV that's on: a drive-in movie; at night under the open sky: stars on the hood
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            boolean drive = id.equals("toy_car_drivein");
            if (drive) {
                for (int dx = -3; dx <= 3; dx++) for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(dx, Y + dy, -7), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                level.setBlock(new BlockPos(0, Y + 3, -6), com.beckytidus.girlfriendmod.registry.ItemRegistry.WALL_TV.defaultBlockState()
                    .setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.FACING, Direction.SOUTH).setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.LIT, true), 3);
            } else cmd(server, "time set 18000");
            com.beckytidus.girlfriendmod.entity.CarEntity car = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.CAR, level);
            car.snapTo(0.5, Y + 1, 0.5, 180, 0); // facing north, toward the TV
            car.setYHeadRot(180);
            car.yBodyRot = 180;
            level.addFreshEntity(car);
            p.stopRiding();
            tp(server, p, 2.5, Y + 1, 0.5, 90, 0);
            p.startRiding(car, true, true);
            gf.startRiding(car, true, true);
            var sw = gf.life().sweet();
            int pop0 = p.getInventory().countItem(net.minecraft.world.item.Items.MUSHROOM_STEW);
            String why = "";
            if (drive) {
                for (int i = 0; i < 100; i++) sw.carTick(level, p, car);
                boolean on = car.isDriveIn();
                boolean pop = p.getInventory().countItem(net.minecraft.world.item.Items.MUSHROOM_STEW) > pop0;
                GirlfriendMod.LOGGER.info("GF CHECK drive_in on={} popcorn={} (once a day) {}", on, pop, on ? "PASS" : "FAIL");
                check = () -> {
                    p.stopRiding();
                    gf.stopRiding();
                    car.discard();
                };
            } else {
                why = sw.hoodStargaze(p, car);
                boolean started = why == null && gf.getSession() != null && gf.getSession().def().id.equals("car_stargaze") && !p.isPassenger();
                GirlfriendMod.LOGGER.info("GF CHECK car_hood started={} why={} her={} you={} {}", started, why, gf.position(), p.position(), started ? "PASS" : "FAIL");
                check = () -> {
                    car.discard();
                    cmd(server, "time set noon");
                };
            }
            return null;
        }
        if (id.equals("toy_more")) {
            // the arcade high scores, the hot tub with music, the car radio's sing-along
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            gf.teleportTo(0.5, Y + 1, -1.5);
            tp(server, p, 0.5, Y + 1, 2.5, 180, 10);
            var sw = gf.life().sweet();
            int[] b0 = sw.arcadeBests().clone();
            sw.arcade(p, b0[0] + 7);
            int[] b1 = sw.arcadeBests();
            sw.hotTubMusic(p, "Test Song");
            sw.radio(p, "Test Song");
            var strip = sw.photoStrip();
            boolean ok = b1[0] == b0[0] + 7 && sw.has("arcade") && sw.has("hot_tub_music") && strip.getHoverName().getString().contains("Photo Strip");
            // a kiss a day: the streak
            for (int k = 0; k < 3; k++) {
                sw.testYesterdayKiss();
                sw.kissed(p);
            }
            int streak = sw.kissStreak();
            sw.kissed(p); // a second kiss today doesn't count twice
            GirlfriendMod.LOGGER.info("GF CHECK kiss_streak streak={} sameDay={} {}", streak, sw.kissStreak(), streak >= 3 && sw.kissStreak() == streak && sw.has("kiss_streak") ? "PASS" : "FAIL");
            // our song
            sw.ourSong(p, "First Song");
            boolean song = sw.ourSong(p, sw.ourSongTitle()) && sw.has("our_song");
            GirlfriendMod.LOGGER.info("GF CHECK our_song title='{}' reacted={} {}", sw.ourSongTitle(), song, song ? "PASS" : "FAIL");
            // after the bar: she's carried to bed
            com.beckytidus.girlfriendmod.interaction.SceneActions.run("carry_to_bed", gf, p, level);
            com.beckytidus.girlfriendmod.util.Later.run(40, () -> GirlfriendMod.LOGGER.info("GF CHECK bar_carry closeness={} {}", gf.getCloseness(),
                gf.getCloseness() == com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS ? "PASS" : "FAIL"));
            GirlfriendMod.LOGGER.info("GF CHECK more arcadeBest={}->{} hotTub={} strip='{}' {}", b0[0], b1[0], sw.has("hot_tub_music"), strip.getHoverName().getString(), ok ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("toy_vehicles")) {
            // the sports car and the van side by side; the van's cargo and upgrades; a car driven into deep water sinks
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, true);
            p.stopRiding();
            com.beckytidus.girlfriendmod.entity.CarEntity sports = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.SPORTS_CAR, level);
            sports.snapTo(-6.5, Y + 1, 0.5, 30, 0);
            sports.setColor(net.minecraft.world.item.DyeColor.RED);
            level.addFreshEntity(sports);
            com.beckytidus.girlfriendmod.entity.CarEntity van = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.VAN, level);
            van.snapTo(6.5, Y + 1, 0.5, -30, 0);
            van.setColor(net.minecraft.world.item.DyeColor.LIGHT_BLUE);
            level.addFreshEntity(van);
            StringBuilder r = new StringBuilder();
            boolean ok = sports.kind == 1 && van.kind == 2;
            // cargo: 3 rows, upgrades to 6, then no more
            van.cargo.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
            van.cargo.setItem(40, new ItemStack(net.minecraft.world.item.Items.COOKIE, 12));
            int ups = 0;
            while (van.upgradeCargo()) ups++;
            r.append(" rows=").append(van.cargoRows()).append(" upgrades=").append(ups);
            ok &= van.cargoRows() == 6 && ups == 3;
            // pack the van into its keys and back: the cargo comes along
            p.getInventory().clearContent();
            com.beckytidus.girlfriendmod.entity.CarEntity van2 = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.VAN, level);
            van2.snapTo(6.5, Y + 1, 5.5, 0, 0);
            level.addFreshEntity(van2);
            van2.cargo.setItem(3, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 7));
            van2.hurtServer(level, level.damageSources().playerAttack(p), 1f);
            ItemStack vk = ItemStack.EMPTY;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.VAN_KEYS)) vk = p.getInventory().getItem(i);
            var data = vk.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            com.beckytidus.girlfriendmod.entity.CarEntity van3 = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.VAN, level);
            if (data != null) van3.loadCargoTag(data.copyTag());
            boolean carried = van3.cargo.getItem(3).is(net.minecraft.world.item.Items.GOLD_INGOT) && van3.cargo.getItem(3).getCount() == 7;
            r.append(" keys=").append(!vk.isEmpty()).append(" cargoInKeys=").append(carried);
            ok &= !vk.isEmpty() && carried;
            // into the deep end: it floods and is gone
            com.beckytidus.girlfriendmod.entity.CarEntity sinker = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.CAR, level);
            sinker.snapTo(0.5, Y - 1, 0.5, 0, 0);
            level.addFreshEntity(sinker);
            GirlfriendMod.LOGGER.info("GF CHECK vehicles{} {}", r, ok ? "PASS" : "FAIL");

            gf.teleportTo(-3.5, Y + 1, 4.5);
            tp(server, p, 0.5, Y + 2, 8.5, 180, 15);
            check = () -> {
                GirlfriendMod.LOGGER.info("GF CHECK car_sinks soaked={} gone={} {}", sinker.soakedTicks(), sinker.isRemoved(), sinker.isRemoved() ? "PASS" : "FAIL");
                sports.discard();
                van.discard();
            };
            return null;
        }
        if (id.equals("toy_romance")) {
            // breakfast in bed, a love letter, the jar of reasons, and dancing in the rain
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            cmd(server, "weather rain");
            gf.teleportTo(0.5, Y + 1, -0.5);
            tp(server, p, 0.5, Y + 1, 0.5, 180, 0);
            var sw = gf.life().sweet();
            p.getInventory().clearContent();
            boolean bfast = sw.breakfastInBed(p);
            var letter = sw.loveLetter().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            int pages = letter == null ? 0 : letter.pages().size();
            boolean jar = sw.reasonsJar().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.REASONS_JAR) && !sw.reasonOfTheDay().isEmpty();
            String why = sw.rainDance(p);
            boolean dancing = why == null && gf.getSession() != null && gf.getSession().def().id.equals("rain_dance");
            GirlfriendMod.LOGGER.info("GF CHECK romance breakfastQueued={} letterPages={} jar={} reason='{}' rainDance={} {}", bfast, pages, jar, sw.reasonOfTheDay(), dancing,
                bfast && pages == 2 && jar && dancing ? "PASS" : "FAIL");
            com.beckytidus.girlfriendmod.util.Later.run(150, () -> {
                boolean got = false;
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) got |= p.getInventory().getItem(i).getHoverName().getString().contains("Pancakes");
                GirlfriendMod.LOGGER.info("GF CHECK breakfast_served {} {}", got, got ? "PASS" : "FAIL");
            });
            // sky lanterns and a promise ring
            sw.skyLanterns(p);
            sw.promiseRing(p);
            GirlfriendMod.LOGGER.info("GF CHECK lanterns_ring lanterns={} promise={} {}", sw.has("lanterns"), sw.has("promise"), sw.has("lanterns") && sw.has("promise") ? "PASS" : "FAIL");
            check = () -> cmd(server, "weather clear");
            // hide and seek: she hides out of sight, you walk up to her, she's found
            if (gf.getSession() != null) gf.getSession().stop(p);
            String hs = sw.testHideAndFind(level, p);
            GirlfriendMod.LOGGER.info("GF CHECK hide_seek {} {}", hs, hs.endsWith("|true") && sw.has("hide_seek") ? "PASS" : "FAIL");
            gf.teleportTo(0.5, Y + 1, -0.5);
            tp(server, p, 0.5, Y + 1, 0.5, 180, 0);
            sw.rainDance(p);
            return null;
        }
        if (id.equals("plates_wash")) {
            // after a meal the plates are dirty: pick them up, wash them at the sink, they come back clean
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            p.stopRiding();
            BlockPos table = piece(level, p, com.beckytidus.girlfriendmod.registry.ItemRegistry.DINNER_TABLE, new BlockPos(0, Y, 0), 2);
            BlockPos plate = table.above();
            level.setBlockAndUpdate(plate, com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.PlateBlock.MEAL, com.beckytidus.girlfriendmod.block.PlateBlock.Meal.DIRTY)
                .setValue(com.beckytidus.girlfriendmod.block.PlateBlock.DOUBLE, true));
            BlockPos sink = piece(level, p, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "kitchen_sink")), new BlockPos(3, Y, 0), 2);
            BlockPos plate2 = new BlockPos(-2, Y + 1, 0);
            level.setBlockAndUpdate(plate2.below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(plate2, com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.PlateBlock.MEAL, com.beckytidus.girlfriendmod.block.PlateBlock.Meal.DIRTY));
            tp(server, p, 0.5, Y + 1, 2.5, 180, 30);
            gf.teleportTo(2.5, Y + 1, 2.0);
            check = () -> {
                p.getInventory().clearContent();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(plate), Direction.UP, plate, false);
                level.getBlockState(plate).useWithoutItem(level, p, hit);
                boolean gone = !level.getBlockState(plate).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE);
                int dirty = p.getInventory().countItem(com.beckytidus.girlfriendmod.registry.ItemRegistry.DIRTY_PLATES);
                var stack = p.getMainHandItem();
                if (!stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.DIRTY_PLATES)) {
                    for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(com.beckytidus.girlfriendmod.registry.ItemRegistry.DIRTY_PLATES)) stack = p.getInventory().getItem(i).copy();
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                }
                int before = com.beckytidus.girlfriendmod.block.HouseBlocks.Sink.plateWashes;
                var sinkHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(sink), Direction.UP, sink, false);
                level.getBlockState(sink).useItemOn(p.getMainHandItem(), level, p, net.minecraft.world.InteractionHand.MAIN_HAND, sinkHit);
                var clean = p.getMainHandItem();
                boolean ok = gone && dirty == 2 && clean.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLATE.asItem()) && clean.getCount() == 2 && com.beckytidus.girlfriendmod.block.HouseBlocks.Sink.plateWashes == before + 1;
                GirlfriendMod.LOGGER.info("GF CHECK plates_wash picked={} dirty={} washed={} clean={}x{} {}", gone, dirty, com.beckytidus.girlfriendmod.block.HouseBlocks.Sink.plateWashes - before,
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(clean.getItem()), clean.getCount(), ok ? "PASS" : "FAIL");
            };
            return null;
        }
        if (id.equals("toy_dreamhouse")) {
            // the whole furnished house: every furniture block somewhere in it, her inside, you at the front door
            if (gf.getSession() != null) gf.getSession().stop(p);
            p.stopRiding();
            BlockPos o = new BlockPos(300, Y + 1, 0);
            BlockPos stand = DreamHouse.build(level, p, o);
            tp(server, p, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 10);
            gf.teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 2.5);
            GirlfriendMod.LOGGER.info("GF CHECK dreamhouse placed={}/{} missing={} {}", DreamHouse.lastPlaced, DreamHouse.lastTotal, DreamHouse.lastMissing,
                DreamHouse.lastMissing.isEmpty() && DreamHouse.lastTotal > 100 ? "PASS" : "FAIL");
            return null;
        }
        if (id.startsWith("toy_rooms_")) {
            // a whole room from its kit: everything placed, facing the right way, couches and counters joined up
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            p.stopRiding();
            String room = id.substring("toy_rooms_".length());
            var kit = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, room + "_kit"));
            int placed = -1, total = 0;
            if (kit instanceof com.beckytidus.girlfriendmod.item.RoomKitItem rk) {
                total = rk.pieces().size();
                placed = rk.place(level, new BlockPos(0, Y + 1, 3), Direction.NORTH);
            }
            gf.teleportTo(3.5, Y + 1, 5.5);
            tp(server, p, -2.5, Y + 1, 5.5, 180, 25);
            GirlfriendMod.LOGGER.info("GF CHECK room_kit_{} placed={}/{} {}", room, placed, total, placed == total && total > 0 ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("toy_winter")) {
            // a snowman with a carrot nose and a heart, and a sunset from the back of the van
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) level.setBlock(new BlockPos(dx, Y, dz), Blocks.SNOW_BLOCK.defaultBlockState(), 3);
            p.stopRiding();
            tp(server, p, 0.5, Y + 1, 3.5, 180, 10);
            var sw = gf.life().sweet();
            BlockPos man = sw.buildSnowman(level, p);
            boolean built = man != null && level.getBlockState(man).is(Blocks.SNOW_BLOCK) && level.getBlockState(man.above(2)).is(Blocks.SNOW_BLOCK);
            int frames = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(8)).size();
            com.beckytidus.girlfriendmod.entity.CarEntity van = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.VAN, level);
            van.snapTo(-3.5, Y + 1, -1.5, 0, 0);
            level.addFreshEntity(van);
            p.startRiding(van, true, true);
            gf.startRiding(van, true, true);
            String why = sw.vanSunset(p, van);
            boolean sunset = why == null && gf.getSession() != null && gf.getSession().def().id.equals("van_sunset") && !p.isPassenger();
            cmd(server, "time set 13000");
            boolean dinnerEvening = sw.welcomeDinner(p, 20 * 60 * 10);
            cmd(server, "time set noon");
            // after December the leftover snow melts (here: plains, normally too warm for snow)
            int laid = 0;
            for (int dx = -12; dx <= 12; dx += 2) for (int dz = 8; dz <= 20; dz += 2) {
                BlockPos sp2 = new BlockPos(dx, Y + 1, dz);
                if (level.getBlockState(sp2).isAir()) {
                    level.setBlock(sp2, Blocks.SNOW.defaultBlockState(), 3);
                    laid++;
                }
            }
            int melted = 0;
            for (int k = 0; k < 200; k++) melted += Seasons.meltAround(level);
            GirlfriendMod.LOGGER.info("GF CHECK snow_melts laid={} melted={} winterNow={} {}", laid, melted, Seasons.winter, melted > laid / 3 ? "PASS" : "FAIL");
            GirlfriendMod.LOGGER.info("GF CHECK home_dinner evening={} {}", dinnerEvening, dinnerEvening ? "PASS" : "FAIL");
            GirlfriendMod.LOGGER.info("GF CHECK winter snowman={} at={} frames={} vanSunset={} why={} {}", built, man, frames, sunset, why, built && frames >= 2 && sunset ? "PASS" : "FAIL");
            check = van::discard;
            return null;
        }
        if (id.equals("toy_sweet")) {
            // the cozy batch: bucket list, fort, sticky notes, popcorn, comfort, bedtime story, "i'm sad" heard
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (int dx = -3; dx <= 3; dx++) for (int dy = 1; dy <= 3; dy++) level.setBlock(new BlockPos(dx, Y + dy, -3), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            gf.teleportTo(0.5, Y + 1, -1.5);
            tp(server, p, 0.5, Y + 1, 3.5, 180, 15);
            var sw = gf.life().sweet();
            StringBuilder r = new StringBuilder();
            boolean ok = true;
            int before = sw.doneCount();
            sw.check(p, "blanket_fort");
            int once = sw.doneCount();
            sw.check(p, "blanket_fort"); // only counts once
            sw.checkInteraction(p, "date_stargaze");
            boolean bucket = once - before <= 1 && sw.has("blanket_fort") && sw.has("stargazing") && sw.doneCount() <= once + 1;
            var book = sw.bucketBook().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            int pages = book == null ? 0 : book.pages().size();
            r.append(" bucket=").append(before).append("->").append(sw.doneCount()).append(" pages=").append(pages);
            ok &= bucket && pages >= 1;
            int fort = sw.testFort(level, p);
            int down = sw.takeDownFort(level);
            r.append(" fort=").append(fort).append(" down=").append(down);
            ok &= fort >= 9 && down == fort;
            int frames0 = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(gf.blockPosition()).inflate(8)).size();
            boolean note = false;
            for (int i = 0; i < 6 && !note; i++) note = sw.stickyNote(level);
            int frames1 = level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(gf.blockPosition()).inflate(8)).size();
            r.append(" note=").append(note).append(" frames=").append(frames0).append("->").append(frames1);
            ok &= note && frames1 == frames0 + 1;
            int popBefore = p.getInventory().countItem(net.minecraft.world.item.Items.MUSHROOM_STEW);
            sw.popcorn(p);
            boolean pop = p.getInventory().countItem(net.minecraft.world.item.Items.MUSHROOM_STEW) == popBefore + 1;
            r.append(" popcorn=").append(pop);
            ok &= pop;
            boolean sadHeard = com.beckytidus.girlfriendmod.chat.GirlfriendChatHandler.SAD.matcher("ugh i had a really bad day").find()
                && com.beckytidus.girlfriendmod.chat.GirlfriendChatHandler.SAD.matcher("im so sad").find() && !com.beckytidus.girlfriendmod.chat.GirlfriendChatHandler.SAD.matcher("what a good day").find();
            sw.comfort(p);
            sw.bedtimeStory(p);
            r.append(" sad=").append(sadHeard);
            ok &= sadHeard;
            GirlfriendMod.LOGGER.info("GF CHECK sweet{} {}", r, ok ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("toy_bigscreen")) {
            // a 4 x 3 big screen on a wall showing the PC (the test picture here), and a wall TV that's on
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-4, Y + 1, -3, 4, Y + 5, -3)) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            var scr = com.beckytidus.girlfriendmod.registry.ItemRegistry.BIG_SCREEN;
            for (int x = -2; x <= 1; x++) for (int y = 2; y <= 4; y++)
                level.setBlockAndUpdate(new BlockPos(x, Y + y, -2), scr.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.BigScreenBlock.FACING, Direction.SOUTH));
            int n = com.beckytidus.girlfriendmod.block.BigScreenBlockEntity.layout(level, new BlockPos(0, Y + 3, -2), true, 0);
            boolean ok = n == 12;
            if (level.getBlockEntity(new BlockPos(-2, Y + 4, -2)) instanceof com.beckytidus.girlfriendmod.block.BigScreenBlockEntity tl) ok &= tl.on && tl.tileW == 4 && tl.tileH == 3 && tl.tileX == 0 && tl.tileY == 0;
            else ok = false;
            GirlfriendMod.LOGGER.info("GF CHECK big_screen panels={} {}", n, ok ? "PASS" : "FAIL");
            tp(server, p, -0.5, Y + 1, 5.5, 180, -6);
            gf.teleportTo(3.5, Y + 1, 3.5);
            return null;
        }
        if (id.equals("toy_subs")) {
            // a subwoofer facing each way: every one shows its cone
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            var sub = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "subwoofer"));
            Direction[] ds = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
            int[][] at = {{0, -2}, {2, 0}, {0, 2}, {-2, 0}};
            for (int i = 0; i < 4; i++) {
                var st = sub.defaultBlockState();
                if (st.hasProperty(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING)) st = st.setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, ds[i].getOpposite());
                level.setBlockAndUpdate(new BlockPos(at[i][0], Y + 1, at[i][1]), st);
            }
            tp(server, p, 0.5, Y + 1, 0.5, 180, 60);
            gf.teleportTo(4.5, Y + 1, 4.5);
            return null;
        }
        if (id.equals("toy_hifi")) {
            // amp + left/right speakers + a subwoofer + a wall TV: wiring, channels, and the sound really split up
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (int dx = -4; dx <= 4; dx++) for (int dy = 1; dy <= 4; dy++) level.setBlock(new BlockPos(dx, Y + dy, -4), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
            BlockPos amp = new BlockPos(0, Y + 1, -2), spL = new BlockPos(-3, Y + 1, -2), spR = new BlockPos(3, Y + 1, -2), sub = new BlockPos(-2, Y + 1, -3), tvAt = new BlockPos(0, Y + 3, -3);
            level.setBlock(amp, com.beckytidus.girlfriendmod.registry.ItemRegistry.AMPLIFIER.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH), 3);
            level.setBlock(spL, com.beckytidus.girlfriendmod.registry.ItemRegistry.SPEAKER.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH)
                .setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.CHANNEL, com.beckytidus.girlfriendmod.block.HifiBlocks.Channel.LEFT), 3);
            level.setBlock(spR, com.beckytidus.girlfriendmod.registry.ItemRegistry.SPEAKER.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH)
                .setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.CHANNEL, com.beckytidus.girlfriendmod.block.HifiBlocks.Channel.RIGHT), 3);
            level.setBlock(sub, com.beckytidus.girlfriendmod.registry.ItemRegistry.SUBWOOFER.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH)
                .setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.COLOR, net.minecraft.world.item.DyeColor.PURPLE), 3);
            level.setBlock(tvAt, com.beckytidus.girlfriendmod.registry.ItemRegistry.WALL_TV.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.FACING, Direction.SOUTH)
                .setValue(com.beckytidus.girlfriendmod.block.HifiBlocks.WallTv.LIT, true), 3);
            var be = com.beckytidus.girlfriendmod.block.HifiBlockEntity.at(level, amp);
            StringBuilder r = new StringBuilder();
            boolean ok = be != null;
            if (be != null) {
                be.links.clear();
                int n = be.linkNearby(16);
                int un = be.toggle(spR), re = be.toggle(spR);
                r.append(" linked=").append(n).append(" unplug=").append(un).append(" replug=").append(re);
                ok &= n == 4 && un == -1 && re == 1;
                be.set(90, 70);
                ok &= be.volume == 90 && be.bass == 70;
            }
            String kinds = ((com.beckytidus.girlfriendmod.block.HifiBlocks.Output) level.getBlockState(spL).getBlock()).kind(level.getBlockState(spL)) + ","
                + ((com.beckytidus.girlfriendmod.block.HifiBlocks.Output) level.getBlockState(sub).getBlock()).kind(level.getBlockState(sub)) + ","
                + ((com.beckytidus.girlfriendmod.block.HifiBlocks.Output) level.getBlockState(tvAt).getBlock()).kind(level.getBlockState(tvAt));
            r.append(" kinds=").append(kinds);
            ok &= kinds.equals("left,sub,tv");
            String dsp = com.beckytidus.girlfriendmod.client.music.HifiSelfTest.run(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("hifi-test"));
            r.append(" dsp=[").append(dsp).append("]");
            ok &= dsp.endsWith("|PASS");
            gf.teleportTo(1.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 4.5, 180, 8);
            GirlfriendMod.LOGGER.info("GF CHECK hifi{} {}", r, ok ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("toy_casino")) {
            // slots and roulette: the payout math, a spin takes the bet and shows a result, and later pays it
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            BlockPos slot = new BlockPos(-2, Y + 1, -1), wheel = new BlockPos(1, Y + 1, -1);
            level.setBlock(slot, com.beckytidus.girlfriendmod.registry.ItemRegistry.SLOT_MACHINE.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH), 3);
            level.setBlock(wheel, com.beckytidus.girlfriendmod.registry.ItemRegistry.ROULETTE_TABLE.defaultBlockState().setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, Direction.NORTH), 3);
            gf.teleportTo(-0.5, Y + 1, 1.0);
            tp(server, p, 0.5, Y + 1, 2.5, 180, 25);
            boolean math = com.beckytidus.girlfriendmod.interaction.Casino.slotPays(6, 6, 6) == 77 && com.beckytidus.girlfriendmod.interaction.Casino.slotPays(0, 1, 2) == 1
                && com.beckytidus.girlfriendmod.interaction.Casino.slotPays(3, 3, 1) == 2 && com.beckytidus.girlfriendmod.interaction.Casino.slotPays(1, 2, 3) == 0
                && com.beckytidus.girlfriendmod.interaction.Casino.wheelPays(0, 0, 1) == 2 && com.beckytidus.girlfriendmod.interaction.Casino.wheelPays(0, 0, 2) == 0
                && com.beckytidus.girlfriendmod.interaction.Casino.wheelPays(6, 17, 17) == 36 && com.beckytidus.girlfriendmod.interaction.Casino.wheelPays(3, 0, 0) == 0
                && com.beckytidus.girlfriendmod.interaction.Casino.WHEEL_ORDER.length == 38 && java.util.Arrays.stream(com.beckytidus.girlfriendmod.interaction.Casino.WHEEL_ORDER).distinct().count() == 38
                && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(17, 17) == 36 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(37, 37) == 36 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(38, 37) == 0 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(38, 0) == 0
                && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(44, 5) == 3 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(45, 5) == 0 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(47, 1) == 3 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(49, 36) == 3 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(47, 36) == 0
                && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(41, 36) == 2 && com.beckytidus.girlfriendmod.interaction.Casino.boardPays(43, 19) == 2 && com.beckytidus.girlfriendmod.interaction.Casino.boardTotal(com.beckytidus.girlfriendmod.interaction.Casino.parseBets("38:10,17:2,45:5"), 17) == 10 * 0 + 2 * 36 + 5 * 3; // 17 is black and in the 2nd dozen
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK)); // (the scene clears your hand when it ends)
            com.beckytidus.girlfriendmod.interaction.Blackjack.give(p, 40);
            com.beckytidus.girlfriendmod.interaction.Casino.spinSlots(p, slot, 10);
            int afterSlot = com.beckytidus.girlfriendmod.interaction.Blackjack.chips(p);
            var sbe = (com.beckytidus.girlfriendmod.block.CasinoBlockEntity) level.getBlockEntity(slot);
            String slotResult = sbe == null ? "" : sbe.result;
            com.beckytidus.girlfriendmod.interaction.Casino.spinSlots(p, slot, 10); // busy: ignored
            boolean busy = com.beckytidus.girlfriendmod.interaction.Blackjack.chips(p) == afterSlot;
            com.beckytidus.girlfriendmod.interaction.Casino.spinWheel(p, wheel, 0, 0, 5);
            var wbe = (com.beckytidus.girlfriendmod.block.CasinoBlockEntity) level.getBlockEntity(wheel);
            String wheelResult = wbe == null ? "" : wbe.result;
            int afterWheel = com.beckytidus.girlfriendmod.interaction.Blackjack.chips(p);
            String[] sp = slotResult.split("\\|"), wp = wheelResult.split("\\|");
            int expect = 40 - 10 - 5 + (sp.length >= 4 ? Integer.parseInt(sp[3]) : 0) + (wp.length >= 5 ? Integer.parseInt(wp[4]) : 0);
            boolean shown = sp.length == 4 && sp[0].equals("slots") && wp.length == 5 && wp[0].equals("wheel");
            GirlfriendMod.LOGGER.info("GF CHECK casino_spin math={} slot='{}' wheel='{}' chips 40->{}->{} busyIgnored={} {}", math, slotResult, wheelResult, afterSlot, afterWheel, busy,
                math && shown && afterSlot == 30 && afterWheel == 25 && busy ? "PASS" : "FAIL");
            // the winnings arrive when the reels stop / the ball lands
            com.beckytidus.girlfriendmod.util.Later.run(com.beckytidus.girlfriendmod.interaction.Casino.WHEEL_TICKS + 5, () -> GirlfriendMod.LOGGER.info("GF CHECK casino_payout chips={} expected={} {}", com.beckytidus.girlfriendmod.interaction.Blackjack.chips(p), expect,
                com.beckytidus.girlfriendmod.interaction.Blackjack.chips(p) == expect ? "PASS" : "FAIL"));
            return null;
        }
        if (id.equals("toy_car")) {
            // the car: you drive (left seat), she rides along (right seat), and it packs away into car keys
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            com.beckytidus.girlfriendmod.entity.CarEntity car = new com.beckytidus.girlfriendmod.entity.CarEntity(EntityRegistry.CAR, level);
            car.snapTo(0.5, Y + 1, 0.5, 0, 0);
            car.setColor(net.minecraft.world.item.DyeColor.PINK);
            level.addFreshEntity(car);
            p.stopRiding();
            tp(server, p, 2.5, Y + 1, 0.5, 90, 0);
            boolean in = p.startRiding(car, true, true);
            boolean her = gf.startRiding(car, true, true);
            boolean driver = car.getControllingPassenger() == p;
            car.positionRider(p);
            car.positionRider(gf);
            double gap = p.position().distanceTo(gf.position());
            check = () -> {
                boolean third = new com.beckytidus.girlfriendmod.entity.FriendEntity(EntityRegistry.FRIEND, level).startRiding(car, false, false);
                p.stopRiding();
                gf.stopRiding();
                car.ejectPassengers();
                // punch it: it turns back into keys
                p.getInventory().clearContent();
                car.hurtServer(level, level.damageSources().playerAttack(p), 1f);
                boolean keys = p.getInventory().countItem(com.beckytidus.girlfriendmod.registry.ItemRegistry.CAR_KEYS) == 1 && car.isRemoved();
                GirlfriendMod.LOGGER.info("GF CHECK car in={} her={} driver={} seatGap={} noThirdSeat={} keys={} {}", in, her, driver, String.format("%.2f", gap), !third, keys,
                    in && her && driver && gap > 0.5 && gap < 1.0 && !third && keys ? "PASS" : "FAIL");
                if (!car.isRemoved()) car.discard();
            };
            return null;
        }
        if (id.equals("check_new_stuff")) {
            // totem gift, hair without "how do I look", talking like him, one girl across worlds, figure values
            clear(level, false);
            gf.teleportTo(0.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 2.5, 180, 10);
            StringBuilder r = new StringBuilder();
            boolean ok = true;
            // totem: skips the once-a-day limit
            gf.setRelationshipLevel(50);
            gf.addRelationship(1);
            gf.addRelationship(1);
            int before = gf.getRelationshipLevel();
            gf.setLastInteractionTick(-100000);
            ItemStack held = p.getMainHandItem().copy();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            com.beckytidus.girlfriendmod.interaction.EntityInteractionHandler.handleGirlFriendInteraction(p, gf);
            int after = gf.getRelationshipLevel();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
            boolean totem = after - before >= 10;
            r.append(" totem=").append(before).append("->").append(after);
            ok &= totem;
            // hair you pick: no question
            gf.asks().cancel(p, true);
            gf.changeHair(p, "ponytail", "");
            boolean noAsk = !gf.asks().busy();
            r.append(" hairNoAsk=").append(noAsk);
            ok &= noAsk;
            gf.setHairDirect("");
            // talking like him
            var brain = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p);
            String a1 = brain.reply("im so snuggled in bed thinking about you~ 💙", false).joined();
            String a2 = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).reply("can i call you mel?", false).joined();
            String a3 = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).reply("my good girl~", false).joined();
            String a4 = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).reply("pleaaassseee text me something sweet", false).joined();
            String a5 = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).reply("why cant i hear your heartbeat next to my ear", false).joined();
            boolean talk = !a1.isEmpty() && a2.contains("Mel") && !a3.isEmpty() && !a4.isEmpty() && !a5.isEmpty();
            r.append(" talk=[").append(a1).append(" | ").append(a2).append(" | ").append(a3).append(" | ").append(a4).append(" | ").append(a5).append("]");
            ok &= talk;
            // one girl across worlds: save her, bring a copy in from the profile
            HerProfile.forceForTest = true;
            try {
                gf.setRelationshipLevel(77);
                HerProfile.save(gf);
                var saved = HerProfile.peek(p.getUUID());
                GirlFriendEntity copy = HerProfile.spawn(level, p);
                boolean prof = saved != null && copy != null && copy.soul().equals(gf.soul()) && copy.getRelationshipLevel() == 77
                    && copy.getPlayerCustomName().equals(gf.getPlayerCustomName());
                r.append(" profile=").append(prof);
                ok &= prof;
                if (copy != null) copy.discard();
                HerProfile.forget(p.getUUID());
            } finally {
                HerProfile.forceForTest = false;
            }
            // outfits: dress her, save it, change, wear the saved one, and it's really on her
            String[] dressed = {"tshirt:F4A6C8:FFFFFF:solid", "skirt:1E1E22:FFFFFF:solid"};
            gf.dress(0, com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(dressed[0]));
            gf.dress(1, com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(dressed[1]));
            int before2 = gf.outfitList().size();
            gf.saveOutfit("Test Look", "any");
            int savedIdx = gf.outfitList().size() - 1;
            boolean savedOk = gf.outfitList().size() == before2 + 1 && gf.outfitList().get(savedIdx).pieces().contains("tshirt");
            gf.dress(0, null);
            gf.dress(1, null);
            gf.wearOutfit(savedIdx);
            gf.refreshClothes();
            String sig = gf.getClothesSignature();
            boolean wornOk = sig.contains("tshirt") && sig.contains("skirt");
            // a Sleep outfit is what she wears in bed
            gf.saveOutfit("Test PJs", "sleep");
            boolean sleepOk = gf.outfitList().stream().anyMatch(o -> o.time().equals("sleep"));
            r.append(" outfitSaved=").append(savedOk).append(" outfitWorn=").append(wornOk).append(" sig='").append(sig).append("' sleepSaved=").append(sleepOk);
            ok &= savedOk && wornOk && sleepOk;
            gf.editOutfit(gf.outfitList().size() - 1, "delete", "");
            gf.editOutfit(savedIdx, "delete", "");
            // she never chops your house: a log wall with glass, planks and placed leaves is not a tree; a real tree is
            BlockPos wall = new BlockPos(6, Y + 1, 6), tree = new BlockPos(-6, Y + 1, -6);
            for (int dy = 0; dy < 4; dy++) {
                level.setBlock(wall.above(dy), Blocks.OAK_LOG.defaultBlockState(), 3);
                level.setBlock(wall.above(dy).east(), dy == 1 ? Blocks.GLASS.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(tree.above(dy), Blocks.OAK_LOG.defaultBlockState(), 3);
            }
            level.setBlock(wall.above(4), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
            for (BlockPos q : BlockPos.betweenClosed(tree.offset(-2, 3, -2), tree.offset(2, 5, 2)))
                if (level.getBlockState(q).isAir()) level.setBlock(q, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, false), 3);
            boolean houseSafe = !NaturalTree.isTreeBase(level, wall, level.getBlockState(wall));
            boolean treeOk = NaturalTree.isTreeBase(level, tree, level.getBlockState(tree));
            r.append(" houseSafe=").append(houseSafe).append(" realTree=").append(treeOk);
            if (!treeOk) r.append(" [below=").append(level.getBlockState(tree.below())).append(" dirtTag=").append(level.getBlockState(tree.below()).is(net.minecraft.tags.BlockTags.DIRT)).append(" near=").append(NaturalTree.nearBuilding(level, tree))
                .append(" leaf=").append(level.getBlockState(tree.above(3).east())).append(" natural=").append(NaturalTree.naturalLeaves(level.getBlockState(tree.above(3).east()))).append("]");
            ok &= houseSafe && treeOk;
            // every "/girlfriend try" runs without breaking
            int failsBefore = com.beckytidus.girlfriendmod.command.GirlFriendCommand.tryFailures;
            for (String t : com.beckytidus.girlfriendmod.command.GirlFriendCommand.TRY) {
                if (t.equals("jealous")) continue; // its own scene
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withSuppressedOutput(), "girlfriend try " + t);
            }
            gf.life().jealousy().reset();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 1000");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
            boolean tries = com.beckytidus.girlfriendmod.command.GirlFriendCommand.tryFailures == failsBefore;
            r.append(" tries=").append(tries);
            ok &= tries;
            GirlfriendMod.LOGGER.info("GF CHECK new_stuff{} {}", r, ok ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("jealous_melt")) {
            // she confronts him, he brushes her off once, then really comforts her: she melts into his arms
            clear(level, false);
            gf.teleportTo(0.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 2.5, 180, 10);
            var j = gf.life().jealousy();
            j.testConfront(p);
            boolean started = j.confronting();
            j.hear(p, "whatever");
            boolean stillThere = j.confronting();
            j.hear(p, "baby i love you so much~ you're the only one, nobody else, i'm all yours forever");
            boolean melted = !j.confronting();
            GirlfriendMod.LOGGER.info("GF CHECK jealous started={} stillAfterBrushOff={} melted={} words='{}' {}", started, stillThere, melted, j.treasured(),
                started && stillThere && melted && j.treasured().contains("only one") ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("check_big_days")) {
            // her birthday (you remembered), the scrapbook, and the wedding party
            clear(level, false);
            gf.teleportTo(0.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 3.5, 180, 10);
            var bd = gf.life().bigDays();
            String early = bd.wishHappyBirthday(p);
            bd.setHerBirthdayToday();
            String wished = bd.wishHappyBirthday(p);
            ItemStack book = bd.scrapbook(p);
            var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            int pages = content == null ? 0 : content.pages().size();
            bd.afterWedding(p);
            GirlfriendMod.LOGGER.info("GF CHECK big_days early='{}' wished='{}' scrapbookPages={} {}", early, wished, pages,
                !early.contains("remembered") && wished.contains("remembered") && pages >= 2 ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("check_matching")) {
            // she sews matching outfits: your shirt, pants and ring, and hers on her
            clear(level, false);
            p.getInventory().clearContent();
            gf.teleportTo(0.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 3.5, 180, 10);
            String said = gf.life().cozy().sewMatching(p);
            int shirt = 0, ring = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                String n = p.getInventory().getItem(i).getHoverName().getString();
                if (n.contains("Matching")) shirt++;
                if (n.contains("Couple Ring")) ring++;
            }
            boolean hers = gf.getClothesSignature().contains("tshirt:");
            GirlfriendMod.LOGGER.info("GF CHECK matching said='{}' pieces={} ring={} herTee={} jewelry={} {}", said, shirt, ring, hers, gf.getJewelry(),
                shirt == 2 && ring == 1 && hers ? "PASS" : "FAIL");
            return null;
        }
        if (id.startsWith("beach_house")) {
            // his beach house, built by her from the blueprint (all at once for the picture), outside and in
            if (gf.getSession() != null) gf.getSession().stop(p);
            gf.stopRiding();
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-16, Y + 1, -16, 16, Y + 12, 16)) if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            var bp = gf.life().blueprints();
            boolean ok = bp.start(level, "beach_house", new BlockPos(0, Y, 0), true);
            bp.finishNow(level);
            BlockPos in = bp.insideOf("beach_house");
            GirlfriendMod.LOGGER.info("GF CHECK beach_house started={} built={} inside={} door={} {}", ok, bp.builtAt("beach_house"), in,
                in == null ? "?" : level.getBlockState(bp.builtAt("beach_house").offset(1, 2, 16)).getBlock(), ok && in != null && !bp.busy() ? "PASS" : "FAIL");
            if (id.endsWith("inside") && in != null) {
                tp(server, p, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0, 5);
                gf.teleportTo(in.getX() + 2.5, in.getY(), in.getZ() + 1.5);
            } else {
                // a glass spot to stand on up there (the stage floats: without it you'd fall out of the picture)
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlock(new BlockPos(dx, Y + 15, 30 + dz), Blocks.GLASS.defaultBlockState(), 3);
                tp(server, p, 0.5, Y + 16, 30.5, 180, 32);
                // she's up here with you, beside you (not down there: she'd come up to you and stand in front of your view)
                gf.teleportTo(-0.5, Y + 16, 29.5);
            }
            return null;
        }
        if (id.equals("photoshoot")) {
            // she's posing in her first look; you're the photographer
            if (gf.getSession() != null) gf.getSession().stop(p);
            gf.stopRiding();
            clear(level, false);
            gf.teleportTo(0.5, Y + 1, 0.5);
            tp(server, p, 0.5, Y + 1, 4.5, 180, 5);
            GirlfriendMod.LOGGER.info("GF CHECK photoshoot start: {}", gf.life().photoshoot().start(p));
            check = () -> {
                gf.life().photoshoot().photoTaken("test 1");
                gf.life().photoshoot().photoTaken("test 2");
                GirlfriendMod.LOGGER.info("GF CHECK photoshoot active={} {}", gf.life().photoshoot().active(), gf.life().photoshoot().active() ? "PASS" : "FAIL");
            };
            return null;
        }
        if (id.equals("check_cooking")) {
            // cooking: the ingredients go, the food comes out with stars
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            BlockPos stove = new BlockPos(0, Y + 1, 0);
            level.setBlock(stove, com.beckytidus.girlfriendmod.registry.ItemRegistry.STOVE.defaultBlockState(), 3);
            tp(server, p, 0.5, Y + 1, 2.5, 180, 20);
            gf.teleportTo(1.5, Y + 1, 1.5);
            p.getInventory().clearContent();
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.WHEAT, 3));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.EGG, 1));
            p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.SUGAR, 1));
            p.snapTo(0.5, Y + 1, 2.5, 180, 20);
            com.beckytidus.girlfriendmod.interaction.Cooking.finish(gf, p, "pancakes|3", stove);
            int food = 0;
            String name = "";
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.BREAD)) {
                food += p.getInventory().getItem(i).getCount();
                name = p.getInventory().getItem(i).getHoverName().getString();
            }
            boolean wheatGone = true;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.WHEAT)) wheatGone = false;
            GirlfriendMod.LOGGER.info("GF CHECK cooking food={} name={} wheatGone={} {}", food, name, wheatGone, food == 5 && wheatGone ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("pool_break")) {
            // a real game: rack, break, and look at the balls rolling
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            BlockPos at = piece(level, p, com.beckytidus.girlfriendmod.registry.ItemRegistry.POOL_TABLE, new BlockPos(0, Y, 0), 2);
            if (!(level.getBlockEntity(at) instanceof com.beckytidus.girlfriendmod.block.PoolTableBlockEntity be)) return "no pool table";
            be.use(p);
            // the guide line is right: a ball hit at a cut goes where the line says, soft or hard
            float worst = 0;
            StringBuilder errs = new StringBuilder();
            for (float cut : new float[]{0, 20, 45, 70}) for (float pw : new float[]{0.3f, 1f}) {
                float e = be.testAimError(level, cut, pw);
                worst = Math.max(worst, e);
                errs.append(String.format(java.util.Locale.ROOT, " %.0f°@%.1f=%.1f", cut, pw, e));
            }
            GirlfriendMod.LOGGER.info("GF CHECK pool_aim worst={}°{} {}", String.format(java.util.Locale.ROOT, "%.1f", worst), errs, worst < 3 ? "PASS" : "FAIL");
            be.testBreak();
            tp(server, p, 0.5, Y + 3.2, 3.0, 180, 40);
            gf.teleportTo(2.8, Y + 1, -2.0);
            check = () -> GirlfriendMod.LOGGER.info("GF CHECK pool state={} turn={} group={} pocketed={} cue=({},{}) {}", be.state, be.turn, be.yourGroup, be.pocketed(),
                String.format("%.2f", be.x[0]), String.format("%.2f", be.z[0]), be.state == 1 || be.state == 2 ? "PASS" : "FAIL");
            return null;
        }
        if (id.startsWith("holiday_") || id.equals("night_routine")) {
            // a little room (open to the south) that she decorates / gets ready for bed in
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-5, Y, -5, 5, Y + 4, 5)) {
                int x = q.getX(), y = q.getY(), z = q.getZ();
                boolean wall = (x == -5 || x == 5 || z == -5) && y > Y;
                if (y == Y) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
                else if (y == Y + 4 || wall) level.setBlock(q, Blocks.BIRCH_PLANKS.defaultBlockState(), 2);
            }
            tp(server, p, 0.5, Y + 1, 4.5, 180, 10);
            gf.teleportTo(0.5, Y + 1, 0.5);
            if (id.equals("night_routine")) {
                level.setBlock(new BlockPos(-3, Y + 1, -4), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "bathroom_sink")).defaultBlockState(), 3);
                gf.wearTemporarily("pajamas:F4A6C8:FFFFFF:hearts", 2000);
                gf.teleportTo(-2.5, Y + 1, -2.5);
                gf.getLookControl().setLookAt(-2.5, Y + 2, -4.5);
                return null;
            }
            String kind = id.substring(8);
            gf.stopRiding();
            gf.life().holidays().decorateNow(level, kind, p, new BlockPos(0, Y + 1, 0));
            gf.teleportTo(0.5, Y + 1, 0.5);
            check = () -> GirlfriendMod.LOGGER.info("GF CHECK holiday {} placed={} {}", kind, gf.life().holidays().placedCount(),
                gf.life().holidays().placedCount() >= 6 ? "PASS" : "FAIL");
            return null;
        }
        if (id.equals("surprise_date")) {
            // her surprise date, set up a few blocks away; you look at it from the path
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            tp(server, p, 0.5, Y + 1, 6.5, 180, 15);
            gf.life().surprise().setUpNow(level, p, new BlockPos(0, Y + 1, 0));
            check = () -> gf.life().surprise().cancel(level);
            return null;
        }
        if (id.equals("check_bunny_sit")) {
            // a pet bunny told to sit must stay put when you walk away
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            var r = net.minecraft.world.entity.EntityTypes.RABBIT.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (r == null) return "no rabbit";
            r.snapTo(3.5, Y + 1, 0.5, 0, 0);
            level.addFreshEntity(r);
            com.beckytidus.girlfriendmod.interaction.PetBunnies.adopt(r, p, "Mochi");
            com.beckytidus.girlfriendmod.interaction.PetBunnies.toggleStay(r, p);
            tp(server, p, -5.5, Y + 1, 5.5, 225, 20);
            check = () -> {
                GirlfriendMod.LOGGER.info("GF CHECK bunny_sit moved={} noAi={} {}", String.format("%.2f", Math.sqrt(r.distanceToSqr(3.5, Y + 1, 0.5))), r.isNoAi(),
                    r.distanceToSqr(3.5, Y + 1, 0.5) < 2.6 * 2.6 ? "PASS" : "FAIL");
                r.discard();
            };
            return null;
        }
        if (id.equals("talk_test")) {
            // a little conversation with her brain, written to the log
            GirlfriendMod.LOGGER.info("GF TALK lines loaded: {}", com.beckytidus.girlfriendmod.talk.Bank.size());
            for (String msg : new String[]{"hi baby", "how are you?", "what's your favorite color?", "blue", "i love pizza", "i found diamonds!", "i'm tired", "what do you know about me", "good night"}) {
                var reply = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).reply(msg, false);
                GirlfriendMod.LOGGER.info("GF TALK you: {} | her: {}", msg, reply.joined());
            }
            GirlfriendMod.LOGGER.info("GF TALK thought: {}", com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).thought(false).joined());
            GirlfriendMod.LOGGER.info("GF TALK text: {}", com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, p).thought(true).joined());
            return null; // (a talk, not a scene: nothing to act out)
        }
        com.beckytidus.girlfriendmod.interaction.Blackjack.leaveIfPlaying(p);
        if (id.startsWith("blackjack_")) {
            // the whole 3x2 table, then sit down with her in this role and deal one hand
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            Direction facing = Direction.SOUTH;
            BlockPos o = new BlockPos(0, Y + 1, 0);
            var table = com.beckytidus.girlfriendmod.registry.ItemRegistry.BLACKJACK_TABLE.defaultBlockState()
                .setValue(com.beckytidus.girlfriendmod.block.BlackjackTableBlock.FACING, facing);
            for (int part = 0; part < 6; part++)
                level.setBlockAndUpdate(com.beckytidus.girlfriendmod.block.BlackjackTableBlock.partPos(o, facing, part),
                    table.setValue(com.beckytidus.girlfriendmod.block.BlackjackTableBlock.PART, part));
            tp(server, p, 0.5, Y + 1, -1.5, 0, 20);
            gf.teleportTo(1.5, Y + 1, -1.5);
            com.beckytidus.girlfriendmod.interaction.Blackjack.testDeal(p, o, facing, id.substring("blackjack_".length()));
            if (id.equals("blackjack_beside")) {
                // when a round ends, "Play again" has to show up without pressing anything else
                String shown = com.beckytidus.girlfriendmod.interaction.Blackjack.testFinish(p);
                GirlfriendMod.LOGGER.info("GF CHECK blackjack_round_end table='{}' {}", shown, shown.startsWith("DONE") ? "PASS" : "FAIL");
            }
            return null;
        }
        if (id.startsWith("look_")) {
            // her hairstyles and costumes, standing in the open so the camera can circle her
            if (gf.getSession() != null) gf.getSession().stop(p);
            clear(level, false);
            lookApplied = true;
            if (id.startsWith("look_hair_")) {
                String h = id.substring("look_hair_".length());
                gf.wearTemporarily("", 0);
                gf.setHairDirect(h.contains("=") ? h : h + "=");
            } else if (id.startsWith("look_figure_")) {
                // her figure at the new max (300%) and at 150%, in her own bikini
                gf.setHairDirect("");
                gf.wearTemporarily(id.contains("_tee_") ? "tshirt:F4A6C8:FFFFFF:solid;skirt:1E1E22:FFFFFF:solid" : "", id.contains("_tee_") ? 2000 : 0);
                float f = id.endsWith("max") ? 3f : id.endsWith("mid") ? 1.5f : id.endsWith("off") ? 0f : 1f;
                gf.setBustSize(f);
                gf.setRearSize(f);
                gf.setHipsSize(f);
                gf.setWaistSize(f);
                gf.setThighSize(f);
                check = () -> {
                    gf.setBustSize(1f);
                    gf.setRearSize(1f);
                    gf.setHipsSize(1f);
                    gf.setWaistSize(1f);
                    gf.setThighSize(1f);
                };
            } else if (id.startsWith("look_wear_")) {
                // one clothing piece on its own, in its default colour
                gf.setHairDirect("");
                String piece = id.substring("look_wear_".length());
                var def = GirlfriendContent.clothing(piece);
                if (def == null) return "no such piece";
                String c = String.format("%06X", def.defaultColor & 0xFFFFFF);
                gf.wearTemporarily(piece + ":" + c + ":" + c + ":solid", 6000);
            } else {
                gf.setHairDirect("");
                var role = com.beckytidus.girlfriendmod.interaction.Roleplay.ROLES.get(id.substring("look_costume_".length()));
                if (role == null) return "no such costume";
                gf.wearTemporarily(role.outfit(), 6000);
            }
            gf.teleportTo(0.5, Y + 1, 0.5);
            gf.snapTo(0.5, Y + 1, 0.5, 0, 0);
            gf.setYHeadRot(0);
            gf.setYBodyRot(0);
            tp(server, p, -0.7, Y + 1, 0.5, 0, 0);
            return null;
        }
        if (id.equals("zone_highlight")) return zoneRoom(server, level, p);
        if (id.equals("photo_wall")) {
            // a photo spread over a 4 x 3 wall of frames, one piece in each (like map art)
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-4, Y + 1, -2, 4, Y + 5, -2)) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            for (int x = -2; x <= 1; x++) for (int y = 1; y <= 3; y++)
                level.setBlockAndUpdate(new BlockPos(x, Y + y, -1), com.beckytidus.girlfriendmod.registry.ItemRegistry.PHOTO_FRAME.defaultBlockState()
                    .setValue(com.beckytidus.girlfriendmod.block.PhotoFrameBlock.FACING, Direction.SOUTH));
            int n = com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity.spread(level, new BlockPos(0, Y + 2, -1), "Photos/scene-test.png");
            // looking at the wall (it faces south, you look north, your right is east): the top-left piece is at x=-2, top row
            boolean ok = n == 12;
            if (level.getBlockEntity(new BlockPos(-2, Y + 3, -1)) instanceof com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity tl)
                ok &= tl.tileW == 4 && tl.tileH == 3 && tl.tileX == 0 && tl.tileY == 0;
            else ok = false;
            if (level.getBlockEntity(new BlockPos(1, Y + 1, -1)) instanceof com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity br)
                ok &= br.tileX == 3 && br.tileY == 2;
            else ok = false;
            GirlfriendMod.LOGGER.info("GF CHECK photo_wall frames={} {}", n, ok ? "PASS" : "FAIL");
            tp(server, p, -0.5, Y + 1, 4.5, 180, -8);
            gf.teleportTo(3.5, Y + 1, 2.5);
            return null;
        }
        if (id.equals("photo_frame")) {
            clear(level, false);
            for (BlockPos q : BlockPos.betweenClosed(-3, Y + 1, -2, 3, Y + 4, -2)) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            BlockPos at = new BlockPos(0, Y + 2, -1);
            level.setBlockAndUpdate(at, com.beckytidus.girlfriendmod.registry.ItemRegistry.PHOTO_FRAME.defaultBlockState()
                .setValue(com.beckytidus.girlfriendmod.block.PhotoFrameBlock.FACING, Direction.SOUTH));
            if (level.getBlockEntity(at) instanceof com.beckytidus.girlfriendmod.block.PhotoFrameBlockEntity f) f.setPhoto("Photos/scene-test.png");
            tp(server, p, 0.5, Y + 1, 1.5, 180, 0);
            gf.teleportTo(1.5, Y + 1, 0.5);
            return null;
        }
        held = id.endsWith("_held");
        if (held) id = id.substring(0, id.length() - 5);
        boolean wide = id.endsWith("_2x3");
        String meal = id.startsWith("meal_") ? id.substring(5).replace("_2x3", "") : null;
        InteractionDef d = GirlfriendContent.interactions().get(meal != null ? "dinner" : wide ? id.substring(0, id.length() - 4) : id);
        if (d == null) return "no such scene";
        if (gf.getSession() != null) gf.getSession().stop(p);
        boolean water = id.contains("swim") || id.contains("pool") || id.equals("hot_spring");
        clear(level, water);
        cmd(server, "time set " + (id.contains("sunset") ? 11800 : 6000)); // daylight so the pictures are readable
        BlockPos center = new BlockPos(0, Y, 0);
        if (d.anchor != null && d.anchor.edge) {
            // the pool edge: stand on the rim beside the water
            tp(server, p, 0.5, Y + 1, 5.5, 180, 10);
            gf.teleportTo(1.5, Y + 1, 5.5);
        } else if (d.anchor != null) {
            net.minecraft.world.level.block.Block block = SmokeTest.anchorBlock(d.anchor.block);
            if (block == null) return "no block for " + d.anchor.block;
            BlockPos at;
            if (block instanceof com.beckytidus.girlfriendmod.block.HotSpringStoneBlock) {
                // a real hot spring: the stone on the bottom of the pool, water two deep above the floor
                at = new BlockPos(0, Y - 1, 0);
                level.setBlock(at, block.defaultBlockState(), 3);
            } else at = piece(level, p, block, center, 0);
            if (d.anchor.doubleBed) {
                Direction side = level.getBlockState(at).hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? level.getBlockState(at).getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise() : Direction.EAST;
                piece(level, p, block, center.relative(side), 0);
            }
            if (d.anchor.minLength > 1) {
                // a long table: a row of pieces (and a second row for the 2x3 version)
                for (int dz = 0; dz <= (wide ? 1 : 0); dz++) for (int dx = -(d.anchor.minLength / 2); dx <= d.anchor.minLength / 2; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    piece(level, p, block, center.offset(dx, 0, dz), 0);
                }
                // dining chairs on both long sides, facing the table
                net.minecraft.world.level.block.Block chair = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "dining_chair"));
                level.setBlockAndUpdate(center.offset(0, 1, wide ? 2 : 1), chair.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                level.setBlockAndUpdate(center.offset(0, 1, -1), chair.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // every piece faces the same way (the first one can pick up your old look direction)
            for (int dz = 0; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                BlockPos q = at.offset(dx, 0, dz);
                var st = level.getBlockState(q);
                if (st.is(block) && st.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && !st.hasProperty(BlockStateProperties.BED_PART)
                    && !(block instanceof com.beckytidus.girlfriendmod.block.HammockBlock))
                    level.setBlockAndUpdate(q, st.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            }
            tp(server, p, at.getX() + 0.5, at.getY(), at.getZ() + 3.5, 180, 10);
            if (d.anchor.doubleBed && com.beckytidus.girlfriendmod.interaction.InteractionSession.findFurniture(p, d.anchor) == null) {
                // the partner piece didn't line up: try the other side
                Direction side = level.getBlockState(at).hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    ? level.getBlockState(at).getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise() : Direction.WEST;
                piece(level, p, block, center.relative(side), 0);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                tp(server, p, at.getX() + 0.5, at.getY(), at.getZ() + 2.5, 180, 10);
                GirlfriendMod.LOGGER.info("GF SCENE SHOTS {}: second piece on the other side -> {}", id,
                    com.beckytidus.girlfriendmod.interaction.InteractionSession.findFurniture(p, d.anchor) == null ? "still no pair" : "ok");
            }
            if (d.anchor.minDepth > 1) {
                // a 2x2 square: a second row behind the pair (toward where your heads go)
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos q = at.offset(dx, 0, 0);
                    var st = level.getBlockState(q);
                    if (st.is(block)) level.setBlockAndUpdate(q.north(), st);
                }
                GirlfriendMod.LOGGER.info("GF SCENE SHOTS {}: 2x2 -> {}", id,
                    com.beckytidus.girlfriendmod.interaction.InteractionSession.findFurniture(p, d.anchor) == null ? "no square" : "ok");
            }
            gf.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() + 2.5);
        } else if (d.needsWater) {
            tp(server, p, 0.5, Y, 0.5, 180, 10);
            gf.teleportTo(0.5, Y, -0.5);
        } else {
            tp(server, p, 0.5, Y + 1, 0.5, 180, 10);
            gf.teleportTo(0.5, Y + 1, -0.5);
        }
        gf.setRelationshipLevel(100);
        gf.setMoodLevel(100);
        if (meal != null) {
            com.beckytidus.girlfriendmod.interaction.Meals.cookNow(gf, p, com.beckytidus.girlfriendmod.interaction.Meals.Kind.valueOf(meal.toUpperCase(java.util.Locale.ROOT)), true);
        }
        String why = gf.startInteraction(p, d, true);
        if (why != null) for (BlockPos q : BlockPos.betweenClosed(-2, Y + 1, -2, 2, Y + 1, 2)) {
            var st = level.getBlockState(q);
            if (!st.isAir()) GirlfriendMod.LOGGER.info("GF SCENE SHOTS {}:   {} {} (you at {})", id, q.toShortString(), st, p.blockPosition().toShortString());
        }
        GirlfriendMod.LOGGER.info("GF SCENE SHOTS {}: {}", id, why == null ? "started" : why);
        return why;
    }

    /** Places one piece like a player would; beds get both halves, facing south. */
    private static BlockPos piece(ServerLevel level, ServerPlayer p, net.minecraft.world.level.block.Block block, BlockPos floor, int turn) {
        if (block instanceof net.minecraft.world.level.block.BedBlock) {
            BlockPos foot = floor.above();
            var st = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
            level.setBlock(foot, st.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
            level.setBlock(foot.south(), st.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
            return foot;
        }
        return SmokeTest.place(level, p, block, floor, turn);
    }

    /** A glass-roofed room; she gets a work area inside it and you hold the Area Brush, so the highlight shows. */
    private static String zoneRoom(MinecraftServer server, ServerLevel level, ServerPlayer p) {
        clear(level, false);
        for (BlockPos q : BlockPos.betweenClosed(-6, Y + 1, -6, 6, Y + 4, 6)) {
            boolean wall = Math.abs(q.getX()) == 6 || Math.abs(q.getZ()) == 6;
            boolean roof = q.getY() == Y + 4;
            boolean door = q.getZ() == 6 && q.getX() == 0 && q.getY() < Y + 3;
            if (roof) level.setBlock(q, Blocks.GLASS.defaultBlockState(), 2);
            else if (wall && !door) level.setBlock(q, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        }
        gf.loadZone(com.beckytidus.girlfriendmod.zone.ZoneTools.circle(new BlockPos(0, Y + 1, 0), 4), level.dimension().toString(), 0);
        tp(server, p, 0.5, Y + 1, 3.5, 180, 30);
        gf.teleportTo(1.5, Y + 1, 0.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.AREA_BRUSH));
        return null;
    }

    private static void cmd(MinecraftServer server, String c) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
    }

    private static void tp(MinecraftServer server, ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
            "tp " + p.getScoreboardName() + " " + x + " " + y + " " + z + " " + yaw + " " + pitch);
    }

    private static boolean held;

    /** Holding Shift in love-meter scenes (for the "_held" pictures). */
    public static void ping(MinecraftServer server) {
        if (held && gf != null && gf.getSession() != null) gf.getSession().love(player(server), "1");
    }

    /** Runs (and logs "GF CHECK ...") when the scene ends, after its pictures. */
    private static Runnable check;

    public static void stop(MinecraftServer server) {
        held = false;
        if (check != null) {
            try {
                check.run();
            } catch (RuntimeException e) {
                GirlfriendMod.LOGGER.warn("GF CHECK crashed", e);
            }
            check = null;
        }
        if (gf != null && gf.getSession() != null) gf.getSession().stop(player(server));
        player(server).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
}
