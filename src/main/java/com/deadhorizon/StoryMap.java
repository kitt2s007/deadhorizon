package com.deadhorizon;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Finds and builds the places of the story, and spots in them that can really be walked to. */
final class StoryMap {
    private StoryMap() {}

    // ---------------------------------------------------------------- places

    /** Builds the place on dry, level land a short trip away from "from". */
    @Nullable
    static BoundingBox build(ServerLevel level, String name, BlockPos from, int near, int far) {
        Structure s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, DeadHorizon.rl(name)));
        if (s == null) return null;
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        var state = level.getChunkSource().randomState();
        RandomSource r = level.random;
        long begun = System.currentTimeMillis();
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        int span = "town airport station7 mall base3 campus red_tower".contains(name) ? 90 : 40;
        double turn = r.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 60; i++) {
            double a = turn + i * 2.399963, d = near + (far - near) * (i % 12) / 12.0 + (i / 12) * (far - near) * 0.8;
            int x = from.getX() + (int) (Math.cos(a) * d) & ~15, z = from.getZ() + (int) (Math.sin(a) * d) & ~15;
            int low = 999, high = -999;
            for (int dx = -span; dx <= span; dx += span)
                for (int dz = -span; dz <= span; dz += span) {
                    int h = gen.getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG, level, state);
                    low = Math.min(low, h);
                    high = Math.max(high, h);
                }
            double v = (high - low) * 3 + (low <= level.getSeaLevel() ? 400 : 0) + d * 0.06;
            for (Pois.Poi p : WorldData.get(level).pois) if (Math.abs(p.x - x) < 46 + span && Math.abs(p.z - z) < 46 + span) v += 90; // not on top of another building
            if (v < score) {
                score = v;
                best = new BlockPos(x, 0, z);
            }
            if (score < 24 + d * 0.06) break; // good enough
        }
        long found = System.currentTimeMillis();
        ChunkPos at = new ChunkPos(best);
        StructureStart start = s.generate(level.registryAccess(), gen, gen.getBiomeSource(), state, level.getStructureManager(), r.nextLong(), at, 0, level, b -> true);
        if (!start.isValid()) return null;
        BoundingBox box = real(start);
        load(level, box);
        long loaded = System.currentTimeMillis();
        com.mojang.logging.LogUtils.getLogger().info("Story: {} searched {} ms, loaded {} ms", name, found - begun, loaded - found);
        level(level, box, box.minY() + DEPTH.getOrDefault(name, 0));
        ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).forEach(c ->
                start.placeInChunk(level, level.structureManager(), gen, r, new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c));
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++) { // no floating edges on a slope
                BlockPos p = new BlockPos(x, box.minY() - 1, z);
                if (level.getBlockState(p.above()).isAir()) continue;
                for (int n = 0; n < 14 && !level.getBlockState(p).isSolidRender(level, p); n++, p = p.below()) level.setBlock(p, (n == 0 ? Blocks.COARSE_DIRT : Blocks.STONE).defaultBlockState(), 2);
            }
        return box;
    }

    /** The blocks themselves; the box of a start is wider by the reach of its terrain. */
    private static BoundingBox real(StructureStart s) {
        return BoundingBox.encapsulatingBoxes(s.getPieces().stream().map(net.minecraft.world.level.levelgen.structure.StructurePiece::getBoundingBox)::iterator).orElse(s.getBoundingBox());
    }

    /** Levels of ground above the lowest block of places that reach below the surface. */
    private static final java.util.Map<String, Integer> DEPTH = java.util.Map.of("lab", 14, "subway", 11, "crater", 8, "bunker", 9, "base3", 12, "black_lab", 40);

    /** Cuts away hill and trees where the building goes, with a slope around it. */
    private static void level(ServerLevel level, BoundingBox b, int ground) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = b.minX() - 8; x <= b.maxX() + 8; x++)
            for (int z = b.minZ() - 8; z <= b.maxZ() + 8; z++) {
                int out = Math.max(Math.max(b.minX() - x, x - b.maxX()), Math.max(b.minZ() - z, z - b.maxZ()));
                int floor = ground + (out <= 0 ? 0 : out);
                boolean cut = false;
                for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > floor; y--) {
                    p.set(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                        cut = true;
                    }
                }
                p.set(x, floor, z);
                if (cut && out > 0 && level.getBlockState(p).isSolidRender(level, p)) level.setBlock(p, ((x * 7 + z * 3) % 5 == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState(), 2 | 16);
            }
    }

    /** How much of a straight way lies under water. */
    static int wet(ServerLevel level, BlockPos[] at) {
        int n = 0;
        var state = level.getChunkSource().randomState();
        for (BlockPos p : at) if (level.getChunkSource().getGenerator().getBaseHeight(p.getX(), p.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, state) <= level.getSeaLevel()) n++;
        return n;
    }

    /** The nearest natural one, for the other two worlds. */
    @Nullable
    static BoundingBox locate(ServerLevel level, String name, BlockPos from) {
        var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var holder = reg.getHolder(ResourceKey.create(Registries.STRUCTURE, DeadHorizon.rl(name)));
        if (holder.isEmpty()) return null;
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder.get()), from, 24, false);
        if (found == null) return null;
        ChunkPos c = new ChunkPos(found.getFirst());
        StructureStart start = level.getChunk(c.x, c.z, net.minecraft.world.level.chunk.ChunkStatus.STRUCTURE_STARTS).getStartForStructure(holder.get().value());
        if (start == null || !start.isValid()) return null;
        load(level, real(start));
        return real(start);
    }

    static void load(ServerLevel level, BoundingBox b) {
        for (int x = b.minX() - 8 >> 4; x <= b.maxX() + 8 >> 4; x++) for (int z = b.minZ() - 8 >> 4; z <= b.maxZ() + 8 >> 4; z++) level.getChunk(x, z);
    }

    // ---------------------------------------------------------------- walking

    static boolean open(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (s.isAir()) return true;
        if (s.is(Blocks.LAVA) || s.is(BlockTags.FIRE) || s.is(Blocks.COBWEB) || s.is(Blocks.POWDER_SNOW)) return false;
        if (s.getBlock() instanceof DoorBlock && !s.is(Blocks.IRON_DOOR)) return true;
        var shape = s.getCollisionShape(l, p);
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.5;
    }

    static boolean floor(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (s.is(BlockTags.CLIMBABLE)) return true;
        if (s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS) || s.is(BlockTags.LEAVES) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.CAMPFIRE)) return false;
        var shape = s.getCollisionShape(l, p);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.4;
    }

    static boolean stand(ServerLevel l, BlockPos p) {
        return open(l, p) && open(l, p.above()) && (floor(l, p.below()) || l.getBlockState(p).is(BlockTags.CLIMBABLE)) && l.getFluidState(p).isEmpty();
    }

    /** Everything reachable on foot, nearest first. */
    static List<BlockPos> flood(ServerLevel l, BlockPos from, int radius, int max) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos start = null;
        for (int r = 0; r < 4 && start == null; r++)
            for (BlockPos q : BlockPos.betweenClosed(from.offset(-r, -Math.min(r + 1, 3), -r), from.offset(r, Math.min(r, 2), r)))
                if (stand(l, q)) {
                    start = q.immutable();
                    break;
                }
        if (start == null) return out;
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        open.add(start);
        seen.add(start.asLong());
        while (!open.isEmpty() && out.size() < max) {
            BlockPos p = open.poll();
            out.add(p);
            if (l.getBlockState(p).is(BlockTags.CLIMBABLE)) step(l, p.above(), seen, open);
            if (l.getBlockState(p.below()).is(BlockTags.CLIMBABLE)) step(l, p.below(), seen, open);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (Math.abs(q.getX() - start.getX()) > radius || Math.abs(q.getZ() - start.getZ()) > radius) continue;
                if (!l.isLoaded(q)) continue;
                if (stand(l, q)) step(l, q, seen, open);
                else if (open(l, p.above(2)) && stand(l, q.above())) step(l, q.above(), seen, open);
                else if (open(l, q) && open(l, q.above())) for (int n = 1; n <= 3; n++) {
                    if (!open(l, q.below(n))) break;
                    if (stand(l, q.below(n))) {
                        step(l, q.below(n), seen, open);
                        break;
                    }
                }
            }
        }
        return out;
    }

    private static void step(ServerLevel l, BlockPos q, LongOpenHashSet seen, ArrayDeque<BlockPos> open) {
        if (seen.add(q.asLong()) && stand(l, q)) open.add(q.immutable());
    }

    /** A place to arrive: outside next to the building, or inside it. */
    static BlockPos arrive(ServerLevel level, BoundingBox b, boolean inside) {
        if (b.getYSpan() > 70 && inside) { // the roof of the tower
            load(level, b);
            return new BlockPos((b.minX() + b.maxX()) / 2, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2), (b.minZ() + b.maxZ()) / 2 + 12);
        }
        load(level, b);
        int cx = (b.minX() + b.maxX()) / 2, cz = (b.minZ() + b.maxZ()) / 2;
        if (!inside) {
            BlockPos best = null;
            int low = 9999;
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                double k = Math.min((b.getXSpan() / 2.0 + 4) / Math.max(0.01, Math.abs(Math.cos(a))), (b.getZSpan() / 2.0 + 4) / Math.max(0.01, Math.abs(Math.sin(a))));
                BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(cx + Math.cos(a) * k, 0, cz + Math.sin(a) * k));
                if (!level.getFluidState(p.below()).isEmpty() || !stand(level, p)) continue;
                if (flood(level, p, 12, 120).size() < 120) continue;
                int off = Math.abs(p.getY() - b.minY() - 1);
                if (off < low) {
                    low = off;
                    best = p;
                }
            }
            if (best != null) return best;
        }
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        for (int pass = inside ? 0 : 1; pass < 2 && best == null; pass++) for (int y = b.minY(); y <= b.maxY(); y++)
            for (int x = b.minX(); x <= b.maxX(); x += 2)
                for (int z = b.minZ(); z <= b.maxZ(); z += 2) {
                    BlockPos p = new BlockPos(x, y, z);
                    double d = Math.hypot(x - cx, z - cz), v = (inside ? d : Math.abs(d - Math.min(b.getXSpan(), b.getZSpan()) * 0.42) * 1.5) + (y - b.minY()) * 2.2;
                    if (v >= score || !stand(level, p) || level.getBlockState(p).is(BlockTags.CLIMBABLE) || pass == 0 && !roofed(level, p) || flood(level, p, 16, 70).size() < 70) continue;
                    score = v;
                    best = p;
                }
        return best != null ? best : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(cx, 0, cz));
    }

    static boolean roofed(ServerLevel l, BlockPos p) {
        for (int y = 2; y < 9; y++) if (l.getBlockState(p.above(y)).isSolidRender(l, p.above(y))) return true;
        return false;
    }

    /** Several spots far away from each other. */
    static List<BlockPos> spread(List<BlockPos> from, int n, int gap, RandomSource r, Predicate<BlockPos> ok) {
        List<BlockPos> pool = new ArrayList<>(from), out = new ArrayList<>();
        pool.removeIf(ok.negate());
        for (; gap >= 0 && out.size() < n; gap -= 2) {
            for (int tries = 0; tries < 120 && out.size() < n && !pool.isEmpty(); tries++) {
                BlockPos p = pool.get(r.nextInt(pool.size()));
                boolean free = true;
                for (BlockPos q : out) if (q.distSqr(p) < (double) gap * gap || q.equals(p)) free = false;
                if (free) out.add(p);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- the square with the statues

    static BlockPos square(ServerLevel level, BoundingBox camp) {
        int cx = (camp.minX() + camp.maxX()) / 2, cz = (camp.minZ() + camp.maxZ()) / 2;
        BlockPos best = new BlockPos(cx + camp.getXSpan(), 0, cz);
        double score = Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) {
            double a = i * 0.785 + i / 8 * 0.3, d = Math.max(camp.getXSpan(), camp.getZSpan()) / 2.0 + 14 + i / 8 * 7;
            int x = cx + (int) (Math.cos(a) * d), z = cz + (int) (Math.sin(a) * d), low = 999, high = -999, wet = 0;
            for (int dx = -8; dx <= 8; dx += 4)
                for (int dz = -8; dz <= 12; dz += 4) {
                    BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x + dx, 0, z + dz));
                    low = Math.min(low, p.getY());
                    high = Math.max(high, p.getY());
                    if (!level.getFluidState(p.below()).isEmpty()) wet++;
                }
            double v = (high - low) * 3 + wet * 6 + d * 0.1;
            if (v < score) {
                score = v;
                best = new BlockPos(x, (low + high) / 2, z);
            }
        }
        BlockPos c = best;
        for (int x = -9; x <= 9; x++)
            for (int z = -9; z <= 11; z++) {
                double r = Math.hypot(x, z > 0 ? z * 0.82 : z);
                if (r > 9.3) continue;
                for (int y = 0; y < 16; y++) level.setBlock(c.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                for (int y = -2; y > -9 && !level.getBlockState(c.offset(x, y, z)).isSolidRender(level, c.offset(x, y, z)); y--) level.setBlock(c.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
                Block b = r > 8.2 ? Blocks.GRASS_BLOCK : r > 7.2 ? Blocks.POLISHED_DEEPSLATE : x == 0 || (x + z) % 4 == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_ANDESITE;
                level.setBlock(c.offset(x, -1, z), b.defaultBlockState(), 2);
                if (r > 8.2 && (x * 7 + z * 13) % 3 == 0) level.setBlock(c.offset(x, 0, z), (new Block[]{Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ORANGE_TULIP})[Math.floorMod(x + z, 4)].defaultBlockState(), 2);
            }
        for (int x = -3; x <= 3; x++) for (int z = -1; z <= 1; z++) {
            level.setBlock(c.offset(x, 0, z), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 2);
            level.setBlock(c.offset(x, 1, z), (Math.abs(x) == 3 ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ).defaultBlockState(), 2);
        }
        for (int[] q : new int[][]{{-6, -4}, {6, -4}, {-6, 4}, {6, 4}}) {
            for (int y = 0; y < 3; y++) level.setBlock(c.offset(q[0], y, q[1]), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), 3);
            level.setBlock(c.offset(q[0], 3, q[1]), Blocks.LANTERN.defaultBlockState(), 3);
        }
        veil(level, c, 0, 6, true);
        return c;
    }

    /** The cloth over the statues, layer by layer. */
    static void veil(ServerLevel level, BlockPos c, int from, int to, boolean on) {
        for (int y = from; y <= to; y++)
            for (int x = -3; x <= 3; x++)
                for (int z = -1; z <= 1; z++) {
                    boolean shell = Math.abs(x) == 3 || z != 0 || y == 6;
                    if (shell) level.setBlock(c.offset(x, y + 2, z), (on ? Blocks.WHITE_WOOL : Blocks.AIR).defaultBlockState(), 3);
                }
    }

    static void plaque(ServerLevel level, BlockPos p, String... lines) {
        level.setBlock(p, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, Direction.SOUTH), 3);
        if (!(level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity s)) return;
        var t = new net.minecraft.world.level.block.entity.SignText().setColor(net.minecraft.world.item.DyeColor.YELLOW).setHasGlowingText(true);
        for (int i = 0; i < Math.min(4, lines.length); i++) t = t.setMessage(i, net.minecraft.network.chat.Component.literal(lines[i]));
        s.setText(t, true);
        s.setWaxed(true);
    }
}
