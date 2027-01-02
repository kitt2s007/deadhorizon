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

    private static void blade(List<Recipe> l, Loot9.Blade b, int core, Object... cost) {
        add(l, "scrap_bench", DeadHorizon.BLADES.get(b).get(), 1, core, cost);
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
        gun(l, GunType.SALAMANDER, 30, 18, 8, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.FUEL.get(), 2);
        gun(l, GunType.GL6, 30, 20, 8, 1, DeadHorizon.FRAME3.get(), 1);
        gun(l, GunType.ARC, 40, 32, 14, 4, DeadHorizon.FRAME4.get(), 1, DeadHorizon.BATTERY.get(), 3);
        add(l, "gun_bench", DeadHorizon.GUNS.get(GunType.FLARE).get(), 1, 1, scrap, 12, steel, 3, parts, 2);
        gun(l, GunType.NAIL, 14, 3, 2, 0, Items.OAK_PLANKS, 2);
        gun(l, GunType.SAWED, 20, 7, 3, 0, DeadHorizon.FRAME2.get(), 1, Items.OAK_PLANKS, 4);
        gun(l, GunType.TWIN, 36, 20, 9, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.GUNS.get(GunType.V9).get(), 1);
        gun(l, GunType.ACID, 30, 16, 8, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.CHEMICALS.get(), 6, Items.GLASS, 4);
        gun(l, GunType.DISC, 32, 20, 9, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.SAW_TRAP.get(), 1);
        gun(l, GunType.CRYO, 30, 18, 8, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.CRYO_CELL.get(), 2);
        gun(l, GunType.LASER, 45, 36, 16, 5, DeadHorizon.FRAME4.get(), 1, DeadHorizon.BATTERY.get(), 4, Items.DIAMOND, 2);
        Item blood = DeadHorizon.CRYSTAL.get();
        gun(l, GunType.TRIDENT, 30, 18, 8, 1, DeadHorizon.FRAME3.get(), 1, DeadHorizon.GUNS.get(GunType.NAIL).get(), 1);
        gun(l, GunType.DRAGON, 40, 30, 12, 3, DeadHorizon.FRAME4.get(), 1, Items.BLAZE_POWDER, 6, DeadHorizon.FUEL.get(), 4);
        gun(l, GunType.MBOW, 36, 28, 12, 2, DeadHorizon.FRAME4.get(), 1, DeadHorizon.GUNS.get(GunType.BOLT).get(), 1, Items.STRING, 12);
        gun(l, GunType.STORM, 45, 40, 18, 5, DeadHorizon.FRAME4.get(), 1, DeadHorizon.GUNS.get(GunType.TWIN).get(), 1, blood, 4);
        gun(l, GunType.MAGNET, 45, 40, 16, 8, DeadHorizon.FRAME4.get(), 1, DeadHorizon.BATTERY.get(), 6, blood, 10);
        gun(l, GunType.BLOODMG, 60, 60, 24, 8, DeadHorizon.FRAME4.get(), 1, DeadHorizon.GUNS.get(GunType.MG7).get(), 1, blood, 18);
        gun(l, GunType.THUNDER, 60, 55, 22, 12, DeadHorizon.FRAME4.get(), 1, DeadHorizon.GUNS.get(GunType.ARC).get(), 1, blood, 18);
        gun(l, GunType.REAPER, 60, 70, 26, 12, DeadHorizon.FRAME4.get(), 1, DeadHorizon.GUNS.get(GunType.B50).get(), 1, blood, 28);
        gun(l, GunType.SWARM, 70, 70, 28, 18, DeadHorizon.FRAME4.get(), 1, DeadHorizon.BATTERY.get(), 10, blood, 40);
        gun(l, GunType.DOOM, 90, 120, 40, 24, DeadHorizon.FRAME4.get(), 2, DeadHorizon.GENE_CORE.get(), 3, blood, 80);
        add(l, "scrap_bench", DeadHorizon.BLOOD_TABLE.get(), 1, 6, blood, 10, steel, 24, Items.DIAMOND, 4, Items.ENCHANTING_TABLE, 1);
        add(l, "scrap_bench", DeadHorizon.SORTER.get(), 1, 1, Items.CHEST, 2, scrap, 12, parts, 2);
        add(l, "scrap_bench", DeadHorizon.MAP_TABLE.get(), 1, 5, Items.CARTOGRAPHY_TABLE, 1, Items.COMPASS, 1, steel, 12, blood, 4);
        add(l, "scrap_bench", DeadHorizon.MAP_PIECE.get(), 1, 5, Items.PAPER, 8, blood, 5, DeadHorizon.SILVER.get(), 2);
        add(l, "scrap_bench", DeadHorizon.FUSION_FORGE.get(), 1, 9, steel, 80, DeadHorizon.PARTS.get(), 30, Items.ANVIL, 1, blood, 40);
        add(l, "scrap_bench", DeadHorizon.LASER_TURRET.get(), 1, 8, steel, 40, chip, 8, DeadHorizon.BATTERY.get(), 6, blood, 8);
        add(l, "scrap_bench", DeadHorizon.ROBOT_UPGRADE.get(), 1, 8, steel, 40, chip, 8, scrap, 120, blood, 14);
        // ---- 9.0
        Item silver = DeadHorizon.SILVER.get(), battery = DeadHorizon.BATTERY.get(), chem = DeadHorizon.CHEMICALS.get(), cloth = DeadHorizon.CLOTH.get();
        add(l, "scrap_bench", DeadHorizon.MORTAR_TURRET.get(), 1, 5, steel, 30, parts, 10, chip, 2, powder, 12);
        add(l, "scrap_bench", DeadHorizon.FROST_TURRET.get(), 1, 4, steel, 20, parts, 6, DeadHorizon.CRYO_CELL.get(), 6, battery, 1);
        add(l, "scrap_bench", DeadHorizon.HEAL_TURRET.get(), 1, 6, steel, 20, DeadHorizon.MEDKIT.get(), 2, battery, 2, blood, 4);
        add(l, "scrap_bench", DeadHorizon.MAGNET_TURRET.get(), 1, 5, steel, 24, copper, 16, battery, 2, Items.ENDER_PEARL, 2);
        add(l, "scrap_bench", DeadHorizon.AMMO_HUB.get(), 1, 3, steel, 16, parts, 6, Items.CHEST, 2);
        add(l, "scrap_bench", DeadHorizon.AMMO_PRESS.get(), 1, 3, steel, 20, parts, 8, Items.PISTON, 1);
        add(l, "scrap_bench", DeadHorizon.TELEPORT_GATE.get(), 2, 7, steel, 30, Items.ENDER_PEARL, 6, chip, 4, blood, 10);
        add(l, "scrap_bench", DeadHorizon.ENERGY_SHIELD.get(), 1, 7, steel, 40, chip, 6, battery, 4, blood, 12);
        add(l, "scrap_bench", DeadHorizon.PUSHER.get(), 4, 3, steel, 6, parts, 2, Items.SLIME_BALL, 2);
        add(l, "scrap_bench", DeadHorizon.HEAL_WALL.get(), 4, 6, DeadHorizon.WALLS[3].get(), 4, DeadHorizon.TISSUE.get(), 4, blood, 1);
        add(l, "scrap_bench", DeadHorizon.LAVA_FLOOR.get(), 4, 5, steel, 6, Items.MAGMA_BLOCK, 4, DeadHorizon.FUEL.get(), 1);
        add(l, "scrap_bench", DeadHorizon.ALARM_BELL.get(), 1, 4, steel, 8, Items.GOLD_INGOT, 4, chip, 1);
        add(l, "scrap_bench", DeadHorizon.DISPLAY_CASE.get(), 1, 5, Items.GLASS, 8, Items.GOLD_INGOT, 4, steel, 6);
        blade(l, Loot9.Blade.FIRE, 4, steel, 16, Items.BLAZE_POWDER, 4, DeadHorizon.FUEL.get(), 2, blood, 4);
        blade(l, Loot9.Blade.ICE, 4, steel, 16, DeadHorizon.CRYO_CELL.get(), 4, Items.PACKED_ICE, 8, blood, 4);
        blade(l, Loot9.Blade.BOLT, 5, steel, 20, battery, 3, copper, 16, blood, 6);
        blade(l, Loot9.Blade.VENOM, 4, steel, 14, chem, 8, Items.SPIDER_EYE, 4, blood, 4);
        blade(l, Loot9.Blade.SHADOW, 7, steel, 24, Items.ENDER_PEARL, 6, Items.OBSIDIAN, 4, blood, 12);
        blade(l, Loot9.Blade.TWIN, 5, DeadHorizon.KATANA.get(), 2, steel, 16, blood, 6);
        blade(l, Loot9.Blade.GREAT, 6, steel, 48, Items.IRON_BLOCK, 2, parts, 8, blood, 8);
        blade(l, Loot9.Blade.LASER, 8, steel, 30, battery, 4, chip, 6, Items.DIAMOND, 3, blood, 16);
        blade(l, Loot9.Blade.CHAIN, 4, steel, 16, Items.CHAIN, 8, parts, 4, blood, 3);
        blade(l, Loot9.Blade.SOUL, 8, steel, 30, Items.SOUL_SAND, 16, DeadHorizon.GENE_CORE.get(), 1, blood, 20);
        blade(l, Loot9.Blade.DAGGER, 2, steel, 8, cloth, 2, Items.STICK, 1);
        blade(l, Loot9.Blade.FIST, 3, steel, 16, Items.LEATHER, 2, parts, 2);
        blade(l, Loot9.Blade.SPEAR, 7, steel, 26, Items.BLAZE_ROD, 2, Items.ENDER_PEARL, 2, blood, 10);
        blade(l, Loot9.Blade.AXE, 3, steel, 14, Items.STICK, 2, parts, 1);
        add(l, "scrap_bench", DeadHorizon.MIRROR_SHIELD.get(), 1, 5, steel, 20, Items.GLASS, 8, silver, 6);
        add(l, "scrap_bench", DeadHorizon.SILENT_BOOTS.get(), 1, 3, Items.LEATHER, 4, Items.WHITE_WOOL, 4, cloth, 4);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.CLOAK).get(), 1, 6, cloth, 12, silver, 4, Items.ENDER_PEARL, 2, blood, 8);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.GOGGLES).get(), 1, 5, Items.GLASS, 4, chip, 3, battery, 1, silver, 2);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.BOX).get(), 1, 2, Items.PAPER, 12, Items.STICK, 4);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.DOLL).get(), 2, 2, Items.WHEAT, 8, cloth, 2, Items.STICK, 4);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.SILENCER).get(), 1, 4, chip, 1, battery, 1, scrap, 10);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.ROPE).get(), 1, 3, Items.STRING, 12, Items.ENDER_PEARL, 1);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.GLOVE).get(), 1, 3, Items.LEATHER, 4, cloth, 2);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.POWDER).get(), 4, 2, Items.GLOWSTONE_DUST, 4, chem, 1);
        add(l, "scrap_bench", DeadHorizon.TRICKS.get(Loot9.Trick.WATCH).get(), 1, 7, Items.CLOCK, 1, chip, 4, silver, 4, blood, 14);
        add(l, "scrap_bench", DeadHorizon.LOCKPICK.get(), 1, 2, steel, 2, scrap, 4);
        add(l, "scrap_bench", DeadHorizon.SLEEP_DART.get(), 2, 4, steel, 1, chem, 3, DeadHorizon.HERB.get(), 1);
        add(l, "scrap_bench", DeadHorizon.LURE_COIN.get(), 8, 1, Items.GOLD_NUGGET, 4, scrap, 1);
        add(l, "scrap_bench", DeadHorizon.SCENT_BOMB.get(), 3, 2, chem, 2, Items.ROTTEN_FLESH, 4, powder, 1);
        add(l, "scrap_bench", DeadHorizon.THIEF_BAG.get(), 1, 5, Items.LEATHER, 8, cloth, 6, silver, 4, blood, 6);
        // ammo
        add(l, "gun_bench", DeadHorizon.NAILS.get(), 64, 1, Items.IRON_INGOT, 1, scrap, 1);
        add(l, "gun_bench", DeadHorizon.SAW_BLADE.get(), 8, 2, steel, 2, scrap, 2);
        add(l, "gun_bench", DeadHorizon.CRYO_CELL.get(), 2, 2, DeadHorizon.CHEMICALS.get(), 2, scrap, 3);
        add(l, "gun_bench", DeadHorizon.FLARE.get(), 2, 1, powder, 4, DeadHorizon.CHEMICALS.get(), 1, Items.REDSTONE, 2, scrap, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_9MM.get(), 60, 1, copper, 2, scrap, 1, powder, 1);
        add(l, "gun_bench", DeadHorizon.AMMO_12GA.get(), 24, 1, copper, 1, scrap, 1, Items.PAPER, 2, powder, 2);
        add(l, "gun_bench", DeadHorizon.STEEL_BOLT.get(), 12, 1, steel, 1, Items.STICK, 4);
        add(l, "gun_bench", DeadHorizon.AMMO_556.get(), 64, 1, copper, 3, scrap, 2, powder, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_MAGNUM.get(), 27, 2, copper, 2, scrap, 1, powder, 2);
        add(l, "gun_bench", DeadHorizon.AMMO_762.get(), 60, 2, copper, 3, scrap, 3, powder, 2);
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
        add(l, "scrap_bench", DeadHorizon.FUEL.get(), 2, 1, Items.COAL, 4, DeadHorizon.CHEMICALS.get(), 1, scrap, 1);
        add(l, "scrap_bench", DeadHorizon.GRENADE.get(), 3, 1, steel, 1, powder, 3, scrap, 2);
        add(l, "scrap_bench", DeadHorizon.MOLOTOV.get(), 2, 1, Items.GLASS_BOTTLE, 2, DeadHorizon.FUEL.get(), 1, DeadHorizon.CLOTH.get(), 1);
        add(l, "scrap_bench", DeadHorizon.SMOKE_BOMB.get(), 2, 1, scrap, 2, powder, 1, Items.COAL, 2);
        add(l, "scrap_bench", DeadHorizon.OIL.get(), 6, 1, DeadHorizon.FUEL.get(), 1, Items.COAL, 1);
        add(l, "scrap_bench", DeadHorizon.PIT_COVER.get(), 4, 1, Items.OAK_PLANKS, 4, Items.STICK, 4);
        add(l, "scrap_bench", DeadHorizon.FLASHLIGHT.get(), 1, 1, scrap, 3, copper, 1, Items.REDSTONE, 2, Items.GLASS, 1);
        add(l, "scrap_bench", DeadHorizon.BINOCULARS.get(), 1, 1, Items.SPYGLASS, 1, scrap, 4);
        add(l, "scrap_bench", DeadHorizon.BICYCLE.get(), 1, 1, scrap, 12, parts, 2, Items.LEATHER, 1);
        add(l, "scrap_bench", DeadHorizon.GAS_MASK.get(), 1, 1, Items.LEATHER, 2, Items.GLASS, 1, Items.COAL, 2, DeadHorizon.CLOTH.get(), 1);
        add(l, "scrap_bench", DeadHorizon.MINE.get(), 2, 2, steel, 1, powder, 3, Items.REDSTONE, 1);
        add(l, "scrap_bench", DeadHorizon.STEEL_DOOR.get(), 1, 2, steel, 6);
        add(l, "scrap_bench", DeadHorizon.LURE.get(), 1, 2, steel, 3, parts, 2, Items.NOTE_BLOCK, 1);
        add(l, "scrap_bench", DeadHorizon.GENERATOR.get(), 1, 2, steel, 8, parts, 5, Items.REDSTONE, 6);
        add(l, "scrap_bench", DeadHorizon.SPOTLIGHT.get(), 1, 2, copper, 2, scrap, 2, Items.GLASS, 1, Items.REDSTONE, 2);
        add(l, "scrap_bench", DeadHorizon.ELECTRIC_FENCE.get(), 4, 2, Items.CHAIN, 2, copper, 2, scrap, 2);
        add(l, "scrap_bench", DeadHorizon.SAW_TRAP.get(), 1, 2, steel, 5, parts, 2, Items.REDSTONE, 2);
        add(l, "scrap_bench", DeadHorizon.FLAME_TURRET.get(), 1, 2, steel, 12, parts, 5, DeadHorizon.FUEL.get(), 1);
        add(l, "scrap_bench", DeadHorizon.TESLA_TURRET.get(), 1, 3, steel, 16, parts, 7, copper, 8, DeadHorizon.BATTERY.get(), 1);
        int[] sizes = {5, 8, 7, 4};
        for (int i = 0; i < 4; i++) {
            suit(l, GearItems.Armor.SCRAPPER, i, 1, scrap, sizes[i] + 2, DeadHorizon.CLOTH.get(), 1 + sizes[i] / 3);
            suit(l, GearItems.Armor.HUNTER, i, 1, Items.LEATHER, sizes[i] / 2 + 1, DeadHorizon.CLOTH.get(), 3, steel, 1);
            suit(l, GearItems.Armor.SPIKED, i, 2, steel, sizes[i], DeadHorizon.BARBED_WIRE.get(), 2, parts, 1);
            suit(l, GearItems.Armor.IRONCLAD, i, 3, steel, sizes[i] * 3, parts, 4, DeadHorizon.ARMOR.get(GearItems.Armor.MILITARY).get(i).get(), 1);
            suit(l, GearItems.Armor.SHOCK, i, 3, steel, sizes[i] * 2, chip, 1 + sizes[i] / 4, DeadHorizon.BATTERY.get(), 2, copper, sizes[i]);
            suit(l, GearItems.Armor.EMBER, i, 3, DeadHorizon.EMBER_SHARD.get(), sizes[i] * 2, steel, sizes[i], Items.MAGMA_CREAM, 2, Items.DIAMOND, 1);
            suit(l, GearItems.Armor.NIGHT, i, 4, DeadHorizon.ARMOR.get(GearItems.Armor.HUNTER).get(i).get(), 1, steel, sizes[i] * 2, Items.PHANTOM_MEMBRANE, 1, chip, 1);
            suit(l, GearItems.Armor.FROST, i, 5, steel, sizes[i] * 3, DeadHorizon.CRYO_CELL.get(), sizes[i], Items.BLUE_ICE, 2, Items.DIAMOND, 2);
            suit(l, GearItems.Armor.BLOOD, i, 7, blood, sizes[i] * 2, steel, sizes[i] * 3, Items.NETHERITE_SCRAP, 1, chip, 2);
            suit(l, GearItems.Armor.TITAN, i, 8, blood, sizes[i] * 3, steel, sizes[i] * 8, DeadHorizon.ARMOR.get(GearItems.Armor.IRONCLAD).get(i).get(), 1, Items.NETHERITE_INGOT, 1);
            suit(l, GearItems.Armor.DOOM, i, 10, DeadHorizon.ARMOR.get(GearItems.Armor.TITAN).get(i).get(), 1, blood, sizes[i] * 6, DeadHorizon.GENE_CORE.get(), 1, Items.NETHERITE_INGOT, 2);
            suit(l, GearItems.Armor.VOID, i, 4, DeadHorizon.VOID_SHARD.get(), sizes[i] * 2, i == 1 ? DeadHorizon.VOID_CORE.get() : Items.ENDER_PEARL, i == 1 ? 1 : 2, Items.NETHERITE_SCRAP, 1, chip, 2);
            add(l, "scrap_bench", DeadHorizon.ARMOR.get(GearItems.Armor.POLICE).get(i).get(), 1, 1, steel, sizes[i] / 2 + 1, DeadHorizon.CLOTH.get(), 3, scrap, sizes[i]);
            add(l, "scrap_bench", DeadHorizon.ARMOR.get(GearItems.Armor.HAZMAT).get(i).get(), 1, 1, DeadHorizon.CLOTH.get(), sizes[i], DeadHorizon.CHEMICALS.get(), 1, Items.LEATHER, 1);
            add(l, "scrap_bench", DeadHorizon.ARMOR.get(GearItems.Armor.MILITARY).get(i).get(), 1, 3, steel, sizes[i] * 2, DeadHorizon.CLOTH.get(), 4, parts, 2);
        }
        // bags: each one is made from the one before and keeps what is inside
        bag(l, BackpackItem.Tier.WOOD, 1, Items.LEATHER, 2, DeadHorizon.CLOTH.get(), 4, Items.OAK_PLANKS, 6);
        bag(l, BackpackItem.Tier.COPPER, 1, copper, 16, DeadHorizon.CLOTH.get(), 4);
        bag(l, BackpackItem.Tier.IRON, 1, Items.IRON_INGOT, 16, DeadHorizon.CLOTH.get(), 6);
        bag(l, BackpackItem.Tier.SILVER, 2, DeadHorizon.SILVER.get(), 12, parts, 3);
        bag(l, BackpackItem.Tier.GOLD, 2, Items.GOLD_INGOT, 16, parts, 4);
        bag(l, BackpackItem.Tier.DIAMOND, 3, Items.DIAMOND, 8, steel, 12);
        bag(l, BackpackItem.Tier.NETHERITE, 4, Items.NETHERITE_INGOT, 1, DeadHorizon.EMBER_SHARD.get(), 12);
        add(l, "scrap_bench", DeadHorizon.SILVER.get(), 3, 1, Items.IRON_INGOT, 3, Items.QUARTZ, 1, DeadHorizon.CHEMICALS.get(), 1);
        // tools
        add(l, "scrap_bench", DeadHorizon.CHAINSAW.get(), 1, 2, steel, 10, parts, 4, DeadHorizon.FUEL.get(), 1, DeadHorizon.SAW_BLADE.get(), 2);
        add(l, "scrap_bench", DeadHorizon.DRILL.get(), 1, 2, steel, 14, parts, 6, Items.DIAMOND, 1, DeadHorizon.FUEL.get(), 1);
        add(l, "scrap_bench", DeadHorizon.ARMY_SHOVEL.get(), 1, 1, steel, 4, Items.STICK, 2, scrap, 2);
        add(l, "scrap_bench", DeadHorizon.BIG_SCYTHE.get(), 1, 1, steel, 5, Items.STICK, 3);
        add(l, "scrap_bench", DeadHorizon.GRAPPLE.get(), 1, 2, steel, 6, parts, 2, Items.STRING, 6);
        add(l, "scrap_bench", DeadHorizon.EMBER_PICKAXE.get(), 1, 3, DeadHorizon.EMBER_SHARD.get(), 12, Items.BLAZE_ROD, 2, Items.DIAMOND, 3);
        add(l, "scrap_bench", DeadHorizon.VOID_PICKAXE.get(), 1, 4, DeadHorizon.VOID_SHARD.get(), 16, Items.ENDER_PEARL, 4, Items.NETHERITE_SCRAP, 2);
        add(l, "scrap_bench", DeadHorizon.RADIO.get(), 1, 1, scrap, 30, copper, 6, Items.REDSTONE, 4, Items.IRON_INGOT, 4);
        add(l, "scrap_bench", DeadHorizon.BATTERY.get(), 1, 1, scrap, 14, copper, 6, Items.REDSTONE, 6);
        add(l, "scrap_bench", DeadHorizon.GRINDER.get(), 1, 1, scrap, 64, steel, 8, parts, 3);
        add(l, "scrap_bench", DeadHorizon.ROBOT_HEAD.get(), 1, 2, scrap, 60, Items.REDSTONE, 8, Items.GLASS, 2, parts, 4);
        add(l, "scrap_bench", DeadHorizon.ROBOT_BODY.get(), 1, 2, scrap, 120, steel, 14, DeadHorizon.BATTERY.get(), 2);
        add(l, "scrap_bench", DeadHorizon.ROBOT_ARMS.get(0).get(), 1, 2, scrap, 40, DeadHorizon.SAW_BLADE.get(), 4, parts, 3);
        add(l, "scrap_bench", DeadHorizon.ROBOT_ARMS.get(1).get(), 1, 2, scrap, 50, steel, 8, parts, 5);
        add(l, "scrap_bench", DeadHorizon.ROBOT_ARMS.get(2).get(), 1, 2, scrap, 80, steel, 12);
        for (int i = 0; i < 3; i++) add(l, "scrap_bench", DeadHorizon.ROBOTS.get(i).get(), 1, 2, DeadHorizon.ROBOT_HEAD.get(), 1, DeadHorizon.ROBOT_BODY.get(), 1, DeadHorizon.ROBOT_ARMS.get(i).get(), 1);
        add(l, "scrap_bench", DeadHorizon.OLD_MAP.get(), 1, 2, Items.PAPER, 4, Items.COMPASS, 1, scrap, 10);
        add(l, "gun_bench", DeadHorizon.ABYSS_SHARD.get(), 2, 3, DeadHorizon.BATTERY.get(), 1, DeadHorizon.CHEMICALS.get(), 2, Items.ENDER_PEARL, 1);
        add(l, "scrap_bench", DeadHorizon.ARCHITECT_BOOK.get(), 1, 1, Items.PAPER, 6, scrap, 4, Items.OAK_PLANKS, 4);
        add(l, "scrap_bench", DeadHorizon.SANDBAGS.get(), 4, 1, Items.SAND, 6, DeadHorizon.CLOTH.get(), 1);
        add(l, "scrap_bench", DeadHorizon.BARRICADE.get(), 4, 1, Items.OAK_PLANKS, 4, scrap, 1);
        add(l, "scrap_bench", DeadHorizon.MOTORBIKE.get(), 1, 2, steel, 16, parts, 8, scrap, 20, Items.LEATHER, 2, DeadHorizon.FUEL.get(), 1);
        // everything a gun can fire is also made at the gun bench
        add(l, "gun_bench", DeadHorizon.GRENADE.get(), 3, 1, steel, 1, powder, 3, scrap, 2);
        add(l, "gun_bench", DeadHorizon.FUEL.get(), 2, 1, Items.COAL, 4, DeadHorizon.CHEMICALS.get(), 1, scrap, 1);
        add(l, "gun_bench", DeadHorizon.BATTERY.get(), 1, 3, steel, 2, copper, 2, Items.REDSTONE, 4, parts, 1);
        add(l, "scrap_bench", DeadHorizon.ASH_BRICKS.get(), 8, 3, DeadHorizon.EMBER_SHARD.get(), 1, Items.BLACKSTONE, 8);
        add(l, "scrap_bench", DeadHorizon.VOID_BRICKS.get(), 8, 4, DeadHorizon.VOID_SHARD.get(), 1, Items.END_STONE, 8);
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
        l.add(new Recipe("gun_bench", DeadHorizon.GUNS.get(g).get(), 1, g.core(), costs));
    }

    private static void suit(List<Recipe> l, GearItems.Armor a, int piece, int core, Object... costs) {
        add(l, "scrap_bench", DeadHorizon.ARMOR.get(a).get(piece).get(), 1, core, costs);
    }

    private static void bag(List<Recipe> l, BackpackItem.Tier t, int core, Object... costs) {
        List<Cost> c = new ArrayList<>();
        if (t.ordinal() > 0) c.addAll(Cost.of(DeadHorizon.BAGS.get(BackpackItem.Tier.values()[t.ordinal() - 1]).get(), 1));
        c.addAll(Cost.of(costs));
        l.add(new Recipe("scrap_bench", DeadHorizon.BAGS.get(t).get(), 1, core, c));
    }

    /** The content of the bag that is about to be used up: the first one in the inventory, then the shared storage. */
    private static net.minecraft.nbt.CompoundTag content(ServerPlayer p, WorldData d, Recipe r) {
        if (!(r.result instanceof BackpackItem b) || b.tier.ordinal() == 0) return null;
        Item old = DeadHorizon.BAGS.get(BackpackItem.Tier.values()[b.tier.ordinal() - 1]).get();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(old)) return tag(p.getInventory().getItem(i));
        for (int i = 0; i < d.storage.getContainerSize(); i++) if (d.storage.getItem(i).is(old)) return tag(d.storage.getItem(i));
        return null;
    }

    private static net.minecraft.nbt.CompoundTag tag(ItemStack s) {
        return s.hasTag() ? s.getTag().copy() : null;
    }

    private static void add(List<Recipe> l, String station, ItemLike result, int count, int core, Object... costs) {
        l.add(new Recipe(station, result.asItem(), count, core, Cost.of(costs)));
    }

    public static void craft(ServerPlayer p, int index, net.minecraft.core.BlockPos pos) {
        if (index < 0 || index >= all().size()) return;
        Recipe r = all().get(index);
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64) return;
        if (!(p.level().getBlockState(pos).getBlock() instanceof BenchBlock b) || !b.station.equals(r.station)) return;
        make(p, r, pos);
    }

    /** Used by tests: makes the first recipe for an item without a bench. */
    static boolean make(ServerPlayer p, String id) {
        for (Recipe r : all()) if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.result).getPath().equals(id)) return make(p, r, p.blockPosition());
        return false;
    }

    private static boolean make(ServerPlayer p, Recipe r, net.minecraft.core.BlockPos pos) {
        WorldData d = WorldData.get(p.serverLevel());
        if (!p.getAbilities().instabuild && r.coreLevel > 1 && (d.core == null || d.coreLevel < r.coreLevel)) return false;
        net.minecraft.nbt.CompoundTag inside = p.getAbilities().instabuild ? null : content(p, d, r);
        if (!Cost.pay(p, r.costs)) return false;
        ItemStack out = new ItemStack(r.result, r.count);
        if (inside != null) out.setTag(inside);
        if (!p.getInventory().add(out)) p.drop(out, false);
        p.level().playSound(null, pos, ModSounds.get("ui.craft"), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.2F);
        p.inventoryMenu.broadcastChanges();
        return true;
    }
}
