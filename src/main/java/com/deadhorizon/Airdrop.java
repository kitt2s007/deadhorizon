package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/** A crate that glides down in daylight, trails smoke and draws zombies. */
public final class Airdrop {
    private static FallingBlockEntity falling;

    private Airdrop() {}

    public static void reset() {
        falling = null;
    }

    public static void tick(ServerLevel level, WorldData d, List<ServerPlayer> players) {
        long now = level.getGameTime();
        if (d.nextDrop == 0) {
            d.nextDrop = now + 5000 + level.random.nextInt(9000);
            d.setDirty();
        }
        long time = level.getDayTime() % 24000L;
        if (falling == null && d.dropPos == null && now >= d.nextDrop && time > 500 && time < 10500 && !players.isEmpty()) {
            launch(level, d, players.get(level.random.nextInt(players.size())));
        }
        if (falling != null) {
            if (falling.isRemoved()) {
                land(level, d, falling.blockPosition());
                falling = null;
            } else {
                falling.setDeltaMovement(0, -0.22, 0);
                falling.hurtMarked = true;
                falling.time = 1;
                if (now % 2 == 0) smoke(level, falling.getX(), falling.getY() + 1, falling.getZ());
            }
        }
        if (d.dropPos != null && now % 6 == 0 && level.isLoaded(d.dropPos)) {
            if (level.getBlockState(d.dropPos).is(DeadHorizon.SUPPLY_CRATE.get())) smoke(level, d.dropPos.getX() + 0.5, d.dropPos.getY() + 1.1, d.dropPos.getZ() + 0.5);
            else {
                d.dropPos = null;
                d.setDirty();
            }
        }
    }

    private static void smoke(ServerLevel level, double x, double y, double z) {
        for (ServerPlayer p : level.players()) level.sendParticles(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x, y, z, 1, 0.1, 0.1, 0.1, 0.01);
    }

    /** A flare in the open sky asks for supplies, once per day. */
    static void signal(ServerLevel level, ServerPlayer p, double x, double z) {
        if (!DeadHorizon.isOverworld(level)) return;
        WorldData d = WorldData.get(level);
        int day = WaveManager.day(level);
        String no = d.over ? "flare_seen" : falling != null || d.dropPos != null ? "flare_busy" : d.flareDay == day ? "flare_today" : null;
        BlockPos at = no == null ? spot(level, x, z) : null;
        if (at == null) {
            p.sendSystemMessage(Component.translatable("msg.deadhorizon." + (no == null ? "flare_seen" : no)).withStyle(ChatFormatting.GRAY));
            return;
        }
        d.flareDay = day;
        send(level, d, at);
    }

    @javax.annotation.Nullable
    private static BlockPos spot(ServerLevel level, double x, double z) {
        for (int i = 0; i < 16; i++) {
            BlockPos p = BlockPos.containing(x + level.random.nextGaussian() * 7, 64, z + level.random.nextGaussian() * 7);
            if (!level.isLoaded(p)) continue;
            p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p);
            if (level.getFluidState(p.below()).isEmpty()) return p;
        }
        return null;
    }

    private static void send(ServerLevel level, WorldData d, BlockPos p) {
        BlockPos top = p.atY(Math.min(level.getMaxBuildHeight() - 2, p.getY() + 55));
        falling = FallingBlockEntity.fall(level, top, DeadHorizon.SUPPLY_CRATE.get().defaultBlockState());
        falling.dropItem = false;
        d.setDirty();
        for (ServerPlayer o : level.players()) {
            level.playSound(null, o.getX(), o.getY() + 20, o.getZ(), ModSounds.get("airdrop.plane"), SoundSource.AMBIENT, 6F, 1F);
            o.sendSystemMessage(Component.translatable("msg.deadhorizon.airdrop", (int) Math.sqrt(o.distanceToSqr(p.getX(), o.getY(), p.getZ())),
                    Component.translatable("dir.deadhorizon." + WaveManager.compass(Math.atan2(p.getZ() - o.getZ(), p.getX() - o.getX())))).withStyle(ChatFormatting.GREEN));
        }
    }

    public static boolean launch(ServerLevel level, WorldData d, ServerPlayer near) {
        for (int i = 0; i < 12; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 60 + level.random.nextDouble() * 45;
            BlockPos p = BlockPos.containing(near.getX() + Math.cos(a) * r, 64, near.getZ() + Math.sin(a) * r);
            if (!level.isLoaded(p)) continue;
            p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, p);
            if (!level.getFluidState(p.below()).isEmpty()) continue;
            d.nextDrop = level.getGameTime() + 24000 + level.random.nextInt(16000);
            send(level, d, p);
            return true;
        }
        d.nextDrop = level.getGameTime() + 400;
        return false;
    }

    private static void land(ServerLevel level, WorldData d, BlockPos at) {
        BlockPos crate = null;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -3, -1), at.offset(1, 2, 1))) if (level.getBlockState(q).is(DeadHorizon.SUPPLY_CRATE.get())) crate = q.immutable();
        if (crate == null) {
            crate = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, at);
            level.setBlock(crate, DeadHorizon.SUPPLY_CRATE.get().defaultBlockState(), 3);
        }
        d.dropPos = crate;
        d.setDirty();
        level.playSound(null, crate, ModSounds.get("airdrop.land"), SoundSource.BLOCKS, 4F, 1F);
        int tier = Math.max(WaveManager.campTier(WaveManager.day(level)), WaveManager.areaTier(level, crate));
        for (int i = 0; i < 5 + tier * 2; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 9 + level.random.nextDouble() * 9;
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(crate.getX() + Math.cos(a) * r, 64, crate.getZ() + Math.sin(a) * r));
            WaveManager.spawn(level, i % 4 == 3 ? ZombieType.RUNNER : ZombieType.WALKER, p, tier, false);
        }
    }
}
