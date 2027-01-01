#!/usr/bin/env python3
"""Darf FamilienZeit gerade laufen? Liest den Schalter der gemeinsamen Server-Verwaltung, ändert nichts.

Exit 0 = ja, Exit 3 = nein (Pause oder aus). Jeder andere Ausgang (z. B. kein Python) gilt bei allen Aufrufern als ja:
der Schalter darf nie aus Versehen einen Start verhindern.
Die Datei gibt es nur, solange die App nicht laufen soll:
  {"v": 1, "zustand": "pause" oder "aus", "seit": <ms>, "bis": <ms, 0 = ohne Ende>}
"""
import json
import os
import sys
import time

MARKE = os.environ.get("FZ_MARKE", "/var/lib/hofmeister/marken/familienzeit.json")


def nein():
    """Zustand, wenn die App nicht laufen soll, sonst None."""
    try:
        with open(MARKE, encoding="utf-8") as h:
            d = json.load(h)
    except (FileNotFoundError, NotADirectoryError):
        return None
    except Exception as e:
        print(f"Schalter nicht lesbar, FamilienZeit läuft normal: {type(e).__name__}", file=sys.stderr)
        return None
    bis = d.get("bis") if isinstance(d, dict) else None
    if (not isinstance(d, dict) or type(d.get("v")) is not int or d["v"] != 1 or d.get("zustand") not in ("pause", "aus")
            or type(bis) not in (int, float) or bis < 0):
        print("Schalter unbekannt, FamilienZeit läuft normal", file=sys.stderr)
        return None
    if bis and bis <= time.time() * 1000:
        return None   # abgelaufen
    return d["zustand"]


if __name__ == "__main__":
    z = nein()
    if z:
        print(f"FamilienZeit soll nicht laufen: {z}")
        sys.exit(3)
