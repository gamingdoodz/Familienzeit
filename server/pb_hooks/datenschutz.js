// Datenschutzerklärung als Webseite (Link für Google Play und aus der App).
// Wird mit require geladen, ist selbst kein Hook. Bei neuen Funktionen hier ergänzen und "Stand" anpassen.

module.exports = function datenschutzSeite(lib, anbieter) {
  const mail = lib.esc ? lib.esc(lib.KONTAKT) : lib.KONTAKT
  return `<!doctype html>
<html lang="de"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="robots" content="noindex,nofollow">
<meta name="theme-color" content="#1F6B5E">
<meta name="description" content="Datenschutzerklärung der App FamilienZeit: welche Daten wofür gespeichert werden und wie du sie löschst.">
<title>Datenschutzerklärung · FamilienZeit</title>
<style>
${lib.STIL}
.karte{text-align:left}
h1{font-size:28px;text-align:center}
h2{font-size:19px;margin:26px 0 8px}
p,li{font-size:16px;line-height:1.55;color:var(--leise)}
p{margin:8px 0}
ul{margin:0;padding-left:22px}
li{margin:4px 0}
b{color:var(--text)}
a{color:var(--prim)}
.kurz{background:var(--hg);border-radius:18px;padding:14px 16px;margin:14px 0}
.kurz p{margin:0;color:var(--text)}
.stand{text-align:center;font-size:14px}
</style></head>
<body><div class="hof"></div><main>
<div class="karte">
<h1>Datenschutzerklärung</h1>
<p class="stand">FamilienZeit · Stand: Januar 2027</p>

<div class="kurz"><p><b>Kurz gesagt:</b> FamilienZeit speichert nur, was du für euren Familienkalender einträgst, und zeigt es nur deiner Familie. Termine, Listen, Infos und Fotos sind <b>Ende-zu-Ende-verschlüsselt</b>: Lesen können sie nur die Handys eurer Familie und die Bildschirme, die ihr selbst verbindet, nicht wir und nicht der Server. Keine Anmeldung, keine Werbung, kein Tracking, keine Weitergabe an Dritte.</p></div>

<h2>Verantwortlich</h2>
<p>${anbieter ? `${lib.esc(anbieter)} (Entwickler „gamingdoodz“)` : "gamingdoodz"}<br>E-Mail: <a href="mailto:${mail}">${mail}</a></p>

<h2>Konto ohne Anmeldung</h2>
<p>Beim ersten Start legt die App ein Konto für dein Handy an: eine zufällige Kennung und ein zufälliges Passwort. Beides zusammen ist dein <b>Wiederherstellungscode</b>. Du gibst keine E-Mail-Adresse und keine Telefonnummer an. Gespeichert wird außerdem der Name, den du in der App eingibst. Der Server bekommt nicht den Code selbst, sondern nur ein daraus abgeleitetes Passwort, und auch davon nur einen nicht umkehrbaren Prüfwert. Auch wenn du den Code erneuerst, bekommt der Server nur die abgeleiteten Passwörter. Auch auf der Löschseite rechnet dein Browser die abgeleiteten Passwörter selbst aus. Nur bei sehr alten Konten, die noch nicht umgestellt sind, wird der Code dort einmal zur Prüfung geschickt und nicht gespeichert.</p>
<p>Jedes Handy, das du mit deinem Konto verbindest, bekommt einen eigenen Zugang. Unter <b>Einstellungen → Konto und Geräte → Meine Geräte</b> siehst du deine Handys (Gerätename und wann es zuletzt da war) und kannst ein verlorenes Handy abmelden.</p>

<h2>Ende-zu-Ende-Verschlüsselung</h2>
<p>Jede Familie hat einen eigenen Schlüssel. Er entsteht auf einem Handy der Familie und verlässt die Handys nie im Klartext. Neue Mitglieder und neue Handys bekommen ihn verschlüsselt von einem Handy der Familie (für jedes Handy einzeln eingepackt). Zusätzlich liegt eine Kopie auf dem Server, die nur mit deinem Wiederherstellungscode zu öffnen ist, damit du auf einem neuen Handy weitermachen kannst. Verlässt jemand die Familie (entfernt, gesperrt, selbst gegangen oder Konto gelöscht), erzeugt das nächste Handy der Familie automatisch einen neuen Schlüssel und verschlüsselt alles damit neu: Mit dem alten Schlüssel lässt sich danach nichts mehr lesen. Verschlüsselt wird mit AES-256-GCM, weitergegeben mit Schlüsselaustausch über elliptische Kurven (ECDH P-256).</p>
<p><b>Verschlüsselt</b> (für uns und den Server nicht lesbar): Titel, Zeiten, Wiederholungen, Erinnerungen, Orte und Notizen von Terminen, Titel, Orte, Notizen und Symbole von Vorlagen, Namen, Symbole, Geburtstage und Fotos von Personen, die Einkaufsliste, Titel von Aufgaben, Gerichte und Zutaten im Essensplan, alle wichtigen Infos, die Zettel der Pinnwand, Fragen und Antworten bei „Wer kommt?“ und Abstimmungen.</p>
<p><b>Ebenfalls verschlüsselt</b>, sobald alle in der Familie die neueste App haben (startet von selbst, etwa zwei Tage später): welche Personen zu Terminen, Vorlagen und Aufgaben gehören, wer bringt und abholt, wer etwas eingetragen oder zuletzt geändert hat, bei Aufgaben Fälligkeit, Wiederholung und wer sie an welchem Tag erledigt hat, beim Essensplan Tag und Mahlzeit, bis wann ein Zettel an der Pinnwand hängt, bei Vorlagen Uhrzeit, Dauer, Wiederholung und Erinnerung. Bis dahin sind diese Angaben für den Server lesbar. In der App steht unter Einstellungen → Sicherheit und Datenschutz (in älteren Versionen unter Einstellungen → Familie), wie weit eure Familie ist.</p>
<p><b>Lesbar</b> bleibt, was der Server für seine Arbeit braucht: Name der Familie und die Namen, die ihr euch in der App gebt (für die Einladung „… lädt dich ein“ und die Löschseite), Rollen, wer beitreten möchte oder gesperrt ist, Bundesland, wie lange ihr vergangene Termine behaltet, Personenfarben, welche Person im Kalender zu welchem Konto gehört, die Namen eurer Geräte und wann sie zuletzt da waren, wer einen Termin sehen darf, wenn ihr das einschränkt (dann auch, wer ihn eingeschränkt hat), Sterne, ob etwas abgehakt oder im Papierkorb ist (auch, ob ein Termin automatisch aufgeräumt oder bewusst behalten wurde), welches Kind eine Aufgabe abgehakt hat (damit es nur eigene Haken setzen kann), zu welchem Termin es eine Abstimmung gibt, wer aus der Familie dort geantwortet hat (nicht, was; bei anonymen Abstimmungen nur, wer schon abgestimmt hat, getrennt von den Stimmen), wie viele Gäste geantwortet haben, die Reihenfolge in Listen und wann etwas geändert wurde.</p>
<p><b>Wo wird ver- und entschlüsselt?</b> Immer auf euren Geräten: auf dem Handy in der App, und in einem verbundenen Browser auf der Seite selbst. Der Server speichert nur das Verschlüsselte und gibt es weiter. Die einzige Stelle, an der er etwas kurz aufschließt, ist ein Abo-Link, während ein Kalender ihn abruft (siehe unten).</p>
<p><b>Ehrlich gesagt:</b> Vollständig unangreifbar ist kein System. Wer an gespeicherte Daten oder Sicherungen kommt, findet nur Verschlüsseltes und die Angaben unter „Lesbar“. Nicht schützen kann die Verschlüsselung vor jemandem, der ein entsperrtes Handy in der Hand hat, oder wenn jemand den Programmcode von App, Webseite oder Server unbemerkt austauscht. Kommt jemand neu in eure Familie, meldet das die App.</p>
<p><b>Termin auch in einer anderen Gruppe zeigen:</b> Bist du in mehreren Familien, kannst du einen einzelnen Termin auch in einer anderen zeigen. Dort liegt dann eine Kopie mit Titel, Zeiten, Wiederholung, Ort, Notiz und Erinnerungen, verschlüsselt mit dem Schlüssel dieser Familie. Woher der Termin kommt, steht dort nicht. Nimmst du ihn zurück oder löschst ihn, kommt die Kopie in den Papierkorb und ist nach 30 Tagen weg.</p>
<p>Wichtig: Wir können verschlüsselte Daten nicht wiederherstellen. Solange noch ein Handy der Familie den Schlüssel hat oder jemand seinen Wiederherstellungscode kennt, ist nichts verloren.</p>

<h2>Was auf dem Server gespeichert wird</h2>
<p>Damit alle in der Familie denselben Kalender sehen, liegen diese Angaben auf dem FamilienZeit-Server:</p>
<ul>
<li><b>Familie:</b> Name der Familie, Mitglieder und ihre Rolle (Ersteller, Erwachsener, Kind), wer gerade gesperrt ist und seit wann, wer nach einer Einladung auf die Bestätigung wartet (höchstens 7 Tage), gewähltes Bundesland, wie lange ihr vergangene Termine behaltet.</li>
<li><b>Personen im Kalender:</b> Name, Farbe, Symbol oder Foto, auf Wunsch Geburtstag. Das gilt auch für Personen ohne Handy, zum Beispiel kleine Kinder. Diese legt ein Elternteil an.</li>
<li><b>Termine:</b> Titel, Zeit, Wiederholung, beteiligte Personen, wer bringt und abholt, Ort, Notiz, Erinnerungen, wer ihn zuletzt geändert hat.</li>
<li><b>Vorlagen:</b> dieselben Angaben wie bei Terminen, nur ohne Datum, dazu ein Symbol.</li>
<li><b>Einkaufsliste:</b> was eingetragen ist, Menge, ob es abgehakt ist und wer es eingetragen hat. Abgehaktes wird nach 30 Tagen gelöscht.</li>
<li><b>Aufgaben:</b> Titel, für wen, Tag, Wiederholung, Sterne, wer sie wann erledigt hat und wer sie eingetragen hat. Erledigt-Einträge werden nach gut einem Jahr gelöscht.</li>
<li><b>Essensplan:</b> Tag, Mahlzeit, Gericht und Zutaten, wer es eingetragen hat. Nach gut einem Jahr gelöscht.</li>
<li><b>Wichtige Infos:</b> was ihr dort eintragt, zum Beispiel Kinderarzt mit Telefonnummer, Notizen oder Fristen wie der TÜV-Termin, und wer es eingetragen hat.</li>
<li><b>Pinnwand:</b> der Text eines Zettels, bis wann er hängt und wer ihn geschrieben hat. Ein Zettel hängt höchstens zwei Wochen, danach löscht ihn das nächste Handy der Familie, spätestens der Server nach 30 Tagen.</li>
<li><b>„Wer kommt?“ und Abstimmungen:</b> Frage, mögliche Antworten, Titel, Zeit und Ort des Termins, dazu die Antworten mit Name und auf Wunsch einer Nachricht. Alles davon verschlüsselt. Bei anonymen Abstimmungen wird die Stimme ohne Namen, Konto und Uhrzeit gespeichert, das Ergebnis gibt es ab 3 Stimmen. Bei wenigen Stimmen lässt es sich trotzdem erraten. Verschickt ihr den Link, können auch Gäste ohne App antworten.</li>
<li><b>Einladungen:</b> Einladungscodes gelten einmal und höchstens 48 Stunden.</li>
</ul>
<p>Was davon verschlüsselt ist, steht oben unter „Ende-zu-Ende-Verschlüsselung“. Zweck ist allein die Funktion des Kalenders (Art. 6 Abs. 1 lit. b DSGVO). Nur Mitglieder deiner Familie können diese Daten sehen. Kinder können sie nur ansehen, nicht ändern.</p>

<h2>Antworten als Gast</h2>
<p>Hast du einen Link zu „Wer kommt?“ oder einer Abstimmung bekommen, öffnet dein Browser die Frage und verschlüsselt deine Antwort (Name, Antwort, Zahl der Personen, Nachricht; bei anonymen Abstimmungen nur die Antwort), bevor er sie schickt. Der Schlüssel steht im Link hinter dem Zeichen # und wird nicht an den Server übertragen. Lesen kann deine Antwort die Familie, die dich gefragt hat, und wenn sie das so eingestellt hat, auch die anderen Gäste. Das steht dann auf der Seite. Dein Browser merkt sich deine Antwort und eine zufällige Kennung, damit nur du sie ändern oder löschen kannst. Es gibt keine Cookies und keine Statistik. Der Server löscht alles einige Wochen nach dem Termin, bei Abstimmungen ohne Termin einige Wochen nach dem Enddatum, ohne Enddatum nach etwa sieben Monaten. Zweck ist allein die Antwort auf die Frage (Art. 6 Abs. 1 lit. f DSGVO: Interesse der Familie, die Antworten zu sammeln).</p>

<h2>Wo der Server steht</h2>
<p>Der Server ist ein eigener Server bei Oracle Cloud im Rechenzentrum <b>Frankfurt am Main</b>. Oracle stellt nur die Technik bereit und verarbeitet die Daten in unserem Auftrag. Alle Verbindungen sind verschlüsselt (HTTPS). Der Server speichert <b>keine Zugriffsprotokolle mit IP-Adressen</b>, nur technische Fehlermeldungen. Zum Schutz vor Überlastung zählt er die Anfragen pro IP-Adresse, nur im Arbeitsspeicher und höchstens bis zum nächsten Tag.</p>

<h2>Auf deinem Handy</h2>
<p>Die App speichert eine Kopie eures Kalenders auf dem Handy, damit sie auch offline funktioniert. Sie fragt Android, ob gerade Internet da ist, um nach einem Funkloch gleich abzugleichen. Das bleibt auf dem Handy. Deine Zugangsdaten und der Familienschlüssel bleiben auf dem Handy. Hast du die Android-Sicherung eingeschaltet, sind sie darin enthalten, damit du nach einem Handywechsel weitermachen kannst. Ab Android 9 geschieht das nur, wenn die Sicherung schon auf dem Handy verschlüsselt wird (dafür braucht es eine Bildschirmsperre). Auf Android 8 lässt sich das nicht prüfen, dort kommt die App nicht in die Android-Sicherung. Dann kommst du mit deinem Wiederherstellungscode wieder hinein (für die Sicherung gelten die Bedingungen deines Sicherungsanbieters, meist Google).</p>

<h2>Benachrichtigungen</h2>
<p>Erinnerungen und die Morgenübersicht berechnet das Handy selbst. Hinweise auf neue oder geänderte Termine holt sich die App ab und zu direkt von unserem Server. Es wird kein fremder Benachrichtigungsdienst verwendet.</p>

<h2>Fotos</h2>
<p>Wählst du für eine Person ein Foto aus der Galerie oder machst eins mit der Kamera, wird es auf dem Handy zugeschnitten, verkleinert, verschlüsselt und dann auf den Server geladen. Es ist nur für deine Familie abrufbar und nur auf ihren Handys zu sehen. Für die Galerie nutzt die App die Auswahl von Android, für Fotos die Kamera-App deines Handys. Android fragt dafür einmal nach der Kamera-Erlaubnis.</p>

<h2>Termin per Sprache</h2>
<p>Tippst du auf das Mikrofon, hört die App erst dann zu, und nur bis du fertig gesprochen hast. Dafür fragt Android einmal nach der Erlaubnis für das Mikrofon. Die Sprache wandelt die Spracherkennung deines Handys in Text um, wenn möglich direkt auf dem Gerät. Je nach Handy kann das ein Dienst des Herstellers sein (meist Google), dafür gilt dessen Datenschutzerklärung. FamilienZeit speichert keine Aufnahmen und schickt keine Sprache an unseren Server. Den erkannten Satz versteht die App selbst auf dem Handy, erst den fertigen Termin speicherst du wie jeden anderen.</p>
<p>Hat dein Handy keine eigene Spracherkennung (zum Beispiel ohne Google-Dienste), kannst du ein <b>Sprachpaket</b> laden. Es wird einmal von unserem Server heruntergeladen. Danach erkennt das Handy die Sprache ganz ohne Internet.</p>

<h2>QR-Code scannen</h2>
<p>Zum Beitreten oder zum Verbinden eines Bildschirms kannst du einen QR-Code scannen. Die App liest den Code mit ihrem eigenen Scanner, ohne Dienste von Google oder anderen, und fragt dafür einmal nach der Kamera-Erlaubnis. Das Kamerabild wird nur auf dem Handy ausgewertet, nicht gespeichert und nicht verschickt.</p>

<h2>Termine vom Foto</h2>
<p>Fotografierst du eine Terminkarte, einen Brief oder einen Kalender (oder wählst ein Bild aus der Galerie), liest die App den Text direkt auf deinem Handy, mit einer freien Texterkennung (PaddleOCR) ohne Dienste von Google oder anderen. Deren Modelle lädt die App beim ersten Foto einmal auf deinen Wunsch von unserem Server. Danach liest dein Handy Fotos ohne Internet. Das Foto und der Text verlassen dein Handy nicht und werden nicht gespeichert. Erst die Termine, die du in der Vorschau speicherst, landen wie jeder andere Termin in eurem Kalender. Die Kamera-App deines Handys macht das Foto (Android fragt dafür einmal nach der Kamera-Erlaubnis).</p>

<h2>Geburtstage aus den Kontakten</h2>
<p>Nur wenn du es antippst: Du kannst Geburtstage aus deinen Kontakten übernehmen. FamilienZeit hat dabei <b>keinen Zugriff auf dein Adressbuch</b> und fragt auch nicht danach. Ab Android 17 zeigt dir Android selbst eine Auswahl, und die App bekommt einmalig nur Name und Geburtstag der Kontakte, die du dort antippst. Auf älteren Handys teilst du die Kontakte aus deiner Kontakte-App mit FamilienZeit oder wählst eine Kontaktdatei aus. Darin können auch Telefonnummern und Adressen stehen, die App liest nur Name und Geburtstag und merkt sich den Rest nicht. Gelesen wird nur auf deinem Handy. Erst die Geburtstage, die du in der Vorschau übernimmst, stehen wie andere Termine verschlüsselt in eurem Kalender.</p>

<h2>Geburtstage aus dem Stammbaum</h2>
<p>Nur wenn du es antippst: Du kannst eine Stammbaum-Datei auswählen, zum Beispiel aus MyHeritage oder Ancestry. Darin stehen oft viele Menschen mit Lebensdaten und Verwandtschaft. Die App liest die Datei nur auf deinem Handy, nimmt daraus nur Namen, Geburtstage und ob jemand verstorben ist, und merkt sich den Rest nicht. Die Datei wird nicht hochgeladen. Erst die Geburtstage, die du in der Vorschau übernimmst, stehen wie andere Termine verschlüsselt in eurem Kalender. Trage Geburtstage anderer nur für eure Familie ein und lösche sie, wenn jemand das möchte.</p>

<h2>Müllkalender</h2>
<p>Richtest du den Müllkalender ein, fragt dein Handy direkt beim Abfallbetrieb eurer Gemeinde nach den Abholterminen (zum Beispiel über die Abfall-Dienste AWIDO, AbfallNavi oder MyMuell, die viele Landkreise nutzen) oder holt den Kalender-Link ab, den du eingefügt hast. Dabei erfährt der Betrieb wie bei jedem Website-Aufruf die IP-Adresse deines Handys und den gewählten Ort und die Straße, aber nicht wer du bist. Über unseren Server läuft das nicht. Die Adresse merkt sich nur dein Handy, damit es jedes Jahr die neuen Termine holen kann. Die Abholtermine selbst stehen wie andere Termine verschlüsselt in eurem Kalender.</p>

<h2>Web-Oberfläche und Wandbildschirm</h2>
<p>Unter /web kannst du FamilienZeit im Browser öffnen, zum Beispiel am PC oder an einem Bildschirm an der Wand. Der Browser wird mit einem Handy der Familie verbunden (QR-Code oder Code, nur Erwachsene). Dabei bekommt er ein eigenes, zufälliges Gerätekonto, das in der App unter Einstellungen → Familie steht und dort jederzeit getrennt werden kann. Lesbar auf dem Server sind nur der Name, den ihr dem Bildschirm gebt, und ob er nur ansehen darf. <b>Eure Daten bleiben auch dabei verschlüsselt:</b> Der Server schickt dem Browser nur Verschlüsseltes, lesbar wird es erst dort. Den Familienschlüssel bekommt der Browser verschlüsselt vom Handy; er liegt nur in diesem Browser (nicht auslesbar gespeichert). Eure Daten hält die Seite nur im Arbeitsspeicher, im Browser bleiben nur der Zugang, der Schlüssel und die Einstellungen der Seite. Erinnerungen im Browser kommen nur, solange die Seite offen ist und du sie erlaubst. Nach dem Trennen bekommt die Familie automatisch einen neuen Schlüssel.</p>

<h2>Schulferien und Feiertage</h2>
<p>Feiertage berechnet die App selbst. Die Schulferien liefert unser Server (Daten von OpenHolidays, Lizenz ODbL). Dabei wird nichts über dich übertragen.</p>

<h2>Google Kalender und Abo-Link</h2>
<p>Nur wenn du es in den Einstellungen einschaltest: Die App trägt eure Termine in einen Kalender auf deinem Handy ein, den du auswählst, meist einen Google Kalender. Dafür fragt Android nach der Erlaubnis für deine Kalender. Android gleicht diesen Kalender dann mit deinem Google-Konto ab, dafür gilt die Datenschutzerklärung von Google. Unser Server ist daran nicht beteiligt. Ausschalten nimmt die Einträge wieder heraus.</p>
<p>Einen <b>Abo-Link</b> erstellst du nur auf Knopfdruck, zum Beispiel für Outlook oder den Apple-Kalender. Dein Handy legt dafür eine <b>verschlüsselte Kopie</b> genau der Termine auf den Server, die der Link zeigt (die ganze Familie oder eine Person, Vergangenes bis ein Jahr zurück), dazu die Namen der beteiligten Personen und die Geburtstage, die der Link zeigt (bei einem Link für eine Person nur ihren), und hält sie aktuell. Termine, die nicht alle in der Familie sehen dürfen, sind nicht dabei. Der Schlüssel steckt in einem langen, zufälligen Geheimnis im Link selbst. Der Server speichert dieses Geheimnis nicht, nur einen nicht umkehrbaren Prüfwert davon, und kann die Kopie darum von sich aus nicht lesen. Ruft ein Kalender den Link ab, schickt er das Geheimnis mit. Der Server öffnet die Kopie nur für diese eine Antwort im Arbeitsspeicher, denn Kalender-Apps können selbst nichts entschlüsseln.</p>
<p>Jeder, der den Link hat, kann damit diese Termine lesen (Titel, Zeit, Ort, Notiz, beteiligte Personen, Geburtstage), ohne App und ohne Anmeldung. Gib ihn darum nur an Menschen, denen du vertraust. Du kannst mehrere Links machen, jedem ein Ablaufdatum geben und jeden einzeln abschalten oder erneuern, dann gilt der alte sofort nicht mehr. Abschalten löscht die Kopie, nach dem Ablauf wird sie in der nächsten Nacht gelöscht. Verlässt du die Familie, werden deine Links gelöscht. Lesbar gespeichert werden für wen der Link ist (Verweis auf die Person), das Ablaufdatum und wann er zuletzt abgerufen wurde, keine IP-Adressen. Links aus älteren Versionen (bis 27. Dezember 2026) stellt die App beim nächsten Abgleich um, die Adresse bleibt gleich. Bis dahin liegt ihre Kopie noch lesbar auf dem Server.</p>

<h2>Drucken</h2>
<p>Kalender, Pläne und Karten zum Ausdrucken erstellt die App auf deinem Handy. Druckst du sie, gehen sie über die Druckfunktion von Android an den Drucker, den du auswählst. Je nach Drucker läuft das über einen Dienst des Herstellers, dafür gilt dessen Datenschutzerklärung. An unseren Server geht dabei nichts.</p>

<h2>Andere Apps</h2>
<p>Tippst du auf einen Ort, öffnet sich Google Maps. Teilst du einen Termin oder eine Einladung, zum Beispiel per WhatsApp, geht der Text an die App, die du auswählst. Für diese Apps gelten deren Datenschutzerklärungen. FamilienZeit selbst enthält keine Werbung, keine Analyse- oder Tracking-Werkzeuge und keine Dienste von Google oder anderen Anbietern, die Daten über dich sammeln.</p>

<h2>Sicherungen</h2>
<p>Damit nichts verloren geht, sichert der Server einmal täglich alle Daten, so wie sie auf dem Server liegen, Verschlüsseltes also verschlüsselt. Die Sicherungen bleiben 7 Tage auf dem Server. Eine zusätzlich <b>verschlüsselte</b> Kopie wird 30 Tage bei GitHub (Microsoft) aufbewahrt. Sie lässt sich nur mit unserem Schlüssel öffnen. Danach werden die Sicherungen automatisch gelöscht. Für den Fall, dass Server und GitHub zugleich ausfallen, kann der Betreiber eine dieser verschlüsselten Kopien selbst aufbewahren, immer nur die neueste und höchstens sechs Monate. Was vor dem Start der Verschlüsselung lesbar war (oder vor dem Umstellen eines alten Abo-Links), kann so lange noch in älteren Sicherungen stehen.</p>

<h2>Hinweis auf neue Versionen</h2>
<p>Beim Öffnen und solange sie offen ist, fragt die App bei unserem Server nach, ob es eine neue Version gibt: höchstens alle sechs Stunden, wenn sie aus Google Play kommt, höchstens einmal pro Stunde, wenn du sie als Datei installiert hast. Dabei wird nichts über dich übertragen. Als Datei installierte ältere Versionen (bis 23. Dezember 2026) fragen und laden stattdessen bei GitHub (Microsoft), dabei erfährt GitHub die IP-Adresse deines Handys, sonst nichts.</p>

<h2>Absturzberichte</h2>
<p>Stürzt die App ab, merkt sie sich das nur auf deinem Handy. Unter Einstellungen → Über die App kannst du den Bericht selbst teilen oder löschen. Hast du auf deinem Handy erlaubt, Diagnosedaten an Google zu senden, bekommen wir über Google Play zusätzlich anonyme Absturzberichte (ohne deine Termine).</p>

<h2>Freie Bausteine</h2>
<p>Alle freien Bausteine und Datenquellen der App stehen mit ihren Lizenzen unter <a href="/lizenzen">Lizenzen und Quellen</a>.</p>

<h2>Wie lange Daten bleiben</h2>
<ul>
<li>Termine und Personen, bis ihr sie löscht. Auf Wunsch räumt die App vergangene Termine nach 1, 2 oder 5 Jahren von selbst auf (Einstellungen → Kalender → Alte Termine, stellen Erwachsene für die ganze Familie ein, ab Werk aus). Geburtstage, laufende Serien und zurückgeholte Termine bleiben. Gelöschte und aufgeräumte Termine liegen 30 Tage im Papierkorb, dann werden sie endgültig gelöscht.</li>
<li>Dein Konto, bis du es löschst. Löscht der Ersteller sein Konto, wird die ganze Familie mit allen Terminen gelöscht.</li>
</ul>

<h2>Konto und Daten löschen</h2>
<p>In der App unter <b>Einstellungen → Konto und Geräte → Konto und Daten löschen</b>, oder ohne App auf der Seite <a href="/konto-loeschen">Konto und Daten löschen</a> mit deinem Wiederherstellungscode.</p>

<h2>Deine Rechte</h2>
<p>Du hast das Recht auf Auskunft, Berichtigung, Löschung, Einschränkung der Verarbeitung, Datenübertragbarkeit und Widerspruch. Schreib dazu einfach an <a href="mailto:${mail}">${mail}</a>. Außerdem kannst du dich bei einer Datenschutz-Aufsichtsbehörde beschweren.</p>

<h2>Änderungen</h2>
<p>Kommen neue Funktionen dazu, passen wir diese Erklärung an. Es gilt immer die Fassung auf dieser Seite.</p>
</div>
<footer>FamilienZeit · <a href="/lizenzen">Lizenzen und Quellen</a> · <a href="/impressum">Impressum</a></footer>
</main></body></html>`
}
