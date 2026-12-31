package com.deadhorizon;

import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DeadHorizon.ID);
    private static final Map<String, RegistryObject<SoundEvent>> ALL = new HashMap<>();

    static {
        for (ZombieType z : ZombieType.values()) for (String k : new String[]{"ambient", "attack", "hurt", "death"}) add(z.id + "." + k);
        for (String s : ("step.drag step.run step.armor step.crawl step.wet step.heavy screamer.inhale screamer.scream swarmer.climb leaper.leap smasher.charge "
                + "butcher.hook butcher.roar spitter.spit zombie.alert gun.pistol gun.magnum gun.smg gun.rifle gun.battle gun.sniper gun.heavy gun.shotgun gun.minigun "
                + "gun.suppressed gun.crossbow gun.reload_out gun.reload_in gun.empty skin.crystal skin.dragon skin.neon skin.frost siren ambient.wind ambient.far heartbeat "
                + "airdrop.plane airdrop.land ui.craft ui.equip core.hit core.level siren.wail omega.roar omega.stomp fire.loop tesla.zap gun.launcher explosion saw lure ping defeat victory helicopter vehicle.engine vehicle.start "
                + "skin.eclipse gun.nail gun.disc gun.acid gun.laser gun.cryo tool.chainsaw tool.drill tool.grapple ice.break round.start round.clear build.place armor.spark armor.revive "
                + "music.menu music.explore music.night music.battle music.boss music.abyss music.home radio.call grinder.run grinder.win grinder.lose robot.beep shield.break mimic.snap gun.swarm gun.doom gun.thunder gun.magnet blood.bind").split(" ")) add(s);
    }

    private ModSounds() {}

    private static void add(String id) {
        ALL.put(id, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(DeadHorizon.rl(id))));
    }

    public static SoundEvent get(String id) {
        RegistryObject<SoundEvent> s = ALL.get(id);
        return s == null ? net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value() : s.get(); // a missing sound must never break a gun again
    }
}
