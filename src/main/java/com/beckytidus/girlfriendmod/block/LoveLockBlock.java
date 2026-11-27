package com.beckytidus.girlfriendmod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A heart padlock you hang together: on a fence, railing, chain or bars it hooks around the post (POST), on a wall it
 * hangs flat. FACING points away from what it hangs on.
 */
public class LoveLockBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty POST = BooleanProperty.create("post");

    public LoveLockBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POST, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POST);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        BlockPos support = context.getClickedPos().relative(face.getOpposite());
        return defaultBlockState().setValue(FACING, face).setValue(POST, isPost(context.getLevel().getBlockState(support)));
    }

    /** Hung together: she squeals, and remembers the spot. */
    @Override
    public void setPlacedBy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (level.isClientSide() || !(placer instanceof net.minecraft.server.level.ServerPlayer p)) return;
        com.beckytidus.girlfriendmod.entity.GirlFriendEntity gf = FurnitureBlock.nearestGirlfriend(level, p, 10);
        if (gf == null) return;
        gf.life().loveSpots().remember("lock", pos, level);
        gf.say(gf.pick("*clicks the lock shut and throws the key away* Now you're stuck with me forever~ 💕",
            "*hangs it with you, hands over yours* Our love lock... I'm going to visit it all the time.",
            "Locked! *kisses your cheek* Nobody can open it. Not ever."));
        gf.setExpression(com.beckytidus.girlfriendmod.entity.GirlFriendEntity.FACE_BLUSH, 100);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HAPPY, 40);
        if (level instanceof net.minecraft.server.level.ServerLevel sl)
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0);
        gf.life().diary("We hung a love lock together and threw away the key. Forever, then~");
    }

    /** Thin things a lock can hook around. */
    public static boolean isPost(BlockState s) {
        String n = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return n.endsWith("fence") || n.endsWith("_bars") || n.endsWith("chain") || n.endsWith("_wall") || n.endsWith("pane") || n.endsWith("fence_gate");
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(5, 3, 0, 11, 12, 3);
            case WEST -> Block.box(13, 3, 5, 16, 12, 11);
            case EAST -> Block.box(0, 3, 5, 3, 12, 11);
            default -> Block.box(5, 3, 13, 11, 12, 16);
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
