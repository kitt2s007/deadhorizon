package com.deadhorizon;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;

public record Cost(Item item, int count) {
    /** Pairs of item, count. */
    public static List<Cost> of(Object... pairs) {
        List<Cost> list = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) list.add(new Cost(((ItemLike) pairs[i]).asItem(), (Integer) pairs[i + 1]));
        return list;
    }

    public static boolean pay(Player p, List<Cost> costs) {
        if (p.getAbilities().instabuild) return true;
        for (Cost c : costs) if (have(p, c.item) < c.count) return false;
        for (Cost c : costs) {
            int got = GunItem.take(p, c.item, c.count);
            if (got < c.count) WorldData.get((ServerLevel) p.level()).takeStored(c.item, c.count - got);
        }
        return true;
    }

    /** Counts the player's bag plus the core storage while inside the base. */
    public static int have(Player p, Item item) {
        int n = GunItem.count(p, item);
        if (p.level() instanceof ServerLevel s) {
            WorldData d = WorldData.get(s);
            if (d.inBase(p)) n += d.countStored(item);
        } else {
            for (java.util.Map.Entry<Item, Integer> e : ClientState.storage.entrySet()) if (GunItem.matches(new ItemStack(e.getKey()), item)) n += e.getValue();
        }
        return n;
    }

    public static String text(List<Cost> costs) {
        StringBuilder b = new StringBuilder();
        for (Cost c : costs) {
            if (b.length() > 0) b.append(", ");
            b.append(c.count).append(' ').append(c.item.getDescription().getString());
        }
        return b.toString();
    }
}
