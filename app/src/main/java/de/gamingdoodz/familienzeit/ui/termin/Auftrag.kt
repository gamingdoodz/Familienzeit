package de.gamingdoodz.familienzeit.ui.termin

import androidx.compose.runtime.saveable.Saver
import de.gamingdoodz.familienzeit.daten.FreieZeit
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/**
 * Was das Formular tun soll.
 * - [id] null: neuer Termin am [tag], auf Wunsch schon ausgefüllt aus einem gesprochenen [satz]
 *   oder aus der Vorlage [vorlageId]. [geburtstag]: ganztägig und jährlich, im Titel steht nur der Name.
 *   [freiraum]: Uhrzeit und Personen aus der gemeinsamen freien Zeit.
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
    val freiraum: Freiraum? = null,
) {
    companion object {
        val Saver = Saver<Auftrag?, String>(
            save = { a ->
                a?.let {
                    JSONObject().put("id", it.id.orEmpty()).put("tag", it.tag.toString()).put("nur", it.nurDieses)
                        .put("satz", it.satz.orEmpty()).put("vorlage", it.vorlageId.orEmpty())
                        .put("geburtstag", it.geburtstag)
                        .apply {
                            it.freiraum?.let { f ->
                                put("von", f.fenster.von.toString()).put("bis", f.fenster.bis.toString())
                                    .put("dauer", f.dauer.name).put("wer", JSONArray(f.wer))
                            }
                        }.toString()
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
                        if (j.has("dauer")) {
                            Freiraum(
                                FreieZeit.Fenster(LocalTime.parse(j.getString("von")), LocalTime.parse(j.getString("bis"))),
                                FreieZeit.Dauer.valueOf(j.getString("dauer")),
                                j.getJSONArray("wer").let { a -> List(a.length()) { a.getString(it) } },
                            )
                        } else {
                            null
                        },
                    )
                }.getOrNull()
            },
        )
    }
}

/** Gemeinsame freie Zeit, in die ein neuer Termin soll (Seite „Freie Zeit“). */
data class Freiraum(val fenster: FreieZeit.Fenster, val dauer: FreieZeit.Dauer, val wer: List<String>)

/** Kurze Rückmeldung unten im Kalender, auf Wunsch mit "Rückgängig". */
class Meldung(val text: String, val rueckgaengig: (suspend () -> Unit)? = null)
