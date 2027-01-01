#!/usr/bin/env bash
# Richtet FamilienZeit auf einer frischen Wegwerf-Maschine ein (nur GitHub Actions, ARM) und prüft Abschottung, Lieferung,
# Rückweg bei kaputtem Update und Sicherheitsprüfung. Mit sudo starten.
# NEU=<Skript>: danach mit diesem einrichten.sh auf eine neue PocketBase-Version umsteigen und alles noch einmal prüfen.
set -euo pipefail
[ -n "${GITHUB_ACTIONS:-}" ] || { echo "Nur für GitHub Actions: legt Dienste und Benutzer an."; exit 1; }
cd "$(dirname "$0")/../.."
export FZ_HOSTS=localhost
D=/opt/familienzeit; U=familienzeit
gut() { echo "OK  $1"; }
schlecht() { echo "FEHLER $1"; journalctl -u familienzeit -n 30 --no-pager; exit 1; }
muss() { local n=$1; shift; if "$@" >/tmp/aus 2>&1; then gut "$n"; else cat /tmp/aus; schlecht "$n"; fi; }
darfnicht() { local n=$1; shift; if "$@" >/tmp/aus 2>&1; then schlecht "$n"; else gut "$n"; fi; }
lebt() { curl -sf -m 5 http://127.0.0.1:8300/api/health; }

# einrichten.sh schaltet den Zeitplan ein, der evtl. gleich einen Lauf startet: abwarten, sonst hält er die Sperre und die Aufrufe
# von familienzeit-update hier tun nichts
zeitplan_aus() {
  systemctl stop familienzeit-update.timer
  # is-active endet bei „activating“ mit einem Fehler: nur den Text prüfen, sonst wartet die Schleife wegen pipefail nie
  for _ in $(seq 60); do case "$(systemctl is-active familienzeit-update.service)" in active | activating) sleep 1 ;; *) break ;; esac; done
}

echo "== Einrichten mit Test-Schlüsseln"
W=/tmp/wurzel; mkdir -p $W/app/src/main/resources; cp -r server $W/; cp app/src/main/resources/rezepte.json $W/app/src/main/resources/
openssl req -x509 -newkey rsa:2048 -nodes -days 2 -subj /CN=test -keyout /tmp/s.pem -out $W/server/aussensicherung/empfaenger.pem 2>/dev/null
printf %s test-abruf | sha256sum | cut -d' ' -f1 >$W/server/aussensicherung/abruf.sha256
bash $W/server/einrichten.sh
zeitplan_aus
muss "Server läuft" lebt

echo "== Gehackter Dienst darf nichts Fremdes ändern"
als() { sudo -u $U "$@"; }
darfnicht "Code ändern" als sh -c "echo x >>$D/repo/server/einrichten.sh"
darfnicht "Code austauschen" als mv $D/repo $D/repo2
darfnicht "Programm ändern" als sh -c "echo x >>$D/pocketbase"
darfnicht "Datei neben dem Code anlegen" als touch $D/.einrichten-offen
darfnicht "Verwalter-Kennwort lesen" als cat $D/verwalter.txt
muss "Daten schreiben" als touch $D/pb_data/probe
# aus der Sicht des laufenden Dienstes
P=$(systemctl show -p MainPID --value familienzeit)
muss "Dienst ohne Sonderrechte" grep -q '^CapBnd:.0000000000000000$' /proc/$P/status
muss "Dienst mit Aufruf-Filter" grep -q '^Seccomp:.2$' /proc/$P/status
systemd-analyze security familienzeit.service --no-pager | tail -1

echo "== Lieferung"
paket() {   # $1 = Zeit, $2 = Schlüssel
  local t; t=$(mktemp -d); cp -r $W/. "$t/"; echo "test$1 $1" >"$t/LIEFERUNG"; echo "// $1" >>"$t/server/pb_hooks/lib.js"
  tar -czf /tmp/p.tar.gz -C "$t" LIEFERUNG server app; rm -rf "$t"
  openssl dgst -sha256 -sigopt rsa_padding_mode:pss -sign "$2" -out /tmp/p.sig /tmp/p.tar.gz
  install -o $U -g $U -m 640 /tmp/p.tar.gz $D/eingang/server.tar.gz
  base64 -w0 /tmp/p.sig | als sh -c "cat >$D/eingang/server.tar.gz.unterschrift"
}
stand() { cut -d' ' -f2 $D/repo/LIEFERUNG; }
openssl genrsa -out /tmp/fremd.pem 2048 2>/dev/null
paket 2000 /tmp/fremd.pem; familienzeit-update; muss "Fremde Unterschrift abgelehnt" [ "$(stand)" = 0 ]
paket 2000 /tmp/s.pem; familienzeit-update; muss "Neue Fassung eingespielt" [ "$(stand)" = 2000 ]
muss "Server läuft nach Lieferung" lebt
muss "Code gehört root" [ -z "$(find $D/repo ! -user root)" ]
paket 1000 /tmp/s.pem; familienzeit-update; muss "Alte Fassung abgelehnt" [ "$(stand)" = 2000 ]
echo geheim >/root/geheim; chmod 600 /root/geheim
als ln -s /root/geheim $D/eingang/server.tar.gz; als sh -c "echo x >$D/eingang/server.tar.gz.unterschrift"
familienzeit-update; muss "Verknüpfung auf fremde Datei wirkungslos" [ "$(cat /root/geheim)" = geheim ]

echo "== Sicherung"
als mkdir -p $D/pb_data/backups; rm -f $D/aussen/sicherung.p7m
(cd $D/pb_data && als python3 -m zipfile -c backups/probe.zip data.db); touch -d '10 minutes ago' $D/pb_data/backups/probe.zip
familienzeit-update
muss "Sicherung lesbar" sh -c "openssl cms -decrypt -binary -inform DER -inkey /tmp/s.pem -in $D/aussen/sicherung.p7m -out /tmp/s.zip && unzip -l /tmp/s.zip | grep data.db"

echo "== Sicherung vollständig zurückspielen"
# Familie mit Termin und Foto anlegen, sichern wie nachts, alles löschen, vom zweiten Ort zurückspielen, vergleichen
cat >/tmp/inhalt.py <<'PY'
import base64, hashlib, json, os, sqlite3, subprocess, sys, time, urllib.error, urllib.request
B = "http://127.0.0.1:8300"; D = "/opt/familienzeit/pb_data"
def req(m, p, body=None, tok=None):
    r = urllib.request.Request(B + p, method=m, data=json.dumps(body).encode() if body is not None else None,
                               headers={"Content-Type": "application/json", **({"Authorization": tok} if tok else {})})
    for versuch in range(5):
        try:
            return json.loads(urllib.request.urlopen(r).read() or b"{}")
        except urllib.error.HTTPError as e:   # eingebaute Anfrage-Bremse: kurz warten
            if e.code != 429 or versuch == 4: raise
            time.sleep(4)
def anmelden(wer="users", name="sicher@x.de", pw="geheim12345"):
    return req("POST", f"/api/collections/{wer}/auth-with-password", {"identity": name, "password": pw})
def verwalter():
    z = dict(l.strip().split(": ", 1) for l in open("/opt/familienzeit/verwalter.txt"))
    return anmelden("_superusers", z["E-Mail"], z["Passwort"])["token"]
if sys.argv[1] == "anlegen":
    req("POST", "/api/collections/users/records", {"email": "sicher@x.de", "password": "geheim12345", "passwordConfirm": "geheim12345", "name": "Sicher"})
    a = anmelden(); t = a["token"]
    f = req("POST", "/api/collections/families/records", {"name": "Muster", "owner": a["record"]["id"]}, t)
    p = req("POST", "/api/collections/persons/records", {"family": f["id"], "name": "Probe", "color": "#FF8800"}, t)
    req("POST", "/api/collections/events/records", {"family": f["id"], "title": "Turnen", "start_at": "2026-12-14 15:00:00.000Z", "end_at": "2026-12-14 16:00:00.000Z", "persons": [p["id"]]}, t)
    open("/tmp/bild.png", "wb").write(base64.b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC"))
    subprocess.run(["curl", "-sf", "-o", "/dev/null", "-X", "PATCH", "-H", "Authorization: " + t, "-F", "photo=@/tmp/bild.png;type=image/png", f"{B}/api/collections/persons/records/{p['id']}"], check=True)
elif sys.argv[1] == "sichern":
    req("POST", "/api/backups", {"name": "nacht.zip"}, verwalter())
elif sys.argv[1] == "loeschen":
    a = anmelden(); req("DELETE", f"/api/collections/users/records/{a['record']['id']}", None, a["token"])
elif sys.argv[1] == "weg":
    try: anmelden(); sys.exit("Konto ist noch da")
    except urllib.error.HTTPError as e: assert e.code == 400, e
elif sys.argv[1] == "app":   # So sieht es ein Handy: anmelden, Termine holen
    a = anmelden(); s = req("GET", "/api/familienzeit/abgleich?v=5", None, a["token"])
    assert [e["title"] for e in s["events"]] == ["Turnen"] and any(p.get("photo") for p in s["persons"]), s
elif sys.argv[1] == "abdruck":   # alle Einträge und Dateien
    db = sqlite3.connect(f"{D}/data.db"); aus = hashlib.sha256(); n = 0
    for (t,) in db.execute("select name from sqlite_master where type='table' and name not like 'sqlite_%' and name not like '\\_%' escape '\\' order by name").fetchall():
        for z in sorted(map(repr, db.execute(f'select * from "{t}"'))): aus.update((t + z).encode()); n += 1
    for o, _, ff in sorted(os.walk(f"{D}/storage")):
        for f in sorted(ff): aus.update((o + f).encode() + open(os.path.join(o, f), "rb").read()); n += 1
    print(n, aus.hexdigest())
PY
inhalt() { python3 -I /tmp/inhalt.py "$@"; }
inhalt anlegen; muss "Handy sieht Termin und Foto" inhalt app
rm -f $D/pb_data/backups/*.zip $D/aussen/sicherung.p7m
vor=$(inhalt abdruck); inhalt sichern
touch -d '10 minutes ago' $D/pb_data/backups/nacht.zip; familienzeit-update
cp $D/aussen/sicherung.p7m /tmp/zweiter-ort.p7m
inhalt loeschen; muss "Daten sind weg" inhalt weg
muss "Zurückspielen vom zweiten Ort" bash $D/repo/server/zurueckspielen.sh /tmp/zweiter-ort.p7m /tmp/s.pem
muss "Alle Einträge und Dateien gleich (${vor%% *})" [ "$(inhalt abdruck)" = "$vor" ]
muss "Handy sieht wieder Termin und Foto" inhalt app
inhalt loeschen
muss "Zurückspielen vom Server selbst" bash $D/repo/server/zurueckspielen.sh $D/pb_data/backups/nacht.zip
muss "Wieder alles gleich" [ "$(inhalt abdruck)" = "$vor" ]
muss "Handy sieht wieder alles" inhalt app

echo "== Pause und aus"
M=/var/lib/hofmeister/marken/familienzeit.json; mkdir -p "$(dirname $M)"
marke() { printf '%s' "$1" >$M; }
ms() { echo $(($(date +%s%3N) + $1)); }
steht() { [ "$(systemctl is-active familienzeit)" = inactive ]; }
schalter() { local r=0; python3 -I $D/repo/server/darf_laufen.py >/dev/null || r=$?; echo $r; }
rm -f $M; muss "Ohne Schalter: läuft" [ "$(schalter)" = 0 ]
for s in '' '{' '[]' 'null' '{"v":2,"zustand":"pause","seit":1,"bis":0}' '{"zustand":"pause","seit":1,"bis":0}' '{"v":1,"zustand":"an","seit":1,"bis":0}' '{"v":1,"zustand":"pause"}' "{\"v\":1,\"zustand\":\"pause\",\"seit\":1,\"bis\":$(ms -1000)}"; do
  marke "$s"; muss "Ungültig oder abgelaufen gilt als an: $s" [ "$(schalter)" = 0 ]
done
muss "Dienst startet trotz ungültigem Schalter" systemctl restart familienzeit
for _ in $(seq 30); do lebt >/dev/null && break; sleep 1; done; muss "und läuft" lebt
for z in pause aus; do
  marke "{\"v\":1,\"zustand\":\"$z\",\"seit\":$(ms 0),\"bis\":0}"
  systemctl stop familienzeit
  systemctl start familienzeit || true; muss "$z: Dienst startet nicht" steht
  touch $D/.neustart-offen $D/.einrichten-offen
  muss "$z: Update-Lauf endet still" familienzeit-update; muss "$z: Update startet nichts" steht
  muss "$z: Update bleibt vorgemerkt" test -e $D/.neustart-offen -a -e $D/.einrichten-offen
  muss "$z: Einrichten endet still" bash $D/repo/server/einrichten.sh; muss "$z: Einrichten startet nichts" steht
  muss "$z: Zurückspielen endet still" bash $D/repo/server/zurueckspielen.sh $D/pb_data/backups/nacht.zip; muss "$z: Zurückspielen startet nichts" steht
done
marke "{\"v\":1,\"zustand\":\"pause\",\"seit\":$(ms 0),\"bis\":$(ms 3600000)}"; muss "Pause mit Ende gilt" [ "$(schalter)" = 3 ]
marke $'{\n  "v": 1,\n  "zustand": "aus",\n  "seit": 1,\n  "bis": 0\n}\n'; muss "Mehrzeilig geschrieben gilt auch" [ "$(schalter)" = 3 ]
for s in datenschutz impressum konto-loeschen; do muss "Seite liegt bereit: $s" sudo -u nobody grep -q '</html>' /var/lib/familienzeit-seiten/$s.html; done
echo "== Update-Stand für die Verwaltung"
S=/var/lib/hofmeister/extern/familienzeit.json; mkdir -p "$(dirname $S)"
feld() { python3 -I -c "import json,sys,time; d=json.load(open('$S')); assert d['v']==1 and time.time()*1000-d['t']<60000 and len(open('$S').read())<4096, d; u=d['update']; print(u['letzter'],u['wartet'],u['angehalten'])"; }
familienzeit-update; muss "Ohne Datei wird keine angelegt" test ! -e $S
install -o $U -g $U -m 644 /dev/null $S; familienzeit-update
muss "In der Pause erneuert: wartet, angehalten" [ "$(feld)" = "ok 1 True" ]
ln -sfn /root/geheim "$S.v"; muss "Folgt keiner Verknüpfung" sh -c "! echo '{}' | python3 -I $D/repo/server/status.py --schreiben $S.v"; rm "$S.v"
muss "Datei gehört weiter dem Dienst" [ "$(stat -c '%U %a' $S)" = "$U 644" ]
rm $M; systemctl start familienzeit
for _ in $(seq 30); do lebt >/dev/null && break; sleep 1; done; muss "Nach der Pause läuft es wieder" lebt
muss "und zeigt denselben Stand" inhalt app
familienzeit-update; muss "Vorgemerktes Update ist eingespielt" test ! -e $D/.neustart-offen; zeitplan_aus; muss "und läuft danach" lebt
muss "Update gemeldet als ok" [ "$(feld)" = "ok 0 False" ]
paket 3000 /tmp/fremd.pem; familienzeit-update; muss "Abgelehnte Lieferung gemeldet als Fehler" [ "$(feld)" = "fehler 0 False" ]
touch $D/.neustart-offen; familienzeit-update; muss "Nächstes Update wieder ok" [ "$(feld)" = "ok 0 False" ]

echo "== Neustart des ganzen Servers (nur gespielt)"
cat >/tmp/tor.sh <<'TOR'
neustart_tor() { exec 9>>/tmp/tor.lock; flock -w "$NEUSTART_SPERRE_S" 9 || return 1; echo "Tor frei"; }
neustart_vorwarnung() { return 0; }
TOR
rm -f /tmp/neu.txt; touch /tmp/noetig; install -m 666 /dev/null /tmp/tor.lock; echo '{"updateDran": null, "brokerFenster": false}' >/tmp/lage.json; chmod 644 /tmp/tor.sh /tmp/lage.json
printf '#!/bin/sh\necho neu >/tmp/neu.txt\n' >/tmp/neustarten; chmod 755 /tmp/neustarten
spiel() { rm -f /tmp/neu.txt; env FZ_TOR=/tmp/tor.sh FZ_TOR_BENUTZER=runner FZ_NEUSTART_BEFEHL=/tmp/neustarten FZ_LAGE=/tmp/lage.json FZ_NOETIG=/tmp/noetig FZ_HALTEN=0 "${@:2}" bash server/neustart.sh "$1"; }
um() { TZ=Europe/Berlin date -d "$1" '+%F %T Europe/Berlin'; }
muss "Neustart zum Termin" spiel "$(um '1 minute ago')"; muss "wurde ausgelöst" test -s /tmp/neu.txt
darfnicht "Neustart zu spät" spiel "$(um '20 minutes ago')"
darfnicht "Neustart zu früh" spiel "$(um '1 hour')"
darfnicht "Neustart ohne Anlass" spiel "$(um now)" FZ_NOETIG=/tmp/gibtsnicht
echo '{"updateDran": "hitradar"}' >/tmp/lage.json; darfnicht "Neustart während fremdem Update" spiel "$(um now)"
muss "dabei nichts ausgelöst" test ! -e /tmp/neu.txt
um '1 day' >$D/repo/server/neustart-termin.txt; familienzeit-update; muss "Termin eingeplant" systemctl is-active familienzeit-neustart.timer
systemctl list-timers familienzeit-neustart.timer --no-pager | head -2
rm $D/repo/server/neustart-termin.txt; familienzeit-update; darfnicht "Termin abgesagt" systemctl is-active familienzeit-neustart.timer

echo "== Kaputtes Update"
mkdir -p /tmp/shim /tmp/kaputt; printf '#!/bin/sh\n[ "$1" = --version ] && echo "pocketbase version 9.9.9"\nexit 1\n' >/tmp/kaputt/pocketbase; chmod 755 /tmp/kaputt/pocketbase
(cd /tmp/kaputt && python3 -c "
import zipfile
i=zipfile.ZipInfo('pocketbase'); i.external_attr=0o755<<16
zipfile.ZipFile('pb.zip','w').writestr(i,open('pocketbase').read())")
printf '#!/bin/sh\ncase "$*" in *pocketbase_*) cp /tmp/kaputt/pb.zip "$3" ;; *) exec /usr/bin/curl "$@" ;; esac\n' >/tmp/shim/curl; chmod 755 /tmp/shim/curl
sed "s/^PB_VER=.*/PB_VER=9.9.9/; s/^PB_SHA=[0-9a-f]*/PB_SHA=$(sha256sum </tmp/kaputt/pb.zip | cut -c1-64)/" $D/repo/server/einrichten.sh >/tmp/kaputt/einrichten.sh
konten() { python3 -c "import sqlite3; print(sqlite3.connect('$D/pb_data/data.db').execute('select count(*) from users').fetchone()[0])"; }
curl -sf -o /dev/null http://127.0.0.1:8300/api/collections/users/records --json '{"email":"probe@x.de","password":"geheim12345","passwordConfirm":"geheim12345","name":"Probe"}'
vorher=$(konten); [ "$vorher" -gt 0 ]
PATH=/tmp/shim:$PATH bash /tmp/kaputt/einrichten.sh | grep "zurück zur vorigen"
zeitplan_aus
muss "Vorige Version läuft wieder" lebt
muss "Alle Konten noch da ($vorher)" [ "$(konten)" = "$vorher" ]

echo "== Fremde Internetseiten und Auffälliges"
herkunft() { curl -s -o /dev/null -D - -H "Origin: $1" http://127.0.0.1:8300/api/health | grep -qi '^access-control-allow-origin:'; }
darfnicht "Fremde Seite liest mit" herkunft https://boese.example
muss "Eigene Adresse darf" herkunft https://$FZ_HOSTS
als sh -c "printf '{\"%s\":{\"codes\":9999}}' $(date +%F) >$D/pb_data/auffaellig.json"
rm -f $D/bericht/sicherheit.json; familienzeit-update; muss "Viele Versuche werden gemeldet" grep -q '"angriff"' $D/bericht/sicherheit.json
als rm -f $D/pb_data/auffaellig.json; als ln -s /root/geheim $D/pb_data/auffaellig.json
rm -f $D/bericht/sicherheit.json; familienzeit-update; openssl cms -decrypt -inform PEM -inkey /tmp/s.pem -in $D/bericht/sicherheit.pem >/tmp/ber
darfnicht "Verknüpfung auf fremde Datei gelesen" grep -q '^geheim$' /tmp/ber; als rm -f $D/pb_data/auffaellig.json

echo "== Sicherheitsprüfung"
rm -f $D/bericht/sicherheit.json; familienzeit-update
curl -s -H 'X-Abruf: test-abruf' http://127.0.0.1:8300/api/familienzeit/sicherheit >/tmp/b.json
darfnicht "Bericht ohne Schlüssel" curl -sf http://127.0.0.1:8300/api/familienzeit/sicherheit
python3 -c "import json; d=json.load(open('/tmp/b.json')); print('Offen auf dieser Testmaschine:', d['offen']); assert 'familienzeit' not in d['offen']; open('/tmp/b.pem','w').write(d['bericht'])" || { openssl cms -decrypt -inform PEM -inkey /tmp/s.pem -in $D/bericht/sicherheit.pem; schlecht "Bericht"; }
openssl cms -decrypt -inform PEM -inkey /tmp/s.pem -in /tmp/b.pem
echo "== Alle Regeln mit abgeschottetem Dienst"
regeln() { echo verschluesselt >$D/aussen/sicherung.p7m; ABRUF_TEST=test-abruf PB_DATEN=$D/pb_data PB_URL=http://127.0.0.1:8300 python3 server/test/regeln_test.py >/tmp/regeln 2>&1 || { grep -v '^OK' /tmp/regeln; schlecht "Regeln"; }; gut "Regeln ($(grep -c '^OK' /tmp/regeln) Prüfungen)"; }
regeln

if [ -n "${NEU:-}" ]; then
  vorher=$(konten)
  echo "== Umstieg auf PocketBase $(sed -n 's/^PB_VER=//p' "$NEU")"
  cp "$NEU" $D/repo/server/einrichten.sh; bash $D/repo/server/einrichten.sh
  muss "Neue Version läuft" lebt
  muss "Neue Version ist aktiv" [ "$($D/pocketbase --version | awk '{print $3}')" = "$(sed -n 's/^PB_VER=//p' "$NEU")" ]
  muss "Alle Konten noch da" [ "$(konten)" = "$vorher" ]
  systemctl stop familienzeit; rm -rf $D/pb_data; install -d -o $U -g $U -m 750 $D/pb_data; systemctl start familienzeit
  for _ in $(seq 30); do lebt >/dev/null && break; sleep 1; done
  regeln
fi

echo "Alles gut."
