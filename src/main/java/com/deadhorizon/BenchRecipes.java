package com.deadhorizon;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

/** Recipes with large counts that do not fit a 3x3 grid. The index is the id sent over the network. */
public final class BenchRecipes {
    public record Recipe(String station, Item result, int count, int coreLevel, List<Cost> costs) {}

    private static List<Recipe> all;

    private BenchRecipes() {}

    public static List<Recipe> all() {
        if (all == null) all = build();
        return all;
    }

    private static List<Recipe> build() {
        List<Recipe> l = new ArrayList<>();
        Item scrap = DeadHorizon.SCRAP.get(), steel = DeadHorizon.STEEL.get(), parts = DeadHorizon.PARTS.get(), chip = DeadHorizon.MICROCHIP.get();
        Item powder = Items.GUNPOWDER, copper = Items.COPPER_INGOT;
        // guns
        gun(l, GunType.P9, 15, 2, 1, 0, Items.OAK_PLANKS, 2);
        gun(l, GunType.BOLT, 10, 2, 1, 0, Items.CROSSBOW, 1);
        gun(l, GunType.PUMP, 18, 4, 1, 0, Items.OAK_PLANKS, 4);
        gun(l, GunType.R44, 20, 6, 3, 0, DeadHorizon.FRAME2.get(), 1, Items.OAK_PLANKS, 2);
        gun(l, GunType.V9, 25, 6, 4, 0, DeadHorizon.FRAME2.get(), 1);
        gun(l, GunType.K45, 25, 7, 4, 0, DeadHorizon.FRAME2.get(), 1, Items.WHITE_WOOL, 2);
        gun(l, GunType.A5, 25, 8, 4, 0, DeadHorizon.FRAME2.get(), 1);
        gun(l, GunType.W14, 25, 10, 4, 0, DeadHorizon.FRAME2.get(), 1, Items.OAK_PLANKS, 4);
        gun(l, GunType.N7, 30, 16, 7, 1, DeadHorizon.FRAME3.get(), 1, Items.OAK_PLANKS, 4);
        gun(l, GunType.BREAKER, 30, 18, 8, 1, DeadHorizon.FRAME3.get(), 1);
        gun(l, GunType.LR7, 30, 18, 8, 1, DeadHorizon.FRAME3.get(), 1, Items.SPYGLASS, 1);
        gun(l, GunType.MG7, 35, 22, 10, 1, DeadHorizon.FRAME3.get(), 1);
        gun(l, GunType.B50, 40, 40, 14, 4, DeadHorizon.FRAME4.get(), 1, Items.SPYGLASS, 1);
        gun(l, GunType.VULCAN, 45, 40, 18, 6, DeadHorizon.FRAME4.get(), 1, DeadHorizon.BATTERY.get(), 2);
        // ammo
        add(l, "gun_bench", DeadHorizon.AMMO_9MM.get(), 40, 1, copper, 2, scrap, 1, powder, 1);
        add(l, "gun_bench", DeadHorizon.AMMO_12GA.get(), 16, 1, copper, 1, scrap, 1, Items.PAPER, 2, powder, 2);
        add(l, "gun_bench", DeadHorizon.STEEL_BOLT.get(), 12, 1, steel, 1, Items.STICK, 4);
        add(l, "gun_bench", DeadHorizon.AMMO_556.get(), 60, 1, copper, 3, scrap, 2, powder, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_MAGNUM.get(), 18, 2, copper, 2, scrap, 1, powder, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_762.get(), 40, 2, copper, 3, scrap, 3, powder, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_50.get(), 10, 4, steel, 2, copper, 2, powder, 3);
        // frames
        add(l, "gun_bench", DeadHorizon.FRAME2.get(), 1, 2, steel, 8, parts, 4);
        add(l, "gun_bench", DeadHorizon.FRAME3.get(), 1, 3, DeadHorizon.FRAME2.get(), 1, steel, 12, chip, 1);
        add(l, "gun_bench", DeadHorizon.FRAME4.get(), 1, 4, DeadHorizon.FRAME3.get(), 1, steel, 20, chip, 3, Items.NETHERITE_SCRAP, 1);
        // base
        add(l, "scrap_bench", DeadHorizon.WALLS[0].get(), 4, 1, Items.OAK_PLANKS, 16);
        add(l, "scrap_bench", DeadHorizon.SPIKES.get(), 2, 1, Items.IRON_INGOT, 2, Items.STICK, 3);
        add(l, "scrap_bench", DeadHorizon.BARBED_WIRE.get(), 4, 1, Items.CHAIN, 2, scrap, 2);
        add(l, "scrap_bench", DeadHorizon.SENTRY.get(), 1, 1, steel, 10, parts, 4);
        add(l, "scrap_bench", DeadHorizon.SPIKED_CLUB.get(), 1, 1, Items.OAK_PLANKS, 3, scrap, 2);
        add(l, "scrap_bench", DeadHorizon.KATANA.get(), 1, 1, steel, 5, Items.STICK, 1, Items.LEATHER, 1);
        add(l, "scrap_bench", DeadHorizon.WORKSHOP.get(), 1, 3, steel, 20, parts, 8, Items.REDSTONE, 4);
        // medicine
        add(l, "med_bench", DeadHorizon.BANDAGE.get(), 2, 1, DeadHorizon.CLOTH.get(), 2);
        add(l, "med_bench", DeadHorizon.MEDKIT.get(), 1, 1, DeadHorizon.BANDAGE.get(), 3, Items.HONEY_BOTTLE, 1, DeadHorizon.CHEMICALS.get(), 1);
        add(l, "med_bench", DeadHorizon.SUPPRESSANT.get(), 1, 1, DeadHorizon.HERB.get(), 2, DeadHorizon.CHEMICALS.get(), 1);
        add(l, "med_bench", DeadHorizon.RARE_HERB.get(), 1, 1, DeadHorizon.HERB.get(), 4, Items.GOLDEN_CARROT, 1);
        add(l, "med_bench", DeadHorizon.SERUM.get(), 1, 2, DeadHorizon.TISSUE.get(), 3, DeadHorizon.CHEMICALS.get(), 2, DeadHorizon.RARE_HERB.get(), 1);
        add(l, "med_bench", DeadHorizon.VACCINE.get(), 1, 3, DeadHorizon.SERUM.get(), 1, DeadHorizon.TISSUE.get(), 5, DeadHorizon.CHEMICALS.get(), 3);
        // electronics
        add(l, "workshop", chip, 1, 3, parts, 4, Items.GOLD_INGOT, 2, Items.DIAMOND, 1, Items.QUARTZ, 1);
        add(l, "workshop", DeadHorizon.BATTERY.get(), 1, 3, steel, 2, copper, 2, Items.REDSTONE, 4, parts, 1);
        return l;
    }

    private static void gun(List<Recipe> l, GunType g, int scrap, int steel, int parts, int chips, Object... extra) {
        List<Cost> costs = new ArrayList<>(Cost.of(DeadHorizon.SCRAP.get(), scrap, DeadHorizon.STEEL.get(), steel, DeadHorizon.PARTS.get(), parts));
        if (chips > 0) costs.addAll(Cost.of(DeadHorizon.MICROCHIP.get(), chips));
        costs.addAll(Cost.of(extra));
        l.add(new Recipe("gun_bench", DeadHorizon.GUNS.get(g).get(), 1, g.tier, costs));
    }

    private static void add(List<Recipe> l, String station, ItemLike result, int count, int core, Object... costs) {
        l.add(new Recipe(station, result.asItem(), count, core, Cost.of(costs)));
    }

    public static void craft(ServerPlayer p, int index, net.minecraft.core.BlockPos pos) {
        if (index < 0 || index >= all().size()) return;
        Recipe r = all().get(index);
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64) return;
        if (!(p.level().getBlockState(pos).getBlock() instanceof BenchBlock b) || !b.station.equals(r.station)) return;
        WorldData d = WorldData.get(p.serverLevel());
        if (!p.getAbilities().instabuild && r.coreLevel > 1 && (d.core == null || d.coreLevel < r.coreLevel)) return;
        if (!Cost.pay(p, r.costs)) return;
        ItemStack out = new ItemStack(r.result, r.count);
        if (!p.getInventory().add(out)) p.drop(out, false);
        p.level().playSound(null, pos, net.minecraft.sounds.SoundEvents.SMITHING_TABLE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.2F);
        p.inventoryMenu.broadcastChanges();
    }
}
