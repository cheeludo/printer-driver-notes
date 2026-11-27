package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;

/**
 * Her inventory as a 4-row chest screen. Top row: helmet, chestplate, leggings, boots,
 * main hand, off hand, then storage; rows 2-4 are storage. Changes are written straight
 * back to her, and she comments (cutely) on what you give and take.
 */
public final class GirlfriendInventory extends SimpleContainer {
    public static final EquipmentSlot[] EQUIPMENT = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    public static final int SIZE = 36;
    public static final int STORAGE_SIZE = SIZE - EQUIPMENT.length;

    private final GirlFriendEntity gf;
    private final ItemStack[] snapshot = new ItemStack[SIZE];
    private boolean syncing;

    private GirlfriendInventory(GirlFriendEntity gf) {
        super(SIZE);
        this.gf = gf;
        syncing = true;
        for (int i = 0; i < EQUIPMENT.length; i++) setItem(i, gf.getItemBySlot(EQUIPMENT[i]).copy());
        SimpleContainer storage = gf.getStorage();
        for (int i = 0; i < STORAGE_SIZE; i++) setItem(EQUIPMENT.length + i, storage.getItem(i).copy());
        for (int i = 0; i < SIZE; i++) snapshot[i] = getItem(i).copy();
        syncing = false;
    }

    /** What each worn slot accepts. Hands take anything. */
    public static boolean fits(int slot, ItemStack stack) {
        if (stack.isEmpty() || slot >= 4) return true;
        return switch (slot) {
            case 0 -> stack.is(ItemTags.HEAD_ARMOR) || stack.is(Items.CARVED_PUMPKIN);
            case 1 -> stack.is(ItemTags.CHEST_ARMOR) || stack.is(Items.ELYTRA);
            case 2 -> stack.is(ItemTags.LEG_ARMOR);
            default -> stack.is(ItemTags.FOOT_ARMOR);
        };
    }

    public static void open(GirlFriendEntity gf, ServerPlayer player) {
        if (!gf.isOwnedBy(player)) return;
        // anything she's "wearing" that isn't armor (e.g. a cake on her head) goes into her pockets
        for (int i = 0; i < 4; i++) {
            ItemStack worn = gf.getItemBySlot(EQUIPMENT[i]);
            if (!fits(i, worn)) {
                ItemStack moved = worn.copy();
                gf.setItemSlot(EQUIPMENT[i], ItemStack.EMPTY);
                if (!gf.keepItem(moved)) gf.giveToOwner(moved);
            }
        }
        GirlfriendInventory inv = new GirlfriendInventory(gf);
        player.openMenu(new SimpleMenuProvider((id, playerInv, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, playerInv, inv, 4),
            Component.literal(gf.getDisplayNameForChat() + "'s things ♥")));
        player.sendSystemMessage(GirlfriendText.info("Top row: helmet, chest, legs, boots (armor only), main hand, off hand. The rest is her pockets."), true);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (syncing) return;
        // non-armor dropped into an armor slot: slide it into the first free pocket instead
        syncing = true;
        for (int i = 0; i < 4; i++) {
            ItemStack stack = getItem(i);
            if (fits(i, stack)) continue;
            for (int j = EQUIPMENT.length; j < SIZE; j++) {
                if (getItem(j).isEmpty()) {
                    setItem(j, stack);
                    setItem(i, ItemStack.EMPTY);
                    break;
                }
            }
        }
        syncing = false;
        ItemStack given = ItemStack.EMPTY;
        ItemStack taken = ItemStack.EMPTY;
        for (int i = 0; i < SIZE; i++) {
            ItemStack now = getItem(i);
            ItemStack before = snapshot[i];
            if (ItemStack.isSameItemSameComponents(now, before) && now.getCount() == before.getCount()) continue;
            boolean grew = !now.isEmpty() && (before.isEmpty() || !ItemStack.isSameItemSameComponents(now, before) || now.getCount() > before.getCount());
            boolean shrank = !before.isEmpty() && (now.isEmpty() || !ItemStack.isSameItemSameComponents(now, before) || now.getCount() < before.getCount());
            if (grew && given.isEmpty()) given = now.copy();
            if (shrank && taken.isEmpty()) taken = before.copy();
            snapshot[i] = now.copy();
            if (i < EQUIPMENT.length) {
                gf.setItemSlot(EQUIPMENT[i], now.copy());
            } else {
                gf.getStorage().setItem(i - EQUIPMENT.length, now.copy());
            }
        }
        if (!given.isEmpty() || !taken.isEmpty()) gf.onInventoryChange(given, given.isEmpty() ? taken : ItemStack.EMPTY);
    }

    @Override
    public boolean stillValid(Player player) {
        return gf.isAlive() && gf.isOwnedBy(player) && gf.distanceToSqr(player) < 8 * 8;
    }
}
