package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.CoreBlock;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Downed;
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
    private static final int W = 112;

    private Hud() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        Net.State s = ClientState.current;
        if (p == null || s == null || mc.options.hideGui) return;
        Font f = mc.font;
        if (GunFx.scoped()) scope(g, width, height);
        hitMarker(g, width, height);
        if (mc.options.renderDebug) return;

        int y = 8;
        boolean wave = s.phase() != 0;
        if (s.hasCore() && (wave || p.blockPosition().distSqr(s.core()) < 96 * 96)) {
            int max = CoreBlock.hp(s.coreLevel());
            float share = s.coreHp() / (float) max;
            Ui.panel(g, 8, y, W, 28, Ui.TEAL);
            Ui.icon(g, new ItemStack(DeadHorizon.CORE.get()), 11, y + 6, 16);
            g.drawString(f, Component.translatable("hud.deadhorizon.core", s.coreLevel()), 31, y + 5, Ui.TEXT);
            Ui.bar(g, 31, y + 16, W - 30, 3, share, Ui.health(share));
            Ui.small(g, f, Component.literal(s.coreHp() + "/" + max), 31, y + 21, 0.6F, Ui.DIM);
            y += 33;
        }
        if (!s.mate().isEmpty()) {
            float share = s.mateHp() / Math.max(1F, s.mateMax());
            boolean flash = s.mateDown() && blink(350);
            Ui.panel(g, 8, y, W, 28, flash ? Ui.RED : Ui.BLUE);
            g.fill(12, y + 7, 26, y + 21, s.mateDown() ? 0xFF7A2A26 : 0xFF2F5D84);
            g.fill(16, y + 9, 22, y + 14, Ui.TEXT);
            g.fill(14, y + 15, 24, y + 20, Ui.TEXT);
            g.drawString(f, f.plainSubstrByWidth(s.mate(), W - 32), 31, y + 5, Ui.TEXT);
            Ui.bar(g, 31, y + 16, W - 30, 3, share, Ui.health(share));
            Ui.small(g, f, s.mateDown() ? Component.translatable("hud.deadhorizon.mate_down") : Component.literal(s.mateDistance() >= 9999 ? "?" : s.mateDistance() + " m"), 31, y + 21, 0.6F, s.mateDown() ? Ui.RED : Ui.DIM);
        }

        int rx = width - W - 8;
        Ui.panel(g, rx, 8, W, 28, s.nextBoss() ? Ui.RED : Ui.AMBER);
        g.drawString(f, Component.translatable("hud.deadhorizon.day", s.day(), s.tier()), rx + 7, 13, Ui.TEXT);
        g.drawString(f, Component.translatable(s.nextBoss() ? "hud.deadhorizon.next_boss" : "hud.deadhorizon.next_wave", s.nextWaveDay()), rx + 7, 24, s.nextWaveDay() == s.day() ? Ui.AMBER : Ui.DIM);
        if (s.hasDrop()) {
            int d = (int) Math.hypot(s.dropX() - p.getX(), s.dropZ() - p.getZ());
            Ui.panel(g, rx, 41, W, 16, Ui.GREEN);
            g.drawString(f, Component.translatable("hud.deadhorizon.airdrop", d, arrow(p, s.dropX(), s.dropZ())), rx + 7, 45, 0xFFBDE8B4);
        }

        if (wave) {
            Component t = s.phase() == 1 ? Component.translatable("hud.deadhorizon.incoming") : Component.translatable("hud.deadhorizon.left", s.zombies());
            int w = Math.max(124, f.width(t) + 24), top = 34;
            Ui.panel(g, width / 2 - w / 2, top, w, 17, s.phase() == 1 && blink(300) ? Ui.AMBER : Ui.RED);
            g.drawCenteredString(f, t, width / 2, top + 5, 0xFFFFD9D2);
        }

        int by = height - 8;
        if (s.noise() > 0) {
            by -= 24;
            int c = s.noise() >= 800 ? Ui.RED : s.noise() >= 450 ? Ui.AMBER : Ui.GREEN;
            Ui.panel(g, 8, by, W, 24, s.noise() >= 800 && blink(300) ? Ui.RED : c);
            g.drawString(f, Component.translatable("hud.deadhorizon.noise", s.noise() / 10 + "%"), 15, by + 5, Ui.TEXT);
            for (int i = 0; i < 16; i++) {
                boolean on = i < s.noise() * 16 / 1000;
                int h = 2 + i / 4;
                g.fill(15 + i * 6, by + 20 - h, 19 + i * 6, by + 20, on ? i > 12 ? Ui.RED : i > 7 ? Ui.AMBER : Ui.GREEN : 0xFF2B3037);
            }
            by -= 5;
        }
        if (s.infection() > 0) {
            by -= 32;
            int stage = Infection.stage(s.infection());
            int toNext = stage == 1 ? s.infection() - 12000 : stage == 2 ? s.infection() - 4800 : s.infection();
            Ui.panel(g, 8, by, W, 32, Ui.RED);
            g.drawString(f, Component.translatable("hud.deadhorizon.infected", stage), 15, by + 5, 0xFFFF9A90);
            Ui.bar(g, 15, by + 16, W - 14, 3, s.infection() / (float) Infection.TOTAL, Ui.RED);
            g.drawString(f, s.pause() > 0 ? Component.translatable("hud.deadhorizon.paused", clock(s.pause())) : Component.literal(clock(toNext)), 15, by + 22, 0xFFE0E0E0);
        } else if (s.vaccine() > 0) {
            by -= 16;
            Ui.panel(g, 8, by, W, 16, Ui.BLUE);
            g.drawString(f, Component.translatable("hud.deadhorizon.vaccine", clock(s.vaccine())), 15, by + 4, Ui.TEXT);
        }

        ItemStack stack = p.getMainHandItem();
        if (stack.getItem() instanceof GunItem item) {
            int ammo = GunItem.ammo(stack), max = item.gun.magazine;
            int reserve = p.getAbilities().instabuild ? 999 : GunItem.count(p, item.gun.ammo.get());
            boolean reloading = p.getCooldowns().isOnCooldown(item);
            int x = width - W - 8, ay = height - 46;
            boolean low = ammo <= max / 5;
            Ui.panel(g, x, ay, W, 38, low ? Ui.RED : Ui.AMBER);
            Ui.small(g, f, Component.literal(f.plainSubstrByWidth(stack.getHoverName().getString(), (int) ((W - 14) / 0.75F))), x + 7, ay + 5, 0.75F, Ui.DIM);
            g.pose().pushPose();
            g.pose().translate(x + 7, ay + 14, 0);
            g.pose().scale(1.7F, 1.7F, 1F);
            g.drawString(f, reloading ? "--" : String.valueOf(ammo), 0, 0, low ? 0xFFFF8A7E : 0xFFFFFFFF);
            g.pose().popPose();
            int nx = x + 11 + (int) (f.width(reloading ? "--" : String.valueOf(ammo)) * 1.7F);
            g.drawString(f, "/ " + reserve, nx, ay + 19, Ui.DIM);
            Ui.icon(g, new ItemStack(item.gun.ammo.get()), x + W - 22, ay + 12, 16);
            float share = reloading ? 1F - p.getCooldowns().getCooldownPercent(item, partial) : ammo / (float) max;
            Ui.bar(g, x + 7, ay + 31, W - 14, 2, share, reloading ? Ui.BLUE : low ? Ui.RED : Ui.AMBER);
        }

        long since = System.currentTimeMillis() - ClientState.newsTime;
        if (!ClientState.news.isEmpty() && since < 4000) {
            Component t = Component.translatable("hud.deadhorizon.discovered", Component.translatable("poi.deadhorizon." + ClientState.news));
            int w = f.width(t) + 24, slide = since < 250 ? (int) (20 - since / 12.5) : 0;
            Ui.panel(g, width / 2 - w / 2, height / 4 - slide, w, 18, Ui.TEAL);
            g.drawCenteredString(f, t, width / 2, height / 4 + 5 - slide, 0xFFC8FFF6);
        }

        if (Infection.stage(s.infection()) == 3) g.fillGradient(0, height - height / 3, width, height, 0x00500000, 0x80500000);
        downed(g, f, s, width, height);
    }

    private static void downed(GuiGraphics g, Font f, Net.State s, int width, int height) {
        int cx = width / 2, cy = height / 2 + 26;
        if (s.downed() > 0) {
            g.fillGradient(0, 0, width, height / 2, 0xA0300000, 0x30300000);
            g.fillGradient(0, height / 2, width, height, 0x30300000, 0xB0300000);
            Ui.panel(g, cx - 90, cy, 180, 40, Ui.RED);
            g.drawCenteredString(f, Component.translatable("hud.deadhorizon.downed"), cx, cy + 6, 0xFFFF9088);
            g.drawCenteredString(f, s.revive() > 0 ? Component.translatable("hud.deadhorizon.reviving") : Component.translatable("hud.deadhorizon.downed2", s.downed() / 20), cx, cy + 17, Ui.TEXT);
            Ui.bar(g, cx - 80, cy + 31, 160, 3, s.revive() > 0 ? s.revive() / (float) Downed.REVIVE : s.downed() / (float) Downed.TIME, s.revive() > 0 ? Ui.GREEN : Ui.RED);
        } else if (s.mateDown() && s.mateDistance() < 4) {
            Ui.panel(g, cx - 105, cy, 210, 28, Ui.GREEN);
            g.drawCenteredString(f, Component.translatable(s.mateRevive() > 0 ? "hud.deadhorizon.revive_do" : "hud.deadhorizon.revive_hint"), cx, cy + 6, Ui.TEXT);
            Ui.bar(g, cx - 95, cy + 19, 190, 3, s.mateRevive() / (float) Downed.REVIVE, Ui.GREEN);
        }
    }

    private static void hitMarker(GuiGraphics g, int width, int height) {
        long t = System.currentTimeMillis() - ClientState.hitTime;
        if (t > 220) return;
        int c = ClientState.hitKill ? 0xFFFF4A3C : ClientState.hitHead ? 0xFFFFC94A : 0xFFFFFFFF;
        int cx = width / 2, cy = height / 2, from = 4 + (int) (t / 90), len = ClientState.hitKill ? 5 : 3;
        for (int i = from; i < from + len; i++) {
            g.fill(cx - i - 1, cy - i - 1, cx - i, cy - i, c);
            g.fill(cx + i, cy - i - 1, cx + i + 1, cy - i, c);
            g.fill(cx - i - 1, cy + i, cx - i, cy + i + 1, c);
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c);
        }
    }

    private static void scope(GuiGraphics g, int width, int height) {
        int r = height / 2 - 6, cx = width / 2, cy = height / 2;
        g.fill(0, 0, cx - r, height, 0xFF000000);
        g.fill(cx + r, 0, width, height, 0xFF000000);
        g.fill(cx - r, 0, cx + r, cy - r, 0xFF000000);
        g.fill(cx - r, cy + r, cx + r, height, 0xFF000000);
        for (int dy = -r; dy < r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - r, cy + dy, cx - half, cy + dy + 1, 0xFF000000);
            g.fill(cx + half, cy + dy, cx + r, cy + dy + 1, 0xFF000000);
        }
        g.fill(cx - r, cy, cx - 6, cy + 1, 0xD0101010);
        g.fill(cx + 7, cy, cx + r, cy + 1, 0xD0101010);
        g.fill(cx, cy - r, cx + 1, cy - 6, 0xD0101010);
        g.fill(cx, cy + 7, cx + 1, cy + r, 0xD0101010);
        for (int i = 1; i < 5; i++) g.fill(cx - 3, cy + i * r / 6, cx + 4, cy + i * r / 6 + 1, 0xC0101010);
        g.fill(cx, cy, cx + 1, cy + 1, 0xFFFF3020);
    }

    static String arrow(LocalPlayer p, int x, int z) {
        double a = Math.toDegrees(Math.atan2(z - p.getZ(), x - p.getX())) - 90 - p.getYRot();
        String[] s = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        return s[Math.floorMod((int) Math.round(a / 45), 8)];
    }

    private static boolean blink(int ms) {
        return System.currentTimeMillis() / ms % 2 == 0;
    }

    static String clock(int ticks) {
        int sec = Math.max(0, ticks / 20);
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }
}
