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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A glowing, animated advert made of tiles: a billboard (6 wide, 3 tall) or a tall video wall on a skyscraper (4 x 8).
 * Placing one fills in the whole board up and to the right (where there's room). Sneak + right-click any tile to
 * switch the whole board to the next advert.
 */
public class AdPanelBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public final int w, h, ads;
    private final IntegerProperty tx, ty, ad;

    /** Block properties must exist before the super constructor runs, so they're passed in through this holder. */
    private static int[] pending;

    public static AdPanelBlock make(Properties p, int w, int h, int ads) {
        pending = new int[]{w, h, ads};
        return new AdPanelBlock(p, w, h, ads);
    }

    private AdPanelBlock(Properties properties, int w, int h, int ads) {
        super(properties);
        this.w = w;
        this.h = h;
        this.ads = ads;
        this.tx = txProp;
        this.ty = tyProp;
        this.ad = adProp;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(tx, 0).setValue(ty, 0).setValue(ad, 0));
    }

    private IntegerProperty txProp, tyProp, adProp;

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        int[] d = pending;
        txProp = IntegerProperty.create("tx", 0, d[0] - 1);
        tyProp = IntegerProperty.create("ty", 0, d[1] - 1);
        adProp = IntegerProperty.create("ad", 0, d[2] - 1);
        builder.add(FACING, txProp, tyProp, adProp);
    }

    public IntegerProperty txProperty() {
        return tx;
    }

    public IntegerProperty tyProperty() {
        return ty;
    }

    public IntegerProperty adProperty() {
        return ad;
    }

    /** One tile of this board, facing {@code facing} (the side people look at). */
    public BlockState tile(Direction facing, int x, int y, int which) {
        return defaultBlockState().setValue(FACING, facing).setValue(tx, x).setValue(ty, y).setValue(ad, Math.floorMod(which, ads));
    }

    /** To the right as you stand in front of it, looking at it. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) return;
        Direction f = state.getValue(FACING), r = right(f);
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                if (x == 0 && y == 0) continue;
                BlockPos p = pos.relative(r, x).above(y);
                if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, tile(f, x, y, 0), 3);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            Direction f = state.getValue(FACING), r = right(f);
            BlockPos origin = pos.relative(r, -state.getValue(tx)).below(state.getValue(ty));
            int next = (state.getValue(ad) + 1) % ads;
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) {
                    BlockPos p = origin.relative(r, x).above(y);
                    BlockState s = level.getBlockState(p);
                    if (s.is(this) && s.getValue(FACING) == f) level.setBlock(p, s.setValue(ad, next), 3);
                }
            }
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        return InteractionResult.SUCCESS;
    }
}
