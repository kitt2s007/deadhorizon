package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.StoryNpc;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class StoryNpcRenderer extends HumanoidMobRenderer<StoryNpc, PlayerModel<StoryNpc>> {
    private static final float BIG = 2.15F;

    public StoryNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.45F);
    }

    private void layers(boolean on) {
        model.hat.visible = model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = model.leftPants.visible = model.rightPants.visible = on;
    }

    @Override
    public void render(StoryNpc s, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (s.mode() == StoryNpc.STATUE) {
            statue(s, pose, buffers, light);
            return;
        }
        boolean scene = StoryHud.scene();
        if (!scene && s.mode() == StoryNpc.FOLLOW && entityRenderDispatcher.camera.getPosition().distanceToSqr(s.getEyePosition()) < 1.7) return; // in the player's face
        model.crouching = s.mode() == StoryNpc.COWER;
        model.rightArmPose = s.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.BOW_AND_ARROW;
        layers(false);
        super.render(s, yaw, partial, pose, buffers, light);
    }

    /** Twice as large as life, in warm bronze, one arm raised towards the sky. */
    private void statue(StoryNpc s, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean first = s.who().equals("kiet");
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180F - s.yBodyRot + (first ? 8 : -8)));
        pose.scale(-BIG, -BIG, BIG);
        pose.translate(0, -1.501F, 0);
        model.setAllVisible(true);
        layers(true);
        model.young = model.crouching = model.riding = false;
        model.attackTime = 0;
        model.leftArmPose = model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.setupAnim(s, 0, 0, 0, 0, -8);
        model.rightArm.xRot = first ? -2.75F : -0.35F;
        model.rightArm.zRot = first ? -0.12F : 0.5F;
        model.leftArm.xRot = first ? -0.3F : -2.75F;
        model.leftArm.zRot = first ? -0.45F : 0.12F;
        model.rightLeg.xRot = 0.12F;
        model.leftLeg.xRot = -0.18F;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(s))), light, OverlayTexture.NO_OVERLAY, 1F, 0.86F, 0.62F, 1F);
        pose.popPose();
    }

    /** The line on the screen already says who is talking. */
    @Override
    protected boolean shouldShowName(StoryNpc s) {
        return !StoryHud.scene() && super.shouldShowName(s) && entityRenderDispatcher.camera.getPosition().distanceToSqr(s.position()) > 9;
    }

    @Override
    protected void scale(StoryNpc s, PoseStack pose, float partial) {
        float k = s.child() ? 0.68F : s.who().equals("hac") ? 1.02F : 0.9375F;
        pose.scale(k, k, k);
    }

    @Override
    public ResourceLocation getTextureLocation(StoryNpc s) {
        String who = s.who();
        if (who.equals("kiet") || who.equals("db")) return StoryHud.skin(who, ClientState.heroes[who.equals("kiet") ? 0 : 1]);
        return DeadHorizon.rl("textures/entity/story_" + who + ".png");
    }
}
