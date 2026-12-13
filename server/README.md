# FamilienZeit Server

PocketBase 0.40.6 auf dem Oracle-Server, nur lokal auf `127.0.0.1:8300`, nach außen über Caddy:
**https://familienzeit.valdrakor.duckdns.org** (zieht bei einem Serverumzug mit Valdrakor mit).

## Ordner
- `pb_migrations/` Datenmodell und Zugriffsregeln (wird beim Start angewendet)
- `pb_hooks/` Server-Logik: Familie gründen, Einladungen, Mitglieder, Konto löschen, nächtliches Aufräumen
- `einrichten.sh` einmalige Einrichtung (Benutzer `familienzeit`, Dienst, Caddy, Timer), darf erneut laufen
- `aktualisieren.sh` holt neue Fassungen alle 10 Minuten aus GitHub, Neustart nur nach Serverabsprache
- `absprache.py` Anmeldung bei der Serverabsprache (Gruppe `neu`)
- `test/regeln_test.py` prüft die Zugriffsregeln (läuft im Workflow „Server“)

## Datenmodell
- `users`: Konto. Ohne Anmeldung: die App legt beim ersten Start ein Gerätekonto an
  (zufällige E-Mail `…@geraet.invalid`, zufälliges Passwort). Beides zusammen ist der Wiederherstellungscode.
  E-Mail optional später. `family` und `role` (ersteller, erwachsener, kind) setzt nur der Server.
- `families`: name, owner, state (Bundesland). Ein Nutzer ist in höchstens einer Familie.
- `persons`: Personen im Kalender, auch ohne Handy (Farbe, Symbol, Foto, Geburtstag, optional Konto).
- `events`: Termine (start_at, end_at, all_day, persons, brings, picks_up, location, note, repeat,
  repeat_until, skip_dates, reminders, countdown, deleted_at für den Papierkorb).
- `templates`: Vorlagen. `invites`: Einladungscodes. `tombstones`: endgültig Gelöschtes für den Abgleich.

Abgleich: ein Aufruf `GET /api/familienzeit/abgleich?p=&e=&t=&g=` (Stände je Sammlung) liefert alle Änderungen seit dem letzten Stand,
dazu Familie/Rolle und Lage (`pb_hooks/abgleich.pb.js`). Eigene Änderungen gehen gesammelt über `/api/batch`, neue Einträge mit id vom Handy.

## Eigene Endpunkte
- `POST /api/familienzeit/beitreten` `{code}` Einladung einlösen
- `GET /api/familienzeit/einladung/{code}` Vorschau ohne Konto: Familie, wer einlädt, Rolle, Mitglieder (404 wenn ungültig)
- `GET /e/{code}` Einladungsseite für den Link (öffnet die App, zeigt sonst Code und Download)
- `GET /.well-known/assetlinks.json` Android App Links für `/e/`
- `POST /api/familienzeit/mitglied` `{user, aktion: "entfernen"|"rolle", role}` nur Ersteller
- `POST /api/familienzeit/verlassen`
- `GET /api/familienzeit/lage` → `{level: frei|sparsam|pause}`: bei sparsam/pause gleicht die App seltener ab

## Regeln
Nur eigene Familie sichtbar, Kinder nur lesen, Einladungen nur vom Ersteller (8 Zeichen, einmal, 48 h).
Konto löschen löscht beim Ersteller die ganze Familie. Papierkorb nach 30 Tagen endgültig (03:17 UTC).
Sicherung täglich 03:47 UTC, 7 Stück. Speicherdeckel 300 MB, niedrige Priorität.
Verwalter-Zugang liegt nur auf dem Server in `/opt/familienzeit/verwalter.txt`.
