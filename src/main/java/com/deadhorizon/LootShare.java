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
            if (table.getPath().contains("heist")) {
                treasures(level, table.getPath(), box);
                Heist.opened(p, pos, table.getPath());
            } else grade = finish(level, p, pos, table.getPath(), box);
        }
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 1F);
        p.openMenu(new SimpleMenuProvider((id, inv, who) -> ChestMenu.threeRows(id, inv, box), title(p, grade)));
        return true;
    }

    /** The chests of the three places: one piece of their own kind more often than not. */
    private static void treasures(ServerLevel level, String table, SimpleContainer box) {
        for (int i = 0; i < box.getContainerSize(); i++) Arms.roll(box.getItem(i), level.random, 5);
        int k = table.charAt(table.length() - 1) - '0', chance = table.endsWith("safe") ? 55 : table.contains("relic") ? 100 : 30;
        if (k < 0 || k > 2) k = level.random.nextInt(3);
        if (level.random.nextInt(100) < chance) place(box, Loot9.piece(level.random, k), level.random);
    }

    private static Component title(ServerPlayer p, int grade) {
        return grade == 0 ? Component.translatable("gui.deadhorizon.loot", p.getGameProfile().getName()) : Component.translatable("gui.deadhorizon.loot_rare", Component.translatable("rarity.deadhorizon." + (grade + 1)));
    }

    /** Every fresh chest has a chance to be a better one: rare, epic or legendary. */
    private static int finish(ServerLevel level, ServerPlayer p, BlockPos pos, String table, SimpleContainer box) {
        int deep = Undercity.floor(level, pos), luck = Math.max(WaveManager.areaTier(level, pos), deep) - 1 + (deep > 1 ? 1 : 0) + (table.endsWith("rare") ? 2 : 0) + (table.contains("ash") || table.contains("void") ? 1 : 0);
        for (int i = 0; i < box.getContainerSize(); i++) Arms.roll(box.getItem(i), level.random, luck);
        extras(level, table, luck, box);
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

    /** Guns for any place, not only police and army, and the things of 5.0. */
    private static void extras(ServerLevel level, String table, int luck, SimpleContainer box) {
        if (table.endsWith("remains") || table.endsWith("bonus")) return;
        var r = level.random;
        boolean gun = false;
        for (int i = 0; i < box.getContainerSize(); i++) gun |= box.getItem(i).getItem() instanceof GunItem;
        if (!gun && r.nextInt(100) < 24 + luck * 4) {
            ItemStack g = randomGun(r, 1 + luck / 2 + (r.nextInt(5) == 0 ? 1 : 0), luck);
            place(box, g, r);
            if (g.getItem() instanceof GunItem i) place(box, new ItemStack(i.gun.ammo.get(), i.gun.perItem() > 1 ? 1 + r.nextInt(3) : i.gun.tier == 4 ? 4 + r.nextInt(6) : 8 + r.nextInt(20)), r);
        }
        if (r.nextInt(100) < 4 + luck * 2) place(box, new ItemStack(DeadHorizon.MAP_PIECE.get()), r);
        if (r.nextInt(100) < 14 + luck * 3) for (ItemStack s : treasure(r, 1 + luck / 2, 1)) place(box, s, r);
    }

    private static void place(SimpleContainer box, ItemStack s, net.minecraft.util.RandomSource r) {
        for (int i = 0; i < 40; i++) {
            int k = r.nextInt(box.getContainerSize());
            if (!box.getItem(k).isEmpty()) continue;
            box.setItem(k, s);
            return;
        }
    }

    public static ItemStack randomGun(net.minecraft.util.RandomSource r, int tier, int luck) {
        java.util.List<GunType> l = new java.util.ArrayList<>();
        int t = Math.max(1, Math.min(4, tier));
        for (GunType g : GunType.values()) if ((g.tier == t || g.tier == t - 1 && r.nextBoolean()) && g != GunType.SOUL && g != GunType.VOID && g != GunType.FLARE && g != GunType.ABYSS && g.core() <= 4) l.add(g);
        return Arms.roll(new ItemStack(DeadHorizon.GUNS.get(l.get(r.nextInt(l.size()))).get()), r, luck);
    }

    /** Armour, tools, silver, bags and drawings; better ones further out. */
    public static java.util.List<ItemStack> treasure(net.minecraft.util.RandomSource r, int tier, int count) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (r.nextInt(9) == 0) {
                out.add(Ench.book(r, tier));
                continue;
            }
            int x = r.nextInt(100);
            if (x < 26) out.add(new ItemStack(DeadHorizon.SILVER.get(), 1 + r.nextInt(3 + tier)));
            else if (x < 62) {
                GearItems.Armor a = tier <= 1 ? r.nextBoolean() ? GearItems.Armor.SCRAPPER : GearItems.Armor.HUNTER : tier == 2 ? r.nextBoolean() ? GearItems.Armor.HUNTER : GearItems.Armor.SPIKED : r.nextInt(3) == 0 ? GearItems.Armor.SHOCK : r.nextBoolean() ? GearItems.Armor.IRONCLAD : GearItems.Armor.SPIKED;
                out.add(new ItemStack(DeadHorizon.ARMOR.get(a).get(r.nextInt(4)).get()));
            } else if (x < 72) out.add(new ItemStack(DeadHorizon.ARCHITECT_BOOK.get()));
            else if (x < 88) {
                var tools = tier <= 1 ? java.util.List.of(DeadHorizon.ARMY_SHOVEL, DeadHorizon.BIG_SCYTHE, DeadHorizon.GRAPPLE) : java.util.List.of(DeadHorizon.CHAINSAW, DeadHorizon.DRILL, DeadHorizon.GRAPPLE, DeadHorizon.ARMY_SHOVEL);
                out.add(new ItemStack(tools.get(r.nextInt(tools.size())).get()));
            } else out.add(new ItemStack(DeadHorizon.BAGS.get(BackpackItem.Tier.values()[Math.min(3, r.nextInt(1 + tier))]).get()));
        }
        return out;
    }

    /** Breaking such a chest gives nothing extra: each player's share is taken by opening it. */
    public static void broken(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null && table(be) != null && table(be).getPath().endsWith("prize")) { // a share nobody took yet
            String key = level.dimension().location() + "/" + pos.asLong() + "/";
            WorldData d = WorldData.get(level);
            d.loot.entrySet().removeIf(e -> {
                if (!e.getKey().startsWith(key)) return false;
                for (Tag t : e.getValue()) net.minecraft.world.level.block.Block.popResource(level, pos, ItemStack.of((CompoundTag) t));
                return true;
            });
            d.setDirty();
        }
        if (be != null && table(be) != null) ((RandomizableContainerBlockEntity) be).setLootTable(null, 0L);
    }
}
