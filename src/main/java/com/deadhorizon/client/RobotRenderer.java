package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.ScrapBot;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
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
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Texture rows of 32: rusty plates, dark steel, yellow paint, light (128 x 128). */
public class RobotRenderer extends MobRenderer<ScrapBot, RobotRenderer.Shape> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(DeadHorizon.rl("scrap_bot"), "main");
    private static final ResourceLocation TEXTURE = DeadHorizon.rl("textures/entity/scrap_bot.png");

    public RobotRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Shape(ctx.bakeLayer(LAYER)), 0.45F);
        addLayer(new RenderLayer<ScrapBot, Shape>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, ScrapBot b, float a, float s, float p, float age, float y, float x) {
                if (b.broken() && b.tickCount % 23 > 2) return; // the eye only flickers
                getParentModel().lights(pose, buffers.getBuffer(RenderType.eyes(TEXTURE)));
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(ScrapBot b) {
        return TEXTURE;
    }

    public static class Shape extends HierarchicalModel<ScrapBot> {
        private final ModelPart root, body, head, eye, right, left, saw, gun, shield, blade, barrel, legR, legL;

        Shape(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            eye = head.getChild("eye");
            right = body.getChild("right");
            left = body.getChild("left");
            saw = right.getChild("saw");
            blade = saw.getChild("blade");
            gun = right.getChild("gun");
            barrel = gun.getChild("barrel");
            shield = left.getChild("shield");
            legR = root.getChild("leg_r");
            legL = root.getChild("leg_l");
        }

        private static CubeListBuilder box(int v, float x, float y, float z, float w, float h, float d) {
            return CubeListBuilder.create().texOffs(0, v).addBox(x, y, z, w, h, d);
        }

        public static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", box(0, -5, -9, -3.5F, 10, 9, 7).texOffs(0, 64).addBox(-3.5F, -7.5F, -4.1F, 7, 4, 1).texOffs(0, 32).addBox(-3, -8, 3.5F, 6, 7, 2.5F)
                    .texOffs(0, 32).addBox(-2.4F, -13, 4, 1.2F, 6, 1.2F).texOffs(0, 32).addBox(1.2F, -11.5F, 4, 1.2F, 5, 1.2F).texOffs(0, 32).addBox(-3.5F, 0, -2.5F, 7, 2, 5), PartPose.offset(0, 15, 0));
            PartDefinition head = body.addOrReplaceChild("head", box(0, -4, -6, -3.5F, 8, 6, 7).texOffs(0, 64).addBox(-4.4F, -6.6F, -3.9F, 8.8F, 1.6F, 7.8F).texOffs(0, 32).addBox(-3.2F, -4.6F, -4.2F, 6.4F, 3.4F, 1).texOffs(0, 32).addBox(2.4F, -11, 0, 0.7F, 5, 0.7F), PartPose.offset(0, -9.5F, 0));
            head.addOrReplaceChild("eye", box(96, -1.6F, -4.3F, -4.7F, 3.2F, 2.8F, 0.7F).texOffs(0, 96).addBox(2.1F, -12.2F, -0.3F, 1.3F, 1.3F, 1.3F), PartPose.ZERO);
            PartDefinition right = body.addOrReplaceChild("right", box(32, -3, -1.5F, -1.5F, 3, 6, 3).texOffs(0, 64).addBox(-3.6F, -2.2F, -2, 4, 2.4F, 4), PartPose.offset(-5, -6.5F, 0));
            PartDefinition saw = right.addOrReplaceChild("saw", box(0, -1.5F, 0, -1.5F, 3, 5, 3), PartPose.offset(-1.5F, 4, 0));
            PartDefinition blade = saw.addOrReplaceChild("blade", box(32, -0.5F, -1, -1, 1, 2, 2), PartPose.offset(0, 7, 0));
            for (int i = 0; i < 8; i++) blade.addOrReplaceChild("tooth" + i, box(32, -0.35F, -4.4F, -1.8F, 0.7F, 4.4F, 3.6F), PartPose.rotation(i * Mth.PI / 4, 0, 0));
            PartDefinition gun = right.addOrReplaceChild("gun", box(0, -2, 0, -2, 4, 5, 4).texOffs(0, 64).addBox(-3.2F, 1, -1, 1.4F, 3, 3), PartPose.offset(-1.5F, 4, 0));
            PartDefinition barrel = gun.addOrReplaceChild("barrel", CubeListBuilder.create(), PartPose.offset(0, 5, 0));
            for (int i = 0; i < 4; i++) barrel.addOrReplaceChild("b" + i, box(32, (i % 2) * 1.6F - 1.4F, 0, (i / 2) * 1.6F - 1.4F, 1.1F, 5.5F, 1.1F), PartPose.ZERO);
            PartDefinition left = body.addOrReplaceChild("left", box(32, 0, -1.5F, -1.5F, 3, 6, 3).texOffs(0, 64).addBox(-0.4F, -2.2F, -2, 4, 2.4F, 4).texOffs(0, 0).addBox(0.2F, 4.5F, -1.3F, 2.6F, 5, 2.6F).texOffs(0, 32).addBox(-0.2F, 9, -1, 1, 2.4F, 2).texOffs(0, 32).addBox(2.2F, 9, -1, 1, 2.4F, 2), PartPose.offset(5, -6.5F, 0));
            left.addOrReplaceChild("shield", box(0, -5.5F, -1, -1, 11, 15, 1.4F).texOffs(0, 64).addBox(-5.5F, 1.5F, -1.5F, 11, 2, 0.6F).texOffs(0, 64).addBox(-5.5F, 9, -1.5F, 11, 2, 0.6F).texOffs(0, 32).addBox(-1.6F, 4.6F, -2.2F, 3.2F, 3.2F, 1.2F), PartPose.offsetAndRotation(1.4F, 9, 0, 1.35F, 0, 0));
            for (int s = -1; s < 2; s += 2) root.addOrReplaceChild(s < 0 ? "leg_r" : "leg_l", box(32, -1.3F, 0, -1.3F, 2.6F, 5, 2.6F).texOffs(0, 0).addBox(-1.9F, 4.5F, -3, 3.8F, 2.5F, 5.4F), PartPose.offset(s * 2.6F, 17, 0));
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(ScrapBot b, float limb, float swing, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            int arm = b.arm();
            saw.visible = arm == ScrapBot.SAW;
            gun.visible = arm == ScrapBot.GUN;
            shield.visible = arm == ScrapBot.SHIELD;
            if (b.broken()) { // sits down with its head on its chest
                body.y = 21;
                body.xRot = 0.3F;
                head.xRot = 0.6F;
                head.zRot = 0.2F;
                right.zRot = 0.3F;
                left.zRot = -0.3F;
                legR.xRot = legL.xRot = -1.4F;
                legR.y = legL.y = 21;
                return;
            }
            head.yRot = yaw * Mth.DEG_TO_RAD;
            head.xRot = pitch * Mth.DEG_TO_RAD;
            body.y += Math.abs(Mth.sin(limb * 0.9F)) * 0.8F * swing + Mth.sin(age * 0.1F) * 0.15F;
            body.zRot = Mth.sin(limb * 0.9F) * 0.06F * swing;
            legR.xRot = Mth.cos(limb * 0.9F) * 0.9F * swing;
            legL.xRot = -legR.xRot;
            right.xRot = -legR.xRot * 0.5F;
            left.xRot = legR.xRot * 0.5F;
            boolean busy = b.work() > 0;
            if (arm == ScrapBot.SAW) {
                blade.xRot = busy ? age * 2.2F : age * 0.05F;
                if (busy) right.xRot = -1.35F + Mth.sin(age * 0.9F) * 0.35F;
            } else if (arm == ScrapBot.GUN) {
                right.xRot = busy ? -Mth.HALF_PI + head.xRot : -0.5F;
                right.yRot = busy ? head.yRot * 0.6F : 0;
                barrel.yRot = busy ? age * 1.6F : 0;
            } else {
                left.xRot = -1.35F + (busy ? -0.3F : 0);
                left.yRot = busy ? 0.2F : 0.45F;
            }
        }

        /** Only the eye and the lamp on the antenna. */
        void lights(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer to) {
            pose.pushPose();
            for (ModelPart p : new ModelPart[]{root, body, head}) p.translateAndRotate(pose);
            eye.render(pose, to, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
