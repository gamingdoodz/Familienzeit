package de.gamingdoodz.familienzeit.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Alle Bildschirme der App. */
enum class Ziel { KALENDER, TERMIN, FAMILIE, EINLADEN, EINSTELLUNGEN, WILLKOMMEN, PERSON, PAPIERKORB, VORLAGEN, VORLAGE, DATEN, IMPORT, UMZUG, KINDER, GOOGLE, SUCHE, WAND, FOTO, INFOS, PINNWAND, GRUSS, EINLADUNGSKARTE, MUELL, HILFE, SICHERHEIT, GEBURTSTAGE, KARTEN, FREIE_ZEIT, DRUCKEN, AUSWAHL, WER_KOMMT, ANPASSEN }

/** Einfacher Verlauf: vor mit [geheZu], zurück mit [zurueck]. */
class Navigator(start: List<Ziel>) {
    private val stapel = mutableStateListOf<Ziel>().apply { addAll(start) }

    /** Für die Animation: true beim Öffnen, false beim Zurückgehen. */
    var vorwaerts by mutableStateOf(true)
        private set

    val aktuell: Ziel get() = stapel.last()
    val kannZurueck: Boolean get() = stapel.size > 1

    fun geheZu(ziel: Ziel) {
        if (ziel == aktuell) return
        vorwaerts = true
        stapel.add(ziel)
    }

    fun zurueck() {
        if (!kannZurueck) return
        vorwaerts = false
        stapel.removeAt(stapel.lastIndex)
    }

    companion object {
        val Saver = listSaver<Navigator, String>(
            save = { n -> n.stapel.map { it.name } },
            restore = { namen -> Navigator(namen.mapNotNull { n -> Ziel.entries.firstOrNull { it.name == n } }.ifEmpty { listOf(Ziel.KALENDER) }) },
        )
    }
}

@Composable
fun rememberNavigator(start: List<Ziel> = listOf(Ziel.KALENDER)): Navigator =
    rememberSaveable(saver = Navigator.Saver) { Navigator(start) }
