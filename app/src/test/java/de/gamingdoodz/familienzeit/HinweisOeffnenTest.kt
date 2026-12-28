package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Benachrichtigung zu einem Termin angetippt, während in der App etwas anderes offen ist: der Termin muss aufgehen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class HinweisOeffnenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var kalender: Kalender
    private lateinit var termin: Termin

    @Before fun starten() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent { FamilienZeitTheme(dunkel = false) { FamilienZeitApp(einstellungen, konto, kalender) } }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten(1500)
        termin = kalender.daten.termine.first { it.alter == null && !it.imPapierkorb }
    }

    @Test fun ausDemKalender() = pruefeTermin()

    @Test fun ausEinerListe() {
        tippe(hasText("Einkauf") and isSelectable())
        pruefeTermin()
    }

    @Test fun ausDenEinstellungen() {
        ausMenue("Einstellungen")
        tippe(hasText("Familie") and hasClickAction())
        pruefeTermin()
    }

    @Test fun ausDerSuche() {
        tippe(hasContentDescription("Suchen") and hasClickAction())
        pruefeTermin()
    }

    @Test fun ausLeeremFormular() {
        tippe(hasContentDescription("Neuer Termin") and hasClickAction())
        pruefeTermin()
    }

    /** Angefangene Eingaben gehen nicht still verloren, auch beim zweiten Tippen wird gefragt. */
    @Test fun ausAngefangenemFormular() {
        tippe(hasContentDescription("Neuer Termin") and hasClickAction())
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Zahnarzt")
        warten()
        antippen()
        assertTrue("Keine Nachfrage", da(hasText("Termin verwerfen?")))
        tippe(hasText("Weiter bearbeiten") and hasClickAction())
        assertTrue("Eingabe weg", da(hasText("Zahnarzt")))
        antippen()
        tippe(hasText("Verwerfen") and hasClickAction())
        pruefeOffen()
    }

    @Test fun wocheAusEinerListe() {
        tippe(hasText("Agenda") and isSelectable())
        tippe(hasText("Einkauf") and isSelectable())
        compose.runOnUiThread { kalender.oeffneWoche = java.time.LocalDate.now().plusWeeks(1) }
        warten(1500)
        assertTrue("Woche nicht offen", da(hasText("Woche") and isSelectable() and isSelected()))
        assertNull(kalender.oeffneWoche)
    }

    private fun pruefeTermin() {
        antippen()
        pruefeOffen()
    }

    private fun antippen() {
        compose.runOnUiThread { kalender.oeffnen = termin.id to termin.beginn }
        warten(1500)
    }

    private fun pruefeOffen() {
        warten(1500)
        assertNull("Termin wurde nicht geöffnet", kalender.oeffnen)
        // Der Titel als Überschrift steht nur in den Details
        assertTrue("Details nicht offen", da(hasText(termin.titel) and isHeading()))
    }

    private fun da(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()

    private fun ausMenue(name: String) {
        compose.ausMenue(name)
        warten()
    }

    private fun tippe(m: SemanticsMatcher) {
        compose.onAllNodes(m).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        warten()
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
}
