package de.gamingdoodz.familienzeit

import android.app.Application
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.konto.Konto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hält Konto und Kalender für die ganze App (eins pro Handy). */
class FamilienZeit : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val konto: Konto by lazy { Konto(this) }
    val kalender: Kalender by lazy { Kalender(this, konto, scope) }
}
