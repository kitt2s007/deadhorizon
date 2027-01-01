package com.deadhorizon.client;

import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Everything that lies in the chests around, in one window. */
public class SorterScreen extends Screen {
    private static final int W = 326, H = 226, COLS = 16, ROWS = 7;
    private Net.Stock stock;
    private final List<Integer> shown = new ArrayList<>();
    private EditBox box;
    private Ui.FlatButton tidy;
    private String typed = "";
    private int top;
    private long sure;

    public SorterScreen(Net.Stock s) {
        super(Component.translatable("block.deadhorizon.sorter"));
        stock = s;
    }

    public void take(Net.Stock s) {
        stock = s;
        filter();
    }

    private void filter() {
        shown.clear();
        String q = ChestTools.plain(typed);
        for (int i = 0; i < stock.items().size(); i++) if (ChestTools.matches(stock.items().get(i), q)) shown.add(i);
        top = Math.max(0, Math.min(top, rows() - ROWS));
    }

    private int rows() {
        return (shown.size() + COLS - 1) / COLS;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        box = new EditBox(font, x + 12, y + 28, 150, 16, Component.translatable("gui.deadhorizon.search"));
        box.setHint(Component.translatable("gui.deadhorizon.search").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        box.setMaxLength(30);
        box.setValue(typed);
        box.setResponder(s -> {
            typed = s;
            top = 0;
            filter();
        });
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(new Ui.FlatButton(x + 168, y + 27, 72, 18, Component.translatable("gui.deadhorizon.put_all"), Ui.GREEN, b -> Net.toServer(new Net.Fetch(3, 0))));
        tidy = addRenderableWidget(new Ui.FlatButton(x + 244, y + 27, 72, 18, Component.translatable("gui.deadhorizon.tidy"), Ui.AMBER, b -> {
            if (System.currentTimeMillis() - sure > 4000) sure = System.currentTimeMillis();
            else {
                sure = 0;
                Net.toServer(new Net.Fetch(4, 0));
            }
        }));
        filter();
    }

    private int at(double mx, double my) {
        int x = (width - W) / 2 + 12, y = (height - H) / 2 + 52;
        if (mx < x || my < y || mx >= x + COLS * 19 || my >= y + ROWS * 19) return -1;
        int i = ((int) (my - y) / 19 + top) * COLS + (int) (mx - x) / 19;
        return i < shown.size() ? shown.get(i) : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        tidy.setMessage(Component.translatable(System.currentTimeMillis() - sure < 4000 ? "gui.deadhorizon.tidy_sure" : "gui.deadhorizon.tidy"));
        super.render(g, mx, my, partial);
        Ui.inset(g, x + 9, y + 49, COLS * 19 + 5, ROWS * 19 + 5);
        int hover = at(mx, my);
        for (int i = 0; i < ROWS * COLS && i + top * COLS < shown.size(); i++) {
            int k = shown.get(i + top * COLS), sx = x + 12 + i % COLS * 19, sy = y + 52 + i / COLS * 19;
            g.fill(sx, sy, sx + 18, sy + 18, k == hover ? 0xFF5A4A36 : 0xFF1E1A1A);
            ItemStack s = stock.items().get(k);
            g.renderItem(s, sx + 1, sy + 1);
            g.renderItemDecorations(font, s, sx + 1, sy + 1, "");
            int n = stock.counts().get(k);
            if (n > 1) {
                String t = n >= 10000 ? n / 1000 + "k" : n >= 1000 ? n / 100 / 10.0 + "k" : "" + n;
                g.pose().pushPose();
                g.pose().translate(0, 0, 250);
                Ui.small(g, font, Component.literal(t), sx + 18 - font.width(t) * 0.7F, sy + 12, 0.7F, 0xFFFFFFFF);
                g.pose().popPose();
            }
        }
        if (rows() > ROWS) {
            int bar = ROWS * 19, len = Math.max(12, bar * ROWS / rows());
            g.fill(x + W - 7, y + 52, x + W - 4, y + 52 + bar, 0xFF1A1618);
            g.fill(x + W - 7, y + 52 + (bar - len) * top / (rows() - ROWS), x + W - 4, y + 52 + (bar - len) * top / (rows() - ROWS) + len, 0xFFB08A4A);
        }
        if (shown.isEmpty()) g.drawCenteredString(font, Component.translatable(stock.items().isEmpty() ? "gui.deadhorizon.sorter_empty" : "gui.deadhorizon.sorter_none"), width / 2, y + 112, Ui.DIM);
        Ui.small(g, font, Component.translatable("gui.deadhorizon.sorter_help"), x + 12, y + H - 32, 0.8F, Ui.DIM);
        Ui.small(g, font, Component.translatable("gui.deadhorizon.sorter_chests", stock.chests()), x + 12, y + H - 20, 0.8F, Ui.AMBER);
        if (hover >= 0) g.renderTooltip(font, stock.items().get(hover), mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int k = at(mx, my);
        if (k >= 0 && button <= 1) {
            Net.toServer(new Net.Fetch(button == 1 ? 2 : hasShiftDown() ? 1 : 0, k));
            if (button == 1) onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double by) {
        top = Math.max(0, Math.min(Math.max(0, rows() - ROWS), top - (int) Math.signum(by)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft != null && !box.isFocused() && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
