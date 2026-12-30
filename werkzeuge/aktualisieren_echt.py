#!/usr/bin/env python3
"""Prüft auf dem Emulator, ob ein Update von der bisherigen Version alle Daten behält.

Aufruf: aktualisieren_echt.py <alt.apk> <neu.apk>   (beide mit demselben Schlüssel signiert, Test-Server)
1. Alte Version frisch installieren, Familie gründen, Termin, Einkauf und Aufgabe eintragen, Design wählen.
2. Neue Version darüber installieren (wie Play es macht): alles muss noch da sein, Neues muss gehen.
3. Datum auf Silvester stellen: Hinweis zum Fest kommt genau einmal, „Gruß senden“ öffnet die passende Karte.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PAKET = "de.gamingdoodz.familienzeit"
ALT, NEU = sys.argv[1], sys.argv[2]
fehler = []


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True).stdout


def baum():
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/fenster.xml")
        xml = adb("exec-out", "cat", "/sdcard/fenster.xml")
        if "<hierarchy" in xml:
            wurzel = ET.fromstring(xml[xml.index("<hierarchy"):])
            # „… isn't responding“ vom Launcher des Emulators, nicht von der App
            warten = next((n for n in wurzel.iter("node") if n.get("text") == "Wait"), None)
            if warten is None:
                return wurzel
            tippe_element(warten)
        time.sleep(1)
    return ET.fromstring("<hierarchy/>")


def finde(muster, antippbar=False):
    """Erstes Element, dessen Text oder Beschreibung passt. Eingabefelder zählen nicht: Was dort steht, ist noch nicht gespeichert.
    antippbar=True: der Knopf darum herum (Überschriften mit gleichem Text wie der Knopf fallen damit weg)."""
    rx = re.compile(muster)
    wurzel = baum()
    eltern = {k: e for e in wurzel.iter() for k in e}
    for n in wurzel.iter("node"):
        if n.get("class") == "android.widget.EditText" or not (rx.search(n.get("text", "")) or rx.search(n.get("content-desc", ""))):
            continue
        k = n
        while antippbar and k is not None and k.get("clickable") != "true":
            k = eltern.get(k)
        if k is not None:
            return k
    return None


def tippe_element(n):
    a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
    adb("shell", "input", "tap", str((a + c) // 2), str((b + d) // 2))
    time.sleep(1.5)


def warte(muster, sek=10, antippbar=False):
    ende = time.time() + sek
    while True:
        n = finde(muster, antippbar)
        if n is not None or time.time() > ende:
            return n
        time.sleep(0.7)


def tippe(muster, sek=10):
    n = warte(muster, sek, antippbar=True)
    if n is not None:
        tippe_element(n)
    return n is not None


def hoch():
    adb("shell", "input", "swipe", "540", "1700", "540", "900", "400")
    time.sleep(1)


def rolle_zu(muster, mal=6):
    for _ in range(mal):
        n = warte(muster, 2)
        if n is not None:
            return n
        hoch()
    return None


def eingabefelder():
    return [n for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]


def schreibe(feld, text, versuche=8):
    """Schreibt in das Feld und sieht nach, ob es ankam: Der langsame Emulator verschluckt manchmal Eingaben."""
    for versuch in range(versuche):
        ende = time.time() + 10
        while len(felder := eingabefelder()) <= feld and time.time() < ende:
            time.sleep(0.7)
        if len(felder) <= feld:
            return False
        if versuch and len(felder) > 1:  # Erst ein anderes Feld: der Wechsel verbindet die Tastatur neu
            tippe_element(felder[feld - 1])
        tippe_element(felder[feld])
        # Gleich nach dem Start braucht die Tastatur des Emulators lange; vorher gehen Eingaben verloren
        ende = time.time() + 8
        while "mInputShown=true" not in adb("shell", "dumpsys", "input_method") and time.time() < ende:
            time.sleep(1)
        time.sleep(1 + versuch)
        rest = len(felder[feld].get("text") or "") if versuch else 0
        if rest:
            adb("shell", "input", "keyevent", "KEYCODE_MOVE_END", *["KEYCODE_DEL"] * rest)
        adb("shell", "input", "text", text.replace(" ", "%s"))
        time.sleep(2 + versuch)
        felder = eingabefelder()
        if len(felder) > feld and (felder[feld].get("text") or "").strip().lower() == text.lower():
            return True
        print(f"   Eingabe „{text}“ kam nicht an (Versuch {versuch + 1}): {[f.get('text') for f in felder]}")
        print("   Vorn: " + " ".join(z.strip() for z in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus" in z))
        print("   Tastatur: " + " ".join(z.strip() for z in adb("shell", "dumpsys", "input_method").splitlines() if re.search(r"mInputShown|mServedView=|mCurClient=|mShowRequested", z))[:600])
        print("   ANR: " + " / ".join(z[:160] for z in adb("logcat", "-d", "-b", "events").splitlines() if "am_anr" in z)[:500])
        bild(f"eingabe-{versuch + 1}")
    return False


def tastatur_weg():
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)


def schritt(name, ok):
    print(f"{name}: {'OK' if ok else 'FEHLT'}", flush=True)
    if not ok:
        fehler.append(name)
        print("   Bildschirm: " + " | ".join(t for n in baum().iter("node") for t in [n.get("text") or n.get("content-desc")] if t)[:900])
    bild(re.sub(r"\W+", "-", name.lower()))


def bild(name):
    with open(f"ausgabe-emulator/update-{bild.nr:02}-{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    bild.nr += 1


bild.nr = 1


def starten():
    adb("shell", "am", "force-stop", PAKET)
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
    time.sleep(3)
    return warte(r"^Menü$", 25) is not None


def installieren(apk):
    aus = subprocess.run(["adb", "install", "-r", apk], capture_output=True, text=True)
    return "Success" in aus.stdout or print(aus.stdout, aus.stderr)


def version():
    return re.search(r"versionCode=(\d+)", adb("shell", "dumpsys", "package", PAKET)).group(1)


# ---------- 1. Alte Version mit Daten ----------
time.sleep(60)  # Der frisch gestartete Emulator richtet sich noch ein und verschluckt so lange Eingaben
adb("uninstall", PAKET)
schritt("Alte Version installiert", installieren(ALT))
print("Alt:", version())
adb("shell", "pm", "grant", PAKET, "android.permission.POST_NOTIFICATIONS")
for anlauf in range(4):
    # Hängt der Startbildschirm des Emulators („isn't responding“), kommen Eingaben auch danach nicht mehr richtig an.
    # Dann hilft nur: Meldung schließen und die App ganz neu öffnen.
    tippe(r"^Close app$", 2)
    adb("shell", "am", "force-stop", PAKET)
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
    time.sleep(5)
    tippe(r"^Close app$", 1)
    tippe(r"^Familie gründen$")
    if schreibe(0, "Kev", 3) and schreibe(1, "Familie Update", 3):
        break
    print(f"   Emulator nimmt keine Eingaben an (Anlauf {anlauf + 1}), noch einmal von vorn")
    adb("shell", "am", "force-stop", "com.google.android.apps.nexuslauncher")
    time.sleep(20)
tastatur_weg()
tippe(r"^Familie gründen$")
warte(r"^Weiter$|^Überspringen$|^Willkommen in|^Zum Kalender$", 30)
for _ in range(14):
    if warte(r"^Neuer Termin$", 2) is not None:
        break
    if not tippe(r"^(Überspringen|Weiter|Zum Kalender|Los geht’s)$", 2):
        hoch()
schritt("Alt: Familie gegründet", warte(r"^Neuer Termin$", 10) is not None)
if fehler:  # ohne Familie sagt der Rest nichts aus
    sys.exit(1)
tippe(r"^Neuer Termin$")
warte(r"^Speichern$")
schreibe(0, "Zahnarzt Update")
tastatur_weg()
tippe(r"^Speichern$")
schritt("Alt: Termin eingetragen", rolle_zu(r"Zahnarzt Update") is not None)
starten()
tippe(r"^Einkauf")
schreibe(0, "Haferflocken")
adb("shell", "input", "keyevent", "KEYCODE_ENTER")
time.sleep(1)
tastatur_weg()
schritt("Alt: Einkauf eingetragen", warte(r"^Haferflocken", 6) is not None)
starten()
tippe(r"^Aufgaben")
tippe(r"^Neue Aufgabe$")
schreibe(0, "Blumen giessen")
tastatur_weg()
tippe(r"^(Speichern|Eintragen|Fertig)$")
schritt("Alt: Aufgabe eingetragen", warte(r"^Blumen giessen", 6) is not None)
time.sleep(12)  # Letzte Änderungen gehen gesammelt zum Server

# ---------- 2. Update darüber ----------
adb("logcat", "-c")
schritt("Update installiert", installieren(NEU))
print("Neu:", version())
schritt("Neu: startet mit der Familie", starten())
schritt("Neu: Termin ist da", rolle_zu(r"Zahnarzt Update") is not None)
starten()
tippe(r"^Einkauf")
schritt("Neu: Einkauf ist da", warte(r"^Haferflocken", 10) is not None)
tippe(r"^Aufgaben")
schritt("Neu: Aufgabe ist da", warte(r"^Blumen giessen", 10) is not None)
starten()
tippe(r"^Menü$")
tippe(r"^Einstellungen$")
tippe(r"^Familie$")
schritt("Neu: Familie heißt noch so", rolle_zu(r"Familie Update", 3) is not None and warte(r"^Kev", 3) is not None)
# Eintragen und Abgleich gehen weiter
starten()
tippe(r"^Neuer Termin$")
warte(r"^Speichern$")
schreibe(0, "Nach dem Update")
tastatur_weg()
tippe(r"^Speichern$")
schritt("Neu: Termin eintragen geht", rolle_zu(r"Nach dem Update") is not None)

# ---------- 3. Hinweis zum Fest ----------
adb("root")
time.sleep(3)
adb("wait-for-device")
adb("shell", "settings", "put", "global", "auto_time", "0")
adb("shell", "am", "force-stop", PAKET)
jahr = int(adb("shell", "date", "+%Y"))
if adb("shell", "date", "+%m%d%H").strip() >= "123110":
    jahr += 1
adb("shell", "date", f"12310955{jahr}.00")
adb("shell", "am", "broadcast", "-a", "android.intent.action.TIME_SET", "-n", f"{PAKET}/.benachrichtigung.Wecker")
starten()


def hinweis():
    return "Heute ist Silvester" in adb("shell", "dumpsys", "notification", "--noredact")


schritt("Vor 10 Uhr noch kein Hinweis", not hinweis())
adb("shell", "date", f"12310959{jahr}.50")
adb("shell", "am", "broadcast", "-a", "android.intent.action.TIME_SET", "-n", f"{PAKET}/.benachrichtigung.Wecker")
ende = time.time() + 60
while time.time() < ende and not hinweis():
    time.sleep(3)
schritt("Hinweis zu Silvester kommt", hinweis())
adb("shell", "input", "keyevent", "KEYCODE_HOME")
time.sleep(2)
for versuch in range(3):
    if versuch % 2 == 0:
        adb("shell", "cmd", "statusbar", "expand-notifications")
    else:
        adb("shell", "input", "swipe", "540", "5", "540", "1600", "400")
    n = warte(r"^Heute ist Silvester$", 6)
    bild(f"leiste-{versuch + 1}")
    if n is not None:
        tippe_element(n)
        break
    print("   Leiste: " + " | ".join(t for k in baum().iter("node") for t in [k.get("text") or k.get("content-desc")] if t)[:900])
schritt("Hinweis öffnet die Silvesterkarte", warte(r"^Gruß senden$", 15) is not None and warte(r"Vorschau der Karte: Frohes neues Jahr", 5) is not None)
adb("shell", "cmd", "statusbar", "collapse")
starten()
time.sleep(12)
schritt("Hinweis kommt nur einmal", not hinweis())

protokoll = adb("logcat", "-d", "-b", "crash")
schritt("Kein Absturz", PAKET not in protokoll)
if PAKET in protokoll:
    print(protokoll[-4000:])
print("Ergebnis:", "alles OK" if not fehler else "Fehler bei: " + ", ".join(fehler))
sys.exit(1 if fehler else 0)
