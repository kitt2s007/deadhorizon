package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Lairs;
import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Five maps to draw, each with what waits at its end. */
public class MapTableScreen extends Screen {
    private static final int W = 340, H = 232;
    private final Ui.FlatButton[] draw = new Ui.FlatButton[8];
    private static int top;
    private static final int SHOWN = 5;

    public MapTableScreen() {
        super(Component.translatable("block.deadhorizon.map_table"));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 8; i++) {
            final int k = i;
            draw[i] = addRenderableWidget(new Ui.FlatButton(x + 286, y + 38 + i * 38, 44, 18, Component.translatable("gui.deadhorizon.map_draw"), Ui.RED, b -> Net.toServer(new Net.Draw(k))));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        if (minecraft == null || minecraft.player == null) return;
        boolean free = minecraft.player.getAbilities().instabuild;
        Net.State s = ClientState.current;
        int core = s == null || !s.hasCore() ? 0 : s.coreLevel(), beaten = ClientState.core == null ? 0 : ClientState.core.lairs();
        Component tip = null;
        for (int k = 0; k < 8; k++) {
            int ry = y + 28 + (k - top) * 38;
            draw[k].visible = k >= top && k < top + SHOWN;
            draw[k].setY(ry + 10);
            if (!draw[k].visible) continue;
            Ui.inset(g, x + 10, ry, 270, 35);
            Ui.icon(g, new ItemStack(DeadHorizon.LAIR_MAP[k].get()), x + 14, ry + 4, 26);
            g.drawString(font, Component.translatable("poi.deadhorizon." + Lairs.ID[k]), x + 46, ry + 4, 0xFF000000 | Lairs.COLOR[k]);
            Ui.small(g, font, Component.translatable("tip.deadhorizon.lair_boss", Component.translatable("entity.deadhorizon." + Lairs.LORD[k].id)).append((beaten >> k & 1) != 0 ? "  \u2714" : ""), x + 46, ry + 15, 0.75F, (beaten >> k & 1) != 0 ? Ui.GREEN : Ui.DIM);
            boolean ok = free || core >= Lairs.CORE[k];
            Ui.small(g, font, Component.translatable("gui.deadhorizon.need_core", Lairs.CORE[k]), x + 46, ry + 25, 0.75F, ok ? 0xFF8BE08F : 0xFFF08A80);
            int cx = x + 160;
            for (Cost c : Lairs.price(k)) {
                int have = Cost.have(minecraft.player, c.item());
                boolean enough = free || have >= c.count();
                ok &= enough;
                Ui.icon(g, new ItemStack(c.item()), cx, ry + 5, 16);
                Ui.small(g, font, Component.literal(Math.min(have, 99) + "/" + c.count()), cx, ry + 24, 0.75F, enough ? 0xFF8BE08F : 0xFFF08A80);
                if (mx >= cx && mx < cx + 26 && my >= ry && my < ry + 34) tip = c.item().getDescription();
                cx += 29;
            }
            draw[k].active = ok;
        }
        g.fill(x + W - 7, y + 28, x + W - 4, y + 28 + 187, 0xFF1A1A1E);
        g.fill(x + W - 7, y + 28 + top * 187 / 8, x + W - 4, y + 28 + (top + SHOWN) * 187 / 8, 0xFFB08A4A);
        super.render(g, mx, my, partial);
        if (tip != null) g.renderTooltip(font, tip, mx, my);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double by) {
        top = Math.max(0, Math.min(8 - SHOWN, top - (int) Math.signum(by)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
