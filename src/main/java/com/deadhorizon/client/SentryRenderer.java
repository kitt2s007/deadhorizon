package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.SentryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The turning head of the turret; the base is an ordinary block model. */
public class SentryRenderer implements BlockEntityRenderer<SentryBlockEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DeadHorizon.rl("sentry"), "main");
    private static final ResourceLocation[] TEXTURES = {DeadHorizon.rl("textures/entity/sentry.png"), DeadHorizon.rl("textures/entity/flame_turret.png"), DeadHorizon.rl("textures/entity/tesla_turret.png"), DeadHorizon.rl("textures/entity/laser_turret.png"), DeadHorizon.rl("textures/entity/mortar_turret.png"), DeadHorizon.rl("textures/entity/frost_turret.png"), DeadHorizon.rl("textures/entity/heal_turret.png"), DeadHorizon.rl("textures/entity/magnet_turret.png")};
    private final ModelPart head, barrels;

    public SentryRenderer(BlockEntityRendererProvider.Context ctx) {
        ModelPart root = ctx.bakeLayer(LAYER);
        this.head = root.getChild("head");
        this.barrels = head.getChild("barrels");
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition head = mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -6, -4.5F, 8, 6, 9)
                .texOffs(20, 24).addBox(4, -5, -2, 2, 5, 6)
                .texOffs(20, 38).addBox(-1.5F, -8, -1, 3, 2, 4)
                .texOffs(40, 40).addBox(-3, 0, -3, 6, 1, 6), PartPose.offset(0, 0, 0));
        head.addOrReplaceChild("barrels", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-2.7F, -4.4F, -12, 2, 2, 8)
                .texOffs(0, 24).addBox(0.7F, -4.4F, -12, 2, 2, 8), PartPose.offset(0, 0, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(SentryBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        be.shownYaw += Mth.wrapDegrees(be.yaw - be.shownYaw) * 0.18F;
        be.shownPitch += (be.pitch - be.shownPitch) * 0.18F;
        if (be.seenShots != be.shots) {
            be.seenShots = be.shots;
            be.kick = 1F;
        }
        be.kick *= 0.82F;
        pose.pushPose();
        pose.translate(0.5, 0.58, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180F - be.shownYaw));
        pose.scale(1F, -1F, -1F);
        pose.mulPose(Axis.YP.rotationDegrees(180F));
        head.xRot = (be.ammo > 0 ? be.shownPitch : 22F) * Mth.DEG_TO_RAD;
        barrels.z = be.kick * 1.8F;
        head.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURES[be.kind().ordinal()])), light, overlay);
        pose.popPose();
    }
}
