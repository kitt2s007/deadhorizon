package com.deadhorizon.client;

import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Grinder;
import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Three stakes, no way back. */
public class GrinderScreen extends Screen {
    private static final int W = 316, H = 158;
    private final Ui.FlatButton[] bets = new Ui.FlatButton[3];

    public GrinderScreen() {
        super(Component.translatable("block.deadhorizon.grinder"));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            final int n = i;
            bets[i] = addRenderableWidget(new Ui.FlatButton(x + 10 + i * 100, y + 112, 96, 20, Component.translatable("gui.deadhorizon.grinder_go", Grinder.PRICE[i]), new int[]{Ui.GREEN, Ui.AMBER, Ui.RED}[i], b -> {
                Net.toServer(new Net.Key(43 + n));
                onClose();
            }));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        if (minecraft == null || minecraft.player == null) return;
        int have = Cost.have(minecraft.player, DeadHorizon.SCRAP.get());
        double t = System.currentTimeMillis() % 3600000L / 1000.0;
        for (int i = 0; i < 3; i++) {
            int bx = x + 10 + i * 100;
            Ui.showcase(g, bx, y + 28, 96, 78);
            g.enableScissor(bx + 1, y + 29, bx + 95, y + 105);
            Ui.circle(g, bx + 48, y + 62, 60 + i * 16, (float) (t * (16 + i * 14) % 360), new int[]{0x6FC46A, 0xFFA63C, 0xE8402F}[i], 0.35F);
            g.disableScissor();
            Ui.icon(g, new ItemStack(DeadHorizon.SCRAP.get()), bx + 34 - i * 3, y + 40 - i * 3 + (float) Math.sin(t * 2 + i) * 2, 28 + i * 6);
            var rows = font.split(Component.translatable("gui.deadhorizon.grinder_" + i), 116);
            for (int k = 0; k < Math.min(3, rows.size()); k++) {
                g.pose().pushPose();
                g.pose().translate(bx + 5, y + 81 + k * 8, 0);
                g.pose().scale(0.75F, 0.75F, 1F);
                g.drawString(font, rows.get(k), 0, 0, Ui.TEXT);
                g.pose().popPose();
            }
            bets[i].active = minecraft.player.getAbilities().instabuild || have >= Grinder.PRICE[i];
        }
        g.drawString(font, Component.translatable("gui.deadhorizon.grinder_have", have), x + 12, y + 140, Ui.AMBER);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
