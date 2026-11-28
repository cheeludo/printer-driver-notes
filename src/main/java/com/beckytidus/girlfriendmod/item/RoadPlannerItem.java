package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.city.RoadBuilder;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Road Planner: right-click the ground where the road starts, then where it ends, and it's built for you.
 * Sneak + right-click (in the air) switches between Street, Avenue, Highway and Country path.
 */
public class RoadPlannerItem extends Item {
    private static final Map<UUID, BlockPos> START = new HashMap<>();
    private static final Map<UUID, RoadBuilder.Kind> KIND = new HashMap<>();

    public RoadPlannerItem(Properties properties) {
        super(properties);
    }

    public static RoadBuilder.Kind kind(Player p) {
        return KIND.getOrDefault(p.getUUID(), RoadBuilder.Kind.STREET);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                RoadBuilder.Kind k = kind(player).next();
                KIND.put(player.getUUID(), k);
                sp.sendSystemMessage(Component.literal("Road Planner: " + k.label + " (" + k.width + " wide)").withColor(0xFF9FD0), true);
            } else if (START.remove(player.getUUID()) != null) {
                sp.sendSystemMessage(Component.literal("Road start cleared.").withColor(0xB8A8B8), true);
            } else {
                sp.sendSystemMessage(Component.literal("Right-click the ground where the road starts. Sneak + right-click the air to change the road type.").withColor(0xB8A8B8), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) return use(level, player, context.getHand()).consumesAction() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        BlockPos at = context.getClickedPos();
        ServerPlayer sp = (ServerPlayer) player;
        BlockPos start = START.remove(player.getUUID());
        if (start == null) {
            START.put(player.getUUID(), at.immutable());
            ((ServerLevel) level).sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0);
            sp.sendSystemMessage(Component.literal(kind(player).label + " starts here. Now right-click where it should end.").withColor(0xFF9FD0), true);
            return InteractionResult.SUCCESS;
        }
        String msg = RoadBuilder.build((ServerLevel) level, sp, start, at, kind(player));
        sp.sendSystemMessage(GirlfriendText.info(msg).append(Component.literal("  [Undo]").withStyle(st -> st.withColor(0xFF7EB6).withUnderlined(true)
            .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/girlfriend undoroad"))
            .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Take this road back up (5 minutes)"))))));
        return InteractionResult.SUCCESS;
    }
}
