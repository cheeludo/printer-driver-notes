package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.item.Clothing;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Batch 3: danger warnings, night watch, spawn-proofing, the item finder, the daily report, storm warnings,
 * "you forgot your pickaxe!", horse care, spa day, sick days, matching outfits, treasure hunts, milestones,
 * Nether/End dates, her garden, the couple's playlist and sleepovers.
 */
public class Extras {
    private final LifeEvents life;
    private final GirlFriendEntity gf;

    public Extras(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    // ================================================================ save / load (keys start with "x.")

    private final Map<String, Integer> did = new LinkedHashMap<>();
    private final Set<String> milestones = new HashSet<>();
    private long reportDay = -1, treasureDay = -10, gardenDay = -1, sleepoverDay = -10, sickDay = -1, lastSickDay = -20, spaDay = -10;
    private int flowers;
    private boolean sick, seenNether, seenEnd;
    private BlockPos treasure;

    public void reset() {
        did.clear();
        milestones.clear();
        treasure = null;
        sick = false;
    }

    public String save() {
        StringBuilder sb = new StringBuilder();
        did.forEach((k, v) -> sb.append("x.did.").append(k).append('=').append(v).append('\n'));
        sb.append("x.ms=").append(String.join(",", milestones)).append('\n')
            .append("x.reportDay=").append(reportDay).append('\n')
            .append("x.treasureDay=").append(treasureDay).append('\n')
            .append("x.gardenDay=").append(gardenDay).append('\n')
            .append("x.sleepoverDay=").append(sleepoverDay).append('\n')
            .append("x.sickDay=").append(sickDay).append('\n')
            .append("x.lastSickDay=").append(lastSickDay).append('\n')
            .append("x.spaDay=").append(spaDay).append('\n')
            .append("x.flowers=").append(flowers).append('\n')
            .append("x.sick=").append(sick).append('\n')
            .append("x.nether=").append(seenNether).append('\n')
            .append("x.end=").append(seenEnd).append('\n');
        if (treasure != null) sb.append("x.treasure=").append(treasure.asLong()).append('\n');
        return sb.toString();
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("x.")) return false;
        if (k.startsWith("x.did.")) {
            did.put(k.substring(6), (int) num(v));
            return true;
        }
        switch (k) {
            case "x.ms" -> {
                for (String m : v.split(",")) if (!m.isEmpty()) milestones.add(m);
            }
            case "x.reportDay" -> reportDay = num(v);
            case "x.treasureDay" -> treasureDay = num(v);
            case "x.gardenDay" -> gardenDay = num(v);
            case "x.sleepoverDay" -> sleepoverDay = num(v);
            case "x.sickDay" -> sickDay = num(v);
            case "x.lastSickDay" -> lastSickDay = num(v);
            case "x.spaDay" -> spaDay = num(v);
            case "x.flowers" -> flowers = (int) num(v);
            case "x.sick" -> sick = Boolean.parseBoolean(v);
            case "x.nether" -> seenNether = Boolean.parseBoolean(v);
            case "x.end" -> seenEnd = Boolean.parseBoolean(v);
            case "x.treasure" -> treasure = BlockPos.of(num(v));
            default -> {
            }
        }
        return true;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private long timeOfDay() {
        return gf.level().getOverworldClockTime() % 24000L;
    }

    private static String path(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    private static String nice(String path) {
        String s = path.replace('_', ' ');
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static ItemStack named(Item item, int n, String name) {
        ItemStack s = new ItemStack(item, n);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    /** She did something useful (counted for tomorrow morning's report). */
    public void did(String what, int n) {
        if (n > 0) did.merge(what, n, Integer::sum);
    }

    public boolean isSick() {
        return sick;
    }

    // ================================================================ tick (every second, from LifeEvents)

    private int dangerCd, healthCd, lavaCd, forgotCd, horseCd, sneezeCd, dimLineCd = 2400;
    private long duskDay = -1;
    private boolean ownerWasHome, watching, wasThunder, wasRain, sleepoverGoodnight, sleepoverChecked;
    private Item lastDisc;
    private int matchColor = -1;
    private String lastMatchSig = "";

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        boolean sameWorld = owner.level() == gf.level();
        nightWatch(level, owner, sameWorld);
        if (sameWorld) danger(level, owner, dist);
        weatherTexts(level, owner, dist);
        dailyReport(owner, dist);
        sickness(level, owner, dist);
        if (gf.isInInteraction()) return;
        if (sameWorld) {
            forgot(owner, dist);
            if (gf.tickCount % 100 == 0) matching(owner, dist);
            if (gf.tickCount % 60 == 0) playlist(level, owner, dist);
            if (gf.tickCount % 200 == 0) {
                horses(level);
                milestones(owner, dist);
                spa(owner, dist);
            }
        }
        dims(owner, dist);
        if (gf.tickCount % 600 == 0) spawnProof(level);
        if (gf.tickCount % 200 == 0) {
            garden(level);
            treasureHunt(level, owner);
            sleepovers(level, owner, dist);
        }
    }

    // ================================================================ danger warnings

    private void danger(ServerLevel level, ServerPlayer owner, double dist) {
        if (dangerCd > 0) dangerCd -= 20;
        if (healthCd > 0) healthCd -= 20;
        if (lavaCd > 0) lavaCd -= 20;
        if (dist > 24 * 24 || owner.isCreative() || owner.isSpectator()) return;
        if (dangerCd <= 0) {
            var look = owner.getLookAngle();
            for (Monster m : level.getEntitiesOfClass(Monster.class, owner.getBoundingBox().inflate(5, 3, 5),
                m -> m.isAlive() && m.getType() == net.minecraft.world.entity.EntityTypes.CREEPER)) {
                double dx = m.getX() - owner.getX(), dz = m.getZ() - owner.getZ();
                boolean behind = dx * look.x + dz * look.z < 0;
                dangerCd = 200;
                gf.sayUrgent(behind ? gf.pick("BEHIND YOU!! CREEPER!!", "*grabs your arm* Creeper! Behind you, RUN!", "Babe— BEHIND YOU! Hissy green thing!!")
                    : gf.pick("Creeper!! Back up, back up!", "*pulls you back* Don't let it hug you, only I get to do that!"));
                gf.triggerEmote(Emotes.TREMBLE, 30);
                return;
            }
        }
        if (healthCd <= 0 && owner.getHealth() <= 6f && owner.isAlive()) {
            healthCd = 1200;
            ItemStack food = takeFood();
            if (!food.isEmpty()) {
                gf.giveToOwner(food);
                gf.sayUrgent(gf.pick("You're hurt!! Here, eat this. *presses food into your hands* Please be careful...",
                    "*rushes over* You're bleeding! Eat. Now. I'm not losing you."));
            } else {
                gf.sayUrgent(gf.pick("You're really hurt... please eat something and rest? I can't lose you.", "Your health is so low! Let's get somewhere safe, okay?"));
            }
            gf.triggerEmote(Emotes.HUG, 30);
        }
        if (lavaCd <= 0) {
            boolean nether = owner.level().dimension() == Level.NETHER;
            int r = nether ? 1 : 2;
            BlockPos c = owner.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -2, -r), c.offset(r, 0, r))) {
                if (level.getFluidState(p).is(FluidTags.LAVA)) {
                    lavaCd = nether ? 2400 : 1200;
                    gf.sayUrgent(gf.pick("CAREFUL! Lava!! *yanks you back*", "Watch your step— lava right there!", "Babe. Lava. Do NOT fall in, I mean it."));
                    break;
                }
            }
        }
        long t = timeOfDay(), d = today();
        if (t > 11500 && t < 12500 && duskDay != d) {
            HomeLife.Home h = life.home().mainHome();
            if (h != null && h.dim.equals(owner.level().dimension().toString())) {
                double far = Math.sqrt(owner.blockPosition().distSqr(BlockPos.of(h.sign)));
                if (far > 150 && !com.beckytidus.girlfriendmod.city.Here.cityWorld(gf.level())) {
                    duskDay = d;
                    gf.sayUrgent(gf.pick("The sun's going down and we're " + (int) far + " blocks from home... Bed or torches?",
                        "It's getting dark~ We're really far from home. Want to camp out together? *hopeful eyes*"));
                }
            }
        }
    }

    private ItemStack takeFood() {
        List<SimpleContainer> cs = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) cs.add(gf.getBackpack());
        ItemStack best = null;
        for (SimpleContainer c : cs) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (s.isEmpty() || !s.has(DataComponents.FOOD)) continue;
                if (s.is(Items.ROTTEN_FLESH) || s.is(Items.SPIDER_EYE) || s.is(Items.PUFFERFISH) || s.is(Items.POISONOUS_POTATO) || s.is(Items.CHICKEN)) continue;
                if (best == null || s.is(Items.GOLDEN_APPLE) || s.is(Items.GOLDEN_CARROT)) best = s;
            }
        }
        if (best == null) return ItemStack.EMPTY;
        ItemStack one = best.copyWithCount(Math.min(best.getCount(), best.is(Items.GOLDEN_APPLE) ? 1 : 3));
        best.shrink(one.getCount());
        return one;
    }

    // ================================================================ night watch

    private void nightWatch(ServerLevel level, ServerPlayer owner, boolean sameWorld) {
        if (!owner.isSleeping() || !sameWorld || gf.distanceToSqr(owner) > 32 * 32) {
            watching = false;
            if (!owner.isSleeping()) sleepoverGoodnight = false;
            return;
        }
        if (sleepoverTonight() && !sleepoverGoodnight) {
            sleepoverGoodnight = true;
            gf.say(gf.pick("*giggling from the other room* Night babe!! ...the couch is all yours~ 💤", "Goodnight from all of us~ 😘 Don't steal the blankets, couch boy!"));
        }
        if (gf.isInInteraction()) return; // she's asleep next to you
        if (!watching) {
            watching = true;
            gf.say(gf.pick("Sleep, my love. I'll keep watch tonight ♥", "*sits by the bed* Close your eyes~ Nothing gets past me."));
        }
        Monster near = null;
        for (Monster m : level.getEntitiesOfClass(Monster.class, owner.getBoundingBox().inflate(14, 5, 14), Monster::isAlive)) {
            if (near == null || m.distanceToSqr(owner) < near.distanceToSqr(owner)) near = m;
        }
        if (near == null) return;
        gf.setTarget(near);
        if (near.distanceToSqr(owner) < 7 * 7) {
            owner.stopSleepInBed(true, true);
            gf.sayUrgent(gf.pick("WAKE UP!! Something got in!!", "*shakes you* Babe! BABE! Monster! Up up up!"));
            gf.triggerEmote(Emotes.TREMBLE, 30);
        }
    }

    // ================================================================ spawn-proofing

    private long torchNagDay = -1;

    private void spawnProof(ServerLevel level) {
        if (!gf.isZoneWorking() || !gf.inZone(gf.blockPosition())) return;
        if (com.beckytidus.girlfriendmod.city.Here.cityWorld(level)) return; // no torches stuck on the city's buildings
        BlockPos c = gf.blockPosition();
        var r = gf.getRandom();
        for (int tries = 0; tries < 48; tries++) {
            BlockPos p = c.offset(r.nextInt(25) - 12, r.nextInt(7) - 3, r.nextInt(25) - 12);
            if (!gf.inZone(p) || !level.isLoaded(p)) continue;
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
            BlockPos below = p.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || level.getBlockState(below).is(BlockTags.LEAVES)) continue;
            if (level.getBrightness(LightLayer.BLOCK, p) > 0) continue;
            if (!life.helper().take(Items.TORCH, 1)) {
                if (torchNagDay != today()) {
                    torchNagDay = today();
                    gf.say(gf.pick("Some corners here are pitch dark... monsters could spawn! Give me torches and I'll fix it~", "I want to light up our place but I'm out of torches 🥺"));
                }
                return;
            }
            level.setBlock(p, Blocks.TORCH.defaultBlockState(), 3);
            level.playSound(null, p, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7f, 1.2f);
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            did("torches", 1);
            return;
        }
    }

    // ================================================================ item finder ("where's my iron?")

    private static final Pattern WHERE = Pattern.compile("where(?:'s|s| is| are|'re| r)? (?:my|the|our|all my|all the|all our) ([a-z][a-z _]*?)(?: at| go| gone| now)?\\s*[?.!]*$");

    /** Answers "where's my X?" by checking her pockets and the chests around her. Null if the text isn't that question. */
    public String findItem(String text) {
        Matcher m = WHERE.matcher(text.toLowerCase(Locale.ROOT).trim());
        if (!m.find() || !(gf.level() instanceof ServerLevel level)) return null;
        String want = m.group(1).trim().replace(' ', '_');
        if (want.isEmpty() || want.matches("(stuff|things|home|house|base|girlfriend|wife|phone|love)")) return null;
        List<String> keys = new ArrayList<>(List.of(want));
        if (want.endsWith("es")) keys.add(want.substring(0, want.length() - 2));
        if (want.endsWith("s")) keys.add(want.substring(0, want.length() - 1));
        String found = null;
        int pockets = 0;
        List<SimpleContainer> mine = new ArrayList<>(List.of(gf.getStorage()));
        if (gf.getBackpack() != null) mine.add(gf.getBackpack());
        for (SimpleContainer c : mine) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (!s.isEmpty() && matches(s, keys)) {
                    pockets += s.getCount();
                    if (found == null) found = s.getHoverName().getString();
                }
            }
        }
        BlockPos best = null;
        int bestN = 0, total = 0, boxes = 0;
        BlockPos c0 = gf.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c0.offset(-20, -6, -20), c0.offset(20, 6, 20))) {
            if (!level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (!(be instanceof Container box) || be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) continue;
            int n = 0;
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack s = box.getItem(i);
                if (!s.isEmpty() && matches(s, keys)) {
                    n += s.getCount();
                    if (found == null) found = s.getHoverName().getString();
                }
            }
            if (n > 0) {
                boxes++;
                total += n;
                if (n > bestN) {
                    bestN = n;
                    best = p.immutable();
                }
            }
        }
        String what = found == null ? want.replace('_', ' ') : found.toLowerCase(Locale.ROOT);
        if (best == null && pockets == 0) {
            return gf.pick("Hmm... I looked everywhere around me and I can't find any " + what + " 🥺 Maybe it's somewhere else?",
                "No " + what + " anywhere near me, babe~ Did you leave it out on an adventure?");
        }
        StringBuilder sb = new StringBuilder();
        if (best != null) {
            level.sendParticles(ParticleTypes.END_ROD, best.getX() + 0.5, best.getY() + 1.2, best.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
            sb.append("Found it! ").append(bestN).append(" ").append(what).append(" in the ")
                .append(path(level.getBlockState(best).getBlock().asItem()).replace('_', ' ')).append(" at ")
                .append(best.getX()).append(", ").append(best.getY()).append(", ").append(best.getZ());
            if (boxes > 1) sb.append(" (").append(total).append(" total across ").append(boxes).append(" chests)");
            sb.append(" ✨");
        }
        if (pockets > 0) sb.append(sb.isEmpty() ? "" : " And ").append(sb.isEmpty() ? "I" : "I").append("'ve got ").append(pockets).append(" in my pockets~ ♥");
        return sb.toString();
    }

    private static boolean matches(ItemStack s, List<String> keys) {
        String p = path(s.getItem());
        String name = s.getHoverName().getString().toLowerCase(Locale.ROOT).replace(' ', '_');
        for (String k : keys) if (k.length() >= 3 && (p.equals(k) || p.contains(k) || name.contains(k))) return true;
        return false;
    }

    // ================================================================ daily report & storm texts

    private static final String[][] REPORT = {
        {"harvested", "harvested %d crops"}, {"cooked", "cooked %d meals"}, {"sheared", "sheared %d sheep"}, {"sorted", "sorted %d stacks into our chests"},
        {"torches", "put up %d torches"}, {"flowers", "planted %d flowers in my garden"}, {"horses", "took care of the horses %d times"},
        {"monsters", "chased off %d monsters"}, {"milked", "milked the cows %d times"}, {"chopped", "chopped %d logs"}, {"built", "placed %d blocks building for us"}, {"fridge", "stocked the fridge with %d snacks"}};

    private void dailyReport(ServerPlayer owner, double dist) {
        long d = today(), t = timeOfDay();
        if (d == reportDay || t > 3000) return;
        reportDay = d;
        List<String> parts = new ArrayList<>();
        for (String[] r : REPORT) {
            int n = did.getOrDefault(r[0], 0);
            if (n > 1) parts.add(String.format(Locale.ROOT, r[1], n));
            else if (n == 1) parts.add(String.format(Locale.ROOT, r[1], n).replace("1 crops", "1 crop").replace("1 meals", "1 meal").replace("1 sheep", "1 sheep")
                .replace("1 stacks", "1 stack").replace("1 torches", "1 torch").replace("1 flowers", "1 flower").replace("1 times", "once").replace("1 monsters", "1 monster")
                .replace("1 logs", "1 log").replace("1 blocks", "1 block").replace("1 snacks", "1 snack"));
        }
        did.clear();
        if (parts.isEmpty()) return;
        String list = parts.size() == 1 ? parts.get(0) : String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
        String msg = "Morning report ☀️ Yesterday I " + list + ". " + gf.pick("Proud of me? 🥺♥", "Gimme a kiss for it~ 😘", "Your little housewife works hard~ ♥");
        if (dist < 24 * 24) gf.say(msg);
        else PhoneServer.textFromHer(owner, gf, msg);
    }

    private void weatherTexts(ServerLevel level, ServerPlayer owner, double dist) {
        boolean thunder = level.isThundering(), rain = level.isRaining();
        boolean far = dist > 40 * 40;
        if (thunder && !wasThunder) {
            if (far) PhoneServer.textFromHer(owner, gf, gf.pick("Storm's rolling in ⛈️ please get somewhere safe!! I'll be under a blanket waiting 🥺",
                "THUNDER. 😭 Are you inside?? Text me back so I know you're okay!"));
            else gf.say(gf.pick("Storm warning! ⛈️ Let's get inside... and maybe under a blanket?", "*looks at the sky* That's a thunderstorm coming. Charged creepers, lightning... let's go home~"));
        } else if (rain && !wasRain && far && gf.getRandom().nextInt(3) == 0) {
            PhoneServer.textFromHer(owner, gf, gf.pick("It started raining here 🌧️ do you have a roof over your head?", "Rain! 🌧️ Come home and be cozy with me~"));
        }
        wasThunder = thunder;
        wasRain = rain;
    }

    // ================================================================ "you forgot your pickaxe!"

    private void forgot(ServerPlayer owner, double dist) {
        if (forgotCd > 0) forgotCd -= 20;
        HomeLife.Home h = life.home().mainHome();
        if (h == null || !h.dim.equals(owner.level().dimension().toString())) {
            ownerWasHome = false;
            return;
        }
        boolean in = h.columns.contains(GirlFriendEntity.column(owner.getBlockX(), owner.getBlockZ()));
        if (ownerWasHome && !in && dist < 24 * 24 && forgotCd <= 0 && !owner.isCreative()) {
            boolean pick = false, food = false, weapon = false;
            var inv = owner.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty()) continue;
                String p = path(s.getItem());
                if (p.endsWith("_pickaxe")) pick = true;
                if (s.has(DataComponents.FOOD)) food = true;
                if (p.endsWith("_sword") || p.endsWith("_axe") || p.equals("bow") || p.equals("crossbow") || p.equals("trident") || p.equals("mace") || p.endsWith("_spear")) weapon = true;
            }
            List<String> missing = new ArrayList<>();
            if (!pick) missing.add("pickaxe");
            if (!food) missing.add("food");
            if (!weapon) missing.add("a weapon");
            if (!missing.isEmpty()) {
                forgotCd = 2400;
                gf.say("Wait!! You forgot " + (missing.size() == 1 ? (missing.get(0).equals("pickaxe") ? "your pickaxe" : missing.get(0))
                    : String.join(", ", missing.subList(0, missing.size() - 1)) + " and " + missing.get(missing.size() - 1)) + "! " + gf.pick("What would you do without me~", "Go grab it, silly!"));
                if (!food) {
                    ItemStack f = takeFood();
                    if (!f.isEmpty()) {
                        gf.giveToOwner(f);
                        gf.sayLater("*hands you a snack* Here. I packed you lunch~ ♥", 40);
                    }
                }
            }
        }
        ownerWasHome = in;
    }

    // ================================================================ horse care

    private void horses(ServerLevel level) {
        if (horseCd > 0) {
            horseCd -= 200;
            return;
        }
        for (Animal a : level.getEntitiesOfClass(Animal.class, gf.getBoundingBox().inflate(16, 4, 16), a -> a.isAlive() && !a.isVehicle() && a.getHealth() < a.getMaxHealth() - 1)) {
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath();
            if (!(type.equals("horse") || type.equals("donkey") || type.equals("mule") || type.equals("camel") || type.equals("llama"))) continue;
            if (gf.distanceToSqr(a) > 3 * 3) {
                if (!gf.isSitting()) gf.getNavigation().moveTo(a, 1.0);
                return;
            }
            float heal = 2;
            String treat = null;
            if (life.helper().take(Items.GOLDEN_CARROT, 1)) {
                heal = 8;
                treat = "a golden carrot";
            } else if (life.helper().take(Items.APPLE, 1)) {
                heal = 4;
                treat = "an apple";
            } else if (life.helper().take(Items.HAY_BLOCK, 1)) {
                heal = 10;
                treat = "some hay";
            } else if (life.helper().take(Items.CARROT, 1) || life.helper().take(Items.WHEAT, 1)) {
                heal = 3;
                treat = "a snack";
            }
            a.heal(heal);
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight() + 0.3, a.getZ(), 3, 0.3, 0.2, 0.3, 0);
            String n = a.hasCustomName() ? a.getCustomName().getString() : "sweetie";
            if (gf.getRandom().nextInt(2) == 0) gf.say(treat != null ? gf.pick("*feeds " + n + " " + treat + "* There you go, all better~", "Who's a good " + type + "? You are, " + n + "! *pats*")
                : gf.pick("*brushes " + n + "'s mane* Shh, you're okay~", "Poor " + n + ", you're hurt! *gentle pats* (bring apples and I'll heal them faster~)"));
            horseCd = 200;
            did("horses", 1);
            return;
        }
    }

    // ================================================================ spa day

    private void spa(ServerPlayer owner, double dist) {
        long d = today();
        if (d < spaDay + 4 || dist > 6 * 6 || gf.getMoodLevel() < 40 || sick || gf.isFollowingOwner() && gf.getRandom().nextInt(2) == 0) return;
        if (!gf.getRelationshipTier().atLeast(RelationshipTier.DATING) || gf.getRandom().nextInt(40) != 0 || life.isUpset()) return;
        spaDay = d;
        gf.ask(gf.pick("Spa day? 🧖‍♀️ Face masks and massages... pleeease?", "I bought face masks! Spa day with me? You need it, babe~"),
            () -> {
                gf.say(gf.pick("Yay! Sit, relax, I'll do everything~", "Close your eyes~ this is gonna feel SO good."));
                life.affection(owner, "spa_day");
            },
            () -> gf.say(gf.pick("Aww okay... the masks will keep! Tomorrow? 🥺", "Fine, but you're getting a face mask eventually. I've decided.")));
    }

    // ================================================================ sick day

    private static boolean soup(ItemStack s) {
        return s.is(Items.MUSHROOM_STEW) || s.is(Items.RABBIT_STEW) || s.is(Items.BEETROOT_SOUP) || s.is(Items.SUSPICIOUS_STEW);
    }

    private void sickness(ServerLevel level, ServerPlayer owner, double dist) {
        long d = today();
        if (!sick) {
            if (gf.tickCount % 200 != 0 || d <= lastSickDay + 12) return;
            boolean exposed = level.isRainingAt(gf.blockPosition()) || GameCalendar.season(d).equals("Winter") && gf.getRandom().nextBoolean();
            if (!exposed || gf.getRandom().nextInt(250) != 0) return;
            sick = true;
            sickDay = d;
            lastSickDay = d;
            gf.setMoodLevel(gf.getMoodLevel() - 10);
            life.diary("I caught a cold. *sniffle* I hope he makes me soup.");
            String line = gf.pick("*sniffles* I think I'm catching a cold... 🤧 Could you make me some soup?", "*achoo!* Ugh... I feel awful. Soup? Please? 🥺");
            if (dist < 24 * 24) gf.say(line);
            else PhoneServer.textFromHer(owner, gf, line);
            return;
        }
        if (d > sickDay + 2) {
            sick = false;
            gf.say(gf.pick("*stretches* I feel better! ...I could've used some soup though. Hmph.", "Cold's gone! I'm back, baby~"));
            return;
        }
        if (sneezeCd > 0) sneezeCd -= 20;
        if (sneezeCd <= 0 && dist < 16 * 16) {
            sneezeCd = 900 + gf.getRandom().nextInt(900);
            gf.setExpression(GirlFriendEntity.FACE_SLEEPY, 80);
            level.sendParticles(ParticleTypes.SNEEZE, gf.getX(), gf.getEyeY(), gf.getZ(), 6, 0.2, 0.1, 0.2, 0.02);
            gf.say(gf.pick("*achoo!*", "*sniffle* ...soup would really help, you know~", "*wraps herself in a blanket* I'm dying. Probably. Cuddle me just in case.",
                "*achoo!* ...don't kiss me, you'll get sick! ...okay one kiss.", "*coughs* I'm fine. I'm totally fine. *pathetic sniffle*"));
        }
    }

    /** Right-clicked with something this class cares about (soup while she's sick, a music disc). */
    public boolean onGiven(ServerPlayer player, ItemStack stack) {
        if (sick && soup(stack)) {
            sick = false;
            stack.consume(1, player);
            if (!player.getInventory().add(new ItemStack(Items.BOWL))) player.drop(new ItemStack(Items.BOWL), false, net.minecraft.util.Prediction.SERVER_ONLY);
            gf.addAffection(8);
            gf.addRelationship(3);
            gf.setMoodLevel(gf.getMoodLevel() + 25);
            gf.triggerEmote(Emotes.EAT, 40);
            gf.spawnHeartParticles();
            gf.say(gf.pick("*sips* ...you made me soup. 🥺 I feel better already. I love you so much.", "Soup!! *slurps* You're the best nurse ever~ I'm cured! Kiss? ...okay, maybe tomorrow."));
            gf.sayLater("*snuggles into you* Thank you for taking care of me ♥", 80);
            life.diary("I was sick and he made me soup. Best partner in the whole world.");
            return true;
        }
        if (stack.has(DataComponents.JUKEBOX_PLAYABLE)) {
            boolean fav = stack.is(favoriteDisc());
            ItemStack keep = stack.copyWithCount(1);
            if (!gf.keepItem(keep)) {
                gf.say("My pockets are full~ but I love that one!");
                return true;
            }
            stack.consume(1, player);
            gf.addAffection(fav ? 8 : 3);
            gf.triggerEmote(fav ? Emotes.CHEER : Emotes.DANCE, 40);
            gf.spawnHeartParticles();
            gf.say(fav ? gf.pick("OUR SONG!!! *squeals and hugs the disc* You remembered?! 😭♥", "*gasps* That's my FAVORITE! I'm putting it on our playlist forever!")
                : gf.pick("For our playlist?! ♥ ...my favorite's " + discName(favoriteDisc()) + " by the way~ hint hint", "Ooh, " + discName(stack.getItem()) + "! Adding it to our playlist~ ♪"));
            return true;
        }
        return false;
    }

    // ================================================================ matching outfits

    private void matching(ServerPlayer owner, double dist) {
        ItemStack chest = owner.getItemBySlot(EquipmentSlot.CHEST);
        var dyed = chest.get(DataComponents.DYED_COLOR);
        String temp = gf.activeTempOutfit();
        if (dyed == null || dist > 16 * 16) {
            if (!lastMatchSig.isEmpty() && temp.equals(lastMatchSig)) gf.wearTemporarily("", 0);
            lastMatchSig = "";
            matchColor = -1;
            return;
        }
        if (!temp.isEmpty() && !temp.equals(lastMatchSig)) return; // towel, wedding dress...
        int rgb = dyed.rgb() & 0xFFFFFF;
        String base = temp.isEmpty() ? gf.getClothesSignature() : temp;
        StringBuilder sb = new StringBuilder();
        boolean any = false;
        for (String part : base.split(";")) {
            if (part.isEmpty() || part.startsWith("backpack") || part.startsWith("jewelry_")) continue;
            Clothing.Piece p = Clothing.Piece.decode(part);
            if (p == null) continue;
            String slot = p.def() == null ? "" : p.def().slot;
            boolean recolor = slot.equals("top") || slot.equals("outfit");
            any |= recolor;
            if (!sb.isEmpty()) sb.append(';');
            sb.append((recolor ? new Clothing.Piece(p.template(), rgb, p.color2(), p.pattern()) : p).encode());
        }
        if (!any) return;
        String sig = sb.toString();
        gf.wearTemporarily(sig, 2400);
        if (rgb != matchColor) {
            gf.say(gf.pick("*gasps* We're MATCHING! ♥ Everyone's gonna know you're mine~", "*changes her top to match yours* Couple outfits!! Don't you dare change~",
                "Matchy matchy! 💕 *takes a mental picture*"));
            gf.spawnHeartParticles();
            if (gf.getOwner() instanceof ServerPlayer bo) life.sweet().check(bo, "matching");
        }
        matchColor = rgb;
        lastMatchSig = sig;
    }

    // ================================================================ treasure hunt

    private void treasureHunt(ServerLevel level, ServerPlayer owner) {
        if (treasure != null) {
            if (owner.level() != gf.level() || owner.blockPosition().distSqr(treasure) > 5 * 5 || !level.isLoaded(treasure)) return;
            boolean found = !(level.getBlockEntity(treasure) instanceof ChestBlockEntity c) || c.isEmpty();
            if (!found) return;
            treasure = null;
            gf.addRelationship(2);
            gf.addAffection(4);
            String line = gf.pick("YOU FOUND IT!! 🏴‍☠️ My clever treasure hunter~ ♥", "*squeals* You solved my riddle! Pirate kiss for the winner! 😘");
            if (gf.distanceToSqr(owner) < 32 * 32) gf.say(line);
            else PhoneServer.textFromHer(owner, gf, line);
            life.diary("He found the treasure I buried! I knew he would.");
            return;
        }
        long d = today();
        if (d < treasureDay + 6 || !gf.isZoneWorking() || gf.getRandom().nextInt(6) != 0) return;
        HomeLife.Home h = life.home().mainHome();
        if (h == null || life.home().activeHome() != h || !gf.getRelationshipTier().atLeast(RelationshipTier.DATING)) return;
        BlockPos drawer = SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(ItemRegistry.LOVE_LETTER_DRAWER));
        if (drawer == null || !(level.getBlockEntity(drawer) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity box)) return;
        var r = gf.getRandom();
        BlockPos spot = null;
        for (int tries = 0; tries < 30 && spot == null; tries++) {
            int x = gf.getBlockX() + r.nextInt(29) - 14, z = gf.getBlockZ() + r.nextInt(29) - 14;
            if (!gf.inZone(new BlockPos(x, 0, z))) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            BlockPos surface = new BlockPos(x, top, z), under = surface.below();
            if (!level.isLoaded(surface) || !level.getBlockState(surface).is(BlockTags.DIRT) || !level.getBlockState(under).is(BlockTags.DIRT) && !level.getBlockState(under).is(Blocks.STONE)) continue;
            spot = under;
        }
        if (spot == null) return;
        level.setBlock(spot, Blocks.CHEST.defaultBlockState(), 3);
        if (!(level.getBlockEntity(spot) instanceof ChestBlockEntity chest)) return;
        List<ItemStack> loot = new ArrayList<>();
        loot.add(named(Items.COOKIE, 8, "Treasure Cookies 🏴‍☠️"));
        loot.add(r.nextInt(4) == 0 ? named(Items.DIAMOND, 1 + r.nextInt(2), "Pirate Diamond 💎") : new ItemStack(Items.EMERALD, 2 + r.nextInt(4)));
        loot.add(r.nextInt(3) == 0 ? new ItemStack(Items.GOLDEN_APPLE) : new ItemStack(Items.GOLD_INGOT, 2 + r.nextInt(3)));
        loot.add(named(Items.PAPER, 1, "\"You found me! Now come find ME for your real prize~ 😘\""));
        for (int i = 0; i < loot.size(); i++) chest.setItem(i * 4 + r.nextInt(3), loot.get(i));
        chest.setChanged();
        treasure = spot;
        treasureDay = d;
        BlockPos sign = BlockPos.of(h.sign);
        int dx = spot.getX() - sign.getX(), dz = spot.getZ() - sign.getZ();
        String steps = (dx == 0 ? "" : Math.abs(dx) + " steps " + (dx > 0 ? "east" : "west")) + (dx != 0 && dz != 0 ? " and " : "")
            + (dz == 0 ? "" : Math.abs(dz) + " steps " + (dz > 0 ? "south" : "north"));
        String[] riddles = {"I'm under your feet but you can't see me,\nwhere grass grows green and wild and free.",
            "Not in a chest you've ever seen,\nbeneath the ground where the roots are green.",
            "Pirates bury gold, and so do I,\nunder the dirt, under the sky."};
        String page1 = "🏴‍☠️ TREASURE HUNT 🏴‍☠️\n\n" + riddles[r.nextInt(riddles.length)] + "\n\nBring a shovel, matey~";
        String page2 = "Clue:\nStand on our Love Sign" + (h.name.isEmpty() ? "" : " (" + h.name + ")") + ".\nWalk " + (steps.isEmpty() ? "nowhere at all" : steps)
            + ".\nDig down 2 blocks.\n\nX marks the spot ♥\n— " + gf.getDisplayNameForChat();
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
            net.minecraft.server.network.Filterable.passThrough("Treasure Map 🗺"), gf.getDisplayNameForChat(), 0,
            List.of(net.minecraft.server.network.Filterable.passThrough(Component.literal(page1)), net.minecraft.server.network.Filterable.passThrough(Component.literal(page2))), true));
        box.add(book);
        life.diary("I buried a treasure chest at home and left a riddle in our drawer. Hehe~");
        if (gf.distanceToSqr(owner) < 24 * 24 && owner.level() == gf.level()) gf.say(gf.pick("*dusts off her hands, suspiciously muddy* ...What? Nothing. Check the drawer~ 🏴‍☠️", "*whistles innocently* I may or may not have buried something. Drawer. Go."));
        else PhoneServer.textFromHer(owner, gf, "I buried a treasure for you 🏴‍☠️ the clue's in our drawer~");
    }

    // ================================================================ milestones

    private record Milestone(String id, String what, String count, int n) {
    }

    private static final Milestone[] MILESTONES = {
        new Milestone("days7", "One week together", "days", 7), new Milestone("days30", "One month together", "days", 30), new Milestone("days100", "100 days together", "days", 100),
        new Milestone("hug10", "10 hugs", "hug", 10), new Milestone("hug50", "50 hugs", "hug", 50), new Milestone("hug100", "100 hugs", "hug", 100),
        new Milestone("kiss10", "10 kisses", "kiss", 10), new Milestone("kiss50", "50 kisses", "kiss", 50), new Milestone("kiss100", "100 kisses", "kiss", 100),
        new Milestone("date5", "5 dates", "date", 5), new Milestone("date20", "20 dates", "date", 20),
        new Milestone("cuddle25", "25 cuddles", "cuddle", 25), new Milestone("todos10", "10 to-dos done", "todos", 10)};

    private ItemStack reward(String id) {
        return switch (id) {
            case "days7" -> named(Items.CAKE, 1, "One Week Cake 🎂");
            case "days30" -> named(Items.GOLDEN_APPLE, 2, "One Month Golden Apple ♥");
            case "days100" -> named(Items.DIAMOND, 3, "100 Days Diamonds 💎");
            case "hug10" -> named(Items.PAPER, 3, "Hug Coupon (redeem anytime)");
            case "hug50" -> named(ItemRegistry.PLUSHIE.asItem(), 1, "Hug-Me Plushie");
            case "hug100" -> named(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_wool")), 16, "Softest Blanket Wool");
            case "kiss10" -> named(Items.COOKIE, 10, "Kiss Cookies 💋");
            case "kiss50" -> named(Items.HONEY_BOTTLE, 3, "Honey Lip Balm 💋");
            case "kiss100" -> named(Items.ENCHANTED_GOLDEN_APPLE, 1, "100 Kisses Apple 💋");
            case "date5" -> named(Items.PAPER, 1, "Date Night Ticket 🎟");
            case "date20" -> named(Items.CAKE, 2, "Date Night Picnic Cakes");
            case "cuddle25" -> named(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("red_bed")), 1, "Our Cuddle Bed");
            default -> named(Items.PUMPKIN_PIE, 4, "Thank-You Pies 🥧");
        };
    }

    private int progress(String count) {
        if (count.equals("days")) {
            long met = life.metDay();
            return met < 0 ? 0 : (int) (today() - met);
        }
        return life.home().counted(count);
    }

    private void milestones(ServerPlayer owner, double dist) {
        if (dist > 12 * 12) return;
        for (Milestone m : MILESTONES) {
            if (milestones.contains(m.id) || progress(m.count) < m.n) continue;
            milestones.add(m.id);
            ItemStack gift = reward(m.id);
            owner.sendSystemMessage(GirlfriendText.info("💕 Milestone: " + m.what + "! (" + gift.getHoverName().getString() + ")"));
            gf.giveToOwner(gift);
            gf.say(gf.pick("We hit " + m.what.toLowerCase(Locale.ROOT) + "!! 🎉 Here, I got you something~", "*squeals* " + m.what + "! I've been counting~ This is for you ♥"));
            gf.triggerEmote(Emotes.CHEER, 40);
            gf.spawnHeartParticles();
            life.diary("Milestone: " + m.what + "! ♥");
            return;
        }
    }

    public String milestonePage() {
        StringBuilder sb = new StringBuilder("🏆 Milestones\n\n");
        for (Milestone m : MILESTONES) {
            boolean got = milestones.contains(m.id);
            sb.append(got ? "♥ " : "♡ ").append(m.what);
            if (!got) sb.append(" (").append(Math.min(progress(m.count), m.n)).append('/').append(m.n).append(')');
            sb.append('\n');
        }
        return sb.toString();
    }

    // ================================================================ Nether & End dates

    private void dims(ServerPlayer owner, double dist) {
        var dim = gf.level().dimension();
        boolean nether = dim == Level.NETHER, end = dim == Level.END;
        if (!nether && !end || dist > 16 * 16 || owner.level() != gf.level()) return;
        if (nether && !seenNether) {
            seenNether = true;
            gf.say("*grips your hand REALLY tight* It's so hot... and everything here wants to kill us. ...I'm not scared. Okay, a little. Don't let go?");
            gf.triggerEmote(Emotes.TREMBLE, 40);
            life.diary("We went to the Nether together. I was brave! (Mostly.)");
            dimLineCd = 2400;
            return;
        }
        if (end && !seenEnd) {
            seenEnd = true;
            gf.say("*whispers* It's so quiet... and so many Endermen. Don't look at them, okay? Look at me instead~ ...I'm right behind you. Literally.");
            gf.triggerEmote(Emotes.TREMBLE, 40);
            life.diary("We went to the End together. The stars were gone, but he was with me.");
            dimLineCd = 2400;
            return;
        }
        if ((dimLineCd -= 20) > 0) return;
        dimLineCd = 3000 + gf.getRandom().nextInt(3000);
        gf.say(nether ? gf.pick("Is it just me or is it REALLY hot in here? ...don't answer that~", "*flinches at a ghast* I'm fine! I'm fine. Hold my hand anyway.",
                "A date in the Nether... only YOU would bring me here. And I'd still say yes.", "If a piglin steals my gold I'm going to fight it. I'm serious.")
            : gf.pick("*avoids an Enderman's eyes* Nope. Nope nope nope.", "It's kinda pretty here... in a creepy, purple, end-of-the-world way.",
                "When we beat the dragon, I'm framing a picture of it. Our first boss fight~", "*clings to your arm* The void is RIGHT there. Walk on my side."));
    }

    // ================================================================ her garden

    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY,
        Blocks.LILY_OF_THE_VALLEY, Blocks.PINK_TULIP, Blocks.WHITE_TULIP, Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.BLUE_ORCHID};

    private void garden(ServerLevel level) {
        long d = today();
        if (d == gardenDay || flowers >= 80 || !gf.isZoneWorking() || level.isRaining()) return;
        HomeLife.Home h = life.home().mainHome();
        if (h == null || life.home().activeHome() != h) return;
        long t = timeOfDay();
        if (t < 1000 || t > 11000 || gf.getRandom().nextInt(8) != 0) return;
        var r = gf.getRandom();
        for (int tries = 0; tries < 20; tries++) {
            int x = gf.getBlockX() + r.nextInt(21) - 10, z = gf.getBlockZ() + r.nextInt(21) - 10;
            if (!gf.inZone(new BlockPos(x, 0, z))) continue;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.isLoaded(p) || !level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) continue;
            boolean crowded = false;
            for (Direction dir : Direction.Plane.HORIZONTAL) if (!level.getBlockState(p.relative(dir)).isAir() || level.getBlockState(p.below().relative(dir)).is(Blocks.FARMLAND)) crowded = true;
            if (crowded) continue;
            level.setBlock(p, FLOWERS[r.nextInt(FLOWERS.length)].defaultBlockState(), 3);
            level.playSound(null, p, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0);
            gardenDay = d;
            flowers++;
            did("flowers", 1);
            if (r.nextInt(3) == 0) gf.say(gf.pick("*pats the soil* Grow big and pretty, little one~", "My garden's getting so cute! 🌷", "*plants a flower* One more for us~"));
            if (flowers == 10 || flowers == 40) life.diary("My garden has " + flowers + " flowers now! 🌸");
            return;
        }
    }

    // ================================================================ couple's playlist

    private static final Item[] DISCS = {Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS, Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL,
        Items.MUSIC_DISC_MELLOHI, Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD, Items.MUSIC_DISC_WAIT, Items.MUSIC_DISC_PIGSTEP, Items.MUSIC_DISC_OTHERSIDE,
        Items.MUSIC_DISC_RELIC, Items.MUSIC_DISC_CREATOR, Items.MUSIC_DISC_PRECIPICE};

    public Item favoriteDisc() {
        return DISCS[Math.floorMod(gf.getUUID().hashCode(), DISCS.length)];
    }

    private static String discName(Item disc) {
        String p = path(disc);
        return "\"" + nice(p.startsWith("music_disc_") ? p.substring(11) : p) + "\"";
    }

    private void playlist(ServerLevel level, ServerPlayer owner, double dist) {
        BlockPos j = SceneActions.find(level, gf.blockPosition(), 10, st -> st.getBlock() instanceof net.minecraft.world.level.block.JukeboxBlock
            && st.getValue(net.minecraft.world.level.block.JukeboxBlock.HAS_RECORD));
        Item now = j != null && level.getBlockEntity(j) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity jb ? jb.getTheItem().getItem() : null;
        if (now == lastDisc) return;
        lastDisc = now;
        if (now == null || now == Items.AIR) return;
        if (now == favoriteDisc()) {
            gf.say(gf.pick("OUR SONG!!! ♪ *squeals and grabs your hands*", "*gasps* " + discName(now) + "!! This is my favorite!! Dance with me RIGHT NOW!", "♪ Ohhh this one makes me think of you~ ♪ *twirls*"));
            gf.setMoodLevel(gf.getMoodLevel() + 10);
            gf.triggerEmote(Emotes.CHEER, 40);
            level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 5, 0.4, 0.3, 0.4, 0);
            if (dist < 5 * 5 && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) gf.sayLater("*holds out her hands* ...slow dance? ♥", 60);
        } else if (gf.getRandom().nextInt(2) == 0) {
            gf.say(gf.pick("Ooh, " + discName(now) + "~ good pick!", "♪ " + discName(now) + "! I like this one~", "Not bad! ...but you know which one's MY favorite~"));
        }
    }

    // ================================================================ sleepovers (girls' night; you get the couch)

    private boolean sleepoverTonight() {
        return sleepoverDay == today() && timeOfDay() >= 13000 || sleepoverDay == today() - 1 && timeOfDay() < 1000;
    }

    private void sleepovers(ServerLevel level, ServerPlayer owner, double dist) {
        long t = timeOfDay(), d = today();
        if (t < 12800 || t > 13800) {
            sleepoverChecked = false;
            return;
        }
        if (sleepoverChecked || d < sleepoverDay + 7 || life.home().homeLevel() < 2 || dist > 40 * 40 || gf.isFollowingOwner() || owner.level() != gf.level()) return;
        sleepoverChecked = true;
        if (gf.getRandom().nextInt(3) != 0) return;
        sleepoverDay = d;
        long until = level.getGameTime() + (24000 - t) + 1000;
        int base = gf.getRandom().nextInt(100);
        int[] pj = {0xF4A6C8, 0xB8E2FF, 0xD8C2F5, 0xFFE89A, 0xA8EBC8};
        for (int i = 0; i < 2; i++) {
            var f = new com.beckytidus.girlfriendmod.entity.FriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FRIEND, level);
            f.setPos(gf.getX() + gf.getRandom().nextInt(5) - 2, gf.getY(), gf.getZ() + gf.getRandom().nextInt(5) - 2);
            f.visit(gf, base + i, until);
            f.pajamas(pj[gf.getRandom().nextInt(pj.length)]);
            level.addFreshEntity(f);
            level.sendParticles(ParticleTypes.HEART, f.getX(), f.getY() + 2, f.getZ(), 4, 0.3, 0.3, 0.3, 0);
        }
        gf.say(gf.pick("Girls' night!! 💅 My friends are sleeping over~ ...you get the couch tonight, babe. 😘",
            "SLEEPOVER! 🍿 Face masks, gossip, pillow forts... sorry babe, you're on couch duty tonight~"));
        life.diary("Girls' night sleepover! We talked about him ALL night. (Shh.)");
    }
}
