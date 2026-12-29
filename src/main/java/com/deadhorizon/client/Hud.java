package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.CoreBlock;
import com.deadhorizon.GunItem;
import com.deadhorizon.Infection;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

public final class Hud {
    private static final int GREEN = 0xFF4CAF50, AMBER = 0xFFF2B632, RED = 0xFFD84343, BLUE = 0xFF4A90D9;
    private static final int W = 104;

    private Hud() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        Net.State s = ClientState.current;
        if (p == null || s == null || mc.options.hideGui || mc.options.renderDebug) return;
        Font f = mc.font;

        int y = 8;
        boolean wave = s.phase() != 0;
        if (s.hasCore() && (wave || p.blockPosition().distSqr(s.core()) < 96 * 96)) {
            int max = CoreBlock.hp(s.coreLevel());
            float share = s.coreHp() / (float) max;
            panel(g, 8, y, W, 30, 0xFF606060);
            g.drawString(f, Component.translatable("hud.deadhorizon.core", s.coreLevel()), 13, y + 4, 0xFFFFFF);
            g.drawString(f, s.coreHp() + "/" + max, 13, y + 19, 0xB0B0B0);
            bar(g, 13, y + 14, W - 10, share, share > 0.5F ? GREEN : share > 0.25F ? AMBER : RED);
            y += 34;
        }
        if (!s.mate().isEmpty()) {
            float share = s.mateHp() / Math.max(1F, s.mateMax());
            panel(g, 8, y, W, 30, share < 0.3F ? RED : 0xFF606060);
            g.drawString(f, f.plainSubstrByWidth(s.mate(), W - 10), 13, y + 4, 0xFFFFFF);
            bar(g, 13, y + 14, W - 10, share, share > 0.5F ? GREEN : share > 0.25F ? AMBER : RED);
            g.drawString(f, s.mateDistance() >= 9999 ? "?" : s.mateDistance() + "m", 13, y + 19, 0xB0B0B0);
        }

        Component day = Component.translatable("hud.deadhorizon.day", s.day(), s.tier());
        Component next = Component.translatable(s.nextBoss() ? "hud.deadhorizon.next_boss" : "hud.deadhorizon.next_wave", s.nextWaveDay());
        panel(g, width - W - 8, 8, W, 26, 0xFF606060);
        g.drawString(f, day, width - W - 3, 12, 0xFFFFFF);
        g.drawString(f, next, width - W - 3, 22, s.nextWaveDay() == s.day() ? 0xF2B632 : 0xB0B0B0);

        if (wave) {
            Component t = s.phase() == 1 ? Component.translatable("hud.deadhorizon.incoming") : Component.translatable("hud.deadhorizon.left", s.zombies());
            int w = Math.max(110, f.width(t) + 16);
            int top = 34; // below vanilla boss bars
            panel(g, width / 2 - w / 2, top, w, 16, RED);
            g.drawCenteredString(f, t, width / 2, top + 4, 0xFFFFFF);
        }

        int by = height - 8;
        if (s.noise() > 0) {
            by -= 22;
            boolean blink = s.noise() >= 800 && (System.currentTimeMillis() / 300) % 2 == 0;
            panel(g, 8, by, W, 22, blink ? RED : 0xFF606060);
            g.drawString(f, Component.translatable("hud.deadhorizon.noise", s.noise()), 13, by + 4, 0xFFFFFF);
            bar(g, 13, by + 15, W - 10, s.noise() / 1000F, s.noise() >= 800 ? RED : AMBER);
            by -= 4;
        }
        if (s.infection() > 0) {
            by -= 32;
            int stage = Infection.stage(s.infection());
            int toNext = stage == 1 ? s.infection() - 12000 : stage == 2 ? s.infection() - 4800 : s.infection();
            panel(g, 8, by, W, 32, RED);
            g.drawString(f, Component.translatable("hud.deadhorizon.infected", stage), 13, by + 4, 0xFF8080);
            bar(g, 13, by + 14, W - 10, s.infection() / (float) Infection.TOTAL, RED);
            g.drawString(f, s.pause() > 0 ? Component.translatable("hud.deadhorizon.paused", clock(s.pause())) : Component.literal(clock(toNext)), 13, by + 20, 0xE0E0E0);
        } else if (s.vaccine() > 0) {
            by -= 16;
            panel(g, 8, by, W, 16, BLUE);
            g.drawString(f, Component.translatable("hud.deadhorizon.vaccine", clock(s.vaccine())), 13, by + 4, 0xFFFFFF);
        }

        ItemStack stack = p.getMainHandItem();
        if (stack.getItem() instanceof GunItem item) {
            int ammo = GunItem.ammo(stack);
            int reserve = p.getAbilities().instabuild ? 999 : GunItem.count(p, item.gun.ammo.get());
            boolean reloading = p.getCooldowns().isOnCooldown(item);
            int x = width - W - 8, ay = height - 42;
            panel(g, x, ay, W, 34, ammo <= item.gun.magazine / 5 ? AMBER : 0xFF606060);
            g.drawString(f, reloading ? Component.translatable("hud.deadhorizon.reloading") : Component.literal(ammo + " / " + reserve), x + 5, ay + 4, 0xFFFFFF);
            g.drawString(f, f.plainSubstrByWidth(stack.getHoverName().getString(), W - 10), x + 5, ay + 14, 0xE0E0E0);
            g.drawString(f, f.plainSubstrByWidth(item.gun.ammo.get().getDescription().getString(), W - 10), x + 5, ay + 24, 0xA0A0A0);
        }

        // edges turn red when the infection is close to the end
        if (Infection.stage(s.infection()) == 3) g.fillGradient(0, height - height / 4, width, height, 0x00500000, 0x70500000);
    }

    static String clock(int ticks) {
        int sec = Math.max(0, ticks / 20);
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h, int border) {
        g.fill(x, y, x + w, y + h, 0xBF17191C);
        g.renderOutline(x, y, w, h, border);
    }

    static void bar(GuiGraphics g, int x, int y, int w, float share, int color) {
        g.fill(x, y, x + w, y + 3, 0xFF3A3D42);
        g.fill(x, y, x + Math.round(w * Math.max(0F, Math.min(1F, share))), y + 3, color);
    }
}
