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
    /** Which special move the wind-up belongs to. */
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.INT);

    public final ZombieType kind;
    public boolean headshot;
    /** Height of the last bullet hit, 0 at the feet and 1 at the top. */
    /** Per kind: a watcher that is being watched, a crawler on the ceiling, a small splitter, a lost door. */
    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.INT);
    /** The other body that was sewn on, -1 for none. */
    private static final EntityDataAccessor<Integer> GRAFT = SynchedEntityData.defineId(HordeZombie.class, EntityDataSerializers.INT);
    public float hitHeight = 0.5F;
    private float door = -1;
    /** Client only: ticks since death, used to lay the body down. */
    public int fall;
    private int phase, stuck, summon = 400;
    private Vec3 checkpoint = Vec3.ZERO;
    private boolean wave;
    private int tier = 1;
    private int cooldown = 60;
    private float damageDivisor = 1F;
    private ListTag stash = new ListTag();
    private final ServerBossEvent bossBar;

    public HordeZombie(EntityType<? extends HordeZombie> type, Level level, ZombieType kind) {
        super(type, level);
        this.kind = kind;
        if (kind == ZombieType.CRAWLER) this.cooldown = 5;
        this.xpReward = kind.boss() ? 250 : kind.mutant() ? 12 : 5;
        this.bossBar = new ServerBossEvent(Component.translatable("entity.deadhorizon." + kind.id), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.setMaxUpStep(kind == ZombieType.OMEGA ? 3F : kind == ZombieType.COLOSSUS ? 2F : 1F);
        if (!level.isClientSide) {
            if (kind == ZombieType.SWARMER) this.navigation = new WallClimberNavigation(this, level);
            // Mob's constructor calls registerGoals() before "kind" is set, so goals are added here.
            if (kind.giant()) {
                this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
                return;
            }
            this.goalSelector.addGoal(0, new FloatGoal(this));
            setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.DAMAGE_OTHER, 0F); // spikes and wire do not stop the dead
            setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.DANGER_OTHER, 0F);
            if (kind == ZombieType.GOLDEN) { // only runs
                this.goalSelector.addGoal(1, new Golden.Flee(this));
                return;
            }
            if (kind == ZombieType.THIEF) this.goalSelector.addGoal(1, new Gunman());
            if (kind == ZombieType.LEAPER) this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.55F));
            this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
            this.goalSelector.addGoal(3, new SiegeGoal(this));
            this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
            this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12F));
            this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
            this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Survivor.class, 10, true, false, Survivor::prey));
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, ScrapBot.class, 10, true, false, e -> e instanceof ScrapBot b && !b.broken()));
            this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, StoryNpc.class, 10, true, false, e -> e instanceof StoryNpc n && n.prey()));
        }
    }

    public static AttributeSupplier.Builder attributes(ZombieType k) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, k.health)
                .add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.MOVEMENT_SPEED, k.speed)
                .add(Attributes.FOLLOW_RANGE, k.boss() ? 48 : 28)
                .add(Attributes.KNOCKBACK_RESISTANCE, k.giant() ? 1.0 : k.heavy() ? 0.9 : 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WINDUP, 0);
        this.entityData.define(MOVE, 0);
        this.entityData.define(CLIMBING, false);
        this.entityData.define(ASLEEP, false);
        this.entityData.define(MODE, 0);
        this.entityData.define(GRAFT, -1);
    }

    public int mode() {
        return this.entityData.get(MODE);
    }

    @Nullable
    public ZombieType graft() {
        int g = this.entityData.get(GRAFT);
        return g < 0 || g >= ZombieType.values().length ? null : ZombieType.values()[g];
    }

    /** True for its own kind and for the one sewn to it. */
    private boolean has(ZombieType k) {
        return kind == k || graft() == k;
    }

    /** Whose special move it uses. */
    private ZombieType act() {
        return graft() == ZombieType.SPITTER ? ZombieType.SPITTER : kind;
    }

    /** From the fifth night on some of them come back as two in one. */
    void maybeGraft(int night) {
        if (night < 5 || random.nextInt(100) >= Math.min(22, 4 + night)) return;
        if (kind != ZombieType.WALKER && kind != ZombieType.RUNNER && kind != ZombieType.SWARMER && kind != ZombieType.ARMORED && kind != ZombieType.SMASHER) return;
        ZombieType[] with = {ZombieType.TOXIC, ZombieType.BOMBER, ZombieType.FROZEN, ZombieType.CHARRED, ZombieType.HEALER, ZombieType.SPITTER, ZombieType.ARMORED};
        ZombieType g = with[random.nextInt(with.length)];
        if (g != kind) sew(g);
    }

    void sew(ZombieType g) {
        this.entityData.set(GRAFT, g.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1000, getAttributeBaseValue(Attributes.MAX_HEALTH) * 1.6));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 1.2);
        setHealth(getMaxHealth());
        setCustomName(Component.translatable("msg.deadhorizon.graft", Component.translatable("entity.deadhorizon." + kind.id), Component.translatable("entity.deadhorizon." + g.id)));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MODE.equals(key)) refreshDimensions();
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return kind == ZombieType.SPLITTER && mode() == 1 ? super.getDimensions(pose).scale(0.6F) : super.getDimensions(pose);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || kind == ZombieType.WATCHER && mode() == 1;
    }

    /** Keeps its distance and shoots with what it stole. */
    private class Gunman extends net.minecraft.world.entity.ai.goal.Goal {
        Gunman() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return armed() && getTarget() != null && getTarget().isAlive();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30F, 30F);
            if (tickCount % 10 != 0 && !getNavigation().isDone()) return;
            double d = distanceTo(t);
            if (d < 9) {
                Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(HordeZombie.this, 14, 6, t.position());
                if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.05);
            } else if (d > 17 || !hasLineOfSight(t)) getNavigation().moveTo(t, 1.0);
            else getNavigation().stop();
        }
    }

    public boolean armed() {
        return kind == ZombieType.THIEF && getMainHandItem().getItem() instanceof GunItem;
    }

    private void steal(ServerPlayer p) {
        ItemStack gun = p.getMainHandItem();
        if (armed() || !(gun.getItem() instanceof GunItem) || p.isCreative() || Downed.is(p) || random.nextInt(100) >= 38) return;
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, gun.copy());
        setGuaranteedDrop(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.inventoryMenu.broadcastChanges();
        setPersistenceRequired();
        setGlowingTag(true);
        cooldown = 70;
        playSound(ModSounds.get("gun_thief.ambient"), 2F, 1.3F);
        p.displayClientMessage(Component.translatable("msg.deadhorizon.stolen", getMainHandItem().getHoverName()).withStyle(net.minecraft.ChatFormatting.RED), true);
    }

    /** A stolen gun is never lost: when the thief is taken away by the sun it lies next to the core. */
    @Override
    public void remove(RemovalReason why) {
        if (why == RemovalReason.DISCARDED && armed() && level() instanceof ServerLevel s) {
            BlockPos core = wave ? WorldData.get(s).core : null;
            Vec3 at = core == null ? position() : Vec3.atCenterOf(core).add(0, 0.8, 0);
            var e = new net.minecraft.world.entity.item.ItemEntity(s, at.x, at.y, at.z, getMainHandItem().copy());
            e.setUnlimitedLifetime();
            setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            s.addFreshEntity(e);
        }
        super.remove(why);
    }

    /** Someone puts a hand on the lid. */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player p, net.minecraft.world.InteractionHand hand) {
        if (kind != ZombieType.MIMIC || !asleep()) return super.mobInteract(p, hand);
        if (p instanceof ServerPlayer sp) {
            wake();
            if (!sp.isCreative() && !sp.isSpectator()) {
                setTarget(sp);
                sp.hurt(damageSources().mobAttack(this), 6F);
            }
            playSound(ModSounds.get("mimic.snap"), 1.8F, 1F);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** A few of those who sleep in the ruins turn out to be something else. Decided once, on the first look. */
    private void disguise(ServerLevel level) {
        if (kind != ZombieType.WALKER && kind != ZombieType.RUNNER || getPersistentData().getBoolean("dhSeen") || hasCustomName() || getTags().contains("dhstory")) return;
        getPersistentData().putBoolean("dhSeen", true);
        int x = random.nextInt(100);
        if (x >= 9 || Story.on(level.getServer()) && !Story.data(level.getServer()).done) return;
        HordeZombie z = WaveManager.spawn(level, x < 5 ? ZombieType.MIMIC : ZombieType.CRAWLER, blockPosition(), tier, false);
        if (z == null) return;
        z.setPersistenceRequired();
        if (z.kind == ZombieType.MIMIC) {
            z.setYRot(random.nextInt(4) * 90F);
            z.yBodyRot = z.yHeadRot = z.getYRot();
        } else if (!z.hang(level)) z.setYRot(getYRot());
        z.setAsleep(true);
        discard();
    }

    // ---------------------------------------------------------------- habits of the new ones

    private static boolean roof(Level level, BlockPos q) {
        return level.getBlockState(q).isFaceSturdy(level, q, Direction.DOWN);
    }

    /** Up to the ceiling, if there is one within reach. */
    private boolean hang(ServerLevel level) {
        BlockPos at = blockPosition();
        for (int dy = 1; dy <= 6; dy++) {
            BlockPos q = at.above(dy);
            if (level.getBlockState(q).getCollisionShape(level, q).isEmpty()) continue;
            if (dy < 3 || !roof(level, q)) return false;
            setPos(getX(), q.getY() - getBbHeight() - 0.05, getZ());
            this.entityData.set(MODE, 1);
            setNoGravity(true);
            getNavigation().stop();
            return true;
        }
        return false;
    }

    private void drop(boolean pounce) {
        this.entityData.set(MODE, 0);
        setNoGravity(false);
        cooldown = 60;
        if (!pounce) return;
        setDeltaMovement(getDeltaMovement().x * 0.4, -0.85, getDeltaMovement().z * 0.4);
        playSound(ModSounds.get("ceiling_crawler.attack"), 1.6F, 1F);
    }

    private void ceiling(ServerLevel level) {
        LivingEntity t = getTarget();
        if (mode() == 0) return;
        fallDistance = 0;
        getNavigation().stop();
        BlockPos up = BlockPos.containing(getX(), getY() + getBbHeight() + 0.4, getZ());
        if (t == null || !roof(level, up) || hurtTime > 0 && random.nextInt(8) == 0) {
            drop(false);
            return;
        }
        Vec3 v = t.position().subtract(position());
        double h = v.horizontalDistance();
        if (h < 1.2 && v.y < 0) {
            drop(true);
            return;
        }
        if (h > 0.01) setDeltaMovement(v.x / h * 0.23, 0.03, v.z / h * 0.23);
        if (horizontalCollision && tickCount % 10 == 0) drop(false);
        setYRot((float) (net.minecraft.util.Mth.atan2(v.z, v.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90F);
    }

    /** Stone as long as somebody looks. */
    private void statue() {
        boolean seen = false;
        Vec3 c = getBoundingBox().getCenter();
        for (Player p : level().players()) {
            if (p.isSpectator() || !p.isAlive() || p.distanceToSqr(this) > 48 * 48) continue;
            Vec3 to = c.subtract(p.getEyePosition());
            if (to.normalize().dot(p.getViewVector(1F)) > 0.6 && p.hasLineOfSight(this)) seen = true;
        }
        if (seen == (mode() == 1)) return;
        this.entityData.set(MODE, seen ? 1 : 0);
        if (seen) {
            getNavigation().stop();
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            playSound(net.minecraft.sounds.SoundEvents.STONE_PLACE, 0.8F, 0.6F);
        }
    }

    /** The door holds what comes from the front; the head above it and the back are free. */
    void breakDoor() {
        if (kind == ZombieType.SHIELDER && mode() == 0) {
            this.entityData.set(MODE, 1);
            playSound(ModSounds.get("shield.break"), 1.6F, 1F);
        }
    }

    private float guard(DamageSource source, LivingEntity by, float amount, boolean head) {
        if (kind != ZombieType.SHIELDER || mode() == 1 || head) return amount;
        boolean blast = source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION), fire = source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
        if (fire || Vec3.directionFromRotation(0, yBodyRot).dot(by.position().subtract(position()).multiply(1, 0, 1).normalize()) < 0.25) return amount;
        if (door < 0) door = 90 + 70 * tier;
        door -= blast ? amount * 3 : amount;
        if (door > 0) {
            playSound(net.minecraft.sounds.SoundEvents.ANVIL_LAND, 0.35F, 1.7F);
            return amount * (blast ? 0.5F : 0.08F);
        }
        this.entityData.set(MODE, 1);
        playSound(ModSounds.get("shield.break"), 1.6F, 1F);
        if (level() instanceof ServerLevel s) s.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState()), getX(), getY() + 1, getZ(), 30, 0.4, 0.5, 0.4, 0.1);
        return amount * 0.3F;
    }

    public int windup() {
        return this.entityData.get(WINDUP);
    }

    public int move() {
        return this.entityData.get(MOVE);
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
            if (z.position().distanceTo(at) < radius && z.kind != ZombieType.MIMIC) z.wake();
        Guard.hear(level, at, radius);
    }

    private void listen() {
        Player p = level().getNearestPlayer(this, 12);
        if (p == null || p.isCreative() || p.isSpectator()) return;
        double hearing = (Sets.wears(p, GearItems.Armor.HUNTER) ? 0.5 : 1) * (p.isCrouching() ? 2.2 : p.isSprinting() ? 11 : 6);
        if (kind == ZombieType.MIMIC) hearing = 0; // waits for a hand on the lid
        if (kind == ZombieType.CRAWLER && mode() == 1) hearing = Math.hypot(p.getX() - getX(), p.getZ() - getZ()) < 3.5 ? 99 : 0;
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
        double[] hp = {1.15, 1.6, 2.4, 3.5};
        double[] dmg = {1.05, 1.3, 1.7, 2.3};
        double hard = level() instanceof ServerLevel s ? WorldData.get(s).healthFactor() : 1;
        if (kind.boss()) this.damageDivisor = (float) (kind.toughness() * (players > 1 ? 1.7 : 1) * hard);
        else this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1000, kind.health * hp[tier - 1] * hard));
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage * (kind.boss() ? 1 + (tier - 1) * 0.15 : dmg[tier - 1]));
        if (waveMob && level() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            if (d.coreLevel >= 7) { // the fifth tier
                if (!kind.boss()) getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1000, getAttributeBaseValue(Attributes.MAX_HEALTH) * 1.35));
                getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 1.2);
            }
            if (d.nightNo > 20) { // never stops growing
                double f = Brood.health(d.nightNo), h = getAttributeBaseValue(Attributes.MAX_HEALTH) * f;
                if (kind.boss()) damageDivisor *= (float) (1 + (f - 1) * 0.6);
                else {
                    getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1000, h));
                    if (h > 1000) damageDivisor *= (float) (h / 1000);
                }
                getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * Brood.damage(d.nightNo));
            }
            if (WaveManager.omen(d, d.nightNo) == 1 && !kind.giant()) getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed * 1.15);
        }
        if (waveMob) this.setPersistenceRequired();
        this.setHealth(this.getMaxHealth());
    }

    private boolean elite;
    /** How deep under the city this one sleeps, 0 above ground. */
    private int floor;

    /** The leader of a round or of a treasure room: three times the life, a bar of its own, better loot. */
    void crown(Component name) {
        elite = true;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1000, getAttributeBaseValue(Attributes.MAX_HEALTH) * 3));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 1.25);
        setHealth(getMaxHealth());
        setPersistenceRequired();
        setGlowingTag(true);
        title(name);
    }

    boolean elite() {
        return elite;
    }

    void title(Component name) {
        setCustomName(name);
        bossBar.setName(name);
    }

    /** What the notebook says about each leader. */
    private float weakness(DamageSource source, LivingEntity attacker) {
        GunType g = attacker.getMainHandItem().getItem() instanceof GunItem i ? i.gun : null;
        boolean fire = source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE), blast = source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION);
        return switch (kind) {
            case PATIENT_ZERO -> g == GunType.PUMP || g == GunType.BREAKER || g == GunType.ARC ? 1.8F : 1F;
            case SIREN -> g == GunType.K45 || g == GunType.BOLT ? 2F : 1F;
            case COLOSSUS -> {
                boolean behind = Vec3.directionFromRotation(0, yBodyRot).dot(attacker.position().subtract(position()).normalize()) < -0.3;
                yield (blast || g == GunType.LR7 || g == GunType.B50 || g == GunType.ARC || g == GunType.VOID ? 1.8F : 1F) * (behind ? 1.6F : 1F);
            }
            case BROODMOTHER -> fire || g == GunType.SALAMANDER || g == GunType.SOUL ? 2F : 1F;
            case MAD_DOCTOR, SWARM_MOTHER -> fire || g == GunType.SALAMANDER || g == GunType.SOUL || g == GunType.DRAGON ? 1.4F : 1F;
            case STEEL_GENERAL -> g == GunType.ARC || g == GunType.THUNDER || g == GunType.MAGNET || g == GunType.LASER ? 1.6F : 1F;
            case ICE_QUEEN -> fire || g == GunType.SALAMANDER || g == GunType.SOUL || g == GunType.DRAGON ? 1.7F : 1F;
            case FURNACE -> g == GunType.CRYO ? 2F : 1F;
            case CURATOR -> fire || g == GunType.LASER ? 1.5F : 1F;
            case GOLD_KEEPER -> g == GunType.MAGNET || g == GunType.ACID || blast ? 1.5F : 1F;
            case BLOOD_COUNT -> fire || attacker.getMainHandItem().getItem() instanceof Loot9.Sword ? 1.6F : 1F;
            default -> 1F;
        };
    }

    /** Bosses of the story are fought without a base full of turrets. */
    void soften(float health, float damage) {
        damageDivisor *= health;
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * damage);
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
        applyTier(Math.max(floor, WaveManager.areaTier(level.getLevel(), this.blockPosition())), false, 1);
        return result;
    }

    // ---------------------------------------------------------------- behaviour

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount == 3 && asleep()) {
            disguise((ServerLevel) level());
            if (isRemoved()) return;
        }
        if (!level().isClientSide && kind == ZombieType.WATCHER && tickCount % 2 == 0 && !asleep()) statue();
        if (!level().isClientSide && kind.boss() && tickCount % 10 == 0) bossBar.setVisible(!asleep());
        if (!level().isClientSide && asleep() && (tickCount + getId()) % 10 == 0) listen();
        if (!level().isClientSide && !kind.giant() && (kind == ZombieType.SWARMER || wave && tickCount % 5 == 0)) {
            boolean climb = this.horizontalCollision && (getTarget() != null || wave) && (kind == ZombieType.SWARMER || piling());
            if (climb && tickCount % 14 == 0) playSound(ModSounds.get("swarmer.climb"), 0.7F, getVoicePitch());
            this.entityData.set(CLIMBING, climb);
        }
    }

    @Override
    public boolean onClimbable() {
        return climbing() || super.onClimbable();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (burrow > 0) {
            dig(level);
            return;
        }
        if (finale > 0) {
            finish(level);
            return;
        }
        if (kind == ZombieType.GOLDEN) {
            Golden.live(this, level);
            return;
        }
        if (kind.boss()) bossTick(level);
        else if (elite) bossBar.setProgress(getHealth() / getMaxHealth());
        if (kind.giant()) lumber(level);
        else if (wave && tickCount % 200 == 0) checkStuck(level);
        if (kind == ZombieType.STALKER && tickCount % 5 == 0) { // seen only when it is almost there
            LivingEntity t = getTarget();
            boolean hide = t != null && distanceTo(t) > 6.5 && hurtTime == 0 && !hasEffect(MobEffects.GLOWING);
            if (hide != isInvisible()) setInvisible(hide);
        }
        if (kind == ZombieType.CRAWLER) ceiling(level);
        if (has(ZombieType.HEALER) && tickCount % 60 == 0) {
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(10), z -> z != this && z.isAlive() && z.getHealth() < z.getMaxHealth() && !z.kind.boss())) {
                z.heal(14F + tier * 4);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, z.getX(), z.getY() + 1.3, z.getZ(), 5, 0.3, 0.6, 0.3, 0);
            }
        }
        if (kind == ZombieType.MAGMA_BRUTE && getTarget() != null && tickCount % 50 == 0) Zones.fire(level, position(), 1.3, 70, null);
        if (tickCount % 20 == 0 && (wave || getTarget() != null)) Siege.attackAhead(this, level);
        if (wave) think(level);
        special(level);
    }

    /** World War Z style: enough bodies against a wall and the ones behind climb over them. */
    private boolean piling() {
        BlockPos goal = goalPos();
        if (goal == null || goal.getY() < getY() + 1.5) return false;
        return level().getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(1.2, 1.5, 1.2), z -> z != this && z.isAlive()).size() >= (level() instanceof ServerLevel s && night(s) >= 12 ? 2 : 3);
    }

    /** Wave zombies that get nowhere for half a minute rejoin the horde. */
    private void checkStuck(ServerLevel level) {
        BlockPos core = WorldData.get(level).core;
        boolean still = position().distanceTo(checkpoint) < 3;
        checkpoint = position();
        if (core == null || getTarget() != null || !still || blockPosition().distSqr(core) < 100) {
            stuck = 0;
            return;
        }
        if (++stuck < 3) return;
        stuck = 0;
        BlockPos p = WaveManager.ring(level, WorldData.get(level));
        if (p != null) moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
    }

    private void bossTick(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        bossBar.setProgress(share);
        if (kind.lord()) lordTick(level);
        int now = share > 0.66F ? 0 : share > 0.33F ? 1 : 2;
        if (now > phase) {
            phase = now;
            cooldown = Math.min(cooldown, 20);
            if (kind == ZombieType.SWARM_MOTHER) guardMother(level);
            playSound(ModSounds.get(kind == ZombieType.OMEGA ? "omega.roar" : kind.id + ".ambient"), 5F, 0.9F);
            bossBar.setColor(now == 1 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE);
            if (kind != ZombieType.OMEGA && kind != ZombieType.BUTCHER) addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20000, now - 1));
        }
        if (kind == ZombieType.OMEGA && phase > 0 && windup() == 0 && --summon <= 0) {
            summon = phase == 1 ? 500 : 380;
            move(2, 30);
        }
    }

    /** Straight, unstoppable walk of the two largest bosses. */
    private void lumber(ServerLevel level) {
        LivingEntity t = getTarget();
        BlockPos core = wave ? WorldData.get(level).core : null;
        Vec3 goal = t != null && (core == null || distanceToSqr(t) < 26 * 26) ? t.position() : core != null ? Vec3.atBottomCenterOf(core) : t != null ? t.position() : null;
        if (goal == null) return;
        Vec3 way = new Vec3(goal.x - getX(), 0, goal.z - getZ());
        double reach = getBbWidth() / 2 + 1.2;
        float yaw = (float) (net.minecraft.util.Mth.atan2(way.z, way.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90F;
        setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), yaw, 4F));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        boolean busy = windup() > 0;
        if (!busy && way.length() > reach) {
            Vec3 v = way.normalize().scale(kind == ZombieType.OMEGA ? 0.15 + phase * 0.03 : 0.17 + phase * 0.03);
            setDeltaMovement(v.x, getDeltaMovement().y, v.z);
            if (tickCount % (kind == ZombieType.OMEGA ? 26 : 16) == 0) playSound(ModSounds.get(kind == ZombieType.OMEGA ? "omega.stomp" : "step.heavy"), kind == ZombieType.OMEGA ? 3F : 2F, 0.8F + random.nextFloat() * 0.2F);
        }
        if (tickCount % 5 == 0 && (horizontalCollision || way.length() <= reach + 1)) Siege.plough(this, level, way.normalize());
    }

    private void special(ServerLevel level) {
        LivingEntity target = getTarget();
        int w = windup();
        if (w > 0) {
            this.entityData.set(WINDUP, w - 1);
            this.getNavigation().stop();
            if (target != null && !kind.giant()) this.getLookControl().setLookAt(target, 30F, 30F);
            if (kind == ZombieType.OMEGA && move() == 3 && w % 4 == 0) {
                Vec3 c = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(2.2)).add(0, 7.6, 0);
                level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 12, 0.7, 0.8, 0.7, 0.05);
            }
            if (w == 1) release(level, target);
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (kind.boss() && kind != ZombieType.BUTCHER) {
            bossMove(target);
            return;
        }
        if (target == null || !target.isAlive() || !hasLineOfSight(target)) return;
        double d = distanceTo(target);
        switch (act()) {
            case CRAWLER -> {
                if (mode() != 0 || !onGround() || d > 18 || d < 3 || !hang((ServerLevel) level())) cooldown = 6;
            }
            case THIEF -> {
                if (armed() && d < 26) begin(16, 26);
                else cooldown = 20;
            }
            case SCREAMER -> {
                if (d < 24) begin(80, 400);
            }
            case SPITTER -> {
                if (d > 4 && d < 20) begin(20, 100);
            }
            case SMASHER, MAGMA_BRUTE -> {
                if (d > 4 && d < 16) begin(20, 160);
            }
            case SOUL_WRAITH -> {
                if (d < 20) begin(22, 70);
            }
            case WARPER -> {
                if (d < 18) begin(28, 150);
            }
            case VOIDLING -> {
                if (d > 5 && d < 24) blink((ServerLevel) level(), target, 100);
                else cooldown = 20;
            }
            case BUTCHER -> {
                if (d > 5 && d < 15) begin(20, 140);
            }
            default -> cooldown = 20;
        }
    }

    private void move(int id, int ticks) {
        this.entityData.set(MOVE, id);
        begin(ticks, cooldown);
        if (kind == ZombieType.OMEGA && id == 3 && level() instanceof ServerLevel s && Story.tier() > 0) Story.music(s, position(), 6F);
        if (kind == ZombieType.OMEGA) playSound(ModSounds.get(id == 3 ? "omega.roar" : "omega.attack"), id == 3 ? 7F : 4F, 1F);
        else playSound(ModSounds.get(kind == ZombieType.SIREN ? "siren.wail" : kind.id + ".attack"), 2.5F, 1F);
    }

    private void bossMove(@Nullable LivingEntity target) {
        boolean seen = target != null && target.isAlive() && hasLineOfSight(target);
        double d = seen ? distanceTo(target) : 99;
        switch (kind) {
            case BROODMOTHER -> {
                if (!seen && !wave) return;
                cooldown = 190 - phase * 40;
                move(d > 6 && d < 22 && random.nextBoolean() ? 1 : 0, 25);
            }
            case MAD_DOCTOR -> {
                if (!seen || d > 34) return;
                cooldown = 72 - phase * 15;
                int m = getHealth() < getMaxHealth() * 0.7F && random.nextInt(4) == 0 ? 3 : random.nextInt(5) == 0 ? 2 : random.nextInt(2);
                move(m, m == 0 ? 16 : m == 1 ? 22 : 34);
            }
            case STEEL_GENERAL -> {
                if (!seen || d > 44 || volley > 0) return;
                cooldown = 85 - phase * 16;
                int m = brace <= 0 && random.nextInt(5) == 0 ? 4 : random.nextInt(6) == 0 ? 2 : d < 8 ? 0 : random.nextBoolean() ? 1 : 3;
                move(m, m == 0 ? 18 : 26);
            }
            case ICE_QUEEN -> {
                if (!seen && random.nextInt(3) > 0 || target == null || d > 40 && seen) return;
                cooldown = 80 - phase * 16;
                int m = !seen ? 0 : random.nextInt(6) == 0 ? 2 : phase > 0 && random.nextInt(4) == 0 ? 3 : random.nextInt(3) == 0 ? 4 : d > 6 && random.nextBoolean() ? 0 : 1;
                move(m, m == 3 ? 55 : m == 0 ? 14 : 24);
            }
            case FURNACE -> {
                if (!seen || d > 44 || volley > 0) return;
                cooldown = 85 - phase * 16;
                int m = random.nextInt(6) == 0 ? 2 : random.nextInt(3) == 0 ? 4 : d < 7 && random.nextBoolean() ? 0 : d < 13 ? 3 : 1;
                move(m, m == 0 ? 18 : 26);
            }
            case CURATOR, GOLD_KEEPER, BLOOD_COUNT -> {
                if (target == null || !target.isAlive() || d > 48 && seen) return;
                cooldown = (kind == ZombieType.GOLD_KEEPER ? 82 : 70) - phase * 14;
                int m = !seen ? kind == ZombieType.GOLD_KEEPER ? 1 : 0 : random.nextInt(6) == 0 ? 2 : phase > 0 && random.nextInt(4) == 0 ? 3 : d < 8 && random.nextBoolean() ? 4 : random.nextInt(2);
                move(m, m == 0 ? 14 : m == 3 ? 36 : 22);
            }
            case SWARM_MOTHER -> {
                if (target == null || !target.isAlive() || d > 48 && seen) return;
                cooldown = 78 - phase * 14;
                int m = !seen ? 1 : random.nextInt(5) == 0 ? 2 : phase > 0 && random.nextInt(5) == 0 ? 3 : phase > 0 && d > 7 && random.nextInt(4) == 0 ? 4 : d < 9 ? 0 : 1;
                move(m, m == 0 ? 18 : m == 3 ? 44 : 26);
            }
            case DEEP_KING -> {
                if (target == null || !target.isAlive() || d > 48 && seen) return;
                cooldown = 90 - phase * 20;
                int m = !seen ? 3 : random.nextInt(6) == 0 ? 2 : d < 7 ? 0 : random.nextInt(3) == 0 ? 3 : 1;
                move(m, m == 0 ? 18 : 28);
            }
            case ASH_KING, VOID_QUEEN -> {
                if (!seen || d > 40) return;
                cooldown = 85 - phase * 18;
                int m = random.nextInt(5) == 0 ? 2 : d < 8 ? 0 : kind == ZombieType.VOID_QUEEN && random.nextBoolean() ? 0 : 1;
                move(m, m == 0 ? 18 : 26);
            }
            case SIREN -> {
                if (d > 26) return;
                cooldown = 230 - phase * 45;
                move(0, 50);
            }
            case PATIENT_ZERO -> {
                if (!seen || d > 22) return;
                boolean call = phase > 0 && random.nextInt(4) == 0;
                cooldown = call ? 120 : 70 - phase * 15;
                move(call ? 1 : 0, call ? 30 : 12);
            }
            case COLOSSUS -> {
                if (d < 9) {
                    cooldown = 80;
                    move(0, 18);
                } else if (d < 44) {
                    cooldown = 110 - phase * 25;
                    move(1, 25);
                }
            }
            case OMEGA -> {
                if (phase == 2 && random.nextInt(3) == 0) {
                    cooldown = 220;
                    move(3, 80);
                } else if (d < 13) {
                    cooldown = 80 - phase * 12;
                    move(0, 22);
                } else if (d < 60) {
                    cooldown = 120 - phase * 25;
                    move(1, 28);
                }
            }
            default -> {
            }
        }
    }

    private void begin(int ticks, int nextCooldown) {
        this.entityData.set(WINDUP, ticks);
        this.cooldown = nextCooldown;
        if (kind == ZombieType.SMASHER || kind == ZombieType.MAGMA_BRUTE) playSound(ModSounds.get("smasher.charge"), 1.6F, 1F);
        if (kind == ZombieType.BUTCHER) playSound(ModSounds.get(random.nextInt(3) == 0 ? "butcher.roar" : "butcher.hook"), 2F, 1F);
        if (kind == ZombieType.SOUL_WRAITH || kind == ZombieType.WARPER) playSound(ModSounds.get(kind.id + ".attack"), 1.4F, 0.8F);
        if (kind == ZombieType.SCREAMER) playSound(ModSounds.get("screamer.inhale"), 1.6F, 1F);
    }

    private void release(ServerLevel level, @Nullable LivingEntity target) {
        switch (act()) {
            case THIEF -> {
                if (target == null || !(getMainHandItem().getItem() instanceof GunItem g) || !hasLineOfSight(target)) return;
                Vec3 to = target.getBoundingBox().getCenter().add((random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.8);
                Net.beam(level, -1, getEyePosition().add(0, -0.3, 0), java.util.List.of(to), 0xFF8A5A, 0.03F);
                playSound(ModSounds.get(GunItem.voice(g.gun)), 1.4F, 0.9F);
                if (random.nextInt(100) < 70) target.hurt(damageSources().mobAttack(this), 4F + tier * 1.5F);
            }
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
            case SOUL_WRAITH -> {
                if (target == null || !hasLineOfSight(target)) return;
                Net.beam(level, getId(), getEyePosition(), java.util.List.of(target.getBoundingBox().getCenter()), 0x54F0E8, 0.09F);
                if (target.hurt(damageSources().indirectMagic(this, this), 6F + tier)) heal(10F);
                playSound(ModSounds.get("tesla.zap"), 1.2F, 0.6F);
            }
            case WARPER -> {
                if (target == null || !hasLineOfSight(target)) return;
                target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 34, 2));
                Net.burst(level, target.position().add(0, 1, 0), 1, 0xC070FF, 1.6F);
                playSound(ModSounds.get("tesla.zap"), 1.2F, 0.5F);
            }
            case SMASHER, MAGMA_BRUTE -> {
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
            default -> bossRelease(level, target);
        }
    }

    /** Steps through nothing and comes out next to the prey. */
    private boolean blink(ServerLevel level, LivingEntity target, int next) {
        cooldown = next;
        Vec3 was = position();
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 2.5 + random.nextDouble() * 2;
            if (!randomTeleport(target.getX() + Math.cos(a) * r, target.getY(), target.getZ() + Math.sin(a) * r, false)) continue;
            Net.burst(level, was.add(0, 1, 0), 1, 0xB060FF, 1.2F);
            Net.burst(level, position().add(0, 1, 0), 1, 0xE0A0FF, 1.2F);
            playSound(net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, 1F, 0.7F);
            return true;
        }
        return false;
    }

    private void bossRelease(ServerLevel level, @Nullable LivingEntity target) {
        switch (kind) {
            case ASH_KING -> {
                if (move() == 0) {
                    stomp(level, 9, 13F);
                    for (int i = 0; i < 10; i++) {
                        double a = i * Math.PI / 5;
                        Zones.fire(level, position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5), 1.6, 120, null);
                    }
                } else if (move() == 1 && target != null) for (int i = 0; i < 2 + phase; i++) Thrown.boulder(level, this, target, true, i);
                else hatch(level, 3 + phase, ZombieType.CHARRED, 7);
            }
            case MAD_DOCTOR -> {
                if (move() == 0) { // a syringe for everyone he sees
                    for (ServerPlayer p : near(level, 32)) {
                        if (!hasLineOfSight(p)) continue;
                        Net.beam(level, getId(), getEyePosition().add(0, -0.8, 0), java.util.List.of(p.getBoundingBox().getCenter()), 0x9CFF60, 0.05F);
                        p.hurt(damageSources().mobAttack(this), 9F + phase * 2);
                        p.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
                        Infection.roll(p, 1F);
                    }
                } else if (move() == 1) rain(level, Lairs.BLOOD, 3 + phase, 2.6, 13F);
                else if (move() == 2) {
                    for (int i = 0; i < 2 + phase; i++) {
                        HordeZombie z = mate(level, ZombieType.RUNNER);
                        if (z != null) z.sew(new ZombieType[]{ZombieType.TOXIC, ZombieType.CHARRED, ZombieType.FROZEN}[random.nextInt(3)]);
                    }
                } else {
                    int n = 0;
                    for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(16), z -> z != this && z.isAlive() && !z.kind.boss())) {
                        if (n++ >= 4) break;
                        Net.beam(level, -1, z.getBoundingBox().getCenter(), java.util.List.of(getBoundingBox().getCenter()), 0xFF2038, 0.1F);
                        z.hurt(damageSources().magic(), 9999F);
                        heal(getMaxHealth() * 0.03F);
                    }
                }
            }
            case STEEL_GENERAL -> {
                if (move() == 0) stomp(level, 9, 14F);
                else if (move() == 1 && target != null) for (int i = 0; i < 2 + phase; i++) Thrown.boulder(level, this, target, true, i);
                else if (move() == 2) hatch(level, 2 + phase, ZombieType.ARMORED, 7);
                else if (move() == 3) volley = 30 + phase * 12;
                else {
                    brace = 120;
                    playSound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, 3F, 0.5F);
                    Net.burst(level, position().add(0, 2.2, 0), 1, 0xB8C4D0, 3F);
                }
            }
            case ICE_QUEEN -> {
                if (move() == 0 && target != null) {
                    blink(level, target, 45);
                    if (distanceTo(target) < 6) doHurtTarget(target);
                } else if (move() == 1) {
                    for (ServerPlayer p : near(level, 32)) {
                        if (!hasLineOfSight(p)) continue;
                        Net.beam(level, getId(), getEyePosition(), java.util.List.of(p.getBoundingBox().getCenter()), 0x9FE4FF, 0.14F);
                        p.hurt(damageSources().indirectMagic(this, this), 9F + phase * 2);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                        p.setTicksFrozen(260);
                    }
                    playSound(net.minecraft.sounds.SoundEvents.GLASS_BREAK, 3F, 0.6F);
                } else if (move() == 2) hatch(level, 3 + phase, ZombieType.FROZEN, 7);
                else if (move() == 3) { // only a pillar helps
                    for (ServerPlayer p : near(level, 34)) {
                        level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 60, 1.5, 1.5, 1.5, 0.2);
                        if (!hasLineOfSight(p)) continue;
                        p.hurt(damageSources().indirectMagic(this, this), 18F + phase * 3);
                        p.setTicksFrozen(400);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                    }
                    Net.burst(level, position().add(0, 2, 0), 1, 0xE8FBFF, 16F);
                    playSound(ModSounds.get("ice.break"), 5F, 0.5F);
                } else rain(level, Lairs.ICE, 4 + phase * 2, 2.4, 13F);
            }
            case FURNACE -> {
                if (move() == 0) {
                    stomp(level, 9, 14F);
                    for (int i = 0; i < 10; i++) {
                        double a = i * Math.PI / 5;
                        Zones.fire(level, position().add(Math.cos(a) * 5.5, 0, Math.sin(a) * 5.5), 1.6, 100, null);
                    }
                } else if (move() == 1 && target != null) for (int i = 0; i < 2 + phase; i++) Thrown.boulder(level, this, target, true, i);
                else if (move() == 2) hatch(level, 3 + phase, ZombieType.CHARRED, 7);
                else if (move() == 3) volley = 40 + phase * 10;
                else rain(level, Lairs.FIRE, 5 + phase * 3, 2.7, 14F);
            }
            case CURATOR -> {
                if (move() == 0 && target != null) { // out of the dark, always from behind
                    blink(level, target, 40);
                    if (distanceTo(target) < 6) doHurtTarget(target);
                } else if (move() == 1) rain(level, Lairs.ID.length - 3, 5 + phase * 3, 2.5, 17F);
                else if (move() == 2) hatch(level, 2 + phase, ZombieType.WATCHER, 8);
                else if (move() == 3) for (ServerPlayer p : near(level, 40)) { // the lights go out
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0));
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0));
                    cooldown = 18;
                } else {
                    for (int i = 0; i < 3; i++) Lairs.strike(level, position().add(Vec3.directionFromRotation(0, yBodyRot).scale(3 + i * 3.4)), 2.6, 19F, 5, 8 + i * 6, this);
                }
            }
            case GOLD_KEEPER -> {
                if (move() == 0) {
                    stomp(level, 10, 17F);
                    for (int i = 0; i < 8 + phase * 3; i++) {
                        double a = i * Math.PI * 2 / (8 + phase * 3);
                        Lairs.strike(level, position().add(Math.cos(a) * 7.5, 0, Math.sin(a) * 7.5), 2.2, 16F, 6, 14, this);
                    }
                } else if (move() == 1 && target != null) for (int i = 0; i < 3 + phase; i++) Thrown.boulder(level, this, target, true, i);
                else if (move() == 2) hatch(level, 2 + phase, ZombieType.ARMORED, 7);
                else if (move() == 3) {
                    brace = 140;
                    playSound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, 3F, 0.5F);
                    Net.burst(level, position().add(0, 2.4, 0), 1, 0xFFD040, 4F);
                } else rain(level, 6, 4 + phase * 3, 2.8, 18F);
            }
            case BLOOD_COUNT -> {
                if (move() == 0 && target != null) {
                    blink(level, target, 34);
                    if (distanceTo(target) < 6 && doHurtTarget(target)) heal(getMaxHealth() * 0.008F);
                } else if (move() == 1) rain(level, 7, 5 + phase * 3, 2.5, 17F);
                else if (move() == 2) {
                    hatch(level, 2 + phase, ZombieType.STALKER, 7);
                    hatch(level, 1 + phase, ZombieType.CRAWLER, 6);
                } else { // drinks from everyone it can see
                    int n = 0;
                    for (ServerPlayer p : near(level, move() == 3 ? 30 : 11)) {
                        if (!hasLineOfSight(p)) continue;
                        Net.beam(level, getId(), getEyePosition().add(0, -0.6, 0), java.util.List.of(p.getBoundingBox().getCenter()), 0xFF1030, 0.14F);
                        p.hurt(damageSources().indirectMagic(this, this), 12F + phase * 3);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                        n++;
                    }
                    if (n > 0) heal(getMaxHealth() * 0.012F * n);
                    playSound(net.minecraft.sounds.SoundEvents.GENERIC_DRINK, 3F, 0.5F);
                }
            }
            case SWARM_MOTHER -> {
                if (move() == 0) stomp(level, 10, 15F);
                else if (move() == 1) rain(level, Lairs.HIVE, 4 + phase * 3, 2.7, 15F);
                else if (move() == 2) {
                    hatch(level, 3 + phase, ZombieType.SWARMER, 7);
                    hatch(level, 1 + phase, ZombieType.SPLITTER, 7);
                } else if (move() == 3) for (ServerPlayer p : near(level, 36)) {
                    Infection.roll(p, 4F);
                    p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0));
                    p.hurt(damageSources().sonicBoom(this), 7F);
                } else {
                    for (ServerPlayer p : near(level, 30)) {
                        Vec3 v = position().subtract(p.position());
                        double far = Math.max(1, v.horizontalDistance());
                        p.setDeltaMovement(v.x / far * Math.min(2.4, far * 0.16), 0.42, v.z / far * Math.min(2.4, far * 0.16));
                        p.hurtMarked = true;
                        Net.beam(level, getId(), getEyePosition().add(0, -1, 0), java.util.List.of(p.getBoundingBox().getCenter()), 0xC040FF, 0.12F);
                    }
                    cooldown = 14; // and then the foot
                }
            }
            case DEEP_KING -> {
                if (move() == 0) {
                    stomp(level, 9, 12F);
                    for (ServerPlayer p : level.players()) if (distanceTo(p) < 16 && !p.isSpectator() && !p.isCreative()) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0));
                } else if (move() == 1 && target != null) { // the floor opens under the prey
                    Undercity.hole(level, target.position().add(0, 0.8, 0), 0F, this);
                    playSound(ModSounds.get("tesla.zap"), 3F, 0.4F);
                } else if (move() == 3 && target != null) {
                    blink(level, target, 60);
                    if (distanceTo(target) < 6) doHurtTarget(target);
                } else hatch(level, 3 + phase * 2, ZombieType.STALKER, 7);
            }
            case VOID_QUEEN -> {
                if (move() == 0 && target != null) {
                    blink(level, target, 50);
                    if (distanceTo(target) < 6) doHurtTarget(target);
                } else if (move() == 1) {
                    for (ServerPlayer p : level.players()) {
                        if (p.isSpectator() || p.isCreative() || distanceTo(p) > 30 || !hasLineOfSight(p)) continue;
                        Net.beam(level, getId(), getEyePosition(), java.util.List.of(p.getBoundingBox().getCenter()), 0xD890FF, 0.16F);
                        p.hurt(damageSources().indirectMagic(this, this), 9F + phase * 2);
                        p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 2));
                    }
                    playSound(ModSounds.get("tesla.zap"), 3F, 0.45F);
                } else hatch(level, 3 + phase, ZombieType.VOIDLING, 7);
            }
            case BROODMOTHER -> {
                if (move() == 1 && target != null) {
                    Vec3 to = target.position();
                    AreaEffectCloud cloud = new AreaEffectCloud(level, to.x, to.y, to.z);
                    cloud.setOwner(this);
                    cloud.setRadius(3.2F);
                    cloud.setDuration(160);
                    cloud.setWaitTime(8);
                    cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                    level.addFreshEntity(cloud);
                    playSound(ModSounds.get("spitter.spit"), 2F, 0.7F);
                    return;
                }
                hatch(level, 4 + phase, ZombieType.SWARMER, 1.5);
                level.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + 1.6, getZ(), 40, 0.9, 0.6, 0.9, 0.1);
            }
            case SIREN -> {
                level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getEyeY(), getZ(), 1, 0, 0, 0, 0);
                for (ServerPlayer p : level.players()) {
                    if (p.isSpectator() || p.isCreative() || distanceTo(p) > 24 || !hasLineOfSight(p)) continue;
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                    p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                    p.hurt(damageSources().sonicBoom(this), 6F);
                }
                for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(24), LivingEntity::isAlive)) {
                    z.wake();
                    if (z != this) z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 1));
                }
            }
            case PATIENT_ZERO -> {
                if (move() == 1) {
                    hatch(level, 4 + phase, ZombieType.RUNNER, 10);
                    return;
                }
                if (target == null) return;
                Vec3 v = target.position().subtract(position());
                double far = Math.max(1, v.horizontalDistance());
                setDeltaMovement(v.x / far * Math.min(2.2, far * 0.22), 0.36, v.z / far * Math.min(2.2, far * 0.22));
                level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 25, 0.3, 0.8, 0.3, 0.02);
            }
            case COLOSSUS, OMEGA -> {
                boolean omega = kind == ZombieType.OMEGA;
                if (move() == 0) stomp(level, omega ? 13 : 7.5, omega ? 16F : 11F);
                else if (move() == 1 && target != null) {
                    for (int i = 0; i < (omega ? 1 + phase : 1); i++) Thrown.boulder(level, this, target, omega, i);
                } else if (move() == 2) hatch(level, 5 + phase * 2, ZombieType.SWARMER, 7);
                else if (move() == 3) {
                    for (ServerPlayer p : level.players()) {
                        if (p.isSpectator() || p.isCreative() || distanceTo(p) > 45) continue;
                        Infection.roll(p, 5F);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0));
                    }
                }
            }
            default -> {
            }
        }
    }

    private java.util.List<ServerPlayer> near(ServerLevel level, double r) {
        java.util.List<ServerPlayer> out = new java.util.ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative() && distanceTo(p) < r) out.add(p);
        return out;
    }

    /** One circle under every player and some more around them. */
    private void rain(ServerLevel level, int k, int more, double r, float damage) {
        java.util.List<ServerPlayer> l = near(level, 40);
        for (ServerPlayer p : l) {
            Lairs.strike(level, p.position(), r, damage, k, 26, this);
            for (int i = 0; i < more; i++) Lairs.strike(level, p.position().add(random.nextGaussian() * 6, 0, random.nextGaussian() * 6), r, damage, k, 26 + i * 4, this);
        }
    }

    @Nullable
    private HordeZombie mate(ServerLevel level, ZombieType type) {
        if (level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(48), LivingEntity::isAlive).size() > 26) return null;
        double a = random.nextDouble() * Math.PI * 2;
        HordeZombie z = WaveManager.spawn(level, type, Lairs.ground(level, BlockPos.containing(getX() + Math.cos(a) * 6, getY() + 0.5, getZ() + Math.sin(a) * 6)), tier, false);
        if (z != null) z.setTarget(getTarget());
        return z;
    }

    /** Ticks of steady fire or of fire breath that are left, ticks behind the shield, and the guards of the mother. */
    private int volley, brace;
    private final java.util.List<java.util.UUID> brood = new java.util.ArrayList<>();

    private void lordTick(ServerLevel level) {
        if (brace > 0 && --brace % 5 == 0) {
            Vec3 c = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(1.8));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 2.2, c.z, 10, 0.8, 1.2, 0.8, 0.02);
        }
        LivingEntity t = getTarget();
        if (volley > 0 && --volley >= 0 && t != null && t.isAlive()) {
            getNavigation().stop();
            getLookControl().setLookAt(t, 20F, 20F);
            if (kind == ZombieType.STEEL_GENERAL && volley % 3 == 0 && hasLineOfSight(t)) {
                Vec3 to = t.getBoundingBox().getCenter().add(random.nextGaussian() * 0.5, random.nextGaussian() * 0.4, random.nextGaussian() * 0.5);
                Net.beam(level, -1, getEyePosition().add(0, -1.2, 0), java.util.List.of(to), 0xFFC060, 0.04F);
                playSound(ModSounds.get("gun.battle"), 1.6F, 0.8F);
                if (random.nextInt(100) < 62) {
                    t.invulnerableTime = 0;
                    t.hurt(damageSources().mobAttack(this), 3.2F + phase * 0.6F);
                }
            } else if (kind == ZombieType.FURNACE) {
                Vec3 look = t.position().add(0, 1, 0).subtract(getEyePosition()).normalize(), from = getEyePosition().add(0, -0.6, 0);
                for (int i = 1; i < 12; i++) level.sendParticles(ParticleTypes.FLAME, from.x + look.x * i, from.y + look.y * i, from.z + look.z * i, 3, i * 0.09, i * 0.09, i * 0.09, 0.02);
                if (volley % 5 == 0) {
                    playSound(ModSounds.get("fire.loop"), 2F, 0.7F);
                    for (ServerPlayer p : near(level, 13)) if (hasLineOfSight(p) && p.getEyePosition().subtract(from).normalize().dot(look) > 0.88) {
                        p.setSecondsOnFire(4);
                        p.hurt(damageSources().mobAttack(this), 5F + phase);
                    }
                }
            }
        }
        if (kind == ZombieType.ICE_QUEEN && windup() > 0 && move() == 3 && windup() % 3 == 0) level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 2, getZ(), 40, 6, 2, 6, 0.1);
        if (!brood.isEmpty()) {
            brood.removeIf(u -> !(level.getEntity(u) instanceof HordeZombie z) || !z.isAlive());
            if (tickCount % 6 == 0) level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY() + 2.6, getZ(), 24, 1.4, 1.8, 1.4, 0.02);
            if (brood.isEmpty()) {
                playSound(ModSounds.get("shield.break"), 4F, 0.6F);
                for (ServerPlayer p : near(level, 50)) p.sendSystemMessage(Component.translatable("msg.deadhorizon.brood_dead").withStyle(net.minecraft.ChatFormatting.GREEN));
            }
        }
    }

    /** At two thirds and at one third of her life the mother hides behind three guards. */
    private void guardMother(ServerLevel level) {
        for (int i = 0; i < 3; i++) {
            HordeZombie z = mate(level, i == 0 ? ZombieType.SMASHER : i == 1 ? ZombieType.STALKER : ZombieType.ARMORED);
            if (z == null) continue;
            z.crown(Component.translatable("msg.deadhorizon.brood"));
            brood.add(z.getUUID());
        }
        if (!brood.isEmpty()) for (ServerPlayer p : near(level, 50)) p.sendSystemMessage(Component.translatable("msg.deadhorizon.brood_up").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
    }

    private void stomp(ServerLevel level, double radius, float damage) {
        playSound(ModSounds.get("omega.stomp"), 5F, kind == ZombieType.OMEGA ? 0.9F : 1.15F);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24, r = radius * (0.4 + 0.6 * random.nextDouble());
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * r, getY() + 0.3, getZ() + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.02);
        }
        for (ServerPlayer p : level.players()) {
            double d = distanceTo(p);
            if (d > radius || p.isSpectator() || p.isCreative() || Math.abs(p.getY() - getY()) > 6) continue;
            if (p.onGround()) p.hurt(damageSources().mobAttack(this), damage * (float) (1.1 - d / radius * 0.6));
            Vec3 away = p.position().subtract(position()).normalize();
            p.setDeltaMovement(away.x * 0.9, 0.55, away.z * 0.9);
            p.hurtMarked = true;
        }
        Siege.blastWalls(level, blockPosition(), (int) (radius * 0.7), kind == ZombieType.OMEGA ? 220 : 130);
        BlockPos core = WorldData.get(level).core;
        if (wave && core != null && blockPosition().distSqr(core) < radius * radius) WaveManager.damageCore(level, kind == ZombieType.OMEGA ? 140 : 70);
    }

    /** Fresh zombies around a boss, limited so the game stays smooth. */
    private void hatch(ServerLevel level, int count, ZombieType type, double radius) {
        int near = level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(48), LivingEntity::isAlive).size();
        for (int i = 0; i < count && near + i < Config.MAX_ZOMBIES.get(); i++) {
            double a = random.nextDouble() * Math.PI * 2;
            BlockPos p = BlockPos.containing(getX() + Math.cos(a) * radius, getY(), getZ() + Math.sin(a) * radius);
            if (radius > 4) p = level.canSeeSky(blockPosition().above(net.minecraft.util.Mth.ceil(getBbHeight()))) ? WaveManager.floor(level, p) : Lairs.ground(level, p);
            WaveManager.spawn(level, type, p, tier, wave);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (finale > 0) return false;
        playSound(ModSounds.get(kind.id + ".attack"), 1F, getVoicePitch());
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer p) Infection.roll(p, kind.infection);
        if (hit && kind == ZombieType.THIEF && target instanceof ServerPlayer p) steal(p);
        if (hit && target instanceof LivingEntity e && graft() == ZombieType.CHARRED) e.setSecondsOnFire(4);
        if (hit && target instanceof LivingEntity e && graft() == ZombieType.FROZEN) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
        if (hit && target instanceof LivingEntity e) switch (kind) {
            case CHARRED, ASH_KING -> e.setSecondsOnFire(4);
            case FROZEN -> {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2));
                e.setTicksFrozen(260);
            }
            case VOIDLING, VOID_QUEEN -> e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
            case CHORUS_HUSK -> {
                if (random.nextInt(3) == 0) e.randomTeleport(e.getX() + random.nextInt(13) - 6, e.getY() + 1, e.getZ() + random.nextInt(13) - 6, true);
            }
            default -> {
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (finale > 0 || burrow > 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean head = headshot;
        if (!level().isClientSide) wake();
        if (!level().isClientSide && source.getEntity() instanceof LivingEntity attacker) {
            boolean eaten = Special.corroded(this);
            if (eaten) amount *= 1.35F;
            if (has(ZombieType.ARMORED) && !head && !eaten) amount *= 0.5F;
            amount = guard(source, attacker, amount, head);
            if (kind.boss() || elite) amount *= 1 + 0.1F * Ench.on(attacker.getMainHandItem(), Ench.HUNTER);
            amount *= weakness(source, attacker);
            boolean pair = attacker instanceof ServerPlayer p && together(p);
            if (pair) amount *= 1.25F;
            // the glowing chest of the last boss: always a good spot, wide open while it roars
            if (kind == ZombieType.OMEGA && hitHeight > 0.5F && hitHeight < 0.76F) amount *= windup() > 0 && move() == 3 ? 4F : 1.6F;
            hitHeight = 0.4F;
            if (!brood.isEmpty()) amount *= 0.08F;
            if (brace > 0 && Vec3.directionFromRotation(0, yBodyRot).dot(attacker.position().subtract(position()).normalize()) > -0.2) amount *= 0.2F;
            if (kind == ZombieType.SMASHER) {
                Vec3 toAttacker = attacker.position().subtract(position()).normalize();
                double facing = Vec3.directionFromRotation(0, this.yBodyRot).dot(toAttacker);
                amount *= facing < -0.3 ? 3F : 0.6F;
            }
            if (kind == ZombieType.GOLDEN && attacker instanceof Player) Golden.coin(this);
            if (pair && kind.boss() && brood.isEmpty() && !Story.locked && isAlive() && getHealth() - amount / damageDivisor < getMaxHealth() * 0.12F) {
                setHealth(getMaxHealth() * 0.12F);
                finale = 50;
                last = attacker.getUUID();
                for (ServerPlayer p : near((ServerLevel) level(), 60)) Net.to(p, new Net.Title("KẾT LIỄU", "Đòn Đôi", "Hai người cùng hạ Boss"));
                playSound(ModSounds.get("round.start"), 4F, 1.6F);
                return true;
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
            if (kind == ZombieType.SPLITTER && mode() == 0) for (int i = 0; i < 2; i++) {
                HordeZombie z = WaveManager.spawn(level, kind, blockPosition(), tier, wave);
                if (z == null) continue;
                z.moveTo(getX() + (i - 0.5) * 0.7, getY(), getZ() + (random.nextDouble() - 0.5) * 0.5, getYRot(), 0F);
                z.shrink();
                z.setTarget(getTarget());
                z.setDeltaMovement((i - 0.5) * 0.5, 0.3, (random.nextDouble() - 0.5) * 0.4);
            }
            if (elite || kind.boss()) if (wave) {
                CoreLife.leader(level, WorldData.get(level));
                orphan(level);
            }
            if (graft() != null) CoreLife.sewnKill(level);
            if (kind == ZombieType.DEEP_KING || kind == ZombieType.VOID_QUEEN) CoreLife.lord(level);
            if (has(ZombieType.TOXIC)) {
                AreaEffectCloud cloud = new AreaEffectCloud(level, getX(), getY(), getZ());
                cloud.setRadius(3.4F);
                cloud.setDuration(200);
                cloud.setWaitTime(5);
                cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 90, 1));
                level.addFreshEntity(cloud);
            }
            if (has(ZombieType.CHARRED) && random.nextInt(3) == 0) Zones.fire(level, position(), 1.6, 80, null);
            if (kind == ZombieType.MAGMA_BRUTE) hatch(level, 2, ZombieType.CHARRED, 1.5);
            if (kind == ZombieType.CHORUS_HUSK) {
                Net.burst(level, position().add(0, 1, 0), 1, 0xE0A0FF, 2F);
                for (ServerPlayer p : level.players()) if (distanceTo(p) < 4 && !p.isSpectator()) p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1));
            }
            if (has(ZombieType.BOMBER) && !headshot) {
                level.explode(this, getX(), getY() + 0.8, getZ(), 2.2F, Level.ExplosionInteraction.NONE);
                Siege.blastWalls(level, blockPosition(), 3, 80);
            }
            if (source.getEntity() instanceof ServerPlayer p) {
                WorldData.get(level).stat(p, "kills", 1);
                if (headshot) WorldData.get(level).stat(p, "heads", 1);
            }
            if (wave) WaveManager.onWaveKill(level, this);
            if (kind.boss()) WaveManager.onBossDeath(level, this);
        }
    }

    // ---- two players on one body
    private final java.util.Map<java.util.UUID, Integer> hunters = new java.util.HashMap<>(2);
    private int spark = -100, finale;
    @Nullable
    private java.util.UUID last;

    /** @return true when somebody else hit the same body within three seconds */
    private boolean together(ServerPlayer p) {
        hunters.put(p.getUUID(), tickCount);
        for (var e : hunters.entrySet()) {
            if (e.getKey().equals(p.getUUID()) || tickCount - e.getValue() > 60) continue;
            if (tickCount - spark > 14 && level() instanceof ServerLevel s) {
                if (tickCount - spark > 100) {
                    Component c = Component.translatable("msg.deadhorizon.duo").withStyle(net.minecraft.ChatFormatting.GOLD);
                    p.displayClientMessage(c, true);
                    if (s.getPlayerByUUID(e.getKey()) instanceof ServerPlayer o) o.displayClientMessage(c, true);
                    playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.6F);
                }
                spark = tickCount;
                s.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + getBbHeight() * 0.6, getZ(), 8, getBbWidth() * 0.5, getBbHeight() * 0.25, getBbWidth() * 0.5, 1);
            }
            return true;
        }
        return false;
    }

    /** The boss kneels while both pour everything into it. */
    private void finish(ServerLevel level) {
        getNavigation().stop();
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        this.entityData.set(WINDUP, 0);
        bossBar.setProgress(getHealth() / getMaxHealth());
        Vec3 c = getBoundingBox().getCenter();
        finale--;
        if (finale % 4 == 0) for (java.util.UUID u : hunters.keySet())
            if (level.getPlayerByUUID(u) instanceof ServerPlayer p && p.distanceTo(this) < 70) Net.beam(level, p.getId(), p.getEyePosition().add(0, -0.3, 0), java.util.List.of(c), 0xFFD040, 0.12F);
        if (finale % 10 == 0) {
            playSound(ModSounds.get("tesla.zap"), 3F, 0.6F + (50 - finale) * 0.02F);
            Net.burst(level, c, 5, 0xFFD040, 1F + (50 - finale) * 0.06F);
        }
        if (finale > 0) return;
        finale = 0;
        Net.burst(level, c, 1, 0xFFE070, 12F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 2, 1, 1, 1, 0);
        playSound(ModSounds.get("explosion"), 5F, 0.7F);
        ServerPlayer by = last != null && level.getPlayerByUUID(last) instanceof ServerPlayer p ? p : null;
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(12), z -> z != this && z.isAlive() && !z.kind.boss())) z.hurt(by == null ? damageSources().magic() : damageSources().playerAttack(by), 150F);
        spawnAtLocation(new ItemStack(DeadHorizon.CRYSTAL.get(), 8));
        spawnAtLocation(new ItemStack(DeadHorizon.PERK_CHIP.get()));
        setHealth(1F);
        invulnerableTime = 0;
        super.hurt(by == null ? damageSources().genericKill() : damageSources().playerAttack(by), 100000F);
        if (isAlive()) super.hurt(damageSources().genericKill(), 100000F);
    }

    /** One of the two halves. */
    private void shrink() {
        this.entityData.set(MODE, 1);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH) * 0.38);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 0.6);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.speed * 1.25);
        setHealth(getMaxHealth());
    }

    /** Bodies stay for three seconds, one second in a crowd. */
    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level().isClientSide || isRemoved()) return;
        if (deathTime < (kind.giant() ? 110 : WaveManager.alive > 30 ? 26 : 60)) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean byPlayer) {
        super.dropCustomDeathLoot(source, looting, byPlayer);
        for (Tag t : stash) spawnAtLocation(ItemStack.of((CompoundTag) t));
        stash = new ListTag();
        if (random.nextFloat() < 0.5F) spawnAtLocation(net.minecraft.world.item.Items.ROTTEN_FLESH);
        if (random.nextFloat() < 0.25F) spawnAtLocation(new ItemStack(DeadHorizon.SCRAP.get(), 1 + random.nextInt(2)));
        if (random.nextFloat() < 0.05F) spawnAtLocation(DeadHorizon.FUEL.get());
        if (random.nextFloat() < 0.20F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_9MM.get(), 7 + random.nextInt(9)));
        if (tier >= 2 && random.nextFloat() < 0.18F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_556.get(), 7 + random.nextInt(9)));
        if (random.nextFloat() < 0.09F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_12GA.get(), 3 + random.nextInt(5)));
        if (tier >= 3 && random.nextFloat() < 0.14F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_762.get(), 6 + random.nextInt(8)));
        if (kind.nether() && random.nextFloat() < (kind.heavy() ? 1F : 0.4F)) spawnAtLocation(new ItemStack(DeadHorizon.EMBER_SHARD.get(), kind.heavy() ? 3 : 1));
        if (kind.end() && random.nextFloat() < 0.4F) spawnAtLocation(DeadHorizon.VOID_SHARD.get());
        if (kind.mutant() || random.nextFloat() < 0.08F) spawnAtLocation(DeadHorizon.TISSUE.get());
        if (kind.mutant() && random.nextFloat() < 0.30F) spawnAtLocation(DeadHorizon.PARTS.get());
        if (kind == ZombieType.GOLDEN) Golden.loot(this, tier);
        if (kind == ZombieType.MIMIC) {
            for (ItemStack s : LootShare.treasure(random, tier, 1)) spawnAtLocation(s);
            if (random.nextInt(3) == 0) spawnAtLocation(LootShare.randomGun(random, tier, 1 + tier));
            spawnAtLocation(new ItemStack(DeadHorizon.PARTS.get(), 2 + random.nextInt(3)));
        }
        if (wave && level() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            if (random.nextFloat() < (d.coreLevel >= 7 ? 0.05F : 0.012F)) spawnAtLocation(DeadHorizon.CRYSTAL.get());
            if (WaveManager.omen(d, d.nightNo) == 1) { // a blood moon pays twice
                if (random.nextFloat() < 0.07F) spawnAtLocation(DeadHorizon.CRYSTAL.get());
                if (random.nextFloat() < 0.2F) spawnAtLocation(new ItemStack(DeadHorizon.AMMO_556.get(), 8 + random.nextInt(9)));
                if (random.nextFloat() < 0.12F) spawnAtLocation(DeadHorizon.PARTS.get());
            }
        }
        if (elite) spawnAtLocation(new ItemStack(DeadHorizon.CRYSTAL.get(), 2 + random.nextInt(3)));
        if (kind.boss()) spawnAtLocation(new ItemStack(DeadHorizon.CRYSTAL.get(), 10 + random.nextInt(5)));
        if (graft() != null) {
            spawnAtLocation(new ItemStack(DeadHorizon.CRYSTAL.get(), 1 + random.nextInt(2)));
            spawnAtLocation(new ItemStack(DeadHorizon.TISSUE.get(), 2));
            spawnAtLocation(new ItemStack(DeadHorizon.PARTS.get(), 1 + random.nextInt(tier + 1)));
            if (random.nextInt(14) == 0) spawnAtLocation(LootShare.randomGun(random, tier, 2));
        }
        if (elite) {
            if (random.nextInt(100) < 35) spawnAtLocation(DeadHorizon.MAP_PIECE.get());
            spawnAtLocation(new ItemStack(DeadHorizon.MICROCHIP.get(), 1 + random.nextInt(tier + 1)));
            spawnAtLocation(new ItemStack(DeadHorizon.PARTS.get(), 3 + tier * 2));
            spawnAtLocation(new ItemStack(DeadHorizon.SILVER.get(), 2 + random.nextInt(4)));
            spawnAtLocation(LootShare.randomGun(random, tier, 2));
            if (random.nextInt(3) == 0) spawnAtLocation(DeadHorizon.PERK_CHIP.get());
        }
        if (kind.boss()) {
            Skin[] skins = Skin.values();
            spawnAtLocation(DeadHorizon.SKINS.get(skins[random.nextInt(skins.length)]).get());
            spawnAtLocation(DeadHorizon.GENE_CORE.get());
            int rank = kind.lord() ? 5 : kind == ZombieType.ASH_KING ? 4 : kind == ZombieType.VOID_QUEEN || kind == ZombieType.DEEP_KING ? 5 : kind.ordinal() - ZombieType.BUTCHER.ordinal();
            if (kind == ZombieType.ASH_KING) {
                spawnAtLocation(DeadHorizon.EMBER_CORE.get());
                spawnAtLocation(new ItemStack(DeadHorizon.EMBER_SHARD.get(), 16));
                spawnAtLocation(Arms.Legend.SOULFIRE.create());
            } else if (kind == ZombieType.VOID_QUEEN) {
                spawnAtLocation(DeadHorizon.VOID_CORE.get());
                spawnAtLocation(new ItemStack(DeadHorizon.VOID_SHARD.get(), 16));
                spawnAtLocation(Arms.Legend.HORIZON.create());
            } else if (kind.lord()) {
                spawnAtLocation(new ItemStack(DeadHorizon.SILVER.get(), 12));
            } else if (kind == ZombieType.DEEP_KING) {
                spawnAtLocation(new ItemStack(DeadHorizon.ABYSS_SHARD.get(), 24));
            } else if (rank > 0 || random.nextInt(3) == 0) spawnAtLocation(Arms.legend(random));
            spawnAtLocation(DeadHorizon.PERK_CHIP.get());
            spawnAtLocation((rank == 0 ? DeadHorizon.FRAME2 : rank < 3 ? DeadHorizon.FRAME3 : DeadHorizon.FRAME4).get());
            spawnAtLocation(new ItemStack(DeadHorizon.STEEL.get(), 12 + rank * 6));
            spawnAtLocation(new ItemStack(DeadHorizon.PARTS.get(), 6 + rank * 2));
            if (rank > 0) spawnAtLocation(new ItemStack(DeadHorizon.MICROCHIP.get(), 1 + rank));
        }
    }

    // ---------------------------------------------------------------- small overrides

    @Override
    public boolean removeWhenFarAway(double d) {
        return !kind.boss() && super.removeWhenFarAway(d);
    }

    @Override
    public boolean isPushable() {
        return !kind.giant() && !(kind == ZombieType.MIMIC && asleep()) && super.isPushable();
    }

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
        return !kind.boss() && !kind.end() && kind != ZombieType.LEAPER && kind != ZombieType.CRAWLER && kind != ZombieType.SWARMER && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (kind.boss() || elite) bossBar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bossBar.removePlayer(p);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (kind == ZombieType.MIMIC && asleep() || kind == ZombieType.WATCHER) return null;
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
        if (kind.giant()) return;
        boolean heavy = kind.heavy();
        playSound(ModSounds.get(kind.step), heavy ? 1.4F : 0.45F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    protected float getSoundVolume() {
        return asleep() ? 0.35F : kind.boss() ? 3F : 1F;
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
        tag.putBoolean("DhElite", elite);
        tag.putInt("DhMode", mode());
        if (graft() != null) tag.putString("DhGraft", graft().id);
        tag.putFloat("DhDivisor", damageDivisor);
        tag.put("DhStash", stash);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DhTier")) tier = tag.getInt("DhTier");
        wave = tag.getBoolean("DhWave");
        if (kind != ZombieType.STALKER) setInvisible(false); // it was under the ground when the world was closed
        floor = tag.getInt("DhFloor");
        elite = tag.getBoolean("DhElite");
        this.entityData.set(MODE, tag.getInt("DhMode"));
        for (ZombieType z : ZombieType.values()) if (z.id.equals(tag.getString("DhGraft"))) this.entityData.set(GRAFT, z.ordinal());
        if (elite && hasCustomName()) bossBar.setName(getCustomName());
        setAsleep(tag.getBoolean("DhAsleep"));
        if (tag.contains("DhDivisor")) damageDivisor = tag.getFloat("DhDivisor");
        stash = tag.getList("DhStash", Tag.TAG_COMPOUND);
    }

    /** Direction this zombie wants to go: its target if any, otherwise the core. */
    @Nullable
    /** On the way to the core: first to the weakest wall, or to a turret for those who hate them. */
    // ---- under the walls
    private int burrow;
    private BlockPos outAt;
    private Vec3 from = Vec3.ZERO;

    boolean digging() {
        return burrow > 0;
    }

    private void dig(ServerLevel level) {
        getNavigation().stop();
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        int all = 50 + (int) Math.min(60, Math.sqrt(outAt.distSqr(BlockPos.containing(from))) * 4);
        burrow--;
        if (burrow % 3 == 0) {
            Vec3 at = from.lerp(Vec3.atBottomCenterOf(outAt), 1 - burrow / (double) all);
            Brood.dirt(level, at, 9);
            if (burrow % 9 == 0) level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GRAVEL_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 1.3F, 0.6F);
        }
        if (burrow > 0) return;
        teleportTo(outAt.getX() + 0.5, outAt.getY(), outAt.getZ() + 0.5);
        setInvisible(false);
        Brood.dirt(level, position(), 40);
        setDeltaMovement(0, 0.35, 0);
        playSound(ModSounds.get("zombie.alert"), 1.6F, 0.8F);
        prize = null;
    }

    /** One pace for the whole squad. */
    void march() {
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.25);
    }

    BlockPos wayPoint() {
        BlockPos goal = goalPos();
        if (goal == null || !wave || getTarget() != null || !(level() instanceof ServerLevel s) || kind.boss()) return goal;
        WorldData d = WorldData.get(s);
        if (goal != d.core || d.weak == null || arrived || getId() % 3 == 0) return goal;
        double mine = blockPosition().distSqr(goal);
        if (blockPosition().distSqr(d.weak) < 9 || mine < d.weak.distSqr(goal)) {
            arrived = true;
            return goal;
        }
        return d.weak;
    }

    private boolean arrived;
    @Nullable
    private BlockPos prize;

    private int night(ServerLevel s) {
        return wave ? WorldData.get(s).nightNo : 0;
    }

    /** What they have learned from the nights before. */
    private void think(ServerLevel level) {
        int night = night(level);
        if (night < 6 || kind.giant()) return;
        if (night >= Brood.BRIDGE && (tickCount + getId()) % 12 == 0) Brood.bridge(this, level);
        if (night >= Brood.TUNNEL && !kind.boss() && (kind == ZombieType.DIGGER || getId() % 9 == 0) && (tickCount + getId()) % 100 == 0 && onGround() && random.nextInt(3) == 0) {
            outAt = Brood.tunnel(this, level);
            if (outAt != null) {
                burrow = 50 + (int) Math.min(60, Math.sqrt(outAt.distSqr(blockPosition())) * 4);
                from = position();
                setInvisible(true);
                getNavigation().stop();
                playSound(net.minecraft.sounds.SoundEvents.ROOTED_DIRT_BREAK, 2F, 0.6F);
                Devices.bell(level, outAt);
            }
        }
        LivingEntity t = getTarget();
        // zigzag out of the sights
        if (tickCount % 9 == 0 && onGround() && !kind.heavy() && t instanceof ServerPlayer p && (kind == ZombieType.RUNNER || kind == ZombieType.SWARMER || kind == ZombieType.THIEF || kind == ZombieType.LEAPER || kind == ZombieType.SPLITTER)) {
            Vec3 to = getBoundingBox().getCenter().subtract(p.getEyePosition());
            double d = to.length();
            if (d > 5 && d < 40 && p.getMainHandItem().getItem() instanceof GunItem && to.normalize().dot(p.getLookAngle()) > 0.985) {
                Vec3 side = new Vec3(-to.z, 0, to.x).normalize().scale(random.nextBoolean() ? 0.42 : -0.42);
                setDeltaMovement(getDeltaMovement().add(side.x, 0.08, side.z));
            }
        }
        // the one who is alone or already bleeding goes first
        if (night >= 9 && tickCount % 80 == 0 && t instanceof ServerPlayer p) {
            for (ServerPlayer o : level.players()) {
                if (o == p || o.isCreative() || o.isSpectator() || !o.isAlive() || Downed.is(o) || distanceTo(o) > 34) continue;
                double a = worth(p), b = worth(o);
                if (b > a + 0.25 && hasLineOfSight(o)) setTarget(o);
            }
        }
        // some only came for the turrets
        if (night >= 10 && getId() % 7 == 0 && t == null && tickCount % 60 == 0) {
            prize = null;
            double best = 45 * 45;
            long now = level.getGameTime();
            for (var e : SentryBlockEntity.POSTS.entrySet()) if (now - e.getValue() < 100 && now >= e.getValue() && e.getKey().distSqr(blockPosition()) < best) {
                best = e.getKey().distSqr(blockPosition());
                prize = e.getKey();
            }
        }
        // the leader calls, everyone runs
        if ((elite || kind.boss()) && tickCount % 260 == 0 && t != null) {
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(36), z -> z != this && z.wave && z.isAlive())) {
                z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 130, 0, false, false));
                if (z.getTarget() == null) z.setTarget(t);
            }
            playSound(ModSounds.get("screamer.attack"), 2.5F, 0.6F);
            Net.burst(level, position().add(0, getBbHeight(), 0), 1, 0xD03020, 3F);
        }
    }

    private double worth(ServerPlayer p) {
        boolean alone = true;
        for (Player o : p.level().players()) if (o != p && o.distanceTo(p) < 14) alone = false;
        return (1 - p.getHealth() / p.getMaxHealth()) + (alone ? 0.2 : 0) - distanceTo(p) / 60;
    }

    /** Without their leader they stand around for a moment. */
    private void orphan(ServerLevel level) {
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(36), z -> z != this && z.wave && z.isAlive() && !z.kind.boss())) {
            z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2, false, false));
            z.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1, false, false));
        }
    }

    public BlockPos goalPos() {
        LivingEntity t = getTarget();
        if (t != null) return t.blockPosition();
        if (wave && level() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            boolean lured = d.lure != null && d.lureUntil > s.getGameTime() && !kind.boss() && blockPosition().distSqr(d.lure) < 60 * 60;
            return lured ? d.lure : prize != null ? prize : d.core;
        }
        return null;
    }

    public Direction directionTo(BlockPos pos) {
        double dx = pos.getX() + 0.5 - getX();
        double dz = pos.getZ() + 0.5 - getZ();
        return Direction.getNearest(dx, 0, dz);
    }
}
