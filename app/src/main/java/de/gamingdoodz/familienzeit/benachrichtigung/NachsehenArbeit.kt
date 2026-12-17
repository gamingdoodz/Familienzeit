package de.gamingdoodz.familienzeit.benachrichtigung

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.workDataOf
import de.gamingdoodz.familienzeit.R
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
 * Kommt ein Wecksignal ([SofortDienst], ntfy), läuft sie sofort einmal ([sofort]) und gleicht alle Familien ab,
 * auch die gerade angezeigte (dann steht das Neue gleich im offenen Kalender).
 */
class NachsehenArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        de.gamingdoodz.familienzeit.Absturzprotokoll.sicher("Nachsehen") { nachsehen() } ?: Result.success()

    private suspend fun nachsehen(): Result {
        val app = applicationContext as FamilienZeit
        val haupt = app.kalender
        val sofort = inputData.getBoolean(SOFORT, false)
        // Alle Familien auf dem Handy (meist eine); die angezeigte ist offen ohnehin aktuell
        for (kalender in app.alleKalender) {
            if (kalender.konto.familieId == null) continue
            withTimeoutOrNull(10_000) { snapshotFlow { kalender.geladen }.first { it } }
            if (sofort) {
                kalender.abgleichen()
                continue
            }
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
        if (sofort) {
            runCatching { app.spiegel.jetzt() }
            return Result.success()
        }
        // Wie ein Wecker-Klingeln: holt Abend-/Morgen-Hinweis nach, falls das Handy den Wecker
        // verschluckt hat (z. B. Samsung-Akkusparen), und stellt den nächsten Wecker
        app.benachrichtigungen.klingeln()
        // Neues von der Familie gleich in den Google Kalender (falls die Spiegelung an ist)
        runCatching { app.spiegel.jetzt() }
        return Result.success()
    }

    /** Nur für Android vor 12: eilige Arbeit läuft dort kurz als Vordergrund-Dienst mit leiser Benachrichtigung. */
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm?.getNotificationChannel(KANAL_ABGLEICH) == null) {
            nm?.createNotificationChannel(NotificationChannel(KANAL_ABGLEICH, "Abgleich", NotificationManager.IMPORTANCE_MIN))
        }
        val n = NotificationCompat.Builder(applicationContext, KANAL_ABGLEICH)
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle("Neues aus der Familie wird geholt")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .build()
        return ForegroundInfo(ID_ABGLEICH, n)
    }

    companion object {
        private const val NAME = "nachsehen"
        private const val NAME_SOFORT = "nachsehen_sofort"
        private const val SOFORT = "sofort"
        private const val KANAL_ABGLEICH = "abgleich"
        private const val ID_ABGLEICH = 4711

        /** Wecksignal bekommen: gleich abgleichen (mehrere Signale hintereinander laufen nacheinander). */
        fun sofort(context: Context) {
            val arbeit = OneTimeWorkRequestBuilder<NachsehenArbeit>()
                .setInputData(workDataOf(SOFORT to true))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME_SOFORT, ExistingWorkPolicy.APPEND_OR_REPLACE, arbeit)
        }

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
