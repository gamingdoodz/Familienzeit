#!/usr/bin/env python3
"""Sucht bekannte Sicherheitslücken in allem, was in der App steckt, und in PocketBase (Quelle: osv.dev, von Google).

Aufruf: luecken.py <Ausgabe von "gradlew :app:dependencies --configuration releaseRuntimeClasspath">
Endet mit Fehler, wenn etwas gefunden wird, das nicht unter AUSNAHMEN steht.
"""
import json
import re
import sys
import time
import urllib.request

# Betrifft uns nachweislich nicht: {"GHSA-…": "warum"}
AUSNAHMEN = {}


def pakete(text):
    """Gruppe:Name und die Version, die wirklich genommen wird (hinter "->")."""
    gefunden = set()
    for z in text.splitlines():
        m = re.search(r"--- ([\w.-]+:[\w.-]+)(?::(\{[^}]*\}|\S+))?(?: -> (\S+))?", z)
        if not m or "(c)" in z:
            continue
        ziel = m[3] or (m[2] if m[2] and m[2][0] != "{" else None)  # {prefer …}, {strictly …} ohne Pfeil: nur ein Wunsch
        name = m[1]
        if ziel and ziel.count(":") == 2:  # durch ein anderes Paket ersetzt
            name, ziel = ziel.rsplit(":", 1)
        if ziel:
            gefunden.add((name, ziel))
    return sorted(gefunden)


def holen(pfad, inhalt=None):
    for versuch in range(4):
        try:
            a = urllib.request.Request("https://api.osv.dev" + pfad, json.dumps(inhalt).encode() if inhalt else None, {"Content-Type": "application/json"})
            with urllib.request.urlopen(a, timeout=30) as r:
                return json.load(r)
        except OSError:
            if versuch == 3:
                raise
            time.sleep(5 * (versuch + 1))


def suchen(liste):
    """[(art, name, version)] → {id: [name version]}"""
    treffer = {}
    for i in range(0, len(liste), 500):
        teil = liste[i:i + 500]
        antwort = holen("/v1/querybatch", {"queries": [{"package": {"ecosystem": a, "name": n}, "version": v} for a, n, v in teil]})["results"]
        for (_, n, v), e in zip(teil, antwort, strict=True):
            for l in e.get("vulns", []):
                treffer.setdefault(l["id"], []).append(f"{n} {v}")
    return treffer


def main():
    app = pakete(open(sys.argv[1], encoding="utf-8").read())
    if len(app) < 50:
        sys.exit(f"::error::Nur {len(app)} Pakete gelesen, da stimmt etwas nicht.")
    pb = re.search(r"^PB_VER=(\S+)", open("server/einrichten.sh", encoding="utf-8").read(), re.M)[1]
    # Gegenprobe: eine Version mit bekannter Lücke muss gefunden werden, sonst taugt die ganze Suche nichts
    if not suchen([("Maven", "org.apache.logging.log4j:log4j-core", "2.14.1")]):
        sys.exit("::error::Die Suche findet nicht einmal eine bekannte Lücke.")
    treffer = suchen([("Maven", n, v) for n, v in app] + [("Go", "github.com/pocketbase/pocketbase", pb)])
    print(f"{len(app)} Pakete der App und PocketBase {pb} geprüft.")
    offen = 0
    for l, wo in sorted(treffer.items()):
        if l in AUSNAHMEN:
            print(f"Ausnahme {l} ({', '.join(wo)}): {AUSNAHMEN[l]}")
            continue
        d = holen("/v1/vulns/" + l)
        neu = sorted({e["fixed"] for a in d.get("affected", []) for r in a.get("ranges", []) for e in r.get("events", []) if "fixed" in e})
        print(f"::error::{', '.join(wo)}: {d.get('summary') or l} (https://osv.dev/{l}), behoben in {', '.join(neu) or 'noch keiner Version'}")
        offen += 1
    if offen:
        sys.exit(1)
    print("Keine bekannte Lücke.")


if __name__ == "__main__":
    main()
