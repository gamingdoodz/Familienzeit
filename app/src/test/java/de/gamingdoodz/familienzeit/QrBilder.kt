package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Einladung
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.familie.EinladungsKarte
import de.gamingdoodz.familienzeit.ui.familie.QrGross
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WillkommenBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.Duration
import java.time.Instant

/** Bilder „Per QR-Code beitreten“: Einladung zeigen, groß zeigen, Beitreten mit Scannen (q*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class QrBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val einladung = Einladung("x", "K7PM3QXR", Rolle.ERWACHSENER, Instant.now().plus(Duration.ofHours(47)), null, null)

    @Test fun karte() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(20.dp)) { EinladungsKarte(einladung, Rolle.ERWACHSENER, laeuft = false) }
                }
            }
        }
        warten(2000)
        foto("q1_einladung_hell")
    }

    @Test fun gross() {
        compose.setContent {
            FamilienZeitTheme(dunkel = true) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    QrGross(einladung, Rolle.ERWACHSENER) {}
                }
            }
        }
        warten(1500)
        foto("q2_gross_dunkel")
    }

    @Test fun beitretenHell() = beitreten(false)

    @Test fun beitretenDunkel() = beitreten(true)

    private fun beitreten(dunkel: Boolean) {
        val konto = Konto(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                WillkommenBildschirm(konto, start = Schritt.BEITRETEN, onFertig = {}, onAbbrechen = {})
            }
        }
        warten(1500)
        foto("q3_beitreten_${if (dunkel) "dunkel" else "hell"}")
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) {
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
