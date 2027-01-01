#!/usr/bin/env python3
"""Update-Stand und Fristen für die gemeinsame Server-Verwaltung (Projekt Valdrakor), ohne Schlüssel und Nutzerdaten.

  status.py                       gibt den Stand als JSON aus (ändert nichts, läuft in aktualisieren.sh als root)
  status.py --schreiben <datei>   schreibt ihn von der Eingabe in die Datei. Läuft als Benutzer familienzeit: ihm gehört sie,
                                  root fasst sie nie an. Gibt es sie nicht, passiert nichts.
In fristen steht nur, was hier gemessen ist.
"""
import json
import os
import re
import socket
import ssl
import subprocess
import sys
import time

D = os.environ.get("FZ_ORDNER", "/opt/familienzeit")
HIER = os.path.dirname(os.path.abspath(__file__))
TLS = ("127.0.0.1", int(os.environ.get("FZ_TLS_PORT", "443")))


def lies(pfad):
    try:
        with open(pfad, encoding="utf-8") as h:
            return h.read()
    except OSError:
        return ""


def zertifikat():
    """Ende des Zertifikats, das zuerst abläuft (ms), über beide Adressen. None = nicht messbar."""
    m = re.search(r"^HOSTS=\$\{FZ_HOSTS:-([^}]*)\}", lies(os.path.join(HIER, "einrichten.sh")), re.M)
    enden = []
    for host in m[1].split() if m else []:
        try:
            k = ssl.create_default_context()
            k.check_hostname, k.verify_mode = False, ssl.CERT_NONE   # auch ein abgelaufenes soll sein Datum zeigen
            with socket.create_connection(TLS, 5) as s, k.wrap_socket(s, server_hostname=host) as t:
                der = t.getpeercert(True)
            aus = subprocess.run(["openssl", "x509", "-inform", "DER", "-noout", "-enddate"], input=der, capture_output=True, check=True)
            enden.append(int(ssl.cert_time_to_seconds(aus.stdout.decode().strip().split("=", 1)[1])) * 1000)
        except Exception as e:
            print(f"Zertifikat von {host} nicht lesbar: {type(e).__name__}", file=sys.stderr)
    return min(enden) if enden else None


def stand():
    sys.path.insert(0, HIER)
    from darf_laufen import nein
    jetzt = int(time.time() * 1000)
    wartet = os.path.exists(f"{D}/.neustart-offen")
    fassung = lies(f"{D}/repo/LIEFERUNG").split()
    try:
        letzter, t = lies(f"{D}/.update-stand").split()
        t = int(t)
    except ValueError:   # noch kein Update mit diesem Skript: die Fassung, die da ist, läuft
        letzter = "ok"
        t = int(os.path.getmtime(f"{D}/repo/LIEFERUNG") * 1000) if fassung else 0
    bis = zertifikat()
    return {
        "v": 1, "t": jetzt, "version": fassung[0][:12] if fassung else "",
        "update": {"letzter": letzter, "t": t, "wartet": int(wartet), "angehalten": nein() is not None},
        "fristen": [{"name": "HTTPS-Zertifikat (erneuert sich von selbst)", "bis": bis}] if bis else [],
    }


def schreiben(datei):
    text = sys.stdin.buffer.read(4096)
    json.loads(text)
    try:
        # Nicht anlegen, keiner Verknüpfung folgen. Erst schreiben, dann kürzen: die Datei ist nie leer
        h = os.open(datei, os.O_WRONLY | os.O_NOFOLLOW)
    except FileNotFoundError:
        return
    with os.fdopen(h, "wb", buffering=0) as f:
        f.write(text)
        f.truncate()


if __name__ == "__main__":
    if sys.argv[1:2] == ["--schreiben"]:
        schreiben(sys.argv[2])
    else:
        print(json.dumps(stand(), ensure_ascii=False, separators=(",", ":")))
