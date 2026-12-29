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
    private static final String VERSION = "2";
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
                        int downed, int revive, int mateRevive, boolean hasDrop, int dropX, int dropZ, int nextSize) {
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
        }

        static State read(FriendlyByteBuf b) {
            return new State(b.readBoolean(), b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(),
                    b.readUtf(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readInt(), b.readInt(), b.readVarInt());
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
            }
        }

        static Places read(FriendlyByteBuf b) {
            String news = b.readUtf();
            List<Pois.Poi> l = new ArrayList<>();
            for (int n = b.readVarInt(); n > 0; n--) {
                String id = b.readUtf();
                l.add(new Pois.Poi(id, b.readInt(), b.readInt(), !id.isEmpty()));
            }
            return new Places(l, news);
        }
    }

    public record Hit(boolean head, boolean kill) {
        void write(FriendlyByteBuf b) { b.writeBoolean(head); b.writeBoolean(kill); }
        static Hit read(FriendlyByteBuf b) { return new Hit(b.readBoolean(), b.readBoolean()); }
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
        CHANNEL.registerMessage(7, Hit.class, Hit::write, Hit::read, (m, c) -> client(c, () -> {
            ClientState.hitTime = System.currentTimeMillis();
            ClientState.hitHead = m.head;
            ClientState.hitKill = m.kill;
        }), down);
        Optional<NetworkDirection> up = Optional.of(NetworkDirection.PLAY_TO_SERVER);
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
                Infection.left(p), Math.max(0, Infection.pauseLeft(p)), Infection.vaccineLeft(p), next, WaveManager.isBossNight(next),
                mate == null ? "" : mate.getGameProfile().getName(), mate == null ? 0 : mate.getHealth(), mate == null ? 1 : mate.getMaxHealth(),
                mate == null || mate.level() != p.level() ? 9999 : (int) mate.distanceTo(p), mate != null && Downed.is(mate), mate == null ? 0 : mate.getBlockX(), mate == null ? 0 : mate.getBlockZ(),
                Downed.left(p), Downed.progress(p), mate == null ? 0 : Downed.progress(mate), d.dropPos != null, d.dropPos == null ? 0 : d.dropPos.getX(), d.dropPos == null ? 0 : d.dropPos.getZ(),
                (int) Math.round(WaveManager.nightSize(next) * (WaveManager.isBossNight(next) ? 0.6 : 1) * (1 + Config.PLAYER_SCALE.get() * (Math.max(1, p.server.getPlayerList().getPlayerCount()) - 1)))));
    }
}
