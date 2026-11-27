package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import com.beckytidus.girlfriendmod.util.GameCalendar;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Cozy little things: her own corner of the house (she decorates it a bit more every day), fishing dates (she
 * fishes next to you and cheers for your catches, and keeps her favorite fish in a bowl in her corner), and matching
 * outfits she sews for the two of you (with couple rings).
 */
public final class Cozy {
    private final GirlFriendEntity gf;
    private final LifeEvents life;

    Cozy(GirlFriendEntity gf, LifeEvents life) {
        this.gf = gf;
        this.life = life;
    }

    private BlockPos corner;
    private int decorated;
    private long decorDay = -1, matchDay = -1;
    private String favoriteFish = "";
    private boolean bowlPlaced, matched;

    public String save() {
        StringBuilder sb = new StringBuilder();
        if (corner != null) sb.append("cz.corner=").append(corner.asLong()).append('\n');
        sb.append("cz.decorated=").append(decorated).append('\n').append("cz.decorDay=").append(decorDay).append('\n')
            .append("cz.fish=").append(favoriteFish).append('\n').append("cz.bowl=").append(bowlPlaced).append('\n')
            .append("cz.matched=").append(matched).append('\n').append("cz.matchDay=").append(matchDay).append('\n');
        return sb.toString();
    }

    public boolean load(String k, String v) {
        if (!k.startsWith("cz.")) return false;
        try {
            switch (k) {
                case "cz.corner" -> corner = BlockPos.of(Long.parseLong(v));
                case "cz.decorated" -> decorated = Integer.parseInt(v);
                case "cz.decorDay" -> decorDay = Long.parseLong(v);
                case "cz.fish" -> favoriteFish = v;
                case "cz.bowl" -> bowlPlaced = Boolean.parseBoolean(v);
                case "cz.matched" -> matched = Boolean.parseBoolean(v);
                case "cz.matchDay" -> matchDay = Long.parseLong(v);
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return true;
    }

    private long today() {
        return GameCalendar.day(gf.level());
    }

    private boolean dating() {
        return gf.getRelationshipTier().atLeast(RelationshipTier.DATING);
    }

    private boolean free() {
        return !gf.isInInteraction() && !gf.isSulking() && !life.surprise().busy() && !life.trips().onTrip() && gf.getCloseness() == 0;
    }

    private static Block block(String ns, String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(ns, id));
    }

    /** Every second. */
    public void tick(ServerLevel level, ServerPlayer owner, double dist) {
        if (owner.level() != gf.level()) return;
        fishing(level, owner, dist);
        clingy(level, owner, dist);
        if (gf.tickCount % 200 == 0) {
            stars(level, owner, dist);
            herCorner(level);
            matchingIdea(owner, dist);
        }
    }

    // ================================================================ clingy and a little jealous

    private int clingCd = 600, leaveCd, jealousCd;
    private double lastDist;

    private void clingy(ServerLevel level, ServerPlayer owner, double dist) {
        if (!dating() || gf.isInInteraction() || gf.isSulking() || owner.isSleeping()) return;
        if (leaveCd > 0) leaveCd--;
        if (jealousCd > 0) jealousCd--;
        String pet = life.petName();
        // you're walking away from her
        if (!gf.isFollowingOwner() && leaveCd == 0 && lastDist < 9 * 9 && dist >= 9 * 9 && dist < 20 * 20) {
            leaveCd = 240;
            gf.sayUrgent(gf.pick("Awww, where are you going, " + pet + "?? Don't leave me~ 🥺", "Hey! *reaches out* Come baaack, " + pet + ", I wasn't done cuddling!",
                "Awww... you're leaving? Hurry back, okay? I'll miss you SO much."));
        }
        lastDist = dist;
        // trading with somebody else
        if (jealousCd == 0 && owner.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu && dist < 16 * 16) {
            jealousCd = 300;
            gf.getLookControl().setLookAt(owner);
            gf.triggerEmote(Emotes.POUT, 40);
            gf.sayUrgent(gf.pick("Awww, who's SHE?? ...oh. A villager. Still. Look at ME, " + pet + ". 😤",
                "*crosses her arms* You're giving them ALL your attention... and your emeralds. Hmph.",
                "Don't smile at them like that, " + pet + "~ that smile is MINE."));
            return;
        }
        // just... wanting you
        if (--clingCd > 0 || dist > 6 * 6) return;
        clingCd = 900 + gf.getRandom().nextInt(900);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 80);
        gf.say(gf.pick("*grabs your arm and hugs it* Mine~", "Awww, " + pet + ", you're so cute I can't stand it. *squeezes you*",
            "*clings to you* Where you go, I go. That's the rule now, " + pet + ".", "I missed you and you were only gone for like a minute, " + pet + "~",
            "Awww, look at you. Mine. All mine. *nuzzles your shoulder*", "*tugs your sleeve* Pay attention to me, " + pet + "~ pleeease?",
            "You're not allowed to be this cute around other girls, okay? Only me.", "*rests her head on you* Five more minutes of this. Then five more. Forever, basically."));
    }

    // ================================================================ stargazing: she names a star after you

    private long starDay = -10;

    private void stars(ServerLevel level, ServerPlayer owner, double dist) {
        long t = level.getOverworldClockTime() % 24000, d = today();
        if (t < 14000 || t > 21000 || d - starDay < 7 || dist > 6 * 6 || !free() || !dating() || level.isRaining()
            || level.dimension() != net.minecraft.world.level.Level.OVERWORLD || !level.canSeeSky(owner.blockPosition()) || gf.getRandom().nextInt(4) != 0) return;
        starDay = d;
        gf.ask(gf.pick("Look up~ the stars are so pretty tonight... stargaze with me? 🌌", "*tugs your hand* Lie in the grass with me and look at the stars?"), () -> {
            life.affection(owner, "date_stargaze");
            String pet = life.petName();
            ItemStack cert = new ItemStack(Items.PAPER);
            cert.set(DataComponents.CUSTOM_NAME, Component.literal("⭐ A Star Named \"" + owner.getName().getString() + "\" ♥"));
            cert.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
                Component.literal("Officially named by " + gf.getDisplayNameForChat()).withColor(0xFFC2DE),
                Component.literal("Day " + d + " · the brightest one, obviously").withColor(0xB8A8B8))));
            cert.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            gf.sayLater("*points up* See that one? The brightest one? I'm naming it after you, " + pet + ". Now the whole sky knows I love you ⭐", 200);
            com.beckytidus.girlfriendmod.util.Later.run(210, () -> gf.giveToOwner(cert));
            life.diary("We stargazed and I named a star after him. It's the brightest one, obviously.");
        }, () -> gf.say("Awww... okay. I'll look at them for both of us~"));
    }

    // ================================================================ her corner of the house

    private static final String[] CORNER = {"girlfriend-mod:plushie", "minecraft:pink_carpet", "minecraft:potted_pink_tulip", "girlfriend-mod:fairy_lights", "#painting",
        "minecraft:pink_carpet", "girlfriend-mod:photo_frame", "minecraft:pink_candle", "girlfriend-mod:vanity", "minecraft:potted_allium", "girlfriend-mod:plushie", "#bowl"};

    private void herCorner(ServerLevel level) {
        HomeLife.Home h = life.home().mainHome();
        if (h == null || life.home().activeHome() != h || !gf.inZone(gf.blockPosition()) || !free() || !dating() || today() == decorDay) return;
        if (corner == null) {
            corner = spot(level, gf.blockPosition(), 10, true);
            if (corner == null) return;
            gf.say(gf.pick("Can this little corner be MINE? *spins in it* I'm going to make it so cute~", "*claims a corner* This is my spot now. Mine mine mine~ 💕"));
            life.diary("I picked my own little corner of our home. I'm going to decorate it a bit every day.");
            decorDay = today();
            return;
        }
        if (decorated >= CORNER.length) {
            if (!favoriteFish.isEmpty() && !bowlPlaced) placeBowl(level);
            return;
        }
        String what = CORNER[decorated];
        if (what.equals("#bowl") && favoriteFish.isEmpty()) {
            decorated++;
            return;
        }
        boolean ok = what.equals("#bowl") ? placeBowl(level) : what.equals("#painting") ? hangPainting(level) : placeThing(level, what);
        if (!ok) return;
        decorated++;
        decorDay = today();
        gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        level.playSound(null, corner, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
        if (decorated == CORNER.length) {
            gf.say(gf.pick("My corner is DONE~ 🎀 Come see, come see!! *drags you by the hand*", "*flops down in her corner* It's perfect. It's so me. Visit me here anytime, okay?"));
            life.diary("My little corner is finished. Plushies, fairy lights, flowers... it feels like mine.");
        } else {
            gf.say(gf.pick("*adds something to her corner* A little more me every day~", "*arranges her corner just right* Cute? Cute.", "Look what I put in my corner~ ♥"));
        }
    }

    /** A floor spot (air, sturdy floor, against a wall, not in a doorway) near {@code c}. */
    private BlockPos spot(ServerLevel level, BlockPos c, int r, boolean wall) {
        var rnd = gf.getRandom();
        for (int tries = 0; tries < 80; tries++) {
            BlockPos p = c.offset(rnd.nextInt(r * 2 + 1) - r, rnd.nextInt(3) - 1, rnd.nextInt(r * 2 + 1) - r);
            if (!(anyZone || gf.inZone(p)) || !level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir() || !roofed(level, p)) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            int solid = 0, open = 0;
            boolean door = false;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = level.getBlockState(p.relative(d));
                if (n.isAir()) open++;
                else if (n.isFaceSturdy(level, p.relative(d), d.getOpposite())) solid++;
                if (n.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) door = true;
            }
            if (door || open < 2 || (wall && solid < 1)) continue;
            return p.immutable();
        }
        return null;
    }

    private static boolean roofed(ServerLevel level, BlockPos p) {
        for (int dy = 2; dy <= 12; dy++) if (!level.getBlockState(p.above(dy)).isAir()) return true;
        return false;
    }

    private Direction wallOf(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(d)).isFaceSturdy(level, p.relative(d), d.getOpposite())) return d;
        return Direction.NORTH;
    }

    private boolean placeThing(ServerLevel level, String id) {
        String[] p = id.split(":");
        Block b = block(p[0], p[1]);
        if (b == Blocks.AIR) return false;
        BlockPos at = spot(level, corner, 3, !id.contains("carpet"));
        if (at == null) return false;
        BlockState st = b.defaultBlockState();
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, wallOf(level, at)); // its back to the wall
        if (st.hasProperty(BlockStateProperties.LIT)) st = st.setValue(BlockStateProperties.LIT, true);
        if (id.equals("girlfriend-mod:fairy_lights")) at = at.above(); // up on the wall
        if (!level.getBlockState(at).isAir()) return false;
        level.setBlock(at, st, 3);
        return true;
    }

    private boolean hangPainting(ServerLevel level) {
        for (int tries = 0; tries < 20; tries++) {
            BlockPos at = spot(level, corner, 3, true);
            if (at == null) continue;
            Direction wall = wallOf(level, at);
            BlockPos p = at.above();
            var painting = net.minecraft.world.entity.decoration.painting.Painting.create(level, p, wall.getOpposite());
            if (painting.isPresent() && painting.get().survives()) {
                level.addFreshEntity(painting.get());
                level.playSound(null, p, SoundEvents.PAINTING_PLACE, SoundSource.BLOCKS, 1f, 1f);
                return true;
            }
        }
        return false;
    }

    /** Her favorite fish's bowl: water behind glass, with the fish inside. */
    private boolean placeBowl(ServerLevel level) {
        if (corner == null) return false;
        for (int tries = 0; tries < 20; tries++) {
            BlockPos at = spot(level, corner, 4, false);
            if (at == null) continue;
            boolean room = true;
            for (Direction d : Direction.Plane.HORIZONTAL) if (!level.getBlockState(at.relative(d)).canBeReplaced()) room = false;
            if (!room) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(at.relative(d), Blocks.GLASS.defaultBlockState(), 3);
            level.setBlock(at, Blocks.WATER.defaultBlockState(), 3);
            var fish = net.minecraft.world.entity.EntityTypes.TROPICAL_FISH.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (fish != null) {
                fish.snapTo(at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, 0, 0);
                fish.setCustomName(Component.literal(favoriteFish));
                fish.setPersistenceRequired();
                level.addFreshEntity(fish);
            }
            bowlPlaced = true;
            gf.say("*sets down a little fish bowl* " + favoriteFish + " has a home now~ Say hi to " + favoriteFish + "! 🐠");
            return true;
        }
        return false;
    }

    private boolean anyZone;

    /** Test hook: her corner, fully decorated, around {@code centre} (with a fish bowl). Returns how many things went in. */
    public int testCorner(ServerLevel level, BlockPos centre) {
        anyZone = true;
        corner = centre;
        decorated = 0;
        bowlPlaced = false;
        favoriteFish = "Bubbles";
        int placed = 0;
        for (String what : CORNER) {
            boolean ok = false;
            for (int t = 0; t < 4 && !ok; t++) ok = what.equals("#bowl") ? placeBowl(level) : what.equals("#painting") ? hangPainting(level) : placeThing(level, what);
            if (ok) placed++;
        }
        decorated = CORNER.length;
        anyZone = false;
        return placed;
    }

    // ================================================================ fishing dates

    private boolean fishingDate;
    private int idle, herCatchIn, fishCount;
    private static final String[] FISH_NAMES = {"Bubbles", "Mochi", "Sushi", "Coral", "Peaches", "Nemo Jr.", "Sprinkles", "Biscuit"};

    private static int fish(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Items.COD) || s.is(Items.SALMON) || s.is(Items.TROPICAL_FISH) || s.is(Items.PUFFERFISH)) n += s.getCount();
        }
        return n;
    }

    private void fishing(ServerLevel level, ServerPlayer owner, double dist) {
        boolean his = owner.fishing != null && dist < 16 * 16;
        if (!fishingDate) {
            if (!his || !free() || owner.isPassenger()) return;
            fishingDate = true;
            idle = 0;
            herCatchIn = 40 + gf.getRandom().nextInt(50);
            fishCount = fish(owner);
            gf.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FISHING_ROD));
            gf.say(gf.pick("Ooh, fishing date!! *grabs a rod and sits next to you* Bet I catch more than you, handsome~",
                "*plops down beside you with her own rod* Shh, we have to be quiet or the fish get shy~ 🎣"));
            return;
        }
        if (!his) {
            if (++idle > 30 || !free()) endFishing();
            return;
        }
        idle = 0;
        // stay by your side, facing the water
        if (gf.distanceToSqr(owner) > 3.5 * 3.5) gf.getNavigation().moveTo(owner, 1.0);
        else gf.getNavigation().stop();
        if (owner.fishing != null) gf.getLookControl().setLookAt(owner.fishing.getX(), owner.fishing.getY(), owner.fishing.getZ());
        int now = fish(owner);
        if (now > fishCount) {
            gf.triggerEmote(Emotes.CHEER, 30);
            gf.say(gf.pick("You caught one!! *claps* My amazing fisherman~", "Yay!! Look at it! You're so good at this, baby~", "*squeals* Nice catch, handsome!"));
            life.romance().love("time");
        }
        fishCount = now;
        if (--herCatchIn <= 0) {
            herCatchIn = 45 + gf.getRandom().nextInt(50);
            gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            level.sendParticles(ParticleTypes.SPLASH, owner.fishing.getX(), owner.fishing.getY() + 0.2, owner.fishing.getZ(), 12, 0.4, 0.1, 0.4, 0.1);
            level.playSound(null, gf.blockPosition(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.6f, 1.2f);
            boolean tropical = gf.getRandom().nextInt(3) == 0;
            if (tropical && favoriteFish.isEmpty()) {
                favoriteFish = FISH_NAMES[gf.getRandom().nextInt(FISH_NAMES.length)];
                gf.say("*gasps* LOOK at this one!! She's so pretty~ I'm keeping her. Her name is " + favoriteFish + ". She's getting a bowl in my corner 🐠💕");
                life.diary("I caught the prettiest little fish on our fishing date. I named her " + favoriteFish + ".");
            } else {
                Item f = tropical ? Items.TROPICAL_FISH : gf.getRandom().nextBoolean() ? Items.COD : Items.SALMON;
                ItemStack gift = new ItemStack(f);
                gift.set(DataComponents.CUSTOM_NAME, Component.literal("Her Catch ♥"));
                gf.giveToOwner(gift);
                gf.say(gf.pick("*reels in* Got one!! Here, it's for you~", "I caught one! Ha! That's one for me~ *gives it to you anyway*"));
            }
        }
    }

    private void endFishing() {
        fishingDate = false;
        if (gf.getMainHandItem().is(Items.FISHING_ROD)) gf.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        gf.say(gf.pick("That was so fun~ fishing dates are my favorite. *leans on your shoulder*", "*packs up her rod* Same spot next time, okay?"));
        life.diary("We went fishing together. Quiet water, his shoulder, my favorite.");
    }

    // ================================================================ matching outfits and couple rings

    private static final int[][] COUPLE = {{0x1E5AA8, 0xF4A6C8}, {0xF0569B, 0xFFFFFF}, {0x1E1E22, 0xD93A3A}, {0xD8C2F5, 0xFFFFFF}};

    /** "Let's get matching outfits" (or her idea, once). Returns what she says. */
    public String sewMatching(ServerPlayer owner) {
        if (!dating()) return "Matching outfits?! *blushes* Maybe when we're official~";
        int[] c = COUPLE[gf.getRandom().nextInt(COUPLE.length)];
        ItemStack shirt = new ItemStack(Items.LEATHER_CHESTPLATE), pants = new ItemStack(Items.LEATHER_LEGGINGS);
        shirt.set(DataComponents.DYED_COLOR, new DyedItemColor(c[0]));
        pants.set(DataComponents.DYED_COLOR, new DyedItemColor(c[0]));
        shirt.set(DataComponents.CUSTOM_NAME, Component.literal("Our Matching Shirt ♥"));
        pants.set(DataComponents.CUSTOM_NAME, Component.literal("Our Matching Pants ♥"));
        gf.giveToOwner(shirt);
        gf.giveToOwner(pants);
        String col = String.format(java.util.Locale.ROOT, "%06X", c[0]), col2 = String.format(java.util.Locale.ROOT, "%06X", c[1]);
        var top = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode("tshirt:" + col + ":" + col2 + ":hearts");
        var bottom = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode("skirt:" + col + ":" + col2 + ":solid");
        if (top != null) gf.dress(0, top);
        if (bottom != null) gf.dress(1, bottom);
        if (!matched) {
            matched = true;
            Item ringItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(com.beckytidus.girlfriendmod.GirlfriendMod.MOD_ID, "gold_ring"));
            if (ringItem != Items.AIR) {
                ItemStack ring = new ItemStack(ringItem);
                ring.set(DataComponents.CUSTOM_NAME, Component.literal("Our Couple Ring ♥"));
                ring.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                gf.giveToOwner(ring);
                gf.wearJewelry(new ItemStack(ringItem));
            }
        }
        gf.spawnHeartParticles();
        gf.triggerEmote(Emotes.SPIN, 40);
        life.diary("I sewed us matching outfits! We look SO cute together.");
        return gf.pick("*holds up two outfits* I made us MATCHING outfits!! Put yours on, put yours on~ 💕 (and here's your couple ring, mine's on already)",
            "Ta-da~ matching! *twirls in hers* Now everyone knows you're mine, honey.");
    }

    private void matchingIdea(ServerPlayer owner, double dist) {
        if (matched || today() == matchDay || dist > 6 * 6 || !free() || !dating() || gf.getRandom().nextInt(8) != 0) return;
        long met = life.metDay();
        if (met < 0 || today() - met < 3) return;
        matchDay = today();
        gf.ask(gf.pick("Can I sew us matching outfits? 🥺 Please please please~", "Hey... want to match? I'll make us couple outfits~"),
            () -> gf.sayUrgent(sewMatching(owner)), () -> gf.say("Aww... *pouts* okay. But I'm asking again!"));
    }
}
