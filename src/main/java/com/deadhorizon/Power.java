package com.deadhorizon;

/** Electricity of the base. Generators report once a second; everything wired adds to WorldData.load. */
public final class Power {
    public static final int PER_GENERATOR = 100;
    public static int made;
    private static int counting;

    private Power() {}

    static void pulse() {
        counting += PER_GENERATOR;
    }

    static void tick() {
        made = counting;
        counting = 0;
    }

    static void reset() {
        made = counting = 0;
    }

    public static boolean on(WorldData d) {
        return made > 0 && made >= d.load;
    }
}
