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
    OMEGA("omega", 1000, 28, 0.26, 4.6F, 12F, 6.3F, 9, 400, 2F, 0x6A3A34, "heavy"),
    // ---- 3.0: special infected of the overworld
    TOXIC("toxic", 70, 4, 0.25, 0.7F, 1.95F, 1.03F, 2, 1, 1.5F, 0xC9A62A, "wet"),
    HEALER("healer", 65, 3, 0.25, 0.6F, 1.95F, 1.0F, 2, 1, 1F, 0xD5DEDD, "drag"),
    DIGGER("digger", 95, 6, 0.26, 0.7F, 1.95F, 1.05F, 2, 16, 1F, 0x8A6034, "armor"),
    STALKER("stalker", 60, 9, 0.35, 0.6F, 1.95F, 1.0F, 3, 1, 1.5F, 0x2C333C, "crawl"),
    FROZEN("frozen", 85, 5, 0.22, 0.6F, 1.95F, 1.0F, 1, 2, 1F, 0x9CC4DA, "drag"),
    // ---- nether
    CHARRED("charred", 90, 7, 0.29, 0.6F, 1.95F, 1.0F, 3, 2, 1F, 0x33221C, "run"),
    MAGMA_BRUTE("magma_brute", 380, 14, 0.25, 1.2F, 2.7F, 1.4F, 3, 50, 1F, 0x4A241A, "heavy"),
    SOUL_WRAITH("soul_wraith", 85, 7, 0.28, 0.7F, 2.4F, 1.15F, 3, 2, 1F, 0x24525A, "crawl"),
    // ---- end
    VOIDLING("voidling", 100, 9, 0.31, 0.6F, 2.0F, 1.03F, 4, 2, 1F, 0x2A1A3E, "run"),
    CHORUS_HUSK("chorus_husk", 95, 7, 0.26, 0.8F, 1.95F, 1.05F, 4, 2, 1F, 0x7A5488, "wet"),
    WARPER("warper", 120, 6, 0.25, 0.6F, 2.2F, 1.1F, 4, 2, 1F, 0xC8C28E, "drag"),
    ASH_KING("ash_king", 1000, 24, 0.26, 2.0F, 4.9F, 2.6F, 9, 120, 1F, 0x3A1C16, "heavy"),
    VOID_QUEEN("void_queen", 1000, 18, 0.31, 1.1F, 3.6F, 1.8F, 9, 80, 2F, 0x1A1028, "crawl"),
    /** Rules the city under the ground. */
    DEEP_KING("deep_king", 1000, 22, 0.27, 1.9F, 4.8F, 2.5F, 9, 60, 1F, 0x12262A, "heavy"),
    // ---- 6.0
    /** Looks like a chest until somebody opens it. */
    MIMIC("mimic", 130, 10, 0.31, 0.95F, 0.95F, 1.0F, 2, 2, 1F, 0x8A5A24, "wet"),
    /** Takes the gun out of your hands and uses it. */
    THIEF("gun_thief", 75, 4, 0.36, 0.6F, 1.95F, 1.0F, 2, 1, 1F, 0x4A3A5A, "run"),
    /** Hangs under roofs and falls on whoever walks below. */
    CRAWLER("ceiling_crawler", 80, 9, 0.34, 0.8F, 1.1F, 1.0F, 2, 1, 1.5F, 0x5A4A52, "crawl"),
    /** Only moves while nobody looks at it. */
    WATCHER("watcher", 110, 13, 0.44, 0.6F, 2.1F, 1.08F, 3, 2, 1F, 0x9A948C, "drag"),
    /** One becomes two. */
    SPLITTER("splitter", 100, 6, 0.28, 0.8F, 1.95F, 1.05F, 2, 1, 1F, 0x9A5A5E, "wet"),
    /** Walks behind the door of a car. */
    SHIELDER("door_shield", 95, 7, 0.23, 0.8F, 1.95F, 1.05F, 2, 4, 1F, 0x4A6A8A, "armor"),
    // ---- 7.1: the lords of the five places on the maps
    MAD_DOCTOR("mad_doctor", 1000, 15, 0.31, 1.0F, 3.3F, 1.7F, 9, 50, 2F, 0xC8D4D0, "drag"),
    STEEL_GENERAL("steel_general", 1000, 22, 0.25, 1.8F, 4.5F, 2.4F, 9, 100, 1F, 0x4A5058, "heavy"),
    ICE_QUEEN("ice_queen", 1000, 17, 0.31, 1.1F, 3.7F, 1.85F, 9, 60, 1F, 0x9FD8F4, "crawl"),
    FURNACE("furnace_demon", 1000, 24, 0.25, 2.0F, 5.0F, 2.6F, 9, 120, 1F, 0x4A1A0C, "heavy"),
    SWARM_MOTHER("swarm_mother", 1000, 26, 0.26, 2.3F, 5.2F, 2.7F, 9, 120, 2F, 0x5A1E3A, "heavy"),
    // ---- 8.0
    /** Harmless, fast and full of treasure. */
    GOLDEN("golden_zombie", 170, 1, 0.37, 0.6F, 1.95F, 1.0F, 9, 1, 0F, 0xF2C230, "run"),
    // ---- 9.0: they sleep in the deepest room of the three places that can be robbed
    CURATOR("night_curator", 1000, 24, 0.33, 1.1F, 3.9F, 1.95F, 9, 60, 1F, 0x2A2E48, "drag"),
    GOLD_KEEPER("gold_keeper", 1000, 30, 0.25, 2.1F, 5.0F, 2.6F, 9, 140, 1F, 0xE0A820, "heavy"),
    BLOOD_COUNT("blood_count", 1000, 26, 0.35, 1.0F, 3.5F, 1.75F, 9, 80, 2F, 0x5A0A18, "crawl");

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
        return ordinal() >= BUTCHER.ordinal() && ordinal() <= OMEGA.ordinal() || this == ASH_KING || this == VOID_QUEEN || this == DEEP_KING || lord();
    }

    /** One of the five that only a drawn map leads to. */
    public boolean lord() {
        return ordinal() >= MAD_DOCTOR.ordinal() && ordinal() <= SWARM_MOTHER.ordinal() || this == CURATOR || this == GOLD_KEEPER || this == BLOOD_COUNT;
    }

    /** Too large for normal path finding: walks straight and smashes what is in the way. */
    public boolean giant() {
        return this == COLOSSUS || this == OMEGA;
    }

    public boolean heavy() {
        return this == SMASHER || this == MAGMA_BRUTE || boss();
    }

    /** Minecraft caps health at 1024, so extra boss health is damage reduction. */
    public float toughness() {
        return switch (this) {
            case BUTCHER -> 4.2F;
            case BROODMOTHER -> 6.5F;
            case SIREN -> 8F;
            case COLOSSUS -> 15F;
            case PATIENT_ZERO -> 16F;
            case OMEGA -> 60F;
            case ASH_KING -> 15F;
            case VOID_QUEEN -> 22F;
            case DEEP_KING -> 20F;
            case MAD_DOCTOR -> 10F;
            case STEEL_GENERAL -> 14F;
            case ICE_QUEEN -> 16F;
            case FURNACE -> 19F;
            case SWARM_MOTHER -> 30F;
            case CURATOR -> 36F;
            case GOLD_KEEPER -> 42F;
            case BLOOD_COUNT -> 46F;
            default -> 1F;
        };
    }

    public boolean nether() {
        return this == CHARRED || this == MAGMA_BRUTE || this == SOUL_WRAITH || this == ASH_KING;
    }

    public boolean end() {
        return this == VOIDLING || this == CHORUS_HUSK || this == WARPER || this == VOID_QUEEN;
    }

    /** Thin, long-necked and hovering bodies share one shape. */
    public boolean floats() {
        return this == SIREN || this == SOUL_WRAITH || this == VOID_QUEEN || this == ICE_QUEEN;
    }

    /** How many outfits exist for this kind. */
    public int looks() {
        return this == WALKER || this == RUNNER || this == SWARMER ? 3 : this == ARMORED ? 2 : 1;
    }

    public boolean mutant() {
        return this == SCREAMER || this == SPITTER || this == LEAPER || this == BOMBER || this == SMASHER || ordinal() > OMEGA.ordinal() && !boss() && this != FROZEN && this != GOLDEN;
    }
}
