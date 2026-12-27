#!/usr/bin/env bash
# Startet den ganzen Server einmal neu, damit Updates der Systembibliotheken wirken. Abgestimmt mit den anderen Diensten.
# Nur zu einem fest vereinbarten Termin: server/neustart-termin.txt, eine Zeile wie „2026-12-28 04:05:00 Europe/Berlin“.
# aktualisieren.sh plant ihn ein, ein vergangener Termin tut nichts. Passt es dann doch nicht, fällt der Neustart aus.
set -uo pipefail
TERMIN=${1:?Termin fehlt}
TOR=${FZ_TOR:-/opt/valdrakor/ops/neustart-tor.sh}      # Sperre des Spiels: nie zwei Neustarts zugleich
WER=${FZ_TOR_BENUTZER:-ubuntu}                          # ihm gehört die Sperrdatei
NEUSTART=${FZ_NEUSTART_BEFEHL:-sudo -n systemctl reboot}
LAGE=${FZ_LAGE:-/run/serverabsprache/lage.json}
SPIELRAUM=540                                           # höchstens 9 Minuten nach dem Termin
aus() { echo "Neustart fällt aus: $1"; exit 1; }

T=$(date -d "TZ=\"${TERMIN##* }\" ${TERMIN% *}" +%s) || aus "Termin nicht lesbar"
jetzt=$(date +%s)
[ "$jetzt" -ge $((T - 5)) ] && [ "$jetzt" -le $((T + SPIELRAUM)) ] || aus "nicht zur vereinbarten Zeit"
[ -e "${FZ_NOETIG:-/var/run/reboot-required}" ] || aus "nicht mehr nötig"
[ -f "$TOR" ] || aus "Neustart-Tor des Spiels fehlt"
export TOR NEUSTART LAGE ENDE=$((T + SPIELRAUM)) NEUSTART_SPERRE_S=180 NEUSTART_WARTE_S=180
# Alles in einer Shell: die Sperre gilt, bis der Server herunterfährt
sudo -u "$WER" --preserve-env=TOR,NEUSTART,LAGE,ENDE,NEUSTART_SPERRE_S,NEUSTART_WARTE_S bash -c '
  aus() { echo "Neustart fällt aus: $1"; exit 1; }
  . "$TOR" || aus "Neustart-Tor nicht lesbar"
  neustart_tor server || aus "ein anderer Neustart läuft"
  if pgrep -x "apt-get|dpkg" >/dev/null; then aus "gerade werden Updates eingespielt"; fi
  if grep -qE "\"updateDran\": *\"|\"brokerFenster\": *true" "$LAGE" 2>/dev/null; then aus "ein anderer Dienst ist dran"; fi
  [ "$(date +%s)" -le "$ENDE" ] || aus "zu spät geworden"
  neustart_vorwarnung
  echo "Server startet neu"
  $NEUSTART; sleep "${FZ_HALTEN:-120}"'
