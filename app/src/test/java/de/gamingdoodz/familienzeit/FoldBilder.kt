package de.gamingdoodz.familienzeit

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.familie.FamilieBildschirm
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Aufgeklapptes, fast quadratisches Foldable (851 x 882 dp): alle Bilder aus [HandyBilder] und [QuerBilder] noch einmal.
 * Listen, Einstellungen und Formulare stehen in zwei Spalten. Dateien beginnen mit „fold_“.
 */
@Config(sdk = [36], qualifiers = "de-rDE-w851dp-h882dp-xhdpi")
class FoldBilder : QuerBilder() {
    override val schriftFaktor = 1.15f

    override val leisten: Pair<Int, Int>? = 40 to 0

    override fun datei(name: String) = "fold_" + name.removePrefix("h_")

    @Test fun einstellungsSeiten() {
        starten()
        compose.onNodeWithContentDescription("Einstellungen").tippen(); warten()
        listOf("Kalender", "Erinnerungen", "Aussehen", "Kinder und Wand", "Konto und Geräte").forEachIndexed { i, s ->
            compose.onAllNodes(hasText(s) and hasClickAction()).onFirst().tippen(); warten()
            foto("h_40_einstellung_$i")
            compose.onNodeWithContentDescription("Zurück").tippen(); warten()
        }
    }

    @Test fun familieMitPersonen() {
        val konto = Konto(compose.activity).apply { willkommenFertig() }
        val kalender = Kalender(compose.activity, konto, CoroutineScope(Dispatchers.Main))
        for (i in 0 until 50) {
            if (kalender.geladen && kalender.daten.personen.isNotEmpty()) break
            Thread.sleep(100); warten(100)
        }
        // Erst nach dem Laden: Beispielpersonen in einer angelegten Familie
        fun setzen(name: String, wert: String) =
            Konto::class.java.getDeclaredMethod("set$name", String::class.java).apply { isAccessible = true }.invoke(konto, wert)
        setzen("FamilieId", "bild")
        setzen("FamilienName", "Familie Sommer")
        compose.setContent {
            FamilienZeitTheme(dunkel = false) {
                FamilieBildschirm(konto, kalender, onZurueck = {}, onWillkommen = {}, onEinladen = {}, onPerson = {}, onInfos = {})
            }
        }
        warten(1500)
        foto("h_41_familie")
    }
}
