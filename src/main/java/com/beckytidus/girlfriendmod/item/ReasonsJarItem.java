package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The Jar of Reasons she made you: one folded note a day, each a reason she loves you. */
public class ReasonsJarItem extends Item {
    public ReasonsJarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 256);
            if (gf == null) {
                sp.sendSystemMessage(Component.literal("💌 The notes smell like her perfume... (open it when she's around)").withColor(0xFF9FD0));
                return InteractionResult.SUCCESS;
            }
            sp.sendSystemMessage(Component.literal("💌 Today's reason: I love you because " + gf.life().sweet().reasonOfTheDay() + ". — " + gf.getDisplayNameForChat()).withColor(0xFF9FD0));
            sp.playSound(SoundEvents.BOOK_PAGE_TURN, 1f, 1.3f);
            if (level instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
        return InteractionResult.SUCCESS;
    }
}
