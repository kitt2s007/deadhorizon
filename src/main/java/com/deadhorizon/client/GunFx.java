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
                && mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem g && g.gun.scoped();
    }

    static float aim() {
        return aim;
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
        boolean pistol = item.gun.small(), twin = item.gun == GunType.TWIN;
        float idle = Mth.sin((player.tickCount + partial) * 0.07F) * 0.004F * (1F - a);
        pose.translate(side * Mth.lerp(a, twin ? 0.04F : 0.42F, 0F), Mth.lerp(a, pistol ? -0.40F : -0.42F, pistol ? -0.27F : -0.305F) - equip * 0.7F + idle, Mth.lerp(a, pistol ? -0.78F : -0.70F, pistol ? -0.72F : -0.52F) + kick * 0.075F);
        pose.mulPose(Axis.XP.rotationDegrees(kick * Mth.lerp(a, 5.5F, 2.2F)));
        pose.mulPose(Axis.YP.rotationDegrees(side * Mth.lerp(a, 3.5F, 0F)));
        if (reload > 0) {
            float p = 1F - reload, in = Mth.sin(Mth.clamp(p * 1.15F, 0F, 1F) * Mth.PI), jolt = p > 0.78F && p < 0.88F ? 1F : 0F;
            pose.translate(-side * 0.05F * in, -0.13F * in + jolt * 0.03F, 0.05F * in);
            pose.mulPose(Axis.XP.rotationDegrees(24F * in));
            pose.mulPose(Axis.ZP.rotationDegrees(side * -32F * in));
        }
        if (com.deadhorizon.Options.HANDS.get() && stack == player.getMainHandItem() && !player.isInvisible()) hands(pose, player, side, item.gun, reload > 0 ? Mth.sin(Mth.clamp((1F - reload) * 1.15F, 0F, 1F) * Mth.PI) : 0F, partial);
        return true;
    }

    /** Both arms of the player's own skin, holding the grip and the front of the gun. */
    private static void hands(PoseStack pose, LocalPlayer p, int side, GunType g, float reload, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r)) return;
        var buffers = mc.renderBuffers().bufferSource();
        int light = mc.getEntityRenderDispatcher().getPackedLightCoords(p, partial);
        if (g == GunType.TWIN) { // one gun in each hand
            arm(pose, r, p, buffers, light, true, 0.17F, 0.0F, 0.30F, 0.36F, -0.62F, 0.80F);
            arm(pose, r, p, buffers, light, false, -0.17F, 0.0F - reload * 0.3F, 0.30F, -0.36F, -0.62F, 0.80F);
            return;
        }
        boolean pistol = g.small(), box = g == GunType.VULCAN;
        arm(pose, r, p, buffers, light, side > 0, side * 0.015F, pistol ? 0.03F : 0.05F, pistol ? 0.30F : 0.33F, side * 0.42F, -0.62F, 0.80F);
        float z = pistol ? 0.24F : box ? 0.06F : -0.17F;
        arm(pose, r, p, buffers, light, side < 0, -side * 0.02F, (pistol ? 0.0F : 0.075F) - reload * 0.34F, z + reload * 0.16F, -side * 0.62F, -0.62F, 0.72F);
    }

    private static void arm(PoseStack pose, net.minecraft.client.renderer.entity.player.PlayerRenderer r, LocalPlayer p, net.minecraft.client.renderer.MultiBufferSource buffers, int light, boolean right,
                            float x, float y, float z, float dx, float dy, float dz) {
        pose.pushPose();
        pose.translate(x, y, z);
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        // the model's arm points down (+y in model space is the hand), so its shoulder is turned towards the given direction
        pose.mulPose(new org.joml.Quaternionf().rotationTo(0F, -1F, 0F, dx / len, dy / len, dz / len));
        pose.scale(0.5F, 0.72F, 0.5F);
        pose.translate(right ? 6 / 16F : -6 / 16F, -11 / 16F, 0);
        if (right) r.renderRightHand(pose, buffers, light, p);
        else r.renderLeftHand(pose, buffers, light, p);
        pose.popPose();
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return hand == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.BOW_AND_ARROW : null;
    }
}
