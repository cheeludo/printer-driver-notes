package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** A house blueprint: use it on the ground where the middle of the house should go, and she builds it for you. */
public class BlueprintItem extends Item {
    private final String id;

    public BlueprintItem(Properties properties, String id) {
        super(properties);
        this.id = id;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide() || context.getPlayer() == null) return InteractionResult.SUCCESS;
        var player = context.getPlayer();
        GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(context.getLevel(), player, 32);
        if (gf == null) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendSystemMessage(Component.literal("Bring her with you~ she builds it!"), true);
            return InteractionResult.FAIL;
        }
        if (gf.life().blueprints().busy()) {
            gf.say("I'm still building the last one, silly~ one house at a time!");
            return InteractionResult.FAIL;
        }
        if (!gf.life().blueprints().start((ServerLevel) context.getLevel(), id, context.getClickedPos(), false)) return InteractionResult.FAIL;
        if (gf.isFollowingOwner()) gf.toggle();
        gf.say(gf.pick("A house?! For US?! *unrolls the blueprint* Leave it to me, I'll build it right here~ 🏡",
            "*squeals and hugs the blueprint* Our beach house!! Give me a few minutes~"));
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
