package de.gamingdoodz.familienzeit

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.konto.GeraetVerbindenInhalt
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

/** Bilder „Eine Person, zwei Geräte“: Start, Konto holen, Warnung bei gleichem Namen, QR-Code zum Verbinden (zg*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class ZweitesGeraetBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun start() = willkommen(Schritt.START, "zg1_start_hell", dunkel = false, ersterStart = true)
    @Test fun holenHell() = willkommen(Schritt.WIEDERHERSTELLEN, "zg2_konto_holen_hell", dunkel = false)
    @Test fun holenDunkel() = willkommen(Schritt.WIEDERHERSTELLEN, "zg2_konto_holen_dunkel", dunkel = true)
    @Test fun doppeltHell() = willkommen(Schritt.DOPPELT, "zg3_doppelt_hell", dunkel = false)
    @Test fun doppeltDunkel() = willkommen(Schritt.DOPPELT, "zg3_doppelt_dunkel", dunkel = true)

    @Test fun qrHell() = qr(false)
    @Test fun qrDunkel() = qr(true)

    private fun willkommen(schritt: Schritt, name: String, dunkel: Boolean, ersterStart: Boolean = false) {
        val konto = beispielKonto(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                WillkommenBildschirm(konto, start = schritt, onFertig = {}, onAbbrechen = if (ersterStart) null else ({}))
            }
        }
        warten(1500)
        foto(name)
    }

    private fun qr(dunkel: Boolean) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)) {
                    Box(contentAlignment = Alignment.Center) { GeraetVerbindenInhalt(BEISPIEL_CODE) {} }
                }
            }
        }
        warten(1500)
        foto("zg4_verbinden_${if (dunkel) "dunkel" else "hell"}")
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

    companion object {
        const val BEISPIEL_CODE = "K7PM-3QXR-ABCD-EFGH-JKLM-NPQR"

        /** Lena ist eben beigetreten, in der Familie gibt es schon eine Lena (ihr Handy). */
        fun beispielKonto(context: Context): Konto {
            context.getSharedPreferences("konto", Context.MODE_PRIVATE).edit().clear()
                .putString("nutzer", "neu").putString("name", "Lena")
                .putString("familie", "fam1").putString("familien_name", "Familie Sonnenschein")
                .putString("rolle", "erwachsener")
                .putString(
                    "mitglieder",
                    """[{"id":"kev","name":"Kev","role":"ersteller"},{"id":"alt","name":"Lena","role":"erwachsener"},{"id":"neu","name":"Lena","role":"erwachsener"}]""",
                )
                .commit()
            return Konto(context)
        }
    }
}
