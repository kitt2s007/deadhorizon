package com.deadhorizon;

/** health, damage, speed, width, height, model scale, first tier, damage to walls per second, infection multiplier. */
public enum ZombieType {
    WALKER("walker", 20, 3, 0.20, 0.6F, 1.95F, 1.0F, 1, 1, 1F, 0x5E6B4C),
    RUNNER("runner", 16, 3, 0.31, 0.6F, 1.95F, 1.0F, 1, 1, 1F, 0x6F7A86),
    SWARMER("swarmer", 20, 3, 0.29, 0.6F, 1.9F, 0.97F, 2, 1, 1F, 0x6D5A50),
    ARMORED("armored", 40, 4, 0.22, 0.7F, 2.0F, 1.05F, 3, 2, 1F, 0x3B4654),
    SCREAMER("screamer", 30, 2, 0.24, 0.6F, 2.3F, 1.05F, 2, 1, 1F, 0xB9B4A8),
    SPITTER("spitter", 35, 4, 0.22, 0.7F, 1.8F, 1.0F, 2, 1, 1F, 0x6E8F4A),
    LEAPER("leaper", 30, 6, 0.34, 0.8F, 1.2F, 1.0F, 2, 1, 2F, 0x8C97A0),
    BOMBER("bomber", 25, 3, 0.26, 0.8F, 1.95F, 1.0F, 2, 1, 1F, 0x9A6B3A),
    SMASHER("smasher", 150, 10, 0.24, 1.2F, 2.7F, 1.35F, 3, 40, 1F, 0x7C5A5A),
    BUTCHER("butcher", 1000, 12, 0.26, 1.4F, 3.1F, 1.6F, 9, 40, 2.5F, 0x7A2E2A);

    public final String id;
    public final double health;
    public final double damage;
    public final double speed;
    public final float width;
    public final float height;
    public final float scale;
    public final int firstTier;
    public final int wallDamage;
    public final float infection;
    public final int color;

    ZombieType(String id, double health, double damage, double speed, float width, float height, float scale,
               int firstTier, int wallDamage, float infection, int color) {
        this.id = id;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.firstTier = firstTier;
        this.wallDamage = wallDamage;
        this.infection = infection;
        this.color = color;
    }

    public boolean mutant() {
        return this == SCREAMER || this == SPITTER || this == LEAPER || this == BOMBER || this == SMASHER;
    }
}
