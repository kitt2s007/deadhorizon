package com.deadhorizon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

public final class ClientHooks {
    private ClientHooks() {}

    public static void openCore() {
        Minecraft.getInstance().setScreen(new CoreScreen());
    }

    public static void openMaps() {
        Minecraft.getInstance().setScreen(new MapTableScreen());
    }

    public static void stock(com.deadhorizon.Net.Stock s) {
        if (Minecraft.getInstance().screen instanceof SorterScreen x) x.take(s);
        else if (s.open()) Minecraft.getInstance().setScreen(new SorterScreen(s));
    }

    public static void openLock(com.deadhorizon.Net.Lock m) {
        Minecraft.getInstance().setScreen(new LockScreen(m.at(), m.pins()));
    }

    public static void openTable() {
        Minecraft.getInstance().setScreen(new BloodTableScreen());
    }

    public static void openGrinder() {
        Minecraft.getInstance().setScreen(new GrinderScreen());
    }

    public static void openNote(int id) {
        Minecraft.getInstance().setScreen(new NoteScreen(id));
    }

    public static void openBench(String station, BlockPos pos) {
        Minecraft.getInstance().setScreen(new BenchScreen(station, pos));
    }
}
