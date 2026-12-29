package com.deadhorizon.client;

import com.deadhorizon.BenchRecipes;
import com.deadhorizon.ClientState;
import com.deadhorizon.Cost;
import com.deadhorizon.GunItem;
import com.deadhorizon.GunType;
import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class BenchScreen extends Screen {
    private static final int W = 300, H = 196, ROWS = 8, ROW = 20;
    private final BlockPos pos;
    private final List<Integer> ids = new ArrayList<>();
    private int scroll, selected;
    private Button craft;

    public BenchScreen(String station, BlockPos pos) {
        super(Component.translatable("block.deadhorizon." + station));
        this.pos = pos;
        for (int i = 0; i < BenchRecipes.all().size(); i++) if (BenchRecipes.all().get(i).station().equals(station)) ids.add(i);
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        craft = addRenderableWidget(Button.builder(Component.translatable("gui.deadhorizon.craft"), b -> {
            if (!ids.isEmpty()) Net.toServer(new Net.Craft(ids.get(selected), pos));
        }).bounds(left() + 158, top() + H - 28, 132, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = left(), y = top();
        Hud.panel(g, x, y, W, H, 0xFF606060);
        g.drawString(font, title, x + 10, y + 8, 0xFFFFFF);
        for (int i = 0; i < ROWS && i + scroll < ids.size(); i++) {
            int n = i + scroll;
            BenchRecipes.Recipe r = BenchRecipes.all().get(ids.get(n));
            int ry = y + 24 + i * ROW;
            boolean hover = mx >= x + 8 && mx < x + 148 && my >= ry && my < ry + ROW - 1;
            g.fill(x + 8, ry, x + 148, ry + ROW - 1, n == selected ? 0xFF2F4A66 : hover ? 0xFF33373D : 0xFF24272B);
            g.renderItem(new ItemStack(r.result()), x + 10, ry + 1);
            String name = r.result().getDescription().getString() + (r.count() > 1 ? " x" + r.count() : "");
            g.drawString(font, font.plainSubstrByWidth(name, 116), x + 30, ry + 6, locked(r) ? 0x808080 : 0xFFFFFF);
        }
        if (ids.size() > ROWS) {
            int track = ROWS * ROW, size = Math.max(12, track * ROWS / ids.size());
            int sy = y + 24 + (track - size) * scroll / (ids.size() - ROWS);
            g.fill(x + 150, y + 24, x + 152, y + 24 + track, 0xFF24272B);
            g.fill(x + 150, sy, x + 152, sy + size, 0xFF909090);
        }
        if (!ids.isEmpty() && minecraft != null && minecraft.player != null) {
            BenchRecipes.Recipe r = BenchRecipes.all().get(ids.get(selected));
            boolean free = minecraft.player.getAbilities().instabuild;
            boolean ok = free || !locked(r);
            int dx = x + 160, dy = y + 24;
            for (var line : font.split(r.result().getDescription(), 130)) {
                g.drawString(font, line, dx, dy, 0xFFFFFF);
                dy += 10;
            }
            dy += 4;
            if (r.coreLevel() > 1) {
                g.drawString(font, Component.translatable("gui.deadhorizon.need_core", r.coreLevel()), dx, dy, locked(r) ? 0xE07070 : 0x7CD67F);
                dy += 12;
            }
            for (Cost c : r.costs()) {
                int have = GunItem.count(minecraft.player, c.item());
                boolean enough = free || have >= c.count();
                ok &= enough;
                g.drawString(font, font.plainSubstrByWidth(have + "/" + c.count() + " " + c.item().getDescription().getString(), 132), dx, dy, enough ? 0x7CD67F : 0xE07070);
                dy += 11;
            }
            if (r.result() instanceof GunItem gun) {
                GunType t = gun.gun;
                dy += 4;
                g.drawString(font, Component.translatable("gui.deadhorizon.gun_stats", Math.round(t.damage * t.pellets * t.rpm / 60F), t.magazine, t.range), dx, dy, 0xA0A0A0);
            }
            craft.active = ok;
        }
        super.render(g, mx, my, partial);
    }

    private boolean locked(BenchRecipes.Recipe r) {
        Net.State s = ClientState.current;
        return r.coreLevel() > 1 && (s == null || !s.hasCore() || s.coreLevel() < r.coreLevel());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= left() + 8 && mx < left() + 148 && my >= top() + 24) {
            int i = (int) ((my - top() - 24) / ROW);
            if (i < ROWS && i + scroll < ids.size()) {
                selected = i + scroll;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, ids.size() - ROWS), scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
