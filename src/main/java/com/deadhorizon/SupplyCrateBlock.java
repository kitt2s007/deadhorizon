package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class SupplyCrateBlock extends FallingBlock {
    public SupplyCrateBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel s) {
            LootParams params = new LootParams.Builder(s).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).create(LootContextParamSets.CHEST);
            var items = s.getServer().getLootData().getLootTable(DeadHorizon.rl("chests/airdrop")).getRandomItems(params);
            level.removeBlock(pos, false);
            items.forEach(i -> popResource(level, pos, Arms.roll(i, s.random, 3)));
            s.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 25, 0.4, 0.4, 0.4, 0.03);
            level.playSound(null, pos, ModSounds.get("gun.reload_in"), SoundSource.BLOCKS, 1F, 0.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
