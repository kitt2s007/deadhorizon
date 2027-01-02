package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Machines for the base. */
public final class Devices {
    public enum Type { HUB, PRESS, GATE, SHIELD, BELL, CASE }

    private static final Map<Type, Map<BlockPos, Long>> SEEN = new EnumMap<>(Type.class);
    private static final boolean[] SHOWN = new boolean[10];
    private static long looked = -999, rang = -9999;

    private Devices() {}

    private static List<BlockPos> awake(ServerLevel l, Type t) {
        List<BlockPos> out = new ArrayList<>();
        long now = l.getGameTime();
        for (var e : SEEN.getOrDefault(t, Map.of()).entrySet()) if (now - e.getValue() < 60 && now >= e.getValue()) out.add(e.getKey());
        return out;
    }

    static List<BlockPos> hubs(ServerLevel l) {
        return awake(l, Type.HUB);
    }

    static void reset() {
        SEEN.clear();
        SHELLS.clear();
        java.util.Arrays.fill(SHOWN, false);
        looked = rang = -9999;
    }

    /** A relic that stands behind glass works for everyone at home, a little. */
    static boolean shown(ServerLevel any, int relic) {
        ServerLevel l = any.getServer().overworld();
        long now = l.getGameTime();
        if (now - looked > 40 || now < looked) {
            looked = now;
            java.util.Arrays.fill(SHOWN, false);
            WorldData d = WorldData.get(l);
            for (BlockPos p : awake(l, Type.CASE)) if (d.core != null && p.distSqr(d.core) < Math.pow(CoreBlock.radius(d.coreLevel), 2) && l.isLoaded(p) && l.getBlockEntity(p) instanceof DeviceEntity e && e.item.getItem() instanceof Loot9.Relic r) SHOWN[r.k] = true;
        }
        return SHOWN[relic];
    }

    // ---------------------------------------------------------------- the four new turrets

    private record Shell(ServerLevel level, Vec3 at, long when, float damage) {}

    private static final List<Shell> SHELLS = new ArrayList<>();

    static void tick(ServerLevel l) {
        long now = l.getGameTime();
        for (Iterator<Shell> i = SHELLS.iterator(); i.hasNext(); ) {
            Shell s = i.next();
            if (s.level != l) continue;
            long left = s.when - now;
            if (left > 0) {
                if (left < 9) l.sendParticles(ParticleTypes.LARGE_SMOKE, s.at.x, s.at.y + left * 3, s.at.z, 4, 0.1, 0.5, 0.1, 0.01);
                continue;
            }
            i.remove();
            Blast.at(l, s.at, 4.2, s.damage, null, false);
        }
    }

    static void turret(ServerLevel s, BlockPos pos, SentryBlockEntity be, SentryBlock.Kind kind, long t) {
        Vec3 from = Vec3.atBottomCenterOf(pos).add(0, 1.15, 0);
        WorldData d = WorldData.get(s);
        AABB box = new AABB(pos).inflate(kind.range);
        switch (kind) {
            case MORTAR -> {
                if (t % 50 != 0) return;
                LivingEntity best = null;
                int most = 0;
                for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, box, x -> x instanceof Enemy && x.isAlive() && !(x instanceof Guard) && !(x instanceof HordeZombie z && (z.asleep() || z.digging())))) {
                    double far = e.distanceToSqr(from);
                    if (far < 64 || far > kind.range * kind.range || s.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, e.getBlockX(), e.getBlockZ()) > e.getY() + 3) continue;
                    int n = s.getEntitiesOfClass(HordeZombie.class, e.getBoundingBox().inflate(3.5), LivingEntity::isAlive).size() + 1;
                    if (n > most) {
                        most = n;
                        best = e;
                    }
                }
                if (best == null) return;
                aim(be, from, best.position().add(0, 14, 0));
                be.ammo--;
                fired(s, pos, be);
                SHELLS.add(new Shell(s, best.position().add(best.getDeltaMovement().multiply(14, 0, 14)), s.getGameTime() + 24, 42F + d.coreLevel * 9F));
                s.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, from.x, from.y + 0.6, from.z, 12, 0.2, 0.3, 0.2, 0.02);
                s.playSound(null, pos, ModSounds.get("gun.launcher"), SoundSource.BLOCKS, 1.6F, 0.6F);
            }
            case FROST -> {
                if (be.ammo <= 0 || t % 10 != 0) return;
                int n = 0;
                for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, box, x -> x instanceof Enemy && x.isAlive() && x.distanceToSqr(from) < kind.range * kind.range)) {
                    if (n++ > 24) break;
                    boolean heavy = e instanceof HordeZombie z && z.kind.heavy();
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, heavy ? 1 : 3, false, false));
                    if (n == 1) aim(be, from, e.getBoundingBox().getCenter());
                    s.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 0.8, e.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
                }
                if (n == 0) return;
                fired(s, pos, be);
                if (t % 40 == 0) s.playSound(null, pos, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 0.5F, 0.7F);
            }
            case HEAL -> {
                if (be.ammo <= 0 || t % 40 != 0) return;
                boolean any = false;
                for (LivingEntity e : s.getEntitiesOfClass(LivingEntity.class, box, x -> (x instanceof ServerPlayer p && !Downed.is(p) || x instanceof Survivor) && x.isAlive() && x.getHealth() < x.getMaxHealth())) {
                    e.heal(1.5F + d.coreLevel * 0.1F);
                    Net.beam(s, -1, from, List.of(e.getBoundingBox().getCenter()), 0x7CFF9A, 0.05F);
                    s.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 1, 0.1, 0, 0.1, 0);
                    aim(be, from, e.getBoundingBox().getCenter());
                    any = true;
                }
                if (any) fired(s, pos, be);
            }
            case MAGNET -> {
                if (be.ammo <= 0 || t % 4 != 0) return;
                int n = 0;
                Vec3 mid = Vec3.atBottomCenterOf(pos);
                for (HordeZombie e : s.getEntitiesOfClass(HordeZombie.class, box, x -> x.isAlive() && !x.kind.heavy() && !x.asleep() && !x.digging())) {
                    Vec3 v = mid.subtract(e.position());
                    double far = v.horizontalDistance();
                    if (far < 2.2 || far > kind.range || n++ > 30) continue;
                    e.setDeltaMovement(e.getDeltaMovement().add(v.x / far * 0.13, 0, v.z / far * 0.13));
                    e.hurtMarked = true;
                    if (t % 20 == 0) s.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1, e.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
                    if (n == 1) aim(be, from, e.getBoundingBox().getCenter());
                }
                if (n > 0 && t % 20 == 0) {
                    fired(s, pos, be);
                    s.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.8F, 1.6F);
                }
            }
            default -> {
            }
        }
    }

    private static void aim(SentryBlockEntity be, Vec3 from, Vec3 at) {
        Vec3 dir = at.subtract(from).normalize();
        be.yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90F;
        be.pitch = (float) (-Math.asin(dir.y) * Mth.RAD_TO_DEG);
    }

    private static void fired(ServerLevel s, BlockPos pos, SentryBlockEntity be) {
        be.shots++;
        be.setChanged();
        s.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), 2);
    }

    // ---------------------------------------------------------------- machines with a memory

    static void bell(ServerLevel l, BlockPos at) {
        WorldData d = WorldData.get(l);
        List<BlockPos> bells = awake(l, Type.BELL);
        long now = l.getGameTime();
        if (bells.isEmpty() || d.core == null || now - rang < 160 && now >= rang) return;
        rang = now;
        for (BlockPos b : bells) l.playSound(null, b, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4F, 0.8F);
        Component c = Component.translatable("msg.deadhorizon.bell", Component.translatable("dir.deadhorizon." + WaveManager.compass(Math.atan2(at.getZ() - d.core.getZ(), at.getX() - d.core.getX())))).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : l.players()) if (d.inBase(p)) {
            p.displayClientMessage(c, true);
            Net.to(p, new Net.Glow(List.of(at), Component.translatable("msg.deadhorizon.bell_here")));
        }
    }

    private static final String[] MADE = {"ammo_9mm", "ammo_12ga", "ammo_556", "ammo_762", "ammo_magnum", "ammo_50"};
    private static final int[] GIVES = {30, 12, 32, 24, 12, 4};

    public static class DeviceEntity extends BlockEntity {
        public ItemStack item = ItemStack.EMPTY;
        int steel, mode, work;

        public DeviceEntity(BlockPos p, BlockState s) {
            super(DeadHorizon.DEVICE_BE.get(), p, s);
        }

        Type type() {
            return getBlockState().getBlock() instanceof Device d ? d.type : Type.BELL;
        }

        Item made() {
            return DeadHorizon.ALL.get(MADE[mode]).get();
        }

        @Override
        protected void saveAdditional(CompoundTag t) {
            super.saveAdditional(t);
            if (!item.isEmpty()) t.put("Item", item.save(new CompoundTag()));
            t.putInt("Steel", steel);
            t.putInt("Mode", mode);
        }

        @Override
        public void load(CompoundTag t) {
            super.load(t);
            item = t.contains("Item") ? ItemStack.of(t.getCompound("Item")) : ItemStack.EMPTY;
            steel = t.getInt("Steel");
            mode = Math.floorMod(t.getInt("Mode"), MADE.length);
        }

        @Override
        public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        static void tick(Level level, BlockPos p, BlockState s, DeviceEntity e) {
            if (!(level instanceof ServerLevel l)) return;
            long t = l.getGameTime();
            Type type = e.type();
            if (DeadHorizon.isOverworld(l) && (t + p.getX()) % 20 == 0) SEEN.computeIfAbsent(type, x -> new HashMap<>()).put(p.immutable(), t);
            if (type == Type.PRESS && e.steel > 0 && t % 20 == 0) {
                l.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 3, 0.2, 0.05, 0.2, 0.01);
                if (++e.work < 4) return;
                e.work = 0;
                e.steel--;
                e.setChanged();
                l.playSound(null, p, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.25F, 1.7F);
                ItemStack out = new ItemStack(e.made(), GIVES[e.mode]);
                for (var c : Supply.chests(l, p, 6)) {
                    out = net.minecraft.world.level.block.entity.HopperBlockEntity.addItem(null, c, out, Direction.DOWN);
                    if (out.isEmpty()) return;
                }
                Block.popResource(l, p.above(), out);
            }
            if (type == Type.SHIELD && t % 4 == 0) {
                WorldData d = WorldData.get(l);
                if (d.core == null || d.shieldUntil <= t || d.core.distSqr(p) > 90 * 90) return;
                Vec3 c = Vec3.atCenterOf(d.core);
                for (int i = 0; i < 26; i++) {
                    double a = l.random.nextDouble() * Math.PI * 2, b = Math.acos(l.random.nextDouble());
                    l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(0x50C8FF).toVector3f(), 1.4F), c.x + Math.cos(a) * Math.sin(b) * 3.4, c.y - 0.4 + Math.cos(b) * 3.4, c.z + Math.sin(a) * Math.sin(b) * 3.4, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    public static class Device extends BaseEntityBlock {
        private static final VoxelShape PAD = Block.box(0, 0, 0, 16, 4, 16);
        public final Type type;

        public Device(Type t, Properties p) {
            super(p);
            type = t;
        }

        @Override
        public RenderShape getRenderShape(BlockState s) {
            return RenderShape.MODEL;
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
            return type == Type.GATE ? PAD : super.getShape(s, g, p, c);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
            return new DeviceEntity(p, s);
        }

        @Nullable
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
            return level.isClientSide ? null : createTickerHelper(t, DeadHorizon.DEVICE_BE.get(), DeviceEntity::tick);
        }

        @Nullable
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            if (c.getLevel() instanceof ServerLevel l && type == Type.GATE && !DeadHorizon.isOverworld(l)) {
                if (c.getPlayer() != null) c.getPlayer().displayClientMessage(Component.translatable("msg.deadhorizon.map_over"), true);
                return null;
            }
            return super.getStateForPlacement(c);
        }

        @Override
        public void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moving) {
            super.onPlace(s, level, p, old, moving);
            if (type != Type.GATE || !(level instanceof ServerLevel l) || old.is(this)) return;
            WorldData d = WorldData.get(l);
            if (!d.gates.contains(p.asLong())) d.gates.add(p.asLong());
            d.setDirty();
            WaveManager.say(l, Component.translatable(d.gates.size() % 2 == 0 ? "msg.deadhorizon.gate_pair" : "msg.deadhorizon.gate_one").withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean moving) {
            if (level instanceof ServerLevel l && !next.is(this)) {
                if (level.getBlockEntity(p) instanceof DeviceEntity e) {
                    if (!e.item.isEmpty()) popResource(level, p, e.item);
                    for (int n = e.steel; n > 0; n -= 64) popResource(level, p, new ItemStack(DeadHorizon.STEEL.get(), Math.min(64, n)));
                }
                if (type == Type.GATE) {
                    WorldData d = WorldData.get(l);
                    int i = d.gates.indexOf(p.asLong());
                    if (i >= 0) { // the one left behind waits for the next gate
                        Long other = (i ^ 1) < d.gates.size() ? d.gates.get(i ^ 1) : null;
                        d.gates.remove(p.asLong());
                        if (other != null) {
                            d.gates.remove(other);
                            d.gates.add(other);
                        }
                        d.setDirty();
                    }
                }
                var m = SEEN.get(type);
                if (m != null) m.remove(p);
            }
            super.onRemove(s, level, p, next, moving);
        }

        @Override
        public void stepOn(Level level, BlockPos p, BlockState s, Entity who) {
            if (type != Type.GATE || !(who instanceof ServerPlayer q) || !(level instanceof ServerLevel l)) return;
            CompoundTag t = q.getPersistentData();
            long now = l.getGameTime(), was = t.getLong("dhGateAt");
            int n = now - was > 6 || now < was ? 0 : t.getInt("dhGate");
            t.putLong("dhGateAt", now);
            t.putInt("dhGate", n < 0 ? n : n + 1);
            if (n < 0) return;
            if (n % 3 == 0) l.sendParticles(ParticleTypes.PORTAL, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.3);
            if (n < 26) return;
            t.putInt("dhGate", -1);
            WorldData d = WorldData.get(l);
            int i = d.gates.indexOf(p.asLong());
            if (i < 0 || (i ^ 1) >= d.gates.size()) {
                q.displayClientMessage(Component.translatable("msg.deadhorizon.gate_one"), true);
                return;
            }
            BlockPos to = BlockPos.of(d.gates.get(i ^ 1));
            l.getChunk(to);
            if (!(l.getBlockState(to).getBlock() instanceof Device x) || x.type != Type.GATE) {
                d.gates.remove(to.asLong());
                d.setDirty();
                return;
            }
            l.playSound(null, p, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 0.8F);
            q.teleportTo(l, to.getX() + 0.5, to.getY() + 0.3, to.getZ() + 0.5, q.getYRot(), q.getXRot());
            t.putLong("dhGateAt", now + 1);
            l.playSound(null, to, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 1F);
            Net.burst(l, Vec3.atCenterOf(to), 1, 0xB060FF, 2F);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || who.getItemInHand(hand).is(DeadHorizon.WRENCH.get()) || type == Type.GATE) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel l) || !(level.getBlockEntity(p) instanceof DeviceEntity e) || !(who instanceof ServerPlayer q)) return InteractionResult.sidedSuccess(level.isClientSide);
            ItemStack held = q.getMainHandItem();
            switch (type) {
                case HUB -> {
                    int n = 0, low = 0;
                    for (var x : SentryBlockEntity.POSTS.entrySet()) if (l.getGameTime() - x.getValue() < 100 && l.getBlockEntity(x.getKey()) instanceof SentryBlockEntity t && t.kind().food() != null) {
                        n++;
                        if (t.ammo < t.kind().capacity / 4) low++;
                    }
                    int ammo = 0;
                    for (var c : Supply.chests(l, p, 16)) for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(DeadHorizon.AMMO_556.get())) ammo += c.getItem(i).getCount();
                    q.displayClientMessage(Component.translatable("msg.deadhorizon.hub", n, low, ammo + WorldData.get(l).countStored(DeadHorizon.AMMO_556.get())), false);
                }
                case PRESS -> {
                    if (held.is(DeadHorizon.STEEL.get())) {
                        int n = Math.min(held.getCount(), 256 - e.steel);
                        held.shrink(n);
                        e.steel += n;
                    } else e.mode = (e.mode + 1) % MADE.length;
                    e.setChanged();
                    l.playSound(null, p, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1.4F);
                    q.displayClientMessage(Component.translatable("msg.deadhorizon.press", e.made().getDescription(), GIVES[e.mode], e.steel), true);
                }
                case SHIELD -> {
                    WorldData d = WorldData.get(l);
                    long now = l.getGameTime();
                    if (d.core == null || !d.inBase(q)) q.displayClientMessage(Component.translatable("msg.deadhorizon.shield_home"), true);
                    else if (d.shieldUntil > now) q.displayClientMessage(Component.translatable("msg.deadhorizon.shield_on", (d.shieldUntil - now) / 20), true);
                    else if (d.shieldReady > now) q.displayClientMessage(Component.translatable("msg.deadhorizon.shield_wait", (d.shieldReady - now) / 20), true);
                    else {
                        List<Cost> cost = Cost.of(DeadHorizon.CRYSTAL.get(), 4);
                        if (!Cost.pay(q, cost)) q.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(cost)), true);
                        else {
                            d.shieldUntil = now + 400;
                            d.shieldReady = now + 400 + 3600;
                            d.setDirty();
                            l.playSound(null, d.core, ModSounds.get("core.level"), SoundSource.BLOCKS, 3F, 0.6F);
                            Net.burst(l, Vec3.atCenterOf(d.core), 1, 0x50C8FF, 5F);
                            WaveManager.say(l, Component.translatable("msg.deadhorizon.shield", q.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
                        }
                    }
                }
                case BELL -> l.playSound(null, p, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2F, 1F);
                case CASE -> {
                    if (e.item.isEmpty() && held.getItem() instanceof Loot9.Relic) e.item = held.split(1);
                    else if (!e.item.isEmpty() && held.isEmpty()) {
                        q.setItemInHand(hand, e.item);
                        e.item = ItemStack.EMPTY;
                    } else {
                        q.displayClientMessage(Component.translatable(e.item.isEmpty() ? "msg.deadhorizon.case_empty" : "msg.deadhorizon.case_full"), true);
                        return InteractionResult.CONSUME;
                    }
                    looked = -999;
                    e.setChanged();
                    l.sendBlockUpdated(p, s, s, 3);
                    l.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.8F);
                }
                default -> {
                }
            }
            return InteractionResult.CONSUME;
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
            if (type == Type.GATE && r.nextInt(2) == 0) level.addParticle(ParticleTypes.PORTAL, p.getX() + r.nextDouble(), p.getY() + 0.3, p.getZ() + r.nextDouble(), 0, 0.4, 0);
        }
    }

    // ---------------------------------------------------------------- plates and walls

    /** Throws the dead back the way it points. */
    public static class Pusher extends HorizontalDirectionalBlock {
        public Pusher(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
        }

        @Override
        public void stepOn(Level level, BlockPos p, BlockState s, Entity e) {
            if (level.isClientSide || !(e instanceof Enemy) || e instanceof HordeZombie z && z.kind.heavy()) return;
            Direction d = s.getValue(FACING);
            e.setDeltaMovement(d.getStepX() * 0.62, Math.max(0.05, e.getDeltaMovement().y), d.getStepZ() * 0.62);
            e.hurtMarked = true;
        }
    }

    /** Burns the dead and nobody else. One click turns the whole floor on or off. */
    public static class LavaFloor extends Block {
        public static final BooleanProperty LIT = BooleanProperty.create("lit");

        public LavaFloor(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(LIT);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player who, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || who.getItemInHand(hand).is(asItem())) return InteractionResult.PASS;
            if (!level.isClientSide) {
                boolean on = !s.getValue(LIT);
                ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(p));
                int n = 0;
                level.setBlock(p, s.setValue(LIT, on), 3);
                while (!todo.isEmpty() && n < 400) {
                    BlockPos q = todo.poll();
                    for (Direction d : Direction.values()) {
                        BlockPos o = q.relative(d);
                        BlockState x = level.getBlockState(o);
                        if (!x.is(this) || x.getValue(LIT) == on) continue;
                        level.setBlock(o, x.setValue(LIT, on), 3);
                        todo.add(o);
                        n++;
                    }
                }
                level.playSound(null, p, on ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1F, 0.8F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void stepOn(Level level, BlockPos p, BlockState s, Entity e) {
            if (!(level instanceof ServerLevel l) || !s.getValue(LIT) || !(e instanceof Enemy) || !(e instanceof LivingEntity x) || e.tickCount % 10 != 0) return;
            x.invulnerableTime = 0;
            x.hurt(l.damageSources().hotFloor(), 7F + WorldData.get(l).coreLevel * 1.5F);
            x.invulnerableTime = 0;
            x.setSecondsOnFire(3);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
            if (s.getValue(LIT) && r.nextInt(3) == 0) level.addParticle(ParticleTypes.LAVA, p.getX() + r.nextDouble(), p.getY() + 1.05, p.getZ() + r.nextDouble(), 0, 0, 0);
        }
    }

    /** Closes its own cracks. */
    public static class HealWall extends WallBlock {
        public HealWall(Properties p) {
            super(5, 1300, 3, p);
        }

        @Override
        public void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moving) {
            super.onPlace(s, level, p, old, moving);
            if (!old.is(this)) level.scheduleTick(p, this, 100 + level.random.nextInt(40));
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            WorldData d = WorldData.get(l);
            int lost = d.damageAt(p);
            if (lost > 0) {
                lost = Math.max(0, lost - maxHp() / 16);
                if (lost == 0) d.clearDamage(p);
                else d.setDamage(p, lost);
                BlockState next = cracked(s, lost / (float) maxHp());
                if (next != s) l.setBlock(p, next, 2);
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.55, 0.4, 0.55, 0);
            }
            l.scheduleTick(p, this, 100 + r.nextInt(20));
        }
    }
}
