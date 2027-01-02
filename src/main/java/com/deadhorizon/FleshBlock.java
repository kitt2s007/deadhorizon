package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** What the horde builds its bridges from. Gone with the morning, and what was there before comes back. */
public class FleshBlock extends Block {
    /** 0 air, 1 water, 2 lava was here before. */
    public static final IntegerProperty WAS = IntegerProperty.create("was", 0, 2);
    static int count;

    public FleshBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(WAS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WAS);
    }

    @Override
    public void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moving) {
        level.scheduleTick(p, this, 100 + level.random.nextInt(80));
    }

    @Override
    public void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        long time = level.getServer().overworld().getDayTime() % 24000L;
        WorldData d = WorldData.get(level);
        if (d.state != WaveManager.State.IDLE && (time > 12500 && time < 23000)) {
            level.scheduleTick(p, this, 100 + r.nextInt(80));
            return;
        }
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, p, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 0.5F, 0.6F);
        back(s, level, p);
    }

    private static void back(BlockState s, Level level, BlockPos p) {
        level.setBlock(p, (s.getValue(WAS) == 1 ? Blocks.WATER : s.getValue(WAS) == 2 ? Blocks.LAVA : Blocks.AIR).defaultBlockState(), 3);
    }

    @Override
    public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean moving) {
        super.onRemove(s, level, p, next, moving);
        if (!level.isClientSide && !next.is(this)) {
            count = Math.max(0, count - 1);
            if (next.isAir() && s.getValue(WAS) > 0) back(s, level, p);
        }
    }
}
