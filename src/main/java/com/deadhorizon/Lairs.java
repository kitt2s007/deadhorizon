package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Five places that a drawn map leads to: a riddle, a lord behind a gate, and a room full of treasure. */
public final class Lairs {
    public static final int BLOOD = 0, STEEL = 1, ICE = 2, FIRE = 3, HIVE = 4;
    public static final String[] ID = {"blood_hospital", "steel_fort", "ice_tower", "hell_factory", "hive", "night_museum", "central_bank", "blood_castle"};
    public static final ZombieType[] LORD = {ZombieType.MAD_DOCTOR, ZombieType.STEEL_GENERAL, ZombieType.ICE_QUEEN, ZombieType.FURNACE, ZombieType.SWARM_MOTHER, ZombieType.CURATOR, ZombieType.GOLD_KEEPER, ZombieType.BLOOD_COUNT};
    /** Core level needed to draw the map. */
    public static final int[] CORE = {5, 6, 7, 8, 9, 5, 7, 8};
    public static final int[] COLOR = {0xFF3048, 0xB8C4D0, 0x9FE4FF, 0xFF8A2A, 0xC040FF, 0x8FA8FF, 0xFFD040, 0xFF2048};
    /** The order of the lights in the tower, written on its fourth floor. */
    private static final int[] ORDER = {2, 0, 3, 1};
    private static final int[] LAMPS = {3, 4, 4, 3, 4};
    private static final int TIMED = 1800;

    private Lairs() {}

    public static List<Cost> price(int k) {
        return switch (k) {
            case 0 -> Cost.of(Items.PAPER, 4, Items.COMPASS, 1, DeadHorizon.CRYSTAL.get(), 6, DeadHorizon.MAP_PIECE.get(), 1);
            case 1 -> Cost.of(Items.PAPER, 4, Items.COMPASS, 1, DeadHorizon.CRYSTAL.get(), 10, DeadHorizon.MAP_PIECE.get(), 2);
            case 2 -> Cost.of(Items.PAPER, 4, Items.COMPASS, 1, DeadHorizon.CRYSTAL.get(), 14, DeadHorizon.MAP_PIECE.get(), 3);
            case 3 -> Cost.of(Items.PAPER, 4, Items.COMPASS, 1, DeadHorizon.CRYSTAL.get(), 18, DeadHorizon.MAP_PIECE.get(), 4);
            case 5 -> Cost.of(Items.PAPER, 6, Items.COMPASS, 1, DeadHorizon.CRYSTAL.get(), 12, DeadHorizon.MAP_PIECE.get(), 2);
            case 6 -> Cost.of(Items.PAPER, 6, Items.GOLD_INGOT, 12, DeadHorizon.CRYSTAL.get(), 18, DeadHorizon.MAP_PIECE.get(), 3);
            case 7 -> Cost.of(Items.PAPER, 6, Items.BOOK, 4, DeadHorizon.CRYSTAL.get(), 24, DeadHorizon.MAP_PIECE.get(), 4);
            default -> Cost.of(DeadHorizon.TROPHY[0].get(), 1, DeadHorizon.TROPHY[1].get(), 1, DeadHorizon.TROPHY[2].get(), 1, DeadHorizon.TROPHY[3].get(), 1);
        };
    }

    // ---------------------------------------------------------------- finding one

    /** The nearest one that has not been cleared yet. Only looks at where one may stand, so it is quick. */
    @Nullable
    static BlockPos find(ServerLevel level, BlockPos from, int k) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, DeadHorizon.rl(ID[k])));
        if (holder.isEmpty()) return null;
        var state = level.getChunkSource().getGeneratorState();
        WorldData d = WorldData.get(level);
        for (var place : state.getPlacementsForStructure(holder.get())) {
            if (!(place instanceof RandomSpreadStructurePlacement spread)) continue;
            int cx = Math.floorDiv(from.getX() >> 4, spread.spacing()), cz = Math.floorDiv(from.getZ() >> 4, spread.spacing());
            List<ChunkPos> all = new ArrayList<>();
            for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
                ChunkPos c = spread.getPotentialStructureChunk(state.getLevelSeed(), (cx + x) * spread.spacing(), (cz + z) * spread.spacing());
                if (spread.isStructureChunk(state, c.x, c.z)) all.add(c);
            }
            all.sort(Comparator.comparingDouble(c -> c.getMiddleBlockPosition(0).distSqr(from.atY(0))));
            for (ChunkPos c : all) {
                boolean gone = false;
                for (long l : d.cleared) gone |= BlockPos.of(l).atY(0).distSqr(c.getMiddleBlockPosition(0)) < 110 * 110;
                if (gone || level.structureManager().checkStructurePresence(c, holder.get().value(), false) == StructureCheckResult.START_NOT_PRESENT) continue;
                var start = level.structureManager().getStartForStructure(SectionPos.bottomOf(level.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS)), holder.get().value(), level.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS));
                if (start != null && start.isValid()) return start.getBoundingBox().getCenter();
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- the table and its maps

    public static class MapTable extends Block {
        private static final Map<UUID, BlockPos> USED = new HashMap<>();

        public MapTable(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) {
                USED.put(sp.getUUID(), p.immutable());
                Net.sendCore(sp);
            } else if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.deadhorizon.client.ClientHooks.openMaps());
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    static void draw(ServerPlayer p, int k) {
        BlockPos at = MapTable.USED.get(p.getUUID());
        if (k < 0 || k >= ID.length || at == null || p.blockPosition().distSqr(at) > 64 || !(p.level().getBlockState(at).getBlock() instanceof MapTable)) return;
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        if (!DeadHorizon.isOverworld(level)) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.map_over"), true);
            return;
        }
        if (!p.getAbilities().instabuild && (d.core == null || d.coreLevel < CORE[k])) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need_core", CORE[k]), true);
            return;
        }
        List<Cost> cost = price(k);
        if (!p.getAbilities().instabuild) for (Cost c : cost) if (Cost.have(p, c.item()) < c.count()) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(cost)), true);
            return;
        }
        BlockPos to = find(level, p.blockPosition(), k);
        if (to == null) { // nothing is paid for an empty map
            p.displayClientMessage(Component.translatable("msg.deadhorizon.lair_none"), false);
            return;
        }
        if (!Cost.pay(p, cost)) return;
        ItemStack s = new ItemStack(DeadHorizon.LAIR_MAP[k].get());
        s.getOrCreateTag().putInt("X", to.getX());
        s.getTag().putInt("Z", to.getZ());
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.inventoryMenu.broadcastChanges();
        level.playSound(null, at, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1F, 0.8F);
        Net.burst(level, Vec3.atCenterOf(at).add(0, 0.8, 0), 5, COLOR[k], 1.5F);
        Pois.Poi poi = null;
        for (Pois.Poi q : d.pois) if (q.id.equals(ID[k]) && Math.abs(q.x - to.getX()) < 56 && Math.abs(q.z - to.getZ()) < 56) poi = q;
        if (poi == null) d.pois.add(poi = new Pois.Poi(ID[k], to.getX(), to.getZ(), true, "overworld"));
        poi.found = true;
        d.setDirty();
        for (ServerPlayer o : level.getServer().getPlayerList().getPlayers()) {
            Net.sendPois(o, d, "");
            Net.to(o, new Net.Way(to.getX(), to.getZ(), ID[k]));
        }
        WaveManager.say(level, Component.translatable("msg.deadhorizon.lair_drawn", p.getGameProfile().getName(), Component.translatable("poi.deadhorizon." + ID[k]), Component.translatable("entity.deadhorizon." + LORD[k].id)).withStyle(ChatFormatting.GOLD));
        way(p, to.getX(), to.getZ(), k);
    }

    private static void way(ServerPlayer p, int x, int z, int k) {
        double dx = x - p.getX(), dz = z - p.getZ();
        p.sendSystemMessage(Component.translatable("msg.deadhorizon.lair_way", Component.translatable("poi.deadhorizon." + ID[k]), (int) Math.hypot(dx, dz), Component.translatable("dir.deadhorizon." + WaveManager.compass(Math.atan2(dz, dx)))).withStyle(ChatFormatting.GOLD));
    }

    public static class LairMap extends Item {
        private final int k;

        public LairMap(int k) {
            super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));
            this.k = k;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (p instanceof ServerPlayer sp) {
                if (!s.hasTag()) sp.displayClientMessage(Component.translatable("msg.deadhorizon.lair_blank"), true);
                else if (!DeadHorizon.isOverworld(level)) sp.displayClientMessage(Component.translatable("msg.deadhorizon.map_over"), true);
                else {
                    int x = s.getTag().getInt("X"), z = s.getTag().getInt("Z");
                    way(sp, x, z, k);
                    Net.to(sp, new Net.Way(x, z, ID[k]));
                }
                p.getCooldowns().addCooldown(this, 20);
            }
            level.playSound(p, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.add(Component.translatable("tip.deadhorizon.lair_boss", Component.translatable("entity.deadhorizon." + LORD[k].id)).withStyle(ChatFormatting.RED));
            if (s.hasTag()) lines.add(Component.literal("X " + s.getTag().getInt("X") + "   Z " + s.getTag().getInt("Z")).withStyle(ChatFormatting.GRAY));
            for (int i = 0; i < 2; i++) lines.add(Component.translatable("tip.deadhorizon.lair" + k + "." + i).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    // ---------------------------------------------------------------- searching for our blocks

    /** All blocks of one kind around a place. Whole sections without it are skipped, so this is cheap. */
    static List<BlockPos> scan(ServerLevel level, BlockPos at, int r, Block what) {
        List<BlockPos> out = new ArrayList<>();
        for (int cx = (at.getX() - r) >> 4; cx <= (at.getX() + r) >> 4; cx++) for (int cz = (at.getZ() - r) >> 4; cz <= (at.getZ() + r) >> 4; cz++) {
            LevelChunk c = level.getChunkSource().getChunkNow(cx, cz);
            if (c == null) continue;
            for (int i = 0; i < c.getSectionsCount(); i++) {
                LevelChunkSection s = c.getSection(i);
                int y0 = SectionPos.sectionToBlockCoord(c.getSectionYFromSectionIndex(i));
                if (s.hasOnlyAir() || y0 > at.getY() + 64 || y0 < at.getY() - 80 || !s.maybeHas(b -> b.is(what))) continue;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                    if (s.getBlockState(x, y, z).is(what)) out.add(new BlockPos((cx << 4) + x, y0 + y, (cz << 4) + z));
            }
        }
        return out;
    }

    @Nullable
    private static BlockPos altar(ServerLevel level, BlockPos p) {
        BlockPos best = null;
        for (BlockPos q : scan(level, p, 64, DeadHorizon.LAIR_ALTAR.get())) if (best == null || q.distSqr(p) < best.distSqr(p)) best = q;
        return best;
    }

    private static void tell(ServerLevel l, BlockPos p, Component c) {
        for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 90 * 90) o.sendSystemMessage(c);
    }

    private static void clear(ServerLevel l, BlockPos p, Block gate, int color) {
        int n = 0;
        for (BlockPos q : scan(l, p, 60, gate)) {
            l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            if (n++ % 6 == 0) Net.burst(l, Vec3.atCenterOf(q), 1, color, 1.2F);
        }
        l.playSound(null, p, ModSounds.get("ice.break"), SoundSource.BLOCKS, 5F, 0.5F);
        l.playSound(null, p, ModSounds.get("round.clear"), SoundSource.BLOCKS, 4F, 1F);
    }

    // ---------------------------------------------------------------- the riddle

    public static class Relay extends Block {
        public static final IntegerProperty TINT = IntegerProperty.create("color", 0, 3);
        public static final BooleanProperty LIT = BooleanProperty.create("lit");

        public Relay(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(TINT, 0).setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(TINT, LIT);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(level instanceof ServerLevel l) || s.getValue(LIT)) return InteractionResult.sidedSuccess(level.isClientSide);
            BlockPos at = altar(l, p);
            if (at == null) return InteractionResult.CONSUME;
            BlockState a = l.getBlockState(at);
            int k = a.getValue(Heart.LAIR);
            if (a.getValue(Heart.OPEN)) return InteractionResult.CONSUME;
            List<BlockPos> all = scan(l, at, 64, this);
            int lit = 0;
            for (BlockPos q : all) if (l.getBlockState(q).getValue(LIT)) lit++;
            if (k == ICE && ORDER[Math.min(3, lit)] != s.getValue(TINT)) {
                for (BlockPos q : all) l.setBlock(q, l.getBlockState(q).setValue(LIT, false), 3);
                l.playSound(null, p, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2F, 0.5F);
                guards(l, p, ZombieType.FROZEN, 2, 3);
                tell(l, p, Component.translatable("msg.deadhorizon.lair_wrong").withStyle(ChatFormatting.AQUA));
                return InteractionResult.CONSUME;
            }
            if (k == FIRE) for (HordeZombie z : l.getEntitiesOfClass(HordeZombie.class, new AABB(p).inflate(9, 4, 9), LivingEntity::isAlive)) {
                z.wake();
                z.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
                player.displayClientMessage(Component.translatable("msg.deadhorizon.lair_guarded"), true);
                return InteractionResult.CONSUME;
            }
            l.setBlock(p, s.setValue(LIT, true), 3);
            lit++;
            l.playSound(null, p, ModSounds.get("core.level"), SoundSource.BLOCKS, 1.4F, 0.8F + lit * 0.12F);
            Net.burst(l, Vec3.atCenterOf(p), 1, COLOR[k], 2F);
            if (k == STEEL) l.scheduleTick(p, this, TIMED);
            if (k == BLOOD) guards(l, p, ZombieType.RUNNER, 3, 3);
            if (k == FIRE) guards(l, p, ZombieType.CHARRED, 2, 3);
            if (k == HIVE) {
                guards(l, p, ZombieType.SWARMER, 4, 4);
                guards(l, p, ZombieType.SPLITTER, 1, 4);
                l.playSound(null, p, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 2F, 0.5F);
            }
            if (lit < LAMPS[k]) {
                tell(l, p, Component.translatable(k == STEEL ? "msg.deadhorizon.lair_lit_timed" : "msg.deadhorizon.lair_lit", lit, LAMPS[k]).withStyle(ChatFormatting.YELLOW));
                return InteractionResult.CONSUME;
            }
            l.setBlock(at, a.setValue(Heart.OPEN, true), 3);
            clear(l, at, DeadHorizon.SEAL_GATE.get(), COLOR[k]);
            tell(l, p, Component.translatable("msg.deadhorizon.lair_open").withStyle(ChatFormatting.GREEN));
            return InteractionResult.CONSUME;
        }

        /** In the fort a switch falls back after a while, so two people should share the towers. */
        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            BlockPos at = altar(l, p);
            if (!s.getValue(LIT) || at == null || l.getBlockState(at).getValue(Heart.OPEN)) return;
            l.setBlock(p, s.setValue(LIT, false), 3);
            tell(l, p, Component.translatable("msg.deadhorizon.lair_off").withStyle(ChatFormatting.RED));
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
            if (s.getValue(LIT)) level.addParticle(ParticleTypes.END_ROD, p.getX() + r.nextDouble(), p.getY() + 1.1, p.getZ() + r.nextDouble(), 0, 0.03, 0);
        }
    }

    private static void guards(ServerLevel l, BlockPos p, ZombieType type, int n, int tier) {
        for (int i = 0; i < n; i++) {
            HordeZombie z = WaveManager.spawn(l, type, Strongbox.spot(l, p, 6), tier, false);
            Player near = l.getNearestPlayer(p.getX(), p.getY(), p.getZ(), 40, true);
            if (z != null && near != null) z.setTarget(near);
        }
    }

    // ---------------------------------------------------------------- floors that hurt

    public static class Vent extends Block {
        public static final IntegerProperty LAIR = IntegerProperty.create("lair", 0, 4);

        public Vent(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(LAIR, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(LAIR);
        }

        /** Works for a second and a half, then rests for three. */
        static boolean active(Level level, BlockPos p) {
            return (level.getGameTime() / 30 + p.getX() * 7 + p.getZ() * 13) % 3 == 0;
        }

        @Override
        public void stepOn(Level level, BlockPos p, BlockState s, Entity e) {
            if (!(level instanceof ServerLevel l) || !(e instanceof ServerPlayer q) || q.isCreative() || q.isSpectator() || !active(level, p) || e.tickCount % 10 != 0) return;
            switch (s.getValue(LAIR)) {
                case BLOOD -> {
                    q.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
                    Infection.roll(q, 0.5F);
                }
                case STEEL -> q.hurt(l.damageSources().cactus(), 6F);
                case ICE -> {
                    q.setTicksFrozen(Math.min(300, q.getTicksFrozen() + 120));
                    q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
                    q.hurt(l.damageSources().freeze(), 3F);
                }
                case FIRE -> {
                    q.setSecondsOnFire(4);
                    q.hurt(l.damageSources().inFire(), 4F);
                }
                default -> {
                    q.addEffect(new MobEffectInstance(MobEffects.WITHER, 50, 1));
                    q.makeStuckInBlock(s, new Vec3(0.4, 0.6, 0.4));
                }
            }
            l.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
            if (!active(level, p)) return;
            ParticleOptions o = dust(s.getValue(LAIR));
            for (int i = 0; i < 7; i++) level.addParticle(o, p.getX() + r.nextDouble(), p.getY() + 1.05, p.getZ() + r.nextDouble(), 0, 0.08 + r.nextDouble() * 0.12, 0);
        }
    }

    static ParticleOptions dust(int k) {
        return switch (k) {
            case BLOOD -> ParticleTypes.SNEEZE;
            case STEEL -> ParticleTypes.CRIT;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case FIRE -> ParticleTypes.FLAME;
            case 5 -> ParticleTypes.SMOKE;
            case 6 -> ParticleTypes.WAX_ON;
            case 7 -> ParticleTypes.CRIMSON_SPORE;
            default -> ParticleTypes.CRIMSON_SPORE;
        };
    }

    // ---------------------------------------------------------------- the lord

    private static final class Fight {
        UUID boss;
        final List<UUID> foes = new ArrayList<>();
        int alone;
    }

    private static final Map<BlockPos, Fight> FIGHTS = new HashMap<>();

    public static class Heart extends Block {
        public static final IntegerProperty LAIR = IntegerProperty.create("lair", 0, 7);
        public static final BooleanProperty OPEN = BooleanProperty.create("open");
        /** 0 asleep, 1 the lord is up, 2 beaten: leads back outside. */
        public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);

        public Heart(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(LAIR, 0).setValue(OPEN, false).setValue(STAGE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(LAIR, OPEN, STAGE);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(level instanceof ServerLevel l) || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
            if (s.getValue(STAGE) == 2) {
                out(l, sp, p);
                return InteractionResult.CONSUME;
            }
            if (s.getValue(STAGE) == 1) return InteractionResult.CONSUME;
            int k = s.getValue(LAIR);
            if (!s.getValue(OPEN) && k < 5) {
                sp.displayClientMessage(Component.translatable("msg.deadhorizon.lair_locked", Component.translatable("tip.deadhorizon.lair" + k + ".0")), false);
                return InteractionResult.CONSUME;
            }
            rise(l, p, s, player);
            return InteractionResult.CONSUME;
        }

        static void rise(ServerLevel l, BlockPos p, BlockState s, Player player) {
            int k = s.getValue(LAIR);
            ZombieType kind = LORD[k];
            HordeZombie boss = WaveManager.spawn(l, kind, room(l, p, kind), 3, false);
            if (boss == null) return;
            boss.setPersistenceRequired();
            boss.setTarget(player);
            Fight f = new Fight();
            f.boss = boss.getUUID();
            FIGHTS.put(p.immutable(), f);
            l.setBlock(p, s.setValue(STAGE, 1), 3);
            l.scheduleTick(p, s.getBlock(), 20);
            l.playSound(null, p, ModSounds.get("round.start"), SoundSource.BLOCKS, 5F, 0.6F);
            Net.burst(l, boss.position().add(0, 2, 0), 1, COLOR[k], 5F);
            for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 64 * 64) Net.to(o, new Net.Title("BOSS", NAMES[k], HINTS[k]));
        }

        /** Enough air for a tall body. */
        private static BlockPos room(ServerLevel l, BlockPos p, ZombieType kind) {
            for (int i = 0; i < 160; i++) {
                BlockPos q = p.offset(l.random.nextInt(17) - 8, 0, l.random.nextInt(17) - 8);
                double r = kind.width / 2 + 0.3;
                if (q.distSqr(p) > 9 && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), Direction.UP) && l.noCollision(new AABB(q.getX() + 0.5 - r, q.getY(), q.getZ() + 0.5 - r, q.getX() + 0.5 + r, q.getY() + kind.height, q.getZ() + 0.5 + r))) return q;
            }
            return p.above();
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            if (s.getValue(STAGE) != 1) return;
            Fight f = FIGHTS.get(p);
            if (f == null) { // the server was restarted in the middle of it
                for (HordeZombie z : l.getEntitiesOfClass(HordeZombie.class, new AABB(p).inflate(48), z -> z.kind == LORD[s.getValue(LAIR)])) z.discard();
                l.setBlock(p, s.setValue(STAGE, 0), 3);
                return;
            }
            boolean near = false;
            for (ServerPlayer o : l.players()) near |= o.isAlive() && !o.isSpectator() && !Downed.is(o) && o.blockPosition().distSqr(p) < 44 * 44;
            Entity e = l.getEntity(f.boss);
            boolean alive = e instanceof HordeZombie z && z.isAlive();
            if (!alive && near) {
                FIGHTS.remove(p);
                l.setBlock(p, s.setValue(STAGE, 2), 3);
                won(l, p, s.getValue(LAIR), f.boss);
                return;
            }
            if (alive) {
                HordeZombie z = (HordeZombie) e;
                if (z.getTarget() == null || !z.getTarget().isAlive()) {
                    Player q = l.getNearestPlayer(z, 44);
                    if (q != null && !q.isCreative() && !q.isSpectator()) z.setTarget(q);
                }
                if (z.distanceToSqr(Vec3.atCenterOf(p)) > 34 * 34 || z.getY() < p.getY() - 6) { // never leaves its hall
                    BlockPos q = room(l, p, z.kind);
                    z.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                }
            }
            f.alone = near ? 0 : f.alone + 1;
            if (f.alone > 45) {
                if (alive) e.discard();
                FIGHTS.remove(p);
                l.setBlock(p, s.setValue(STAGE, 0), 3);
                return;
            }
            l.sendParticles(dust(s.getValue(LAIR)), p.getX() + 0.5, p.getY() + 1.3, p.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.02);
            l.scheduleTick(p, this, 20);
        }

        private static void out(ServerLevel l, ServerPlayer p, BlockPos at) {
            for (int r = 40; r < 60; r++) {
                double a = l.random.nextDouble() * Math.PI * 2;
                BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
                if (!l.getFluidState(q.below()).isEmpty() || q.getY() > at.getY() + 12) continue;
                p.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                p.fallDistance = 0;
                l.playSound(null, q, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 0.7F);
                return;
            }
        }
    }

    private static final String[] NAMES = {"Bác Sĩ Điên", "Tướng Thép", "Nữ Hoàng Băng", "Quỷ Lò Nung", "Mẹ Của Bầy", "Quản Thủ Bóng Đêm", "Thần Giữ Vàng", "Bá Tước Huyết"};
    private static final String[] HINTS = {"Giết lính quanh hắn, hắn hút máu chúng", "Đánh từ sau lưng khi hắn giơ khiên", "Nấp sau cột khi bão tuyết tới", "Chạy khỏi vòng đỏ trên đất", "Giết hết lính canh thì mới làm đau được mẹ", "Đừng quay lưng, phá tượng hắn gọi ra", "Hắn phủ vàng thì đánh từ sau lưng", "Đừng đứng gần, hắn hút máu để hồi"};

    static ItemStack legend(int k) {
        ItemStack g = new ItemStack(DeadHorizon.GUNS.get(new GunType[]{GunType.BLOODMG, GunType.REAPER, GunType.STORM, GunType.DRAGON, GunType.SWARM}[k]).get());
        g.getOrCreateTag().putInt("Rarity", 4);
        g.getTag().putInt("Level", 5 + k);
        return g;
    }

    /** What a lord carried, until its chest stands. */
    private static final Map<UUID, List<ItemStack>> SPOILS = new HashMap<>();

    static boolean spoils(UUID boss, List<ItemStack> all) {
        for (Fight f : FIGHTS.values()) if (boss.equals(f.boss)) {
            SPOILS.put(boss, all);
            return true;
        }
        return false;
    }

    private static void won(ServerLevel l, BlockPos p, int k, @Nullable UUID f) {
        Map<UUID, List<ItemStack>> shares = new HashMap<>();
        WorldData d = WorldData.get(l);
        boolean first = (d.lairs >> k & 1) == 0;
        d.lairs |= 1 << k;
        d.cleared.add(p.asLong());
        d.setDirty();
        if (first && k < 5) CoreLife.lair(l, d);
        clear(l, p, DeadHorizon.LAIR_GATE.get(), COLOR[k]);
        tell(l, p, Component.translatable("msg.deadhorizon.lair_won").withStyle(ChatFormatting.GOLD));
        for (ServerPlayer o : l.players()) {
            if (o.isSpectator() || o.blockPosition().distSqr(p) > 56 * 56) continue;
            List<ItemStack> out = new ArrayList<>(LootShare.treasure(l.random, 4, 3 + k));
            if (k < 5) out.add(new ItemStack(DeadHorizon.TROPHY[k].get()));
            else {
                for (int i = 0; i < 3; i++) out.add(Loot9.piece(l.random, k - 5 + (i == 2 ? 1 : 0)));
                out.add(new ItemStack(Items.NETHERITE_INGOT, 3 + k - 5));
                out.add(new ItemStack(DeadHorizon.PERK_CHIP.get(), 2));
                out.add(new ItemStack(DeadHorizon.GENE_CORE.get(), 2));
            }
            List<ItemStack> fell = f == null ? null : SPOILS.get(f);
            if (fell != null) for (ItemStack s : fell) out.add(s.copy());
            out.add(new ItemStack(DeadHorizon.CRYSTAL.get(), 16 + k * 8));
            out.add(new ItemStack(DeadHorizon.MAP_PIECE.get(), Math.min(4, 1 + (k + 1) / 2)));
            if (k == BLOOD) out.add(new ItemStack(DeadHorizon.BLOOD_SCYTHE.get()));
            if (k == STEEL) out.add(new ItemStack(DeadHorizon.QUAKE_HAMMER.get()));
            if (k < 5 && (first || l.random.nextInt(3) == 0)) out.add(legend(k));
            else out.add(LootShare.randomGun(l.random, 4, 8));
            if (k >= ICE && k < 5) out.add(new ItemStack(DeadHorizon.ARMOR.get(k == ICE ? GearItems.Armor.FROST : k == FIRE ? GearItems.Armor.TITAN : GearItems.Armor.DOOM).get(l.random.nextInt(4)).get()));
            if (k == HIVE) out.add(new ItemStack(Items.NETHERITE_INGOT, 6));
            shares.put(o.getUUID(), out);
            o.giveExperiencePoints(300 + 200 * k);
        }
        if (f != null) SPOILS.remove(f);
        if (!shares.isEmpty()) Heist.prize(l, p, shares);
    }

    // ---------------------------------------------------------------- circles on the ground: a warning first, then the blow

    private static final class Strike {
        ServerLevel level;
        Vec3 at;
        double r;
        float damage;
        int k, left;
        UUID by;
    }

    private static final List<Strike> STRIKES = new ArrayList<>();

    static void strike(ServerLevel level, Vec3 at, double r, float damage, int k, int delay, HordeZombie by) {
        if (STRIKES.size() > 80) return;
        Strike s = new Strike();
        s.level = level;
        s.at = ground(level, BlockPos.containing(at)).getCenter().add(0, -0.45, 0);
        s.r = r;
        s.damage = damage;
        s.k = k;
        s.left = delay;
        s.by = by.getUUID();
        STRIKES.add(s);
    }

    /** The floor somebody stands on, also under a roof. */
    static BlockPos ground(ServerLevel level, BlockPos p) {
        for (int dy = 3; dy > -7; dy--) {
            BlockPos q = p.above(dy);
            if (level.getBlockState(q).getCollisionShape(level, q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty() && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) return q;
        }
        return p;
    }

    static void tick(ServerLevel level) {
        for (Iterator<Strike> i = STRIKES.iterator(); i.hasNext(); ) {
            Strike s = i.next();
            if (s.level != level) continue;
            if (--s.left > 0) {
                if (s.left % 3 == 0) for (int a = 0; a < 14; a++) {
                    double t = a * Math.PI / 7 + s.left * 0.05;
                    level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(Vec3.fromRGB24(0xFF2020).toVector3f(), 1.3F), s.at.x + Math.cos(t) * s.r, s.at.y + 0.1, s.at.z + Math.sin(t) * s.r, 1, 0, 0, 0, 0);
                }
                continue;
            }
            i.remove();
            Net.burst(level, s.at.add(0, 0.5, 0), 1, COLOR[s.k], (float) s.r);
            level.sendParticles(dust(s.k), s.at.x, s.at.y + 0.6, s.at.z, 50, s.r * 0.4, 0.9, s.r * 0.4, 0.08);
            level.playSound(null, s.at.x, s.at.y, s.at.z, s.k == ICE ? SoundEvents.GLASS_BREAK : s.k == FIRE ? SoundEvents.BLAZE_SHOOT : s.k == STEEL ? SoundEvents.GENERIC_EXPLODE : SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1.5F, 0.7F);
            Entity e = level.getEntity(s.by);
            for (ServerPlayer p : level.players()) {
                if (p.isCreative() || p.isSpectator() || p.position().subtract(s.at).horizontalDistance() > s.r + 0.3 || Math.abs(p.getY() - s.at.y) > 3) continue;
                p.hurt(e instanceof LivingEntity l ? level.damageSources().indirectMagic(l, l) : level.damageSources().magic(), s.damage);
                switch (s.k) {
                    case BLOOD -> p.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                    case ICE -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 3));
                    case FIRE -> p.setSecondsOnFire(5);
                    case HIVE -> Infection.roll(p, 1F);
                    case 5 -> p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                    case 6 -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
                    case 7 -> p.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
                    default -> {
                    }
                }
            }
        }
    }

    static void reset() {
        FIGHTS.clear();
        SPOILS.clear();
        STRIKES.clear();
        MapTable.USED.clear();
        Forge.ASKED.clear();
    }

    // ---------------------------------------------------------------- two guns become one

    public static class Forge extends Block {
        public Forge(Properties p) {
            super(p);
        }

        private static final Map<UUID, Long> ASKED = new HashMap<>();

        /** The first click only says what it takes, the second within six seconds does it. */
        private static boolean sure(ServerPlayer p, ItemStack gun) {
            long now = p.level().getGameTime(), was = ASKED.getOrDefault(p.getUUID(), -999L);
            ASKED.put(p.getUUID(), now - was < 120 ? -999L : now);
            return now - was < 120 && now - was > 4;
        }

        public static int blood(int next) {
            return (next - Arms.MAX_LEVEL) * 12;
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
            ItemStack gun = sp.getMainHandItem();
            MutableComponent no = null;
            int lv = Arms.level(gun), next = lv + 1, other = -1;
            if (!(gun.getItem() instanceof GunItem)) no = Component.translatable("msg.deadhorizon.fuse_hold");
            else if (lv < Arms.MAX_LEVEL) no = Component.translatable("msg.deadhorizon.fuse_low", Arms.MAX_LEVEL);
            else if (lv >= Arms.FUSED) no = Component.translatable("msg.deadhorizon.fuse_max");
            else {
                for (int i = 0; i < sp.getInventory().items.size(); i++) if (i != sp.getInventory().selected && sp.getInventory().items.get(i).is(gun.getItem())
                        && (other < 0 || Arms.power(sp.getInventory().items.get(i)) < Arms.power(sp.getInventory().items.get(other)))) other = i; // the weakest one goes in
                List<Cost> cost = Cost.of(DeadHorizon.CRYSTAL.get(), blood(next));
                if (other < 0) no = Component.translatable("msg.deadhorizon.fuse_two", gun.getItem().getDescription());
                else if (!sure(sp, gun)) no = Component.translatable("msg.deadhorizon.fuse_sure", sp.getInventory().items.get(other).getHoverName(), blood(next), next);
                else if (!Cost.pay(sp, cost)) no = Component.translatable("msg.deadhorizon.need", Cost.text(cost));
            }
            if (no != null) {
                sp.displayClientMessage(no.withStyle(ChatFormatting.YELLOW), false);
                return InteractionResult.CONSUME;
            }
            ItemStack old = sp.getInventory().items.get(other);
            gun.getOrCreateTag().putInt("Rarity", Math.max(Arms.rarity(gun), Arms.rarity(old)));
            if (Arms.perk(gun) == null && Arms.perk(old) != null) gun.getTag().putInt("Perk", old.getTag().getInt("Perk"));
            gun.getTag().putInt("Level", next);
            old.shrink(1);
            sp.inventoryMenu.broadcastChanges();
            ServerLevel l = sp.serverLevel();
            l.playSound(null, p, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1F, 0.6F);
            l.playSound(null, p, ModSounds.get("core.level"), SoundSource.BLOCKS, 1F, 1.3F);
            Net.burst(l, Vec3.atCenterOf(p).add(0, 0.8, 0), 5, 0xFFB040, 2.2F);
            return InteractionResult.CONSUME;
        }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
            level.addParticle(ParticleTypes.FLAME, p.getX() + 0.3 + r.nextDouble() * 0.4, p.getY() + 1.02, p.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.01, 0);
            if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 0, 0.03, 0);
        }
    }

    // ---------------------------------------------------------------- weapons for the hand

    /** Wide swings that give a little life back. */
    public static class BloodScythe extends net.minecraft.world.item.SwordItem {
        public BloodScythe(net.minecraft.world.item.Tier t) {
            super(t, 15, -2.6F, new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
        }

        @Override
        public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity who) {
            if (who instanceof ServerPlayer p) {
                int n = 1;
                for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.6, 1, 3.6), x -> x != e && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                    if (n++ > 8) break;
                    x.hurt(p.level().damageSources().playerAttack(p), 26F);
                }
                p.heal(Math.min(5F, 0.8F * n));
                Net.burst(p.serverLevel(), p.position().add(0, 0.9, 0), 1, 0xFF2038, 2.4F);
            }
            return super.hurtEnemy(s, e, who);
        }
    }

    /** Right click brings the ground down on everything around. */
    public static class QuakeHammer extends net.minecraft.world.item.SwordItem {
        public QuakeHammer(net.minecraft.world.item.Tier t) {
            super(t, 22, -3.2F, new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(s);
            if (p instanceof ServerPlayer sp) {
                ServerLevel l = sp.serverLevel();
                for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6.5, 2, 6.5), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                    x.hurt(l.damageSources().playerAttack(p), 45F);
                    if (x instanceof HordeZombie z && z.kind.heavy()) continue;
                    x.setDeltaMovement((x.getX() - p.getX()) * 0.12, 0.75, (x.getZ() - p.getZ()) * 0.12);
                    x.hurtMarked = true;
                    x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3));
                }
                Net.burst(l, p.position().add(0, 0.3, 0), 1, 0xFFC860, 6F);
                l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 0.2, p.getZ(), 40, 3, 0.1, 3, 0.02);
                l.playSound(null, p.blockPosition(), ModSounds.get("omega.stomp"), SoundSource.PLAYERS, 1.6F, 1.4F);
                p.getCooldowns().addCooldown(this, 100);
                s.hurtAndBreak(2, p, q -> q.broadcastBreakEvent(hand));
            }
            p.swing(hand);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
    }

    // ---------------------------------------------------------------- for tests

    static String describe(ServerPlayer p, String what) {
        ServerLevel l = p.serverLevel();
        if (what.startsWith("find")) {
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < ID.length; k++) {
                long t = System.nanoTime();
                BlockPos q = find(l, p.blockPosition(), k);
                b.append(ID[k]).append(' ').append(q == null ? "none" : q.getX() + " " + q.getZ()).append(" in ").append((System.nanoTime() - t) / 1000000).append(" ms; ");
            }
            return b.toString();
        }
        BlockPos at = altar(l, p.blockPosition());
        if (at == null) return "no altar";
        BlockState s = l.getBlockState(at);
        StringBuilder b = new StringBuilder("altar " + at.toShortString() + " lair " + s.getValue(Heart.LAIR) + " open " + s.getValue(Heart.OPEN) + " stage " + s.getValue(Heart.STAGE));
        for (BlockPos q : scan(l, at, 64, DeadHorizon.LAIR_RELAY.get())) b.append("; relay ").append(l.getBlockState(q).getValue(Relay.TINT)).append(' ').append(l.getBlockState(q).getValue(Relay.LIT)).append(' ').append(q.toShortString());
        b.append("; seals ").append(scan(l, at, 60, DeadHorizon.SEAL_GATE.get()).size()).append(" gates ").append(scan(l, at, 60, DeadHorizon.LAIR_GATE.get()).size()).append(" vents ").append(scan(l, at, 60, DeadHorizon.LAIR_VENT.get()).size());
        return b.toString();
    }
}
