package com.deadhorizon;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 18 extra slots kept in the item's own data. */
public class BackpackItem extends Item {
    private static final int SIZE = 18;

    public BackpackItem() {
        super(new Item.Properties().stacksTo(1));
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
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new Menu(id, inv, bag), bag.getHoverName()));
        }
        return InteractionResultHolder.sidedSuccess(bag, level.isClientSide);
    }

    /** Looks like a two-row chest to the client, so no custom screen is needed. */
    private static class Menu extends AbstractContainerMenu {
        private final ItemStack bag;
        private final SimpleContainer box;
        private final int locked;

        Menu(int id, Inventory inv, ItemStack bag) {
            super(MenuType.GENERIC_9x2, id);
            this.bag = bag;
            this.locked = inv.selected;
            NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            if (bag.hasTag()) ContainerHelper.loadAllItems(bag.getTag(), items);
            this.box = new SimpleContainer(items.toArray(new ItemStack[0]));
            for (int i = 0; i < SIZE; i++) {
                addSlot(new Slot(box, i, 8 + i % 9 * 18, 18 + i / 9 * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return s.getItem().canFitInsideContainerItems();
                    }
                });
            }
            for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, 8 + i % 9 * 18, 67 + i / 9 * 18));
            for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, 8 + i * 18, 125));
            box.addListener(c -> save());
        }

        private void save() {
            NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            for (int i = 0; i < SIZE; i++) items.set(i, box.getItem(i));
            CompoundTag tag = bag.getOrCreateTag();
            tag.remove("Items");
            ContainerHelper.saveAllItems(tag, items);
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player p) {
            // the open bag must not leave its hotbar slot
            if (slot >= 0 && slot < slots.size() && slots.get(slot).getItem() == bag) return;
            if (type == ClickType.SWAP && button == locked) return;
            super.clicked(slot, button, type, p);
        }

        @Override
        public ItemStack quickMoveStack(Player p, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem()) return ItemStack.EMPTY;
            ItemStack s = slot.getItem(), copy = s.copy();
            if (index < SIZE ? !moveItemStackTo(s, SIZE, slots.size(), true) : !moveItemStackTo(s, 0, SIZE, false)) return ItemStack.EMPTY;
            if (s.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
            return copy;
        }

        @Override
        public boolean stillValid(Player p) {
            return p.isAlive() && p.getInventory().getItem(locked) == bag;
        }

        @Override
        public void removed(Player p) {
            super.removed(p);
            if (!p.level().isClientSide) save();
        }
    }
}
