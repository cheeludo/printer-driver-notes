package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Cozy furniture: faces away from you when placed (like stairs, so you sit facing the way you placed it from).
 * Couches join up with neighbours: the armrests only stay on the ends.
 */
public class FurnitureBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Arms> ARMS = EnumProperty.create("arms", Arms.class);
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    /** Wood type: right-click with any planks to change it. */
    public static final EnumProperty<Wood> WOOD = EnumProperty.create("wood", Wood.class);

    public enum Wood implements StringRepresentable {
        OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, BAMBOO, CRIMSON, WARPED, PALE_OAK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Wood ofPlanks(ItemStack stack) {
            if (stack.isEmpty()) return null;
            String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (!path.endsWith("_planks")) return null;
            String w = path.substring(0, path.length() - 7).toUpperCase(Locale.ROOT);
            for (Wood v : values()) if (v.name().equals(w)) return v;
            return null;
        }
    }

    /** Which armrests are showing: both ends, only the clockwise side, only the counter-clockwise side, or none (middle piece). */
    public enum Arms implements StringRepresentable {
        BOTH, CW, CCW, NONE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    protected final boolean connects;
    protected final boolean dyeable;
    /** Interaction started when you right-click it (sit down together), or null. */
    private final String sitInteraction;

    /** For tooltips: what right-clicking does, and whether dye / planks restyle it. */
    public String sitId() {
        return sitInteraction;
    }

    public boolean isDyeable() {
        return dyeable;
    }
    private final VoxelShape[] shapes = new VoxelShape[4];

    /** @param boxes collision boxes in pixels for the north-facing piece: {x0, y0, z0, x1, y1, z1}, back towards north */
    public FurnitureBlock(Properties properties, boolean connects, boolean dyeable, String sitInteraction, double[]... boxes) {
        super(properties);
        this.connects = connects;
        this.dyeable = dyeable;
        this.sitInteraction = sitInteraction;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ARMS, Arms.BOTH).setValue(COLOR, DyeColor.PINK).setValue(WOOD, Wood.OAK));
        Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int d = 0; d < 4; d++) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) shape = Shapes.or(shape, rotated(b, d));
            shapes[dirs[d].get2DDataValue()] = shape;
        }
    }

    /** Rotate a north-facing box by d quarter turns clockwise (seen from above). */
    private static VoxelShape rotated(double[] b, int d) {
        double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
        for (int i = 0; i < d; i++) {
            double nx0 = 16 - z1, nx1 = 16 - z0, nz0 = x0, nz1 = x1;
            x0 = nx0; x1 = nx1; z0 = nz0; z1 = nz1;
        }
        return Block.box(x0, b[1], z0, x1, b[4], z1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ARMS, COLOR, WOOD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        return connects ? withArms(state, context.getLevel(), context.getClickedPos()) : state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (connects && direction.getAxis().isHorizontal()) return withArms(state, level, pos);
        return state;
    }

    private BlockState withArms(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        boolean cw = joins(level.getBlockState(pos.relative(facing.getClockWise())), facing);
        boolean ccw = joins(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
        Arms arms = cw && ccw ? Arms.NONE : cw ? Arms.CCW : ccw ? Arms.CW : Arms.BOTH;
        return state.setValue(ARMS, arms);
    }

    protected boolean joins(BlockState other, Direction facing) {
        return other.is(this) && other.getValue(FACING) == facing;
    }

    /** Right-click with a dye: recolour it (and the couch pieces joined to it). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Wood wood = Wood.ofPlanks(stack);
        if (wood != null && state.getValue(WOOD) != wood) {
            if (!level.isClientSide()) {
                Direction facing = state.getValue(FACING);
                level.setBlock(pos, state.setValue(WOOD, wood), 3);
                for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                    BlockPos p = pos.relative(side);
                    for (int i = 0; i < 16 && joins(level.getBlockState(p), facing); i++, p = p.relative(side)) {
                        level.setBlock(p, level.getBlockState(p).setValue(WOOD, wood), 3);
                    }
                }
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 1.1f);
            }
            return InteractionResult.SUCCESS;
        }
        DyeColor color = dyeOf(stack);
        if (!dyeable || color == null) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide()) {
            Direction facing = state.getValue(FACING);
            level.setBlock(pos, state.setValue(COLOR, color), 3);
            for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                BlockPos p = pos.relative(side);
                for (int i = 0; i < 16 && joins(level.getBlockState(p), facing); i++, p = p.relative(side)) {
                    level.setBlock(p, level.getBlockState(p).setValue(COLOR, color), 3);
                }
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1f, 1f);
        }
        return InteractionResult.SUCCESS;
    }

    protected static DyeColor dyeOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.endsWith("_dye") ? DyeColor.byName(path.substring(0, path.length() - 4), null) : null;
    }

    /** Right-click with an empty hand: sit down, and your girlfriend comes to sit with you. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown() && "board_game".equals(sitInteraction)) {
            // sneak + right-click the game table: checkers with her
            GirlFriendEntity gf = nearestGirlfriend(level, player, 10);
            if (gf != null) {
                if (level.isClientSide()) openCheckers.accept(gf);
                return InteractionResult.SUCCESS;
            }
        }
        if (player.isShiftKeyDown() && !"gaming_chair".equals(sitInteraction)) {
            // sneak + right-click: turn it a quarter turn (no breaking and placing again)
            if (!level.isClientSide()) {
                BlockState turned = state.setValue(FACING, state.getValue(FACING).getClockWise());
                level.setBlock(pos, Block.updateFromNeighbourShapes(turned, level, pos), 3);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos n = pos.relative(d);
                    BlockState ns = level.getBlockState(n);
                    if (ns.getBlock() instanceof FurnitureBlock) level.setBlock(n, Block.updateFromNeighbourShapes(ns, level, n), 3);
                }
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 1.3f);
            }
            return InteractionResult.SUCCESS;
        }
        String sitId = sitInteraction(state, level, pos, player);
        if (sitId == null) return InteractionResult.PASS;
        return startSit(level, player, sitId);
    }

    /** Which interaction right-clicking starts (null = none). Gaming chairs side by side start co-op instead of lap mode (sneak for lap mode). */
    protected String sitInteraction(BlockState state, Level level, BlockPos pos, Player player) {
        if ("gaming_chair".equals(sitInteraction) && !player.isShiftKeyDown()) {
            Direction f = state.getValue(FACING);
            if (joins(level.getBlockState(pos.relative(f.getClockWise())), f) || joins(level.getBlockState(pos.relative(f.getCounterClockWise())), f)) return "coop_gaming";
        }
        return sitInteraction;
    }

    /** Client hook: open the checkers board against her (set by the client mod). */
    public static java.util.function.Consumer<GirlFriendEntity> openCheckers = gf -> {
    };
    /** Client hook: the slow-dance rhythm game (sneak + right-click the jukebox). */
    public static java.util.function.Consumer<GirlFriendEntity> openDance = gf -> {
    };

    public static GirlFriendEntity nearestGirlfriend(Level level, Player player, double range) {
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(range), g -> g.isAlive() && g.isOwnedBy(player))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        return best;
    }

    protected InteractionResult startSit(Level level, Player player, String sitId) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        String sitInteraction = sitId;
        GirlFriendEntity best = null;
        for (GirlFriendEntity g : level.getEntitiesOfClass(GirlFriendEntity.class, player.getBoundingBox().inflate(24), g -> g.isAlive() && g.isOwnedBy(player))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        if (best == null) {
            sp.sendSystemMessage(GirlfriendText.info("Your girlfriend needs to be nearby to sit here with you~"), true);
            return InteractionResult.SUCCESS;
        }
        InteractionDef def = GirlfriendContent.interaction(sitInteraction);
        if (def == null) return InteractionResult.SUCCESS;
        String problem = best.startInteraction(sp, def, true);
        if (problem != null) sp.sendSystemMessage(GirlfriendText.info(problem), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).get2DDataValue()];
    }
}
