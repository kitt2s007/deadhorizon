package com.deadhorizon;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@Mod(DeadHorizon.ID)
public class DeadHorizon {
    public static final String ID = "deadhorizon";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    /** Every item, in creative-tab order. */
    public static final Map<String, RegistryObject<Item>> ALL = new LinkedHashMap<>();

    // ---- materials ----
    public static final RegistryObject<Item> SCRAP = simple("scrap");
    /** What is left of the dead that were sewn together. */
    public static final RegistryObject<Item> CRYSTAL = simple("blood_crystal");
    public static final RegistryObject<Item> MAP_PIECE = simple("map_piece");
    @SuppressWarnings("unchecked")
    public static final RegistryObject<Item>[] TROPHY = new RegistryObject[5], LAIR_MAP = new RegistryObject[8];
    static {
        String[] n = {"blood", "steel", "ice", "fire", "doom", "museum", "bank", "castle"};
        for (int i = 0; i < 8; i++) {
            final int k = i;
            if (i < 5) TROPHY[i] = simple("trophy_" + n[i]);
            LAIR_MAP[i] = item("map_" + n[i], () -> new Lairs.LairMap(k));
        }
    }
    public static final RegistryObject<Item> ROBOT_UPGRADE = simple("robot_upgrade");
    public static final RegistryObject<Item> STEEL_BLEND = simple("steel_blend");
    public static final RegistryObject<Item> STEEL = simple("steel_ingot");
    public static final RegistryObject<Item> PARTS = simple("parts");
    public static final RegistryObject<Item> CHEMICALS = simple("chemicals");
    public static final RegistryObject<Item> CLOTH = simple("cloth");
    public static final RegistryObject<Item> HERB = simple("herb");
    public static final RegistryObject<Item> RARE_HERB = simple("rare_herb");
    public static final RegistryObject<Item> TISSUE = simple("tissue");
    public static final RegistryObject<Item> MICROCHIP = simple("microchip");
    public static final RegistryObject<Item> BATTERY = simple("battery");
    public static final RegistryObject<Item> GENE_CORE = simple("gene_core");
    public static final RegistryObject<Item> FRAME2 = simple("gun_frame_2");
    public static final RegistryObject<Item> FRAME3 = simple("gun_frame_3");
    public static final RegistryObject<Item> FRAME4 = simple("gun_frame_4");

    // ---- ammo ----
    public static final RegistryObject<Item> AMMO_9MM = simple("ammo_9mm");
    public static final RegistryObject<Item> AMMO_12GA = simple("ammo_12ga");
    public static final RegistryObject<Item> AMMO_MAGNUM = simple("ammo_magnum");
    public static final RegistryObject<Item> AMMO_556 = simple("ammo_556");
    public static final RegistryObject<Item> AMMO_762 = simple("ammo_762");
    public static final RegistryObject<Item> AMMO_50 = simple("ammo_50");
    public static final RegistryObject<Item> STEEL_BOLT = simple("steel_bolt");
    public static final RegistryObject<Item> FLARE = simple("flare");

    public static final RegistryObject<Item> NAILS = simple("nails");
    public static final RegistryObject<Item> SAW_BLADE = simple("saw_blade");
    public static final RegistryObject<Item> CRYO_CELL = simple("cryo_cell");
    public static final RegistryObject<Item> ABYSS_SHARD = simple("abyss_shard");
    public static final RegistryObject<Item> SILVER = simple("silver_ingot");

    // ---- tools ----
    public static final Tier STEEL_TIER = new ForgeTier(2, 750, 7.0F, 2.5F, 14, BlockTags.NEEDS_IRON_TOOL,
            () -> Ingredient.of(STEEL.get()));
    public static final RegistryObject<Item> STEEL_PICKAXE = item("steel_pickaxe", () -> new PickaxeItem(STEEL_TIER, 1, -2.8F, new Item.Properties()) {});
    public static final RegistryObject<Item> STEEL_AXE = item("steel_axe", () -> new AxeItem(STEEL_TIER, 6.5F, -3.0F, new Item.Properties()) {});
    public static final RegistryObject<Item> STEEL_SHOVEL = item("steel_shovel", () -> new ShovelItem(STEEL_TIER, 1.5F, -3.0F, new Item.Properties()) {});
    public static final RegistryObject<Item> SPIKED_CLUB = item("spiked_club", () -> new SwordItem(Tiers.IRON, 4, -2.8F, new Item.Properties()) {});
    public static final RegistryObject<Item> KATANA = item("katana", () -> new SwordItem(STEEL_TIER, 6, -2.2F, new Item.Properties()) {});
    public static final RegistryObject<Item> WRENCH = item("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));

    public static final Tier MOTOR_TIER = new ForgeTier(3, 1400, 9.0F, 3F, 12, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(STEEL.get()));
    public static final Tier EMBER_TIER = new ForgeTier(3, 1900, 10.0F, 3.5F, 18, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(Items.BLAZE_ROD));
    public static final Tier VOID_TIER = new ForgeTier(4, 2800, 12.0F, 5F, 22, net.minecraftforge.common.Tags.Blocks.NEEDS_NETHERITE_TOOL, () -> Ingredient.of(Items.ENDER_PEARL));
    public static final RegistryObject<Item> CHAINSAW = item("chainsaw", () -> new Tools.Chainsaw(MOTOR_TIER));
    public static final RegistryObject<Item> DRILL = item("drill", () -> new Tools.Drill(MOTOR_TIER));
    public static final RegistryObject<Item> ARMY_SHOVEL = item("army_shovel", () -> new Tools.Spade(STEEL_TIER));
    public static final RegistryObject<Item> BIG_SCYTHE = item("big_scythe", () -> new Tools.Scythe(STEEL_TIER));
    public static final RegistryObject<Item> GRAPPLE = item("grapple", Tools.Hook::new);
    public static final RegistryObject<Item> EMBER_PICKAXE = item("ember_pickaxe", () -> new Tools.Pick(EMBER_TIER, true));
    public static final RegistryObject<Item> VOID_PICKAXE = item("void_pickaxe", () -> new Tools.Pick(VOID_TIER, false));
    public static final RegistryObject<Item> BLOOD_SCYTHE = item("blood_scythe", () -> new Lairs.BloodScythe(VOID_TIER));
    public static final RegistryObject<Item> QUAKE_HAMMER = item("quake_hammer", () -> new Lairs.QuakeHammer(VOID_TIER));
    public static final RegistryObject<Item> OLD_MAP = item("old_map", Undercity.OldMap::new);
    public static final RegistryObject<Item> ARCHITECT_BOOK = item("architect_book", Blueprints.Book::new);

    // ---- medicine ----
    public static final RegistryObject<Item> BANDAGE = item("bandage", () -> new MedItem(MedItem.Kind.BANDAGE));
    public static final RegistryObject<Item> MEDKIT = item("medkit", () -> new MedItem(MedItem.Kind.MEDKIT));
    public static final RegistryObject<Item> SUPPRESSANT = item("suppressant", () -> new MedItem(MedItem.Kind.SUPPRESSANT));
    public static final RegistryObject<Item> SERUM = item("serum", () -> new MedItem(MedItem.Kind.SERUM));
    public static final RegistryObject<Item> VACCINE = item("vaccine", () -> new MedItem(MedItem.Kind.VACCINE));

    public static final Map<BackpackItem.Tier, RegistryObject<Item>> BAGS = new EnumMap<>(BackpackItem.Tier.class);
    static {
        for (BackpackItem.Tier t : BackpackItem.Tier.values()) BAGS.put(t, item(t.id, () -> new BackpackItem(t)));
    }
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<BackpackItem.Menu>> BAG_MENU = MENUS.register("bag", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(
            (id, inv, buf) -> new BackpackItem.Menu(id, inv, inv.getSelected(), BackpackItem.Tier.values()[buf.readVarInt()])));

    // ---- skins ----
    public static final Map<Skin, RegistryObject<Item>> SKINS = new EnumMap<>(Skin.class);
    static {
        for (Skin s : Skin.values()) SKINS.put(s, item("skin_" + s.id, () -> new SkinItem(s)));
    }

    // ---- guns ----
    public static final Map<GunType, RegistryObject<Item>> GUNS = new EnumMap<>(GunType.class);
    static {
        for (GunType g : GunType.values()) GUNS.put(g, item(g.id, () -> new GunItem(g)));
    }

    // ---- 0.3 gear ----
    public static final RegistryObject<Item> EMBER_SHARD = simple("ember_shard");
    public static final RegistryObject<Item> EMBER_CORE = simple("ember_core");
    public static final RegistryObject<Item> VOID_SHARD = simple("void_shard");
    public static final RegistryObject<Item> VOID_CORE = simple("void_core");
    public static final RegistryObject<Item> PERK_CHIP = item("perk_chip", Arms.Chip::new);
    public static final RegistryObject<Item> FUEL = simple("fuel");
    public static final RegistryObject<Item> GRENADE = item("grenade", () -> new GearItems.Throw(Thrown.Kind.GRENADE));
    public static final RegistryObject<Item> MOLOTOV = item("molotov", () -> new GearItems.Throw(Thrown.Kind.MOLOTOV));
    public static final RegistryObject<Item> SMOKE_BOMB = item("smoke_bomb", () -> new GearItems.Throw(Thrown.Kind.SMOKE));
    public static final RegistryObject<Item> FLASHLIGHT = item("flashlight", GearItems.Flashlight::new);
    public static final RegistryObject<Item> BINOCULARS = item("binoculars", GearItems.Binoculars::new);
    public static final RegistryObject<Item> BICYCLE = item("bicycle", () -> new GearItems.Bike(false));
    public static final RegistryObject<Item> MOTORBIKE = item("motorbike", () -> new GearItems.Bike(true));
    public static final RegistryObject<Item> GAS_MASK = item("gas_mask", () -> new ArmorItem(GearItems.Armor.GAS_MASK, ArmorItem.Type.HELMET, new Item.Properties()));
    /** Set id to helmet, chestplate, leggings, boots. */
    public static final Map<GearItems.Armor, java.util.List<RegistryObject<Item>>> ARMOR = new EnumMap<>(GearItems.Armor.class);
    static {
        for (GearItems.Armor a : GearItems.Armor.SETS) {
            java.util.List<RegistryObject<Item>> set = new java.util.ArrayList<>();
            for (ArmorItem.Type t : ArmorItem.Type.values()) set.add(item(a.id + "_" + t.getName(), () -> new ArmorItem(a, t, a == GearItems.Armor.EMBER || a == GearItems.Armor.VOID ? new Item.Properties().fireResistant() : new Item.Properties())));
            ARMOR.put(a, set);
        }
    }

    /** Saw, gun and shield. */
    public static final java.util.List<RegistryObject<Item>> ROBOTS = new java.util.ArrayList<>(), ROBOT_ARMS = new java.util.ArrayList<>();
    public static final RegistryObject<Item> ROBOT_HEAD = simple("robot_head");
    public static final RegistryObject<Item> ROBOT_BODY = simple("robot_body");
    static {
        String[] arms = {"saw", "gun", "shield"};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            ROBOT_ARMS.add(simple("robot_arm_" + arms[i]));
            ROBOTS.add(item("robot_" + arms[i], () -> new ScrapBot.Kit(n)));
        }
    }

    public static final RegistryObject<Item> NOTE = item("note", Relics.Note::new);

    // ---- blocks ----
    public static final RegistryObject<Block> CORE = block("core", () -> new CoreBlock(BlockBehaviour.Properties.of().strength(5F, 3600000F).sound(SoundType.METAL).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Block> SCRAP_BENCH = block("scrap_bench", () -> new BenchBlock("scrap_bench", metal(2.5F)));
    public static final RegistryObject<Block> GUN_BENCH = block("gun_bench", () -> new BenchBlock("gun_bench", metal(2.5F)));
    public static final RegistryObject<Block> MED_BENCH = block("med_bench", () -> new BenchBlock("med_bench", metal(2.5F)));
    public static final RegistryObject<Block> WORKSHOP = block("workshop", () -> new BenchBlock("workshop", metal(2.5F)));
    @SuppressWarnings("unchecked")
    public static final RegistryObject<Block>[] WALLS = new RegistryObject[5];
    static {
        String[] names = {"wall_wood", "wall_stone", "wall_steel", "wall_concrete", "wall_electro"};
        int[] hp = {200, 500, 1200, 2500, 4000};
        int[] need = {2, 3, 4, 4, 4};
        for (int i = 0; i < 5; i++) {
            final int n = i;
            WALLS[i] = block(names[i], () -> new WallBlock(n + 1, hp[n], need[n],
                    BlockBehaviour.Properties.of().strength(2F + n, 6F + n * 3).sound(n == 0 ? SoundType.WOOD : n == 1 ? SoundType.STONE : SoundType.METAL)));
        }
    }
    public static final RegistryObject<Block> SENTRY = block("sentry", () -> new SentryBlock(SentryBlock.Kind.GUN, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> FLAME_TURRET = block("flame_turret", () -> new SentryBlock(SentryBlock.Kind.FLAME, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> TESLA_TURRET = block("tesla_turret", () -> new SentryBlock(SentryBlock.Kind.TESLA, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> LASER_TURRET = block("laser_turret", () -> new SentryBlock(SentryBlock.Kind.LASER, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> BLOOD_TABLE = block("blood_table", () -> new BloodTable(metal(3F).lightLevel(s -> 7)));
    public static final RegistryObject<Block> SORTER = block("sorter", () -> new Sorter(metal(2.5F)));
    public static final RegistryObject<Block> MAP_TABLE = block("map_table", () -> new Lairs.MapTable(metal(2.5F)));
    public static final RegistryObject<Block> FUSION_FORGE = block("fusion_forge", () -> new Lairs.Forge(metal(4F).lightLevel(s -> 11)));
    public static final RegistryObject<Block> SPIKES = block("spikes", () -> new TrapBlock(false, metal(1.5F).noOcclusion().noCollission()));
    public static final RegistryObject<Block> BARBED_WIRE = block("barbed_wire", () -> new TrapBlock(true, metal(1.5F).noOcclusion().noCollission()));

    public static final RegistryObject<Block> MINE = block("mine", () -> new Gadgets.Mine(metal(0.8F).noOcclusion().noCollission()));
    public static final RegistryObject<Block> PIT_COVER = block("pit_cover", () -> new Gadgets.PitCover(BlockBehaviour.Properties.of().strength(1F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> OIL = block("oil", () -> new Gadgets.Oil(BlockBehaviour.Properties.of().strength(0.3F).sound(SoundType.SLIME_BLOCK).noOcclusion().noCollission()));
    public static final RegistryObject<Block> ELECTRIC_FENCE = block("electric_fence", () -> new Gadgets.Wired(false, 1, metal(1.5F).noOcclusion()));
    public static final RegistryObject<Block> SAW_TRAP = block("saw_trap", () -> new Gadgets.Wired(true, 4, metal(2F).noOcclusion()));
    public static final RegistryObject<Block> LURE = block("lure", () -> new Gadgets.Lure(metal(2F)));
    public static final RegistryObject<Block> SPOTLIGHT = block("spotlight", () -> new Gadgets.Spotlight(metal(1.5F)));
    public static final RegistryObject<Block> STEEL_DOOR = block("steel_door", () -> new Gadgets.SteelDoor(metal(4F).noOcclusion()));
    public static final RegistryObject<Block> GENERATOR = block("generator", () -> new Gadgets.Generator(metal(2.5F)));

    private static BlockBehaviour.Properties loose(SoundType s) {
        return BlockBehaviour.Properties.of().strength(0.4F).sound(s).noOcclusion().noCollission().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY);
    }
    public static final RegistryObject<Block> ASH_BRICKS = block("ash_bricks", () -> new Block(BlockBehaviour.Properties.of().strength(2.5F, 9F).sound(SoundType.NETHER_BRICKS)));
    public static final RegistryObject<Block> VOID_BRICKS = block("void_bricks", () -> new Block(BlockBehaviour.Properties.of().strength(2.5F, 9F).sound(SoundType.DEEPSLATE_BRICKS)));
    public static final RegistryObject<Block> SANDBAGS = block("sandbags", () -> new Relics.Thin(true, BlockBehaviour.Properties.of().strength(1.2F, 8F).sound(SoundType.SAND).noOcclusion()));
    public static final RegistryObject<Block> BARRICADE = block("barricade", () -> new Relics.Thin(false, BlockBehaviour.Properties.of().strength(1F, 3F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> MILITARY_CRATE = block("military_crate", () -> new Block(BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.WOOD)));
    public static final RegistryObject<Block> BLOOD_STAIN = block("blood_stain", () -> new Relics.Decal(loose(SoundType.SLIME_BLOCK)));
    public static final RegistryObject<Block> LITTER = block("litter", () -> new Relics.Decal(loose(SoundType.WOOL)));
    public static final RegistryObject<Block> POSTER = block("poster", () -> new Relics.Poster(loose(SoundType.WOOL)));
    public static final RegistryObject<Block> REMAINS = block("remains", () -> new Relics.Remains(loose(SoundType.BONE_BLOCK)));
    public static final RegistryObject<Block> VAULT = block("vault", () -> new Relics.Vault(BlockBehaviour.Properties.of().strength(50F, 1200F).sound(SoundType.METAL).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    public static final RegistryObject<Block> STRONGBOX = block("strongbox", () -> new Strongbox(BlockBehaviour.Properties.of().strength(50F, 1200F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 6).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    public static final RegistryObject<Block> SEAL_ALTAR = block("seal_altar", () -> new Undercity.Altar(BlockBehaviour.Properties.of().strength(-1F, 3600000F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 9).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Block> SEAL_GATE = block("seal_gate", () -> new Block(BlockBehaviour.Properties.of().strength(-1F, 3600000F).sound(SoundType.AMETHYST).lightLevel(s -> 7).noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    private static BlockBehaviour.Properties fixed(SoundType s, int light) {
        return BlockBehaviour.Properties.of().strength(-1F, 3600000F).sound(s).lightLevel(x -> light).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
    }
    public static final RegistryObject<Block> LAIR_ALTAR = block("lair_altar", () -> new Lairs.Heart(fixed(SoundType.NETHERITE_BLOCK, 10)));
    public static final RegistryObject<Block> LAIR_RELAY = block("lair_relay", () -> new Lairs.Relay(BlockBehaviour.Properties.of().strength(-1F, 3600000F).sound(SoundType.METAL).lightLevel(s -> s.getValue(Lairs.Relay.LIT) ? 15 : 6).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Block> LAIR_VENT = block("lair_vent", () -> new Lairs.Vent(BlockBehaviour.Properties.of().strength(3F, 9F).sound(SoundType.METAL).noLootTable()));
    public static final RegistryObject<Block> LAIR_GATE = block("lair_gate", () -> new Block(fixed(SoundType.CHAIN, 5).noOcclusion()));

    // ---- 9.0
    public static final RegistryObject<Block> FLESH = block("flesh_block", () -> new FleshBlock(BlockBehaviour.Properties.of().strength(0.5F, 1F).sound(SoundType.SLIME_BLOCK).noLootTable()));
    public static final RegistryObject<Block> MORTAR_TURRET = block("mortar_turret", () -> new SentryBlock(SentryBlock.Kind.MORTAR, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> FROST_TURRET = block("frost_turret", () -> new SentryBlock(SentryBlock.Kind.FROST, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> HEAL_TURRET = block("heal_turret", () -> new SentryBlock(SentryBlock.Kind.HEAL, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> MAGNET_TURRET = block("magnet_turret", () -> new SentryBlock(SentryBlock.Kind.MAGNET, metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> AMMO_HUB = block("ammo_hub", () -> new Devices.Device(Devices.Type.HUB, metal(2F)));
    public static final RegistryObject<Block> AMMO_PRESS = block("ammo_press", () -> new Devices.Device(Devices.Type.PRESS, metal(2F)));
    public static final RegistryObject<Block> TELEPORT_GATE = block("teleport_gate", () -> new Devices.Device(Devices.Type.GATE, metal(2F).lightLevel(s -> 10).noOcclusion()));
    public static final RegistryObject<Block> ENERGY_SHIELD = block("energy_shield", () -> new Devices.Device(Devices.Type.SHIELD, metal(2F).lightLevel(s -> 8)));
    public static final RegistryObject<Block> PUSHER = block("pusher_belt", () -> new Devices.Pusher(metal(2F)));
    public static final RegistryObject<Block> HEAL_WALL = block("healing_wall", () -> new Devices.HealWall(metal(6F)));
    public static final RegistryObject<Block> LAVA_FLOOR = block("lava_floor", () -> new Devices.LavaFloor(metal(3F).lightLevel(s -> s.getValue(Devices.LavaFloor.LIT) ? 12 : 0)));
    public static final RegistryObject<Block> ALARM_BELL = block("alarm_bell", () -> new Devices.Device(Devices.Type.BELL, metal(2F)));
    public static final RegistryObject<Block> DISPLAY_CASE = block("display_case", () -> new Devices.Device(Devices.Type.CASE, metal(1.5F).noOcclusion().lightLevel(s -> 9)));
    public static final RegistryObject<Block> HEIST_GATE = block("heist_gate", () -> new Heist.Gate(fixed(SoundType.METAL, 0).noOcclusion()));
    public static final RegistryObject<Block> HEIST_SAFE = block("heist_safe", () -> new Heist.Safe(fixed(SoundType.NETHERITE_BLOCK, 0)));
    public static final RegistryObject<Block> HEIST_LASER = block("heist_laser", () -> new Heist.Laser(BlockBehaviour.Properties.of().strength(-1F, 3600000F).noLootTable().noCollission().noOcclusion().lightLevel(s -> s.getValue(Heist.Laser.HIDDEN) && !s.getValue(Heist.Laser.SEEN) ? 0 : 4).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Block> HEIST_WHEEL = block("heist_wheel", () -> new Heist.Wheel(fixed(SoundType.METAL, 6)));
    public static final RegistryObject<Block> SECRET_SHELF = block("secret_shelf", () -> new Heist.Shelf(BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.WOOD).noLootTable()));
    public static final RegistryObject<BlockEntityType<Devices.DeviceEntity>> DEVICE_BE = BLOCK_ENTITIES.register("device",
            () -> BlockEntityType.Builder.of(Devices.DeviceEntity::new, AMMO_HUB.get(), AMMO_PRESS.get(), TELEPORT_GATE.get(), ENERGY_SHIELD.get(), ALARM_BELL.get(), DISPLAY_CASE.get()).build(null));
    public static final Map<Loot9.Blade, RegistryObject<Item>> BLADES = new EnumMap<>(Loot9.Blade.class);
    static {
        String[] ids = {"fire_blade", "ice_blade", "bolt_blade", "venom_blade", "shadow_blade", "twin_blades", "great_blade", "laser_blade", "chain_blade", "soul_blade", "silent_dagger", "steel_fists", "dragon_spear", "throwing_axe"};
        for (Loot9.Blade b : Loot9.Blade.values()) BLADES.put(b, item(ids[b.ordinal()], () -> new Loot9.Sword(b, VOID_TIER)));
    }
    public static final RegistryObject<Item> MIRROR_SHIELD = item("mirror_shield", Loot9.Mirror::new);
    public static final RegistryObject<Item> SILENT_BOOTS = item("silent_boots", Loot9.Boots::new);
    public static final Map<Loot9.Trick, RegistryObject<Item>> TRICKS = new EnumMap<>(Loot9.Trick.class);
    static {
        String[] ids = {"cloak", "xray_goggles", "paper_box", "straw_doll", "alarm_jammer", "escape_rope", "pickpocket_glove", "glow_powder", "stop_watch"};
        for (Loot9.Trick t : Loot9.Trick.values()) TRICKS.put(t, item(ids[t.ordinal()], () -> new Loot9.Gadget(t)));
    }
    public static final RegistryObject<Item> LOCKPICK = item("lockpick", () -> new Item(new Item.Properties().durability(5)));
    public static final RegistryObject<Item> SLEEP_DART = item("sleep_dart", () -> new GearItems.Throw(Thrown.Kind.DART));
    public static final RegistryObject<Item> LURE_COIN = item("lure_coin", () -> new GearItems.Throw(Thrown.Kind.COIN));
    public static final RegistryObject<Item> SCENT_BOMB = item("scent_bomb", () -> new GearItems.Throw(Thrown.Kind.STINK));
    public static final RegistryObject<Item> THIEF_BAG = item("thief_bag", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> VAULT_KEY = simple("vault_key");
    public static final RegistryObject<Item> PHARAOH_EYE = item("pharaoh_eye", () -> new Loot9.Relic(0));
    public static final RegistryObject<Item> GOLDEN_HAND = item("golden_hand", () -> new Loot9.Relic(1));
    public static final RegistryObject<Item> BLOOD_RING = item("blood_ring", () -> new Loot9.Relic(2));
    public static final RegistryObject<EntityType<Guard>> GUARD = ENTITIES.register("guard", () -> EntityType.Builder.<Guard>of(Guard::new, MobCategory.MISC)
            .sized(0.7F, 2.1F).clientTrackingRange(8).build(ID + ":guard"));

    public static final RegistryObject<Block> RADIO = block("radio", () -> new Radio(metal(1.5F).noOcclusion()));
    public static final RegistryObject<Block> GRINDER = block("grinder", () -> new Grinder(metal(2.5F).lightLevel(s -> s.getValue(Grinder.BET) > 0 ? 10 : 0)));

    public static final RegistryObject<Block> SUPPLY_CRATE = block("supply_crate", () -> new SupplyCrateBlock(metal(3F)));

    public static final RegistryObject<BlockEntityType<SentryBlockEntity>> SENTRY_BE = BLOCK_ENTITIES.register("sentry",
            () -> BlockEntityType.Builder.of(SentryBlockEntity::new, SENTRY.get(), FLAME_TURRET.get(), TESLA_TURRET.get(), LASER_TURRET.get(), MORTAR_TURRET.get(), FROST_TURRET.get(), HEAL_TURRET.get(), MAGNET_TURRET.get()).build(null));
    public static final RegistryObject<BlockEntityType<Gadgets.GeneratorEntity>> GENERATOR_BE = BLOCK_ENTITIES.register("generator",
            () -> BlockEntityType.Builder.of(Gadgets.GeneratorEntity::new, GENERATOR.get()).build(null));

    // ---- particles ----
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    public static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> BLOOD = PARTICLES.register("blood", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    public static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> BULLET_HOLE = PARTICLES.register("bullet_hole", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    public static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> SHELL = PARTICLES.register("shell", () -> new net.minecraft.core.particles.SimpleParticleType(false));

    // ---- entities ----
    private static EntityType.Builder<HordeZombie> fire(ZombieType z, EntityType.Builder<HordeZombie> b) {
        return z.nether() || z == ZombieType.FURNACE ? b.fireImmune() : b;
    }

    public static final RegistryObject<EntityType<Survivor>> SURVIVOR = ENTITIES.register("survivor", () -> EntityType.Builder.<Survivor>of(Survivor::new, MobCategory.CREATURE)
            .sized(0.6F, 1.8F).clientTrackingRange(8).build(ID + ":survivor"));
    public static final RegistryObject<EntityType<ScrapBot>> SCRAP_BOT = ENTITIES.register("scrap_bot", () -> EntityType.Builder.<ScrapBot>of(ScrapBot::new, MobCategory.MISC)
            .sized(0.8F, 1.6F).clientTrackingRange(8).build(ID + ":scrap_bot"));
    public static final RegistryObject<EntityType<StoryNpc>> STORY_NPC = ENTITIES.register("story_npc", () -> EntityType.Builder.<StoryNpc>of(StoryNpc::new, MobCategory.MISC)
            .sized(0.6F, 1.8F).clientTrackingRange(10).build(ID + ":story_npc"));
    public static final RegistryObject<EntityType<Thrown>> THROWN = ENTITIES.register("thrown", () -> EntityType.Builder.<Thrown>of(Thrown::new, MobCategory.MISC)
            .sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5).build(ID + ":thrown"));
    public static final RegistryObject<EntityType<Thrown>> BOULDER = ENTITIES.register("boulder", () -> EntityType.Builder.<Thrown>of(Thrown::new, MobCategory.MISC)
            .sized(1.2F, 1.2F).clientTrackingRange(8).updateInterval(5).build(ID + ":boulder"));
    public static final RegistryObject<EntityType<Bicycle>> BICYCLE_ENTITY = ENTITIES.register("bicycle", () -> EntityType.Builder.of(Bicycle::new, MobCategory.MISC)
            .sized(0.8F, 1.1F).clientTrackingRange(8).build(ID + ":bicycle"));
    public static final RegistryObject<EntityType<Motorbike>> MOTORBIKE_ENTITY = ENTITIES.register("motorbike", () -> EntityType.Builder.of(Motorbike::new, MobCategory.MISC)
            .sized(1.0F, 1.2F).clientTrackingRange(10).updateInterval(2).build(ID + ":motorbike"));
    public static final Map<ZombieType, RegistryObject<EntityType<HordeZombie>>> ZOMBIES = new EnumMap<>(ZombieType.class);
    static {
        for (ZombieType z : ZombieType.values()) {
            ZOMBIES.put(z, ENTITIES.register(z.id, () -> fire(z, EntityType.Builder
                    .<HordeZombie>of((type, level) -> new HordeZombie(type, level, z), MobCategory.MONSTER))
                    .sized(z.width, z.height).clientTrackingRange(z.giant() ? 12 : 8).build(ID + ":" + z.id)));
            item(z.id + "_spawn_egg", () -> new ForgeSpawnEggItem(ZOMBIES.get(z), z.color, 0x7A1010, new Item.Properties()));
        }
    }

    static {
        item("survivor_spawn_egg", () -> new ForgeSpawnEggItem(SURVIVOR, 0x7A5A34, 0xE4E8E8, new Item.Properties()));
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.deadhorizon"))
            .icon(() -> new ItemStack(GUNS.get(GunType.A5).get()))
            .displayItems((params, out) -> ALL.values().forEach(r -> out.accept(r.get())))
            .build());

    public DeadHorizon() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        MENUS.register(bus);
        PARTICLES.register(bus);
        Ench.ALL.register(bus);
        ModSounds.SOUNDS.register(bus);
        WorldGen.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Options.SPEC);
        Net.register();
    }

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(ID, path);
    }

    private static BlockBehaviour.Properties metal(float strength) {
        return BlockBehaviour.Properties.of().strength(strength, 8F).sound(SoundType.METAL);
    }

    private static RegistryObject<Item> simple(String id) {
        return item(id, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<Item> item(String id, Supplier<Item> s) {
        RegistryObject<Item> r = ITEMS.register(id, s);
        ALL.put(id, r);
        return r;
    }

    private static RegistryObject<Block> block(String id, Supplier<Block> s) {
        RegistryObject<Block> r = BLOCKS.register(id, s);
        item(id, () -> new BlockItem(r.get(), new Item.Properties()));
        return r;
    }

    public static boolean isOverworld(Level l) {
        return l.dimension() == Level.OVERWORLD;
    }
}
