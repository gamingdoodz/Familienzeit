#!/usr/bin/env bash
# Spielt neuen Server-Code ein, den der Workflow „Lieferung“ gebracht hat, und startet PocketBase nur nach
# Serverabsprache neu. Läuft als /usr/local/bin/familienzeit-update alle 10 Minuten (familienzeit-update.timer).
# Braucht keinen Zugang zu GitHub: das Repository darf privat sein.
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

vormerken() {   # $1 = Ordner mit dem bisherigen Server-Code: Neustart nur, wenn sich dort etwas geändert hat
  diff -rq -x __pycache__ "$1" "$R/server" >/dev/null 2>&1 && return
  touch "$OFFEN"
  install -m 755 "$R/server/aktualisieren.sh" /usr/local/bin/familienzeit-update
  # Hat sich die Einrichtung geändert (Dienst, Caddy, PocketBase-Version), sie neu anwenden: nur bei ruhigem Server
  cmp -s "$1/einrichten.sh" "$R/server/einrichten.sh" || touch "$D/.einrichten-offen"
}

# Neue Fassung vom Workflow „Lieferung“: nur mit gültiger Unterschrift und nur, wenn sie neuer ist
PAKET=$D/eingang/server.tar.gz
if [ -s "$PAKET" ] && [ -s "$PAKET.unterschrift" ]; then
  T=$(mktemp -d)
  mv "$PAKET" "$T/p.tar.gz"; mv "$PAKET.unterschrift" "$T/p.b64"
  if openssl x509 -in "$R/server/aussensicherung/empfaenger.pem" -pubkey -noout >"$T/pub.pem" \
     && base64 -d "$T/p.b64" >"$T/p.sig" \
     && openssl dgst -sha256 -sigopt rsa_padding_mode:pss -verify "$T/pub.pem" -signature "$T/p.sig" "$T/p.tar.gz" >/dev/null 2>&1 \
     && mkdir "$T/neu" && tar -xzf "$T/p.tar.gz" --no-same-owner -C "$T/neu" && [ -f "$T/neu/server/aktualisieren.sh" ]; then
    read -r NEU ZEIT <"$T/neu/LIEFERUNG"
    if [ -f "$R/LIEFERUNG" ]; then read -r _ ALTZEIT <"$R/LIEFERUNG"; else ALTZEIT=$(g log -1 --format=%ct 2>/dev/null); fi
    if [ "$ZEIT" -gt "${ALTZEIT:-0}" ] || { [ "$ZEIT" = "$ALTZEIT" ] && [ ! -f "$R/LIEFERUNG" ]; }; then
      rm -rf "$D/repo.neu" "$D/repo.alt"
      if cp -r "$T/neu" "$D/repo.neu" && chown -R "$U:$U" "$D/repo.neu" && mv "$R" "$D/repo.alt" && mv "$D/repo.neu" "$R"; then
        echo "Neue Fassung $NEU"
        vormerken "$D/repo.alt/server"
      else
        [ -d "$R" ] || mv "$D/repo.alt" "$R"; echo "Neue Fassung konnte nicht abgelegt werden"
      fi
    fi
  else
    echo "Lieferung abgelehnt: Unterschrift oder Inhalt stimmt nicht"
  fi
  rm -rf "$T"
elif [ -d "$R/.git" ]; then
  # Bis zur ersten Lieferung: wie früher aus dem öffentlichen Repository
  NEU=$(GIT_TERMINAL_PROMPT=0 timeout 30 git ls-remote -q https://github.com/gamingdoodz/familienzeit.git refs/heads/main 2>/dev/null | cut -f1)
  if [ -n "$NEU" ] && [ "$NEU" != "$(g rev-parse HEAD)" ]; then
    rm -rf "$D/repo.alt"; mkdir "$D/repo.alt"; cp -r "$R/server" "$D/repo.alt/"
    g fetch -q --depth 1 origin main && g reset -q --hard origin/main || { echo "Holen fehlgeschlagen"; exit 0; }
    vormerken "$D/repo.alt/server"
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
