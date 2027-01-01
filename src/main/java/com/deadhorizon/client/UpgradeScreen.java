package com.deadhorizon.client;

import com.deadhorizon.Arms;
import com.deadhorizon.ClientState;
import com.deadhorizon.Cost;
import com.deadhorizon.GunItem;
import com.deadhorizon.Net;
import com.deadhorizon.Sets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Raises the level of the gun in the main hand. */
public class UpgradeScreen extends Screen {
    private static final int W = 300, H = 212;
    private final Screen parent;
    private Ui.FlatButton go;

    public UpgradeScreen(Screen parent) {
        super(Component.translatable("gui.deadhorizon.upgrade_gun"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        go = addRenderableWidget(new Ui.FlatButton(x + 10, y + H - 28, 180, 20, Component.translatable("gui.deadhorizon.upgrade_do"), Ui.GREEN, b -> Net.toServer(new Net.Key(20))));
        addRenderableWidget(new Ui.FlatButton(x + 196, y + H - 28, 94, 20, Component.translatable("gui.back"), Ui.BLUE, b -> onClose()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        if (minecraft == null || minecraft.player == null) return;
        ItemStack gun = minecraft.player.getMainHandItem();
        go.active = false;
        boolean armor = gun.getItem() instanceof net.minecraft.world.item.ArmorItem;
        GunItem item = gun.getItem() instanceof GunItem i ? i : null;
        if (item == null && !armor) {
            g.drawCenteredString(font, Component.translatable("gui.deadhorizon.upgrade_hold"), width / 2, y + 90, Ui.DIM);
            super.render(g, mx, my, partial);
            return;
        }
        int level = Arms.level(gun), rare = Arms.rarity(gun), color = 0xFF000000 | (armor ? 0xFFC85A : Arms.COLORS[rare]);
        Ui.showcase(g, x + 10, y + 27, 96, 74);
        double turn = System.currentTimeMillis() % 3600000L / 1000.0;
        g.enableScissor(x + 11, y + 28, x + 105, y + 98);
        Ui.circle(g, x + 58, y + 63, 92, (float) (turn * 22 % 360), color, 0.35F);
        Ui.circle(g, x + 58, y + 63, 58, (float) (-turn * 40 % 360), 0xFFFFB45A, 0.25F);
        g.disableScissor();
        Ui.icon(g, gun, x + 24, y + 30 + (float) Math.sin(turn * 2) * 2, 66);
        Ui.embers(g, x + 12, y + 28, 92, 70, 14, color);
        g.fill(x + 10, y + 99, x + 106, y + 101, color);
        g.drawString(font, font.plainSubstrByWidth(gun.getHoverName().getString(), W - 126), x + 114, y + 30, color);
        g.drawString(font, armor ? Component.translatable("gui.deadhorizon.armor_level", level, Arms.MAX_LEVEL) : Component.translatable("rarity.deadhorizon." + rare), x + 114, y + 42, Ui.DIM);
        for (int i = 0; i < Arms.MAX_LEVEL; i++) {
            boolean on = i < level, next = i == level;
            g.fill(x + 114 + i * 17, y + 56, x + 129 + i * 17, y + 62, on ? color : next && System.currentTimeMillis() / 400 % 2 == 0 ? 0xFF7A8088 : 0xFF2B3037);
        }
        Arms.Perk perk = Arms.perk(gun);
        if (armor) Ui.small(g, font, Component.translatable("gui.deadhorizon.armor_hint"), x + 114, y + 69, 0.75F, Ui.DIM);
        else g.drawString(font, perk != null ? Component.translatable(perk.key()) : Component.translatable("gui.deadhorizon.perk_none"), x + 114, y + 68, perk != null ? 0xFF000000 | perk.color : Ui.DIM);
        if (perk != null) Ui.small(g, font, Component.translatable(perk.key() + ".info"), x + 114, y + 80, 0.75F, Ui.DIM);
        float now = armor ? 0 : item.gun.damage * item.gun.pellets * Arms.power(gun);
        if (level >= Arms.MAX_LEVEL) {
            g.drawCenteredString(font, Component.translatable(armor ? "gui.deadhorizon.armor_max" : "gui.deadhorizon.upgrade_max"), width / 2, y + 128, Ui.GREEN);
            super.render(g, mx, my, partial);
            return;
        }
        float then = armor ? 0 : item.gun.damage * item.gun.pellets * Arms.power(rare, level + 1);
        if (armor) {
            ItemStack next = gun.copy();
            next.getOrCreateTag().putInt("Level", level + 1);
            g.drawString(font, Component.translatable("gui.deadhorizon.armor_gain", one(level * Sets.STEP * 25), one((level + 1) * Sets.STEP * 25), one(Sets.life(gun)), one(Sets.life(next))), x + 12, y + 108, Ui.TEXT);
        } else g.drawString(font, Component.translatable("gui.deadhorizon.damage", String.format(java.util.Locale.ROOT, "%.1f", now), String.format(java.util.Locale.ROOT, "%.1f", then)), x + 12, y + 108, Ui.TEXT);
        boolean ok = true, free = minecraft.player.getAbilities().instabuild;
        int need = Arms.coreFor(level + 1), i = 0;
        Net.State s = ClientState.current;
        boolean core = free || s != null && s.hasCore() && s.coreLevel() >= need;
        g.drawString(font, Component.translatable("gui.deadhorizon.need_core", need), x + (armor ? 206 : 180), y + (armor ? 86 : 108), core ? 0xFF8BE08F : 0xFFF08A80);
        for (Cost c : armor ? Arms.armorPrice(level + 1) : Arms.price(level + 1)) {
            int have = Cost.have(minecraft.player, c.item()), cx = x + 12 + i % 2 * 142, cy = y + 124 + i / 2 * 15;
            boolean enough = free || have >= c.count();
            ok &= enough;
            Ui.icon(g, new ItemStack(c.item()), cx, cy - 2, 12);
            g.drawString(font, font.plainSubstrByWidth(have + "/" + c.count() + " " + c.item().getDescription().getString(), 124), cx + 15, cy, enough ? 0xFF8BE08F : 0xFFF08A80);
            i++;
        }
        if (!armor && level + 1 == 5 && perk == null) Ui.small(g, font, Component.translatable("gui.deadhorizon.perk_at5"), x + 12, y + 171, 0.8F, Ui.AMBER);
        go.active = ok && core;
        super.render(g, mx, my, partial);
    }

    private static String one(float f) {
        return f == Math.round(f) ? "" + Math.round(f) : String.format(java.util.Locale.ROOT, "%.1f", f);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
