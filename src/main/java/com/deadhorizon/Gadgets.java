package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Traps, power and doors added in 0.3. */
public final class Gadgets {
    private Gadgets() {}

    static void wire(Level level, int amount) {
        if (!(level instanceof ServerLevel s)) return;
        WorldData d = WorldData.get(s);
        d.load = Math.max(0, d.load + amount);
        d.setDirty();
    }

    /** Lies on the ground and breaks when the ground goes. */
    private abstract static class Floor extends Block {
        private final VoxelShape shape;

        Floor(Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return shape;
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
        }

        @Override
        public BlockState updateShape(BlockState s, Direction dir, BlockState next, LevelAccessor l, BlockPos p, BlockPos np) {
            return canSurvive(s, l, p) ? s : Blocks.AIR.defaultBlockState();
        }
    }

    /** Only zombies set it off. */
    public static class Mine extends Floor {
        public Mine(Properties p) {
            super(p, Block.box(4, 0, 4, 12, 2, 12));
        }

        @Override
        public void entityInside(BlockState s, Level level, BlockPos p, Entity e) {
            if (!(level instanceof ServerLevel l) || !(e instanceof HordeZombie z) || !z.isAlive()) return;
            l.removeBlock(p, false);
            Blast.at(l, Vec3.atCenterOf(p), 4, 80, null, false);
        }
    }

    public static class Oil extends Floor {
        public Oil(Properties p) {
            super(p, Block.box(0, 0, 0, 16, 1, 16));
        }

        @Override
        public void entityInside(BlockState s, Level level, BlockPos p, Entity e) {
            if (e instanceof Mob) e.makeStuckInBlock(s, new Vec3(0.6, 1, 0.6));
            if (e.isOnFire() && level instanceof ServerLevel l) l.scheduleTick(p, this, 1);
        }

        /** Scheduled only by fire: burns and passes the flame on. */
        @Override
        public void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
            level.removeBlock(p, false);
            Zones.fire(level, Vec3.atBottomCenterOf(p), 1.1, 160, null);
            for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(d)).is(this)) level.scheduleTick(p.relative(d), this, 4);
        }
    }

    /** People walk over it, zombies fall in. */
    public static class PitCover extends Block {
        private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);

        public PitCover(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return TOP;
        }

        @Override
        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return c instanceof EntityCollisionContext e && e.getEntity() instanceof HordeZombie z && !z.kind.giant() ? Shapes.empty() : TOP;
        }

        /** Looks like solid ground to their path finding. */
        @Override
        public BlockPathTypes getBlockPathType(BlockState s, BlockGetter l, BlockPos p, @Nullable Mob mob) {
            return BlockPathTypes.BLOCKED;
        }
    }

    /** Electric fence and saw. */
    public static class Wired extends Block {
        private final boolean saw;
        private final int use;

        public Wired(boolean saw, int use, Properties p) {
            super(p);
            this.saw = saw;
            this.use = use;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return saw ? Block.box(0, 0, 0, 16, 10, 16) : Shapes.block();
        }

        @Override
        public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return saw ? Block.box(0, 0, 0, 16, 4, 16) : Shapes.empty();
        }

        @Override
        public void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean m) {
            super.onPlace(s, l, p, old, m);
            if (!old.is(this)) wire(l, use);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos p, BlockState next, boolean m) {
            if (!next.is(this)) wire(l, -use);
            super.onRemove(s, l, p, next, m);
        }

        @Override
        public void entityInside(BlockState s, Level level, BlockPos p, Entity e) {
            if (!(e instanceof LivingEntity le) || e instanceof Bicycle) return;
            if (!saw) e.makeStuckInBlock(s, new Vec3(0.45, 0.75, 0.45));
            if (!(level instanceof ServerLevel l) || e instanceof Player || !Power.on(WorldData.get(l)) || le.invulnerableTime > 10) return;
            if (!le.hurt(l.damageSources().generic(), saw ? 18F : 7F)) return;
            if (saw) l.sendParticles(DeadHorizon.BLOOD.get(), e.getX(), e.getY() + 0.8, e.getZ(), 8, 0.2, 0.3, 0.2, 0.15);
            else {
                le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1, e.getZ(), 10, 0.3, 0.6, 0.3, 0.1);
            }
            if (l.random.nextInt(3) == 0) l.playSound(null, p, ModSounds.get(saw ? "saw" : "tesla.zap"), SoundSource.BLOCKS, 0.6F, 1F);
        }
    }

    public static class Spotlight extends Block {
        public Spotlight(Properties p) {
            super(p.lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 15 : 0));
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.LIT);
        }

        @Override
        public void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean m) {
            if (old.is(this)) return;
            wire(l, 3);
            l.scheduleTick(p, this, 30);
        }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos p, BlockState next, boolean m) {
            if (!next.is(this)) wire(l, -3);
            super.onRemove(s, l, p, next, m);
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            boolean on = Power.on(WorldData.get(l));
            if (on != s.getValue(BlockStateProperties.LIT)) l.setBlock(p, s.setValue(BlockStateProperties.LIT, on), 2);
            l.scheduleTick(p, this, 40);
        }
    }

    /** Draws a wave away from the core for a minute, once per night. */
    public static class Lure extends Block implements Sturdy {
        public Lure(Properties p) {
            super(p);
        }

        @Override
        public int maxHp() {
            return 400;
        }

        @Override
        public int requiredTier() {
            return 1;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (player.getItemInHand(hand).is(DeadHorizon.WRENCH.get())) return InteractionResult.PASS;
            if (level instanceof ServerLevel l) {
                WorldData d = WorldData.get(l);
                long now = l.getGameTime();
                if (now < d.lureUntil + 12000) player.displayClientMessage(Component.translatable("msg.deadhorizon.lure_wait", (d.lureUntil + 12000 - now) / 20), true);
                else {
                    d.lure = p.immutable();
                    d.lureUntil = now + 1200;
                    d.setDirty();
                    player.displayClientMessage(Component.translatable("msg.deadhorizon.lure_on"), true);
                    l.scheduleTick(p, this, 1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            WorldData d = WorldData.get(l);
            if (!p.equals(d.lure) || l.getGameTime() > d.lureUntil) return;
            l.playSound(null, p, ModSounds.get("lure"), SoundSource.BLOCKS, 2F, 1F);
            l.sendParticles(ParticleTypes.NOTE, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 4, 0.5, 0.3, 0.5, 1);
            l.scheduleTick(p, this, 24);
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean m) {
            if (level instanceof ServerLevel l && !next.is(this)) {
                WorldData d = WorldData.get(l);
                d.clearDamage(p);
                if (p.equals(d.lure)) d.lure = null;
            }
            super.onRemove(s, level, p, next, m);
        }
    }

    public static class SteelDoor extends DoorBlock implements Sturdy {
        public SteelDoor(Properties p) {
            super(p, new BlockSetType("deadhorizon_steel", true, net.minecraft.world.level.block.SoundType.METAL, net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN,
                    net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
                    net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_OFF, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON));
        }

        @Override
        public int maxHp() {
            return 900;
        }

        @Override
        public int requiredTier() {
            return 3;
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean m) {
            if (level instanceof ServerLevel l && !next.is(this)) WorldData.get(l).clearDamage(p);
            super.onRemove(s, level, p, next, m);
        }

        public static boolean lower(BlockState s) {
            return s.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
    }

    /** One fuel can runs it for a whole night. It only runs at night or during a wave. */
    public static class Generator extends BaseEntityBlock implements Sturdy {
        public static final int CAN = 560, FULL = CAN * 8;

        public Generator(Properties p) {
            super(p);
        }

        @Override
        public int maxHp() {
            return 300;
        }

        @Override
        public int requiredTier() {
            return 1;
        }

        @Override
        public RenderShape getRenderShape(BlockState s) {
            return RenderShape.MODEL;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).is(DeadHorizon.WRENCH.get())) return InteractionResult.PASS;
            if (level instanceof ServerLevel l && level.getBlockEntity(p) instanceof GeneratorEntity g) {
                int room = (FULL - g.fuel) / CAN;
                int got = GunItem.take(player, DeadHorizon.FUEL.get(), Math.min(room, player.isShiftKeyDown() ? 64 : 1));
                g.fuel += got * CAN;
                g.setChanged();
                WorldData d = WorldData.get(l);
                player.displayClientMessage(Component.translatable("msg.deadhorizon.generator", String.format(java.util.Locale.ROOT, "%.1f", g.fuel / (float) CAN), Power.made, d.load), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean m) {
            if (level instanceof ServerLevel l && !next.is(this)) {
                WorldData.get(l).clearDamage(p);
                if (level.getBlockEntity(p) instanceof GeneratorEntity g && g.fuel >= CAN) popResource(level, p, new net.minecraft.world.item.ItemStack(DeadHorizon.FUEL.get(), g.fuel / CAN));
            }
            super.onRemove(s, level, p, next, m);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
            return new GeneratorEntity(p, s);
        }

        @Nullable
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type, DeadHorizon.GENERATOR_BE.get(), GeneratorEntity::tick);
        }
    }

    public static class GeneratorEntity extends BlockEntity {
        public int fuel;

        public GeneratorEntity(BlockPos p, BlockState s) {
            super(DeadHorizon.GENERATOR_BE.get(), p, s);
        }

        static void tick(Level level, BlockPos p, BlockState s, GeneratorEntity g) {
            if (level.getGameTime() % 20 != 3 || g.fuel <= 0 || !(level instanceof ServerLevel l)) return;
            long time = level.getDayTime() % 24000L;
            boolean needed = time > 12300 && time < 23500 || WorldData.get(l).state != WaveManager.State.IDLE;
            if (!needed) return;
            g.fuel--;
            g.setChanged();
            Power.pulse();
            l.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 4, 0.1, 0.05, 0.1, 0.01);
            if (level.getGameTime() % 40 == 3) level.playSound(null, p, net.minecraft.sounds.SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, 0.08F, 0.6F);
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            super.saveAdditional(t);
            t.putInt("Fuel", fuel);
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            fuel = t.getInt("Fuel");
        }
    }
}
