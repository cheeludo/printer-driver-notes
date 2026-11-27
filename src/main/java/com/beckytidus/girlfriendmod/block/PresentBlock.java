package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A gift box. Right-click it with something to wrap it up (dye it to change the paper). Right-click with an empty hand to open it.
 * She opens the ones you wrap for her, and puts her own under the Christmas tree.
 */
public class PresentBlock extends FurnitureBlock implements EntityBlock {
    public PresentBlock(Properties properties, double[]... boxes) {
        super(properties, false, true, null, boxes);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StorageBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (dyeOf(stack) != null) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!(level.getBlockEntity(pos) instanceof StorageBlockEntity box)) return InteractionResult.PASS;
        if (!box.firstItem().isEmpty()) return useWithoutItem(state, level, pos, player, hit);
        if (!level.isClientSide()) {
            box.add(stack.copy());
            box.from = player.getStringUUID();
            stack.setCount(0);
            level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 1f, 1f);
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("Wrapped! 🎁 Leave it near her and she'll find it~"), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StorageBlockEntity box)) return InteractionResult.PASS;
        if (box.firstItem().isEmpty()) {
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("It's empty. Right-click it with something to wrap it up."), true);
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel sl) {
            if ("her".equals(box.from) && player instanceof ServerPlayer sp) {
                Hooks.onPlayerOpenedHerGift.accept(sp, box.firstItem());
                for (var g : sl.getEntitiesOfClass(com.beckytidus.girlfriendmod.entity.GirlFriendEntity.class, sp.getBoundingBox().inflate(96), g -> g.isOwnedBy(sp)))
                    g.mommyCare().gaveHim();
            }
            open(sl, pos, box);
        }
        return InteractionResult.SUCCESS;
    }

    /** Unwrap: drop the contents with some confetti and remove the box. */
    public static void open(ServerLevel level, BlockPos pos, StorageBlockEntity box) {
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.removeItemNoUpdate(i);
            if (!s.isEmpty()) Block.popResource(level, pos, s);
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.0);
        level.playSound(null, pos, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 1f, 1.1f);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    /** Set by the girlfriend code so the block stays independent of it. */
    public static final class Hooks {
        public static java.util.function.BiConsumer<ServerPlayer, ItemStack> onPlayerOpenedHerGift = (p, s) -> {
        };
    }
}
