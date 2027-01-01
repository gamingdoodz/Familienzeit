#!/usr/bin/env bash
# Einmalige Einrichtung von FamilienZeit (PocketBase) auf dem Oracle-Server. Mit sudo starten.
# Darf beliebig oft laufen: legt nur an, was fehlt, und ändert nichts an Hitradar, Valdrakor oder dem Broker.
#
#  - eigener Benutzer "familienzeit" ohne sudo und ohne docker
#  - PocketBase nur lokal auf 127.0.0.1:8300, nach außen über Caddy mit HTTPS
#  - Programm, Server-Code und Skripte gehören root: der Dienst darf nur seine Daten ändern. Wird er gehackt, kommt niemand
#    darüber an root und damit an die anderen Dienste (alles, was root startet, kann er nicht verändern)
#  - Speicherdeckel 300 MB, niedrige CPU-Priorität, wird bei Speichermangel vor allen anderen beendet
#  - spielt alle 10 Minuten ein, was der Workflow „Lieferung“ gebracht hat (kein Zugang zu GitHub nötig)
#  - meldet sich bei der Serverabsprache an
#  - startet nicht, solange die gemeinsame Server-Verwaltung auf Pause oder aus steht (darf_laufen.py)
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Bitte mit sudo starten."; exit 1; }
# Nur Exit 3 heißt nein: fehlt das Skript oder Python, läuft alles normal
darf() { local r=0; python3 -I "$(dirname "$0")/darf_laufen.py" || r=$?; [ "$r" != 3 ]; }
darf || { echo "Nichts eingerichtet, nach der Pause noch einmal starten."; exit 0; }

PB_VER=0.40.6
PB_SHA=d22c66ceb67ca92b7d767f36d826e848a276bcfa3c197ead20bf87c42208984f   # pocketbase_${PB_VER}_linux_arm64.zip
U=familienzeit
D=/opt/familienzeit
PORT=8300
# Erste Adresse: die aktuelle. Zweite: die frühere (bis 23.12.2026), muss bleiben: ältere App-Versionen,
# verschickte Einladungen, Abo-Links und verbundene Bildschirme benutzen sie weiter.
HOSTS=${FZ_HOSTS:-familienzeit-app.duckdns.org familienzeit.valdrakor.duckdns.org}

echo "== Benutzer und Ordner"
id "$U" >/dev/null 2>&1 || useradd --system --home-dir "$D" --shell /usr/sbin/nologin --comment "FamilienZeit" "$U"
for g in sudo docker adm; do gpasswd -d "$U" "$g" >/dev/null 2>&1 || true; done
mkdir -p "$D"
chown root:"$U" "$D"; chmod 750 "$D"
eigen() {   # Ordner, die dem Dienst gehören. Verknüpfungen weg, damit root nie woandershin schreibt
  for o in "$@"; do
    if [ -L "$D/$o" ]; then rm -f "$D/$o"; fi
    install -d -o "$U" -g "$U" -m 750 "$D/$o"
  done
}
eigen pb_data eingang laden aussen
if [ -L "$D/anbieter.txt" ]; then rm -f "$D/anbieter.txt"; fi
touch "$D/anbieter.txt"; chown "$U:$U" "$D/anbieter.txt"; chmod 640 "$D/anbieter.txt"

echo "== Port prüfen"
if ss -ltnH "sport = :$PORT" | grep -q . && ! systemctl is-active -q familienzeit; then
  echo "Port $PORT ist schon belegt, breche ab:"; ss -ltnp "sport = :$PORT"; exit 1
fi

echo "== PocketBase $PB_VER"
rm -f "$D/pocketbase.alt"
if [ "$(sudo -u "$U" "$D/pocketbase" --version 2>/dev/null | awk '{print $3}')" != "$PB_VER" ]; then
  command -v unzip >/dev/null || apt-get install -y -qq unzip
  T=$(mktemp -d)
  curl -fsSL -o "$T/pb.zip" "https://github.com/pocketbase/pocketbase/releases/download/v${PB_VER}/pocketbase_${PB_VER}_linux_arm64.zip" --retry 6 --retry-all-errors --retry-delay 10
  echo "$PB_SHA  $T/pb.zip" | sha256sum -c --quiet
  unzip -oq "$T/pb.zip" pocketbase -d "$T"
  if [ -f "$D/pocketbase" ]; then mv "$D/pocketbase" "$D/pocketbase.alt"; fi
  install -o root -g root -m 755 "$T/pocketbase" "$D/pocketbase"
  rm -rf "$T"
fi
chown root:root "$D/pocketbase"; chmod 755 "$D/pocketbase"

echo "== Code aus dem Repo"
SELBST=$(cd "$(dirname "$0")/.." && pwd)
if [ -d "$D/repo/server" ]; then
  echo "Code ist da, neue Fassungen bringt der Workflow „Lieferung“."
elif [ -f "$SELBST/server/pb_hooks/lib.js" ]; then
  # Neuer Server: Code aus dem Ordner nehmen, in dem dieses Skript liegt (geht auch bei privatem Repository)
  mkdir "$D/repo" && cp -r "$SELBST/server" "$D/repo/"
  mkdir -p "$D/repo/app/src/main/resources" && cp "$SELBST/app/src/main/resources/rezepte.json" "$D/repo/app/src/main/resources/"
  echo "einrichtung 0" > "$D/repo/LIEFERUNG"
else
  echo "Kein Server-Code: dieses Skript aus einer Kopie des Repositorys starten."; exit 1
fi
chown -hR root:root "$D/repo"; chmod -R u+rwX,go+rX,go-w "$D/repo"
rm -rf "$D/repo.alt"   # gehörte vor dem 27.12.2026 noch dem Dienst, wird nach dem Vergleich nicht mehr gebraucht
install -m 755 "$D/repo/server/aktualisieren.sh" /usr/local/bin/familienzeit-update

echo "== Dienst"
cat > /etc/systemd/system/familienzeit.service <<EOF
[Unit]
Description=FamilienZeit Server (PocketBase)
After=network-online.target
Wants=network-online.target
# Mehrmals schnell an und aus (Schalter der Server-Verwaltung) darf den Start nicht sperren, ab Werk wäre nach 5 Starts in 10 s Schluss
StartLimitIntervalSec=60
StartLimitBurst=30

[Service]
User=$U
Group=$U
WorkingDirectory=$D
# Pause oder aus (gemeinsame Server-Verwaltung): Start still auslassen, auch nach einem Neustart des Servers. + = liest als root
ExecCondition=+/bin/sh -c 'python3 -I $D/repo/server/darf_laufen.py; [ \$\$? -ne 3 ]'
ExecStart=$D/pocketbase serve --http=127.0.0.1:$PORT --dir=$D/pb_data --hooksDir=$D/repo/server/pb_hooks --migrationsDir=$D/repo/server/pb_migrations --hooksWatch=false --origins=$(printf "https://%s," $HOSTS | sed "s/,$//")
Restart=on-failure
RestartSec=10
# sparsam: Spiel, Broker und Hitradar gehen vor
Nice=10
CPUWeight=20
CPUQuota=60%
MemoryHigh=200M
MemoryMax=300M
# räumt den eigenen Speicher früh genug auf, statt am Deckel beendet zu werden
Environment=GOMEMLIMIT=170MiB
OOMScoreAdjust=800
IOWeight=20
# abgeschottet: darf nur in den eigenen Ordner schreiben
NoNewPrivileges=true
ProtectSystem=strict
ProtectHome=true
PrivateTmp=true
# Ein Pfad statt vieler: sonst ginge das Verschieben von eingang nach laden nicht. Was root gehört, schützen die Dateirechte
ReadWritePaths=$D
ReadOnlyPaths=-/run/serverabsprache
InaccessiblePaths=-$D/verwalter.txt
UMask=0027
CapabilityBoundingSet=
AmbientCapabilities=
PrivateDevices=true
ProtectKernelTunables=true
ProtectKernelModules=true
ProtectKernelLogs=true
ProtectControlGroups=true
ProtectClock=true
ProtectHostname=true
ProtectProc=invisible
RestrictNamespaces=true
RestrictSUIDSGID=true
RestrictRealtime=true
LockPersonality=true
MemoryDenyWriteExecute=true
RemoveIPC=true
RestrictAddressFamilies=AF_INET AF_INET6 AF_UNIX AF_NETLINK
SystemCallArchitectures=native
SystemCallFilter=@system-service
SystemCallErrorNumber=EPERM
# kein Zugriff auf die Verwaltungsadresse der Oracle-Cloud
IPAddressDeny=169.254.0.0/16
LimitNOFILE=4096

[Install]
WantedBy=multi-user.target
EOF

cat > /etc/systemd/system/familienzeit-update.service <<EOF
[Unit]
Description=FamilienZeit Update (nur nach Serverabsprache)

[Service]
Type=oneshot
Nice=15
IOSchedulingClass=idle
ExecStart=/usr/local/bin/familienzeit-update
EOF

cat > /etc/systemd/system/familienzeit-update.timer <<EOF
[Unit]
Description=FamilienZeit alle 10 Minuten auf Updates prüfen

[Timer]
OnBootSec=5min
OnUnitActiveSec=10min
RandomizedDelaySec=60

[Install]
WantedBy=timers.target
EOF

systemctl daemon-reload

echo "== Verwalter-Zugang (Passwort bleibt auf dem Server)"
if [ ! -s "$D/verwalter.txt" ]; then
  PW=$(head -c 32 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)
  printf 'E-Mail: verwalter@familienzeit.local\nPasswort: %s\n' "$PW" > "$D/verwalter.txt"   # geheimnis-ok: nur in die Datei
  # erst Migrationen anlegen lassen, dann Verwalter setzen
  sudo -u "$U" "$D/pocketbase" migrate up --dir="$D/pb_data" --hooksDir="$D/repo/server/pb_hooks" --migrationsDir="$D/repo/server/pb_migrations" >/dev/null
  sudo -u "$U" "$D/pocketbase" superuser upsert verwalter@familienzeit.local "$PW" --dir="$D/pb_data" >/dev/null
  unset PW
fi
chown root:root "$D/verwalter.txt"; chmod 600 "$D/verwalter.txt"

gesund() { for _ in $(seq 45); do curl -sf -m 3 "http://127.0.0.1:$PORT/api/health" >/dev/null && return 0; sleep 1; done; return 1; }

echo "== Start"
systemctl enable -q familienzeit.service familienzeit-update.timer
if [ -f "$D/pocketbase.alt" ]; then
  # Neue PocketBase-Version: Daten vorher kopieren. Startet sie nicht, kommen alte Version und Daten zurück.
  systemctl stop familienzeit.service
  rm -rf "$D/pb_data.vor-update"; mkdir "$D/pb_data.vor-update"
  (cd "$D/pb_data" && tar -c --exclude=./backups .) | tar -x -C "$D/pb_data.vor-update"
  systemctl start familienzeit.service
  if ! gesund; then
    echo "PocketBase $PB_VER startet nicht: zurück zur vorigen Version"
    systemctl stop familienzeit.service
    find "$D/pb_data" -mindepth 1 -maxdepth 1 ! -name backups -exec rm -rf {} +
    (cd "$D/pb_data.vor-update" && tar -c .) | tar -x -C "$D/pb_data"
    chown -hR "$U:$U" "$D/pb_data"
    mv "$D/pocketbase.alt" "$D/pocketbase"; chown root:root "$D/pocketbase"
    systemctl start familienzeit.service
  fi
  rm -rf "$D/pb_data.vor-update" "$D/pocketbase.alt"
else
  systemctl restart familienzeit.service
fi
gesund || echo "PocketBase antwortet nicht"
systemctl start familienzeit-update.timer
python3 "$D/repo/server/absprache.py" melde leicht
curl -s -m 5 "http://127.0.0.1:$PORT/api/health"; echo

rm -f "$D/bericht/sicherheit.json"   # Sicherheitsprüfung beim nächsten Mal neu

echo "== Caddy ($HOSTS)"
CF=/etc/caddy/Caddyfile
for HOST in $HOSTS; do
  if ! command -v caddy >/dev/null || [ ! -f "$CF" ]; then
    echo "Caddy ist nicht eingerichtet: kein HTTPS-Eintrag gesetzt."; break
  elif grep -qE "^[[:space:]]*${HOST//./\\.}[[:space:]]*\{" "$CF"; then
    echo "Eintrag für $HOST ist schon da."
  else
    B="$CF.vor-familienzeit-$(date -u +%Y%m%d%H%M%S)"
    cp -p "$CF" "$B"
    printf '\n# FamilienZeit (PocketBase), eingetragen von familienzeit/server/einrichten.sh\n%s {\n\tencode zstd gzip\n\treverse_proxy 127.0.0.1:%s\n}\n' "$HOST" "$PORT" >> "$CF"
    if caddy validate --config "$CF" --adapter caddyfile >/dev/null 2>&1; then
      systemctl reload caddy && echo "Eintrag gesetzt, Caddy sanft neu geladen (Sicherung: $B)"
    else
      cp -p "$B" "$CF"; echo "Caddy-Prüfung fehlgeschlagen: Sicherung zurück, nichts geändert"
    fi
  fi
done
sleep 10
for HOST in $HOSTS; do
  curl -s -m 20 -o /dev/null -w "https://$HOST/api/health → HTTP %{http_code}\n" "https://$HOST/api/health" || echo "$HOST: HTTPS noch nicht erreichbar (Zertifikat braucht evtl. eine Minute)"
done
echo "== Fertig"
systemctl --no-pager -n 0 status familienzeit.service | head -5 || true
