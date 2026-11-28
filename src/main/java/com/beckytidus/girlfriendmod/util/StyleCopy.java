package com.beckytidus.girlfriendmod.util;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Copy a style: middle-click a piece of furniture and the next pieces you place come out in its colour and wood.
 * Middle-click anything without a colour (or wait 10 minutes) to stop.
 */
public final class StyleCopy {
    private record Style(DyeColor color, FurnitureBlock.Wood wood, long at) {
    }

    private static final Map<UUID, Style> STYLES = new HashMap<>();
    private static final long KEEP_MS = 10 * 60_000L;

    private StyleCopy() {
    }

    /** From the pick-block (middle-click) packet, on the server thread. */
    public static void picked(ServerPlayer player, BlockPos pos) {
        BlockState st = player.level().getBlockState(pos);
        boolean hasColor = st.hasProperty(FurnitureBlock.COLOR) && (!(st.getBlock() instanceof FurnitureBlock f) || f.isDyeable());
        boolean hasWood = st.hasProperty(FurnitureBlock.WOOD);
        if (!hasColor && !hasWood) {
            if (STYLES.remove(player.getUUID()) != null)
                player.sendSystemMessage(Component.literal("Style copy off").withColor(0xB8A8B8), true);
            return;
        }
        Style s = new Style(hasColor ? st.getValue(FurnitureBlock.COLOR) : null, hasWood ? st.getValue(FurnitureBlock.WOOD) : null, System.currentTimeMillis());
        STYLES.put(player.getUUID(), s);
        String what = (s.color() != null ? nice(s.color().getSerializedName()) : "") + (s.color() != null && s.wood() != null ? " · " : "")
            + (s.wood() != null ? nice(s.wood().getSerializedName()) + " wood" : "");
        player.sendSystemMessage(Component.literal("Style copied: " + what + ". Furniture you place now matches (middle-click grass or stone to stop).").withColor(0xFF9FD0), true);
    }

    /** What a piece about to be placed should look like. */
    public static BlockState apply(Player player, BlockState state) {
        if (player == null || state == null || player.level().isClientSide()) return state;
        Style s = STYLES.get(player.getUUID());
        if (s == null) return state;
        if (System.currentTimeMillis() - s.at() > KEEP_MS) {
            STYLES.remove(player.getUUID());
            return state;
        }
        if (s.color() != null && state.hasProperty(FurnitureBlock.COLOR) && (!(state.getBlock() instanceof FurnitureBlock f) || f.isDyeable()))
            state = state.setValue(FurnitureBlock.COLOR, s.color());
        if (s.wood() != null && state.hasProperty(FurnitureBlock.WOOD)) state = state.setValue(FurnitureBlock.WOOD, s.wood());
        return state;
    }

    /** Test hook. */
    public static String testStyle(Player player) {
        Style s = STYLES.get(player.getUUID());
        return s == null ? "none" : (s.color() == null ? "-" : s.color().getSerializedName()) + "/" + (s.wood() == null ? "-" : s.wood().getSerializedName());
    }

    private static String nice(String id) {
        String t = id.replace('_', ' ');
        return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }
}
