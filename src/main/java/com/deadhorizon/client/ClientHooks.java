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
