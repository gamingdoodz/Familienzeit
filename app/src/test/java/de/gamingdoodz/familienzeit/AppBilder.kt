package de.gamingdoodz.familienzeit

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Erzeugt Bilder aller Ansichten in Hell und Dunkel, ohne Handy.
 * Läuft im Workflow "Bilder", die PNGs landen in app/build/bilder.
 * Größe 1200 x 2400 (Seitenverhältnis 1:2), passt auch für den Play Store.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w400dp-h800dp-xxhdpi")
class AppBilder {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun hell() = alleAnsichten(dunkel = false)

    @Test fun dunkel() = alleAnsichten(dunkel = true)

    private fun alleAnsichten(dunkel: Boolean) {
        val modus = if (dunkel) "dunkel" else "hell"
        // Uhr anhalten: die Jetzt-Linie läuft sonst endlos weiter.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                FamilienZeitApp(Einstellungen(compose.activity))
            }
        }
        warten()
        foto("1_woche_$modus")

        reiter("Tag").performClick(); warten()
        foto("2_tag_$modus")

        reiter("Monat").performClick(); warten()
        foto("3_monat_$modus")

        reiter("Liste").performClick(); warten()
        foto("4_liste_$modus")

        compose.onNodeWithContentDescription("Einstellungen").performClick(); warten()
        foto("6_einstellungen_$modus")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        warten()

        // Termin-Details zuletzt, sie liegen in einem eigenen Fenster.
        compose.onAllNodesWithText("Kinderarzt").onFirst().performClick(); warten(1500)
        foto("5_termin_$modus")
    }

    private fun reiter(name: String): SemanticsNodeInteraction =
        compose.onNode(hasText(name) and isSelectable())

    private fun warten(ms: Long = 1000) {
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    private fun foto(name: String) {
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
