package com.beckytidus.girlfriendmod.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A bottle of nail polish (FigureShapes.NAILS by number). Hand it to her and she paints her nails that colour (with
 * shaped hands and feet: fingers and bare toes), then has a look at them.
 */
public class NailPolishItem extends Item {
    /** Its colour: an index into FigureShapes.NAILS (1..). */
    public final int color;

    public NailPolishItem(Properties properties, int color) {
        super(properties);
        this.color = color;
    }

    /** The polish colour of this stack, or 0 if it isn't nail polish. */
    public static int colorOf(ItemStack stack) {
        return stack.getItem() instanceof NailPolishItem p ? p.color : 0;
    }
}
