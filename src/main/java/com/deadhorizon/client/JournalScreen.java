package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.Net;
import com.deadhorizon.Signs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Key J: one page for each leader, filled in sign by sign. */
public class JournalScreen extends Screen {
    private static final int W = 380, H = 236;
    private String page;

    public JournalScreen() {
        super(Component.literal("Sổ Tay Điều Tra"));
        page = ClientState.track;
    }

    private Net.Page2 entry(String id) {
        for (Net.Page2 e : ClientState.book) if (e.id().equals(id)) return e;
        return null;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        List<String> ids = new ArrayList<>(Signs.ALL.keySet());
        if (page.isEmpty()) page = ClientState.book.isEmpty() ? ids.get(0) : ClientState.book.get(0).id();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            Net.Page2 e = entry(id);
            Ui.FlatButton b = new Ui.FlatButton(x + 8, y + 28 + i * 24, 96, 20, Component.literal(e == null ? "???" : e.found() == 0 ? "Chưa rõ" : e.found() < 3 ? Signs.ALL.get(id).code() : Signs.ALL.get(id).name()), e != null && e.dead() ? Ui.GREEN : Ui.RED, w -> {
                page = id;
                rebuildWidgets();
            });
            b.active = e != null;
            b.selected = id.equals(page);
            addRenderableWidget(b);
        }
        Net.Page2 e = entry(page);
        if (e != null && !e.dead()) {
            boolean on = page.equals(ClientState.track);
            int n = ids.indexOf(page);
            Ui.FlatButton b = new Ui.FlatButton(x + 8, y + H - 28, 96, 20, Component.literal(on ? "Đang theo dấu" : "Theo dấu con này"), Ui.TEAL, w -> {
                ClientState.track = page;
                Net.toServer(new Net.Key(60 + n));
                rebuildWidgets();
            });
            b.selected = on;
            addRenderableWidget(b);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2, px = x + 112, pw = W - 122;
        Ui.window(g, x, y, W, H, title);
        Net.Page2 e = entry(page);
        Signs.Leader b = Signs.ALL.get(page);
        if (e == null || b == null) {
            g.drawString(font, "Chưa có hồ sơ nào.", px, y + 40, Ui.DIM);
            super.render(g, mx, my, partial);
            return;
        }
        int percent = e.dead() ? 100 : e.found() >= 5 ? 100 : e.found() >= 3 ? 65 : e.found() >= 1 ? 30 : 0;
        String name = percent == 0 ? "Hồ sơ trống" : percent < 65 ? "Mã tạm: \"" + b.code() + "\"" : b.name();
        g.drawString(font, name, px, y + 28, e.dead() ? Ui.GREEN : 0xFFFFD27A);
        String state = e.dead() ? "ĐÃ HẠ" : percent + "%";
        g.drawString(font, state, x + W - 12 - font.width(state), y + 28, e.dead() ? Ui.GREEN : Ui.AMBER);
        Ui.bar(g, px, y + 40, pw, 3, percent / 100F, e.dead() ? Ui.GREEN : Ui.AMBER);
        int ry = y + 49;
        for (int i = 0; i < 5; i++) {
            Signs.Sign s = b.signs().get(i);
            boolean on = i < e.found();
            Ui.inset(g, px, ry, pw, 14);
            g.fill(px + 4, ry + 4, px + 10, ry + 10, on ? Ui.TEAL : 0xFF33393F);
            Ui.small(g, font, Component.literal(s.label() + (on ? ": " + s.title() : ": ?")), px + 15, ry + 4, 0.85F, on ? Ui.TEXT : 0xFF666E76);
            if (on && mx >= px && mx < px + pw && my >= ry && my < ry + 14) tip = s.text();
            ry += 16;
        }
        ry += 3;
        int[] marks = {30, 65, 100};
        for (int m : marks) {
            boolean on = percent >= m;
            Ui.small(g, font, Component.literal(m == 65 ? "65% Điểm yếu" : m == 30 ? "30% Bóng mờ" : "100% Hang ổ"), px, ry, 0.75F, on ? Ui.AMBER : 0xFF565E66);
            ry += 8;
            var rows = font.split(Component.literal(on ? b.notes().get(m) : "Cần thêm dấu hiệu."), (int) (pw / 0.75F));
            for (var r : rows) {
                g.pose().pushPose();
                g.pose().translate(px, ry, 0);
                g.pose().scale(0.75F, 0.75F, 1F);
                g.drawString(font, r, 0, 0, on ? 0xFFD8DCE0 : 0xFF50575E);
                g.pose().popPose();
                ry += 8;
            }
            ry += 3;
        }
        if (e.dead()) g.drawString(font, "Mẫu gen: " + b.gene(), x + 8, y + H - 22, Ui.GREEN);
        super.render(g, mx, my, partial);
        if (!tip.isEmpty()) g.renderTooltip(font, font.split(Component.literal(tip), 220), mx, my);
        tip = "";
    }

    private String tip = "";

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
