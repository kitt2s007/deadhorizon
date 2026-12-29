ok = joined("Tester"); print("joined", ok); time.sleep(18)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 5000", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 60 120 60"): run(c, .1)
    time.sleep(6); run("save-all flush", 4); sh("rm -rf /tmp/w && cp -r run/world /tmp/w && rm -rf /tmp/w/playerdata /tmp/w/session.lock")
    run("tp Tester 0 170 0", 6); run("fill -20 159 -20 20 159 20 smooth_stone"); run("tp Tester 0 160 0 180 0", 2); run("clear Tester")
    for b, core in (("ash_king", "ember_core"), ("void_queen", "void_core")):
        run(f"summon deadhorizon:{b} 0 160 -8 {{NoAI:1b}}"); run(f"damage @e[type=deadhorizon:{b},limit=1] 999999 minecraft:out_of_world", 7)
        for i in (core, core.replace("core", "shard"), "soul_burner", "void_rail", "perk_chip"): run("execute if entity @e[type=item,nbt={Item:{id:\"deadhorizon:%s\"}}]" % i, .05)
        run("kill @e[type=item]")
    run("item replace entity Tester weapon.mainhand with deadhorizon:p9_ranger{Ammo:15}"); run("item replace entity Tester weapon.offhand with deadhorizon:perk_chip{Perk:5}", 1.2); key("f"); time.sleep(.6); run("tp Tester 0 160 0 180 -30", .6); click(3); time.sleep(.8); run("data get entity Tester Inventory")
    run("setblock 0 160 -3 deadhorizon:core"); run("clear Tester"); run("gamemode survival Tester"); run("give Tester deadhorizon:steel_ingot 100"); run("give Tester deadhorizon:parts 20"); run("give Tester deadhorizon:ember_shard 12"); run("deadhorizon corelevel 2"); run("tp Tester 0.5 160 -0.6 180 38", 1); run("gamemode survival Tester"); hold = run("item replace entity Tester weapon.mainhand with minecraft:stick", 1); click(3); time.sleep(1.2); shot("core3"); sh("xdotool mousemove 412 536 click 1"); time.sleep(1); shot("core3b"); run("deadhorizon status"); key("Escape")
    run("gamemode spectator Tester")
    for n in ("safehouse", "refugee_center", "bunker", "motel", "church"):
        r = run("locate structure deadhorizon:" + n, .2); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if m: run(f"tp Tester {int(m[1])+8} 110 {int(m[2])+8}", 8); run("execute at Tester if entity @e[type=deadhorizon:survivor,distance=..110]"); run("execute at Tester as @e[type=deadhorizon:survivor,distance=..110,limit=1] run data get entity @s Pos")
