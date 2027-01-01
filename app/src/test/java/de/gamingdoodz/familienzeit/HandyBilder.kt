package de.gamingdoodz.familienzeit

import java.time.LocalDate
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.einkauf.EinkaufInhalt
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabenInhalt
import de.gamingdoodz.familienzeit.ui.essen.EssenInhalt
import de.gamingdoodz.familienzeit.ui.infos.InfosInhalt
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
import de.gamingdoodz.familienzeit.ui.listen.Werkzeuge
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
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
 * Bilder wie auf einem typischen Handy: wie Kevs Galaxy S25 Ultra: 384 dp breit (1080 px), Schrift 115 %.
 * Hier zeigt sich, ob etwas umbricht, abgeschnitten wird oder sich überschneidet.
 * Dateien beginnen mit „h_“.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
open class HandyBilder {
    /** Schriftgröße des Handys (Kev: 115 %). */
    protected open val schriftFaktor = 1.15f

    /** Dateiname des Bildes (Unterklassen für andere Größen ändern das „h_“). */
    protected open fun datei(name: String) = name

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun schrift() = RuntimeEnvironment.setFontScale(schriftFaktor)
    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)
    @After fun serverZurueck() { de.gamingdoodz.familienzeit.konto.Server.umleitung = null }

    @Test fun kalender() {
        starten()
        foto("h_1_woche")
        listOf("Planer" to "h_2_planer", "Tag" to "h_3_tag", "Monat" to "h_4_monat", "Agenda" to "h_5_liste").forEach { (r, n) ->
            compose.onNode(hasText(r) and isSelectable()).tippen(); warten()
            foto(n)
        }
        // Ende der Liste „Alle“: darf von keinem Knopf verdeckt sein
        repeat(12) { compose.onRoot().performTouchInput { swipeUp() }; warten(300) }
        warten()
        foto("h_5_liste_ende")
        // Weggeblättert: „Heute“ zwischen den Blätter-Knöpfen
        compose.onNode(hasText("Woche") and isSelectable()).tippen(); warten()
        compose.onNodeWithContentDescription("Nächste Woche").tippen(); warten(1500)
        foto("h_1_woche_naechste")
    }

    /** Monat: nach dem Antippen eines Tages unten im Monat sind dessen Termine ohne Scrollen zu sehen. */
    @Test fun monatAntippen() {
        starten()
        compose.onNode(hasText("Monat") and isSelectable()).tippen(); warten()
        val heute = LocalDate.now()
        val tag = heute.withDayOfMonth(heute.lengthOfMonth() - 2)
        val text = java.time.format.DateTimeFormatter.ofPattern("d. MMMM", java.util.Locale.GERMAN).format(tag)
        compose.onAllNodes(hasContentDescription(text, substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("h_4_monat_getippt")
    }

    /**
     * Volle Woche mit langen Titeln, gleichzeitigen Terminen und Urlaub über mehrere Tage: hier zeigt sich, ob etwas
     * abgeschnitten wird. Heute muss beim Öffnen der Woche ganz zu sehen sein, auch wenn Termine erst später ankommen.
     */
    @Test fun volleWoche() {
        val kalender = starten()
        val heute = LocalDate.now()
        val montag = heute.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        fun um(h: Int, m: Int = 0) = java.time.LocalTime.of(h, m)
        val alle = listOf("mama", "papa", "lena", "max")
        var nr = 0
        fun t(titel: String, tag: LocalDate, von: java.time.LocalTime? = null, wer: List<String>, ende: LocalDate = tag) =
            de.gamingdoodz.familienzeit.daten.Termin("v${nr++}", titel, tag, ende, von, von?.plusMinutes(90), wer)
        val neu = (-1L..2L).flatMap { w ->
            val mo = montag.plusWeeks(w)
            listOf(
                t("Restmüll", mo, wer = emptyList()),
                t("Elternsprechtag Grundschule", mo, um(8), listOf("mama", "papa")),
                t("Musikschule", mo.plusDays(1), um(14, 30), listOf("lena")),
                t("Fußballtraining", mo.plusDays(1), um(14, 30), listOf("max")),
                t("Kieferorthopäde Kontrolle", mo.plusDays(1), um(16), listOf("max", "mama")),
                t("Spätschicht", mo.plusDays(1), um(18), listOf("papa")),
                t("Physio", mo.plusDays(2), um(9), listOf("mama")),
                t("Schwimmkurs", mo.plusDays(3), um(15), listOf("lena")),
                t("Kindergeburtstag bei Jonas", mo.plusDays(3), um(15), listOf("max")),
                t("Urlaub Ostsee", mo.plusDays(4), wer = alle, ende = mo.plusDays(6)),
                t("Grillen mit Nachbarn", mo.plusDays(5), um(17), alle),
                t("Familienessen bei Oma und Opa", mo.plusDays(6), um(12), alle),
            )
        }
        Kalender::class.java.getDeclaredMethod("setDaten", Kalenderdaten::class.java).apply { isAccessible = true }
            .invoke(kalender, Kalenderdaten(kalender.daten.personen, neu, beispiel = true, besondere = kalender.daten.besondere))
        warten(1500); warten(1500)
        foto("h_40_voll_woche")
        // Die Karte von heute steht im Bild, hochkant ganz (quer ist sie höher als der Bildschirm)
        val karte = compose.onAllNodes(hasContentDescription("Heute · ", substring = true) and hasClickAction()).onFirst().fetchSemanticsNode()
        val soll = if (compose.activity.resources.configuration.screenWidthDp < 600) karte.size.height.toFloat() else 1f
        org.junit.Assert.assertTrue("Heute ist nicht ganz zu sehen: ${karte.boundsInRoot}", karte.boundsInRoot.height >= soll - 2f)
        listOf("Tag" to "h_41_voll_tag", "Monat" to "h_42_voll_monat").forEach { (r, n) ->
            compose.onNode(hasText(r) and isSelectable()).tippen(); warten(1500)
            foto(n)
        }
    }

    @Test fun termin() {
        starten()
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten()
        foto("h_6_neuer_termin")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Countdown")); warten()
        foto("h_6_neuer_termin_2")
        compose.onNode(hasText("Wiederholen") and hasClickAction()).tippen(); warten()
        foto("h_6_neuer_termin_3")
    }

    @Test fun einstellungen() {
        starten()
        compose.ausMenue("Einstellungen"); warten()
        foto("h_7_einstellungen")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("nacht"); warten()
        foto("h_22_einstellungen_suche")
        compose.onNodeWithContentDescription("Suche leeren").tippen(); warten()
        compose.onAllNodes(hasText("Andere Kalender") and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("h_8_google")
    }

    /** Menü oben rechts → Geburtstagskalender: alle Geburtstage nach Monaten → neuen eintragen. */
    @Test fun geburtstagskalender() {
        starten()
        compose.ausMenue("Geburtstagskalender"); warten(1500)
        compose.onNodeWithContentDescription("Lena wird 6", substring = true).assertExists()
        compose.onNodeWithContentDescription("Oma hat Geburtstag", substring = true).assertExists()
        foto("h_25_geburtstagskalender")
        compose.onNodeWithText("Neuer Geburtstag").tippen(); warten(1500)
        foto("h_25_neuer_geburtstag")
    }

    /** Menü oben rechts → Zum Aufhängen: jede Vorlage mit Vorschau, das Blatt groß und das PDF-Menü. */
    @Test fun drucken() {
        starten()
        // Die Blätter entstehen in echter Zeit im Hintergrund, die Uhr des Tests allein bringt sie nicht voran
        fun gezeichnet() = repeat(6) { Thread.sleep(400); warten(200) }
        compose.ausMenue("Zum Aufhängen"); gezeichnet()
        foto("h_44_drucken")
        compose.onAllNodes(hasText("Drucken") and hasClickAction()).onFirst().assertExists()
        listOf("Monat" to "monat", "Woche" to "woche", "Aufgabenplan" to "aufgaben", "Essensplan" to "essen", "Notfallblatt" to "notfall", "Jahreskalender" to "jahr", "Geburtstage" to "geburtstage").forEach { (titel, datei) ->
            compose.onAllNodes(hasText(titel) and isSelectable()).onFirst().performScrollTo().tippen(); gezeichnet()
            foto("h_44_drucken_$datei")
        }
        compose.onAllNodes(hasText("Familienplaner") and isSelectable()).onFirst().performScrollTo().tippen(); gezeichnet()
        compose.onNodeWithText("Private Termine").performScrollTo(); warten()
        foto("h_44_drucken_unten")
        compose.onNode(hasText("Tierfreunde") and isSelectable()).performScrollTo(); gezeichnet()
        foto("h_44_drucken_designs")
        compose.onNode(hasText("Tierfreunde") and isSelectable()).tippen(); gezeichnet()
        compose.onNode(hasText("Leer") and isSelectable()).performScrollTo().tippen(); gezeichnet()
        foto("h_44_drucken_leer_wahl")
        compose.onNodeWithContentDescription("Vorschau: ", substring = true).performScrollTo(); warten()
        foto("h_44_drucken_leer")
        compose.onNode(hasText("Mit Terminen") and isSelectable()).performScrollTo().tippen(); gezeichnet()
        compose.onNodeWithContentDescription("Vorschau: ", substring = true).performScrollTo().tippen()
        repeat(20) { if (compose.onAllNodes(hasContentDescription("Blatt groß")).fetchSemanticsNodes().isEmpty()) gezeichnet() }
        compose.onNodeWithContentDescription("Blatt groß").assertExists()
        foto("h_44_drucken_gross")
        compose.onNodeWithContentDescription("Schließen").tippen(); warten(1500)
        compose.onAllNodes(hasText("Als PDF") and hasClickAction()).onFirst().tippen(); warten(1500)
        compose.onNodeWithText("Verschicken").assertExists()
        foto("h_44_drucken_pdf")
    }

    /** Menü oben rechts → Freie Zeit: gemeinsame Zeit suchen → antippen füllt den neuen Termin aus. */
    @Test fun freieZeit() {
        starten()
        compose.ausMenue("Freie Zeit"); warten(1500)
        foto("h_43_freie_zeit")
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Nächste Woche", substring = true)); warten()
        foto("h_43_freie_zeit_wochen")
        compose.onAllNodes(hasContentDescription("frei, Termin eintragen", substring = true)).onFirst().tippen(); warten(1500)
        foto("h_43_freie_zeit_termin")
        compose.onNodeWithContentDescription("Schließen").tippen(); warten(1500)
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Wer soll Zeit haben?")); warten()
        compose.onAllNodes(hasText("Ganzer Tag") and isSelectable()).onFirst().tippen(); warten()
        compose.onAllNodes(hasText("Nur am Wochenende")).onFirst().tippen(); warten()
        foto("h_43_freie_zeit_ganzer_tag")
    }

    /** Menü oben rechts → Karten → eine Grußkarte, dann eine Einladung. */
    @Test fun grusskarten() {
        starten()
        compose.menueOeffnen()
        foto("h_27_menue")
        compose.menuePunkt("Karten"); warten()
        foto("h_26_grusskarten")
        compose.onAllNodes(hasText("Geburtstag") or hasText("Weihnachten") or hasText("Silvester")).onFirst().tippen(); warten()
        foto("h_26_grusskarte")
        compose.onNodeWithContentDescription("Zurück").tippen(); warten()
        compose.onNodeWithText("Einladungen").tippen(); warten()
        foto("h_26_einladungen")
        compose.onNodeWithText("Kindergeburtstag").tippen(); warten()
        foto("h_26_einladung")
    }

    @Test fun neueEinstellungen() {
        starten()
        compose.ausMenue("Einstellungen"); warten()
        compose.onAllNodes(hasText("Kalender") and hasClickAction()).onFirst().tippen(); warten()
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Feiertage zeigen")); warten()
        foto("h_16_kalender_einstellungen")
        compose.onNodeWithContentDescription("Zurück").tippen(); warten()
        compose.onAllNodes(hasText("Kinder und Wand") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_21_kinder_und_wand")
        compose.onNodeWithContentDescription("Zurück").tippen(); warten()
        compose.onAllNodes(hasText("Erinnerungen") and hasClickAction()).onFirst().tippen(); warten()
        compose.onAllNodes(hasText("Ruhezeit") and hasClickAction()).onFirst().apply { performScrollTo() }.tippen(); warten()
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Bis")); warten()
        foto("h_17_ruhezeit")
        compose.onNodeWithContentDescription("Zurück").tippen(); warten()
        compose.onAllNodes(hasText("Kinder und Wand") and hasClickAction()).onFirst().tippen(); warten()
        compose.onAllNodes(hasText("Mit PIN schützen") and hasClickAction()).onFirst().apply { performScrollTo() }; warten()
        foto("h_18_kinderschutz")
        compose.onAllNodes(hasText("Mit PIN schützen") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_19_pin")
    }

    @Test fun schriftSehrGross() {
        Einstellungen(compose.activity).setzeSchrift(de.gamingdoodz.familienzeit.einstellungen.Schriftgroesse.SEHR_GROSS)
        Einstellungen(compose.activity).setzeWochenstart(java.time.DayOfWeek.SUNDAY)
        starten()
        foto("h_20_schrift_gross_sonntag")
        de.gamingdoodz.familienzeit.daten.Woche.start = java.time.DayOfWeek.MONDAY
    }

    @Test fun familie() {
        starten()
        compose.ausMenue("Einstellungen"); warten()
        compose.onAllNodes(hasText("Familie") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_9_familie")
    }

    /** Personen sperren: Seite Familie mit einer gesperrten Person, Blatt und Rückfrage, und was der Gesperrte sieht. */
    @Test fun sperren() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        sperrBeispiel(konto, kalender) { warten(it) }
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
            }
        }
        warten(1500)
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Entsperren")); warten()
        foto("h_45_gesperrt")
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Nora")); warten()
        compose.onAllNodes(hasText("Nora") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_45_mitglied")
        compose.onAllNodes(hasText("Sperren") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_45_sperren")
    }

    /** Beitritt bestätigen: Anfrage und Schalter beim Ersteller, auch beim Einladen, und was der Wartende sieht. */
    @Test fun beitritt() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        sperrBeispiel(konto, kalender) { warten(it) }
        beitrittBeispiel(konto)
        val einladen = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                if (einladen.value) {
                    de.gamingdoodz.familienzeit.ui.familie.EinladenBildschirm(konto, onZurueck = {}, einladungenLaden = { emptyList() })
                } else {
                    de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
                }
            }
        }
        warten(1500)
        compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Beitritte bestätigen")); warten()
        foto("h_46_beitritt")
        compose.onAllNodes(hasText("Ablehnen") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_46_ablehnen")
        einladen.value = true
        warten(1500)
        foto("h_46_einladen")
    }

    @Test fun beitrittWarten() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kontoFeld(konto, "WartetAuf", String::class.java, "bild")
        kontoFeld(konto, "WartetName", String::class.java, "Familie Sommer")
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
            }
        }
        warten(1500)
        foto("h_46_warten")
    }

    @Test fun gesperrtSein() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kontoFeld(konto, "GesperrtIn", String::class.java, "bild")
        kontoFeld(konto, "GesperrtName", String::class.java, "Familie Sommer")
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
            }
        }
        warten(1500)
        foto("h_45_gesperrt_sein")
    }

    @Test fun neuePerson() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.personen.PersonBildschirm(kalender, konto, "", onZurueck = {})
            }
        }
        warten(1500)
        compose.onNode(hasText("Buchstabe") and hasClickAction()).performScrollTo(); warten()
        foto("h_24_neue_person")
    }

    private val werkzeuge = Werkzeuge(onSuche = {}, onAlle = {}, onEinstellungen = {})

    /** Kinderschutz: „Einstellungen“ fragt nach der PIN, die Kinderansicht geht von dort ohne PIN auf. */
    @Test fun kinderschutzPin() {
        Konto(compose.activity).kinderschutzAn("1234")
        starten()
        compose.ausMenue("Einstellungen"); warten()
        foto("h_26_kinderschutz_pin")
        compose.onNode(hasText("Kinderansicht") and hasClickAction()).performScrollTo().tippen(); warten(1500)
        compose.onAllNodes(hasText("Kinderschutz ist an")).assertCountEquals(0)
        compose.onAllNodes(hasText("Kinderansicht")).onFirst().assertExists()
    }

    /** Suche und Menü sind in jedem Hauptbereich oben rechts, an derselben Stelle, und führen dorthin zurück. */
    @Test fun symboleObenUeberall() {
        starten()
        fun stelle(was: String) = compose.onNodeWithContentDescription(was).fetchSemanticsNode().boundsInRoot
        val soll = listOf("Suchen", "Menü").map { it to stelle(it) }
        listOf("Einkauf" to "Einkaufsliste", "Aufgaben" to "Aufgaben", "Essen" to "Essensplan").forEach { (reiter, titel) ->
            compose.onAllNodes(hasContentDescription(reiter, substring = true) and isSelectable()).onFirst().tippen(); warten(1500)
            foto("h_23_oben_${reiter.lowercase()}")
            // Quer sind die Listen schmaler als der Kalender: dort nur prüfen, dass die Höhe gleich ist
            val hoch = compose.activity.resources.configuration.screenWidthDp < 600
            soll.forEach { (was, soll) ->
                val ist = stelle(was)
                org.junit.Assert.assertEquals("$reiter, $was: Höhe", soll.top, ist.top, 6f)
                if (hoch) org.junit.Assert.assertEquals("$reiter, $was: Seite", soll.left, ist.left, 1f)
            }
            fun undZurueck() {
                warten(1500)
                compose.onNodeWithContentDescription("Zurück").tippen(); warten(1500)
                compose.onAllNodes(hasText(titel)).onFirst().fetchSemanticsNode()
            }
            compose.onNodeWithContentDescription("Suchen").tippen(); undZurueck()
            compose.ausMenue("Einstellungen"); undZurueck()
            // Was von „Alle Funktionen“ aus geöffnet wurde, führt dorthin zurück
            compose.menueOeffnen()
            listOf("Geburtstagskalender", "Freie Zeit", "Zum Aufhängen", "Karten", "Wichtige Infos").forEach {
                compose.menuePunkt(it); warten(1500)
                compose.onNodeWithContentDescription("Zurück").tippen(); warten(1500)
                compose.onNodeWithText("Was möchtest du tun?").assertExists()
            }
        }
    }

    /** In jeder Ansicht des Kalenders bleiben Suche und Menü genau an derselben Stelle. */
    @Test fun symboleObenInJederAnsicht() {
        starten()
        fun stelle() = compose.onNodeWithContentDescription("Menü").fetchSemanticsNode().boundsInRoot
        val soll = stelle()
        listOf("Tag", "Monat", "Planer", "Agenda", "Woche").forEach { ansicht ->
            compose.onNode(hasText(ansicht) and isSelectable()).tippen(); warten(1500)
            org.junit.Assert.assertEquals("$ansicht: Menü rechts", soll.right, stelle().right, 1f)
        }
    }

    /** Zurück aus der Kinderansicht: wieder auf „Kinder und Wand“. Neu geöffnet beginnen die Einstellungen vorn. */
    @Test fun einstellungenMerkenUnterseite() {
        starten()
        fun zurueck() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; warten(1500) }
        fun da(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        compose.ausMenue("Einstellungen"); warten(1500)
        compose.onNodeWithText("Kinder und Wand").performScrollTo().tippen(); warten(1500)
        compose.onNodeWithText("Kinderansicht öffnen").performScrollTo().tippen(); warten(1500)
        zurueck()
        org.junit.Assert.assertTrue("nicht auf Kinder und Wand", da("Wandmodus öffnen"))
        zurueck(); zurueck()
        compose.ausMenue("Einstellungen"); warten(1500)
        org.junit.Assert.assertFalse("Einstellungen beginnen nicht vorn", da("Wandmodus öffnen"))
    }

    /** Aus der Suche in die Liste: der Bereich geht auf, scrollt zum Eintrag und umrandet ihn. */
    @Test fun sucheSpringtInDieListe() {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent { FamilienZeitTheme(dunkel = false) { FamilienZeitApp(einstellungen, konto, kalender) } }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        // Erst nach dem Laden setzen, sonst überschreibt es die Beispiele
        fun setzen(name: String, wert: Any) =
            Kalender::class.java.getDeclaredMethod("set$name", List::class.java).apply { isAccessible = true }.invoke(kalender, wert)
        setzen("Einkauf", beispielEinkauf().second)
        setzen("Aufgaben", beispielAufgaben().second)
        setzen("Essen", beispielEssen())
        warten(1500)
        listOf("windeln" to "Windeln", "werkstatt" to "Fahrrad zur Werkstatt", "chili" to "Chili con Carne").forEach { (frage, titel) ->
            compose.onNodeWithContentDescription("Suchen").tippen(); warten()
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(frage); warten(1500)
            foto("h_24_suche_$frage")
            compose.onAllNodes(hasContentDescription(titel, substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
            foto("h_24_ziel_$frage")
            val knoten = compose.onAllNodes(hasContentDescription(titel, substring = true)).fetchSemanticsNodes()
            org.junit.Assert.assertTrue("$titel ist nicht zu sehen", knoten.any { it.boundsInRoot.height > 0f && it.boundsInRoot.width > 0f })
        }
    }

    @Test fun einkauf() {
        val (personen, liste) = beispielEinkauf()
        val offline = androidx.compose.runtime.mutableStateOf<String?>(null)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Hauptrahmen(bereich = Kachel.EINKAUF, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 9 else if (it == Kachel.AUFGABEN) 3 else 0 }, werkzeuge = werkzeuge) {
                    EinkaufInhalt(liste, personen, darfSchreiben = true, onZurueck = null, onEintragen = {}, onAbhaken = { _, _ -> }, onAendern = {}, onLoeschen = {}, onAufraeumen = {}, vorschlaege = beispielVorschlaege(liste), offline = offline.value)
                }
            }
        }
        warten(1500)
        foto("h_10_einkauf")
        offline.value = "Kein Internet. Alles ist gespeichert."; warten(1500)
        foto("h_10_einkauf_offline")
        offline.value = null; warten(1500)
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasContentDescription("Windeln, ", substring = true)); warten()
        foto("h_10_einkauf_unten")
        compose.onAllNodes(hasContentDescription("Windeln, ", substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("h_10_einkauf_aendern")
    }

    /** Silvester dunkel: leer, dann die Vorschläge im Blatt. */
    @Test fun einkaufLeer() {
        val (personen, _) = beispielEinkauf()
        compose.setContent {
            FamilienZeitTheme(dunkel = true, design = de.gamingdoodz.familienzeit.ui.theme.Design.SILVESTER) {
                Hauptrahmen(bereich = de.gamingdoodz.familienzeit.ui.gestalten.Kachel.EINKAUF, onKachel = {}, zahl = { 0 }, werkzeuge = werkzeuge) {
                    EinkaufInhalt(emptyList(), personen, darfSchreiben = true, onZurueck = null, onEintragen = {}, onAbhaken = { _, _ -> }, onAendern = {}, onLoeschen = {}, onAufraeumen = {}, vorschlaege = beispielVorschlaege(emptyList()))
                }
            }
        }
        warten(1500)
        foto("h_10_einkauf_leer")
        compose.onNodeWithText("Vorschläge ansehen").tippen(); warten(1500)
        foto("h_10_einkauf_vorschlaege")
    }

    @Test fun aufgaben() {
        val (personen, aufgaben, haken) = beispielAufgaben()
        val heute = LocalDate.now()
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Hauptrahmen(bereich = Kachel.AUFGABEN, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 9 else if (it == Kachel.AUFGABEN) 3 else 0 }, werkzeuge = werkzeuge) {
                    AufgabenInhalt(
                        liste = Aufgaben.liste(aufgaben, haken, heute),
                        personen = personen,
                        sterne = Aufgaben.sterneDerWoche(haken, heute),
                        heute = heute,
                        darfSchreiben = true,
                        nur = null,
                        onNur = {},
                        onZurueck = null,
                        onAbhaken = { _, _ -> },
                        onSpeichern = {},
                        onLoeschen = {},
                        onAufraeumen = {},
                    )
                }
            }
        }
        warten(1500)
        foto("h_11_aufgaben")
        compose.onNodeWithContentDescription("Neue Aufgabe").tippen()
        warten(1000)
        foto("h_12_aufgabe_neu")
    }

    @Test fun essen() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Hauptrahmen(bereich = Kachel.ESSEN, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 9 else if (it == Kachel.AUFGABEN) 3 else 0 }, werkzeuge = werkzeuge) {
                    EssenInhalt(
                        gerichte = beispielEssen(),
                        montag = Aufgaben.wochenbeginn(LocalDate.now()),
                        heute = LocalDate.now(),
                        darfSchreiben = true,
                        onWoche = {},
                        onZurueck = null,
                        onSpeichern = { _, _ -> },
                        onLoeschen = {},
                        onEinkaufen = {},
                    )
                }
            }
        }
        warten(1500)
        foto("h_13_essen")
    }

    @Test fun infos() {
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                // Infos stehen unter Familie: eigene Seite mit Zurück-Pfeil und eigenem Plus
                InfosInhalt(infos = beispielInfos(), darfSchreiben = true, onZurueck = {}, onAnrufen = {}, onSpeichern = {}, onLoeschen = {})
            }
        }
        warten(1500)
        foto("h_14_infos")
        compose.onNodeWithText("Neue Frist").performClick()
        warten(800)
        foto("h_14_frist_neu")
        compose.onNodeWithText("TÜV").performClick()
        warten(400)
        foto("h_14_frist_tuev")
    }

    protected fun starten(willkommenFertig: Boolean = true): Kalender {
        val konto = Konto(compose.activity)
        if (willkommenFertig) konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = false, schrift = einstellungen.schrift.faktor) {
                FamilienZeitApp(einstellungen, konto, kalender)
            }
        }
        // Termine laden im Hintergrund (echter Thread): warten, bis sie da sind, sonst zeigt das erste Bild eine leere Woche
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten(1500)
        leistenSetzen()
        return kalender
    }

    protected fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    protected fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    protected fun foto(name: String) {
        leistenSetzen()
        captureScreenRoboImage("build/bilder/${datei(name)}.png")
    }

    /**
     * Systemleisten wie auf dem echten Handy (oben Statusleiste, rechts die drei Navigationstasten), in dp.
     * Robolectric zeichnet keine; so sieht man, ob etwas darunter rutscht (graue Flächen auf dem Bild).
     */
    protected open val leisten: Pair<Int, Int>? = null

    private var leistenFlaeche: android.view.View? = null

    private fun leistenSetzen() {
        val (oben, rechts) = leisten ?: return
        val a = compose.activity
        compose.runOnUiThread {
            val d = a.resources.displayMetrics.density
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(a.window, false)
            val inhalt = a.findViewById<android.view.ViewGroup>(android.R.id.content)
            val o = (oben * d).toInt()
            val r = (rechts * d).toInt()
            val insets = androidx.core.view.WindowInsetsCompat.Builder()
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars(), androidx.core.graphics.Insets.of(0, o, 0, 0))
                .setInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars(), androidx.core.graphics.Insets.of(0, 0, r, 0))
                .build()
            // Robolectric schickt bei jedem Neuaufbau eigene (leere) Leisten: die hier ersetzt immer die echten
            val weiter = { v: android.view.ViewGroup ->
                for (i in 0 until v.childCount) {
                    val kind = v.getChildAt(i)
                    if (kind !== leistenFlaeche) androidx.core.view.ViewCompat.dispatchApplyWindowInsets(kind, insets)
                }
            }
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(inhalt) { v, _ ->
                weiter(v as android.view.ViewGroup)
                androidx.core.view.WindowInsetsCompat.CONSUMED
            }
            weiter(inhalt)
            inhalt.requestApplyInsets()
            if (leistenFlaeche == null) {
                val farbe = android.graphics.Paint().apply { color = 0xD9D8D4CE.toInt() }
                val flaeche = object : android.view.View(a) {
                    override fun onDraw(c: android.graphics.Canvas) {
                        c.drawRect(0f, 0f, width.toFloat(), o.toFloat(), farbe)
                        c.drawRect((width - r).toFloat(), 0f, width.toFloat(), height.toFloat(), farbe)
                    }
                }
                a.addContentView(flaeche, android.view.ViewGroup.LayoutParams(-1, -1))
                leistenFlaeche = flaeche
            }
        }
        warten(500)
    }
}

/** Zustand eines Kontos für Bilder und Prüfungen setzen (sonst setzt ihn nur der Server). */
internal fun kontoFeld(konto: Konto, name: String, typ: Class<*>, wert: Any?) {
    Konto::class.java.getDeclaredMethod("set$name", typ).apply { isAccessible = true }.invoke(konto, wert)
}

/** „Tim“ hat eine Einladung eingelöst und wartet. Nach [sperrBeispiel]. */
internal fun beitrittBeispiel(konto: Konto) {
    val tim = de.gamingdoodz.familienzeit.konto.Beitritt("tim", "Tim", de.gamingdoodz.familienzeit.konto.Rolle.KIND, "2026-12-28 20:00:00.000Z")
    kontoFeld(konto, "Beitritte", List::class.java, listOf(tim))
    kontoFeld(konto, "BeitrittFrei", Boolean::class.javaObjectType, false)
}

/** Familie, in der eine Person (die letzte) gesperrt ist und „Nora“ noch keine Person im Kalender hat. */
internal fun sperrBeispiel(konto: Konto, kalender: Kalender, warten: (Long) -> Unit) {
    fun abwarten(fertig: () -> Boolean) {
        for (i in 0 until 100) {
            if (fertig()) return
            // Noch ohne Oberfläche: sonst merkt der Kalender die geänderte Familie nicht
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            Thread.sleep(100); warten(100)
        }
        error("Beispielfamilie nicht fertig")
    }
    abwarten { kalender.geladen && kalender.daten.personen.isNotEmpty() }
    val personen = kalender.daten.personen
    // Server, der nie antwortet: sonst meldet sich die Seite an und ersetzt das Beispiel durch ein leeres Konto
    val stumm = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
    de.gamingdoodz.familienzeit.konto.Server.umleitung = "http://127.0.0.1:${stumm.localPort}"
    val p = personen.last()
    kontoFeld(konto, "FamilieId", String::class.java, "bild")
    kontoFeld(konto, "FamilienName", String::class.java, "Familie Sommer")
    kontoFeld(konto, "Rolle", de.gamingdoodz.familienzeit.konto.Rolle::class.java, de.gamingdoodz.familienzeit.konto.Rolle.ERSTELLER)
    kontoFeld(konto, "Mitglieder", List::class.java, listOf(de.gamingdoodz.familienzeit.konto.Mitglied("nora", "Nora", de.gamingdoodz.familienzeit.konto.Rolle.ERWACHSENER)))
    kontoFeld(konto, "Gesperrte", List::class.java, listOf(de.gamingdoodz.familienzeit.konto.Gesperrt("weg", p.name, p.id, "2026-12-28 18:00:00.000Z", 1)))
    konto.bildschirme = listOf(de.gamingdoodz.familienzeit.konto.Bildschirm("b1", "Küche", false, "nora"))
    // Mit der neuen Familie leert der Kalender im Hintergrund die Beispielpersonen: abwarten und wieder einsetzen,
    // sonst rutscht die Liste mitten im Test
    abwarten { kalender.daten.personen.isEmpty() }
    Kalender::class.java.getDeclaredMethod("setDaten", Kalenderdaten::class.java).apply { isAccessible = true }
        .invoke(kalender, Kalenderdaten(personen, emptyList()))
}
