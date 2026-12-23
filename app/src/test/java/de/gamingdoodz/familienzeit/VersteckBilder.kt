package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.kinder.KinderInhalt
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.papierkorb.PapierkorbInhalt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.versteck.Spass
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.VersteckSchicht
import de.gamingdoodz.familienzeit.ui.versteck.spassZeichnen
import de.gamingdoodz.familienzeit.ui.versteck.teilchen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/** Versteckte Überraschungen: jede Stelle wirklich antippen, dazu Bilder in Kevs Handygröße (v_*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class VersteckBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun aufraeumen() {
        Versteck.lauf?.let(Versteck::vorbei)
    }

    /** Alle Überraschungen auf leerem Grund, hell und dunkel. */
    @Test fun alle() {
        var spass by mutableStateOf(Spass.KONFETTI)
        var dunkel by mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                val teile = teilchen(spass, Random(7))
                Canvas(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { spassZeichnen(spass, teile, 0.5f, dunkel) }
            }
        }
        listOf(false, true).forEach { d ->
            Spass.entries.forEach { s ->
                dunkel = d
                spass = s
                warten(500)
                foto("v_${s.name.lowercase()}_${if (d) "dunkel" else "hell"}")
            }
        }
    }

    @Test fun kalenderFuenfmalAntippen() {
        starten()
        val reiter = compose.onAllNodes(hasContentDescription("Kalender") and isSelectable()).onFirst()
        repeat(4) { reiter.performClick() }
        compose.waitForIdle()
        assertNull("Vier Tipps reichen nicht", Versteck.lauf)
        compose.mainClock.autoAdvance = false
        reiter.performClick()
        compose.mainClock.advanceTimeBy(3200)
        assertEquals(erwartetHeute(), Versteck.lauf?.spass)
        foto("v_app_kalender")
        // Darunter bleibt alles bedienbar
        compose.onNode(hasText("Monat") and isSelectable()).performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.onNode(hasText("Monat") and isSelectable()).assertGewaehlt()
        compose.mainClock.advanceTimeBy(8000)
        assertNull("Hört von selbst auf", Versteck.lauf)
    }

    @Test fun suchwort() {
        starten()
        compose.onNodeWithContentDescription("Suchen").performClick(); warten()
        compose.mainClock.autoAdvance = false
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Konfetti")
        compose.mainClock.advanceTimeBy(2000)
        assertEquals(Spass.KONFETTI, Versteck.lauf?.spass)
        foto("v_app_suche")
    }

    @Test fun herzAufUeberDieApp() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").performClick(); warten()
        compose.onAllNodes(hasText("Über die App") and hasClickAction()).onFirst().apply { performScrollTo() }.performClick(); warten()
        // Das Herz steht links neben dem Text
        val text = compose.onNodeWithText("FamilienZeit", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val dp = compose.density.density
        compose.mainClock.autoAdvance = false
        repeat(7) {
            compose.onRoot().performTouchInput { click(Offset(text.left - 36 * dp, text.top + 20 * dp)) }
            compose.mainClock.advanceTimeBy(100)
        }
        compose.mainClock.advanceTimeBy(2500)
        assertEquals(Spass.HERZEN, Versteck.lauf?.spass)
        foto("v_app_herz")
    }

    @Test fun sonneUndMond() {
        var stunde by mutableStateOf(10)
        val daten = Beispieldaten.erzeugen(LocalDate.now())
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                KinderInhalt(daten, LocalDate.now(), LocalTime.of(stunde, 0), "", {}, geburtstage = true, onZurueck = {})
                VersteckSchicht()
            }
        }
        warten()
        val text = compose.onAllNodes(hasText("Heute ist", substring = true), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
        val himmel = Offset(text.left - 60 * compose.density.density, text.center.y)
        compose.mainClock.autoAdvance = false
        repeat(3) { compose.onRoot().performTouchInput { click(himmel) }; compose.mainClock.advanceTimeBy(100) }
        compose.mainClock.advanceTimeBy(1500)
        assertNull(Versteck.lauf)
        foto("v_app_sonne")
        compose.mainClock.advanceTimeBy(9000)
        stunde = 20
        compose.mainClock.advanceTimeBy(500)
        repeat(3) { compose.onRoot().performTouchInput { click(himmel) }; compose.mainClock.advanceTimeBy(100) }
        compose.mainClock.advanceTimeBy(1600)
        assertEquals(Spass.STERNSCHNUPPEN, Versteck.lauf?.spass)
        foto("v_app_mond")
    }

    @Test fun papierkugel() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                PapierkorbInhalt(Kalenderdaten(emptyList(), emptyList()), darfSchreiben = true, onZurueck = {}, onZurueckholen = {}, onLoeschen = {}, onLeeren = {})
            }
        }
        warten()
        val titel = compose.onNodeWithText("Der Papierkorb ist leer").fetchSemanticsNode().boundsInRoot
        val korb = Offset(titel.center.x, titel.top - with(compose.density) { 120.dp.toPx() })
        compose.mainClock.autoAdvance = false
        repeat(3) { compose.onRoot().performTouchInput { click(korb) }; compose.mainClock.advanceTimeBy(100) }
        compose.mainClock.advanceTimeBy(450)
        foto("v_app_papierkorb_wurf")
        compose.mainClock.advanceTimeBy(900)
        compose.onNodeWithText("Treffer!").assertExists()
        foto("v_app_papierkorb_treffer")
        compose.mainClock.advanceTimeBy(3500)
        compose.onNodeWithText("Der Papierkorb ist leer").assertExists()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertGewaehlt() =
        assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Selected, true))

    /** Die Beispielfamilie kann heute zufällig Geburtstag haben. */
    private lateinit var kalender: Kalender
    private fun erwartetHeute(): Spass {
        val heute = LocalDate.now()
        return Versteck.zumTag(heute, kalender.daten.personen.any { it.geburtstagIm(heute.year) == heute })
    }

    private fun starten() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent { FamilienZeitTheme(dunkel = false) { FamilienZeitApp(einstellungen, konto, kalender) } }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten(1500)
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) = captureScreenRoboImage("build/bilder/$name.png")
}
