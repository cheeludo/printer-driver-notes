package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.RandomSource;

/**
 * A big hammock: 2 wide and 6 long, placed as one item, hanging between two wooden frames with the cloth sagging
 * low in the middle so you can both lie in it. FACING points along its length (away from where you stood);
 * PART = row * 2 + column (row 0 = the end you placed it from, column 1 = clockwise of it). Part 0 is the origin
 * and draws the whole thing. Dye recolours the cloth, planks change the wood; breaking any part removes it all.
 */
public class HammockBlock extends FurnitureBlock implements EntityBlock {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
    public static final int ROWS = 6, COLS = 2;
    private static final VoxelShape POST = Block.box(1, 0, 1, 15, 16, 15);
    private static final VoxelShape[] CLOTH = new VoxelShape[ROWS];

    static {
        for (int r = 0; r < ROWS; r++) {
            double y = clothHeight(r + 0.5 - ROWS / 2.0) * 16;
            double y0 = Math.clamp(y - 1, 0, 15), y1 = Math.clamp(y + 1, y0 + 1, 16);
            CLOTH[r] = Block.box(0, y0, 0, 16, y1, 16);
        }
    }

    public HammockBlock(Properties properties) {
        super(properties, false, true, "hammock", new double[]{0, 0, 0, 16, 16, 16});
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }

    /** Height of the cloth (blocks above the floor) at distance {@code z} from the middle, along the length. */
    public static double clothHeight(double z) {
        double t = Math.min(1, Math.abs(z) / 2.55);
        return 0.55 + (1.55 - 0.55) * t * t;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    public static BlockPos partPos(BlockPos origin, Direction facing, int part) {
        return origin.relative(facing, part / COLS).relative(facing.getClockWise(), part % COLS);
    }

    public static BlockPos origin(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return pos.relative(facing, -(part / COLS)).relative(facing.getClockWise(), -(part % COLS));
    }

    /** The middle of the hammock, on the floor. */
    public static net.minecraft.world.phys.Vec3 center(BlockPos origin, Direction facing) {
        Direction cw = facing.getClockWise();
        return new net.minecraft.world.phys.Vec3(origin.getX() + 0.5 + cw.getStepX() * 0.5 + facing.getStepX() * 2.5, origin.getY(),
            origin.getZ() + 0.5 + cw.getStepZ() * 0.5 + facing.getStepZ() * 2.5);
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
        return defaultBlockState().setValue(FACING, facing).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        for (int p = 1; p < ROWS * COLS; p++) level.setBlock(partPos(pos, state.getValue(FACING), p), state.setValue(PART, p), 3);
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

    /** Recolour or re-wood the whole hammock at once. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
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

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE; // drawn by the origin's renderer
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int row = state.getValue(PART) / COLS;
        return row == 0 || row == ROWS - 1 ? Shapes.or(POST, CLOTH[row]) : CLOTH[row];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int row = state.getValue(PART) / COLS;
        return row == 0 || row == ROWS - 1 ? POST : Shapes.empty();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new HammockBlockEntity(pos, state) : null;
    }
}
