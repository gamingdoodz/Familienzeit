#!/usr/bin/env python3
"""Schulferien aller Bundesländer aus den OpenHolidays-Daten (ODbL 1.0) in eine kleine Datei umwandeln.

Aufruf: python3 werkzeuge/ferien.py <Ordner von github.com/openpotato/openholidaysapi.data> server/daten/ferien.json
Die Datei liefert die App mit (assets) und der Server unter /api/familienzeit/ferien (für Updates ohne neue App).
Feiertage rechnet die App selbst aus, die stehen hier nicht drin.
"""
import csv
import datetime
import glob
import hashlib
import json
import os
import sys

LAENDER = ["BW", "BY", "BE", "BB", "HB", "HH", "HE", "MV", "NI", "NW", "RP", "SL", "SN", "ST", "SH", "TH"]
# Mecklenburg-Vorpommern hat zwei Gruppen: allgemeinbildende (ABS) und berufliche Schulen (BBS). Wir nehmen ABS.
GRUPPE = {"MV": "MV-ABS"}


def name_de(feld: str) -> str:
    for teil in feld.split(","):
        if teil.startswith("DE "):
            return teil[3:].strip()
    return feld.strip()


def main(quelle: str, ziel: str) -> None:
    ab = f"{datetime.date.today().year - 1}-01-01"
    laender = {}
    for land in LAENDER:
        datei = os.path.join(quelle, "src", "de", "holidays", f"holidays.school.{land.lower()}.csv")
        eintraege = set()
        with open(datei, encoding="utf-8-sig", newline="") as f:
            for z in csv.DictReader(f, delimiter=";"):
                if z.get("Type") != "School" or "Exception" in (z.get("Tags") or ""):
                    continue  # Ausnahmen (z. B. Inseln in Schleswig-Holstein) nicht
                gruppen = [g.strip() for g in ((z.get("Subdivisions") or "") + "," + (z.get("Groups") or "")).split(",") if g.strip()]
                if gruppen and GRUPPE.get(land, land) not in gruppen and land not in gruppen:
                    continue
                start = z["StartDate"].strip()
                ende = (z.get("EndDate") or "").strip() or start
                if ende < ab:
                    continue
                eintraege.add((start, ende, name_de(z["Name"])))
        if not eintraege:
            sys.exit(f"Keine Ferien für {land} gefunden")
        laender[land] = [list(e) for e in sorted(eintraege)]

    inhalt = json.dumps(laender, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    daten = {
        "stand": hashlib.sha256(inhalt.encode()).hexdigest()[:12],
        "bis": max(e[1] for l in laender.values() for e in l),
        "quelle": "OpenHolidays API (openholidaysapi.org), Lizenz ODbL 1.0",
        "laender": laender,
    }
    with open(ziel, "w", encoding="utf-8") as f:
        json.dump(daten, f, ensure_ascii=False, separators=(",", ":"))
        f.write("\n")
    print(f"{ziel}: Stand {daten['stand']}, bis {daten['bis']}, {sum(len(l) for l in laender.values())} Einträge")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
