package de.gamingdoodz.familienzeit

import android.Manifest
import android.os.Build
import android.view.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Rundgang auf einem echten Android (Emulator im Workflow „Emulator“) gegen einen frischen Test-Server:
 * Familie gründen, alle Ansichten, Termin anlegen und abgleichen, Familie, Einladen, Einstellungen, Papierkorb.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class Rundgang {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = compose.activity.application as FamilienZeit

    @Before fun erlaubnis() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun warte(matcher: SemanticsMatcher, ms: Long = 20_000) = compose.waitUntilAtLeastOneExists(matcher, ms)

    private fun tippe(matcher: SemanticsMatcher) {
        warte(matcher)
        // Liegt der Knopf unterhalb des sichtbaren Bereichs (z. B. weiter unten in den Einstellungen), erst hinscrollen
        runCatching { compose.onAllNodes(matcher).onFirst().performScrollTo() }
        compose.onAllNodes(matcher).onFirst().performClick()
        compose.waitForIdle()
    }

    private fun knopf(text: String) = hasText(text) and hasClickAction()

    private fun symbol(name: String) = hasContentDescription(name) and hasClickAction()

    /** Bei einem Fehler zeigen, was gerade auf dem Bildschirm ist. */
    @Test fun rundgang() {
        try {
            ablauf()
        } catch (e: Throwable) {
            val baum = runCatching { compose.onAllNodes(isRoot()).printToString(maxDepth = 30) }.getOrDefault("")
            throw AssertionError("${e.message}\n--- Bildschirm ---\n$baum", e)
        }
    }

    private fun ablauf() {
        // ---------- Begrüßung: Familie gründen ----------
        tippe(knopf("Familie gründen"))
        warte(hasSetTextAction())
        val felder = compose.onAllNodes(hasSetTextAction())
        felder[0].performTextInput("Kev")
        felder[1].performTextInput("Familie Emulator")
        tippe(knopf("Familie gründen"))
        // Erst der Wiederherstellungscode mit „Weiter“ (erscheint mit einer Animation: notfalls noch einmal tippen),
        // dann zwei Fragen, daraus eine fertige Ansicht, dann das Tutorial, das am Ende gleich zum Müllkalender führt.
        val fragen = knopf("Familie mit Kindern")
        for (versuch in 1..20) {
            Thread.sleep(1_000)
            compose.waitForIdle()
            if (compose.onAllNodes(fragen).fetchSemanticsNodes().isNotEmpty()) break
            runCatching { compose.onAllNodes(knopf("Weiter")).onFirst().performClick() }
        }
        tippe(fragen)
        tippe(knopf("Termine, Einkauf und Haushalt"))
        tippe(knopf("Weiter"))
        tippe(knopf("Übernehmen"))
        repeat(20) {
            if (compose.onAllNodes(knopf("Müllkalender einrichten")).fetchSemanticsNodes().isNotEmpty()) return@repeat
            Thread.sleep(1_000)
            runCatching { compose.onAllNodes(knopf("Weiter")).onFirst().performClick() }
            compose.waitForIdle()
        }
        tippe(knopf("Müllkalender einrichten"))
        // Der Rest geht von der üblichen Leiste mit allen Ansichten aus
        compose.runOnUiThread { app.einstellungen.setzeGestaltung(Gestaltung.standard()) }
        warte(symbol("Zurück"))
        tippe(symbol("Zurück"))
        warte(symbol("Menü"))
        compose.waitUntil(20_000) { app.konto.familieId != null }
        assertEquals("Familie Emulator", app.konto.familienName)

        // ---------- Ansichten ----------
        for (ansicht in listOf("Tag", "Planer", "Monat", "Agenda", "Woche")) tippe(hasText(ansicht) and isSelectable())

        // ---------- Termin anlegen ----------
        tippe(symbol("Neuer Termin"))
        warte(hasSetTextAction())
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Emulator-Termin")
        tippe(knopf("Speichern"))
        warte(hasContentDescription("Emulator-Termin", substring = true))
        compose.waitUntil(30_000) { app.kalender.wartend == 0 && app.kalender.daten.termine.any { it.titel == "Emulator-Termin" } }

        // Details öffnen und wieder schließen (in der Liste, kurz vor Mitternacht liegt der Termin schon in der nächsten Woche)
        tippe(hasText("Agenda") and isSelectable())
        tippe(hasContentDescription("Emulator-Termin", substring = true) and hasClickAction())
        warte(knopf("Bearbeiten"))
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        Thread.sleep(800)

        // ---------- Familie und Einladen ----------
        tippe(symbol("Menü"))
        tippe(knopf("Einstellungen"))
        tippe(knopf("Familie"))
        tippe(knopf("Jemanden einladen"))
        warte(hasContentDescription("QR-Code der Einladung"), 30_000)
        tippe(symbol("Zurück"))
        // Zurück auf Familie (der Knopf „Person ohne Handy“ liegt weiter unten in der Liste)
        warte(knopf("Jemanden einladen"))
        tippe(symbol("Zurück"))

        // ---------- Einstellungen und Papierkorb ----------
        tippe(knopf("Papierkorb"))
        tippe(symbol("Zurück"))
        warte(hasText("Dieses Handy"))
        tippe(symbol("Zurück"))
        assertNotNull(compose.onAllNodesWithContentDescription("Neuer Termin").fetchSemanticsNodes().firstOrNull())

        abendHinweis()
        wochenvorschau()
    }

    /**
     * Abend-Hinweis „Für morgen“ mit einem ganztägigen Termin von morgen (wie die Papiertonne):
     * Uhrzeit auf jetzt stellen, den Wecker klingeln lassen, die echte Benachrichtigung prüfen.
     */
    private fun abendHinweis() {
        val morgen = java.time.LocalDate.now().plusDays(1)
        runBlocking(Dispatchers.Main) {
            app.kalender.terminSpeichern(Termin("", "Papiertonne Emulator", morgen))
        }
        compose.waitUntil(30_000) { app.kalender.daten.termine.any { it.titel == "Papiertonne Emulator" } }
        val jetzt = java.time.LocalTime.now()
        app.getSharedPreferences("benachrichtigungen", android.content.Context.MODE_PRIVATE).edit().remove("abend_gezeigt").commit()
        runBlocking(Dispatchers.Main) {
            app.einstellungen.setzeAbend(true)
            app.einstellungen.setzeAbendZeit(jetzt.hour * 60 + jetzt.minute)
            app.benachrichtigungen.klingeln()
        }
        val nm = app.getSystemService(android.app.NotificationManager::class.java)
        // Android trägt Benachrichtigungen erst kurz nach notify() ein, darum bis zu 10 s warten
        var abend = nm.activeNotifications.firstOrNull { it.id == 4 }
        for (i in 1..100) {
            if (abend != null) break
            Thread.sleep(100)
            abend = nm.activeNotifications.firstOrNull { it.id == 4 }
        }
        assertNotNull("Abend-Hinweis fehlt", abend)
        val extras = abend!!.notification.extras
        val text = (listOf(extras.getCharSequence("android.title"), extras.getCharSequence("android.text")) +
            (extras.getCharSequenceArray("android.textLines")?.toList() ?: emptyList())).joinToString(" | ")
        android.util.Log.i("Rundgang", "ABEND $text")
        assertTrue("Termin fehlt im Abend-Hinweis: $text", text.contains("Ganztägig: Papiertonne Emulator"))
        assertTrue("Titel: $text", extras.getCharSequence("android.title").toString() == "Für morgen")
    }

    /** Wochenvorschau mit dem Termin vom Abend-Hinweis: echte Benachrichtigung zeigen und antippen, die Woche muss aufgehen. */
    private fun wochenvorschau() {
        val morgen = java.time.LocalDate.now().plusDays(1)
        // Den Tag davor als Sonntag nehmen: der Termin liegt so an jedem Wochentag in der gezeigten Woche
        val sonntag = morgen.with(java.time.temporal.TemporalAdjusters.previous(java.time.DayOfWeek.SUNDAY))
        runBlocking(Dispatchers.Main) { app.benachrichtigungen.wochenvorschauZeigen(sonntag) }
        val nm = app.getSystemService(android.app.NotificationManager::class.java)
        var woche = nm.activeNotifications.firstOrNull { it.id == 10 }
        for (i in 1..100) {
            if (woche != null) break
            Thread.sleep(100)
            woche = nm.activeNotifications.firstOrNull { it.id == 10 }
        }
        assertNotNull("Wochenvorschau fehlt", woche)
        val extras = woche!!.notification.extras
        val titel = extras.getCharSequence("android.title").toString()
        val text = extras.getCharSequence("android.bigText").toString()
        android.util.Log.i("Rundgang", "WOCHE $titel | $text")
        assertTrue("Titel: $titel", titel.startsWith("Nächste Woche (KW "))
        assertTrue("Termin fehlt in der Wochenvorschau: $text", text.contains("Papiertonne Emulator"))
        tippe(hasText("Agenda") and isSelectable())
        InstrumentationRegistry.getInstrumentation().runOnMainSync { app.kalender.oeffneWoche = morgen }
        warte(hasText("Woche") and isSelectable() and androidx.compose.ui.test.isSelected())
    }
}
