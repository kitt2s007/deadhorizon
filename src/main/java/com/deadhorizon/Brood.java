package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What the horde learns from the twentieth night on. More brains, not more bodies. */
final class Brood {
    static final int BRIDGE = 20, TUNNEL = 25, SQUAD = 30, MEMORY = 35, TWINS = 40, ENDLESS = 50;
    private static final int MOST = 220;

    private Brood() {}

    /** Health and damage keep growing; nothing ever stops them. */
    static double health(int night) {
        return night <= 20 ? 1 : 1 + (night - 20) * 0.035 + Math.max(0, night - ENDLESS) * 0.02;
    }

    static double damage(int night) {
        return night <= 20 ? 1 : 1 + (night - 20) * 0.014 + Math.max(0, night - ENDLESS) * 0.008;
    }

    private static boolean free(ServerLevel l, BlockPos p) {
        return l.getBlockState(p).getCollisionShape(l, p).isEmpty();
    }

    /** Puts one piece of flesh where nothing solid is. */
    private static boolean grow(ServerLevel l, BlockPos p, HordeZombie z) {
        BlockState s = l.getBlockState(p);
        if (FleshBlock.count >= MOST || !s.canBeReplaced() && !s.isAir() || p.getY() >= l.getMaxBuildHeight() - 2) return false;
        FluidState f = s.getFluidState();
        int was = f.is(Fluids.WATER) && f.isSource() ? 1 : f.is(Fluids.LAVA) && f.isSource() ? 2 : 0;
        l.setBlock(p, DeadHorizon.FLESH.get().defaultBlockState().setValue(FleshBlock.WAS, was), 3);
        FleshBlock.count++;
        l.playSound(null, p, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.HOSTILE, 0.9F, 0.6F);
        l.sendParticles(DeadHorizon.BLOOD.get(), p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.05);
        z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        return true;
    }

    /** Over pits and water straight ahead, and up where a wall stands. */
    static void bridge(HordeZombie z, ServerLevel l) {
        BlockPos goal = z.goalPos();
        if (goal == null || z.kind.giant() || z.kind.boss() || z.climbing() && !z.horizontalCollision) return;
        double dx = goal.getX() + 0.5 - z.getX(), dz = goal.getZ() + 0.5 - z.getZ();
        double far = dx * dx + dz * dz;
        if (far < 2.5 && goal.getY() <= z.getY() + 1.5 || far > 60 * 60) return;
        if (!z.onGround() && !z.isInWater() && !z.isInLava()) return;
        BlockPos feet = z.blockPosition();
        Direction dir = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.EAST : Direction.WEST : dz > 0 ? Direction.SOUTH : Direction.NORTH;
        BlockPos next = feet.relative(dir);
        if (free(l, next) && free(l, next.above())) {
            // a hole deeper than three blocks, water or lava in front
            boolean deep = true, wet = false;
            for (int i = 1; i <= 3; i++) {
                deep &= free(l, next.below(i));
                wet |= i == 1 && !l.getFluidState(next.below()).isEmpty();
            }
            if (!deep && !wet || !z.getNavigation().isDone() && !wet && far < 9) return;
            if (goal.getY() < feet.getY() - 3 && !wet && far < 64) return; // it wants to go down anyway
            if (grow(l, next.below(), z)) {
                z.getNavigation().stop();
                z.getMoveControl().setWantedPosition(next.getX() + 0.5, next.getY(), next.getZ() + 0.5, 1);
            }
            return;
        }
        if (!free(l, next.above()) || !free(l, next) && !free(l, next.above(2)) || !free(l, next)) {
            // a wall: stand on flesh, one block higher every time
            int h = 0;
            while (h < 14 && !free(l, next.above(h))) h++;
            if (h < 2 || h >= 14 || goal.getY() < feet.getY() - 1 && h > 9) return;
            if (!free(l, feet.above(2)) || !free(l, feet.above(1))) return;
            if (!grow(l, feet, z)) return;
            z.teleportTo(z.getX(), feet.getY() + 1, z.getZ());
            z.setDeltaMovement(dir.getStepX() * 0.12, 0.1, dir.getStepZ() * 0.12);
        }
    }

    // ---------------------------------------------------------------- under the walls

    /** Bare earth, sand and stone let them through; a built floor of hard blocks does not. */
    private static boolean soft(ServerLevel l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(net.minecraftforge.common.Tags.Blocks.GRAVEL) || s.is(net.minecraft.world.level.block.Blocks.DIRT_PATH) || s.is(net.minecraft.world.level.block.Blocks.FARMLAND) || s.is(BlockTags.TERRACOTTA);
    }

    private static boolean walled(ServerLevel l, BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ(), n = Math.max(1, Math.hypot(dx, dz));
        for (double q = 1; q < Math.min(12, n); q += 0.7) {
            BlockPos p = BlockPos.containing(from.getX() + 0.5 + dx / n * q, from.getY() + 1, from.getZ() + 0.5 + dz / n * q);
            if (!free(l, p)) return true;
        }
        return false;
    }

    /** Where it comes up again: past the wall, turrets first. */
    static BlockPos tunnel(HordeZombie z, ServerLevel l) {
        BlockPos from = z.blockPosition(), goal = null;
        WorldData d = WorldData.get(l);
        if (d.core == null || !soft(l, from.below())) return null;
        double best = 26 * 26;
        long now = l.getGameTime();
        for (var e : SentryBlockEntity.POSTS.entrySet()) if (now - e.getValue() < 100 && now >= e.getValue() && e.getKey().distSqr(from) < best) {
            best = e.getKey().distSqr(from);
            goal = e.getKey();
        }
        if (goal == null) {
            if (from.distSqr(d.core) > 34 * 34 || from.distSqr(d.core) < 49) return null;
            goal = d.core;
        }
        if (!walled(l, from, goal)) return null;
        for (int i = 0; i < 40; i++) {
            BlockPos q = goal.offset(l.random.nextInt(9) - 4, 0, l.random.nextInt(9) - 4);
            for (int dy = 3; dy >= -4; dy--) {
                BlockPos p = q.above(dy);
                if (free(l, p) && free(l, p.above()) && soft(l, p.below()) && p.distSqr(goal) > 2 && p.distSqr(goal) < from.distSqr(goal)) return p;
            }
        }
        return null;
    }

    static void dirt(ServerLevel l, Vec3 at, int n) {
        BlockPos p = BlockPos.containing(at.x, at.y - 0.3, at.z);
        for (int i = 0; i < 4 && l.getBlockState(p).isAir(); i++) p = p.below();
        BlockState s = l.getBlockState(p);
        if (!s.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, p.getY() + 1.1, at.z, n, 0.35, 0.1, 0.35, 0.1);
    }

    // ---------------------------------------------------------------- squads

    private static long warned;

    /** Shield in front, shooters behind it, a healer last. */
    static int squad(ServerLevel l, WorldData d) {
        BlockPos p = WaveManager.ring(l, d);
        if (p == null) return 0;
        ZombieType[] who = {ZombieType.SHIELDER, ZombieType.SHIELDER, ZombieType.SPITTER, ZombieType.SPITTER, ZombieType.HEALER};
        Vec3 in = Vec3.atCenterOf(d.core).subtract(Vec3.atCenterOf(p)).multiply(1, 0, 1).normalize(), side = new Vec3(-in.z, 0, in.x);
        int n = 0;
        for (int i = 0; i < who.length; i++) {
            Vec3 at = Vec3.atCenterOf(p).add(in.scale(i < 2 ? 3 : i < 4 ? 0 : -2)).add(side.scale(i == 4 ? 0 : i % 2 == 0 ? -1.1 : 1.1));
            BlockPos q = WaveManager.floor(l, BlockPos.containing(at));
            HordeZombie z = WaveManager.spawn(l, who[i], q, d.waveTier, true);
            if (z == null) continue;
            z.march();
            n++;
        }
        if (l.getGameTime() - warned > 2400 || l.getGameTime() < warned) {
            warned = l.getGameTime();
            WaveManager.say(l, Component.translatable("msg.deadhorizon.squad", Component.translatable("dir.deadhorizon." + WaveManager.compass(d.angle))).withStyle(ChatFormatting.GOLD));
        }
        return n;
    }

    // ---------------------------------------------------------------- memory

    static int side(WorldData d, Vec3 at) {
        double a = Math.atan2(at.z - d.core.getZ() - 0.5, at.x - d.core.getX() - 0.5);
        return Math.floorMod((int) Math.round(a / (Math.PI / 2)), 4);
    }

    static void fallen(WorldData d, HordeZombie z) {
        if (d.core != null) d.sides[side(d, z.position())]++;
    }

    /** Morning: remembers on which side most of them fell. */
    static void learn(WorldData d) {
        int best = 0, all = 0;
        for (int i = 0; i < 4; i++) {
            all += d.sides[i];
            if (d.sides[i] > d.sides[best]) best = i;
        }
        d.strong = all < 20 ? -1 : best;
        d.sides = new int[4];
    }

    static double angle(ServerLevel l, WorldData d) {
        if (d.nightNo < MEMORY || d.strong < 0) return l.random.nextDouble() * Math.PI * 2;
        int s = Math.floorMod(d.strong + 1 + l.random.nextInt(3), 4);
        return s * Math.PI / 2 + (l.random.nextDouble() - 0.5) * 1.2;
    }

    /** The night has something new in it. */
    static void announce(ServerLevel l, WorldData d, int night) {
        int k = night >= TWINS && night % 5 == 0 ? 5 : night >= MEMORY && d.strong >= 0 ? 4 : 0;
        for (int i = 0; i < 4; i++) if (d.taught <= i && night >= 20 + i * 5) {
            d.taught = i + 1;
            WaveManager.say(l, Component.translatable("msg.deadhorizon.learn" + i).withStyle(ChatFormatting.DARK_RED));
        }
        if (k == 4) WaveManager.say(l, Component.translatable("msg.deadhorizon.remember", Component.translatable("dir.deadhorizon." + WaveManager.compass(d.strong * Math.PI / 2))).withStyle(ChatFormatting.GOLD));
        if (k == 5) WaveManager.say(l, Component.translatable("msg.deadhorizon.twins").withStyle(ChatFormatting.DARK_RED));
        d.setDirty();
    }

    static ZombieType second(ServerLevel l, ZombieType first) {
        ZombieType[] all = {ZombieType.BUTCHER, ZombieType.BROODMOTHER, ZombieType.SIREN, ZombieType.PATIENT_ZERO};
        ZombieType t = all[l.random.nextInt(all.length)];
        return t == first ? all[(t == ZombieType.BUTCHER ? 1 : 0)] : t;
    }

    static boolean crowded(ServerLevel l, BlockPos p) {
        return !l.getEntitiesOfClass(HordeZombie.class, new AABB(p).inflate(1)).isEmpty();
    }
}
