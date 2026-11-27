package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Inventory for the fridge, the love letter drawer and wrapped presents. */
public class StorageBlockEntity extends BaseContainerBlockEntity {
    private NonNullList<ItemStack> items;
    /** Presents: who wrapped it ("her", a player UUID, or ""). */
    public String from = "";

    public StorageBlockEntity(BlockPos pos, BlockState state) {
        super(ItemRegistry.STORAGE_BLOCK_ENTITY, pos, state);
        items = NonNullList.withSize(rows(state) * 9, ItemStack.EMPTY);
    }

    private static int rows(BlockState state) {
        return state.getBlock() instanceof StorageBlock sb ? sb.rows : 1;
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        int rows = items.size() / 9;
        MenuType<?> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 4 -> MenuType.GENERIC_9x4;
            default -> MenuType.GENERIC_9x3;
        };
        return new ChestMenu(type, id, inventory, this, rows);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
        from = input.getStringOr("From", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
        output.putString("From", from);
    }

    /** First non-empty stack, or EMPTY. */
    public ItemStack firstItem() {
        for (ItemStack s : items) if (!s.isEmpty()) return s;
        return ItemStack.EMPTY;
    }

    /** Put a stack in; returns the leftover. */
    public ItemStack add(ItemStack stack) {
        for (int i = 0; i < items.size() && !stack.isEmpty(); i++) {
            ItemStack cur = items.get(i);
            if (cur.isEmpty()) {
                items.set(i, stack.copy());
                stack = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(cur, stack) && cur.getCount() < cur.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), cur.getMaxStackSize() - cur.getCount());
                cur.grow(move);
                stack.shrink(move);
            }
        }
        setChanged();
        return stack;
    }
}
