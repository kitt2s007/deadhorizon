package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Losing the core for good, and winning the last night. */
public final class Endgame {
    private Endgame() {}

    static void lose(ServerLevel level, WorldData d) {
        if (d.over) return;
        BlockPos p = d.core;
        d.overNight = WaveManager.day(level);
        WaveManager.cancel(level);
        d.over = true;
        d.coreHp = 0;
        d.setDirty();
        if (p != null) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 2, 1, 2, 0);
            level.removeBlock(p, false);
        }
        record(d.overNight, false);
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            o.playNotifySound(ModSounds.get("defeat"), SoundSource.MASTER, 1F, 1F);
            freeze(o);
        }
    }

    /** Everybody becomes a ghost in a lost world, also after joining again. */
    static void freeze(ServerPlayer p) {
        Downed.clear(p);
        if (!p.isAlive()) return; // the respawn event comes back here
        p.setGameMode(GameType.SPECTATOR);
        send(p);
    }

    static void win(ServerLevel level, WorldData d) {
        d.won = true;
        d.overNight = WaveManager.day(level);
        d.toSpawn = 0;
        d.setDirty();
        record(d.overNight, true);
        List<HordeZombie> rest = new ArrayList<>();
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) if (e instanceof HordeZombie z && z.isAlive() && z.isWave() && z.kind != ZombieType.OMEGA) rest.add(z);
        rest.forEach(z -> z.hurt(level.damageSources().genericKill(), Float.MAX_VALUE));
        level.setDayTime((level.getDayTime() / 24000L + 1) * 24000L + 100);
        level.setWeatherParameters(120000, 0, false, false);
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            o.playNotifySound(ModSounds.get("victory"), SoundSource.MASTER, 1F, 1F);
            o.playNotifySound(ModSounds.get("helicopter"), SoundSource.MASTER, 0.8F, 1F);
            send(o);
        }
    }

    static void send(ServerPlayer p) {
        WorldData d = WorldData.get(p.serverLevel());
        List<Net.Row> rows = new ArrayList<>();
        for (CompoundTag t : d.stats.values()) rows.add(new Net.Row(t.getString("name"), t.getInt("kills"), t.getInt("heads"), t.getInt("revives"), t.getInt("downs"), t.getInt("deaths")));
        Properties r = load();
        Net.to(p, new Net.End(d.won && !d.over, d.overNight, Integer.bitCount(d.bosses), Integer.parseInt(r.getProperty("best_night", "0")), Integer.parseInt(r.getProperty("wins", "0")), rows));
    }

    // ---- records survive the world they were made in

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("deadhorizon-records.properties");
    }

    private static Properties load() {
        Properties r = new Properties();
        try (var in = Files.newInputStream(file())) {
            r.load(in);
        } catch (IOException ignored) {
            // no record yet
        }
        return r;
    }

    private static void record(int night, boolean won) {
        Properties r = load();
        r.setProperty("best_night", String.valueOf(Math.max(night, Integer.parseInt(r.getProperty("best_night", "0")))));
        if (won) r.setProperty("wins", String.valueOf(Integer.parseInt(r.getProperty("wins", "0")) + 1));
        try (var out = Files.newOutputStream(file())) {
            r.store(out, "Dead Horizon");
        } catch (IOException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not save the Dead Horizon record", e);
        }
    }

    public static Component bossName(int index) {
        return Component.translatable("entity.deadhorizon." + ZombieType.values()[ZombieType.BUTCHER.ordinal() + index].id);
    }
}
