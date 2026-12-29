package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.Net;
import com.deadhorizon.Pois;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class MapScreen extends Screen {
    private double cx, cz, zoom = 1.0;
    private int mw, mh, age;
    private boolean dirty = true;
    private DynamicTexture texture;
    private ResourceLocation id;

    public MapScreen() {
        super(Component.translatable("gui.deadhorizon.map"));
    }

    @Override
    protected void init() {
        if (cx == 0 && cz == 0 && minecraft != null && minecraft.player != null) {
            cx = minecraft.player.getX();
            cz = minecraft.player.getZ();
        }
        mw = Math.min(width - 40, 420);
        mh = Math.min(height - 56, 250);
        release();
        texture = new DynamicTexture(mw, mh, false);
        id = minecraft.getTextureManager().register("deadhorizon_map", texture);
        dirty = true;
    }

    private void release() {
        if (texture != null) texture.close();
        texture = null;
    }

    @Override
    public void removed() {
        release();
    }

    @Override
    public void tick() {
        if (++age % 20 == 0) dirty = true;
    }

    private void paint() {
        NativeImage img = texture.getPixels();
        if (img == null) return;
        for (int y = 0; y < mh; y++) {
            for (int x = 0; x < mw; x++) {
                int c = MapCache.color((int) Math.floor(cx + (x - mw / 2.0) / zoom), (int) Math.floor(cz + (y - mh / 2.0) / zoom));
                if (c == 0) c = (x + y) % 12 == 0 ? 0xFF1E2226 : 0xFF15181B;
                else { // a little sepia so it reads as an old map
                    int b = c >> 16 & 255, g = c >> 8 & 255, r = c & 255, grey = (r + g + b) / 3;
                    r = (r + grey) / 2 + 12;
                    g = (g + grey) / 2 + 4;
                    b = (b + grey) / 2 - 8;
                    c = 0xFF000000 | clamp(b) << 16 | clamp(g) << 8 | clamp(r);
                }
                img.setPixelRGBA(x, y, c);
            }
        }
        texture.upload();
        dirty = false;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x0 = (width - mw) / 2, y0 = (height - mh) / 2 + 8;
        Ui.window(g, x0 - 6, y0 - 26, mw + 12, mh + 34, title);
        if (dirty) paint();
        g.blit(id, x0, y0, 0F, 0F, mw, mh, mw, mh);
        g.enableScissor(x0, y0, x0 + mw, y0 + mh);
        Component tip = null;
        for (Pois.Poi p : ClientState.pois) {
            int x = sx(p.x, x0), y = sy(p.z, y0);
            boolean far = p.found && "hospital military_camp heli_crash lab crater prison amusement_park cargo_ship skyscraper plane_crash bank".contains(p.id);
            int c = !p.found ? 0xFF8A929A : far ? Ui.RED : Ui.AMBER;
            diamond(g, x, y, 5, 0xFF0B0D0F);
            diamond(g, x, y, 4, c);
            if (!p.found) g.drawCenteredString(font, "?", x + 1, y - 4, 0xFFFFFFFF);
            else if (zoom >= 1) g.drawCenteredString(font, Component.translatable("poi.deadhorizon." + p.id), x, y + 7, 0xFFF2E6C8);
            if (p.found && Math.abs(mx - x) < 6 && Math.abs(my - y) < 6) tip = Component.translatable("poi.deadhorizon." + p.id).append(" · " + p.x + ", " + p.z);
        }
        Net.State s = ClientState.current;
        if (s != null) {
            if (s.hasCore()) mark(g, sx(s.core().getX(), x0), sy(s.core().getZ(), y0), Ui.TEAL, Component.translatable("block.deadhorizon.core"));
            if (s.hasDrop()) mark(g, sx(s.dropX(), x0), sy(s.dropZ(), y0), Ui.GREEN, Component.translatable("block.deadhorizon.supply_crate"));
            if (!s.mate().isEmpty() && s.mateDistance() < 9999) mark(g, sx(s.mateX(), x0), sy(s.mateZ(), y0), Ui.BLUE, Component.literal(s.mate()));
        }
        if (minecraft != null && minecraft.player != null) {
            int x = sx(minecraft.player.getX(), x0), y = sy(minecraft.player.getZ(), y0);
            double a = Math.toRadians(minecraft.player.getYRot() + 90);
            for (int i = 0; i < 9; i++) g.fill(x + (int) (Math.cos(a) * i), y + (int) (Math.sin(a) * i), x + (int) (Math.cos(a) * i) + 2, y + (int) (Math.sin(a) * i) + 2, 0xFFFFFFFF);
            g.fill(x - 2, y - 2, x + 4, y + 4, 0xFF000000);
            g.fill(x - 1, y - 1, x + 3, y + 3, 0xFFFFFFFF);
        }
        g.disableScissor();
        int bx = (int) Math.floor(cx + (mx - x0 - mw / 2.0) / zoom), bz = (int) Math.floor(cz + (my - y0 - mh / 2.0) / zoom);
        Component help = Component.translatable("gui.deadhorizon.map_help").append("   X " + bx + "  Z " + bz);
        Ui.small(g, font, help, x0 + 60, y0 - 16, 0.75F, Ui.DIM);
        if (tip != null) g.renderTooltip(font, tip, mx, my);
        super.render(g, mx, my, partial);
    }

    private int sx(double x, int x0) {
        return x0 + mw / 2 + (int) ((x - cx) * zoom);
    }

    private int sy(double z, int y0) {
        return y0 + mh / 2 + (int) ((z - cz) * zoom);
    }

    private static void diamond(GuiGraphics g, int x, int y, int r, int c) {
        for (int i = -r; i <= r; i++) g.fill(x - r + Math.abs(i), y + i, x + r - Math.abs(i) + 1, y + i + 1, c);
    }

    private void mark(GuiGraphics g, int x, int y, int c, Component name) {
        g.fill(x - 4, y - 4, x + 5, y + 5, 0xFF0B0D0F);
        g.fill(x - 3, y - 3, x + 4, y + 4, c);
        g.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFFFFFF);
        g.drawCenteredString(font, name, x, y + 7, c);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        cx -= dx / zoom;
        cz -= dy / zoom;
        dirty = true;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        zoom = Math.max(0.25, Math.min(4, zoom * (delta > 0 ? 1.25 : 0.8)));
        dirty = true;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientSetup.MAP.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
