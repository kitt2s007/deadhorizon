package com.deadhorizon;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumSet;
import java.util.Set;

/** Enchantments for guns and against teeth. They come from the ordinary table, from books and from treasure. */
public class Ench extends Enchantment {
    public static final DeferredRegister<Enchantment> ALL = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, DeadHorizon.ID);
    private static final EnchantmentCategory GUNS = EnchantmentCategory.create("DEADHORIZON_GUN", i -> i instanceof GunItem);
    private static final EquipmentSlot[] HAND = {EquipmentSlot.MAINHAND}, WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Guns whose shot is not a bullet. */
    private static final Set<GunType> NO_BULLET = EnumSet.of(GunType.SALAMANDER, GunType.SOUL, GunType.GL6, GunType.CRYO, GunType.ABYSS, GunType.ACID, GunType.DISC, GunType.FLARE, GunType.SWARM, GunType.DOOM);

    public static final RegistryObject<Enchantment> QUICK = gun("quick_reload", Rarity.COMMON, 3, 1, 9);
    public static final RegistryObject<Enchantment> RAPID = gun("rapid_fire", Rarity.UNCOMMON, 3, 5, 10);
    public static final RegistryObject<Enchantment> BIG = gun("big_magazine", Rarity.UNCOMMON, 3, 4, 9);
    public static final RegistryObject<Enchantment> THRIFT = gun("thrift", Rarity.UNCOMMON, 3, 5, 9);
    public static final RegistryObject<Enchantment> PIERCE = gun("piercing_round", Rarity.RARE, 2, 10, 13);
    public static final RegistryObject<Enchantment> HUNTER = gun("boss_hunter", Rarity.RARE, 3, 8, 9);

    public static final RegistryObject<Enchantment> SKIN = worn("thick_skin", Rarity.COMMON, 3, 2, 9);
    public static final RegistryObject<Enchantment> REPEL = worn("repel", Rarity.UNCOMMON, 2, 8, 12);
    public static final RegistryObject<Enchantment> GRIT = worn("grit", Rarity.UNCOMMON, 3, 5, 10);
    public static final RegistryObject<Enchantment> SCAVENGE = worn("scavenge", Rarity.UNCOMMON, 3, 3, 9);

    // ---- 7.0, only from the blood table and from books
    public static final RegistryObject<Enchantment> BURST = gun("burst_round", Rarity.VERY_RARE, 5, 300, 60);
    public static final RegistryObject<Enchantment> ARC = gun("arc_round", Rarity.VERY_RARE, 5, 300, 60);
    public static final RegistryObject<Enchantment> LEECH = gun("blood_drinker", Rarity.VERY_RARE, 5, 300, 60);
    public static final RegistryObject<Enchantment> RUSH = worn("adrenaline", Rarity.VERY_RARE, 3, 300, 60);
    public static final RegistryObject<Enchantment> SECOND = worn("second_life", Rarity.VERY_RARE, 1, 300, 60);

    private final int max, base, step;

    private Ench(Rarity r, EnchantmentCategory c, EquipmentSlot[] slots, int max, int base, int step) {
        super(r, c, slots);
        this.max = max;
        this.base = base;
        this.step = step;
    }

    private static RegistryObject<Enchantment> gun(String id, Rarity r, int max, int base, int step) {
        return ALL.register(id, () -> new Ench(r, GUNS, HAND, max, base, step));
    }

    private static RegistryObject<Enchantment> worn(String id, Rarity r, int max, int base, int step) {
        return ALL.register(id, () -> new Ench(r, EnchantmentCategory.ARMOR, WORN, max, base, step));
    }

    @Override
    public int getMinCost(int level) {
        return level > 3 ? 400 : base + (level - 1) * step; // the ordinary table stops at three
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 24;
    }

    @Override
    public int getMaxLevel() {
        return max == 3 && base < 300 ? 5 : max == 2 ? 4 : max;
    }

    @Override
    public boolean isTreasureOnly() {
        return base >= 300;
    }

    private boolean useless(ItemStack s) {
        if (this == RUSH.get()) return !(s.getItem() instanceof net.minecraft.world.item.ArmorItem a && a.getEquipmentSlot() == EquipmentSlot.FEET);
        if (this == SECOND.get()) return !(s.getItem() instanceof net.minecraft.world.item.ArmorItem a && a.getEquipmentSlot() == EquipmentSlot.CHEST);
        if ((this == BURST.get() || this == ARC.get() || this == LEECH.get()) && s.getItem() instanceof GunItem g && NO_BULLET.contains(g.gun)) return true;
        return this == PIERCE.get() && s.getItem() instanceof GunItem g && NO_BULLET.contains(g.gun);
    }

    @Override
    public boolean canEnchant(ItemStack s) {
        return !useless(s) && super.canEnchant(s);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack s) {
        return base < 300 && !useless(s) && super.canApplyAtEnchantingTable(s);
    }

    // ---------------------------------------------------------------- what they do

    static int on(ItemStack s, RegistryObject<Enchantment> e) {
        return s.isEmpty() || !s.isEnchanted() ? 0 : EnchantmentHelper.getTagEnchantmentLevel(e.get(), s);
    }

    /** All levels on the four pieces together, 0 to 12. */
    static int worn(LivingEntity p, RegistryObject<Enchantment> e) {
        int n = 0;
        for (ItemStack s : p.getArmorSlots()) n += on(s, e);
        return n;
    }

    public static int magazine(ItemStack s) {
        if (!(s.getItem() instanceof GunItem g)) return 1;
        int l = on(s, BIG);
        return l == 0 ? g.gun.magazine : Math.max(g.gun.magazine + l * Math.max(1, g.gun.cost()), Math.round(g.gun.magazine * (1 + 0.25F * l)));
    }

    public static double ticksPerShot(ItemStack s) {
        return s.getItem() instanceof GunItem g ? g.gun.ticksPerShot() / (1 + 0.1 * on(s, RAPID)) : 20;
    }

    static int reloadTicks(ItemStack s) {
        return s.getItem() instanceof GunItem g ? Math.max(4, Math.round(g.gun.reloadTicks() / (1 + 0.25F * on(s, QUICK)))) : 20;
    }

    /** A book or a found gun with one of the gun enchantments. */
    static RegistryObject<Enchantment> any(net.minecraft.util.RandomSource r) {
        return java.util.List.of(QUICK, RAPID, BIG, THRIFT, PIERCE, HUNTER, SKIN, REPEL, GRIT, SCAVENGE, BURST, ARC, LEECH, RUSH).get(r.nextInt(14));
    }

    static ItemStack book(net.minecraft.util.RandomSource r, int tier) {
        Enchantment e = any(r).get();
        return net.minecraft.world.item.EnchantedBookItem.createForEnchantment(new net.minecraft.world.item.enchantment.EnchantmentInstance(e, Math.min(e.getMaxLevel(), 1 + r.nextInt(Math.max(1, Math.min(3, tier))))));
    }
}
