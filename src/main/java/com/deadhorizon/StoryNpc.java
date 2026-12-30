package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** Everyone with a name in the story, the raiders and the two statues. The story creates them, so they are never saved. */
public class StoryNpc extends PathfinderMob {
    public static final int STAY = 0, FOLLOW = 1, COWER = 2, FOE = 3, STATUE = 4;
    private static final EntityDataAccessor<String> WHO = SynchedEntityData.defineId(StoryNpc.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(StoryNpc.class, EntityDataSerializers.INT);

    /** Zombies may hurt this one right now. */
    public boolean mortal;
    /** Where a stand-in for a missing player has to hold a switch. */
    @Nullable
    public BlockPos post;
    private int aim, shots, wait = 30, late;
    @Nullable
    private LivingEntity mark;

    public StoryNpc(EntityType<? extends StoryNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setMaxUpStep(1F);
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10F) {
            @Override
            public boolean canUse() {
                return mode() != STATUE && mode() != FOE && super.canUse();
            }
        });
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(WHO, "raider0");
        entityData.define(MODE, STAY);
    }

    public String who() {
        return entityData.get(WHO);
    }

    public int mode() {
        return entityData.get(MODE);
    }

    public boolean foe() {
        return mode() == FOE;
    }

    /** Whom zombies go after. */
    public boolean prey() {
        return mortal || foe();
    }

    public boolean child() {
        return who().equals("mai");
    }

    public void setup(String who, int mode) {
        entityData.set(WHO, who);
        setMode(mode);
        boolean named = !who.startsWith("raider") && mode != STATUE;
        setCustomName(named ? Component.literal(Story.name(who)) : null);
        setCustomNameVisible(named);
        GunType g = switch (who) {
            case "son" -> GunType.PUMP;
            case "quan", "kiet", "db" -> GunType.A5;
            case "tuan" -> GunType.P9;
            case "hac" -> GunType.N7;
            case "raider0" -> GunType.V9;
            case "raider1" -> GunType.PUMP;
            case "raider2" -> GunType.A5;
            default -> null;
        };
        if (g != null && mode != COWER) {
            ItemStack gun = new ItemStack(DeadHorizon.GUNS.get(g).get());
            GunItem.setAmmo(gun, g.magazine);
            setItemSlot(EquipmentSlot.MAINHAND, gun);
            setDropChance(EquipmentSlot.MAINHAND, 0F);
        }
        refreshDimensions();
    }

    public void setMode(int mode) {
        entityData.set(MODE, mode);
        boolean statue = mode == STATUE;
        setNoGravity(statue);
        noPhysics = statue;
        if (mode != FOLLOW) getNavigation().stop();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (WHO.equals(k) || MODE.equals(k)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return mode() == STATUE ? EntityDimensions.scalable(1.4F, 4.2F) : child() ? EntityDimensions.scalable(0.5F, 1.3F) : super.getDimensions(pose);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions d) {
        return d.height * 0.88F;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return mode() != STATUE && !Story.locked;
    }

    @Override
    public boolean canBeLeashed(Player p) {
        return false;
    }

    // ---------------------------------------------------------------- acting

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (mode() == FOE || mode() == STATUE) return InteractionResult.PASS;
        if (hand == InteractionHand.MAIN_HAND && p instanceof ServerPlayer sp) Story.talkedTo(sp, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Nullable
    private ServerPlayer nearest(double range) {
        ServerPlayer best = null;
        double near = range * range;
        for (ServerPlayer p : ((ServerLevel) level()).players()) {
            if (!p.isAlive() || p.isSpectator() || Downed.is(p)) continue;
            double d = distanceToSqr(p);
            if (d < near) {
                near = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (mode() == STATUE || Story.locked) {
            getNavigation().stop();
            return;
        }
        if (mode() == FOE) {
            fight(level);
            return;
        }
        if (mode() != FOLLOW) return;
        if (post != null) {
            boolean there = distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) < 2.5;
            late = there ? 0 : late + 1;
            if (!there && tickCount % 10 == 0) getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.3);
            if (late > 160) moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5); // no way there on foot
        } else if (tickCount % 10 == 0) {
            ServerPlayer p = nearest(400);
            if (p != null) {
                double d = distanceToSqr(p);
                if (d > 26 * 26 && p.onGround() || d > 60 * 60) {
                    BlockPos q = Story.beside(p, 2.5, 6);
                    moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                } else if (d < 5 && d > 0.01) { // gives way
                    Vec3 off = position().subtract(p.position()).normalize().scale(3.5);
                    getNavigation().moveTo(getX() + off.x, getY(), getZ() + off.z, 1.1);
                } else if (d > 20) getNavigation().moveTo(p, d > 80 ? 1.4 : 1.05);
                else getNavigation().stop();
            }
        }
        if (who().equals("hanh") && tickCount % 80 == 0) for (ServerPlayer p : level.players())
            if (distanceToSqr(p) < 100 && p.isAlive() && !p.isSpectator() && p.getHealth() < p.getMaxHealth()) {
                p.heal(2F);
                level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.7, p.getZ(), 1, 0.3, 0.2, 0.3, 0);
            }
        if (tickCount % 12 == 0 && !getMainHandItem().isEmpty()) support(level);
    }

    /** Friends help, but leave most of the work to the players. */
    private void support(ServerLevel level) {
        LivingEntity best = null;
        double near = 22 * 22;
        for (LivingEntity z : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(22, 10, 22), z -> z.isAlive() && (z instanceof HordeZombie h && !h.asleep() || z instanceof StoryNpc n && n.foe()))) {
            double d = distanceToSqr(z);
            if (d < near && hasLineOfSight(z)) {
                near = d;
                best = z;
            }
        }
        if (best == null) return;
        getLookControl().setLookAt(best, 60F, 60F);
        best.invulnerableTime = 0;
        best.hurt(damageSources().mobAttack(this), 4F + Story.tier() * 2F);
        best.invulnerableTime = 0;
        crack(level, best.getBoundingBox().getCenter(), 0xFFE0A0, 0.35F);
    }

    private void crack(ServerLevel level, Vec3 to, int color, float volume) {
        Net.beam(level, getId(), getEyePosition().add(0, -0.2, 0), List.of(to), color, 0.03F);
        level.playSound(null, blockPosition(), ModSounds.get(getMainHandItem().is(DeadHorizon.GUNS.get(GunType.PUMP).get()) ? "gun.shotgun" : "gun.rifle"), SoundSource.NEUTRAL, volume, 1.05F);
    }

    /** Raiders keep their distance, show a red line and then shoot a short burst. */
    private void fight(ServerLevel level) {
        if (tickCount % 15 == 0 || mark == null || !mark.isAlive()) {
            mark = nearest(60);
            if (mark instanceof ServerPlayer p && p.isCreative()) mark = null;
        }
        if (mark == null) return;
        double d = distanceTo(mark);
        boolean seen = hasLineOfSight(mark);
        getLookControl().setLookAt(mark, 40F, 40F);
        if (tickCount % 10 == 0 && aim == 0) {
            if (!seen || d > 17) getNavigation().moveTo(mark, 1.0);
            else if (d < 6 || random.nextInt(4) == 0) {
                Vec3 side = position().subtract(mark.position()).normalize().yRot((float) ((random.nextBoolean() ? 1 : -1) * (d < 6 ? 0.6 : 1.4))).scale(5);
                getNavigation().moveTo(getX() + side.x, getY(), getZ() + side.z, 1.1);
            }
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (aim == 0) {
            if (!seen || d > 30) return;
            aim = 16;
            shots = who().equals("hac") ? 5 : 3;
            getNavigation().stop();
        }
        if (--aim > 0) {
            if (aim % 4 == 0) Net.beam(level, getId(), getEyePosition().add(0, -0.2, 0), List.of(mark.getBoundingBox().getCenter()), 0xFF3030, 0.012F);
            return;
        }
        if (shots-- <= 0) {
            aim = 0;
            wait = 30 + random.nextInt(35);
            return;
        }
        aim = 4;
        Vec3 to = mark.getBoundingBox().getCenter();
        double hit = 0.78 - d * 0.018 - (mark.isSprinting() ? 0.25 : 0);
        if (seen && random.nextDouble() < hit) {
            mark.invulnerableTime = 0;
            mark.hurt(damageSources().mobAttack(this), 1.8F + Story.tier() * 0.8F);
        } else to = to.add(random.nextGaussian() * 0.9, random.nextGaussian() * 0.7, random.nextGaussian() * 0.9);
        crack(level, to, 0xFFB060, 0.9F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        Entity by = source.getEntity();
        if (mode() == FOE) return !(by instanceof StoryNpc n && n.foe()) && super.hurt(source, amount);
        return mortal && by instanceof HordeZombie && !Story.locked && super.hurt(source, amount * 0.6F);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource s, int looting, boolean byPlayer) {
        if (!foe()) return;
        spawnAtLocation(new ItemStack(random.nextBoolean() ? DeadHorizon.AMMO_556.get() : DeadHorizon.AMMO_9MM.get(), 10 + random.nextInt(14)));
        if (random.nextInt(3) == 0) spawnAtLocation(new ItemStack(DeadHorizon.BANDAGE.get(), 1 + random.nextInt(2)));
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.PLAYER_HURT;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }
}
