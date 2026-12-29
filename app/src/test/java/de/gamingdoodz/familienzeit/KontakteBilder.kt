package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Kontakte
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Stammbaum
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Uebernahme
import de.gamingdoodz.familienzeit.daten.Wiederholung
import de.gamingdoodz.familienzeit.ui.daten.ImportInhalt
import de.gamingdoodz.familienzeit.ui.daten.ImportQuelle
import de.gamingdoodz.familienzeit.ui.daten.ImportSchritt
import de.gamingdoodz.familienzeit.ui.daten.StammbaumStand
import de.gamingdoodz.familienzeit.ui.kalender.GeburtstagsBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/** Geburtstage aus den Kontakten: beide Anleitungen, Auswahl, Vorschau (Namen erfunden). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class KontakteBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun karte(name: String, tag: String?) = "BEGIN:VCARD\nVERSION:3.0\nFN:$name\n${tag?.let { "BDAY:$it\n" }.orEmpty()}END:VCARD\n"
    private val datei = karte("Nora Berger", "1992-03-05") + karte("Oma Helga", "--11-28") + karte("Mia", "2019-01-10") + karte("Paul Berger", "1961-02-02") +
        karte("Alexandra Freifrau von Hohenstein", "1978-06-09") + karte("Tim Sommer", "2001-04-30") + karte("Lotte Winter", "--12-12") + karte("Praxis Süd", null)
    private val daten = Kalenderdaten(
        listOf(Person("p", "Mia", 2, geburtstag = LocalDate.of(2019, 1, 10))),
        listOf(
            Termin("a", "Geburtstag Paul Berger", LocalDate.of(2024, 2, 2), wiederholung = Wiederholung.JAEHRLICH),
            Termin("b", "Geburtstag Lotte", LocalDate.of(2024, 12, 12), wiederholung = Wiederholung.JAEHRLICH),
            Termin("c", "Geburtstag Tim Sommer", LocalDate.of(2001, 4, 30), wiederholung = Wiederholung.JAEHRLICH),
        ),
    )

    @Test fun hell() = alle(false, 1f)

    @Test fun dunkel() = alle(true, 1f)

    @Test fun grosseSchrift() = alle(false, 1.6f)

    private fun alle(dunkel: Boolean, schrift: Float) {
        val m = if (schrift > 1f) "grosse_schrift" else if (dunkel) "dunkel" else "hell"
        val gelesen = Kontakte.lesen(datei.byteInputStream())!!
        val stand = StammbaumStand(Stammbaum.eintraege(gelesen, daten), gelesen.unvollstaendig, ausKontakten = true)
        val menschen = stand.eintraege.indices.filter { stand.eintraege[it].vorgewaehlt }.toSet()
        var schritt by mutableStateOf<@Composable () -> Unit>({})
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, schrift)) { FamilienZeitTheme(dunkel = dunkel) { schritt() } }
        }
        fun zeige(s: ImportSchritt, name: String, ergebnis: Uebernahme.Ergebnis? = null, auswahl: Boolean = false) {
            schritt = { Seite(s, stand.takeIf { s != ImportSchritt.ANLEITUNG }, menschen, ergebnis, auswahl) }
            foto("${name}_$m")
        }
        zeige(ImportSchritt.ANLEITUNG, "ko_1_auswahl_von_android", auswahl = true)
        compose.onNodeWithText("Kontakte auswählen").assertIsDisplayed()
        zeige(ImportSchritt.ANLEITUNG, "ko_2_teilen")
        compose.onNodeWithText("Kontakte öffnen").assertIsDisplayed()
        zeige(ImportSchritt.STAMMBAUM, "ko_3_auswahl")
        zeige(ImportSchritt.VORSCHAU, "ko_4_vorschau", Uebernahme.umwandeln(Stammbaum.fremde(menschen.sorted().map { stand.eintraege[it] }), daten))
        schritt = { GeburtstagsBildschirm(daten, true, {}, {}, onStammbaum = {}, onKontakte = {}) }
        foto("ko_5_geburtstagskalender_$m")
    }

    @Composable
    private fun Seite(s: ImportSchritt, stand: StammbaumStand?, menschen: Set<Int>, ergebnis: Uebernahme.Ergebnis?, auswahl: Boolean) {
        ImportInhalt(
            schritt = s,
            quelle = ImportQuelle.Kontakte,
            fehler = "",
            quellen = emptyList(),
            gewaehlt = emptySet(),
            onWaehlen = {},
            onErlauben = {},
            onEinstellungen = {},
            onKalenderWeiter = {},
            name = "Aus den Kontakten",
            ergebnis = ergebnis,
            personen = daten.personen,
            fuer = emptyList(),
            onFuer = {},
            nurKommende = true,
            onNurKommende = {},
            ohneFamilie = false,
            darfSchreiben = true,
            laeuft = false,
            onUebernehmen = { _, _ -> },
            anzahl = 5,
            onRueckgaengig = {},
            onFertig = {},
            ergaenzt = 1,
            stammbaum = stand,
            menschen = menschen,
            auswahlGeht = auswahl,
        )
    }

    private fun foto(name: String) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1500)
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        captureScreenRoboImage("build/bilder/$name.png")
    }
}
