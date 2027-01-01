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
import de.gamingdoodz.familienzeit.ui.gestalten.FertigeAnsicht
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
        // Nichts steht doppelt
        assertEquals(1, compose.onAllNodes(genau("Wichtige Infos") and hasClickAction()).fetchSemanticsNodes().size)
        foto("ge_3_wieder")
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
        knopf("Fertig").tippen(); warten()
        // Noch ist nichts gespeichert
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        speichern()
        assertEquals(listOf(Kachel.ESSEN, Kachel.KARTEN), einstellungen.gestaltung.ordner(1)!!.inhalt)
        assertEquals("Zu Hause", einstellungen.gestaltung.ordner(1)!!.name)
        // Kachel antippen: volle Leiste, also tauschen
        knopf("Freie Zeit").performScrollTo().tippen(); warten()
        foto("ge_12_kachel")
        knopf("Unten in die Leiste legen").tippen(); warten()
        knopf("Einkauf").tippen(); warten()
        // Ausgeblendetes ist überall weg und kommt zurück
        knopf("Einkauf").performScrollTo().tippen(); warten()
        knopf("Ausblenden").tippen(); warten()
        assertTrue(einstellungen.an(Funktion.EINKAUF))
        speichern()
        assertEquals(Einzeln(Kachel.FREIE_ZEIT), einstellungen.gestaltung.leiste[1])
        assertTrue(!einstellungen.an(Funktion.EINKAUF))
        // Gespeichert für den nächsten Start
        assertEquals(einstellungen.gestaltung, Einstellungen(compose.activity).gestaltung)
        knopf("Zurücksetzen").performScrollTo().tippen(); warten()
        foto("ge_13_zurueckgesetzt")
        assertTrue(da("Platz 2: Einkauf"))
        knopf("Rückgängig").tippen(); warten()
        assertTrue(da("Platz 2: Freie Zeit"))
        knopf("Zurücksetzen").performScrollTo().tippen(); warten()
        speichern()
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
    }

    /** Zurück fragt nur, wenn sich etwas geändert hat; „Verwerfen“ lässt alles beim Alten. */
    @Test fun nichtGespeichert() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        zurueck()
        assertTrue("ohne Änderung keine Frage", !da("Änderungen speichern?") && !da("Platz 1: Kalender"))
        compose.ausMenue("Anpassen"); warten()
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben")
        knopf("Zurück").tippen(); warten()
        foto("ge_18_frage")
        // Frage weggetippt: weiter anpassen
        frageWeg()
        assertTrue("Frage ist zu", !da("Änderungen speichern?"))
        assertTrue("Entwurf ist noch da", da("Platz 1: Aufgaben"))
        zurueck()
        knopf("Verwerfen").tippen(); warten()
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        compose.ausMenue("Anpassen"); warten()
        assertTrue(da("Platz 1: Kalender"))
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben")
        zurueck()
        dialogknopf("Speichern").tippen(); warten()
        assertEquals(Kachel.AUFGABEN, einstellungen.gestaltung.inDerLeiste.first())
    }

    /** Beendet Android die App im Hintergrund, ist der Entwurf danach samt „Rückgängig“ noch da. */
    @Test fun entwurfUeberlebtNeustart() {
        val tester = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        var gespeichert: Gestaltung? = null
        tester.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.gestalten.AnpassenBildschirm(
                    Gestaltung.standard(), de.gamingdoodz.familienzeit.ui.hilfe.Lage(mitFamilie = true, ersteller = true, schreiben = true),
                    onAendern = { gespeichert = it }, onZurueck = {},
                )
            }
        }
        warten()
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben")
        tester.emulateSavedInstanceStateRestore(); warten()
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.EINKAUF, Kachel.KALENDER, Kachel.ESSEN), leisteJetzt())
        assertEquals(null, gespeichert)
        knopf("Rückgängig").tippen(); warten()
        assertEquals(Kachel.KALENDER, leisteJetzt().first())
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben")
        knopf("Speichern").tippen(); warten()
        assertEquals(Kachel.AUFGABEN, gespeichert!!.inDerLeiste.first())
    }

    /** „Heute“ anpassen und dann in der Leiste woandershin: erst die Frage, dann geht es dorthin. */
    @Test fun heuteNichtGespeichert() {
        starten()
        val vorher = einstellungen.startseite
        fun entfernen() {
            compose.ausMenue("Heute"); warten(1500)
            knopf("Anpassen").performScrollTo().tippen(); warten()
            knopf("Geburtstage").performScrollTo().tippen(); warten()
            knopf("Entfernen").tippen(); warten()
            compose.onNode(hasContentDescription("Aufgaben") and androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)).tippen(); warten()
        }
        entfernen()
        foto("ge_19_heute_frage")
        assertEquals(vorher, einstellungen.startseite)
        knopf("Verwerfen").tippen(); warten()
        assertTrue(reiterAn("Aufgaben"))
        entfernen()
        dialogknopf("Speichern").tippen(); warten()
        assertTrue(reiterAn("Aufgaben"))
        assertEquals(vorher.bausteine.size - 1, einstellungen.startseite.bausteine.size)
    }

    /** Lange drücken und ziehen: Platz auf Platz tauscht, Kachel auf Platz legt hinein. */
    @Test fun ziehen() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben", foto = "ge_14_ziehen")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.EINKAUF, Kachel.KALENDER, Kachel.ESSEN), leisteJetzt())
        ziehe("Freie Zeit", "Platz 2: Einkauf")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.FREIE_ZEIT, Kachel.KALENDER, Kachel.ESSEN), leisteJetzt())
        ziehe("Platz 4: Essen", "Abstimmungen")
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.FREIE_ZEIT, Kachel.KALENDER), leisteJetzt())
        foto("ge_15_frei")
        speichern(nochmal = false)
        assertEquals(listOf(Kachel.AUFGABEN, Kachel.FREIE_ZEIT, Kachel.KALENDER), einstellungen.gestaltung.inDerLeiste)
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

    /** Ansichten im Kalender und QR-Code. */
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
        knopf("Auf ein anderes Handy").performScrollTo().tippen(); warten()
        foto("ge_24_qr")
        zurueck()
        speichern(nochmal = false)
        assertEquals(listOf("WOCHE", "LISTE", "MONAT"), einstellungen.gestaltung.ansichten.map { it.name })
        zurueck()
        foto("ge_25_kalender")
        assertEquals(0, compose.onAllNodes(hasText("Planer") and isSelectable()).fetchSemanticsNodes().size)
    }

    @Test fun fertigeAnsichten() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        knopf("Fertige Ansicht").performScrollTo().tippen(); warten()
        // Erst die zwei Fragen, dann der passende Vorschlag; Zurück führt wieder zu den Fragen
        knopf("Familie mit Kindern").tippen(); knopf("Alles auf einer Seite").tippen(); warten()
        foto("ge_29_fragen")
        knopf("Weiter").tippen(); warten()
        assertTrue(compose.onNode(genau("Alles im Blick") and androidx.compose.ui.test.isSelected()).fetchSemanticsNode().id > 0)
        zurueck()
        knopf("Termine und Haushalt").tippen(); warten()
        knopf("Weiter").tippen(); warten()
        foto("ge_30_ansichten")
        knopf("Übernehmen").tippen(); warten()
        foto("ge_31_mit_kindern")
        knopf("Rückgängig").tippen(); warten()
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        knopf("Fertige Ansicht").performScrollTo().tippen(); warten()
        knopf("Überspringen").tippen(); warten()
        FertigeAnsicht.entries.forEach { a -> knopf(a.titel).tippen(); warten(); foto("ge_32_${a.name.lowercase()}") }
        knopf("Groß und ruhig").performScrollTo().tippen(); warten()
        assertTrue(!einstellungen.grossRuhig)
        foto("ge_33_gross")
        knopf("Übernehmen").tippen(); warten()
        speichern(nochmal = false)
        assertTrue(einstellungen.grossRuhig)
        assertEquals(FertigeAnsicht.UEBERBLICK, FertigeAnsicht.wie(einstellungen.gestaltung))
        assertEquals(FertigeAnsicht.UEBERBLICK.seite, einstellungen.startseite)
        // Eine selbst gebaute Seite „Heute“ bleibt
        val eigene = einstellungen.startseite.ohne(1)
        einstellungen.setzeStartseite(eigene)
        einstellungen.nimmSeite(FertigeAnsicht.KALENDER)
        assertEquals(eigene, einstellungen.startseite)
    }

    /** „Design“ aus „Anpassen“: Antippen ändert nur die Vorschau, es gilt mit „Speichern“, der Entwurf der Leiste bleibt. */
    @Test fun design() {
        starten()
        compose.ausMenue("Anpassen"); warten()
        ziehe("Platz 1: Kalender", "Platz 3: Aufgaben")
        knopf("Design").performScrollTo().tippen(); warten()
        foto("ge_40_design")
        fun waehle(name: String) { compose.onNode(hasContentDescription("Design $name:", substring = true)).performScrollTo().tippen(); warten() }
        waehle("Ostern")
        foto("ge_41_design_ostern")
        assertEquals(de.gamingdoodz.familienzeit.ui.theme.Design.SONNIG, einstellungen.design)
        zurueck()
        knopf("Verwerfen").tippen(); warten()
        assertEquals(de.gamingdoodz.familienzeit.ui.theme.Design.SONNIG, einstellungen.design)
        assertTrue("zurück bei Anpassen", da("Platz 1: Aufgaben"))
        knopf("Design").performScrollTo().tippen(); warten()
        knopf("Dunkel").tippen(); waehle("Silvester")
        foto("ge_42_design_silvester")
        knopf("Speichern").tippen(); warten()
        assertEquals(de.gamingdoodz.familienzeit.ui.theme.Design.SILVESTER, einstellungen.design)
        assertEquals(de.gamingdoodz.familienzeit.einstellungen.Darstellung.DUNKEL, einstellungen.darstellung)
        assertTrue("Entwurf der Leiste ist noch da", da("Platz 1: Aufgaben"))
        assertEquals(Gestaltung.standard(), einstellungen.gestaltung)
        // Mit der Jahreszeit: einschalten, speichern, eine Kachel schaltet es wieder aus
        knopf("Design").performScrollTo().tippen(); warten()
        compose.onNode(hasText("Mit der Jahreszeit wechseln")).performScrollTo().tippen(); warten()
        foto("ge_43_design_unten")
        knopf("Speichern").tippen(); warten()
        assertTrue(einstellungen.mitJahreszeit)
        knopf("Design").performScrollTo().tippen(); warten()
        waehle("Ruhig")
        knopf("Speichern").tippen(); warten()
        assertTrue(!einstellungen.mitJahreszeit)
        assertEquals(de.gamingdoodz.familienzeit.ui.theme.Design.RUHIG, einstellungen.design)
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
        zurueckBlatt()
        foto("ge_schrift200_anpassen_ohne")
        knopf("Design").performScrollTo().tippen(); warten()
        foto("ge_schrift200_design")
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
        knopf("Fertig").tippen(); warten()
        knopf("Design").performScrollTo().tippen(); warten()
        foto("ge_${name}_design")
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

    /** Speichern schließt „Anpassen“. [nochmal] öffnet es gleich wieder. */
    private fun speichern(nochmal: Boolean = true) {
        knopf("Speichern").tippen(); warten()
        if (nochmal) { compose.ausMenue("Anpassen"); warten() }
    }

    private fun zurueckBlatt() = frageWeg()

    private fun frageWeg() {
        (org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog).onBackPressedDispatcher.onBackPressed()
        warten()
    }

    /** Der Knopf in der Frage, nicht der gleichnamige auf der Seite dahinter. */
    private fun dialogknopf(name: String) = compose.onNode(genau(name) and hasClickAction() and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog()))

    /** Was die Seite „Anpassen“ gerade in der Leiste zeigt. */
    private fun leisteJetzt() = (1..4).mapNotNull { nr -> Kachel.waehlbar.firstOrNull { da("Platz $nr: ${it.titel}") } }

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
