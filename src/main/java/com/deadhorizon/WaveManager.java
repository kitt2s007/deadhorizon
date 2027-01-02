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
    private static final double[] MUTANTS = {0.06, 0.18, 0.27, 0.35};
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
        return d.core != null && d.lastWaveDay != day && isWaveNight(d, day);
    }

    /** Solid ground near a height; the sky map is useless under the nether roof. */
    static BlockPos floor(ServerLevel level, BlockPos p) {
        if (!level.dimensionType().hasCeiling()) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            return top.getY() <= level.getMinBuildHeight() + 1 ? p : top;
        }
        for (int dy = 5; dy > -12; dy--) {
            BlockPos q = p.above(dy);
            if (level.getBlockState(q).isAir() && level.getBlockState(q.above()).isAir() && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), net.minecraft.core.Direction.UP)) return q;
        }
        return p;
    }

    public static int areaTier(ServerLevel level, BlockPos pos) {
        if (Story.tier() > 0) return Story.tier();
        if (level.dimension() == net.minecraft.world.level.Level.NETHER) return 3;
        if (level.dimension() == net.minecraft.world.level.Level.END) return 4;
        BlockPos spawn = level.getSharedSpawnPos();
        double d = Math.sqrt(Math.pow(pos.getX() - spawn.getX(), 2) + Math.pow(pos.getZ() - spawn.getZ(), 2));
        return d < 400 ? 1 : d < 1200 ? 2 : d < 2400 ? 3 : 4;
    }

    /** The boss of a night, or null. A boss that got away returns on the next boss night. */
    @javax.annotation.Nullable
    public static ZombieType bossFor(WorldData d, long day) {
        ZombieType[] all = ZombieType.values();
        int first = ZombieType.BUTCHER.ordinal();
        if (!d.won && (d.bosses & 31) == 31) return day >= d.finalDay ? ZombieType.OMEGA : null;
        if (day % 7 != 0) return null;
        if (d.won) return all[first + (int) (day / 7 % 5)];
        for (int i = 0; i < 5; i++) if ((d.bosses >> i & 1) == 0) return all[first + i];
        return null;
    }

    public static boolean isWaveNight(WorldData d, long day) {
        return bossFor(d, day) != null || day % Config.WAVE_INTERVAL.get() == 0;
    }

    /** Zombies expected on a night, for the core screen. */
    public static int forecast(WorldData d, int night, int players) {
        int n = 0;
        for (int r = 1; r <= 6; r++) n += roundSize(d, night, r, players);
        return n;
    }

    /** Half as many again from the fifth night, twice as many from the fifteenth; older worlds grow into it over three nights. */
    private static double crowd(WorldData d, int night) {
        double f = night < 5 ? 1 : night < 15 ? 1.5 : 2;
        if (d.ramp > 0) f = 1 + (f - 1) * Math.max(0.34, Math.min(1, (night - d.ramp + 1) / 3.0));
        return omen(d, night) == 1 ? f * 1.3 : f;
    }

    /** Nights with a name: 1 blood moon, 2 fog, 3 the hunt. */
    static int omen(WorldData d, int night) {
        if (night < 6 || night % 7 == 0 || d.ramp > 0 && night - d.ramp < 2) return 0;
        return night % 5 == 1 ? 1 : night % 5 == 3 ? 2 : night > 10 && night % 5 == 0 ? 3 : 0;
    }

    static int omenNow(ServerLevel level, WorldData d) {
        long time = level.getServer().overworld().getDayTime() % 24000L;
        return d.core == null || time < 12500 || time > DAWN ? 0 : omen(d, day(level));
    }

    static int room(WorldData d) {
        return d.nightNo >= 5 ? Config.MAX_ZOMBIES.get() * 3 / 2 : Config.MAX_ZOMBIES.get();
    }

    /** Where the walls around the core are thinnest, seen from outside. */
    private static BlockPos weakest(ServerLevel level, WorldData d) {
        double best = 1e9, r = Math.min(40, CoreBlock.radius(d.coreLevel));
        BlockPos at = null;
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16, cost = 0;
            BlockPos first = null;
            for (double q = r; q > 2; q -= 0.8) {
                BlockPos p = BlockPos.containing(d.core.getX() + 0.5 + Math.cos(a) * q, d.core.getY(), d.core.getZ() + 0.5 + Math.sin(a) * q);
                if (!level.isLoaded(p)) return null;
                for (int up = 0; up < 2; up++) {
                    var st = level.getBlockState(p.above(up));
                    if (st.getCollisionShape(level, p.above(up)).isEmpty()) continue;
                    float hard = st.getDestroySpeed(level, p.above(up));
                    cost += st.getBlock() instanceof Sturdy s ? s.maxHp() / 40.0 : hard < 0 ? 100 : 1 + hard;
                    if (first == null) first = BlockPos.containing(d.core.getX() + 0.5 + Math.cos(a) * (q + 2.5), d.core.getY(), d.core.getZ() + 0.5 + Math.sin(a) * (q + 2.5));
                }
            }
            cost += level.random.nextDouble() * 2;
            if (cost < best) {
                best = cost;
                at = first;
            }
        }
        return at;
    }

    public static final int BOSS_ROUND = 5;
    /** The attack ends when the sun comes up. */
    private static final long DAWN = 23000;

    /** Every round is larger than the one before, every night starts higher. */
    static int roundSize(WorldData d, int night, int round, int players) {
        double n = (3 + Math.min(31, night * 2.2)) * (1 + 0.18 * (round - 1)) * d.sizeFactor() * (1 + Config.PLAYER_SCALE.get() * (Math.max(1, players) - 1));
        n *= crowd(d, night);
        return (int) Math.round(Math.min(110, round == BOSS_ROUND ? n * 0.7 : n));
    }

    // ---------------------------------------------------------------- main loop, overworld only

    public static void tick(ServerLevel level) {
        WorldData d = WorldData.get(level);
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        if (players.isEmpty() && !Boolean.getBoolean("deadhorizon.test")) {
            level.setDayTime(level.getDayTime() - 1); // time stands still on an empty server
            return;
        }
        if (d.over) return;
        if (d.story.mode == 0) return; // the first screen is still open
        if (d.story.mode == 2 && !d.story.done) {
            Story.tick(level.getServer());
            return;
        }
        Airdrop.tick(level, d, players);
        Golden.tick(level, players);
        if (d.story.mode == 2) {
            Story.tick(level.getServer());
            return;
        }
        if (d.critical > 0) {
            if (d.critical % 20 == 0 && d.core != null) {
                level.playSound(null, d.core, ModSounds.get("core.hit"), SoundSource.BLOCKS, 4F, 0.6F);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, d.core.getX() + 0.5, d.core.getY() + 1.1, d.core.getZ() + 0.5, 20, 0.4, 0.5, 0.4, 0.02);
            }
            if (--d.critical == 0) {
                Endgame.lose(level, d);
                return;
            }
        }
        if (level.getGameTime() % 20 == 0) {
            if (d.state == State.IDLE) d.noise = Math.max(0, d.noise - 5);
            if (d.ambushCooldown > 0) d.ambushCooldown--;
            Power.tick();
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
            // no core is no way out: from the second night on zombies hunt the players instead
            long now = level.getDayTime() % 24000L;
            if (today >= 2 && now >= 13000 && now < 18000 && d.lastWaveDay != today) {
                d.lastWaveDay = today;
                d.setDirty();
                for (ServerPlayer p : players) if (p.level() == level && !p.isSpectator()) spawnRunnersAround(level, p.blockPosition(), Math.min(16, 4 + today * 2), campTier(today));
                say(level, Component.translatable("msg.deadhorizon.hunted").withStyle(ChatFormatting.RED));
            }
            return;
        }
        if (d.ramp < 0) {
            d.ramp = day(level);
            d.setDirty();
        }
        long hour = level.getDayTime() % 24000L;
        if (hour > 200 && hour < 11000 && d.omenDay != day(level)) {
            d.omenDay = day(level);
            d.setDirty();
            int o = omen(d, d.omenDay);
            if (o > 0) say(level, Component.translatable("msg.deadhorizon.omen" + o).withStyle(o == 1 ? ChatFormatting.DARK_RED : ChatFormatting.GOLD));
        }
        if (d.state != State.IDLE && level.getGameTime() % 200 == 0) d.weak = d.nightNo >= 8 ? weakest(level, d) : null;
        Radio.tick(level, d);
        CoreLife.tick(level, d);
        switch (d.state) {
            case IDLE -> {
                int day = day(level);
                long time = level.getDayTime() % 24000L;
                if (time >= 13000 && time < 21000 && waveDue(d, day)) {
                    d.lastWaveDay = day;
                    night(level, day);
                }
            }
            case WARNING -> {
                if (d.timer % 100 == 0 && d.round <= 1) siren(level, d.core);
                if (--d.timer <= 0) {
                    d.state = State.SPAWNING;
                    d.timer = 0;
                    if (d.endless) {
                        for (ServerPlayer p : players) {
                            p.playNotifySound(ModSounds.get("round.start"), SoundSource.HOSTILE, 0.9F, d.round == BOSS_ROUND ? 0.75F : 1F);
                            Net.to(p, new Net.Round(d.round, d.toSpawn + (d.bossPending ? 1 : 0), d.bossPending));
                        }
                    } else say(level, Component.translatable("msg.deadhorizon.wave_start", d.toSpawn).withStyle(ChatFormatting.RED));
                }
            }
            case SPAWNING -> {
                d.timer++;
                if (d.timer % (d.endless ? 20 : 40) == 0) {
                    int room = Math.min(6, room(d) - alive);
                    if (d.endless && d.nightNo >= Brood.SQUAD && !d.bossPending && room >= 5 && d.toSpawn >= 5 && d.timer % 120 == 0) {
                        int n = Brood.squad(level, d);
                        d.toSpawn -= n;
                        alive += n;
                        room = 0;
                    }
                    for (int i = 0; i < room && (d.toSpawn > 0 || d.bossPending); i++) {
                        ZombieType type = d.bossPending ? ZombieType.values()[d.bossType] : omen(d, d.nightNo) == 3 && level.random.nextInt(10) < 6 ? odd(level, d.waveTier) : pick(level, d.waveTier);
                        boolean lead = d.bossPending && !type.boss();
                        HordeZombie z = spawnWave(level, d, type);
                        if (z == null) break;
                        if (!d.bossPending) z.maybeGraft(d.nightNo + (d.coreLevel >= 7 ? 12 : 0));
                        if (lead) z.crown(Component.translatable("msg.deadhorizon.leader", Component.translatable("entity.deadhorizon." + type.id)));
                        if (d.bossPending) {
                            d.bossPending = d.twin >= 0;
                            if (d.twin >= 0) d.bossType = d.twin;
                            d.twin = -1;
                        } else d.toSpawn--;
                        alive++;
                    }
                }
                if (d.toSpawn <= 0 && !d.bossPending) d.state = State.CLEANUP;
                if (dawn(level, d)) return;
                if (!d.endless && d.timer > timeout(d)) finish(level, d, false);
            }
            case CLEANUP -> {
                d.timer++;
                if (d.timer % 40 == 0 && alive <= 5) {
                    for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), HordeZombie::isWave)) z.setGlowingTag(true);
                }
                if (dawn(level, d)) return;
                if (d.endless) {
                    if (d.rest > 0) return; // the sun is up, only the boss is left
                    // the next round does not wait for the last straggler, and never longer than 80 seconds
                    boolean leader = d.round % BOSS_ROUND == 0 && leaderAlive(level, d);
                    if (d.timer % 20 == 0 && (alive <= 2 + d.round / 2 && !leader || d.timer > (leader ? 2800 : 1600))) next(level, d);
                    return;
                }
                if (alive == 0 && d.timer % 40 == 0) finish(level, d, true);
                else if (d.timer > timeout(d)) finish(level, d, false);
            }
        }
    }

    public static void start(ServerLevel level, int night, double share, @javax.annotation.Nullable ZombieType boss) {
        WorldData d = WorldData.get(level);
        if (d.core == null || d.state != State.IDLE) return;
        int players = Math.max(1, level.getServer().getPlayerList().getPlayerCount());
        d.state = State.WARNING;
        d.endless = false;
        d.round = 0;
        d.rest = 0;
        d.timer = 600;
        d.waveTier = campTier(night);
        d.toSpawn = (int) Math.round(nightSize(night) * share * d.sizeFactor() * (1 + Config.PLAYER_SCALE.get() * (players - 1)));
        d.bossPending = boss != null;
        d.bossType = boss == null ? 0 : boss.ordinal();
        d.criticals = 0;
        d.warned = 100;
        hold(level, d, true);
        d.angle = level.random.nextDouble() * Math.PI * 2;
        d.noise = 0;
        d.setDirty();
        Component dir = Component.translatable("dir.deadhorizon." + compass(d.angle));
        say(level, (boss == null ? Component.translatable("msg.deadhorizon.warn_wave", dir)
                : Component.translatable(boss == ZombieType.OMEGA ? "msg.deadhorizon.warn_final" : "msg.deadhorizon.warn_boss", Component.translatable("entity.deadhorizon." + boss.id), dir)).withStyle(ChatFormatting.GOLD));
    }

    /** From dusk to dawn: one round after another, the strongest in the fifth. */
    public static void night(ServerLevel level, int night) {
        start(level, night, 1, null);
        WorldData d = WorldData.get(level);
        if (d.state != State.WARNING) return;
        d.endless = true;
        d.tonight = 0;
        d.round = 1;
        d.timer = 400;
        d.nightNo = night;
        d.twin = -1;
        d.angle = Brood.angle(level, d);
        Brood.announce(level, d, night);
        d.toSpawn = roundSize(d, night, 1, level.getServer().getPlayerList().getPlayerCount());
        d.setDirty();
    }

    private static void next(ServerLevel level, WorldData d) {
        int players = level.getServer().getPlayerList().getPlayerCount(), night = Math.max(1, d.nightNo);
        CoreLife.survived(level, d, d.round);
        d.round++;
        d.state = State.WARNING;
        d.timer = night < 4 ? 300 : 180; // time to breathe and reload
        d.angle = level.random.nextInt(3) == 0 ? d.angle : Brood.angle(level, d); // often from another side
        d.toSpawn = roundSize(d, night, d.round, players);
        d.bossPending = d.round % BOSS_ROUND == 0;
        ZombieType real = d.round == BOSS_ROUND ? bossFor(d, night) : null;
        ZombieType leader = real != null ? real : night < 4 ? ZombieType.ARMORED : night < 12 || level.random.nextBoolean() ? ZombieType.SMASHER : ZombieType.MAGMA_BRUTE;
        d.bossType = d.bossPending ? leader.ordinal() : 0;
        d.twin = d.round == BOSS_ROUND && night >= Brood.TWINS && night % 5 == 0 ? Brood.second(level, leader).ordinal() : -1;
        if (d.twin >= 0 && real == null) d.bossType = Brood.second(level, ZombieType.values()[d.twin]).ordinal();
        drop(level, d.core, new ItemStack(DeadHorizon.SCRAP.get(), 3 + d.round * 2));
        drop(level, d.core, new ItemStack(DeadHorizon.AMMO_9MM.get(), 30 + d.round * 6));
        if (d.waveTier >= 2) drop(level, d.core, new ItemStack(DeadHorizon.AMMO_556.get(), 20 + d.round * 6));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(ModSounds.get("round.clear"), SoundSource.PLAYERS, 0.7F, 1F);
        say(level, (d.bossPending ? Component.translatable("msg.deadhorizon.round_boss", d.round, Component.translatable("entity.deadhorizon." + leader.id)) : Component.translatable("msg.deadhorizon.round_next", d.round - 1, d.round)).withStyle(d.bossPending ? ChatFormatting.DARK_RED : ChatFormatting.GOLD));
        d.setDirty();
    }

    /** For tests: straight to a later round of the running night. */
    static void skip(ServerLevel level, int round) {
        WorldData d = WorldData.get(level);
        if (!d.endless) return;
        d.round = round - 1;
        next(level, d);
        d.timer = 40;
    }

    private static boolean leaderAlive(ServerLevel level, WorldData d) {
        return !level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), z -> z.isWave() && z.isAlive() && (z.kind.boss() || z.elite())).isEmpty();
    }

    /** Sunrise burns whoever is left. A real boss may finish its fight first. */
    private static boolean dawn(ServerLevel level, WorldData d) {
        if (!d.endless) return false;
        long time = level.getDayTime() % 24000L;
        boolean light = time >= DAWN || time < 12500;
        if (!light) return false;
        List<HordeZombie> rest = level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), z -> z.isWave() && z.isAlive());
        if (rest.stream().anyMatch(z -> z.kind.boss())) {
            if (++d.rest < 20 * 60 * 5) {
                d.toSpawn = 0;
                return false;
            }
        }
        int done = d.round - (d.toSpawn > 0 || alive > 6 ? 1 : 0), tier = d.waveTier;
        for (HordeZombie z : rest) {
            level.sendParticles(ParticleTypes.FLAME, z.getX(), z.getY() + 1, z.getZ(), 14, 0.3, 0.7, 0.3, 0.03);
            z.discard();
        }
        CoreLife.survived(level, d, done);
        CoreLife.morning(level, d);
        Brood.learn(d);
        BlockPos core = d.core;
        finish(level, d, false);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(ModSounds.get("round.clear"), SoundSource.PLAYERS, 1F, 0.8F);
        say(level, Component.translatable("msg.deadhorizon.dawn", done, nextWave(level, d)).withStyle(ChatFormatting.GREEN));
        drop(level, core, new ItemStack(DeadHorizon.SCRAP.get(), 10 + done * 6));
        drop(level, core, new ItemStack(DeadHorizon.PARTS.get(), 1 + done + tier));
        drop(level, core, new ItemStack(Items.GUNPOWDER, 3 + done * 2));
        if (done >= 3) drop(level, core, LootShare.randomGun(level.random, tier, done / 2));
        if (done >= 5) for (ItemStack s : LootShare.treasure(level.random, tier, 1 + (done - 4))) drop(level, core, s);
        return true;
    }

    private static int timeout(WorldData d) {
        return d.bossType > 0 ? WAVE_TIMEOUT * 2 : WAVE_TIMEOUT;
    }

    static String compass(double angle) {
        double dx = Math.cos(angle), dz = Math.sin(angle);
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
    }

    private static ZombieType pick(ServerLevel level, int tier) {
        return level.random.nextDouble() < MUTANTS[tier - 1] ? odd(level, tier) : common(level, tier);
    }

    private static ZombieType odd(ServerLevel level, int tier) {
        {
            ZombieType[] fresh = {ZombieType.THIEF, ZombieType.SPLITTER, ZombieType.SHIELDER, ZombieType.CRAWLER, ZombieType.WATCHER};
            if (level.random.nextInt(100) < (tier == 1 ? 25 : 42)) return fresh[level.random.nextInt(tier == 1 ? 2 : tier == 2 ? 4 : 5)];
            ZombieType[] m = tier >= 3
                    ? new ZombieType[]{ZombieType.SCREAMER, ZombieType.SPITTER, ZombieType.LEAPER, ZombieType.BOMBER, ZombieType.SMASHER, ZombieType.TOXIC, ZombieType.HEALER, ZombieType.DIGGER, ZombieType.STALKER, tier >= 4 ? ZombieType.MAGMA_BRUTE : ZombieType.DIGGER}
                    : new ZombieType[]{ZombieType.SCREAMER, ZombieType.SPITTER, ZombieType.LEAPER, ZombieType.BOMBER, ZombieType.TOXIC, ZombieType.HEALER, ZombieType.DIGGER};
            return m[level.random.nextInt(m.length)];
        }
    }

    private static ZombieType common(ServerLevel level, int tier) {
        int r = level.random.nextInt(100);
        if (tier >= 4 && r < 12) return r < 7 ? ZombieType.CHARRED : ZombieType.VOIDLING;
        if (r > 92) return ZombieType.FROZEN;
        if (tier >= 3 && r < 20) return ZombieType.ARMORED;
        if (tier >= 2 && r < 55) return ZombieType.SWARMER;
        return r < 80 ? ZombieType.RUNNER : ZombieType.WALKER;
    }

    @javax.annotation.Nullable
    private static HordeZombie spawnWave(ServerLevel level, WorldData d, ZombieType type) {
        double side = d.angle;
        if (d.nightNo >= 7 && !d.bossPending) d.angle += level.random.nextInt(d.nightNo < 15 ? 2 : 3) * Math.PI * 2 / (d.nightNo < 15 ? 2 : 3); // not all from one side
        BlockPos p = ring(level, d);
        d.angle = side;
        return p == null ? null : spawn(level, type, p, d.waveTier, true);
    }

    /** A place outside the base on the side the wave comes from. */
    @javax.annotation.Nullable
    static BlockPos ring(ServerLevel level, WorldData d) {
        if (d.core == null) return null;
        double inner = Math.max(42, CoreBlock.radius(d.coreLevel) + 10);
        for (int attempt = 0; attempt < 12; attempt++) {
            double a = d.angle + (level.random.nextDouble() - 0.5) * (attempt < 8 ? 0.9 : 3);
            double r = inner + level.random.nextDouble() * 12;
            BlockPos p = BlockPos.containing(d.core.getX() + Math.cos(a) * r, d.core.getY(), d.core.getZ() + Math.sin(a) * r);
            if (!level.isLoaded(p)) continue;
            p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (!level.getFluidState(p.below()).isEmpty() && attempt < 11) continue;
            return p;
        }
        return null;
    }

    /** Keeps the base loaded during a wave, so running away does not save it. */
    private static void hold(ServerLevel level, WorldData d, boolean on) {
        if (d.core == null || d.forced == on) return;
        d.forced = on;
        int r = (Math.max(42, CoreBlock.radius(d.coreLevel) + 10) + 12) / 16 + 1, cx = d.core.getX() >> 4, cz = d.core.getZ() >> 4;
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) level.setChunkForced(x, z, on);
    }

    public static void onBossDeath(ServerLevel level, HordeZombie z) {
        WorldData d = WorldData.get(level);
        say(level, Component.translatable("msg.deadhorizon.boss_dead", z.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (d.over || !z.isWave()) return;
        int n = z.kind.ordinal() - ZombieType.BUTCHER.ordinal();
        d.bosses |= 1 << n;
        if (n == 5) {
            if (!d.won) Endgame.win(level, d);
        } else if (!d.won && (d.bosses & 31) == 31 && d.finalDay == 0) {
            d.finalDay = day(level) + 2;
            say(level, Component.translatable("msg.deadhorizon.final", d.finalDay).withStyle(ChatFormatting.DARK_RED));
        }
        d.setDirty();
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
            BlockPos p = floor(level, BlockPos.containing(center.getX() + Math.cos(a) * r, center.getY(), center.getZ() + Math.sin(a) * r));
            boolean wave = WorldData.get(level).state != State.IDLE && DeadHorizon.isOverworld(level);
            spawn(level, level.dimension() == net.minecraft.world.level.Level.NETHER ? ZombieType.CHARRED : level.dimension() == net.minecraft.world.level.Level.END ? ZombieType.VOIDLING : ZombieType.RUNNER, p, tier, wave);
        }
    }

    public static void onWaveKill(ServerLevel level, HordeZombie z) {
        if (alive > 0) alive--;
        WorldData d = WorldData.get(level);
        if (!d.endless) return;
        Brood.fallen(d, z);
        d.tonight++;
        CoreLife.slain(level, d);
    }

    private static void finish(ServerLevel level, WorldData d, boolean won) {
        hold(level, d, false);
        d.critical = 0;
        if (d.coreHp <= 0) d.coreHp = 1;
        d.criticals = 0;
        if (!won && d.core != null) { // the night is over for whoever is still wandering outside
            level.getEntitiesOfClass(HordeZombie.class, new AABB(d.core).inflate(128), HordeZombie::isWave).forEach(HordeZombie::discard);
            if ((d.bosses & 31) == 31 && !d.won) d.finalDay = day(level) + 1;
        }
        d.state = State.IDLE;
        d.endless = false;
        d.round = 0;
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
        while (!isWaveNight(d, next)) next++;
        return next;
    }

    private static void drop(ServerLevel level, BlockPos p, ItemStack s) {
        level.addFreshEntity(new ItemEntity(level, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, s));
    }

    public static void cancel(ServerLevel level) {
        WorldData d = WorldData.get(level);
        hold(level, d, false);
        d.critical = 0;
        d.state = State.IDLE;
        d.endless = false;
        d.round = 0;
        d.toSpawn = 0;
        d.timer = 0;
        d.bossPending = false;
    }

    // ---------------------------------------------------------------- core and noise

    public static void damageCore(ServerLevel level, int amount) {
        WorldData d = WorldData.get(level);
        if (d.core == null || d.over || d.critical > 0) return;
        if (d.shieldUntil > level.getGameTime()) {
            if (level.random.nextInt(4) == 0) level.playSound(null, d.core, ModSounds.get("armor.spark"), SoundSource.BLOCKS, 0.8F, 1.4F);
            return;
        }
        d.coreHp -= CoreLife.soften(d, amount);
        d.setDirty();
        int share = d.coreHp * 100 / CoreBlock.hp(d.coreLevel);
        for (int mark : new int[]{100, 75, 50, 25}) {
            if (d.warned < mark || share >= mark || d.coreHp <= 0) continue;
            d.warned = mark - 1;
            Component c = Component.translatable(mark == 100 ? "msg.deadhorizon.core_attack" : "msg.deadhorizon.core_low", mark).withStyle(mark > 50 ? ChatFormatting.GOLD : ChatFormatting.RED);
            say(level, c);
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(ModSounds.get("core.hit"), SoundSource.PLAYERS, 1F, 0.7F);
        }
        BlockPos p = d.core;
        if (d.coreHp > 0) {
            if (level.random.nextInt(4) == 0) level.playSound(null, p, ModSounds.get("core.hit"), SoundSource.BLOCKS, 1.5F, 1F);
            return;
        }
        d.coreHp = 0;
        if (d.criticals >= 2) {
            Endgame.lose(level, d);
            return;
        }
        d.criticals++;
        d.critical = 600;
        siren(level, p);
        say(level, Component.translatable("msg.deadhorizon.critical", CoreBlock.RESCUE).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    public static List<Cost> upgradeCost(int to) {
        return switch (to) {
            case 2 -> Cost.of(Items.COBBLESTONE, 200, DeadHorizon.SCRAP.get(), 80);
            case 3 -> Cost.of(DeadHorizon.STEEL.get(), 100, DeadHorizon.PARTS.get(), 20, DeadHorizon.EMBER_SHARD.get(), 12);
            case 4 -> Cost.of(DeadHorizon.STEEL.get(), 160, DeadHorizon.MICROCHIP.get(), 6, DeadHorizon.EMBER_CORE.get(), 1);
            case 6 -> Cost.of(DeadHorizon.STEEL.get(), 320, DeadHorizon.MICROCHIP.get(), 16, DeadHorizon.CRYSTAL.get(), 20);
            case 7 -> Cost.of(DeadHorizon.STEEL.get(), 400, DeadHorizon.MICROCHIP.get(), 20, DeadHorizon.CRYSTAL.get(), 40);
            case 8 -> Cost.of(DeadHorizon.STEEL.get(), 500, DeadHorizon.GENE_CORE.get(), 2, DeadHorizon.CRYSTAL.get(), 70);
            case 9 -> Cost.of(DeadHorizon.STEEL.get(), 600, DeadHorizon.MICROCHIP.get(), 30, DeadHorizon.CRYSTAL.get(), 100);
            case 10 -> Cost.of(DeadHorizon.STEEL.get(), 800, DeadHorizon.GENE_CORE.get(), 4, DeadHorizon.CRYSTAL.get(), 160);
            default -> Cost.of(DeadHorizon.STEEL.get(), 280, DeadHorizon.MICROCHIP.get(), 14, DeadHorizon.VOID_CORE.get(), 1);
        };
    }

    /** action 0 = upgrade, 1 = repair */
    public static void coreAction(ServerPlayer p, int action) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        if (d.core == null || !DeadHorizon.isOverworld(level) || d.over || p.isSpectator() || p.blockPosition().distSqr(d.core) > 64) return;
        if (action == 2) {
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> net.minecraft.world.inventory.ChestMenu.sixRows(id, inv, d.storage),
                    Component.translatable("gui.deadhorizon.storage")));
            return;
        }
        if (d.critical > 0) {
            List<Cost> price = Cost.of(DeadHorizon.SCRAP.get(), CoreBlock.RESCUE);
            if (action != 1) return;
            if (!Cost.pay(p, price)) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(price)), true);
                return;
            }
            d.critical = 0;
            d.coreHp = CoreBlock.hp(d.coreLevel) * 15 / 100;
            d.warned = 24;
            d.stat(p, "saves", 1);
            say(level, Component.translatable("msg.deadhorizon.saved", p.getGameProfile().getName()).withStyle(ChatFormatting.GREEN));
            level.playSound(null, d.core, ModSounds.get("core.level"), SoundSource.BLOCKS, 1.5F, 1F);
        } else if (action == 0 && d.coreLevel < CoreBlock.MAX && d.state == State.IDLE) {
            int to = d.coreLevel + 1;
            if (!p.getAbilities().instabuild && !CoreLife.trial(p, d, to)) {
                p.displayClientMessage(Component.translatable("trial.deadhorizon." + to), true);
                return;
            }
            List<Cost> price = new java.util.ArrayList<>(upgradeCost(to));
            if (to == 4) price.addAll(Cost.of(DeadHorizon.GENE_CORE.get(), 1)); // the heart of a boss
            if (!Cost.pay(p, price)) return;
            d.coreLevel++;
            d.coreHp = CoreBlock.hp(d.coreLevel);
            level.playSound(null, d.core, ModSounds.get("core.level"), SoundSource.BLOCKS, 1F, 1F);
        } else if (action == 1 && d.coreHp < CoreBlock.hp(d.coreLevel)) {
            if (!Cost.pay(p, Cost.of(DeadHorizon.SCRAP.get(), 5))) return;
            d.coreHp = Math.min(CoreBlock.hp(d.coreLevel), d.coreHp + 300);
            level.playSound(null, d.core, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.3F);
        }
        d.setDirty();
        p.inventoryMenu.broadcastChanges();
        Net.sendState(p);
        Net.sendCore(p);
    }

    public static void addNoise(ServerLevel level, BlockPos at, double points) {
        WorldData d = WorldData.get(level);
        if (d.story.mode != 1 || d.over || d.state != State.IDLE || d.ambushCooldown > 0 || !DeadHorizon.isOverworld(level)) return;
        d.noise += points;
        if (d.noise < 1000) return;
        d.noise = 0;
        d.ambushCooldown = 600;
        int tier = Math.max(campTier(day(level)), areaTier(level, at));
        if (d.core != null && d.core.distSqr(at) < 96 * 96) {
            start(level, day(level), 0.5, null);
        } else {
            say(level, Component.translatable("msg.deadhorizon.ambush").withStyle(ChatFormatting.RED));
            siren(level, at);
            spawnRunnersAround(level, at, Math.min(16, BASE[tier - 1] / 4), tier);
        }
    }

    private static void siren(ServerLevel level, BlockPos p) {
        level.playSound(null, p, ModSounds.get("siren"), SoundSource.HOSTILE, 8F, 1F);
    }

    static void say(ServerLevel level, Component c) {
        level.getServer().getPlayerList().broadcastSystemMessage(c, false);
    }
}
