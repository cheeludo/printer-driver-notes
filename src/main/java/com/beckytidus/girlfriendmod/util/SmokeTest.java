package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.zone.ZoneTools;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Startup test, run by the build on a real dedicated server (env GF_SMOKE_TEST=1, then =2 on the same world).
 * Phase 1 spawns girlfriends, gives them every job, dresses them in every piece, runs every interaction,
 * cycles day/night and weather, then saves. Phase 2 loads them back and lets them live a while.
 * Any crash, or a log line saying it failed, fails the build.
 */
public final class SmokeTest {
    private static final String PHASE = System.getenv("GF_SMOKE_TEST");
    private static int tick;
    private static final List<GirlFriendEntity> GFS = new ArrayList<>();
    private static List<InteractionDef> scenes;
    private static int sceneIndex;

    private SmokeTest() {
    }

    public static void register() {
        if (PHASE == null || PHASE.isBlank()) return;
        GirlfriendMod.LOGGER.info("GF SMOKE TEST phase {} armed", PHASE);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> cmd(server, "gamerule doDaylightCycle true"));
        ServerTickEvents.END_SERVER_TICK.register(SmokeTest::tick);
    }

    private static void cmd(MinecraftServer server, String command) {
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.warn("smoke test command '{}' failed: {}", command, e.toString());
        }
    }

    private static void tick(MinecraftServer server) {
        tick++;
        ServerLevel level = server.overworld();
        if (tick == 20) {
            for (int x = -2; x <= 7; x++) for (int z = -2; z <= 6; z++) level.setChunkForced(x, z, true);
        }
        if (PHASE.equals("world")) {
            testWorld(server, level);
            return;
        }
        if (PHASE.equals("1")) phase1(server, level);
        else phase2(server, level);
    }

    private static BlockPos ground(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private static final int SCENE_TICKS = 100;
    private static List<InteractionDef> furnitureScenes;
    private static int furnitureIndex;
    private static int furnitureTick = Integer.MAX_VALUE, furnitureScenesStart = Integer.MAX_VALUE, saveTick = Integer.MAX_VALUE;
    private static final List<BlockPos> PLACED = new ArrayList<>();

    private static void phase1(MinecraftServer server, ServerLevel level) {
        if (tick == 60) {
            setUp(server, level);
            furnitureTick = 120 + SCENE_TICKS * (scenes.size() + 1);
            furnitureScenesStart = furnitureTick + 60;
            saveTick = furnitureScenesStart + SCENE_TICKS * (furnitureScenes.size() + 1);
        }
        if (tick > 60 && tick % 300 == 0) {
            String[] times = {"0", "1000", "6000", "12000", "13000", "18000", "23000"};
            cmd(server, "time set " + times[Math.floorMod(tick / 300, times.length)]);
            cmd(server, "weather " + new String[]{"clear", "rain", "thunder"}[Math.floorMod(tick / 300, 3)]);
        }
        if (tick == 90) {
            BlockPos at = StarterHouse.build(level, StarterHouse.findSpot(level, new BlockPos(400, 64, 400)));
            if (at == null) fail(server, "the starter house didn't build");
            else if (!level.getBlockState(at.offset(StarterHouse.DOOR)).is(net.minecraft.world.level.block.Blocks.OAK_DOOR)) fail(server, "the starter house's front door is missing");
            else GirlfriendMod.LOGGER.info("GF SMOKE TEST built the starter house at {}", at.toShortString());
        }
        if (tick > 100 && tick < furnitureTick && tick % SCENE_TICKS == 0) nextScene(level);
        if (tick == furnitureTick) useAllFurniture(level);
        if (tick == furnitureTick + 30) {
            for (BlockPos p : PLACED) level.destroyBlock(p, true);
            GirlfriendMod.LOGGER.info("GF SMOKE TEST broke {} furniture blocks", PLACED.size());
        }
        if (tick >= furnitureScenesStart && tick < saveTick && (tick - furnitureScenesStart) % SCENE_TICKS == 0) nextFurnitureScene(level);
        if (tick == saveTick) {
            for (GirlFriendEntity g : GFS) if (g.isAlive()) g.life().diary("smoke test memory " + tick);
            cmd(server, "save-all flush");
        }
        if (tick == saveTick + 100) pass(server, 1, "girlfriends alive: " + GFS.stream().filter(GirlFriendEntity::isAlive).count());
    }

    /** Places every furniture block the mod adds (the way a player would), right-clicks it, then breaks it later. */
    private static void useAllFurniture(ServerLevel level) {
        if (!(GFS.get(2).getOwner() instanceof net.minecraft.server.level.ServerPlayer owner)) return;
        int i = 0;
        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(GirlfriendMod.MOD_ID)) continue;
            BlockPos floor = ground(level, -30 + (i % 16) * 5, 50 + (i / 16) * 5).below();
            i++;
            try {
                BlockPos at = place(level, owner, block, floor, i % 4);
                if (at == null) {
                    GirlfriendMod.LOGGER.info("GF SMOKE TEST {} has no item to place it with", id);
                    continue;
                }
                PLACED.add(at);
                owner.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5, 180, 0);
                owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
                level.getBlockState(at).useWithoutItem(level, owner, hit);
                level.getBlockState(at).useWithoutItem(level, owner, hit); // twice: toggles back (doors, lamps, curtains...)
            } catch (RuntimeException e) {
                GirlfriendMod.LOGGER.error("GF SMOKE TEST furniture {} threw", id, e);
                throw e;
            }
        }
        GirlfriendMod.LOGGER.info("GF SMOKE TEST placed and used {} furniture blocks", i);
    }

    /** Places a block on top of {@code floor} with its item, facing one of 4 ways; returns where it went (null if it has no item). */
    public static BlockPos place(ServerLevel level, net.minecraft.server.level.ServerPlayer owner, net.minecraft.world.level.block.Block block, BlockPos floor, int turn) {
        if (!(block.asItem() instanceof net.minecraft.world.item.BlockItem item)) return null;
        owner.snapTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5 + 2, turn * 90f, 30);
        owner.setYRot(turn * 90f);
        owner.setYHeadRot(turn * 90f);
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(item));
        net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(floor).add(0, 0.5, 0), net.minecraft.core.Direction.UP, floor, false);
        item.useOn(new net.minecraft.world.item.context.UseOnContext(owner, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        BlockPos at = floor.above();
        if (!level.getBlockState(at).is(block)) level.setBlockAndUpdate(at, block.defaultBlockState()); // couldn't place it like a player: just set it
        return at;
    }

    /** Runs each furniture interaction on its own freshly placed furniture. */
    private static void nextFurnitureScene(ServerLevel level) {
        GirlFriendEntity g = GFS.get(2);
        if (!g.isAlive() || !(g.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner)) return;
        if (g.getSession() != null) g.getSession().stop(owner);
        if (furnitureIndex >= furnitureScenes.size()) return;
        InteractionDef d = furnitureScenes.get(furnitureIndex);
        BlockPos floor = ground(level, 52 + (furnitureIndex % 7) * 8, -28 + (furnitureIndex / 7) * 8).below();
        furnitureIndex++;
        if (d.anchor.edge) {
            GirlfriendMod.LOGGER.info("GF SMOKE TEST furniture scene {}: needs a pool edge, skipped here (scene shots cover it)", d.id);
            return;
        }
        net.minecraft.world.level.block.Block block = anchorBlock(d.anchor.block);
        if (block == null) {
            GirlfriendMod.LOGGER.error("GF SMOKE TEST scene {}: no block matches its anchor '{}'", d.id, d.anchor.block);
            return;
        }
        // clear a little room so tall furniture fits
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 1, -3), floor.offset(3, 4, 3))) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
        BlockPos at = place(level, owner, block, floor, 0);
        if (d.anchor.doubleBed) place(level, owner, block, floor.relative(level.getBlockState(at).hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
            ? level.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getClockWise() : net.minecraft.core.Direction.EAST), 0);
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        owner.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 2.5, 180, 0);
        g.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() + 2.5);
        try {
            g.setRelationshipLevel(100);
            g.setMoodLevel(100);
            String why = g.startInteraction(owner, d, true);
            GirlfriendMod.LOGGER.info("GF SMOKE TEST furniture scene {} on {}: {}", d.id, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block), why == null ? "started" : why);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.error("GF SMOKE TEST furniture scene {} threw", d.id, e);
            throw e;
        }
    }

    public static net.minecraft.world.level.block.Block anchorBlock(String spec) {
        boolean tag = spec.startsWith("#");
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(tag ? spec.substring(1) : spec);
        if (id == null) return null;
        if (!tag) return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id);
        net.minecraft.world.level.block.Block fallback = null;
        for (net.minecraft.world.level.block.Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (!b.defaultBlockState().is(key)) continue;
            if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(GirlfriendMod.MOD_ID)) return b; // prefer the mod's own furniture
            if (fallback == null) fallback = b;
        }
        return fallback;
    }

    private static void setUp(MinecraftServer server, ServerLevel level) {
        BlockPos c = ground(level, 0, 0);
        FakePlayer owner = FakePlayer.get(level);
        owner.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);

        // a little homestead for the jobs: chests, crops, a tree, animals
        level.setBlockAndUpdate(c.offset(3, 0, 3), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(c.offset(4, 0, 3), Blocks.CHEST.defaultBlockState());
        for (int x = -6; x <= -3; x++) for (int z = 2; z <= 5; z++) {
            level.setBlockAndUpdate(new BlockPos(x, c.getY() - 1, z), Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, c.getY(), z), Blocks.WHEAT.defaultBlockState());
        }
        level.setBlockAndUpdate(new BlockPos(-4, c.getY() - 1, 6), Blocks.WATER.defaultBlockState());
        for (int y = 0; y < 5; y++) level.setBlockAndUpdate(c.offset(6, y, -6), Blocks.OAK_LOG.defaultBlockState());
        for (BlockPos p : BlockPos.betweenClosed(c.offset(4, 3, -8), c.offset(8, 5, -4))) {
            if (level.getBlockState(p).isAir()) level.setBlockAndUpdate(p, Blocks.OAK_LEAVES.defaultBlockState());
        }
        cmd(server, "summon cow 2 " + c.getY() + " -3");
        cmd(server, "summon sheep -2 " + c.getY() + " -3");
        cmd(server, "summon chicken 0 " + c.getY() + " -5");

        int jobs = GirlFriendEntity.ZONE_JOBS.length;
        for (int i = 0; i < jobs + 2; i++) {
            BlockPos at = ground(level, (i % 4) * 3 - 5, (i / 4) * 3 - 5);
            GirlFriendEntity g = new GirlFriendEntity(EntityRegistry.GIRLFRIEND, level);
            g.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            if (i != jobs + 1) g.setOwner(owner); // the last one has no owner
            g.setPlayerCustomName("Test" + i);
            level.addFreshEntity(g);
            if (i < jobs) {
                g.loadZone(ZoneTools.circle(c, 10), level.dimension().toString(), i);
            }
            for (int m = 0; m < i % 3; m++) g.cycleGatherMode();
            GFS.add(g);
        }
        // one stuck in a wall
        GirlFriendEntity stuck = GFS.get(0);
        BlockPos sp = stuck.blockPosition();
        level.setBlockAndUpdate(sp, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(sp.above(), Blocks.STONE.defaultBlockState());

        // dress one of them in every piece in the wardrobe, then save and wear outfits
        GirlFriendEntity model = GFS.get(1);
        int n = 0;
        for (ClothingDef d : GirlfriendContent.clothes().values()) {
            if (!d.inWardrobe()) continue;
            model.dress(d.slotIndex(), new Clothing.Piece(d.id, d.defaultColor, 0xFFFFFF, Clothing.PATTERNS.get(n % Clothing.PATTERNS.size())));
            model.dress(6 + n % 3, new Clothing.Piece(d.id, d.defaultColor, 0x000000, "solid"));
            n++;
        }
        for (int i = 0; i < 90; i++) model.saveOutfit("Test outfit " + i, GirlFriendEntity.Outfit.TIMES.get(i % 4));
        model.editOutfit(3, "rename", "Renamed|with~bad@chars");
        model.editOutfit(4, "time", "morning");
        model.editOutfit(5, "update", "");
        model.editOutfit(6, "delete", "");
        model.dress(0, null);
        model.wearOutfit(0);
        model.wearOutfit(10);
        model.wearOutfit(500);
        GirlfriendMod.LOGGER.info("GF SMOKE TEST outfits saved: {} (limit {}), date pick {}", model.outfitList().size(), GirlFriendEntity.MAX_OUTFITS, model.pickOutfit("date", ""));
        // a big diary, to check saving stays under the limits
        for (int i = 0; i < 400; i++) model.life().diary("A long, long memory number " + i + " about a lovely day together by the lake, with cake.");
        for (int i = 0; i < 300; i++) model.addRelationship(3);
        GirlfriendMod.LOGGER.info("GF SMOKE TEST set up {} girlfriends, dressed in {} pieces, relationship now {}", GFS.size(), n, model.getRelationshipLevel());

        scenes = new ArrayList<>();
        furnitureScenes = new ArrayList<>();
        for (InteractionDef d : GirlfriendContent.interactions().values()) (d.anchor == null ? scenes : furnitureScenes).add(d);
        GirlfriendMod.LOGGER.info("GF SMOKE TEST will run {} scenes and {} furniture scenes", scenes.size(), furnitureScenes.size());
    }

    /** Runs each (non-furniture) interaction with the fake owner for a few seconds. */
    private static void nextScene(ServerLevel level) {
        if (scenes == null || GFS.size() < 3) return;
        GirlFriendEntity g = GFS.get(2);
        if (!g.isAlive() || !(g.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner)) return;
        if (g.getSession() != null) g.getSession().stop(owner);
        if (sceneIndex >= scenes.size()) return;
        InteractionDef d = scenes.get(sceneIndex++);
        try {
            g.setRelationshipLevel(100);
            g.setMoodLevel(100);
            String why = g.startInteraction(owner, d, true);
            GirlfriendMod.LOGGER.info("GF SMOKE TEST scene {}: {}", d.id, why == null ? "started" : why);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.error("GF SMOKE TEST scene {} threw", d.id, e);
            throw e;
        }
    }

    private static void phase2(MinecraftServer server, ServerLevel level) {
        if (tick == 300) {
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) if (e instanceof GirlFriendEntity g) GFS.add(g);
            GirlfriendMod.LOGGER.info("GF SMOKE TEST loaded {} girlfriends back", GFS.size());
            if (GFS.size() < 5) fail(server, "only " + GFS.size() + " girlfriends came back after saving");
        }
        if (tick > 300 && tick % 300 == 0) cmd(server, "time add 6000");
        if (tick == 1500) {
            cmd(server, "save-all flush");
        }
        if (tick == 1600) pass(server, 2, "girlfriends: " + GFS.stream().filter(GirlFriendEntity::isAlive).count());
    }

    /** GF_SMOKE_TEST=world: build the ready-made test world, save it and stop. */
    private static void testWorld(MinecraftServer server, ServerLevel level) {
        if (tick == 60) {
            FakePlayer builder = FakePlayer.get(level);
            BlockPos o = new BlockPos(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0), 0);
            BlockPos stand = TestWorld.build(level, builder, o);
            cmd(server, "setworldspawn " + stand.getX() + " " + stand.getY() + " " + (stand.getZ() - 8));
            cmd(server, "gamerule keepInventory true");
            cmd(server, "gamerule doMobSpawning false");
            cmd(server, "time set 1000");
        }
        if (tick == 160) cmd(server, "save-all flush");
        if (tick == 260) {
            GirlfriendMod.LOGGER.info("GF TEST WORLD DONE");
            server.halt(false);
        }
    }

    private static void pass(MinecraftServer server, int phase, String info) {
        long n = Math.max(1, GirlFriendEntity.perfTicks);
        GirlfriendMod.LOGGER.info("GF PERF her ticks={} avg={}us max={}ms", GirlFriendEntity.perfTicks, GirlFriendEntity.perfNanos / n / 1000,
            String.format(java.util.Locale.ROOT, "%.2f", GirlFriendEntity.perfMaxNanos / 1e6));
        GirlfriendMod.LOGGER.info("GF SMOKE TEST PHASE {} PASSED ({})", phase, info);
        server.halt(false);
    }

    private static void fail(MinecraftServer server, String why) {
        GirlfriendMod.LOGGER.error("GF SMOKE TEST FAILED: {}", why);
        server.halt(false);
    }
}
