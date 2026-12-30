package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.activity.ComponentActivity
import de.gamingdoodz.familienzeit.ui.theme.AbhakKreis
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.Design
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Alle Designs (Einstellungen > Design und Aussehen) wie auf Kevs Galaxy S25 Ultra: 384 dp, Schrift 115 %.
 * Dateien „d_<design>_…“, dazu die Auswahl selbst und ein Tablet im Design „Bunt“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class DesignBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    @Test fun sonnig() = rundgang(Design.SONNIG)
    @Test fun ruhig() = rundgang(Design.RUHIG)
    @Test fun bunt() = rundgang(Design.BUNT)
    @Test fun klar() = rundgang(Design.KLAR)
    @Test fun sonnigDunkel() = rundgang(Design.SONNIG, dunkel = true)
    @Test fun ruhigDunkel() = rundgang(Design.RUHIG, dunkel = true)
    @Test fun buntDunkel() = rundgang(Design.BUNT, dunkel = true)
    @Test fun klarDunkel() = rundgang(Design.KLAR, dunkel = true)

    // Jahreszeiten: Bild und Bewegung hinter den Karten, auch auf der fast leeren Einkaufsliste
    @Test fun fruehling() = rundgang(Design.FRUEHLING)
    @Test fun sommer() = rundgang(Design.SOMMER)
    @Test fun herbst() = rundgang(Design.HERBST)
    @Test fun winter() = rundgang(Design.WINTER)
    @Test fun weihnachten() = rundgang(Design.WEIHNACHTEN)
    @Test fun silvester() = rundgang(Design.SILVESTER)
    @Test fun silvesterDunkel() = rundgang(Design.SILVESTER, dunkel = true)
    @Test fun geburtstag() = rundgang(Design.GEBURTSTAG)
    @Test fun geburtstagDunkel() = rundgang(Design.GEBURTSTAG, dunkel = true)
    @Test fun karneval() = rundgang(Design.KARNEVAL)
    @Test fun karnevalDunkel() = rundgang(Design.KARNEVAL, dunkel = true)
    @Test fun valentinstag() = rundgang(Design.VALENTINSTAG)
    @Test fun valentinstagDunkel() = rundgang(Design.VALENTINSTAG, dunkel = true)
    @Test fun ostern() = rundgang(Design.OSTERN)
    @Test fun osternDunkel() = rundgang(Design.OSTERN, dunkel = true)
    @Test fun halloween() = rundgang(Design.HALLOWEEN)
    @Test fun halloweenDunkel() = rundgang(Design.HALLOWEEN, dunkel = true)
    @Test fun fruehlingDunkel() = rundgang(Design.FRUEHLING, dunkel = true)
    @Test fun sommerDunkel() = rundgang(Design.SOMMER, dunkel = true)
    @Test fun herbstDunkel() = rundgang(Design.HERBST, dunkel = true)
    @Test fun winterDunkel() = rundgang(Design.WINTER, dunkel = true)
    @Test fun weihnachtenDunkel() = rundgang(Design.WEIHNACHTEN, dunkel = true)

    /** Bewegung mit einem Design ohne Jahreszeit: nur der Schnee, kein Bild. */
    @Test fun sonnigMitBewegung() {
        starten(Design.SONNIG, dunkel = false) { it.setzeBewegterHintergrund(true) }
        foto("d_sonnig_bewegung")
    }

    @Test
    @Config(qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
    fun querWeihnachten() {
        starten(Design.WEIHNACHTEN, dunkel = false)
        foto("d_weihnachten_quer")
    }

    @Test
    @Config(qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
    fun querOstern() {
        starten(Design.OSTERN, dunkel = false)
        foto("d_ostern_quer")
    }

    @Test
    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-xhdpi")
    fun tabletGeburtstag() {
        starten(Design.GEBURTSTAG, dunkel = false)
        foto("d_geburtstag_tablet")
    }

    @Test
    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-xhdpi")
    fun tabletWinter() {
        starten(Design.WINTER, dunkel = false)
        foto("d_winter_tablet")
    }

    /** Haken mitten im Aufspringen: Funken fliegen nur beim Abhaken, nicht bei schon Erledigtem. */
    @Test fun abhaken() {
        var erledigt by mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Row(Modifier.background(MaterialTheme.colorScheme.surface).padding(48.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                    AbhakKreis(erledigt, 60.dp)
                    AbhakKreis(true, 60.dp)
                }
            }
        }
        warten()
        compose.mainClock.autoAdvance = false
        erledigt = true
        compose.mainClock.advanceTimeBy(190)
        foto("d_abhaken")
    }

    @Test fun auswahl() {
        starten(Design.STANDARD, dunkel = false)
        compose.ausMenue("Einstellungen"); warten()
        foto("d_0_einstellungen")
        compose.onAllNodes(hasText("Aussehen") and hasClickAction()).onFirst().tippen(); warten()
        foto("d_0_auswahl")
        compose.onAllNodes(hasText("Bewegter Hintergrund") and hasClickAction()).onFirst().performScrollTo(); warten()
        foto("d_0_auswahl_jahreszeit")
        compose.onAllNodes(hasText("Selbst eine aussuchen") and hasClickAction()).onFirst().tippen(); warten()
        compose.onNodeWithContentDescription("Design Geburtstag", substring = true).performScrollTo(); warten()
        foto("d_0_auswahl_feste_1")
        compose.onNodeWithContentDescription("Design Silvester", substring = true).performScrollTo(); warten()
        foto("d_0_auswahl_feste_2")
    }

    @Test
    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-xhdpi")
    fun tabletBunt() {
        starten(Design.BUNT, dunkel = false)
        foto("d_bunt_tablet_woche")
    }

    private fun rundgang(design: Design, dunkel: Boolean = false) {
        starten(design, dunkel)
        val n = "d_${design.name.lowercase()}" + if (dunkel) "_dunkel" else ""
        foto("${n}_1_woche")
        if (design.jahreszeit != null) {
            compose.onAllNodes(hasContentDescription("Aufgaben", substring = true) and isSelectable()).onFirst().tippen(); warten(2000)
            foto("${n}_5_aufgaben")
            compose.onAllNodes(hasContentDescription("Einkauf", substring = true) and isSelectable()).onFirst().tippen(); warten(2000)
            foto("${n}_6_einkauf")
            compose.onAllNodes(hasContentDescription("Kalender") and isSelectable()).onFirst().tippen(); warten()
        }
        if (dunkel) return
        listOf("Monat" to "2_monat", "Planer" to "3_planer", "Tag" to "4_tag").forEach { (r, s) ->
            compose.onNode(hasText(r) and isSelectable()).tippen(); warten()
            foto("${n}_$s")
        }
    }

    private fun starten(design: Design, dunkel: Boolean, dazu: (Einstellungen) -> Unit = {}) {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val einstellungen = Einstellungen(compose.activity)
        einstellungen.setzeDesign(design)
        dazu(einstellungen)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, design = einstellungen.design, schrift = einstellungen.schrift.faktor) {
                FamilienZeitApp(einstellungen, konto, kalender)
            }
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

    private fun foto(name: String) {
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
