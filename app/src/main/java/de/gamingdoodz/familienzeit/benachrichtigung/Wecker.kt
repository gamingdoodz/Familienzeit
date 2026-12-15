package de.gamingdoodz.familienzeit.benachrichtigung

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.gamingdoodz.familienzeit.Absturzprotokoll
import de.gamingdoodz.familienzeit.FamilienZeit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/**
 * Der eine Wecker der App: klingelt zum nächsten Erinnerungszeitpunkt. Stellt sich außerdem nach
 * Neustart, App-Update und Zeit- oder Zeitzonenwechsel neu. Und nimmt "In 10 Min. erinnern" entgegen.
 */
class Wecker : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FamilienZeit ?: return
        val ergebnis = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + Absturzprotokoll.auffangen).launch {
            // Android gibt einem Empfänger nur wenige Sekunden: lieber abbrechen als hängen (sonst „App reagiert nicht“).
            // Fehler werden festgehalten statt die App abstürzen zu lassen.
            try {
                withTimeoutOrNull(8_000) {
                    Absturzprotokoll.sicher("Wecker ${intent.action}") {
                        // Kalender laden startet auch die Benachrichtigungen
                        app.kalender
                        val b = app.benachrichtigungen
                        when (intent.action) {
                            SCHLUMMERN -> b.schlummern(
                                id = intent.getIntExtra(ID, 0),
                                termin = intent.getStringExtra(TERMIN) ?: return@sicher,
                                tag = intent.getStringExtra(TAG)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                                schluessel = intent.getStringExtra(SCHLUESSEL) ?: return@sicher,
                            )
                            else -> b.klingeln()
                        }
                    }
                }
            } finally {
                ergebnis.finish()
            }
        }
    }

    companion object {
        const val KLINGELN = "de.gamingdoodz.familienzeit.KLINGELN"
        const val SCHLUMMERN = "de.gamingdoodz.familienzeit.SCHLUMMERN"
        const val ID = "id"
        const val TERMIN = "termin"
        const val TAG = "tag"
        const val SCHLUESSEL = "schluessel"
    }
}
