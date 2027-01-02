package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Ammunition that is not in the hands: inside bags for guns, inside chests for turrets. */
public final class Supply {
    private static final int REACH = 16;
    private static final Map<BlockEntity, Boolean> OPENED = new WeakHashMap<>();
    private static long cried = -9999;

    private Supply() {}

    // ---------------------------------------------------------------- bags

    private static ListTag inside(ItemStack bag) {
        return bag.getItem() instanceof BackpackItem && bag.hasTag() ? bag.getTag().getList("Items", Tag.TAG_COMPOUND) : null;
    }

    private static boolean same(CompoundTag c, Item what, String id) {
        String has = c.getString("id");
        return has.equals(id) || (what == net.minecraft.world.item.Items.OAK_PLANKS || what == net.minecraft.world.item.Items.WHITE_WOOL || what == net.minecraft.world.item.Items.COBBLESTONE) && GunItem.matches(ItemStack.of(c), what);
    }

    static int count(ItemStack bag, Item what) {
        ListTag l = inside(bag);
        if (l == null) return 0;
        String id = BuiltInRegistries.ITEM.getKey(what).toString();
        int n = 0;
        for (int i = 0; i < l.size(); i++) if (same(l.getCompound(i), what, id)) n += l.getCompound(i).getByte("Count");
        return n;
    }

    /** An open bag is left alone, its window holds the real content. */
    static int take(Player p, ItemStack bag, Item what, int max) {
        ListTag l = inside(bag);
        if (l == null || max <= 0 || p.containerMenu instanceof BackpackItem.Menu) return 0;
        String id = BuiltInRegistries.ITEM.getKey(what).toString();
        int got = 0;
        for (int i = l.size() - 1; i >= 0 && got < max; i--) {
            CompoundTag c = l.getCompound(i);
            if (!same(c, what, id)) continue;
            int n = Math.min(max - got, c.getByte("Count"));
            got += n;
            if (n >= c.getByte("Count")) l.remove(i);
            else c.putByte("Count", (byte) (c.getByte("Count") - n));
        }
        return got;
    }

    // ---------------------------------------------------------------- chests around a turret

    /** Chests and barrels of the players; those of the ruins that nobody opened are left alone. */
    static List<Container> chests(ServerLevel level, BlockPos p, int r) {
        List<Container> out = new ArrayList<>();
        for (int cx = (p.getX() - r) >> 4; cx <= (p.getX() + r) >> 4; cx++) for (int cz = (p.getZ() - r) >> 4; cz <= (p.getZ() + r) >> 4; cz++) {
            LevelChunk c = level.getChunkSource().getChunkNow(cx, cz);
            if (c == null) continue;
            for (Map.Entry<BlockPos, BlockEntity> e : c.getBlockEntities().entrySet()) {
                BlockPos q = e.getKey();
                if (!(e.getValue() instanceof ChestBlockEntity) && !(e.getValue() instanceof BarrelBlockEntity) || Math.abs(q.getX() - p.getX()) > r || Math.abs(q.getZ() - p.getZ()) > r || Math.abs(q.getY() - p.getY()) > 12) continue;
                if (!OPENED.containsKey(e.getValue())) {
                    CompoundTag t = e.getValue().saveWithoutMetadata();
                    if (t.contains("LootTable") || t.contains("Lock")) continue;
                    OPENED.put(e.getValue(), true);
                }
                out.add((Container) e.getValue());
            }
        }
        return out;
    }

    static int take(List<Container> from, Item what, int max) {
        int got = 0;
        for (Container c : from) for (int i = 0; i < c.getContainerSize() && got < max; i++) {
            if (!c.getItem(i).is(what)) continue;
            got += c.removeItem(i, max - got).getCount();
            c.setChanged();
        }
        return got;
    }

    /** From the chests near the turret, near every ammo box, then from the shared storage of the core. */
    static int fetch(ServerLevel level, BlockPos p, Item what, int max) {
        int got = take(chests(level, p, REACH), what, max);
        WorldData d = WorldData.get(level);
        if (got < max) for (BlockPos hub : Devices.hubs(level)) {
            got += take(chests(level, hub, REACH), what, max - got);
            if (got >= max) break;
        }
        if (got < max && d.core != null && DeadHorizon.isOverworld(level) && d.core.distSqr(p) < Math.pow(CoreBlock.radius(d.coreLevel) + 8, 2)) {
            int n = Math.min(max - got, d.countStored(what));
            if (n > 0) {
                d.takeStored(what, n);
                got += n;
            }
        }
        return got;
    }

    /** Called by every turret that eats something; fills up in time and cries when there is nothing left. */
    static void turret(ServerLevel s, BlockPos pos, SentryBlockEntity be) {
        SentryBlock.Kind k = be.kind();
        Item what = k.food();
        if (what == null) return;
        long t = s.getGameTime() + Math.floorMod(pos.asLong() * 31, 40);
        if (be.ammo <= 0 && t % 12 == 0) s.sendParticles(new DustParticleOptions(Vec3.fromRGB24(0xFF2020).toVector3f(), 1.6F), pos.getX() + 0.5, pos.getY() + 1.45, pos.getZ() + 0.5, 4, 0.12, 0.08, 0.12, 0);
        if (t % 40 != 0 || be.ammo > k.capacity / 2) return;
        int got = fetch(s, pos, what, (k.capacity - be.ammo) / k.each);
        if (got > 0) {
            be.ammo += got * k.each;
            be.setChanged();
            s.sendBlockUpdated(pos, be.getBlockState(), be.getBlockState(), 2);
            s.playSound(null, pos, ModSounds.get("gun.reload_in"), net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.1F);
            s.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5, 5, 0.3, 0.2, 0.3, 0);
        } else if (be.ammo <= 0 && be.shots > 0 && s.getGameTime() - cried > 1800 || be.ammo <= 0 && be.shots > 0 && s.getGameTime() < cried) {
            cried = s.getGameTime();
            WaveManager.say(s, Component.translatable("msg.deadhorizon.turret_dry", be.getBlockState().getBlock().getName(), pos.getX(), pos.getZ(), what.getDescription()).withStyle(ChatFormatting.RED));
        }
    }

    static void reset() {
        OPENED.clear();
        cried = -9999;
    }
}
