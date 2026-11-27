package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A full-size pool table: 3 wide and 6 long, placed as one item. FACING runs along its length; PART = row * 3 + column
 * (row 0 = the end you placed it from, column 1 = the middle, where you clicked). Part 1 is the origin and draws the
 * whole table. Dye changes the felt, planks change the wood; breaking any part removes it all.
 */
public class PoolTableBlock extends FurnitureBlock implements EntityBlock {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 17);
    public static final int ROWS = 6, COLS = 3;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14.5, 16);

    public PoolTableBlock(Properties properties) {
        super(properties, false, true, null, new double[]{0, 0, 0, 16, 14.5, 16});
        registerDefaultState(defaultBlockState().setValue(PART, 1).setValue(COLOR, DyeColor.GREEN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    public static BlockPos partPos(BlockPos origin, Direction facing, int part) {
        return origin.relative(facing, part / COLS).relative(facing.getClockWise(), part % COLS - 1);
    }

    public static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return pos.relative(facing, -(part / COLS)).relative(facing.getClockWise(), 1 - part % COLS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int p = 0; p < ROWS * COLS; p++) {
            BlockPos q = partPos(origin, facing, p);
            if (!level.getBlockState(q).canBeReplaced(context) || !level.isInsideBuildHeight(q.getY())) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, 1);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        for (int p = 0; p < ROWS * COLS; p++) if (p != 1) level.setBlock(partPos(pos, state.getValue(FACING), p), state.setValue(PART, p), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            BlockPos origin = origin(pos, state);
            Direction facing = state.getValue(FACING);
            for (int p = 0; p < ROWS * COLS; p++) {
                BlockPos q = partPos(origin, facing, p);
                BlockState s = level.getBlockState(q);
                if (!q.equals(pos) && s.is(this) && s.getValue(PART) == p) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
            }
            if (!player.isCreative()) popResource(level, pos, new ItemStack(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.POOL_CUE)) return InteractionResult.PASS; // the cue aims (see PoolCueItem)
        Wood wood = Wood.ofPlanks(stack);
        DyeColor color = dyeOf(stack);
        if ((wood == null || state.getValue(WOOD) == wood) && (color == null || state.getValue(COLOR) == color))
            return wood != null || color != null ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            BlockPos origin = origin(pos, state);
            Direction facing = state.getValue(FACING);
            for (int p = 0; p < ROWS * COLS; p++) {
                BlockPos q = partPos(origin, facing, p);
                BlockState s = level.getBlockState(q);
                if (!s.is(this)) continue;
                if (wood != null) s = s.setValue(WOOD, wood);
                if (color != null) s = s.setValue(COLOR, color);
                level.setBlock(q, s, 3);
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, wood != null ? SoundEvents.WOOD_PLACE : SoundEvents.DYE_USE, SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Right-click: rack 'em up and play 8-ball with her (or hear whose turn it is). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp
            && level.getBlockEntity(origin(pos, state)) instanceof PoolTableBlockEntity be) be.use(sp);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                                    net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide() || type != com.beckytidus.girlfriendmod.registry.ItemRegistry.POOL_TABLE_BLOCK_ENTITY) return null;
        return (l, p, s, be) -> PoolTableBlockEntity.serverTick(l, p, s, (PoolTableBlockEntity) be);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 1 ? new PoolTableBlockEntity(pos, state) : null;
    }
}
