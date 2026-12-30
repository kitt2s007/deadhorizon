package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Infection;
import com.deadhorizon.ModSounds;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Dust in the air, ash, wind and far screams. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Ambience {
    private static int wind = 100, scream = 1200, heart;

    private static float red;

    private Ambience() {}

    /** The dust is gone once the last boss is dead. */
    private static boolean clear() {
        return ClientState.current != null && ClientState.current.won();
    }

    private static boolean outside() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog e) {
        if (!outside() || e.getType() != FogType.NONE || com.deadhorizon.Options.FOG.get() == 0 || clear()) return;
        int mist = mist();
        thick += ((mist > 0 ? 1F : 0F) - thick) * 0.004F;
        float reach = (com.deadhorizon.Options.FOG.get() == 1 ? 240 : 150) * (1 - thick * 0.62F);
        double depth = Math.max(0, Math.min(1, (e.getCamera().getPosition().y - 40) / 20)); // caves stay clear
        float far = Math.min(e.getFarPlaneDistance(), (float) (e.getFarPlaneDistance() * (1 - depth) + reach * depth));
        e.setNearPlaneDistance(far * 0.12F);
        e.setFarPlaneDistance(far);
        e.setCanceled(true);
    }

    private static float thick;
    private static final float[][] MIST = {{0, 0, 0}, {0.62F, 0.65F, 0.68F}, {0.36F, 0.52F, 0.26F}, {0.72F, 0.6F, 0.34F}, {0.34F, 0.16F, 0.15F}};
    private static int last;

    /** The air changes near the lair of a leader. */
    private static int mist() {
        int m = ClientState.tale == null ? 0 : ClientState.tale.mist();
        if (m > 0) last = m;
        return m;
    }

    @SubscribeEvent
    public static void color(ViewportEvent.ComputeFogColor e) {
        if (!outside() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        if (clear()) return;
        float day = Math.max(0.05F, Math.min(1F, (e.getRed() + e.getGreen() + e.getBlue()) / 2F));
        e.setRed(e.getRed() * 0.35F + 0.56F * day * 0.65F);
        e.setGreen(e.getGreen() * 0.35F + 0.52F * day * 0.65F);
        e.setBlue(e.getBlue() * 0.35F + 0.44F * day * 0.65F);
        if (thick > 0.01F) {
            float k = thick * 0.75F, lit = Math.max(0.15F, day);
            e.setRed(e.getRed() * (1 - k) + MIST[last][0] * lit * k);
            e.setGreen(e.getGreen() * (1 - k) + MIST[last][1] * lit * k);
            e.setBlue(e.getBlue() * (1 - k) + MIST[last][2] * lit * k);
        }
        Net.State s = ClientState.current;
        long time = Minecraft.getInstance().level.getDayTime() % 24000L;
        float target = s != null && s.nextBoss() && s.nextWaveDay() == s.day() && time > 11000 && time < 23500 || s != null && s.phase() != 0 && s.boss() > 0 ? 1F : 0F;
        red += (target - red) * 0.01F;
        if (red > 0.01F) {
            e.setRed(e.getRed() * (1 - red) + red * (0.12F + e.getRed() * 0.9F));
            e.setGreen(e.getGreen() * (1 - red * 0.72F));
            e.setBlue(e.getBlue() * (1 - red * 0.75F));
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        RandomSource r = p.getRandom();
        Net.State s = ClientState.current;
        if (s != null && (s.downed() > 0 || Infection.stage(s.infection()) == 3) && --heart <= 0) {
            heart = 22;
            p.playSound(ModSounds.get("heartbeat"), 0.7F, 1F);
        }
        if (!outside()) return;
        for (int i = 0; i < 5 && !clear(); i++) {
            BlockPos at = BlockPos.containing(p.getX() + (r.nextDouble() - 0.5) * 36, p.getY() + r.nextDouble() * 14 - 3, p.getZ() + (r.nextDouble() - 0.5) * 36);
            if (at.getY() < mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ())) continue;
            mc.level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, at.getX(), at.getY(), at.getZ(), 0.05, 0, 0.02);
        }
        boolean sky = p.getY() >= mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) - 3;
        if (--wind <= 0) {
            wind = 150 + r.nextInt(80);
            if (sky) mc.level.playLocalSound(p.getX(), p.getY() + 6, p.getZ(), ModSounds.get("ambient.wind"), SoundSource.AMBIENT, 0.35F, 0.9F + r.nextFloat() * 0.2F, false);
        }
        long time = mc.level.getDayTime() % 24000L;
        if (time > 12500 && time < 23000 && --scream <= 0) {
            scream = 700 + r.nextInt(1400);
            double a = r.nextDouble() * Math.PI * 2;
            mc.level.playLocalSound(p.getX() + Math.cos(a) * 14, p.getY(), p.getZ() + Math.sin(a) * 14, ModSounds.get("ambient.far"), SoundSource.AMBIENT, 0.8F, 0.85F + r.nextFloat() * 0.25F, false);
        }
    }
}
