package com.beckytidus.girlfriendmod.zone;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Drawing tools for her area.
 * BRUSH: right-click (or hold) on the ground to paint, sneak to erase.
 * RULER: right-click two corners to fill a rectangle, sneak to erase one.
 * COMPASS: hold it to see her area; right-click to hear her job, sneak + right-click to clear the whole area.
 */
public class ZoneToolItem extends Item {
    public enum Kind { BRUSH, RULER, COMPASS }

    private final Kind kind;

    public ZoneToolItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || kind == Kind.COMPASS) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        GirlFriendEntity gf = ZoneTools.yourGirlfriend(player);
        if (gf == null) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos();
        boolean add = !player.isShiftKeyDown();
        ItemStack stack = context.getItemInHand();
        if (kind == Kind.BRUSH) {
            int changed = gf.editZone(ZoneTools.circle(pos, 2), add);
            ZoneTools.report(sp, gf, changed, add);
            player.level().playSound(null, pos, add ? SoundEvents.WOOL_PLACE : SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 0.5f, 1.4f);
        } else {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
            if (!tag.contains("corner")) {
                tag.putLong("corner", pos.asLong());
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                sp.sendSystemMessage(GirlfriendText.info("First corner set ♥ Now right-click the opposite corner" + (add ? "." : " (sneaking: erase).")), true);
            } else {
                BlockPos a = BlockPos.of(tag.getLongOr("corner", pos.asLong()));
                stack.remove(DataComponents.CUSTOM_DATA);
                int changed = gf.editZone(ZoneTools.rect(a, pos), add);
                ZoneTools.report(sp, gf, changed, add);
                player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, add ? 1.4f : 0.9f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (kind != Kind.COMPASS) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            GirlFriendEntity gf = ZoneTools.yourGirlfriend(player);
            if (gf != null) {
                if (player.isShiftKeyDown()) {
                    gf.clearZone();
                    sp.sendSystemMessage(GirlfriendText.info(gf.getDisplayNameForChat() + "'s area was cleared."), true);
                } else {
                    sp.sendSystemMessage(GirlfriendText.info(gf.getDisplayNameForChat() + "'s area: " + gf.getZoneSize() + " blocks · job: " + gf.getZoneJobName()
                        + (gf.isZoneWorking() ? " (working ♥)" : " (tell her to Wait to start)")), true);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        switch (kind) {
            case BRUSH -> {
                out.accept(Component.literal("Right-click the ground to paint her area").withStyle(ChatFormatting.LIGHT_PURPLE));
                out.accept(Component.literal("Sneak + right-click to erase").withStyle(ChatFormatting.GRAY));
            }
            case RULER -> {
                out.accept(Component.literal("Right-click two corners to fill a rectangle").withStyle(ChatFormatting.LIGHT_PURPLE));
                out.accept(Component.literal("Sneak while clicking to erase instead").withStyle(ChatFormatting.GRAY));
            }
            default -> {
                out.accept(Component.literal("Hold it to see her area").withStyle(ChatFormatting.LIGHT_PURPLE));
                out.accept(Component.literal("Right-click: info · Sneak + right-click: clear the area").withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
