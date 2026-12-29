package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.HordeZombie;
import com.deadhorizon.ZombieType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class HordeRenderer extends MobRenderer<HordeZombie, HordeModel> {
    private final ResourceLocation texture;
    private final float size;

    public HordeRenderer(EntityRendererProvider.Context ctx, ZombieType kind) {
        super(ctx, new HordeModel(ctx.bakeLayer(ClientSetup.layer(kind)), kind), 0.4F * kind.scale);
        this.texture = DeadHorizon.rl("textures/entity/" + kind.id + ".png");
        this.size = kind.scale;
        RenderType glow = RenderType.eyes(DeadHorizon.rl("textures/entity/" + kind.id + "_glow.png"));
        addLayer(new EyesLayer<HordeZombie, HordeModel>(this) {
            @Override
            public RenderType renderType() {
                return glow;
            }
        });
    }

    @Override
    protected void scale(HordeZombie z, PoseStack pose, float partial) {
        // small differences so a crowd does not look cloned
        float v = size * (0.96F + (z.getId() * 31 % 9) * 0.01F);
        pose.scale(v, v, v);
    }

    @Override
    public ResourceLocation getTextureLocation(HordeZombie z) {
        return texture;
    }
}
