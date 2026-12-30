package com.deadhorizon.client;

import com.deadhorizon.ClientState;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.UUID;

/** Everything the story shows: lines, black bars, the film camera, titles, goals and credits. */
@Mod.EventBusSubscriber(modid = DeadHorizon.ID, value = Dist.CLIENT)
public final class StoryHud {
    private static final ArrayDeque<Net.Line> LINES = new ArrayDeque<>();
    private static Net.Line line;
    private static int age, titleAge = 999, creditAge, shotAge;
    private static float bars, barsOld, black, blackOld;
    private static Net.Title title;
    private static java.util.List<String> credits = java.util.List.of();
    private static Net.Shot shot;
    private static Marker camera;

    private StoryHud() {}

    public static boolean locked() {
        Net.Tale t = ClientState.tale;
        return t != null && t.mode() == 2 && (t.scene() || t.fade());
    }

    public static boolean scene() {
        return ClientState.tale != null && ClientState.tale.scene();
    }

    public static void clear() {
        LINES.clear();
        line = null;
        title = null;
        credits = java.util.List.of();
        shot = null;
        camera = null;
        bars = barsOld = black = blackOld = 0;
    }

    // ---------------------------------------------------------------- messages

    public static void line(Net.Line l) {
        if (locked()) {
            LINES.clear();
            line = null;
        }
        LINES.add(l);
    }

    public static void title(Net.Title t) {
        title = t;
        titleAge = 0;
    }

    public static void credits(Net.Credits c) {
        credits = c.lines();
        creditAge = 0;
        if (!credits.isEmpty()) {
            line = null;
            LINES.clear();
        }
    }

    public static void shot(Net.Shot s) {
        Minecraft mc = Minecraft.getInstance();
        if (s.ticks() <= 0 || mc.level == null || mc.player == null) {
            shot = null;
            camera = null;
            if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
            return;
        }
        shot = s;
        shotAge = 0;
        if (camera == null || camera.level() != mc.level) camera = EntityType.MARKER.create(mc.level);
        if (camera == null) return;
        aim(0);
        camera.xo = camera.xOld = camera.getX();
        camera.yo = camera.yOld = camera.getY();
        camera.zo = camera.zOld = camera.getZ();
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();
        mc.setCameraEntity(camera);
    }

    private static void aim(int at) {
        float t = Mth.clamp(at / (float) shot.ticks(), 0F, 1F);
        t = t * t * (3 - 2 * t);
        Vec3 p = shot.from().lerp(shot.to(), t), look = shot.look().lerp(shot.lookTo(), t);
        if (shot.turn() != 0) {
            Vec3 r = p.subtract(look).yRot(shot.turn() * t);
            p = look.add(r);
        }
        Vec3 d = look.subtract(p);
        float yaw = (float) Math.toDegrees(Mth.atan2(d.z, d.x)) - 90F, pitch = (float) -Math.toDegrees(Mth.atan2(d.y, Math.hypot(d.x, d.z)));
        camera.setPos(p.x, p.y - camera.getEyeHeight(), p.z);
        camera.setYRot(camera.yRotO + Mth.wrapDegrees(yaw - camera.yRotO));
        camera.setXRot(pitch);
    }

    // ---------------------------------------------------------------- time

    static void tick(LocalPlayer p) {
        Minecraft mc = Minecraft.getInstance();
        Net.Tale t = ClientState.tale;
        boolean scene = t != null && t.scene(), dark = t != null && t.fade();
        barsOld = bars;
        bars += ((scene ? 1 : 0) - bars) * 0.16F;
        blackOld = black;
        black = Mth.clamp(black + (dark ? 0.09F : -0.05F), 0F, 1F);
        titleAge++;
        creditAge++;
        if (shot != null && camera != null) {
            if (!scene && shotAge > 30) shot(Net.Shot.none());
            else {
                camera.xo = camera.xOld = camera.getX();
                camera.yo = camera.yOld = camera.getY();
                camera.zo = camera.zOld = camera.getZ();
                camera.yRotO = camera.getYRot();
                camera.xRotO = camera.getXRot();
                aim(++shotAge);
                if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
                if (!mc.options.getCameraType().isFirstPerson()) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            }
        }
        if (line != null && ++age > line.ticks() + (locked() ? 40 : 0)) line = null;
        if (line == null && !LINES.isEmpty()) {
            line = LINES.poll();
            age = 0;
            if (line.radio()) p.playSound(com.deadhorizon.ModSounds.get("ping"), 0.25F, 1.6F);
        }
        if (line != null && age % 3 == 0 && age * 1.6F < line.text().length() && !line.who().isEmpty())
            p.playSound(SoundEvents.NOTE_BLOCK_HAT.get(), 0.05F, 0.7F + Math.floorMod(line.who().hashCode(), 9) * 0.1F);
        while (ClientSetup.NEXT.consumeClick()) Net.toServer(new Net.Key(30));
    }

    @SubscribeEvent
    public static void names(net.minecraftforge.client.event.RenderNameTagEvent e) {
        if (scene()) e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    @SubscribeEvent
    public static void still(MovementInputUpdateEvent e) {
        if (!locked()) return;
        var i = e.getInput();
        i.forwardImpulse = i.leftImpulse = 0;
        i.up = i.down = i.left = i.right = i.jumping = i.shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (!locked()) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (scene() || shot != null) e.setCanceled(true);
    }

    /** Only the story itself stays on the screen during a scene. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void only(RenderGuiOverlayEvent.Pre e) {
        if (locked() && !e.getOverlay().id().getNamespace().equals(DeadHorizon.ID)) e.setCanceled(true);
    }

    // ---------------------------------------------------------------- drawing

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        Net.Tale t = ClientState.tale;
        if (p == null) return;
        Font f = mc.font;
        if (t == null || t.mode() != 2) { // names of places also show outside the story
            if (title != null && titleAge < 95) headline(g, f, width, height, partial);
            return;
        }
        if (!locked() && !mc.options.hideGui && !mc.options.renderDebug) goal(g, f, p, t, width, height);
        float dark = Mth.lerp(partial, blackOld, black);
        if (dark > 0.01F) g.fill(0, 0, width, height, (int) (dark * 255) << 24);
        int h = (int) (Mth.lerp(partial, barsOld, bars) * height * 0.115F);
        if (h > 0) {
            g.fill(0, 0, width, h, 0xFF000000);
            g.fill(0, height - h, width, height, 0xFF000000);
        }
        if (!credits.isEmpty()) {
            roll(g, f, width, height, partial);
            return;
        }
        if (line != null) say(g, f, width, height, h, dark > 0.5F, partial);
        if (title != null && titleAge < 95) headline(g, f, width, height, partial);
    }

    private static void goal(GuiGraphics g, Font f, LocalPlayer p, Net.Tale t, int width, int height) {
        if (t.goal().isEmpty() || t.done()) return;
        Net.State s = ClientState.current;
        int y = 8 + (s != null && !s.mate().isEmpty() ? 33 : 0), w = 150;
        String text = t.goal() + (t.left() > 0 ? " (còn " + t.left() + ")" : "");
        var rows = f.split(Component.literal(text), w - 22);
        int h = 9 + rows.size() * 10 + (t.progress() >= 0 ? 7 : 0);
        Ui.panel(g, 8, y, w, h, Ui.AMBER);
        for (int i = 0; i < 4; i++) g.fill(14 + i, y + 6 + i, 15 + i, y + 13 - i, Ui.AMBER);
        for (int i = 0; i < rows.size(); i++) g.drawString(f, rows.get(i), 23, y + 6 + i * 10, Ui.TEXT);
        if (t.progress() >= 0) Ui.bar(g, 23, y + h - 7, w - 24, 3, t.progress(), Ui.AMBER);
        if (!t.marked()) return;
        double far = t.marker().distanceTo(p.position());
        double k = Math.min(1, 90 / Math.max(1, far));
        Vec3 at = far > 90 ? new Vec3(p.getX() + (t.marker().x - p.getX()) * k, p.getEyeY() + 3, p.getZ() + (t.marker().z - p.getZ()) * k) : t.marker();
        Marks.point(g, f, at, Ui.AMBER, Component.literal((int) far + "m"), width, height);
    }

    private static void say(GuiGraphics g, Font f, int width, int height, int bar, boolean center, float partial) {
        int shown = (int) ((age + partial) * 1.6F);
        String text = line.text().substring(0, Math.min(line.text().length(), Math.max(0, shown)));
        if (line.who().isEmpty()) { // the narrator
            var rows = f.split(Component.literal(text).withStyle(net.minecraft.ChatFormatting.ITALIC), Math.min(360, width - 40));
            int y = center ? height / 2 - rows.size() * 6 : height - bar - 34;
            for (var r : rows) {
                g.drawCenteredString(f, r, width / 2, y, 0xFFE8E4D8);
                y += 13;
            }
        } else {
            int w = Math.min(330, width - 30), x = width / 2 - w / 2;
            var rows = f.split(Component.literal(text), w - 58);
            int full = Math.max(2, f.split(Component.literal(line.text()), w - 58).size()), h = 22 + full * 10;
            int y = locked() ? height - bar - h - 6 : height - 66 - h;
            Ui.panel(g, x, y, w, h, line.radio() ? Ui.BLUE : Ui.AMBER);
            Ui.inset(g, x + 7, y + 7, 36, 36 > h - 14 ? h - 14 : 36);
            int size = Math.min(32, h - 18);
            face(g, x + 9, y + 9, size);
            if (line.radio()) for (int i = 0; i < 4; i++) {
                int up = 2 + (int) (Math.abs(Math.sin((age + partial) * 0.4 + i * 1.3)) * 8);
                g.fill(x + w - 24 + i * 4, y + 14 - up, x + w - 22 + i * 4, y + 14, Ui.BLUE);
            }
            g.drawString(f, line.name(), x + 50, y + 7, line.radio() ? 0xFF9CD0FF : 0xFFFFD27A);
            for (int i = 0; i < rows.size(); i++) g.drawString(f, rows.get(i), x + 50, y + 19 + i * 10, Ui.TEXT);
        }
        if (locked() && shown > line.text().length()) {
            Component hint = Component.translatable("hud.deadhorizon.story_next", ClientSetup.NEXT.getTranslatedKeyMessage());
            Ui.small(g, f, hint, width - f.width(hint) * 0.7F - 8, height - 10, 0.7F, 0xFF8A8F96);
        }
    }

    private static void face(GuiGraphics g, int x, int y, int size) {
        ResourceLocation skin = skin(line.who(), line.player());
        if (line.player().isEmpty() || info(line.player()) == null) g.blit(skin, x, y, size, size, 8F, 8F, 8, 8, 64, 64);
        else PlayerFaceRenderer.draw(g, skin, x, y, size);
    }

    static PlayerInfo info(String uuid) {
        var c = Minecraft.getInstance().getConnection();
        return c == null || uuid.isEmpty() ? null : c.getPlayerInfo(UUID.fromString(uuid));
    }

    static ResourceLocation skin(String who, String player) {
        PlayerInfo i = info(player);
        return i != null ? i.getSkinLocation() : DeadHorizon.rl("textures/entity/story_" + who + ".png");
    }

    private static void headline(GuiGraphics g, Font f, int width, int height, float partial) {
        float t = titleAge + partial, a = Math.min(1F, Math.min(t / 14F, (95 - t) / 16F));
        if (a < 0.04F) return;
        int c = (int) (a * 255) << 24, y = height / 3;
        g.fillGradient(0, y - 26, width, y + 14, 0, (int) (a * 150) << 24);
        g.fillGradient(0, y + 14, width, y + 54, (int) (a * 150) << 24, 0);
        int half = (int) (Math.min(1F, t / 22F) * 90);
        g.fill(width / 2 - half, y + 27, width / 2 + half, y + 28, c | 0xF0B13A);
        g.drawCenteredString(f, title.small(), width / 2, y - 12, c | 0xF0B13A);
        g.pose().pushPose();
        g.pose().translate(width / 2F, y + 2, 0);
        g.pose().scale(2.4F, 2.4F, 1F);
        g.drawCenteredString(f, title.big(), 0, 0, c | 0xFFFFFF);
        g.pose().popPose();
        g.drawCenteredString(f, title.sub(), width / 2, y + 34, c | 0xB9BEC4);
    }

    private static void roll(GuiGraphics g, Font f, int width, int height, float partial) {
        g.fillGradient(0, 0, width, height, 0x90000000, 0xC0000000);
        float y = height - (creditAge + partial) * (credits.size() * 14F + height * 0.75F) / 600F;
        for (String s : credits) {
            boolean head = s.startsWith("*");
            if (y > -12 && y < height + 12) {
                g.pose().pushPose();
                g.pose().translate(width / 2F, y, 0);
                if (s.equals("*DEAD HORIZON")) g.pose().scale(2.4F, 2.4F, 1F);
                g.drawCenteredString(f, head ? s.substring(1) : s, 0, 0, head ? Ui.AMBER : Ui.TEXT);
                g.pose().popPose();
            }
            y += s.equals("*DEAD HORIZON") ? 26 : 14;
        }
    }
}
