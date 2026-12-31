package de.gamingdoodz.familienzeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.Bausteinart
import de.gamingdoodz.familienzeit.ui.heute.Groesse
import de.gamingdoodz.familienzeit.ui.heute.HeuteBildschirm
import de.gamingdoodz.familienzeit.ui.heute.HeuteDaten
import de.gamingdoodz.familienzeit.ui.heute.HeuteZiele
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.hilfe.LocalSeitentipps
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipp
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipps
import androidx.compose.runtime.CompositionLocalProvider
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
import de.gamingdoodz.familienzeit.ui.listen.Werkzeuge
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Startseite „Heute“ angesehen und bearbeitet, mit erfundener Familie. Dateien beginnen mit „he_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class HeuteBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    private var seite by mutableStateOf(Startseite.STANDARD)
    private var daten by mutableStateOf<HeuteDaten?>(null)
    private val getippt = mutableListOf<String>()
    private val heute = LocalDate.now()

    private fun beispiel(): HeuteDaten {
        val roh = Beispieldaten.erzeugen(heute)
        val (_, aufgaben, haken) = beispielAufgaben()
        val p = roh.personen.map { it.id }
        val termine = listOf(
            Termin("t1", "Turnen", heute, von = LocalTime.of(16, 0), bis = LocalTime.of(17, 0), personen = listOf(p.last())),
            Termin("t2", "Pizza backen", heute, von = LocalTime.of(18, 30), personen = p),
            Termin("t3", "Zoo mit Gerda", heute.plusDays(1), personen = listOf(p.first())),
            Termin("t4", "Urlaub an der See", heute.plusDays(24), ende = heute.plusDays(31), countdown = true),
            Termin("t5", "Geburtstag Markus Herbst", heute.plusDays(4)),
        )
        return HeuteDaten(
            Kalenderdaten(roh.personen, termine), beispielEinkauf().second, aufgaben, haken,
            beispielEssen().map { if (it.id == "5") it.copy(tag = heute) else if (it.id == "3") it.copy(tag = heute.plusDays(1)) else it.copy(tag = heute.minusDays(9)) },
            beispielInfos() + de.gamingdoodz.familienzeit.daten.Info("f1", "TÜV", frist = de.gamingdoodz.familienzeit.daten.Frist(heute.plusDays(20))), zettel = listOf(de.gamingdoodz.familienzeit.daten.Zettel("z1", "Schlüssel liegt bei Gerda", heute.plusDays(1))), ich = p.first(), jetzt = heute.atTime(14, 0),
        )
    }

    @Test fun ansehen() {
        starten()
        foto("he_1_heute")
        // Abhaken: kurz mit Haken, dann weg, und Rückgängig wird angeboten
        knopf("Bananen").tippen()
        warten(600)
        assertEquals(listOf("einkauf 1 true"), getippt)
        foto("he_2_abgehakt")
        knopf("Rückgängig").tippen(); warten()
        assertEquals("einkauf 1 false", getippt.last())
        compose.onNode(hasContentDescription("Turnen", substring = true)).tippen(); warten(100)
        assertEquals("termin t1", getippt.last())
    }

    /** Wie auf dem Startbildschirm: lange drücken, dann hängt der Baustein am Finger; die Griffe machen ihn größer. */
    @Test fun ziehenUndGroesse() {
        starten()
        val wurzel = compose.onRoot()
        val von = compose.onAllNodes(hasText("Kinderarzt anrufen")).onFirst().fetchSemanticsNode().boundsInRoot.center
        val nach = compose.onAllNodes(hasText("Termine")).onFirst().fetchSemanticsNode().boundsInRoot.center
        wurzel.performTouchInput { down(von) }
        warten(700)
        wurzel.performTouchInput { moveBy((nach - von) / 2f) }
        warten(200)
        wurzel.performTouchInput { moveTo(nach) }
        warten(200)
        foto("he_3_ziehen")
        wurzel.performTouchInput { up() }
        warten()
        assertEquals("erst mit Speichern", Startseite.STANDARD, seite)
        foto("he_4_gewaehlt")
        // Griff rechts nach innen: halbe Breite. Griff unten nach unten: größer
        val r = compose.onNode(hasContentDescription("Aufgaben") and hasClickAction() and androidx.compose.ui.test.isSelected()).fetchSemanticsNode().boundsInRoot
        wurzel.performTouchInput { down(r.centerRight); moveBy(androidx.compose.ui.geometry.Offset(-40f, 0f)); moveBy(androidx.compose.ui.geometry.Offset(-150f, 0f)); up() }
        warten()
        val r2 = compose.onNode(hasContentDescription("Aufgaben") and hasClickAction() and androidx.compose.ui.test.isSelected()).fetchSemanticsNode().boundsInRoot
        wurzel.performTouchInput { down(r2.bottomCenter); moveBy(androidx.compose.ui.geometry.Offset(0f, 40f)); moveBy(androidx.compose.ui.geometry.Offset(0f, 150f)); up() }
        warten()
        foto("he_5_groesse")
        knopf("Speichern").tippen(); warten()
        assertEquals(listOf(4, 1, 2, 3, 5), seite.bausteine.map { it.nr })
        assertTrue("schmaler", !seite.finde(4)!!.breit)
        assertEquals(Groesse.GROSS, seite.finde(4)!!.groesse)
    }

    @Test fun rueckgaengigUndVerwerfen() {
        starten()
        knopf("Anpassen").performScrollTo().tippen(); warten()
        knopf("Einkauf").tippen(); warten()
        knopf("Nach unten").tippen(); warten()
        knopf("Rückgängig").tippen(); warten()
        // Alles zurückgenommen: keine Frage
        knopf("Zurück").tippen(); warten()
        assertTrue(!da("Änderungen speichern?") && !da("Baustein dazu"))
        knopf("Anpassen").performScrollTo().tippen(); warten()
        knopf("Einkauf").tippen(); warten()
        knopf("Entfernen").tippen(); warten()
        knopf("Zurück").tippen(); warten()
        foto("he_15_frage")
        knopf("Verwerfen").tippen(); warten()
        assertTrue(!da("Baustein dazu"))
        assertEquals(Startseite.STANDARD, seite)
    }

    @Test fun mitKnoepfen() {
        starten()
        knopf("Anpassen").performScrollTo().tippen(); warten()
        foto("he_6_anpassen")
        knopf("Einkauf").tippen(); warten()
        knopf("Nach unten").tippen(); warten()
        knopf("Ändern").tippen(); warten()
        foto("he_7_aendern")
        knopf("Groß").tippen(); knopf("Ganz").tippen(); warten()
        zurueck()
        knopf("Speichern").tippen(); warten()
        assertEquals(listOf(1, 3, 2, 4, 5), seite.bausteine.map { it.nr })
        assertTrue(seite.finde(2)!!.let { it.breit && it.groesse == Groesse.GROSS })
        knopf("Anpassen").performScrollTo().tippen(); warten()
        knopf("Einkauf").tippen(); warten()
        knopf("Entfernen").tippen(); warten()
        // Neue Überschrift
        knopf("Baustein dazu").tippen(); warten()
        foto("he_8_dazu")
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).also { l ->
            l.performSemanticsAction(SemanticsActions.ScrollToIndex) { it(20.coerceAtMost(Bausteinart.entries.size - 1)) }
        }
        warten()
        foto("he_9_dazu_unten")
        compose.onNode(androidx.compose.ui.test.hasScrollToNodeAction()).performSemanticsAction(SemanticsActions.ScrollToIndex) { it(8) }
        warten()
        knopf("Überschrift hinzufügen").tippen(); warten()
        compose.onNode(hasSetTextAction()).performTextInput("Für später"); warten()
        foto("he_10_ueberschrift")
        zurueck()
        knopf("Speichern").tippen(); warten()
        assertEquals(null, seite.finde(2))
        assertEquals("Für später", seite.bausteine.last().text)
        assertTrue(!da("Baustein dazu"))
    }

    /** Alles auf einmal, mit eigenen Überschriften, Text und Bild. */
    @Test fun alles() {
        seite = voll()
        starten()
        foto("he_11_voll")
        knopf("Als Startseite").performScrollTo(); warten()
        foto("he_12_voll_unten")
    }

    /** Beim ersten Öffnen steht oben ein Satz, bis „Verstanden“. */
    @Test fun tipp() {
        var gesehen by mutableStateOf(false)
        starten(tipps = Seitentipps({ it == Seitentipp.HEUTE && !gesehen }, { gesehen = true }))
        foto("he_tipp")
        knopf("Verstanden").tippen(); warten()
        assertTrue(gesehen && !da("Verstanden"))
    }

    @Test fun leer() {
        daten = HeuteDaten(Kalenderdaten(emptyList(), emptyList()), jetzt = heute.atTime(14, 0))
        starten()
        assertTrue(da("Heute steht nichts an"))
        foto("he_13_leer")
        knopf("Anpassen").tippen(); warten()
        foto("he_14_leer_anpassen")
    }

    @Test fun dunkel() { seite = voll(); starten(dunkel = true); foto("he_dunkel") }

    @Test fun grosseSchrift() {
        RuntimeEnvironment.setFontScale(2f)
        starten(); foto("he_schrift200")
        knopf("Anpassen").performScrollTo().tippen(); warten()
        knopf("Termine").tippen(); warten(); foto("he_schrift200_anpassen")
    }

    @Test fun schrift130() { RuntimeEnvironment.setFontScale(1.3f); starten(); foto("he_schrift130") }

    @Config(qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
    @Test fun quer() = breit("quer")

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-240dpi")
    @Test fun tablet() = breit("tablet")

    private fun breit(name: String) {
        seite = voll()
        starten(); foto("he_$name")
        knopf("Anpassen").performScrollTo().tippen(); warten()
        knopf("Termine").performScrollTo().tippen(); warten(); foto("he_${name}_anpassen")
    }

    private fun voll(): Startseite {
        val bild = Bitmap.createBitmap(900, 500, Bitmap.Config.ARGB_8888).also { b ->
            Canvas(b).drawRect(0f, 0f, 900f, 500f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 500f, 0xFF7EC8E3.toInt(), 0xFF2E8B57.toInt(), Shader.TileMode.CLAMP) })
        }
        File(compose.activity.filesDir, "startseite").apply { mkdirs() }.resolve("see.jpg").outputStream().use { bild.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        var nr = 0
        fun b(art: Bausteinart, text: String = "", breit: Boolean = art.breit, groesse: Groesse = art.start, kacheln: List<Kachel> = emptyList(), morgen: Boolean = false) =
            Baustein(++nr, art, breit, groesse, text, morgen = morgen, kacheln = kacheln)
        return Startseite(
            listOf(
                b(Bausteinart.TERMINE, morgen = true), b(Bausteinart.KNOEPFE, kacheln = Startseite.KNOEPFE),
                b(Bausteinart.UEBERSCHRIFT, "Küche"), b(Bausteinart.EINKAUF), b(Bausteinart.ESSEN, morgen = true),
                b(Bausteinart.UEBERSCHRIFT, "Bald"), b(Bausteinart.MONAT, breit = false), b(Bausteinart.COUNTDOWN),
                b(Bausteinart.GEBURTSTAGE, breit = false), b(Bausteinart.TEXT, "Schlüssel nicht vergessen!", breit = false, groesse = Groesse.KLEIN),
                b(Bausteinart.BILD, "see.jpg"), b(Bausteinart.INFOS), b(Bausteinart.PINNWAND, breit = false), b(Bausteinart.FRISTEN, breit = false), b(Bausteinart.FREIE_ZEIT),
            ),
        )
    }

    private fun starten(dunkel: Boolean = false, tipps: Seitentipps? = null) {
        if (daten == null) daten = beispiel()
        val leiste = Gestaltung.standard().beginnenMit(Kachel.HEUTE).first
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) { CompositionLocalProvider(LocalSeitentipps provides tipps) {
                Hauptrahmen(Kachel.HEUTE, onKachel = {}, zahl = { 0 }, plaetze = leiste.leiste, werkzeuge = Werkzeuge({}, {}, {}), onNeu = {}) {
                    HeuteBildschirm(
                        daten!!, seite, Lage(mitFamilie = true, ersteller = true, schreiben = true), emptySet(),
                        HeuteZiele(
                            onKachel = { getippt += "kachel $it" },
                            onTermin = { t, _ -> getippt += "termin ${t.id}" },
                            onEinkauf = { id, an ->
                                getippt += "einkauf $id $an"
                                daten = daten!!.copy(einkauf = daten!!.einkauf.map { if (it.id == id) it.copy(erledigt = an) else it })
                            },
                        ),
                        onAendern = { seite = it }, onZurueck = null,
                    )
                }
            } }
        }
        warten(1500)
        Thread.sleep(300); warten()
    }

    private fun knopf(name: String) = compose.onAllNodes((hasContentDescription(name) or hasText(name)) and hasClickAction()).onFirst()
    private fun da(name: String) = compose.onAllNodes(hasContentDescription(name) or hasText(name)).fetchSemanticsNodes().isNotEmpty()
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.tippen() { performSemanticsAction(SemanticsActions.OnClick) }
    private fun zurueck() { ShadowLooper.idleMainLooper(); androidx.test.espresso.Espresso.pressBack(); warten() }
    private fun foto(name: String) = captureScreenRoboImage("build/bilder/$name.png")

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }
}
