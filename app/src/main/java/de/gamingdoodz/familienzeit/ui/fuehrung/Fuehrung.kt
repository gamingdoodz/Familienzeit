package de.gamingdoodz.familienzeit.ui.fuehrung

import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.ui.symbole.Symbole

/** Titel der Seite, der Karte in den Einstellungen und des Knopfs bei den Neuerungen. */
const val FUEHRUNG_TITEL = "Das kann die App"

/** Abschnitte der Seite „Das kann die App“. */
enum class Bereich(val titel: String) {
    EINRICHTEN("Einmal einrichten"),
    EINTRAGEN("Schnell eintragen"),
    ZUHAUSE("Für zu Hause"),
    FUER_DICH("Für dich"),
}

/**
 * Was die Führung zeigt: alles, was man nicht schon in der Leiste sieht. Antippen öffnet es direkt.
 * Neue Funktionen hier eintragen (Titel wie der Bildschirm, ein kurzer Satz) und in App.kt das Ziel dazu.
 */
enum class Punkt(val bereich: Bereich, val titel: String, val text: String, symbol: () -> ImageVector) {
    EINLADEN(Bereich.EINRICHTEN, "Jemanden einladen", "Per QR-Code, Link oder WhatsApp", { Symbole.PersonPlus }),
    PERSONEN(Bereich.EINRICHTEN, "Kinder und Personen", "Auch ohne eigenes Handy", { Symbole.Familie }),
    MUELL(Bereich.EINRICHTEN, "Müllkalender", "Ort wählen, die Abholtermine kommen von selbst", { Symbole.Muell }),
    FERIEN(Bereich.EINRICHTEN, "Feiertage und Schulferien", "Einmal das Bundesland wählen", { Symbole.Ballon }),
    UEBERNEHMEN(Bereich.EINRICHTEN, "Termine übernehmen", "Aus Google, Samsung, FamilyWall, Cozi und mehr", { Symbole.Wiederholen }),

    FOTO(Bereich.EINTRAGEN, "Termine vom Foto", "Elternbrief oder Terminkarte fotografieren", { Symbole.Kamera }),
    SPRACHE(Bereich.EINTRAGEN, "Termin per Sprache", "Geht auch, wenn du lange auf das Plus drückst", { Symbole.Mikrofon }),
    VORLAGEN(Bereich.EINTRAGEN, "Vorlagen", "Für Termine, die oft vorkommen", { Symbole.Vorlage }),

    INFOS(Bereich.ZUHAUSE, "Wichtige Infos", "Kinderarzt, Kita und WLAN an einem Ort", { Symbole.Info }),
    KINDER(Bereich.ZUHAUSE, "Kinderansicht", "Der Tag mit Bildern und „Wie oft noch schlafen?“", { Symbole.Kinder }),
    WAND(Bereich.ZUHAUSE, "Wandmodus", "Ein altes Tablet als Familienkalender", { Symbole.Wand }),
    COMPUTER(Bereich.ZUHAUSE, "Kalender am Computer", "Im Browser, verbunden unter Familie", { Symbole.Bildschirm }),

    WIDGET(Bereich.FUER_DICH, "Widget", "Die Woche auf dem Startbildschirm", { Symbole.Woche }),
    ERINNERUNGEN(Bereich.FUER_DICH, "Erinnerungen", "Auch morgens und abends eine kurze Übersicht", { Symbole.Glocke }),
    AUSSEHEN(Bereich.FUER_DICH, "Aussehen", "Farben, Schriftgröße, hell oder dunkel", { Symbole.Sonne }),
    ANDERE_KALENDER(Bereich.FUER_DICH, "Andere Kalender", "Eure Termine auch in Google, Outlook oder Alexa", { Symbole.Heute }),
    ;

    val symbol: ImageVector by lazy(symbol)
}

object Fuehrung {
    /** Für wen die Seite ist: jeder sieht nur, was bei ihm auch geht. */
    data class Lage(
        val mitFamilie: Boolean,
        val ersteller: Boolean,
        /** Darf eintragen und ändern (Kinder nicht). */
        val schreiben: Boolean,
        /** „Wichtige Infos“ sind eingeschaltet. */
        val infos: Boolean = true,
        /** Der Startbildschirm nimmt Widgets direkt aus der App an. */
        val widget: Boolean = true,
    )

    fun punkte(l: Lage): List<Punkt> = Punkt.entries.filter { p ->
        when (p) {
            Punkt.EINLADEN -> l.mitFamilie && l.ersteller
            Punkt.PERSONEN, Punkt.COMPUTER -> l.mitFamilie && l.schreiben
            // Das Bundesland der Familie legt der Ersteller fest
            Punkt.FERIEN -> l.schreiben && (!l.mitFamilie || l.ersteller)
            Punkt.MUELL, Punkt.UEBERNEHMEN, Punkt.FOTO, Punkt.SPRACHE, Punkt.VORLAGEN, Punkt.ANDERE_KALENDER -> l.schreiben
            Punkt.INFOS -> l.infos
            Punkt.WIDGET -> l.widget
            Punkt.KINDER, Punkt.WAND, Punkt.ERINNERUNGEN, Punkt.AUSSEHEN -> true
        }
    }
}
