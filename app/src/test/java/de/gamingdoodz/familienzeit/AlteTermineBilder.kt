package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Aufraeumen
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.einstellungen.AlteTermineWaehlen
import de.gamingdoodz.familienzeit.ui.einstellungen.AlteTermineZeile
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.papierkorb.PapierkorbInhalt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.Instant
import java.time.LocalDate

/** „Alte Termine“: Zeile und Auswahl in den Einstellungen, Aufgeräumtes im Papierkorb (at_*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w384dp-h832dp-320dpi")
class AlteTermineBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.of(2026, 12, 28)
    private val jetzt = Instant.parse("2026-12-28T10:00:00Z")
    private val alte = (1..38).map { Termin("t$it", "Termin $it", heute.minusYears(1).minusDays(it * 9L)) }

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun auswahlHell() = auswahl(false)
    @Test fun auswahlDunkel() = auswahl(true)

    private fun auswahl(dunkel: Boolean) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = 40.dp)) {
                    Gruppe { AlteTermineZeile(0, darfAendern = true) {} }
                    Gruppe { AlteTermineZeile(2, darfAendern = false) {} }
                }
                AlteTermineWaehlen(0, Kalenderdaten(emptyList(), alte), false, null, {}, {}, vorgewaehlt = 1, heute = heute)
            }
        }
        foto("at_1_auswahl_${if (dunkel) "dunkel" else "hell"}")
    }

    @Test fun zeile() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = 40.dp)) {
                    Gruppe { AlteTermineZeile(0, darfAendern = true) {} }
                    Gruppe { AlteTermineZeile(2, darfAendern = true) {} }
                    Gruppe { AlteTermineZeile(1, darfAendern = false) {} }
                }
            }
        }
        foto("at_2_zeile")
    }

    @Test fun papierkorb() {
        val weg = alte.take(3).map { it.copy(geloeschtAm = jetzt, raeumen = Aufraeumen.AUTO) } +
            Termin("s", "Turnen", heute.plusDays(2), geloeschtAm = jetzt.minusSeconds(3600))
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                PapierkorbInhalt(Kalenderdaten(emptyList(), weg), true, {}, {}, {}, {}, jetzt = jetzt)
            }
        }
        foto("at_3_papierkorb")
    }

    private fun foto(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
