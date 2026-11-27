package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.BuildingChalkItem;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Batch 4, the useful side: stocking the fridge, the enchanting helper, light building (floors, simple walls, fences),
 * mining trips, and crouching carefully next to lava.
 */
public class Chores {
    private final LifeEvents life;
    private final GirlFriendEntity gf;

    public Chores(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    // ================================================================ save / load (keys start with "c.")

    private long tripUntil = -1, tripStart, lowFoodDay = -1, lapisDay = -1, tripAskDay = -10;
    private int tripTier, tripTexts;

    public String save() {
        return "c.trip=" + tripUntil + ',' + tripStart + ',' + tripTier + ',' + tripTexts + "\nc.days=" + lowFoodDay + ',' + lapisDay + ',' + tripAskDay + '\n';
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("c.")) return false;
        String[] p = v.split(",");
        try {
            if (k.equals("c.trip") && p.length >= 4) {
                tripUntil = Long.parseLong(p[0]);
                tripStart = Long.parseLong(p[1]);
                tripTier = Integer.parseInt(p[2]);
                tripTexts = Integer.parseInt(p[3]);
            } else if (k.equals("c.days") && p.length >= 3) {
                lowFoodDay = Long.parseLong(p[0]);
                lapisDay = Long.parseLong(p[1]);
                tripAskDay = Long.parseLong(p[2]);
            }
        } catch (NumberFormatException ignored) {
        }
        return true;
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private static String path(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private List<SimpleContainer> mine() {
        List<SimpleContainer> cs = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) cs.add(gf.getBackpack());
        return cs;
    }

    // ================================================================ ticks

    private int lavaLineCd;

    /** Every tick. */
    public void fastTick(ServerLevel level) {
        if (gf.tickCount % 20 == 0) lightsAtDusk(level);
        for (int n = 0; n < 4 && !build.isEmpty(); n++) buildTick(level);
        if (build.isEmpty() && !layout.isEmpty() && gf.tickCount % 2 == 0) layoutTick(level);
    }

    /** Every second (not called while she's on a trip). */
    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (lavaLineCd > 0) lavaLineCd -= 20;
        if (gf.isFollowingOwner() && !gf.isInInteraction()) {
            BlockPos c = gf.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 0, 2))) {
                if (!level.getFluidState(p).is(FluidTags.LAVA)) continue;
                gf.triggerEmote(Emotes.CROUCH, 30);
                gf.setShiftKeyDown(true);
                if (lavaLineCd <= 0) {
                    lavaLineCd = 2400;
                    gf.say(gf.pick("*crouches* Careful careful careful... hot hot hot.", "*tiptoes past the lava, crouching* Don't push me. I mean it."));
                }
                return;
            }
            if (gf.isShiftKeyDown()) gf.setShiftKeyDown(false);
        }
        if (owner.level() == gf.level() && gf.tickCount % 100 == 0) lapis(level, owner);
        // (mining trips are retired: no gathering, just home, food and love)
    }

    private long lightsDay = -1, lightsOffDay = -1;

    /** She flips the lights on at dusk and off in the morning when she's home. */
    private void lightsAtDusk(ServerLevel level) {
        long t = level.getOverworldClockTime() % 24000L, d = com.beckytidus.girlfriendmod.util.GameCalendar.day(level);
        boolean dusk = t > 12200 && t < 13500 && d != lightsDay;
        boolean morning = t > 300 && t < 2000 && d != lightsOffDay;
        if (!dusk && !morning || gf.isInInteraction() || gf.isFollowingOwner()) return;
        BlockPos sw = SceneActions.find(level, gf.blockPosition(), 10, st -> st.getBlock() instanceof com.beckytidus.girlfriendmod.block.LightSwitchBlock && st.getValue(com.beckytidus.girlfriendmod.block.LightSwitchBlock.POWERED) != dusk);
        if (sw == null) return;
        if (dusk) lightsDay = d;
        else lightsOffDay = d;
        com.beckytidus.girlfriendmod.block.LightSwitchBlock.flip(level, sw, level.getBlockState(sw), dusk);
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        if (gf.getRandom().nextInt(2) == 0) gf.say(dusk ? gf.pick("*flicks on the lights* Cozy~ ✨", "Lights on! It's getting dark~") : "*turns off the lights* Good morning, sunshine~ ☀️");
    }

    // ================================================================ the fridge

    /** Base chore: stock the fridge with ready-to-eat food from the chests and her pockets. */
    public void fridge(ServerLevel level, List<Container> chests, ServerPlayer owner, double dist) {
        BlockPos pos = SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(ItemRegistry.FRIDGE));
        if (pos == null || !gf.inZone(pos) || !(level.getBlockEntity(pos) instanceof Container fridge)) return;
        int moved = 0;
        List<Container> sources = new ArrayList<>(chests);
        sources.addAll(mine());
        for (Container src : sources) {
            if (src == fridge) continue;
            for (int i = 0; i < src.getContainerSize() && moved < 32; i++) {
                ItemStack s = src.getItem(i);
                if (!readyFood(s)) continue;
                ItemStack left = insert(fridge, s.copy());
                moved += s.getCount() - left.getCount();
                src.setItem(i, left);
                src.setChanged();
            }
        }
        if (moved > 0) {
            fridge.setChanged();
            level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.6f, 1.3f);
            if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("*stocks the fridge* All the yummy stuff in one place~", "Fridge is restocked! Snack whenever you want, babe."));
            life.extras().did("fridge", moved);
        }
        int food = 0;
        for (int i = 0; i < fridge.getContainerSize(); i++) if (readyFood(fridge.getItem(i))) food += fridge.getItem(i).getCount();
        if (food < 10 && today() != lowFoodDay && dist < 16 * 16) {
            lowFoodDay = today();
            gf.say(gf.pick("We're running low on food in the fridge~ Bring home something tasty? 🥺", "*peeks in the fridge* ...it's almost empty. Grocery run? (Or I can cook if you bring meat!)"));
        }
    }

    private static boolean readyFood(ItemStack s) {
        if (s.isEmpty() || !s.has(DataComponents.FOOD)) return false;
        String p = path(s.getItem());
        return !(p.equals("beef") || p.equals("porkchop") || p.equals("chicken") || p.equals("mutton") || p.equals("rabbit") || p.equals("cod") || p.equals("salmon")
            || p.equals("rotten_flesh") || p.equals("spider_eye") || p.equals("pufferfish") || p.equals("poisonous_potato") || p.equals("potato") || p.equals("kelp")
            || p.equals("tropical_fish") || p.contains("golden") || p.equals("chorus_fruit"));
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
        return stack;
    }

    // ================================================================ enchanting helper

    private boolean shelfLine;

    /** Base chore: fill the bookshelf ring around the enchanting table (from the chests, or crafted from planks + books). */
    public void enchanting(ServerLevel level, List<Container> chests) {
        BlockPos table = SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(Blocks.ENCHANTING_TABLE));
        if (table == null || !gf.inZone(table)) return;
        int have = 0;
        BlockPos free = null;
        for (BlockPos off : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            BlockPos p = table.offset(off);
            if (EnchantingTableBlock.isValidBookShelf(level, table, off)) {
                have++;
                continue;
            }
            BlockPos between = table.offset(off.getX() / 2, off.getY(), off.getZ() / 2);
            if (free == null && level.getBlockState(p).isAir() && level.getBlockState(between).isAir()
                && (off.getY() == 0 || !level.getBlockState(p.below()).isAir())) free = p.immutable();
        }
        if (have >= 15 || free == null) return;
        if (!takeFrom(chests, Items.BOOKSHELF, 1) && !life.helper().take(Items.BOOKSHELF, 1)) {
            // craft one: 6 planks + 3 books
            Container books = null, planks = null;
            for (Container c : chests) {
                if (count(c, s -> s.is(Items.BOOK)) >= 3) books = c;
                if (count(c, s -> s.is(ItemTags.PLANKS)) >= 6) planks = c;
            }
            if (books == null || planks == null) return;
            remove(books, s -> s.is(Items.BOOK), 3);
            remove(planks, s -> s.is(ItemTags.PLANKS), 6);
        }
        level.setBlock(free, Blocks.BOOKSHELF.defaultBlockState(), 3);
        level.playSound(null, free, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 1f);
        level.sendParticles(ParticleTypes.ENCHANT, table.getX() + 0.5, table.getY() + 1.2, table.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.5);
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        if (!shelfLine || have + 1 == 15) {
            shelfLine = true;
            gf.say(have + 1 == 15 ? "*places the last bookshelf* 15! The enchanting table is fully powered now~ ✨"
                : "I'm setting up bookshelves around the enchanting table~ (" + (have + 1) + "/15)");
        }
    }

    private void lapis(ServerLevel level, ServerPlayer owner) {
        if (today() == lapisDay || owner.distanceToSqr(gf) > 8 * 8) return;
        BlockPos table = SceneActions.find(level, owner.blockPosition(), 4, st -> st.is(Blocks.ENCHANTING_TABLE));
        if (table == null) return;
        int n = 0;
        for (SimpleContainer c : mine()) n += count(c, s -> s.is(Items.LAPIS_LAZULI));
        if (n == 0) return;
        lapisDay = today();
        n = Math.min(n, 32);
        life.helper().take(Items.LAPIS_LAZULI, n);
        gf.giveToOwner(new ItemStack(Items.LAPIS_LAZULI, n));
        gf.say(gf.pick("Enchanting? Here, I saved lapis for you~ ✨", "*hands you a pouch of lapis* I collected this for you! Make something sparkly~"));
    }

    private static int count(Container c, java.util.function.Predicate<ItemStack> p) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (p.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    private static void remove(Container c, java.util.function.Predicate<ItemStack> p, int n) {
        for (int i = 0; i < c.getContainerSize() && n > 0; i++) {
            ItemStack s = c.getItem(i);
            if (!p.test(s)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
        c.setChanged();
    }

    private static boolean takeFrom(List<Container> cs, Item item, int n) {
        for (Container c : cs) {
            if (count(c, s -> s.is(item)) >= n) {
                remove(c, s -> s.is(item), n);
                return true;
            }
        }
        return false;
    }

    // ================================================================ light building

    private final List<BlockPos> build = new ArrayList<>();
    private boolean buildFloor, buildFence;
    private int stuckTicks, outTicks;
    private BlockPos lastBuilt;

    public boolean isBuilding() {
        return !build.isEmpty() || !layout.isEmpty();
    }

    /** A garden or farm she lays out (no blocks needed: she brings the seeds and flowers). Each: {BlockPos, BlockState}. */
    private final List<Object[]> layout = new ArrayList<>();

    private static BlockState block(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(id)).defaultBlockState();
    }

    /** Flower garden: a path all around, rows of flowers with little walkways between, lanterns on the corners. */
    private void planGarden(int x0, int x1, int z0, int z1, int y) {
        String[] flowers = {"poppy", "pink_tulip", "dandelion", "allium", "azure_bluet", "oxeye_daisy", "cornflower", "lily_of_the_valley", "red_tulip", "white_tulip", "orange_tulip"};
        int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            BlockPos g = new BlockPos(x, y, z);
            if (edge || (z - z0) % 3 == 0) layout.add(new Object[]{g, block("dirt_path")});
            else if (x == cx && z == cz && x1 - x0 >= 4) layout.add(new Object[]{g.above(), block("flowering_azalea")});
            else layout.add(new Object[]{g.above(), block(flowers[Math.floorMod((x - x0) / 2 + (z - z0), flowers.length)])});
        }
        for (int[] c : new int[][]{{x0, z0}, {x0, z1}, {x1, z0}, {x1, z1}}) {
            layout.add(new Object[]{new BlockPos(c[0], y + 1, c[1]), block("oak_fence")});
            layout.add(new Object[]{new BlockPos(c[0], y + 2, c[1]), block("lantern")});
        }
    }

    /** Farm: a fence all around (with a gate), rows of farmland with a water channel every few rows, and crops. */
    private void planFarm(int x0, int x1, int z0, int z1, int y) {
        String[] crops = {"wheat", "carrots", "potatoes", "beetroots"};
        int gateX = (x0 + x1) / 2;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            BlockPos g = new BlockPos(x, y, z);
            if (edge) {
                BlockState fence = x == gateX && z == z0 ? block("oak_fence_gate").setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, net.minecraft.core.Direction.SOUTH) : block("oak_fence");
                layout.add(new Object[]{g.above(), fence});
                continue;
            }
            int band = (z - z0 - 1) / 4, row = (z - z0 - 1) % 4;
            if (row == 2 && z < z1 - 1) {
                layout.add(new Object[]{g, block("water")});
                continue;
            }
            BlockState farmland = block("farmland");
            if (farmland.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE))
                farmland = farmland.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.MOISTURE, 7);
            layout.add(new Object[]{g, farmland});
            layout.add(new Object[]{g.above(), block(crops[Math.floorMod(band, crops.length)])});
        }
    }

    private void layoutTick(ServerLevel level) {
        Object[] step = layout.remove(0);
        BlockPos p = (BlockPos) step[0];
        BlockState st = (BlockState) step[1];
        if (!level.isLoaded(p)) return;
        BlockState here = level.getBlockState(p);
        boolean ground = st.is(Blocks.DIRT_PATH) || st.is(Blocks.FARMLAND) || st.is(Blocks.WATER);
        if (ground ? !(natural(here) || here.is(Blocks.GRASS_BLOCK)) : !(here.isAir() || here.canBeReplaced())) {
            if (layout.isEmpty()) finishIfDone();
            return;
        }
        if (ground && !level.getBlockState(p.above()).canBeReplaced()) return;
        if (ground && !st.is(Blocks.WATER)) level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 3); // tall grass in the way
        if (!ground && !st.canSurvive(level, p) && !(st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock)
            && !(st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) && !st.is(Blocks.LANTERN)) return;
        if (gf.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) > 8.0 * 8.0) {
            gf.teleportTo(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
            gf.getNavigation().stop();
        }
        level.setBlock(p, st, 3);
        level.playSound(null, p, st.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7f, 1.1f);
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        gf.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        if (layout.isEmpty()) finishIfDone();
    }

    /** Right-clicked her with the Building Chalk. */
    public void startBuild(ServerPlayer owner) {
        BuildingChalkItem.Plan plan = BuildingChalkItem.plan(owner);
        if (plan.a == null || plan.b == null) {
            gf.say("Mark two corners with the chalk first, then show me~ (Sneak + right-click the air to pick floor or wall!)");
            return;
        }
        if (!build.isEmpty()) {
            build.clear();
            gf.say("Okay, I stopped building~");
            return;
        }
        if (!layout.isEmpty()) {
            layout.clear();
            gf.say("Okay, I stopped~");
            return;
        }
        BlockPos a = plan.a, b = plan.b;
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        int mode = plan.mode;
        if (mode == 5 || mode == 6) {
            if ((x1 - x0 + 1) * (z1 - z0 + 1) > 400 || x1 - x0 < 2 || z1 - z0 < 2) {
                gf.say("Mark a spot between 3x3 and 20x20 for that, babe~");
                return;
            }
            if (mode == 5) planGarden(x0, x1, z0, z1, a.getY());
            else planFarm(x0, x1, z0, z1, a.getY());
            if (gf.isFollowingOwner()) gf.toggle();
            gf.say(mode == 5 ? gf.pick("A flower garden?! *grabs a basket of seeds* Leave it to me~ 🌷", "Flowers for us! I'll make it so pretty~")
                : gf.pick("A farm! *ties her hair up* Let's grow our own food~ 🥕", "Farm girl mode activated! 🌾"));
            life.diary(mode == 5 ? "We started a flower garden! I planted every single flower myself." : "We have a farm now! Wheat, carrots, potatoes... we're basically farmers.");
            return;
        }
        buildFloor = mode == 0;
        buildFence = mode == 4;
        int height = mode == 2 ? 5 : mode == 4 ? 1 : 3;
        int base = Math.min(a.getY(), b.getY()) + 1;
        if (buildFloor) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) build.add(new BlockPos(x, a.getY(), z));
        } else {
            for (int y = base; y < base + height; y++) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                        if (edge) build.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        if (build.size() > 600) {
            build.clear();
            gf.say("That's a LOT... let's keep it under 600 blocks, babe~ Mark something smaller?");
            return;
        }
        if (material() == null) {
            build.clear();
            gf.say(buildFence ? "I need fences or walls to build with~ Sneak + right-click me with a stack!" : "I need blocks to build with~ Sneak + right-click me with a stack of them!");
            return;
        }
        BlockPos center = new BlockPos((x0 + x1) / 2, base, (z0 + z1) / 2);
        build.sort(Comparator.<BlockPos>comparingInt(p -> p.getY()).thenComparingDouble(p -> p.distSqr(center)));
        stuckTicks = 0;
        outTicks = 0;
        if (gf.isFollowingOwner()) gf.toggle();
        gf.say(gf.pick("*rolls up her sleeves* Leave it to me! 🔨", "Builder girl, reporting for duty~ " + build.size() + " blocks, no problem!"));
    }

    private Item material() {
        Item best = null;
        int bestN = 0;
        java.util.Map<Item, Integer> counts = new java.util.HashMap<>();
        for (SimpleContainer c : mine()) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!(s.getItem() instanceof BlockItem bi)) continue;
                Block blk = bi.getBlock();
                if (blk instanceof EntityBlock) continue;
                String p = path(s.getItem());
                boolean fence = p.endsWith("_fence") || p.endsWith("_wall") || p.endsWith("_pane") || p.equals("iron_bars");
                if (buildFence != fence) continue;
                if (!fence && !blk.defaultBlockState().isCollisionShapeFullBlock(gf.level(), BlockPos.ZERO) && !p.endsWith("_slab") && !p.contains("glass")) continue;
                int n = counts.merge(s.getItem(), s.getCount(), Integer::sum);
                if (n > bestN) {
                    bestN = n;
                    best = s.getItem();
                }
            }
        }
        return best;
    }

    private static boolean natural(BlockState st) {
        return st.is(BlockTags.DIRT) || st.is(BlockTags.SAND) || st.is(Blocks.GRAVEL) || st.is(Blocks.STONE) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.DIRT_PATH)
            || st.is(Blocks.FARMLAND) || st.is(Blocks.CLAY);
    }

    private void buildTick(ServerLevel level) {
        BlockPos p = build.get(0);
        BlockState here = level.getBlockState(p);
        boolean ok = here.canBeReplaced() || buildFloor && natural(here);
        if (!ok || !level.isLoaded(p)) {
            build.remove(0);
            finishIfDone();
            return;
        }
        double d = gf.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        if (d > 8.0 * 8.0) {
            // zip over there
            level.sendParticles(ParticleTypes.END_ROD, gf.getX(), gf.getY() + 1, gf.getZ(), 5, 0.3, 0.5, 0.3, 0.02);
            gf.teleportTo(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
            if (gf.isInWall()) gf.unstick();
            gf.getNavigation().stop();
            return;
        }
        stuckTicks = 0;
        if (gf.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p))) {
            gf.teleportTo(gf.getX(), p.getY() + 1, gf.getZ()); // hop up on top of it
            return;
        }
        Item mat = material();
        if (mat == null) {
            if (outTicks == 0) gf.say(gf.pick("I ran out of blocks! Give me more and I'll finish~ 🧱", "Out of materials, boss! Sneak + right-click me with more?"));
            if ((outTicks += 1) > 6000) {
                build.clear();
                gf.say("I'll stop for now~ Show me the chalk again when you have more blocks.");
            }
            return;
        }
        outTicks = 0;
        if (!life.helper().take(mat, 1)) return;
        if (!here.isAir() && !here.canBeReplaced()) {
            for (ItemStack drop : Block.getDrops(here, level, p, null)) if (!life.helper().keep(drop)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), drop);
        }
        BlockState st = ((BlockItem) mat).getBlock().defaultBlockState();
        level.setBlock(p, st, 3);
        level.playSound(null, p, st.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.9f, 1f);
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        gf.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
        lastBuilt = p;
        build.remove(0);
        life.extras().did("built", 1);
        finishIfDone();
    }

    private void finishIfDone() {
        if (!build.isEmpty()) return;
        gf.say(gf.pick("All done! *wipes her forehead* What do you think? 🔨♥", "Finished~ Not bad for your little builder, right?"));
        gf.triggerEmote(Emotes.CHEER, 40);
        life.diary("I built something for our home today! I'm kind of proud.");
    }

    // ================================================================ mining trips

    public boolean onTrip() {
        return tripUntil > 0;
    }

    private static final String[] PICKS = {"wooden_pickaxe", "golden_pickaxe", "stone_pickaxe", "copper_pickaxe", "iron_pickaxe", "diamond_pickaxe", "netherite_pickaxe"};

    private ItemStack bestPick() {
        ItemStack best = ItemStack.EMPTY;
        int bestTier = -1;
        for (SimpleContainer c : mine()) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                int t = java.util.Arrays.asList(PICKS).indexOf(path(s.getItem()));
                if (t > bestTier) {
                    bestTier = t;
                    best = s;
                }
            }
        }
        return best;
    }

    /** "Go on a mining trip": returns what she says. */
    public String startTrip() {
        if (onTrip()) return "I'm already in the mines, silly~ ⛏️";
        if (life.extras().isSick()) return "*sniffle* I'm too sick for the mines right now... 🤧";
        ItemStack pick = bestPick();
        if (pick.isEmpty()) return "I need a pickaxe for that~ Put one in my pockets and I'll go! ⛏️";
        tripTier = java.util.Arrays.asList(PICKS).indexOf(path(pick.getItem()));
        tripStart = gf.level().getGameTime();
        tripUntil = tripStart + 12000;
        tripTexts = 0;
        build.clear();
        if (gf.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.POOF, gf.getX(), gf.getY() + 1, gf.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        hide(true);
        life.diary("I went on a mining trip! Adventure time~");
        return gf.pick("Okay! Off to the mines ⛏️ I'll be back in half a day with shinies~ Text me!", "*grabs her pickaxe and a torch* Mining trip! Don't miss me too much~ 💎");
    }

    private void hide(boolean away) {
        gf.setInvisible(away);
        gf.setNoAi(away);
        gf.setSilent(away);
        if (away) gf.getNavigation().stop();
    }

    /** Every tick while she's away (instead of her normal life). */
    public void tripTick(ServerLevel level) {
        if (!gf.isInvisible() || !gf.isNoAi()) hide(true);
        if (gf.tickCount % 20 != 0) return;
        long now = level.getGameTime();
        ServerPlayer owner = gf.getOwner() instanceof ServerPlayer sp ? sp : null;
        if (owner != null && tripTexts < 2 && now > tripStart + (tripTexts + 1) * 4000L) {
            tripTexts++;
            PhoneServer.textFromHer(owner, gf, tripTexts == 1
                ? gf.pick("Found an underground waterfall!! 😮 Wish you could see it", "It's so dark down here 🕯️ ...I'm being brave!", "A bat flew into my hair 😭 I'm okay")
                : gf.pick("Pockets are getting HEAVY 💎 coming home soon~", "A skeleton shot at me but I told it off 😤", "Miss you. Mining is less fun without you 🥺"));
        }
        if (now < tripUntil) return;
        tripUntil = -1;
        hide(false);
        level.sendParticles(ParticleTypes.POOF, gf.getX(), gf.getY() + 1, gf.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        var r = gf.getRandom();
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(Items.COAL, 8 + r.nextInt(12)));
        loot.add(new ItemStack(Items.RAW_COPPER, 4 + r.nextInt(10)));
        if (tripTier >= 2) {
            loot.add(new ItemStack(Items.RAW_IRON, 3 + r.nextInt(7)));
            loot.add(new ItemStack(Items.LAPIS_LAZULI, 3 + r.nextInt(8)));
        }
        if (tripTier >= 4) {
            loot.add(new ItemStack(Items.REDSTONE, 4 + r.nextInt(10)));
            if (r.nextBoolean()) loot.add(new ItemStack(Items.RAW_GOLD, 1 + r.nextInt(4)));
            if (r.nextInt(4) == 0) loot.add(new ItemStack(Items.DIAMOND, 1));
        }
        if (tripTier >= 5 && r.nextInt(5) < 2) loot.add(new ItemStack(Items.DIAMOND, 1 + r.nextInt(2)));
        if (r.nextInt(10) == 0) loot.add(new ItemStack(Items.EMERALD, 1 + r.nextInt(2)));
        if (r.nextInt(3) == 0) loot.add(new ItemStack(Items.AMETHYST_SHARD, 2 + r.nextInt(5)));
        ItemStack rock = new ItemStack(Items.COBBLESTONE);
        rock.set(DataComponents.CUSTOM_NAME, Component.literal("A Cool Rock I Found For You ♥"));
        loot.add(rock);
        for (ItemStack s : loot) if (!life.helper().keep(s)) Containers.dropItemStack(level, gf.getX(), gf.getY(), gf.getZ(), s);
        ItemStack pick = bestPick();
        if (!pick.isEmpty() && pick.isDamageableItem()) pick.setDamageValue(Math.min(pick.getMaxDamage() - 1, pick.getDamageValue() + 30 + r.nextInt(50)));
        boolean scrape = r.nextInt(7) == 0;
        if (scrape) gf.setHealth(Math.max(10f, gf.getHealth() - 4f));
        String story = scrape ? "I got a little scrape from a zombie, but I'm fine! Kiss it better? 🩹"
            : gf.pick("I found a cave full of glow lichen, it was like stars!", "I named a bat. Her name is Susan.", "I didn't fall in any lava. You're welcome. 😌");
        String msg = "I'm back from the mines!! ⛏️ " + story + " Check my pockets~ 💎";
        if (owner != null && owner.level() == gf.level() && owner.distanceToSqr(gf) < 32 * 32) gf.say(msg);
        else if (owner != null) PhoneServer.textFromHerNow(owner, gf, msg);
        gf.addAffection(2);
        life.diary("Back from my mining trip! " + story);
    }

    private void askTrip(ServerPlayer owner, double dist) {
        long d = today();
        if (d < tripAskDay + 5 || dist > 8 * 8 || gf.isInInteraction() || !gf.isZoneWorking() || bestPick().isEmpty() || gf.getRandom().nextInt(40) != 0) return;
        tripAskDay = d;
        gf.ask(gf.pick("Can I go on a mining trip? ⛏️ I'll bring you shinies~", "I'm bored... can I go mining for half a day? Pleeease?"),
            () -> gf.say(startTrip()), () -> gf.say("Okay~ I'll stay here with you then ♥"));
    }
}
