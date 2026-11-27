package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Right-click: she twirls in front of it and you pick her outfit. She also checks herself in it now and then. */
public class MirrorBlock extends FurnitureBlock {
    public static java.util.function.Consumer<GirlFriendEntity> openScreen = gf -> {
    };

    public MirrorBlock(Properties properties, double[]... boxes) {
        super(properties, false, false, null, boxes);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GirlFriendEntity gf = nearestGirlfriend(level, player, 16);
        if (gf == null) return InteractionResult.PASS;
        if (level.isClientSide()) {
            openScreen.accept(gf);
        } else if (!gf.isInInteraction()) {
            gf.getNavigation().moveTo(pos.getX() + 0.5 + state.getValue(FACING).getOpposite().getStepX() * 1.5, pos.getY(),
                pos.getZ() + 0.5 + state.getValue(FACING).getOpposite().getStepZ() * 1.5, 1.0);
            gf.triggerEmote(Emotes.SPIN, 40);
            gf.say(gf.pick("How do I look? Pick something cute for me~", "*twirls in front of the mirror* Dress me up, " + gf.petName() + "!",
                "Mirror mirror... who's the luckiest girl? Me~ What should I wear?"));
        }
        return InteractionResult.SUCCESS;
    }
}
