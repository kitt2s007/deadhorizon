package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Light drawn for a moment: bullet trails and the way a body goes when a special gun ends it. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Fx {
    private record Line(Vec3 a, Vec3 b, int color, float width, long born) {}

    private record Pop(Vec3 at, int style, int color, float size, long born, float turn) {}

    private static final List<Line> LINES = new ArrayList<>();
    private static final List<Pop> POPS = new ArrayList<>();

    private Fx() {}

    public static void beam(Net.Beam m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 from = m.from();
        var who = m.shooter() < 0 ? null : mc.level.getEntity(m.shooter());
        if (who != null) { // start at the muzzle instead of between the eyes
            boolean me = who == mc.player && mc.options.getCameraType().isFirstPerson();
            Vec3 look = who.getLookAngle(), side = Vec3.directionFromRotation(0, who.getYRot() + 90);
            if (who instanceof net.minecraft.world.entity.player.Player || who instanceof com.deadhorizon.Survivor)
                from = me ? ClientEvents.aiming() ? from.add(look.scale(1.1)).add(0, -0.13, 0) : from.add(look.scale(1.05)).add(side.scale(0.30)).add(0, -0.22, 0) : from.add(look.scale(0.9)).add(side.scale(0.28)).add(0, -0.3, 0);
        }
        long now = System.currentTimeMillis();
        for (Vec3 e : m.ends()) if (LINES.size() < 160) LINES.add(new Line(from, e, m.color(), m.width(), now));
    }

    public static void burst(Net.Burst m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || POPS.size() > 40) return;
        POPS.add(new Pop(m.at(), m.style(), m.color(), m.size(), System.currentTimeMillis(), mc.level.random.nextFloat() * Mth.TWO_PI));
        ParticleOptions p = switch (m.style()) {
            case 1 -> ParticleTypes.WITCH;
            case 2 -> ParticleTypes.FLAME;
            case 3 -> ParticleTypes.ELECTRIC_SPARK;
            case 4 -> ParticleTypes.SNOWFLAKE;
            case 5 -> ParticleTypes.SMALL_FLAME;
            default -> null;
        };
        if (p == null) return;
        var r = mc.level.random;
        for (int i = 0; i < 26; i++) {
            Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.7, r.nextGaussian()).normalize();
            if (m.style() == 5) mc.level.addParticle(p, m.at().x + d.x * 2.2 * m.size(), m.at().y + d.y * 1.4 * m.size(), m.at().z + d.z * 2.2 * m.size(), -d.x * 0.16, -d.y * 0.10, -d.z * 0.16); // falls inwards
            else mc.level.addParticle(p, m.at().x, m.at().y, m.at().z, d.x * 0.22, d.y * 0.2 + 0.05, d.z * 0.22);
        }
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || LINES.isEmpty() && POPS.isEmpty()) return;
        long now = System.currentTimeMillis();
        LINES.removeIf(l -> now - l.born > 130);
        POPS.removeIf(p -> now - p.born > 620);
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();
        for (Line l : LINES) {
            float t = (now - l.born) / 130F, fade = 1F - t;
            Vec3 a = l.a.subtract(cam), b = l.b.subtract(cam);
            // the tail catches up with the tip
            a = a.lerp(b, t * 0.6);
            ribbon(out, m, a, b, l.width * 3.2F * (0.6F + fade * 0.4F), l.color, 0.22F * fade);
            ribbon(out, m, a, b, l.width, white(l.color), 0.95F * fade);
        }
        for (Pop p : POPS) pop(out, m, p, p.at.subtract(cam), (now - p.born) / 620F);
        buffers.endBatch(RenderType.lightning());
    }

    private static int white(int c) {
        return ((c >> 16 & 255) + 255) / 2 << 16 | ((c >> 8 & 255) + 255) / 2 << 8 | ((c & 255) + 255) / 2;
    }

    private static void ribbon(VertexConsumer out, Matrix4f m, Vec3 a, Vec3 b, float w, int color, float alpha) {
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(a.add(b).scale(0.5)).normalize().scale(w);
        quad(out, m, a.add(side), b.add(side), b.subtract(side), a.subtract(side), color, alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, float alpha) {
        int r = color >> 16 & 255, g = color >> 8 & 255, bl = color & 255, al = (int) (Mth.clamp(alpha, 0F, 1F) * 255);
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 4; i++) {
            Vec3 v = switch (pass == 0 ? i : 3 - i) {
                case 0 -> a;
                case 1 -> b;
                case 2 -> c;
                default -> d;
            };
            out.vertex(m, (float) v.x, (float) v.y, (float) v.z).color(r, g, bl, al).endVertex();
        }
    }

    /** A ring in the plane given by two axes. */
    private static void ring(VertexConsumer out, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, double radius, double thick, int sides, double turn, int color, float alpha) {
        Vec3 last = null, lastIn = null;
        for (int i = 0; i <= sides; i++) {
            double a = turn + i * Math.PI * 2 / sides;
            Vec3 d = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            Vec3 o = c.add(d.scale(radius)), in = c.add(d.scale(Math.max(0, radius - thick)));
            if (last != null) quad(out, m, last, o, in, lastIn, color, alpha);
            last = o;
            lastIn = in;
        }
    }

    private static void rays(VertexConsumer out, Matrix4f m, Vec3 c, Vec3 u, Vec3 v, int count, double from, double to, float width, double turn, int color, float alpha) {
        for (int i = 0; i < count; i++) {
            double a = turn + i * Math.PI * 2 / count, k = i % 2 == 0 ? 1 : 0.62;
            Vec3 d = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            ribbon(out, m, c.add(d.scale(from)), c.add(d.scale(from + (to - from) * k)), width, color, alpha);
        }
    }

    private static void pop(VertexConsumer out, Matrix4f m, Pop p, Vec3 c, float t) {
        Vec3 n = c.normalize(), u = n.cross(new Vec3(0, 1, 0)).normalize(), v = u.cross(n), x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
        float s = p.size, ease = 1 - (1 - t) * (1 - t), fade = 1 - t;
        int hot = white(p.color);
        switch (p.style) {
            case 1 -> { // crystal: hexagon shatters into spikes
                ring(out, m, c, u, v, s * (0.4 + ease * 1.3), 0.12 * s, 6, p.turn + t, p.color, fade * 0.8F);
                rays(out, m, c, u, v, 12, s * ease * 0.5, s * (0.6 + ease * 1.8), 0.05F * s, p.turn, hot, fade);
            }
            case 2 -> { // dragon: rolling rings of fire
                for (int i = 0; i < 3; i++) ring(out, m, c.add(0, (ease * 1.4 - 0.4) * i * 0.4 * s, 0), x, z, s * ease * (1.7 - i * 0.35), 0.3 * s * fade, 20, p.turn, i == 0 ? p.color : hot, fade * 0.7F);
                rays(out, m, c, u, v, 9, 0, s * ease * 1.5, 0.12F * s * fade, p.turn + t * 2, p.color, fade * 0.7F);
            }
            case 3 -> { // neon: square frames snapping outwards
                for (int i = 0; i < 3; i++) ring(out, m, c, u, v, s * (0.35 + Mth.clamp(ease * 1.7 - i * 0.28, 0, 1.4)), 0.05 * s, 4, Math.PI / 4 + i * 0.3 * t, i % 2 == 0 ? p.color : 0xFF4FD8, fade);
            }
            case 4 -> { // frost: a flat star of ice on the ground and one facing you
                rays(out, m, c, u, v, 6, 0, s * ease * 1.9, 0.07F * s, Math.PI / 6, hot, fade);
                ring(out, m, c.add(0, -0.6 * s, 0), x, z, s * ease * 2.0, 0.16 * s, 24, 0, p.color, fade * 0.7F);
            }
            case 5 -> { // eclipse: everything is drawn into a dark point, then the corona breaks out
                if (t < 0.42F) {
                    float k = t / 0.42F;
                    ring(out, m, c, u, v, s * (2.3 * (1 - k * k) + 0.25), 0.05 * s + 0.12 * s * k, 28, p.turn + k * 3, p.color, 0.35F + k * 0.6F);
                    ring(out, m, c, u, v, s * (3.0 * (1 - k * k) + 0.25), 0.03 * s, 28, -p.turn - k * 4, hot, k * 0.7F);
                    rays(out, m, c, u, v, 14, s * 2.6 * (1 - k), s * (2.6 * (1 - k) + 0.6), 0.03F * s, p.turn + k * 2.5, p.color, k);
                } else {
                    float k = (t - 0.42F) / 0.58F, q = 1 - (1 - k) * (1 - k) * (1 - k);
                    ring(out, m, c, u, v, s * (0.3 + q * 2.5), 0.22 * s * (1 - k), 32, 0, hot, 1 - k);
                    ring(out, m, c, x, z, s * (0.3 + q * 3.2), 0.4 * s * (1 - k), 32, 0, p.color, (1 - k) * 0.8F);
                    rays(out, m, c, u, v, 16, s * 0.35, s * (0.6 + q * 2.7), 0.08F * s * (1 - k), p.turn, p.color, 1 - k);
                }
            }
            default -> ring(out, m, c, u, v, s * (0.2 + ease * 0.7), 0.06 * s, 16, 0, p.color, fade * 0.5F);
        }
    }
}
