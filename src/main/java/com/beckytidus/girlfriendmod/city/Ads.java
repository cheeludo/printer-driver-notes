package com.beckytidus.girlfriendmod.city;

import com.beckytidus.girlfriendmod.block.AdPanelBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Puts glowing billboards and skyscraper video walls into the city. */
public final class Ads {
    public static int placed;
    /** The last video wall put up: bottom middle, and which way it faces (for pictures). */
    public static BlockPos lastWall;
    public static Direction lastWallFacing;

    private Ads() {
    }

    private static AdPanelBlock block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, name)) instanceof AdPanelBlock a ? a : null;
    }

    /**
     * A whole board whose bottom row is centred on (cx, y, cz), showing to {@code facing}.
     * Returns false if the block isn't there (an old world without it).
     */
    static boolean board(BuildQueue.Builder b, String kind, int cx, int y, int cz, Direction facing, int ad) {
        AdPanelBlock a = block(kind);
        if (a == null) return false;
        Direction r = AdPanelBlock.right(facing);
        BlockPos origin = new BlockPos(cx, y, cz).relative(r, -(a.w / 2));
        for (int x = 0; x < a.w; x++)
            for (int h = 0; h < a.h; h++) {
                BlockPos p = origin.relative(r, x).above(h);
                b.set(p.getX(), p.getY(), p.getZ(), a.tile(facing, x, h, ad));
            }
        placed++;
        if (kind.equals("video_wall")) {
            lastWall = new BlockPos(cx, y, cz);
            lastWallFacing = facing;
        }
        return true;
    }

    /** A billboard up on two legs, its bottom {@code lift} blocks above (cx, y, cz). */
    static void billboardOnLegs(BuildQueue.Builder b, int cx, int y, int cz, Direction facing, int ad, int lift) {
        AdPanelBlock a = block("billboard");
        if (a == null) return;
        Direction r = AdPanelBlock.right(facing);
        for (int k : new int[]{-(a.w / 2), a.w - 1 - a.w / 2}) {
            BlockPos leg = new BlockPos(cx, y, cz).relative(r, k).relative(facing.getOpposite());
            for (int h = 0; h < lift + a.h; h++) b.set(leg.getX(), leg.getY() + h, leg.getZ(), CityBuilder.mc("iron_bars"));
        }
        board(b, "billboard", cx, y + lift, cz, facing, ad);
    }
}
