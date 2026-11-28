package com.beckytidus.girlfriendmod.block;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The hi-fi: an amplifier you wire speakers, subwoofers and a wall TV to (with the speaker cable, or "Link nearby"
 * on the amp), then play your own songs through all of them at once. Speakers can be the left or right channel
 * (right-click to switch), subwoofers play only the bass, and the TV shows a visualizer while it plays.
 */
public final class HifiBlocks {
    private HifiBlocks() {
    }

    /** Anything the amp can play through. */
    /** A speaker, sub or TV was put down: it wires itself to the nearest amp with room (within 16 blocks). */
    public static void autoWire(Level level, BlockPos pos, LivingEntity placer) {
        if (level.isClientSide()) return;
        HifiBlockEntity best = null;
        double bestD = 16 * 16;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-16, -6, -16), pos.offset(16, 6, 16))) {
            if (!(level.getBlockEntity(p) instanceof HifiBlockEntity amp) || amp.links.size() >= HifiBlockEntity.MAX) continue;
            double d = p.distSqr(pos);
            if (d < bestD) {
                bestD = d;
                best = amp;
            }
        }
        if (best == null) return;
        if (!best.links.contains(pos)) best.toggle(pos);
        if (placer instanceof ServerPlayer sp)
            sp.sendSystemMessage(GirlfriendText.info("🔊 Wired to the amp (" + best.links.size() + " connected)"), true);
    }

    /** A speaker, sub or TV was broken: every amp nearby forgets it (the music carries on without it). */
    public static void unwire(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-16, -6, -16), pos.offset(16, 6, 16))) {
            if (level.getBlockEntity(p) instanceof HifiBlockEntity amp && amp.links.contains(pos)) {
                amp.toggle(pos);
                n++;
            }
        }
        if (n > 0 && player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("🔇 Unplugged from the amp"), true);
    }

    public interface Output {
        /** "mix", "left", "right", "sub" or "tv". */
        String kind(BlockState state);
    }

    public enum Channel implements StringRepresentable {
        MIX, LEFT, RIGHT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String label() {
            return switch (this) {
                case LEFT -> "Left";
                case RIGHT -> "Right";
                default -> "Both (mono)";
            };
        }
    }

    public static final EnumProperty<Channel> CHANNEL = EnumProperty.create("channel", Channel.class);

    // ---------------------------------------------------------------- the amplifier

    public static class Amp extends FurnitureBlock implements EntityBlock {
        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (isCable(stack)) return InteractionResult.PASS; // the cable's own click wires it
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }


        /** Client hook: open the hi-fi screen for the amp here. */
        public static java.util.function.Consumer<BlockPos> openScreen = pos -> {
        };

        public Amp(Properties p) {
            super(p, false, false, null, new double[]{1, 0, 3, 15, 6, 14});
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) openScreen.accept(pos);
            else {
                HifiBlockEntity be = HifiBlockEntity.at(level, pos);
                if (be != null) be.prune();
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new HifiBlockEntity(pos, state);
        }
    }

    // ---------------------------------------------------------------- speakers and subwoofers

    public static class Speaker extends FurnitureBlock implements EntityBlock, Output {
        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            autoWire(level, pos, placer);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            unwire(level, pos, player);
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (isCable(stack)) return InteractionResult.PASS; // the cable's own click wires it
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }


        public Speaker(Properties p, double[]... boxes) {
            super(p, false, true, null, boxes);
            registerDefaultState(defaultBlockState().setValue(CHANNEL, Channel.MIX));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CHANNEL);
        }

        @Override
        public String kind(BlockState state) {
            return state.getValue(CHANNEL).getSerializedName();
        }

        /** Right-click: left / right / both. */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                Channel next = Channel.values()[(state.getValue(CHANNEL).ordinal() + 1) % Channel.values().length];
                level.setBlock(pos, state.setValue(CHANNEL, next), 3);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, 1.5f);
                if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("🔊 Speaker channel: " + next.label()), true);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new HifiOutputBlockEntity(pos, state);
        }
    }

    public static class Subwoofer extends FurnitureBlock implements EntityBlock, Output {
        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            autoWire(level, pos, placer);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            unwire(level, pos, player);
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (isCable(stack)) return InteractionResult.PASS; // the cable's own click wires it
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }


        public Subwoofer(Properties p, double[]... boxes) {
            super(p, false, true, null, boxes);
        }

        @Override
        public String kind(BlockState state) {
            return "sub";
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(GirlfriendText.info("🔈 Subwoofer: plays the bass. Wire it to an amp with the speaker cable."), true);
            return InteractionResult.SUCCESS;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new HifiOutputBlockEntity(pos, state);
        }
    }

    // ---------------------------------------------------------------- the wall TV (hangs on a wall, 3 x 2 blocks of screen)

    public static class WallTv extends Block implements EntityBlock, Output {
        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            autoWire(level, pos, placer);
        }

        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            unwire(level, pos, player);
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (isCable(stack)) return InteractionResult.PASS; // the cable's own click wires it
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }


        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty LIT = BlockStateProperties.LIT;
        private static final VoxelShape[] SHAPES = new VoxelShape[4];

        static {
            // flat against the wall behind it (the screen faces FACING)
            SHAPES[Direction.SOUTH.get2DDataValue()] = Block.box(0, 0, 0, 16, 16, 2);
            SHAPES[Direction.NORTH.get2DDataValue()] = Block.box(0, 0, 14, 16, 16, 16);
            SHAPES[Direction.EAST.get2DDataValue()] = Block.box(0, 0, 0, 2, 16, 16);
            SHAPES[Direction.WEST.get2DDataValue()] = Block.box(14, 0, 0, 16, 16, 16);
        }

        public WallTv(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, LIT);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            // clicked the side of a wall: hang it there; otherwise face you
            Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
            return defaultBlockState().setValue(FACING, facing);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPES[state.getValue(FACING).get2DDataValue()];
        }

        @Override
        public String kind(BlockState state) {
            return "tv";
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                boolean on = !state.getValue(LIT);
                level.setBlock(pos, state.setValue(LIT, on), 3);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, on ? 1.4f : 0.9f);
            }
            return InteractionResult.SUCCESS;
        }

        /** Where to sit to watch it. */
        public static BlockPos watchSpot(BlockState state, BlockPos pos) {
            return pos.relative(state.getValue(FACING), 3).below();
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new HifiOutputBlockEntity(pos, state);
        }
    }

    // ---------------------------------------------------------------- the speaker cable

    /** Click the amp, then click speakers / subwoofers / TVs to wire them in (click a wired one again to unplug it). */
    public static class Cable extends Item {
        private static final Map<UUID, BlockPos> PICKED = new ConcurrentHashMap<>();

        public Cable(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            BlockPos pos = ctx.getClickedPos();
            BlockState st = level.getBlockState(pos);
            if (!(ctx.getPlayer() instanceof ServerPlayer player)) return st.getBlock() instanceof Amp || st.getBlock() instanceof Output ? InteractionResult.SUCCESS : InteractionResult.PASS;
            if (st.getBlock() instanceof Amp) {
                PICKED.put(player.getUUID(), pos.immutable());
                HifiBlockEntity be = HifiBlockEntity.at(level, pos);
                int n = be == null ? 0 : be.links.size();
                player.sendSystemMessage(GirlfriendText.info("🔌 Cable plugged into the amp (" + n + "/" + HifiBlockEntity.MAX + " wired). Now click speakers, subwoofers or a TV."), true);
                level.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.7f, 1.2f);
                return InteractionResult.SUCCESS;
            }
            if (!(st.getBlock() instanceof Output)) return InteractionResult.PASS;
            BlockPos amp = PICKED.get(player.getUUID());
            HifiBlockEntity be = amp == null ? null : HifiBlockEntity.at(level, amp);
            if (be == null) {
                player.sendSystemMessage(GirlfriendText.info("🔌 Click the amplifier first, then the speakers~"), true);
                return InteractionResult.SUCCESS;
            }
            if (amp.distSqr(pos) > 32 * 32) {
                player.sendSystemMessage(GirlfriendText.info("🔌 Too far from the amp (32 blocks max)."), true);
                return InteractionResult.SUCCESS;
            }
            int r = be.toggle(pos);
            String what = st.getBlock() instanceof WallTv ? "TV" : st.getBlock() instanceof Subwoofer ? "Subwoofer" : "Speaker";
            player.sendSystemMessage(GirlfriendText.info(r > 0 ? "🔌 " + what + " wired in ✔ (" + be.links.size() + "/" + HifiBlockEntity.MAX + ")"
                : r < 0 ? "🔌 " + what + " unplugged (" + be.links.size() + "/" + HifiBlockEntity.MAX + ")" : "🔌 The amp is full (" + HifiBlockEntity.MAX + " max)."), true);
            if (r > 0 && level instanceof ServerLevel sl) wireFx(sl, amp, pos);
            level.playSound(null, pos, r > 0 ? SoundEvents.TRIPWIRE_ATTACH : SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 0.7f, 1.2f);
            return InteractionResult.SUCCESS;
        }

        /** A little line of sparkles from the amp to the speaker. */
        public static void wireFx(ServerLevel level, BlockPos a, BlockPos b) {
            int steps = (int) Math.max(4, Math.sqrt(a.distSqr(b)) * 2);
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, a.getX() + 0.5 + (b.getX() - a.getX()) * t, a.getY() + 0.5 + (b.getY() - a.getY()) * t,
                    a.getZ() + 0.5 + (b.getZ() - a.getZ()) * t, 1, 0, 0, 0, 0);
            }
        }
    }

    /** True if the stack is the speaker cable (so its click doesn't open the amp screen). */
    public static boolean isCable(ItemStack stack) {
        return stack.is(ItemRegistry.SPEAKER_CABLE);
    }

}
