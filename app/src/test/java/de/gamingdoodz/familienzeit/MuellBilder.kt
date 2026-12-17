package de.gamingdoodz.familienzeit

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.gamingdoodz.familienzeit.daten.Abfuhr
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Muelleinrichtung
import de.gamingdoodz.familienzeit.daten.Muellorte
import de.gamingdoodz.familienzeit.daten.Muellquelle
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.kalender.TerminZeile
import de.gamingdoodz.familienzeit.ui.muell.Auswahl
import de.gamingdoodz.familienzeit.ui.muell.Kopf
import de.gamingdoodz.familienzeit.ui.muell.OrtSchritt
import de.gamingdoodz.familienzeit.ui.muell.Uebersicht
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Bilder Müllkalender: Ort suchen, Tonnen wählen, Übersicht, Woche mit Tonnen (m*.png). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-rDE-w384dp-h832dp-450dpi")
class MuellBilder {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val heute = LocalDate.now()
    private val quelle = Muellquelle("awido", "lra-regensburg", betriebName = "Landratsamt Regensburg", ort = "Zeitlarn", ortSchluessel = "o", strasse = "Laub", strasseSchluessel = "s")
    private val abfuhren = listOf(
        Abfuhr(heute.plusDays(1), "Papiertonne"), Abfuhr(heute.plusDays(1), "Papiercontainer"),
        Abfuhr(heute.plusDays(5), "Restmüll"), Abfuhr(heute.plusDays(5), "Restmüllcontainer"),
        Abfuhr(heute.plusDays(12), "Gelbe Tonne"), Abfuhr(heute.plusDays(12), "Gelber Container"),
        Abfuhr(heute.plusDays(19), "Restmüll"), Abfuhr(heute.plusDays(22), "Papiertonne"),
        Abfuhr(heute.plusDays(30), "Sperrmüll-Sammlung"), Abfuhr(heute.plusDays(40), "Umweltmobil"),
    )

    private fun seite(dunkel: Boolean, inhalt: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            FamilienZeitTheme(dunkel = dunkel) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { inhalt() }
                }
            }
        }
    }

    @Test fun ortSuchen() {
        val datei = listOf("../server/daten/abfall-orte.json", "server/daten/abfall-orte.json").map { File(it) }.firstOrNull { it.exists() }
        val orte = datei?.let { Muellorte.lesen(it.readText()) } ?: Muellorte.LEER
        seite(false) {
            Kopf()
            OrtSchritt("Zeitl", {}, orte.suchen("Zeitl"), laedt = false, onOrt = {}, onLink = {}, onFoto = {})
        }
        warten(1500)
        foto("m1_ort_hell")
    }

    @Test fun tonnenHell() = tonnen(false)

    @Test fun tonnenDunkel() = tonnen(true)

    private fun tonnen(dunkel: Boolean) {
        val arten = Muell.arten(abfuhren, heute)
        seite(dunkel) {
            Auswahl(quelle, arten, Muell.vorauswahl(arten.map { it.first }), { _, _ -> }, 18 * 60, {}, laedt = false, anzahl = 5, onEintragen = {})
        }
        warten(1500)
        foto("m2_tonnen_${if (dunkel) "dunkel" else "hell"}")
    }

    @Test fun uebersicht() {
        val e = Muelleinrichtung(quelle, setOf("Restmüll", "Papiertonne", "Gelbe Tonne"), zuletzt = System.currentTimeMillis(), bis = heute.plusDays(370))
        val termine = Muell.termine("fam", e, abfuhren, heute)
        seite(false) {
            Uebersicht(e, termine, laeuft = false, fehler = null, onAuffrischen = {}, onTonnen = {}, onNeu = {}, onEntfernen = {})
        }
        warten(1500)
        foto("m3_uebersicht_hell")
    }

    @Test fun wocheHell() = woche(false)

    @Test fun wocheDunkel() = woche(true)

    /** So sehen die Abholungen zwischen anderen Terminen aus. */
    private fun woche(dunkel: Boolean) {
        val e = Muelleinrichtung(quelle, setOf("Restmüll", "Papiertonne", "Gelbe Tonne", "Biotonne"))
        val mehr = abfuhren + Abfuhr(heute.plusDays(5), "Biotonne")
        val muell = Muell.termine("fam", e, mehr, heute)
        val lena = Person("lena", "Lena", 0)
        val turnen = Termin("abcdefghijklmno", "Turnen", heute.plusDays(5), von = LocalTime.of(15, 0), personen = listOf("lena"))
        val daten = Kalenderdaten(listOf(lena), muell + turnen)
        seite(dunkel) {
            listOf(heute.plusDays(1), heute.plusDays(5), heute.plusDays(12)).forEach { tag ->
                Text(tag.toString(), style = MaterialTheme.typography.titleMedium)
                daten.am(tag).sortedBy { it.von }.forEach { t -> TerminZeile(t, tag, daten, vorbei = false) {} }
            }
        }
        warten(1500)
        foto("m4_woche_${if (dunkel) "dunkel" else "hell"}")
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
