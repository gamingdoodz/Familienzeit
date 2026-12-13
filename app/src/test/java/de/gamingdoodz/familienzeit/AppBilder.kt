package de.gamingdoodz.familienzeit

import android.Manifest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isSelectable
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.personen.PersonBildschirm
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertTrue
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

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
        reiter("Monat").tippen(); warten()
        foto("9_grosse_schrift_monat")
    }

    /** Alles Antippbare hat einen Namen für den Bildschirmleser und ist mindestens 48 dp groß. */
    @Test fun bedienbar() {
        starten(dunkel = false)
        listOf("Woche", "Tag", "Monat", "Liste").forEach { ansicht ->
            reiter(ansicht).tippen(); warten()
            pruefeBedienbar(ansicht)
        }
        // Termine werden als ganzer Satz vorgelesen.
        compose.onAllNodes(hasContentDescription("Oma kommt", substring = true) and hasClickAction()).onFirst()
            .assertExists()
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

        reiter("Tag").tippen(); warten()
        foto("2_tag_$modus")

        reiter("Monat").tippen(); warten()
        foto("3_monat_$modus")

        reiter("Liste").tippen(); warten()
        foto("4_liste_$modus")

        // Termin-Details liegen in einem eigenen Fenster, deshalb zuletzt.
        compose.onAllNodes(hasContentDescription("Oma kommt", substring = true) and hasClickAction()).onFirst().tippen(); warten(1500)
        foto("5_termin_$modus")
    }

    private fun neuerTermin(dunkel: Boolean) {
        starten(dunkel)
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Schwimmkurs")
        compose.onAllNodes(hasText("Lena") and hasClickAction()).onFirst().tippen()
        compose.onAllNodes(hasText("Wöchentlich") and hasClickAction()).onFirst().tippen(); warten()
        foto("10_neuer_termin_${modus(dunkel)}")
    }

    private fun einstellungen(dunkel: Boolean) {
        starten(dunkel)
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        foto("6_einstellungen_${modus(dunkel)}")
    }

    private fun willkommen(dunkel: Boolean) {
        starten(dunkel, willkommenErledigt = false)
        foto("0_willkommen_${modus(dunkel)}")
    }

    private fun familie(dunkel: Boolean) {
        starten(dunkel)
        compose.onNodeWithContentDescription("Familie").tippen(); warten()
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
