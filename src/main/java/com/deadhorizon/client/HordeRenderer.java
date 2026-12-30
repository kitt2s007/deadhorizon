package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.HordeZombie;
import com.deadhorizon.Options;
import com.deadhorizon.ZombieType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class HordeRenderer extends MobRenderer<HordeZombie, HordeModel> {
    private final ResourceLocation[] skins;
    private final float size;
    private final ZombieType kind;

    public HordeRenderer(EntityRendererProvider.Context ctx, ZombieType kind) {
        super(ctx, new HordeModel(ctx.bakeLayer(ClientSetup.layer(kind)), kind), kind.giant() ? 0.5F * kind.width : 0.4F * kind.scale);
        this.size = kind.scale;
        this.kind = kind;
        int n = kind.looks();
        this.skins = new ResourceLocation[n];
        RenderType[] glows = new RenderType[n];
        for (int i = 0; i < n; i++) {
            String base = "textures/entity/" + kind.id + (n > 1 ? "_" + i : "");
            skins[i] = DeadHorizon.rl(base + ".png");
            glows[i] = RenderType.eyes(DeadHorizon.rl(base + "_glow.png"));
        }
        addLayer(new RenderLayer<HordeZombie, HordeModel>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, HordeZombie z, float a, float b, float c, float d, float e, float f) {
                if (z.fall > 0 || z.isInvisible() || !z.kind.boss() && far(z)) return; // dead eyes do not glow
                if (z.kind == ZombieType.MIMIC && z.asleep()) return;
                getParentModel().renderToBuffer(pose, buffers.getBuffer(glows[z.getId() % n]), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
            }
        });
        extras();
    }

    /** The second body of a sewn one and the stolen gun. */
    private void extras() {
        addLayer(new RenderLayer<HordeZombie, HordeModel>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, HordeZombie z, float a, float b, float c, float d, float e, float f) {
                if (z.graft() == null || z.isInvisible()) return;
                getParentModel().sewn(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(skin(z.graft()))), light, getOverlayCoords(z, 0F), 1F);
                getParentModel().cut(true);
            }
        });
        if (kind == ZombieType.THIEF) addLayer(new RenderLayer<HordeZombie, HordeModel>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, HordeZombie z, float a, float b, float c, float d, float e, float f) {
                if (!z.armed()) return;
                pose.pushPose();
                getParentModel().toHand(pose);
                pose.mulPose(Axis.XP.rotationDegrees(-90F));
                pose.mulPose(Axis.YP.rotationDegrees(180F));
                pose.translate(1 / 16F, 0.125F, -0.42F);
                Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(z, z.getMainHandItem(), net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
                pose.popPose();
            }
        });
    }

    private static ResourceLocation skin(ZombieType k) {
        return DeadHorizon.rl("textures/entity/" + k.id + (k.looks() > 1 ? "_0" : "") + ".png");
    }

    private static boolean far(HordeZombie z) {
        double d = Options.BODIES.get();
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(z.position()) > d * d;
    }

    @Override
    public void render(HordeZombie z, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        // vanilla paints a body red for as long as it is dead; here only for the first moments
        int dead = z.deathTime;
        z.fall = dead;
        if (dead > 6) z.deathTime = 0;
        float shadow = shadowRadius;
        if (!z.kind.boss() && far(z)) shadowRadius = 0;
        getModel().cut(z.graft() != null);
        super.render(z, yaw, partial, pose, buffers, light);
        getModel().cut(false);
        shadowRadius = shadow;
        z.deathTime = dead;
    }

    @Override
    protected void setupRotations(HordeZombie z, PoseStack pose, float age, float yaw, float partial) {
        int dead = z.deathTime;
        z.deathTime = 0;
        super.setupRotations(z, pose, age, yaw, partial);
        z.deathTime = dead;
        if (z.kind == ZombieType.CRAWLER && z.mode() == 1) { // head down from the ceiling
            pose.translate(0, z.getBbHeight(), 0);
            pose.mulPose(Axis.ZP.rotationDegrees(180F));
        }
        if (z.kind == ZombieType.MIMIC && z.fall > 0) return;
        if (z.fall <= 0) return;
        float t = Mth.clamp((z.fall + partial - 1) / (z.kind.giant() ? 34F : 13F), 0F, 1F);
        boolean back = z.getId() % 3 != 0;
        float sink = z.fall > (z.kind.giant() ? 90 : 48) ? (z.fall - (z.kind.giant() ? 90 : 48)) * 0.012F : 0F;
        pose.translate(0, 0.12F * size * t - sink, 0);
        pose.mulPose(Axis.XP.rotationDegrees((back ? 88F : -88F) * t * t));
        pose.mulPose(Axis.ZP.rotationDegrees(((z.getId() * 13 % 40) - 20) * t));
    }

    @Override
    protected float getFlipDegrees(HordeZombie z) {
        return 0F;
    }

    @Override
    protected void scale(HordeZombie z, PoseStack pose, float partial) {
        // small differences so a crowd does not look cloned
        float v = size * (0.96F + (z.getId() * 31 % 9) * 0.01F);
        if (z.kind == ZombieType.SPLITTER && z.mode() == 1) v *= 0.6F;
        if (z.kind == ZombieType.MIMIC) v = 1F; // exactly a chest
        pose.scale(v, v, v);
    }

    private static final ResourceLocation CONDUCTOR = com.deadhorizon.DeadHorizon.rl("textures/entity/conductor.png");

    @Override
    public ResourceLocation getTextureLocation(HordeZombie z) {
        if (z.kind == com.deadhorizon.ZombieType.PATIENT_ZERO && z.hasCustomName()) return CONDUCTOR;
        return skins[z.getId() % skins.length];
    }
}
