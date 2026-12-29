package com.deadhorizon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** Remembers the colours of every chunk seen this session. */
public final class MapCache {
    private static final Map<Long, int[]> CHUNKS = new HashMap<>();
    private static int cursor;

    private MapCache() {}

    public static void clear() {
        CHUNKS.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || level.dimension() != Level.OVERWORLD) return;
        ChunkPos at = mc.player.chunkPosition();
        for (int n = 0; n < 2; n++) {
            int side = 21;
            cursor = (cursor + 1) % (side * side);
            int x = at.x + cursor % side - side / 2, z = at.z + cursor / side - side / 2;
            LevelChunk c = level.getChunkSource().getChunkNow(x, z);
            if (c != null && !c.isEmpty()) CHUNKS.put(ChunkPos.asLong(x, z), read(level, c));
        }
    }

    private static int[] read(ClientLevel level, LevelChunk c) {
        int[] out = new int[256];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int last = c.getHeight(Heightmap.Types.WORLD_SURFACE, x, 0);
            for (int z = 0; z < 16; z++) {
                int y = c.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                MapColor color = MapColor.NONE;
                for (int k = 0; k < 6 && color == MapColor.NONE; k++) {
                    p.set(c.getPos().getMinBlockX() + x, y - k, c.getPos().getMinBlockZ() + z);
                    BlockState s = c.getBlockState(p);
                    color = s.getMapColor(level, p);
                }
                MapColor.Brightness b = y > last ? MapColor.Brightness.HIGH : y < last ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                last = y;
                out[z * 16 + x] = color == MapColor.NONE ? 0xFF101010 : color.calculateRGBColor(b);
            }
        }
        return out;
    }

    /** Colour in the ABGR order textures use, 0 when unknown. */
    public static int color(int x, int z) {
        int[] c = CHUNKS.get(ChunkPos.asLong(x >> 4, z >> 4));
        return c == null ? 0 : c[(z & 15) * 16 + (x & 15)];
    }
}
