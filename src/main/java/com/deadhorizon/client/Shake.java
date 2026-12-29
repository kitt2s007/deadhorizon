package com.deadhorizon.client;

import com.deadhorizon.DeadHorizon;
import com.deadhorizon.HordeZombie;
import com.deadhorizon.Options;
import com.deadhorizon.ZombieType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The ground trembles under giants. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Shake {
    private static float power;
    private static int age;

    private Shake() {}

    static void add(float p) {
        power = Math.max(power, Math.min(2.5F, p));
    }

    static void tick(LocalPlayer p) {
        age++;
        power *= 0.86F;
        if (!Options.SHAKE.get() || Minecraft.getInstance().level == null) return;
        for (HordeZombie z : Minecraft.getInstance().level.getEntitiesOfClass(HordeZombie.class, p.getBoundingBox().inflate(48), z -> z.kind.giant())) {
            boolean walking = z.isAlive() && z.walkAnimation.speed() > 0.05F && z.tickCount % (z.kind == ZombieType.OMEGA ? 26 : 16) == 0;
            boolean stomp = z.windup() == 1 && z.move() == 0;
            float near = 1F - z.distanceTo(p) / 60F;
            if (walking) add((z.kind == ZombieType.OMEGA ? 1.1F : 0.5F) * near);
            if (stomp || z.deathTime == 14) add(2.4F * near);
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (power < 0.02F) return;
        float t = age + (float) e.getPartialTick();
        e.setPitch(e.getPitch() + Mth.sin(t * 2.1F) * power);
        e.setRoll(e.getRoll() + Mth.cos(t * 1.7F) * power * 0.7F);
    }
}
