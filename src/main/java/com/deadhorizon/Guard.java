package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cannot die. Looks, listens, hunts; enough damage only puts it to sleep for half a minute. */
public class Guard extends Monster {
    public static final int STATUE = 3, STUN = 600;
    public static final double SIGHT = 15;
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(Guard.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(Guard.class, EntityDataSerializers.INT);
    /** What people look and sound like while they walk, kept by the players themselves. */
    static final java.util.Map<java.util.UUID, Double> NOISE = new java.util.HashMap<>();

    private BlockPos home;
    private float doubt, pain;
    private int stun, hunt, wait, hit, pause, calm;
    private boolean robbed, awake;
    private Vec3 last;
    private ServerPlayer prey;

    public Guard(EntityType<? extends Guard> t, Level l) {
        super(t, l);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SKIN, 0);
        entityData.define(MOOD, 0);
    }

    public int skin() {
        return Mth.clamp(entityData.get(SKIN), 0, 3);
    }

    void skin(int k) {
        entityData.set(SKIN, k);
    }

    /** 0 calm, 1 heard something, 2 hunting, 3 asleep on its feet. */
    public int mood() {
        return entityData.get(MOOD);
    }

    public boolean statue() {
        return skin() == STATUE;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || stun > 0 || pause > 0;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance e) {
        return e.getEffect() == net.minecraft.world.effect.MobEffects.GLOWING;
    }

    @Override
    public boolean isPushable() {
        return !statue() && super.isPushable();
    }

    private float limit() {
        return 260 + skin() * 90;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (level().isClientSide || stun > 0) return false;
        if (source.getEntity() == null && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) return false;
        pain += amount;
        calm = 0;
        playSound(statue() ? SoundEvents.STONE_HIT : SoundEvents.ANVIL_LAND, 0.5F, 1.5F);
        if (source.getEntity() instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.guard_pain", (int) Math.min(100, pain * 100 / limit())).withStyle(ChatFormatting.YELLOW), true);
            if (pain < limit() && !p.isCreative()) spot(p);
        }
        if (pain >= limit()) stun(STUN);
        return true;
    }

    void stun(int ticks) {
        stun = Math.max(stun, ticks);
        pain = 0;
        hunt = 0;
        doubt = 0;
        prey = null;
        getNavigation().stop();
        entityData.set(MOOD, 3);
        playSound(ModSounds.get("shield.break"), 1.4F, 0.8F);
        if (level() instanceof ServerLevel l) Net.burst(l, position().add(0, 1, 0), 1, 0xFFE070, 1.8F);
    }

    boolean stunned() {
        return stun > 0;
    }

    void pause(int ticks) {
        pause = Math.max(pause, ticks);
    }

    /** Smoke, scent and tricks: whom did it follow again? */
    void forget() {
        hunt = 0;
        doubt = 0;
        prey = null;
        wait = 60;
        getNavigation().stop();
    }

    /** Something rang out over there. */
    void curious(Vec3 at, float much) {
        if (stun > 0 || hunt > 0 || statue()) return;
        doubt = Math.min(95, Math.max(doubt, much));
        last = at;
        calm = 0;
    }

    static void hear(ServerLevel l, Vec3 at, double r) {
        for (Guard g : l.getEntitiesOfClass(Guard.class, new AABB(at, at).inflate(r, r * 0.5, r))) if (g.position().distanceTo(at) < r) g.curious(at, 70);
    }

    private boolean sees(ServerPlayer p, double far) {
        double d = distanceTo(p);
        if (d > far || Loot9.hidden(p) && d > 2.2) return false;
        Vec3 to = p.getEyePosition().subtract(getEyePosition()).multiply(1, 0.6, 1).normalize();
        return (hunt > 0 || Vec3.directionFromRotation(0, yHeadRot).dot(to) > 0.62) && hasLineOfSight(p);
    }

    private static boolean fair(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Downed.is(p);
    }

    private void spot(ServerPlayer p) {
        prey = p;
        last = p.position();
        if (hunt == 0) {
            playSound(ModSounds.get("zombie.alert"), 1.8F, 0.7F);
            if (!statue()) Heist.alarm((ServerLevel) level(), blockPosition(), p);
        }
        hunt = 220;
        doubt = 100;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel l = (ServerLevel) level();
        if (home == null) home = blockPosition();
        if (getHealth() < getMaxHealth()) setHealth(getMaxHealth());
        if (pause > 0) {
            pause--;
            getNavigation().stop();
            return;
        }
        if (stun > 0) {
            if (--stun % 12 == 0) l.sendParticles(ParticleTypes.CRIT, getX(), getY() + 2.1, getZ(), 4, 0.25, 0.05, 0.25, 0.02);
            if (stun == 60) playSound(SoundEvents.BEACON_ACTIVATE, 1F, 1.5F);
            if (stun == 0) entityData.set(MOOD, 0);
            return;
        }
        if (++calm > 200 && pain > 0) pain -= 1;
        if (hit > 0) hit--;
        if (statue()) {
            creep(l);
            return;
        }
        if (tickCount % 5 == 0) watch(l);
        if (hunt > 0) {
            if (prey == null || !fair(prey) || prey.level() != l) {
                hunt = 0;
                doubt = 30;
                return;
            }
            getLookControl().setLookAt(last.x, last.y + 1.5, last.z, 60F, 40F);
            if (tickCount % 5 == 0) getNavigation().moveTo(last.x, last.y, last.z, 1.28);
            strike(prey);
            if (--hunt == 0) {
                doubt = 30;
                wait = 60;
            }
        } else if (doubt >= 35 && last != null) {
            getLookControl().setLookAt(last.x, last.y + 1, last.z, 30F, 30F);
            if (tickCount % 20 == 0) getNavigation().moveTo(last.x, last.y, last.z, 0.85);
            if (position().distanceTo(last) < 1.8 || getNavigation().isDone() && tickCount % 20 == 10) doubt -= 2;
        } else patrol();
        int m = hunt > 0 ? 2 : doubt >= 35 ? 1 : 0;
        if (m != mood()) entityData.set(MOOD, m);
    }

    private void watch(ServerLevel l) {
        boolean any = false;
        for (ServerPlayer p : l.players()) {
            if (!fair(p)) continue;
            double d = distanceTo(p);
            if (d > 26) continue;
            if (sees(p, hunt > 0 ? 24 : SIGHT)) {
                any = true;
                if (hunt > 0) {
                    if (prey == null || d < distanceTo(prey) + 2) prey = p;
                    if (prey == p) {
                        last = p.position();
                        hunt = 220;
                    }
                    continue;
                }
                doubt += d < 3 ? 100 : (float) ((1 - d / (SIGHT + 2)) * 34 + 7) * (p.isCrouching() ? 0.5F : 1F);
                last = p.position();
                if (doubt >= 100) spot(p);
                else if (doubt > 35 && tickCount % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 1.6F);
                continue;
            }
            double ear = NOISE.getOrDefault(p.getUUID(), 0.0);
            if (d < ear && Math.abs(p.getY() - getY()) < 4) {
                any = true;
                if (hunt > 0) last = p.position();
                else {
                    doubt = Math.min(hasLineOfSight(p) ? 99 : 80, doubt + (ear > 8 ? 30 : 13));
                    last = p.position();
                }
            }
        }
        if (!any && hunt == 0) doubt = Math.max(0, doubt - 1.5F);
    }

    private void patrol() {
        if (!getNavigation().isDone()) return;
        if (--wait > 0) {
            if (wait % 40 == 0) {
                float y = getYRot() + 60 + random.nextInt(120);
                Vec3 at = position().add(Vec3.directionFromRotation(0, y).scale(5));
                getLookControl().setLookAt(at.x, getEyeY(), at.z, 6F, 10F);
                setYRot(y);
            }
            return;
        }
        wait = 50 + random.nextInt(70);
        Vec3 to = blockPosition().distSqr(home) > 14 * 14 ? Vec3.atBottomCenterOf(home) : LandRandomPos.getPos(this, 10, 2);
        if (to != null && home.distSqr(BlockPos.containing(to)) < 17 * 17) getNavigation().moveTo(to.x, to.y, to.z, 0.62);
    }

    private void strike(ServerPlayer p) {
        if (hit > 0 || distanceTo(p) > 2.1 || !hasLineOfSight(p)) return;
        hit = 22;
        swing(InteractionHand.MAIN_HAND);
        p.hurt(damageSources().mobAttack(this), statue() ? 11F : 13F + skin() * 3);
        p.knockback(0.7, getX() - p.getX(), getZ() - p.getZ());
        p.hurtMarked = true;
    }

    /** Stone while somebody looks, very quick while nobody does. */
    private void creep(ServerLevel l) {
        if (tickCount % 2 != 0) return;
        ServerPlayer near = null;
        boolean seen = false;
        for (ServerPlayer p : l.players()) {
            if (!p.isAlive() || p.isSpectator() || p.distanceToSqr(this) > 30 * 30) continue;
            Vec3 to = getBoundingBox().getCenter().subtract(p.getEyePosition());
            if (to.normalize().dot(p.getViewVector(1F)) > 0.55 && p.hasLineOfSight(this)) seen = true;
            if (fair(p) && !Loot9.hidden(p) && (near == null || p.distanceToSqr(this) < near.distanceToSqr(this))) near = p;
        }
        if (!awake && near != null && distanceTo(near) < 7 && hasLineOfSight(near)) awake = true;
        if (seen || !awake || near == null || distanceTo(near) > 20) {
            getNavigation().stop();
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            if (mood() != 0) {
                entityData.set(MOOD, 0);
                playSound(SoundEvents.STONE_PLACE, 1F, 0.6F);
            }
            return;
        }
        if (mood() != 2) entityData.set(MOOD, 2);
        getLookControl().setLookAt(near, 90F, 60F);
        if (tickCount % 4 == 0) getNavigation().moveTo(near, 1.5);
        strike(near);
    }

    /** A hand in the pocket, from behind. */
    boolean pick(ServerPlayer p) {
        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (robbed || statue() || stun == 0 && (hunt > 0 || Vec3.directionFromRotation(0, yBodyRot).dot(to) > 0.1)) return false;
        robbed = true;
        return true;
    }

    boolean robbed() {
        return robbed;
    }

    String describe() {
        return "skin " + skin() + " mood " + mood() + " stun " + stun + " doubt " + (int) doubt + " at " + getBlockX() + " " + getBlockY() + " " + getBlockZ() + "; ";
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos p, net.minecraft.world.level.block.state.BlockState s) {
        playSound(ModSounds.get(skin() == 1 ? "step.heavy" : "step.armor"), 0.7F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public boolean doHurtTarget(Entity e) {
        return false;
    }

    @Override
    public boolean canAttack(LivingEntity e) {
        return e instanceof Player && super.canAttack(e);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("DhSkin", skin());
        t.putInt("DhStun", stun);
        t.putBoolean("DhRobbed", robbed);
        if (home != null) t.putLong("DhHome", home.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        skin(t.getInt("DhSkin"));
        stun = t.getInt("DhStun");
        if (stun > 0) entityData.set(MOOD, 3);
        robbed = t.getBoolean("DhRobbed");
        if (t.contains("DhHome")) home = BlockPos.of(t.getLong("DhHome"));
    }
}
