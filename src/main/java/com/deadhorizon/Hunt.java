package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Following the signs of the leaders through the open world, in any order. */
final class Hunt {
    /** One trail as it is saved with the world. */
    static final class Trail {
        int found;
        boolean dead;
        final BlockPos[] at = new BlockPos[5];
        @Nullable
        StoryData.Site lair;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("Found", found);
            t.putBoolean("Dead", dead);
            long[] a = new long[5];
            for (int i = 0; i < 5; i++) a[i] = at[i].asLong();
            t.putLongArray("At", a);
            if (lair != null) t.put("Lair", lair.save());
            return t;
        }

        static Trail load(CompoundTag t) {
            Trail r = new Trail();
            r.found = t.getInt("Found");
            r.dead = t.getBoolean("Dead");
            long[] a = t.getLongArray("At");
            for (int i = 0; i < 5; i++) r.at[i] = BlockPos.of(a[i]);
            if (t.contains("Lair")) r.lair = StoryData.Site.load(t.getCompound("Lair"));
            return r;
        }
    }

    private static final Set<String> SHOWN = new HashSet<>();
    /** The leader being fought right now. */
    static String fight = "";
    static int mist;
    private static final String DOG = "dhdog";

    private Hunt() {}

    static void clear() {
        SHOWN.clear();
        fight = "";
        mist = 0;
    }

    static void begin(ServerLevel l, StoryData s, String[] ids, BlockPos from) {
        double turn = l.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < ids.length; i++) {
            if (s.hunts.containsKey(ids[i])) continue;
            Trail t = new Trail();
            int dry = 99;
            for (int tries = 0; tries < 12 && dry > 0; tries++) { // rather a small detour than a swim
                double a = turn + (i + (tries % 2 == 0 ? 1 : -1) * tries * 0.07) * Math.PI * 2 / ids.length;
                BlockPos[] way = new BlockPos[5];
                for (int k = 0; k < 5; k++) {
                    double d = 62 + k * 52, b = a + (l.random.nextDouble() - 0.5) * 0.42;
                    way[k] = new BlockPos(from.getX() + (int) (Math.cos(b) * d), 0, from.getZ() + (int) (Math.sin(b) * d));
                }
                int wet = StoryMap.wet(l, way);
                if (wet < dry) {
                    dry = wet;
                    System.arraycopy(way, 0, t.at, 0, 5);
                }
            }
            s.hunts.put(ids[i], t);
        }
        book(l.getServer(), s);
    }

    static void book(MinecraftServer server, StoryData s) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) book(p, s);
    }

    static void book(ServerPlayer p, StoryData s) {
        List<Net.Page2> l = new ArrayList<>();
        s.hunts.forEach((id, t) -> l.add(new Net.Page2(id, t.found, t.dead, t.lair != null)));
        Net.to(p, new Net.Book(s.track, l));
    }

    // ---------------------------------------------------------------- one tick of the hunt

    /** @return the text for the goal, null when every trail is finished */
    @Nullable
    static String tick(MinecraftServer server, StoryData s, String[] ids, boolean kill, int time, List<ServerPlayer> all, String title) {
        ServerLevel l = server.overworld();
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : all) if (p.level() == l) here.add(p);
        int over = 0;
        for (String id : ids) if (s.hunts.get(id).dead) over++;
        if (over == ids.length) return null;
        if (here.isEmpty()) return title;
        if (!fight.isEmpty()) {
            Trail t = s.hunts.get(fight);
            if (Story.hunt()) {
                win(server, s, fight, t, here);
                fight = "";
            } else if (t.lair != null && here.stream().noneMatch(p -> near(p, t.lair, 90))) { // ran away: it goes back to sleep
                Story.dismiss();
                fight = "";
            }
            return "Hạ " + (fight.isEmpty() ? "đầu đàn" : Signs.ALL.get(fight).name());
        }
        String next = target(s, ids, here.get(0));
        Trail t = s.hunts.get(next);
        Signs.Leader b = Signs.ALL.get(next);
        if (time % 5 == 0) for (String id : ids) if (!s.hunts.get(id).dead) look(server, l, s, id, s.hunts.get(id), kill, here, time);
        if (t.dead) return title;
        ServerPlayer lead = here.get(0);
        BlockPos to = t.lair != null ? t.lair.center() : t.at[Math.min(4, t.found)];
        double far = Math.hypot(to.getX() - lead.getX(), to.getZ() - lead.getZ());
        if (time % 5 == 0) {
            Story.marker(t.lair != null ? Vec3.atCenterOf(to).add(0, 6, 0) : far < 42 && t.found < 5 ? new Vec3(to.getX() + 0.5, SHOWN.contains(next + t.found) ? to.getY() + 1.4 : lead.getEyeY(), to.getZ() + 0.5) : null);
            mist = 0;
            for (String id : ids) {
                Trail q = s.hunts.get(id);
                BlockPos c = q.lair != null ? q.lair.center() : q.at[4];
                if (!q.dead && Math.hypot(c.getX() - lead.getX(), c.getZ() - lead.getZ()) < 105) mist = Signs.ALL.get(id).mist();
            }
        }
        if (time % 40 == 0) dog(l, here, to);
        String way = dir(lead, to) + ", " + Math.max(10, (int) Math.round(far / 10) * 10) + " m";
        return (kill ? "Đầu đàn " + over + "/" + ids.length + ". " : "") + b.name() + ": " + (t.lair != null ? "hang ổ ở " + way : t.found + "/5 dấu hiệu, tìm tiếp ở " + way);
    }

    private static String dir(ServerPlayer p, BlockPos to) {
        String[] d = {"đông", "đông nam", "nam", "tây nam", "tây", "tây bắc", "bắc", "đông bắc"};
        return "hướng " + d[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(to.getZ() - p.getZ(), to.getX() - p.getX())) / 45), 8)];
    }

    /** The trail picked in the notebook, or the closest one. */
    private static String target(StoryData s, String[] ids, ServerPlayer p) {
        String best = null;
        double near = Double.MAX_VALUE;
        for (String id : ids) {
            Trail t = s.hunts.get(id);
            if (t.dead) continue;
            if (id.equals(s.track)) return id;
            BlockPos c = t.lair != null ? t.lair.center() : t.at[Math.min(4, t.found)];
            double d = p.distanceToSqr(c.getX(), p.getY(), c.getZ());
            if (d < near) {
                near = d;
                best = id;
            }
        }
        return best;
    }

    private static boolean near(ServerPlayer p, StoryData.Site site, int r) {
        var b = site.box();
        return p.getX() > b.minX() - r && p.getX() < b.maxX() + r && p.getZ() > b.minZ() - r && p.getZ() < b.maxZ() + r;
    }

    private static void look(MinecraftServer server, ServerLevel l, StoryData s, String id, Trail t, boolean kill, List<ServerPlayer> here, int time) {
        Signs.Leader b = Signs.ALL.get(id);
        if (t.found >= 5) {
            if (t.lair == null) reveal(server, l, s, id, t);
            if (t.lair == null) return;
            for (ServerPlayer p : here) {
                if (!near(p, t.lair, kill ? 6 : 14) || kill && b.lair().equals("black_lab") && p.getY() > t.lair.box().minY() + 12) continue;
                s.save = p.blockPosition();
                s.saveWorld = l.dimension();
                if (!kill) {
                    t.dead = true;
                    s.site = t.lair;
                    return;
                }
                fight = id;
                Story.leader(server, b, p);
                for (ServerPlayer o : here) Net.to(o, new Net.Title("Đầu đàn", b.name(), b.code()));
                return;
            }
            return;
        }
        BlockPos p = t.at[t.found];
        Signs.Sign g = b.signs().get(t.found);
        ServerPlayer close = null;
        double near = Double.MAX_VALUE;
        for (ServerPlayer q : here) {
            double d = Math.hypot(q.getX() - p.getX() - 0.5, q.getZ() - p.getZ() - 0.5);
            if (d < near) {
                near = d;
                close = q;
            }
        }
        if (close == null || near > 100) return;
        if (near < 60 && l.isLoaded(p) && SHOWN.add(id + t.found)) p = t.at[t.found] = build(l, id, g, p);
        if (g.kind().equals("amthanh") && time % 160 == 0) hear(l, b, p);
        if (!SHOWN.contains(id + t.found)) return;
        if (time % 10 == 0) {
            ParticleOptions k = switch (g.kind()) {
                case "mui" -> ParticleTypes.CAMPFIRE_COSY_SMOKE;
                case "amthanh" -> ParticleTypes.NOTE;
                case "moitruong" -> id.equals("kien") ? ParticleTypes.REVERSE_PORTAL : id.equals("brood") ? ParticleTypes.SPORE_BLOSSOM_AIR : ParticleTypes.ASH;
                default -> ParticleTypes.END_ROD;
            };
            l.sendParticles(k, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, g.kind().equals("moitruong") ? 20 : 2, g.kind().equals("moitruong") ? 5 : 0.2, 0.5, g.kind().equals("moitruong") ? 5 : 0.2, 0.01);
        }
        ServerPlayer by = null;
        for (ServerPlayer q : here) {
            double d = q.position().distanceTo(Vec3.atBottomCenterOf(p));
            boolean seen = d < (g.kind().equals("moitruong") ? 9 : 4);
            if (g.kind().equals("mui") && !seen) { // through binoculars from afar, or by the dog
                boolean glass = q.isUsingItem() && q.getUseItem().is(DeadHorizon.BINOCULARS.get());
                seen = glass && d < 75 && q.getLookAngle().dot(Vec3.atCenterOf(p).subtract(q.getEyePosition()).normalize()) > 0.97 || !l.getEntitiesOfClass(Wolf.class, new AABB(p).inflate(6), w -> w.getTags().contains(DOG)).isEmpty();
            }
            if (seen) by = q;
        }
        if (by == null) return;
        t.found++;
        by.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, 0.8F);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            Net.to(o, new Net.Title("Dấu hiệu " + t.found + "/5 · " + g.label(), g.title(), b.code()));
            o.playNotifySound(ModSounds.get("ping"), SoundSource.PLAYERS, 0.7F, 0.7F);
            if (t.found == 1 || t.found == 3) o.displayClientMessage(Component.literal(t.found == 1 ? "Sổ Tay (J): đã có hồ sơ mới" : "Sổ Tay (J): đã biết ĐIỂM YẾU của nó!").withStyle(ChatFormatting.GOLD), false);
        }
        Story.bark(server, "", g.text());
        s.track = id;
        WorldData.get(l).setDirty();
        book(server, s);
    }

    private static void hear(ServerLevel l, Signs.Leader b, BlockPos p) {
        if (b.sound().equals("music")) Story.music(l, Vec3.atCenterOf(p), 4F);
        else for (int i = 0; i < 1; i++) l.playSound(null, p, ModSounds.get(b.sound()), SoundSource.HOSTILE, 5F, b.pitch());
    }

    private static void reveal(MinecraftServer server, ServerLevel l, StoryData s, String id, Trail t) {
        Signs.Leader b = Signs.ALL.get(id);
        for (Trail o : s.hunts.values()) if (o.lair != null && o.lair.name().equals(b.lair())) return;
        var box = StoryMap.build(l, b.lair(), t.at[4], 70, 170);
        if (box == null) return;
        t.lair = new StoryData.Site(b.lair(), Level.OVERWORLD, box);
        WorldData d = WorldData.get(l);
        BlockPos c = t.lair.center();
        d.pois.add(new Pois.Poi(b.lair(), c.getX(), c.getZ(), true, "overworld"));
        d.setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.sendPois(p, d, "");
            Net.to(p, new Net.Title("Đã khoanh vùng hang ổ", b.name(), "Mở bản đồ M để xem"));
            p.playNotifySound(ModSounds.get("core.level"), SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        Story.bark(server, "", b.notes().get(100));
        book(server, s);
    }

    private static void win(MinecraftServer server, StoryData s, String id, Trail t, List<ServerPlayer> here) {
        Signs.Leader b = Signs.ALL.get(id);
        t.dead = true;
        ItemStack gene = new ItemStack(DeadHorizon.GENE_CORE.get());
        gene.setHoverName(Component.literal("Mẫu gen: " + b.gene()).withStyle(ChatFormatting.AQUA));
        gene.getOrCreateTag().putBoolean("DhStory", true);
        ServerPlayer p = here.get(0);
        if (!p.getInventory().add(gene)) p.drop(gene, false);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            Net.to(o, new Net.Title("Đã lấy mẫu gen", b.gene(), b.name() + " đã ngã xuống"));
            o.playNotifySound(ModSounds.get("victory"), SoundSource.MASTER, 0.7F, 1.1F);
            o.heal(20F);
        }
        s.track = "";
        s.save = p.blockPosition();
        s.saveWorld = p.level().dimension();
        WorldData.get(p.serverLevel()).setDirty();
        book(server, s);
    }

    /** For the host when a sign cannot be reached: one step further. */
    static void force(MinecraftServer server, StoryData s, String[] ids, List<ServerPlayer> all) {
        String id = target(s, ids, all.get(0));
        if (id == null) return;
        Trail t = s.hunts.get(id);
        if (t.found < 5) t.found++;
        else {
            Story.dismiss();
            fight = "";
            win(server, s, id, t, all);
        }
        book(server, s);
    }

    // ---------------------------------------------------------------- things in the world

    /** Something to look at where the sign is, on dry ground close to the planned place. */
    private static BlockPos build(ServerLevel l, String id, Signs.Sign g, BlockPos want) {
        BlockPos p = null;
        for (int r = 0; r < 22 && p == null; r += 3)
            for (int k = 0; k < 8 && p == null; k++) {
                BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, want.offset((int) (Math.cos(k * 0.785) * r), 0, (int) (Math.sin(k * 0.785) * r)));
                if (l.getFluidState(q.below()).isEmpty() && l.getBlockState(q.below()).isSolidRender(l, q.below())) p = q;
            }
        if (p == null) p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, want);
        switch (g.kind()) {
            case "vatly" -> {
                switch (id) {
                    case "conductor" -> {
                        for (int i = -5; i <= 5; i++) {
                            int bend = (int) Math.round(Math.sin(i * 0.9) * 1.6);
                            put(l, p.offset(i, 0, bend), i % 2 == 0 ? Blocks.IRON_BARS : Blocks.CHAIN);
                            ground(l, p.offset(i, -1, bend), Blocks.GRAVEL);
                        }
                        put(l, p.offset(2, 0, 3), Blocks.BROWN_WOOL);
                        put(l, p.offset(-3, 0, 3), Blocks.RED_WOOL);
                    }
                    case "siren" -> {
                        for (int y = 0; y < 6; y++) put(l, p.above(y).east(2), y % 2 == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_LOG);
                        put(l, p.offset(3, 4, 0), Blocks.WHITE_WOOL);
                        put(l, p.offset(3, 3, 0), Blocks.PINK_WOOL);
                    }
                    case "colossus" -> {
                        for (int i = -6; i <= 6; i++) {
                            ground(l, p.offset(i, -1, 1), Blocks.COARSE_DIRT);
                            put(l, p.offset(i, 0, 1), i % 3 == 0 ? Blocks.CHAIN : Blocks.AIR);
                        }
                        for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) put(l, p.offset(i, 0, 3 + k), (i + k) % 3 == 0 ? Blocks.IRON_BLOCK : Blocks.GREEN_TERRACOTTA);
                    }
                    case "brood" -> {
                        for (int i = 0; i < 22; i++) {
                            double a = i * 0.6, r = 1 + i * 0.22;
                            BlockPos q = p.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                            ground(l, q.below(), i % 3 == 0 ? Blocks.SCULK : Blocks.MOSS_BLOCK);
                            if (i % 4 == 0) put(l, q, Blocks.DEAD_BUSH);
                        }
                    }
                    default -> {
                        for (int i = -3; i <= 3; i++) for (int y = 0; y < 3; y++) put(l, p.offset(i, y, 2), Blocks.LIGHT_GRAY_CONCRETE);
                        for (int i = -3; i <= 3; i += 2) for (int y = 0; y < 3; y += 2) l.setBlock(p.offset(i, y, 1), DeadHorizon.POSTER.get().defaultBlockState(), 3);
                    }
                }
            }
            case "mui" -> {
                for (int i = 0; i < 9; i++) if (l.getBlockState(p.offset(i - 4, 0, i % 2)).isAir()) l.setBlock(p.offset(i - 4, 0, i % 2), DeadHorizon.BLOOD_STAIN.get().defaultBlockState(), 2);
                put(l, p.north(), id.equals("brood") ? Blocks.SLIME_BLOCK : Blocks.CAMPFIRE);
            }
            case "amthanh" -> put(l, p.north(), id.equals("kien") ? Blocks.JUKEBOX : Blocks.NOTE_BLOCK);
            case "congdong" -> {
                for (int i = -1; i <= 1; i++) for (int y = 0; y < 3; y++) put(l, p.offset(i, y, -1), Blocks.SPRUCE_PLANKS);
                String[] w = g.text().replace("\"", "").split(" ");
                List<String> rows = new ArrayList<>(List.of(""));
                for (String x : w) {
                    int e = rows.size() - 1;
                    if ((rows.get(e) + " " + x).length() > 15) {
                        if (rows.size() == 4) break;
                        rows.add(x);
                    } else rows.set(e, (rows.get(e) + " " + x).strip());
                }
                StoryMap.plaque(l, p.above(), rows.toArray(new String[0]));
                put(l, p.offset(1, 0, 0), Blocks.LANTERN);
                l.setBlock(p.offset(-1, 0, 0), DeadHorizon.REMAINS.get().defaultBlockState(), 2);
            }
            default -> {
                for (int i = 0; i < 10; i++) {
                    BlockPos q = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.offset(l.random.nextInt(11) - 5, 0, l.random.nextInt(11) - 5));
                    ground(l, q.below(), id.equals("brood") ? Blocks.MUD : id.equals("kien") ? Blocks.SOUL_SOIL : Blocks.GRAVEL);
                }
                put(l, p.north(), Blocks.SOUL_LANTERN);
            }
        }
        if (!g.kind().equals("moitruong")) Story.thing(l, p, new ItemStack(DeadHorizon.NOTE.get()));
        return p;
    }

    private static void put(ServerLevel l, BlockPos p, Block b) {
        BlockState now = l.getBlockState(p);
        if (now.isAir() || now.canBeReplaced()) l.setBlock(p, b.defaultBlockState(), 3);
    }

    private static void ground(ServerLevel l, BlockPos p, Block b) {
        if (l.getBlockState(p).isSolidRender(l, p)) l.setBlock(p, b.defaultBlockState(), 2);
    }

    // ---------------------------------------------------------------- the dog

    static void giveDog(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        if (!l.getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(48), w -> w.getTags().contains(DOG)).isEmpty()) return;
        Wolf w = EntityType.WOLF.create(l);
        if (w == null) return;
        w.moveTo(p.getX() + 1, p.getY(), p.getZ() + 1, p.getYRot(), 0F);
        w.tame(p);
        w.setOrderedToSit(false);
        w.setCustomName(Component.literal("Bông"));
        w.setCustomNameVisible(true);
        w.setCollarColor(net.minecraft.world.item.DyeColor.ORANGE);
        w.addTag(DOG);
        w.setInvulnerable(true);
        w.setPersistenceRequired();
        l.addFreshEntity(w);
    }

    /** Sniffs towards the next sign and leaves a faint line of light. */
    private static void dog(ServerLevel l, Collection<ServerPlayer> here, BlockPos to) {
        for (ServerPlayer p : here) {
            List<Wolf> w = l.getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(16), d -> d.getTags().contains(DOG));
            if (w.isEmpty()) {
                if (p == here.iterator().next() && p.onGround() && p.getVehicle() == null) giveDog(p);
                continue;
            }
            Vec3 a = w.get(0).position().add(0, 0.4, 0), way = new Vec3(to.getX() + 0.5 - a.x, 0, to.getZ() + 0.5 - a.z).normalize();
            for (int i = 1; i < 14; i++) {
                Vec3 q = a.add(way.scale(i));
                BlockPos g = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(q));
                double y = Math.abs(g.getY() - a.y) < 4 ? g.getY() + 0.3 : q.y;
                l.sendParticles(ParticleTypes.WAX_ON, q.x, y, q.z, 2, 0.08, 0.05, 0.08, 0);
            }
            w.get(0).getLookControl().setLookAt(a.x + way.x * 6, a.y, a.z + way.z * 6);
            if (l.random.nextInt(5) == 0) l.playSound(null, w.get(0).blockPosition(), SoundEvents.WOLF_AMBIENT, SoundSource.NEUTRAL, 0.6F, 1.1F);
            return;
        }
    }
}
