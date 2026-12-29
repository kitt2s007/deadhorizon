package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.CoreBlock;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.GunItem;
import com.deadhorizon.Net;
import com.deadhorizon.WaveManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class CoreScreen extends Screen {
    private static final int W = 260, H = 172;
    private Button upgrade, repair;

    public CoreScreen() {
        super(Component.translatable("block.deadhorizon.core"));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        upgrade = addRenderableWidget(Button.builder(Component.translatable("gui.deadhorizon.upgrade"), b -> Net.toServer(new Net.CoreAction(0))).bounds(x + 10, y + H - 28, 116, 20).build());
        repair = addRenderableWidget(Button.builder(Component.translatable("gui.deadhorizon.repair"), b -> Net.toServer(new Net.CoreAction(1))).bounds(x + 134, y + H - 28, 116, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Hud.panel(g, x, y, W, H, 0xFF606060);
        Net.State s = ClientState.current;
        if (s != null && minecraft != null && minecraft.player != null) {
            int max = CoreBlock.hp(s.coreLevel());
            g.drawString(font, Component.translatable("hud.deadhorizon.core", s.coreLevel()), x + 10, y + 10, 0xFFFFFF);
            Hud.bar(g, x + 10, y + 22, W - 20, s.coreHp() / (float) max, 0xFF4CAF50);
            g.drawString(font, Component.translatable("gui.deadhorizon.stats", s.coreHp(), max, CoreBlock.radius(s.coreLevel()), s.turrets(), CoreBlock.turrets(s.coreLevel())), x + 10, y + 30, 0xC8C8C8);
            g.drawString(font, Component.translatable(s.nextBoss() ? "hud.deadhorizon.next_boss" : "hud.deadhorizon.next_wave", s.nextWaveDay()), x + 10, y + 44, 0xF2B632);
            boolean ok = s.coreLevel() < 5;
            if (ok) {
                g.drawString(font, Component.translatable("gui.deadhorizon.to_level", s.coreLevel() + 1), x + 10, y + 64, 0xFFFFFF);
                List<Cost> costs = WaveManager.upgradeCost(s.coreLevel() + 1);
                int cy = y + 78;
                for (Cost c : costs) {
                    int have = GunItem.count(minecraft.player, c.item());
                    boolean enough = have >= c.count() || minecraft.player.getAbilities().instabuild;
                    ok &= enough;
                    g.drawString(font, c.item().getDescription().getString() + ": " + have + "/" + c.count(), x + 14, cy, enough ? 0x7CD67F : 0xE07070);
                    cy += 12;
                }
            } else g.drawString(font, Component.translatable("gui.deadhorizon.max_level"), x + 10, y + 64, 0x7CD67F);
            upgrade.active = ok;
            repair.active = s.coreHp() < max && (minecraft.player.getAbilities().instabuild || GunItem.count(minecraft.player, DeadHorizon.SCRAP.get()) >= 5);
        }
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
