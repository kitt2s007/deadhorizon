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

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Remembers the colours of every chunk seen, one sheet for each world, and keeps them between two evenings. */
public final class MapCache {
    /** World name (overworld, the_nether, the_end) to chunk to 256 packed colours. */
    private static final Map<String, Map<Long, byte[]>> SHEETS = new HashMap<>();
    private static final java.util.Set<String> CHANGED = new java.util.HashSet<>();
    private static int cursor, clock;
    private static String place = "";

    private MapCache() {}

    public static String here() {
        ClientLevel l = Minecraft.getInstance().level;
        return l == null ? "overworld" : l.dimension().location().getPath();
    }

    /** A folder name for the world or server that is open. */
    private static String key() {
        Minecraft mc = Minecraft.getInstance();
        String s = mc.getSingleplayerServer() != null ? "local_" + mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName()
                : mc.getCurrentServer() != null ? "server_" + mc.getCurrentServer().ip : "";
        return s.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private static Path file(String world, String dim) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("deadhorizon_maps").resolve(world).resolve(dim.replaceAll("[^a-z0-9_]", "_") + ".map");
    }

    public static void clear() {
        save(true);
        SHEETS.clear();
        CHANGED.clear();
        place = "";
    }

    private static Map<Long, byte[]> sheet(String dim) {
        return SHEETS.computeIfAbsent(dim, d -> {
            Map<Long, byte[]> m = new HashMap<>();
            Path f = place.isEmpty() ? null : file(place, d);
            if (f == null || !Files.exists(f)) return m;
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(f)))) {
                for (int n = in.readInt(); n > 0; n--) {
                    long k = in.readLong();
                    byte[] b = new byte[256];
                    in.readFully(b);
                    m.put(k, b);
                }
            } catch (IOException e) {
                m.clear(); // a damaged sheet is drawn again
            }
            return m;
        });
    }

    private static void save(boolean now) {
        if (place.isEmpty()) return;
        for (String dim : CHANGED) {
            Map<Long, byte[]> copy = new HashMap<>(SHEETS.getOrDefault(dim, Map.of()));
            Path f = file(place, dim);
            Runnable write = () -> {
                try {
                    Files.createDirectories(f.getParent());
                    Path tmp = f.resolveSibling(f.getFileName() + ".new");
                    try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))) {
                        out.writeInt(copy.size());
                        for (Map.Entry<Long, byte[]> e : copy.entrySet()) {
                            out.writeLong(e.getKey());
                            out.write(e.getValue());
                        }
                    }
                    Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                    // the map is a convenience, never a reason to stop the game
                }
            };
            if (now) write.run();
            else net.minecraft.Util.ioPool().execute(write);
        }
        CHANGED.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        if (place.isEmpty()) place = key();
        if (++clock % 2400 == 0) save(false);
        String dim = here();
        Map<Long, byte[]> sheet = sheet(dim);
        ChunkPos at = mc.player.chunkPosition();
        for (int n = 0; n < 2; n++) {
            int side = 21;
            cursor = (cursor + 1) % (side * side);
            int x = at.x + cursor % side - side / 2, z = at.z + cursor / side - side / 2;
            LevelChunk c = level.getChunkSource().getChunkNow(x, z);
            if (c == null || c.isEmpty()) continue;
            byte[] b = read(level, c, mc.player.getBlockY());
            byte[] old = sheet.put(ChunkPos.asLong(x, z), b);
            if (!java.util.Arrays.equals(old, b)) CHANGED.add(dim);
        }
    }

    /** Under a roof the map shows the floor of the caves instead of the bedrock above. */
    private static int surface(ClientLevel level, LevelChunk c, int x, int z, int eyes, BlockPos.MutableBlockPos p) {
        if (!level.dimensionType().hasCeiling()) return c.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        int y = Math.min(level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 6, eyes + 14);
        int bx = c.getPos().getMinBlockX() + x, bz = c.getPos().getMinBlockZ() + z;
        int low = level.getMinBuildHeight() + 1;
        while (y > low && !c.getBlockState(p.set(bx, y, bz)).isAir()) y--;
        while (y > low && c.getBlockState(p.set(bx, y, bz)).isAir()) y--;
        return y;
    }

    private static byte[] read(ClientLevel level, LevelChunk c, int eyes) {
        byte[] out = new byte[256];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int last = surface(level, c, x, 0, eyes, p);
            for (int z = 0; z < 16; z++) {
                int y = surface(level, c, x, z, eyes, p);
                MapColor color = MapColor.NONE;
                for (int k = 0; k < 6 && color == MapColor.NONE; k++) {
                    p.set(c.getPos().getMinBlockX() + x, y - k, c.getPos().getMinBlockZ() + z);
                    BlockState s = c.getBlockState(p);
                    color = s.getMapColor(level, p);
                }
                MapColor.Brightness b = y > last ? MapColor.Brightness.HIGH : y < last ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                last = y;
                out[z * 16 + x] = color == MapColor.NONE ? 1 : color.getPackedId(b);
            }
        }
        return out;
    }

    /** Colour in the ABGR order textures use, 0 when unknown, 1 for nothing but sky. */
    public static int color(String dim, int x, int z) {
        byte[] c = sheet(dim).get(ChunkPos.asLong(x >> 4, z >> 4));
        if (c == null) return 0;
        int v = c[(z & 15) * 16 + (x & 15)] & 255;
        return v < 4 ? 1 : MapColor.getColorFromPackedId(v);
    }
}
