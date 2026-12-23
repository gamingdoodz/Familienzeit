#!/usr/bin/env bash
# Einmalige Einrichtung von FamilienZeit (PocketBase) auf dem Oracle-Server. Mit sudo starten.
# Darf beliebig oft laufen: legt nur an, was fehlt, und ändert nichts an Hitradar, Valdrakor oder dem Broker.
#
#  - eigener Benutzer "familienzeit" ohne sudo und ohne docker
#  - PocketBase nur lokal auf 127.0.0.1:8300, nach außen über Caddy mit HTTPS
#  - Speicherdeckel 300 MB, niedrige CPU-Priorität, wird bei Speichermangel vor allen anderen beendet
#  - spielt alle 10 Minuten ein, was der Workflow „Lieferung“ gebracht hat (kein Zugang zu GitHub nötig)
#  - meldet sich bei der Serverabsprache an
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Bitte mit sudo starten."; exit 1; }

PB_VER=0.40.6
PB_SHA=d22c66ceb67ca92b7d767f36d826e848a276bcfa3c197ead20bf87c42208984f   # pocketbase_${PB_VER}_linux_arm64.zip
U=familienzeit
D=/opt/familienzeit
PORT=8300
# Erste Adresse: die aktuelle. Zweite: die frühere (bis 23.12.2026), muss bleiben: ältere App-Versionen,
# verschickte Einladungen, Abo-Links und verbundene Bildschirme benutzen sie weiter.
HOSTS=${FZ_HOSTS:-familienzeit-app.duckdns.org familienzeit.valdrakor.duckdns.org}
REPO_URL=https://github.com/gamingdoodz/familienzeit.git

echo "== Benutzer und Ordner"
id "$U" >/dev/null 2>&1 || useradd --system --home-dir "$D" --shell /usr/sbin/nologin --comment "FamilienZeit" "$U"
for g in sudo docker adm; do gpasswd -d "$U" "$g" >/dev/null 2>&1 || true; done
mkdir -p "$D"
chown "$U:$U" "$D"; chmod 750 "$D"

echo "== Port prüfen"
if ss -ltnH "sport = :$PORT" | grep -q . && ! systemctl is-active -q familienzeit; then
  echo "Port $PORT ist schon belegt, breche ab:"; ss -ltnp "sport = :$PORT"; exit 1
fi

echo "== PocketBase $PB_VER"
if [ "$(sudo -u "$U" "$D/pocketbase" --version 2>/dev/null | awk '{print $3}')" != "$PB_VER" ]; then
  command -v unzip >/dev/null || apt-get install -y -qq unzip
  T=$(mktemp -d)
  curl -fsSL -o "$T/pb.zip" "https://github.com/pocketbase/pocketbase/releases/download/v${PB_VER}/pocketbase_${PB_VER}_linux_arm64.zip"
  echo "$PB_SHA  $T/pb.zip" | sha256sum -c --quiet
  unzip -oq "$T/pb.zip" pocketbase -d "$T"
  install -o "$U" -g "$U" -m 755 "$T/pocketbase" "$D/pocketbase"
  rm -rf "$T"
fi

echo "== Code aus dem Repo"
SELBST=$(cd "$(dirname "$0")/.." && pwd)
if [ -d "$D/repo/server" ]; then
  echo "Code ist da, neue Fassungen bringt der Workflow „Lieferung“."
elif [ -f "$SELBST/server/pb_hooks/lib.js" ]; then
  # Neuer Server: Code aus dem Ordner nehmen, in dem dieses Skript liegt (geht auch bei privatem Repository)
  mkdir "$D/repo" && cp -r "$SELBST/server" "$D/repo/"
  mkdir -p "$D/repo/app/src/main/resources" && cp "$SELBST/app/src/main/resources/rezepte.json" "$D/repo/app/src/main/resources/"
  echo "einrichtung 0" > "$D/repo/LIEFERUNG"
  chown -R "$U:$U" "$D/repo"
else
  sudo -u "$U" git clone -q --depth 1 "$REPO_URL" "$D/repo"
fi
install -m 755 "$D/repo/server/aktualisieren.sh" /usr/local/bin/familienzeit-update

echo "== Dienst"
cat > /etc/systemd/system/familienzeit.service <<EOF
[Unit]
Description=FamilienZeit Server (PocketBase)
After=network-online.target
Wants=network-online.target

[Service]
User=$U
Group=$U
WorkingDirectory=$D
ExecStart=$D/pocketbase serve --http=127.0.0.1:$PORT --dir=$D/pb_data --hooksDir=$D/repo/server/pb_hooks --migrationsDir=$D/repo/server/pb_migrations --hooksWatch=false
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
ReadWritePaths=$D
ReadOnlyPaths=-/run/serverabsprache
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
  chown "$U:$U" "$D/verwalter.txt"; chmod 600 "$D/verwalter.txt"
  # erst Migrationen anlegen lassen, dann Verwalter setzen
  sudo -u "$U" "$D/pocketbase" migrate up --dir="$D/pb_data" --migrationsDir="$D/repo/server/pb_migrations" >/dev/null
  sudo -u "$U" "$D/pocketbase" superuser upsert verwalter@familienzeit.local "$PW" --dir="$D/pb_data" >/dev/null
  unset PW
fi

echo "== Start"
systemctl enable -q familienzeit.service familienzeit-update.timer
systemctl restart familienzeit.service
systemctl start familienzeit-update.timer
python3 "$D/repo/server/absprache.py" melde leicht
sleep 3
curl -s -m 5 "http://127.0.0.1:$PORT/api/health"; echo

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
systemctl --no-pager -n 0 status familienzeit.service | head -5
