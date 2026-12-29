package com.deadhorizon;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Original weapon skins. The order matches the model overrides (skin index / 4). */
public enum Skin {
    CRYSTAL("crystal", ParticleTypes.WITCH, 0xC89BFF),
    DRAGON("dragon", ParticleTypes.FLAME, 0xFF9A3C),
    NEON("neon", ParticleTypes.ELECTRIC_SPARK, 0x3CE8FF),
    FROST("frost", ParticleTypes.SNOWFLAKE, 0xBFEBFF),
    ECLIPSE("eclipse", ParticleTypes.SMALL_FLAME, 0xFFA040);

    public final String id;
    public final ParticleOptions trail;
    public final int color;

    Skin(String id, ParticleOptions trail, int color) {
        this.id = id;
        this.trail = trail;
        this.color = color;
    }

    @Nullable
    public static Skin of(ItemStack gun) {
        if (!gun.hasTag()) return null;
        String s = gun.getTag().getString("Skin");
        for (Skin k : values()) if (k.id.equals(s)) return k;
        return null;
    }

    public void apply(ItemStack gun) {
        gun.getOrCreateTag().putString("Skin", id);
    }
}
