package com.deadhorizon.client;

import com.deadhorizon.BackpackItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** One screen for all seven bags. */
public class BagScreen extends AbstractContainerScreen<BackpackItem.Menu> {
    public BagScreen(BackpackItem.Menu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = BackpackItem.Menu.width(menu.tier);
        imageHeight = BackpackItem.Menu.height(menu.tier);
        inventoryLabelY = 10000;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        BackpackItem.Tier t = menu.tier;
        int x = leftPos, y = topPos, c = 0xFF000000 | t.color;
        g.fill(x + 4, y + 4, x + imageWidth + 4, y + imageHeight + 4, 0x70000000);
        Ui.panel(g, x - 3, y - 3, imageWidth + 6, imageHeight + 6, c);
        g.fillGradient(x + 2, y + 2, x + imageWidth - 2, y + 15, 0x90000000 | Ui.bright(t.color, 0.4F) & 0xFFFFFF, 0x30000000);
        for (var s : menu.slots) {
            int sx = x + s.x - 1, sy = y + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF4A4238);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, s.index < t.size() ? 0xFF1A1618 : 0xFF141214);
            if (s.index < t.size()) g.fill(sx + 1, sy + 16, sx + 17, sy + 17, 0x40000000 | t.color);
        }
        Ui.embers(g, x, y, imageWidth, imageHeight, 6 + t.ordinal() * 3, t.color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 5, 0xFF000000 | menu.tier.color);
        int used = 0;
        for (int i = 0; i < menu.tier.size(); i++) if (menu.slots.get(i).hasItem()) used++;
        String n = used + "/" + menu.tier.size();
        g.drawString(font, n, imageWidth - 8 - font.width(n), 5, Ui.DIM);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
