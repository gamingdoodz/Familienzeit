package de.gamingdoodz.familienzeit.ui.personen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Symbole zur Auswahl, nach Gruppen. Bewusst bunt und für Kinder gut zu erkennen. */
val SymbolGruppen: List<Pair<String, List<String>>> = listOf(
    "Menschen" to listOf("👶", "👧", "👦", "🧒", "👩", "👨", "🧑", "👵", "👴", "👱‍♀️", "👱", "🧔", "👩‍🦰", "👨‍🦱", "👸", "🤴"),
    "Tiere" to listOf("🐶", "🐱", "🦊", "🐻", "🐼", "🐨", "🦁", "🐯", "🐸", "🐵", "🦄", "🐰", "🐢", "🐬", "🦋", "🐞"),
    "Lieblingsdinge" to listOf("⭐", "🌈", "🌻", "🍓", "⚽", "🎨", "🎵", "🚀", "🚂", "🏰", "🎈", "🧸", "🦖", "🌙", "☀️", "❤️"),
)

private val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
val datumGeburtstag: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)

/** Kurzer Text zum nächsten Geburtstag, z. B. „Wird 7 in 5 Tagen“. Null ohne Geburtstag. */
fun geburtstagText(person: Person, heute: LocalDate, kurz: Boolean = false): String? {
    val naechster = person.naechsterGeburtstag(heute) ?: return null
    val alter = person.alterAm(naechster) ?: return null
    val tage = ChronoUnit.DAYS.between(heute, naechster)
    return when {
        tage == 0L -> "Hat heute Geburtstag 🎉"
        tage == 1L -> "Wird morgen $alter 🎂"
        tage <= 30 -> "Wird $alter in $tage Tagen"
        kurz -> "Geburtstag am ${tagMonat.format(naechster)}"
        else -> "Wird $alter am ${tagMonat.format(naechster)}"
    }
}

object PersonenSymbole {
    val Kamera by lazy {
        symbol("M12,15.2a3.2,3.2 0,1 0,0 -6.4a3.2,3.2 0,1 0,0 6.4zM9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z")
    }
    val Galerie by lazy {
        symbol("M22,16V4c0,-1.1 -0.9,-2 -2,-2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2zM11,12l2.03,2.71L16,11l4,5H8l3,-4zM2,6v14c0,1.1 0.9,2 2,2h14v-2H4V6H2z")
    }
    val Torte by lazy {
        symbol("M12,6c1.11,0 2,-0.9 2,-2 0,-0.38 -0.1,-0.73 -0.29,-1.03L12,0l-1.71,2.97C10.1,3.27 10,3.62 10,4c0,1.1 0.9,2 2,2zM18,9h-5V7h-2v2H6c-1.66,0 -3,1.34 -3,3v1.54c0,1.08 0.88,1.96 1.96,1.96 0.52,0 1.02,-0.2 1.38,-0.57l2.14,-2.13 2.13,2.13c0.74,0.74 2.03,0.74 2.77,0l2.14,-2.13 2.13,2.13c0.37,0.37 0.86,0.57 1.38,0.57 1.08,0 1.96,-0.88 1.96,-1.96V12C21,10.34 19.66,9 18,9zM16.77,16.53l-1.07,-1.07 -1.08,1.07c-1.3,1.3 -3.58,1.31 -4.89,0l-1.07,-1.07 -1.09,1.07C6.75,17.64 5.88,18 4.96,18 4.23,18 3.56,17.77 3,17.39V21c0,0.55 0.45,1 1,1h16c0.55,0 1,-0.45 1,-1v-3.61c-0.56,0.38 -1.23,0.61 -1.96,0.61 -0.92,0 -1.79,-0.36 -2.27,-1.47z")
    }
    val Handy by lazy {
        symbol("M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z")
    }
    val Kind by lazy {
        symbol("M14.5,10.5c0.83,0 1.5,-0.67 1.5,-1.5S15.33,7.5 14.5,7.5 13,8.17 13,9s0.67,1.5 1.5,1.5zM9.5,10.5c0.83,0 1.5,-0.67 1.5,-1.5S10.33,7.5 9.5,7.5 8,8.17 8,9s0.67,1.5 1.5,1.5zM12,17.5c2.33,0 4.31,-1.46 5.11,-3.5H6.89c0.8,2.04 2.78,3.5 5.11,3.5zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z")
    }
}

private fun symbol(pfad: String): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = addPathNodes(pfad), fill = SolidColor(Color.Black)).build()
