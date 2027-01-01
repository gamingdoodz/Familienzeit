#!/usr/bin/env bash
# Probt die Notfall-Kopie im Ganzen mit einem Wegwerf-Schlüssel und einer erfundenen Sicherung (Workflow „Schlüssel abholen“):
# Code im Browser erzeugen, Schlüssel verschließen, abholen, speichern, damit die Sicherung prüfen und mit openssl öffnen.
set -euo pipefail
umask 077
HIER=$(cd "$(dirname "$0")/.." && pwd)
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
echt=$(openssl x509 -in "$HIER/server/aussensicherung/empfaenger.pem" -pubkey -noout | openssl pkey -pubin -outform DER | sha256sum | cut -d' ' -f1)
grep -q "\"$echt\"" "$HIER/server/pb_hooks/web/notfall.js" || { echo "notfall.js kennt den echten Schlüssel nicht"; exit 1; }
for n in s falsch; do openssl req -x509 -newkey rsa:4096 -nodes -days 2 -subj "/CN=Probe" -keyout "$T/$n.pem" -out "$T/$n-e.pem" 2>/dev/null; done
python3 - "$T" <<'PY'
import os, sqlite3, sys, zipfile
t = sys.argv[1]
db = sqlite3.connect(f"{t}/data.db"); db.execute("create table users (id)"); db.executemany("insert into users values (?)", [(os.urandom(500),) for _ in range(4000)]); db.commit(); db.close()
with zipfile.ZipFile(f"{t}/sicherung.zip", "w", zipfile.ZIP_DEFLATED) as z: z.write(f"{t}/data.db", "data.db")
PY
# Genau wie aktualisieren.sh auf dem Server
openssl cms -encrypt -binary -aes256 -outform DER -in "$T/sicherung.zip" -out "$T/sicherung.p7m" -recip "$T/s-e.pem" -keyopt rsa_padding_mode:oaep
node "$HIER/werkzeuge/notfall_probe.js" "$HIER" "$T"
# Was im Browser gespeichert wurde, öffnet die Sicherung auch ohne ihn (Befehl aus LIESMICH.txt)
mkdir "$T/ohne"; cp "$T/familienzeit-schluessel.txt" "$T/sicherung.p7m" "$T/ohne/"
befehl=$(grep '^openssl cms' "$HIER/werkzeuge/notfall_liesmich.txt")
(cd "$T/ohne" && bash -c "$befehl")
cmp "$T/ohne/sicherung.zip" "$T/sicherung.zip"; cmp "$T/geoeffnet.zip" "$T/sicherung.zip"
echo "Der ganze Weg klappt, im Browser und mit openssl."
