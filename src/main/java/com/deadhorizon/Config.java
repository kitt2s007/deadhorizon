package com.deadhorizon;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_ZOMBIES;
    public static final ForgeConfigSpec.DoubleValue PLAYER_SCALE;
    public static final ForgeConfigSpec.DoubleValue INFECTION_CHANCE;
    public static final ForgeConfigSpec.IntValue INFECTION_COOLDOWN;
    public static final ForgeConfigSpec.IntValue WAVE_INTERVAL;
    public static final ForgeConfigSpec.IntValue MAX_PLAYERS;
    public static final ForgeConfigSpec.BooleanValue BREAK_BLOCKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_ZOMBIES = b.comment("Living wave zombies around the core").defineInRange("max_zombies_per_base", 40, 5, 200);
        PLAYER_SCALE = b.comment("Extra wave size for the second player").defineInRange("player_scale", 0.6, 0, 3);
        INFECTION_CHANCE = b.comment("Base infection chance per roll").defineInRange("infection_chance", 0.10, 0, 1);
        INFECTION_COOLDOWN = b.comment("Seconds between two infection rolls").defineInRange("infection_cooldown_sec", 8, 0, 600);
        WAVE_INTERVAL = b.comment("Days between big waves").defineInRange("wave_interval_days", 3, 1, 30);
        MAX_PLAYERS = b.comment("Players allowed in one world").defineInRange("max_players", 2, 1, 8);
        BREAK_BLOCKS = b.comment("Zombies may break ordinary blocks inside the core radius").define("break_blocks_in_base", true);
        SPEC = b.build();
    }

    private Config() {}
}
