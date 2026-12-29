ok = joined("Tester"); print("joined", ok); time.sleep(18)
def hold(i): run(f"item replace entity Tester weapon.mainhand with {i}", 1.3)
def click_at(x, y): sh(f"xdotool mousemove {x} {y}"); time.sleep(.5)
def ground(x, z, c, up=""): return run(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run {c}", 1)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 0 170 0"): run(c, .1)
    time.sleep(6); run("fill -24 159 -40 24 159 24 smooth_stone"); run("fill -4 160 -8 4 165 -8 white_concrete"); run("tp Tester 0 160 0 180 0", 3)
    hold('deadhorizon:a5_sentinel{Ammo:99}'); sh("xdotool mousedown 1"); time.sleep(1); shot("hip"); sh("xdotool mousedown 3"); time.sleep(1); shot("aim"); sh("xdotool mouseup 1"); sh("xdotool mouseup 3"); time.sleep(1.5); shot("holes")
    # third person from the side: a look-alike holding the gun
    run("fill -4 160 -8 4 165 -8 air"); run('summon armor_stand -1 160 -3 {ShowArms:1b,Rotation:[90f,0f],HandItems:[{id:"deadhorizon:a5_sentinel",Count:1b},{}],Pose:{RightArm:[-90f,0f,0f]}}'); key("F5"); key("F5"); run("tp Tester 0 160 0 180 0", 1); shot("third"); key("F5")
    run("kill @e[type=armor_stand]"); run("gamemode survival Tester"); run("clear Tester")
    for i in ("generator", "lure", "hazmat_helmet", "fuel", "tesla_turret", "bicycle", "arc_rifle"): run(f"give Tester deadhorizon:{i}", .05)
    key("e")
    for k in range(7): click_at(498 + 36 * k, 502); shot("tip%d" % k) if k in (0, 2, 4, 6) else None
    key("Escape"); run("gamemode creative Tester")
    # flashlight in the dark
    run("clear Tester"); run("time set 18000"); run("fill -10 160 -14 10 167 6 stone hollow"); run("setblock 0 160 -10 deadhorizon:scrap_bench"); run("tp Tester 0 161 2 180 5", 2); shot("dark"); run("give Tester deadhorizon:flashlight"); key("h"); time.sleep(2); shot("light"); key("h"); run("fill -10 160 -14 10 167 6 air")
    # grenade, molotov on oil, smoke, bike
    run("time set 5000"); run("fill -5 160 -10 5 160 -8 deadhorizon:oil"); [run(f"summon deadhorizon:walker {x} 160 -9 {{NoAI:1b}}", .05) for x in (-4, -2, 0, 2, 4)]
    run("tp Tester 0 160 0 180 -5", 1); hold("deadhorizon:molotov 5"); click(3); time.sleep(1.5); shot("fire"); time.sleep(3); shot("fire2"); hold("deadhorizon:grenade 5"); click(3); time.sleep(2.4); shot("boom"); hold("deadhorizon:smoke_bomb 5"); click(3); time.sleep(2.5); shot("smoke"); run("deadhorizon stop")
    run("summon deadhorizon:bicycle 0 160 2 {Rotation:[180f,0f]}"); run("ride Tester mount @e[type=deadhorizon:bicycle,limit=1]", 1); run("data get entity Tester Pos"); sh("xdotool keydown w"); time.sleep(1.6); shot("bike"); sh("xdotool keyup w"); run("data get entity Tester Pos"); run("ride Tester dismount"); run("kill @e[type=deadhorizon:bicycle]")
    # ---- hiding far away behind a stone box must not save the core
    run("tp Tester 0 170 0 45 0", 2); run("fill -24 159 -40 24 170 24 air"); run("tp Tester 60 120 60", 5); ground(60, 60, "setblock ~ ~ ~ deadhorizon:core")
    for f in ("fill ~-1 ~ ~-1 ~1 ~2 ~1 stone keep",): run(f"execute positioned 60 0 60 positioned over motion_blocking_no_leaves run execute positioned ~ ~-1 ~ run {f}", .5)
    run("deadhorizon status"); run("gamemode spectator Tester"); run("deadhorizon wave 6", 1); run("tp Tester 900 150 900", 1)
    for k in range(9): time.sleep(14); run("deadhorizon status"); run("forge tps minecraft:overworld", .1) if k % 3 == 2 else None
    run("deadhorizon stop"); run("tp Tester 60 120 60", 6); ground(60, 60, "tp Tester ~-7 ~5 ~-7 facing ~7 ~ ~7"); time.sleep(3); shot("siege")
    run("deadhorizon corehp 1500"); run("deadhorizon corelevel 5"); run("deadhorizon boss 6", 30); shot("omega"); run("forge tps", .5); time.sleep(12); shot("omega2"); run("forge tps", .5); run("deadhorizon status"); run("deadhorizon stop", 1); run("deadhorizon corelevel 1")
    shot("snow0"); r = run("locate biome minecraft:snowy_taiga"); m = re.search(r"\[(-?\d+), [-\d]+, (-?\d+)\]", r)
    if m: run(f"tp Tester {m[1]} 150 {m[2]}", 14); ground(int(m[1]), int(m[2]), "tp Tester ~ ~12 ~ 45 15"); time.sleep(5); shot("snow")
    run("gamemode creative Tester"); ground(56, 60, "tp Tester ~ ~ ~ -90 10"); run("time set 1000"); run("save-all flush", 4)
    sh("rm -rf /tmp/w && cp -r run/world /tmp/w && rm -rf /tmp/w/playerdata /tmp/w/session.lock")
    # ---- two players
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); b = joined("Buddy", 240); print("buddy", b); time.sleep(12)
    if b:
        run("gamemode survival Tester"); run("gamemode survival Buddy"); run("clear Tester"); run("clear Buddy"); run("tp Buddy 60 180 40"); run("fill 50 178 30 70 178 50 stone"); run("tp Buddy 60.5 179 40.5 0 25"); run("tp Tester 60.5 179 42.5 180 0", 2); shot("coop")
        run("damage Tester 100 minecraft:generic", 2); shot("downed"); run("data get entity Tester Health"); W = sh("xdotool search --name Minecraft").split(); sh("xdotool keydown shift"); time.sleep(6.5); sh("xdotool keyup shift"); shot("revived"); run("data get entity Tester Health")
        run("effect give Tester resistance 999 4"); run("effect give Buddy resistance 999 4")
    run("deadhorizon wave 4", 1); run("deadhorizon corehp 1"); 
    for k in range(9): time.sleep(11); r = run("deadhorizon status"); shot("critical") if "critical 0" not in r and "over false" in r else None
    shot("lose"); run("data get entity Tester playerGameType"); run("data get entity Buddy playerGameType")
