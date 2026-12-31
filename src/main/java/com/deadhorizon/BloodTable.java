package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** No luck involved: you choose what goes on the thing in your hand, and it can be taken off again. */
public class BloodTable extends Block {
    private static final Map<UUID, BlockPos> USED = new HashMap<>();

    public BloodTable(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) USED.put(sp.getUUID(), p.immutable());
        else if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.deadhorizon.client.ClientHooks.openTable());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
        level.addParticle(ParticleTypes.CRIMSON_SPORE, p.getX() + r.nextDouble(), p.getY() + 1.1, p.getZ() + r.nextDouble(), 0, 0.05, 0);
        if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.ENCHANT, p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5, r.nextDouble() - 0.5, -0.8, r.nextDouble() - 0.5);
    }

    /** Everything that may sit on this item, ours first. */
    public static List<Enchantment> choices(ItemStack s) {
        List<Enchantment> ours = new ArrayList<>(), rest = new ArrayList<>();
        if (s.isEmpty() || s.is(net.minecraft.world.item.Items.BOOK) || s.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) return ours;
        for (Enchantment e : BuiltInRegistries.ENCHANTMENT) if (!e.isCurse() && e.canEnchant(s)) (e instanceof Ench ? ours : rest).add(e);
        ours.addAll(rest);
        return ours;
    }

    public static int blood(Enchantment e, int next) {
        return e instanceof Ench ? (e.isTreasureOnly() ? 4 + next * 4 : next <= 3 ? next * 2 : next * 4) : 1 + next * 2;
    }

    public static int levels(Enchantment e, int next) {
        return 2 + next * 3;
    }

    /** Some of the old enchantments do not go together, e.g. two kinds of protection. */
    public static boolean fits(Enchantment e, ItemStack s) {
        for (Enchantment o : EnchantmentHelper.getEnchantments(s).keySet()) if (o != e && !o.isCompatibleWith(e)) return false;
        return true;
    }

    static void bind(ServerPlayer p, String id, boolean off) {
        BlockPos at = USED.get(p.getUUID());
        if (at == null || p.blockPosition().distSqr(at) > 64 || !(p.level().getBlockState(at).getBlock() instanceof BloodTable)) return;
        ItemStack s = p.getMainHandItem();
        ResourceLocation key = ResourceLocation.tryParse(id);
        Enchantment e = key == null ? null : BuiltInRegistries.ENCHANTMENT.get(key);
        if (e == null || s.getCount() != 1) return;
        Map<Enchantment, Integer> on = new java.util.LinkedHashMap<>(EnchantmentHelper.getEnchantments(s));
        int has = on.getOrDefault(e, 0);
        boolean free = p.getAbilities().instabuild;
        if (off) {
            if (has == 0 || e.isCurse() || s.is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) return;
            on.remove(e);
            EnchantmentHelper.setEnchantments(on, s);
            ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e, has));
            if (!p.getInventory().add(book)) p.drop(book, false);
        } else {
            if (!choices(s).contains(e) || !fits(e, s) || has >= e.getMaxLevel()) return;
            int next = has + 1, lv = levels(e, next);
            List<Cost> cost = Cost.of(DeadHorizon.CRYSTAL.get(), blood(e, next));
            if (!free && p.experienceLevel < lv) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.need_levels", lv), true);
                return;
            }
            if (!Cost.pay(p, cost)) {
                p.displayClientMessage(Component.translatable("msg.deadhorizon.need", Cost.text(cost)), true);
                return;
            }
            if (!free) p.giveExperienceLevels(-lv);
            on.put(e, next);
            EnchantmentHelper.setEnchantments(on, s);
        }
        p.inventoryMenu.broadcastChanges();
        p.serverLevel().playSound(null, at, ModSounds.get("blood.bind"), SoundSource.BLOCKS, 1F, off ? 0.7F : 1.1F);
        Net.burst(p.serverLevel(), net.minecraft.world.phys.Vec3.atCenterOf(at).add(0, 0.9, 0), off ? 4 : 5, off ? 0xB48CFF : 0xFF3048, 1.4F);
    }

    static void reset() {
        USED.clear();
        SentryBlockEntity.POSTS.clear();
    }
}
