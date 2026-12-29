package com.deadhorizon.client;

import com.deadhorizon.Bicycle;
import com.deadhorizon.DeadHorizon;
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
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BicycleRenderer extends EntityRenderer<Bicycle> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DeadHorizon.rl("bicycle"), "main");
    private static final ResourceLocation TEXTURE = DeadHorizon.rl("textures/entity/bicycle.png");
    private final ModelPart root, front, back, steer;

    public BicycleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        root = ctx.bakeLayer(LAYER);
        front = root.getChild("front");
        back = root.getChild("back");
        steer = root.getChild("steer");
        shadowRadius = 0.4F;
    }

    private static void tube(PartDefinition to, String name, int v, float y0, float z0, float y1, float z1, float r) {
        float len = (float) Math.hypot(y1 - y0, z1 - z0);
        to.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, v).addBox(-r, 0, -r, 2 * r, len, 2 * r), PartPose.offsetAndRotation(0, y0, z0, (float) Math.atan2(z1 - z0, y1 - y0), 0, 0));
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int w = 0; w < 2; w++) {
            PartDefinition wheel = root.addOrReplaceChild(w == 0 ? "front" : "back", CubeListBuilder.create().texOffs(0, 45).addBox(-1.2F, -1, -1, 2.4F, 2, 2), PartPose.offset(0, 18, w == 0 ? -10 : 10));
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                wheel.addOrReplaceChild("rim" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-0.7F, -1.75F, -0.7F, 1.4F, 3.5F, 1.4F), PartPose.offsetAndRotation(0, (float) Math.sin(a) * 5.4F, (float) Math.cos(a) * 5.4F, (float) -a, 0, 0));
                if (i % 2 == 0) wheel.addOrReplaceChild("spoke" + i, CubeListBuilder.create().texOffs(20, 45).addBox(-0.15F, 0, -0.15F, 0.3F, 5, 0.3F), PartPose.rotation((float) a, 0, 0));
            }
        }
        tube(root, "f1", 22, 18, 10, 9, 5, 0.6F);
        tube(root, "f2", 22, 9, 5, 9, -6, 0.6F);
        tube(root, "f3", 22, 9, 4, 18, 1, 0.6F);
        tube(root, "f4", 22, 18, 1, 9.5F, -6, 0.6F);
        tube(root, "f5", 22, 18, 10, 18, 1, 0.5F);
        root.addOrReplaceChild("seat", CubeListBuilder.create().texOffs(0, 0).addBox(-2, 0, 0, 4, 1.5F, 6).texOffs(20, 45).addBox(-0.4F, 1.5F, 1.5F, 0.8F, 3, 0.8F), PartPose.offset(0, 5, 2.5F));
        root.addOrReplaceChild("pedals", CubeListBuilder.create().texOffs(0, 45).addBox(-3.5F, 17.4F, 0, 7, 1, 2), PartPose.ZERO);
        PartDefinition steer = root.addOrReplaceChild("steer", CubeListBuilder.create().texOffs(0, 45).addBox(-6, -13, -0.5F, 12, 1, 1).texOffs(0, 0).addBox(-7.5F, -13.2F, -0.7F, 3, 1.4F, 1.4F).texOffs(0, 0).addBox(4.5F, -13.2F, -0.7F, 3, 1.4F, 1.4F), PartPose.offset(0, 18, -10));
        tube(steer, "fork", 45, 0, 0, -12.5F, 3.6F, 0.55F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(Bicycle b, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 1.5F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180F - Mth.rotLerp(partial, b.yRotO, b.getYRot())));
        pose.scale(-1F, -1F, 1F);
        float roll = b.walkAnimation.position(partial) * 0.9F;
        front.xRot = back.xRot = -roll;
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(b, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Bicycle b) {
        return TEXTURE;
    }
}
