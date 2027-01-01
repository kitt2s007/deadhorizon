package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** What makes one gun better than another of the same model: rarity, level, a skill, or a name of its own. */
public final class Arms {
    public static final int MAX_LEVEL = 10;
    /** As far as the fusion forge can go. */
    public static final int FUSED = 15;
    private static final double[] RARITY = {1.0, 1.12, 1.25, 1.45, 1.7};
    public static final int[] COLORS = {0xD8DCE0, 0x6FD36F, 0x5CA8FF, 0xC07BFF, 0xFFA82E};

    public enum Perk {
        BURN(0xFF7A2A), FREEZE(0x9FE4FF), SHOCK(0x6FD8FF), BLAST(0xFFC23C), LEECH(0xFF4A5C), CRIT(0xFFE15A), GRAVITY(0xFF9A3C), SOUL(0x54F0E8);

        public final int color;

        Perk(int color) {
            this.color = color;
        }

        public String key() {
            return "perk.deadhorizon." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Guns with a name. They only come from bosses, safes and the rarest chests. */
    public enum Legend {
        SOLSTICE(GunType.R44, Skin.ECLIPSE, Perk.GRAVITY), WINTER(GunType.A5, Skin.FROST, Perk.FREEZE), DRAGONFALL(GunType.LR7, Skin.DRAGON, Perk.BLAST),
        BLOODWASP(GunType.V9, Skin.CRYSTAL, Perk.LEECH), PULSE(GunType.N7, Skin.NEON, Perk.SHOCK), JACKPOT(GunType.BREAKER, Skin.NEON, Perk.CRIT),
        CINDER(GunType.MG7, Skin.DRAGON, Perk.BURN), SOULFIRE(GunType.SOUL, null, Perk.SOUL), HORIZON(GunType.VOID, Skin.ECLIPSE, Perk.GRAVITY);

        public final GunType gun;
        @Nullable
        public final Skin skin;
        public final Perk perk;

        Legend(GunType gun, @Nullable Skin skin, Perk perk) {
            this.gun = gun;
            this.skin = skin;
            this.perk = perk;
        }

        public ItemStack create() {
            ItemStack s = new ItemStack(DeadHorizon.GUNS.get(gun).get());
            CompoundTag t = s.getOrCreateTag();
            t.putInt("Rarity", 4);
            t.putInt("Perk", perk.ordinal() + 1);
            t.putString("Legend", name());
            if (skin != null) skin.apply(s);
            GunItem.setAmmo(s, gun.magazine);
            return s;
        }
    }

    private Arms() {}

    public static int rarity(ItemStack s) {
        return s.hasTag() ? Math.max(0, Math.min(4, s.getTag().getInt("Rarity"))) : 0;
    }

    public static int level(ItemStack s) {
        return s.hasTag() ? Math.max(0, Math.min(FUSED, s.getTag().getInt("Level"))) : 0;
    }

    @Nullable
    public static Perk perk(ItemStack s) {
        int p = s.hasTag() ? s.getTag().getInt("Perk") : 0;
        return p > 0 && p <= Perk.values().length ? Perk.values()[p - 1] : null;
    }

    public static float power(int rarity, int level) {
        return (float) (RARITY[rarity] * (1 + level * 0.12));
    }

    public static float power(ItemStack s) {
        return power(rarity(s), level(s));
    }

    public static MutableComponent name(ItemStack s, Component plain) {
        int r = rarity(s), l = level(s);
        MutableComponent n = s.hasTag() && s.getTag().contains("Legend") ? Component.translatable("legend.deadhorizon." + s.getTag().getString("Legend").toLowerCase(java.util.Locale.ROOT)) : Component.literal("").append(plain);
        if (l > 0) n.append(" +" + l);
        if (s.isEnchanted()) n.append(" \u2726");
        return n.withStyle(st -> st.withColor(COLORS[r]));
    }

    static void describe(ItemStack s, List<Component> lines) {
        int r = rarity(s), l = level(s);
        lines.add(Component.translatable("rarity.deadhorizon." + r).withStyle(st -> st.withColor(COLORS[r])).append(Component.translatable("tip.deadhorizon.power", Math.round(power(s) * 100), l, l >= MAX_LEVEL ? FUSED : MAX_LEVEL).withStyle(ChatFormatting.GRAY)));
        Perk p = perk(s);
        if (p != null) lines.add(Component.translatable("tip.deadhorizon.perk", Component.translatable(p.key()), Component.translatable(p.key() + ".info")).withStyle(st -> st.withColor(p.color)));
    }

    // ---------------------------------------------------------------- upgrading

    /** What the next level costs, and which core level allows it. */
    public static List<Cost> price(int next) {
        List<Cost> l = new ArrayList<>(Cost.of(DeadHorizon.SCRAP.get(), 6 + next * 5, DeadHorizon.STEEL.get(), 1 + next * 2));
        if (next >= 3) l.addAll(Cost.of(DeadHorizon.PARTS.get(), next));
        if (next >= 5) l.addAll(Cost.of(DeadHorizon.EMBER_SHARD.get(), (next - 4) * 3));
        if (next >= 8) l.addAll(Cost.of(DeadHorizon.VOID_SHARD.get(), (next - 7) * 5));
        return l;
    }

    /** The same for a piece of armour. */
    public static List<Cost> armorPrice(int next) {
        List<Cost> l = new ArrayList<>(Cost.of(DeadHorizon.SCRAP.get(), 5 + next * 4, DeadHorizon.STEEL.get(), 1 + next * 2));
        if (next >= 3) l.addAll(Cost.of(DeadHorizon.PARTS.get(), next - 1));
        if (next >= 5) l.addAll(Cost.of(DeadHorizon.CRYSTAL.get(), (next - 4) * 2));
        if (next >= 8) l.addAll(Cost.of(DeadHorizon.MICROCHIP.get(), (next - 7) * 2));
        return l;
    }

    public static int coreFor(int next) {
        return (next + 1) / 2;
    }

    public static void upgrade(ServerPlayer p) {
        ItemStack gun = p.getMainHandItem();
        boolean armor = gun.getItem() instanceof net.minecraft.world.item.ArmorItem;
        if (!(gun.getItem() instanceof GunItem) && !armor || level(gun) >= MAX_LEVEL || !benchNear(p)) return;
        int next = level(gun) + 1;
        WorldData d = WorldData.get(p.serverLevel());
        if (!p.getAbilities().instabuild && (d.core == null || d.coreLevel < coreFor(next))) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need_core", coreFor(next)), true);
            return;
        }
        List<Cost> cost = armor ? armorPrice(next) : price(next);
        if (!Cost.pay(p, cost)) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(cost)), true);
            return;
        }
        gun.getOrCreateTag().putInt("Level", next);
        if (!armor && next == 5 && perk(gun) == null) gun.getTag().putInt("Perk", 1 + p.getRandom().nextInt(6)); // a first skill for loyal guns
        p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.2F);
        p.level().playSound(null, p.blockPosition(), ModSounds.get("core.level"), SoundSource.PLAYERS, 0.6F, 1.2F + next * 0.03F);
        p.inventoryMenu.broadcastChanges();
    }

    private static boolean benchNear(ServerPlayer p) {
        for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.withinManhattan(p.blockPosition(), 6, 4, 6)) if (p.level().getBlockState(q).is(DeadHorizon.GUN_BENCH.get())) return true;
        return false;
    }

    // ---------------------------------------------------------------- found guns

    /** Gives a gun from a chest its rarity. Luck 0 is an ordinary house, 5 the end of the world. */
    public static ItemStack roll(ItemStack s, RandomSource r, int luck) {
        if (!(s.getItem() instanceof GunItem g) || s.hasTag() && s.getTag().contains("Rarity")) return s;
        double x = r.nextDouble() * (1 + luck * 0.35);
        int rare = x > 1.75 ? 4 : x > 1.2 ? 3 : x > 0.85 ? 2 : x > 0.5 ? 1 : 0;
        s.getOrCreateTag().putInt("Rarity", rare);
        if (rare >= 2 && r.nextFloat() < 0.25F * rare) s.getTag().putInt("Perk", 1 + r.nextInt(6));
        if (rare >= 3) s.getTag().putInt("Level", r.nextInt(rare));
        if (r.nextFloat() < 0.06F + 0.09F * rare) { // somebody enchanted it before
            var e = Ench.any(r).get();
            if (e.canEnchant(s)) s.enchant(e, 1 + r.nextInt(Math.min(3, e.getMaxLevel())));
        }
        GunItem.setAmmo(s, r.nextInt(g.gun.magazine + 1));
        return s;
    }

    public static ItemStack legend(RandomSource r) {
        return Legend.values()[r.nextInt(7)].create();
    }

    // ---------------------------------------------------------------- skills in action

    /** Called for every body a shot hit. Returns the damage to deal. */
    static float before(@Nullable Perk p, RandomSource r, float damage) {
        return p == Perk.CRIT && r.nextFloat() < 0.22F ? damage * 2.6F : damage;
    }

    static void after(ServerPlayer p, ItemStack gun, @Nullable Perk perk, LivingEntity e, float damage, boolean killed) {
        ServerLevel level = p.serverLevel();
        RandomSource r = level.random;
        if (perk != null) switch (perk) {
            case BURN -> e.setSecondsOnFire(4);
            case SOUL -> {
                e.setSecondsOnFire(5);
                if (r.nextInt(4) == 0) p.heal(0.5F);
            }
            case FREEZE -> {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3, false, false));
                e.setTicksFrozen(200);
            }
            case SHOCK -> {
                if (r.nextInt(3) == 0) SentryBlockEntity.chain(level, e.getBoundingBox().getCenter(), e, 3, damage * 0.45F, p);
            }
            case BLAST -> {
                if (r.nextInt(6) == 0) Blast.at(level, e.getBoundingBox().getCenter(), 2.8, damage * 0.9F + 6, p, false);
            }
            case LEECH -> p.heal(Math.min(1.5F, damage * 0.05F));
            case GRAVITY -> {
                if (killed) pull(level, e, p, damage);
            }
            default -> {
            }
        }
        if (killed) {
            Skin skin = Skin.of(gun);
            Net.burst(level, e.getBoundingBox().getCenter(), skin == null ? perk == Perk.GRAVITY ? 5 : 0 : skin.ordinal() + 1, skin != null ? skin.color : perk != null ? perk.color : 0xFFD9A0, Math.max(1F, e.getBbHeight() * 0.7F));
        }
    }

    /** The body collapses into a point and drags the others along. */
    private static void pull(ServerLevel level, LivingEntity dead, ServerPlayer p, float damage) {
        Vec3 c = dead.position();
        for (LivingEntity x : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(6), y -> y instanceof Enemy && y.isAlive() && y != dead)) {
            if (x instanceof HordeZombie z && z.kind.heavy()) continue;
            Vec3 v = c.subtract(x.position());
            x.setDeltaMovement(v.scale(0.28).add(0, 0.18, 0));
            x.hurtMarked = true;
            x.invulnerableTime = 0;
            x.hurt(level.damageSources().playerAttack(p), damage * 0.35F);
            x.invulnerableTime = 0;
        }
    }

    /** Teaches a skill to the gun in the other hand. */
    public static class Chip extends net.minecraft.world.item.Item {
        public Chip() {
            super(new Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
        }

        private static Perk of(ItemStack s, @Nullable RandomSource r) {
            if (!s.hasTag() || !s.getTag().contains("Perk")) {
                if (r == null) return null;
                s.getOrCreateTag().putInt("Perk", 1 + r.nextInt(7));
            }
            return perk(s);
        }

        @Override
        public void inventoryTick(ItemStack s, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity e, int slot, boolean held) {
            if (!level.isClientSide) of(s, level.random);
        }

        @Override
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand hand) {
            ItemStack chip = p.getItemInHand(hand), gun = p.getItemInHand(hand == net.minecraft.world.InteractionHand.MAIN_HAND ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
            if (!(gun.getItem() instanceof GunItem)) {
                if (!level.isClientSide) p.displayClientMessage(Component.translatable("msg.deadhorizon.skin_need"), true);
                return net.minecraft.world.InteractionResultHolder.fail(chip);
            }
            if (!level.isClientSide) {
                Perk k = of(chip, level.random);
                gun.getOrCreateTag().putInt("Perk", k.ordinal() + 1);
                if (!p.getAbilities().instabuild) chip.shrink(1);
                level.playSound(null, p.blockPosition(), ModSounds.get("core.level"), SoundSource.PLAYERS, 0.8F, 1.4F);
                p.displayClientMessage(Component.translatable("msg.deadhorizon.perk_ok", Component.translatable(k.key())), true);
            }
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(chip, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, net.minecraft.world.level.Level level, List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            Perk k = of(s, null);
            if (k != null) lines.add(Component.translatable("tip.deadhorizon.perk", Component.translatable(k.key()), Component.translatable(k.key() + ".info")).withStyle(st -> st.withColor(k.color)));
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return true;
        }
    }
}
