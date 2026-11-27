package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Light Switch: put it on a wall. The house modules hide redstone dust in the layer above the ceiling lamps; each module
 * has one hidden "power spot" (smooth stone = off, redstone block = on). Flipping the switch follows the hidden dust
 * and turns every power spot it reaches on or off - one module, or several if their lights are linked.
 */
public class LightSwitchBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public LightSwitchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) face = context.getHorizontalDirection().getOpposite();
        BlockState st = defaultBlockState().setValue(FACING, face.getOpposite());
        return st.canSurvive(context.getLevel(), context.getClickedPos()) ? st : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction wall = state.getValue(FACING);
        BlockPos w = pos.relative(wall);
        return level.getBlockState(w).isFaceSturdy(level, w, wall.getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case NORTH -> Block.box(5, 4, 0, 11, 12, 2);
            case SOUTH -> Block.box(5, 4, 14, 11, 12, 16);
            case WEST -> Block.box(0, 4, 5, 2, 12, 11);
            default -> Block.box(14, 4, 5, 16, 12, 11);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        int n = flip(sl, pos, state, !state.getValue(POWERED));
        if (n == 0 && player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendSystemMessage(Component.literal("No Light Panels in this room yet~").withColor(0xFF9FD0), true);
        return InteractionResult.SUCCESS;
    }

    /** Turn the lights on/off. Returns how many modules it reached. */
    public static int flip(ServerLevel level, BlockPos pos, BlockState state, boolean on) {
        level.setBlock(pos, state.setValue(POWERED, on), 3);
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6f, on ? 1.2f : 0.9f);
        List<BlockPos> spots = spots(level, pos); // older houses: hidden redstone above the ceiling still works
        for (BlockPos s : spots) level.setBlock(s, on ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState(), 3);
        List<BlockPos> panels = roomPanels(level, pos);
        for (BlockPos p : panels) {
            BlockState ps = level.getBlockState(p);
            if (ps.getValue(LightPanelBlock.LIT) != on) level.setBlock(p, ps.setValue(LightPanelBlock.LIT, on), 3);
        }
        return spots.size() + panels.size();
    }

    /** Every Light Panel touching the room this switch is in (the air around it, up to a big room's worth). */
    public static List<BlockPos> roomPanels(Level level, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(pos.immutable()));
        while (!todo.isEmpty() && seen.size() < 6000) {
            BlockPos p = todo.poll();
            if (!seen.add(p)) continue;
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (seen.contains(q) || Math.abs(q.getX() - pos.getX()) > 24 || Math.abs(q.getZ() - pos.getZ()) > 24 || Math.abs(q.getY() - pos.getY()) > 12) continue;
                BlockState st = level.getBlockState(q);
                if (st.getBlock() instanceof LightPanelBlock) {
                    if (!out.contains(q)) out.add(q.immutable());
                } else if (st.getCollisionShape(level, q).isEmpty() && !st.is(Blocks.WATER)) {
                    todo.add(q.immutable());
                }
            }
        }
        return out;
    }

    /** The hidden power spots connected to the dust above this switch. */
    public static List<BlockPos> spots(Level level, BlockPos pos) {
        BlockPos start = null;
        search:
        for (int dy = 1; dy <= 7; dy++) {
            for (int r = 0; r <= 6; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos p = pos.offset(dx, dy, dz);
                        if (level.getBlockState(p).is(Blocks.REDSTONE_WIRE)) {
                            start = p;
                            break search;
                        }
                    }
                }
            }
        }
        List<BlockPos> out = new ArrayList<>();
        if (start == null) return out;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(start));
        while (!todo.isEmpty() && seen.size() < 2000) {
            BlockPos p = todo.poll();
            if (!seen.add(p)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                BlockState st = level.getBlockState(q);
                if (st.is(Blocks.REDSTONE_WIRE)) {
                    if (!seen.contains(q)) todo.add(q);
                } else if ((st.is(Blocks.SMOOTH_STONE) || st.is(Blocks.REDSTONE_BLOCK)) && !out.contains(q)) {
                    out.add(q.immutable());
                }
            }
        }
        return out;
    }
}
