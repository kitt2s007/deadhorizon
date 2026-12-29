package com.deadhorizon;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Grenades, bottles, launcher shells and the rocks thrown by giants. */
public class Thrown extends ThrowableItemProjectile {
    public enum Kind { GRENADE, MOLOTOV, SMOKE, SHELL, BOULDER }

    private Kind kind = Kind.GRENADE;

    public Thrown(EntityType<? extends Thrown> type, Level level) {
        super(type, level);
    }

    private Thrown(EntityType<? extends Thrown> type, LivingEntity owner, Kind kind, ItemStack look) {
        super(type, owner, owner.level());
        this.kind = kind;
        setItem(look);
    }

    public static void toss(LivingEntity owner, Kind kind, ItemStack look, float speed) {
        Thrown t = new Thrown(DeadHorizon.THROWN.get(), owner, kind, look.copyWithCount(1));
        t.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), kind == Kind.SHELL ? 0F : -8F, speed, 0.4F);
        owner.level().addFreshEntity(t);
    }

    static void boulder(ServerLevel level, HordeZombie by, LivingEntity at, boolean big, int index) {
        Thrown t = new Thrown(DeadHorizon.BOULDER.get(), by, Kind.BOULDER, new ItemStack(big ? Items.MAGMA_BLOCK : Items.COBBLESTONE));
        Vec3 from = by.position().add(Vec3.directionFromRotation(0, by.yBodyRot).scale(by.getBbWidth() * 0.7)).add(0, by.getBbHeight() * 0.85, 0);
        Vec3 aim = at.position().add(index == 0 ? 0 : level.random.nextGaussian() * 5, 0, index == 0 ? 0 : level.random.nextGaussian() * 5);
        Vec3 v = aim.subtract(from);
        double flat = v.horizontalDistance(), time = Math.max(14, flat / 1.15), g = 0.05;
        t.setPos(from);
        t.setDeltaMovement(v.x / time, v.y / time + g * time / 2, v.z / time);
        level.addFreshEntity(t);
        level.playSound(null, from.x, from.y, from.z, ModSounds.get("gun.launcher"), SoundSource.HOSTILE, 3F, 0.6F);
    }

    @Override
    protected Item getDefaultItem() {
        return DeadHorizon.GRENADE.get();
    }

    @Override
    protected float getGravity() {
        return kind == Kind.BOULDER ? 0.05F : kind == Kind.SHELL ? 0.03F : 0.045F;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel s)) return;
        if (kind == Kind.BOULDER || kind == Kind.SHELL) s.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), kind == Kind.BOULDER ? 3 : 1, 0.2, 0.2, 0.2, 0);
        if (kind == Kind.MOLOTOV) s.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 1, 0.02, 0.02, 0.02, 0);
        if (kind == Kind.GRENADE && tickCount >= 45) burst(s, position());
        if (tickCount > 300) discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e instanceof Bicycle || kind == Kind.GRENADE) return false;
        return super.canHitEntity(e) && (kind != Kind.BOULDER || !(e instanceof HordeZombie));
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (kind == Kind.GRENADE && hit instanceof BlockHitResult b) { // bounces until the fuse runs out
            Vec3 v = getDeltaMovement();
            Vec3 n = Vec3.atLowerCornerOf(b.getDirection().getNormal());
            Vec3 r = v.subtract(n.scale(2 * v.dot(n))).scale(0.42);
            setPos(b.getLocation().add(n.scale(0.12)));
            setDeltaMovement(r.lengthSqr() < 0.01 ? Vec3.ZERO : r);
            if (r.lengthSqr() > 0.02) playSound(SoundEvents.METAL_HIT, 0.6F, 1.5F);
            return;
        }
        if (level() instanceof ServerLevel s) burst(s, hit.getLocation());
    }

    private void burst(ServerLevel s, Vec3 at) {
        LivingEntity owner = getOwner() instanceof LivingEntity e ? e : null;
        switch (kind) {
            case GRENADE -> Blast.at(s, at, 5, 70, owner, false);
            case SHELL -> Blast.at(s, at, 4.5, GunType.GL6.damage, owner, false);
            case SMOKE -> {
                Zones.smoke(s, at);
                s.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.5F, 0.7F);
            }
            case MOLOTOV -> {
                Zones.fire(s, at, 3.2, 200, owner);
                s.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5F, 0.9F);
            }
            case BOULDER -> {
                boolean big = getItem().is(Items.MAGMA_BLOCK);
                Blast.at(s, at, big ? 5 : 3.8, big ? 17 : 13, owner, true);
                Siege.blastWalls(s, net.minecraft.core.BlockPos.containing(at), 3, big ? 160 : 90);
            }
        }
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        // the burst does the damage
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("DhKind", kind.ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        kind = Kind.values()[Math.floorMod(tag.getInt("DhKind"), Kind.values().length)];
    }
}
