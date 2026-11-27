package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.block.FurnitureBlock;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Right-click: snap a photo of what you see. It becomes a "Photo" (a locked map), so you can hang it in an item frame.
 * If she's close by she strikes a pose first.
 */
public class CameraItem extends Item {
    /** Client: start the capture (set by the client mod). */
    public static java.util.function.Consumer<Boolean> capture = selfie -> {
    };

    public CameraItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(player.getItemInHand(hand), 40);
        boolean selfie = player.isShiftKeyDown();
        if (level.isClientSide()) {
            capture.accept(selfie);
        } else {
            GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, selfie ? 24 : 12);
            if (gf != null && selfie && !gf.isInInteraction()) {
                // she runs to your side for the selfie, facing the same way you do
                var look = player.getLookAngle();
                double sx = player.getX() - look.z * 0.7, sz = player.getZ() + look.x * 0.7;
                gf.teleportTo(sx, player.getY(), sz);
                gf.setYRot(player.getYRot());
                gf.setYHeadRot(player.getYRot());
                gf.triggerEmote(gf.getRandom().nextBoolean() ? Emotes.HAPPY : Emotes.KISS, 40);
                gf.setExpression(gf.getRandom().nextBoolean() ? GirlFriendEntity.FACE_WINK : GirlFriendEntity.FACE_BLUSH, 80);
                gf.say(gf.pick("Selfie!! *squishes her cheek against yours*", "*peace sign* Say 'cheese'~", "*kisses your cheek right as you take it* Hehe~"));
            } else if (gf != null && !gf.isInInteraction() && gf.hasLineOfSight(player)) {
                gf.getLookControl().setLookAt(player);
                gf.triggerEmote(gf.getRandom().nextBoolean() ? Emotes.HAPPY : Emotes.SHY, 40);
                gf.setExpression(gf.getRandom().nextBoolean() ? GirlFriendEntity.FACE_WINK : GirlFriendEntity.FACE_BLUSH, 60);
                gf.say(gf.pick("Cheese~!", "*strikes a pose* Get my good side!", "Wait wait— okay, now! ♥", "*peace sign* Take it!"));
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPYGLASS_USE, SoundSource.PLAYERS, 1f, 1.6f);
        }
        return InteractionResult.SUCCESS;
    }
}
