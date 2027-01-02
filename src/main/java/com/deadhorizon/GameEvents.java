package com.deadhorizon;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = DeadHorizon.ID)
public final class GameEvents {
    private GameEvents() {}

    @SubscribeEvent
    public static void levelTick(TickEvent.LevelTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel s && DeadHorizon.isOverworld(s)) WaveManager.tick(s);
        if (e.phase == TickEvent.Phase.END && e.level instanceof ServerLevel s) {
            Zones.tick(s);
            Blueprints.tick(s);
            Undercity.tick(s);
            Lairs.tick(s);
            Heist.tick(s);
            Loot9.tick(s);
            Devices.tick(s);
        }
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        GunItem.tickReload(p);
        Tools.tick(p);
        Sets.tick(p);
        Loot9.player(p);
        if (p.tickCount % 40 == 21) Undercity.enter(p);
        Downed.tick(p);
        if (p.tickCount % 20 == 7) Net.syncStorage(p);
        if (p.tickCount % 60 == 11) Pois.scan(p);
        if (p.tickCount % 20 == 0) Infection.tick(p);
        if (p.tickCount % 10 == 0) Net.sendState(p);
        if (p.tickCount % 40 == 5) Net.sendCore(p);
    }

    /** Only the first two players ever seen may join a world. */
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        WorldData d = WorldData.get(p.serverLevel());
        UUID id = p.getUUID();
        if (!d.players.contains(id)) {
            if (d.players.size() >= Config.MAX_PLAYERS.get()) {
                p.connection.disconnect(Component.translatable("msg.deadhorizon.full"));
                return;
            }
            d.players.add(id);
            d.setDirty();
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.welcome"));
        }
        Net.forget(p);
        Net.sendPois(p, d, "");
        d.stat(p, "logins", 1);
        if (d.over) {
            Endgame.freeze(p);
            return;
        }
        if (d.story.mode == 0) {
            Story.askMode(p);
            return;
        }
        if (d.story.mode == 2) Story.join(p);
        else outfit(p);
    }

    /** The core and the kit for those who defend a base. */
    static void outfit(ServerPlayer p) {
        WorldData d = WorldData.get(p.serverLevel());
        UUID id = p.getUUID();
        if (Config.STARTER_KIT.get() && !d.coreGiven && d.core == null) { // the first player carries the only core
            d.coreGiven = true;
            give(p, DeadHorizon.CORE.get(), 1);
        }
        if (Config.STARTER_KIT.get() && !d.kits.contains(id)) {
            d.kits.add(id);
            d.setDirty();
            starter(p);
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.kit"));
        } else if (Config.STARTER_KIT.get() && d.stats.get(id).getInt("ammo128") == 0) { // worlds started with the smaller kit
            d.stat(p, "ammo128", 1);
            give(p, DeadHorizon.AMMO_9MM.get(), 64);
            give(p, DeadHorizon.AMMO_9MM.get(), 19);
            p.sendSystemMessage(Component.translatable("msg.deadhorizon.kit_more"));
        }
    }

    @SubscribeEvent
    public static void sleep(PlayerSleepInBedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        WorldData d = WorldData.get(p.serverLevel());
        if (d.core != null && (d.state != WaveManager.State.IDLE || WaveManager.waveDue(d, WaveManager.day(p.serverLevel())))) {
            e.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
            p.displayClientMessage(Component.translatable("msg.deadhorizon.no_sleep"), true);
        }
    }

    /** Natural monsters stay out of the base. */
    @SubscribeEvent
    public static void naturalSpawn(MobSpawnEvent.PositionCheck e) {
        if (e.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL || !(e.getEntity() instanceof Monster)) return;
        ServerLevel level = e.getLevel().getLevel();
        if (!DeadHorizon.isOverworld(level)) return;
        WorldData d = WorldData.get(level);
        if (d.story.healed && level.random.nextInt(5) != 0 || Story.locked) e.setResult(Event.Result.DENY);
        if (d.core == null) return;
        double r = CoreBlock.radius(d.coreLevel);
        double dx = e.getX() - d.core.getX(), dz = e.getZ() - d.core.getZ();
        if (dx * dx + dz * dz < r * r) e.setResult(Event.Result.DENY);
    }

    /** A player who turned leaves a zombie that carries everything they had. */
    @SubscribeEvent
    public static void drops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Infection.consumeTurned(p)) return;
        ServerLevel level = p.serverLevel();
        HordeZombie z = WaveManager.spawn(level, ZombieType.WALKER, p.blockPosition(), 2, false);
        if (z == null) return;
        ListTag list = new ListTag();
        for (ItemEntity i : e.getDrops()) list.add(i.getItem().save(new CompoundTag()));
        z.setStash(list);
        z.setCustomName(Component.translatable("msg.deadhorizon.survivor", p.getGameProfile().getName()));
        z.setCustomNameVisible(true);
        e.getDrops().clear();
        e.setCanceled(true);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOW)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.getPersistentData().getBoolean("dhTurned")) return;
        boolean certain = e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY); // the void and /kill
        if (!certain && Downed.tryDown(p)) e.setCanceled(true);
        else {
            Downed.clear(p);
            WorldData.get(p.serverLevel()).stat(p, "deaths", 1);
        }
    }

    /** Without a bed, players come back next to the core. */
    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isEndConquered()) return;
        WorldData d = WorldData.get(p.serverLevel());
        if (d.over) Endgame.freeze(p);
        else if (d.story.mode == 2 && !d.story.done) Story.toSave(p);
        else if (d.core != null && p.getRespawnPosition() == null) {
            ServerLevel home = p.server.overworld();
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                net.minecraft.core.BlockPos at = d.core.relative(dir, 2);
                for (int dy = 2; dy >= -2; dy--) {
                    net.minecraft.core.BlockPos q = at.above(dy);
                    if (home.getBlockState(q).getCollisionShape(home, q).isEmpty() && home.getBlockState(q.above()).getCollisionShape(home, q.above()).isEmpty() && !home.getBlockState(q.below()).getCollisionShape(home, q.below()).isEmpty()) {
                        p.teleportTo(home, q.getX() + 0.5, q.getY(), q.getZ() + 0.5, p.getYRot(), 0F);
                        return;
                    }
                }
            }
        }
    }

    /** Points the way to the throne of the world one just stepped into. */
    @SubscribeEvent
    public static void travel(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        boolean nether = e.getTo() == net.minecraft.world.level.Level.NETHER, end = e.getTo() == net.minecraft.world.level.Level.END;
        Net.to(p, new Net.Way(0, 0, ""));
        if (Story.on(p.server) && !Story.data(p.server).done) return;
        if (nether || end) Relics.guide(p, nether ? "ash_throne" : "void_throne");
    }

    @SubscribeEvent
    public static void openChest(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || Downed.is(p) || p.isShiftKeyDown()) return;
        if (!LootShare.open(p, e.getPos())) return;
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void broke(net.minecraftforge.event.level.BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel s) LootShare.broken(s, e.getPos());
    }

    /** A gas mask stops poison and the last boss's roar. */
    @SubscribeEvent
    public static void gas(net.minecraftforge.event.entity.living.MobEffectEvent.Applicable e) {
        var kind = e.getEffectInstance().getEffect();
        if (e.getEntity() instanceof Player p && kind == net.minecraft.world.effect.MobEffects.POISON && GearItems.filtered(p)) e.setResult(Event.Result.DENY);
    }

    /** A downed player cannot be finished off, only bleed out. */
    @SubscribeEvent
    public static void attacked(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (Story.locked && e.getEntity() instanceof ServerPlayer && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
        if (e.getEntity() instanceof ServerPlayer p && Downed.is(p) && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setCanceled(true);
        if (e.getSource().getEntity() instanceof ServerPlayer a && Downed.is(a)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void target(net.minecraftforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer q && e.getEntity() instanceof HordeZombie z && z.getLastHurtByMob() != q && Story.data(q.server).done && "3".equals(Story.data(q.server).vars.get("ending"))) e.setCanceled(true); // the watchers of the night
        if (e.getNewTarget() instanceof ServerPlayer p && (Downed.is(p) || Zones.smoked(p) || Story.locked)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void interact(net.minecraftforge.event.entity.player.PlayerInteractEvent e) {
        if (e.isCancelable() && e.getEntity() instanceof ServerPlayer p && Downed.is(p)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Downed.is(p)) Downed.clear(p);
    }

    /** Enemies and pickups of an unfinished scene are made again, not loaded. */
    @SubscribeEvent
    public static void loaded(net.minecraftforge.event.entity.EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && e.loadedFromDisk() && Story.stale(e.getEntity())) e.setCanceled(true);
    }

    /** Whatever is still being built is finished before the world is saved. */
    @SubscribeEvent
    public static void stopping(net.minecraftforge.event.server.ServerStoppingEvent e) {
        Blueprints.finish(e.getServer());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        Airdrop.reset();
        Story.reset();
        Zones.clear();
        Relics.Vault.reset();
        Strongbox.reset();
        Grinder.reset();
        BloodTable.reset();
        Undercity.reset();
        Lairs.reset();
        Sorter.reset();
        Supply.reset();
        Devices.reset();
        Heist.reset();
        Loot9.reset();
        FleshBlock.count = 0;
        Golden.reset();
        Special.clear();
        Tools.clear();
        Power.reset();
        GunItem.clearState();
        WaveManager.alive = 0;
    }

    // ---------------------------------------------------------------- commands

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("deadhorizon").requires(s -> s.hasPermission(2))
                .then(Commands.literal("wave").executes(c -> wave(c.getSource(), WaveManager.day(c.getSource().getLevel()), false))
                        .then(Commands.argument("night", IntegerArgumentType.integer(1, 999)).executes(c -> wave(c.getSource(), IntegerArgumentType.getInteger(c, "night"), false))))
                .then(Commands.literal("make").then(Commands.argument("item", StringArgumentType.word()).executes(c -> BenchRecipes.make(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "item")) ? 1 : 0)))
                .then(Commands.literal("deep").executes(c -> {
                    ServerPlayer p = c.getSource().getEntity() instanceof ServerPlayer x ? x : c.getSource().getServer().getPlayerList().getPlayers().get(0);
                    c.getSource().sendSuccess(() -> Component.literal(Undercity.describe(p)), false);
                    return 1;
                }))
                .then(Commands.literal("radio").executes(c -> {
                    ServerLevel l = c.getSource().getServer().overworld();
                    return Radio.arrive(l, WorldData.get(l)) ? 1 : 0;
                }))
                .then(Commands.literal("people").executes(c -> {
                    StringBuilder b = new StringBuilder();
                    for (net.minecraft.world.entity.Entity x : c.getSource().getServer().overworld().getAllEntities()) if (x instanceof Survivor s) b.append(s.describe());
                    c.getSource().sendSuccess(() -> Component.literal(b.toString()), false);
                    return 1;
                }))
                .then(Commands.literal("rush").executes(c -> {
                    for (net.minecraft.world.entity.Entity x : c.getSource().getServer().overworld().getAllEntities()) if (x instanceof Survivor s) s.rush();
                    return 1;
                }))
                .then(Commands.literal("core").executes(c -> {
                    WorldData d = WorldData.get(c.getSource().getLevel());
                    int stored = 0;
                    for (int i = 0; i < d.storage.getContainerSize(); i++) stored += d.storage.getItem(i).getCount();
                    String s = "rounds " + d.trialRounds + " leader " + d.trialLeader + " deep " + d.trialDeep + " powers " + java.util.Arrays.toString(d.powers) + " sewn " + d.sewn + " ramp " + d.ramp + " omen " + WaveManager.omenNow(c.getSource().getServer().overworld(), d) + " weak " + d.weak + " picks " + CoreLife.picks(d) + " lairs " + d.lairs + " best " + d.bestNight + " legacy " + d.legacy + " radio " + d.radioDay + "/" + d.radioTimer + " bots " + d.bots.size() + " stored " + stored + " players " + d.players.size() + " kits " + d.kits.size() + " pois " + d.pois.size();
                    c.getSource().sendSuccess(() -> Component.literal(s), false);
                    return 1;
                }))
                .then(Commands.literal("round").then(Commands.argument("n", IntegerArgumentType.integer(2, 99)).executes(c -> {
                    WaveManager.skip(c.getSource().getServer().overworld(), IntegerArgumentType.getInteger(c, "n"));
                    return 1;
                })))
                .then(Commands.literal("heist").executes(c -> {
                    ServerPlayer p = c.getSource().getEntity() instanceof ServerPlayer x ? x : c.getSource().getServer().getPlayerList().getPlayers().get(0);
                    c.getSource().sendSuccess(() -> Component.literal(Heist.describe(p)), false);
                    return 1;
                }))
                .then(Commands.literal("lair").then(Commands.argument("what", StringArgumentType.word()).executes(c -> {
                    String s = Lairs.describe(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"));
                    c.getSource().sendSuccess(() -> Component.literal(s), false);
                    return 1;
                })))
                .then(Commands.literal("golden").executes(c -> Golden.appear(c.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("sew").then(Commands.argument("kind", StringArgumentType.word()).executes(c -> { // joins the nearest zombie with another kind
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    HordeZombie z = p.level().getNearestEntity(HordeZombie.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight(), p, p.getX(), p.getY(), p.getZ(), p.getBoundingBox().inflate(40));
                    if (z == null) return 0;
                    z.sew(ZombieType.valueOf(StringArgumentType.getString(c, "kind").toUpperCase(java.util.Locale.ROOT)));
                    return 1;
                })))
                .then(Commands.literal("night").executes(c -> {
                            ServerLevel l = c.getSource().getServer().overworld();
                            WaveManager.cancel(l);
                            WaveManager.night(l, WaveManager.day(l));
                            WorldData.get(l).timer = 60;
                            return 1;
                        }))
                .then(Commands.literal("boss").executes(c -> wave(c.getSource(), 7, true))
                        .then(Commands.argument("number", IntegerArgumentType.integer(1, 6)).executes(c -> bossWave(c.getSource(), IntegerArgumentType.getInteger(c, "number")))))
                .then(Commands.literal("difficulty").then(Commands.argument("level", IntegerArgumentType.integer(0, 2)).executes(c -> {
                    WorldData d = WorldData.get(c.getSource().getLevel());
                    d.difficulty = IntegerArgumentType.getInteger(c, "level");
                    d.setDirty();
                    return 1;
                })))
                .then(Commands.literal("legend").then(Commands.argument("n", IntegerArgumentType.integer(1, 9)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getInventory().add(Arms.Legend.values()[IntegerArgumentType.getInteger(c, "n") - 1].create());
                    return 1;
                })))
                .then(Commands.literal("corehp").then(Commands.argument("hp", IntegerArgumentType.integer(1, 20000)).executes(c -> {
                    WorldData d = WorldData.get(c.getSource().getLevel());
                    d.coreHp = Math.min(CoreBlock.hp(d.coreLevel), IntegerArgumentType.getInteger(c, "hp"));
                    d.setDirty();
                    return 1;
                })))
                .then(Commands.literal("story")
                        .then(Commands.literal("status").executes(c -> {
                            c.getSource().sendSuccess(() -> Component.literal(Story.status(c.getSource().getServer())), false);
                            return 1;
                        }))
                        .then(Commands.literal("vote").then(Commands.argument("n", IntegerArgumentType.integer(0, 2)).executes(c -> {
                            Story.vote(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "n"));
                            return 1;
                        })))
                        .then(Commands.literal("fast").then(Commands.argument("n", IntegerArgumentType.integer(1, 20)).executes(c -> {
                            Story.fast = IntegerArgumentType.getInteger(c, "n");
                            return 1;
                        })))
                        .then(Commands.literal("skip").executes(c -> {
                            Story.skip(c.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("classic").executes(c -> {
                            Story.choose(c.getSource().getPlayerOrException(), 1);
                            return 1;
                        }))
                        .then(Commands.literal("chapter").then(Commands.argument("n", IntegerArgumentType.integer(1, 15)).executes(c -> Story.jump(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "n")) ? 1 : 0))))
                .then(Commands.literal("stop").executes(c -> stop(c.getSource())))
                .then(Commands.literal("status").executes(c -> {
                    ServerLevel l = c.getSource().getServer().overworld();
                    WorldData d = WorldData.get(l);
                    String text = "day " + WaveManager.day(l) + ", state " + d.state + ", round " + d.round + ", waiting " + d.toSpawn + ", alive " + WaveManager.alive
                            + ", core level " + d.coreLevel + " hp " + d.coreHp + ", next wave night " + WaveManager.nextWave(l, d) + ", bosses " + d.bosses + ", won " + d.won + ", over " + d.over + ", critical " + d.critical + ", power " + Power.made + "/" + d.load;
                    c.getSource().sendSuccess(() -> Component.literal(text), false);
                    return 1;
                }))
                .then(Commands.literal("airdrop").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return Airdrop.launch(p.serverLevel(), WorldData.get(p.serverLevel()), p) ? 1 : 0;
                }))
                .then(Commands.literal("infect").executes(c -> {
                    Infection.infect(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("kit").executes(c -> kit(c.getSource().getPlayerOrException())))
                .then(Commands.literal("corelevel").then(Commands.argument("level", IntegerArgumentType.integer(1, 10)).executes(c -> {
                    WorldData d = WorldData.get(c.getSource().getLevel());
                    d.coreLevel = IntegerArgumentType.getInteger(c, "level");
                    d.coreHp = CoreBlock.hp(d.coreLevel);
                    d.setDirty();
                    return 1;
                })))
                .then(Commands.literal("removeplayer").then(Commands.argument("name", StringArgumentType.word()).executes(c -> removePlayer(c.getSource(), StringArgumentType.getString(c, "name"))))));
    }

    private static int wave(CommandSourceStack s, int night, boolean boss) {
        ServerLevel level = s.getServer().overworld();
        if (WorldData.get(level).core == null) {
            s.sendFailure(Component.translatable("msg.deadhorizon.no_core"));
            return 0;
        }
        WaveManager.cancel(level);
        WaveManager.start(level, night, boss ? 0.6 : 1.0, boss ? ZombieType.BUTCHER : null);
        WorldData.get(level).timer = 100;
        return 1;
    }

    private static int bossWave(CommandSourceStack s, int number) {
        ServerLevel level = s.getServer().overworld();
        WorldData d = WorldData.get(level);
        if (d.core == null) return 0;
        WaveManager.cancel(level);
        WaveManager.start(level, number * 7, 0.4, ZombieType.values()[ZombieType.BUTCHER.ordinal() + number - 1]);
        d.timer = 100;
        return 1;
    }

    private static int stop(CommandSourceStack s) {
        ServerLevel level = s.getServer().overworld();
        WaveManager.cancel(level);
        List<HordeZombie> found = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity x : level.getAllEntities()) if (x instanceof HordeZombie z) found.add(z);
        found.forEach(HordeZombie::discard);
        return found.size();
    }

    /** Just enough to stay alive until the first loot run. */
    private static void starter(ServerPlayer p) {
        ItemStack gun = new ItemStack(DeadHorizon.GUNS.get(GunType.P9).get());
        GunItem.setAmmo(gun, GunType.P9.magazine);
        if (!p.getInventory().add(gun)) p.drop(gun, false);
        give(p, Items.WOODEN_AXE, 1);
        give(p, Items.WOODEN_PICKAXE, 1);
        give(p, DeadHorizon.AMMO_9MM.get(), 64);
        give(p, DeadHorizon.AMMO_9MM.get(), 64);
        WorldData.get(p.serverLevel()).stat(p, "ammo128", 1);
        give(p, DeadHorizon.SENTRY.get(), 1);
        give(p, DeadHorizon.AMMO_556.get(), 60);
    }

    /** Everything needed to try the mod out, from /deadhorizon kit. */
    private static int kit(ServerPlayer p) {
        give(p, DeadHorizon.CORE.get(), 1);
        give(p, DeadHorizon.GUN_BENCH.get(), 1);
        give(p, DeadHorizon.SCRAP_BENCH.get(), 1);
        give(p, DeadHorizon.MED_BENCH.get(), 1);
        give(p, DeadHorizon.WALLS[0].get(), 64);
        give(p, DeadHorizon.SENTRY.get(), 2);
        give(p, DeadHorizon.WRENCH.get(), 1);
        for (GunType g : new GunType[]{GunType.A5, GunType.PUMP, GunType.LR7}) {
            ItemStack gun = new ItemStack(DeadHorizon.GUNS.get(g).get());
            GunItem.setAmmo(gun, g.magazine);
            if (!p.getInventory().add(gun)) p.drop(gun, false);
        }
        give(p, DeadHorizon.AMMO_556.get(), 64);
        give(p, DeadHorizon.AMMO_556.get(), 64);
        give(p, DeadHorizon.AMMO_556.get(), 64);
        give(p, DeadHorizon.AMMO_12GA.get(), 64);
        give(p, DeadHorizon.AMMO_762.get(), 64);
        give(p, DeadHorizon.MEDKIT.get(), 4);
        give(p, DeadHorizon.SERUM.get(), 2);
        give(p, Items.COOKED_BEEF, 32);
        return 1;
    }

    private static void give(ServerPlayer p, ItemLike item, int count) {
        ItemStack s = new ItemStack(item, count);
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private static int removePlayer(CommandSourceStack s, String name) {
        WorldData d = WorldData.get(s.getLevel());
        var profile = s.getServer().getProfileCache() == null ? java.util.Optional.<com.mojang.authlib.GameProfile>empty() : s.getServer().getProfileCache().get(name);
        boolean removed = profile.isPresent() && d.players.remove(profile.get().getId());
        if (removed) {
            d.setDirty();
            s.sendSuccess(() -> Component.translatable("msg.deadhorizon.removed", name), true);
        } else s.sendFailure(Component.translatable("msg.deadhorizon.not_found", name));
        return removed ? 1 : 0;
    }
}
