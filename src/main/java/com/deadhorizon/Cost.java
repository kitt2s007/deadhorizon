package com.deadhorizon;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
        for (Cost c : costs) if (GunItem.count(p, c.item) < c.count) return false;
        for (Cost c : costs) GunItem.take(p, c.item, c.count);
        return true;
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
