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
    public enum Job { TRADER, MEDIC, GUARD, MECHANIC, COOK, MINER, GUNSMITH, HELPER }

    /** What a helper can be sent out for. */
    public static final int FOOD = 0, TRASH = 1, BUILD = 2, ITEM = 3, REST = 4;

    public static final int LOST = 0, FOLLOWING = 1, HOME = 2, GUEST = 3, LEAVING = 4, AWAY = 5;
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
    // ---- people who answered the radio
    /** 1 clumsy to 3 skilled; ticks until the infection wins, 0 when healthy. */
    private int skill = 1, sick;
    private int task = TRASH, design;
    private ItemStack wanted = ItemStack.EMPTY;
    /** 0 at home, 1 walking out, 2 away, 3 on the way back with what was found. */
    private int trip;
    private long until;
    private final java.util.List<ItemStack> found = new java.util.ArrayList<>();
    @Nullable
    private BlockPos way;
    /** The one who threw something and has not answered yet. */
    @Nullable
    private UUID asked;
    @Nullable
    private MerchantOffers offers;
    @Nullable
    private Player customer;

    public Survivor(EntityType<? extends Survivor> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation g) g.setCanOpenDoors(true);
        getNavigation().setMaxVisitedNodesMultiplier(4F);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 6);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, HordeZombie.class, 7F, 1.1, 1.3, z -> state() == HOME && trip == 0 && job() != Job.GUARD && z instanceof HordeZombie h && !h.asleep()));
        goalSelector.addGoal(3, new Follow());
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return state() == HOME && trip == 0 && super.canUse();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7) {
            @Override
            public boolean canUse() {
                return state() == HOME && trip == 0 && customer == null && super.canUse();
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
        setJob(random.nextInt(Job.HELPER.ordinal()));
        setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)]));
        setCustomNameVisible(true);
    }

    // ---------------------------------------------------------------- talking

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(p instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level().isClientSide);
        WorldData d = WorldData.get(sp.serverLevel());
        if (state() == LEAVING || state() == AWAY) return InteractionResult.CONSUME;
        if (state() == GUEST) {
            sheet(sp, 0);
            return InteractionResult.CONSUME;
        }
        if (sick > 0 && treat(sp)) return InteractionResult.CONSUME;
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
            trip = 0;
            clearRestriction();
            say(sp, "come");
            return InteractionResult.CONSUME;
        }
        if (job() == Job.HELPER) {
            sheet(sp, asked != null && asked.equals(sp.getUUID()) ? 2 : 1);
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
            case HELPER -> List.of();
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
        if (state() == GUEST || state() == LEAVING) {
            visit(level, d);
            return;
        }
        boolean danger = danger(level, d);
        if (state() == AWAY) {
            if (danger || level.getGameTime() >= until) back(level, d);
            if (!danger) return;
        }
        if (sick > 0 && fever(level)) return;
        if (sheltered && (!danger || state() != HOME)) leaveShelter();
        if (!sheltered && isSleeping()) stopSleeping(); // the world was closed in the middle of a night
        if (state() != HOME) return;
        if (danger && (shelter(level, d) || job() == Job.HELPER)) return;
        if (d.core == null) {
            if (camp != null) restrictTo(camp, 9);
            else clearRestriction();
            return;
        }
        if (job() == Job.HELPER && help(level, d)) return;
        BlockPos work = job() == Job.MECHANIC && !danger ? Blueprints.site(level, d.core) : null;
        if (work != null) { // to the building site
            restrictTo(work, 12);
            if (tickCount % 20 == 0 && blockPosition().distSqr(work) > 20) getNavigation().moveTo(work.getX() + 0.5, work.getY(), work.getZ() - 1.5, 1.2);
            if (tickCount % 12 == 0 && blockPosition().distSqr(work) < 144) swing(InteractionHand.MAIN_HAND);
        } else if (tickCount % 40 == 0) {
            restrictTo(d.core, 11);
            if (tickCount % 200 == 0 && trip == 0 && !sheltered && blockPosition().distSqr(d.core) > 20 * 20) warp(level, beside(level, d.core)); // lost outside the walls
        }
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
        int here = housed(level, d);
        ServerPlayer p = leader() instanceof ServerPlayer sp ? sp : null;
        int room = room(d);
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
        if (state() == GUEST || state() == LEAVING || state() == AWAY) return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
        return super.hurt(source, state() == LOST ? 0F : amount * (sheltered ? 0.2F : 0.7F));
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
        t.putInt("DhSkill", skill);
        t.putInt("DhSick", sick);
        t.putInt("DhTask", task);
        t.putInt("DhDesign", design);
        t.putInt("DhTrip", trip);
        t.putLong("DhUntil", until);
        if (!wanted.isEmpty()) t.put("DhWanted", wanted.save(new CompoundTag()));
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (ItemStack s : found) l.add(s.save(new CompoundTag()));
        t.put("DhFound", l);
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
        skill = Math.max(1, t.getInt("DhSkill"));
        sick = t.getInt("DhSick");
        task = t.contains("DhTask") ? t.getInt("DhTask") : TRASH;
        design = t.getInt("DhDesign");
        trip = t.getInt("DhTrip");
        until = t.getLong("DhUntil");
        if (t.contains("DhWanted")) wanted = ItemStack.of(t.getCompound("DhWanted"));
        found.clear();
        for (net.minecraft.nbt.Tag x : t.getList("DhFound", net.minecraft.nbt.Tag.TAG_COMPOUND)) found.add(ItemStack.of((CompoundTag) x));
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

    // ---------------------------------------------------------------- guests of the radio

    static int room(WorldData d) {
        return 4 + d.coreLevel * 2;
    }

    static int housed(ServerLevel level, WorldData d) {
        return d.core == null ? 0 : level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(64), s -> s.isAlive() && (s.state() == HOME || s.state() == AWAY)).size();
    }

    /** Most who answer are plain people who carry things; some have a trade. */
    void guest() {
        setJob(random.nextInt(100) < 72 ? Job.HELPER.ordinal() : random.nextInt(Job.HELPER.ordinal()));
        setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)]));
        setCustomNameVisible(true);
        skill = random.nextInt(100) < 50 ? 1 : random.nextInt(100) < 70 ? 2 : 3;
        sick = random.nextInt(100) < 22 ? 30000 : 0;
        setHealth(getMaxHealth() * (random.nextInt(3) == 0 ? 0.35F + random.nextFloat() * 0.4F : 1F));
        entityData.set(STATE, GUEST);
    }

    private void sheet(ServerPlayer p, int kind) {
        Net.to(p, new Net.Person(getId(), kind, getName().getString(), job().ordinal(), Math.round(getHealth()), Math.round(getMaxHealth()), skill, sick, task, design, kind == 2 ? getMainHandItem().copy() : wanted.copy()));
    }

    /** They wait next to the core for an answer until the evening. */
    private void visit(ServerLevel level, WorldData d) {
        if (d.core == null) {
            entityData.set(STATE, LEAVING);
        }
        if (state() == GUEST) {
            if (!there && blockPosition().distSqr(d.core) <= 16) there = true;
            if (!there && tickCount % 20 == 0) {
                var path = getNavigation().createPath(d.core, 2);
                boolean safe = path != null && path.canReach() && level.getEntitiesOfClass(HordeZombie.class, getBoundingBox().inflate(10, 5, 10), z -> z.isAlive() && !z.asleep()).isEmpty();
                if (safe) getNavigation().moveTo(path, 1.0);
                else lost++;
                if (lost >= 2 || tickCount > 700) { // no way in, or not a safe one
                    warp(level, beside(level, d.core));
                    there = true;
                }
            }
            if (d.state != WaveManager.State.IDLE || level.getDayTime() % 24000L > 12000) farewell(level);
            return;
        }
        if (until == 0) until = level.getGameTime() + 500;
        if (tickCount % 20 == 0 && d.core != null) {
            Vec3 v = position().subtract(Vec3.atCenterOf(d.core)).normalize().scale(16);
            getNavigation().moveTo(getX() + v.x, getY(), getZ() + v.z, 1.0);
        }
        if (level.getGameTime() > until || d.core == null || blockPosition().distSqr(d.core) > 44 * 44) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            discard();
        }
    }

    private void farewell(ServerLevel level) {
        entityData.set(STATE, LEAVING);
        until = level.getGameTime() + 500;
        WaveManager.say(level, Component.literal(getName().getString() + ": ").withStyle(ChatFormatting.AQUA).append(Component.translatable("talk.deadhorizon.leave" + random.nextInt(3)).withStyle(ChatFormatting.WHITE)));
    }

    /** Answers from the sheet of paper on the player's screen. */
    static void answer(ServerPlayer p, int id, int action) {
        if (!(p.serverLevel().getEntity(id) instanceof Survivor s) || !s.isAlive() || s.distanceToSqr(p) > 100 || p.isSpectator()) return;
        s.told(p, action);
    }

    private void told(ServerPlayer p, int action) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        if (state() == GUEST) {
            if (action == 0) farewell(level);
            if (action != 1 || d.core == null) return;
            if (housed(level, d) >= room(d)) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.full_house", room(d)), true);
                return;
            }
            entityData.set(STATE, HOME);
            restrictTo(d.core, 11);
            until = level.getGameTime() + 200;
            d.stat(p, "saved", 1);
            say(p, job() == Job.HELPER ? "helper" : "home");
            p.giveExperiencePoints(40);
            level.playSound(null, blockPosition(), ModSounds.get("core.level"), SoundSource.NEUTRAL, 1F, 1.1F);
            WaveManager.say(level, Component.translatable("msg.deadhorizon.rescued", p.getGameProfile().getName(), getName(), Component.translatable("job.deadhorizon." + job().ordinal())).withStyle(ChatFormatting.GREEN));
            if (sick > 0) WaveManager.say(level, Component.translatable("msg.deadhorizon.sick", getName(), sick / 1200).withStyle(ChatFormatting.GOLD));
            return;
        }
        if (state() != HOME || job() != Job.HELPER) return;
        if (asked != null && action <= 1) {
            ItemStack s = getMainHandItem().copy();
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            asked = null;
            if (action == 1) {
                if (seek(s) == null) say(p, "toohard");
                else {
                    task = ITEM;
                    wanted = s.copyWithCount(1);
                    say(p, "search");
                    ready(level);
                }
            } else {
                task = TRASH;
                say(p, "random");
            }
            giveBack(p, s);
            return;
        }
        if (action == 10 + FOOD || action == 10 + TRASH || action == 10 + REST) {
            task = action - 10;
            say(p, task == FOOD ? "food" : task == TRASH ? "trash" : "rest");
            ready(level);
        } else if (action >= 20 && action < 20 + Blueprints.IDS.length) {
            task = BUILD;
            design = action - 20;
            say(p, "build");
            ready(level);
        }
    }

    private void ready(ServerLevel level) {
        if (trip == 0) until = Math.min(until, level.getGameTime() + 80);
    }

    /** Serum heals, a suppressant buys another day. */
    private boolean treat(ServerPlayer p) {
        ItemStack h = p.getMainHandItem();
        boolean serum = h.is(DeadHorizon.SERUM.get());
        if (!serum && !h.is(DeadHorizon.SUPPRESSANT.get())) return false;
        if (!p.getAbilities().instabuild) h.shrink(1);
        sick = serum ? 0 : sick + 24000;
        say(p, serum ? "healed" : "better");
        playSound(SoundEvents.HONEY_DRINK, 1F, 1.2F);
        return true;
    }

    /** @return true when it is over */
    private boolean fever(ServerLevel level) {
        if (--sick > 0) {
            if (tickCount % 30 == 0) level.sendParticles(ParticleTypes.SNEEZE, getX(), getY() + 1.6, getZ(), 2, 0.2, 0.1, 0.2, 0.01);
            if (sick == 6000) WaveManager.say(level, Component.translatable("msg.deadhorizon.sick", getName(), sick / 1200).withStyle(ChatFormatting.RED));
            return false;
        }
        HordeZombie z = WaveManager.spawn(level, ZombieType.RUNNER, blockPosition(), 2, false);
        if (z != null) {
            z.setCustomName(Component.translatable("msg.deadhorizon.survivor", getName()));
            z.setCustomNameVisible(true);
        }
        WaveManager.say(level, Component.translatable("msg.deadhorizon.turned", getName()).withStyle(ChatFormatting.DARK_RED));
        for (ItemStack s : found) spawnAtLocation(s);
        spawnAtLocation(getMainHandItem().copy());
        discard();
        return true;
    }

    // ---------------------------------------------------------------- nights

    /** Standing at the core or lying in bed until the last round is over. */
    private boolean sheltered, there;
    private int lost;
    @Nullable
    private BlockPos post, bed;
    private static long told = -9999;

    /** From an hour before the first round until the night has been survived. */
    static boolean danger(ServerLevel level, WorldData d) {
        if (d.core == null || !DeadHorizon.isOverworld(level)) return false;
        long time = level.getDayTime() % 24000L;
        return d.state != WaveManager.State.IDLE || time >= 12000 && time < 13100 && WaveManager.waveDue(d, WaveManager.day(level));
    }

    /** @return true while asleep */
    private boolean shelter(ServerLevel level, WorldData d) {
        if (!sheltered) {
            if (trip == 3) unload(level, d);
            trip = 0;
            sheltered = true;
            setInvisible(false);
            setNoGravity(false);
            getNavigation().stop();
            // those who can help tonight stay up
            if (job() != Job.GUARD && job() != Job.MEDIC && job() != Job.MECHANIC) bed = freeBed(level, d);
            if (bed == null) warp(level, post = beside(level, d.core));
            long now = level.getGameTime();
            if (now - told > 2400 || now < told) {
                told = now;
                WaveManager.say(level, Component.translatable("msg.deadhorizon.shelter").withStyle(ChatFormatting.AQUA));
            }
        }
        if (bed != null) {
            if (isSleeping()) return true;
            var s = level.getBlockState(bed);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock && !s.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)) {
                puff(level);
                startSleeping(bed);
                return true;
            }
            bed = null; // somebody broke it or lies in it
        }
        if (post == null) warp(level, post = beside(level, d.core));
        else if (tickCount % 10 == 0 && position().distanceToSqr(Vec3.atBottomCenterOf(post)) > 1.2) {
            if (tickCount % 40 == 0) post = beside(level, d.core);
            warp(level, post);
        }
        getNavigation().stop();
        return false;
    }

    private void leaveShelter() {
        if (isSleeping()) stopSleeping();
        sheltered = false;
        post = bed = null;
    }

    /** Nobody wanders while the sheltering lasts; looking and shooting still work. */
    @Override
    protected void updateControlFlags() {
        super.updateControlFlags();
        if (!sheltered) return;
        goalSelector.setControlFlag(Goal.Flag.MOVE, false);
        goalSelector.setControlFlag(Goal.Flag.JUMP, false);
        if (isSleeping()) goalSelector.setControlFlag(Goal.Flag.LOOK, false);
    }

    private void puff(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 10, 0.3, 0.6, 0.3, 0.02);
    }

    private void warp(ServerLevel level, BlockPos to) {
        puff(level);
        if (isSleeping()) stopSleeping();
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        puff(level);
        level.playSound(null, to, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.3F, 1.5F);
    }

    /** A bed under a roof that belongs to no player and to nobody else. */
    @Nullable
    private BlockPos freeBed(ServerLevel level, WorldData d) {
        List<BlockPos> taken = new java.util.ArrayList<>();
        for (Survivor s : level.getEntitiesOfClass(Survivor.class, new AABB(d.core).inflate(64), s -> s != this && s.bed != null)) taken.add(s.bed);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) if (p.getRespawnPosition() != null) taken.add(p.getRespawnPosition());
        int reach = Math.max(24, Math.min(48, CoreBlock.radius(d.coreLevel)));
        return level.getPoiManager().getInRange(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.HOME), d.core, reach, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                .map(net.minecraft.world.entity.ai.village.poi.PoiRecord::getPos)
                .filter(q -> level.isLoaded(q) && !level.canSeeSky(q.above()) && level.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.BedBlock && !level.getBlockState(q).getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED))
                .filter(q -> taken.stream().noneMatch(t -> t.distSqr(q) < 2.1))
                .min(java.util.Comparator.comparingDouble(q -> q.distSqr(d.core))).map(BlockPos::immutable).orElse(null);
    }

    /** The nearest free place on the floor around the core that can be seen from it, or the top of the core itself. */
    private BlockPos beside(ServerLevel level, BlockPos core) {
        List<BlockPos> taken = new java.util.ArrayList<>();
        for (Survivor s : level.getEntitiesOfClass(Survivor.class, new AABB(core).inflate(10), s -> s != this && s.isAlive())) taken.add(s.post != null ? s.post : s.blockPosition());
        BlockPos best = null;
        double near = 1e9;
        Vec3 from = Vec3.atCenterOf(core).add(0, 0.9, 0);
        for (BlockPos q : BlockPos.betweenClosed(core.offset(-4, -1, -4), core.offset(4, 1, 4))) {
            double dist = q.distSqr(core) + Math.abs(q.getY() - core.getY()) * 3;
            if (dist >= near || q.getX() == core.getX() && q.getZ() == core.getZ() || taken.contains(q)) continue;
            if (!stands(level, q) || !level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) continue;
            Vec3 eye = Vec3.atBottomCenterOf(q).add(0, 1.5, 0);
            if (level.clip(new net.minecraft.world.level.ClipContext(from, eye, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            near = dist;
            best = q.immutable();
        }
        return best != null ? best : core.above();
    }

    private static boolean stands(ServerLevel level, BlockPos q) {
        for (int i = 0; i < 2; i++) {
            var s = level.getBlockState(q.above(i));
            if (!s.getCollisionShape(level, q.above(i)).isEmpty() || !s.getFluidState().isEmpty() || s.getBlock() instanceof TrapBlock) return false;
        }
        return true;
    }

    /** For the radio: whether there is a way to the core from here on foot. */
    boolean canWalk(BlockPos core) {
        setOnGround(true);
        var path = getNavigation().createPath(core, 2);
        return path != null && path.canReach();
    }

    void dropIn(ServerLevel level, BlockPos core) {
        warp(level, beside(level, core));
        there = true;
    }

    // ---------------------------------------------------------------- errands

    /** @return true while on the way, so that nothing else pulls at them */
    private boolean help(ServerLevel level, WorldData d) {
        long now = level.getGameTime();
        if (trip == 0) {
            if (asked != null) {
                if (tickCount % 20 == 0 && now > until) { // no answer
                    spawnAtLocation(getMainHandItem().copy()).setPickUpDelay(60);
                    setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    asked = null;
                    until = now + 200;
                }
                return false;
            }
            if (!getMainHandItem().isEmpty()) { // the world was closed before the answer
                spawnAtLocation(getMainHandItem().copy());
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            if (tickCount % 10 == 0 && thrown(level)) return false;
            if (task == REST || now < until || tickCount % 20 != 0 || d.state != WaveManager.State.IDLE || level.getDayTime() % 24000L > 10500 || getHealth() < getMaxHealth() * 0.5F) return false;
            double a = random.nextDouble() * Math.PI * 2;
            way = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, d.core.offset((int) (Math.cos(a) * 26), 0, (int) (Math.sin(a) * 26)));
            trip = 1;
            until = now + 320;
            clearRestriction();
            return true;
        }
        if (trip == 1) {
            if (way == null) way = blockPosition().offset(12, 0, 0);
            if (tickCount % 20 == 0) getNavigation().moveTo(way.getX() + 0.5, way.getY(), way.getZ() + 0.5, 1.15);
            if (now < until && blockPosition().distSqr(d.core) < 22 * 22) return true;
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 10, 0.3, 0.6, 0.3, 0.02);
            hide(true);
            trip = 2;
            until = now + time(d);
            return true;
        }
        if (tickCount % 20 == 0) getNavigation().moveTo(d.core.getX() + 0.5, d.core.getY(), d.core.getZ() + 0.5, 1.15);
        if (now < until && blockPosition().distSqr(d.core) > 26) return true;
        unload(level, d);
        return false;
    }

    private void hide(boolean on) {
        entityData.set(STATE, on ? AWAY : HOME);
        setInvisible(on);
        setCustomNameVisible(!on);
        setNoGravity(on);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public boolean isPickable() {
        return state() != AWAY && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return state() != AWAY && !sheltered && super.isPushable();
    }

    /** What was thrown at their feet is picked up, then they ask. */
    private boolean thrown(ServerLevel level) {
        for (net.minecraft.world.entity.item.ItemEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, getBoundingBox().inflate(2.6, 1.5, 2.6), e -> e.isAlive() && !e.getItem().isEmpty())) {
            if (!(e.getOwner() instanceof ServerPlayer p) || p.distanceToSqr(this) > 100 || e.getAge() > 200) continue;
            setItemSlot(EquipmentSlot.MAINHAND, e.getItem().copyWithCount(1));
            setGuaranteedDrop(EquipmentSlot.MAINHAND);
            e.getItem().shrink(1);
            if (e.getItem().isEmpty()) e.discard();
            else e.setItem(e.getItem().copy());
            asked = p.getUUID();
            until = level.getGameTime() + 700;
            playSound(SoundEvents.ITEM_PICKUP, 0.7F, 1F);
            getLookControl().setLookAt(p, 60F, 60F);
            p.sendSystemMessage(Component.literal(getName().getString() + ": ").withStyle(ChatFormatting.AQUA).append(Component.translatable("talk.deadhorizon.ask", getMainHandItem().getHoverName()).withStyle(ChatFormatting.WHITE)));
            sheet(p, 2);
            return true;
        }
        return false;
    }

    /** How many of a thing one trip brings and how many minutes it takes; null when nobody would find it. */
    @Nullable
    static int[] seek(ItemStack s) {
        Item i = s.getItem();
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getPath();
        boolean ours = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(DeadHorizon.ID);
        if (s.isEmpty() || i.getRarity(new ItemStack(i)) != net.minecraft.world.item.Rarity.COMMON || i instanceof GunItem || i instanceof net.minecraft.world.item.SpawnEggItem || i instanceof BackpackItem) return null;
        for (String no : "netherite ancient_debris beacon spawner portal bedrock totem elytra trident star shulker dragon wither heart command barrier structure jigsaw reinforced sculk void ember abyss gene_core microchip perk skin_ frame robot core vault strongbox seal deep old_map disc debug light_block petrified player_head conduit budding enchanted experience_bottle".split(" ")) if (id.contains(no)) return null;
        if (ours) {
            if (id.startsWith("ammo_50")) return new int[]{4, 7};
            if (id.startsWith("ammo_") || id.equals("nails") || id.equals("steel_bolt")) return new int[]{26, 4};
            return switch (id) {
                case "scrap" -> new int[]{20, 3};
                case "steel_ingot" -> new int[]{5, 5};
                case "parts" -> new int[]{3, 5};
                case "cloth" -> new int[]{8, 3};
                case "herb", "chemicals", "tissue" -> new int[]{3, 4};
                case "fuel", "grenade", "bandage" -> new int[]{2, 4};
                case "battery", "medkit", "suppressant", "silver_ingot", "cryo_cell", "saw_blade" -> new int[]{1, 6};
                case "serum", "rare_herb" -> new int[]{1, 9};
                case "sandbags", "barricade", "wall_wood", "spikes" -> new int[]{4, 4};
                default -> null;
            };
        }
        if (id.contains("diamond")) return id.equals("diamond") ? new int[]{1, 9} : null;
        if (id.contains("emerald")) return id.equals("emerald") ? new int[]{2, 8} : null;
        if (i.getMaxStackSize() == 1) return i instanceof net.minecraft.world.item.PotionItem ? null : new int[]{1, 6};
        if (i instanceof net.minecraft.world.item.BlockItem b) {
            float hard = b.getBlock().defaultDestroyTime();
            if (hard < 0 || id.endsWith("_block") && (id.contains("iron") || id.contains("gold") || id.contains("copper") || id.contains("lapis") || id.contains("coal") || id.contains("redstone") || id.contains("raw_"))) return null;
            return hard > 20 ? new int[]{3, 8} : id.contains("ore") ? new int[]{4, 6} : new int[]{24, 3};
        }
        if (id.contains("ingot") || id.startsWith("raw_")) return new int[]{id.contains("gold") ? 3 : 6, 5};
        if (i.isEdible()) return new int[]{id.contains("golden") ? 2 : 6, id.contains("golden") ? 6 : 3};
        if (id.equals("blaze_rod") || id.equals("ender_pearl") || id.equals("ghast_tear")) return new int[]{1, 9};
        return new int[]{8, 4};
    }

    private int time(WorldData d) {
        int[] s = task == ITEM ? seek(wanted) : null;
        double minutes = s != null ? s[1] : task == BUILD ? 3 : task == FOOD ? 2.5 : 2;
        return (int) (minutes * 1200 * (1.15 - 0.15 * skill) * (0.85 + random.nextDouble() * 0.3));
    }

    /** Dusty, sometimes hurt, with something in their arms. */
    private void back(ServerLevel level, WorldData d) {
        if (d.core == null) return;
        found.clear();
        gather(level, d);
        hide(false);
        trip = 3;
        until = level.getGameTime() + 500;
        int[] s = task == ITEM ? seek(wanted) : null;
        int risk = (s == null ? 6 : 4 + s[1] * 3) - skill * 2;
        if (random.nextInt(100) < risk) {
            setHealth(Math.max(8F, getHealth() * 0.45F));
            WaveManager.say(level, Component.translatable("msg.deadhorizon.hurt_trip", getName()).withStyle(ChatFormatting.GOLD));
        }
        if (sick == 0 && random.nextInt(100) < 3 && (s != null && s[1] > 4)) {
            sick = 30000;
            WaveManager.say(level, Component.translatable("msg.deadhorizon.sick", getName(), sick / 1200).withStyle(ChatFormatting.GOLD));
        }
    }

    private void gather(ServerLevel level, WorldData d) {
        switch (task) {
            case FOOD -> {
                Item[] food = {Items.BREAD, Items.APPLE, Items.COOKED_CHICKEN, Items.BAKED_POTATO, Items.CARROT, Items.COOKED_BEEF, Items.COOKED_COD, Items.PUMPKIN_PIE};
                for (int i = 0; i < 1 + skill; i++) found.add(st(food[random.nextInt(food.length)], 2 + random.nextInt(3)));
                if (random.nextInt(12) < skill) found.add(st(Items.GOLDEN_CARROT, 2));
            }
            case BUILD -> {
                int sent = 0;
                for (Cost c : Blueprints.cost(design, atHome(level, d, Job.MECHANIC))) {
                    int miss = c.count() - d.countStored(c.item());
                    if (miss <= 0 || sent >= 2 || seek(new ItemStack(c.item())) == null) continue;
                    int[] s = seek(new ItemStack(c.item()));
                    found.add(st(c.item(), Math.min(c.item().getMaxStackSize(), Math.min(miss, s[0] * (1 + skill)))));
                    sent++;
                }
                if (sent == 0) {
                    WaveManager.say(level, Component.literal(getName().getString() + ": ").withStyle(ChatFormatting.AQUA).append(Component.translatable("talk.deadhorizon.enough", Component.translatable("plan.deadhorizon." + Blueprints.IDS[design])).withStyle(ChatFormatting.WHITE)));
                    task = TRASH;
                    gather(level, d);
                }
            }
            case ITEM -> {
                int[] s = seek(wanted);
                if (s == null) {
                    task = TRASH;
                    gather(level, d);
                } else if (random.nextInt(100) < 58 + skill * 13 - s[1] * 2) found.add(new ItemStack(wanted.getItem(), Math.min(wanted.getMaxStackSize(), Math.max(1, Math.round(s[0] * (0.7F + 0.3F * skill))))));
                else found.add(st(Items.STICK, 2)); // no luck today
            }
            default -> {
                for (int i = 0; i < 2 + skill; i++) {
                    int x = random.nextInt(100);
                    found.add(x < 20 ? st(DeadHorizon.SCRAP.get(), 4 + random.nextInt(6)) : x < 34 ? st(DeadHorizon.CLOTH.get(), 2 + random.nextInt(3)) : x < 46 ? st(Items.COPPER_INGOT, 2 + random.nextInt(4)) : x < 58 ? st(Items.COAL, 3 + random.nextInt(4)) : x < 68 ? st(Items.IRON_INGOT, 1 + random.nextInt(3)) : x < 76 ? st(Items.GUNPOWDER, 1 + random.nextInt(3)) : x < 83 ? st(DeadHorizon.CHEMICALS.get(), 1) : x < 89 ? st(Items.LEATHER, 1 + random.nextInt(2)) : x < 94 ? st(Items.REDSTONE, 3) : x < 98 ? st(DeadHorizon.PARTS.get(), 1) : st(DeadHorizon.BATTERY.get(), 1));
                }
            }
        }
    }

    private void unload(ServerLevel level, WorldData d) {
        trip = 0;
        until = level.getGameTime() + 500 + random.nextInt(500);
        restrictTo(d.core, 11);
        if (found.isEmpty()) return;
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        boolean nothing = task == ITEM && !wanted.isEmpty() && found.stream().noneMatch(s -> s.is(wanted.getItem()));
        for (ItemStack s : found) {
            if (!list.getSiblings().isEmpty()) list.append(", ");
            list.append(s.getCount() + " ").append(s.getHoverName());
            ItemStack left = d.storage.addItem(s);
            if (!left.isEmpty()) spawnAtLocation(left);
        }
        found.clear();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.8, getZ(), 6, 0.3, 0.2, 0.3, 0);
        playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1F, 1F);
        Component c = nothing ? Component.translatable("msg.deadhorizon.trip_none", getName(), wanted.getHoverName()).withStyle(ChatFormatting.GRAY) : Component.translatable("msg.deadhorizon.trip_back", getName(), list).withStyle(ChatFormatting.GREEN);
        for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(d.core) < 64 * 64) p.displayClientMessage(c, task != ITEM);
    }

    /** For tests: how they are and what they are doing. */
    String describe() {
        return getName().getString() + " job " + job() + " state " + state() + " task " + task + " trip " + trip + " wait " + (until - level().getGameTime()) + " skill " + skill + " sick " + sick + " hp " + Math.round(getHealth()) + " wants " + wanted.getItem() + " asked " + (asked != null) + " shelter " + sheltered + " bed " + (bed != null) + " sleeps " + isSleeping() + " there " + there + " at " + blockPosition().toShortString() + "; ";
    }

    /** For tests: whoever is away comes back now. */
    void rush() {
        until = Math.min(until, level().getGameTime() + 5);
    }

    /** Zombies hunt everyone who left their hiding place. */
    static boolean prey(LivingEntity e) {
        return e instanceof Survivor s && !s.sheltered && (s.state() == HOME || s.state() == FOLLOWING);
    }
}
