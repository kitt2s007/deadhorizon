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
    private static final int SIDE = 126, PINK = 0xFFFF66D8;

    /** A row of the list on the right. */
    private record Place(int x, int z, Component name, int color) {}

    private final java.util.List<Place> places = new java.util.ArrayList<>();
    private boolean dragged;
    private double cx, cz, zoom = 1.0;
    private int mw, mh, age;
    private boolean dirty = true;
    /** Which world is on the table. */
    private String dim = MapCache.here();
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
        mw = Math.min(width - 40 - SIDE, 400);
        mh = Math.min(height - 56, 250);
        addRenderableWidget(new Ui.FlatButton(left() + mw + 8, topY() + mh - 38, SIDE - 8, 17, Component.translatable("gui.deadhorizon.center"), Ui.TEAL, b -> {
            dim = MapCache.here();
            cx = minecraft.player.getX();
            cz = minecraft.player.getZ();
            minecraft.setScreen(new MapScreen());
        }));
        addRenderableWidget(new Ui.FlatButton(left() + mw + 8, topY() + mh - 18, SIDE - 8, 17, Component.translatable("gui.deadhorizon.goal_clear"), Ui.RED, b -> ClientState.goal = null));
        String[] worlds = {"overworld", "the_nether", "the_end"};
        for (int i = 0; i < 3; i++) {
            final String w = worlds[i];
            Ui.FlatButton b = addRenderableWidget(new Ui.FlatButton(left() + mw + SIDE - 194 + i * 64, topY() - 22, 62, 15, Component.translatable("gui.deadhorizon.world_" + w), i == 0 ? Ui.GREEN : i == 1 ? Ui.RED : 0xFFB06AFF, q -> {
                dim = w;
                children().forEach(c -> {
                    if (c instanceof Ui.FlatButton f && f.getY() == q.getY()) f.selected = f == q;
                });
                boolean mine = dim.equals(MapCache.here());
                cx = mine ? minecraft.player.getX() : dim.equals("the_nether") ? minecraft.player.getX() / 8 : 0;
                cz = mine ? minecraft.player.getZ() : dim.equals("the_nether") ? minecraft.player.getZ() / 8 : 0;
                if (dim.equals("overworld") && !mine) {
                    boolean n = MapCache.here().equals("the_nether");
                    cx = n ? minecraft.player.getX() * 8 : 0;
                    cz = n ? minecraft.player.getZ() * 8 : 0;
                }
                dirty = true;
            }));
            b.selected = w.equals(dim);
        }
        release();
        texture = new DynamicTexture(mw, mh, false);
        id = minecraft.getTextureManager().register("deadhorizon_map", texture);
        dirty = true;
    }

    private int left() {
        return (width - mw - SIDE) / 2;
    }

    private int topY() {
        return (height - mh) / 2 + 8;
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
                int c = MapCache.color(dim, (int) Math.floor(cx + (x - mw / 2.0) / zoom), (int) Math.floor(cz + (y - mh / 2.0) / zoom));
                if (c == 0 || c == 1) { // blank paper, faintly squared
                    img.setPixelRGBA(x, y, (x % 32 == 0 || y % 32 == 0) && c == 0 ? 0x30203048 : 0);
                    continue;
                } else { // a little sepia so it reads as an old map
                    int b = c >> 16 & 255, g = c >> 8 & 255, r = c & 255, grey = (r + g + b) / 3;
                    r = (r + grey) / 2 + 18;
                    g = (g + grey) / 2 + 6;
                    b = (b + grey) / 2 - 12;
                    c = 0xDC000000 | clamp(b) << 16 | clamp(g) << 8 | clamp(r);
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
        int x0 = left(), y0 = topY();
        Ui.window(g, x0 - 6, y0 - 26, mw + SIDE + 12, mh + 34, title);
        if (dirty) paint();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.fill(x0, y0, x0 + mw, y0 + mh, 0xFF120A06);
        g.blit(Ui.PAPER, x0, y0, mw, mh, 0F, 0F, 256, 256, 256, 256);
        g.enableScissor(x0 + 5, y0 + 5, x0 + mw - 5, y0 + mh - 5);
        Ui.circle(g, x0 + mw / 2F, y0 + mh / 2F, mh * 1.1F, System.currentTimeMillis() % 180000L / 500F, 0x5A2A10, 0.22F);
        g.blit(id, x0, y0, 0F, 0F, mw, mh, mw, mh);
        g.disableScissor();
        boolean here = dim.equals(MapCache.here()), over = dim.equals("overworld");
        g.enableScissor(x0, y0, x0 + mw, y0 + mh);
        Component tip = null;
        for (Pois.Poi p : ClientState.pois) {
            if (!p.dim.equals(dim)) continue;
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
            if (s.hasCore() && over) mark(g, sx(s.core().getX(), x0), sy(s.core().getZ(), y0), Ui.TEAL, Component.translatable("block.deadhorizon.core"));
            if (ClientState.tale != null && ClientState.tale.marked() && over) mark(g, sx((int) ClientState.tale.marker().x, x0), sy((int) ClientState.tale.marker().z, y0), Ui.AMBER, Component.literal(ClientState.tale.goal()));
            if (s.hasDrop() && over) mark(g, sx(s.dropX(), x0), sy(s.dropZ(), y0), Ui.GREEN, Component.translatable("block.deadhorizon.supply_crate"));
            if (here && !s.mate().isEmpty() && s.mateDistance() < 9999) mark(g, sx(s.mateX(), x0), sy(s.mateZ(), y0), Ui.BLUE, Component.literal(s.mate()));
        }
        if (here && minecraft != null && minecraft.player != null) {
            int x = sx(minecraft.player.getX(), x0), y = sy(minecraft.player.getZ(), y0);
            if (ClientState.goal != null) { // dotted way to the destination
                int gx = sx(ClientState.goal.x(), x0), gy = sy(ClientState.goal.z(), y0);
                double len = Math.hypot(gx - x, gy - y);
                double shift = System.currentTimeMillis() / 90 % 8;
                for (double t = shift; t < Math.min(len, 1200); t += 8) {
                    int px = x + (int) ((gx - x) * t / len), py = y + (int) ((gy - y) * t / len);
                    g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF000000);
                    g.fill(px, py, px + 1, py + 1, PINK);
                }
                diamond(g, gx, gy, 6, 0xFF0B0D0F);
                diamond(g, gx, gy, 5, PINK);
                diamond(g, gx, gy, 2, 0xFFFFFFFF);
            }
            // where I look: a light cone and a large arrow head
            double a = Math.toRadians(minecraft.player.getYRot() + 90);
            for (int r = 8; r < 34; r += 2) for (double w = -0.38; w <= 0.38; w += 0.05) {
                int px = x + (int) (Math.cos(a + w) * r), py = y + (int) (Math.sin(a + w) * r);
                g.fill(px, py, px + 1, py + 1, (0x90 - r * 3) << 24 | 0xFFF2B0);
            }
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i <= 14; i++) {
                double half = (14 - i) * 0.42 + (pass == 0 ? 1.4 : 0);
                for (double q = -half; q <= half; q += 0.5) {
                    int px = x + (int) Math.round(Math.cos(a) * (i - 5) - Math.sin(a) * q), py = y + (int) Math.round(Math.sin(a) * (i - 5) + Math.cos(a) * q);
                    g.fill(px, py, px + 1, py + 1, pass == 0 ? 0xFF000000 : 0xFFFFD23C);
                }
            }
        }
        g.disableScissor();
        Ui.embers(g, x0, y0, mw, mh, 14, 0xFF7A2A);
        // compass letters on the frame, north is always up
        String[] dirs = {"n", "e", "s", "w"};
        int[][] at = {{x0 + mw / 2, y0 + 3}, {x0 + mw - 8, y0 + mh / 2 - 4}, {x0 + mw / 2, y0 + mh - 12}, {x0 + 8, y0 + mh / 2 - 4}};
        for (int i = 0; i < 4; i++) {
            g.fill(at[i][0] - 7, at[i][1] - 2, at[i][0] + 8, at[i][1] + 10, 0xC0101418);
            g.drawCenteredString(font, Component.translatable("hud.deadhorizon.dir_" + dirs[i]), at[i][0] + 1, at[i][1], i == 0 ? Ui.RED : 0xFFFFFFFF);
        }
        list(g, x0 + mw + 8, y0, mx, my);
        int bx = (int) Math.floor(cx + (mx - x0 - mw / 2.0) / zoom), bz = (int) Math.floor(cz + (my - y0 - mh / 2.0) / zoom);
        Component help = Component.translatable("gui.deadhorizon.map_help").append("   X " + bx + "  Z " + bz);
        Ui.small(g, font, help, x0 + 4, y0 + mh + 2, 0.7F, Ui.DIM);
        if (tip != null) g.renderTooltip(font, tip, mx, my);
        super.render(g, mx, my, partial);
    }

    /** The nearest places with a distance and the way to turn; a click makes one the destination. */
    private void list(GuiGraphics g, int x, int y, int mx, int my) {
        places.clear();
        Net.State s = ClientState.current;
        if (s == null || minecraft == null || minecraft.player == null) return;
        var p = minecraft.player;
        boolean here = dim.equals(MapCache.here()), over = dim.equals("overworld");
        if (s.hasCore() && over) places.add(new Place(s.core().getX(), s.core().getZ(), Component.translatable("block.deadhorizon.core"), Ui.TEAL));
        if (s.hasDrop() && over) places.add(new Place(s.dropX(), s.dropZ(), Component.translatable("block.deadhorizon.supply_crate"), Ui.GREEN));
        if (here && !s.mate().isEmpty() && s.mateDistance() < 9999) places.add(new Place(s.mateX(), s.mateZ(), Component.literal(s.mate()), Ui.BLUE));
        java.util.List<Pois.Poi> near = new java.util.ArrayList<>(ClientState.pois);
        near.removeIf(q -> !q.dim.equals(dim));
        near.sort(java.util.Comparator.comparingDouble(q -> Math.hypot(q.x - p.getX(), q.z - p.getZ())));
        for (Pois.Poi q : near) places.add(new Place(q.x, q.z, q.found ? Component.translatable("poi.deadhorizon." + q.id) : Component.translatable("gui.deadhorizon.unknown"), q.found ? Ui.AMBER : 0xFFB6BEC6));
        g.drawString(font, Component.translatable("gui.deadhorizon.where"), x, y + 1, Ui.TEXT);
        int rows = rows();
        for (int i = 0; i < Math.min(rows, places.size()); i++) {
            Place q = places.get(i);
            int ry = y + 13 + i * 15;
            boolean on = ClientState.goal != null && ClientState.goal.x() == q.x && ClientState.goal.z() == q.z, hot = mx >= x && mx < x + SIDE - 8 && my >= ry && my < ry + 14;
            g.fill(x, ry, x + SIDE - 8, ry + 14, on ? 0xFF5A2450 : hot ? 0xFF4A3A2E : 0xFF241E1A);
            g.fill(x, ry, x + 2, ry + 14, q.color);
            String far = Hud.arrow(p, q.x, q.z) + (int) Math.hypot(q.x - p.getX(), q.z - p.getZ());
            int fw = (int) (font.width(far) * 0.8F);
            Ui.small(g, font, Component.literal(font.plainSubstrByWidth(q.name.getString(), (int) ((SIDE - 18 - fw) / 0.8F))), x + 5, ry + 4, 0.8F, Ui.TEXT);
            Ui.small(g, font, Component.literal(far), x + SIDE - 11 - fw, ry + 4, 0.8F, q.color);
        }
        if (places.isEmpty()) for (var line : font.split(Component.translatable("gui.deadhorizon.explore"), SIDE - 10)) {
            g.drawString(font, line, x, y + 16, Ui.DIM);
            y += 10;
        }
    }

    private int rows() {
        return Math.max(1, (mh - 58) / 15);
    }

    private void go(int x, int z, Component name) {
        if (!dim.equals(MapCache.here())) return; // one can only walk to places in this world
        ClientState.goal = new ClientState.Goal(x, z, name);
        if (minecraft != null && minecraft.player != null) minecraft.player.playSound(com.deadhorizon.ModSounds.get("ping"), 0.4F, 1.2F);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        dragged = false;
        if (super.mouseClicked(mx, my, button)) return true;
        int x = left() + mw + 8, y = topY() + 13;
        if (button == 0 && mx >= x && mx < x + SIDE - 8 && my >= y) {
            int i = (int) ((my - y) / 15);
            if (i < Math.min(rows(), places.size())) {
                Place q = places.get(i);
                go(q.x, q.z, q.name);
                cx = q.x;
                cz = q.z;
                dirty = true;
            }
        }
        return true;
    }

    /** A click without dragging sets the destination, the right button removes it. */
    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        int x0 = left(), y0 = topY();
        if (!dragged && mx >= x0 && mx < x0 + mw && my >= y0 && my < y0 + mh) {
            if (button == 1) ClientState.goal = null;
            else if (button == 0) {
                int wx = (int) Math.floor(cx + (mx - x0 - mw / 2.0) / zoom), wz = (int) Math.floor(cz + (my - y0 - mh / 2.0) / zoom);
                Component name = Component.translatable("gui.deadhorizon.goal");
                for (Pois.Poi q : ClientState.pois) if (q.dim.equals(dim) && Math.abs(sx(q.x, x0) - mx) < 8 && Math.abs(sy(q.z, y0) - my) < 8) {
                    wx = q.x;
                    wz = q.z;
                    name = q.found ? Component.translatable("poi.deadhorizon." + q.id) : Component.translatable("gui.deadhorizon.unknown");
                }
                go(wx, wz, name);
            }
        }
        return super.mouseReleased(mx, my, button);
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
        dragged = true;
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
