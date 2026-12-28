package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.konto.Einladung
import de.gamingdoodz.familienzeit.konto.EinladungsVorschau
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.familie.EinladenBildschirm
import de.gamingdoodz.familienzeit.ui.familie.EinladungsKarte
import de.gamingdoodz.familienzeit.ui.familie.QrGross
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WillkommenBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import de.gamingdoodz.familienzeit.ui.scanner.ErsatzScannerOberflaeche
import de.gamingdoodz.familienzeit.ui.scanner.ScannerZustand
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.Duration
import java.time.Instant

/** Bilder „Per QR-Code beitreten“: Einladung zeigen, groß zeigen, Beitreten mit Scannen, eigener Scanner (q*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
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

    /** Einladung aus dem Link erkannt: kein Code mehr, nur noch der Name. */
    @Test fun beitretenErkannt() {
        val konto = Konto(compose.activity)
        konto.offeneEinladung = "K7PM3QXR"
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                WillkommenBildschirm(
                    konto, start = Schritt.BEITRETEN, onFertig = {}, onAbbrechen = {},
                    vorschauLaden = { EinladungsVorschau("Familie Sonnenschein", "Papa", Rolle.ERWACHSENER, 2, null) },
                )
            }
        }
        warten(1500)
        warten(1500)
        foto("q6_beitreten_erkannt")
        compose.onNodeWithText("Familie Sonnenschein beitreten").assertExists()
        compose.onNodeWithText("Code oder Link einfügen").assertDoesNotExist()
        compose.onNodeWithText("Beitreten").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextInput("Lena")
        warten()
        compose.onNodeWithText("Beitreten").assertIsEnabled()
        // Zurück zur Code-Eingabe
        compose.onNodeWithText("Anderer Code").performScrollTo().performClick()
        warten()
        compose.onNodeWithText("Code oder Link einfügen").assertExists()
    }

    /** Gründen: der eigene Name reicht, die Familie braucht noch keinen. */
    @Test fun gruendenNurMitName() {
        val konto = Konto(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                WillkommenBildschirm(konto, start = Schritt.GRUENDEN, onFertig = {}, onAbbrechen = {})
            }
        }
        warten(1500)
        val knopf = compose.onNode(hasText("Familie gründen") and hasClickAction())
        knopf.assertIsNotEnabled()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Lena")
        warten()
        knopf.assertIsEnabled()
        foto("q7_gruenden")
    }

    @Test fun einladen() {
        val konto = Konto(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                EinladenBildschirm(konto, onZurueck = {}, einladungenLaden = { listOf(einladung) })
            }
        }
        warten(2000)
        foto("q8_einladen")
    }

    /** Eigener Scanner ohne Google-Dienste (z. B. Jolla): Kamera läuft, Code im Rahmen. */
    @Test fun ersatzScanner() {
        compose.setContent {
            FamilienZeitTheme(dunkel = true) {
                ErsatzScannerOberflaeche(ScannerZustand.KAMERA, vorschau = { UnechtesKamerabild() }, onErlauben = {}, onSchliessen = {})
            }
        }
        warten(800)
        foto("q4_ersatz_scanner")
    }

    @Test fun ersatzScannerKameraErlauben() {
        compose.setContent {
            FamilienZeitTheme(dunkel = true) {
                ErsatzScannerOberflaeche(ScannerZustand.ABGELEHNT, vorschau = {}, onErlauben = {}, onSchliessen = {})
            }
        }
        warten(800)
        foto("q5_ersatz_kamera_erlauben")
    }

    /** Statt Kamera: Tisch mit einem Handy, das den Einladungs-QR-Code zeigt. */
    @Composable
    private fun UnechtesKamerabild() {
        val matrix = remember {
            QRCodeWriter().encode("https://familienzeit-app.duckdns.org/e/K7PM3QXR", BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6B5B4B), Color(0xFF3E342B))))
            val s = size.minDimension * 0.62f
            val links = (size.width - s) / 2f
            val oben = (size.height - s) / 2f - size.height * 0.06f
            drawRoundRect(Color(0xFF1C1C1E), Offset(links - s * 0.12f, oben - s * 0.25f), Size(s * 1.24f, s * 1.6f), CornerRadius(s * 0.1f))
            drawRect(Color(0xFFF4F4F4), Offset(links, oben), Size(s, s))
            val rand = s * 0.08f
            val zelle = (s - 2 * rand) / matrix.width
            for (j in 0 until matrix.height) for (i in 0 until matrix.width) if (matrix[i, j]) {
                drawRect(Color(0xFF111111), Offset(links + rand + i * zelle, oben + rand + j * zelle), Size(zelle + 0.5f, zelle + 0.5f))
            }
        }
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
