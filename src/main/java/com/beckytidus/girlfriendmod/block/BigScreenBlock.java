package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A screen panel for the wall. Panels side by side join into one big screen (any rectangle up to 12 x 8) that shows
 * your PC's monitor live, like a giant second display. Right-click: on / off. Sneak + right-click: next monitor.
 */
public class BigScreenBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape[] SHAPES = {
        Block.box(0, 0, 15, 16, 16, 16), // facing north: on the south wall
        Block.box(0, 0, 0, 16, 16, 1),   // south
        Block.box(15, 0, 0, 16, 16, 16), // west
        Block.box(0, 0, 0, 1, 16, 16)    // east
    };

    public BigScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPES[1];
            case WEST -> SHAPES[2];
            case EAST -> SHAPES[3];
            default -> SHAPES[0];
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BigScreenBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            // join the screen next to it (it takes on that screen's power and monitor)
            boolean on = false;
            int monitor = 0;
            Direction right = state.getValue(FACING).getCounterClockWise();
            for (BlockPos n : new BlockPos[]{pos.relative(right), pos.relative(right.getOpposite()), pos.above(), pos.below()}) {
                if (level.getBlockEntity(n) instanceof BigScreenBlockEntity o && level.getBlockState(n).getValue(FACING) == state.getValue(FACING)) {
                    on = o.on;
                    monitor = o.monitor;
                    break;
                }
            }
            BigScreenBlockEntity.layout(level, pos, on, monitor);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockState r = super.playerWillDestroy(level, pos, state, player);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BigScreenBlockEntity be) {
            // the rest of the wall becomes its own screen(s)
            boolean on = be.on;
            int monitor = be.monitor;
            Direction right = state.getValue(FACING).getCounterClockWise();
            com.beckytidus.girlfriendmod.util.Later.run(1, () -> {
                for (BlockPos n : new BlockPos[]{pos.relative(right), pos.relative(right.getOpposite()), pos.above(), pos.below()})
                    if (level.getBlockEntity(n) instanceof BigScreenBlockEntity) BigScreenBlockEntity.layout(level, n, on, monitor);
            });
        }
        return r;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof BigScreenBlockEntity be)) return InteractionResult.SUCCESS;
        boolean on = be.on;
        int monitor = be.monitor;
        if (player.isShiftKeyDown()) {
            monitor = (monitor + 1) % 4;
            on = true;
        } else on = !on;
        int n = BigScreenBlockEntity.layout(level, pos, on, monitor);
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6f, on ? 1.4f : 0.8f);
        if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info(on
            ? "🖥 Screen on: your PC's monitor " + (monitor + 1) + " (" + n + " panels). Sneak + right-click for the next monitor."
            : "🖥 Screen off"), true);
        return InteractionResult.SUCCESS;
    }
}
