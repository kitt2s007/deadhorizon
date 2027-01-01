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
        return mc.screen == null && !StoryHud.locked() && mc.options.keyUse.isDown() && mc.player != null && mc.player.getMainHandItem().getItem() instanceof GunItem;
    }

    /** The recipe book is one click away from the inventory. */
    @SubscribeEvent
    public static void inventory(net.minecraftforge.client.event.ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen s)) return;
        e.addListener(new Ui.FlatButton(s.width / 2 - 88, (s.height - 166) / 2 - 20, 90, 17, Component.translatable("gui.deadhorizon.recipes"), Ui.AMBER, b -> Minecraft.getInstance().setScreen(new RecipeScreen(s))));
    }

    /** Looking through binoculars. */
    public static boolean looking() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && p.isUsingItem() && p.getUseItem().is(DeadHorizon.BINOCULARS.get()) && Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    /** Room for the compass above the boss bars. */
    @SubscribeEvent
    public static void bossBarsDown(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
        if (!e.isCanceled() && Hud.compassShown() && e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id())) {
            e.getGuiGraphics().pose().pushPose();
            e.getGuiGraphics().pose().translate(0, 22, 0);
            moved = true;
        }
    }

    private static boolean leapt, held;
    private static float haze;

    /** Nights when you only hear them. */
    @SubscribeEvent
    public static void fog(net.minecraftforge.client.event.ViewportEvent.RenderFog e) {
        boolean on = ClientState.core != null && ClientState.core.omen() == 2 && Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimension() == net.minecraft.world.level.Level.OVERWORLD;
        haze = Math.max(0, Math.min(1, haze + (on ? 0.004F : -0.004F)));
        if (haze <= 0 || e.getType() != net.minecraft.world.level.material.FogType.NONE && e.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) return;
        e.setNearPlaneDistance(net.minecraft.util.Mth.lerp(haze, e.getNearPlaneDistance(), 2F));
        e.setFarPlaneDistance(net.minecraft.util.Mth.lerp(haze, e.getFarPlaneDistance(), 26F));
        e.setCanceled(true);
    }

    /** The sky of a blood moon. */
    @SubscribeEvent
    public static void sky(net.minecraftforge.client.event.ViewportEvent.ComputeFogColor e) {
        if (ClientState.core == null || ClientState.core.omen() != 1) return;
        e.setRed(Math.min(1, e.getRed() * 0.5F + 0.24F));
        e.setGreen(e.getGreen() * 0.35F);
        e.setBlue(e.getBlue() * 0.35F);
    }

    private static boolean moved;

    @SubscribeEvent
    public static void bossBarsBack(net.minecraftforge.client.event.RenderGuiOverlayEvent.Post e) {
        if (!moved || !e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id())) return;
        moved = false;
        e.getGuiGraphics().pose().popPose();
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
        Torch.tick(clock);
        Shake.tick(p);
        StoryHud.tick(p);
        if (StoryHud.locked()) return;
        boolean jump = mc.screen == null && mc.options.keyJump.isDown();
        if (p.onGround() || p.isInWater()) leapt = false;
        else if (jump && !held && !leapt && !p.getAbilities().flying && !p.isFallFlying() && com.deadhorizon.Sets.wears(p, com.deadhorizon.GearItems.Armor.DOOM)) { // the second jump
            leapt = true;
            p.setDeltaMovement(p.getDeltaMovement().x * 1.25, 0.58, p.getDeltaMovement().z * 1.25);
            p.fallDistance = 0;
            Net.toServer(new Net.Key(48));
        }
        held = jump;
        while (ClientSetup.JOURNAL.consumeClick()) if (mc.screen == null) mc.setScreen(new JournalScreen());
        while (ClientSetup.PING.consumeClick()) Net.toServer(new Net.Key(0));
        while (ClientSetup.LIGHT.consumeClick()) Net.toServer(new Net.Key(1));
        while (ClientSetup.OPTIONS.consumeClick()) if (mc.screen == null) mc.setScreen(new OptionsScreen());
        while (ClientSetup.RECIPES.consumeClick()) if (mc.screen == null) mc.setScreen(new RecipeScreen(null));
        if (ClientState.pinged) {
            ClientState.pinged = false;
            p.playSound(com.deadhorizon.ModSounds.get("ping"), 0.6F, 1F);
        }
        if (ClientState.endNew && ClientState.end != null && (mc.screen == null || mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen)) {
            ClientState.endNew = false;
            mc.setScreen(new EndScreen(ClientState.end));
        }
        while (ClientSetup.MAP.consumeClick()) if (mc.screen == null) mc.setScreen(new MapScreen());
        p.setForcedPose(ClientState.current != null && ClientState.current.downed() > 0 ? net.minecraft.world.entity.Pose.SWIMMING : null);
        while (ClientSetup.RELOAD.consumeClick()) Net.toServer(new Net.Reload());
        ItemStack stack = p.getMainHandItem();
        if (mc.screen != null || !(stack.getItem() instanceof GunItem item) || !mc.options.keyAttack.isDown()) return;
        if (p.getCooldowns().isOnCooldown(item)) return;
        Net.toServer(new Net.Fire(aiming()));
        GunType g = item.gun;
        if (GunItem.ammo(stack) > 0 && clock >= nextShot) {
            nextShot = Math.max(clock, nextShot) + com.deadhorizon.Ench.ticksPerShot(stack);
            GunFx.shot(g);
            float kick = Math.min(3.5F, 0.25F + g.damage * g.pellets * 0.035F) * (aiming() ? 0.6F : 1F);
            p.setXRot(p.getXRot() - kick);
            p.setYRot(p.getYRot() + (p.getRandom().nextFloat() - 0.5F) * kick * 0.5F);
        }
    }

    @SubscribeEvent
    public static void fov(ComputeFovModifierEvent e) {
        if (looking()) e.setNewFovModifier(e.getNewFovModifier() * 0.16F);
        if (e.getPlayer().getMainHandItem().getItem() instanceof GunItem g && aiming())
            e.setNewFovModifier(e.getNewFovModifier() * g.gun.zoom());
    }

    /** Hides the gun behind a scope and keeps the aim animation running. */
    @SubscribeEvent
    public static void hand(net.minecraftforge.client.event.RenderHandEvent e) {
        if (e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) GunFx.frame();
        if (GunFx.scoped() || looking()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void crosshair(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre e) {
        if (e.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id()) && (GunFx.scoped() || aiming() || looking())) e.setCanceled(true);
    }

    /** What it does, how to use it, where to find it. */
    @SubscribeEvent
    public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        if (e.getItemStack().is(net.minecraft.world.item.Items.ENCHANTED_BOOK)) enchants(e.getItemStack(), e.getToolTip());
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem());
        if (e.getItemStack().getItem() instanceof net.minecraft.world.item.ArmorItem a && !e.getToolTip().isEmpty()) {
            int lv = com.deadhorizon.Arms.level(e.getItemStack());
            if (lv > 0) e.getToolTip().set(0, Component.literal("").append(e.getToolTip().get(0)).append(Component.literal(" +" + lv).withStyle(ChatFormatting.GOLD)));
            int all = Math.round(com.deadhorizon.Sets.bite(a.getMaterial()) * 100);
            float life = com.deadhorizon.Sets.life(e.getItemStack()) / 2;
            e.getToolTip().add(1, Component.translatable("tip.deadhorizon.armor_stop", all).withStyle(ChatFormatting.GREEN));
            if (lv > 0) e.getToolTip().add(2, Component.translatable("tip.deadhorizon.armor_level", lv, String.format(java.util.Locale.ROOT, "%.1f", lv * com.deadhorizon.Sets.STEP * 25)).withStyle(ChatFormatting.GOLD));
            if (life > 0) e.getToolTip().add(2, Component.translatable("tip.deadhorizon.armor_life", String.format(java.util.Locale.ROOT, "%.1f", life)).withStyle(ChatFormatting.RED));
        }
        if (!id.getNamespace().equals(DeadHorizon.ID)) return;
        String k = "tip.deadhorizon." + id.getPath();
        var lines = e.getToolTip();
        int at = Math.min(1, lines.size());
        if (I18n.exists(k + ".info")) lines.add(at++, Component.translatable(k + ".info").withStyle(ChatFormatting.GRAY));
        if (e.getItemStack().getItem() instanceof GunItem || e.getItemStack().getItem() instanceof net.minecraft.world.item.ArmorItem) enchants(e.getItemStack(), lines);
        if (I18n.exists(k + ".use")) lines.add(at++, Component.translatable("tip.deadhorizon.use", Component.translatable(k + ".use")).withStyle(ChatFormatting.DARK_AQUA));
        if (I18n.exists(k + ".from")) lines.add(at, Component.translatable("tip.deadhorizon.from", Component.translatable(k + ".from")).withStyle(ChatFormatting.GOLD));
    }

    /** One small line for what each of our enchantments does. */
    private static void enchants(ItemStack s, java.util.List<Component> lines) {
        net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(s).forEach((en, l) -> {
            String d = en.getDescriptionId() + ".desc";
            if (I18n.exists(d)) lines.add(Component.literal(" ").append(en.getFullname(l)).append(": ").append(Component.translatable(d)).withStyle(ChatFormatting.DARK_GRAY));
        });
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        ClientState.clear();
        MapCache.clear();
        Torch.clear();
        StoryHud.clear();
        Vitals.clear();
    }
}
