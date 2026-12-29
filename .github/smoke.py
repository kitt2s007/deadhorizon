import socket, struct, time
s = socket.create_connection(("127.0.0.1", 25575)); s.settimeout(60)
def send(t, body):
    b = struct.pack("<ii", 1, t) + body.encode() + b"\0\0"; s.sendall(struct.pack("<i", len(b)) + b)
    n = struct.unpack("<i", s.recv(4))[0]; d = b""
    while len(d) < n: d += s.recv(n - len(d))
    return d[8:-2].decode(errors="replace")
send(3, "test")
def run(c, wait=1):
    print(">", c, "=>", send(2, c), flush=True); time.sleep(wait)
run("forceload add -64 -64 64 64", 15)
run("fill -4 119 -4 4 119 4 minecraft:stone")
run("setblock 0 120 0 deadhorizon:core"); run("setblock 2 120 0 deadhorizon:sentry"); run("setblock 3 120 0 deadhorizon:wall_steel[crack=2]")
for r in ("steel_ingot", "core", "gun_bench", "parts"): run("recipe give @a deadhorizon:" + r, 0)
for z in "walker runner swarmer armored screamer spitter leaper bomber smasher butcher".split():
    run("summon deadhorizon:%s 3 121 3" % z, 0)
run("data get entity @e[type=deadhorizon:smasher,limit=1] Health")
run("kill @e[type=deadhorizon:bomber]", 3)
run("deadhorizon corelevel 3"); run("deadhorizon wave 3", 25)
run("execute if entity @e[type=deadhorizon:runner]")
run("deadhorizon stop", 2); run("deadhorizon boss", 5); run("deadhorizon stop", 2)
run("setblock 0 120 0 air"); run("save-all", 3); run("stop")
