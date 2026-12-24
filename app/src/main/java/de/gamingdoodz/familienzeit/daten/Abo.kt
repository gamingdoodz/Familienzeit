package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.konto.Konto
import org.json.JSONObject
import java.time.Instant

/**
 * Abo-Link (ICS-Feed) vom Server: andere Kalender-Apps (Outlook, Apple, Thunderbird, Google im Web …)
 * abonnieren damit die Familientermine und holen sich Änderungen selbst. Jeder Link hat ein eigenes
 * Geheimnis; ein neuer Link macht den alten ungültig. Ein Link gehört zu einem Konto und gilt nur,
 * solange es in der Familie ist.
 */
object Abo {
    /** Ein Abo: [person] leer = ganze Familie, [abgerufen] = wann zuletzt ein Kalender den Link geholt hat (auf die Stunde genau). */
    data class Link(val person: String, val url: String, val abgerufen: Instant? = null)

    /** Meine Abo-Links. */
    suspend fun laden(konto: Konto): List<Link> {
        val j = konto.anfrage("GET", "/api/familienzeit/abo")
        val liste = j.optJSONArray("abos") ?: return emptyList()
        return (0 until liste.length()).map { i ->
            val o = liste.getJSONObject(i)
            Link(o.optString("person"), o.getString("url"), Umwandlung.zeit(o.optString("abgerufen")))
        }
    }

    /** Link holen oder anlegen; mit [neu] bekommt er ein neues Geheimnis (der alte Link gilt dann nicht mehr). */
    suspend fun holen(konto: Konto, person: String, neu: Boolean = false): Link {
        val j = konto.anfrage(
            "POST",
            "/api/familienzeit/abo",
            JSONObject().put("person", person).put("aktion", if (neu) "neu" else "holen"),
        )
        return Link(j.optString("person"), j.getString("url"))
    }

    /** Link abschalten: Kalender, die ihn abonniert haben, bekommen nichts mehr. */
    suspend fun beenden(konto: Konto, person: String) {
        konto.anfrage("POST", "/api/familienzeit/abo", JSONObject().put("person", person).put("aktion", "aus"))
    }

    /** webcal://… öffnet in vielen Programmen direkt „Kalender abonnieren“. */
    fun webcal(url: String): String = url.replaceFirst(Regex("^https?://"), "webcal://")

    /** Link, der den Kalender in Google Kalender (im Browser) abonniert. */
    fun beiGoogle(url: String): String =
        "https://calendar.google.com/calendar/r?cid=" + java.net.URLEncoder.encode(webcal(url), "UTF-8")
}
