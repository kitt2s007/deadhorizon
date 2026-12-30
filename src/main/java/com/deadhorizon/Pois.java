package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Map;

/** Notices loot places as players come near and shares them with both maps. */
public final class Pois {
    public static final class Poi {
        public final String id;
        public final int x, z;
        public boolean found;
        /** overworld, the_nether or the_end */
        public final String dim;

        public Poi(String id, int x, int z, boolean found, String dim) {
            this.dim = dim;
            this.id = id;
            this.x = x;
            this.z = z;
            this.found = found;
        }
    }

    private Pois() {}

    public static void scan(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        String dim = level.dimension().location().getPath();
        WorldData d = WorldData.get(level);
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        int cx = p.chunkPosition().x, cz = p.chunkPosition().z;
        boolean changed = false;
        String news = "";
        for (int x = cx - 10; x <= cx + 10; x++) {
            for (int z = cz - 10; z <= cz + 10; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                    if (!e.getValue().isValid()) continue;
                    ResourceLocation key = registry.getKey(e.getKey());
                    if (key == null || !key.getNamespace().equals(DeadHorizon.ID)) continue;
                    String name = key.getPath().endsWith("_big") ? key.getPath().substring(0, key.getPath().length() - 4) : key.getPath();
                    BlockPos c = e.getValue().getBoundingBox().getCenter();
                    if (name.equals("undercity") && e.getValue().getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece) { // the stairs, not the middle
                        BlockPos way = piece.getPosition().offset(new BlockPos(9, 0, 9).rotate(piece.getRotation()));
                        c = way;
                        if (d.pois.removeIf(q -> q.id.equals("undercity") && (q.x != way.getX() || q.z != way.getZ()) && Math.hypot(q.x - way.getX(), q.z - way.getZ()) < 130)) Net.to(p, new Net.Way(way.getX(), way.getZ(), "undercity"));
                    }
                    Poi poi = null;
                    for (Poi q : d.pois) if (q.dim.equals(dim) && (q.x == c.getX() && q.z == c.getZ() || q.id.equals(name) && Math.abs(q.x - c.getX()) < 56 && Math.abs(q.z - c.getZ()) < 56)) poi = q;
                    if (poi == null) {
                        d.pois.add(poi = new Poi(name, c.getX(), c.getZ(), false, dim));
                        changed = true;
                    }
                    double dx = c.getX() - p.getX(), dz = c.getZ() - p.getZ();
                    if (!poi.found && dx * dx + dz * dz < 40 * 40) {
                        poi.found = true;
                        changed = true;
                        news = poi.id;
                    }
                }
            }
        }
        if (changed) {
            d.setDirty();
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) Net.sendPois(o, d, news);
        }
    }
}
