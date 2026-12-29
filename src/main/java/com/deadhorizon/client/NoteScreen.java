package com.deadhorizon.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A torn page from someone who was here before. */
public class NoteScreen extends Screen {
    private static final int W = 230;
    private final int id;

    public NoteScreen(int id) {
        super(Component.translatable("note.deadhorizon.title"));
        this.id = id;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        var lines = font.split(Component.translatable("note.deadhorizon." + id), W - 36);
        int h = 64 + lines.size() * 11, x = (width - W) / 2, y = (height - h) / 2;
        g.fill(x + 4, y + 5, x + W + 4, y + h + 5, 0x70000000);
        g.fillGradient(x, y, x + W, y + h, 0xFFE2D7B6, 0xFFC9B98E);
        for (int i = 0; i < W; i += 6) { // ragged lower edge
            int d = (i * 37 + id * 13) % 7;
            g.fill(x + i, y + h, x + i + 6, y + h + d, 0xFFC9B98E);
        }
        g.fill(x + 14, y + 26, x + W - 14, y + 27, 0x60503C22);
        g.drawString(font, title, x + 18, y + 13, 0xFF6E1F18, false);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 18, y + 34 + i * 11, 0xFF33291B, false);
        g.drawString(font, Component.translatable("note.deadhorizon.hint"), x + 18, y + h - 17, 0xFF7A6A48, false);
        g.fill(x + W - 46, y + h - 30, x + W - 26, y + h - 12, 0x30901818);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
