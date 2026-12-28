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
import de.gamingdoodz.familienzeit.daten.HandyKalender
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Sicherung
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.ui.daten.DatenInhalt
import de.gamingdoodz.familienzeit.ui.daten.ImportInhalt
import de.gamingdoodz.familienzeit.ui.daten.ImportQuelle
import de.gamingdoodz.familienzeit.ui.daten.ImportSchritt
import de.gamingdoodz.familienzeit.ui.kalender.teilText
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Bilder von Import, Export und Sicherung (hell, dunkel, große Schrift), dazu Bedienbarkeit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w400dp-h800dp-xxhdpi")
class ImportBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val bsp = Beispieldaten.erzeugen(LocalDate.now())
    private var schrift by mutableStateOf(1f)

    @Test fun hell() = alle(dunkel = false)

    @Test fun dunkel() = alle(dunkel = true)

    private fun alle(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        var schritt by mutableStateOf<@androidx.compose.runtime.Composable () -> Unit>({})
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) {
                FamilienZeitTheme(dunkel = dunkel) { schritt() }
            }
        }

        // Übersicht mit Sicherungen
        val jetzt = Instant.now()
        val staende = listOf(
            Sicherung.Stand(File("a"), jetzt.minus(Duration.ofHours(2)), 142, 5, Sicherung.AUTOMATISCH),
            Sicherung.Stand(File("b"), jetzt.minus(Duration.ofHours(27)), 139, 5, Sicherung.AUTOMATISCH),
            Sicherung.Stand(File("c"), jetzt.minus(Duration.ofDays(2)), 98, 5, Sicherung.VOR_IMPORT),
        )
        schritt = { DatenInhalt(bsp, true, staende, {}, {}, {}, {}, {}, {}, {}) }
        warten(1500)
        foto("12_import_$m")
        if (!dunkel) pruefeBedienbar("Sichern und Umziehen")
        schritt = { DatenInhalt(bsp, true, staende + staende, {}, {}, {}, {}, {}, {}, {}, startSicherung = true) }
        warten(1500)
        foto("12_sicherung_$m")
        if (!dunkel) pruefeBedienbar("Sicherung")

        // Kalender auf dem Handy wählen
        val quellen = listOf(
            HandyKalender.Quelle(1, "Familie", "kev@example.com", 0xFF3F8F8B.toInt(), 214, HandyKalender.Art.NORMAL),
            HandyKalender.Quelle(2, "Arbeit", "kev@example.com", 0xFFE6894B.toInt(), 87, HandyKalender.Art.NORMAL),
            HandyKalender.Quelle(3, "Feiertage in Deutschland", "kev@example.com", 0xFF8E7CC3.toInt(), 40, HandyKalender.Art.FEIERTAGE),
            HandyKalender.Quelle(4, "Mein Kalender", "Samsung", 0xFF5A9BD5.toInt(), 12, HandyKalender.Art.NORMAL),
        )
        schritt = { import(ImportSchritt.KALENDER, quellen = quellen) }
        warten(1500)
        foto("13_import_kalender_$m")
        if (!dunkel) pruefeBedienbar("Kalender wählen")

        // Vorschau: die Beispieltermine als wären sie aus Google gekommen
        val ics = Ics.schreiben(bsp.termine, bsp, "Google Kalender")
        val e = Uebernahme.umwandeln(Ics.lesen(ics).termine, Kalenderdaten(bsp.personen, emptyList()))
        assertTrue(e.termine.isNotEmpty())
        // Zwei „Vielleicht schon da“: gleicher Termin mit etwas anderem Titel bzw. anderer Uhrzeit
        val mitZeit = e.termine.filter { it.von != null && it.wiederholung == null }.take(2)
        val vielleicht = mitZeit.mapIndexed { i, t ->
            val neu = if (i == 0) t.copy(titel = t.titel + " (Google)") else t.copy(von = t.von!!.plusMinutes(30), bis = t.bis?.plusMinutes(30))
            Uebernahme.Paar(neu, t)
        }
        schritt = { import(ImportSchritt.VORSCHAU, ergebnis = e.copy(doppelt = 3, vergangen = 41, vielleicht = vielleicht)) }
        warten(1500)
        foto("14_import_vorschau_$m")
        if (!dunkel) {
            pruefeBedienbar("Vorschau")
            schrift = 2f
            warten(1500)
            foto("14_import_vorschau_grosse_schrift")
            schrift = 1f
        }

        schritt = { import(ImportSchritt.FERTIG) }
        warten(1500)
        foto("15_import_fertig_$m")

        schritt = { import(ImportSchritt.ERLAUBNIS) }
        warten(1500)
        foto("16_import_erlaubnis_$m")
    }

    @Test fun teilText() {
        val t = bsp.termine.first { it.ort != null }
        val text = teilText(t, bsp)
        assertTrue(text, text.startsWith("📅 ${t.titel}\n"))
        assertTrue(text, text.contains("📍 ${t.ort}"))
        assertEquals(text.trim(), text)
    }

    @androidx.compose.runtime.Composable
    private fun import(
        schritt: ImportSchritt,
        quellen: List<HandyKalender.Quelle> = emptyList(),
        ergebnis: Uebernahme.Ergebnis? = null,
    ) {
        ImportInhalt(
            schritt = schritt,
            quelle = ImportQuelle.Handy,
            fehler = "",
            quellen = quellen,
            gewaehlt = setOf(1L, 4L),
            onWaehlen = {},
            onErlauben = {},
            onEinstellungen = {},
            onKalenderWeiter = {},
            name = "Familie, Mein Kalender",
            ergebnis = ergebnis,
            personen = bsp.personen,
            fuer = bsp.personen.take(1).map { it.id },
            onFuer = {},
            nurKommende = true,
            onNurKommende = {},
            ohneFamilie = false,
            darfSchreiben = true,
            laeuft = false,
            onUebernehmen = {},
            anzahl = 128,
            onRueckgaengig = {},
            onFertig = {},
        )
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
