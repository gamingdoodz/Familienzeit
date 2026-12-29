package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.daten.ImportInhalt
import de.gamingdoodz.familienzeit.ui.daten.ImportQuelle
import de.gamingdoodz.familienzeit.ui.daten.ImportSchritt
import de.gamingdoodz.familienzeit.ui.daten.StammbaumStand
import de.gamingdoodz.familienzeit.ui.kalender.GeburtstagsBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/** Geburtstage aus einem Stammbaum: Anleitung, Auswahl, Vorschau, Fertig (Namen erfunden). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class StammbaumBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val baum = StringBuilder("0 HEAD\n1 CHAR UTF-8\n").apply {
        fun m(name: String, geburt: String, mehr: String = "", ehe: String = "") =
            append("0 @I1@ INDI\n1 NAME $name\n${if (ehe.isEmpty()) "" else "2 _MARNM $ehe\n"}1 BIRT\n2 DATE $geburt\n$mehr")
        m("Nora /Berger/", "5 MAR 1992", ehe = "Herbst")
        m("Markus Johann Georg /Herbst/", "17 AUG 1990")
        m("Mia /Herbst/", "10 JAN 2019")
        m("Paul /Berger/", "2 FEB 1961")
        m("Helga /Sommer/", "28 NOV 1963", ehe = "Berger")
        m("Alexandra Friederike /Freifrau von Hohenstein/", "9 JUN 1978")
        m("Tim /Sommer/", "30 APR 2001")
        m("Ben /Sommer/", "1 JUL 2004")
        m("Lotte /Winter/", "12 DEC 1955")
        m("Karl /Berger/", "3 OCT 1931", "1 DEAT Y\n")
        m("Wilhelmine /Berger/", "14 MAY 1898")
        m("Otto /Sommer/", "ABT 1870")
        m("Ida /Sommer/", "1 JAN 1934", "1 DEAT\n")
        append("0 TRLR\n")
    }.toString()
    private val daten = Kalenderdaten(
        listOf(Person("p", "Mia", 2, geburtstag = LocalDate.of(2019, 1, 10))),
        listOf(
            Termin("a", "Geburtstag Paul Berger", LocalDate.of(2024, 2, 2), wiederholung = Wiederholung.JAEHRLICH),
            Termin("b", "Geburtstag Lotte", LocalDate.of(2024, 12, 12), wiederholung = Wiederholung.JAEHRLICH),
            Termin("c", "Geburtstag Tim Sommer", LocalDate.of(2001, 4, 30), wiederholung = Wiederholung.JAEHRLICH),
        ),
    )

    @Test fun hell() = alle(false, 1f)

    @Test fun dunkel() = alle(true, 1f)

    @Test fun grosseSchrift() = alle(false, 1.6f)

    private fun alle(dunkel: Boolean, schrift: Float) {
        val m = if (schrift > 1f) "grosse_schrift" else if (dunkel) "dunkel" else "hell"
        val datei = Stammbaum.lesen(baum.byteInputStream())!!
        val stand = StammbaumStand(Stammbaum.eintraege(datei, daten), datei.unvollstaendig)
        var menschen by mutableStateOf(stand.eintraege.indices.filter { stand.eintraege[it].vorgewaehlt }.toSet())
        var schritt by mutableStateOf<@Composable () -> Unit>({})
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) { FamilienZeitTheme(dunkel = dunkel) { schritt() } }
        }
        fun zeige(s: ImportSchritt, name: String, ergebnis: Uebernahme.Ergebnis? = null) {
            schritt = { Seite(s, stand, menschen, { menschen = it }, ergebnis) }
            foto("${name}_$m")
        }
        zeige(ImportSchritt.ANLEITUNG, "sb_1_anleitung")
        zeige(ImportSchritt.STAMMBAUM, "sb_2_auswahl")
        assertEquals(7, menschen.size)
        val liste = compose.onNode(hasScrollToNodeAction())
        // Schon da: lässt sich nicht anhaken. Verstorbene alle auf einmal
        liste.performScrollToNode(hasText("Tim Sommer"))
        compose.onNodeWithText("Tim Sommer").assertIsNotEnabled()
        liste.performScrollToNode(hasText("Ida Sommer"))
        foto("sb_3_verstorben_$m")
        liste.performScrollToNode(hasText("Karl Berger"))
        compose.onNodeWithContentDescription("Verstorben oder über 105: Alle anhaken").performClick()
        compose.waitForIdle()
        assertEquals(10, menschen.size)
        compose.onNodeWithContentDescription("Verstorben oder über 105: Keinen anhaken").performClick()
        compose.waitForIdle()
        assertEquals(7, menschen.size)
        val u = Uebernahme.umwandeln(Stammbaum.fremde(menschen.sorted().map { stand.eintraege[it] }), daten)
        assertEquals(1, u.ergaenzt.size)
        assertEquals(1, u.vielleicht.size)
        zeige(ImportSchritt.VORSCHAU, "sb_4_vorschau", u)
        zeige(ImportSchritt.FERTIG, "sb_5_fertig")
        schritt = { GeburtstagsBildschirm(daten, true, {}, {}, onStammbaum = {}) }
        foto("sb_6_geburtstagskalender_$m")
    }

    @Composable
    private fun Seite(s: ImportSchritt, stand: StammbaumStand, menschen: Set<Int>, onMenschen: (Set<Int>) -> Unit, ergebnis: Uebernahme.Ergebnis?) {
        ImportInhalt(
            schritt = s,
            quelle = ImportQuelle.Stammbaum,
            fehler = "",
            quellen = emptyList(),
            gewaehlt = emptySet(),
            onWaehlen = {},
            onErlauben = {},
            onEinstellungen = {},
            onKalenderWeiter = {},
            name = "Aus dem Stammbaum",
            ergebnis = ergebnis,
            personen = daten.personen,
            fuer = emptyList(),
            onFuer = {},
            nurKommende = true,
            onNurKommende = {},
            ohneFamilie = false,
            darfSchreiben = true,
            laeuft = false,
            onUebernehmen = { _, _ -> },
            anzahl = 5,
            onRueckgaengig = {},
            onFertig = {},
            ergaenzt = 1,
            stammbaum = stand,
            menschen = menschen,
            onMenschen = onMenschen,
        )
    }

    private fun foto(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
