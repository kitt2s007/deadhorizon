package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Eats scrap and spits out something. Sometimes that something is still moving. */
public class Grinder extends HorizontalDirectionalBlock {
    /** 0 resting, 1 to 3 the stake that is being ground. The stake lives in the block, so closing the world loses nothing. */
    public static final IntegerProperty BET = IntegerProperty.create("bet", 0, 3);
    public static final int[] PRICE = {16, 64, 256};
    private static final Map<UUID, BlockPos> USED = new HashMap<>();

    public Grinder(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(BET, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, BET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) USED.put(sp.getUUID(), p.immutable());
        else if (level.isClientSide && s.getValue(BET) == 0) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.deadhorizon.client.ClientHooks.openGrinder());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sent by the three buttons. */
    static void bet(ServerPlayer p, int n) {
        BlockPos at = USED.get(p.getUUID());
        ServerLevel level = p.serverLevel();
        if (at == null || n < 0 || n > 2 || p.blockPosition().distSqr(at) > 64) return;
        BlockState s = level.getBlockState(at);
        if (!(s.getBlock() instanceof Grinder) || s.getValue(BET) != 0) return;
        List<Cost> price = Cost.of(DeadHorizon.SCRAP.get(), PRICE[n]);
        if (!Cost.pay(p, price)) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(price)), true);
            return;
        }
        level.setBlock(at, s.setValue(BET, n + 1), 3);
        level.scheduleTick(at, s.getBlock(), 50);
        level.playSound(null, at, ModSounds.get("grinder.run"), SoundSource.BLOCKS, 1.2F, 1.1F - n * 0.12F);
        p.inventoryMenu.broadcastChanges();
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
        if (s.getValue(BET) == 0) return;
        for (int i = 0; i < 3; i++) level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(DeadHorizon.SCRAP.get())), p.getX() + 0.3 + r.nextDouble() * 0.4, p.getY() + 1, p.getZ() + 0.3 + r.nextDouble() * 0.4, (r.nextDouble() - 0.5) * 0.2, 0.25, (r.nextDouble() - 0.5) * 0.2);
        level.addParticle(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 0, 0.05, 0);
    }

    @Override
    public void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        int bet = s.getValue(BET);
        if (bet == 0) return;
        level.setBlock(p, s.setValue(BET, 0), 3);
        Vec3 front = Vec3.atCenterOf(p).add(Vec3.atLowerCornerOf(s.getValue(FACING).getNormal()).scale(0.9));
        int tier = Math.max(1, WaveManager.campTier(WaveManager.day(level)));
        if (r.nextInt(100) < (bet == 1 ? 11 : bet == 2 ? 14 : 16)) { // something was still alive in there
            ZombieType[] kinds = {ZombieType.RUNNER, ZombieType.SPLITTER, ZombieType.THIEF, ZombieType.TOXIC, ZombieType.SHIELDER};
            for (int i = 0; i < bet; i++) {
                BlockPos at = BlockPos.containing(front.x, p.getY(), front.z);
                HordeZombie z = WaveManager.spawn(level, i == 0 && bet == 3 ? ZombieType.SMASHER : i == 0 && bet == 1 ? ZombieType.RUNNER : kinds[r.nextInt(kinds.length)], level.getBlockState(at).getCollisionShape(level, at).isEmpty() ? at : p.above(), tier, false);
                if (z == null) continue;
                if (i == 0 && bet == 3) z.crown(Component.translatable("msg.deadhorizon.grinder_beast")); // drops a treasure of its own
                Player q = level.getNearestPlayer(z, 16);
                if (q != null && !q.isCreative() && !q.isSpectator()) z.setTarget(q);
            }
            level.playSound(null, p, ModSounds.get("grinder.lose"), SoundSource.BLOCKS, 1.6F, 1F);
            Net.burst(level, front, 1, 0xE83020, 2F);
            tell(level, p, Component.translatable("msg.deadhorizon.grinder_bad").withStyle(ChatFormatting.RED));
            return;
        }
        List<ItemStack> out = prize(r, bet, tier);
        if (bet == 3 && r.nextInt(3) > 0 || bet == 2 && r.nextInt(6) == 0) out.add(st(DeadHorizon.CRYSTAL.get(), bet == 3 ? 2 + r.nextInt(3) : 1));
        for (ItemStack i : out) {
            ItemEntity e = new ItemEntity(level, front.x, p.getY() + 0.7, front.z, i);
            e.setDeltaMovement(s.getValue(FACING).getStepX() * 0.12 + (r.nextDouble() - 0.5) * 0.08, 0.2, s.getValue(FACING).getStepZ() * 0.12 + (r.nextDouble() - 0.5) * 0.08);
            level.addFreshEntity(e);
        }
        boolean great = out.stream().anyMatch(i -> i.getItem() instanceof GunItem && Arms.rarity(i) >= 3 || i.is(DeadHorizon.PERK_CHIP.get()));
        level.playSound(null, p, ModSounds.get("grinder.win"), SoundSource.BLOCKS, 1.2F, great ? 1.25F : 1F);
        Net.burst(level, front, 5, great ? 0xFFA82E : 0x6FD36F, great ? 2.2F : 1F);
    }

    private static void tell(ServerLevel level, BlockPos p, Component c) {
        for (ServerPlayer o : level.players()) if (o.blockPosition().distSqr(p) < 32 * 32) o.displayClientMessage(c, true);
    }

    private static ItemStack st(net.minecraft.world.level.ItemLike i, int n) {
        return new ItemStack(i, n);
    }

    static List<ItemStack> prize(RandomSource r, int bet, int tier) {
        List<ItemStack> out = new ArrayList<>();
        int x = r.nextInt(100);
        if (bet == 1) {
            if (x < 22) out.add(st(DeadHorizon.AMMO_9MM.get(), 24 + r.nextInt(25)));
            else if (x < 38) out.add(st(DeadHorizon.AMMO_12GA.get(), 10 + r.nextInt(11)));
            else if (x < 52) out.add(st(DeadHorizon.PARTS.get(), 1 + r.nextInt(2)));
            else if (x < 64) out.add(st(DeadHorizon.STEEL.get(), 2 + r.nextInt(3)));
            else if (x < 74) out.add(st(Items.IRON_INGOT, 3 + r.nextInt(4)));
            else if (x < 82) out.add(st(DeadHorizon.GRENADE.get(), 1 + r.nextInt(2)));
            else if (x < 90) out.add(st(DeadHorizon.FUEL.get(), 1 + r.nextInt(2)));
            else if (x < 97) out.add(st(DeadHorizon.SCRAP.get(), 24 + r.nextInt(17)));
            else out.add(LootShare.randomGun(r, 1, 1));
        } else if (bet == 2) {
            if (x < 22) out.add(st(DeadHorizon.STEEL.get(), 9 + r.nextInt(7)));
            else if (x < 42) out.addAll(List.of(st(tier >= 3 ? DeadHorizon.AMMO_762.get() : DeadHorizon.AMMO_556.get(), 64), st(DeadHorizon.AMMO_9MM.get(), 48)));
            else if (x < 56) out.add(st(DeadHorizon.PARTS.get(), 5 + r.nextInt(4)));
            else if (x < 70) out.add(LootShare.randomGun(r, 1 + tier / 2, 1 + tier));
            else if (x < 82) out.addAll(LootShare.treasure(r, Math.min(3, tier), 1));
            else if (x < 90) out.add(st(DeadHorizon.BATTERY.get(), 2));
            else if (x < 96) out.add(st(DeadHorizon.MICROCHIP.get(), 1));
            else out.add(st(DeadHorizon.SCRAP.get(), 64 + r.nextInt(65)));
        } else {
            if (x < 30) out.add(LootShare.randomGun(r, 2 + tier / 2, 4 + tier));
            else if (x < 52) out.addAll(LootShare.treasure(r, Math.min(4, tier + 1), 3));
            else if (x < 66) out.addAll(List.of(st(DeadHorizon.STEEL.get(), 40 + r.nextInt(20)), st(DeadHorizon.PARTS.get(), 8)));
            else if (x < 78) out.addAll(List.of(st(DeadHorizon.MICROCHIP.get(), 2 + r.nextInt(3)), st(DeadHorizon.BATTERY.get(), 2)));
            else if (x < 88) out.addAll(List.of(Ench.book(r, tier), Ench.book(r, tier)));
            else if (x < 96) out.add(new ItemStack(DeadHorizon.PERK_CHIP.get()));
            else out.add(Arms.legend(r));
        }
        return out;
    }

    static void reset() {
        USED.clear();
    }
}
