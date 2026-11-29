package com.beckytidus.girlfriendmod.jet;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A heat-seeking missile: it leaves a smoke trail and turns (not instantly) toward its target. It goes off next to the
 * target, or when it touches anything, with a real explosion that hurts mobs but never breaks a block.
 */
public class MissileEntity extends Entity {
    private java.util.UUID target, owner;
    private int life;
    private double speed = 2;

    public MissileEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void launch(Vec3 from, Vec3 dir, double speed, Player owner, LivingEntity target) {
        setPos(from);
        this.speed = speed;
        this.owner = owner.getUUID();
        this.target = target == null ? null : target.getUUID();
        setDeltaMovement(dir.scale(speed));
        face(dir);
    }

    private void face(Vec3 d) {
        setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
        setXRot((float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        if (level() instanceof ServerLevel sl) {
            life++;
            if (life > 140) {
                boom(sl, position());
                return;
            }
            // steer toward the target, a little at a time (it can be dodged by a tight turn)
            if (target != null && sl.getEntity(target) instanceof LivingEntity t && t.isAlive()) {
                Vec3 want = t.position().add(0, t.getBbHeight() / 2, 0).subtract(position());
                if (want.length() < Math.max(1.8, speed)) {
                    boom(sl, position().add(want));
                    return;
                }
                Vec3 nv = v.normalize().lerp(want.normalize(), life < 6 ? 0.05 : 0.16).normalize();
                speed = Math.min(4.2, speed + 0.08);
                v = nv.scale(speed);
            }
            Vec3 next = position().add(v);
            HitResult hit = sl.clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
            if (hit.getType() != HitResult.Type.MISS) {
                boom(sl, hit.getLocation());
                return;
            }
            for (Entity e : sl.getEntities(this, getBoundingBox().expandTowards(v).inflate(0.6), e -> e instanceof LivingEntity && JetWeapons.fair(e, null))) {
                boom(sl, e.position());
                return;
            }
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.002);
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        }
        setDeltaMovement(v);
        face(v);
        setPos(position().add(v));
    }

    /** The blast: it hurts and throws mobs nearby, makes a big bang, and leaves every block (and you and her) alone. */
    private void boom(ServerLevel level, Vec3 at) {
        Entity src = owner == null ? null : level.getEntity(owner);
        int struck = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(4.5), e -> JetWeapons.fair(e, null))) {
            double d = e.position().distanceTo(at);
            float dmg = (float) Math.max(4, 24 * (1 - d / 5));
            e.hurtServer(level, level.damageSources().explosion(this, src), dmg);
            Vec3 push = e.position().subtract(at).normalize().scale(0.9);
            e.push(push.x, 0.4, push.z);
            struck++;
        }
        if (struck > 0 && src != null && src.getVehicle() instanceof com.beckytidus.girlfriendmod.entity.JetEntity jet) com.beckytidus.girlfriendmod.entity.RideTalk.event(jet, "hit");
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 20, 1, 1, 1, 0.05);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 16, 0.8, 0.8, 0.8, 0.1);
        level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.PLAYERS, 2.5f, 0.9f);
        hits++;
        discard();
    }

    /** For the tests: missiles that went off. */
    public static int hits;

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 256 * 256;
    }
}
