package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.CoreBlock;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.HordeZombie;
import com.deadhorizon.ModSounds;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/** Own score instead of the music of the game; it follows what is happening and fades from one piece to the next. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class Music {
    private static final class Track extends AbstractTickableSoundInstance {
        final String id;
        final float loud;
        boolean out;
        float level;
        final float speed;

        Track(String id) {
            super(ModSounds.get("music." + id), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.id = id;
            this.loud = id.equals("battle") || id.equals("boss") ? 0.62F : id.equals("night") || id.equals("abyss") ? 0.75F : 0.6F;
            this.speed = id.equals("battle") || id.equals("boss") ? 1 / 24F : 1 / 70F;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.001F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            level = Math.max(0, Math.min(1, level + (out ? -1 / 45F : speed)));
            volume = Math.max(0.001F, level * loud);
            if (out && level <= 0) stop();
        }
    }

    @Nullable
    private static Track now;
    private static String wanted = "";
    private static int held, quiet, clock, crowd;

    private Music() {}

    /** The game's own pieces stay silent; music discs are a different kind of sound. */
    @SubscribeEvent
    public static void vanilla(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s != null && s.getSource() == SoundSource.MUSIC && s.getLocation().getNamespace().equals("minecraft")) e.setSound(null);
    }

    private static String pick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return "menu";
        Net.State s = ClientState.current;
        Level level = mc.level;
        if (clock % 20 == 0) {
            crowd = 0;
            boolean boss = false;
            for (HordeZombie z : level.getEntitiesOfClass(HordeZombie.class, p.getBoundingBox().inflate(34, 16, 34), z -> z.isAlive() && !z.asleep())) {
                crowd++;
                boss |= z.kind.boss();
            }
            if (boss) crowd += 1000;
        }
        boolean over = level.dimension() == Level.OVERWORLD, wave = over && s != null && s.phase() >= 2;
        if (crowd >= 1000 || wave && s.boss() > 0) return "boss";
        if (wave || crowd >= 6) return "battle";
        if (!over) return "abyss";
        for (com.deadhorizon.Pois.Poi q : ClientState.pois) if (q.id.equals("undercity") && Math.abs(q.x - p.getX()) < 40 && Math.abs(q.z - p.getZ()) < 40 && p.getY() < level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) - 9) return "abyss";
        long time = level.getDayTime() % 24000L;
        if (time > 12800 && time < 23200) return "night";
        if (s != null && s.hasCore() && p.blockPosition().distSqr(s.core()) < Math.pow(CoreBlock.radius(s.coreLevel()), 2)) return "home";
        return "explore";
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        clock++;
        if (mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0) return;
        String next = pick(mc);
        if (next.equals(wanted)) held++;
        else {
            wanted = next;
            held = 0;
        }
        boolean calm = !next.equals("battle") && !next.equals("boss") && !next.equals("menu");
        if (held < (calm ? 100 : next.equals("menu") ? 5 : 16)) return; // no jumping back and forth
        if (now != null && now.isStopped()) now = null;
        if (now != null && !now.id.equals(next)) {
            now.out = true;
            now = null;
            quiet = calm ? 50 : 0;
        }
        if (quiet > 0) {
            quiet--;
            return;
        }
        if (now == null || clock % 100 == 0 && !mc.getSoundManager().isActive(now)) {
            now = new Track(next);
            mc.getSoundManager().play(now);
        }
    }

    static String playing() {
        return now == null ? "" : now.id;
    }
}
