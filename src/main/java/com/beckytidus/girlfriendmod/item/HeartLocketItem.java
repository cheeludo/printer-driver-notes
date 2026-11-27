package com.beckytidus.girlfriendmod.item;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.EntityRegistry;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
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
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Heart Locket: right-click her with an empty locket to carry her (everything about her: memories, bond,
 * looks, clothes, pockets). Use it anywhere — in this world or another — to let her out again.
 */
public class HeartLocketItem extends Item {
    private static final String TAG = "gf_locket";

    public HeartLocketItem(Properties properties) {
        super(properties);
    }

    public static boolean holdsHer(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(TAG);
    }

    /** Server: tuck her into the locket. */
    public static void packUp(GirlFriendEntity gf, ServerPlayer player, ItemStack locket) {
        if (holdsHer(locket) || !gf.isOwnedBy(player)) return;
        if (gf.getSession() != null) gf.getSession().stop(player);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, gf.registryAccess());
        gf.saveWithoutId(out);
        CompoundTag root = new CompoundTag();
        CompoundTag inner = new CompoundTag();
        inner.put("entity", out.buildResult());
        inner.putString("name", gf.getDisplayNameForChat());
        root.put(TAG, inner);
        ItemStack filled = locket.copyWithCount(1);
        filled.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        filled.set(DataComponents.ITEM_NAME, Component.literal(gf.getDisplayNameForChat() + "'s Locket ♥"));
        filled.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        locket.shrink(1);
        if (!player.getInventory().add(filled) && !filled.isEmpty()) player.drop(filled, false, net.minecraft.util.Prediction.SERVER_ONLY);
        ServerLevel level = (ServerLevel) gf.level();
        level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 1, gf.getZ(), 14, 0.4, 0.6, 0.4, 0.0);
        level.playSound(null, gf.getX(), gf.getY(), gf.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1.4f);
        gf.say(gf.pick("*holds your hand tight* Take me with you, okay? Wherever you go~",
            "Into your heart I go~ Don't lose me!", "Ooh, a new world? I'm ready! *giggles and fades into the locket*"));
        gf.discard();
    }

    /** Server: let her out at a spot. Returns true if she came out. */
    private static boolean release(ServerLevel level, Player player, ItemStack stack, InteractionHand hand, Vec3 at) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        CompoundTag inner = data.copyTag().getCompoundOrEmpty(TAG);
        CompoundTag tag = inner.getCompoundOrEmpty("entity");
        if (tag.isEmpty()) return false;
        tag.remove("UUID");
        GirlFriendEntity gf = new GirlFriendEntity(EntityRegistry.GIRLFRIEND, level);
        gf.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        gf.setUUID(UUID.randomUUID());
        gf.snapTo(at.x, at.y, at.z, player.getYRot() + 180f, 0f);
        gf.setDeltaMovement(Vec3.ZERO);
        gf.setOwner(player);
        level.addFreshEntity(gf);
        player.setItemInHand(hand, new ItemStack(ItemRegistry.HEART_LOCKET));
        level.sendParticles(ParticleTypes.HEART, at.x, at.y + 1, at.z, 14, 0.4, 0.6, 0.4, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, 1.2f);
        gf.triggerEmote(GirlFriendEntity.EMOTE_WAVE, 40);
        gf.say(gf.pick("*pops out and hugs you* We're here! Where are we?~", "Hi again~ I missed you, even in there!",
            "A new world! Let's make it ours, okay?", "*stretches* That was cozy. Now, adventure!"));
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        if (!holdsHer(stack) || context.getPlayer() == null) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level) {
            BlockPos p = context.getClickedPos().relative(context.getClickedFace());
            release(level, context.getPlayer(), stack, context.getHand(), Vec3.atBottomCenterOf(p));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!holdsHer(stack)) {
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("Right-click her with the locket to carry her with you ♥"), true);
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel sl) release(sl, player, stack, hand, player.position());
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag type) {
        if (holdsHer(stack)) {
            out.accept(Component.literal("She's safe in here ♥").withStyle(ChatFormatting.LIGHT_PURPLE));
            out.accept(Component.literal("Use it anywhere, in any world, to let her out").withStyle(ChatFormatting.GRAY));
        } else {
            out.accept(Component.literal("Right-click her to carry her with you").withStyle(ChatFormatting.LIGHT_PURPLE));
            out.accept(Component.literal("Take her to another world ♥").withStyle(ChatFormatting.GRAY));
        }
    }
}
