package com.deadhorizon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the odd guns do to a body besides making a hole in it. */
public final class Special {
    private static final Map<UUID, long[]> HEAT = new HashMap<>(); // last shot, shots in a row
    private static final String ICE = "dhIce", CRACK = "dhCrack", ACID = "dhAcid";

    private Special() {}

    /** The laser gets stronger for as long as the trigger is held: up to three times after four seconds. */
    static float heat(ServerPlayer p) {
        long now = p.server.getTickCount();
        long[] h = HEAT.computeIfAbsent(p.getUUID(), u -> new long[2]);
        h[1] = now - h[0] > 8 || now < h[0] ? 0 : Math.min(40, h[1] + 1);
        h[0] = now;
        return 1F + h[1] * 0.05F;
    }

    static void pin(ServerLevel level, LivingEntity e) {
        if (e instanceof HordeZombie z && z.kind.heavy()) return;
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, level.random.nextInt(4) == 0 ? 50 : 20, level.random.nextInt(4) == 0 ? 9 : 3, false, false));
    }

    /** Everything that walks is dragged to one spot. */
    static void pull(ServerLevel s, Vec3 at, double r, ServerPlayer p) {
        Net.burst(s, at, 1, 0xB48CFF, 2F);
        s.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 40, 1.5, 1.5, 1.5, 0.05);
        for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), x -> x.isAlive() && x instanceof Enemy)) {
            if (e instanceof HordeZombie z && z.kind.giant()) continue;
            Vec3 v = at.subtract(e.position());
            e.setDeltaMovement(v.scale(e instanceof HordeZombie z && z.kind.heavy() ? 0.10 : 0.21).add(0, 0.22, 0));
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3, false, false));
        }
    }

    static void freeze(ServerLevel s, Vec3 from, Vec3 dir, double range, float damage, ServerPlayer owner) {
        for (int i = 0; i < 6; i++) s.sendParticles(ParticleTypes.SNOWFLAKE, from.x + dir.x * 0.9, from.y + dir.y * 0.9, from.z + dir.z * 0.9, 0, dir.x + (s.random.nextDouble() - 0.5) * 0.3, dir.y + (s.random.nextDouble() - 0.5) * 0.22, dir.z + (s.random.nextDouble() - 0.5) * 0.3, 0.7);
        Vec3 mid = from.add(dir.scale(range / 2));
        for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(range / 2 + 1), x -> x.isAlive() && x instanceof Enemy)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(from);
            double d = Math.sqrt(e.getBoundingBox().distanceToSqr(from));
            if (d > range || d > 1.5 && to.normalize().dot(dir) < 0.88) continue;
            if (s.clip(new ClipContext(from, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() != HitResult.Type.MISS) continue;
            e.invulnerableTime = 0;
            e.hurt(s.damageSources().playerAttack(owner), damage);
            e.invulnerableTime = 0;
            boolean heavy = e instanceof HordeZombie z && z.kind.heavy();
            int cold = e.getPersistentData().getInt("dhCold") + (heavy ? 1 : 3);
            e.getPersistentData().putInt("dhCold", cold);
            e.setTicksFrozen(300);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false));
            if (cold < 24) continue;
            e.getPersistentData().putInt("dhCold", 0);
            e.getPersistentData().putLong(ICE, s.getGameTime() + 100);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, heavy ? 4 : 20, false, false));
            Net.burst(s, e.getBoundingBox().getCenter(), 4, 0xBFEBFF, Math.max(0.8F, e.getBbHeight() * 0.5F));
            s.playSound(null, e.blockPosition(), ModSounds.get("ice.break"), SoundSource.PLAYERS, 0.8F, 1.4F);
        }
    }

    /** A frozen body bursts under the next bullet. */
    static float shatter(ServerLevel s, LivingEntity e, GunType g) {
        long now = s.getGameTime();
        var t = e.getPersistentData();
        if (t.getLong(CRACK) != now) {
            if (t.getLong(ICE) <= now) return 1F;
            t.putLong(ICE, 0);
            t.putLong(CRACK, now);
            s.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 40, 0.4, 0.6, 0.4, 0.2);
            s.playSound(null, e.blockPosition(), ModSounds.get("ice.break"), SoundSource.PLAYERS, 1.4F, 0.9F);
        }
        return e instanceof HordeZombie z && z.kind.boss() ? 1.6F : 3.5F;
    }

    static void corrode(ServerLevel s, LivingEntity e) {
        e.getPersistentData().putLong(ACID, s.getGameTime() + 100);
    }

    static boolean corroded(LivingEntity e) {
        return e.getPersistentData().getLong(ACID) > e.level().getGameTime();
    }

    static void clear() {
        HEAT.clear();
    }
}
