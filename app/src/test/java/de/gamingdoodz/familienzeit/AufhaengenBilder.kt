package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.ui.druck.DruckBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Seite „Zum Aufhängen“ mit Aufgaben, Gerichten und wichtigen Nummern (alles erfunden). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class AufhaengenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val montag = LocalDate.of(2027, 1, 11)

    @Test fun hell() = seite(false)
    @Test fun dunkel() = seite(true)

    private fun seite(dunkel: Boolean) {
        val m = if (dunkel) "dunkel" else "hell"
        val daten = Beispieldaten.erzeugen(montag)
        val leute = daten.personen.map { it.id }
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = 1.15f) {
                DruckBildschirm(
                    daten,
                    listOf(
                        Aufgabe("1", "Tisch decken", leute.takeLast(2), takt = AufgabenTakt.TAEGLICH, sterne = 1),
                        Aufgabe("2", "Einkaufen", leute.take(1), montag.plusDays(4)),
                        Aufgabe("3", "Pflanzen gießen", takt = AufgabenTakt.WOECHENTLICH),
                    ),
                    listOf(Gericht("1", montag, titel = "Lasagne"), Gericht("2", montag.plusDays(2), titel = "Gemüsesuppe")),
                    onZurueck = {}, heute = montag,
                    infos = listOf(Info("1", "Kinderarzt", "030 1234567", "Musterstraße 1"), Info("2", "Oma und Opa", "030 7654321"), Info("3", "WLAN", notiz = "Steht am Router")),
                )
            }
        }
        listOf("Aufgabenplan" to "aufgaben", "Essensplan" to "essen", "Notfallblatt" to "notfall").forEach { (titel, datei) ->
            compose.onAllNodes(hasText(titel) and isSelectable()).onFirst().performScrollTo().performClick()
            gezeichnet()
            captureScreenRoboImage("build/bilder/a_${datei}_$m.png")
        }
        compose.onNodeWithText("Notizen dazu").performScrollTo()
        gezeichnet()
        captureScreenRoboImage("build/bilder/a_notfall_wahl_$m.png")
        compose.onNodeWithText("WLAN").performClick()
        compose.waitForIdle()
    }

    /** Die Blätter entstehen in echter Zeit im Hintergrund. */
    private fun gezeichnet() = repeat(8) { Thread.sleep(400); compose.mainClock.advanceTimeBy(200); compose.waitForIdle() }
}
