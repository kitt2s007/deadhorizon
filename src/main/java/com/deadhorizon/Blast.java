package com.deadhorizon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Explosions that hurt creatures but leave the base standing. */
public final class Blast {
    private Blast() {}

    public static void at(ServerLevel level, Vec3 pos, double radius, float damage, @Nullable LivingEntity owner, boolean hostile) {
        level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.3, pos.z, 3 + (int) radius, radius * 0.25, radius * 0.2, radius * 0.25, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.3, pos.z, 14, radius * 0.3, 0.4, radius * 0.3, 0.03);
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.get("explosion"), SoundSource.BLOCKS, 3F, 0.9F + level.random.nextFloat() * 0.2F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius), LivingEntity::isAlive)) {
            boolean person = e instanceof Player;
            if (hostile && !person || e instanceof Bicycle) continue;
            Vec3 at = e.getBoundingBox().getCenter();
            // the nearest point of a giant counts, not its middle
            double d = Math.sqrt(e.getBoundingBox().distanceToSqr(pos));
            if (d > radius) continue;
            e.invulnerableTime = 0;
            float share = person && !hostile ? 0.15F : 1F;
            e.hurt(level.damageSources().explosion(null, owner), damage * share * (float) (1 - 0.65 * d / radius));
            e.invulnerableTime = 0;
            Vec3 v = at.subtract(pos).normalize().scale(0.5);
            if (!(e instanceof HordeZombie z && z.kind.heavy())) e.push(v.x, 0.25, v.z);
        }
        Zones.igniteOil(level, pos, radius);
        if (!hostile) {
            WaveManager.addNoise(level, net.minecraft.core.BlockPos.containing(pos), 60);
            HordeZombie.wakeAround(level, pos, 40);
        }
    }
}
