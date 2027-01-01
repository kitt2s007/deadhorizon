exec(open(".github/v6.py").read().split('def mai()')[0])
LAIR = ["blood_hospital", "steel_fort", "ice_tower", "hell_factory", "hive"]; LORD = ["mad_doctor", "steel_general", "ice_queen", "furnace_demon", "swarm_mother"]
run("gamemode creative Tester"); arena(); key("1")
for i, k in enumerate(LORD): q(f"summon deadhorizon:{k} {-7+i*3.8} 201 9.5 {{NoAI:1b,Rotation:[180f,0f],Tags:[t]}}")
run("tp Tester 0.5 202 -1.5 0 2", 2); shot("lords", 84); clear(); time.sleep(1)
r = run("execute as Tester run deadhorizon lair find"); print(r); ok_("all five can be found", r.count("none") == 0, r)
# the table
q("setblock 0 201 3 deadhorizon:map_table"); hold("air"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1.2); shot("map_table", 84); mouse(320 - 170 + 308, 180 - 116 + 47); time.sleep(1.5); r2 = q("data get entity Tester Inventory"); ok_("map drawn", "map_blood" in r2, r2[-200:]); key("Escape"); shot("map_way", 70); q("setblock 0 201 3 air")
q("item replace entity Tester weapon.mainhand with deadhorizon:gl6_thumper{Level:10,Rarity:2}"); q("give Tester deadhorizon:gl6_thumper{Rarity:3}"); q("give Tester deadhorizon:blood_crystal 64"); q("setblock 0 201 3 deadhorizon:fusion_forge"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1.2); click(3); time.sleep(.8); r3 = q("data get entity Tester SelectedItem.tag"); ok_("fused to 11", "Level: 11" in r3, r3); shot("fusion", 70); q("setblock 0 201 3 air")
places = re.findall(r"(\w+) (-?\d+) (-?\d+) in", r)
for i, (n, x, z) in enumerate(places):
    x, z = int(x), int(z)
    run("gamemode creative Tester"); run(f"execute in overworld run tp Tester {x} 160 {z} 0 90", 12); d = run("execute as Tester run deadhorizon lair info"); print(n, d)
    if "altar" not in d: time.sleep(10); d = run("execute as Tester run deadhorizon lair info"); print(n, d)
    if "altar" not in d: ok_(n + " generated", False, d); continue
    run("gamemode spectator Tester"); q("effect give Tester night_vision 9999 0 true"); ax, ay, az = [int(v) for v in re.search(r"altar (-?\d+), (-?\d+), (-?\d+)", d).groups()]
    run(f"tp Tester {x+44} {ay+(30 if i!=2 else 5)} {z+44} facing {x} {ay+4} {z}", 4); shot("out_" + n, 84); run(f"tp Tester {ax} {ay+3} {az} facing {x} {ay+1} {z}", 2); shot("in_" + n, 84)
    run("gamemode creative Tester"); q("deadhorizon status"); rel = re.findall(r"relay (\d) (\w+) (-?\d+), (-?\d+), (-?\d+)", d); order = [2, 0, 3, 1] if i == 2 else [0, 1, 2, 3]
    rel.sort(key=lambda v: order.index(int(v[0])))
    if i == 2: rel = rel[:1] and [rel[1]] + rel
    for c, l, a, b, e in rel: # stand on top and look down at it
        q("kill @e[type=!player,distance=..200]" if 0 else f"execute positioned {a} {b} {e} run kill @e[type=!player,distance=..14]"); run(f"tp Tester {int(a)+.5} {int(b)+1} {int(e)+.5} 0 90", 1.0); hold("air"); click(3); time.sleep(.6)
    d2 = run("execute as Tester run deadhorizon lair info"); print(n, d2[:900]); ok_(n + " riddle opens the gate", "open true" in d2 and "seals 0" in d2, d2[:300])
    safe(); run("gamemode survival Tester"); safe(); hold("deadhorizon:big_scythe"); run(f"tp Tester {ax+.5} {ay+1} {az+.5} 0 90", 1); q(f"execute positioned {ax} {ay} {az} run kill @e[type=!player,distance=..30]"); time.sleep(.5); click(3); time.sleep(1.5); g = q(f"execute if entity @e[type=deadhorizon:{LORD[i]}]"); ok_(n + " lord rises", cnt(g) == 1, g)
    run(f"tp Tester {ax+.5} {ay} {az+2.5} facing entity @e[type=deadhorizon:{LORD[i]},limit=1]", .3)
    for s in range(5): time.sleep(2.2); run(f"execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:{LORD[i]},limit=1]", .1); shot(f"fight{i}_{s}", 74, "820x")
    hp0 = q(f"data get entity @e[type=deadhorizon:{LORD[i]},limit=1] Health"); print("boss", hp0, "tps", run("forge tps")[:90])
    if i == 4: q(f"data merge entity @e[type=deadhorizon:swarm_mother,limit=1] {{Health:500f}}"); time.sleep(2.5); shot("brood", 76); print(q("execute if entity @e[nbt={DhElite:1b}]"))
    q(f"kill @e[type=deadhorizon:{LORD[i]}]"); time.sleep(3); d3 = run("execute as Tester run deadhorizon lair info"); it = q("execute if entity @e[type=item]"); ok_(n + " beaten, treasury open", "stage 2" in d3 and "gates 0" in d3, d3[:120]); shot("won_" + n, 76); print("items", it); q("kill @e[type=item]"); q(f"execute positioned {ax} {ay} {az} run kill @e[type=!player,distance=..60]")
print(q("deadhorizon core")); r4 = run("execute as Tester run deadhorizon lair find"); print(r4); ok_("beaten ones are not shown again", all(a[1:] not in [b[1:] for b in places] for a in re.findall(r"(\w+) (-?\d+) (-?\d+) in", r4)), r4)
core(); run("deadhorizon corelevel 9"); time.sleep(1.5); click(3); time.sleep(1.2); shot("core10", 82); mouse(320 - 165 + 60, 180 + 88); time.sleep(1); print(q("deadhorizon status")); shot("core10b", 82)
key("Escape"); q("deadhorizon corelevel 8"); run("gamemode survival Tester"); run("clear Tester"); [q("give Tester deadhorizon:steel_ingot 640") for _ in range(3)]; q("give Tester deadhorizon:microchip 64"); q("give Tester deadhorizon:blood_crystal 320"); q("give Tester deadhorizon:gene_core 6"); time.sleep(1.5); hold("air"); click(3); time.sleep(1.5)
mouse(320 - 165 + 60, 180 + 88); time.sleep(1.2); r = q("deadhorizon status"); ok_("core 8 to 9 paid", "core level 9" in r, r); shot("core9_real", 80); mouse(320 - 165 + 60, 180 + 88); time.sleep(1.2); r = q("deadhorizon status"); ok_("core 9 to 10 paid", "core level 10" in r, r); shot("core10_real", 80); print("left", q("clear Tester deadhorizon:steel_ingot 0"), q("clear Tester deadhorizon:blood_crystal 0"))
