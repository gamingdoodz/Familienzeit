package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.DropdownMenu
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.theme.designFaktor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Bei kleiner Schrift schrumpft das ganze Design mit, auch in Dialogen und Menüs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class MitschrumpfenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun zurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun faktor() {
        assertEquals(1f, designFaktor(1f, 1f), 0.001f)
        assertEquals(1f, designFaktor(2f, 1.3f), 0.001f)
        assertEquals(1f, designFaktor(1.15f, 1f), 0.001f)
        assertEquals(0.88f, designFaktor(1f, 0.88f), 0.001f)
        // „Klein“ wirkt auch bei großer Handyschrift
        assertEquals(0.88f, designFaktor(1.15f, 0.88f), 0.001f)
        assertEquals(0.85f, designFaktor(0.85f, 1f), 0.001f)
        // „Groß“ in der App hebt die kleine Handyschrift nicht auf
        assertEquals(0.85f, designFaktor(0.85f, 1.15f), 0.001f)
        assertEquals(0.8f, designFaktor(0.8f, 0.88f), 0.001f)
    }

    private data class Mass(val dp: Float, val sp: Float, val breite: Int)

    /** Größen von 100 dp und 100 sp in Pixeln auf der Seite, im Dialog und im Menü. */
    private fun messen(handy: Float, app: Float): Map<String, Mass> {
        RuntimeEnvironment.setFontScale(handy)
        val werte = mutableMapOf<String, Mass>()
        @Composable fun Messen(wo: String) {
            val d = LocalDensity.current
            werte[wo] = Mass(d.density * 100, d.density * d.fontScale * 100, LocalConfiguration.current.screenWidthDp)
        }
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = app) {
                Messen("Seite")
                AlertDialog(onDismissRequest = {}, confirmButton = { Messen("Knopf") }, text = { Messen("Dialog"); Text("Text") })
                DropdownMenu(expanded = true, onDismissRequest = {}) { Messen("Menü"); Text("Punkt") }
            }
        }
        compose.waitForIdle()
        return werte
    }

    private fun pruefen(handy: Float, app: Float, design: Float) {
        val dichte = compose.activity.resources.displayMetrics.density
        val werte = messen(handy, app)
        assertEquals(setOf("Seite", "Knopf", "Dialog", "Menü"), werte.keys)
        werte.forEach { (wo, m) ->
            assertEquals("$wo: Abstände", dichte * design * 100, m.dp, 0.5f)
            assertEquals("$wo: Schrift", dichte * handy * app * 100, m.sp, 0.5f)
            assertEquals("$wo: Breite", 384 / design, m.breite.toFloat(), 1f)
        }
    }

    @Test fun kleinInDerApp() = pruefen(1f, 0.88f, 0.88f)
    @Test fun kleinBeiGrosserHandyschrift() = pruefen(1.15f, 0.88f, 0.88f)
    @Test fun kleineHandyschrift() = pruefen(0.85f, 1f, 0.85f)
    @Test fun normalBleibt() = pruefen(1.15f, 1f, 1f)

    /** Beim Umstellen der Schrift bleibt die App, wo sie ist (offene Seite, Eingaben). */
    @Test fun umstellenFaengtNichtVonVornAn() {
        val schrift = mutableStateOf(1f)
        var anfaenge = 0
        compose.setContent { FamilienZeitTheme(dunkel = false, schrift = schrift.value) { remember { anfaenge++ }; Text("Seite") } }
        listOf(0.88f, 1f, 1.15f, 0.88f, 1.3f).forEach { schrift.value = it; compose.waitForIdle() }
        assertEquals(1, anfaenge)
    }

    /** Dialoge, Blätter und Menüs direkt aus androidx würden bei kleiner Schrift nicht mitschrumpfen. */
    @Test fun nurEigeneFensterteile() {
        val verboten = Regex("androidx\\.compose\\.(material3\\.(AlertDialog|BasicAlertDialog|DatePickerDialog|TimePickerDialog|ModalBottomSheet|DropdownMenu)|ui\\.window\\.(Dialog|Popup))\\b(?!Item)")
        val falsch = File("src/main/java").walk().filter { it.extension == "kt" && it.name != "Fensterteile.kt" && verboten.containsMatchIn(it.readText()) }
        assertEquals(emptyList<String>(), falsch.map { it.name }.toList())
    }
}
