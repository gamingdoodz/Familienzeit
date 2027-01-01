# FamilienZeit

Ein übersichtlicher, kostenloser Familienkalender für Android.

Diese Seite ist die Anleitung für den Betrieb: was von allein läuft, was bei Problemen zu tun ist und wie später jemand weitermachen kann. Alles hier geht mit dem Handy im Browser.

## Was von allein läuft

| Was | Wann |
|---|---|
| App und Abgleich in der Familie | immer |
| Sicherung aller Daten, auch an einem zweiten Ort | täglich |
| Prüfung, ob der Server erreichbar ist | täglich |
| Sicherheitsupdates des Servers | täglich |
| Sicherheitsprüfung des Servers | täglich, Ergebnis montags |
| Suche nach bekannten Lücken in den Bausteinen der App | dienstags |
| Neue Versionen der Datenbank, mit Test und Rückweg | mittwochs |
| Prüfung der Lizenzen freier Quellen | montags |
| Rechtsprüfung: Google-Regeln, Gesetze, Fristen, eigene Seiten | am 1. des Monats |
| Schulferien | am 3. des Monats |
| Müllkalender-Orte | am 5. des Monats |
| Rezepte | alle drei Monate |
| Neue App-Version zu den Testern in Google Play | nach jeder Änderung an der App, wenn alle Tests bestehen |

Die genaue Uhrzeit schwankt, manchmal um einige Stunden. Das ist normal.

GitHub schaltet Zeitpläne ab, wenn in einem öffentlichen Repository 60 Tage nichts passiert. Dagegen speichert die Prüfung „Sicherheit“ nach 25 ruhigen Tagen von selbst eine kleine Datei. Steht im [Bereich „Actions“](../../actions) bei einer Aufgabe trotzdem, dass sie abgeschaltet ist, tippe dort auf „Enable workflow“.

## Wenn eine E-Mail von GitHub kommt

**„Run failed“** heißt: Eine dieser Aufgaben hat nicht geklappt.
1. Einmal ist meist harmlos, zum Beispiel wenn eine Internetseite kurz weg war. Warte auf den nächsten Lauf.
2. Kommt dieselbe Meldung mehrmals hintereinander, öffne den Link in der E-Mail und tippe auf den Punkt mit dem roten Kreuz. Dort steht der Grund.
3. Noch einmal starten: im [Bereich „Actions“](../../actions) links die Aufgabe wählen, dann „Run workflow“.

| Name in der E-Mail | Was dahintersteckt | Wie eilig |
|---|---|---|
| Server | App-Server nicht erreichbar oder Platz knapp | sofort nachsehen |
| Sicherung | die tägliche Sicherung fehlt | in den nächsten Tagen |
| Sicherheit | am Server ist etwas offen, der Grund steht im Protokoll | in den nächsten Tagen |
| Lücken | ein Baustein der App hat eine bekannte Schwachstelle, im Protokoll steht, welche Version hilft | in den nächsten Wochen, am besten mit jemandem mit Technikwissen |
| Lieferung | neue Dateien sind nicht auf dem Server angekommen | kann warten |
| Freigabe | der Server weiß nicht, welche Version im Play Store freigegeben ist. Der Hinweis auf neue Versionen kommt dann später | kann warten |
| PocketBase | neue Version der Datenbank hat den Test nicht bestanden, die alte läuft weiter | kann warten |
| Ferien, Müllkalender-Orte, Rezepte | Daten konnten nicht erneuert werden, die alten gelten weiter | kann warten |

**Ein neues „Issue“** ist eine Meldung in normaler Sprache, zum Beispiel von der Rechtsprüfung oder der Lizenz-Wache. Darin steht, was du tun kannst. Wenn du fertig bist, tippe unten auf „Close issue“. Alle Meldungen: [Issues](../../issues).

Das letzte Ergebnis der Rechtsprüfung steht immer [hier](../../tree/rechtspruefung).

## Wenn die App keine Verbindung hat

1. [Diese Seite](https://familienzeit-app.duckdns.org/api/health) öffnen. Steht dort „API is healthy“, läuft der Server und es liegt am Handy oder am Internet.
2. Öffnet sich nichts: eine Stunde warten und noch einmal probieren. Der Kalender auf den Handys geht solange weiter, Änderungen werden später abgeglichen.
3. Hilft das nicht: bei [Oracle Cloud](https://cloud.oracle.com) anmelden, Menü → Compute → Instances → den Server öffnen → „Reboot“. Dort laufen auch andere Projekte, die dann ein paar Minuten weg sind.
4. Hat der Server dort eine neue IP-Adresse, muss sie bei [DuckDNS](https://www.duckdns.org) eingetragen werden.

## Wenn der Server ganz weg ist

Das ist unwahrscheinlich, zum Beispiel wenn Oracle ihn löscht. Die Kalender auf den Handys bleiben erhalten.

1. App nicht deinstallieren und in der App nichts löschen oder abmelden. Die Kopie auf den Handys ist wertvoll.
2. Schnell handeln: Die Sicherungen bei GitHub werden nach 30 Tagen gelöscht. Öffne die Aufgabe [„Sicherung“](../../actions/workflows/sicherung.yml), den letzten grünen Lauf, und lade unten bei „Artifacts“ die Datei herunter. Sie ist verschlüsselt. Geht GitHub nicht, nimm deine eigene Notfall-Kopie (nächster Abschnitt).
3. Für den Neuaufbau brauchst du jemanden mit Technikwissen. Die Schritte stehen in [server/README.md](server/README.md) unter „Server verloren“.

## Deine Notfall-Kopie

Server und Sicherungen hängen an deinen Konten bei Oracle und GitHub. Mit einer eigenen Kopie geht es auch weiter, wenn GitHub einmal wegfällt. Sie besteht aus zwei Dateien:

- **Der Schlüssel** (`familienzeit-schluessel.txt`). Den holst du nur einmal, auf der Seite [Notfall-Kopie](https://familienzeit-app.duckdns.org/web/notfall.html). Dort stehen die Schritte, sie gehen am Handy. Er ist so geheim wie ein Passwort: niemandem schicken, nicht ins Repository legen.
- **Eine Sicherung.** Aufgabe [„Sicherung“](../../actions/workflows/sicherung.yml) öffnen, den obersten grünen Lauf, unten bei „Artifacts“ die Datei `sicherung-…` herunterladen. Darin liegen auch der Programmcode und eine Anleitung.

Bewahre beide nicht nur auf dem Handy auf, und nicht am selben Ort. Ob sie zusammenpassen, prüft Teil 2 derselben Seite.

**Alle drei Monate** eine neue Sicherung herunterladen und die alte löschen. Länger als sechs Monate darf keine liegen bleiben, das steht so in der Datenschutzerklärung. Der Schlüssel bleibt derselbe.

**Ohne GitHub öffnen:** ZIP entpacken, `LIESMICH.txt` lesen. Darin steht der Befehl zum Öffnen und wie der Server neu aufgebaut wird. Dafür brauchst du jemanden mit Technikwissen und einen Computer.

## Wer was macht

Auf dem Server laufen mehrere Projekte. Dieses hier kümmert sich nur um FamilienZeit und seine Datenbank. Um das, was alle gemeinsam nutzen, kümmert sich das Projekt Valdrakor: das Betriebssystem, den Webserver und den Schalter zum Anhalten einzelner Apps.

Braucht ein Update einen Neustart, startet Valdrakor den Server von selbst neu: nachts, frühestens nach zwei Tagen und nur, wenn niemand spielt. Alles auf dem Server ist dann ein paar Minuten weg und kommt von selbst wieder. Passiert das über 30 Tage nicht, meldet es die Prüfung „Sicherheit“. Dann hilft ein Neustart von Hand bei Oracle, siehe oben unter „Wenn die App keine Verbindung hat“, Schritt 3.

Den Zugang zum Server findest du in deinem Oracle-Konto und im Repository Valdrakor. Einzelheiten stehen hier absichtlich nicht, weil diese Seite öffentlich ist.

## Diese Zugänge brauchst du dauerhaft

- **GitHub:** hier liegt der Code, von hier laufen alle Prüfungen und Sicherungen
- **Google Play Console:** die App im Play Store
- **Oracle Cloud:** der Server
- **DuckDNS:** die Internet-Adresse

Lies E-Mails von diesen Anbietern. Sie kündigen dort Fristen und Änderungen an. Google kann lange ungenutzte Entwicklerkonten nach einer Warnung schließen, melde dich deshalb ab und zu in der Play Console an. Halte bei allen die E-Mail-Adresse und die Zwei-Faktor-Anmeldung aktuell.

## Was nicht von allein geht

- **Neue Funktionen und Fehler in der App.** Dafür braucht es jemanden, der programmieren kann.
- **Die jährliche Anpassung an neues Android.** Nach dem bisherigen Rhythmus von Google heißt das:
  - Die App ist an Android 17 angepasst. Das reicht für neue Versionen voraussichtlich bis 31. August 2028.
  - Ab 31. August 2029 finden Leute mit neueren Handys die App ohne weitere Anpassung nicht mehr im Play Store. Wer sie schon hat, kann sie weiter nutzen.
  - Die Rechtsprüfung erinnert vier Monate und einen Monat vorher.
- **Angaben in der Play Console.** Manche verlangt Google nur einmal, zum Beispiel ob du Händler bist (erledigt, steht auf „Kein Händler“) oder Bilder für aufklappbare Handys (ab April 2027, fertig in [play/eintrag/bilder/faltbar](play/eintrag/bilder/faltbar)).
- **Zwei neue Google-Regeln im Jahr 2027:**
  - Apps ohne Play Store: Handys mit Google-Diensten installieren nach und nach nur noch Apps, die bei Google angemeldet sind. Für die App aus dem Play Store meldet Google das meist selbst an. Die Datei (APK) hat einen anderen Schlüssel (Fingerabdruck beginnt mit 51:CD:51:32), der dort extra dazugehört: Play Console, Seite „Identitätsbestätigung für Android-Entwickler“, FamilienZeit, „Schlüssel hinzufügen“. Will Google einen Nachweis, baut ihn der Workflow „Schlüsselnachweis“. Ohne Google-Dienste (zum Beispiel Jolla) ändert sich nichts.
  - Ab April 2027 sollen Apps mit Anmeldung nach einem Handywechsel von selbst angemeldet sein, mit einer Schnittstelle von Google. FamilienZeit hat keine Anmeldung, nur ein unsichtbares Gerätekonto. Ob Google sie trotzdem dazu zählt, ist offen. Falls ja, kommt eine Nachricht in der Play Console.
- **Ein neues Betriebssystem für den Server.** Das jetzige bekommt bis 2029 Sicherheitsupdates, die Prüfung „Sicherheit“ meldet sich vorher.
- **Die Freigabe für alle im Play Store.** Die App ist im geschlossenen Test. Google verlangt für die Freigabe 12 Tester, die 14 Tage am Stück dabei sind.

## Wenn später jemand weitermacht

1. In den [Einstellungen des Repositorys](../../settings/access) unter „Collaborators“ den GitHub-Namen eintragen.
2. Zuerst lesen: [KONTEXT.md](KONTEXT.md) (App, Entscheidungen, Aufbau) und [server/README.md](server/README.md) (Server).
3. Ein Computer ist nicht nötig. Jede Änderung wird hier gebaut und getestet. Was auf `main` landet und alle Tests besteht, kommt von selbst zu den Testern in Google Play und auf den Server. Ist der Test „Emulator“ rot, wird nichts in Google Play hochgeladen.
4. Die Schlüssel liegen in den [Einstellungen unter „Secrets“](../../settings/secrets/actions). Man kann sie dort nur ersetzen, nicht ansehen. **Nie löschen oder neu erzeugen:** sonst lassen sich alte Sicherungen nicht mehr öffnen und die App ohne Play Store nicht mehr aktualisieren.
