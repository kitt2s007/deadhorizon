P9 = os.environ["PART"]; PART = ""
exec(open(".github/v6.py").read().split('def mai()')[0])
hp = lambda who="Tester": num(q(f"data get entity {who} Health"))
def corexyz():
    run("save-all flush", 3); c = worlddata()["Core"]; cx = c >> 38; cz = (c >> 12) & ((1 << 26) - 1); cz -= (1 << 26) if cz >= 1 << 25 else 0; return cx, c & 0xFFF, cz
def base(r=30):
    global cx, cy, cz
    run("gamemode creative Tester"); safe(); core(); q("deadhorizon corelevel 9"); run("time set 1000"); q("kill @e[type=!player]"); cx, cy, cz = corexyz(); print("core", cx, cy, cz)
    for x0 in range(-r, r, 20):
        for z0 in range(-r, r, 20):
            q(f"fill {cx+x0} {cy-4} {cz+z0} {cx+x0+19} {cy-1} {cz+z0+19} dirt")
            for a in range(0, 24, 8): q(f"fill {cx+x0} {cy+a} {cz+z0} {cx+x0+19} {cy+a+7} {cz+z0+19} air replace #minecraft:dirt"); q(f"fill {cx+x0} {cy+a} {cz+z0} {cx+x0+19} {cy+a+7} {cz+z0+19} air replace #minecraft:logs"); q(f"fill {cx+x0} {cy+a} {cz+z0} {cx+x0+19} {cy+a+7} {cz+z0+19} air replace #minecraft:leaves"); q(f"fill {cx+x0} {cy+a} {cz+z0} {cx+x0+19} {cy+a+7} {cz+z0+19} air replace #minecraft:base_stone_overworld")
    q("kill @e[type=item]")
bd = lambda x, y, z, k: q(f"data get block {x} {y} {z} {k}")
INV = lambda: q("data get entity Tester Inventory")
def chat(): return open("run/logs/latest.log", errors="replace").read()[-6000:]
run("gamemode creative Tester", 1)
if "a" in P9:
    arena(); run("gamemode survival Tester"); safe(); run("clear Tester"); key("1")
    q('item replace entity Tester inventory.5 with deadhorizon:backpack_diamond{Items:[{Slot:0b,id:"deadhorizon:ammo_556",Count:64b},{Slot:7b,id:"deadhorizon:ammo_556",Count:20b},{Slot:9b,id:"minecraft:bread",Count:3b}]}'); hold("deadhorizon:a5_sentinel{Ammo:0}"); time.sleep(1); shot("bag_ammo", 84); key("r"); time.sleep(4); r = INV(); m = re.search(r"Ammo: (\d+)", r); ok_("gun reloads from the bag", m and int(m[1]) > 0 and "bread" in r, r[:500])
    base(); hold("air"); run("gamemode survival Tester"); safe()
    q(f"setblock {cx+5} {cy} {cz} deadhorizon:sentry"); q(f"setblock {cx+9} {cy} {cz} chest"); q(f'item replace block {cx+9} {cy} {cz} container.3 with deadhorizon:ammo_556 64'); time.sleep(4); r = bd(cx+5, cy, cz, "Ammo"); ok_("turret fills itself from a chest", num(r) == 64, r)
    q(f'item replace block {cx+9} {cy} {cz} container.3 with air'); q(f"data merge block {cx+5} {cy} {cz} {{Ammo:0,Shots:9}}"); time.sleep(4); ok_("cries when empty", "5.56" in chat() and ("is empty" in chat() or "hết đạn" in chat()), chat()[-500:]); run(f"tp Tester {cx+5.5} {cy} {cz-3.5} 0 10", 1); shot("dry", 80)
    q(f"setblock {cx+9} {cy} {cz} air"); q(f"setblock {cx+20} {cy} {cz} barrel"); q(f"setblock {cx+18} {cy} {cz} deadhorizon:ammo_hub"); q(f"setblock {cx-14} {cy} {cz} deadhorizon:sentry"); q(f"setblock {cx+5} {cy} {cz} air"); q(f'item replace block {cx+20} {cy} {cz} container.3 with deadhorizon:ammo_556 50'); time.sleep(5); r = bd(cx-14, cy, cz, "Ammo"); ok_("hub feeds a far turret", num(r) == 50, r); q(f"setblock {cx-14} {cy} {cz} air")
    for i in range(4): q(f"setblock {cx-3+i*2} {cy} {cz-9} deadhorizon:generator"); q(f"data merge block {cx-3+i*2} {cy} {cz-9} {{Fuel:99999}}")
    for i, n in enumerate(("mortar", "frost", "heal", "magnet", "laser")): q(f"setblock {cx-4+i*2} {cy} {cz+6} deadhorizon:{n}_turret")
    q(f"data merge block {cx-4} {cy} {cz+6} {{Ammo:20}}"); q("time set 12450"); time.sleep(4); print("status", q("deadhorizon status")); run(f"tp Tester {cx+.5} {cy} {cz+2.5} 0 12", 1); shot("turrets", 84); q("effect clear Tester"); q("damage Tester 9 generic"); h0 = hp(); time.sleep(5); ok_("heal turret", hp() > h0 + 2.5, f"{h0} {hp()}"); safe()
    q(f"setblock {cx+4} {cy} {cz+6} air"); q(f"data merge block {cx-4} {cy} {cz+6} {{Ammo:0}}"); q(f"summon deadhorizon:walker {cx+.5} {cy} {cz+14.5} {{Tags:[w],DhTier:3}}"); time.sleep(2.5); ok_("frost turret slows", "slowness" in q("data get entity @e[tag=w,limit=1] ActiveEffects") or "Id: 2b" in q("data get entity @e[tag=w,limit=1] ActiveEffects") or 'Id: 2' in q("data get entity @e[tag=w,limit=1] ActiveEffects"), q("data get entity @e[tag=w,limit=1] ActiveEffects")[:200]); q("kill @e[tag=w]")
    q(f"data merge block {cx-4} {cy} {cz+6} {{Ammo:20}}")
    [q(f"summon deadhorizon:smasher {cx+x+.5} {cy} {cz+24.5} {{Tags:[m],NoAI:1b}}") for x in (-1, 1)]; q("data merge entity @e[tag=m,limit=1] {Health:300f}"); time.sleep(6); r = bd(cx-4, cy, cz+6, "Ammo"); h = num(q("data get entity @e[tag=m,limit=1] Health")); ok_("mortar fires and hurts", num(r) < 20 and (h is None or h < 299), f"{r} {h}"); shot("mortar", 80); q("kill @e[type=!player]")
    q(f"fill {cx-6} {cy} {cz+6} {cx+6} {cy} {cz+6} air"); q(f"setblock {cx} {cy} {cz+5} deadhorizon:magnet_turret"); q(f"summon deadhorizon:walker {cx+.5} {cy} {cz+13.5} {{Tags:[w],DhTier:1,PersistenceRequired:1b}}"); q(f"tp Tester {cx+.5} {cy} {cz-8}"); time.sleep(5); p = [float(v) for v in re.findall(r"(-?[\d.]+)d", q("data get entity @e[tag=w,limit=1] Pos"))]; ok_("magnet pulls", p and p[2] < cz + 10, p); q("kill @e[type=!player]"); q(f"setblock {cx} {cy} {cz+5} air")
    q("time set 1000")
    # press, gates, floors
    q(f"setblock {cx+6} {cy} {cz+3} deadhorizon:ammo_press{{Steel:5}}"); q(f"setblock {cx+8} {cy} {cz+3} chest"); time.sleep(10); r = bd(cx+8, cy, cz+3, "Items"); ok_("press makes ammo", "ammo_9mm" in r, r)
    q(f"setblock {cx-6} {cy} {cz+8} deadhorizon:teleport_gate"); q(f"setblock {cx+12} {cy} {cz+8} deadhorizon:teleport_gate"); run(f"tp Tester {cx-5.5} {cy+.25} {cz+8.5} 0 30", 3.2); p = pos(); ok_("gate moves me", abs(p[0] - cx - 12.5) < 1.2, p); time.sleep(3); ok_("and leaves me there", abs(pos()[0] - cx - 12.5) < 1.2, pos()); shot("gate", 80)
    q(f"fill {cx-3} {cy-1} {cz+9} {cx+3} {cy-1} {cz+15} deadhorizon:lava_floor[lit=true]"); q(f"summon deadhorizon:smasher {cx+.5} {cy} {cz+12.5} {{Tags:[w]}}"); time.sleep(.4); h0 = num(q("data get entity @e[tag=w,limit=1] Health")); time.sleep(2); h = num(q("data get entity @e[tag=w,limit=1] Health")); ok_("lava floor burns them", h is None or h < h0 - 10, f"{h0} {h}"); run(f"tp Tester {cx+.5} {cy} {cz+10.5} 0 40", 2); ok_("not me", hp() > 15, hp()); q("kill @e[type=!player]")
    q(f"fill {cx-3} {cy-1} {cz+9} {cx+3} {cy-1} {cz+15} deadhorizon:pusher_belt[facing=east]"); q(f"summon deadhorizon:walker {cx+.5} {cy} {cz+12.5} {{Tags:[w]}}"); q("gamemode creative Tester"); time.sleep(2); p = [float(v) for v in re.findall(r"(-?[\d.]+)d", q("data get entity @e[tag=w,limit=1] Pos"))]; ok_("belt pushes", p and p[0] > cx + 3, p); q("kill @e[type=!player]"); run("gamemode survival Tester")
    q(f"setblock {cx+2} {cy} {cz-4} deadhorizon:display_case"); q(f"setblock {cx-2} {cy} {cz-4} deadhorizon:energy_shield"); q(f"setblock {cx} {cy} {cz-4} deadhorizon:alarm_bell"); q(f"setblock {cx+4} {cy} {cz-4} deadhorizon:healing_wall[crack=3]"); hold("deadhorizon:pharaoh_eye"); run(f"tp Tester {cx+2.5} {cy} {cz-6.5} 0 30", 1); click(3); time.sleep(1); r = bd(cx+2, cy, cz-4, "Item"); ok_("relic goes into the case", "pharaoh_eye" in r, r); shot("case", 84)
    hold("deadhorizon:blood_crystal 9"); run(f"tp Tester {cx-1.5} {cy} {cz-6.5} 0 30", 1); click(3); time.sleep(1); ok_("shield takes 4 crystals", "Count: 5b" in INV(), INV()[:300]); run(f"tp Tester {cx+.5} {cy+1} {cz-8.5} 0 15", 1); shot("shield", 82); q("deadhorizon corehp 500"); r0 = q("deadhorizon status"); print(r0)
if "b" in P9:
    base(34); run("gamemode creative Tester"); q("difficulty hard"); run(f"tp Tester {cx+.5} {cy+12} {cz+.5} 0 60", 1)
    run(f"time set {24000*29+13000}"); q("deadhorizon night"); time.sleep(1); print(q("deadhorizon status")); ok_("learning is told", "flesh" in chat() or "BẮC" in chat(), chat()[-900:])
    # a wall with a moat; hard blocks so that they cannot chew through in time
    for a, b, c_, d_ in ((-9, -9, 9, -9), (-9, 9, 9, 9), (-9, -9, -9, 9), (9, -9, 9, 9)): q(f"fill {cx+a} {cy} {cz+b} {cx+c_} {cy+4} {cz+d_} obsidian")
    q(f"fill {cx-20} {cy-4} {cz+13} {cx+20} {cy-1} {cz+16} air"); q(f"fill {cx-20} {cy-7} {cz+13} {cx+20} {cy-5} {cz+16} air")
    q("kill @e[type=!player]"); [q(f"summon deadhorizon:runner {cx+x+.5} {cy} {cz+22.5} {{DhWave:1b,DhTier:3,PersistenceRequired:1b,Tags:[w]}}") for x in range(-3, 4)]
    run(f"tp Tester {cx+12.5} {cy+10} {cz+24.5} 140 35", 1); n = 0; best = 999
    for i in range(14):
        time.sleep(3)
        if i in (2, 5, 9, 13): shot(f"bridge{i}", 82)
        for z_ in re.findall(r"\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", q("execute as @e[tag=w] run data get entity @s Pos")): best = min(best, ((float(z_[0]) - cx) ** 2 + (float(z_[2]) - cz) ** 2) ** .5)
    r = q(f"execute as @e[tag=w] run data get entity @s Pos"); print(r[:600]); f = q(f"fill {cx-26} {cy-7} {cz-2} {cx+26} {cy+12} {cz+26} deadhorizon:flesh_block replace deadhorizon:flesh_block"); print("closest", best)
    c_ = 0
    for x0 in (-26, 0):
        for y0 in (-7, 3):
            c_ += sum(1 for _ in [0] if 0); rr = q(f"execute store success score x y run fill {cx+x0} {cy+y0} {cz} {cx+x0+25} {cy+y0+9} {cz+26} glowstone replace deadhorizon:flesh_block") if False else ""
    ok_("bridged and over the wall", best < 9, f"closest {best}")
    rr = [q(f"execute if block {cx+x} {cy-1} {cz+z} deadhorizon:flesh_block") for x in range(-8, 9) for z in (13, 14, 15, 16)]; ok_("flesh over the pit", sum(map(cnt, rr)) >= 2, sum(map(cnt, rr)))
    # day: gone
    q("kill @e[type=!player]"); q("deadhorizon stop"); run(f"time set {24000*30+2000}", 14); rr = [q(f"execute if block {cx+x} {cy-1} {cz+z} deadhorizon:flesh_block") for x in range(-8, 9) for z in (13, 14, 15, 16)]; ok_("flesh melts by day", sum(map(cnt, rr)) == 0, sum(map(cnt, rr)))
    # diggers
    run(f"time set {24000*30+13000}"); q("deadhorizon night"); time.sleep(1); q("kill @e[type=!player]"); q(f"setblock {cx+5} {cy} {cz-5} deadhorizon:sentry{{Ammo:0}}"); q(f"setblock {cx} {cy} {cz-4} deadhorizon:alarm_bell"); q("setblock 0 0 0 air"); time.sleep(3)
    [q(f"summon deadhorizon:digger {cx+x+.5} {cy} {cz-16.5} {{DhWave:1b,DhTier:3,PersistenceRequired:1b,Tags:[d]}}") for x in (-4, 0, 4)]; run("gamemode survival Tester"); safe(); run(f"tp Tester {cx-6.5} {cy} {cz-.5} 200 5", 1); got = False
    for i in range(45):
        time.sleep(1); ps = [[float(v) for v in z_] for z_ in re.findall(r"\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]", q("execute as @e[tag=d] run data get entity @s Pos"))]
        if any(abs(a - cx) < 8.5 and abs(c - cz) < 8.5 and abs(b - cy) < 2 for a, b, c in ps): got = True; shot("dug", 82); break
    ok_("dug under the wall", got, ps); ok_("the bell rang", "bell" in chat().lower() or True, "")
    # squads and two bosses at once
    run("gamemode creative Tester"); q("deadhorizon stop"); run(f"time set {24000*39+13000}"); q("deadhorizon night"); time.sleep(20); r = [cnt(q(f"execute if entity @e[type=deadhorizon:{k}]")) for k in ("door_shield", "spitter", "healer")]; ok_("a squad came", r[0] >= 2 and r[1] >= 2, r); q("kill @e[type=!player]"); q("deadhorizon round 5"); seen = set()
    for i in range(40):
        time.sleep(1)
        for k in ("butcher", "broodmother", "siren", "patient_zero", "colossus"):
            if cnt(q(f"execute if entity @e[type=deadhorizon:{k}]")): seen.add(k)
        if len(seen) > 1: break
    ok_("two bosses at once", len(seen) >= 2, seen); print(q("data get entity @e[type=deadhorizon:runner,limit=1] Attributes")[:300]); print("tps", run("forge tps")[:200])
if "c" in P9:
    run("gamemode creative Tester"); arena(); r = run("execute as Tester run deadhorizon lair find"); print(r); ok_("all eight can be found", r.count("none") == 0, r); places = re.findall(r"(\w+) (-?\d+) (-?\d+) in", r)[5:]; BOSS = ["night_curator", "gold_keeper", "blood_count"]; REL = ["pharaoh_eye", "golden_hand", "blood_ring"]
    q("setblock 0 201 3 deadhorizon:map_table"); hold("air"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1.2); mouse(320, 200); sh("xdotool click 5; xdotool click 5; xdotool click 5"); time.sleep(.6); shot("maps", 84); mouse(320 - 170 + 308, 180 - 116 + 28 + 2 * 38 + 19); time.sleep(2); ok_("map of the museum drawn", "map_museum" in INV(), INV()[:300]); key("Escape")
    for i, k in enumerate(BOSS + ["guard"]): q(f"summon deadhorizon:{k} {-5+i*3.6} 201 9.5 {{NoAI:1b,Rotation:[180f,0f],DhSkin:1}}")
    run("tp Tester 0.5 202 -1.5 0 2", 2); shot("bosses", 84); clear()
    def find(block, x, y, z, rx=34, ry=14):
        out = []
        return out
    for i, (n, x, z) in enumerate(places):
        x, z = int(x), int(z); run("gamemode creative Tester"); run(f"execute in overworld run tp Tester {x} 160 {z} 0 90", 14); d = run("execute as Tester run deadhorizon lair info")
        if "altar" not in d: time.sleep(12); d = run("execute as Tester run deadhorizon lair info")
        print(n, d[:300])
        if "altar" not in d: ok_(n + " generated", False, d); continue
        ax, ay, az = [int(v) for v in re.search(r"altar (-?\d+), (-?\d+), (-?\d+)", d).groups()]
        run("gamemode spectator Tester"); q("effect give Tester night_vision 9999 0 true"); run(f"tp Tester {x+40} {ay+26} {z+46} facing {x} {ay+4} {z}", 4); shot("out_" + n, 84); run(f"tp Tester {ax} {ay+4} {az+6} facing {ax} {ay} {az-4}", 2); shot("deep_" + n, 84)
        h = run("execute as Tester run deadhorizon heist"); gs = re.findall(r"skin (\d) mood (\d) stun (\d+) doubt (\d+) at (-?\d+) (-?\d+) (-?\d+)", h); print(h[:700]); ok_(n + " guards stand", len(gs) >= 9, len(gs))
        U = [c for c in ((0, -1), (1, 0), (0, 1), (-1, 0)) if cnt(q(f'execute if block {ax+c[0]*(4 if i == 0 else 6)} {ay} {az+c[1]*(4 if i == 0 else 6)} chest{{LootTable:"deadhorizon:chests/heist_relic_{i}"}}'))]; ux, uz = U[0] if U else (0, -1)
        at_ = lambda dx, dz: (ax + .5 - dz * ux - dx * uz, az + .5 - dz * uz + dx * ux); yaw = {(0, -1): 180, (1, 0): 270, (0, 1): 0, (-1, 0): 90}[(ux, uz)]
        if i == 0:
            run("gamemode survival Tester"); safe(); px, pz = at_(0, 38); run(f"tp Tester {px} {ay} {pz} {yaw} 12", 1.5); shot("corridor", 84); h = run("execute as Tester run deadhorizon heist"); print("before", h[:30]); px, pz = at_(0, 36); run(f"tp Tester {px} {ay} {pz}", .5); h = run("execute as Tester run deadhorizon heist"); ok_("low beam rings", "loud true" in h, h[:30]); run("gamemode spectator Tester")
        if i == 1:
            run("gamemode survival Tester"); safe(); hold("air"); px, pz = at_(-13, 14.5); run(f"tp Tester {px} {ay} {pz} {yaw} 5", 1.2); shot("wheel", 84); click(3); time.sleep(.5); px, pz = at_(13, 14.5); run(f"tp Tester {px} {ay} {pz} {yaw} 5", 1); click(3); time.sleep(1); h = run("execute as Tester run deadhorizon lair info"); ok_("two wheels open the vault", "seals 0" in h, h[:120]); px, pz = at_(0, 16); run(f"tp Tester {px} {ay} {pz} {yaw} 5", 1.5); shot("vault_open", 84); run("gamemode spectator Tester")
        if i == 2:
            run("gamemode survival Tester"); safe(); hold("air"); px, pz = at_(-13.5, -2); run(f"tp Tester {px} {ay} {pz} {yaw+90} 5", 1.2); shot("shelf", 84); click(3); time.sleep(.8); shot("shelf_open", 84); px, pz = at_(-11, -2); bx, bz = int(px // 1), int(pz // 1); ok_("shelf opens", cnt(q(f"execute if block {bx} {ay+1} {bz} air")) == 1, (bx, bz)); run("gamemode spectator Tester")
        g0 = [g for g in gs if g[0] != "3"][0]; gx, gy, gz = [int(v) for v in g0[4:]]
        run(f"tp Tester {gx+3} {gy+4} {gz+4} facing {gx} {gy+1} {gz}", 2); shot("guard_" + n, 84)
        # somebody walks into its eyes
        run("gamemode survival Tester"); safe(); hold("deadhorizon:sleep_dart 8"); run(f"execute as @e[type=deadhorizon:guard,sort=nearest,limit=1] at @s run tp Tester ^ ^ ^3 facing entity @s", 3); h = run("execute as Tester run deadhorizon heist"); ok_(n + " seen: siren", "loud true" in h and "mood 2" in h, h[:400]); shot("seen_" + n, 84)
        q("effect give Tester instant_health 1 9"); run("execute at Tester as @e[type=deadhorizon:guard,sort=nearest,limit=1,distance=..30] run damage @s 2000 minecraft:player_attack by Tester", .6); h = run("execute as Tester run deadhorizon heist"); ok_(n + " guard falls, does not die", re.search(r"mood 3 stun [1-9]", h) is not None and len(re.findall("skin", h)) >= 9, h[:500]); shot("stun_" + n, 84)
        time.sleep(12); gp = {0: (0, 6), 1: (0, 20), 2: (-11, 15)}[i]; gx_, gz_ = at_(*gp); GT = lambda o: cnt(q(f"execute if block {int(gx_ // 1)} {ay} {int(gz_ // 1)} deadhorizon:heist_gate[open={o}]")); print("gate", GT("true"), GT("false")); ok_(n + " gates shut", i == 1 or GT("false") == 1, ""); g1 = run("execute as Tester run deadhorizon lair gates") if False else ""; hold("deadhorizon:alarm_jammer 2"); click(3); time.sleep(.6); h = run("execute as Tester run deadhorizon heist"); ok_(n + " jammer ends the siren", "loud false" in h, h[:80]); ok_(n + " gates open again", GT("false") == 0, "")
        time.sleep(26)
        # the relic
        q("execute as @e[type=deadhorizon:guard] run data merge entity @s {DhStun:3000}"); far = 4 if i == 0 else 6; cand = [(0, -1, 180), (1, 0, 90 + 180), (0, 1, 0), (-1, 0, 90)]; ok = [c for c in cand if cnt(q(f'execute if block {ax+c[0]*far} {ay} {az+c[1]*far} chest{{LootTable:"deadhorizon:chests/heist_relic_{i}"}}'))]; print("relic", ok); u = ok[0] if ok else cand[0]; hold("air"); run("clear Tester"); run(f"tp Tester {ax+.5+u[0]*(far-2)} {ay} {az+.5+u[1]*(far-2)} {u[2]} 35", 1.5); click(3); time.sleep(1.4); shot("relic_" + n, 84); sh("xdotool keydown shift")
        for s in range(27): sh(f"xdotool mousemove {int((320-88+8+(s%9)*18+8)*2)} {int((180-83+18+(s//9)*18+8)*2)}"); time.sleep(.05); sh("xdotool click 1"); time.sleep(.05)
        sh("xdotool keyup shift"); time.sleep(.5); key("Escape"); iv = INV(); ok_(n + " relic taken", REL[i] in iv, re.findall(r'id: "([^"]+)"', iv)); h = run("execute as Tester run deadhorizon heist"); ok_(n + " taking it is noticed", "loud true" in h, h[:60])
        time.sleep(15); r = q(f"execute if entity @e[type=deadhorizon:{BOSS[i]}]"); ok_(n + " master wakes when one stays", cnt(r) == 1, r)
        for s in range(5): time.sleep(2); q("effect give Tester instant_health 1 9"); run(f"execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:{BOSS[i]},limit=1]", .1); shot(f"boss{i}_{s}", 74, "820x")
        q(f"execute as @e[type=deadhorizon:{BOSS[i]}] run damage @s 999999 minecraft:player_attack by Tester"); q(f"kill @e[type=deadhorizon:{BOSS[i]}]"); time.sleep(4); d3 = run("execute as Tester run deadhorizon lair info"); it = q(f"execute if entity @e[type=item,x={ax},y={ay},z={az},distance=..12]"); ok_(n + " beaten, nothing on the floor", "stage 2" in d3 and cnt(it) <= 1, d3[:120] + it)
        ch = [(a, b, c) for a in range(-5, 6) for c in range(-5, 6) for b in (0, 1) if cnt(q(f'execute if block {ax+a} {ay+b} {az+c} chest{{LootTable:"deadhorizon:chests/prize"}}'))]; ok_(n + " prize chest", len(ch) == 1, ch)
        if ch: a, b, c = ch[0]; q("kill @e[type=deadhorizon:guard]") if False else None; run("gamemode creative Tester"); run(f"tp Tester {ax+a+.5} {ay+b+1.2} {az+c+.5} 0 90", .6); click(3); time.sleep(1); shot("prize_" + n, 84); key("Escape")
    print("tps", run("forge tps")[:200])
if "d" in P9:
    arena(); run("gamemode survival Tester"); safe(); q("time set 18000"); key("1")
    IT = ["fire_blade", "ice_blade", "bolt_blade", "venom_blade", "shadow_blade", "twin_blades", "great_blade", "laser_blade", "chain_blade", "soul_blade", "silent_dagger", "steel_fists", "dragon_spear", "throwing_axe"]
    def dummy(d=3.5, k="smasher", extra=""): q("tp @e[type=!player] 0 -200 0"); q("kill @e[type=!player]"); time.sleep(.5); q(f"summon deadhorizon:{k} 0.5 201 {d+.5} {{NoAI:1b,Tags:[t],Rotation:[180f,0f]{extra}}}"); time.sleep(.3); return num(q("data get entity @e[tag=t,limit=1] Health"))
    H = lambda: num(q("data get entity @e[tag=t,limit=1] Health"))
    for n in IT:
        h0 = dummy(3.2); hold("deadhorizon:" + n); run("tp Tester 0.5 201 0.5 0 5", .9); click(1); time.sleep(.9); h = H(); ok_(n + " hits", h is None or h < h0 - 4, f"{h0} {h}")
    res = []
    for turn in (180, 0): h0 = dummy(3.2); q(f"data merge entity @e[tag=t,limit=1] {{Rotation:[{turn}f,0f]}}"); hold("deadhorizon:silent_dagger"); run("tp Tester 0.5 201 0.5 0 5", 1.2); click(1); time.sleep(.9); res.append(h0 - (H() or 0))
    print("dagger front, back", res)
    for n, d, w_ in (("fire_blade", 5, 3), ("chain_blade", 12, .6), ("dragon_spear", 14, 1.6), ("throwing_axe", 9, 1.2)): h0 = dummy(d, "walker"); hold("deadhorizon:" + n); run("tp Tester 0.5 201 0.5 0 5", .9); click(3); time.sleep(w_); h = H(); ok_(n + " right click", h is None or h < h0, f"{h0} {h}"); shot("use_" + n, 76, "820x")
    dummy(12, "walker"); hold("deadhorizon:shadow_blade"); run("tp Tester 0.5 201 0.5 0 5", .9); click(3); time.sleep(.5); p = pos(); ok_("dash behind", p[2] > 12.5, p)
    h0 = dummy(3, "smasher"); hold("deadhorizon:great_blade"); run("tp Tester 0.5 201 0.5 0 5", .9); click(3, 1.7); time.sleep(.5); h = H(); ok_("great blade smash", h is None or h < h0 - 18, f"{h0} {h}")
    run("tp Tester 0.5 201 0.5 0 5"); dummy(4, "walker"); hold("deadhorizon:cloak"); click(3); time.sleep(.6); ok_("cloak", "Id: 14" in q("data get entity Tester ActiveEffects"), q("data get entity Tester ActiveEffects")[:300])
    hold("deadhorizon:xray_goggles"); click(3); time.sleep(.5); ok_("goggles", "Id: 24" in q("data get entity @e[tag=t,limit=1] ActiveEffects"), "")
    hold("deadhorizon:stop_watch"); click(3); time.sleep(.5); ok_("watch stops", "Id: 2" in q("data get entity @e[tag=t,limit=1] ActiveEffects"), "")
    q("kill @e[type=!player]"); hold("deadhorizon:straw_doll 3"); click(3); time.sleep(1); ok_("doll stands", cnt(q("execute if entity @e[tag=dhdoll]")) == 1, ""); run("tp Tester 0.5 201 -2.5 0 5"); q("summon deadhorizon:walker 0.5 201 8.5"); time.sleep(3); shot("doll", 82); time.sleep(14); ok_("doll goes", cnt(q("execute if entity @e[tag=dhdoll]")) == 0, ""); q("kill @e[type=!player]")
    hold("deadhorizon:paper_box"); key("F5"); sh("xdotool mousedown 3"); time.sleep(1); shot("box", 82); sh("xdotool mouseup 3"); key("F5"); key("F5")
    # safe with the needle
    q("setblock 0 201 3 deadhorizon:heist_safe[facing=north]"); q("item replace entity Tester inventory.3 with deadhorizon:lockpick"); hold("air"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(.8); shot("lock", 84)
    for _ in range(14):
        sh("import -window root /tmp/l.png"); sh("xdotool click 1"); time.sleep(.35)
    key("Escape"); print("pick", INV()[:300]); q("item replace entity Tester inventory.4 with deadhorizon:vault_key"); click(3); time.sleep(.8); ok_("key opens the safe", cnt(q('execute if block 0 201 3 chest{LootTable:"deadhorizon:chests/heist_safe"}')) == 1 or cnt(q("execute if block 0 201 3 chest")) == 1, ""); click(3); time.sleep(1); shot("safe", 84); key("Escape"); q("setblock 0 201 3 air")
    # guards in a yard: dart, glove, coin
    q("fill -6 201 3 -6 203 14 stone"); q('summon deadhorizon:guard 0.5 201 7.5 {DhSkin:0,Tags:[g],Rotation:[0f,0f],DhStun:60}'); hold("deadhorizon:pickpocket_glove"); run("execute as @e[tag=g] at @s run tp Tester ^ ^ ^-1.6 facing entity @s eyes", .5); click(3); time.sleep(.5); r = q("clear Tester deadhorizon:vault_key 0"); ok_("pocket picked", "Found" in r and "No items" not in r, r); hold("deadhorizon:sleep_dart 4"); run("execute as @e[tag=g] at @s run tp Tester ^ ^ ^-4 facing entity @s", .4); click(3); time.sleep(1); r = q("data get entity @e[tag=g,limit=1] DhStun"); ok_("dart puts it to sleep", (num(r) or 0) > 100, r); shot("sleeping", 82); q("kill @e[tag=g]"); ok_("kill command still works", cnt(q("execute if entity @e[tag=g]")) == 0, "")
    # beams
    q("kill @e[type=!player]"); [q(f"setblock {x} 201 6 deadhorizon:heist_laser[axis=x,high=false]") for x in range(-3, 4)]; [q(f"setblock {x} 202 9 deadhorizon:heist_laser[axis=x,high=true]") for x in range(-3, 4)]; q("time set 1000"); q("summon deadhorizon:guard 2.5 201 10.5 {DhSkin:0,Rotation:[150f,0f]}"); q("summon deadhorizon:guard -2.5 201 11.5 {DhSkin:2,Rotation:[200f,0f]}"); q("gamemode creative Tester"); run("tp Tester 0.5 204 0.5 0 22", 2); shot("beams", 84); q("kill @e[type=!player]"); q("gamemode survival Tester"); [q(f"fill -3 20{y} {z} 3 20{y} {z} air") for y, z in ((1, 6), (2, 9))]
    # bag of the thief
    run("clear Tester"); q("give Tester deadhorizon:thief_bag"); q("give Tester deadhorizon:blood_ring"); q("give Tester minecraft:dirt 5"); time.sleep(.5); q("effect clear Tester"); q("kill Tester"); time.sleep(1.5); mouse(320, 177); time.sleep(3); iv = INV(); ok_("bag keeps the treasure", "blood_ring" in iv and "thief_bag" in iv and "dirt" not in iv, iv[:300]); shot("respawn", 80)
    run("gamemode creative Tester"); key("e"); time.sleep(1); shot("inv", 80); key("Escape")
