package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.GunItem;
import com.deadhorizon.GunType;
import com.deadhorizon.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static double nextShot;
    private static int clock;

    private ClientEvents() {}

    public static boolean aiming() {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen == null && mc.options.keyUse.isDown() && mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem;
    }

    /** Left click with a gun shoots instead of punching. */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && e.isAttack() && p.getMainHandItem().getItem() instanceof GunItem) {
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        clock++;
        MapCache.tick();
        Ambience.tick();
        while (ClientSetup.MAP.consumeClick()) if (mc.screen == null) mc.setScreen(new MapScreen());
        p.setForcedPose(ClientState.current != null && ClientState.current.downed() > 0 ? net.minecraft.world.entity.Pose.SWIMMING : null);
        while (ClientSetup.RELOAD.consumeClick()) Net.toServer(new Net.Reload());
        ItemStack stack = p.getMainHandItem();
        if (mc.screen != null || !(stack.getItem() instanceof GunItem item) || !mc.options.keyAttack.isDown()) return;
        if (p.getCooldowns().isOnCooldown(item)) return;
        Net.toServer(new Net.Fire(aiming()));
        GunType g = item.gun;
        if (GunItem.ammo(stack) > 0 && clock >= nextShot) {
            nextShot = Math.max(clock, nextShot) + g.ticksPerShot();
            GunFx.shot(g);
            float kick = Math.min(3.5F, 0.25F + g.damage * g.pellets * 0.035F) * (aiming() ? 0.6F : 1F);
            p.setXRot(p.getXRot() - kick);
            p.setYRot(p.getYRot() + (p.getRandom().nextFloat() - 0.5F) * kick * 0.5F);
        }
    }

    @SubscribeEvent
    public static void fov(ComputeFovModifierEvent e) {
        if (e.getPlayer().getMainHandItem().getItem() instanceof GunItem g && aiming())
            e.setNewFovModifier(e.getNewFovModifier() * (g.gun.range >= 90 ? 0.3F : 0.65F));
    }

    /** Hides the gun behind a scope and keeps the aim animation running. */
    @SubscribeEvent
    public static void hand(net.minecraftforge.client.event.RenderHandEvent e) {
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) GunFx.frame();
        if (GunFx.scoped()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void crosshair(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
        if (e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id()) && (GunFx.scoped() || aiming())) e.setCanceled(true);
    }

    /** What it does, how to use it, where to find it. */
    @SubscribeEvent
    public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem());
        if (!id.getNamespace().equals(DeadHorizon.ID)) return;
        String k = "tip.deadhorizon." + id.getPath();
        var lines = e.getToolTip();
        int at = Math.min(1, lines.size());
        if (I18n.exists(k + ".info")) lines.add(at++, Component.translatable(k + ".info").withStyle(ChatFormatting.GRAY));
        if (I18n.exists(k + ".use")) lines.add(at++, Component.translatable("tip.deadhorizon.use", Component.translatable(k + ".use")).withStyle(ChatFormatting.DARK_AQUA));
        if (I18n.exists(k + ".from")) lines.add(at, Component.translatable("tip.deadhorizon.from", Component.translatable(k + ".from")).withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientState.clear();
        MapCache.clear();
    }
}
