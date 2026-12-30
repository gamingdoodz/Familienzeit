package de.gamingdoodz.familienzeit

import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import android.Manifest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isSelectable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.personen.PersonBildschirm
import de.gamingdoodz.familienzeit.ui.einkauf.EinkaufInhalt
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabenInhalt
import de.gamingdoodz.familienzeit.ui.essen.EssenInhalt
import de.gamingdoodz.familienzeit.ui.infos.InfosInhalt
import de.gamingdoodz.familienzeit.ui.wand.WandInhalt
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.AufgabenTakt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.papierkorb.PapierkorbInhalt
import de.gamingdoodz.familienzeit.ui.kinder.KinderInhalt
import java.time.LocalTime
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.After
import org.junit.Rule
import org.junit.Test
import de.gamingdoodz.familienzeit.ui.suche.SucheInhalt
import de.gamingdoodz.familienzeit.ui.suche.Suchfrage
import org.junit.runner.RunWith
import org.junit.Assert.assertTrue
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import de.gamingdoodz.familienzeit.daten.Sprachsatz
import de.gamingdoodz.familienzeit.ui.sprache.SprachInhalt
import de.gamingdoodz.familienzeit.ui.sprache.SprachZustand
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlageBearbeitenBildschirm
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlagenInhalt

/**
 * Erzeugt Bilder aller Bildschirme in Hell und Dunkel, ohne Handy.
 * Läuft im Workflow "Bilder", die PNGs landen in app/build/bilder.
 * Größe 1200 x 2400 (Seitenverhältnis 1:2), passt auch für den Play Store.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w400dp-h800dp-xxhdpi")
class AppBilder {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After fun schriftZuruecksetzen() = RuntimeEnvironment.setFontScale(1f)

    @Test fun hell() = kalender(dunkel = false)

    @Test fun dunkel() = kalender(dunkel = true)

    @Test fun willkommenHell() = willkommen(dunkel = false)

    @Test fun willkommenDunkel() = willkommen(dunkel = true)

    @Test fun familieHell() = familie(dunkel = false)

    @Test fun familieDunkel() = familie(dunkel = true)

    @Test fun terminHell() = neuerTermin(dunkel = false)

    @Test fun terminDunkel() = neuerTermin(dunkel = true)

    @Test fun einstellungenHell() = einstellungen(dunkel = false)

    @Test fun einstellungenDunkel() = einstellungen(dunkel = true)

    /** Systemschrift auf 200 %: nichts darf abgeschnitten oder überdeckt sein. */
    @Test fun grosseSchrift() {
        RuntimeEnvironment.setFontScale(2f)
        starten(dunkel = false)
        foto("9_grosse_schrift_woche")
        reiter("Tag").tippen(); warten()
        foto("9_grosse_schrift_tag")
        reiter("Planer").tippen(); warten()
        foto("9_grosse_schrift_planer")
        reiter("Monat").tippen(); warten()
        foto("9_grosse_schrift_monat")
    }

    /** Alles Antippbare hat einen Namen für den Bildschirmleser und ist mindestens 48 dp groß. */
    @Test fun bedienbar() {
        starten(dunkel = false)
        listOf("Woche", "Tag", "Planer", "Monat", "Agenda").forEach { ansicht ->
            reiter(ansicht).tippen(); warten()
            pruefeBedienbar(ansicht)
        }
        // Termine werden als ganzer Satz vorgelesen.
        zuOmaScrollen()
        compose.onAllNodes(hasContentDescription("Oma kommt", substring = true) and hasClickAction()).onFirst()
            .assertExists()
    }

    /** Mehrere Familien auf einem Handy: Pille oben im Kalender und die Liste zum Wechseln. */
    @Test fun mehrereFamilien() {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        var liste by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                if (!liste) {
                    de.gamingdoodz.familienzeit.ui.kalender.KalenderBildschirm(
                        kalender = kalender, darfSchreiben = true, meldung = null, onMeldungWeg = {},
                        onNeuerTermin = {}, onBearbeiten = {}, onFamilie = {},
                        familie = "Familie Sonnenschein",
                    )
                } else {
                    androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                        ) {
                            androidx.compose.material3.Text("Deine Familien", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                            de.gamingdoodz.familienzeit.ui.familie.FamilienZeile(
                                de.gamingdoodz.familienzeit.konto.Familien.Eintrag(0, "Familie Sonnenschein", true, de.gamingdoodz.familienzeit.konto.Rolle.ERSTELLER), {},
                            )
                            de.gamingdoodz.familienzeit.ui.familie.FamilienZeile(
                                de.gamingdoodz.familienzeit.konto.Familien.Eintrag(1, "Familie Müller", false, de.gamingdoodz.familienzeit.konto.Rolle.ERWACHSENER), {},
                            )
                            de.gamingdoodz.familienzeit.ui.familie.WeitereFamilieKarte(onClick = {})
                        }
                    }
                }
            }
        }
        warten()
        foto("15_mehrere_familien_hell")
        liste = true
        warten()
        foto("15_familien_wechseln_hell")
    }

    @Test fun papierkorbHell() = papierkorb(dunkel = false)

    @Test fun papierkorbDunkel() = papierkorb(dunkel = true)

    /** Papierkorb mit ein paar gelöschten Beispielterminen, dazu leer und mit großer Schrift. */
    private fun papierkorb(dunkel: Boolean) {
        val jetzt = Instant.now()
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        fun weg(titel: String, vorStunden: Long) = bsp.termine.first { it.titel == titel }
            .let { it.copy(id = "p$vorStunden", geloeschtAm = jetzt.minus(Duration.ofHours(vorStunden))) }
        val geloescht = listOf(
            weg("Kinderarzt", 1),
            weg("Schwimmkurs", 3),
            weg("Elternabend", 26),
            weg("Fußball", 24 * 4),
            weg("Turnen", 24 * 27 + 5).copy(wiederholung = Wiederholung.WOECHENTLICH),
        )
        var daten by mutableStateOf(Kalenderdaten(bsp.personen, geloescht))
        var schrift by mutableStateOf(1f)
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) {
                FamilienZeitTheme(dunkel = dunkel) {
                    PapierkorbInhalt(daten, darfSchreiben = true, onZurueck = {}, onZurueckholen = {}, onLoeschen = {}, onLeeren = {}, jetzt = jetzt)
                }
            }
        }
        warten(1500)
        foto("11_papierkorb_${modus(dunkel)}")
        if (!dunkel) {
            pruefeBedienbar("Papierkorb")
            schrift = 2f
            warten(1500)
            foto("11_papierkorb_grosse_schrift")
            schrift = 1f
        }
        daten = Kalenderdaten(bsp.personen, emptyList())
        warten(1500)
        foto("11_papierkorb_leer_${modus(dunkel)}")
    }


    /** Alles Antippbare hat einen Namen und ist mindestens 48 dp groß. */
    private fun pruefeBedienbar(ansicht: String) {
        val mindestens = with(compose.density) { 48.dp.toPx() } - 1f
        // Nur was gerade auf dem Bildschirm ist (Nachbarseiten im Blätterer haben keine Fläche).
        compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { it.boundsInRoot.width > 0f && it.boundsInRoot.height > 0f }
            .forEach { knoten ->
            val name = (knoten.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                knoten.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
            val flaeche = knoten.touchBoundsInRoot
            assertTrue("$ansicht: Knopf ohne Namen bei ${knoten.boundsInRoot}: ${knoten.config}", name.isNotBlank())
            // Am Rand angeschnittene Elemente: die volle Größe zählt.
            val breite = maxOf(flaeche.width, knoten.size.width.toFloat())
            val hoehe = maxOf(flaeche.height, knoten.size.height.toFloat())
            assertTrue(
                "$ansicht: „$name“ ist zu klein ($breite x $hoehe px)",
                breite >= mindestens && hoehe >= mindestens,
            )
        }
    }

    @Test fun vorlagenHell() = vorlagen(dunkel = false)

    @Test fun vorlagenDunkel() = vorlagen(dunkel = true)

    /** Vorlagen wie in einer echten Familie (mit Vorschlag aus häufigen Terminen). */
    private fun vorlagen(dunkel: Boolean) {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        val daten = Kalenderdaten(bsp.personen, bsp.termine, vorlagen = Beispieldaten.vorlagen().take(4))
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                VorlagenInhalt(daten, darfSchreiben = true, onZurueck = {}, onBearbeiten = {}, onUebernehmen = {})
            }
        }
        warten(1500)
        foto("12_vorlagen_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Vorlagen")
    }

    @Test fun einkaufHell() = einkauf(dunkel = false)

    @Test fun einkaufDunkel() = einkauf(dunkel = true)

    /** Einkaufsliste einer Familie: Abteilungen, Mengen, wer es eingetragen hat, schon im Wagen. */
    private fun einkauf(dunkel: Boolean) {
        val (personen, liste) = beispielEinkauf()
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                EinkaufInhalt(liste, personen, darfSchreiben = true, onZurueck = {}, onEintragen = {}, onAbhaken = { _, _ -> }, onAendern = {}, onLoeschen = {}, onAufraeumen = {}, vorschlaege = beispielVorschlaege(liste))
            }
        }
        warten(1500)
        foto("15_einkauf_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Einkauf")
    }

    @Test fun aufgabenHell() = aufgaben(dunkel = false)

    @Test fun aufgabenDunkel() = aufgaben(dunkel = true)

    /** Aufgaben und Ämtchen mit Sternen, in den Listen-Reitern unten. */
    private fun aufgaben(dunkel: Boolean) {
        val (personen, aufgaben, haken) = beispielAufgaben()
        val heute = LocalDate.now()
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Hauptrahmen(bereich = Kachel.AUFGABEN, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 9 else if (it == Kachel.AUFGABEN) 3 else 0 }) {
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
        foto("17_aufgaben_${modus(dunkel)}")
        if (!dunkel) {
            pruefeBedienbar("Aufgaben")
            compose.onNodeWithContentDescription("Neue Aufgabe").tippen()
            warten(1000)
            foto("17_aufgabe_neu_hell")
        }
    }

    @Test fun essenHell() = essen(dunkel = false)

    @Test fun essenDunkel() = essen(dunkel = true)

    /** Essensplan der Woche mit Zutaten. */
    private fun essen(dunkel: Boolean) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Hauptrahmen(bereich = Kachel.ESSEN, onKachel = {}, zahl = { if (it == Kachel.EINKAUF) 9 else if (it == Kachel.AUFGABEN) 3 else 0 }) {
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
        foto("18_essen_${modus(dunkel)}")
        if (!dunkel) {
            pruefeBedienbar("Essen")
            compose.onAllNodes(hasClickAction() and hasContentDescription("Abend:", substring = true)).onFirst().tippen()
            warten(1000)
            foto("18_gericht_hell")
        }
    }

    @Test fun infosHell() = infos(dunkel = false)

    @Test fun infosDunkel() = infos(dunkel = true)

    /** Wichtige Infos: Nummern zum Antippen, Notizen, Notruf. */
    private fun infos(dunkel: Boolean) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                // Infos stehen unter Familie: eigene Seite mit Zurück-Pfeil und eigenem Plus
                InfosInhalt(infos = beispielInfos(), darfSchreiben = true, onZurueck = {}, onAnrufen = {}, onSpeichern = {}, onLoeschen = {})
            }
        }
        warten(1500)
        foto("19_infos_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Infos")
    }

    @Test fun wandHell() = wand(dunkel = false, name = "20_wand_hell")

    @Test fun wandDunkel() = wand(dunkel = true, name = "20_wand_dunkel")

    /** Wandmodus auf einem Tablet quer (drei Spalten). */
    @Test
    @Config(sdk = [36], qualifiers = "de-rDE-w1280dp-h800dp-land-mdpi")
    fun wandTablet() = wand(dunkel = false, name = "20_wand_tablet")

    /** Wandmodus auf dem Tablet, umgeschaltet auf die Kinderansicht. */
    @Test
    @Config(sdk = [36], qualifiers = "de-rDE-w1280dp-h800dp-land-mdpi")
    fun wandTabletKinder() = wand(dunkel = false, name = "20_wand_tablet_kinder", kinder = true)

    /** Wandmodus auf einem Fernseher oder Monitor (Full HD, 960 x 540 dp). */
    @Test
    @Config(sdk = [36], qualifiers = "de-rDE-w960dp-h540dp-land-xhdpi")
    fun wandFernseher() = wand(dunkel = false, name = "20_wand_fernseher")

    /** Wandmodus auf einem großen Bildschirm (1920 x 1080 dp), dunkel. */
    @Test
    @Config(sdk = [36], qualifiers = "de-rDE-w1920dp-h1080dp-land-mdpi")
    fun wandGross() = wand(dunkel = true, name = "20_wand_gross")

    /** Wandmodus auf einem Tablet hochkant (zwei Spalten). */
    @Test
    @Config(sdk = [36], qualifiers = "de-rDE-w800dp-h1280dp-port-mdpi")
    fun wandHochkant() = wand(dunkel = false, name = "20_wand_hochkant")

    private fun wand(dunkel: Boolean, name: String, kinder: Boolean = false) {
        val (_, aufgaben, haken) = beispielAufgaben()
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        val daten = Beispieldaten.erzeugen(LocalDate.now()).mit(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        var art by mutableStateOf(if (kinder) de.gamingdoodz.familienzeit.ui.wand.WandArt.KINDER else de.gamingdoodz.familienzeit.ui.wand.WandArt.FAMILIE)
        var person by mutableStateOf("")
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                WandInhalt(
                    daten = daten,
                    aufgaben = aufgaben,
                    haken = haken,
                    essen = beispielEssen(),
                    infos = beispielInfos(),
                    zettel = beispielZettel(daten.personen),
                    jetzt = LocalDate.now().atTime(10, 0),
                    onZurueck = {},
                    onAbhaken = { _, _ -> },
                    art = art,
                    onArt = { art = it },
                    kinder = {
                        KinderInhalt(
                            daten = daten,
                            heute = LocalDate.now(),
                            jetzt = LocalTime.of(10, 0),
                            personId = person,
                            onPerson = { person = it },
                            geburtstage = true,
                            onZurueck = {},
                            aufgaben = aufgaben,
                            haken = haken,
                            kopfzeile = false,
                        )
                    },
                )
            }
        }
        warten(1500)
        foto(name)
        if (name == "20_wand_hell") pruefeBedienbar("Wandmodus")
    }

    @Test fun vorlageBearbeitenHell() = vorlageBearbeiten(dunkel = false)

    @Test fun vorlageBearbeitenDunkel() = vorlageBearbeiten(dunkel = true)

    private fun vorlageBearbeiten(dunkel: Boolean) {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        repeat(50) { if (kalender.daten.vorlage("bv1") == null) warten(100) }
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                VorlageBearbeitenBildschirm(kalender, "bv1", onZurueck = {})
            }
        }
        warten(1500)
        foto("13_vorlage_${modus(dunkel)}")
    }

    @Test fun spracheHell() = sprache(dunkel = false)

    @Test fun spracheDunkel() = sprache(dunkel = true)

    /** Termin per Sprache: erst beim Zuhören, dann mit verstandenem Satz und Vorschau. */
    private fun sprache(dunkel: Boolean) {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        val satz = "Morgen 15 Uhr Turnen Lena, Papa holt ab"
        val ergebnis = Sprachsatz.verstehen(satz, bsp.personen, bsp.vorlagen + bsp.vorschlaege)
        var zustand by mutableStateOf(SprachZustand.HOERT)
        var text by mutableStateOf("")
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    SprachInhalt(
                        zustand = zustand,
                        pegel = 0.6f,
                        teilText = "Morgen 15 Uhr Turnen",
                        text = text,
                        onText = {},
                        fehler = null,
                        ergebnis = if (text.isBlank()) null else ergebnis,
                        daten = bsp,
                        onMikro = {},
                        onEintragen = {},
                        onAnpassen = {},
                    )
                }
            }
        }
        warten(1500)
        foto("14_sprache_hoert_${modus(dunkel)}")
        zustand = SprachZustand.BEREIT
        text = satz
        warten(1500)
        foto("14_sprache_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Sprache")
    }

    @Test fun sucheHell() = suche(dunkel = false)

    @Test fun sucheDunkel() = suche(dunkel = true)

    /** Suche: erst leer mit letzten Suchen, dann mit Treffern. */
    private fun suche(dunkel: Boolean) {
        val heute = LocalDate.now()
        val bsp = Beispieldaten.erzeugen(heute)
        var frage by mutableStateOf(Suchfrage())
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                SucheInhalt(
                    bsp, frage, onFrage = { frage = it }, verlauf = listOf("Turnen", "Kita", "Zahnarzt"),
                    onVerlaufLeeren = {}, onZurueck = {}, onSuchen = {}, onTreffer = {}, heute = heute, tastaturZeigen = false, imHintergrund = false,
                    listen = de.gamingdoodz.familienzeit.daten.Listendaten(
                        beispielAufgaben().second, beispielAufgaben().third, beispielEssen(), beispielEinkauf().second,
                    ),
                )
            }
        }
        warten(1500)
        foto("16_suche_leer_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Suche leer")
        frage = Suchfrage("oma")
        warten(1500)
        foto("16_suche_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Suche")
        frage = Suchfrage("turn", setOf("lena"))
        warten(1500)
        foto("16_suche_person_${modus(dunkel)}")
        frage = Suchfrage("milch")
        warten(1500)
        foto("16_suche_listen_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Suche Listen")
        frage = Suchfrage("xylophon")
        warten(1500)
        foto("16_suche_nichts_${modus(dunkel)}")
    }

    @Test fun kinderHell() = kinder(dunkel = false)

    @Test fun kinderDunkel() = kinder(dunkel = true)

    /** Kinderansicht der Beispielfamilie um 10 Uhr (Kinderarzt läuft gerade), erst für alle, dann für Lena. */
    private fun kinder(dunkel: Boolean) {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        val daten = bsp.mit(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        var person by mutableStateOf("")
        val aufgabenFuerKinder = beispielAufgaben()
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                KinderInhalt(
                    daten = daten,
                    heute = LocalDate.now(),
                    jetzt = LocalTime.of(10, 0),
                    personId = person,
                    onPerson = { person = it },
                    geburtstage = true,
                    onZurueck = {},
                    aufgaben = aufgabenFuerKinder.second,
                    haken = aufgabenFuerKinder.third,
                )
            }
        }
        warten(1500)
        foto("15_kinder_${modus(dunkel)}")
        if (!dunkel) pruefeBedienbar("Kinderansicht")
        compose.onAllNodes(hasContentDescription("Für Lena") and hasClickAction()).onFirst().tippen()
        warten(1500)
        foto("15_kinder_lena_${modus(dunkel)}")
        if (!dunkel) {
            // Wie oft noch schlafen wird als Satz vorgelesen (je nach Wochentag steht es weiter unten in der Liste)
            val mal = hasContentDescription("Mal schlafen", substring = true)
            compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(mal)
            compose.onAllNodes(mal).onFirst().assertExists()
        }
    }

    @Test fun personHell() = person(dunkel = false)

    @Test fun personDunkel() = person(dunkel = true)

    private fun person(dunkel: Boolean) {
        val konto = Konto(compose.activity)
        konto.willkommenFertig()
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        // Beispielfamilie laden lassen, dann Lena bearbeiten
        repeat(50) { if (kalender.daten.person("lena") == null) warten(100) }
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                PersonBildschirm(kalender, konto, "lena", onZurueck = {})
            }
        }
        warten(1500)
        foto("8_person_${modus(dunkel)}")
    }

    private fun kalender(dunkel: Boolean) {
        val modus = modus(dunkel)
        starten(dunkel)
        foto("1_woche_$modus")

        reiter("Planer").tippen(); warten()
        foto("1_planer_$modus")

        reiter("Tag").tippen(); warten()
        foto("2_tag_$modus")

        reiter("Monat").tippen(); warten()
        foto("3_monat_$modus")

        reiter("Agenda").tippen(); warten()
        foto("4_liste_$modus")

        // Termin-Details liegen in einem eigenen Fenster, deshalb zuletzt.
        zuOmaScrollen()
        compose.onAllNodes(hasContentDescription("Oma kommt", substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("5_termin_$modus")
    }

    private fun neuerTermin(dunkel: Boolean) {
        starten(dunkel)
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Schwimmkurs")
        compose.onAllNodes(hasText("Lena") and hasClickAction()).onFirst().tippen()
        compose.onNode(hasText("Wiederholen") and hasClickAction()).tippen(); warten()
        compose.onAllNodes(hasText("Wöchentlich") and hasClickAction()).onFirst().tippen(); warten()
        foto("10_neuer_termin_${modus(dunkel)}")
    }

    private fun einstellungen(dunkel: Boolean) {
        starten(dunkel)
        compose.ausMenue("Einstellungen"); warten()
        foto("6_einstellungen_${modus(dunkel)}")
    }

    private fun willkommen(dunkel: Boolean) {
        starten(dunkel, willkommenErledigt = false)
        foto("0_willkommen_${modus(dunkel)}")
    }

    private fun familie(dunkel: Boolean) {
        starten(dunkel)
        compose.ausMenue("Einstellungen"); warten()
        compose.onAllNodes(hasText("Familie") and hasClickAction()).onFirst().tippen(); warten()
        foto("7_familie_${modus(dunkel)}")
    }

    private fun modus(dunkel: Boolean) = if (dunkel) "dunkel" else "hell"

    private fun starten(dunkel: Boolean, willkommenErledigt: Boolean = true) {
        // Kein Netz: das Konto bleibt lokal, start() wird nicht aufgerufen.
        val konto = Konto(compose.activity)
        if (willkommenErledigt) konto.willkommenFertig()
        // Ohne Familie zeigt der Kalender die Beispielfamilie; der Hinweis darauf stört auf den Bildern.
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        kalender.beispielHinweis = false
        // Feiertage und echte Schulferien (NRW) wie in der App
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        kalender.besondereSetzen(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        // Benachrichtigungen erlaubt, sonst zeigen die Einstellungen den Hinweis dazu
        Shadows.shadowOf(compose.activity.application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                FamilienZeitApp(Einstellungen(compose.activity), konto, kalender)
            }
        }
        warten()
    }

    /** In „Alle“ steht der Termin weiter unten: die Liste bis dahin scrollen (die letzte scrollbare Fläche; davor steht die Countdown-Leiste). */
    private fun zuOmaScrollen() {
        compose.onAllNodes(hasScrollToIndexAction()).onLast()
            .performScrollToNode(hasContentDescription("Oma kommt", substring = true))
        warten()
    }

    private fun reiter(name: String): SemanticsNodeInteraction =
        compose.onNode(hasText(name) and isSelectable())

    // Tippen über die Bedienhilfe statt Fingerberührung: klappt auch bei angehaltener Uhr.
    private fun SemanticsNodeInteraction.tippen() {
        performSemanticsAction(SemanticsActions.OnClick)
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

/** Beispiel-Einkaufsliste für die Bilder (Personen mit Konto, damit man sieht, wer was eingetragen hat). */
internal fun beispielEinkauf(): Pair<List<de.gamingdoodz.familienzeit.daten.Person>, List<de.gamingdoodz.familienzeit.daten.Artikel>> {
    val personen = Beispieldaten.erzeugen(LocalDate.now()).personen.mapIndexed { i, p -> p.copy(nutzer = "u$i") }
    fun a(id: String, titel: String, menge: String = "", von: Int = 0, erledigt: Boolean = false, notiz: String = "") =
        de.gamingdoodz.familienzeit.daten.Artikel(
            id, titel, menge, de.gamingdoodz.familienzeit.daten.Einkauf.abteilungFuer(titel).schluessel, erledigt, "u${von % personen.size}", notiz = notiz,
        )
    return personen to listOf(
        a("1", "Bananen", "6", 0), a("2", "Tomaten", "500 g", 1), a("3", "Milch", "2 l", 0), a("4", "Joghurt", "4x", 2),
        a("5", "Brötchen", "8", 1), a("6", "Nudeln", von = 0), a("7", "Fischstäbchen", von = 2), a("8", "Windeln", "Gr. 4", 1, notiz = "Die blaue Packung"),
        a("9", "Apfelschorle", "1 Kiste", 3), a("10", "Butter", erledigt = true), a("11", "Eier", "10", erledigt = true),
    )
}

/** Kluge Vorschläge für die Bilder: Gewohnheiten der letzten Wochen und ein Essensplan. */
internal fun beispielVorschlaege(liste: List<de.gamingdoodz.familienzeit.daten.Artikel>): de.gamingdoodz.familienzeit.daten.Einkaufsvorschlaege {
    val heute = LocalDate.now()
    fun k(titel: String, vorTagen: Long, menge: String = "") = de.gamingdoodz.familienzeit.daten.Kauf(
        "$titel$vorTagen", titel, menge, de.gamingdoodz.familienzeit.daten.Einkauf.abteilungFuer(titel).schluessel, heute.minusDays(vorTagen),
    )
    val kaeufe = listOf(28L, 21L, 14L, 7L).map { k("Kaffee", it * 2, "500 g") } +
        listOf(12L, 9L, 6L, 3L).map { k("Toast", it) } +
        listOf(35L, 21L, 7L).map { k("Klopapier", it, "1 Pack") } +
        listOf(20L, 10L, 4L).map { k("Käse", it) }
    val gerichte = listOf(
        de.gamingdoodz.familienzeit.daten.Gericht("g1", heute.plusDays(1), titel = "Lasagne", zutaten = "500 g Hackfleisch, Lasagneplatten, Tomaten"),
        de.gamingdoodz.familienzeit.daten.Gericht("g2", heute.plusDays(3), titel = "Pfannkuchen", zutaten = "Mehl, Eier, Milch"),
    )
    return de.gamingdoodz.familienzeit.daten.Gewohnheiten.vorschlaege(de.gamingdoodz.familienzeit.daten.Gedaechtnis(kaeufe), liste, heute, gerichte, 5)
}

/** Beispiel-Aufgaben: Ämtchen der Kinder mit Sternen, einmalige Aufgaben der Eltern. */
internal fun beispielAufgaben(): Triple<List<de.gamingdoodz.familienzeit.daten.Person>, List<de.gamingdoodz.familienzeit.daten.Aufgabe>, List<de.gamingdoodz.familienzeit.daten.Haken>> {
    val personen = Beispieldaten.erzeugen(LocalDate.now()).personen
    val heute = LocalDate.now()
    fun id(i: Int) = personen[i % personen.size].id
    val kinder = personen.drop(2).map { it.id }.ifEmpty { listOf(id(0)) }
    val aufgaben = listOf(
        de.gamingdoodz.familienzeit.daten.Aufgabe("a1", "Zimmer aufräumen", kinder, null, AufgabenTakt.TAEGLICH, 2),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a2", "Tisch decken", listOf(kinder.first()), null, AufgabenTakt.TAEGLICH, 1),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a3", "Müll rausbringen", listOf(id(1)), heute.plusDays(3), AufgabenTakt.WOECHENTLICH, 0),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a4", "Kinderarzt anrufen", listOf(id(0)), heute.minusDays(1)),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a5", "Geschenk für Oma", emptyList(), heute.plusDays(2)),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a6", "Fahrrad zur Werkstatt", listOf(id(1)), null),
        de.gamingdoodz.familienzeit.daten.Aufgabe("a7", "Blumen gießen", emptyList(), null, AufgabenTakt.WERKTAGS, 1),
    )
    val haken = listOf(
        de.gamingdoodz.familienzeit.daten.Haken("h1", "a1", kinder.last(), heute, 2),
        de.gamingdoodz.familienzeit.daten.Haken("h2", "a1", kinder.first(), heute.minusDays(1), 2),
        de.gamingdoodz.familienzeit.daten.Haken("h3", "a2", kinder.first(), heute.minusDays(1), 1),
    )
    return Triple(personen, aufgaben, haken)
}

/** Beispiel-Essensplan: diese Woche, mit Zutaten, und frühere Gerichte für die Vorschläge. */
internal fun beispielEssen(): List<de.gamingdoodz.familienzeit.daten.Gericht> {
    val mo = Aufgaben.wochenbeginn(LocalDate.now())
    fun g(id: String, tag: Long, titel: String, zutaten: String = "", m: de.gamingdoodz.familienzeit.daten.Mahlzeit = de.gamingdoodz.familienzeit.daten.Mahlzeit.ABEND) =
        de.gamingdoodz.familienzeit.daten.Gericht(id, mo.plusDays(tag), m, titel, zutaten)
    return listOf(
        g("1", 0, "Spaghetti Bolognese", "Spaghetti, 500 g Hackfleisch, passierte Tomaten, Zwiebel"),
        g("2", 1, "Pfannkuchen", "Mehl, Eier, Milch, Apfelmus"),
        g("3", 2, "Gemüsesuppe", "Kartoffeln, Karotten, Lauch"),
        g("4", 2, "Brotzeit", m = de.gamingdoodz.familienzeit.daten.Mahlzeit.MITTAG),
        g("5", 4, "Pizza", "Pizzateig, Mozzarella, Salami"),
        g("6", 5, "Grillen bei Oma"),
        g("7", -7, "Fischstäbchen", "Fischstäbchen, Kartoffeln, Spinat"),
        g("8", -14, "Spaghetti Bolognese", "Spaghetti, Hackfleisch"),
        g("9", -6, "Chili con Carne", "Hackfleisch, Bohnen, Mais"),
    )
}

/** Beispiel-Infos einer Familie. */
internal fun beispielInfos(): List<de.gamingdoodz.familienzeit.daten.Info> = listOf(
    de.gamingdoodz.familienzeit.daten.Info("1", "Kinderarzt Dr. Sommer", "0221 123456", "Mo–Fr 8–12 Uhr, Di und Do auch 15–18 Uhr\nHauptstraße 3", oben = true),
    de.gamingdoodz.familienzeit.daten.Info("2", "Kita Sonnenschein", "0221 987654", "Gruppe Marienkäfer, Abholen bis 16:30"),
    de.gamingdoodz.familienzeit.daten.Info("3", "WLAN", notiz = "Netz: Zuhause\nPasswort: Sonnenblume42"),
    de.gamingdoodz.familienzeit.daten.Info("4", "Babysitter Jana", "0170 1234567"),
    de.gamingdoodz.familienzeit.daten.Info("5", "TÜV Familienauto", "0221 555666", frist = de.gamingdoodz.familienzeit.daten.Frist(LocalDate.now().plusDays(40), 42, 24)),
    de.gamingdoodz.familienzeit.daten.Info("6", "Handyvertrag kündigen", frist = de.gamingdoodz.familienzeit.daten.Frist(LocalDate.now().plusDays(5))),
    de.gamingdoodz.familienzeit.daten.Info("7", "Reisepass Mia", notiz = "Foto vorher machen lassen", frist = de.gamingdoodz.familienzeit.daten.Frist(LocalDate.now().plusDays(300), 90)),
)
