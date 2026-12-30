package com.deadhorizon.client;

import com.deadhorizon.BenchRecipes;
import com.deadhorizon.ClientState;
import com.deadhorizon.Cost;
import com.deadhorizon.GunItem;
import com.deadhorizon.GunType;
import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class BenchScreen extends Screen {
    private static final int W = 356, H = 224, ROWS = 8, ROW = 21, LIST = 164;
    private final BlockPos pos;
    private final String station;
    private final List<Integer> ids = new ArrayList<>();
    private final List<Ui.FlatButton> tabs = new ArrayList<>();
    private int scroll, selected, tab;
    private Ui.FlatButton craft;

    public BenchScreen(String station, BlockPos pos) {
        super(Component.translatable("block.deadhorizon." + station));
        this.station = station;
        this.pos = pos;
        fill();
    }

    /** 0 all, 1 guns, 2 ammo, 3 everything else */
    private void fill() {
        ids.clear();
        for (int i = 0; i < BenchRecipes.all().size(); i++) {
            BenchRecipes.Recipe r = BenchRecipes.all().get(i);
            if (!r.station().equals(station)) continue;
            String id = BuiltInRegistries.ITEM.getKey(r.result()).getPath();
            int kind = r.result() instanceof GunItem ? 1 : id.startsWith("ammo_") || id.equals("steel_bolt") || id.equals("flare") || id.equals("nails") || id.equals("saw_blade") || id.equals("cryo_cell") || id.equals("abyss_shard") ? 2 : 3;
            if (station.equals("scrap_bench")) kind = r.result() instanceof net.minecraft.world.item.BlockItem ? 1
                    : r.result() instanceof net.minecraft.world.item.ArmorItem || (r.result() instanceof com.deadhorizon.BackpackItem || r.result() instanceof net.minecraft.world.item.TieredItem || "grenade molotov smoke_bomb flashlight binoculars bicycle grapple architect_book".contains(id)) ? 2 : 3;
            if (tab == 0 || tab == kind) ids.add(i);
        }
        scroll = selected = 0;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private boolean tabbed() {
        return station.equals("gun_bench") || station.equals("scrap_bench");
    }

    private int listTop() {
        return top() + (tabbed() ? 44 : 27);
    }

    @Override
    protected void init() {
        tabs.clear();
        if (tabbed()) {
            String[] names = station.equals("gun_bench") ? new String[]{"all", "guns", "ammo", "other"} : new String[]{"all", "defence", "gear", "other"};
            for (int i = 0; i < 4; i++) {
                final int n = i;
                Ui.FlatButton b = addRenderableWidget(new Ui.FlatButton(left() + 10 + i * 41, top() + 25, 39, 15, Component.translatable("gui.deadhorizon." + names[i]), Ui.AMBER, x -> {
                    tab = n;
                    fill();
                }));
                tabs.add(b);
            }
        }
        addRenderableWidget(new Ui.FlatButton(left() + W - 148, top() + 3, 90, 15, Component.translatable("gui.deadhorizon.recipes"), Ui.AMBER, b -> book()));
        if (station.equals("gun_bench")) addRenderableWidget(new Ui.FlatButton(left() + W - 242, top() + 3, 90, 15, Component.translatable("gui.deadhorizon.upgrade_gun"), Ui.GREEN, b -> minecraft.setScreen(new UpgradeScreen(this))));
        craft = addRenderableWidget(new Ui.FlatButton(left() + LIST + 22, top() + H - 28, W - LIST - 32, 20, Component.translatable("gui.deadhorizon.craft"), Ui.GREEN, b -> {
            if (!ids.isEmpty()) Net.toServer(new Net.Craft(ids.get(selected), pos));
        }));
    }

    /** Opens this bench and the full recipe book next to each other. */
    private void book() {
        if (minecraft != null) minecraft.setScreen(new RecipeScreen(this));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = left(), y = top(), ly = listTop(), rows = Math.min(ROWS, (y + H - 8 - ly) / ROW);
        Ui.window(g, x, y, W, H, title);
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).selected = i == tab;
        Ui.inset(g, x + 8, ly - 1, LIST + 6, rows * ROW + 2);
        for (int i = 0; i < rows && i + scroll < ids.size(); i++) {
            int n = i + scroll;
            BenchRecipes.Recipe r = BenchRecipes.all().get(ids.get(n));
            int ry = ly + i * ROW;
            boolean hover = mx >= x + 9 && mx < x + 9 + LIST && my >= ry && my < ry + ROW - 1;
            g.fillGradient(x + 9, ry, x + 9 + LIST, ry + ROW - 1, n == selected ? 0xFF6E2A14 : hover ? 0xFF4A3A2E : 0xFF26211E, n == selected ? 0xFF3A120A : hover ? 0xFF2E241C : 0xFF1A1614);
            if (n == selected) g.fill(x + 9, ry, x + 11, ry + ROW - 1, Ui.AMBER);
            g.renderItem(new ItemStack(r.result()), x + 14, ry + 2);
            String name = r.result().getDescription().getString() + (r.count() > 1 ? " x" + r.count() : "");
            g.drawString(font, font.plainSubstrByWidth(name, 118), x + 35, ry + 6, locked(r) ? 0xFF757D85 : Ui.TEXT);
            boolean ok = ready(r);
            g.fill(x + 9 + LIST - 7, ry + 8, x + 9 + LIST - 3, ry + 12, locked(r) ? 0xFF50565C : ok ? Ui.GREEN : 0xFF8A3A34);
        }
        if (ids.size() > rows) {
            int track = rows * ROW, size = Math.max(14, track * rows / ids.size()), sy = ly + (track - size) * scroll / (ids.size() - rows);
            g.fill(x + LIST + 11, sy, x + LIST + 13, sy + size, Ui.AMBER);
        }
        if (!ids.isEmpty() && minecraft != null && minecraft.player != null) {
            BenchRecipes.Recipe r = BenchRecipes.all().get(ids.get(selected));
            int dx = x + LIST + 22, dw = W - LIST - 32, dy = y + 27;
            Ui.inset(g, dx, dy, dw, 48);
            ItemStack shown = new ItemStack(r.result());
            Ui.showcase(g, dx + 3, dy + 3, 42, 42);
            Ui.icon(g, shown, dx + 4, dy + 4, 40);
            int ty = dy + 5;
            for (var line : font.split(shown.getHoverName(), dw - 52)) {
                g.drawString(font, line, dx + 48, ty, Ui.TEXT);
                ty += 10;
            }
            if (r.count() > 1) g.drawString(font, "x" + r.count(), dx + 48, ty, Ui.AMBER);
            else if (r.result() instanceof GunItem gun) g.drawString(font, "Tier " + gun.gun.tier, dx + 48, ty, Ui.AMBER);
            dy += 53;
            if (r.result() instanceof GunItem gun) {
                GunType t = gun.gun;
                float[] v = {t.damage * t.pellets * t.rpm / 60F / 150F, t.range / 180F, t.magazine / 100F, t.noise / 45F};
                String[] k = {"DPS " + Math.round(t.damage * t.pellets * t.rpm / 60F), t.range + "m", "x" + t.magazine, "dB " + t.noise};
                for (int i = 0; i < 4; i++) {
                    int bx = dx + i % 2 * (dw / 2), yy = dy + i / 2 * 13;
                    Ui.small(g, font, Component.literal(k[i]), bx, yy, 0.75F, Ui.DIM);
                    Ui.bar(g, bx + 1, yy + 7, dw / 2 - 8, 2, v[i], i == 3 ? Ui.RED : Ui.AMBER);
                }
                dy += 28;
            } else {
                String key = "tip.deadhorizon." + BuiltInRegistries.ITEM.getKey(r.result()).getPath() + ".info";
                if (I18n.exists(key)) for (var line : font.split(Component.translatable(key), (int) (dw / 0.75F))) {
                    g.pose().pushPose();
                    g.pose().translate(dx, dy, 0);
                    g.pose().scale(0.75F, 0.75F, 1F);
                    g.drawString(font, line, 0, 0, Ui.DIM);
                    g.pose().popPose();
                    dy += 8;
                }
                dy += 4;
            }
            if (r.coreLevel() > 1) {
                g.drawString(font, Component.translatable("gui.deadhorizon.need_core", r.coreLevel()), dx, dy, locked(r) ? 0xFFF08A80 : 0xFF8BE08F);
                dy += 12;
            }
            for (Cost c : r.costs()) {
                int have = Cost.have(minecraft.player, c.item());
                boolean enough = minecraft.player.getAbilities().instabuild || have >= c.count();
                Ui.icon(g, new ItemStack(c.item()), dx, dy - 2, 12);
                g.drawString(font, font.plainSubstrByWidth(have + "/" + c.count() + " " + c.item().getDescription().getString(), dw - 16), dx + 15, dy, enough ? 0xFF8BE08F : 0xFFF08A80);
                dy += 13;
            }
            craft.active = ready(r);
            Ui.small(g, font, Component.translatable("gui.deadhorizon.near_core"), dx, y + H - 37, 0.7F, 0xFF77808A);
        }
        super.render(g, mx, my, partial);
    }

    private boolean ready(BenchRecipes.Recipe r) {
        if (minecraft == null || minecraft.player == null) return false;
        if (minecraft.player.getAbilities().instabuild) return true;
        if (locked(r)) return false;
        for (Cost c : r.costs()) if (Cost.have(minecraft.player, c.item()) < c.count()) return false;
        return true;
    }

    private boolean locked(BenchRecipes.Recipe r) {
        Net.State s = ClientState.current;
        return r.coreLevel() > 1 && (s == null || !s.hasCore() || s.coreLevel() < r.coreLevel());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= left() + 9 && mx < left() + 9 + LIST && my >= listTop()) {
            int i = (int) ((my - listTop()) / ROW);
            if (i < ROWS && i + scroll < ids.size()) {
                selected = i + scroll;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int rows = Math.min(ROWS, (top() + H - 8 - listTop()) / ROW);
        scroll = Math.max(0, Math.min(Math.max(0, ids.size() - rows), scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
