package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.ZombieType;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = DeadHorizon.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping RELOAD = new KeyMapping("key.deadhorizon.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.deadhorizon");

    private ClientSetup() {}

    public static ModelLayerLocation layer(ZombieType z) {
        return new ModelLayerLocation(DeadHorizon.rl(z.id), "main");
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (ZombieType z : ZombieType.values()) e.registerLayerDefinition(layer(z), () -> HordeModel.create(z));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        for (ZombieType z : ZombieType.values()) e.registerEntityRenderer(DeadHorizon.ZOMBIES.get(z).get(), ctx -> new HordeRenderer(ctx, z));
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("hud", Hud::render);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(RELOAD);
    }
}
