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
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Somebody still alive in the ruins. Bring them to the core and they stay, trade, give presents and do their job. */
public class Survivor extends PathfinderMob implements Merchant {
    public enum Job { TRADER, MEDIC, GUARD, MECHANIC, COOK }

    public static final int LOST = 0, FOLLOWING = 1, HOME = 2;
    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(Survivor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Survivor.class, EntityDataSerializers.INT);
    private static final String[] NAMES = {"Lan", "Minh", "Hạnh", "Tuấn", "Mai", "Dũng", "Thảo", "Quân", "Vy", "Khoa", "Trang", "Bảo", "Linh", "Sơn", "Ngọc", "Phúc"};

    @Nullable
    private UUID owner;
    private int giftDay, offersDay;
    /** Home of people who live in the camp of the story. */
    @Nullable
    private BlockPos camp;
    @Nullable
    private MerchantOffers offers;
    @Nullable
    private Player customer;

    public Survivor(EntityType<? extends Survivor> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 6);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, HordeZombie.class, 7F, 1.1, 1.3, z -> state() == HOME && job() != Job.GUARD && z instanceof HordeZombie h && !h.asleep()));
        goalSelector.addGoal(3, new Follow());
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return state() == HOME && super.canUse();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override
            public boolean canUse() {
                return state() == HOME && customer == null && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    private class Follow extends Goal {
        Follow() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Player p = leader();
            return p != null && distanceToSqr(p) > 12;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            Player p = leader();
            if (p == null) return;
            getLookControl().setLookAt(p, 20F, 20F);
            if (tickCount % 10 != 0) return;
            if (distanceToSqr(p) > 26 * 26 && p.onGround()) moveTo(p.getX(), p.getY(), p.getZ());
            else getNavigation().moveTo(p, distanceToSqr(p) > 100 ? 1.35 : 1.0);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(JOB, 0);
        entityData.define(STATE, LOST);
    }

    public Job job() {
        return Job.values()[Math.floorMod(entityData.get(JOB), Job.values().length)];
    }

    public int state() {
        return entityData.get(STATE);
    }

    void settle(int job, BlockPos at) {
        setJob(job);
        setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)]));
        setCustomNameVisible(true);
        entityData.set(STATE, HOME);
        camp = at;
    }

    private void setJob(int j) {
        entityData.set(JOB, j);
        if (job() == Job.GUARD) {
            ItemStack gun = new ItemStack(DeadHorizon.GUNS.get(GunType.A5).get());
            GunItem.setAmmo(gun, 30);
            setItemSlot(EquipmentSlot.MAINHAND, gun);
            setDropChance(EquipmentSlot.MAINHAND, 0F);
        }
    }

    @Nullable
    private Player leader() {
        return state() != FOLLOWING || owner == null ? null : level().getPlayerByUUID(owner);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        setup();
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    private void setup() {
        if (hasCustomName()) return;
        setJob(random.nextInt(Job.values().length));
        setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)]));
        setCustomNameVisible(true);
    }

    // ---------------------------------------------------------------- talking

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(p instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level().isClientSide);
        WorldData d = WorldData.get(sp.serverLevel());
        if (state() != HOME) {
            boolean join = state() == LOST || !p.getUUID().equals(owner);
            owner = join ? p.getUUID() : null;
            entityData.set(STATE, join ? FOLLOWING : LOST);
            say(sp, join ? d.core == null ? "join_nocore" : "join" : "wait");
            playSound(SoundEvents.VILLAGER_YES, 0.7F, 0.9F);
            return InteractionResult.CONSUME;
        }
        if (p.isShiftKeyDown()) {
            owner = p.getUUID();
            entityData.set(STATE, FOLLOWING);
            clearRestriction();
            say(sp, "come");
            return InteractionResult.CONSUME;
        }
        int day = WaveManager.day(sp.serverLevel());
        if (giftDay < day) {
            giftDay = day;
            for (ItemStack g : gift(d)) if (!p.getInventory().add(g)) p.drop(g, false);
            say(sp, "gift");
            playSound(SoundEvents.ITEM_PICKUP, 0.7F, 1.2F);
            ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY() + 2.1, getZ(), 4, 0.3, 0.2, 0.3, 0);
            return InteractionResult.CONSUME;
        }
        if (job() == Job.MEDIC && Infection.left(sp) > 0 && Cost.pay(sp, Cost.of(DeadHorizon.TISSUE.get(), 2))) {
            Infection.cure(sp);
            say(sp, "cured");
            Net.sendState(sp);
            return InteractionResult.CONSUME;
        }
        setTradingPlayer(p);
        openTradingScreen(p, Component.translatable("job.deadhorizon." + job().ordinal()), 1);
        return InteractionResult.CONSUME;
    }

    private void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.literal(getName().getString() + ": ").withStyle(ChatFormatting.AQUA).append(Component.translatable("talk.deadhorizon." + key + (key.equals("gift") ? job().ordinal() : "")).withStyle(ChatFormatting.WHITE)));
    }

    private List<ItemStack> gift(WorldData d) {
        int n = d.coreLevel;
        return switch (job()) {
            case TRADER -> List.of(st(DeadHorizon.SCRAP.get(), 10 + n * 5), random.nextInt(12) == 0 ? new ItemStack(DeadHorizon.PERK_CHIP.get()) : st(DeadHorizon.PARTS.get(), 1 + n));
            case MEDIC -> List.of(st(DeadHorizon.BANDAGE.get(), 2 + n), random.nextInt(3) == 0 ? st(DeadHorizon.SERUM.get(), 1) : st(DeadHorizon.MEDKIT.get(), 1));
            case GUARD -> List.of(st(DeadHorizon.AMMO_556.get(), 24 + n * 8), st(DeadHorizon.AMMO_9MM.get(), 24 + n * 8), st(DeadHorizon.GRENADE.get(), 1));
            case MECHANIC -> List.of(st(DeadHorizon.STEEL.get(), 3 + n * 2), st(DeadHorizon.FUEL.get(), 1 + n / 2));
            case COOK -> List.of(st(Items.COOKED_BEEF, 6 + n), st(Items.BREAD, 6), random.nextInt(4) == 0 ? st(Items.GOLDEN_APPLE, 1) : st(Items.GOLDEN_CARROT, 3));
        };
    }

    private static ItemStack st(ItemLike i, int n) {
        return new ItemStack(i, n);
    }

    // ---------------------------------------------------------------- duties

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount == 5) setup();
        ServerLevel level = (ServerLevel) level();
        WorldData d = WorldData.get(level);
        if (state() == FOLLOWING && tickCount % 20 == 0 && d.core != null && DeadHorizon.isOverworld(level) && blockPosition().distSqr(d.core) < 14 * 14) arrive(level, d);
        if (state() != HOME) return;
        if (d.core == null) {
            if (camp != null) restrictTo(camp, 9);
            else clearRestriction();
            return;
        }
        if (tickCount % 40 == 0) restrictTo(d.core, 11);
        if (tickCount % 100 == 0 && getHealth() < getMaxHealth()) heal(2F);
        switch (job()) {
            case GUARD -> {
                if (tickCount % 8 == 0) shoot(level, d);
            }
            case MEDIC -> {
                if (tickCount % 60 == 0) for (ServerPlayer p : level.players())
                    if (distanceToSqr(p) < 144 && p.isAlive() && !p.isSpectator() && p.getHealth() < p.getMaxHealth()) {
                        p.heal(1F);
                        level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.6, p.getZ(), 1, 0.3, 0.2, 0.3, 0);
                    }
            }
            case MECHANIC -> {
                if (tickCount % 20 == 0 && d.critical == 0 && d.coreHp < CoreBlock.hp(d.coreLevel)) {
                    d.coreHp = Math.min(CoreBlock.hp(d.coreLevel), d.coreHp + 2 + d.coreLevel);
                    d.setDirty();
                    if (tickCount % 60 == 0) level.sendParticles(ParticleTypes.CRIT, d.core.getX() + 0.5, d.core.getY() + 1.1, d.core.getZ() + 0.5, 6, 0.4, 0.2, 0.4, 0.05);
                }
            }
            default -> {
            }
        }
    }

    private void arrive(ServerLevel level, WorldData d) {
        int here = level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(48), s -> s.state() == HOME).size();
        ServerPlayer p = leader() instanceof ServerPlayer sp ? sp : null;
        if (here >= 3 + d.coreLevel) {
            if (p != null && tickCount % 200 == 0) p.displayClientMessage(Component.translatable("msg.deadhorizon.full_house", 3 + d.coreLevel), true);
            return;
        }
        entityData.set(STATE, HOME);
        restrictTo(d.core, 11);
        if (p == null) return;
        d.stat(p, "saved", 1);
        say(p, "home");
        p.giveExperiencePoints(80);
        for (ItemStack g : List.of(st(DeadHorizon.SCRAP.get(), 20), st(DeadHorizon.MICROCHIP.get(), 1), random.nextInt(3) == 0 ? new ItemStack(DeadHorizon.PERK_CHIP.get()) : st(DeadHorizon.STEEL.get(), 8))) if (!p.getInventory().add(g)) p.drop(g, false);
        level.playSound(null, blockPosition(), ModSounds.get("core.level"), SoundSource.NEUTRAL, 1F, 1.1F);
        WaveManager.say(level, Component.translatable("msg.deadhorizon.rescued", p.getGameProfile().getName(), getName(), Component.translatable("job.deadhorizon." + job().ordinal())).withStyle(ChatFormatting.GREEN));
    }

    private void shoot(ServerLevel level, WorldData d) {
        HordeZombie best = null;
        double near = 26 * 26;
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(26, 14, 26), z -> z.isAlive() && !z.asleep())) {
            double dist = distanceToSqr(z);
            if (dist < near && hasLineOfSight(z)) {
                near = dist;
                best = z;
            }
        }
        if (best == null) return;
        getLookControl().setLookAt(best, 60F, 60F);
        Vec3 from = getEyePosition(), to = best.getBoundingBox().getCenter();
        best.invulnerableTime = 0;
        best.hurt(damageSources().mobAttack(this), 7F + d.coreLevel * 3F);
        best.invulnerableTime = 0;
        Net.beam(level, getId(), from, List.of(to), 0xFFE0A0, 0.03F);
        if (tickCount % 16 == 0) level.playSound(null, blockPosition(), ModSounds.get("gun.rifle"), SoundSource.NEUTRAL, 0.6F, 1.05F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) return false; // no friendly fire
        return super.hurt(source, state() == LOST ? 0F : amount * 0.7F);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel s && state() != LOST) WaveManager.say(s, Component.translatable("msg.deadhorizon.survivor_dead", getName()).withStyle(ChatFormatting.RED));
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.PLAYER_HURT;
    }

    // ---------------------------------------------------------------- trading

    @Override
    public void setTradingPlayer(@Nullable Player p) {
        customer = p;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public MerchantOffers getOffers() {
        int day = level() instanceof ServerLevel s ? WaveManager.day(s) : 0;
        if (offers == null || offersDay != day) {
            offersDay = day;
            offers = build(level() instanceof ServerLevel s ? WorldData.get(s).coreLevel : 1);
        }
        return offers;
    }

    private static void sell(MerchantOffers l, Item pay, int n, ItemStack out, int uses) {
        l.add(new MerchantOffer(new ItemStack(pay, n), out, uses, 0, 0F));
    }

    private MerchantOffers build(int core) {
        MerchantOffers l = new MerchantOffers();
        Item scrap = DeadHorizon.SCRAP.get(), chip = DeadHorizon.MICROCHIP.get(), steel = DeadHorizon.STEEL.get();
        switch (job()) {
            case TRADER -> {
                sell(l, scrap, 12, st(DeadHorizon.AMMO_9MM.get(), 48), 8);
                sell(l, scrap, 16, st(DeadHorizon.AMMO_556.get(), 48), 8);
                sell(l, scrap, 20, st(DeadHorizon.AMMO_762.get(), 40), 8);
                sell(l, scrap, 14, st(DeadHorizon.AMMO_12GA.get(), 24), 8);
                sell(l, Items.GOLD_INGOT, 4, st(chip, 1), 4);
                sell(l, chip, 4, Arms.roll(new ItemStack(DeadHorizon.GUNS.get(core < 3 ? GunType.A5 : GunType.N7).get()), random, core), 1);
                if (core >= 3) sell(l, chip, 8, new ItemStack(DeadHorizon.PERK_CHIP.get()), 1);
                if (core >= 4) sell(l, DeadHorizon.EMBER_SHARD.get(), 32, Arms.legend(random), 1);
            }
            case MEDIC -> {
                sell(l, scrap, 6, st(DeadHorizon.BANDAGE.get(), 3), 8);
                sell(l, scrap, 14, st(DeadHorizon.MEDKIT.get(), 1), 6);
                sell(l, DeadHorizon.HERB.get(), 4, st(DeadHorizon.SUPPRESSANT.get(), 1), 4);
                sell(l, DeadHorizon.TISSUE.get(), 6, st(DeadHorizon.SERUM.get(), 1), 3);
                sell(l, scrap, 24, st(DeadHorizon.GAS_MASK.get(), 1), 1);
            }
            case GUARD -> {
                sell(l, scrap, 10, st(DeadHorizon.GRENADE.get(), 2), 8);
                sell(l, scrap, 14, st(DeadHorizon.MINE.get(), 2), 6);
                sell(l, steel, 6, st(DeadHorizon.SENTRY.get(), 1), 2);
                sell(l, scrap, 20, st(DeadHorizon.SANDBAGS.get(), 12), 4);
                sell(l, steel, 12, st(DeadHorizon.ARMOR.get(GearItems.Armor.MILITARY).get(random.nextInt(4)).get(), 1), 1);
            }
            case MECHANIC -> {
                sell(l, scrap, 12, st(steel, 4), 10);
                sell(l, scrap, 10, st(DeadHorizon.PARTS.get(), 2), 8);
                sell(l, scrap, 12, st(DeadHorizon.FUEL.get(), 3), 6);
                sell(l, steel, 16, st(DeadHorizon.GENERATOR.get(), 1), 1);
                sell(l, chip, 3, st(DeadHorizon.TESLA_TURRET.get(), 1), 1);
                sell(l, steel, 20, st(DeadHorizon.MOTORBIKE.get(), 1), 1);
            }
            case COOK -> {
                sell(l, Items.ROTTEN_FLESH, 8, st(Items.BREAD, 4), 8);
                sell(l, scrap, 6, st(Items.COOKED_BEEF, 6), 8);
                sell(l, scrap, 14, st(Items.GOLDEN_CARROT, 6), 5);
                sell(l, scrap, 40, st(Items.GOLDEN_APPLE, 1), 2);
            }
        }
        return l;
    }

    @Override
    public void overrideOffers(MerchantOffers o) {
        offers = o;
    }

    @Override
    public void notifyTrade(MerchantOffer o) {
        o.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack s) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("DhJob", entityData.get(JOB));
        t.putInt("DhState", state());
        t.putInt("DhGift", giftDay);
        if (camp != null) t.putLong("DhCamp", camp.asLong());
        if (owner != null) t.putUUID("DhOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(JOB, t.getInt("DhJob"));
        entityData.set(STATE, t.getInt("DhState"));
        giftDay = t.getInt("DhGift");
        if (t.contains("DhCamp")) camp = BlockPos.of(t.getLong("DhCamp"));
        if (t.hasUUID("DhOwner")) owner = t.getUUID("DhOwner");
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState s) {
        super.playStepSound(pos, s);
    }

    @Override
    public boolean canBeLeashed(Player p) {
        return false;
    }

    /** Zombies hunt everyone who left their hiding place. */
    static boolean prey(LivingEntity e) {
        return e instanceof Survivor s && s.state() != LOST;
    }
}
