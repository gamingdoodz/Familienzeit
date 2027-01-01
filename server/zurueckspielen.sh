#!/usr/bin/env bash
# Spielt eine Sicherung zurück. Mit sudo auf dem Server starten:
#   sudo bash zurueckspielen.sh /opt/familienzeit/pb_data/backups/<datei>.zip     (Sicherung auf dem Server)
#   sudo bash zurueckspielen.sh sicherung.p7m schluessel.pem                       (vom zweiten Ort, verschlüsselt)
# Der bisherige Stand bleibt als /opt/familienzeit/pb_data.vorher-<Zeit> liegen.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Bitte mit sudo starten."; exit 1; }
U=familienzeit
D=/opt/familienzeit
QUELLE=${1:?Sicherung fehlt}
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
if [ "${QUELLE##*.}" = p7m ]; then
  openssl cms -decrypt -binary -inform DER -inkey "${2:?Schlüssel fehlt}" -in "$QUELLE" -out "$T/s.zip"
  QUELLE=$T/s.zip
fi
unzip -tq "$QUELLE"
unzip -l "$QUELLE" | grep -q ' data.db$' || { echo "data.db fehlt"; exit 1; }
mkdir "$T/neu"; unzip -q "$QUELLE" -d "$T/neu"
systemctl stop familienzeit.service
ALT=$D/pb_data.vorher-$(date -u +%Y%m%d%H%M%S)
if [ -d "$D/pb_data" ]; then
  mv "$D/pb_data" "$ALT"
  [ -d "$ALT/backups" ] && mv "$ALT/backups" "$T/neu/backups"   # Sicherungen auf dem Server behalten
fi
mv "$T/neu" "$D/pb_data"
chown -hR "$U:$U" "$D/pb_data"; chmod 750 "$D/pb_data"
echo "Zurückgespielt. Vorheriger Stand: ${ALT}"
# Pause oder aus (gemeinsame Server-Verwaltung): nicht starten. Nur Exit 3 heißt nein
r=0; python3 -I "$D/repo/server/darf_laufen.py" || r=$?
if [ "$r" = 3 ]; then echo "Nicht gestartet, das macht die Server-Verwaltung."; exit 0; fi
systemctl start familienzeit.service
for _ in $(seq 45); do curl -sf -m 3 http://127.0.0.1:8300/api/health && { echo; exit 0; }; sleep 1; done
echo "FamilienZeit antwortet nicht"; exit 1
