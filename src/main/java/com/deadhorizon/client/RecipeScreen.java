package com.deadhorizon.client;

import com.deadhorizon.BenchRecipes;
import com.deadhorizon.Cost;
import com.deadhorizon.DeadHorizon;
import com.deadhorizon.GunItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every recipe in one searchable book: the mod's benches, the crafting table, furnaces and vanilla. */
public class RecipeScreen extends Screen {
    private static final int W = 384, H = 234, LIST = 150, ROW = 19, ROWS = 9;
    private static final String[] TABS = {"all", "guns", "ammo", "defence", "gear", "meds", "materials", "vanilla"};
    /** Scenery nobody collects. */
    private static final java.util.Set<String> HIDDEN = java.util.Set.of("blood_stain", "litter", "poster", "remains", "vault", "military_crate", "supply_crate", "strongbox", "seal_altar", "seal_gate");
    private static int tab;
    private static String query = "";

    /** One way to make something. Grid holds nine slots for a crafting table, otherwise null. */
    private record Way(String station, int core, int count, List<Cost> costs, @Nullable List<ItemStack[]> grid) {}

    private record Entry(Item item, int tab, String key, List<Way> ways) {}

    private final Screen parent;
    private final List<Entry> all = new ArrayList<>();
    private final Map<Item, Entry> byItem = new LinkedHashMap<>();
    private final List<Entry> shown = new ArrayList<>();
    private final Deque<Item> trail = new ArrayDeque<>();
    private final List<Ui.FlatButton> tabs = new ArrayList<>();
    /** Clickable ingredients of the current frame: x, y, width, height, item. */
    private final List<Object[]> links = new ArrayList<>();
    private Entry current;
    private int scroll, way;
    private EditBox search;
    private Ui.FlatButton previous, next, back;

    public RecipeScreen(@Nullable Screen parent) {
        super(Component.translatable("gui.deadhorizon.recipes"));
        this.parent = parent;
    }

    // ---------------------------------------------------------------- content

    private static int kind(Item i) {
        var id = BuiltInRegistries.ITEM.getKey(i);
        if (!id.getNamespace().equals(DeadHorizon.ID)) return 7;
        String n = id.getPath();
        if (i instanceof GunItem || n.startsWith("gun_frame")) return 1;
        if (n.startsWith("ammo_") || n.equals("steel_bolt") || n.equals("flare") || n.equals("nails") || n.equals("saw_blade") || n.equals("cryo_cell") || n.equals("abyss_shard") || n.equals("grenade")) return 2;
        if ("bandage medkit suppressant serum vaccine herb rare_herb tissue chemicals med_bench".contains(n)) return 5;
        if (i instanceof BlockItem) return 3;
        if (i instanceof ArmorItem || i instanceof com.deadhorizon.BackpackItem || i instanceof net.minecraft.world.item.TieredItem || n.equals("grapple") || n.equals("architect_book") || "molotov smoke_bomb flashlight binoculars bicycle motorbike gas_mask backpack wrench katana spiked_club steel_pickaxe steel_axe steel_shovel".contains(n) || n.startsWith("skin_") || n.startsWith("robot_") || n.equals("perk_chip") || n.equals("note")) return 4;
        return 6;
    }

    /** Lower case without accents, so "dan" finds "Đạn". */
    private static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('đ', 'd');
    }

    private Entry entry(Item i) {
        return byItem.computeIfAbsent(i, k -> new Entry(k, kind(k), plain(k.getDescription().getString() + " " + BuiltInRegistries.ITEM.getKey(k).getPath().replace('_', ' ')), new ArrayList<>()));
    }

    private void load() {
        if (!all.isEmpty() || minecraft == null || minecraft.level == null) return;
        // the mod's own items first and in creative order, also those that can only be found
        DeadHorizon.ALL.values().forEach(r -> {
            if (!(r.get() instanceof SpawnEggItem) && !HIDDEN.contains(BuiltInRegistries.ITEM.getKey(r.get()).getPath())) entry(r.get());
        });
        for (BenchRecipes.Recipe r : BenchRecipes.all()) entry(r.result()).ways.add(new Way("block.deadhorizon." + r.station(), r.coreLevel(), r.count(), r.costs(), null));
        var access = minecraft.level.registryAccess();
        List<Recipe<?>> sorted = new ArrayList<>(minecraft.level.getRecipeManager().getRecipes());
        sorted.sort(Comparator.comparing(r -> r.getId().toString()));
        for (Recipe<?> r : sorted) {
            ItemStack out = r.getResultItem(access);
            if (out.isEmpty() || r.isSpecial()) continue;
            if (r instanceof CraftingRecipe) {
                List<ItemStack[]> grid = new ArrayList<>();
                for (int i = 0; i < 9; i++) grid.add(new ItemStack[0]);
                int w = r instanceof ShapedRecipe s ? s.getWidth() : 3;
                Map<Item, Integer> need = new LinkedHashMap<>();
                int n = 0;
                for (Ingredient in : r.getIngredients()) {
                    ItemStack[] options = in.getItems();
                    if (options.length > 0) {
                        need.merge(options[0].getItem(), 1, Integer::sum);
                        int slot = n / w * 3 + n % w;
                        if (slot < 9) grid.set(slot, options);
                    }
                    n++;
                }
                if (need.isEmpty()) continue;
                entry(out.getItem()).ways.add(new Way("block.minecraft.crafting_table", 1, out.getCount(), costs(need), grid));
            } else if (r instanceof AbstractCookingRecipe && r.getType() == RecipeType.SMELTING || r instanceof StonecutterRecipe) {
                ItemStack[] in = r.getIngredients().get(0).getItems();
                if (in.length == 0) continue;
                entry(out.getItem()).ways.add(new Way(r instanceof StonecutterRecipe ? "block.minecraft.stonecutter" : "block.minecraft.furnace", 1, out.getCount(), List.of(new Cost(in[0].getItem(), 1)), null));
            }
        }
        all.addAll(byItem.values());
        List<Entry> vanilla = new ArrayList<>(all.stream().filter(e -> e.tab == 7).toList());
        vanilla.sort(Comparator.comparing(Entry::key));
        all.removeIf(e -> e.tab == 7);
        all.addAll(vanilla);
    }

    private static List<Cost> costs(Map<Item, Integer> need) {
        List<Cost> l = new ArrayList<>();
        need.forEach((i, n) -> l.add(new Cost(i, n)));
        return l;
    }

    private void filter() {
        shown.clear();
        String[] words = plain(query).trim().split("\\s+");
        for (Entry e : all) {
            if (tab != 0 && e.tab != tab) continue;
            boolean ok = true;
            for (String w : words) ok &= e.key.contains(w);
            if (ok) shown.add(e);
        }
        // names that start with what was typed come first
        if (!words[0].isEmpty()) shown.sort(Comparator.comparingInt(e -> e.key.startsWith(words[0]) ? 0 : 1));
        scroll = 0;
        if (!shown.isEmpty() && (current == null || !shown.contains(current))) open(shown.get(0));
    }

    private void open(Entry e) {
        current = e;
        way = 0;
        buttons();
    }

    private void buttons() {
        if (previous == null) return;
        int n = current == null ? 0 : current.ways.size();
        previous.visible = next.visible = n > 1;
        back.visible = !trail.isEmpty();
    }

    // ---------------------------------------------------------------- screen

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return Math.max(2, (height - H) / 2);
    }

    @Override
    protected void init() {
        load();
        tabs.clear();
        int x = left(), y = top();
        search = addRenderableWidget(new EditBox(font, x + 10, y + 25, LIST + 2, 15, Component.translatable("gui.deadhorizon.search")));
        search.setHint(Component.translatable("gui.deadhorizon.search"));
        search.setMaxLength(40);
        search.setValue(query);
        search.setResponder(s -> {
            if (s.equals(query)) return;
            query = s;
            filter();
        });
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            tabs.add(addRenderableWidget(new Ui.FlatButton(x + 168 + i % 4 * 52, y + 24 + i / 4 * 17, 50, 15, Component.translatable("gui.deadhorizon." + TABS[i]), Ui.AMBER, b -> {
                tab = n;
                filter();
            })));
        }
        previous = addRenderableWidget(new Ui.FlatButton(x + W - 58, y + H - 24, 22, 16, Component.literal("<"), Ui.TEAL, b -> turn(-1)));
        next = addRenderableWidget(new Ui.FlatButton(x + W - 32, y + H - 24, 22, 16, Component.literal(">"), Ui.TEAL, b -> turn(1)));
        back = addRenderableWidget(new Ui.FlatButton(x + 168, y + H - 24, 70, 16, Component.translatable("gui.back"), Ui.BLUE, b -> {
            if (trail.isEmpty()) return;
            Entry e = byItem.get(trail.pop());
            if (e != null) open(e);
        }));
        filter();
        buttons();
        setInitialFocus(search);
    }

    private void turn(int d) {
        if (current != null && !current.ways.isEmpty()) way = Math.floorMod(way + d, current.ways.size());
    }

    @Override
    public void tick() {
        search.tick();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = left(), y = top(), ly = y + 45;
        Ui.window(g, x, y, W, H, title);
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).selected = i == tab;
        Ui.inset(g, x + 8, ly - 1, LIST + 6, ROWS * ROW + 2);
        for (int i = 0; i < ROWS && i + scroll < shown.size(); i++) {
            Entry e = shown.get(i + scroll);
            int ry = ly + i * ROW;
            boolean sel = e == current, hot = mx >= x + 9 && mx < x + 9 + LIST && my >= ry && my < ry + ROW - 1;
            g.fillGradient(x + 9, ry, x + 9 + LIST, ry + ROW - 1, sel ? 0xFF6E2A14 : hot ? 0xFF4A3A2E : 0xFF26211E, sel ? 0xFF3A120A : hot ? 0xFF2E241C : 0xFF1A1614);
            if (sel) g.fill(x + 9, ry, x + 11, ry + ROW - 1, Ui.AMBER);
            g.renderItem(new ItemStack(e.item), x + 13, ry + 1);
            g.drawString(font, font.plainSubstrByWidth(e.item.getDescription().getString(), LIST - 36), x + 33, ry + 5, e.ways.isEmpty() ? 0xFF8D959D : Ui.TEXT);
        }
        if (shown.size() > ROWS) {
            int track = ROWS * ROW, size = Math.max(12, track * ROWS / shown.size()), sy = ly + (track - size) * scroll / (shown.size() - ROWS);
            g.fill(x + LIST + 11, sy, x + LIST + 13, sy + size, Ui.AMBER);
        }
        if (shown.isEmpty()) g.drawCenteredString(font, Component.translatable("gui.deadhorizon.nothing"), x + 9 + LIST / 2, ly + 12, Ui.DIM);
        else Ui.small(g, font, Component.translatable("gui.deadhorizon.found", shown.size()), x + 10, y + H - 13, 0.7F, Ui.DIM);
        links.clear();
        if (current != null) detail(g, x + 168, y + 62, mx, my);
        super.render(g, mx, my, partial);
        for (Object[] l : links)
            if (mx >= (int) l[0] && my >= (int) l[1] && mx < (int) l[0] + (int) l[2] && my < (int) l[1] + (int) l[3]) g.renderTooltip(font, new ItemStack((Item) l[4]), mx, my);
    }

    private void detail(GuiGraphics g, int x, int y, int mx, int my) {
        int w = W - 178;
        Ui.inset(g, x, y, w, 30);
        ItemStack out = new ItemStack(current.item);
        Ui.icon(g, out, x + 3, y + 3, 24);
        var name = font.split(out.getHoverName(), w - 36);
        for (int i = 0; i < Math.min(2, name.size()); i++) g.drawString(font, name.get(i), x + 32, y + (name.size() > 1 ? 5 : 10) + i * 10, Ui.TEXT);
        y += 34;
        String id = BuiltInRegistries.ITEM.getKey(current.item).getPath(), tip = "tip.deadhorizon." + id;
        boolean ours = current.tab != 7;
        if (ours && I18n.exists(tip + ".info")) y = text(g, Component.translatable(tip + ".info"), x, y, w, Ui.DIM);
        if (current.item instanceof GunItem gun) {
            Item ammo = gun.gun.ammo.get();
            Component t = Component.translatable("gui.deadhorizon.uses", ammo.getDescription());
            Ui.small(g, font, t, x, y + 2, 0.8F, Ui.TEAL);
            links.add(new Object[]{x, y, (int) (font.width(t) * 0.8F), 10, ammo});
            y += 12;
        }
        if (current.ways.isEmpty()) {
            g.drawString(font, Component.translatable("gui.deadhorizon.only_found"), x, y + 3, Ui.AMBER);
            if (I18n.exists(tip + ".from")) text(g, Component.translatable(tip + ".from"), x, y + 16, w, Ui.TEXT);
            return;
        }
        Way r = current.ways.get(Math.min(way, current.ways.size() - 1));
        Component where = Component.translatable("gui.deadhorizon.made_at", Component.translatable(r.station));
        g.drawString(font, font.plainSubstrByWidth(where.getString(), w), x, y + 2, Ui.AMBER);
        y += 13;
        if (r.core > 1) {
            g.drawString(font, Component.translatable("gui.deadhorizon.need_core", r.core), x, y, Ui.TEAL);
            y += 11;
        }
        if (current.ways.size() > 1) Ui.small(g, font, Component.translatable("gui.deadhorizon.way", way + 1, current.ways.size()), left() + W - 106, top() + H - 19, 0.75F, Ui.DIM);
        if (r.count > 1) {
            g.drawString(font, Component.translatable("gui.deadhorizon.makes", r.count), x, y, Ui.GREEN);
            y += 11;
        }
        if (r.grid != null) {
            long turn = System.currentTimeMillis() / 1000;
            for (int i = 0; i < 9; i++) {
                int sx = x + i % 3 * 19, sy = y + i / 3 * 19;
                Ui.inset(g, sx, sy, 18, 18);
                ItemStack[] options = r.grid.get(i);
                if (options.length == 0) continue;
                ItemStack s = options[(int) (turn % options.length)];
                g.renderItem(s, sx + 1, sy + 1);
                links.add(new Object[]{sx, sy, 18, 18, s.getItem()});
            }
            g.drawString(font, "=>", x + 62, y + 24, Ui.DIM);
            g.renderItem(new ItemStack(current.item, r.count), x + 78, y + 20);
            g.renderItemDecorations(font, new ItemStack(current.item, r.count), x + 78, y + 20);
            return;
        }
        for (Cost c : r.costs) {
            int have = minecraft == null || minecraft.player == null ? 0 : Cost.have(minecraft.player, c.item());
            Ui.icon(g, new ItemStack(c.item()), x, y - 2, 12);
            String line = c.count() + " " + c.item().getDescription().getString() + "  (" + have + ")";
            boolean hot = mx >= x && mx < x + w && my >= y - 2 && my < y + 10;
            g.drawString(font, font.plainSubstrByWidth(line, w - 16), x + 15, y, have >= c.count() ? 0xFF8BE08F : hot ? 0xFFFFFFFF : 0xFFF08A80);
            links.add(new Object[]{x, y - 2, w, 12, c.item()});
            y += 13;
        }
    }

    private int text(GuiGraphics g, Component t, int x, int y, int w, int color) {
        for (var line : font.split(t, (int) (w / 0.8F))) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(0.8F, 0.8F, 1F);
            g.drawString(font, line, 0, 0, color);
            g.pose().popPose();
            y += 9;
        }
        return y + 2;
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = left(), ly = top() + 45;
        if (mx >= x + 9 && mx < x + 9 + LIST && my >= ly && my < ly + ROWS * ROW) {
            int i = (int) ((my - ly) / ROW) + scroll;
            if (i < shown.size()) {
                trail.clear();
                open(shown.get(i));
                return true;
            }
        }
        for (Object[] l : links) {
            if (mx < (int) l[0] || my < (int) l[1] || mx >= (int) l[0] + (int) l[2] || my >= (int) l[1] + (int) l[3]) continue;
            Entry e = byItem.get((Item) l[4]);
            if (e == null || e == current) return true;
            trail.push(current.item);
            open(e);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, shown.size() - ROWS), scroll - (int) Math.signum(delta) * 2));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            int i = shown.indexOf(current) + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1);
            if (i >= 0 && i < shown.size()) {
                trail.clear();
                open(shown.get(i));
                scroll = Math.max(0, Math.min(Math.max(i - ROWS + 1, scroll), i));
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
