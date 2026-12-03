package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;
import java.util.List;

/**
 * Gathering while she follows you: ripe crops and berries (replanted), natural trees (trunk
 * upward), and ores you can see, only while she's underground and never below her own feet.
 * Everything goes into her pockets.
 */
public class GatherGoal extends Goal {
    public static final int OFF = 0, FOOD = 1, WOOD = 2, ORES = 3, ALL = 4;
    public static final String[] NAMES = {"off", "food", "wood", "ores", "everything"};
    private static final int RANGE = 10;

    private enum Kind { CROP, BERRY, LOG, ORE }

    private final GirlFriendEntity gf;
    private BlockPos target;
    private Kind kind;
    private int progress;
    private int ticks;
    private int stuck;
    private long nextSearch;
    private long lastLine = -10_000;
    private long lastFullComplaint = -10_000;

    public GatherGoal(GirlFriendEntity gf) {
        this.gf = gf;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        int mode = gf.getGatherMode();
        if (mode == OFF || !(gf.level() instanceof ServerLevel)) return false;
        if (com.beckytidus.girlfriendmod.city.Here.cityWorld(gf.level())) return false; // the city: no harvesting its farms and gardens
        Player owner = gf.getOwner();
        if (owner == null || !gf.isFollowingOwner() || gf.isSitting() || gf.isSulking() || gf.isInInteraction()) return false;
        if (gf.getTarget() != null || owner.distanceToSqr(gf) > 20 * 20) return false;
        long now = gf.getWorldTime();
        if (now < nextSearch) return false;
        nextSearch = now + 40;
        if (pocketsFull()) {
            if (now - lastFullComplaint > 2400) {
                lastFullComplaint = now;
                gf.say(gf.pick("My pockets are full! Can you take some things out?~", "I can't carry any more, hehe. Help me empty my pockets?"));
            }
            return false;
        }
        return find(mode);
    }

    @Override
    public void start() {
        gf.gathering = true;
        progress = 0;
        ticks = 0;
        stuck = 0;
        moveToTarget();
        long now = gf.getWorldTime();
        if (now - lastLine > 900 && gf.getRandom().nextFloat() < 0.6f) {
            lastLine = now;
            gf.say(startLine());
        }
    }

    @Override
    public boolean canContinueToUse() {
        return target != null && ticks < 400 && stuck < 80 && gf.getTarget() == null && !gf.isInInteraction() && !gf.isSitting() && stillValid(target);
    }

    @Override
    public void stop() {
        gf.gathering = false;
        if (target != null) gf.level().destroyBlockProgress(gf.getId(), target, -1);
        target = null;
        gf.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        if (target == null) return;
        gf.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
        double reach = kind == Kind.LOG ? 4.5 : 2.6;
        double dx = target.getX() + 0.5 - gf.getX(), dz = target.getZ() + 0.5 - gf.getZ();
        double dy = target.getY() + 0.5 - (gf.getY() + 1.0);
        if (dx * dx + dz * dz + dy * dy > reach * reach) {
            if (gf.getNavigation().isDone()) {
                stuck++;
                if (ticks % 10 == 0) moveToTarget();
            }
            return;
        }
        gf.getNavigation().stop();
        progress++;
        int need = switch (kind) {
            case CROP, BERRY -> 10;
            case LOG -> 30;
            case ORE -> 40;
        };
        if (progress % 6 == 0) gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        if (kind == Kind.LOG || kind == Kind.ORE) gf.level().destroyBlockProgress(gf.getId(), target, Math.min(9, progress * 10 / need));
        if (progress < need) return;
        harvest(target);
        progress = 0;
        // keep chopping the same trunk upward
        if (kind == Kind.LOG && gf.level().getBlockState(target.above()).is(BlockTags.LOGS)
            && !com.beckytidus.girlfriendmod.util.NaturalTree.nearBuilding(gf.level(), target.above())) {
            target = target.above();
        } else {
            target = null;
        }
    }

    // ------------------------------------------------------------------

    private void moveToTarget() {
        gf.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.9);
    }

    private boolean pocketsFull() {
        for (int i = 0; i < gf.getStorage().getContainerSize(); i++) if (gf.getStorage().getItem(i).isEmpty()) return false;
        return true;
    }

    private boolean find(int mode) {
        Level level = gf.level();
        BlockPos center = gf.blockPosition();
        boolean underground = !level.canSeeSkyFromBelowWater(center);
        BlockPos best = null;
        Kind bestKind = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = -3; y <= 6; y++) {
            for (int x = -RANGE; x <= RANGE; x++) {
                for (int z = -RANGE; z <= RANGE; z++) {
                    m.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    Kind k = classify(level, m, mode, underground, center);
                    if (k == null) continue;
                    double d = m.distSqr(center);
                    if (d < bestDist) {
                        bestDist = d;
                        best = m.immutable();
                        bestKind = k;
                    }
                }
            }
        }
        target = best;
        kind = bestKind;
        return best != null;
    }

    private Kind classify(Level level, BlockPos pos, int mode, boolean underground, BlockPos her) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return null;
        boolean food = mode == FOOD || mode == ALL;
        boolean wood = mode == WOOD || mode == ALL;
        boolean ores = mode == ORES || mode == ALL;
        if (food && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) return Kind.CROP;
        if (food && state.getBlock() instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) >= 2) return Kind.BERRY;
        if (wood && !underground && isTreeBase(level, pos, state)) return Kind.LOG;
        if (ores && underground && pos.getY() >= her.getY() && isOre(state) && exposed(level, pos)) return Kind.ORE;
        return null;
    }

    private boolean stillValid(BlockPos pos) {
        BlockState state = gf.level().getBlockState(pos);
        return switch (kind) {
            case CROP -> state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
            case BERRY -> state.getBlock() instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) >= 2;
            case LOG -> state.is(BlockTags.LOGS) && !com.beckytidus.girlfriendmod.util.NaturalTree.nearBuilding(gf.level(), pos);
            case ORE -> isOre(state);
        };
    }

    /** A real tree, never something you built (see NaturalTree). */
    private static boolean isTreeBase(Level level, BlockPos pos, BlockState state) {
        return com.beckytidus.girlfriendmod.util.NaturalTree.isTreeBase(level, pos, state);
    }

    private static boolean isOre(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_ore");
    }

    private static boolean exposed(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) if (level.isEmptyBlock(pos.relative(d))) return true;
        return false;
    }

    private void harvest(BlockPos pos) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        BlockState state = level.getBlockState(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos));
        switch (kind) {
            case CROP -> {
                CropBlock crop = (CropBlock) state.getBlock();
                // keep one seed back to replant
                Block block = state.getBlock();
                for (ItemStack drop : drops) {
                    if (drop.is(block.asItem())) {
                        drop.shrink(1);
                        break;
                    }
                }
                level.setBlock(pos, crop.getStateForAge(0), 3);
            }
            case BERRY -> level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, 1), 3);
            default -> level.destroyBlock(pos, false, gf, 512);
        }
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            String name = drop.getHoverName().getString();
            if (!gf.keepItem(drop)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), drop);
            if (kind == Kind.ORE && name.toLowerCase().contains("diamond")) gf.say(gf.pick("DIAMONDS!! Look look look!", "*gasps* Diamonds! For us!"));
        }
    }

    private String startLine() {
        return switch (kind) {
            case CROP -> gf.pick("Ooh, these are ripe! I'll grab them~", "Harvest time! I'll replant them too.", "Snacks growing right here, hehe.");
            case BERRY -> gf.pick("Berries! *picks carefully* Ow, pokey!", "Sweet berries for my sweetie~");
            case LOG -> gf.pick("Timber! Hehe, I'll get us some wood.", "Watch me chop this tree, I'm strong!", "Wood for our future house~");
            case ORE -> gf.pick("Ooh, sparkly rocks! I'll mine that.", "Is that iron? I'm getting it!", "Caves are spooky but shiny~");
        };
    }
}
