package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.ModSettings;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import com.beckytidus.girlfriendmod.util.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Batch 4, the romantic side: anniversary trips, date-night dress-up at the mirror, breakfast in bed, the photo wall,
 * love languages, moving in together, campfire / beach / sunset / rain-dance invitations, bad days, goodbye notes,
 * "reasons I love you", and seasons (snow and cocoa in winter, heat and lemonade in summer).
 */
public class Romance {
    private final LifeEvents life;
    private final GirlFriendEntity gf;

    public Romance(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    // ================================================================ save / load (keys start with "r.")

    private final Map<String, Integer> love = new LinkedHashMap<>();
    private final List<Integer> photos = new ArrayList<>(); // map ids waiting to be hung
    private final List<Integer> reasons = new ArrayList<>(); // indexes into REASONS, in the order she wrote them
    private long annivTripDay = -1, dressDay = -10, moveInDay = -10, campDay = -10, beachDay = -10, sunsetDay = -1, rainDanceDay = -10,
        badDay = -1, noteDay = -1, reasonDay = -1, breakfastDay = -1, cocoaDay = -1;
    private int movedIn;
    private boolean badNoticed, loveAnnounced;
    private String topLove = "";
    private BlockPos annivTarget;
    private String annivName = "";

    public void reset() {
        love.clear();
        photos.clear();
        reasons.clear();
        annivTarget = null;
    }

    public String save() {
        StringBuilder sb = new StringBuilder();
        love.forEach((k, v) -> sb.append("r.love.").append(k).append('=').append(v).append('\n'));
        sb.append("r.photos=").append(join(photos)).append('\n').append("r.reasons=").append(join(reasons)).append('\n')
            .append("r.days=").append(annivTripDay).append(',').append(dressDay).append(',').append(moveInDay).append(',').append(campDay).append(',')
            .append(beachDay).append(',').append(sunsetDay).append(',').append(rainDanceDay).append(',').append(badDay).append(',').append(noteDay).append(',')
            .append(reasonDay).append(',').append(breakfastDay).append(',').append(cocoaDay).append('\n')
            .append("r.movedIn=").append(movedIn).append('\n').append("r.badNoticed=").append(badNoticed).append('\n')
            .append("r.loveAnnounced=").append(loveAnnounced).append('\n').append("r.topLove=").append(topLove).append('\n');
        if (annivTarget != null) sb.append("r.anniv=").append(annivTarget.asLong()).append('|').append(annivName.replace('\n', ' ')).append('\n');
        return sb.toString();
    }

    private static String join(List<Integer> l) {
        StringBuilder sb = new StringBuilder();
        for (int i : l) sb.append(sb.isEmpty() ? "" : ",").append(i);
        return sb.toString();
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("r.")) return false;
        if (k.startsWith("r.love.")) {
            love.put(k.substring(7), (int) num(v));
            return true;
        }
        switch (k) {
            case "r.photos" -> {
                for (String p : v.split(",")) if (!p.isEmpty()) photos.add((int) num(p));
            }
            case "r.reasons" -> {
                for (String p : v.split(",")) if (!p.isEmpty()) reasons.add((int) num(p));
            }
            case "r.days" -> {
                String[] p = v.split(",");
                long[] d = new long[12];
                for (int i = 0; i < d.length; i++) d[i] = i < p.length ? num(p[i]) : -10;
                annivTripDay = d[0];
                dressDay = d[1];
                moveInDay = d[2];
                campDay = d[3];
                beachDay = d[4];
                sunsetDay = d[5];
                rainDanceDay = d[6];
                badDay = d[7];
                noteDay = d[8];
                reasonDay = d[9];
                breakfastDay = d[10];
                cocoaDay = d[11];
            }
            case "r.movedIn" -> movedIn = (int) num(v);
            case "r.badNoticed" -> badNoticed = Boolean.parseBoolean(v);
            case "r.loveAnnounced" -> loveAnnounced = Boolean.parseBoolean(v);
            case "r.topLove" -> topLove = v;
            case "r.anniv" -> {
                int bar = v.indexOf('|');
                if (bar > 0) {
                    annivTarget = BlockPos.of(num(v.substring(0, bar)));
                    annivName = v.substring(bar + 1);
                }
            }
            default -> {
            }
        }
        return true;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return -10;
        }
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private long timeOfDay() {
        return gf.level().getOverworldClockTime() % 24000L;
    }

    private static ItemStack named(Item item, int n, String name) {
        ItemStack s = new ItemStack(item, n);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
    }

    private boolean dating() {
        return gf.getRelationshipTier().atLeast(RelationshipTier.DATING);
    }

    private boolean free() {
        return !gf.isInInteraction() && !life.isUpset() && !gf.isSulking() && !life.extras().isSick();
    }

    // ================================================================ tick (every second)

    private boolean ownerWasSleeping, ownerWasHome;

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        boolean same = owner.level() == gf.level();
        breakfast(owner, dist, same);
        badDayTick(owner, dist);
        if (gf.tickCount % 200 == 0) reasonsTick();
        if (!same) return;
        goodbye(owner, dist);
        seasons(level, owner, dist);
        if (gf.tickCount % 40 == 0) annivTrip(owner, dist);
        if (gf.tickCount % 100 == 0) {
            invitations(level, owner, dist);
            dressUp(level, owner, dist);
        }
        if (gf.tickCount % 600 == 0) {
            photoWall(level);
            moveIn(level);
        }
        if (gf.tickCount % 1200 == 0 && dist < 8 * 8) love("time");
    }

    // ================================================================ anniversary trips

    private void annivTrip(ServerPlayer owner, double dist) {
        long d = today();
        if (annivTarget != null) {
            if (annivTripDay != d) {
                annivTarget = null; // the day's over
                return;
            }
            if (owner.blockPosition().distSqr(annivTarget) < 14 * 14 && dist < 16 * 16 && free()) {
                annivTarget = null;
                gf.say(gf.pick("We made it!! *spins* Happy anniversary, " + gf.petName() + "~ I wanted to come back here with you ♥",
                    "Remember this place? I do. Every second of it. Happy anniversary ♥"));
                gf.giveToOwner(named(Items.POPPY, 6, "Anniversary Bouquet 💐"));
                gf.addRelationship(3);
                life.diary("Our anniversary trip to " + annivName + ". I'll never forget it.");
                life.affection(owner, "date_picnic");
            }
            return;
        }
        long met = life.metDay();
        if (met < 0 || d == met || (d - met) % GameCalendar.DAYS_PER_MONTH != 0 || annivTripDay == d || dist > 10 * 10 || !free() || !dating()) return;
        List<String> places = life.helper().places();
        if (places.isEmpty()) return;
        annivTripDay = d;
        int i = gf.getRandom().nextInt(places.size());
        String[] p = places.get(i).split("\\|");
        if (p.length < 5 || !p[4].equals(gf.level().dimension().toString())) return;
        BlockPos target;
        try {
            target = new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
        } catch (NumberFormatException e) {
            return;
        }
        String name = p[0];
        gf.ask("Anniversary surprise~ 💕 I want to go back to the " + name + " with you. Take me there?", () -> {
            annivTarget = target;
            annivName = name;
            gf.giveToOwner(life.helper().placeCompass(i));
            if (!gf.isFollowingOwner()) gf.toggle();
            gf.say(gf.pick("Yay!! Here, the compass points the way~ Lead on, my love!", "*grabs your hand* Let's go! Follow the compass~"));
        }, () -> gf.say(gf.pick("Aww, okay~ Next month then! ♥", "Staying in is romantic too~")));
    }

    // ================================================================ date-night dress-up at the mirror

    private static final String[] FANCY = {"sundress:%s:FFFFFF:solid;hair_bow:%s:FFFFFF:solid", "crop_top:%s:FFFFFF:solid;skirt:%s:FFFFFF:solid;hair_bow:%s:FFFFFF:solid",
        "sundress:%s:FFFFFF:hearts", "sundress:%s:FFFFFF:dots;headband:%s:FFFFFF:solid"};
    private static final int[] FANCY_COLORS = {0xD93A3A, 0x1E1E22, 0xF4A6C8, 0xA81E3C, 0x2A3566, 0xD8C2F5, 0xFFFFFF, 0xF0569B};

    private void dressUp(ServerLevel level, ServerPlayer owner, double dist) {
        long d = today(), t = timeOfDay();
        int dow = GameCalendar.dayOfWeek(d);
        if ((dow != 4 && dow != 5) || t < 11000 || t > 12500 || d < dressDay + 5 || dist > 12 * 12 || !free() || !dating()) return;
        BlockPos mirror = SceneActions.find(level, gf.blockPosition(), 12, st -> st.is(ItemRegistry.MIRROR) || st.is(ItemRegistry.VANITY));
        if (mirror == null) return;
        dressDay = d;
        gf.getNavigation().moveTo(mirror.getX() + 0.5, mirror.getY(), mirror.getZ() + 0.5, 1.0);
        gf.say(gf.pick("*runs to the mirror* It's date night! Don't look yet!!", "Date night~ give me one second to get ready! *rummages through her closet*"));
        tryOutfit(owner, 0);
    }

    private void tryOutfit(ServerPlayer owner, int attempt) {
        var r = gf.getRandom();
        String c = String.format(Locale.ROOT, "%06X", FANCY_COLORS[r.nextInt(FANCY_COLORS.length)]);
        String sig = FANCY[r.nextInt(FANCY.length)].replace("%s", c);
        gf.wearTemporarily(sig, 12000);
        gf.triggerEmote(Emotes.SPIN, 30);
        String q = attempt == 0 ? gf.pick("*steps out and twirls* ...Well? How do I look? 💄", "Okay! *spins* Date-night ready... do you like it?")
            : attempt == 1 ? gf.pick("What about THIS one? *twirls*", "Okay okay, this one?") : "Last try!! ...this one?";
        gf.ask(q, () -> {
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
            gf.say(gf.pick("*blushes* Then take me out, handsome~ ♥", "Hehe, I knew you'd like it. I wore it for you~"));
            gf.spawnHeartParticles();
            gf.addAffection(3);
            life.diary("Date night! He loved my outfit~");
        }, () -> {
            if (attempt >= 2) {
                gf.say(gf.pick("Hmph! This one, then. Final answer. You're lucky you're cute.", "*pouts* I'm wearing this one and you'll LOVE it."));
                return;
            }
            gf.say(gf.pick("Rude! ...okay, one sec~ *runs back to the mirror*", "*gasps* Fine! I'll change~"));
            tryOutfitLater(owner, attempt + 1);
        });
    }

    private int retryTicks = -1, retryAttempt;
    private ServerPlayer retryOwner;

    private void tryOutfitLater(ServerPlayer owner, int attempt) {
        retryTicks = 4;
        retryAttempt = attempt;
        retryOwner = owner;
    }

    /** Called every second from tick() through badDayTick ordering below. */
    private void retryTick() {
        if (retryTicks < 0) return;
        if (--retryTicks == 0 && retryOwner != null && retryOwner.isAlive()) tryOutfit(retryOwner, retryAttempt);
    }

    // ================================================================ breakfast in bed

    private void breakfast(ServerPlayer owner, double dist, boolean same) {
        retryTick();
        boolean sleeping = owner.isSleeping();
        if (ownerWasSleeping && !sleeping && same && timeOfDay() < 2000 && dist < 24 * 24 && today() != breakfastDay && free() && dating()
            && gf.getRandom().nextInt(3) == 0) {
            breakfastDay = today();
            gf.getNavigation().moveTo(owner, 1.2);
            gf.say(gf.pick("Don't get up! *walks in with a tray* Breakfast in bed~ ♥", "Good morning, sleepyhead~ I made you breakfast! *sets down a tray*"));
            gf.giveToOwner(named(Items.BREAD, 2, "Fluffy Pancakes 🥞"));
            gf.giveToOwner(named(Items.COOKED_PORKCHOP, 1, "Bacon & Eggs 🍳"));
            gf.giveToOwner(named(Items.HONEY_BOTTLE, 1, "Fresh Orange Juice 🍊"));
            owner.getFoodData().eat(4, 0.6f);
            gf.sayLater("*sits on the edge of the bed and watches you eat* ...what? I like watching you happy.", 80);
            life.diary("I made him breakfast in bed. He smiled so big~");
        }
        ownerWasSleeping = sleeping;
    }

    // ================================================================ the photo wall

    /** A photo was taken near her: she makes a copy for the wall at home. */
    public void queuePhoto(int mapId) {
        photos.add(mapId);
        while (photos.size() > 20) photos.remove(0);
    }

    private void photoWall(ServerLevel level) {
        if (photos.isEmpty() || !gf.isZoneWorking() || !atMainHome()) return;
        BlockPos c = gf.blockPosition();
        var r = gf.getRandom();
        for (int tries = 0; tries < 60; tries++) {
            BlockPos p = c.offset(r.nextInt(21) - 10, r.nextInt(3), r.nextInt(21) - 10);
            if (!gf.inZone(p) || !level.isLoaded(p) || !level.getBlockState(p).isAir() || level.canSeeSky(p)) continue;
            BlockState floor = level.getBlockState(p.below());
            BlockState floor2 = level.getBlockState(p.below(2));
            if (floor.isAir() && floor2.isAir()) continue; // not floating too high
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos wall = p.relative(dir.getOpposite());
                if (!level.getBlockState(wall).isFaceSturdy(level, wall, dir)) continue;
                if (!level.getEntitiesOfClass(ItemFrame.class, new AABB(p)).isEmpty()) continue;
                ItemFrame frame = new ItemFrame(level, p, dir);
                if (!frame.survives()) continue;
                ItemStack photo = new ItemStack(Items.FILLED_MAP);
                photo.set(DataComponents.MAP_ID, new net.minecraft.world.level.saveddata.maps.MapId(photos.remove(0)));
                photo.set(DataComponents.CUSTOM_NAME, Component.literal("Our Photo ♥"));
                frame.setItem(photo);
                level.addFreshEntity(frame);
                level.playSound(null, p, SoundEvents.ITEM_FRAME_PLACE, SoundSource.BLOCKS, 1f, 1f);
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                gf.say(gf.pick("*hangs up a photo of you two* Perfect~ Our wall is getting so full ♥", "Another memory on the wall! *steps back and admires it*"));
                return;
            }
        }
    }

    private boolean atMainHome() {
        HomeLife.Home h = life.home().mainHome();
        return h != null && life.home().activeHome() == h && gf.inZone(gf.blockPosition());
    }

    // ================================================================ love languages

    private static final Map<String, String> LOVE_NAMES = Map.of("touch", "physical touch", "gifts", "gifts", "time", "quality time", "words", "words of affirmation");

    /** You showed love in one of the four ways: "touch", "gifts", "time", "words". */
    public void love(String type) {
        int n = love.merge(type, 1, Integer::sum);
        int total = 0;
        String top = topLove;
        int best = top.isEmpty() ? 0 : love.getOrDefault(top, 0);
        for (var e : love.entrySet()) {
            total += e.getValue();
            if (e.getValue() > best) {
                best = e.getValue();
                top = e.getKey();
            }
        }
        if (!top.equals(topLove)) {
            topLove = top;
            if (total >= 40) loveAnnounced = false;
        }
        if (!loveAnnounced && total >= 40 && !gf.isInInteraction()) {
            loveAnnounced = true;
            gf.say("I figured something out about you... your love language is " + LOVE_NAMES.getOrDefault(topLove, topLove) + "! 🥺 "
                + switch (topLove) {
                case "touch" -> "You can't keep your hands off me~ and I LOVE it.";
                case "gifts" -> "You always bring me little things. I keep every single one.";
                case "time" -> "You just... stay with me. That means everything.";
                default -> "You always tell me sweet things. I replay them in my head.";
            });
            life.diary("His love language is " + LOVE_NAMES.getOrDefault(topLove, topLove) + ". I'm going to love him back the same way.");
            return;
        }
        if (type.equals(topLove) && n % 3 == 0 && !gf.isInInteraction()) {
            gf.setMoodLevel(gf.getMoodLevel() + 5);
            gf.say(switch (type) {
                case "touch" -> gf.pick("*melts* You always know when I need to be held.", "Mmm~ more of that, please.");
                case "gifts" -> gf.pick("Another treasure for my collection~ You spoil me ♥", "You think of me even when I'm not there... 🥺");
                case "time" -> gf.pick("*leans on you* This. Just this. I love our time together.", "Being near you is my favorite thing.");
                default -> gf.pick("Say it again~ I'll never get tired of hearing it.", "*blushes* You and your sweet words...");
            });
        }
        if (type.equals("touch") || type.equals("gifts") || type.equals("words")) noticeBadDay(null);
    }

    public int loveTotal() {
        int t = 0;
        for (int v : love.values()) t += v;
        return t;
    }

    public String loveLanguage() {
        return topLove;
    }

    // ================================================================ moving in together

    private void moveIn(ServerLevel level) {
        long d = today(), met = life.metDay();
        if (movedIn >= 12 || d < moveInDay + 3 || met < 0 || d - met < 3 || !atMainHome() || !gf.isZoneWorking() || !dating()) return;
        BlockPos c = gf.blockPosition();
        var r = gf.getRandom();
        Block[] stuff = {ItemRegistry.PLUSHIE, Blocks.POTTED_PINK_TULIP, Blocks.POTTED_ALLIUM, Blocks.POTTED_LILY_OF_THE_VALLEY, block("pink_candle"),
            block("pink_carpet"), Blocks.LANTERN, Blocks.POTTED_CORNFLOWER, block("white_carpet"), Blocks.POTTED_AZURE_BLUET};
        for (int tries = 0; tries < 60; tries++) {
            BlockPos p = c.offset(r.nextInt(17) - 8, r.nextInt(5) - 2, r.nextInt(17) - 8);
            if (!gf.inZone(p) || !level.isLoaded(p) || !level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir() || level.canSeeSky(p)) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            int walls = 0, open = 0;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockState n = level.getBlockState(p.relative(dir));
                if (n.isAir()) open++;
                else if (n.isFaceSturdy(level, p.relative(dir), dir.getOpposite())) walls++;
                if (n.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) walls = -9;
            }
            if (walls < 1 || open < 2) continue; // against a wall, not blocking a hallway or doorway
            Block b = stuff[Math.floorMod(movedIn + r.nextInt(3), stuff.length)];
            BlockState st = b.defaultBlockState();
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING))
                st = st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.Plane.HORIZONTAL.getRandomDirection(r));
            level.setBlock(p, st, 3);
            level.playSound(null, p, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            moveInDay = d;
            movedIn++;
            gf.say(movedIn == 1 ? "*carries in a box* I'm moving some of my things in... is that okay? It's OUR home now~ ♥"
                : gf.pick("*places some of her things* There. Now it feels like us.", "A little more of me in our home~", "*adjusts it just right* Perfect."));
            if (movedIn == 1) life.diary("I started moving my stuff into our home. It's really ours now.");
            if (movedIn == 12) life.diary("All my things are finally moved in. Home sweet home ♥");
            return;
        }
    }

    // ================================================================ invitations: campfire, beach, sunset, dancing in the rain

    private void invitations(ServerLevel level, ServerPlayer owner, double dist) {
        if (dist > 7 * 7 || !free() || gf.getMoodLevel() < 35 || !gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) return;
        long d = today(), t = timeOfDay();
        boolean outside = level.canSeeSky(owner.blockPosition()) && level.dimension() == Level.OVERWORLD;
        if (!outside) return;
        var r = gf.getRandom();
        // campfire night
        if (t > 13000 && t < 22000 && d >= campDay + 2 && r.nextInt(4) == 0) {
            BlockPos fire = SceneActions.find(level, owner.blockPosition(), 6, st -> st.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                && st.getValue(net.minecraft.world.level.block.CampfireBlock.LIT));
            if (fire != null) {
                campDay = d;
                gf.ask(gf.pick("Campfire night? 🏕️ S'mores and stars~", "Sit by the fire with me? I'll make you a s'more~"),
                    () -> life.affection(owner, "camping"), () -> gf.say("Aww... the stars will be lonely. I'll be lonely too. *pout*"));
                return;
            }
        }
        // beach day
        if (t > 1000 && t < 10000 && !level.isRaining() && d >= beachDay + 3 && r.nextInt(5) == 0
            && level.getBiome(owner.blockPosition()).is(net.minecraft.tags.BiomeTags.IS_BEACH)) {
            beachDay = d;
            gf.ask(gf.pick("BEACH DAY!! ☀️ Sunbathe with me? I brought my swimsuit~", "The beach! Sandcastles! Pleeease? 🏖️"),
                () -> life.affection(owner, "beach_day"), () -> gf.say("Okay, but I'm putting my toes in the water at LEAST."));
            return;
        }
        // sunset
        if (t > 11600 && t < 12300 && d != sunsetDay && gf.hasSunsetSpot() && !level.isRaining() && r.nextInt(3) == 0) {
            sunsetDay = d;
            gf.ask(gf.pick("Watch the sunset with me? 🌅", "Look at the sky... sit with me a minute?"),
                () -> life.affection(owner, "sunset"), () -> gf.say("Okay~ I'll watch it for both of us."));
            return;
        }
        // dancing in the rain
        if (level.isRainingAt(owner.blockPosition()) && !level.isThundering() && d >= rainDanceDay + 3 && r.nextInt(6) == 0 && dating()) {
            rainDanceDay = d;
            gf.ask(gf.pick("Dance with me in the rain? 🌧️ Like in the movies~", "*holds out her hand, soaking wet and grinning* Dance with me?"),
                () -> life.affection(owner, "slow_dance"), () -> gf.say("*twirls alone in the rain anyway* Your loss~!"));
        }
    }

    // ================================================================ bad days

    private static final String[] BAD_REASONS = {
        "A creeper blew up the flowers I planted... I know it's silly.", "I just feel tired. Like, inside tired. I don't know why.",
        "I miss my family sometimes. That's all.", "I had a bad dream and I can't shake it.", "I tried to cook and it all went wrong, and then I just... cried.",
        "I felt like I wasn't doing enough for you. Stupid, right?", "Nothing happened. I'm just sad today. Is that okay?"};

    public boolean isBadDay() {
        return badDay == today() && !badNoticed;
    }

    private int sighCd;

    private void badDayTick(ServerPlayer owner, double dist) {
        long d = today();
        if (badDay != d && timeOfDay() < 3000 && gf.tickCount % 200 == 0 && free() && dating()) {
            if (badDay == d - 1 && !badNoticed) {
                life.diary("Yesterday was hard. He didn't notice... it's okay. I'm okay.");
                gf.setMoodLevel(gf.getMoodLevel() - 5);
            }
            if (badDay < d - 8 && gf.getRandom().nextInt(40) == 0) {
                badDay = d;
                badNoticed = false;
                gf.setMoodLevel(Math.min(gf.getMoodLevel(), 35));
            }
            return;
        }
        if (!isBadDay() || dist > 16 * 16) return;
        if ((sighCd -= 20) > 0) return;
        sighCd = 1200 + gf.getRandom().nextInt(1200);
        gf.setExpression(GirlFriendEntity.FACE_SLEEPY, 100);
        gf.say(gf.pick("*sighs*", "...", "I'm fine.", "*stares off into the distance*", "*quietly* ...hm.", "*hugs her knees*"));
    }

    /** You did something sweet (hug, gift, asked if she's okay). On a bad day, she opens up. owner may be null. */
    public void noticeBadDay(ServerPlayer owner) {
        if (!isBadDay()) return;
        badNoticed = true;
        net.minecraft.world.entity.player.Player o = owner != null ? owner : gf.getOwner();
        String why = BAD_REASONS[gf.getRandom().nextInt(BAD_REASONS.length)];
        gf.sayUrgent("*looks up at you, eyes watery* ...you noticed. " + why);
        gf.sayLater("Can you just... hold me for a bit?", 60);
        if (!(o instanceof ServerPlayer sp0) || sp0.level() != gf.level() || sp0.distanceToSqr(gf) > 10 * 10) {
            gf.setMoodLevel(gf.getMoodLevel() + 20);
            life.diary("I had a bad day. He texted to check on me. That helped.");
            return;
        }
        if (o instanceof ServerPlayer sp) {
            gf.ask("Hold me?", () -> {
                gf.setMoodLevel(gf.getMoodLevel() + 35);
                gf.addAffection(5);
                life.affection(sp, "hold");
                gf.sayLater("*sniffles and smiles* ...thank you. I feel so much better. I love you.", 100);
                life.diary("I had a bad day, but he noticed. He held me until it went away.");
            }, () -> {
                gf.setMoodLevel(gf.getMoodLevel() + 15);
                gf.say("It's okay... thank you for asking, really. It means a lot.");
                life.diary("I had a bad day. He asked if I was okay. That helped.");
            });
        }
    }

    private static final java.util.regex.Pattern CHECK_IN = java.util.regex.Pattern.compile(
        "\\b(are you ok|you ok|you okay|are you okay|r u ok|whats wrong|what's wrong|what is wrong|are you alright|you alright|everything ok|is something wrong|what happened|you seem sad|are you sad)\\b");

    /** Chat or text: "are you okay?" */
    public boolean onWords(ServerPlayer owner, String lower) {
        if (lower.matches(".*\\b(love you|luv you|ily|beautiful|gorgeous|pretty|cute|proud of you|miss you|adore you)\\b.*")) love("words");
        if (isBadDay() && CHECK_IN.matcher(lower).find()) {
            noticeBadDay(owner);
            return true;
        }
        return false;
    }

    // ================================================================ goodbye kiss and a note in your pocket

    private static final String[] NOTES = {"Come home safe. I'll be waiting ♥", "You're my favorite person in every world.", "Don't forget to eat! (I mean it.)",
        "I'm proud of you. Always.", "Who's my good boy? You are~ ♥", "Kiss me when you get back. That's an order~", "Thinking about you right now. And now. And now.",
        "Be careful out there, okay? You're mine.", "P.S. I love you more than diamonds.", "Have the best day, my love ♥", "Can't wait to hear about your adventure!"};

    private void goodbye(ServerPlayer owner, double dist) {
        HomeLife.Home h = life.home().mainHome();
        if (h == null || !h.dim.equals(owner.level().dimension().toString())) {
            ownerWasHome = false;
            return;
        }
        boolean in = h.columns.contains(GirlFriendEntity.column(owner.getBlockX(), owner.getBlockZ()));
        long d = today();
        if (ownerWasHome && !in && dist < 20 * 20 && d != noteDay && !gf.isFollowingOwner() && free() && dating()) {
            noteDay = d;
            gf.say(gf.pick("*runs up and kisses you goodbye* Be safe out there~ ♥", "Wait! *pulls you back for a kiss* ...okay, now you can go."));
            gf.spawnHeartParticles();
            ItemStack note = named(Items.PAPER, 1, "💌 \"" + NOTES[gf.getRandom().nextInt(NOTES.length)] + "\" — " + gf.getDisplayNameForChat());
            if (owner.getInventory().add(note)) owner.sendSystemMessage(GirlfriendText.info("You find a little note in your pocket~ 💌"), true);
        }
        ownerWasHome = in;
    }

    // ================================================================ reasons I love you (one more every day)

    private static final String[] REASONS = {
        "The way you laugh at my dumb jokes.", "You always come back to me.", "You make me feel safe, even in the dark caves.", "Your hands. Just... your hands.",
        "You remember the little things.", "You let me be silly.", "You build things for us.", "You hold me like I'm the most precious thing in the world.",
        "You're brave, but you're careful because of me.", "You share your food with me.", "The way you say my name.", "You never make me feel like too much.",
        "You make boring days feel like adventures.", "You look at me like I'm the only one.", "You're kind to animals. (And bunnies!!)",
        "You put up with my clinginess. And maybe like it?", "You're my best friend.", "You make our house feel like a home.", "You come to bed with me.",
        "You work so hard and never complain.", "You surprise me.", "You let me dress you up. Sometimes.", "You're patient when I'm grumpy.",
        "You hug me when I need it, even when I don't say it.", "You're warm. Like, actually warm. Perfect for winter.", "You dream big and take me with you.",
        "The way you look when you're concentrating.", "You make me want to be better.", "You chose me.", "You notice when I'm sad.",
        "You make every season my favorite.", "You keep me close in thunderstorms.", "You always say goodnight.", "You're you. That's the whole list, really."};

    private void reasonsTick() {
        long d = today();
        if (d == reasonDay || !dating() || reasons.size() >= REASONS.length) return;
        reasonDay = d;
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < REASONS.length; i++) if (!reasons.contains(i)) left.add(i);
        reasons.add(left.get(gf.getRandom().nextInt(left.size())));
    }

    public List<String> reasonsPages() {
        List<String> pages = new ArrayList<>();
        StringBuilder sb = new StringBuilder("💗 Reasons I love you\n(one more every day)\n\n");
        int n = 1;
        for (int i : reasons) {
            String line = n++ + ". " + REASONS[i] + "\n";
            if (sb.length() + line.length() > 230) {
                pages.add(sb.toString());
                sb.setLength(0);
                sb.append("💗 (more reasons)\n\n");
            }
            sb.append(line);
        }
        if (reasons.isEmpty()) sb.append("...I'm still writing the first one. ♥");
        pages.add(sb.toString());
        return pages;
    }

    // ================================================================ seasons: cocoa in the snow, lemonade in the heat

    private int heatLineCd = 1200;

    private void seasons(ServerLevel level, ServerPlayer owner, double dist) {
        if (owner.level().dimension() != Level.OVERWORLD || dist > 16 * 16) return;
        boolean outside = level.canSeeSky(owner.blockPosition());
        long t = timeOfDay(), d = today();
        if (Seasons.winter && outside && d != cocoaDay && (level.isRaining() || t > 12000) && free() && gf.tickCount % 100 == 0) {
            cocoaDay = d;
            gf.giveToOwner(named(Items.HONEY_BOTTLE, 1, "Hot Cocoa ☕"));
            gf.say(gf.pick("It's snowing!! ❄️ Here, hot cocoa~ *wraps her scarf around you too*", "*catches a snowflake on her tongue* Cocoa break! Warm your hands~"));
            return;
        }
        if (!Seasons.summer || !outside || t < 4000 || t > 9000 || level.isRaining()) return;
        if (level.getBiome(owner.blockPosition()).value().getBaseTemperature() < 0.5f) return;
        if (ModSettings.summerHeat && !owner.isInWater()) owner.causeFoodExhaustion(owner.isSprinting() ? 0.06f : 0.03f);
        if ((heatLineCd -= 20) > 0 || !free()) return;
        heatLineCd = 4000 + gf.getRandom().nextInt(3000);
        if (d != cocoaDay && gf.getRandom().nextBoolean()) {
            cocoaDay = d;
            gf.giveToOwner(named(Items.HONEY_BOTTLE, 1, "Ice-Cold Lemonade 🍋"));
            gf.say(gf.pick("It's SO hot~ Here, lemonade! Stay hydrated, babe.", "*fans herself* Heat wave! Drink this before you melt~"));
        } else {
            gf.say(gf.pick("*fans herself* It's so hot today... swim with me?", "Summer heat~ *pulls her hair up* Let's find some shade. Or water. Or both.",
                "I'm melting... carry me to the beach? 🥵"));
        }
    }
}
