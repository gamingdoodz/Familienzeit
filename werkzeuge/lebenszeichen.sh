#!/usr/bin/env bash
# Kleiner Commit auf main, wenn dort lange nichts passiert ist: GitHub schaltet Zeitpläne in öffentlichen
# Repositories nach 60 Tagen ohne Aktivität ab. Läuft wöchentlich im Workflow „Sicherheit“.
set -euo pipefail
TAGE=${FZ_TAGE:-25}
alter=$(( ($(date +%s) - $(git log -1 --format=%ct)) / 86400 ))
echo "Letzter Commit auf main vor $alter Tagen"
[ "$alter" -ge "$TAGE" ] || exit 0
echo "Zuletzt wach gehalten: $(date -u +%F)" > .github/lebenszeichen.txt
git add .github/lebenszeichen.txt
if git diff --cached --quiet; then echo "Heute schon erledigt"; exit 0; fi
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git commit -qm "Lebenszeichen für die Zeitpläne [skip ci]"
git push -q origin HEAD:main
echo "Lebenszeichen auf main gesetzt"
