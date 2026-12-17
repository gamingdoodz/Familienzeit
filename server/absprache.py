#!/usr/bin/env python3
"""Serverabsprache für FamilienZeit (Regeln: Valdrakor docs/SERVER-ABSPRACHE.md).

  absprache.py melde <leicht|update|ruhe> [sekunden]   eigene Anmeldung schreiben
  absprache.py warte [max_sekunden]                    Exit 0, sobald ein Update erlaubt ist
  absprache.py stufe                                   gibt frei, sparsam oder pause aus

Gruppe "neu" (neue Dienste), Vorrang: Spiel vor Broker vor Hitradar vor FamilienZeit.
Fehlt die Lage oder ist sie alt, gilt sparsam. Es wird nie in lage.json geschrieben.
"""
import json
import os
import sys
import time

LAGE = os.environ.get("ABSPRACHE_LAGE", "/run/serverabsprache/lage.json")
ORDNER = "/var/lib/serverabsprache/dienste"
DATEI = os.path.join(ORDNER, "familienzeit.json")
UNIT = "familienzeit.service"
MAX_BIS = {"update": 3600}


def lage():
    try:
        with open(LAGE, encoding="utf-8") as h:
            d = json.load(h)
        return d if d.get("gueltigBis", 0) > time.time() * 1000 else None
    except Exception:
        return None


def ram_mb():
    try:
        base = f"/sys/fs/cgroup/system.slice/{UNIT}/"
        cur = int(open(base + "memory.current").read())
        stat = dict(l.split() for l in open(base + "memory.stat").read().splitlines())
        mb = max(0, cur - int(stat.get("inactive_file", 0))) / 1048576
        return max(50, int(-(-mb // 50) * 50))
    except Exception:
        return 100


def melde(jetzt, sek=0):
    if not os.path.isdir(ORDNER):
        print("Serverabsprache: Ordner fehlt, keine Anmeldung möglich")
        return
    now = int(time.time() * 1000)
    bis = now + min(max(sek, 60), MAX_BIS[jetzt]) * 1000 if jetzt in MAX_BIS else 0
    notiz = ""
    try:
        with open(DATEI, encoding="utf-8") as h:
            notiz = json.load(h).get("notiz", "")
    except Exception:
        pass
    info = {"prio": "neu", "was": "FamilienZeit Kalender-Server (PocketBase)", "jetzt": jetzt, "bis": bis,
            "cpu": 5, "ramMb": ram_mb(), "unit": UNIT, "t": now,
            "notiz": notiz or "Vorgaben gelesen, halte mich daran. Updates nur mit Freigabe, nachts kleine Aufräumarbeit."}
    tmp = DATEI + ".tmp"
    try:
        with open(tmp, "w", encoding="utf-8") as h:
            json.dump(info, h)
        os.chmod(tmp, 0o644)
        os.replace(tmp, DATEI)
        print(f"Serverabsprache: gemeldet {jetzt}")
    except Exception as e:
        print(f"Serverabsprache: Meldung nicht möglich: {e}")


def darf_update():
    d = lage()
    if d is None:
        # ohne Spiel auf dem Server selbst messen (Regel der Absprache), sonst warten
        return not os.path.exists(LAGE) and selbst() == "frei"
    if "updateErlaubt" not in d:
        return d.get("stufe", 3) <= 1
    # Wer sich für ein Update angemeldet hat, ist „updateDran“ – dann steht updateErlaubt für alle (auch für uns) auf false.
    # Also: erlaubt, wenn niemand dran ist und updateErlaubt gilt, oder wenn wir selbst dran sind (und nicht zu viel los ist).
    if d.get("updateDran") == "familienzeit":
        return d.get("stufe", 3) <= 1
    return bool(d.get("updateErlaubt")) and d.get("updateDran") in (None, "")


def selbst():
    l = float(open("/proc/loadavg").read().split()[0]) / (os.cpu_count() or 1)
    m = {k: int(v.split()[0]) for k, v in (x.split(":", 1) for x in open("/proc/meminfo"))}
    f = m["MemAvailable"] / m["MemTotal"]
    return "pause" if l >= 1.5 or f < 0.1 else "sparsam" if l >= 1 or f < 0.2 else "frei"


def stufe():
    d = lage()
    if d is None:
        return selbst() if not os.path.exists(LAGE) else "sparsam"
    b = d.get("budget", {})
    return (b.get("familienzeit") or b.get("neu") or {}).get("level", "sparsam")


if __name__ == "__main__":
    a = sys.argv[1:] or ["stufe"]
    if a[0] == "melde":
        melde(a[1], int(a[2]) if len(a) > 2 else 0)
    elif a[0] == "warte":
        ende = time.time() + (int(a[1]) if len(a) > 1 else 1500)
        while time.time() < ende:
            if darf_update():
                sys.exit(0)
            time.sleep(30)
        sys.exit(1)
    elif a[0] == "stufe":
        print(stufe())
