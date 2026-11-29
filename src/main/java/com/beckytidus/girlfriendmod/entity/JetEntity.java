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

    public static final double MAX_SPEED = 2.4, BURNER_SPEED = 3.6, TAKEOFF = 1.0, STALL = 0.75;
    /** Set on the client by the keys (see client JetClient): afterburner held. */
    public static volatile boolean boostKey;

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
        if (getPassengers().size() >= 2) return InteractionResult.PASS;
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
                .withColor(0xFF9FD0), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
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
        return position().add(new Vec3(getPassengers().indexOf(passenger) <= 0 ? 3.2 : -3.2, 0, 0).yRot(-getYRot() * Mth.DEG_TO_RAD));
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
        double target = t * MAX_SPEED + (burn ? BURNER_SPEED - MAX_SPEED : 0);
        double rate = target > speed ? (burn ? 0.06 : 0.03) : (airborne ? 0.015 : 0.05);
        speed += Mth.clamp(target - speed, -rate, rate);
        if (horizontalCollision) speed *= 0.3; // bumps off buildings, never breaks them
        float yaw = getYRot(), pitch = getXRot();
        float rudder = -pilot.xxa * 1.6f;
        if (!airborne) {
            // taxiing: steer with A / D, nose level; pull up past takeoff speed to fly
            float grip = (float) Math.min(1, speed / 0.25);
            yaw += rudder * 1.8f * grip;
            pitch = Mth.approach(pitch, 0, 4);
            if (speed > TAKEOFF && pilot.getXRot() < -8) airborne = true;
        } else {
            float wantYaw = pilot.getYRot(), wantPitch = Mth.clamp(pilot.getXRot(), -80, 80);
            float agility = (float) Mth.clamp(speed / 1.4, 0.35, 1.0);
            float dyaw = Mth.clamp(Mth.wrapDegrees(wantYaw - yaw), -4.2f * agility, 4.2f * agility);
            yaw += dyaw + rudder;
            pitch += Mth.clamp(wantPitch - pitch, -3.6f * agility, 3.6f * agility);
            rollO = roll;
            roll = Mth.lerp(0.25f, roll, Mth.clamp(dyaw * 14f - pilot.xxa * 25f, -80, 80));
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
            if (speed < STALL) v = v.add(0, -(STALL - speed) * 0.7, 0); // too slow: it sinks
            setDeltaMovement(v);
            move(MoverType.SELF, v);
            if (onGround() && getXRot() > -12 && speed < 1.8) {
                airborne = false; // touchdown
                setXRot(0);
            }
            if (verticalCollision && !onGround()) speed *= 0.5;
        } else {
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
