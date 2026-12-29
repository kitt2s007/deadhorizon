ok = joined("Tester"); print("joined", ok)
time.sleep(25); shot("spawn")
if ok:
    for c in ("gamemode creative Tester", "gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamerule doMobSpawning false"): run(c)
    run("tp Tester ~ ~30 ~ 45 25", 8); shot("world")
    for n in ("house_a", "supermarket", "police", "hospital", "skyscraper", "amusement_park", "cargo_ship", "church"):
        r = run("locate structure deadhorizon:" + n, .5); m = re.search(r"\[(-?\d+), ~, (-?\d+)\]", r)
        if m:
            x, z = int(m[1]) + 10, int(m[2]) + 10; run(f"tp Tester {x+30} 130 {z+30}", 12); look(x, z, 30, 30, 24, n, 10)
    for n in ("house_b", "gas_station", "bus", "survivor_camp", "school", "garage", "construction", "radio_station", "military_camp", "heli_crash", "lab", "crater", "subway", "prison"): run("locate structure deadhorizon:" + n, .2)
