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

    // ---- tools ----
    public static final Tier STEEL_TIER = new ForgeTier(2, 750, 7.0F, 2.5F, 14, BlockTags.NEEDS_IRON_TOOL,
            () -> Ingredient.of(STEEL.get()));
    public static final RegistryObject<Item> STEEL_PICKAXE = item("steel_pickaxe", () -> new PickaxeItem(STEEL_TIER, 1, -2.8F, new Item.Properties()) {});
    public static final RegistryObject<Item> STEEL_AXE = item("steel_axe", () -> new AxeItem(STEEL_TIER, 6.5F, -3.0F, new Item.Properties()) {});
    public static final RegistryObject<Item> STEEL_SHOVEL = item("steel_shovel", () -> new ShovelItem(STEEL_TIER, 1.5F, -3.0F, new Item.Properties()) {});
    public static final RegistryObject<Item> SPIKED_CLUB = item("spiked_club", () -> new SwordItem(Tiers.IRON, 4, -2.8F, new Item.Properties()) {});
    public static final RegistryObject<Item> KATANA = item("katana", () -> new SwordItem(STEEL_TIER, 6, -2.2F, new Item.Properties()) {});
    public static final RegistryObject<Item> WRENCH = item("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));

    // ---- medicine ----
    public static final RegistryObject<Item> BANDAGE = item("bandage", () -> new MedItem(MedItem.Kind.BANDAGE));
    public static final RegistryObject<Item> MEDKIT = item("medkit", () -> new MedItem(MedItem.Kind.MEDKIT));
    public static final RegistryObject<Item> SUPPRESSANT = item("suppressant", () -> new MedItem(MedItem.Kind.SUPPRESSANT));
    public static final RegistryObject<Item> SERUM = item("serum", () -> new MedItem(MedItem.Kind.SERUM));
    public static final RegistryObject<Item> VACCINE = item("vaccine", () -> new MedItem(MedItem.Kind.VACCINE));

    public static final RegistryObject<Item> BACKPACK = item("backpack", BackpackItem::new);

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

    // ---- blocks ----
    public static final RegistryObject<Block> CORE = block("core", () -> new CoreBlock(metal(5F)));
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
    public static final RegistryObject<Block> SENTRY = block("sentry", () -> new SentryBlock(metal(2.5F).noOcclusion()));
    public static final RegistryObject<Block> SPIKES = block("spikes", () -> new TrapBlock(false, metal(1.5F).noOcclusion().noCollission()));
    public static final RegistryObject<Block> BARBED_WIRE = block("barbed_wire", () -> new TrapBlock(true, metal(1.5F).noOcclusion().noCollission()));

    public static final RegistryObject<Block> SUPPLY_CRATE = block("supply_crate", () -> new SupplyCrateBlock(metal(3F)));

    public static final RegistryObject<BlockEntityType<SentryBlockEntity>> SENTRY_BE = BLOCK_ENTITIES.register("sentry",
            () -> BlockEntityType.Builder.of(SentryBlockEntity::new, SENTRY.get()).build(null));

    // ---- entities ----
    public static final Map<ZombieType, RegistryObject<EntityType<HordeZombie>>> ZOMBIES = new EnumMap<>(ZombieType.class);
    static {
        for (ZombieType z : ZombieType.values()) {
            ZOMBIES.put(z, ENTITIES.register(z.id, () -> EntityType.Builder
                    .<HordeZombie>of((type, level) -> new HordeZombie(type, level, z), MobCategory.MONSTER)
                    .sized(z.width, z.height).clientTrackingRange(8).build(ID + ":" + z.id)));
            item(z.id + "_spawn_egg", () -> new ForgeSpawnEggItem(ZOMBIES.get(z), z.color, 0x7A1010, new Item.Properties()));
        }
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
        ModSounds.SOUNDS.register(bus);
        WorldGen.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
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
