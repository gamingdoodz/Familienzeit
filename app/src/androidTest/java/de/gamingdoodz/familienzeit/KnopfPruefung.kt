package de.gamingdoodz.familienzeit

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.util.Log
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorlage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

/**
 * Tippt jeden sichtbaren Knopf auf jedem Bildschirm einmal an und prüft, ob danach irgendetwas passiert
 * (anderer Bildschirm, Dialog, Schalter um, Meldung, andere App geöffnet …). Knöpfe ohne Wirkung werden gesammelt
 * und am Ende als Fehler gemeldet. Nach jeder Wirkung startet die App neu, damit jeder Knopf vom selben Stand aus geprüft wird.
 *
 * Läuft im Workflow „Emulator“ zweimal: ohne Familie (Beispielfamilie, Argument modus=beispiel) und mit Familie.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class KnopfPruefung {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<FamilienZeit>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val beispiel get() = InstrumentationRegistry.getArguments().getString("modus") == "beispiel"

    private var szene: ActivityScenario<MainActivity>? = null
    private val ohneWirkung = mutableListOf<String>()
    private val nurBedienhilfe = mutableListOf<String>()
    private var geprueft = 0
    private val beginn = System.currentTimeMillis()
    /** Höchstens so lange prüfen, danach mit dem bisherigen Ergebnis aufhören. */
    private val zeitUm get() = System.currentTimeMillis() - beginn > 16 * 60_000L
    private val ausgelassen = mutableListOf<String>()

    @Before fun erlaubnis() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(BuildConfig.APPLICATION_ID, Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @After fun schliessen() {
        szene?.close()
    }

    private fun warte(matcher: SemanticsMatcher, ms: Long = 20_000) = compose.waitUntilAtLeastOneExists(matcher, ms)

    private fun tippe(matcher: SemanticsMatcher) {
        warte(matcher)
        compose.onAllNodes(matcher).onFirst().apply { runCatching { performScrollTo() } }.performClick()
        compose.waitForIdle()
        Thread.sleep(600)
    }

    private fun knopf(text: String) = hasText(text) and hasClickAction()
    private fun symbol(name: String) = hasContentDescription(name) and hasClickAction()
    private fun reiter(name: String) = hasText(name) and isSelectable()

    private fun appVorne(): Boolean {
        var vorne = false
        instrumentation.runOnMainSync {
            vorne = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).any { it is MainActivity }
        }
        return vorne
    }

    // ---------------- Start und Testdaten ----------------

    private fun einrichten() {
        szene = ActivityScenario.launch(MainActivity::class.java)
        if (beispiel) {
            tippe(knopf("Erst mal umsehen"))
        } else {
            tippe(knopf("Familie gründen"))
            warte(hasSetTextAction())
            val felder = compose.onAllNodes(hasSetTextAction())
            felder[0].performTextInput("Kev")
            felder[1].performTextInput("Familie Knopf")
            tippe(knopf("Familie gründen"))
            warte(knopf("Zum Kalender"), 30_000)
            repeat(5) {
                if (compose.onAllNodes(knopf("Zum Kalender")).fetchSemanticsNodes().isEmpty()) return@repeat
                Thread.sleep(1_000)
                runCatching { compose.onAllNodes(knopf("Zum Kalender")).onFirst().performClick() }
                compose.waitForIdle()
            }
            compose.waitUntil(20_000) { app.konto.familieId != null }
        }
        warte(symbol("Einstellungen"))
    }

    /** Sorgt dafür, dass es eine Person, einen Termin, eine Vorlage und etwas im Papierkorb gibt (nur mit Familie). */
    private fun testdaten() {
        if (beispiel) return
        val k = app.kalender
        runBlocking {
            val lena = k.daten.personen.firstOrNull { it.name == "Lena" } ?: k.personSpeichern(Person("", "Lena", 3, geburtstag = LocalDate.now().minusYears(6).plusDays(10)))
            val heute = LocalDate.now()
            val t = k.daten.termine.firstOrNull { it.titel == "Prüftermin" } ?: k.termin(k.daten.papierkorb.firstOrNull { it.titel == "Prüftermin" }?.id.orEmpty())
            when {
                t == null -> k.terminSpeichern(
                    Termin("", "Prüftermin", heute, von = LocalTime.of(23, 0), bis = LocalTime.of(23, 30), personen = listOf(lena.id), ort = "Marktplatz 1, Berlin", notiz = "Turnbeutel", erinnerungen = listOf(15)),
                )
                t.imPapierkorb -> k.ausPapierkorb(t.id)
            }
            if (k.daten.papierkorb.none { it.titel == "Alter Termin" }) {
                val alt = k.daten.termine.firstOrNull { it.titel == "Alter Termin" } ?: k.terminSpeichern(Termin("", "Alter Termin", heute.minusDays(2)))
                k.inPapierkorb(alt.id)
            }
            if (k.daten.vorlagen.none { it.titel == "Turnen" && !it.vorschlag }) {
                k.vorlageSpeichern(Vorlage("", "Turnen", von = LocalTime.of(15, 0), personen = listOf(lena.id)))
            }
        }
        compose.waitUntil(10_000) { app.kalender.daten.termine.any { it.titel == "Prüftermin" } }
    }

    private fun neuStarten() {
        repeat(3) { if (!appVorne()) instrumentation.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); Thread.sleep(300) }
        szene?.close()
        app.einstellungen.setzeKinderStart(false)
        testdaten()
        szene = ActivityScenario.launch(MainActivity::class.java)
        warte(symbol("Einstellungen"))
        compose.waitForIdle()
    }

    // ---------------- Vergleich vorher/nachher ----------------

    /** Alles, was ein Mensch oder TalkBack bemerken würde, als Text (ohne Lage auf dem Bildschirm und ohne Funktionen). */
    private fun bild(): String {
        val sb = StringBuilder()
        fun gehe(n: SemanticsNode, tiefe: Int) {
            sb.append(tiefe).append('|')
            for ((k, v) in n.config) {
                sb.append(k.name)
                when {
                    v is AccessibilityAction<*> || v is Function<*> -> Unit
                    v is List<*> && v.firstOrNull() is CustomAccessibilityAction -> sb.append('=').append(v.joinToString { (it as CustomAccessibilityAction).label })
                    else -> sb.append('=').append(v)
                }
                sb.append(';')
            }
            sb.append('\n')
            n.children.forEach { gehe(it, tiefe + 1) }
        }
        compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).forEach { gehe(it, 0) }
        return sb.toString()
    }

    private fun name(n: SemanticsNode): String {
        val c = n.config
        val teile = c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        return teile.joinToString(" ").replace('\n', ' ').take(70).ifBlank { "(ohne Namen)" }
    }

    /** Antippbare, eingeschaltete Elemente, die waagerecht im Bild liegen (nicht die Nachbarseiten beim Blättern). */
    private fun knoepfe(): List<Pair<Int, String>> {
        val breite = compose.onAllNodes(isRoot()).fetchSemanticsNodes().maxOf { it.boundsInWindow.right }
        return compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapIndexedNotNull { i, n ->
            val b = n.boundsInWindow
            if (SemanticsProperties.Disabled in n.config || b.right <= 1f || b.left >= breite - 1f || b.width < 1f) null else i to name(n)
        }
    }

    private fun pruefe(bildschirm: String, hin: () -> Unit) {
        if (zeitUm) {
            ausgelassen += bildschirm
            return
        }
        neuStarten()
        hin()
        val liste = runCatching { knoepfe() }.getOrElse {
            ohneWirkung += "$bildschirm: nicht erreichbar (${it.message?.take(80)})"
            return
        }
        Log.i(TAG, "$bildschirm: ${liste.size} Knöpfe")
        var frisch = true
        for ((index, label) in liste) {
            if (zeitUm) {
                ausgelassen += "$bildschirm (ab $label)"
                return
            }
            if (!frisch) {
                neuStarten()
                if (runCatching { hin() }.isFailure) {
                    ohneWirkung += "$bildschirm: nach Neustart nicht mehr erreichbar"
                    return
                }
            }
            frisch = false
            val alle = compose.onAllNodes(hasClickAction())
            val knoten = runCatching { alle[index].fetchSemanticsNode() }.getOrNull()
            if (knoten == null || name(knoten) != label) {
                Log.i(TAG, "$bildschirm › $label: nicht wiedergefunden")
                continue
            }
            runCatching { alle[index].performScrollTo() }
            compose.waitForIdle()
            Thread.sleep(300)
            val vorher = bild()
            geprueft++
            runCatching { alle[index].performClick() }
            Thread.sleep(1_200)
            if (!appVorne()) continue
            compose.waitForIdle()
            if (bild() != vorher) continue
            // Tippen hat nichts bewirkt: geht es wenigstens über die Bedienhilfe (dann liegt etwas darüber)?
            runCatching { compose.onAllNodes(hasClickAction())[index].performSemanticsAction(SemanticsActions.OnClick) }
            Thread.sleep(1_200)
            val wirkt = !appVorne() || runCatching { compose.waitForIdle(); bild() != vorher }.getOrDefault(true)
            val text = "$bildschirm › $label"
            if (wirkt) nurBedienhilfe += text else ohneWirkung += text
            Log.w(TAG, "$text: ${if (wirkt) "Tippen wirkt nicht, Bedienhilfe schon" else "keine Wirkung"}")
            frisch = !wirkt
        }
    }

    @Test fun jederKnopfTutEtwas() {
        einrichten()
        val kal = "Kalender"
        pruefe("$kal Woche") {}
        for (a in listOf("Tag", "Planer", "Monat", "Liste")) pruefe("$kal $a") { tippe(reiter(a)) }
        if (!beispiel) pruefe("Termin-Details") {
            tippe(reiter("Liste"))
            tippe(hasContentDescription("Prüftermin", substring = true) and hasClickAction())
            warte(knopf("Bearbeiten"))
        }
        pruefe("Neuer Termin") { tippe(symbol("Neuer Termin")); warte(knopf("Speichern")) }
        pruefe("Termin per Sprache") { tippe(symbol("Termin per Sprache")); Thread.sleep(800) }
        pruefe("Suche") { tippe(symbol("Suchen")) }
        pruefe("Kinderansicht") { tippe(symbol("Kinderansicht")) }
        pruefe("Familie") { tippe(symbol("Familie")) }
        if (!beispiel) {
            pruefe("Person") { tippe(symbol("Familie")); tippe(hasText("Lena", substring = true) and hasClickAction()) }
            pruefe("Einladen") { tippe(symbol("Familie")); tippe(knopf("Jemanden einladen")); warte(hasContentDescription("QR-Code der Einladung"), 30_000) }
        }
        pruefe("Einstellungen") { tippe(symbol("Einstellungen")) }
        pruefe("Vorlagen") { tippe(symbol("Einstellungen")); tippe(knopf("Vorlagen")) }
        if (!beispiel) pruefe("Vorlage bearbeiten") { tippe(symbol("Einstellungen")); tippe(knopf("Vorlagen")); tippe(hasText("Turnen") and hasClickAction()) }
        pruefe("Papierkorb") { tippe(symbol("Einstellungen")); tippe(knopf("Papierkorb")) }
        pruefe("Import, Export, Sicherung") { tippe(symbol("Einstellungen")); tippe(knopf("Import, Export und Sicherung")) }
        pruefe("Google Kalender") { tippe(symbol("Einstellungen")); tippe(knopf("Google Kalender und Abo")) }

        val bericht = buildString {
            appendLine("Knopfprüfung (${if (beispiel) "Beispielfamilie" else "mit Familie"}): $geprueft Knöpfe angetippt")
            if (ohneWirkung.isNotEmpty()) appendLine("OHNE WIRKUNG:").also { ohneWirkung.forEach { appendLine("  - $it") } }
            if (ausgelassen.isNotEmpty()) appendLine("AUS ZEITGRÜNDEN NICHT GEPRÜFT: ${ausgelassen.joinToString()}")
            if (nurBedienhilfe.isNotEmpty()) appendLine("TIPPEN KOMMT NICHT AN (nur Bedienhilfe):").also { nurBedienhilfe.forEach { appendLine("  - $it") } }
        }
        bericht.lines().forEach { Log.i(TAG, it) }
        if (ohneWirkung.isNotEmpty() || nurBedienhilfe.isNotEmpty()) throw AssertionError(bericht)
    }

    private companion object {
        const val TAG = "KnopfPruefung"
    }
}
