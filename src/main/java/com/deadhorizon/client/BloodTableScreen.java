package com.deadhorizon.client;

import com.deadhorizon.BloodTable;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.List;

/** The thing in the hand on the left, everything that can be bound to it on the right. */
public class BloodTableScreen extends Screen {
    private static final int W = 330, H = 226, ROWS = 6;
    private final Ui.FlatButton[] add = new Ui.FlatButton[ROWS], off = new Ui.FlatButton[ROWS];
    private List<Enchantment> all = List.of();
    private int page;

    public BloodTableScreen() {
        super(Component.translatable("block.deadhorizon.blood_table"));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < ROWS; i++) {
            final int n = i;
            add[i] = addRenderableWidget(new Ui.FlatButton(x + 234, y + 30 + i * 28, 44, 18, Component.empty(), Ui.RED, b -> send(n, false)));
            off[i] = addRenderableWidget(new Ui.FlatButton(x + 281, y + 30 + i * 28, 39, 18, Component.translatable("gui.deadhorizon.bind_off"), Ui.BLUE, b -> send(n, true)));
            off[i].setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.deadhorizon.bind_off_tip")));
        }
        addRenderableWidget(new Ui.FlatButton(x + 234, y + H - 26, 41, 18, Component.literal("<"), Ui.TEAL, b -> page--));
        addRenderableWidget(new Ui.FlatButton(x + 279, y + H - 26, 41, 18, Component.literal(">"), Ui.TEAL, b -> page++));
    }

    private void send(int row, boolean take) {
        int i = page * ROWS + row;
        if (i < all.size()) Net.toServer(new Net.Bind(String.valueOf(BuiltInRegistries.ENCHANTMENT.getKey(all.get(i))), take));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        if (minecraft == null || minecraft.player == null) return;
        ItemStack s = minecraft.player.getMainHandItem();
        all = BloodTable.choices(s);
        int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
        page = Math.floorMod(page, pages);
        boolean free = minecraft.player.getAbilities().instabuild;
        int blood = Cost.have(minecraft.player, DeadHorizon.CRYSTAL.get()), lv = minecraft.player.experienceLevel;
        Ui.showcase(g, x + 10, y + 28, 78, 78);
        double t = System.currentTimeMillis() % 3600000L / 1000.0;
        g.enableScissor(x + 11, y + 29, x + 87, y + 105);
        Ui.circle(g, x + 49, y + 67, 72, (float) (t * 14 % 360), 0xE8304A, 0.4F);
        g.disableScissor();
        if (!s.isEmpty()) Ui.icon(g, s, x + 29, y + 47 + (float) Math.sin(t * 2) * 2, 40);
        int ty = y + 111;
        for (var l : font.split(s.isEmpty() ? Component.translatable("gui.deadhorizon.bind_hold") : s.getHoverName(), 80)) {
            g.drawString(font, l, x + 10, ty, Ui.TEXT);
            ty += 10;
        }
        Ui.icon(g, new ItemStack(DeadHorizon.CRYSTAL.get()), x + 10, y + H - 42, 14);
        g.drawString(font, String.valueOf(blood), x + 28, y + H - 39, Ui.RED);
        g.drawString(font, "XP " + lv, x + 10, y + H - 22, Ui.GREEN);
        var on = EnchantmentHelper.getEnchantments(s);
        for (int i = 0; i < ROWS; i++) {
            int k = page * ROWS + i, ry = y + 26 + i * 28;
            boolean here = k < all.size();
            add[i].visible = off[i].visible = here;
            if (!here) continue;
            Enchantment e = all.get(k);
            int has = on.getOrDefault(e, 0), next = has + 1;
            Ui.inset(g, x + 94, ry, 136, 26);
            String name = Component.translatable(e.getDescriptionId()).getString() + (has > 0 ? " " + has : "");
            g.drawString(font, font.plainSubstrByWidth(name, 128), x + 98, ry + 3, has > 0 ? Ui.AMBER : Ui.TEXT);
            String d = e.getDescriptionId() + ".desc";
            Component info = I18n.exists(d) ? Component.translatable(d) : Component.translatable("gui.deadhorizon.bind_max", e.getMaxLevel());
            Ui.small(g, font, Component.literal(font.plainSubstrByWidth(info.getString(), 182)), x + 98, ry + 15, 0.7F, Ui.DIM);
            boolean fits = BloodTable.fits(e, s), full = has >= e.getMaxLevel();
            int b = BloodTable.blood(e, next), c = BloodTable.levels(e, next);
            add[i].setMessage(full ? Component.literal("MAX") : Component.literal(b + "\u2666 " + c));
            add[i].active = fits && !full && (free || blood >= b && lv >= c);
            off[i].active = has > 0;
        }
        if (all.isEmpty()) g.drawString(font, Component.translatable("gui.deadhorizon.bind_none"), x + 100, y + 34, Ui.DIM);
        Ui.small(g, font, Component.translatable("gui.deadhorizon.bind_hint"), x + 96, y + H - 20, 0.7F, Ui.DIM);
        super.render(g, mx, my, partial);
        if (pages > 1) g.drawString(font, (page + 1) + "/" + pages, x + 206, y + H - 21, Ui.TEXT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
