package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.ui.familie.ServerSichtBildschirm
import de.gamingdoodz.familienzeit.ui.familie.VerschluesselungKarte
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** „Was sieht der Server?“ und die Karte dazu unter Familie, wie auf Kevs S25 Ultra (384 dp, Schrift 115 %). Dateien „sv_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class ServerSichtBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun seite() {
        val lage = mutableStateOf(Tresor.Stand.BEREIT to false)
        compose.setContent {
            val (stand, dunkel) = lage.value
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                key(lage.value) { ServerSichtBildschirm(stand) {} }
            }
        }
        for ((name, neu) in listOf(
            "bereit_hell" to (Tresor.Stand.BEREIT to false),
            "bereit_dunkel" to (Tresor.Stand.BEREIT to true),
            "offen_hell" to (Tresor.Stand.OFFEN to false),
            "wartet_hell" to (Tresor.Stand.WARTET to false),
        )) {
            compose.runOnUiThread { lage.value = neu }
            warten()
            captureScreenRoboImage("build/bilder/sv_$name.png")
            compose.onNodeWithText("Alles genau in der Datenschutzerklärung").performScrollTo()
            warten()
            captureScreenRoboImage("build/bilder/sv_${name}_unten.png")
        }
    }

    @Test fun karte() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tresor.Stand.entries.forEach { VerschluesselungKarte(it) {} }
                    }
                }
            }
        }
        warten()
        captureScreenRoboImage("build/bilder/sv_karte_hell.png")
    }

    private fun warten() {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); compose.waitForIdle()
    }
}
