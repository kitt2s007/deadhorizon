ok = joined("Tester"); print("joined", ok); time.sleep(20)
shot("mode")
if os.environ.get("PART","").startswith("v9"):
    exec(open(".github/v9.py").read()); raise SystemExit
if os.environ.get("PART","").startswith("v8"):
    exec(open(".github/v8.py").read()); raise SystemExit
if os.environ.get("PART","").startswith("v71"):
    PART = ""; exec(open(".github/v71.py").read()); raise SystemExit
if os.environ.get("PART","").startswith("v7"):
    PART = ""; exec(open(".github/v7.py").read()); raise SystemExit
if os.environ.get("PART","").startswith("v6"):
    PART = os.environ["PART"][3:]; exec(open(".github/v6.py").read()); raise SystemExit
if os.environ.get("PART","").startswith("v5"):
    PART = os.environ["PART"][3:]; exec(open(".github/v5.py").read()); raise SystemExit
sh("xdotool mousemove 640 372 click 1"); time.sleep(3); shot("mode2")
if "mode 2" not in run("deadhorizon story status"): run("execute as Tester run deadhorizon story vote 0", 2)
run("gamerule sendCommandFeedback false"); run("effect give Tester resistance 99999 4 true"); 
PART = os.environ.get("PART", "1-15"); TWO = "two" in PART; A, B = map(int, PART.split()[0].split("-"))
if TWO:
    subprocess.Popen("./gradlew runClientTwo > client2.log 2>&1", shell=True); print("buddy", joined("Buddy")); time.sleep(15)
    run("effect give Buddy resistance 99999 4 true"); run("effect give Buddy slow_falling 99999 0 true"); run("tp Buddy Tester")
if A > 1: run("gamemode creative Tester"); run(f"deadhorizon story chapter {A}", 3); run("gamemode survival Tester"); run("effect give Tester slow_falling 99999 0 true"); run("give Tester deadhorizon:a5_sentinel{Ammo:30}")
if A > 1: q0 = send(2, "deadhorizon story fast 4")
SHOTS = int(os.environ.get("MAXSHOTS", "34")); taken = 0; last = None; since = time.time(); begin = time.time(); seen = set(); acts = 0
def snap(n):
    global taken
    if taken < SHOTS: taken += 1; shot(n, 55, "760x")
def q(c): return send(2, c)
stuck = 0
while time.time() - begin < 1100:
    st = q("deadhorizon story status"); m = re.search(r"chapter (\d+) step (\d+)/(\d+) (\S+) (.*?) time (-?\d+) foes (\d+) goal '(.*?)' progress (\S+) scene (\w+)", st)
    if not m: print("??", st[:300]); time.sleep(2); continue
    ch, step, tot, cmd, args, t, foes, goal, prog, scene = m.groups(); step = int(step); foes = int(foes)
    if step != last:
        if last is not None and time.time() - since > 25: print("SLOW", last, round(time.time() - since))
        last = step; since = time.time(); acts = 0
        print(f"[{int(time.time()-begin)}s] ch{ch} #{step} {cmd} {args[:70]} | {goal}", flush=True)
        if step >= int(tot) or int(ch) > B: break
    age = time.time() - since; tag = f"c{ch}_{step}_{cmd}"
    key_ = (ch, cmd)
    if cmd == "say" and scene == "true" and (ch, "say") not in seen: time.sleep(1.2); seen.add((ch, "say")); snap(tag)
    elif cmd == "chapter" and key_ not in seen: time.sleep(1.5); seen.add(key_); snap(tag)
    elif cmd == "go":
        if key_ not in seen: seen.add(key_); time.sleep(2); snap(tag)
        c = re.search(r"site \w+ (-?\d+), (-?\d+), (-?\d+)", st)
        q(f"tp Tester {c[1]} 190 {int(c[3])-64} 0 38"); time.sleep(5); q(f"execute positioned {c[1]} 0 {int(c[3])-64} positioned over motion_blocking run tp Tester ~ ~30 ~ 0 24"); time.sleep(1.2); snap(tag + "_site"); q(f"execute positioned {c[1]} 0 {int(c[3])} positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~ 0 0"); time.sleep(1.5)
    elif cmd in ("fight", "raid", "boss", "duel", "protect", "hold"):
        if age > 3.5 and acts == 0:
            acts = 1; near = q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[tag=dhstory,type=!item,sort=nearest,limit=1]"); time.sleep(.5)
            if cmd in ("boss", "raid", "duel", "protect") or key_ not in seen: seen.add(key_); snap(tag)
        elif age > 6: q("kill @e[tag=dhstory,type=!item]")
        if cmd == "boss" and age > 6: q("kill @e[tag=dhstory]")
    elif cmd == "find":
        if key_ not in seen: seen.add(key_); time.sleep(1); snap(tag)
        q("tp Tester @e[tag=dhstory,type=item,limit=1]"); time.sleep(.4)
    elif cmd in ("pads", "zone"):
        if key_ not in seen: seen.add(key_); time.sleep(2); snap(tag)
        q("execute as Tester at @s if entity @e[tag=dhstory,type=item] run tp Tester @e[tag=dhstory,type=item,sort=nearest,limit=1]")
        if TWO: q("execute as Tester at @s run tp Buddy @e[tag=dhstory,type=item,sort=furthest,limit=1]")
        q("kill @e[tag=dhstory,type=!item]")
    elif cmd == "talk":
        w = args.split()[0]
        if acts == 0 and age > 2: acts = 1; seen.add(key_); q("execute as Tester at @e[type=deadhorizon:story_npc,nbt={}] run say x") if False else None; nm = {"tuan": "Tuấn", "son": "Đại úy Sơn", "cu": "Ông cụ", "khai": "Tiến sĩ Khải", "mai": "Mai", "hanh": "Chị Hạnh", "lan": "Bác sĩ Lan"}[w]; print(q(f'execute at @e[type=deadhorizon:story_npc,name="{nm}",limit=1] run tp Tester ~ ~ ~1.8 180 10')); time.sleep(1); snap(tag); click(3); time.sleep(1)
        elif age > 9: print("TALK CLICK FAILED", w); q("deadhorizon story skip")
    elif cmd == "choice":
        if acts == 0: acts = 1; time.sleep(1.2); snap(tag); sh("xdotool mousemove 640 330 click 1"); time.sleep(.8)
        if TWO and age > 1: q("execute as Tester run deadhorizon story vote 0"); q("execute as Buddy run deadhorizon story vote 1"); time.sleep(1); snap(tag + "_split")
        elif age > 6: print("CHOICE CLICK FAILED"); q("execute as Tester run deadhorizon story vote 0")
    elif cmd in ("hunt", "signs"):
        since = time.time() if (foes, re.findall(r"\{(\w+ \d \w+)", st)) != globals().get("prev") else since; prev = (foes, re.findall(r"\{(\w+ \d \w+)", st))
        fight = re.search(r"fight '(\w*)'", st)[1]
        if fight:
            if fight + "x" not in seen: seen.add(fight + "x"); time.sleep(5); q("execute as Tester at @s run tp @s ~ ~ ~ facing entity @e[tag=dhstory,type=!item,sort=nearest,limit=1]"); time.sleep(.8); snap("fight_" + fight); print("FIGHT", fight, foes, goal)
            q("kill @e[tag=dhstory]"); time.sleep(1); continue
        h = [x for x in re.findall(r"\{(\w+) (\d) (\w+) (-?\d+) (-?\d+) (\S+)\}", st) if x[2] == "false" and x[0] in args]
        if h:
            n, f, dd, x, z, y = h[0]
            if y != "-":
                if n + "l" not in seen: seen.add(n + "l"); q(f"tp Tester {int(x)-70} 180 {int(z)-70} -45 22"); time.sleep(5); q(f"execute positioned {int(x)-70} 0 {int(z)-70} positioned over motion_blocking run tp Tester ~ ~34 ~ -45 22"); time.sleep(3); snap("lair_" + n); print("LAIR", n, x, z, y)
                if n == "brood": q(f"tp Tester {x} {int(y)+1} {int(z)+12}")
                else: q(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~")
            else:
                q(f"tp Tester {x} 180 {int(z)+8}"); time.sleep(2.5)
                q(f"execute positioned {x} 0 {int(z)+8} positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~ 180 12"); time.sleep(1.6)
                if f in "01234" and n + f not in seen and (n in ("conductor", "kien") or f == "0"): seen.add(n + f); time.sleep(1); snap(f"sign_{n}{f}")
                if f == "3" and n == "conductor": key("j"); time.sleep(.8); snap("journal"); key("Escape")
                q(f"execute positioned {x} 0 {z} positioned over motion_blocking_no_leaves run tp Tester ~ ~ ~")
                m2 = re.search(r"marker (-?\d+), (-?\d+), (-?\d+)", q("deadhorizon story status"))
                if m2: q(f"tp Tester {m2[1]} {int(m2[2])-1} {m2[3]}")
            time.sleep(1.2)
    elif cmd in ("reveal", "launch", "orbit"):
        if acts < 3 and age > acts * 2 + 1.5: acts += 1; snap(tag + str(acts))
    elif cmd == "credits":
        if acts < 2 and age > acts * 9 + 6: acts += 1; snap(tag + str(acts))
    if int(ch) == 1 and cmd == "find": q("deadhorizon story fast 4")
    if int(ch) == 15 and step > 0 and "fast1" not in seen: seen.add("fast1"); q("deadhorizon story fast 1")
    if age > 75: print("STUCK", st[:600]); stuck += 1; snap("stuck_" + tag); q("deadhorizon story skip")
    time.sleep(.35)
print("FINISHED", last, "stuck", stuck, "minutes", round((time.time() - begin) / 60, 1))
time.sleep(4); run("deadhorizon story status"); q("execute as Tester at @s run tp Tester ~ ~ ~ 180 -12"); time.sleep(1); shot("after"); run("forge tps")
