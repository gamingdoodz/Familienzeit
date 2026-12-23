package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.familie.BildschirmeKarte
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Karte „Am PC und an der Wand“: Die Web-Adresse darf auch bei großer Schrift nicht mitten im Wort umbrechen. Dateien „wa_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class WebAdresseBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun karte() {
        val konto = Konto(compose.activity)
        val schrift = mutableStateOf(1.15f)
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = schrift.value) {
                key(schrift.value) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.padding(20.dp)) { BildschirmeKarte(konto) }
                    }
                }
            }
        }
        for ((name, wert) in listOf("normal" to 1.15f, "gross" to 1.6f)) {
            compose.runOnUiThread { schrift.value = wert }
            compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); compose.waitForIdle()
            captureScreenRoboImage("build/bilder/wa_$name.png")
        }
    }
}
