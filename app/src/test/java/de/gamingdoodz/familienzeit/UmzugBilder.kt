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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Umzug
import de.gamingdoodz.familienzeit.ui.daten.UmzugInhalt
import de.gamingdoodz.familienzeit.ui.daten.UmzugStand
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/** Bilder des Umzugs-Assistenten (Importieren) in Kevs Handygröße, hell und dunkel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class UmzugBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val bsp = Beispieldaten.erzeugen(LocalDate.now())
    private var schrift by mutableStateOf(1f)

    @Test fun hell() = alle(dunkel = false)

    @Test fun dunkel() = alle(dunkel = true)

    private fun alle(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        val s = UmzugStand
        s.neu()
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) {
                FamilienZeitTheme(dunkel = dunkel) {
                    UmzugInhalt(
                        daten = bsp,
                        darfSchreiben = true,
                        laeuft = false,
                        personen = emptyList(),
                        onPersonen = {},
                        onZurueck = {},
                        onEinfuegen = { null },
                        onTermineLink = {},
                        onTermineHandy = {},
                        onTermineDatei = {},
                        onListeUebernehmen = { _, _ -> },
                        onRueckgaengig = {},
                        onFertig = {},
                    )
                }
            }
        }
        warten(1500)
        foto("u1_woher_$m")
        if (!dunkel) pruefeBedienbar("Woher")

        // Kalender-Link ohne App: ein Schritt, zurück geht es wieder zur Auswahl
        s.linkEinfuegen()
        warten(1500)
        foto("u9_link_direkt_$m")
        s.termineFertig(3)
        assertTrue(s.direktFertig)
        assertTrue(s.zurueck() && s.phase == UmzugStand.Phase.WOHER && !s.direktFertig)

        s.appWaehlen(Umzug.app("familywall")!!)
        warten(1500)
        foto("u2_was_$m")
        if (!dunkel) pruefeBedienbar("Was")

        s.los()
        warten(1500)
        foto("u3_termine_link_$m")

        s.link = "webcal://www.familywall.com/api/ical/beispiel.ics"
        warten(800)
        foto("u3_termine_link_eingefuegt_$m")

        s.weiter()
        s.text = "Einkaufsliste Zuhause\n☐ Milch (2 l)\n☐ Brot\n☑ Butter\n☐ 6 Eier\n☐ Äpfel\n☐ Zahnpasta\nhttps://example.com/liste"
        warten(1500)
        foto("u4_einkauf_$m")

        s.weiter()
        s.text = "- Zimmer aufräumen\n- Müll rausbringen\n- Spülmaschine ausräumen"
        warten(1500)
        foto("u5_aufgaben_$m")

        s.termine = 128
        s.einkaufIds = List(5) { "e$it" }
        s.aufgabenIds = List(3) { "a$it" }
        s.weiter()
        warten(1500)
        foto("u6_fertig_$m")
        if (!dunkel) pruefeBedienbar("Fertig")

        // TimeTree: geht nicht, mit Tipp
        s.neu()
        s.appWaehlen(Umzug.app("timetree")!!)
        s.auswahl = setOf(Umzug.Teil.TERMINE)
        s.los()
        warten(1500)
        foto("u7_timetree_$m")

        // Geteilter Text aus einer Listen-App
        s.mitText("Milch\nBrot\nEier\nKäse")
        warten(1500)
        foto("u8_geteilt_$m")

        if (!dunkel) {
            s.neu()
            schrift = 1.6f
            warten(1500)
            foto("u1_woher_grosse_schrift")
            schrift = 1f
        }
        s.neu()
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
