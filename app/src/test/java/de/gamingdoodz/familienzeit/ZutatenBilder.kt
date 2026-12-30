package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.ui.essen.EssenInhalt
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Essensplan: Zutaten werden vorgeschlagen, dann „Was fehlt noch?“ zum Abhaken. Wie auf Kevs S25 Ultra. Dateien „z_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class ZutatenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val liste = listOf(Artikel("a", "Milch", "1 l"))

    private fun warten() { compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle() }

    private val vorlieben = androidx.compose.runtime.mutableStateOf(de.gamingdoodz.familienzeit.daten.Vorlieben())

    private fun zeigen(dunkel: Boolean = false, auswahl: List<Gericht>? = null) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                Hauptrahmen(bereich = Kachel.ESSEN, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 1 else 0 }) {
                    EssenInhalt(
                        gerichte = beispielEssen(),
                        montag = Aufgaben.wochenbeginn(heute),
                        heute = heute,
                        darfSchreiben = true,
                        onWoche = {},
                        onZurueck = null,
                        onSpeichern = { g, fertig -> fertig(g.copy(id = "neu")) },
                        onLoeschen = {},
                        onEinkaufen = {},
                        einkaufListe = liste,
                        auswahlStart = auswahl,
                        vorlieben = vorlieben.value,
                        onVorlieben = { vorlieben.value = it },
                    )
                }
            }
        }
        warten()
    }

    /** Neues Gericht: erst Ideen, dann „Lasagne“ getippt, Zutaten stehen schon da. */
    @Test fun vorschlag() {
        zeigen()
        compose.onAllNodes(hasContentDescription("Gericht eintragen") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        warten()
        captureScreenRoboImage("build/bilder/z0_ideen_hell.png")
        compose.onAllNodes(hasText("Vorlieben angeben") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        warten()
        compose.onAllNodes(hasText("Kinder mögen's") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onAllNodes(hasText("Fisch") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        warten()
        captureScreenRoboImage("build/bilder/z0_vorlieben_hell.png")
        compose.onAllNodes(hasText("Fertig") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        warten()
        captureScreenRoboImage("build/bilder/z0_ideen_kinder_hell.png")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Lasagne")
        warten()
        captureScreenRoboImage("build/bilder/z1_vorschlag_hell.png")
        // Speichern öffnet „Was fehlt noch?“
        compose.onAllNodes(hasText("Speichern") and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        warten()
        captureScreenRoboImage("build/bilder/z2_was_fehlt_hell.png")
        // Ein paar Sachen haben wir schon
        listOf("Lasagneplatten", "Zwiebel").forEach { t ->
            compose.onAllNodes(hasText(t, substring = true) and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        }
        warten()
        captureScreenRoboImage("build/bilder/z3_abgewaehlt_hell.png")
    }

    /** Zutaten der ganzen Woche auf einmal, dunkel. */
    @Test fun woche() {
        zeigen(dunkel = true, auswahl = beispielEssen().filter { it.zutaten.isNotBlank() && it.tag >= heute.minusDays(7) }.take(3))
        captureScreenRoboImage("build/bilder/z4_woche_dunkel.png")
    }
}
