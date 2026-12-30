package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.CoreBlock;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import com.deadhorizon.WaveManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

public class CoreScreen extends Screen {
    private static final int W = 330, H = 206;
    private Ui.FlatButton upgrade, repair;

    public CoreScreen() {
        super(Component.translatable("block.deadhorizon.core"));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        upgrade = addRenderableWidget(new Ui.FlatButton(x + 10, y + H - 28, 150, 20, Component.translatable("gui.deadhorizon.upgrade"), Ui.GREEN, b -> Net.toServer(new Net.CoreAction(0))));
        addRenderableWidget(new Ui.FlatButton(x + 170, y + H - 28, 72, 20, Component.translatable("gui.deadhorizon.storage"), Ui.AMBER, b -> Net.toServer(new Net.CoreAction(2))));
        addRenderableWidget(new Ui.FlatButton(x + 248, y + H - 28, 72, 20, Component.translatable("gui.deadhorizon.map"), Ui.TEAL, b -> minecraft.setScreen(new MapScreen())));
        repair = addRenderableWidget(new Ui.FlatButton(x + 60, y + 84, 100, 16, Component.translatable("gui.deadhorizon.repair"), Ui.BLUE, b -> Net.toServer(new Net.CoreAction(1))));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Net.State s = ClientState.current;
        Ui.window(g, x, y, W, H, s == null ? title : Component.translatable("hud.deadhorizon.core", s.coreLevel()));
        if (s != null && minecraft != null && minecraft.player != null) {
            boolean free = minecraft.player.getAbilities().instabuild;
            int max = CoreBlock.hp(s.coreLevel());
            float share = s.coreHp() / (float) max;
            // left: condition
            Ui.inset(g, x + 10, y + 28, 150, 76);
            Ui.icon(g, new ItemStack(DeadHorizon.CORE.get()), x + 14, y + 36, 40);
            g.drawString(font, Component.translatable("gui.deadhorizon.health"), x + 60, y + 33, Ui.DIM);
            g.drawString(font, s.coreHp() + " / " + max, x + 60, y + 44, Ui.TEXT);
            Ui.bar(g, x + 60, y + 56, 94, 5, share, Ui.health(share));
            Ui.small(g, font, Component.translatable("gui.deadhorizon.radius").append(": " + CoreBlock.radius(s.coreLevel()) + "   ").append(Component.translatable("gui.deadhorizon.turrets")).append(": " + s.turrets() + "/" + CoreBlock.turrets(s.coreLevel())), x + 60, y + 65, 0.75F, Ui.DIM);
            boolean power = s.load() == 0 || s.power() >= s.load();
            Ui.small(g, font, Component.translatable("gui.deadhorizon.power", s.power(), s.load()), x + 60, y + 75, 0.75F, power ? Ui.DIM : Ui.RED);
            // left: next level
            Ui.inset(g, x + 10, y + 109, 150, 62);
            boolean ok = s.coreLevel() < 5;
            if (ok) {
                g.drawString(font, Component.translatable("gui.deadhorizon.to_level", s.coreLevel() + 1), x + 16, y + 114, Ui.AMBER);
                int cy = y + 126;
                for (Cost c : WaveManager.upgradeCost(s.coreLevel() + 1)) {
                    int have = Cost.have(minecraft.player, c.item());
                    boolean enough = free || have >= c.count();
                    ok &= enough;
                    Ui.icon(g, new ItemStack(c.item()), x + 16, cy - 2, 12);
                    g.drawString(font, font.plainSubstrByWidth(have + "/" + c.count() + " " + c.item().getDescription().getString(), 122), x + 32, cy, enough ? 0xFF8BE08F : 0xFFF08A80);
                    cy += 14;
                }
            } else g.drawString(font, Component.translatable("gui.deadhorizon.max_level"), x + 16, y + 114, Ui.GREEN);
            upgrade.active = ok && s.phase() == 0;
            int price = s.critical() > 0 ? CoreBlock.RESCUE : 5;
            repair.active = s.coreHp() < max && (free || Cost.have(minecraft.player, DeadHorizon.SCRAP.get()) >= price);
            repair.setMessage(s.critical() > 0 ? Component.translatable("gui.deadhorizon.rescue", s.critical() / 20) : Component.translatable("gui.deadhorizon.repair"));
            // right: tonight and shared storage
            Ui.inset(g, x + 170, y + 28, 150, 30);
            for (int i = 0; i < 2; i++) {
                var lines = font.split(Component.translatable("gui.deadhorizon.wave_info", s.nextWaveDay(), s.nextSize()), 138);
                if (i < lines.size()) g.drawString(font, lines.get(i), x + 176, y + 33 + i * 11, s.nextBoss() ? Ui.RED : Ui.AMBER);
            }
            Ui.inset(g, x + 170, y + 63, 150, 108);
            g.drawString(font, Component.translatable("gui.deadhorizon.storage"), x + 176, y + 68, Ui.TEXT);
            for (int i = 0; i < 6; i++) { // bosses beaten so far
                boolean done = (s.bosses() >> i & 1) != 0;
                int bx = x + 252 + i * 11;
                g.fill(bx, y + 68, bx + 9, y + 77, done ? Ui.RED : 0xFF2A2220);
                g.fill(bx + 2, y + 71, bx + 4, y + 73, done ? 0xFFFFFFFF : 0xFF0C0E11);
                g.fill(bx + 5, y + 71, bx + 7, y + 73, done ? 0xFFFFFFFF : 0xFF0C0E11);
            }
            int n = 0;
            for (Map.Entry<Item, Integer> e : ClientState.storage.entrySet()) {
                if (n >= 24) break;
                int ix = x + 176 + n % 6 * 23, iy = y + 80 + n / 6 * 22;
                ItemStack st = new ItemStack(e.getKey());
                g.renderItem(st, ix, iy);
                g.renderItemDecorations(font, st, ix, iy, e.getValue() > 999 ? e.getValue() / 1000 + "k" : String.valueOf(e.getValue()));
                n++;
            }
        }
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
