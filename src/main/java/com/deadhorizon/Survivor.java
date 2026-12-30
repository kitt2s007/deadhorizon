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
    public enum Job { TRADER, MEDIC, GUARD, MECHANIC, COOK, MINER, GUNSMITH }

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
    /** Rounds a guard carries, and whether the gun was a present from a player. */
    private int rounds;
    private boolean given;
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

    static boolean atHome(ServerLevel level, WorldData d, Job job) {
        return d.core != null && !level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(64), s -> s.isAlive() && s.state() == HOME && s.job() == job).isEmpty();
    }

    /** Guns, rounds and armour for a guard; a broken tool for the gunsmith. */
    private boolean equip(ServerPlayer p) {
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return false;
        if (job() == Job.GUNSMITH && held.isDamaged()) {
            if (!Cost.pay(p, Cost.of(DeadHorizon.STEEL.get(), 2))) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(Cost.of(DeadHorizon.STEEL.get(), 2))), true);
                return true;
            }
            held.setDamageValue(0);
            playSound(SoundEvents.ANVIL_USE, 0.6F, 1.2F);
            say(p, "fixed");
            return true;
        }
        if (job() != Job.GUARD) return false;
        if (held.getItem() instanceof GunItem g) {
            ItemStack old = given ? getMainHandItem().copy() : ItemStack.EMPTY;
            if (given && old.getItem() instanceof GunItem o && rounds >= o.gun.perItem()) giveBack(p, new ItemStack(o.gun.ammo.get(), Math.min(64, rounds / o.gun.perItem())));
            setItemSlot(EquipmentSlot.MAINHAND, held.copy());
            p.setItemInHand(InteractionHand.MAIN_HAND, old);
            rounds = GunItem.ammo(getMainHandItem());
            given = true;
            setGuaranteedDrop(EquipmentSlot.MAINHAND);
            playSound(ModSounds.get("gun.reload_in"), 1F, 1F);
            say(p, "gun");
            return true;
        }
        if (getMainHandItem().getItem() instanceof GunItem g && held.is(g.gun.ammo.get())) {
            rounds += held.getCount() * g.gun.perItem();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            playSound(ModSounds.get("gun.reload_out"), 1F, 1F);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.guard_ammo", getName(), rounds), true);
            return true;
        }
        if (held.getItem() instanceof net.minecraft.world.item.ArmorItem a) {
            ItemStack old = getItemBySlot(a.getEquipmentSlot()).copy();
            setItemSlot(a.getEquipmentSlot(), held.copy());
            setGuaranteedDrop(a.getEquipmentSlot());
            p.setItemInHand(InteractionHand.MAIN_HAND, old);
            say(p, "armor");
            return true;
        }
        return false;
    }

    private static void giveBack(ServerPlayer p, ItemStack s) {
        if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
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
        if (!p.isShiftKeyDown() && equip(sp)) return InteractionResult.CONSUME;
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
            case MINER -> List.of(st(Items.COAL, 8 + n * 2), st(Items.RAW_IRON, 6 + n * 3), random.nextInt(3) == 0 ? st(Items.DIAMOND, 1 + n / 3) : st(DeadHorizon.SILVER.get(), 1 + n));
            case GUNSMITH -> List.of(st(DeadHorizon.AMMO_762.get(), 16 + n * 6), st(DeadHorizon.AMMO_12GA.get(), 12 + n * 4), random.nextInt(5) == 0 ? LootShare.randomGun(random, 1 + n / 2, 1) : st(DeadHorizon.PARTS.get(), 2 + n));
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
        BlockPos work = job() == Job.MECHANIC ? Blueprints.site(level, d.core) : null;
        if (work != null) { // to the building site
            restrictTo(work, 12);
            if (tickCount % 20 == 0 && blockPosition().distSqr(work) > 20) getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() - 1.5, 1.2);
            if (tickCount % 12 == 0 && blockPosition().distSqr(work) < 144) swing(InteractionHand.MAIN_HAND);
        } else if (tickCount % 40 == 0) restrictTo(d.core, 11);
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
            case COOK -> {
                if (tickCount % 100 == 0) harvest(level, d);
                if (tickCount % 2400 == 0) store(level, d, st(random.nextInt(3) == 0 ? Items.COOKED_BEEF : Items.BREAD, 2 + d.coreLevel));
            }
            case MINER -> {
                if (tickCount % 1200 == 0) {
                    int x = random.nextInt(100);
                    store(level, d, x < 26 ? st(Items.COBBLESTONE, 16) : x < 44 ? st(Items.COAL, 5) : x < 66 ? st(Items.RAW_IRON, 3 + d.coreLevel) : x < 78 ? st(Items.RAW_COPPER, 6) : x < 86 ? st(Items.REDSTONE, 5) : x < 92 ? st(Items.RAW_GOLD, 2) : x < 97 ? st(DeadHorizon.SILVER.get(), 2) : st(Items.DIAMOND, 1));
                    swing(InteractionHand.MAIN_HAND);
                    level.playSound(null, blockPosition(), SoundEvents.STONE_BREAK, SoundSource.NEUTRAL, 0.8F, 0.9F);
                }
            }
            case GUNSMITH -> {
                if (tickCount % 1600 == 0) {
                    Item[] kinds = {DeadHorizon.AMMO_9MM.get(), DeadHorizon.AMMO_556.get(), DeadHorizon.AMMO_12GA.get(), DeadHorizon.AMMO_762.get(), DeadHorizon.NAILS.get()};
                    store(level, d, st(kinds[random.nextInt(d.coreLevel < 2 ? 3 : 5)], 12 + d.coreLevel * 5));
                    swing(InteractionHand.MAIN_HAND);
                    level.playSound(null, blockPosition(), SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.3F, 1.4F);
                }
            }
            default -> {
            }
        }
        if (job() == Job.MECHANIC && tickCount % 20 == 0) {
            BlockPos q = d.patch(d.core, CoreBlock.radius(d.coreLevel) + 8, 12 + d.coreLevel * 8);
            if (q != null) level.sendParticles(ParticleTypes.CRIT, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.6, 0.6, 0.6, 0.05);
        }
    }

    private void store(ServerLevel level, WorldData d, ItemStack s) {
        d.storage.addItem(s); // what does not fit is left behind
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.8, getZ(), 4, 0.3, 0.2, 0.3, 0);
    }

    /** Ripe plants anywhere in the base go into the shared storage and are sown again. */
    private void harvest(ServerLevel level, WorldData d) {
        int done = 0;
        for (int i = 0; i < 260 && done < 4; i++) {
            BlockPos q = d.core.offset(random.nextInt(49) - 24, random.nextInt(9) - 4, random.nextInt(49) - 24);
            var s = level.getBlockState(q);
            if (!(s.getBlock() instanceof net.minecraft.world.level.block.CropBlock c) || !c.isMaxAge(s)) continue;
            for (ItemStack x : net.minecraft.world.level.block.Block.getDrops(s, level, q, null)) d.storage.addItem(x);
            level.setBlock(q, c.getStateForAge(0), 3);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.6, q.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0);
            done++;
        }
    }

    private void arrive(ServerLevel level, WorldData d) {
        int here = level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(48), s -> s.state() == HOME).size();
        ServerPlayer p = leader() instanceof ServerPlayer sp ? sp : null;
        int room = 4 + d.coreLevel * 2;
        if (here >= room) {
            if (p != null && tickCount % 200 == 0) p.displayClientMessage(Component.translatable("msg.deadhorizon.full_house", room), true);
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
        GunType g = getMainHandItem().getItem() instanceof GunItem i ? i.gun : GunType.A5;
        double reach = Math.max(12, Math.min(44, g.range));
        HordeZombie best = null;
        double near = reach * reach;
        for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(reach, 16, reach), z -> z.isAlive() && !z.asleep())) {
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
        float shots = g.rpm * 8 / 1200F, damage = 7F + d.coreLevel * 3F;
        if (given) { // a present from a player shoots with real rounds: own ones first, then from the shared storage
            if (rounds <= 0 && d.countStored(g.ammo.get()) > 0) {
                int n = Math.min(32, d.countStored(g.ammo.get()));
                d.takeStored(g.ammo.get(), n);
                rounds = n * g.perItem();
            }
            damage = Math.min(90F, Math.max(damage, g.damage * g.pellets * Arms.power(getMainHandItem()) * Math.max(shots, Math.min(1F, shots * 2)) * 0.6F));
            if (rounds > 0) rounds = Math.max(0, rounds - Math.max(1, Math.round(shots)));
            else damage *= 0.35F;
        }
        best.hurt(damageSources().mobAttack(this), damage);
        best.invulnerableTime = 0;
        Net.beam(level, getId(), from, List.of(to), g == GunType.LASER ? 0xFF3A48 : g == GunType.ARC ? 0x6FD8FF : 0xFFE0A0, 0.03F);
        if (tickCount % 16 == 0) level.playSound(null, blockPosition(), ModSounds.get(GunItem.voice(g)), SoundSource.NEUTRAL, 0.6F, 1.05F);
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
            case MINER -> {
                sell(l, scrap, 8, st(Items.IRON_INGOT, 6), 8);
                sell(l, scrap, 10, st(Items.COPPER_INGOT, 12), 8);
                sell(l, scrap, 18, st(DeadHorizon.SILVER.get(), 4), 5);
                sell(l, steel, 10, st(Items.DIAMOND, 1), 3);
                sell(l, steel, 24, st(DeadHorizon.DRILL.get(), 1), 1);
            }
            case GUNSMITH -> {
                sell(l, scrap, 10, st(DeadHorizon.NAILS.get(), 48), 8);
                sell(l, scrap, 16, st(DeadHorizon.SAW_BLADE.get(), 8), 6);
                sell(l, scrap, 14, st(DeadHorizon.CRYO_CELL.get(), 2), 6);
                sell(l, steel, 12, LootShare.randomGun(random, 1 + core / 2, core), 1);
                sell(l, chip, 5, LootShare.randomGun(random, 2 + core / 2, core + 2), 1);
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
        t.putInt("DhRounds", rounds);
        t.putBoolean("DhGiven", given);
        if (camp != null) t.putLong("DhCamp", camp.asLong());
        if (owner != null) t.putUUID("DhOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(JOB, t.getInt("DhJob"));
        entityData.set(STATE, t.getInt("DhState"));
        giftDay = t.getInt("DhGift");
        rounds = t.getInt("DhRounds");
        given = t.getBoolean("DhGiven");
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
