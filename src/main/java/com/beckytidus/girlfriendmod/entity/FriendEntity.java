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

    public GirlFriendEntity host() {
        if (host == null || !(level() instanceof ServerLevel sl)) return null;
        return sl.getEntity(host) instanceof GirlFriendEntity g && !(g instanceof FriendEntity) ? g : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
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

    /** You talked to her friend (right-click). */
    public void chatWith(ServerPlayer player) {
        getLookControl().setLookAt(player);
        say(pick("Oh, hi! You must be the famous " + player.getName().getString() + "~", "She talks about you ALL the time, you know.", "Hehe, you're cuter than she said.",
            "Don't tell her I said this, but she's totally obsessed with you.", "*giggles* Hi again~"));
        triggerEmote(Emotes.WAVE, 30);
        GirlFriendEntity h = host();
        if (h != null) h.life().home().onTalkedToFriend(player, this);
    }
}
