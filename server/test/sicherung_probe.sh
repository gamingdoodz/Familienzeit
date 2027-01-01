#!/usr/bin/env bash
# Spielt eine entschlüsselte Sicherung in einer Wegwerf-Kopie vollständig zurück: FamilienZeit startet damit, nichts fehlt.
# Nie auf dem echten Server: nur für GitHub Actions (Workflow „Sicherung“). Läuft ohne Netz, es verlässt nichts die Maschine,
# und es steht nur im Protokoll, ob es geklappt hat (keine Namen, keine Zahlen).
#   sudo bash server/test/sicherung_probe.sh sicherung.zip pocketbase
set -euo pipefail
umask 077
ZIP=$(realpath "$1"); PB=$(realpath "$2"); HIER=$(cd "$(dirname "$0")/.." && pwd)
if [ -e /opt/familienzeit ]; then echo "Hier läuft FamilienZeit, Abbruch"; exit 1; fi
if [ -z "${OHNE_NETZ:-}" ]; then exec unshare -n env OHNE_NETZ=1 bash "$0" "$ZIP" "$PB"; fi
ip link set lo up
T=$(mktemp -d); P=
ende() { [ -z "$P" ] || { kill "$P" 2>/dev/null; wait "$P" 2>/dev/null; } || true; rm -rf "$T"; }
trap ende EXIT
mkdir "$T/daten"; unzip -q "$ZIP" -d "$T/daten"
pruefe() { python3 -I - "$T/daten" "$T/$1" "${2:-}" <<'PY'
import json, os, sqlite3, sys
# Das Protokoll ist öffentlich: nur die Art des Fehlers, keine Pfade oder Kennungen
sys.excepthook = lambda art, f, _: print(f if art is AssertionError else art.__name__)
ordner, ziel, vorher = sys.argv[1:]
db = sqlite3.connect(os.path.join(ordner, "data.db"))
assert db.execute("pragma integrity_check").fetchone()[0] == "ok", "Datenbank beschädigt"
tabellen = [t for (t,) in db.execute("select name from sqlite_master where type='table' and name not like 'sqlite_%' and name not like '\\_%' escape '\\'")]
assert {"users", "families", "persons", "events"} <= set(tabellen), "Tabellen fehlen"
zahl = {t: db.execute(f'select count(*) from "{t}"').fetchone()[0] for t in tabellen}
assert zahl["users"] > 0 and zahl["families"] > 0, "Die Sicherung ist leer"
# Fotos liegen als Dateien neben der Datenbank: zu jedem Eintrag muss seine Datei da sein
for art, name in db.execute("select id, name from _collections where name = 'persons'").fetchall():
    for id, foto in db.execute("select id, photo from persons where photo != ''").fetchall():
        assert os.path.getsize(os.path.join(ordner, "storage", art, id, foto)) > 0, "Ein Foto fehlt"
if vorher:
    alt = json.load(open(vorher))
    assert all(zahl.get(t) == n for t, n in alt.items()), "Nach dem Start fehlt etwas"
json.dump(zahl, open(ziel, "w"))
PY
}
pruefe vorher.json || { echo "Die Sicherung ist nicht vollständig"; exit 1; }
"$PB" serve --http=127.0.0.1:8398 --dir="$T/daten" --hooksDir="$HIER/pb_hooks" --migrationsDir="$HIER/pb_migrations" --hooksWatch=false >"$T/protokoll" 2>&1 &
P=$!
for _ in $(seq 30); do curl -sf -o /dev/null http://127.0.0.1:8398/api/health && break; sleep 1; done
curl -sf -o /dev/null http://127.0.0.1:8398/api/health || { echo "FamilienZeit startet mit der Sicherung nicht"; exit 1; }
curl -sf -o /dev/null http://127.0.0.1:8398/api/familienzeit/lage || { echo "Der Server-Code läuft mit der Sicherung nicht"; exit 1; }
pruefe nachher.json "$T/vorher.json" || { echo "Nach dem Start ist die Sicherung nicht mehr vollständig"; exit 1; }
echo "Sicherung vollständig zurückgespielt: FamilienZeit startet damit, alle Einträge und Fotos sind da."
