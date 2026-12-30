package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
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
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.gestalten.Einzeln
import de.gamingdoodz.familienzeit.ui.gestalten.Gestaltung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.Ordner
import de.gamingdoodz.familienzeit.ui.gestalten.OrdnerSymbol
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Leiste, Ordner, „Alle Funktionen“ und Anpassen in der ganzen App bedient. Dateien beginnen mit „ge_“. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class GestaltenBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var einstellungen: Einstellungen

    @Before fun schrift() = RuntimeEnvironment.setFontScale(1.15f)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)

    private val zuHause = Ordner(
        1, "Zu Hause", OrdnerSymbol.HAUS,
        listOf(Kachel.AUFGABEN, Kachel.ESSEN, Kachel.KARTEN, Kachel.GEBURTSTAGE, Kachel.INFOS, Kachel.DRUCKEN),
    )
    private val eigene = Gestaltung(listOf(Einzeln(Kachel.EINKAUF), Einzeln(Kachel.KALENDER), Einzeln(Kachel.FREIE_ZEIT), zuHause), setOf(Kachel.KINDER))

    @Test fun alleFunktionen() {
        starten()
        compose.menueOeffnen()
        foto("ge_1_alle")
        // Eine Seite und ein Bereich von hier: Zurück führt wieder hierher, danach stehen sie oben
        compose.menuePunkt("Zum Aufhängen"); warten(1500); knopf("Zurück").tippen(); warten()
        compose.menuePunkt("Wichtige Infos"); warten()
        foto("ge_2_infos")
        knopf("Zurück").tippen(); warten()
        assertTrue(da("Wichtige Infos, zuletzt benutzt") && da("Zum Aufhängen, zuletzt benutzt"))
        foto("ge_3_zuletzt")
        knopf("Kinderansicht").performScrollTo(); warten()
        foto("ge_4_alle_unten")
        zurueck()
        assertTrue(reiterAn("Kalender"))
    }

    @Test fun ordnerInDerLeiste() {
        starten(eigene)
        // Die App beginnt mit dem, was ganz links steht
        assertTrue(reiterAn("Einkauf"))
        platz("Ordner Zu Hause").tippen(); warten()
        foto("ge_5_ordner")
        knopf("Geburtstagskalender").tippen(); warten(1500)
        foto("ge_6_geburtstage")
        assertTrue(reiterAn("Ordner Zu Hause"))
        platz("Freie Zeit").tippen(); warten()
        foto("ge_7_freie_zeit")
        zurueck()
        assertTrue(reiterAn("Einkauf"))
        platz("Ordner Zu Hause").tippen(); warten()
        zurueck()
        assertTrue("Zurück schließt erst den Ordner", !da("Karten"))
    }

    @Test fun anpassen() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        foto("ge_8_anpassen")
        knopf("Platz 4: Essen").tippen(); warten()
        foto("ge_9_platz")
        knopf("Ordner daraus machen").tippen(); warten()
        compose.onNode(hasSetTextAction()).performTextInput("Zu Hause"); warten()
        knopf("Symbol Haus").tippen(); warten()
        knopf("Funktion dazu").tippen(); warten()
        foto("ge_10_auswahl")
        knopf("Karten").tippen(); warten()
        foto("ge_11_ordner")
        assertEquals(listOf(Kachel.ESSEN, Kachel.KARTEN), einstellungen.gestaltung.ordner(1)!!.inhalt)
        assertEquals("Zu Hause", einstellungen.gestaltung.ordner(1)!!.name)
        knopf("Fertig").tippen(); warten()
        // Kachel antippen: volle Leiste, also tauschen
        knopf("Freie Zeit").performScrollTo().tippen(); warten()
        foto("ge_12_kachel")
        knopf("In die Leiste").tippen(); warten()
        knopf("Einkauf").tippen(); warten()
        assertEquals(Einzeln(Kachel.FREIE_ZEIT), einstellungen.gestaltung.leiste[1])
        // Ausgeblendetes ist überall weg und kommt zurück
        knopf("Einkauf").performScrollTo().tippen(); warten()
        knopf("Ausblenden").tippen(); warten()
        assertTrue(!einstellungen.an(Funktion.EINKAUF))
        // Gespeichert für den nächsten Start
        assertEquals(einstellungen.gestaltung, Einstellungen(compose.activity).gestaltung)
        knopf("Zurücksetzen").performScrollTo().tippen(); warten()
        foto("ge_13_zurueckgesetzt")
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        knopf("Rückgängig").tippen(); warten()
        assertTrue(!einstellungen.an(Funktion.EINKAUF) && einstellungen.gestaltung.ordner(1) != null)
    }

    /** Lange drücken und ziehen: Platz auf Platz tauscht, Kachel auf Platz legt hinein. */
    @Test fun ziehen() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben", foto = "ge_14_ziehen")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.EINKAUF, Kachel.KALENDER, Kachel.ESSEN), einstellungen.gestaltung.inDerLeiste)
        ziehe("Freie Zeit", "Platz 2: Einkauf")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.FREIE_ZEIT, Kachel.KALENDER, Kachel.ESSEN), einstellungen.gestaltung.inDerLeiste)
        ziehe("Platz 4: Essen", "Abstimmungen")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.FREIE_ZEIT, Kachel.KALENDER), einstellungen.gestaltung.inDerLeiste)
        foto("ge_15_frei")
    }

    @Test fun lupe() {
        starten()
        knopf("Suchen").tippen(); warten()
        compose.onNode(hasSetTextAction()).performTextInput("druck"); warten(1500)
        Thread.sleep(300); warten(); warten()
        foto("ge_16_lupe")
        compose.onNode(hasText("Zum Aufhängen") and hasClickAction()).tippen(); warten(1500)
        assertTrue(da("Zurück"))
    }

    /** Ansichten, Zeilen im Termin, langes Drücken auf den Plus, Vorlagen und QR-Code. */
    @Test fun mehrAnpassen() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        knopf("Ansichten im Kalender").performScrollTo(); warten()
        foto("ge_20_mehr")
        knopf("Ansichten im Kalender").tippen(); warten()
        schalter("Tag zeigen"); schalter("Planer zeigen")
        knopf("Agenda nach vorn").tippen(); warten()
        foto("ge_21_ansichten")
        zurueck()
        knopf("Zeilen im Termin").performScrollTo().tippen(); warten()
        knopf("Countdown").tippen(); knopf("Ort").tippen(); warten()
        foto("ge_22_zeilen")
        zurueck()
        knopf("Plus lange drücken").performScrollTo().tippen(); warten()
        knopf("Neue Aufgabe").tippen(); warten()
        foto("ge_23_plus")
        zurueck()
        knopf("Auf ein anderes Handy").performScrollTo().tippen(); warten()
        foto("ge_24_qr")
        zurueck()
        assertEquals(listOf("WOCHE", "LISTE", "MONAT"), einstellungen.gestaltung.ansichten.map { it.name })
        knopf("Fertig").tippen(); warten()
        zurueck()
        foto("ge_25_kalender")
        assertEquals(0, compose.onAllNodes(hasText("Planer") and isSelectable()).fetchSemanticsNodes().size)
        // Plus antippen: Ort und Countdown fehlen, kommen aber mit einem Tipp dazu
        knopf("Neuer Termin").tippen(); warten()
        assertTrue(!da("Ort") && da("Notiz"))
        knopf("Mehr anzeigen").performScrollTo(); warten()
        foto("ge_26_termin")
        knopf("Mehr anzeigen").tippen(); warten()
        assertTrue(da("Ort") && da("Countdown") && !da("Mehr anzeigen"))
        zurueck()
        // Lange drücken: neue Aufgabe, auch vom Kalender aus
        knopf("Neuer Termin").performSemanticsAction(SemanticsActions.OnLongClick); warten(1500); warten()
        assertTrue(reiterAn("Aufgaben"))
        foto("ge_27_neue_aufgabe")
    }

    @Test fun fertigeVorlagen() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        knopf("Fertige Vorlagen").performScrollTo().tippen(); warten()
        foto("ge_30_vorlagen")
        compose.onNode(hasText("Familie mit Kindern") and hasClickAction()).tippen(); warten()
        foto("ge_31_mit_kindern")
        knopf("Rückgängig").tippen(); warten()
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        knopf("Fertige Vorlagen").performScrollTo().tippen(); warten()
        compose.onNode(hasText("Einfach") and hasClickAction()).tippen(); warten()
        knopf("Fertig").tippen(); warten()
        foto("ge_32_einfach_alle")
        zurueck()
        foto("ge_33_einfach_kalender")
        assertTrue(reiterAn("Kalender"))
    }

    /** Nach vier Wochen einmal: was nie geöffnet wurde, zum Ausblenden anbieten. */
    @Test fun aufraeumen() {
        val jetzt = System.currentTimeMillis() / 1000
        compose.activity.getSharedPreferences("einstellungen", android.content.Context.MODE_PRIVATE).edit()
            .putLong("benutzt_seit", jetzt - 40L * 24 * 3600)
            .putString("benutzt", listOf("EINKAUF", "AUFGABEN", "ESSEN", "GEBURTSTAGE", "INFOS", "KARTEN", "DRUCKEN").joinToString(",") { "$it:$jetzt" }).commit()
        starten()
        compose.menueOeffnen()
        foto("ge_34_aufraeumen")
        knopf("Ausblenden").tippen(); warten()
        assertEquals(setOf(Kachel.HEUTE, Kachel.FREIE_ZEIT, Kachel.ABSTIMMUNGEN, Kachel.TERMINE_TEILEN, Kachel.PINNWAND, Kachel.KINDER), einstellungen.gestaltung.versteckt)
        assertTrue(!da("Aufräumen?") && einstellungen.aufraeumGefragt)
    }

    /** Mit Kinderschutz fragt Anpassen nach der PIN. */
    @Test fun kinderschutz() {
        Konto(compose.activity).kinderschutzAn("1234")
        starten()
        compose.ausMenue("Anpassen"); warten()
        assertTrue(!da("Platz 1: Kalender"))
        foto("ge_17_pin")
    }

    @Test fun grosseSchrift() {
        RuntimeEnvironment.setFontScale(2f)
        starten(eigene)
        platz("Ordner Zu Hause").tippen(); warten()
        foto("ge_schrift200_ordner")
        zurueck()
        compose.menueOeffnen(); foto("ge_schrift200_alle")
        compose.menuePunkt("Anpassen"); warten()
        knopf("Platz 1: Einkauf").tippen(); warten()
        foto("ge_schrift200_anpassen")
    }

    @Config(qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
    @Test fun quer() = breit("quer")

    @Config(qualifiers = "de-rDE-w1280dp-h800dp-land-240dpi")
    @Test fun tablet() = breit("tablet")

    private fun breit(name: String) {
        starten(eigene)
        platz("Ordner Zu Hause").tippen(); warten()
        foto("ge_${name}_ordner")
        zurueck()
        compose.menueOeffnen(); foto("ge_${name}_alle")
        compose.menuePunkt("Anpassen"); warten()
        knopf("Platz 4: Ordner Zu Hause, 6 Funktionen").tippen(); warten()
        foto("ge_${name}_anpassen")
        knopf("Ordner bearbeiten").tippen(); warten()
        foto("ge_${name}_ordnerseite")
    }

    @Test fun dunkel() {
        starten(eigene, dunkel = true)
        platz("Ordner Zu Hause").tippen(); warten()
        foto("ge_dunkel_ordner")
        zurueck()
        compose.menueOeffnen(); foto("ge_dunkel_alle")
    }

    private fun starten(gestaltung: Gestaltung? = null, dunkel: Boolean = false) {
        val app = compose.activity
        app.getSharedPreferences("konto", android.content.Context.MODE_PRIVATE).edit()
            .putString("nutzer", "nora").putString("name", "Nora")
            .putString("familie", "fam1").putString("familien_name", "Familie Sommer")
            .putString("rolle", "ersteller")
            .putString("mitglieder", """[{"id":"nora","name":"Nora","role":"ersteller"}]""")
            .commit()
        val konto = Konto(app).apply { willkommenFertig() }
        Shadows.shadowOf(app.application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Shadows.shadowOf(android.appwidget.AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(true)
        einstellungen = Einstellungen(app).apply { if (gestaltung != null) setzeGestaltung(gestaltung) }
        val kalender = Kalender(app, konto, CoroutineScope(Dispatchers.Main))
        compose.setContent { FamilienZeitTheme(dunkel = dunkel) { FamilienZeitApp(einstellungen, konto, kalender) } }
        warten(1500)
    }

    private fun ziehe(von: String, nach: String, foto: String? = null) {
        val a = compose.onNode(hasContentDescription(von))
        val start = a.fetchSemanticsNode().boundsInRoot.center
        val ziel = compose.onNode(hasContentDescription(nach)).fetchSemanticsNode().boundsInRoot.center
        a.performTouchInput { down(center); advanceEventTime(700); moveBy((ziel - start) / 2f) }
        warten(200)
        a.performTouchInput { moveBy((ziel - start) / 2f) }
        warten(200)
        if (foto != null) foto(foto)
        a.performTouchInput { up() }
        warten()
    }

    private fun schalter(name: String) { compose.onNode(hasContentDescription(name)).tippen(); warten() }
    private fun platz(name: String) = compose.onNode(hasContentDescription(name, substring = true) and isSelectable())
    private fun reiterAn(name: String) = compose.onAllNodes(hasContentDescription(name, substring = true) and isSelectable() and isSelected()).fetchSemanticsNodes().isNotEmpty()
    private fun knopf(name: String) = compose.onAllNodes(genau(name) and hasClickAction()).onFirst()
    private fun genau(name: String): SemanticsMatcher = hasContentDescription(name) or hasText(name)
    private fun da(name: String) = compose.onAllNodes(genau(name)).fetchSemanticsNodes().isNotEmpty()
    private fun androidx.compose.ui.test.SemanticsNodeInteraction.tippen() { performSemanticsAction(SemanticsActions.OnClick) }
    private fun zurueck() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; warten() }
    private fun foto(name: String) = captureScreenRoboImage("build/bilder/$name.png")

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }
}
