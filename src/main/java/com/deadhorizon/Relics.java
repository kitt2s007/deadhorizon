package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What people left behind in the ruins: stains, bodies to search, safes to crack and notes to follow. */
public final class Relics {
    private Relics() {}

    /** Most places of the open world stand in a yard of their own; the plain ones belong to the story. */
    private static java.util.Optional<net.minecraft.core.Holder.Reference<Structure>> find(net.minecraft.core.Registry<Structure> reg, String place) {
        var big = reg.getHolder(ResourceKey.create(Registries.STRUCTURE, DeadHorizon.rl(place + "_big")));
        return big.isPresent() ? big : reg.getHolder(ResourceKey.create(Registries.STRUCTURE, DeadHorizon.rl(place)));
    }

    static BlockPos locate(ServerPlayer p, String place, int reach) {
        ServerLevel level = p.serverLevel();
        var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var holder = find(reg, place);
        if (holder.isEmpty()) return null;
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), p.blockPosition(), reach, false);
        return found == null ? null : found.getFirst();
    }

    static void guide(ServerPlayer p, String place) {
        BlockPos at = locate(p, place, 10);
        if (at == null) {
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.throne_far", Component.translatable("poi.deadhorizon." + place)).withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        double dx = at.getX() - p.getX(), dz = at.getZ() - p.getZ();
        Net.to(p, new Net.Way(at.getX() + 8, at.getZ() + 8, place));
        p.sendSystemMessage(Component.translatable("msg.deadhorizon.throne", Component.translatable("poi.deadhorizon." + place), (int) Math.hypot(dx, dz),
                Component.translatable("dir.deadhorizon." + WaveManager.compass(Math.atan2(dz, dx)))).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    static List<ItemStack> roll(ServerLevel level, BlockPos pos, Player p, String table) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withOptionalParameter(LootContextParams.THIS_ENTITY, p).create(LootContextParamSets.CHEST);
        List<ItemStack> out = level.getServer().getLootData().getLootTable(DeadHorizon.rl("chests/" + table)).getRandomItems(params);
        int luck = WaveManager.areaTier(level, pos) + (table.equals("vault") ? 3 : 0);
        out.forEach(s -> Arms.roll(s, level.random, luck));
        return out;
    }

    /** Blood and litter on the floor. */
    public static class Decal extends Block {
        private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 0.5, 16);

        public Decal(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return FLAT;
        }

        @Override
        public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
            return !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty();
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState next, LevelAccessor l, BlockPos p, BlockPos np) {
            return d != Direction.DOWN || canSurvive(s, l, p) ? s : Blocks.AIR.defaultBlockState();
        }
    }

    /** Someone who did not make it. Can be searched once. */
    public static class Remains extends Decal {
        public static final BooleanProperty SEARCHED = BooleanProperty.create("searched");
        private static final VoxelShape LOW = Block.box(1, 0, 1, 15, 4, 15);

        public Remains(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(SEARCHED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING, SEARCHED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection()).setValue(SEARCHED, true);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return LOW;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (s.getValue(SEARCHED)) return InteractionResult.PASS;
            if (level instanceof ServerLevel l) {
                l.setBlock(p, s.setValue(SEARCHED, true), 3);
                l.playSound(null, p, SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.BLOCKS, 0.9F, 0.7F);
                List<ItemStack> found = roll(l, p, player, "remains");
                found.forEach(i -> popResource(l, p, i));
                player.displayClientMessage(Component.translatable(found.isEmpty() ? "msg.deadhorizon.search_none" : "msg.deadhorizon.search"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** Sandbags and boards: thin along one axis. */
    public static class Thin extends Block implements Sturdy {
        private final boolean bags;

        public Thin(boolean bags, Properties p) {
            super(p);
            this.bags = bags;
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_AXIS);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, c.getHorizontalDirection().getClockWise().getAxis());
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            boolean x = s.getValue(BlockStateProperties.HORIZONTAL_AXIS) == Direction.Axis.X;
            int a = bags ? 3 : 7, h = bags ? 13 : 16;
            return x ? Block.box(0, 0, a, 16, h, 16 - a) : Block.box(a, 0, 0, 16 - a, h, 16);
        }

        @Override
        public int maxHp() {
            return bags ? 260 : 90;
        }

        @Override
        public int requiredTier() {
            return 1;
        }

        @Override
        public void onRemove(BlockState s, Level level, BlockPos p, BlockState next, boolean m) {
            if (level instanceof ServerLevel l && !next.is(this)) WorldData.get(l).clearDamage(p);
            super.onRemove(s, level, p, next, m);
        }
    }

    public static class Poster extends Block {
        public Poster(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return c.getClickedFace().getAxis().isVertical() ? null : defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getClickedFace());
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return switch (s.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
                case NORTH -> Block.box(0, 0, 15, 16, 16, 16);
                case SOUTH -> Block.box(0, 0, 0, 16, 16, 1);
                case WEST -> Block.box(15, 0, 0, 16, 16, 16);
                default -> Block.box(0, 0, 0, 1, 16, 16);
            };
        }

        @Override
        public BlockState updateShape(BlockState s, Direction d, BlockState next, LevelAccessor l, BlockPos p, BlockPos np) {
            return d == s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite() && next.isAir() ? Blocks.AIR.defaultBlockState() : s;
        }
    }

    /** Takes 25 seconds to crack, and everyone nearby hears it. */
    public static class Vault extends Block {
        public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
        private static final int TIME = 25;
        private static final Map<BlockPos, int[]> RUNNING = new HashMap<>(); // seconds done, seconds alone

        public Vault(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(STAGE, 0));
        }

        static void reset() {
            RUNNING.clear();
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING, STAGE);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (s.getValue(STAGE) != 0) return InteractionResult.PASS;
            if (level instanceof ServerLevel l) {
                l.setBlock(p, s.setValue(STAGE, 1), 3);
                RUNNING.put(p.immutable(), new int[2]);
                l.scheduleTick(p, this, 20);
                l.playSound(null, p, ModSounds.get("siren"), SoundSource.BLOCKS, 3F, 1.2F);
                tell(l, p, Component.translatable("msg.deadhorizon.vault_start", TIME).withStyle(ChatFormatting.RED), false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        private static void tell(ServerLevel l, BlockPos p, Component c, boolean bar) {
            for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 40 * 40) o.displayClientMessage(c, bar);
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            if (s.getValue(STAGE) != 1) return;
            int[] t = RUNNING.computeIfAbsent(p.immutable(), k -> new int[2]);
            Player near = null;
            for (ServerPlayer o : l.players()) if (!o.isSpectator() && o.isAlive() && !Downed.is(o) && o.blockPosition().distSqr(p) < 64) near = o;
            if (near == null) {
                if (++t[1] > 20) { // walked away: the lock snaps shut again
                    RUNNING.remove(p);
                    l.setBlock(p, s.setValue(STAGE, 0), 3);
                    tell(l, p, Component.translatable("msg.deadhorizon.vault_reset"), true);
                    return;
                }
                tell(l, p, Component.translatable("msg.deadhorizon.vault_near").withStyle(ChatFormatting.RED), true);
            } else {
                t[1] = 0;
                t[0]++;
                tell(l, p, Component.translatable("msg.deadhorizon.vault", t[0] * 100 / TIME).withStyle(ChatFormatting.GOLD), true);
                l.playSound(null, p, ModSounds.get("lure"), SoundSource.BLOCKS, 1.2F, 0.8F + t[0] * 0.02F);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 8, 0.5, 0.4, 0.5, 0.1);
                int tier = Math.max(WaveManager.areaTier(l, p), WaveManager.campTier(WaveManager.day(l)));
                if (t[0] == 3 || t[0] == 12 || t[0] == 20) {
                    HordeZombie.wakeAround(l, Vec3.atCenterOf(p), 40);
                    WaveManager.spawnRunnersAround(l, p, 3 + tier, tier);
                }
            }
            if (t[0] < TIME) {
                l.scheduleTick(p, this, 20);
                return;
            }
            RUNNING.remove(p);
            l.setBlock(p, s.setValue(STAGE, 2), 3);
            l.playSound(null, p, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.6F);
            Direction out = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            Map<java.util.UUID, List<ItemStack>> shares = new java.util.HashMap<>();
            for (ServerPlayer o : l.players()) // one share for everybody who held the room
                if (!o.isSpectator() && o.blockPosition().distSqr(p) < 24 * 24) {
                    List<ItemStack> mine = new java.util.ArrayList<>(roll(l, p, o, "vault"));
                    if (l.random.nextInt(5) == 0) mine.add(Arms.legend(l.random));
                    shares.put(o.getUUID(), mine);
                }
            if (!shares.isEmpty()) Heist.prize(l, p.relative(out), shares);
            tell(l, p, Component.translatable("msg.deadhorizon.vault_open").withStyle(ChatFormatting.GREEN), false);
        }
    }

    /** A page with a story. Reading it for the first time marks a place on the map. */
    public static class Note extends Item {
        public static final int COUNT = 14;
        /** The place each note talks about. */
        private static final String[] PLACES = {"hospital", "lab", "bank", "plane_crash", "bunker", "military_camp", "refugee_center", "train_wreck", "prison", "skyscraper", "cargo_ship", "field_clinic", "broken_highway", "checkpoint"};

        public Note() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (p instanceof ServerPlayer sp) {
                var tag = s.getOrCreateTag();
                if (!tag.contains("Id")) tag.putInt("Id", level.random.nextInt(COUNT));
                int id = Math.floorMod(tag.getInt("Id"), COUNT);
                Net.to(sp, new Net.Page(id));
                if (!tag.getBoolean("Read")) {
                    tag.putBoolean("Read", true);
                    mark(sp, PLACES[id]);
                }
            }
            level.playSound(p, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.9F);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        static void mark(ServerPlayer p, String place) {
            ServerLevel level = p.serverLevel();
            if (!DeadHorizon.isOverworld(level)) {
                guide(p, level.dimension() == Level.NETHER ? "ash_throne" : "void_throne");
                return;
            }
            var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var holder = find(reg, place);
            if (holder.isEmpty()) return;
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), p.blockPosition(), place.equals("undercity") ? 60 : 12, false);
            if (found == null) return;
            BlockPos at = found.getFirst();
            WorldData d = WorldData.get(level);
            Pois.Poi poi = null;
            for (Pois.Poi q : d.pois) if (q.id.equals(place) && Math.abs(q.x - at.getX()) < 64 && Math.abs(q.z - at.getZ()) < 64) poi = q;
            if (poi == null) d.pois.add(poi = new Pois.Poi(place, at.getX() + 8, at.getZ() + 8, true, p.level().dimension().location().getPath()));
            poi.found = true;
            d.setDirty();
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) Net.sendPois(o, d, "");
            double dx = poi.x - p.getX(), dz = poi.z - p.getZ();
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.note", Component.translatable("poi.deadhorizon." + place), (int) Math.hypot(dx, dz),
                    Component.translatable("dir.deadhorizon." + WaveManager.compass(Math.atan2(dz, dx)))).withStyle(ChatFormatting.GOLD));
        }

        @Override
        public void appendHoverText(ItemStack s, Level level, List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            if (s.hasTag() && s.getTag().getBoolean("Read")) lines.add(Component.translatable("tip.deadhorizon.note_read").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static void openPage(int id) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.deadhorizon.client.ClientHooks.openNote(id));
    }
}
