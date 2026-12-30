package com.deadhorizon.client;

import com.deadhorizon.Blueprints;
import com.deadhorizon.Net;
import com.deadhorizon.Survivor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

/** Somebody from outside: may they stay, what shall they do, shall they look for this? */
public class PersonScreen extends Screen {
    private static final int W = 320, H = 196;
    private final Net.Person who;
    private int design;
    private Ui.FlatButton build;

    private PersonScreen(Net.Person who) {
        super(Component.literal(who.name()));
        this.who = who;
        this.design = who.design();
    }

    public static void show(Net.Person p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || mc.screen instanceof PersonScreen) mc.setScreen(new PersonScreen(p));
    }

    private void tell(int action) {
        Net.toServer(new Net.Tell(who.id(), action));
        onClose();
    }

    private void button(int x, int y, int w, String key, int color, int action, boolean on) {
        addRenderableWidget(new Ui.FlatButton(x, y, w, 20, Component.translatable("gui.deadhorizon." + key), color, b -> tell(action))).selected = on;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2 + 112, y = (height - H) / 2;
        if (who.kind() == 0) {
            button(x, y + 136, 96, "person_yes", Ui.GREEN, 1, false);
            button(x + 102, y + 136, 96, "person_no", Ui.RED, 0, false);
        } else if (who.kind() == 2) {
            button(x, y + 136, 96, "yes", Ui.GREEN, 1, false);
            button(x + 102, y + 136, 96, "no", Ui.RED, 0, false);
        } else {
            button(x, y + 78, 96, "task_food", Ui.GREEN, 10 + Survivor.FOOD, who.task() == Survivor.FOOD);
            button(x + 102, y + 78, 96, "task_trash", Ui.AMBER, 10 + Survivor.TRASH, who.task() == Survivor.TRASH);
            addRenderableWidget(new Ui.FlatButton(x, y + 102, 18, 20, Component.literal("<"), Ui.TEAL, b -> turn(-1)));
            build = addRenderableWidget(new Ui.FlatButton(x + 20, y + 102, 158, 20, Component.empty(), Ui.TEAL, b -> tell(20 + design)));
            addRenderableWidget(new Ui.FlatButton(x + 180, y + 102, 18, 20, Component.literal(">"), Ui.TEAL, b -> turn(1)));
            button(x, y + 126, 96, "task_rest", Ui.BLUE, 10 + Survivor.REST, who.task() == Survivor.REST);
            turn(0);
        }
    }

    private void turn(int by) {
        design = Math.floorMod(design + by, Blueprints.IDS.length);
        build.setMessage(Component.translatable("gui.deadhorizon.task_build", Component.translatable("plan.deadhorizon." + Blueprints.IDS[design])));
        build.selected = who.task() == Survivor.BUILD && design == who.design();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.window(g, x, y, W, H, title);
        if (minecraft == null || minecraft.level == null) return;
        Ui.showcase(g, x + 10, y + 28, 92, 128);
        if (minecraft.level.getEntity(who.id()) instanceof LivingEntity e) InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 56, y + 148, 54, x + 56 - mx, y + 60 - my, e);
        else if (minecraft.player != null && minecraft.player.tickCount % 20 == 0) onClose();
        int tx = x + 112;
        g.drawString(font, Component.translatable("job.deadhorizon." + who.job()), tx, y + 30, Ui.AMBER);
        float share = who.hp() / (float) Math.max(1, who.max());
        Ui.small(g, font, Component.translatable("gui.deadhorizon.person_hp", who.hp(), who.max()), tx, y + 43, 0.8F, Ui.TEXT);
        Ui.bar(g, tx + 80, y + 44, 116, 4, share, Ui.health(share));
        if (who.job() == Survivor.Job.HELPER.ordinal()) Ui.small(g, font, Component.translatable("gui.deadhorizon.person_skill", "\u2605".repeat(who.skill()) + "\u2606".repeat(3 - who.skill())), tx, y + 53, 0.8F, Ui.TEXT);
        Ui.small(g, font, who.sick() > 0 ? Component.translatable("gui.deadhorizon.person_sick", who.sick() / 1200) : Component.translatable("gui.deadhorizon.person_well"), tx, y + 63, 0.8F, who.sick() > 0 ? Ui.RED : Ui.GREEN);
        if (who.kind() == 2) {
            Ui.slot(g, tx, y + 80, true);
            Ui.icon(g, who.item(), tx + 4, y + 84, 16);
            text(g, Component.translatable("gui.deadhorizon.person_ask", who.item().getHoverName()), tx + 30, y + 82, 168, Ui.TEXT);
        } else if (who.kind() == 0) text(g, Component.translatable(who.sick() > 0 ? "gui.deadhorizon.person_hello_sick" : "gui.deadhorizon.person_hello"), tx, y + 82, 198, Ui.TEXT);
        else text(g, who.task() == Survivor.ITEM && !who.item().isEmpty() ? Component.translatable("gui.deadhorizon.task_item", who.item().getHoverName()) : Component.translatable("gui.deadhorizon.task_throw"), x + 12, y + 166, W - 24, who.task() == Survivor.ITEM ? Ui.GREEN : Ui.DIM);
        super.render(g, mx, my, partial);
    }

    private void text(GuiGraphics g, Component c, int x, int y, int w, int color) {
        for (var l : font.split(c, w)) {
            g.drawString(font, l, x, y, color);
            y += 11;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
