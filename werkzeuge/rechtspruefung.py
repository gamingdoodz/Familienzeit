#!/usr/bin/env python3
"""Rechtsprüfung: vergleicht jeden Monat Regeln und Gesetze, die für die App wichtig sind, und prüft die eigenen Seiten.

Aufruf: python3 werkzeuge/rechtspruefung.py <stand-ordner> <bericht.md>
        python3 werkzeuge/rechtspruefung.py --probe      nur ausprobieren: jede Seite zweimal laden und vergleichen
- Seiten aus werkzeuge/rechtspruefung.json, Stand im Zweig `rechtspruefung` (stand.json, texte/, README.md mit dem Ergebnis).
- <bericht.md> entsteht nur, wenn etwas zu melden ist. Der Workflow macht daraus ein Issue.
Meldet Änderungen und Fristen, bewertet sie aber nicht rechtlich.
"""
import datetime
import difflib
import json
import os
import re
import sys
from concurrent.futures import ThreadPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lizenzwache import WURZEL, dateiname, holen, pruefsumme, sichtbarer_text, text_einer_quelle  # noqa: E402

SERVER = "https://familienzeit-app.duckdns.org"
EIGENE = {"/impressum": "Impressum", "/datenschutz": "Datenschutzerklärung", "/konto-loeschen": "Konto löschen", "/lizenzen": "Lizenzen und Quellen"}


def lies(pfad):
    with open(os.path.join(WURZEL, pfad), encoding="utf-8") as f:
        return f.read()


def play_fristen(ziel):
    """Google verschiebt die Grenze seit Jahren immer am 31. August um eine Version (2026: Android-Stufe 36)."""
    jahr = ziel + 1990
    return [
        (datetime.date(jahr + 1, 8, 31), "Neue Versionen der App nimmt Google Play dann nicht mehr an, bis sie an das neuere Android angepasst ist. Die vorhandene App läuft weiter."),
        (datetime.date(jahr + 2, 8, 31), "Wer ein neueres Handy hat und FamilienZeit noch nie installiert hatte, findet die App dann nicht mehr bei Google Play. Wer sie schon hat, kann sie weiter nutzen."),
    ]


def stufe(tage):
    return 3 if tage < 0 else 2 if tage <= 30 else 1 if tage <= 120 else 0


def eigene_seiten(berechtigungen):
    probleme, texte = [], {}
    for pfad, name in EIGENE.items():
        try:
            texte[pfad] = sichtbarer_text(holen(SERVER + pfad))
        except Exception as e:  # noqa: BLE001
            print(f"FEHLER {pfad}: {e}")
            probleme.append(f"Die Seite „{name}“ ist nicht erreichbar: {SERVER}{pfad}")
    for pfad in ("/impressum", "/datenschutz"):
        if pfad in texte and "@" not in texte[pfad]:
            probleme.append(f"Auf der Seite „{EIGENE[pfad]}“ fehlt die E-Mail-Adresse.")
    datenschutz = texte.get("/datenschutz")
    for b in sorted(set(re.findall(r"uses-permission[^>]*android\.permission\.(\w+)", lies("app/src/main/AndroidManifest.xml")))):
        wort = berechtigungen.get(b)
        if wort is None:
            probleme.append(f"Die App hat eine neue Berechtigung ({b}). Sie gehört in die Datenschutzerklärung und in werkzeuge/rechtspruefung.json.")
        elif wort and datenschutz and wort.lower() not in datenschutz.lower():
            probleme.append(f"In der Datenschutzerklärung steht nichts zu „{wort}“, die App nutzt es aber.")
    return probleme


def probe(quellen, berechtigungen):
    def zweimal(q):
        try:
            return text_einer_quelle(q), text_einer_quelle(q)
        except Exception as e:  # noqa: BLE001
            return e

    schlecht = 0
    with ThreadPoolExecutor(8) as pool:
        ergebnisse = list(pool.map(zweimal, quellen))
    for q, erg in zip(quellen, ergebnisse):
        if isinstance(erg, Exception):
            print(f"FEHLER {q['name']}: {erg}")
            schlecht += 1
            continue
        a, b = erg
        ok = a == b and len(a) > 300
        schlecht += not ok
        print(f"{'OK    ' if ok else 'FEHLER'} {q['name']}: {len(a)} Zeichen, zweimal gleich: {a == b}")
        print("   " + a[:300].replace("\n", " | ") + " … " + a[-150:].replace("\n", " | "))
    for p in eigene_seiten(berechtigungen):
        print("FEHLER " + p)
        schlecht += 1
    sys.exit(1 if schlecht else 0)


def main():
    einstellungen = json.loads(lies("werkzeuge/rechtspruefung.json"))
    quellen, berechtigungen = einstellungen["quellen"], einstellungen["berechtigungen"]
    if sys.argv[1] == "--probe":
        probe(quellen, berechtigungen)
    ordner, bericht = sys.argv[1], sys.argv[2]
    os.makedirs(os.path.join(ordner, "texte"), exist_ok=True)
    pfad = os.path.join(ordner, "stand.json")
    stand = json.load(open(pfad)) if os.path.exists(pfad) else {}
    heute = datetime.date.today()
    neu, geaendert, zu_tun, zeilen = {}, [], [], []

    for q in quellen:
        alt = stand.get(q["name"], {})
        try:
            text = text_einer_quelle(q)
        except Exception as e:  # noqa: BLE001
            print(f"FEHLER {q['name']}: {e}")
            fehler = alt.get("fehler", 0) + 1
            neu[q["name"]] = {**alt, "fehler": fehler}
            zeilen.append((q["name"], "nicht erreichbar"))
            if fehler == 2:
                zu_tun.append(f"Die Seite „{q['name']}“ ist seit zwei Monaten nicht erreichbar, vielleicht ist sie umgezogen. Schau selbst nach: {q['url']}")
            continue
        summe, datei = pruefsumme(text), os.path.join(ordner, "texte", dateiname(q["name"]))
        neu[q["name"]] = {"summe": summe, "fehler": 0}
        zeilen.append((q["name"], "geändert" if alt.get("summe") and alt["summe"] != summe else "unverändert" if alt.get("summe") else "zum ersten Mal gemerkt"))
        if alt.get("summe") and alt["summe"] != summe:
            alter_text = open(datei, encoding="utf-8").read() if os.path.exists(datei) else ""
            diff = "\n".join(list(difflib.unified_diff(alter_text.split("\n"), text.split("\n"), lineterm="", n=1))[2:])
            if len(diff) > 6000:
                diff = diff[:6000] + "\n… (gekürzt)"
            geaendert.append(f"### {q['name']}\n**Worum es geht:** {q['bedeutung']}\n\n**Was du tun kannst:** {q['tun']}\n\n[Seite öffnen]({q['url']})\n\n"
                             f"<details><summary>Was genau anders ist (rot = weg, grün = neu)</summary>\n\n````diff\n{diff}\n````\n</details>")
        with open(datei, "w", encoding="utf-8") as f:
            f.write(text)

    ziel = int(re.search(r"targetSdk\s*=\s*(\d+)", lies("app/build.gradle.kts"))[1])
    fristen = []
    for tag, folge in play_fristen(ziel):
        s, schluessel = stufe((tag - heute).days), f"frist:{ziel}:{tag}"
        neu[schluessel] = {"stufe": s}
        fristen.append(f"- **{tag:%d.%m.%Y}:** {folge}")
        if s > stand.get(schluessel, {}).get("stufe", 0):
            wann = "ist vorbei" if s == 3 else f"in {(tag - heute).days} Tagen"
            zu_tun.append(f"Frist bei Google Play am {tag:%d.%m.%Y} ({wann}): {folge} Dafür brauchst du jemanden, der die App anpassen kann.")

    probleme = eigene_seiten(berechtigungen)
    zu_tun += probleme
    zeilen.append(("Deine Seiten (Impressum, Datenschutz, Konto löschen, Lizenzen)", "bitte ansehen" if probleme else "in Ordnung"))

    with open(pfad, "w", encoding="utf-8") as f:
        json.dump(neu, f, ensure_ascii=False, indent=1, sort_keys=True)
    with open(os.path.join(ordner, "README.md"), "w", encoding="utf-8") as f:
        f.write(f"# Rechtsprüfung\n\nZuletzt geprüft am **{heute:%d.%m.%Y}**. Läuft jeden Monat von allein.\n\n| Geprüft | Ergebnis |\n|---|---|\n"
                + "".join(f"| {n} | {e} |\n" for n, e in zeilen)
                + "\n## Kommende Fristen bei Google Play\n\nAus dem bisherigen Jahresrhythmus von Google berechnet, das genaue Datum kann sich ändern.\n\n" + "\n".join(fristen)
                + "\n\nDie Prüfung meldet Änderungen, sie ersetzt keine Rechtsberatung.\n")
    if not geaendert and not zu_tun:
        print("Nichts zu melden.")
        return
    teile = ["Die monatliche Prüfung hat etwas gefunden. Oft ist es harmlos, zum Beispiel ein neu formulierter Satz. Sie erkennt nur, **dass** sich etwas geändert hat, "
             "und ersetzt keine Rechtsberatung. Wenn du es gelesen und erledigt hast, tippe unten auf „Close issue“."]
    if zu_tun:
        teile.append("## Das solltest du ansehen\n\n" + "\n".join(f"- {z}" for z in zu_tun))
    if geaendert:
        teile.append("## Geänderte Seiten\n\n" + "\n\n".join(geaendert))
    with open(bericht, "w", encoding="utf-8") as f:
        f.write("\n\n".join(teile) + "\n")
    print(f"Bericht: {len(geaendert)} Änderungen, {len(zu_tun)} Hinweise.")


if __name__ == "__main__":
    main()
