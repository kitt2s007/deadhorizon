package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Guard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The guard and the patch of floor it is looking at. */
public class GuardRenderer extends HumanoidMobRenderer<Guard, PlayerModel<Guard>> {
    private static final String[] NAMES = {"museum", "bank", "castle", "statue"};
    private static final ResourceLocation[] SKINS = new ResourceLocation[4];
    private static final RenderType[] EYES = new RenderType[4];

    static {
        for (int i = 0; i < 4; i++) {
            SKINS[i] = DeadHorizon.rl("textures/entity/guard_" + NAMES[i] + ".png");
            EYES[i] = RenderType.eyes(DeadHorizon.rl("textures/entity/guard_" + NAMES[i] + "_glow.png"));
        }
    }

    public GuardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new RenderLayer<Guard, PlayerModel<Guard>>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, Guard g, float a, float b, float c, float d, float e, float f) {
                if (g.mood() == 3 || g.statue() && g.mood() == 0) return;
                getParentModel().renderToBuffer(pose, buffers.getBuffer(EYES[g.skin()]), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
            }
        });
    }

    @Override
    public void render(Guard g, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean down = g.mood() == 3;
        model.crouching = down;
        model.rightArmPose = g.mood() == 2 ? HumanoidModel.ArmPose.THROW_SPEAR : HumanoidModel.ArmPose.EMPTY;
        model.hat.visible = model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = model.leftPants.visible = model.rightPants.visible = false;
        super.render(g, yaw, partial, pose, buffers, light);
        if (down || g.statue() || g.isInvisible()) return;
        // the cone it sees: white, yellow when it wonders, red when it hunts
        int color = g.mood() == 2 ? 0xFF2818 : g.mood() == 1 ? 0xFFC020 : 0x9FC8FF;
        float r = (color >> 16 & 255) / 255F, gr = (color >> 8 & 255) / 255F, b = (color & 255) / 255F;
        float look = -Mth.rotLerp(partial, g.yHeadRotO, g.yHeadRot) * Mth.DEG_TO_RAD, half = 0.9F, far = (float) Guard.SIGHT * 0.62F;
        pose.pushPose();
        pose.translate(0, 0.06, 0);
        Matrix4f m = pose.last().pose();
        VertexConsumer v = buffers.getBuffer(RenderType.lightning());
        int n = 10;
        for (int i = 0; i < n; i++) {
            float a = look - half + 2 * half * i / n, c = look - half + 2 * half * (i + 1) / n;
            for (int side = 0; side < 2; side++) {
                float p = side == 0 ? a : c, q = side == 0 ? c : a;
                v.vertex(m, 0, 0, 0).color(r, gr, b, 0.34F).endVertex();
                v.vertex(m, Mth.sin(p) * far, 0, Mth.cos(p) * far).color(r, gr, b, 0.03F).endVertex();
                v.vertex(m, Mth.sin(q) * far, 0, Mth.cos(q) * far).color(r, gr, b, 0.03F).endVertex();
                v.vertex(m, 0, 0, 0).color(r, gr, b, 0.34F).endVertex();
            }
        }
        pose.popPose();
    }

    @Override
    protected void scale(Guard g, PoseStack pose, float partial) {
        float s = g.skin() == 1 ? 1.12F : g.statue() ? 1.08F : 1.02F;
        pose.scale(s, s, s);
        if (g.mood() == 3) pose.translate(0, 0.12F, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(Guard g) {
        return SKINS[g.skin()];
    }
}
