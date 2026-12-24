package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.runtime.saveable.Saver
import org.json.JSONObject
import java.time.LocalDate

/**
 * Was das Formular tun soll.
 * - [id] null: neuer Termin am [tag], auf Wunsch schon ausgefüllt aus einem gesprochenen [satz]
 *   oder aus der Vorlage [vorlageId]. [geburtstag]: ganztägig und jährlich, im Titel steht nur der Name.
 * - sonst: Termin bearbeiten; bei Serien ist [tag] das angetippte Vorkommen und
 *   [nurDieses] entscheidet, ob nur dieses oder dieses und alle folgenden geändert werden.
 */
data class Auftrag(
    val id: String?,
    val tag: LocalDate,
    val nurDieses: Boolean = false,
    val satz: String? = null,
    val vorlageId: String? = null,
    val geburtstag: Boolean = false,
) {
    companion object {
        val Saver = Saver<Auftrag?, String>(
            save = { a ->
                a?.let {
                    JSONObject().put("id", it.id.orEmpty()).put("tag", it.tag.toString()).put("nur", it.nurDieses)
                        .put("satz", it.satz.orEmpty()).put("vorlage", it.vorlageId.orEmpty())
                        .put("geburtstag", it.geburtstag).toString()
                } ?: ""
            },
            restore = { s ->
                runCatching {
                    val j = JSONObject(s)
                    Auftrag(
                        j.optString("id").ifBlank { null },
                        LocalDate.parse(j.getString("tag")),
                        j.optBoolean("nur"),
                        j.optString("satz").ifBlank { null },
                        j.optString("vorlage").ifBlank { null },
                        j.optBoolean("geburtstag"),
                    )
                }.getOrNull()
            },
        )
    }
}

/** Kurze Rückmeldung unten im Kalender, auf Wunsch mit "Rückgängig". */
class Meldung(val text: String, val rueckgaengig: (suspend () -> Unit)? = null)
