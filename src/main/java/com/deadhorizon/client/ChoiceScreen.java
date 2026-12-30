package com.deadhorizon.client;

import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Both players have to agree on what happens next. */
public class ChoiceScreen extends Screen {
    private static final int W = 300;
    private Net.Choice choice;

    public ChoiceScreen(Net.Choice choice) {
        super(Component.empty());
        this.choice = choice;
    }

    /** Called for every message; an empty question closes the screen. */
    public static void show(Net.Choice c) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (c.question().isEmpty()) {
            if (mc.screen instanceof ChoiceScreen) mc.setScreen(null);
        } else if (mc.screen instanceof ChoiceScreen s && s.choice.question().equals(c.question())) s.choice = c;
        else if (mc.screen == null || mc.screen instanceof ChoiceScreen || !(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)) mc.setScreen(new ChoiceScreen(c));
    }

    private boolean start() {
        return choice.question().equals("mode");
    }

    private int top() {
        return start() ? height / 2 - 50 : (int) (height * 0.3F);
    }

    @Override
    protected void init() {
        for (int i = 0; i < choice.options().size(); i++) {
            final int n = i;
            addRenderableWidget(new Ui.FlatButton((width - W) / 2 + 10, top() + 40 + i * 34, W - 20, 22, Component.literal(choice.options().get(i)), i == 0 ? Ui.TEAL : Ui.AMBER, b -> {
                Net.toServer(new Net.Key(50 + n));
                children().forEach(c -> {
                    if (c instanceof Ui.FlatButton f) f.selected = f == b;
                });
            }));
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (start()) renderBackground(g);
        int x = (width - W) / 2, y = top();
        Ui.panel(g, x, y, W, 48 + choice.options().size() * 34, Ui.AMBER);
        var rows = font.split(start() ? Component.translatable("gui.deadhorizon.story_mode") : Component.literal(choice.question()), W - 24);
        for (int i = 0; i < rows.size(); i++) g.drawCenteredString(font, rows.get(i), width / 2, y + 10 + i * 11, 0xFFFFE9BD);
        super.render(g, mx, my, partial);
        for (int i = 0; i < choice.options().size(); i++) {
            StringBuilder who = new StringBuilder();
            for (String v : choice.votes()) if (v.charAt(0) - '0' == i) who.append(who.length() == 0 ? "" : ", ").append(v.substring(1));
            if (who.length() > 0) Ui.small(g, font, Component.translatable("gui.deadhorizon.story_vote", who.toString()), x + 14, y + 63 + i * 34, 0.75F, Ui.GREEN);
        }
        boolean split = choice.votes().stream().map(v -> v.charAt(0)).distinct().count() > 1;
        if (split) Ui.small(g, font, Component.translatable("gui.deadhorizon.story_split"), x + 14, y + 40 + choice.options().size() * 34, 0.75F, Ui.RED);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
