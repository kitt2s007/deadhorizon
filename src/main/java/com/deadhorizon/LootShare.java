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
        ListTag saved = d.loot.get(key);
        if (saved != null) for (Tag t : saved) box.setItem(((CompoundTag) t).getByte("Slot"), ItemStack.of((CompoundTag) t));
        else {
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.CHEST);
            level.getServer().getLootData().getLootTable(table).fill(box, params, level.random.nextLong());
        }
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1F);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> ChestMenu.threeRows(id, inv, box), Component.translatable("gui.deadhorizon.loot", p.getGameProfile().getName())));
        return true;
    }

    /** Breaking such a chest gives nothing extra: each player's share is taken by opening it. */
    public static void broken(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && table(be) != null) ((RandomizableContainerBlockEntity) be).setLootTable(null, 0L);
    }
}
