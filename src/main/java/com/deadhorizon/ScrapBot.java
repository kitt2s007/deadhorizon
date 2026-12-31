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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** Put together from scrap, follows whoever built it. It never dies: it falls over and waits for more scrap. */
public class ScrapBot extends PathfinderMob {
    public static final int SAW = 0, GUN = 1, SHIELD = 2, LIMIT = 2;
    private static final EntityDataAccessor<Integer> ARM = SynchedEntityData.defineId(ScrapBot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BROKEN = SynchedEntityData.defineId(ScrapBot.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> WORK = SynchedEntityData.defineId(ScrapBot.class, EntityDataSerializers.INT);
    @Nullable
    private UUID owner;
    /** Where it was told to stay, null while it follows. */
    @Nullable
    private BlockPos post;
    @Nullable
    private HordeZombie prey;

    public ScrapBot(EntityType<? extends ScrapBot> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setMaxUpStep(1F);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ARM, 0);
        entityData.define(BROKEN, false);
        entityData.define(WORK, 0);
        entityData.define(SECOND, false);
    }

    public int arm() {
        return entityData.get(ARM);
    }

    private static final EntityDataAccessor<Boolean> SECOND = SynchedEntityData.defineId(ScrapBot.class, EntityDataSerializers.BOOLEAN);

    public boolean second() {
        return entityData.get(SECOND);
    }

    private void improve() {
        entityData.set(SECOND, true);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(arm() == SHIELD ? 600 : 320);
        setHealth(getMaxHealth());
        label();
    }

    public boolean broken() {
        return entityData.get(BROKEN);
    }

    /** Above 0 while the arm is busy, for the drawing. */
    public int work() {
        return entityData.get(WORK);
    }

    void build(int arm, UUID by) {
        entityData.set(ARM, arm);
        owner = by;
        if (arm == SHIELD) getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        setHealth(getMaxHealth());
        label();
    }

    private void label() {
        setCustomName(Component.translatable("entity.deadhorizon.scrap_bot").append(" ").append(broken() ? Component.translatable("msg.deadhorizon.bot_broken").withStyle(ChatFormatting.RED) : Component.literal(Math.round(100 * getHealth() / getMaxHealth()) + "%").withStyle(getHealth() < getMaxHealth() * 0.35F ? ChatFormatting.GOLD : ChatFormatting.GREEN)));
    }

    @Nullable
    private Player boss() {
        return owner == null ? null : level().getPlayerByUUID(owner);
    }

    // ---------------------------------------------------------------- hands of the players

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(p instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack held = p.getItemInHand(hand);
        if (held.is(DeadHorizon.ROBOT_UPGRADE.get()) && !second() && !broken()) {
            held.shrink(1);
            improve();
            playSound(ModSounds.get("core.level"), 0.8F, 1.3F);
            Net.burst((ServerLevel) level(), position().add(0, 1, 0), 3, 0x7CF0D8, 2F);
            return InteractionResult.CONSUME;
        }
        if (held.is(DeadHorizon.SCRAP.get()) || broken()) {
            int price = broken() ? 16 : 4;
            if (!broken() && getHealth() >= getMaxHealth()) return InteractionResult.CONSUME;
            if (!Cost.pay(sp, Cost.of(DeadHorizon.SCRAP.get(), price))) {
                sp.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(Cost.of(DeadHorizon.SCRAP.get(), price))), true);
                return InteractionResult.CONSUME;
            }
            if (broken()) {
                entityData.set(BROKEN, false);
                setHealth(getMaxHealth() * 0.4F);
            } else heal(30F);
            playSound(SoundEvents.ANVIL_USE, 0.5F, 1.4F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 1, getZ(), 12, 0.4, 0.5, 0.4, 0.1);
            label();
            return InteractionResult.CONSUME;
        }
        if (p.isShiftKeyDown()) {
            ItemStack s = new ItemStack(DeadHorizon.ROBOTS.get(arm()).get());
            s.getOrCreateTag().putFloat("Life", getHealth());
            if (second()) s.getTag().putBoolean("Second", true);
            if (!p.getInventory().add(s)) p.drop(s, false);
            gone();
            playSound(SoundEvents.ITEM_PICKUP, 0.8F, 0.8F);
            discard();
            return InteractionResult.CONSUME;
        }
        owner = p.getUUID();
        post = post == null ? blockPosition() : null;
        playSound(ModSounds.get("robot.beep"), 0.8F, post == null ? 1.2F : 0.8F);
        sp.displayClientMessage(Component.translatable(post == null ? "msg.deadhorizon.bot_follow" : "msg.deadhorizon.bot_stay"), true);
        return InteractionResult.CONSUME;
    }

    private void gone() {
        if (level() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            d.bots.remove(getUUID());
            d.setDirty();
        }
    }

    // ---------------------------------------------------------------- work

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (broken()) return;
        ServerLevel level = (ServerLevel) level();
        if (work() > 0) entityData.set(WORK, work() - 1);
        if (tickCount % 20 == 0) label();
        Player boss = boss();
        Vec3 home = post != null ? Vec3.atBottomCenterOf(post) : boss != null ? boss.position() : position();
        if (tickCount % 10 == 0) look(level, home);
        if (prey != null && (!prey.isAlive() || prey.isRemoved())) prey = null;
        if (prey != null) fight(level);
        else if (tickCount % 10 == 0) {
            double far = distanceToSqr(home);
            if (post == null && boss != null && far > 28 * 28 && boss.onGround() && !boss.isSpectator()) moveTo(boss.getX(), boss.getY(), boss.getZ());
            else if (far > (post == null ? 14 : 2)) getNavigation().moveTo(home.x, home.y, home.z, far > 90 ? 1.3 : 1.0);
            else getNavigation().stop();
        }
    }

    private void look(ServerLevel level, Vec3 home) {
        double reach = arm() == GUN ? 20 : arm() == SAW ? 13 : 10, best = reach * reach;
        prey = null;
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(reach, 6, reach), z -> z.isAlive() && !z.asleep())) {
            double q = distanceToSqr(z);
            if (q < best && z.distanceToSqr(home) < 24 * 24 && hasLineOfSight(z)) {
                best = q;
                prey = z;
            }
        }
    }

    private float power(ServerLevel level) {
        return (second() ? 2 : 1) + 0.35F * (Math.max(WaveManager.campTier(WaveManager.day(level)), WaveManager.areaTier(level, blockPosition())) - 1);
    }

    private void fight(ServerLevel level) {
        getLookControl().setLookAt(prey, 60F, 60F);
        double d = distanceTo(prey), touch = 1.6 + prey.getBbWidth() / 2;
        if (arm() == GUN) {
            if (tickCount % 10 == 0) {
                if (d < 6) {
                    Vec3 away = position().add(position().subtract(prey.position()).normalize().scale(6));
                    getNavigation().moveTo(away.x, away.y, away.z, 1.1);
                } else getNavigation().stop();
            }
            if (tickCount % 6 != 0 || !hasLineOfSight(prey)) return;
            entityData.set(WORK, 5);
            Vec3 right = Vec3.directionFromRotation(0, yBodyRot + 90).scale(0.5);
            Net.beam(level, -1, position().add(right).add(0, 1.15, 0), List.of(prey.getBoundingBox().getCenter()), 0xFFD27A, 0.03F);
            strike(prey, 6.5F * power(level));
            if (tickCount % 12 == 0) playSound(ModSounds.get("gun.smg"), 0.6F, 0.8F);
            return;
        }
        if (d > touch) {
            if (tickCount % 6 == 0) getNavigation().moveTo(prey, 1.25);
        } else getNavigation().stop();
        if (arm() == SAW) {
            if (d > touch + 0.6 || tickCount % 8 != 0) return;
            entityData.set(WORK, 10);
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(1.8, 0.5, 1.8), HordeZombie::isAlive)) {
                strike(z, 13F * power(level));
                level.sendParticles(DeadHorizon.BLOOD.get(), z.getX(), z.getY() + 1, z.getZ(), 6, 0.2, 0.3, 0.2, 0.12);
            }
            if (tickCount % 16 == 0) playSound(ModSounds.get("tool.chainsaw"), 0.6F, 1.2F);
            return;
        }
        if (tickCount % 40 == 0) { // come here, leave them alone
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(11, 4, 11), z -> z.isAlive() && !z.asleep() && !z.kind.giant())) z.setTarget(this);
            playSound(ModSounds.get("robot.beep"), 1.2F, 0.5F);
        }
        if (d <= touch + 0.4 && tickCount % 18 == 0) {
            entityData.set(WORK, 8);
            strike(prey, 7F * power(level));
            prey.knockback(1.3, getX() - prey.getX(), getZ() - prey.getZ());
            playSound(SoundEvents.SHIELD_BLOCK, 0.9F, 0.8F);
        }
    }

    private void strike(HordeZombie z, float damage) {
        z.invulnerableTime = 0;
        z.hurt(damageSources().mobAttack(this), damage);
        z.invulnerableTime = 0;
    }

    // ---------------------------------------------------------------- body

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || broken();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !broken() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(s, amount);
        if (broken() || s.getEntity() instanceof Player || s.getEntity() instanceof Survivor || s.is(DamageTypeTags.IS_DROWNING)) return false;
        return super.hurt(s, arm() == SHIELD ? amount * 0.55F : amount);
    }

    @Override
    public void die(DamageSource s) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            gone();
            super.die(s);
            return;
        }
        setHealth(1F);
        entityData.set(BROKEN, true);
        entityData.set(WORK, 0);
        prey = null;
        getNavigation().stop();
        label();
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.8, getZ(), 20, 0.3, 0.4, 0.3, 0.02);
            l.playSound(null, blockPosition(), ModSounds.get("shield.break"), SoundSource.NEUTRAL, 1F, 0.8F);
            for (ServerPlayer p : l.players()) if (p.distanceTo(this) < 48) p.displayClientMessage(Component.translatable("msg.deadhorizon.bot_down").withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player p) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState s) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.35F, 1.5F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("DhArm", arm());
        t.putBoolean("DhSecond", second());
        t.putBoolean("DhBroken", broken());
        if (owner != null) t.putUUID("DhOwner", owner);
        if (post != null) t.putLong("DhPost", post.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(ARM, t.getInt("DhArm"));
        entityData.set(SECOND, t.getBoolean("DhSecond"));
        entityData.set(BROKEN, t.getBoolean("DhBroken"));
        if (t.hasUUID("DhOwner")) owner = t.getUUID("DhOwner");
        post = t.contains("DhPost") ? BlockPos.of(t.getLong("DhPost")) : null;
    }

    // ---------------------------------------------------------------- the packed robot

    public static class Kit extends Item {
        private final int arm;

        public Kit(int arm) {
            super(new Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
            this.arm = arm;
        }

        @Override
        public net.minecraft.world.InteractionResult useOn(UseOnContext c) {
            if (!(c.getLevel() instanceof ServerLevel level) || !(c.getPlayer() instanceof ServerPlayer p)) return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
            WorldData d = WorldData.get(level);
            if (d.bots.size() >= LIMIT) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.bot_limit", LIMIT), true);
                return InteractionResult.FAIL;
            }
            ScrapBot b = DeadHorizon.SCRAP_BOT.get().create(level);
            if (b == null) return InteractionResult.FAIL;
            BlockPos q = c.getClickedPos().relative(c.getClickedFace());
            b.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, p.getYRot() + 180F, 0F);
            b.build(arm, p.getUUID());
            ItemStack s = c.getItemInHand();
            if (s.hasTag() && s.getTag().getBoolean("Second")) b.improve();
            if (s.hasTag() && s.getTag().contains("Life")) {
                float life = s.getTag().getFloat("Life");
                b.setHealth(Math.max(1F, life));
                if (life <= 1.5F) b.entityData.set(BROKEN, true);
                b.label();
            }
            if (!level.addFreshEntity(b)) return InteractionResult.FAIL;
            d.bots.add(b.getUUID());
            d.setDirty();
            s.shrink(1); // also in creative, there are never more than two
            b.playSound(ModSounds.get("robot.beep"), 1F, 1F);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.bot_new"), true);
            return InteractionResult.CONSUME;
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> lines, TooltipFlag f) {
            if (s.hasTag() && s.getTag().contains("Life")) lines.add(Component.translatable("tip.deadhorizon.bot_life", Math.round(s.getTag().getFloat("Life")), (arm == SHIELD ? 300 : 160) * (s.getTag().getBoolean("Second") ? 2 : 1)).withStyle(ChatFormatting.GREEN));
        }
    }
}
