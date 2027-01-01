package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import com.deadhorizon.Sorter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.text.Normalizer;
import java.util.Locale;

/** A sort button and a search line on every chest and bag. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class ChestTools {
    @Nullable
    private static EditBox box;

    private ChestTools() {}

    /** Small letters without the marks of Vietnamese, so "sung" finds "Súng". */
    static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('\u0111', 'd').trim();
    }

    static boolean matches(ItemStack s, String plain) {
        return plain.isEmpty() || !s.isEmpty() && (plain(s.getHoverName().getString()).contains(plain) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().replace('_', ' ').contains(plain));
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post e) {
        box = null;
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> s) || Sorter.size(s.getMenu()) <= 0) return;
        boolean above = s.getGuiTop() >= 21;
        int w = above ? 62 : Math.min(70, s.width - s.getGuiLeft() - s.getXSize() - 8);
        if (w < 40) return;
        int x = above ? s.getGuiLeft() + s.getXSize() - w : s.getGuiLeft() + s.getXSize() + 6, y = above ? s.getGuiTop() - 19 : s.getGuiTop() + 4;
        e.addListener(new Ui.FlatButton(x, y, w, 16, Component.translatable("gui.deadhorizon.sort"), Ui.AMBER, b -> Net.toServer(new Net.Key(49))));
        int bw = above ? Math.min(108, s.getXSize() - w - 4) : w;
        box = new EditBox(Minecraft.getInstance().font, above ? x - bw - 3 : x, above ? y + 1 : y + 20, bw, 14, Component.translatable("gui.deadhorizon.search"));
        box.setHint(Component.translatable("gui.deadhorizon.search").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        box.setMaxLength(30);
        e.addListener(box);
    }

    /** While typing, E is a letter and does not close the chest. */
    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre e) {
        if (box == null || !box.isFocused() || !(e.getScreen() instanceof AbstractContainerScreen<?>) || e.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) return;
        box.keyPressed(e.getKeyCode(), e.getScanCode(), e.getModifiers());
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void draw(ScreenEvent.Render.Post e) {
        if (box == null || box.getValue().isBlank() || !(e.getScreen() instanceof AbstractContainerScreen<?> s)) return;
        String q = plain(box.getValue());
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        for (Slot t : s.getMenu().slots) {
            int x = s.getGuiLeft() + t.x, y = s.getGuiTop() + t.y;
            if (!t.hasItem() || !matches(t.getItem(), q)) g.fill(x - 1, y - 1, x + 17, y + 17, 0xB8080808);
            else g.renderOutline(x - 1, y - 1, 18, 18, 0xFF7CFF8A);
        }
        g.pose().popPose();
    }
}
