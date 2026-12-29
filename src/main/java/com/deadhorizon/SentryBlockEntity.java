package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class SentryBlockEntity extends BlockEntity {
    public static final int CAPACITY = 300;
    private static final double RANGE = 24;
    public int ammo;
    private LivingEntity target;

    public SentryBlockEntity(BlockPos pos, BlockState state) {
        super(DeadHorizon.SENTRY_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SentryBlockEntity be) {
        if (be.ammo <= 0 || !(level instanceof ServerLevel s)) return;
        long t = level.getGameTime() + pos.asLong() % 7;
        Vec3 from = Vec3.atBottomCenterOf(pos).add(0, 1.15, 0);
        if (t % 10 == 0 || be.target == null || !be.target.isAlive()) {
            if (t % 5 != 0) return;
            be.target = null;
            double best = RANGE * RANGE;
            for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RANGE), x -> x instanceof Enemy && x.isAlive())) {
                double d = e.distanceToSqr(from);
                if (d < best && sees(s, from, e)) {
                    best = d;
                    be.target = e;
                }
            }
        }
        if (be.target == null || t % 4 != 0) return;
        be.ammo--;
        be.setChanged();
        Vec3 at = be.target.getBoundingBox().getCenter();
        Vec3 step = at.subtract(from).normalize();
        for (int i = 1; i < 6; i++) s.sendParticles(ParticleTypes.CRIT, from.x + step.x * i, from.y + step.y * i, from.z + step.z * i, 1, 0, 0, 0, 0);
        be.target.invulnerableTime = 0;
        be.target.hurt(s.damageSources().generic(), 6F);
        be.target.invulnerableTime = 0;
        s.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.5F, 1.7F);
    }

    private static boolean sees(ServerLevel level, Vec3 from, LivingEntity e) {
        Vec3 to = e.getBoundingBox().getCenter();
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Ammo", ammo);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ammo = tag.getInt("Ammo");
    }
}
