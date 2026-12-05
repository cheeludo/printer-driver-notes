package com.beckytidus.girlfriendmod.interaction;

import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.content.GirlfriendContent;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.phone.PhoneServer;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;

import com.beckytidus.girlfriendmod.util.GameCalendar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Her everyday life with you: greeting you at the door, starting cuddles herself, little wishes,
 * remembering firsts and anniversaries, loving your pets, fishing with you, the weather, and gates.
 */
public final class LifeEvents {
    private final GirlFriendEntity gf;
    private int awayTicks;
    private int stillTicks;
    private int villagerTicks;
    private long nextChatter;
    private TamableAnimal petTarget;
    private final int[] fishCounts = {-1, -1, -1, -1};
    private final List<BlockPos> openedGates = new ArrayList<>();
    // saved
    private final Map<String, String> firsts = new LinkedHashMap<>();
    private long metDay = -1;
    private String lastAnniversary = "";
    private String wish = "";
    private long wishDay = -1;

    private static final Map<String, List<ResourceKey<Biome>>> WISHES = new LinkedHashMap<>();

    static {
        WISHES.put("cherry grove", List.of(Biomes.CHERRY_GROVE));
        WISHES.put("beach", List.of(Biomes.BEACH));
        WISHES.put("snowy place", List.of(Biomes.SNOWY_PLAINS, Biomes.SNOWY_TAIGA, Biomes.ICE_SPIKES, Biomes.SNOWY_SLOPES, Biomes.GROVE));
        WISHES.put("flower field", List.of(Biomes.FLOWER_FOREST, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW));
        WISHES.put("mushroom island", List.of(Biomes.MUSHROOM_FIELDS));
        WISHES.put("desert", List.of(Biomes.DESERT));
        WISHES.put("jungle", List.of(Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SPARSE_JUNGLE));
        WISHES.put("big mountain", List.of(Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS, Biomes.STONY_PEAKS));
    }

    public LifeEvents(GirlFriendEntity gf) {
        this.gf = gf;
        this.home = new HomeLife(this); // after gf is set, or HomeLife sees a null girlfriend
        this.routine = new Routine(this);
    }

    // ---------------------------------------------------------------- save / load

    public String save() {
        StringBuilder sb = new StringBuilder();
        sb.append("metDay=").append(metDay).append('\n').append("anniv=").append(lastAnniversary).append('\n')
            .append("wish=").append(wish).append('\n').append("wishDay=").append(wishDay).append('\n');
        firsts.forEach((k, v) -> sb.append("first.").append(k).append('=').append(v).append('\n'));
        for (String d : diary) sb.append("diary=").append(d.replace('\n', ' ')).append('\n');
        for (String m : memories) sb.append("memory=").append(m.replace('\n', ' ')).append('\n');
        sb.append("argue=").append(argument == null ? "" : argument).append('\n')
            .append("ignored=").append(ignoredTexts).append('\n')
            .append("letterDay=").append(lastLetterDay).append('\n')
            .append("engaged=").append(engaged).append('\n')
            .append("tree=").append(lastTreeDay).append('\n')
            .append("giftDay=").append(lastGiftDay).append('\n')
            .append("annivMark=").append(annivDiaryMark).append('\n').append("annivNight=").append(annivNightDay).append('\n');
        if (date != null) sb.append("date=").append(date.encode()).append('\n');
        sb.append(home.save());
        sb.append(helper().save());
        sb.append(extras().save());
        sb.append(romance().save());
        sb.append(chores().save());
        sb.append(surprise().save());
        sb.append(trips().save());
        sb.append(loveSpots().save());
        sb.append(evenings().save());
        sb.append(holidays().save());
        sb.append(blueprints().save());
        sb.append(cozy().save());
        sb.append(bigDays().save());
        sb.append(jealousy().save());
        sb.append(sweet().save());
        return sb.toString();
    }

    public void load(String data) {
        home.reset();
        helper().reset();
        extras().reset();
        romance().reset();
        firsts.clear();
        diary.clear();
        memories.clear();
        for (String line : data.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq), v = line.substring(eq + 1);
            switch (k) {
                case "metDay" -> metDay = parseLong(v);
                case "anniv" -> lastAnniversary = v;
                case "wish" -> wish = v;
                case "wishDay" -> wishDay = parseLong(v);
                case "diary" -> diary.add(v);
                case "memory" -> memories.add(v);
                case "argue" -> argument = v.isEmpty() ? null : v;
                case "ignored" -> ignoredTexts = (int) Math.max(0, parseLong(v));
                case "letterDay" -> lastLetterDay = parseLong(v);
                case "engaged" -> engaged = Boolean.parseBoolean(v);
                case "tree" -> lastTreeDay = v;
                case "giftDay" -> lastGiftDay = parseLong(v);
                case "annivMark" -> annivDiaryMark = (int) parseLong(v);
                case "annivNight" -> annivNightDay = parseLong(v);
                case "date" -> date = DatePlan.decode(v);
                default -> {
                    if (k.startsWith("first.")) firsts.put(k.substring(6), v);
                    else if (!extras().load(k, v) && !romance().load(k, v) && !chores().load(k, v) && !surprise().load(k, v) && !trips().load(k, v) && !loveSpots().load(k, v) && !evenings().load(k, v) && !holidays().load(k, v) && !blueprints().load(k, v) && !cozy().load(k, v) && !bigDays().load(k, v) && !jealousy().load(k, v) && !sweet().load(k, v) && !k.startsWith("h.") && !helper().load(k, v)) home.load(k, v);
                }
            }
        }
        memoriesFromDiary();
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // ---------------------------------------------------------------- hooks

    public void onInteractionCompleted(InteractionDef def) {
        String first = switch (def.id) {
            case "hug" -> "hug";
            case "kiss" -> "kiss";
            case "sleep_together_left", "sleep_together_right" -> "night together";
            default -> def.anchor != null ? "date" : null;
        };
        if (first != null && !firsts.containsKey(first)) {
            firsts.put(first, GameCalendar.format(GameCalendar.day(gf.level())));
            gf.say(switch (first) {
                case "kiss" -> "...that was our first kiss. *touches her lips* I'm never forgetting today.";
                case "hug" -> "Our first hug~ I'm writing that down in my diary!";
                case "night together" -> "Our first night together... *blushes* I'll remember this forever.";
                default -> "That was our first date! *squeals* Today is a special day~";
            });
            gf.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
            diary(switch (first) {
                case "kiss" -> "Our first kiss!!! I can't stop smiling.";
                case "hug" -> "First hug today. I didn't want to let go.";
                case "night together" -> "We spent our first night together. Fell asleep in his arms.";
                default -> "Our first real date. I think I'm falling for him.";
            });
        }
        if (def.id.contains("hug") || def.id.contains("kiss") || def.id.contains("cuddle") || def.id.equals("hold")) jealousy().touched(def.id);
        if (gf.getOwner() instanceof ServerPlayer bo) {
            sweet().checkInteraction(bo, def.id);
            if (def.id.contains("kiss")) sweet().kissed(bo);
            if (def.id.equals("photo_booth")) gf.giveToOwner(sweet().photoStrip());
        }
        if (def.id.contains("hug") || def.id.contains("kiss") || def.id.contains("cuddle")) makeUp("hug");
        if (def.id.contains("kiss") || def.id.contains("hug") || def.id.equals("hold") || def.id.contains("cuddle")) romance().love("touch");
        home.count(def.id.contains("kiss") ? "kiss" : def.id.contains("hug") || def.id.equals("hold") ? "hug" : def.id.startsWith("date_") ? "date" : "cuddle");
        if (def.id.equals("movie_night")) diary("Movie night on the couch. I fell asleep on his shoulder, oops~");
        if (def.id.equals("fireplace_cuddle")) diary("Cuddled by the fire tonight. So warm.");
        if (def.id.equals("coop_gaming")) diary("Played games together! I " + (gf.getRandom().nextBoolean() ? "won (obviously)" : "lost... rematch tomorrow") + ".");
    }

    /** Sweet names that grow with how close you are. */
    public long daysTogether() {
        return metDay < 0 ? 0 : GameCalendar.day(gf.level()) - metDay;
    }

    public String petName() {
        String mine = gf.getProfile("pets");
        if (!mine.isBlank() && gf.getRandom().nextInt(4) != 0) {
            String[] names = mine.split(",");
            String n = names[gf.getRandom().nextInt(names.length)].trim();
            if (!n.isEmpty()) return n;
        }
        RelationshipTier tier = gf.getRelationshipTier();
        if (tier.atLeast(RelationshipTier.SOULMATE))
            return gf.pick("my love", "darling", "my everything", "baby", "my sweet boy", "angel", "my heart", "honey", "handsome", "my good boy", "sweetheart", "lovebug");
        if (tier.atLeast(RelationshipTier.PARTNER))
            return gf.pick("baby", "honey", "sweetheart", "my love", "babe", "sweetie pie", "handsome", "my good boy", "cutie", "honey bun", "lovebug");
        if (tier.atLeast(RelationshipTier.DATING)) return gf.pick("babe", "sweetie", "cutie", "handsome", "honey", "baby", "sugar", "cutie pie");
        return gf.pick("you", "silly");
    }

    /** An idle line about a memory or her wish, or null. */
    private long lastMemoryDay = -1;

    public String memoryLine() {
        // rarely: one memory a day at most
        long today = GameCalendar.day(gf.level());
        if (today == lastMemoryDay) return null;
        lastMemoryDay = today;
        if (!wish.isEmpty() && gf.getRandom().nextInt(2) == 0) {
            return gf.pick("Hey... can we go see " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(wish) + " together someday? Pleeease~", "I keep dreaming about " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(wish) + "... with you in it.");
        }
        List<String> mine = memories();
        if (!mine.isEmpty() && gf.getRandom().nextInt(3) == 0) {
            String one = mine.get(gf.getRandom().nextInt(mine.size()));
            // (her diary writes about you as "him": said to you, it's "you" - "I think I'm falling for him" was said out loud)
            return gf.pick("*smiles to herself* I was just thinking... ", "Remember? ", "You know what I think about sometimes? ") + com.beckytidus.girlfriendmod.util.GirlfriendText.toYou(one);
        }
        if (firsts.isEmpty()) return null;
        List<String> keys = new ArrayList<>(firsts.keySet());
        String k = keys.get(gf.getRandom().nextInt(keys.size()));
        String when = firsts.get(k);
        return switch (k) {
            case "kiss" -> "Remember our first kiss? (" + when + ") I still get butterflies thinking about it~";
            case "hug" -> "I still remember our first hug. " + when + ". You were so warm.";
            case "night together" -> "Our first night together was " + when + "... *blushes* best night ever.";
            default -> k.startsWith("wish") ? "Remember when you took me to see the " + k.substring(5) + "? Best day ever~"
                : "Our first date was " + when + ". You were so nervous, hehe. ...Okay, I was too.";
        };
    }

    // ---------------------------------------------------------------- tick (server)

    private final HomeLife home;
    private final Routine routine;

    /** Her everyday routine at home (coffee, plants, reading...). */
    public Routine routine() {
        return routine;
    }
    private Helper helper;

    private Extras extras;
    private Romance romance;
    private Chores chores;

    private SurpriseDate surprise;
    private Trips trips;

    public Trips trips() {
        if (trips == null) trips = new Trips(gf, this);
        return trips;
    }
    private LoveSpots loveSpots;

    public LoveSpots loveSpots() {
        if (loveSpots == null) loveSpots = new LoveSpots(gf);
        return loveSpots;
    }

    public SurpriseDate surprise() {
        if (surprise == null) surprise = new SurpriseDate(gf, this);
        return surprise;
    }

    private BigDays bigDays;

    public BigDays bigDays() {
        if (bigDays == null) bigDays = new BigDays(gf, this);
        return bigDays;
    }

    private Jealousy jealousy;

    public Jealousy jealousy() {
        if (jealousy == null) jealousy = new Jealousy(gf, this);
        return jealousy;
    }

    private Sweet sweet;

    public Sweet sweet() {
        if (sweet == null) sweet = new Sweet(gf, this);
        return sweet;
    }

    private Cozy cozy;

    public Cozy cozy() {
        if (cozy == null) cozy = new Cozy(gf, this);
        return cozy;
    }

    private Blueprints blueprints;

    public Blueprints blueprints() {
        if (blueprints == null) blueprints = new Blueprints(gf, this);
        return blueprints;
    }

    private Photoshoot photoshoot;

    public Photoshoot photoshoot() {
        if (photoshoot == null) photoshoot = new Photoshoot(gf, this);
        return photoshoot;
    }

    private Holidays holidays;

    public Holidays holidays() {
        if (holidays == null) holidays = new Holidays(gf, this);
        return holidays;
    }

    private Evenings evenings;

    public Evenings evenings() {
        if (evenings == null) evenings = new Evenings(gf, this);
        return evenings;
    }

    public Romance romance() {
        if (romance == null) romance = new Romance(this);
        return romance;
    }

    public Chores chores() {
        if (chores == null) chores = new Chores(this);
        return chores;
    }

    public Extras extras() {
        if (extras == null) extras = new Extras(this);
        return extras;
    }

    public Helper helper() {
        if (helper == null) helper = new Helper(this);
        return helper;
    }

    public HomeLife home() {
        return home;
    }

    public GirlFriendEntity gf() {
        return gf;
    }

    public String argument() {
        return argument;
    }

    public void tick() {
        if (!(gf.level() instanceof ServerLevel level)) return;
        if (chores().onTrip()) {
            chores().tripTick(level);
            return;
        }
        chores().fastTick(level);
        if (gf.tickCount % 5 == 0) gates(level);
        if (gf.getOwner() instanceof ServerPlayer o) home.fastTick(level, o);
        helper().fastTick(level);
        jealousy().fastTick(level);
        if (gf.tickCount % 20 != 0) return;
        if (!(gf.getOwner() instanceof ServerPlayer owner) || !owner.isAlive()) return;
        if (metDay < 0) metDay = GameCalendar.day(level);
        boolean sameWorld = owner.level() == gf.level();
        double dist = sameWorld ? gf.distanceToSqr(owner) : Double.MAX_VALUE;
        long now = level.getGameTime();

        // missed you
        if (dist > 40 * 40) {
            awayTicks += 20;
        } else if (awayTicks > 6000 && dist < 14 * 14 && !gf.isInInteraction()) {
            greet(owner);
            awayTicks = 0;
        } else if (dist <= 40 * 40) {
            awayTicks = Math.max(0, awayTicks - 20);
        }
        if (gf.tickCount % 200 == 0) argueTick(owner, dist);
        extras().tick(level, owner, dist);
        romance().tick(level, owner, dist);
        surprise().tick(level, owner, dist);
        trips().tick(level, owner, dist);
        loveSpots().tick(level, owner, dist);
        evenings().tick(level, owner, dist);
        holidays().tick(level, owner, dist);
        photoshoot().tick();
        blueprints().tick(level, owner, dist);
        cozy().tick(level, owner, dist);
        bigDays().tick(level, owner, dist);
        if (sameWorld) jealousy().tick(level, owner, dist);
        if (sameWorld) sweet().tick(level, owner, dist);
        if (gf.tickCount % 100 == 0 && owner.getMainHandItem().is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CAMERA)) photoshoot().noticeCamera(owner);
        chores().tick(level, owner, dist);
        if (gf.isInInteraction() || gf.isSulking()) return;

        anniversary(owner);
        anniversaryNight(level, owner, dist);
        if (gf.tickCount % 100 == 0) wishes(level, owner, now);
        tv(level, dist);
        if (gf.tickCount % 100 == 0) {
            presents(level, owner, dist);
            christmas(level, owner, dist);
            fireplace(level, dist, now);
        }
        hobbies(level, owner, dist);
        routine.tick(level, owner, dist);
        newYearsEve(level, owner, dist);
        home.tick(level, owner, dist);
        helper().tick(level, owner, dist);
        if (gf.tickCount % 200 == 0) {
            letters(level, owner, dist, now);
            dates(level, owner, dist);
            if (dist < 12 * 12 && now / 24000L >= lastGiftDay + 1 && gf.getMoodLevel() > 45 && gf.getRandom().nextInt(home.homeLevel() >= 1 ? 8 : 12) == 0
                && gf.getRelationshipTier().atLeast(RelationshipTier.DATING) && !gf.isInInteraction() && argument == null) {
                lastGiftDay = now / 24000L;
                giveHandmadeGift(owner);
            }
        }
        if (!sameWorld || dist > 24 * 24) return;

        cuddles(owner, dist);
        pets(level, owner);
        fishing(owner, dist);
        jealous(level, owner);
        int chatty = com.beckytidus.girlfriendmod.config.GirlfriendConfig.get().chatter;
        if (chatty > 0 && now >= nextChatter && dist < 8 * 8 && gf.getRandom().nextInt(30) == 0 && !GirlFriendEntity.ownerBusy(owner) && !gf.roleplay().active()) {
            // her own thoughts: what you're doing, the world, a question about you, a memory, how she feels
            nextChatter = now + (chatty == 1 ? 9000 : chatty == 3 ? 1400 : 3000);
            com.beckytidus.girlfriendmod.talk.Brain.Reply thought = com.beckytidus.girlfriendmod.talk.Bridge.brain(gf, owner).thought(false);
            if (!thought.isEmpty()) gf.say(thought.joined());
        }
    }

    private void greet(ServerPlayer owner) {
        sweet().welcomeDinner(owner, awayTicks);
        int missed = PhoneServer.takeIgnored(owner.getUUID());
        ignoredTexts += missed;
        if (missed > 0) jealousy().bump(missed * 8, "texts");
        if (awayTicks > 48000) jealousy().bump(20, "away");
        if (ignoredTexts >= 4 && argument == null) {
            startArgument("texts", owner);
            return;
        }
        if (awayTicks > 96000 && gf.getMoodLevel() < 45 && argument == null) {
            startArgument("away", owner);
            return;
        }
        String name = petName();
        boolean longTime = awayTicks > 24000;
        gf.getNavigation().moveTo(owner, 1.3);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
        gf.say(longTime
            ? gf.pick("YOU'RE HOME!! *runs and tackles you into a hug* I missed you SO much, " + name + "!", "*squeals* You're back! Don't you EVER leave me that long again, " + name + "~")
            : gf.pick("Welcome home, " + name + "~ ♥", "You're back! How was it out there?", "*waves excitedly* Hiii! I missed you~"));
        if (longTime && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) {
            InteractionDef hug = GirlfriendContent.interaction("jump_hug");
            if (hug == null) hug = GirlfriendContent.interaction("hug");
            if (hug != null) {
                if (com.beckytidus.girlfriendmod.util.ModSettings.autoScenes) gf.startInteraction(owner, hug, true);
                else affectionAuto(owner, "hug");
            }
        } else {
            gf.triggerEmote(Emotes.CHEER, 40);
        }
    }

    private int affectionCooldown = 2400;

    /** She goes for real hugs and kisses on her own: shy at first, bolder the closer you get. */
    private void cuddles(ServerPlayer owner, double dist) {
        stillTicks = owner.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4 && dist < 4 * 4 ? stillTicks + 20 : 0;
        if (affectionCooldown > 0) affectionCooldown -= gf.isClingy() ? 40 : 20;
        if (affectionCooldown > 0 || GirlFriendEntity.ownerBusy(owner) || romance().isBadDay() || dist > 5 * 5 || argument != null || gf.getMoodLevel() < 30 || gf.isInInteraction()) return;
        if (stillTicks < 200 && gf.getRandom().nextInt(30) != 0) return;
        RelationshipTier tier = gf.getRelationshipTier();
        String id;
        String line;
        if (!tier.atLeast(RelationshipTier.CRUSH)) {
            affectionCooldown = 6000;
            stillTicks = 0;
            gf.ask(gf.pick("C-can I... um... can I hug you? *fidgets*", "*shuffles closer* ...is it okay if I hug you?", "Um. Hug? Please?"),
                () -> {
                    gf.say(gf.pick("*wraps her arms around you* ...you're warm. Thank you~", "Yay! *hugs you tight* S-sorry, I really wanted to~"));
                    affection(owner, "hug");
                },
                () -> gf.say(gf.pick("Oh... okay! *blushes* Maybe later then~", "*nods quickly* That's okay! Sorry!")));
            return;
        } else if (!tier.atLeast(RelationshipTier.DATING)) {
            id = gf.getRandom().nextInt(3) == 0 ? "kiss" : "hug";
            line = id.equals("kiss") ? gf.pick("*blushes and pulls you close* ...just one, okay?", "*stands on her tiptoes* Close your eyes~")
                : gf.pick("*sneaks a hug* Hehe~ you're warm.", "Come here, you! *pulls you into a hug*");
            affectionCooldown = 4800;
        } else {
            String[] ids = {"hug", "kiss", "kiss", "hold", "back_hug"};
            id = ids[gf.getRandom().nextInt(ids.length)];
            line = switch (id) {
                case "kiss" -> gf.pick("*grabs your collar and pulls you in for a kiss*", "Kiss me, " + petName() + ". Right now.", "*cups your face* Hi. I love you. *kisses you*");
                case "back_hug" -> "*wraps her arms around you from behind* Gotcha~ you're not going anywhere.";
                case "hold" -> gf.pick("*pulls you in and just holds you* Don't move. Five more minutes.", "*melts into your arms* Mine.");
                default -> gf.pick("*tackle hug!* I missed you! ...it's been two minutes. I still missed you.", "You look like you need a hug. Come here, " + petName() + ".");
            };
            affectionCooldown = tier.atLeast(RelationshipTier.PARTNER) ? 2400 : 3600;
        }
        stillTicks = 0;
        InteractionDef def = GirlfriendContent.interaction(id);
        if (def == null) def = GirlfriendContent.interaction("hug");
        if (def == null) return;
        gf.say(line);
        if (com.beckytidus.girlfriendmod.util.ModSettings.autoScenes) gf.startInteraction(owner, def, true);
        else affectionAuto(owner, id);
    }

    /** Hug or kiss you for real (used where she used to just say "*kisses you*"). */
    /**
     * A scene she'd start on her own (no question asked). With auto scenes off (the default) she just shows it: a
     * hug or kiss emote and hearts, no scene that takes over your controls.
     */
    public void affectionAuto(ServerPlayer owner, String id) {
        if (com.beckytidus.girlfriendmod.util.ModSettings.autoScenes) {
            affection(owner, id);
            return;
        }
        if (owner.distanceToSqr(gf) > 6 * 6 || gf.isInInteraction()) return;
        if (id.contains("kiss")) sweet().kissed(owner);
        gf.getLookControl().setLookAt(owner);
        gf.triggerEmote(id.contains("kiss") ? com.beckytidus.girlfriendmod.anim.Emotes.BLOW_KISS : com.beckytidus.girlfriendmod.anim.Emotes.HUG, 40);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 100);
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2, gf.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
    }

    public void affection(ServerPlayer owner, String id) {
        InteractionDef def = GirlfriendContent.interaction(id);
        if (def != null && !gf.isInInteraction() && owner.distanceToSqr(gf) < 6 * 6) gf.startInteraction(owner, def, true);
    }

    private void pets(ServerLevel level, ServerPlayer owner) {
        if (petTarget != null) {
            if (!petTarget.isAlive() || petTarget.distanceToSqr(gf) > 20 * 20) {
                petTarget = null;
            } else if (petTarget.distanceToSqr(gf) < 2.2 * 2.2) {
                gf.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                boolean fed = false;
                if (petTarget.getHealth() < petTarget.getMaxHealth()) {
                    var pockets = gf.getStorage();
                    for (int i = 0; i < pockets.getContainerSize() && !fed; i++) {
                        ItemStack s = pockets.getItem(i);
                        if (s.is(Items.BEEF) || s.is(Items.COOKED_BEEF) || s.is(Items.PORKCHOP) || s.is(Items.COOKED_PORKCHOP) || s.is(Items.CHICKEN)
                            || s.is(Items.COOKED_CHICKEN) || s.is(Items.MUTTON) || s.is(Items.ROTTEN_FLESH) || s.is(Items.COD) || s.is(Items.SALMON)) {
                            s.shrink(1);
                            fed = true;
                        }
                    }
                    petTarget.heal(fed ? 8 : 3);
                }
                level.sendParticles(ParticleTypes.HEART, petTarget.getX(), petTarget.getY() + 1, petTarget.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
                gf.say(fed ? gf.pick("Dinner time~ *feeds " + petTarget.getName().getString() + " a treat*", "Who's hungry? Here you go, sweetie~", "Eat up! Mommy saved this for you.")
                    : gf.pick("Who's a good baby? You are~", "*scratches behind " + petTarget.getName().getString() + "'s ears* So fluffy!", "Our little family~ ♥"));
                petTarget = null;
            } else if (gf.tickCount % 40 == 0) {
                gf.getNavigation().moveTo(petTarget, 1.0);
            }
            return;
        }
        if (gf.getRandom().nextInt(45) != 0 || gf.getTarget() != null) return;
        for (TamableAnimal pet : level.getEntitiesOfClass(TamableAnimal.class, gf.getBoundingBox().inflate(10), p -> p.isAlive() && p.isOwnedBy(owner))) {
            petTarget = pet;
            gf.getNavigation().moveTo(pet, 1.0);
            return;
        }
    }

    private void fishing(ServerPlayer owner, double dist) {
        net.minecraft.world.item.Item[] fish = {Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH};
        for (int i = 0; i < fish.length; i++) {
            int n = owner.getInventory().countItem(fish[i]);
            int before = fishCounts[i];
            fishCounts[i] = n;
            if (before >= 0 && n > before && owner.fishing != null) {
                home.onYouCaught();
                gf.triggerEmote(Emotes.CHEER, 30);
                if (gf.getRandom().nextInt(5) == 0) PhoneServer.postFromHer(gf, owner, gf.pick("My fisherman caught a HUGE one today 🐟💕 #proud", "Fishing date with my favorite person 🎣♥"));
                gf.say(gf.pick("You caught one!! *claps*", "Ooh, a big one! I'll cook it for us later~", "Yay! My fisherman~", "Hehe, the fish love you almost as much as I do."));
                return;
            }
        }
        if (owner.fishing != null && dist < 10 * 10 && gf.getRandom().nextInt(40) == 0) {
            gf.say(gf.pick("*sits by the water and swings her legs* This is so peaceful.", "I'll be quiet so I don't scare the fish... *whispers* I love you.", "Fishing dates are underrated~"));
        }
    }

    private void jealous(ServerLevel level, ServerPlayer owner) {
        boolean nearVillager = !level.getEntitiesOfClass(Villager.class, owner.getBoundingBox().inflate(3)).isEmpty();
        villagerTicks = nearVillager ? villagerTicks + 20 : Math.max(0, villagerTicks - 20);
        if (villagerTicks > 600) {
            villagerTicks = -12000;
            jealousy().bump(10, "villagers");
            gf.say(gf.pick("Hmm. Who's THAT? ...Kidding~ but stay close to me, okay?", "*grabs your arm* Mine. Hehe.", "You talk to villagers more than me! *pouts* ...Okay, maybe not. Still!"));
        }
    }

    private void wishes(ServerLevel level, ServerPlayer owner, long now) {
        long day = now / 24000L;
        if (wish.isEmpty()) {
            if (day >= wishDay && gf.getRelationshipTier().atLeast(RelationshipTier.CRUSH)) {
                List<String> options = new ArrayList<>(WISHES.keySet());
                options.removeIf(w -> firsts.containsKey("wish " + w));
                if (options.isEmpty()) options = new ArrayList<>(WISHES.keySet());
                wish = options.get(gf.getRandom().nextInt(options.size()));
                wishDay = day;
                if (gf.distanceToSqr(owner) < 24 * 24) gf.say("Hey... I've always wanted to see " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(wish) + ". Will you take me someday? ♥");
                else PhoneServer.textOwner(gf, "I've always wanted to see " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(wish) + "... take me someday? ♥", false);
            }
            return;
        }
        List<ResourceKey<Biome>> keys = WISHES.get(wish);
        if (keys == null) {
            wish = "";
            return;
        }
        Holder<Biome> here = level.getBiome(gf.blockPosition());
        for (ResourceKey<Biome> k : keys) {
            if (here.is(k) && gf.distanceToSqr(owner) < 16 * 16) {
                gf.say("*gasps* " + com.beckytidus.girlfriendmod.util.GirlfriendText.A(wish) + "!! You remembered! *jumps into your arms* This is the best day ever~");
                gf.triggerEmote(Emotes.CHEER, 60);
                gf.setExpression(GirlFriendEntity.FACE_BLUSH, 160);
                level.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 1.5, gf.getZ(), 16, 0.6, 0.6, 0.6, 0.0);
                gf.addAffection(5);
                gf.addRelationship(2);
                firsts.put("wish " + wish, GameCalendar.format(GameCalendar.day(gf.level())));
                wish = "";
                wishDay = now / 24000L + 2;
                return;
            }
        }
    }

    /** Diary size at the last anniversary: what happened since is "this month" for memory lane. */
    private int annivDiaryMark;
    private long annivNightDay = -1;

    private void anniversary(ServerPlayer owner) {
        if (metDay < 0 || gf.distanceToSqr(owner) > 16 * 16) return;
        long today = GameCalendar.day(gf.level());
        long since = today - metDay;
        if (since <= 0 || since % GameCalendar.DAYS_PER_MONTH != 0) return;
        String key = String.valueOf(today);
        if (key.equals(lastAnniversary)) return;
        lastAnniversary = key;
        long months = since / GameCalendar.DAYS_PER_MONTH;
        boolean year = months % GameCalendar.MONTHS == 0;
        gf.triggerEmote(Emotes.CHEER, 60);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 200);
        // a keepsake that gets more special every time
        ItemStack gift = keepsake(months);
        if (year) {
            gf.say("Happy " + (months / 12) + "-year anniversary, " + petName() + "!!! *throws confetti* I love you more every single day ♥ This is for you~");
            gf.giveToOwner(new ItemStack(Items.CAKE));
            diary("Our " + (months / 12) + "-year anniversary!!! A whole year of us.");
        } else {
            gf.say("Happy " + months + "-month anniversary~ ♥ I made you something... *hands it over shyly*");
            diary(months + " months together today ♥");
        }
        gf.giveToOwner(gift);
        gf.addRelationship(2);
        // memory lane: the best bits since last time
        List<String> recent = new ArrayList<>();
        for (int i = Math.min(annivDiaryMark, diary.size()); i < diary.size(); i++) {
            String e = diary.get(i);
            int c = e.indexOf(": ");
            String t = c > 0 ? e.substring(c + 2) : e;
            if (!t.contains("anniversary") && !t.contains("months together")) recent.add(t);
        }
        annivDiaryMark = diary.size();
        java.util.Collections.shuffle(recent, new java.util.Random(gf.getRandom().nextLong()));
        recent.sort((x, y) -> Boolean.compare(memoryKey(y) != null, memoryKey(x) != null)); // big moments first
        if (!recent.isEmpty()) {
            String a = recent.get(0), b = recent.size() > 1 ? recent.get(1) : null;
            com.beckytidus.girlfriendmod.util.Later.run(80, () -> gf.say(gf.pick("*leans on your shoulder* Remember this " + (year ? "year" : "month") + "? ", "My favorite part of " + (year ? "this year" : "this month") + "... ")
                + lowerFirst(a)));
            if (b != null) com.beckytidus.girlfriendmod.util.Later.run(200, () -> gf.say("And " + lowerFirst(b) + " *giggles*"));
        }
        // tonight: an anniversary date night; every year: a trip
        annivNightDay = today;
        if (year) {
            Trips.Kind k = Trips.Kind.values()[gf.getRandom().nextInt(Trips.Kind.values().length)];
            com.beckytidus.girlfriendmod.util.Later.run(320, () -> gf.ask("For our anniversary... let's go on a trip! Just us. To " + k.said + "? 🥺",
                () -> gf.sayUrgent(trips().plan(owner, k)), () -> gf.say("Okay~ another time. But I'm holding you to it!")));
        }
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    /** The anniversary evening: she dresses up and sets up a candlelit date, then a slow dance. */
    private void anniversaryNight(ServerLevel level, ServerPlayer owner, double dist) {
        if (annivNightDay < 0 || GameCalendar.day(level) != annivNightDay) return;
        long t = level.getOverworldClockTime() % 24000;
        if (t < 12000 || t > 14000 || dist > 40 * 40 || gf.isInInteraction() || surprise().busy() || trips().onTrip()) return;
        annivNightDay = -1;
        gf.wearTemporarily("evening_gown:A81E3C:FFFFFF:solid;classic_stilettos:1E1E22:FFFFFF:solid", 12000);
        surprise().anniversary(level, owner);
    }

    /** Anniversary keepsakes: more special each time. */
    private ItemStack keepsake(long months) {
        String[][] k = {
            {"poppy", "A Pressed Flower", "From our first month. I pressed it in my diary."},
            {"string", "Handmade Friendship Bracelet", "Pink and white, like us. I made two~"},
            {"paper", "Love Coupon Book", "Good for: one kiss, one cuddle, one 'you're right'..."},
            {"note_block", "Our Song Music Box", "It plays our song. Okay, it plays a beep. Use your imagination~"},
            {"iron_nugget", "Silver Heart Charm", "So you carry my heart around everywhere."},
            {"gold_ingot", "Golden Heart (Half a Year!)", "Half a year of you. My heart, in gold."},
            {"amethyst_shard", "Crystal of Us", "It shines like your eyes. Cheesy? Yes. True? Also yes."},
            {"lantern", "A Little Lantern", "So you always find your way home to me."},
            {"heart_of_the_sea", "Heart of the Sea", "Because I'd cross any ocean for you."},
            {"echo_shard", "Echo of 'I Love You'", "Hold it to your ear. Hear that? That's me."},
            {"golden_apple", "Golden Apple of Forever", "For the man who has my heart: forever."},
        };
        boolean year = months % GameCalendar.MONTHS == 0;
        String[] pick = year ? (months / 12 == 1 ? new String[]{"diamond", "Diamond Promise", "One whole year. I promise you all the rest of them too."}
            : new String[]{"nether_star", "Our Star (" + months / 12 + " years)", "Every year, a new star for our sky."})
            : k[(int) Math.min(k.length - 1, Math.max(0, months - 1))];
        ItemStack s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(pick[0])));
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(pick[1] + " ♥").withColor(0xFF9FD0));
        s.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
            net.minecraft.network.chat.Component.literal(pick[2]).withColor(0xE0C8E8),
            net.minecraft.network.chat.Component.literal("— " + gf.getDisplayNameForChat() + ", " + (year ? (months / 12) + " year" + (months / 12 > 1 ? "s" : "") : months + " month" + (months > 1 ? "s" : "")) + " together").withColor(0xB8A9BE))));
        glint(s);
        return s;
    }

    public long metDay() {
        return metDay;
    }

    // ---------------------------------------------------------------- gates

    /** Opens fence gates she's walking into and closes them again behind her. */
    // ---------------------------------------------------------------- diary

    private final List<String> diary = new ArrayList<>();
    private long lastGiftDay = -10;

    private long dreamDay = -1;

    /** You fell asleep next to her and dreamed together (once a night). */
    public void dreamt() {
        long d = GameCalendar.day(gf.level());
        if (d == dreamDay) return;
        dreamDay = d;
        diary(gf.pick("We dreamed together again. Floating islands and a pink moon, and his hand in mine the whole time.",
            "I had the sweetest dream with him in it. Stars everywhere. I didn't want to wake up."));
        romance().love("time");
        gf.addRelationship(1);
    }

    public void diary(String text) {
        long d = GameCalendar.day(gf.level());
        String entry = GameCalendar.format(d) + ": " + text;
        if (!diary.isEmpty() && diary.get(diary.size() - 1).endsWith(text)) return;
        diary.add(entry);
        while (diary.size() > 150) diary.remove(0);
        noteMemory(text);
    }

    // ---------------------------------------------------------------- her big memories (about 30, repeats folded)

    /** "key\u0001count\u0001text": only the big moments, each kind once (repeats just count up). */
    private final List<String> memories = new ArrayList<>();
    private static final int MAX_MEMORIES = 30;

    /** Which big moment a diary line is, or null if it's an everyday one. Keys starting with "!" are never dropped. */
    public static String memoryKey(String t) {
        String l = t.toLowerCase(java.util.Locale.ROOT);
        if (l.contains("smoke test")) return null;
        if (l.contains("proposed")) return "!proposal";
        if (l.contains("got married")) return "!wedding";
        if (l.contains("first kiss")) return "!first kiss";
        if (l.contains("first hug")) return "!first hug";
        if (l.contains("first night together")) return "!first night";
        if (l.contains("first real date")) return "!first date";
        if (l.contains("moving my stuff") || l.contains("finally moved in")) return "moved in";
        if (l.contains("anniversary") || l.contains("months together")) return "anniversary";
        if (l.contains("went to the nether")) return "nether";
        if (l.contains("went to the end")) return "end";
        if (l.contains("tamed a bunny") || l.contains("we adopted")) return "pet:" + l.replaceAll(".*named ([a-z ]+).*", "$1").trim();
        if (l.startsWith("we found a ")) return "found:" + l.replaceAll("we found an? (.+?) at .*", "$1");
        if (l.contains("birthday")) return "birthday";
        if (l.contains("whole sunset")) return "sunset";
        if (l.contains("we made up")) return "made up";
        if (l.contains("made me soup") || l.contains("he made me soup")) return "soup";
        if (l.contains("found the treasure")) return "treasure";
        if (l.contains("letter from him")) return "his letter";
        if (l.contains("ran to get all his things")) return "rescue";
        if (l.contains("our home became")) return "home";
        if (l.contains("best day of my life")) return "best date";
        if (l.contains("surprise date")) return "surprise date";
        if (l.startsWith("our trip to")) return "trip:" + l.replaceAll("our trip to ([a-z ]+).*", "$1");
        if (l.contains("love lock")) return "love lock";
        if (l.contains("carved our initials")) return "initials";
        if (l.contains("he held me until")) return "held me";
        if (l.contains("selfie together") || l.contains("photo together")) return "photo";
        if (l.contains("explored a") && l.contains("first time")) return "explored";
        if (l.contains("love language")) return "love language";
        return null;
    }

    /** How a folded memory reads once it happened more than once (%d = how many times), or null to keep the latest. */
    private static String folded(String key, int n) {
        return switch (key) {
            case "sunset" -> "We've watched " + n + " whole sunsets together, until the stars came out";
            case "photo" -> "We've taken " + n + " pictures together. I keep every single one";
            case "explored" -> "We've explored " + n + " new places together, and I kept a souvenir from each";
            case "his letter" -> "He's written me " + n + " letters. I've read every one of them way too many times";
            case "rescue" -> "I've run to get his things back " + n + " times. Please be careful, okay?";
            case "best date" -> "We've had " + n + " perfect dates. I still can't pick a favourite";
            case "surprise date" -> "I've surprised him with " + n + " secret dates, and he found me every time";
            case "made up" -> "We've had our fights, but we always make up. " + n + " times now";
            case "held me" -> "He's held me through " + n + " bad days";
            default -> null;
        };
    }

    void noteMemory(String text) {
        String key = memoryKey(text);
        if (key == null) return;
        for (int i = 0; i < memories.size(); i++) {
            String[] f = memories.get(i).split("\u0001", 3);
            if (!f[0].equals(key)) continue;
            int n = Integer.parseInt(f[1]) + 1;
            if (key.startsWith("!")) return; // a first stays the first
            memories.remove(i);
            memories.add(key + "\u0001" + n + "\u0001" + text);
            return;
        }
        memories.add(key + "\u0001" + 1 + "\u0001" + text);
        while (memories.size() > MAX_MEMORIES) {
            int drop = 0;
            while (drop < memories.size() - 1 && memories.get(drop).startsWith("!")) drop++;
            memories.remove(drop);
        }
    }

    /** Her big memories, in her words. */
    public List<String> memories() {
        List<String> out = new ArrayList<>();
        for (String e : memories) {
            String[] f = e.split("\u0001", 3);
            if (f.length < 3) continue;
            int n = Integer.parseInt(f[1]);
            String fold = n > 1 ? folded(f[0], n) : null;
            out.add(fold != null ? fold + "." : f[2]);
        }
        return out;
    }

    /** First load of an older save: pick her big memories out of the diary she already has. */
    private void memoriesFromDiary() {
        if (!memories.isEmpty()) return;
        for (String e : diary) {
            int c = e.indexOf(": ");
            noteMemory(c > 0 ? e.substring(c + 2) : e);
        }
    }

    public List<String> diaryEntries() {
        return diary;
    }

    /** The diary for the memories timeline: "1|" (a big moment) or "0|" before each line, oldest first, trimmed to fit one packet. */
    public String timelineText() {
        List<String> parts = new ArrayList<>();
        int len = 0;
        for (int i = diary.size() - 1; i >= 0; i--) {
            String e = diary.get(i);
            int c = e.indexOf(": ");
            String words = c > 0 ? e.substring(c + 2) : e;
            String line = (memoryKey(words) != null ? "1|" : "0|") + e;
            if (len + line.length() + 1 > 28000) break;
            parts.add(0, line);
            len += line.length() + 1;
        }
        return String.join("\u0001", parts);
    }

    /** Pages for the diary book: a cover page, then the entries, newest last. */
    public List<String> diaryPages() {
        List<String> pages = new ArrayList<>();
        pages.add("\n\n   ♥ " + gf.getDisplayNameForChat() + "'s Diary ♥\n\n  Private!! (but you can read it... just this once)\n\n  Met: " + (metDay < 0 ? "?" : GameCalendar.format(metDay))
            + (engaged ? "\n  Engaged!! 💍" : ""));
        StringBuilder page = new StringBuilder();
        for (String e : diary) {
            if (page.length() + e.length() > 220 && !page.isEmpty()) {
                pages.add(page.toString());
                page.setLength(0);
            }
            page.append(e).append("\n\n");
        }
        if (!page.isEmpty()) pages.add(page.toString());
        if (diary.isEmpty()) pages.add("Nothing yet... let's make some memories together~");
        return pages;
    }

    // ---------------------------------------------------------------- arguments and making up

    private String argument;
    private int jealousCount;
    private int ignoredTexts;
    private long argueSince;

    public String metDate() {
        return metDay < 0 ? "" : String.valueOf(metDay);
    }

    public String dayMood() {
        return home.dayMood();
    }

    public boolean isUpset() {
        return argument != null;
    }

    /** She sent a text you didn't answer. */
    public void onTextIgnored() {
        ignoredTexts++;
    }

    public void onPlayerTexted(String text) {
        ignoredTexts = 0;
        String t = text.toLowerCase(java.util.Locale.ROOT);
        if (argument != null && (t.contains("sorry") || t.contains("forgive") || t.contains("apolog"))) makeUp("text");
    }

    public void startArgument(String reason, ServerPlayer owner) {
        argument = reason;
        argueSince = gf.level().getGameTime();
        gf.setSulkTicks(2400);
        gf.setMoodLevel(gf.getMoodLevel() - 15);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.POUT, 80);
        String line = switch (reason) {
            case "texts" -> gf.pick("Oh, NOW you show up? I texted you like a hundred times. You didn't answer ONE.", "*crosses arms* Were you too busy to text me back? Wow.");
            case "away" -> gf.pick("...You were gone forever. I sat here all alone. Do you even miss me?", "*turns away* I waited and waited... you didn't even say goodbye.");
            case "villagers" -> gf.pick("You know what? Go hang out with your villager friends then. Hmph!", "That's the THIRD time today. *turns her back to you* I'm not talking to you.");
            case "jealous" -> gf.pick("*turns away, crying* ...Fine. I guess I'm not worth the words. *goes to sit alone*", "I told you I was hurting and you didn't care. Hmph. *sniffles*");
            case "friends" -> gf.pick("Wow. Go date my friend then, since you like her so much! *storms off*", "I saw how you were looking at her. I'm NOT okay with it. Hmph!");
            default -> gf.pick("I'm upset with you right now.", "Hmph. Don't talk to me.");
        };
        gf.say(line);
        diary(switch (reason) {
            case "texts" -> "We had a fight. He ignored all my texts. I cried a little. Okay, a lot.";
            case "away" -> "He left me alone for SO long. I'm mad. ...I still love him though.";
            case "villagers" -> "Fought about the villagers. I know it's silly. I just want his attention.";
            case "friends" -> "He was flirting with my friend. Or it felt like it. We fought.";
            case "jealous" -> "I told him how jealous I was and he didn't comfort me. I feel so small.";
            default -> "We had a fight today.";
        });
        ignoredTexts = 0;
    }

    /** Quietly over it (no lines, no hearts): for the picture stage, which starts each scene with her calm. */
    public void settle() {
        argument = null;
        gf.setSulkTicks(0);
        if (gf.getMoodLevel() < 60) gf.setMoodLevel(60);
    }

    /** Making up: a gift, a hug, a sorry (in chat, by text, or the button), or a love letter. */
    public void makeUp(String how) {
        if (argument == null) {
            if (gf.isSulking() && !how.equals("hug")) gf.forgive();
            return;
        }
        argument = null;
        gf.setSulkTicks(0);
        gf.setMoodLevel(gf.getMoodLevel() + 20);
        gf.addAffection(3);
        gf.say(switch (how) {
            case "gift" -> gf.pick("*sniffles* ...you got me something? Okay. Okay, I forgive you. Come here.", "You're trying to buy my forgiveness... *hugs it* ...it's working.");
            case "hug" -> gf.pick("*melts into the hug* ...I can't stay mad at you. I'm sorry too.", "*hugs back tight* Don't let go yet. I missed this.");
            case "letter" -> gf.pick("*reads your letter and tears up* ...you big dummy. I love you too.", "You wrote me a letter? *hugs it to her chest* Okay. We're okay.");
            case "text" -> gf.pick("*text* ...okay. I forgive you. Come home and hug me 🥺", "Apology accepted~ ...I'm sorry I got so mad too ♥");
            default -> gf.pick("...okay. I forgive you. I'm sorry I got so upset.", "*small smile* Apology accepted. Make-up cuddles?", "Fine~ but you owe me a date.");
        });
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HUG, 40);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 160);
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 8, 0.4, 0.3, 0.4, 0.0);
        diary("We made up" + switch (how) {
            case "gift" -> " (he brought me a present)";
            case "hug" -> " with a big hug";
            case "letter" -> " (he wrote me a letter!!)";
            case "text" -> " over text";
            default -> "";
        } + ". I love him so much ♥");
    }

    private void argueTick(ServerPlayer owner, double dist) {
        if (argument == null) return;
        if (gf.getSulkTicks() < 2400) gf.setSulkTicks(2400);
        if (dist < 10 * 10 && gf.getRandom().nextInt(8) == 0)
            gf.say(gf.pick("*pointedly ignores you*", "Hmph.", "...", "*sigh* ...say sorry and maybe I'll forgive you.", "*sneaks a glance at you, then looks away*"));
        // she can't stay mad forever
        if (gf.level().getGameTime() - argueSince > 24000) makeUp("time");
    }

    // ---------------------------------------------------------------- love letters (in the love letter drawer)

    private long lastLetterDay = -10;
    private boolean replyOwed;

    private void letters(ServerLevel level, ServerPlayer owner, double dist, long now) {
        BlockPos drawer = com.beckytidus.girlfriendmod.interaction.SceneActions.find(level, gf.blockPosition(), 16,
            st -> st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.LOVE_LETTER_DRAWER));
        if (drawer == null || !(level.getBlockEntity(drawer) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity box)) return;
        String me = gf.getDisplayNameForChat();
        // read letters from you
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            boolean written = s.is(Items.WRITTEN_BOOK) || s.is(Items.WRITABLE_BOOK);
            if (!written) continue;
            var content = s.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            if (content != null && content.author().equals(me)) continue;
            box.setItem(i, ItemStack.EMPTY);
            box.setChanged();
            gf.addAffection(6);
            gf.setMoodLevel(gf.getMoodLevel() + 15);
            replyOwed = true;
            diary("I found a letter from him in our drawer. I read it five times.");
            if (argument != null) makeUp("letter");
            else if (dist < 24 * 24) gf.say(gf.pick("*finds your letter in the drawer and hugs it* You wrote to me?! ♥", "*reads your letter, blushing* ...I'm keeping this forever."));
            else PhoneServer.textFromHer(owner, gf, "I found your letter 🥺💌 I'm writing you back right now");
            return;
        }
        long day = now / 24000L;
        boolean due = replyOwed ? day >= lastLetterDay + 1 : day >= lastLetterDay + 2;
        if (!due || argument != null || !gf.getRelationshipTier().atLeast(RelationshipTier.DATING)) return;
        if (!box.add(loveLetter(owner)).isEmpty()) return;
        lastLetterDay = day;
        replyOwed = false;
        diary("I wrote him a love letter and hid it in our drawer. I hope he finds it~");
        if (dist > 24 * 24) PhoneServer.textFromHer(owner, gf, "I left something in our drawer for you 💌");
        else if (gf.getRandom().nextBoolean()) gf.say("*hums innocently* ...no reason. Maybe check the drawer later~");
    }

    private ItemStack loveLetter(ServerPlayer owner) {
        String you = gf.callName(owner), me = gf.getDisplayNameForChat();
        net.minecraft.util.RandomSource r = gf.getRandom();
        String[] openers = {"Dear " + you + ",", "My " + petName() + ",", "Hi " + you + "~", "To my favorite person,"};
        String[] bodies = {
            "I just wanted you to know that you make every day better. Even the boring ones. Especially the boring ones.",
            "Sometimes I watch you work and I think: how did I get this lucky? I still don't know. I'm not asking questions.",
            "I love the way you come home to me. I love the way you look at me. I love you. That's it. That's the letter.",
            "You're my favorite adventure. Every cave, every sunset, every silly little moment. Thank you for choosing me.",
            "When you're away I hug the pillow that smells like you. Don't tell anyone. Okay you can tell people. I love you.",
            "I hope you know how proud I am of you. You work so hard. Come rest with me tonight, okay?"};
        String memory = memoryLine();
        String[] closers = {"Forever yours,\n" + me + " ♥", "Love you to the Nether and back,\n" + me, "Yours, always and always,\n" + me + " xoxo",
            "P.S. I'm wearing the outfit you like.\n— " + me + " ♥"};
        String page1 = openers[r.nextInt(openers.length)] + "\n\n" + bodies[r.nextInt(bodies.length)];
        String page2 = (memory != null ? memory + "\n\n" : "") + (replyOwed ? "Thank you for your letter. I read it every night.\n\n" : "") + closers[r.nextInt(closers.length)];
        List<net.minecraft.server.network.Filterable<net.minecraft.network.chat.Component>> pages = List.of(
            net.minecraft.server.network.Filterable.passThrough(net.minecraft.network.chat.Component.literal(page1)),
            net.minecraft.server.network.Filterable.passThrough(net.minecraft.network.chat.Component.literal(page2)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT, new net.minecraft.world.item.component.WrittenBookContent(
            net.minecraft.server.network.Filterable.passThrough(r.nextBoolean() ? "For You ♥" : "Love Letter"), me, 0, pages, true));
        return book;
    }

    // ---------------------------------------------------------------- dates (planned on the map)

    public static final class DatePlan {
        public final int x, z;
        public final String type;
        public final long start;
        public boolean arrived;

        public DatePlan(int x, int z, String type, long start) {
            this.x = x;
            this.z = z;
            this.type = type;
            this.start = start;
        }

        String encode() {
            return x + "," + z + "," + type + "," + start;
        }

        static DatePlan decode(String s) {
            String[] p = s.split(",");
            try {
                return p.length < 4 ? null : new DatePlan(Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2], Long.parseLong(p[3]));
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private DatePlan date;
    private int dateScore;

    public DatePlan getDate() {
        return date;
    }

    public void planDate(ServerPlayer owner, int x, int z, String type) {
        if (argument != null) {
            gf.say("A date? ...After what you did? *sniff* Say sorry first.");
            return;
        }
        date = new DatePlan(x, z, type, gf.level().getGameTime());
        dateScore = 5;
        if (!gf.isFollowingOwner()) gf.toggle();
        int dist = (int) Math.sqrt(owner.distanceToSqr(x, owner.getY(), z));
        gf.say(gf.pick("A DATE?! *squeals* Give me one second to get ready!", "Yes yes YES! I'll wear something cute~", "It's a date! ♥ Lead the way, " + petName() + "~")
            + " (" + dist + " blocks away)");
        int outfit = gf.dateOutfit(type);
        if (outfit >= 0) gf.wearOutfit(outfit);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.CHEER, 40);
        diary("He asked me on " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(type) + " date!! I'm so excited.");
    }

    public void cancelDate() {
        date = null;
    }

    private void dates(ServerLevel level, ServerPlayer owner, double dist) {
        if (date == null) return;
        if (level.getGameTime() - date.start > 36000) {
            date = null;
            gf.say("Aww... I guess we're not going on our date after all. *pouts* Rain check?");
            return;
        }
        if (date.arrived || gf.isInInteraction()) return;
        double dx = owner.getX() - date.x, dz = owner.getZ() - date.z;
        double gx = gf.getX() - date.x, gz = gf.getZ() - date.z;
        if (dx * dx + dz * dz < 10 * 10 && gx * gx + gz * gz < 14 * 14) {
            date.arrived = true;
            long t = level.getOverworldClockTime() % 24000;
            boolean night = t > 13000 && t < 23000;
            String scene = switch (date.type) {
                case "stargazing" -> "date_stargaze";
                case "walk" -> "date_walk";
                case "swim" -> "date_swim";
                default -> "date_picnic";
            };
            dateScore = 5;
            if (date.type.equals("stargazing") && night) dateScore += 2;
            if (date.type.equals("picnic") && !night) dateScore += 1;
            int travelled = (int) Math.sqrt((date.x - gf.getX()) * (date.x - gf.getX())) / 50;
            dateScore += Math.min(2, travelled);
            if (!wish.isEmpty() && isWishBiome(level, owner.blockPosition())) dateScore += 2;
            if (gf.getMoodLevel() > 70) dateScore += 1;
            InteractionDef def = GirlfriendContent.interaction(scene);
            gf.say(gf.pick("We're here!! It's perfect~", "*gasps* This place is so pretty...", "You picked THIS spot? For me? *heart eyes*"));
            if (def != null) gf.startInteraction(owner, def, true);
        }
    }

    private boolean isWishBiome(ServerLevel level, BlockPos pos) {
        String b = level.getBiome(pos).getRegisteredName().replace("minecraft:", "");
        return b.contains(wish.toLowerCase(java.util.Locale.ROOT).replace(' ', '_')) || wish.toLowerCase(java.util.Locale.ROOT).contains(b.replace('_', ' '));
    }

    /** Called when a date scene finishes: rate the date. */
    public void finishDate(boolean complete) {
        if (date == null || !date.arrived) return;
        int score = Math.max(1, Math.min(10, dateScore + (complete ? 1 : -2)));
        String type = date.type;
        date = null;
        gf.say(switch (score) {
            case 10, 9 -> "That was the BEST date ever. 10 out of 10. No notes. Come here~ ♥";
            case 8, 7 -> "I'd give that " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(score) + "/10~ Next time hold my hand the WHOLE way, okay?";
            case 6, 5 -> "That was really nice. " + score + "/10! Let's do it again sometime~";
            default -> "It was... okay. " + score + "/10. *giggles* I still love you though.";
        });
        gf.addAffection(score);
        gf.setMoodLevel(gf.getMoodLevel() + score * 2);
        if (!firsts.containsKey("date")) firsts.put("date", GameCalendar.format(GameCalendar.day(gf.level())));
        diary("Our " + type + " date: " + score + "/10" + (score >= 9 ? " (best day of my life)" : score >= 7 ? ". So sweet." : ". It was nice."));
    }

    // ---------------------------------------------------------------- engagement

    private boolean engaged;

    public boolean isEngaged() {
        return engaged;
    }

    public void propose(ServerPlayer owner) {
        if (engaged) return;
        engaged = true;
        firsts.put("engaged", GameCalendar.format(GameCalendar.day(gf.level())));
        gf.say("*covers her mouth* Is that... a ring? Are you... YES. YES YES YES!!! *jumps into your arms crying* I'll marry you, " + petName() + "!!");
        gf.addAffection(30);
        gf.addRelationship(10);
        gf.setMoodLevel(100);
        if (gf.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 30, 0.8, 0.6, 0.8, 0.0);
            sl.sendParticles(ParticleTypes.FIREWORK, gf.getX(), gf.getY() + 2.5, gf.getZ(), 60, 0.6, 0.8, 0.6, 0.15);
            sl.playSound(null, gf.getX(), gf.getY(), gf.getZ(), net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_TWINKLE, net.minecraft.sounds.SoundSource.NEUTRAL, 1f, 1f);
        }
        diary("HE PROPOSED!!!!! I said yes. I'm engaged. I'm ENGAGED. 💍💍💍");
    }

    // ---------------------------------------------------------------- gifts

    /** Something she made for you. */
    /**
     * Something she made or found for you. Common gifts come often; rare ones really are rare.
     * common 70% · uncommon 22% · rare 7% · legendary 1%
     */
    public ItemStack handmadeGift() {
        net.minecraft.util.RandomSource r = gf.getRandom();
        int roll = r.nextInt(100);
        ItemStack s;
        String name;
        if (roll < 70) {
            switch (r.nextInt(7)) {
                case 0 -> { s = new ItemStack(Items.COOKIE, 8); name = "Homemade Cookies ♥"; }
                case 1 -> { s = new ItemStack(Items.PINK_TULIP, 3); name = "Pressed Flowers ♥"; }
                case 2 -> { s = new ItemStack(Items.PAPER); name = "Love Coupon: One Free Hug ♥"; glint(s); }
                case 3 -> { s = dyed(Items.LEATHER_BOOTS, 0xFFFFFF); name = "Fuzzy Socks ♥"; }
                case 4 -> { s = new ItemStack(Items.HONEY_BOTTLE); name = "Hot Cocoa ♥"; }
                case 5 -> { s = new ItemStack(Items.BREAD, 3); name = "Fresh-Baked Bread ♥"; }
                default -> { s = new ItemStack(Items.SWEET_BERRIES, 12); name = "Berries I Picked For You ♥"; }
            }
        } else if (roll < 92) {
            switch (r.nextInt(6)) {
                case 0 -> { s = dyed(Items.LEATHER_HELMET, 0xF7A8C8); name = "Flower Crown ♥"; }
                case 1 -> { s = dyed(Items.LEATHER_CHESTPLATE, 0xC0392B); name = "Hand-Knit Sweater ♥"; }
                case 2 -> { s = new ItemStack(r.nextBoolean() ? Items.MUSIC_DISC_CAT : Items.MUSIC_DISC_MELLOHI); name = "Our Mixtape ♥"; }
                case 3 -> { s = new ItemStack(Items.CAKE); name = "Cake For Us ♥"; }
                case 4 -> { s = new ItemStack(Items.PUMPKIN_PIE, 3); name = "Homemade Pie ♥"; }
                default -> { s = new ItemStack(Items.RABBIT_FOOT); name = "Lucky Charm ♥"; glint(s); }
            }
        } else if (roll < 99) {
            return rareGift(false);
        } else {
            return rareGift(true);
        }
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        return s;
    }

    /** Rare (or legendary) gifts: what she buys with the piggy bank, and the 1-in-a-hundred surprises. */
    private ItemStack rareGift(boolean legendary) {
        net.minecraft.util.RandomSource r = gf.getRandom();
        ItemStack s;
        String name;
        if (legendary) {
            switch (r.nextInt(3)) {
                case 0 -> { s = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE); name = "A Miracle, For My Miracle ♥"; }
                case 1 -> { s = new ItemStack(Items.NETHERITE_INGOT); name = "I Saved Up Forever For This ♥"; }
                default -> { s = new ItemStack(Items.ELYTRA); name = "Wings, So You Can Fly Home To Me ♥"; }
            }
        } else {
            switch (r.nextInt(5)) {
                case 0 -> { s = new ItemStack(Items.GOLDEN_APPLE, 2); name = "Saved Just For You ♥"; }
                case 1 -> { s = new ItemStack(Items.DIAMOND, 2); name = "Found These Thinking Of You ♥"; }
                case 2 -> { s = new ItemStack(Items.TOTEM_OF_UNDYING); name = "Guardian Angel ♥"; }
                case 3 -> { s = new ItemStack(Items.STRING); name = "Her Hair Ribbon ♥"; glint(s); }
                default -> { s = new ItemStack(Items.EMERALD, 8); name = "Pocket Money ♥ (don't spend it all)"; }
            }
        }
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(name));
        if (legendary) diary("I gave him something REALLY special today. " + name);
        return s;
    }

    public ItemStack boughtGift() {
        return rareGift(gf.getRandom().nextInt(10) == 0);
    }

    private static ItemStack dyed(net.minecraft.world.item.Item item, int rgb) {
        ItemStack s = new ItemStack(item);
        s.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(rgb));
        return s;
    }

    private static void glint(ItemStack s) {
        s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    public void giveHandmadeGift(ServerPlayer owner) {
        ItemStack gift = handmadeGift();
        String what = gift.getHoverName().getString();
        gf.mommyCare().gaveHim();
        if (!owner.getInventory().add(gift)) owner.drop(gift, false, net.minecraft.util.Prediction.SERVER_ONLY);
        gf.say(gf.pick("I made you something~ *hands you " + what + "*", "Surprise! " + what + " — I worked on it all week!", "*shyly holds out " + what + "* For you, " + petName() + "."));
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 120);
        diary("I gave " + gf.getOwnerName() + " " + what + ". I hope he liked it!");
    }

    /** She opens presents you wrapped for her. */
    private void presents(ServerLevel level, ServerPlayer owner, double dist) {
        if (dist > 16 * 16 || gf.isInInteraction()) return;
        BlockPos box = com.beckytidus.girlfriendmod.interaction.SceneActions.find(level, gf.blockPosition(), 12,
            st -> st.getBlock() instanceof com.beckytidus.girlfriendmod.block.PresentBlock);
        if (box == null || !(level.getBlockEntity(box) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity be)) return;
        if ("her".equals(be.from) || be.firstItem().isEmpty()) return;
        if (gf.distanceToSqr(box.getX() + 0.5, box.getY(), box.getZ() + 0.5) > 4) {
            gf.getNavigation().moveTo(box.getX() + 0.5, box.getY(), box.getZ() + 0.5, 1.1);
            return;
        }
        ItemStack gift = be.firstItem().copy();
        com.beckytidus.girlfriendmod.block.PresentBlock.open(level, box, be);
        receiveGift(owner, gift);
    }

    /** Her reaction to a gift from you (wrapped, or handed to her). */
    public void receiveGift(ServerPlayer owner, ItemStack gift) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gift.getItem()).getPath();
        String what = gift.getHoverName().getString();
        int love;
        if ("diamond_ring".equals(com.beckytidus.girlfriendmod.item.JewelryItem.kindOf(gift)) && !engaged
            && gf.getRelationshipLevel() < com.beckytidus.girlfriendmod.util.RelationshipTier.FOREVER.minLevel) {
            // a proposal only works once she's Forever Yours: she hands it back, flustered
            if (!owner.getInventory().add(gift)) owner.drop(gift, false, net.minecraft.util.Prediction.SERVER_ONLY);
            gf.say(gf.pick("*gasps and covers her face* Is that... a ring?! I- I want to say yes so bad... but ask me again when we're forever, okay? *hands it back, blushing*",
                "*stares at the ring, then at you* ...Not yet, " + petName() + ". Keep it safe. When we're forever, I'll be waiting~"));
            gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SHY, 40);
            return;
        }
        if (com.beckytidus.girlfriendmod.item.JewelryItem.isJewelry(gift)) {
            love = 15;
            gf.wearJewelry(gift);
            gf.say(gf.pick("*gasps* " + what + "?! It's gorgeous... *puts it on right away* I'm never taking it off.",
                "You made this for me?! *tears up* " + what + "... I love it. I love YOU.", "*holds it to her chest* " + what + "... this is the best gift anyone's ever given me ♥"));
        } else if (id.contains("diamond") || id.contains("emerald") || id.contains("gold") || id.contains("netherite") || id.contains("amethyst")) {
            love = 10;
            gf.say(gf.pick("*eyes sparkle* For ME? " + what + "! You spoil me~", "Oh my gosh, " + what + "! *jumps into your arms*", what + "?! ...good boy. *blushes*"));
        } else if (id.contains("flower") || id.contains("orchid") || id.contains("allium") || id.contains("daisy") || id.contains("dandelion") || id.contains("lily") || id.contains("tulip") || id.contains("rose") || id.contains("poppy")) {
            love = 7;
            gf.say(gf.pick("Flowers! *smells them* They're beautiful... like you said I am~", "*tucks one behind her ear* How do I look?", "You picked me flowers? Good boy~ *smells them*"));
        } else if (gift.has(net.minecraft.core.component.DataComponents.FOOD) || id.contains("cake") || id.contains("cookie") || id.contains("pie")) {
            love = 5;
            gf.say(gf.pick("Yummy! Let's share it~", "*takes a bite* Mmm! You know the way to my heart."));
        } else {
            love = 4;
            gf.say(gf.pick("A present! *giggles* " + what + "... I'll treasure it.", "Aww, " + what + "? It's the thought that counts and I love the thought~"));
        }
        gf.addAffection(love);
        gf.setMoodLevel(gf.getMoodLevel() + love * 2);
        gf.setExpression(GirlFriendEntity.FACE_BLUSH, 160);
        gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HAPPY, 40);
        if (gf.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, gf.getX(), gf.getY() + 2.1, gf.getZ(), 6, 0.4, 0.3, 0.4, 0.0);
        if (!com.beckytidus.girlfriendmod.item.JewelryItem.isJewelry(gift) && !gf.keepItem(gift.copy())) { /* her pockets are full; she holds it in her heart */ }
        diary(gf.getOwnerName() + " gave me " + what + "!" + (love >= 10 ? " I can't stop smiling." : ""));
        gf.makeUp("gift");
    }

    private String lastTreeDay = "";

    /** December: she leaves presents under the Christmas tree (more on Christmas day). */
    private void christmas(ServerLevel level, ServerPlayer owner, double dist) {
        long today = GameCalendar.day(level);
        if (GameCalendar.month(today) != 11 || String.valueOf(today).equals(lastTreeDay) || gf.isInInteraction()) return;
        BlockPos tree = com.beckytidus.girlfriendmod.interaction.SceneActions.find(level, gf.blockPosition(), 24, st -> st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.CHRISTMAS_TREE));
        if (tree == null) return;
        int want = GameCalendar.dayOfMonth(today) == 6 ? 3 : 1;
        int placed = 0;
        for (int i = 0; i < 24 && placed < want; i++) {
            BlockPos p = tree.offset(gf.getRandom().nextInt(5) - 2, 0, gf.getRandom().nextInt(5) - 2);
            if (p.equals(tree) || !level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)) continue;
            net.minecraft.world.item.DyeColor[] paper = {net.minecraft.world.item.DyeColor.RED, net.minecraft.world.item.DyeColor.GREEN, net.minecraft.world.item.DyeColor.PINK, net.minecraft.world.item.DyeColor.LIGHT_BLUE};
            level.setBlock(p, com.beckytidus.girlfriendmod.registry.ItemRegistry.PRESENT.defaultBlockState()
                .setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.COLOR, paper[gf.getRandom().nextInt(paper.length)])
                .setValue(com.beckytidus.girlfriendmod.block.FurnitureBlock.FACING, net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(gf.getRandom())), 3);
            if (level.getBlockEntity(p) instanceof com.beckytidus.girlfriendmod.block.StorageBlockEntity be) {
                be.add(handmadeGift());
                be.from = "her";
                placed++;
            }
        }
        if (placed == 0) return;
        lastTreeDay = String.valueOf(today);
        if (dist < 24 * 24) gf.say(gf.pick("*hides something under the tree* No peeking until you're ready~", "I left something under the tree for you ♥ Merry Christmas, " + petName() + "!"));
        else PhoneServer.textFromHer(owner, gf, "I left something under the tree for you 🎄🎁 no peeking!");
    }

    // ---------------------------------------------------------------- fireplace and little hobbies around the house

    private boolean litFireplace;
    private BlockPos hobbyPos;

    private long fireworksDay = -1;

    /** New Year's Eve, just before midnight, when you're together: fireworks. */
    private void newYearsEve(ServerLevel level, ServerPlayer owner, double dist) {
        if (gf.tickCount % 100 != 53 || dist > 32 * 32) return;
        long day = com.beckytidus.girlfriendmod.util.GameCalendar.day(level);
        if (day == fireworksDay || !"New Year's Eve".equals(com.beckytidus.girlfriendmod.util.GameCalendar.holiday(day))) return;
        long t = level.getOverworldClockTime() % 24000L;
        if (t < 17200 || t > 18500) return;
        fireworksDay = day;
        gf.say(gf.pick("It's almost midnight! Look up, look up!", "Happy New Year, {pet}! Here's to another one together.").replace("{pet}", gf.petName()));
        com.beckytidus.girlfriendmod.util.Fireworks.show(level, owner);
    }

    /** At the vanity, the easel or her plushie right now. */
    public boolean busyWithHobby() {
        return hobbyPos != null;
    }
    private String hobby;
    private int hobbyTicks;

    private void fireplace(ServerLevel level, double dist, long now) {
        long t = level.getOverworldClockTime() % 24000;
        boolean night = t > 12500 && t < 23500;
        BlockPos fp = com.beckytidus.girlfriendmod.interaction.SceneActions.find(level, gf.blockPosition(), 16, st -> st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.FIREPLACE));
        if (fp == null) return;
        boolean lit = level.getBlockState(fp).getValue(com.beckytidus.girlfriendmod.block.LitFurnitureBlock.LIT);
        if (night && dist < 24 * 24 && !lit && !litFireplace && !gf.isInInteraction()) {
            com.beckytidus.girlfriendmod.block.LitFurnitureBlock.setLit(level, fp, true);
            litFireplace = true;
            gf.say(gf.pick("*lights the fireplace* There~ cozy time.", "It's getting chilly... I lit the fire for us ♥", "*crackle* Come sit by the fire with me?"));
        } else if (!night && litFireplace) {
            if (lit) com.beckytidus.girlfriendmod.block.LitFurnitureBlock.setLit(level, fp, false);
            litFireplace = false;
        }
    }

    private boolean painting;

    private void hobbies(ServerLevel level, ServerPlayer owner, double dist) {
        if (hobbyPos != null) {
            hobbyTicks -= 20;
            if (gf.isFollowingOwner() || gf.isInInteraction() || hobbyTicks <= 0) {
                if (painting && hobbyTicks <= 0) home.paintSession(level, owner, hobbyPos, dist);
                painting = false;
                hobbyPos = null;
                return;
            }
            BlockState hs = level.getBlockState(hobbyPos);
            if (painting && hs.getBlock() instanceof com.beckytidus.girlfriendmod.block.EaselBlock) {
                // in front of the canvas, facing it, brush in hand
                BlockPos spot = com.beckytidus.girlfriendmod.block.EaselBlock.painterSpot(hobbyPos, hs);
                double ds = gf.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
                if (ds > 0.6 * 0.6) {
                    gf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.8);
                    if (ds < 1.5 * 1.5 && !gf.getNavigation().isInProgress()) gf.snapTo(spot.getX() + 0.5, gf.getY(), spot.getZ() + 0.5, gf.getYRot(), 0);
                } else {
                    gf.getNavigation().stop();
                    float yaw = hs.getValue(com.beckytidus.girlfriendmod.block.EaselBlock.FACING).getOpposite().toYRot();
                    gf.setYRot(yaw);
                    gf.setYBodyRot(yaw);
                    gf.setYHeadRot(yaw);
                    gf.getLookControl().setLookAt(hobbyPos.getX() + 0.5, hobbyPos.getY() + 0.9, hobbyPos.getZ() + 0.5);
                    if (gf.getEmoteTicks() <= 0 && gf.getRandom().nextInt(3) == 0)
                        gf.triggerEmote(gf.getRandom().nextInt(4) == 0 ? com.beckytidus.girlfriendmod.anim.Emotes.THINK : com.beckytidus.girlfriendmod.anim.Emotes.WRITE, 60);
                    if (hobby != null) {
                        if (dist < 16 * 16) gf.say(hobby);
                        hobby = null;
                    }
                }
                return;
            }
            double d = gf.distanceToSqr(hobbyPos.getX() + 0.5, hobbyPos.getY(), hobbyPos.getZ() + 0.5);
            if (d > 2.5 * 2.5) {
                gf.getNavigation().moveTo(hobbyPos.getX() + 0.5, hobbyPos.getY(), hobbyPos.getZ() + 0.5, 0.8);
            } else {
                gf.getNavigation().stop();
                gf.getLookControl().setLookAt(hobbyPos.getX() + 0.5, hobbyPos.getY() + 0.8, hobbyPos.getZ() + 0.5);
                if (hobby != null) {
                    if (dist < 16 * 16) gf.say(hobby);
                    if (hobby.contains("teddy")) gf.triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.HAPPY, 40);
                    hobby = null;
                }
            }
            return;
        }
        if (gf.tickCount % 600 != 0 || gf.isFollowingOwner() || gf.isSitting() || gf.isInInteraction() || isWatchingTv() || !routine.id().isEmpty()) return;
        if (gf.isZoneWorking() && gf.getZoneJob() != GirlFriendEntity.JOB_LOUNGE) return;
        if (gf.getRandom().nextInt(3) != 0) return;
        BlockPos p = com.beckytidus.girlfriendmod.interaction.SceneActions.find(level, gf.blockPosition(), 14, st ->
            st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.VANITY) || st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.MIRROR)
                || st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.PLUSHIE)
                || (!home.paintedToday() && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("easel")));
        if (p == null) return;
        BlockState st = level.getBlockState(p);
        hobbyPos = p;
        hobbyTicks = 400;
        boolean away = dist > 32 * 32;
        painting = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().equals("easel");
        if (painting) {
            hobbyTicks = 900;
            hobby = gf.pick("*sets up her canvas* Don't peek! It's a surprise~", "*dabs paint on the canvas* Hmm... a little more pink...", "*paints with her tongue sticking out in concentration*");
        } else if (st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.VANITY))
            hobby = gf.pick("*puts on lip gloss* Gotta look cute for you~", "*brushes her hair at the vanity* ...one hundred strokes~", "*tries a new eyeshadow* Hmm, pink or purple?");
        else if (st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.MIRROR))
            hobby = gf.pick("*fixes her hair in the mirror*", "*checks her outfit* Cute. Very cute.", "*makes a kissy face at the mirror* ...don't look!");
        else
            hobby = away ? "*hugs the teddy bear tight* ...it's not as warm as you." : gf.pick("*squeezes the teddy bear* He's soft~ but you're softer.", "*boops the plushie's nose*");
    }

    // ---------------------------------------------------------------- TV while you're away

    private BlockPos tvPos;
    private boolean tvTurnedOn;

    public boolean isWatchingTv() {
        return tvPos != null;
    }

    private void tv(ServerLevel level, double dist) {
        boolean away = dist > 32 * 32;
        if (tvPos != null) {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(tvPos);
            if (!(st.getBlock() instanceof com.beckytidus.girlfriendmod.block.TvBlock)) {
                tvPos = null;
                return;
            }
            if (!away || gf.isFollowingOwner()) {
                if (tvTurnedOn && st.getValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT))
                    level.setBlock(tvPos, st.setValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT, false), 3);
                tvPos = null;
                tvTurnedOn = false;
                if (!away) gf.say(gf.pick("*turns off the TV* You're home! The blueberry puppy show can wait~", "I was watching the blueberry puppy! ...but you're cuter. Hi ♥",
                    "*clicks the TV off and runs over* Finally! I missed you."));
                return;
            }
            if (!st.getValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT)) {
                level.setBlock(tvPos, st.setValue(com.beckytidus.girlfriendmod.block.TvBlock.LIT, true), 3);
                tvTurnedOn = true;
            }
            BlockPos spot = com.beckytidus.girlfriendmod.block.TvBlock.watchSpot(st, tvPos);
            if (gf.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 2.0)
                gf.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.7);
            gf.getLookControl().setLookAt(tvPos.getX() + 0.5, tvPos.getY() + 0.7, tvPos.getZ() + 0.5);
            if (gf.getRandom().nextInt(12) == 0)
                level.sendParticles(gf.getRandom().nextBoolean() ? net.minecraft.core.particles.ParticleTypes.HEART : net.minecraft.core.particles.ParticleTypes.NOTE,
                    gf.getX(), gf.getY() + 2.1, gf.getZ(), 1, 0.2, 0.1, 0.2, 0);
            return;
        }
        if (!away || gf.isFollowingOwner() || gf.isSitting() || gf.tickCount % 200 != 0) return;
        if (gf.isZoneWorking() && gf.getZoneJob() != GirlFriendEntity.JOB_LOUNGE) return;
        BlockPos base = gf.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-10, -3, -10), base.offset(10, 3, 10))) {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof com.beckytidus.girlfriendmod.block.TvBlock) {
                tvPos = p.immutable();
                tvTurnedOn = false;
                return;
            }
        }
    }

    private void gates(ServerLevel level) {
        BlockPos at = gf.blockPosition();
        if (gf.getNavigation().isInProgress()) {
            var path = gf.getNavigation().getPath();
            BlockPos next = path != null && !path.isDone() ? path.getNextNodePos() : null;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof com.beckytidus.girlfriendmod.block.SlidingDoorBlock && !s.getValue(com.beckytidus.girlfriendmod.block.SlidingDoorBlock.OPEN)
                    && (next == null || next.distSqr(p) <= 2)) {
                    com.beckytidus.girlfriendmod.block.SlidingDoorBlock.setOpen(level, p, true);
                    openedGates.add(p.immutable());
                    continue;
                }
                if (s.getBlock() instanceof FenceGateBlock && !s.getValue(FenceGateBlock.OPEN) && (next == null || next.distSqr(p) <= 2)) {
                    level.setBlock(p, s.setValue(FenceGateBlock.OPEN, true), 10);
                    level.playSound(null, p, net.minecraft.sounds.SoundEvents.FENCE_GATE_OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
                    openedGates.add(p.immutable());
                }
            }
        }
        for (var it = openedGates.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            if (p.distToCenterSqr(gf.position()) < 2.5 * 2.5) continue;
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof com.beckytidus.girlfriendmod.block.SlidingDoorBlock) {
                com.beckytidus.girlfriendmod.block.SlidingDoorBlock.setOpen(level, p, false);
                it.remove();
                continue;
            }
            if (s.getBlock() instanceof FenceGateBlock && s.getValue(FenceGateBlock.OPEN)) {
                level.setBlock(p, s.setValue(FenceGateBlock.OPEN, false), 10);
                level.playSound(null, p, net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
            }
            it.remove();
        }
    }
}
