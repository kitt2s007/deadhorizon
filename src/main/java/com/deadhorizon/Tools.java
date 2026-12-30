package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Seven tools that each save a different kind of work. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID)
public final class Tools {
    private static boolean busy;

    private Tools() {}

    private static void more(ServerPlayer p, ItemStack tool, List<BlockPos> list) {
        if (busy) return;
        busy = true;
        try {
            for (BlockPos q : list) {
                if (tool.isEmpty() || p.getMainHandItem() != tool) return;
                p.gameMode.destroyBlock(q);
            }
        } finally {
            busy = false;
        }
    }

    /** The nine blocks of the face the player looks at. */
    private static List<BlockPos> face(ServerPlayer p, BlockPos at, java.util.function.Predicate<BlockState> ok) {
        List<BlockPos> out = new ArrayList<>();
        if (p.isShiftKeyDown()) return out;
        HitResult h = p.pick(6, 1F, false);
        Direction d = h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? b.getDirection() : Direction.orderedByNearest(p)[0];
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            if (a == 0 && b == 0) continue;
            BlockPos q = d.getAxis() == Direction.Axis.Y ? at.offset(a, 0, b) : d.getAxis() == Direction.Axis.X ? at.offset(0, a, b) : at.offset(a, b, 0);
            BlockState s = p.level().getBlockState(q);
            if (!s.isAir() && s.getDestroySpeed(p.level(), q) >= 0 && s.getDestroySpeed(p.level(), q) < 40 && ok.test(s)) out.add(q);
        }
        return out;
    }

    private static Set<BlockPos> spread(Level level, BlockPos from, int limit, java.util.function.Predicate<BlockState> ok) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        todo.add(from);
        while (!todo.isEmpty() && seen.size() < limit) {
            BlockPos q = todo.poll();
            for (BlockPos n : BlockPos.betweenClosed(q.offset(-1, -1, -1), q.offset(1, 1, 1))) {
                if (seen.contains(n) || n.equals(from) || !ok.test(level.getBlockState(n))) continue;
                BlockPos k = n.immutable();
                seen.add(k);
                todo.add(k);
                if (seen.size() >= limit) break;
            }
        }
        return seen;
    }

    private static void noise(Level level, BlockPos pos, String id) {
        level.playSound(null, pos, ModSounds.get(id), SoundSource.PLAYERS, 0.7F, 0.95F + level.random.nextFloat() * 0.1F);
    }

    /** One cut brings the whole tree down. Sneak to take a single log. */
    public static class Chainsaw extends AxeItem {
        public Chainsaw(Tier t) {
            super(t, 7.5F, -2.4F, new Item.Properties());
        }

        @Override
        public boolean mineBlock(ItemStack s, Level level, BlockState state, BlockPos pos, LivingEntity who) {
            boolean r = super.mineBlock(s, level, state, pos, who);
            if (!busy && who instanceof ServerPlayer p && state.is(BlockTags.LOGS)) {
                noise(level, pos, "tool.chainsaw");
                if (!p.isShiftKeyDown()) more(p, s, new ArrayList<>(spread(level, pos, 180, x -> x.is(BlockTags.LOGS))));
            }
            return r;
        }

        @Override
        public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity who) {
            noise(e.level(), e.blockPosition(), "tool.chainsaw");
            if (e.level() instanceof ServerLevel l) {
                l.sendParticles(DeadHorizon.BLOOD.get(), e.getX(), e.getY() + 1.2, e.getZ(), 16, 0.2, 0.3, 0.2, 0.2);
                for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(1.4), x -> x != e && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive()))
                    x.hurt(who instanceof Player p ? l.damageSources().playerAttack(p) : l.damageSources().generic(), 7F);
            }
            return super.hurtEnemy(s, e, who);
        }
    }

    public static class Drill extends PickaxeItem {
        public Drill(Tier t) {
            super(t, 2, -2.8F, new Item.Properties());
        }

        @Override
        public boolean mineBlock(ItemStack s, Level level, BlockState state, BlockPos pos, LivingEntity who) {
            boolean r = super.mineBlock(s, level, state, pos, who);
            if (!busy && who instanceof ServerPlayer p && state.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
                noise(level, pos, "tool.drill");
                more(p, s, face(p, pos, x -> x.is(BlockTags.MINEABLE_WITH_PICKAXE) && isCorrectToolForDrops(s, x)));
            }
            return r;
        }
    }

    public static class Spade extends ShovelItem {
        public Spade(Tier t) {
            super(t, 5F, -2.8F, new Item.Properties());
        }

        @Override
        public boolean mineBlock(ItemStack s, Level level, BlockState state, BlockPos pos, LivingEntity who) {
            boolean r = super.mineBlock(s, level, state, pos, who);
            if (!busy && who instanceof ServerPlayer p && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) more(p, s, face(p, pos, x -> x.is(BlockTags.MINEABLE_WITH_SHOVEL)));
            return r;
        }

        @Override
        public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity who) {
            boolean heavy = e instanceof HordeZombie z && z.kind.heavy();
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, heavy ? 15 : 45, heavy ? 3 : 15, false, false));
            e.level().playSound(null, e.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.6F);
            return super.hurtEnemy(s, e, who);
        }
    }

    /** Right click cuts the ripe plants around and sows them again. */
    public static class Scythe extends HoeItem {
        public Scythe(Tier t) {
            super(t, 4, -2.6F, new Item.Properties());
        }

        @Override
        public InteractionResult useOn(UseOnContext c) {
            Level level = c.getLevel();
            boolean any = false;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 1; y++) {
                BlockPos q = c.getClickedPos().offset(x, y, z);
                BlockState s = level.getBlockState(q);
                BlockState young = s.getBlock() instanceof CropBlock b && b.isMaxAge(s) ? b.getStateForAge(0) : s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) == 3 ? s.setValue(NetherWartBlock.AGE, 0) : null;
                if (young == null) continue;
                any = true;
                if (!(level instanceof ServerLevel l)) continue;
                boolean sown = false;
                for (ItemStack d : Block.getDrops(s, l, q, null, c.getPlayer(), c.getItemInHand())) {
                    if (!sown && d.is(s.getBlock().asItem())) {
                        d.shrink(1);
                        sown = true;
                    }
                    if (!d.isEmpty()) Block.popResource(l, q, d);
                }
                l.setBlock(q, young, 3);
                l.sendParticles(ParticleTypes.SWEEP_ATTACK, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 1, 0, 0, 0, 0);
            }
            if (!any) return super.useOn(c);
            level.playSound(c.getPlayer(), c.getClickedPos(), SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1F, 1F);
            if (c.getPlayer() != null) c.getItemInHand().hurtAndBreak(1, c.getPlayer(), p -> p.broadcastBreakEvent(c.getHand()));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public boolean hurtEnemy(ItemStack s, LivingEntity e, LivingEntity who) {
            for (LivingEntity x : e.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(2, 0.5, 2), x -> x != e && x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive()))
                x.hurt(who instanceof Player p ? e.level().damageSources().playerAttack(p) : e.level().damageSources().generic(), 5F);
            return super.hurtEnemy(s, e, who);
        }
    }

    // ---------------------------------------------------------------- grappling hook

    private static final Map<UUID, Object[]> PULL = new HashMap<>(); // target, ticks left

    public static class Hook extends Item {
        public Hook() {
            super(new Item.Properties().durability(400));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack s = p.getItemInHand(hand);
            Vec3 from = p.getEyePosition(), to = from.add(p.getLookAngle().scale(36));
            BlockHitResult h = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (h.getType() == HitResult.Type.MISS) return InteractionResultHolder.fail(s);
            if (p instanceof ServerPlayer sp) {
                if (Downed.is(sp)) return InteractionResultHolder.fail(s);
                PULL.put(p.getUUID(), new Object[]{h.getLocation(), 45});
                level.playSound(null, p.blockPosition(), ModSounds.get("tool.grapple"), SoundSource.PLAYERS, 0.9F, 1F);
                s.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(hand));
            }
            p.getCooldowns().addCooldown(this, 22);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
    }

    static void tick(ServerPlayer p) {
        Object[] o = PULL.get(p.getUUID());
        if (o == null) return;
        Vec3 at = (Vec3) o[0], v = at.subtract(p.position().add(0, 1, 0));
        int left = (Integer) o[1] - 1;
        o[1] = left;
        p.fallDistance = 0;
        boolean there = v.length() < 1.7;
        if (there || left <= 0 || p.isShiftKeyDown() || !p.isAlive() || left < 38 && p.getDeltaMovement().lengthSqr() < 0.0001 && p.horizontalCollision) {
            PULL.remove(p.getUUID());
            Vec3 ledge = there ? ledge(p, at) : null;
            if (ledge != null) { // climbs over the edge
                p.teleportTo(ledge.x, ledge.y, ledge.z);
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
                return;
            }
            p.setDeltaMovement(p.getLookAngle().x * 0.35, there ? 0.55 : 0.2, p.getLookAngle().z * 0.35); // over the edge of the roof
            p.hurtMarked = true;
            return;
        }
        if (left % 2 == 0) {
            Net.beam(p.serverLevel(), p.getId(), p.getEyePosition(), List.of(at), 0xC8B48A, 0.03F);
            Vec3 m = v.normalize().scale(Math.min(1.25, 0.45 + v.length() * 0.1));
            p.setDeltaMovement(m.x, m.y + 0.06, m.z);
            p.hurtMarked = true;
        }
    }

    /** Free standing room on top of whatever the hook holds on to, at most three blocks up. */
    private static Vec3 ledge(ServerPlayer p, Vec3 at) {
        Vec3 in = at.add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(0.4));
        for (int up = -1; up <= 3; up++) {
            BlockPos q = BlockPos.containing(in.x, at.y + up, in.z);
            if (q.getY() < p.getY() || p.level().getBlockState(q.below()).getCollisionShape(p.level(), q.below()).isEmpty()) continue;
            Vec3 to = new Vec3(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            if (p.level().noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(to))) return to;
        }
        return null;
    }

    static void clear() {
        PULL.clear();
    }

    // ---------------------------------------------------------------- pickaxes of the other worlds

    public static class Pick extends PickaxeItem {
        final boolean ember;

        public Pick(Tier t, boolean ember) {
            super(t, 2, -2.7F, ember ? new Item.Properties().fireResistant() : new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
            this.ember = ember;
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return !ember || super.isFoil(s);
        }
    }

    /** The ember pickaxe melts what it breaks; the void pickaxe takes the whole vein and puts it into the bag. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void broke(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || busy || !(e.getPlayer() instanceof ServerPlayer p) || p.isCreative() || !(e.getLevel() instanceof ServerLevel level)) return;
        ItemStack tool = p.getMainHandItem();
        BlockState state = e.getState();
        if (!(tool.getItem() instanceof Pick pick) || !tool.isCorrectToolForDrops(state) || level.getBlockEntity(e.getPos()) != null) return;
        boolean ore = state.is(Tags.Blocks.ORES);
        if (!pick.ember && !ore) return;
        List<BlockPos> all = new ArrayList<>();
        all.add(e.getPos());
        if (!pick.ember && !p.isShiftKeyDown()) all.addAll(spread(level, e.getPos(), 48, x -> x.is(state.getBlock()) || same(x, state)));
        int xp = 0;
        for (BlockPos q : all) {
            if (tool.isEmpty()) break;
            BlockState s = level.getBlockState(q);
            List<ItemStack> drops = Block.getDrops(s, level, q, null, p, tool);
            xp += s.getExpDrop(level, level.random, q, tool.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE), tool.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH));
            level.levelEvent(2001, q, Block.getId(s));
            level.setBlock(q, s.getFluidState().createLegacyBlock(), 3);
            for (ItemStack d : drops) {
                ItemStack r = pick.ember ? melt(level, d) : d;
                if (pick.ember) {
                    if (r != d) level.sendParticles(ParticleTypes.FLAME, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
                    Block.popResource(level, q, r);
                } else if (!p.getInventory().add(r)) Block.popResource(level, p.blockPosition(), r);
            }
            tool.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
        if (!pick.ember) {
            Net.burst(level, Vec3.atCenterOf(e.getPos()), 1, 0xD49CFF, 0.8F);
            p.inventoryMenu.broadcastChanges();
        }
        p.causeFoodExhaustion(0.005F * all.size());
        if (xp > 0) p.giveExperiencePoints(xp);
        e.setCanceled(true);
    }

    /** An ore and the same ore in deepslate belong to one vein. */
    private static boolean same(BlockState a, BlockState b) {
        String x = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(a.getBlock()).getPath(), y = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
        return a.is(Tags.Blocks.ORES) && x.replace("deepslate_", "").equals(y.replace("deepslate_", ""));
    }

    private static ItemStack melt(ServerLevel level, ItemStack s) {
        var box = new SimpleContainer(s);
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, box, level).map(r -> {
            ItemStack out = r.assemble(box, level.registryAccess());
            out.setCount(out.getCount() * s.getCount());
            return out;
        }).filter(o -> !o.isEmpty()).orElse(s);
    }
}
