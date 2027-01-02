package com.deadhorizon.client;

import com.deadhorizon.Devices;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;

/** A relic floating behind glass. */
public class CaseRenderer implements BlockEntityRenderer<Devices.DeviceEntity> {
    private final ItemRenderer items;

    public CaseRenderer(BlockEntityRendererProvider.Context ctx) {
        items = ctx.getItemRenderer();
    }

    @Override
    public void render(Devices.DeviceEntity e, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (e.item.isEmpty() || e.getLevel() == null) return;
        float t = e.getLevel().getGameTime() % 72000 + partial;
        pose.pushPose();
        pose.translate(0.5, 0.58 + Math.sin(t * 0.06) * 0.03, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(t * 2));
        pose.scale(0.9F, 0.9F, 0.9F);
        items.renderStatic(e.item, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT, overlay, pose, buffers, e.getLevel(), 0);
        pose.popPose();
    }
}
