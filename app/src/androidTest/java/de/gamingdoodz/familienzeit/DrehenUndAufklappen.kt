package de.gamingdoodz.familienzeit

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drehen, Auf- und Zuklappen: Halb Getipptes und offene Fenster bleiben stehen, die App startet nicht neu.
 * Google verlangt das ab April 2027 für neue Versionen (Qualitätsstufe 3 für aufklappbare Handys).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class DrehenUndAufklappen {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val instr = InstrumentationRegistry.getInstrumentation()

    private fun befehl(text: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(text)).use { it.readBytes() }
    }

    private fun tippe(matcher: SemanticsMatcher) {
        compose.waitUntilAtLeastOneExists(matcher, 20_000)
        // Nicht jedes Ziel liegt in einer Liste
        runCatching { compose.onAllNodes(matcher).onFirst().performScrollTo() }.onFailure { Log.i("KLAPPT", "Ohne Rollen: ${it.message?.lineSequence()?.first()}") }
        compose.onAllNodes(matcher).onFirst().performClick()
        compose.waitForIdle()
    }

    private fun breite() = compose.activity.resources.configuration.screenWidthDp

    private fun warteAufBreite(was: String, passt: (Int) -> Boolean) {
        val ende = System.currentTimeMillis() + 15_000
        while (!passt(breite()) && System.currentTimeMillis() < ende) Thread.sleep(200)
        assertTrue("$was: Breite ist ${breite()} dp", passt(breite()))
        compose.waitForIdle()
        Thread.sleep(500)
    }

    private fun quer() { instr.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90); warteAufBreite("Quer") { it in 700..1100 } }
    private fun hochkant() { instr.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0); warteAufBreite("Hochkant") { it < 600 } }

    /** Wie ein aufgeklapptes, fast quadratisches Foldable (rund 850 x 880 dp). */
    private fun aufklappen() { befehl("wm size 1702x1764"); befehl("wm density 320"); warteAufBreite("Aufgeklappt") { it in 840..860 } }
    private fun zuklappen() { befehl("wm size reset"); befehl("wm density reset"); warteAufBreite("Zugeklappt") { it < 600 } }

    @After fun zuruecksetzen() {
        befehl("wm size reset")
        befehl("wm density reset")
        instr.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
    }

    private fun stehtNochDa(text: String, wann: String) {
        // Die Breite stimmt schon, bevor die Seite fertig umgebaut ist: kurz warten. Wirklich Verlorenes kommt nicht wieder.
        val ende = System.currentTimeMillis() + 5_000
        var da: Boolean
        do {
            compose.waitForIdle()
            da = compose.onAllNodes(hasText(text) and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            if (!da) Thread.sleep(200)
        } while (!da && System.currentTimeMillis() < ende)
        assertTrue("„$text“ ist weg nach: $wann", da)
    }

    /** Beim Messen kann ein Fehler im Test landen und kurz danach die App mit einem anderen abstürzen: den ersten festhalten. */
    private fun mitProtokoll(was: String, schritt: () -> Unit) {
        Log.i("KLAPPT", was)
        try {
            schritt()
        } catch (e: Throwable) {
            Log.e("KLAPPT", "Fehler bei: $was", e)
            throw e
        }
    }

    private fun alleLagen(text: String) = mitProtokoll(text) {
        quer(); Log.i("KLAPPT", "quer"); stehtNochDa(text, "quer gedreht")
        hochkant(); Log.i("KLAPPT", "hochkant"); stehtNochDa(text, "zurückgedreht")
        aufklappen(); Log.i("KLAPPT", "aufklappen"); stehtNochDa(text, "aufgeklappt")
        zuklappen(); Log.i("KLAPPT", "zuklappen"); stehtNochDa(text, "zugeklappt")
    }

    private fun zurueck() {
        instr.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        Thread.sleep(800)
    }

    @Test fun getipptesBleibt() = mitProtokoll("Ablauf") {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instr.uiAutomation.grantRuntimePermission(BuildConfig.APPLICATION_ID, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        hochkant()
        val anfang = compose.activity
        tippe(hasText("Erst mal umsehen") and hasClickAction())
        tippe(hasText("Überspringen") and hasClickAction()) // Fragen am Anfang
        compose.waitUntilAtLeastOneExists(hasText("Termin eintragen"), 20_000)
        tippe(hasText("Überspringen") and hasClickAction()) // Tutorial

        // Einkaufsliste: Text im Feld, noch nicht eingetragen
        tippe(hasContentDescription("Einkauf", substring = true) and isSelectable())
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 20_000)
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Hafermilch")
        alleLagen("Hafermilch")

        // Neue Aufgabe: offenes Fenster mit halb ausgefülltem Titel
        tippe(hasContentDescription("Aufgaben", substring = true) and isSelectable())
        tippe(hasContentDescription("Neue Aufgabe") and hasClickAction())
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 20_000)
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Blumen gießen")
        alleLagen("Blumen gießen")
        repeat(3) { if (compose.onAllNodes(hasText("Blumen gießen")).fetchSemanticsNodes().isNotEmpty()) zurueck() }

        // Neuer Termin: eigene Seite
        tippe(hasContentDescription("Kalender") and isSelectable())
        tippe(hasContentDescription("Neuer Termin") and hasClickAction())
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 20_000)
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Zahnarzt Test")
        alleLagen("Zahnarzt Test")

        assertSame("Die App wurde beim Drehen oder Aufklappen neu gestartet", anfang, compose.activity)
    }
}
