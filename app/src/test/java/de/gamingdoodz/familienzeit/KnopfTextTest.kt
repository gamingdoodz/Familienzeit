package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.trenntWort
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Kacheln und Umschalter: bei jeder Schriftgröße ganze Wörter, nichts abgeschnitten. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class KnopfTextTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun fehler(): List<String> {
        val knoten = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
        check(knoten.isNotEmpty())
        return knoten.mapNotNull { k ->
            val r = mutableListOf<TextLayoutResult>().also { k.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.first()
            // Halbe Pixel vom Runden zählen nicht
            val zuBreit = r.lineCount == 1 && r.multiParagraph.intrinsics.maxIntrinsicWidth > r.size.width + 1f
            val zuHoch = r.multiParagraph.height > r.size.height + 1f
            if (zuBreit || zuHoch || r.trenntWort()) "${r.layoutInput.text.text}: ${r.size}, ${r.lineCount} Zeilen" else null
        }
    }

    @Test fun kachelnSchmal() {
        compose.setContent {
            Column {
                // Drei Kacheln nebeneinander lassen dem Namen rund 105 dp, sehr schmale Handys 95 dp
                for (breite in listOf(95, 105, 130)) for (schrift in listOf(0.88f, 1f)) {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, schrift)) {
                        KnopfText(Kachel.GEBURTSTAGE.titelTrennbar, Modifier.width(breite.dp), style = MaterialTheme.typography.labelLarge.copy(hyphens = Hyphens.Auto))
                    }
                }
            }
        }
        assertEquals(emptyList<String>(), fehler())
    }

    @Test @Config(sdk = [35], fontScale = 1.3f) fun umschalterGrosseSchrift() {
        compose.setContent {
            Umschalter(FreieZeit.Dauer.entries, FreieZeit.Dauer.entries[1], { it.titel }, {}, Modifier.width(300.dp))
        }
        assertEquals(emptyList<String>(), fehler())
    }
}
