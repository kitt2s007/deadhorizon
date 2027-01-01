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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Calls into the empty air. Now and then somebody answers. */
public class Radio extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 3, 15, 11, 13), TURNED = Block.box(3, 0, 1, 13, 11, 15);

    public Radio(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(FACING).getAxis() == net.minecraft.core.Direction.Axis.Z ? SHAPE : TURNED;
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
        if (r.nextInt(6) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, 0, 0.02, 0);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
        WorldData d = WorldData.get(sp.serverLevel());
        String no = refuse(sp, d, p);
        if (no != null) {
            sp.displayClientMessage(Component.translatable("msg.deadhorizon." + no).withStyle(ChatFormatting.GOLD), true);
            level.playSound(null, p, ModSounds.get("gun.empty"), SoundSource.BLOCKS, 0.7F, 0.8F);
            return InteractionResult.CONSUME;
        }
        d.radioDay = WaveManager.day(sp.serverLevel());
        d.radioTimer = 200;
        d.setDirty();
        level.playSound(null, p, ModSounds.get("radio.call"), SoundSource.BLOCKS, 1.4F, 1F);
        Net.burst(sp.serverLevel(), net.minecraft.world.phys.Vec3.atCenterOf(p).add(0, 0.6, 0), 1, 0x7FE8C8, 2.5F);
        WaveManager.say(sp.serverLevel(), Component.translatable("msg.deadhorizon.radio_call", sp.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
        return InteractionResult.CONSUME;
    }

    /** Why nobody would come now, or null after the battery has been used up. */
    private static String refuse(ServerPlayer p, WorldData d, BlockPos at) {
        ServerLevel level = p.serverLevel();
        if (!DeadHorizon.isOverworld(level) || d.core == null || d.story.mode != 1 || d.core.distSqr(at) > 48 * 48) return "radio_core";
        if (d.radioTimer > 0) return "radio_wait";
        if (d.radioDay == WaveManager.day(level)) return "radio_today";
        long time = level.getDayTime() % 24000L;
        if (d.state != WaveManager.State.IDLE || time > 9500) return "radio_night";
        if (Survivor.housed(level, d) >= Survivor.room(d)) return "radio_full";
        return Cost.pay(p, Cost.of(DeadHorizon.BATTERY.get(), 1)) ? null : "radio_battery";
    }

    static void tick(ServerLevel level, WorldData d) {
        if (d.radioTimer <= 0 || --d.radioTimer > 0) return;
        if (!arrive(level, d)) d.radioTimer = 100; // the ground there is not loaded yet
        d.setDirty();
    }

    /** One to three people walk in from somewhere outside. */
    static boolean arrive(ServerLevel level, WorldData d) {
        if (d.core == null) return true;
        double a = level.random.nextDouble() * Math.PI * 2;
        int want = 1 + level.random.nextInt(3), came = 0;
        boolean ground = false;
        for (int i = 0; i < 30 && came < want; i++) {
            double b = a + (level.random.nextDouble() - 0.5) * (i < 15 ? 0.7 : 6), r = 22 + level.random.nextDouble() * 10;
            BlockPos q = BlockPos.containing(d.core.getX() + Math.cos(b) * r, d.core.getY(), d.core.getZ() + Math.sin(b) * r);
            if (!level.isLoaded(q)) continue;
            q = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
            if (!level.getFluidState(q.below()).isEmpty() || Math.abs(q.getY() - d.core.getY()) > 14) continue;
            Survivor s = DeadHorizon.SURVIVOR.get().create(level);
            if (s == null) break;
            s.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, 0, 0);
            ground = true;
            // only from where a safe way leads to the core
            if (!s.canWalk(d.core) || !level.getEntitiesOfClass(HordeZombie.class, s.getBoundingBox().inflate(12, 6, 12), z -> z.isAlive() && !z.asleep()).isEmpty()) {
                s.discard();
                continue;
            }
            s.guest();
            if (level.addFreshEntity(s)) came++;
        }
        if (came == 0 && ground) for (int i = 0; i < want; i++) { // walled in on all sides: they turn up right at the core
            Survivor s = DeadHorizon.SURVIVOR.get().create(level);
            if (s == null) break;
            s.moveTo(d.core.getX() + 0.5, d.core.getY() + 1, d.core.getZ() + 0.5, 0, 0);
            s.guest();
            if (!level.addFreshEntity(s)) continue;
            s.dropIn(level, d.core);
            came++;
        }
        if (came == 0) return false;
        WaveManager.say(level, Component.translatable("msg.deadhorizon.radio_come", came, Component.translatable("dir.deadhorizon." + WaveManager.compass(a))).withStyle(ChatFormatting.GREEN));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(ModSounds.get("ping"), SoundSource.PLAYERS, 0.8F, 0.9F);
        return true;
    }
}
