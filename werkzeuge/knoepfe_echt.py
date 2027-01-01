#!/usr/bin/env python3
"""Prüft auf dem Emulator mit echten Fingertipps (adb input tap), ob wichtige Knöpfe etwas tun.

Läuft ohne Testbibliothek in der App, darum auch mit der verkleinerten Release-App (R8).
Aufruf: knoepfe_echt.py <name>   (App muss installiert sein, Daten werden gelöscht)
Mit <name> „release“ zusätzlich die Teile, die R8 leicht kaputt macht und die sonst nur mit der Debug-App
getestet sind: Neuerungen, Rezepte aus dem Kochbuch, Konto auf zweites Gerät holen, Termine vom Foto.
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


def roher_baum():
    for _ in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/fenster.xml")
        xml = adb("exec-out", "cat", "/sdcard/fenster.xml")
        if "<hierarchy" in xml:
            return ET.fromstring(xml[xml.index("<hierarchy"):])
        time.sleep(1)
    return ET.fromstring("<hierarchy/>")


def baum():
    """Fensterinhalt. Systemmeldung „… isn't responding“ (Launcher des Emulators, nicht die App) wird weggetippt."""
    wurzel = roher_baum()
    for _ in range(5):
        if not any(re.search(r"isn.t responding|reagiert nicht", n.get("text", "")) for n in wurzel.iter("node")):
            break
        knopf = next((w for w in wurzel.iter("node") if re.fullmatch(r"Wait|Warten", w.get("text", ""))), None)
        if knopf is None:
            break
        print(f"[{NAME}] Systemmeldung „reagiert nicht“ weggetippt")
        x, y = mitte(knopf)
        adb("shell", "input", "tap", str(x), str(y))
        time.sleep(2)
        wurzel = roher_baum()
    return wurzel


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


def tastatur_weg():
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        zurueck()


def schritt(name, ok):
    print(f"[{NAME}] {name}: {'OK' if ok else 'KEINE WIRKUNG'}")
    if not ok:
        fehler.append(name)
        print(f"   Bildschirm: {texte()}")


def bild(datei):
    with open(f"ausgabe-emulator/{NAME}-{datei}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def neu_starten():
    adb("shell", "am", "force-stop", PAKET)
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
    time.sleep(3)
    da(r"^Menü$", 15)


def tippe_bild(muster, datei, sek=10):
    ok = tippe(muster, sek)
    bild(datei)
    return ok


def element(rx):
    return next((n for n in baum().iter("node") if re.search(rx, n.get("text", ""))), None)


def tippe_element(n):
    x, y = mitte(n)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)


# Wie bei Kev: große Schrift (zweites Argument "gross")
if len(sys.argv) > 2 and sys.argv[2] == "gross":
    adb("shell", "settings", "put", "system", "font_scale", "1.6")
    adb("shell", "wm", "density", "480")
else:
    adb("shell", "settings", "put", "system", "font_scale", "1.0")
    adb("shell", "wm", "density", "reset")

# ---------- Start, Familie gründen ----------
adb("logcat", "-c")
adb("shell", "pm", "clear", PAKET)
adb("shell", "pm", "grant", PAKET, "android.permission.POST_NOTIFICATIONS")
# Auf Android 8 fragt die Tastatur mitten im Test nach den Kontakten und verdeckt die App
adb("shell", "pm", "grant", "com.google.android.inputmethod.latin", "android.permission.READ_CONTACTS")
for _ in range(3):
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
    time.sleep(4)
    # Kurz nach dem Hochfahren schiebt sich manchmal der Startbildschirm des Emulators vor die App, dann noch einmal
    # öffnen. Einen Absturz der App meldet emulator.sh trotzdem (Prüfung des Protokolls).
    if any(PAKET in z for z in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus" in z):
        break
    # Stürzt eine Systemapp des Emulators ab, liegt ihre Meldung über allem
    tippe(r"^Close app$", 1)
    print(f"[{NAME}] App ist nicht vorn, noch einmal öffnen")
tippe(r"^Familie gründen$")
time.sleep(1)
# Bis zu drei Versuche: eine Systemmeldung des Emulators („reagiert nicht“) kann die Eingabe verschlucken,
# dann bleiben die Felder leer. Erst weiter, wenn beide Texte wirklich drinstehen.
for versuch in range(3):
    felder = [n for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]
    if not felder:  # Antippen von „Familie gründen“ kam nicht an
        tippe(r"^Familie gründen$")
        time.sleep(1)
        felder = [n for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]
    for feld, wert in zip(felder, ["Kev", "Familie%sEcht"]):
        if wert.replace("%s", " ") in (feld.get("text") or ""):
            continue
        tippe_element(feld)
        adb("shell", "input", "text", wert)
    time.sleep(1)
    eingaben = [n.get("text") or "" for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]
    if any("Kev" in t for t in eingaben) and any("Familie Echt" in t for t in eingaben):
        break
    print(f"[{NAME}] Eingabe kam nicht an (Versuch {versuch + 1}), noch einmal")
    print(f"   Bildschirm: {texte()}")
    print("   Vorn: " + " ".join(z.strip() for z in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus" in z))
if felder:  # Tastatur zu. Ohne Eingabefeld würde die Taste die App verlassen
    adb("shell", "input", "keyevent", "KEYCODE_ESCAPE")
time.sleep(1)
tippe(r"^Familie gründen$")
schritt("Familie gründen", da(r"^Weiter$|^Willkommen in", 30))
# Erst der Wiederherstellungscode („Weiter“), dann zwei Fragen und das Tutorial über dem Kalender: beides überspringen
for _ in range(14):
    if da(r"^Neuer Termin$", 2):
        break
    if not tippe(r"^(Überspringen|Los geht’s)$", 2) and not tippe(r"^Weiter$", 1):
        wische_hoch()
schritt("Kalender sichtbar", da(r"^Neuer Termin$", 15))
bild("01-kalender")

# ---------- Neuer Termin: Datum, Uhrzeit, Länge ----------
tippe(r"^Neuer Termin$")
schritt("Neuer Termin öffnet", da(r"Speichern", 10))
bild("02-neuer-termin")
# Mit offener Tastatur steht „Wann?“ auf kleinen Bildschirmen darunter: wie ein Mensch etwas hochschieben, Tastatur bleibt offen
for _ in range(3):
    if element(r"^\w\w\., \d+\. ") is not None and element(r"^\d{1,2}:\d\d$") is not None:
        break
    adb("shell", "input", "swipe", "540", "1150", "540", "800", "500")
    time.sleep(1)
n = element(r"^\w\w\., \d+\. ")
if n is not None:
    tippe_element(n)
    bild("03-datum")
    schritt("Beginn-Datum öffnet Kalenderblatt", da(r"^(OK|Abbrechen)$", 5))
    ok = element(r"^OK$")
    schritt("Kalenderblatt: OK-Knopf sichtbar", ok is not None)
    if ok is not None:
        tippe_element(ok)
    else:
        zurueck()
    schritt("Kalenderblatt schließt", not da(r"^Abbrechen$", 2))
else:
    schritt("Beginn-Datum gefunden", False)
n = element(r"^\d{1,2}:\d\d$")  # „9:00“ (neuer Termin nach 23 Uhr: morgen 9 Uhr)
if n is not None:
    tippe_element(n)
    bild("04-uhrzeit")
    schritt("Beginn-Uhrzeit öffnet Uhr", da(r"^(OK|Abbrechen)$", 5))
    ok = element(r"^OK$")
    schritt("Uhr: OK-Knopf sichtbar", ok is not None)
    if ok is not None:
        tippe_element(ok)
    else:
        zurueck()
    schritt("Uhr schließt", not da(r"^Abbrechen$", 2))
else:
    schritt("Beginn-Uhrzeit gefunden", False)
# Tastatur weg (Titel hat den Fokus): Zurück schließt zuerst nur die Tastatur
if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
    zurueck()
for _ in range(3):
    if da(r"^2 Std\.$", 1):
        break
    adb("shell", "input", "swipe", "540", "1600", "540", "900", "500")
    time.sleep(1)
def zeit_texte():
    # Uhrzeiten und Daten (ab 22 Uhr endet der Termin morgen: dann ändert sich das Ende-Datum, nicht nur die Uhrzeit)
    return [t for n in baum().iter("node") for t in (n.get("text", ""), n.get("content-desc", ""))
            if t and re.search(r"\d{1,2}:\d\d|\d{1,2}\.\s?\w", t) and not t.startswith("2 Std")]
zeiten = zeit_texte()
tippe(r"^2 Std\.$")
zeiten2 = zeit_texte()
schritt(f"Länge 2 Std. ändert Ende ({zeiten} -> {zeiten2})", zeiten != zeiten2)

# ---------- Familie: Person ohne Handy ----------
neu_starten()
tippe(r"^Menü$")
tippe(r"^Einstellungen$")
tippe(r"^Familie$")
schritt("Familie öffnet", da(r"Jemanden einladen", 10))
bild("05-familie")
for _ in range(4):
    if da(r"Person ohne Handy hinzufügen", 2):
        break
    wische_hoch()
tippe_bild(r"Person ohne Handy hinzufügen", "06-person")
schritt("Person ohne Handy hinzufügen öffnet", da(r"^Neue Person$", 6))

# ---------- Einstellungen: Abo-Link ----------
neu_starten()
tippe(r"^Menü$")
tippe(r"^Einstellungen$")
for _ in range(3):
    if da(r"Andere Kalender", 2):
        break
    wische_hoch()
# Steht der Eintrag ganz unten am Rand, ein Stück weiter schieben, damit der Tipp sicher trifft
adb("shell", "input", "swipe", "540", "1500", "540", "1000", "400")
time.sleep(1)
tippe(r"Andere Kalender")
schritt("Andere Kalender öffnet", da(r"Termine dort auch zeigen", 8))
for _ in range(5):
    if da(r"^Abo-Link für .* erstellen$", 2):
        break
    wische_hoch()
bild("07-abo-vorher")
tippe(r"^Abo-Link für .* erstellen$")
# Vor dem Einschalten fragt die App nach (wer den Link hat, kann mitlesen)
schritt("Abo-Link fragt vorher nach", da(r"^Abo-Link einschalten\?$", 6))
# Auf Android 8 klappt hier von selbst die Tastatur auf und schiebt den Dialog hoch, der Tipp träfe sonst eine Taste
time.sleep(2)
tastatur_weg()
tippe(r"^Einschalten$")
time.sleep(4)
bild("08-abo-nachher")
schritt("Abo-Link erstellen", da(r"^(Kopieren|Teilen)$", 10))


def felder():
    return [n for n in baum().iter("node") if n.get("class") == "android.widget.EditText"]


def rolle_zu(muster, mal=5):
    for _ in range(mal):
        if da(muster, 2):
            return True
        wische_hoch()
    return da(muster, 2)


def neue_teile():
    # ---------- Neuerungen: Texte aus assets/neuerungen.txt ----------
    neu_starten()
    tippe(r"^Menü$")
    tippe(r"^Einstellungen$")
    rolle_zu(r"^Über die App$")
    tippe(r"^Über die App$")
    tippe(r"^Neuerungen$")
    with open("app/src/main/assets/neuerungen.txt", encoding="utf-8") as f:
        erster = next(z.split("|")[1].strip() for z in f if "|" in z and not z.startswith("#"))
    schritt("Neuerungen zeigen die neueste Ausgabe", da("^" + re.escape(erster) + "$", 8))
    bild("09-neuerungen")

    # ---------- Essen: Zutaten aus dem Kochbuch (rezepte.json, Gericht nicht in der eigenen Liste), dann auf die Einkaufsliste ----------
    neu_starten()
    tippe(r"^Essen")
    tippe(r"^Gericht eintragen$")
    schritt("Gericht eintragen öffnet", da(r"^Was gibt es\?$", 8))
    if felder():
        tippe_element(felder()[0])
        adb("shell", "input", "text", "Moussaka")
        time.sleep(2)
    schritt("Zutaten aus dem Kochbuch", any("Rinderhackfleisch" in (n.get("text") or "") for n in felder()))
    bild("10-gericht")
    tastatur_weg()
    tippe(r"^Speichern$")
    schritt("Was fehlt noch? öffnet", da(r"^Was fehlt noch\?", 8))
    bild("11-was-fehlt")
    tippe(r"^\d+ auf die Liste$")
    time.sleep(2)
    tippe(r"^Einkauf")
    schritt("Zutaten stehen auf der Einkaufsliste", rolle_zu(r"Rinderhackfleisch"))
    bild("12-einkauf")

    # ---------- Termine vom Foto: Texterkennung laden und ein Beispielfoto lesen ----------
    adb("push", "app/src/androidTest/assets/fotos/druck_schulkalender.jpg", "/sdcard/Pictures/schulkalender.jpg")
    adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary")
    # Vor Android 11 gibt es scan_volume nicht, dort liest diese Meldung das Bild ein
    adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
        "-d", "file:///sdcard/Pictures/schulkalender.jpg")
    time.sleep(3)
    zeilen = adb("shell", "content", "query", "--uri", "content://media/external/images/media", "--projection", "_id:_display_name")
    m = re.search(r"_id=(\d+), _display_name=schulkalender", zeilen)
    if m is None:
        schritt("Beispielfoto auf dem Gerät", False)
    else:
        adb("shell", "am", "force-stop", PAKET)
        print(adb("shell", "am", "start", "-W", "-a", "android.intent.action.SEND", "-t", "image/jpeg",
                  # -d zusätzlich: „am“ gibt die Leseerlaubnis nur für die Adresse im Intent weiter, nicht für EXTRA_STREAM
                  "-d", f"content://media/external/images/media/{m.group(1)}",
                  "--eu", "android.intent.extra.STREAM", f"content://media/external/images/media/{m.group(1)}",
                  "--grant-read-uri-permission", "-n", f"{PAKET}/.MainActivity"))
        schritt("Geteiltes Foto öffnet Termine vom Foto", da(r"^Jetzt laden$", 20))
        tippe(r"^Jetzt laden$")
        schritt("Texterkennung findet Termine", da(r"^\d+ Termine eintragen$", 120))
        bild("13-foto")
        tippe(r"^\d+ Termine eintragen$")
        schritt("Termine vom Foto eingetragen", da(r"^Rückgängig machen$", 15))

    # ---------- Zweites Gerät: Code ansehen, App leeren, Konto mit dem Code holen ----------
    neu_starten()
    tippe(r"^Menü$")
    tippe(r"^Einstellungen$")
    rolle_zu(r"^Konto und Geräte$")
    tippe(r"^Konto und Geräte$")
    rolle_zu(r"^Weiteres Gerät verbinden$")
    tippe(r"^Weiteres Gerät verbinden$")
    schritt("Weiteres Gerät: QR-Code", da(r"^QR-Code für dein anderes Gerät$", 8))
    bild("14-geraet")
    zurueck()
    rolle_zu(r"^Code ansehen$")
    tippe(r"^Code ansehen$")
    da(r"^Dein Wiederherstellungscode$", 8)
    code = next((re.sub(r"[ -]", "", n.get("text")) for n in baum().iter("node")
                 if re.fullmatch(r"[A-Z2-9]{24}", re.sub(r"[ -]", "", n.get("text", "")))), None)
    schritt("Wiederherstellungscode sichtbar", code is not None)
    if code is None:
        return
    time.sleep(8)  # Letzte Änderungen gehen gesammelt zum Server
    adb("shell", "pm", "clear", PAKET)
    adb("shell", "pm", "grant", PAKET, "android.permission.POST_NOTIFICATIONS")
    adb("shell", "am", "start", "-W", "-n", f"{PAKET}/.MainActivity")
    time.sleep(4)
    rolle_zu(r"^Ich nutze FamilienZeit schon$")
    tippe(r"^Ich nutze FamilienZeit schon$")
    if felder():
        tippe_element(felder()[0])
        adb("shell", "input", "text", code)
        time.sleep(1)
    tastatur_weg()
    rolle_zu(r"^Konto holen$")
    tippe(r"^Konto holen$")
    for _ in range(6):
        if da(r"^Neuer Termin$", 4):
            break
        if not tippe(r"^Zum Kalender$", 2):
            wische_hoch()
    schritt("Konto auf dem zweiten Gerät", da(r"^Neuer Termin$", 15))
    tippe(r"^Essen")
    schritt("Gericht ist auf dem zweiten Gerät da", rolle_zu(r"Moussaka"))
    bild("15-zweites-geraet")


if NAME == "release":
    neue_teile()

# Abstürze der App während des ganzen Laufs
protokoll = adb("logcat", "-d", "-b", "crash")
if PAKET in protokoll:
    schritt("Kein Absturz", False)
    print(protokoll[-4000:])

adb("shell", "settings", "put", "system", "font_scale", "1.0")
adb("shell", "wm", "density", "reset")
print(f"[{NAME}] Ergebnis: {'alles OK' if not fehler else 'Fehler bei: ' + ', '.join(fehler)}")
sys.exit(1 if fehler else 0)
