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
    public static long hitTime;
    public static boolean hitHead, hitKill;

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

    private ClientState() {}

    public static void clear() {
        current = null;
        storage = new HashMap<>();
        pois = new ArrayList<>();
        news = "";
        end = null;
        marks.clear();
        goal = null;
    }
}
