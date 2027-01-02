package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Skin;
import com.deadhorizon.ZombieType;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.level.block.Blocks;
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

    public static final KeyMapping MAP = new KeyMapping("key.deadhorizon.map", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.deadhorizon");

    public static final KeyMapping PING = new KeyMapping("key.deadhorizon.ping", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.deadhorizon");
    public static final KeyMapping LIGHT = new KeyMapping("key.deadhorizon.light", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.deadhorizon");
    public static final KeyMapping OPTIONS = new KeyMapping("key.deadhorizon.options", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.deadhorizon");

    public static final KeyMapping RECIPES = new KeyMapping("key.deadhorizon.recipes", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.deadhorizon");

    public static final KeyMapping NEXT = new KeyMapping("key.deadhorizon.next", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.deadhorizon");

    public static final KeyMapping JOURNAL = new KeyMapping("key.deadhorizon.journal", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.deadhorizon");

    private ClientSetup() {}

    @SubscribeEvent
    public static void particles(net.minecraftforge.client.event.RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(DeadHorizon.BLOOD.get(), Particles.Blood::new);
        e.registerSpriteSet(DeadHorizon.SHELL.get(), Particles.Shell::new);
        e.registerSpriteSet(DeadHorizon.BULLET_HOLE.get(), Particles.Holes::new);
    }

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(DeadHorizon.BAG_MENU.get(), BagScreen::new);
            for (var gun : DeadHorizon.GUNS.values()) {
                ItemProperties.register(gun.get(), DeadHorizon.rl("skin"), (stack, level, entity, seed) -> {
                    Skin s = Skin.of(stack);
                    return s == null ? 0F : (s.ordinal() + 1) * 0.25F;
                });
                ItemProperties.register(gun.get(), DeadHorizon.rl("flash"), (stack, level, entity, seed) ->
                        entity != null && entity == Minecraft.getInstance().player && stack == entity.getMainHandItem() && GunFx.flashing() ? 1F : 0F);
            }
        });
    }

    /** Spruce and birch leaves ignore biome colours, so they are tinted here. */
    @SubscribeEvent
    public static void colors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Block e) {
        e.register((state, level, pos, tint) -> 0x5F5636, Blocks.SPRUCE_LEAVES);
        e.register((state, level, pos, tint) -> 0x84713F, Blocks.BIRCH_LEAVES);
    }

    public static ModelLayerLocation layer(ZombieType z) {
        return new ModelLayerLocation(DeadHorizon.rl(z.id), "main");
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (ZombieType z : ZombieType.values()) e.registerLayerDefinition(layer(z), () -> HordeModel.create(z));
        e.registerLayerDefinition(RobotRenderer.LAYER, RobotRenderer.Shape::create);
        e.registerLayerDefinition(SentryRenderer.LAYER, SentryRenderer::create);
        e.registerLayerDefinition(BicycleRenderer.LAYER, BicycleRenderer::create);
        e.registerLayerDefinition(MotorbikeRenderer.LAYER, MotorbikeRenderer::create);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        for (ZombieType z : ZombieType.values()) e.registerEntityRenderer(DeadHorizon.ZOMBIES.get(z).get(), ctx -> new HordeRenderer(ctx, z));
        e.registerEntityRenderer(DeadHorizon.THROWN.get(), ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 0.9F, false));
        e.registerEntityRenderer(DeadHorizon.BOULDER.get(), ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 5F, false));
        e.registerEntityRenderer(DeadHorizon.BICYCLE_ENTITY.get(), BicycleRenderer::new);
        e.registerEntityRenderer(DeadHorizon.GUARD.get(), GuardRenderer::new);
        e.registerEntityRenderer(DeadHorizon.SCRAP_BOT.get(), RobotRenderer::new);
        e.registerEntityRenderer(DeadHorizon.SURVIVOR.get(), SurvivorRenderer::new);
        e.registerEntityRenderer(DeadHorizon.STORY_NPC.get(), StoryNpcRenderer::new);
        e.registerEntityRenderer(DeadHorizon.MOTORBIKE_ENTITY.get(), MotorbikeRenderer::new);
        e.registerBlockEntityRenderer(DeadHorizon.DEVICE_BE.get(), CaseRenderer::new);
        e.registerBlockEntityRenderer(DeadHorizon.SENTRY_BE.get(), SentryRenderer::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("hud", Hud::render);
        e.registerAboveAll("story", StoryHud::render);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(RELOAD);
        e.register(MAP);
        e.register(PING);
        e.register(LIGHT);
        e.register(OPTIONS);
        e.register(RECIPES);
        e.register(NEXT);
        e.register(JOURNAL);
    }
}
