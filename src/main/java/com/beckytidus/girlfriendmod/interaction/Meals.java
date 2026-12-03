package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.block.LitFurnitureBlock;
import com.beckytidus.girlfriendmod.block.PlateBlock;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Meals at the long dining table. At breakfast, lunch and dinner time she takes ingredients from the fridge and chests
 * near the table and from her own pockets, cooks (at the stove if there is one), sets two plates and waits by the
 * table for you. Sit down (walk to your seat, or right-click the table, a chair or a plate) and you eat together;
 * it fills you both up.
 * <ul>
 *   <li>Breakfast: waffles (wheat), sunny-side-up eggs (eggs), bacon (pork chops) and coffee.</li>
 *   <li>Lunch: cheeseburgers (wheat, beef, and cheese from a milk bucket).</li>
 *   <li>Dinner: steak with cheese (beef and a milk bucket).</li>
 * </ul>
 */
public final class Meals {
    public enum Kind {
        BREAKFAST("breakfast", PlateBlock.Meal.BREAKFAST, 10, 1.0f),
        LUNCH("lunch", PlateBlock.Meal.LUNCH, 9, 0.9f),
        DINNER("dinner", PlateBlock.Meal.DINNER, 10, 1.2f);

        final String word;
        final PlateBlock.Meal plate;
        final int food;
        final float saturation;

        Kind(String word, PlateBlock.Meal plate, int food, float saturation) {
            this.word = word;
            this.plate = plate;
            this.food = food;
            this.saturation = saturation;
        }
    }

    /** One ingredient: any of these items, how many for the two of you, and its name for "we're out of ...". */
    private record Need(String name, int count, Item... items) {
    }

    private static List<Need> recipe(Kind k) {
        return switch (k) {
            case BREAKFAST -> List.of(new Need("wheat (for waffles)", 2, Items.WHEAT), new Need("eggs", 2, Items.EGG),
                new Need("pork chops (for bacon)", 2, Items.PORKCHOP, Items.COOKED_PORKCHOP));
            case LUNCH -> List.of(new Need("wheat (for buns)", 2, Items.WHEAT), new Need("beef", 2, Items.BEEF, Items.COOKED_BEEF),
                new Need("a milk bucket (for cheese)", 1, Items.MILK_BUCKET));
            case DINNER -> List.of(new Need("beef (for steak)", 2, Items.BEEF, Items.COOKED_BEEF), new Need("a milk bucket (for cheese)", 1, Items.MILK_BUCKET));
        };
    }

    private enum Phase { COOKING, SERVED }

    private static final class State {
        Kind kind;
        long day;
        Phase phase;
        int ticks;
        InteractionSession.Furniture table;
        BlockPos stove;
        final List<BlockPos> plates = new ArrayList<>();
        Vec3 herSeat, yourSeat;
        long servedAt;
    }

    private static final Map<UUID, State> ACTIVE = new HashMap<>();
    /** "day:kind" of the last meal she dealt with, so she cooks each meal once. */
    private static final Map<UUID, String> DONE = new HashMap<>();

    private Meals() {
    }

    public static Kind kindAt(long timeOfDay) {
        long t = timeOfDay % 24000L;
        if (t >= 23500 || t < 2500) return Kind.BREAKFAST;
        if (t >= 5000 && t < 7500) return Kind.LUNCH;
        if (t >= 11000 && t < 13500) return Kind.DINNER;
        return null;
    }

    /** Called from her tick every 20 ticks (server). */
    public static void tick(GirlFriendEntity gf) {
        if (!(gf.level() instanceof ServerLevel level) || gf instanceof FriendEntity) return;
        State st = ACTIVE.get(gf.getUUID());
        if (st != null) {
            run(gf, level, st);
            return;
        }
        if (!(gf.getOwner() instanceof ServerPlayer owner) || owner.level() != level || gf.isInInteraction() || gf.isSleeping()) return;
        long time = level.getOverworldClockTime() % 24000L;
        Kind k = kindAt(time);
        if (k == null) return;
        long day = com.beckytidus.girlfriendmod.util.GameCalendar.day(level) + (time >= 23500 ? 1 : 0);
        String key = day + ":" + k;
        if (key.equals(DONE.get(gf.getUUID()))) return;
        DONE.put(gf.getUUID(), key);
        start(gf, level, owner, k, day);
    }

    /** For tests: meals she ordered in (the city world). */
    public static int ORDERED_IN;

    private static void start(GirlFriendEntity gf, ServerLevel level, ServerPlayer owner, Kind k, long day) {
        InteractionDef dinner = GirlfriendContent.interaction("dinner");
        if (dinner == null || dinner.anchor == null) return;
        // the nearest dining table around her (she might be across the room)
        BlockPos near = null;
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-16, -4, -16), gf.blockPosition().offset(16, 4, 16))) {
            if (level.getBlockState(p).is(ItemRegistry.DINNER_TABLE) && (near == null || p.distSqr(gf.blockPosition()) < near.distSqr(gf.blockPosition()))) near = p.immutable();
        }
        if (near == null) return; // no table near her: no table meals
        InteractionSession.Furniture table = InteractionSession.findFurniture(level, near, gf.getDirection(), dinner.anchor);
        if (table == null) return; // a table, but not a long one (at least 1x3)
        BlockPos tableAt = BlockPos.containing(table.origin());
        List<Container> sources = sources(gf, level, tableAt);
        List<String> missing = new ArrayList<>();
        for (Need n : recipe(k)) if (count(sources, n) < n.count) missing.add(n.name);
        if (!missing.isEmpty() && com.beckytidus.girlfriendmod.city.Here.cityWorld(level)) {
            // the city: no raw beef to hunt for, she orders in (the food comes from the city)
            missing.clear();
            gf.sayUrgent(gf.pick("I ordered " + k.word + " in~ it's on the table ♥", "Takeout " + k.word + " tonight~ come sit with me!"));
            ORDERED_IN++;
        } else if (!missing.isEmpty()) {
            gf.sayUrgent(gf.pick("I wanted to make us " + k.word + "... but we're out of " + String.join(" and ", missing) + ". Could you bring some? ♥",
                "No " + k.word + " today~ we need " + String.join(" and ", missing) + ". Put them in the fridge for me?"));
            return;
        }
        for (Need n : recipe(k)) if (count(sources, n) >= n.count) take(sources, n);
        State st = new State();
        st.kind = k;
        st.day = day;
        st.phase = Phase.COOKING;
        st.ticks = 0;
        st.table = table;
        st.stove = findStove(level, tableAt);
        st.yourSeat = table.at(dinner.anchor.playerOffset);
        st.herSeat = table.at(dinner.anchor.girlfriendOffset);
        ACTIVE.put(gf.getUUID(), st);
        gf.sayUrgent(switch (k) {
            case BREAKFAST -> gf.pick("Good morning~ I'm making us waffles, eggs and bacon! ♥", "Breakfast time! Waffles and bacon coming right up~");
            case LUNCH -> gf.pick("Lunch break! I'm making cheeseburgers~", "Cheeseburgers for lunch? Cheeseburgers for lunch. ♥");
            case DINNER -> gf.pick("I'm cooking us steak tonight~ don't be late!", "Dinner's going to be so good... steak with cheese ♥");
        });
    }

    private static void run(GirlFriendEntity gf, ServerLevel level, State st) {
        st.ticks += 20;
        ServerPlayer owner = gf.getOwner() instanceof ServerPlayer p && p.level() == level ? p : null;
        if (st.phase == Phase.COOKING) {
            Vec3 at = st.stove != null ? Vec3.atBottomCenterOf(st.stove).add(0, 0, 0) : st.herSeat;
            if (!gf.isInInteraction() && gf.position().distanceToSqr(at) > 2.2 * 2.2) gf.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
            if (st.stove != null) setStove(level, st.stove, true);
            if (st.ticks % 60 == 0) level.playSound(null, gf.blockPosition(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.7f, 1.2f);
            if (st.ticks >= 240) {
                if (st.stove != null) setStove(level, st.stove, false);
                serve(gf, level, st);
                st.phase = Phase.SERVED;
                st.servedAt = level.getGameTime();
                String ready = switch (st.kind) {
                    case BREAKFAST -> "Breakfast is ready!! Come sit with me~ ♥";
                    case LUNCH -> "Lunch is ready! Cheeseburgers are on the table~";
                    case DINNER -> "Dinner's ready, my love~ come sit with me ♥";
                };
                gf.sayUrgent(ready);
                if (owner != null && owner.distanceToSqr(gf) > 32 * 32) com.beckytidus.girlfriendmod.phone.PhoneServer.textOwner(gf, ready, false);
            }
            return;
        }
        // served: wait by your seats; sit down when you come to your seat
        if (gf.isInInteraction()) return;
        boolean food = false;
        for (BlockPos p : st.plates) if (level.getBlockState(p).is(ItemRegistry.PLATE) && level.getBlockState(p).getValue(PlateBlock.MEAL).hasFood()) food = true;
        if (!food) {
            ACTIVE.remove(gf.getUUID());
            return;
        }
        if (gf.position().distanceToSqr(st.herSeat) > 1.2 * 1.2) gf.getNavigation().moveTo(st.herSeat.x, st.herSeat.y, st.herSeat.z, 1.0);
        else {
            gf.getNavigation().stop();
            gf.getLookControl().setLookAt(st.yourSeat.x, st.yourSeat.y + 1.4, st.yourSeat.z);
        }
        if (owner != null && !owner.isShiftKeyDown() && owner.position().distanceToSqr(st.yourSeat.x, owner.getY(), st.yourSeat.z) < 1.6 * 1.6
            && Math.abs(owner.getY() - st.yourSeat.y) < 1.5) {
            InteractionDef def = GirlfriendContent.interaction("dinner");
            if (def != null) gf.startInteraction(owner, def, true);
            return;
        }
        // nobody came: she eats hers and leaves yours on the table
        if (level.getGameTime() - st.servedAt > 2400) {
            gf.setHunger(gf.getHunger() + 35);
            gf.sayUrgent(gf.pick("I ate mine~ yours is still on the table, okay? ♥", "Your " + st.kind.word + "'s waiting on the table for you~"));
            ACTIVE.remove(gf.getUUID());
        }
    }

    private static void serve(GirlFriendEntity gf, ServerLevel level, State st) {
        InteractionSession.Furniture t = st.table;
        Direction fwd = t.forward();
        BlockPos center = BlockPos.containing(t.origin());
        st.plates.clear();
        if (t.depth() > 0) {
            // two rows: a plate on each row, in front of each of you
            for (Direction side : new Direction[]{fwd.getOpposite(), fwd}) {
                BlockPos row = BlockPos.containing(t.origin().add(side.getStepX() * 0.5, 0, side.getStepZ() * 0.5));
                place(level, row.above(), st.kind, side.getOpposite(), false, st);
            }
        } else {
            place(level, center.above(), st.kind, fwd, true, st);
        }
        level.playSound(null, center, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    private static void place(ServerLevel level, BlockPos p, Kind k, Direction facing, boolean dbl, State st) {
        BlockState there = level.getBlockState(p);
        if (!there.isAir() && !there.is(ItemRegistry.PLATE)) return;
        level.setBlockAndUpdate(p, ItemRegistry.PLATE.defaultBlockState().setValue(PlateBlock.FACING, facing)
            .setValue(PlateBlock.MEAL, k.plate).setValue(PlateBlock.DOUBLE, dbl));
        st.plates.add(p.immutable());
    }

    /** Right-clicked a plate with food: sit down together, or eat on your own if she isn't around. */
    public static void usePlate(Level level, BlockPos pos, Player player) {
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return;
        GirlFriendEntity gf = com.beckytidus.girlfriendmod.block.FurnitureBlock.nearestGirlfriend(level, player, 16);
        InteractionDef def = GirlfriendContent.interaction("dinner");
        if (gf != null && def != null && !gf.isInInteraction() && gf.startInteraction(sp, def, true) == null) return;
        eat(sl, sp, null, pos, 2);
    }

    /** The dinner scene ended: if there's food on the plates by the table, you both ate it. */
    public static void onDinnerEnd(GirlFriendEntity gf, ServerPlayer player, boolean ateLongEnough) {
        if (!ateLongEnough || !(gf.level() instanceof ServerLevel level)) return;
        if (eat(level, player, gf, player.blockPosition(), 3)) {
            ACTIVE.remove(gf.getUUID());
            gf.sayLater(gf.pick("Mmm~ was it good? ...You ate everything. Good boy ♥", "*leans back, happy* I love eating with you.",
                "Same time tomorrow? It's a date~"), 30);
        }
    }

    /** Eats the food on plates within {@code r} of {@code around}; feeds you (and her). Returns whether there was food. */
    private static boolean eat(ServerLevel level, ServerPlayer player, GirlFriendEntity gf, BlockPos around, int r) {
        boolean any = false;
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-r, -1, -r), around.offset(r, 2, r))) {
            BlockState s = level.getBlockState(p);
            if (!s.is(ItemRegistry.PLATE) || !s.getValue(PlateBlock.MEAL).hasFood()) continue;
            Kind k = switch (s.getValue(PlateBlock.MEAL)) {
                case BREAKFAST -> Kind.BREAKFAST;
                case LUNCH -> Kind.LUNCH;
                default -> Kind.DINNER;
            };
            if (!any) {
                player.getFoodData().eat(k.food, k.saturation);
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6f, 1.0f);
                if (gf != null) {
                    gf.setHunger(gf.getHunger() + 35);
                    gf.setMoodLevel(gf.getMoodLevel() + 8);
                    gf.addAffection(3);
                }
            }
            any = true;
            BlockPos plate = p.immutable();
            level.setBlockAndUpdate(plate, s.setValue(PlateBlock.MEAL, PlateBlock.Meal.DIRTY));
            // dirty plates wait for you to clear them and wash them; if nobody does, she clears them herself after a while
            com.beckytidus.girlfriendmod.util.Later.run(6000, () -> {
                if (level.getBlockState(plate).is(ItemRegistry.PLATE) && level.getBlockState(plate).getValue(PlateBlock.MEAL) == PlateBlock.Meal.DIRTY)
                    level.removeBlock(plate, false);
            });
        }
        return any;
    }

    // ---------------------------------------------------------------- ingredients

    private static List<Container> sources(GirlFriendEntity gf, ServerLevel level, BlockPos table) {
        List<Container> out = new ArrayList<>();
        out.add(gf.getStorage());
        if (gf.getBackpack() != null) out.add(gf.getBackpack());
        for (BlockPos p : BlockPos.betweenClosed(table.offset(-12, -3, -12), table.offset(12, 3, 12))) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof Container c && !(be instanceof net.minecraft.world.level.block.entity.HopperBlockEntity)) out.add(c);
        }
        // her farm: chests in her work area (if it's further away)
        if (gf.hasZone()) {
            int n = 0;
            for (long col : gf.getZone()) {
                if (n++ > 4000) break;
                int x = BlockPos.getX(col), z = BlockPos.getZ(col);
                for (int dy = -4; dy <= 4; dy++) {
                    BlockEntity be = level.getBlockEntity(new BlockPos(x, gf.getBlockY() + dy, z));
                    if (be instanceof Container c && !out.contains(c)) out.add(c);
                }
            }
        }
        return out;
    }

    private static boolean matches(ItemStack s, Need n) {
        for (Item i : n.items) if (s.is(i)) return true;
        return false;
    }

    private static int count(List<Container> cs, Need n) {
        int c = 0;
        for (Container con : cs) for (int i = 0; i < con.getContainerSize(); i++) if (matches(con.getItem(i), n)) c += con.getItem(i).getCount();
        return c;
    }

    private static void take(List<Container> cs, Need n) {
        int left = n.count;
        for (Container con : cs) {
            for (int i = 0; i < con.getContainerSize() && left > 0; i++) {
                ItemStack s = con.getItem(i);
                if (!matches(s, n)) continue;
                if (s.is(Items.MILK_BUCKET)) {
                    con.setItem(i, new ItemStack(Items.BUCKET)); // the cheese is made, the bucket stays
                    left--;
                } else {
                    int t = Math.min(left, s.getCount());
                    s.shrink(t);
                    left -= t;
                }
            }
            con.setChanged();
            if (left <= 0) return;
        }
    }

    /** Food you hand her that she cooks with: she keeps it for meals. */
    public static boolean isIngredient(ItemStack s) {
        return s.is(Items.WHEAT) || s.is(Items.EGG) || s.is(Items.PORKCHOP) || s.is(Items.BEEF) || s.is(Items.MILK_BUCKET);
    }

    private static BlockPos findStove(ServerLevel level, BlockPos table) {
        for (BlockPos p : BlockPos.betweenClosed(table.offset(-10, -2, -10), table.offset(10, 2, 10))) {
            if (level.getBlockState(p).is(ItemRegistry.STOVE)) return p.immutable();
        }
        return null;
    }

    private static void setStove(ServerLevel level, BlockPos p, boolean lit) {
        BlockState s = level.getBlockState(p);
        if (s.hasProperty(LitFurnitureBlock.LIT) && s.getValue(LitFurnitureBlock.LIT) != lit) level.setBlockAndUpdate(p, s.setValue(LitFurnitureBlock.LIT, lit));
    }

    /** For the scene pictures: start a meal right now (ingredients optional). */
    public static void cookNow(GirlFriendEntity gf, ServerPlayer owner, Kind k, boolean free) {
        if (!(gf.level() instanceof ServerLevel level)) return;
        if (free) {
            gf.getStorage().addItem(new ItemStack(Items.WHEAT, 2));
            gf.getStorage().addItem(new ItemStack(Items.EGG, 2));
            gf.getStorage().addItem(new ItemStack(Items.PORKCHOP, 2));
            gf.getStorage().addItem(new ItemStack(Items.BEEF, 2));
            gf.getStorage().addItem(new ItemStack(Items.MILK_BUCKET));
        }
        ACTIVE.remove(gf.getUUID());
        start(gf, level, owner, k, 0);
        State st = ACTIVE.get(gf.getUUID());
        if (st != null) {
            serve(gf, level, st);
            st.phase = Phase.SERVED;
            st.servedAt = level.getGameTime();
        }
    }
}
