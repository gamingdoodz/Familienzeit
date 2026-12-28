package de.gamingdoodz.familienzeit.benachrichtigung

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Lage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Sieht im Hintergrund etwa alle 15 Minuten nach, ob jemand aus der Familie etwas geändert hat.
 * Ersatz für Push über Firebase: kein laufender Dienst, Android bündelt den Aufruf mit anderen Apps
 * und startet ihn nur mit Internet und nicht bei fast leerem Akku. Der Abruf ist winzig, wenn nichts passiert ist.
 * Die Serverabsprache wird beachtet: bei "sparsam" höchstens stündlich, bei "pause" gar nicht.
 */
class NachsehenArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        de.gamingdoodz.familienzeit.Absturzprotokoll.sicher("Nachsehen") { nachsehen() } ?: Result.success()

    private suspend fun nachsehen(): Result {
        val app = applicationContext as FamilienZeit
        val haupt = app.kalender
        // Alle Familien auf dem Handy (meist eine); die angezeigte ist offen ohnehin aktuell
        for (kalender in app.alleKalender) {
            if (kalender.konto.familieId == null && kalender.konto.gesperrtIn == null && kalender.konto.wartetAuf == null) continue
            withTimeoutOrNull(10_000) { snapshotFlow { kalender.geladen }.first { it } }
            if (kalender === haupt && kalender.sichtbar) continue
            val seit = kalender.zuletzt?.let { Duration.between(it, Instant.now()) }
            val frisch = when (kalender.lage) {
                Lage.PAUSE -> seit != null && seit < Duration.ofHours(6)
                Lage.SPARSAM -> seit != null && seit < Duration.ofMinutes(55)
                Lage.FREI -> seit != null && seit < Duration.ofMinutes(10)
            }
            if (frisch) continue
            // Fehler (offline, Störung) sind kein Grund für Wiederholungen: der nächste Lauf kommt von selbst
            kalender.abgleichen(vonHand = kalender.lage == Lage.PAUSE)
        }
        app.benachrichtigungen.aenderungenPruefen()
        // Wie ein Wecker-Klingeln: holt Abend-/Morgen-Hinweis nach, falls das Handy den Wecker
        // verschluckt hat (z. B. Samsung-Akkusparen), und stellt den nächsten Wecker
        app.benachrichtigungen.klingeln()
        // Neues von der Familie gleich in den Google Kalender (falls die Spiegelung an ist)
        runCatching { app.spiegel.jetzt() }
        return Result.success()
    }

    companion object {
        private const val NAME = "nachsehen"

        fun einrichten(context: Context, an: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!an) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val arbeit = PeriodicWorkRequestBuilder<NachsehenArbeit>(15, TimeUnit.MINUTES, 5, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .build()
            // UPDATE: stellt bestehende Pläne (vorher 30 Minuten) um, ohne den laufenden Takt neu zu starten
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, arbeit)
        }
    }
}
