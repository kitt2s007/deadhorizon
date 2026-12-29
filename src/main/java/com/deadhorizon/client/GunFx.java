package com.deadhorizon.client;

import com.deadhorizon.GunItem;
import com.deadhorizon.GunType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** First-person gun movement: aim, recoil, reload tilt, muzzle flash timing. */
public class GunFx implements IClientItemExtensions {
    private static long lastShot, lastFrame;
    private static float aim, power = 1F;

    public static void shot(GunType g) {
        lastShot = System.currentTimeMillis();
        power = Mth.clamp(0.5F + g.damage * g.pellets / 28F, 0.6F, 2.2F);
    }

    public static boolean flashing() {
        return System.currentTimeMillis() - lastShot < 45;
    }

    /** True while looking through a sniper scope. */
    public static boolean scoped() {
        Minecraft mc = Minecraft.getInstance();
        return aim > 0.85F && ClientEvents.aiming() && mc.options.getCameraType().isFirstPerson()
                && mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem g && g.gun.range >= 90;
    }

    /** Called every frame, also while the gun itself is hidden by the scope. */
    public static void frame() {
        long now = System.currentTimeMillis();
        float dt = Math.min(100, now - lastFrame) / 1000F;
        lastFrame = now;
        aim += ((ClientEvents.aiming() ? 1F : 0F) - aim) * Math.min(1F, dt * 13F);
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
        if (!(stack.getItem() instanceof GunItem item)) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float a = stack == player.getMainHandItem() ? aim : 0F;
        float reload = player.getCooldowns().getCooldownPercent(item, partial);
        if (reload > 0) a *= 0.2F;
        float t = (System.currentTimeMillis() - lastShot) / 150F;
        float kick = t < 1F && stack == player.getMainHandItem() ? (1F - t) * (1F - t) * power : 0F;
        boolean pistol = item.gun == GunType.P9 || item.gun == GunType.R44;
        float idle = Mth.sin((player.tickCount + partial) * 0.07F) * 0.004F * (1F - a);
        pose.translate(side * Mth.lerp(a, 0.42F, 0F), Mth.lerp(a, pistol ? -0.40F : -0.42F, pistol ? -0.27F : -0.305F) - equip * 0.7F + idle, Mth.lerp(a, pistol ? -0.78F : -0.70F, pistol ? -0.72F : -0.52F) + kick * 0.075F);
        pose.mulPose(Axis.XP.rotationDegrees(kick * Mth.lerp(a, 5.5F, 2.2F)));
        pose.mulPose(Axis.YP.rotationDegrees(side * Mth.lerp(a, 3.5F, 0F)));
        if (reload > 0) {
            float p = 1F - reload, in = Mth.sin(Mth.clamp(p * 1.15F, 0F, 1F) * Mth.PI), jolt = p > 0.78F && p < 0.88F ? 1F : 0F;
            pose.translate(-side * 0.05F * in, -0.13F * in + jolt * 0.03F, 0.05F * in);
            pose.mulPose(Axis.XP.rotationDegrees(24F * in));
            pose.mulPose(Axis.ZP.rotationDegrees(side * -32F * in));
        }
        return true;
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return hand == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.BOW_AND_ARROW : null;
    }
}
