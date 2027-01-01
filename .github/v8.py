P8 = os.environ["PART"]; PART = ""
exec(open(".github/v6.py").read().split('def mai()')[0])
def ppl(): return ";".join(x for x in q("deadhorizon people").split(";") if " state 0 " not in x)
def one(n): m = re.findall(n + r" job [^;]*", ppl()); return m[-1] if m else ""
def wear(s, lv=0, who="Tester"):
    for sl, p in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots")): q(f"item replace entity {who} armor.{sl} with " + ("air" if s == "air" else (f"minecraft:{s}_{p}" if s in ("diamond", "netherite", "iron") else f"deadhorizon:{s}_{p}") + (f"{{Level:{lv}}}" if lv else "")))
    time.sleep(.9)
hp = lambda who="Tester": num(q(f"data get entity {who} Health"))
if "a" in P8:
    # ---- chests
    run("gamemode survival Tester"); safe(); arena(); run("clear Tester"); key("1")
    q("setblock 2 201 3 chest"); q("setblock -2 201 3 chest"); q("setblock 4 201 3 barrel"); q("setblock -4 201 3 chest"); q("setblock 0 201 3 deadhorizon:sorter")
    for c, i, it, n in ((2, 0, "minecraft:diamond", 3), (2, 5, "minecraft:cobblestone", 10), (-2, 1, "minecraft:bread", 4), (-2, 9, "deadhorizon:ammo_556", 20), (-2, 11, "minecraft:cobblestone", 33), (4, 2, "deadhorizon:scrap", 9), (4, 7, "deadhorizon:scrap", 30)): q(f"item replace block {c} 201 3 container.{i} with {it} {n}")
    it = lambda c: q(f"data get block {c} 201 3 Items")
    q("item replace entity Tester inventory.3 with minecraft:diamond 5"); q("item replace entity Tester inventory.5 with minecraft:cooked_beef 7"); q('item replace entity Tester inventory.7 with deadhorizon:a5_sentinel{Ammo:3,Level:4}'); q("item replace entity Tester hotbar.3 with minecraft:cobblestone 9"); hold("air")
    run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1.2); shot("sorter", 84); X0, Y0 = 320 - 163, 180 - 113
    mouse(X0 + 204, Y0 + 36); time.sleep(1); a = it(2); b = it(-2); ok_("diamonds join diamonds", "diamond" in a and "Count: 8b" in a, a); ok_("meat joins bread", "cooked_beef" in b, b); inv = q("data get entity Tester Inventory"); allb = it(2) + it(-2) + it(4) + it(-4); ok_("gun stored whole", "a5_sentinel" in allb and "Level: 4" in allb and "a5_sentinel" not in inv, allb[:300]); ok_("hotbar stays", "cobblestone" in inv, inv[:200])
    mouse(X0 + 80, Y0 + 36); sh("xdotool type kim"); time.sleep(.8); shot("sorter_search", 84); mouse(X0 + 12 + 9, Y0 + 52 + 9); time.sleep(.8); inv = q("data get entity Tester Inventory"); ok_("searched without marks and taken", "diamond" in inv, inv[:300])
    sh("xdotool key BackSpace BackSpace BackSpace"); sh("xdotool type bread"); time.sleep(.6); mouse(X0 + 12 + 9, Y0 + 52 + 9, 3); time.sleep(.8); shot("glow", 80)
    click(3); time.sleep(1); mouse(X0 + 280, Y0 + 36); mouse(X0 + 280, Y0 + 36); time.sleep(1); shot("tidied", 80); key("Escape"); allb = it(2) + it(-2) + it(4) + it(-4); tot = sum(int(x) for x in re.findall(r'Count: (\d+)b', allb)); print("tidy", it(-4)[:300], it(-2)[:300], it(2)[:300], it(4)[:300]); ok_("tidy keeps everything", tot == 10 + 33 + 4 + 20 + 39 + 7 + 1, tot); ok_("equal stacks joined", allb.count("cobblestone") == 1 and allb.count("deadhorizon:scrap") == 1, "")
    q('summon item 0.5 202.2 3.5 {Item:{id:"minecraft:bread",Count:6b},PickupDelay:40}'); time.sleep(2.5); allb = it(2) + it(-2) + it(4) + it(-4); ok_("thrown on top is stored", "Count: 10b" in allb, allb[:400])
    q("setblock 0 201 3 chest"); [q(f"item replace block 0 201 3 container.{i} with {x}") for i, x in ((20, "minecraft:stick 5"), (3, "deadhorizon:scrap 7"), (11, "minecraft:stick 6"), (26, "minecraft:bread 2"))]; click(3); time.sleep(1); shot("chest", 84); mouse(320 + 88 - 31, 180 - 84 - 11); time.sleep(.8); r = it(0); ok_("sort button", "Slot: 0b" in r and "Slot: 2b" in r and "Slot: 20b" not in r and "Count: 11b" in r, r)
    mouse(320 + 88 - 62 - 50, 180 - 84 - 11); sh("xdotool type que"); time.sleep(.5); shot("chest_search", 84); key("Escape"); hold("deadhorizon:backpack_diamond"); q("tp Tester 0.5 201 0.5 0 -40"); time.sleep(.5); click(3); time.sleep(1); shot("bag", 80); key("Escape")
    # ---- armour
    q("setblock 0 201 3 air"); clear(); run("effect clear Tester"); q("difficulty hard"); res = {}
    for s, lv in (("iron", 0), ("diamond", 0), ("netherite", 0), ("ironclad", 0), ("frostplate", 0), ("bloodplate", 0), ("titan", 0), ("titan", 10), ("doomplate", 0), ("doomplate", 10), ("netherite", 10)):
        wear(s, lv); q("effect give Tester instant_health 1 10"); time.sleep(.8); q("effect give Tester regeneration 1 10"); time.sleep(1); h0 = hp(); q("summon deadhorizon:steel_general 0.5 201 9.5 {NoAI:1b,Tags:[t]}"); q("damage Tester 48 minecraft:mob_attack by @e[tag=t,limit=1]"); h1 = hp(); time.sleep(.8); q("effect give Tester instant_health 1 10"); time.sleep(1); h2 = hp(); q("damage Tester 27 minecraft:indirect_magic by @e[tag=t,limit=1]"); h3 = hp(); q("kill @e[tag=t]"); res[s, lv] = (h0, round(h0 - h1, 1), round(h2 - h3, 1)); print("ARMOUR", s, lv, "health", h0, "boss hit -", res[s, lv][1], "boss magic -", res[s, lv][2], flush=True); time.sleep(.6)
        pass
    ok_("good armour survives four hits", res["titan", 0][0] > 4 * max(res["titan", 0][1:]) and res["doomplate", 10][0] > 5 * max(res["doomplate", 10][1:]), res); ok_("netherite survives two and more", res["netherite", 0][0] > 2.3 * max(res["netherite", 0][1:])); q("difficulty normal")
    shot("hearts", 76); wear("air"); time.sleep(.6); ok_("hearts go with the armour", hp() <= 20, hp()); safe(); q("setblock 0 201 3 deadhorizon:gun_bench"); run("gamemode creative Tester"); hold("deadhorizon:titan_chestplate{Level:4}"); run("tp Tester 0.5 201 0.5 0 28", .6); click(3); time.sleep(1); shot("bench", 76); mouse(640 // 2 + 0, 0) if False else None
# the button of the bench stands where BenchScreen puts it
    import json as _j
    W8, H8 = [int(v) for v in re.search(r"W = (\d+), H = (\d+)", open("src/main/java/com/deadhorizon/client/BenchScreen.java").read()).groups()]; mouse((640 - W8) / 2 + W8 - 242 + 45, (360 - H8) / 2 + 3 + 7); time.sleep(.8); shot("armour_up", 84); mouse(320 - 150 + 100, 180 - 106 + 212 - 18); time.sleep(.8); r = q("data get entity Tester SelectedItem.tag"); ok_("armour +5", "Level: 5" in r, r); shot("armour_up2", 84); key("Escape"); key("Escape"); key("e"); time.sleep(.8); key("Escape"); q("setblock 0 201 3 air")
    # ---- the golden one
    clear(); run("gamemode survival Tester"); safe(); flat("300 0 300"); r = run("execute as Tester run deadhorizon golden"); time.sleep(1); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:golden_zombie,limit=1]"); time.sleep(.3); shot("golden", 84); g = lambda: [float(v) for v in re.findall(r"(-?[\d.]+)d", q("data get entity @e[type=deadhorizon:golden_zombie,limit=1] Pos"))[:3]]; p0 = g(); d0 = None
    for i in range(5): q("execute at @e[type=deadhorizon:golden_zombie,limit=1] run tp Tester ~4 ~ ~"); time.sleep(1.2)
    p1 = g(); ok_("it runs", p0 and p1 and abs(p0[0] - p1[0]) + abs(p0[2] - p1[2]) > 6, f"{p0} {p1}"); q("summon deadhorizon:golden_zombie ~ ~ ~ {NoAI:1b}") if False else None
    q("execute at Tester run kill @e[type=item]"); q("damage @e[type=deadhorizon:golden_zombie,limit=1] 5000 minecraft:player_attack by Tester"); time.sleep(.5); q("damage @e[type=deadhorizon:golden_zombie,limit=1] 5000 minecraft:player_attack by Tester"); time.sleep(1); n = cnt(q("execute if entity @e[type=item]")); ok_("pile of loot", n >= 8, n); shot("golden_loot", 76)
    run("execute as Tester run deadhorizon golden"); time.sleep(58); r = q("execute if entity @e[type=deadhorizon:golden_zombie]"); ok_("gets away after a while", cnt(r) == 0, r)
if "p" in P8: # people
    run("gamemode survival Tester"); safe(); core(); run("time set 1000"); q("kill @e[type=!player]"); run("save-all flush", 3); c = worlddata()["Core"]; cx = c >> 38; cz = (c >> 12) & ((1 << 26) - 1); cz -= (1 << 26) if cz >= 1 << 25 else 0; cy = c & 0xFFF; cy -= 4096 if cy >= 2048 else 0; print("core", cx, cy, cz); run("deadhorizon corelevel 4")
    at = lambda s: [int(v) for v in re.search(r" at (-?\d+), (-?\d+), (-?\d+)", s).groups()]; near = lambda s, r=4.6: ((at(s)[0] - cx) ** 2 + (at(s)[2] - cz) ** 2) ** .5 <= r and abs(at(s)[1] - cy) <= 2
    # open base: they walk in
    q(f"fill {cx-24} {cy-1} {cz-24} {cx+24} {cy-1} {cz+24} stone"); [q(f"fill {cx-24} {cy+a} {cz-24} {cx+24} {cy+a+3} {cz+24} air replace #minecraft:leaves") for a in (0, 4, 8)]
    run("deadhorizon radio"); time.sleep(1); print("came", ppl()); ok_("guests came", "state 3" in ppl()); time.sleep(38); r = ppl(); print(r); ok_("all guests at the core", all("there true" in x for x in r.split(";") if "state 3" in x), r); q("kill @e[type=deadhorizon:survivor]")
    # a closed wall: no way in
    [q(f"fill {cx-14} {cy+a} {cz-14} {cx+14} {cy+a+4} {cz+14} air replace #minecraft:{t}") for t in ("dirt", "logs", "base_stone_overworld", "leaves") for a in (0, 5, 10)]; [q(f"fill {cx-14} {cy+a} {cz-14} {cx+14} {cy+a+4} {cz+14} air replace {t}") for t in ("gravel", "sand", "sandstone", "snow") for a in (0, 5, 10)]
    for x0, z0, x1, z1 in ((-10, -10, 10, -10), (-10, 10, 10, 10), (-10, -10, -10, 10), (10, -10, 10, 10)): q(f"fill {cx+x0} {cy-1} {cz+z0} {cx+x1} {cy+5} {cz+z1} stone_bricks")
    run(f"tp Tester {cx+3.5} {cy} {cz-3.5} 45 15"); run("deadhorizon radio"); time.sleep(4); r = ppl(); print(r); ok_("walled in: they appear at the core", "state 3" in r and all(near(x) for x in r.split(";") if "state 3" in x), r); shot("guests_core", 78); q("kill @e[type=deadhorizon:survivor]")
    # no room on the floor at all: on top of the core
    q(f"fill {cx-5} {cy-1} {cz-5} {cx+5} {cy+4} {cz+5} glass replace air"); q(f"fill {cx} {cy+1} {cz} {cx} {cy+3} {cz} air"); run(f"tp Tester {cx+7.5} {cy} {cz} 90 15"); run("deadhorizon radio"); time.sleep(3); r = ppl(); print(r); ok_("no room: on top of the core", all(at(x)[0] == cx and at(x)[2] == cz and at(x)[1] == cy + 1 for x in r.split(";") if "state 3" in x), r); q("kill @e[type=deadhorizon:survivor]"); q(f"fill {cx-5} {cy} {cz-5} {cx+5} {cy+4} {cz+5} air replace glass"); q(f"fill {cx-5} {cy-1} {cz-5} {cx+5} {cy-1} {cz+5} stone")
    # a hut with two beds, and a bed in the open
    q(f"fill {cx+5} {cy-1} {cz+4} {cx+9} {cy+3} {cz+8} oak_planks hollow"); [q(f"setblock {cx+x} {cy} {cz+6} red_bed[part=head,facing=south]") or q(f"setblock {cx+x} {cy} {cz+5} red_bed[part=foot,facing=south]") for x in (6, 8)]; q(f"setblock {cx-6} {cy} {cz+6} blue_bed[part=head,facing=south]"); q(f"setblock {cx-6} {cy} {cz+5} blue_bed[part=foot,facing=south]")
    people = (("Lan", 7, 20, 0), ("Minh", 7, -7, 3), ("Tuan", 2, 6, -7), ("Mai", 4, -6, -6), ("Son", 1, 0, 7), ("Vy", 0, 7, 0))
    for n, j, x, z in people: q(f"summon deadhorizon:survivor {cx+x+.5} {cy} {cz+z+.5} {{DhJob:{j},DhState:2,DhTask:1,DhUntil:0L,Tags:[p],CustomName:'{{\"text\":\"{n}\"}}'}}")
    time.sleep(2); went = False
    for _ in range(45):
        q("deadhorizon rush"); time.sleep(.6)
        if "state 5" in ppl(): went = True; break
    print("away", went, one("Lan"), one("Minh")); run("time set 12050"); time.sleep(4); r = ppl(); print("dusk", r); L = [x for x in r.split(";") if " job " in x]
    ok_("everybody sheltered before the wave", len(L) == 6 and all("shelter true" in x and "state 2" in x for x in L), r); ok_("two sleep under a roof", r.count("sleeps true") == 2, r); ok_("the rest stands at the core", all(near(x) for x in L if "sleeps false" in x), r); ok_("guard stays up", "sleeps false" in one("Tuan"), one("Tuan"))
    run(f"tp Tester {cx-3.5} {cy+1} {cz-5.5} -35 20", .6); shot("shelter", 84); q(f"fill {cx+5} {cy+3} {cz+4} {cx+9} {cy+3} {cz+8} glass"); q(f"tp Tester {cx+7.5} {cy+4} {cz+6.5} 0 90"); time.sleep(1); shot("beds", 84); q(f"fill {cx+5} {cy+3} {cz+4} {cx+9} {cy+3} {cz+8} oak_planks")
    run(f"tp Tester {cx+.5} {cy} {cz-7.5} 0 10"); run("time set 13000"); time.sleep(40); r = q("deadhorizon status"); print(r); r = ppl(); print("night", r); L = [x for x in r.split(";") if " job " in x]; ok_("still there in the night", len(L) == 6 and all(near(x) for x in L if "sleeps false" in x) and r.count("sleeps true") == 2, r); shot("night_shelter", 80)
    run("deadhorizon stop"); q("kill @e[type=!player,type=!deadhorizon:survivor]"); run("time set 1000"); time.sleep(3); r = ppl(); ok_("free again in the morning", "shelter true" not in r and "sleeps true" not in r and r.count(" job ") == 6, r); time.sleep(8); r2 = ppl(); ok_("they move again", [at(x) for x in r.split(";") if " job " in x] != [at(x) for x in r2.split(";") if " job " in x], r2)
if "d" in P8: # two players
    sh("nohup ./gradlew runClientTwo --offline > client2.log 2>&1 &"); names = []
    for _ in range(90):
        time.sleep(4); names = [n.strip() for n in send(2, "list").split(":")[-1].split(",") if n.strip()]
        if len(names) > 1: break
    print(names); B8 = [n for n in names if n != "Tester"][0]; time.sleep(20); run("gamemode survival @a"); [run(f"effect give {n} resistance 99999 4 true") for n in names]; arena(); run(f"tp {B8} 3.5 201 0.5 0 0"); time.sleep(3)
    q("summon deadhorizon:armored 0.5 201 8.5 {NoAI:1b,Tags:[a]}"); H = lambda t: num(q(f"data get entity @e[tag={t},limit=1] Health")); h0 = H("a"); q("damage @e[tag=a,limit=1] 20 minecraft:player_attack by Tester"); h1 = H("a"); time.sleep(.7); q(f"damage @e[tag=a,limit=1] 20 minecraft:player_attack by {B8}"); h2 = H("a"); ok_("together hurts more", abs((h1 - h2) / (h0 - h1) - 1.25) < .03, f"{h0} {h1} {h2}"); time.sleep(4); h3 = H("a"); q("damage @e[tag=a,limit=1] 20 minecraft:player_attack by Tester"); h4 = H("a"); ok_("alone it does not", abs((h3 - h4) / (h0 - h1) - 1) < .03, f"{h3} {h4}"); clear()
    for k in ("butcher", "steel_general", "omega"):
        q(f"summon deadhorizon:{k} 2 201 13.5 {{Tags:[b]}}"); time.sleep(1); q("data merge entity @e[tag=b,limit=1] {Health:160f}"); q("damage @e[tag=b,limit=1] 30 minecraft:player_attack by Tester"); time.sleep(.6); big = 60000; q(f"damage @e[tag=b,limit=1] {big} minecraft:player_attack by {B8}"); time.sleep(.9); q("execute as Tester at @s run tp @s 0.5 201 0.5 facing entity @e[tag=b,limit=1]"); time.sleep(.3); shot("finale_" + k, 80); r = H("b"); ok_(k + " kneels", r and 110 < r < 125, r); time.sleep(1.0); shot("finale2_" + k, 80); time.sleep(2.2); r = q("execute if entity @e[tag=b,nbt=!{DeathTime:0s}]"); r2 = q("execute if entity @e[tag=b]"); n = cnt(q("execute if entity @e[type=item]")); ok_(k + " finished together", cnt(r2) == 0 and n > 5, f"{r} {r2} items {n}"); time.sleep(6); clear()
if "c" in P8:
    run("gamemode survival Tester"); safe(); arena(); key("1"); tot = lambda: sum(float(x) for x in re.findall(r"data: (-?[\d.]+)f", " ".join(q(f"data get entity @e[tag=t{i},limit=1] Health") for i in range(5))))
    def row(n=3, z=6.5, gap=1.1, k="walker"): clear(); [q(f"summon deadhorizon:{k} {.5+(i-n//2)*gap} 201 {z} {{NoAI:1b,Tags:[t{i}]}}") for i in range(n)]; time.sleep(.8)
    for g in ("trident_gun", "storm_twins", "magnet_gun", "blood_mg", "thunder_gun", "a5_sentinel"):
        row(); hold(f"deadhorizon:{g}{{Ammo:20}}"); run("tp Tester 0.5 201 0.5 0 3", .8); a = tot(); sh("xdotool mousedown 1"); time.sleep(1.4); sh("xdotool mouseup 1"); time.sleep(.8); b = tot(); ok_("damage " + g, b < a - 5, f"{a} -> {b} ammo {num(q('data get entity Tester SelectedItem.tag.Ammo'))}")
    q("data merge entity Tester {}"); row(5, 2.6, .7, "armored"); hold("deadhorizon:blood_scythe"); run("tp Tester 0.5 201 0.5 0 10", .8); q("effect clear Tester resistance"); q("damage Tester 9 minecraft:generic"); h0 = hp(); time.sleep(1); a = tot(); click(1); time.sleep(.6); b = tot(); h1 = hp(); ok_("scythe cuts many and heals", b < a - 40 and h1 > h0, f"{a} -> {b} health {h0} -> {h1}"); safe()
    row(5, 3.6, 1.0, "armored"); hold("deadhorizon:quake_hammer"); run("tp Tester 0.5 201 0.5 0 10", .8); a = tot(); click(3); time.sleep(.2); shot("hammer", 78); time.sleep(.6); b = tot(); ok_("hammer smashes all", b < a - 80, f"{a} -> {b}"); clear()
    # a real boss fight without protection, in titan +5: how long one lives standing still
    run("effect clear Tester"); 
    for s, lv in (("diamond", 0), ("bloodplate", 0), ("titan", 5)):
        wear(s, lv); q("effect give Tester instant_health 1 10"); q("effect give Tester regeneration 2 10"); time.sleep(2.2); q("effect clear Tester"); q("effect give Tester saturation 9999 1 true"); clear(); h0 = hp(); q("summon deadhorizon:steel_general 0.5 201 7.5 {Tags:[b]}"); t0 = time.time(); seen = [h0]
        while time.time() - t0 < 60:
            time.sleep(.5); h = hp()
            if h is None or h <= 0: break
            seen.append(h)
            if h < 3: break
        print("FIGHT", s, lv, "start", h0, "lasted", round(time.time() - t0, 1), "s, health over time", seen[::4], flush=True); q("kill @e[tag=b]"); clear()
        if (hp() or 0) <= 0: break
        q("effect give Tester resistance 3 4"); run("tp Tester 0.5 201 0.5 0 10", 1)
