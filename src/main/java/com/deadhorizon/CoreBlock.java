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
    private static final int[] HP = {1500, 3000, 6000, 10500, 15000, 20000, 27000, 35000, 45000, 60000};
    /** The highest level that can be reached in this version. */
    public static final int MAX = 10;
    private static final int[] RADIUS = {24, 32, 40, 48, 64, 70, 76, 82, 88, 96};
    private static final int[] TURRETS = {3, 6, 10, 14, 20, 24, 28, 32, 36, 40};

    /** Scrap needed to save a core at 0 health. */
    public static final int RESCUE = 20;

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
        return Math.max(1, Math.min(HP.length, level)) - 1;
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
            int ground = s.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ctx.getClickedPos().getX(), ctx.getClickedPos().getZ());
            if (WorldData.get(s).over || Math.abs(ctx.getClickedPos().getY() - ground) > 6) {
                if (ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.translatable("msg.deadhorizon.core_ground"), true);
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
            d.coreHp = d.coreHp <= 0 ? hp(d.coreLevel) : Math.min(d.coreHp, hp(d.coreLevel));
            d.setDirty();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel s && !next.is(this)) {
            WorldData d = WorldData.get(s);
            if (pos.equals(d.core)) {
                WaveManager.cancel(s);
                d.core = null;
                d.setDirty();
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    /** The core cannot be picked up while a wave is on. */
    @Override
    @SuppressWarnings("deprecation")
    public float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        boolean wave = level instanceof ServerLevel s ? WorldData.get(s).state != WaveManager.State.IDLE : ClientState.current != null && ClientState.current.phase() != 0;
        return wave ? 0F : Math.min(0.01F, super.getDestroyProgress(state, player, level, pos));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).is(DeadHorizon.WRENCH.get())) {
            if (player instanceof net.minecraft.server.level.ServerPlayer p) WaveManager.coreAction(p, 1);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openCore());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
