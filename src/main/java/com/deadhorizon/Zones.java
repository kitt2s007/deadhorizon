package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Burning ground and smoke. Never real fire blocks, so nothing in the base burns down. */
public final class Zones {
    private static final int LIMIT = 60;
    private static final List<Zone> ACTIVE = new ArrayList<>();

    private static final class Zone {
        final ServerLevel level;
        final Vec3 pos;
        final double radius;
        final boolean fire;
        final UUID owner;
        float acid;
        int left;

        Zone(ServerLevel level, Vec3 pos, double radius, boolean fire, int left, UUID owner) {
            this.level = level;
            this.pos = pos;
            this.radius = radius;
            this.fire = fire;
            this.left = left;
            this.owner = owner;
        }
    }

    private Zones() {}

    public static void clear() {
        ACTIVE.clear();
    }

    public static void fire(ServerLevel level, Vec3 pos, double radius, int ticks, @Nullable LivingEntity owner) {
        if (ACTIVE.size() >= LIMIT) return;
        ACTIVE.add(new Zone(level, pos, radius, true, ticks, owner == null ? null : owner.getUUID()));
    }

    /** A puddle that eats through armour: whoever stands in it takes more from every bullet. */
    public static void acid(ServerLevel level, Vec3 pos, double radius, int ticks, @Nullable LivingEntity owner, float damage) {
        if (ACTIVE.size() >= LIMIT) return;
        Zone z = new Zone(level, pos, radius, true, ticks, owner == null ? null : owner.getUUID());
        z.acid = damage;
        ACTIVE.add(z);
    }

    public static void smoke(ServerLevel level, Vec3 pos) {
        ACTIVE.add(new Zone(level, pos, 4.5, false, 240, null));
    }

    public static boolean smoked(LivingEntity e) {
        for (Zone z : ACTIVE) if (!z.fire && z.level == e.level() && z.pos.distanceToSqr(e.position()) < z.radius * z.radius) return true;
        return false;
    }

    public static void igniteOil(ServerLevel level, Vec3 pos, double radius) {
        int r = (int) Math.ceil(radius);
        BlockPos c = BlockPos.containing(pos);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
            if (!level.getBlockState(p).is(DeadHorizon.OIL.get()) || Vec3.atCenterOf(p).distanceTo(pos) > radius + 0.8) continue;
            BlockPos q = p.immutable();
            level.scheduleTick(q, DeadHorizon.OIL.get(), 2 + level.random.nextInt(5));
        }
    }

    static void tick(ServerLevel level) {
        if (ACTIVE.isEmpty()) return;
        long now = level.getGameTime();
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            Zone z = ACTIVE.get(i);
            if (z.level != level) continue;
            if (--z.left <= 0) {
                ACTIVE.remove(i);
                continue;
            }
            if (now % 4 == i % 4) {
                if (z.acid > 0) level.sendParticles(ParticleTypes.ITEM_SLIME, z.pos.x, z.pos.y + 0.1, z.pos.z, 9, z.radius * 0.5, 0.05, z.radius * 0.5, 0.02);
                else if (z.fire) level.sendParticles(ParticleTypes.FLAME, z.pos.x, z.pos.y + 0.2, z.pos.z, (int) (2 + z.radius * 2), z.radius * 0.45, 0.12, z.radius * 0.45, 0.02);
                else level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, z.pos.x, z.pos.y + 0.8, z.pos.z, 6, z.radius * 0.45, 0.8, z.radius * 0.45, 0.004);
            }
            if (now % 10 != i % 10) continue;
            AABB box = new AABB(z.pos, z.pos).inflate(z.radius, 1.6, z.radius);
            if (!z.fire) {
                for (HordeZombie h : level.getEntitiesOfClass(HordeZombie.class, box.inflate(24))) if (h.getTarget() != null && smoked(h.getTarget())) h.setTarget(null);
                continue;
            }
            if (z.acid > 0) {
                Player by = z.owner == null ? null : level.getPlayerByUUID(z.owner);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && x instanceof net.minecraft.world.entity.monster.Enemy)) {
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false));
                    Special.corrode(level, e);
                    e.invulnerableTime = 0;
                    e.hurt(by instanceof ServerPlayer p ? level.damageSources().playerAttack(p) : level.damageSources().magic(), z.acid * 0.5F);
                    e.invulnerableTime = 0;
                }
                continue;
            }
            if (now % 40 == i % 40) level.playSound(null, z.pos.x, z.pos.y, z.pos.z, ModSounds.get("fire.loop"), SoundSource.BLOCKS, 0.5F, 1F);
            Player owner = z.owner == null ? null : level.getPlayerByUUID(z.owner);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                if (e instanceof Bicycle) continue;
                boolean person = e instanceof Player;
                e.invulnerableTime = 0;
                e.hurt(owner instanceof ServerPlayer p && !person ? level.damageSources().playerAttack(p) : level.damageSources().inFire(), person ? 1.5F : 7F);
                if (!person) e.setSecondsOnFire(3);
            }
            igniteOil(level, z.pos, z.radius);
        }
    }
}
