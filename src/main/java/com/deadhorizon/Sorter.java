package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Knows every chest around it: puts things where their kind already lies, finds them again and tidies up. */
public class Sorter extends Block {
    private static final int REACH = 20, HIGH = 12, MOST = 500;
    /** What each player was shown last, so that a click names a line of that list. */
    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    private record Seen(BlockPos at, List<ItemStack> lines) {}

    /** One chest, or the shared storage of the core when pos is null. */
    private record Box(Container c, BlockPos pos) {}

    public Sorter(Properties p) {
        super(p);
    }

    static void reset() {
        SEEN.clear();
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) show(sp, p, true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // ---------------------------------------------------------------- what lies on top is put away

    @Override
    public void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(p, this, 20);
    }

    @Override
    public void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        level.scheduleTick(p, this, 20);
        List<ItemEntity> l = level.getEntitiesOfClass(ItemEntity.class, new AABB(p.above()), e -> e.isAlive() && e.getAge() > 10);
        if (l.isEmpty()) return;
        List<Box> boxes = boxes(level, p);
        boolean any = false;
        for (ItemEntity e : l) {
            ItemStack left = put(boxes, e.getItem().copy());
            if (left.getCount() == e.getItem().getCount()) continue;
            any = true;
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
        if (any) done(level, p);
    }

    private static void done(ServerLevel level, BlockPos p) {
        level.playSound(null, p, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0);
    }

    // ---------------------------------------------------------------- the chests

    private static List<Box> boxes(ServerLevel level, BlockPos p) {
        List<Box> out = new ArrayList<>();
        for (int cx = (p.getX() - REACH) >> 4; cx <= (p.getX() + REACH) >> 4; cx++) for (int cz = (p.getZ() - REACH) >> 4; cz <= (p.getZ() + REACH) >> 4; cz++) {
            LevelChunk c = level.getChunkSource().getChunkNow(cx, cz);
            if (c == null) continue;
            for (Map.Entry<BlockPos, BlockEntity> e : c.getBlockEntities().entrySet()) {
                BlockPos q = e.getKey();
                BlockEntity be = e.getValue();
                if (!(be instanceof ChestBlockEntity) && !(be instanceof BarrelBlockEntity) || be.isRemoved()) continue;
                if (Math.abs(q.getX() - p.getX()) > REACH || Math.abs(q.getZ() - p.getZ()) > REACH || Math.abs(q.getY() - p.getY()) > HIGH) continue;
                if (be.saveWithoutMetadata().contains("LootTable") || be.saveWithoutMetadata().contains("Lock")) continue; // a chest of the ruins, or a locked one
                out.add(new Box((Container) be, q.immutable()));
            }
        }
        out.sort(Comparator.<Box>comparingInt(b -> b.pos.getY()).thenComparingInt(b -> b.pos.getX()).thenComparingInt(b -> b.pos.getZ()));
        WorldData d = WorldData.get(level);
        if (d.core != null && DeadHorizon.isOverworld(level) && d.core.distSqr(p) < 48 * 48) out.add(new Box(d.storage, null));
        return out;
    }

    /** Guns, rounds, medicine, armour, tools, food, things of this mod, stone and wood, the rest. */
    static int group(ItemStack s) {
        Item i = s.getItem();
        String id = BuiltInRegistries.ITEM.getKey(i).getPath();
        if (i instanceof GunItem) return 0;
        for (GunType g : GunType.values()) if (i == g.ammo.get()) return 1;
        if (i instanceof GearItems.Throw) return 1;
        if (i instanceof MedItem) return 2;
        if (i instanceof ArmorItem) return 3;
        if (i instanceof TieredItem || i.getMaxDamage() > 0) return 4;
        if (i.isEdible()) return 5;
        if (BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(DeadHorizon.ID)) return i instanceof BlockItem ? 7 : 6;
        if (i instanceof BlockItem) return 9;
        if (id.contains("ingot") || id.contains("raw_") || id.contains("nugget") || id.contains("diamond") || id.contains("coal") || id.contains("emerald") || id.contains("redstone") || id.contains("lapis")) return 8;
        return 10;
    }

    private static final Comparator<ItemStack> ORDER = Comparator.<ItemStack>comparingInt(Sorter::group)
            .thenComparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString()).thenComparing(s -> -Arms.rarity(s)).thenComparing(s -> -Arms.level(s)).thenComparing(s -> -s.getCount());

    /** @return what did not fit anywhere */
    private static ItemStack put(List<Box> boxes, ItemStack s) {
        int g = group(s);
        for (int step = 0; step < 4 && !s.isEmpty(); step++) {
            Box best = null;
            int most = 0;
            for (Box b : boxes) {
                int same = 0, kin = 0, other = 0;
                for (int i = 0; i < b.c.getContainerSize(); i++) {
                    ItemStack x = b.c.getItem(i);
                    if (x.isEmpty()) continue;
                    if (x.is(s.getItem())) same++;
                    else if (group(x) == g) kin++;
                    else other++;
                }
                // first where the same thing lies, then where its kind lies, then an empty chest, then anywhere
                if (step == 0) {
                    if (same > 0) s = fill(b.c, s);
                    if (s.isEmpty()) return s;
                    continue;
                }
                if (b.pos == null && step < 3 || !free(b.c)) continue;
                int score = step == 1 ? kin : step == 2 ? same + kin + other == 0 ? 1 : 0 : b.pos == null ? 1 : 2;
                if (score > most) {
                    most = score;
                    best = b;
                }
            }
            if (step > 0 && best != null) {
                int before = s.getCount();
                s = fill(best.c, s);
                if (!s.isEmpty() && s.getCount() < before) step--; // the next one of that kind
            }
        }
        return s;
    }

    private static boolean free(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).isEmpty()) return true;
        return false;
    }

    private static ItemStack fill(Container c, ItemStack s) {
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < c.getContainerSize() && !s.isEmpty(); i++) {
            ItemStack x = c.getItem(i);
            if (pass == 0 && !x.isEmpty() && ItemStack.isSameItemSameTags(x, s)) {
                int n = Math.min(s.getCount(), Math.min(c.getMaxStackSize(), x.getMaxStackSize()) - x.getCount());
                if (n <= 0) continue;
                x.grow(n);
                s.shrink(n);
                c.setChanged();
            } else if (pass == 1 && x.isEmpty() && c.canPlaceItem(i, s)) c.setItem(i, s.split(Math.min(s.getCount(), Math.min(c.getMaxStackSize(), s.getMaxStackSize()))));
        }
        return s;
    }

    // ---------------------------------------------------------------- the screen

    /** The list of everything in reach. */
    private static void show(ServerPlayer p, BlockPos at, boolean open) {
        List<ItemStack> lines = new ArrayList<>();
        List<Integer> count = new ArrayList<>();
        Map<Item, List<Integer>> known = new HashMap<>();
        List<Box> boxes = boxes(p.serverLevel(), at);
        for (Box b : boxes) for (int i = 0; i < b.c.getContainerSize(); i++) {
            ItemStack s = b.c.getItem(i);
            if (s.isEmpty()) continue;
            int line = -1;
            for (int k : known.computeIfAbsent(s.getItem(), x -> new ArrayList<>())) if (ItemStack.isSameItemSameTags(lines.get(k), s)) line = k;
            if (line < 0) {
                if (lines.size() >= MOST) continue;
                known.get(s.getItem()).add(lines.size());
                lines.add(s.copyWithCount(1));
                count.add(s.getCount());
            } else count.set(line, count.get(line) + s.getCount());
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) order.add(i);
        order.sort((a, b) -> ORDER.compare(lines.get(a), lines.get(b)));
        List<ItemStack> l = new ArrayList<>();
        List<ItemStack> look = new ArrayList<>();
        List<Integer> n = new ArrayList<>();
        for (int i : order) {
            l.add(lines.get(i));
            look.add(slim(lines.get(i)));
            n.add(count.get(i));
        }
        SEEN.put(p.getUUID(), new Seen(at.immutable(), l));
        Net.to(p, new Net.Stock(look, n, (int) boxes.stream().filter(b -> b.pos != null).count(), open));
    }

    /** Full bags and written books stay on the server, only their picture and name travel. */
    private static ItemStack slim(ItemStack s) {
        if (!s.hasTag() || s.getTag().sizeInBytes() < 1500) return s;
        ItemStack x = new ItemStack(s.getItem());
        x.setHoverName(s.getHoverName());
        return x;
    }

    /** 0 take a stack, 1 take one, 2 show where, 3 put the bag away, 4 tidy every chest. */
    static void act(ServerPlayer p, int action, int line) {
        Seen seen = SEEN.get(p.getUUID());
        ServerLevel level = p.serverLevel();
        if (seen == null || p.isSpectator() || Downed.is(p) || p.blockPosition().distSqr(seen.at) > 64 || !(level.getBlockState(seen.at).getBlock() instanceof Sorter)) return;
        List<Box> boxes = boxes(level, seen.at);
        if (action <= 2) {
            if (line < 0 || line >= seen.lines.size()) return;
            ItemStack what = seen.lines.get(line);
            if (action == 2) {
                Set<BlockPos> at = new LinkedHashSet<>();
                boolean core = false;
                for (Box b : boxes) for (int i = 0; i < b.c.getContainerSize(); i++) if (ItemStack.isSameItemSameTags(b.c.getItem(i), what)) {
                    if (b.pos == null) core = true;
                    else at.add(b.pos);
                }
                BlockPos c = WorldData.get(level).core;
                if (core && c != null) at.add(c);
                Net.to(p, new Net.Glow(new ArrayList<>(at), what.getHoverName()));
                return;
            }
            take(p, boxes, what, action == 1 ? 1 : what.getMaxStackSize());
        } else if (action == 3) {
            int n = 0;
            for (int i = Inventory.getSelectionSize(); i < p.getInventory().items.size(); i++) {
                ItemStack s = p.getInventory().items.get(i);
                if (s.isEmpty() || s.getItem() instanceof BackpackItem) continue;
                ItemStack left = put(boxes, s.copy());
                n += s.getCount() - left.getCount();
                p.getInventory().items.set(i, left);
            }
            p.getInventory().setChanged();
            p.displayClientMessage(Component.translatable("msg.deadhorizon.sorted", n).withStyle(ChatFormatting.GREEN), true);
            if (n > 0) done(level, seen.at);
        } else if (action == 4) {
            tidy(boxes);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.tidied").withStyle(ChatFormatting.GREEN), true);
            done(level, seen.at);
        }
        p.inventoryMenu.broadcastChanges();
        show(p, seen.at, false);
    }

    private static void take(ServerPlayer p, List<Box> boxes, ItemStack what, int want) {
        int n = 0;
        // never more than fits, so nothing has to go back
        int room = 0;
        for (ItemStack s : p.getInventory().items) room += s.isEmpty() ? what.getMaxStackSize() : ItemStack.isSameItemSameTags(s, what) ? Math.max(0, s.getMaxStackSize() - s.getCount()) : 0;
        want = Math.min(want, room);
        if (want <= 0) {
            p.displayClientMessage(Component.translatable("msg.deadhorizon.bag_full"), true);
            return;
        }
        for (Box b : boxes) for (int i = 0; i < b.c.getContainerSize() && n < want; i++) {
            ItemStack s = b.c.getItem(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameTags(s, what)) continue;
            n += b.c.removeItem(i, want - n).getCount();
        }
        if (n == 0) return;
        ItemStack s = what.copyWithCount(n);
        if (!p.getInventory().add(s) || !s.isEmpty()) p.drop(s, false);
        p.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
    }

    /** Everything out, stacked, ordered by kind and back in. Every kind starts in a chest of its own while there are enough. */
    private static void tidy(List<Box> all) {
        List<Container> c = new ArrayList<>();
        List<ItemStack> l = new ArrayList<>();
        for (Box b : all) if (b.pos != null) {
            c.add(b.c);
            for (int i = 0; i < b.c.getContainerSize(); i++) if (!b.c.getItem(i).isEmpty()) l.add(b.c.getItem(i).copy());
        }
        if (c.isEmpty()) return;
        List<ItemStack> s = merge(l);
        int size = 0, need = 0, last = -1, used = 0;
        for (Container x : c) size = Math.max(size, x.getContainerSize());
        for (ItemStack x : s) { // how many chests it takes when kinds do not share
            if (group(x) != last) {
                need += used > 0 ? 1 : 0;
                used = 0;
                last = group(x);
            } else if (used >= 27) {
                need++;
                used = 0;
            }
            used++;
        }
        boolean apart = need + 1 <= c.size() && c.stream().allMatch(x -> x.getContainerSize() >= 27);
        for (Container x : c) for (int i = 0; i < x.getContainerSize(); i++) x.setItem(i, ItemStack.EMPTY);
        int box = 0, slot = 0;
        last = s.isEmpty() ? 0 : group(s.get(0));
        for (ItemStack x : s) {
            if (slot >= (apart ? 27 : c.get(box).getContainerSize()) || apart && group(x) != last) {
                box++;
                slot = 0;
            }
            last = group(x);
            c.get(box).setItem(slot++, x);
        }
        for (Container x : c) x.setChanged();
    }

    /** Equal things on as few stacks as possible, in order. Never more stacks than before. */
    static List<ItemStack> merge(List<ItemStack> l) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : l) {
            for (ItemStack x : out) {
                if (s.isEmpty()) break;
                if (!ItemStack.isSameItemSameTags(x, s) || x.getCount() >= x.getMaxStackSize()) continue;
                int n = Math.min(s.getCount(), x.getMaxStackSize() - x.getCount());
                x.grow(n);
                s.shrink(n);
            }
            if (!s.isEmpty()) out.add(s);
        }
        out.sort(ORDER);
        return out;
    }

    // ---------------------------------------------------------------- the button on every chest

    /** How many slots of this window belong to the box, 0 when it is no box. */
    public static int size(AbstractContainerMenu m) {
        return m instanceof ChestMenu || m instanceof ShulkerBoxMenu || m instanceof BackpackItem.Menu ? m.slots.size() - 36 : 0;
    }

    static void open(ServerPlayer p) {
        AbstractContainerMenu m = p.containerMenu;
        int n = size(m);
        if (n <= 0 || !m.stillValid(p) || p.isSpectator()) return;
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Slot s = m.slots.get(i);
            if (!s.mayPickup(p) || s.hasItem() && !s.mayPlace(s.getItem())) return;
        }
        for (int i = 0; i < n; i++) if (m.slots.get(i).hasItem()) l.add(m.slots.get(i).getItem().copy());
        List<ItemStack> s = merge(l);
        for (int i = 0; i < n; i++) m.slots.get(i).set(i < s.size() ? s.get(i) : ItemStack.EMPTY);
        m.broadcastChanges();
        p.playNotifySound(SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.6F, 1.3F);
    }
}
