package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.runtime.saveable.Saver
import java.time.LocalDate

/**
 * Was das Formular tun soll.
 * - [id] null: neuer Termin am [tag].
 * - sonst: Termin bearbeiten; bei Serien ist [tag] das angetippte Vorkommen und
 *   [nurDieses] entscheidet, ob nur dieses oder dieses und alle folgenden geändert werden.
 */
data class Auftrag(val id: String?, val tag: LocalDate, val nurDieses: Boolean = false) {
    companion object {
        val Saver = Saver<Auftrag?, String>(
            save = { a -> a?.let { "${it.id.orEmpty()}|${it.tag}|${it.nurDieses}" } ?: "" },
            restore = { s ->
                s.split('|').takeIf { it.size == 3 }?.let {
                    Auftrag(it[0].ifBlank { null }, LocalDate.parse(it[1]), it[2].toBoolean())
                }
            },
        )
    }
}

/** Kurze Rückmeldung unten im Kalender, auf Wunsch mit "Rückgängig". */
class Meldung(val text: String, val rueckgaengig: (suspend () -> Unit)? = null)
