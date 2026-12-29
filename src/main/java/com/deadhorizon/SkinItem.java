package com.deadhorizon;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/** Use it with a gun in the other hand. */
public class SkinItem extends Item {
    public final Skin skin;

    public SkinItem(Skin skin) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        this.skin = skin;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack token = p.getItemInHand(hand);
        ItemStack gun = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(gun.getItem() instanceof GunItem) || Skin.of(gun) == skin) {
            if (!level.isClientSide) p.displayClientMessage(Component.translatable("msg.deadhorizon.skin_need"), true);
            return InteractionResultHolder.fail(token);
        }
        if (!level.isClientSide) {
            skin.apply(gun);
            if (!p.getAbilities().instabuild) token.shrink(1);
            level.playSound(null, p.blockPosition(), ModSounds.get("core.level"), SoundSource.PLAYERS, 0.8F, 1.3F);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.skin_ok"), true);
        }
        return InteractionResultHolder.sidedSuccess(token, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
