package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Damage to walls, turrets, the core and ordinary blocks in the way. */
public final class Siege {
    private static final float[] DIG = {0.35F, 0.6F, 1F, 1.6F};

    private Siege() {}

    public static void attackAhead(HordeZombie z, ServerLevel level) {
        WorldData data = WorldData.get(level);
        BlockPos core = data.core;
        double reach = z.kind.giant() ? z.getBbWidth() / 2 + 2.5 : 2.6;
        if (z.isWave() && core != null && z.blockPosition().distSqr(core) <= reach * reach) {
            z.swing(InteractionHand.MAIN_HAND);
            WaveManager.damageCore(level, z.kind == ZombieType.OMEGA ? 60 : z.kind == ZombieType.COLOSSUS ? 35 : z.kind.heavy() ? 15 : 2);
            return;
        }
        if (z.kind.giant()) return; // plough() handles the rest
        BlockPos goal = z.goalPos();
        if (goal == null) return;
        double dx = goal.getX() + 0.5 - z.getX(), dz = goal.getZ() + 0.5 - z.getZ();
        int dy = goal.getY() - z.getBlockY();
        if (dx * dx + dz * dz < 9 && Math.abs(dy) >= 2) { // right above or below the goal: dig
            if (hitBlock(z, level, dy > 0 ? z.blockPosition().above(2) : z.blockPosition().below())) z.swing(InteractionHand.MAIN_HAND);
            return;
        }
        // a zombie that reached the end of its path in front of a wall no longer pushes against it
        if (!(z.horizontalCollision || z.getNavigation().isDone())) return;
        Direction dir = z.directionTo(goal);
        BlockPos feet = z.blockPosition().relative(dir);
        for (int up = 1; up >= 0; up--) {
            if (hitBlock(z, level, feet.above(up))) {
                z.swing(InteractionHand.MAIN_HAND);
                return;
            }
        }
    }

    private static boolean hitBlock(HordeZombie z, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) return false;
        if (state.getBlock() instanceof Sturdy s) {
            boolean weak = z.tier() < s.requiredTier() && !z.kind.heavy() && z.kind != ZombieType.DIGGER;
            if (!weak || level.random.nextInt(4) == 0) damage(level, pos, state, s, z.kind.wallDamage);
            return true;
        }
        if (state.is(DeadHorizon.CORE.get())) return false;
        WorldData data = WorldData.get(level);
        boolean door = state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.WOODEN_FENCES);
        boolean inBase = data.core != null && data.core.distSqr(pos) < sq(CoreBlock.radius(data.coreLevel) + 4);
        if (!Config.BREAK_BLOCKS.get() || (!inBase && !door)) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0) return false;
        // nothing is safe forever: harder blocks only take longer
        level.levelEvent(2001, pos, Block.getId(state));
        if (level.random.nextFloat() < DIG[z.tier() - 1] * (z.kind.heavy() ? 4F : z.kind == ZombieType.DIGGER ? 6F : 1F) / (2F + hardness * 4F)) level.destroyBlock(pos, true, z);
        return true;
    }

    /** Giants walk through houses, trees and walls. */
    public static void plough(HordeZombie z, ServerLevel level, Vec3 way) {
        AABB box = z.getBoundingBox().move(way.x * 0.9, 0, way.z * 0.9).inflate(0.4, 0, 0.4);
        int broken = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY + 0.6, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState st = level.getBlockState(p);
            if (st.isAir() || st.is(DeadHorizon.CORE.get()) || st.getDestroySpeed(level, p) < 0 || !st.getFluidState().isEmpty() && st.getCollisionShape(level, p).isEmpty()) continue;
            if (st.getBlock() instanceof Sturdy s) damage(level, p.immutable(), st, s, z.kind == ZombieType.OMEGA ? 160 : 70);
            else if (st.getDestroySpeed(level, p) < 40) {
                if (broken++ < 6) level.levelEvent(2001, p, Block.getId(st));
                if (level.getBlockEntity(p) != null) level.destroyBlock(p.immutable(), true);
                else level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            if (broken > 90) return;
        }
    }

    public static void damage(ServerLevel level, BlockPos pos, BlockState state, Sturdy s, int amount) {
        WorldData data = WorldData.get(level);
        int total = data.damageAt(pos) + amount;
        if (total >= s.maxHp()) {
            data.clearDamage(pos);
            level.destroyBlock(pos, false);
            return;
        }
        data.setDamage(pos, total);
        BlockState next = s.cracked(state, total / (float) s.maxHp());
        if (next != state) level.setBlock(pos, next, 2);
        level.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.5F, 0.8F + level.random.nextFloat() * 0.3F);
    }

    public static void blastWalls(ServerLevel level, BlockPos center, int radius, int amount) {
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius))) {
            BlockState st = level.getBlockState(p);
            if (st.getBlock() instanceof Sturdy s && p.distSqr(center) <= sq(radius)) damage(level, p.immutable(), st, s, amount);
        }
    }

    private static double sq(double v) {
        return v * v;
    }
}
