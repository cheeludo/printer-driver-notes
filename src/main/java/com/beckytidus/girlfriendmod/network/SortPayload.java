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
public record SortPayload(int menuId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SortPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "sort"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SortPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SortPayload::menuId, SortPayload::new);

    @Override
    public CustomPacketPayload.Type<SortPayload> type() {
        return TYPE;
    }

    public static void handle(ServerPlayer player, SortPayload p) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || menu.containerId != p.menuId() || !(menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu)) return;
        sort(menu, player.getInventory());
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
