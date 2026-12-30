package de.gamingdoodz.familienzeit

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Beispieldaten
import de.gamingdoodz.familienzeit.daten.Bundesland
import de.gamingdoodz.familienzeit.daten.Ferientabelle
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.ui.kinder.KinderInhalt
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlagenInhalt
import de.gamingdoodz.familienzeit.ui.wand.WandArt
import de.gamingdoodz.familienzeit.ui.wand.WandInhalt
import org.junit.Test
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

/**
 * Handy quer (Kevs Galaxy S25 Ultra gedreht: 891 x 411 dp, Schrift 130 %).
 * Alle Bilder aus [HandyBilder] noch einmal quer, dazu die Bildschirme, die dort fehlen.
 * Hier darf nichts abgeschnitten sein oder sich überlappen. Dateien beginnen mit „q_“.
 */
@Config(sdk = [36], qualifiers = "de-rDE-w891dp-h411dp-land-420dpi")
open class QuerBilder : HandyBilder() {
    override val schriftFaktor = 1.3f

    /** Statusleiste 24 dp oben, Drei-Tasten-Navigation 48 dp rechts (wie bei Kev). */
    override val leisten: Pair<Int, Int>? = 24 to 48

    override fun datei(name: String) = "q_" + name.removePrefix("h_")

    /** Termin antippen: Details (Blatt oder Spalte). */
    @Test fun terminDetails() {
        starten()
        compose.onNode(hasText("Agenda") and androidx.compose.ui.test.isSelectable()).tippen(); warten()
        val breite = compose.activity.window.decorView.width
        val alle = compose.onAllNodes(hasClickAction() and hasContentDescription(" Uhr", substring = true))
        val nr = alle.fetchSemanticsNodes().indexOfFirst { n ->
            val b = n.boundsInWindow
            b.left >= 0 && b.right <= breite && b.top >= 0
        }
        if (nr >= 0) alle[nr].tippen()
        warten(1500)
        foto("h_30_termin_details")
    }

    @Test fun suche() {
        starten()
        compose.onNodeWithContentDescription("Suchen").tippen(); warten()
        foto("h_31_suche")
    }

    @Test fun willkommen() {
        starten(willkommenFertig = false)
        foto("h_32_willkommen")
    }

    @Test fun kinderUndWand() {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        val ferien = Ferientabelle.lesen(java.io.File("../server/daten/ferien.json").readText()).von(Bundesland.NW)
        val daten = bsp.mit(BesondereTage(Bundesland.NW, feiertage = true, ferien = ferien))
        val (_, aufgaben, haken) = beispielAufgaben()
        var wand by mutableStateOf(false)
        var art by mutableStateOf(WandArt.FAMILIE)
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                val kinder = @androidx.compose.runtime.Composable { kopf: Boolean ->
                    KinderInhalt(
                        daten = daten, heute = LocalDate.now(), jetzt = LocalTime.of(10, 0), personId = "", onPerson = {},
                        geburtstage = true, onZurueck = {}, aufgaben = aufgaben, haken = haken, kopfzeile = kopf,
                    )
                }
                if (!wand) {
                    kinder(true)
                } else {
                    WandInhalt(
                        daten = daten, aufgaben = aufgaben, haken = haken, essen = beispielEssen(), infos = beispielInfos(), zettel = beispielZettel(daten.personen),
                        jetzt = LocalDate.now().atTime(10, 0), onZurueck = {}, onAbhaken = { _, _ -> },
                        art = art, onArt = { art = it }, kinder = { kinder(false) },
                    )
                }
            }
        }
        warten(1500)
        foto("h_33_kinder")
        wand = true
        warten(1500)
        foto("h_34_wand")
    }

    @Test fun vorlagen() {
        val bsp = Beispieldaten.erzeugen(LocalDate.now())
        val daten = Kalenderdaten(bsp.personen, bsp.termine, vorlagen = Beispieldaten.vorlagen().take(4))
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    VorlagenInhalt(daten, darfSchreiben = true, onZurueck = {}, onBearbeiten = {}, onUebernehmen = {})
                }
            }
        }
        warten(1500)
        foto("h_35_vorlagen")
    }

    @Test fun listenInDerApp() {
        starten()
        listOf("Einkauf" to "h_36_app_einkauf", "Aufgaben" to "h_37_app_aufgaben", "Essen" to "h_38_app_essen").forEach { (n, d) ->
            compose.onAllNodes(hasContentDescription(n, substring = true) and hasClickAction()).onFirst().tippen(); warten()
            foto(d)
        }
        compose.onAllNodes(hasText("Kalender") and hasClickAction()).onFirst().tippen(); warten()
        compose.onNodeWithContentDescription("Neuer Termin").tippen(); warten()
        foto("h_39_app_neuer_termin")
    }
}

/** Kevs S25 Ultra quer: 832 x 384 dp, Schrift 130 %, Leisten oben und rechts. Dateien beginnen mit „k_“. */
@Config(sdk = [36], qualifiers = "de-rDE-w832dp-h384dp-land-450dpi")
class QuerKleinBilder : QuerBilder() {
    override val schriftFaktor = 1.3f

    override fun datei(name: String) = "k_" + name.removePrefix("h_")
}
