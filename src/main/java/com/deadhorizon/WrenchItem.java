package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Right click: repair a damaged structure, otherwise upgrade a wall. */
public class WrenchItem extends Item {
    public WrenchItem(Properties props) {
        super(props);
    }

    private static List<Cost> upgradeCost(int toGrade) {
        return switch (toGrade) {
            case 2 -> Cost.of(Items.COBBLESTONE, 4, DeadHorizon.SCRAP.get(), 1);
            case 3 -> Cost.of(DeadHorizon.STEEL.get(), 1, Items.COBBLESTONE, 2);
            case 4 -> Cost.of(DeadHorizon.STEEL.get(), 2, Items.COBBLESTONE, 4);
            default -> Cost.of(DeadHorizon.STEEL.get(), 4, DeadHorizon.BATTERY.get(), 1);
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        BlockState state = ctx.getLevel().getBlockState(pos);
        Player p = ctx.getPlayer();
        if (p == null || !(state.getBlock() instanceof Sturdy sturdy)) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        WorldData data = WorldData.get(level);
        if (data.damageAt(pos) > 0) {
            List<Cost> cost = Cost.of(DeadHorizon.SCRAP.get(), 1);
            if (!Cost.pay(p, cost)) return missing(p, cost);
            data.clearDamage(pos);
            level.setBlock(pos, sturdy.cracked(state, 0F), 3);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F, 1.4F);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.repaired"), true);
            return InteractionResult.CONSUME;
        }
        if (!(state.getBlock() instanceof WallBlock wall) || wall.grade >= 5) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.wall_hp", sturdy.maxHp(), sturdy.maxHp()), true);
            return InteractionResult.CONSUME;
        }
        int to = wall.grade + 1;
        if (data.coreLevel < to || data.core == null) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need_core", to), true);
            return InteractionResult.CONSUME;
        }
        List<Cost> cost = upgradeCost(to);
        if (!Cost.pay(p, cost)) return missing(p, cost);
        level.setBlock(pos, DeadHorizon.WALLS[to - 1].get().defaultBlockState(), 3);
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.4F, 1.1F);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult missing(Player p, List<Cost> cost) {
        p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(cost)), true);
        return InteractionResult.CONSUME;
    }
}
