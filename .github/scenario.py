ok = joined("Tester"); print("joined", ok); time.sleep(18)
def typ(t): sh(f"xdotool type --delay 60 {t}"); time.sleep(.8)
def at(x, y): sh(f"xdotool mousemove {x} {y}"); time.sleep(.2); click(1)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode survival Tester", "effect give Tester resistance 9999 4"): run(c, .1)
    key("e"); time.sleep(1); shot("inv"); at(596, 253); time.sleep(1.5); shot("book"); typ("dan"); shot("book_dan"); sh("xdotool key --repeat 5 --delay 60 BackSpace"); typ("huyet"); shot("book_serum"); sh("xdotool key --repeat 8 --delay 60 BackSpace"); typ("longshot"); shot("book_gun"); sh("xdotool key --repeat 10 --delay 60 BackSpace"); typ("ban"); shot("book_ban"); key("Escape"); key("Escape")
    key("k"); time.sleep(1); sh("xdotool key --repeat 8 --delay 60 BackSpace"); typ("xe"); shot("book_bike"); sh("xdotool key --repeat 4 --delay 60 BackSpace"); typ("mo\\ nhiem"); shot("book_found"); key("Escape")
    run("gamemode spectator Tester")
    for n in ("field_clinic", "checkpoint", "safehouse", "refugee_center", "bunker"):
        r = run("locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if not m: continue
        x, z = int(m[1]) + 8, int(m[2]) + 8; run(f"tp Tester {x+24} 150 {z+24}", 6); run(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run tp Tester ~20 ~18 ~20 facing ~ ~ ~", 7); shot("s_" + n)
        if n == "bunker": run(f"execute positioned {x-3} 0 {z-4} positioned over motion_blocking_no_leaves run tp Tester ~ ~-11 ~ 45 10", 3); run("effect give Tester night_vision 999 0 true", 2); shot("s_bunker_in"); run("effect clear Tester")
        if n == "refugee_center": run(f"execute positioned {x} 0 {z} run data get entity @e[type=deadhorizon:walker,sort=nearest,limit=1] Pos")
    for t in ("shelter_med", "shelter_ammo", "shelter_food"): run(f"loot spawn 0 200 0 loot deadhorizon:chests/{t}"); run("execute positioned 0 200 0 as @e[type=item,distance=..60] run data get entity @s Item.id"); run("kill @e[type=item]")
    run("gamemode creative Tester"); run("tp Tester 0 170 0", 6); run("fill -40 159 -60 40 159 10 smooth_stone strict") ; run("fill -20 159 -60 20 159 10 gray_concrete"); run("tp Tester 0 160 4 180 5", 2)
    run("summon deadhorizon:motorbike 0 160 0 {Fuel:6000,Rotation:[90f,0f]}"); run("clear Tester"); run("tp Tester 0 160 4 180 15", 2); shot("bike"); run("give Tester deadhorizon:fuel 3"); run("tp Tester 0.5 160 2.2 180 35", 1); click(3); time.sleep(1); run("data get entity @e[type=deadhorizon:motorbike,limit=1] Fuel")
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); b = joined("Buddy", 240); print("buddy", b); time.sleep(12)
    if b:
        run("kill @e[type=deadhorizon:motorbike]"); run("tp Buddy 0 160 4"); run("tp Tester 1 160 4"); run("gamemode creative Buddy"); run("summon deadhorizon:motorbike 0 160 0 {Fuel:12000,Rotation:[180f,0f]}"); run("rotate @e[type=deadhorizon:motorbike] 180 0", .1)
        run("ride Buddy mount @e[type=deadhorizon:motorbike,limit=1]"); run("ride Tester mount @e[type=deadhorizon:motorbike,limit=1]", 1); run("execute as Buddy at @s run tp @s ~ ~ ~ 180 5"); run("data get entity @e[type=deadhorizon:motorbike,limit=1] Passengers[].id")
        for i in range(7): run(f"summon deadhorizon:walker {-3+i} 160 -22", .02)
        shot("ride"); run("data get entity Tester Pos", .1); sh("xdotool keydown w"); time.sleep(1.4); shot("ride2"); time.sleep(1.2); sh("xdotool keyup w"); shot("ride3"); run("data get entity Tester Pos"); run("data get entity Buddy Pos"); run("data get entity @e[type=deadhorizon:motorbike,limit=1] Fuel"); run("execute if entity @e[type=deadhorizon:walker]")
        key("F5"); time.sleep(1); shot("ride_back"); key("F5"); time.sleep(1); shot("ride_front"); key("F5"); run("time set 18000", 3); shot("ride_night"); run("forge tps minecraft:overworld")
