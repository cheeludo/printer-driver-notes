package com.beckytidus.girlfriendmod.item;

import net.minecraft.world.item.Item;

/** A roleplay costume: hand it to her and she plays the part (see interaction/Roleplay). Hand it again to stop. */
public class CostumeItem extends Item {
    /** pizza, idol, maid, cheer, nurse, magic */
    public final String role;

    public CostumeItem(Properties properties, String role) {
        super(properties);
        this.role = role;
    }
}
