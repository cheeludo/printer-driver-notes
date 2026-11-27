package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Furniture that can be lit: the fireplace (light it with flint and steel, or ask her; right-click to cuddle in front of it,
 * sneak + right-click to put it out) and the stove (she lights it while she cooks; right-click to toggle).
 */
public class LitFurnitureBlock extends FurnitureBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final boolean fireplace;

    public LitFurnitureBlock(Properties properties, boolean fireplace, String sit, double[]... boxes) {
        super(properties, false, false, sit, boxes);
        this.fireplace = fireplace;
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    public static void setLit(Level level, BlockPos pos, boolean lit) {
        BlockState st = level.getBlockState(pos);
        if (st.getBlock() instanceof LitFurnitureBlock && st.getValue(LIT) != lit) {
            level.setBlock(pos, st.setValue(LIT, lit), 3);
            level.playSound(null, pos, lit ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)) {
            if (!level.isClientSide()) setLit(level, pos, true);
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!fireplace && !player.isShiftKeyDown() && state.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.STOVE)) {
            // with her nearby: cook together (a little mini-game); shift-click still just lights it
            var gf = com.beckytidus.girlfriendmod.interaction.Cooking.nearbyGirlfriend(player);
            if (gf != null) {
                if (level.isClientSide()) com.beckytidus.girlfriendmod.interaction.Cooking.openScreen.accept(pos, gf.getId());
                return InteractionResult.SUCCESS;
            }
        }
        if (!fireplace || player.isShiftKeyDown()) {
            if (!level.isClientSide()) setLit(level, pos, !state.getValue(LIT));
            return InteractionResult.SUCCESS;
        }
        if (!state.getValue(LIT) && !level.isClientSide()) setLit(level, pos, true);
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        Direction f = state.getValue(FACING);
        double fx = pos.getX() + 0.5 - f.getStepX() * 0.15, fz = pos.getZ() + 0.5 - f.getStepZ() * 0.15;
        if (fireplace) {
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.FLAME, fx + (random.nextDouble() - 0.5) * 0.4, pos.getY() + 0.3, fz + (random.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + f.getStepX() * 0.3, pos.getY() + 1.0, pos.getZ() + 0.5 + f.getStepZ() * 0.3, 0, 0.05, 0);
            if (random.nextInt(24) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 1.0f, false);
        } else {
            if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.05, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.03, 0);
            if (random.nextInt(10) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.6f, 1.3f, false);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!fireplace && state.getValue(LIT)) setLit(level, pos, false);
    }

    /** Stove: light it for a few seconds while she cooks. */
    public static void flash(ServerLevel level, BlockPos pos, int ticks) {
        setLit(level, pos, true);
        level.scheduleTick(pos, level.getBlockState(pos).getBlock(), ticks);
    }
}
