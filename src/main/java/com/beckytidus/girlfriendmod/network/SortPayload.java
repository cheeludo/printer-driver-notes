package com.beckytidus.girlfriendmod.network;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** "Sort the chest I have open": stacks merged, then grouped by item (R in any chest, barrel, shulker box or storage furniture). */
public record SortPayload(int menuId, boolean stack) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SortPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sort"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SortPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SortPayload::menuId, ByteBufCodecs.BOOL, SortPayload::stack, SortPayload::new);

    @Override
    public CustomPacketPayload.Type<SortPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, SortPayload p) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || menu.containerId != p.menuId()) return;
        if (menu instanceof net.minecraft.world.inventory.InventoryMenu) {
            sortBackpack(player.getInventory());
            menu.broadcastChanges();
            return;
        }
        if (!(menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu)) return;
        if (p.stack()) quickStack(menu, player.getInventory());
        sort(menu, player.getInventory());
    }

    /** R in your own inventory: the 27 slots above the hotbar merged and sorted (hotbar and armour stay put). */
    public static void sortBackpack(net.minecraft.world.entity.player.Inventory inv) {
        List<ItemStack> merged = new ArrayList<>();
        for (int i = 9; i < 36; i++) {
            ItemStack st = inv.getItem(i).copy();
            if (st.isEmpty()) continue;
            for (ItemStack m : merged) {
                if (st.isEmpty()) break;
                if (ItemStack.isSameItemSameComponents(m, st) && m.getCount() < m.getMaxStackSize()) {
                    int move = Math.min(st.getCount(), m.getMaxStackSize() - m.getCount());
                    m.grow(move);
                    st.shrink(move);
                }
            }
            if (!st.isEmpty()) merged.add(st);
        }
        merged.sort((a, b) -> {
            int c = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(a.getItem()).toString().compareTo(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(b.getItem()).toString());
            return c != 0 ? c : Integer.compare(b.getCount(), a.getCount());
        });
        for (int i = 9; i < 36; i++) inv.setItem(i, i - 9 < merged.size() ? merged.get(i - 9) : ItemStack.EMPTY);
    }

    /**
     * Shift + R: everything in your inventory (not the hotbar) that this chest already has some of goes into it.
     * Returns how many items moved.
     */
    public static int quickStack(AbstractContainerMenu menu, net.minecraft.world.entity.player.Inventory inv) {
        List<Slot> box = new ArrayList<>();
        for (Slot s : menu.slots) if (s.container != inv) box.add(s);
        int moved = 0;
        for (int i = 9; i < 36; i++) { // main inventory only: your hotbar stays as it is
            ItemStack mine = inv.getItem(i);
            if (mine.isEmpty()) continue;
            boolean has = false;
            for (Slot s : box) if (ItemStack.isSameItemSameComponents(s.getItem(), mine)) has = true;
            if (!has) continue;
            for (Slot s : box) {
                if (mine.isEmpty()) break;
                ItemStack there = s.getItem();
                if (there.isEmpty() || !ItemStack.isSameItemSameComponents(there, mine)) continue;
                int room = Math.min(there.getMaxStackSize(), s.getMaxStackSize()) - there.getCount();
                if (room <= 0) continue;
                int n = Math.min(room, mine.getCount());
                there.grow(n);
                mine.shrink(n);
                s.setChanged();
                moved += n;
            }
            for (Slot s : box) {
                if (mine.isEmpty()) break;
                if (!s.getItem().isEmpty() || !s.mayPlace(mine)) continue;
                int n = mine.getCount();
                s.set(mine.split(n));
                moved += n;
            }
            inv.setItem(i, mine.isEmpty() ? ItemStack.EMPTY : mine);
        }
        menu.broadcastChanges();
        return moved;
    }

    /** Sorts every slot of the menu that isn't your own inventory. Returns how many stacks are left. */
    public static int sort(AbstractContainerMenu menu, Container playerInv) {
        List<Slot> slots = new ArrayList<>();
        for (Slot s : menu.slots) if (s.container != playerInv) slots.add(s);
        if (slots.isEmpty()) return 0;
        List<ItemStack> items = new ArrayList<>();
        for (Slot s : slots) {
            ItemStack st = s.getItem();
            if (st.isEmpty()) continue;
            items.add(st.copy());
        }
        // merge same items (and same data) into full stacks
        List<ItemStack> merged = new ArrayList<>();
        for (ItemStack st : items) {
            for (ItemStack m : merged) {
                if (st.isEmpty()) break;
                if (ItemStack.isSameItemSameComponents(m, st) && m.getCount() < m.getMaxStackSize()) {
                    int move = Math.min(st.getCount(), m.getMaxStackSize() - m.getCount());
                    m.grow(move);
                    st.shrink(move);
                }
            }
            if (!st.isEmpty()) merged.add(st);
        }
        merged.sort((a, b) -> {
            String ka = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(a.getItem()).toString();
            String kb = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(b.getItem()).toString();
            int c = ka.compareTo(kb);
            return c != 0 ? c : Integer.compare(b.getCount(), a.getCount());
        });
        for (int i = 0; i < slots.size(); i++) slots.get(i).set(i < merged.size() ? merged.get(i) : ItemStack.EMPTY);
        menu.broadcastChanges();
        return merged.size();
    }
}
