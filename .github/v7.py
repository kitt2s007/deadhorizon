exec(open(".github/v6.py").read().split('def mai()')[0])
run("gamemode creative Tester"); arena(); key("1")
for k in ("trident_gun", "dragon_shotgun", "auto_bow", "storm_twins", "magnet_gun", "blood_mg", "thunder_gun", "death_sniper", "swarm_gun", "doom_cannon"):
    hold(f"deadhorizon:{k}{{Ammo:9}}"); q("tp Tester 0.5 201 0.5 0 4"); [q(f"summon deadhorizon:walker {x} 201 9.5 {{Tags:[t],NoAI:1b}}") for x in (-1.5, .5, 2.5)]; time.sleep(1); h = [num(v) for v in re.findall(r"Health.*", "")]; t0 = q("execute if entity @e[tag=t]"); a = [num(q(f"data get entity @e[tag=t,limit=1,sort=nearest,x=0,y=201,z=9] Health"))]; sh("xdotool mousedown 1"); time.sleep(.5); shot("g_" + k, 60, "640x"); time.sleep(.8); sh("xdotool mouseup 1"); time.sleep(.8); n = cnt(q("execute if entity @e[tag=t]")); b = num(q("data get entity @e[tag=t,limit=1,sort=nearest,x=0,y=201,z=9] Health")); ok_(k, n < 3 or b is None or b < a[0], f"{a} -> {b} left {n}"); clear()
hold("deadhorizon:blood_mg"); q("give Tester deadhorizon:blood_crystal 64"); q("setblock 0 201 3 deadhorizon:blood_table"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1.2); shot("blood_table", 80); x0, y0 = 320 - 165, 180 - 113
for _ in range(4): mouse(x0 + 256, y0 + 39)
r = q("data get entity Tester SelectedItem.tag"); ok_("bound up to level 4", "lvl: 4s" in r, r); mouse(x0 + 300, y0 + 39); r2 = q("data get entity Tester Inventory"); ok_("taken off into a book", "enchanted_book" in r2, r2[-200:]); shot("blood_table2", 80); key("Escape"); q("setblock 0 201 3 air")
run("gamemode survival Tester"); safe()
for a in ("nightstalker", "frostplate", "bloodplate", "titan", "doomplate"):
    [q(f"item replace entity Tester armor.{s} with deadhorizon:{a}_{p}") for s, p in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots"))]
    if a in ("bloodplate", "doomplate"): hold("air"); key("F5"); key("F5"); time.sleep(.6); shot("w_" + a, 70, "640x"); key("F5")
q("tp Tester 0.5 201 0.5"); time.sleep(1); key("space"); time.sleep(.25); sh("xdotool keydown space"); time.sleep(.1); y = pos()[1]; sh("xdotool keyup space"); time.sleep(.2); y2 = pos()[1]; print("jump", y, y2)
run("gamemode survival Tester"); core(); run("time add 408000"); run("deadhorizon corelevel 7"); time.sleep(2); click(3); time.sleep(1.2); shot("core7", 82); key("Escape"); run("gamerule doDaylightCycle true"); d0 = int(re.findall(r"\d+", q("time query day"))[0]); run(f"time set {d0*24000+1000}"); time.sleep(2); run(f"time set {d0*24000+12990}"); print(q("deadhorizon status"), q("deadhorizon core")); t1 = time.time(); last_ = 0
while time.time() - t1 < 150:
    st = q("deadhorizon status"); m = re.search(r"state (\w+), round (\d+), waiting (\d+), alive (-?\d+)", st)
    if int(m[2]) != last_: last_ = int(m[2]); print(int(time.time() - t1), m.groups(), flush=True)
    if m[1] == "CLEANUP": time.sleep(7); print(q("deadhorizon core")[-160:]); shot(f"n7_{last_}", 70, "640x"); [(q("kill @e[type=!player,type=!item]"), time.sleep(.4)) for _ in range(3)]
    time.sleep(1)
print(run("forge tps"))
