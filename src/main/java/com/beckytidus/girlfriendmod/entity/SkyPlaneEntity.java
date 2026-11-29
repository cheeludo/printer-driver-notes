package com.beckytidus.girlfriendmod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A plane going about its business in the sky (see {@link com.beckytidus.girlfriendmod.city.AirTraffic}): an airliner, a
 * little prop plane, or one towing a heart banner. It flies a list of waypoints at the speeds given (the server moves
 * it; you just watch), banks into turns, and goes away at the end. Nothing can ride it or hit it, and it's never saved.
 */
public class SkyPlaneEntity extends Entity {
    public static final int AIRLINER = 0, PROP = 1, BANNER = 2;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SkyPlaneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIVERY = SynchedEntityData.defineId(SkyPlaneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GEAR = SynchedEntityData.defineId(SkyPlaneEntity.class, EntityDataSerializers.BOOLEAN);

    /** Server: where it's going, and how fast it should be going at each point. */
    private final List<Vec3> points = new ArrayList<>();
    private final List<Double> speeds = new ArrayList<>();
    private int next;
    private double speed;
    /** Client: the propeller, and a smoothed bank angle for the renderer. */
    public float prop, propO, bank, bankO;
    /** For tests: how far it's flown, and the lowest it's been. */
    public double flown, lowest = Double.MAX_VALUE;
    private double retractAt = Double.NaN;

    /** Tucks the wheels up once it climbs past this height. */
    public void retractAbove(double y) {
        retractAt = y;
    }

    public SkyPlaneEntity(EntityType<? extends SkyPlaneEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, AIRLINER);
        builder.define(LIVERY, 0);
        builder.define(GEAR, false);
    }

    public int kind() {
        return entityData.get(KIND);
    }

    public int livery() {
        return entityData.get(LIVERY);
    }

    public boolean gearDown() {
        return entityData.get(GEAR);
    }

    public void setKind(int k, int livery) {
        entityData.set(KIND, k);
        entityData.set(LIVERY, livery);
    }

    public void setGear(boolean down) {
        entityData.set(GEAR, down);
    }

    /** The route: start here, then fly through each point reaching its speed (blocks a tick) there. */
    public void route(List<Vec3> pts, List<Double> spd) {
        points.clear();
        speeds.clear();
        points.addAll(pts);
        speeds.addAll(spd);
        next = 1;
        speed = spd.get(0);
        Vec3 a = pts.get(0);
        setPos(a.x, a.y, a.z);
        if (pts.size() > 1) face(pts.get(1).subtract(a));
    }

    public boolean flying() {
        return next < points.size();
    }

    private void face(Vec3 d) {
        if (d.lengthSqr() < 1e-6) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        setYRot(yaw);
        setXRot(pitch);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            propO = prop;
            prop += kind() == AIRLINER ? 0 : 1.2f;
            bankO = bank;
            float turn = net.minecraft.util.Mth.wrapDegrees(getYRot() - yRotO);
            bank += (Math.clamp(turn * 6f, -30f, 30f) - bank) * 0.1f;
            return;
        }
        fly();
    }

    /** When it last moved (game time), and how many ticks it's flown. */
    public long lastFlown = Long.MIN_VALUE;
    public int age;

    /**
     * One tick along the route. Called by {@link #tick()}, and by {@link com.beckytidus.girlfriendmod.city.AirTraffic}
     * while it's out over chunks that don't tick entities (far off, where most of a flight is).
     */
    /** For tests: n ticks of flying at once. */
    public void flySteps(int n) {
        for (int i = 0; i < n && !isRemoved(); i++) {
            lastFlown = Long.MIN_VALUE;
            fly();
        }
    }

    public void fly() {
        if (level().isClientSide() || isRemoved()) return;
        long now = level().getGameTime();
        if (lastFlown == now) return;
        lastFlown = now;
        age++;
        if (points.isEmpty() || next >= points.size()) {
            discard();
            return;
        }
        Vec3 target = points.get(next);
        double want = speeds.get(next);
        speed += Math.clamp(want - speed, -0.01, 0.01);
        Vec3 pos = position();
        Vec3 to = target.subtract(pos);
        double dist = to.length();
        double step = Math.max(0.05, speed);
        Vec3 nextPos;
        if (dist <= step) {
            nextPos = target;
            next++;
        } else nextPos = pos.add(to.scale(step / dist));
        Vec3 moved = nextPos.subtract(pos);
        // turn smoothly toward the way it's going
        if (moved.lengthSqr() > 1e-6) {
            float yaw = (float) Math.toDegrees(Math.atan2(-moved.x, moved.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(moved.y, Math.hypot(moved.x, moved.z)));
            setYRot(getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - getYRot()) * 0.2f);
            setXRot(getXRot() + (pitch - getXRot()) * 0.2f);
        }
        setPos(nextPos.x, nextPos.y, nextPos.z);
        setDeltaMovement(moved);
        flown += moved.length();
        lowest = Math.min(lowest, nextPos.y);
        if (!Double.isNaN(retractAt) && nextPos.y > retractAt && gearDown()) setGear(false);
        if (age > 20 * 60 * 4) discard(); // (never more than four minutes)
    }

    /** Seen from far off: planes are big, and you look up at them. */
    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 600 * 600;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
