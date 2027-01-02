package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Blades, the tools of a thief and the relics. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID)
public final class Loot9 {
    private Loot9() {}

    private static final Map<UUID, Long> CLOAK = new HashMap<>();
    private static final Map<UUID, Integer> FAST = new HashMap<>();
    private static final Map<UUID, int[]> SOULS = new HashMap<>();
    private static final Map<UUID, Long> SHADOW = new HashMap<>();
    private static final Map<UUID, Vec3> WAS = new HashMap<>();
    private static final List<Object[]> DOLLS = new ArrayList<>(); // stand, ends at
    private static boolean busy;

    static void reset() {
        CLOAK.clear();
        FAST.clear();
        SOULS.clear();
        SHADOW.clear();
        WAS.clear();
        DOLLS.clear();
    }

    // ---------------------------------------------------------------- blades

    public enum Blade {
        FIRE(8, -2.3F), ICE(8, -2.3F), BOLT(8, -2.3F), VENOM(7, -2.1F), SHADOW(9, -2.2F), TWIN(3, -0.9F), GREAT(18, -3.1F), LASER(12, -2.1F), CHAIN(8, -2.5F), SOUL(9, -2.3F), DAGGER(4, -1.5F), FIST(6, -1.8F), SPEAR(9, -2.7F), AXE(9, -2.8F);

        final int damage;
        final float speed;

        Blade(int damage, float speed) {
            this.damage = damage;
            this.speed = speed;
        }

        boolean held() {
            return this == GREAT || this == LASER;
        }
    }

    private static void hit(ServerPlayer p, LivingEntity e, float amount) {
        e.invulnerableTime = 0;
        busy = true;
        try {
            e.hurt(p.damageSources().playerAttack(p), amount * grow(p));
        } finally {
            busy = false;
        }
        e.invulnerableTime = 0;
    }

    /** Blades keep up with the core, so they stay useful late. */
    static float grow(ServerPlayer p) {
        return 1 + 0.13F * WorldData.get(p.serverLevel()).coreLevel;
    }

    private static List<LivingEntity> foes(Level l, Vec3 at, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), x -> x instanceof Enemy && x.isAlive() && x.position().distanceToSqr(at) < (r + 1) * (r + 1));
    }

    @Nullable
    private static LivingEntity aimed(ServerPlayer p, double far) {
        LivingEntity best = null;
        double most = 0.94;
        for (LivingEntity e : foes(p.level(), p.getEyePosition(), far)) {
            double d = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (d > most && p.hasLineOfSight(e)) {
                most = d;
                best = e;
            }
        }
        return best;
    }

    private static boolean heavy(LivingEntity e) {
        return e instanceof Guard || e instanceof HordeZombie z && z.kind.heavy();
    }

    public static class Sword extends SwordItem {
        public final Blade kind;

        public Sword(Blade k, Tier t) {
            super(t, k.damage, k.speed, new Properties().fireResistant().rarity(k == Blade.DAGGER || k == Blade.FIST || k == Blade.AXE ? Rarity.RARE : Rarity.EPIC));
            kind = k;
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> lines, TooltipFlag f) {
            lines.add(Component.translatable("tip.deadhorizon.blade_core").withStyle(ChatFormatting.DARK_AQUA));
        }

        @Override
        public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity who) {
            if (who instanceof ServerPlayer p && !busy) {
                ServerLevel l = p.serverLevel();
                CompoundTag t = e.getPersistentData();
                switch (kind) {
                    case FIRE -> {
                        e.setSecondsOnFire(6);
                        l.sendParticles(ParticleTypes.FLAME, e.getX(), e.getY() + 1, e.getZ(), 14, 0.3, 0.5, 0.3, 0.05);
                        if (l.random.nextInt(3) == 0) Zones.fire(l, e.position(), 1.2, 60, p);
                    }
                    case ICE -> {
                        int n = t.getInt("dhFrost") + 1;
                        t.putInt("dhFrost", n % 3);
                        e.setTicksFrozen(Math.min(300, e.getTicksFrozen() + 100));
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                        l.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.5, 0.3, 0.03);
                        if (n >= 3) {
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, heavy(e) ? 30 : 70, heavy(e) ? 3 : 20));
                            hit(p, e, 12F);
                            Net.burst(l, e.position().add(0, 1, 0), 1, 0x9FE4FF, 1.6F);
                            l.playSound(null, e.blockPosition(), ModSounds.get("ice.break"), SoundSource.PLAYERS, 1F, 1.2F);
                        }
                    }
                    case BOLT -> {
                        busy = true;
                        SentryBlockEntity.chain(l, p.getEyePosition().add(0, -0.3, 0), e, 5, 9F * grow(p), p);
                        busy = false;
                        l.playSound(null, p.blockPosition(), ModSounds.get("tesla.zap"), SoundSource.PLAYERS, 0.6F, 1.3F);
                    }
                    case VENOM -> {
                        int n = e.hasEffect(MobEffects.WITHER) ? Math.min(7, t.getInt("dhVenom") + 1) : 0;
                        t.putInt("dhVenom", n);
                        e.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, n));
                        l.sendParticles(ParticleTypes.ITEM_SLIME, e.getX(), e.getY() + 1, e.getZ(), 4 + n * 2, 0.3, 0.5, 0.3, 0.02);
                    }
                    case TWIN -> e.invulnerableTime = 0;
                    case FIST -> {
                        if (!heavy(e)) {
                            Vec3 v = e.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                            e.setDeltaMovement(v.x * 1.7, 0.55, v.z * 1.7);
                            e.hurtMarked = true;
                        }
                        l.playSound(null, e.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.3F);
                        Net.burst(l, e.position().add(0, 1, 0), 1, 0xFFE0A0, 1.2F);
                    }
                    case GREAT, LASER -> {
                        for (LivingEntity x : foes(l, e.position(), 2.4)) if (x != e) hit(p, x, kind == Blade.GREAT ? 10F : 7F);
                    }
                    case SOUL -> l.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 4, 0.3, 0.4, 0.3, 0.03);
                    default -> {
                    }
                }
            }
            return super.hurtEnemy(s, e, who);
        }

        @Override
        public UseAnim getUseAnimation(ItemStack s) {
            return kind == Blade.LASER ? UseAnim.BLOCK : kind == Blade.GREAT ? UseAnim.BOW : UseAnim.NONE;
        }

        @Override
        public int getUseDuration(ItemStack s) {
            return kind.held() ? 72000 : 0;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player who, InteractionHand hand) {
            ItemStack s = who.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
            if (kind.held()) {
                who.startUsingItem(hand);
                return InteractionResultHolder.consume(s);
            }
            if (!(who instanceof ServerPlayer p)) return kind == Blade.FIRE || kind == Blade.SHADOW || kind == Blade.CHAIN || kind == Blade.SPEAR || kind == Blade.AXE ? InteractionResultHolder.success(s) : InteractionResultHolder.pass(s);
            ServerLevel l = p.serverLevel();
            if (Downed.is(p)) return InteractionResultHolder.fail(s);
            switch (kind) {
                case FIRE -> {
                    Vec3 v = p.getLookAngle().multiply(1, 0, 1).normalize();
                    for (int i = 1; i < 8; i++) Zones.fire(l, Lairs.ground(l, BlockPos.containing(p.position().add(v.scale(i * 1.5)))).getCenter().add(0, -0.45, 0), 1.3, 90, p);
                    l.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1F, 0.7F);
                    p.getCooldowns().addCooldown(this, 90);
                }
                case SHADOW -> {
                    LivingEntity e = aimed(p, 16);
                    if (e == null) return InteractionResultHolder.fail(s);
                    Vec3 back = e.position().subtract(Vec3.directionFromRotation(0, e.yBodyRot).scale(e.getBbWidth() / 2 + 1.1));
                    if (!l.noCollision(p, p.getBoundingBox().move(back.subtract(p.position())))) back = e.position().add(p.position().subtract(e.position()).normalize().scale(e.getBbWidth() / 2 + 1));
                    if (!l.noCollision(p, p.getBoundingBox().move(back.subtract(p.position())))) return InteractionResultHolder.fail(s);
                    l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
                    double yaw = Math.toDegrees(Math.atan2(e.getZ() - back.z, e.getX() - back.x)) - 90;
                    p.teleportTo(l, back.x, back.y, back.z, (float) yaw, 5F);
                    p.fallDistance = 0;
                    SHADOW.put(p.getUUID(), l.getGameTime() + 50);
                    l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.5F);
                    p.getCooldowns().addCooldown(this, 80);
                }
                case CHAIN -> {
                    LivingEntity e = aimed(p, 18);
                    if (e == null) return InteractionResultHolder.fail(s);
                    Net.beam(l, p.getId(), p.getEyePosition().add(0, -0.3, 0), List.of(e.getBoundingBox().getCenter()), 0xC0C8D0, 0.06F);
                    hit(p, e, 7F);
                    if (!heavy(e)) {
                        Vec3 v = p.position().subtract(e.position());
                        double far = Math.max(1, v.horizontalDistance());
                        e.setDeltaMovement(v.x / far * Math.min(2.2, far * 0.19), 0.4, v.z / far * Math.min(2.2, far * 0.19));
                        e.hurtMarked = true;
                    }
                    l.playSound(null, p.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 0.8F);
                    p.getCooldowns().addCooldown(this, 45);
                }
                case SPEAR, AXE -> {
                    Thrown.toss(p, kind == Blade.SPEAR ? Thrown.Kind.SPEAR : Thrown.Kind.AXE, s, kind == Blade.SPEAR ? 2.4F : 1.7F, kind == Blade.SPEAR ? 24F * grow(p) : 19F);
                    l.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1F, kind == Blade.SPEAR ? 0.8F : 1.3F);
                    p.getCooldowns().addCooldown(this, kind == Blade.SPEAR ? 34 : 26);
                    s.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(hand));
                }
                default -> {
                    return InteractionResultHolder.pass(s);
                }
            }
            p.swing(hand, true);
            return InteractionResultHolder.success(s);
        }

        @Override
        public void releaseUsing(ItemStack s, Level level, LivingEntity who, int left) {
            if (kind != Blade.GREAT || !(who instanceof ServerPlayer p)) return;
            int held = getUseDuration(s) - left;
            if (held < 14) return;
            ServerLevel l = p.serverLevel();
            float power = Math.min(1F, held / 30F);
            Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize(), at = p.position().add(look.scale(2.4));
            for (LivingEntity x : foes(l, at, 3.4)) {
                if (x instanceof HordeZombie z) z.breakDoor();
                hit(p, x, 34F * power);
                if (!heavy(x)) {
                    x.setDeltaMovement(look.x * 0.9, 0.5, look.z * 0.9);
                    x.hurtMarked = true;
                }
            }
            Net.burst(l, at.add(0, 0.3, 0), 1, 0xFFD080, 3.6F);
            l.playSound(null, p.blockPosition(), ModSounds.get("omega.stomp"), SoundSource.PLAYERS, 0.8F, 1.6F);
            p.swing(InteractionHand.MAIN_HAND, true);
            p.getCooldowns().addCooldown(this, 40);
            s.hurtAndBreak(2, p, x -> x.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return false;
        }
    }

    public static class Mirror extends Item {
        public Mirror() {
            super(new Properties().durability(900).rarity(Rarity.RARE));
        }

        @Override
        public UseAnim getUseAnimation(ItemStack s) {
            return UseAnim.BLOCK;
        }

        @Override
        public int getUseDuration(ItemStack s) {
            return 72000;
        }

        @Override
        public boolean canPerformAction(ItemStack s, net.minecraftforge.common.ToolAction a) {
            return net.minecraftforge.common.ToolActions.DEFAULT_SHIELD_ACTIONS.contains(a);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
            p.startUsingItem(hand);
            return InteractionResultHolder.consume(p.getItemInHand(hand));
        }
    }

    // ---------------------------------------------------------------- what a thief carries

    public static class Boots extends ArmorItem {
        public Boots() {
            super(ArmorMaterials.IRON, Type.BOOTS, new Properties().rarity(Rarity.RARE));
        }

        @Override
        public String getArmorTexture(ItemStack s, Entity e, EquipmentSlot slot, String type) {
            return DeadHorizon.ID + ":textures/models/armor/silent_layer_1.png";
        }
    }

    public enum Trick { CLOAK, GOGGLES, BOX, DOLL, SILENCER, ROPE, GLOVE, POWDER, WATCH }

    public static class Gadget extends Item {
        public final Trick kind;

        public Gadget(Trick k) {
            super(k == Trick.DOLL || k == Trick.SILENCER || k == Trick.ROPE || k == Trick.POWDER ? new Properties().stacksTo(16) : new Properties().stacksTo(1).rarity(Rarity.RARE));
            kind = k;
        }

        @Override
        public int getUseDuration(ItemStack s) {
            return kind == Trick.BOX ? 72000 : 0;
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack s, Player who, LivingEntity e, InteractionHand hand) {
            if (kind != Trick.GLOVE || !(e instanceof Guard g)) return InteractionResult.PASS;
            if (who instanceof ServerPlayer p) {
                if (g.robbed() || g.statue()) p.displayClientMessage(Component.translatable("msg.deadhorizon.pocket_empty"), true);
                else if (!g.pick(p)) p.displayClientMessage(Component.translatable("msg.deadhorizon.pocket_back"), true);
                else {
                    List<ItemStack> out = new ArrayList<>();
                    out.add(new ItemStack(DeadHorizon.VAULT_KEY.get()));
                    out.add(new ItemStack(DeadHorizon.SILVER.get(), 2 + p.getRandom().nextInt(4)));
                    for (ItemStack x : out) if (!p.getInventory().add(x)) p.drop(x, false);
                    p.inventoryMenu.broadcastChanges();
                    p.displayClientMessage(Component.translatable("msg.deadhorizon.pocket").withStyle(ChatFormatting.GREEN), true);
                    p.playNotifySound(SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 1F, 1F);
                }
            }
            return InteractionResult.sidedSuccess(who.level().isClientSide);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player who, InteractionHand hand) {
            ItemStack s = who.getItemInHand(hand);
            if (kind == Trick.GLOVE) return InteractionResultHolder.pass(s);
            if (kind == Trick.BOX) {
                who.startUsingItem(hand);
                return InteractionResultHolder.consume(s);
            }
            if (!(who instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
            if (Downed.is(p)) return InteractionResultHolder.fail(s);
            ServerLevel l = p.serverLevel();
            boolean spent = false;
            switch (kind) {
                case CLOAK -> {
                    CLOAK.put(p.getUUID(), l.getGameTime() + 240);
                    p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 240, 0, false, false, true));
                    for (HordeZombie z : l.getEntitiesOfClass(HordeZombie.class, p.getBoundingBox().inflate(40), z -> z.getTarget() == p && !z.kind.boss())) z.setTarget(null);
                    for (Guard g : l.getEntitiesOfClass(Guard.class, p.getBoundingBox().inflate(40), g -> g.distanceTo(p) > 4)) g.forget();
                    l.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1, p.getZ(), 24, 0.3, 0.7, 0.3, 0.03);
                    l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1F, 1.2F);
                    p.getCooldowns().addCooldown(this, 1100);
                }
                case GOGGLES -> {
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(26), x -> x != p && x.isAlive())) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 110, 0, false, false));
                    List<BlockPos> at = new ArrayList<>();
                    int r = 26;
                    for (int cx = (p.getBlockX() - r) >> 4; cx <= (p.getBlockX() + r) >> 4; cx++) for (int cz = (p.getBlockZ() - r) >> 4; cz <= (p.getBlockZ() + r) >> 4; cz++) {
                        var c = l.getChunkSource().getChunkNow(cx, cz);
                        if (c != null) c.getBlockEntities().forEach((q, be) -> {
                            if (at.size() < 24 && be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity && q.distSqr(p.blockPosition()) < r * r) at.add(q);
                        });
                    }
                    if (!at.isEmpty()) Net.to(p, new Net.Glow(at, Component.translatable("gui.deadhorizon.chest_here")));
                    p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.8F);
                    p.getCooldowns().addCooldown(this, 600);
                }
                case DOLL -> {
                    ArmorStand a = new ArmorStand(l, p.getX() + p.getLookAngle().x, p.getY(), p.getZ() + p.getLookAngle().z);
                    a.setYRot(p.getYRot() + 180);
                    ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                    head.getOrCreateTag().putString("SkullOwner", p.getGameProfile().getName());
                    a.setItemSlot(EquipmentSlot.HEAD, head);
                    a.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
                    a.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
                    a.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
                    a.addTag("dhdoll");
                    l.addFreshEntity(a);
                    DOLLS.add(new Object[]{a, l.getGameTime() + 320});
                    l.playSound(null, a.blockPosition(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 1F, 1F);
                    p.getCooldowns().addCooldown(this, 60);
                    spent = true;
                }
                case SILENCER -> {
                    if (!Heist.silence(l, p.blockPosition())) {
                        p.displayClientMessage(Component.translatable("msg.deadhorizon.quiet_already"), true);
                        return InteractionResultHolder.fail(s);
                    }
                    l.playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 1.2F);
                    spent = true;
                }
                case ROPE -> {
                    if (Heist.inside(l, p.blockPosition()) < 0 || Downed.is(p)) {
                        p.displayClientMessage(Component.translatable("msg.deadhorizon.rope_where"), true);
                        return InteractionResultHolder.fail(s);
                    }
                    l.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.7, 0.3, 0.03);
                    BlockPos at = Heist.altar(l, p.blockPosition());
                    out(l, p, at == null ? p.blockPosition() : at);
                    spent = true;
                }
                case POWDER -> {
                    Heist.dust(l, p.blockPosition(), 18, 700);
                    l.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 50, 3, 1, 3, 0.05);
                    l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.5F);
                    p.getCooldowns().addCooldown(this, 20);
                    spent = true;
                }
                case WATCH -> {
                    for (LivingEntity e : foes(l, p.position(), 24)) {
                        if (e instanceof Guard g) {
                            g.pause(80);
                            continue;
                        }
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, heavy(e) ? 4 : 20, false, false));
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, heavy(e) ? 2 : 20, false, false));
                        e.setDeltaMovement(0, e.getDeltaMovement().y * 0.2, 0);
                    }
                    Net.burst(l, p.position().add(0, 1, 0), 1, 0xFFF0B0, 14F);
                    l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5F, 1.6F);
                    p.getCooldowns().addCooldown(this, 1500);
                }
                default -> {
                }
            }
            if (spent && !p.getAbilities().instabuild) s.shrink(1);
            p.swing(hand, true);
            return InteractionResultHolder.success(s);
        }
    }

    private static void out(ServerLevel l, ServerPlayer p, BlockPos at) {
        for (int i = 0; i < 80; i++) {
            double a = l.random.nextDouble() * Math.PI * 2, r = 46 + i * 0.3;
            BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
            if (!l.getFluidState(q.below()).isEmpty() || Heist.inside(l, q) >= 0) continue;
            p.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            p.fallDistance = 0;
            l.playSound(null, q, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 0.8F);
            return;
        }
    }

    // ---------------------------------------------------------------- relics

    public static class Relic extends Item {
        /** 0 eye, 1 golden hand, 2 ring of blood. */
        public final int k;

        public Relic(int k) {
            super(new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
            this.k = k;
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return true;
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> lines, TooltipFlag f) {
            lines.add(Component.translatable("tip.deadhorizon.relic").withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(Component.translatable("tip.deadhorizon.relic_case" + k).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    static boolean has(Player p, int k) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).getItem() instanceof Relic r && r.k == k) return true;
        return false;
    }

    private static boolean carries(Player p, Item it) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(it)) return true;
        return false;
    }

    // ---------------------------------------------------------------- hiding

    /** Under the cloak, or still inside the crate. */
    static boolean hidden(Player p) {
        if (CLOAK.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime()) return true;
        return boxed(p) && p.getDeltaMovement().horizontalDistanceSqr() < 0.002 && Guard.NOISE.getOrDefault(p.getUUID(), 0.0) < 0.1;
    }

    public static boolean boxed(Player p) {
        return p.isUsingItem() && p.getUseItem().getItem() instanceof Gadget g && g.kind == Trick.BOX;
    }

    static void player(ServerPlayer p) {
        Heist.player(p);
        if (p.tickCount % 5 == 0) {
            Vec3 was = WAS.put(p.getUUID(), p.position());
            double v = was == null ? 0 : p.position().subtract(was).horizontalDistance() / 5;
            boolean soft = p.getItemBySlot(EquipmentSlot.FEET).is(DeadHorizon.SILENT_BOOTS.get());
            double n = v < 0.01 ? 0 : p.isCrouching() ? 1.6 : p.isSprinting() ? 12 : 5.5;
            if (!p.onGround() && v > 0.01) n += 2;
            Guard.NOISE.put(p.getUUID(), soft ? n * 0.25 : Sets.wears(p, GearItems.Armor.HUNTER) ? n * 0.6 : n);
        }
        if (CLOAK.containsKey(p.getUUID()) && CLOAK.get(p.getUUID()) <= p.level().getGameTime()) CLOAK.remove(p.getUUID());
        if (p.tickCount % 20 == 3) {
            ServerLevel l = p.serverLevel();
            if (has(p, 0)) for (LivingEntity e : foes(l, p.position(), 18)) if (e instanceof HordeZombie z && (z.isInvisible() && !z.digging() || z.kind.boss() || z.elite())) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
            if (has(p, 2) && l.isDay() && l.canSeeSky(p.blockPosition()) && !l.isRaining() && DeadHorizon.isOverworld(l) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false));
        }
    }

    static void tick(ServerLevel l) {
        long now = l.getGameTime();
        for (Iterator<Object[]> i = DOLLS.iterator(); i.hasNext(); ) {
            Object[] o = i.next();
            ArmorStand a = (ArmorStand) o[0];
            if (a.level() != l) continue;
            if (!a.isAlive() || now > (Long) o[1]) {
                l.sendParticles(ParticleTypes.POOF, a.getX(), a.getY() + 1, a.getZ(), 12, 0.2, 0.5, 0.2, 0.02);
                a.discard();
                i.remove();
                continue;
            }
            if (now % 15 != 0) continue;
            for (HordeZombie z : l.getEntitiesOfClass(HordeZombie.class, a.getBoundingBox().inflate(20), z -> z.isAlive() && !z.kind.boss() && !z.asleep())) z.setTarget(a);
            for (Guard g : l.getEntitiesOfClass(Guard.class, a.getBoundingBox().inflate(16))) g.curious(a.position(), 75);
        }
    }

    /** What a thrown trick does where it lands. */
    static void land(ServerLevel s, Thrown.Kind k, Vec3 at, @Nullable Entity hit, @Nullable LivingEntity owner) {
        switch (k) {
            case DART -> {
                if (hit instanceof Guard g) g.stun(Guard.STUN);
                else if (hit instanceof HordeZombie z && !z.kind.heavy()) {
                    z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 20));
                    z.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 20));
                    s.sendParticles(ParticleTypes.EFFECT, z.getX(), z.getY() + 2, z.getZ(), 12, 0.2, 0.2, 0.2, 0);
                }
                s.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.6F, 1.6F);
            }
            case COIN -> {
                s.playSound(null, at.x, at.y, at.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.5F, 0.6F);
                s.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.5F, 1.6F);
                Guard.hear(s, at, 20);
                for (HordeZombie z : s.getEntitiesOfClass(HordeZombie.class, new AABB(at, at).inflate(18), z -> !z.asleep() && !z.kind.boss() && z.getTarget() == null)) z.getNavigation().moveTo(at.x, at.y, at.z, 1);
            }
            case STINK -> {
                Zones.smoke(s, at);
                for (Guard g : s.getEntitiesOfClass(Guard.class, new AABB(at, at).inflate(14))) g.forget();
                for (HordeZombie z : s.getEntitiesOfClass(HordeZombie.class, new AABB(at, at).inflate(12), z -> !z.kind.boss())) z.setTarget(null);
                s.sendParticles(ParticleTypes.SNEEZE, at.x, at.y + 0.5, at.z, 60, 2, 0.8, 2, 0.02);
                s.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 1.2F, 1.5F);
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingHurtEvent e) {
        LivingEntity x = e.getEntity();
        if (!(x.level() instanceof ServerLevel l)) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && x instanceof Enemy) {
            float a = e.getAmount();
            if (!busy && e.getSource().getDirectEntity() == p && p.getMainHandItem().getItem() instanceof Sword s) {
                a *= grow(p);
                if (s.kind == Blade.SOUL) a *= 1 + Math.min(100, souls(p)[0]) * 0.015F;
                if (s.kind == Blade.SHADOW && SHADOW.getOrDefault(p.getUUID(), 0L) > l.getGameTime()) {
                    SHADOW.remove(p.getUUID());
                    a *= 2.2F;
                    l.playSound(null, x.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1F, 0.7F);
                }
                if (s.kind == Blade.DAGGER && (x instanceof HordeZombie z && z.asleep() || Vec3.directionFromRotation(0, x.yBodyRot).dot(x.position().subtract(p.position()).multiply(1, 0, 1).normalize()) > 0.35)) {
                    a *= 5;
                    l.sendParticles(ParticleTypes.CRIT, x.getX(), x.getY() + 1.2, x.getZ(), 16, 0.2, 0.3, 0.2, 0.3);
                }
            }
            if (has(p, 0) && l.random.nextInt(5) == 0) {
                a *= 2;
                l.sendParticles(ParticleTypes.ENCHANTED_HIT, x.getX(), x.getY() + x.getBbHeight() * 0.7, x.getZ(), 12, 0.2, 0.3, 0.2, 0.3);
            }
            if (has(p, 2) && p.getHealth() < p.getMaxHealth() && !Downed.is(p)) p.heal(Math.min(1.5F, a * 0.05F));
            e.setAmount(a);
        } else if (e.getSource().getEntity() == null && x instanceof Enemy && !(x instanceof Guard) && shown(l, 0)) e.setAmount(e.getAmount() * 1.12F); // turrets and traps at home
        if (x instanceof Player p && CLOAK.containsKey(p.getUUID()) && e.getSource().getEntity() != null) uncover(p);
    }

    private static boolean shown(ServerLevel l, int k) {
        return DeadHorizon.isOverworld(l) && Devices.shown(l, k);
    }

    private static void uncover(Player p) {
        CLOAK.remove(p.getUUID());
        p.removeEffect(MobEffects.INVISIBILITY);
    }

    private static int[] souls(ServerPlayer p) {
        int day = WaveManager.day(p.serverLevel());
        int[] s = SOULS.computeIfAbsent(p.getUUID(), u -> new int[]{0, day});
        if (s[1] != day) {
            s[0] = 0;
            s[1] = day;
        }
        return s;
    }

    /** The mirror throws it back when it goes up at the right moment; the laser blade stops everything that flies. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void attack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isUsingItem()) return;
        ItemStack s = p.getUseItem();
        DamageSource d = e.getSource();
        if (d.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || d.getEntity() == null) return;
        if (p.getLookAngle().dot(d.getEntity().position().add(0, 1, 0).subtract(p.getEyePosition()).normalize()) < 0.2) return;
        if (s.is(DeadHorizon.MIRROR_SHIELD.get()) && p.getTicksUsingItem() <= 12 && d.getEntity() instanceof LivingEntity by) {
            e.setCanceled(true);
            by.hurt(p.damageSources().thorns(p), Math.max(20F, e.getAmount() * 4) * grow(p));
            if (!heavy(by)) by.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 5));
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5F, 0.8F);
            Net.burst(p.serverLevel(), p.getEyePosition().add(p.getLookAngle()), 1, 0xE0F8FF, 1.6F);
            s.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(p.getUsedItemHand()));
        } else if (s.getItem() instanceof Sword w && w.kind == Blade.LASER && (d.isIndirect() || d.getEntity().distanceTo(p) > 4.5)) {
            e.setCanceled(true);
            p.level().playSound(null, p.blockPosition(), ModSounds.get("armor.spark"), SoundSource.PLAYERS, 1F, 1.4F);
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + p.getLookAngle().x, p.getEyeY(), p.getZ() + p.getLookAngle().z, 10, 0.2, 0.2, 0.2, 0.2);
        }
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer p && e.getEntity() instanceof HordeZombie z && !z.kind.boss() && hidden(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof HordeZombie z) || !(z.level() instanceof ServerLevel l)) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && p.getMainHandItem().getItem() instanceof Sword s && s.kind == Blade.SOUL) {
            int[] n = souls(p);
            n[0]++;
            l.sendParticles(ParticleTypes.SCULK_SOUL, z.getX(), z.getY() + 1, z.getZ(), 5, 0.2, 0.4, 0.2, 0.04);
            if (n[0] % 10 == 0 && n[0] <= 100) p.displayClientMessage(Component.translatable("msg.deadhorizon.souls", Math.round(n[0] * 1.5F)).withStyle(ChatFormatting.AQUA), true);
        }
        if (z.isWave() && shown(l, 2)) {
            WorldData d = WorldData.get(l);
            for (ServerPlayer p : l.players()) if (d.inBase(p) && !Downed.is(p) && p.isAlive()) p.heal(0.5F);
        }
    }

    private static final java.util.Set<String> DEAR = java.util.Set.of("blood_crystal", "silver_ingot", "perk_chip", "map_piece", "gene_core", "microchip", "vault_key", "thief_bag");

    private static boolean dear(ItemStack s) {
        if (s.getItem() instanceof Relic || s.getItem() instanceof Sword || s.getItem() instanceof Gadget) return true;
        if (s.is(Items.DIAMOND) || s.is(Items.NETHERITE_INGOT) || s.is(Items.GOLD_INGOT) || s.is(Items.GOLD_BLOCK) || s.is(Items.EMERALD)) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem());
        return id.getNamespace().equals(DeadHorizon.ID) && DEAR.contains(id.getPath());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void drops(LivingDropsEvent e) {
        if (e.getEntity() instanceof HordeZombie z && z.level() instanceof ServerLevel l) {
            if (z.kind.lord()) { // goes into the chest beside the altar
                List<ItemStack> keep = new ArrayList<>();
                for (ItemEntity i : e.getDrops()) keep.add(i.getItem().copy());
                if (Lairs.spoils(z.getUUID(), keep)) e.setCanceled(true);
                return;
            }
            boolean hand = e.getSource().getEntity() instanceof ServerPlayer p && has(p, 1) && l.random.nextInt(3) == 0 || z.isWave() && shown(l, 1) && l.random.nextInt(10) == 0;
            if (hand && !z.armed()) {
                List<ItemEntity> more = new ArrayList<>();
                for (ItemEntity i : e.getDrops()) more.add(new ItemEntity(l, i.getX(), i.getY(), i.getZ(), i.getItem().copy()));
                more.add(new ItemEntity(l, z.getX(), z.getY() + 0.5, z.getZ(), new ItemStack(l.random.nextInt(4) == 0 ? DeadHorizon.SILVER.get() : Items.GOLD_NUGGET, 1 + l.random.nextInt(3))));
                e.getDrops().addAll(more);
                l.sendParticles(ParticleTypes.WAX_ON, z.getX(), z.getY() + 1, z.getZ(), 10, 0.3, 0.5, 0.3, 0.05);
            }
            return;
        }
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean bag = false;
        for (ItemEntity i : e.getDrops()) bag |= i.getItem().is(DeadHorizon.THIEF_BAG.get());
        if (!bag) return;
        ListTag kept = new ListTag();
        for (Iterator<ItemEntity> i = e.getDrops().iterator(); i.hasNext(); ) {
            ItemEntity x = i.next();
            if (!dear(x.getItem())) continue;
            kept.add(x.getItem().save(new CompoundTag()));
            i.remove();
        }
        CompoundTag own = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag old = own.getList("dhKept", Tag.TAG_COMPOUND);
        old.addAll(kept);
        own.put("dhKept", old);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, own);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag own = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag kept = own.getList("dhKept", Tag.TAG_COMPOUND);
        if (kept.isEmpty()) return;
        for (Tag t : kept) {
            ItemStack s = ItemStack.of((CompoundTag) t);
            if (!p.getInventory().add(s)) p.drop(s, false);
        }
        own.remove("dhKept");
        p.sendSystemMessage(Component.translatable("msg.deadhorizon.kept").withStyle(ChatFormatting.GREEN));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void broke(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (!e.isCanceled() && e.getLevel() instanceof ServerLevel l && e.getPlayer() instanceof ServerPlayer p) Heist.broke(l, p, e.getPos());
    }

    // ---------------------------------------------------------------- what the chests of the three places hold

    private static final String[][] FOUND = {
            {"ice_blade", "silent_dagger", "mirror_shield", "glow_powder", "xray_goggles", "stop_watch", "silent_boots", "shadow_blade"},
            {"great_blade", "chain_blade", "steel_fists", "throwing_axe", "pickpocket_glove", "thief_bag", "alarm_jammer", "fire_blade"},
            {"soul_blade", "venom_blade", "twin_blades", "bolt_blade", "dragon_spear", "laser_blade", "cloak", "straw_doll"}};

    static ItemStack piece(net.minecraft.util.RandomSource r, int k) {
        String id = FOUND[Math.floorMod(k, 3)][r.nextInt(8)];
        return new ItemStack(DeadHorizon.ALL.get(id).get());
    }
}
