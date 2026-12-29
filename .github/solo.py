# One player hosts from the in-game button, the other joins: the way two friends play over a VPN.
import subprocess, time, os, base64, re
def sh(c): return subprocess.run(c, shell=True, capture_output=True, text=True).stdout
def shot(name):
    sh(f"import -window root -resize 1000x -quality 62 /tmp/{name}.jpg"); d = base64.b64encode(open(f"/tmp/{name}.jpg", "rb").read()).decode()
    print(">>>IMG", name); [print("IMG:" + d[i:i+4000]) for i in range(0, len(d), 4000)]; print("<<<IMG", flush=True)
sh("sudo ip addr add 26.10.20.30/32 dev lo")
subprocess.Popen("DH_SOLO=1 ./gradlew runClientOne > solo.log 2>&1", shell=True)
def wait(f, t, n):
    for _ in range(n // 4):
        if os.path.exists(f) and re.search(t, open(f, errors="replace").read()): return True
        time.sleep(4)
    return False
print("solo in world", wait("solo.log", r"Tester.*joined the game|logged in with entity id", 240)); time.sleep(25); shot("solo")
sh("xdotool key Escape"); time.sleep(1); shot("solo1"); sh("xdotool key Escape"); time.sleep(1)
sh("xdotool key o"); time.sleep(1.5); shot("solo_options")
sh("xdotool mousemove 480 532 click 1"); time.sleep(3); shot("solo_open")
subprocess.Popen("./gradlew runClientTwo > solo2.log 2>&1", shell=True)
print("friend joined host", wait("solo.log", r"Buddy.*joined the game|Buddy.*logged in", 200)); time.sleep(12); shot("friend")
print(sh("grep -E 'LAN|Buddy|Started serving|disconnect' solo.log | tail -12"))
