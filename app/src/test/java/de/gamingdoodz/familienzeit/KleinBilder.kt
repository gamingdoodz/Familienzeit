package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Schriftgroesse
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

/** Schrift „Klein“ auf einem Handy wie Kevs (115 %): Das ganze Design schrumpft mit. Dateien beginnen mit „kl_“. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class KleinBilder {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun klein() {
        starten()
        foto("kl_1_woche")
        listOf("Tag", "Monat", "Agenda").forEach { compose.onNode(hasText(it) and isSelectable()).tippen(); warten(); foto("kl_2_${it.lowercase()}") }
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten(1500)
        foto("kl_3_neuer_termin")
    }

    @Test fun kleinFenster() {
        starten()
        compose.ausMenue("Einstellungen"); warten(1500)
        foto("kl_4_einstellungen")
        compose.onAllNodes(hasText("Aussehen") and hasClickAction()).onFirst().tippen(); warten()
        foto("kl_5_aussehen")
    }

    @Test fun kleinTermin() {
        starten()
        compose.onNode(hasText("Tag") and isSelectable()).tippen(); warten()
        compose.onAllNodes(hasContentDescription("Uhr", substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("kl_6_termin_blatt")
    }

    private fun starten() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val einstellungen = Einstellungen(compose.activity).apply { setzeSchrift(Schriftgroesse.KLEIN) }
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = einstellungen.schrift.faktor) { FamilienZeitApp(einstellungen, konto, kalender) }
        }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten(1500)
    }

    private fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) = captureScreenRoboImage("build/bilder/$name.png")
}
