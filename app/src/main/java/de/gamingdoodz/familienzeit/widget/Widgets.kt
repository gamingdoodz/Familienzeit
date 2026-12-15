package de.gamingdoodz.familienzeit.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.snapshotFlow
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import de.gamingdoodz.familienzeit.Absturzprotokoll
import de.gamingdoodz.familienzeit.FamilienZeit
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
            snapshotFlow { Triple(kalender.daten, app.konto.darfSchreiben, app.einstellungen.darstellung) }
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
                val a = m.setWidgetPreviews(HeuteEmpfaenger::class)
                val b = m.setWidgetPreviews(WocheEmpfaenger::class)
                if (a == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS &&
                    b == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS
                ) {
                    speicher.edit().putLong(VORSCHAU, version).apply()
                }
            }
        }
    }

    companion object {
        private const val VORSCHAU = "vorschau_version"

        /** Alle Widgets neu zeichnen (nur wenn welche auf dem Startbildschirm liegen). */
        suspend fun aktualisieren(context: Context) {
            val m = GlanceAppWidgetManager(context)
            val heute = m.getGlanceIds(HeuteWidget::class.java)
            val woche = m.getGlanceIds(WocheWidget::class.java)
            if (heute.isEmpty() && woche.isEmpty()) {
                WidgetWecker.abbrechen(context)
                return
            }
            if (heute.isNotEmpty()) HeuteWidget().updateAll(context)
            if (woche.isNotEmpty()) WocheWidget().updateAll(context)
            WidgetWecker.planen(context)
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
