package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Haengedauer
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.ui.pinnwand.PinnwandInhalt
import de.gamingdoodz.familienzeit.ui.pinnwand.PinnwandKarte
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

/** Pinnwand: Seite, neuer Zettel und Baustein für die Startseite (pw_*.png). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class PinnwandBilder {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val personen = Beispieldaten.erzeugen(heute).personen.mapIndexed { i, p -> p.copy(nutzer = "u$i") }
    private val gespeichert = mutableListOf<Zettel>()

    private fun zeigen(zettel: List<Zettel>, schreiben: Boolean = true, dunkel: Boolean = false, design: Design = Design.SONNIG) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, design = design) {
                PinnwandInhalt(zettel, personen, heute, schreiben, onZurueck = {}, onSpeichern = { gespeichert += it }, onAbnehmen = {})
            }
        }
        warten()
    }

    @Test fun hell() = bild("pw_1_hell") { zeigen(beispielZettel(personen)) }
    @Test fun dunkel() = bild("pw_1_dunkel") { zeigen(beispielZettel(personen), dunkel = true) }
    @Test fun bunt() = bild("pw_1_bunt") { zeigen(beispielZettel(personen), design = Design.BUNT) }
    @Test fun leer() = bild("pw_2_leer") { zeigen(emptyList()) }
    @Test fun kind() = bild("pw_2_kind") { zeigen(beispielZettel(personen).take(1), schreiben = false) }

    @Test fun grosseSchrift() {
        RuntimeEnvironment.setFontScale(2f)
        bild("pw_3_grosse_schrift") { zeigen(beispielZettel(personen)) }
    }

    @Test @Config(qualifiers = "de-rDE-w832dp-h384dp-450dpi")
    fun quer() = bild("pw_3_quer") { zeigen(beispielZettel(personen)) }

    @Test fun schreiben() {
        RuntimeEnvironment.setFontScale(1.15f)
        zeigen(emptyList())
        compose.onNode(hasText("Neuer Zettel") and hasClickAction()).performClick()
        warten()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextReplacement("  Schlüssel liegt bei Oma ")
        bild("pw_4_schreiben") { warten() }
        compose.onNode(hasText("1 Woche")).performClick()
        warten()
        compose.onNode(hasText("Anpinnen")).performClick()
        warten()
        assertEquals(listOf(Zettel("", "Schlüssel liegt bei Oma", Haengedauer.WOCHE.bis(heute))), gespeichert)
    }

    @Test fun aendernBehaeltDenTag() {
        RuntimeEnvironment.setFontScale(1.15f)
        val z = beispielZettel(personen).first()
        zeigen(listOf(z))
        compose.onNodeWithContentDescription(z.text, substring = true).performClick()
        warten()
        bild("pw_5_aendern") { warten() }
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextReplacement("Neu")
        compose.onNode(hasText("Speichern")).performClick()
        warten()
        assertEquals(listOf(z.copy(text = "Neu")), gespeichert)
    }

    /** Baustein: ganze und halbe Breite, viele, einer, keiner. */
    @Test fun baustein() = bild("pw_6_baustein") {
        val alle = beispielZettel(personen)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Karte(alle)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Karte(alle.take(1), Modifier.width(170.dp))
                            Karte(emptyList(), Modifier.width(170.dp))
                        }
                    }
                }
            }
        }
        warten()
    }

    @Composable private fun Karte(l: List<Zettel>, m: Modifier = Modifier) = PinnwandKarte(l, personen, heute, darfSchreiben = true, onOeffnen = {}, modifier = m)

    private fun bild(name: String, vorher: () -> Unit) {
        vorher()
        captureScreenRoboImage("build/bilder/$name.png")
        val mindestens = 48 * compose.density.density - 1f
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.boundsInRoot.width > 0f }.forEach { k ->
            val text = (k.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + k.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
            assertTrue("$name: Knopf ohne Namen", text.isNotBlank() || k.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText))
            assertTrue("$name: „$text“ zu klein", k.touchBoundsInRoot.height >= mindestens || k.size.height >= mindestens)
        }
    }

    private fun warten() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
}

/** Beispiel-Zettel einer Familie, geschrieben von den Personen mit Konto (sonst ohne Namen). */
internal fun beispielZettel(personen: List<Person>): List<Zettel> {
    val heute = LocalDate.now()
    fun von(i: Int) = personen.getOrNull(i)?.nutzer
    fun um(minuten: Long) = Instant.now().minusSeconds(minuten * 60)
    return listOf(
        Zettel("z1", "Schlüssel liegt bei Oma", heute.plusDays(2), von(0), um(5)),
        Zettel("z2", "Der Klempner kommt morgen zwischen 8 und 10 Uhr. Bitte die Tür unten offen lassen!", heute.plusDays(1), von(1), um(90)),
        Zettel("z3", "Auto ist in der Werkstatt", heute.plusDays(6), von(0), um(600)),
        Zettel("z4", "Kuchen im Kühlschrank ist für Sonntag", heute, von(2), um(900)),
    )
}
