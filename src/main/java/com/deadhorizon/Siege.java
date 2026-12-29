package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/** Damage to walls, turrets, the core and ordinary blocks in the way. */
public final class Siege {
    private Siege() {}

    public static void attackAhead(HordeZombie z, ServerLevel level) {
        WorldData data = WorldData.get(level);
        BlockPos core = data.core;
        if (z.isWave() && core != null && z.blockPosition().distSqr(core) <= 6.5) {
            z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            WaveManager.damageCore(level, z.kind == ZombieType.SMASHER || z.kind == ZombieType.BUTCHER ? 15 : 2);
            return;
        }
        BlockPos goal = z.goalPos();
        // a zombie that reached the end of its path in front of a wall no longer pushes against it
        if (goal == null || !(z.horizontalCollision || z.getNavigation().isDone())) return;
        Direction dir = z.directionTo(goal);
        BlockPos feet = z.blockPosition().relative(dir);
        for (int dy = 1; dy >= 0; dy--) {
            if (hitBlock(z, level, feet.above(dy))) {
                z.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                return;
            }
        }
    }

    private static boolean hitBlock(HordeZombie z, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) return false;
        boolean heavy = z.kind == ZombieType.SMASHER || z.kind == ZombieType.BUTCHER;
        if (state.getBlock() instanceof Sturdy s) {
            if (z.tier() < s.requiredTier() && !heavy) return false;
            damage(level, pos, state, s, z.kind.wallDamage);
            return true;
        }
        if (state.is(DeadHorizon.CORE.get())) return false;
        WorldData data = WorldData.get(level);
        boolean door = state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.WOODEN_FENCES);
        boolean inBase = data.core != null && data.core.distSqr(pos) < sq(CoreBlock.radius(data.coreLevel) + 4);
        if (!Config.BREAK_BLOCKS.get() || (!inBase && !door)) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || level.getBlockEntity(pos) != null) return false;
        float limit = door ? 5F : switch (z.tier()) {
            case 1 -> -1F;
            case 2 -> 2.0F;
            case 3 -> 3.0F;
            default -> 5.5F;
        };
        if (hardness > limit) return false;
        level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(state));
        if (level.random.nextFloat() < 1F / (2F + hardness * 6F)) level.destroyBlock(pos, true, z);
        return true;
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
