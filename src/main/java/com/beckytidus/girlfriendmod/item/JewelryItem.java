package com.beckytidus.girlfriendmod.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Gold jewelry you craft for her. Hand it to her (or wrap it) and she wears it: you'll see it on her. */
public class JewelryItem extends Item {
    /** necklace, bracelet, earrings, ring, diamond_ring */
    public final String kind;

    public JewelryItem(Properties properties, String kind) {
        super(properties);
        this.kind = kind;
    }

    public static boolean isJewelry(ItemStack stack) {
        return stack.getItem() instanceof JewelryItem;
    }

    public static String kindOf(ItemStack stack) {
        return stack.getItem() instanceof JewelryItem j ? j.kind : null;
    }
}
