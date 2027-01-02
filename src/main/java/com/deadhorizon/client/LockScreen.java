package com.deadhorizon.client;

import com.deadhorizon.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** A needle runs over the pins. Stop it on the green one, a few times. */
public class LockScreen extends Screen {
    private static final int W = 220, H = 104, LONG = 180;
    private final BlockPos at;
    private final int pins;
    private int done;
    private double from, size;
    private long start, flash;
    private boolean good;

    public LockScreen(BlockPos at, int pins) {
        super(Component.translatable("gui.deadhorizon.lock"));
        this.at = at;
        this.pins = pins;
        next();
    }

    private void next() {
        size = 0.20 - done * 0.03;
        from = 0.05 + Math.random() * (0.9 - size);
        start = System.currentTimeMillis();
    }

    private double needle() {
        double t = (System.currentTimeMillis() - start) / (1150.0 - done * 130) + 0.02;
        return 1 - Math.abs(1 - t % 2);
    }

    private void stop() {
        double n = needle();
        good = n >= from - 0.01 && n <= from + size + 0.01;
        flash = System.currentTimeMillis();
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(good ? SoundEvents.TRIPWIRE_CLICK_ON : SoundEvents.ITEM_BREAK, good ? 1.2F + done * 0.15F : 0.8F));
        if (!good) {
            Net.toServer(new Net.Lock(at, 0, false));
            done = 0;
            next();
            return;
        }
        if (++done >= pins) {
            Net.toServer(new Net.Lock(at, 0, true));
            onClose();
        } else next();
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        stop();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mod) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            stop();
            return true;
        }
        return super.keyPressed(key, scan, mod);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        int x = (width - W) / 2, y = height / 2 - H / 2;
        Ui.window(g, x, y, W, H, title);
        int bx = x + (W - LONG) / 2, by = y + 46;
        Ui.inset(g, bx - 3, by - 3, LONG + 6, 22);
        g.fill(bx + (int) (from * LONG), by, bx + (int) ((from + size) * LONG), by + 16, 0xFF4CC860);
        int n = bx + (int) (needle() * LONG);
        g.fill(n - 1, by - 5, n + 2, by + 21, 0xFFFFE8B0);
        for (int i = 0; i < pins; i++) g.fill(x + W / 2 - pins * 8 + i * 16, y + 28, x + W / 2 - pins * 8 + i * 16 + 11, y + 35, i < done ? 0xFF4CC860 : 0xFF3A3A40);
        if (System.currentTimeMillis() - flash < 160) g.fill(x, y, x + W, y + H, good ? 0x3040FF60 : 0x40FF2020);
        g.drawCenteredString(font, Component.translatable("gui.deadhorizon.lock_help"), width / 2, y + 80, Ui.DIM);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
