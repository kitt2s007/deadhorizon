package com.deadhorizon;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Plays data/deadhorizon/story.txt one step at a time for everybody in the world. */
public final class Story {
    /** "say" and "chapter" have fixed arguments; the rest keeps the words after the command and the parts behind the bars. */
    private record Step(String var, String val, String cmd, String[] a, String[] part) {
        String arg(int i, String or) {
            return i < a.length ? a[i] : or;
        }

        int num(int i, int or) {
            return i < a.length ? Integer.parseInt(a[i]) : or;
        }

        String part(int i) {
            return i < part.length ? part[i] : "";
        }
    }

    private static final List<Step> STEPS = new ArrayList<>();
    /** Chapter number to the step it starts at. */
    private static final Map<Integer, Integer> CHAPTERS = new LinkedHashMap<>();
    private static final Map<String, String> NAMES = Map.ofEntries(Map.entry("kiet", "kietvu"), Map.entry("db", "ddbcd"), Map.entry("mai", "Mai"), Map.entry("hanh", "Chị Hạnh"), Map.entry("tuan", "Tuấn"),
            Map.entry("son", "Đại úy Sơn"), Map.entry("quan", "Quân"), Map.entry("khai", "Tiến sĩ Khải"), Map.entry("lan", "Bác sĩ Lan"), Map.entry("hac", "Hắc"), Map.entry("cu", "Ông cụ"));
    private static final String[] HERO = {"kiet", "db"};
    private static final String TAG = "dhstory";
    private static int script;

    static {
        load();
    }

    // ---- running state, rebuilt whenever a step starts again
    /** Nobody moves or gets hurt: a scene, a choice or a black screen. */
    public static volatile boolean locked;
    private static volatile int tier; // read by world generation threads
    private static boolean begun, forced, wiped;
    private static int time, limit, clock, talkUntil, spawned;
    private static String goal = "";
    private static float progress = -1;
    @Nullable
    private static Vec3 marker;
    private static final List<LivingEntity> foes = new ArrayList<>();
    private static final List<ItemEntity> things = new ArrayList<>();
    private static List<BlockPos> spots = new ArrayList<>();
    private static final Map<String, StoryNpc> live = new HashMap<>();
    private static final Map<UUID, Integer> votes = new HashMap<>();
    private static String talked = "";
    @Nullable
    private static ServerBossEvent bar;
    private static int angle;
    /** Shorter waits, only for automatic tests. */
    static int fast = 1;

    private Story() {}

    // ---------------------------------------------------------------- the script

    private static void load() {
        try (InputStream in = DeadHorizon.class.getResourceAsStream("/data/deadhorizon/story.txt")) {
            if (in == null) throw new IOException("story.txt is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder all = new StringBuilder();
            for (String l; (l = r.readLine()) != null; ) {
                l = l.strip();
                if (l.isEmpty() || l.startsWith("#")) continue;
                all.append(l);
                String var = "", val = "";
                if (l.startsWith("?")) {
                    int sp = l.indexOf(' '), eq = l.indexOf('=');
                    var = l.substring(1, eq);
                    val = l.substring(eq + 1, sp);
                    l = l.substring(sp + 1).strip();
                }
                if (l.startsWith("==")) {
                    String[] p = l.substring(2).strip().split(" \\| ");
                    CHAPTERS.put(Integer.parseInt(p[0].strip()), STEPS.size());
                    STEPS.add(new Step(var, val, "chapter", p, p));
                } else if (l.startsWith("@")) {
                    String[] p = l.substring(1).split(" \\| ");
                    int sp = p[0].indexOf(' ');
                    String cmd = sp < 0 ? p[0] : p[0].substring(0, sp), rest = sp < 0 ? "" : p[0].substring(sp + 1).strip();
                    STEPS.add(new Step(var, val, cmd, rest.isEmpty() ? new String[0] : rest.split(" "), java.util.stream.Stream.concat(java.util.stream.Stream.of(rest), java.util.Arrays.stream(p).skip(1).map(String::strip)).toArray(String[]::new)));
                } else {
                    int c = l.indexOf(':');
                    String[] a = {l.substring(0, c).strip(), l.substring(c + 1).strip()};
                    STEPS.add(new Step(var, val, "say", a, a));
                }
            }
            script = all.toString().hashCode();
        } catch (IOException e) {
            throw new IllegalStateException("Dead Horizon story", e);
        }
    }

    public static String name(String who) {
        return NAMES.getOrDefault(who, who);
    }

    // ---------------------------------------------------------------- outside view

    static StoryData data(MinecraftServer s) {
        return WorldData.get(s.overworld()).story;
    }

    /** Strength of zombies in the story, 0 when the story is not played. */
    public static int tier() {
        return tier;
    }

    static boolean on(MinecraftServer s) {
        return data(s).mode == 2;
    }

    static void reset() {
        Hunt.clear();
        tune = 0;
        begun = locked = forced = wiped = false;
        tier = 0;
        foes.clear();
        things.clear();
        live.clear();
        votes.clear();
        goal = "";
        marker = null;
        progress = -1;
        talkUntil = 0;
        clock = 0;
        bar = null;
    }

    static void choose(ServerPlayer p, int mode) {
        WorldData d = WorldData.get(p.serverLevel());
        if (d.story.mode != 0 || d.core != null) return;
        d.story.mode = mode;
        d.setDirty();
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            Net.to(o, new Net.Choice("", List.of(), List.of()));
            join(o);
        }
        if (mode == 1) for (ServerPlayer o : p.server.getPlayerList().getPlayers()) GameEvents.outfit(o);
    }

    static void askMode(ServerPlayer p) {
        Net.to(p, new Net.Choice("mode", List.of("Cốt truyện: hành trình của kietvu và ddbcd", "Thủ Lõi: xây căn cứ, chống từng đêm"), List.of()));
    }

    /** Somebody enters a world in which the story is played. */
    static void join(ServerPlayer p) {
        WorldData d = WorldData.get(p.serverLevel());
        StoryData s = d.story;
        if (s.mode != 2) return;
        MinecraftServer server = p.server;
        server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true, server);
        boolean known = p.getUUID().equals(s.heroes[0]) || p.getUUID().equals(s.heroes[1]);
        if (!known) {
            String n = p.getGameProfile().getName();
            int want = n.equalsIgnoreCase(name("kiet")) ? 0 : n.equalsIgnoreCase(name("db")) ? 1 : -1;
            if (want >= 0) {
                if (s.heroes[want] != null && s.heroes[1 - want] == null) s.heroes[1 - want] = s.heroes[want];
                s.heroes[want] = p.getUUID();
            } else if (s.heroes[0] == null) s.heroes[0] = p.getUUID();
            else if (s.heroes[1] == null) s.heroes[1] = p.getUUID();
            if (s.chapter > 1 || s.chapter == 1 && s.save != null) { // came later: catch up
                gun(p, GunType.P9, 64);
                if (s.chapter >= 3) gun(p, GunType.A5, 64);
                give(p, new ItemStack(DeadHorizon.MEDKIT.get(), 2));
                toSave(p);
            }
        }
        d.setDirty();
    }

    private static void gun(ServerPlayer p, GunType g, int ammo) {
        ItemStack gun = new ItemStack(DeadHorizon.GUNS.get(g).get());
        GunItem.setAmmo(gun, g.magazine);
        give(p, gun);
        give(p, new ItemStack(g.ammo.get(), ammo));
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    static void swap(ServerPlayer p) {
        StoryData s = data(p.server);
        if (s.mode != 2 || locked) return;
        UUID a = s.heroes[0];
        s.heroes[0] = s.heroes[1];
        s.heroes[1] = a;
        for (String h : HERO) drop(h);
        WorldData.get(p.serverLevel()).setDirty();
        int me = p.getUUID().equals(s.heroes[0]) ? 0 : 1;
        p.displayClientMessage(Component.translatable("msg.deadhorizon.story_role", name(HERO[me])).withStyle(ChatFormatting.GOLD), false);
    }

    static void toSave(ServerPlayer p) {
        StoryData s = data(p.server);
        ServerLevel l = p.server.getLevel(s.saveWorld);
        if (s.save == null || l == null) return;
        p.stopRiding();
        p.teleportTo(l, s.save.getX() + 0.5, s.save.getY() + 0.1, s.save.getZ() + 0.5, p.getYRot(), 0F);
    }

    static void talkedTo(ServerPlayer p, StoryNpc n) {
        talked = n.who();
        if (!locked && !"talk".equals(current(data(p.server)).cmd)) {
            String[] idle = switch (n.who()) {
                case "mai" -> new String[]{"Chú ơi, trời hồi xưa có xanh thật không?", "Em vẽ hai chú nè. Chú kia bị em vẽ thiếu cái tai."};
                case "tuan" -> new String[]{"Xe kêu lạ thì đập nhẹ một cái. Người cũng vậy.", "Tôi mà không đùa là tôi khóc đó."};
                case "son" -> new String[]{"Đếm đạn trước khi đi. Đếm người khi về.", "Đứng gác thì đừng ngồi."};
                case "quan" -> new String[]{"Em gác được mà, anh cứ đi đi.", "Anh dạy em bắn trúng đầu với!"};
                case "hanh" -> new String[]{"Đưa tay đây tôi băng cho. Đừng có gồng.", "Ngủ đi. Tôi trông cho."};
                default -> new String[]{"..."};
            };
            bark(p.server, n.who(), idle[p.getRandom().nextInt(idle.length)]);
        }
    }

    static void vote(ServerPlayer p, int option) {
        StoryData s = data(p.server);
        if (s.mode == 0) choose(p, option == 0 ? 2 : 1);
        else if ("choice".equals(current(s).cmd)) {
            votes.put(p.getUUID(), option);
            sendChoice(p.server, current(s));
        }
    }

    static void track(ServerPlayer p, int n) {
        StoryData s = data(p.server);
        String id = List.copyOf(Signs.ALL.keySet()).get(n);
        if (!s.hunts.containsKey(id)) return;
        s.track = id;
        Hunt.book(p.server, s);
    }

    /** G: next line. */
    static void hurry(ServerPlayer p) {
        String c = current(data(p.server)).cmd;
        if (time > 5 && (c.equals("say") && locked || c.equals("credits") && time > 40)) limit = 0;
    }

    /** For the host when something is stuck. */
    static void skip(MinecraftServer s) {
        forced = true;
        if (data(s).mode != 2) forced = false;
    }

    /** Jumps to a chapter, for testing. */
    static boolean jump(MinecraftServer server, int chapter) {
        StoryData s = data(server);
        if (!CHAPTERS.containsKey(chapter)) return false;
        cleanup();
        s.mode = 2;
        s.scene = s.fade = s.done = false;
        s.step = CHAPTERS.get(chapter);
        s.vars.putIfAbsent("secret", "1");
        s.vars.putIfAbsent("food", "1");
        s.vars.putIfAbsent("trust", "2");
        s.vars.putIfAbsent("save", "1");
        s.vars.putIfAbsent("hac", "1");
        s.vars.putIfAbsent("quan", "1");
        s.vars.putIfAbsent("khai", "1");
        s.vars.putIfAbsent("son", "1");
        if (chapter == 9) s.hunts.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) join(p);
        if (chapter > 4 && !s.places.containsKey("camp") && !heroes(server).isEmpty()) {
            place(server, "refugee_center");
            s.places.put("camp", s.site);
        }
        begun = false;
        return true;
    }

    static String status(MinecraftServer server) {
        StoryData s = data(server);
        Step c = current(s);
        return "mode " + s.mode + " chapter " + s.chapter + " step " + s.step + "/" + STEPS.size() + " " + c.cmd + " " + String.join(" ", c.a) + " time " + time + " foes " + foes.size() + " goal '" + goal + "' progress " + progress
                + " scene " + s.scene + " cast " + s.cast.keySet() + " vars " + s.vars + (marker == null ? "" : " marker " + BlockPos.containing(marker).toShortString()) + hunts(s) + (s.site == null ? "" : " site " + s.site.name() + " " + s.site.center().toShortString());
    }

    private static String hunts(StoryData s) {
        StringBuilder b = new StringBuilder();
        s.hunts.forEach((k, t) -> {
            BlockPos p = t.lair != null ? t.lair.center() : t.at[Math.min(4, t.found)];
            b.append(" {").append(k).append(' ').append(t.found).append(' ').append(t.dead).append(' ').append(p.getX()).append(' ').append(p.getZ()).append(' ').append(t.lair == null ? "-" : t.lair.box().minY() + 1).append('}');
        });
        return b + " fight '" + Hunt.fight + "'";
    }

    private static Step current(StoryData s) {
        return STEPS.get(Math.min(s.step, STEPS.size() - 1));
    }

    // ---------------------------------------------------------------- people

    /** Players who can act. */
    private static List<ServerPlayer> heroes(MinecraftServer s) {
        List<ServerPlayer> l = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p.isAlive() && !p.isSpectator() && !Downed.is(p)) l.add(p);
        return l;
    }

    @Nullable
    private static ServerPlayer hero(MinecraftServer server, int i) {
        UUID u = data(server).heroes[i];
        return u == null ? null : server.getPlayerList().getPlayer(u);
    }

    /** The body that speaks a line, null for a voice on the radio. */
    @Nullable
    private static LivingEntity body(MinecraftServer server, String who) {
        for (int i = 0; i < 2; i++) if (HERO[i].equals(who) && hero(server, i) != null) return hero(server, i);
        StoryNpc n = live.get(who);
        return n != null && n.isAlive() ? n : null;
    }

    /** Keeps everyone who belongs here alive and in place. */
    private static void keep(MinecraftServer server, StoryData s) {
        List<ServerPlayer> all = heroes(server);
        if (all.isEmpty()) return;
        for (int i = 0; i < 2; i++) { // an empty seat is filled by a companion with the same name
            boolean here = hero(server, i) != null || s.done;
            if (here) drop(HERO[i]);
            else if (!s.cast.containsKey(HERO[i])) s.cast.put(HERO[i], new StoryData.Role(StoryNpc.FOLLOW, all.get(0).level().dimension(), all.get(0).blockPosition(), 0));
        }
        for (var e : s.cast.entrySet()) {
            StoryData.Role r = e.getValue();
            StoryNpc n = live.get(e.getKey());
            if (r.mode == StoryNpc.FOLLOW) {
                if (n != null && n.isAlive() && !n.isRemoved() && n.level() == all.get(0).level()) {
                    r.world = n.level().dimension();
                    r.pos = n.blockPosition();
                    continue;
                }
                r.world = all.get(0).level().dimension();
                r.pos = beside(all.get(0), 2, 5);
            } else if (n != null && n.isAlive() && !n.isRemoved()) continue;
            ServerLevel l = server.getLevel(r.world);
            if (l == null || !l.isPositionEntityTicking(r.pos)) continue;
            if (n != null) n.discard();
            n = DeadHorizon.STORY_NPC.get().create(l);
            if (n == null) continue;
            String who = e.getKey().equals("statue0") ? HERO[0] : e.getKey().equals("statue1") ? HERO[1] : e.getKey();
            double lift = r.mode == StoryNpc.STATUE ? (who.equals(HERO[0]) ? -0.2 : 0.2) : 0;
            n.moveTo(r.pos.getX() + 0.5 + lift, r.pos.getY(), r.pos.getZ() + 0.5, r.yaw, 0F);
            n.yBodyRot = n.yHeadRot = r.yaw;
            n.setup(who, r.mode);
            l.addFreshEntity(n);
            live.put(e.getKey(), n);
        }
    }

    private static void drop(String who) {
        StoryNpc n = live.remove(who);
        if (n != null) n.discard();
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) data(server).cast.remove(who);
    }

    static BlockPos beside(ServerPlayer p, double min, double max) {
        List<BlockPos> near = StoryMap.flood(p.serverLevel(), p.blockPosition(), 8, 200);
        List<BlockPos> ok = StoryMap.spread(near, 1, 0, p.getRandom(), q -> q.distSqr(p.blockPosition()) >= min * min && q.distSqr(p.blockPosition()) <= max * max && free(p.serverLevel(), q));
        return ok.isEmpty() ? p.blockPosition() : ok.get(0);
    }

    private static boolean free(ServerLevel l, BlockPos p) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(p).inflate(0.4)).isEmpty();
    }

    private static float face(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90F;
    }

    // ---------------------------------------------------------------- the loop

    static void tick(MinecraftServer server) {
        WorldData d = WorldData.get(server.overworld());
        StoryData s = d.story;
        if (s.mode != 2 || server.getPlayerList().getPlayers().isEmpty()) return;
        tier = s.tier;
        clock++;
        if (s.script != script) { // the story was edited by an update: back to the start of the chapter
            if (s.script != 0 && s.chapter > 0 && !s.done) {
                s.step = CHAPTERS.getOrDefault(s.chapter, 0);
                s.scene = s.fade = false;
            }
            if (s.done) s.step = STEPS.size();
            s.script = script;
            begun = false;
        }
        locked = s.scene || s.fade;
        playMusic();
        if (clock % 10 == 0) keep(server, s);
        if (s.done || s.step >= STEPS.size()) {
            if (clock % 10 == 0) sync(server, s);
            return;
        }
        List<ServerPlayer> all = heroes(server);
        if (all.isEmpty()) { // everybody is down
            wiped = true;
            return;
        }
        if (wiped) {
            wiped = false;
            if (!foes.isEmpty()) {
                cleanup();
                begun = false;
                talkUntil = clock + 80;
                for (ServerPlayer p : server.getPlayerList().getPlayers()) p.displayClientMessage(Component.translatable("msg.deadhorizon.story_retry").withStyle(ChatFormatting.GOLD), false);
                return;
            }
        }
        for (int n = 0; n < 24 && s.step < STEPS.size(); n++) {
            Step c = STEPS.get(s.step);
            if (!c.var.isEmpty() && !c.val.equals(s.vars.get(c.var))) {
                s.step++;
                begun = false;
                continue;
            }
            if (!begun) {
                time = 0;
                limit = 0;
                spawned = 0;
            }
            boolean first = !begun;
            begun = true;
            boolean done = run(server, s, c, first, heroes(server));
            time++;
            if (forced && c.cmd.equals("hunt")) {
                forced = false;
                Hunt.force(server, s, c.a, heroes(server));
            }
            if (!done && !forced) break;
            if (forced && c.cmd.equals("go")) warp(server, s, "edge");
            forced = false;
            cleanup();
            s.step++;
            begun = false;
            d.setDirty();
            if (c.cmd.equals("say") || s.done) break;
        }
        if (clock % 5 == 0) sync(server, s);
        if (clock % 200 == 0) d.setDirty();
    }

    /** Ends whatever the current step put into the world. */
    private static void cleanup() {
        for (LivingEntity e : foes) if (e.isAlive()) {
            if (e.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            e.discard();
        }
        foes.clear();
        Hunt.clear();
        things.forEach(Entity::discard);
        things.clear();
        spots = new ArrayList<>();
        votes.clear();
        goal = "";
        marker = null;
        progress = -1;
        talked = "";
        for (StoryNpc n : live.values()) {
            n.post = null;
            n.mortal = false;
        }
        if (bar != null) bar.removeAllPlayers();
        bar = null;
    }

    private static void sync(MinecraftServer server, StoryData s) {
        Component left = foes.isEmpty() ? null : Component.literal(String.valueOf(foes.size()));
        Step c = s.step < STEPS.size() ? current(s) : null;
        boolean count = c != null && (c.cmd.equals("fight") || c.cmd.equals("raid"));
        String title = s.chapter == 0 ? "" : STEPS.get(CHAPTERS.get(s.chapter)).part(1);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean here = marker != null && (s.site == null || p.level().dimension() == s.site.world() || c != null && !c.cmd.equals("go"));
            Net.to(p, new Net.Tale(s.mode, s.chapter, title, s.heroes[0] == null ? "" : s.heroes[0].toString(), s.heroes[1] == null ? "" : s.heroes[1].toString(), goal, count && left != null ? foes.size() : 0, progress, here, here ? marker : Vec3.ZERO, s.scene, s.fade, s.done, Hunt.mist));
        }
    }

    static void bark(MinecraftServer server, String who, String text) {
        int ticks = readTime(text);
        talkUntil = Math.max(clock, talkUntil) + ticks;
        send(server, who, text, ticks);
    }

    private static int readTime(String text) {
        return (26 + text.length() * 5 / 4) / fast;
    }

    private static void send(MinecraftServer server, String who, String text, int ticks) {
        StoryData s = data(server);
        UUID u = who.equals(HERO[0]) ? s.heroes[0] : who.equals(HERO[1]) ? s.heroes[1] : null;
        boolean voice = !who.isEmpty() && body(server, who) == null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, new Net.Line(who, who.isEmpty() ? "" : name(who), u == null ? "" : u.toString(), text, ticks, voice));
    }

    // ---------------------------------------------------------------- the steps

    /** @return true when the step is over */
    private static boolean run(MinecraftServer server, StoryData s, Step c, boolean first, List<ServerPlayer> all) {
        if (all.isEmpty()) return false;
        ServerPlayer lead = all.get(0);
        ServerLevel level = lead.serverLevel();
        switch (c.cmd) {
            case "chapter" -> {
                if (limit == 0) {
                    if (clock < talkUntil) return false;
                    limit = 1;
                    time = 0;
                    s.chapter = Integer.parseInt(c.a[0].strip());
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        Net.to(p, new Net.Title("Chương " + s.chapter, c.part(1), c.part(2)));
                        p.playNotifySound(ModSounds.get("omega.stomp"), SoundSource.MASTER, 0.7F, 0.6F);
                    }
                }
                return time > 90;
            }
            case "say" -> {
                if (!s.scene && !s.fade) {
                    bark(server, c.a[0], c.a[1]);
                    return true;
                }
                if (first) {
                    limit = readTime(c.a[1]);
                    send(server, c.a[0], c.a[1], limit);
                    LivingEntity b = body(server, c.a[0]);
                    if (s.scene && !s.fade) shot(server, b == null || b.distanceTo(lead) > 60 ? all.get(level.random.nextInt(all.size())) : b, limit + 30);
                }
                return time >= limit;
            }
            case "scene" -> {
                if (c.arg(0, "").equals("off")) {
                    s.scene = false;
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        if (s.chapter > 1) p.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
                        Net.to(p, Net.Shot.NONE);
                        p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 60, 3, false, false, false));
                    }
                    return true;
                }
                if (clock < talkUntil) return false;
                keep(server, s);
                gather(server, s, c.arg(0, ""), all);
                s.scene = true;
                for (ServerPlayer p : all) p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 6000, 0, false, false, false));
                return true;
            }
            case "fade" -> {
                s.fade = c.num(0, 0) == 1;
                locked = s.fade || s.scene;
                if (first) sync(server, s);
                return time > (s.fade ? 14 : 2);
            }
            case "tier" -> s.tier = tier = c.num(0, 1);
            case "time" -> {
                ServerLevel o = server.overworld();
                long now = o.getDayTime();
                o.setDayTime(now - now % 24000L + (now % 24000L > c.num(0, 0) ? 24000L : 0) + c.num(0, 0));
            }
            case "dim" -> s.world = switch (c.arg(0, "")) {
                case "nether" -> Level.NETHER;
                case "end" -> Level.END;
                default -> Level.OVERWORLD;
            };
            case "site" -> place(server, c.arg(0, ""));
            case "remember" -> s.places.put(c.arg(0, ""), s.site);
            case "recall" -> {
                s.site = s.places.getOrDefault(c.arg(0, ""), s.site);
                s.world = Level.OVERWORLD;
            }
            case "warp" -> warp(server, s, c.arg(0, "edge"));
            case "save" -> mark(s, lead);
            case "rest" -> {
                for (ServerPlayer p : all) {
                    p.heal(40F);
                    p.getFoodData().eat(20, 1F);
                    if (Infection.left(p) > 0) Infection.cure(p);
                }
                mark(s, lead);
                lead.server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.deadhorizon.story_rest").withStyle(ChatFormatting.GREEN), true);
            }
            case "npc" -> cast(server, s, c.arg(0, ""), c.arg(1, "near"), mode(c.arg(2, "stay")), lead);
            case "mode" -> {
                StoryData.Role r = s.cast.get(c.arg(0, ""));
                if (r != null) {
                    r.mode = mode(c.arg(1, "stay"));
                    StoryNpc n = live.get(c.arg(0, ""));
                    if (n != null) n.setup(n.who(), r.mode);
                }
            }
            case "gone" -> drop(c.arg(0, ""));
            case "set" -> s.vars.put(c.arg(0, ""), c.arg(1, ""));
            case "give" -> gift(all, c.arg(0, ""), c.num(1, 1));
            case "title" -> {
                if (limit == 0) {
                    limit = 1;
                    server.getPlayerList().getPlayers().forEach(p -> Net.to(p, new Net.Title(c.part(0), c.part(1), c.part(2))));
                }
                return time > 100;
            }
            case "knock" -> level.playSound(null, lead.blockPosition().offset(6, 0, 4), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.BLOCKS, 0.5F, 1.4F);
            case "campfire" -> {
                BlockPos f = beside(lead, 2, 4);
                level.setBlock(f, net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(), 3);
            }
            case "dog" -> Hunt.giveDog(lead);
            case "music" -> music(level, lead.position(), 2F);
            case "hunt", "signs" -> {
                boolean kill = c.cmd.equals("hunt");
                if (first) Hunt.begin(server.overworld(), s, c.a, kill && s.places.containsKey("camp") ? s.places.get("camp").center() : lead.blockPosition());
                if (clock % 100 == 0) Hunt.book(server, s);
                String text = Hunt.tick(server, s, c.a, kill, time, all, c.part(1));
                if (text == null) return true;
                goal = text;
                int gone = 0;
                for (String id : c.a) gone += s.hunts.get(id).dead ? 5 : s.hunts.get(id).found;
                progress = gone / (5F * c.a.length);
                if (Hunt.fight.isEmpty()) {
                    foes.removeIf(e -> !e.isAlive());
                    if (time > 0 && time % 1500 == 0 && foes.size() < 6) wave(server, s, "runner*2 walker*3 swarmer*1", 1, 16, null);
                }
                return false;
            }
            case "effect" -> BuiltInRegistries.MOB_EFFECT.getOptional(new ResourceLocation(c.arg(0, ""))).ifPresent(e -> all.forEach(p -> p.addEffect(new MobEffectInstance(e, c.num(1, 200), 0, false, false, true))));
            case "snd" -> server.getPlayerList().getPlayers().forEach(p -> p.playNotifySound(ModSounds.get(c.arg(0, "")), SoundSource.MASTER, 1F, 1F));
            case "boom", "shake" -> server.getPlayerList().getPlayers().forEach(p -> {
                p.playNotifySound(ModSounds.get("explosion"), SoundSource.MASTER, 1.2F, 0.5F);
                p.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX() + 12, p.getY() + 2, p.getZ(), 3, 4, 2, 4, 0);
            });
            case "clear" -> {
                Vec3 at = s.site != null && s.site.world() == level.dimension() ? Vec3.atCenterOf(s.site.center()) : lead.position();
                level.getEntitiesOfClass(HordeZombie.class, new AABB(at, at).inflate(c.num(0, 40))).forEach(Entity::discard);
            }
            case "folk" -> folk(level, lead, c.num(0, 3));
            case "wait" -> {
                return time >= c.num(0, 20);
            }
            case "go" -> {
                return go(server, s, c, all);
            }
            case "talk" -> {
                goal = c.part(1);
                StoryNpc n = live.get(c.arg(0, ""));
                if (n != null) {
                    marker = n.getEyePosition().add(0, 0.7, 0);
                    if (s.chapter == 1 && time % 90 < 24 && time % 8 == 0) level.playSound(null, n.blockPosition(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.BLOCKS, 0.8F, 1.5F);
                    if (time % 40 == 0) n.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, false, false));
                }
                if (n != null) { // walking up to somebody is enough
                    boolean by = false;
                    for (ServerPlayer p : all) if (p.level() == n.level() && p.distanceTo(n) < 2.6) by = true;
                    limit = by ? limit + 1 : 0;
                    if (limit > 25) return true;
                }
                return talked.equals(c.arg(0, ""));
            }
            case "choice" -> {
                return choice(server, s, c, first, all);
            }
            case "fight" -> {
                goal = c.part(0);
                if (first) wave(server, s, c.part(1), 1 + 0.4 * (all.size() - 1), 12, null);
                return hunt();
            }
            case "raid" -> {
                goal = c.part(0);
                if (first) raid(level, lead, Math.max(1, (int) Math.round(Integer.parseInt(c.part(1)) * (all.size() > 1 ? 1.3 : 1))));
                return hunt();
            }
            case "duel" -> {
                goal = c.part(1);
                if (first) duel(level, lead, c.arg(0, "hac"), c.num(1, 300) * (all.size() > 1 ? 1.6F : 1F));
                if (!foes.isEmpty() && bar != null) {
                    LivingEntity e = foes.get(0);
                    bar.setProgress(Math.max(0F, e.getHealth() / e.getMaxHealth()));
                    all.forEach(bar::addPlayer);
                }
                return hunt();
            }
            case "boss" -> {
                goal = c.part(1);
                if (first) boss(server, s, ZombieType.valueOf(c.arg(0, "").toUpperCase(java.util.Locale.ROOT)), Float.parseFloat(c.arg(1, "0.1")), c.arg(2, ""));
                return hunt();
            }
            case "hold" -> {
                goal = c.part(1);
                return hold(server, s, c, 0, all, null);
            }
            case "zone" -> {
                goal = c.part(1);
                return hold(server, s, c, 1, all, null);
            }
            case "pads" -> {
                goal = c.part(1);
                return hold(server, s, c, 2, all, null);
            }
            case "protect" -> {
                goal = c.part(1);
                StoryNpc n = live.get(c.arg(0, ""));
                if (n == null) return time > 200; // cannot happen unless the place vanished
                if (first) {
                    n.getAttribute(Attributes.MAX_HEALTH).setBaseValue(90 + s.tier * 35);
                    n.setHealth(n.getMaxHealth());
                    bar = new ServerBossEvent(Component.literal(name(n.who())), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
                }
                n.mortal = true;
                marker = n.getEyePosition().add(0, 0.7, 0);
                bar.setProgress(Math.max(0F, n.getHealth() / n.getMaxHealth()));
                all.forEach(bar::addPlayer);
                if (!n.isAlive()) {
                    cleanup();
                    begun = false;
                    live.remove(c.arg(0, ""));
                    keep(server, s);
                    all.forEach(p -> p.displayClientMessage(Component.translatable("msg.deadhorizon.story_lost", name(c.arg(0, ""))).withStyle(ChatFormatting.RED), false));
                    time = -1;
                    return false;
                }
                return hold(server, s, c, 3, all, n);
            }
            case "find" -> {
                return find(s, c, first, all);
            }
            case "heal" -> {
                s.healed = true;
                for (ServerLevel l : server.getAllLevels()) {
                    List<HordeZombie> rest = new ArrayList<>();
                    for (Entity e : l.getAllEntities()) if (e instanceof HordeZombie z && z.isAlive()) rest.add(z);
                    rest.forEach(z -> z.hurt(l.damageSources().genericKill(), Float.MAX_VALUE));
                }
                server.overworld().setWeatherParameters(120000, 0, false, false);
            }
            case "launch" -> {
                if (first) wide(server, lead.position().add(0, 3, 0), 15, 7, 200, 0.5);
                if (time % 6 == 0) rocket(level, lead.position().add(level.random.nextGaussian() * 9, 1, level.random.nextGaussian() * 9), 0x7CF6D8, 0xFFF2B0);
                if (time % 20 == 0) {
                    Vec3 at = lead.position();
                    Net.beam(level, -1, at.add(6, 0, 0), List.of(at.add(6, 60, 0)), 0x7CF6D8, 0.5F);
                    Net.beam(level, -1, at.add(-6, 0, 0), List.of(at.add(-6, 60, 0)), 0x7CF6D8, 0.5F);
                }
                return time > 130;
            }
            case "statue" -> statue(server, s);
            case "reveal" -> {
                if (s.square == null) return true;
                ServerLevel o = server.overworld();
                Vec3 at = Vec3.atBottomCenterOf(s.square);
                if (first) wide(server, at.add(0, 4, 0), 11, 3.5, 150, 0.35);
                if (time >= 30 && time <= 78 && time % 8 == 6) {
                    int y = 6 - (time - 30) / 8;
                    StoryMap.veil(o, s.square, y, y, false);
                    o.sendParticles(ParticleTypes.CLOUD, at.x, at.y + y + 2.5, at.z, 40, 1.8, 0.3, 0.8, 0.03);
                    o.playSound(null, s.square, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 2F, 0.8F);
                }
                if (time > 80 && time % 10 == 0) rocket(o, at.add(level.random.nextGaussian() * 7, 1, -5 + level.random.nextGaussian() * 2), 0xFFC64A, 0x58A6E8);
                return time > 145;
            }
            case "orbit" -> {
                if (s.square == null) return true;
                if (first) wide(server, Vec3.atBottomCenterOf(s.square).add(0, 4, 0), 9, 2, 180, 2.4);
                return time > 170;
            }
            case "credits" -> {
                if (first) {
                    limit = 620;
                    credits(server, s);
                    if (s.square != null) wide(server, Vec3.atBottomCenterOf(s.square).add(0, 5, 0), 14, 6, 640, 3.0);
                }
                return time >= limit;
            }
            case "end" -> {
                s.done = true;
                s.scene = s.fade = false;
                s.step = STEPS.size();
                Endgame.record(WaveManager.day(server.overworld()), true);
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    Net.to(p, Net.Shot.NONE);
                    Net.to(p, new Net.Credits(List.of()));
                    p.sendSystemMessage(Component.translatable("msg.deadhorizon.story_end").withStyle(ChatFormatting.GREEN));
                }
            }
            default -> com.mojang.logging.LogUtils.getLogger().error("Unknown story command {}", c.cmd);
        }
        return true;
    }

    private static int mode(String m) {
        return switch (m) {
            case "follow" -> StoryNpc.FOLLOW;
            case "cower" -> StoryNpc.COWER;
            default -> StoryNpc.STAY;
        };
    }

    private static void mark(StoryData s, ServerPlayer p) {
        s.save = p.blockPosition();
        s.saveWorld = p.level().dimension();
    }

    private static Item item(String id) {
        Item i = BuiltInRegistries.ITEM.get(DeadHorizon.rl(id));
        return i != Items.AIR ? i : BuiltInRegistries.ITEM.get(new ResourceLocation(id));
    }

    private static void gift(List<ServerPlayer> all, String id, int n) {
        Item i = item(id);
        for (ServerPlayer p : all) {
            ItemStack g = new ItemStack(i, n);
            if (i instanceof GunItem gun) {
                GunItem.setAmmo(g, gun.gun.magazine);
                if (tier > 1) Arms.roll(g, p.getRandom(), tier + 2);
            }
            give(p, g);
            p.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1F);
            p.sendSystemMessage(Component.literal("+ " + n + " ").append(i.getDescription()).withStyle(ChatFormatting.GREEN));
            if (i == DeadHorizon.MOTORBIKE.get() || i == DeadHorizon.EMBER_CORE.get() || i == DeadHorizon.VOID_CORE.get()) break; // one is enough for two
        }
    }

    // ---------------------------------------------------------------- places

    private static void place(MinecraftServer server, String name) {
        StoryData s = data(server);
        ServerLevel l = server.getLevel(s.world);
        ServerPlayer lead = heroes(server).get(0);
        if (l == null) return;
        long start = System.currentTimeMillis();
        boolean over = s.world == Level.OVERWORLD;
        BlockPos from = lead.level() == l ? lead.blockPosition() : over ? s.site != null && s.site.world() == Level.OVERWORLD ? s.site.center() : l.getSharedSpawnPos() : s.world == Level.END ? new BlockPos(1400, 60, 0) : new BlockPos(lead.getBlockX() / 8, 64, lead.getBlockZ() / 8);
        var box = over ? StoryMap.build(l, name, from, s.chapter == 1 ? 60 : 200, s.chapter == 1 ? 260 : 380) : StoryMap.locate(l, name, from);
        if (box == null && !over) box = StoryMap.build(l, name, from, 60, 200);
        if (box == null) {
            com.mojang.logging.LogUtils.getLogger().error("The story could not place {}", name);
            return;
        }
        s.site = new StoryData.Site(name, s.world, box);
        com.mojang.logging.LogUtils.getLogger().info("Story: {} ready in {} ms", name, System.currentTimeMillis() - start);
        if (over) {
            WorldData d = WorldData.get(l);
            d.pois.add(new Pois.Poi(name, s.site.center().getX(), s.site.center().getZ(), true, "overworld"));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.sendPois(p, d, "");
        }
    }

    private static void warp(MinecraftServer server, StoryData s, String how) {
        ServerLevel l = s.site == null ? null : server.getLevel(s.site.world());
        if (l == null) return;
        boolean plaza = how.equals("plaza") && s.square != null;
        BlockPos at = plaza ? s.square.offset(0, 0, 7) : StoryMap.arrive(l, s.site.box(), how.equals("in") || how.equals("roof"));
        Vec3 look = Vec3.atCenterOf(plaza ? s.square : s.site.center());
        List<BlockPos> near = StoryMap.spread(StoryMap.flood(l, at, 5, 60), server.getPlayerList().getPlayerCount(), 2, l.random, q -> true);
        int i = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive()) continue;
            Downed.clear(p);
            p.stopRiding();
            BlockPos q = i < near.size() ? near.get(i++) : at;
            p.teleportTo(l, q.getX() + 0.5, q.getY() + 0.1, q.getZ() + 0.5, face(Vec3.atCenterOf(q), look), 0F);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
        }
        l.getEntitiesOfClass(HordeZombie.class, new AABB(at).inflate(how.equals("in") ? 14 : 10)).forEach(Entity::discard);
        s.save = near.isEmpty() ? at : near.get(0);
        s.saveWorld = l.dimension();
        for (var e : s.cast.entrySet()) if (e.getValue().mode == StoryNpc.FOLLOW) {
            StoryNpc n = live.remove(e.getKey());
            if (n != null) n.discard();
        }
    }

    private static void cast(MinecraftServer server, StoryData s, String who, String where, int mode, ServerPlayer lead) {
        StoryNpc old = live.remove(who);
        if (old != null) old.discard();
        ServerLevel l = lead.serverLevel();
        BlockPos at;
        if (where.equals("near") || s.site == null || s.site.world() != l.dimension()) at = beside(lead, 2.5, 6);
        else {
            List<BlockPos> in = inside(l, s, lead);
            BlockPos mid = s.site.center();
            if (where.equals("site")) {
                BlockPos best = null;
                for (BlockPos p : in) if (best == null || p.distSqr(mid) < best.distSqr(mid)) best = p;
                at = best;
            } else at = in.get(in.size() - 1 - Math.min(in.size() - 1, l.random.nextInt(6)));
        }
        s.cast.put(who, new StoryData.Role(mode, l.dimension(), at, face(Vec3.atCenterOf(at), lead.position())));
        keep(server, s);
    }

    /** Spots of the current place that can be walked to, nearest first. */
    private static List<BlockPos> inside(ServerLevel l, StoryData s, ServerPlayer from) {
        List<BlockPos> all = StoryMap.flood(l, from.blockPosition(), 64, 9000);
        if (s.site != null && s.site.world() == l.dimension()) {
            var b = s.site.box();
            List<BlockPos> in = new ArrayList<>(all);
            in.removeIf(p -> !b.isInside(p));
            List<BlockPos> under = new ArrayList<>(in);
            under.removeIf(p -> !StoryMap.roofed(l, p));
            if (under.size() >= 60) return under; // rooms rather than the yard
            if (in.size() >= 40) return in;
        }
        List<BlockPos> near = new ArrayList<>(all);
        near.removeIf(p -> p.distSqr(from.blockPosition()) > 26 * 26);
        if (near.isEmpty()) near.add(from.blockPosition());
        return near;
    }

    private static void folk(ServerLevel l, ServerPlayer lead, int n) {
        if (!l.getEntitiesOfClass(Survivor.class, lead.getBoundingBox().inflate(48)).isEmpty()) return;
        List<BlockPos> at = StoryMap.spread(StoryMap.flood(l, lead.blockPosition(), 16, 500), n, 5, l.random, p -> p.distSqr(lead.blockPosition()) > 16);
        for (int i = 0; i < at.size(); i++) {
            Survivor v = DeadHorizon.SURVIVOR.get().create(l);
            if (v == null) continue;
            v.moveTo(at.get(i).getX() + 0.5, at.get(i).getY(), at.get(i).getZ() + 0.5, l.random.nextFloat() * 360F, 0F);
            v.settle(new int[]{0, 1, 4, 3, 2}[i % 5], at.get(i));
            l.addFreshEntity(v);
        }
    }

    private static boolean go(MinecraftServer server, StoryData s, Step c, List<ServerPlayer> all) {
        goal = c.part(1);
        if (s.site == null) return true;
        var b = s.site.box();
        marker = Vec3.atCenterOf(s.site.center()).add(0, 4, 0);
        int r = c.num(0, 24);
        for (ServerPlayer p : all) {
            if (p.level().dimension() != s.site.world()) continue;
            if (p.getX() > b.minX() - r && p.getX() < b.maxX() + r && p.getZ() > b.minZ() - r && p.getZ() < b.maxZ() + r) {
                mark(s, p);
                for (ServerPlayer o : all) // nobody has to walk the whole way twice
                    if (o != p && (o.level() != p.level() || o.distanceTo(p) > 90)) {
                        o.stopRiding();
                        BlockPos q = beside(p, 2, 5);
                        o.teleportTo(p.serverLevel(), q.getX() + 0.5, q.getY() + 0.1, q.getZ() + 0.5, p.getYRot(), 0F);
                    }
                return true;
            }
        }
        foes.removeIf(e -> !e.isAlive());
        if (!c.part(2).isEmpty()) {
            if (time % 200 == 60 && foes.size() < 14) wave(server, s, c.part(2), 0.8 + 0.3 * (all.size() - 1), 13, null);
        } else if (time > 0 && time % 1100 == 0 && foes.size() < 8) wave(server, s, s.tier > 1 ? "runner*3 swarmer*2" : "runner*2 walker*2", 1, 16, null);
        return false;
    }

    // ---------------------------------------------------------------- fighting

    private static List<BlockPos> ring(ServerLevel l, ServerPlayer p, int min, int n) {
        List<BlockPos> all = StoryMap.flood(l, p.blockPosition(), 28, 3500);
        List<BlockPos> out = StoryMap.spread(all, n, 2, l.random, q -> {
            double d = q.distSqr(p.blockPosition());
            return d >= min * min && d <= 30 * 30 && !l.getBlockState(q).is(net.minecraft.tags.BlockTags.CLIMBABLE);
        });
        for (int i = 0; out.size() < n; i++) { // a tiny room: they come from outside
            double a = l.random.nextDouble() * Math.PI * 2;
            BlockPos q = WaveManager.floor(l, p.blockPosition().offset((int) (Math.cos(a) * 16), 0, (int) (Math.sin(a) * 16)));
            out.add(StoryMap.stand(l, q) || i > 20 ? q : p.blockPosition());
        }
        return out;
    }

    private static void wave(MinecraftServer server, StoryData s, String kinds, double share, int min, @Nullable LivingEntity prey) {
        List<ServerPlayer> all = heroes(server);
        if (all.isEmpty() || kinds.isEmpty()) return;
        List<ZombieType> list = new ArrayList<>();
        share *= WorldData.get(server.overworld()).sizeFactor();
        for (String k : kinds.split(" ")) {
            String[] q = k.split("\\*");
            for (int i = Math.max(1, (int) Math.round(Integer.parseInt(q[1]) * share)); i > 0; i--) list.add(ZombieType.valueOf(q[0].toUpperCase(java.util.Locale.ROOT)));
        }
        ServerPlayer p = all.get(server.overworld().random.nextInt(all.size()));
        ServerLevel l = p.serverLevel();
        List<BlockPos> at = ring(l, p, min, list.size());
        for (int i = 0; i < list.size(); i++) {
            HordeZombie z = spawn(l, list.get(i), at.get(i), s.tier, all.size());
            if (z != null) z.setTarget(prey != null && i % 2 == 0 ? prey : p);
        }
        l.playSound(null, p.blockPosition(), ModSounds.get("zombie.alert"), SoundSource.HOSTILE, 1.4F, 0.9F);
    }

    @Nullable
    private static HordeZombie spawn(ServerLevel l, ZombieType t, BlockPos at, int tier, int players) {
        HordeZombie z = DeadHorizon.ZOMBIES.get(t).get().create(l);
        if (z == null) return null;
        z.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360F, 0F);
        z.applyTier(tier, false, players);
        z.setPersistenceRequired();
        z.addTag(TAG);
        if (!l.addFreshEntity(z)) {
            com.mojang.logging.LogUtils.getLogger().warn("Story: no room for {} at {}", t, at);
            return null;
        }
        foes.add(z);
        return z;
    }

    /** Zombies of a scene that was left behind in a saved world. */
    static boolean stale(Entity e) {
        return e.getTags().contains(TAG) && !foes.contains(e);
    }

    private static void raid(ServerLevel l, ServerPlayer p, int n) {
        List<BlockPos> at = ring(l, p, 13, n);
        for (int i = 0; i < n; i++) {
            StoryNpc r = DeadHorizon.STORY_NPC.get().create(l);
            if (r == null) continue;
            r.moveTo(at.get(i).getX() + 0.5, at.get(i).getY(), at.get(i).getZ() + 0.5, 0F, 0F);
            r.setup("raider" + i % 3, StoryNpc.FOE);
            r.getAttribute(Attributes.MAX_HEALTH).setBaseValue(34 + tier * 16);
            r.setHealth(r.getMaxHealth());
            r.addTag(TAG);
            l.addFreshEntity(r);
            foes.add(r);
        }
    }

    private static void duel(ServerLevel l, ServerPlayer p, String who, float hp) {
        BlockPos at = ring(l, p, 12, 1).get(0);
        StoryNpc r = DeadHorizon.STORY_NPC.get().create(l);
        if (r == null) return;
        r.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        r.setup(who, StoryNpc.FOE);
        r.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        r.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.37);
        r.setHealth(hp);
        r.addTag(TAG);
        l.addFreshEntity(r);
        foes.add(r);
        bar = new ServerBossEvent(Component.literal(name(who)), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
        raidersFor(l, p);
    }

    private static void raidersFor(ServerLevel l, ServerPlayer p) {
        LivingEntity boss = foes.get(0);
        raid(l, p, 2);
        foes.remove(boss);
        foes.add(0, boss);
    }

    /** A leader steps out of its lair. */
    static void leader(MinecraftServer server, Signs.Leader b, ServerPlayer p) {
        for (LivingEntity e : foes) e.discard();
        foes.clear();
        time = 0;
        List<ServerPlayer> all = heroes(server);
        all.remove(p);
        all.add(0, p);
        boss(server, data(server), b.type(), b.soft(), b.id());
    }

    static void dismiss() {
        for (LivingEntity e : foes) e.discard();
        foes.clear();
        marker = null;
    }

    static void marker(@Nullable Vec3 at) {
        marker = at;
    }

    // ---- the music box: a small tune of its own, a little out of tune
    private static final int[] TUNE = {7, 12, 11, 7, 4, 5, 9, 7, 2, 4, 0, 4, 7, 6, 12};
    private static int tune;
    private static Vec3 tuneAt = Vec3.ZERO;
    private static float tuneLoud;
    @Nullable
    private static ServerLevel tuneIn;

    static void music(ServerLevel l, Vec3 at, float loud) {
        tune = TUNE.length * 6;
        tuneAt = at;
        tuneIn = l;
        tuneLoud = loud;
    }

    private static void playMusic() {
        if (tune <= 0 || tuneIn == null) return;
        tune--;
        if (tune % 6 != 0) return;
        int n = TUNE[TUNE.length - 1 - tune / 6];
        float pitch = (float) Math.pow(2, (n - 8 + tuneIn.random.nextGaussian() * 0.18) / 12.0);
        tuneIn.playSound(null, tuneAt.x, tuneAt.y, tuneAt.z, SoundEvents.NOTE_BLOCK_CHIME.get(), SoundSource.RECORDS, tuneLoud, pitch);
    }

    private static void boss(MinecraftServer server, StoryData s, ZombieType t, float soft, String who) {
        List<ServerPlayer> all = heroes(server);
        ServerPlayer p = all.get(0);
        if (!Hunt.fight.isEmpty()) for (ServerPlayer q : all) {
            var lair = s.hunts.get(Hunt.fight).lair;
            if (lair != null && lair.box().inflatedBy(8).isInside(q.blockPosition())) p = q;
        }
        ServerLevel l = p.serverLevel();
        int w = (int) Math.ceil(t.width / 2), h = (int) Math.ceil(t.height);
        BlockPos at = null;
        for (BlockPos q : StoryMap.flood(l, p.blockPosition(), 34, 5000)) {
            double d = q.distSqr(p.blockPosition());
            if (d < 13 * 13 || d > 32 * 32) continue;
            boolean room = true;
            for (int x = -w; x <= w && room; x++) for (int z = -w; z <= w && room; z++) for (int y = t.width > 2 ? 2 : 1; y < h && room; y++) room = StoryMap.open(l, q.offset(x, y, z));
            if (!room) continue;
            at = q;
            if (l.random.nextInt(12) == 0) break;
        }
        if (at == null) at = t.giant() ? WaveManager.floor(l, p.blockPosition().offset(18, 0, 12)) : ring(l, p, 9, 1).get(0);
        HordeZombie z = spawn(l, t, at, s.tier, all.size());
        if (z == null) return;
        for (HordeZombie o : l.getEntitiesOfClass(HordeZombie.class, z.getBoundingBox().inflate(70), o -> o != z && o.kind.boss())) o.discard(); // the one that sleeps here anyway
        com.mojang.logging.LogUtils.getLogger().info("Story: {} appears at {}", t, at);
        z.soften(soft, 0.42F + s.tier * 0.1F);
        if (Signs.ALL.containsKey(who)) z.title(Component.literal(Signs.ALL.get(who).name()));
        z.setTarget(p);
        l.playSound(null, at, ModSounds.get(t == ZombieType.OMEGA ? "omega.roar" : t.id + ".ambient"), SoundSource.HOSTILE, 5F, 0.8F);
    }

    /** Waits until the current enemies are gone; the last ones glow and strays are brought back. */
    static boolean hunt() {
        for (LivingEntity e : foes) if (!e.isAlive() && e instanceof HordeZombie z && z.kind.boss()) com.mojang.logging.LogUtils.getLogger().info("Story: {} is gone after {} ticks: {} health {} at {}", z.kind, time, e.getRemovalReason(), e.getHealth(), e.blockPosition());
        foes.removeIf(e -> !e.isAlive());
        if (foes.isEmpty()) return time > 20;
        LivingEntity near = null;
        if (foes.size() <= 3 || time > 1200) for (LivingEntity e : foes) {
            if (time % 40 == 0) e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, false, false));
            if (near == null) near = e;
        }
        marker = near == null ? null : near.getEyePosition().add(0, 0.8, 0);
        if (time % 100 == 99) strays(time > 1400);
        return false;
    }

    private static void strays(boolean late) {
        for (LivingEntity e : foes) {
            if (!(e.level() instanceof ServerLevel)) continue;
            MinecraftServer server = e.getServer();
            List<ServerPlayer> all = server == null ? List.of() : heroes(server);
            if (all.isEmpty()) return;
            ServerPlayer best = null;
            for (ServerPlayer p : all) if (p.level() == e.level() && (best == null || p.distanceTo(e) < best.distanceTo(e))) best = p;
            if (best == null) best = all.get(0);
            boolean lost = best.level() != e.level() || best.distanceTo(e) > 46 || late && best.distanceTo(e) > 12 && !e.hasLineOfSight(best);
            if (lost && best.level() == e.level()) {
                BlockPos q = ring(best.serverLevel(), best, late ? 7 : 14, 1).get(0);
                e.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            } else if (lost) e.discard();
            if (e instanceof HordeZombie z && z.getTarget() == null) z.setTarget(best);
        }
    }

    /** kind 0 = survive, 1 = one point, 2 = two points at once, 3 = guard somebody */
    private static boolean hold(MinecraftServer server, StoryData s, Step c, int kind, List<ServerPlayer> all, @Nullable StoryNpc ward) {
        ServerPlayer lead = all.get(0);
        ServerLevel l = lead.serverLevel();
        int need = Integer.parseInt(c.a[kind == 3 ? 1 : 0]) * 20 / fast;
        if (time == 0) {
            limit = 0;
            spawned = 0;
        }
        if ((kind == 1 || kind == 2) && spots.isEmpty()) {
            List<BlockPos> in = inside(l, s, lead);
            spots = new ArrayList<>(StoryMap.spread(in, kind, 14, l.random, p -> p.distSqr(lead.blockPosition()) > 16 && !l.getBlockState(p).is(net.minecraft.tags.BlockTags.CLIMBABLE)));
            while (spots.size() < kind) spots.add(lead.blockPosition().offset(spots.size() * 3, 0, 0));
            for (BlockPos p : spots) thing(l, p, new ItemStack(Items.LEVER));
        }
        boolean busy = true;
        if (kind == 1 || kind == 2) {
            marker = null;
            List<LivingEntity> able = new ArrayList<>(all);
            for (String h : HERO) if (live.get(h) != null) able.add(live.get(h));
            for (int i = 0; i < spots.size(); i++) {
                BlockPos p = spots.get(i);
                LivingEntity holder = null;
                for (LivingEntity e : able) if (e.level() == l && e.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5) < 3.2 * 3.2) holder = e;
                able.remove(holder);
                if (holder == null) {
                    busy = false;
                    if (marker == null || kind == 2 && able.isEmpty()) marker = Vec3.atCenterOf(p).add(0, 1.6, 0);
                }
                if (time % 6 == 0) for (int k = 0; k < 14; k++) {
                    double a = k * Math.PI / 7 + time * 0.03;
                    l.sendParticles(new DustParticleOptions(holder != null ? new org.joml.Vector3f(0.3F, 1F, 0.4F) : new org.joml.Vector3f(1F, 0.7F, 0.15F), 1.1F), p.getX() + 0.5 + Math.cos(a) * 2.6, p.getY() + 0.15, p.getZ() + 0.5 + Math.sin(a) * 2.6, 1, 0, 0, 0, 0);
                }
            }
            if (kind == 2) for (String h : HERO) { // a stand-in takes the switch the player is not at
                StoryNpc n = live.get(h);
                if (n == null) continue;
                BlockPos far = spots.get(0).distSqr(lead.blockPosition()) > spots.get(1).distSqr(lead.blockPosition()) ? spots.get(0) : spots.get(1);
                if (n.post == null) n.post = far;
                else for (BlockPos q : spots) if (!q.equals(n.post) && lead.distanceToSqr(Vec3.atCenterOf(n.post)) < 9) {
                    n.post = q;
                    break;
                }
            }
            if (kind == 2 && !busy && all.size() == 1 && time > 160) for (BlockPos q : spots) // alone: the companion always manages the other one
                if (lead.distanceToSqr(q.getX() + 0.5, q.getY(), q.getZ() + 0.5) < 3.2 * 3.2) busy = true;
            if (busy && time % 20 == 0) l.playSound(null, lead.blockPosition(), ModSounds.get("lure"), SoundSource.BLOCKS, 0.7F, 0.8F + limit / (float) need * 0.6F);
        }
        if (busy) limit++;
        progress = limit / (float) need;
        foes.removeIf(e -> !e.isAlive());
        String kinds = c.part(2);
        if (!kinds.isEmpty() && time >= spawned && foes.size() < 16 + s.tier * 3) {
            spawned = time + (kind == 2 ? 240 : 220);
            wave(server, s, kinds, 0.8 + 0.35 * (all.size() - 1), 12, ward);
        }
        if (time % 100 == 99) strays(false);
        return limit >= need;
    }

    static ItemEntity thing(ServerLevel l, BlockPos p, ItemStack s) {
        ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, s, 0, 0, 0);
        e.setNeverPickUp();
        e.setUnlimitedLifetime();
        e.setNoGravity(true);
        e.setInvulnerable(true);
        e.setGlowingTag(true);
        e.addTag(TAG);
        things.add(e);
        l.addFreshEntity(e);
        return e;
    }

    private static boolean find(StoryData s, Step c, boolean first, List<ServerPlayer> all) {
        goal = c.part(1);
        ServerPlayer lead = all.get(0);
        ServerLevel l = lead.serverLevel();
        int n = c.num(0, 3);
        Item what = item(c.arg(1, "medkit"));
        if (first) {
            List<BlockPos> at = StoryMap.spread(inside(l, s, lead), n, 9, l.random, p -> p.distSqr(lead.blockPosition()) > 25 && !l.getBlockState(p).is(net.minecraft.tags.BlockTags.CLIMBABLE));
            for (BlockPos p : at) thing(l, p, new ItemStack(what));
            limit = at.size();
        }
        ItemEntity best = null;
        double near = Double.MAX_VALUE;
        for (ItemEntity e : List.copyOf(things)) {
            if (e.isRemoved()) { // its chunk was unloaded
                things.remove(e);
                thing(l, e.blockPosition(), new ItemStack(what));
                continue;
            }
            if (time % 10 == 0) l.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 0.6, e.getZ(), 1, 0.1, 0.4, 0.1, 0.005);
            for (ServerPlayer p : all) {
                double d = p.level() == l ? p.distanceToSqr(e) : Double.MAX_VALUE;
                if (d < 3.4) {
                    e.discard();
                    things.remove(e);
                    p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
                    if (what != DeadHorizon.NOTE.get()) give(p, new ItemStack(what, 1));
                    break;
                }
                if (d < near) {
                    near = d;
                    best = e;
                }
            }
        }
        marker = best == null ? null : best.position().add(0, 1, 0);
        progress = limit == 0 ? 1 : 1 - things.size() / (float) limit;
        return things.isEmpty();
    }

    // ---------------------------------------------------------------- choices

    private static void sendChoice(MinecraftServer server, Step c) {
        List<String> who = new ArrayList<>();
        votes.forEach((u, v) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p != null) who.add(v + p.getGameProfile().getName());
        });
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, new Net.Choice(c.part(1), java.util.Arrays.asList(c.part).subList(2, c.part.length), who));
    }

    private static boolean choice(MinecraftServer server, StoryData s, Step c, boolean first, List<ServerPlayer> all) {
        if (first || time % 60 == 0) sendChoice(server, c);
        List<Integer> given = new ArrayList<>();
        for (ServerPlayer p : all) if (votes.containsKey(p.getUUID())) given.add(votes.get(p.getUUID()));
        boolean same = given.stream().distinct().count() <= 1;
        limit = given.size() >= all.size() && !same ? limit + 1 : 0;
        if (!forced && (given.size() < all.size() || !same && limit < 240)) return false;
        int pick = given.isEmpty() ? 0 : given.get(server.overworld().random.nextInt(given.size()));
        s.vars.put(c.arg(0, ""), String.valueOf(pick + 1));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.to(p, new Net.Choice("", List.of(), List.of()));
            if (!same) p.displayClientMessage(Component.translatable("msg.deadhorizon.story_fate", c.part(2 + pick)).withStyle(ChatFormatting.GOLD), false);
        }
        return true;
    }

    // ---------------------------------------------------------------- scenes

    /** Brings everybody together around the one who has something to say. */
    private static void gather(MinecraftServer server, StoryData s, String anchor, List<ServerPlayer> all) {
        LivingEntity a = anchor.isEmpty() ? all.get(0) : body(server, anchor);
        if (a == null) a = all.get(0);
        ServerLevel l = (ServerLevel) a.level();
        for (HordeZombie z : l.getEntitiesOfClass(HordeZombie.class, a.getBoundingBox().inflate(30, 12, 30), z -> !z.kind.boss())) z.discard();
        List<LivingEntity> people = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.isAlive() && !p.isSpectator()) people.add(p);
        for (StoryNpc n : live.values()) if (n.mode() == StoryNpc.FOLLOW) people.add(n);
        people.remove(a);
        BlockPos mid = a.blockPosition();
        List<BlockPos> at = StoryMap.spread(StoryMap.flood(l, mid, 6, 120), people.size(), 2, l.random, p -> p.distSqr(mid) >= 4 && p.distSqr(mid) <= 14 && Math.abs(p.getY() - mid.getY()) <= 1);
        Vec3 center = a.position();
        for (int i = 0; i < people.size(); i++) {
            LivingEntity e = people.get(i);
            Vec3 q = i < at.size() ? Vec3.atBottomCenterOf(at.get(i)) : center;
            float yaw = face(q, center);
            if (e instanceof ServerPlayer p) {
                Downed.clear(p);
                p.stopRiding();
                p.stopUsingItem();
                p.teleportTo(l, q.x, q.y + 0.02, q.z, yaw, 0F);
            } else e.moveTo(q.x, q.y, q.z, yaw, 0F);
            e.setYBodyRot(yaw);
            e.setYHeadRot(yaw);
        }
        if (!at.isEmpty()) {
            float yaw = face(center, Vec3.atBottomCenterOf(at.get(0)));
            if (a instanceof ServerPlayer p) {
                p.stopRiding();
                p.teleportTo(l, p.getX(), p.getY(), p.getZ(), yaw, 0F);
            }
            a.setYRot(yaw);
            a.setYBodyRot(yaw);
            a.setYHeadRot(yaw);
        }
        for (ServerPlayer p : all) p.heal(6F);
    }

    /** A slow close-up of whoever speaks, from the first side that is not inside a wall. */
    private static void shot(MinecraftServer server, LivingEntity e, int ticks) {
        Vec3 face = e.getEyePosition();
        float yaw = e.getYHeadRot();
        int side = ++angle % 2 == 0 ? 1 : -1;
        double reach = angle % 3 == 0 ? 3.4 : 2.3;
        Vec3 best = null;
        double far = 0;
        for (int turn : new int[]{28, -28, 55, -55, 85, -85, 125, -125, 5, 180}) {
            Vec3 dir = Vec3.directionFromRotation(-6, yaw + turn * side);
            Vec3 to = face.add(dir.scale(reach + 0.4));
            HitResult h = e.level().clip(new ClipContext(face, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
            double d = h.getType() == HitResult.Type.MISS ? reach : h.getLocation().distanceTo(face) - 0.4;
            if (d > far + 0.05) {
                far = d;
                best = face.add(dir.scale(d));
            }
            if (d >= reach - 0.01) break;
        }
        if (best == null) best = face.add(0, 0.3, 0);
        Vec3 drift = best.subtract(face).normalize().yRot((float) (Math.PI / 2 * side)).scale(0.35);
        Vec3 look = face.add(0, -0.12, 0);
        Net.Shot q = new Net.Shot(best, best.add(drift), look, look.add(drift.scale(0.3)), ticks, 0F);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == e.level()) Net.to(p, q);
    }

    /** Circles around a point. */
    private static void wide(MinecraftServer server, Vec3 c, double r, double up, int ticks, double turn) {
        Vec3 from = c.add(Math.sin(-turn / 2) * r, up - 3, Math.cos(-turn / 2) * r);
        Net.Shot q = new Net.Shot(from, from.add(0, 1, 0), c, c, ticks, (float) turn);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, q);
    }

    private static void rocket(ServerLevel l, Vec3 at, int a, int b) {
        ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag fw = s.getOrCreateTagElement("Fireworks"), ex = new CompoundTag();
        ex.putByte("Type", (byte) l.random.nextInt(3));
        ex.putIntArray("Colors", new int[]{a, b});
        ex.putBoolean("Flicker", true);
        ex.putBoolean("Trail", true);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        list.add(ex);
        fw.put("Explosions", list);
        fw.putByte("Flight", (byte) (1 + l.random.nextInt(2)));
        l.addFreshEntity(new FireworkRocketEntity(l, at.x, at.y, at.z, s));
    }

    // ---------------------------------------------------------------- the end

    private static void statue(MinecraftServer server, StoryData s) {
        if (s.site == null) return;
        ServerLevel o = server.overworld();
        StoryMap.load(o, s.site.box().inflatedBy(48));
        s.square = StoryMap.square(o, s.site.box());
        s.cast.put("statue0", new StoryData.Role(StoryNpc.STATUE, Level.OVERWORLD, s.square.offset(-1, 2, 0), 0F));
        s.cast.put("statue1", new StoryData.Role(StoryNpc.STATUE, Level.OVERWORLD, s.square.offset(1, 2, 0), 0F));
        BlockPos f = s.square.offset(0, 1, 2);
        StoryMap.plaque(o, f.offset(-2, 0, 0), "", "KIETVU", "Người giữ lời", "");
        StoryMap.plaque(o, f.offset(2, 0, 0), "", "DDBCD", "Người ở lại", "");
        StoryMap.plaque(o, f, "Tên khó đọc,", "nhưng cả", "thế giới", "đều nhớ.");
        StoryMap.plaque(o, f.offset(-1, 0, 0), "Tưởng nhớ", "Đại úy Sơn", "Bác sĩ Lan", "Kiên, 8 tuổi");
        StoryMap.plaque(o, f.offset(1, 0, 0), "Không quên", "1".equals(s.vars.get("save")) ? "Anh Tuấn" : "Chị Hạnh", "và những người", "chưa kịp về");
    }

    private static void credits(MinecraftServer server, StoryData s) {
        WorldData d = WorldData.get(server.overworld());
        List<String> l = new ArrayList<>(List.of("*DEAD HORIZON", "Nhịp Tim Cuối", "", "2".equals(s.vars.get("ending")) ? "Kết cục: Tro Tàn" : "3".equals(s.vars.get("ending")) ? "Kết cục: Người Canh Giữ Màn Đêm" : "Kết cục: Bình Minh", "", "*Hai người hùng", "kietvu", "ddbcd", ""));
        for (CompoundTag t : d.stats.values()) l.add(t.getString("name") + ": hạ " + t.getInt("kills") + " kẻ địch, cứu bạn " + t.getInt("revives") + " lần");
        l.addAll(List.of("", "*Còn sống", "Mai"));
        l.add("1".equals(s.vars.get("save")) ? "Hạnh" : "Tuấn");
        l.add("Quân");
        l.add("1".equals(s.vars.get("food")) ? "Ông cụ thợ khắc đá và bà" : "Ông cụ thợ khắc đá");
        if ("1".equals(s.vars.get("hac"))) l.add("Hắc, giờ gác cổng trại");
        l.add("1".equals(s.vars.get("khai")) ? "Khải, vẫn đang chuộc lỗi" : "Khải, một mình trong Hư Không");
        l.addAll(List.of("", "*Không bao giờ quên", "Đại úy Sơn, người thổi sáo miệng", "Bác sĩ Lan", "1".equals(s.vars.get("save")) ? "Tuấn" : "Hạnh", "Em gái của Quân", "Kiên, tám tuổi", "", "", "Cảm ơn hai bạn đã chơi."));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, new Net.Credits(l));
    }
}
