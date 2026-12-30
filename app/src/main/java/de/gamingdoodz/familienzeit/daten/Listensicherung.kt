package de.gamingdoodz.familienzeit.daten

import org.json.JSONArray
import org.json.JSONObject

/** Aufgaben (mit Haken), Essensplan und Infos, wie sie in einer Sicherung stehen. Zettel der Pinnwand nicht: sie sind nach Tagen ohnehin weg. */
data class Listen(
    val aufgaben: List<Aufgabe> = emptyList(),
    val haken: List<Haken> = emptyList(),
    val essen: List<Gericht> = emptyList(),
    val infos: List<Info> = emptyList(),
) {
    /** Einträge, die man sieht (Haken zählen nicht extra). */
    val anzahl: Int get() = aufgaben.size + essen.size + infos.size
    val leer: Boolean get() = anzahl == 0 && haken.isEmpty()
}

/**
 * Listen in der Sicherung: schreiben, lesen und herausfinden, was beim Wiederherstellen fehlt.
 * Ohne Android, getestet in ListensicherungTest.
 */
object Listensicherung {

    fun schreiben(l: Listen, j: JSONObject): JSONObject = j
        .put("aufgaben", JSONArray(l.aufgaben.map { Aufgaben.felder(it).put("id", it.id) }))
        .put("haken", JSONArray(l.haken.map { Aufgaben.felder(it).put("id", it.id) }))
        .put("essen", JSONArray(l.essen.map { Essen.felder(it).put("id", it.id) }))
        .put("infos", JSONArray(l.infos.map { Infos.felder(it).put("id", it.id) }))

    /** Ältere Sicherungen haben die Listen noch nicht: dann leer. */
    fun lesen(j: JSONObject): Listen = Listen(
        aufgaben = objekte(j.optJSONArray("aufgaben")).mapNotNull { runCatching { Aufgaben.aufgabe(it) }.getOrNull() },
        haken = objekte(j.optJSONArray("haken")).mapNotNull { runCatching { Aufgaben.haken(it) }.getOrNull() },
        essen = objekte(j.optJSONArray("essen")).mapNotNull { runCatching { Essen.gericht(it) }.getOrNull() },
        infos = objekte(j.optJSONArray("infos")).mapNotNull { runCatching { Infos.info(it) }.getOrNull() },
    )

    /**
     * Was aus der [sicherung] jetzt fehlt, fertig zum Anlegen: mit neuen ids (über [neueId]), Haken zeigen auf die
     * neue Aufgabe. [person] ordnet Personen der Sicherung den jetzigen zu (null = gibt es nicht, fällt weg).
     *
     * Fehlt heißt: keine gleiche id und auch kein Eintrag mit gleichem Inhalt (Aufgabe/Info: gleicher Titel,
     * Gericht: gleicher Tag, Mahlzeit und Titel). So entstehen auch beim zweiten Zurückholen keine Doppelten.
     */
    fun fehlende(sicherung: Listen, jetzt: Listen, person: (String) -> String?, neueId: () -> String): Listen {
        val aufgabenIds = jetzt.aufgaben.map { it.id }.toSet()
        val aufgabenTitel = jetzt.aufgaben.map { titel(it.titel) }.toMutableSet()
        val neueAufgaben = ArrayList<Aufgabe>()
        val neueHaken = ArrayList<Haken>()
        for (a in sicherung.aufgaben) {
            if (a.id in aufgabenIds || !aufgabenTitel.add(titel(a.titel))) continue
            val n = a.copy(id = neueId(), personen = a.personen.mapNotNull(person).distinct(), von = null)
            neueAufgaben += n
            for (h in sicherung.haken) {
                if (h.aufgabe != a.id) continue
                val p = h.person?.let(person)
                if (h.person != null && p == null) continue
                neueHaken += h.copy(id = neueId(), aufgabe = n.id, person = p, von = null)
            }
        }

        val essenIds = jetzt.essen.map { it.id }.toSet()
        val essenSchluessel = jetzt.essen.map(::schluessel).toMutableSet()
        val neuesEssen = sicherung.essen
            .filter { it.id !in essenIds && essenSchluessel.add(schluessel(it)) }
            .map { it.copy(id = neueId(), von = null) }

        val infoIds = jetzt.infos.map { it.id }.toSet()
        val infoTitel = jetzt.infos.map { titel(it.titel) }.toMutableSet()
        val neueInfos = sicherung.infos
            .filter { it.id !in infoIds && infoTitel.add(titel(it.titel)) }
            .map { it.copy(id = neueId(), von = null) }

        return Listen(neueAufgaben, neueHaken, neuesEssen, neueInfos)
    }

    private fun titel(t: String) = t.trim().lowercase()
    private fun schluessel(g: Gericht) = "${g.tag}|${g.mahlzeit.wert}|${titel(g.titel)}"

    private fun objekte(a: JSONArray?): List<JSONObject> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }
}
