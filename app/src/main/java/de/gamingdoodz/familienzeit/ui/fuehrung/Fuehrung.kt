package de.gamingdoodz.familienzeit.ui.fuehrung

import androidx.compose.ui.graphics.vector.ImageVector
import de.gamingdoodz.familienzeit.ui.druck.DRUCKEN_TITEL
import de.gamingdoodz.familienzeit.ui.gruss.KARTEN_TITEL
import de.gamingdoodz.familienzeit.ui.daten.TERMINE_TEILEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.ABSTIMMUNGEN_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.FREIE_ZEIT_TITEL
import de.gamingdoodz.familienzeit.ui.kalender.GEBURTSTAGE_TITEL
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
    EINLADEN(Bereich.EINRICHTEN, "Jemanden einladen", "Per QR-Code oder Link", { Symbole.PersonPlus }),
    PERSONEN(Bereich.EINRICHTEN, "Kinder und Personen", "Auch ohne eigenes Handy", { Symbole.Familie }),
    MUELL(Bereich.EINRICHTEN, "Müllkalender", "Abholtermine von selbst", { Symbole.Muell }),
    FERIEN(Bereich.EINRICHTEN, "Feiertage und Ferien", "Bundesland wählen", { Symbole.Ballon }),
    UEBERNEHMEN(Bereich.EINRICHTEN, "Termine übernehmen", "Aus anderen Kalendern", { Symbole.Wiederholen }),

    FOTO(Bereich.EINTRAGEN, "Termine vom Foto", "Zum Beispiel Elternbrief", { Symbole.Kamera }),
    SPRACHE(Bereich.EINTRAGEN, "Termin per Sprache", "Oder lange aufs Plus", { Symbole.Mikrofon }),
    VORLAGEN(Bereich.EINTRAGEN, "Vorlagen", "Für häufige Termine", { Symbole.Vorlage }),

    INFOS(Bereich.ZUHAUSE, "Wichtige Infos", "Kinderarzt, Kita, WLAN", { Symbole.Info }),
    KINDER(Bereich.ZUHAUSE, "Kinderansicht", "Der Tag in Bildern", { Symbole.Kinder }),
    WAND(Bereich.ZUHAUSE, "Wandmodus", "Für ein altes Tablet", { Symbole.Wand }),
    DRUCKEN(Bereich.ZUHAUSE, DRUCKEN_TITEL, "Wandkalender zum Aufhängen", { Symbole.Drucker }),
    COMPUTER(Bereich.ZUHAUSE, "Kalender am Computer", "Im Browser ansehen", { Symbole.Bildschirm }),

    GEBURTSTAGE(Bereich.FUER_DICH, GEBURTSTAGE_TITEL, "Alle auf einen Blick", { Symbole.Torte }),
    FREIE_ZEIT(Bereich.FUER_DICH, FREIE_ZEIT_TITEL, "Wann alle Zeit haben", { Symbole.Uhr }),
    KARTEN(Bereich.FUER_DICH, KARTEN_TITEL, "Grüße und Einladungen", { Symbole.Post }),
    ABSTIMMUNGEN(Bereich.FUER_DICH, ABSTIMMUNGEN_TITEL, "Auch mit Gästen ohne App", { Symbole.Aufgaben }),
    TERMINE_TEILEN(Bereich.FUER_DICH, TERMINE_TEILEN_TITEL, "An Freunde und andere Kalender", { Symbole.Teilen }),
    WIDGET(Bereich.FUER_DICH, "Widget", "Für den Startbildschirm", { Symbole.Woche }),
    ERINNERUNGEN(Bereich.FUER_DICH, "Erinnerungen", "Auch morgens und abends", { Symbole.Glocke }),
    AUSSEHEN(Bereich.FUER_DICH, "Aussehen", "Farben, Jahreszeiten und Schriftgröße", { Symbole.Sonne }),
    ANDERE_KALENDER(Bereich.FUER_DICH, "Andere Kalender", "Google, Outlook, Alexa", { Symbole.Heute }),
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
            Punkt.ABSTIMMUNGEN -> l.mitFamilie
            Punkt.WIDGET -> l.widget
            Punkt.KINDER, Punkt.WAND, Punkt.DRUCKEN, Punkt.GEBURTSTAGE, Punkt.FREIE_ZEIT, Punkt.KARTEN, Punkt.TERMINE_TEILEN, Punkt.ERINNERUNGEN, Punkt.AUSSEHEN -> true
        }
    }
}
