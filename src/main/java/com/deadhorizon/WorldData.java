package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One record per world, kept on the overworld. */
public class WorldData extends SavedData {
    public final List<UUID> players = new ArrayList<>();
    /** Players who already received the starter kit. */
    public final List<UUID> kits = new ArrayList<>();
    public long lastReminderDay;
    @Nullable
    public BlockPos core;
    public int coreLevel = 1;
    public int coreHp = 500;
    public int turrets;
    public WaveManager.State state = WaveManager.State.IDLE;
    public int timer;
    public int toSpawn;
    public int waveTier = 1;
    public boolean bossPending;
    public long lastWaveDay;
    public double angle;
    public double noise;
    public int ambushCooldown;
    private final Map<Long, Integer> damage = new HashMap<>();

    public static WorldData get(ServerLevel any) {
        ServerLevel level = any.getServer().getLevel(Level.OVERWORLD);
        return (level == null ? any : level).getDataStorage().computeIfAbsent(WorldData::load, WorldData::new, "deadhorizon");
    }

    public int damageAt(BlockPos p) {
        return damage.getOrDefault(p.asLong(), 0);
    }

    public void setDamage(BlockPos p, int v) {
        damage.put(p.asLong(), v);
        setDirty();
    }

    public void clearDamage(BlockPos p) {
        if (damage.remove(p.asLong()) != null) setDirty();
    }

    public static WorldData load(CompoundTag t) {
        WorldData d = new WorldData();
        for (Tag x : t.getList("Players", Tag.TAG_STRING)) d.players.add(UUID.fromString(x.getAsString()));
        for (Tag x : t.getList("Kits", Tag.TAG_STRING)) d.kits.add(UUID.fromString(x.getAsString()));
        d.lastReminderDay = t.getLong("LastReminderDay");
        if (t.contains("Core")) d.core = BlockPos.of(t.getLong("Core"));
        d.coreLevel = Math.max(1, t.getInt("CoreLevel"));
        d.coreHp = t.getInt("CoreHp");
        d.turrets = t.getInt("Turrets");
        int st = t.getInt("State");
        d.state = WaveManager.State.values()[Math.min(Math.max(st, 0), WaveManager.State.values().length - 1)];
        d.timer = t.getInt("Timer");
        d.toSpawn = t.getInt("ToSpawn");
        d.waveTier = Math.max(1, t.getInt("WaveTier"));
        d.bossPending = t.getBoolean("Boss");
        d.lastWaveDay = t.getLong("LastWaveDay");
        d.angle = t.getDouble("Angle");
        d.noise = t.getDouble("Noise");
        d.ambushCooldown = t.getInt("AmbushCooldown");
        long[] keys = t.getLongArray("DamagePos");
        int[] vals = t.getIntArray("DamageVal");
        for (int i = 0; i < Math.min(keys.length, vals.length); i++) d.damage.put(keys[i], vals[i]);
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag list = new ListTag();
        for (UUID u : players) list.add(StringTag.valueOf(u.toString()));
        t.put("Players", list);
        ListTag kitList = new ListTag();
        for (UUID u : kits) kitList.add(StringTag.valueOf(u.toString()));
        t.put("Kits", kitList);
        t.putLong("LastReminderDay", lastReminderDay);
        if (core != null) t.putLong("Core", core.asLong());
        t.putInt("CoreLevel", coreLevel);
        t.putInt("CoreHp", coreHp);
        t.putInt("Turrets", turrets);
        t.putInt("State", state.ordinal());
        t.putInt("Timer", timer);
        t.putInt("ToSpawn", toSpawn);
        t.putInt("WaveTier", waveTier);
        t.putBoolean("Boss", bossPending);
        t.putLong("LastWaveDay", lastWaveDay);
        t.putDouble("Angle", angle);
        t.putDouble("Noise", noise);
        t.putInt("AmbushCooldown", ambushCooldown);
        long[] keys = new long[damage.size()];
        int[] vals = new int[damage.size()];
        int i = 0;
        for (Map.Entry<Long, Integer> e : damage.entrySet()) {
            keys[i] = e.getKey();
            vals[i++] = e.getValue();
        }
        t.putLongArray("DamagePos", keys);
        t.putIntArray("DamageVal", vals);
        return t;
    }
}
