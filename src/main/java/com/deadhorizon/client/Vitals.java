package com.deadhorizon.client;

import com.deadhorizon.BackpackItem;
import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Life, hunger and the belt of items, drawn in the style of the mod; blood on the eyes when it gets close. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Vitals {
    private static float shownHp = -1, slow = -1, blood;
    private static long last;

    private Vitals() {}

    private static boolean ours() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer() && mc.getCameraEntity() == mc.player;
    }

    @SubscribeEvent
    public static void replace(RenderGuiOverlayEvent.Pre e) {
        var id = e.getOverlay().id();
        Minecraft mc = Minecraft.getInstance();
        if (e.isCanceled() || mc.player == null || mc.player.isSpectator()) return;
        if (StoryHud.locked()) return;
        if (id.equals(VanillaGuiOverlay.HOTBAR.id())) {
            belt(e.getGuiGraphics(), mc, mc.player, e.getPartialTick());
            e.setCanceled(true);
        } else if (ours() && !(mc.player.getVehicle() instanceof net.minecraft.world.entity.LivingEntity) && (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id()) || id.equals(VanillaGuiOverlay.FOOD_LEVEL.id()) || id.equals(VanillaGuiOverlay.ARMOR_LEVEL.id()) || id.equals(VanillaGuiOverlay.EXPERIENCE_BAR.id()))) {
            if (id.equals(VanillaGuiOverlay.PLAYER_HEALTH.id())) {
                vitals(e.getGuiGraphics(), mc, mc.player);
                if (mc.gui instanceof ForgeGui f) { // air bubbles and the like stay above
                    f.leftHeight += 14;
                    f.rightHeight += 14;
                }
            }
            e.setCanceled(true);
        }
    }

    private static void belt(GuiGraphics g, Minecraft mc, LocalPlayer p, float partial) {
        int w = g.guiWidth(), h = g.guiHeight(), x0 = w / 2 - 91, y = h - 23;
        int sel = p.getInventory().selected;
        g.fill(x0 - 1, y - 1, x0 + 183, y + 22, 0x90000000);
        for (int i = 0; i < 9; i++) if (i != sel) slot(g, x0 + i * 20, y, false);
        slot(g, x0 + sel * 20, y, true);
        double t = System.currentTimeMillis() % 1000000L / 1000.0;
        float glow = 0.6F + 0.4F * (float) Math.sin(t * 3);
        g.fill(x0 + sel * 20 + 4, y - 1, x0 + sel * 20 + 18, y, (int) (glow * 220) << 24 | 0xFF8A2A);
        Ui.rune(g, sel * 5 + 2, x0 + sel * 20 + 8, y - 7, 6, 0xFFA04A, glow);
        for (int i = 0; i < 9; i++) item(g, mc.font, p, p.getInventory().items.get(i), x0 + i * 20 + 3, y + 3, partial);
        ItemStack off = p.getOffhandItem();
        if (!off.isEmpty()) {
            int ox = p.getMainArm() == HumanoidArm.RIGHT ? x0 - 26 : x0 + 9 * 20 + 6;
            slot(g, ox, y, false);
            item(g, mc.font, p, off, ox + 3, y + 3, partial);
        }
        float ready = p.getAttackStrengthScale(0F);
        if (ready < 1F) Ui.bar(g, w / 2 - 12, h / 2 + 12, 24, 1, ready, Ui.AMBER);
    }

    private static void slot(GuiGraphics g, int x, int y, boolean on) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(22 / 24F, 22 / 24F, 1F);
        Ui.slot(g, 0, 0, on);
        g.pose().popPose();
    }

    private static void item(GuiGraphics g, Font f, LocalPlayer p, ItemStack s, int x, int y, float partial) {
        if (s.isEmpty()) return;
        float pop = s.getPopTime() - partial;
        if (pop > 0) {
            float k = 1F + pop / 5F;
            g.pose().pushPose();
            g.pose().translate(x + 8, y + 12, 0);
            g.pose().scale(1F / k, (k + 1F) / 2F, 1F);
            g.pose().translate(-(x + 8), -(y + 12), 0);
        }
        g.renderItem(p, s, x, y, 1);
        if (pop > 0) g.pose().popPose();
        g.renderItemDecorations(f, s, x, y);
    }

    private static void vitals(GuiGraphics g, Minecraft mc, LocalPlayer p) {
        Font f = mc.font;
        int w = g.guiWidth(), y = g.guiHeight() - 41, lx = w / 2 - 91, rx = w / 2 + 12;
        long now = System.currentTimeMillis();
        float dt = Math.min(200, now - last) / 1000F;
        last = now;
        float hp = p.getHealth(), max = Math.max(1, p.getMaxHealth()), extra = p.getAbsorptionAmount();
        if (shownHp < 0 || slow < hp) slow = hp;
        shownHp = hp;
        slow = Math.max(hp, slow - dt * max * 0.35F);
        double beat = Math.max(0, Math.sin(now / 1000.0 * (hp < max * 0.35F ? 9 : 4)));
        float size = 13 + (float) beat * (hp < max * 0.35F ? 3 : 1);
        int red = p.hasEffect(MobEffects.POISON) ? 0xFF7FA02A : p.hasEffect(MobEffects.WITHER) ? 0xFF4A4048 : p.isFullyFrozen() ? 0xFF6FB8E0 : 0xFFC4141A;
        // life
        g.fill(lx + 13, y + 1, lx + 81, y + 10, 0xFF5A4F42);
        g.fill(lx + 14, y + 2, lx + 80, y + 9, 0xFF160808);
        g.fill(lx + 14, y + 2, lx + 14 + Math.round(66 * Math.min(1, slow / max)), y + 9, 0xFFE8C8A0);
        Ui.bar(g, lx + 14, y + 2, 66, 7, 0, red);
        g.fill(lx + 14, y + 2, lx + 14 + Math.round(66 * Math.min(1, slow / max)), y + 9, 0xFF7A3A2A);
        int fill = Math.round(66 * Math.min(1, hp / max));
        if (fill > 0) {
            g.fillGradient(lx + 14, y + 2, lx + 14 + fill, y + 9, Ui.bright(red, 1.25F), Ui.bright(red, 0.45F));
            for (int i = 0; i < fill; i++) { // the surface moves
                int up = (int) (1.2 + 1.2 * Math.sin(i * 0.35 + now / 260.0));
                g.fill(lx + 14 + i, y + 2, lx + 15 + i, y + 2 + up, 0x40FFFFFF);
            }
        }
        if (extra > 0) g.fill(lx + 14, y + 8, lx + 14 + Math.round(66 * Math.min(1, extra / max)), y + 9, 0xFFFFD24A);
        Ui.emblem(g, 0, lx + 7 - size / 2, y + 5.5F - size / 2, size);
        String n = (int) Math.ceil(hp) + (extra > 0 ? "+" + (int) Math.ceil(extra) : "") + "/" + (int) max;
        Ui.small(g, f, Component.literal(n), lx + 47 - f.width(n) * 0.375F, y + 3, 0.75F, 0xFFFFF0E0);
        // hunger
        int food = p.getFoodData().getFoodLevel();
        boolean ill = p.hasEffect(MobEffects.HUNGER);
        Ui.bar(g, rx, y + 2, 66, 7, food / 20F, ill ? 0xFF7A8A30 : 0xFFC07A2A);
        float sat = p.getFoodData().getSaturationLevel();
        if (sat > 0) g.fill(rx, y + 8, rx + Math.round(66 * Math.min(1, sat / 20F)), y + 9, 0xC0FFE08A);
        Ui.emblem(g, 1, rx + 67, y - 1 + (food <= 6 && now / 250 % 2 == 0 ? 1 : 0), 13);
        Ui.small(g, f, Component.literal(food + "/20"), rx + 33 - f.width(food + "/20") * 0.375F, y + 3, 0.75F, 0xFFFFF0E0);
        // armour between the two
        int armor = p.getArmorValue();
        if (armor > 0) {
            Ui.emblem(g, 2, w / 2F - 8, y - 3, 16);
            String a = String.valueOf(armor);
            Ui.small(g, f, Component.literal(a), w / 2F - f.width(a) * 0.35F, y + 2, 0.7F, 0xFFFFFFFF);
        }
        // experience is a thread of light under the bars
        int ey = y + 12;
        g.fill(lx, ey, lx + 182, ey + 2, 0xFF1A1412);
        int e = Math.round(182 * p.experienceProgress);
        if (e > 0) g.fillGradient(lx, ey, lx + e, ey + 2, 0xFF7FF0A0, 0xFF2A8A5A);
        if (p.experienceLevel > 0) {
            String l = String.valueOf(p.experienceLevel);
            int ly = armor > 0 ? y - 11 : y - 1;
            g.drawString(f, l, w / 2 - f.width(l) / 2, ly, 0xFF8CFFB0);
        }
    }

    /** Called from the overlay of the mod, under all panels. */
    static void eyes(GuiGraphics g, LocalPlayer p, Net.State s, int width, int height) {
        float hp = p.getHealth() / Math.max(1, p.getMaxHealth());
        float want = p.isCreative() ? 0 : hp < 0.45F ? (0.45F - hp) / 0.45F : 0;
        if (p.hurtTime > 0) want = Math.max(want, 0.35F * p.hurtTime / 10F);
        blood += (want - blood) * 0.08F;
        if (blood < 0.02F) return;
        float pulse = 0.88F + 0.12F * (float) Math.sin(System.currentTimeMillis() / 160.0);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        Ui.tint(0xFFFFFF, Math.min(1F, blood * pulse));
        g.pose().pushPose();
        float grow = 1.25F - 0.25F * Math.min(1, blood); // creeps in from the edge
        g.pose().translate(width / 2F, height / 2F, 0);
        g.pose().scale(grow, grow, 1F);
        g.pose().translate(-width / 2F, -height / 2F, 0);
        g.blit(Ui.BLOOD, 0, 0, width, height, 0F, 0F, 256, 256, 256, 256);
        g.pose().popPose();
        Ui.untint();
    }

    /** The number of the round, clawed into the dark. */
    static void round(GuiGraphics g, Font f, int width, int height) {
        Net.Round r = ClientState.round;
        long t = System.currentTimeMillis() - ClientState.roundTime;
        if (r == null || t > 5200) return;
        float in = Mth.clamp(t / 260F, 0, 1), out = Mth.clamp((5200 - t) / 1200F, 0, 1), a = Math.min(in, out);
        if (a < 0.03F) return;
        int cx = width / 2, cy = height / 3, alpha = (int) (a * 255) << 24;
        Ui.circle(g, cx, cy, 150 + t * 0.006F, t * 0.02F, r.boss() ? 0xFF1A0A : 0xFF6A1E, a * 0.4F);
        Ui.circle(g, cx, cy, 108, -t * 0.03F, 0xFF2A10, a * 0.25F);
        g.fillGradient(0, cy - 34, width, cy, 0, (int) (a * 130) << 24);
        g.fillGradient(0, cy, width, cy + 40, (int) (a * 130) << 24, 0);
        java.util.Random k = new java.util.Random(r.number() * 31L);
        int marks = 7 + (r.boss() ? 5 : 0);
        for (int i = 0; i < marks; i++) { // scratches, one after another
            float go = Mth.clamp((t - i * 45) / 130F, 0, 1);
            float x = cx - 96 + i * 192F / marks + k.nextInt(9), len = 40 + k.nextInt(26), lean = 9 + k.nextInt(10);
            for (int q = 0; q < len * go; q++) {
                int w = q < 5 || q > len - 6 ? 1 : 2;
                int px = (int) (x - lean * q / len), py = (int) (cy - len / 2 + q);
                g.fill(px, py, px + w, py + 1, (int) (a * 150) << 24 | (r.boss() ? 0xC01010 : 0x8A1414));
                if (w == 2) g.fill(px + w, py, px + w + 1, py + 1, (int) (a * 90) << 24);
            }
        }
        float shake = t < 420 ? (420 - t) / 420F * 5 : 0;
        String s = "ROUND " + r.number();
        g.pose().pushPose();
        g.pose().translate(cx + (float) Math.sin(t * 0.9) * shake, cy + (float) Math.cos(t * 1.3) * shake, 0);
        float z = 3.4F + (1 - in) * 2.5F;
        g.pose().scale(z, z, 1F);
        g.drawString(f, s, -f.width(s) / 2F + 0.5F, -3.5F, alpha | 0x3A0404, false);
        g.drawString(f, s, -f.width(s) / 2F, -4F, alpha | (r.boss() ? 0xFF2A1A : 0xE8D8C0), false);
        g.pose().popPose();
        Component sub = r.boss() ? Component.translatable("hud.deadhorizon.round_boss") : Component.translatable("hud.deadhorizon.round_count", r.zombies());
        g.drawCenteredString(f, sub, cx, cy + 22, alpha | (r.boss() ? 0xFF7A5A : 0xFFB48A));
    }

    static int bagColor(ItemStack s) {
        return s.getItem() instanceof BackpackItem b ? 0xFF000000 | b.tier.color : Ui.AMBER;
    }

    static void clear() {
        shownHp = slow = -1;
        blood = 0;
    }
}
