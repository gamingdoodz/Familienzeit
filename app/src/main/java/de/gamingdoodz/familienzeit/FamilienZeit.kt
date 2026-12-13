package de.gamingdoodz.familienzeit

import android.app.Application
import de.gamingdoodz.familienzeit.konto.Konto

/** Hält das Konto für die ganze App (eins pro Handy). */
class FamilienZeit : Application() {
    val konto: Konto by lazy { Konto(this) }
}
