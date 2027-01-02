package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "14";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(DeadHorizon.rl("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {}

    // ---- client to server ----
    public record Fire(boolean aiming) {
        void write(FriendlyByteBuf b) { b.writeBoolean(aiming); }
        static Fire read(FriendlyByteBuf b) { return new Fire(b.readBoolean()); }
    }

    public record Reload() {
        void write(FriendlyByteBuf b) {}
        static Reload read(FriendlyByteBuf b) { return new Reload(); }
    }

    public record Craft(int index, BlockPos pos) {
        void write(FriendlyByteBuf b) { b.writeVarInt(index); b.writeBlockPos(pos); }
        static Craft read(FriendlyByteBuf b) { return new Craft(b.readVarInt(), b.readBlockPos()); }
    }

    public record CoreAction(int action) {
        void write(FriendlyByteBuf b) { b.writeVarInt(action); }
        static CoreAction read(FriendlyByteBuf b) { return new CoreAction(b.readVarInt()); }
    }

    // ---- server to client ----
    public record State(boolean hasCore, BlockPos core, int coreLevel, int coreHp, int turrets, int day, int tier, int phase, int zombies,
                        int noise, int infection, int pause, int vaccine, int nextWaveDay, boolean nextBoss,
                        String mate, float mateHp, float mateMax, int mateDistance, boolean mateDown, int mateX, int mateZ,
                        int downed, int revive, int mateRevive, boolean hasDrop, int dropX, int dropZ, int nextSize,
                        int waveDir, int critical, int power, int load, int boss, int bosses, boolean won, int difficulty, boolean host, int round, int light) {
        void write(FriendlyByteBuf b) {
            b.writeBoolean(hasCore);
            b.writeBlockPos(core);
            b.writeVarInt(coreLevel);
            b.writeVarInt(coreHp);
            b.writeVarInt(turrets);
            b.writeVarInt(day);
            b.writeVarInt(tier);
            b.writeVarInt(phase);
            b.writeVarInt(zombies);
            b.writeVarInt(noise);
            b.writeVarInt(infection);
            b.writeVarInt(pause);
            b.writeVarInt(vaccine);
            b.writeVarInt(nextWaveDay);
            b.writeBoolean(nextBoss);
            b.writeUtf(mate);
            b.writeFloat(mateHp);
            b.writeFloat(mateMax);
            b.writeVarInt(mateDistance);
            b.writeBoolean(mateDown);
            b.writeInt(mateX);
            b.writeInt(mateZ);
            b.writeVarInt(downed);
            b.writeVarInt(revive);
            b.writeVarInt(mateRevive);
            b.writeBoolean(hasDrop);
            b.writeInt(dropX);
            b.writeInt(dropZ);
            b.writeVarInt(nextSize);
            b.writeInt(waveDir);
            b.writeVarInt(critical);
            b.writeVarInt(power);
            b.writeVarInt(load);
            b.writeVarInt(boss);
            b.writeVarInt(bosses);
            b.writeBoolean(won);
            b.writeVarInt(difficulty);
            b.writeBoolean(host);
            b.writeVarInt(round);
            b.writeVarInt(light);
        }

        static State read(FriendlyByteBuf b) {
            return new State(b.readBoolean(), b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(),
                    b.readUtf(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(), b.readVarInt(),
                    b.readInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt());
        }
    }

    /** What the shared storage holds, by item. Empty outside the base. */
    public record Storage(Map<Item, Integer> items) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(items.size());
            items.forEach((i, n) -> {
                b.writeVarInt(Item.getId(i));
                b.writeVarInt(n);
            });
        }

        static Storage read(FriendlyByteBuf b) {
            Map<Item, Integer> m = new HashMap<>();
            for (int n = b.readVarInt(); n > 0; n--) m.put(Item.byId(b.readVarInt()), b.readVarInt());
            return new Storage(m);
        }
    }

    public record Places(List<Pois.Poi> list, String news) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(news);
            b.writeVarInt(list.size());
            for (Pois.Poi p : list) {
                b.writeUtf(p.found ? p.id : "");
                b.writeInt(p.x);
                b.writeInt(p.z);
                b.writeUtf(p.dim);
            }
        }

        static Places read(FriendlyByteBuf b) {
            String news = b.readUtf();
            List<Pois.Poi> l = new ArrayList<>();
            for (int n = b.readVarInt(); n > 0; n--) {
                String id = b.readUtf();
                l.add(new Pois.Poi(id, b.readInt(), b.readInt(), !id.isEmpty(), b.readUtf()));
            }
            return new Places(l, news);
        }
    }

    /** A new round of the night. */
    public record Round(int number, int zombies, boolean boss) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(number);
            b.writeVarInt(zombies);
            b.writeBoolean(boss);
        }

        static Round read(FriendlyByteBuf b) {
            return new Round(b.readVarInt(), b.readVarInt(), b.readBoolean());
        }
    }

    public record Hit(boolean head, boolean kill) {
        void write(FriendlyByteBuf b) { b.writeBoolean(head); b.writeBoolean(kill); }
        static Hit read(FriendlyByteBuf b) { return new Hit(b.readBoolean(), b.readBoolean()); }
    }

    /** One player's line on the summary screen. */
    public record Row(String name, int kills, int heads, int revives, int downs, int deaths) {}

    public record End(boolean won, int night, int bosses, int best, int wins, List<Row> rows) {
        void write(FriendlyByteBuf b) {
            b.writeBoolean(won);
            b.writeVarInt(night);
            b.writeVarInt(bosses);
            b.writeVarInt(best);
            b.writeVarInt(wins);
            b.writeCollection(rows, (o, r) -> {
                o.writeUtf(r.name);
                o.writeVarInt(r.kills);
                o.writeVarInt(r.heads);
                o.writeVarInt(r.revives);
                o.writeVarInt(r.downs);
                o.writeVarInt(r.deaths);
            });
        }

        static End read(FriendlyByteBuf b) {
            return new End(b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readList(i -> new Row(i.readUtf(), i.readVarInt(), i.readVarInt(), i.readVarInt(), i.readVarInt(), i.readVarInt())));
        }
    }

    /** kind 0 = place, 1 = enemy, 2 = loot. The position is ignored on the way up. */
    public record Ping(net.minecraft.world.phys.Vec3 at, int kind, String who) {
        void write(FriendlyByteBuf b) {
            b.writeDouble(at.x);
            b.writeDouble(at.y);
            b.writeDouble(at.z);
            b.writeVarInt(kind);
            b.writeUtf(who);
        }

        static Ping read(FriendlyByteBuf b) {
            return new Ping(new net.minecraft.world.phys.Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readVarInt(), b.readUtf());
        }
    }

    /** 0 = mark what I look at, 1 = flashlight, 10..12 = difficulty (host only) */
    public record Key(int id) {
        void write(FriendlyByteBuf b) { b.writeVarInt(id); }
        static Key read(FriendlyByteBuf b) { return new Key(b.readVarInt()); }
    }

    /** Glowing lines from a shooter to everything the shot reached. */
    public record Beam(int shooter, net.minecraft.world.phys.Vec3 from, List<net.minecraft.world.phys.Vec3> ends, int color, float width) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(shooter + 1);
            vec(b, from);
            b.writeCollection(ends, Net::vec);
            b.writeInt(color);
            b.writeFloat(width);
        }

        static Beam read(FriendlyByteBuf b) {
            return new Beam(b.readVarInt() - 1, vec(b), b.readList(Net::vec), b.readInt(), b.readFloat());
        }
    }

    public record Burst(net.minecraft.world.phys.Vec3 at, int style, int color, float size) {
        void write(FriendlyByteBuf b) {
            vec(b, at);
            b.writeVarInt(style);
            b.writeInt(color);
            b.writeFloat(size);
        }

        static Burst read(FriendlyByteBuf b) {
            return new Burst(vec(b), b.readVarInt(), b.readInt(), b.readFloat());
        }
    }

    private static void vec(FriendlyByteBuf b, net.minecraft.world.phys.Vec3 v) {
        b.writeFloat((float) v.x);
        b.writeFloat((float) v.y);
        b.writeFloat((float) v.z);
    }

    private static net.minecraft.world.phys.Vec3 vec(FriendlyByteBuf b) {
        return new net.minecraft.world.phys.Vec3(b.readFloat(), b.readFloat(), b.readFloat());
    }

    public static void beam(ServerLevel level, int shooter, net.minecraft.world.phys.Vec3 from, List<net.minecraft.world.phys.Vec3> ends, int color, float width) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(from.x, from.y, from.z, 72, level.dimension())), new Beam(shooter, from, ends, color, width));
    }

    public static void burst(ServerLevel level, net.minecraft.world.phys.Vec3 at, int style, int color, float size) {
        CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(at.x, at.y, at.z, 64, level.dimension())), new Burst(at, style, color, size));
    }

    /** Sets the pink destination marker; an empty place clears it. */
    public record Way(int x, int z, String place) {
        void write(FriendlyByteBuf b) {
            b.writeInt(x);
            b.writeInt(z);
            b.writeUtf(place);
        }

        static Way read(FriendlyByteBuf b) {
            return new Way(b.readInt(), b.readInt(), b.readUtf());
        }
    }

    // ---- story

    /** What the story wants from the players right now. */
    public record Tale(int mode, int chapter, String title, String kiet, String db, String goal, int left, float progress, boolean marked, net.minecraft.world.phys.Vec3 marker, boolean scene, boolean fade, boolean done, int mist) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(mode);
            b.writeVarInt(chapter);
            b.writeUtf(title);
            b.writeUtf(kiet);
            b.writeUtf(db);
            b.writeUtf(goal);
            b.writeVarInt(left);
            b.writeFloat(progress);
            b.writeBoolean(marked);
            vec(b, marker);
            b.writeBoolean(scene);
            b.writeBoolean(fade);
            b.writeBoolean(done);
            b.writeVarInt(mist);
        }

        static Tale read(FriendlyByteBuf b) {
            return new Tale(b.readVarInt(), b.readVarInt(), b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readVarInt(), b.readFloat(), b.readBoolean(), vec(b), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt());
        }
    }

    public record Page2(String id, int found, boolean dead, boolean lair) {}

    /** The notebook: how much is known about each leader. */
    public record Book(String track, List<Page2> pages) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(track);
            b.writeCollection(pages, (o, p) -> {
                o.writeUtf(p.id);
                o.writeVarInt(p.found);
                o.writeBoolean(p.dead);
                o.writeBoolean(p.lair);
            });
        }

        static Book read(FriendlyByteBuf b) {
            return new Book(b.readUtf(), b.readList(i -> new Page2(i.readUtf(), i.readVarInt(), i.readBoolean(), i.readBoolean())));
        }
    }

    public record Line(String who, String name, String player, String text, int ticks, boolean radio) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(who);
            b.writeUtf(name);
            b.writeUtf(player);
            b.writeUtf(text);
            b.writeVarInt(ticks);
            b.writeBoolean(radio);
        }

        static Line read(FriendlyByteBuf b) {
            return new Line(b.readUtf(), b.readUtf(), b.readUtf(), b.readUtf(), b.readVarInt(), b.readBoolean());
        }
    }

    public record Title(String small, String big, String sub) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(small);
            b.writeUtf(big);
            b.writeUtf(sub);
        }

        static Title read(FriendlyByteBuf b) {
            return new Title(b.readUtf(), b.readUtf(), b.readUtf());
        }
    }

    /** A camera move; "turn" makes it circle around the point it looks at. No ticks gives the view back to the player. */
    public record Shot(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to, net.minecraft.world.phys.Vec3 look, net.minecraft.world.phys.Vec3 lookTo, int ticks, float turn) {
        static final Shot NONE = new Shot(net.minecraft.world.phys.Vec3.ZERO, net.minecraft.world.phys.Vec3.ZERO, net.minecraft.world.phys.Vec3.ZERO, net.minecraft.world.phys.Vec3.ZERO, 0, 0F);

        public static Shot none() {
            return NONE;
        }

        void write(FriendlyByteBuf b) {
            vec(b, from);
            vec(b, to);
            vec(b, look);
            vec(b, lookTo);
            b.writeVarInt(ticks);
            b.writeFloat(turn);
        }

        static Shot read(FriendlyByteBuf b) {
            return new Shot(vec(b), vec(b), vec(b), vec(b), b.readVarInt(), b.readFloat());
        }
    }

    /** Votes are the number of an option followed by a player name. */
    public record Choice(String question, List<String> options, List<String> votes) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(question);
            b.writeCollection(options, FriendlyByteBuf::writeUtf);
            b.writeCollection(votes, FriendlyByteBuf::writeUtf);
        }

        static Choice read(FriendlyByteBuf b) {
            return new Choice(b.readUtf(), b.readList(FriendlyByteBuf::readUtf), b.readList(FriendlyByteBuf::readUtf));
        }
    }

    public record Credits(List<String> lines) {
        void write(FriendlyByteBuf b) {
            b.writeCollection(lines, FriendlyByteBuf::writeUtf);
        }

        static Credits read(FriendlyByteBuf b) {
            return new Credits(b.readList(FriendlyByteBuf::readUtf));
        }
    }

    private static void onClient(Supplier<NetworkEvent.Context> c, Supplier<Runnable> action) {
        client(c, () -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, action));
    }

    /** Opens a note on the reader's screen. */
    public record Page(int id) {
        void write(FriendlyByteBuf b) { b.writeVarInt(id); }
        static Page read(FriendlyByteBuf b) { return new Page(b.readVarInt()); }
    }

    /** What the core has learned and what has been done for its next level. */
    public record CoreInfo(int rounds, boolean leader, boolean deep, int shield, int bolt, int heal, int picks, int frost, int ammo, int sewn, int omen, int kills, int lairs) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(rounds);
            b.writeBoolean(leader);
            b.writeBoolean(deep);
            b.writeVarInt(shield);
            b.writeVarInt(bolt);
            b.writeVarInt(heal);
            b.writeVarInt(picks);
            b.writeVarInt(frost);
            b.writeVarInt(ammo);
            b.writeVarInt(sewn);
            b.writeVarInt(omen);
            b.writeVarInt(kills);
            b.writeVarInt(lairs);
        }

        static CoreInfo read(FriendlyByteBuf b) {
            return new CoreInfo(b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }

        public int power(int i) {
            return i == 0 ? shield : i == 1 ? bolt : i == 2 ? heal : i == 3 ? frost : ammo;
        }
    }

    static void sendCore(ServerPlayer p) {
        WorldData d = WorldData.get(p.serverLevel());
        to(p, new CoreInfo(d.trialRounds, d.trialLeader, CoreLife.deep(p, d), d.powers[0], d.powers[1], d.powers[2], CoreLife.picks(d), d.powers[3], d.powers[4], d.sewn, WaveManager.omenNow(p.serverLevel(), d), d.bestNight, d.lairs | d.stolen << 5));
    }

    /** The sheet of somebody who came over the radio. Kind 0 may they stay, 1 what shall they do, 2 look for this? */
    public record Person(int id, int kind, String name, int job, int hp, int max, int skill, int sick, int task, int design, ItemStack item) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeVarInt(kind);
            b.writeUtf(name);
            for (int v : new int[]{job, hp, max, skill, sick, task, design}) b.writeVarInt(v);
            b.writeItem(item);
        }

        static Person read(FriendlyByteBuf b) {
            return new Person(b.readVarInt(), b.readVarInt(), b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readItem());
        }
    }

    /** The blood table: puts one more level on what is in the hand, or takes it off into a book. */
    public record Bind(String id, boolean off) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(id);
            b.writeBoolean(off);
        }

        static Bind read(FriendlyByteBuf b) {
            return new Bind(b.readUtf(100), b.readBoolean());
        }
    }

    /** Draw one of the five maps. */
    public record Draw(int kind) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(kind);
        }

        static Draw read(FriendlyByteBuf b) {
            return new Draw(b.readVarInt());
        }
    }

    /** What lies in the chests around a sorting cabinet. */
    public record Stock(List<ItemStack> items, List<Integer> counts, int chests, boolean open) {
        void write(FriendlyByteBuf b) {
            b.writeCollection(items, FriendlyByteBuf::writeItem);
            b.writeCollection(counts, FriendlyByteBuf::writeVarInt);
            b.writeVarInt(chests);
            b.writeBoolean(open);
        }

        static Stock read(FriendlyByteBuf b) {
            return new Stock(b.readList(FriendlyByteBuf::readItem), b.readList(FriendlyByteBuf::readVarInt), b.readVarInt(), b.readBoolean());
        }
    }

    /** A click in the window of the cabinet. */
    public record Fetch(int action, int line) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(action);
            b.writeVarInt(line);
        }

        static Fetch read(FriendlyByteBuf b) {
            return new Fetch(b.readVarInt(), b.readVarInt());
        }
    }

    /** Chests that hold the thing somebody looks for. */
    public record Glow(List<net.minecraft.core.BlockPos> at, net.minecraft.network.chat.Component name) {
        void write(FriendlyByteBuf b) {
            b.writeCollection(at, FriendlyByteBuf::writeBlockPos);
            b.writeComponent(name);
        }

        static Glow read(FriendlyByteBuf b) {
            return new Glow(b.readList(FriendlyByteBuf::readBlockPos), b.readComponent());
        }
    }

    /** A lock to pick: how many pins, or the answer. */
    public record Lock(net.minecraft.core.BlockPos at, int pins, boolean ok) {
        void write(FriendlyByteBuf b) {
            b.writeBlockPos(at);
            b.writeVarInt(pins);
            b.writeBoolean(ok);
        }

        static Lock read(FriendlyByteBuf b) {
            return new Lock(b.readBlockPos(), b.readVarInt(), b.readBoolean());
        }
    }

    public record Tell(int id, int action) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(id);
            b.writeVarInt(action);
        }

        static Tell read(FriendlyByteBuf b) {
            return new Tell(b.readVarInt(), b.readVarInt());
        }
    }

    private static final Map<UUID, Integer> LAST_PING = new HashMap<>();

    private static void key(ServerPlayer p, int id) {
        if (id == 30) Story.hurry(p);
        else if (id == 31) Story.swap(p);
        else if (id == 32) {
            if (host(p) || p.server.getPlayerList().getPlayerCount() == 1) Story.skip(p.server);
        } else if (id >= 50 && id <= 52) Story.vote(p, id - 50);
        else if (id >= 60 && id < 60 + Signs.ALL.size()) Story.track(p, id - 60);
        else if (Story.locked) return;
        else if (id == 20) Arms.upgrade(p);
        else if (id >= 100 && id < 100 + Blueprints.IDS.length) Blueprints.choose(p, id - 100);
        else if (id >= 40 && id <= 42) CoreLife.choose(p, id - 40);
        else if (id == 46 || id == 47) CoreLife.choose(p, id - 43);
        else if (id == 48) Sets.leap(p);
        else if (id == 49) Sorter.open(p);
        else if (id >= 43 && id <= 45) Grinder.bet(p, id - 43);
        else if (id == 1) GearItems.Flashlight.toggleAny(p);
        else if (id >= 10 && id <= 12) {
            if (!host(p)) return;
            WorldData d = WorldData.get(p.serverLevel());
            d.difficulty = id - 10;
            d.setDirty();
            WaveManager.say(p.serverLevel(), net.minecraft.network.chat.Component.translatable("msg.deadhorizon.difficulty", net.minecraft.network.chat.Component.translatable("gui.deadhorizon.difficulty" + d.difficulty)));
        } else if (id == 0) {
            int now = p.server.getTickCount();
            if (now - LAST_PING.getOrDefault(p.getUUID(), -100) < 8 && now >= LAST_PING.getOrDefault(p.getUUID(), -100)) return;
            LAST_PING.put(p.getUUID(), now);
            var from = p.getEyePosition();
            var to = from.add(p.getLookAngle().scale(180));
            var hit = p.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            var at = hit.getLocation();
            int kind = p.level().getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity ? 2 : 0;
            var e = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, from, at, p.getBoundingBox().expandTowards(at.subtract(from)).inflate(1), x -> x instanceof HordeZombie z && z.isAlive(), 0.4F);
            if (e != null) {
                at = e.getEntity().getEyePosition().add(0, 0.6, 0);
                kind = 1;
            }
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o.level() == p.level()) to(o, new Ping(at, kind, p.getGameProfile().getName()));
        }
    }

    public static boolean host(ServerPlayer p) {
        return p.server.isSingleplayerOwner(p.getGameProfile()) || p.hasPermissions(2);
    }

    public static void to(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    public static void register() {
        Optional<NetworkDirection> down = Optional.of(NetworkDirection.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(5, Storage.class, Storage::write, Storage::read, (m, c) -> client(c, () -> ClientState.storage = m.items), down);
        CHANNEL.registerMessage(6, Places.class, Places::write, Places::read, (m, c) -> client(c, () -> {
            ClientState.pois = m.list;
            if (!m.news.isEmpty()) {
                ClientState.news = m.news;
                ClientState.newsTime = System.currentTimeMillis();
            }
        }), down);
        CHANNEL.registerMessage(22, Round.class, Round::write, Round::read, (m, c) -> client(c, () -> {
            ClientState.round = m;
            ClientState.roundTime = System.currentTimeMillis();
        }), down);
        CHANNEL.registerMessage(23, CoreInfo.class, CoreInfo::write, CoreInfo::read, (m, c) -> client(c, () -> ClientState.core = m), down);
        CHANNEL.registerMessage(24, Person.class, Person::write, Person::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.PersonScreen.show(m)), down);
        CHANNEL.registerMessage(28, Stock.class, Stock::write, Stock::read, (m, c) -> client(c, () -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.deadhorizon.client.ClientHooks.stock(m))), down);
        CHANNEL.registerMessage(29, Fetch.class, Fetch::write, Fetch::read, (m, c) -> server(c, p -> Sorter.act(p, m.action, m.line)), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(31, Lock.class, Lock::write, Lock::read, (m, c) -> {
            if (c.get().getDirection() == NetworkDirection.PLAY_TO_SERVER) server(c, p -> Heist.picked(p, m.at, m.ok));
            else client(c, () -> com.deadhorizon.client.ClientHooks.openLock(m));
        });
        CHANNEL.registerMessage(30, Glow.class, Glow::write, Glow::read, (m, c) -> client(c, () -> ClientState.glow(m)), down);
        CHANNEL.registerMessage(27, Draw.class, Draw::write, Draw::read, (m, c) -> server(c, p -> Lairs.draw(p, m.kind)), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(26, Bind.class, Bind::write, Bind::read, (m, c) -> server(c, p -> BloodTable.bind(p, m.id, m.off)), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(25, Tell.class, Tell::write, Tell::read, (m, c) -> server(c, p -> Survivor.answer(p, m.id, m.action)), Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(7, Hit.class, Hit::write, Hit::read, (m, c) -> client(c, () -> {
            ClientState.hitTime = System.currentTimeMillis();
            ClientState.hitHead = m.head;
            ClientState.hitKill = m.kill;
        }), down);
        CHANNEL.registerMessage(8, End.class, End::write, End::read, (m, c) -> client(c, () -> {
            ClientState.end = m;
            ClientState.endNew = true;
        }), down);
        CHANNEL.registerMessage(11, Page.class, Page::write, Page::read, (m, c) -> client(c, () -> Relics.openPage(m.id)), down);
        CHANNEL.registerMessage(12, Beam.class, Beam::write, Beam::read, (m, c) -> client(c, () -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.deadhorizon.client.Fx.beam(m))), down);
        CHANNEL.registerMessage(13, Burst.class, Burst::write, Burst::read, (m, c) -> client(c, () -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> com.deadhorizon.client.Fx.burst(m))), down);
        CHANNEL.registerMessage(14, Way.class, Way::write, Way::read, (m, c) -> client(c, () -> ClientState.goal = m.place.isEmpty() ? null
                : new ClientState.Goal(m.x, m.z, net.minecraft.network.chat.Component.translatable("poi.deadhorizon." + m.place))), down);
        CHANNEL.registerMessage(15, Tale.class, Tale::write, Tale::read, (m, c) -> client(c, () -> ClientState.tale(m)), down);
        CHANNEL.registerMessage(21, Book.class, Book::write, Book::read, (m, c) -> client(c, () -> {
            ClientState.book = m.pages;
            ClientState.track = m.track;
        }), down);
        CHANNEL.registerMessage(16, Line.class, Line::write, Line::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.StoryHud.line(m)), down);
        CHANNEL.registerMessage(17, Title.class, Title::write, Title::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.StoryHud.title(m)), down);
        CHANNEL.registerMessage(18, Shot.class, Shot::write, Shot::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.StoryHud.shot(m)), down);
        CHANNEL.registerMessage(19, Choice.class, Choice::write, Choice::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.ChoiceScreen.show(m)), down);
        CHANNEL.registerMessage(20, Credits.class, Credits::write, Credits::read, (m, c) -> onClient(c, () -> () -> com.deadhorizon.client.StoryHud.credits(m)), down);
        CHANNEL.registerMessage(9, Ping.class, Ping::write, Ping::read, (m, c) -> client(c, () -> ClientState.ping(m)), down);
        Optional<NetworkDirection> up = Optional.of(NetworkDirection.PLAY_TO_SERVER);
        CHANNEL.registerMessage(10, Key.class, Key::write, Key::read, (m, c) -> server(c, p -> key(p, m.id)), up);
        CHANNEL.registerMessage(0, Fire.class, Fire::write, Fire::read, (m, c) -> server(c, p -> GunItem.fire(p, m.aiming)), up);
        CHANNEL.registerMessage(1, Reload.class, Reload::write, Reload::read, (m, c) -> server(c, GunItem::startReload), up);
        CHANNEL.registerMessage(2, Craft.class, Craft::write, Craft::read, (m, c) -> server(c, p -> BenchRecipes.craft(p, m.index, m.pos)), up);
        CHANNEL.registerMessage(3, CoreAction.class, CoreAction::write, CoreAction::read, (m, c) -> server(c, p -> WaveManager.coreAction(p, m.action)), up);
        CHANNEL.registerMessage(4, State.class, State::write, State::read, (m, c) -> {
            c.get().enqueueWork(() -> ClientState.current = m);
            c.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void client(Supplier<NetworkEvent.Context> c, Runnable action) {
        c.get().enqueueWork(action);
        c.get().setPacketHandled(true);
    }

    public static void sendHit(ServerPlayer p, boolean head, boolean kill) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Hit(head, kill));
    }

    public static void sendPois(ServerPlayer p, WorldData d, String news) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Places(List.copyOf(d.pois), news));
    }

    private static final Map<UUID, Integer> SENT_STORAGE = new HashMap<>();

    /** Only sends when something changed or the player crossed the base border. */
    public static void syncStorage(ServerPlayer p) {
        WorldData d = WorldData.get(p.serverLevel());
        int version = d.inBase(p) ? d.storageVersion : -1;
        if (version == SENT_STORAGE.getOrDefault(p.getUUID(), 0)) return;
        SENT_STORAGE.put(p.getUUID(), version);
        Map<Item, Integer> m = new HashMap<>();
        if (version != -1) for (int i = 0; i < d.storage.getContainerSize(); i++) {
            ItemStack s = d.storage.getItem(i);
            if (!s.isEmpty()) m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Storage(m));
    }

    public static void forget(ServerPlayer p) {
        SENT_STORAGE.remove(p.getUUID());
    }

    private static void server(Supplier<NetworkEvent.Context> c, java.util.function.Consumer<ServerPlayer> action) {
        c.get().enqueueWork(() -> {
            ServerPlayer p = c.get().getSender();
            if (p != null) action.accept(p);
        });
        c.get().setPacketHandled(true);
    }

    public static void toServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    public static void sendState(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        WorldData d = WorldData.get(level);
        int day = WaveManager.day(level);
        int next = WaveManager.nextWave(level, d);
        ServerPlayer mate = null;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p) mate = o;
        int tier = Math.max(WaveManager.areaTier(level, p.blockPosition()), WaveManager.campTier(day));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new State(d.core != null, d.core == null ? BlockPos.ZERO : d.core, d.coreLevel, Math.max(0, d.coreHp),
                d.turrets, day, tier, d.state.ordinal(), d.toSpawn + Math.max(0, WaveManager.alive), (int) d.noise,
                Infection.left(p), Math.max(0, Infection.pauseLeft(p)), Infection.vaccineLeft(p), next, WaveManager.bossFor(d, next) != null,
                mate == null ? "" : mate.getGameProfile().getName(), mate == null ? 0 : mate.getHealth(), mate == null ? 1 : mate.getMaxHealth(),
                mate == null || mate.level() != p.level() ? 9999 : (int) mate.distanceTo(p), mate != null && Downed.is(mate), mate == null ? 0 : mate.getBlockX(), mate == null ? 0 : mate.getBlockZ(),
                Downed.left(p), Downed.progress(p), mate == null ? 0 : Downed.progress(mate), d.dropPos != null, d.dropPos == null ? 0 : d.dropPos.getX(), d.dropPos == null ? 0 : d.dropPos.getZ(),
                WaveManager.forecast(d, next, p.server.getPlayerList().getPlayerCount()),
                d.state == WaveManager.State.IDLE ? -999 : (int) Math.toDegrees(d.angle), d.critical, Power.made, d.load,
                d.state == WaveManager.State.IDLE ? 0 : d.bossType, d.bosses, d.won || d.story.healed, d.difficulty, host(p), d.round, d.endless ? (int) Math.max(0, 23000 - level.getServer().overworld().getDayTime() % 24000L) : 0));
    }
}
