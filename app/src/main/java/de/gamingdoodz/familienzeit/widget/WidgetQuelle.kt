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

/** Liest für die Widgets den Kalender der App (dieselben Daten, kein eigener Serveraufruf). */
internal class WidgetQuelle private constructor(private val app: FamilienZeit) {

    /** Liest Zustand der App: ändert sich der Kalender, zeichnet sich das Widget neu. */
    @Composable
    fun inhalt(): WidgetInhalt = WidgetInhalt.erstellen(app.kalender.daten, LocalDateTime.now(), app.konto.darfSchreiben)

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
        fun beispiel(): WidgetInhalt {
            val jetzt = LocalDate.now().atTime(10, 0)
            return WidgetInhalt.erstellen(Beispieldaten.erzeugen(jetzt.toLocalDate()), jetzt, darfSchreiben = true).copy(beispiel = false)
        }
    }
}
