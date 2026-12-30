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
import net.minecraft.util.Mth;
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
        if (p == null || s == null || mc.options.hideGui || StoryHud.locked()) return;
        Font f = mc.font;
        Vitals.eyes(g, p, s, width, height);
        boolean home = com.deadhorizon.DeadHorizon.isOverworld(p.level());
        com.deadhorizon.GunType held = Scopes.held(p);
        if (GunFx.scoped() && held != null) Scopes.full(g, f, p, held, width, height);
        else if (ClientEvents.looking()) scope(g, width, height);
        else if (held != null && ClientEvents.aiming()) Scopes.small(g, held, width, height, GunFx.aim());
        hitMarker(g, width, height);
        Marks.draw(g, f, p, s, width, height);
        if (compassShown()) compass(g, f, p, s, width, partial);
        if (mc.options.renderDebug) return;

        int y = 8;
        boolean wave = s.phase() != 0;
        if (s.hasCore() && home && (wave || p.blockPosition().distSqr(s.core()) < 96 * 96)) {
            int max = CoreBlock.hp(s.coreLevel());
            float share = s.critical() > 0 ? s.critical() / 600F : s.coreHp() / (float) max;
            Ui.panel(g, 8, y, W, 28, s.critical() > 0 && blink(200) ? Ui.RED : Ui.TEAL);
            Ui.icon(g, new ItemStack(DeadHorizon.CORE.get()), 11, y + 6, 16);
            g.drawString(f, Component.translatable("hud.deadhorizon.core", s.coreLevel()), 31, y + 5, Ui.TEXT);
            Ui.bar(g, 31, y + 16, W - 30, 3, share, Ui.health(share));
            Ui.small(g, f, s.critical() > 0 ? Component.translatable("hud.deadhorizon.critical", s.critical() / 20) : Component.literal(s.coreHp() + "/" + max), 31, y + 21, 0.6F, s.critical() > 0 ? Ui.RED : Ui.DIM);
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

        int rx = width - W - 8, ry = 8;
        boolean good = false, bad = false; // vanilla draws effect icons in this corner
        for (var e : p.getActiveEffects()) if (e.showIcon()) if (e.getEffect().isBeneficial()) good = true; else bad = true;
        if (bad) ry = 56;
        else if (good) ry = 30;
        Ui.panel(g, rx, ry, W, 28, s.nextBoss() ? Ui.RED : Ui.AMBER);
        Net.Tale tale = ClientState.tale;
        g.drawString(f, Component.translatable("hud.deadhorizon.day", s.day(), s.tier()), rx + 7, ry + 5, Ui.TEXT);
        if (tale != null && tale.mode() == 2) g.drawString(f, f.plainSubstrByWidth(tale.done() ? "Hòa bình" : tale.chapter() + ". " + tale.title(), W - 12), rx + 7, ry + 16, Ui.AMBER);
        else g.drawString(f, Component.translatable(s.nextBoss() ? "hud.deadhorizon.next_boss" : "hud.deadhorizon.next_wave", s.nextWaveDay()), rx + 7, ry + 16, s.nextWaveDay() == s.day() ? Ui.AMBER : Ui.DIM);
        if (s.hasDrop() && home) {
            int d = (int) Math.hypot(s.dropX() - p.getX(), s.dropZ() - p.getZ());
            Ui.panel(g, rx, ry + 33, W, 16, Ui.GREEN);
            g.drawString(f, Component.translatable("hud.deadhorizon.airdrop", d, arrow(p, s.dropX(), s.dropZ())), rx + 7, ry + 37, 0xFFBDE8B4);
        }

        if (wave) { // on the right, clear of the boss bars
            Component t = s.phase() == 1 ? Component.translatable("hud.deadhorizon.incoming") : Component.translatable("hud.deadhorizon.left", s.zombies());
            int top = ry + (s.hasDrop() ? 54 : 33);
            if (s.round() > 0) {
                Ui.panel(g, rx, top, W, 38, s.boss() > 0 ? Ui.RED : Ui.AMBER);
                Ui.emblem(g, 3, rx + 5, top + 5, 13);
                g.drawString(f, "ROUND " + s.round(), rx + 22, top + 7, s.boss() > 0 ? 0xFFFF7A5A : 0xFFFFD9A8);
                g.drawString(f, String.valueOf(s.zombies()), rx + W - 8 - f.width(String.valueOf(s.zombies())), top + 7, 0xFFFFD9D2);
                Ui.emblem(g, 4, rx + 6, top + 20, 11);
                String dawn = clock(s.light());
                Ui.bar(g, rx + 22, top + 24, W - 60, 3, 1 - s.light() / 10000F, Ui.AMBER);
                g.drawString(f, dawn, rx + W - 8 - f.width(dawn), top + 22, Ui.DIM);
            } else {
            Ui.panel(g, rx, top, W, 17, s.phase() == 1 && blink(300) ? Ui.AMBER : Ui.RED);
            g.drawString(f, t, rx + 7, top + 5, 0xFFFFD9D2);
            }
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

        if (p.getVehicle() instanceof com.deadhorizon.Motorbike m) {
            float share = m.fuel() / (float) com.deadhorizon.Motorbike.TANK;
            int kmh = (int) (Math.hypot(m.getX() - m.xo, m.getZ() - m.zo) * 72), bx = width - W - 8, my = height - 80;
            Ui.panel(g, bx, my, W, 28, share < 0.15F ? Ui.RED : Ui.TEAL);
            Ui.icon(g, new ItemStack(DeadHorizon.FUEL.get()), bx + 4, my + 6, 16);
            g.drawString(f, kmh + " km/h", bx + 26, my + 6, Ui.TEXT);
            Ui.bar(g, bx + 26, my + 18, W - 34, 3, share, share < 0.15F ? Ui.RED : Ui.AMBER);
        }
        ItemStack stack = p.getMainHandItem();
        if (stack.getItem() instanceof GunItem item) {
            int ammo = GunItem.ammo(stack), max = com.deadhorizon.Ench.magazine(stack);
            int reserve = p.getAbilities().instabuild ? 999 : GunItem.count(p, item.gun.ammo.get()) * item.gun.perItem();
            boolean reloading = p.getCooldowns().isOnCooldown(item);
            int x = width - W - 8, ay = height - 46;
            boolean low = ammo <= max / 5;
            Ui.panel(g, x, ay, W, 38, low ? Ui.RED : Ui.AMBER);
            Ui.small(g, f, Component.literal(f.plainSubstrByWidth(stack.getHoverName().getString(), (int) ((W - 14) / 0.75F))), x + 7, ay + 5, 0.75F, 0xFF000000 | com.deadhorizon.Arms.COLORS[com.deadhorizon.Arms.rarity(stack)]);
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
        Ghost.hud(g, width, height);
        Vitals.round(g, f, width, height);
    }

    static boolean compassShown() {
        Minecraft mc = Minecraft.getInstance();
        return com.deadhorizon.Options.COMPASS.get() && ClientState.current != null && !mc.options.hideGui && !mc.options.renderDebug;
    }

    /** A strip with directions, the core, the friend, the airdrop and the side a wave comes from. */
    private static void compass(GuiGraphics g, Font f, LocalPlayer p, Net.State s, int width, float partial) {
        int half = Math.min(110, width / 2 - 130), cx = width / 2;
        if (half < 50) half = 50;
        float yaw = p.getViewYRot(partial);
        Ui.panel(g, cx - half - 6, 1, half * 2 + 12, 21, Ui.AMBER);
        String[] names = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};
        for (int d = 0; d < 360; d += 15) {
            int x = spot(d, yaw, half);
            if (x == -999) continue;
            if (d % 45 == 0) {
                boolean main = d % 90 == 0;
                Component t = Component.translatable("hud.deadhorizon.dir_" + names[d / 45]);
                Ui.small(g, f, t, cx + x - f.width(t) * (main ? 0.5F : 0.35F), main ? 8 : 9, main ? 1F : 0.7F, main ? d == 180 ? Ui.RED : Ui.TEXT : Ui.DIM);
            } else g.fill(cx + x, 15, cx + x + 1, 19, 0xFF6C747C);
        }
        if (s.waveDir() != -999 && com.deadhorizon.DeadHorizon.isOverworld(p.level())) { // the angle is measured from +x towards +z
            int x = spot(s.waveDir() - 90, yaw, half);
            boolean left = Mth.wrapDegrees(s.waveDir() - 90 - yaw) < 0;
            int at = cx + (x == -999 ? left ? -half + 4 : half - 5 : x);
            int c = blink(300) ? 0xFFFF5A4A : 0xFFB02A20;
            for (int i = 0; i < 6; i++) g.fill(at - 5 + i, 21 + i, at + 6 - i, 22 + i, c);
        }
        boolean home = com.deadhorizon.DeadHorizon.isOverworld(p.level());
        if (s.hasCore() && home) mark(g, p, s.core().getX() + 0.5, s.core().getZ() + 0.5, yaw, half, cx, Ui.TEAL);
        if (!s.mate().isEmpty() && s.mateDistance() < 9999) mark(g, p, s.mateX() + 0.5, s.mateZ() + 0.5, yaw, half, cx, s.mateDown() ? Ui.RED : Ui.BLUE);
        if (s.hasDrop() && home) mark(g, p, s.dropX() + 0.5, s.dropZ() + 0.5, yaw, half, cx, Ui.GREEN);
        if (ClientState.tale != null && ClientState.tale.marked() && home) mark(g, p, ClientState.tale.marker().x, ClientState.tale.marker().z, yaw, half, cx, Ui.AMBER);
        if (ClientState.goal != null) {
            mark(g, p, ClientState.goal.x(), ClientState.goal.z(), yaw, half, cx, 0xFFFF66D8);
            int far = (int) Math.hypot(ClientState.goal.x() - p.getX(), ClientState.goal.z() - p.getZ());
            Component t = Component.literal(arrow(p, ClientState.goal.x(), ClientState.goal.z()) + " ").append(ClientState.goal.name()).append(" " + far + "m");
            Ui.small(g, f, t, cx - f.width(t) * 0.375F, 24, 0.75F, 0xFFFF9CE6);
        }
        for (ClientState.Mark m : ClientState.marks) mark(g, p, m.ping().at().x, m.ping().at().z, yaw, half, cx, m.ping().kind() == 1 ? Ui.RED : Ui.AMBER);
        g.fill(cx, 4, cx + 1, 8, 0xFFFFFFFF);
    }

    private static int spot(double angle, float yaw, int half) {
        double d = Mth.wrapDegrees(angle - yaw);
        return Math.abs(d) > 75 ? -999 : (int) (d / 75 * (half - 6));
    }

    private static void mark(GuiGraphics g, LocalPlayer p, double x, double z, float yaw, int half, int cx, int color) {
        double a = Math.toDegrees(Math.atan2(z - p.getZ(), x - p.getX())) - 90, d = Mth.wrapDegrees(a - yaw);
        int at = cx + (int) (Math.max(-1, Math.min(1, d / 75)) * (half - 6));
        for (int i = 0; i < 4; i++) g.fill(at - i, 15 + i, at + i + 1, 16 + i, color);
        g.fill(at - 3, 19, at + 4, 20, color);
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
