package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Now and then something golden runs past. Whoever is quick enough gets rich. */
public final class Golden {
    /** How long it stays. */
    static final int STAY = 20 * 55;
    private static int next = -1;

    private Golden() {}

    static void reset() {
        next = -1;
    }

    static void tick(ServerLevel level, List<ServerPlayer> players) {
        if (next < 0) next = 7000 + level.random.nextInt(8000);
        if (next > 0) {
            next--;
            return;
        }
        ServerPlayer p = null;
        for (ServerPlayer o : players) if (o.level() == level && o.isAlive() && !o.isSpectator() && !o.isCreative() && !Downed.is(o) && level.canSeeSky(o.blockPosition().above()) && (p == null || level.random.nextBoolean())) p = o;
        next = p != null && appear(p) ? 9000 + level.random.nextInt(8000) : 300;
    }

    /** Somewhere in sight, not too near. */
    static boolean appear(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 30; i++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 15 + level.random.nextDouble() * 8;
            BlockPos q = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition().offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
            if (Math.abs(q.getY() - p.getY()) > 8 || !level.getFluidState(q.below()).isEmpty()) continue;
            WorldData d = WorldData.get(level);
            HordeZombie z = WaveManager.spawn(level, ZombieType.GOLDEN, q, Math.max(WaveManager.areaTier(level, q), Math.min(4, 1 + d.coreLevel / 3)), false);
            if (z == null) return false;
            z.setGlowingTag(true);
            z.setPersistenceRequired();
            for (ServerPlayer o : level.players()) if (o.distanceToSqr(z) < 70 * 70) {
                o.sendSystemMessage(Component.translatable("msg.deadhorizon.golden", STAY / 20).withStyle(ChatFormatting.GOLD));
                o.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1F, 1.5F);
                Net.to(o, new Net.Ping(z.getEyePosition().add(0, 0.6, 0), 2, "gold"));
            }
            return true;
        }
        return false;
    }

    /** Runs from whoever is nearest, and gives up after a while. */
    static void live(HordeZombie z, ServerLevel level) {
        int left = STAY - z.tickCount;
        if (z.tickCount % 20 == 0) z.setCustomName(Component.translatable("entity.deadhorizon.golden_zombie").append(" " + Math.max(0, left / 20) + "s").withStyle(ChatFormatting.GOLD));
        if (z.tickCount % 4 == 0) level.sendParticles(ParticleTypes.WAX_ON, z.getX(), z.getY() + 1, z.getZ(), 2, 0.3, 0.6, 0.3, 0.5);
        if (z.tickCount % 50 == 0) level.playSound(null, z.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 1.3F);
        if (left > 0) return;
        level.sendParticles(ParticleTypes.POOF, z.getX(), z.getY() + 1, z.getZ(), 20, 0.3, 0.6, 0.3, 0.03);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(z) < 70 * 70) p.sendSystemMessage(Component.translatable("msg.deadhorizon.golden_gone").withStyle(ChatFormatting.GRAY));
        z.discard();
    }

    /** A little something falls out with every hit. */
    static void coin(HordeZombie z) {
        if (z.getRandom().nextInt(4) == 0) z.spawnAtLocation(new ItemStack(z.getRandom().nextBoolean() ? Items.GOLD_NUGGET : DeadHorizon.SCRAP.get(), 2 + z.getRandom().nextInt(4)));
    }

    static void loot(HordeZombie z, int tier) {
        var r = z.getRandom();
        z.spawnAtLocation(new ItemStack(Items.GOLD_INGOT, 6 + r.nextInt(6) + tier * 2));
        z.spawnAtLocation(new ItemStack(DeadHorizon.SILVER.get(), 4 + r.nextInt(4) + tier));
        z.spawnAtLocation(new ItemStack(DeadHorizon.STEEL.get(), 8 + tier * 6));
        z.spawnAtLocation(new ItemStack(DeadHorizon.PARTS.get(), 3 + tier * 2));
        z.spawnAtLocation(new ItemStack(DeadHorizon.MICROCHIP.get(), 1 + tier / 2));
        z.spawnAtLocation(new ItemStack(DeadHorizon.CRYSTAL.get(), 2 + tier * 2));
        z.spawnAtLocation(new ItemStack(Items.DIAMOND, 1 + tier));
        z.spawnAtLocation(LootShare.randomGun(r, tier, 3 + tier));
        if (r.nextInt(2) == 0) z.spawnAtLocation(new ItemStack(DeadHorizon.PERK_CHIP.get()));
        if (r.nextInt(3) == 0) z.spawnAtLocation(new ItemStack(DeadHorizon.MAP_PIECE.get()));
        if (r.nextInt(3) == 0) z.spawnAtLocation(new ItemStack(Items.GOLDEN_APPLE, 2));
        if (z.level() instanceof ServerLevel s) {
            Net.burst(s, z.position().add(0, 1, 0), 5, 0xFFD040, 3F);
            s.playSound(null, z.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.HOSTILE, 1.5F, 1.2F);
        }
    }

    static final class Flee extends Goal {
        private final HordeZombie z;

        Flee(HordeZombie z) {
            this.z = z;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (z.tickCount % 8 != 0 && !z.getNavigation().isDone()) return;
            Player p = z.level().getNearestPlayer(z, 40);
            if (p == null) return;
            double d = z.distanceTo(p);
            Vec3 to = DefaultRandomPos.getPosAway(z, 14, 6, p.position());
            if (to == null) to = DefaultRandomPos.getPos(z, 12, 6);
            // it likes to be chased: slower when nobody is near
            if (to != null) z.getNavigation().moveTo(to.x, to.y, to.z, d < 7 ? 1.2 : d < 16 ? 1.0 : 0.7);
        }
    }
}
