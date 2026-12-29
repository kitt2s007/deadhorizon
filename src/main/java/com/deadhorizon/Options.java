package com.deadhorizon;

import net.minecraftforge.common.ForgeConfigSpec;

/** Each player's own settings, changed on the settings screen (key O). */
public final class Options {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue FOG;
    public static final ForgeConfigSpec.BooleanValue BLOOD, SHELLS, COMPASS, HANDS, SHAKE;
    public static final ForgeConfigSpec.IntValue BODIES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        FOG = b.comment("0 = off, 1 = light, 2 = full").defineInRange("fog", 2, 0, 2);
        BLOOD = b.define("blood", true);
        SHELLS = b.comment("Shell casings and bullet holes").define("shells", true);
        COMPASS = b.define("compass", true);
        HANDS = b.comment("Show hands on the gun").define("hands", true);
        SHAKE = b.comment("Camera shake from giants and explosions").define("shake", true);
        BODIES = b.comment("Distance in blocks at which zombies are drawn in a cheaper way").defineInRange("detail_distance", 32, 8, 96);
        SPEC = b.build();
    }

    private Options() {}
}
