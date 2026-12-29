ok = joined("Tester"); print("joined", ok); time.sleep(18)
def hold(i): run(f"item replace entity Tester weapon.mainhand with {i}", 1.2)
def lineup(ks, y=160, z=-7, d=2.6, x=""):
    for i, k in enumerate(ks): run(f"summon deadhorizon:{k} {round((i-(len(ks)-1)/2)*d,1)} {y} {z} {{NoAI:1b,Rotation:[0f,0f]{x}}}", .05)
def cap(n):
    sh(f"import -window root -resize 1000x -quality 62 /tmp/{n}.jpg")
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 0 170 0"): run(c, .1)
    time.sleep(6); run("fill -30 159 -60 30 159 20 smooth_stone"); run("tp Tester 0 160 0 180 0", 2); run("clear Tester")
    for n in (1, 2, 3, 4, 5, 8, 9):
        run("clear Tester"); run(f"execute as Tester run deadhorizon legend {n}", 1.3); lineup(["walker"] * 5, z=-7, d=1.5, x=",Health:3f"); run("tp Tester 0 160 0 180 2", 1)
        run("execute as @e[type=deadhorizon:walker] run data merge entity @s {Health:3f}")
        sh(f"xdotool mousedown 1; for i in 1 2 3 4 5; do import -window root -resize 1000x -quality 60 /tmp/k{n}_$i.jpg; done; xdotool mouseup 1")
        for i in (1, 3, 5): d = base64.b64encode(open(f"/tmp/k{n}_{i}.jpg", "rb").read()).decode(); print(">>>IMG", f"k{n}_{i}"); [print("IMG:" + d[j:j+4000]) for j in range(0, len(d), 4000)]; print("<<<IMG", flush=True)
        run("deadhorizon stop", .5)
    run("clear Tester"); run("setblock 0 160 -2 deadhorizon:gun_bench"); hold('deadhorizon:a5_sentinel{Ammo:5,Level:4,Rarity:2}'); run("tp Tester 0.5 160 0.6 180 35", 1); click(3); time.sleep(1.2); sh("xdotool mousemove 604 170 click 1"); time.sleep(1.2); shot("upgrade"); r = run("data get entity Tester Pos"); sh("xdotool mousemove 540 542 click 1"); time.sleep(1); shot("upgraded"); run("data get entity Tester SelectedItem"); key("Escape"); time.sleep(.5); shot("after"); 
    if True: key("Escape")
    run("tp Tester 0 160 0 180 0", .5); shot("check")
    run("setblock 0 160 -2 air"); hold("air")
    lineup(["toxic", "healer", "digger", "stalker", "frozen", "charred", "magma_brute"], z=-8); run("tp Tester 0 160 -.5 180 3", 2); shot("new1"); run("deadhorizon stop"); lineup(["soul_wraith", "voidling", "chorus_husk", "warper"], d=2.6); time.sleep(1.5); shot("new2"); run("deadhorizon stop"); lineup(["ash_king", "void_queen"], z=-11, d=6); time.sleep(1.5); shot("kings"); run("deadhorizon stop")
    for i in range(5): run(f"summon deadhorizon:survivor {-4+i*2} 160 -5 {{DhJob:{i},CustomName:'{{\"text\":\"Lan {i}\"}}',Rotation:[0f,0f],NoAI:1b,DhState:2}}", .05)
    run("tp Tester 0.5 160 0 180 8", 2); shot("people"); run("kill @e[type=deadhorizon:survivor]"); run("gamemode survival Tester"); run("effect give Tester resistance 9999 4 true")
    run("setblock 0 160 14 deadhorizon:core"); run("""summon deadhorizon:survivor 0 160 -30 {DhJob:0,CustomName:'{"text":"Mai"}'}"""); run("tp Tester 0.5 160 -28 180 15", 1.5); click(3); time.sleep(1); shot("join"); run("data get entity @e[type=deadhorizon:survivor,limit=1] DhState"); run("tp Tester 0.5 160 6 0 10", 9); run("data get entity @e[type=deadhorizon:survivor,limit=1] DhState"); shot("home"); run("data get entity Tester Inventory")
    for n in ("gift", "trade"):
        run("data merge entity @e[type=deadhorizon:survivor,limit=1] {NoAI:1b,Rotation:[0f,0f]}"); run("execute as @e[type=deadhorizon:survivor] at @s run tp Tester ~ ~ ~2 180 10", 1); click(3); time.sleep(1.3); shot(n)
    key("Escape"); run("tp Tester 0 160 0 180 0"); shot("check2")
    run("""summon deadhorizon:survivor 3 160 4 {DhJob:2,DhState:2,CustomName:'{"text":"Quan"}'}"""); time.sleep(2); lineup(["walker"] * 4, z=-10, x=",DhTier:1"); run("tp Tester 6 161 9 150 8", .5); shot("guard"); time.sleep(4); run("execute if entity @e[type=deadhorizon:walker]"); shot("guard2"); run("deadhorizon stop")
    run("gamemode creative Tester")
    for i in range(6): run(f"setblock {i*2-5} 160 0 " + 'chest{LootTable:"deadhorizon:chests/%s"}' % ("military", "ash_rare", "void_rare", "survivor", "shelter_ammo", "house")[i], .05)
    for i in range(6): run(f"tp Tester {i*2-4.5} 160 2.4 180 40", .6); click(3); time.sleep(1); shot(f"chest{i}"); key("Escape")
    run("summon deadhorizon:ash_king 0 160 -10 {NoAI:1b}"); run("damage @e[type=deadhorizon:ash_king,limit=1] 999999 minecraft:out_of_world", 6); run("execute as @e[type=item] run data get entity @s Item.id"); shot("drops")
    run("clear Tester"); run("item replace entity Tester weapon.mainhand with deadhorizon:p9_ranger{Ammo:15}"); run("item replace entity Tester weapon.offhand with deadhorizon:perk_chip{Perk:5}", 1); run("setblock 0 160 14 air"); run("tp Tester 20 160 10 0 0", 1); click(3); time.sleep(.6); run("data get entity Tester SelectedItem")
