package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Ruin chests hold separate loot for each player, so nobody races for it. */
public final class LootShare {
    private LootShare() {}

    private static ResourceLocation table(BlockEntity be) {
        if (!(be instanceof RandomizableContainerBlockEntity)) return null;
        String s = be.saveWithoutMetadata().getString("LootTable");
        return s.startsWith(DeadHorizon.ID + ":") ? new ResourceLocation(s) : null;
    }

    /** @return true if this chest was handled here */
    public static boolean open(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        BlockEntity be = level.getBlockEntity(pos);
        ResourceLocation table = be == null ? null : table(be);
        if (table == null) return false;
        WorldData d = WorldData.get(level);
        String key = level.dimension().location() + "/" + pos.asLong() + "/" + p.getUUID();
        SimpleContainer box = new SimpleContainer(27) {
            @Override
            public boolean stillValid(Player who) {
                return level.getBlockEntity(pos) == be && who.blockPosition().distSqr(pos) < 64;
            }

            @Override
            public void stopOpen(Player who) {
                ListTag l = new ListTag();
                for (int i = 0; i < 27; i++) {
                    if (getItem(i).isEmpty()) continue;
                    CompoundTag c = getItem(i).save(new CompoundTag());
                    c.putByte("Slot", (byte) i);
                    l.add(c);
                }
                d.loot.put(key, l);
                d.setDirty();
                level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 1F);
            }
        };
        int grade = 0;
        ListTag saved = d.loot.get(key);
        if (saved != null) for (Tag t : saved) box.setItem(((CompoundTag) t).getByte("Slot"), ItemStack.of((CompoundTag) t));
        else {
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.CHEST);
            level.getServer().getLootData().getLootTable(table).fill(box, params, level.random.nextLong());
            grade = finish(level, p, pos, table.getPath(), box);
        }
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1F);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> ChestMenu.threeRows(id, inv, box), title(p, grade)));
        return true;
    }

    private static Component title(ServerPlayer p, int grade) {
        return grade == 0 ? Component.translatable("gui.deadhorizon.loot", p.getGameProfile().getName()) : Component.translatable("gui.deadhorizon.loot_rare", Component.translatable("rarity.deadhorizon." + (grade + 1)));
    }

    /** Every fresh chest has a chance to be a better one: rare, epic or legendary. */
    private static int finish(ServerLevel level, ServerPlayer p, BlockPos pos, String table, SimpleContainer box) {
        int luck = WaveManager.areaTier(level, pos) - 1 + (table.endsWith("rare") ? 2 : 0) + (table.contains("ash") || table.contains("void") ? 1 : 0);
        for (int i = 0; i < box.getContainerSize(); i++) Arms.roll(box.getItem(i), level.random, luck);
        double x = level.random.nextDouble() * 100;
        int grade = x < 1.5 + luck * 0.9 ? 3 : x < 6 + luck * 2.5 ? 2 : x < 22 + luck * 5 ? 1 : 0;
        if (grade == 0) return 0;
        java.util.List<ItemStack> extra = new java.util.ArrayList<>(Relics.roll(level, pos, p, "bonus"));
        if (grade >= 2) {
            extra.addAll(Relics.roll(level, pos, p, "bonus"));
            extra.add(new ItemStack(DeadHorizon.PERK_CHIP.get()));
        }
        if (grade == 3) extra.add(Arms.legend(level.random));
        for (ItemStack s : extra) {
            Arms.roll(s, level.random, luck + grade);
            box.addItem(s);
        }
        level.playSound(null, pos, ModSounds.get("core.level"), SoundSource.BLOCKS, 1F, 0.9F + grade * 0.15F);
        Net.burst(level, Vec3.atCenterOf(pos).add(0, 0.6, 0), 5, Arms.COLORS[grade + 1], 0.8F + grade * 0.5F);
        if (grade == 3) WaveManager.say(level, Component.translatable("msg.deadhorizon.legend_chest", p.getGameProfile().getName()).withStyle(net.minecraft.ChatFormatting.GOLD));
        return grade;
    }

    /** Breaking such a chest gives nothing extra: each player's share is taken by opening it. */
    public static void broken(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && table(be) != null) ((RandomizableContainerBlockEntity) be).setLootTable(null, 0L);
    }
}
