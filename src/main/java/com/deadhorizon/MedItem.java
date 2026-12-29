package com.deadhorizon;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Hold right click to use on yourself; right click your teammate to use it on them. */
public class MedItem extends Item {
    public enum Kind { BANDAGE, MEDKIT, SUPPRESSANT, SERUM, VACCINE }

    private final Kind kind;

    public MedItem(Kind kind) {
        super(new Item.Properties().stacksTo(16));
        this.kind = kind;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return kind == Kind.MEDKIT ? 100 : 60;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer p && apply(p, p) && !p.getAbilities().instabuild) stack.shrink(1);
        return stack;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer user && target instanceof ServerPlayer friend && apply(friend, user) && !user.getAbilities().instabuild)
            user.getItemInHand(hand).shrink(1);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private boolean apply(ServerPlayer p, ServerPlayer user) {
        boolean ok = switch (kind) {
            case BANDAGE -> heal(p, 4F);
            case MEDKIT -> heal(p, 14F);
            case SUPPRESSANT -> Infection.pause(p);
            case SERUM -> Infection.cure(p);
            case VACCINE -> {
                Infection.vaccinate(p);
                yield true;
            }
        };
        user.displayClientMessage(Component.translatable(ok ? "msg.deadhorizon.med_ok" : "msg.deadhorizon.med_no"), true);
        if (ok) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 0.8F, 1.3F);
        Net.sendState(p);
        return ok;
    }

    private static boolean heal(ServerPlayer p, float amount) {
        if (p.getHealth() >= p.getMaxHealth()) return false;
        p.heal(amount);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tip").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
