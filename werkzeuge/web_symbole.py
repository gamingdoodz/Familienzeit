#!/usr/bin/env python3
"""Erzeugt server/pb_hooks/web/symbole.js für die Web-Oberfläche (gleiche Symbole wie die App).

Aufruf:  python3 werkzeuge/web_symbole.py <ordner mit phosphor-icons/core>/assets/duotone
         (Holen wie bei werkzeuge/symbole.py: npm pack @phosphor-icons/core && tar xzf …)

Inhalt: Phosphor Icons (MIT, „duotone“) für Bedien-Symbole und Emoji-Schlüssel, Menschen-Emojis (bei Personen der
Buchstabe), Stichwörter für Termin-Bilder (Vorlage.kt) und Abteilungen der Einkaufsliste (Einkauf.kt).
"""
import json
import os
import re
import sys

WURZEL = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(WURZEL, "werkzeuge"))
import symbole  # noqa: E402

DATEN = os.path.join(WURZEL, "app/src/main/java/de/gamingdoodz/familienzeit/daten")
ZIEL = os.path.join(WURZEL, "server/pb_hooks/web/symbole.js")

# Zusätzliche Bedien-Symbole nur fürs Web
WEB = {
    "Wand": "monitor", "Vollbild": "corners-out", "VollbildAus": "corners-in", "Abmelden": "sign-out",
    "QR": "qr-code", "Links": "caret-left", "Rechts": "caret-right", "Info": "info", "Schild": "shield-check",
    "Ton": "speaker-high", "Agenda": "list-bullets", "Wolke": "cloud-slash", "Druck": "printer",
}


def main():
    ordner = sys.argv[1]
    namen = dict(symbole.BEDIEN)
    namen.update(WEB)
    icons = {}
    for ph in set(namen.values()) | set(symbole.EMOJI.values()) | {symbole.ERSATZ}:
        icons[ph] = [[d, a] for d, a in symbole.lesen(ordner, ph)]
    text = open(os.path.join(DATEN, "Vorlage.kt"), encoding="utf-8").read()
    block = text[text.index("private val stichwoerter"):]
    block = block[:block.index(")\n")]
    stich = re.findall(r'"([^"]+)" to "([^"]+)"', block)
    ek = open(os.path.join(DATEN, "Einkauf.kt"), encoding="utf-8").read()
    abt = {m.group(1): m.group(2) for m in re.finditer(r'val (\w+) = Abteilung\("(\w+)"', ek)}
    einkauf = []
    for m in re.finditer(r"rein\(\s*(\w+),(.*?)\)\n", ek, re.S):
        for w in re.findall(r'"([^"]+)"', m.group(2)):
            einkauf.append([w, abt[m.group(1)]])
    daten = {
        "bedien": namen, "icons": icons, "emoji": {k.replace("\ufe0f", ""): v for k, v in symbole.EMOJI.items()},
        "menschen": symbole.MENSCHEN, "ersatz": symbole.ERSATZ, "stichwoerter": stich, "einkauf": einkauf,
    }
    with open(ZIEL, "w", encoding="utf-8") as f:
        f.write("// Erzeugt von werkzeuge/web_symbole.py – nicht von Hand ändern.\n")
        f.write("// Symbole: Phosphor Icons (phosphoricons.com), MIT-Lizenz, Stil „duotone“.\n")
        f.write("window.FZ_SYMBOLE = " + json.dumps(daten, ensure_ascii=False, separators=(",", ":")) + ";\n")
    print(f"{len(icons)} Zeichnungen, {len(stich)} Stichwörter, {len(einkauf)} Einkaufswörter, {os.path.getsize(ZIEL) // 1024} KB")


if __name__ == "__main__":
    main()
