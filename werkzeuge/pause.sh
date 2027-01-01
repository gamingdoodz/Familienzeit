#!/usr/bin/env bash
# Steht FamilienZeit in der gemeinsamen Server-Verwaltung auf Pause oder aus? Für die Workflows, die den Server brauchen:
# dann überspringen sie ihre Arbeit, statt jeden Tag einen Fehler zu melden.
# Erkannt nur an Status 503 zusammen mit dem Kopf „X-Wartung: pause“ oder „aus“. Eine echte Störung meldet weiter einen Fehler.
#   bash werkzeuge/pause.sh https://familienzeit-app.duckdns.org   → schreibt pause=ja oder pause=nein nach GITHUB_OUTPUT
set -uo pipefail
kopf=$(curl -s -m 20 --retry 2 -D - -o /dev/null "$1/api/health" | tr -d '\r')
pause=nein
if grep -qE '^HTTP/[0-9.]+ 503' <<<"$kopf" && grep -qiE '^x-wartung: *(pause|aus) *$' <<<"$kopf"; then
  pause=ja
  echo "::notice::FamilienZeit ist gerade absichtlich angehalten, hier gibt es nichts zu tun."
fi
echo "pause=$pause"
[ -z "${GITHUB_OUTPUT:-}" ] || echo "pause=$pause" >>"$GITHUB_OUTPUT"
