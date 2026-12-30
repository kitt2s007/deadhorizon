package com.deadhorizon.client;

import com.deadhorizon.Blueprints;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;

/** Shows the building where it would stand while the book is in the hand. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Ghost {
    private static int design = -1;
    private static Direction look;
    private static Map<BlockPos, BlockState> blocks = Map.of();
    private static List<Cost> cost = List.of();
    private static BlockPos at;
    private static boolean enough;
    private static int blocked, checked;

    private Ghost() {}

    /** Thins out the colour of whatever is drawn through it. */
    private record Thin(VertexConsumer to, float r, float g, float b, float a) implements VertexConsumer {
        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            to.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int cr, int cg, int cb, int ca) {
            to.color((int) (cr * r), (int) (cg * g), (int) (cb * b), (int) (ca * a));
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            to.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            to.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            to.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            to.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            to.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            to.defaultColor(r, g, b, a);
        }

        @Override
        public void unsetDefaultColor() {
            to.unsetDefaultColor();
        }
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        at = null;
        if (mc.player == null || mc.level == null || !(mc.player.getMainHandItem().getItem() instanceof Blueprints.Book) || mc.options.hideGui) return;
        if (!(mc.hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return;
        int n = Blueprints.design(mc.player.getMainHandItem());
        Direction d = mc.player.getDirection();
        if (n != design || d != look) {
            design = n;
            look = d;
            blocks = Blueprints.of(n, d);
            cost = Blueprints.cost(n, false);
            checked = 0;
        }
        at = Blueprints.origin(mc.level, h.getBlockPos(), h.getDirection());
        if (--checked <= 0) {
            checked = 8;
            enough = true;
            for (Cost c : cost) enough &= mc.player.getAbilities().instabuild || Cost.have(mc.player, c.item()) >= c.count();
            blocked = 0;
            for (var b : blocks.entrySet()) if (!b.getValue().isAir() && !Blueprints.free(mc.level, at.offset(b.getKey()), b.getKey().getY() < 0)) blocked++;
        }
        boolean ok = blocked <= blocks.size() / 14;
        PoseStack pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        float pulse = 0.5F + 0.12F * (float) Math.sin(System.currentTimeMillis() / 260.0);
        VertexConsumer thin = new Thin(buffers.getBuffer(Sheets.translucentCullBlockSheet()), ok ? enough ? 0.75F : 1F : 1F, ok ? enough ? 1F : 0.85F : 0.4F, ok ? enough ? 1F : 0.5F : 0.35F, pulse);
        pose.pushPose();
        pose.translate(at.getX() - cam.x, at.getY() - cam.y, at.getZ() - cam.z);
        int x0 = 99, y0 = 99, z0 = 99, x1 = -99, y1 = -99, z1 = -99;
        for (var b : blocks.entrySet()) {
            BlockPos q = b.getKey();
            x0 = Math.min(x0, q.getX());
            y0 = Math.min(y0, q.getY());
            z0 = Math.min(z0, q.getZ());
            x1 = Math.max(x1, q.getX());
            y1 = Math.max(y1, q.getY());
            z1 = Math.max(z1, q.getZ());
            if (b.getValue().isAir() || b.getValue().getRenderShape() != RenderShape.MODEL) continue;
            pose.pushPose();
            pose.translate(q.getX() + 0.002, q.getY() + 0.002, q.getZ() + 0.002);
            pose.scale(0.996F, 0.996F, 0.996F);
            mc.getBlockRenderer().renderSingleBlock(b.getValue(), pose, type -> thin, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        buffers.endBatch(Sheets.translucentCullBlockSheet());
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), x0, y0, z0, x1 + 1, y1 + 1, z1 + 1, ok ? 0.4F : 1F, ok ? enough ? 1F : 0.8F : 0.25F, ok && enough ? 0.8F : 0.2F, 0.8F);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    static void hud(GuiGraphics g, int width, int height) {
        if (at == null || design < 0) return;
        var f = Minecraft.getInstance().font;
        boolean ok = blocked <= blocks.size() / 14;
        Component t = Component.translatable(!ok ? "hud.deadhorizon.plan_blocked" : enough ? "hud.deadhorizon.plan_ready" : "hud.deadhorizon.plan_missing");
        int w = f.width(t) + 20;
        Ui.panel(g, width / 2 - w / 2, height / 2 + 24, w, 18, ok && enough ? Ui.GREEN : Ui.RED);
        g.drawCenteredString(f, t, width / 2, height / 2 + 29, Ui.TEXT);
        if (!ok || enough) return;
        int i = 0;
        for (Cost c : cost) {
            int have = Cost.have(Minecraft.getInstance().player, c.item());
            if (have >= c.count() || i > 4) continue;
            Component l = Component.literal(have + "/" + c.count() + " ").append(c.item().getDescription());
            g.drawCenteredString(f, l, width / 2, height / 2 + 46 + i++ * 10, 0xFFF08A80);
        }
    }
}
