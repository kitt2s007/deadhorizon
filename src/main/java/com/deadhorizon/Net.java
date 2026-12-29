package com.deadhorizon;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "1";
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
                        String mate, float mateHp, float mateMax, int mateDistance) {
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
        }

        static State read(FriendlyByteBuf b) {
            return new State(b.readBoolean(), b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(),
                    b.readUtf(), b.readFloat(), b.readFloat(), b.readVarInt());
        }
    }

    public static void register() {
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
        int next = day;
        if (d.lastWaveDay == day) next++;
        while (!WaveManager.isWaveNight(next)) next++;
        ServerPlayer mate = null;
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p) mate = o;
        int tier = Math.max(WaveManager.areaTier(level, p.blockPosition()), WaveManager.campTier(day));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new State(d.core != null, d.core == null ? BlockPos.ZERO : d.core, d.coreLevel, Math.max(0, d.coreHp),
                d.turrets, day, tier, d.state.ordinal(), d.toSpawn + Math.max(0, WaveManager.alive), (int) d.noise,
                Infection.left(p), Math.max(0, Infection.pauseLeft(p)), Infection.vaccineLeft(p), next, WaveManager.isBossNight(next),
                mate == null ? "" : mate.getGameProfile().getName(), mate == null ? 0 : mate.getHealth(), mate == null ? 1 : mate.getMaxHealth(),
                mate == null || mate.level() != p.level() ? 9999 : (int) mate.distanceTo(p)));
    }
}
