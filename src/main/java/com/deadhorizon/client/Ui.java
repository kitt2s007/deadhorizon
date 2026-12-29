package com.deadhorizon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Shared look: dark steel panels, clipped corners, one amber accent. */
public final class Ui {
    public static final int GREEN = 0xFF63C46A, AMBER = 0xFFF0B13A, RED = 0xFFE05046, BLUE = 0xFF58A6E8, TEAL = 0xFF39D3C3, LINE = 0xFF5B646E, TEXT = 0xFFECEFF2, DIM = 0xFF9BA4AD;

    private Ui() {}

    public static void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x50000000);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xD8232830, 0xE0121519);
        int d = 0xFF3A424B;
        g.fill(x + 3, y, x + w - 3, y + 1, d);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, d);
        g.fill(x, y + 3, x + 1, y + h - 3, d);
        g.fill(x + w - 1, y + 3, x + w, y + h - 3, d);
        for (int i = 0; i < 2; i++) { // clipped corners
            g.fill(x + 1 + i, y + 2 - i, x + 2 + i, y + 3 - i, d);
            g.fill(x + w - 2 - i, y + 2 - i, x + w - 1 - i, y + 3 - i, d);
            g.fill(x + 1 + i, y + h - 3 + i, x + 2 + i, y + h - 2 + i, d);
            g.fill(x + w - 2 - i, y + h - 3 + i, x + w - 1 - i, y + h - 2 + i, d);
        }
        g.fill(x + 4, y, x + Math.min(w / 3, 28), y + 1, accent);
        g.fill(x, y + 4, x + 1, y + Math.min(h / 2, 16), accent);
        g.fill(x + w - Math.min(w / 4, 14), y + h - 1, x + w - 4, y + h, accent);
    }

    /** A large window with a header strip. */
    public static void window(GuiGraphics g, int x, int y, int w, int h, Component title) {
        panel(g, x, y, w, h, AMBER);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + 20, 0xFF343C45, 0xFF20252B);
        g.fill(x + 2, y + 20, x + w - 2, y + 21, 0xFF4A535D);
        for (int i = 0; i < 6; i++) g.fill(x + w - 52 + i * 8, y + 8, x + w - 48 + i * 8, y + 13, i % 2 == 0 ? 0xFFF0B13A : 0xFF15181B);
        g.fill(x + 7, y + 7, x + 9, y + 15, AMBER);
        g.drawString(Minecraft.getInstance().font, title, x + 14, y + 7, TEXT);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xB00C0E11);
        g.fill(x, y, x + w, y + 1, 0xFF08090B);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF333A42);
    }

    public static void bar(GuiGraphics g, int x, int y, int w, int h, float share, int color) {
        share = Math.max(0F, Math.min(1F, share));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF0A0C0E);
        g.fill(x, y, x + w, y + h, 0xFF2B3037);
        int f = Math.round(w * share);
        if (f > 0) g.fillGradient(x, y, x + f, y + h, bright(color, 1.18F), bright(color, 0.72F));
        for (int i = 1; i < 10; i++) if (w > 60) g.fill(x + w * i / 10, y, x + w * i / 10 + 1, y + h, 0x60000000);
    }

    public static int bright(int c, float f) {
        int r = Math.min(255, (int) ((c >> 16 & 255) * f)), gr = Math.min(255, (int) ((c >> 8 & 255) * f)), b = Math.min(255, (int) ((c & 255) * f));
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    public static void icon(GuiGraphics g, ItemStack s, float x, float y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16F, size / 16F, 1F);
        g.renderItem(s, 0, 0);
        g.pose().popPose();
    }

    public static void small(GuiGraphics g, Font f, Component t, float x, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1F);
        g.drawString(f, t, 0, 0, color);
        g.pose().popPose();
    }

    public static int health(float share) {
        return share > 0.5F ? GREEN : share > 0.25F ? AMBER : RED;
    }

    public static class FlatButton extends Button {
        private final int accent;
        public boolean selected;

        public FlatButton(int x, int y, int w, int h, Component text, int accent, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
            this.accent = accent;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean hot = active && isHoveredOrFocused();
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, 0xFF0A0C0E);
            g.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1, !active ? 0xFF22262B : selected || hot ? bright(accent, 0.62F) : 0xFF3A434D, !active ? 0xFF1A1D21 : selected || hot ? bright(accent, 0.36F) : 0xFF242A31);
            g.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, active ? accent : 0xFF33383E);
            Font f = Minecraft.getInstance().font;
            g.drawCenteredString(f, f.plainSubstrByWidth(getMessage().getString(), width - 4), x + width / 2, y + (height - 8) / 2, active ? 0xFFFFFFFF : 0xFF6C747C);
        }
    }
}
