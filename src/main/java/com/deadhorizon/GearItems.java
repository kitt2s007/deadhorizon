package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/** Throwables, armour, flashlight, binoculars and the bicycle item. */
public final class GearItems {
    private GearItems() {}

    public static class Throw extends Item {
        private final Thrown.Kind kind;

        public Throw(Thrown.Kind kind) {
            super(new Item.Properties().stacksTo(16));
            this.kind = kind;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (p instanceof ServerPlayer sp && Downed.is(sp)) return InteractionResultHolder.fail(s);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6F, 0.7F);
            p.getCooldowns().addCooldown(this, 16);
            if (!level.isClientSide) Thrown.toss(p, kind, s, 1.05F);
            if (!p.getAbilities().instabuild) s.shrink(1);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
    }

    public enum Armor implements ArmorMaterial {
        POLICE("police", 16, new int[]{2, 5, 6, 2}, 0.5F, 0F, 0.24F),
        MILITARY("military", 30, new int[]{3, 6, 8, 3}, 2F, 0.05F, 0.42F),
        HAZMAT("hazmat", 14, new int[]{1, 3, 4, 2}, 0F, 0F, 0.12F),
        GAS_MASK("gas_mask", 12, new int[]{0, 0, 0, 1}, 0F, 0F, 0F),
        // ---- 5.0, from the first day to the last
        SCRAPPER("scrapper", 14, new int[]{2, 5, 6, 2}, 0F, 0F, 0.20F),
        HUNTER("hunter", 20, new int[]{2, 5, 6, 3}, 1F, 0F, 0.30F),
        SPIKED("spiked", 28, new int[]{3, 6, 7, 3}, 1.5F, 0F, 0.38F),
        IRONCLAD("ironclad", 45, new int[]{4, 8, 9, 4}, 3F, 0.25F, 0.56F),
        SHOCK("shock", 40, new int[]{3, 7, 8, 4}, 3F, 0.05F, 0.52F),
        EMBER("emberplate", 42, new int[]{4, 7, 9, 4}, 3.5F, 0.1F, 0.58F),
        VOID("voidplate", 60, new int[]{4, 8, 9, 5}, 4F, 0.15F, 0.68F),
        // ---- 7.0
        NIGHT("nightstalker", 40, new int[]{3, 7, 8, 4}, 3F, 0F, 0.54F),
        FROST("frostplate", 46, new int[]{4, 7, 9, 4}, 3.5F, 0.1F, 0.62F),
        BLOOD("bloodplate", 56, new int[]{4, 8, 9, 5}, 4F, 0.1F, 0.70F),
        TITAN("titan", 80, new int[]{5, 9, 10, 5}, 5F, 0.25F, 0.77F),
        DOOM("doomplate", 90, new int[]{5, 9, 11, 6}, 5.5F, 0.25F, 0.83F);

        /** The core level whose bench can make it. */
        public int core() {
            return switch (this) {
                case NIGHT -> 4;
                case FROST -> 5;
                case BLOOD -> 7;
                case TITAN -> 8;
                case DOOM -> 10;
                default -> 1;
            };
        }

        /** Extra health of a full set. */
        public int life() {
            return switch (this) {
                case MILITARY, IRONCLAD, SHOCK, NIGHT -> 4;
                case EMBER, FROST -> 6;
                case VOID, BLOOD -> 10;
                case TITAN -> 16;
                case DOOM -> 20;
                default -> 0;
            };
        }

        public static final Armor[] SETS = {POLICE, MILITARY, HAZMAT, SCRAPPER, HUNTER, SPIKED, IRONCLAD, SHOCK, EMBER, VOID, NIGHT, FROST, BLOOD, TITAN, DOOM};
        /** Share of a zombie's bite a full set stops. */
        public final float bite;

        private static final int[] BASE = {13, 15, 16, 11};
        public final String id;
        private final int durability;
        private final int[] defense; // boots, leggings, chestplate, helmet
        private final float toughness, knockback;

        Armor(String id, int durability, int[] defense, float toughness, float knockback, float bite) {
            this.id = id;
            this.durability = durability;
            this.defense = defense;
            this.toughness = toughness;
            this.knockback = knockback;
            this.bite = bite;
        }

        @Override
        public int getDurabilityForType(ArmorItem.Type t) {
            return BASE[t.getSlot().getIndex()] * durability;
        }

        @Override
        public int getDefenseForType(ArmorItem.Type t) {
            return defense[t.getSlot().getIndex()];
        }

        @Override
        public int getEnchantmentValue() {
            return this == VOID || core() >= 7 ? 20 : this == EMBER || this == SHOCK ? 15 : 12;
        }

        @Override
        public net.minecraft.sounds.SoundEvent getEquipSound() {
            return this == HUNTER || this == POLICE || this == HAZMAT || this == GAS_MASK ? SoundEvents.ARMOR_EQUIP_LEATHER : this == VOID || this == EMBER ? SoundEvents.ARMOR_EQUIP_NETHERITE : this == MILITARY || bite > 0 ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(this == HAZMAT || this == GAS_MASK || this == HUNTER ? DeadHorizon.CLOTH.get() : this == SCRAPPER ? DeadHorizon.SCRAP.get() : this == EMBER ? DeadHorizon.EMBER_SHARD.get() : this == VOID ? DeadHorizon.VOID_SHARD.get() : core() >= 7 ? DeadHorizon.CRYSTAL.get() : DeadHorizon.STEEL.get());
        }

        @Override
        public String getName() {
            return DeadHorizon.ID + ":" + id;
        }

        @Override
        public float getToughness() {
            return toughness;
        }

        @Override
        public float getKnockbackResistance() {
            return knockback;
        }
    }

    /** Share of infection that still gets through the player's clothes. */
    public static float infectionShare(Player p) {
        float f = 1F;
        for (ItemStack s : p.getArmorSlots()) {
            if (!(s.getItem() instanceof ArmorItem a)) continue;
            if (a.getMaterial() == Armor.HAZMAT) f -= 0.2F;
            if (a.getMaterial() == Armor.GAS_MASK) f -= 0.25F;
            if (a.getMaterial() == Armor.SCRAPPER) f -= 0.1F;
            if (a.getMaterial() == Armor.SPIKED || a.getMaterial() == Armor.SHOCK) f -= 0.06F;
            if (a.getMaterial() == Armor.IRONCLAD || a.getMaterial() == Armor.EMBER) f -= 0.12F;
            if (a.getMaterial() == Armor.VOID) f -= 0.2F;
            if (a.getMaterial() instanceof Armor x && x.core() >= 4) f -= x == Armor.DOOM ? 0.25F : 0.15F;
        }
        if (Sets.wears(p, Armor.DOOM)) return 0F;
        return Math.max(0.15F, f);
    }

    /** Gas mask or hazmat hood: poison clouds do nothing. */
    public static boolean filtered(LivingEntity e) {
        return e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof ArmorItem a && (a.getMaterial() == Armor.GAS_MASK || a.getMaterial() == Armor.HAZMAT);
    }

    public static class Flashlight extends Item {
        public Flashlight() {
            super(new Item.Properties().stacksTo(1));
        }

        public static boolean on(ItemStack s) {
            CompoundTag t = s.getTag();
            return s.getItem() instanceof Flashlight && t != null && t.getBoolean("On");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (!level.isClientSide) toggle(p, s);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        static void toggle(Player p, ItemStack s) {
            s.getOrCreateTag().putBoolean("On", !on(s));
            p.level().playSound(null, p.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.4F, on(s) ? 1.6F : 1.2F);
        }

        /** Key H: works with the flashlight anywhere in the bag. */
        public static void toggleAny(ServerPlayer p) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (!(s.getItem() instanceof Flashlight)) continue;
                toggle(p, s);
                return;
            }
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.deadhorizon.no_flashlight"), true);
        }

        @Override
        public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) {
            return slotChanged || a.getItem() != b.getItem();
        }
    }

    public static class Binoculars extends Item {
        public Binoculars() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public int getUseDuration(ItemStack s) {
            return 1200;
        }

        @Override
        public UseAnim getUseAnimation(ItemStack s) {
            return UseAnim.NONE;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            p.startUsingItem(hand);
            return InteractionResultHolder.consume(p.getItemInHand(hand));
        }
    }

    public static class Bike extends Item {
        private final boolean motor;

        public Bike(boolean motor) {
            super(new Item.Properties().stacksTo(1));
            this.motor = motor;
        }

        @Override
        public boolean isBarVisible(ItemStack s) {
            return motor && s.hasTag() && s.getTag().getInt("Fuel") > 0;
        }

        @Override
        public int getBarWidth(ItemStack s) {
            return s.hasTag() ? Math.round(13F * s.getTag().getInt("Fuel") / Motorbike.TANK) : 0;
        }

        @Override
        public int getBarColor(ItemStack s) {
            return 0xE05046;
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
            BlockPos at = c.getClickedPos().relative(c.getClickedFace());
            Bicycle b = motor ? DeadHorizon.MOTORBIKE_ENTITY.get().create(level) : DeadHorizon.BICYCLE_ENTITY.get().create(level);
            if (b == null) return InteractionResult.FAIL;
            if (b instanceof Motorbike m && c.getItemInHand().hasTag()) m.setFuel(c.getItemInHand().getTag().getInt("Fuel"));
            b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, c.getRotation(), 0F);
            if (!level.noCollision(b)) return InteractionResult.FAIL;
            level.addFreshEntity(b);
            if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild) c.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
        }
    }
}
