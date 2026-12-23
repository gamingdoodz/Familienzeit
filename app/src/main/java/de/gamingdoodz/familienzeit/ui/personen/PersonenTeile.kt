package de.gamingdoodz.familienzeit.ui.personen

import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Symbole zur Auswahl, nach Gruppen. Bewusst bunt und für Kinder gut zu erkennen. */
val SymbolGruppen: List<Pair<String, List<String>>> = listOf(
    "Figuren" to listOf("🙂", "😉", "😎", "👶", "👑", "🤖", "👻", "👽"),
    "Tiere" to listOf("🐶", "🐱", "🐰", "🐴", "🐟", "🐦", "🐮", "🦋", "🐞", "🐾"),
    "Lieblingsdinge" to listOf(
        "⭐", "❤️", "🌈", "☀️", "🌙", "⚡", "🌻", "🌸", "🍀", "🌲", "🍒", "🍦",
        "⚽", "🏀", "🎨", "🎵", "🎸", "🎮", "🚀", "🚂", "🚲", "🏰", "🎈", "🧸",
    ),
)

/** Namen der Symbole für den Bildschirmleser. */
val SymbolNamen: Map<String, String> = mapOf(
    "🙂" to "Lächeln", "😉" to "Zwinkern", "😎" to "Brille", "👶" to "Baby", "👑" to "Krone", "🤖" to "Roboter",
    "👻" to "Gespenst", "👽" to "Außerirdischer", "🐶" to "Hund", "🐱" to "Katze", "🐰" to "Hase", "🐴" to "Pferd",
    "🐟" to "Fisch", "🐦" to "Vogel", "🐮" to "Kuh", "🦋" to "Schmetterling", "🐞" to "Käfer", "🐾" to "Pfote",
    "⭐" to "Stern", "❤️" to "Herz", "🌈" to "Regenbogen", "☀️" to "Sonne", "🌙" to "Mond", "⚡" to "Blitz",
    "🌻" to "Sonnenblume", "🌸" to "Blume", "🍀" to "Kleeblatt", "🌲" to "Baum", "🍒" to "Kirschen", "🍦" to "Eis",
    "⚽" to "Fußball", "🏀" to "Basketball", "🎨" to "Malen", "🎵" to "Musik", "🎸" to "Gitarre", "🎮" to "Spielen",
    "🚀" to "Rakete", "🚂" to "Zug", "🚲" to "Fahrrad", "🏰" to "Burg", "🎈" to "Luftballon", "🧸" to "Teddy",
)

private val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
val datumGeburtstag: DateTimeFormatter = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)

/** Kurzer Text zum nächsten Geburtstag, z. B. „Wird 7 in 5 Tagen“. Null ohne Geburtstag. */
fun geburtstagText(person: Person, heute: LocalDate, kurz: Boolean = false): String? {
    val naechster = person.naechsterGeburtstag(heute) ?: return null
    val alter = person.alterAm(naechster) ?: return null
    val tage = ChronoUnit.DAYS.between(heute, naechster)
    return when {
        tage == 0L -> "Hat heute Geburtstag!"
        tage == 1L -> "Wird morgen $alter"
        tage <= 30 -> "Wird $alter in $tage Tagen"
        kurz -> "Geburtstag am ${tagMonat.format(naechster)}"
        else -> "Wird $alter am ${tagMonat.format(naechster)}"
    }
}

/** Kurznamen, alle Symbole kommen aus [Symbole]. */
object PersonenSymbole {
    val Kamera get() = Symbole.Kamera
    val Galerie get() = Symbole.Galerie
    val Torte get() = Symbole.Torte
    val Handy get() = Symbole.Handy
    val Kind get() = Symbole.Kind
    val Zusammenlegen get() = Symbole.Link
}
