package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.ui.sprache.PaketAnzeige
import de.gamingdoodz.familienzeit.ui.sprache.PaketZustand
import de.gamingdoodz.familienzeit.ui.sprache.SprachInhalt
import de.gamingdoodz.familienzeit.ui.sprache.SprachZustand
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/** Bilder „Termin per Sprache ohne Google“: Angebot Sprachpaket, Laden, Fehler (sp*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class SprachpaketBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun angebotHell() = zeige(false, SprachZustand.OHNE, PaketAnzeige(PaketZustand.FEHLT), null, "sp1_angebot_hell")

    @Test fun angebotDunkel() = zeige(true, SprachZustand.OHNE, PaketAnzeige(PaketZustand.FEHLT), null, "sp1_angebot_dunkel")

    @Test fun laedtHell() = zeige(false, SprachZustand.OHNE, PaketAnzeige(PaketZustand.LAEDT, 0.42f), null, "sp2_laedt_hell")

    @Test fun ohneInternetHell() = zeige(
        false,
        SprachZustand.FEHLER,
        PaketAnzeige(PaketZustand.FEHLT),
        "Die Spracherkennung braucht gerade Internet. Du kannst den Satz auch tippen.",
        "sp3_ohne_internet_hell",
    )

    @Test fun hoertHell() = zeige(false, SprachZustand.HOERT, null, null, "sp4_hoert_hell")

    private fun zeige(dunkel: Boolean, zustand: SprachZustand, paket: PaketAnzeige?, fehler: String?, name: String) {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    SprachInhalt(
                        zustand = zustand,
                        pegel = 0.5f,
                        teilText = "Morgen fünfzehn Uhr Turnen Lena",
                        text = "",
                        onText = {},
                        fehler = fehler,
                        ergebnis = null,
                        daten = bsp,
                        onMikro = {},
                        onEintragen = {},
                        onAnpassen = {},
                        paket = paket,
                    )
                }
            }
        }
        warten(1500)
        captureScreenRoboImage("build/bilder/sprachpaket/$name.png")
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
}
