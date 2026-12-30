package de.gamingdoodz.familienzeit.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Einkauf
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.HeuteDaten
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import java.time.YearMonth

/** Liest für die Widgets den Kalender der App (dieselben Daten, kein eigener Serveraufruf). */
internal class WidgetQuelle private constructor(private val app: FamilienZeit) {

    /** Liest Zustand der App: ändert sich der Kalender, zeichnet sich das Widget neu. */
    @Composable
    fun inhalt(person: String? = null, anzahl: Int = WidgetInhalt.TAGE): WidgetInhalt =
        WidgetInhalt.erstellen(app.kalender.daten, LocalDateTime.now(), app.konto.darfSchreiben, person, anzahl)

    @Composable
    fun monat(versatz: Int, person: String?): WidgetMonat {
        val heute = LocalDate.now()
        return WidgetMonat.erstellen(app.kalender.daten, YearMonth.from(heute).plusMonths(versatz.toLong()), heute, person)
    }

    @Composable
    fun familie(): List<PersonNaechstes> = WidgetFamilie.erstellen(app.kalender.daten, LocalDateTime.now(), app.konto.darfSchreiben)

    @Composable
    fun planer(): WidgetPlaner = WidgetPlaner.erstellen(app.kalender.daten, LocalDateTime.now(), app.konto.darfSchreiben)

    @Composable
    fun darfSchreiben(): Boolean = app.konto.darfSchreiben

    /** Ist die Funktion in den Einstellungen eingeschaltet? */
    @Composable
    fun an(f: Funktion): Boolean = app.einstellungen.an(f)

    @Composable
    fun einkauf(): WidgetEinkauf = WidgetEinkauf.erstellen(app.kalender.einkauf, app.konto.darfSchreiben)

    @Composable
    fun aufgaben(person: String?): WidgetAufgaben =
        WidgetAufgaben.erstellen(app.kalender.daten, app.kalender.aufgaben, app.kalender.haken, LocalDate.now(), person)

    /** Gewählter, sonst alle Countdowns, sonst von selbst die nächsten besonderen Tage (der nächste zuerst). */
    @Composable
    fun countdowns(gewaehlt: String?): List<WidgetCountdown> =
        WidgetCountdown.fuerWidget(app.kalender.daten, LocalDate.now(), app.einstellungen.geburtstagCountdown, gewaehlt)

    /** Was die Bausteine der Seite „Heute“ zeigen. */
    @Composable
    fun heuteDaten(): HeuteDaten = app.kalender.let { k ->
        HeuteDaten(k.daten, k.einkauf, k.aufgaben, k.haken, k.essen, k.infos, k.umfragen.liste, k.zettel, ich = k.eigenePerson())
    }

    @Composable
    fun lage(): Lage = Lage(app.konto.hatFamilie, app.konto.istErsteller, app.konto.darfSchreiben, app.einstellungen.funktionen, false)

    @Composable
    fun versteckt(): Set<Kachel> = app.einstellungen.gestaltung.versteckt

    /** Die Bausteine der Seite „Heute“, soweit es sie auf diesem Handy gibt. */
    @Composable
    fun bausteine(): List<Baustein> {
        val lage = lage()
        val versteckt = versteckt()
        return app.einstellungen.startseite.bausteine.filter { it.art.geht(lage, versteckt) }
            .map { b -> if (b.kacheln.isEmpty()) b else b.copy(kacheln = b.kacheln.filter { it.geht(lage) && it !in versteckt }) }
    }

    @Composable
    fun darfAbhaken(): Boolean = app.konto.darfAbhaken

    @Composable
    fun farben(): WidgetFarben = WidgetFarben(app.einstellungen.darstellung, app.einstellungen.design)

    companion object {
        suspend fun laden(context: Context): WidgetQuelle {
            val app = context.applicationContext as FamilienZeit
            val kalender = app.kalender
            withTimeoutOrNull(10_000) { snapshotFlow { kalender.geladen }.first { it } }
            de.gamingdoodz.familienzeit.Absturzprotokoll.sicher("Widget-Wecker planen") { WidgetWecker.planen(context) }
            return WidgetQuelle(app)
        }

        /** Beispielfamilie für die Vorschau in der Widget-Auswahl. */
        fun beispiel(anzahl: Int = WidgetInhalt.TAGE): WidgetInhalt {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetInhalt.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true, anzahl = anzahl).copy(beispiel = false)
        }

        fun beispielHeute(): HeuteDaten {
            val jetzt = LocalDate.now().atTime(10, 0)
            val heute = jetzt.toLocalDate()
            return HeuteDaten(
                Beispieldaten.erzeugen(heute),
                einkauf = beispielArtikel(),
                aufgaben = listOf(Aufgabe("a1", "Tisch decken", listOf("max"), takt = AufgabenTakt.TAEGLICH, sterne = 1)),
                essen = listOf(
                    de.gamingdoodz.familienzeit.daten.Gericht("g1", heute, titel = "Nudeln mit Tomatensoße"),
                    de.gamingdoodz.familienzeit.daten.Gericht("g2", heute.plusDays(1), titel = "Kartoffelsuppe"),
                ),
                jetzt = jetzt,
            )
        }

        fun beispielMonat(): WidgetMonat {
            val heute = LocalDate.now()
            return WidgetMonat.erstellen(Beispieldaten.erzeugen(heute), YearMonth.from(heute), heute)
        }

        fun beispielEinkauf(): WidgetEinkauf = WidgetEinkauf.erstellen(beispielArtikel(), darfSchreiben = true)

        private fun beispielArtikel(): List<Artikel> =
            listOf("Milch" to "2 l", "Brot" to "", "Bananen" to "", "Käse" to "", "Nudeln" to "500 g", "Zahnpasta" to "")
                .mapIndexed { n, (t, m) -> Artikel("b$n", t, m, Einkauf.abteilungFuer(t).schluessel) } +
                Artikel("bx", "Eier", "10", Einkauf.KUEHL.schluessel, erledigt = true)

        fun beispielAufgaben(): WidgetAufgaben {
            val heute = LocalDate.now()
            val daten = Beispieldaten.erzeugen(heute)
            val a = listOf(
                Aufgabe("a1", "Zimmer aufräumen", listOf("lena"), takt = AufgabenTakt.TAEGLICH, sterne = 2),
                Aufgabe("a2", "Tisch decken", listOf("max"), takt = AufgabenTakt.TAEGLICH, sterne = 1),
                Aufgabe("a3", "Zähne putzen", listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH, sterne = 1),
                Aufgabe("a4", "Müll rausbringen", listOf("papa"), takt = AufgabenTakt.TAEGLICH),
            )
            val h = listOf(
                Haken("h1", "a3", "lena", heute, 1),
                Haken("h2", "a1", "lena", heute.minusDays(1), 2),
                Haken("h3", "a2", "max", heute.minusDays(1), 1),
            ).filter { Aufgaben.wochenbeginn(it.tag) == Aufgaben.wochenbeginn(heute) }
            return WidgetAufgaben.erstellen(daten, a, h, heute)
        }

        fun beispielCountdowns(): List<WidgetCountdown> {
            val heute = LocalDate.now()
            return WidgetCountdown.alle(Beispieldaten.erzeugen(heute), heute)
        }

        fun beispielPlaner(): WidgetPlaner {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetPlaner.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true).copy(beispiel = false)
        }

        fun beispielFamilie(): List<PersonNaechstes> {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetFamilie.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true)
        }
    }
}
