package com.deadhorizon.client;

import com.deadhorizon.Blueprints;
import com.deadhorizon.ClientState;
import com.deadhorizon.Cost;
import com.deadhorizon.Net;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

/** Ten drawings, turning slowly, with what they cost. */
public class BookScreen extends Screen {
    private static final int W = 376, H = 226;
    private int sel;

    public BookScreen(int sel) {
        super(Component.translatable("item.deadhorizon.architect_book"));
        this.sel = sel;
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setScreen(new BookScreen(Blueprints.design(mc.player.getMainHandItem())));
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < Blueprints.IDS.length; i++) {
            final int n = i;
            Ui.FlatButton b = addRenderableWidget(new Ui.FlatButton(x + 8, y + 26 + i * 19, 112, 17, Component.translatable("plan.deadhorizon." + Blueprints.IDS[i]), Ui.BLUE, w -> {
                sel = n;
                children().forEach(c -> {
                    if (c instanceof Ui.FlatButton f && f.getX() == w.getX()) f.selected = f == w;
                });
            }));
            b.selected = i == sel;
        }
        addRenderableWidget(new Ui.FlatButton(x + 262, y + H - 28, 106, 20, Component.translatable("gui.deadhorizon.plan_take"), Ui.GREEN, b -> {
            Net.toServer(new Net.Key(100 + sel));
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.getMainHandItem().getOrCreateTag().putInt("Design", sel);
                minecraft.player.displayClientMessage(Component.translatable("msg.deadhorizon.plan_how"), true);
            }
            onClose();
        }));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        Ui.inset(g, x + 126, y + 26, 130, 130);
        g.enableScissor(x + 128, y + 28, x + 254, y + 154);
        model(g, x + 191, y + 100);
        g.disableScissor();
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        int ty = y + 161;
        for (var line : font.split(Component.translatable("plan.deadhorizon." + Blueprints.IDS[sel] + ".info"), (int) (130 / 0.8F))) {
            g.pose().pushPose();
            g.pose().translate(x + 126, ty, 0);
            g.pose().scale(0.8F, 0.8F, 1F);
            g.drawString(font, line, 0, 0, Ui.DIM);
            g.pose().popPose();
            ty += 8;
        }
        Net.State s = ClientState.current;
        int need = Blueprints.CORE[sel];
        boolean core = need <= 1 || s != null && s.coreLevel() >= need && s.hasCore();
        g.drawString(font, Component.translatable("gui.deadhorizon.plan_need"), x + 264, y + 28, Ui.TEXT);
        int cy = y + 42;
        if (minecraft != null && minecraft.player != null) for (Cost c : Blueprints.cost(sel, false)) {
            if (cy > y + H - 60) break;
            int have = Cost.have(minecraft.player, c.item());
            Ui.icon(g, new ItemStack(c.item()), x + 264, cy - 2, 12);
            g.drawString(font, font.plainSubstrByWidth(have + "/" + c.count() + " " + c.item().getDescription().getString(), 90), x + 279, cy, have >= c.count() ? 0xFF8BE08F : 0xFFF08A80);
            cy += 13;
        }
        if (need > 1) g.drawString(font, Component.translatable("gui.deadhorizon.need_core", need), x + 264, y + H - 52, core ? 0xFF8BE08F : 0xFFF08A80);
        Ui.small(g, font, Component.translatable("gui.deadhorizon.plan_helper"), x + 264, y + H - 39, 0.65F, Ui.DIM);
        g.pose().popPose();
        super.render(g, mx, my, partial);
    }

    private void model(GuiGraphics g, int cx, int cy) {
        Map<BlockPos, BlockState> m = Blueprints.of(sel, Direction.SOUTH);
        int x0 = 99, x1 = -99, z0 = 99, z1 = -99, y1 = 0;
        for (BlockPos p : m.keySet()) {
            x0 = Math.min(x0, p.getX());
            x1 = Math.max(x1, p.getX());
            z0 = Math.min(z0, p.getZ());
            z1 = Math.max(z1, p.getZ());
            y1 = Math.max(y1, p.getY());
        }
        float size = Math.max(Math.max(x1 - x0, z1 - z0) + 1, y1 + 1) * 1.45F, k = 122F / size;
        var pose = g.pose();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(cx, cy + y1 * k * 0.38F, 220);
        pose.scale(k, -k, k);
        pose.mulPose(Axis.XP.rotationDegrees(28));
        pose.mulPose(Axis.YP.rotationDegrees(System.currentTimeMillis() % 14400L / 40F));
        pose.translate(-(x0 + x1 + 1) / 2F, 0, -(z0 + z1 + 1) / 2F);
        Lighting.setupFor3DItems();
        var blocks = Minecraft.getInstance().getBlockRenderer();
        for (var e : m.entrySet()) {
            if (e.getValue().getRenderShape() == RenderShape.INVISIBLE || e.getValue().isAir()) continue;
            pose.pushPose();
            pose.translate(e.getKey().getX(), e.getKey().getY(), e.getKey().getZ());
            blocks.renderSingleBlock(e.getValue(), pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, net.minecraftforge.client.model.data.ModelData.EMPTY, null);
            pose.popPose();
        }
        buffers.endBatch();
        pose.popPose();
        Lighting.setupFor3DItems();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
