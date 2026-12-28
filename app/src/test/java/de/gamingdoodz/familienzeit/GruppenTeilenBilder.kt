package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.TeilenInhalt
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetailsInhalt
import de.gamingdoodz.familienzeit.ui.termin.GleicheKarte
import de.gamingdoodz.familienzeit.ui.termin.Gruppenwahl
import de.gamingdoodz.familienzeit.ui.termin.Gruppenschalter
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** „Auch zeigen in“ und der Hinweis auf gleiche Termine, wie auf einem S25 Ultra. Dateien „gt_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class GruppenTeilenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val tag = LocalDate.of(2027, 1, 2)
    private val essen = Termin("k", "Essen mit der ganzen Familie", tag, von = LocalTime.of(18, 0), bis = LocalTime.of(21, 0), ort = "Gasthaus Linde", kopie = true)

    @Test fun bilder() {
        val dunkel = mutableStateOf(false)
        val auswahl = mutableStateOf(false)
        val gruppen = listOf(
            Gruppenschalter("Familie Spanien", true),
            Gruppenschalter("Oma und Opa", false, essen.copy(titel = "Essen Familie")),
            Gruppenschalter("Freunde", false),
        )
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel.value, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        TeilenInhalt(essen, Kalenderdaten(emptyList(), listOf(essen)), onSeite = {}, onFertig = {}, gruppen = Gruppenwahl(gruppen, true, null) { _, _ -> })
                        if (!auswahl.value) GleicheKarte(listOf(Teilen.Gleicher(essen), Teilen.Gleicher(essen, "Familie Spanien")))
                    }
                }
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/bilder/gt_blatt_hell.png")
        auswahl.value = true
        compose.onNodeWithText("Auch zeigen in").performClick()
        for (d in listOf(false, true)) {
            dunkel.value = d
            compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
            captureScreenRoboImage("build/bilder/gt_auswahl_${if (d) "dunkel" else "hell"}.png")
        }
    }

    @Test fun kopie() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    TerminDetailsInhalt(essen, Kalenderdaten(emptyList(), listOf(essen)), onBearbeiten = {}, modifier = Modifier.padding(20.dp))
                }
            }
        }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/gt_kopie_hell.png")
    }
}
