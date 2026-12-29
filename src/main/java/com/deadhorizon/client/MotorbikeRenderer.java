package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Motorbike;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Texture rows: 0 rubber and leather, 32 red paint, 64 steel, 96 lamp glass (128 x 128). */
public class MotorbikeRenderer extends EntityRenderer<Motorbike> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DeadHorizon.rl("motorbike"), "main");
    private static final ResourceLocation TEXTURE = DeadHorizon.rl("textures/entity/motorbike.png");
    private final ModelPart root, front, back, steer, lamp;

    public MotorbikeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        root = ctx.bakeLayer(LAYER);
        front = root.getChild("front");
        back = root.getChild("back");
        steer = root.getChild("steer");
        lamp = root.getChild("lamp");
        shadowRadius = 0.6F;
    }

    private static CubeListBuilder box(int v, float x, float y, float z, float w, float h, float d) {
        return CubeListBuilder.create().texOffs(0, v).addBox(x, y, z, w, h, d);
    }

    private static void tube(PartDefinition to, String name, int v, float x, float y0, float z0, float y1, float z1, float r) {
        float len = (float) Math.hypot(y1 - y0, z1 - z0);
        to.addOrReplaceChild(name, box(v, -r, 0, -r, 2 * r, len, 2 * r), PartPose.offsetAndRotation(x, y0, z0, (float) Math.atan2(z1 - z0, y1 - y0), 0, 0));
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int w = 0; w < 2; w++) {
            PartDefinition wheel = root.addOrReplaceChild(w == 0 ? "front" : "back", box(64, -1.6F, -1.4F, -1.4F, 3.2F, 2.8F, 2.8F), PartPose.offset(0, 18.5F, w == 0 ? -12 : 11));
            float half = w == 0 ? 1.3F : 1.7F;
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                wheel.addOrReplaceChild("tyre" + i, box(0, -half, -1.6F, -1.1F, half * 2, 3.2F, 2.2F), PartPose.offsetAndRotation(0, (float) Math.sin(a) * 4.6F, (float) Math.cos(a) * 4.6F, (float) -a, 0, 0));
                if (i % 2 == 0) wheel.addOrReplaceChild("spoke" + i, box(64, -0.4F, 0, -0.4F, 0.8F, 4, 0.8F), PartPose.rotation((float) a, 0, 0));
            }
        }
        // body, front is -z
        root.addOrReplaceChild("engine", box(64, -2.5F, 13, -3.5F, 5, 5.5F, 7), PartPose.ZERO);
        root.addOrReplaceChild("fins", box(64, -3, 11, -3, 6, 1, 5).texOffs(0, 64).addBox(-3, 13.2F, -3, 6, 0.7F, 5).texOffs(0, 64).addBox(-3, 15, -3, 6, 0.7F, 5), PartPose.ZERO);
        root.addOrReplaceChild("tank", box(32, -2.6F, 0, -6, 5.2F, 4.2F, 7.5F), PartPose.offsetAndRotation(0, 6.6F, -0.5F, 0.12F, 0, 0));
        root.addOrReplaceChild("side", box(32, -2.9F, 10.6F, 1.5F, 5.8F, 3, 5.5F), PartPose.ZERO);
        root.addOrReplaceChild("seat", box(0, -2.4F, 7.6F, 1, 4.8F, 2.2F, 7).texOffs(0, 0).addBox(-2.2F, 6.6F, 7.5F, 4.4F, 2.4F, 6.5F), PartPose.ZERO);
        root.addOrReplaceChild("tail", box(32, -1.8F, 9, 9, 3.6F, 1.6F, 6), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
        root.addOrReplaceChild("rack", box(64, -2.4F, 6.8F, 14, 4.8F, 0.7F, 4), PartPose.ZERO);
        root.addOrReplaceChild("rear_light", box(32, -1.2F, 9.4F, 15, 2.4F, 1.4F, 0.8F), PartPose.ZERO);
        root.addOrReplaceChild("guard_back", box(32, -2, 0, -4, 4, 0.8F, 8), PartPose.offsetAndRotation(0, 12.2F, 12.5F, -0.25F, 0, 0));
        tube(root, "arm_r", 64, -2.2F, 16, 2, 18.5F, 11, 0.6F);
        tube(root, "arm_l", 64, 2.2F, 16, 2, 18.5F, 11, 0.6F);
        tube(root, "frame", 64, 0, 9, -6, 17, -3, 0.8F);
        tube(root, "pipe", 64, 3.2F, 17, -2, 16, 13, 0.9F);
        root.addOrReplaceChild("pegs", box(64, -5, 17.4F, -0.5F, 10, 0.8F, 1.2F).texOffs(0, 64).addBox(-4.6F, 16.6F, 6.5F, 9.2F, 0.8F, 1.2F), PartPose.ZERO);
        PartDefinition steer = root.addOrReplaceChild("steer", box(64, -7, -13.6F, 1.6F, 14, 1, 1)
                .texOffs(0, 0).addBox(-8.5F, -13.9F, 1.3F, 3.5F, 1.6F, 1.6F).texOffs(0, 0).addBox(5, -13.9F, 1.3F, 3.5F, 1.6F, 1.6F)
                .texOffs(0, 32).addBox(-2.2F, -13, -0.6F, 4.4F, 4.4F, 2.2F)
                .texOffs(0, 64).addBox(-6.6F, -17, 2, 0.6F, 3.4F, 0.6F).texOffs(0, 64).addBox(6, -17, 2, 0.6F, 3.4F, 0.6F)
                .texOffs(0, 64).addBox(-8, -18.6F, 1.8F, 3, 2, 0.8F).texOffs(0, 64).addBox(5, -18.6F, 1.8F, 3, 2, 0.8F), PartPose.offset(0, 18.5F, -12));
        tube(steer, "fork_r", 64, -2, 0, 0, -12, 3, 0.6F);
        tube(steer, "fork_l", 64, 2, 0, 0, -12, 3, 0.6F);
        steer.addOrReplaceChild("guard", box(32, -1.8F, -7.2F, -3.5F, 3.6F, 0.8F, 7), PartPose.rotation(-0.1F, 0, 0));
        root.addOrReplaceChild("lamp", box(96, -1.6F, 0, 0, 3.2F, 3, 0.8F), PartPose.offset(0, 6.2F, -13.1F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void render(Motorbike b, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 1.5F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180F - Mth.rotLerp(partial, b.yRotO, b.getYRot())));
        pose.scale(-1F, -1F, 1F);
        boolean ridden = b.isVehicle();
        // leans into turns around the ground, and rests on its stand when parked
        pose.translate(0, 1.5F, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(ridden ? b.lean : 9F));
        pose.translate(0, -1.5F, 0);
        front.xRot = back.xRot = -b.spin;
        steer.yRot = ridden ? -b.lean * 0.012F : 0.35F;
        var buf = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        lamp.visible = false;
        root.render(pose, buf, light, OverlayTexture.NO_OVERLAY);
        lamp.visible = true;
        lamp.render(pose, buf, ridden && b.fuel() > 0 ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(b, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(Motorbike b) {
        return TEXTURE;
    }
}
