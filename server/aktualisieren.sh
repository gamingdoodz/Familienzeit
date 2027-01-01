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
SEITEN=/var/lib/familienzeit-seiten
# Pause oder aus (gemeinsame Server-Verwaltung)? Nur Exit 3 heißt nein, jeder Fehler gilt als ja
darf() { python3 -I "$R/server/darf_laufen.py"; [ $? != 3 ]; }
# Was in den Ordnern des Dienstes liegt, fasst root nur mit dessen Rechten an (sonst könnte ein gehackter Dienst root austricksen)
als() { sudo -u "$U" "$@"; }

exec 9>/run/familienzeit-update.lock
flock -n 9 || exit 0

# Stand des letzten Updates (ok, fehler, laeuft) und Meldung an die gemeinsame Server-Verwaltung, bei jedem Lauf, auch in der Pause.
# Die Datei dort legt die Verwaltung an, geschrieben wird sie mit den Rechten des Dienstes. Fehler hier stören das Update nie
STAND=$D/.update-stand
ergebnis() { [ -f "$STAND" ] || install -m 644 /dev/null "$STAND"; echo "$1 $(date +%s%3N)" >"$STAND"; }   # nur root schreibt
status() {
  [ -f "${FZ_STATUS:=/var/lib/hofmeister/extern/familienzeit.json}" ] || return 0
  python3 -I "$R/server/status.py" | als python3 -I "$R/server/status.py" --schreiben "$FZ_STATUS" || echo "Status nicht geschrieben"
}
trap status EXIT

# Anmeldung einmal am Tag erneuern (Regel der Absprache)
[ -n "$(find /var/lib/serverabsprache/dienste/familienzeit.json -mmin -1440 2>/dev/null)" ] || $AB melde leicht

vormerken() {   # $1 = Ordner mit dem bisherigen Server-Code: Neustart nur, wenn sich dort etwas geändert hat
  diff -rq -x __pycache__ "$1" "$R/server" >/dev/null 2>&1 && { ergebnis ok; return; }
  touch "$OFFEN"
  install -m 755 "$R/server/aktualisieren.sh" /usr/local/bin/familienzeit-update
  # Hat sich die Einrichtung geändert (Dienst, Caddy, PocketBase-Version), sie neu anwenden: nur bei ruhigem Server
  cmp -s "$1/einrichten.sh" "$R/server/einrichten.sh" || touch "$D/.einrichten-offen"
}

# Neue Fassung vom Workflow „Lieferung“: nur mit gültiger Unterschrift und nur, wenn sie neuer ist
PAKET=$D/eingang/server.tar.gz
if als test -s "$PAKET" && als test -s "$PAKET.unterschrift"; then
  T=$(mktemp -d)
  als head -c 60000000 "$PAKET" >"$T/p.tar.gz"; als head -c 10000 "$PAKET.unterschrift" >"$T/p.b64"
  als rm -f "$PAKET" "$PAKET.unterschrift"
  if openssl x509 -in "$R/server/aussensicherung/empfaenger.pem" -pubkey -noout >"$T/pub.pem" \
     && base64 -d "$T/p.b64" >"$T/p.sig" \
     && openssl dgst -sha256 -sigopt rsa_padding_mode:pss -verify "$T/pub.pem" -signature "$T/p.sig" "$T/p.tar.gz" >/dev/null 2>&1 \
     && mkdir "$T/neu" && tar -xzf "$T/p.tar.gz" --no-same-owner -C "$T/neu" && [ -f "$T/neu/server/aktualisieren.sh" ]; then
    read -r NEU ZEIT <"$T/neu/LIEFERUNG"
    ALTZEIT=0; [ -f "$R/LIEFERUNG" ] && read -r _ ALTZEIT <"$R/LIEFERUNG"
    if [ "$ZEIT" -gt "${ALTZEIT:-0}" ]; then
      rm -rf "$D/repo.neu" "$D/repo.alt"
      if cp -r "$T/neu" "$D/repo.neu" && chown -hR root:root "$D/repo.neu" && chmod -R u+rwX,go+rX,go-w "$D/repo.neu" && mv "$R" "$D/repo.alt" && mv "$D/repo.neu" "$R"; then
        echo "Neue Fassung $NEU"
        vormerken "$D/repo.alt/server"
      else
        [ -d "$R" ] || mv "$D/repo.alt" "$R"; echo "Neue Fassung konnte nicht abgelegt werden"; ergebnis fehler
      fi
    fi
  else
    echo "Lieferung abgelehnt: Unterschrift oder Inhalt stimmt nicht"; ergebnis fehler
  fi
  rm -rf "$T"
fi

# Sicherung für den zweiten Ort: neueste PocketBase-Sicherung (täglich 03:47 UTC) verschlüsselt bereitlegen.
# Nur der Workflow „Sicherung“ kann sie abholen (/api/familienzeit/sicherung) und nur er kann sie entschlüsseln.
EMPF=$R/server/aussensicherung/empfaenger.pem
AUS=$D/aussen/sicherung.p7m
NEUSTE=$(als sh -c 'ls -t "$1"/pb_data/backups/*.zip 2>/dev/null | head -1' sh "$D")
if [ -s "$EMPF" ] && [ -n "$NEUSTE" ] && [ -z "$(find "$NEUSTE" -mmin -3)" ] \
   && { [ ! -f "$AUS" ] || [ "$NEUSTE" -nt "$AUS" ] || [ "$EMPF" -nt "$AUS" ]; }; then
  if als unzip -tq "$NEUSTE" >/dev/null 2>&1 \
     && als nice -n 15 openssl cms -encrypt -binary -aes256 -outform DER \
          -in "$NEUSTE" -out "$AUS.neu" -recip "$EMPF" -keyopt rsa_padding_mode:oaep 2>/dev/null; then
    als mv -f "$AUS.neu" "$AUS" && echo "Sicherung verschlüsselt: $(basename "$NEUSTE")"
  else
    als rm -f "$AUS.neu"; echo "Sicherung verschlüsseln fehlgeschlagen: $NEUSTE"
  fi
fi

# Einmal am Tag und nach jedem Neustart den ganzen Server prüfen (nur lesen), der Workflow „Sicherheit“ holt das Ergebnis ab
if [ -z "$(find "$D/bericht/sicherheit.json" -mmin -1200 2>/dev/null)" ] || [ "$R/server/sicherheit.sh" -nt "$D/bericht/sicherheit.json" ] \
   || [ "$(stat -c %Y "$D/bericht/sicherheit.json")" -lt "$(date -d "$(uptime -s)" +%s)" ]; then
  nice -n 15 bash "$R/server/sicherheit.sh" || echo "Sicherheitsprüfung fehlgeschlagen"
fi

# Vereinbarter Neustart des ganzen Servers (server/neustart.sh): einmal einplanen, solange der Termin in der Zukunft liegt
TERMIN=$(head -1 "$R/server/neustart-termin.txt" 2>/dev/null)
if [ -n "$TERMIN" ] && Z=$(date -d "TZ=\"${TERMIN##* }\" ${TERMIN% *}" +%s) && [ "$Z" -gt "$(date +%s)" ]; then
  systemctl is-active -q familienzeit-neustart.timer || { systemd-run --quiet --unit=familienzeit-neustart --on-calendar="$TERMIN" --timer-property=AccuracySec=1s \
    bash "$R/server/neustart.sh" "$TERMIN" && echo "Neustart eingeplant: $TERMIN"; }
elif systemctl is-active -q familienzeit-neustart.timer; then
  systemctl stop familienzeit-neustart.timer; echo "Neustart abgesagt"   # Datei gelöscht = Termin abgesagt
fi

# Rechtliche Seiten als Dateien bereitlegen: Die Server-Verwaltung zeigt sie, solange FamilienZeit pausiert oder aus ist.
# Einmal am Tag und nach jeder neuen Fassung, nur vollständige Seiten
if [ -z "$(find "$SEITEN/datenschutz.html" -mmin -1200 2>/dev/null)" ] || [ "$R/LIEFERUNG" -nt "$SEITEN/datenschutz.html" ]; then
  install -d -o root -g root -m 755 "$SEITEN"
  # Datenschutz zuletzt: ihr Alter entscheidet, ob es beim nächsten Mal noch einmal versucht wird
  for s in impressum konto-loeschen datenschutz; do
    T=$(mktemp)
    if curl -sf -m 10 -o "$T" "http://127.0.0.1:8300/$s" && grep -q '</html>' "$T"; then
      install -o root -g root -m 644 "$T" "$SEITEN/.$s.neu" && mv -f "$SEITEN/.$s.neu" "$SEITEN/$s.html"
    else
      rm -f "$T"; break
    fi
    rm -f "$T"
  done
fi

[ -f "$OFFEN" ] || exit 0
darf || exit 0   # Pause: das Update bleibt vorgemerkt

status   # kann bis zu 25 Minuten warten: schon jetzt zeigen, dass ein Update ansteht
$AB melde update 1800
if $AB warte 1500; then
  if ! darf; then $AB melde leicht; exit 0; fi   # Pause kam während des Wartens
  $AB melde update 600
  EINRICHTEN=; [ ! -f "$D/.einrichten-offen" ] || EINRICHTEN=1
  VORHER=$(cat "$STAND" 2>/dev/null); GUT=1
  ergebnis laeuft; status
  if [ -n "$EINRICHTEN" ]; then
    rm -f "$D/.einrichten-offen"
    install -m 640 /dev/null "$D/einrichten.log"   # nur root darf hineinschreiben
    bash "$R/server/einrichten.sh" >"$D/einrichten.log" 2>&1 || { GUT=; echo "Einrichtung fehlgeschlagen, siehe $D/einrichten.log"; }
  else
    systemctl restart familienzeit.service || GUT=
  fi
  if ! darf; then   # Pause kam mitten im Update: danach noch einmal
    [ -z "$EINRICHTEN" ] || touch "$D/.einrichten-offen"
    if [ -n "$VORHER" ]; then echo "$VORHER" >"$STAND"; else rm -f "$STAND"; fi
    $AB melde leicht; exit 0
  fi
  rm -f "$OFFEN"
  G=
  for _ in $(seq 30); do sleep 1; G=$(curl -sf -m 5 http://127.0.0.1:8300/api/health) && break; done
  $AB melde leicht
  if [ -n "$GUT" ] && [ -n "$G" ]; then ergebnis ok; else ergebnis fehler; fi
  echo "FamilienZeit neu gestartet: $G"
else
  $AB melde leicht
  echo "Update nicht erlaubt, Neustart bleibt vorgemerkt"
fi
exit 0
