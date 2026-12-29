package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Wave zombies without a player in sight walk to the core. */
public class SiegeGoal extends Goal {
    private final HordeZombie mob;
    private int repath;

    public SiegeGoal(HordeZombie mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.isWave() && mob.getTarget() == null && WorldData.get((ServerLevel) mob.level()).core != null;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos core = WorldData.get((ServerLevel) mob.level()).core;
        if (core == null) return;
        Vec3 center = Vec3.atBottomCenterOf(core);
        if (mob.getNavigation().isDone() && mob.position().distanceTo(center) > 2.2) mob.getMoveControl().setWantedPosition(center.x, mob.getY(), center.z, 1.0);
        if (--repath > 0) return;
        repath = 20 + mob.getRandom().nextInt(20);
        Vec3 c = Vec3.atBottomCenterOf(core);
        double dist = mob.position().distanceTo(c);
        if (dist < 2.2) return;
        // Vanilla paths are limited by follow range, so far zombies walk in steps toward the core.
        Vec3 step = dist > 20 ? mob.position().add(c.subtract(mob.position()).normalize().scale(16)) : c;
        BlockPos p = BlockPos.containing(step);
        if (dist > 20) p = mob.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
        boolean ok = mob.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 1.0);
        if (!ok) mob.getMoveControl().setWantedPosition(c.x, mob.getY(), c.z, 1.0);
    }
}
