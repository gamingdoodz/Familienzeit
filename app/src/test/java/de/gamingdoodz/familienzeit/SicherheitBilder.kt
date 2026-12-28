package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitInhalt
import de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitsLage
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Einstellungen → „Sicherheit und Datenschutz“, auf einem hohen Bild (384 dp, Schrift 115 %). Dateien „si_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h1400dp-450dpi")
class SicherheitBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun seite() {
        val ruhig = SicherheitsLage(Tresor.Stand.BEREIT, stufe = 2, abos = emptyList(), bildschirme = emptyList())
        val lage = mutableStateOf(ruhig to false)
        compose.setContent {
            val (l, dunkel) = lage.value
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                key(lage.value) { SicherheitInhalt(l, onZurueck = {}, onWeg = {}) }
            }
        }
        for ((name, neu) in listOf(
            "ruhig_hell" to (ruhig to false),
            "alles_an_hell" to (SICHERHEIT_ALLES_AN to false),
            "alles_an_dunkel" to (SICHERHEIT_ALLES_AN to true),
            "bald_hell" to (ruhig.copy(stufe = 1) to false),
            "offen_hell" to (ruhig.copy(stand = Tresor.Stand.OFFEN, stufe = 1) to false),
        )) {
            compose.runOnUiThread { lage.value = neu }
            warten()
            captureScreenRoboImage("build/bilder/si_$name.png")
            compose.onNodeWithText("Datenschutzerklärung öffnen").performScrollTo()
            warten()
            captureScreenRoboImage("build/bilder/si_${name}_unten.png")
        }
    }

    private fun warten() {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); compose.waitForIdle()
    }
}
