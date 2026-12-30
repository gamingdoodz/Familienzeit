package de.gamingdoodz.familienzeit.daten

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.gamingdoodz.familienzeit.FamilienZeit
import java.util.concurrent.TimeUnit

/**
 * Abgleich im Hintergrund, wenn eigene Änderungen noch warten (z. B. offline angelegt und App zugemacht).
 * Android startet ihn erst, wenn wieder Internet da ist. Kein regelmäßiges Abfragen, nur bei Bedarf.
 */
class AbgleichArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = de.gamingdoodz.familienzeit.Absturzprotokoll.sicher("Abgleich") {
        // Wartendes aller Familien auf dem Handy senden
        val ok = (applicationContext as FamilienZeit).alleKalender.map { it.abgleichen(nurSenden = true) }
        if (ok.all { it }) Result.success() else Result.retry()
    } ?: Result.retry()

    companion object {
        private const val NAME = "abgleich"

        /** [vonVorn]: ein schon wartender Auftrag beginnt neu, ohne die Pause aus früheren vergeblichen Versuchen. */
        fun planen(context: Context, vonVorn: Boolean = false) {
            val arbeit = OneTimeWorkRequestBuilder<AbgleichArbeit>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, if (vonVorn) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, arbeit)
        }
    }
}
