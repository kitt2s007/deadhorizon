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
    FLARE("flare_gun", 1, 8, 1, 60, 1, 1.8F, 80, 20, 0.3F, 0, 1F, () -> DeadHorizon.FLARE.get()),
    SOUL("soul_burner", 4, 8, 1, 600, 200, 3.5F, 15, 14, 5F, 9, 1F, () -> DeadHorizon.FUEL.get()),
    VOID("void_rail", 4, 130, 1, 45, 6, 3.4F, 160, 30, 0.02F, 12, 2F, () -> DeadHorizon.BATTERY.get()),
    // ---- 5.0
    NAIL("nail_gun", 1, 4, 1, 380, 32, 1.8F, 26, 7, 1.6F, 0, 2F, () -> DeadHorizon.NAILS.get()),
    SAWED("sawed_off", 2, 5, 16, 80, 2, 2.0F, 9, 34, 10F, 1, 1.5F, () -> DeadHorizon.AMMO_12GA.get()),
    TWIN("twin_wasp", 3, 5, 1, 1400, 64, 2.8F, 28, 22, 3.2F, 0, 2F, () -> DeadHorizon.AMMO_9MM.get()),
    ACID("acid_gun", 3, 22, 1, 90, 12, 3.0F, 40, 10, 0.5F, 0, 1F, () -> DeadHorizon.CHEMICALS.get()),
    DISC("disc_gun", 3, 55, 1, 75, 6, 3.0F, 60, 20, 0.2F, 0, 1.5F, () -> DeadHorizon.SAW_BLADE.get()),
    CRYO("cryo_gun", 3, 4, 1, 600, 150, 3.0F, 12, 9, 5F, 9, 1F, () -> DeadHorizon.CRYO_CELL.get()),
    LASER("laser_rifle", 4, 7, 1, 600, 180, 3.2F, 90, 12, 0.1F, 2, 1.5F, () -> DeadHorizon.BATTERY.get()),
    /** Only the king of the deep carries one. */
    ABYSS("abyss_cannon", 4, 260, 1, 40, 4, 3.6F, 90, 30, 0.1F, 0, 1F, () -> DeadHorizon.ABYSS_SHARD.get()),
    // ---- 7.0
    /** Three nails side by side. */
    TRIDENT("trident_gun", 3, 13, 3, 95, 9, 2.4F, 45, 16, 0F, 1, 2F, () -> DeadHorizon.NAILS.get()),
    DRAGON("dragon_shotgun", 4, 6, 9, 110, 8, 3.0F, 17, 30, 7F, 1, 1.5F, () -> DeadHorizon.AMMO_12GA.get()),
    MBOW("auto_bow", 4, 32, 1, 150, 12, 2.4F, 65, 2, 0.3F, 1, 2.2F, () -> DeadHorizon.STEEL_BOLT.get()),
    STORM("storm_twins", 4, 8, 1, 1500, 90, 2.8F, 32, 26, 3.0F, 0, 2F, () -> DeadHorizon.AMMO_9MM.get()),
    MAGNET("magnet_gun", 4, 24, 1, 60, 6, 2.8F, 55, 14, 0.2F, 0, 1.5F, () -> DeadHorizon.BATTERY.get()),
    BLOODMG("blood_mg", 4, 12, 1, 700, 120, 4.6F, 70, 34, 1.9F, 1, 2F, () -> DeadHorizon.AMMO_762.get()),
    THUNDER("thunder_gun", 4, 58, 1, 100, 10, 3.0F, 45, 32, 0.4F, 0, 1.5F, () -> DeadHorizon.BATTERY.get()),
    REAPER("death_sniper", 4, 165, 1, 42, 5, 3.6F, 190, 38, 0.02F, 4, 2.6F, () -> DeadHorizon.AMMO_50.get()),
    SWARM("swarm_gun", 4, 34, 1, 260, 40, 3.2F, 60, 18, 0F, 0, 1F, () -> DeadHorizon.BATTERY.get()),
    DOOM("doom_cannon", 4, 460, 1, 26, 3, 4.2F, 100, 45, 0.1F, 0, 1F, () -> DeadHorizon.ABYSS_SHARD.get());

    /** The core level whose bench can build it. */
    public int core() {
        return switch (this) {
            case STORM -> 5;
            case MAGNET -> 6;
            case BLOODMG, THUNDER -> 7;
            case REAPER -> 8;
            case SWARM -> 9;
            case DOOM -> 10;
            default -> tier;
        };
    }

    /** Rounds used up by one pull of the trigger. */
    public int cost() {
        return this == SAWED ? 2 : 1;
    }

    /** Held like a pistol. */
    public boolean small() {
        return this == P9 || this == R44 || this == FLARE || this == NAIL || this == SAWED;
    }

    /** What you see when aiming: 0 iron sights, 1 red dot, 2 holographic, 3 marksman, 4 sniper, 5 thermal, 6 void, 7 launcher ladder. */
    public int sight() {
        return switch (this) {
            case A5, K45, MG7, DISC, TRIDENT, BLOODMG -> 1;
            case V9, BREAKER, ARC, N7, LASER, ABYSS, MAGNET, THUNDER, SWARM, DOOM, DRAGON -> 2;
            case W14, BOLT, MBOW -> 3;
            case LR7 -> 4;
            case B50, REAPER -> 5;
            case VOID -> 6;
            case GL6 -> 7;
            default -> 0;
        };
    }

    /** Field of view while aiming, 1 is no zoom. */
    public float zoom() {
        return switch (sight()) {
            case 3 -> 0.42F;
            case 4 -> 0.22F;
            case 5 -> 0.13F;
            case 6 -> 0.18F;
            case 2 -> 0.6F;
            default -> 0.68F;
        };
    }

    public boolean scoped() {
        return sight() >= 3 && sight() <= 6;
    }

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
        return this == SALAMANDER ? 75 : this == SOUL ? 100 : this == ARC ? 30 : this == VOID ? 3 : this == ACID ? 4 : this == CRYO ? 75 : this == LASER ? 60 : this == ABYSS ? 2 : this == MAGNET ? 4 : this == THUNDER ? 8 : this == SWARM ? 30 : 1;
    }

    public double ticksPerShot() {
        return 1200.0 / rpm;
    }

    public int reloadTicks() {
        return Math.round(reloadSeconds * 20);
    }
}
