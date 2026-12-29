package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;

public final class WaveManager {
    public enum State { IDLE, WARNING, SPAWNING, CLEANUP }

    private static final int[] BASE = {20, 40, 70, 110};
    private static final double[] MUTANTS = {0, 0.08, 0.15, 0.22};
    private static final int WAVE_TIMEOUT = 20 * 60 * 12;
    /** Living wave zombies, recounted once a second. */
    public static int alive;

    private WaveManager() {}

    public static int day(ServerLevel level) {
        return (int) (level.getServer().overworld().getDayTime() / 24000L) + 1;
    }

    public static int campTier(int day) {
        return day < 4 ? 1 : day < 10 ? 2 : day < 21 ? 3 : 4;
    }

    /** Zombies on a given night for one player: 6, 10, 14 ... up to 110. */
    public static int nightSize(int night) {
        return Math.min(110, 2 + 4 * Math.max(1, night));
    }

    /** True while tonight's wave has not happened yet. */
    public static boolean waveDue(WorldData d, int day) {
        return d.core != null && d.lastWaveDay != day && isWaveNight(day);
    }

    public static int areaTier(ServerLevel level, BlockPos pos) {
        BlockPos spawn = level.getSharedSpawnPos();
        double d = Math.sqrt(Math.pow(pos.getX() - spawn.getX(), 2) + Math.pow(pos.getZ() - spawn.getZ(), 2));
        return d < 400 ? 1 : d < 1200 ? 2 : d < 2400 ? 3 : 4;
    }

    public static boolean isBossNight(int day) {
        return day % 7 == 0 && day <= 35;
    }

    public static boolean isWaveNight(int day) {
        return isBossNight(day) || day % Config.WAVE_INTERVAL.get() == 0;
    }

    // ---------------------------------------------------------------- main loop, overworld only

    public static void tick(ServerLevel level) {
        WorldData d = WorldData.get(level);
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        if (players.isEmpty() && !Boolean.getBoolean("deadhorizon.test")) {
            level.setDayTime(level.getDayTime() - 1); // time stands still on an empty server
            return;
        }
        Airdrop.tick(level, d, players);
        if (level.getGameTime() % 20 == 0) {
            if (d.state == State.IDLE) d.noise = Math.max(0, d.noise - 5);
            if (d.ambushCooldown > 0) d.ambushCooldown--;
            alive = d.core == null ? 0 : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), z -> z.isWave() && z.isAlive()).size();
            d.setDirty();
        }
        if (d.core == null) {
            int today = day(level);
            if (level.getDayTime() % 24000L >= 11500 && d.lastReminderDay != today) {
                d.lastReminderDay = today;
                d.setDirty();
                say(level, Component.translatable("msg.deadhorizon.place_core").withStyle(ChatFormatting.GOLD));
            }
            return;
        }
        switch (d.state) {
            case IDLE -> {
                int day = day(level);
                long time = level.getDayTime() % 24000L;
                if (time >= 13000 && time < 18000 && waveDue(d, day)) {
                    d.lastWaveDay = day;
                    boolean boss = isBossNight(day);
                    start(level, day, boss ? 0.6 : 1.0, boss);
                }
            }
            case WARNING -> {
                if (d.timer % 100 == 0) siren(level, d.core);
                if (--d.timer <= 0) {
                    d.state = State.SPAWNING;
                    d.timer = 0;
                    say(level, Component.translatable("msg.deadhorizon.wave_start", d.toSpawn).withStyle(ChatFormatting.RED));
                }
            }
            case SPAWNING -> {
                d.timer++;
                if (d.timer % 40 == 0) {
                    int room = Math.min(6, Config.MAX_ZOMBIES.get() - alive);
                    for (int i = 0; i < room && d.toSpawn > 0; i++) {
                        ZombieType type = d.bossPending ? ZombieType.BUTCHER : pick(level, d.waveTier);
                        if (!spawnWave(level, d, type)) break;
                        if (d.bossPending) d.bossPending = false;
                        else d.toSpawn--;
                        alive++;
                    }
                }
                if (d.toSpawn <= 0 && !d.bossPending) d.state = State.CLEANUP;
                if (d.timer > WAVE_TIMEOUT) finish(level, d, false);
            }
            case CLEANUP -> {
                d.timer++;
                if (d.timer % 40 == 0 && alive <= 5) {
                    for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), HordeZombie::isWave)) z.setGlowingTag(true);
                }
                if (alive == 0 && d.timer % 40 == 0) finish(level, d, true);
                else if (d.timer > WAVE_TIMEOUT) finish(level, d, false);
            }
        }
    }

    public static void start(ServerLevel level, int night, double share, boolean boss) {
        WorldData d = WorldData.get(level);
        if (d.core == null || d.state != State.IDLE) return;
        int players = Math.max(1, level.getServer().getPlayerList().getPlayerCount());
        d.state = State.WARNING;
        d.timer = 600;
        d.waveTier = campTier(night);
        d.toSpawn = (int) Math.round(nightSize(night) * share * (1 + Config.PLAYER_SCALE.get() * (players - 1)));
        d.bossPending = boss;
        d.angle = level.random.nextDouble() * Math.PI * 2;
        d.noise = 0;
        d.setDirty();
        say(level, Component.translatable(boss ? "msg.deadhorizon.warn_boss" : "msg.deadhorizon.warn_wave",
                Component.translatable("dir.deadhorizon." + compass(d.angle))).withStyle(ChatFormatting.GOLD));
    }

    static String compass(double angle) {
        double dx = Math.cos(angle), dz = Math.sin(angle);
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
    }

    private static ZombieType pick(ServerLevel level, int tier) {
        if (level.random.nextDouble() < MUTANTS[tier - 1]) {
            ZombieType[] m = tier >= 3
                    ? new ZombieType[]{ZombieType.SCREAMER, ZombieType.SPITTER, ZombieType.LEAPER, ZombieType.BOMBER, ZombieType.SMASHER}
                    : new ZombieType[]{ZombieType.SCREAMER, ZombieType.SPITTER, ZombieType.LEAPER, ZombieType.BOMBER};
            return m[level.random.nextInt(m.length)];
        }
        int r = level.random.nextInt(100);
        if (tier >= 3 && r < 20) return ZombieType.ARMORED;
        if (tier >= 2 && r < 55) return ZombieType.SWARMER;
        return r < 80 ? ZombieType.RUNNER : ZombieType.WALKER;
    }

    private static boolean spawnWave(ServerLevel level, WorldData d, ZombieType type) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double a = d.angle + (level.random.nextDouble() - 0.5) * 0.9;
            double r = 42 + level.random.nextDouble() * 14;
            BlockPos p = BlockPos.containing(d.core.getX() + Math.cos(a) * r, d.core.getY(), d.core.getZ() + Math.sin(a) * r);
            if (!level.isLoaded(p)) continue;
            p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (!level.getFluidState(p.below()).isEmpty() && attempt < 7) continue;
            return spawn(level, type, p, d.waveTier, true) != null;
        }
        return false;
    }

    public static HordeZombie spawn(ServerLevel level, ZombieType type, BlockPos p, int tier, boolean wave) {
        HordeZombie z = DeadHorizon.ZOMBIES.get(type).get().create(level);
        if (z == null) return null;
        z.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
        z.applyTier(tier, wave, level.getServer().getPlayerList().getPlayerCount());
        return level.addFreshEntity(z) ? z : null;
    }

    public static void spawnRunnersAround(ServerLevel level, BlockPos center, int count, int tier) {
        for (int i = 0; i < count; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            double r = 12 + level.random.nextDouble() * 8;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(center.getX() + Math.cos(a) * r, center.getY(), center.getZ() + Math.sin(a) * r));
            boolean wave = WorldData.get(level).state != State.IDLE && DeadHorizon.isOverworld(level);
            spawn(level, ZombieType.RUNNER, p, tier, wave);
        }
    }

    public static void onWaveKill(ServerLevel level, HordeZombie z) {
        if (alive > 0) alive--;
    }

    private static void finish(ServerLevel level, WorldData d, boolean won) {
        d.state = State.IDLE;
        d.timer = 0;
        d.toSpawn = 0;
        d.bossPending = false;
        d.ambushCooldown = 600;
        d.setDirty();
        if (!won || d.core == null) return;
        say(level, Component.translatable("msg.deadhorizon.wave_clear", nextWave(level, d)).withStyle(ChatFormatting.GREEN));
        drop(level, d.core, new ItemStack(DeadHorizon.SCRAP.get(), 8 + d.waveTier * 6));
        drop(level, d.core, new ItemStack(DeadHorizon.PARTS.get(), 1 + d.waveTier * 2));
        drop(level, d.core, new ItemStack(Items.GUNPOWDER, 2 + d.waveTier * 2));
    }

    public static int nextWave(ServerLevel level, WorldData d) {
        int next = day(level);
        if (d.lastWaveDay == next) next++;
        while (!isWaveNight(next)) next++;
        return next;
    }

    private static void drop(ServerLevel level, BlockPos p, ItemStack s) {
        level.addFreshEntity(new ItemEntity(level, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, s));
    }

    public static void cancel(ServerLevel level) {
        WorldData d = WorldData.get(level);
        d.state = State.IDLE;
        d.toSpawn = 0;
        d.timer = 0;
        d.bossPending = false;
    }

    // ---------------------------------------------------------------- core and noise

    public static void damageCore(ServerLevel level, int amount) {
        WorldData d = WorldData.get(level);
        if (d.core == null) return;
        d.coreHp -= amount;
        d.setDirty();
        BlockPos p = d.core;
        if (d.coreHp > 0) {
            if (level.random.nextInt(4) == 0) level.playSound(null, p, ModSounds.get("core.hit"), SoundSource.BLOCKS, 1.5F, 1F);
            return;
        }
        d.coreLevel = Math.max(1, d.coreLevel - 1);
        d.loseStorage(level.random, 0.4F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, p, SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1F, 0.8F);
        say(level, Component.translatable("msg.deadhorizon.core_lost").withStyle(ChatFormatting.DARK_RED));
        level.removeBlock(p, false); // CoreBlock.onRemove clears the wave
        drop(level, p, new ItemStack(DeadHorizon.CORE.get()));
    }

    public static List<Cost> upgradeCost(int to) {
        return switch (to) {
            case 2 -> Cost.of(Items.COBBLESTONE, 200, DeadHorizon.SCRAP.get(), 80);
            case 3 -> Cost.of(DeadHorizon.STEEL.get(), 100, DeadHorizon.PARTS.get(), 20);
            case 4 -> Cost.of(DeadHorizon.STEEL.get(), 250, DeadHorizon.MICROCHIP.get(), 10);
            default -> Cost.of(DeadHorizon.STEEL.get(), 400, DeadHorizon.MICROCHIP.get(), 30, DeadHorizon.GENE_CORE.get(), 1);
        };
    }

    /** action 0 = upgrade, 1 = repair */
    public static void coreAction(ServerPlayer p, int action) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        if (d.core == null || !DeadHorizon.isOverworld(level) || p.blockPosition().distSqr(d.core) > 64) return;
        if (action == 2) {
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> net.minecraft.world.inventory.ChestMenu.sixRows(id, inv, d.storage),
                    Component.translatable("gui.deadhorizon.storage")));
            return;
        }
        if (action == 0 && d.coreLevel < 5) {
            if (!Cost.pay(p, upgradeCost(d.coreLevel + 1))) return;
            d.coreLevel++;
            d.coreHp = CoreBlock.hp(d.coreLevel);
            level.playSound(null, d.core, ModSounds.get("core.level"), SoundSource.BLOCKS, 1F, 1F);
        } else if (action == 1 && d.coreHp < CoreBlock.hp(d.coreLevel)) {
            if (!Cost.pay(p, Cost.of(DeadHorizon.SCRAP.get(), 5))) return;
            d.coreHp = Math.min(CoreBlock.hp(d.coreLevel), d.coreHp + 150);
            level.playSound(null, d.core, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.3F);
        }
        d.setDirty();
        p.inventoryMenu.broadcastChanges();
        Net.sendState(p);
    }

    public static void addNoise(ServerLevel level, BlockPos at, double points) {
        WorldData d = WorldData.get(level);
        if (d.state != State.IDLE || d.ambushCooldown > 0 || !DeadHorizon.isOverworld(level)) return;
        d.noise += points;
        if (d.noise < 1000) return;
        d.noise = 0;
        d.ambushCooldown = 600;
        int tier = Math.max(campTier(day(level)), areaTier(level, at));
        if (d.core != null && d.core.distSqr(at) < 96 * 96) {
            start(level, day(level), 0.5, false);
        } else {
            say(level, Component.translatable("msg.deadhorizon.ambush").withStyle(ChatFormatting.RED));
            siren(level, at);
            spawnRunnersAround(level, at, Math.min(16, BASE[tier - 1] / 4), tier);
        }
    }

    private static void siren(ServerLevel level, BlockPos p) {
        level.playSound(null, p, ModSounds.get("siren"), SoundSource.HOSTILE, 8F, 1F);
    }

    private static void say(ServerLevel level, Component c) {
        level.getServer().getPlayerList().broadcastSystemMessage(c, false);
    }
}
