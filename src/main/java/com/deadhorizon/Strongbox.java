package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The treasure of a building: sealed until everything around is dead and its keeper has been beaten. */
public class Strongbox extends Block {
    /** 0 sealed, 1 the keeper is up, 2 empty. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    private static final int REACH = 30;
    private static final Map<BlockPos, Fight> FIGHTS = new HashMap<>();

    private static final class Fight {
        final List<UUID> guards = new ArrayList<>();
        int alone;
    }

    public Strongbox(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    static void reset() {
        FIGHTS.clear();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(STAGE);
    }

    private static void tell(ServerLevel l, BlockPos p, Component c, boolean bar) {
        for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 50 * 50) o.displayClientMessage(c, bar);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (s.getValue(STAGE) == 2) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel l) || hand != InteractionHand.MAIN_HAND) return InteractionResult.sidedSuccess(level.isClientSide);
        if (s.getValue(STAGE) == 1) return InteractionResult.CONSUME;
        List<HordeZombie> left = l.getEntitiesOfClass(HordeZombie.class, new AABB(p).inflate(REACH, 24, REACH), HordeZombie::isAlive);
        if (left.size() > 2) { // one or two may be stuck in a wall
            for (HordeZombie z : left) z.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, false));
            player.displayClientMessage(Component.translatable("msg.deadhorizon.box_left", left.size()).withStyle(ChatFormatting.RED), true);
            l.playSound(null, p, ModSounds.get("gun.empty"), SoundSource.BLOCKS, 1F, 0.7F);
            return InteractionResult.CONSUME;
        }
        l.setBlock(p, s.setValue(STAGE, 1), 3);
        Fight f = new Fight();
        int tier = Math.max(Math.max(WaveManager.areaTier(l, p), Undercity.floor(l, p)), WaveManager.campTier(WaveManager.day(l)) - 1), people = Math.max(1, l.getServer().getPlayerList().getPlayerCount());
        boolean nether = l.dimension() == Level.NETHER, end = l.dimension() == Level.END;
        ZombieType keeper = nether ? ZombieType.MAGMA_BRUTE : end ? ZombieType.WARPER : ZombieType.SMASHER;
        for (int i = 0; i <= 4 + tier + people * 2; i++) {
            ZombieType t = i == 0 ? keeper : nether ? ZombieType.CHARRED : end ? ZombieType.VOIDLING : i % 5 == 4 && tier > 1 ? ZombieType.ARMORED : ZombieType.RUNNER;
            HordeZombie z = WaveManager.spawn(l, t, spot(l, p, i == 0 ? 4 : 6), tier, false);
            if (z == null) continue;
            if (i == 0) z.crown(Component.translatable("msg.deadhorizon.keeper"));
            z.setPersistenceRequired();
            z.setTarget(player);
            f.guards.add(z.getUUID());
            Net.burst(l, z.position().add(0, 1, 0), 5, 0xFF7A2A, 1F);
        }
        FIGHTS.put(p.immutable(), f);
        l.scheduleTick(p, this, 20);
        l.playSound(null, p, ModSounds.get("round.start"), SoundSource.BLOCKS, 3F, 1F);
        tell(l, p, Component.translatable("msg.deadhorizon.box_start").withStyle(ChatFormatting.RED), false);
        return InteractionResult.CONSUME;
    }

    /** Standing room near the box on the same floor. */
    static BlockPos spot(ServerLevel l, BlockPos p, int r) {
        for (int i = 0; i < 40; i++) {
            BlockPos q = p.offset(l.random.nextInt(r * 2 + 1) - r, l.random.nextInt(4) - 1, l.random.nextInt(r * 2 + 1) - r);
            if (l.getBlockState(q).getCollisionShape(l, q).isEmpty() && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty() && l.getBlockState(q.above(2)).getCollisionShape(l, q.above(2)).isEmpty() && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), net.minecraft.core.Direction.UP)) return q;
        }
        return p.above();
    }

    @Override
    public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (s.getValue(STAGE) != 1) return;
        Fight f = FIGHTS.get(p);
        if (f == null) { // the world was closed in the middle of it
            l.setBlock(p, s.setValue(STAGE, 0), 3);
            return;
        }
        int alive = 0;
        for (UUID u : f.guards) if (l.getEntity(u) instanceof HordeZombie z && z.isAlive()) alive++;
        boolean near = false;
        for (ServerPlayer o : l.players()) if (o.isAlive() && !o.isSpectator() && o.blockPosition().distSqr(p) < 48 * 48) near = true;
        if (alive == 0 && near) {
            FIGHTS.remove(p);
            l.setBlock(p, s.setValue(STAGE, 2), 3);
            open(l, p);
            return;
        }
        f.alone = near ? 0 : f.alone + 1;
        if (f.alone > 45) {
            for (UUID u : f.guards) {
                Entity e = l.getEntity(u);
                if (e != null) e.discard();
            }
            FIGHTS.remove(p);
            l.setBlock(p, s.setValue(STAGE, 0), 3);
            return;
        }
        l.sendParticles(ParticleTypes.SMALL_FLAME, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 8, 0.4, 0.2, 0.4, 0.02);
        if (alive > 0) tell(l, p, Component.translatable("msg.deadhorizon.box_fight", alive).withStyle(ChatFormatting.GOLD), true);
        l.scheduleTick(p, this, 20);
    }

    private static void open(ServerLevel l, BlockPos p) {
        int tier = Math.max(WaveManager.areaTier(l, p), Undercity.floor(l, p));
        l.playSound(null, p, ModSounds.get("round.clear"), SoundSource.BLOCKS, 2F, 1F);
        Net.burst(l, Vec3.atCenterOf(p).add(0, 1, 0), 5, 0xFFC860, 2.4F);
        tell(l, p, Component.translatable("msg.deadhorizon.box_open").withStyle(ChatFormatting.GREEN), false);
        for (ServerPlayer o : l.players()) {
            if (o.isSpectator() || o.blockPosition().distSqr(p) > 48 * 48) continue;
            WorldData.get(l).stat(o, "boxes", 1);
            List<ItemStack> out = new ArrayList<>(Relics.roll(l, p, o, "vault"));
            out.add(LootShare.randomGun(l.random, Math.min(4, tier + 1), 4));
            out.addAll(LootShare.treasure(l.random, tier, 4));
            if (l.random.nextInt(tier >= 3 ? 4 : 8) == 0) out.add(Arms.legend(l.random));
            for (ItemStack s : out) {
                ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, s);
                e.setDeltaMovement((l.random.nextDouble() - 0.5) * 0.25, 0.35, (l.random.nextDouble() - 0.5) * 0.25);
                e.setPickUpDelay(20);
                l.addFreshEntity(e);
            }
            o.giveExperiencePoints(60 + tier * 40);
        }
    }
}
