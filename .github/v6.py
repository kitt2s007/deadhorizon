PART6 = PART; PART = ""
exec(open(".github/v5.py").read().split('if "a" in PART:')[0]); PART = PART6
import gzip, json
def nb(b):
    p = [0]
    def rd(f): n = struct.calcsize(f); v = struct.unpack_from(f, b, p[0]); p[0] += n; return v[0]
    def st(): n = rd(">H"); v = b[p[0]:p[0]+n].decode("utf-8", "replace"); p[0] += n; return v
    def pay(t):
        if t in (1, 2, 3, 4, 5, 6): return rd(">" + " bhiqfd"[t])
        if t == 7: n = rd(">i"); v = list(b[p[0]:p[0]+n]); p[0] += n; return v
        if t == 8: return st()
        if t == 9: k = rd(">b"); return [pay(k) for _ in range(rd(">i"))]
        if t == 10:
            d = {}
            while True:
                k = rd(">b")
                if k == 0: return d
                n = st(); d[n] = pay(k)
        if t == 11: return [rd(">i") for _ in range(rd(">i"))]
        if t == 12: return [rd(">q") for _ in range(rd(">i"))]
    rd(">b"); st(); return pay(10)
def worlddata(): return nb(gzip.open("run/world/data/deadhorizon.dat").read())["data"]
def safe(): run("effect give Tester resistance 99999 4 true"); run("effect give Tester saturation 99999 1 true")
def fire_(): pass
def cnt(r): m = re.findall(r"count: (\d+)", r); return int(m[0]) if m else (1 if "passed" in r else 0)
def pos(): return [float(v) for v in re.findall(r"(-?[\d.]+)d", q("data get entity Tester Pos"))[:3]]
def mouse(gx, gy, n=1): sh(f"xdotool mousemove {int(gx*2)} {int(gy*2)}"); time.sleep(.25); sh(f"xdotool click {n}"); time.sleep(.5)
def mai(): x = q("deadhorizon people"); m = re.findall(r"Mai job HELPER[^;]*", x); return m[-1] if m else x
if "z" in PART: # the new dead
    run("gamemode creative Tester"); arena(); key("1"); hold("air"); names = ["mimic", "gun_thief", "ceiling_crawler", "watcher", "splitter", "door_shield"]
    for i, n in enumerate(names): q(f"summon deadhorizon:{n} {-5+i*2.1} 201 6.5 {{NoAI:1b,Rotation:[180f,0f],Tags:[t]}}")
    run("tp Tester 0.5 201 0.5 0 6", 2); shot("zed_new", 76)
    clear(); time.sleep(2.5); clear(); time.sleep(2.5); q("summon deadhorizon:mimic 0 201 3 {DhAsleep:1b,Rotation:[180f,0f]}"); q("setblock 1 201 3 chest"); run("tp Tester 0.5 201 0.5 0 25", 1.5); shot("mimic_sleep", 74, "820x"); q("setblock 1 201 3 air")
    run("gamemode survival Tester"); safe(); run("tp Tester 0.5 201 1.6 0 35", .6); click(3); time.sleep(.7); r = q("data get entity @e[type=deadhorizon:mimic,limit=1] DhAsleep"); ok_("mimic wakes", "0b" in r, r); shot("mimic_awake", 72, "820x")
    q("kill @e[type=deadhorizon:mimic]"); time.sleep(.6); r = q("execute if entity @e[type=item]"); ok_("mimic loot", cnt(r) >= 1, r); clear()
    # sewn bodies
    run("gamemode creative Tester"); 
    for i, (a, b) in enumerate((("walker", "TOXIC"), ("runner", "CHARRED"), ("smasher", "FROZEN"), ("armored", "BOMBER"))):
        q(f"summon deadhorizon:{a} {-3.5+i*2.4} 201 5.5 {{NoAI:1b,Rotation:[180f,0f],Tags:[g{i}]}}"); q(f"tp Tester {-3.5+i*2.4} 201 4.4"); time.sleep(.4); run(f"execute as Tester run deadhorizon sew {b}")
    run("tp Tester 0.5 201 0.5 0 6", 2); shot("sewn", 78); r = q("data get entity @e[tag=g0,limit=1] DhGraft"); ok_("graft saved", "toxic" in r, r); clear()
    # the gun thief
    run("gamemode survival Tester"); safe(); hold('deadhorizon:a5_sentinel{Ammo:7,Rarity:3,Level:4}'); q("tp Tester 0.5 201 0.5 0 0"); q("summon deadhorizon:gun_thief 0.5 201 3 {Tags:[th],PersistenceRequired:1b}"); got = False
    for _ in range(60):
        time.sleep(.5)
        if "a5_sentinel" in q("data get entity @e[tag=th,limit=1] HandItems"): got = True; break
    ok_("thief steals", got and "No" in q("clear Tester deadhorizon:a5_sentinel 0"), ""); q("effect clear Tester resistance"); h0 = num(q("data get entity Tester Health")); q("effect clear Tester saturation"); time.sleep(4); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[tag=th,limit=1]"); time.sleep(.5); shot("thief_armed", 74); h1 = 20.0
    h1 = min([20.0] + [(time.sleep(.3), num(q("data get entity Tester Health")) or 20)[1] for _ in range(24)]); ok_("thief shoots", h1 is not None and h0 is not None and h1 < h0, f"{h0}->{h1}"); safe()
    q("kill @e[tag=th]"); time.sleep(.6); r = q('execute if entity @e[type=item,nbt={Item:{id:"deadhorizon:a5_sentinel",tag:{Ammo:7,Level:4}}}]'); ok_("gun comes back whole", "passed" in r, r); clear(); run("clear Tester")
    q("summon deadhorizon:gun_thief 0.5 201 3.5 {NoAI:1b,Rotation:[150f,0f],Tags:[th2],HandItems:[{id:\"deadhorizon:a5_sentinel\",Count:1b,tag:{Ammo:7}},{}]}"); q("tp Tester 0.5 201 0.5 0 5"); time.sleep(1); shot("thief_near", 76); q("kill @e[tag=th2]"); time.sleep(.5); clear(); q("summon deadhorizon:gun_thief 0.5 201 11.5 {Tags:[th2],PersistenceRequired:1b,HandItems:[{id:\"deadhorizon:a5_sentinel\",Count:1b,tag:{Ammo:7}},{}]}"); time.sleep(3.2); q("execute at @e[tag=th2,limit=1] run tp Tester ~3.5 ~ ~2"); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[tag=th2,limit=1]"); time.sleep(.35); shot("thief_real", 78); clear(); run("clear Tester")
    # watched and unwatched
    q("summon deadhorizon:watcher 0.5 201 15.5 {Tags:[w]}"); q("tp Tester 0.5 201 0.5 0 0"); time.sleep(3); a = q("data get entity @e[tag=w,limit=1] Pos"); time.sleep(3); b = q("data get entity @e[tag=w,limit=1] Pos"); ok_("watcher frozen", a == b, a[-60:]); shot("watcher", 70, "820x")
    q("tp Tester 0.5 201 0.5 180 0"); time.sleep(3); b = q("data get entity @e[tag=w,limit=1] Pos"); ok_("watcher comes unseen", a != b, b[-60:]); clear()
    # splitter
    q("summon deadhorizon:splitter 0.5 201 5.5 {Tags:[s]}"); time.sleep(.5); q("kill @e[tag=s]"); time.sleep(2); r = q("execute if entity @e[type=deadhorizon:splitter,nbt={DhMode:1}]"); ok_("splits in two", cnt(r) == 2, r); q("tp Tester 0.5 201 -2.5 0 5"); time.sleep(.6); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:splitter,limit=1]"); time.sleep(.3); shot("splitter", 70, "820x"); q("kill @e[type=deadhorizon:splitter]"); time.sleep(2.5); r = q("execute if entity @e[type=deadhorizon:splitter]"); ok_("halves stay dead", cnt(r) == 0, r); clear()
    # the door
    q("summon deadhorizon:door_shield 0.5 201 5.5 {NoAI:1b,Rotation:[180f,0f],Tags:[d]}"); time.sleep(.6); hold("deadhorizon:a5_sentinel{Ammo:30}"); q("tp Tester 0.5 201 0.5 0 8"); time.sleep(.6); h0 = num(q("data get entity @e[tag=d,limit=1] Health")); sh("xdotool mousedown 1"); time.sleep(.6); sh("xdotool mouseup 1"); time.sleep(.3); h1 = num(q("data get entity @e[tag=d,limit=1] Health")); ok_("door holds", h1 is not None and h0 - h1 < 12, f"{h0}->{h1}"); shot("door", 72, "820x"); [(q("damage @e[tag=d,limit=1] 170 minecraft:player_attack by Tester"), time.sleep(.6)) for _ in range(1)]; r = q("data get entity @e[tag=d,limit=1] DhMode"); ok_("door breaks", num(r) == 1, r); print("door mode", r, q("data get entity @e[tag=d,limit=1] Health")); shot("door_gone", 70, "820x"); clear()
    # the ceiling
    q("fill -8 206 -8 8 206 20 stone"); q("tp Tester 0.5 201 0.5 0 -10"); q("summon deadhorizon:ceiling_crawler 0.5 201 14.5 {Tags:[c]}"); hung = False
    for _ in range(40):
        time.sleep(.25)
        if num(q("data get entity @e[tag=c,limit=1] DhMode")) == 1: hung = True; time.sleep(.4); shot("ceiling", 74, "820x"); break
    ok_("crawler hangs", hung, q("data get entity @e[tag=c,limit=1] Pos")); time.sleep(4); r = q("data get entity @e[tag=c,limit=1] Pos"); print("then", r[-70:]); clear(); q("fill -8 206 -8 8 206 20 air")
if "g" in PART: # guns, grinder, robots
    run("gamemode survival Tester"); safe(); arena(); time.sleep(2); key("1"); run("clear Tester")
    E_ = lambda *l: "Enchantments:[" + ",".join(f'{{id:"deadhorizon:{n}",lvl:{v}s}}' for n, v in l) + "]"
    hold("deadhorizon:a5_sentinel{Ammo:0}"); print(q("give Tester deadhorizon:ammo_556 256"), q("clear Tester deadhorizon:ammo_556 0")); time.sleep(.5); key("r"); t0 = time.time()
    def until(n, t=8):
        t0 = time.time()
        while time.time() - t0 < t:
            if (num(q("data get entity Tester SelectedItem.tag.Ammo")) or 0) >= n: return time.time() - t0
            time.sleep(.05)
        return 99
    a = until(30); hold("deadhorizon:a5_sentinel{Ammo:0," + E_(("quick_reload", 3), ("big_magazine", 3), ("rapid_fire", 3)) + "}"); key("r"); b = until(52); am = num(q("data get entity Tester SelectedItem.tag.Ammo")); ok_("quick reload and big magazine", b < a and am >= 52, f"{a:.2f}s -> {b:.2f}s, rounds {am}")
    q("tp Tester 0.5 201 0.5 0 0"); r_ = []
    for en in ("", "," + E_(("rapid_fire", 3)), "," + E_(("thrift", 3))):
        hold("deadhorizon:a5_sentinel{Ammo:30" + en + "}"); sh("xdotool mousedown 1"); time.sleep(1.6); sh("xdotool mouseup 1"); time.sleep(.3); r_.append(30 - (num(q("data get entity Tester SelectedItem.tag.Ammo")) or 0))
    print("rounds used plain, rapid, thrift", r_); ok_("rapid fire", r_[1] > r_[0], r_); ok_("thrift", r_[2] < r_[0], r_)
    shot("gun_ench", 66, "820x"); key("e"); time.sleep(.8); sh("xdotool mousemove 496 494"); time.sleep(.6); shot("gun_tip", 74); key("Escape")
    # the ordinary table
    run("clear Tester"); q("setblock 0 201 3 enchanting_table"); [q(f"setblock {x} {y} {z} bookshelf") for y in (201, 202) for x, z in ((-2, 5), (-1, 5), (0, 5), (1, 5), (2, 5), (-2, 4), (2, 4), (-2, 3), (2, 3))]; run("gamemode creative Tester"); q("item replace entity Tester weapon.mainhand with deadhorizon:n7_reaper{Ammo:5}"); print(q("data get entity Tester SelectedItem")[:120]); hold("deadhorizon:a5_sentinel{Ammo:5}"); q("give Tester lapis_lazuli 20"); q("xp set Tester 60 levels"); run("tp Tester 0.5 201 1.2 0 35", .8); click(3); time.sleep(1.2); sh("xdotool keydown shift"); mouse(248, 247); mouse(266, 247); sh("xdotool keyup shift"); time.sleep(1); shot("table", 74); mouse(345, 157); time.sleep(1); shot("table2", 70); key("Escape"); time.sleep(.6); r = q("data get entity Tester Inventory"); ok_("table enchants a gun", "deadhorizon:a5_sentinel" in r and "Enchantments" in r, r[:420]); print(q("enchant Tester deadhorizon:piercing_round 2")); 
    arena(); run("clear Tester"); run("gamemode survival Tester"); safe()
    # the grinder
    q("setblock 0 201 3 deadhorizon:grinder[facing=north]"); q("give Tester deadhorizon:scrap 640"); q("give Tester deadhorizon:scrap 640"); hold("air"); run("tp Tester 0.5 201 0.5 0 28", .8); click(3); time.sleep(1); shot("grinder", 76); gy = 180 - 79 + 122; mouse(320 - 158 + 58, gy); time.sleep(1); shot("grinder_run", 72, "820x"); r = q("execute if block 0 201 3 deadhorizon:grinder[bet=1]"); ok_("grinder takes the stake", "passed" in r, r); time.sleep(3)
    out = {}
    for k in range(14):
        i = k % 3; click(3); time.sleep(.5); mouse(320 - 158 + 58 + 100 * i, gy); time.sleep(3.2); s_ = q("clear Tester deadhorizon:scrap 0"); z_ = cnt(q("execute if entity @e[type=!player,type=!item]")); n_ = cnt(q("execute if entity @e[type=item]")); out[k] = (i, z_, n_); q("kill @e[type=!player,type=!item]"); q("tp @e[type=item] Tester"); time.sleep(.3); run("tp Tester 0.5 201 0.5 0 28", .4)
        if q("clear Tester deadhorizon:scrap 0").find("No") >= 0 or k % 4 == 3: q("give Tester deadhorizon:scrap 512")
    print("GRINDER", out); inv = q("data get entity Tester Inventory"); print(sorted(set(re.findall(r'id: "(\w+:\w+)"', inv)))); ok_("grinder pays", len(set(re.findall(r'id: "(\w+:\w+)"', inv))) > 4)
    clear(); arena(); run("clear Tester")
    # robots
    run("gamemode survival Tester")
    for n, c in (("scrap", 640), ("parts", 30), ("steel_ingot", 60), ("battery", 4), ("saw_blade", 8)): q(f"give Tester deadhorizon:{n} {c}")
    q("give Tester redstone 32"); q("give Tester glass 8"); run("deadhorizon corelevel 2")
    r = [run(f"execute as Tester run deadhorizon make {n}", .1) for n in ("robot_head", "robot_body", "robot_arm_saw", "robot_saw")]; r = q("clear Tester deadhorizon:robot_saw 0"); print("robot made", r)
    for i, k in enumerate(("saw", "gun", "shield")):
        hold(f"deadhorizon:robot_{k}"); run(f"tp Tester {-2.5+i*2.5} 201 0.5 0 60", .6); click(3); time.sleep(.6)
    r = q("execute if entity @e[type=deadhorizon:scrap_bot]"); ok_("two robots at most", cnt(r) == 2, r); run("tp Tester -1 201 -3 0 14", 2.5); shot("robots", 78)
    for i in range(6): q(f"summon deadhorizon:walker {i*1.4-3} 201 14 {{Tags:[t]}}")
    time.sleep(4); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:scrap_bot,limit=1]"); time.sleep(.3); shot("robots_fight", 76); time.sleep(6); r = q("execute if entity @e[tag=t]"); ok_("robots kill", cnt(r) < 6, r); clear_ = q("kill @e[tag=t]")
    q("damage @e[type=deadhorizon:scrap_bot,limit=1,sort=nearest,x=0,y=201,z=0] 900 minecraft:mob_attack"); time.sleep(1); r = q("execute if entity @e[type=deadhorizon:scrap_bot,nbt={DhBroken:1b}]"); ok_("robot breaks, does not die", cnt(r) == 1, r); q("execute at @e[type=deadhorizon:scrap_bot,nbt={DhBroken:1b},limit=1] run tp Tester ~ ~ ~-1.8 0 35"); time.sleep(.7); shot("robot_broken", 72, "820x"); q("give Tester deadhorizon:scrap 64"); hold("deadhorizon:scrap 32"); click(3); time.sleep(.6); r = q("execute if entity @e[type=deadhorizon:scrap_bot,nbt={DhBroken:1b}]"); ok_("scrap repairs it", cnt(r) == 0, r)
if "r" in PART: # radio, helpers, core
    run("gamemode survival Tester"); safe(); core(); run("deadhorizon stop"); run("time set 1000"); q("kill @e[type=!player]"); run("clear Tester"); key("2"); hold("air"); px, py, pz = pos(); bx, by, bz = int(px // 1) - 5, int(py), int(pz // 1) - 4; px, pz = bx + .5, bz + .5; run(f"tp Tester {px} {py} {pz}")
    c0 = q("deadhorizon core"); print(c0); q(f"setblock {bx} {by} {bz+3} deadhorizon:radio[facing=north]"); run(f"tp Tester {px} {py} {pz+1} 0 30", .8); shot("radio", 74, "820x"); click(3); time.sleep(.5); r = q("deadhorizon core"); ok_("radio needs a battery", "radio 0/0" in r, r); q("give Tester deadhorizon:battery 3"); click(3); time.sleep(.6); r = q("deadhorizon core"); ok_("radio calls", re.search(r"radio [1-9]\d*/[1-9]", r), r); time.sleep(14); r = mai(); ok_("people come", "state 3" in r, r); click(3); time.sleep(.5); ok_("once a day", "/0" in q("deadhorizon core"), q("clear Tester deadhorizon:battery 0"))
    time.sleep(12); r = mai(); print(r); run("effect give @e[type=deadhorizon:survivor] glowing 60 0 true"); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=deadhorizon:survivor,limit=1,nbt={DhState:3}]"); time.sleep(.5); shot("guests", 74)
    q("kill @e[type=deadhorizon:survivor]"); q(f"summon deadhorizon:survivor {px} {py} {pz+3} {{DhJob:7,DhState:3,DhSkill:3,DhSick:30000,NoAI:1b,Tags:[a],CustomName:'{{\"text\":\"Mai\"}}',Rotation:[180f,0f]}}"); q(f"setblock {bx} {by} {bz+3} air"); run(f"tp Tester {px} {py} {pz+1.2} 0 10", .8); hold("air"); click(3); time.sleep(1.2); shot("person_guest", 78); X0, Y0 = 320 - 160 + 112, 180 - 98; mouse(X0 + 48, Y0 + 146); time.sleep(.8); r = mai(); ok_("accepted", "state 2" in r, r)
    hold("deadhorizon:serum"); click(3); time.sleep(.5); r = mai(); ok_("serum heals", "sick 0" in r, r); hold("air"); click(3); time.sleep(1); shot("person_task", 78); mouse(X0 + 48, Y0 + 88); time.sleep(.5); r = mai(); ok_("food task", "task 0" in r, r)
    # throw something
    q("data merge entity @e[tag=a,limit=1] {NoAI:0b}"); q("execute at @e[tag=a,limit=1] run tp Tester ~ ~ ~-1.8 0 20"); hold("minecraft:diamond 2"); time.sleep(.4); key("q"); time.sleep(1.6); shot("person_ask", 78); r = mai(); ok_("asks about the diamond", "asked true" in r, r); mouse(X0 + 48, Y0 + 146); time.sleep(.8); r = mai(); ok_("will look for it", "task 3" in r and "wants diamond" in r, r); time.sleep(2.5); print("given back", q("clear Tester diamond 0")); key("Escape") if False else None
    went = False
    for _ in range(40):
        time.sleep(1); q("deadhorizon rush") if _ == 3 else None; r = mai()
        if "state 5" in r: went = True; break
    ok_("goes out", went, r); q("deadhorizon rush"); time.sleep(1.5); q("deadhorizon rush"); time.sleep(3); r = mai(); s1 = q("deadhorizon core"); ok_("comes back and unloads", "state 2" in r and "stored 0" not in s1, r + s1)
    # an item nobody finds
    q("execute at @e[tag=a,limit=1] run tp Tester ~ ~ ~-1.8 0 20"); hold("minecraft:netherite_ingot"); time.sleep(.4); key("q"); time.sleep(1.4); mouse(X0 + 48, Y0 + 146); time.sleep(.8); r = mai(); ok_("netherite is refused", "netherite" not in r, r)
    # designs
    time.sleep(1.5); hold("air"); q("execute at @e[tag=a,limit=1] run tp Tester ~ ~ ~-1.8 0 10"); q("execute as Tester at @s run tp @s ~ ~ ~ anchored eyes facing entity @e[tag=a,limit=1] eyes") if False else q("execute as Tester at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=a,limit=1] eyes"); time.sleep(.3); click(3); time.sleep(.8); mouse(X0 + 189, Y0 + 112); time.sleep(.4); shot("person_build", 74); mouse(X0 + 98, Y0 + 112); time.sleep(.6); r = mai(); ok_("gathers for a design", "task 2" in r, r); 
    for _ in range(3): q("deadhorizon rush"); time.sleep(2.2)
    print(q("deadhorizon people"), q("deadhorizon core"))
    q("data merge entity @e[tag=a,limit=1] {DhSick:3}"); time.sleep(1.5); r = q("execute if entity @e[type=deadhorizon:runner]"); ok_("untreated turns", cnt(r) == 1, r); q("kill @e[type=!player]"); time.sleep(3); q("kill @e[type=item]")
    # the core
    run(f"tp Tester {px} {py} {pz} 0 60", .5); d_ = re.search(r"BlockPos|Core", ""); n0 = q("deadhorizon status"); run("clear Tester"); q("give Tester cobblestone 256"); q("give Tester deadhorizon:scrap 200"); w = worlddata() if False else None
    def open_core():
        q("execute as Tester at @s run tp @s ~ ~ ~ 0 60"); r = q("execute at Tester run fill ~-6 ~-3 ~-6 ~6 ~3 ~6 air replace deadhorizon:nothing"); click(3); time.sleep(1.3)
    run("save-all flush", 2); c = worlddata()["Core"]; cx, cz, cy = c >> 38, (c << 26 & (1 << 64) - 1) , c & 0xFFF; cz = ((c >> 12) & ((1 << 26) - 1)); cz -= (1 << 26) if cz >= 1 << 25 else 0; cy -= 4096 if cy >= 2048 else 0; print("core", cx, cy, cz)
    q(f"fill {cx-1} {cy} {cz-3} {cx+1} {cy+2} {cz-1} air"); q(f"fill {cx-1} {cy-1} {cz-3} {cx+1} {cy-1} {cz-1} stone"); hold("air"); run(f"tp Tester {cx+.5} {cy} {cz-1.2} 0 45", 1); click(3); time.sleep(1.3); shot("core_ui", 80); ux, uy = 155, 180 - 117; mouse(ux + 85, uy + 216); time.sleep(.8); r = q("deadhorizon status"); ok_("trial blocks the upgrade", "core level 1" in r, r); key("Escape")
    run("deadhorizon corelevel 4"); time.sleep(2.5); click(3); time.sleep(1.2); shot("core_ui4", 80)
    for i in range(3): mouse(ux + 197 + 48 * i, uy + 187)
    time.sleep(2.5); shot("core_ui4b", 78); r = q("deadhorizon core"); ok_("three powers", "powers [1, 1, 1] picks 0" in r, r); key("Escape")
    for i in range(5): q(f"summon deadhorizon:armored {cx+3+i%3} {cy} {cz+3+i} {{Tags:[t]}}")
    h = lambda: [num(q(f"data get entity @e[tag=t,limit=1,sort=nearest,x={cx},y={cy},z={cz}] Health"))]; a = h(); q("effect clear Tester resistance"); q("damage Tester 8 minecraft:generic"); h1 = num(q("data get entity Tester Health")); time.sleep(3.2); shot("core_powers", 76); time.sleep(9); b = h(); h2 = num(q("data get entity Tester Health")); print("zombie", a, b, "player", h1, h2); n = cnt(q("execute if entity @e[tag=t]")); tot = q("data get entity @e[tag=t,limit=1,sort=random] Health"); ok_("core fights", b[0] is None or n < 5 or b[0] < 200, f"{a} {b} left {n} {tot}"); safe(); q("kill @e[type=!player]")
if "n" in PART: # one full night for the trials
    run("gamemode survival Tester"); safe(); run("time set 6000"); core(); run("time add 144000"); run("gamerule doDaylightCycle true"); d0 = int(re.findall(r"\d+", q("time query day"))[0]); run(f"time set {d0*24000+12990}"); time.sleep(3); print(q("deadhorizon status")); begin = time.time(); last_ = 0; kinds = {}; sew = 0
    while time.time() - begin < 400:
        st = q("deadhorizon status"); m = re.search(r"state (\w+), round (\d+), waiting (\d+), alive (-?\d+)", st); s_, r_ = m[1], int(m[2])
        if r_ != last_: print(f"[{int(time.time()-begin)}s]", s_, r_, m[3], m[4], flush=True); last_ = r_
        if s_ == "CLEANUP":
            for n in ("mimic", "gun_thief", "ceiling_crawler", "watcher", "splitter", "door_shield"): kinds[n] = kinds.get(n, 0) + cnt(q(f"execute if entity @e[type=deadhorizon:{n}]"))
            g_ = 0
            for b in ("toxic", "bomber", "frozen", "charred", "healer", "spitter", "armored"): g_ += cnt(q(f'execute if entity @e[nbt={{DhGraft:"{b}"}}]'))
            sew += g_
            if r_ in (2, 4): time.sleep(7); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[type=!player,type=!item,sort=nearest,limit=1]"); time.sleep(.4); shot(f"night_{r_}", 76)
            for _ in range(3): q("kill @e[type=!player,type=!item]"); time.sleep(.5)
        if s_ == "IDLE" or r_ >= 6: break
        time.sleep(1)
    c_ = q("deadhorizon core"); print("NEW KINDS", kinds, "SEWN", sew, c_); ok_("trials of the night", "leader true" in c_ and int(re.search(r"rounds (\d+)", c_)[1]) >= 5, c_); ok_("new kinds in waves", sum(kinds.values()) > 0, kinds); print(run("forge tps"))
if "n" in PART: # the level up itself, paid and earned
    q("kill @e[type=!player]"); run("deadhorizon stop"); run("gamerule doDaylightCycle false"); run("time set 1000"); run("clear Tester"); run("save-all flush", 3); c = worlddata()["Core"]; cx = c >> 38; cz = (c >> 12) & ((1 << 26) - 1); cz -= (1 << 26) if cz >= 1 << 25 else 0; cy = c & 0xFFF
    q(f"fill {cx-1} {cy} {cz-3} {cx+1} {cy+2} {cz-1} air"); q(f"fill {cx-1} {cy-1} {cz-3} {cx+1} {cy-1} {cz-1} stone"); lv = lambda: int(re.search(r"core level (\d)", q("deadhorizon status"))[1])
    for to, items in ((2, (("cobblestone", 200), ("deadhorizon:scrap", 80))), (3, (("deadhorizon:steel_ingot", 100), ("deadhorizon:parts", 20), ("deadhorizon:ember_shard", 12))), (4, (("deadhorizon:steel_ingot", 160), ("deadhorizon:microchip", 6), ("deadhorizon:ember_core", 1), ("deadhorizon:gene_core", 1)))):
        key("9"); [q(f"give Tester {i} {n}") for i, n in items if "gene" not in i]; run(f"tp Tester {cx+.5} {cy} {cz-1.2} 0 45", 2.2); click(3); time.sleep(1.4); mouse(155 + 85, 63 + 216); time.sleep(1)
        if to == 4: ok_("no heart, no level 4", lv() == 3, lv()); shot("no_heart", 76); q("give Tester deadhorizon:gene_core 1"); time.sleep(1.6); mouse(155 + 85, 63 + 216); time.sleep(1)
        ok_(f"core rises to {to}", lv() == to, f"{lv()} left {q('data get entity Tester Inventory')[-60:]}"); key("Escape")
    print(q("clear Tester deadhorizon:gene_core 0")); run("clear Tester")
    for n, c in (("deadhorizon:scrap", 640), ("deadhorizon:parts", 30), ("deadhorizon:steel_ingot", 90), ("deadhorizon:battery", 4), ("deadhorizon:saw_blade", 8), ("redstone", 64), ("glass", 8), ("copper_ingot", 32), ("iron_ingot", 8)): q(f"give Tester {n} {c}")
    for n in ("radio", "grinder", "robot_head", "robot_body", "robot_arm_saw", "robot_saw"): run(f"execute as Tester run deadhorizon make {n}", .2); r = q(f"clear Tester deadhorizon:{n} 0"); ok_("make " + n, "Found" in r or n in ("robot_head", "robot_body", "robot_arm_saw") , r)
FIELDS = "Core CoreLevel Bosses Storage Pois Players Kits Stats Loot Difficulty CoreGiven LastWaveDay FlareDay Won Over Turrets DamagePos DamageVal Story".split()
if "old1" in PART: # a world as the players left it in 5.1
    run("gamemode survival Tester"); safe(); core(); run("deadhorizon corelevel 3"); run("time add 120000"); run("time set 1000"); run("deadhorizon stop"); run("clear Tester"); px, py, pz = pos()
    run("save-all flush", 3); c = worlddata()["Core"]; cx = c >> 38; cz = (c >> 12) & ((1 << 26) - 1); cz -= (1 << 26) if cz >= 1 << 25 else 0; cy = c & 0xFFF; cy -= 4096 if cy >= 2048 else 0
    q(f"fill {cx-2} {cy} {cz-4} {cx+2} {cy+2} {cz-1} air"); q(f"fill {cx-2} {cy-1} {cz-4} {cx+2} {cy-1} {cz-1} stone"); run(f"tp Tester {cx+.5} {cy} {cz-1.2} 0 45", 1)
    for i, it in enumerate(("deadhorizon:steel_ingot 60", "deadhorizon:scrap 64", 'deadhorizon:lr7_whisper{Ammo:3,Rarity:3,Level:6,Perk:4,Skin:"dragon"}', "minecraft:diamond 9")): q(f"item replace entity Tester hotbar.{i} with {it}")
    key("9"); click(3); time.sleep(1.3); mouse(155 + 206, 77 + 188); time.sleep(1.2); sh("xdotool keydown shift"); [mouse(248 + 18 * i, 275) for i in range(4)]; sh("xdotool keyup shift"); shot("old_storage", 74); key("Escape")
    for it in ('deadhorizon:a5_sentinel{Ammo:21,Rarity:4,Level:7,Perk:2,Skin:"eclipse"}', 'deadhorizon:backpack_gold{Items:[{Slot:0b,id:"minecraft:emerald",Count:11b},{Slot:30b,id:"deadhorizon:serum",Count:3b}]}', "deadhorizon:gene_core", "deadhorizon:abyss_shard 5"): q("give Tester " + it)
    for j in (0, 2, 5): q(f"summon deadhorizon:survivor {cx+2+j%3} {cy} {cz-2} {{DhJob:{j},DhState:2,Tags:[p{j}],CustomName:'{{\"text\":\"Dan{j}\"}}'}}")
    q("data merge entity @e[tag=p2,limit=1] {DhRounds:77,DhGiven:1b}"); q(f"setblock {cx-2} {cy} {cz-3} chest{{Items:[{{Slot:4b,id:\"deadhorizon:microchip\",Count:12b}}]}}"); q(f"setblock {cx-2} {cy} {cz-2} deadhorizon:sentry"); q(f"setblock {cx-2} {cy} {cz-4} deadhorizon:strongbox"); q(f"setblock {cx-1} {cy} {cz-4} deadhorizon:wall_steel"); time.sleep(1); shot("old_base", 74); run("save-all flush", 4)
    json.dump({"inv": q("data get entity Tester Inventory"), "c": [cx, cy, cz], "day": q("time query day"), "w": worlddata(), "pos": pos(), "people": [q(f"data get entity @e[tag=p{j},limit=1] CustomName") for j in (0, 2, 5)]}, open("/tmp/old.json", "w")); d = worlddata(); print("OLD WORLD", {k: (len(d[k]) if isinstance(d[k], (list, dict)) else d[k]) for k in FIELDS if k in d}, "stored", [(s["id"], s["Count"]) for s in d["Storage"]])
if "old2" in PART: # the same world in 6.0
    time.sleep(6); o = json.load(open("/tmp/old.json")); cx, cy, cz = o["c"]; run("save-all flush", 4); d = json.loads(json.dumps(worlddata())); bad = [k for k in FIELDS if k in o["w"] and o["w"][k] != d.get(k) and k not in ("Stats", "Pois")]; ok_("world record kept", not bad, bad); print({k: (o["w"][k], d.get(k)) for k in bad}); ok_("places known", all(p in d["Pois"] for p in o["w"]["Pois"]), f"{len(o['w']['Pois'])} {len(d['Pois'])}")
    r = q("data get entity Tester Inventory"); ok_("inventory kept", r == o["inv"], (o["inv"][:300], r[:300]) if r != o["inv"] else "")
    pe = [q(f"data get entity @e[tag=p{j},limit=1] CustomName") for j in (0, 2, 5)]; ok_("people kept", pe == o["people"], pe); r = q("data get entity @e[tag=p2,limit=1] DhRounds"); ok_("guard still has rounds", num(r) == 77, r)
    for n, x, y, z in (("chest", -2, 0, -3), ("deadhorizon:sentry", -2, 0, -2), ("deadhorizon:strongbox", -2, 0, -4), ("deadhorizon:wall_steel", -1, 0, -4), ("deadhorizon:core", 0, 0, 0)): r = q(f"execute if block {cx+x} {cy+y} {cz+z} {n}"); ok_("block " + n, "passed" in r, r)
    r = q(f"data get block {cx-2} {cy} {cz-3} Items"); ok_("chest content", "microchip" in r and "12b" in r, r); st = q("deadhorizon status"); ok_("core level kept", "core level 3" in st, st); r = q("deadhorizon core"); ok_("old core may choose twice", "picks 2" in r and "legacy true" in r, r); print("day", o["day"], q("time query day")); run(f"tp Tester {cx+.5} {cy} {cz-1.2} 0 45", 1); key("9"); hold("air"); click(3); time.sleep(1.4); shot("old_in_new", 80); key("Escape"); run("time set 12990"); run("gamerule doDaylightCycle true"); time.sleep(8); st = q("deadhorizon status"); ok_("night starts in the old world", "round 1" in st, st)
