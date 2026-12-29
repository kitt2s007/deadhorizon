ok = joined("Tester"); print("joined", ok); time.sleep(18)
def typ(t): sh(f"xdotool type --delay 60 '{t}'"); time.sleep(.8)
def at(x, y): sh(f"xdotool mousemove {x} {y}"); time.sleep(.2); click(1)
def wipe(): sh("xdotool key --repeat 14 --delay 40 BackSpace")
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode survival Tester", "effect give Tester resistance 9999 4 true"): run(c, .1)
    key("e"); time.sleep(1); at(546, 178); time.sleep(1.5); shot("book"); typ("dan"); shot("book_dan"); wipe(); typ("huyet"); shot("book_serum"); wipe(); typ("longshot"); shot("book_gun"); wipe(); typ("sung"); shot("book_sung"); wipe(); typ("xe"); shot("book_bike"); wipe(); typ("mo"); shot("book_found"); wipe(); typ("crafting"); shot("book_vanilla"); wipe(); key("Escape"); key("Escape")
    run("gamemode spectator Tester")
    for n, ex in (("plane_crash", 26), ("broken_highway", 30), ("train_wreck", 24), ("bank", 20), ("refugee_center", 22), ("checkpoint", 14), ("hospital", 24)):
        r = run("locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if not m: continue
        x, z = int(m[1]) + 8, int(m[2]) + 8; run(f"tp Tester {x+ex} 150 {z+ex}", 7)
        p = run(f"execute positioned {x} 90 {z} run data get entity @e[type=!player,distance=..60,sort=nearest,limit=1] Pos"); q = re.search(r"\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", p)
        if q: x, y, z = (float(v) for v in q.groups()); run(f"tp Tester {x+ex} {y+ex*.7} {z+ex} facing {x} {y} {z}", 6); shot("s_" + n); run(f"tp Tester {x+4} {y+2.4} {z+4} facing {x-3} {y+.5} {z-3}", 2); shot("i_" + n)
    # note, body, safe
    run("gamemode survival Tester"); run("clear Tester"); run("tp Tester 0 170 0", 6); run("fill -30 159 -40 30 159 20 smooth_stone"); run("tp Tester 0.5 160 4.5 180 30", 2)
    run("item replace entity Tester weapon.mainhand with deadhorizon:note{Id:2}", 1); t0 = time.time(); click(3); time.sleep(1.5); shot("note"); run("forge tps minecraft:overworld"); key("Escape"); key("m"); time.sleep(2); shot("map"); key("m")
    run("clear Tester"); run("setblock 0 160 2 deadhorizon:remains[facing=west,searched=false]"); run("setblock -2 160 2 deadhorizon:blood_stain"); run("setblock -1 160 1 deadhorizon:litter"); run("setblock 2 160 1 deadhorizon:sandbags"); run("setblock -3 160 0 stone"); run("setblock -3 161 0 stone"); run("setblock -3 161 1 deadhorizon:poster[facing=south]"); run("setblock 3 160 0 deadhorizon:military_crate"); run("setblock 0 160 0 deadhorizon:vault[facing=south,stage=0]", 1); shot("relics")
    run("tp Tester 0.5 160 4.0 180 45", 1); click(3); time.sleep(1); shot("searched"); run("tp Tester 0.5 160 2.6 180 25", 1); click(3); time.sleep(6); shot("vault1"); run("gamemode creative Tester"); time.sleep(23); shot("vault2"); run("execute if entity @e[type=deadhorizon:runner]"); run("execute as @e[type=item,distance=..999] run data get entity @s Item.id"); run("deadhorizon stop"); run("kill @e[type=item]")
    # two riders
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); b = joined("Buddy", 240); print("buddy", b); time.sleep(12)
    if b:
        run("fill -30 159 -40 30 165 20 air replace #minecraft:logs"); run("gamemode creative Buddy"); run("fill -3 160 -2 4 162 3 air"); run("tp Buddy 0.5 160 12 180 5", 1); run("tp Tester 1.5 160 12 180 5", 1); run("summon deadhorizon:motorbike 0.5 160 12 {Fuel:12000,Rotation:[180f,0f]}")
        run("ride Buddy mount @e[type=deadhorizon:motorbike,limit=1]", .5); run("ride Tester mount @e[type=deadhorizon:motorbike,limit=1]", 1.5)
        for i in range(7): run(f"summon deadhorizon:walker {-3+i} 160 -14", .02)
        key("F5"); time.sleep(1); shot("ride"); run("data get entity Tester Pos", .1); sh("xdotool keydown w"); time.sleep(1.3); shot("ride2"); sh("xdotool keyup w"); time.sleep(.5); shot("ride3"); run("data get entity Tester Pos"); run("data get entity Buddy Pos"); run("data get entity @e[type=deadhorizon:motorbike,limit=1] Fuel"); run("execute if entity @e[type=deadhorizon:walker]"); key("F5"); time.sleep(1); shot("ride_front"); key("F5"); run("time set 18000", 3); shot("ride_night"); run("forge tps minecraft:overworld")
