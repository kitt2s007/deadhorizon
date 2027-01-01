package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Points in the world drawn on the screen: marks set with V and the friend's position. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Marks {
    private static final Matrix4f VIEW = new Matrix4f();
    private static Vec3 eye = Vec3.ZERO;

    private Marks() {}

    @SubscribeEvent
    public static void remember(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        VIEW.set(e.getProjectionMatrix()).mul(e.getPoseStack().last().pose());
        eye = e.getCamera().getPosition();
    }

    static void draw(GuiGraphics g, Font f, LocalPlayer p, Net.State s, int width, int height) {
        long now = System.currentTimeMillis();
        ClientState.marks.removeIf(m -> now - m.time() > 12000);
        for (ClientState.Mark m : ClientState.marks) {
            int color = m.ping().kind() == 1 ? Ui.RED : m.ping().kind() == 2 ? Ui.GREEN : Ui.AMBER;
            Component t = Component.translatable("hud.deadhorizon.ping" + m.ping().kind()).append(" " + (int) m.ping().at().distanceTo(p.position()) + "m");
            point(g, f, m.ping().at(), color, t, width, height);
        }
        if (ClientState.glow != null) {
            if (now - ClientState.glowTime > 20000) ClientState.glow = null;
            else for (net.minecraft.core.BlockPos q : ClientState.glow.at()) point(g, f, Vec3.atCenterOf(q).add(0, 0.5, 0), Ui.GREEN, Component.literal("").append(ClientState.glow.name()).append(" " + (int) Math.sqrt(q.distToCenterSqr(p.position())) + "m"), width, height);
        }
        ClientState.Goal goal = ClientState.goal;
        if (goal != null) {
            double far = Math.hypot(goal.x() - p.getX(), goal.z() - p.getZ());
            if (far < 14) { // there already
                ClientState.goal = null;
                p.displayClientMessage(Component.translatable("msg.deadhorizon.arrived", goal.name()), true);
            } else {
                // far places are drawn on a ring around the player, so they never fall outside the view distance
                double k = Math.min(1, 90 / far);
                point(g, f, new Vec3(p.getX() + (goal.x() - p.getX()) * k, p.getEyeY() + 2, p.getZ() + (goal.z() - p.getZ()) * k), 0xFFFF66D8, Component.literal("").append(goal.name()).append(" " + (int) far + "m"), width, height);
            }
        }
        if (s.mate().isEmpty() || s.mateDistance() >= 9999) return;
        Player mate = null;
        for (Player o : Minecraft.getInstance().level.players()) if (o != p && !o.isSpectator()) mate = o;
        if (mate != null && (s.mateDown() || s.mateDistance() > 16))
            point(g, f, mate.getEyePosition().add(0, 0.8, 0), s.mateDown() ? Ui.RED : Ui.BLUE, Component.literal(s.mate() + " " + s.mateDistance() + "m"), width, height);
    }

    /** Screen position of a point in the world, null behind the camera. */
    static float[] project(Vec3 at, int width, int height) {
        Vector4f v = new Vector4f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z), 1F).mul(VIEW);
        return v.w <= 0.05F ? null : new float[]{(v.x / v.w * 0.5F + 0.5F) * width, (0.5F - v.y / v.w * 0.5F) * height};
    }

    static void point(GuiGraphics g, Font f, Vec3 at, int color, Component text, int width, int height) {
        float[] q = project(at, width, height);
        if (q == null) return;
        int x = (int) q[0], y = (int) q[1];
        if (x < -20 || y < -20 || x > width + 20 || y > height + 20) return;
        for (int i = 0; i < 5; i++) g.fill(x - 4 + i, y - 4 + i, x + 5 - i, y - 3 + i, color);
        Ui.small(g, f, text, x - f.width(text) * 0.35F, y - 12, 0.7F, color);
    }
}
