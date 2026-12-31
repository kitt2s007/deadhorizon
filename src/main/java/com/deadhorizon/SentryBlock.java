package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

public class SentryBlock extends BaseEntityBlock implements Sturdy {
    public enum Kind {
        GUN(24, 300, 0), FLAME(9, 400, 0), TESLA(15, 0, 30), LASER(34, 0, 60);

        public final int range, capacity, power;

        Kind(int range, int capacity, int power) {
            this.range = range;
            this.capacity = capacity;
            this.power = power;
        }
    }

    public final Kind kind;

    public SentryBlock(Kind kind, BlockBehaviour.Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public int maxHp() {
        return kind == Kind.GUN ? 200 : 350;
    }

    @Override
    public int requiredTier() {
        return 1;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            String error = null;
            if (d.core == null || d.core.distSqr(ctx.getClickedPos()) > Math.pow(CoreBlock.radius(d.coreLevel), 2)) error = "msg.deadhorizon.turret_radius";
            else if (d.turrets >= CoreBlock.turrets(d.coreLevel)) error = "msg.deadhorizon.turret_limit";
            if (error != null) {
                if (ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.translatable(error), true);
                return null;
            }
        }
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel s && !old.is(this)) {
            WorldData.get(s).turrets++;
            Gadgets.wire(s, kind.power);
            WorldData.get(s).setDirty();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel s && !next.is(this)) {
            WorldData d = WorldData.get(s);
            d.turrets = Math.max(0, d.turrets - 1);
            Gadgets.wire(s, -kind.power);
            d.clearDamage(pos);
            if (level.getBlockEntity(pos) instanceof SentryBlockEntity be && be.ammo > 0) {
                if (kind == Kind.GUN) for (int n = be.ammo; n > 0; n -= 64) popResource(level, pos, new ItemStack(DeadHorizon.AMMO_556.get(), Math.min(64, n)));
                else if (kind == Kind.FLAME && be.ammo >= 100) popResource(level, pos, new ItemStack(DeadHorizon.FUEL.get(), be.ammo / 100));
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).is(DeadHorizon.WRENCH.get())) return InteractionResult.PASS;
        if (level.getBlockEntity(pos) instanceof SentryBlockEntity be && !level.isClientSide) {
            if (kind.power > 0) {
                WorldData d = WorldData.get((ServerLevel) level);
                player.displayClientMessage(Component.translatable("msg.deadhorizon.power", Power.made, d.load), true);
                return InteractionResult.CONSUME;
            }
            if (kind == Kind.GUN) be.ammo += GunItem.take(player, DeadHorizon.AMMO_556.get(), kind.capacity - be.ammo);
            else be.ammo += 100 * GunItem.take(player, DeadHorizon.FUEL.get(), (kind.capacity - be.ammo) / 100);
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 2);
            player.displayClientMessage(Component.translatable(kind == Kind.GUN ? "msg.deadhorizon.sentry_ammo" : "msg.deadhorizon.flame_ammo", be.ammo, kind.capacity), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SentryBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, DeadHorizon.SENTRY_BE.get(), SentryBlockEntity::serverTick);
    }
}
