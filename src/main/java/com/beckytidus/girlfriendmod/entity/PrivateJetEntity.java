package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.ride.Cabin;
import com.beckytidus.girlfriendmod.ride.Rides;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A chartered private jet (see {@link com.beckytidus.girlfriendmod.ride.PrivateJet}): white with a gold stripe, flown
 * by its pilot. You board, pick a city, and it takes off, climbs above the clouds, cruises, comes down and lands at
 * the place. Inside (drawn around you), the lounge: a cream leather sofa, club chairs, a bar, round windows.
 * It faces +z in its own space.
 */
public class PrivateJetEntity extends Mob implements Rides.Seated {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(PrivateJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BESIDE = SynchedEntityData.defineId(PrivateJetEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int PARKED = 0, TAKEOFF = 1, CLIMB = 2, CRUISE = 3, DESCENT = 4, FINAL = 5, LANDED = 6;

    /** Server: speed along the way it faces (blocks/tick), climb rate, where it's going. */
    public double speed, vy;
    public double tx, tz, landY = Double.NaN, cruiseY, startY;
    public String dest = "";
    public boolean hasDest;
    /** Server: ticks parked empty, ticks you've been aboard, who chartered it. */
    public int idle, aboard;
    /** She's offered the champagne this flight. */
    public boolean offered;
    public java.util.UUID hiredBy;
    /** Client, for drawing: the nose up/down and the bank. */
    public float roll, rollO;

    public PrivateJetEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, PARKED);
        builder.define(BESIDE, false);
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    /** Every phase this jet has been in (a bit for each), for the tests: a short one can fall between two looks. */
    public int phasesSeen = 1;

    public void setPhase(int p) {
        phasesSeen |= 1 << p;
        entityData.set(PHASE, p);
        boolean flying = p != PARKED && p != LANDED;
        setNoGravity(flying);
        noPhysics = flying;
    }

    public boolean flying() {
        int p = phase();
        return p != PARKED && p != LANDED;
    }

    @Override
    public String rideKind() {
        return "jet";
    }

    @Override
    public boolean herBeside() {
        return entityData.get(BESIDE);
    }

    @Override
    public void setHerBeside(boolean b) {
        entityData.set(BESIDE, b);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Phase", phase());
        out.putDouble("TX", tx);
        out.putDouble("TZ", tz);
        out.putDouble("CruiseY", cruiseY);
        out.putString("Dest", dest);
        out.putBoolean("HasDest", hasDest);
        if (!Double.isNaN(landY)) out.putDouble("LandY", landY);
        if (hiredBy != null) out.putString("HiredBy", hiredBy.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        int p = in.getIntOr("Phase", PARKED);
        tx = in.getDoubleOr("TX", getX());
        tz = in.getDoubleOr("TZ", getZ());
        cruiseY = in.getDoubleOr("CruiseY", getY() + 100);
        dest = in.getStringOr("Dest", "");
        hasDest = in.getBooleanOr("HasDest", false);
        landY = in.getDoubleOr("LandY", Double.NaN);
        String hb = in.getStringOr("HiredBy", "");
        hiredBy = hb.isEmpty() ? null : java.util.UUID.fromString(hb);
        // (a jet saved mid-air carries on: it was flying, it flies)
        setPhase(p);
        if (flying()) speed = 1.0;
    }

    // ---------------------------------------------------------------- seats

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (getPassengers().size() >= 2 || player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide()) player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return null; // the pilot flies it
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        boolean you = passenger instanceof Player;
        float x = you ? Cabin.JET_YOU_X : herBeside() ? Cabin.JET_BESIDE_X : Cabin.JET_HER_X;
        float z = you || herBeside() ? Cabin.JET_YOU_Z : Cabin.JET_HER_Z;
        return new Vec3(x, Cabin.JET_SEAT_Y, z).yRot(-getYRot() * ((float) Math.PI / 180F));
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        boolean across = !(passenger instanceof Player) && !herBeside();
        float face = getYRot() + (across ? 180 : 0);
        if (passenger instanceof LivingEntity le) le.setYBodyRot(face);
        if (!(passenger instanceof Player)) {
            float f = net.minecraft.util.Mth.wrapDegrees(passenger.getYRot() - face), g = net.minecraft.util.Mth.clamp(f, -70, 70);
            passenger.setYRot(passenger.getYRot() + g - f);
            passenger.yRotO += g - f;
            passenger.setYHeadRot(passenger.getYRot());
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!(passenger instanceof Player)) setHerBeside(false);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // out of the door on the left, down the steps
        return com.beckytidus.girlfriendmod.ride.SeatSafety.outAt(this, position().add(new Vec3(2.6, 0, 1.0).yRot(-getYRot() * ((float) Math.PI / 180F))), passenger);
    }

    // ---------------------------------------------------------------- flying

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            rollO = roll;
            // bank into turns (from how fast the heading changes)
            float turn = net.minecraft.util.Mth.wrapDegrees(getYRot() - yRotO);
            roll = flying() ? net.minecraft.util.Mth.lerp(0.1f, roll, net.minecraft.util.Mth.clamp(-turn * 8, -20, 20)) : roll * 0.8f;
            return;
        }
        com.beckytidus.girlfriendmod.ride.PrivateJet.tick(this);
    }

    /** Moves it one tick along its heading at its speed (and climb rate): the pilot's hands. */
    public void fly() {
        Vec3 dir = Vec3.directionFromRotation(0, getYRot());
        Vec3 d = new Vec3(dir.x * speed, vy, dir.z * speed);
        setDeltaMovement(d);
        setPos(getX() + d.x, getY() + d.y, getZ() + d.z);
        // the nose follows the climb
        float pitch = (float) -Math.toDegrees(Math.atan2(vy, Math.max(0.2, speed)));
        setXRot(net.minecraft.util.Mth.approachDegrees(getXRot(), net.minecraft.util.Mth.clamp(pitch, -12, 14), 0.6f));
    }

    @Override
    public void travel(Vec3 input) {
        if (flying()) return; // (the pilot moves it: see fly)
        super.travel(input);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false; // a chartered jet isn't yours to break
    }

    /** Seen from far off (it's big, and in the sky). */
    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 400 * 400;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return !flying();
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }
}
