package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A 2x2 sliding glass door. The left panel (column 0) is fixed; the right one slides behind it when opened, leaving
 * the right half free to walk through. PART = column + 2 * row; FACING is the way you looked when placing it
 * (the door runs from where you clicked to the right).
 */
public class SlidingDoorBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    private static final VoxelShape[] FRONT = new VoxelShape[4], BACK = new VoxelShape[4], BOTH = new VoxelShape[4];

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int i = d.get2DDataValue();
            FRONT[i] = slab(6.5, 8, d);
            BACK[i] = slab(8, 9.5, d);
            BOTH[i] = Shapes.or(FRONT[i], BACK[i]);
        }
    }

    /** A full-width panel between z0 and z1 for a north-facing door, turned to face {@code d}. */
    private static VoxelShape slab(double z0, double z1, Direction d) {
        return switch (d) {
            case SOUTH -> Block.box(0, 0, 16 - z1, 16, 16, 16 - z0);
            case EAST -> Block.box(16 - z1, 0, 0, 16 - z0, 16, 16);
            case WEST -> Block.box(z0, 0, 0, z1, 16, 16);
            default -> Block.box(0, 0, z0, 16, 16, z1);
        };
    }

    public SlidingDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, PART);
    }

    public static BlockPos partPos(BlockPos origin, Direction facing, int part) {
        return origin.relative(facing.getClockWise(), part % 2).above(part / 2);
    }

    public static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        return pos.relative(state.getValue(FACING).getClockWise(), -(part % 2)).below(part / 2);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        for (int p = 0; p < 4; p++) {
            BlockPos q = partPos(origin, facing, p);
            if (!level.getBlockState(q).canBeReplaced(context) || !level.isInsideBuildHeight(q.getY())) return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        for (int p = 1; p < 4; p++) level.setBlock(partPos(pos, state.getValue(FACING), p), state.setValue(PART, p), 3);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            BlockPos origin = origin(pos, state);
            for (int p = 0; p < 4; p++) {
                BlockPos q = partPos(origin, state.getValue(FACING), p);
                BlockState s = level.getBlockState(q);
                if (!q.equals(pos) && s.is(this) && s.getValue(PART) == p) level.setBlock(q, Blocks.AIR.defaultBlockState(), 35);
            }
            if (!player.isCreative()) popResource(level, pos, new ItemStack(this));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Opens or closes the whole door. */
    public static void setOpen(Level level, BlockPos anyPart, boolean open) {
        BlockState st = level.getBlockState(anyPart);
        if (!(st.getBlock() instanceof SlidingDoorBlock) || st.getValue(OPEN) == open) return;
        BlockPos origin = origin(anyPart, st);
        for (int p = 0; p < 4; p++) {
            BlockPos q = partPos(origin, st.getValue(FACING), p);
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof SlidingDoorBlock) level.setBlock(q, s.setValue(OPEN, open), 10);
        }
        level.playSound(null, origin, open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.5f);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) setOpen(level, pos, !state.getValue(OPEN));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int i = state.getValue(FACING).get2DDataValue();
        boolean fixedSide = state.getValue(PART) % 2 == 0;
        if (fixedSide) return state.getValue(OPEN) ? BOTH[i] : FRONT[i];
        return state.getValue(OPEN) ? Shapes.empty() : BACK[i];
    }

    @Override
    protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
        int i = state.getValue(FACING).get2DDataValue();
        return state.getValue(PART) % 2 == 0 ? BOTH[i] : BACK[i]; // you can still click the open side to close it
    }

    /** She walks through it (and slides it open on her way). */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.LAND;
    }
}
