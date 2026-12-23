package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * Bilder auf großen Bildschirmen: Tablet quer (1280 x 800 dp), Tablet hochkant (800 x 1280 dp)
 * und aufgeklapptes Foldable (673 x 841 dp). Dateien beginnen mit „t_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class TabletBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-xhdpi")
    @Test fun quer() {
        starten()
        foto("t_1_quer_woche")
        terminAntippen(rechts = true)
        foto("t_2_quer_termin")
        listOf("Planer" to "t_3_quer_planer", "Monat" to "t_4_quer_monat", "Tag" to "t_5_quer_tag").forEach { (r, n) ->
            compose.onNode(hasText(r) and isSelectable()).tippen(); warten()
            foto(n)
        }
        compose.onAllNodes(hasContentDescription("Einkauf", substring = true) and hasClickAction()).onFirst().tippen(); warten()
        foto("t_6_quer_einkauf")
    }

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-xhdpi")
    @Test fun querDunkel() {
        starten(dunkel = true)
        foto("t_7_quer_woche_dunkel")
    }

    @Config(qualifiers = "de-rDE-w800dp-h1280dp-port-xhdpi")
    @Test fun hochkant() {
        starten()
        foto("t_8_hoch_woche")
        terminAntippen(rechts = false)
        foto("t_9_hoch_termin")
    }

    @Config(qualifiers = "de-rDE-w800dp-h1280dp-port-xhdpi")
    @Test fun hochkantEinstellungen() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        foto("t_10_hoch_einstellungen")
    }

    @Config(qualifiers = "de-rDE-w673dp-h841dp-xxhdpi")
    @Test fun foldable() {
        starten()
        foto("t_11_foldable_woche")
        compose.onNode(hasText("Planer") and isSelectable()).tippen(); warten()
        foto("t_12_foldable_planer")
    }

    /** Fast quadratisches Foldable (Pixel Fold aufgeklappt): Kalender über die ganze Breite. */
    @Config(qualifiers = "de-rDE-w851dp-h882dp-xhdpi")
    @Test fun foldableBreit() {
        starten()
        foto("t_13_fold_woche")
        compose.onAllNodes(hasContentDescription("Nächste Woche") and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("t_14_fold_naechste_woche")
        listOf("Tag" to "t_15_fold_tag", "Monat" to "t_16_fold_monat", "Planer" to "t_17_fold_planer", "Agenda" to "t_18_fold_agenda").forEach { (r, n) ->
            compose.onNode(hasText(r) and isSelectable()).tippen(); warten()
            foto(n)
        }
        compose.onNode(hasText("Tag") and isSelectable()).tippen(); warten()
        terminAntippen(rechts = true)
        foto("t_19_fold_tag_termin")
    }

    @Config(qualifiers = "de-rDE-w851dp-h882dp-xhdpi")
    @Test fun foldableBreitGrosseSchrift() {
        RuntimeEnvironment.setFontScale(1.3f)
        try {
            starten(dunkel = true)
            foto("t_20_fold_woche_gross_dunkel")
        } finally {
            RuntimeEnvironment.setFontScale(1f)
        }
    }

    /**
     * Termin mit Uhrzeit antippen. [rechts]: einen aus der Spalte „Als Nächstes“ (sonst einen aus der Liste „Agenda“).
     * Nur sichtbare zählen: die Wochen links und rechts der aktuellen sind schon vorbereitet, aber nicht zu sehen.
     */
    private fun terminAntippen(rechts: Boolean) {
        if (!rechts) {
            compose.onNode(hasText("Agenda") and isSelectable()).tippen(); warten()
        }
        val breite = compose.activity.window.decorView.width
        val alle = compose.onAllNodes(hasClickAction() and hasContentDescription(" Uhr", substring = true))
        val knoten = alle.fetchSemanticsNodes()
        val nr = knoten.indexOfFirst { n ->
            val b = n.boundsInWindow
            b.left >= 0 && b.right <= breite && b.top >= 0 && (!rechts || b.left > breite / 2)
        }
        if (nr >= 0) alle[nr].tippen()
        warten(1500)
    }

    private fun starten(dunkel: Boolean = false) {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                FamilienZeitApp(Einstellungen(compose.activity), konto, kalender)
            }
        }
        // Termine laden im Hintergrund (echter Thread): warten, bis sie da sind
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten()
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
