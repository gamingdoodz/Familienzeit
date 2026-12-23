package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetailsInhalt
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** Geburtstag antippen und bearbeiten: gilt ab dem Geburtsjahr, nicht erst ab dem angetippten Jahr. Dateien „gb_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class GeburtstagBearbeitenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val geburt = LocalDate.of(1958, 3, 12)
    private val oma = Termin("o", "Geburtstag Oma", geburt, wiederholung = Wiederholung.JAEHRLICH, notiz = "Geboren 1958")
    private var auftrag: Auftrag? = null

    private fun zeigen(t: Termin, tag: LocalDate) {
        val daten = Kalenderdaten(emptyList(), listOf(t))
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    TerminDetailsInhalt(daten.am(tag).single(), daten, onBearbeiten = { auftrag = it }, modifier = Modifier.padding(20.dp))
                }
            }
        }
        compose.onNodeWithText("Bearbeiten").performClick()
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
    }

    @Test fun ganztaegigGleichDieGanzeReihe() {
        zeigen(oma, geburt.withYear(2027))
        assertEquals(Auftrag("o", geburt), auftrag)
    }

    @Test fun mitUhrzeitAlleJahreOderNurDieses() {
        zeigen(oma.copy(von = LocalTime.of(10, 0), bis = LocalTime.of(11, 0)), geburt.withYear(2027))
        assertNull(auftrag)
        compose.onNodeWithText("Nur dieses Jahr").assertIsDisplayed()
        captureScreenRoboImage("build/bilder/gb_alle_jahre_hell.png")
        compose.onNodeWithText("Alle Jahre").performClick()
        assertEquals(Auftrag("o", geburt), auftrag)
    }

    @Test fun andereSerienWieBisher() {
        zeigen(oma.copy(titel = "Hochzeitstag", notiz = null), geburt.withYear(2027))
        compose.onNodeWithText("Diesen und alle folgenden").performClick()
        assertEquals(Auftrag("o", geburt.withYear(2027)), auftrag)
    }
}
