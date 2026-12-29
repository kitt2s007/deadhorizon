package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public class HordeZombie extends Monster {
    /** Ticks left in a special move; the client uses it to pose the model. */
    private static final EntityDataAccessor<Integer> WINDUP = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.BOOLEAN);

    public final ZombieType kind;
    public boolean headshot;
    private boolean wave;
    private int tier = 1;
    private int cooldown = 60;
    private float damageDivisor = 1F;
    private ListTag stash = new ListTag();
    private final ServerBossEvent bossBar;

    public HordeZombie(EntityType<? extends HordeZombie> type, Level level, ZombieType kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind == ZombieType.BUTCHER ? 200 : kind.mutant() ? 12 : 5;
        this.bossBar = new ServerBossEvent(Component.translatable("entity.deadhorizon." + kind.id), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.setMaxUpStep(1.0F);
        if (!level.isClientSide) {
            if (kind == ZombieType.SWARMER) this.navigation = new WallClimberNavigation(this, level);
            // Mob's constructor calls registerGoals() before "kind" is set, so goals are added here.
            this.goalSelector.addGoal(0, new FloatGoal(this));
            if (kind == ZombieType.LEAPER) this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.55F));
            this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
            this.goalSelector.addGoal(3, new SiegeGoal(this));
            this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
            this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12F));
            this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }
    }

    public static AttributeSupplier.Builder attributes(ZombieType k) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, k.health)
                .add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.MOVEMENT_SPEED, k.speed)
                .add(Attributes.FOLLOW_RANGE, 28)
                .add(Attributes.KNOCKBACK_RESISTANCE, k == ZombieType.SMASHER || k == ZombieType.BUTCHER ? 0.9 : 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WINDUP, 0);
        this.entityData.define(CLIMBING, false);
        this.entityData.define(ASLEEP, false);
    }

    public int windup() {
        return this.entityData.get(WINDUP);
    }

    public boolean climbing() {
        return this.entityData.get(CLIMBING);
    }

    public boolean asleep() {
        return this.entityData.get(ASLEEP);
    }

    public void setAsleep(boolean v) {
        this.entityData.set(ASLEEP, v);
        this.setNoAi(v);
    }

    public void wake() {
        if (!asleep()) return;
        setAsleep(false);
        playSound(ModSounds.get("zombie.alert"), 1.2F, getVoicePitch());
        Player near = level().getNearestPlayer(this, 24);
        if (near != null && !near.isCreative() && !near.isSpectator()) setTarget(near);
    }

    /** Gunfire and shouting rouse everything asleep within the radius. */
    public static void wakeAround(ServerLevel level, net.minecraft.world.phys.Vec3 at, double radius) {
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius), HordeZombie::asleep))
            if (z.position().distanceTo(at) < radius) z.wake();
    }

    private void listen() {
        Player p = level().getNearestPlayer(this, 12);
        if (p == null || p.isCreative() || p.isSpectator()) return;
        double hearing = p.isCrouching() ? 2.2 : p.isSprinting() ? 11 : 6;
        if (distanceTo(p) < hearing) wake();
    }

    public boolean isWave() {
        return wave;
    }

    public int tier() {
        return tier;
    }

    /** Multiplies the base numbers by the tier; must run once, right after creation. */
    public void applyTier(int newTier, boolean waveMob, int players) {
        this.tier = Math.max(1, Math.min(4, newTier));
        this.wave = waveMob;
        double[] hp = {1.0, 1.3, 1.8, 2.5};
        double[] dmg = {1.0, 1.2, 1.5, 2.0};
        if (kind == ZombieType.BUTCHER) {
            // Minecraft caps max health at 1024, so extra boss health becomes damage reduction.
            this.damageDivisor = 3.5F * (players > 1 ? 1.7F : 1F);
        } else {
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health * hp[tier - 1]);
        }
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage * dmg[tier - 1]);
        if (waveMob) this.setPersistenceRequired();
        this.setHealth(this.getMaxHealth());
    }

    public void setStash(ListTag items) {
        this.stash = items;
        this.setPersistenceRequired();
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        applyTier(WaveManager.areaTier(level.getLevel(), this.blockPosition()), false, 1);
        return result;
    }

    // ---------------------------------------------------------------- behaviour

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && asleep() && (tickCount + getId()) % 10 == 0) listen();
        if (!level().isClientSide && kind == ZombieType.SWARMER) {
            boolean climb = this.horizontalCollision && (getTarget() != null || wave);
            if (climb && tickCount % 14 == 0) playSound(ModSounds.get("swarmer.climb"), 0.7F, getVoicePitch());
            this.entityData.set(CLIMBING, climb);
        }
    }

    @Override
    public boolean onClimbable() {
        return kind == ZombieType.SWARMER ? climbing() : super.onClimbable();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (kind == ZombieType.BUTCHER) bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0 && (wave || getTarget() != null)) Siege.attackAhead(this, level);
        special(level);
    }

    private void special(ServerLevel level) {
        LivingEntity target = getTarget();
        int w = windup();
        if (w > 0) {
            this.entityData.set(WINDUP, w - 1);
            this.getNavigation().stop();
            if (target != null) this.getLookControl().setLookAt(target, 30F, 30F);
            if (w == 1) release(level, target);
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (target == null || !target.isAlive() || !hasLineOfSight(target)) return;
        double d = distanceTo(target);
        switch (kind) {
            case SCREAMER -> {
                if (d < 24) begin(80, 400);
            }
            case SPITTER -> {
                if (d > 4 && d < 20) begin(20, 100);
            }
            case SMASHER -> {
                if (d > 4 && d < 16) begin(20, 160);
            }
            case BUTCHER -> {
                if (d > 5 && d < 15) begin(20, 140);
            }
            default -> cooldown = 20;
        }
    }

    private void begin(int ticks, int nextCooldown) {
        this.entityData.set(WINDUP, ticks);
        this.cooldown = nextCooldown;
        if (kind == ZombieType.SMASHER) playSound(ModSounds.get("smasher.charge"), 1.6F, 1F);
        if (kind == ZombieType.BUTCHER) playSound(ModSounds.get(random.nextInt(3) == 0 ? "butcher.roar" : "butcher.hook"), 2F, 1F);
        if (kind == ZombieType.SCREAMER) playSound(ModSounds.get("screamer.inhale"), 1.6F, 1F);
    }

    private void release(ServerLevel level, @Nullable LivingEntity target) {
        switch (kind) {
            case SCREAMER -> {
                playSound(ModSounds.get("screamer.scream"), 2.5F, 1F);
                wakeAround(level, position(), 48);
                level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getEyeY(), getZ(), 1, 0, 0, 0, 0);
                WaveManager.addNoise(level, blockPosition(), 150);
                WaveManager.spawnRunnersAround(level, blockPosition(), 8, tier);
            }
            case SPITTER -> {
                if (target == null) return;
                playSound(ModSounds.get("spitter.spit"), 1.5F, 1F);
                Vec3 from = getEyePosition();
                Vec3 to = target.position();
                for (int i = 1; i <= 10; i++) {
                    Vec3 q = from.lerp(to, i / 10.0).add(0, Math.sin(Math.PI * i / 10) * 1.5, 0);
                    level.sendParticles(ParticleTypes.ITEM_SLIME, q.x, q.y, q.z, 3, 0.1, 0.1, 0.1, 0);
                }
                AreaEffectCloud cloud = new AreaEffectCloud(level, to.x, to.y, to.z);
                cloud.setOwner(this);
                cloud.setRadius(2.2F);
                cloud.setDuration(120);
                cloud.setWaitTime(4);
                cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
                level.addFreshEntity(cloud);
            }
            case SMASHER -> {
                if (target == null) return;
                Vec3 v = target.position().subtract(position()).normalize().scale(1.5);
                setDeltaMovement(v.x, 0.25, v.z);
                Siege.attackAhead(this, level);
            }
            case BUTCHER -> {
                if (target == null) return;
                Vec3 v = position().subtract(target.position()).normalize().scale(1.4);
                target.setDeltaMovement(v.x, 0.35, v.z);
                target.hurtMarked = true;
                target.hurt(damageSources().mobAttack(this), 4F);
                playSound(ModSounds.get("butcher.hook"), 2F, 0.8F);
            }
            default -> {
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        playSound(ModSounds.get(kind.id + ".attack"), 1F, getVoicePitch());
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer p) Infection.roll(p, kind.infection);
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean head = headshot;
        if (!level().isClientSide) wake();
        if (!level().isClientSide && source.getEntity() instanceof LivingEntity attacker) {
            if (kind == ZombieType.ARMORED && !head) amount *= 0.5F;
            if (kind == ZombieType.SMASHER) {
                Vec3 toAttacker = attacker.position().subtract(position()).normalize();
                double facing = Vec3.directionFromRotation(0, this.yBodyRot).dot(toAttacker);
                amount *= facing < -0.3 ? 3F : 0.6F;
            }
        }
        boolean result = super.hurt(source, amount / damageDivisor);
        if (isAlive()) headshot = false;
        return result;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            if (kind == ZombieType.BOMBER && !headshot) {
                level.explode(this, getX(), getY() + 0.8, getZ(), 2.2F, Level.ExplosionInteraction.NONE);
                Siege.blastWalls(level, blockPosition(), 3, 80);
            }
            if (wave) WaveManager.onWaveKill(level, this);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
        super.dropCustomDeathLoot(source, looting, byPlayer);
        for (Tag t : stash) spawnAtLocation(ItemStack.of((CompoundTag) t));
        stash = new ListTag();
        if (random.nextFloat() < 0.5F) spawnAtLocation(net.minecraft.world.item.Items.ROTTEN_FLESH);
        if (random.nextFloat() < 0.25F) spawnAtLocation(new ItemStack(DeadHorizon.SCRAP.get(), 1 + random.nextInt(2)));
        if (random.nextFloat() < 0.10F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_9MM.get(), 5 + random.nextInt(6)));
        if (tier >= 2 && random.nextFloat() < 0.10F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_556.get(), 5 + random.nextInt(6)));
        if (kind.mutant() || random.nextFloat() < 0.08F) spawnAtLocation(DeadHorizon.TISSUE.get());
        if (kind.mutant() && random.nextFloat() < 0.30F) spawnAtLocation(DeadHorizon.PARTS.get());
        if (kind == ZombieType.BUTCHER) {
            Skin[] skins = Skin.values();
            spawnAtLocation(DeadHorizon.SKINS.get(skins[random.nextInt(skins.length)]).get());
            spawnAtLocation(DeadHorizon.GENE_CORE.get());
            spawnAtLocation(DeadHorizon.FRAME2.get());
            spawnAtLocation(new ItemStack(DeadHorizon.STEEL.get(), 12));
        }
    }

    // ---------------------------------------------------------------- small overrides

    @Override
    public MobType getMobType() {
        return MobType.UNDEAD;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return kind != ZombieType.LEAPER && kind != ZombieType.SWARMER && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (kind == ZombieType.BUTCHER) bossBar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bossBar.removePlayer(p);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.get(kind.id + ".ambient");
    }

    @Override
    public int getAmbientSoundInterval() {
        return asleep() ? 420 : getTarget() != null ? 70 : 130;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.get(kind.id + ".hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.get(kind.id + ".death");
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        boolean heavy = kind == ZombieType.SMASHER || kind == ZombieType.BUTCHER;
        playSound(ModSounds.get(kind.step), heavy ? 1.4F : 0.45F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    protected float getSoundVolume() {
        return asleep() ? 0.35F : 1F;
    }

    @Override
    public void jumpFromGround() {
        super.jumpFromGround();
        if (kind == ZombieType.LEAPER) playSound(ModSounds.get("leaper.leap"), 1F, getVoicePitch());
    }

    @Override
    public float getVoicePitch() {
        return 0.88F + random.nextFloat() * 0.24F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("DhTier", tier);
        tag.putBoolean("DhAsleep", asleep());
        tag.putBoolean("DhWave", wave);
        tag.putFloat("DhDivisor", damageDivisor);
        tag.put("DhStash", stash);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DhTier")) tier = tag.getInt("DhTier");
        wave = tag.getBoolean("DhWave");
        setAsleep(tag.getBoolean("DhAsleep"));
        if (tag.contains("DhDivisor")) damageDivisor = tag.getFloat("DhDivisor");
        stash = tag.getList("DhStash", Tag.TAG_COMPOUND);
    }

    /** Direction this zombie wants to go: its target if any, otherwise the core. */
    @Nullable
    public BlockPos goalPos() {
        LivingEntity t = getTarget();
        if (t != null) return t.blockPosition();
        if (wave && level() instanceof ServerLevel s) return WorldData.get(s).core;
        return null;
    }

    public Direction directionTo(BlockPos pos) {
        double dx = pos.getX() + 0.5 - getX();
        double dz = pos.getZ() + 0.5 - getZ();
        return Direction.getNearest(dx, 0, dz);
    }
}
