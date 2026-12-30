package de.gamingdoodz.familienzeit.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.snapshotFlow
import android.appwidget.AppWidgetManager
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlin.reflect.KClass
import androidx.glance.appwidget.updateAll
import de.gamingdoodz.familienzeit.Absturzprotokoll
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.R
import de.gamingdoodz.familienzeit.daten.Kalender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Hält die Widgets aktuell, ohne Akku zu kosten:
 * - kein regelmäßiges Abfragen und kein eigener Serveraufruf,
 * - neu gezeichnet wird, wenn sich der Kalender in der App ändert (eigene Änderung oder Abgleich),
 * - sonst nur dann, wenn sich von selbst etwas ändert (Termin beginnt oder endet, neuer Tag).
 *   Dafür steht ein Wecker, der das Handy nicht aufweckt ([WidgetWecker]).
 */
class Widgets(private val app: FamilienZeit, private val scope: CoroutineScope) {

    @OptIn(FlowPreview::class)
    fun start(kalender: Kalender) {
        scope.launch {
            snapshotFlow {
                listOf(
                    kalender.daten, app.konto.darfSchreiben, app.einstellungen.darstellung, app.einstellungen.design,
                    kalender.einkauf, kalender.aufgaben, kalender.haken, app.einstellungen.aus, app.einstellungen.geburtstagCountdown, app.einstellungen.wochenstart,
                    kalender.essen, kalender.infos, kalender.umfragen.liste, kalender.zettel, app.einstellungen.startseite, app.einstellungen.gestaltung,
                )
            }
                .distinctUntilChanged()
                .debounce(800)
                .collect { if (kalender.geladen) Absturzprotokoll.sicher("Widgets") { aktualisieren(app) } }
        }
        vorschauenSetzen()
    }

    /** Vorschau in der Widget-Auswahl (ab Android 15), einmal pro App-Version. */
    private fun vorschauenSetzen() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val speicher = app.getSharedPreferences("widgets", Context.MODE_PRIVATE)
        val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode }.getOrDefault(0L)
        if (speicher.getLong(VORSCHAU, -1L) == version) return
        scope.launch {
            runCatching {
                val m = GlanceAppWidgetManager(app)
                val alle = ALLE.map { m.setWidgetPreviews(it.empfaenger) }
                if (alle.all { it == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS }) {
                    speicher.edit().putLong(VORSCHAU, version).apply()
                }
            }
        }
    }

    /** Ein Widget-Typ: Empfänger (steht im Manifest), wie er in der Auswahl heißt und aussieht, und das Widget selbst. */
    class Art(
        val empfaenger: KClass<out GlanceAppWidgetReceiver>,
        @param:StringRes val name: Int,
        @param:StringRes val beschreibung: Int,
        @param:DrawableRes val bild: Int,
        val widget: () -> GlanceAppWidget,
    ) {
        val klasse: Class<out GlanceAppWidget> by lazy { widget()::class.java }
    }

    companion object {
        private const val VORSCHAU = "vorschau_version"

        /** Alle Widgets der App. Neue hier eintragen. */
        val ALLE = listOf(
            Art(HeuteSeiteEmpfaenger::class, R.string.widget_heute_seite_name, R.string.widget_heute_seite_beschreibung, R.drawable.widget_vorschau_heute_seite) { HeuteSeiteWidget() },
            Art(KnoepfeEmpfaenger::class, R.string.widget_knoepfe_name, R.string.widget_knoepfe_beschreibung, R.drawable.widget_vorschau_knoepfe) { KnoepfeWidget() },
            Art(HeuteEmpfaenger::class, R.string.widget_heute_name, R.string.widget_heute_beschreibung, R.drawable.widget_vorschau_heute) { HeuteWidget() },
            Art(WocheEmpfaenger::class, R.string.widget_woche_name, R.string.widget_woche_beschreibung, R.drawable.widget_vorschau_woche) { WocheWidget() },
            Art(MonatEmpfaenger::class, R.string.widget_monat_name, R.string.widget_monat_beschreibung, R.drawable.widget_vorschau_monat) { MonatWidget() },
            Art(TermineEmpfaenger::class, R.string.widget_termine_name, R.string.widget_termine_beschreibung, R.drawable.widget_vorschau_termine) { TermineWidget() },
            Art(FamilieEmpfaenger::class, R.string.widget_familie_name, R.string.widget_familie_beschreibung, R.drawable.widget_vorschau_familie) { FamilieWidget() },
            Art(PlanerEmpfaenger::class, R.string.widget_planer_name, R.string.widget_planer_beschreibung, R.drawable.widget_vorschau_planer) { PlanerWidget() },
            Art(EinkaufEmpfaenger::class, R.string.widget_einkauf_name, R.string.widget_einkauf_beschreibung, R.drawable.widget_vorschau_einkauf) { EinkaufWidget() },
            Art(AufgabenEmpfaenger::class, R.string.widget_aufgaben_name, R.string.widget_aufgaben_beschreibung, R.drawable.widget_vorschau_aufgaben) { AufgabenWidget() },
            Art(CountdownEmpfaenger::class, R.string.widget_countdown_name, R.string.widget_countdown_beschreibung, R.drawable.widget_vorschau_countdown) { CountdownWidget() },
        )

        /** Alle Widgets neu zeichnen (nur wenn welche auf dem Startbildschirm liegen). */
        suspend fun aktualisieren(context: Context) {
            val m = GlanceAppWidgetManager(context)
            val belegt = ALLE.filter { m.getGlanceIds(it.klasse).isNotEmpty() }
            if (belegt.isEmpty()) {
                WidgetWecker.abbrechen(context)
                return
            }
            // Design kann mit der Jahreszeit wechseln, auch ohne dass die App geöffnet wird
            (context.applicationContext as? FamilienZeit)?.einstellungen?.jahreszeitPruefen()
            belegt.forEach { it.widget().updateAll(context) }
            WidgetWecker.planen(context)
        }

        /** Nur dieses eine Widget neu zeichnen (nach Blättern oder Einrichten). */
        suspend fun neuZeichnen(context: Context, id: GlanceId) {
            artVon(context, id)?.widget?.invoke()?.update(context, id)
        }

        /** Welcher Widget-Typ hinter der id steckt (über den Empfänger im Manifest). */
        fun artVon(context: Context, id: GlanceId): Art? {
            val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
            return artVon(context, nr)
        }

        fun artVon(context: Context, nr: Int): Art? {
            val name = AppWidgetManager.getInstance(context).getAppWidgetInfo(nr)?.provider?.className ?: return null
            return ALLE.firstOrNull { it.empfaenger.java.name == name }
        }
    }
}

/**
 * Wecker für die Widgets: zum nächsten Beginn oder Ende eines Termins heute, sonst kurz nach Mitternacht.
 * Weckt das Handy nicht auf (RTC), sondern kommt, sobald das Handy ohnehin wach ist.
 * Auch bei Zeitumstellung, neuer Zeitzone oder Sprache.
 */
class WidgetWecker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ergebnis = goAsync()
        MainScope().launch(Absturzprotokoll.auffangen) {
            try {
                withTimeoutOrNull(8_000) { Absturzprotokoll.sicher("Widget-Wecker") { Widgets.aktualisieren(context) } }
            } finally {
                ergebnis.finish()
            }
        }
    }

    companion object {
        private const val AKTION = "de.gamingdoodz.familienzeit.WIDGET_AKTUALISIEREN"

        fun planen(context: Context) {
            val app = context.applicationContext as FamilienZeit
            val wann = WidgetInhalt.naechsteAenderung(app.kalender.daten, LocalDateTime.now())
            val millis = wann.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.set(AlarmManager.RTC, millis, absicht(context))
        }

        fun abbrechen(context: Context) {
            context.getSystemService(AlarmManager::class.java)?.cancel(absicht(context))
        }

        private fun absicht(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, WidgetWecker::class.java).setAction(AKTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
