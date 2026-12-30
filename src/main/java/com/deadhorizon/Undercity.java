package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The city under the ground: which floor one stands on, the seals between the floors, and the holes that swallow. */
public final class Undercity {
    /** Floor levels above the bottom of the structure, from the fourth floor up. */
    private static final int[] TOPS = {19, 35, 51, 75};

    private Undercity() {}

    /** 1 to 4 inside the city, 0 anywhere else. Never called while a chunk is being made. */
    public static int floor(ServerLevel level, BlockPos p) {
        if (!DeadHorizon.isOverworld(level) || !level.isLoaded(p)) return 0;
        var s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(DeadHorizon.rl("undercity"));
        if (s == null) return 0;
        var start = level.structureManager().getStructureWithPieceAt(p, s);
        if (!start.isValid()) return 0;
        int dy = p.getY() - start.getBoundingBox().minY();
        for (int i = 0; i < 4; i++) if (dy < TOPS[i]) return 4 - i;
        return 0;
    }

    /** For tests: where the altars and the stairs of the city around a player are. */
    static String describe(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var s = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(DeadHorizon.rl("undercity"));
        StringBuilder b = new StringBuilder();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
            var c = level.getChunkSource().getChunkNow(p.chunkPosition().x + x, p.chunkPosition().z + z);
            var start = c == null || s == null ? null : c.getStartForStructure(s);
            if (start == null || !start.isValid() || !(start.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece q)) continue;
            BlockPos in = q.getPosition().offset(new BlockPos(9, 78, 9).rotate(q.getRotation()));
            b.append("entrance ").append(in.toShortString()).append("; ");
            for (BlockPos k : BlockPos.betweenClosed(start.getBoundingBox().minX(), start.getBoundingBox().minY(), start.getBoundingBox().minZ(), start.getBoundingBox().maxX(), start.getBoundingBox().minY() + 60, start.getBoundingBox().maxZ()))
                if (level.isLoaded(k) && level.getBlockState(k).is(DeadHorizon.SEAL_ALTAR.get())) b.append("floor ").append(level.getBlockState(k).getValue(Altar.FLOOR)).append(" at ").append(k.toShortString()).append("; ");
        }
        return b.toString();
    }

    /** The name of a floor when somebody walks into it. */
    static void enter(ServerPlayer p) {
        if (p.getY() > 130 || p.isSpectator()) return;
        int f = floor(p.serverLevel(), p.blockPosition()), was = p.getPersistentData().getInt("dhFloor");
        if (f == was) return;
        p.getPersistentData().putInt("dhFloor", f);
        if (f == 0) return;
        Net.to(p, new Net.Title("TẦNG " + f, NAMES[f - 1], HINTS[f - 1]));
        p.playNotifySound(ModSounds.get("ambient.far"), SoundSource.AMBIENT, 1.4F, 0.6F);
    }

    private static final String[] NAMES = {"Ga Tàu Bỏ Hoang", "Khu Dân Cư Ngầm", "Nhà Máy Ngập", "Đền Dưới Đáy"};
    private static final String[] HINTS = {"Tìm Bàn Phong Ấn trong đại sảnh", "Họ xuống đây để trốn, rồi không ai lên nữa", "Đừng rơi vào chỗ tối dưới nước", "Có thứ gì đó đang thở"};

    // ---------------------------------------------------------------- seals

    private static final class Fight {
        final List<UUID> foes = new ArrayList<>();
        int alone;
    }

    private static final Map<BlockPos, Fight> FIGHTS = new HashMap<>();

    public static class Altar extends Block {
        public static final IntegerProperty FLOOR = IntegerProperty.create("floor", 1, 4);
        /** 0 sealed, 1 the guardian is up, 2 broken: now it leads back to the light. */
        public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);

        public Altar(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FLOOR, 1).setValue(STAGE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FLOOR, STAGE);
        }

        @Override
        public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND || !(level instanceof ServerLevel l) || !(player instanceof ServerPlayer sp)) return InteractionResult.sidedSuccess(level.isClientSide);
            if (s.getValue(STAGE) == 2) {
                up(l, sp, p);
                return InteractionResult.CONSUME;
            }
            if (s.getValue(STAGE) == 1) return InteractionResult.CONSUME;
            int f = s.getValue(FLOOR), people = Math.max(1, l.getServer().getPlayerList().getPlayerCount());
            ZombieType kind = new ZombieType[]{ZombieType.BUTCHER, ZombieType.BROODMOTHER, ZombieType.PATIENT_ZERO, ZombieType.DEEP_KING}[f - 1];
            HordeZombie boss = WaveManager.spawn(l, kind, room(l, p, kind), 2, false);
            if (boss == null) return InteractionResult.CONSUME;
            boss.soften(new float[]{0.42F, 0.4F, 0.26F, 0.5F}[f - 1], new float[]{0.8F, 0.85F, 0.85F, 0.9F}[f - 1]);
            boss.setPersistenceRequired();
            boss.setTarget(player);
            Fight fight = new Fight();
            fight.foes.add(boss.getUUID());
            ZombieType[] guard = {ZombieType.RUNNER, ZombieType.SWARMER, ZombieType.TOXIC, ZombieType.STALKER};
            for (int i = 0; i < 1 + f + people; i++) {
                HordeZombie z = WaveManager.spawn(l, guard[f - 1], Strongbox.spot(l, p, 8), f, false);
                if (z == null) continue;
                z.setPersistenceRequired();
                z.setTarget(player);
                fight.foes.add(z.getUUID());
            }
            FIGHTS.put(p.immutable(), fight);
            l.setBlock(p, s.setValue(STAGE, 1), 3);
            l.scheduleTick(p, this, 20);
            l.playSound(null, p, ModSounds.get("round.start"), SoundSource.BLOCKS, 4F, 0.7F);
            Net.burst(l, boss.position().add(0, 2, 0), 1, 0x38E8D0, 4F);
            tell(l, p, Component.translatable("msg.deadhorizon.seal_start", Component.translatable("entity.deadhorizon." + kind.id)).withStyle(ChatFormatting.DARK_AQUA));
            return InteractionResult.CONSUME;
        }

        /** Enough air for a tall body. */
        private static BlockPos room(ServerLevel l, BlockPos p, ZombieType kind) {
            for (int i = 0; i < 80; i++) {
                BlockPos q = p.offset(l.random.nextInt(15) - 7, l.random.nextInt(3) - 1, l.random.nextInt(15) - 7);
                double r = kind.width / 2 + 0.2;
                if (q.distSqr(p) > 12 && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), net.minecraft.core.Direction.UP) && l.noCollision(new AABB(q.getX() + 0.5 - r, q.getY(), q.getZ() + 0.5 - r, q.getX() + 0.5 + r, q.getY() + kind.height, q.getZ() + 0.5 + r))) return q;
            }
            return p.above();
        }

        private static void tell(ServerLevel l, BlockPos p, Component c) {
            for (ServerPlayer o : l.players()) if (o.blockPosition().distSqr(p) < 64 * 64) o.sendSystemMessage(c);
        }

        @Override
        public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
            if (s.getValue(STAGE) != 1) return;
            Fight f = FIGHTS.get(p);
            if (f == null) {
                l.setBlock(p, s.setValue(STAGE, 0), 3);
                return;
            }
            boolean near = false;
            for (ServerPlayer o : l.players()) near |= o.isAlive() && !o.isSpectator() && !Downed.is(o) && o.blockPosition().distSqr(p) < 40 * 40;
            Entity boss = l.getEntity(f.foes.get(0));
            boolean alive = boss instanceof HordeZombie z && z.isAlive();
            if (!alive && near) {
                FIGHTS.remove(p);
                l.setBlock(p, s.setValue(STAGE, 2), 3);
                open(l, p, s.getValue(FLOOR));
                return;
            }
            if (alive && ((HordeZombie) boss).getTarget() == null) {
                Player q = l.getNearestPlayer(boss, 40);
                if (q != null && !q.isCreative() && !q.isSpectator()) ((HordeZombie) boss).setTarget(q);
            }
            f.alone = near ? 0 : f.alone + 1;
            if (f.alone > 40) {
                for (UUID u : f.foes) if (l.getEntity(u) != null) l.getEntity(u).discard();
                FIGHTS.remove(p);
                l.setBlock(p, s.setValue(STAGE, 0), 3);
                return;
            }
            l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0.02);
            l.scheduleTick(p, this, 20);
        }

        private static void open(ServerLevel l, BlockPos p, int floor) {
            int n = 0;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-20, -2, -20), p.offset(20, 6, 20))) if (l.getBlockState(q).is(DeadHorizon.SEAL_GATE.get())) {
                l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                if (n++ % 3 == 0) Net.burst(l, Vec3.atCenterOf(q), 1, 0x7CFFE4, 1F);
            }
            l.playSound(null, p, ModSounds.get("ice.break"), SoundSource.BLOCKS, 4F, 0.5F);
            l.playSound(null, p, ModSounds.get("round.clear"), SoundSource.BLOCKS, 3F, 1F);
            tell(l, p, Component.translatable(floor == 4 ? "msg.deadhorizon.seal_last" : "msg.deadhorizon.seal_open", floor + 1).withStyle(ChatFormatting.AQUA));
            tell(l, p, Component.translatable("msg.deadhorizon.seal_up").withStyle(ChatFormatting.GRAY));
            for (ServerPlayer o : l.players()) {
                if (o.isSpectator() || o.blockPosition().distSqr(p) > 48 * 48) continue;
                List<ItemStack> out = new ArrayList<>(LootShare.treasure(l.random, floor, 2 + floor));
                out.add(LootShare.randomGun(l.random, Math.min(4, floor + 1), 3 + floor));
                out.add(new ItemStack(DeadHorizon.ABYSS_SHARD.get(), 2 * floor));
                if (floor == 4) {
                    ItemStack g = new ItemStack(DeadHorizon.GUNS.get(GunType.ABYSS).get());
                    g.getOrCreateTag().putInt("Rarity", 4);
                    GunItem.setAmmo(g, GunType.ABYSS.magazine);
                    out.add(g);
                    out.add(new ItemStack(net.minecraft.world.item.Items.NETHERITE_INGOT, 2));
                    WorldData.get(l).stat(o, "deep", 1);
                }
                for (ItemStack s : out) {
                    ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, s);
                    e.setDeltaMovement((l.random.nextDouble() - 0.5) * 0.3, 0.35, (l.random.nextDouble() - 0.5) * 0.3);
                    e.setUnlimitedLifetime();
                    l.addFreshEntity(e);
                }
                o.giveExperiencePoints(150 * floor);
            }
        }

        private static void up(ServerLevel l, ServerPlayer p, BlockPos at) {
            for (int r = 0; r < 14; r++) {
                BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(l.random.nextInt(2 * r + 1) - r, 0, l.random.nextInt(2 * r + 1) - r));
                if (!l.getFluidState(q.below()).isEmpty()) continue;
                Net.burst(l, p.position().add(0, 1, 0), 1, 0x7CFFE4, 1.6F);
                p.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                p.fallDistance = 0;
                l.playSound(null, q, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 0.7F);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- black holes

    private static final class Hole {
        final ServerLevel level;
        final Vec3 at;
        final float power;
        @Nullable
        final UUID owner;
        final boolean hostile;
        int age;

        Hole(ServerLevel level, Vec3 at, float power, @Nullable LivingEntity by) {
            this.level = level;
            this.at = at;
            this.power = power;
            this.owner = by == null ? null : by.getUUID();
            this.hostile = by instanceof HordeZombie;
        }
    }

    private static final List<Hole> HOLES = new ArrayList<>();
    private static final int LIFE = 55;

    static void reset() {
        FIGHTS.clear();
        HOLES.clear();
    }

    /** Draws everything in for almost three seconds, then falls into itself. One made by the king pulls players instead. */
    static void hole(ServerLevel level, Vec3 at, float power, @Nullable LivingEntity by) {
        if (HOLES.size() >= 6) return;
        HOLES.add(new Hole(level, at.add(0, by instanceof HordeZombie ? 0.4 : 1.2, 0), power, by));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 3F, 0.5F);
    }

    static void tick(ServerLevel level) {
        for (Iterator<Hole> i = HOLES.iterator(); i.hasNext(); ) {
            Hole h = i.next();
            if (h.level != level) continue;
            double reach = h.hostile ? 9 : 12;
            Entity by = h.owner == null ? null : level.getEntity(h.owner);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, h.at.x, h.at.y, h.at.z, 30, 1.2, 1.2, 1.2, 0.02);
            level.sendParticles(ParticleTypes.SQUID_INK, h.at.x, h.at.y, h.at.z, 8, 0.3, 0.3, 0.3, 0.01);
            if (h.age % 6 == 0) Net.burst(level, h.at, 1, h.age % 12 == 0 ? 0x38E8D0 : 0x8A5CFF, 1.4F + h.age * 0.03F);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(h.at, h.at).inflate(reach), LivingEntity::isAlive)) {
                boolean prey = h.hostile ? e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator() && !Downed.is(p) : e instanceof Enemy;
                if (!prey || e instanceof HordeZombie z && z.kind.giant()) continue;
                Vec3 v = h.at.subtract(e.getBoundingBox().getCenter());
                double d = Math.max(0.6, v.length()), pull = (h.hostile ? 0.11 : e instanceof HordeZombie z && z.kind.heavy() ? 0.10 : 0.30) * (1.3 - Math.min(1, d / reach));
                e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(v.scale(pull / d)));
                e.fallDistance = 0;
                e.hurtMarked = true;
                if (h.age % 10 == 0 && d < 3) {
                    e.invulnerableTime = 0;
                    e.hurt(by instanceof ServerPlayer p ? level.damageSources().playerAttack(p) : by instanceof LivingEntity l ? level.damageSources().indirectMagic(l, l) : level.damageSources().magic(), h.hostile ? 5F : h.power * 0.08F);
                    if (!h.hostile) e.invulnerableTime = 0;
                }
            }
            if (++h.age < LIFE) continue;
            i.remove();
            Net.burst(level, h.at, 1, 0xC8FFF4, 5F);
            if (!h.hostile) Blast.at(level, h.at, 7.5, h.power, by instanceof LivingEntity l ? l : null, false);
        }
    }

    /** Shows the way to the nearest entrance. */
    public static class OldMap extends Item {
        public OldMap() {
            super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            if (p instanceof ServerPlayer sp) {
                if (DeadHorizon.isOverworld(level)) {
                    Relics.Note.mark(sp, "undercity");
                    Pois.Poi best = null;
                    for (Pois.Poi q : WorldData.get(sp.serverLevel()).pois) if (q.id.equals("undercity") && (best == null || Math.hypot(q.x - p.getX(), q.z - p.getZ()) < Math.hypot(best.x - p.getX(), best.z - p.getZ()))) best = q;
                    if (best != null) Net.to(sp, new Net.Way(best.x, best.z, "undercity"));
                    else sp.displayClientMessage(Component.translatable("msg.deadhorizon.map_none"), false);
                }
                else sp.displayClientMessage(Component.translatable("msg.deadhorizon.map_over"), true);
                p.getCooldowns().addCooldown(this, 100);
            }
            level.playSound(p, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
    }
}
