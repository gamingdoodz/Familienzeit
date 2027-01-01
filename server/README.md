# FamilienZeit Server

PocketBase (Version in `einrichten.sh`) auf dem Oracle-Server, nur lokal auf `127.0.0.1:8300`, nach außen über Caddy:
**https://familienzeit-app.duckdns.org** (eigener Name in Kevs DuckDNS-Konto).
Die frühere Adresse https://familienzeit.valdrakor.duckdns.org bleibt dauerhaft gültig (ältere Apps, Einladungen, Abo-Links, verbundene Bildschirme).

**Serverumzug:** Bei DuckDNS für `familienzeit-app` die neue IP eintragen (valdrakor stellt Valdrakor selbst um), App und Links bleiben gleich.

## Ordner
- `pb_migrations/` Datenmodell und Zugriffsregeln (wird beim Start angewendet)
- `daten/ferien.json` Schulferien (OpenHolidays API, ODbL 1.0), erzeugt von `werkzeuge/ferien.py`, monatlich aktualisiert vom Workflow „Ferien“; liegt auch der App bei
- `pb_hooks/` Server-Logik: Familie gründen, Einladungen, Mitglieder, Konto löschen, nächtliches Aufräumen
- `einrichten.sh` einmalige Einrichtung (Benutzer `familienzeit`, Dienst, Caddy, Timer), darf erneut laufen
- `aktualisieren.sh` spielt alle 10 Minuten ein, was der Workflow „Lieferung“ gebracht hat, Neustart nur nach Serverabsprache
- `sicherheit.sh` prüft den ganzen Server einmal am Tag auf Sicherheitslücken (nur lesen)
- `neustart.sh` startet den ganzen Server zu einem vereinbarten Termin neu (`neustart-termin.txt`, löschen = absagen), über das Neustart-Tor des Spiels
- `zurueckspielen.sh` Sicherung zurückspielen (siehe unten)
- `aussensicherung/` öffentlicher Schlüssel und Abruf-Prüfwert für die Sicherung am zweiten Ort
- `darf_laufen.py` liest den Schalter der gemeinsamen Server-Verwaltung (siehe „Pause und aus“)
- `absprache.py` Anmeldung bei der Serverabsprache (Gruppe `neu`)
- `test/einrichtung_test.sh` richtet alles auf einer Wegwerf-Maschine ein und greift es an (Workflow „Server“)
- `test/regeln_test.py` prüft die Zugriffsregeln (läuft im Workflow „Server“)

## Datenmodell
- `users`: Konto. Ohne Anmeldung: die App legt beim ersten Start ein Gerätekonto an
  (zufällige E-Mail `…@geraet.invalid`, zufälliges Passwort). Beides zusammen ist der Wiederherstellungscode.
  E-Mail optional später. `family` und `role` (ersteller, erwachsener, kind) setzt nur der Server.
- `families`: name, owner, state (Bundesland, setzt der Ersteller; der Abgleich meldet es unter `ich.state`), behalten (so viele Jahre bleiben vergangene Termine, 0 = alles; `ich.behalten`). Ein Nutzer ist in höchstens einer Familie.
- `persons`: Personen im Kalender, auch ohne Handy (Farbe, Symbol, Foto, Geburtstag, optional Konto).
- `events`: Termine (start_at, end_at, all_day, persons, brings, picks_up, location, note, repeat,
  repeat_until, skip_dates, reminders, countdown, deleted_at für den Papierkorb, `raeumen` "auto" = automatisch aufgeräumt, "nie" = bewusst behalten), `sicht` ""/ich/ohne mit `sicht_von` (setzt der Server) und `sicht_ohne` (Personen): verborgene Termine gibt der Server Ausgeschlossenen und Bildschirmen gar nicht heraus, der Abgleich meldet sie nur als `verborgen` mit Kennung und Zeit).
- `templates`: Vorlagen (Titel, Symbol, feste Uhrzeit `start_time` als "HH:mm", Länge, Personen, Bringen/Abholen, Ort, Notiz, Wiederholung, Erinnerungen, `sort`). `shopping`: Einkaufsliste (Titel, Menge `amount`, Abteilung `category`, `done`; `created_by` setzt der Server, Abgehaktes wird nach 30 Tagen gelöscht). `tasks`: Aufgaben (Titel, `persons`, `due` "yyyy-MM-dd", `repeat` ""/daily/weekdays/weekly, `stars`). `task_log`: erledigt (Aufgabe, Person, Tag `day`, Sterne vom Server), auch Kinder dürfen anlegen und ihre eigenen löschen, nach 400 Tagen weg. `meals`: Essensplan (`day`, `slot` frueh/mittag/abend, `title`, `ingredients` als Text), nach 400 Tagen weg. `infos`: Wichtige Infos (`title`, `phone`, `note`, `symbol`, `pinned`, `frist` = „Tag|Tage vorher|Monate bis zur nächsten“, siehe Fristen.kt). `invites`: Einladungscodes. `abos`: Abo-Links (Geheimnis pro Konto und Person, nur der Server liest sie). `umfragen` und `umfrage_antworten`: „Wer kommt?“ und Abstimmungen (nur Hooks lesen und schreiben sie). `tombstones`: endgültig Gelöschtes für den Abgleich.

Abgleich: ein Aufruf `GET /api/familienzeit/abgleich?p=&e=&t=&s=&a=&l=&m=&i=&g=` (Stände je Sammlung) liefert alle Änderungen seit dem letzten Stand,
dazu Familie/Rolle und Lage (`pb_hooks/abgleich.pb.js`). Eigene Änderungen gehen gesammelt über `/api/batch`, neue Einträge mit id vom Handy.

## Eigene Endpunkte
- `POST /api/familienzeit/beitreten` `{code}` Einladung einlösen
- `POST /api/familienzeit/behalten` `{jahre: 0|1|2|5}` wie lange vergangene Termine bleiben (Erwachsene). Aufräumen tun die Handys, die Zeiten sind verschlüsselt
- `GET /api/familienzeit/einladung/{code}` Vorschau ohne Konto: Familie, wer einlädt, Rolle, Mitglieder (404 wenn ungültig)
- `GET /e/{code}` Einladungsseite für den Link (öffnet die App, zeigt sonst Code und Download)
- `GET /.well-known/assetlinks.json` Android App Links für `/e/`
- `POST /api/familienzeit/mitglied` `{user, aktion: "entfernen"|"rolle"|"sperren"|"entsperren", role}` nur Ersteller
- `GET /api/familienzeit/sperren` Gesperrte der Familie, nur Ersteller. Gesperrte sind nicht in der Familie (`users.family` leer), alle Regeln gelten ohne Ausnahme. Was zum Zurückholen nötig ist, steht in `sperren` (nur der Server liest sie), Ablauf in `lib.js`
- `POST /api/familienzeit/verlassen`
- `GET /datenschutz` Datenschutzerklärung (Link für Google Play), Text in `pb_hooks/datenschutz.js`, Kontakt in `lib.js`
- `GET /konto-loeschen` Webseite zum Löschen von Konto und Daten (Link für Google Play), mit Wiederherstellungscode
- `POST /api/familienzeit/konto-loeschen` `{kennung, passwort, weitere, pruefen}` (im Browser aus dem Code abgeleitet, `{code}` nur für sehr alte Konten), mit `pruefen` nur Vorschau, sonst löschen (10 Versuche/Minute)
- `GET /api/familienzeit/sicherung` verschlüsselte Sicherung, nur mit Header `X-Abruf` (Workflow „Sicherung“)
- `GET /api/familienzeit/ferien?stand=` Schulferien aller Bundesländer (`daten/ferien.json`, ohne Konto), 204 wenn die App den Stand schon hat
- `GET /api/familienzeit/abo?v=2` eigene Abo-Links, `POST /api/familienzeit/abo` `{aktion: anlegen|inhalt|erneuern|umstellen|merken|ablauf|sperren, …}` (Beschreibung oben in `pb_hooks/abo.pb.js`). Der Server speichert vom Geheimnis des Links nur eine Prüfsumme (`kennung`), die Termine liegen damit verschlossen in `inhalt`, die Adresse mit dem Familienschlüssel verschlossen in `link` (`pb_hooks/abogeheimnis.js`, App: `daten/AboGeheimnis.kt`). Ältere Apps: `holen|neu|aus|kopie`
- `GET|POST /api/familienzeit/umfragen` „Wer kommt?“ und Abstimmungen der Familie, `GET|POST /api/familienzeit/umfrage/{kennung}` für Gäste ohne Konto, Seite dazu `/u` (Beschreibung in `pb_hooks/umfrage.pb.js`). Anonyme Abstimmungen (`anonym`, Migration `1700000031`): Stimmen ohne Konto und Zeit, wer abgestimmt hat steht getrennt in `gestimmt`, Ergebnis ab 3 Stimmen. Inhalt und Antworten sind mit einem Schlüssel verschlossen, der nur im Link hinter dem # steht. Grenzen: 60 pro Familie, 6 pro Termin, 100 Antworten, 60 Anfragen pro Minute und Anschluss (`pb_hooks/umfrage.js`, Migration `1700000025`)
- `GET /abo/{token}.ics` ICS-Feed für andere Kalender-Apps, ohne Konto, nur solange das Konto in der Familie ist (immer die ganze Antwort, kein ETag/304, `pb_hooks/ics.js`)
- `GET /api/familienzeit/lage` → `{level: frei|sparsam|pause, platz: ok|knapp|voll}`: bei sparsam/pause gleicht die App seltener ab

- `GET /laden/{datei}` Downloads: `FamilienZeit.apk` (fester Link für Handys ohne Google Play), Sprachpaket, Texterkennung
- `GET /api/familienzeit/version` → `{build, play}`: Version der APK und die, die Google Play seit mindestens 18 Stunden anbietet (0 = keine)
- `POST /api/familienzeit/freigabe` `{build}` von Google veröffentlichte Version, nur mit Header `X-Abruf` (Workflow „Freigabe“, alle 6 Stunden)
- `GET /daten/{datei}` freie Daten unter ODbL und CC BY-SA (`ferien.json`, `abfall-orte.json`, `rezepte.json`, `LIZENZ.md`)
- `GET /api/familienzeit/lieferung`, `POST /api/familienzeit/lieferung/{datei}` `{url, sha256, groesse, build, unterschrift}` Annahme neuer Fassungen, nur mit Header `X-Abruf` (Workflow „Lieferung“)

## Neue Fassungen (Lieferung)
Der Server hat keinen Zugang zu GitHub, das Repository darf öffentlich oder privat sein.
1. Workflow „Lieferung“ (nach Änderungen am Server, nach jedem Build auf main, einmal täglich) fragt, was der Server hat,
   und nennt ihm mit `werkzeuge/liefern.py` für alles, was fehlt (Server-Code, APK, Sprachpaket, Texterkennung), eine Adresse bei GitHub,
   die nur wenige Minuten und nur für diese eine Datei gilt. Der Server lädt sie im Hintergrund und prüft die Prüfsumme.
2. APK und Pakete liegen danach sofort unter `/laden/` (Ordner `/opt/familienzeit/laden`).
3. Der Server-Code ist mit `SICHERUNG_SCHLUESSEL` unterschrieben. `aktualisieren.sh` prüft das mit `aussensicherung/empfaenger.pem`,
   nimmt nur neuere Fassungen und legt sie nach `/opt/familienzeit/repo` (vorherige: `repo.alt`, laufender Stand: `repo/LIEFERUNG`).
4. Der Name für Impressum und Datenschutz steht nicht lesbar im Code, sondern verschlüsselt in `aussensicherung/anbieter.pem`.
   Der Workflow entschlüsselt ihn (`werkzeuge/anbieter.sh`, dort steht auch, wie man ihn ändert) und schickt ihn an
   `POST /api/familienzeit/anbieter`, er liegt dann in `/opt/familienzeit/anbieter.txt`. In die App kommt er beim Build auf main.
Kommt etwas nicht an, schlägt der Workflow „Lieferung“ oder „Server“ fehl und GitHub schickt eine E-Mail.
Neuer Server: Repository dorthin kopieren und `sudo bash server/einrichten.sh` starten, den Rest bringt die nächste Lieferung.

## Regeln
Nur eigene Familie sichtbar, Kinder nur lesen, Einladungen nur vom Ersteller (8 Zeichen, einmal, 48 h).
Konto löschen löscht beim Ersteller die ganze Familie. Papierkorb nach 30 Tagen endgültig (03:17 UTC).
Speicherdeckel 300 MB, niedrige Priorität.
Verwalter-Zugang liegt nur auf dem Server in `/opt/familienzeit/verwalter.txt`.

## Pause und aus
Die gemeinsame Server-Verwaltung (Projekt Valdrakor) kann FamilienZeit anhalten. Sie schreibt `/var/lib/hofmeister/marken/familienzeit.json`
(`{"v":1,"zustand":"pause"|"aus","seit":<ms>,"bis":<ms, 0 = ohne Ende>}`), hier wird nur gelesen (`darf_laufen.py`, Exit 3 = nicht starten).
- Solange der Schalter gilt, startet nichts: der Dienst (`ExecCondition`, auch nach einem Neustart des Servers), `aktualisieren.sh`
  (Updates bleiben vorgemerkt), `einrichten.sh`, `zurueckspielen.sh` (spielt zurück, startet aber nicht). Alle enden ohne Fehler.
- Fehlt die Datei, ist sie kaputt, unbekannt oder abgelaufen, läuft alles normal. Abgelaufen startet den Dienst nicht von selbst.
- Anhalten: Datei schreiben, dann `systemctl stop familienzeit.service`. Starten: Datei löschen, dann `systemctl start familienzeit.service`.
  Der Timer `familienzeit-update` läuft weiter und bleibt an.
- **Alles andere muss 503 liefern, nie 200 oder 404:** bei 200 hält die App Änderungen für gesendet, bei 404 verwirft sie sie.
- Mit dem Kopf `X-Wartung: pause` (oder `aus`) überspringen die Workflows ihre Arbeit (`werkzeuge/pause.sh`), und die Web-Oberfläche zeigt „FamilienZeit macht Pause“.
- Datenschutz, Impressum und Löschseite legt `aktualisieren.sh` täglich als Dateien nach `/var/lib/familienzeit-seiten`. Löschen selbst geht erst
  wieder, wenn der Dienst läuft, die Seite nennt dann die Kontakt-Adresse.
- Bei „aus“ über 30 Tage laufen die Sicherungen bei GitHub ab. Die auf dem Server (`pb_data/backups`) bleiben.

**Update-Stand für die Verwaltung:** `aktualisieren.sh` schreibt alle 10 Minuten, auch in der Pause, nach `/var/lib/hofmeister/extern/familienzeit.json`
(`status.py`): Fassung, letztes Update (ok, fehler, laeuft), ob eines wartet, und wann das HTTPS-Zertifikat abläuft. Die Datei legt die Verwaltung an,
sie gehört dem Benutzer `familienzeit`. Ohne sie passiert nichts. Unter `fristen` nur Gemessenes eintragen, keine Schlüssel oder Familiendaten.

Caddy während Pause oder aus, für beide Adressen (geprüft mit Caddy 2.10):
```
@rechtlich path /datenschutz /impressum /konto-loeschen
handle @rechtlich {
	root * /var/lib/familienzeit-seiten
	rewrite * {path}.html
	header Cache-Control no-cache
	header X-Robots-Tag "noindex, nofollow"
	header Referrer-Policy no-referrer
	header Content-Security-Policy "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"
	file_server
}
handle {
	header X-Wartung pause
	header Retry-After 3600
	header Cache-Control no-store
	header Content-Type "text/html; charset=utf-8"
	respond "<!doctype html>…" 503
}
```

## Abschottung
- Programm, Server-Code, Skripte und Verwalter-Kennwort gehören root. Der Dienst (Benutzer `familienzeit`) darf nur in `pb_data`, `eingang`,
  `laden`, `aussen` und `anbieter.txt` schreiben. Grund: `aktualisieren.sh` läuft als root und startet Skripte aus `repo`.
- `aktualisieren.sh` fasst Dateien des Dienstes nur mit dessen Rechten an (`als …`). Neue Skripte für root ebenso schreiben.
- Neuer Ordner zum Schreiben: in `einrichten.sh` bei `eigen` eintragen.
- Webseiten: Kopfzeilen für alle setzt `schutz.js`, die Skriptregeln (CSP) jede Seite selbst. Eingebettete Skripte nur mit `nonce`, nie `unsafe-inline`.
  Fremde Internetseiten dürfen nicht mitlesen (`--origins` in `einrichten.sh`, nur unsere Adressen).
- Abgewehrtes wird gezählt (abgelehnte Anmeldungen, falsche Codes, falscher Abrufschlüssel, gesperrte Wege): nur Anzahl je Tag, keine Adressen,
  in `pb_data/auffaellig.json`, 8 Tage. Auffällig viele meldet `sicherheit.sh` als „angriff“.

## Läuft von allein (auch ohne dass jemand etwas tut)
- Täglich: Sicherung, Erreichbarkeit, Lieferung, Selbstprüfung des Servers. Montags holt der Workflow „Sicherheit“ deren Ergebnis ab.
  Schlägt etwas fehl, schickt GitHub eine E-Mail. Einzelheiten der Prüfung sind verschlüsselt, im öffentlichen Protokoll stehen nur Bereiche.
- Mittwochs: Workflow „PocketBase“ prüft neue Versionen (0.40.x nach 7 Tagen, größere nach 30) und spielt sie ein. Startet eine auf dem
  Server nicht, stellt `einrichten.sh` Version und Daten von vorher wieder her. Die Version steht nur in `einrichten.sh`.
- Workflow „Sicherheit“ hält auch die Zeitpläne wach (GitHub schaltet sie in öffentlichen Repositories nach 60 ruhigen Tagen ab):
  Er schaltet sie jede Woche ein und macht nach 25 ruhigen Tagen einen kleinen Commit auf main (`werkzeuge/lebenszeichen.sh`).

## Schutz vor Überlastung
- Bremsen pro Internet-Anschluss (Anfragen pro Zeit): Migration `1700000020_schutz.js`. Neue eigene Endpunkte ohne Konto dort bedenken.
- Größen und Mengen: `pb_hooks/schutz.js` (Größe einer Anfrage, Menge pro Tag und Anschluss, Text pro Familie, freier Platz auf der Platte).
- Von außen erreichbar ist nur, was in `schutz.js` unter `OFFEN` steht; `/api/familienzeit/…` und normale Sammlungen gehen von selbst. Verwaltung nur auf dem Server selbst.
- Neue Sammlungen mit Familiendaten: in `schutz.js` (`FAMILIENDATEN`) und in `schutz.pb.js` eintragen.
- Zu voll = 507, zu viel auf einmal = 429 oder 503: die App behält die Änderung und versucht es später wieder.

## Sicherung
1. PocketBase sichert täglich um 03:47 UTC nach `pb_data/backups` (7 Stück).
2. `aktualisieren.sh` verschlüsselt die neueste Sicherung mit `aussensicherung/empfaenger.pem` nach `/opt/familienzeit/aussen/sicherung.p7m`.
3. Workflow „Sicherung“ holt sie um 05:37 UTC ab, prüft, ob sie sich entschlüsseln lässt und die Datenbank heil ist,
   und hebt sie 30 Tage als Artefakt auf. Schlägt er fehl, schickt GitHub eine E-Mail.
4. Danach startet er FamilienZeit mit der Sicherung in einer Wegwerf-Kopie ohne Netz und vergleicht Einträge und Fotos (`test/sicherung_probe.sh`).
   `zurueckspielen.sh` selbst prüft `test/einrichtung_test.sh` bei jeder Änderung am Server, mit erfundenen Daten.
Schlüssel: Workflow „Sicherungsschlüssel erzeugen“ (einmalig). Privater Schlüssel nur im Secret `SICHERUNG_SCHLUESSEL`,
Abruf-Schlüssel im Secret `SICHERUNG_ABRUF` (im Repo steht nur sein SHA-256).

Kopie für den Betreiber: Die Seite `/web/notfall.html` erzeugt im Browser ein Schlüsselpaar, der Workflow „Schlüssel abholen“ verschließt
`SICHERUNG_SCHLUESSEL` für dessen öffentlichen Teil (`werkzeuge/schluessel_verschliessen.sh`), nur dieser Browser kann ihn öffnen. Die Seite prüft
auch, ob Schlüssel und Sicherung zusammenpassen. Den ganzen Weg probt `werkzeuge/notfall_probe.sh` mit einem Wegwerf-Schlüssel. Wird `empfaenger.pem`
je ersetzt, die Prüfsumme in `web/notfall.js` mitändern. Das Artefakt „sicherung-…“ enthält auch Code und Anleitung (`werkzeuge/notfall_liesmich.txt`).

Zurückspielen (mit root auf dem Server, z. B. über den Valdrakor-Runner):
`sudo bash server/zurueckspielen.sh /opt/familienzeit/pb_data/backups/<datei>.zip` oder
`sudo bash server/zurueckspielen.sh sicherung.p7m schluessel.pem` (Artefakt vom zweiten Ort).
Der vorherige Stand bleibt als `pb_data.vorher-<Zeit>` liegen.

## Server verloren
Noch nie im Ganzen geübt. Geübt sind die einzelnen Teile: Einrichten auf einer frischen Maschine und Starten mit einer echten Sicherung.
1. Neuen Ubuntu-Server (ARM) anlegen, Ports 80 und 443 öffnen, Caddy installieren.
2. Bei DuckDNS die neue IP eintragen. Die frühere Adresse unter valdrakor gehört zum Projekt Valdrakor.
3. Repository dorthin kopieren, `sudo bash server/einrichten.sh` starten, danach den Workflow „Lieferung“.
4. Neueste Sicherung aus dem Workflow „Sicherung“ nehmen (Artefakt, 30 Tage) und mit `zurueckspielen.sh` einspielen.
   Den Schlüssel dazu hat der Betreiber (`familienzeit-schluessel.txt`), sonst mit dem Workflow „Schlüssel abholen“ holen (siehe „Sicherung“).
   Nie unverschlüsselt ablegen: Artefakte sind hier öffentlich.
5. Workflows „Server“ und „Sicherheit“ von Hand starten und prüfen, ob beide grün sind.
