package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import com.beckytidus.girlfriendmod.dialogue.CaretakerLines;
import com.beckytidus.girlfriendmod.anim.AnimChannel;
import com.beckytidus.girlfriendmod.anim.Emotes;
import com.beckytidus.girlfriendmod.interaction.ClientInteractions;
import com.beckytidus.girlfriendmod.interaction.CravingTracker;
import com.beckytidus.girlfriendmod.interaction.GatherGoal;
import com.beckytidus.girlfriendmod.interaction.GirlfriendInventory;
import com.beckytidus.girlfriendmod.interaction.InteractionDef;
import com.beckytidus.girlfriendmod.interaction.InteractionSession;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import com.beckytidus.girlfriendmod.dialogue.HugAndHitResponses;
import com.beckytidus.girlfriendmod.dialogue.WaitAndFollowLines;
import com.beckytidus.girlfriendmod.registry.FemaleNames;
import com.beckytidus.girlfriendmod.registry.GirlfriendSkins;
import com.beckytidus.girlfriendmod.util.GirlfriendText;
import com.beckytidus.girlfriendmod.util.RelationshipTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import com.beckytidus.girlfriendmod.config.GirlfriendConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class GirlFriendEntity extends PathfinderMob {
    private static final int PHRASE_MIN_INTERVAL_TICKS = 1200;
    private static final int GIFT_MIN_INTERVAL_TICKS = 2400;
    private static final int SELF_HEAL_INTERVAL_TICKS = 800;
    private static final int SENSE_INTERVAL_TICKS = 400;
    private static final int SENSE_COOLDOWN_TICKS = 2400;
    private static final int OWNER_HEAL_COOLDOWN_TICKS = 2400;
    private static final int POUT_COOLDOWN_TICKS = 60;
    private static final int SULK_TICKS = 600;
    private static final int PICKUP_MESSAGE_COOLDOWN_TICKS = 200;
    private static final double TELEPORT_DISTANCE = 32.0;
    private static final double SENSE_RANGE = 16.0;
    private static final double HUG_KISS_RANGE = 2.5;
    private static final int HUG_KISS_COOLDOWN_TICKS = 600;
    private static final int HUNGER_DECAY_INTERVAL = 1200;
    private static final Identifier BOND_DAMAGE_ID = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "bond_damage");
    private static final Identifier BOND_HEALTH_ID = Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "bond_health");

    public static final int EMOTE_NONE = Emotes.NONE;
    public static final int EMOTE_CROUCH = Emotes.CROUCH;
    public static final int EMOTE_NOD = Emotes.NOD;
    public static final int EMOTE_HUG = Emotes.HUG;
    public static final int EMOTE_KISS = Emotes.KISS;
    public static final int EMOTE_DANCE = Emotes.DANCE;
    public static final int EMOTE_WAVE = Emotes.WAVE;
    public static final int EMOTE_HIGHFIVE = Emotes.HIGHFIVE;
    public static final int EMOTE_POUT = Emotes.POUT;

    private static final EntityDataAccessor<String> SKIN_OWNER_NAME = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<ResolvableProfile> SKIN_PROFILE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.RESOLVABLE_PROFILE);
    private static final EntityDataAccessor<String> TEXTURE_VARIANT = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DISPLAY_NAME = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FOLLOWING = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GIFTS_ENABLED = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FRIENDLY_FIRE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SULK_TICKS_DATA = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AFFECTION = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HUNGER = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMOTE_TYPE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMOTE_TICKS = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RELATIONSHIP_LEVEL = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOOD_LEVEL = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EMOTE_SEQ = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> INTERACTION_ID = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> INTERACTION_STAGE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> INTERACTION_SEQ = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INTERACTION_PARTNER = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> INTERACTION_PLAYER_YAW = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> PENDING_ASK = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> CRAVING_LEVEL = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> CLOTHES = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    /** What she's doing at home right now ("watering the plants"), shown when you look at her. */
    private static final EntityDataAccessor<String> ROUTINE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    /** All 9 wardrobe slots (encoded pieces, "|" between, empty = nothing) for the dress-up screen. */
    private static final EntityDataAccessor<String> WARDROBE_SIG = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> PROFILE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> EXPRESSION = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    /** Holding hands / being carried (see Closeness), and with whom (player entity id). */
    private static final EntityDataAccessor<Integer> CLOSENESS = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLOSENESS_PARTNER = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ZONE_JOB = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ZONE_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> OUTFITS = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> LOVE_METER = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LOVE_HOLD = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> GATHER_MODE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> BUST_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> REAR_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);
    /** Her bust and rear shapes (see content.FigureShapes), separate from the sizes. */
    private static final EntityDataAccessor<Integer> BUST_SHAPE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BELLY_SHAPE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    /** Her hands and feet (FigureShapes.HANDS) and nail polish (FigureShapes.NAILS). */
    private static final EntityDataAccessor<Integer> HANDS_FEET = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NAIL_COLOR = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    /** Her jewelry (FigureShapes.JEWELRY): bracelets, anklets and rings, with shaped hands and feet. */
    private static final EntityDataAccessor<Integer> JEWELRY = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> REAR_SHAPE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HIPS_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> WAIST_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> THIGH_SIZE = SynchedEntityData.defineId(GirlFriendEntity.class, EntityDataSerializers.FLOAT);

    /** Client only: animation players for her resting pose (sit, sulk) and her current action. */
    public final AnimChannel clientBaseAnim = new AnimChannel();
    public final AnimChannel clientActionAnim = new AnimChannel();
    public final AnimChannel clientPulseAnim = new AnimChannel();
    public float clientSquish;
    public float clientSquishTime = -1f;
    /** Things she keeps for you (her worn/held items live in the normal equipment slots). */
    private final SimpleContainer storage = new SimpleContainer(GirlfriendInventory.STORAGE_SIZE);
    /** Her backpack (pack mule upgrade): 27 more slots once you give her an Adventurer's Backpack. */
    private final SimpleContainer backpack = new SimpleContainer(27);
    private boolean hasBackpack;
    private int reviveHoldTicks;

    public SimpleContainer getBackpack() {
        return hasBackpack ? backpack : null;
    }

    public boolean giveBackpack() {
        if (hasBackpack) return false;
        hasBackpack = true;
        refreshClothes();
        return true;
    }
    /** Clothes: top, bottom, socks, shoes, accessory, outfit, then pajamas (bed), cold weather and swimwear. */
    private final SimpleContainer wardrobe = new SimpleContainer(com.beckytidus.girlfriendmod.interaction.Wardrobe.SIZE);
    /** Her closet (the Closet block): clothes she owns but isn't wearing. */
    private final SimpleContainer closet = new SimpleContainer(com.beckytidus.girlfriendmod.interaction.Wardrobe.CLOSET);
    private String clothesContext = "";
    private int lastBirthdayYear = -1;
    /** While she wears your jacket: the accessory she had on before (encoded piece, "" = none). */
    private String beforeHisJacket = null;
    private int pendingMorning;
    private int expressionTicks;
    public int clientNextBlink;
    public int clientBlinkUntil;
    /** Client: where her eyes look (see ClothesTextures.GAZE_SHIFT), until when, and when she next glances around. */
    public int clientGaze, clientGazeUntil, clientNextGlance;
    public float clientIrisL = 2, clientIrisR = 0, clientIrisY, clientEyeTime = -1;
    private final com.beckytidus.girlfriendmod.interaction.LifeEvents life = new com.beckytidus.girlfriendmod.interaction.LifeEvents(this);
    private final com.beckytidus.girlfriendmod.interaction.Asks asks = new com.beckytidus.girlfriendmod.interaction.Asks(this);

    public com.beckytidus.girlfriendmod.interaction.Asks asks() {
        return asks;
    }

    /** Ask the owner a yes/no question face to face (she walks up; Yes/No appears on their screen). */
    public boolean ask(String question, Runnable yes, Runnable no) {
        return getOwner() instanceof net.minecraft.server.level.ServerPlayer sp && asks.ask(sp, question, yes, no);
    }
    public com.beckytidus.girlfriendmod.interaction.MommyCare mommyCare() {
        return mommyCare;
    }

    private final com.beckytidus.girlfriendmod.interaction.MommyCare mommyCare = new com.beckytidus.girlfriendmod.interaction.MommyCare(this);
    private final com.beckytidus.girlfriendmod.interaction.Roleplay roleplay = new com.beckytidus.girlfriendmod.interaction.Roleplay(this);

    public com.beckytidus.girlfriendmod.interaction.Roleplay roleplay() {
        return roleplay;
    }
    /** Her area: columns (x, z packed like BlockPos.asLong with y = 0) she stays in when told to wait. */
    private final java.util.Set<Long> zone = new java.util.HashSet<>();
    private String zoneDim = "";

    // ---------------------------------------------------------------- one girl across all worlds (util.HerProfile)
    private String soul = "";
    private long herStamp;

    public String soul() {
        if (soul.isEmpty()) soul = java.util.UUID.randomUUID().toString();
        return soul;
    }

    public void setSoul(String s) {
        soul = s == null ? "" : s;
    }

    public long herStamp() {
        return herStamp;
    }

    public void setHerStamp(long t) {
        herStamp = t;
    }

    private static final java.util.Set<String> WORLD_KEYS = java.util.Set.of("home", "activeHome", "homeLevel", "decor", "decorSeason", "shelve", "place",
        "date", "tripCamp", "loveSpot", "loveVisit", "x.treasure", "cz.corner", "cz.bowl", "cz.decorated", "cz.decorDay", "bd.tree", "bd.tb");

    /** Life data that belongs to one world (homes, her corner, the love tree...), not to her. */
    private static boolean worldKey(String k) {
        return WORLD_KEYS.contains(k) || k.startsWith("h.") || k.startsWith("bp.") || k.startsWith("hol.");
    }

    private static String lifeLines(String data, boolean world) {
        StringBuilder b = new StringBuilder();
        for (String line : data.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            if (worldKey(line.substring(0, eq)) == world) b.append(line).append('\n');
        }
        return b.toString();
    }

    /** She catches up with everything she lived through in another world, keeping this world's places. */
    public void becomeProfile(net.minecraft.nbt.CompoundTag profile) {
        double x = getX(), y = getY(), z = getZ();
        float yr = getYRot(), xr = getXRot();
        String localLife = life.save();
        java.util.List<Long> keepZone = new java.util.ArrayList<>(zone);
        String keepDim = zoneDim, keepSunDim = sunsetDim;
        int keepJob = entityData.get(ZONE_JOB);
        net.minecraft.world.phys.Vec3 keepSun = sunsetSpot;
        float keepSunYaw = sunsetYaw;
        if (session != null && getOwner() instanceof ServerPlayer sp) session.stop(sp);
        net.minecraft.nbt.CompoundTag tag = profile.copy();
        tag.remove("UUID");
        load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, registryAccess(), tag));
        snapTo(x, y, z, yr, xr);
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        zone.clear();
        zone.addAll(keepZone);
        zoneDim = keepDim;
        entityData.set(ZONE_JOB, keepJob);
        entityData.set(ZONE_SIZE, zone.size());
        sunsetSpot = keepSun;
        sunsetYaw = keepSunYaw;
        sunsetDim = keepSunDim;
        life.load(lifeLines(life.save(), false) + lifeLines(localLife, true));
    }

    /** Only one of her: if another copy of the same her is here (a locket and a profile both brought her), the newer copy steps back. */
    private boolean dedupe() {
        if (getOwnerUUID() == null || soul.isEmpty()) return false;
        for (GirlFriendEntity o : level().getEntitiesOfClass(GirlFriendEntity.class, getBoundingBox().inflate(512),
            g -> g != this && !(g instanceof FriendEntity) && soul.equals(g.soul) && getOwnerUUID().equals(g.getOwnerUUID()))) {
            if (o.getId() < getId()) {
                discard();
                return true;
            }
        }
        return false;
    }

    /** Fresh in a new world: forget the other world's places. */
    public void clearWorldPlaces() {
        zone.clear();
        zoneDim = "";
        entityData.set(ZONE_JOB, 0);
        entityData.set(ZONE_SIZE, 0);
        sunsetSpot = null;
        sunsetDim = "";
        life.load(lifeLines(life.save(), false));
    }
    /** How often each outfit was worn during a finished interaction (her favorite = the one you cuddle most in). */
    private final java.util.Map<String, Integer> outfitMoments = new java.util.HashMap<>();
    private final CravingTracker craving = new CravingTracker(this);
    @Nullable
    private InteractionSession session;
    @Nullable
    private long lastInventoryLineTick = -100;
    /** Set by GatherGoal while she's harvesting something. */
    public boolean gathering;
    private static final int WORRY_COOLDOWN_TICKS = 1400;
    private long lastWorryTick = -WORRY_COOLDOWN_TICKS;

    @Nullable
    private EntityReference<LivingEntity> ownerRef;
    private long lastPhraseTick;
    private long lastGiftTick;
    private long lastSelfHealTick;
    private long lastSenseTick;
    private long lastSenseMessageTick = -SENSE_COOLDOWN_TICKS;
    private long lastOwnerHealTick = -OWNER_HEAL_COOLDOWN_TICKS;
    private long lastDeathSaveDay = -1;
    private long lastPoutTick = -POUT_COOLDOWN_TICKS;
    private long lastPickupMessageTick = -PICKUP_MESSAGE_COOLDOWN_TICKS;
    private long lastHungerDecayTick;
    private long lastInteractionTick;
    private long lastGoodnightDay = -1;
    private int hugKissCooldown;
    private boolean wasFarFromOwner = true;
    private int announcedTier = -1;

    public GirlFriendEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.setCanPickUpLoot(true);
    }

    public static AttributeSupplier.Builder createGirlfriendAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 35.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // she opens doors (and closes them behind her); fence gates are handled in LifeEvents
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
        this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, false) {
            @Override
            public boolean canUse() {
                return withinGuardRange() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return withinGuardRange() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new FollowOwnerGoal());
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new PickFlowerGoal());
        this.goalSelector.addGoal(4, new GatherGoal(this));
        this.goalSelector.addGoal(4, new com.beckytidus.girlfriendmod.zone.ZoneGoal(this));
        this.goalSelector.addGoal(5, new WanderOffGoal());
        // Only potter about while she's with you; "wait here" means stay put.
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return isFollowingOwner() && !isSitting() && !isSulking() && !isInInteraction() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new DefendOwnerGoal());
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, true) {
            @Override
            public boolean canUse() {
                // when told to wait or sit she does not go looking for fights
                return !isHoldingPosition() && super.canUse();
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN_OWNER_NAME, "");
        builder.define(SKIN_PROFILE, ResolvableProfile.Static.EMPTY);
        builder.define(TEXTURE_VARIANT, "default");
        builder.define(DISPLAY_NAME, "");
        builder.define(OWNER, Optional.empty());
        builder.define(SITTING, false);
        builder.define(FOLLOWING, true);
        builder.define(FRIENDLY_FIRE, false);
        builder.define(GIFTS_ENABLED, true);
        builder.define(SULK_TICKS_DATA, 0);
        builder.define(AFFECTION, 50);
        builder.define(HUNGER, 80);
        builder.define(EMOTE_TYPE, 0);
        builder.define(EMOTE_TICKS, 0);
        builder.define(RELATIONSHIP_LEVEL, 0);
        builder.define(MOOD_LEVEL, 50);
        builder.define(EMOTE_SEQ, 0);
        builder.define(INTERACTION_ID, "");
        builder.define(INTERACTION_STAGE, "");
        builder.define(INTERACTION_SEQ, 0);
        builder.define(INTERACTION_PARTNER, -1);
        builder.define(INTERACTION_PLAYER_YAW, 0f);
        builder.define(PENDING_ASK, "");
        builder.define(CRAVING_LEVEL, 0);
        builder.define(LOVE_METER, 0);
        builder.define(CLOTHES, "");
        builder.define(ROUTINE, "");
        builder.define(WARDROBE_SIG, "");
        builder.define(OUTFITS, "");
        builder.define(PROFILE, "");
        builder.define(ZONE_JOB, 0);
        builder.define(EXPRESSION, 0);
        builder.define(CLOSENESS, 0);
        builder.define(CLOSENESS_PARTNER, -1);
        builder.define(ZONE_SIZE, 0);
        builder.define(LOVE_HOLD, false);
        builder.define(BUST_SIZE, 0f); // new girlfriends start without; change it in Look
        builder.define(REAR_SIZE, 1f);
        builder.define(BUST_SHAPE, 0);
        builder.define(BELLY_SHAPE, 0);
        builder.define(HANDS_FEET, 1);
        builder.define(NAIL_COLOR, 0);
        builder.define(JEWELRY, 0);
        builder.define(REAR_SHAPE, 0);
        builder.define(HIPS_SIZE, 1f);
        builder.define(WAIST_SIZE, 1f);
        builder.define(THIGH_SIZE, 1f);
        builder.define(GATHER_MODE, 0);
    }

    /** Mommy mode (from the mommy potion): she's 3 blocks tall and looks after you, until the game time mommyUntil. */
    public boolean mommy;
    public long mommyUntil;

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        EntityReference.store(ownerRef, output, "Owner");
        output.putInt("RelationshipLevel", getRelationshipLevel());
        output.putString("CustomName", getPlayerCustomName());
        output.putBoolean("IsFollowing", isFollowingOwner());
        output.putLong("LastPhraseTick", lastPhraseTick);
        output.putLong("LastGiftTick", lastGiftTick);
        output.putLong("LastHealTick", lastSelfHealTick);
        output.putString("TextureVariant", getTextureVariant());
        output.putBoolean("Sitting", isSitting());
        output.putInt("MoodLevel", getMoodLevel());
        output.putString("SkinOwnerName", getSkinOwnerName());
        output.store("SkinProfile", ResolvableProfile.CODEC, getSkinProfile());
        output.putInt("Affection", getAffection());
        output.putInt("Hunger", getHunger());
        output.putLong("LastHungerDecayTick", lastHungerDecayTick);
        output.putBoolean("FriendlyFire", isFriendlyFire());
        output.putBoolean("GiftsEnabled", isGiftsEnabled());
        output.putInt("SulkTicks", getSulkTicks());
        output.putString("Jewelry", jewelry);
        output.putLong("LastDeathSaveDay", lastDeathSaveDay);
        output.putLong("LastGoodnightDay", lastGoodnightDay);
        java.util.List<ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < storage.getContainerSize(); i++) items.add(storage.getItem(i));
        output.store("Storage", ItemStack.OPTIONAL_CODEC.listOf(), items);
        java.util.List<ItemStack> worn = new java.util.ArrayList<>();
        for (int i = 0; i < wardrobe.getContainerSize(); i++) worn.add(wardrobe.getItem(i));
        output.store("Wardrobe", ItemStack.OPTIONAL_CODEC.listOf(), worn);
        java.util.List<ItemStack> closetItems = new java.util.ArrayList<>();
        for (int i = 0; i < closet.getContainerSize(); i++) closetItems.add(closet.getItem(i));
        output.store("Closet", ItemStack.OPTIONAL_CODEC.listOf(), closetItems);
        java.util.List<ItemStack> bagItems = new java.util.ArrayList<>();
        for (int i = 0; i < backpack.getContainerSize(); i++) bagItems.add(backpack.getItem(i));
        output.store("Backpack", ItemStack.OPTIONAL_CODEC.listOf(), bagItems);
        output.putBoolean("HasBackpack", hasBackpack);
        output.putBoolean("Mommy", mommy);
        output.putLong("MommyUntil", mommyUntil);
        output.putString("Outfits", entityData.get(OUTFITS));
        output.putString("Hair", hair);
        output.putString("Roleplay", roleplay.save());
        // what she's wearing for now (wedding dress, towel, a costume, a photoshoot look) and for how much longer: a save
        // and reload took it off
        long tempLeft = tempOutfit == null || tempOutfit.isEmpty() ? 0 : tempOutfitUntil - level().getGameTime();
        if (tempLeft > 0) {
            output.putString("TempOutfit", tempOutfit);
            output.putLong("TempOutfitLeft", tempLeft);
        }
        if (!(this instanceof FriendEntity)) output.putString("Mind", com.beckytidus.girlfriendmod.talk.Mind.of(getUUID()).save());
        output.putString("Profile", entityData.get(PROFILE));
        // NBT strings max out at 64 KB, so her life data is saved in pieces
        String lifeData = life.save();
        java.util.List<String> lifeParts = new java.util.ArrayList<>();
        for (int i = 0; i < lifeData.length(); i += 16000) lifeParts.add(lifeData.substring(i, Math.min(lifeData.length(), i + 16000)));
        output.store("LifeParts", com.mojang.serialization.Codec.STRING.listOf(), lifeParts);
        output.store("Zone", com.mojang.serialization.Codec.LONG.listOf(), new java.util.ArrayList<>(zone));
        output.putString("ZoneDim", zoneDim);
        output.putLong("LoveDay", loveDay);
        if (sunsetSpot != null) {
            output.putDouble("SunsetX", sunsetSpot.x);
            output.putDouble("SunsetY", sunsetSpot.y);
            output.putDouble("SunsetZ", sunsetSpot.z);
            output.putFloat("SunsetYaw", sunsetYaw);
            output.putString("SunsetDim", sunsetDim);
        }
        output.putLong("OutfitPickDay", outfitPickDay);
        output.putInt("OutfitPickWindow", outfitPickWindow);
        output.putInt("LovedToday", lovedToday);
        output.putInt("ZoneJob", entityData.get(ZONE_JOB));
        output.putInt("BirthdayYear", lastBirthdayYear);
        if (beforeHisJacket != null) output.putString("BeforeHisJacket", beforeHisJacket);
        StringBuilder moments = new StringBuilder();
        outfitMoments.forEach((k, v) -> moments.append(k).append('=').append(v).append('\n'));
        output.putString("OutfitMoments", moments.toString());
        output.putString("Craving", craving.save());
        output.putFloat("BustSize", getBustSize());
        output.putFloat("RearSize", getRearSize());
        output.putInt("BustShape", getBustShape());
        output.putInt("BellyShape", getBellyShape());
        output.putInt("HandsFeet", getHandsFeet());
        output.putInt("NailColor", getNailColor());
        output.putInt("BodyJewelry", getBodyJewelry());
        if (!setUp.isEmpty()) output.putString("GfSetUp", setUp.save());
        output.putInt("RearShape", getRearShape());
        output.putFloat("HipsSize", getHipsSize());
        output.putFloat("WaistSize", getWaistSize());
        output.putFloat("ThighSize", getThighSize());
        output.putInt("GatherMode", getGatherMode());
        output.putString("GfSoul", soul());
        output.putLong("GfStamp", herStamp);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setOwnerReference(EntityReference.readWithOldOwnerConversion(input, "Owner", this.level()));
        setRelationshipLevel(input.getIntOr("RelationshipLevel", 0));
        announcedTier = RelationshipTier.of(getRelationshipLevel()).ordinal();
        setPlayerCustomName(input.getStringOr("CustomName", ""));
        entityData.set(FOLLOWING, input.getBooleanOr("IsFollowing", true));
        lastPhraseTick = input.getLongOr("LastPhraseTick", 0);
        lastGiftTick = input.getLongOr("LastGiftTick", 0);
        lastSelfHealTick = input.getLongOr("LastHealTick", 0);
        setTextureVariant(input.getStringOr("TextureVariant", "default"));
        entityData.set(SITTING, input.getBooleanOr("Sitting", false));
        setMoodLevel(input.getIntOr("MoodLevel", 50));
        entityData.set(SKIN_OWNER_NAME, input.getStringOr("SkinOwnerName", ""));
        input.read("SkinProfile", ResolvableProfile.CODEC).ifPresent(p -> entityData.set(SKIN_PROFILE, p));
        setAffection(input.getIntOr("Affection", 50));
        setHunger(input.getIntOr("Hunger", 80));
        lastHungerDecayTick = input.getLongOr("LastHungerDecayTick", 0);
        entityData.set(FRIENDLY_FIRE, input.getBooleanOr("FriendlyFire", false));
        entityData.set(GIFTS_ENABLED, input.getBooleanOr("GiftsEnabled", true));
        entityData.set(SULK_TICKS_DATA, input.getIntOr("SulkTicks", 0));
        jewelry = input.getStringOr("Jewelry", "");
        lastDeathSaveDay = input.getLongOr("LastDeathSaveDay", -1);
        lastGoodnightDay = input.getLongOr("LastGoodnightDay", -1);
        entityData.set(OUTFITS, input.getStringOr("Outfits", ""));
        hair = input.getStringOr("Hair", "");
        roleplay.load(input.getStringOr("Roleplay", ""));
        tempOutfit = input.getStringOr("TempOutfit", "");
        tempOutfitLeftOnLoad = input.getLongOr("TempOutfitLeft", 0L);
        if (!(this instanceof FriendEntity)) com.beckytidus.girlfriendmod.talk.Mind.loaded(getUUID(), input.getStringOr("Mind", ""));
        entityData.set(PROFILE, input.getStringOr("Profile", ""));
        soul = input.getStringOr("GfSoul", soul);
        herStamp = input.getLongOr("GfStamp", herStamp);
        java.util.Optional<java.util.List<String>> lifeParts = input.read("LifeParts", com.mojang.serialization.Codec.STRING.listOf());
        life.load(lifeParts.map(l -> String.join("", l)).orElseGet(() -> input.getStringOr("Life", "")));
        zone.clear();
        input.read("Zone", com.mojang.serialization.Codec.LONG.listOf()).ifPresent(zone::addAll);
        zoneDim = input.getStringOr("ZoneDim", "");
        loveDay = input.getLongOr("LoveDay", -1L);
        sunsetDim = input.getStringOr("SunsetDim", "");
        sunsetSpot = sunsetDim.isEmpty() ? null : new net.minecraft.world.phys.Vec3(input.getDoubleOr("SunsetX", 0), input.getDoubleOr("SunsetY", 0), input.getDoubleOr("SunsetZ", 0));
        sunsetYaw = input.getFloatOr("SunsetYaw", 90f);
        outfitPickDay = input.getLongOr("OutfitPickDay", -1L);
        outfitPickWindow = input.getIntOr("OutfitPickWindow", -1);
        lovedToday = input.getIntOr("LovedToday", 0);
        entityData.set(ZONE_JOB, input.getIntOr("ZoneJob", 0));
        entityData.set(ZONE_SIZE, zone.size());
        lastBirthdayYear = input.getIntOr("BirthdayYear", -1);
        String bj = input.getStringOr("BeforeHisJacket", "\u0000");
        beforeHisJacket = bj.equals("\u0000") ? null : bj;
        outfitMoments.clear();
        for (String line : input.getStringOr("OutfitMoments", "").split("\n")) {
            int eq = line.lastIndexOf('=');
            if (eq > 0) {
                try {
                    outfitMoments.put(line.substring(0, eq), Integer.parseInt(line.substring(eq + 1)));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        input.read("Closet", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), closet.getContainerSize()); i++) closet.setItem(i, list.get(i));
        });
        input.read("Wardrobe", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), wardrobe.getContainerSize()); i++) wardrobe.setItem(i, list.get(i));
        });
        hasBackpack = input.getBooleanOr("HasBackpack", false);
        mommy = input.getBooleanOr("Mommy", false);
        mommyUntil = input.getLongOr("MommyUntil", 0);
        input.read("Backpack", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < list.size() && i < backpack.getContainerSize(); i++) backpack.setItem(i, list.get(i));
        });
        input.read("Storage", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), storage.getContainerSize()); i++) storage.setItem(i, list.get(i));
        });
        craving.load(input.getStringOr("Craving", ""));
        setBustSize(input.getFloatOr("BustSize", 0.4f));
        setRearSize(input.getFloatOr("RearSize", 1f));
        setBustShape(input.getIntOr("BustShape", 0));
        setBellyShape(input.getIntOr("BellyShape", 0));
        setHandsFeet(input.getIntOr("HandsFeet", 1));
        setNailColor(input.getIntOr("NailColor", 0));
        setBodyJewelry(input.getIntOr("BodyJewelry", 0));
        setUp = com.beckytidus.girlfriendmod.interaction.SetUp.Placed.load(input.getStringOr("GfSetUp", ""));
        setRearShape(input.getIntOr("RearShape", 0));
        setHipsSize(input.getFloatOr("HipsSize", 1f));
        setWaistSize(input.getFloatOr("WaistSize", 1f));
        setThighSize(input.getFloatOr("ThighSize", 1f));
        entityData.set(GATHER_MODE, Math.clamp(input.getIntOr("GatherMode", 0), 0, GatherGoal.NAMES.length - 1));
        applyBondAttributes();
    }

    // ---------------------------------------------------------------- equipment

    private static boolean isEquippable(ItemStack stack) {
        return stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR)
            || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS)
            || stack.is(Items.SHIELD) || stack.is(Items.TRIDENT);
    }

    @Override
    public boolean wantsToPickUp(ServerLevel level, ItemStack stack) {
        return level.getGameRules().get(GameRules.MOB_GRIEFING) && canPickUpLoot() && isEquippable(stack);
    }

    @Override
    @Nullable
    public net.minecraft.tags.TagKey<Item> getPreferredWeaponType() {
        return ItemTags.SWORDS;
    }

    @Override
    public void onEquipItem(EquipmentSlot slot, ItemStack oldStack, ItemStack newStack) {
        super.onEquipItem(slot, oldStack, newStack);
        if (level().isClientSide() || newStack.isEmpty() || oldStack.isEmpty() == false) return;
        long now = getWorldTime();
        if (now - lastPickupMessageTick < PICKUP_MESSAGE_COOLDOWN_TICKS) return;
        lastPickupMessageTick = now;
        say("Ooh, " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(newStack.getHoverName().getString()) + "! I'm keeping this~");
        setMoodLevel(getMoodLevel() + 5);
        spawnHeartParticles();
    }

    // ---------------------------------------------------------------- owner

    @Nullable
    public Player getOwner() {
        return EntityReference.getLivingEntity(ownerRef, level()) instanceof Player p ? p : null;
    }

    @Nullable
    public UUID getOwnerUUID() {
        return entityData.get(OWNER).map(EntityReference::getUUID).orElse(null);
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner != null && owner.equals(player.getUUID());
    }

    public boolean hasOwner() {
        return entityData.get(OWNER).isPresent();
    }

    public void setOwner(@Nullable Player player) {
        setOwnerReference(player != null ? EntityReference.of((LivingEntity) player) : null);
        if (player != null) setPersistenceRequired();
    }

    private void setOwnerReference(@Nullable EntityReference<LivingEntity> ref) {
        this.ownerRef = ref;
        entityData.set(OWNER, Optional.ofNullable(ref));
    }

    /** Never fight the person she loves, whatever the AI goals think. */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof Player p && isOwnedBy(p)) return;
        if (target instanceof GirlFriendEntity other && getOwnerUUID() != null && getOwnerUUID().equals(other.getOwnerUUID())) return;
        super.setTarget(target);
    }

    // ---------------------------------------------------------------- talking

    /** The last thing she asked you (so a plain "yes"/"no" in chat answers it). */
    private String lastQuestion = "";
    private long lastQuestionTick;

    public String recentQuestion() {
        return getWorldTime() - lastQuestionTick < 1800 ? lastQuestion : "";
    }

    public void clearQuestion() {
        lastQuestion = "";
    }

    private long lastSpoke = -1000;

    /** Chit-chat: dropped if she spoke in the last few seconds (talk_gap_seconds in settings.json), so she never floods the chat. */
    public void say(String message) {
        long now = level().getGameTime();
        if (now - lastSpoke < com.beckytidus.girlfriendmod.util.ModSettings.talkGapSeconds * 20L) return;
        if (getOwner() instanceof Player o && tooBusyToChat(o)) {
            // he's building, fighting or in a chest: keep the newest line and say it once he's free
            heldLine = message;
            heldAt = now;
            return;
        }
        sayUrgent(message);
    }

    /** Her latest chit-chat line while he was busy, said when he's free (dropped if it's over 30 seconds old). */
    private String heldLine = "";
    private long heldAt;

    /** Building fast, in a fight, or using a chest / furnace: not the time for chit-chat. */
    public static boolean tooBusyToChat(Player o) {
        if (com.beckytidus.girlfriendmod.util.BuildPeace.building(o)) return true;
        if (o.containerMenu != o.inventoryMenu) return true;
        if (o.getLastHurtByMob() != null && o.tickCount - o.getLastHurtByMobTimestamp() < 100) return true;
        return o.getLastHurtMob() != null && o.tickCount - o.getLastHurtMobTimestamp() < 100;
    }

    private void sayHeldLine() {
        if (heldLine.isEmpty()) return;
        long now = level().getGameTime();
        if (now - heldAt > 600) {
            heldLine = "";
            return;
        }
        if (getOwner() instanceof Player o && tooBusyToChat(o)) return;
        if (now - heldAt < 60) return; // a moment after he's free, not the same second
        String line = heldLine;
        heldLine = "";
        say(line);
    }

    /** Test hook: the line she's holding back, or "". */
    public String testHeldLine() {
        return heldLine;
    }

    private static final java.util.regex.Pattern ACTION = java.util.regex.Pattern.compile("\\*([^*]{1,80})\\*");
    private static final java.util.regex.Pattern AFFECTION_ACT = java.util.regex.Pattern.compile(
        "(?i)\\b(hugs?|hugging|kiss(es|ing)?|smooch(es)?|pecks?|cuddles?|snuggles?|nuzzles?|squeezes|tackle-hugs?|tackles|holds you|wraps (her|both) arms)\\b");
    private static final java.util.regex.Pattern KISSY = java.util.regex.Pattern.compile("(?i)\\b(kiss(es|ing)?|smooch(es)?|pecks?)\\b");
    /** A hug (0) or kiss (1) she's on her way to give you, and when she gives up. */
    private int pendingAffection = -1;
    private long pendingAffectionUntil;

    /**
     * "*giggles*", "*hides her face*", "*runs up and hugs you*": she does it for real instead of typing it. Hugs and
     * kisses aimed at you are given for real (she runs over if you're within 16 blocks); every other action plays as
     * an emote (the first one in the line) with a blush or wink where it fits. The action text is removed.
     */
    private String actOutAffection(String message, ServerPlayer owner) {
        java.util.regex.Matcher m = ACTION.matcher(message);
        StringBuilder out = new StringBuilder();
        boolean free = !isInInteraction() && !isSleeping() && !isPassenger();
        boolean affectionDone = false, emoteDone = false;
        while (m.find()) {
            String act = m.group(1);
            String low = act.toLowerCase(java.util.Locale.ROOT);
            boolean atYou = low.contains("you") || act.trim().split("\\s+").length <= 2;
            if (!affectionDone && free && owner.distanceToSqr(this) <= 16 * 16 && atYou && AFFECTION_ACT.matcher(act).find() && !low.contains("blow")
                && !low.contains("your arm") && !low.contains("your hand")) {
                affectionDone = true;
                emoteDone = true;
                giveAffection(owner, KISSY.matcher(act).find() && getRelationshipTier().atLeast(RelationshipTier.DATING) ? 1 : 0);
            } else if (!emoteDone) {
                emoteDone = true;
                com.beckytidus.girlfriendmod.anim.ActionAnims.Act a = com.beckytidus.girlfriendmod.anim.ActionAnims.of(act);
                if (free && a.emote() != com.beckytidus.girlfriendmod.anim.Emotes.NONE) triggerEmote(a.emote(), a.ticks());
                if (a.face() == 1) setExpression(FACE_BLUSH, 90);
                else if (a.face() == 2) setExpression(FACE_WINK, 30);
            }
            m.appendReplacement(out, "");
        }
        m.appendTail(out);
        return com.beckytidus.girlfriendmod.util.GirlfriendText.spoken(message, out.toString());
    }


    /** Hug (0) or kiss (1) you now if she's close, else run over and do it when she gets there. */
    private void giveAffection(ServerPlayer owner, int kind) {
        getLookControl().setLookAt(owner, 30f, 30f);
        if (owner.distanceToSqr(this) <= 2.2 * 2.2) {
            triggerEmote(kind == 1 ? EMOTE_KISS : EMOTE_HUG, 40);
            spawnHeartParticles();
            pendingAffection = -1;
        } else {
            pendingAffection = kind;
            pendingAffectionUntil = level().getGameTime() + 200;
            getNavigation().moveTo(owner, 1.35);
        }
    }

    private void tickPendingAffection() {
        if (pendingAffection < 0) return;
        if (!(getOwner() instanceof ServerPlayer owner) || owner.level() != level() || isInInteraction() || level().getGameTime() > pendingAffectionUntil) {
            pendingAffection = -1;
            return;
        }
        if (owner.distanceToSqr(this) <= 2.2 * 2.2) {
            getNavigation().stop();
            giveAffection(owner, pendingAffection);
        } else if (tickCount % 10 == 0) getNavigation().moveTo(owner, 1.35);
    }

    /** Always said: warnings, answers to you, the love meter filling up. */
    public void sayUrgent(String message) {
        speak(message, true);
    }

    /** Her answer to something you said: always comes through, even while you build. */
    public void sayReply(String message) {
        speak(message, false);
    }

    private void speak(String message, boolean buildGate) {
        // when you're away she doesn't talk out loud: you only hear from her by text
        if (!(getOwner() instanceof ServerPlayer near) || near.level() != level() || near.distanceToSqr(this) > 32 * 32) return;
        // while you're building she doesn't ask for things (warnings and answers still come through)
        if (buildGate && com.beckytidus.girlfriendmod.util.BuildPeace.building(near) && message.strip().replaceAll("[~!.♥ ]+$", "").endsWith("?")) return;
        String moment = com.beckytidus.girlfriendmod.network.VoicePayload.moment(message);
        message = actOutAffection(message, near);
        if (message.isBlank() || message.matches("[~!.♥ ]*")) return; // nothing left to say: she just did it
        lastSpoke = level().getGameTime();
        String trimmed = message.strip().replaceAll("[~!.♥ ]+$", "");
        if (trimmed.endsWith("?")) {
            lastQuestion = message;
            lastQuestionTick = getWorldTime();
        }
        if (getOwner() instanceof ServerPlayer owner) {
            owner.sendSystemMessage(GirlfriendText.speech(getDisplayNameForChat(), message));
            if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(owner, com.beckytidus.girlfriendmod.network.VoicePayload.TYPE))
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(owner, new com.beckytidus.girlfriendmod.network.VoicePayload(getId(), moment));
        }
    }

    /** Something she does: played as an emote now, not typed. */
    public void narrate(String action) {
        if (getOwner() instanceof ServerPlayer owner && owner.level() == level() && owner.distanceToSqr(this) <= 32 * 32) {
            actOutAffection("*" + action + "*", owner);
        }
    }

    public void playCute(SoundEvent sound, float pitch) {
        if (level() instanceof ServerLevel sl) {
            sl.playSound(null, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, 0.6f, pitch);
        }
    }

    public void onChatResponse() {
        addRelationship(1);
        setMoodLevel(getMoodLevel() + 3);
        addAffection(2);
        spawnHeartParticles();
    }

    // ---------------------------------------------------------------- particles

    public void spawnHeartParticles() {
        spawnParticles(ParticleTypes.HEART, 4);
    }

    public void spawnParticles(ParticleOptions type, int count) {
        if (!(level() instanceof ServerLevel sw)) return;
        for (int i = 0; i < count; i++) {
            double x = getX() + (getRandom().nextDouble() - 0.5) * getBbWidth();
            double y = getY() + getBbHeight() * 0.8 + getRandom().nextDouble() * 0.3;
            double z = getZ() + (getRandom().nextDouble() - 0.5) * getBbWidth();
            sw.sendParticles(type, x, y, z, 1, 0.2, 0.2, 0.2, 0.0);
        }
    }

    public long getWorldTime() {
        return this.level() instanceof ServerLevel sl ? sl.getGameTime() : 0;
    }

    // ---------------------------------------------------------------- sulking (replaces "attack the owner")

    public boolean isSulking() {
        return getSulkTicks() > 0;
    }

    /** Kept for older call sites: she is never hostile to her owner any more, only upset. */
    public boolean isAngeredAtOwner() {
        return isSulking();
    }

    public int getSulkTicks() {
        return entityData.get(SULK_TICKS_DATA);
    }

    private void startSulking() {
        entityData.set(SULK_TICKS_DATA, SULK_TICKS);
        triggerEmote(EMOTE_POUT, 60);
    }

    public void forgive() {
        if (life.isUpset()) {
            life.makeUp("sorry");
            return;
        }
        if (!isSulking()) return;
        entityData.set(SULK_TICKS_DATA, 0);
        say(pick("...Okay. I forgive you. Just be gentle, okay?", "Hmph. Fine. You're lucky you're cute.", "Apology accepted~ Come here."));
        triggerEmote(EMOTE_HUG, 40);
        spawnHeartParticles();
    }

    // ---------------------------------------------------------------- goals

    private class FollowOwnerGoal extends Goal {
        private static final double START_DISTANCE = 6.0;
        private static final double STOP_DISTANCE = 2.5;
        private int recalcTicks;

        @Override
        public boolean canUse() {
            Player owner = getOwner();
            if (owner == null || !isFollowingOwner() || owner.isSpectator() || isSitting() || isSulking() || isInInteraction()) return false;
            if (gathering && distanceToSqr(owner) < 14 * 14) return false;
            return distanceToSqr(owner) > START_DISTANCE * START_DISTANCE;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = getOwner();
            if (owner == null || !isFollowingOwner() || isSitting() || isSulking() || isInInteraction()) return false;
            return distanceToSqr(owner) > STOP_DISTANCE * STOP_DISTANCE;
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public void stop() {
            getNavigation().stop();
            setSprinting(false);
        }

        @Override
        public void tick() {
            Player owner = getOwner();
            if (owner == null) return;
            getLookControl().setLookAt(owner, 10.0F, getMaxHeadXRot());
            if (--recalcTicks > 0) return;
            recalcTicks = 10;
            boolean far = distanceToSqr(owner) > 12 * 12;
            setSprinting(far);
            getNavigation().moveTo(owner, far ? 1.25 : 1.0);
        }
    }

    private class DefendOwnerGoal extends Goal {
        private static final double DEFEND_RANGE = 16.0;

        @Nullable
        private LivingEntity findThreat() {
            Player owner = getOwner();
            if (owner == null || owner.isSpectator()) return null;
            if (distanceToSqr(owner) > DEFEND_RANGE * DEFEND_RANGE) return null;
            LivingEntity attacker = owner.getLastHurtByMob();
            if (attacker != null && attacker.isAlive() && !(attacker instanceof GirlFriendEntity)
                    && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100) {
                return attacker;
            }
            for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DEFEND_RANGE), m -> m != GirlFriendEntity.this && m.getTarget() == owner)) {
                return mob;
            }
            return null;
        }

        @Override
        public boolean canUse() {
            if (isHoldingPosition() || getTarget() != null || isInInteraction()) return false;
            return findThreat() != null;
        }

        @Override
        public void start() {
            LivingEntity threat = findThreat();
            if (threat == null) return;
            setTarget(threat);
            if (getRandom().nextFloat() < 0.4f) {
                say(pick("Hey! Hands off my person!", "I've got you, don't worry!", "Nobody hurts you while I'm here!", "Leave them alone!"));
            }
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    /** Wanders to a nearby flower, picks a copy of it and brings it to you. */
    private class PickFlowerGoal extends Goal {
        private static final int RANGE = 8;
        @Nullable
        private BlockPos flower;

        @Override
        public boolean canUse() {
            Player owner = getOwner();
            if (!giftsActive() || !GirlfriendConfig.get().pickFlowers) return false;
            if (owner == null || !isFollowingOwner() || isSitting() || isSulking() || getTarget() != null || isInInteraction()) return false;
            if (distanceToSqr(owner) > 16 * 16) return false;
            if (getWorldTime() - lastGiftTick < scaledGiftInterval(GIFT_MIN_INTERVAL_TICKS)) return false;
            if (getRandom().nextInt(400) != 0) return false;
            if (com.beckytidus.girlfriendmod.city.Here.cityWorld(level())) return false; // (not out of the city's planters)
            flower = findFlower();
            return flower != null;
        }

        @Override
        public void start() {
            if (flower != null) getNavigation().moveTo(flower.getX() + 0.5, flower.getY(), flower.getZ() + 0.5, 0.8);
        }

        @Override
        public boolean canContinueToUse() {
            return flower != null && !getNavigation().isDone() && getTarget() == null;
        }

        @Override
        public void stop() {
            if (flower != null && distanceToSqr(flower.getX() + 0.5, flower.getY(), flower.getZ() + 0.5) < 3 * 3) {
                BlockState state = level().getBlockState(flower);
                Item item = state.getBlock().asItem();
                if (state.is(BlockTags.FLOWERS) && item != Items.AIR) {
                    triggerEmote(EMOTE_CROUCH, 20);
                    lastGiftTick = getWorldTime();
                    ItemStack gift = new ItemStack(item);
                    giveToOwner(gift);
                    narrate("picked you " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(gift.getHoverName().getString()) + " ✿");
                    playCute(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f);
                    addAffection(1);
                }
            }
            flower = null;
        }

        @Nullable
        private BlockPos findFlower() {
            BlockPos center = blockPosition();
            BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
            for (int attempt = 0; attempt < 40; attempt++) {
                mutable.set(center.getX() + getRandom().nextInt(RANGE * 2 + 1) - RANGE,
                    center.getY() + getRandom().nextInt(5) - 2,
                    center.getZ() + getRandom().nextInt(RANGE * 2 + 1) - RANGE);
                if (level().getBlockState(mutable).is(BlockTags.SMALL_FLOWERS)) return mutable.immutable();
            }
            return null;
        }
    }

    private class WanderOffGoal extends Goal {
        private int wanderTicks;

        @Override
        public boolean canUse() {
            Player owner = getOwner();
            if (owner == null || !isFollowingOwner() || isSitting() || getTarget() != null || isInInteraction()) return false;
            if (distanceToSqr(owner) > 8 * 8) return false;
            return getRandom().nextInt(600) == 0;
        }

        @Override
        public void start() {
            wanderTicks = 0;
            double angle = getRandom().nextDouble() * Math.PI * 2;
            double dist = 3 + getRandom().nextDouble() * 5;
            getNavigation().moveTo(getX() + Math.cos(angle) * dist, getY(), getZ() + Math.sin(angle) * dist, 0.7);
        }

        @Override
        public boolean canContinueToUse() {
            return wanderTicks++ < 120 && getTarget() == null && !getNavigation().isDone();
        }
    }

    // ---------------------------------------------------------------- tick

    /** How long her ticks take (server), for the build's performance check. */
    public static long perfNanos, perfTicks, perfMaxNanos;

    @Override
    public void tick() {
        if (this.level().isClientSide()) {
            tickInner();
            return;
        }
        if (tempOutfitLeftOnLoad > 0) { // (a temporary outfit from the save: its time runs on from now)
            tempOutfitUntil = level().getGameTime() + tempOutfitLeftOnLoad;
            tempOutfitLeftOnLoad = 0;
            refreshClothes();
        }
        long t0 = System.nanoTime();
        try {
            tickInner();
            if (session == null && !setUp.isEmpty() && tickCount % 20 == 0) takeBackSetUp(); // left over (the game closed mid-scene)
            com.beckytidus.girlfriendmod.util.LookExport.tick(this);
            com.beckytidus.girlfriendmod.interaction.MommyMode.tick(this);
        } finally {
            long d = System.nanoTime() - t0;
            perfNanos += d;
            perfTicks++;
            if (d > perfMaxNanos && tickCount > 40) perfMaxNanos = d;
        }
    }

    private void tickInner() {
        super.tick();
        if (this.level().isClientSide()) {
            ClientInteractions.track(this);
            return;
        }
        com.beckytidus.girlfriendmod.interaction.Closeness.tick(this);
        if (!(this instanceof FriendEntity) && tickCount % 40 == 21) whereTick();
        if (!(this instanceof FriendEntity)) {
            com.beckytidus.girlfriendmod.util.HerProfile.tick(this);
            if (tickCount % 100 == 53 && dedupe()) return;
        }
        musicTick();
        if (session != null) session.tick();
        // never left frozen in a scene's pose (tilted, half lying) once the scene itself is gone
        else if (tickCount % 20 == 3 && isInInteraction()) {
            com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[girlfriend] cleared a leftover scene pose: {}", getInteractionId());
            clearInteractionState();
        }
        tickPendingAffection();
        if (tickCount % 20 == 7) refreshClothes();
        if (tickCount % 20 == 11) sayHeldLine();
        if (tickCount % 200 == 11 && !(this instanceof FriendEntity)) morningOutfit();
        if (tickCount % 20 == 11 && session == null && isInWall()) unstick();
        if (tickCount % 400 == 13) checkBirthday();
        if (tickCount % 20 == 17 && !(this instanceof FriendEntity)) com.beckytidus.girlfriendmod.interaction.Meals.tick(this);
        if (tickCount % 20 == 11 && !(this instanceof FriendEntity)) roleplay.tick();
        if (tickCount % 600 == 37 && !(this instanceof FriendEntity) && getOwner() instanceof ServerPlayer talkOwner && level() instanceof ServerLevel talkLevel) {
            // her day, for "how was your day?"
            var mind = com.beckytidus.girlfriendmod.talk.Mind.of(getUUID());
            com.beckytidus.girlfriendmod.talk.Mind.own(talkOwner.getUUID(), getUUID());
            String doing = com.beckytidus.girlfriendmod.phone.PhoneServer.activityOf(this);
            if (!doing.equals("upset")) mind.herDid(com.beckytidus.girlfriendmod.util.GameCalendar.day(talkLevel), doing.equals("out") ? "following" : doing);
            mind.lastTier = Math.min(5, getRelationshipTier().ordinal());
            mind.lastMood = getMoodLevel();
        }
        mommyCare.tick();
        life.tick();
        if (!level().isClientSide()) {
            asks.tick();
            if (reviveHoldTicks > 0 && --reviveHoldTicks == 0 && getOwner() instanceof net.minecraft.server.level.ServerPlayer rp) {
                life.affectionAuto(rp, "hold");
                sayLater(pick("*catches you and holds you tight* I've got you... I've got you. Don't scare me like that.", "*holding you* You're okay. I'm here."), 30);
            }
            if (laterLine != null && --laterTicks <= 0) {
                sayUrgent(laterLine);
                laterLine = null;
            }
        }
        if (expressionTicks > 0 && --expressionTicks == 0) entityData.set(EXPRESSION, 0);
        if (tickCount % 40 == 3 && getOwner() != null) com.beckytidus.girlfriendmod.phone.PhoneServer.track(this, getOwner().getUUID());
        if (pendingMorning > 0 && --pendingMorning == 0 && session == null && getOwner() instanceof ServerPlayer morningOwner) {
            // a different wake-up each morning: her stretch-and-kiss, spooning, or pulling you onto her tummy
            String[] wakeUps = {"good_morning", "morning_spoon", "morning_tummy"};
            InteractionDef morning = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(wakeUps[getRandom().nextInt(wakeUps.length)]);
            if (morning == null) morning = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction("good_morning");
            if (!com.beckytidus.girlfriendmod.util.ModSettings.autoScenes) {
                life.affectionAuto(morningOwner, "kiss");
                say(pick("Good morning, sleepyhead~ *kisses your cheek*", "*stretches and snuggles into you* Mmm... morning~", "Morning, baby~ did you sleep okay?"));
            } else if (morning != null && startInteraction(morningOwner, morning, true) != null) say(pick("Good morning, sleepyhead~", "*stretches* Morning!"));
            life.sweet().breakfastInBed(morningOwner);
        }
        if (getPlayerCustomName().isEmpty()) {
            setPlayerCustomName(FemaleNames.pickRandom(getRandom()));
        }
        if (getSkinOwnerName().isEmpty() && ("default".equals(getTextureVariant()) || getTextureVariant().isEmpty())) {
            setTextureVariant(GirlfriendSkins.pickRandomTextureVariant(getRandom()));
        }

        tickEmote();
        enforceHoldPosition();
        Player owner = getOwner();
        if (owner == null) return;
        setPersistenceRequired();
        long now = getWorldTime();

        if (isFollowingOwner() && !isSitting() && owner.level() == level() && owner.distanceToSqr(this) > TELEPORT_DISTANCE * TELEPORT_DISTANCE && owner.onGround()) {
            teleportTo(owner.getX(), owner.getY(), owner.getZ());
            getNavigation().stop();
        }

        if (isSulking()) {
            int left = getSulkTicks() - 1;
            entityData.set(SULK_TICKS_DATA, left);
            if (left % 40 == 0) spawnParticles(ParticleTypes.ANGRY_VILLAGER, 1);
            if (left == 0) {
                say(pick("...I'm not mad anymore. Just don't do that again.", "Okay, I'm done pouting. Hug?", "Hmph. Fine, I missed you."));
                spawnHeartParticles();
            }
            getNavigation().stop();
            return;
        }

        if (hugKissCooldown > 0) hugKissCooldown--;
        if (now - lastHungerDecayTick >= HUNGER_DECAY_INTERVAL) {
            setHunger(getHunger() - 2);
            lastHungerDecayTick = now;
            if (getHunger() == 20) say(pick("My tummy's rumbling... got a snack?", "I'm getting hungry~ Cake? Pie? Anything?"));
            if (getHunger() < 20) setMoodLevel(getMoodLevel() - 1);
        }

        double distToOwner = owner.distanceToSqr(this);
        if (wasFarFromOwner && distToOwner < 64.0 && getEmoteTicks() <= 0 && getTarget() == null && !isInInteraction()) {
            wasFarFromOwner = false;
            triggerEmote(EMOTE_WAVE, 30);
            say(pick("There you are! I missed you~", "Hiii! Over here!", "You're back!"));
        }
        if (distToOwner > 400.0) wasFarFromOwner = true;

        if (!isInInteraction() && !ownerBusy(owner) && distToOwner < HUG_KISS_RANGE * HUG_KISS_RANGE && hugKissCooldown <= 0 && getTarget() == null && getRandom().nextFloat() < 0.003f) {
            hugKissCooldown = HUG_KISS_COOLDOWN_TICKS;
            boolean kiss = getRelationshipTier().atLeast(RelationshipTier.DATING) && getRandom().nextBoolean();
            triggerEmote(kiss ? EMOTE_KISS : EMOTE_HUG, 40); // no text: she just does it
            getLookControl().setLookAt(owner, 30f, 30f);
            spawnHeartParticles();
            addAffection(1);
        }
        if (!isInInteraction() && getEmoteTicks() <= 0 && getRandom().nextFloat() < 0.002f) idleMove();

        int phraseInterval = Math.max(PHRASE_MIN_INTERVAL_TICKS, 2400 - getRelationshipLevel() * 12);
        if (now - lastPhraseTick >= phraseInterval && getRandom().nextFloat() < 0.02f) {
            say(randomIdleLine(owner));
            addRelationship(1);
            lastPhraseTick = now;
        }

        int giftInterval = scaledGiftInterval(Math.max(GIFT_MIN_INTERVAL_TICKS, 6000 - getRelationshipLevel() * 36));
        if (giftsActive() && now - lastGiftTick >= giftInterval && getRandom().nextFloat() < 0.02f) {
            giveRandomGift();
            lastGiftTick = now;
        }

        if (getHealth() < getMaxHealth() * 0.7 && now - lastSelfHealTick >= SELF_HEAL_INTERVAL_TICKS) {
            heal(5.0f);
            lastSelfHealTick = now;
        }

        if (getRelationshipTier().atLeast(RelationshipTier.PARTNER) && distToOwner < 10 * 10
                && owner.getHealth() < owner.getMaxHealth() * 0.35f && now - lastOwnerHealTick >= OWNER_HEAL_COOLDOWN_TICKS) {
            lastOwnerHealTick = now;
            owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            triggerEmote(EMOTE_HUG, 40);
            say(pick("You're hurt! Hold still, let me help.", "Hey, hey, I've got you. Breathe.", "Don't scare me like that! Here~"));
            playCute(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f);
            spawnHeartParticles();
        }

        if (now - lastWorryTick >= WORRY_COOLDOWN_TICKS && distToOwner < 16 * 16 && !isInInteraction()) {
            String worry = isCaretaker() ? CaretakerLines.worry(this, owner) : com.beckytidus.girlfriendmod.dialogue.WorryLines.check(this, owner);
            if (worry != null) {
                lastWorryTick = now;
                say(worry);
                triggerEmote(isCaretaker() ? Emotes.HUG : Emotes.POUT, 40);
                // caretaker: she packed you a snack
                if (isCaretaker() && owner.getFoodData().getFoodLevel() <= 6) {
                    ItemStack snack = new ItemStack(pick(new Item[]{Items.BREAD, Items.COOKIE, Items.BAKED_POTATO, Items.APPLE, Items.PUMPKIN_PIE}));
                    giveToOwner(snack);
                    narrate("presses " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(snack.getHoverName().getString()) + " into your hands");
                }
            }
        }

        if (now - lastSenseTick >= SENSE_INTERVAL_TICKS) {
            lastSenseTick = now;
            trySenseDanger(now);
        }

        if (getMoodLevel() >= 70 && getRandom().nextFloat() < 0.005f) spawnHeartParticles();
        if (getTarget() != null && getRandom().nextFloat() < 0.05f) spawnParticles(ParticleTypes.CRIT, 2);

        tickTierProgress(owner);
        craving.tick(owner, now);

        if (isSitting()) {
            getNavigation().stop();
            setSprinting(false);
        }
    }

    private void tickEmote() {
        int ticks = getEmoteTicks();
        if (ticks > 0) {
            entityData.set(EMOTE_TICKS, ticks - 1);
            if (ticks - 1 <= 0) entityData.set(EMOTE_TYPE, EMOTE_NONE);
        }
    }

    private void trySenseDanger(long now) {
        if (now - lastSenseMessageTick < SENSE_COOLDOWN_TICKS) return;
        var hostiles = level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(SENSE_RANGE), m -> m.isAlive() && m.getTarget() == null);
        if (hostiles.isEmpty() || getRandom().nextFloat() > 0.25f) return;
        lastSenseMessageTick = now;
        say(pick("Psst, I think something's lurking nearby...", "Stay close, I hear something.", "Careful, there's a monster around here."));
    }

    private boolean whereShown;

    /** Tells your client where she is while she's away (the "♥ June · 120 blocks ↗" line), and when she's close again. */
    private void whereTick() {
        if (getOwnerUUID() == null || level().getServer() == null) return;
        ServerPlayer owner = level().getServer().getPlayerList().getPlayer(getOwnerUUID());
        if (owner == null) return;
        boolean far = owner.level() != level() || owner.distanceToSqr(this) > 24 * 24;
        if (!far && !whereShown) return;
        whereShown = far;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(owner, new com.beckytidus.girlfriendmod.network.WherePayload(far ? getDisplayNameForChat() : "",
            getBlockX(), getBlockY(), getBlockZ(), level().dimension().toString(), getRoutineStatus()));
    }

    /** A little move while she's just standing around, picked for the moment: the time, the weather, her mood. */
    private void idleMove() {
        if (isPassenger() || isSleeping()) return;
        java.util.List<int[]> pool = idlePool();
        int total = 0;
        for (int[] p : pool) total += p[2];
        int roll = getRandom().nextInt(total);
        for (int[] p : pool) {
            roll -= p[2];
            if (roll < 0) {
                triggerEmote(p[0], p[1]);
                return;
            }
        }
    }

    /** What she might do idly right now: {emote, ticks, weight} each (tests look in it too). */
    public java.util.List<int[]> idlePool() {
        java.util.List<int[]> pool = new java.util.ArrayList<>(); // {emote, ticks, weight}
        long t = level().getOverworldClockTime() % 24000L;
        boolean night = t > 13000 && t < 23000, sky = level().canSeeSky(blockPosition());
        boolean cold = level().getBiome(blockPosition()).value().getBaseTemperature() < 0.15f || (com.beckytidus.girlfriendmod.util.Seasons.winter && sky);
        if (getMoodLevel() >= 70 && getAffection() >= 60) {
            pool.add(new int[]{EMOTE_DANCE, 60, 3});
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.SHUFFLE, 48, 2});
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HEART_HANDS, 50, 2});
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HUM, 60, 2});
        }
        if (night) {
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.RUB_EYES, 40, 2});
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.YAWN, 40, 2});
            if (sky && !level().isRaining()) pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.LOOK_UP, 60, 3});
        }
        if (cold) {
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.SHIVER, 40, 3});
            pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HUG_SELF, 40, 2});
        }
        if (level().isRaining() && sky) pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HUG_SELF, 40, 2});
        if (getRandom().nextInt(40) == 0) pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.SNEEZE, 34, 6});
        // everyday fidgets
        pool.add(new int[]{EMOTE_NOD, 20, 1});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.STRETCH, 40, 2});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HAIR_TWIRL, 40, 2});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.LOOK_AROUND, 40, 2});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.PHONE_CHECK, 60, 2});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.CHECK_WATCH, 40, 1});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.KICK_PEBBLE, 26, 1});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.TIPTOE, 30, 1});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.HANDS_HIPS, 40, 1});
        pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.FIDGET, 40, 1});
        // her nails done or her jewelry on: now and then she has a look at them
        if (getHandsFeet() == 1 && getNailColor() > 0) pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.ADMIRE_NAILS, 60, 2});
        if (getHandsFeet() == 1 && getBodyJewelry() > 0) pool.add(new int[]{com.beckytidus.girlfriendmod.anim.Emotes.SHOW_OFF_HANDS, 60, 1});
        return pool;
    }

    /** For tests: one of the things she says idly. */
    public String idleLineForTest(Player owner) {
        return randomIdleLine(owner);
    }

    private String randomIdleLine(Player owner) {
        long time = level().getOverworldClockTime() % 24000;
        // in the city world: about the place you're at, or a place you could take her
        if (com.beckytidus.girlfriendmod.city.Here.cityWorld(level()) && level() instanceof net.minecraft.server.level.ServerLevel sl && getRandom().nextFloat() < 0.45f) {
            String here = com.beckytidus.girlfriendmod.city.Here.lineHere(sl.getServer(), owner.blockPosition(), getRandom());
            if (here == null) here = com.beckytidus.girlfriendmod.city.Here.suggestion(sl.getServer(), null, getRandom());
            if (here != null) return here;
        }
        if (getRandom().nextFloat() < 0.12f) {
            String memory = life.memoryLine();
            if (memory != null) return memory;
        }
        if (hasProfile() && getRandom().nextFloat() < 0.25f) {
            String line = profileLine(owner);
            if (line != null) return line;
        }
        if (level().isRaining() && getRandom().nextFloat() < 0.4f) {
            return pick("I love the sound of rain... especially with you.", "Wanna stay under a roof and listen to the rain?", "Rainy days are cuddle days. Just saying.");
        }
        if (time > 13000 && time < 23000 && getRandom().nextFloat() < 0.4f) {
            return pick("The stars are so pretty tonight.", "Getting late... wanna head to bed soon?", "Night time makes me want to hold your hand.");
        }
        RelationshipTier tier = getRelationshipTier();
        if (isCaretaker() && getRandom().nextFloat() < 0.6f) return CaretakerLines.idle(this, owner);
        if (tier == RelationshipTier.JUST_MET) {
            return pick("So... what do you like to do for fun?", "I like it here. With you, I mean. Um.", "You seem nice. I'm glad I met you.",
                "Is it weird that I'm a little nervous?", "Tell me about yourself sometime?");
        }
        if (!tier.atLeast(RelationshipTier.PARTNER)) {
            return pick("You make adventuring feel less scary.", "I like watching you build stuff.", "Heehee, you're kinda cute when you're focused.",
                "Can we go see the ocean together sometime?", "I saved you a spot next to me~", "I think about you a lot, you know.");
        }
        return pick("I love you. Just wanted you to hear it.", "Every day with you is my favorite day.", "Wherever you go, I'm going too.",
            "You're my favorite person in every world.", com.beckytidus.girlfriendmod.city.Here.cityWorld(level()) ? "Let's go out tonight~ just the two of us." : "We should build a little house together. With a garden!",
            "Do you remember when we first met? I was so shy.", "I'm really proud of you, " + callName(owner) + ".", "You're such a good boy, you know that? *squeezes you*");
    }

    // ---------------------------------------------------------------- relationship

    public RelationshipTier getRelationshipTier() {
        return RelationshipTier.of(getRelationshipLevel());
    }

    private void tickTierProgress(Player owner) {
        int tier = getRelationshipTier().ordinal();
        if (announcedTier < 0) {
            announcedTier = tier;
            return;
        }
        if (tier > announcedTier && owner instanceof ServerPlayer sp) {
            RelationshipTier t = getRelationshipTier();
            sp.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal("♥ " + t.title + " ♥").withStyle(t.color)));
            sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(getDisplayNameForChat() + " feels closer to you")));
            sp.sendSystemMessage(GirlfriendText.info("New perk: " + t.perk));
            say(pick("I... I think I'm really falling for you.", "Is it obvious how happy you make me?", "I never want this to end.", "You mean everything to me."));
            playCute(SoundEvents.PLAYER_LEVELUP, 1.3f);
            spawnParticles(ParticleTypes.HEART, 16);
            triggerEmote(Emotes.CHEER, 50);
        }
        if (tier != announcedTier) {
            announcedTier = tier;
            applyBondAttributes();
        }
    }

    /** Stronger bond = tougher, harder-hitting bodyguard. */
    private void applyBondAttributes() {
        int level = getRelationshipLevel();
        AttributeInstance damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.addOrReplacePermanentModifier(new AttributeModifier(BOND_DAMAGE_ID, level / 15.0, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.addOrReplacePermanentModifier(new AttributeModifier(BOND_HEALTH_ID, level / 5.0, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** Called when her owner is about to die. Soulmates get one rescue per Minecraft day. */
    public boolean tryRescueOwner(ServerPlayer owner) {
        if (!getRelationshipTier().atLeast(RelationshipTier.SOULMATE)) return false;
        if (!isAlive() || distanceToSqr(owner) > 24 * 24) return false;
        long day = level().getOverworldClockTime() / 24000L;
        if (day == lastDeathSaveDay) return false;
        lastDeathSaveDay = day;
        owner.setHealth(6.0f);
        owner.removeAllEffects();
        owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1200, 1));
        owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400, 0));
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, owner.getX(), owner.getY() + 1, owner.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
            sl.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
        say(pick("NOT TODAY! I'm not losing you!", "Stay with me! I've got you!", "Don't you dare leave me!"));
        if (distanceToSqr(owner) > 3 * 3) teleportTo(owner.getX() + 0.8, owner.getY(), owner.getZ() + 0.8);
        reviveHoldTicks = 12;
        owner.sendSystemMessage(GirlfriendText.info(getDisplayNameForChat() + "'s love saved you. (Once per day)"));
        return true;
    }

    public void onOwnerSleep(ServerPlayer owner, BlockPos bedPos) {
        // two beds side by side: she lies down in the other one and snuggles up as you fall asleep
        if (!isInInteraction() && !isSulking() && distanceToSqr(owner) < 24 * 24 && trySleepNextTo(owner, bedPos)) {
            long day = level().getOverworldClockTime() / 24000L;
            if (day != lastGoodnightDay) {
                lastGoodnightDay = day;
                addRelationship(2);
                setMoodLevel(getMoodLevel() + 10);
            }
            say(isCaretaker() ? CaretakerLines.bedtime(this)
                : pick("*crawls into the bed next to you* Goodnight~", "Scoot over~ Hehe. Sweet dreams.", "*snuggles closer* Night night, my love."));
            life.sweet().bedtimeStory(owner);
            return;
        }
        long day = level().getOverworldClockTime() / 24000L;
        if (day == lastGoodnightDay) return;
        lastGoodnightDay = day;
        say(isCaretaker() ? CaretakerLines.bedtime(this)
            : pick("Goodnight~ Sweet dreams. I'll be right here.", "Sleep well. Dream of me, okay?", "*yawns* Night night~"));
        if (distanceToSqr(owner) < 8 * 8) life.sweet().bedtimeStory(owner);
        addRelationship(2);
        setMoodLevel(getMoodLevel() + 10);
        if (isFollowingOwner() && !isSitting()) toggleSit();
    }

    // ---------------------------------------------------------------- gifts & food

    /** Gives you a copy of the stack (the original stays untouched, so it can still be named afterwards). */
    public void giveToOwner(ItemStack stack) {
        Player owner = getOwner();
        if (owner == null || stack.isEmpty()) return;
        ItemStack give = stack.copy();
        mommyCare.gaveHim();
        if (!owner.getInventory().add(give) && !give.isEmpty()) {
            owner.drop(give, false, Prediction.SERVER_ONLY);
        }
    }

    private void giveRandomGift() {
        ItemStack gift = pickGiftForTier();
        if (gift.isEmpty()) return;
        giveToOwner(gift);
        narrate(pick("slips " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(gift.getHoverName().getString()) + " into your pocket", "made you a little present: " + gift.getHoverName().getString(),
            "found " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(gift.getHoverName().getString()) + " and thought of you"));
        playCute(SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1.0f);
        if (!isInInteraction()) triggerEmote(Emotes.OFFER, 30);
        addRelationship(2);
    }

    /** A random present from her usual pool for your relationship tier (respects the config lists). */
    public ItemStack pickGiftForTier() {
        RelationshipTier tier = getRelationshipTier();
        Item[] base;
        if (tier.atLeast(RelationshipTier.FOREVER)) {
            base = new Item[]{Items.DIAMOND, Items.EMERALD, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.TOTEM_OF_UNDYING, Items.NETHERITE_SCRAP};
        } else if (tier.atLeast(RelationshipTier.PARTNER)) {
            base = new Item[]{Items.DIAMOND, Items.EMERALD, Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.EXPERIENCE_BOTTLE, Items.CAKE};
        } else if (tier.atLeast(RelationshipTier.CRUSH)) {
            base = new Item[]{Items.EMERALD, Items.AMETHYST_SHARD, Items.COOKIE, Items.PUMPKIN_PIE, Items.IRON_INGOT, Items.GOLD_INGOT};
        } else {
            base = new Item[]{Items.COOKIE, Items.APPLE, Items.POPPY, Items.DANDELION, Items.SWEET_BERRIES};
        }
        GirlfriendConfig config = GirlfriendConfig.get();
        java.util.List<Item> pool = new java.util.ArrayList<>(java.util.Arrays.asList(base));
        for (String id : config.extraGiftItems) {
            Identifier key = Identifier.tryParse(id.strip());
            if (key != null) BuiltInRegistries.ITEM.getOptional(key).ifPresent(item -> { if (item != Items.AIR) pool.add(item); });
        }
        pool.removeIf(item -> config.blockedGiftItems.contains(BuiltInRegistries.ITEM.getKey(item).toString()));
        if (pool.isEmpty()) return ItemStack.EMPTY;
        ItemStack gift = new ItemStack(pool.get(getRandom().nextInt(pool.size())));
        if (gift.is(Items.COOKIE)) gift.setCount(3);
        return gift;
    }

    /** True when she is allowed to give gifts at all: the server config and her own switch both have to be on. */
    public boolean giftsActive() {
        return GirlfriendConfig.get().giftsEnabled && isGiftsEnabled();
    }

    private static int scaledGiftInterval(int ticks) {
        return (int) Math.max(1, ticks / Math.max(0.05, GirlfriendConfig.get().giftFrequency));
    }

    public boolean isGiftsEnabled() {
        return entityData.get(GIFTS_ENABLED);
    }

    public void setGiftsEnabled(boolean enabled) {
        entityData.set(GIFTS_ENABLED, enabled);
    }

    // ---------------------------------------------------------------- holding position

    private static final double HOLD_GUARD_RANGE = 3.5;

    /** "Wait here" or sitting: she stays put and only deals with things that come right up to her. */
    private boolean isHoldingPosition() {
        return !isFollowingOwner() || isSitting();
    }

    private boolean withinGuardRange() {
        LivingEntity target = getTarget();
        if (target != null && guardsZone() && inZone(target.blockPosition())) return true;
        return target == null || !isHoldingPosition() || distanceToSqr(target) <= HOLD_GUARD_RANGE * HOLD_GUARD_RANGE;
    }

    private void enforceHoldPosition() {
        if (level().isClientSide() || !isHoldingPosition()) return;
        LivingEntity target = getTarget();
        if (target != null && guardsZone() && inZone(target.blockPosition())) return;
        if (target != null && distanceToSqr(target) > (HOLD_GUARD_RANGE + 2.5) * (HOLD_GUARD_RANGE + 2.5)) {
            setTarget(null);
            getNavigation().stop();
        }
    }

    public void feedEntity(ItemStack stack) {
        int food;
        if (stack.is(Items.CAKE) || stack.is(Items.PUMPKIN_PIE) || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.COOKIE)) food = 25;
        else if (stack.is(Items.COOKED_BEEF) || stack.is(Items.COOKED_PORKCHOP) || stack.is(Items.COOKED_CHICKEN) || stack.is(Items.BREAD) || stack.is(Items.BAKED_POTATO)) food = 15;
        else food = 8;
        boolean favorite = food >= 25;
        heal(food / 3.0f);
        setHunger(getHunger() + food);
        addRelationship(favorite ? 4 : 2);
        addAffection(favorite ? 5 : 2);
        setMoodLevel(getMoodLevel() + (favorite ? 8 : 3));
        triggerEmote(Emotes.EAT, favorite ? 50 : 36);
        playCute(SoundEvents.GENERIC_EAT.value(), 1.3f);
        if (favorite) {
            say(pick("Sweets?! You spoil me~", "Mmm, my favorite! Thank you!", "You remembered I like these!"));
            spawnHeartParticles();
        } else {
            say(pick("Thanks, that hit the spot!", "Yum~ thank you!", "You always take care of me."));
        }
    }

    // ---------------------------------------------------------------- damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (life().chores().onTrip()) return false; // away on a mining trip
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) { // never dies from a fall (cuddles mid-air, following you off ledges)
            resetFallDistance();
            return false;
        }
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            unstick();
            return false;
        }
        Player owner = getOwner();
        if (source.getDirectEntity() != null && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(source.getDirectEntity().getType()).getPath().equals("snowball")) {
            if (owner != null && source.getEntity() == owner) life.home().onSnowballHit();
            return false;
        }
        if (owner != null && source.getEntity() instanceof Player attacker && attacker == owner) {
            long now = getWorldTime();
            if (!isFriendlyFire()) {
                if (now - lastPoutTick >= POUT_COOLDOWN_TICKS) {
                    lastPoutTick = now;
                    triggerEmote(EMOTE_POUT, 30);
                    say(HugAndHitResponses.pickBonk(this));
                }
                return false;
            }
            addRelationship(-3);
            setMoodLevel(getMoodLevel() - 10);
            if (!isSulking()) {
                startSulking();
                say(HugAndHitResponses.pickHitByOwner(this));
            }
            return super.hurtServer(level, source, amount);
        }

        boolean result = super.hurtServer(level, source, amount);
        if (result && owner != null && source.getEntity() instanceof LivingEntity && getRandom().nextFloat() < 0.3f) {
            say(HugAndHitResponses.pickHitByOther(this));
        }
        if (result) setMoodLevel(getMoodLevel() - 2);
        if (result && getHealth() <= 0) dropKeptItems();
        if (getHealth() <= 0 && owner instanceof ServerPlayer sp) {
            sp.sendSystemMessage(GirlfriendText.info(getDisplayNameForChat() + " has fallen... ✝"));
        }
        return result;
    }

    /** Runs on both client and server, so the client can open her menu. */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
        return com.beckytidus.girlfriendmod.interaction.EntityInteractionHandler.handleGirlFriendInteraction(player, this);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return !hasOwner() && !isPersistenceRequired();
    }

    /** In a scene she stays exactly where it puts her: no floating up in water, no drifting, no little jumps. */
    @Override
    public void travel(net.minecraft.world.phys.Vec3 input) {
        if (isInInteraction() && session != null) {
            setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            setJumping(false);
            return;
        }
        super.travel(input);
    }

    @Override
    public boolean isPushedByFluid() {
        return !isInInteraction() && super.isPushedByFluid();
    }

    /** No shoving during interactions, holding hands or being carried, so the two of you can be close. */
    @Override
    public boolean isPushable() {
        return !isInInteraction() && getCloseness() == com.beckytidus.girlfriendmod.interaction.Closeness.NONE;
    }

    @Override
    protected void pushEntities() {
        if (isInInteraction() || getCloseness() != com.beckytidus.girlfriendmod.interaction.Closeness.NONE) return;
        super.pushEntities();
    }

    // ---------------------------------------------------------------- state accessors

    public boolean canInteract(Player player) {
        if (level().isClientSide()) return true;
        return getWorldTime() - lastInteractionTick >= 10;
    }

    public void setLastInteractionTick(long tick) {
        this.lastInteractionTick = tick;
    }

    public Component getStatsDisplayText() {
        RelationshipTier tier = getRelationshipTier();
        return Component.literal(getDisplayNameForChat() + " ").withColor(0xF5A9F2)
            .append(Component.literal("[" + tier.title + "] ").withStyle(tier.color))
            .append(GirlfriendText.hearts(getRelationshipLevel(), 100, 10))
            .append(Component.literal("  Mood " + getMoodLevel() + "  Hunger " + getHunger() + "  HP " + (int) getHealth() + "/" + (int) getMaxHealth()).withColor(0xBBBBBB));
    }

    public int getRelationshipLevel() {
        return entityData.get(RELATIONSHIP_LEVEL);
    }

    public void setRelationshipLevel(int value) {
        entityData.set(RELATIONSHIP_LEVEL, Math.clamp(value, 0, 100));
    }

    private long loveDay = -1;
    private int lovedToday;

    /** Once you're dating (25+), her hearts grow by at most 1 point per in-game day. Losing hearts isn't capped. */
    public void addRelationship(int amount) {
        addRelationship(amount, false);
    }

    /** bonus: big moments (like watching a whole sunset) skip the once-a-day limit. */
    public void addRelationship(int amount, boolean bonus) {
        int now = getRelationshipLevel();
        if (amount > 0 && !bonus && !level().isClientSide()) {
            int dating = RelationshipTier.DATING.minLevel;
            long day = com.beckytidus.girlfriendmod.util.GameCalendar.day(level());
            if (day != loveDay) {
                loveDay = day;
                lovedToday = 0;
            }
            int free = Math.max(0, Math.min(amount, dating - now)); // before dating, gains are as normal
            int capped = Math.min(amount - free, 1 - lovedToday);
            if (capped > 0) lovedToday += capped;
            amount = free + Math.max(0, capped);
            if (amount <= 0) return;
        }
        setRelationshipLevel(now + amount);
    }

    public int getMoodLevel() {
        return entityData.get(MOOD_LEVEL);
    }

    public void setMoodLevel(int value) {
        entityData.set(MOOD_LEVEL, Math.clamp(value, 0, 100));
    }

    public int getAffection() {
        return entityData.get(AFFECTION);
    }

    public void setAffection(int value) {
        entityData.set(AFFECTION, Math.clamp(value, 0, 100));
    }

    public void addAffection(int amount) {
        setAffection(getAffection() + amount);
    }

    public int getHunger() {
        return entityData.get(HUNGER);
    }

    public void setHunger(int value) {
        entityData.set(HUNGER, Math.clamp(value, 0, 100));
    }

    public void setPlayerCustomName(String name) {
        String clean = name == null ? "" : name.strip();
        if (clean.length() > 24) clean = clean.substring(0, 24);
        entityData.set(DISPLAY_NAME, clean);
        setCustomName(clean.isEmpty() ? null : Component.literal(clean));
    }

    public String getPlayerCustomName() {
        return entityData.get(DISPLAY_NAME);
    }

    public String getDisplayNameForChat() {
        String name = getPlayerCustomName();
        return name.isEmpty() ? "Girlfriend" : name;
    }

    private String laterLine;
    private int laterTicks;

    /** Say something after a short pause (conversations with her friends). */
    /** She ended up inside a block (after a scene, a sit, a push...): move her to the nearest spot she fits. */
    /** You're building (creative, or holding blocks or the chalk): no surprise hugs or cuddle requests. */
    public static boolean ownerBusy(Player owner) {
        if (owner.isCreative() || com.beckytidus.girlfriendmod.util.BuildPeace.building(owner)) return true;
        net.minecraft.world.item.ItemStack hand = owner.getMainHandItem();
        return hand.getItem() instanceof net.minecraft.world.item.BlockItem
            || hand.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.BUILDING_CHALK);
    }

    public void unstick() {
        BlockPos here = blockPosition();
        for (int r = 0; r <= 3; r++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        for (int sy : new int[]{dy, -dy}) {
                            BlockPos p = here.offset(dx, sy, dz);
                            net.minecraft.world.phys.AABB box = getDimensions(getPose()).makeBoundingBox(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                            if (!level().noCollision(this, box)) continue;
                            if (level().getBlockState(p.below()).getCollisionShape(level(), p.below()).isEmpty()) continue; // something to stand on
                            teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                            getNavigation().stop();
                            return;
                        }
                    }
                }
            }
        }
    }

    public void sayLater(String line, int ticks) {
        laterLine = line;
        laterTicks = ticks;
    }

    /** Set the visible outfit directly (her friends use this). */
    protected void setClothesSignature(String sig) {
        entityData.set(CLOTHES, sig);
    }

    public void setTextureVariant(String variant) {
        entityData.set(TEXTURE_VARIANT, variant != null ? variant : "default");
    }

    public String getTextureVariant() {
        return entityData.get(TEXTURE_VARIANT);
    }

    public String getSkinOwnerName() {
        return entityData.get(SKIN_OWNER_NAME);
    }

    public ResolvableProfile getSkinProfile() {
        return entityData.get(SKIN_PROFILE);
    }

    /** Sets a player skin from an already-resolved profile (see the /girlfriend skin command). */
    public void setSkinProfile(String name, ResolvableProfile profile) {
        entityData.set(SKIN_OWNER_NAME, name);
        entityData.set(SKIN_PROFILE, profile);
    }

    public void clearSkinProfile() {
        entityData.set(SKIN_OWNER_NAME, "");
        entityData.set(SKIN_PROFILE, ResolvableProfile.Static.EMPTY);
    }

    public int getEmoteType() {
        return entityData.get(EMOTE_TYPE);
    }

    public void setRoutineStatus(String status) {
        if (!level().isClientSide()) entityData.set(ROUTINE, status == null ? "" : status);
    }

    public String getRoutineStatus() {
        return entityData.get(ROUTINE);
    }

    public int getEmoteTicks() {
        return entityData.get(EMOTE_TICKS);
    }

    public void triggerEmote(int type, int durationTicks) {
        if (level().isClientSide()) return;
        entityData.set(EMOTE_TYPE, type);
        entityData.set(EMOTE_TICKS, durationTicks);
        entityData.set(EMOTE_SEQ, entityData.get(EMOTE_SEQ) + 1);
    }

    public int getEmoteSeq() {
        return entityData.get(EMOTE_SEQ);
    }

    public boolean isFriendlyFire() {
        return entityData.get(FRIENDLY_FIRE);
    }

    public void setFriendlyFire(boolean enabled) {
        entityData.set(FRIENDLY_FIRE, enabled);
    }

    public int getCloseness() {
        return entityData.get(CLOSENESS);
    }

    public int getClosenessPartner() {
        return entityData.get(CLOSENESS_PARTNER);
    }

    public void setCloseness(int mode, int partner) {
        entityData.set(CLOSENESS, mode);
        entityData.set(CLOSENESS_PARTNER, partner);
    }


    public boolean isFollowingOwner() {
        return entityData.get(FOLLOWING);
    }

    public void toggle() {
        boolean following = !isFollowingOwner();
        entityData.set(FOLLOWING, following);
        if (following && isSitting()) entityData.set(SITTING, false);
        say(following ? WaitAndFollowLines.pickFollowYou(this) : WaitAndFollowLines.pickWaitHere(this));
        triggerEmote(following ? Emotes.FOLLOW : Emotes.STAY, 30);
    }

    // ---------------------------------------------------------------- life: gifts, jewelry, diary, arguments, dates

    public com.beckytidus.girlfriendmod.interaction.LifeEvents life() {
        return life;
    }

    public void giveHandmadeGift(net.minecraft.server.level.ServerPlayer owner) {
        life.giveHandmadeGift(owner);
    }

    public void makeUp(String how) {
        life.makeUp(how);
    }

    public void setSulkTicks(int ticks) {
        entityData.set(SULK_TICKS_DATA, Math.max(0, ticks));
    }

    public String getOwnerName() {
        return getOwner() instanceof Player p ? p.getName().getString() : "him";
    }

    /** Jewelry she's wearing (necklace, bracelet, earrings, ring, diamond_ring), comma separated. */
    private String jewelry = "";

    public String getJewelry() {
        return jewelry;
    }

    public void wearJewelry(ItemStack stack) {
        String kind = com.beckytidus.girlfriendmod.item.JewelryItem.kindOf(stack);
        if (kind == null) return;
        java.util.Set<String> set = new java.util.LinkedHashSet<>(java.util.Arrays.asList(jewelry.isEmpty() ? new String[0] : jewelry.split(",")));
        if (kind.equals("diamond_ring")) set.remove("ring");
        if (kind.equals("ring") && set.contains("diamond_ring")) kind = null;
        if (kind != null) set.add(kind);
        jewelry = String.join(",", set);
        if ("diamond_ring".equals(kind) && getOwner() instanceof net.minecraft.server.level.ServerPlayer sp) life.propose(sp);
        refreshClothes();
    }

    /** A saved outfit to wear on a date (a random non-empty one), or -1. */
    public int dateOutfit(String type) {
        if (type.equals("swim")) return -1;
        return pickOutfit("date", "");
    }

    public boolean isClingy() {
        return life.dayMood().equals("clingy");
    }

    /** Seat her behind you on horses, minecarts and pigs (boats and camels already have a back seat). */
    @Override
    public net.minecraft.world.phys.Vec3 getVehicleAttachmentPoint(net.minecraft.world.entity.Entity vehicle) {
        // riding you (princess carry / piggyback): in your arms or on your back
        int mode = getCloseness();
        if ((mode == com.beckytidus.girlfriendmod.interaction.Closeness.PRINCESS || mode == com.beckytidus.girlfriendmod.interaction.Closeness.PIGGYBACK)
            && vehicle instanceof Player you) {
            net.minecraft.world.phys.Vec3 ride = vehicle.getPassengerRidingPosition(this).subtract(vehicle.position());
            return ride.subtract(com.beckytidus.girlfriendmod.interaction.Closeness.rideOffset(mode, you.getYRot()));
        }
        net.minecraft.world.phys.Vec3 base = super.getVehicleAttachmentPoint(vehicle);
        if (vehicle instanceof CarEntity) return base; // the car seats her itself
        String type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getPath();
        if (vehicle.getPassengers().indexOf(this) > 0 && !type.contains("boat") && !type.contains("raft") && !type.contains("camel")) {
            net.minecraft.world.phys.Vec3 back = net.minecraft.world.phys.Vec3.directionFromRotation(0, vehicle.getYRot()).scale(type.contains("minecart") ? 0.35 : 0.6);
            return base.add(back.x, type.contains("minecart") ? -0.1 : 0.05, back.z);
        }
        return base;
    }

    public boolean isWatchingTv() {
        return life.isWatchingTv();
    }

    public boolean isSitting() {
        return entityData.get(SITTING);
    }

    public void toggleSit() {
        boolean sitting = !isSitting();
        entityData.set(SITTING, sitting);
        if (sitting) getNavigation().stop();
        if (!sitting) triggerEmote(Emotes.STAND_UP, 30);
        say(sitting ? pick("I'll sit right here~", "Taking a little break!", "*sits and swings her legs*") : pick("I'm up! Let's go!", "Okay, adventure time!", "Ready when you are~"));
    }

    public void requestTeleport(double x, double y, double z) {
        if (level() instanceof ServerLevel) teleportTo(x, y, z);
    }

    /** Doting "mommy" personality: on in the config and your bond is deep enough. */
    public boolean isCaretaker() {
        GirlfriendConfig cfg = GirlfriendConfig.get();
        if (!cfg.caretakerMode) return false;
        RelationshipTier from = RelationshipTier.SOULMATE;
        for (RelationshipTier t : RelationshipTier.values()) if (t.name().equalsIgnoreCase(cfg.caretakerTier.strip())) from = t;
        return getRelationshipTier().atLeast(from);
    }

    private <T> T pick(T[] options) {
        return options[getRandom().nextInt(options.length)];
    }

    public String pick(String... options) {
        return options[getRandom().nextInt(options.length)];
    }

    // ---------------------------------------------------------------- interactions

    private final java.util.Map<String, Long> interactionLastUse = new java.util.HashMap<>();

    public boolean isInInteraction() {
        return !entityData.get(INTERACTION_ID).isEmpty();
    }

    public String getInteractionId() {
        return entityData.get(INTERACTION_ID);
    }

    public String getInteractionStage() {
        return entityData.get(INTERACTION_STAGE);
    }

    public int getInteractionSeq() {
        return entityData.get(INTERACTION_SEQ);
    }

    public int getInteractionPartner() {
        return entityData.get(INTERACTION_PARTNER);
    }

    public float getInteractionPlayerYaw() {
        return entityData.get(INTERACTION_PLAYER_YAW);
    }

    /** Called by the running session whenever a stage starts. */
    public void setInteractionState(String id, String stage, int partnerId, float playerYaw) {
        entityData.set(INTERACTION_ID, id);
        entityData.set(INTERACTION_STAGE, stage);
        entityData.set(INTERACTION_PARTNER, partnerId);
        entityData.set(INTERACTION_PLAYER_YAW, playerYaw);
        entityData.set(INTERACTION_SEQ, entityData.get(INTERACTION_SEQ) + 1);
    }

    /** Love meter during cozy interactions, 0..100. */
    public int getLoveMeter() {
        return entityData.get(LOVE_METER);
    }

    public void setLoveMeter(int value) {
        entityData.set(LOVE_METER, Math.clamp(value, 0, 100));
    }

    /** True while you're holding Shift in a love-meter stage: she stays pressed close. */
    public boolean isLoveHeld() {
        return entityData.get(LOVE_HOLD);
    }

    public void setLoveHeld(boolean held) {
        if (entityData.get(LOVE_HOLD) != held) entityData.set(LOVE_HOLD, held);
    }

    public void clearInteractionState() {
        entityData.set(LOVE_METER, 0);
        entityData.set(LOVE_HOLD, false);
        entityData.set(INTERACTION_ID, "");
        entityData.set(INTERACTION_STAGE, "");
        entityData.set(INTERACTION_PARTNER, -1);
        session = null;
    }

    @Nullable
    public InteractionSession getSession() {
        return session;
    }

    /**
     * Starts an interaction with her owner.
     * @return null on success, otherwise a cute explanation for the player
     */
    @Nullable
    private net.minecraft.world.phys.Vec3 startAt;
    private float startAtYaw;

    /** Starts a scene at a given spot (you there, her beside you), e.g. lying on the car's hood. */
    public String startInteractionAt(ServerPlayer player, InteractionDef def, net.minecraft.world.phys.Vec3 spot, float yaw) {
        startAt = spot;
        startAtYaw = yaw;
        try {
            return startInteraction(player, def, true);
        } finally {
            startAt = null;
        }
    }

    public String startInteraction(ServerPlayer player, InteractionDef def, boolean ignoreCooldown) {
        if (!isOwnedBy(player)) return getDisplayNameForChat() + " only does that with her person.";
        if (session != null) return getDisplayNameForChat() + " is already busy with you~";
        if (isSulking() && !def.allowWhileSulking) return getDisplayNameForChat() + " is still pouting... maybe say sorry first?";
        if (!getRelationshipTier().atLeast(def.minTier)) return "You two need to be at least \"" + def.minTier.title + "\" for that.";
        if (getMoodLevel() < def.minMood) return getDisplayNameForChat() + " isn't in the mood right now. Cheer her up first!";
        if (getAffection() < def.minAffection) return getDisplayNameForChat() + " needs a little more affection first~";
        if (def.needsRide != null) {
            String rideWhy = com.beckytidus.girlfriendmod.ride.Rides.check(def.needsRide, this, player);
            if (rideWhy != null) return rideWhy;
        }
        if (def.needsWater && !player.isInWater() && !player.level().getFluidState(player.blockPosition()).is(net.minecraft.tags.FluidTags.WATER)) return "Get in the water with me first~ 🌊";
        long now = getWorldTime();
        Long last = interactionLastUse.get(def.id);
        if (!ignoreCooldown && last != null && now - last < def.cooldownTicks) {
            return "Give it " + Math.max(1, (def.cooldownTicks - (now - last)) / 20) + "s~";
        }
        if (isSitting()) entityData.set(SITTING, false);
        setTarget(null);
        getNavigation().stop();
        entityData.set(EMOTE_TICKS, 0);
        entityData.set(EMOTE_TYPE, EMOTE_NONE);
        InteractionSession.Furniture furniture = null;
        if (def.anchor != null) {
            furniture = InteractionSession.findFurniture(player, def.anchor);
            if (furniture == null && setUp.isEmpty()) {
                // none nearby (a city street, the beach...): she sets it up right here, and it goes away after
                com.beckytidus.girlfriendmod.interaction.SetUp.Placed placed = com.beckytidus.girlfriendmod.interaction.SetUp.place(player, def.anchor);
                if (!placed.isEmpty()) {
                    setUp = placed;
                    furniture = InteractionSession.findFurniture(player, def.anchor);
                    if (furniture != null) say(pick("I brought one~ *sets it up*", "Right here is fine~ *sets it up*", "*sets everything up* There~"));
                    else takeBackSetUp();
                }
            }
            if (furniture == null) {
                if (def.anchor.minLength > 1) return "We need a longer table for that~ (at least " + def.anchor.minLength + " table pieces in a row)";
                if (def.anchor.minDepth > 1) return "We need a 2x2 square of those for that~ (2 wide and 2 long, all facing the same way)";
                if (def.anchor.doubleBed) return def.anchor.block.contains("bed")
                    ? "We need two beds side by side for that~ (place them next to each other)"
                    : "We need two of those side by side for that~ (place them next to each other, facing the same way)";
                return def.anchor.block.contains("bed") ? "Find a bed nearby first~" : "Find somewhere to sit first~ (" + def.anchor.block + ")";
            }
        }
        if (def.id.equals("sunset") && furniture == null && sunsetSpot == null && System.getProperty("fabric.client.gametest") == null && System.getenv("GF_SMOKE_TEST") == null) {
            return "We don't have a sunset spot yet~ Take me somewhere pretty and say \"this is our sunset spot\".";
        }
        interactionLastUse.put(def.id, now);
        session = furniture == null ? new InteractionSession(this, player, def) : new InteractionSession(this, player, def, furniture);
        if (startAt != null) session.relocate(startAt, startAtYaw);
        if (def.id.equals("sunset") && furniture == null) {
            if (sunsetSpot != null && sunsetDim.equals(level().dimension().toString()) && player.position().distanceTo(sunsetSpot) < 512) {
                // your spot: fade to black, go there, fade back in (and the same on the way home)
                session.relocate(sunsetSpot, sunsetYaw);
                session.beginWithFade(player.position(), player.getYRot());
                return null;
            }
            session.relocate(player.position(), 90f); // no spot yet: just turn to face the sun (it sets in the west)
        }
        session.begin();
        if (def.id.equals("movie_night") && player instanceof ServerPlayer sp) life.sweet().popcorn(sp);
        return null;
    }

    /** Furniture she set up for the scene going on (taken away when it ends). */
    private com.beckytidus.girlfriendmod.interaction.SetUp.Placed setUp = new com.beckytidus.girlfriendmod.interaction.SetUp.Placed(new java.util.LinkedHashMap<>());

    public com.beckytidus.girlfriendmod.interaction.SetUp.Placed getSetUp() {
        return setUp;
    }

    /** Takes back what she set up for a scene. */
    public void takeBackSetUp() {
        if (!setUp.isEmpty() && level() instanceof net.minecraft.server.level.ServerLevel sl)
            com.beckytidus.girlfriendmod.interaction.SetUp.takeBack(sl, setUp);
    }

    private net.minecraft.world.phys.Vec3 sunsetSpot;
    private float sunsetYaw;
    private String sunsetDim = "";

    // ---------------------------------------------------------------- music from the jukebox

    private BlockPos musicAt;
    private String musicTitle = "";
    private int musicTicks;

    /** You put a song on (or stopped it): she comes to dance by the jukebox. */
    public void hearMusic(String arg, ServerPlayer you) {
        String[] f = arg.split("\\|", 2);
        String title = f[0];
        if (title.isEmpty()) {
            if (musicAt != null && distanceToSqr(you) < 16 * 16) say(pick("Aww, I was dancing~", "*stops twirling* Again later?"));
            musicAt = null;
            musicTitle = "";
            return;
        }
        try {
            musicAt = f.length > 1 && !f[1].isEmpty() ? BlockPos.of(Long.parseLong(f[1])) : you.blockPosition();
        } catch (NumberFormatException e) {
            musicAt = you.blockPosition();
        }
        boolean first = musicTitle.isEmpty();
        musicTitle = title;
        musicTicks = 0;
        if (distanceToSqr(you) < 20 * 20 && life.sweet().ourSong(you, title)) return;
        if (distanceToSqr(you) < 20 * 20 && (first || getRandom().nextInt(3) == 0))
            say(pick("Ooh, \"" + title + "\"! I love this one~ *starts swaying*", "Dance with me!! 💃", "*hums along to " + title + "*", "Our song~ ♥"));
    }

    private void musicTick() {
        if (musicAt == null) return;
        // a hot tub date with the music on
        String scene = isInInteraction() ? getInteractionId() : "";
        if ((scene.equals("hot_tub") || scene.equals("hot_spring") || scene.equals("bath")) && ++musicTicks % 300 == 60 && getOwner() instanceof ServerPlayer o) {
            life.sweet().hotTubMusic(o, musicTitle);
            return;
        }
        if (!scene.isEmpty() && (scene.equals("hot_tub") || scene.equals("hot_spring") || scene.equals("bath"))) return;
        if (++musicTicks > 20 * 60 * 10 || isInInteraction() || isPassenger() || getCloseness() != 0) {
            musicAt = null;
            musicTitle = "";
            return;
        }
        double d = distanceToSqr(musicAt.getX() + 0.5, musicAt.getY(), musicAt.getZ() + 0.5);
        if (d > 24 * 24) return;
        if (d > 3.5 * 3.5 && !isSitting()) {
            if (tickCount % 20 == 0) getNavigation().moveTo(musicAt.getX() + 0.5, musicAt.getY(), musicAt.getZ() + 2.5, 0.8);
            return;
        }
        if (getEmoteTicks() <= 0 && !isSitting()) {
            triggerEmote(getRandom().nextInt(4) == 0 ? Emotes.SPIN : Emotes.DANCE, 80);
            if (getOwner() instanceof ServerPlayer o && level().getBlockState(musicAt).getBlock() instanceof com.beckytidus.girlfriendmod.block.HifiBlocks.Amp) life.sweet().check(o, "dance_party");
        }
        if (tickCount % 30 == 0 && level() instanceof ServerLevel sl)
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE, getX(), getY() + 2.2, getZ(), 1, 0.3, 0.1, 0.3, getRandom().nextDouble());
    }

    /** Her sunset spot if it's in this dimension, else null. */
    public net.minecraft.world.phys.Vec3 sunsetSpotIfHere() {
        return sunsetSpot != null && sunsetDim.equals(level().dimension().toString()) ? sunsetSpot : null;
    }

    /** Follow / wait without saying anything (she's off doing something). */
    public void setFollowingQuiet(boolean following) {
        entityData.set(FOLLOWING, following);
    }

    /** "This is our sunset spot": where you stand and the way you're facing. */
    public void setSunsetSpot(ServerPlayer player) {
        net.minecraft.world.phys.Vec3 pos = player.position();
        float yaw = net.minecraft.util.Mth.wrapDegrees(player.getYRot());
        String dim = level().dimension().toString();
        boolean asked = ask(pick("Right here, facing this way? Make this our sunset spot? 🌅", "*looks out at the view* Ooh... this one? Our sunset spot?"),
            () -> confirmSunsetSpot(pos, yaw, dim), () -> say(pick("Okay~ we'll keep looking for the perfect one.", "Hmm, somewhere prettier then~")));
        if (!asked) confirmSunsetSpot(pos, yaw, dim);
    }

    public boolean hasSunsetSpot() {
        return sunsetSpot != null;
    }

    public void confirmSunsetSpot(net.minecraft.world.phys.Vec3 pos, float yaw, String dim) {
        sunsetSpot = pos;
        sunsetYaw = yaw;
        sunsetDim = dim;
        sayUrgent(pick("*looks out at the view* Ooh... yeah. This is our spot now~", "Our sunset spot! I'll remember it. Take me here when the sky turns orange~"));
        triggerEmote(Emotes.HAPPY, 24);
    }

    /** Session finished (complete = reached the end rather than being cancelled). */
    public void onInteractionFinished(InteractionDef def, boolean complete) {
        interactionLastUse.put(def.id, getWorldTime());
        if (def.id.startsWith("date_")) life.finishDate(complete);
        if (complete) life.onInteractionCompleted(def);
        if (complete && def.untilOwnerWakes) {
            long t = level().getOverworldClockTime() % 24000;
            if (t < 3000 || t > 23000) pendingMorning = 8; // you slept through the night: wake up together
        }
        if (complete) craving.onCompleted(def, getWorldTime());
        if (complete && def.id.equals("sunset")) life.diary("We watched the whole sunset together, until the stars came out.");
    }

    /** Finds the bed next to the one you're sleeping in and starts sleep_together_left/right. */
    private boolean trySleepNextTo(ServerPlayer owner, BlockPos bedPos) {
        net.minecraft.world.level.block.state.BlockState bed = level().getBlockState(bedPos);
        var PART = net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART;
        var FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        if (!bed.hasProperty(PART) || !bed.hasProperty(FACING)) return false;
        net.minecraft.core.Direction facing = bed.getValue(FACING);
        BlockPos head = bed.getValue(PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD ? bedPos : bedPos.relative(facing);
        net.minecraft.core.Direction forward = facing.getOpposite();
        net.minecraft.core.Direction right = forward.getClockWise();
        for (net.minecraft.core.Direction side : new net.minecraft.core.Direction[]{right, right.getOpposite()}) {
            net.minecraft.world.level.block.state.BlockState n = level().getBlockState(head.relative(side));
            if (!n.hasProperty(PART) || !n.hasProperty(FACING) || n.getValue(FACING) != facing
                || n.getValue(PART) != net.minecraft.world.level.block.state.properties.BedPart.HEAD) continue;
            InteractionDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.interaction(side == right ? "sleep_together_right" : "sleep_together_left");
            if (def == null || def.anchor == null) return false;
            var frame = new InteractionSession.Furniture(new net.minecraft.world.phys.Vec3(head.getX() + 0.5, head.getY(), head.getZ() + 0.5), forward, forward.toYRot());
            if (isSitting()) entityData.set(SITTING, false);
            setTarget(null);
            getNavigation().stop();
            entityData.set(EMOTE_TICKS, 0);
            entityData.set(EMOTE_TYPE, EMOTE_NONE);
            session = new InteractionSession(this, owner, def, frame);
            session.begin();
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- craving

    public CravingTracker getCraving() {
        return craving;
    }

    public String getPendingAsk() {
        return entityData.get(PENDING_ASK);
    }

    public void setPendingAsk(String id) {
        entityData.set(PENDING_ASK, id == null ? "" : id);
    }

    public int getCravingLevel() {
        return entityData.get(CRAVING_LEVEL);
    }

    public void setCravingLevel(int value) {
        entityData.set(CRAVING_LEVEL, Math.clamp(value, 0, 100));
    }

    // ---------------------------------------------------------------- gathering

    public int getGatherMode() {
        // gathering is food only now (no chopping, no mining)
        return entityData.get(GATHER_MODE) == GatherGoal.OFF ? GatherGoal.OFF : GatherGoal.FOOD;
    }

    public String getGatherModeName() {
        return GatherGoal.NAMES[Math.clamp(getGatherMode(), 0, GatherGoal.NAMES.length - 1)];
    }

    public void cycleGatherMode() {
        entityData.set(GATHER_MODE, getGatherMode() == GatherGoal.OFF ? GatherGoal.FOOD : GatherGoal.OFF);
    }

    public String gatherModeLine() {
        return switch (getGatherMode()) {
            case GatherGoal.FOOD -> "Okay! I'll look for ripe crops and berries while we walk~";
            case GatherGoal.WOOD -> "Leave the trees to me! I'll chop us some wood.";
            case GatherGoal.ORES -> "I'll grab any ores I see in caves! I won't dig down, promise.";
            case GatherGoal.ALL -> "I'll gather everything I can find! Food, wood, shiny rocks~";
            default -> "Okay, no more gathering. I'll just stick close to you~";
        };
    }

    // ---------------------------------------------------------------- figure

    public float getBustSize() {
        return entityData.get(BUST_SIZE);
    }

    /** Figure sliders go from 0 (off) to 2 (200%). */
    public static final float MAX_FIGURE = 3f;

    public void setBustSize(float size) {
        entityData.set(BUST_SIZE, Math.clamp(Math.round(size * 10f) / 10f, 0f, MAX_FIGURE));
    }

    public int getBustShape() {
        return entityData.get(BUST_SHAPE);
    }

    /** Her belly: 0 as it is, 1 smooth (content.FigureShapes.BELLY). */
    public int getBellyShape() {
        return entityData.get(BELLY_SHAPE);
    }

    public int getHandsFeet() {
        return entityData.get(HANDS_FEET);
    }

    public void setHandsFeet(int i) {
        entityData.set(HANDS_FEET, com.beckytidus.girlfriendmod.content.FigureShapes.clampHands(i));
    }

    /** Her bracelets, anklets and rings drawn on shaped hands and feet (FigureShapes.JEWELRY; not the jewelry you give her). */
    public int getBodyJewelry() {
        return entityData.get(JEWELRY);
    }

    public void setBodyJewelry(int i) {
        entityData.set(JEWELRY, com.beckytidus.girlfriendmod.content.FigureShapes.clampJewelry(i));
    }

    public int getNailColor() {
        return entityData.get(NAIL_COLOR);
    }

    public void setNailColor(int i) {
        entityData.set(NAIL_COLOR, com.beckytidus.girlfriendmod.content.FigureShapes.clampNails(i));
    }

    public void setBellyShape(int i) {
        entityData.set(BELLY_SHAPE, com.beckytidus.girlfriendmod.content.FigureShapes.clampBelly(i));
    }

    public void setBustShape(int i) {
        entityData.set(BUST_SHAPE, com.beckytidus.girlfriendmod.content.FigureShapes.clampBust(i));
    }

    public int getRearShape() {
        return entityData.get(REAR_SHAPE);
    }

    public void setRearShape(int i) {
        entityData.set(REAR_SHAPE, com.beckytidus.girlfriendmod.content.FigureShapes.clampRear(i));
    }

    public float getRearSize() {
        return entityData.get(REAR_SIZE);
    }

    public void setRearSize(float size) {
        entityData.set(REAR_SIZE, Math.clamp(Math.round(size * 10f) / 10f, 0f, MAX_FIGURE));
    }

    /** Her curves (see FigureModel): hips width up to 250%, waist pinch up to 160%, thighs up to 300%. */
    public static final float MAX_HIPS = 2.5f, MAX_WAIST = 1.6f, MAX_THIGHS = 3f;

    public float getHipsSize() {
        return entityData.get(HIPS_SIZE);
    }

    public void setHipsSize(float size) {
        entityData.set(HIPS_SIZE, Math.clamp(Math.round(size * 10f) / 10f, 0f, MAX_HIPS));
    }

    public float getWaistSize() {
        return entityData.get(WAIST_SIZE);
    }

    public void setWaistSize(float size) {
        entityData.set(WAIST_SIZE, Math.clamp(Math.round(size * 10f) / 10f, 0f, MAX_WAIST));
    }

    public float getThighSize() {
        return entityData.get(THIGH_SIZE);
    }

    public void setThighSize(float size) {
        entityData.set(THIGH_SIZE, Math.clamp(Math.round(size * 10f) / 10f, 0f, MAX_THIGHS));
    }

    /** Size for a body part's "size_setting" ("bust", "rear"); 1 for anything else. */
    public float getFigureSize(String setting) {
        if ("bust".equals(setting)) return getBustSize();
        if ("rear".equals(setting)) return getRearSize();
        return 1f;
    }

    // ---------------------------------------------------------------- her inventory

    // ---------------------------------------------------------------- clothes

    public SimpleContainer getWardrobe() {
        return wardrobe;
    }

    public SimpleContainer getCloset() {
        return closet;
    }

    /** Puts a piece away: closet first, then pockets, then back to you. */
    public void putAway(ItemStack stack) {
        for (int i = 0; i < closet.getContainerSize() && !stack.isEmpty(); i++) {
            if (closet.getItem(i).isEmpty()) {
                closet.setItem(i, stack.copy());
                stack.setCount(0);
            }
        }
        if (!stack.isEmpty() && !keepItem(stack.copy())) giveToOwner(stack.copy());
    }

    /** What she's visibly wearing, in drawing order ("template:color:color2:pattern;..."). Synced to clients. */
    public String getClothesSignature() {
        return entityData.get(CLOTHES);
    }

    /** Puts a clothing item on her (in its slot); whatever was there goes into her pockets. */
    public boolean wearClothing(ItemStack stack) {
        com.beckytidus.girlfriendmod.item.Clothing.Piece piece = com.beckytidus.girlfriendmod.item.Clothing.read(stack);
        if (piece == null || piece.def() == null) return false;
        int slot = com.beckytidus.girlfriendmod.interaction.Wardrobe.homeSlot(piece.def());
        ItemStack old = wardrobe.getItem(slot);
        wardrobe.setItem(slot, stack.copyWithCount(1));
        if (!old.isEmpty()) putAway(old.copy());
        onPutOn(piece, slot);
        return true;
    }

    /** Cute reaction to a new piece. */
    public void onPutOn(com.beckytidus.girlfriendmod.item.Clothing.Piece piece, int wardrobeSlot) {
        if (wardrobeSlot >= 6) {
            String n = com.beckytidus.girlfriendmod.item.Clothing.displayName(piece).toLowerCase(java.util.Locale.ROOT);
            say(switch (wardrobeSlot) {
                case 6 -> pick("Ooh, " + n + "! I'll save them for bedtime~", "Pajamas! I'll wear them when we go to bed together~");
                case 7 -> pick("Something warm! I'll put it on when it gets cold~", "Perfect for snowy days. Thank you~");
                default -> pick(com.beckytidus.girlfriendmod.util.GirlfriendText.A(n) + "! I'll wear it when we go swimming~", "Swim time outfit, check! Take me to the water sometime?");
            });
            spawnHeartParticles();
            addAffection(1);
            refreshClothes();
            return;
        }
        String name = com.beckytidus.girlfriendmod.item.Clothing.displayName(piece).toLowerCase(java.util.Locale.ROOT);
        String slot = piece.def() == null ? "top" : piece.def().slot;
        String line = switch (slot) {
            case "accessory" -> pick("*fixes her hair* " + capitalize(com.beckytidus.girlfriendmod.util.GirlfriendText.a(name)) + "! I love it~ *beams at you*", "Ooh, " + com.beckytidus.girlfriendmod.util.GirlfriendText.a(name) + "! You have the best taste, " + "baby~");
            case "shoes" -> pick("New shoes!! *taps her feet* I love them~", "*wiggles her toes in her new " + name + "* Perfect fit!");
            case "socks" -> pick("Socks! Cozy~ *pulls them up*", "Hehe, these " + name + " are so soft~ thank you!");
            case "outfit" -> piece.def() != null && piece.def().hasTag("sleep")
                ? pick("Pajamas! *twirls* Ready for cuddles whenever you are~", "Ooh, comfy! I'll wear these to bed with you~")
                : pick("*twirls* A whole " + name + "! I feel so cute in it~", "You picked this for me? *spins around* I feel so pretty~");
            default -> pick("*holds it up* " + com.beckytidus.girlfriendmod.util.GirlfriendText.A(name) + "?! It's so cute! *puts it on right away*", "For me? *puts it on* Mmm, it fits perfectly~",
                "You have such good taste~ *twirls in her new " + name + "*");
        };
        say(line);
        triggerEmote(Emotes.SPIN, 24);
        spawnHeartParticles();
        addAffection(1);
        refreshClothes();
        if (getOwner() != null && getOwner().distanceToSqr(this) > 12 * 12) {
            com.beckytidus.girlfriendmod.phone.PhoneServer.track(this, getOwner().getUUID());
            com.beckytidus.girlfriendmod.phone.PhoneServer.textOwner(this, "New outfit!! What do you think? ♥", true);
        }
    }

    /** Recomputes what's visible (pajamas in bed, swimwear in water, warm clothes in the cold) and syncs it. */
    public void refreshClothes() {
        if (level().isClientSide()) return;
        String ctx = clothesContextNow();
        com.beckytidus.girlfriendmod.item.Clothing.Piece[] vis = new com.beckytidus.girlfriendmod.item.Clothing.Piece[6];
        for (int i = 0; i < 6; i++) vis[i] = com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(i));
        if (vis[5] != null) {
            vis[0] = null;
            vis[1] = null;
        }
        int overSlot = switch (ctx) {
            case "sleep" -> 6;
            case "cold" -> 7;
            case "swim" -> 8;
            default -> -1;
        };
        com.beckytidus.girlfriendmod.item.Clothing.Piece over = overSlot < 0 ? null : com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(overSlot));
        // a saved Swimwear / Cold outfit replaces her whole look there, and her everyday clothes stay as they were
        com.beckytidus.girlfriendmod.item.Clothing.Piece[] kindOutfit = (ctx.equals("swim") || ctx.equals("cold") || ctx.equals("sleep")) ? kindOutfit(ctx) : null;
        if (kindOutfit != null) {
            vis = kindOutfit;
            over = null;
        }
        // nothing saved for the pool or the snow: a plain one-piece / a warm coat (Settings: "Dress for the weather")
        if (kindOutfit == null && over == null && com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits) {
            if (ctx.equals("swim")) over = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode("swimsuit:3A8FD0:FFFFFF:solid");
            if (ctx.equals("cold")) over = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode("winter_puffer:ECEFF4:FFFFFF:solid");
        }
        if (ctx.equals("none")) java.util.Arrays.fill(vis, null);
        if (over != null && over.def() != null) {
            if (ctx.equals("sleep")) { vis[0] = null; vis[1] = null; vis[3] = null; vis[5] = null; }
            if (ctx.equals("swim")) { vis[0] = null; vis[1] = null; vis[2] = null; vis[3] = null; vis[5] = null; }
            int si = over.def().slotIndex();
            vis[si] = over;
            if (si == 5) { vis[0] = null; vis[1] = null; } else if (si == 0 || si == 1) vis[5] = null;
        }
        if (!ctx.equals(clothesContext)) {
            if ((over != null || kindOutfit != null) && tickCount > 40) {
                say(switch (ctx) {
                    case "sleep" -> pick("Pajama time~ *changes into her pajamas*", "*slips into her pajamas* Okay, cuddle me~");
                    case "cold" -> pick("Brr! Let me put on something warm~", "*bundles up* It's freezing out here!");
                    default -> pick("Swimsuit on! Last one in is a rotten egg~", "*changes into her swimsuit* Splash time!");
                });
            } else if (clothesContext.length() > 0 && (wardrobeHas(clothesContext) || (com.beckytidus.girlfriendmod.util.ModSettings.autoOutfits && !clothesContext.equals("sleep") && !clothesContext.equals("none"))) && tickCount > 40) {
                say(pick("Back in my usual clothes~", "*changes back* There we go~"));
            }
            clothesContext = ctx;
        }
        StringBuilder sig = new StringBuilder();
        for (int i : new int[]{2, 1, 0, 5, 3, 4}) {
            if (vis[i] == null || vis[i].def() == null) continue;
            if (!sig.isEmpty()) sig.append(';');
            sig.append(vis[i].encode());
        }
        if (!tempOutfit.isEmpty() && level().getGameTime() < tempOutfitUntil) sig = new StringBuilder(tempOutfit);
        if (hasBackpack && !isInInteraction() && !sig.toString().contains("towel") && !sig.toString().contains("wedding")) {
            if (!sig.isEmpty()) sig.append(';');
            sig.append("backpack:A0673E:FFFFFF:solid");
        }
        for (String j : jewelry.isEmpty() ? new String[0] : jewelry.split(",")) {
            if (!sig.isEmpty()) sig.append(';');
            sig.append("jewelry_").append(j).append(":FFC83C:FFFFFF:solid");
        }
        if (!hair.isEmpty()) {
            if (!sig.isEmpty()) sig.append(';');
            sig.append("hair=").append(hair);
        }
        if (!sig.toString().equals(entityData.get(CLOTHES))) entityData.set(CLOTHES, sig.toString());
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < wardrobe.getContainerSize(); i++) {
            if (i > 0) all.append('|');
            com.beckytidus.girlfriendmod.item.Clothing.Piece p = com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(i));
            if (p != null) all.append(p.encode());
        }
        if (!all.toString().equals(entityData.get(WARDROBE_SIG))) entityData.set(WARDROBE_SIG, all.toString());
    }

    /** Wardrobe slots 0..8 as synced to clients (null = empty). */
    public com.beckytidus.girlfriendmod.item.Clothing.Piece[] getWardrobePieces() {
        String[] parts = entityData.get(WARDROBE_SIG).split("\\|", -1);
        com.beckytidus.girlfriendmod.item.Clothing.Piece[] out = new com.beckytidus.girlfriendmod.item.Clothing.Piece[com.beckytidus.girlfriendmod.interaction.Wardrobe.SIZE];
        for (int i = 0; i < out.length && i < parts.length; i++) out[i] = parts[i].isEmpty() ? null : com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(parts[i]);
        return out;
    }

    private long lastDressLine = -1000;

    /** From the dress-up screen: every piece is hers already, so this just swaps what's in the slot (null takes it off). */
    public void dress(int slot, com.beckytidus.girlfriendmod.item.Clothing.Piece piece) {
        if (slot < 0 || slot >= wardrobe.getContainerSize()) return;
        if (piece != null) {
            com.beckytidus.girlfriendmod.content.ClothingDef def = piece.def();
            if (def == null || !def.inWardrobe() || !com.beckytidus.girlfriendmod.item.Clothing.PATTERNS.contains(piece.pattern())) return;
            if (slot < 6 && def.slotIndex() != slot) return;
        }
        wardrobe.setItem(slot, piece == null ? ItemStack.EMPTY : com.beckytidus.girlfriendmod.item.Clothing.create(piece));
        tempOutfit = ""; // dressing her ends a temporary outfit (wedding dress, towel...)
        refreshClothes();
        long now = level().getGameTime();
        if (piece != null && now - lastDressLine > 400 && getRandom().nextInt(3) == 0) {
            lastDressLine = now;
            say(pick("*twirls* Cute?", "Ooh, I like this one~", "*checks herself out* Not bad, right?", "You have good taste~"));
        }
    }

    // ---------------------------------------------------------------- your jacket (his skin's jacket, kept privately in config/girlfriend-mod/clothes)

    public static final String HIS_JACKET = "your_jacket";

    public boolean wearingHisJacket() {
        return getClothesSignature().contains(HIS_JACKET + ":");
    }

    /** You take off your jacket and put it on her (over her clothes). Returns what she says. */
    public String wearHisJacket() {
        if (wearingHisJacket()) return pick("I'm already wearing it~ *snuggles into the collar* It smells like you.", "Mine now~ *hugs the jacket around herself*");
        com.beckytidus.girlfriendmod.content.ClothingDef def = com.beckytidus.girlfriendmod.content.GirlfriendContent.clothing(HIS_JACKET);
        if (def == null) return "Aww, I want to wear your jacket~ (its picture isn't set up yet: it goes in config/girlfriend-mod/clothes)";
        com.beckytidus.girlfriendmod.item.Clothing.Piece prev = com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(4));
        beforeHisJacket = prev == null ? "" : prev.encode();
        wardrobe.setItem(4, com.beckytidus.girlfriendmod.item.Clothing.create(new com.beckytidus.girlfriendmod.item.Clothing.Piece(HIS_JACKET, 0xFFFFFF, 0xFFFFFF, "solid")));
        tempOutfit = "";
        refreshClothes();
        setExpression(FACE_BLUSH, 120);
        spawnHeartParticles();
        triggerEmote(com.beckytidus.girlfriendmod.anim.Emotes.SHY, 40);
        addAffection(2);
        return pick("*slips into your jacket, sleeves way too long* ...it's so warm. And it smells like you~ 💙",
            "Your jacket?! *pulls it tight around herself* I'm never giving it back. Okay, maybe. Probably not~",
            "*wraps herself up in it and spins* How do I look in your jacket? Cute, right?");
    }

    /** She gives your jacket back (her old accessory goes back on). */
    public String returnHisJacket() {
        if (!wearingHisJacket()) return pick("I don't have your jacket, silly~", "*pats her pockets* Not me~");
        com.beckytidus.girlfriendmod.item.Clothing.Piece prev = beforeHisJacket == null || beforeHisJacket.isEmpty() ? null
            : com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(beforeHisJacket);
        wardrobe.setItem(4, prev == null ? ItemStack.EMPTY : com.beckytidus.girlfriendmod.item.Clothing.create(prev));
        beforeHisJacket = null;
        refreshClothes();
        return pick("*pouts and slips it off* Fiiine~ *puts it back on your shoulders* ...but I'm stealing it again later.",
            "*hands it back, still warm* Here~ I kept it warm for you 💙");
    }

    // ---------------------------------------------------------------- facial expression

    public static final int FACE_NONE = 0, FACE_BLUSH = 1, FACE_WINK = 2, FACE_SLEEPY = 3;

    public int getExpression() {
        return entityData.get(EXPRESSION);
    }

    /** Show an expression for a while (blush, wink, sleepy). */
    public void setExpression(int face, int ticks) {
        // asleep in the car: nothing makes her blush or wink until she wakes (a stray blush showed on a sleeping face)
        if (face != FACE_SLEEPY && face != FACE_NONE && !level().isClientSide() && getVehicle() != null && RideTalk.asleep(getVehicle())) return;
        entityData.set(EXPRESSION, face);
        expressionTicks = ticks;
    }

    /** You've been staring at her for a while... */
    public void onStaredAt() {
        if (isInInteraction() || isSulking()) return;
        setExpression(FACE_BLUSH, 120);
        triggerEmote(Emotes.SHY, 40);
        say(pick("W-what? Is there something on my face? *blushes*", "Stop staring~ you're making me all flustered!",
            "*hides her face* ...you're so embarrassing!", "Hehe... like what you see? *blushes*", "*looks away, blushing* ...dummy."));
    }

    // ---------------------------------------------------------------- her area (zone) and job there

    public static final String[] ZONE_JOBS = {"Lounge", "Farm", "Tidy up", "Protect", "Cook", "Sort chests", "Take care of home", "Animal care", "Paths & holes", "Tree farm"};
    public static final int JOB_LOUNGE = 0, JOB_FARM = 1, JOB_TIDY = 2, JOB_PROTECT = 3, JOB_COOK = 4, JOB_SORT = 5, JOB_HOME = 6, JOB_ANIMALS = 7, JOB_PATHS = 8, JOB_TREES = 9;
    private static final int MAX_ZONE = 40000;

    public int getZoneJob() {
        return entityData.get(ZONE_JOB);
    }

    public String getZoneJobName() {
        return ZONE_JOBS[Math.floorMod(getZoneJob(), ZONE_JOBS.length)];
    }

    public int getZoneSize() {
        return entityData.get(ZONE_SIZE);
    }

    public void cycleZoneJob() {
        int job = (getZoneJob() + 1) % ZONE_JOBS.length;
        while (job == JOB_PATHS || job == JOB_TREES) job = (job + 1) % ZONE_JOBS.length; // no digging or chopping: just home, food and love
        entityData.set(ZONE_JOB, job);
        life.home().syncActive();
        say(switch (job) {
            case JOB_FARM -> pick("I'll take care of the crops! Harvest and replant~", "Farm girl mode, activated!");
            case JOB_TIDY -> pick("I'll pick up everything lying around and put it in the chests~", "Tidy time! Our place will be spotless.");
            case JOB_PROTECT -> pick("Nothing gets into our area. I promise.", "I'll guard our home. Monsters, beware!");
            case JOB_COOK -> pick("I'll cook everything raw in our chests~ Keep the furnace fueled!", "Chef mode! Dinner's on me tonight~");
            case JOB_SORT -> pick("I'll organize our chests so everything's together~", "Sorting time! You won't recognize those chests.");
            case JOB_TREES -> pick("Tree farm! I'll chop the grown trees and plant new ones~", "Lumberjack mode! Keep some saplings in my pockets~");
            case JOB_HOME -> pick("I'll take care of everything~ the crops, dinner, the mess. Go have fun, " + petName() + "!", "Housewife mode! Leave it all to me~");
            default -> pick("I'll just relax around here~", "Lounging it is! Come visit me?");
        });
    }

    public java.util.Set<Long> getZone() {
        return zone;
    }

    public boolean hasZone() {
        return !zone.isEmpty() && zoneDim.equals(level().dimension().toString());
    }

    public static long column(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    public boolean inZone(BlockPos pos) {
        return zone.contains(column(pos.getX(), pos.getZ()));
    }

    /** Waiting (not following, not sitting) with an area: she stays in it and does her job. */
    public boolean isZoneWorking() {
        return !isFollowingOwner() && !isSitting() && !isSulking() && !isInInteraction() && hasZone() && !(life != null && life.surprise().busy());
    }

    private boolean guardsZone() {
        return getZoneJob() == JOB_PROTECT && isZoneWorking();
    }

    /** Add or remove columns. Returns how many changed. */
    /** Switch to a saved home's area. */
    public void loadZone(java.util.Collection<Long> columns, String dim, int job) {
        zone.clear();
        zone.addAll(columns);
        zoneDim = dim;
        entityData.set(ZONE_SIZE, zone.size());
        entityData.set(ZONE_JOB, Math.max(0, Math.min(ZONE_JOBS.length - 1, job)));
    }

    public int editZone(java.util.Collection<Long> columns, boolean add) {
        if (life.home().editHomeArea(columns, add)) return columns.size();
        int n = editZoneRaw(columns, add);
        life.home().syncActive();
        return n;
    }

    private int editZoneRaw(java.util.Collection<Long> columns, boolean add) {
        String dim = level().dimension().toString();
        if (!dim.equals(zoneDim)) {
            zone.clear();
            zoneDim = dim;
        }
        int changed = 0;
        for (long c : columns) {
            if (add) {
                if (zone.size() >= MAX_ZONE) break;
                if (zone.add(c)) changed++;
            } else if (zone.remove(c)) {
                changed++;
            }
        }
        entityData.set(ZONE_SIZE, zone.size());
        return changed;
    }

    public void clearZone() {
        zone.clear();
        entityData.set(ZONE_SIZE, 0);
    }

    public String petName() {
        return life.petName();
    }

    public void setSittingState(boolean sitting) {
        entityData.set(SITTING, sitting);
        if (sitting) getNavigation().stop();
    }

    // ---------------------------------------------------------------- what she knows about you

    /** Profile fields: nick, color, food, birthday (MM-DD), hobby, love. Stored as "key=value" lines; synced. */
    public static final String[] PROFILE_KEYS = {"nick", "color", "food", "birthday", "hobby", "love", "pets"};

    public String getProfile(String key) {
        for (String line : entityData.get(PROFILE).split("\n")) {
            int eq = line.indexOf('=');
            if (eq > 0 && line.substring(0, eq).equals(key)) return line.substring(eq + 1);
        }
        return "";
    }

    public boolean hasProfile() {
        return !entityData.get(PROFILE).isEmpty();
    }

    /** What she calls you: your nickname if you told her one. */
    public String callName(@Nullable Player who) {
        String nick = getProfile("nick");
        if (!nick.isBlank()) return nick;
        // pet names, never your username: the ones you set in About you first, else by how close you are
        String mine = getProfile("pets");
        if (!mine.isBlank()) {
            String[] names = mine.split(",");
            String n = names[getRandom().nextInt(names.length)].trim();
            if (!n.isEmpty()) return n;
        }
        RelationshipTier tier = getRelationshipTier();
        if (tier.atLeast(RelationshipTier.SOULMATE)) return pick("my love", "darling", "handsome", "baby");
        if (tier.atLeast(RelationshipTier.PARTNER)) return pick("baby", "honey", "sweetheart", "handsome");
        if (tier.atLeast(RelationshipTier.DATING)) return pick("babe", "sweetie", "cutie");
        return pick("cutie", "sweetie");
    }

    /** From the profile screen: "nick|color|food|birthday|hobby|love". */
    public void setProfileFrom(String arg, Player owner) {
        String[] p = arg.split("\\|", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < PROFILE_KEYS.length; i++) {
            String v = i < p.length ? p[i].replace('\n', ' ').trim() : "";
            if (v.length() > (i == 6 ? 80 : 40)) v = v.substring(0, i == 6 ? 80 : 40);
            if (i == 3) v = normalizeBirthday(v);
            if (v.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(PROFILE_KEYS[i]).append('=').append(v);
        }
        boolean first = !hasProfile();
        entityData.set(PROFILE, sb.toString());
        String nick = callName(owner);
        java.util.List<String> bits = new java.util.ArrayList<>();
        if (!getProfile("color").isEmpty()) bits.add(getProfile("color") + " is such a pretty color");
        if (!getProfile("food").isEmpty()) bits.add("I'll remember you love " + getProfile("food"));
        if (!getProfile("hobby").isEmpty()) bits.add("we should go " + getProfile("hobby").toLowerCase(java.util.Locale.ROOT) + " together");
        String extra = bits.isEmpty() ? "" : " " + capitalize(String.join(", and ", bits)) + "~";
        say((first ? "*writes it all down in her little notebook* " : "*updates her notebook* ") + nick + "... I like that." + extra
            + (getProfile("birthday").isEmpty() ? "" : " And I'm NOT forgetting your birthday!"));
        spawnHeartParticles();
        addAffection(2);
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** "3/14", "03-14", "March 14" ... -> "03-14" (or "" if it can't be read). */
    private static String normalizeBirthday(String v) {
        String s = v.toLowerCase(java.util.Locale.ROOT).trim();
        String[] months = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
        int month = -1, day = -1;
        for (int i = 0; i < 12; i++) if (s.contains(months[i])) month = i + 1;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(s);
        java.util.List<Integer> nums = new java.util.ArrayList<>();
        while (m.find()) nums.add(Integer.parseInt(m.group()));
        if (month > 0 && !nums.isEmpty()) day = nums.get(0);
        else if (nums.size() >= 2) { month = nums.get(0); day = nums.get(1); }
        if (month < 1 || month > 12 || day < 1 || day > 31) return "";
        return String.format(java.util.Locale.ROOT, "%02d-%02d", month, day);
    }

    private String profileLine(Player owner) {
        String nick = callName(owner);
        java.util.List<String> lines = new java.util.ArrayList<>();
        String color = getProfile("color"), food = getProfile("food"), hobby = getProfile("hobby"), love = getProfile("love");
        if (!color.isEmpty()) lines.add("I saw something " + color.toLowerCase(java.util.Locale.ROOT) + " today and thought of you, " + nick + "~");
        if (!food.isEmpty()) lines.add("I'm craving " + food + "... it's YOUR fault for loving it so much, hehe.");
        if (!food.isEmpty()) lines.add("Did you eat today, " + nick + "? Maybe some " + food + "?");
        if (!hobby.isEmpty()) lines.add("Wanna go " + hobby.toLowerCase(java.util.Locale.ROOT) + " later? I'll come with you~");
        if (!love.isEmpty()) lines.add(switch (love) {
            case "Hugs" -> "You said you love hugs... so *opens arms* come here~";
            case "Sweet words" -> "Have I told you today how amazing you are, " + nick + "? Because you are.";
            case "Gifts" -> "I'm saving up a little surprise for you~ Don't peek!";
            case "Time together" -> "My favorite thing? Just being next to you. Like right now.";
            default -> "Let me take care of you today, okay? You deserve it, " + nick + ".";
        });
        lines.add("I like calling you " + nick + ". It sounds like home.");
        return lines.get(getRandom().nextInt(lines.size()));
    }

    private void checkBirthday() {
        String bday = getProfile("birthday");
        if (bday.isEmpty() || !(getOwner() instanceof ServerPlayer owner) || owner.distanceToSqr(this) > 32 * 32) return;
        long today = com.beckytidus.girlfriendmod.util.GameCalendar.day(level());
        if (!com.beckytidus.girlfriendmod.util.GameCalendar.isBirthday(today, bday)) return;
        int year = com.beckytidus.girlfriendmod.util.GameCalendar.year(today);
        if (lastBirthdayYear == year) return;
        lastBirthdayYear = year;
        life().diary("It's his birthday!! I baked a cake (it only caught fire once).");
        say("HAPPY BIRTHDAY, " + callName(owner).toUpperCase(java.util.Locale.ROOT) + "!!! *throws confetti* I made you something~ ♥");
        triggerEmote(Emotes.CHEER, 40);
        spawnHeartParticles();
        giveToOwner(new ItemStack(net.minecraft.world.item.Items.CAKE));
    }

    // ---------------------------------------------------------------- outfits

    /** Saved outfits, 4 of them: each "slot@piece,slot@piece..." (empty = nothing saved). */
    /** A saved outfit. time: "morning", "afternoon", "swim" (worn in water), "cold" (worn in the cold), "date" or "any". pieces: "slot@piece,slot@piece". */
    public record Outfit(String name, String time, String pieces) {
        public static final java.util.List<String> TIMES = java.util.List.of("morning", "afternoon", "swim", "cold", "sleep", "date", "any");

        String encode() {
            return name + "~" + time + "~" + pieces;
        }
    }

    public static final int MAX_OUTFITS = 80;

    /** All saved outfits, in the order they were made (the screen sorts them). */
    public java.util.List<Outfit> outfitList() {
        java.util.List<Outfit> out = new java.util.ArrayList<>();
        String raw = entityData.get(OUTFITS);
        if (raw.isEmpty()) return out;
        String[] parts = raw.split("\\|", -1);
        for (int i = 0; i < parts.length; i++) {
            String e = parts[i];
            String[] f = e.split("~", -1);
            if (f.length == 3) out.add(new Outfit(f[0], Outfit.TIMES.contains(f[1]) ? f[1] : "any", f[2]));
            else if (!e.isEmpty()) out.add(new Outfit("Outfit " + (i + 1), "any", e)); // saved before outfits had names
        }
        return out;
    }

    private void setOutfits(java.util.List<Outfit> list) {
        StringBuilder sb = new StringBuilder();
        for (Outfit o : list) {
            if (!sb.isEmpty()) sb.append('|');
            sb.append(o.encode());
        }
        entityData.set(OUTFITS, sb.toString());
    }

    /** Just the pieces of every saved outfit (for the phone). */
    public String[] getOutfits() {
        return outfitList().stream().map(Outfit::pieces).toArray(String[]::new);
    }

    private static String cleanOutfitName(String name) {
        String n = name.replaceAll("[|~@,:]", "").trim();
        return n.length() > 24 ? n.substring(0, 24) : n;
    }

    /** Saves what she's wearing as a new outfit. */
    public void saveOutfit(String name, String time) {
        java.util.List<Outfit> list = outfitList();
        if (list.size() >= MAX_OUTFITS) {
            say("My wardrobe's full of outfits! Delete one first~");
            return;
        }
        String n = cleanOutfitName(name);
        if (n.isEmpty()) n = "Outfit " + (list.size() + 1);
        list.add(new Outfit(n, Outfit.TIMES.contains(time) ? time : "any", currentOutfitCode()));
        setOutfits(list);
        say(pick("Saved! I'll remember this one~", "\"" + n + "\", memorized! *strikes a pose*"));
    }

    /** Index-based edits from the outfits screen. */
    public void editOutfit(int index, String what, String value) {
        java.util.List<Outfit> list = outfitList();
        if (index < 0 || index >= list.size()) return;
        Outfit o = list.get(index);
        switch (what) {
            case "update" -> list.set(index, new Outfit(o.name(), o.time(), currentOutfitCode()));
            case "time" -> list.set(index, new Outfit(o.name(), Outfit.TIMES.contains(value) ? value : "any", o.pieces()));
            case "rename" -> {
                String n = cleanOutfitName(value);
                if (!n.isEmpty()) list.set(index, new Outfit(n, o.time(), o.pieces()));
            }
            case "delete" -> list.remove(index);
            default -> {
                return;
            }
        }
        setOutfits(list);
    }

    public void wearOutfit(int index) {
        java.util.List<Outfit> list = outfitList();
        if (index < 0 || index >= list.size()) return;
        String saved = list.get(index).pieces();
        tempOutfit = "";
        if (saved.isEmpty()) {
            say("There's nothing saved there yet~ Dress me up and press Save!");
            return;
        }
        String[] want = new String[6];
        for (String e : saved.split(",")) {
            int at = e.indexOf('@');
            if (at <= 0) continue;
            try {
                int slot = Integer.parseInt(e.substring(0, at));
                if (slot >= 0 && slot < 6) want[slot] = e.substring(at + 1);
            } catch (NumberFormatException ignored) {
            }
        }
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (int slot = 0; slot < 6; slot++) {
            ItemStack cur = wardrobe.getItem(slot);
            com.beckytidus.girlfriendmod.item.Clothing.Piece cp = com.beckytidus.girlfriendmod.item.Clothing.read(cur);
            if (want[slot] == null ? cur.isEmpty() : cp != null && cp.encode().equals(want[slot])) continue;
            if (!cur.isEmpty()) wardrobe.setItem(slot, ItemStack.EMPTY); // every piece stays in her wardrobe, so nothing to put away
            if (want[slot] == null) continue;
            boolean found = false;
            for (SimpleContainer from : new SimpleContainer[]{closet, storage}) {
                for (int i = 0; i < from.getContainerSize() && !found; i++) {
                    com.beckytidus.girlfriendmod.item.Clothing.Piece sp = com.beckytidus.girlfriendmod.item.Clothing.read(from.getItem(i));
                    if (sp != null && sp.encode().equals(want[slot])) {
                        wardrobe.setItem(slot, from.getItem(i).split(1));
                        found = true;
                    }
                }
            }
            if (!found) { // every piece is in her wardrobe now, so it's never really missing
                com.beckytidus.girlfriendmod.item.Clothing.Piece wp = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(want[slot]);
                if (wp != null && wp.def() != null) wardrobe.setItem(slot, com.beckytidus.girlfriendmod.item.Clothing.create(wp));
            }
        }
        storage.setChanged();
        refreshClothes();
        triggerEmote(Emotes.SPIN, 24);
        if (missing.isEmpty()) say(pick("*changes into outfit " + (index + 1) + "* Ta-da~ good pick, " + "baby 💕", "*twirls* Outfit " + (index + 1) + "~ you know what I like~"));
        else say("*changes* Hmm, I can't find my " + String.join(" or my ", missing) + "... Is it in your pockets?");
    }

    private long outfitPickDay = -1;
    private int outfitPickWindow = -1;

    /** Morning and afternoon she changes into one of your outfits saved for that time (or an Anytime one). */
    private void morningOutfit() {
        long day = com.beckytidus.girlfriendmod.util.GameCalendar.day(level());
        long t = level().getOverworldClockTime() % 24000L;
        int window = t >= 200 && t < 4000 ? 0 : t >= 6000 && t < 9000 ? 1 : -1;
        if (window < 0 || (day == outfitPickDay && window == outfitPickWindow) || isInInteraction() || isSleeping() || roleplay.active()) return;
        outfitPickDay = day;
        outfitPickWindow = window;
        int pickIndex = pickOutfit(window == 0 ? "morning" : "afternoon", currentOutfitCode());
        if (pickIndex >= 0) {
            wearOutfit(pickIndex);
            if (getRandom().nextBoolean() && getOwner() instanceof ServerPlayer owner && level() instanceof net.minecraft.server.level.ServerLevel sl) {
                String cap = pick(window == 0 ? "Good morning~ new outfit, what do you think?" : "Changed for the afternoon~ cute?", "Outfit check! ♥", "Do you like it? I picked it for you~");
                com.beckytidus.girlfriendmod.util.Later.run(80, () -> com.beckytidus.girlfriendmod.phone.PhoneServer.selfie(sl.getServer(), owner.getUUID(), this, cap, ""));
            }
        }
    }

    /**
     * She pulls out her phone and takes a selfie: the owner's game snaps a real photo from the phone's spot
     * (or uses the posed photo if she's out of sight). False if she can't right now.
     */
    public boolean takeSelfie(ServerPlayer owner, String caption, String look, String skin, String posed) {
        if (isInInteraction() || isSleeping() || !isAlive()) return false;
        getNavigation().stop(); // she stops to pose; your game takes the photo
        int id = getId();
        com.beckytidus.girlfriendmod.util.Later.run(4, () -> {
            if (isAlive() && !owner.hasDisconnected())
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(owner, new com.beckytidus.girlfriendmod.phone.PhonePayloads.Selfie(id, getDisplayNameForChat(), caption, look, skin, posed));
        });
        return true;
    }

    /** A random saved outfit for that time (falling back to Anytime ones), not the one she has on; -1 if none. */
    public int pickOutfit(String time, String wearing) {
        java.util.List<Outfit> list = outfitList();
        for (String want : new String[]{time, "any"}) {
            java.util.List<Integer> choices = new java.util.ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                Outfit o = list.get(i);
                if (o.time().equals(want) && !o.pieces().isEmpty() && !o.pieces().equals(wearing)) choices.add(i);
            }
            if (!choices.isEmpty()) return choices.get(getRandom().nextInt(choices.size()));
        }
        return -1;
    }

    private String currentOutfitCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            com.beckytidus.girlfriendmod.item.Clothing.Piece p = com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(i));
            if (p == null) continue;
            if (!sb.isEmpty()) sb.append(',');
            sb.append(i).append('@').append(p.encode());
        }
        return sb.toString();
    }

    /** After a sweet moment: the outfit she had on gets a little more special. */
    public void rememberOutfitMoment() {
        String sig = entityData.get(CLOTHES);
        if (sig.isEmpty()) return;
        int n = outfitMoments.merge(sig, 1, Integer::sum);
        if (outfitMoments.size() > 40) outfitMoments.entrySet().removeIf(e -> e.getValue() <= 1 && !e.getKey().equals(sig));
        boolean favorite = outfitMoments.values().stream().allMatch(v -> v <= n);
        if (favorite && n >= 3 && getRandom().nextInt(4) == 0) {
            say(pick("You always get extra cuddly when I wear this~ I'm keeping it on.", "I think this is your favorite outfit on me... right? Hehe~",
                "*looks down at her outfit* Lucky outfit. Every time I wear it, you hold me~"));
        }
    }

    /** Which saved Swimwear / Cold outfit she's in this time (picked when she changes, kept until she changes back). */
    private String kindOutfitCtx = "";
    private String kindOutfitPieces = "";

    @Nullable
    private com.beckytidus.girlfriendmod.item.Clothing.Piece[] kindOutfit(String ctx) {
        java.util.List<Outfit> list = outfitList();
        boolean still = ctx.equals(kindOutfitCtx) && list.stream().anyMatch(o -> o.time().equals(ctx) && o.pieces().equals(kindOutfitPieces));
        if (!still) {
            java.util.List<Outfit> choices = list.stream().filter(o -> o.time().equals(ctx) && !o.pieces().isEmpty()).toList();
            kindOutfitCtx = ctx;
            kindOutfitPieces = choices.isEmpty() ? "" : choices.get(getRandom().nextInt(choices.size())).pieces();
        }
        if (kindOutfitPieces.isEmpty()) return null;
        com.beckytidus.girlfriendmod.item.Clothing.Piece[] vis = new com.beckytidus.girlfriendmod.item.Clothing.Piece[6];
        for (String e : kindOutfitPieces.split(",")) {
            int at = e.indexOf('@');
            if (at <= 0) continue;
            try {
                int slot = Integer.parseInt(e.substring(0, at));
                if (slot >= 0 && slot < 6) vis[slot] = com.beckytidus.girlfriendmod.item.Clothing.Piece.decode(e.substring(at + 1));
            } catch (NumberFormatException ignored) {
            }
        }
        if (vis[5] != null) {
            vis[0] = null;
            vis[1] = null;
        }
        return vis;
    }

    private boolean wardrobeHas(String ctx) {
        if ((ctx.equals("swim") || ctx.equals("cold") || ctx.equals("sleep")) && outfitList().stream().anyMatch(o -> o.time().equals(ctx))) return true;
        int slot = switch (ctx) {
            case "sleep" -> 6;
            case "cold" -> 7;
            case "swim" -> 8;
            default -> -1;
        };
        return slot >= 0 && !wardrobe.getItem(slot).isEmpty();
    }

    private long pajamasUntil;

    /** Her own pajamas (from the wardrobe) for the next few ticks: the night routine. */
    public void bedtimeClothes(long ticks) {
        pajamasUntil = level().getGameTime() + ticks;
    }

    public boolean hasPajamas() {
        return !wardrobe.getItem(6).isEmpty();
    }

    /** Test hook: what she is dressed for right now ("swim", "cold", "sleep", "" ...) and what she shows. */
    public String testClothesContext() {
        return clothesContext + "|" + entityData.get(CLOTHES);
    }

    /** What the weather/bed/pool makes her wear right now: "" (her everyday look), "cold", "swim" or "sleep". */
    public String clothesContext() {
        return clothesContextNow();
    }

    /** Her everyday look (what's in her wardrobe's slots, a full outfit hiding the top and bottom), whatever the weather. */
    public String everydayLook() {
        com.beckytidus.girlfriendmod.item.Clothing.Piece[] vis = new com.beckytidus.girlfriendmod.item.Clothing.Piece[6];
        for (int i = 0; i < 6; i++) vis[i] = com.beckytidus.girlfriendmod.item.Clothing.read(wardrobe.getItem(i));
        if (vis[5] != null) {
            vis[0] = null;
            vis[1] = null;
        }
        StringBuilder sig = new StringBuilder();
        for (int i : new int[]{2, 1, 0, 5, 3, 4}) {
            if (vis[i] == null || vis[i].def() == null) continue;
            if (!sig.isEmpty()) sig.append(';');
            sig.append(vis[i].encode());
        }
        return sig.toString();
    }

    private String clothesContextNow() {
        if (session != null && session.stage() != null && session.stage().outfitContext != null) return session.stage().outfitContext;
        if (session != null) {
            InteractionDef d = session.def();
            if (d.untilOwnerWakes || (d.anchor != null && d.anchor.block.contains("bed"))) return "sleep";
        }
        if (level().getGameTime() < pajamasUntil) return "sleep";
        Player owner = getOwner();
        if (isInWater() || (owner != null && owner.isInWater() && owner.distanceToSqr(this) < 12 * 12)) return "swim";
        if (level().getBiome(blockPosition()).value().getBaseTemperature() < 0.15f) return "cold";
        if (life.home().wantsCozy() && !isFollowingOwner()) return "cold";
        if (com.beckytidus.girlfriendmod.util.Seasons.winter && level().dimension() == Level.OVERWORLD && level().canSeeSky(blockPosition())) return "cold";
        return "";
    }

    // ---------------------------------------------------------------- hair

    /** "style=RRGGBB" (style: original, twintails, ponytail, bob, straight; colour empty = natural), or "" for her own hair. */
    private String hair = "";
    private static final java.util.List<String> HAIR_STYLES = java.util.List.of("original", "twintails", "ponytail", "bob", "straight", "layered", "waves", "long_layers");

    public String getHair() {
        return hair;
    }

    /** Sets her hair right away, quietly ("style=RRGGBB" or ""). Used by the scene pictures. */
    public void setHairDirect(String value) {
        hair = value == null || value.equals("original=") ? "" : value;
        refreshClothes();
    }

    /** From her Hair menu: with a vanity nearby she walks over and does it there, otherwise right where she is. */
    public void changeHair(ServerPlayer player, String style, String colorHex) {
        if (!isOwnedBy(player) || !HAIR_STYLES.contains(style)) return;
        String next = com.beckytidus.girlfriendmod.content.HairLook.value(style, colorHex);
        if (next.equals(hair)) return;
        if (!(level() instanceof net.minecraft.server.level.ServerLevel sl) || isInInteraction() || isSleeping()) {
            setHairNow(next, false);
            return;
        }
        BlockPos vanity = com.beckytidus.girlfriendmod.interaction.SceneActions.find(sl, blockPosition(), 16,
            st -> st.is(com.beckytidus.girlfriendmod.registry.ItemRegistry.VANITY));
        if (vanity == null) {
            setHairNow(next, false);
            return;
        }
        pendingHair = next;
        int ticket = ++hairTicket;
        getNavigation().moveTo(vanity.getX() + 0.5, vanity.getY(), vanity.getZ() + 0.5, 1.0);
        say(pick("Ooh, a new look? One sec~ *skips to the vanity*", "Hair makeover!! Don't peek~ *runs to the vanity*", "*grabs her brush* Give me a minute, " + "you'll love it~"));
        hairAtVanity(vanity, ticket, 0);
    }

    private String pendingHair = "";
    private int hairTicket;

    private void hairAtVanity(BlockPos vanity, int ticket, int waited) {
        com.beckytidus.girlfriendmod.util.Later.run(10, () -> {
            if (ticket != hairTicket || !isAlive() || isRemoved()) return;
            boolean there = position().distanceToSqr(vanity.getX() + 0.5, vanity.getY(), vanity.getZ() + 0.5) < 2.5 * 2.5;
            if (!there && waited < 200) {
                hairAtVanity(vanity, ticket, waited + 10);
                return;
            }
            getNavigation().stop();
            getLookControl().setLookAt(vanity.getX() + 0.5, vanity.getY() + 1.2, vanity.getZ() + 0.5);
            say(pick("*sits at the vanity and brushes her hair out* ...one hundred strokes~", "*hums while she does her hair in the mirror*", "*ties, twists, pins* Almost done~"));
            com.beckytidus.girlfriendmod.util.Later.run(70, () -> {
                if (ticket != hairTicket || !isAlive() || isRemoved()) return;
                setHairNow(pendingHair, true);
            });
        });
    }

    private void setHairNow(String next, boolean vanity) {
        hair = next;
        refreshClothes();
        triggerEmote(Emotes.SPIN, 24);
        setExpression(FACE_BLUSH, 80);
        String style = next.isEmpty() ? "original" : next.substring(0, next.indexOf('='));
        say(switch (style) {
            case "twintails" -> pick("Twin tails~! *bounces so they swing* You wanted these, huh? Hehe~", "*flicks a twin tail at you* Hehe. Pull one and I'll bite~");
            case "ponytail" -> pick("High ponytail! *swishes it* Now I can see you better~", "*tightens her scrunchie* Sporty and cute~ good choice");
            case "bob" -> pick("*shakes her short hair* A bob! It feels so light~ thank you, baby", "Short hair~ It feels so light! Touch it, touch it~");
            case "waves" -> pick("*flips her long waves over her shoulder* Soft and wavy~ run your fingers through it?", "Long waves! *twirls one around her finger* I feel like a mermaid~");
            case "long_layers" -> pick("*blows her wispy bangs out of her eyes* Layers! It moves so much better now~", "Long layers and little bangs~ *peeks at you* Do I look cute?");
            case "layered" -> pick("*shakes out the layers* Two-tone! Dark on top, blonde at the ends~ it's so me now", "Curtain bangs and blonde ends~ *peeks at you through them* Cute, right?");
            case "straight" -> pick("*runs her fingers through it* All silky and straight~ I feel so pretty", "Long and sleek~ *tucks it behind her ear and smiles*");
            default -> pick("*fluffs her hair* There we go~ you picked it, so I already love it 💕", "*twirls a lock around her finger* Mm, I like this~ thank you, baby");
        });
        // you chose it, so she doesn't ask how it looks (she only asks when she changes something herself)
    }

    /** A temporary outfit (towel after a shower, wedding dress...) that overrides her wardrobe until the given game time. */
    private String tempOutfit = "";
    private long tempOutfitUntil;
    /** Read from the save: how long the temporary outfit had left (the clock starts again once she's in the world). */
    private long tempOutfitLeftOnLoad;

    public String activeTempOutfit() {
        return !tempOutfit.isEmpty() && level().getGameTime() < tempOutfitUntil ? tempOutfit : "";
    }

    /** What she's wearing for now (a scene's outfit), or "" when it's her own clothes. */
    public String getTempOutfit() {
        return tempOutfit == null || level().getGameTime() >= tempOutfitUntil ? "" : tempOutfit;
    }

    public void wearTemporarily(String signature, int ticks) {
        tempOutfit = signature;
        tempOutfitUntil = level().getGameTime() + ticks;
        refreshClothes();
    }

    public SimpleContainer getStorage() {
        return storage;
    }

    /**
     * Puts a stack in her pockets, merging with matching stacks first.
     * Shrinks {@code stack} by what fit; returns true if all of it fit.
     */
    public boolean keepItem(ItemStack stack) {
        for (int i = 0; i < storage.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack slot = storage.getItem(i);
            if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, stack) && slot.getCount() < slot.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < storage.getContainerSize() && !stack.isEmpty(); i++) {
            if (storage.getItem(i).isEmpty()) {
                storage.setItem(i, stack.copy());
                stack.setCount(0);
            }
        }
        storage.setChanged();
        return stack.isEmpty();
    }

    public void openInventory(ServerPlayer player) {
        GirlfriendInventory.open(this, player);
    }

    /** Cute reaction when you put something in her inventory or take something out. Rate limited. */
    public void onInventoryChange(ItemStack given, ItemStack taken) {
        long now = getWorldTime();
        if (!taken.isEmpty()) mommyCare.gaveHim();
        if (now - lastInventoryLineTick < 30) return;
        lastInventoryLineTick = now;
        String line = !given.isEmpty() ? com.beckytidus.girlfriendmod.dialogue.InventoryLines.given(this, given)
            : com.beckytidus.girlfriendmod.dialogue.InventoryLines.taken(this, taken);
        if (line == null) return;
        say(line);
        if (!given.isEmpty()) {
            if (!isInInteraction()) triggerEmote(Emotes.HAPPY, 24);
            addAffection(1);
            setMoodLevel(getMoodLevel() + 1);
            if (getRandom().nextFloat() < 0.5f) spawnHeartParticles();
        } else if (!isInInteraction()) {
            triggerEmote(Emotes.NOD, 16);
        }
    }

    /** Her stored things and anything she's wearing are never lost: they drop when she falls. */
    private void dropKeptItems() {
        Containers.dropContents(level(), this, storage);
        Containers.dropContents(level(), this, wardrobe);
        Containers.dropContents(level(), this, closet);
        for (EquipmentSlot slot : GirlfriendInventory.EQUIPMENT) {
            ItemStack stack = getItemBySlot(slot);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level(), getX(), getY(), getZ(), stack.copy());
                setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }
}
