package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The useful stuff: ore sense, mining help (torches, picking up drops, holding your junk), potions (brewing and using them on you),
 * the backpack, remembering places, and taking care of the base (replanting, farm expansion, smelting, chest labels,
 * repairs, experience bottles, trading, paths).
 */
public class Helper {
    private final LifeEvents life;
    private final GirlFriendEntity gf;

    public Helper(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    // ================================================================ save / load

    private final List<String> places = new ArrayList<>(); // "name|x|y|z|dim"
    private final Set<Long> announcedOres = new HashSet<>();
    private int xp;
    private long lastTradeDay = -1;

    public void reset() {
        places.clear();
    }

    public String save() {
        StringBuilder sb = new StringBuilder();
        for (String p : places) sb.append("place=").append(p).append('\n');
        sb.append("xp=").append(xp).append('\n').append("tradeDay=").append(lastTradeDay).append('\n');
        return sb.toString();
    }

    public boolean load(String k, String v) {
        switch (k) {
            case "place" -> places.add(v);
            case "xp" -> xp = (int) num(v);
            case "tradeDay" -> lastTradeDay = num(v);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String path(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static String path(BlockState st) {
        return BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
    }

    // ================================================================ tick

    private int oreCooldown = 1200, torchNag, potionCooldown;

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (potionCooldown > 0) potionCooldown -= 20;
        potions(owner, dist);
        boolean underground = owner.level() == gf.level() && !level.canSeeSky(owner.blockPosition()) && owner.getY() < 60;
        if (gf.isFollowingOwner() && dist < 10 * 10 && underground) {
            if (gf.tickCount % 100 == 0) torches(level, owner);
            if (gf.tickCount % 40 == 0) pickUpDrops(level, owner);
        }
        if (gf.tickCount % 100 == 0 && gf.isFollowingOwner() && dist < 10 * 10) holdJunk(owner);
        if ((oreCooldown -= 20) <= 0 && underground && dist < 8 * 8) oreSense(level, owner);
        if (gf.tickCount % 100 == 0 && dist < 24 * 24) rememberPlaces(level, owner);
        if (gf.tickCount % 600 == 0 && !gf.isFollowingOwner() && gf.hasZone() && gf.inZone(gf.blockPosition())) baseChores(level, owner, dist);
        if (gf.tickCount % 200 == 0 && gf.isZoneWorking()) xp += 2;
        if (xp >= 100 && dist < 8 * 8 && !gf.isInInteraction()) {
            xp -= 100;
            ItemStack b = new ItemStack(Items.EXPERIENCE_BOTTLE, 4);
            b.set(DataComponents.CUSTOM_NAME, Component.literal("Saved-Up Experience ♥"));
            gf.giveToOwner(b);
            gf.say(gf.pick("I saved up some experience for you~ For enchanting!", "*hands you glowing bottles* Experience I collected while working. Use it well~"));
        }
    }

    // ================================================================ ore sense

    private void oreSense(ServerLevel level, ServerPlayer owner) {
        oreCooldown = 600;
        BlockPos c = owner.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -6, -8), c.offset(8, 6, 8))) {
            String name = path(level.getBlockState(p));
            if (!(name.contains("diamond_ore") || name.equals("ancient_debris") || name.contains("emerald_ore"))) continue;
            if (!announcedOres.add(p.asLong())) continue;
            oreCooldown = 6000;
            var look = owner.getLookAngle();
            double dx = p.getX() + 0.5 - owner.getX(), dz = p.getZ() + 0.5 - owner.getZ(), dy = p.getY() - owner.getY();
            double front = dx * look.x + dz * look.z, right = dx * -look.z + dz * look.x;
            String where = Math.abs(dy) > 3 ? (dy > 0 ? "above us" : "below us") : Math.abs(front) > Math.abs(right) ? (front > 0 ? "ahead" : "behind us") : (right > 0 ? "to the right" : "to the left");
            gf.say(gf.pick("*tilts her head* I think there's something shiny nearby... " + where + "?", "Ooh, I have a feeling... check " + where + "~", "My sparkle sense is tingling! Somewhere " + where + "!"));
            gf.triggerEmote(Emotes.HAPPY, 30);
            return;
        }
    }

    // ================================================================ mining help

    private void torches(ServerLevel level, ServerPlayer owner) {
        BlockPos feet = gf.blockPosition();
        if (level.getBrightness(LightLayer.BLOCK, feet) > 5 || level.getBrightness(LightLayer.BLOCK, owner.blockPosition()) > 5) return;
        BlockPos spot = null;
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 1, 2))) {
            if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && !p.equals(owner.blockPosition())) {
                spot = p.immutable();
                break;
            }
        }
        if (spot == null) return;
        if (com.beckytidus.girlfriendmod.city.Here.cityWorld(gf.level())) return; // the city has its street lights
        if (!take(Items.TORCH, 1)) {
            boolean coal = take(Items.COAL, 1) || take(Items.CHARCOAL, 1);
            if (coal && take(Items.STICK, 1)) gf.keepItem(new ItemStack(Items.TORCH, 3));
            else {
                if (coal) gf.keepItem(new ItemStack(Items.COAL));
                if (--torchNag <= 0) {
                    torchNag = 12;
                    gf.say(gf.pick("It's so dark... give me some torches and I'll light the way!", "I'm out of torches~ (put some in my pockets!)"));
                }
                return;
            }
        }
        level.setBlock(spot, Blocks.TORCH.defaultBlockState(), 3);
        level.playSound(null, spot, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7f, 1.2f);
    }

    private void pickUpDrops(ServerLevel level, ServerPlayer owner) {
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(8), e -> e.isAlive() && e.getAge() > 200)) {
            if (it.getOwner() == owner) continue; // you threw it on purpose
            ItemStack s = it.getItem().copy();
            if (keep(s)) {
                it.discard();
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, it.getX(), it.getY() + 0.2, it.getZ(), 2, 0.1, 0.1, 0.1, 0);
            } else {
                it.setItem(s);
            }
        }
    }

    private static final Set<String> JUNK = Set.of("cobblestone", "cobbled_deepslate", "dirt", "gravel", "andesite", "diorite", "granite", "tuff", "netherrack",
        "deepslate", "blackstone", "basalt", "calcite", "stone");

    private void holdJunk(ServerPlayer owner) {
        var inv = owner.getInventory();
        int empty = 0;
        for (int i = 0; i < 36; i++) if (inv.getItem(i).isEmpty()) empty++;
        if (empty > 2) return;
        int moved = 0;
        for (int i = 9; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !JUNK.contains(path(s.getItem()))) continue;
            ItemStack copy = s.copy();
            if (keep(copy)) {
                inv.setItem(i, ItemStack.EMPTY);
                moved++;
            } else {
                s.setCount(copy.getCount());
                break;
            }
        }
        if (moved > 0) gf.say(gf.pick("Your pockets are full~ I'll carry the rocks for you!", "*takes the cobblestone* I've got it, " + life.petName() + ". Keep mining~"));
        else if (gf.getRandom().nextInt(10) == 0) gf.say("Our pockets are both full... I need a backpack! (Hint hint~)");
    }

    // ================================================================ pockets + backpack

    /** Put something in her pockets, then her backpack. Shrinks the stack by what fit; true if all of it fit. */
    public boolean keep(ItemStack s) {
        if (gf.keepItem(s)) return true;
        SimpleContainer bag = gf.getBackpack();
        if (bag == null) return false;
        ItemStack left = bag.addItem(s);
        s.setCount(left.getCount());
        return left.isEmpty();
    }

    /** Take items from her pockets/backpack. */
    public boolean take(Item item, int n) {
        int have = 0;
        List<SimpleContainer> cs = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) cs.add(gf.getBackpack());
        for (SimpleContainer c : cs) for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) have += c.getItem(i).getCount();
        if (have < n) return false;
        for (SimpleContainer c : cs) {
            for (int i = 0; i < c.getContainerSize() && n > 0; i++) {
                ItemStack s = c.getItem(i);
                if (!s.is(item)) continue;
                int t = Math.min(n, s.getCount());
                s.shrink(t);
                n -= t;
            }
            c.setChanged();
        }
        return true;
    }

    private ItemStack findPotion(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> type, boolean remove) {
        List<SimpleContainer> cs = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) cs.add(gf.getBackpack());
        for (SimpleContainer c : cs) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                PotionContents pc = s.get(DataComponents.POTION_CONTENTS);
                if (pc == null || !pc.is(type)) continue;
                ItemStack out = s.copyWithCount(1);
                if (remove) {
                    s.shrink(1);
                    c.setChanged();
                }
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    // ================================================================ potions

    private long lastNetherPotionDay = -1;

    private void potions(ServerPlayer owner, double dist) {
        if (dist > 8 * 8 || potionCooldown > 0 || !owner.isAlive()) return;
        if (owner.getHealth() < 8 && (!findPotion(Potions.HEALING, true).isEmpty() || !findPotion(Potions.STRONG_HEALING, true).isEmpty() || !findPotion(Potions.REGENERATION, true).isEmpty())) {
            owner.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 1));
            owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            gf.keepItem(new ItemStack(Items.GLASS_BOTTLE));
            gf.say(gf.pick("Drink this! *tips a healing potion to your lips* You're okay, I've got you.", "*panics and shoves a potion at you* DRINK. NOW. Please!"));
            potionCooldown = 400;
            return;
        }
        if ((owner.isOnFire() || owner.isInLava()) && !owner.hasEffect(MobEffects.FIRE_RESISTANCE) && !findPotion(Potions.FIRE_RESISTANCE, true).isEmpty()) {
            owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 3600, 0));
            gf.keepItem(new ItemStack(Items.GLASS_BOTTLE));
            gf.say("You're ON FIRE! *throws a fire resistance potion at you* Stop, drop, and drink!");
            potionCooldown = 400;
            return;
        }
        long d = GameCalendar.day(gf.level());
        if (owner.level().dimension() == net.minecraft.world.level.Level.NETHER && d != lastNetherPotionDay) {
            ItemStack fr = findPotion(Potions.FIRE_RESISTANCE, true);
            if (fr.isEmpty()) fr = findPotion(Potions.LONG_FIRE_RESISTANCE, true);
            if (!fr.isEmpty()) {
                lastNetherPotionDay = d;
                gf.giveToOwner(fr);
                gf.say("It's so hot here... take this, just in case. *hands you a fire resistance potion*");
            }
        }
    }

    /** At home, with a brewing stand in her area: bottles + nether wart + an ingredient from the chests = 3 potions. */
    private boolean brew(ServerLevel level, List<Container> chests) {
        BlockPos stand = SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(Blocks.BREWING_STAND));
        if (stand == null) return false;
        Object[][] recipes = {{Items.GLISTERING_MELON_SLICE, Potions.HEALING}, {Items.MAGMA_CREAM, Potions.FIRE_RESISTANCE}, {Items.GHAST_TEAR, Potions.REGENERATION},
            {Items.GOLDEN_CARROT, Potions.NIGHT_VISION}, {Items.SUGAR, Potions.SWIFTNESS}, {Items.PUFFERFISH, Potions.WATER_BREATHING}};
        for (Object[] r : recipes) {
            Item ing = (Item) r[0];
            Container a = withItem(chests, ing), b = withItem(chests, Items.NETHER_WART), c = withCount(chests, Items.GLASS_BOTTLE, 3);
            if (a == null || b == null || c == null) continue;
            remove(a, ing, 1);
            remove(b, Items.NETHER_WART, 1);
            remove(c, Items.GLASS_BOTTLE, 3);
            @SuppressWarnings("unchecked")
            var type = (net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion>) r[1];
            ItemStack potions = PotionContents.createItemStack(Items.POTION, type);
            potions.setCount(1);
            for (int i = 0; i < 3; i++) {
                ItemStack one = potions.copy();
                if (i == 0 && (type == Potions.HEALING || type == Potions.FIRE_RESISTANCE)) keep(one);
                else insert(chests, one);
            }
            gf.getNavigation().moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0.9);
            level.playSound(null, stand, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1f, 1f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, stand.getX() + 0.5, stand.getY() + 1, stand.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
            gf.say(gf.pick("*bubble bubble* I brewed some potions~ I'll keep one on me, just in case.", "Potion time! Don't drink the weird ones."));
            return true;
        }
        return false;
    }

    // ================================================================ remembering places

    private static String pretty(String id) {
        String n = id.replace("minecraft:", "");
        if (n.startsWith("village")) return "Village";
        if (n.contains("pyramid")) return n.contains("desert") ? "Desert Temple" : "Pyramid";
        if (n.contains("jungle")) return "Jungle Temple";
        if (n.contains("ruined_portal")) return "Ruined Portal";
        if (n.contains("ancient_city")) return "Ancient City";
        if (n.contains("fortress")) return "Nether Fortress";
        if (n.contains("bastion")) return "Bastion";
        if (n.contains("stronghold")) return "Stronghold";
        if (n.contains("mansion")) return "Woodland Mansion";
        if (n.contains("monument")) return "Ocean Monument";
        if (n.contains("shipwreck")) return "Shipwreck";
        if (n.contains("trial")) return "Trial Chambers";
        if (n.contains("trail")) return "Trail Ruins";
        if (n.contains("outpost")) return "Pillager Outpost";
        if (n.contains("igloo")) return "Igloo";
        if (n.contains("swamp_hut") || n.contains("witch")) return "Witch Hut";
        if (n.contains("mineshaft")) return "Mineshaft";
        if (n.contains("end_city")) return "End City";
        if (n.contains("ocean_ruin")) return "Ocean Ruins";
        return null;
    }

    private void rememberPlaces(ServerLevel level, ServerPlayer owner) {
        if (owner.level() != gf.level() || places.size() >= 80) return;
        BlockPos at = owner.blockPosition();
        String found = null;
        try {
            var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            // only a structure you're actually standing in: its pieces, not its huge outer box (that one reaches up to the
            // grass for trial chambers and mineshafts). Underground ones also need you to be out of the open sky.
            for (var s : level.structureManager().getAllStructuresAt(at).keySet()) {
                var key = reg.getKey(s);
                String name = key == null ? null : pretty(key.getPath());
                if (name == null) continue;
                var only = net.minecraft.core.HolderSet.direct(reg.wrapAsHolder(s));
                boolean inside = level.structureManager().getStructureWithPieceAt(at, only).isValid()
                    || level.structureManager().getStructureWithPieceAt(at.below(), only).isValid();
                if (!inside) continue;
                boolean underground = name.equals("Mineshaft") || name.equals("Trial Chambers") || name.equals("Stronghold")
                    || name.equals("Ancient City");
                if (underground && level.canSeeSky(at)) continue;
                found = name;
                break;
            }
        } catch (RuntimeException ignored) {
        }
        if (found == null && SceneActions.find(level, at, 4, st -> st.is(Blocks.NETHER_PORTAL)) != null) found = "Nether Portal";
        if (found == null) return;
        String dim = level.dimension().toString();
        for (String p : places) {
            String[] f = p.split("\\|");
            if (f.length < 5 || !f[0].equals(found) || !f[4].equals(dim)) continue;
            double dx = Integer.parseInt(f[1]) - at.getX(), dz = Integer.parseInt(f[3]) - at.getZ();
            if (dx * dx + dz * dz < 128 * 128) return;
        }
        places.add(found + "|" + at.getX() + "|" + at.getY() + "|" + at.getZ() + "|" + dim);
        while (places.size() > 100) places.remove(0);
        String where = " (" + at.getX() + ", " + at.getY() + ", " + at.getZ() + ")";
        gf.say(gf.pick("Ooh, we're in " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(found) + "! I'll remember it's right here" + where + "~", "*writes in her notebook* " + found + ", right here at " + at.getX() + ", " + at.getZ() + ". Noted!", capitalA(found) + "! Adding it to our map of places" + where + " ♥"));
        life.diary("We found " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(found) + " at " + at.getX() + ", " + at.getZ() + ".");
    }

    public List<String> places() {
        return places;
    }

    /** "Where's the village?" — the nearest remembered place matching the words, or null. */
    public String whereIs(String text, BlockPos from, String dim) {
        String best = null;
        double bestD = Double.MAX_VALUE;
        for (String p : places) {
            String[] f = p.split("\\|");
            if (f.length < 5 || !f[4].equals(dim)) continue;
            boolean match = false;
            for (String w : f[0].toLowerCase(java.util.Locale.ROOT).split(" ")) if (w.length() > 3 && text.contains(w)) match = true;
            if (!match) continue;
            int x = Integer.parseInt(f[1]), z = Integer.parseInt(f[3]);
            double d = Math.hypot(x - from.getX(), z - from.getZ());
            if (d < bestD) {
                bestD = d;
                best = "The " + f[0] + " is at " + x + ", " + z + " — about " + (int) d + " blocks " + compass(x - from.getX(), z - from.getZ()) + " of you~";
            }
        }
        return best;
    }

    public static String compass(double dx, double dz) {
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        String[] dirs = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
        return dirs[(int) Math.floorMod(Math.round(a / 45.0), 8)];
    }

    /** A compass pointing to a remembered place. */
    public ItemStack placeCompass(int index) {
        if (index < 0 || index >= places.size()) return ItemStack.EMPTY;
        String[] f = places.get(index).split("\\|");
        ItemStack c = new ItemStack(Items.COMPASS);
        var dim = gf.level().getServer().getAllLevels();
        for (ServerLevel l : dim) {
            if (l.dimension().toString().equals(f[4])) {
                c.set(DataComponents.LODESTONE_TRACKER, new net.minecraft.world.item.component.LodestoneTracker(java.util.Optional.of(
                    net.minecraft.core.GlobalPos.of(l.dimension(), new BlockPos(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3])))), false));
            }
        }
        c.set(DataComponents.CUSTOM_NAME, Component.literal("→ " + f[0]));
        return c;
    }

    // ================================================================ base chores (while she's at home in her area)

    private int chore;

    List<Container> chests(ServerLevel level) {
        List<Container> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-16, -4, -16), gf.blockPosition().offset(16, 4, 16))) {
            if (!gf.inZone(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) out.add((Container) be);
        }
        return out;
    }

    private static Container withItem(List<Container> cs, Item item) {
        return withCount(cs, item, 1);
    }

    private static Container withCount(List<Container> cs, Item item, int n) {
        for (Container c : cs) {
            int have = 0;
            for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) have += c.getItem(i).getCount();
            if (have >= n) return c;
        }
        return null;
    }

    private static void remove(Container c, Item item, int n) {
        for (int i = 0; i < c.getContainerSize() && n > 0; i++) {
            ItemStack s = c.getItem(i);
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
        c.setChanged();
    }

    private static ItemStack insert(List<Container> cs, ItemStack s) {
        for (Container c : cs) {
            for (int i = 0; i < c.getContainerSize() && !s.isEmpty(); i++) {
                ItemStack cur = c.getItem(i);
                if (cur.isEmpty()) {
                    c.setItem(i, s.copy());
                    s.setCount(0);
                } else if (ItemStack.isSameItemSameComponents(cur, s) && cur.getCount() < cur.getMaxStackSize()) {
                    int m = Math.min(s.getCount(), cur.getMaxStackSize() - cur.getCount());
                    cur.grow(m);
                    s.shrink(m);
                }
            }
            c.setChanged();
            if (s.isEmpty()) break;
        }
        return s;
    }

    private void baseChores(ServerLevel level, ServerPlayer owner, double dist) {
        List<Container> chests = chests(level);
        dropOffJunk(chests);
        switch (chore++ % 8) {
            case 6 -> life.chores().fridge(level, chests, owner, dist);
            case 7 -> life.chores().enchanting(level, chests);
            case 0 -> smelting(level, chests);
            case 1 -> labels(level);
            case 2 -> repairs(level, chests, owner);
            case 3 -> {
                if (!brew(level, chests)) trade(level, owner, dist);
            }
            case 4 -> farmExpand(level, chests);
            default -> {
                // (paths & holes is retired: she doesn't dig or fill anymore)
            }
        }
    }

    /** Rocks she carried for you go into the chests at home. */
    private void dropOffJunk(List<Container> chests) {
        if (chests.isEmpty()) return;
        List<SimpleContainer> cs = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) cs.add(gf.getBackpack());
        for (SimpleContainer c : cs) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (s.isEmpty() || !JUNK.contains(path(s.getItem()))) continue;
                c.setItem(i, insert(chests, s.copy()));
            }
            c.setChanged();
        }
    }

    /** Refuel furnaces from the chests and put finished items away. */
    private void smelting(ServerLevel level, List<Container> chests) {
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-16, -4, -16), gf.blockPosition().offset(16, 4, 16))) {
            if (!gf.inZone(p) || !(level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity f)) continue;
            ItemStack out = f.getItem(2);
            if (!out.isEmpty() && !chests.isEmpty()) f.setItem(2, insert(chests, out.copy()));
            if (f.getItem(1).isEmpty() && !f.getItem(0).isEmpty()) {
                for (Item fuel : new Item[]{Items.COAL, Items.CHARCOAL, Items.COAL_BLOCK, Items.BLAZE_ROD, Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.OAK_PLANKS}) {
                    Container c = withItem(chests, fuel);
                    if (c == null) continue;
                    int n = Math.min(16, count(c, fuel));
                    remove(c, fuel, n);
                    f.setItem(1, new ItemStack(fuel, n));
                    break;
                }
            }
            f.setChanged();
        }
    }

    private static int count(Container c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    /** An item frame on the front of each chest showing what's mostly inside. */
    private void labels(ServerLevel level) {
        int placed = 0;
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-16, -4, -16), gf.blockPosition().offset(16, 4, 16))) {
            if (placed >= 3 || !gf.inZone(p)) continue;
            BlockState st = level.getBlockState(p);
            if (!(level.getBlockEntity(p) instanceof ChestBlockEntity chest) || !st.hasProperty(net.minecraft.world.level.block.ChestBlock.FACING)) continue;
            Direction face = st.getValue(net.minecraft.world.level.block.ChestBlock.FACING);
            BlockPos front = p.relative(face);
            if (!level.getBlockState(front).isAir()) continue;
            if (!level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(front)).isEmpty()) continue;
            java.util.Map<Item, Integer> c = new java.util.HashMap<>();
            for (int i = 0; i < chest.getContainerSize(); i++) if (!chest.getItem(i).isEmpty()) c.merge(chest.getItem(i).getItem(), chest.getItem(i).getCount(), Integer::sum);
            if (c.isEmpty()) continue;
            Item top = c.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).get().getKey();
            var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, p, face);
            frame.setItem(new ItemStack(top), false);
            if (frame.survives()) {
                level.addFreshEntity(frame);
                placed++;
            }
        }
        if (placed > 0 && gf.getRandom().nextInt(2) == 0) gf.say("I labeled the chests so we can find stuff~ You're welcome!");
    }

    /** Repairs: damaged tools/armor in the chests (and yours while you sleep), with the right materials, at an anvil. */
    private void repairs(ServerLevel level, List<Container> chests, ServerPlayer owner) {
        BlockPos anvil = SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(BlockTags.ANVIL));
        if (anvil == null) return;
        List<ItemStack> broken = new ArrayList<>();
        for (Container c : chests) for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isDamaged()) broken.add(c.getItem(i));
        if (owner.isSleeping() && owner.distanceToSqr(gf) < 24 * 24) for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack s = owner.getInventory().getItem(i);
            if (s.isDamaged()) broken.add(s);
        }
        int fixed = 0;
        for (ItemStack tool : broken) {
            var rep = tool.get(DataComponents.REPAIRABLE);
            if (rep == null) continue;
            for (Container c : chests) {
                for (int i = 0; i < c.getContainerSize() && tool.isDamaged(); i++) {
                    ItemStack mat = c.getItem(i);
                    if (mat.isEmpty() || !rep.isValidRepairItem(mat)) continue;
                    mat.shrink(1);
                    tool.setDamageValue(Math.max(0, tool.getDamageValue() - tool.getMaxDamage() / 4));
                    c.setChanged();
                }
            }
            fixed++;
            if (fixed >= 3) break;
        }
        if (fixed > 0) {
            level.playSound(null, anvil, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
            gf.say(gf.pick("*clang clang* Fixed up our tools~", "I repaired your stuff at the anvil! Good as new~"));
        }
    }

    /** Once a day, she trades emeralds from the piggy bank with a villager for something useful. */
    private void trade(ServerLevel level, ServerPlayer owner, double dist) {
        long d = GameCalendar.day(level);
        if (d == lastTradeDay) return;
        BlockPos bank = SceneActions.find(level, gf.blockPosition(), 24, st -> BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("piggy_bank"));
        if (bank == null || !(level.getBlockEntity(bank) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity box)) return;
        var villagers = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, gf.getBoundingBox().inflate(24));
        if (villagers.isEmpty() || count(box, Items.EMERALD) < 6) return;
        lastTradeDay = d;
        remove(box, Items.EMERALD, 6);
        ItemStack[] goods = {new ItemStack(Items.BREAD, 12), new ItemStack(Items.ARROW, 32), new ItemStack(Items.BOOKSHELF, 3), new ItemStack(Items.IRON_PICKAXE),
            new ItemStack(Items.GOLDEN_CARROT, 8), new ItemStack(Items.GLASS, 16), new ItemStack(Items.LANTERN, 4), new ItemStack(Items.EXPERIENCE_BOTTLE, 4)};
        ItemStack got = goods[gf.getRandom().nextInt(goods.length)].copy();
        var v = villagers.get(0);
        gf.getNavigation().moveTo(v, 0.9);
        level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1f, 1f);
        String what = got.getCount() + " " + got.getHoverName().getString();
        if (dist < 16 * 16) gf.giveToOwner(got);
        else insert(chests(level), got);
        gf.say("I traded with a villager! Got " + what + " for our piggy bank emeralds~");
    }

    /** Farm job: when every farmland is planted, she tills a little more next to it (near water) and plants it. */
    private void farmExpand(ServerLevel level, List<Container> chests) {
        if (gf.getZoneJob() != GirlFriendEntity.JOB_FARM) return;
        Item seed = null;
        for (Item s : new Item[]{Items.WHEAT_SEEDS, Items.CARROT, Items.POTATO, Items.BEETROOT_SEEDS}) if (withItem(chests, s) != null) seed = s;
        if (seed == null) return;
        int done = 0;
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-12, -3, -12), gf.blockPosition().offset(12, 3, 12))) {
            if (done >= 4 || !gf.inZone(p)) continue;
            BlockState st = level.getBlockState(p);
            if (!(st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.DIRT)) || !level.getBlockState(p.above()).isAir()) continue;
            boolean nextToFarm = false;
            for (Direction dir : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(dir)).is(Blocks.FARMLAND)) nextToFarm = true;
            if (!nextToFarm) continue;
            boolean water = SceneActions.find(level, p, 4, s -> s.is(Blocks.WATER)) != null;
            if (!water) continue;
            Container c = withItem(chests, seed);
            if (c == null) break;
            remove(c, seed, 1);
            level.setBlock(p.immutable(), Blocks.FARMLAND.defaultBlockState(), 3);
            net.minecraft.world.level.block.Block crop = seed == Items.CARROT ? Blocks.CARROTS : seed == Items.POTATO ? Blocks.POTATOES : seed == Items.BEETROOT_SEEDS ? Blocks.BEETROOTS : Blocks.WHEAT;
            level.setBlock(p.above(), crop.defaultBlockState(), 3);
            done++;
        }
        if (done > 0) gf.say(gf.pick("I made the farm a little bigger~", "More farm! More food! *dusts off her hands*"));
    }

    /** Paths job: grass in her area becomes path, and little holes get filled (with the rocks she carried for you). */
    private void paths(ServerLevel level, List<Container> chests) {
        int done = 0;
        for (BlockPos p : BlockPos.betweenClosed(gf.blockPosition().offset(-12, -3, -12), gf.blockPosition().offset(12, 3, 12))) {
            if (done >= 8 || !gf.inZone(p)) continue;
            BlockState st = level.getBlockState(p);
            if (st.is(Blocks.GRASS_BLOCK) && level.getBlockState(p.above()).isAir()) {
                level.setBlock(p.immutable(), Blocks.DIRT_PATH.defaultBlockState(), 3);
                done++;
            } else if (st.isAir() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) && level.canSeeSky(p)) {
                int sides = 0;
                for (Direction dir : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(dir)).isFaceSturdy(level, p.relative(dir), dir.getOpposite())) sides++;
                if (sides < 4) continue;
                Item fill = take(Items.DIRT, 1) ? Items.DIRT : take(Items.COBBLESTONE, 1) ? Items.COBBLESTONE : null;
                if (fill == null) {
                    Container c = withItem(chests, Items.DIRT);
                    if (c == null) continue;
                    remove(c, Items.DIRT, 1);
                    fill = Items.DIRT;
                }
                level.setBlock(p.immutable(), fill == Items.DIRT ? Blocks.DIRT.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState(), 3);
                done++;
            }
        }
        if (done > 0) level.playSound(null, gf.blockPosition(), SoundEvents.SHOVEL_FLATTEN.value(), SoundSource.BLOCKS, 0.8f, 1f);
    }

    // ================================================================ replanting trees you chop

    /** You broke a log at the bottom of a tree: she plants a sapling there. */
    public void onLogBroken(ServerLevel level, BlockPos pos, BlockState log) {
        String p = path(log);
        if (!p.endsWith("_log") && !p.endsWith("_stem")) return;
        BlockState below = level.getBlockState(pos.below());
        if (!below.is(BlockTags.DIRT)) return;
        String wood = p.replace("stripped_", "").replace("_log", "").replace("_stem", "");
        net.minecraft.world.level.block.Block sapling = switch (wood) {
            case "spruce" -> Blocks.SPRUCE_SAPLING;
            case "birch" -> Blocks.BIRCH_SAPLING;
            case "jungle" -> Blocks.JUNGLE_SAPLING;
            case "acacia" -> Blocks.ACACIA_SAPLING;
            case "dark_oak" -> Blocks.DARK_OAK_SAPLING;
            case "cherry" -> Blocks.CHERRY_SAPLING;
            case "mangrove" -> Blocks.MANGROVE_PROPAGULE;
            case "pale_oak" -> Blocks.PALE_OAK_SAPLING;
            case "oak" -> Blocks.OAK_SAPLING;
            default -> null;
        };
        if (sapling == null) return;
        pendingSapling = pos.immutable();
        pendingSaplingBlock = sapling;
        pendingSaplingTicks = 100;
    }

    private BlockPos pendingSapling;
    private net.minecraft.world.level.block.Block pendingSaplingBlock;
    private int pendingSaplingTicks;

    public void fastTick(ServerLevel level) {
        if (pendingSapling == null || --pendingSaplingTicks > 0) return;
        BlockPos p = pendingSapling;
        pendingSapling = null;
        if (gf.distanceToSqr(p.getX(), p.getY(), p.getZ()) > 32 * 32 || !level.getBlockState(p).isAir()) return;
        if (!level.getBlockState(p.below()).is(BlockTags.DIRT)) return;
        level.setBlock(p, pendingSaplingBlock.defaultBlockState(), 3);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        if (gf.getRandom().nextInt(4) == 0) gf.say(gf.pick("*plants a sapling* Take one, plant one~", "A new baby tree! Grow big and strong~"));
    }

    private static String capitalA(String noun) {
        String s = com.beckytidus.girlfriendmod.util.GirlfriendText.a(noun);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
