ok = joined("Tester"); print("joined", ok); time.sleep(18)
def hold(i): run(f"item replace entity Tester weapon.mainhand with {i}", 1.2)
def lineup(ks, y=160, z=-7, d=2.6):
    for i, k in enumerate(ks): run(f"summon deadhorizon:{k} {round((i-(len(ks)-1)/2)*d,1)} {y} {z} {{NoAI:1b,Rotation:[0f,0f]}}", .05)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 0 170 0"): run(c, .1)
    time.sleep(6); run("fill -30 159 -60 30 159 20 smooth_stone"); run("tp Tester 0 160 0 180 0", 2); run("clear Tester")
    # legends
    for n in (1, 3, 4, 5, 8, 9):
        run("clear Tester"); run(f"deadhorizon legend {n}", 1.3); lineup(["walker"] * 5, z=-9, d=2.2); run("tp Tester 0 160 0 180 1", 1); shot(f"leg{n}")
        run("effect give @e[type=deadhorizon:walker] weakness 1"); run("execute as @e[type=deadhorizon:walker] run data merge entity @s {Health:3f}"); sh("xdotool mousedown 1"); time.sleep(.22); shot(f"kill{n}a"); sh("xdotool mouseup 1"); shot(f"kill{n}b"); run("deadhorizon stop", .5)
    lineup(["walker"] * 3, z=-26, d=3)
    for g in ("a5_sentinel", "n7_nomad", "w14_warden", "lr7_longshot", "b50_titan", "void_rail", "gl6_thumper"):
        run("tp Tester 0 160 0 180 0"); hold(f"deadhorizon:{g}{{Ammo:5}}"); sh("xdotool mousedown 3"); time.sleep(1.3); shot("sc_" + g); sh("xdotool mouseup 3"); time.sleep(.4)
    run("deadhorizon stop"); run("setblock 0 160 -2 deadhorizon:gun_bench"); hold('deadhorizon:a5_sentinel{Ammo:5,Level:4,Rarity:2}'); run("tp Tester 0.5 160 0.6 180 35", 1); click(3); time.sleep(1.2); shot("bench"); sh("xdotool mousemove 818 192 click 1"); time.sleep(1.2); shot("upgrade"); sh("xdotool mousemove 560 553 click 1"); time.sleep(1); shot("upgraded"); run("data get entity Tester SelectedItem"); key("Escape"); key("Escape"); run("setblock 0 160 -2 air")
    lineup(["toxic", "healer", "digger", "stalker", "frozen", "charred", "magma_brute"]); run("tp Tester 0 160 -.5 180 3", 2); hold("air"); shot("new1"); run("deadhorizon stop"); lineup(["soul_wraith", "voidling", "chorus_husk", "warper"], d=2.6); time.sleep(1.5); shot("new2"); run("deadhorizon stop"); lineup(["ash_king", "void_queen"], z=-11, d=6); time.sleep(1.5); shot("kings"); run("deadhorizon stop")
    # survivors
    for i in range(5): run(f"summon deadhorizon:survivor {-4+i*2} 160 -4 {{DhJob:{i},CustomName:'{{\"text\":\"Lan {i}\"}}',Rotation:[0f,0f]}}", .05)
    run("tp Tester 0.5 160 0 180 8", 2); shot("people"); run("kill @e[type=deadhorizon:survivor]"); run("gamemode survival Tester"); run("effect give Tester resistance 9999 4 true")
    run("setblock 0 160 14 deadhorizon:core"); run("""summon deadhorizon:survivor 0 160 -30 {DhJob:0,CustomName:'{"text":"Mai"}'}"""); run("tp Tester 0.5 160 -27.6 180 15", 1.5); click(3); time.sleep(1); shot("join"); run("tp Tester 0.5 160 6 0 10", 9); run("data get entity @e[type=deadhorizon:survivor,limit=1] DhState"); shot("home")
    run("execute as @e[type=deadhorizon:survivor] at @s run tp Tester ^ ^ ^2 facing entity @s", 1); click(3); time.sleep(1); shot("gift"); run("execute as @e[type=deadhorizon:survivor] at @s run tp Tester ^ ^ ^2 facing entity @s", .6); click(3); time.sleep(1.2); shot("trade"); key("Escape"); run("give Tester deadhorizon:scrap 1")
    # guard and a strong wave
    run("""summon deadhorizon:survivor 3 160 12 {DhJob:2,DhState:2,CustomName:'{"text":"Quan"}'}"""); run("time set 14000"); run("deadhorizon wave 25", 45); run("deadhorizon status"); run("forge tps minecraft:overworld"); shot("wave"); run("deadhorizon stop"); run("time set 5000")
    # chests
    run("gamemode creative Tester"); run("fill -30 160 -60 30 175 20 air"); 
    for i in range(3):
        run(f"setblock 0 160 0 air"); run('setblock 0 160 0 chest{LootTable:"deadhorizon:chests/%s"}' % ("military", "ash_rare", "void_rare")[i]); run("tp Tester 0.5 160 2.4 180 40", 1); click(3); time.sleep(1.2); shot(f"chest{i}"); key("Escape")
    # the other worlds
    run("gamemode spectator Tester"); run("effect give Tester night_vision 9999 0 true"); run("execute in minecraft:the_nether run tp Tester 0 70 0", 12); shot("nether")
    for n in ("ash_outpost", "soul_refinery", "ash_throne"):
        r = run("execute in minecraft:the_nether run locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if not m: continue
        x, z = int(m[1]), int(m[2]); run(f"execute in minecraft:the_nether run tp Tester {x} 60 {z}", 8)
        k = "ash_king" if n == "ash_throne" else "charred"; q = re.search(r"\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", run(f"execute in minecraft:the_nether positioned {x} 40 {z} run data get entity @e[type=deadhorizon:{k},distance=..90,sort=nearest,limit=1] Pos"))
        if q: a, b, c = (float(v) for v in q.groups()); run(f"execute in minecraft:the_nether run tp Tester {a+11} {b+8} {c+11} facing {a} {b+1} {c}", 4); shot("n_" + n)
        if q and k == "ash_king": run("gamemode creative Tester"); run(f"execute in minecraft:the_nether run tp Tester {a+5} {b+.5} {c} facing {a} {b+3} {c}", 1); run("gamemode survival Tester", 7); shot("king"); run(f"data get entity @e[type=deadhorizon:ash_king,sort=nearest,limit=1] DhAsleep"); run("gamemode spectator Tester"); run("execute as Tester at @s run damage @e[type=deadhorizon:ash_king,sort=nearest,limit=1] 999999 minecraft:out_of_world by Tester", 2); run("execute as Tester at @s run data get entity @e[type=item,sort=nearest,limit=1] Item"); shot("kingloot")
    run("execute in minecraft:the_end run tp Tester 1400 90 0", 14); shot("end")
    for n in ("void_relay", "void_lab", "void_throne"):
        r = run("execute in minecraft:the_end positioned 1400 60 0 run locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if not m: continue
        x, z = int(m[1]), int(m[2]); run(f"execute in minecraft:the_end run tp Tester {x} 90 {z}", 8)
        k = "void_queen" if n == "void_throne" else "voidling"; q = re.search(r"\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", run(f"execute in minecraft:the_end positioned {x} 60 {z} run data get entity @e[type=deadhorizon:{k},distance=..90,sort=nearest,limit=1] Pos"))
        if q: a, b, c = (float(v) for v in q.groups()); run(f"execute in minecraft:the_end run tp Tester {a+17} {b+13} {c+17} facing {a} {b+1} {c}", 5); shot("e_" + n)
    run("execute in minecraft:overworld run tp Tester 60 120 60", 6)
    for n in ("farm", "motel", "fire_station", "cinema", "power_plant", "stadium", "lighthouse"):
        r = run("locate structure deadhorizon:" + n, .3); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if m:
            x, z = int(m[1]) + 8, int(m[2]) + 8; e = 34 if n in ("power_plant", "stadium") else 24; run(f"tp Tester {x+e} 150 {z+e}", 6); run(f"execute positioned {x} 0 {z} positioned over ocean_floor run tp Tester ~{e} ~{e*.55} ~{e} facing ~ ~4 ~", 6); shot("s_" + n)
