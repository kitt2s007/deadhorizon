package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Loot9;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Whoever hides in the crate looks like a crate. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Disguise {
    private Disguise() {}

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre e) {
        if (!Loot9.boxed(e.getEntity())) return;
        e.setCanceled(true);
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.BARREL.defaultBlockState(), pose, e.getMultiBufferSource(), e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
