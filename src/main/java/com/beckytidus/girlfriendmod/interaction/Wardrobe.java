package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * Her wardrobe as a one-row chest: top, bottom, socks, shoes, accessory, outfit (worn), then
 * pajamas (worn in bed), cold weather and swimwear (worn when it fits). Only clothing goes in;
 * anything in the wrong slot slides to the right one or back to you.
 */
public final class Wardrobe extends SimpleContainer {
    public static final int SIZE = 9;
    public static final int CLOSET = 27;
    public static final String[] LABELS = {"Top", "Bottom", "Socks", "Shoes", "Accessory", "Outfit", "Pajamas", "Cold weather", "Swimwear"};

    private final GirlFriendEntity gf;
    private final ServerPlayer player;
    private final ItemStack[] snapshot;
    private final int total;
    private boolean syncing;

    private Wardrobe(GirlFriendEntity gf, ServerPlayer player, boolean closet) {
        super(closet ? SIZE + CLOSET : SIZE);
        this.gf = gf;
        this.player = player;
        this.total = closet ? SIZE + CLOSET : SIZE;
        this.snapshot = new ItemStack[total];
        syncing = true;
        for (int i = 0; i < total; i++) {
            setItem(i, (i < SIZE ? gf.getWardrobe().getItem(i) : gf.getCloset().getItem(i - SIZE)).copy());
            snapshot[i] = getItem(i).copy();
        }
        syncing = false;
    }

    /** Where a piece goes when handed over: pajamas to the bedtime slot, swimwear to the swim slot, everything else to its own slot. */
    public static int homeSlot(ClothingDef def) {
        if (def.hasTag("sleep")) return 6;
        if (def.hasTag("swim")) return 8;
        return def.slotIndex();
    }

    public static boolean fits(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        Clothing.Piece piece = Clothing.read(stack);
        if (piece == null || piece.def() == null) return false;
        return slot >= ClothingDef.SLOTS.size() || piece.def().slotIndex() == slot; // 6..8 special slots and the closet take any clothing
    }

    public static void open(GirlFriendEntity gf, ServerPlayer player) {
        open(gf, player, false);
    }

    /** closet = the physical closet: her worn row on top, 3 rows of clothes storage below. */
    public static void open(GirlFriendEntity gf, ServerPlayer player, boolean closet) {
        if (!gf.isOwnedBy(player)) return;
        Wardrobe w = new Wardrobe(gf, player, closet);
        player.openMenu(new SimpleMenuProvider((id, playerInv, p) -> closet
                ? new ChestMenu(MenuType.GENERIC_9x4, id, playerInv, w, 4)
                : new ChestMenu(MenuType.GENERIC_9x1, id, playerInv, w, 1),
            Component.literal(gf.getDisplayNameForChat() + (closet ? "'s closet ♥" : "'s wardrobe ♥"))));
        player.sendSystemMessage(GirlfriendText.info("Top row: " + String.join(" · ", LABELS) + (closet ? ". Below: her closet." : "")), true);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (syncing) return;
        syncing = true;
        for (int i = 0; i < total; i++) {
            ItemStack stack = getItem(i);
            if (i >= SIZE ? stack.isEmpty() || Clothing.isClothing(stack) : fits(i, stack)) continue;
            setItem(i, ItemStack.EMPTY);
            Clothing.Piece piece = Clothing.read(stack);
            int home = piece != null && piece.def() != null ? homeSlot(piece.def()) : -1;
            int free = -1;
            for (int j = SIZE; j < total && free < 0 && piece != null; j++) if (getItem(j).isEmpty()) free = j;
            if (home >= 0 && getItem(home).isEmpty()) {
                setItem(home, stack);
            } else if (free >= 0) {
                setItem(free, stack);
            } else {
                if (!player.getInventory().add(stack) && !stack.isEmpty()) player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        syncing = false;
        Clothing.Piece added = null;
        int addedSlot = -1;
        for (int i = 0; i < total; i++) {
            ItemStack now = getItem(i);
            if (ItemStack.isSameItemSameComponents(now, snapshot[i]) && now.getCount() == snapshot[i].getCount()) continue;
            if (!now.isEmpty() && added == null && i < SIZE) {
                added = Clothing.read(now);
                addedSlot = i;
            }
            snapshot[i] = now.copy();
            if (i < SIZE) gf.getWardrobe().setItem(i, now.copy());
            else gf.getCloset().setItem(i - SIZE, now.copy());
        }
        if (added != null) gf.onPutOn(added, addedSlot);
        else gf.refreshClothes();
    }

    @Override
    public boolean stillValid(Player p) {
        double range = total > SIZE ? 40 : 8;
        return gf.isAlive() && gf.isOwnedBy(p) && gf.distanceToSqr(p) < range * range;
    }
}
