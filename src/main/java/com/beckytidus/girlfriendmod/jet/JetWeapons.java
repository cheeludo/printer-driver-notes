package com.beckytidus.girlfriendmod.jet;

import com.beckytidus.girlfriendmod.entity.FriendEntity;
import com.beckytidus.girlfriendmod.entity.GirlFriendEntity;
import com.beckytidus.girlfriendmod.entity.JetEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The jet's cannon and heat-seekers, on the server. The cannon is a burst of tracer rounds along the nose; it stops at
 * the first block (sparks, no damage) or hits the first mob. Missiles fly on their own and steer toward the warmest
 * target in front of you. Nothing here breaks blocks, and you, her, her friends, villagers and pets are never targets.
 */
public final class JetWeapons {
    public static final double GUN_RANGE = 140, LOCK_RANGE = 180, LOCK_CONE = 0.88; // cos of about 28 degrees
    /** For the tests. */
    public static int lastGunHits, missilesFired;

    private JetWeapons() {
    }

    public static void handle(JetFirePayload payload, ServerPlayer player) {
        if (!(player.getVehicle() instanceof JetEntity jet) || jet.getControllingPassenger() != player) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        if (payload.weapon() == 2) jet.crash(player);
        else if (payload.weapon() == 0) guns(level, jet, player);
        else missile(level, jet, player);
    }

    /** Can this be shot at? Mobs yes; you, her, her friends, villagers, pets and other players no. */
    public static boolean fair(Entity e, Player pilot) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || e instanceof Player || e instanceof GirlFriendEntity || e instanceof FriendEntity) return false;
        if (e instanceof TamableAnimal t && t.isTame()) return false;
        if (e instanceof JetEntity || e instanceof com.beckytidus.girlfriendmod.entity.CarEntity) return false;
        String id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return !(id.equals("villager") || id.equals("wandering_trader") || id.equals("iron_golem") || id.equals("mannequin") || id.equals("armor_stand"));
    }

    public static Vec3 nose(JetEntity jet) {
        return jet.position().add(new Vec3(0, 1.1, 6.2).xRot(-jet.getXRot() * Mth.DEG_TO_RAD).yRot(-jet.getYRot() * Mth.DEG_TO_RAD));
    }

    static void guns(ServerLevel level, JetEntity jet, ServerPlayer pilot) {
        if (jet.gunHeat > 0) return;
        jet.gunHeat = 2;
        Vec3 from = nose(jet), dir = Vec3.directionFromRotation(jet.getXRot(), jet.getYRot());
        var rnd = level.getRandom();
        dir = dir.add((rnd.nextDouble() - 0.5) * 0.02, (rnd.nextDouble() - 0.5) * 0.02, (rnd.nextDouble() - 0.5) * 0.02).normalize();
        Vec3 to = from.add(dir.scale(GUN_RANGE));
        HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, jet));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, jet, from, to, new AABB(from, to).inflate(1.5),
            e -> fair(e, pilot), 0.6f);
        Vec3 end = hit != null ? hit.getLocation() : to;
        // tracers along the path
        double len = end.distanceTo(from);
        for (double d = 2; d < len; d += 3.5) {
            Vec3 p = from.add(dir.scale(d));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.7f, 1.9f);
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            target.hurtServer(level, level.damageSources().mobProjectile(jet, pilot), 7f);
            level.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.2);
            lastGunHits++;
        } else if (block.getType() != HitResult.Type.MISS) {
            level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0.02); // just a puff: blocks are never harmed
        }
    }

    /** The warmest thing in front of the jet: the closest fair target inside the lock cone. */
    public static LivingEntity lockOn(ServerLevel level, JetEntity jet, Player pilot) {
        Vec3 from = nose(jet), dir = Vec3.directionFromRotation(jet.getXRot(), jet.getYRot());
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, jet.getBoundingBox().inflate(LOCK_RANGE), e -> fair(e, pilot))) {
            Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(from);
            double dist = to.length();
            if (dist > LOCK_RANGE || dist < 3) continue;
            double cos = to.normalize().dot(dir);
            if (cos < LOCK_CONE) continue;
            double score = dist * (2 - cos);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    static void missile(ServerLevel level, JetEntity jet, ServerPlayer pilot) {
        if (jet.missileCooldown > 0) return;
        jet.missileCooldown = 30;
        LivingEntity target = lockOn(level, jet, pilot);
        Vec3 from = jet.position().add(new Vec3(missilesFired % 2 == 0 ? 2.4 : -2.4, 0.6, 1.0).xRot(-jet.getXRot() * Mth.DEG_TO_RAD).yRot(-jet.getYRot() * Mth.DEG_TO_RAD));
        MissileEntity m = new MissileEntity(com.beckytidus.girlfriendmod.registry.EntityRegistry.MISSILE, level);
        m.launch(from, Vec3.directionFromRotation(jet.getXRot(), jet.getYRot()), Math.max(1.6, jet.speed + 1.2), pilot, target);
        level.addFreshEntity(m);
        missilesFired++;
        level.playSound(null, from.x, from.y, from.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f, 0.6f);
        pilot.sendSystemMessage(net.minecraft.network.chat.Component.literal(target != null ? "Fox two! Locked on " + target.getName().getString() : "Fox two! (no lock: flying straight)")
            .withColor(target != null ? 0xFF7070 : 0xB8A8B8), true);
    }
}
