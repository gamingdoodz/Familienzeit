package de.gamingdoodz.familienzeit.ui.hilfe

import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.daten.TERMINE_TEILEN_TITEL
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_TITEL
import de.gamingdoodz.familienzeit.ui.gruss.KARTEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.ABSTIMMUNGEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.WER_KOMMT_TITEL
import de.gamingdoodz.familienzeit.ui.gestalten.ALLE_FUNKTIONEN_TITEL
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

/** Titel der Seite, der Kachel unter „Alle Funktionen“ und des Knopfs bei den Neuerungen. */
const val HILFE_TITEL = "Hilfe"

/** Wohin ein anklickbares Wort der Hilfe führt. In App.kt steht zu jedem der Bildschirm dazu. */
enum class Weg {
    TUTORIAL, TAG, WOCHE, MONAT, PLANER, AGENDA, NEUER_TERMIN, SUCHE, EINKAUF, AUFGABEN, ESSEN, INFOS, PINNWAND,
    FAMILIE, EINLADEN, MUELL, FERIEN, IMPORTIEREN, SICHERN, FOTO, SPRACHE, VORLAGEN, PAPIERKORB,
    KINDER, WAND, KINDER_UND_WAND, DRUCKEN, GEBURTSTAGE, FREIE_ZEIT, KARTEN, ABSTIMMUNGEN, TERMINE_TEILEN, WIDGET,
    ERINNERUNGEN, AUSSEHEN, DESIGN, KALENDER_EINSTELLUNGEN, KONTO, SICHERHEIT, ANDERE_KALENDER,
    MEHRERE_FAMILIEN, COMPUTER, ALLE_FUNKTIONEN, ANPASSEN, HILFE, EINSTELLUNGEN, HEUTE,
}

/** Abschnitte der Hilfe. */
enum class Abschnitt(val titel: String) {
    UEBERBLICK("Überblick"),
    KALENDER("Kalender"),
    EINTRAGEN("Eintragen"),
    TEILEN("Teilen und fragen"),
    FAMILIE("Familie"),
    ZUHAUSE("Für zu Hause"),
    EINSTELLEN("Einstellen"),
}

/** Für wen die Hilfe ist: jeder sieht nur, was bei ihm auch geht. */
data class Lage(
    val mitFamilie: Boolean,
    val ersteller: Boolean,
    /** Darf eintragen und ändern (Kinder nicht). */
    val schreiben: Boolean,
    /** Eingeschaltete Funktionen (Einkauf, Aufgaben, Essen, Infos). */
    val funktionen: Set<Funktion> = Funktion.entries.toSet(),
    /** Der Startbildschirm nimmt Widgets direkt aus der App an. */
    val widget: Boolean = true,
)

/**
 * Alles, was die App kann, kurz erklärt. Neue Funktionen hier eintragen: Titel wie der Bildschirm, ein bis drei
 * kurze Sätze. Wörter zum Antippen stehen als [Wort](WEG) im Text; geht der Weg gerade nicht, bleibt das Wort normal.
 * [woerter] sind weitere Suchwörter, [wenn] sagt, für wen es das Thema gibt.
 */
enum class Thema(
    val abschnitt: Abschnitt,
    val titel: String,
    val text: String,
    symbol: () -> ImageVector,
    val woerter: String = "",
    val wenn: (Lage) -> Boolean = { true },
) {
    BEDIENEN(
        Abschnitt.UEBERBLICK, "Tippen und drücken",
        "Antippen öffnet. Der Kreis hakt ab. Lange drücken führt gleich zum Bearbeiten. " +
            "Etwas aus Versehen gelöscht? Tippe unten auf „Rückgängig“.",
        { Symbole.Haken }, "bedienung antippen lange drücken bearbeiten ändern abhaken rückgängig löschen kreis",
    ),
    ALLE_FUNKTIONEN(
        Abschnitt.UEBERBLICK, ALLE_FUNKTIONEN_TITEL,
        "Hinter den drei Strichen oben rechts stehen [$ALLE_FUNKTIONEN_TITEL](ALLE_FUNKTIONEN) und die [Einstellungen](EINSTELLUNGEN). Unter $ALLE_FUNKTIONEN_TITEL ist alles, was du immer wieder brauchst und was nicht unten in der Leiste steht. " +
            "Was du nur einmal einrichtest, steht in den Einstellungen. Unten auf der Seite sind [Anpassen](ANPASSEN) und diese [Hilfe](HILFE).",
        { Symbole.Kacheln }, "menü übersicht finden drei striche",
    ),
    HEUTE(
        Abschnitt.UEBERBLICK, "Heute",
        "Auf [Heute](HEUTE) siehst du auf einen Blick Termine, Einkauf, Essen, Aufgaben und mehr. Was leer ist, verschwindet von selbst. " +
            "Zum Ändern lange auf einen Baustein drücken: dann verschieben oder an den Punkten größer ziehen. " +
            "Mit „Baustein dazu“ kommen eigene Überschriften, Texte und Bilder auf die Seite. „Speichern“ übernimmt alles.",
        { Symbole.Sonne }, "übersicht startseite bausteine widget foto überschrift anfang",
    ),
    SUCHE(
        Abschnitt.UEBERBLICK, "Suchen",
        "Die [Lupe](SUCHE) oben rechts findet Termine, Aufgaben, Gerichte und Einkäufe, dazu jede Funktion der App. Wortteile reichen.",
        { Symbole.Lupe }, "finden lupe",
    ),
    ANSICHTEN(
        Abschnitt.KALENDER, "Ansichten",
        "Oben im Kalender wechselst du zwischen [Tag](TAG), [Woche](WOCHE) und [Monat](MONAT). Dazu gibt es [Planer](PLANER) und [Agenda](AGENDA), ein- und ausblenden kannst du sie unter [Anpassen](ANPASSEN). " +
            "Im Planer hat jede Person eine eigene Spalte, gemeinsame Termine gehen als Balken darüber. Die Agenda zeigt alles, was kommt. " +
            "Welche zuerst kommt, legst du in den [Einstellungen für den Kalender](KALENDER_EINSTELLUNGEN) fest.",
        { Symbole.Woche }, "wechseln startansicht übersicht spalten",
    ),
    GEBURTSTAGE(
        Abschnitt.KALENDER, GEBURTSTAGE_TITEL,
        "Alle Geburtstage nach Monaten, mit Alter und wie lange es noch dauert: unter [$GEBURTSTAGE_TITEL](GEBURTSTAGE).",
        { Symbole.Torte }, "geburtstag alter stammbaum kontakte adressbuch",
    ),
    FERIEN(
        Abschnitt.KALENDER, "Feiertage und Ferien",
        "Wählt euer [Bundesland](FERIEN), dann stehen Feiertage und Schulferien von selbst im Kalender. " +
            "Ausschalten geht in den [Einstellungen für den Kalender](KALENDER_EINSTELLUNGEN).",
        { Symbole.Ballon }, "schulferien feiertag schule bundesland",
    ),
    COUNTDOWN(
        Abschnitt.KALENDER, "Countdown",
        "Noch 12 Tage bis zum Urlaub: Schalte im Termin unter „Countdown“ das Zählen ein. " +
            "Er steht dann oben im Kalender und in der [Kinderansicht](KINDER) als „wie oft noch schlafen“.",
        { Symbole.Sanduhr }, "urlaub tage zählen schlafen", { it.schreiben },
    ),
    FREIE_ZEIT(
        Abschnitt.KALENDER, FREIE_ZEIT_TITEL,
        "Zeigt, wann alle Zeit haben. Antippen, und der Termin ist fast fertig: unter [$FREIE_ZEIT_TITEL](FREIE_ZEIT).",
        { Symbole.Uhr }, "gemeinsam lücke",
    ),
    PAPIERKORB(
        Abschnitt.KALENDER, "Papierkorb",
        "Gelöschte Termine bleiben 30 Tage im [Papierkorb](PAPIERKORB). Von dort holst du sie mit einem Tipp zurück.",
        { Symbole.Loeschen }, "gelöscht zurückholen wiederherstellen aus versehen",
    ),

    NEUER_TERMIN(
        Abschnitt.EINTRAGEN, "Neuer Termin",
        "Tippe im Kalender auf den [Plus-Knopf](NEUER_TERMIN). Titel, Personen und Zeit genügen. " +
            "Wiederholen, Erinnern, Ort, Notiz sowie Bringen und abholen sind je eine Zeile, die beim Antippen aufgeht.",
        { Symbole.PlusRund }, "plus anlegen eintragen serie wiederholen wöchentlich bringen abholen ort notiz", { it.schreiben },
    ),
    SPRACHE(
        Abschnitt.EINTRAGEN, "Termin per Sprache",
        "„Morgen 15 Uhr Turnen Lena“ genügt. [Jetzt sprechen](SPRACHE) oder im neuen Termin „Sprechen“ antippen. Im Kalender geht es auch lange auf dem Plus-Knopf.",
        { Symbole.Mikrofon }, "mikrofon sprechen diktieren", { it.schreiben },
    ),
    FOTO(
        Abschnitt.EINTRAGEN, "Termine vom Foto",
        "Elternbrief, Terminkarte oder den Planer von der Wand [abfotografieren](FOTO). Du siehst alles, bevor es eingetragen wird.",
        { Symbole.Kamera }, "kamera brief abfotografieren papier scannen", { it.schreiben },
    ),
    VORLAGEN(
        Abschnitt.EINTRAGEN, "Vorlagen",
        "Für Termine, die oft vorkommen, wie Turnen oder Kita. Im neuen Termin stehen sie direkt unter dem Titel. Antippen genügt. " +
            "Anlegen und ändern: [Vorlagen](VORLAGEN), oder im neuen Termin ganz rechts in der Reihe.",
        { Symbole.Vorlage }, "häufig schnell ausfüllen", { it.schreiben },
    ),
    MUELL(
        Abschnitt.EINTRAGEN, "Müllkalender",
        "Ort und Straße im [Müllkalender](MUELL) wählen, die Abholtermine kommen von selbst.",
        { Symbole.Muell }, "tonne abfall papier biomüll abholung", { it.schreiben },
    ),
    IMPORTIEREN(
        Abschnitt.EINTRAGEN, "Termine übernehmen",
        "Vom Handy-Kalender, aus einer .ics-Datei, über einen Link oder aus einer anderen Familien-App: [Importieren](IMPORTIEREN). Fehlt einem Termin etwas, zum Beispiel das Geburtsjahr, wird es ergänzt. " +
            "Auch Geburtstage aus einem Stammbaum gehen, zum Beispiel von MyHeritage oder Ancestry, und aus deinen Kontakten: nur die, die du auswählst.",
        { Symbole.Importieren }, "import umzug wechseln google samsung outlook familywall cozi timetree ics stammbaum geburtstage myheritage ancestry gedcom kontakte adressbuch telefonbuch vcf", { it.schreiben },
    ),
    WER_SIEHT(
        Abschnitt.EINTRAGEN, "Private Termine",
        "Im Termin legst du unter „Wer sieht das?“ fest, ob ihn alle sehen, nur du oder nur bestimmte Personen.",
        { Symbole.AugeZu }, "geheim überraschung geschenk verstecken nur ich privat", { it.schreiben && it.mitFamilie },
    ),

    WER_KOMMT(
        Abschnitt.TEILEN, WER_KOMMT_TITEL,
        "Termin antippen, dann „$WER_KOMMT_TITEL“. Die Familie antwortet in der App, Oma oder Freunde über einen Link, auch ohne App.",
        { Symbole.Aufgaben }, "zusage absage einladen gäste dabei", { it.mitFamilie },
    ),
    ABSTIMMUNGEN(
        Abschnitt.TEILEN, ABSTIMMUNGEN_TITEL,
        "Welcher Tag passt, was gibt es zu essen? Alle stimmen ab, Gäste über einen Link, auf Wunsch anonym: " +
            "unter „$ALLE_FUNKTIONEN_TITEL“: [$ABSTIMMUNGEN_TITEL](ABSTIMMUNGEN).",
        { Symbole.Abstimmen }, "umfrage abstimmen anonym termin finden gäste", { it.mitFamilie },
    ),
    TERMIN_TEILEN(
        Abschnitt.TEILEN, "Einen Termin teilen",
        "Termin antippen, dann „Teilen“: per WhatsApp, als Einladungskarte oder als QR-Code zum Scannen.",
        { Symbole.Teilen }, "whatsapp qr code verschicken senden einladungskarte",
    ),
    TERMINE_TEILEN(
        Abschnitt.TEILEN, TERMINE_TEILEN_TITEL,
        "Zum Beispiel alle Fußballspiele ankreuzen und zusammen verschicken: unter „$ALLE_FUNKTIONEN_TITEL“: [$TERMINE_TEILEN_TITEL](TERMINE_TEILEN).",
        { Symbole.Datei }, "kalenderdatei ics verschicken senden",
    ),
    KARTEN(
        Abschnitt.TEILEN, KARTEN_TITEL,
        "Grußkarten zu jedem Fest und Einladungen, zum Verschicken oder Drucken: unter „$ALLE_FUNKTIONEN_TITEL“: [$KARTEN_TITEL](KARTEN).",
        { Symbole.Post }, "drucken grußkarte einladung geburtstag weihnachten ostern gif",
    ),

    EINLADEN(
        Abschnitt.FAMILIE, "Jemanden einladen",
        "[Einladung senden](EINLADEN) oder den QR-Code zeigen. Die Einladung gilt 48 Stunden und nur einmal.",
        { Symbole.PersonPlus }, "beitreten code mitglied partner oma", { it.mitFamilie && it.ersteller },
    ),
    PERSONEN(
        Abschnitt.FAMILIE, "Kinder und Personen",
        "Unter [Familie](FAMILIE) legst du Personen an, auch ohne eigenes Handy. Jede bekommt Farbe, Bild und Geburtstag.",
        { Symbole.Familie }, "kind farbe foto person ohne handy mitglied entfernen sperren", { it.mitFamilie && it.schreiben },
    ),
    MEHRERE(
        Abschnitt.FAMILIE, "Mehrere Familien",
        "Mit „Weitere Familie“ unter [Mehrere Familien](MEHRERE_FAMILIEN) bist du zum Beispiel auch bei Freunden oder Großeltern dabei. " +
            "Oben im Kalender wechselst du zwischen ihnen.",
        { Symbole.Herz }, "gruppe freunde zweite wechseln", { it.mitFamilie },
    ),
    GERAETE(
        Abschnitt.FAMILIE, "Neues oder zweites Handy",
        "Unter [Konto und Geräte](KONTO) verbindest du Handy oder Tablet per QR-Code. Dort steht auch dein " +
            "Wiederherstellungscode. Schreib ihn auf, falls das Handy verloren geht.",
        { Symbole.Handy }, "gerät tablet verloren wiederherstellungscode umzug konto abmelden",
    ),

    EINKAUF(
        Abschnitt.ZUHAUSE, "Einkaufsliste",
        "Unter [Einkauf](EINKAUF) schreiben alle auf dieselbe Liste. „2 l Milch, Brot, Eier“ werden drei Einträge, sortiert wie im Laden. Kreis antippen hakt ab, Name antippen ändert Menge und Notiz.",
        { Symbole.Einkauf }, "einkaufen einkaufszettel supermarkt", { Funktion.EINKAUF in it.funktionen },
    ),
    AUFGABEN(
        Abschnitt.ZUHAUSE, "Aufgaben",
        "Unter [Aufgaben](AUFGABEN) verteilt ihr, was zu tun ist: für jeden, abwechselnd oder gemeinsam. Kreis antippen hakt ab, Name antippen ändert. Kinder sammeln Sterne.",
        { Symbole.Aufgaben }, "ämtchen haushalt todo sterne belohnung putzplan", { Funktion.AUFGABEN in it.funktionen },
    ),
    ESSEN(
        Abschnitt.ZUHAUSE, "Essensplan",
        "Plant unter [Essen](ESSEN) die Woche. Die App hat Ideen, und fehlende Zutaten kommen auf Wunsch auf die Einkaufsliste.",
        { Symbole.Essen }, "kochen rezept gericht zutaten mittag", { Funktion.ESSEN in it.funktionen },
    ),
    INFOS(
        Abschnitt.ZUHAUSE, "Wichtige Infos",
        "Kinderarzt, Kita oder WLAN stehen unter [Wichtige Infos](INFOS). Eine Nummer antippen ruft an. TÜV, Ausweis oder Vertrag trägst du dort als Frist ein, die App erinnert rechtzeitig.",
        { Symbole.Info }, "telefon nummer notruf passwort arzt frist tüv ausweis reisepass versicherung vertrag kündigen ablauf", { Funktion.INFOS in it.funktionen },
    ),
    PINNWAND(
        Abschnitt.ZUHAUSE, "Pinnwand",
        "„Schlüssel liegt bei Oma“: Auf der [Pinnwand](PINNWAND) hängen kurze Zettel für alle. Nach ein paar Tagen verschwinden sie von selbst.",
        { Symbole.Pin }, "zettel notiz nachricht merken aushang bescheid sagen",
    ),
    KINDER(
        Abschnitt.ZUHAUSE, "Kinderansicht",
        "Die [Kinderansicht](KINDER) zeigt den Tag in Bildern, auch für Kinder, die noch nicht lesen.",
        { Symbole.Kinder }, "bilder kleinkind schlafen",
    ),
    KINDERSCHUTZ(
        Abschnitt.ZUHAUSE, "Kinderschutz",
        "Mit einer PIN können Kinder auf diesem Gerät nur ansehen und abhaken: unter [Kinder und Wand](KINDER_UND_WAND).",
        { Symbole.Schluessel }, "pin sperre sperren", { it.schreiben },
    ),
    WAND(
        Abschnitt.ZUHAUSE, "Wandmodus",
        "Macht aus einem alten Tablet einen Familienkalender für die Wand: [Wandmodus öffnen](WAND).",
        { Symbole.Wand }, "tablet bildschirm flur küche",
    ),
    COMPUTER(
        Abschnitt.ZUHAUSE, "Am Computer",
        "Unter [PC und Fernseher](COMPUTER) steht die Adresse für den Browser. Verbunden wird per QR-Code.",
        { Symbole.Bildschirm }, "pc browser web laptop fernseher", { it.mitFamilie && it.schreiben },
    ),
    DRUCKEN(
        Abschnitt.ZUHAUSE, DRUCKEN_TITEL,
        "Kalender, Aufgabenplan, Essensplan und ein Blatt mit Notfallnummern drucken, in A4 oder A3: unter „$ALLE_FUNKTIONEN_TITEL“: [$DRUCKEN_TITEL](DRUCKEN).",
        { Symbole.Drucker }, "drucken drucker papier pdf wandkalender ausdrucken notfall babysitter putzplan",
    ),

    ERINNERUNGEN(
        Abschnitt.EINSTELLEN, "Erinnerungen",
        "Unter [Erinnerungen](ERINNERUNGEN) wählst du, wann sich das Handy meldet: vor Terminen, morgens, abends und sonntags. " +
            "Dort gibt es auch eine Ruhezeit.",
        { Symbole.Glocke }, "benachrichtigung hinweis ton leise nacht ruhezeit",
    ),
    AUSSEHEN(
        Abschnitt.EINSTELLEN, "Aussehen",
        "Unter [Design](DESIGN) suchst du Farben aus, hell oder dunkel, auch zu Jahreszeiten und Festen. Die Vorschau zeigt gleich, wie dein Kalender aussieht, „Speichern“ übernimmt es. " +
            "Schriftgröße, Kontrast und Bewegung stehen unter [Aussehen](AUSSEHEN).",
        { Symbole.Sonne }, "design dunkel schrift größer farbe weihnachten",
    ),
    WIDGET(
        Abschnitt.EINSTELLEN, "Widget",
        "Zeigt Termine, Einkauf oder Aufgaben auf dem Startbildschirm deines Handys: [Widget hinzufügen](WIDGET). " +
            "„Heute“ zeigt alles auf einmal, so wie deine Seite [Heute](HEUTE). „Knöpfe“ öffnet deine liebsten Funktionen mit einem Tipp. " +
            "Weitere findest du, wenn du lange auf den Startbildschirm drückst.",
        { Symbole.Monat }, "startbildschirm homescreen", { it.widget },
    ),
    ANDERE_KALENDER(
        Abschnitt.EINSTELLEN, "Andere Kalender",
        "Eure Termine auch in Google, Outlook, auf dem iPhone oder bei Alexa: [Andere Kalender](ANDERE_KALENDER).",
        { Symbole.Heute }, "abo link google outlook apple iphone alexa spiegeln", { it.schreiben },
    ),
    SICHERN(
        Abschnitt.EINSTELLEN, "Sichern",
        "Das Handy sichert jeden Tag von selbst. Zurückholen oder als Datei speichern: [Sichern und Umziehen](SICHERN).",
        { Symbole.Sicherung }, "backup sicherung export datei wiederherstellen", { it.schreiben },
    ),
    SICHERHEIT(
        Abschnitt.EINSTELLEN, "Sicherheit",
        "Eure Daten liegen verschlüsselt auf dem Server. Was genau geschützt ist, steht unter [Sicherheit und Datenschutz](SICHERHEIT).",
        { Symbole.Schloss }, "datenschutz verschlüsselung privat server",
    ),
    ANPASSEN(
        Abschnitt.EINSTELLEN, "App selbst gestalten",
        "Unter [Anpassen](ANPASSEN) legst du fest, was unten in der Leiste steht, machst Ordner und blendest aus, was du nicht brauchst. " +
            "Tippe an, was du ändern möchtest, und wähle aus. Oder drücke lange und zieh es an seinen Platz. " +
            "Oben geht es zum [Design](DESIGN) und zu „Fertige Ansicht“. " +
            "Was du änderst, gilt erst mit „Speichern“ und nur auf diesem Handy. Eingetragenes bleibt erhalten, und „Zurücksetzen“ holt die übliche Leiste zurück. " +
            "„Fertige Ansicht“ stellt zwei Fragen und macht dir einen passenden Vorschlag. Unter „Ansichten im Kalender“ schaltest du zum Beispiel Planer und Agenda dazu. „Auf ein anderes Handy“ gibt alles per QR-Code weiter.",
        { Symbole.Stift }, "leiste ordner verschieben sortieren funktionen ausblenden ausschalten abschalten weniger einschalten",
    ),
    ;

    val symbol: ImageVector by lazy(symbol)
}

/** Ein Stück Hilfetext: normaler Text ([weg] null) oder ein Wort zum Antippen. */
data class Stueck(val text: String, val weg: Weg?)

object Hilfe {
    private val WORT = Regex("""\[([^\]]+)]\((\w+)\)""")

    fun themen(l: Lage): List<Thema> = Thema.entries.filter { it.wenn(l) }

    /** Geht dieser Weg gerade? Sonst bleibt das Wort normaler Text. */
    fun geht(w: Weg, l: Lage): Boolean = when (w) {
        Weg.NEUER_TERMIN, Weg.MUELL, Weg.IMPORTIEREN, Weg.SICHERN, Weg.FOTO, Weg.SPRACHE, Weg.VORLAGEN, Weg.ANDERE_KALENDER -> l.schreiben
        // Das Bundesland der Familie legt der Ersteller fest
        Weg.FERIEN -> l.schreiben && (!l.mitFamilie || l.ersteller)
        Weg.EINLADEN -> l.mitFamilie && l.ersteller
        Weg.FAMILIE, Weg.ABSTIMMUNGEN, Weg.MEHRERE_FAMILIEN -> l.mitFamilie
        Weg.COMPUTER -> l.mitFamilie && l.schreiben
        Weg.EINKAUF -> Funktion.EINKAUF in l.funktionen
        Weg.AUFGABEN -> Funktion.AUFGABEN in l.funktionen
        Weg.ESSEN -> Funktion.ESSEN in l.funktionen
        Weg.INFOS -> Funktion.INFOS in l.funktionen
        Weg.WIDGET -> l.widget
        else -> true
    }

    /** Text mit den Wörtern zum Antippen. Ein unbekannter Weg fällt im Test auf. */
    fun stuecke(text: String): List<Stueck> = buildList {
        var bis = 0
        WORT.findAll(text).forEach { m ->
            if (m.range.first > bis) add(Stueck(text.substring(bis, m.range.first), null))
            add(Stueck(m.groupValues[1], Weg.valueOf(m.groupValues[2])))
            bis = m.range.last + 1
        }
        if (bis < text.length) add(Stueck(text.substring(bis), null))
    }

    private fun normal(s: String) = s.lowercase().replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss")

    /** Alle Wörter müssen vorkommen. Treffer im Titel zuerst, dann am Wortanfang. */
    fun suchen(frage: String, themen: List<Thema>): List<Thema> {
        val woerter = normal(frage).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (woerter.isEmpty()) return themen
        fun alles(t: Thema) = " " + normal(t.titel + " " + t.woerter + " " + stuecke(t.text).joinToString("") { it.text })
        return themen.filter { t -> alles(t).let { a -> woerter.all { it in a } } }
            .sortedBy { t ->
                when {
                    woerter.all { it in normal(t.titel) } -> 0
                    woerter.all { " $it" in alles(t) } -> 1
                    else -> 2
                }
            }
    }
}
