package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.Wardrobe;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Her wardrobe in the house: right-click to dress her up (works while she's anywhere within 48 blocks). */
public class ClosetBlock extends FurnitureBlock {
    public ClosetBlock(Properties properties) {
        super(properties, false, true, null, new double[]{1, 0, 1, 15, 16, 15});
    }

    /** Set on the client: opens the dress-up screen. */
    public static java.util.function.Consumer<GirlFriendEntity> openScreen = gf -> {
    };

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(48), g -> g.isAlive() && g.isOwnedBy(player))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        if (level.isClientSide()) {
            if (best != null) openScreen.accept(best);
            return InteractionResult.SUCCESS;
        }
        if (best == null && player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("Your girlfriend needs to be within 48 blocks to use her wardrobe~"), true);
        return InteractionResult.SUCCESS;
    }
}
