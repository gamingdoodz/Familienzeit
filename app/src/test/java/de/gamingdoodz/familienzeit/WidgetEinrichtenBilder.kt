package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.widget.Ansicht
import de.gamingdoodz.familienzeit.widget.Einrichten
import de.gamingdoodz.familienzeit.widget.Wahl
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Bild vom Einrichten eines Widgets, in der Größe von Kevs Handy (384 dp, Schrift 115 %). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class WidgetEinrichtenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun hell() = einrichten(dunkel = false, "h_w_einrichten_hell")

    @Test fun dunkel() = einrichten(dunkel = true, "h_w_einrichten_dunkel")

    @Test fun countdown() {
        val heute = LocalDate.now()
        val countdowns = de.gamingdoodz.familienzeit.widget.WidgetCountdown.alle(Beispieldaten.erzeugen(heute), heute)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Einrichten(art = de.gamingdoodz.familienzeit.widget.EinrichtArt.COUNTDOWN, start = Wahl(), personen = emptyList(), countdowns = countdowns) {}
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/h_w_einrichten_countdown.png")
    }

    @Test fun knoepfe() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Einrichten(art = de.gamingdoodz.familienzeit.widget.EinrichtArt.KNOEPFE, start = Wahl(), personen = emptyList(), kacheln = de.gamingdoodz.familienzeit.widget.KnoepfeWidget.WAEHLBAR) {}
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/h_w_einrichten_knoepfe.png")
    }

    @Test fun auswahl() {
        compose.setContent { FamilienZeitTheme(dunkel = false) { androidx.compose.material3.Surface { de.gamingdoodz.familienzeit.ui.gestalten.WidgetListe {} } } }
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/h_w_auswahl.png")
    }

    private fun einrichten(dunkel: Boolean, name: String) {
        val personen = Beispieldaten.erzeugen(LocalDate.now()).personen
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Einrichten(start = Wahl(ansicht = Ansicht.WOCHE, person = "lena"), personen = personen) {}
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/$name.png")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Max"))
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/${name}_2.png")
    }
}
