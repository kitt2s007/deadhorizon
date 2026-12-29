package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Survivor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SurvivorRenderer extends HumanoidMobRenderer<Survivor, PlayerModel<Survivor>> {
    private static final ResourceLocation[] SKINS = {skin("trader"), skin("medic"), skin("guard"), skin("mechanic"), skin("cook")};

    public SurvivorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.45F);
    }

    private static ResourceLocation skin(String n) {
        return DeadHorizon.rl("textures/entity/survivor_" + n + ".png");
    }

    @Override
    public void render(Survivor s, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model.crouching = s.state() == Survivor.LOST; // hiding
        model.rightArmPose = s.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.BOW_AND_ARROW;
        // the outer skin layer is not painted
        model.hat.visible = model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = model.leftPants.visible = model.rightPants.visible = false;
        super.render(s, yaw, partial, pose, buffers, light);
    }

    @Override
    protected void scale(Survivor s, PoseStack pose, float partial) {
        pose.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public ResourceLocation getTextureLocation(Survivor s) {
        return SKINS[s.job().ordinal()];
    }
}
