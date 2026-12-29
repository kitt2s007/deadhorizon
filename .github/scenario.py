ok = joined("Tester"); print("joined", ok)
time.sleep(18); shot("start")
def give(i, n=1): run(f"give Tester deadhorizon:{i} {n}", .05)
def hold(i): run(f"item replace entity Tester weapon.mainhand with {i}", 1.3)
if ok:
    run("data get entity Tester Inventory"); run("deadhorizon status")
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 0 170 0"): run(c, .1)
    time.sleep(6); run("fill -24 159 -40 24 159 24 smooth_stone"); run("fill -24 159 -70 24 159 -41 smooth_stone"); run("tp Tester 0 160 0 180 0", 3)
    # ---- guns: hands, aim, holes
    run("fill -4 160 -8 4 165 -8 white_concrete")
    for i, (g, sk) in enumerate((("p9_ranger", ""), ("a5_sentinel", ""), ("lr7_longshot", "dragon"), ("salamander", ""), ("gl6_thumper", ""), ("arc_rifle", ""), ("vulcan", "frost"), ("pump_12", "neon"))):
        hold(f'deadhorizon:{g}{{Ammo:99,Skin:"{sk}"}}'); shot("gun%d" % i)
        if i in (0, 1, 5, 7):
            sh("xdotool mousedown 3"); time.sleep(1.2); shot("aim%d" % i); sh("xdotool mousedown 1"); time.sleep(.7); shot("fire%d" % i); sh("xdotool mouseup 1"); sh("xdotool mouseup 3"); time.sleep(.5)
        if i in (1, 3): sh("xdotool mousedown 1"); time.sleep(.7); shot("hip%d" % i); sh("xdotool mouseup 1")
        run("tp Tester 0 160 0 180 0", .3)
    run("gamemode survival Tester"); run("effect give Tester resistance 9999 4"); run("give Tester deadhorizon:ammo_556 64"); hold("deadhorizon:a5_sentinel{Ammo:2}"); key("r"); time.sleep(.5); shot("reload"); run("gamemode creative Tester")
    hold('deadhorizon:a5_sentinel{Ammo:9}'); run("fill -4 160 -8 4 165 -8 air")
    for s, p in (("head", "military_helmet"), ("chest", "military_chestplate"), ("legs", "military_leggings"), ("feet", "military_boots")): run(f"item replace entity Tester armor.{s} with deadhorizon:{p}", .05)
    key("F5"); key("F5"); time.sleep(1); shot("third"); key("F5")
    # ---- line-ups
    zs = "walker walker walker runner runner runner swarmer armored armored".split()
    for i, z in enumerate(zs): run(f"summon deadhorizon:{z} {-10+i*2.4} 160 -7 {{NoAI:1b,Rotation:[0f,0f]}}", .05)
    run("tp Tester 0 160 -1 180 5", 2); shot("zed"); hold("deadhorizon:a5_sentinel{Ammo:30}")
    run("tp Tester -2.8 160 -2 180 8", .5); sh("xdotool mousedown 1"); time.sleep(1.2); sh("xdotool mouseup 1"); shot("blood"); run("kill @e[type=deadhorizon:runner]", .9); shot("bodies"); run("deadhorizon stop", 1)
    for i, z in enumerate(("butcher", "broodmother", "siren", "patient_zero")): run(f"summon deadhorizon:{z} {-6+i*4} 160 -9 {{NoAI:1b,Rotation:[0f,0f]}}", .05)
    run("tp Tester 0 160 -1 180 -5", 2); hold("air"); shot("boss1"); run("deadhorizon stop", 1)
    run("summon deadhorizon:colossus -9 160 -20 {NoAI:1b}", .1); run("summon deadhorizon:omega 6 160 -28 {NoAI:1b}", .1); run("tp Tester 0 160 2 180 -12", 3); shot("boss2"); run("deadhorizon stop", 1)
    # ---- blocks
    for x, b in enumerate("sentry{Ammo:300} flame_turret{Ammo:300} tesla_turret generator{Fuel:4000} lure spotlight mine pit_cover oil electric_fence saw_trap".split()): run(f"setblock {-7+x*1} 160 -5 deadhorizon:{b}", .05)
    run("setblock 5 160 -4 deadhorizon:steel_door[half=lower]"); run("setblock 5 161 -4 deadhorizon:steel_door[half=upper]"); run("setblock 0 160 -3 deadhorizon:core")
    run("summon deadhorizon:bicycle -4 160 -2.5 {Rotation:[60f,0f]}"); run("time set 14000"); run("effect give Tester night_vision 9999 0 true"); run("tp Tester 0 160 0 180 22", 4); shot("blocks"); run("deadhorizon status"); run("data get block -4 160 -5")
    run("time set 5000"); hold("minecraft:stick"); run("tp Tester 0.5 160 -0.7 180 38", 1); click(3); time.sleep(1.5); shot("core"); key("Escape")
    key("o"); time.sleep(1); shot("options"); key("Escape"); key("m"); time.sleep(2); shot("map"); key("m"); key("v"); time.sleep(.6); shot("ping")
    run("setblock -3 160 -1 deadhorizon:scrap_bench"); run("tp Tester -2.5 160 0.8 180 50", 1); click(3); time.sleep(1.2); shot("bench"); key("Escape")
    # ---- tooltips
    for i in ("generator", "lure", "hazmat_helmet", "fuel", "tesla_turret"): give(i)
    run("gamemode survival Tester"); key("e"); 
    for k, x in enumerate((541, 577, 613)): sh(f"xdotool mousemove {x} 480"); time.sleep(.5); shot("tip%d" % k)
    key("Escape")
    # ---- a loot chest
    run('setblock 0 160 2 chest{LootTable:"deadhorizon:chests/military"}'); run("tp Tester 0.5 160 4.6 180 35", 1); hold("minecraft:stick"); click(3); time.sleep(1.2); shot("chest"); key("Escape"); run("data get block 0 160 2"); run("gamemode creative Tester")
    # ---- traps and turrets at work
    run("fill -24 160 -40 24 166 24 air"); run("setblock 0 160 0 deadhorizon:core"); run("deadhorizon corelevel 3")
    run("setblock -3 160 -4 deadhorizon:tesla_turret"); run("setblock 3 160 -4 deadhorizon:flame_turret{Ammo:400}"); run("setblock 0 160 3 deadhorizon:generator{Fuel:4000}"); run("setblock 5 160 2 deadhorizon:sentry{Ammo:300}"); run("time set 14000")
    run("fill -5 160 -12 5 160 -12 deadhorizon:oil"); run("fill -5 160 -9 5 160 -9 deadhorizon:electric_fence"); run("setblock 0 160 -15 deadhorizon:mine")
    run("tp Tester 0 163 6 180 20", 3)
    for i in range(14): run(f"summon deadhorizon:{'walker' if i%2 else 'runner'} {-6+i} 160 -20 {{DhWave:1b,DhTier:2,PersistenceRequired:1b}}", .02)
    for k in range(4): time.sleep(2.5); shot("traps%d" % k)
    run("deadhorizon status"); run("deadhorizon stop")
    # ---- a real wave on natural ground, then bosses
    run("fill -24 159 -70 24 166 24 air"); run("setblock 0 160 0 air"); run("deadhorizon corelevel 1")
    run("execute positioned 40 0 40 positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~ 45 10", 4); run("execute positioned 44 0 44 positioned over motion_blocking_no_leaves run setblock ~ ~ ~ deadhorizon:core", 1); run("deadhorizon status")
    run("gamemode spectator Tester"); run("execute positioned 44 0 44 positioned over motion_blocking_no_leaves run tp Tester ~-9 ~7 ~-9 facing ~ ~ ~", 2)
    run("time set 13500", 1)
    for k in range(3): time.sleep(16); run("deadhorizon status"); shot("wave%d" % k)
    for b in (5, 6):
        run("deadhorizon stop"); run("deadhorizon corelevel 5"); run(f"deadhorizon boss {b}", 34 if b == 6 else 20); shot("fight%d" % b); time.sleep(16); shot("fight%db" % b); run("deadhorizon status")
    run("deadhorizon stop"); run("deadhorizon boss 6", 16); run("execute as @e[type=deadhorizon:omega] at @s run tp Tester ~-26 ~8 ~-26 facing ~ ~6 ~", 2); shot("omega")
    run("damage @e[type=deadhorizon:omega,limit=1] 999999 minecraft:out_of_world", 6); shot("win"); run("deadhorizon status"); key("Escape")
    # ---- second player, revive, then the end
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); b = joined("Buddy", 240); print("buddy", b); time.sleep(12)
    if b:
        run("time set 5000"); run("gamemode survival Tester"); run("gamemode survival Buddy"); run("effect clear Tester"); run("clear Tester"); run("clear Buddy"); run("execute positioned 40 0 40 positioned over motion_blocking_no_leaves run tp Buddy ~ ~ ~", 1); run("execute at Buddy run tp Tester ~2 ~ ~ facing entity Buddy", 1)
        W = sh("xdotool search --name Minecraft").split(); print("windows", W)
        shot("coop"); run("damage Tester 100 minecraft:generic", 2); shot("downed"); run("data get entity Tester Health"); run("data get entity Tester Pos")
    run("deadhorizon wave 3", 1); run("deadhorizon corehp 1"); run("setblock 0 0 0 stone"); time.sleep(75); run("deadhorizon status"); shot("critical"); time.sleep(34); run("deadhorizon status"); shot("lose")
    run("data get entity Tester playerGameType")
