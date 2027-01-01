package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.konto.GeraetVerbindenInhalt
import de.gamingdoodz.familienzeit.ui.konto.KONTO_HOLEN
import de.gamingdoodz.familienzeit.ui.konto.Schritt
import de.gamingdoodz.familienzeit.ui.konto.WillkommenBildschirm
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.ui.theme.Design
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.theme.trenntWort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertTrue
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
 * Barrierefreiheit der ganzen App: ein Rundgang durch alle Bereiche (Kalender, Termin, Suche, Familie,
 * Einstellungen mit allen Unterseiten, Listen, Kinderansicht, Wandmodus …). Auf jeder Seite, auch weiter unten:
 *  - alles Antippbare hat einen Namen für den Bildschirmleser (TalkBack),
 *  - Schalter und Kästchen sagen, wofür sie sind,
 *  - Tippflächen sind mindestens 48 x 48 dp groß,
 *  - mit 200 % Systemschrift wird kein Text abgeschnitten (gekürzt mit „…“ ist erlaubt),
 *  - mit Schrift wie auf Kevs Handy (130 %) bleibt jeder Knopf einzeilig, und kein Wort wird mittendrin getrennt,
 *  - jede Seite hat eine Überschrift, zu der TalkBack springen kann.
 * Die großen Schriften laufen in allen vier Designs (andere Schriftarten, andere Breiten).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class BarrierefreiheitTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun schriftZurueck() = RuntimeEnvironment.setFontScale(1f)
    @After fun serverZurueck() { de.gamingdoodz.familienzeit.konto.Server.umleitung = null }

    @Test fun rundgang() = rundgang(Design.STANDARD, 1f)
    @Test fun dunkel() = rundgang(Design.STANDARD, 1f, dunkel = true)
    @Test fun grosseSchriftSonnig() = rundgang(Design.SONNIG, 2f)
    @Test fun grosseSchriftRuhig() = rundgang(Design.RUHIG, 2f)
    @Test fun grosseSchriftBunt() = rundgang(Design.BUNT, 2f)
    @Test fun grosseSchriftKlar() = rundgang(Design.KLAR, 2f)

    // Knöpfe bleiben einzeilig: umgebrochener Text macht einen Knopf höher als seine Nachbarn und verschiebt die Seite
    @Test fun knoepfeEinzeilig() = rundgang(Design.STANDARD, KNOPF_SCHRIFT)
    @Test fun knoepfeEinzeiligBunt() = rundgang(Design.BUNT, KNOPF_SCHRIFT)
    @Test fun knoepfeEinzeiligZweitesGeraet() = zweitesGeraet(KNOPF_SCHRIFT)
    @Test fun knoepfeEinzeiligMeineGeraete() = meineGeraete(KNOPF_SCHRIFT)
    @Test fun knoepfeEinzeiligZutaten() = zutaten(KNOPF_SCHRIFT)
    @Test fun knoepfeEinzeiligSicherheit() = sicherheit(KNOPF_SCHRIFT)

    // Neue Person: Umschalter Symbol/Buchstabe/Foto (im Rundgang nicht dabei: Beispielfamilie)
    @Test fun neuePerson() = neuePerson(KNOPF_SCHRIFT)
    @Test fun neuePersonGrosseSchrift() = neuePerson(2f)

    // Familie mit einer gesperrten Person: Zeile „Entsperren“, Blatt und Rückfrage zum Sperren
    @Test fun sperren() = sperren(KNOPF_SCHRIFT)
    @Test fun sperrenGrosseSchrift() = sperren(2f)

    // Jemand möchte beitreten: Karte, Rückfrage, Schalter, und die Seite des Wartenden
    @Test fun beitritt() = beitritt(KNOPF_SCHRIFT)
    @Test fun beitrittGrosseSchrift() = beitritt(2f)

    private fun beitritt(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        sperrBeispiel(konto, kalender) { warten(it) }
        beitrittBeispiel(konto)
        val wartend = Konto(compose.activity, 1)
        kontoFeld(wartend, "WartetAuf", String::class.java, "bild")
        kontoFeld(wartend, "WartetName", String::class.java, "Familie Sommer")
        val warteSeite = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(if (warteSeite.value) wartend else konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
            }
        }
        warten(1500)
        val liste = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
        schritt("Möchte beitreten") { liste.performScrollToNode(hasText("Ablehnen")); warten(); pruefe() }
        schritt("Ablehnen") { text("Ablehnen").tippen(); warten(); pruefe(); text("Abbrechen").tippen(); warten() }
        schritt("Schalter") { liste.performScrollToNode(hasText("Beitritte bestätigen")); warten(); pruefe() }
        schritt("Warten") { warteSeite.value = true; warten(1500); pruefe() }
        assertTrue("Barrierefreiheit (Beitritt, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun sperren(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        sperrBeispiel(konto, kalender) { warten(it) }
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {})
            }
        }
        warten(1500)
        val liste = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
        schritt("Gesperrt") { liste.performScrollToNode(hasText("Entsperren")); warten(); pruefe() }
        schritt("Entsperren") { text("Entsperren").tippen(); warten(); pruefe(); text("Abbrechen").tippen(); warten() }
        schritt("Mitglied") {
            liste.performScrollToNode(hasText("Nora")); warten()
            compose.onAllNodes(hasText("Nora") and hasClickAction()).onFirst().tippen(); warten(); pruefe()
        }
        schritt("Sperren") { compose.onAllNodes(hasText("Sperren") and hasClickAction()).onFirst().tippen(); warten(); pruefe() }
        assertTrue("Barrierefreiheit (Sperren, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun neuePerson(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.personen.PersonBildschirm(kalender, konto, "", onZurueck = {})
            }
        }
        warten(1500)
        schritt("Neue Person") { pruefeMitScrollen() }
        assertTrue("Barrierefreiheit (Neue Person, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    // Teilen im Termin: Blatt mit Kacheln und QR-Code
    @Test fun teilen() = teilen(1f)
    @Test fun teilenGrosseSchrift() = teilen(2f)
    @Test fun knoepfeEinzeiligTeilen() = teilen(KNOPF_SCHRIFT)

    private fun teilen(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val heute = java.time.LocalDate.now()
        val daten = de.gamingdoodz.familienzeit.daten.Beispieldaten.erzeugen(heute)
        val termin = de.gamingdoodz.familienzeit.daten.Termin(
            "fest", "Sommerfest", heute, von = java.time.LocalTime.of(15, 0), ort = "Kita Sonnenblume", personen = listOf("lena"),
        )
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                // Seite dahinter: gibt der Prüfung die Bildschirmgröße
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize())
                de.gamingdoodz.familienzeit.ui.kalender.TerminDetails(termin, daten, onSchliessen = {}, onBearbeiten = {})
            }
        }
        warten(1500)
        schritt("Termin") { pruefe() }
        schritt("Teilen") { text("Teilen").tippen(); warten(1500); text("Mehrere Termine teilen").fetchSemanticsNode(); pruefe() }
        schritt("QR-Code") { text("QR-Code").tippen(); warten(1500); cd("Zurück").fetchSemanticsNode(); pruefe() }
        schritt("Zurück zu den Kacheln") { cd("Zurück").tippen(); warten(1500); text("Mehrere Termine teilen").fetchSemanticsNode() }
        assertTrue("Barrierefreiheit (Teilen, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    // Teilen-Blatt, Seite „Auch zeigen in“ mit anderen eigenen Gruppen
    @Test fun auchZeigenIn() = auchZeigenIn(1f)
    @Test fun auchZeigenInGrosseSchrift() = auchZeigenIn(2f)

    private fun auchZeigenIn(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val heute = java.time.LocalDate.now()
        val termin = de.gamingdoodz.familienzeit.daten.Termin("fest", "Sommerfest", heute, von = java.time.LocalTime.of(15, 0))
        val gruppen = listOf(
            de.gamingdoodz.familienzeit.ui.termin.Gruppenschalter("Oma und Opa", true),
            de.gamingdoodz.familienzeit.ui.termin.Gruppenschalter("Freunde", false, termin.copy(id = "gleich")),
        )
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize()) {
                    de.gamingdoodz.familienzeit.ui.kalender.TeilenInhalt(
                        termin, de.gamingdoodz.familienzeit.daten.Beispieldaten.erzeugen(heute), onSeite = {}, onFertig = {},
                        modifier = androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        gruppen = de.gamingdoodz.familienzeit.ui.termin.Gruppenwahl(gruppen, serie = true, fehler = null) { _, _ -> },
                    )
                }
            }
        }
        warten(1500)
        schritt("Auch zeigen in") {
            text("Auch zeigen in").apply { performScrollTo() }.tippen(); warten(1500); text("Freunde").fetchSemanticsNode(); pruefe()
        }
        assertTrue("Barrierefreiheit (Auch zeigen in, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    // Eine Person, zwei Geräte: Begrüßung, Konto holen, Warnung bei gleichem Namen, QR-Code zum Verbinden
    @Test fun zweitesGeraet() = zweitesGeraet(1f)
    @Test fun zweitesGeraetGrosseSchrift() = zweitesGeraet(2f)

    // Konto und Geräte: Handys der Person, eins abmelden, neuer Wiederherstellungscode
    @Test fun meineGeraete() = meineGeraete(1f)
    @Test fun meineGeraeteGrosseSchrift() = meineGeraete(2f)

    // Essensplan: Gericht eintragen (Zutaten werden vorgeschlagen), danach „Was fehlt noch?“ zum Abhaken
    @Test fun zutaten() = zutaten(1f)
    @Test fun zutatenGrosseSchrift() = zutaten(2f)

    // „Sicherheit und Datenschutz“ in allen drei Ständen der Verschlüsselung, mit und ohne Warnungen (im Rundgang nicht dabei: Beispielfamilie)
    @Test fun sicherheit() = sicherheit(1f)
    @Test fun sicherheitGrosseSchrift() = sicherheit(2f)

    // „Wer kommt?“, Abstimmungen und das Formular (im Rundgang nur der Hinweis für die Beispielfamilie)
    @Test fun werKommt() = werKommt(1f)
    @Test fun werKommtGrosseSchrift() = werKommt(2f)
    @Test fun knoepfeEinzeiligWerKommt() = werKommt(KNOPF_SCHRIFT)

    private fun werKommt(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.kalender.WerKommtBildschirm(
                    TestUmfragen(TestUmfragen.alle + TestUmfragen.anonyme.map { it.copy(inhalt = it.inhalt.copy(event = "fest")) }), TestUmfragen.daten, TestUmfragen.ICH, "Papa", darfSchreiben = true, termin = TestUmfragen.fest,
                    onZurueck = {}, onTermin = {}, onVerschieben = {},
                )
            }
        }
        warten(1500)
        schritt("Wer kommt?") { pruefeMitScrollen() }
        schritt("Abstimmen") { text("Abstimmen").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen() }
        schritt("Anonyme Abstimmung offen") { text("Wohin im Sommer?").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen() }
        schritt("Abstimmung offen") { text("Welcher Tag passt euch am besten?").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen() }
        schritt("Mehr") { cd("Mehr").apply { performScrollTo() }.tippen(); warten(); pruefe(); text("Beenden").tippen(); warten() }
        schritt("Neue Abstimmung") { text("Neue Abstimmung").apply { performScrollTo() }.tippen(); warten(); pruefe() }
        schritt("Neue Abstimmung, ausgeklappt") { text("Mehr").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen() }
        assertTrue("Barrierefreiheit (Wer kommt?, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun sicherheit(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val staende = de.gamingdoodz.familienzeit.konto.Tresor.Stand.entries
        val stand = androidx.compose.runtime.mutableStateOf(staende.first())
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                androidx.compose.runtime.key(stand.value) {
                    de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitInhalt(
                        if (stand.value == de.gamingdoodz.familienzeit.konto.Tresor.Stand.BEREIT) SICHERHEIT_ALLES_AN
                        else de.gamingdoodz.familienzeit.ui.einstellungen.SicherheitsLage(stand.value, abos = emptyList(), bildschirme = emptyList()),
                        onZurueck = {}, onWeg = {},
                    )
                }
            }
        }
        staende.forEach { s ->
            schritt("Sicherheit und Datenschutz ($s)") {
                compose.runOnUiThread { stand.value = s }
                warten()
                pruefeMitScrollen()
            }
        }
        assertTrue("Barrierefreiheit (Sicherheit, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun zutaten(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val heute = java.time.LocalDate.now()
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen(
                    bereich = de.gamingdoodz.familienzeit.ui.gestalten.Kachel.ESSEN, onKachel = {}, zahl = { 0 },
                ) {
                    de.gamingdoodz.familienzeit.ui.essen.EssenInhalt(
                        gerichte = beispielEssen(),
                        montag = de.gamingdoodz.familienzeit.daten.Aufgaben.wochenbeginn(heute),
                        heute = heute,
                        darfSchreiben = true,
                        onWoche = {},
                        onZurueck = null,
                        onSpeichern = { g, fertig -> fertig(g.copy(id = "neu")) },
                        onLoeschen = {},
                        onEinkaufen = {},
                        einkaufListe = listOf(de.gamingdoodz.familienzeit.daten.Artikel("a", "Hackfleisch", "", "fleisch")),
                    )
                }
            }
        }
        warten(1500)
        schritt("Essensplan") { pruefeMitScrollen() }
        schritt("Ideen für euch") {
            compose.onAllNodes(hasContentDescription("Gericht eintragen") and hasClickAction()).onFirst().tippen(); warten()
            pruefe()
        }
        schritt("Vorlieben") {
            text("Vorlieben angeben").apply { performScrollTo() }.tippen(); warten()
            pruefe()
            text("Fertig").tippen(); warten()
        }
        schritt("Gericht eintragen") {
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Lasagne"); warten()
            pruefe()
        }
        schritt("Was fehlt noch?") {
            text("Speichern").tippen(); warten()
            compose.onAllNodes(hasText("Was fehlt noch?")).onFirst().fetchSemanticsNode()
            pruefe()
            text("Abbrechen").tippen(); warten()
        }
        // Den Knopf gibt es nur, wenn diese Woche noch Gerichte mit Zutaten kommen (am Wochenende evtl. nicht)
        if (compose.onAllNodes(hasText("Zutaten der Woche einkaufen")).fetchSemanticsNodes().isNotEmpty()) schritt("Zutaten der Woche") {
            text("Zutaten der Woche einkaufen").apply { performScrollTo() }.tippen(); warten()
            pruefe()
        }
        assertTrue("Barrierefreiheit (Zutaten, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun meineGeraete(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        val veraltet = androidx.compose.runtime.mutableStateOf(false)
        val geraete = listOf(
            de.gamingdoodz.familienzeit.konto.Geraet("g1", "Samsung SM-S938B", "2026-12-22 08:00:00.000Z", true),
            de.gamingdoodz.familienzeit.konto.Geraet("g2", "Google Pixel 8", "2026-12-21 18:30:00.000Z", false),
            de.gamingdoodz.familienzeit.konto.Geraet("g3", "Samsung Galaxy Tab S9", "2026-11-03 10:00:00.000Z", false),
        )
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                ) {
                    androidx.compose.material3.Text(
                        "Konto und Geräte",
                        style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                        modifier = androidx.compose.ui.Modifier.semantics { heading() },
                    )
                    de.gamingdoodz.familienzeit.ui.einstellungen.KontoInhalt(
                        name = "Lena", bildSchluessel = "ich", geraete = geraete, laedt = false,
                        fehler = if (veraltet.value) "Keine Verbindung." else null,
                        code = if (veraltet.value) de.gamingdoodz.familienzeit.ui.einstellungen.CodeLage.VERALTET else de.gamingdoodz.familienzeit.ui.einstellungen.CodeLage.DA,
                        codeFehler = null,
                        onName = {}, onAbmelden = {}, onNochmal = {}, onVerbinden = {}, onHolen = {}, onVerloren = {},
                        onCode = {}, onNeuerCode = {}, onLoeschen = {},
                        gruppe = { inhalt -> androidx.compose.foundation.layout.Column(content = inhalt) },
                        ueberschrift = { t -> androidx.compose.material3.Text(t, modifier = androidx.compose.ui.Modifier.semantics { heading() }) },
                    )
                }
            }
        }
        listOf("Konto und Geräte", "Code anderswo erneuert").forEachIndexed { i, name ->
            schritt(name) {
                compose.runOnUiThread { veraltet.value = i == 1 }
                warten()
                pruefeMitScrollen(ueberschriftNurOben = true)
            }
        }
        assertTrue("Barrierefreiheit (Meine Geräte, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private fun zweitesGeraet(schrift: Float) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        compose.activity.getSharedPreferences("konto", android.content.Context.MODE_PRIVATE).edit().clear()
            .putString("nutzer", "neu").putString("name", "Lena")
            .putString("familie", "fam1").putString("familien_name", "Familie Sonnenschein")
            .putString("rolle", "erwachsener")
            .putString(
                "mitglieder",
                """[{"id":"kev","name":"Kev","role":"ersteller"},{"id":"alt","name":"Lena","role":"erwachsener"},{"id":"neu","name":"Lena","role":"erwachsener"}]""",
            )
            .commit()
        val konto = Konto(compose.activity)
        val ansicht = androidx.compose.runtime.mutableIntStateOf(0)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                androidx.compose.runtime.key(ansicht.intValue) {
                    when (ansicht.intValue) {
                        0 -> WillkommenBildschirm(konto, start = Schritt.START, onFertig = {})
                        1 -> WillkommenBildschirm(konto, start = Schritt.WIEDERHERSTELLEN, onFertig = {}, onAbbrechen = {})
                        2 -> WillkommenBildschirm(konto, start = Schritt.DOPPELT, onFertig = {}, onAbbrechen = {})
                        else -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                            GeraetVerbindenInhalt("K7PM-3QXR-ABCD-EFGH-JKLM-NPQR") {}
                        }
                    }
                }
            }
        }
        listOf("Begrüßung", KONTO_HOLEN, "Bist du schon dabei?", "Weiteres Gerät verbinden").forEachIndexed { i, name ->
            schritt(name) {
                compose.runOnUiThread { ansicht.intValue = i }
                warten()
                // Diese Seiten haben keine feste Kopfzeile: die Überschrift steht oben und scrollt mit
                pruefeMitScrollen(ueberschriftNurOben = true)
            }
        }
        assertTrue("Barrierefreiheit (zweites Gerät, Schrift ${(schrift * 100).toInt()} %): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    private val fehler = linkedSetOf<String>()
    private var seite = ""
    private var schrift = 1f

    private fun rundgang(design: Design, schrift: Float, dunkel: Boolean = false) {
        this.schrift = schrift
        RuntimeEnvironment.setFontScale(schrift)
        starten(design, dunkel)

        // Kalender: alle Ansichten
        listOf("Woche", "Tag", "Monat", "Planer", "Agenda").forEach { ansicht ->
            schritt("Kalender $ansicht") { reiter(ansicht).tippen(); warten(); pruefeMitScrollen() }
        }
        schritt("Alle Funktionen") { compose.menueOeffnen(); pruefeMitScrollen() }
        schritt("Anpassen") {
            compose.ausMenue("Anpassen"); warten(); pruefeMitScrollen()
            compose.onAllNodes(hasContentDescription("Platz 2: Einkauf")).onFirst().tippen(); warten(); pruefe()
            text("Ordner daraus machen").tippen(); warten(); pruefeMitScrollen()
            text("Fertig").tippen(); warten()
            zurueck(); pruefe(); text("Verwerfen").tippen(); warten()
            compose.ausMenue("Anpassen"); warten()
            compose.onAllNodes(hasContentDescription("Platz 2: Einkauf")).onFirst().tippen(); warten()
            text("Ordner daraus machen").tippen(); warten(); text("Fertig").tippen(); warten()
            text("Speichern").tippen(); warten()
        }
        schritt("Heute") {
            compose.ausMenue("Heute"); warten(1500); pruefeMitScrollen()
            text("Anpassen").performScrollTo().tippen(); warten(); pruefeMitScrollen()
            text("Baustein dazu").tippen(); warten(); pruefeMitScrollen(); zurueck()
            text("Speichern").tippen(); warten(); zurueck(); zurueck()
        }
        schritt("Weitere Seiten beim Anpassen") {
            compose.ausMenue("Anpassen"); warten()
            text("Design").performScrollTo().tippen(); warten(); pruefeMitScrollen(); zurueck()
            listOf("Fertige Ansicht", "Ansichten im Kalender", "Auf ein anderes Handy").forEach { s ->
                text(s).performScrollTo().tippen(); warten(); pruefeMitScrollen()
                if (s == "Fertige Ansicht") { text("Überspringen").tippen(); warten(); pruefeMitScrollen(); zurueck() }
                zurueck()
            }
            // Zuletzt: das Blatt liegt in einem eigenen Fenster, „Zurück“ der Seite verlässt hier gleich „Anpassen“
            compose.onAllNodes(hasContentDescription("Freie Zeit") and hasClickAction()).onFirst().performScrollTo().tippen(); warten(); pruefe()
            zurueck()
        }
        schritt("Ordner") {
            compose.onAllNodes(hasContentDescription("Ordner", substring = true) and hasClickAction()).onFirst().tippen(); warten(); pruefe(); zurueck()
            compose.ausMenue("Anpassen"); warten()
            text("Zurücksetzen").performScrollTo().tippen(); warten(); text("Speichern").tippen(); warten()
        }
        schritt("Karten") {
            compose.ausMenue("Karten"); warten(); pruefeMitScrollen()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText("Danke"))
            text("Danke").tippen(); warten(); pruefeMitScrollen(); zurueck()
            text("Einladungen").tippen(); warten(); pruefeMitScrollen()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText("Kaffee und Kuchen"))
            text("Kaffee und Kuchen").tippen(); warten(); pruefeMitScrollen(); zurueck(); zurueck()
        }
        schritt("Geburtstagskalender") {
            compose.ausMenue("Geburtstagskalender"); warten(1500); pruefeMitScrollen(); zurueck()
        }
        schritt("Zum Aufhängen") {
            compose.ausMenue("Zum Aufhängen"); warten(2500); pruefeMitScrollen()
            compose.onAllNodes(hasText("Notfallblatt") and isSelectable()).onFirst().performScrollTo().tippen(); warten(2000); pruefeMitScrollen()
            compose.onAllNodes(hasText("Jahreskalender") and isSelectable()).onFirst().performScrollTo().tippen(); warten(2000)
            pruefeMitScrollen(); zurueck()
        }
        schritt("Freie Zeit") {
            compose.ausMenue("Freie Zeit"); warten(1500); pruefeMitScrollen(); zurueck()
        }
        // Ohne eigene Familie (hier: Beispielfamilie) keine Kachel, die Seite gibt es trotzdem
        schritt("Abstimmungen") {
            compose.runOnUiThread { de.gamingdoodz.familienzeit.ui.kalender.WerKommt.oeffnenAbstimmungen() }
            warten(1500); pruefeMitScrollen(); zurueck()
        }
        schritt("Hilfe") {
            compose.ausMenue("Hilfe"); warten(); text("Ansichten").tippen(); warten(); pruefeMitScrollen(); zurueck()
        }
        schritt("Tutorial") {
            compose.ausMenue("Hilfe"); warten(); text("Tutorial starten").tippen(); warten()
            repeat(10) {
                pruefe()
                if (compose.onAllNodes(hasText("Weiter") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) { text("Weiter").tippen(); warten() }
            }
            text("Los geht’s").tippen(); warten()
        }
        schritt("Wichtige Infos") { compose.ausMenue("Wichtige Infos"); warten(); pruefeMitScrollen(); zurueck() }
        schritt("Termin-Details") {
            leiste("Kalender").tippen(); warten(); reiter("Woche").tippen(); warten()
            compose.onAllNodes(hasClickAction() and hasContentDescription("Uhr", substring = true)).onFirst().tippen(); warten()
            pruefeMitScrollen()
            zurueck()
        }
        schritt("Mehrere Termine teilen") {
            compose.ausMenue("Mehrere Termine teilen")
            warten(1500); text("Termine ankreuzen").fetchSemanticsNode(); pruefeMitScrollen(); zurueck()
        }
        schritt("Neuer Termin") {
            cd("Neuer Termin").tippen(); warten(); pruefeMitScrollen(); zurueck()
        }
        schritt("Vorlagen") {
            cd("Neuer Termin").tippen(); warten(); cd("Vorlagen bearbeiten").performScrollTo().tippen(); warten(1500); pruefeMitScrollen(); zurueck(); zurueck()
        }
        schritt("Suche") { cd("Suchen").tippen(); warten(); pruefe(); zurueck() }
        // Familie (Karte in den Einstellungen) und was darunter liegt
        schritt("Familie") { compose.ausMenue("Einstellungen"); warten(); text("Familie").tippen(); warten(); pruefeMitScrollen() }
        // „Jemanden einladen“ gibt es nur mit eigener Familie (hier: Beispielfamilie)
        if (compose.onAllNodes(hasText("Jemanden einladen")).fetchSemanticsNodes().isNotEmpty()) {
            schritt("Einladen") { text("Jemanden einladen").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck() }
        }
        schritt("Familie verlassen") { zurueck(); zurueck() }

        // Einstellungen mit allen Unterseiten
        schritt("Einstellungen") { compose.ausMenue("Einstellungen"); warten(); pruefeMitScrollen() }
        listOf("Aussehen", "Kalender", "Erinnerungen", "Kinder und Wand", "Konto und Geräte", "Sicherheit und Datenschutz", "Über die App").forEach { s ->
            schritt("Einstellungen $s") { text(s).apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck() }
        }
        schritt("Lizenzen und Quellen") { text("Über die App").apply { performScrollTo() }.tippen(); warten(); text("Lizenzen und Quellen").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck(); zurueck() }
        schritt("Impressum") { text("Über die App").apply { performScrollTo() }.tippen(); warten(); text("Impressum").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck(); zurueck() }
        schritt("Neuerungen") { text("Über die App").apply { performScrollTo() }.tippen(); warten(); text("Neuerungen").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck(); zurueck() }
        listOf("Papierkorb", "Sichern und Umziehen", "Andere Kalender").forEach { s ->
            schritt(s) { text(s).apply { performScrollTo() }.tippen(); warten(1500); pruefeMitScrollen(); zurueck() }
        }
        // Kinderansicht und Wandmodus: nur noch unter Einstellungen → Kinder und Wand
        schritt("Kinderansicht") { text("Kinder und Wand").apply { performScrollTo() }.tippen(); warten(); text("Kinderansicht öffnen").apply { performScrollTo() }.tippen(); warten(); pruefeMitScrollen(); zurueck() }
        schritt("Wandmodus") {
            // Nach der Kinderansicht kann die Startseite der Einstellungen offen sein: dann Kinder und Wand wieder öffnen
            if (compose.onAllNodes(hasText("Wandmodus öffnen")).fetchSemanticsNodes().isEmpty()) {
                text("Kinder und Wand").apply { performScrollTo() }.tippen(); warten()
            }
            text("Wandmodus öffnen").apply { performScrollTo() }.tippen(); warten(); pruefe(); zurueck(); warten()
            if (compose.onAllNodes(hasText("Wandmodus öffnen")).fetchSemanticsNodes().isNotEmpty()) zurueck()
        }
        schritt("Einstellungen verlassen") { zurueck() }

        // Untere Leiste
        listOf("Einkauf", "Aufgaben", "Essen").forEach { b ->
            schritt(b) { leiste(b).tippen(); warten(1500); pruefeMitScrollen() }
        }
        val titel = "${design.titel}, Schrift ${(schrift * 100).toInt()} %${if (dunkel) ", dunkel" else ""}"
        assertTrue("Barrierefreiheit ($titel): ${fehler.size} Stellen\n" + fehler.joinToString("\n"), fehler.isEmpty())
    }

    /** Ein Schritt des Rundgangs; klappt das Hinkommen nicht, wird das notiert und es geht weiter. */
    private fun schritt(name: String, block: () -> Unit) {
        seite = name
        try {
            block()
        } catch (e: Throwable) {
            fehler += "$name: nicht erreichbar (${e.javaClass.simpleName}: ${e.message?.lineSequence()?.take(8)?.joinToString(" | ")})"
        }
    }

    /** Prüft die Seite, scrollt dann (falls es etwas zu scrollen gibt) Stück für Stück nach unten und prüft weiter. */
    private fun pruefeMitScrollen(ueberschriftNurOben: Boolean = false) {
        pruefe()
        val scrollbar = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.height > 200f }
        if (scrollbar.isEmpty()) return
        // Die größte scrollbare Fläche ist der Inhalt der Seite.
        val inhalt = scrollbar.maxBy { it.boundsInRoot.width * it.boundsInRoot.height }
        repeat(8) {
            compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes().firstOrNull { it.id == inhalt.id } ?: return
            compose.onNode(androidx.compose.ui.test.SemanticsMatcher("scroll ${inhalt.id}") { it.id == inhalt.id })
                .performTouchInput { swipeUp() }
            warten(500)
            pruefe(mitUeberschrift = !ueberschriftNurOben)
        }
    }

    private fun pruefe(mitUeberschrift: Boolean = true) {
        val mindestens = with(compose.density) { 48.dp.toPx() } - 1f
        // Mit offenem Dialog gibt es zwei Wurzeln; die erste ist die Seite dahinter (Dialog-Inhalt wird mitgeprüft)
        val wurzel = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
        val knoten = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("alle") { true }).fetchSemanticsNodes()
            .filter { sichtbar(it, wurzel) }
        val einzeln = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("alle") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes().filter { sichtbar(it, wurzel) }
        // Die Suche beginnt mit dem Suchfeld (TalkBack landet dort), Überschriften kommen mit den Treffern.
        if (mitUeberschrift && seite != "Suche" && einzeln.none { it.config.contains(SemanticsProperties.Heading) }) fehler += "$seite: keine Überschrift für TalkBack"
        knoten.forEach { k ->
            val name = name(k)
            val klickbar = k.config.contains(SemanticsActions.OnClick)
            val schalter = k.config.contains(SemanticsProperties.ToggleableState)
            val feld = k.config.contains(SemanticsActions.SetText)
            // Farbige Wörter mitten im Text (Hilfe): Compose legt dafür unsichtbare Flächen ohne Namen an. TalkBack
            // bekommt sie über den Text selbst, dazu als Aktionen (HilfeBildschirm, geprüft in HilfeBilder).
            if (k.config.any { it.key.name == "LinkTestMarker" }) return@forEach
            if ((klickbar || schalter || feld) && name.isBlank()) {
                fehler += "$seite: ${art(k)} ohne Namen (${k.config.getOrNull(SemanticsProperties.Role) ?: "?"}, bei ${k.boundsInRoot.kurz()})"
            }
            if (klickbar || schalter) {
                val flaeche = k.touchBoundsInRoot
                val b = maxOf(flaeche.width, k.size.width.toFloat())
                val h = maxOf(flaeche.height, k.size.height.toFloat())
                if (b < mindestens || h < mindestens) {
                    val dp = with(compose.density) { "${b.toDp().value.toInt()} x ${h.toDp().value.toInt()} dp" }
                    fehler += "$seite: „${name.take(40)}“ zu klein ($dp)"
                }
            }
        }
        if (schrift == KNOPF_SCHRIFT) {
            einzeln.forEach { k ->
                // Mit Silbentrennung („Eltern-abend“ im Planer) ist es richtig
                k.layouts().filter { it.trenntWort() && it.layoutInput.style.hyphens != Hyphens.Auto }.forEach { fehler += "$seite: Wort getrennt in „${it.layoutInput.text.text.take(40)}“" }
            }
            // Ein Knopf mit genau einem Text (keine Listenzeile mit Titel und Erklärung). Große Karten der
            // Einstellungen, Listenzeilen mit Schalter und Termine (Planer, „09:30  Kinderarzt · Mama“ auf „Heute“) dürfen zwischen Wörtern umbrechen.
            if (seite !in setOf("Einstellungen", "Alle Funktionen", "Anpassen", "Ordner", "Kalender Planer")) einzeln.filter { it.config.contains(SemanticsActions.OnClick) && !it.config.contains(SemanticsActions.SetText) }.forEach { k ->
                val texte = k.alleDarin().flatMap { it.layouts() }
                val termin = seite == "Heute" && texte.firstOrNull()?.layoutInput?.text?.text?.contains(Regex("^\\d\\d:\\d\\d ")) == true
                if (texte.size == 1 && texte[0].lineCount > 1 && !termin) fehler += "$seite: Knopf zweizeilig „${texte[0].layoutInput.text.text.take(60)}“"
            }
        }
        if (schrift > 1f) einzeln.forEach { k ->
            k.layouts().forEach { r ->
                val gekuerzt = (0 until r.lineCount).any { r.isLineEllipsized(it) }
                val mp = r.multiParagraph
                // Einzeilig und breiter als der Platz (ohne „…“), oder höher als der Platz: abgeschnitten
                val zuBreit = r.lineCount == 1 && mp.intrinsics.maxIntrinsicWidth > r.size.width + 2f
                val zuHoch = mp.height > r.size.height * 1.05f + 2f || mp.didExceedMaxLines
                // Bewusst abgeschnitten (einzeilig, ohne Umbruch, „Clip“): z. B. kleine Termine im Monatsraster,
                // deren ganzer Text im Tag vorgelesen wird und darunter in der Liste steht.
                val bewusst = !r.layoutInput.softWrap && r.layoutInput.overflow == androidx.compose.ui.text.style.TextOverflow.Clip && r.layoutInput.maxLines == 1
                if (!gekuerzt && !bewusst && (zuBreit || zuHoch)) {
                    fehler += "$seite: Text abgeschnitten „${r.layoutInput.text.text.take(40)}“ " +
                        "[platz ${r.size}, braucht ${mp.intrinsics.maxIntrinsicWidth.toInt()}x${mp.height.toInt()}]"
                }
            }
        }
    }

    private fun SemanticsNode.layouts(): List<TextLayoutResult> = mutableListOf<TextLayoutResult>().also {
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(it)
    }

    private fun SemanticsNode.alleDarin(): List<SemanticsNode> = listOf(this) + children.flatMap { it.alleDarin() }

    private fun sichtbar(k: SemanticsNode, wurzel: Rect): Boolean {
        val b = k.boundsInRoot
        return b.width > 0f && b.height > 0f && b.bottom > wurzel.top && b.top < wurzel.bottom && b.right > wurzel.left && b.left < wurzel.right
    }

    private fun name(k: SemanticsNode): String =
        (k.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            k.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(k.config.getOrNull(SemanticsProperties.EditableText)?.text))
            .joinToString(" ").trim()

    private fun art(k: SemanticsNode) = when {
        k.config.contains(SemanticsProperties.ToggleableState) -> "Schalter/Kästchen"
        k.config.contains(SemanticsActions.SetText) -> "Eingabefeld"
        else -> "Knopf"
    }

    private fun Rect.kurz() = "${left.toInt()},${top.toInt()}"

    private fun starten(design: Design, dunkel: Boolean) {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val einstellungen = Einstellungen(compose.activity)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel, design = design) {
                FamilienZeitApp(einstellungen, konto, kalender)
            }
        }
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.termine.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        warten(1500)
    }

    private fun reiter(name: String) = compose.onNode(hasText(name) and isSelectable())
    private fun leiste(name: String) = compose.onAllNodes(hasText(name) and isSelectable()).onFirst()
    private fun cd(name: String) = compose.onAllNodes(hasContentDescription(name) and hasClickAction()).onFirst()
    private fun text(name: String) = compose.onAllNodes(hasText(name) and hasClickAction()).onFirst()

    private fun zurueck() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        warten()
    }

    private fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun warten(ms: Long = 1000) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
    }
}

/** Kevs Handy: Schrift eher groß. */
private const val KNOPF_SCHRIFT = 1.3f
