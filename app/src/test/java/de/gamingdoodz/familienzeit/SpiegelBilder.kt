package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.ui.einstellungen.GoogleKalenderInhalt
import de.gamingdoodz.familienzeit.ui.einstellungen.SpiegelAnsicht
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Bilder von „Andere Kalender“ (aus, an, große Schrift, ohne Google mit Sailfish-Anleitung), dazu Bedienbarkeit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w400dp-h800dp-xxhdpi")
class SpiegelBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val bsp = Beispieldaten.erzeugen(LocalDate.now())
    private var schrift by mutableStateOf(1f)

    @Test fun hell() = alle(dunkel = false)

    @Test fun dunkel() = alle(dunkel = true)

    private fun alle(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        val ziele = listOf(
            Spiegel.Ziel(1, "Familie", "kev@example.com", 0xFF3F8F8B.toInt(), google = true, haupt = false, lokal = false),
            Spiegel.Ziel(2, "kev@example.com", "kev@example.com", 0xFF5A9BD5.toInt(), google = true, haupt = true, lokal = false),
            Spiegel.Ziel(3, "Mein Kalender", "Samsung", 0xFFE6894B.toInt(), google = false, haupt = false, lokal = false),
        )
        var ansicht by mutableStateOf(SpiegelAnsicht(false, null, null, emptySet(), true, 0, null, null, ziele))
        var abos by mutableStateOf<List<Abo.Link>?>(emptyList())
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) {
                FamilienZeitTheme(dunkel = dunkel) {
                    GoogleKalenderInhalt(
                        ansicht = ansicht,
                        personenListe = bsp.personen,
                        mitFamilie = true,
                        waehlen = false,
                        abgelehnt = false,
                        abos = abos,
                        aboFehler = null,
                        aboLaeuft = false,
                        onZurueck = {}, onSchalter = {}, onZiel = {}, onPersonen = {}, onGeburtstage = {},
                        onEinstellungen = {}, onKalenderAnlegen = {}, onKopieren = {}, onTeilen = {}, onBeiGoogle = {},
                    )
                }
            }
        }
        warten(1500)
        foto("17_google_aus_$m")
        if (!dunkel) pruefeBedienbar("Google Kalender aus")

        ansicht = ansicht.copy(an = true, kalenderId = 1, kalenderName = "Familie", anzahl = 142, zuletzt = Instant.now().minus(Duration.ofMinutes(3)))
        abos = listOf(
            Abo.Link("", "https://familienzeit-app.duckdns.org/abo/k3x9q2m7v8w1z5n4b6c0d2f8g7h1j3l5.ics", Instant.now().minusSeconds(1800), "a1"),
            Abo.Link(bsp.personen.first().id, "https://familienzeit-app.duckdns.org/abo/m4x9q2m7v8w1z5n4b6c0d2f8g7h1j3l5.ics", null, "a2", "Oma", Instant.now().plus(Duration.ofDays(365))),
        )
        warten(1500)
        foto("18_google_an_$m")
        if (!dunkel) {
            pruefeBedienbar("Google Kalender an")
            schrift = 2f
            warten(1500)
            foto("18_google_grosse_schrift")
            schrift = 1f
        }
        // Handy ohne Google (Jolla/Sailfish): eigener Kalender „FamilienZeit“, dazu die Sailfish-Anleitung
        ansicht = SpiegelAnsicht(
            true, 9, "FamilienZeit", emptySet(), true, 142, Instant.now().minus(Duration.ofMinutes(3)), null,
            listOf(Spiegel.Ziel(9, "FamilienZeit", "Nur auf diesem Handy", 0xFF3F8F8B.toInt(), google = false, haupt = false, lokal = true, eigen = true)),
        )
        warten(1500)
        foto("19_ohne_google_$m")
        if (!dunkel) pruefeBedienbar("Ohne Google")
        compose.onNodeWithText("Jolla / Sailfish").performScrollTo().performClick()
        warten(1500)
        compose.onNodeWithText("von Hand synchronisieren", substring = true).performScrollTo()
        warten(500)
        foto("19_sailfish_anleitung_$m")
        if (!dunkel) pruefeBedienbar("Sailfish-Anleitung")
    }

    /** Alles Antippbare hat einen Namen und ist mindestens 48 dp groß. */
    private fun pruefeBedienbar(ansicht: String) {
        val mindestens = with(compose.density) { 48.dp.toPx() } - 1f
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }
            .forEach { knoten ->
                val name = (knoten.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    knoten.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
                val flaeche = knoten.touchBoundsInRoot
                assertTrue("$ansicht: Knopf ohne Namen bei ${knoten.boundsInRoot}: ${knoten.config}", name.isNotBlank())
                val breite = maxOf(flaeche.width, knoten.size.width.toFloat())
                val hoehe = maxOf(flaeche.height, knoten.size.height.toFloat())
                assertTrue("$ansicht: „$name“ ist zu klein ($breite x $hoehe px)", breite >= mindestens && hoehe >= mindestens)
            }
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun foto(name: String) {
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
