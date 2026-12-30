package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.konto.Tresor
import org.json.JSONObject
import java.time.Instant

/**
 * Abo-Link (ICS-Feed) vom Server: andere Kalender-Apps (Outlook, Apple, Thunderbird, Google im Web …)
 * abonnieren damit die Familientermine und holen sich Änderungen selbst.
 *
 * Das Geheimnis in der Adresse denkt sich das Handy aus ([AboGeheimnis]), der Server speichert es nicht. Damit die
 * eigenen Handys die Adresse wieder anzeigen können, liegt sie mit dem Familienschlüssel verschlossen beim Server.
 * Jeder Link lässt sich einzeln benennen, befristen und sperren. Er gehört zu einem Konto und gilt nur, solange es in
 * der Familie ist.
 */
object Abo {
    /**
     * Ein Abo: [person] leer = ganze Familie, [abgerufen] = wann zuletzt ein Kalender den Link geholt hat (auf die Stunde
     * genau), [bis] = Ablauf (null = ohne Ende). [url] null: verschlossen und auf diesem Handy nicht zu öffnen.
     * [umgestellt] false: Link von früher, dessen Adresse der Server noch kennt (AboKopie stellt ihn beim Abgleich um).
     */
    data class Link(
        val person: String,
        val url: String?,
        val abgerufen: Instant? = null,
        val id: String = "",
        val name: String = "",
        val bis: Instant? = null,
        val umgestellt: Boolean = true,
    ) {
        fun abgelaufen(jetzt: Instant = Instant.now()): Boolean = bis != null && !bis.isAfter(jetzt)
    }

    /** Was die eigenen Handys über einen Link wissen und der Server nur verschlossen bekommt. */
    internal data class Inhalt(val url: String, val name: String, val person: String) {
        fun text(): String = JSONObject().put("url", url).put("name", name).put("person", person).toString()

        companion object {
            fun aus(text: String?): Inhalt? = runCatching {
                val j = JSONObject(text!!)
                Inhalt(j.getString("url"), j.optString("name"), j.optString("person"))
            }.getOrNull()
        }
    }

    private const val PFAD = "/api/familienzeit/abo"

    /** Zusatzdaten beim Verschließen: ein Link lässt sich keinem anderen Konto unterschieben. */
    private fun aad(konto: Konto) = "abos/${konto.nutzerId}/link"

    /** Meine Abo-Links. */
    suspend fun laden(konto: Konto, tresor: Tresor): List<Link> {
        val fam = konto.familieId ?: return emptyList()
        val liste = konto.anfrage("GET", "$PFAD?v=2").optJSONArray("abos") ?: return emptyList()
        return (0 until liste.length()).map { i ->
            val o = liste.getJSONObject(i)
            val abgerufen = Umwandlung.zeit(o.optString("abgerufen"))
            if (o.has("url")) return@map Link(o.optString("person"), o.getString("url"), abgerufen, o.optString("id"), umgestellt = false)
            val innen = oeffnen(konto, tresor, fam, o.optString("link"))
            Link(o.optString("person"), innen?.url, abgerufen, o.getString("id"), innen?.name.orEmpty(), Umwandlung.zeit(o.optString("bis")))
        }
    }

    /** Neuer Link für die ganze Familie ([person] leer) oder eine Person. Die Termine legt der nächste Abgleich ab. */
    suspend fun anlegen(konto: Konto, tresor: Tresor, person: String, name: String, bis: Instant?) {
        val g = AboGeheimnis.neu()
        val body = JSONObject().put("aktion", "anlegen").put("person", person).put("bis", bis?.let(Umwandlung::text).orEmpty())
        konto.anfrage("POST", PFAD, mitGeheimnis(body, konto, tresor, g, Inhalt(adresse(g), name.trim().take(40), person)))
    }

    /** Neues Geheimnis: die bisherige Adresse gilt sofort nicht mehr. Name und Ablauf bleiben. */
    suspend fun erneuern(konto: Konto, tresor: Tresor, link: Link) {
        val g = AboGeheimnis.neu()
        val body = JSONObject().put("aktion", "erneuern").put("id", link.id)
        konto.anfrage("POST", PFAD, mitGeheimnis(body, konto, tresor, g, Inhalt(adresse(g), link.name, link.person)))
    }

    /** Verlängern oder befristen, null = ohne Ende. */
    suspend fun ablauf(konto: Konto, link: Link, bis: Instant?) {
        konto.anfrage("POST", PFAD, JSONObject().put("aktion", "ablauf").put("id", link.id).put("bis", bis?.let(Umwandlung::text).orEmpty()))
    }

    /** Nur diesen Link sperren: Kalender, die ihn abonniert haben, bekommen nichts mehr. */
    suspend fun sperren(konto: Konto, link: Link) {
        konto.anfrage("POST", PFAD, JSONObject().put("aktion", "sperren").put("id", link.id))
    }

    /**
     * Link von früher umstellen: Die Adresse bleibt gleich (Kalender, die ihn abonniert haben, merken nichts), aber der
     * Server vergisst sie und die lesbare Kopie. [kopie] liefert die Termine für den Link.
     */
    internal suspend fun umstellen(konto: Konto, tresor: Tresor, link: Link, kopie: (String) -> String) {
        val url = link.url ?: return
        val g = AboGeheimnis.ausAdresse(url) ?: return
        val body = JSONObject().put("aktion", "umstellen").put("id", link.id)
        konto.anfrage("POST", PFAD, mitGeheimnis(body, konto, tresor, g, Inhalt(url, link.name, link.person), kopie(link.person)))
    }

    /** Verschlossene Termine für den Link ablegen. */
    internal suspend fun ablegen(konto: Konto, id: String, geheimnis: String, kopie: String) {
        konto.anfrage(
            "POST", PFAD,
            JSONObject().put("aktion", "inhalt").put("id", id)
                .put("inhalt", AboGeheimnis.verschliessen(geheimnis, kopie)).put("stand", AboGeheimnis.pruefwert(geheimnis, kopie)),
        )
    }

    /** Nach einem Wechsel des Familienschlüssels: Adresse mit dem neuen verschließen. */
    internal suspend fun merken(konto: Konto, tresor: Tresor, id: String, innen: Inhalt) {
        konto.anfrage("POST", PFAD, JSONObject().put("aktion", "merken").put("id", id).put("link", verschlossen(konto, tresor, innen)))
    }

    internal fun oeffnen(konto: Konto, tresor: Tresor, familie: String, link: String): Inhalt? =
        Inhalt.aus(tresor.textOeffnen(familie, aad(konto), link))

    /** Adresse noch mit einem früheren Familienschlüssel (oder gar nicht) verschlossen? */
    internal fun veraltet(konto: Konto, tresor: Tresor, familie: String, link: String): Boolean = !tresor.mitJetzigem(familie, aad(konto), link)

    private fun mitGeheimnis(body: JSONObject, konto: Konto, tresor: Tresor, g: String, innen: Inhalt, kopie: String? = null): JSONObject =
        body.put("kennung", AboGeheimnis.kennung(g))
            .put("link", verschlossen(konto, tresor, innen))
            .put("inhalt", kopie?.let { AboGeheimnis.verschliessen(g, it) }.orEmpty())
            .put("stand", kopie?.let { AboGeheimnis.pruefwert(g, it) }.orEmpty())

    private fun verschlossen(konto: Konto, tresor: Tresor, innen: Inhalt): String {
        val fam = konto.familieId ?: throw ServerFehler(400, "Erst eine Familie gründen oder beitreten.")
        return tresor.textVerschliessen(fam, aad(konto), innen.text())
            ?: throw ServerFehler(400, "Dieses Handy ist noch nicht ganz fertig eingerichtet. Versuch es später noch einmal.")
    }

    private fun adresse(geheimnis: String) = "https://${BuildConfig.WEB_HOST}/abo/$geheimnis.ics"

    /** webcal://… öffnet in vielen Programmen direkt „Kalender abonnieren“. */
    fun webcal(url: String): String = url.replaceFirst(Regex("^https?://"), "webcal://")

    /** Link, der den Kalender in Google Kalender (im Browser) abonniert. */
    fun beiGoogle(url: String): String =
        "https://calendar.google.com/calendar/r?cid=" + java.net.URLEncoder.encode(webcal(url), "UTF-8")
}
