package de.gamingdoodz.familienzeit

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
 * Tutorial nach dem ersten Start und die Hilfe mit ihren Wegen.
 * Größe wie Kevs Galaxy S25 Ultra (384 dp, Schrift 115 %). Dateien beginnen mit „hi_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class HilfeBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var einstellungen: Einstellungen

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    /** Durch alle Schritte, danach kommt es nicht wieder von selbst, aus der Hilfe aber jederzeit. */
    @Test fun tutorial() {
        starten("ersteller")
        // Darunter ist nichts bedienbar
        assertFalse(menueDa())
        repeat(3) { i ->
            foto("hi_tutorial_${i + 1}")
            if (i < 2) { knopf("Weiter").tippen(); warten() }
        }
        assertTrue(da("Jemanden einladen") && da("Müllkalender einrichten"))
        zurueck()
        assertTrue(da("Weiter"))
        knopf("Weiter").tippen(); warten()
        knopf("Los geht’s").tippen(); warten()
        assertTrue(menueDa())
        assertFalse(einstellungen.fuehrungOffen)
        einstellungen.fuehrungVormerken()
        assertFalse(einstellungen.fuehrungOffen)

        compose.ausMenue("Hilfe"); warten()
        knopf("Tutorial starten").tippen(); warten()
        assertTrue(da("Überspringen"))
        knopf("Überspringen").tippen(); warten()
        assertTrue(menueDa())
    }

    @Test fun vorschlagFuehrtHin() {
        starten("ersteller")
        repeat(2) { knopf("Weiter").tippen(); warten() }
        knopf("Müllkalender einrichten").tippen(); warten()
        assertFalse(einstellungen.fuehrungOffen)
        zurueck()
        assertTrue(menueDa())
        assertFalse(da("Los geht’s"))
    }

    /** Beim ersten Öffnen: zwei Fragen, daraus eine fertige Ansicht, danach kommt das Tutorial. */
    @Test fun fragenAmAnfang() {
        starten("ersteller", mitFrage = true)
        assertFalse(menueDa())
        knopf("Weiter").assertIsNotEnabled()
        knopf("Familie mit Kindern").tippen(); warten()
        knopf("Termine, Einkauf und Haushalt").tippen(); warten()
        foto("hi_fragen")
        knopf("Weiter").tippen(); warten()
        foto("hi_vorschlag")
        zurueck(); warten()
        knopf("Alles auf einer Seite").tippen(); warten()
        knopf("Weiter").tippen(); warten()
        knopf("Groß und ruhig").performScrollTo().tippen(); warten()
        foto("hi_vorschlag_gross")
        knopf("Groß und ruhig").performScrollTo().tippen(); warten()
        knopf("Übernehmen").tippen(); warten()
        foto("hi_vorschlag_danach")
        assertEquals(listOf("HEUTE", "KALENDER", "EINKAUF", "AUFGABEN"), einstellungen.gestaltung.inDerLeiste.map { it.name })
        // Neue Nutzer beginnen mit drei Ansichten
        assertEquals(listOf("TAG", "WOCHE", "MONAT"), einstellungen.gestaltung.ansichten.map { it.name })
        knopf("Überspringen").tippen(); warten()
        assertTrue(menueDa())
        // Die App ist gleich dort, womit sie ab jetzt beginnt. Leer erklärt sich die Seite selbst, darum noch kein Tipp
        foto("hi_start_heute")
        assertFalse(da("Verstanden"))
    }

    @Test fun kind() {
        starten("kind")
        repeat(1) { knopf("Weiter").tippen(); warten() }
        assertFalse(da("Jemanden einladen") || da("Müllkalender einrichten"))
        foto("hi_tutorial_kind")
    }

    @Test fun dunkel() {
        starten("ersteller", dunkel = true)
        repeat(1) { knopf("Weiter").tippen(); warten() }
        foto("hi_tutorial_dunkel")
        knopf("Überspringen").tippen(); warten()
        compose.ausMenue("Hilfe"); warten()
        knopf("Ansichten").tippen(); warten()
        foto("hi_hilfe_dunkel")
    }

    @Test fun grosseSchrift() {
        RuntimeEnvironment.setFontScale(2f)
        starten("ersteller")
        repeat(2) { knopf("Weiter").tippen(); warten() }
        foto("hi_tutorial_schrift200")
    }

    @Config(qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
    @Test fun quer() {
        starten("ersteller")
        repeat(2) { i -> knopf("Weiter").tippen(); warten(); foto("hi_quer_${i + 2}") }
    }

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-240dpi")
    @Test fun tablet() {
        starten("ersteller")
        repeat(2) { i -> knopf("Weiter").tippen(); warten(); foto("hi_tablet_${i + 2}") }
        knopf("Los geht’s").tippen(); warten()
        compose.ausMenue("Hilfe"); warten()
        knopf("Ansichten").tippen(); warten()
        foto("hi_tablet_hilfe")
    }

    @Test fun hilfe() {
        starten("ersteller")
        knopf("Überspringen").tippen(); warten()
        compose.menueOeffnen()
        foto("hi_menue")
        compose.ausMenue("Hilfe"); warten()
        foto("hi_hilfe_1")
        knopf("Ansichten").tippen(); warten()
        foto("hi_hilfe_2")
        knopf("Müllkalender").apply { performScrollTo() }.tippen(); warten()
        foto("hi_hilfe_3")
        // TalkBack kommt auch ohne Treffen des Worts hin
        val aktionen = compose.onAllNodes(hasText("Abholtermine", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        assertEquals(listOf("Öffnen: Müllkalender"), aktionen.map { it.label })
        // Farbiges Wort öffnet die Seite, zurück geht es an derselben Stelle weiter
        wort("MUELL"); warten()
        assertFalse(da("Tutorial starten"))
        zurueck()
        assertTrue(linkDa("MUELL"))
        // Unterseite der Einstellungen: Zurück führt wieder zur Hilfe
        knopf("Aussehen").apply { performScrollTo() }.tippen(); warten()
        wort("AUSSEHEN"); warten()
        assertTrue(compose.onAllNodes(hasText("Hell oder dunkel")).fetchSemanticsNodes().isNotEmpty())
        zurueck()
        assertTrue(linkDa("AUSSEHEN"))
        // Ansicht: gleich zum Kalender, dort ist sie gewählt
        knopf("Ansichten").apply { performScrollTo() }.tippen(); warten()
        wort("MONAT"); warten()
        assertTrue(compose.onAllNodes(hasText("Monat") and isSelectable() and isSelected()).fetchSemanticsNodes().isNotEmpty())
        // Suche mit anderen Worten
        compose.ausMenue("Hilfe"); warten()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("tonne"); warten()
        assertTrue(da("Müllkalender"))
        assertFalse(da("Aussehen"))
        foto("hi_hilfe_suche")
    }

    private fun starten(rolle: String, dunkel: Boolean = false, mitFrage: Boolean = false) {
        compose.activity.getSharedPreferences("konto", Context.MODE_PRIVATE).edit().clear()
            .putString("nutzer", "kev").putString("name", "Kev")
            .putString("familie", "fam1").putString("familien_name", "Familie Sonnenschein")
            .putString("rolle", rolle)
            .putString("mitglieder", """[{"id":"kev","name":"Kev","role":"$rolle"}]""")
            .commit()
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(AppWidgetManager.getInstance(compose.activity)).setRequestPinAppWidgetSupported(true)
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        einstellungen = Einstellungen(compose.activity)
        einstellungen.fuehrungVormerken(neu = true)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, schrift = einstellungen.schrift.faktor) {
                FamilienZeitApp(einstellungen, konto, kalender)
            }
        }
        warten(2000)
        assertEquals(true, da("Überspringen"))
        // Vorher die Fragen am Anfang (nicht für Kinder), siehe fragenAmAnfang
        if (mitFrage) return
        if (compose.onAllNodes(hasText("Wie nutzt du die App?")).fetchSemanticsNodes().isNotEmpty()) { knopf("Überspringen").tippen(); warten() }
    }

    private fun menueDa() = compose.onAllNodes(hasContentDescription("Menü")).fetchSemanticsNodes().isNotEmpty()

    private fun da(text: String) = compose.onAllNodes(hasText(text) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()

    private fun knopf(text: String) = compose.onAllNodes(hasText(text) and hasClickAction()).onFirst()

    /** Alle farbigen Wörter, die gerade zu sehen sind, nach ihrem Weg. */
    private fun links(): Map<String, LinkAnnotation.Clickable> = buildMap {
        compose.onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            n.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { t: AnnotatedString ->
                t.getLinkAnnotations(0, t.length).forEach { l -> (l.item as? LinkAnnotation.Clickable)?.let { put(it.tag, it) } }
            }
        }
    }

    private fun linkDa(weg: String) = weg in links()

    private fun wort(weg: String) {
        val l = links().getValue(weg)
        compose.runOnUiThread { l.linkInteractionListener!!.onClick(l) }
    }

    private fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun zurueck() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        warten()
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
