#!/usr/bin/env python3
"""Prüft auf dem Emulator mit echten Fingertipps (adb input tap), ob wichtige Knöpfe etwas tun.

Läuft ohne Testbibliothek in der App, darum auch mit der verkleinerten Release-App (R8).
Aufruf: knoepfe_echt.py <name>   (App muss installiert sein, Daten werden gelöscht)
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PAKET = "de.gamingdoodz.familienzeit"
NAME = sys.argv[1] if len(sys.argv) > 1 else "app"
fehler = []


def adb(*args, check=False):
    return subprocess.run(["adb", *args], capture_output=True, text=True, check=check).stdout


def baum():
    for _ in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/fenster.xml")
        xml = adb("exec-out", "cat", "/sdcard/fenster.xml")
        if "<hierarchy" in xml:
            return ET.fromstring(xml[xml.index("<hierarchy"):])
        time.sleep(1)
    return ET.fromstring("<hierarchy/>")


def knoten(muster, antippbar=False):
    """Knoten mit passendem Text. antippbar=True: stattdessen das nächste antippbare Element darüber (Compose-Knöpfe)."""
    rx = re.compile(muster)
    wurzel = baum()
    eltern = {k: e for e in wurzel.iter() for k in e}
    for n in wurzel.iter("node"):
        if rx.search(n.get("text", "")) or rx.search(n.get("content-desc", "")):
            if not antippbar:
                yield n
                continue
            k = n
            while k is not None and k.get("clickable") != "true":
                k = eltern.get(k)
            if k is not None and k.tag == "node":
                yield k


def mitte(n):
    a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
    return (a + c) // 2, (b + d) // 2


def da(muster, sek=10):
    ende = time.time() + sek
    while time.time() < ende:
        if any(True for _ in knoten(muster)):
            return True
        time.sleep(0.7)
    return False


def tippe(muster, sek=10):
    ende = time.time() + sek
    while time.time() < ende:
        for n in knoten(muster, antippbar=True):
            x, y = mitte(n)
            adb("shell", "input", "tap", str(x), str(y))
            time.sleep(1.5)
            return True
        time.sleep(0.7)
    return False


def wische_hoch():
    adb("shell", "input", "swipe", "540", "1800", "540", "700", "400")
    time.sleep(1)


def texte():
    return " | ".join(t for n in baum().iter("node") for t in [n.get("text") or n.get("content-desc")] if t)[:900]


def zurueck(n=1):
    for _ in range(n):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)


def schritt(name, ok):
    print(f"[{NAME}] {name}: {'OK' if ok else 'KEINE WIRKUNG'}")
    if not ok:
        fehler.append(name)
        print(f"   Bildschirm: {texte()}")


def bild(datei):
    with open(f"ausgabe-emulator/{NAME}-{datei}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


# ---------- Start, Familie gründen ----------
adb("shell", "pm", "clear", PAKET)
adb("shell", "pm", "grant", PAKET, "android.permission.POST_NOTIFICATIONS")
adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
time.sleep(4)
tippe(r"^Familie gründen$")
time.sleep(1)
felder = [n for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]
for feld, wert in zip(felder, ["Kev", "Familie%sEcht"]):
    x, y = mitte(feld)
    adb("shell", "input", "tap", str(x), str(y))
    adb("shell", "input", "text", wert)
adb("shell", "input", "keyevent", "KEYCODE_ESCAPE")
time.sleep(1)
tippe(r"^Familie gründen$")
schritt("Familie gründen", da(r"Zum Kalender", 30))
for _ in range(4):
    if not tippe(r"^Zum Kalender$", 3):
        break
schritt("Kalender sichtbar", da(r"^Neuer Termin$", 15))
bild("1-kalender")

# ---------- Neuer Termin: Beginn-Datum und -Uhrzeit ----------
tippe(r"^Neuer Termin$")
schritt("Neuer Termin öffnet", da(r"Speichern", 10))
datum = re.compile(r"^\w\w\., \d+\. ")
ziel = next((n for n in baum().iter("node") if datum.search(n.get("text", ""))), None)
if ziel is not None:
    x, y = mitte(ziel)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)
    bild("2-datum")
    schritt("Beginn-Datum öffnet Kalenderblatt", da(r"^(OK|Abbrechen)$", 5))
    zurueck()
else:
    schritt("Beginn-Datum gefunden", False)
uhr = re.compile(r"^\d\d:\d\d$")
ziel = next((n for n in baum().iter("node") if uhr.search(n.get("text", ""))), None)
if ziel is not None:
    x, y = mitte(ziel)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)
    bild("3-uhrzeit")
    schritt("Beginn-Uhrzeit öffnet Uhr", da(r"^(OK|Abbrechen)$", 5))
    zurueck()
else:
    schritt("Beginn-Uhrzeit gefunden", False)
tippe(r"^1½ Std\.$")
schritt("Länge 1½ Std. wählbar", da(r"^11:30$", 4))
zurueck(2)
tippe(r"^Verwerfen$", 2)
time.sleep(1)

# ---------- Familie: Person ohne Handy ----------
da(r"^Familie$", 10)
tippe(r"^Familie$")
schritt("Familie öffnet", da(r"Jemanden einladen", 10))
for _ in range(3):
    if da(r"Person ohne Handy hinzufügen", 2):
        break
    wische_hoch()
tippe(r"Person ohne Handy hinzufügen")
bild("4-person")
schritt("Person ohne Handy hinzufügen öffnet", da(r"^(Name|Neue Person|Speichern)$", 6))
zurueck(3)
time.sleep(1)

# ---------- Einstellungen: Abo-Link ----------
adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
time.sleep(2)
tippe(r"^Einstellungen$")
tippe(r"Google Kalender und Abo")
for _ in range(4):
    if da(r"Abo-Link für", 2):
        break
    wische_hoch()
wische_hoch()
tippe(r"^Abo-Link für")
time.sleep(4)
bild("5-abo")
schritt("Abo-Link erstellen", da(r"/abo/|Link kopieren|Kopieren|Teilen", 10))

print(f"[{NAME}] Ergebnis: {'alles OK' if not fehler else 'Fehler bei: ' + ', '.join(fehler)}")
sys.exit(1 if fehler else 0)
