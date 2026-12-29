package com.deadhorizon.client;

import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Summary after the core falls or the last boss dies. */
public class EndScreen extends Screen {
    private static final int W = 330;
    private final Net.End end;
    private final long born = System.currentTimeMillis();

    public EndScreen(Net.End end) {
        super(Component.translatable(end.won() ? "gui.deadhorizon.win" : "gui.deadhorizon.lose"));
        this.end = end;
    }

    private int h() {
        return 142 + Math.max(1, end.rows().size()) * 14;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - h()) / 2;
        addRenderableWidget(new Ui.FlatButton(x + 10, y + h() - 28, 150, 20, Component.translatable(end.won() ? "gui.deadhorizon.endless" : "gui.deadhorizon.look"), Ui.GREEN, b -> onClose()));
        addRenderableWidget(new Ui.FlatButton(x + 170, y + h() - 28, 150, 20, Component.translatable("gui.deadhorizon.leave"), Ui.RED, b -> {
            if (minecraft == null || minecraft.level == null) return;
            boolean local = minecraft.isLocalServer();
            minecraft.level.disconnect();
            if (local) minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
            else minecraft.clearLevel();
            minecraft.setScreen(new TitleScreen());
        }));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        int c = end.won() ? Ui.TEAL : Ui.RED;
        float in = Math.min(1F, (System.currentTimeMillis() - born) / 900F);
        g.fillGradient(0, 0, width, height, ((int) (0xC0 * in)) << 24 | (end.won() ? 0x0C2622 : 0x300808), ((int) (0xE8 * in)) << 24 | 0x050505);
        int x = (width - W) / 2, y = (height - h()) / 2;
        Ui.panel(g, x, y, W, h(), c);
        g.pose().pushPose();
        g.pose().translate(width / 2F, y + 12, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawCenteredString(font, title, 0, 0, c);
        g.pose().popPose();
        g.drawCenteredString(font, Component.translatable(end.won() ? "gui.deadhorizon.win_text" : "gui.deadhorizon.lose_text"), width / 2, y + 36, Ui.DIM);
        String[] keys = {"nights", "bosses", "best", "wins"};
        int[] values = {end.night(), end.bosses(), end.best(), end.wins()};
        for (int i = 0; i < 4; i++) {
            int bx = x + 10 + i * 79;
            Ui.inset(g, bx, y + 52, 73, 28);
            g.drawCenteredString(font, String.valueOf(values[i]) + (i == 1 ? "/6" : ""), bx + 36, y + 57, Ui.TEXT);
            Ui.small(g, font, Component.translatable("gui.deadhorizon.end_" + keys[i]), bx + 36 - font.width(Component.translatable("gui.deadhorizon.end_" + keys[i])) * 0.35F, y + 69, 0.7F, Ui.DIM);
        }
        int[] cols = {118, 160, 205, 245, 285};
        String[] heads = {"kills", "heads", "revives", "downs", "deaths"};
        for (int i = 0; i < 5; i++) Ui.small(g, font, Component.translatable("gui.deadhorizon.col_" + heads[i]), x + cols[i], y + 88, 0.7F, Ui.AMBER);
        int ry = y + 98;
        for (Net.Row r : end.rows()) {
            g.fill(x + 10, ry - 2, x + W - 10, ry + 10, 0x40000000);
            g.drawString(font, font.plainSubstrByWidth(r.name(), 98), x + 14, ry, Ui.TEXT);
            int[] v = {r.kills(), r.heads(), r.revives(), r.downs(), r.deaths()};
            for (int i = 0; i < 5; i++) g.drawString(font, String.valueOf(v[i]), x + cols[i], ry, 0xFFFFFFFF);
            ry += 14;
        }
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
