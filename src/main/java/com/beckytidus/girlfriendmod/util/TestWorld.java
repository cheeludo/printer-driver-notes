package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * A test playground: a big room with every piece of furniture, the pool and blackjack tables, a hot spring, a swimming
 * pool, a ripe farm and chests full of things to try. Built by "/girlfriend testworld" (around you) or ready-made as a
 * world save by the build.
 */
public final class TestWorld {
    private TestWorld() {
    }

    private static final int W = 66, D = 40, H = 7;

    /** Builds it with its south-west corner at {@code o} (o is the floor level). Returns where to stand. */
    public static BlockPos build(ServerLevel level, ServerPlayer player, BlockPos o) {
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        // clear and floor the whole area (room + yard)
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-2, -4, -24), o.offset(W + 2, H + 3, D + 2))) {
            int y = p.getY() - o.getY();
            level.setBlock(p, y < -1 ? Blocks.DIRT.defaultBlockState() : y == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        // the room: wood floor, plank walls with windows, a roof with lights
        for (int x = 0; x <= W; x++) {
            for (int z = 0; z <= D; z++) {
                level.setBlock(o.offset(x, -1, z), Blocks.OAK_PLANKS.defaultBlockState(), 2);
                boolean edge = x == 0 || z == 0 || x == W || z == D;
                if (edge) for (int y = 0; y < H; y++) {
                    boolean window = y >= 2 && y <= 3 && (x + z) % 4 != 0;
                    boolean door = z == 0 && x >= W / 2 - 1 && x <= W / 2 + 1 && y < 3;
                    level.setBlock(o.offset(x, y, z), door ? Blocks.AIR.defaultBlockState() : window ? Blocks.GLASS.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState(), 2);
                }
                level.setBlock(o.offset(x, H, z), (x % 6 == 3 && z % 6 == 3) ? Blocks.GLOWSTONE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
        }
        // every piece of furniture, in rows
        List<Block> big = List.of(ItemRegistry.POOL_TABLE, ItemRegistry.BLACKJACK_TABLE);
        int i = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(GirlfriendMod.MOD_ID) || big.contains(block) || id.getPath().equals("hot_spring_stone")) continue;
            if (!(block.asItem() instanceof net.minecraft.world.item.BlockItem)) continue;
            int col = i % 12, row = i / 12;
            i++;
            BlockPos floor = o.offset(4 + col * 5, -1, 4 + row * 5);
            try {
                SmokeTest.place(level, player, block, floor, 2);
            } catch (RuntimeException e) {
                GirlfriendMod.LOGGER.warn("[test world] couldn't place {}: {}", id, e.toString());
            }
        }
        // the game corner: pool table and blackjack table
        try {
            SmokeTest.place(level, player, ItemRegistry.POOL_TABLE, o.offset(10, -1, D - 10), 0);
            SmokeTest.place(level, player, ItemRegistry.BLACKJACK_TABLE, o.offset(30, -1, D - 6), 0);
        } catch (RuntimeException e) {
            GirlfriendMod.LOGGER.warn("[test world] couldn't place a game table: {}", e.toString());
        }
        // outside, south: a hot spring (2 deep, the stone at the bottom), a swimming pool and a ripe farm
        BlockPos spring = o.offset(6, -1, -12);
        for (BlockPos p : BlockPos.betweenClosed(spring.offset(-3, -3, -3), spring.offset(3, 0, 3))) {
            boolean rim = Math.abs(p.getX() - spring.getX()) == 3 || Math.abs(p.getZ() - spring.getZ()) == 3 || p.getY() == spring.getY() - 3;
            level.setBlock(p, rim ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
        }
        level.setBlock(spring.offset(0, -2, 0), BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "hot_spring_stone")).defaultBlockState(), 2);
        BlockPos pool = o.offset(22, -1, -14);
        for (BlockPos p : BlockPos.betweenClosed(pool.offset(-5, -4, -5), pool.offset(5, 0, 5))) {
            boolean rim = Math.abs(p.getX() - pool.getX()) == 5 || Math.abs(p.getZ() - pool.getZ()) == 5 || p.getY() == pool.getY() - 4;
            level.setBlock(p, rim ? Blocks.QUARTZ_BLOCK.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
        }
        BlockPos farm = o.offset(44, -1, -14);
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                BlockPos p = farm.offset(x, 0, z);
                if (x == 0 && z == 0) {
                    level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
                    continue;
                }
                level.setBlock(p, Blocks.FARMLAND.defaultBlockState(), 2);
                Block c = crops[Math.floorMod(x + 4, crops.length)];
                BlockState st = c.defaultBlockState();
                if (c instanceof CropBlock cb) st = cb.getStateForAge(cb.getMaxAge());
                level.setBlock(p.above(), st, 2);
            }
        }
        int kitSize = kitChests(level, o.offset(W / 2 - 3, 0, 2));
        player.snapTo(px, py, pz);
        GirlfriendMod.LOGGER.info("[test world] built: {} furniture pieces, pool + blackjack tables, hot spring, pool, farm, {} kit items", i, kitSize);
        return o.offset(W / 2, 0, 4);
    }

    /** Up to 4 chests in a row going east from {@code chestAt}, filled with everything to try. Returns how many items. */
    public static int kitChests(ServerLevel level, BlockPos chestAt) {
        List<ItemStack> kit = new ArrayList<>(List.of(
            new ItemStack(ItemRegistry.POOL_CUE), new ItemStack(ItemRegistry.SPEAKER_CABLE), new ItemStack(ItemRegistry.CAR_KEYS), new ItemStack(ItemRegistry.SPORTS_CAR_KEYS), new ItemStack(ItemRegistry.MUSCLE_CAR_KEYS), new ItemStack(ItemRegistry.FIGHTER_JET), new ItemStack(ItemRegistry.HELICOPTER), new ItemStack(ItemRegistry.VAN_KEYS), new ItemStack(ItemRegistry.SEMI_KEYS), new ItemStack(ItemRegistry.TRACTOR_KEYS), new ItemStack(ItemRegistry.VAN_UPGRADE, 3), new ItemStack(ItemRegistry.CASINO_CHIP, 64), new ItemStack(Items.TOTEM_OF_UNDYING, 8), new ItemStack(Items.DIAMOND, 32), new ItemStack(Items.EMERALD, 64),
            new ItemStack(Items.POPPY, 32), new ItemStack(Items.ROSE_BUSH, 8), new ItemStack(Items.COOKIE, 32), new ItemStack(Items.CAKE, 2),
            new ItemStack(Items.WHEAT, 32), new ItemStack(Items.EGG, 16), new ItemStack(Items.BEEF, 16), new ItemStack(Items.MILK_BUCKET),
            new ItemStack(Items.NAME_TAG, 2), new ItemStack(Items.GOLD_INGOT, 16), new ItemStack(Items.WRITABLE_BOOK, 2),
            new ItemStack(ItemRegistry.BEACH_HOUSE_BLUEPRINT), new ItemStack(ItemRegistry.BUILDING_CHALK), new ItemStack(ItemRegistry.HEART_LOCKET),
            new ItemStack(ItemRegistry.CAMERA), new ItemStack(ItemRegistry.PHONE), new ItemStack(ItemRegistry.UMBRELLA), new ItemStack(ItemRegistry.BACKPACK),
            new ItemStack(ItemRegistry.GIRLFRIEND_SUMMONER), new ItemStack(ItemRegistry.HEART_COMPASS), new ItemStack(Items.COMPASS),
            new ItemStack(Items.OAK_SAPLING, 8), new ItemStack(Items.FIREWORK_ROCKET, 16), new ItemStack(Items.TORCH, 32)));
        for (net.minecraft.world.item.Item jewel : ItemRegistry.JEWELRY) kit.add(new ItemStack(jewel));
        int slot = 0;
        for (int c = 0; slot < kit.size() && c < 4; c++) {
            BlockPos cp = chestAt.offset(c, 0, 0);
            level.setBlock(cp, Blocks.CHEST.defaultBlockState(), 3);
            if (level.getBlockEntity(cp) instanceof Container box) {
                for (int s = 0; s < box.getContainerSize() && slot < kit.size(); s++) box.setItem(s, kit.get(slot++));
            }
        }
        return kit.size();
    }
}
