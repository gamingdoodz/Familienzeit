package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Sicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetailsInhalt
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Abschnitt
import de.gamingdoodz.familienzeit.ui.termin.PersonenWahl
import de.gamingdoodz.familienzeit.ui.termin.SichtWahl
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/** „Wer sieht das?“ im Termin, wie auf Kevs S25 Ultra (384 dp, Schrift 115 %). Dateien „s_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class SichtBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val daten = Beispieldaten.erzeugen(heute)
    private val geschenk = Termin(
        "g", "Geschenk für Lena besorgen", heute.plusDays(2), von = LocalTime.of(17, 0), bis = LocalTime.of(18, 0),
        personen = listOf("mama"), ort = "Spielwarenladen", sicht = Sicht.OHNE, verborgenVor = listOf("lena"),
    )

    @Test fun formular() {
        val dunkelZustand = mutableStateOf(false)
        val termin = mutableStateOf(geschenk)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkelZustand.value, schrift = 1.15f) {
                var t by termin
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(t.titel, style = MaterialTheme.typography.headlineMedium)
                        Abschnitt(Symbole.Familie, "Für wen?") { PersonenWahl(daten.personen, t.personen) { t = t.copy(personen = it) } }
                        Abschnitt(Symbole.Schloss, "Wer sieht das?") {
                            SichtWahl(t, daten.personen.filter { it.id != "mama" }) { t = it }
                        }
                    }
                }
            }
        }
        val varianten = listOf(
            "ohne" to geschenk,
            "nur_ich" to geschenk.copy(sicht = Sicht.NUR_ICH, verborgenVor = emptyList()),
            "nur_fuer" to geschenk.copy(sicht = Sicht.NUR_FUER, verborgenVor = emptyList(), nurFuer = listOf("papa")),
            "alle" to geschenk.copy(sicht = Sicht.ALLE, verborgenVor = emptyList()),
        )
        for (dunkel in listOf(false, true)) {
            for ((name, t) in varianten) {
                dunkelZustand.value = dunkel
                termin.value = t
                compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
                captureScreenRoboImage("build/bilder/s_${name}_${if (dunkel) "dunkel" else "hell"}.png")
            }
        }
    }

    @Test fun details() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = 1.15f) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    TerminDetailsInhalt(geschenk, daten, onBearbeiten = {}, modifier = Modifier.padding(20.dp))
                }
            }
        }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle()
        captureScreenRoboImage("build/bilder/s_details_hell.png")
    }
}
