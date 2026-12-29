package com.deadhorizon;

import com.deadhorizon.client.ClientHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;

/** The heart of the base. Its level and health live in {@link WorldData}. */
public class CoreBlock extends Block {
    private static final int[] HP = {500, 1000, 2000, 3500, 5000};
    private static final int[] RADIUS = {24, 32, 40, 48, 64};
    private static final int[] TURRETS = {3, 6, 10, 14, 20};

    public CoreBlock(BlockBehaviour.Properties props) {
        super(props.lightLevel(s -> 12));
    }

    public static int hp(int level) {
        return HP[clamp(level)];
    }

    public static int radius(int level) {
        return RADIUS[clamp(level)];
    }

    public static int turrets(int level) {
        return TURRETS[clamp(level)];
    }

    private static int clamp(int level) {
        return Math.max(1, Math.min(5, level)) - 1;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof ServerLevel s) {
            boolean taken = WorldData.get(s).core != null;
            if (taken || !DeadHorizon.isOverworld(s)) {
                if (ctx.getPlayer() != null)
                    ctx.getPlayer().displayClientMessage(Component.translatable(taken ? "msg.deadhorizon.core_exists" : "msg.deadhorizon.core_overworld"), true);
                return null;
            }
        }
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel s && !old.is(this)) {
            WorldData d = WorldData.get(s);
            if (d.core != null && !d.core.equals(pos)) return;
            d.core = pos.immutable();
            d.coreHp = hp(d.coreLevel);
            d.setDirty();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel s && !next.is(this)) {
            WorldData d = WorldData.get(s);
            if (pos.equals(d.core)) {
                d.core = null;
                WaveManager.cancel(s);
                d.setDirty();
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openCore());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
