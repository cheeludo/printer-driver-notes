package com.beckytidus.girlfriendmod.item;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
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
 * Building Chalk: right-click two blocks to mark corners, sneak + right-click the air to switch what to build,
 * then right-click her with it and she builds it with the blocks in her pockets.
 */
public class BuildingChalkItem extends Item {
    public static final String[] MODES = {"Floor", "Wall (3 high)", "Wall (5 high)", "Room walls (3 high)", "Fence line", "Flower garden", "Farm"};

    public static final class Plan {
        public BlockPos a, b;
        public int mode;
    }

    private static final Map<UUID, Plan> PLANS = new HashMap<>();

    public static Plan plan(Player p) {
        return PLANS.computeIfAbsent(p.getUUID(), k -> new Plan());
    }

    public BuildingChalkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            Plan plan = plan(sp);
            plan.mode = (plan.mode + 1) % MODES.length;
            sp.sendSystemMessage(Component.literal("✏ Building: " + MODES[plan.mode]).withColor(0xFF9FD0), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            Plan plan = plan(sp);
            BlockPos pos = context.getClickedPos().immutable();
            if (plan.a == null || plan.b != null) {
                plan.a = pos;
                plan.b = null;
                sp.sendSystemMessage(Component.literal("✏ Corner 1 set. Now click the other corner. (" + MODES[plan.mode] + ")").withColor(0xFF9FD0), true);
            } else {
                plan.b = pos;
                int w = Math.abs(plan.a.getX() - pos.getX()) + 1, l = Math.abs(plan.a.getZ() - pos.getZ()) + 1;
                sp.sendSystemMessage(Component.literal("✏ " + MODES[plan.mode] + " " + w + "×" + l + " marked! Right-click her with the chalk to start.").withColor(0xFF9FD0), true);
            }
            if (sp.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
        }
        return InteractionResult.SUCCESS;
    }
}
