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

    private ClientState() {}

    public static void clear() {
        current = null;
        storage = new HashMap<>();
        pois = new ArrayList<>();
        news = "";
    }
}
