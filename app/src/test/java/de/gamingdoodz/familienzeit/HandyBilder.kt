package de.gamingdoodz.familienzeit

import java.time.LocalDate
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.einkauf.EinkaufInhalt
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabenInhalt
import de.gamingdoodz.familienzeit.ui.essen.EssenInhalt
import de.gamingdoodz.familienzeit.ui.infos.InfosInhalt
import de.gamingdoodz.familienzeit.ui.listen.Liste
import de.gamingdoodz.familienzeit.ui.listen.Hauptrahmen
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

    @Test fun termin() {
        starten()
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten()
        foto("h_6_neuer_termin")
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Jährlich")); warten()
        foto("h_6_neuer_termin_2")
    }

    @Test fun einstellungen() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        foto("h_7_einstellungen")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("nacht"); warten()
        foto("h_22_einstellungen_suche")
        compose.onNodeWithContentDescription("Suche leeren").tippen(); warten()
        compose.onAllNodes(hasText("Andere Kalender") and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("h_8_google")
    }

    @Test fun funktionen() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        compose.onAllNodes(hasText("Funktionen") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_15_funktionen")
    }

    @Test fun neueEinstellungen() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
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
        compose.onAllNodes(hasText("Kinderschutz") and hasClickAction()).onFirst().apply { performScrollTo() }; warten()
        foto("h_18_kinderschutz")
        compose.onAllNodes(hasText("Kinderschutz") and hasClickAction()).onFirst().tippen(); warten()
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
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        compose.onAllNodes(hasText("Familie") and hasClickAction()).onFirst().tippen(); warten()
        foto("h_9_familie")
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
        foto("h_23_neue_person")
    }

    @Test fun einkauf() {
        val (personen, liste) = beispielEinkauf()
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                EinkaufInhalt(liste, personen, darfSchreiben = true, onZurueck = {}, onEintragen = {}, onAbhaken = { _, _ -> }, onAendern = {}, onLoeschen = {}, onAufraeumen = {}, vorschlaege = beispielVorschlaege(liste))
            }
        }
        warten(1500)
        foto("h_10_einkauf")
    }

    @Test fun aufgaben() {
        val (personen, aufgaben, haken) = beispielAufgaben()
        val heute = LocalDate.now()
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Hauptrahmen(bereich = Liste.AUFGABEN, onBereich = {}, zahl = { if (it == Liste.EINKAUF) 9 else 3 }) {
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
                Hauptrahmen(bereich = Liste.ESSEN, onBereich = {}, zahl = { if (it == Liste.EINKAUF) 9 else if (it == Liste.AUFGABEN) 3 else 0 }) {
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
    }

    protected fun starten(willkommenFertig: Boolean = true) {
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
        captureScreenRoboImage("build/bilder/${datei(name)}.png")
    }
}
