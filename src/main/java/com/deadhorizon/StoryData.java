package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** How far the two heroes got. */
public final class StoryData {
    /** 0 = nobody chose yet, 1 = defend the core, 2 = story */
    public int mode;
    public int step, chapter, tier = 1, script;
    public boolean scene, fade, healed, done;
    public final Map<String, String> vars = new LinkedHashMap<>();
    public final UUID[] heroes = new UUID[2];
    @Nullable
    public Site site;
    public final Map<String, Site> places = new LinkedHashMap<>();
    public final Map<String, Role> cast = new LinkedHashMap<>();
    public final Map<String, Hunt.Trail> hunts = new LinkedHashMap<>();
    /** The leader whose trail is shown, chosen in the notebook. */
    public String track = "";
    /** World in which the next place is looked for. */
    public ResourceKey<Level> world = Level.OVERWORLD;
    public ResourceKey<Level> saveWorld = Level.OVERWORLD;
    @Nullable
    public BlockPos save, square;

    public record Site(String name, ResourceKey<Level> world, BoundingBox box) {
        BlockPos center() {
            return new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + 1, (box.minZ() + box.maxZ()) / 2);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Name", name);
            t.putString("World", world.location().toString());
            t.putIntArray("Box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
            return t;
        }

        static Site load(CompoundTag t) {
            int[] b = t.getIntArray("Box");
            return new Site(t.getString("Name"), StoryData.world(t.getString("World")), new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
        }
    }

    /** Somebody in the story: what they do and where they were put. */
    public static final class Role {
        int mode;
        ResourceKey<Level> world;
        BlockPos pos;
        float yaw;

        Role(int mode, ResourceKey<Level> world, BlockPos pos, float yaw) {
            this.mode = mode;
            this.world = world;
            this.pos = pos;
            this.yaw = yaw;
        }
    }

    static ResourceKey<Level> world(String id) {
        return ResourceKey.create(Registries.DIMENSION, new ResourceLocation(id));
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Mode", mode);
        t.putInt("Step", step);
        t.putInt("Chapter", chapter);
        t.putInt("Tier", tier);
        t.putInt("Script", script);
        t.putBoolean("Scene", scene);
        t.putBoolean("Fade", fade);
        t.putBoolean("Healed", healed);
        t.putBoolean("Done", done);
        CompoundTag v = new CompoundTag();
        vars.forEach(v::putString);
        t.put("Vars", v);
        for (int i = 0; i < 2; i++) if (heroes[i] != null) t.putUUID("Hero" + i, heroes[i]);
        if (site != null) t.put("Site", site.save());
        CompoundTag p = new CompoundTag();
        places.forEach((k, s) -> p.put(k, s.save()));
        t.put("Places", p);
        CompoundTag c = new CompoundTag();
        cast.forEach((k, r) -> {
            CompoundTag q = new CompoundTag();
            q.putInt("Mode", r.mode);
            q.putString("World", r.world.location().toString());
            q.putLong("Pos", r.pos.asLong());
            q.putFloat("Yaw", r.yaw);
            c.put(k, q);
        });
        t.put("Cast", c);
        CompoundTag h = new CompoundTag();
        hunts.forEach((k, r) -> h.put(k, r.save()));
        t.put("Hunts", h);
        t.putString("Track", track);
        t.putString("World", world.location().toString());
        t.putString("SaveWorld", saveWorld.location().toString());
        if (save != null) t.putLong("Save", save.asLong());
        if (square != null) t.putLong("Square", square.asLong());
        return t;
    }

    void load(CompoundTag t) {
        mode = t.getInt("Mode");
        step = t.getInt("Step");
        chapter = t.getInt("Chapter");
        tier = Math.max(1, t.getInt("Tier"));
        script = t.getInt("Script");
        scene = t.getBoolean("Scene");
        fade = t.getBoolean("Fade");
        healed = t.getBoolean("Healed");
        done = t.getBoolean("Done");
        CompoundTag v = t.getCompound("Vars");
        for (String k : v.getAllKeys()) vars.put(k, v.getString(k));
        for (int i = 0; i < 2; i++) if (t.hasUUID("Hero" + i)) heroes[i] = t.getUUID("Hero" + i);
        if (t.contains("Site")) site = Site.load(t.getCompound("Site"));
        CompoundTag p = t.getCompound("Places");
        for (String k : p.getAllKeys()) places.put(k, Site.load(p.getCompound(k)));
        CompoundTag c = t.getCompound("Cast");
        for (String k : c.getAllKeys()) {
            CompoundTag q = c.getCompound(k);
            cast.put(k, new Role(q.getInt("Mode"), world(q.getString("World")), BlockPos.of(q.getLong("Pos")), q.getFloat("Yaw")));
        }
        CompoundTag h = t.getCompound("Hunts");
        for (String k : h.getAllKeys()) hunts.put(k, Hunt.Trail.load(h.getCompound(k)));
        track = t.getString("Track");
        if (t.contains("World")) world = world(t.getString("World"));
        if (t.contains("SaveWorld")) saveWorld = world(t.getString("SaveWorld"));
        if (t.contains("Save")) save = BlockPos.of(t.getLong("Save"));
        if (t.contains("Square")) square = BlockPos.of(t.getLong("Square"));
    }
}
