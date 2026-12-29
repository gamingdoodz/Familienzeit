package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.daten.TerminAuswahlBildschirm
import de.gamingdoodz.familienzeit.ui.kalender.TeilenInhalt
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetailsInhalt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** Teilen im Termin, wie auf Kevs S25 Ultra (384 dp, Schrift 115 %). Dateien „te_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class TeilenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val fest = Termin(
        "fest", "Sommerfest", heute.plusDays(3), von = LocalTime.of(15, 0), bis = LocalTime.of(18, 0),
        personen = listOf("lena"), ort = "Kita Sonnenblume",
    )
    private val daten = Beispieldaten.erzeugen(heute).let { b ->
        val spiele = (1L..3L).map { Termin("sp$it", "Fußballspiel", heute.plusDays(it * 7 - 3), von = LocalTime.of(10, 30), personen = listOf("lena")) }
        Kalenderdaten(b.personen, b.termine + spiele + fest)
    }

    @Test fun hell() = alle(false)
    @Test fun dunkel() = alle(true)

    private fun alle(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        // Mit WhatsApp, wie auf den meisten Handys
        val pm = Shadows.shadowOf(RuntimeEnvironment.getApplication().packageManager)
        val start = android.content.ComponentName("com.whatsapp", "com.whatsapp.Main")
        pm.addActivityIfNotPresent(start)
        pm.addIntentFilterForActivity(
            start,
            android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply { addCategory(android.content.Intent.CATEGORY_LAUNCHER) },
        )
        var nr by mutableStateOf(0)
        var seite by mutableStateOf<@Composable () -> Unit>({})
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { key(nr) { seite() } }
            }
        }
        fun zeige(name: String, inhalt: @Composable () -> Unit) {
            compose.runOnUiThread { seite = inhalt; nr++ }
            foto(name, m)
        }
        zeige("1_termin") { TerminDetailsInhalt(fest, daten, onBearbeiten = {}, modifier = Modifier.padding(20.dp)) }
        zeige("2_teilen") { TeilenInhalt(fest, daten, onSeite = {}, onFertig = {}, modifier = Modifier.padding(20.dp)) }
        compose.onNodeWithText("QR-Code").performClick()
        foto("3_qr", m)
        zeige("4_kalenderdatei") { TerminAuswahlBildschirm(daten, "fest", onZurueck = {}) }
        compose.onNode(hasSetTextAction()).performTextInput("Fußballspiel")
        compose.onNodeWithText("Alle 3 ankreuzen").performClick()
        compose.onNodeWithText("4 Termine teilen").assertExists()
        foto("5_angekreuzt", m)
    }

    private fun foto(name: String, m: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/te_${name}_$m.png")
    }
}
