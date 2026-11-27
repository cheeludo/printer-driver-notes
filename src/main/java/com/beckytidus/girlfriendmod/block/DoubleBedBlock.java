package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A real bed (you can sleep in it) that joins with another one placed beside it:
 * the side rails disappear in the middle so two of them make one big double bed.
 */
public class DoubleBedBlock extends BedBlock {
    public DoubleBedBlock(Properties properties) {
        super(DyeColor.PINK, properties);
        registerDefaultState(defaultBlockState().setValue(FurnitureBlock.ARMS, FurnitureBlock.Arms.BOTH).setValue(FurnitureBlock.COLOR, DyeColor.PINK));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FurnitureBlock.ARMS, FurnitureBlock.COLOR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : withRails(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        BlockState s = super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
        if (!s.is(this) || direction.getAxis() == s.getValue(FACING).getAxis()) return s;
        return withRails(s, level, pos);
    }

    /** Right-click with a dye: recolour the blanket of this bed and every bed joined to it. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        DyeColor color = path.endsWith("_dye") ? DyeColor.byName(path.substring(0, path.length() - 4), null) : null;
        if (color == null) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide()) {
            Direction facing = state.getValue(FACING);
            Direction toOther = state.getValue(PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD ? facing.getOpposite() : facing;
            java.util.List<BlockPos> row = new java.util.ArrayList<>();
            row.add(pos);
            for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                BlockPos p = pos.relative(side);
                for (int i = 0; i < 16 && joins(level.getBlockState(p), state); i++, p = p.relative(side)) row.add(p);
            }
            for (BlockPos p : row) {
                for (BlockPos q : new BlockPos[]{p, p.relative(toOther)}) {
                    BlockState b = level.getBlockState(q);
                    if (b.is(this)) level.setBlock(q, b.setValue(FurnitureBlock.COLOR, color), 2);
                }
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    private BlockState withRails(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        boolean cw = joins(level.getBlockState(pos.relative(facing.getClockWise())), state);
        boolean ccw = joins(level.getBlockState(pos.relative(facing.getCounterClockWise())), state);
        FurnitureBlock.Arms arms = cw && ccw ? FurnitureBlock.Arms.NONE : cw ? FurnitureBlock.Arms.CCW : ccw ? FurnitureBlock.Arms.CW : FurnitureBlock.Arms.BOTH;
        return state.setValue(FurnitureBlock.ARMS, arms);
    }

    private boolean joins(BlockState other, BlockState state) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(PART) == state.getValue(PART);
    }
}
