package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Three places to rob. Nobody has to fight there, as long as nobody is seen. */
public final class Heist {
    public static final int MUSEUM = 5, BANK = 6, CASTLE = 7;
    private static final String[] NAMES = {"Bảo Tàng Đêm", "Kho Vàng Trung Ương", "Lâu Đài Huyết Tộc"};
    private static final String[] HINTS = {"Cúi người dưới tia laser, đừng quay lưng với tượng", "Hai người cùng xoay hai tay khoá", "Tìm kệ sách có cuốn màu đỏ"};
    private static final int LONGEST = 3600;

    private static final class Alarm {
        ServerLevel level;
        BlockPos altar;
        int left = 500, age, near;
        List<List<BlockPos>> gates = new ArrayList<>();
    }

    private static final Map<BlockPos, Alarm> ALARMS = new HashMap<>();
    /** Who had a hand on which wheel, and when. */
    private static final Map<BlockPos, Object[]> WHEELS = new HashMap<>();
    /** A jammed place stays quiet for a while, whoever sees you. */
    private static final Map<BlockPos, Long> JAMMED = new HashMap<>();
    private static final Map<BlockPos, Integer> GLOWING = new HashMap<>();
    private static final Map<UUID, Integer> INSIDE = new HashMap<>();

    private Heist() {}

    static void reset() {
        ALARMS.clear();
        WHEELS.clear();
        JAMMED.clear();
        GLOWING.clear();
        INSIDE.clear();
        Guard.NOISE.clear();
    }

    /** The heart of the place, only when it is one of the three. */
    @Nullable
    static BlockPos altar(ServerLevel l, BlockPos p) {
        BlockPos best = null;
        for (BlockPos q : Lairs.scan(l, p, 72, DeadHorizon.LAIR_ALTAR.get())) if (l.getBlockState(q).getValue(Lairs.Heart.LAIR) >= MUSEUM && (best == null || q.distSqr(p) < best.distSqr(p))) best = q;
        return best;
    }

    /** Which of the three somebody stands in, or -1. */
    static int inside(ServerLevel l, BlockPos p) {
        if (!DeadHorizon.isOverworld(l)) return -1;
        var reg = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int k = MUSEUM; k <= CASTLE; k++) {
            var s = reg.get(DeadHorizon.rl(Lairs.ID[k]));
            if (s != null && l.structureManager().getStructureAt(p, s).isValid()) return k;
        }
        return -1;
    }

    static boolean loud(ServerLevel l, BlockPos p) {
        for (Alarm a : ALARMS.values()) if (a.level == l && a.altar.distSqr(p) < 72 * 72) return true;
        return false;
    }

    static void alarm(ServerLevel l, BlockPos p, @Nullable ServerPlayer by) {
        BlockPos at = altar(l, p);
        if (at == null) return;
        if (JAMMED.getOrDefault(at, 0L) > l.getGameTime()) return;
        Alarm a = ALARMS.get(at);
        if (a != null) {
            if (a.age < LONGEST) a.left = Math.max(a.left, 400);
            return;
        }
        a = new Alarm();
        a.level = l;
        a.altar = at;
        List<BlockPos> all = Lairs.scan(l, at, 72, DeadHorizon.HEIST_GATE.get());
        while (!all.isEmpty()) { // one doorway after another, the deepest first
            List<BlockPos> g = new ArrayList<>();
            g.add(all.remove(0));
            for (int i = 0; i < g.size(); i++) for (Iterator<BlockPos> it = all.iterator(); it.hasNext(); ) {
                BlockPos q = it.next();
                if (q.distManhattan(g.get(i)) == 1) {
                    g.add(q);
                    it.remove();
                }
            }
            a.gates.add(g);
        }
        a.gates.sort(Comparator.comparingDouble(g -> g.get(0).distSqr(at)));
        ALARMS.put(at, a);
        for (ServerPlayer q : l.players()) if (q.blockPosition().distSqr(at) < 90 * 90) {
            Net.to(q, new Net.Title("BÁO ĐỘNG", "Bị phát hiện!", "Cửa đang đóng dần, chạy hoặc trốn"));
            q.playNotifySound(ModSounds.get("siren"), SoundSource.HOSTILE, 1F, 1F);
        }
        if (by != null) for (Guard g : l.getEntitiesOfClass(Guard.class, new AABB(by.blockPosition()).inflate(26, 8, 26))) g.curious(by.position(), 85);
    }

    /** @return true when there was something to silence */
    static boolean silence(ServerLevel l, BlockPos p) {
        boolean any = false;
        for (Iterator<Alarm> i = ALARMS.values().iterator(); i.hasNext(); ) {
            Alarm a = i.next();
            if (a.level != l || a.altar.distSqr(p) > 90 * 90) continue;
            end(a);
            JAMMED.put(a.altar, l.getGameTime() + 500);
            for (Guard g : l.getEntitiesOfClass(Guard.class, new AABB(a.altar).inflate(72))) if (!g.statue()) g.pause(60);
            i.remove();
            any = true;
        }
        return any;
    }

    private static void end(Alarm a) {
        for (List<BlockPos> g : a.gates) gate(a.level, g, true);
        for (Guard g : a.level.getEntitiesOfClass(Guard.class, new AABB(a.altar).inflate(72))) if (!g.statue()) g.forget();
        for (ServerPlayer q : a.level.players()) if (q.blockPosition().distSqr(a.altar) < 90 * 90) q.sendSystemMessage(Component.translatable("msg.deadhorizon.alarm_off").withStyle(ChatFormatting.GREEN));
    }

    private static void gate(ServerLevel l, List<BlockPos> g, boolean open) {
        boolean any = false;
        for (BlockPos q : g) {
            BlockState s = l.getBlockState(q);
            if (!s.is(DeadHorizon.HEIST_GATE.get()) || s.getValue(Gate.OPEN) == open) continue;
            l.setBlock(q, s.setValue(Gate.OPEN, open), 3);
            any = true;
        }
        if (any) l.playSound(null, g.get(0), open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 2F, 0.6F);
    }

    static void tick(ServerLevel l) {
        for (Iterator<Alarm> i = ALARMS.values().iterator(); i.hasNext(); ) {
            Alarm a = i.next();
            if (a.level != l) continue;
            a.age++;
            if (!l.isLoaded(a.altar) || --a.left <= 0) {
                end(a);
                i.remove();
                continue;
            }
            if (a.age % 70 == 0) for (ServerPlayer q : l.players()) if (q.blockPosition().distSqr(a.altar) < 80 * 80) q.playNotifySound(ModSounds.get("siren"), SoundSource.HOSTILE, 0.45F, 1.1F);
            if (a.age >= 120 && (a.age - 120) % 90 == 0 && (a.age - 120) / 90 < a.gates.size()) {
                List<BlockPos> g = a.gates.get((a.age - 120) / 90);
                boolean under = false; // never closes inside somebody
                for (ServerPlayer q : l.players()) for (BlockPos b : g) under |= q.getBoundingBox().inflate(0.1).intersects(new AABB(b));
                if (under) a.age--;
                else gate(l, g, false);
            }
            // whoever stays beside the sleeping master while the siren howls wakes it
            BlockState s = l.getBlockState(a.altar);
            if (a.age % 20 == 0 && s.is(DeadHorizon.LAIR_ALTAR.get()) && s.getValue(Lairs.Heart.STAGE) == 0) {
                ServerPlayer who = null;
                for (ServerPlayer q : l.players()) if (q.isAlive() && !q.isCreative() && !q.isSpectator() && !Downed.is(q) && q.blockPosition().distSqr(a.altar) < 13 * 13 && Math.abs(q.getY() - a.altar.getY()) < 6) who = q;
                a.near = who == null ? Math.max(0, a.near - 1) : a.near + 1;
                if (who != null && a.near == 4) who.displayClientMessage(Component.translatable("msg.deadhorizon.stirs").withStyle(ChatFormatting.RED), true);
                if (who != null && a.near >= 12) {
                    a.near = 0;
                    Lairs.Heart.rise(l, a.altar, s, who);
                }
            }
        }
        if (l.getGameTime() % 10 == 0) for (Iterator<Map.Entry<BlockPos, Integer>> i = GLOWING.entrySet().iterator(); i.hasNext(); ) {
            var e = i.next();
            e.setValue(e.getValue() - 10);
            if (e.getValue() > 0) continue;
            BlockState s = l.getBlockState(e.getKey());
            if (s.is(DeadHorizon.HEIST_LASER.get())) l.setBlock(e.getKey(), s.setValue(Laser.SEEN, false), 2);
            i.remove();
        }
    }

    static void player(ServerPlayer p) {
        if (p.tickCount % 40 != 9) return;
        int k = inside(p.serverLevel(), p.blockPosition()), was = INSIDE.getOrDefault(p.getUUID(), -1);
        INSIDE.put(p.getUUID(), k);
        if (k < 0 || k == was) return;
        Net.to(p, new Net.Title("CẤM VÀO", NAMES[k - MUSEUM], HINTS[k - MUSEUM]));
        WorldData d = WorldData.get(p.serverLevel());
        d.stat(p, "heists", 1);
    }

    /** Digging through a wall is heard by everyone. */
    static void broke(ServerLevel l, ServerPlayer p, BlockPos at) {
        if (INSIDE.getOrDefault(p.getUUID(), -1) < 0 || p.isCreative() || l.getEntitiesOfClass(Guard.class, new AABB(at).inflate(30, 12, 30), g -> !g.statue()).isEmpty()) return;
        Guard.hear(l, Vec3.atCenterOf(at), 22);
        p.displayClientMessage(Component.translatable("msg.deadhorizon.loud").withStyle(ChatFormatting.YELLOW), true);
    }

    /** A chest of the place was opened for the first time. */
    static void opened(ServerPlayer p, BlockPos at, String table) {
        if (!table.contains("heist_relic")) return;
        ServerLevel l = p.serverLevel();
        BlockPos heart = altar(l, at);
        int k = table.charAt(table.length() - 1) - '0' + MUSEUM;
        WorldData d = WorldData.get(l);
        if (heart != null) {
            boolean known = false;
            for (long q : d.cleared) known |= q == heart.asLong();
            if (!known) d.cleared.add(heart.asLong());
            if (l.getBlockState(heart).getValue(Lairs.Heart.STAGE) < 2) {
                l.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2F, 0.8F);
                alarm(l, at, p);
            }
        }
        d.stolen |= 1 << (k - MUSEUM);
        d.setDirty();
        WaveManager.say(l, Component.translatable("msg.deadhorizon.robbed", p.getGameProfile().getName(), Component.translatable("poi.deadhorizon." + Lairs.ID[Math.min(CASTLE, k)])).withStyle(ChatFormatting.GOLD));
    }

    static void dust(ServerLevel l, BlockPos p, int r, int ticks) {
        for (BlockPos q : Lairs.scan(l, p, r, DeadHorizon.HEIST_LASER.get())) {
            BlockState s = l.getBlockState(q);
            if (q.distSqr(p) > r * r || GLOWING.size() > 1500) continue;
            if (!s.getValue(Laser.SEEN)) l.setBlock(q, s.setValue(Laser.SEEN, true), 2);
            GLOWING.put(q, ticks);
        }
        for (Block b : new Block[]{DeadHorizon.MINE.get(), DeadHorizon.LAIR_VENT.get()}) for (BlockPos q : Lairs.scan(l, p, r, b)) if (q.distSqr(p) < r * r) l.sendParticles(ParticleTypes.END_ROD, q.getX() + 0.5, q.getY() + 1.1, q.getZ() + 0.5, 3, 0.2, 0.1, 0.2, 0);
    }

    // ---------------------------------------------------------------- blocks

    /** Stands open until the siren howls. */
    public static class Gate extends Block {
        public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

        public Gate(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(OPEN, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(OPEN);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return s.getValue(OPEN) ? Shapes.empty() : Shapes.block();
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return s.getValue(OPEN) ? Shapes.empty() : Shapes.block();
        }

        @Override
        public boolean isPathfindable(BlockState s, BlockGetter g, BlockPos p, net.minecraft.world.level.pathfinder.PathComputationType t) {
            return s.getValue(OPEN);
        }

        @Override
        public boolean propagatesSkylightDown(BlockState s, BlockGetter g, BlockPos p) {
            return true;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            return s.getValue(OPEN) ? InteractionResult.PASS : lock(level, p, who, hand);
        }
    }

    /** Asks for a key first, then for a pick. */
    private static InteractionResult lock(Level level, BlockPos p, Player who, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(who instanceof ServerPlayer q)) return InteractionResult.sidedSuccess(level.isClientSide);
        ServerLevel l = q.serverLevel();
        if (GunItem.take(q, DeadHorizon.VAULT_KEY.get(), 1) > 0) unlock(l, p, q);
        else if (GunItem.count(q, DeadHorizon.LOCKPICK.get()) > 0) Net.to(q, new Net.Lock(p, l.getBlockState(p).is(DeadHorizon.HEIST_SAFE.get()) ? 4 : 3, false));
        else q.displayClientMessage(Component.translatable("msg.deadhorizon.locked"), true);
        return InteractionResult.CONSUME;
    }

    /** The answer of the small game with the needle. */
    static void picked(ServerPlayer p, BlockPos at, boolean ok) {
        ServerLevel l = p.serverLevel();
        if (p.blockPosition().distSqr(at) > 64 || !l.isLoaded(at) || GunItem.count(p, DeadHorizon.LOCKPICK.get()) == 0) return;
        if (ok) {
            unlock(l, at, p);
            return;
        }
        l.playSound(null, at, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1F, 1.2F);
        Guard.hear(l, Vec3.atCenterOf(at), 11);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(DeadHorizon.LOCKPICK.get())) {
            p.getInventory().getItem(i).hurtAndBreak(1, p, x -> {});
            break;
        }
    }

    private static void unlock(ServerLevel l, BlockPos p, ServerPlayer who) {
        BlockState s = l.getBlockState(p);
        if (s.is(DeadHorizon.HEIST_GATE.get())) {
            List<BlockPos> g = new ArrayList<>(List.of(p));
            for (int i = 0; i < g.size() && i < 60; i++) for (Direction d : Direction.values()) {
                BlockPos q = g.get(i).relative(d);
                if (!g.contains(q) && l.getBlockState(q).is(DeadHorizon.HEIST_GATE.get())) g.add(q);
            }
            gate(l, g, true);
        } else if (s.is(DeadHorizon.HEIST_SAFE.get())) {
            l.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, s.getValue(Safe.FACING)), 3);
            if (l.getBlockEntity(p) instanceof ChestBlockEntity c) c.setLootTable(DeadHorizon.rl("chests/heist_safe"), l.random.nextLong());
            l.playSound(null, p, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.3F);
            l.sendParticles(ParticleTypes.WAX_ON, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.05);
        }
    }

    public static class Safe extends Block {
        public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

        public Safe(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
            return s.setValue(FACING, r.rotate(s.getValue(FACING)));
        }

        @Override
        public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) {
            return s.rotate(m.getRotation(s.getValue(FACING)));
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            return lock(level, p, who, hand);
        }
    }

    /** A beam from wall to wall. The low one is jumped over, the high one passes over a crouching back. */
    public static class Laser extends Block {
        public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
        public static final BooleanProperty HIGH = BooleanProperty.create("high"), HIDDEN = BooleanProperty.create("hidden"), SEEN = BooleanProperty.create("seen");

        public Laser(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(HIGH, false).setValue(HIDDEN, false).setValue(SEEN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(AXIS, HIGH, HIDDEN, SEEN);
        }

        @Override
        public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
            boolean turn = r == net.minecraft.world.level.block.Rotation.CLOCKWISE_90 || r == net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
            return turn ? s.setValue(AXIS, s.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : s;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return Shapes.empty();
        }

        @Override
        public boolean isPathfindable(BlockState s, BlockGetter g, BlockPos p, net.minecraft.world.level.pathfinder.PathComputationType t) {
            return true;
        }

        @Override
        public void entityInside(BlockState s, Level level, BlockPos p, Entity e) {
            if (!(level instanceof ServerLevel l) || !(e instanceof ServerPlayer q) || q.isCreative() || q.isSpectator() || loud(l, p)) return;
            double y = p.getY() + (s.getValue(HIGH) ? 0.68 : 0.25), c = s.getValue(AXIS) == Direction.Axis.X ? p.getZ() + 0.5 : p.getX() + 0.5;
            AABB beam = s.getValue(AXIS) == Direction.Axis.X ? new AABB(p.getX(), y, c - 0.05, p.getX() + 1, y + 0.08, c + 0.05) : new AABB(c - 0.05, y, p.getZ(), c + 0.05, y + 0.08, p.getZ() + 1);
            if (!q.getBoundingBox().intersects(beam)) return;
            l.playSound(null, p, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2F, 1.8F);
            l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(0xFF2020).toVector3f(), 1.2F), q.getX(), y, q.getZ(), 12, 0.3, 0.05, 0.3, 0);
            alarm(l, p, q);
        }
    }

    /** Two of them, turned together. Alone there are ten seconds to run from one to the other. */
    public static class Wheel extends Block {
        public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty LIT = BlockStateProperties.LIT;

        public Wheel(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING, LIT);
        }

        @Override
        public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
            return s.setValue(FACING, r.rotate(s.getValue(FACING)));
        }

        @Override
        public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) {
            return s.rotate(m.getRotation(s.getValue(FACING)));
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(who instanceof ServerPlayer q)) return InteractionResult.sidedSuccess(level.isClientSide);
            ServerLevel l = q.serverLevel();
            long now = l.getGameTime();
            int others = 0;
            for (ServerPlayer o : l.players()) if (o.isAlive() && !o.isSpectator() && o.blockPosition().distSqr(p) < 60 * 60) others++;
            int window = others > 1 ? 50 : 200;
            WHEELS.put(p.immutable(), new Object[]{now, q.getUUID()});
            l.setBlock(p, s.setValue(LIT, true), 3);
            l.scheduleTick(p, this, window);
            l.playSound(null, p, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.2F, 0.6F);
            boolean both = false;
            List<BlockPos> all = Lairs.scan(l, p, 40, this);
            for (BlockPos o : all) {
                Object[] w = WHEELS.get(o);
                if (!o.equals(p) && w != null && now - (Long) w[0] <= window && now >= (Long) w[0]) both = true;
            }
            if (!both) {
                for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 50 * 50) o.displayClientMessage(Component.translatable(others > 1 ? "msg.deadhorizon.wheel_two" : "msg.deadhorizon.wheel_one").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
            int n = 0;
            for (BlockPos o : Lairs.scan(l, p, 40, DeadHorizon.SEAL_GATE.get())) {
                l.setBlock(o, Blocks.AIR.defaultBlockState(), 3);
                if (n++ % 6 == 0) Net.burst(l, Vec3.atCenterOf(o), 1, 0xFFD040, 1F);
            }
            l.playSound(null, p, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 3F, 0.5F);
            for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 60 * 60) o.sendSystemMessage(Component.translatable("msg.deadhorizon.bank_open").withStyle(ChatFormatting.GREEN));
            return InteractionResult.CONSUME;
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            if (s.getValue(LIT)) l.setBlock(p, s.setValue(LIT, false), 3);
        }
    }

    /** One book is red. Pulled, the whole shelf slides into the floor. */
    public static class Shelf extends Block {
        public static final BooleanProperty BOOK = BooleanProperty.create("book");

        public Shelf(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(BOOK, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BOOK);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            if (!s.getValue(BOOK)) return InteractionResult.PASS;
            if (level instanceof ServerLevel l) {
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -3, -3), p.offset(3, 3, 3))) if (l.getBlockState(q).is(this)) {
                    l.sendParticles(ParticleTypes.POOF, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
                    l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
                }
                l.playSound(null, p, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5F, 0.5F);
                who.displayClientMessage(Component.translatable("msg.deadhorizon.secret").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // ---------------------------------------------------------------- what is won stands in a chest

    /** A chest with a share for everyone in the list; others find a smaller one. */
    static void prize(ServerLevel l, BlockPos near, Map<UUID, List<ItemStack>> shares) {
        BlockPos at = null;
        for (int r = 1; r < 6 && at == null; r++) for (BlockPos q : BlockPos.betweenClosed(near.offset(-r, 0, -r), near.offset(r, 1, r))) {
            if (l.getBlockState(q).isAir() && l.getBlockState(q.above()).isAir() && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), Direction.UP) && l.getEntitiesOfClass(Player.class, new AABB(q)).isEmpty()) {
                at = q.immutable();
                break;
            }
        }
        if (at == null) at = near.above();
        l.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        if (l.getBlockEntity(at) instanceof ChestBlockEntity c) c.setLootTable(DeadHorizon.rl("chests/prize"), l.random.nextLong());
        WorldData d = WorldData.get(l);
        for (var e : shares.entrySet()) {
            List<ItemStack> all = Sorter.merge(e.getValue());
            ListTag list = new ListTag();
            for (int i = 0; i < all.size(); i++) {
                if (i >= 27) { // never lost
                    Block.popResource(l, at.above(), all.get(i));
                    continue;
                }
                CompoundTag t = all.get(i).save(new CompoundTag());
                t.putByte("Slot", (byte) i);
                list.add(t);
            }
            d.loot.put(l.dimension().location() + "/" + at.asLong() + "/" + e.getKey(), list);
        }
        d.setDirty();
        l.playSound(null, at, ModSounds.get("core.level"), SoundSource.BLOCKS, 2F, 1.2F);
        Net.burst(l, Vec3.atCenterOf(at).add(0, 0.6, 0), 5, 0xFFC040, 2.5F);
        for (ServerPlayer p : l.players()) if (shares.containsKey(p.getUUID())) {
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.prize").withStyle(ChatFormatting.GOLD));
            Net.to(p, new Net.Glow(List.of(at), Component.translatable("msg.deadhorizon.prize_here")));
        }
    }

    static String describe(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        StringBuilder b = new StringBuilder("in " + inside(l, p.blockPosition()) + " loud " + loud(l, p.blockPosition()) + " ");
        for (Guard g : l.getEntitiesOfClass(Guard.class, p.getBoundingBox().inflate(64))) b.append(g.describe());
        return b.toString();
    }
}
