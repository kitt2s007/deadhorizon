package com.deadhorizon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;

/** Everything that turns a normal overworld into a ruined one. */
public final class WorldGen {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, DeadHorizon.ID);
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, DeadHorizon.ID);
    private static final DeferredRegister<Codec<? extends BiomeModifier>> MODIFIERS = DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, DeadHorizon.ID);

    public static final RegistryObject<Feature<?>> RUIN = FEATURES.register("ruin", RuinFeature::new);
    public static final RegistryObject<StructurePlacementType<?>> DISTANCE = PLACEMENTS.register("distance", () -> (StructurePlacementType<DistancePlacement>) () -> DistancePlacement.CODEC);
    public static final RegistryObject<Codec<? extends BiomeModifier>> WASTELAND = MODIFIERS.register("wasteland", () -> Codec.unit(Wasteland.INSTANCE));

    private WorldGen() {}

    public static void register(IEventBus bus) {
        FEATURES.register(bus);
        PLACEMENTS.register(bus);
        MODIFIERS.register(bus);
    }

    // ---------------------------------------------------------------- colours of sky, fog, water and plants

    public static final class Wasteland implements BiomeModifier {
        static final Wasteland INSTANCE = new Wasteland();

        @Override
        public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder b) {
            if (phase != Phase.AFTER_EVERYTHING || !biome.is(BiomeTags.IS_OVERWORLD)) return;
            b.getSpecialEffects().skyColor(0x8E8B7F).fogColor(0x9A9382).waterColor(0x4C5A48).waterFogColor(0x20281E)
                    .grassColorOverride(0x7E7450).foliageColorOverride(0x72603A);
        }

        @Override
        public Codec<? extends BiomeModifier> codec() {
            return WASTELAND.get();
        }
    }

    // ---------------------------------------------------------------- spread placement that starts at a distance from the origin

    public static final class DistancePlacement extends RandomSpreadStructurePlacement {
        public static final Codec<DistancePlacement> CODEC = RecordCodecBuilder.create(i -> placementCodec(i).and(i.group(
                Codec.intRange(1, 4096).fieldOf("spacing").forGetter(DistancePlacement::spacing),
                Codec.intRange(0, 4096).fieldOf("separation").forGetter(DistancePlacement::separation),
                Codec.INT.optionalFieldOf("min_distance", 0).forGetter(p -> p.min))).apply(i, DistancePlacement::new));
        private final int min;

        @SuppressWarnings("deprecation")
        public DistancePlacement(Vec3i offset, FrequencyReductionMethod method, float frequency, int salt, Optional<ExclusionZone> zone, int spacing, int separation, int min) {
            super(offset, method, frequency, salt, zone, spacing, separation, RandomSpreadType.LINEAR);
            this.min = min;
        }

        @Override
        protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
            double d = Math.sqrt((double) x * x + (double) z * z) * 16;
            // keep the first few blocks around spawn free
            return d >= Math.max(48, min) && super.isPlacementChunk(state, x, z);
        }

        @Override
        public StructurePlacementType<?> type() {
            return DISTANCE.get();
        }
    }

    // ---------------------------------------------------------------- dead trees, cracked roads, wrecks

    public static final class RuinFeature extends Feature<NoneFeatureConfiguration> {
        private static final Block[] PAINT = {Blocks.RED_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.GREEN_TERRACOTTA, Blocks.BROWN_TERRACOTTA};

        public RuinFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        private static double wave(int x, int z) {
            return Math.sin(x / 31.0) + Math.sin(z / 37.0) + Math.sin((x + z) / 53.0) + 0.6 * Math.sin((x - z) / 17.0);
        }

        private static boolean soil(BlockState s) {
            return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.MYCELIUM);
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            WorldGenLevel level = ctx.level();
            RandomSource r = ctx.random();
            int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
            boolean built = hasBuilding(level, x0 >> 4, z0 >> 4);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            strip(level, r, x0, z0, p);
            for (int x = x0; x < x0 + 16; x++) {
                for (int z = z0; z < z0 + 16; z++) {
                    int rz = Math.floorMod(z + 90, 224), rx = Math.floorMod(x + 60, 288);
                    boolean road = !built && (rz < 7 || rx < 7);
                    boolean dead = wave(x, z) > -1.15 || road; // about 70% of the land
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    int y = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), top) - 1;
                    for (int n = 0; n < 48; n++, y--) {
                        p.set(x, y, z);
                        BlockState s = level.getBlockState(p);
                        if (s.isAir()) continue;
                        if (s.getBlock() instanceof LeavesBlock) {
                            if (road) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        } else if (s.is(BlockTags.LOGS)) {
                            if (road) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        } else if (s.is(Blocks.VINE) || s.is(BlockTags.FLOWERS) || s.is(Blocks.GRASS) || s.is(Blocks.FERN) || s.getBlock() instanceof DoublePlantBlock || s.is(Blocks.SNOW) && road) {
                            if (dead) {
                                boolean bush = !road && r.nextInt(9) == 0 && soil(level.getBlockState(p.below()));
                                level.setBlock(p, (bush ? Blocks.DEAD_BUSH : Blocks.AIR).defaultBlockState(), 2);
                            }
                        } else {
                            if (soil(s)) ground(level, r, p, x, z, road, rz < 7 ? rz : rx, rz < 7 ? x : z, dead);
                            break;
                        }
                    }
                }
            }
            if (!built) {
                int x = x0 + 4 + r.nextInt(7), z = z0 + 4 + r.nextInt(7);
                int roll = r.nextInt(100);
                if (roll < 9) car(level, r, x, z);
                else if (roll < 20) rubble(level, r, x, z);
                else if (roll < 26) lamp(level, x, z);
                else if (roll < 30) pit(level, r, x, z);
                else if (roll < 32) fire(level, r, x, z);
            }
            return true;
        }

        /** Trees of this chunk reach into its neighbours, so leaves are cleared a little past the border. */
        private static void strip(WorldGenLevel level, RandomSource r, int x0, int z0, BlockPos.MutableBlockPos p) {
            for (int x = x0 - 6; x < x0 + 22; x++) {
                for (int z = z0 - 6; z < z0 + 22; z++) {
                    if (wave(x, z) <= -1.15) continue;
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1; // counts snow lying on leaves
                    for (int n = 0; n < 36; n++, y--) {
                        p.set(x, y, z);
                        BlockState s = level.getBlockState(p);
                        if (s.getBlock() instanceof LeavesBlock) {
                            if (r.nextInt(16) != 0) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                        } else if (s.is(Blocks.SNOW)) { // snow that lay on a leaf would hang in the air
                            BlockState under = level.getBlockState(p.below());
                            if (under.isAir() || under.getBlock() instanceof LeavesBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                            else break;
                        } else if (!s.isAir() && !s.is(BlockTags.LOGS)) break;
                    }
                }
            }
        }

        private static boolean hasBuilding(WorldGenLevel level, int cx, int cz) {
            ChunkAccess chunk = level.getChunk(cx, cz);
            var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (var e : chunk.getAllReferences().entrySet()) {
                if (e.getValue().isEmpty()) continue;
                ResourceLocation key = reg.getKey((Structure) e.getKey());
                if (key != null && (key.getNamespace().equals(DeadHorizon.ID) || key.getPath().startsWith("village"))) return true;
            }
            return false;
        }

        private static void ground(WorldGenLevel level, RandomSource r, BlockPos p, int x, int z, boolean road, int across, int along, boolean dead) {
            if (road) {
                int k = r.nextInt(100);
                Block b = k < 12 ? null : across == 3 && Math.floorMod(along, 6) < 3 ? Blocks.YELLOW_CONCRETE_POWDER : k < 24 ? Blocks.GRAVEL : k < 34 ? Blocks.COBBLESTONE : k < 60 ? Blocks.GRAY_CONCRETE_POWDER : Blocks.GRAY_CONCRETE;
                if (b != null) level.setBlock(p, support(level, p, b), 2);
            } else if (dead) {
                double n = Math.sin(x / 5.3 + Math.sin(z / 9.0) * 2) + Math.sin(z / 6.1);
                int k = r.nextInt(100);
                if (n > 0.7 && k < 75) level.setBlock(p, (k < 60 ? Blocks.COARSE_DIRT : k < 70 ? Blocks.PODZOL : Blocks.ROOTED_DIRT).defaultBlockState(), 2);
                else if (k < 4) level.setBlock(p, support(level, p, Blocks.GRAVEL), 2);
            }
        }

        /** Falling blocks only where something holds them. */
        private static BlockState support(WorldGenLevel level, BlockPos p, Block b) {
            boolean held = !level.getBlockState(p.below()).isAir();
            return (held ? b : Blocks.COARSE_DIRT).defaultBlockState();
        }

        private static int flat(WorldGenLevel level, int x, int z, int w, int d) {
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            for (int i = 0; i < w; i++)
                for (int k = 0; k < d; k++) {
                    int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, x + i, z + k);
                    BlockState under = level.getBlockState(new BlockPos(x + i, y - 1, z + k));
                    if (Math.abs(h - y) > 1 || !(soil(under) || under.is(Blocks.GRAY_CONCRETE) || under.is(Blocks.ROOTED_DIRT) || under.is(Blocks.COBBLESTONE) || under.is(Blocks.GRAY_CONCRETE_POWDER))) return -999;
                }
            return y;
        }

        private static void car(WorldGenLevel level, RandomSource r, int x, int z) {
            boolean turn = r.nextBoolean();
            int y = flat(level, x, z, turn ? 3 : 6, turn ? 6 : 3);
            if (y == -999) return;
            Block paint = PAINT[r.nextInt(PAINT.length)];
            boolean burnt = r.nextInt(3) == 0;
            for (int i = 0; i < 6; i++) {
                for (int k = 0; k < 3; k++) {
                    boolean wheel = (i == 1 || i == 4) && k != 1;
                    put(level, x, y, z, i, 0, k, turn, wheel ? Blocks.BLACK_CONCRETE : burnt ? Blocks.BLACK_TERRACOTTA : paint);
                    if (i >= 2 && i <= 4 && r.nextInt(4) > 0) put(level, x, y, z, i, 1, k, turn, burnt ? Blocks.AIR : Blocks.GRAY_STAINED_GLASS);
                    else put(level, x, y, z, i, 1, k, turn, Blocks.AIR);
                }
            }
            for (int i = 2; i <= 4; i++) put(level, x, y, z, i, 1, 1, turn, burnt ? Blocks.BLACK_TERRACOTTA : paint);
        }

        private static void put(WorldGenLevel level, int x, int y, int z, int i, int j, int k, boolean turn, Block b) {
            level.setBlock(new BlockPos(x + (turn ? k : i), y + j, z + (turn ? i : k)), b.defaultBlockState(), 2);
        }

        private static void rubble(WorldGenLevel level, RandomSource r, int x, int z) {
            Block[] kinds = {Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.IRON_BARS};
            int y = flat(level, x, z, 4, 4);
            if (y == -999) return;
            for (int i = 0; i < 4; i++)
                for (int k = 0; k < 4; k++) {
                    int h = r.nextInt(3) - (i % 3 == 0 && k % 3 == 0 ? 1 : 0);
                    for (int j = 0; j < h; j++) level.setBlock(new BlockPos(x + i, y + j, z + k), kinds[r.nextInt(j == 0 ? 5 : 6)].defaultBlockState(), 2);
                }
        }

        /** A smouldering heap whose smoke can be seen from far away. */
        private static void fire(WorldGenLevel level, RandomSource r, int x, int z) {
            int y = flat(level, x, z, 3, 3);
            if (y == -999) return;
            for (int i = 0; i < 3; i++)
                for (int k = 0; k < 3; k++)
                    if (r.nextInt(3) > 0) level.setBlock(new BlockPos(x + i, y, z + k), (r.nextBoolean() ? Blocks.BLACK_TERRACOTTA : Blocks.COBBLESTONE).defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + 1, y, z + 1), Blocks.HAY_BLOCK.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + 1, y + 1, z + 1), Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, true), 2);
        }

        private static void lamp(WorldGenLevel level, int x, int z) {
            int y = flat(level, x, z, 1, 1);
            if (y == -999) return;
            for (int j = 0; j < 6; j++) level.setBlock(new BlockPos(x, y + j, z), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, y + 6, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x + 1, y + 6, z), Blocks.REDSTONE_LAMP.defaultBlockState(), 2);
        }

        private static void pit(WorldGenLevel level, RandomSource r, int x, int z) {
            int y = flat(level, x, z, 5, 5);
            if (y == -999) return;
            for (int i = 0; i < 5; i++)
                for (int k = 0; k < 5; k++) {
                    double d = Math.hypot(i - 2, k - 2);
                    int depth = d < 1.2 ? 2 : d < 2.5 ? 1 : 0;
                    for (int j = 1; j <= depth; j++) level.setBlock(new BlockPos(x + i, y - j, z + k), Blocks.AIR.defaultBlockState(), 2);
                    if (d < 2.9) level.setBlock(new BlockPos(x + i, y - depth - 1, z + k), (r.nextInt(6) == 0 ? Blocks.MAGMA_BLOCK : r.nextBoolean() ? Blocks.BLACKSTONE : Blocks.COARSE_DIRT).defaultBlockState(), 2);
                }
        }
    }
}
