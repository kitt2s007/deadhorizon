package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.Net;
import com.deadhorizon.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;

/** Key O: own graphics settings, and for the host difficulty and "play with a friend". */
public class OptionsScreen extends Screen {
    public static final int PORT = 25565;
    private static final int W = 330, H = 214;
    private String address = "";
    private Component note = Component.empty();

    public OptionsScreen() {
        super(Component.translatable("gui.deadhorizon.options"));
    }

    private Component onOff(String key, ForgeConfigSpec.BooleanValue v) {
        return Component.translatable("gui.deadhorizon.opt_" + key).append(": ").append(Component.translatable(v.get() ? "gui.deadhorizon.on" : "gui.deadhorizon.off"));
    }

    private void toggle(int x, int y, String key, ForgeConfigSpec.BooleanValue v) {
        Ui.FlatButton b = new Ui.FlatButton(x, y, 150, 18, onOff(key, v), Ui.TEAL, w -> {
            v.set(!v.get());
            v.save();
            w.setMessage(onOff(key, v));
            ((Ui.FlatButton) w).selected = v.get();
        });
        b.selected = v.get();
        addRenderableWidget(b);
    }

    private static Component fogText() {
        return Component.translatable("gui.deadhorizon.opt_fog").append(": ").append(Component.translatable("gui.deadhorizon.fog" + Options.FOG.get()));
    }

    private static Component detailText() {
        return Component.translatable("gui.deadhorizon.opt_detail").append(": " + Options.BODIES.get() + " m");
    }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        addRenderableWidget(new Ui.FlatButton(x + 10, y + 28, 150, 18, fogText(), Ui.AMBER, b -> {
            Options.FOG.set((Options.FOG.get() + 1) % 3);
            Options.FOG.save();
            b.setMessage(fogText());
        }));
        addRenderableWidget(new Ui.FlatButton(x + 170, y + 28, 150, 18, detailText(), Ui.AMBER, b -> {
            int d = Options.BODIES.get();
            Options.BODIES.set(d >= 64 ? 16 : d * 2);
            Options.BODIES.save();
            b.setMessage(detailText());
        }));
        toggle(x + 10, y + 50, "blood", Options.BLOOD);
        toggle(x + 170, y + 50, "shells", Options.SHELLS);
        toggle(x + 10, y + 72, "compass", Options.COMPASS);
        toggle(x + 170, y + 72, "hands", Options.HANDS);
        toggle(x + 10, y + 94, "shake", Options.SHAKE);
        if (ClientState.tale != null && ClientState.tale.mode() == 2 && !ClientState.tale.done()) {
            addRenderableWidget(new Ui.FlatButton(x + 170, y + 94, 72, 18, Component.translatable("gui.deadhorizon.story_swap"), Ui.BLUE, b -> Net.toServer(new Net.Key(31))));
            addRenderableWidget(new Ui.FlatButton(x + 248, y + 94, 72, 18, Component.translatable("gui.deadhorizon.story_skip"), Ui.RED, b -> {
                Net.toServer(new Net.Key(32));
                onClose();
            }));
        }
        Net.State s = ClientState.current;
        if (s != null && s.host()) {
            for (int i = 0; i < 3; i++) {
                final int n = i;
                Ui.FlatButton b = new Ui.FlatButton(x + 10 + i * 104, y + 130, 102, 18, Component.translatable("gui.deadhorizon.difficulty" + i), i == 0 ? Ui.GREEN : i == 1 ? Ui.AMBER : Ui.RED, w -> {
                    Net.toServer(new Net.Key(10 + n));
                    children().forEach(c -> {
                        if (c instanceof Ui.FlatButton f && f.getY() == w.getY()) f.selected = f == w;
                    });
                });
                b.selected = s.difficulty() == i;
                addRenderableWidget(b);
            }
        }
        IntegratedServer server = minecraft == null ? null : minecraft.getSingleplayerServer();
        if (server != null) {
            Ui.FlatButton host = new Ui.FlatButton(x + 10, y + 166, 150, 20, Component.translatable(server.isPublished() ? "gui.deadhorizon.copy" : "gui.deadhorizon.invite"), Ui.BLUE, b -> invite(b));
            addRenderableWidget(host);
            if (server.isPublished()) show(server.getPort());
        }
    }

    private void invite(net.minecraft.client.gui.components.Button b) {
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) return;
        if (!server.isPublished()) {
            // the usual port first, so the friend can type the address without a port
            boolean ok = false;
            for (int port = PORT; port < PORT + 5 && !ok; port++) ok = free(port) && server.publishServer(null, false, port);
            if (!ok) {
                note = Component.translatable("gui.deadhorizon.invite_fail");
                return;
            }
            if (Boolean.getBoolean("deadhorizon.test")) server.setUsesAuthentication(false);
            b.setMessage(Component.translatable("gui.deadhorizon.copy"));
        }
        show(server.getPort());
        minecraft.keyboardHandler.setClipboard(address);
    }

    private static boolean free(int port) {
        try (java.net.ServerSocket s = new java.net.ServerSocket(port)) {
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private void show(int port) {
        String ip = radmin();
        address = (ip.isEmpty() ? "?" : ip) + (port == PORT ? "" : ":" + port);
        note = Component.translatable(ip.isEmpty() ? "gui.deadhorizon.no_radmin" : "gui.deadhorizon.address", address);
    }

    /** Radmin VPN gives every computer an address that starts with 26. */
    static String radmin() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.getHostAddress().startsWith("26.")) return a.getHostAddress();
            }
        } catch (SocketException ignored) {
            // treated the same as "not connected"
        }
        return "";
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        Net.State s = ClientState.current;
        g.drawString(font, Component.translatable(s != null && s.host() ? "gui.deadhorizon.difficulty" : "gui.deadhorizon.host_only"), x + 12, y + 118, Ui.DIM);
        boolean local = minecraft != null && minecraft.getSingleplayerServer() != null;
        g.drawString(font, Component.translatable(local ? "gui.deadhorizon.coop" : "gui.deadhorizon.coop_guest"), x + 12, y + 154, Ui.DIM);
        int ly = y + 167;
        for (var line : font.split(note, 148)) {
            g.drawString(font, line, x + 170, ly, Ui.TEAL);
            ly += 10;
        }
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
