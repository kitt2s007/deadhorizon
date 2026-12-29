package com.deadhorizon;

import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/** Numbers come straight from the design document. */
public enum GunType {
    P9("p9_ranger", 1, 5, 1, 300, 15, 1.6F, 30, 12, 0.8F, 0, 2F, () -> DeadHorizon.AMMO_9MM.get()),
    BOLT("silent_bolt", 1, 18, 1, 40, 1, 1.2F, 45, 1, 0.2F, 0, 2F, () -> DeadHorizon.STEEL_BOLT.get()),
    PUMP("pump_12", 1, 4, 8, 70, 6, 3.6F, 12, 25, 6F, 1, 2F, () -> DeadHorizon.AMMO_12GA.get()),
    R44("r44_judge", 2, 14, 1, 120, 6, 2.8F, 40, 18, 0.8F, 1, 2F, () -> DeadHorizon.AMMO_MAGNUM.get()),
    V9("v9_wasp", 2, 4, 1, 800, 30, 2.0F, 28, 15, 2.2F, 0, 2F, () -> DeadHorizon.AMMO_9MM.get()),
    K45("k45_hornet", 2, 5, 1, 650, 25, 2.1F, 32, 4, 1.8F, 0, 2F, () -> DeadHorizon.AMMO_9MM.get()),
    A5("a5_sentinel", 2, 6, 1, 650, 30, 2.2F, 60, 22, 1.0F, 0, 2F, () -> DeadHorizon.AMMO_556.get()),
    W14("w14_warden", 2, 15, 1, 240, 20, 2.5F, 90, 24, 0.4F, 0, 2F, () -> DeadHorizon.AMMO_762.get()),
    N7("n7_nomad", 3, 8, 1, 550, 30, 2.6F, 55, 26, 1.5F, 0, 2F, () -> DeadHorizon.AMMO_762.get()),
    BREAKER("breaker_auto_12", 3, 3, 8, 240, 10, 3.0F, 14, 32, 7F, 0, 2F, () -> DeadHorizon.AMMO_12GA.get()),
    LR7("lr7_longshot", 3, 35, 1, 45, 5, 3.2F, 140, 28, 0.05F, 2, 2.5F, () -> DeadHorizon.AMMO_762.get()),
    MG7("mg7_bulwark", 3, 8, 1, 600, 100, 5.5F, 65, 34, 2.4F, 0, 2F, () -> DeadHorizon.AMMO_762.get()),
    B50("b50_titan", 4, 80, 1, 30, 5, 4.0F, 180, 38, 0.05F, 2, 2.5F, () -> DeadHorizon.AMMO_50.get()),
    VULCAN("vulcan", 4, 6, 1, 1500, 300, 7.0F, 50, 45, 3.5F, 0, 2F, () -> DeadHorizon.AMMO_556.get()),
    SALAMANDER("salamander", 3, 5, 1, 600, 150, 3.5F, 11, 14, 5F, 9, 1F, () -> DeadHorizon.FUEL.get()),
    GL6("gl6_thumper", 3, 70, 1, 100, 6, 4.2F, 60, 34, 0.8F, 0, 1F, () -> DeadHorizon.GRENADE.get()),
    ARC("arc_rifle", 4, 26, 1, 150, 30, 3.0F, 32, 20, 0.5F, 0, 1.5F, () -> DeadHorizon.BATTERY.get()),
    FLARE("flare_gun", 1, 8, 1, 60, 1, 1.8F, 80, 20, 0.3F, 0, 1F, () -> DeadHorizon.FLARE.get());

    public final String id;
    public final int tier;
    public final float damage;
    public final int pellets;
    public final int rpm;
    public final int magazine;
    public final float reloadSeconds;
    public final int range;
    /** Noise points per second of firing. */
    public final int noise;
    /** Spread in degrees when not aiming. */
    public final float spread;
    public final int pierce;
    public final float headMultiplier;
    public final Supplier<Item> ammo;

    GunType(String id, int tier, float damage, int pellets, int rpm, int magazine, float reloadSeconds, int range,
            int noise, float spread, int pierce, float headMultiplier, Supplier<Item> ammo) {
        this.id = id;
        this.tier = tier;
        this.damage = damage;
        this.pellets = pellets;
        this.rpm = rpm;
        this.magazine = magazine;
        this.reloadSeconds = reloadSeconds;
        this.range = range;
        this.noise = noise;
        this.spread = spread;
        this.pierce = pierce;
        this.headMultiplier = headMultiplier;
        this.ammo = ammo;
    }

    /** Rounds in one ammo item: a fuel can or a battery lasts for many shots. */
    public int perItem() {
        return this == SALAMANDER ? 75 : this == ARC ? 30 : 1;
    }

    public double ticksPerShot() {
        return 1200.0 / rpm;
    }

    public int reloadTicks() {
        return Math.round(reloadSeconds * 20);
    }
}
