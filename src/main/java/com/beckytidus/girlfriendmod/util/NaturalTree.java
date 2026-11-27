package com.beckytidus.girlfriendmod.util;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Is this log part of a real tree, or part of something you built? She only ever chops real trees: they have
 * natural leaves (not ones you placed) and no planks, glass, doors, stairs or other building blocks right around them.
 */
public final class NaturalTree {
    private NaturalTree() {
    }

    public static boolean naturalLeaves(BlockState st) {
        return st.is(BlockTags.LEAVES) && (!st.hasProperty(LeavesBlock.PERSISTENT) || !st.getValue(LeavesBlock.PERSISTENT));
    }

    /** Building blocks next to a log mean it's part of a house, a fence, a wall... */
    public static boolean nearBuilding(Level level, BlockPos log) {
        for (BlockPos p : BlockPos.betweenClosed(log.offset(-2, -1, -2), log.offset(2, 2, 2))) {
            BlockState st = level.getBlockState(p);
            if (st.isAir()) continue;
            var b = st.getBlock();
            if (b instanceof net.minecraft.world.level.block.DoorBlock || b instanceof net.minecraft.world.level.block.StairBlock
                || b instanceof net.minecraft.world.level.block.SlabBlock || b instanceof net.minecraft.world.level.block.FenceBlock
                || b instanceof net.minecraft.world.level.block.WallBlock || b instanceof net.minecraft.world.level.block.TrapDoorBlock
                || b instanceof net.minecraft.world.level.block.BedBlock || b instanceof net.minecraft.world.level.block.CandleBlock
                || b instanceof net.minecraft.world.level.block.SignBlock
                || b instanceof net.minecraft.world.level.block.IronBarsBlock || b instanceof net.minecraft.world.level.block.LanternBlock) return true;
            var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b);
            String path = key.getPath();
            if (key.getNamespace().equals("girlfriend-mod")) return true; // her furniture
            if (path.endsWith("_planks") || path.endsWith("_wool") || path.contains("glass") || path.endsWith("_bricks") || path.endsWith("_carpet")
                || path.endsWith("_concrete") || path.endsWith("_terracotta") || path.startsWith("stripped_") || path.endsWith("_wood")) return true;
            if (st.is(BlockTags.LOGS) && st.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                && st.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.Y
                && Math.abs(p.getY() - log.getY()) <= 1 && !p.equals(log)) {
                // sideways logs right next to the trunk: a beam you placed (natural branches are up in the leaves)
                if (!naturalLeavesNear(level, p)) return true;
            }
        }
        return false;
    }

    private static boolean naturalLeavesNear(Level level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) if (naturalLeaves(level.getBlockState(q))) return true;
        return false;
    }

    /** Ground a tree grows on (grass, dirt, podzol, moss, mud...). */
    public static boolean soil(BlockState st) {
        if (st.is(BlockTags.DIRT)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        return path.equals("grass_block") || path.contains("dirt") || path.equals("podzol") || path.equals("mycelium") || path.equals("moss_block")
            || path.equals("mud") || path.equals("muddy_mangrove_roots");
    }

    /** A log standing on dirt, with natural leaves above it and nothing built around it. */
    public static boolean isTreeBase(Level level, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.LOGS) || !soil(level.getBlockState(pos.below()))) return false;
        if (nearBuilding(level, pos)) return false;
        for (int up = 1; up <= 12; up++) {
            BlockPos p = pos.above(up);
            BlockState st = level.getBlockState(p);
            if (naturalLeaves(st)) return true;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) if (naturalLeaves(level.getBlockState(p.relative(d)))) return true;
            if (!st.is(BlockTags.LOGS)) return false;
            if (nearBuilding(level, p)) return false;
        }
        return false;
    }
}
