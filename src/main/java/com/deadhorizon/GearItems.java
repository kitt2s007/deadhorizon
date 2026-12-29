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
        POLICE("police", 16, new int[]{2, 5, 6, 2}, 0.5F, 0F),
        MILITARY("military", 30, new int[]{3, 6, 8, 3}, 2F, 0.05F),
        HAZMAT("hazmat", 14, new int[]{1, 3, 4, 2}, 0F, 0F),
        GAS_MASK("gas_mask", 12, new int[]{0, 0, 0, 1}, 0F, 0F);

        private static final int[] BASE = {13, 15, 16, 11};
        public final String id;
        private final int durability;
        private final int[] defense; // boots, leggings, chestplate, helmet
        private final float toughness, knockback;

        Armor(String id, int durability, int[] defense, float toughness, float knockback) {
            this.id = id;
            this.durability = durability;
            this.defense = defense;
            this.toughness = toughness;
            this.knockback = knockback;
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
            return 12;
        }

        @Override
        public net.minecraft.sounds.SoundEvent getEquipSound() {
            return this == MILITARY ? SoundEvents.ARMOR_EQUIP_IRON : SoundEvents.ARMOR_EQUIP_LEATHER;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(this == HAZMAT || this == GAS_MASK ? DeadHorizon.CLOTH.get() : DeadHorizon.STEEL.get());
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
        }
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
