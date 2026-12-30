run("execute as Tester run deadhorizon story classic", 2); time.sleep(3); run("gamerule sendCommandFeedback true"); run("gamerule doMobSpawning false"); run("gamerule doDaylightCycle false"); run("time set 6000"); run("weather clear")
X, Y, Z = 0, 201, 0
def q(c): return send(2, c)
def ok_(name, good, note=""): print(("PASS " if good else "FAIL ") + name, note, flush=True)
def arena(b="stone"):
    run("tp Tester 0 230 0"); time.sleep(4)
    for x in (-24, 0): 
        for z in (-24, 0): q(f"fill {x} 200 {z} {x+23} 200 {z+23} {b}"); q(f"fill {x} 201 {z} {x+23} 214 {z+23} air")
    run("tp Tester 0.5 201 0.5 0 0", 2)
def hold(item): q(f"item replace entity Tester weapon.mainhand with {item}"); time.sleep(.5)
def num(r):
    m = re.findall(r"(-?\d+\.?\d*)[bdfsL]?\"?$", r.strip()); return float(m[-1]) if m else None
def clear(): q("kill @e[type=!player]"); time.sleep(.2); q("kill @e[type=item]")
def flat(c="40 0 40"):
    run(f"execute positioned {c} positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~"); time.sleep(8); run(f"execute positioned {c} positioned over motion_blocking_no_leaves run tp Tester ~ ~1 ~", 1)
    q("execute at Tester run fill ~-9 ~ ~-9 ~9 ~14 ~9 air"); q("execute at Tester run fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 grass_block"); q("execute at Tester run fill ~-9 ~-4 ~-9 ~9 ~-2 ~9 dirt"); run("execute as Tester at @s run tp @s ~ ~ ~ 0 50", 1.5)
def core():
    flat(); key("1"); hold("deadhorizon:core"); click(3); time.sleep(1); print("core here", q("execute at Tester run fill ~-4 ~-1 ~-4 ~4 ~2 ~4 deadhorizon:core replace deadhorizon:core"))
sh("xdotool mousemove 640 360")
if "a" in PART:
    run("effect give Tester resistance 99999 4 true"); arena(); run("gamemode survival Tester"); run("effect clear Tester"); run("effect give Tester resistance 99999 1 true"); run("effect give Tester saturation 99999 1 true"); run("clear Tester")
    key("1")
    for g, ammo in [("p9_ranger", 15), ("p9_ranger", 15), ("r44_judge", 6), ("nail_gun", 32), ("sawed_off", 2), ("twin_wasp", 64), ("acid_gun", 12), ("disc_gun", 6), ("cryo_gun", 150), ("laser_rifle", 180), ("void_rail", 6)]:
        clear(); run("tp Tester 0.5 201 0.5 0 3", .3)
        for dx in (0, 1.4, -1.4): q(f"summon deadhorizon:walker {0.5+dx} 201 6.5 {{NoAI:1b,Tags:[t]}}")
        hold(f"deadhorizon:{g}{{Ammo:{ammo},Skin:\"eclipse\"}}"); time.sleep(.6)
        if g in ("nail_gun", "sawed_off", "twin_wasp", "acid_gun", "disc_gun", "cryo_gun", "laser_rifle"): shot("gun_" + g, 60, "820x")
        sh("xdotool mousedown 1"); time.sleep(1.0)
        if g in ("twin_wasp", "acid_gun", "disc_gun", "cryo_gun", "laser_rifle"): shot("fire_" + g, 60, "820x")
        time.sleep(.8); sh("xdotool mouseup 1"); time.sleep(.4)
        a = num(q("data get entity Tester SelectedItem.tag.Ammo")); hp = [num(q(f"data get entity @e[tag=t,limit=1,sort=nearest,x=0.5,y=201,z=6.5] Health"))]; left = q("execute if entity @e[tag=t,nbt={Health:50.0f}]")
        ok_("gun " + g, a is not None and a < ammo and (hp[0] is None or hp[0] < 50 or "count: 3" not in left), f"ammo {ammo}->{a} hp {hp} left {left}")
    clear(); hold("air")
    # armour
    sets = ["scrapper", "hunter", "spiked", "ironclad", "shock", "emberplate", "voidplate"]
    for i, s in enumerate(sets): q(f"summon armor_stand {-4.5+i*1.5} 201 5.5 {{Rotation:[180f,0f],ShowArms:1b,ArmorItems:[{{id:\"deadhorizon:{s}_boots\",Count:1b}},{{id:\"deadhorizon:{s}_leggings\",Count:1b}},{{id:\"deadhorizon:{s}_chestplate\",Count:1b}},{{id:\"deadhorizon:{s}_helmet\",Count:1b}}]}}")
    run("tp Tester 0.5 201 0.5 0 6", 2); shot("armour", 72)
    clear(); run("effect clear Tester resistance"); run("effect clear Tester saturation")
    def wear(s):
        for sl, p in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots")): q(f"item replace entity Tester armor.{sl} with " + (f"minecraft:{s}_{p}" if s in ("diamond", "netherite", "iron") else f"deadhorizon:{s}_{p}" if s != "air" else "air"))
        time.sleep(.8)
    for s in ["air", "iron", "diamond", "netherite"] + sets:
        wear(s); q("effect give Tester instant_health 1 10"); time.sleep(1.2); q("summon deadhorizon:runner 0.5 201 3.5 {NoAI:1b,Tags:[t]}"); h0 = num(q("data get entity Tester Health")); q("damage Tester 14 minecraft:mob_attack by @e[tag=t,limit=1]"); time.sleep(.4)
        print("BITE", s, "lost", round(h0 - num(q("data get entity Tester Health")), 2), "zombie", num(q("data get entity @e[tag=t,limit=1] Health")), flush=True); q("kill @e[tag=t]"); time.sleep(.8)
    q("effect give Tester instant_health 1 10"); time.sleep(.6); q("damage Tester 500 minecraft:mob_attack"); time.sleep(.6); h = num(q("data get entity Tester Health")); ok_("void saves", h and h > 5, h); shot("revived", 60, "820x")
    wear("emberplate"); q("effect give Tester instant_health 1 10"); q("fill -1 201 -1 2 201 2 lava"); time.sleep(4); h = num(q("data get entity Tester Health")); ok_("lava walk", h and h >= 19, h); q("fill -1 201 -1 2 201 2 air"); wear("air")
    run("effect give Tester resistance 99999 4 true"); run("effect give Tester saturation 99999 1 true")
    # tools
    def dig(t, sec, fx=None): hold("deadhorizon:" + t); run("tp Tester 0.5 201 0.5 0 0", .5); sh("xdotool mousedown 1"); time.sleep(sec / 2); fx and shot(fx, 60, "820x"); time.sleep(sec / 2); sh("xdotool mouseup 1"); time.sleep(.6)
    n = lambda b: int((re.findall(r"count: (\d+)", q(f"execute if blocks -3 201 3 3 209 5 -3 230 3 all")) or [0])[0])
    left = lambda x0, y0, z0, x1, y1, z1, b: sum("passed" in q(f"execute if block {x} {y} {z} {b}").lower() for x in range(x0, x1 + 1) for y in range(y0, y1 + 1) for z in range(z0, z1 + 1))
    q("fill -2 201 2 2 205 2 stone"); dig("drill", 1.6); l = left(-1, 201, 2, 1, 203, 2, "stone"); ok_("drill 3x3", l == 0, f"stone left {l}"); q("fill -2 201 2 2 205 2 air")
    q("fill 0 201 2 0 209 2 oak_log"); q("fill 1 208 2 3 208 2 oak_log[axis=x]"); dig("chainsaw", 1.8); l = left(0, 201, 2, 0, 209, 2, "oak_log"); ok_("chainsaw tree", l == 0, f"logs left {l}"); q("fill 0 201 2 3 209 2 air")
    q("fill -2 201 2 2 205 2 dirt"); dig("army_shovel", 1.4); l = left(-1, 201, 2, 1, 203, 2, "dirt"); ok_("shovel 3x3", l == 0, f"dirt left {l}"); q("fill -2 201 2 2 205 2 air"); q("kill @e[type=item]"); run("clear Tester")
    q("fill -1 201 2 1 203 3 iron_ore"); dig("void_pickaxe", 1.4); l = left(-1, 201, 2, 1, 203, 3, "iron_ore"); r = q("clear Tester raw_iron 0"); ok_("void vein", l == 0 and "18" in r, f"ore left {l} {r}"); run("clear Tester")
    q("setblock 0 202 2 iron_ore"); dig("ember_pickaxe", 1.2); time.sleep(1); q("tp @e[type=item] Tester"); time.sleep(1.5); r = q("clear Tester iron_ingot 0"); ok_("ember smelts", "1" in r and "No" not in r, r)
    q("fill -2 200 1 2 200 4 farmland[moisture=7]"); q("fill -2 201 1 2 201 4 wheat[age=7]"); hold("deadhorizon:big_scythe"); run("tp Tester 0.5 201 0.5 0 40", .5); click(3); time.sleep(.5); l = left(-2, 201, 1, 2, 201, 4, "wheat[age=0]"); ok_("scythe", l >= 6, f"sown again {l}"); q("fill -2 200 1 2 201 4 air"); q("fill -2 200 1 2 200 4 stone")
    q("fill -3 201 16 3 212 18 stone"); hold("deadhorizon:grapple"); run("tp Tester 0.5 201 0.5 0 -32", .6); click(3); time.sleep(.5); shot("grapple", 60, "820x"); time.sleep(2.5); r = q("data get entity Tester Pos"); y = float(re.findall(r"\[(-?[\d.]+)d, (-?[\d.]+)d", r)[0][1]); ok_("grapple", y > 206 or "16" in r, r[-60:])
    q("fill -3 201 16 3 212 18 air"); arena(); run("clear Tester")
    # bags
    q("give Tester deadhorizon:backpack{Items:[{Slot:0b,id:\"minecraft:diamond\",Count:7b},{Slot:26b,id:\"minecraft:apple\",Count:3b}]}"); q("give Tester copper_ingot 16"); q("give Tester deadhorizon:cloth 30"); q("give Tester iron_ingot 16")
    print(run("execute as Tester run deadhorizon make backpack_copper")); r = q("data get entity Tester Inventory"); ok_("bag upgrade keeps items", "backpack_copper" in r and "minecraft:diamond" in r and "minecraft:apple" in r, r[:400])
    print(run("execute as Tester run deadhorizon make backpack_iron")); r = q("data get entity Tester Inventory"); ok_("bag upgrade twice", "backpack_iron" in r and "minecraft:diamond" in r)
    run("clear Tester")
    for b in ("backpack", "backpack_gold", "backpack_netherite"):
        run("tp Tester 0.5 201 0.5 0 -20"); hold(f"deadhorizon:{b}{{Items:[{{Slot:0b,id:\"minecraft:diamond\",Count:7b}},{{Slot:26b,id:\"minecraft:apple\",Count:3b}}]}}"); click(3); time.sleep(1.2); shot("bag_" + b, 68)
        if b == "backpack_netherite":
            q("item replace entity Tester inventory.0 with minecraft:emerald 5"); time.sleep(.6); sh("xdotool keydown shift"); sh("xdotool mousemove 500 470 click 1"); sh("xdotool keyup shift"); time.sleep(.8)
        key("Escape"); time.sleep(.5); r = q("data get entity Tester SelectedItem"); ok_(b + " saved", "diamond" in r and "apple" in r, r[:300])
    hold("air"); run("tp Tester 0.5 201 0.5 0 0")
    for i, (it, c) in enumerate((("deadhorizon:scrap", 60), ("deadhorizon:steel_ingot", 40), ("deadhorizon:a5_sentinel{Ammo:30}", 1), ("minecraft:cooked_beef", 20), ("deadhorizon:medkit", 2), ("deadhorizon:chainsaw", 1))): q(f"item replace entity Tester hotbar.{i} with {it} {c}")
    q("effect clear Tester"); q("damage Tester 14 minecraft:generic"); q("xp add Tester 300"); key("3"); time.sleep(1.2); shot("hud_hurt", 75); q("effect give Tester instant_health 1 5"); time.sleep(1); wear("ironclad"); time.sleep(1); shot("hud", 75)
    key("e"); time.sleep(1); shot("inventory", 72); key("Escape")
    for bl, nm in (("scrap_bench", "bench"), ("gun_bench", "gunbench"), ("chest", "chest"), ("furnace", "furnace"), ("crafting_table", "table")):
        q(f"setblock 0 202 2 " + ("deadhorizon:" if "bench" in bl else "") + bl); time.sleep(.4); click(3); time.sleep(1.4); shot("ui_" + nm, 72)
        if nm == "gunbench": sh("xdotool mousemove 560 158 click 1"); time.sleep(1); shot("ui_upgrade", 72); key("Escape")
        key("Escape"); time.sleep(.4); sh("xdotool mousemove 640 360")
    q("setblock 0 202 2 air"); key("k"); time.sleep(1.5); shot("ui_recipes", 72); key("Escape"); key("Escape"); shot("ui_menu", 65); key("Escape"); key("o"); time.sleep(1); shot("ui_options", 68); key("Escape")
if "b" in PART and "p" not in PART:
    run("gamemode survival Tester"); run("effect give Tester resistance 99999 4 true"); run("effect give Tester saturation 99999 1 true"); run("time set 6000"); core()
    if "2" in PART:
        subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); print("buddy", joined("Buddy")); time.sleep(15); run("effect give Buddy resistance 99999 4 true"); run("tp Buddy Tester")
    st = run("deadhorizon status"); 
    if "core level" not in st or "state" not in st: print("??")
    run("deadhorizon corelevel 3"); shot("core_placed", 60, "820x")
    run("gamerule doDaylightCycle true"); run("time set 12990"); time.sleep(3); st = run("deadhorizon status"); ok_("night starts", "round 1" in st, st)
    begin = time.time(); lastr = 0; peak = 0; shots_ = set(); hold("deadhorizon:laser_rifle{Ammo:180}")
    while time.time() - begin < 420:
        st = q("deadhorizon status"); m = re.search(r"state (\w+), round (\d+), waiting (\d+), alive (-?\d+)", st)
        if not m: print("??", st[:200]); time.sleep(2); continue
        s_, r_, w_, al = m[1], int(m[2]), int(m[3]), int(m[4]); peak = max(peak, al)
        if r_ != lastr or s_ == "IDLE": print(f"[{int(time.time()-begin)}s] {s_} round {r_} waiting {w_} alive {al} | {q('time query daytime')}", flush=True); lastr = r_
        if s_ == "SPAWNING" and r_ not in shots_ and r_ in (1, 2, 5): shots_.add(r_); time.sleep(1.2 if r_ != 2 else 4); shot(f"round_{r_}", 75); run("deadhorizon corehp 7000", .1)
        if s_ == "CLEANUP":
            if r_ == 5 and "b5" not in shots_: shots_.add("b5"); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=!player,type=!item,nbt={DhElite:1b},limit=1]"); time.sleep(1); shot("leader", 70); print(q("data get entity @e[nbt={DhElite:1b},limit=1] Health"))
            q("kill @e[type=!player,type=!item]")
        if s_ == "IDLE": lastr = 7 if "dawn" in shots_ else 0; break
        if r_ >= 7 and "dawn" not in shots_: shots_.add("dawn"); time.sleep(12); run("time set 22950"); time.sleep(4); shot("dawn", 72); print(q("execute if entity @e[type=item]"))
        time.sleep(1)
    st = run("deadhorizon status"); ok_("rounds until dawn", lastr >= 7 and "IDLE" in st, f"rounds {lastr} peak alive {peak} {st}")
    print(run("forge tps")); run("gamerule doDaylightCycle false"); run("time set 6000"); run("kill @e[type=!player]")
    # what a night looks like when nobody shoots, and what that costs the server
    run("time set 14000"); run("deadhorizon night"); time.sleep(75); print("ALIVE", q("deadhorizon status")); print(run("forge tps")); shot("horde", 72); run("deadhorizon stop"); run("time set 6000")
if "p" in PART:
    run("gamemode survival Tester"); run("effect give Tester resistance 99999 4 true"); core(); run("deadhorizon corelevel 3"); run("deadhorizon stop"); run("time set 6000"); flat("58 0 40"); run("execute as Tester at @s run tp @s ~ ~ ~ 0 0", 1); key("2"); q("kill @e[type=!player]")
    P = q("data get entity Tester Pos"); px, py, pz = [float(v) for v in re.findall(r"(-?[\d.]+)d", P)[:3]]
    for j in range(7): q(f"summon deadhorizon:survivor {px+j-3} {py} {pz+4} {{DhJob:{j},DhState:2,NoAI:1b,Tags:[p{j}],CustomName:'{{\"text\":\"P{j}\"}}',Rotation:[180f,0f]}}")
    run(f"tp Tester {px} {py} {pz} 0 8", 2); shot("people", 74)
    def by(j): q(f"execute at @e[tag=p{j},limit=1] run tp Tester ~ ~ ~-1.8 0 10"); time.sleep(.6)
    by(2); hold("deadhorizon:laser_rifle{Ammo:50}"); click(3); time.sleep(.6); r = q("data get entity @e[tag=p2,limit=1] HandItems"); ok_("guard takes gun", "laser_rifle" in r, r[:200])
    hold("deadhorizon:battery 5"); click(3); time.sleep(.5); r = q("data get entity @e[tag=p2,limit=1] DhRounds"); ok_("guard takes ammo", (num(r) or 0) >= 300, r)
    hold("deadhorizon:ironclad_chestplate"); click(3); time.sleep(.5); r = q("data get entity @e[tag=p2,limit=1] ArmorItems"); ok_("guard wears armour", "ironclad" in r, r[:200]); shot("guard", 72)
    q("tag @e[tag=p2] add gd"); q(f"summon deadhorizon:walker {px} {py} {pz+8} {{Tags:[z]}}"); time.sleep(6); r = q("data get entity @e[tag=p2,limit=1] DhRounds"); print("guard rounds after fight", r, q("execute if entity @e[tag=z]"))
    for j in range(7): q(f"data merge entity @e[tag=p{j},limit=1] {{NoAI:0b}}")
    hold("air"); q("effect give Tester night_vision 9999 0 true")
    q("effect give Tester invisibility 999 0 true"); run("gamemode spectator Tester"); q(f"execute at @e[tag=p2,limit=1] run summon deadhorizon:runner ~ ~ ~9 {{Tags:[z]}}"); q(f"execute at @e[tag=p2,limit=1] run summon deadhorizon:runner ~2 ~ ~9 {{Tags:[z]}}"); time.sleep(5); r = q("data get entity @e[tag=p2,limit=1] DhRounds"); z = q("execute if entity @e[tag=z]"); ok_("guard shoots with the gift", (num(r) or 999) < 350, r + " | " + z); shot("guard_fight", 72)
    q("execute at @e[tag=p4,limit=1] run fill ~-3 ~ ~-3 ~3 ~ ~3 wheat[age=7] replace air"); q("execute at @e[tag=p4,limit=1] run fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 farmland[moisture=7]"); q("execute at @e[tag=p4,limit=1] run fill ~-3 ~ ~-3 ~3 ~ ~3 wheat[age=7] replace air"); time.sleep(45); r = q("execute if entity @e[type=item]"); print("farmer", q("data get storage x") and "", q("deadhorizon status")[:60]); run("gamemode survival Tester"); q("execute at @e[type=deadhorizon:survivor,limit=1] run tp Tester ~ ~ ~")
    # the treasure box
    run("kill @e[type=!player]"); q(f"setblock {int(px)} {int(py)} {int(pz)+2} deadhorizon:strongbox"); run(f"tp Tester {px} {py} {pz} 0 30", .8); click(3); time.sleep(2); shot("strongbox", 72); r = q("execute if entity @e[nbt={DhElite:1b}]"); ok_("keeper wakes", "passed" in r, r)
    q("kill @e[type=!player,type=!item]"); time.sleep(3); r = q("execute if entity @e[type=item]"); ok_("box opens", "count" in r, r); shot("treasure", 72)
if "c" in PART:
    run("gamemode survival Tester"); run("effect give Tester resistance 99999 4 true"); run("effect give Tester saturation 99999 1 true"); core(); run("deadhorizon corelevel 5")
    if "r" not in PART:
        arena("grass_block"); hold("deadhorizon:architect_book"); run("tp Tester 0.5 201 0.5 0 -40", .8); click(3); time.sleep(1.5); shot("book", 76); sh("xdotool mousemove 400 430 click 1"); time.sleep(1); shot("book2", 72); key("Escape")
        ids = ["cabin", "wall", "gate", "tower", "store", "house", "farm", "bunker", "nest", "fort"]
        for i, n_ in enumerate(ids):
            run("clear Tester"); arena("grass_block"); q("kill @e[type=item]")
            run("gamemode " + ("survival" if n_ == "cabin" else "creative") + " Tester")
            for it, c in (("oak_planks", 448), ("cobblestone", 192), ("glass", 40), ("iron_ingot", 60), ("white_wool", 20), ("wheat_seeds", 90), ("deadhorizon:steel_door", 3), ("deadhorizon:sentry", 2), ("deadhorizon:spikes", 9), ("deadhorizon:sandbags", 6)): q(f"give Tester {it} {c}")
            hold(f"deadhorizon:architect_book{{Design:{i}}}"); zz = -20 if n_ == "fort" else -4; run(f"tp Tester 0.5 201 {zz}.5 0 28", 1.4)
            if n_ in ("cabin", "tower", "fort"): shot("ghost_" + n_, 74)
            c0 = q("clear Tester cobblestone 0") + q("clear Tester oak_planks 0"); click(3); time.sleep(1.5); c1 = q("clear Tester cobblestone 0") + q("clear Tester oak_planks 0"); time.sleep(15 if n_ != "fort" else 26)
            run(f"tp Tester {14 if n_ != 'fort' else 20} {210 if n_ != 'fort' else 218} {-10 if n_ != 'fort' else -18} 40 32"); run("gamemode creative Tester"); q("execute as Tester run fly") if False else None; time.sleep(.3); run(f"tp Tester {12 if n_ != 'fort' else 19} {211 if n_ != 'fort' else 220} {-10 if n_ != 'fort' else -22} {40} {34}", .4); shot("built_" + n_, 74); run("gamemode survival Tester"); print("BUILD", n_, c0, "=>", c1, flush=True); ok_("build " + n_, c0 != c1 or "passed" in q(f"execute if blocks -9 201 {zz} 9 209 {zz+16} -9 240 {zz} all").replace("Test failed", ""), "")
    # other worlds and the map
    run("gamemode creative Tester"); run("tp Tester 0 200 0"); time.sleep(3); run("execute positioned 0 0 0 positioned over motion_blocking run tp Tester ~ ~2 ~"); time.sleep(12); key("m"); time.sleep(2); shot("map_overworld", 76); key("Escape")
    run("execute in the_nether run tp Tester 0 80 0"); time.sleep(4); q("execute in the_nether run fill -2 78 -2 2 82 2 air"); time.sleep(16); shot("nether_hud", 66, "820x"); key("m"); time.sleep(2.5); shot("map_nether", 76); key("Escape")
    run("execute in the_end run tp Tester 40 70 0"); time.sleep(14); key("m"); time.sleep(2); shot("map_end", 76); key("Escape"); run("execute in overworld run tp Tester 0 150 0"); time.sleep(5)
    for s in ("church_big", "hospital_big", "stadium_big"): print(run(f"execute at Tester run locate structure deadhorizon:{s}"))
    for n_, bx, bz in (("church_big", 23, 25), ("hospital_big", 27, 22), ("stadium_big", 33, 30), ("police_big", 21, 19)):
        m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", q(f"execute at Tester run locate structure deadhorizon:{n_}"))
        if not m: print("NOT FOUND", n_); continue
        x, z = int(m[1]) + bx, int(m[2]) + bz; run("gamemode spectator Tester"); run(f"tp Tester {x} 170 {z}"); time.sleep(14); look(x, z, 34, 38, 24, "place_" + n_, 9, 4); print(n_, q(f"execute positioned {x} 80 {z} run execute if entity @e[type=!player,distance=..70]"))
    run("gamemode survival Tester"); run("time set 14000"); time.sleep(6); shot("night", 72)

if "d" in PART:
    run("effect give Tester resistance 99999 4 true"); run("gamemode spectator Tester"); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", run("execute at Tester run locate structure deadhorizon:undercity")); lx, lz = int(m[1]), int(m[2])
    run("gamemode survival Tester"); hold("deadhorizon:old_map"); t0 = time.time(); click(3); time.sleep(3); shot("old_map", 70); run("gamemode spectator Tester")
    t0 = time.time(); run(f"tp Tester {lx} 140 {lz}"); time.sleep(25); print(run("forge tps"))
    # find the altars by floor: the structure may be turned, so look for them
    r = run(f"execute positioned {lx} 0 {lz} run locate structure deadhorizon:undercity"); alt = {}
    ent = q("data get entity Tester Pos")
    for f in (1, 2, 3, 4): q(f"execute positioned {lx} 0 {lz} run kill @e[tag=mk{f}]")
    time.sleep(3); shot("deep_top", 72)
    d = run("deadhorizon deep"); print(d)
    for a in re.findall(r"floor (\d) at (-?\d+), (-?\d+), (-?\d+)", d): alt[int(a[0])] = tuple(map(int, a[1:]))
    en = re.search(r"entrance (-?\d+), (-?\d+), (-?\d+)", d); ex, ey, ez = map(int, en.groups()); run(f"tp Tester {ex+26} {ey+16} {ez+26} facing {ex} {ey} {ez}", 5); shot("deep_entrance", 74)
    ok_("four altars", len(alt) == 4, alt); run("gamemode creative Tester"); run("effect give Tester night_vision 99999 0 true")
    for f in sorted(alt):
        x, y, z = alt[f]; run("gamemode spectator Tester"); run(f"tp Tester {x+4} {y+5} {z+6} facing {x} {y} {z}", 5); shot(f"deep_{f}_hall", 74); print("sleepers", q(f"execute positioned {x} {y} {z} run execute if entity @e[type=!player,type=!item,distance=..60]"))
        q(f"execute positioned {x} {y} {z} run kill @e[type=!player,distance=..14]"); run("gamemode survival Tester"); run(f"tp Tester {x+.5} {y} {z+2.6} 180 25", 4); shot(f"deep_{f}_title", 70); hold("air"); click(3); time.sleep(1.5); st = q(f"execute if block {x} {y} {z} deadhorizon:seal_altar[stage=1]"); ok_(f"floor {f} guardian", "passed" in st, st); run("gamemode spectator Tester"); q(f"execute as Tester at @s run tp @s ~ ~2 ~3 facing entity @e[type=deadhorizon:{['butcher','broodmother','patient_zero','deep_king'][f-1]},limit=1,sort=nearest]"); time.sleep(1.2); shot(f"deep_{f}_boss", 76)
        g0 = q(f"execute if block {x} {y} {z} deadhorizon:seal_altar")
        if f == 4: run("gamemode survival Tester"); time.sleep(9); shot("king_fight", 74); print("king", q("data get entity @e[type=deadhorizon:deep_king,limit=1] Health"), q("data get entity Tester Health"))
        run("gamemode survival Tester"); q(f"tp Tester {x+.5} {y} {z+2.6}"); q("kill @e[type=!player,type=!item,distance=..60]"); q(f"execute positioned {x} {y} {z} run kill @e[type=!player,type=!item,distance=..60]"); time.sleep(5); st = q(f"execute if block {x} {y} {z} deadhorizon:seal_altar[stage=2]"); left_ = q(f"execute positioned {x} {y} {z} run fill ~-16 ~-1 ~-16 ~16 ~4 ~16 air replace deadhorizon:seal_gate"); ok_(f"floor {f} seal breaks", "passed" in st and ("No blocks" in left_), st + left_); print("drops", q(f"execute positioned {x} {y} {z} run execute if entity @e[type=item,distance=..20]"))
        if f == 4: r = q('execute if entity @e[type=item,nbt={Item:{id:"deadhorizon:abyss_cannon"}}]'); ok_("cannon drops", "passed" in r, r); shot("deep_4_after", 74)
    x, y, z = alt[4]; run("gamemode survival Tester"); hold("air"); run(f"tp Tester {x+.5} {y} {z+2.6} 180 25", 1); click(3); time.sleep(2); r = q("data get entity Tester Pos"); yy = float(re.findall(r"\[(-?[\d.]+)d, (-?[\d.]+)d", r)[0][1]); ok_("altar leads up", yy > y + 40, r)
    # the cannon
    run("gamemode survival Tester"); arena(); run("effect clear Tester night_vision"); clear()
    for i in range(14): q(f"summon deadhorizon:walker {(i%7)*1.6-4.5} 201 {13+i//7*3} {{Tags:[t]}}")
    hold('deadhorizon:abyss_cannon{Ammo:4,Rarity:4,Skin:"eclipse"}'); run("tp Tester 0.5 201 0.5 0 2", .5); shot("cannon", 74); click(1); time.sleep(1.6); shot("hole", 76); time.sleep(3); r = q("execute if entity @e[tag=t]"); a = num(q("data get entity Tester SelectedItem.tag.Ammo")); ok_("cannon clears", a == 3 and ("count" not in r or int(re.findall(r"count: (\d+)", r)[0]) < 8), f"{a} {r}")
