# KONTEXT – FamilienZeit

Diese Datei liest jeder Chat zuerst. Am Ende jedes Chats wird sie kurz aktualisiert (nur das Wichtigste).

---

## Projekt FamilienZeit

Ich baue eine eigene Android App: einen sehr übersichtlichen und kostenlosen Familienkalender. Sie soll später im Play Store erscheinen. Es ist ein Kalender und keine Alles-in-einem-App. Lieber wenige Funktionen die richtig gut sind.

## Regeln für alle Chats in diesem Projekt

1. Sparsam arbeiten: nur lesen und ausgeben was für die Aufgabe nötig ist. Keine langen Code-Ausgaben im Chat. Code kommt direkt ins Repo.
2. Ein Chat hat nur ein Thema zum Beispiel Widget oder Einladungen. Kurz halten. Wenn ein Thema fertig ist kommt ein neuer Chat.
3. Antworten kurz und knackig. Am Ende nur: was erledigt ist, was ich tun muss, was als Nächstes kommt.
4. Gemeinsamer Kontext: Im Repo liegt die Datei KONTEXT.md. Jeder Chat liest sie zuerst. Darin stehen was die App können soll, diese Regeln, der aktuelle Stand, offene Aufgaben und wichtige Entscheidungen.
5. Am Ende jedes Chats wird KONTEXT.md kurz aktualisiert. Nur das Wichtigste, keine langen Berichte.
6. Nichts von diesem Text ohne meine Zustimmung ändern. Neue Ideen erst vorschlagen und unter Später eintragen.
7. Der erste Chat legt KONTEXT.md aus diesem Text an und teilt die Arbeit in sinnvolle Chats auf.

---

## App

Name: FamilienZeit
Paketname: de.gamingdoodz.familienzeit
Nur Android. Entwickler ist gamingdoodz. In der App und im Projekt soll nicht stehen dass sie von Claude gemacht wurde.
Sprache Deutsch.

## Oberfläche

Die Oberfläche muss richtig gut sein. Modern, ruhig und sofort verständlich auch für Oma und Kinder.
Material 3 mit weichen Animationen. Hell und Dunkel Modus. Große klare Schrift.
Wichtiges mit einem Tipp erreichbar. Neuer Termin immer über einen großen Plus Knopf.
Wischen zwischen Tagen und Wochen. Heute ist immer klar markiert.
Rückgängig nach Löschen und ein Papierkorb für 30 Tage.

## Version 1

1. Ansichten Tag, Woche, Monat und Liste. Start ist die Woche.
2. Jede Person hat eine eigene Farbe und ein Foto oder Symbol.
3. Ein Termin kann mehreren Personen gehören.
4. Ganztägige und mehrtägige Termine zum Beispiel Urlaub.
5. Wiederholungen: täglich, wöchentlich, alle 2 Wochen, monatlich, jährlich.
6. Geburtstage jährlich mit Alter.
7. Feld wer bringt und wer holt ab.
8. Ort mit Tippen öffnet Google Maps. Kurze Notiz zum Termin.
9. Erinnerungen als Benachrichtigung, pro Termin einstellbar.
10. Hinweis wenn jemand einen Termin neu anlegt oder ändert.
11. Warnung wenn eine Person zwei Termine gleichzeitig hat.
12. Schulferien und Feiertage automatisch, Bundesland wählbar.
13. Personen ohne Handy anlegen zum Beispiel kleine Kinder.
14. Kinderansicht mit Bildern statt Text: heute, morgen und wie oft noch schlafen.
15. Widget für den Startbildschirm: heute und die Woche.
16. Funktioniert auch offline und gleicht später ab.
17. Suche nach Terminen.
18. Termin per WhatsApp teilen.
19. Vorlagen für häufige Termine zum Beispiel Turnen oder Kita.
20. Termin schnell per Sprache anlegen zum Beispiel: Morgen 15 Uhr Turnen Lena.
21. Morgens auf Wunsch eine kurze Übersicht des Tages als Benachrichtigung.
22. Countdown für besondere Termine zum Beispiel Urlaub oder Geburtstag.

## Import und Export

Wechseln zu und von FamilienZeit soll ganz einfach sein.
Import aus Google Kalender, Samsung Kalender und allen Kalendern auf dem Handy.
Import und Export als ICS Datei, die Standard Datei für Kalender. So gehen auch Cozi, TimeTree, FamilyWall und Outlook.
Export der ganzen Familie oder nur einzelner Personen.
Automatische Sicherung, Wiederherstellen mit einem Tipp.

## Google, Alexa, Chromecast und Android Auto

Die Familientermine sollen sich auf Wunsch automatisch in einen Google Kalender spiegeln.
Damit kennen Google Assistant, Gemini, Chromecast mit Google TV, Google Nest und Android Auto die Termine.
Alexa kann den Google Kalender auch verknüpfen und dann Termine vorlesen.
Zusätzlich als Abo Link für andere Kalender Apps.
Prüfen ob Android Auto eine eigene Ansicht für die App zulässt. Wenn ja einbauen, sonst nur Erinnerungen im Auto.
Später einen eigenen Alexa Skill prüfen.

## Familien und Nutzer

Jeder der die App installiert kann eine Familie gründen und ist dort Ersteller.
Familien sind geschlossene Gruppen. Beitreten geht nur mit einer Einladung vom Ersteller per Link oder Code.
Eine Einladung gilt nur einmal und läuft nach 48 Stunden ab.
Rollen: Ersteller, Erwachsener, Kind. Kinder dürfen nur ansehen.
Der Ersteller kann Mitglieder entfernen.
Niemand darf Daten einer fremden Familie sehen.
Konto und Daten löschen muss in der App gehen.

## Server

Backend ist PocketBase auf meinem Oracle Server (Always Free, Frankfurt).
Dort laufen schon Hitradar und mein Spiel Valdrakor.
FamilienZeit meldet sich bei der Serverabsprache an: Valdrakor schreibt /run/serverabsprache/lage.json mit frei, sparsam oder pause je Dienst. Dienste melden sich in /var/lib/serverabsprache an.
Die App soll sparsam mit dem Server umgehen.
Kein Firebase. Benachrichtigungen ohne Firebase lösen.
Es dürfen keine laufenden Kosten entstehen.

## Code und Build

Ich habe keinen PC. Der Code kommt ins öffentliche GitHub Repo gamingdoodz/familienzeit und wird über GitHub Actions gebaut wie bei Hitradar.
Passwörter, Server Zugänge und der Signierschlüssel kommen nur in die GitHub Secrets und nie in den Code.
Lege möglichst alles selbst an und programmiere alles komplett.

Für den Play Store brauche ich später eine Datenschutzerklärung und die Angaben zur Datensicherheit.

## Später

Abwesenheiten zum Beispiel wann ein Kind bei der Mama ist.
Wandmodus für ein altes Tablet als Familienkalender an der Wand.
Abfahrtserinnerung mit Fahrzeit zum Ort.
Foto von einem Elternbrief machen und Termine daraus erkennen.
Termin bestätigen: „Ich übernehme das“ beim Bringen und Abholen.
Wochenrückblick am Sonntagabend: was kommt nächste Woche.
Kita- und Schul-Kalender (ICS-Abo) automatisch übernehmen.
Kleine Packliste am Termin, zum Beispiel Turnbeutel oder Schwimmsachen.
Gemeinsame freie Zeit der Familie finden.
Ferienbetreuung planen: Tage ohne Betreuung sichtbar machen.
Gemeinsame Einkaufsliste, live geteilt und abhakbar.
Wichtige Infos an einem Ort, zum Beispiel Kinderarzt und Kita-Telefon.

---

## Aktueller Stand

- 13.12.2026: Repo angelegt, KONTEXT.md erstellt, Arbeit in Chats aufgeteilt.
- 13.12.2026: Grundgerüst steht (Startbildschirm mit Platzhaltertext). Build über GitHub Actions: bei jedem PR und Push auf main eine Debug APK, auf main zusätzlich Release `test` zum Installieren. Signierschlüssel ist erzeugt und in den Secrets. Signierte FamilienZeit.apk liegt im Release `test`, AAB im Build-Artefakt.
- 13.12.2026: Design und Navigation stehen: eigene Farben (Petrol, Akzent Orange), große Schrift, runde Formen, Hell/Dunkel/Wie Handy in den Einstellungen. Unten Leiste Tag/Woche/Monat/Liste (Start Woche), Wischen zwischen Zeiträumen, Heute markiert, Knopf "Heute", großer Knopf "Neuer Termin". Bildschirme Familie, Einstellungen, Neuer Termin als Platzhalter.
- 13.12.2026: Server steht: PocketBase unter https://familienzeit.valdrakor.duckdns.org, Datenmodell und Zugriffsregeln in server/ (Beschreibung in server/README.md), getestet im Workflow „Server“. Updates holt sich der Server selbst, Neustart nur nach Serverabsprache.
- 13.12.2026: Kalenderansichten zeigen Termine (vorerst Beispielfamilie, lokal): Tag mit Jetzt-Linie, Woche mit Tageskarten, Monat mit Farbbalken und Tagesliste darunter, Liste der kommenden Termine. Tippen auf Tag öffnet die Tagesansicht, Tippen auf Termin zeigt Details. Vergangenes ist blass.
- 13.12.2026: Konto und Familie stehen: Beim ersten Start Begrüßung (Familie gründen, mit Code beitreten, Konto vom alten Handy holen, erst mal umsehen). Gerätekonto wird still angelegt. Familie-Bildschirm mit Mitgliedern, Rollen ändern, entfernen, verlassen, Familie löschen. Einstellungen: Name, Wiederherstellungscode, Konto und Daten löschen. Optionale E-Mail noch nicht gebaut (braucht einen Mail-Versand auf dem Server). Knopf "Jemanden einladen" ist da und zeigt bis Chat 5 nur einen Hinweis.
- 13.12.2026: Einladungen stehen: Ersteller wählt Erwachsener oder Kind und bekommt Code, Link und QR-Code (48 Stunden, einmal). Senden per Teilen, WhatsApp oder Link kopieren, Code zurückziehen oder neu machen. Tritt jemand bei, solange der Bildschirm offen ist, gibt es eine kleine Feier. Der Link öffnet die App direkt und füllt den Code aus; ohne App zeigt er eine schöne Einladungsseite mit Code und Download. Beim Beitreten sieht man vorher „Kev lädt dich ein“ mit Familie und Rolle.
- 13.12.2026: Bilder der App entstehen automatisch (Workflow „Bilder“, ohne Handy): alle Bildschirme hell und dunkel, 1200 x 2400. Ansehen im Zweig `bilder` auf GitHub (README dort zeigt alle Bilder).
- 13.12.2026: Wochenansicht scrollt beim Öffnen so, dass heute sichtbar ist.
- 13.12.2026: Barrierefreiheit im Kalender: TalkBack liest Termine und Tage als ganze Sätze, Überschriften, Blättern per Bedienhilfe-Aktion. Große Systemschrift ohne Überlauf, bessere Kontraste bei Vergangenem, Terminzeilen mind. 48 dp. Test `bedienbar` und Bilder mit 200 % Schrift.
- 13.12.2026: Konto löschen geht auch im Web (Pflicht für Google Play): https://familienzeit.valdrakor.duckdns.org/konto-loeschen mit dem Wiederherstellungscode. Server-Sicherung: täglich auf dem Server (7 Tage) und verschlüsselt an einem zweiten Ort (GitHub, 30 Tage), Workflow „Sicherung“ prüft sie jeden Morgen.

- 13.12.2026: Offline und Abgleich stehen: Alles wird zuerst auf dem Handy gespeichert (SQLite) und sofort angezeigt, dann sparsam abgeglichen. Ein Aufruf holt alle Änderungen der Familie, eigene Änderungen gehen gesammelt in einem Aufruf. Abgleich beim Öffnen, alle 5 Minuten solange offen (sparsam 15, pause 30), nach eigenen Änderungen und durch Herunterziehen. Offline angelegte Änderungen schickt Android später im Hintergrund. Kleine Leiste zeigt Offline, Serverstörung oder Beispielfamilie. Der Kalender zeigt jetzt echte Termine der Familie; ohne Familie die Beispielfamilie zum Umsehen.
- 13.12.2026: Benachrichtigungen ohne Firebase stehen: Erinnerungen pro Termin (pünktlich, mit „In 10 Min. erinnern“ und „Karte“), Hinweis wenn jemand aus der Familie einen Termin einträgt, ändert oder löscht (gesammelt in einer Benachrichtigung), Morgenübersicht mit Uhrzeit nach Wahl (aus ab Werk). Einstellungen: alles einzeln schaltbar, „Nur meine Termine“. Tippen öffnet den Termin. Die App fragt einmal nach der Erlaubnis, sobald es eine Familie gibt.
- 13.12.2026: Termin anlegen und bearbeiten steht: Plus-Knopf öffnet eine Seite mit Titel, Für wen (mehrere Personen), Wann (ganztägig, mehrtägig, schnelle Längen), Wiederholung mit Ende, Bringen und abholen, Ort mit Karte, Notiz, Erinnerung (Vorschlag 15 Min., ganztägig 9 Uhr). Warnung, wenn eine Person zur selben Zeit schon etwas hat. In den Details: Bearbeiten (bei Serien nur diesen oder diesen und alle folgenden), Ort antippen öffnet Google Maps. Löschen legt in den Papierkorb, mit Rückgängig. Kinder sehen kein Plus und kein Bearbeiten.

- 13.12.2026: Personen stehen: Familie-Bildschirm zeigt alle Personen im Kalender (Farbe, Bild, Rolle, nächster Geburtstag), Person ohne Handy hinzufügen. Bearbeiten: Name, Farbe, Symbol, Buchstabe oder Foto (Galerie oder Kamera, runder Zuschnitt), Geburtstag. Geburtstage stehen jedes Jahr automatisch mit Alter im Kalender. Jedes Mitglied mit App bekommt automatisch eine eigene Person.

- 13.12.2026: Feiertage und Schulferien stehen: Bundesland in den Einstellungen (gilt für die ganze Familie, legt der Ersteller fest; ohne Familie nur fürs Handy). Feiertage als Schild am Tag und Ring ums Datum, Ferien als Schild und im Monat als farbiges Band mit Erklärung darunter, in der Liste Feiertage und Ferienbeginn. Beides einzeln abschaltbar.
- 13.12.2026: Papierkorb steht: Einstellungen → Papierkorb zeigt gelöschte Termine nach Löschtag (heute, gestern, diese Woche, früher) mit Ring „Noch 23 Tage“ (rot ab 3 Tagen). Zurückholen mit einem Tipp (mit Rückgängig), einzeln endgültig löschen oder ganz leeren, jeweils mit Nachfrage. Kinder sehen ihn nur. Nach 30 Tagen löscht der Server nachts endgültig, die Handys räumen beim nächsten Laden mit auf.
- 13.12.2026: Play Store vorbereitet: neues App-Symbol (Kalenderblatt mit Herz, auch einfarbig), Datenschutzerklärung unter https://familienzeit.valdrakor.duckdns.org/datenschutz. Jeder Build auf main legt das signierte App Bundle in den Release `play` (und Zweig `play-paket`). Store-Texte, Symbol 512, Feature-Grafik und Store-Bilder liegen im Projektordner `play/`.
- 13.12.2026: Vorlagen und Termin per Sprache stehen: Mikrofon-Knopf über „Neuer Termin“ öffnet ein Blatt, das zuhört („Morgen 15 Uhr Turnen Lena, Papa holt ab“), erkannte Teile farbig markiert, Vorschau, dann „Eintragen“ (mit Rückgängig) oder „Anpassen“. Tippen geht auch. Vorlagen (für die ganze Familie) oben im neuen Termin als „Schnell ausfüllen“, „Als Vorlage“ speichern, Verwalten unter Einstellungen → Vorlagen, Vorschläge aus häufigen Terminen. „Morgen Turnen“ reicht, die Vorlage füllt den Rest.
- 13.12.2026: Kinderansicht und Countdown stehen: Schalter „Tage bis dahin zählen“ im Termin, Countdowns als Leiste oben in Woche und Liste (Bild im Ring), nahe Geburtstage zählen von selbst, Restzeit in den Details. Kinderansicht (Smiley oben im Kalender): Begrüßung mit Sonne/Mond, Heute und Morgen als große Bildkarten mit kleiner Uhr, „Wie oft noch schlafen“ mit einem Mond pro Nacht, Wahl Alle oder eine Person. Einstellungen: mit Kinderansicht starten, Countdown im Kalender, Geburtstage mitzählen.
- 13.12.2026: Import, Export und Sicherung stehen: Einstellungen → „Import, Export und Sicherung“. Termine aus allen Kalendern auf dem Handy oder aus einer .ics-Datei übernehmen (auch direkt mit FamilienZeit öffnen), mit Vorschau, „Für wen?“, nur kommende, ohne Doppelte, Rückgängig. Export als .ics für die ganze Familie oder einzelne Personen. Termin-Details: WhatsApp, Teilen, als Kalendereintrag senden. Das Handy sichert jeden Tag still (letzte 10 Stände), Zurückholen mit einem Tipp, Sicherung auch als Datei.
- 13.12.2026: Widgets stehen: „Heute“ (was heute noch kommt, laufender Termin mit „Jetzt“, danach morgen) und „Woche“ (Leiste der nächsten 7 Tage mit Punkten in den Personenfarben, darunter alle Termine; flach nur die Leiste). Hell/Dunkel wie in der App, Feiertag/Ferien als Schild, Plus-Knopf für neuen Termin, Tippen öffnet Termin oder Tag. Größe frei veränderbar, Vorschau in der Widget-Auswahl.
- 13.12.2026: Google Kalender und Abo-Link stehen: Einstellungen → „Google Kalender und Abo“. Spiegelung schreibt die Familientermine (auf Wunsch nur bestimmte Personen, mit Geburtstagen) in einen Kalender auf dem Handy, meist einen Google Kalender; Android gleicht ihn mit Google ab. Damit kennen Assistant, Gemini, Nest, Google TV, Android Auto und Alexa (über Google) die Termine. Abo-Link (ICS) für Outlook, Apple, Thunderbird und Google im Web, für die ganze Familie oder eine Person, mit Neuer Link und Abschalten.
- 13.12.2026: Suche steht: Lupe oben im Kalender. Sucht sofort beim Tippen, offline, in Titel, Ort, Notiz, Personen und wer bringt/abholt. Umlaute, Akzente und Groß/klein egal, Wortteile reichen, mehrere Wörter grenzen ein. Personen zum Antippen filtern. Treffer mit Datum, gefundene Stellen markiert, getrennt nach Kommend und Vorbei, Serien einmal mit dem nächsten Termin, Geburtstage über den Namen. Letzte Suchen bleiben auf dem Handy.
- 14.12.2026: Gründliche Prüfung: Build führt jetzt alle Tests aus, dazu Abgleich-Tests mit mehreren Handys gegen ein frisches PocketBase (offline, gleichzeitige Änderungen, Papierkorb, Kind, Rollen, Entfernen, Wiederherstellen, Konto löschen, 320 Termine). Neuer Workflow „Emulator“: Rundgang durch die App, Zufallstest (2.500 Klicks) mit Debug- und Release-App. Behoben: Release-App stürzte beim Start ab (R8), Stapel mit mehr als 20 neuen Terminen scheiterten am Server, gelöschte Person blockierte Änderungen, „Heute“ blieb über Mitternacht stehen, Termine über Nacht galten als vorbei, Alter bei Geburtstag am 29.2., Hintergrund bemerkte Änderungen erst nach 8–10 s.
- 14.12.2026: Neues Aussehen: Schrift Nunito (eingebettet, SIL OFL), warme Papier-Flächen mit weißen Karten und weichem Schatten, zweizeilige Kopfzeile („KW 51“ / „Dezember“) mit Werkzeugen in einer runden Leiste, Knöpfe unten in einer Reihe (Heute links nach dem Blättern, Sprache, Neuer Termin), Einstellungen in Karten mit Symbol-Kacheln. Neue Ansicht „Planer“ (Kevs Wunsch): Tage als Zeilen, Personen als Spalten, wie ein Familienplaner an der Wand; läuft fortlaufend nach unten (12 Wochen zurück, 2 Jahre voraus), Wochen als stehenbleibende Trenner.
- 14.12.2026: Knöpfe: Auf Kevs S25 Ultra reagierten Knöpfe in scrollbaren Seiten nicht (Schalter, Chips, Beginn/Ende, Abo-Link). Ursache: der Dehn-Effekt am Listenende hörte auf Samsung nicht auf, Compose hielt die Liste für „in Bewegung“ und schluckte die Tipps. Lösung: MainActivity schaltet auf Samsung-Geräten den Dehn-Effekt app-weit ab (LocalOverscrollFactory = null). Kev hat bestätigt, dass es geht. Die vorübergehende Fehlersuche-Anzeige ist wieder entfernt. Workflow „Emulator“ hat einen schnellen Job „Knöpfe mit echten Fingertipps“ (Android 34 und 36, Bilder im Zweig knoepfe-pr-<Nr>-<API>).
- 14.12.2026: Familienfreundlicher: leichtes Vibrieren bei Plus, Heute, Reitern, allen Schaltern, Personenwahl, Speichern, Löschen (folgt der Handy-Einstellung „Vibration bei Berührung“). „Neuer Termin“ ist jetzt ein runder Plus-Knopf rechts am Rand, das Mikrofon ist weg (lange auf Plus drücken = Termin per Sprache). Woche: Termine als weiche Pillen in der Personenfarbe, „Heute“ in der Datumskachel, Kopf „Diese Woche“.
- 14.12.2026: Tag, Monat, Liste und Widget im selben warmen Stil wie die Woche (Flächen in der Personenfarbe, Uhrzeit/Titel fett). Planer ohne Zeile „Ganztags“.
- 15.12.2026: Gemeinsame Einkaufsliste (aus „Später“ vorgezogen, Kevs Wunsch): runder Einkaufswagen-Knopf über dem Plus mit Zahl der offenen Sachen (in der Kopfleiste war kein Platz, der Monat wurde abgeschnitten). Ein Feld für alles („2 l Milch, Brot, Eier“ = drei Sachen mit Menge), Schnell-Knöpfe für Zuletzt-Gekauftes, sortiert nach Abteilungen wie im Laden, Bild wer es eingetragen hat. Abhaken mit einem Tipp, „Im Wagen“, Aufräumen mit Rückgängig, Stift zum Ändern/Löschen. Offline und Abgleich wie Termine, Kinder sehen nur.
- 15.12.2026: Abstürze: Samsung meldete „FamilienZeit stürzt häufig ab“. Ursache laut Google Play (4 Berichte, alle Kevs S25 Ultra, Versionen 138–172): die Google-Spiegelung wurde zum ersten Mal innerhalb eines snapshotFlow angelegt, ihre Zustände waren danach ungültig („Reading a state that was created after the snapshot was taken“). Behoben: alle App-Teile mit Zuständen entstehen außerhalb von Snapshots (FamilienZeit.onCreate). Außerdem: Fehler in allen Hintergrund-Abläufen (Wecker, Widgets, Nachsehen, Abgleich) beenden die App nicht mehr, Wecker brechen nach 8 s ab statt zu hängen. Fehler werden nur auf dem Handy festgehalten; Einstellungen → Über zeigt dann „Fehlerbericht teilen“. Workflow „Abstürze“ liest Absturzberichte aus Google Play (braucht die eingeschaltete Play Developer Reporting API).
- 16.12.2026: Blätter-Knöpfe: Auf einem Testgerät reagierten „Vorige/Nächste Woche“ nicht. Die Knöpfe standen ganz unten in der Liste: rechts verdeckt von Einkaufs- und Plus-Knopf, und am Listenende schluckte der Dehn-Effekt Tipps (war nur auf Samsung aus). Jetzt stehen die Knöpfe fest über Tag, Woche und Monat (Monat neu), der Dehn-Effekt ist auf allen Geräten aus, Platz unter den Listen für die runden Knöpfe größer (150 dp).
- 16.12.2026: Funktionen der Bezahl-Apps kostenlos (Kevs Wunsch „wie die bezahlten Apps, aber nur was Sinn macht“): Der runde Knopf über dem Plus öffnet jetzt die Listen mit Reitern unten: Einkauf, Aufgaben, Essen, Infos. **Aufgaben und Ämtchen**: für Personen, einmalig oder jeden Tag/Mo–Fr/jede Woche, 0–3 Sterne, Kinder haken selbst ab, Sterne der Woche, Ämtchen auch in der Kinderansicht. **Essensplan**: Woche mit Frühstück/Mittag/Abend, Zutaten, ein Tipp schreibt sie auf die Einkaufsliste, früher Gekochtes als Vorschlag. **Wichtige Infos**: Kinderarzt, Kita, WLAN usw., Tippen auf die Nummer ruft an, Notrufnummern. **Abends 18 Uhr „Für morgen“**: Geburtstage (morgen und eine Woche vorher), offene Aufgaben, was morgen fällig ist, Essen morgen. **Wandmodus** fürs Tablet (Einstellungen → Kinderansicht): große Uhr, heute, Aufgaben, Essen, nächste Tage, Bildschirm bleibt an, nachts gedimmt. Bewusst weggelassen: Familien-Chat, Standort teilen, Budget.
- 16.12.2026: Die Sicherung auf dem Handy enthält jetzt auch Aufgaben (mit Haken), Essensplan und Infos. Zurückholen bringt fehlende Einträge zurück, ohne Doppelte.
- 16.12.2026: Funktionen einzeln ausschalten (Kevs Wunsch): Einstellungen → „Funktionen“: Einkaufsliste, Aufgaben, Essensplan, Infos. Ausgeschaltetes verschwindet überall (Listen-Knopf, Reiter, Kinderansicht, Wandmodus, Abend-Hinweis), Eingetragenes bleibt. Gilt pro Handy.
- 16.12.2026: Navigation wie Cozi/FamilyWall (Kevs OK): unten Leiste **Kalender, Einkauf, Aufgaben, Essen, Infos** mit Zahlen (ausgeschaltete Funktionen fehlen, alle aus = keine Leiste). Ansichten Tag · Woche · Planer · Monat · Alle als runder Schalter oben im Kalender („Liste“ heißt jetzt „Alle“). Runder Listen-Knopf über dem Plus entfällt. Listen ohne Zurück-Pfeil, Zurück-Taste führt zum Kalender; Ansicht und Blätterstand bleiben beim Wechseln erhalten.
- 16.12.2026: Uhrzeit des Abend-Hinweises „Für morgen“ ist einstellbar (Einstellungen → Benachrichtigungen, Standard 18 Uhr).
- 16.12.2026: Neue Widgets (Kevs Wunsch): Kalender-Widgets fragen beim Ablegen „Was soll es zeigen?“: Heute, Woche, Planer, Monat (zum Blättern), Nächste Termine (4 Wochen), Wer hat was, auf Wunsch nur für eine Person; später über lange drücken → Einstellungen änderbar. Dazu **Einkaufsliste** (direkt abhaken, zuletzt Abgehaktes zurückholen), **Aufgaben** (abhaken mit Sternen, Sterne der Woche, auch nur für ein Kind) und **Countdown** (der nächste oder ein bestimmter). Ausgeschaltete Funktionen zeigen im Widget einen Hinweis.
- 16.12.2026: Tablets, Foldables und Querformat (Kevs Wunsch): ab 600 dp Leiste seitlich statt unten, Woche in zwei Spalten. Ab 840 dp (Tablet quer) rechts eine zweite Spalte: „Demnächst“, angetippte Termine öffnen sich dort statt als Blatt. Listen, Einstellungen und Formulare mittig (max. 760 dp). Handy hochkant unverändert.

- 16.12.2026: Sparsamer: Die App merkt sich die Anmeldung beim Server (Token, etwa eine Woche) statt bei jedem Start und jedem Nachsehen im Hintergrund neu mit Passwort anzumelden (teuerste Anfrage am Server). Verbindungen werden wiederverwendet (kein neuer TLS-Handschlag pro Anfrage), Mitglieder beim Start höchstens alle 12 Stunden. Server war schon sparsam (Indizes, gzip, kein Anfrage-Protokoll, 300 MB Deckel).
- 16.12.2026: Mehrere Familien (Kevs Wunsch, z. B. eigene und die von Freunden, bis 5): Familie → „Weitere Familie“ (gründen oder beitreten), Einladungslink fragt „Weitere Familie beitreten?“. Wechseln über die Pille oben im Kalender oder Familie → „Deine Familien“ (kurzer Übergang, App startet neu). Erinnerungen und Hinweise kommen aus allen Familien (mit Familienname), Tippen wechselt in die richtige. Morgenübersicht fasst alle zusammen. Widgets, Spiegelung, Abo, Feiertage, Sicherung gelten für die angezeigte. Ein Wiederherstellungscode holt alle, Konto löschen (App und Web) löscht alle.

- 16.12.2026: Gemeinsame Ansicht mehrerer Familien: Termine der anderen Familien stehen mit im Kalender, jede Familie als eigene Farbe mit Haus-Symbol (im Planer eigene Spalte). Nur ansehen, Details bieten „Zu Familie X wechseln“. Schalter unter Familie → „Alle zusammen im Kalender“ (an ab Werk).
- 16.12.2026: Neue Einstellungen (Kevs Wunsch „Alle“): Schriftgröße in der App (Klein bis Sehr groß), Kalender: Startansicht, Woche beginnt Montag oder Sonntag, Erinnerung für neue Termine (mit Uhrzeit und ganztägig). Ruhezeit (z. B. 22–7 Uhr): Benachrichtigungen kommen still. Kinderschutz mit PIN: Handy verhält sich wie für ein Kind (ansehen, Aufgaben und Einkauf abhaken), Einstellungen und Familie nur mit PIN, PIN vergessen = Wiederherstellungscode.
- 16.12.2026: Umzug aus anderen Apps (Kevs Wunsch, Umstieg von FamilyWall): Einstellungen → Import, Export und Sicherung → ein Knopf **„Importieren“** mit Assistent: Woher? (FamilyWall, Cozi, Google, Samsung, Outlook, Apple/iCloud, TimeTree, Bring! und andere Listen-Apps, Andere App oder Datei) → Was soll mit? (Termine, Einkaufsliste, Aufgaben ankreuzen) → je Teil eine kurze Anleitung und Übernehmen → Zusammenfassung. Termine per Kalender-Link (FamilyWall „iCal generieren“, Cozi-URL, iCloud „Öffentlicher Kalender“, Outlook „veröffentlichen“), vom Handy-Kalender (Google, Samsung, Outlook-App) oder als .ics-Datei. Listen per Einfügen oder Teilen an FamilienZeit („In FamilienZeit übernehmen“ im Teilen-Menü): Aufzählungszeichen, Kästchen, Nummern weg, Abgehaktes, Überschriften und Links bleiben draußen, Doppelte einmal. TimeTree gibt keine Termine heraus (laut TimeTree-Hilfe), dort nur Tipp mit Spracheingabe.

- 16.12.2026: Einkaufsliste lernt aus Gewohnheiten (Kevs Frage „Vorschläge oder lernt aus Gewohnheiten?“, beides, ohne Server und ohne KI-Dienst): Karte über der Liste mit **Bald wieder fällig** (nach dem üblichen Rhythmus, z. B. „Kaffee · alle 2 Wochen“, mit üblicher Menge), **Für den Essensplan** (fehlende Zutaten der nächsten 7 Tage, „Alle eintragen“) und **Oft gekauft**. Beim Tippen passende Sachen aus eigenen Käufen und gängigen Sachen. Von Hand geänderte Abteilungen merkt sich die App. Käufe aller in der Familie zählen mit.

## Offene Aufgaben – Aufteilung in Chats

Reihenfolge ist ein Vorschlag. Ein Chat pro Punkt. Erledigte Punkte abhaken.

- [x] 1. **Grundgerüst und Build**: Android Projekt (Kotlin, Jetpack Compose, Material 3), Paketname, GitHub Actions Build wie bei Hitradar, Signierung über GitHub Secrets.
- [x] 2. **Design und Navigation**: Farben, Schrift, Hell/Dunkel, Animationen, großer Plus Knopf, Grundnavigation.
- [x] 3. **Server einrichten**: PocketBase auf dem Oracle Server, Datenmodell, Zugriffsregeln (keine fremden Familien), Anmeldung bei der Serverabsprache.
- [x] 4. **Konto und Familie**: Anmelden, Familie gründen, Rollen, Mitglieder entfernen, Konto und Daten löschen.
- [x] 5. **Einladungen**: Link oder Code, nur einmal gültig, 48 Stunden.
- [x] 6. **Offline und Abgleich**: lokale Datenbank, sparsamer Abgleich mit dem Server.
- [x] 7. **Personen**: Farbe, Foto oder Symbol, Personen ohne Handy, Geburtstage mit Alter.
- [x] 8. **Kalenderansichten**: Tag, Woche, Monat, Liste, Wischen, Heute markiert, Start in der Woche.
- [x] 9. **Termin anlegen und bearbeiten**: mehrere Personen, ganztägig und mehrtägig, Wiederholungen, bringt/holt ab, Ort mit Google Maps, Notiz, Warnung bei Überschneidung.
- [x] 10. **Löschen und Papierkorb**: Rückgängig, Papierkorb 30 Tage.
- [x] 11. **Vorlagen und Spracheingabe**: Vorlagen für häufige Termine, Termin per Sprache.
- [x] 12. **Benachrichtigungen ohne Firebase**: Erinnerungen pro Termin, Hinweis bei neuen/geänderten Terminen, Morgenübersicht.
- [x] 13. **Schulferien und Feiertage**: automatisch, Bundesland wählbar.
- [x] 14. **Kinderansicht und Countdown**: Bilder statt Text, heute/morgen/wie oft noch schlafen, Countdown.
- [x] 15. **Widget**: heute und die Woche.
- [x] 16. **Suche und Teilen**: Suche nach Terminen, Termin per WhatsApp teilen.
- [x] 17. **Import und Export**: Kalender auf dem Handy, ICS Datei, ganze Familie oder einzelne Personen.
- [x] 18. **Sicherung**: automatische Sicherung, Wiederherstellen mit einem Tipp.
- [x] 19. **Google Kalender Spiegelung und Abo Link**.
- [x] 20. **Android Auto prüfen**: eigene Ansicht möglich? Sonst nur Erinnerungen im Auto.
- [ ] 21. **Play Store**: Datenschutzerklärung, Angaben zur Datensicherheit, Store Eintrag.

## Wichtige Entscheidungen

- Nur Android, Sprache Deutsch, Paketname de.gamingdoodz.familienzeit.
- Backend PocketBase auf eigenem Oracle Server. Kein Firebase. Keine laufenden Kosten.
- Build nur über GitHub Actions. Geheimnisse nur in GitHub Secrets.
- Kein Hinweis auf Claude in App, Repo oder Commits.
- Design: feste Farben in ui/theme (Farben vom Hintergrundbild nur als Schalter), Personenfarben-Liste `PersonFarben`, Animationen über `Bewegung`. Symbole selbst gezeichnet in ui/symbole (keine Icon-Bibliothek).
- Navigation ohne Zusatzbibliothek: `Navigator` mit Verlauf in ui/navigation, neue Bildschirme dort im enum `Ziel` eintragen.
- Daten in `daten/`: Modell (Termin.kt, mit Wiederholungen über `vorkommenAm`), `Kalender` (in FamilienZeit.kalender) ist der einzige Weg zum Lesen und Schreiben: `terminSpeichern` (leere id = neu), `inPapierkorb`, `ausPapierkorb`, `endgueltigLoeschen`, `personSpeichern`, `personLoeschen`. Nie direkt zum Server schreiben. Umwandlung Server ↔ App in Umwandlung.kt. Beispieldaten nur noch ohne Familie. Gemeinsame Termin-Bausteine (Karte, Zeile, Personenbild, Farbstreifen) in ui/kalender/TerminTeile.kt.
- Technik: Kotlin, Jetpack Compose, Material 3, minSdk 26, targetSdk 36, compileSdk 37.2 (neue Compose Versionen brauchen das). Versionen in gradle/libs.versions.toml.
- Signierung wie bei Hitradar: Secrets UPLOAD_KEYSTORE_B64 und UPLOAD_KEYSTORE_PASSWORD, Alias "upload". Ohne Secrets nur Debug APK. Erzeugen geht einmalig mit dem Workflow "Signierschlüssel erzeugen" (braucht Secret SECRETS_TOKEN). Bei Verlust Upload-Schlüssel über Play App Signing zurücksetzen.
- Vorschlag Android Auto (Recherche 13.12.2026): Eine eigene Ansicht ist nicht erlaubt. Google lässt in Android Auto nur bestimmte Kategorien zu (Medien, Nachrichten, Navigation, Orte wie Parken/Laden, Smart Home, Wetter, im Stand Spiele). Kalender gehört nicht dazu, so eine App würde im Play Store abgelehnt. Normale Erinnerungen fremder Apps zeigt Android Auto auch nicht an, nur echte Messenger (das als Trick zu nutzen verstößt gegen die Regeln). Empfehlung: Punkt 20 nur über die Google Kalender Spiegelung (Punkt 19) lösen. Dann zeigt die Kalender-Ansicht von Android Auto die Termine, mit Navigation zum Ort, und Google Assistant/Gemini liest sie vor. Kein eigener Code fürs Auto. Quellen: developer.android.com/training/cars (Kategorien), developer.android.com/training/cars/messaging.
- Keine Anmeldung nötig: Die App legt beim ersten Start unsichtbar ein Gerätekonto an. Wiederherstellungscode zum Umziehen aufs neue Handy, E-Mail optional. Familie gründen und einladen wie oben.
- Ein Konto (am Server) ist in höchstens einer Familie. Familie und Rolle setzt nur der Server. Ein Handy kann trotzdem mehreren Familien angehören (seit 16.12., siehe „Mehrere Familien“).
- Server: PocketBase 0.40.6, eigener Benutzer familienzeit, Port 8300 nur lokal, Caddy macht HTTPS. Kein SSH-Schlüssel und keine Secrets nötig: der Server holt neue Fassungen von server/ alle 10 Minuten selbst aus dem Repo. Eingerichtet einmalig über einen Lauf auf dem Valdrakor-Runner.
- Konto in der App: package konto (Konto.kt hält Konto und Familie, Server.kt ohne Zusatzbibliothek). Wiederherstellungscode = Kennung (8) + Passwort (16) aus den Code-Zeichen ohne 0/O/1/I, E-Mail `kennung@geraet.invalid`. Zugangsdaten nur auf dem Handy (in der Android-Sicherung enthalten). Kinder dürfen nichts ändern: `konto.darfSchreiben` beim Termin anlegen (Chat 9) beachten.
- Abgleich: lokale SQLite ohne Zusatzbibliothek (Datenbank.kt), wartende Änderungen im „Ausgang“, nur geänderte Felder werden gesendet (gleichzeitige Änderungen an anderen Feldern bleiben erhalten). Neue Einträge bekommen die id schon auf dem Handy. Holen über `/api/familienzeit/abgleich`, Senden über `/api/batch`. Hintergrund nur per WorkManager, wenn Änderungen warten (kein regelmäßiges Abfragen; das prüft Chat 12 für Benachrichtigungen). Familie verlassen oder entfernt: lokale Daten werden gelöscht. Ganztägige Termine: start_at/end_at = erster/letzter Tag 00:00 UTC. Personenfarbe auf dem Server als Hex der hellen Farbe aus `PersonFarben`.
- Benachrichtigungen (package benachrichtigung): kein Firebase, kein laufender Dienst. Erinnerungen und Morgenübersicht rechnet das Handy selbst (`Erinnerungsplan`, getestet in `ErinnerungsplanTest`), es ist immer nur ein Wecker (AlarmManager) auf den nächsten Zeitpunkt gestellt (`Wecker`, auch nach Neustart/Update/Zeitumstellung). `Termin.erinnerungen` = Minuten vor Beginn; bei ganztägigen bezogen auf 9 Uhr am ersten Tag (0 = am Tag 9 Uhr, 1440 = Vortag 9 Uhr). Hinweise über Änderungen anderer: `NachsehenArbeit` (WorkManager, alle ~30 Min, nur mit Internet und genug Akku; sparsam höchstens stündlich, pause alle 6 Std.), verglichen wird `updated`/`updated_by` vom Server. Pünktlich über USE_EXACT_ALARM (für Kalender-Apps erlaubt): im Play Store (Chat 21) bei „Wecker und Erinnerungen“ als Kalender-App angeben. Termin anlegen (Chat 9) soll `erinnerungen` setzen, Vorschlag 15 Min. bzw. ganztägig am Tag 9 Uhr.
- Einladungen: Link https://familienzeit.valdrakor.duckdns.org/e/CODE (Seite und Vorschau in server/pb_hooks/einladung.pb.js). App Links über /.well-known/assetlinks.json mit dem Fingerabdruck des Upload-Schlüssels (lib.js). Für den Play Store (Chat 21) den Fingerabdruck von Play App Signing dort ergänzen und den Download-Link (HERUNTERLADEN) auf den Store umstellen. Debug-APKs öffnen den Link über den Knopf auf der Seite.
- Barrierefreiheit: Termine/Tage bekommen eine `contentDescription` als ganzen Satz (`terminBeschreibung` in TerminTeile.kt), Innenleben per `clearAndSetSemantics` ausblenden. Personenbilder sind für TalkBack nur Zierde. Enge Stellen mit `BegrenzteSchrift` (ui/theme) statt fester Schriftgröße. Neue antippbare Elemente: Name + mind. 48 dp, prüft der Test `bedienbar`.
- Sicherung: Server verschlüsselt die nächtliche PocketBase-Sicherung (öffentlicher Schlüssel in server/aussensicherung), Workflow „Sicherung“ holt sie ab und hebt sie 30 Tage auf. Privater Schlüssel nur im Secret SICHERUNG_SCHLUESSEL. Zurückspielen mit server/zurueckspielen.sh. Löschseite für Play: /konto-loeschen (in Chat 21 in der Play Console eintragen).
- Play Store: Versionscode = Build-Nummer des Workflows „Build“, Name aus versionName. Jeder Stand auf main kommt nach bestandenem Emulator-Test automatisch in den internen und geschlossenen Test (Workflow „Play“, Kevs Wunsch 14.12.). Versionshinweise in `play/neu/whatsnew-de-DE`. Der erste Upload muss von Hand in der Play Console passieren. Kontakt/Verantwortlicher für die Datenschutzerklärung in server/pb_hooks/lib.js. Workflow „Play“ (werkzeuge/play.py) pflegt Play über die API: Store-Eintrag aus play/eintrag/ (Store-Titel „FamilienZeit: Familienkalender“, App-Name bleibt FamilienZeit), geschlossener Test (alpha), Prüfen. Tester sind E-Mail-Listen in der Play Console (API kann nur Google-Gruppen).
- Bilder: Test `AppBilder` (Robolectric + Roborazzi, braucht Java 21). Neue Bildschirme dort ergänzen. Bilder von main im Zweig `bilder`, von PRs in `bilder-pr-<Nr>`. Maven Central über Google-Spiegel (settings.gradle.kts), weil GitHub Actions sonst oft 429 bekommt.
- Termin bearbeiten (package ui/termin): Regeln ohne Oberfläche in daten/Entwurf.kt (Beginn verschieben nimmt Ende mit, nur dieses Vorkommen = Serie lässt Tag aus + Einzeltermin, ab hier = alte Serie endet am Vortag + neue Serie), Überschneidungen in daten/Ueberschneidung.kt (nur Termine mit Uhrzeit, gleiche Person). Getestet in TerminBearbeitenTest. Formular öffnen über `Auftrag(id, tag, nurDieses)`, Rückmeldung mit Rückgängig über `Meldung`. In der Beispielfamilie werden Personen beim Speichern weggelassen und Beispieltermine sind nicht bearbeitbar.
- Feiertage und Ferien: Feiertage rechnet die App selbst (daten/Feiertage.kt, getestet in FeiertageTest), keine Daten nötig. Schulferien aus der OpenHolidays API (ODbL 1.0, Quelle steht in den Einstellungen): `werkzeuge/ferien.py` macht daraus `server/daten/ferien.json`, die liegt der App bei (assets) und der Server liefert sie unter `/api/familienzeit/ferien` (App fragt höchstens monatlich, 204 wenn nichts neu). Workflow „Ferien“ aktualisiert die Datei am 3. jedes Monats direkt auf main. Bundesland in `families.state`, kommt per Abgleich (`ich.state`). In den Ansichten über `daten.besondereAm(tag)` (Kalenderdaten), gesetzt vom `Feriendienst`.
- Personen: Mitglieder bekommen ihre Person vom Server (Hook auf users, erste freie Farbe aus lib.js FARBEN, Name zieht mit, beim Verlassen bleibt die Person ohne Konto). Personen mit Konto lassen sich in der App nicht löschen. Symbol leer = Buchstabe. Fotos: 512 x 512 JPEG in `fotos/<id>.jpg` (daten/Fotos.kt), auf dem Server geschützt (Abruf mit `/api/files/token`), hochgeladen erst wenn die Person beim Server ist, geholt nur bei neuem Dateinamen. Geburtstage sind keine Termine, sondern entstehen in `Kalenderdaten.am` (Termin.geburtstagVon).
- Papierkorb: Regeln in daten/Papierkorb.kt (30 Tage, Gruppen, Resttage; getestet in PapierkorbTest), Bildschirm ui/papierkorb (`PapierkorbInhalt` ohne Kalender, für die Bilder). Die Frist zählt ab Serverzeit: der Server setzt `deleted_at` selbst und verschiebt es nicht, solange der Termin drin liegt. Endgültig löschen per Zeitplan `familienzeit_aufraeumen` (03:17 UTC), Handys erfahren es über die Löschliste; abgelaufene löscht das Handy still selbst (`papierkorbAufraeumen`, ohne Senden).
- Vorlagen und Sprache: Satz verstehen ohne Server in daten/Sprachsatz.kt (getestet in SprachsatzTest), Vorlagen in daten/Vorlage.kt (`aufTermin` legt sie auf einen Entwurf, Tag bleibt; Vorschläge = Titel mind. 2x im Kalender). Server `templates` mit `start_time` "HH:mm" (ohne Zeitzone). Spracherkennung des Handys (ui/sprache, auf dem Gerät wenn möglich, RECORD_AUDIO nur beim Tippen), keine Aufnahmen gespeichert. Formular vorausfüllen über `Auftrag(satz = …)` oder `Auftrag(vorlageId = …)`. In der Beispielfamilie Vorlagen nur ansehen. Für Chat 21: Mikrofon in der Play-Datensicherheit angeben (keine Audiodaten erhoben oder geteilt).
- Kinderansicht und Countdown: Regeln ohne Oberfläche in daten/Vorfreude.kt (`Countdown.kommende`, `Bildwahl` für Emoji je Termin; getestet in VorfreudeTest). Countdown = Feld `countdown` am Termin (Server `events.countdown`), Geburtstage ab 45 Tagen vorher automatisch. Bildschirm ui/kinder (`KinderInhalt` ohne Kalender, für die Bilder), Ziel `KINDER`. Einstellungen nur fürs Handy (`kinderPerson`, `kinderStart`, `countdownZeigen`, `geburtstagCountdown`). Neue Stichwörter fürs Emoji in `Vorlagen.stichwoerter`.
- Import/Export (daten/Ics.kt, Regel.kt, Uebernahme.kt, HandyKalender.kt; getestet in ImportExportTest): ICS ohne Bibliothek. Eigene Felder X-FAMILIENZEIT-PERSONEN/-BRINGT/-HOLT/-NOTIZ/-GEBURTSTAG machen Export → Import verlustfrei. Fremde Serien: was FamilienZeit kann, bleibt Serie (wöchentlich an mehreren Tagen = eine Serie pro Tag), Rest (z. B. 2. Dienstag, monatlich am 29.–31.) als Einzeltermine für 2 Jahre. Doppelt = gleicher Titel, Tag, Uhrzeit. Kein Server-Feld für fremde UIDs. Viele Termine auf einmal über `kalender.mehrereSpeichern`. READ_CALENDAR nur auf Knopfdruck (im Play Store bei Berechtigungen ggf. erklären).
- Sicherung auf dem Handy (daten/Sicherung.kt, `FamilienZeit.sicherung`): JSON mit Personen, Terminen und Vorlagen im App-Speicher (`files/sicherungen`, damit in der Android-Sicherung), einmal täglich beim Öffnen, 10 Stände. Gleiche Familie: gleiche ids zurück (gelöschte neu anlegen, geänderte zurücksetzen, Neues bleibt). Andere Familie: neue ids, Personen nach Namen. Vor Wiederherstellen und großem Import wird gesichert. Seit 16.12. auch Aufgaben/Haken/Essen/Infos (daten/Listensicherung.kt, getestet): fehlende kommen immer mit neuen ids zurück (gleiche id oder gleicher Inhalt = schon da), Haken zeigen auf die neue Aufgabe, Personen wie bei den Terminen.
- Widgets (package widget, Glance): Inhalt ohne Oberfläche in `WidgetInhalt` (getestet in WidgetInhaltTest), Bilder in WidgetBilder (Listen dort ohne Scrollen, `scrollen = false`). Lesen nur `Kalender.daten`, kein eigener Serveraufruf, kein updatePeriodMillis. Neu gezeichnet über `Widgets` (beobachtet Kalender, Rolle, Darstellung) und `WidgetWecker` (RTC ohne Aufwecken: nächster Beginn/Ende heute, sonst 0:01). Termine ohne Ende zählen 1 Stunde. Plus im Widget öffnet über `MainActivity.NEU` → `Kalender.neuAnlegen`. Vorschau ab Android 15 über `setWidgetPreviews` (einmal pro Version), davor PNG in res/drawable-nodpi.
- Google Kalender (daten/Spiegel.kt, getestet in SpiegelTest): kein Google-Cloud-Projekt, keine Calendar-API (deren Kalender-Berechtigung braucht eine aufwendige OAuth-Prüfung durch Google). Stattdessen schreibt die App per CalendarContract in einen vorhandenen Kalender, den man wählt (eigene Kalender anlegen kann nur Google selbst, darum Tipp mit Link zu calendar.google.com). Nur in eine Richtung, Serien als RRULE, Geburtstage jährlich (29.2. als letzter Februartag). Eigene Einträge tragen CUSTOM_APP_PACKAGE/URI `familienzeit://termin/<id>` (Google Kalender zeigt „In FamilienZeit öffnen“, MainActivity öffnet den Termin), dazu Zuordnung mit Prüfwert in SharedPreferences „spiegel“: nur Geändertes wird geschrieben. Ausschalten oder Kalender wechseln nimmt die Einträge wieder heraus, ohne Familie wird geleert. Keine Erinnerungen in den Einträgen (sonst doppelt). Hintergrund: NachsehenArbeit läuft auch, wenn nur die Spiegelung an ist, und spiegelt danach. WRITE_CALENDAR nur auf Knopfdruck (Chat 21: in Play bei Berechtigungen nennen; Daten bleiben auf dem Gerät, keine neue Angabe in der Datensicherheit nötig).
- Abo-Link: Sammlung `abos` (nur Server), `pb_hooks/abo.pb.js` und `ics.js`. Link `https://familienzeit.valdrakor.duckdns.org/abo/<40 Zeichen>.ics`, gilt nur solange das Konto in der Familie ist (beim Verlassen gelöscht). Vergangenes älter als 1 Jahr bleibt draußen. Sommerzeit rechnet ics.js selbst (Server-JS hat kein Intl), EU-Zonen bekannt, andere als UTC. REFRESH-INTERVAL 2 Std. (sparsam 6, pause 12), ETag/304. Google abonniert Links nur alle 12–24 Std., darum für Google die Spiegelung. Datenschutzerklärung ergänzt.
- Suche (daten/Suche.kt, getestet in SucheTest; Bildschirm ui/suche): ganz ohne Server über `kalender.daten`. Vergleich über `NormalText` (ä/ae → a usw., Rückweg für die Markierung). Serien zeigen das nächste Vorkommen (bis gut 1 Jahr voraus), sonst das letzte. Höchstens 200 vergangene Treffer. Suchtext liegt in App.kt, damit er nach dem Bearbeiten eines Treffers bleibt.
- Tests: Build führt alle Unit-Tests aus (außer AppBilder, eigener Workflow), neue Testklassen nicht in build.yml eintragen. `AbgleichTest` läuft nur mit FZ_TEST_SERVER (Build startet PocketBase aus server/). Server-Adresse der App über `-PserverAdresse` (Standard echter Server), Debug darf http. Workflow „Emulator“ (werkzeuge/emulator.sh, Rundgang in app/src/androidTest, echte Fingertipps per adb in werkzeuge/knoepfe_echt.py) nie gegen den echten Server. Neue Hintergrund-Bibliotheken: R8-Regeln in app/proguard-rules.pro, der Emulator-Lauf prüft die Release-App. Migrationen fortlaufend nummerieren (zuletzt 0006).
- Vibration: `rememberHaptik()` (ui/theme/Haptik.kt) mit tippen/schalter/fertig/deutlich; Schalter über `schalterMit`. Neue Schalter und wichtige Knöpfe damit ausstatten.
- Aussehen (ui/theme): Schrift `Nunito` in Schrift.kt (res/font, nur lateinische Zeichen). Karten über `kartenFarbe()` und `Modifier.weicherSchatten(form)` (Flaechen.kt); hell ist surfaceContainerLow ebenfalls Weiß. Kopfzeile des Kalenders aus `Zeitraum.kopf` (kleine Zeile + Titel). Planer in ui/kalender/Planer.kt (Ansicht `PLANER`, Spalte „Alle“ nur für Termine ohne Person, ab 5 Personen seitlich schieben).
- Einkaufsliste: Server-Sammlung `shopping` (title, amount, category, done, created_by vom Server), im Abgleich Kürzel `s`, Abgehaktes löscht der Server nach 30 Tagen. Regeln ohne Oberfläche in daten/Einkauf.kt (Eingabe zerlegen, Abteilung per Stichwort, Vorschläge; getestet in EinkaufTest), Lesen/Schreiben nur über `Kalender.einkauf…`. Zählt nicht für `Datenbank.istLeer` (Beispielfamilie bleibt). Bildschirm ui/einkauf (`EinkaufInhalt` für die Bilder). Gewohnheiten (daten/Gewohnheiten.kt, GewohnheitenTest): Käufe und gewählte Abteilungen nur auf dem Handy (SharedPreferences „einkauf_gewohnheiten“ pro Familienplatz, bis 400 Tage), eigener Haken zählt sofort für heute, Käufe anderer über `updated` abgehakter Sachen; beim Verlassen der Familie gelöscht. Nicht in der Sicherung.
- Listen (ui/listen, `Liste`-enum, `Hauptrahmen` = untere Leiste): neue Liste = Eintrag im enum + Zweig in App.kt (Ziel KALENDER, Variable `bereich`). Aufgaben: Server `tasks` (persons, due "yyyy-MM-dd", repeat ""/daily/weekdays/weekly, stars) und `task_log` (Haken je Aufgabe/Tag/Person, Kinder dürfen anlegen und eigene löschen, Sterne setzt der Server), Regeln in daten/Aufgaben.kt (AufgabenTest), Abhaken über `kalender.aufgabeAbhaken` (`schreiben(kinderErlaubt = true)`). Essensplan: `meals` (day, slot frueh/mittag/abend, title, ingredients), daten/Essen.kt (EssenTest). Infos: `infos` (title, phone, note, symbol, pinned), daten/Infos.kt (InfosTest), Anrufen nur per ACTION_DIAL (keine Berechtigung). Abend-Hinweis: daten/Vorschau.kt (VorschauTest), Kanal „Für morgen“, fest 18 Uhr, Schalter `einstellungen.abend` (an ab Werk). Wandmodus: ui/wand, Ziel WAND, `wandStart`. Alle neuen Sammlungen zählen nicht für `Datenbank.istLeer`. Migrationen 1700000008–10, nächste ab 1700000011.
- Widgets (widget/, Glance): alle Typen in `Widgets.ALLE` eintragen (Empfänger im Manifest + res/xml). Kalender-Widgets erben `KalenderWidget(ansicht)`, Wahl je Widget in `WidgetWahl` (SharedPreferences „widget_wahl“, Compose-Zustand), Einrichten-Bildschirm `WidgetEinrichten` (APPWIDGET_CONFIGURE, `reconfigurable`). Abhaken im Widget über `ActionCallback` (`EinkaufAbhaken`, `AufgabeAbhaken`) plus `AbgleichArbeit.planen`. Widget öffnet Listen über `MainActivity.LISTE` → `Kalender.oeffneListe`. Vorschaubilder in res/drawable-nodpi kommen aus `WidgetBilder.vorschau` (Zweig bilder-pr-N).
- Einstellungen pro Handy (einstellungen/Einstellungen.kt): Wochenbeginn global über `daten.Woche` (Woche, Planer, Monat, Essensplan, Sterne, Monats-Widget; `Zeitraum.montag` heißt noch so, liefert aber den Wochenbeginn, KW über `Zeitraum.kw`). Serien „alle 2 Wochen“ zählen weiter ab Montag (Regel.kt). Standard-Erinnerung über `Entwurf.vorschlagUhrzeit/-Ganztags`. Schriftgröße über `FamilienZeitTheme(schrift = …)` (fontScale mal Faktor). Ruhezeit = `setSilent` an allen Benachrichtigungen (`einstellungen.istRuhezeit()`, Regel in `daten.Ruhezeit`, getestet in EinstellungenTest). Kinderschutz in `Konto` (eigene Prefs „kinderschutz“, PIN als SHA-256): `darfSchreiben` ist dann false, `darfAbhaken` (Einkauf) bleibt; App.kt fragt vor Einstellungen/Familie per `PinAbfrage`.
- Abstürze: Objekte mit Compose-Zuständen nie erst in snapshotFlow/Oberfläche anlegen (in FamilienZeit.onCreate anlegen; `Snapshot.global` hilft nicht, dann scheitert die Oberfläche). `Absturzprotokoll` (files/fehlerbericht.txt, nur auf dem Handy). Hintergrund-Code über `Absturzprotokoll.sicher("wo") { … }` absichern, eigene Scopes mit `Absturzprotokoll.auffangen`. Absturzberichte aus Play: Workflow „Abstürze“ (werkzeuge/abstuerze.py, startet bei Änderung der Datei oder von Hand).
- Große Bildschirme: `fenster()` in ui/theme/Fenster.kt (SCHMAL < 600 dp ≤ MITTEL < 840 dp ≤ BREIT, ohne Zusatzbibliothek). Seitliche Leiste in `Hauptrahmen`, zweite Spalte in ui/kalender/Seitenspalte.kt (`TerminDetailsInhalt` teilt sich Blatt und Spalte), schmale Bildschirme per `MittigBegrenzt` (App.kt `Rahmen`). Bilder: `TabletBilder` (t_*.png), Emulator-Job „Tablet quer und hochkant“ (werkzeuge/tablet_echt.py, Bilder im Zweig tablet-pr-<Nr>).
- Mehrere Familien (konto/Familien.kt): Server unverändert, jede weitere Familie hat ein eigenes Gerätekonto auf „Platz“ 1–4, Zugang per HMAC-SHA256 aus dem Hauptpasswort abgeleitet (konto/Ableitung.kt = server/pb_hooks/lib.js `weitererZugang`, AbleitungTest prüft Gleichheit). Platz 0 = bisheriges Konto, Dateien unverändert; weitere Plätze mit Zusatz `_<nr>` (Datenbank, Einstellungen konto/kalender/fotos/spiegel, Ordner fotos/sicherungen, `Familien.name`). `FamilienZeit.konto/kalender` = angezeigte Familie, `weitere` = Kalender der anderen (nur Hintergrund: Abgleich in NachsehenArbeit/AbgleichArbeit, Erinnerungen und Hinweise in Benachrichtigungen). Wechsel = `Familien.wechseln` (merkt Platz, startet App neu; vorher `Wechsel.starten` für den Übergang). Benachrichtigungen tragen `MainActivity.PLATZ`, Spiegel-URIs weiterer Familien `familienzeit://termin/f<nr>/<id>`. Wiederherstellen sucht weitere Plätze mit Pausen (Server bremst Anmeldungen 2 in 3 s). Neue Daten pro Familie: in `Familien.PREF_NAMEN`/`ORDNER` eintragen.
- Sparsamkeit: Token in den Konto-Einstellungen (`Token.gueltig`: mind. 1 Tag Rest), bei 401 neu anmelden. Server.kt ohne `disconnect()` (Verbindung bleibt offen).
- Gemeinsame Ansicht: `daten/Gemeinsam.kt` mischt nur für KalenderBildschirm (`fremde`), fremde Termine haben `Termin.familie` (Platz) und eine Pseudo-Person `familie-<platz>`. Alles andere (Erinnerungen, Spiegel, Sicherung, Suche, Widgets, Export) bleibt bei `kalender.daten`. Schalter `einstellungen.familienZusammen`. Bearbeiten fremder Termine sperrt TerminDetailsInhalt.
- Umzug (daten/Umzug.kt Anleitungen je App, daten/Textliste.kt Listen aus Text, daten/KalenderLink.kt Link abholen; getestet in TextlisteTest; Bildschirm ui/daten/UmzugBildschirm.kt, Ziel UMZUG, Stand in `UmzugStand`, Bilder UmzugBilder u*.png): Kalender-Link holt das Handy direkt (nicht über unseren Server), webcal/http → https, höchstens 8 MB, dann normaler Import mit Vorschau (`ImportQuelle.Link`/`Text`). Kein dauerhaftes Abo (steht unter Später). Geteilter Text: Kalendertext/-Link → Import, sonst Assistent mit Wahl Einkauf/Aufgaben. Eigene Teilen-Auswahlen schließen FamilienZeit aus. Recherche 16.12.: FamilyWall und Cozi haben nur iCal-Links für Termine, keinen dokumentierten Export für Listen; TimeTree keinen Export; inoffizielle Wege (Logins mit fremden Konten, Datenauskunft) bewusst nicht gebaut.
