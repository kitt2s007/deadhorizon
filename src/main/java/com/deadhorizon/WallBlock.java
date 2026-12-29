package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class WallBlock extends Block implements Sturdy {
    public static final IntegerProperty CRACK = IntegerProperty.create("crack", 0, 3);

    public final int grade;
    private final int hp;
    private final int tierNeeded;

    public WallBlock(int grade, int hp, int tierNeeded, BlockBehaviour.Properties props) {
        super(props);
        this.grade = grade;
        this.hp = hp;
        this.tierNeeded = tierNeeded;
        registerDefaultState(stateDefinition.any().setValue(CRACK, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(CRACK);
    }

    @Override
    public int maxHp() {
        return hp;
    }

    @Override
    public int requiredTier() {
        return tierNeeded;
    }

    @Override
    public BlockState cracked(BlockState state, float lost) {
        return state.setValue(CRACK, Math.min(3, (int) (lost * 4)));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel s && !next.is(this)) WorldData.get(s).clearDamage(pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
