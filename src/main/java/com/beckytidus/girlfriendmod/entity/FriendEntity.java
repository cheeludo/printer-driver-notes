package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.content.ClothingDef;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One of her girlfriends, visiting for the day. They gossip with her, and if you chat them up too much... she gets jealous.
 * Friends aren't saved: they go home when the visit is over (or when the area unloads).
 */
public class FriendEntity extends GirlFriendEntity {
    public static final String[] NAMES = {"Mia", "Lily", "Chloe", "Ava", "Zoe", "Ruby", "Emma", "Ivy", "Luna", "Sophie"};
    private UUID host;
    private long leaveAt;
    private int gossipTicks = 400;

    public FriendEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void refreshClothes() {
        // friends wear what they came in
    }

    /** Set up a visit: random look, random outfit, a name. */
    /** Sleepover: pajamas on. */
    public void pajamas(int color) {
        setClothesSignature(String.format(java.util.Locale.ROOT, "pajamas:%06X:FFFFFF:dots", color & 0xFFFFFF));
    }

    public void visit(GirlFriendEntity hostGf, int index, long until) {
        host = hostGf.getUUID();
        leaveAt = until;
        setTextureVariant("friend_" + (1 + Math.floorMod(index, 4)));
        setPlayerCustomName(NAMES[Math.floorMod(index + hostGf.getUUID().hashCode(), NAMES.length)]);
        setClothesSignature(randomEverydayOutfit(getRandom()));
    }

    /** A full everyday outfit (top + bottom, or a dress), socks sometimes, always shoes: what the girls wear out. */
    public static String randomEverydayOutfit(net.minecraft.util.RandomSource r) {
        // everyday clothes only: a full outfit (top + bottom, or a dress), socks sometimes, always shoes
        List<ClothingDef> tops = new ArrayList<>(), bottoms = new ArrayList<>(), outfits = new ArrayList<>(), socks = new ArrayList<>(), shoes = new ArrayList<>();
        for (ClothingDef d : GirlfriendContent.clothes().values()) {
            if (!d.inWardrobe() || d.tags.contains("swim") || d.tags.contains("sleep") || d.tags.contains("christmas") || d.tags.contains("costume")) continue;
            String shelf = d.shelf();
            switch (d.slot) {
                case "top" -> { if (!shelf.equals("Crop Tops") && !shelf.equals("My Designs")) tops.add(d); }
                case "bottom" -> { if (!shelf.equals("My Designs")) bottoms.add(d); }
                case "outfit" -> { if (shelf.equals("Dresses & Sets")) outfits.add(d); }
                case "socks" -> { if (shelf.equals("Socks")) socks.add(d); }
                case "shoes" -> { if (!shelf.equals("Slippers") && !shelf.equals("My Designs")) shoes.add(d); }
                default -> {
                }
            }
        }
        int[] colors = {0xF06292, 0x64B5F6, 0xFFD54F, 0x81C784, 0xBA68C8, 0xFFFFFF, 0x37474F, 0xFF8A65};
        StringBuilder sig = new StringBuilder();
        if (!socks.isEmpty() && r.nextInt(3) == 0) add(sig, socks.get(r.nextInt(socks.size())), 0xFFFFFF);
        boolean dress = !outfits.isEmpty() && (tops.isEmpty() || bottoms.isEmpty() || r.nextInt(3) == 0);
        if (dress) {
            add(sig, outfits.get(r.nextInt(outfits.size())), colors[r.nextInt(colors.length)]);
        } else {
            add(sig, bottoms.get(r.nextInt(bottoms.size())), colors[r.nextInt(colors.length)]);
            add(sig, tops.get(r.nextInt(tops.size())), colors[r.nextInt(colors.length)]);
        }
        if (!shoes.isEmpty()) add(sig, shoes.get(r.nextInt(shoes.size())), colors[r.nextInt(colors.length)]);
        return sig.toString();
    }

    private static void add(StringBuilder sig, ClothingDef d, int color) {
        if (!sig.isEmpty()) sig.append(';');
        sig.append(d.id).append(':').append(String.format("%06X", color)).append(":FFFFFF:solid");
    }

    // ---------------------------------------------------------------- strangers: girls at the casino, the bar and on the city streets

    public static final int VISITOR = 0, PATRON = 1, PASSERBY = 2, BARTENDER = 3;
    private int role = VISITOR;
    private net.minecraft.core.BlockPos anchor;
    private int roam = 10;

    /** A girl who's out for the evening: at the casino (patron), behind the bar (bartender) or walking the city (passerby). */
    public static FriendEntity stranger(ServerLevel level, net.minecraft.core.BlockPos at, net.minecraft.core.BlockPos anchor, int role, int roam) {
        FriendEntity f = new FriendEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.FRIEND, level);
        f.role = role;
        f.anchor = anchor.immutable();
        f.roam = roam;
        f.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        f.setTextureVariant("friend_" + (1 + level.getRandom().nextInt(4)));
        f.setPlayerCustomName(com.beckytidus.girlfriendmod.registry.FemaleNames.pickRandom(level.getRandom()));
        f.setClothesSignature(randomEverydayOutfit(level.getRandom()));
        level.addFreshEntity(f);
        return f;
    }

    public int role() {
        return role;
    }

    public boolean isStranger() {
        return role != VISITOR;
    }

    public net.minecraft.core.BlockPos anchor() {
        return anchor;
    }

    /** Set by the flirting scene so she doesn't wander off mid-line. */
    public int busyTicks;

    private void strangerTick(ServerLevel sl) {
        // nobody around to see her: she goes home
        if (tickCount % 40 == 0 && sl.getNearestPlayer(this, 96) == null) {
            discard();
            return;
        }
        if (busyTicks > 0) {
            busyTicks--;
            return;
        }
        if (role == BARTENDER) {
            if (tickCount % 20 == 0 && distanceToSqr(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5) > 1.2) getNavigation().moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() + 0.5, 0.6);
            Player near = sl.getNearestPlayer(this, 6);
            if (near != null) getLookControl().setLookAt(near);
            if (tickCount % 900 == 450 && near != null) say(pick("What can I get you? The mocktails are on the house tonight~", "Welcome in! Grab a stool.",
                "Strawberry spritz? It's my best one.", "Good luck at the tables, sweetie."));
            return;
        }
        // drift around her spot (the casino floor, a few blocks of street)
        if (tickCount % 120 == 0 && (getNavigation().isDone() || distanceToSqr(anchor.getX(), anchor.getY(), anchor.getZ()) > roam * roam)) {
            double a = getRandom().nextDouble() * Math.PI * 2, d = getRandom().nextDouble() * roam;
            getNavigation().moveTo(anchor.getX() + 0.5 + Math.cos(a) * d, anchor.getY(), anchor.getZ() + 0.5 + Math.sin(a) * d, 0.55);
        }
        if (role == PATRON && tickCount % 300 == 150 && getRandom().nextInt(3) == 0) triggerEmote(getRandom().nextBoolean() ? Emotes.HAPPY : Emotes.HEAD_BOB, 40);
    }

    public GirlFriendEntity host() {
        if (host == null || !(level() instanceof ServerLevel sl)) return null;
        return sl.getEntity(host) instanceof GirlFriendEntity g && !(g instanceof FriendEntity) ? g : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (role != VISITOR) {
            strangerTick(sl);
            return;
        }
        GirlFriendEntity h = host();
        if (h == null || level().getGameTime() > leaveAt) {
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
            if (h != null) h.say(h.pick("Bye " + getDisplayNameForChat() + "! See you soon~ *waves*", "*hugs " + getDisplayNameForChat() + " goodbye* Text me!"));
            discard();
            return;
        }
        if (tickCount % 20 == 0 && distanceToSqr(h) > 10 * 10) getNavigation().moveTo(h, 0.8);
        if (--gossipTicks <= 0) {
            gossipTicks = 500 + getRandom().nextInt(500);
            if (distanceToSqr(h) < 6 * 6 && h.getOwner() instanceof ServerPlayer owner && owner.distanceToSqr(h) < 16 * 16) {
                getLookControl().setLookAt(h);
                h.getLookControl().setLookAt(this);
                String[][] talk = {
                    {"So how are things with " + h.callName(owner) + "~?", "*blushes* Perfect. Like, annoyingly perfect."},
                    {"I love your outfit! Where'd you get it?", "I made it! At the sewing table~"},
                    {"Did you hear about the creeper that blew up the village well?", "NO. Tell me everything."},
                    {"Your house is SO cute!", "Right?! " + h.callName(owner) + " built it for me ♥"},
                    {"Okay but is " + h.callName(owner) + " a good kisser?", "*throws a pillow at her* We are NOT talking about that!"},
                    {"Girls' night next week? Face masks and gossip?", "Yes! But " + h.callName(owner) + " gets to come for the snacks part."},
                };
                String[] t = talk[getRandom().nextInt(talk.length)];
                say(t[0]);
                h.sayLater(t[1], 50);
                triggerEmote(Emotes.HAPPY, 30);
            }
        }
    }

    private long lastServed = -10000;
    /** For tests: how many rounds the bartender has poured. */
    public static int rounds;

    /** You talked to her friend (right-click). Strangers: the bartender pours you two drinks, anyone else just says hi. */
    public void chatWith(ServerPlayer player) {
        getLookControl().setLookAt(player);
        if (role == BARTENDER) {
            if (level().getGameTime() - lastServed < 200) {
                say(pick("Still working on those? Come back for a refill~", "One round at a time, sweetie."));
                return;
            }
            lastServed = level().getGameTime();
            var drinks = com.beckytidus.girlfriendmod.registry.ItemRegistry.DRINKS;
            net.minecraft.world.item.Item a = drinks.get(getRandom().nextInt(drinks.size())), b = drinks.get(getRandom().nextInt(drinks.size()));
            for (net.minecraft.world.item.Item it : new net.minecraft.world.item.Item[]{a, b}) {
                net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(it);
                if (!player.getInventory().add(st)) player.drop(st, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            rounds++;
            triggerEmote(Emotes.WAVE, 30);
            String one = a.getName(new net.minecraft.world.item.ItemStack(a)).getString(), two = b.getName(new net.minecraft.world.item.ItemStack(b)).getString();
            say(a == b ? "Two " + one.toLowerCase(java.util.Locale.ROOT) + "s, on the house. One for you, one for her~"
                : com.beckytidus.girlfriendmod.util.GirlfriendText.A(one.toLowerCase(java.util.Locale.ROOT)) + " and " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(two.toLowerCase(java.util.Locale.ROOT)) + ", on the house. Give her one~");
            level().playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.BOTTLE_FILL, net.minecraft.sounds.SoundSource.NEUTRAL, 0.8f, 1.2f);
            return;
        }
        if (isStranger()) {
            say(pick("Oh! Hi.", "Nice night, huh?", "Good luck tonight.", "Love this place.", "Hey there."));
            GirlFriendEntity mine = null;
            for (GirlFriendEntity g : level().getEntitiesOfClass(GirlFriendEntity.class, getBoundingBox().inflate(16), g -> !(g instanceof FriendEntity) && g.isOwnedBy(player))) mine = g;
            if (mine != null && getRandom().nextInt(3) == 0) {
                mine.life().jealousy().bump(2, "talked to a girl " + (role == PATRON ? "at the casino" : "on the street"));
                mine.say(mine.pick("Who's she?", "Mm-hm. Making friends?", "*slips her arm through yours* Hi. I'm with him.", "Don't get too chatty~"));
            }
            return;
        }
        say(pick("Oh, hi! You must be the famous " + player.getName().getString() + "~", "She talks about you ALL the time, you know.", "Hehe, you're cuter than she said.",
            "Don't tell her I said this, but she's totally obsessed with you.", "*giggles* Hi again~"));
        triggerEmote(Emotes.WAVE, 30);
        GirlFriendEntity h = host();
        if (h != null) h.life().home().onTalkedToFriend(player, this);
    }
}
