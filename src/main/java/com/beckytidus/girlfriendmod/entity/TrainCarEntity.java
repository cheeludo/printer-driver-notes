package com.beckytidus.girlfriendmod.entity;

import com.beckytidus.girlfriendmod.city.Railway;
import com.beckytidus.girlfriendmod.ride.Cabin;
import com.beckytidus.girlfriendmod.ride.Rides;
import com.beckytidus.girlfriendmod.ride.Trains;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.Vec3;

/**
 * One carriage of a train (see {@link Trains}): the engine (0), the dining car (1, the one you ride), two coaches.
 * It goes where the timetable says, every tick: nothing pushes it, nothing hurts it. It faces +z in its own space.
 */
public class TrainCarEntity extends Mob implements Rides.Seated {
    private static final EntityDataAccessor<Integer> LINE = SynchedEntityData.defineId(TrainCarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRAIN = SynchedEntityData.defineId(TrainCarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CAR = SynchedEntityData.defineId(TrainCarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STOPPED = SynchedEntityData.defineId(TrainCarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BESIDE = SynchedEntityData.defineId(TrainCarEntity.class, EntityDataSerializers.BOOLEAN);
    /** Server: ticks you've been aboard. Client: how fast it's going (for the wheels and the rocking). */
    public int ride;
    public float speed, wheel, wheelO;
    private boolean claimed;

    public TrainCarEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LINE, 0);
        builder.define(TRAIN, 0);
        builder.define(CAR, 0);
        builder.define(STOPPED, -1);
        builder.define(BESIDE, false);
    }

    public void setup(int line, int train, int car) {
        entityData.set(LINE, line);
        entityData.set(TRAIN, train);
        entityData.set(CAR, car);
        claimed = true;
    }

    public int line() {
        return entityData.get(LINE);
    }

    public int train() {
        return entityData.get(TRAIN);
    }

    public int car() {
        return entityData.get(CAR);
    }

    /** The stop it's standing at (index in its line), or -1 while moving. */
    public int stoppedAt() {
        return entityData.get(STOPPED);
    }

    @Override
    public String rideKind() {
        return "train";
    }

    @Override
    public boolean herBeside() {
        return entityData.get(BESIDE);
    }

    @Override
    public void setHerBeside(boolean b) {
        entityData.set(BESIDE, b);
    }

    /** Puts it where the timetable has it at time t. */
    public void follow(Railway.Path p, long t) {
        double[] w = Trains.where(p, train(), t);
        double s = w[0] - car() * Trains.CAR;
        double[] at = p.at(s);
        float yaw = p.yaw(s);
        Vec3 was = position();
        setPos(at[0], at[1] + 1, at[2]);
        setDeltaMovement(position().subtract(was));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot((float) -Math.toDegrees(Math.atan(p.slope(s))));
        int stop = (int) w[1];
        if (stop != stoppedAt()) {
            if (stop >= 0 && car() == Trains.RIDE_CAR) Trains.stops++;
            entityData.set(STOPPED, stop);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            speed = (float) getDeltaMovement().horizontalDistance();
            wheelO = wheel;
            wheel += speed * 1.6f;
            return;
        }
        if (!(level() instanceof ServerLevel sl)) return;
        if (!claimed) {
            // (came back with a saved game: one already running takes its place)
            if (!Trains.claim(this)) {
                ejectPassengers();
                discard();
                return;
            }
            claimed = true;
        }
        var built = Railway.built(sl.getServer());
        if (built == null || line() >= built.paths().size()) {
            discard();
            return;
        }
        follow(built.paths().get(line()), Trains.now(sl.getServer()));
        if (car() == Trains.RIDE_CAR) Trains.riding(this);
    }

    @Override
    public void travel(Vec3 input) {
        // (the timetable moves it: see follow)
    }

    // ---------------------------------------------------------------- seats

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            String why = Trains.board(sp, line(), train());
            if (why != null) sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(why), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return car() == Trains.RIDE_CAR && getPassengers().size() < 2;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        boolean you = passenger instanceof Player;
        float x = you ? Cabin.TRAIN_YOU_X : herBeside() ? Cabin.TRAIN_BESIDE_X : Cabin.TRAIN_HER_X;
        float z = you || herBeside() ? Cabin.TRAIN_YOU_Z : Cabin.TRAIN_HER_Z;
        return new Vec3(x, Cabin.TRAIN_SEAT_Y, z).yRot(-getYRot() * ((float) Math.PI / 180F));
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
        // she gets off with you
        if (passenger instanceof ServerPlayer sp && !level().isClientSide()) {
            for (Entity e : java.util.List.copyOf(getPassengers()))
                if (e instanceof GirlFriendEntity g && g.isOwnedBy(sp)) {
                    g.stopRiding();
                    Vec3 to = Trains.getOff(this, g);
                    g.teleportTo(to.x + 1, to.y, to.z);
                }
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return Trains.getOff(this, passenger);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false; // (trains are on the timetable: they come back by themselves)
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 320 * 320;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }
}
