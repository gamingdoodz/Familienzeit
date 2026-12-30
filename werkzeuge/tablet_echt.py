#!/usr/bin/env python3
"""Tablet-Prüfung im Emulator (Profil pixel_tablet): quer und hochkant, mit echten Fingertipps.

Prüft, ob die seitliche Leiste da ist, ob ein Termin rechts in der zweiten Spalte aufgeht,
und macht Bildschirmfotos. Danach ein kurzer Zufallstest. Aufruf: tablet_echt.py (App muss installiert sein).
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PAKET = "de.gamingdoodz.familienzeit"
fehler = []


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True).stdout


def baum():
    for _ in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/fenster.xml")
        xml = adb("exec-out", "cat", "/sdcard/fenster.xml")
        if "<hierarchy" in xml:
            return ET.fromstring(xml[xml.index("<hierarchy"):])
        time.sleep(1)
    return ET.fromstring("<hierarchy/>")


def knoten(muster):
    rx = re.compile(muster)
    wurzel = baum()
    # Frisch gestarteter Emulator: „Pixel Launcher isn't responding“ verdeckt alles, einfach weiter warten lassen
    for n in wurzel.iter("node"):
        if re.search(r"isn.t responding|reagiert nicht", n.get("text", "")):
            for w in wurzel.iter("node"):
                if re.fullmatch(r"Wait|Warten", w.get("text", "")):
                    x, y = mitte(w)
                    adb("shell", "input", "tap", str(x), str(y))
                    time.sleep(2)
                    wurzel = baum()
                    break
            break
    eltern = {k: e for e in wurzel.iter() for k in e}
    for n in wurzel.iter("node"):
        if rx.search(n.get("text", "")) or rx.search(n.get("content-desc", "")):
            k = n
            while k is not None and k.get("clickable") != "true":
                k = eltern.get(k)
            yield n, k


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


def sichtbar(k, rechts):
    """Ganz auf dem Bildschirm (vorbereitete Nachbarwochen liegen daneben). Pixel Tablet: quer 2560, hochkant 1600 px breit.
    rechts=True: quer, rechte Hälfte (Spalte Als Nächstes). rechts=False: hochkant."""
    a, _, c, _ = map(int, re.findall(r"\d+", k.get("bounds")))
    return a > 1280 and c <= 2560 if rechts else a >= 0 and c <= 1600


def tippe(muster, sek=10, rechts=None):
    ende = time.time() + sek
    while time.time() < ende:
        for _, k in knoten(muster):
            if k is not None and k.tag == "node" and (rechts is None or sichtbar(k, rechts)):
                x, y = mitte(k)
                adb("shell", "input", "tap", str(x), str(y))
                time.sleep(1.5)
                return True
        time.sleep(0.7)
    return False


def schritt(name, ok):
    print(f"[tablet] {name}: {'OK' if ok else 'FEHLT'}")
    if not ok:
        fehler.append(name)
        texte = " | ".join(t for n in baum().iter("node") for t in [n.get("text") or n.get("content-desc")] if t)
        print(f"   Bildschirm: {texte[:900]}")


def bild(datei):
    with open(f"ausgabe-emulator/tablet-{datei}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def drehen(quer):
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "0" if quer else "1")
    time.sleep(3)


print("[tablet] Bildschirm:", adb("shell", "wm", "size").strip(), adb("shell", "wm", "density").strip())
time.sleep(20)  # Emulator erst zur Ruhe kommen lassen (Launcher hängt sonst gern)
adb("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS")
adb("shell", "pm", "clear", PAKET)
adb("shell", "pm", "grant", PAKET, "android.permission.POST_NOTIFICATIONS")
drehen(quer=True)
adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
time.sleep(4)
# Im Querformat steht „Erst mal umsehen“ unter dem sichtbaren Teil: hochschieben, bis er da ist
for _ in range(5):
    if tippe(r"^Erst mal umsehen$", 2):
        break
    adb("shell", "input", "swipe", "1280", "1100", "1280", "400", "400")
    time.sleep(1)
schritt("Fragen überspringen", tippe(r"^Überspringen$", 20))
schritt("Tutorial überspringen", tippe(r"^Überspringen$", 10))
schritt("Kalender sichtbar", da(r"^Menü$", 20))
bild("01-quer-woche")
schritt("Seitliche Leiste mit Einkauf", da(r"^Einkauf", 5))
schritt("Spalte Als Nächstes", da(r"^Als Nächstes$", 5))
schritt("Termin antippen", tippe(r" Uhr(,|$)", 5, rechts=True))
schritt("Termin rechts in der Spalte", da(r"^Schließen$", 5) and da(r"^Teilen$", 5))
bild("02-quer-termin")
tippe(r"^Schließen$", 3)
schritt("Spalte zurück auf Als Nächstes", da(r"^Als Nächstes$", 5))
schritt("Einkauf öffnen", tippe(r"^Einkauf", 5))
bild("03-quer-einkauf")
tippe(r"^Kalender$", 5)
tippe(r"^Monat$", 5)
bild("04-quer-monat")

drehen(quer=False)
schritt("Hochkant: Kalender sichtbar", da(r"^Menü$", 15))
tippe(r"^Woche$", 5)
bild("05-hoch-woche")
schritt("Hochkant: keine zweite Spalte", not da(r"^Als Nächstes$", 2))
tippe(r"^Tag$", 5)
schritt("Hochkant: Termin antippen", tippe(r" Uhr(,|$)", 5, rechts=False))
schritt("Hochkant: Termin als Blatt", da(r"^Teilen$", 5))
bild("06-hoch-termin")
schritt("Teilen öffnet die Kacheln", tippe(r"^Teilen$", 5) and da(r"^Einladungskarte$", 5))
bild("06-hoch-teilen")
schritt("QR-Code zum Scannen", tippe(r"^QR-Code$", 5) and da(r"^Zum Scannen zeigen$", 5))
bild("06-hoch-qr")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
schritt("Zurück zu den Kacheln", da(r"^Einladungskarte$", 5))
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
schritt("Zurück zum Termin", da(r"^Teilen$", 5) and not da(r"^Einladungskarte$", 1))
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)
tippe(r"^Menü$", 5)
tippe(r"^Einstellungen$", 5)
bild("07-hoch-einstellungen")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
time.sleep(1)

# Zufallstest mit Drehen dazwischen
adb("logcat", "-c")
for quer in (True, False):
    drehen(quer)
    adb("shell", "am", "start", "-n", f"{PAKET}/.MainActivity")
    time.sleep(2)
    out = adb("shell", "monkey", "-p", PAKET, "--pct-syskeys", "0", "--pct-appswitch", "5",
              "--throttle", "120", "-s", "4712", "-v", "1200")
    if re.search(rf"// (CRASH|NOT RESPONDING): {PAKET}", out):
        schritt(f"Zufallstest {'quer' if quer else 'hochkant'} ohne Absturz", False)
        print("\n".join(l for l in out.splitlines() if l.startswith("//"))[:3000])
log = adb("logcat", "-d")
if re.search(r"FATAL EXCEPTION", log) and PAKET in log[log.find("FATAL EXCEPTION"):log.find("FATAL EXCEPTION") + 3000]:
    schritt("Kein Absturz im Protokoll", False)
    print(log[log.find("FATAL EXCEPTION"):log.find("FATAL EXCEPTION") + 3000])
bild("08-ende")
drehen(quer=True)

if fehler:
    print("::error::Tablet-Prüfung: " + ", ".join(fehler))
    sys.exit(1)
print("[tablet] alles OK")
