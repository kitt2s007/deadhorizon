package com.deadhorizon;

/** health, damage, speed, width, height, model scale, first tier, damage to walls per second, infection multiplier. */
public enum ZombieType {
    WALKER("walker", 50, 4, 0.21, 0.6F, 1.95F, 1.0F, 1, 1, 1F, 0x5E6B4C, "drag"),
    RUNNER("runner", 38, 4, 0.32, 0.6F, 1.95F, 1.0F, 1, 1, 1F, 0x6F7A86, "run"),
    SWARMER("swarmer", 45, 4, 0.30, 0.6F, 1.9F, 0.97F, 2, 1, 1F, 0x6D5A50, "run"),
    ARMORED("armored", 90, 6, 0.235, 0.7F, 2.0F, 1.05F, 3, 2, 1F, 0x3B4654, "armor"),
    SCREAMER("screamer", 60, 3, 0.25, 0.6F, 2.3F, 1.05F, 2, 1, 1F, 0xB9B4A8, "drag"),
    SPITTER("spitter", 70, 5, 0.235, 0.7F, 1.8F, 1.0F, 2, 1, 1F, 0x6E8F4A, "wet"),
    LEAPER("leaper", 60, 8, 0.35, 0.8F, 1.2F, 1.0F, 2, 1, 2F, 0x8C97A0, "crawl"),
    BOMBER("bomber", 55, 4, 0.27, 0.8F, 1.95F, 1.0F, 2, 1, 1F, 0x9A6B3A, "wet"),
    SMASHER("smasher", 340, 13, 0.25, 1.2F, 2.7F, 1.35F, 3, 50, 1F, 0x7C5A5A, "heavy"),
    BUTCHER("butcher", 1000, 16, 0.27, 1.4F, 3.1F, 1.6F, 9, 60, 2.5F, 0x7A2E2A, "heavy"),
    BROODMOTHER("broodmother", 1000, 14, 0.24, 1.6F, 3.2F, 1.65F, 9, 60, 2F, 0xB08A84, "wet"),
    SIREN("siren", 1000, 11, 0.27, 0.9F, 2.9F, 1.5F, 9, 40, 1.5F, 0xC8CCD2, "drag"),
    COLOSSUS("colossus", 1000, 22, 0.24, 2.8F, 5.9F, 3.1F, 9, 160, 1F, 0x8A8078, "heavy"),
    PATIENT_ZERO("patient_zero", 1000, 15, 0.36, 0.8F, 2.2F, 1.15F, 9, 50, 4F, 0xC4BDB2, "run"),
    OMEGA("omega", 1000, 28, 0.26, 4.6F, 12F, 6.3F, 9, 400, 2F, 0x6A3A34, "heavy");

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
    public final String step;

    ZombieType(String id, double health, double damage, double speed, float width, float height, float scale,
               int firstTier, int wallDamage, float infection, int color, String step) {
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
        this.step = "step." + step;
    }

    public boolean boss() {
        return ordinal() >= BUTCHER.ordinal();
    }

    /** Too large for normal path finding: walks straight and smashes what is in the way. */
    public boolean giant() {
        return this == COLOSSUS || this == OMEGA;
    }

    public boolean heavy() {
        return this == SMASHER || boss();
    }

    /** Minecraft caps health at 1024, so extra boss health is damage reduction. */
    public float toughness() {
        return switch (this) {
            case BUTCHER -> 3.5F;
            case BROODMOTHER -> 5F;
            case SIREN -> 6F;
            case COLOSSUS -> 11F;
            case PATIENT_ZERO -> 11F;
            case OMEGA -> 42F;
            default -> 1F;
        };
    }

    /** How many outfits exist for this kind. */
    public int looks() {
        return this == WALKER || this == RUNNER || this == SWARMER ? 3 : this == ARMORED ? 2 : 1;
    }

    public boolean mutant() {
        return this == SCREAMER || this == SPITTER || this == LEAPER || this == BOMBER || this == SMASHER;
    }
}
