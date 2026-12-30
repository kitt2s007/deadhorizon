package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ready drawings. Everything is described once, looking south with the entrance towards the player; the book turns it. */
public final class Blueprints {
    public static final String[] IDS = {"cabin", "wall", "gate", "tower", "store", "house", "farm", "bunker", "nest", "fort"};
    public static final int[] CORE = {1, 1, 1, 1, 1, 1, 1, 2, 2, 3};
    private static final Map<Integer, Map<BlockPos, BlockState>> PLAIN = new HashMap<>();

    private Blueprints() {}

    // ---------------------------------------------------------------- drawing

    private static final class Pen {
        final Map<BlockPos, BlockState> m = new LinkedHashMap<>();

        Pen set(int x, int y, int z, BlockState s) {
            m.put(new BlockPos(x, y, z), s);
            return this;
        }

        Pen set(int x, int y, int z, Block b) {
            return set(x, y, z, b.defaultBlockState());
        }

        Pen fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) set(x, y, z, b);
            return this;
        }

        Pen ring(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (x == x0 || x == x1 || z == z0 || z == z1) set(x, y, z, b);
            return this;
        }

        Pen posts(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
            for (int y = y0; y <= y1; y++) set(x0, y, z0, b).set(x1, y, z0, b).set(x0, y, z1, b).set(x1, y, z1, b);
            return this;
        }

        Pen door(int x, int y, int z, Direction f, Block b) {
            BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, f);
            return set(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)).set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        Pen bed(int x, int y, int z, Direction f) {
            BlockState s = Blocks.RED_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f);
            BlockPos h = new BlockPos(x, y, z).relative(f);
            return set(x, y, z, s.setValue(BlockStateProperties.BED_PART, BedPart.FOOT)).set(h.getX(), h.getY(), h.getZ(), s.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        }

        /** A gabled roof along z. */
        Pen roof(int x0, int x1, int y, int z0, int z1, Block stairs, Block full) {
            for (int i = 0; x0 + i <= x1 - i; i++) for (int z = z0; z <= z1; z++) {
                if (x0 + i == x1 - i) set(x0 + i, y + i, z, full);
                else {
                    set(x0 + i, y + i, z, stairs.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                    set(x1 - i, y + i, z, stairs.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
                }
                if ((z == z0 + 1 || z == z1 - 1) && x1 - i - 1 > x0 + i) for (int x = x0 + i + 1; x < x1 - i; x++) set(x, y + i, z, full);
            }
            return this;
        }
    }

    private static BlockState face(Block b, Direction d) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, d) : s.setValue(BlockStateProperties.FACING, d);
    }

    /** The drawing seen from the north, middle of the front at 0,0,0; y -1 is the floor in the ground. */
    private static Map<BlockPos, BlockState> draw(int n) {
        Pen p = new Pen();
        Block plank = Blocks.OAK_PLANKS, log = Blocks.OAK_LOG, stone = Blocks.COBBLESTONE, brick = Blocks.STONE_BRICKS, air = Blocks.AIR, glass = Blocks.GLASS_PANE;
        switch (n) {
            case 0 -> { // a cabin for two
                p.fill(-3, -1, 0, 3, -1, 6, plank).fill(-2, 0, 1, 2, 3, 5, air).ring(-3, 0, 0, 3, 2, 6, plank).posts(-3, 0, 0, 3, 2, 6, log);
                p.door(0, 0, 0, Direction.SOUTH, Blocks.OAK_DOOR).set(-2, 1, 0, glass).set(2, 1, 0, glass).set(-3, 1, 3, glass).set(3, 1, 3, glass).set(0, 1, 6, glass);
                p.roof(-4, 4, 3, -1, 7, Blocks.OAK_STAIRS, plank);
                p.bed(-2, 0, 4, Direction.SOUTH).bed(2, 0, 4, Direction.SOUTH).set(0, 0, 5, face(Blocks.CHEST, Direction.NORTH)).set(-2, 0, 1, Blocks.CRAFTING_TABLE).set(2, 0, 1, face(Blocks.FURNACE, Direction.WEST)).set(0, 2, 3, Blocks.LANTERN);
            }
            case 1 -> { // eleven blocks of wall with a walk behind the battlements
                p.fill(-5, 0, 0, 5, 3, 0, brick).fill(-5, 2, 1, 5, 2, 1, brick);
                for (int x = -5; x <= 5; x += 2) p.set(x, 4, 0, Blocks.STONE_BRICK_WALL);
                for (int x = -5; x <= 5; x += 5) p.fill(x, 0, 1, x, 1, 1, stone);
                for (int y = 0; y < 3; y++) p.set(3, y, 2, face(Blocks.LADDER, Direction.SOUTH)).set(3, y, 1, brick);
                p.set(-3, 3, 1, Blocks.LANTERN).set(3, 3, 1, air);
            }
            case 2 -> { // two towers and a steel door
                for (int s = -1; s <= 1; s += 2) p.fill(s * 3 - 1, 0, 0, s * 3 + 1, 4, 2, brick).ring(s * 3 - 1, 5, 0, s * 3 + 1, 5, 2, Blocks.STONE_BRICK_WALL).set(s * 3, 5, 1, Blocks.LANTERN);
                p.fill(-1, 2, 1, 1, 4, 1, brick).set(-1, 0, 1, brick).set(-1, 1, 1, brick).set(1, 0, 1, brick).set(1, 1, 1, brick).fill(-1, 5, 1, 1, 5, 1, Blocks.STONE_BRICK_WALL);
                p.door(0, 0, 1, Direction.SOUTH, DeadHorizon.STEEL_DOOR.get());
                for (int s = -1; s <= 1; s += 2) for (int y = 0; y < 5; y++) p.set(s * 3, y, 3, face(Blocks.LADDER, Direction.SOUTH));
            }
            case 3 -> { // a lookout
                p.posts(-2, 0, 0, 2, 7, 4, log).fill(-2, 8, 0, 2, 8, 4, plank).ring(-2, 9, 0, 2, 9, 4, Blocks.OAK_FENCE).posts(-2, 9, 0, 2, 11, 4, Blocks.OAK_FENCE).fill(-3, 12, -1, 3, 12, 5, Blocks.OAK_SLAB);
                for (int y = 3; y <= 6; y += 3) p.fill(-1, y, 0, 1, y, 0, Blocks.OAK_FENCE).fill(-1, y, 4, 1, y, 4, Blocks.OAK_FENCE).fill(-2, y, 1, -2, y, 3, Blocks.OAK_FENCE).fill(2, y, 1, 2, y, 3, Blocks.OAK_FENCE);
                p.fill(0, 0, 3, 0, 8, 3, log);
                for (int y = 0; y <= 8; y++) p.set(0, y, 2, face(Blocks.LADDER, Direction.NORTH));
                p.set(0, 9, 3, face(Blocks.BARREL, Direction.UP)).set(-1, 9, 3, Blocks.LANTERN);
            }
            case 4 -> { // a store room
                p.fill(-4, -1, 0, 4, -1, 6, stone).fill(-3, 0, 1, 3, 3, 5, air).ring(-4, 0, 0, 4, 3, 6, stone).posts(-4, 0, 0, 4, 3, 6, brick).fill(-4, 4, 0, 4, 4, 6, Blocks.STONE_BRICK_SLAB);
                p.door(0, 0, 0, Direction.SOUTH, Blocks.OAK_DOOR);
                for (int x = -3; x <= 3; x += 2) p.set(x, 0, 5, face(Blocks.CHEST, Direction.NORTH)).set(x, 1, 5, face(Blocks.BARREL, Direction.NORTH)).set(x, 2, 5, face(Blocks.BARREL, Direction.NORTH));
                for (int z = 2; z <= 3; z++) p.set(-3, 0, z, face(Blocks.BARREL, Direction.EAST)).set(3, 0, z, face(Blocks.BARREL, Direction.WEST));
                p.set(-2, 3, 3, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true)).set(2, 3, 3, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true)).set(-2, 2, 0, glass).set(2, 2, 0, glass);
            }
            case 5 -> { // a home for four rescued people
                p.fill(-4, -1, 0, 4, -1, 8, plank).fill(-3, 0, 1, 3, 3, 7, air).ring(-4, 0, 0, 4, 0, 8, stone).ring(-4, 1, 0, 4, 2, 8, plank).posts(-4, 0, 0, 4, 2, 8, log).fill(-3, 0, 4, 3, 2, 4, plank).set(0, 0, 4, air).set(0, 1, 4, air);
                p.door(0, 0, 0, Direction.SOUTH, Blocks.OAK_DOOR);
                for (int x : new int[]{-2, 2}) p.set(x, 1, 0, glass).set(x, 1, 8, glass);
                for (int z : new int[]{2, 6}) p.set(-4, 1, z, glass).set(4, 1, z, glass);
                p.roof(-5, 5, 3, -1, 9, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS);
                p.bed(-3, 0, 6, Direction.SOUTH).bed(-1, 0, 6, Direction.SOUTH).bed(1, 0, 6, Direction.SOUTH).bed(3, 0, 6, Direction.SOUTH);
                p.set(-3, 0, 1, face(Blocks.FURNACE, Direction.EAST)).set(-3, 0, 2, Blocks.CRAFTING_TABLE).set(3, 0, 1, face(Blocks.CHEST, Direction.WEST)).set(2, 0, 3, Blocks.OAK_FENCE).set(2, 1, 3, Blocks.OAK_PRESSURE_PLATE).set(0, 2, 2, Blocks.LANTERN).set(0, 2, 6, Blocks.LANTERN);
            }
            case 6 -> { // fields with water and a fence
                p.ring(-5, 0, 0, 5, 0, 10, Blocks.OAK_FENCE).fill(-4, 0, 1, 4, 1, 9, air).fill(-4, -1, 1, 4, -1, 9, Blocks.FARMLAND);
                for (int x = -4; x <= 4; x++) for (int z = 1; z <= 9; z++) {
                    p.set(x, -1, z, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
                    p.set(x, 0, z, x < -1 ? Blocks.WHEAT : x < 2 ? Blocks.CARROTS : Blocks.POTATOES);
                }
                for (int z = 1; z <= 9; z++) p.set(0, -1, z, z % 4 == 1 ? Blocks.WATER : Blocks.OAK_PLANKS).set(0, 0, z, z % 4 == 1 ? Blocks.LILY_PAD : Blocks.AIR);
                p.set(0, 0, 0, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
                p.set(-5, 1, 0, Blocks.LANTERN).set(5, 1, 0, Blocks.LANTERN).set(-5, 1, 10, Blocks.LANTERN).set(5, 1, 10, Blocks.LANTERN).set(4, 0, 1, Blocks.COMPOSTER);
            }
            case 7 -> { // thick walls and slits to shoot through
                p.fill(-4, -1, 0, 4, -1, 8, brick).fill(-3, 0, 1, 3, 2, 7, air).ring(-4, 0, 0, 4, 2, 8, brick).fill(-4, 3, 0, 4, 3, 8, brick).ring(-4, 4, 0, 4, 4, 8, Blocks.STONE_BRICK_WALL);
                for (int i = -2; i <= 2; i += 2) p.set(i, 1, 8, Blocks.IRON_BARS).set(-4, 1, 4 + i, Blocks.IRON_BARS).set(4, 1, 4 + i, Blocks.IRON_BARS);
                p.set(-2, 1, 0, Blocks.IRON_BARS).set(2, 1, 0, Blocks.IRON_BARS).door(0, 0, 0, Direction.SOUTH, DeadHorizon.STEEL_DOOR.get());
                for (int y = 0; y <= 3; y++) p.set(3, y, 6, face(Blocks.LADDER, Direction.NORTH));
                p.fill(3, 0, 7, 3, 3, 7, brick).set(-3, 0, 7, face(Blocks.CHEST, Direction.EAST)).set(-3, 0, 6, face(Blocks.BARREL, Direction.UP)).set(0, 2, 4, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true)).set(-3, 0, 1, DeadHorizon.SANDBAGS.get()).set(3, 0, 1, DeadHorizon.SANDBAGS.get());
            }
            case 8 -> { // a raised place for two sentries
                p.fill(-3, 0, 0, 3, 1, 4, stone).ring(-3, 2, 0, 3, 2, 4, brick).set(0, 2, 4, air).set(-2, 2, 1, DeadHorizon.SENTRY.get()).set(2, 2, 1, DeadHorizon.SENTRY.get());
                for (int y = 0; y <= 1; y++) p.set(0, y, 5, face(Blocks.LADDER, Direction.SOUTH));
                for (int x = -4; x <= 4; x += 2) p.set(x, 0, -1, DeadHorizon.SPIKES.get());
                p.set(-3, 3, 4, Blocks.LANTERN).set(3, 3, 4, Blocks.LANTERN);
            }
            default -> { // walls, four towers and a gate around a yard of 19
                p.ring(-10, 0, 0, 10, 4, 20, brick).ring(-9, 3, 1, 9, 3, 19, plank);
                for (int i = -9; i <= 9; i += 2) p.set(i, 5, 0, Blocks.STONE_BRICK_WALL).set(i, 5, 20, Blocks.STONE_BRICK_WALL).set(-10, 5, 10 + i, Blocks.STONE_BRICK_WALL).set(10, 5, 10 + i, Blocks.STONE_BRICK_WALL);
                for (int[] c : new int[][]{{-10, 0}, {10, 0}, {-10, 20}, {10, 20}}) {
                    int x = c[0], z = c[1];
                    p.ring(x - 1, 0, z - 1, x + 1, 6, z + 1, brick).fill(x - 1, 7, z - 1, x + 1, 7, z + 1, plank).ring(x - 1, 8, z - 1, x + 1, 8, z + 1, Blocks.STONE_BRICK_WALL).set(x, 8, z, Blocks.LANTERN);
                }
                p.fill(-1, 0, 0, 1, 2, 0, air).fill(-1, 3, 0, 1, 4, 0, brick).set(-1, 0, 0, brick).set(-1, 1, 0, brick).set(-1, 2, 0, brick).set(1, 0, 0, brick).set(1, 1, 0, brick).set(1, 2, 0, brick).set(0, 2, 0, brick);
                p.door(0, 0, 0, Direction.SOUTH, DeadHorizon.STEEL_DOOR.get());
                for (int x : new int[]{-6, 6}) for (int y = 0; y <= 3; y++) p.set(x, y, 1, y == 3 ? face(Blocks.LADDER, Direction.SOUTH) : face(Blocks.LADDER, Direction.SOUTH));
                for (int z = 4; z <= 16; z += 6) p.set(-9, 4, z, Blocks.LANTERN).set(9, 4, z, Blocks.LANTERN);
            }
        }
        return p.m;
    }

    private static Map<BlockPos, BlockState> plain(int n) {
        return PLAIN.computeIfAbsent(n, Blueprints::draw);
    }

    public static Rotation turn(Direction look) {
        return switch (look) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Blocks relative to the clicked spot for a player who looks this way. */
    public static Map<BlockPos, BlockState> of(int n, Direction look) {
        Rotation r = turn(look);
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        plain(n).forEach((k, v) -> out.put(k.rotate(r), v.rotate(r)));
        return out;
    }

    // ---------------------------------------------------------------- materials

    private static void need(Map<Item, Float> m, BlockState s) {
        Block b = s.getBlock();
        if (s.isAir() || b == Blocks.WATER || b == Blocks.FARMLAND || b == Blocks.LILY_PAD) return;
        if (s.hasProperty(DoorBlock.HALF) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER || s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return;
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath();
        Item wood = Items.OAK_PLANKS, rock = Items.COBBLESTONE;
        if (b == Blocks.OAK_LOG) add(m, wood, 2);
        else if (id.equals("oak_door") || id.equals("oak_fence_gate") || id.equals("crafting_table")) add(m, wood, 3);
        else if (id.contains("red_bed")) {
            add(m, wood, 3);
            add(m, Items.WHITE_WOOL, 3);
        } else if (id.equals("chest") || id.equals("barrel")) add(m, wood, 6);
        else if (id.equals("composter")) add(m, wood, 4);
        else if (id.contains("ladder")) add(m, wood, 0.5F);
        else if (id.startsWith("oak_slab")) add(m, wood, 0.5F);
        else if (id.startsWith("oak_") || id.startsWith("spruce_")) add(m, wood, 1);
        else if (id.equals("glass_pane")) add(m, Items.GLASS, 0.5F);
        else if (id.equals("lantern")) add(m, Items.IRON_INGOT, 1);
        else if (id.equals("iron_bars")) add(m, Items.IRON_INGOT, 0.5F);
        else if (id.equals("iron_door")) add(m, Items.IRON_INGOT, 4);
        else if (id.equals("furnace")) add(m, rock, 8);
        else if (id.equals("stone_brick_slab")) add(m, rock, 0.5F);
        else if (id.equals("wheat")) add(m, Items.WHEAT_SEEDS, 1);
        else if (id.equals("carrots")) add(m, Items.WHEAT_SEEDS, 1);
        else if (id.equals("potatoes")) add(m, Items.WHEAT_SEEDS, 1);
        else if (id.contains("stone")) add(m, rock, 1);
        else if (b.asItem() != Items.AIR) add(m, b.asItem(), 1);
    }

    private static void add(Map<Item, Float> m, Item i, float n) {
        m.merge(i, n, Float::sum);
    }

    /** With a builder living in the base a third of the material is saved. */
    public static List<Cost> cost(int n, boolean builder) {
        Map<Item, Float> m = new LinkedHashMap<>();
        plain(n).values().forEach(s -> need(m, s));
        List<Cost> out = new ArrayList<>();
        m.forEach((i, f) -> out.add(new Cost(i, Math.max(1, (int) Math.ceil(f * (builder ? 0.67F : 1F))))));
        out.sort(Comparator.comparingInt(c -> -c.count()));
        return out;
    }

    // ---------------------------------------------------------------- building

    /** Only air, plants and plain ground give way; nothing a player built is ever replaced. */
    public static boolean free(Level level, BlockPos q, boolean ground) {
        BlockState s = level.getBlockState(q);
        if (s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.LOGS) && !ground) return true;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(Blocks.END_STONE) || s.is(BlockTags.TERRACOTTA) && ground;
    }

    private static final class Site {
        final ServerLevel level;
        final BlockPos origin;
        final List<Map.Entry<BlockPos, BlockState>> todo;
        final UUID owner;
        final boolean helped;
        int at;

        Site(ServerLevel level, BlockPos origin, Map<BlockPos, BlockState> m, UUID owner, boolean helped) {
            this.level = level;
            this.origin = origin;
            this.owner = owner;
            this.helped = helped;
            this.todo = new ArrayList<>(m.entrySet());
            // clear first, then from the ground up; things that hang or stand on others last
            this.todo.sort(Comparator.comparingInt(e -> (e.getValue().isAir() ? -1000 : e.getValue().isSolid() ? 0 : 500) + e.getKey().getY()));
        }

        boolean step() {
            if (at >= todo.size()) return false;
            var e = todo.get(at++);
            BlockPos q = origin.offset(e.getKey());
            BlockState s = e.getValue();
            if (!free(level, q, e.getKey().getY() < 0) || s.isAir() && level.getBlockState(q).isAir()) return true;
            level.setBlock(q, s, 18);
            return true;
        }

        void end() {
            for (var e : todo) {
                BlockPos q = origin.offset(e.getKey());
                BlockState s = level.getBlockState(q);
                if (s.isAir() || s.getBlock() != e.getValue().getBlock()) continue;
                BlockState n = Block.updateFromNeighbourShapes(s, level, q);
                if (n != s && !n.isAir()) level.setBlock(q, n, 18);
                level.getChunkSource().blockChanged(q);
            }
        }
    }

    private static final List<Site> SITES = new ArrayList<>();

    static BlockPos site(ServerLevel level, BlockPos near) {
        for (Site s : SITES) if (s.level == level && s.origin.distSqr(near) < 70 * 70) return s.origin;
        return null;
    }

    static void tick(ServerLevel level) {
        for (int i = SITES.size() - 1; i >= 0; i--) {
            Site s = SITES.get(i);
            if (s.level != level) continue;
            int n = Math.max(s.helped ? 3 : 2, s.todo.size() / 240);
            boolean more = true;
            for (int k = 0; k < n && more; k++) more = s.step();
            if (more && level.getGameTime() % 4 == 0) {
                var e = s.todo.get(Math.min(s.at, s.todo.size() - 1));
                BlockPos q = s.origin.offset(e.getKey());
                if (!e.getValue().isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, e.getValue()), q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
                level.playSound(null, q, ModSounds.get("build.place"), SoundSource.BLOCKS, 0.7F, 0.8F + level.random.nextFloat() * 0.4F);
            }
            if (more) continue;
            s.end();
            SITES.remove(i);
            Net.burst(level, net.minecraft.world.phys.Vec3.atCenterOf(s.origin).add(0, 2, 0), 5, 0x7FC8FF, 2.5F);
            level.playSound(null, s.origin, ModSounds.get("core.level"), SoundSource.BLOCKS, 1.5F, 1.2F);
        }
    }

    static void finish(MinecraftServer server) {
        for (Site s : SITES) {
            while (s.step()) ;
            s.end();
        }
        SITES.clear();
    }

    public static int design(ItemStack s) {
        return s.hasTag() ? Math.max(0, Math.min(IDS.length - 1, s.getTag().getInt("Design"))) : 0;
    }

    /** Sent by the book screen. */
    static void choose(ServerPlayer p, int n) {
        ItemStack s = p.getMainHandItem();
        if (n >= 0 && n < IDS.length && s.getItem() instanceof Book) {
            s.getOrCreateTag().putInt("Design", n);
            p.inventoryMenu.broadcastChanges();
        }
    }

    public static class Book extends Item {
        public Book() {
            super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
        }

        @Override
        public Component getName(ItemStack s) {
            return Component.empty().append(super.getName(s)).append(": ").append(Component.translatable("plan.deadhorizon." + IDS[design(s)]));
        }

        @Override
        public void appendHoverText(ItemStack s, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tip.deadhorizon.plan").withStyle(net.minecraft.ChatFormatting.AQUA));
        }

        /** Into the air, or sneaking: open the list of drawings. */
        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
            if (level.isClientSide) net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.deadhorizon.client.BookScreen.open());
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            if (c.getPlayer() == null || c.getHand() != InteractionHand.MAIN_HAND || c.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;
            if (c.getPlayer() instanceof ServerPlayer p) build(p, c.getItemInHand(), origin(c.getLevel(), c.getClickedPos(), c.getClickedFace()));
            return InteractionResult.sidedSuccess(c.getLevel().isClientSide);
        }
    }

    public static BlockPos origin(Level level, BlockPos clicked, Direction face) {
        return level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(face);
    }

    private static void build(ServerPlayer p, ItemStack book, BlockPos at) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        int n = design(book);
        if (SITES.stream().anyMatch(s -> s.owner.equals(p.getUUID()))) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.plan_busy"), true);
            return;
        }
        if (!p.getAbilities().instabuild && CORE[n] > 1 && (d.core == null || d.coreLevel < CORE[n])) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need_core", CORE[n]), true);
            return;
        }
        Map<BlockPos, BlockState> m = of(n, p.getDirection());
        int blocked = 0, solid = 0;
        for (var e : m.entrySet()) {
            if (e.getValue().isAir()) continue;
            solid++;
            if (!free(level, at.offset(e.getKey()), e.getKey().getY() < 0)) blocked++;
        }
        if (blocked > solid / 12 || at.getY() + 14 > level.getMaxBuildHeight()) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.plan_blocked"), true);
            return;
        }
        boolean helper = Survivor.atHome(level, d, Survivor.Job.MECHANIC);
        List<Cost> cost = cost(n, helper);
        if (!Cost.pay(p, cost)) {
            List<Cost> miss = new ArrayList<>();
            for (Cost c : cost) if (Cost.have(p, c.item()) < c.count()) miss.add(new Cost(c.item(), c.count() - Cost.have(p, c.item())));
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(miss)), true);
            return;
        }
        SITES.add(new Site(level, at.immutable(), m, p.getUUID(), helper));
        d.stat(p, "built", 1);
        level.playSound(null, at, ModSounds.get("ui.craft"), SoundSource.BLOCKS, 1F, 0.8F);
        p.displayClientMessage(Component.translatable(helper ? "msg.deadhorizon.plan_help" : "msg.deadhorizon.plan_start", Component.translatable("plan.deadhorizon." + IDS[n])), true);
        p.inventoryMenu.broadcastChanges();
    }
}
