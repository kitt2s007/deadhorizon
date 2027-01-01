package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TrapBlock extends Block {
    private static final VoxelShape SPIKES = Block.box(0, 0, 0, 16, 8, 16);
    private final boolean slows;

    public TrapBlock(boolean slows, BlockBehaviour.Properties props) {
        super(props);
        this.slows = slows;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return slows ? super.getShape(state, level, pos, ctx) : SPIKES;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof Bicycle || entity instanceof HordeZombie z && z.kind.giant()) return;
        if (slows) entity.makeStuckInBlock(state, new Vec3(0.5, 0.75, 0.5));
        if (level.isClientSide || entity instanceof Player) return;
        entity.hurt(level.damageSources().cactus(), slows ? 2F : 9F);
    }

    /** Our people walk around it. Zombies do not care, see HordeZombie. */
    @Override
    public net.minecraft.world.level.pathfinder.BlockPathTypes getBlockPathType(BlockState s, BlockGetter l, BlockPos p, @javax.annotation.Nullable net.minecraft.world.entity.Mob mob) {
        return net.minecraft.world.level.pathfinder.BlockPathTypes.DAMAGE_OTHER;
    }
}
