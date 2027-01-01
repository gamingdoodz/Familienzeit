#!/usr/bin/env bash
# Prüft den ganzen Server auf Sicherheitslücken und ändert dabei nichts. Läuft einmal am Tag als root (aktualisieren.sh).
# Ergebnis in /opt/familienzeit/bericht: sicherheit.json (nur die offenen Bereiche) und sicherheit.pem (Einzelheiten,
# verschlüsselt mit aussensicherung/empfaenger.pem). Der Workflow „Sicherheit“ holt beides ab.
set -uo pipefail
export LC_ALL=C
U=familienzeit
D=/opt/familienzeit
HIER=$(cd "$(dirname "$0")" && pwd)
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
OFFEN=()
offen() { OFFEN+=("$1"); echo "OFFEN [$1] $2"; }
alter_tage() { echo $(( ($(date +%s) - $(stat -c %Y "$1")) / 86400 )); }

pruefen() {
  echo "== System"
  . /etc/os-release; echo "$PRETTY_NAME, Kernel $(uname -r), $(uptime -p)"
  if [ -f /usr/share/distro-info/ubuntu.csv ] && [ "$ID" = ubuntu ]; then
    ende=$(awk -F, -v v="$VERSION_ID" '$1 ~ "^" v {print $6}' /usr/share/distro-info/ubuntu.csv)
    echo "Sicherheitsupdates für dieses Ubuntu bis: ${ende:-unbekannt}"
    [ -z "$ende" ] || [ "$(date -d "$ende" +%s)" -gt $(( $(date +%s) + 90 * 86400 )) ] || offen betriebssystem "Ubuntu wird bald oder schon nicht mehr versorgt"
  fi

  echo "== Sicherheitsupdates"
  # In Dateien statt "| grep -q": mit pipefail bräche das früh endende grep die Prüfung
  apt-config dump >"$T/apt" 2>/dev/null
  grep -E '^APT::Periodic::|^Unattended-Upgrade::(Allowed-Origins|Automatic-Reboot|Origins-Pattern)' "$T/apt"
  if ! dpkg -s unattended-upgrades >/dev/null 2>&1 || ! grep -qE '^APT::Periodic::Unattended-Upgrade "[1-9]' "$T/apt"; then
    offen updates "automatische Sicherheitsupdates sind aus"
  fi
  echo "Zeitpläne: $(systemctl is-active apt-daily.timer apt-daily-upgrade.timer | xargs)"
  for s in update-success-stamp unattended-upgrades-stamp upgrade-stamp; do
    [ ! -e "/var/lib/apt/periodic/$s" ] || echo "$s: vor $(alter_tage "/var/lib/apt/periodic/$s") Tagen"
  done
  apt-get -s -o Debug::NoLocking=true dist-upgrade >"$T/upd" 2>/dev/null
  grep '^Inst' "$T/upd" | grep -i security >"$T/sec" || true
  echo "Offene Updates: $(grep -c '^Inst' "$T/upd"), davon Sicherheit: $(wc -l <"$T/sec")"; cut -c1-120 "$T/sec" | head -40
  [ ! -s "$T/sec" ] || [ ! -e /var/lib/apt/periodic/unattended-upgrades-stamp ] || [ "$(alter_tage /var/lib/apt/periodic/unattended-upgrades-stamp)" -lt 7 ] \
    || offen updates "Sicherheitsupdates liegen seit über einer Woche"
  if [ -e /var/run/reboot-required ]; then
    n=$(alter_tage /var/run/reboot-required); echo "Neustart nötig seit $n Tagen: $(sort -u /var/run/reboot-required.pkgs 2>/dev/null | xargs)"
    [ "$n" -lt 30 ] || offen neustart "seit $n Tagen nötig"
  fi

  echo "== SSH"
  if command -v sshd >/dev/null; then
    mkdir -p /run/sshd   # legt sshd sonst selbst an, fehlt aber, solange sich seit dem Start niemand angemeldet hat
    sshd -T >"$T/ssh" 2>/dev/null
    grep -q '^passwordauthentication ' "$T/ssh" || offen zugaenge "Einstellungen von SSH nicht lesbar"
    grep -E '^(port|listenaddress|passwordauthentication|kbdinteractiveauthentication|permitrootlogin|pubkeyauthentication|permitemptypasswords|maxauthtries|x11forwarding|allowusers) ' "$T/ssh"
    if grep -qE '^(passwordauthentication|kbdinteractiveauthentication|permitemptypasswords) yes' "$T/ssh"; then offen zugaenge "Anmeldung mit Kennwort ist an"; fi
    if grep -q '^permitrootlogin yes' "$T/ssh"; then offen zugaenge "root darf sich mit Kennwort anmelden"; fi
  fi
  # Nur Anzahl, Art und Beschriftung der Schlüssel, nicht die Schlüssel selbst
  while IFS=: read -r name _ uid _ _ heim shell; do
    case "$shell" in */nologin|*/false|*/sync|"") continue ;; esac
    echo "Benutzer mit Anmeldung: $name ($uid), Kennwort: $(passwd -S "$name" 2>/dev/null | awk '{print $2}'), Gruppen: $(id -nG "$name")"
    [ ! -f "$heim/.ssh/authorized_keys" ] || ssh-keygen -lf "$heim/.ssh/authorized_keys" 2>/dev/null | awk '{$2=substr($2,1,18); print "   Schlüssel:", $0}'
  done </etc/passwd
  echo "sudo ohne Kennwort:"; grep -rhs NOPASSWD /etc/sudoers /etc/sudoers.d | grep -v '^ *#' | cut -c1-150
  echo "fail2ban: $(systemctl is-active fail2ban 2>/dev/null)"
  { last -n 15 -w 2>/dev/null || true; } | awk 'NF {print "   zuletzt:", $1, $3, $4, $5, $6, $7}' | head -15

  echo "== Von außen erreichbar"
  ss -H -ltnup | awk '$5 !~ /^(127\.|\[::1\]|\[::ffff:127)/ {print "   " $1, $5, $7}' | sort -u
  echo "Firewall:"; { iptables -S INPUT; ip6tables -S INPUT; } 2>/dev/null | sed 's/^/   /' | head -60
  { iptables -t nat -S DOCKER; } 2>/dev/null | grep DNAT | sed 's/^/   Docker: /'
  if ! iptables -S INPUT 2>/dev/null | grep -E '^-P INPUT DROP|-j (REJECT|DROP|ufw)' >"$T/fw"; then offen firewall "lässt alles durch"; fi

  echo "== Dienste"
  echo "Fehlgeschlagen: $(systemctl --failed --no-legend --plain | awk '{print $1}' | xargs)"
  systemctl list-units --type=service --state=running --no-legend --plain | awk '{print $1}' | grep -vE '^(systemd|user@|getty|serial)' >"$T/dienste"
  while read -r d; do echo "   $d: Benutzer $(systemctl show -p User --value "$d")"; done <"$T/dienste" | sed 's/Benutzer $/Benutzer root/'
  ! command -v docker >/dev/null || docker ps --format '   Docker: {{.Names}} {{.Ports}}' 2>/dev/null
  echo "Caddy $(caddy version 2>/dev/null | cut -d' ' -f1), $(systemctl show -p User --value caddy 2>/dev/null)"
  find /etc/caddy -maxdepth 1 -type f -printf '   %M %u %f\n' 2>/dev/null

  echo "== Nach einem Neustart"
  # Was läuft gerade, käme aber nach einem Neustart des Servers nicht von selbst wieder?
  while read -r d; do
    st=$(systemctl is-enabled "$d" 2>/dev/null)
    case "$st" in enabled|enabled-runtime|static|alias|indirect|generated) ;; *) echo "   startet nicht von selbst: $d (${st:-unbekannt})" ;; esac
  done <"$T/dienste"
  systemctl list-units --type=timer --state=active --no-legend --plain | awk '{print $1}' | while read -r d; do
    [ "$(systemctl is-enabled "$d" 2>/dev/null)" != disabled ] || echo "   startet nicht von selbst: $d"
  done
  ! command -v docker >/dev/null || docker ps -q 2>/dev/null | xargs -r docker inspect -f '   Docker: {{.Name}} Neustart: {{.HostConfig.RestartPolicy.Name}}, läuft seit {{.State.StartedAt}}' 2>/dev/null
  echo "   seit dem letzten Start: $(uptime -s)"
  echo "   Dienste einzelner Benutzer: $(ls /var/lib/systemd/linger 2>/dev/null | xargs)"
  systemctl list-units 'user@*' --no-legend --plain | awk '{print "   " $1, $3, $4}'
  for b in $(ls /var/lib/systemd/linger 2>/dev/null); do
    systemctl --user -M "$b@" list-units --type=service,timer --state=active --no-legend --plain 2>/dev/null | awk '{print $1}' | while read -r d; do
      echo "   $b: $d ($(systemctl --user -M "$b@" is-enabled "$d" 2>/dev/null))"
    done
  done
  echo "   Nur auf dem Server selbst erreichbar: $(ss -H -ltn | awk '$4 ~ /^(127\.|\[::1\])/ {print $4}' | sort -u | xargs)"
  ps -eo user:14,etimes,args --no-headers 2>/dev/null | grep -iE 'broker|radar|hitradar|runsvc|Runner.Listener' | grep -v grep | cut -c1-160 | sed 's/^/   /'
  echo "   Geplanter Neustart: $(systemctl show -p NextElapseUSecRealtime --value familienzeit-neustart.timer 2>/dev/null)"
  journalctl -u familienzeit-neustart -n 5 --no-pager -o cat 2>/dev/null | sed 's/^/   /'
  echo "   Serverabsprache: $(head -c 1500 /run/serverabsprache/lage.json 2>/dev/null)"

  echo "== FamilienZeit"
  soll=$(sed -n 's/^PB_VER=//p' "$HIER/einrichten.sh"); ist=$(sudo -u "$U" "$D/pocketbase" --version 2>/dev/null | awk '{print $3}')
  echo "PocketBase $ist (soll $soll), Dienst $(systemctl is-active familienzeit), Zeitplan $(systemctl is-active familienzeit-update.timer)"
  [ "$soll" = "$ist" ] || [ -e "$D/.neustart-offen" ] || offen familienzeit "PocketBase-Version stimmt nicht"
  systemd-analyze security familienzeit.service --no-pager 2>/dev/null | tail -1
  ls -la "$D" | sed 's/^/   /'
  if [ ! -e "$D/.einrichten-offen" ] && sudo -u "$U" find "$D" "$D/repo" /usr/local/bin/familienzeit-update -maxdepth 3 -writable \
       ! -path "$D/pb_data*" ! -path "$D/eingang*" ! -path "$D/laden*" ! -path "$D/aussen*" ! -path "$D/anbieter.txt" ! -type l 2>/dev/null | grep . ; then
    offen familienzeit "der Dienst kann seinen eigenen Code ändern"
  fi
  ss -H -ltn 'sport = :8300' | grep -v '127\.0\.0\.1:8300' && offen familienzeit "PocketBase ist direkt von außen erreichbar"
  # Nur Anzahlen je Tag, ohne Adressen (pb_hooks/schutz.js). Die Datei gehört dem Dienst, darum nur mit dessen Rechten lesen.
  # "wege" (Versuche, die Verwaltung zu öffnen) machen Suchprogramme im Internet ständig: nur anzeigen.
  echo "Abgewehrt:"; sudo -u "$U" head -c 5000 "$D/pb_data/auffaellig.json" >"$T/auf" 2>/dev/null; cat "$T/auf"; echo
  if ! python3 -I - "$T/auf" <<'PY'
import json, sys, datetime
try: tage = json.load(open(sys.argv[1]))
except ValueError: sys.exit(0)
ab = str(datetime.date.today() - datetime.timedelta(days=7))
viel = {"anmeldungen": 1000, "codes": 300, "abruf": 200}
sys.exit(any(int(w.get(a, 0)) > n for t, w in tage.items() if t >= ab for a, n in viel.items()))
PY
  then offen angriff "sehr viele abgelehnte Versuche an einem Tag"; fi
  echo "Platz:"; df -h / | tail -1
  [ "$(df -P / | awk 'NR==2 {print $5}' | tr -d %)" -lt 90 ] || offen platz "Platte fast voll"
}

pruefen >"$T/bericht" 2>&1   # nicht in einer Pipe: OFFEN muss hier ankommen
if [ -L "$D/bericht" ]; then rm -f "$D/bericht"; fi
install -d -o root -g "$U" -m 750 "$D/bericht"
openssl cms -encrypt -binary -aes256 -outform PEM -in "$T/bericht" -out "$T/sicherheit.pem" -recip "$HIER/aussensicherung/empfaenger.pem" -keyopt rsa_padding_mode:oaep || exit 1
liste=$(printf '%s\n' "${OFFEN[@]}" | sort -u | sed '/^$/d; s/.*/"&"/' | paste -sd,)
printf '{"zeit":%s,"offen":[%s]}\n' "$(date +%s)" "$liste" >"$T/sicherheit.json"
for f in sicherheit.pem sicherheit.json; do install -o root -g "$U" -m 640 "$T/$f" "$D/bericht/$f"; done
echo "Sicherheitsprüfung: ${#OFFEN[@]} offen"
