package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenArt
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabeBearbeiten
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabenInhalt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Aufgaben für mehrere Personen (jeder / abwechselnd / gemeinsam), wie auf Kevs S25 Ultra. Dateien „mt_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class AufgabenTeilenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val daten = Beispieldaten.erzeugen(heute)
    private val aufgaben = listOf(
        Aufgabe("m", "Müll rausbringen", listOf("lena", "max"), tag = heute, takt = AufgabenTakt.WOECHENTLICH, sterne = 2, art = AufgabenArt.ABWECHSELND),
        Aufgabe("t", "Tisch decken", listOf("lena", "max"), tag = heute, takt = AufgabenTakt.TAEGLICH, sterne = 1, art = AufgabenArt.ABWECHSELND),
        Aufgabe("z", "Kinderzimmer aufräumen", listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH, sterne = 2, art = AufgabenArt.GEMEINSAM),
        Aufgabe("p", "Zähne putzen", listOf("lena", "max"), takt = AufgabenTakt.TAEGLICH, sterne = 1),
        Aufgabe("g", "Garage ausmisten", listOf("mama", "papa"), tag = heute, art = AufgabenArt.GEMEINSAM),
    )
    private val haken = listOf(Haken("h1", "p", "lena", heute, 1))

    private fun warten() { compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle() }

    @Test fun liste() {
        val dunkelZustand = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkelZustand.value, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AufgabenInhalt(
                        liste = Aufgaben.liste(aufgaben, haken, heute),
                        personen = daten.personen,
                        sterne = Aufgaben.sterneDerWoche(haken, heute),
                        heute = heute,
                        darfSchreiben = true,
                        nur = null,
                        onNur = {},
                        onZurueck = null,
                        onAbhaken = { _, _ -> },
                        onSpeichern = {},
                        onLoeschen = {},
                        onAufraeumen = {},
                    )
                }
            }
        }
        for (dunkel in listOf(false, true)) {
            dunkelZustand.value = dunkel
            warten()
            captureScreenRoboImage("build/bilder/mt_liste_${if (dunkel) "dunkel" else "hell"}.png")
        }
    }

    @Test fun bearbeitenAbwechselnd() = bearbeiten(aufgaben[0], "mt_abwechselnd_hell.png")

    @Test fun bearbeitenGemeinsam() = bearbeiten(aufgaben[2], "mt_gemeinsam_hell.png")

    private fun bearbeiten(a: Aufgabe, datei: String) {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AufgabeBearbeiten(a, daten.personen, heute, onSpeichern = {}, onLoeschen = {}, onAbbrechen = {})
                }
            }
        }
        warten()
        captureScreenRoboImage("build/bilder/$datei")
    }
}
