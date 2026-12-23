package de.gamingdoodz.familienzeit.ui.versteck

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.gamingdoodz.familienzeit.daten.NormalText
import java.time.LocalDate

/** Was kurz über den Bildschirm zieht. */
enum class Spass(val dauer: Int) {
    KONFETTI(4500),
    SCHNEE(7000),
    BLUETEN(6500),
    SEIFENBLASEN(6500),
    LAUB(6500),
    BALLONS(6000),
    FEUERWERK(5500),
    HERZEN(5000),
    STERNSCHNUPPEN(3500),
}

/**
 * Versteckte Überraschungen zum Entdecken (Kevs Wunsch, 23.12.). Regeln ohne Oberfläche:
 * wann es losgeht und was kommt. Gezeigt wird es in [VersteckSchicht], ganz oben über der App.
 */
object Versteck {
    /** Läuft gerade; die Nummer sorgt dafür, dass dieselbe Überraschung neu beginnen kann. */
    data class Lauf(val spass: Spass, val nr: Int)

    var lauf by mutableStateOf<Lauf?>(null)
        private set

    fun zeigen(spass: Spass) {
        lauf = Lauf(spass, (lauf?.nr ?: 0) + 1)
    }

    /** Nur beenden, wenn inzwischen nichts Neues begonnen hat. */
    fun vorbei(fertig: Lauf) {
        if (lauf == fertig) lauf = null
    }

    private val woerter: Map<String, Spass> = buildMap {
        fun zu(spass: Spass, vararg w: String) = w.forEach { put(NormalText(it).normal, spass) }
        zu(Spass.KONFETTI, "Konfetti", "Party", "Karneval", "Fasching")
        zu(Spass.SCHNEE, "Schnee", "Weihnachten", "Nikolaus")
        zu(Spass.FEUERWERK, "Feuerwerk", "Silvester")
        zu(Spass.BALLONS, "Luftballon", "Luftballons")
        zu(Spass.HERZEN, "Liebe", "Ich liebe dich")
        zu(Spass.STERNSCHNUPPEN, "Sternschnuppe", "Sternschnuppen")
        zu(Spass.SEIFENBLASEN, "Seifenblasen")
    }

    /** Überraschung zu einem Suchwort, nur wenn es ganz dasteht. */
    fun zumWort(frage: String): Spass? = woerter[NormalText(frage.trim()).normal]

    /** Passend zum Tag: Geburtstag in der Familie, Jahreswechsel, sonst die Jahreszeit. */
    fun zumTag(heute: LocalDate, geburtstag: Boolean): Spass = when {
        geburtstag -> Spass.BALLONS
        heute.dayOfYear == 1 || (heute.monthValue == 12 && heute.dayOfMonth == 31) -> Spass.FEUERWERK
        heute.monthValue in 3..5 -> Spass.BLUETEN
        heute.monthValue in 6..8 -> Spass.SEIFENBLASEN
        heute.monthValue in 9..11 -> Spass.LAUB
        else -> Spass.SCHNEE
    }
}

/** Zählt schnelle Tipps hintereinander. Nach einer Pause von mehr als [pause] ms geht es von vorn los. */
class Tippzaehler(private val anzahl: Int, private val pause: Long = 700) {
    private var bisher = 0
    private var zuletzt = 0L

    /** true, sobald die [anzahl] erreicht ist (danach wieder von vorn). */
    fun tipp(jetzt: Long): Boolean {
        bisher = if (bisher > 0 && jetzt - zuletzt <= pause) bisher + 1 else 1
        zuletzt = jetzt
        if (bisher < anzahl) return false
        bisher = 0
        return true
    }

    fun vergessen() {
        bisher = 0
    }
}
