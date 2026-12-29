ok = joined("Tester"); print("joined", ok); time.sleep(18)
def ground(c): return run(f"execute positioned 60.5 0 60.5 positioned over motion_blocking_no_leaves run {c}", 1)
if ok:
    for c in ("gamerule doDaylightCycle false", "time set 1000", "weather clear", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative Tester", "tp Tester 60 120 60"): run(c, .1)
    time.sleep(6); run("save-all flush", 4); sh("rm -rf /tmp/w && cp -r run/world /tmp/w && rm -rf /tmp/w/playerdata /tmp/w/session.lock")
    ground("setblock ~ ~ ~ deadhorizon:core"); ground("fill ~-2 ~-1 ~1 ~2 ~2 ~4 air"); ground("fill ~-2 ~-2 ~1 ~2 ~-2 ~4 stone"); ground("tp Tester ~ ~-1 ~2 180 29"); run("gamemode survival Tester"); run("clear Tester")
    run("item replace entity Tester weapon.mainhand with deadhorizon:wrench", 1); run("give Tester deadhorizon:scrap 40"); run("effect give Tester resistance 9999 4"); run("deadhorizon corehp 1"); run("data get entity Tester Pos")
    ground("summon deadhorizon:walker ~1.6 ~-1 ~1.4 {DhWave:1b}")
    for k in range(8):
        r = run("deadhorizon status", 2)
        if "critical 0" not in r: break
    shot("critical"); run("kill @e[type=deadhorizon:walker]", 2); ground("tp Tester ~ ~-1 ~2 180 29"); click(3); time.sleep(1); shot("saved"); run("deadhorizon status"); run("data get entity Tester Inventory")
    ground("setblock ~1 ~-1 ~ deadhorizon:sentry"); run("give Tester deadhorizon:ammo_556 64"); run("deadhorizon wave 2", 45); shot("wave"); run("deadhorizon status", 25); run("deadhorizon status")
