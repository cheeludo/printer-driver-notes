package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A 3x2 blackjack table placed as one item. FACING points from your side toward the dealer's; PART is
 * row * 3 + column (row 0 = your side, column 0 = your left). Part 1 (your side, middle) is the origin and
 * holds the cards. Breaking any part removes the whole table.
 */
public class BlackjackTableBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    /** Client hook: open the blackjack screen for the table whose origin is here. */
    public static java.util.function.Consumer<BlockPos> openScreen = pos -> {
    };
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public BlackjackTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** Where part {@code part} goes for a table whose origin (part 1) is {@code origin}. */
    public static BlockPos partPos(BlockPos origin, Direction facing, int part) {
        int col = part % 3, row = part / 3;
        return origin.relative(facing.getClockWise(), col - 1).relative(facing, row);
    }

    /** The origin (your side, middle) of the table this part belongs to. */
    public static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        int col = part % 3, row = part / 3;
        return pos.relative(facing.getClockWise(), 1 - col).relative(facing, -row);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int p = 0; p < 6; p++) {
            BlockPos q = partPos(origin, facing, p);
            if (!level.getBlockState(q).canBeReplaced(context) || !level.isInsideBuildHeight(q.getY())) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, 1);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        Direction facing = state.getValue(FACING);
        for (int p = 0; p < 6; p++) {
            if (p == 1) continue;
            level.setBlock(partPos(pos, facing, p), state.setValue(PART, p), 3);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            BlockPos origin = origin(pos, state);
            Direction facing = state.getValue(FACING);
            com.beckytidus.girlfriendmod.interaction.Blackjack.tableGone(origin);
            for (int p = 0; p < 6; p++) {
                BlockPos q = partPos(origin, facing, p);
                if (!q.equals(pos) && level.getBlockState(q).is(this)) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
            }
            if (!player.isCreative()) popResource(level, pos, new ItemStack(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 1 ? new BlackjackTableBlockEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos origin = origin(pos, state);
        if (level.isClientSide()) openScreen.accept(origin);
        else if (player instanceof ServerPlayer sp) com.beckytidus.girlfriendmod.interaction.Blackjack.sit(sp, origin, state.getValue(FACING));
        return InteractionResult.SUCCESS;
    }
}
