ok = joined("Tester"); print("joined", ok)
time.sleep(20); shot("start")
def view(x, z, name, d=30, up=34, wait=9):
    run(f"tp Tester {x+d} 150 {z+d}", 5)
    run(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run tp Tester ~{d} ~{up} ~{d} facing ~ ~ ~", wait); shot(name)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamemode spectator Tester", "gamerule sendCommandFeedback false"): run(c, .1)
    for n in ("house_a", "house_b", "supermarket", "gas_station", "bus", "survivor_camp", "police", "school", "church", "construction", "hospital", "skyscraper", "cargo_ship", "military_camp"):
        r = run("locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if m: view(int(m[1]), int(m[2]), "s_" + n)
    key("m"); time.sleep(2); shot("map"); key("m")
    # ---- a stage in the open
    run("tp Tester 0 170 0", 6); run("fill -24 159 -24 24 159 24 smooth_stone"); run("gamemode creative Tester"); run("tp Tester 0 160 0 180 0", 3)
    for i, (g, sk) in enumerate((("p9_ranger", ""), ("a5_sentinel", ""), ("lr7_longshot", "dragon"), ("n7_nomad", "neon"), ("pump_12", "frost"), ("mg7_bulwark", "crystal"))):
        run(f'item replace entity Tester weapon.mainhand with deadhorizon:{g}{{Ammo:99,Skin:"{sk}"}}', 1.6)
        shot("gun%d" % i)
        if i in (0, 1, 2):
            sh("xdotool mousedown 3"); time.sleep(1.2); shot("aim%d" % i)
            sh("xdotool mousedown 1"); time.sleep(.5); shot("fire%d" % i); sh("xdotool mouseup 1"); sh("xdotool mouseup 3"); time.sleep(.5)
        run("tp Tester 0 160 0 180 0", .4)
    key("F5"); key("F5"); time.sleep(1); shot("third"); key("F5")
    zs = "walker runner swarmer armored screamer spitter leaper bomber smasher butcher".split()
    for i, z in enumerate(zs): run(f"summon deadhorizon:{z} {-13+i*2.9} 160 -12 {{NoAI:1b,Rotation:[0f,0f]}}", .1)
    run("summon deadhorizon:walker 4 160 -7 {DhAsleep:1b}"); run("tp Tester 0 160 -1 180 8", 2); shot("zombies")
    run("deadhorizon stop", 1)
    run("setblock 0 160 -3 deadhorizon:core"); run("setblock 4 160 -4 deadhorizon:sentry{Ammo:300}"); run("setblock -3 160 -3 deadhorizon:gun_bench"); run("setblock -5 160 -4 deadhorizon:supply_crate"); run("setblock 6 160 -5 deadhorizon:wall_steel[crack=2]"); run("setblock 7 160 -5 deadhorizon:wall_electro"); run("setblock 3 160 -6 deadhorizon:spikes"); run("setblock 2 160 -6 deadhorizon:barbed_wire")
    run("summon deadhorizon:smasher 9 160 -14 {NoAI:1b}", 1); run("tp Tester 1 160 1 185 15", 3); shot("base")
    run("give Tester deadhorizon:steel_ingot 64"); run("give Tester deadhorizon:scrap 64"); run("give Tester deadhorizon:skin_dragon"); run("give Tester deadhorizon:backpack"); run("give Tester deadhorizon:serum 3")
    run("item replace entity Tester weapon.mainhand with minecraft:stick"); run("tp Tester 0.5 160 -0.5 180 35", 1); click(3); time.sleep(1.5); shot("core"); key("Escape")
    run("tp Tester -2.5 160 -0.5 180 35", 1); click(3); time.sleep(1.5); shot("bench"); key("Escape")
    run("gamemode survival Tester"); run("effect give Tester resistance 9999 4"); key("e"); sh("xdotool mousemove 600 300"); time.sleep(.5)
    for k, (x, y) in enumerate(((505, 480), (541, 480), (577, 480), (613, 480), (649, 480), (505, 380), (541, 380), (577, 380))):
        sh(f"xdotool mousemove {x} {y}"); time.sleep(.5); 
        if k in (2, 3, 5, 6): shot("tip%d" % k)
    key("Escape"); run("deadhorizon stop")
    # ---- a real wave on real ground
    run("setblock 0 160 -3 air"); run("fill -24 159 -24 24 165 24 air"); run("time set 14000"); run("effect give Tester night_vision 9999 0 true")
    run("execute positioned 6 0 6 positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~ 45 10", 2); run("execute positioned 10 0 10 positioned over motion_blocking_no_leaves run setblock ~ ~ ~ deadhorizon:core", 1)
    run("item replace entity Tester weapon.mainhand with deadhorizon:a5_sentinel{Ammo:30}"); run("deadhorizon wave 12", 38)
    for k in range(3): print(run("deadhorizon status", 12)); shot("wave%d" % k)
    run("deadhorizon stop")
    r = run("deadhorizon status")
