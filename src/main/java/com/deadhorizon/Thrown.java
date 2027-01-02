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
    public enum Kind { GRENADE, MOLOTOV, SMOKE, SHELL, BOULDER, FLARE, ACID, DISC, HOLE, BEE, DOOM, SPEAR, AXE, DART, COIN, STINK }

    private Kind kind = Kind.GRENADE;

    /** Everything that cuts and flies on. */
    private boolean disc() {
        return kind == Kind.DISC || kind == Kind.AXE;
    }

    private float power;
    private int bounces;
    private final java.util.Set<Integer> cut = new java.util.HashSet<>();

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
        t.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), kind == Kind.SHELL || kind == Kind.FLARE ? 0F : -8F, speed, 0.4F);
        owner.level().addFreshEntity(t);
    }

    public static void toss(LivingEntity owner, Kind kind, ItemStack look, float speed, float power) {
        Thrown t = new Thrown(DeadHorizon.THROWN.get(), owner, kind, look.copyWithCount(1));
        t.power = power;
        t.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), 0F, speed, 0.2F);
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
        return disc() || kind == Kind.SPEAR || kind == Kind.DART || kind == Kind.HOLE || kind == Kind.BEE || kind == Kind.DOOM ? 0F : kind == Kind.ACID ? 0.035F : kind == Kind.FLARE ? (tickCount > 24 ? 0F : 0.02F) : kind == Kind.BOULDER ? 0.05F : kind == Kind.SHELL ? 0.03F : 0.045F;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel s)) return;
        if (kind == Kind.FLARE) {
            burn(s);
            return;
        }
        if (kind == Kind.BOULDER || kind == Kind.SHELL) s.sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), kind == Kind.BOULDER ? 3 : 1, 0.2, 0.2, 0.2, 0);
        if (kind == Kind.ACID) s.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0);
        if (kind == Kind.BEE) {
            s.sendParticles(ParticleTypes.WAX_ON, getX(), getY(), getZ(), 1, 0.02, 0.02, 0.02, 0);
            if (tickCount % 2 == 0) {
                LivingEntity near = null;
                double best = 24 * 24;
                for (LivingEntity x : s.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(24), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive() && !(x instanceof HordeZombie z && z.asleep()))) {
                    double d = x.distanceToSqr(this) * (0.7 + (x.getId() * 31 + getId() * 17) % 10 * 0.08); // each bee has its own taste
                    if (d < best && hasClear(x)) {
                        best = d;
                        near = x;
                    }
                }
                if (near != null) setDeltaMovement(getDeltaMovement().scale(0.55).add(near.getBoundingBox().getCenter().subtract(position()).normalize().scale(0.75)));
                hasImpulse = true;
            }
            if (tickCount > 70) discard();
        }
        if (kind == Kind.DOOM) {
            s.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.02);
            s.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.01);
            if (tickCount > 60) burst(s, position());
        }
        if (kind == Kind.HOLE) {
            s.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0.05);
            if (tickCount > 50) burst(s, position());
        }
        if (disc()) {
            s.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 1, 0.02, 0.02, 0.02, 0);
            if (tickCount > (kind == Kind.AXE ? 40 : 70)) discard();
        }
        if (kind == Kind.MOLOTOV) s.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 1, 0.02, 0.02, 0.02, 0);
        if (kind == Kind.SPEAR) {
            s.sendParticles(ParticleTypes.DRAGON_BREATH, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0);
            if (tickCount > 24) back(s);
        }
        if (kind == Kind.GRENADE && tickCount >= 45) burst(s, position());
        if (tickCount > 300) discard();
    }

    /** Climbs, then hangs in the sky for forty seconds, lights up the horde and calls a plane. */
    private void burn(ServerLevel s) {
        for (net.minecraft.server.level.ServerPlayer p : s.players()) s.sendParticles(p, ParticleTypes.FLAME, true, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.02);
        if (tickCount % 4 == 0) for (net.minecraft.server.level.ServerPlayer p : s.players()) s.sendParticles(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, getX(), getY() + 0.3, getZ(), 1, 0.1, 0.1, 0.1, 0.01);
        int open = s.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
        if (tickCount < 25) return;
        if (tickCount == 25) {
            s.playSound(null, getX(), getY(), getZ(), ModSounds.get("explosion"), SoundSource.PLAYERS, 3F, 1.7F);
            if (getY() > open + 12 && getOwner() instanceof net.minecraft.server.level.ServerPlayer p) Airdrop.signal(s, p, getX(), getZ());
        }
        setDeltaMovement(getDeltaMovement().x * 0.8, -0.03, getDeltaMovement().z * 0.8);
        if (tickCount % 40 == 0) {
            for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(56, 90, 56), LivingEntity::isAlive)) {
                if (e instanceof HordeZombie) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, false, false));
                else if (e instanceof net.minecraft.world.entity.player.Player) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 280, 0, false, false, false));
            }
        }
        if (tickCount > 800) discard();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        if (e instanceof Bicycle || kind == Kind.GRENADE) return false;
        if (disc() || kind == Kind.SPEAR || kind == Kind.DART || kind == Kind.ACID || kind == Kind.HOLE || kind == Kind.BEE || kind == Kind.DOOM) return super.canHitEntity(e) && e instanceof LivingEntity && !(e instanceof net.minecraft.world.entity.player.Player) && !(e instanceof Survivor) && !(e instanceof StoryNpc n && !n.foe()) && !cut.contains(e.getId());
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
        if (disc()) {
            if (level() instanceof ServerLevel s) ricochet(s, hit);
            return;
        }
        if (kind == Kind.SPEAR && level() instanceof ServerLevel s) {
            if (hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity e) pierce(s, e);
            else back(s);
            return;
        }
        if ((kind == Kind.DART || kind == Kind.COIN || kind == Kind.STINK) && level() instanceof ServerLevel s) {
            Loot9.land(s, kind, hit.getLocation(), hit instanceof EntityHitResult h ? h.getEntity() : null, getOwner() instanceof LivingEntity o ? o : null);
            discard();
            return;
        }
        if (kind == Kind.BEE && hit instanceof EntityHitResult h && level() instanceof ServerLevel s && h.getEntity() instanceof LivingEntity e) {
            e.invulnerableTime = 0;
            e.hurt(getOwner() instanceof net.minecraft.server.level.ServerPlayer p ? s.damageSources().playerAttack(p) : s.damageSources().generic(), power);
            e.invulnerableTime = 0;
            if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p) Net.sendHit(p, false, !e.isAlive());
            s.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 6, 0.1, 0.1, 0.1, 0.2);
        }
        if (level() instanceof ServerLevel s) burst(s, hit.getLocation());
    }

    /** A saw blade jumps from body to body and off walls until it has no more bite. */
    private void ricochet(ServerLevel s, HitResult hit) {
        Vec3 at = hit.getLocation();
        double speed = Math.max(1.2, getDeltaMovement().length());
        if (hit instanceof EntityHitResult h && h.getEntity() instanceof LivingEntity e) {
            cut.add(e.getId());
            e.invulnerableTime = 0;
            e.hurt(getOwner() instanceof net.minecraft.server.level.ServerPlayer p ? s.damageSources().playerAttack(p) : s.damageSources().generic(), power * (float) Math.pow(0.88, bounces));
            e.invulnerableTime = 0;
            s.sendParticles(DeadHorizon.BLOOD.get(), at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.2);
            if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p) Net.sendHit(p, false, !e.isAlive());
            LivingEntity next = null;
            double best = 11 * 11;
            for (LivingEntity x : s.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(11), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive() && !cut.contains(x.getId()) && hasClear(x))) {
                double d = x.distanceToSqr(at);
                if (d < best) {
                    best = d;
                    next = x;
                }
            }
            if (next != null) setDeltaMovement(next.getBoundingBox().getCenter().subtract(at).normalize().scale(speed));
        } else if (hit instanceof BlockHitResult b) {
            Vec3 n = Vec3.atLowerCornerOf(b.getDirection().getNormal()), v = getDeltaMovement();
            setPos(at.add(n.scale(0.15)));
            setDeltaMovement(v.subtract(n.scale(2 * v.dot(n))));
            cut.clear();
            s.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.2);
            s.playSound(null, at.x, at.y, at.z, SoundEvents.METAL_HIT, SoundSource.PLAYERS, 0.8F, 1.6F);
        }
        hasImpulse = true;
        if (++bounces > (kind == Kind.AXE ? 3 : 8)) discard();
    }

    private void pierce(ServerLevel s, LivingEntity e) {
        if (!cut.add(e.getId())) return;
        e.invulnerableTime = 0;
        e.hurt(getOwner() instanceof net.minecraft.server.level.ServerPlayer p ? s.damageSources().thrown(this, p) : s.damageSources().generic(), power);
        e.invulnerableTime = 0;
        s.sendParticles(DeadHorizon.BLOOD.get(), e.getX(), e.getY() + 1, e.getZ(), 10, 0.1, 0.1, 0.1, 0.2);
        if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p) Net.sendHit(p, false, !e.isAlive());
    }

    /** The spear flies home and hits once more on the way. */
    private void back(ServerLevel s) {
        if (isRemoved()) return;
        if (getOwner() instanceof net.minecraft.server.level.ServerPlayer p && p.level() == s && distanceTo(p) < 80) {
            Vec3 from = position(), to = p.getEyePosition().add(0, -0.4, 0);
            Net.beam(s, -1, from, java.util.List.of(to), 0xE060FF, 0.1F);
            cut.clear();
            int n = 0;
            for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(from, to).inflate(1), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                if (n < 8 && e.getBoundingBox().inflate(0.6).clip(from, to).isPresent()) {
                    pierce(s, e);
                    n++;
                }
            }
            s.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1F, 1F);
        }
        discard();
    }

    private boolean hasClear(LivingEntity x) {
        return level().clip(new net.minecraft.world.level.ClipContext(position(), x.getBoundingBox().getCenter(), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void burst(ServerLevel s, Vec3 at) {
        LivingEntity owner = getOwner() instanceof LivingEntity e ? e : null;
        switch (kind) {
            case GRENADE -> Blast.at(s, at, 5, 70, owner, false);
            case SHELL -> Blast.at(s, at, 4.5, GunType.GL6.damage, owner, false);
            case FLARE -> {
                if (tickCount < 25) Zones.fire(s, at, 1.8, 120, owner);
            }
            case ACID -> {
                Zones.acid(s, at, 2.8, 160, owner, power);
                s.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 1.4F, 0.7F);
            }
            case DISC, BEE, AXE, SPEAR, DART, COIN, STINK -> {
            }
            case DOOM -> {
                Blast.at(s, at, 9, power, owner, false);
                Zones.fire(s, at, 5, 140, owner);
                Net.burst(s, at, 1, 0xFF2038, 6F);
            }
            case HOLE -> Undercity.hole(s, at, power, owner);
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
