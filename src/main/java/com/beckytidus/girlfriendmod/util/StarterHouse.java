package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.GirlFriendSummonerItem;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The user's house ("House for my Wife"), ported from Bedrock. In a brand-new world it is built once around
 * where you first spawn, you start on the front porch and she is waiting inside. /girlfriend house builds another.
 */
public final class StarterHouse {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "wife_house");
    /** Size of the template and the spots inside it (template coordinates). */
    private static final int SX = 64, SY = 35, SZ = 64;
    /** Grass level in the template: this row sits on the world's surface. */
    private static final int GROUND = 2;
    private static final BlockPos PORCH = new BlockPos(25, 8, 3);
    private static final BlockPos INSIDE = new BlockPos(20, 8, 25);
    public static final BlockPos DOOR = new BlockPos(25, 9, 6);
    private static final String FLAG = "girlfriend-mod-house.txt";

    private StarterHouse() {
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            Later.run(40, () -> maybeBuild(server, player));
        });
    }

    private static Path flag(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve(FLAG);
    }

    private static void maybeBuild(MinecraftServer server, ServerPlayer player) {
        if (!ModSettings.starterHouse || player.isRemoved() || System.getProperty("fabric.client.gametest") != null) return;
        if (!(player.level() instanceof ServerLevel level) || level != server.overworld()) return;
        Path f = flag(server);
        if (Files.exists(f)) return;
        // only brand-new worlds: never drop a house into a world you've already been playing
        if (level.getGameTime() > 20 * 60 * 5) {
            writeFlag(f, "skipped: world was not new");
            return;
        }
        writeFlag(f, "building");
        BlockPos spot = findSpot(level, player.blockPosition());
        BlockPos origin = build(level, spot);
        if (origin == null) return;
        writeFlag(f, "built at " + origin.toShortString());
        moveIn(server, level, player, origin);
        // a superflat world: offer a whole city too (one click, wherever you're standing)
        if (level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource)
            Later.run(200, () -> player.sendSystemMessage(GirlfriendText.info("Flat world! Want a city? Walk out somewhere open and click ")
                .append(net.minecraft.network.chat.Component.literal("[Build a city here]").withStyle(st -> st.withColor(0xFF7EB6).withUnderlined(true)
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent.SuggestCommand("/girlfriend city 4"))
                    .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(net.minecraft.network.chat.Component.literal("Puts /girlfriend city 4 in your chat: press Enter where you want it")))))));
    }

    private static void writeFlag(Path f, String text) {
        try {
            Files.writeString(f, text);
        } catch (Exception e) {
            GirlfriendMod.LOGGER.warn("Couldn't write the house flag: {}", e.toString());
        }
    }

    /**
     * A flat grassland (or an oak forest if there's no flat plains nearby) for the house, checked from the
     * world generator without loading chunks. Falls back to {@code start}.
     */
    public static BlockPos findSpot(ServerLevel level, BlockPos start) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        BlockPos best = null, bestForest = null;
        int bestSpread = Integer.MAX_VALUE, bestForestSpread = Integer.MAX_VALUE;
        int sea = level.getSeaLevel();
        long started = System.currentTimeMillis();
        for (int ring = 0; ring <= 24 && System.currentTimeMillis() - started < 8000; ring++) {
            for (int dx = -ring; dx <= ring; dx++) for (int dz = -ring; dz <= ring; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                int ox = start.getX() + dx * 64 - PORCH.getX(), oz = start.getZ() + dz * 64 - PORCH.getZ();
                int kind = -1, min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
                boolean ok = true;
                for (int a = 0; a < 5 && ok; a++) for (int b = 0; b < 5 && ok; b++) {
                    int x = ox + 2 + a * (SX - 4) / 4, z = oz + 2 + b * (SZ - 4) / 4;
                    int h = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, rs);
                    Holder<Biome> bio = level.getUncachedNoiseBiome(x >> 2, h >> 2, z >> 2);
                    int k = bio.is(Biomes.PLAINS) || bio.is(Biomes.SUNFLOWER_PLAINS) || bio.is(Biomes.MEADOW) ? 0
                        : bio.is(Biomes.FOREST) || bio.is(Biomes.FLOWER_FOREST) ? 1 : -1;
                    if (k < 0 || h <= sea) ok = false;
                    kind = Math.max(kind, k);
                    min = Math.min(min, h);
                    max = Math.max(max, h);
                }
                if (!ok) continue;
                int spread = max - min;
                BlockPos at = new BlockPos(start.getX() + dx * 64, max, start.getZ() + dz * 64);
                if (kind == 0 && spread < bestSpread) {
                    best = at;
                    bestSpread = spread;
                } else if (kind == 1 && spread < bestForestSpread) {
                    bestForest = at;
                    bestForestSpread = spread;
                }
            }
            if (best != null && bestSpread <= 3) break;              // flat grassland: good enough
        }
        BlockPos pick = best != null && bestSpread <= 8 ? best : bestForest != null && bestForestSpread < bestSpread ? bestForest : best;
        GirlfriendMod.LOGGER.info("House spot: {} (plains spread {}, forest spread {})", pick == null ? "none, using spawn" : pick.toShortString(), bestSpread, bestForestSpread);
        return pick == null ? start : pick;
    }

    /** Builds the house so the porch lands near {@code near}; returns the template's corner, or null. */
    public static BlockPos build(ServerLevel level, BlockPos near) {
        Optional<StructureTemplate> t = level.getServer().getStructureTemplateManager().get(ID);
        if (t.isEmpty()) {
            GirlfriendMod.LOGGER.error("House template {} is missing", ID);
            return null;
        }
        int ox = near.getX() - PORCH.getX(), oz = near.getZ() - PORCH.getZ();
        // sit the house on the typical ground height under it, not on a single tree or dip
        int[] hs = new int[25];
        int i = 0;
        for (int a = 0; a < 5; a++) for (int b = 0; b < 5; b++) {
            int x = ox + 4 + a * (SX - 8) / 4, z = oz + 4 + b * (SZ - 8) / 4;
            level.getChunk(x >> 4, z >> 4);
            hs[i++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        }
        java.util.Arrays.sort(hs);
        int surface = Math.max(level.getSeaLevel(), hs[12]);
        BlockPos origin = new BlockPos(ox, surface - 1 - GROUND, oz);

        for (int cx = ox >> 4; cx <= (ox + SX - 1) >> 4; cx++)
            for (int cz = oz >> 4; cz <= (oz + SZ - 1) >> 4; cz++) level.getChunk(cx, cz);

        // clear hills and trees above the house's box, then build it
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < SX; x++) for (int z = 0; z < SZ; z++) {
            for (int y = SY; y < SY + 40; y++) {
                BlockPos p = origin.offset(x, y, z);
                if (!level.getBlockState(p).isAir()) level.setBlock(p, air, 2);
            }
        }
        t.get().placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);

        // fill under the edges so it never floats over a slope or a cave
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int x = 0; x < SX; x++) for (int z = 0; z < SZ; z++) {
            for (int d = 1; d <= 24; d++) {
                BlockPos p = origin.offset(x, -d, z);
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && s.getFluidState().isEmpty()) break;
                level.setBlock(p, dirt, 2);
            }
        }
        if (!level.getBlockState(origin.offset(DOOR)).is(Blocks.OAK_DOOR)) {
            GirlfriendMod.LOGGER.warn("House placed at {} but the front door isn't where expected", origin.toShortString());
        }
        GirlfriendMod.LOGGER.info("Built the starter house at {}", origin.toShortString());
        return origin;
    }

    /** Porch for you, the living room for her, and your spawn on the porch. */
    public static void moveIn(MinecraftServer server, ServerLevel level, ServerPlayer player, BlockPos origin) {
        BlockPos porch = origin.offset(PORCH), inside = origin.offset(INSIDE);
        String n = player.getScoreboardName();
        cmd(server, "tp " + n + " " + (porch.getX() + 0.5) + " " + porch.getY() + " " + (porch.getZ() + 0.5) + " 0 0");
        cmd(server, "setworldspawn " + porch.getX() + " " + porch.getY() + " " + porch.getZ());
        cmd(server, "spawnpoint " + n + " " + porch.getX() + " " + porch.getY() + " " + porch.getZ());
        boolean hasOne = !level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(256),
                g -> player.getUUID().equals(g.getOwnerUUID())).isEmpty();
        if (hasOne) return;
        Later.run(10, () -> {
            GirlFriendEntity gf = GirlFriendSummonerItem.summon(level, player);
            gf.snapTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5, 180, 0);
        });
    }

    private static void cmd(MinecraftServer server, String command) {
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.warn("house command '{}' failed: {}", command, e.toString());
        }
    }
}
