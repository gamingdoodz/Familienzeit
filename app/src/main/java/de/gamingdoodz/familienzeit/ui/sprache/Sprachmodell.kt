package de.gamingdoodz.familienzeit.ui.sprache

import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.daten.LadbaresPaket
import java.io.File

/**
 * Deutsches Sprachpaket für Handys ohne eigene Spracherkennung (z. B. ohne Google-Dienste).
 * Wird nur auf Wunsch einmal geladen (rund 46 MB, entpackt 95 MB, Vosk-Modell, Apache 2.0) und liegt dann in der App.
 * Danach läuft die Erkennung komplett auf dem Handy, ohne Internet. Es wird nichts hochgeladen:
 * der Download kommt vom eigenen Server (Workflow „Lieferung“, Quelle ist der Release „sprachmodell-de“).
 */
object Sprachmodell : LadbaresPaket(
    ordnerName = "sprachmodell",
    inhalt = "vosk-model-small-de-0.15",
    adresse = "https://${BuildConfig.WEB_HOST}/laden/vosk-model-small-de-0.15.zip",
    sha256 = "b7e53c90b1f0a38456f4cd62b366ecd58803cd97cd42b06438e2c131713d5e43",
    groesseMb = 46,
    platzMb = 150,
    bezeichnung = "Das Sprachpaket",
) {
    const val GROESSE_MB = 46

    override fun vollstaendig(ziel: File) = File(ziel, "conf").isDirectory
}
