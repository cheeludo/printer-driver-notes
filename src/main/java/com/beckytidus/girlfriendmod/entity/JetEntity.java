package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A two-seat fighter jet, arcade style. Right-click to climb in (she takes the back seat). W / S throttle up and down,
 * Space for the afterburner, aim with your mouse (the jet follows where you look), A / D for a little rudder and roll.
 * Get it rolling fast and pull up to take off; come in slow and level to land. Left mouse fires the cannon, right mouse
 * a heat-seeking missile. Nothing it does ever breaks a block: it bumps off buildings, and its rounds and missiles
 * only hurt mobs (never you, her, her friends or villagers). Punch it when it's empty to pack it away.
 */
public class JetEntity extends Mob {
    private static final EntityDataAccessor<Float> THROTTLE = SynchedEntityData.defineId(JetEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BURNER = SynchedEntityData.defineId(JetEntity.class, EntityDataSerializers.BOOLEAN);
    /** Crashed: drawn as a charred wreck, belly down, canopy gone (until it's towed). */
    private static final EntityDataAccessor<Boolean> WRECKED = SynchedEntityData.defineId(JetEntity.class, EntityDataSerializers.BOOLEAN);

    public static final double MAX_SPEED = 2.4, BURNER_SPEED = 3.6, TAKEOFF = 1.0, STALL = 0.75;
    /** Set on the client by the keys (see client JetClient): afterburner held. */
    public static volatile boolean boostKey;

    /** Client: tells the server the jet crashed (set by the client's JetClient; nothing on a server). */
    public static Runnable CRASH_SENDER = () -> {};

    /** The flight model's state (client, while you fly it). */
    private final com.beckytidus.girlfriendmod.ride.Flight.State flight = new com.beckytidus.girlfriendmod.ride.Flight.State();
    /** Client: a crash has been reported for this flight already. Server: ticks left of the burning wreck, and whose it was. */
    private boolean crashSent;
    /** Client: ticks since it left the ground. */
    private int airTicks;
    public int wreck;
    private java.util.UUID wreckOwner;

    /** Current airspeed in blocks per tick, and whether it's flying. */
    public double speed;
    public boolean airborne;
    /** Client, for drawing: the bank angle, and last tick's. */
    public float roll, rollO;
    public int missileCooldown, gunHeat;

    public JetEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createJetAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.05)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(THROTTLE, 0f);
        builder.define(BURNER, false);
        builder.define(WRECKED, false);
    }

    public float throttle() {
        return entityData.get(THROTTLE);
    }

    public boolean burner() {
        return entityData.get(BURNER);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
    }

    // ---------------------------------------------------------------- seats

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (getPassengers().size() >= 2 || wreck > 0) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            player.startRiding(this);
            // she hops in the back if she's close
            if (getPassengers().size() == 1)
                for (GirlFriendEntity g : level().getEntitiesOfClass(GirlFriendEntity.class, getBoundingBox().inflate(10),
                    g -> !(g instanceof FriendEntity) && player.getUUID().equals(g.getOwnerUUID()) && !g.isInInteraction() && !g.isSitting())) {
                    g.startRiding(this, true, true);
                    g.say(g.pick("Back seat! I'm your radar girl. Let's go~", "Okay okay okay, I'm strapped in. Don't do any loops. ...Do ONE loop.",
                        "Top gun! Take my breath away~", "If I scream, it's a happy scream."));
                    break;
                }
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendSystemMessage(Component.literal("W/S throttle · Space afterburner · aim with the mouse · A/D rudder · left click cannon · right click heat-seeker · Shift to get out")
                .withColor(0xFF9FD0), false); // (in chat: too long for the bar above the hotbar, it ran off both sides)
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2 && wreck <= 0;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    /** Pilot up front, her right behind (a tandem cockpit), turned with the jet. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int i = getPassengers().indexOf(passenger);
        Vec3 seat = new Vec3(0, 1.05, i <= 0 ? 2.1 : 0.9);
        return seat.xRot(-getXRot() * Mth.DEG_TO_RAD).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity le) le.setYBodyRot(getYRot());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return com.beckytidus.girlfriendmod.ride.SeatSafety.outAt(this, position().add(new Vec3(getPassengers().indexOf(passenger) <= 0 ? 3.2 : -3.2, 0, 0).yRot(-getYRot() * Mth.DEG_TO_RAD)), passenger);
    }

    // ---------------------------------------------------------------- flying (runs where the pilot is: on your own client)

    @Override
    protected void tickRidden(Player pilot, Vec3 input) {
        super.tickRidden(pilot, input);
        float t = throttle();
        if (pilot.zza > 0) t = Math.min(1, t + 0.02f);
        else if (pilot.zza < 0) t = Math.max(0, t - 0.035f);
        boolean burn = boostKey && t > 0.4f && level().isClientSide();
        entityData.set(THROTTLE, t);
        entityData.set(BURNER, burn);
        float yaw = getYRot(), pitch = getXRot();
        if (!airborne) {
            double target = t * MAX_SPEED + (burn ? BURNER_SPEED - MAX_SPEED : 0);
            double rate = target > speed ? (burn ? 0.06 : 0.03) : 0.05;
            speed += Mth.clamp(target - speed, -rate, rate);
        }
        float rudder = -pilot.xxa * 1.6f;
        if (!airborne) {
            // taxiing: steer with A / D, nose level; pull up past takeoff speed to fly
            float grip = (float) Math.min(1, speed / 0.25);
            yaw += rudder * 1.8f * grip;
            pitch = Mth.approach(pitch, 0, 4);
            if (speed > TAKEOFF && pilot.getXRot() < -8) airborne = true;
        } else {
            // flying: it banks into turns, carries momentum, trades height for speed (see ride.Flight)
            flight.speed = speed;
            flight.yaw = yaw;
            flight.pitch = pitch;
            flight.roll = roll;
            com.beckytidus.girlfriendmod.ride.Flight.step(flight, pilot.getYRot(), pilot.getXRot(), t, burn, pilot.xxa);
            speed = flight.speed;
            yaw = flight.yaw;
            pitch = flight.pitch;
            rollO = roll;
            roll = flight.roll;
        }
        setYRot(yaw);
        setXRot(pitch);
        yRotO = yaw;
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    protected Vec3 getRiddenInput(Player driver, Vec3 input) {
        return Vec3.ZERO;
    }

    /** We move ourselves: along the nose when flying, along the ground (with gravity) when taxiing. */
    @Override
    public void travel(Vec3 input) {
        if (getControllingPassenger() == null) {
            airborne = airborne && !onGround();
            setNoGravity(false);
            speed *= onGround() ? 0.9 : 0.99;
            Vec3 dir = Vec3.directionFromRotation(airborne ? getXRot() : 0, getYRot());
            setDeltaMovement(dir.x * speed, getDeltaMovement().y - 0.08, dir.z * speed);
            move(MoverType.SELF, getDeltaMovement());
            if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
            return;
        }
        if (!isLocalInstanceAuthoritative()) return;
        if (airborne) {
            setNoGravity(true);
            Vec3 v = Vec3.directionFromRotation(getXRot(), getYRot()).scale(speed);
            v = v.add(0, -com.beckytidus.girlfriendmod.ride.Flight.sink(speed), 0); // too slow: it sinks
            setDeltaMovement(v);
            double bx = getX(), bz = getZ();
            move(MoverType.SELF, v);
            airTicks++;
            // a wall is something that stopped it (a scrape or a kerb it rides over isn't), and the ground only counts
            // when it comes down onto it; nothing counts in the first second off the runway
            double went = Math.hypot(getX() - bx, getZ() - bz), meant = Math.hypot(v.x, v.z);
            boolean settled = airTicks > 20;
            boolean wall = settled && horizontalCollision && went < meant * 0.4, ground = settled && verticalCollision && v.y < -0.05;
            if (com.beckytidus.girlfriendmod.ride.Flight.crash(speed, wall, ground, getXRot())) {
                // a crash: the server blows it up (fire and smoke, no blocks broken) and puts you both down safe
                if (!crashSent && level().isClientSide()) {
                    crashSent = true;
                    com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[jet] crash: speed={} wall={} ground={} went={} meant={} pitch={} air={} vy={}",
                        String.format(java.util.Locale.ROOT, "%.2f", speed), wall, ground, String.format(java.util.Locale.ROOT, "%.2f", went), String.format(java.util.Locale.ROOT, "%.2f", meant),
                        getXRot(), airTicks, String.format(java.util.Locale.ROOT, "%.2f", v.y));
                    CRASH_SENDER.run();
                }
                speed = 0;
                return;
            }
            if (wall) speed *= 0.3; // a scrape at a crawl: bumps off
            if (onGround() && v.y <= 0 && getXRot() > -12) {
                airborne = false; // touchdown
                setXRot(0);
            } else if (verticalCollision && !onGround()) speed *= 0.5;
        } else {
            airTicks = 0;
            setNoGravity(false);
            Vec3 dir = Vec3.directionFromRotation(0, getYRot());
            double vy = onGround() ? -0.08 : getDeltaMovement().y - 0.08;
            Vec3 v = new Vec3(dir.x * speed, vy, dir.z * speed);
            setDeltaMovement(v);
            move(MoverType.SELF, v);
        }
    }

    private boolean valetChecked;

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            if (!valetChecked) {
                valetChecked = true;
                if (Valet.retired(this)) { // replaced by a fresh one while it was parked out of reach
                    discard();
                    return;
                }
            }
            if (getControllingPassenger() instanceof net.minecraft.server.level.ServerPlayer driver && tickCount % 20 == 0) Valet.remember(driver, this);
            if (tickCount % 5 == 0) RideTalk.jet(this);
            if (wreck > 0 && level() instanceof ServerLevel sl) wreckTick(sl);
            else if (tickCount % 20 == 0) {
                // (the last two seconds: the newer one could have been taken just after the impact)
                healthBefore2.clear();
                healthBefore2.putAll(healthBefore);
                healthBefore.clear();
                for (Entity e : getPassengers()) if (e instanceof LivingEntity le) healthBefore.put(le.getUUID(), le.getHealth());
            }
        }
        super.tick();
        if (missileCooldown > 0) missileCooldown--;
        if (gunHeat > 0) gunHeat--;
        if (getControllingPassenger() == null) {
            rollO = roll;
            roll *= 0.8f;
        }
        if (level().isClientSide() && burner() && getControllingPassenger() != null) {
            Vec3 back = position().add(new Vec3(0, 1.0, -5.6).xRot(-getXRot() * Mth.DEG_TO_RAD).yRot(-getYRot() * Mth.DEG_TO_RAD));
            for (int i = 0; i < 2; i++) level().addParticle(ParticleTypes.FLAME, back.x, back.y, back.z, 0, 0, 0);
        }
        if (!level().isClientSide() && getControllingPassenger() != null && tickCount % 10 == 0)
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, 0.25f + throttle() * 0.4f, 0.5f + throttle() * 0.5f);
    }

    /** For tests: crashes so far. */
    public static int crashes;
    /** How long the wreck burns (ticks) before it's towed away (back into your pocket). */
    public static final int WRECK_TICKS = 100;

    /**
     * Crashed (server): a big fireball and smoke, no blocks broken and nobody hurt; you and her are set down safe beside
     * it, the wreck burns a few seconds, then the jet's back in your inventory.
     */
    /** Is it a wreck (client and server)? */
    public boolean wrecked() {
        return entityData.get(WRECKED);
    }

    public void crash(net.minecraft.server.level.ServerPlayer pilot) {
        if (wreck > 0 || !(level() instanceof ServerLevel level)) return;
        crashes++;
        wreck = WRECK_TICKS;
        entityData.set(WRECKED, true);
        entityData.set(BURNER, false);
        wreckOwner = pilot.getUUID();
        speed = 0;
        airborne = false;
        setDeltaMovement(Vec3.ZERO);
        Vec3 at = position().add(0, 1, 0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 2, 1.5, 0.8, 1.5, 0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 60, 2.5, 1, 2.5, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 50, 2.5, 1.5, 2.5, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 4f, 0.8f);
        java.util.List<Entity> riders = new java.util.ArrayList<>(getPassengers());
        for (Entity e : riders)
            if (e instanceof LivingEntity le) com.beckytidus.girlfriendmod.GirlfriendMod.LOGGER.info("[jet] crash: {} health {} (a second ago {}, two ago {}), last hurt by {}", le.getName().getString(),
                le.getHealth(), healthBefore.get(le.getUUID()), healthBefore2.get(le.getUUID()), le.getLastDamageSource() == null ? "-" : le.getLastDamageSource().getMsgId());
        ejectPassengers();
        // the wreck comes down where it hit (on the ground, not hanging in the sky)
        setNoGravity(false);
        net.minecraft.core.BlockPos below = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockPosition());
        if (below.getY() < getY()) teleportTo(getX(), below.getY(), getZ());
        setXRot(0);
        int n = 0;
        for (Entity e : riders) {
            // down safe, a few blocks to the side on solid ground
            Vec3 side = new Vec3(n++ == 0 ? 4.5 : -4.5, 0, -2).yRot(-getYRot() * Mth.DEG_TO_RAD);
            net.minecraft.core.BlockPos col = net.minecraft.core.BlockPos.containing(getX() + side.x, getY(), getZ() + side.z);
            net.minecraft.core.BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
            e.teleportTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
            e.resetFallDistance();
            e.setDeltaMovement(Vec3.ZERO);
            if (e instanceof LivingEntity le) {
                le.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 60, 4, false, false));
                // (and nobody comes out of it hurt, not even by the impact a moment before: see wreckTick)
                safe.put(le, Math.max(le.getHealth(), Math.max(healthBefore.getOrDefault(le.getUUID(), 0f), healthBefore2.getOrDefault(le.getUUID(), 0f))));
            }
            if (e instanceof GirlFriendEntity g) g.sayUrgent(g.pick("*coughing* Are you okay?! Babe! ...Okay. Okay, we're fine. That was TERRIFYING.",
                "*crawls out* ...Still alive! Are YOU okay? Let me see you.", "We crashed. We CRASHED. *hugs you tight* Don't ever do that again. ...Maybe again."));
        }
        pilot.sendSystemMessage(Component.literal("💥 Crashed! Nobody's hurt. The jet's towed back into your inventory in a moment.").withColor(0xFFB070), true);
    }

    /** Riders' health a second ago (a crash heals back to it: the impact itself can hurt a moment before it's reported). */
    private final java.util.Map<java.util.UUID, Float> healthBefore = new java.util.HashMap<>(), healthBefore2 = new java.util.HashMap<>();

    /** Who came out of the crash, and their health going in: kept topped up while the wreck burns (nobody's hurt). */
    private final java.util.Map<LivingEntity, Float> safe = new java.util.HashMap<>();

    private void wreckTick(ServerLevel level) {
        for (var e : safe.entrySet()) {
            LivingEntity le = e.getKey();
            if (!le.isAlive()) continue;
            le.resetFallDistance();
            if (le.getHealth() < e.getValue()) le.setHealth(e.getValue());
        }
        Vec3 at = position();
        if (wreck % 3 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 1.5, at.z, 2, 1.5, 0.3, 1.5, 0.01);
        if (wreck % 4 == 0) level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.8, at.z, 3, 1.8, 0.3, 1.8, 0.01);
        if (--wreck > 0) return;
        // towed away: back into its owner's inventory (or dropped where it was if they're not around)
        ItemStack item = new ItemStack(ItemRegistry.FIGHTER_JET);
        Player owner = wreckOwner == null ? null : level.getPlayerByUUID(wreckOwner);
        if (owner == null || !owner.getInventory().add(item)) spawnAtLocation(level, item);
        discard();
    }

    /** No AI, no fall damage, no drowning: it only goes where you fly it. */
    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        for (Entity e : getPassengers()) e.resetFallDistance();
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    /** Punch it while it's empty to pack it away. Nothing else hurts it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player p && getPassengers().isEmpty()) {
            ItemStack item = new ItemStack(ItemRegistry.FIGHTER_JET);
            if (!p.getInventory().add(item)) spawnAtLocation(level, item);
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 0.8f);
            discard();
            return true;
        }
        return false;
    }
}
