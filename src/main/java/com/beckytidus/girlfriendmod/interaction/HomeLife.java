package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.block.StorageBlockEntity;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everyday life at home: her mood of the day, riding with you, souvenirs, inside jokes, seasons and holidays,
 * the morning routine, showers, dancing, fishing dates, paintings, the wedding, house levels and her wishlist,
 * the piggy bank, and Love Sign homes.
 */
public class HomeLife {
    private final LifeEvents life;
    private final GirlFriendEntity gf;

    public HomeLife(LifeEvents life) {
        this.life = life;
        this.gf = life.gf();
    }

    // ================================================================ save / load

    private final Set<String> biomes = new LinkedHashSet<>();
    private final List<String> souvenirsToShelve = new ArrayList<>();
    private final List<String> jokes = new ArrayList<>();
    private long lastSeasonDay = -1, lastMoodDay = -1, lastBreakfastDay = -1, lastShowerDay = -1, lastPaintDay = -1, nextWishDay = -1, wedDay = -1;
    private int wages;
    private final List<String> wishes = new ArrayList<>();
    private int homeLevel;
    private boolean married;
    private final Map<Long, Home> homes = new HashMap<>();
    private long activeHome = Long.MIN_VALUE;

    public void reset() {
        decor.clear();
        counts.clear();
        photos.clear();
        todo = null;
        biomes.clear();
        souvenirsToShelve.clear();
        jokes.clear();
        wishes.clear();
        homes.clear();
    }

    public String save() {
        StringBuilder sb = new StringBuilder();
        sb.append("biomes=").append(String.join(",", biomes)).append('\n');
        sb.append("shelve=").append(String.join(",", souvenirsToShelve)).append('\n');
        for (String j : jokes) sb.append("joke=").append(j).append('\n');
        sb.append("seasonDay=").append(lastSeasonDay).append('\n').append("moodDay=").append(lastMoodDay).append('\n')
            .append("breakfast=").append(lastBreakfastDay).append('\n').append("shower=").append(lastShowerDay).append('\n')
            .append("paint=").append(lastPaintDay).append('\n').append("nextWish=").append(nextWishDay).append('\n')
            .append("wages=").append(wages).append('\n').append("wishes=").append(String.join(",", wishes)).append('\n')
            .append("homeLevel=").append(homeLevel).append('\n').append("married=").append(married).append('\n').append("wedDay=").append(wedDay).append('\n')
            .append("activeHome=").append(activeHome).append('\n');
        for (Home h : homes.values()) sb.append("home=").append(h.encode()).append('\n');
        sb.append("decorSeason=").append(decorSeason).append('\n');
        for (long d : decor) sb.append("decor=").append(d).append('\n');
        sb.append("todo=").append(todo == null ? "" : todo.encode()).append('\n').append("nextTodo=").append(nextTodoDay).append('\n');
        sb.append("pet=").append(petName).append('\n').append("petAskDay=").append(petAskDay).append('\n');
        for (var e : counts.entrySet()) sb.append("count.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        for (String ph : photos) sb.append("photo=").append(ph).append('\n');
        return sb.toString();
    }

    public void load(String k, String v) {
        switch (k) {
            case "biomes" -> { for (String b : v.split(",")) if (!b.isEmpty()) biomes.add(b); }
            case "shelve" -> { for (String b : v.split(",")) if (!b.isEmpty()) souvenirsToShelve.add(b); }
            case "joke" -> jokes.add(v);
            case "seasonDay" -> lastSeasonDay = num(v);
            case "moodDay" -> lastMoodDay = num(v);
            case "breakfast" -> lastBreakfastDay = num(v);
            case "shower" -> lastShowerDay = num(v);
            case "paint" -> lastPaintDay = num(v);
            case "nextWish" -> nextWishDay = num(v);
            case "wages" -> wages = (int) num(v);
            case "wishes" -> { for (String w : v.split(",")) if (!w.isEmpty()) wishes.add(w); }
            case "homeLevel" -> homeLevel = (int) Math.max(0, num(v));
            case "married" -> married = Boolean.parseBoolean(v);
            case "wedDay" -> wedDay = num(v);
            case "activeHome" -> activeHome = num(v);
            case "decorSeason" -> decorSeason = v;
            case "decor" -> decor.add(num(v));
            case "todo" -> todo = Todo.decode(v);
            case "nextTodo" -> nextTodoDay = num(v);
            case "pet" -> petName = v;
            case "petAskDay" -> petAskDay = num(v);
            case "photo" -> photos.add(v);
            case "home" -> {
                Home h = Home.decode(v);
                if (h != null) homes.put(h.sign, h);
            }
            default -> {
                if (k.startsWith("count.")) counts.put(k.substring(6), (int) num(v));
            }
        }
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static boolean is(BlockState st, String path) {
        var key = BuiltInRegistries.BLOCK.getKey(st.getBlock());
        return key.getNamespace().equals("girlfriend-mod") && key.getPath().equals(path);
    }

    private BlockPos find(ServerLevel level, int r, String path) {
        return SceneActions.find(level, gf.blockPosition(), r, st -> is(st, path));
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    // ================================================================ mood of the day

    private static final String[] MOODS = {"happy", "cozy", "playful", "clingy", "sleepy"};

    public String dayMood() {
        long seed = today() * 31 + gf.getUUID().getLeastSignificantBits();
        return MOODS[(int) Math.floorMod(seed, MOODS.length)];
    }

    public boolean wantsCozy() {
        return dayMood().equals("cozy") || GameCalendar.season(today()).equals("Winter");
    }

    private void announceMood(ServerPlayer owner, double dist) {
        long d = today();
        if (d == lastMoodDay || dist > 10 * 10 || gf.isInInteraction()) return;
        lastMoodDay = d;
        gf.say(switch (dayMood()) {
            case "cozy" -> gf.pick("I'm in a cozy mood today~ blankets, cocoa, and you.", "*wrapped in a sweater* Today is a stay-inside-and-snuggle day.");
            case "playful" -> gf.pick("I feel like causing trouble today~ *pokes you* Tag, you're it!", "Let's do something fun today! Games? Pillow fight? Pleeease?");
            case "clingy" -> gf.pick("I'm extra clingy today. Sorry. ...Not sorry. *holds your arm*", "Don't go too far today, okay? I need you close.");
            case "sleepy" -> gf.pick("*yawns* Sleepy day... can we nap later?", "Mmm... I could sleep for a week. Carry me?");
            default -> gf.pick("I'm so happy today and I don't even know why~ ...okay it's you. It's you.", "*hums* Good mood! Good day! Good you!");
        });
    }

    // ================================================================ every tick: riding

    private int rideLineTicks;

    public void fastTick(ServerLevel level, ServerPlayer owner) {
        if (rescuePos != null || returning) rescueTick(level, owner);
        if (!owner.isAlive()) return;
        Entity v = owner.getVehicle();
        if (gf.isPassenger()) {
            if (v == null || gf.getVehicle() != v) {
                gf.stopRiding();
                if (owner.distanceToSqr(gf) < 16 * 16) gf.say(gf.pick("*hops off* That was fun~", "*slides off* Again sometime?"));
                return;
            }
            roadTrip(level, owner, v);
            return;
        }
        rideTicks = 0;
        if (v == null || gf.tickCount % 5 != 0 || !gf.isFollowingOwner() || gf.isInInteraction() || gf.isSulking()) return;
        if (!gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH) || gf.distanceToSqr(owner) > 8 * 8 || (v instanceof com.beckytidus.girlfriendmod.entity.CarEntity car ? car.people() >= car.seats() : v.getPassengers().size() >= 3) || v instanceof GirlFriendEntity) return;
        if (gf.startRiding(v, true, true)) {
            rideLineTicks = 0;
            gf.say(gf.pick("Wait for me! *hops on behind you*", "*climbs on* Let's go, " + life.petName() + "!", "Room for one more? *squeezes in*"));
        }
    }

    // ================================================================ road trips

    private int rideTicks;
    private String lastRideBiome = "";
    private final Set<java.util.UUID> namedHorses = new java.util.HashSet<>();

    /** Only real animals you ride are horses (not the jet, the cars, a helicopter, a train seat...). */
    public static final java.util.Set<String> HORSES = java.util.Set.of("horse", "donkey", "mule", "skeleton_horse", "zombie_horse", "camel", "camel_husk", "llama", "trader_llama");

    public static boolean isHorse(Entity v) {
        if (v == null) return false;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType());
        return id.getNamespace().equals("minecraft") && HORSES.contains(id.getPath());
    }

    private void roadTrip(ServerLevel level, ServerPlayer owner, Entity v) {
        rideTicks++;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).getPath();
        boolean boat = type.contains("boat") || type.contains("raft"), cart = type.contains("minecart"), car = v instanceof com.beckytidus.girlfriendmod.entity.CarEntity, horse = isHorse(v);
        boolean flying = v instanceof com.beckytidus.girlfriendmod.entity.JetEntity || v instanceof com.beckytidus.girlfriendmod.entity.SkyPlaneEntity;
        if (flying) return; // (the jet has its own talk: no horse names, no road-trip lines up there)
        if (car) life.sweet().carTick(level, owner, (com.beckytidus.girlfriendmod.entity.CarEntity) v);
        if (car && rideTicks == 200) {
            life.sweet().check(owner, "road_trip");
            if (v.getCustomName() == null) {
                String[] names = {"Cupcake", "Pinky", "Sweet Ride", "Bubblegum", "Lil Cherry", "Princess Wheels"};
                String name = names[gf.getRandom().nextInt(names.length)];
                gf.ask("Our car needs a name! Can we call her " + name + "? 🚗💕", () -> {
                    v.setCustomName(Component.literal(name));
                    gf.say("*pats the dashboard* Hi " + name + "~ drive safe, okay? You've got my whole world in here.");
                }, () -> gf.say("Okay okay, you name her then~"));
                return;
            }
        }
        if (car && rideTicks % 900 == 450) gf.say(gf.pick("*sticks her arm out the window* Wheee~ 🌬️", "Roll the windows down! ...oh wait, there are none. Hehe~",
            "*puts her hand on yours on the gear stick* Road trip with you is my favorite thing.", "Can we get milkshakes? Pretend milkshakes? 🥤", "*sings along to nothing* La la la~ you're so cute when you drive"));
        // name the horse
        if (horse && rideTicks == 200 && v.getCustomName() == null && !namedHorses.contains(v.getUUID()) && v instanceof net.minecraft.world.entity.Mob) {
            namedHorses.add(v.getUUID());
            String[] names = {"Buttercup", "Sir Gallops", "Princess", "Thunder", "Cupcake", "Starlight", "Biscuit", "Maple"};
            String name = names[gf.getRandom().nextInt(names.length)];
            gf.ask("Can I name our horse? I wanna call it " + name + "! Pleeease?", () -> {
                v.setCustomName(Component.literal(name));
                gf.say("Hi, " + name + "~! *pats its neck* You're carrying precious cargo, okay?");
            }, () -> gf.say("Aww. Okay, 'Horse' it is. ...Hi, Horse."));
            return;
        }
        // a new biome
        if (rideTicks % 60 == 0) {
            String biome = level.getBiome(owner.blockPosition()).getRegisteredName().replace("minecraft:", "");
            if (!biome.equals(lastRideBiome) && !lastRideBiome.isEmpty()) {
                String b = pretty(biome);
                gf.say(biome.contains("mushroom") ? "A mushroom island?! Are we in a fairytale?" : biome.contains("cherry") ? "Cherry blossoms!! Stop stop stop— okay keep going, but SLOWLY~"
                    : biome.contains("desert") ? "So hot... I'm melting. Hold my hand anyway." : biome.contains("snow") || biome.contains("frozen") ? "Brrr! Snow! *snuggles into your back*"
                    : biome.contains("ocean") ? "The ocean's so big... don't let go of me, okay?" : biome.contains("jungle") ? "Jungle! Watch out for— okay I don't know what's in here. Be careful!"
                    : gf.pick("Ooh, " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(b) + "! It's pretty here~", "We're in " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(b) + " now! Can we stop for a photo?", "New place! " + b + "! Road trip!!"));
                if (gf.getRandom().nextInt(3) == 0) gf.sayLater(gf.pick("Can we stop for a picnic? Pleeease? I packed snacks.", "Pit stop! I wanna stretch my legs~"), 80);
            }
            lastRideBiome = biome;
        }
        if (rideTicks < 300 || rideTicks % 500 != 0) return;
        long t = level.getOverworldClockTime() % 24000;
        boolean night = t > 13000 && t < 23000, rain = level.isRaining();
        List<String> lines = new ArrayList<>();
        if (horse) lines.addAll(List.of("*arms around your waist* Don't let me fall~", "Faster! Wheee~", "*rests her cheek on your back* This is nice.",
            "Whoa, easy! *squeezes tighter* Okay that was fun, do it again.", "Our horse is the prettiest horse. Fact.", "*nervous* That's a big cliff... we're not jumping that, right? RIGHT?",
            "*hair blowing in the wind* I feel like a princess in a movie.", "You're a really good rider, you know that?"));
        if (boat) lines.addAll(List.of("*trails her hand in the water* It's so calm out here~", "Look, fish! ...okay it was seaweed.", "Row, row, row your boat~ ♪ gently down the stream~ ♪",
            "Was that a squid?! Paddle faster!", "Dolphins! Race them! RACE THEM!", "If I fall in, you're jumping in after me. That's the rule.",
            "*leans over the side* I can see the bottom! ...nope, now I can't. Scary.", "The water sparkles like your eyes. ...too cheesy? Too bad."));
        if (cart) lines.addAll(List.of("WHEEE! This is like a rollercoaster!!", "*holds on tight* Don't you dare crash!", "Faster! ...no, slower! ...okay faster!",
            "Who built these rails? You? Of course you did. My genius.", "*screams happily down the hill*"));
        lines.addAll(List.of("Are we there yet? ...are we there yet? ...hehe, sorry.", "I spy with my little eye... something " + gf.pick("green", "blue", "pink", "pretty") + "! ...it's you. You're pretty.",
            "Road trip snack time! *hands you a cookie*", "Rate the view out of 10. ...I give it an 11 because you're in it.", "Twenty questions! I'm thinking of an animal... it's a bunny. I always pick bunny.",
            "*hums along to nothing* This is our road trip song now.", "I could ride with you forever. Literally. Let's never stop."));
        if (night) lines.add("The stars are so bright out here... *holds you tighter*");
        if (rain) lines.add("We're getting soaked! *laughing* Best. Trip. Ever.");
        gf.say(lines.get(gf.getRandom().nextInt(lines.size())));
        if (rideTicks % 1500 == 0) {
            ItemStack snack = named(Items.COOKIE, 2, "Road Trip Snacks ♥");
            gf.giveToOwner(snack);
        }
    }

    // ================================================================ weather: umbrella in the rain, hiding from thunder, snowball fights

    private boolean umbrellaOut;
    private long lastStormAskDay = -1;
    private int snowballTicks, herHits, yourHits;

    private void weather(ServerLevel level, ServerPlayer owner, double dist) {
        boolean rainingOnYou = owner.level() == gf.level() && level.isRainingAt(owner.blockPosition().above()) && !level.getBiome(owner.blockPosition()).value().coldEnoughToSnow(owner.blockPosition(), level.getSeaLevel());
        boolean umbrella = rainingOnYou && gf.isFollowingOwner() && dist < 10 * 10 && !gf.isPassenger() && !gf.isInInteraction() && snowballTicks <= 0;
        if (umbrella) {
            if (!umbrellaOut) {
                umbrellaOut = true;
                gf.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(com.beckytidus.girlfriendmod.registry.ItemRegistry.UMBRELLA));
                gf.say(gf.pick("Come under my umbrella~ ☂ *holds it over you*", "It's raining! Stay close, I've got you covered~", "*opens her umbrella* Share with me?"));
            }
            gf.triggerEmote(Emotes.UMBRELLA, 40);
            if (dist > 2.2 * 2.2) gf.getNavigation().moveTo(owner, 1.2);
        } else if (umbrellaOut) {
            umbrellaOut = false;
            if (gf.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.UMBRELLA)) gf.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            if (!rainingOnYou && dist < 12 * 12) gf.say(gf.pick("The rain stopped! *closes her umbrella*", "Look, it's clearing up~"));
        }
        // thunder: she gets scared
        if (level.isThundering() && dist < 12 * 12 && !gf.isInInteraction()) {
            if (gf.getRandom().nextInt(10) == 0) {
                gf.triggerEmote(Emotes.TREMBLE, 40);
                if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("*jumps* EEK! That one was close!", "*grabs your arm* I'm not scared. I'm just... holding your arm. For you.", "*whimpers at the thunder*"));
            }
            if (today() != lastStormAskDay && gf.getRandom().nextInt(6) == 0) {
                lastStormAskDay = today();
                gf.ask("*trembling* Can we hide under a blanket until the storm's over? Please?", () -> life.affection(owner, "storm_blanket"),
                    () -> gf.say("Okay... *stays very close to you* I'm fine. Totally fine."));
            }
        }
        // snowball fights
        if (snowballTicks > 0) {
            snowballTicks -= 20;
            if (snowballTicks <= 0 || dist > 20 * 20) {
                snowballTicks = 0;
                gf.say(herHits > yourHits ? "Snowball champion: ME! " + herHits + " to " + yourHits + "~ *victory dance*"
                    : herHits < yourHits ? "Okay okay, you win " + yourHits + " to " + herHits + "! *cold hands on your face* Revenge!" : "A tie! Hot cocoa for both of us~");
                life.diary("Snowball fight! Me " + herHits + ", him " + yourHits + ".");
                return;
            }
            if (gf.getRandom().nextInt(2) == 0) throwSnowball(level, owner);
            return;
        }
        if (gf.tickCount % 200 == 0 && dist < 10 * 10 && !gf.isInInteraction() && gf.getRandom().nextInt(12) == 0
            && level.getBiome(owner.blockPosition()).value().coldEnoughToSnow(owner.blockPosition(), level.getSeaLevel())) {
            gf.ask("*packs a snowball and grins* ...Snowball fight?", () -> {
                snowballTicks = 1200;
                herHits = 0;
                yourHits = 0;
                gf.say("You're going DOWN! (Throw snowballs at me~)");
                gf.giveToOwner(new ItemStack(Items.SNOWBALL, 16));
            }, () -> gf.say("*throws it at you anyway* Hehe~"));
        }
    }

    private void throwSnowball(ServerLevel level, ServerPlayer owner) {
        var ball = net.minecraft.world.entity.EntityTypes.SNOWBALL.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (ball == null) return;
        ball.setOwner(gf);
        ball.setPos(gf.getX(), gf.getEyeY() - 0.1, gf.getZ());
        double dx = owner.getX() - gf.getX(), dy = owner.getEyeY() - 0.3 - gf.getEyeY(), dz = owner.getZ() - gf.getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        ball.shoot(dx, dy + h * 0.12, dz, 1.2f, 6f);
        level.addFreshEntity(ball);
        gf.triggerEmote(Emotes.THROW, 12);
        gf.getLookControl().setLookAt(owner);
        if (gf.getRandom().nextInt(3) == 0) {
            herHits++;
            if (gf.getRandom().nextInt(3) == 0) gf.say(gf.pick("HA! Got you!", "Bullseye~", "*giggles* You've got snow in your hair!"));
        }
    }

    public void onSnowballHit() {
        if (snowballTicks <= 0) {
            gf.say(gf.pick("Hey!! *gasps* Oh, it's ON now.", "*wipes snow off her face* ...you're dead. Snowball dead."));
            return;
        }
        yourHits++;
        gf.say(gf.pick("EEK! Cold cold cold!", "*squeals* Down my shirt!! Unfair!", "Okay that one was good. Too good.", "*laughing* Truce! ...psych!"));
        gf.triggerEmote(Emotes.SHY, 20);
    }

    // ================================================================ night talks (cuddled up at night)

    private static final String[][] NIGHT_TALKS = {
        {"Would you still love me if I was a creeper?", "*happy sigh* Good. I'd only explode with love.", "WHAT?! *hits you with a pillow* Wrong answer!"},
        {"Do you ever think about our future? Like... really far ahead?", "Me too. Every night. It's always us.", "*quiet* ...I do. Maybe you will too someday."},
        {"Was I the first thing you thought about today?", "*smiles into the pillow* You were mine too.", "Hmph. Tomorrow I will be. I'll make sure of it."},
        {"If we could live anywhere in the world, would you pick right here?", "Me too. Here, with you.", "Ooh, where then? A cherry grove? The beach? Tell me tomorrow~"},
        {"Can I tell you something embarrassing? ...", "*whispers* I practice saying your name when you're not around.", "Okay, I'll keep it a secret... for now. *giggles*"},
        {"Do you think the moon gets lonely?", "Me too. ...That's why it has the stars. Like I have you.", "You're right. It has the stars. And we have each other."},
        {"Would you still love me if I snored?", "Good, because... I don't. Probably. *coughs*", "...I definitely don't snore then. Definitely."},
        {"Do you want kids someday? ...like, bunnies. I mean bunnies.", "*squeals into the pillow* A whole bunny family!", "Just one bunny then. Okay. One very spoiled bunny."},
        {"Are you happy? Like... really happy, with me?", "*holds you tighter* That's all I ever want.", "*soft* ...then I'll try harder. I want you to be."},
        {"If I got lost in a cave, would you come find me?", "My hero~ I knew it.", "*gasps* I'd come find YOU! Rude!"},
        {"Should we get matching pajamas?", "Pink ones. With hearts. It's decided.", "Fine, but I'm getting them anyway and you're wearing them."},
        {"Do you remember the first time you saw me?", "*blushes* I remember it too. You stared.", "I remember. *pokes you* Every detail."},
        {"Is it weird that I miss you when you're just in the other room?", "*relieved giggle* Okay good, we're both weird.", "...okay I'll miss you quietly then."},
        {"Can we stay up just five more minutes?", "*whispering* Five more minutes~ then five more.", "*yawns* Okay... you're right... goodnight..."},
        {"Do you think I'm pretty?", "*buries her face in your chest* Stoooop, I'm blushing.", "*sits up* EXCUSE ME?! ...oh. You were joking. Right? RIGHT?"},
    };

    private static final java.util.Set<String> COZY_SCENES = java.util.Set.of("bed_cuddle", "sleep_together_left", "sleep_together_right", "hammock", "stargazing",
        "fireplace_cuddle", "fire_pit", "porch_swing", "storm_blanket", "couch_cuddle");

    private void nightTalk(ServerLevel level, ServerPlayer owner, double dist) {
        long t = level.getOverworldClockTime() % 24000;
        if (t < 13000 || t > 23000 || dist > 4 * 4 || gf.asks().busy() || gf.getRandom().nextInt(5) != 0) return;
        var session = gf.getSession();
        if (session == null || !COZY_SCENES.contains(session.def().id)) return;
        String[] q = NIGHT_TALKS[gf.getRandom().nextInt(NIGHT_TALKS.length)];
        gf.asks().askNow(owner, "*whispers* " + q[0], () -> {
            gf.say(q[1]);
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 160);
            gf.addAffection(1);
        }, () -> gf.say(q[2]));
    }

    // ================================================================ seasonal decorating

    private String decorSeason = "";
    private final List<Long> decor = new ArrayList<>();

    private void decorate(ServerLevel level, double dist) {
        if (gf.isFollowingOwner() || gf.isInInteraction()) return;
        long d = today();
        String season = GameCalendar.season(d) + GameCalendar.year(d);
        if (season.equals(decorSeason)) return;
        Set<Long> cols = mainHomeColumns();
        if (cols == null || cols.isEmpty() || !inArea(cols, gf.blockPosition())) return;
        // take down the old decorations (only what she put up and is still there)
        for (long p : decor) {
            BlockPos bp = BlockPos.of(p);
            if (!level.isLoaded(bp)) continue;
            BlockState st = level.getBlockState(bp);
            var key = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
            if (key.contains("pumpkin") || key.contains("lantern") || key.contains("tulip") || key.contains("poppy") || key.contains("allium") || key.contains("dandelion")
                || key.contains("cornflower") || key.contains("daisy") || key.contains("bluet") || key.equals("christmas_tree"))
                level.setBlock(bp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
        decor.clear();
        decorSeason = season;
        String s = GameCalendar.season(d);
        List<BlockPos> outdoor = new ArrayList<>(), indoor = new ArrayList<>(), grass = new ArrayList<>();
        List<Long> list = new ArrayList<>(cols);
        java.util.Collections.shuffle(list, new java.util.Random(gf.getRandom().nextLong()));
        int baseY = gf.getBlockY();
        for (long c : list) {
            if (outdoor.size() > 12 && indoor.size() > 4 && grass.size() > 12) break;
            BlockPos col = BlockPos.of(c);
            for (int y = baseY - 3; y <= baseY + 3; y++) {
                BlockPos p = new BlockPos(col.getX(), y, col.getZ());
                if (!level.isLoaded(p) || !level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
                BlockState below = level.getBlockState(p.below());
                if (!below.isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
                boolean sky = level.canSeeSky(p);
                if (sky && below.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) grass.add(p);
                else if (sky) outdoor.add(p);
                else indoor.add(p);
                break;
            }
        }
        List<BlockState> put = new ArrayList<>();
        List<BlockPos> where = new ArrayList<>();
        switch (s) {
            case "Fall" -> {
                for (int i = 0; i < Math.min(4, outdoor.size() + grass.size()); i++) {
                    BlockPos p = i < outdoor.size() ? outdoor.get(i) : grass.get(i - outdoor.size());
                    put.add(i % 2 == 0 ? net.minecraft.world.level.block.Blocks.PUMPKIN.defaultBlockState() : net.minecraft.world.level.block.Blocks.JACK_O_LANTERN.defaultBlockState());
                    where.add(p);
                }
            }
            case "Winter" -> {
                if (!indoor.isEmpty() && find(level, 24, "christmas_tree") == null) {
                    put.add(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHRISTMAS_TREE.defaultBlockState());
                    where.add(indoor.get(0));
                }
                for (int i = 0; i < Math.min(4, outdoor.size()); i++) {
                    put.add(net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState());
                    where.add(outdoor.get(i));
                }
            }
            default -> {
                net.minecraft.world.level.block.Block[] flowers = s.equals("Spring")
                    ? new net.minecraft.world.level.block.Block[]{net.minecraft.world.level.block.Blocks.POPPY, net.minecraft.world.level.block.Blocks.PINK_TULIP,
                    net.minecraft.world.level.block.Blocks.ALLIUM, net.minecraft.world.level.block.Blocks.AZURE_BLUET, net.minecraft.world.level.block.Blocks.CORNFLOWER}
                    : new net.minecraft.world.level.block.Block[]{net.minecraft.world.level.block.Blocks.DANDELION, net.minecraft.world.level.block.Blocks.ORANGE_TULIP,
                    net.minecraft.world.level.block.Blocks.OXEYE_DAISY};
                for (int i = 0; i < Math.min(s.equals("Spring") ? 10 : 6, grass.size()); i++) {
                    put.add(flowers[gf.getRandom().nextInt(flowers.length)].defaultBlockState());
                    where.add(grass.get(i));
                }
            }
        }
        for (int i = 0; i < put.size(); i++) {
            level.setBlock(where.get(i), put.get(i), 3);
            decor.add(where.get(i).asLong());
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, where.get(i).getX() + 0.5, where.get(i).getY() + 0.5, where.get(i).getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
        if (put.isEmpty()) return;
        String msg = switch (s) {
            case "Fall" -> "I decorated for fall!! Pumpkins everywhere~ 🎃";
            case "Winter" -> "I decorated for winter! Lights and a tree~ ❄🎄";
            case "Spring" -> "I planted spring flowers all around the house~ 🌷";
            default -> "Summer flowers! The house looks so sunny now~ ☀";
        };
        if (dist < 32 * 32) gf.say(msg);
        else if (gf.getOwner() instanceof ServerPlayer o) PhoneServer.textFromHer(o, gf, msg);
        life.diary(msg);
    }

    private static boolean inArea(Set<Long> cols, BlockPos p) {
        return cols.contains(GirlFriendEntity.column(p.getX(), p.getZ()));
    }

    // ================================================================ her to-do list ("honey-do")

    static final class Todo {
        final String item, label;
        final int need;
        int have;

        Todo(String item, int need, String label, int have) {
            this.item = item;
            this.need = need;
            this.label = label;
            this.have = have;
        }

        String encode() {
            return item + "," + need + "," + have + "," + label;
        }

        static Todo decode(String s) {
            String[] p = s.split(",", 4);
            if (p.length < 4) return null;
            try {
                return new Todo(p[0], Integer.parseInt(p[1]), p[3], Integer.parseInt(p[2]));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /** item id, count, label, the reason she gives */
    private static final String[][] TODOS = {
        {"pumpkin", "10", "10 pumpkins", "I want to bake pumpkin pies for us~"},
        {"wheat", "16", "16 wheat", "So I can bake fresh bread!"},
        {"#flowers", "12", "12 flowers", "I want to make something pretty for you~"},
        {"#wool", "8", "8 wool", "I'm knitting a little something... don't ask what!"},
        {"sweet_berries", "20", "20 sweet berries", "Berry jam! You'll love it."},
        {"egg", "6", "6 eggs", "Cake time! Every day should be cake day."},
        {"#fish", "12", "12 fish", "Fish dinner for my favorite person~"},
        {"iron_ingot", "5", "5 iron ingots", "I'm making you something to keep you safe."},
        {"diamond", "1", "1 diamond", "...it's a secret. Pleeease?"},
        {"glowstone_dust", "4", "4 glowstone dust", "Our house needs more twinkly lights!"},
        {"sugar_cane", "16", "16 sugar cane", "Sweets need sugar! And so do I. Kidding. Kind of."},
        {"apple", "6", "6 apples", "Apple pie, warm, with you. Perfect evening."},
    };

    private Todo todo;
    private long nextTodoDay = -1;

    private static boolean matches(String item, ItemStack s) {
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return switch (item) {
            case "#flowers" -> path.contains("tulip") || path.equals("poppy") || path.equals("dandelion") || path.contains("orchid") || path.equals("allium")
                || path.equals("azure_bluet") || path.contains("daisy") || path.equals("cornflower") || path.contains("lily") || path.equals("sunflower") || path.equals("peony") || path.equals("rose_bush");
            case "#wool" -> path.endsWith("_wool");
            case "#fish" -> path.equals("cod") || path.equals("salmon") || path.equals("cooked_cod") || path.equals("cooked_salmon") || path.equals("tropical_fish");
            default -> path.equals(item);
        };
    }

    private void todoTick(ServerPlayer owner, double dist) {
        long d = today();
        if (todo != null || dist > 8 * 8 || gf.isInInteraction() || gf.asks().busy() || life.argument() != null) return;
        if (nextTodoDay < 0) nextTodoDay = d + 1;
        if (d < nextTodoDay || gf.getRandom().nextInt(6) != 0) return;
        String[] t = TODOS[gf.getRandom().nextInt(TODOS.length)];
        nextTodoDay = d + 2;
        gf.ask("Hey " + life.petName() + "~ could you get me " + t[2] + "? " + t[3], () -> {
            todo = new Todo(t[0], Integer.parseInt(t[1]), t[2], 0);
            gf.say(gf.pick("Yay! Bring them to me when you have them~ (right-click me holding them)", "Thank you thank you! Just hand them to me~"));
        }, () -> gf.say(gf.pick("Okay~ maybe another time!", "No worries! I'll ask for something else later.")));
    }

    public String todoLabel() {
        return todo == null ? "" : todo.label + " (" + todo.have + "/" + todo.need + ")";
    }

    /** You handed her something: does it count for her to-do? Takes what she needs from the stack. */
    public boolean deliver(ServerPlayer owner, ItemStack stack) {
        if (todo == null || !matches(todo.item, stack)) return false;
        int take = Math.min(stack.getCount(), todo.need - todo.have);
        stack.shrink(take);
        todo.have += take;
        if (todo.have < todo.need) {
            gf.say(gf.pick("Thank you~ " + todo.have + "/" + todo.need + "!", "Ooh, " + todo.have + " of " + todo.need + "! Almost there~"));
            return true;
        }
        String item = todo.item;
        todo = null;
        counts.merge("todos", 1, Integer::sum);
        reward(owner, item);
        return true;
    }

    private void reward(ServerPlayer owner, String item) {
        ItemStack r;
        String line;
        switch (item) {
            case "pumpkin" -> { r = named(Items.PUMPKIN_PIE, 4, "Pumpkin Pie, Baked With Love ♥"); line = "*pulls pies out of the oven* Pumpkin pies! For you~ and a kiss for the delivery guy~"; }
            case "wheat" -> { r = named(Items.BREAD, 8, "Fresh-Baked Bread ♥"); line = "Fresh bread! Still warm~ Smell it!"; }
            case "#flowers" -> { r = named(Items.LEATHER_HELMET, 1, "Flower Crown ♥"); r.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xF7A8C8)); line = "*places a flower crown on your head* My king. Or queen. My royalty~"; }
            case "#wool" -> { r = named(Items.LEATHER_CHESTPLATE, 1, "Hand-Knit Sweater ♥"); r.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0xC0392B)); line = "I knitted you a sweater!! Try it on! It's itchy but it's LOVE."; }
            case "sweet_berries" -> { r = named(Items.HONEY_BOTTLE, 3, "Berry Jam ♥"); line = "Homemade berry jam! Put it on everything~"; }
            case "egg" -> { r = named(Items.CAKE, 1, "Just-Because Cake ♥"); line = "Cake! No reason. Just because I love you."; }
            case "#fish" -> { r = named(Items.COOKED_SALMON, 8, "Fish Dinner ♥"); line = "Fish dinner, chef's special~ Eat up!"; }
            case "iron_ingot" -> { r = named(Items.IRON_SWORD, 1, "Protect Yourself ♥"); line = "I made you a sword. Come home safe, okay? Every time."; }
            case "diamond" -> { r = life.boughtGift(); line = "*kisses you for a looong time* ...that was for the diamond. Also this~"; }
            case "glowstone_dust" -> { r = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("girlfriend-mod", "fairy_lights")), 4); line = "Fairy lights! Let's hang them together~"; }
            case "sugar_cane" -> { r = named(Items.COOKIE, 16, "Sugar Cookies ♥"); line = "Sugar cookies! Don't eat them all at once. ...okay, eat them all at once."; }
            default -> { r = named(Items.PUMPKIN_PIE, 3, "Warm Apple Pie ♥"); line = "Apple pie! Warm, with a heart cut into the crust~"; }
        }
        gf.giveToOwner(r);
        gf.say(line);
        gf.addAffection(3);
        life.affectionAuto(owner, item.equals("wheat") || item.equals("#wool") ? "hug" : "kiss");
        life.diary("He brought me everything on my list. My hero~");
    }

    // ================================================================ pets (adopt together; she loves them... but you most)

    private String petName = "";
    private long petAskDay = -1;

    private void petTick(ServerLevel level, ServerPlayer owner, double dist) {
        long d = today();
        if (petName.isEmpty()) {
            if (homeLevel < 1 || !gf.getRelationshipTier().atLeast(RelationshipTier.DATING) || dist > 8 * 8 || gf.asks().busy() || gf.isInInteraction()) return;
            if (petAskDay < 0) petAskDay = d + 2;
            if (d < petAskDay || gf.getRandom().nextInt(8) != 0) return;
            petAskDay = d + 4;
            gf.ask("Can we adopt a pet? ...A BUNNY? Pleeease? 🐰", () -> adopt(level, owner, "bunny"),
                () -> gf.ask("Okay... what about a kitten? 🐱", () -> adopt(level, owner, "kitten"),
                    () -> gf.ask("A puppy, then? 🐶 Last one, I promise!", () -> adopt(level, owner, "puppy"),
                        () -> gf.say("Okay okay~ no pets for now. I'll just pet YOU. *pats your head*"))));
            return;
        }
        if (dist < 10 * 10 && !gf.isInInteraction() && gf.getRandom().nextInt(30) == 0)
            gf.say(gf.pick(petName + " stole my spot on the bed again. *huff*", "Did you see " + petName + " today? So cute. ...not as cute as you, though.",
                "*scratches " + petName + " behind the ears* You're the second-best thing in this house~", "Don't tell " + petName + ", but you're still my number one ♥"));
    }

    private void adopt(ServerLevel level, ServerPlayer owner, String kind) {
        String[] names = kind.equals("bunny") ? new String[]{"Mochi", "Clover", "Bun Bun", "Marshmallow", "Peaches"}
            : kind.equals("kitten") ? new String[]{"Biscuit", "Luna", "Whiskers", "Pudding", "Mittens"} : new String[]{"Buddy", "Cocoa", "Waffles", "Bear", "Pepper"};
        String name = names[gf.getRandom().nextInt(names.length)];
        net.minecraft.world.entity.animal.Animal pet = switch (kind) {
            case "bunny" -> net.minecraft.world.entity.EntityTypes.RABBIT.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            case "kitten" -> net.minecraft.world.entity.EntityTypes.CAT.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            default -> net.minecraft.world.entity.EntityTypes.WOLF.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        };
        if (pet == null) return;
        pet.setPos(gf.getX() + 0.5, gf.getY(), gf.getZ() + 0.5);
        pet.setBaby(true);
        if (pet instanceof net.minecraft.world.entity.TamableAnimal t) t.tame(owner);
        if (pet instanceof net.minecraft.world.entity.animal.rabbit.Rabbit r) PetBunnies.adopt(r, owner, name);
        pet.setCustomName(Component.literal(name).withColor(0xFF9FD0));
        pet.setPersistenceRequired();
        level.addFreshEntity(pet);
        level.sendParticles(ParticleTypes.HEART, pet.getX(), pet.getY() + 0.6, pet.getZ(), 8, 0.3, 0.3, 0.3, 0);
        petName = name;
        gf.say("*squeals* Meet " + name + "!! Our " + kind + "! *cuddles it* ...okay, okay, you get a cuddle too. You're still my favorite~");
        life.diary("We adopted " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(kind) + " named " + name + "! Our little family ♥");
    }

    // ================================================================ scrapbook

    private final Map<String, Integer> counts = new HashMap<>();
    private final List<String> photos = new ArrayList<>();

    public int counted(String what) {
        return counts.getOrDefault(what, 0);
    }

    public void count(String what) {
        counts.merge(what, 1, Integer::sum);
    }

    public void logPhoto(String caption) {
        photos.add(GameCalendar.format(today()) + " — " + caption.replace('\n', ' '));
        while (photos.size() > 200) photos.remove(0);
    }

    /** Pages for the Scrapbook item: our story, photos, highlights and stats. */
    public List<String> scrapbookPages(List<String> diary) {
        List<String> pages = new ArrayList<>();
        long met = life.metDay();
        long days = met < 0 ? 0 : today() - met;
        pages.add("\n   ♥ Our Story ♥\n\n" + gf.getDisplayNameForChat() + " & " + gf.getOwnerName() + "\n\nTogether for " + days + " days" + (met >= 0 ? "\nsince " + GameCalendar.format(met) : "")
            + (married ? "\n\nMarried " + GameCalendar.format(wedDay) + " 💍" : life.isEngaged() ? "\n\nEngaged! 💍" : "") + "\n\nHome: " + LEVEL_NAMES[homeLevel] + (petName.isEmpty() ? "" : "\nPet: " + petName));
        StringBuilder sb = new StringBuilder("📸 Our Photos\n\n");
        if (photos.isEmpty()) sb.append("No photos yet~ Take some with the Camera! (Sneak to take a selfie.)");
        for (String p : photos) {
            if (sb.length() + p.length() > 230) {
                pages.add(sb.toString());
                sb.setLength(0);
                sb.append("📸 (more photos)\n\n");
            }
            sb.append("• ").append(p).append('\n');
        }
        pages.add(sb.toString());
        sb.setLength(0);
        sb.append("✨ Highlights\n\n");
        for (String e : diary) {
            String l = e.toLowerCase(java.util.Locale.ROOT);
            if (!(l.contains("first") || l.contains("date") || l.contains("married") || l.contains("engaged") || l.contains("anniversary") || l.contains("souvenir")
                || l.contains("painted") || l.contains("adopted") || l.contains("proposed") || l.contains("birthday") || l.contains("christmas"))) continue;
            if (sb.length() + e.length() > 230) {
                pages.add(sb.toString());
                sb.setLength(0);
                sb.append("✨ (more highlights)\n\n");
            }
            sb.append(e).append("\n\n");
        }
        pages.add(sb.toString());
        pages.add("💕 By the numbers\n\nHugs: " + counts.getOrDefault("hug", 0) + "\nKisses: " + counts.getOrDefault("kiss", 0) + "\nDates: " + counts.getOrDefault("date", 0)
            + "\nCuddles: " + counts.getOrDefault("cuddle", 0) + "\nPhotos: " + photos.size() + "\nTo-dos done: " + counts.getOrDefault("todos", 0)
            + "\nPlaces explored: " + biomes.size() + "\nTimes she saved your stuff: " + counts.getOrDefault("rescues", 0));
        return pages;
    }

    // ================================================================ every second

    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (gf.tickCount % 100 == 0) {
            announceMood(owner, dist);
            souvenirs(level, owner, dist);
            seasons(owner, dist);
            morning(owner, dist);
            jokeLine(dist);
        }
        weather(level, owner, dist);
        if (gf.tickCount % 200 == 0) {
            nightTalk(level, owner, dist);
            todoTick(owner, dist);
            petTick(level, owner, dist);
            invites(level, owner, dist);
            obsessed(dist);
            shelveSouvenirs(level);
            piggyBank(level, owner, dist);
            homeTick(level, owner, dist);
        }
        if (gf.tickCount % 1200 == 0) decorate(level, dist);
        if (gf.tickCount % 6000 == 0) {
            houseLevel(level, owner, dist);
            friendVisit(level, owner, dist);
        }
        shower(level, dist);
        dancing(level, owner, dist);
        // fishing dates: see Cozy (she brings her own rod now)
    }

    // ================================================================ souvenirs

    private static Item souvenirFor(String biome) {
        if (biome.contains("cherry")) return Items.PINK_PETALS;
        if (biome.contains("desert")) return Items.CACTUS;
        if (biome.contains("snow") || biome.contains("frozen") || biome.contains("ice")) return Items.SNOWBALL;
        if (biome.contains("jungle") || biome.contains("bamboo")) return Items.COCOA_BEANS;
        if (biome.contains("beach") || biome.contains("ocean")) return Items.NAUTILUS_SHELL;
        if (biome.contains("swamp")) return Items.LILY_PAD;
        if (biome.contains("mushroom")) return Items.RED_MUSHROOM;
        if (biome.contains("badlands")) return Items.TERRACOTTA;
        if (biome.contains("savanna")) return Items.ACACIA_SAPLING;
        if (biome.contains("taiga")) return Items.SWEET_BERRIES;
        if (biome.contains("flower")) return Items.OXEYE_DAISY;
        if (biome.contains("dark_forest")) return Items.BROWN_MUSHROOM;
        if (biome.contains("birch")) return Items.BIRCH_SAPLING;
        if (biome.contains("meadow")) return Items.CORNFLOWER;
        if (biome.contains("peak") || biome.contains("slopes") || biome.contains("hills")) return Items.AMETHYST_SHARD;
        if (biome.contains("nether") || biome.contains("crimson") || biome.contains("warped") || biome.contains("basalt") || biome.contains("soul")) return Items.QUARTZ;
        if (biome.contains("end")) return Items.CHORUS_FRUIT;
        if (biome.contains("lush")) return Items.GLOW_BERRIES;
        if (biome.contains("deep_dark")) return Items.SCULK;
        if (biome.contains("river")) return Items.KELP;
        return Items.POPPY;
    }

    private static String pretty(String biome) {
        String[] w = biome.replace("minecraft:", "").split("_");
        StringBuilder sb = new StringBuilder();
        for (String s : w) if (!s.isEmpty()) sb.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1)).append(' ');
        return sb.toString().trim();
    }

    private void souvenirs(ServerLevel level, ServerPlayer owner, double dist) {
        if (dist > 24 * 24 || owner.level() != gf.level()) return;
        String biome = level.getBiome(owner.blockPosition()).getRegisteredName().replace("minecraft:", "");
        if (biome.isEmpty() || biomes.contains(biome)) return;
        boolean first = biomes.isEmpty();
        biomes.add(biome);
        if (first) return; // the place you met doesn't count
        ItemStack s = new ItemStack(souvenirFor(biome));
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Souvenir: " + pretty(biome) + " ♥"));
        souvenirsToShelve.add(biome);
        if (!gf.keepItem(s)) souvenirsToShelve.remove(biome);
        gf.say(gf.pick("Ooh, our first time in " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(pretty(biome)) + "! *picks up a souvenir* I'm keeping this~",
            "New place! *pockets a little keepsake* For our shelf at home ♥", "*gasps* " + pretty(biome) + "! I'm taking something to remember this by."));
        life.diary("We explored " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(pretty(biome)) + " together for the first time. I kept a souvenir!");
    }

    /** At home, she puts souvenirs on the vanilla shelves. */
    private void shelveSouvenirs(ServerLevel level) {
        if (souvenirsToShelve.isEmpty() || gf.isFollowingOwner()) return;
        BlockPos shelf = SceneActions.find(level, gf.blockPosition(), 16, st -> st.getBlock() instanceof net.minecraft.world.level.block.ShelfBlock);
        if (shelf == null || !(level.getBlockEntity(shelf) instanceof Container c)) return;
        var pockets = gf.getStorage();
        for (int i = 0; i < pockets.getContainerSize(); i++) {
            ItemStack s = pockets.getItem(i);
            if (s.isEmpty() || !s.getHoverName().getString().startsWith("Souvenir:")) continue;
            for (int j = 0; j < c.getContainerSize(); j++) {
                if (c.getItem(j).isEmpty()) {
                    c.setItem(j, s.split(1));
                    c.setChanged();
                    pockets.setChanged();
                    souvenirsToShelve.remove(0);
                    gf.getNavigation().moveTo(shelf.getX() + 0.5, shelf.getY(), shelf.getZ() + 0.5, 0.9);
                    return;
                }
            }
            return;
        }
        souvenirsToShelve.clear();
    }

    // ================================================================ inside jokes

    /** Called when the owner dies: she remembers how. */
    public void onOwnerDied(String how) {
        String joke = switch (how) {
            case "lava" -> "lava";
            case "inFire", "onFire", "fire" -> "fire";
            case "fall" -> "fall";
            case "drown" -> "drown";
            case "explosion", "explosion.player", "creeper" -> "creeper";
            case "starve" -> "starve";
            case "cactus" -> "cactus";
            case "outOfWorld" -> "void";
            case "sweetBerryBush" -> "berries";
            default -> "mob";
        };
        if (!jokes.contains(joke)) jokes.add(joke);
        life.diary(switch (joke) {
            case "lava" -> "He fell in LAVA today. I screamed. Never again.";
            case "creeper" -> "A creeper got him. I'm going to fight every creeper personally.";
            case "fall" -> "He fell off something really high. My heart stopped.";
            default -> "He died today and came back. Please stop scaring me like that.";
        });
        gf.say(gf.pick("NO NO NO— *runs to where you respawn* Don't you EVER do that to me again!!", "*clings to you* I thought I lost you... dummy. Big dummy."));
    }

    private void jokeLine(double dist) {
        if (jokes.isEmpty() || dist > 8 * 8 || gf.isInInteraction() || gf.getRandom().nextInt(70) != 0) return;
        String j = jokes.get(gf.getRandom().nextInt(jokes.size()));
        gf.say(switch (j) {
            case "lava" -> gf.pick("Remember when you fell in lava? *snorts* I'm still mad. And also laughing.", "Careful near the lava, " + life.petName() + ". We both know your track record.");
            case "creeper" -> gf.pick("Every time I hear a hiss I think of you getting blown up. *giggles* Sorry. Not sorry.", "Me vs creepers: personal. Because of what they did to you.");
            case "fall" -> gf.pick("Maybe use the stairs this time? Hehe, remember the fall?", "You and heights. Name a worse duo.");
            case "drown" -> "Breathe, " + life.petName() + ". Remember the swimming incident? Bubbles. Exist. Watch them.";
            case "starve" -> "Did you eat today? Because last time you forgot... and, well. *pats your tummy*";
            case "cactus" -> "Hug me, not cacti. We've discussed this.";
            case "void" -> "Remember when you fell out of the world?? HOW?";
            case "berries" -> "Death by berry bush. Of all the ways. *wheezes*";
            case "fire" -> "Stop, drop, and roll, " + life.petName() + ". We practiced this!";
            default -> "You fought a mob and lost. I'm leveling up just to protect you.";
        });
    }

    // ================================================================ seasons and holidays

    private void seasons(ServerPlayer owner, double dist) {
        long d = today();
        if (d == lastSeasonDay || dist > 12 * 12 || gf.isInInteraction()) return;
        lastSeasonDay = d;
        String h = GameCalendar.holiday(d);
        if (h != null) {
            switch (h) {
                case "Valentine's Day" -> {
                    ItemStack choc = new ItemStack(Items.COOKIE, 6);
                    choc.set(DataComponents.CUSTOM_NAME, Component.literal("Valentine Chocolates ♥"));
                    gf.giveToOwner(choc);
                    gf.say("Happy Valentine's Day, " + life.petName() + "!! *hands you chocolates* Be mine? ...you already are. Be mine MORE.");
                    life.affectionAuto(owner, "kiss");
                }
                case "Halloween" -> {
                    ItemStack candy = new ItemStack(Items.COOKIE, 4);
                    candy.set(DataComponents.CUSTOM_NAME, Component.literal("Halloween Candy"));
                    gf.giveToOwner(candy);
                    gf.say("Trick or treat! *hands you candy* ...the trick is I'm keeping you forever. Boo~ ♥ (Sew me a witch costume?)");
                }
                case "Cozy Feast" -> {
                    gf.giveToOwner(new ItemStack(Items.PUMPKIN_PIE, 2));
                    gf.say("Happy Cozy Feast! I'm thankful for... you. Mostly you. Also pie.");
                }
                case "New Year's Day" -> gf.say("Happy New Year, " + life.petName() + "! New year, same us. Best combo.");
                case "New Year's Eve" -> gf.say("It's New Year's Eve~ I want my midnight kiss. Don't forget!");
                case "April Fools'" -> gf.say("I'm breaking up with you. ...APRIL FOOLS! *tackle hugs you* Never ever ever.");
                case "Christmas Eve" -> gf.say("It's Christmas Eve!! Check under the tree tomorrow~ no peeking!");
                case "Christmas" -> gf.say("MERRY CHRISTMAS!!! *jumps on you* Presents! Under the tree! Go go go!");
                default -> {
                }
            }
            life.diary(h + " with my favorite person ♥");
            return;
        }
        if (GameCalendar.dayOfMonth(d) != 1) return;
        gf.say(switch (GameCalendar.season(d)) {
            case "Spring" -> gf.pick("Spring is here! Flowers everywhere~ I'm going to pick you a whole bouquet.", "Everything's blooming... kind of like my love for you. Too cheesy? Too bad.");
            case "Summer" -> gf.pick("Summer!! Beach days, swim dates, staying up late~", "It's so warm... let's go swimming! I'll wear the cute swimsuit.");
            case "Fall" -> gf.pick("Fall is here~ pumpkin everything. Cozy sweaters. Leaf piles. You.", "The leaves are changing! Let's go on a walk and jump in the piles.");
            default -> gf.pick("Winter! Hot cocoa, blankets, and cuddles by the fire. Mandatory.", "It's cold... you know what that means. Cuddle season.");
        });
    }

    // ================================================================ she asks you to do things together

    private long lastInviteDay = -1;
    private int invitesToday;

    private void invites(ServerLevel level, ServerPlayer owner, double dist) {
        if (dist > 10 * 10 || gf.isInInteraction() || gf.asks().busy() || life.argument() != null || gf.getRandom().nextInt(20) != 0) return;
        long d = today();
        if (d != lastInviteDay) {
            lastInviteDay = d;
            invitesToday = 0;
        }
        if (invitesToday >= 3) return;
        long t = level.getOverworldClockTime() % 24000;
        boolean evening = t > 12000 && t < 18000;
        String id = null, q = null;
        if (evening && find(level, 12, "fireplace") != null && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) {
            id = "fireplace_cuddle";
            q = gf.pick("Cuddle by the fire with me? I'll bring the blanket~", "It's getting cold... sit by the fireplace with me?");
        } else if (evening && SceneActions.find(level, owner.blockPosition(), 10, st -> st.getBlock() instanceof com.beckytidus.girlfriendmod.block.TvBlock) != null && gf.getRandom().nextBoolean()) {
            id = "movie_night";
            q = gf.pick("Movie night? I'll make popcorn!", "Wanna watch something with me on the couch?");
        } else if (dayMood().equals("playful") && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) {
            id = "pillow_fight";
            q = gf.pick("*grabs a pillow* ...pillow fight? Pleeease?", "I challenge you to a PILLOW FIGHT. Accept?");
        } else if (find(level, 10, "game_table") != null && gf.getRandom().nextInt(3) == 0) {
            id = "board_game";
            q = "Wanna play a board game with me? Loser does the dishes~";
        } else if (find(level, 10, "stove") != null && t > 10000 && t < 12500) {
            id = "cook_together";
            q = "Help me cook dinner? I'll teach you my secret recipe~";
        }
        if (id == null) return;
        String which = id;
        invitesToday++;
        gf.ask(q, () -> life.affection(owner, which), () -> gf.say(gf.pick("Okay~ maybe later!", "Aww. Another time then!", "*pouts* Fine~")));
    }

    // ================================================================ obsessed (very devoted) lines

    private static final String[] OBSESSED = {
        "I counted the minutes you were gone. Forty-seven. Don't ask why I know that.",
        "Every version of my future has you in it. Every single one.",
        "I sleep on your side of the bed when you're gone. It smells like you.",
        "Sometimes I just watch you and think... mine. All mine.",
        "You're the first thing I think about in the morning and the last thing at night. And all the things in between.",
        "I wrote your name in my notebook a hundred times today. Okay, two hundred.",
        "If you ever left I'd follow you. Across every biome. Through the Nether. Anywhere.",
        "I love you so much it's actually a little embarrassing. I don't care.",
        "Do you know how lucky you are? ...No, how lucky I am. I'm the lucky one.",
        "I could listen to your footsteps all day. I know them by heart now.",
        "You're my favorite person. My favorite sound. My favorite everything.",
        "I practiced saying 'I love you' in the mirror so it'd sound perfect. It never sounds as good as feeling it.",
        "Hold my hand. Not for any reason. I just need to be touching you.",
        "Even when I'm mad at you I'm still completely in love with you. It's very annoying.",
        "I keep every flower you've ever given me. Even the ones that dried up.",
        "Promise you'll always come home to me? Pinky promise. Pinky promises are binding.",
        "When you smile at me I forget what I was saying. What was I saying? ...Hi.",
        "I'd pick you. In every life. Every world seed. Every time.",
        "You're stuck with me forever. That's not a question, it's a fact~",
        "I get jealous of the sun for getting to look at you all day.",
        "I made a list of everything I love about you. It's 47 pages. I'm still writing.",
        "Can I tell you a secret? I fall in love with you a little more every time you say my name.",
        "My heart does a little flip every time you walk in. Every. Single. Time.",
        "I don't need anything else. Not diamonds, not anything. Just you, right here.",
        "*stares at you* ...sorry. You're just really nice to look at.",
        "I think about our future all the time. The house, the garden, growing old together.",
        "Nobody will ever love you as much as I do. I made sure of it~",
        "Your voice is my favorite song.",
        "I'm not clingy. I'm just... *wraps around your arm* ...okay I'm clingy.",
        "You're mine and I'm yours. That's the whole rule. The only rule."
    };

    private void obsessed(double dist) {
        if (dist > 6 * 6 || gf.isInInteraction() || !gf.getRelationshipTier().atLeast(RelationshipTier.PARTNER) || gf.getRandom().nextInt(9) != 0) return;
        gf.say(OBSESSED[gf.getRandom().nextInt(OBSESSED.length)]);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
    }

    public static String obsessedText(net.minecraft.util.RandomSource r) {
        return OBSESSED[r.nextInt(OBSESSED.length)];
    }

    // ================================================================ morning routine

    private boolean ownerWasSleeping;
    private long lastLazyDay = -1;
    private boolean ownerWasHome;

    private void morning(ServerPlayer owner, double dist) {
        boolean sleeping = owner.isSleeping();
        long t = gf.level().getOverworldClockTime() % 24000;
        if (ownerWasSleeping && !sleeping && GameCalendar.dayOfWeek(today()) == 6 && today() != lastLazyDay && dist < 6 * 6) {
            lastLazyDay = today();
            gf.ask(gf.pick("*grabs your arm* Nooo, it's Sunday~ stay in bed with me a little longer? Pleeease?", "Lazy Sunday... five more minutes? Or fifty?"),
                () -> {
                    gf.say(gf.pick("Yay~ *pulls the blanket over both of you* Best day of the week.", "*snuggles in* Mmm. No getting up until noon."));
                    life.affection(owner, "bed_cuddle");
                },
                () -> gf.say(gf.pick("Fiiine. *flops back onto the pillow* I'm staying here. Bring me breakfast~", "Boooo. Okay. But tonight we sleep in!")));
        }
        if (ownerWasSleeping && !sleeping || (t < 2000 && dist < 16 * 16)) {
            long d = today();
            if (d != lastBreakfastDay && dist < 24 * 24) {
                lastBreakfastDay = d;
                ItemStack[] menu = {named(Items.BREAD, 2, "Fluffy Pancakes ♥"), named(Items.COOKED_PORKCHOP, 2, "Bacon & Eggs ♥"), named(Items.SWEET_BERRIES, 8, "Fruit Bowl ♥"),
                    named(Items.BAKED_POTATO, 3, "Hash Browns ♥"), named(Items.HONEY_BOTTLE, 1, "Coffee, Just How You Like It ♥")};
                gf.giveToOwner(menu[gf.getRandom().nextInt(menu.length)]);
                if (gf.getRandom().nextBoolean()) gf.giveToOwner(named(Items.HONEY_BOTTLE, 1, "Coffee ♥"));
                gf.say(gf.pick("Good morning, sleepyhead~ I made breakfast! *hands you a plate*", "Rise and shine! Breakfast is ready ♥ Eat it while it's warm!",
                    "*sets down a tray* Breakfast in bed... well, near bed. Close enough~"));
            }
        }
        ownerWasSleeping = sleeping;
        // kiss goodbye when you head out (she's staying home)
        boolean home = dist < 10 * 10;
        if (ownerWasHome && !home && dist < 22 * 22 && !gf.isFollowingOwner() && !gf.isInInteraction() && t > 500 && t < 12000) {
            gf.say(gf.pick("Bye-bye! Be safe! *blows you a kiss* 😘", "Come home soon, okay? I'll miss you! *waves*", "Wait— *runs up and kisses your cheek* Okay, NOW you can go. Love you!"));
            gf.triggerEmote(Emotes.WAVE, 40);
        }
        ownerWasHome = home;
    }

    private static ItemStack named(Item item, int n, String name) {
        ItemStack s = new ItemStack(item, n);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return s;
    }

    // ================================================================ shower / bath (evening)

    private BlockPos showerPos;
    private int showerTicks;

    private void shower(ServerLevel level, double dist) {
        if (showerPos != null) {
            showerTicks -= 20;
            if (gf.isFollowingOwner() || gf.isInInteraction() || showerTicks <= 0) {
                if (showerTicks <= 0 && dist < 24 * 24)
                    gf.say(gf.pick("*comes out in a towel* Oh! Don't look~ ...okay, you can look a little.", "*towel on, hair dripping* All clean~ smell me!"));
                showerPos = null;
                return;
            }
            double d = gf.distanceToSqr(showerPos.getX() + 0.5, showerPos.getY(), showerPos.getZ() + 0.5);
            if (d > 1.5 * 1.5) {
                gf.getNavigation().moveTo(showerPos.getX() + 0.5, showerPos.getY(), showerPos.getZ() + 0.5, 0.9);
            } else {
                gf.getNavigation().stop();
                level.sendParticles(ParticleTypes.WHITE_SMOKE, showerPos.getX() + 0.5, showerPos.getY() + 1.6, showerPos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.01);
                if (gf.getRandom().nextInt(3) == 0)
                    level.sendParticles(ParticleTypes.NOTE, gf.getX(), gf.getY() + 2.2, gf.getZ(), 1, 0.2, 0.1, 0.2, gf.getRandom().nextDouble());
                if (gf.getRandom().nextInt(6) == 0) level.playSound(null, showerPos, SoundEvents.WEATHER_RAIN, SoundSource.BLOCKS, 0.25f, 1.6f);
                if (dist < 20 * 20 && gf.getRandom().nextInt(10) == 0)
                    gf.say(gf.pick("♪ La la laaa~ ♪ *singing in the shower*", "♪ You are my sunshine, my only sunshine~ ♪", "*humming* ♪ mm-hmm-hmm~ ♪", "Don't come in!! ...unless you bring a towel. Hehe."));
            }
            return;
        }
        long t = level.getOverworldClockTime() % 24000;
        if (t < 11500 || t > 13000 || today() == lastShowerDay || gf.isFollowingOwner() || gf.isSitting() || gf.isInInteraction()) return;
        BlockPos p = find(level, 16, "shower");
        if (p == null) p = find(level, 16, "bathtub");
        if (p == null) p = find(level, 16, "hot_tub");
        if (p == null) return;
        lastShowerDay = today();
        showerPos = p;
        showerTicks = 400;
        gf.wearTemporarily("towel:FFFFFF:F7C6DA:solid", 1400);
        if (dist < 24 * 24) gf.say(gf.pick("I'm gonna go take a bath~ no peeking!", "Shower time! Be right back ♥"));
    }

    // ================================================================ dancing (jukebox)

    private BlockPos jukebox;
    private int danceTicks;
    private boolean askedToDance;

    private void dancing(ServerLevel level, ServerPlayer owner, double dist) {
        if (gf.tickCount % 60 != 0 || gf.isInInteraction() || gf.isPassenger()) return;
        BlockPos j = SceneActions.find(level, gf.blockPosition(), 12, st -> st.getBlock() instanceof net.minecraft.world.level.block.JukeboxBlock
            && st.getValue(net.minecraft.world.level.block.JukeboxBlock.HAS_RECORD));
        if (j == null) {
            jukebox = null;
            askedToDance = false;
            danceTicks = 0;
            return;
        }
        if (jukebox == null) gf.say(gf.pick("Ooh! I love this song! ♪", "*starts bouncing* Music!!", "♪ This one's our song~ ♪"));
        jukebox = j;
        danceTicks += 60;
        gf.triggerEmote(Emotes.DANCE, 60);
        level.sendParticles(ParticleTypes.NOTE, gf.getX(), gf.getY() + 2.2, gf.getZ(), 1, 0.2, 0.1, 0.2, gf.getRandom().nextDouble());
        if (!askedToDance && danceTicks > 240 && dist < 5 * 5 && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) {
            askedToDance = true;
            gf.ask(gf.pick("Dance with me? *holds out her hands*", "Will you slow dance with me, " + life.petName() + "?"),
                () -> life.affection(owner, "slow_dance"), () -> gf.say(gf.pick("Aww... I'll dance by myself then! *twirls*", "Next song then! You promised~")));
        }
    }

    // ================================================================ fishing dates

    private int ownerFishTicks, herFish, yourFish, nextCatch, lastOwnerFishCount;
    private boolean fishingWithYou;

    /** Called by LifeEvents when you catch a fish. */
    public void onYouCaught() {
        if (fishingWithYou) yourFish++;
    }

    private void fishing(ServerPlayer owner, double dist) {
        boolean fishing = owner.fishing != null && dist < 10 * 10 && gf.isFollowingOwner() && !gf.isInInteraction();
        ownerFishTicks = fishing ? ownerFishTicks + 20 : Math.max(0, ownerFishTicks - 20);
        if (!fishingWithYou && ownerFishTicks >= 200) {
            fishingWithYou = true;
            herFish = 0;
            yourFish = 0;
            nextCatch = 300 + gf.getRandom().nextInt(400);
            gf.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
            gf.say(gf.pick("Fishing date! *sits next to you with her own rod* Bet I catch more than you~", "Ooh, a fishing competition! Loser makes dinner!"));
            return;
        }
        if (!fishingWithYou) return;
        if (ownerFishTicks == 0) {
            fishingWithYou = false;
            gf.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            gf.say(herFish > yourFish ? "Final score: me " + herFish + ", you " + yourFish + ". I WIN! You're making dinner~"
                : herFish < yourFish ? "You won " + yourFish + " to " + herFish + "... rematch tomorrow. I demand it."
                : "A tie! " + herFish + " each. We're both winners. Obviously.");
            life.diary("Fishing date: me " + herFish + ", him " + yourFish + ".");
            return;
        }
        gf.getLookControl().setLookAt(owner.fishing.getX(), owner.fishing.getY(), owner.fishing.getZ());
        nextCatch -= 20;
        if (nextCatch > 0) return;
        nextCatch = 300 + gf.getRandom().nextInt(500);
        int roll = gf.getRandom().nextInt(100);
        ItemStack fish;
        String line;
        if (roll < 50) { fish = new ItemStack(Items.COD); line = "Got one! A cod~"; }
        else if (roll < 75) { fish = new ItemStack(Items.SALMON); line = "SALMON! Look how big!"; }
        else if (roll < 85) { fish = new ItemStack(Items.TROPICAL_FISH); line = "Ooh, a pretty one! It's so colorful~"; }
        else if (roll < 93) { fish = named(Items.LEATHER_BOOTS, 1, "Somebody's Old Boot"); line = "...it's a boot. *holds it up* It's for you."; }
        else if (roll < 98) { fish = new ItemStack(Items.PUFFERFISH); line = "AH! It's puffy! Take it take it take it!"; }
        else { fish = new ItemStack(Items.NAUTILUS_SHELL); line = "Treasure!! A shell! For you~ ♥"; }
        if (roll < 85 || roll >= 98) herFish++;
        gf.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SPLASH, owner.fishing.getX(), owner.fishing.getY() + 0.2, owner.fishing.getZ(), 10, 0.4, 0.1, 0.4, 0.1);
        if (roll >= 85 && roll < 93 || roll >= 98) gf.giveToOwner(fish);
        else gf.keepItem(fish);
        gf.say(line + " (her " + herFish + " - you " + yourFish + ")");
    }

    // ================================================================ paintings (easel)

    /** She painted something: a real picture (a locked map) to hang in an item frame. */
    public ItemStack paint(ServerLevel level) {
        String[] titles = {"Sunset Over Our Home", "Starry Night For Two", "Flower Field", "My Heart", "Us ♥", "The Ocean", "A Kiss For You 💋", "One Red Rose",
            "Under the Moon", "Candlelit, Just Us", "Waiting For You (Self-Portrait)", "Our Love Lock", "Kiss Me in the Rain", "Petals on Our Bed"};
        int kind = gf.getRandom().nextInt(titles.length);
        if (kind == 5) kind = 14; // the ocean is the default case
        byte[] px = PaintingArt.paint(kind, gf.getRandom());
        ServerLevel overworld = level.getServer().overworld();
        net.minecraft.world.level.saveddata.maps.MapId id = overworld.getFreeMapId();
        var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createForClient((byte) 0, true, level.dimension());
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) data.setColor(x, y, px[x + y * 128]);
        overworld.setMapData(id, data);
        data.setDirty();
        ItemStack art = new ItemStack(Items.FILLED_MAP);
        art.set(DataComponents.MAP_ID, id);
        art.set(DataComponents.CUSTOM_NAME, Component.literal("\"" + titles[kind == 14 ? 5 : kind] + "\" by " + gf.getDisplayNameForChat()));
        return art;
    }

    /** From the easel hobby: once a day, she finishes a painting and gives it to you. */
    public void finishPainting(ServerLevel level, ServerPlayer owner, double dist) {
        if (today() == lastPaintDay) return;
        lastPaintDay = today();
        ItemStack art = paint(level);
        String title = art.getHoverName().getString();
        if (dist < 16 * 16) {
            gf.giveToOwner(art);
            gf.say(gf.pick("*turns the easel around* Ta-da! I painted this for you~ Hang it up somewhere?", "I finished it! " + title + ". Do you like it? Be honest. Actually, say yes."));
        } else {
            gf.keepItem(art);
            PhoneServer.textFromHer(owner, gf, "I painted something for you 🎨 come home and see!");
        }
        life.diary("I painted " + title + ". I think it's my best one yet.");
    }

    public boolean paintedToday() {
        return today() == lastPaintDay;
    }

    /**
     * One painting session at the easel: the canvas goes blank -> sketch -> half painted -> finished, one step a day.
     * On the last step she gives you the painting. A finished canvas is taken down and a new one started next time.
     */
    public void paintSession(ServerLevel level, ServerPlayer owner, BlockPos easel, double dist) {
        if (today() == lastPaintDay) return;
        lastPaintDay = today();
        BlockState st = level.getBlockState(easel);
        if (!(st.getBlock() instanceof com.beckytidus.girlfriendmod.block.EaselBlock)) return;
        int stage = st.getValue(com.beckytidus.girlfriendmod.block.EaselBlock.STAGE);
        if (stage >= 3) stage = 0; // a fresh canvas
        stage++;
        level.setBlock(easel, st.setValue(com.beckytidus.girlfriendmod.block.EaselBlock.STAGE, stage), 3);
        if (stage < 3) {
            if (dist < 16 * 16) gf.say(stage == 1
                ? gf.pick("*steps back* The sketch is done! Tomorrow I'll start the colours~", "Okay, the outline's ready. It's going to be so pretty...")
                : gf.pick("Half done! *wipes paint off her cheek* ...is there paint on my face?", "The sky's painted! One more day and it's finished~"));
            return;
        }
        ItemStack art = paint(level);
        String title = art.getHoverName().getString();
        if (dist < 16 * 16) {
            gf.giveToOwner(art);
            gf.say(gf.pick("*turns the easel around* Ta-da! It's finished! I painted this for you~ Hang it up somewhere?", "I finished it! " + title + ". Three whole days... do you like it? Say yes."));
        } else {
            gf.keepItem(art);
            PhoneServer.textFromHer(owner, gf, "I finished my painting 🎨 come home and see!!");
        }
        life.diary("I painted " + title + ". I think it's my best one yet.");
    }

    // ================================================================ wedding

    public boolean isMarried() {
        return married;
    }

    public long wedDay() {
        return married ? wedDay : -1;
    }

    public void wed(ServerPlayer owner) {
        if (married) return;
        married = true;
        wedDay = today();
        gf.addAffection(40);
        gf.addRelationship(15);
        gf.setMoodLevel(100);
        life.diary("WE GOT MARRIED. I'm his wife. I'm someone's WIFE. Best. Day. Ever. 💍👰");
        life.bigDays().afterWedding(owner);
        if (gf.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, gf.getX(), gf.getY() + 2.5, gf.getZ(), 80, 1.5, 1.0, 1.5, 0.02);
            sl.sendParticles(ParticleTypes.FIREWORK, gf.getX(), gf.getY() + 3, gf.getZ(), 80, 1, 1, 1, 0.2);
            sl.playSound(null, gf.getX(), gf.getY(), gf.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 1f, 1f);
            sl.playSound(null, gf.getX(), gf.getY(), gf.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 1f, 1.2f);
        }
    }

    // ================================================================ house level and her wishlist (main home)

    private static final int[] LEVEL_AT = {0, 5, 12, 22, 35};
    public static final String[] LEVEL_NAMES = {"Empty House", "Cozy Nest", "Love Nest", "Dream Home", "Palace"};
    /** key|display|reason|level */
    private static final String[][] WISH_POOL = {
        {"bed", "a bed for two", "I want to fall asleep next to you every night~", "0"},
        {"couch", "a couch", "Somewhere to cuddle! Essential!", "0"},
        {"dinner_table", "a dinner table", "So we can have real dinners together ♥", "0"},
        {"fridge", "a fridge", "I'll keep it stocked with your favorites.", "0"},
        {"light", "some lights", "It's so dark in here... a lamp? Lanterns? Fairy lights?", "0"},
        {"rug", "a rug", "My feet get cold on the floor~", "1"},
        {"plushie", "a teddy bear", "Something to hug while you're gone.", "1"},
        {"flower_pot", "flower pots", "Flowers by the window! I want to wake up to something pretty.", "1"},
        {"bookshelf", "a bookshelf", "So I can read while you're out mining~", "1"},
        {"curtains", "curtains", "For privacy. ...for reasons. *blushes*", "1"},
        {"mirror", "a mirror", "How else will I check my outfit?!", "1"},
        {"fireplace", "a fireplace", "Cozy nights by the fire... please?", "2"},
        {"bath", "a bathtub or shower", "I need bubble baths in my life.", "2"},
        {"vanity", "a vanity", "Somewhere to do my makeup~", "2"},
        {"fairy_lights", "fairy lights", "Twinkly lights make everything romantic.", "2"},
        {"porch_swing", "a porch swing", "Swinging together at sunset... dreamy.", "2"},
        {"farm", "a garden", "I want to grow flowers and veggies with you!", "2"},
        {"hot_tub", "a hot tub", "A hot tub... for us. Obviously.", "3"},
        {"gaming", "a gaming setup", "Player two wants a chair!", "3"},
        {"hammock", "a hammock", "Lazy afternoons in a hammock with you~", "3"},
        {"piano", "a piano", "I'll play you songs. Romantic ones.", "3"},
        {"sunroof", "a sunroof garden", "Plants that grow super fast! Science!", "3"},
        {"grill", "a patio with a grill", "BBQ dates in the backyard~", "3"},
        {"wedding_arch", "a wedding arch", "...no reason. Just... for decoration. *coughs*", "4"},
        {"pool_table", "a pool table", "I'm going to beat you at pool.", "4"},
        {"library", "a big library", "Lots and lots of books. A whole wall!", "4"},
        {"telescope", "a balcony with a telescope", "To look at the stars with you every night.", "4"},
        {"easel", "an easel", "I want to paint pictures for our walls!", "2"},
        {"piggy_bank", "a piggy bank", "Let's save up together~", "1"},
        {"calendar", "a calendar", "So we never forget our special days.", "1"},
    };

    private static String wishKey(BlockState st) {
        var key = BuiltInRegistries.BLOCK.getKey(st.getBlock());
        String p = key.getPath();
        if (key.getNamespace().equals("girlfriend-mod")) {
            if (p.equals("double_bed")) return "bed";
            if (p.equals("bathtub") || p.equals("shower")) return "bath";
            if (p.startsWith("gaming")) return "gaming";
            if (p.equals("bbq_grill") || p.equals("patio_set")) return "grill";
            if (p.equals("floor_lamp") || p.equals("ceiling_lamp") || p.equals("fairy_lights")) return p.equals("fairy_lights") ? "fairy_lights" : "light";
            if (p.equals("bookshelf_tall")) return "bookshelf";
            return p;
        }
        if (p.endsWith("_bed")) return "bed";
        if (p.contains("lantern") || p.contains("candle") || p.equals("glowstone") || p.equals("sea_lantern") || p.contains("froglight") || p.equals("torch") || p.equals("wall_torch")) return "light";
        if (p.endsWith("_carpet")) return "rug";
        if (p.startsWith("potted_") || p.equals("flower_pot")) return "flower_pot";
        if (p.equals("bookshelf") || p.equals("chiseled_bookshelf")) return "bookshelf";
        if (p.equals("farmland")) return "farm";
        if (p.equals("jukebox")) return "jukebox";
        if (p.endsWith("_banner")) return "banner";
        if (p.endsWith("_shelf")) return "shelf";
        if (p.equals("lectern")) return "lectern";
        if (p.equals("decorated_pot")) return "decorated_pot";
        if (p.equals("bell")) return "bell";
        return null;
    }

    private Set<Long> mainHomeColumns() {
        Home main = mainHome();
        if (main != null) return main.columns;
        return gf.hasZone() ? gf.getZone() : null;
    }

    private void houseLevel(ServerLevel level, ServerPlayer owner, double dist) {
        Set<Long> cols = mainHomeColumns();
        if (cols == null || cols.isEmpty()) return;
        Map<String, Integer> kinds = new HashMap<>();
        int baseY = gf.getBlockY();
        int scanned = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (long c : cols) {
            if (++scanned > 2500) break;
            BlockPos col = BlockPos.of(c);
            for (int y = baseY - 6; y <= baseY + 12; y++) {
                p.set(col.getX(), y, col.getZ());
                if (!level.isLoaded(p)) break;
                BlockState st = level.getBlockState(p);
                if (st.isAir()) continue;
                String k = wishKey(st);
                if (k != null) kinds.merge(k, 1, Integer::sum);
            }
        }
        if (kinds.containsKey("light") && kinds.get("light") < 3) kinds.remove("light");
        if (kinds.containsKey("bookshelf") && kinds.get("bookshelf") >= 12) kinds.put("library", 1);
        // wishes come true
        for (String w : new ArrayList<>(wishes)) {
            if (!kinds.containsKey(w)) continue;
            wishes.remove(w);
            String[] def = wishDef(w);
            gf.addAffection(5);
            gf.setMoodLevel(gf.getMoodLevel() + 15);
            if (dist < 24 * 24) {
                gf.say(gf.pick("*gasps* You got " + def[1] + "!! *jumps into your arms* You remembered!", "Is that... " + def[1] + "?! For me?! I love it. I love YOU.", "My wish came true~ " + def[1] + "! Thank you thank you thank you!", "You got me " + def[1] + "?! Good boy~ come here, I owe you SO many kisses."));
                life.affectionAuto(owner, "hug");
            } else PhoneServer.textFromHer(owner, gf, "YOU GOT " + def[1].toUpperCase(java.util.Locale.ROOT) + "?! 🥺💕 come home so I can hug you");
            life.diary("He got " + def[1] + " for our home. My wish came true!");
            nextWishDay = today() + 3;
        }
        int lvl = 0;
        for (int i = 0; i < LEVEL_AT.length; i++) if (kinds.size() >= LEVEL_AT[i]) lvl = i;
        if (lvl > homeLevel) {
            homeLevel = lvl;
            gf.say("Our home is a " + LEVEL_NAMES[lvl] + " now!!! *spins around the room* " + switch (lvl) {
                case 1 -> "It already feels like ours~";
                case 2 -> "I love coming home. Because you're here. And it's cute.";
                case 3 -> "It's a dream home. YOU made me a dream home.";
                default -> "It's a palace. And you're my king. Or queen. Royalty, anyway.";
            });
            gf.triggerEmote(Emotes.CHEER, 60);
            life.diary("Our home became a " + LEVEL_NAMES[lvl] + "!");
        }
        homeLevel = Math.max(homeLevel, lvl);
        // a new wish, slowly: one at a time, every few days, max 3
        long d = today();
        if (nextWishDay < 0) nextWishDay = d;
        if (wishes.size() < 3 && d >= nextWishDay) {
            List<String[]> pool = new ArrayList<>();
            for (String[] w : WISH_POOL) if (Integer.parseInt(w[3]) <= homeLevel && !kinds.containsKey(w[0]) && !wishes.contains(w[0])) pool.add(w);
            if (!pool.isEmpty()) {
                String[] w = pool.get(gf.getRandom().nextInt(pool.size()));
                wishes.add(w[0]);
                nextWishDay = d + 3;
                if (dist < 16 * 16) {
                    String key = w[0];
                    gf.ask("Hey " + life.petName() + "... could we maybe get " + w[1] + " for our home someday? " + w[2] + " No rush~",
                        () -> gf.say(gf.pick("Yay!! *hugs you* I can't wait~", "Really?! You're the best ♥")),
                        () -> {
                            wishes.remove(key);
                            nextWishDay = today() + 2;
                            gf.say(gf.pick("Okay, okay~ it was just a silly idea!", "No worries! Forget I asked~"));
                        });
                }
                else PhoneServer.textFromHer(owner, gf, "Random thought: " + w[1] + " for our house? 🥺 " + w[2]);
            }
        }
    }

    private static String[] wishDef(String key) {
        for (String[] w : WISH_POOL) if (w[0].equals(key)) return w;
        return new String[]{key, key, "", "0"};
    }

    public int homeLevel() {
        return homeLevel;
    }

    public List<String> wishList() {
        List<String> out = new ArrayList<>();
        for (String w : wishes) out.add(wishDef(w)[1]);
        return out;
    }

    /** "Not now" from her menu: swap out the oldest wish. */
    public void skipWish() {
        if (wishes.isEmpty()) return;
        wishes.remove(0);
        nextWishDay = today() + 1;
        gf.say(gf.pick("Okay, okay~ forget that one. I'll think of something else!", "No worries! It was just a silly idea anyway~"));
    }

    // ================================================================ piggy bank

    private void piggyBank(ServerLevel level, ServerPlayer owner, double dist) {
        if (gf.isZoneWorking()) wages += 10; // 10 per 10 seconds of work
        BlockPos bank = find(level, 24, "piggy_bank");
        if (bank == null || !(level.getBlockEntity(bank) instanceof StorageBlockEntity box)) return;
        if (wages >= 600) { // ~10 minutes of work = 1 emerald
            wages -= 600;
            box.add(new ItemStack(Items.EMERALD));
            level.playSound(null, bank, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.6f);
        }
        if (dist > 10 * 10 || gf.isInInteraction() || gf.getRandom().nextInt(40) != 0) return;
        int emeralds = 0;
        for (int i = 0; i < box.getContainerSize(); i++) if (box.getItem(i).is(Items.EMERALD)) emeralds += box.getItem(i).getCount();
        if (emeralds < 12) return;
        int take = 12;
        for (int i = 0; i < box.getContainerSize() && take > 0; i++) {
            ItemStack s = box.getItem(i);
            if (!s.is(Items.EMERALD)) continue;
            int n = Math.min(take, s.getCount());
            s.shrink(n);
            take -= n;
        }
        box.setChanged();
        ItemStack gift = life.boughtGift();
        gf.giveToOwner(gift);
        gf.say("I saved up and bought you something! *hands you " + gift.getHoverName().getString() + "* Don't ask how many emeralds. Okay, it was twelve.");
        life.diary("I emptied our piggy bank to buy him " + gift.getHoverName().getString() + ".");
    }

    // ================================================================ her friends (visits, jealousy)

    private int friendTalks;
    private long friendTalkDay = -1, nextVisitDay = -1;

    public void onTalkedToFriend(ServerPlayer player, GirlFriendEntity friend) {
        long d = today();
        if (d != friendTalkDay) {
            friendTalkDay = d;
            friendTalks = 0;
        }
        friendTalks++;
        String name = friend.getDisplayNameForChat();
        if (friendTalks == 2) gf.say(gf.pick("...you two are getting along, huh. *narrows eyes*", "Hey! I'm right here, you know~"));
        else if (friendTalks == 4) {
            gf.say("Okay, that's ENOUGH chatting with " + name + ". *grabs your arm* You're mine.");
            gf.triggerEmote(Emotes.POUT, 60);
            gf.setMoodLevel(gf.getMoodLevel() - 8);
        } else if (friendTalks >= 6 && life.argument() == null) {
            friendTalks = 0;
            life.startArgument("friends", player);
        }
    }

    public void onFriendLiked(ServerPlayer player, String name) {
        gf.setMoodLevel(gf.getMoodLevel() - 4);
        if (++friendTalks >= 7 && life.argument() == null) {
            friendTalks = 0;
            life.startArgument("friends", player);
        }
    }

    private void friendVisit(ServerLevel level, ServerPlayer owner, double dist) {
        long d = today();
        if (homeLevel < 1 || d < nextVisitDay || gf.isFollowingOwner() || dist > 48 * 48 || gf.isInInteraction()) return;
        if (homeLevel < 3 && gf.getRandom().nextInt(3) != 0) return;
        nextVisitDay = d + (homeLevel >= 3 ? 3 : 5);
        int n = 1 + gf.getRandom().nextInt(2);
        int base = gf.getRandom().nextInt(100);
        for (int i = 0; i < n; i++) {
            var f = new com.beckytidus.girlfriendmod.entity.FriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FRIEND, level);
            f.setPos(gf.getX() + gf.getRandom().nextInt(5) - 2, gf.getY(), gf.getZ() + gf.getRandom().nextInt(5) - 2);
            f.visit(gf, base + i, level.getGameTime() + 18000);
            level.addFreshEntity(f);
            level.sendParticles(ParticleTypes.HEART, f.getX(), f.getY() + 2, f.getZ(), 4, 0.3, 0.3, 0.3, 0);
        }
        gf.say(n == 1 ? "My friend came over to visit! Be nice~ ...but not TOO nice. ♥" : "My friends are here!! Girls' day~ Be nice! ...but not TOO nice. ♥");
        life.diary("My friends came over today! They love our house.");
    }

    // ================================================================ surprise: she rescues your stuff when you die

    private BlockPos rescuePos;
    private int rescueTicks;
    private boolean returning, forcedChunk;
    private final List<ItemStack> rescued = new ArrayList<>();

    /** Still at the place you died, picking up your things? */
    public boolean rescuing() {
        return rescuePos != null;
    }

    public void startRescue(ServerLevel level, BlockPos where) {
        if (gf.level() != level || gf.distanceToSqr(where.getX(), where.getY(), where.getZ()) > 512 * 512) return;
        rescuePos = where;
        rescueTicks = 0;
        returning = false;
    }

    private void rescueTick(ServerLevel level, ServerPlayer owner) {
        if (rescuePos != null) {
            rescueTicks++;
            if (rescueTicks == 40) {
                if (gf.isPassenger()) gf.stopRiding();
                if (gf.getSession() != null) gf.getSession().stop(owner);
                if (gf.distanceToSqr(rescuePos.getX(), rescuePos.getY(), rescuePos.getZ()) > 6 * 6) {
                    if (!level.isLoaded(rescuePos)) {
                        level.setChunkForced(rescuePos.getX() >> 4, rescuePos.getZ() >> 4, true);
                        forcedChunk = true;
                    }
                    gf.teleportTo(rescuePos.getX() + 0.5, rescuePos.getY() + 0.5, rescuePos.getZ() + 0.5);
                }
                gf.say(gf.pick("*runs to where you fell* I've got your stuff, don't worry!!", "Hold on, I'm getting your things!"));
            }
            if (rescueTicks >= 50 && rescueTicks % 10 == 0) {
                var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(rescuePos).inflate(8));
                for (var it : items) {
                    rescued.add(it.getItem().copy());
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, it.getX(), it.getY() + 0.3, it.getZ(), 2, 0.1, 0.1, 0.1, 0);
                    it.discard();
                }
                if (rescueTicks >= 160 || (items.isEmpty() && rescueTicks >= 90)) {
                    if (forcedChunk) {
                        level.setChunkForced(rescuePos.getX() >> 4, rescuePos.getZ() >> 4, false);
                        forcedChunk = false;
                    }
                    rescuePos = null;
                    returning = !rescued.isEmpty();
                }
            }
            return;
        }
        if (!returning || !owner.isAlive() || rescued.isEmpty()) return;
        if (owner.level() != gf.level()) return;
        double d = gf.distanceToSqr(owner);
        if (d > 4 * 4) {
            if (d > 24 * 24 || gf.tickCount % 100 == 0 && d > 8 * 8) gf.teleportTo(owner.getX() + 1, owner.getY(), owner.getZ() + 1);
            else if (gf.tickCount % 10 == 0) gf.getNavigation().moveTo(owner, 1.2);
            return;
        }
        for (ItemStack s : rescued) if (!owner.getInventory().add(s)) owner.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
        int n = rescued.size();
        rescued.clear();
        count("rescues");
        returning = false;
        gf.say(gf.pick("*out of breath* I got EVERYTHING. All " + n + " stacks. You're welcome. Now hug me, you scared me half to death!",
            "Here! *dumps your stuff into your arms* I wasn't going to let it despawn. Never do that again, okay?"));
        life.affectionAuto(owner, "hug");
        life.diary("He died and I ran to get all his things back. I'm his hero. ...but please don't let it happen again.");
    }

    // ================================================================ homes (Love Signs)

    public static final class Home {
        public final long sign;
        public String name, kind, dim;
        public final Set<Long> columns = new java.util.HashSet<>();
        public int job;

        Home(long sign, String name, String kind, String dim) {
            this.sign = sign;
            this.name = name;
            this.kind = kind;
            this.dim = dim;
        }

        String encode() {
            StringBuilder sb = new StringBuilder();
            sb.append(sign).append('|').append(name.replace('|', '/')).append('|').append(kind).append('|').append(dim).append('|').append(job).append('|');
            boolean first = true;
            for (long c : columns) {
                if (!first) sb.append(',');
                sb.append(c);
                first = false;
            }
            return sb.toString();
        }

        static Home decode(String s) {
            String[] p = s.split("\\|", -1);
            if (p.length < 6) return null;
            try {
                Home h = new Home(Long.parseLong(p[0]), p[1], p[2], p[3]);
                h.job = Integer.parseInt(p[4]);
                for (String c : p[5].split(",")) if (!c.isEmpty()) h.columns.add(Long.parseLong(c));
                return h;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    public Map<Long, Home> homes() {
        return homes;
    }

    public Home mainHome() {
        for (Home h : homes.values()) if (h.kind.equals("main")) return h;
        return null;
    }

    public Home activeHome() {
        return homes.get(activeHome);
    }

    /** A Love Sign was named: create or update that home. */
    public void setHome(BlockPos sign, String name, String kind) {
        long key = sign.asLong();
        String dim = gf.level().dimension().toString();
        Home h = homes.get(key);
        if (h == null) {
            h = new Home(key, name, kind, dim);
            homes.put(key, h);
            if (gf.hasZone() && gf.inZone(sign)) {
                h.columns.addAll(gf.getZone());
                h.job = gf.getZoneJob();
                activeHome = key;
            }
        }
        h.name = name;
        h.kind = kind;
        if (kind.equals("main")) for (Home o : homes.values()) if (o != h && o.kind.equals("main")) o.kind = "vacation";
        if (gf.level() instanceof ServerLevel sl) label(sl, sign, name, kind);
        gf.say(switch (kind) {
            case "main" -> "\"" + name + "\"... our home. *happy sigh* I love it.";
            case "work" -> "\"" + name + "\" it is! I'll work hard here~";
            default -> "\"" + name + "\"! Our little getaway~ ♥";
        });
    }

    private static final String LABEL_TAG = "gf_love_sign";

    /** The home's name floats above its Love Sign. */
    private static void label(ServerLevel level, BlockPos sign, String name, String kind) {
        clearLabel(level, sign);
        try {
            var d = new net.minecraft.world.entity.Display.TextDisplay(net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY, level);
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putString("billboard", "center");
            d.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), t));
            d.setText(Component.literal((kind.equals("main") ? "⌂ " : kind.equals("work") ? "⚒ " : "☀ ") + name + " ♥").withColor(0xFF7EB6));
            d.setPos(sign.getX() + 0.5, sign.getY() + 1.25, sign.getZ() + 0.5);
            d.addTag(LABEL_TAG);
            level.addFreshEntity(d);
        } catch (RuntimeException ignored) {
        }
    }

    private static void clearLabel(ServerLevel level, BlockPos sign) {
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Display.TextDisplay.class, new net.minecraft.world.phys.AABB(sign).inflate(1.5),
            e -> e.entityTags().contains(LABEL_TAG))) e.discard();
    }

    public void removeHome(long sign) {
        homes.remove(sign);
        if (activeHome == sign) activeHome = Long.MIN_VALUE;
    }

    /**
     * Area tools: if the painted spot is near another home's Love Sign, edit that home's area instead of her current one.
     * Returns true if handled.
     */
    public boolean editHomeArea(java.util.Collection<Long> columns, boolean add) {
        if (columns.isEmpty() || homes.isEmpty()) return false;
        long sx = 0, sz = 0;
        for (long c : columns) {
            BlockPos p = BlockPos.of(c);
            sx += p.getX();
            sz += p.getZ();
        }
        double cx = sx / (double) columns.size(), cz = sz / (double) columns.size();
        String dim = gf.level().dimension().toString();
        Home best = null;
        double bestD = 64 * 64;
        for (Home h : homes.values()) {
            if (!h.dim.equals(dim)) continue;
            BlockPos s = BlockPos.of(h.sign);
            double d = (s.getX() - cx) * (s.getX() - cx) + (s.getZ() - cz) * (s.getZ() - cz);
            if (d < bestD) {
                bestD = d;
                best = h;
            }
        }
        if (best == null) return false;
        if (add) best.columns.addAll(columns);
        else best.columns.removeAll(columns);
        return best.sign != activeHome; // the active home's area is her current zone: let the normal edit run too
    }

    /** After her current area changes, keep the active home in sync. */
    public void syncActive() {
        Home h = activeHome();
        if (h == null) return;
        h.columns.clear();
        h.columns.addAll(gf.getZone());
        h.job = gf.getZoneJob();
    }

    /** "Go to <home>": she travels there (teleporting if it's far) and stays. */
    public void goTo(ServerPlayer owner, long sign) {
        Home h = homes.get(sign);
        if (h == null) return;
        Home cur = activeHome();
        if (cur != null) {
            cur.columns.clear();
            cur.columns.addAll(gf.getZone());
            cur.job = gf.getZoneJob();
        }
        activeHome = sign;
        gf.loadZone(h.columns, h.dim, h.job);
        BlockPos s = BlockPos.of(sign);
        ServerLevel target = null;
        for (ServerLevel l : owner.level().getServer().getAllLevels()) if (l.dimension().toString().equals(h.dim)) target = l;
        if (target == null) return;
        if (gf.isFollowingOwner()) gf.toggle();
        gf.say(gf.pick("Off to " + h.name + "! See you there~", "Heading to " + h.name + " ♥", "Okay! " + h.name + ", here I come~"));
        PhoneServer.travel(gf, target, s.above());
    }

    private void homeTick(ServerLevel level, ServerPlayer owner, double dist) {
        // a Love Sign was broken: forget that home
        for (Home old : new ArrayList<>(homes.values())) {
            BlockPos s = BlockPos.of(old.sign);
            if (old.dim.equals(level.dimension().toString()) && level.isLoaded(s) && !is(level.getBlockState(s), "love_sign")) {
                clearLabel(level, s);
                removeHome(old.sign);
                gf.say("Our sign for " + old.name + " is gone... *sniff* okay, I'll forget that place.");
            }
        }
        Home h = activeHome();
        if (h == null || dist > 12 * 12 || gf.isInInteraction() || gf.getRandom().nextInt(25) != 0) return;
        if (h.kind.equals("vacation"))
            gf.say(gf.pick("I love " + h.name + "! Vacation mode: ON.", "No chores, no worries, just us~ *stretches*", "Can we stay at " + h.name + " forever?"));
    }

    public String where() {
        Home h = activeHome();
        return h == null ? null : h.name;
    }
}
