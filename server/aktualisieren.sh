#!/usr/bin/env bash
# Holt neuen Server-Code aus GitHub und startet PocketBase nur nach Serverabsprache neu.
# Läuft als /usr/local/bin/familienzeit-update alle 10 Minuten (familienzeit-update.timer).
# Ohne Änderung kostet ein Lauf nur eine kleine Abfrage bei GitHub (git ls-remote).
set -uo pipefail
U=familienzeit
D=/opt/familienzeit
R=$D/repo
OFFEN=$D/.neustart-offen
AB="python3 $R/server/absprache.py"
g() { sudo -u "$U" git -C "$R" "$@"; }

exec 9>/run/familienzeit-update.lock
flock -n 9 || exit 0

# Anmeldung einmal am Tag erneuern (Regel der Absprache)
[ -n "$(find /var/lib/serverabsprache/dienste/familienzeit.json -mmin -1440 2>/dev/null)" ] || $AB melde leicht

NEU=$(timeout 30 git ls-remote -q https://github.com/gamingdoodz/familienzeit.git refs/heads/main 2>/dev/null | cut -f1)
ALT=$(g rev-parse HEAD)
if [ -n "$NEU" ] && [ "$NEU" != "$ALT" ]; then
  g fetch -q --depth 1 origin main && g reset -q --hard origin/main || { echo "Holen fehlgeschlagen"; exit 0; }
  if ! g diff --quiet "$ALT" HEAD -- server/ 2>/dev/null || ! g cat-file -e "$ALT" 2>/dev/null; then
    touch "$OFFEN"
    install -m 755 "$R/server/aktualisieren.sh" /usr/local/bin/familienzeit-update
    # Hat sich die Einrichtung geändert (Dienst, Caddy, PocketBase-Version), sie neu anwenden: nur bei ruhigem Server
    if ! g diff --quiet "$ALT" HEAD -- server/einrichten.sh 2>/dev/null; then touch "$D/.einrichten-offen"; fi
  fi
fi
# Sicherung für den zweiten Ort: neueste PocketBase-Sicherung (täglich 03:47 UTC) verschlüsselt bereitlegen.
# Nur der Workflow „Sicherung“ kann sie abholen (/api/familienzeit/sicherung) und nur er kann sie entschlüsseln.
EMPF=$R/server/aussensicherung/empfaenger.pem
AUS=$D/aussen/sicherung.p7m
NEUSTE=$(ls -t "$D"/pb_data/backups/*.zip 2>/dev/null | head -1)
if [ -s "$EMPF" ] && [ -n "$NEUSTE" ] && [ -z "$(find "$NEUSTE" -mmin -3)" ] \
   && { [ ! -f "$AUS" ] || [ "$NEUSTE" -nt "$AUS" ] || [ "$EMPF" -nt "$AUS" ]; }; then
  install -d -o "$U" -g "$U" -m 750 "$D/aussen"
  if unzip -tq "$NEUSTE" >/dev/null 2>&1 \
     && sudo -u "$U" nice -n 15 openssl cms -encrypt -binary -aes256 -outform DER \
          -in "$NEUSTE" -out "$AUS.neu" -recip "$EMPF" -keyopt rsa_padding_mode:oaep 2>/dev/null; then
    sudo -u "$U" mv -f "$AUS.neu" "$AUS" && echo "Sicherung verschlüsselt: $(basename "$NEUSTE")"
  else
    rm -f "$AUS.neu"; echo "Sicherung verschlüsseln fehlgeschlagen: $NEUSTE"
  fi
fi

[ -f "$OFFEN" ] || exit 0

$AB melde update 1800
if $AB warte 1500; then
  $AB melde update 600
  if [ -f "$D/.einrichten-offen" ]; then
    rm -f "$D/.einrichten-offen"
    bash "$R/server/einrichten.sh" >"$D/einrichten.log" 2>&1 || echo "Einrichtung fehlgeschlagen, siehe $D/einrichten.log"
  else
    systemctl restart familienzeit.service
  fi
  rm -f "$OFFEN"
  sleep 3
  $AB melde leicht
  echo "FamilienZeit neu gestartet: $(curl -s -m 5 http://127.0.0.1:8300/api/health)"
else
  $AB melde leicht
  echo "Update nicht erlaubt, Neustart bleibt vorgemerkt"
fi
exit 0
