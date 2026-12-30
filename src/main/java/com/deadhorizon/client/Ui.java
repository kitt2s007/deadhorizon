package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Shared look: rusted iron with dried blood, runes that breathe and embers that rise. */
public final class Ui {
    public static final int GREEN = 0xFF6FC46A, AMBER = 0xFFFFA63C, RED = 0xFFE8402F, BLUE = 0xFF6FA8E8, TEAL = 0xFF46D8C8, LINE = 0xFF6A6156, TEXT = 0xFFF0E8D8, DIM = 0xFFA89C8A;
    static final ResourceLocation SHEET = DeadHorizon.rl("textures/gui/ui.png"), CIRCLE = DeadHorizon.rl("textures/gui/circle.png"), BLOOD = DeadHorizon.rl("textures/gui/blood.png"), PAPER = DeadHorizon.rl("textures/gui/parchment.png");

    private Ui() {}

    private static double time() {
        return System.currentTimeMillis() % 1000000L / 1000.0;
    }

    private static void slice(GuiGraphics g, int x, int y, int w, int h, int border, int tw, int th, int u, int v) {
        int b = Math.max(2, Math.min(border, Math.min(w, h) / 2));
        RenderSystem.enableBlend();
        g.blitNineSliced(SHEET, x, y, w, h, b, tw, th, u, v);
    }

    static void tint(int color, float alpha) {
        RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, alpha);
    }

    static void untint() {
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    /** A letter nobody can read any more. */
    static void rune(GuiGraphics g, int n, float x, float y, float size, int color, float alpha) {
        RenderSystem.enableBlend();
        tint(color, Mth.clamp(alpha, 0F, 1F));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 8F, size / 8F, 1F);
        g.blit(SHEET, 0, 0, Math.floorMod(n, 16) * 8, 96, 8, 8);
        g.pose().popPose();
        untint();
    }

    /** heart 0, meat 1, shield 2, skull 3, sun 4 */
    static void emblem(GuiGraphics g, int n, float x, float y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 18F, size / 18F, 1F);
        RenderSystem.enableBlend();
        g.blit(SHEET, 0, 0, 48 + n * 20, 114, 18, 18);
        g.pose().popPose();
    }

    static void circle(GuiGraphics g, float cx, float cy, float size, float degrees, int color, float alpha) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(degrees));
        g.pose().scale(size / 256F, size / 256F, 1F);
        RenderSystem.enableBlend();
        tint(color, alpha);
        g.blit(CIRCLE, -128, -128, 0F, 0F, 256, 256, 256, 256);
        untint();
        g.pose().popPose();
    }

    /** Sparks that climb from the lower edge. No memory, only the clock. */
    static void embers(GuiGraphics g, int x, int y, int w, int h, int count, int color) {
        double t = time();
        for (int i = 0; i < count; i++) {
            double k = i * 0.6180339, speed = 0.09 + k % 0.13, p = (t * speed + k * 7) % 1;
            int px = x + (int) ((k * 13.7 % 1) * w + Math.sin(t * 1.3 + i * 2.1) * 6 * p), py = y + h - (int) (p * h);
            int a = (int) (190 * Math.sin(Math.PI * p));
            if (a < 12 || px < x || px >= x + w) continue;
            g.fill(px, py, px + 1 + i % 2, py + 1 + i % 2, a << 24 | color & 0xFFFFFF);
        }
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        slice(g, x, y, w, h, 7, 64, 64, 0, 0);
        float glow = 0.55F + 0.3F * (float) Math.sin(time() * 2.2 + x * 0.05 + y * 0.11);
        int a = (int) (glow * 255) << 24;
        // a vein of light in the colour of the matter
        g.fillGradient(x + 2, y + 4, x + 3, y + h / 2, a | accent & 0xFFFFFF, accent & 0xFFFFFF);
        g.fillGradient(x + 2, y + h / 2, x + 3, y + h - 4, accent & 0xFFFFFF, a | accent & 0xFFFFFF);
        for (int i = 0; i < Math.min(w / 2, 34); i++) g.fill(x + 4 + i, y + 2, x + 5 + i, y + 3, (int) (glow * 230 * (1 - i / 34F)) << 24 | accent & 0xFFFFFF);
    }

    /** A large window with a header strip. */
    public static void window(GuiGraphics g, int x, int y, int w, int h, Component title) {
        double t = time();
        // the seal behind the plate
        circle(g, x + w / 2F, y + h / 2F, h * 1.75F, (float) (t * 6 % 360), 0xFF5A1E, 0.16F);
        circle(g, x + w / 2F, y + h / 2F, h * 1.4F, (float) (-t * 9 % 360), 0xFF2A14, 0.12F);
        g.fill(x + 4, y + 4, x + w + 4, y + h + 4, 0x70000000);
        slice(g, x - 4, y - 4, w + 8, h + 8, 20, 96, 96, 64, 0);
        g.fill(x + 2, y + 21, x + w - 2, y + h - 2, 0x78100C0C);
        g.fillGradient(x + 3, y + 2, x + w - 3, y + 20, 0xB0401410, 0x60180A0A);
        for (int i = 0; i < w - 8; i++) g.fill(x + 4 + i, y + 20, x + 5 + i, y + 21, (int) (150 + 90 * Math.sin(i * 0.07 - t * 3)) << 24 | 0xB4501E);
        int n = Math.max(0, h / 26);
        for (int i = 0; i < n; i++) {
            float a = 0.25F + 0.5F * (float) Math.max(0, Math.sin(t * 1.6 - i * 0.9));
            rune(g, i * 5 + 3, x - 3, y + 26 + i * 24, 5, 0xFF7A2A, a);
            rune(g, i * 7 + 9, x + w - 2, y + 26 + i * 24, 5, 0xFF7A2A, 0.25F + 0.5F * (float) Math.max(0, Math.sin(t * 1.6 - i * 0.9 + 2)));
        }
        embers(g, x, y, w, h, 16, 0xFF8A3C);
        rune(g, title.getString().hashCode(), x + 6, y + 7, 8, 0xFFB45A, 0.75F + 0.25F * (float) Math.sin(t * 3));
        g.drawString(Minecraft.getInstance().font, title, x + 18, y + 7, 0xFFFFD9A8);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        slice(g, x, y, w, h, 3, 32, 32, 160, 0);
    }

    /** A lit case, so that black steel can be seen in front of it. */
    static void showcase(GuiGraphics g, int x, int y, int w, int h) {
        inset(g, x, y, w, h);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + h / 2, 0xFF3A332C, 0xFF6A5E50);
        g.fillGradient(x + 2, y + h / 2, x + w - 2, y + h - 2, 0xFF6A5E50, 0xFF2E2822);
    }

    /** One square for an item. */
    static void slot(GuiGraphics g, int x, int y, boolean on) {
        RenderSystem.enableBlend();
        g.blit(SHEET, x, y, on ? 24 : 0, 112, 24, 24);
    }

    /** A glass tube: dark, filled, with light running through it. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float share, int color) {
        share = Math.max(0F, Math.min(1F, share));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF5A4F42);
        g.fill(x, y, x + w, y + h, 0xFF120C0C);
        int f = Math.round(w * share);
        if (f <= 0) return;
        g.fillGradient(x, y, x + f, y + h, bright(color, 1.15F), bright(color, 0.5F));
        if (h > 2) g.fill(x, y, x + f, y + 1, 0x50FFFFFF);
        int s = (int) (time() * 26) % (w + 24) - 12;
        for (int i = 0; i < 8; i++) {
            int q = x + s + i;
            if (q >= x && q < x + f) g.fill(q, y, q + 1, y + h, (int) (70 * Math.sin(Math.PI * (i + 1) / 9)) << 24 | 0xFFFFFF);
        }
        if (share < 1F) g.fill(x + f - 1, y, x + f, y + h, bright(color, 1.7F));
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
        private float heat;
        private long last;

        public FlatButton(int x, int y, int w, int h, Component text, int accent, OnPress press) {
            super(x, y, w, h, text, press, DEFAULT_NARRATION);
            this.accent = accent;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            boolean hot = active && isHoveredOrFocused();
            long now = System.currentTimeMillis();
            float dt = Math.min(100, now - last) / 1000F;
            last = now;
            heat = Mth.clamp(heat + (hot || selected ? dt : -dt) * 6, 0, 1);
            int x = getX(), y = getY();
            slice(g, x, y, width, height, 4, 64, 20, 192, !active ? 40 : selected ? 60 : hot ? 20 : 0);
            if (active) {
                g.fill(x + 3, y + height - 3, x + 3 + (int) ((width - 6) * (0.25F + 0.75F * heat)), y + height - 2, (int) (110 + 140 * heat) << 24 | accent & 0xFFFFFF);
                if (heat > 0.02F && height >= 14 && width > 50) {
                    rune(g, x + y, x + 4, y + height / 2F - 3, 6, accent, heat);
                    rune(g, x * 3 + y, x + width - 10, y + height / 2F - 3, 6, accent, heat);
                }
                if (heat > 0.02F) embers(g, x + 2, y - 4, width - 4, height + 2, 5, accent);
            }
            Font f = Minecraft.getInstance().font;
            g.drawCenteredString(f, f.plainSubstrByWidth(getMessage().getString(), width - 6), x + width / 2, y + (height - 8) / 2, active ? heat > 0.5F ? 0xFFFFF2DC : 0xFFE6DAC6 : 0xFF6E665C);
        }
    }
}
