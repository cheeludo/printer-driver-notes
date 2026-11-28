package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.interaction.Meals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/**
 * Dinner plates on the table. She sets them at mealtime with breakfast, lunch or dinner on them. One block over a
 * 1-wide table holds both plates ({@link #DOUBLE}); on a 2-wide table each side gets its own. After eating they're
 * left DIRTY: right-click to pick them up (as Dirty Plates) and wash them at a kitchen sink for her. Empty plates
 * pick up clean.
 */
public class PlateBlock extends Block {
    public enum Meal implements StringRepresentable {
        EMPTY, BREAKFAST, LUNCH, DINNER, DIRTY;

        public boolean hasFood() {
            return this == BREAKFAST || this == LUNCH || this == DINNER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Meal> MEAL = EnumProperty.create("meal", Meal.class);
    public static final BooleanProperty DOUBLE = BooleanProperty.create("double");
    private static final VoxelShape SINGLE_SHAPE = Block.box(3, 0, 3, 13, 2, 13);
    private static final VoxelShape DOUBLE_SHAPE = Block.box(1, 0, 1, 15, 2, 15);

    public PlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MEAL, Meal.EMPTY).setValue(DOUBLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MEAL, DOUBLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(DOUBLE) ? DOUBLE_SHAPE : SINGLE_SHAPE;
    }

    /** Right-click a plate with food on it: sit down and eat together (or by yourself if she isn't around). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Meal meal = state.getValue(MEAL);
        if (!meal.hasFood()) {
            // clear the table: dirty plates go in your hands to wash, clean ones just come back
            if (!level.isClientSide()) {
                int n = state.getValue(DOUBLE) ? 2 : 1;
                net.minecraft.world.item.ItemStack got = new net.minecraft.world.item.ItemStack(meal == Meal.DIRTY
                    ? com.beckytidus.girlfriendmod.registry.ItemRegistry.DIRTY_PLATES : asItem(), n);
                level.removeBlock(pos, false);
                if (!player.getInventory().add(got)) player.drop(got, false, net.minecraft.util.Prediction.SERVER_ONLY);
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.DECORATED_POT_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 1.3f);
                if (meal == Meal.DIRTY && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("Dirty plates: wash them at a kitchen sink").withColor(0x9FD8FF), true);
                    com.beckytidus.girlfriendmod.entity.GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, player, 10);
                    if (gf != null && gf.getRandom().nextInt(2) == 0)
                        gf.say(gf.pick("You're clearing the table? ...Marry me~", "*watches you stack the plates* Look at you, so helpful ♥", "Leave them, I can- ...okay, thank you ♥"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) Meals.usePlate(level, pos, player);
        return InteractionResult.SUCCESS;
    }
}
