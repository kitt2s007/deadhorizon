package com.deadhorizon.client;

import com.deadhorizon.GunItem;
import com.deadhorizon.GunType;
import com.deadhorizon.HordeZombie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.HitResult;

/** Each gun looks through its own glass. */
final class Scopes {
    private Scopes() {}

    /** Glass that covers the screen. */
    static void full(GuiGraphics g, Font f, LocalPlayer p, GunType gun, int width, int height) {
        int cx = width / 2, cy = height / 2, r = height / 2 - (gun.sight() == 3 ? 26 : 6);
        switch (gun.sight()) {
            case 3 -> { // marksman: wide rim, lit chevron
                tube(g, cx, cy, r, width, height, 0xFF14181C, 7);
                for (int i = 0; i < 6; i++) {
                    g.fill(cx - i, cy + i, cx - i + 1, cy + i + 2, 0xFFFF4030);
                    g.fill(cx + i, cy + i, cx + i + 1, cy + i + 2, 0xFFFF4030);
                }
                g.fill(cx, cy + 10, cx + 1, cy + r - 8, 0xC0101010);
                for (int i = 1; i < 4; i++) g.fill(cx - 7 + i, cy + 10 + i * 12, cx + 8 - i, cy + 11 + i * 12, 0xD0101010);
                g.fill(cx - r + 6, cy, cx - 34, cy + 2, 0xD0101010);
                g.fill(cx + 34, cy, cx + r - 6, cy + 2, 0xD0101010);
            }
            case 5 -> thermal(g, f, p, cx, cy, r, width, height);
            case 6 -> { // void: turning rings of light
                g.fillGradient(cx - r, cy - r, cx + r, cy + r, 0x301A0838, 0x50200A48);
                tube(g, cx, cy, r, width, height, 0xFF0A0612, 3);
                double t = System.currentTimeMillis() / 700.0;
                for (int k = 0; k < 3; k++) for (int i = 0; i < 90; i++) {
                    if ((i + k * 5) % 15 < 4) continue;
                    double a = t * (k % 2 == 0 ? 1 : -1.4) + i * Math.PI / 45, q = r * (0.22 + k * 0.24);
                    int x = cx + (int) (Math.cos(a) * q), y = cy + (int) (Math.sin(a) * q);
                    g.fill(x, y, x + 1, y + 1, k == 0 ? 0xFFF0C8FF : 0xB0B070FF);
                }
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
                for (int i = 6; i < 14; i++) {
                    g.fill(cx - i, cy, cx - i + 1, cy + 1, 0xFFD890FF);
                    g.fill(cx + i, cy, cx + i + 1, cy + 1, 0xFFD890FF);
                }
            }
            default -> { // sniper: fine cross with mil dots
                tube(g, cx, cy, r, width, height, 0xFF000000, 4);
                g.fill(cx - r, cy, cx - 6, cy + 1, 0xD0101010);
                g.fill(cx + 7, cy, cx + r, cy + 1, 0xD0101010);
                g.fill(cx, cy - r, cx + 1, cy - 6, 0xD0101010);
                g.fill(cx, cy + 7, cx + 1, cy + r, 0xD0101010);
                g.fill(cx - r, cy - 1, cx - r / 2, cy + 2, 0xE0101010);
                g.fill(cx + r / 2, cy - 1, cx + r, cy + 2, 0xE0101010);
                for (int i = 1; i < 6; i++) for (int s = -1; s < 2; s += 2) {
                    g.fill(cx + s * i * r / 12 - 1, cy - 1, cx + s * i * r / 12 + 1, cy + 2, 0xE0101010);
                    if (s > 0) g.fill(cx - 3 - i / 2, cy + i * r / 10, cx + 4 + i / 2, cy + i * r / 10 + 1, 0xE0101010);
                }
                g.fill(cx, cy, cx + 1, cy + 1, 0xFFFF3020);
            }
        }
        HitResult h = p.pick(200, 1F, false);
        int far = (int) h.getLocation().distanceTo(p.getEyePosition());
        Ui.small(g, f, Component.literal((far >= 199 ? "---" : String.valueOf(far)) + " m   x" + Math.round(1 / gun.zoom())), cx + r / 3F, cy + r / 2F, 0.75F, gun.sight() == 5 ? 0xFFFFC060 : gun.sight() == 6 ? 0xFFD8A8FF : 0xFFFF6050);
    }

    /** Warm bodies glow orange on a cold picture. */
    private static void thermal(GuiGraphics g, Font f, LocalPlayer p, int cx, int cy, int r, int width, int height) {
        g.fill(cx - r, cy - r, cx + r, cy + r, 0x70081A2A);
        for (int y = cy - r; y < cy + r; y += 3) g.fill(cx - r, y, cx + r, y + 1, 0x18000000);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) for (HordeZombie z : mc.level.getEntitiesOfClass(HordeZombie.class, p.getBoundingBox().inflate(120), HordeZombie::isAlive)) {
            float[] lo = Marks.project(z.position(), width, height), hi = Marks.project(z.position().add(0, z.getBbHeight(), 0), width, height);
            if (lo == null || hi == null) continue;
            int h = (int) Math.max(4, lo[1] - hi[1]), w = Math.max(2, (int) (h * z.getBbWidth() / z.getBbHeight() * 0.6F)), x = (int) lo[0], top = (int) hi[1];
            if (x < cx - r || x > cx + r || top > cy + r || lo[1] < cy - r) continue;
            boolean seen = p.hasLineOfSight(z);
            g.fillGradient(x - w / 2, top, x + w / 2 + 1, top + h, seen ? 0xA0FFE070 : 0x40FF8030, seen ? 0xA0FF5010 : 0x30C03010);
        }
        tube(g, cx, cy, r, width, height, 0xFF0A0C0E, 5);
        int c = 0xFF60F0B0;
        for (int s = -1; s < 2; s += 2) {
            g.fill(cx + s * 22, cy - 14, cx + s * 22 + 1, cy + 15, c);
            for (int k = -1; k < 2; k += 2) g.fill(Math.min(cx + s * 22, cx + s * 16), cy + k * 14, Math.max(cx + s * 22, cx + s * 16) + 1, cy + k * 14 + 1, c);
            g.fill(cx + s * 5 - (s < 0 ? 5 : 0), cy, cx + s * 5 + (s > 0 ? 6 : 1), cy + 1, c);
        }
        g.fill(cx, cy, cx + 1, cy + 1, 0xFFFFFFFF);
        if (System.currentTimeMillis() / 500 % 2 == 0) g.fill(cx - r / 2, cy - r / 2, cx - r / 2 + 3, cy - r / 2 + 3, 0xFFFF3020);
        Ui.small(g, f, Component.literal("THERMAL"), cx - r / 2F + 6, cy - r / 2F - 1, 0.6F, c);
    }

    private static void tube(GuiGraphics g, int cx, int cy, int r, int width, int height, int color, int rim) {
        g.fill(0, 0, cx - r, height, 0xFF000000);
        g.fill(cx + r, 0, width, height, 0xFF000000);
        g.fill(cx - r, 0, cx + r, cy - r, 0xFF000000);
        g.fill(cx - r, cy + r, cx + r, height, 0xFF000000);
        for (int dy = -r; dy < r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy), in = Math.abs(dy) >= r - rim ? 0 : (int) Math.sqrt((r - rim) * (r - rim) - dy * dy);
            g.fill(cx - r, cy + dy, cx - half, cy + dy + 1, 0xFF000000);
            g.fill(cx + half, cy + dy, cx + r, cy + dy + 1, 0xFF000000);
            g.fill(cx - half, cy + dy, cx - in, cy + dy + 1, color);
            g.fill(cx + in, cy + dy, cx + half, cy + dy + 1, color);
        }
    }

    /** Small reticles that float over the gun's own sight. */
    static void small(GuiGraphics g, GunType gun, int width, int height, float aim) {
        if (aim < 0.7F) return;
        int cx = width / 2, cy = height / 2, a = (int) (Mth.clamp((aim - 0.7F) / 0.3F, 0F, 1F) * 255) << 24;
        switch (gun.sight()) {
            case 1 -> {
                int c = gun == GunType.K45 ? 0x50FF70 : 0xFF3828;
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, a >>> 1 & 0x7F000000 | c);
                g.fill(cx, cy, cx + 1, cy + 1, a | 0xFFFFFF & (c | 0x808080));
                if (gun == GunType.MG7) for (int i = 5; i < 9; i++) {
                    g.fill(cx - i, cy, cx - i + 1, cy + 1, a | c);
                    g.fill(cx + i, cy, cx + i + 1, cy + 1, a | c);
                }
            }
            case 2 -> {
                int c = gun == GunType.ARC ? 0x5FD8FF : gun == GunType.BREAKER ? 0xFFB040 : gun == GunType.N7 ? 0xFF5038 : 0x60FF90, r = gun == GunType.BREAKER ? 17 : 10;
                for (int i = 0; i < 60; i++) {
                    if (gun != GunType.BREAKER && i % 15 < 2) continue;
                    double t = i * Math.PI / 30;
                    int x = cx + (int) Math.round(Math.cos(t) * r), y = cy + (int) Math.round(Math.sin(t) * r);
                    g.fill(x, y, x + 1, y + 1, a | c);
                }
                g.fill(cx, cy, cx + 1, cy + 1, a | 0xFFFFFF);
                if (gun == GunType.N7) for (int i = 1; i < 6; i++) {
                    g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, a | c);
                    g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, a | c);
                }
            }
            case 7 -> {
                for (int i = 0; i < 5; i++) {
                    int w = 11 - i * 2;
                    g.fill(cx - w, cy + i * 9, cx + w + 1, cy + i * 9 + 1, a | 0xFFC040);
                }
                g.fill(cx, cy - 6, cx + 1, cy + 40, a | 0xFFC040);
            }
            default -> {
                if (gun == GunType.R44) for (int s = -1; s < 2; s += 2) g.fill(cx + s * 6, cy, cx + s * 6 + (s > 0 ? 4 : 1), cy + 1, a | 0xFFD070);
            }
        }
    }

    static GunType held(LocalPlayer p) {
        return p.getMainHandItem().getItem() instanceof GunItem i ? i.gun : null;
    }
}
