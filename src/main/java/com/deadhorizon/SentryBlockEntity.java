package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
    /** Aim in degrees, sent to clients. */
    public float yaw, pitch;
    public int shots;
    /** Smoothed on the client by the renderer. */
    public float shownYaw, shownPitch, kick;
    public int seenShots;
    private LivingEntity target;

    public SentryBlockEntity(BlockPos pos, BlockState state) {
        super(DeadHorizon.SENTRY_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SentryBlockEntity be) {
        if (be.ammo <= 0 || !(level instanceof ServerLevel s)) return;
        long t = level.getGameTime() + Math.floorMod(pos.asLong(), 7);
        Vec3 from = Vec3.atBottomCenterOf(pos).add(0, 1.15, 0);
        if (t % 10 == 0 || be.target == null || !be.target.isAlive()) {
            if (t % 5 != 0) return;
            be.target = null;
            double best = RANGE * RANGE;
            for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(RANGE), x -> x instanceof Enemy && x.isAlive() && !(x instanceof HordeZombie z && z.asleep()))) {
                double d = e.distanceToSqr(from);
                if (d < best && sees(s, from, e)) {
                    best = d;
                    be.target = e;
                }
            }
        }
        if (be.target == null) {
            if (t % 60 == 0) {
                be.yaw = Mth.wrapDegrees(be.yaw + 50 - level.random.nextInt(100));
                be.pitch = 0;
                level.sendBlockUpdated(pos, state, state, 2);
            }
            return;
        }
        if (t % 4 != 0) return;
        Vec3 at = be.target.getBoundingBox().getCenter();
        Vec3 dir = at.subtract(from).normalize();
        be.yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90F;
        be.pitch = (float) (-Math.asin(dir.y) * Mth.RAD_TO_DEG);
        be.ammo--;
        be.shots++;
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, 2);
        Vec3 muzzle = from.add(dir.scale(0.9));
        s.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.01);
        for (int i = 2; i < 8; i++) s.sendParticles(ParticleTypes.CRIT, from.x + dir.x * i, from.y + dir.y * i, from.z + dir.z * i, 1, 0, 0, 0, 0);
        be.target.invulnerableTime = 0;
        be.target.hurt(s.damageSources().generic(), 9F);
        be.target.invulnerableTime = 0;
        s.playSound(null, pos, ModSounds.get("gun.smg"), SoundSource.BLOCKS, 0.6F, 1.15F);
    }

    private static boolean sees(ServerLevel level, Vec3 from, LivingEntity e) {
        Vec3 to = e.getBoundingBox().getCenter();
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Ammo", ammo);
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Pitch", pitch);
        tag.putInt("Shots", shots);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ammo = tag.getInt("Ammo");
        yaw = tag.getFloat("Yaw");
        pitch = tag.getFloat("Pitch");
        shots = tag.getInt("Shots");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
