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

    @Composable
    fun farben(): WidgetFarben = WidgetFarben(app.einstellungen.darstellung)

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

        fun beispielMonat(): WidgetMonat {
            val heute = LocalDate.now()
            return WidgetMonat.erstellen(Beispieldaten.erzeugen(heute), YearMonth.from(heute), heute)
        }

        fun beispielPlaner(): WidgetPlaner {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetPlaner.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true)
        }

        fun beispielFamilie(): List<PersonNaechstes> {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetFamilie.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true)
        }
    }
}
