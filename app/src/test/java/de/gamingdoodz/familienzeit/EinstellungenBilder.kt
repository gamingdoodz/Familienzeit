package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Geraet
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.einstellungen.CodeLage
import de.gamingdoodz.familienzeit.ui.einstellungen.EinstellungenBildschirm
import de.gamingdoodz.familienzeit.ui.einstellungen.Gruppe
import de.gamingdoodz.familienzeit.ui.einstellungen.KontoInhalt
import de.gamingdoodz.familienzeit.ui.einstellungen.mitDiesemHandy
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Alle Einstellungsseiten auf einem sehr hohen Bild, damit man jede Seite ganz sieht (e_*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h1400dp-320dpi")
class EinstellungenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun alleSeiten() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                EinstellungenBildschirm(Einstellungen(compose.activity), Konto(compose.activity), onZurueck = {}, onWillkommen = {})
            }
        }
        warten()
        foto("e_0_start")
        listOf("Kalender", "Erinnerungen", "Aussehen", "Funktionen", "Kinder und Wand", "Konto und Geräte", "Über die App").forEachIndexed { i, s ->
            compose.onAllNodes(hasText(s) and hasClickAction()).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            warten()
            foto("e_${i + 1}_" + s.lowercase().replace(" ", "_").replace("ä", "ae").replace("ü", "ue"))
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            warten()
        }
    }

    @Test fun kontoHell() = konto(false)
    @Test fun kontoDunkel() = konto(true)

    @Test fun diesesHandyStehtImmerDa() {
        val anderes = Geraet("g2", "Tablet", "", false)
        assertEquals(listOf("Pixel", "Tablet"), mitDiesemHandy(listOf(anderes), "Pixel").map { it.name })
        val eigenes = Geraet("g1", "Mein Handy", "", true)
        assertEquals(listOf(eigenes, anderes), mitDiesemHandy(listOf(eigenes, anderes), "Pixel"))
    }

    private fun konto(dunkel: Boolean) {
        val heute = java.time.Instant.now().toString()
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(top = 16.dp)) {
                    KontoInhalt(
                        name = "Lena", bildSchluessel = "ich",
                        geraete = listOf(
                            Geraet("g1", "Samsung SM-S938B", heute, true),
                            Geraet("g2", "Samsung Galaxy Tab S9", heute, false),
                        ),
                        laedt = false, fehler = null, code = CodeLage.DA, codeFehler = null, sperreFehlt = !dunkel,
                        onName = {}, onAbmelden = {}, onNochmal = {}, onVerbinden = {}, onHolen = {}, onVerloren = {},
                        onCode = {}, onNeuerCode = {}, onLoeschen = {},
                        gruppe = { Gruppe(it) },
                        ueberschrift = { t ->
                            Text(t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 16.dp))
                        },
                    )
                }
            }
        }
        warten()
        foto("e_konto_${if (dunkel) "dunkel" else "hell"}")
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) = captureScreenRoboImage("build/bilder/$name.png")
}
