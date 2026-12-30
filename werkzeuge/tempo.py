#!/usr/bin/env python3
"""Misst auf dem Emulator, wie schnell die App startet und wie flüssig sie läuft, mit vielen Terminen.

tempo.py messen <name>=<apk> [<name>=<apk> …]   vergleicht Release-Apps (Debug-Schlüssel) mit gleichen Daten
tempo.py profil <apk>                           nimmt das Startprofil auf (nach app/src/main/baselineProfiles/)
                                                (App mit -PohneVerkleinerung gebaut, Android ab 13)

Alles in der App ist erfunden. Ohne Server und ohne Internet. Braucht „adb root“ (Emulator ohne Google Play).
"""
import datetime as dt
import json
import os
import random
import re
import sqlite3
import statistics
import subprocess
import sys
import time

PAKET = "de.gamingdoodz.familienzeit"
AUSGABE = "ausgabe-tempo"
TERMINE = 3000


def adb(*args):
    r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=300)
    return r.stdout + r.stderr


def sh(befehl):
    return adb("shell", befehl)


# ---------- Beispieldaten ----------

def kennung(rnd):
    return "".join(rnd.choice("abcdefghijklmnopqrstuvwxyz0123456789") for _ in range(15))


def zeit(t):
    return t.strftime("%Y-%m-%d %H:%M:%S.000Z")


def datenbank(pfad):
    """So viel wie bei einer großen Familie nach ein paar Jahren."""
    if os.path.exists(pfad):
        os.remove(pfad)
    rnd = random.Random(7)
    db = sqlite3.connect(pfad)
    db.execute("CREATE TABLE eintrag (coll TEXT NOT NULL, id TEXT NOT NULL, json TEXT NOT NULL, PRIMARY KEY (coll, id))")
    db.execute("CREATE TABLE ausgang (coll TEXT NOT NULL, id TEXT NOT NULL, aktion TEXT NOT NULL, felder TEXT NOT NULL, nr INTEGER NOT NULL, PRIMARY KEY (coll, id))")
    db.execute("CREATE TABLE stand (coll TEXT PRIMARY KEY, wert TEXT NOT NULL)")
    db.execute("CREATE TABLE android_metadata (locale TEXT)")
    db.execute("INSERT INTO android_metadata VALUES ('de_DE')")
    db.execute("PRAGMA user_version = 1")
    heute = dt.datetime.now().replace(hour=0, minute=0, second=0, microsecond=0)
    alt = zeit(heute - dt.timedelta(days=30))

    def rein(coll, felder):
        j = {"id": kennung(rnd), "created": alt, "updated": alt, "created_by": "konto0000000001", "updated_by": "konto0000000001", **felder}
        db.execute("INSERT INTO eintrag VALUES (?, ?, ?)", (coll, j["id"], json.dumps(j, ensure_ascii=False)))
        return j["id"]

    personen = [
        rein("persons", {"name": n, "color": f, "symbol": "", "birthday": f"{j}-0{m}-14 00:00:00.000Z", "user": "konto0000000001" if i == 0 else "", "sort": i})
        for i, (n, f, j, m) in enumerate([("Anna", "#1E88E5", 1985, 3), ("Ben", "#43A047", 1983, 6), ("Clara", "#E53935", 2015, 1), ("Dario", "#FB8C00", 2018, 2), ("Oma", "#8E24AA", 1951, 9)])
    ]
    titel = ["Turnen", "Zahnarzt", "Elternabend", "Schwimmen", "Besuch bei Oma", "Klavier", "Fußball", "Friseur", "Kino", "Spätschicht"]
    for i in range(TERMINE):
        tag = heute + dt.timedelta(days=rnd.randint(-900, 400))
        ganztags = i % 6 == 0
        von = tag + dt.timedelta(hours=rnd.randint(6, 19), minutes=rnd.choice([0, 15, 30]))
        wdh = "" if i % 10 else rnd.choice(["weekly", "weekly", "biweekly", "monthly", "yearly"])
        rein("events", {
            "title": f"Geburtstag Gast {i}" if wdh == "yearly" else rnd.choice(titel),
            "all_day": ganztags or wdh == "yearly",
            "start_at": zeit(tag if ganztags or wdh == "yearly" else von),
            "end_at": zeit(tag + dt.timedelta(days=rnd.choice([0, 0, 0, 5])) if ganztags and not wdh else tag if ganztags or wdh == "yearly" else von + dt.timedelta(hours=1)),
            "time_zone": "Europe/Berlin", "persons": rnd.sample(personen, rnd.randint(0, 3)), "brings": "", "picks_up": "",
            "location": "Hauptstraße 5" if i % 3 == 0 else "", "note": "Bitte an die Tasche denken" if i % 4 == 0 else "",
            "repeat": wdh, "repeat_until": zeit(tag + dt.timedelta(days=200)) if wdh and wdh != "yearly" and i % 20 else "", "skip_dates": [],
            "reminders": [15] if i % 2 else [], "countdown": i % 400 == 0, "deleted_at": "", "sicht": "", "sicht_ohne": [], "sicht_mit": [], "geteilt": "",
        })
    for i in range(60):
        rein("shopping", {"title": f"Sache {i}", "amount": "2" if i % 3 else "", "category": rnd.choice(["obst", "kuehl", "brot", "vorrat"]), "done": i % 4 == 0})
    for i in range(40):
        rein("tasks", {"title": f"Aufgabe {i}", "persons": rnd.sample(personen, 1), "repeat": "daily" if i % 2 else "", "stars": i % 4})
    db.commit()
    db.close()


EINSTELLUNGEN = {
    "konto": '<string name="nutzer">konto0000000001</string><string name="name">Anna</string><string name="familie">familie00000001</string>'
             '<string name="familien_name">Probefamilie</string><string name="rolle">ersteller</string><boolean name="willkommen" value="true" />'
             '<string name="kennung">abcdefghjkmn</string><string name="passwort">abcdefghjkmnpqrstuvwxyz2</string>',
    "kalender": '<string name="daten_familie">familie00000001</string>',
}


def einspielen(datei):
    """Daten in die frisch installierte App legen (einmal gestartet, damit es die Ordner gibt)."""
    sh(f"pm clear {PAKET}")
    sh(f"pm grant {PAKET} android.permission.POST_NOTIFICATIONS")
    starten()
    time.sleep(3)
    sh(f"am force-stop {PAKET}")
    ort = f"/data/data/{PAKET}"
    wem = sh(f"stat -c %u {ort}").strip()
    adb("push", datei, "/data/local/tmp/fz.db")
    sh(f"mkdir -p {ort}/databases {ort}/shared_prefs; rm -f {ort}/databases/familienzeit.db*; cp /data/local/tmp/fz.db {ort}/databases/familienzeit.db")
    for name, inhalt in EINSTELLUNGEN.items():
        with open(f"/tmp/{name}.xml", "w") as f:
            f.write(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>{inhalt}</map>\n")
        adb("push", f"/tmp/{name}.xml", f"/data/local/tmp/{name}.xml")
        sh(f"cp /data/local/tmp/{name}.xml {ort}/shared_prefs/{name}.xml")
    sh(f"chown -R {wem}:{wem} {ort}/databases {ort}/shared_prefs; restorecon -R {ort}")


# ---------- Bedienen ----------

def starten():
    return sh(f"am start -W -n {PAKET}/.MainActivity")


def baum():
    for _ in range(4):
        sh("uiautomator dump /sdcard/fenster.xml")
        x = adb("exec-out", "cat", "/sdcard/fenster.xml")
        if "<hierarchy" in x:
            return x
        time.sleep(1)
    return ""


def tippe(text):
    """Element mit genau diesem Text oder dieser Beschreibung antippen."""
    for k in re.findall(r"<node [^>]*>", baum()):
        if f'text="{text}"' in k or f'content-desc="{text}"' in k:
            a, b, c, d = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', k).groups())
            sh(f"input tap {(a + c) // 2} {(b + d) // 2}")
            time.sleep(1.2)
            return True
    print(f"  nicht gefunden: {text}")
    return False


def wischen(seite, mal):
    b, h = map(int, re.search(r"(\d+)x(\d+)", sh("wm size")).groups())
    for i in range(mal):
        if seite:
            sh(f"input swipe {int(b * .85)} {int(h * .6)} {int(b * .15)} {int(h * .6)} 180")
        else:
            sh(f"input swipe {b // 2} {int(h * .75)} {b // 2} {int(h * .35)} 180")
        time.sleep(0.7)


def bild(name):
    with open(f"{AUSGABE}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def ruckler(aktion):
    """Zeit je Bild in ms (Hälfte, 90 %, 95 %, 99 %) und Anteil zu später Bilder während [aktion]."""
    sh(f"dumpsys gfxinfo {PAKET} reset")
    aktion()
    t = sh(f"dumpsys gfxinfo {PAKET}")
    p = {k: int(v) for k, v in re.findall(r"^(\d+)th percentile: (\d+)ms", t, re.M)}
    j = re.search(r"Janky frames: \d+ \(([\d.]+)%\)", t)
    return [p.get("50"), p.get("90"), p.get("95"), p.get("99"), float(j.group(1)) if j else None]


# ---------- Messen ----------

def messen(apks):
    sdk = sh("getprop ro.build.version.sdk").strip()
    datenbank("/tmp/fz.db")
    ergebnis = {}
    for name, apk in apks:
        adb("uninstall", PAKET)
        print(name, adb("install", apk).strip()[-40:])
        einspielen("/tmp/fz.db")
        for _ in range(2):  # legt das mitgelieferte Profil ab
            starten()
            time.sleep(8)
            sh(f"am force-stop {PAKET}")
        print("  ", sh(f"cmd package compile -m speed-profile -f {PAKET}").strip())
        ergebnis[name] = {"start": [], "fertig": []}
        # Starts abwechselnd messen geht nicht (gleiche App-Kennung), darum je App am Stück und genug davon
        for i in range(13):
            sh(f"am force-stop {PAKET}")
            sh("sync; echo 3 > /proc/sys/vm/drop_caches")
            time.sleep(1)
            adb("logcat", "-c")
            a = starten()
            time.sleep(4)
            t = re.search(r"TotalTime: (\d+)", a)
            f = re.search(r"Fully drawn " + re.escape(PAKET) + r"/\S+: \+(?:(\d+)s)?(\d+)ms", adb("logcat", "-d", "-s", "ActivityTaskManager:I", "ActivityManager:I"))
            if i >= 3 and t:
                ergebnis[name]["start"].append(int(t.group(1)))
            if i >= 3 and f:
                ergebnis[name]["fertig"].append(int(f.group(1) or 0) * 1000 + int(f.group(2)))
        bild(f"{sdk}-{name}-woche")
        for was, reiter, seite, mal in [("Woche blättern", "Woche", True, 8), ("Monat blättern", "Monat", True, 6), ("Planer rollen", "Planer", False, 10), ("Agenda rollen", "Agenda", False, 10)]:
            tippe(reiter)
            ergebnis[name][was] = ruckler(lambda: wischen(seite, mal))
        ergebnis[name]["Ansicht wechseln"] = ruckler(lambda: [tippe(x) for x in ("Woche", "Agenda", "Monat", "Agenda", "Tag")])
        bild(f"{sdk}-{name}-ende")
        if tippe("Einkauf"):
            bild(f"{sdk}-{name}-einkauf")
    zeilen = [f"Android {sdk}, {TERMINE} Termine", ""]
    for name, e in ergebnis.items():
        zeilen.append(f"## {name}")
        for k, v in e.items():
            if k in ("start", "fertig"):
                zeilen.append(f"{k}: Mitte {statistics.median(v):.0f} ms, {min(v)}–{max(v)} (n={len(v)})" if v else f"{k}: –")
            else:
                zeilen.append(f"{k}: 50% {v[0]} · 90% {v[1]} · 95% {v[2]} · 99% {v[3]} ms, zu spät {v[4]} %")
        zeilen.append("")
    with open(f"{AUSGABE}/ergebnis-{sdk}.md", "w") as f:
        f.write("\n".join(zeilen))
    print("\n".join(zeilen))


# ---------- Profil: welche Teile Android vorab übersetzen soll ----------

def profil(apk):
    datenbank("/tmp/fz.db")
    adb("uninstall", PAKET)
    print(adb("install", apk).strip()[-60:])
    einspielen("/tmp/fz.db")

    def aufnehmen(rundgang, ziel):
        sh(f"am force-stop {PAKET}")
        sh(f"cmd package compile --reset {PAKET}")
        for _ in range(3):
            starten()
            time.sleep(4)
            rundgang()
            sh(f"am broadcast -a androidx.profileinstaller.action.SAVE_PROFILE -n {PAKET}/androidx.profileinstaller.ProfileInstallReceiver")
            time.sleep(2)
            sh(f"am force-stop {PAKET}")
        print(sh(f"pm dump-profiles --dump-classes-and-methods {PAKET}").strip()[-300:])
        text = adb("exec-out", "cat", f"/data/misc/profman/{PAKET}-primary.prof.txt")
        zeilen = sorted({z for z in text.splitlines() if re.match(r"^[HSP]*Lde/gamingdoodz/", z) and "BuildConfig" not in z and "$$ExternalSynthetic" not in z and "Companion;->invoke" not in z})
        if len(zeilen) < 1000:
            print(text[:500])
            sys.exit(f"Profil zu klein ({len(zeilen)} Zeilen)")
        with open(ziel, "w") as f:
            f.write("\n".join(zeilen) + "\n")
        print(ziel, len(zeilen), "Zeilen")

    def rundgang():
        for reiter, seite in [("Monat", True), ("Planer", False), ("Agenda", False), ("Tag", True), ("Woche", True)]:
            tippe(reiter)
            wischen(seite, 3)
        for bereich in ("Einkauf", "Aufgaben", "Essen"):
            if tippe(bereich):
                wischen(False, 2)
        tippe("Kalender")
        if tippe("Neuer Termin"):
            wischen(False, 1)
            sh("input keyevent KEYCODE_BACK")
            time.sleep(1)
            sh("input keyevent KEYCODE_BACK")

    os.makedirs(f"{AUSGABE}/profil", exist_ok=True)
    # Nur eigener Code: Compose und die anderen Bibliotheken bringen ihre Profile selbst mit
    aufnehmen(rundgang, f"{AUSGABE}/profil/baseline-prof.txt")


if __name__ == "__main__":
    os.makedirs(AUSGABE, exist_ok=True)
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    sh("settings put global hidden_api_policy 1")
    if sys.argv[1] == "messen":
        messen([a.split("=", 1) for a in sys.argv[2:]])
    else:
        profil(sys.argv[2])
