package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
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
import net.minecraft.world.phys.Vec3;

/**
 * A little two-seat helicopter (it lives on the penthouse helipad). Right-click to get in; she sits beside you.
 * Space climbs, Ctrl (sprint) sinks, W / S fly forward and back, A / D slide sideways, and it turns to where you look.
 * Let go of everything and it hovers. With nobody flying it, it settles gently to the ground. It never breaks blocks.
 */
public class HeliEntity extends Mob {
    private static final EntityDataAccessor<Boolean> ENGINE = SynchedEntityData.defineId(HeliEntity.class, EntityDataSerializers.BOOLEAN);
    /** Set on the client from the keys (see HeliClient). */
    public static volatile boolean upKey, downKey;
    public static final double MAX_FORWARD = 1.1, MAX_SIDE = 0.5, CLIMB = 0.45;

    /** Velocity it's flying at (client of the pilot), the tilt for drawing, and the rotor angle. */
    public double vx, vy, vz;
    public float tilt, tiltO, bank, bankO, rotor, rotorO, rotorSpeed;

    public HeliEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createHeliAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENGINE, false);
    }

    public boolean engineOn() {
        return entityData.get(ENGINE);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (getPassengers().size() >= 2) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            player.startRiding(this);
            if (getPassengers().size() == 1)
                for (GirlFriendEntity g : level().getEntitiesOfClass(GirlFriendEntity.class, getBoundingBox().inflate(10),
                    g -> !(g instanceof FriendEntity) && player.getUUID().equals(g.getOwnerUUID()) && !g.isInInteraction() && !g.isSitting())) {
                    g.startRiding(this, true, true);
                    g.say(g.pick("A helicopter?! Okay, I'm officially a movie star.", "Headset on. Let's go see the city lights~",
                        "Fly us over the skyscrapers? Pleeease?", "I'm holding your hand the whole time. Don't make it weird."));
                    break;
                }
            if (player instanceof net.minecraft.server.level.ServerPlayer sp)
                sp.sendSystemMessage(Component.literal("Space up · Ctrl down · W/S forward/back · A/D slide · turn by looking · let go to hover · Shift to get out").withColor(0xFF9FD0), false); // (in chat: too long for the bar above the hotbar)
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

    /** Pilot on the left, her on the right, side by side in the bubble. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int i = getPassengers().indexOf(passenger);
        return new Vec3(i <= 0 ? 0.42 : -0.42, 0.55, 0.55).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity le) le.setYBodyRot(getYRot());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return com.beckytidus.girlfriendmod.ride.SeatSafety.outAt(this, position().add(new Vec3(getPassengers().indexOf(passenger) <= 0 ? 2.2 : -2.2, 0, 0).yRot(-getYRot() * Mth.DEG_TO_RAD)), passenger);
    }

    @Override
    protected void tickRidden(Player pilot, Vec3 input) {
        super.tickRidden(pilot, input);
        float yaw = getYRot();
        yaw += Mth.clamp(Mth.wrapDegrees(pilot.getYRot() - yaw), -3.5f, 3.5f);
        setYRot(yaw);
        yRotO = yaw;
        yBodyRot = yaw;
        yHeadRot = yaw;
        Vec3 fwd = Vec3.directionFromRotation(0, yaw), side = new Vec3(fwd.z, 0, -fwd.x);
        double f = pilot.zza * MAX_FORWARD, s = pilot.xxa * MAX_SIDE;
        double tx = fwd.x * f + side.x * s, tz = fwd.z * f + side.z * s;
        double ty = upKey ? CLIMB : downKey ? -CLIMB : 0;
        vx += Mth.clamp(tx - vx, -0.05, 0.05);
        vz += Mth.clamp(tz - vz, -0.05, 0.05);
        vy += Mth.clamp(ty - vy, -0.06, 0.06);
        tiltO = tilt;
        bankO = bank;
        double along = vx * fwd.x + vz * fwd.z, across = vx * side.x + vz * side.z;
        tilt = Mth.lerp(0.2f, tilt, (float) (along * 14));
        bank = Mth.lerp(0.2f, bank, (float) (across * 20));
        if (level().isClientSide()) entityData.set(ENGINE, true);
    }

    @Override
    protected Vec3 getRiddenInput(Player driver, Vec3 input) {
        return Vec3.ZERO;
    }

    @Override
    public void travel(Vec3 input) {
        if (getControllingPassenger() == null) {
            // nobody flying: it settles down gently
            setNoGravity(false);
            vx *= 0.9;
            vz *= 0.9;
            vy = onGround() ? 0 : Math.max(-0.25, vy - 0.02);
            setDeltaMovement(vx, vy, vz);
            move(MoverType.SELF, getDeltaMovement());
            return;
        }
        if (!isLocalInstanceAuthoritative()) return;
        setNoGravity(true);
        Vec3 v = new Vec3(vx, vy, vz);
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        if (horizontalCollision) {
            vx *= 0.2;
            vz *= 0.2;
        }
        if (verticalCollision) vy = 0;
    }

    private boolean wasFlying;

    @Override
    public void tick() {
        super.tick();
        boolean flying = getControllingPassenger() != null;
        rotorO = rotor;
        rotorSpeed = Mth.approach(rotorSpeed, flying || engineOn() && !onGround() ? 1.0f : 0f, flying ? 0.04f : 0.01f);
        rotor += rotorSpeed * 0.9f;
        if (!level().isClientSide()) {
            if (!flying && engineOn()) entityData.set(ENGINE, false);
            if (flying && !engineOn()) entityData.set(ENGINE, true);
            boolean air = !onGround();
            if (flying && air != wasFlying && tickCount > 20) RideTalk.event(this, air ? "takeoff" : "land");
            wasFlying = air;
            if (flying && tickCount % 8 == 0)
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, 0.35f, 0.35f);
        }
    }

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
            ItemStack item = new ItemStack(ItemRegistry.HELICOPTER);
            if (!p.getInventory().add(item)) spawnAtLocation(level, item);
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 0.8f);
            discard();
            return true;
        }
        return false;
    }
}
