package com.beckytidus.girlfriendmod.zone;

import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * When she's told to wait and has an area: she stays inside it and does her job there
 * (lounge about, farm the crops, tidy dropped items into chests, or protect it).
 */
public class ZoneGoal extends Goal {
    private final GirlFriendEntity gf;
    private int cooldown;
    private BlockPos walkTo;
    private BlockPos work;
    private ItemEntity pickup;
    private int lineCooldown = 200;
    private int sitTicks;

    public ZoneGoal(GirlFriendEntity gf) {
        this.gf = gf;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return gf.isZoneWorking() && gf.getTarget() == null && !gf.life().chores().isBuilding();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        gf.getNavigation().stop();
        visitPos = null;
        visitAction = null;
        if (!carry.isEmpty()) {
            if (!gf.keepItem(carry)) Containers.dropItemStack(gf.level(), gf.getX(), gf.getY(), gf.getZ(), carry);
            carry = ItemStack.EMPTY;
        }
        walkTo = null;
        work = null;
        pickup = null;
        if (sitTicks > 0) {
            sitTicks = 0;
            gf.setSittingState(false);
        }
    }

    @Override
    public void tick() {
        if (!(gf.level() instanceof ServerLevel level)) return;
        if (--lineCooldown <= 0) {
            lineCooldown = 1200 + gf.getRandom().nextInt(1200);
            if (gf.getRandom().nextInt(3) == 0) gf.say(jobLine());
        }
        // outside her area: go back in
        if (!gf.inZone(gf.blockPosition())) {
            if (cooldown-- <= 0) {
                cooldown = 20;
                BlockPos back = nearestZoneSpot(level, 48);
                if (back != null) gf.getNavigation().moveTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5, 1.0);
            }
            return;
        }
        switch (gf.getZoneJob()) {
            case GirlFriendEntity.JOB_FARM -> farm(level);
            case GirlFriendEntity.JOB_TIDY -> tidy(level);
            case GirlFriendEntity.JOB_PROTECT -> protect(level);
            case GirlFriendEntity.JOB_COOK -> cook(level);
            case GirlFriendEntity.JOB_SORT -> sort(level);
            case GirlFriendEntity.JOB_ANIMALS -> animals(level);
            case GirlFriendEntity.JOB_TREES, GirlFriendEntity.JOB_PATHS -> lounge(level); // retired jobs
            case GirlFriendEntity.JOB_HOME -> {
                // take care of everything: a little farming, cooking and tidying in turns
                switch ((int) ((gf.level().getGameTime() / 1200) % 4)) {
                    case 0 -> farm(level);
                    case 1 -> cook(level);
                    case 2 -> tidy(level);
                    default -> lounge(level);
                }
            }
            default -> lounge(level);
        }
    }

    // ---------------------------------------------------------------- tree farm

    private static boolean isLog(BlockState st) {
        return st.is(net.minecraft.tags.BlockTags.LOGS) && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().startsWith("stripped_");
    }

    /** A tree trunk base: a log on dirt with leaves somewhere above (so she never chops your log cabin). */
    private boolean treeBase(ServerLevel level, BlockPos pos, BlockState st) {
        return isLog(st) && com.beckytidus.girlfriendmod.util.NaturalTree.isTreeBase(level, pos, st);
    }

    private static String saplingFor(String logPath) {
        String wood = logPath.replace("_log", "").replace("_stem", "");
        return switch (wood) {
            case "mangrove" -> "mangrove_propagule";
            case "crimson", "warped" -> "";
            default -> wood + "_sapling";
        };
    }

    private void trees(ServerLevel level) {
        if (visiting()) return;
        if (work != null) {
            BlockState st = level.getBlockState(work);
            if (!isLog(st) || !gf.inZone(work)) {
                work = null;
            } else if (gf.distanceToSqr(work.getX() + 0.5, work.getY(), work.getZ() + 0.5) < 3.0 * 3.0) {
                chop(level, work, st);
                work = null;
                cooldown = 20;
            } else if (gf.tickCount % 20 == 0) {
                gf.getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() + 0.5, 1.0);
            }
            return;
        }
        if (cooldown-- > 0) return;
        cooldown = 40;
        // 1. pick up saplings, sticks and apples the leaves dropped
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, gf.getBoundingBox().inflate(16, 4, 16), e -> e.isAlive() && gf.inZone(e.blockPosition()))) {
            String p = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getPath();
            if (!(p.endsWith("_sapling") || p.equals("mangrove_propagule") || p.equals("stick") || p.equals("apple") || p.endsWith("_log"))) continue;
            visit(item.blockPosition(), () -> {
                if (!item.isAlive()) return;
                ItemStack stack = item.getItem().copy();
                if (gf.keepItem(stack)) item.discard();
                else item.setItem(stack);
            });
            return;
        }
        // 2. chop a grown tree
        work = findNearest(level, 16, 4, (pos, state) -> treeBase(level, pos, state));
        if (work != null) {
            gf.getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() + 0.5, 1.0);
            return;
        }
        // 3. plant saplings on open grass, spaced out
        if (plantSapling(level)) return;
        // 4. put the logs away
        if (!depositWhere(level, s -> !s.isEmpty() && (s.is(ItemTags.LOGS) || s.is(Items.STICK) || s.is(Items.APPLE)))) stroll(level);
    }

    private void chop(ServerLevel level, BlockPos base, BlockState baseState) {
        String logPath = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(baseState.getBlock()).getPath();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>(List.of(base));
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        int n = 0;
        while (!todo.isEmpty() && n < 96) {
            BlockPos p = todo.poll();
            if (!seen.add(p)) continue;
            BlockState st = level.getBlockState(p);
            if (!isLog(st) || com.beckytidus.girlfriendmod.util.NaturalTree.nearBuilding(level, p)) continue;
            for (ItemStack drop : Block.getDrops(st, level, p, null)) if (!gf.keepItem(drop)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), drop);
            level.destroyBlock(p, false, gf);
            n++;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 1, 1))) if (!seen.contains(q)) todo.add(q.immutable());
        }
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        gf.life().extras().did("chopped", n);
        // replant right away
        String sap = saplingFor(logPath);
        if (!sap.isEmpty() && level.getBlockState(base).isAir() && level.getBlockState(base.below()).is(net.minecraft.tags.BlockTags.DIRT)) {
            net.minecraft.world.item.Item sapItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(sap));
            if (gf.life().helper().take(sapItem, 1) && sapItem instanceof net.minecraft.world.item.BlockItem bi) level.setBlock(base, bi.getBlock().defaultBlockState(), 3);
        }
        if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("TIMBER! *giggles*", "*wipes her brow* One more tree down~ I'll plant a new one!", "Lumberjack girlfriend at your service~"));
    }

    private boolean plantSapling(ServerLevel level) {
        SimpleContainer pockets = gf.getStorage();
        int slot = -1;
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            String p = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(pockets.getItem(i).getItem()).getPath();
            if (p.endsWith("_sapling") && pockets.getItem(i).getItem() instanceof net.minecraft.world.item.BlockItem) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return false;
        var r = gf.getRandom();
        for (int tries = 0; tries < 24; tries++) {
            int x = gf.getBlockX() + r.nextInt(25) - 12, z = gf.getBlockZ() + r.nextInt(25) - 12;
            if (!gf.inZone(new BlockPos(x, 0, z))) continue;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.DIRT) || level.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.FARMLAND)) continue;
            if (!level.canSeeSky(p)) continue;
            boolean crowded = false;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 3, 3))) {
                BlockState st = level.getBlockState(q);
                if (isLog(st) || st.is(net.minecraft.tags.BlockTags.SAPLINGS)) {
                    crowded = true;
                    break;
                }
            }
            if (crowded) continue;
            int s = slot;
            BlockPos target = p.immutable();
            visit(target, () -> {
                ItemStack sap = pockets.getItem(s);
                if (!(sap.getItem() instanceof net.minecraft.world.item.BlockItem bi) || !level.getBlockState(target).isAir()) return;
                level.setBlock(target, bi.getBlock().defaultBlockState(), 3);
                sap.shrink(1);
                pockets.setChanged();
                level.playSound(null, target, net.minecraft.sounds.SoundEvents.GRASS_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1f);
            });
            return true;
        }
        return false;
    }

    /** Put pocket items matching the test into a chest in the area. True while she's busy doing it. */
    private boolean depositWhere(ServerLevel level, java.util.function.Predicate<ItemStack> test) {
        SimpleContainer pockets = gf.getStorage();
        boolean has = false;
        for (int i = 0; i < pockets.getContainerSize(); i++) if (test.test(pockets.getItem(i))) has = true;
        if (!has) return false;
        BlockPos chest = findNearest(level, 16, 4, (pos, state) -> isStorage(level.getBlockEntity(pos)));
        if (chest == null) return false;
        visit(chest, () -> {
            if (!(level.getBlockEntity(chest) instanceof Container box)) return;
            for (int i = 0; i < pockets.getContainerSize(); i++) {
                ItemStack st = pockets.getItem(i);
                if (test.test(st)) pockets.setItem(i, insert(box, st.copy()));
            }
            pockets.setChanged();
            box.setChanged();
        });
        return true;
    }

    // ---------------------------------------------------------------- jobs

    private void lounge(ServerLevel level) {
        if (sitTicks > 0) {
            if (--sitTicks == 0) gf.setSittingState(false);
            return;
        }
        if (cooldown-- > 0) return;
        cooldown = 160 + gf.getRandom().nextInt(200);
        if (gf.getRandom().nextInt(4) == 0) {
            gf.getNavigation().stop();
            gf.setSittingState(true);
            sitTicks = 300 + gf.getRandom().nextInt(400);
            return;
        }
        stroll(level);
    }

    private void farm(ServerLevel level) {
        if (work != null) {
            if (!ripe(level.getBlockState(work)) || !gf.inZone(work)) {
                work = null;
            } else if (gf.distanceToSqr(work.getX() + 0.5, work.getY(), work.getZ() + 0.5) < 2.6 * 2.6) {
                harvest(level, work);
                work = null;
                cooldown = 10;
            } else if (gf.tickCount % 20 == 0) {
                gf.getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() + 0.5, 1.0);
            }
            return;
        }
        if (cooldown-- > 0) return;
        cooldown = 40;
        work = findNearest(level, 16, 4, (pos, state) -> ripe(state));
        if (work == null) {
            if (!depositAll(level, true)) stroll(level);
        } else {
            gf.getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() + 0.5, 1.0);
        }
    }

    private void tidy(ServerLevel level) {
        if (pickup != null) {
            if (!pickup.isAlive() || !gf.inZone(pickup.blockPosition())) {
                pickup = null;
            } else if (gf.distanceToSqr(pickup) < 2.0 * 2.0) {
                ItemStack stack = pickup.getItem().copy();
                if (gf.keepItem(stack)) {
                    pickup.discard();
                } else {
                    pickup.setItem(stack);
                }
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                pickup = null;
            } else if (gf.tickCount % 20 == 0) {
                gf.getNavigation().moveTo(pickup, 1.0);
            }
            return;
        }
        if (cooldown-- > 0) return;
        cooldown = 40;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, gf.getBoundingBox().inflate(16, 4, 16), e -> e.isAlive() && gf.inZone(e.blockPosition()))) {
            if (pickup == null || item.distanceToSqr(gf) < pickup.distanceToSqr(gf)) pickup = item;
        }
        if (pickup != null) {
            gf.getNavigation().moveTo(pickup, 1.0);
        } else if (!depositAll(level, false)) {
            stroll(level);
        }
    }

    private void protect(ServerLevel level) {
        if (cooldown-- > 0) return;
        cooldown = 20;
        Monster nearest = null;
        for (Monster m : level.getEntitiesOfClass(Monster.class, gf.getBoundingBox().inflate(20, 6, 20), m -> m.isAlive() && gf.inZone(m.blockPosition()))) {
            if (nearest == null || m.distanceToSqr(gf) < nearest.distanceToSqr(gf)) nearest = m;
        }
        if (nearest != null) {
            if (gf.getTarget() != nearest) gf.life().extras().did("monsters", 1);
            gf.setTarget(nearest);
            if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("Get away from our home!", "Not on my watch!", "Shoo! This is OUR place!"));
            return;
        }
        if (gf.getRandom().nextInt(6) == 0) stroll(level);
    }

    // ---------------------------------------------------------------- cooking and sorting (walk somewhere, then do something there)

    private BlockPos visitPos;
    private Runnable visitAction;
    private ItemStack carry = ItemStack.EMPTY;

    /** True while she's on her way somewhere (or just did the thing there). */
    private boolean visiting() {
        if (visitPos == null) return false;
        if (gf.distanceToSqr(visitPos.getX() + 0.5, visitPos.getY(), visitPos.getZ() + 0.5) < 2.6 * 2.6) {
            Runnable a = visitAction;
            visitPos = null;
            visitAction = null;
            gf.getNavigation().stop();
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            if (a != null) a.run();
            cooldown = 15;
        } else if (gf.tickCount % 20 == 0) {
            if (!gf.getNavigation().moveTo(visitPos.getX() + 0.5, visitPos.getY(), visitPos.getZ() + 0.5, 1.0) && gf.tickCount % 200 == 0) visitPos = null;
        }
        return true;
    }

    private void visit(BlockPos pos, Runnable action) {
        visitPos = pos;
        visitAction = action;
        gf.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
    }

    private static boolean isRaw(ItemStack s) {
        return s.is(Items.BEEF) || s.is(Items.PORKCHOP) || s.is(Items.CHICKEN) || s.is(Items.MUTTON) || s.is(Items.RABBIT)
            || s.is(Items.COD) || s.is(Items.SALMON) || s.is(Items.POTATO) || s.is(Items.KELP);
    }

    private static boolean isCooked(ItemStack s) {
        return s.is(Items.COOKED_BEEF) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.COOKED_CHICKEN) || s.is(Items.COOKED_MUTTON) || s.is(Items.COOKED_RABBIT)
            || s.is(Items.COOKED_COD) || s.is(Items.COOKED_SALMON) || s.is(Items.BAKED_POTATO) || s.is(Items.DRIED_KELP);
    }

    private static boolean isFuel(ItemStack s) {
        return s.is(Items.COAL) || s.is(Items.CHARCOAL) || s.is(Items.COAL_BLOCK) || s.is(Items.BLAZE_ROD) || s.is(ItemTags.LOGS) || s.is(ItemTags.PLANKS);
    }

    private static boolean isStorage(BlockEntity be) {
        return be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
            || (be instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity && be.getBlockState().is(ItemRegistry.FRIDGE));
    }

    private static ItemStack cookedOf(ItemStack raw) {
        net.minecraft.world.item.Item out = raw.is(Items.BEEF) ? Items.COOKED_BEEF : raw.is(Items.PORKCHOP) ? Items.COOKED_PORKCHOP
            : raw.is(Items.CHICKEN) ? Items.COOKED_CHICKEN : raw.is(Items.MUTTON) ? Items.COOKED_MUTTON : raw.is(Items.RABBIT) ? Items.COOKED_RABBIT
            : raw.is(Items.COD) ? Items.COOKED_COD : raw.is(Items.SALMON) ? Items.COOKED_SALMON : raw.is(Items.POTATO) ? Items.BAKED_POTATO
            : raw.is(Items.KELP) ? Items.DRIED_KELP : null;
        return out == null ? ItemStack.EMPTY : new ItemStack(out, raw.getCount());
    }

    /** With a stove in her area she cooks on it (no fuel needed) and keeps the food in the fridge. */
    private boolean stoveCook(ServerLevel level) {
        BlockPos stove = findNearest(level, 16, 4, (pos, state) -> state.is(ItemRegistry.STOVE));
        if (stove == null) return false;
        SimpleContainer pockets = gf.getStorage();
        if (pocketSlot(ZoneGoal::isRaw) >= 0) {
            visit(stove, () -> {
                int cooked = 0;
                for (int i = 0; i < pockets.getContainerSize() && cooked < 16; i++) {
                    ItemStack st = pockets.getItem(i);
                    if (!isRaw(st)) continue;
                    ItemStack take = st.split(Math.min(st.getCount(), 16 - cooked));
                    cooked += take.getCount();
                    ItemStack out = cookedOf(take);
                    if (!gf.keepItem(out)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), out);
                }
                pockets.setChanged();
                com.beckytidus.girlfriendmod.block.LitFurnitureBlock.flash(level, stove, 100);
                level.playSound(null, stove, net.minecraft.sounds.SoundEvents.FURNACE_FIRE_CRACKLE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1.2f);
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("*sizzle sizzle* Smells amazing~", "*flips it like a pro* Ta-da!", "Taste test... *nom* Perfect!"));
            });
            return true;
        }
        if (pocketSlot(ZoneGoal::isCooked) >= 0) {
            BlockPos fridge = findNearest(level, 16, 4, (pos, state) -> state.is(ItemRegistry.FRIDGE));
            BlockPos box = fridge != null ? fridge : findNearest(level, 16, 4, (pos, state) -> isStorage(level.getBlockEntity(pos)));
            if (box != null) {
                visit(box, () -> {
                    if (level.getBlockEntity(box) instanceof Container c) {
                        for (int i = 0; i < pockets.getContainerSize(); i++) if (isCooked(pockets.getItem(i))) pockets.setItem(i, insert(c, pockets.getItem(i).copy()));
                        c.setChanged();
                        pockets.setChanged();
                        if (fridge != null) level.playSound(null, box, net.minecraft.sounds.SoundEvents.BARREL_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.3f);
                    }
                });
                return true;
            }
        }
        BlockPos chest = findNearest(level, 16, 4, (pos, state) -> level.getBlockEntity(pos) instanceof Container c && isStorage(level.getBlockEntity(pos))
            && !state.is(ItemRegistry.FRIDGE) && hasAny(c, ZoneGoal::isRaw));
        if (chest == null) return false;
        visit(chest, () -> {
            if (!(level.getBlockEntity(chest) instanceof Container c)) return;
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack st = c.getItem(i);
                if (isRaw(st)) {
                    ItemStack take = st.split(Math.min(32, st.getCount()));
                    if (!gf.keepItem(take)) st.grow(take.getCount());
                }
            }
            c.setChanged();
        });
        return true;
    }

    // ---------------------------------------------------------------- animal care

    private static final int ANIMAL_CAP = 16;

    private void animals(ServerLevel level) {
        if (visiting() || cooldown-- > 0) return;
        cooldown = 40;
        var box = gf.getBoundingBox().inflate(20, 5, 20);
        List<net.minecraft.world.entity.animal.Animal> herd = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, box,
            a -> a.isAlive() && gf.inZone(a.blockPosition()) && !(a instanceof net.minecraft.world.entity.TamableAnimal));
        // 1. shear sheep
        for (var a : herd) {
            if (a instanceof net.minecraft.world.entity.Shearable sheep && sheep.readyForShearing() && !a.isBaby()) {
                visit(a.blockPosition(), () -> {
                    if (a.isAlive() && sheep.readyForShearing()) {
                        sheep.shear(level, net.minecraft.sounds.SoundSource.PLAYERS, new ItemStack(Items.SHEARS));
                        gf.life().extras().did("sheared", 1);
                        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                        if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("*snip snip* Such fluffy wool~", "Haircut time, sweetie!", "Baa~ hehe"));
                    }
                });
                return;
            }
        }
        // 2. milk a cow if there's an empty bucket in a chest
        BlockPos bucketChest = findNearest(level, 16, 4, (pos, state) -> level.getBlockEntity(pos) instanceof Container c && isStorage(level.getBlockEntity(pos)) && hasAny(c, st -> st.is(Items.BUCKET)));
        net.minecraft.world.entity.animal.Animal cow = null;
        for (var a : herd) if (a.getType() == net.minecraft.world.entity.EntityTypes.COW && !a.isBaby()) cow = a;
        if (bucketChest != null && cow != null && gf.getRandom().nextInt(4) == 0) {
            visit(bucketChest, () -> {
                if (!(level.getBlockEntity(bucketChest) instanceof Container c)) return;
                for (int i = 0; i < c.getContainerSize(); i++) {
                    if (c.getItem(i).is(Items.BUCKET)) {
                        c.getItem(i).shrink(1);
                        gf.life().extras().did("milked", 1);
                        ItemStack milk = insert(c, new ItemStack(Items.MILK_BUCKET));
                        if (!milk.isEmpty()) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), milk);
                        level.playSound(null, gf.getX(), gf.getY(), gf.getZ(), net.minecraft.sounds.SoundEvents.COW_MILK, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f);
                        c.setChanged();
                        break;
                    }
                }
            });
            return;
        }
        // 3. breed (up to a cap per kind), with food from her pockets or the chests
        java.util.Map<net.minecraft.world.entity.EntityType<?>, List<net.minecraft.world.entity.animal.Animal>> kinds = new java.util.HashMap<>();
        for (var a : herd) kinds.computeIfAbsent(a.getType(), k -> new ArrayList<>()).add(a);
        for (var group : kinds.values()) {
            if (group.size() >= ANIMAL_CAP || group.size() < 2) continue;
            List<net.minecraft.world.entity.animal.Animal> ready = new ArrayList<>();
            for (var a : group) if (!a.isBaby() && a.getAge() == 0 && !a.isInLove() && a.canFallInLove()) ready.add(a);
            if (ready.size() < 2) continue;
            var first = ready.get(0);
            int food = pocketSlot(first::isFood);
            if (food < 0) {
                BlockPos chest = findNearest(level, 16, 4, (pos, state) -> level.getBlockEntity(pos) instanceof Container c && isStorage(level.getBlockEntity(pos)) && hasAny(c, first::isFood));
                if (chest == null) continue;
                visit(chest, () -> {
                    if (!(level.getBlockEntity(chest) instanceof Container c)) return;
                    for (int i = 0; i < c.getContainerSize(); i++) {
                        ItemStack st = c.getItem(i);
                        if (first.isFood(st)) {
                            ItemStack take = st.split(Math.min(8, st.getCount()));
                            if (!gf.keepItem(take)) st.grow(take.getCount());
                            break;
                        }
                    }
                    c.setChanged();
                });
                return;
            }
            var second = ready.get(1);
            visit(first.blockPosition(), () -> {
                for (var a : new net.minecraft.world.entity.animal.Animal[]{first, second}) {
                    int f = pocketSlot(a::isFood);
                    if (f < 0 || !a.isAlive() || !a.canFallInLove()) continue;
                    gf.getStorage().getItem(f).shrink(1);
                    a.setInLove(null);
                }
                gf.getStorage().setChanged();
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                if (gf.getRandom().nextInt(2) == 0) gf.say(gf.pick("Who's hungry? Here you go~", "Aww, they like each other! *giggles*", "More babies for our farm~"));
            });
            return;
        }
        // 4. collect wool, eggs, feathers... and put them away
        tidy(level);
    }

    private int pocketSlot(java.util.function.Predicate<ItemStack> test) {
        SimpleContainer p = gf.getStorage();
        for (int i = 0; i < p.getContainerSize(); i++) if (!p.getItem(i).isEmpty() && test.test(p.getItem(i))) return i;
        return -1;
    }

    private void cook(ServerLevel level) {
        if (visiting() || cooldown-- > 0) return;
        cooldown = 30;
        if (stoveCook(level)) return;
        BlockPos furnacePos = findNearest(level, 16, 4, (pos, state) -> level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity);
        if (furnacePos == null) {
            stroll(level);
            return;
        }
        if (!(level.getBlockEntity(furnacePos) instanceof AbstractFurnaceBlockEntity furnace)) return;
        SimpleContainer pockets = gf.getStorage();
        // 1. take finished food out
        if (!furnace.getItem(2).isEmpty()) {
            visit(furnacePos, () -> {
                ItemStack out = furnace.getItem(2).copy();
                furnace.setItem(2, ItemStack.EMPTY);
                gf.life().extras().did("cooked", out.getCount());
                if (!gf.keepItem(out)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), out);
                furnace.setChanged();
                if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("Mmm, smells so good~", "*taste-tests* Perfect!", "Dinner's ready, baby~"));
            });
            return;
        }
        // 2. put cooked food away
        if (pocketSlot(ZoneGoal::isCooked) >= 0) {
            BlockPos chest = findNearest(level, 16, 4, (pos, state) -> isStorage(level.getBlockEntity(pos)));
            if (chest != null) {
                visit(chest, () -> {
                    if (level.getBlockEntity(chest) instanceof Container box) {
                        for (int i = 0; i < pockets.getContainerSize(); i++) if (isCooked(pockets.getItem(i))) pockets.setItem(i, insert(box, pockets.getItem(i).copy()));
                        box.setChanged();
                        pockets.setChanged();
                    }
                });
                return;
            }
        }
        // 3. load raw food and fuel
        int raw = pocketSlot(ZoneGoal::isRaw);
        ItemStack input = furnace.getItem(0);
        boolean needsFuel = furnace.getItem(1).isEmpty();
        int fuel = pocketSlot(ZoneGoal::isFuel);
        if (raw >= 0 && (input.isEmpty() || ItemStack.isSameItemSameComponents(input, pockets.getItem(raw))) && (!needsFuel || fuel >= 0)) {
            visit(furnacePos, () -> {
                int r = pocketSlot(ZoneGoal::isRaw);
                if (r >= 0) furnace.setItem(0, insertInto(furnace.getItem(0), pockets, r));
                if (furnace.getItem(1).isEmpty()) {
                    int f = pocketSlot(ZoneGoal::isFuel);
                    if (f >= 0) furnace.setItem(1, insertInto(ItemStack.EMPTY, pockets, f));
                }
                furnace.setChanged();
                pockets.setChanged();
            });
            return;
        }
        // 4. fetch raw food / fuel from the chests
        boolean wantRaw = raw < 0, wantFuel = needsFuel && fuel < 0;
        if (wantRaw || wantFuel) {
            BlockPos chest = findNearest(level, 16, 4, (pos, state) -> level.getBlockEntity(pos) instanceof Container box && isStorage(level.getBlockEntity(pos))
                && hasAny(box, s -> (wantRaw && isRaw(s)) || (wantFuel && isFuel(s))));
            if (chest != null) {
                visit(chest, () -> {
                    if (!(level.getBlockEntity(chest) instanceof Container box)) return;
                    for (int i = 0; i < box.getContainerSize(); i++) {
                        ItemStack s = box.getItem(i);
                        if ((wantRaw && isRaw(s)) || (wantFuel && isFuel(s))) {
                            ItemStack take = s.split(Math.min(32, s.getCount()));
                            if (!gf.keepItem(take)) s.grow(take.getCount());
                        }
                    }
                    box.setChanged();
                });
                return;
            }
        }
        stroll(level);
    }

    private static ItemStack insertInto(ItemStack slot, SimpleContainer pockets, int from) {
        ItemStack src = pockets.getItem(from);
        if (slot.isEmpty()) {
            pockets.setItem(from, ItemStack.EMPTY);
            return src.copy();
        }
        int move = Math.min(src.getCount(), slot.getMaxStackSize() - slot.getCount());
        ItemStack out = slot.copy();
        out.grow(move);
        src.shrink(move);
        return out;
    }

    private static boolean hasAny(Container box, java.util.function.Predicate<ItemStack> test) {
        for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty() && test.test(box.getItem(i))) return true;
        return false;
    }

    /** Sorting: move one stack at a time to the chest that already holds the most of that item. */
    private void sort(ServerLevel level) {
        if (visiting() || cooldown-- > 0) return;
        cooldown = 40;
        if (!carry.isEmpty()) {
            if (!gf.keepItem(carry)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), carry);
            carry = ItemStack.EMPTY;
        }
        List<BlockPos> chests = new ArrayList<>();
        BlockPos c = gf.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-16, -4, -16), c.offset(16, 4, 16))) {
            if (gf.inZone(p) && isStorage(level.getBlockEntity(p))) chests.add(p.immutable());
        }
        if (chests.size() < 2) {
            stroll(level);
            return;
        }
        java.util.Collections.shuffle(chests, new java.util.Random(gf.getRandom().nextLong()));
        for (BlockPos from : chests) {
            if (!(level.getBlockEntity(from) instanceof Container src)) continue;
            for (int i = 0; i < src.getContainerSize(); i++) {
                ItemStack s = src.getItem(i);
                if (s.isEmpty()) continue;
                BlockPos home = null;
                int best = count(src, s);
                for (BlockPos to : chests) {
                    if (to.equals(from) || !(level.getBlockEntity(to) instanceof Container dst)) continue;
                    int n = count(dst, s);
                    if (n > best && hasRoom(dst, s)) {
                        best = n;
                        home = to;
                    }
                }
                if (home == null) continue;
                int slot = i;
                BlockPos target = home;
                visit(from, () -> {
                    if (!(level.getBlockEntity(from) instanceof Container box)) return;
                    carry = box.getItem(slot).copy();
                    gf.life().extras().did("sorted", 1);
                    box.setItem(slot, ItemStack.EMPTY);
                    box.setChanged();
                    visit(target, () -> {
                        if (level.getBlockEntity(target) instanceof Container dst) {
                            carry = insert(dst, carry);
                            dst.setChanged();
                        }
                        if (!carry.isEmpty() && !gf.keepItem(carry)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), carry);
                        carry = ItemStack.EMPTY;
                    });
                });
                return;
            }
        }
        stroll(level);
    }

    private static int count(Container box, ItemStack like) {
        int n = 0;
        for (int i = 0; i < box.getContainerSize(); i++) if (ItemStack.isSameItemSameComponents(box.getItem(i), like)) n += box.getItem(i).getCount();
        return n;
    }

    private static boolean hasRoom(Container box, ItemStack like) {
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (s.isEmpty() || (ItemStack.isSameItemSameComponents(s, like) && s.getCount() < s.getMaxStackSize())) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- helpers

    private void stroll(ServerLevel level) {
        BlockPos spot = randomZoneSpot(level);
        if (spot != null) gf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.8);
    }

    private static boolean ripe(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock() instanceof SweetBerryBushBlock) return state.getValue(SweetBerryBushBlock.AGE) >= 3;
        return false;
    }

    private void harvest(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos));
        if (state.getBlock() instanceof CropBlock crop) {
            for (ItemStack drop : drops) {
                if (drop.is(state.getBlock().asItem())) {
                    drop.shrink(1); // one seed back into the ground
                    break;
                }
            }
            level.setBlock(pos, crop.getStateForAge(0), 3);
        } else {
            level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, 1), 3);
        }
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        gf.life().extras().did("harvested", 1);
        for (ItemStack drop : drops) {
            if (!drop.isEmpty() && !gf.keepItem(drop)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), drop);
        }
    }

    /** Put her pocket things into a chest in the area. Returns true if she's busy doing it. */
    private boolean depositAll(ServerLevel level, boolean farmOnly) {
        SimpleContainer pockets = gf.getStorage();
        boolean has = false;
        for (int i = 0; i < pockets.getContainerSize(); i++) if (deposits(pockets.getItem(i), farmOnly)) has = true;
        if (!has) return false;
        BlockPos chest = findNearest(level, 16, 4, (pos, state) -> isStorage(level.getBlockEntity(pos)));
        if (chest == null) return false;
        if (gf.distanceToSqr(chest.getX() + 0.5, chest.getY(), chest.getZ() + 0.5) > 2.6 * 2.6) {
            gf.getNavigation().moveTo(chest.getX() + 0.5, chest.getY(), chest.getZ() + 0.5, 1.0);
            return true;
        }
        BlockEntity be = level.getBlockEntity(chest);
        if (!(be instanceof Container box)) return false;
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            ItemStack s = pockets.getItem(i);
            if (!deposits(s, farmOnly)) continue;
            ItemStack left = insert(box, s.copy());
            pockets.setItem(i, left);
        }
        pockets.setChanged();
        box.setChanged();
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        return true;
    }

    private static boolean deposits(ItemStack s, boolean farmOnly) {
        if (s.isEmpty() || Clothing.isClothing(s) || s.is(ItemRegistry.HEART_LOCKET)) return false;
        if (!farmOnly) return true;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return id.contains("wheat") || id.contains("carrot") || id.contains("potato") || id.contains("beetroot") || id.contains("berries") || id.contains("seeds");
    }

    private static ItemStack insert(Container box, ItemStack stack) {
        for (int i = 0; i < box.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack in = box.getItem(i);
            if (!in.isEmpty() && ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < box.getContainerSize() && !stack.isEmpty(); i++) {
            if (box.getItem(i).isEmpty() && box.canPlaceItem(i, stack)) {
                box.setItem(i, stack.copy());
                stack.setCount(0);
            }
        }
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    private interface Test {
        boolean ok(BlockPos pos, BlockState state);
    }

    private BlockPos findNearest(ServerLevel level, int r, int dy, Test test) {
        BlockPos c = gf.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -dy, -r), c.offset(r, dy, r))) {
            if (!gf.inZone(p)) continue;
            BlockState state = level.getBlockState(p);
            if (state.isAir() || !test.ok(p, state)) continue;
            double d = p.distSqr(c);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    private BlockPos surface(ServerLevel level, long column) {
        BlockPos col = BlockPos.of(column);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ());
        // stay on her own floor if the column is roofed (inside a house)
        if (Math.abs(y - gf.getBlockY()) > 4) y = gf.getBlockY();
        return new BlockPos(col.getX(), y, col.getZ());
    }

    private BlockPos randomZoneSpot(ServerLevel level) {
        List<Long> near = new ArrayList<>();
        int bx = gf.getBlockX(), bz = gf.getBlockZ();
        for (long c : gf.getZone()) {
            BlockPos p = BlockPos.of(c);
            if (Math.abs(p.getX() - bx) <= 12 && Math.abs(p.getZ() - bz) <= 12) near.add(c);
            if (near.size() > 400) break;
        }
        if (near.isEmpty()) return null;
        return surface(level, near.get(gf.getRandom().nextInt(near.size())));
    }

    private BlockPos nearestZoneSpot(ServerLevel level, int range) {
        long best = Long.MIN_VALUE;
        double bestD = Double.MAX_VALUE;
        int bx = gf.getBlockX(), bz = gf.getBlockZ();
        for (long c : gf.getZone()) {
            BlockPos p = BlockPos.of(c);
            double d = (double) (p.getX() - bx) * (p.getX() - bx) + (double) (p.getZ() - bz) * (p.getZ() - bz);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        if (best == Long.MIN_VALUE || bestD > (double) range * range * 16) return null;
        return surface(level, best);
    }

    private String jobLine() {
        return switch (gf.getZoneJob()) {
            case GirlFriendEntity.JOB_FARM -> gf.pick("*wipes her forehead* The carrots are looking great!", "Farm life suits me~", "I saved the best crops for you!");
            case GirlFriendEntity.JOB_TIDY -> gf.pick("*hums while tidying*", "Everything in its place~", "Who keeps leaving things on the floor? Hehe.");
            case GirlFriendEntity.JOB_PROTECT -> gf.pick("*keeps watch* All clear~", "I'm keeping our home safe!", "Nothing gets past me.");
            case GirlFriendEntity.JOB_COOK -> gf.pick("*stirs* Something yummy coming up~", "Keep the furnace fed and I'll keep YOU fed~", "Chef girlfriend at your service!");
            case GirlFriendEntity.JOB_SORT -> gf.pick("Swords with swords, stone with stone~", "*labels a chest with a little heart*", "Organizing is so satisfying!");
            case GirlFriendEntity.JOB_ANIMALS -> gf.pick("*pets a sheep* Who's a good fluffy baby?", "The animals love me~ almost as much as you do.", "Farm girl mode: activated!");
            case GirlFriendEntity.JOB_HOME -> gf.pick("*hums while doing chores* Our home is so cozy~", "Dinner, crops, laundry... all handled! For you~", "I love taking care of our home. And you.");
            default -> gf.pick("*stretches lazily* I love our little spot.", "Come sit with me when you're done~", "*daydreams about you*");
        };
    }
}
