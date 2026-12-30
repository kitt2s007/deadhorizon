package com.deadhorizon;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/** Extra slots kept in the item's own data. Seven sizes; the bag keeps its content when it is improved. */
public class BackpackItem extends Item {
    public enum Tier {
        WOOD("backpack", 9, 3, 0xC9A066), COPPER("backpack_copper", 9, 4, 0xF0A070), IRON("backpack_iron", 9, 5, 0xE4E8EC), SILVER("backpack_silver", 9, 6, 0xD0DAE6),
        GOLD("backpack_gold", 11, 6, 0xFFD76A), DIAMOND("backpack_diamond", 13, 6, 0x6FEDE3), NETHERITE("backpack_netherite", 15, 6, 0xC58CFF);

        public final String id;
        public final int cols, rows, color;

        Tier(String id, int cols, int rows, int color) {
            this.id = id;
            this.cols = cols;
            this.rows = rows;
            this.color = color;
        }

        public int size() {
            return cols * rows;
        }
    }

    public final Tier tier;

    public BackpackItem(Tier tier) {
        super(tier == Tier.NETHERITE ? new Item.Properties().stacksTo(1).fireResistant() : new Item.Properties().stacksTo(1));
        this.tier = tier;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bag = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(bag);
        if (player instanceof ServerPlayer p) {
            level.playSound(null, p.blockPosition(), ModSounds.get("ui.equip"), SoundSource.PLAYERS, 0.7F, 1F);
            NetworkHooks.openScreen(p, new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, bag, tier), bag.getHoverName()), b -> b.writeVarInt(tier.ordinal()));
        }
        return InteractionResultHolder.sidedSuccess(bag, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, Level level, List<Component> lines, TooltipFlag flag) {
        ListTag l = s.hasTag() ? s.getTag().getList("Items", Tag.TAG_COMPOUND) : new ListTag();
        lines.add(Component.translatable("tip.deadhorizon.bag", l.size(), tier.size()).withStyle(x -> x.withColor(tier.color)));
        for (int i = 0; i < Math.min(5, l.size()); i++) {
            ItemStack k = ItemStack.of(l.getCompound(i));
            lines.add(Component.literal("  ").append(k.getHoverName()).append(" x" + k.getCount()).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
        if (l.size() > 5) lines.add(Component.literal("  ...").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    public static class Menu extends AbstractContainerMenu {
        public final Tier tier;
        private final ItemStack bag;
        private final SimpleContainer box;
        private final int locked, size, lockedSlot;

        public Menu(int id, Inventory inv, ItemStack bag, Tier tier) {
            super(DeadHorizon.BAG_MENU.get(), id);
            this.tier = tier;
            this.bag = bag;
            this.locked = inv.selected;
            this.size = tier.size();
            this.lockedSlot = size + 27 + locked;
            NonNullList<ItemStack> items = NonNullList.withSize(size, ItemStack.EMPTY);
            if (!inv.player.level().isClientSide && bag.hasTag()) ContainerHelper.loadAllItems(bag.getTag(), items);
            this.box = new SimpleContainer(items.toArray(new ItemStack[0]));
            int left = left(tier), y = 17 + tier.rows * 18 + 13, mid = (width(tier) - 162) / 2 + 1;
            for (int i = 0; i < size; i++) {
                addSlot(new Slot(box, i, left + 1 + i % tier.cols * 18, 18 + i / tier.cols * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return s.getItem().canFitInsideContainerItems();
                    }
                });
            }
            for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, mid + i % 9 * 18, y + 1 + i / 9 * 18));
            for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, mid + i * 18, y + 59));
            if (!inv.player.level().isClientSide) box.addListener(c -> save());
        }

        public static int width(Tier t) {
            return Math.max(176, t.cols * 18 + 14);
        }

        public static int height(Tier t) {
            return 17 + t.rows * 18 + 13 + 76 + 7;
        }

        public static int left(Tier t) {
            return (width(t) - t.cols * 18) / 2;
        }

        private void save() {
            NonNullList<ItemStack> items = NonNullList.withSize(size, ItemStack.EMPTY);
            for (int i = 0; i < size; i++) items.set(i, box.getItem(i));
            CompoundTag tag = bag.getOrCreateTag();
            tag.remove("Items");
            ContainerHelper.saveAllItems(tag, items);
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player p) {
            // the open bag must not leave its hotbar slot
            if (slot == lockedSlot || type == ClickType.SWAP && button == locked) return;
            super.clicked(slot, button, type, p);
        }

        @Override
        public ItemStack quickMoveStack(Player p, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) return ItemStack.EMPTY;
            ItemStack s = slot.getItem(), copy = s.copy();
            if (index < size ? !moveItemStackTo(s, size, slots.size(), true) : !moveItemStackTo(s, 0, size, false)) return ItemStack.EMPTY;
            if (s.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
            return copy;
        }

        @Override
        public boolean stillValid(Player p) {
            return p.level().isClientSide || p.isAlive() && p.getInventory().getItem(locked) == bag;
        }

        @Override
        public void removed(Player p) {
            super.removed(p);
            if (!p.level().isClientSide) save();
        }
    }
}
