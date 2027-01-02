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
    public int ammo;
    /** Aim in degrees, sent to clients. */
    public float yaw, pitch;
    public int shots;
    /** Smoothed on the client by the renderer. */
    public float shownYaw, shownPitch, kick;
    public int seenShots;
    LivingEntity target;
    /** Turrets that are awake somewhere, for those who want to break them. */
    static final java.util.Map<BlockPos, Long> POSTS = new java.util.HashMap<>();

    public SentryBlockEntity(BlockPos pos, BlockState state) {
        super(DeadHorizon.SENTRY_BE.get(), pos, state);
    }

    public SentryBlock.Kind kind() {
        return getBlockState().getBlock() instanceof SentryBlock b ? b.kind : SentryBlock.Kind.GUN;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SentryBlockEntity be) {
        if (!(level instanceof ServerLevel s)) return;
        SentryBlock.Kind kind = be.kind();
        if (kind.power > 0) { // ammo 1 means "has power", so the client shows it awake
            int power = Power.on(WorldData.get(s)) ? 1 : 0;
            if (power != be.ammo) {
                be.ammo = power;
                level.sendBlockUpdated(pos, state, state, 2);
            }
        }
        else Supply.turret(s, pos, be);
        if (level.getGameTime() % 40 == 0) POSTS.put(pos.immutable(), level.getGameTime());
        if (be.ammo <= 0) return;
        long t = level.getGameTime() + Math.floorMod(pos.asLong(), 7);
        if (kind.ordinal() > SentryBlock.Kind.LASER.ordinal()) {
            Devices.turret(s, pos, be, kind, t);
            return;
        }
        Vec3 from = Vec3.atBottomCenterOf(pos).add(0, 1.15, 0);
        if (t % 10 == 0 || be.target == null || !be.target.isAlive()) {
            if (t % 5 != 0) return;
            be.target = null;
            double best = kind.range * kind.range;
            for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(kind.range), x -> x instanceof Enemy && x.isAlive() && !(x instanceof HordeZombie z && z.asleep()))) {
                double d = e.getBoundingBox().distanceToSqr(from);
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
        if (t % (kind == SentryBlock.Kind.TESLA ? 30 : kind == SentryBlock.Kind.LASER ? 5 : 4) != 0) return;
        Vec3 at = be.target.getBoundingBox().getCenter();
        Vec3 dir = at.subtract(from).normalize();
        be.yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90F;
        be.pitch = (float) (-Math.asin(dir.y) * Mth.RAD_TO_DEG);
        if (kind.power == 0 && (kind == SentryBlock.Kind.GUN || t % 8 == 0)) be.ammo--;
        be.shots++;
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, 2);
        if (kind == SentryBlock.Kind.FLAME) {
            flames(s, from, dir, 9, 4.5F, null);
            if (t % 16 == 0) s.playSound(null, pos, ModSounds.get("fire.loop"), SoundSource.BLOCKS, 0.7F, 1F);
            return;
        }
        if (kind == SentryBlock.Kind.TESLA) {
            chain(s, from, be.target, 5, 24F, null);
            s.playSound(null, pos, ModSounds.get("tesla.zap"), SoundSource.BLOCKS, 0.9F, 1F);
            return;
        }
        if (kind == SentryBlock.Kind.LASER) {
            Net.beam(s, -1, from.add(dir.scale(0.9)), java.util.List.of(at), 0xFF3A48, 0.06F);
            be.target.invulnerableTime = 0;
            be.target.hurt(s.damageSources().generic(), 16F + WorldData.get(s).coreLevel * 4F);
            be.target.invulnerableTime = 0;
            be.target.setSecondsOnFire(2);
            if (t % 10 == 0) s.playSound(null, pos, ModSounds.get("gun.laser"), SoundSource.BLOCKS, 0.5F, 0.8F);
            return;
        }
        Vec3 muzzle = from.add(dir.scale(0.9));
        s.sendParticles(ParticleTypes.SMALL_FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.01);
        Net.beam(s, -1, muzzle, java.util.List.of(at), 0xFFE2A8, 0.026F);
        be.target.invulnerableTime = 0;
        be.target.hurt(s.damageSources().generic(), 8F + WorldData.get(s).coreLevel * 3F);
        be.target.invulnerableTime = 0;
        s.playSound(null, pos, ModSounds.get("gun.smg"), SoundSource.BLOCKS, 0.6F, 1.15F);
    }

    /** A cone of fire; also used by the flamethrower. */
    static void flames(ServerLevel s, Vec3 from, Vec3 dir, double range, float damage, @javax.annotation.Nullable net.minecraft.server.level.ServerPlayer owner) {
        flames(s, from, dir, range, damage, owner, false);
    }

    static void flames(ServerLevel s, Vec3 from, Vec3 dir, double range, float damage, @javax.annotation.Nullable net.minecraft.server.level.ServerPlayer owner, boolean soul) {
        for (int i = 0; i < 5; i++) s.sendParticles(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, from.x + dir.x * 0.9, from.y + dir.y * 0.9, from.z + dir.z * 0.9, 0, dir.x + (s.random.nextDouble() - 0.5) * 0.28, dir.y + (s.random.nextDouble() - 0.5) * 0.2, dir.z + (s.random.nextDouble() - 0.5) * 0.28, soul ? 0.75 : 0.55);
        Vec3 mid = from.add(dir.scale(range / 2));
        for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new AABB(mid, mid).inflate(range / 2 + 1), x -> x.isAlive() && x instanceof Enemy)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(from);
            double d = Math.sqrt(e.getBoundingBox().distanceToSqr(from));
            if (d > range || d > 1.5 && to.normalize().dot(dir) < 0.88 || !sees(s, from, e)) continue;
            e.invulnerableTime = 0;
            e.hurt(owner == null ? s.damageSources().inFire() : s.damageSources().playerAttack(owner), damage);
            e.invulnerableTime = 0;
            e.setSecondsOnFire(4);
            if (soul && owner != null && s.random.nextInt(6) == 0) owner.heal(0.5F);
        }
        Zones.igniteOil(s, from.add(dir.scale(Math.min(5, range))), 1.5);
    }

    /** Lightning that jumps from one body to the next. */
    static void chain(ServerLevel s, Vec3 from, LivingEntity first, int jumps, float damage, @javax.annotation.Nullable net.minecraft.server.level.ServerPlayer owner) {
        java.util.Set<LivingEntity> done = new java.util.HashSet<>();
        LivingEntity e = first;
        Vec3 at = from;
        for (int i = 0; i < jumps && e != null; i++) {
            Vec3 to = e.getBoundingBox().getCenter();
            Net.beam(s, -1, at, java.util.List.of(to), 0x7FE0FF, 0.07F);
            s.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 4, 0.2, 0.3, 0.2, 0.05);
            done.add(e);
            e.invulnerableTime = 0;
            e.hurt(owner == null ? s.damageSources().generic() : s.damageSources().playerAttack(owner), damage * (1F - i * 0.12F));
            e.invulnerableTime = 0;
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 20, 2));
            at = to;
            LivingEntity next = null;
            double best = 36;
            for (LivingEntity x : s.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(6), x -> x instanceof Enemy && x.isAlive() && !done.contains(x))) {
                double d = x.distanceToSqr(to);
                if (d < best) {
                    best = d;
                    next = x;
                }
            }
            e = next;
        }
    }

    static boolean sees(ServerLevel level, Vec3 from, LivingEntity e) {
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
