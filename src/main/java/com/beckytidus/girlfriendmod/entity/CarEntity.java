package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.registry.ItemRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Your car: a little two-seat convertible. Right-click to get in (you drive, she hops into the passenger seat),
 * W/S to go and brake, A/D to steer, Shift to get out. Right-click it with a dye to repaint it; punch it to put
 * it back in your pocket as car keys. It climbs one-block steps.
 */
public class CarEntity extends Mob {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.INT);
    /** Parked in front of a TV that's on: a drive-in movie (she snuggles over to your seat). */
    private static final EntityDataAccessor<Boolean> DRIVE_IN = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    public static final double MAX_SPEED = 0.55, REVERSE = 0.18;
    /** Current speed along the way it faces (blocks / tick); negative = reversing. */
    private double speed;
    /** Client: how far the wheels have rolled, and the steering angle, for the renderer. */
    public float wheelSpin, wheelSpinO, steer, steerO;

    public CarEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createCarAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.05)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOR, DyeColor.PINK.getId());
        builder.define(DRIVE_IN, false);
    }

    public boolean isDriveIn() {
        return entityData.get(DRIVE_IN);
    }

    public void setDriveIn(boolean on) {
        entityData.set(DRIVE_IN, on);
    }

    /** A spot on the hood, in world space: side = + to the car's left (driver side), forward = blocks toward the nose. */
    public Vec3 hoodSpot(double side, double forward) {
        return position().add(new Vec3(side, 0.7, forward).yRot(-getYRot() * ((float) Math.PI / 180F)));
    }

    public DyeColor getColor() {
        return DyeColor.byId(entityData.get(COLOR));
    }

    public void setColor(DyeColor c) {
        entityData.set(COLOR, c.getId());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("CarColor", entityData.get(COLOR));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(COLOR, input.getIntOr("CarColor", DyeColor.PINK.getId()));
    }

    // ---------------------------------------------------------------- getting in

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.endsWith("_dye")) {
            DyeColor c = DyeColor.byName(path.substring(0, path.length() - 4), null);
            if (c != null) {
                if (!level().isClientSide()) {
                    setColor(c);
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    playSound(SoundEvents.DYE_USE, 1f, 1f);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (player.isSecondaryUseActive()) {
            // honk!
            if (!level().isClientSide()) level().playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.NEUTRAL, 1f, 1.6f);
            return InteractionResult.SUCCESS;
        }
        if (getPassengers().size() >= 2) return InteractionResult.PASS;
        if (!level().isClientSide()) player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    /** The driver is whoever got in first (if it's a player). */
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    /** Driver on the left, passenger on the right, both low in the seats. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int i = getPassengers().indexOf(passenger);
        double side = i <= 0 ? 0.36 : -0.36; // +x is the car's left when it faces +z
        return new Vec3(side, 0.42, -0.05).yRot(-getYRot() * ((float) Math.PI / 180F));
    }

    /** Everyone sits facing the way the car points (you can still look around, like in a boat). */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity le) le.setYBodyRot(getYRot());
        if (!(passenger instanceof Player)) clamp(passenger, 70);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        clamp(passenger, 110);
    }

    private void clamp(Entity e, float max) {
        float f = net.minecraft.util.Mth.wrapDegrees(e.getYRot() - getYRot());
        float g = net.minecraft.util.Mth.clamp(f, -max, max);
        e.yRotO += g - f;
        e.setYRot(e.getYRot() + g - f);
        e.setYHeadRot(e.getYRot());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = new Vec3(getPassengers().indexOf(passenger) <= 0 ? 1.6 : -1.6, 0, 0).yRot(-getYRot() * ((float) Math.PI / 180F));
        return position().add(side);
    }

    // ---------------------------------------------------------------- driving

    @Override
    protected void tickRidden(Player driver, Vec3 input) {
        super.tickRidden(driver, input);
        double target = driver.zza > 0 ? MAX_SPEED : driver.zza < 0 ? -REVERSE : 0;
        double rate = driver.zza == 0 ? 0.04 : (Math.signum(target) != Math.signum(speed) && speed != 0 ? 0.09 : 0.025); // braking is quicker than speeding up
        speed += Math.clamp(target - speed, -rate, rate);
        if (Math.abs(speed) < 0.004 && driver.zza == 0) speed = 0;
        if (!onGround()) speed *= 0.98;
        if (horizontalCollision) speed *= 0.5;
        // steer: only while rolling, the other way when reversing
        float grip = (float) Math.min(1, Math.abs(speed) / 0.12);
        float turn = driver.xxa * 4.2f * grip * (speed >= 0 ? 1 : -1);
        setYRot(getYRot() - turn);
        yRotO = getYRot() + turn;
        setXRot(0);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        steer = driver.xxa;
    }

    @Override
    protected Vec3 getRiddenInput(Player driver, Vec3 input) {
        return speed == 0 ? Vec3.ZERO : new Vec3(0, 0, speed > 0 ? 1 : -1);
    }

    @Override
    protected float getRiddenSpeed(Player driver) {
        return (float) Math.abs(speed);
    }

    @Override
    public void tick() {
        super.tick();
        wheelSpinO = wheelSpin;
        steerO = steer;
        double dx = getX() - xo, dz = getZ() - zo, moved = Math.sqrt(dx * dx + dz * dz);
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        double along = dx * look.x + dz * look.z;
        wheelSpin += (float) (along / 0.22); // radians: distance / wheel radius
        if (getPassengers().isEmpty() && isDriveIn() && !level().isClientSide()) setDriveIn(false);
        if (getControllingPassenger() == null) {
            speed *= 0.8;
            steer *= 0.7f;
        }
        if (!level().isClientSide() && moved > 0.08 && tickCount % 12 == 0)
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 0.08f, 0.6f + (float) moved);
    }

    /** No AI: it only goes where you drive it. */
    @Override
    protected void registerGoals() {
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

    /** Punch it (when nobody's in it) to pick it up as car keys. Nothing else hurts it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player p && getPassengers().isEmpty()) {
            ItemStack keys = new ItemStack(ItemRegistry.CAR_KEYS);
            keys.set(net.minecraft.core.component.DataComponents.BASE_COLOR, getColor());
            if (!p.getInventory().add(keys)) spawnAtLocation(level, keys);
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 1.2f);
            discard();
            return true;
        }
        return false;
    }

}
