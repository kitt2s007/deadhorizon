ok = joined("Tester"); print("joined", ok); time.sleep(18)
def hold(i): run(f"item replace entity Tester weapon.mainhand with {i}", 1.3)
def ground(x, z, c): return run(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run {c}", 1)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 1000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 60 120 60"): run(c, .1)
    time.sleep(6); run("save-all flush", 4); sh("rm -rf /tmp/w && cp -r run/world /tmp/w && rm -rf /tmp/w/playerdata /tmp/w/session.lock")
    run("fill 45 150 45 75 150 75 smooth_stone"); run("tp Tester 60 151 60 180 0", 2); run('summon armor_stand 60 151 57 {ShowArms:1b,Rotation:[90f,0f],HandItems:[{id:"deadhorizon:a5_sentinel",Count:1b},{}],Pose:{RightArm:[-90f,0f,0f]}}', 1); hold("air"); shot("stand"); run("kill @e[type=armor_stand]")
    run("fill 45 150 45 75 150 75 air")
    # snow
    r = run("locate biome minecraft:snowy_taiga"); m = re.search(r"\[(-?\d+), [-\d]+, (-?\d+)\]", r); run("gamemode spectator Tester")
    if m:
        run(f"tp Tester {m[1]} 150 {m[2]}", 14); ground(int(m[1]), int(m[2]), "tp Tester ~ ~12 ~ 45 15"); time.sleep(5); shot("snow")
    # save the core with a wrench
    run("tp Tester 60 120 60", 8); ground(60, 60, "setblock ~ ~ ~ deadhorizon:core"); run("gamemode survival Tester"); ground(60, 62, "fill ~ ~ ~-1 ~ ~3 ~ air"); ground(60, 62, "tp Tester ~ ~ ~ 180 45"); run("clear Tester")
    hold("deadhorizon:wrench"); run("give Tester deadhorizon:scrap 40"); run("effect give Tester resistance 9999 4"); run("effect give Tester night_vision 9999 0 true"); run("time set 14000"); run("deadhorizon corehp 1"); run("deadhorizon wave 7", 40)
    for k in range(6):
        r = run("deadhorizon status", 5)
        if "critical 0" not in r: break
    shot("critical"); run("execute at Tester run tp Tester ~ ~ ~ facing 60.5 ~0.3 60.5", 1); click(3); time.sleep(1); shot("saved"); run("deadhorizon status"); run("data get entity Tester Inventory"); run("deadhorizon stop")
    run("gamemode spectator Tester"); run("deadhorizon corelevel 5"); run("deadhorizon boss 6", 30); ground(60, 60, "tp Tester ~-22 ~9 ~-22 facing ~22 ~5 ~22"); time.sleep(2); shot("omega"); run("forge tps minecraft:overworld", 9); ground(60, 60, "tp Tester ~-3 ~3 ~-14 facing ~3 ~7 ~14"); time.sleep(2); shot("omega2"); run("deadhorizon status")
    run("deadhorizon stop"); run("deadhorizon boss 5", 32); ground(60, 60, "tp Tester ~-9 ~6 ~-9 facing ~9 ~ ~9"); time.sleep(3); shot("zero"); run("deadhorizon status"); run("deadhorizon stop"); run("time set 1000")
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); b = joined("Buddy", 240); print("buddy", b); time.sleep(12)
    if b:
        run("gamemode creative Buddy"); run("fill 50 178 30 70 178 50 stone"); run("tp Buddy 60.5 179 40.5 0 25"); run("gamemode survival Tester"); run("clear Tester"); run("effect clear Tester"); run("tp Tester 60.5 179 42.5 180 0", 2); run("gamemode survival Buddy"); shot("coop")
        run("damage Tester 100 minecraft:generic", 2); shot("downed"); sh("xdotool keydown shift"); time.sleep(3); shot("reviving"); time.sleep(4); sh("xdotool keyup shift"); shot("revived"); run("data get entity Tester Health")
        run("execute as Buddy at @s run tp @s ~ ~ ~25 180 0", 1); shot("friendmark"); run("kill Buddy", 2); shot("dead"); 
