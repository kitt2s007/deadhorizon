package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
    public int coreHp;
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
    public final List<Pois.Poi> pois = new ArrayList<>();
    public long nextDrop;
    @Nullable
    public BlockPos dropPos;
    /** Bumped on every change so clients can be told. */
    public int storageVersion = 1;
    public final SimpleContainer storage = new SimpleContainer(54) {
        @Override
        public void setChanged() {
            super.setChanged();
            storageVersion++;
            setDirty();
        }

        @Override
        public boolean stillValid(Player p) {
            return core != null && p.blockPosition().distSqr(core) < 100;
        }
    };
    public final StoryData story = new StoryData();
    // ---- 0.3 ----
    /** Wave difficulty chosen by the host: 0 easy, 1 normal, 2 hard. */
    public int difficulty = 1;
    public boolean coreGiven;
    /** Last day a flare brought a plane. */
    public int flareDay;
    /** Bit n is set when boss n is dead (0 Butcher ... 4 Patient Zero, 5 Omega). */
    public int bosses;
    public int bossType;
    public long finalDay;
    public boolean over, won;
    public int overNight;
    /** Ticks left to save a core that reached 0 health. */
    public int critical;
    public int criticals;
    /** Attack of the whole night: which round is running, 0 for a single wave. */
    public int round;
    public boolean endless;
    public int rest;
    public int nightNo;
    public int warned = 100;
    /** Power needed by everything wired in the base. */
    public int load;
    public boolean forced;
    @Nullable
    public BlockPos lure;
    public long lureUntil;
    public final Map<UUID, CompoundTag> stats = new java.util.LinkedHashMap<>();
    /** What is left in a loot chest, per chest and player. */
    public final Map<String, ListTag> loot = new HashMap<>();

    // ---- 6.0
    /** Most rounds survived in one night, the leader of the fifth round beaten, a lord of the deep or the end killed. */
    public int trialRounds;
    public boolean trialLeader, trialDeep;
    /** This world was made before the core had trials. */
    public boolean legacy;
    public final int[] powers = new int[5];
    // ---- 7.0
    /** Sewn bodies killed since the core asked for it. */
    public int sewn;
    /** Zombies killed tonight, and the most in any night. */
    public int tonight, bestNight;
    /** Which of the five places were beaten, one bit each, and where the beaten ones stand. */
    public int lairs;
    public final List<Long> cleared = new ArrayList<>();
    /** The night from which this world gets fuller, so that old worlds are not run over at once. */
    public int ramp;
    public int omenDay;
    @javax.annotation.Nullable
    public BlockPos weak;
    public int radioDay, radioTimer;
    // ---- 9.0
    /** How many fell on each side tonight, and the side that held best last night (-1 unknown). */
    public int[] sides = new int[4];
    public int strong = -1, taught;
    public int twin = -1;
    public long shieldUntil, shieldReady;
    /** Gates stand in pairs: 0 with 1, 2 with 3. */
    public final List<Long> gates = new ArrayList<>();
    /** Which of the big robberies were done, one bit each. */
    public int stolen;
    public final List<UUID> bots = new ArrayList<>();

    public double sizeFactor() {
        return difficulty == 0 ? 0.7 : difficulty == 2 ? 1.3 : 1;
    }

    public double healthFactor() {
        return difficulty == 0 ? 0.75 : difficulty == 2 ? 1.3 : 1;
    }

    public void stat(net.minecraft.server.level.ServerPlayer p, String key, int add) {
        CompoundTag t = stats.computeIfAbsent(p.getUUID(), u -> new CompoundTag());
        t.putString("name", p.getGameProfile().getName());
        t.putInt(key, t.getInt(key) + add);
        setDirty();
    }

    private final Map<Long, Integer> damage = new HashMap<>();

    public static WorldData get(ServerLevel any) {
        ServerLevel level = any.getServer().getLevel(Level.OVERWORLD);
        return (level == null ? any : level).getDataStorage().computeIfAbsent(WorldData::load, WorldData::new, "deadhorizon");
    }

    public boolean inBase(Player p) {
        return core != null && DeadHorizon.isOverworld(p.level()) && p.blockPosition().distSqr(core) < Math.pow(CoreBlock.radius(coreLevel), 2);
    }

    public int countStored(Item what) {
        int n = 0;
        for (int i = 0; i < storage.getContainerSize(); i++) if (GunItem.matches(storage.getItem(i), what)) n += storage.getItem(i).getCount();
        return n;
    }

    public void takeStored(Item what, int count) {
        for (int i = 0; i < storage.getContainerSize() && count > 0; i++) {
            ItemStack s = storage.getItem(i);
            if (!GunItem.matches(s, what)) continue;
            int n = Math.min(count, s.getCount());
            storage.removeItem(i, n);
            count -= n;
        }
    }

    public int damageAt(BlockPos p) {
        return damage.getOrDefault(p.asLong(), 0);
    }

    public void setDamage(BlockPos p, int v) {
        damage.put(p.asLong(), v);
        setDirty();
    }

    /** A builder patches the worst wall within reach. Returns the place, or null when all is whole. */
    @Nullable
    public BlockPos patch(BlockPos center, int reach, int amount) {
        long worst = 0;
        int most = 0;
        for (Map.Entry<Long, Integer> e : damage.entrySet()) if (e.getValue() > most && BlockPos.of(e.getKey()).distSqr(center) < reach * reach) {
            most = e.getValue();
            worst = e.getKey();
        }
        if (most == 0) return null;
        damage.put(worst, Math.max(0, most - amount));
        if (most <= amount) damage.remove(worst);
        setDirty();
        return BlockPos.of(worst);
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
        d.round = t.getInt("Round");
        d.endless = t.getBoolean("Endless");
        d.rest = t.getInt("Rest");
        d.nightNo = t.getInt("NightNo");
        d.toSpawn = t.getInt("ToSpawn");
        d.waveTier = Math.max(1, t.getInt("WaveTier"));
        d.bossPending = t.getBoolean("Boss");
        d.lastWaveDay = t.getLong("LastWaveDay");
        d.angle = t.getDouble("Angle");
        d.noise = t.getDouble("Noise");
        d.ambushCooldown = t.getInt("AmbushCooldown");
        for (Tag x : t.getList("Storage", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            d.storage.setItem(c.getInt("Slot"), ItemStack.of(c));
        }
        for (Tag x : t.getList("Pois", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            d.pois.add(new Pois.Poi(c.getString("Id"), c.getInt("X"), c.getInt("Z"), c.getBoolean("Found"), c.contains("Dim") ? c.getString("Dim") : "overworld"));
        }
        d.nextDrop = t.getLong("NextDrop");
        if (t.contains("DropPos")) d.dropPos = BlockPos.of(t.getLong("DropPos"));
        d.difficulty = t.contains("Difficulty") ? t.getInt("Difficulty") : 1;
        d.coreGiven = t.getBoolean("CoreGiven");
        d.flareDay = t.getInt("FlareDay");
        d.bosses = t.getInt("Bosses");
        d.bossType = t.getInt("BossType");
        d.finalDay = t.getLong("FinalDay");
        d.over = t.getBoolean("Over");
        d.won = t.getBoolean("Won");
        d.overNight = t.getInt("OverNight");
        d.critical = t.getInt("Critical");
        d.criticals = t.getInt("Criticals");
        d.load = t.getInt("Load");
        d.forced = t.getBoolean("Forced");
        if (t.contains("Lure")) d.lure = BlockPos.of(t.getLong("Lure"));
        d.lureUntil = t.getLong("LureUntil");
        CompoundTag st3 = t.getCompound("Stats");
        for (String k : st3.getAllKeys()) d.stats.put(UUID.fromString(k), st3.getCompound(k));
        CompoundTag lo = t.getCompound("Loot");
        for (String k : lo.getAllKeys()) d.loot.put(k, lo.getList(k, Tag.TAG_COMPOUND));
        d.trialRounds = t.getInt("TrialRounds");
        d.trialLeader = t.getBoolean("TrialLeader");
        d.trialDeep = t.getBoolean("TrialDeep");
        d.legacy = !t.contains("TrialRounds") || t.getBoolean("Legacy");
        int[] pw = t.getIntArray("Powers");
        for (int i = 0; i < Math.min(5, pw.length); i++) d.powers[i] = pw[i];
        d.sewn = t.getInt("Sewn");
        d.ramp = t.contains("Ramp") ? t.getInt("Ramp") : -1; // -1: this world comes from an older version
        d.omenDay = t.getInt("OmenDay");
        d.tonight = t.getInt("Tonight");
        d.bestNight = t.getInt("BestNight");
        d.lairs = t.getInt("Lairs");
        for (long l : t.getLongArray("Cleared")) d.cleared.add(l);
        d.radioDay = t.getInt("RadioDay");
        d.radioTimer = t.getInt("RadioTimer");
        int[] sd = t.getIntArray("Sides");
        if (sd.length == 4) d.sides = sd;
        d.strong = t.contains("Strong") ? t.getInt("Strong") : -1;
        d.taught = t.getInt("Taught");
        d.twin = t.contains("Twin") ? t.getInt("Twin") : -1;
        d.shieldUntil = t.getLong("ShieldUntil");
        d.shieldReady = t.getLong("ShieldReady");
        for (long l : t.getLongArray("Gates")) d.gates.add(l);
        d.stolen = t.getInt("Stolen");
        for (Tag x : t.getList("Bots", Tag.TAG_STRING)) d.bots.add(UUID.fromString(x.getAsString()));
        if (t.contains("Story")) d.story.load(t.getCompound("Story"));
        else if (d.core != null || d.coreGiven || !d.kits.isEmpty()) d.story.mode = 1; // a world from before the story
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
        t.putInt("Round", round);
        t.putBoolean("Endless", endless);
        t.putInt("Rest", rest);
        t.putInt("NightNo", nightNo);
        t.putInt("Timer", timer);
        t.putInt("ToSpawn", toSpawn);
        t.putInt("WaveTier", waveTier);
        t.putBoolean("Boss", bossPending);
        t.putLong("LastWaveDay", lastWaveDay);
        t.putDouble("Angle", angle);
        t.putDouble("Noise", noise);
        t.putInt("AmbushCooldown", ambushCooldown);
        ListTag stored = new ListTag();
        for (int i = 0; i < storage.getContainerSize(); i++) {
            if (storage.getItem(i).isEmpty()) continue;
            CompoundTag c = storage.getItem(i).save(new CompoundTag());
            c.putInt("Slot", i);
            stored.add(c);
        }
        t.put("Storage", stored);
        ListTag places = new ListTag();
        for (Pois.Poi p : pois) {
            CompoundTag c = new CompoundTag();
            c.putString("Id", p.id);
            c.putInt("X", p.x);
            c.putInt("Z", p.z);
            c.putBoolean("Found", p.found);
            c.putString("Dim", p.dim);
            places.add(c);
        }
        t.put("Pois", places);
        t.putLong("NextDrop", nextDrop);
        if (dropPos != null) t.putLong("DropPos", dropPos.asLong());
        t.putInt("Difficulty", difficulty);
        t.putBoolean("CoreGiven", coreGiven);
        t.putInt("FlareDay", flareDay);
        t.putInt("Bosses", bosses);
        t.putInt("BossType", bossType);
        t.putLong("FinalDay", finalDay);
        t.putBoolean("Over", over);
        t.putBoolean("Won", won);
        t.putInt("OverNight", overNight);
        t.putInt("Critical", critical);
        t.putInt("Criticals", criticals);
        t.putInt("Load", load);
        t.putBoolean("Forced", forced);
        if (lure != null) t.putLong("Lure", lure.asLong());
        t.putLong("LureUntil", lureUntil);
        CompoundTag people = new CompoundTag();
        stats.forEach((u, c) -> people.put(u.toString(), c));
        t.put("Stats", people);
        CompoundTag chests = new CompoundTag();
        loot.forEach(chests::put);
        t.put("Loot", chests);
        t.put("Story", story.save());
        t.putInt("TrialRounds", trialRounds);
        t.putBoolean("TrialLeader", trialLeader);
        t.putBoolean("TrialDeep", trialDeep);
        t.putBoolean("Legacy", legacy);
        t.putIntArray("Powers", powers);
        t.putInt("Sewn", sewn);
        t.putInt("Ramp", ramp);
        t.putInt("OmenDay", omenDay);
        t.putInt("Tonight", tonight);
        t.putInt("BestNight", bestNight);
        t.putInt("Lairs", lairs);
        t.putLongArray("Cleared", cleared);
        t.putInt("RadioDay", radioDay);
        t.putInt("RadioTimer", radioTimer);
        ListTag robots = new ListTag();
        for (UUID u : bots) robots.add(StringTag.valueOf(u.toString()));
        t.put("Bots", robots);
        t.putIntArray("Sides", sides);
        t.putInt("Strong", strong);
        t.putInt("Taught", taught);
        t.putInt("Twin", twin);
        t.putLong("ShieldUntil", shieldUntil);
        t.putLong("ShieldReady", shieldReady);
        t.putLongArray("Gates", gates);
        t.putInt("Stolen", stolen);
        long[] keys = new long[damage.size()];
        int[] vals = new int[damage.size()];
        int n = 0;
        for (Map.Entry<Long, Integer> e : damage.entrySet()) {
            keys[n] = e.getKey();
            vals[n++] = e.getValue();
        }
        t.putLongArray("DamagePos", keys);
        t.putIntArray("DamageVal", vals);
        return t;
    }
}
