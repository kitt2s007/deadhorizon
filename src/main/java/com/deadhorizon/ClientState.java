package com.deadhorizon;

import net.minecraft.world.item.Item;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Last snapshot from the server. Holds plain data only, so it is safe to load on a dedicated server. */
public final class ClientState {
    @Nullable
    public static Net.State current;
    public static Map<Item, Integer> storage = new HashMap<>();
    public static List<Pois.Poi> pois = new ArrayList<>();
    public static String news = "";
    public static long newsTime;
    @Nullable
    public static Net.Round round;
    public static long roundTime;
    public static long hitTime;
    public static boolean hitHead, hitKill;

    @Nullable
    public static Net.CoreInfo core;
    @Nullable
    public static Net.End end;
    public static boolean endNew;
    public static final List<Mark> marks = new ArrayList<>();

    public record Mark(Net.Ping ping, long time) {}

    public static void ping(Net.Ping p) {
        marks.removeIf(m -> m.ping.who().equals(p.who()));
        marks.add(new Mark(p, System.currentTimeMillis()));
        pinged = true;
    }

    /** Destination picked on the map, only for this player. */
    public record Goal(int x, int z, net.minecraft.network.chat.Component name) {}

    @Nullable
    public static Goal goal;
    public static boolean pinged;

    /** Chests to point at after a search. */
    @Nullable
    public static Net.Glow glow;
    public static long glowTime;

    public static void glow(Net.Glow g) {
        glow = g;
        glowTime = System.currentTimeMillis();
    }

    /** The story as the server last described it, null outside the story. */
    @Nullable
    public static Net.Tale tale;
    public static List<Net.Page2> book = new ArrayList<>();
    public static String track = "";
    public static final String[] heroes = {"", ""};

    public static void tale(Net.Tale t) {
        tale = t;
        heroes[0] = t.kiet();
        heroes[1] = t.db();
    }

    private ClientState() {}

    public static void clear() {
        current = null;
        core = null;
        round = null;
        storage = new HashMap<>();
        pois = new ArrayList<>();
        news = "";
        end = null;
        marks.clear();
        goal = null;
        glow = null;
        tale = null;
        book = new ArrayList<>();
        track = "";
        heroes[0] = heroes[1] = "";
    }
}
