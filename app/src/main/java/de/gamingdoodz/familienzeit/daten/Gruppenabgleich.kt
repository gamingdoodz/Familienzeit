package de.gamingdoodz.familienzeit.daten

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration

/**
 * Zieht geteilte Termine zwischen den Gruppen auf diesem Handy nach ([Teilen]): gleich nach einer eigenen Änderung und nach
 * jedem Abgleich, denn das Original kann auch jemand ändern, der nur in der einen Gruppe ist.
 */
class Gruppenabgleich(private val alle: List<Kalender>) {
    private val sperre = Mutex()

    fun start() {
        if (alle.size < 2) return
        for (k in alle) k.geteilteAbgleichen = { id, neu -> if (id != null) nachziehen(k, id, neu) else for (q in alle) if (frisch(q, k)) nachziehen(q) }
    }

    /** Nur mit ungefähr gleich frischem Stand: Sonst käme eine alte Fassung des Originals zurück in die Kopie. */
    private fun frisch(quelle: Kalender, gerade: Kalender): Boolean {
        if (quelle === gerade) return true
        val a = quelle.zuletzt ?: return false
        val b = gerade.zuletzt ?: return false
        return quelle.zustand == AbgleichZustand.AKTUELL && Duration.between(a, b) < Duration.ofMinutes(2)
    }

    /** Andere Gruppen, in denen [von] Termine zeigen kann: nur mit eigenem Beitritt, Schreibrecht und fertigem Schlüssel. */
    fun ziele(von: Kalender): List<Kalender> =
        if (!bereit(von)) emptyList() else alle.filter { it !== von && bereit(it) && it.konto.darfSchreiben }

    private fun bereit(k: Kalender) =
        k.geladen && k.konto.hatFamilie && !k.daten.beispiel && k.teilenMoeglich && k.zuletzt != null && k.zustand != AbgleichZustand.SCHLUESSEL

    /** Zeigt [t] schon in [ziel]? (Hat ihn dort jemand entfernt, nicht mehr.) */
    fun zeigt(t: Termin, ziel: Kalender): Boolean {
        val id = t.geteiltIn[ziel.konto.familieId ?: return false] ?: return false
        return ziel.daten.termin(id)?.imPapierkorb == false
    }

    /** Termin in [ziel] zeigen oder dort wegnehmen. */
    suspend fun setzen(von: Kalender, id: String, ziel: Kalender, an: Boolean) {
        val t = von.termin(id) ?: return
        val gruppe = ziel.konto.familieId ?: return
        if (an == zeigt(t, ziel)) return
        von.terminSpeichern(t.copy(geteiltIn = if (an) t.geteiltIn + (gruppe to Kalender.neueId()) else t.geteiltIn - gruppe))
    }

    private suspend fun nachziehen(quelle: Kalender, nur: String? = null, neu: Set<String> = emptySet()) = sperre.withLock {
        val fam = quelle.konto.familieId ?: return@withLock
        val ziele = ziele(quelle).associateBy { it.konto.familieId!! }
        if (ziele.isEmpty()) return@withLock
        val gesehen = lesen(quelle.geteiltGesehen, fam)
        val originale = quelle.daten.termine + quelle.daten.papierkorb
        val da = originale.mapTo(HashSet()) { it.id }
        val unlesbar = gesehen.map { it.original }.distinct().filter { it !in da && quelle.kennt(it) }.toSet()
        val plan = Teilen.plan(originale, ziele.mapValues { it.value.daten }, gesehen, neu, nur, unlesbar)
        for ((gruppe, kopien) in plan.kopien) ziele.getValue(gruppe).kopienSpeichern(kopien)
        if (plan.gesehen != gesehen) quelle.geteiltGesehen = schreiben(plan.gesehen, fam)
    }

    private fun lesen(text: String?, fam: String): List<Teilen.Gesehen> = runCatching {
        val j = JSONObject(text ?: return emptyList())
        if (j.optString("familie") != fam) return emptyList()
        val a = j.getJSONArray("liste")
        (0 until a.length()).map { a.getJSONArray(it) }.map { Teilen.Gesehen(it.getString(0), it.getString(1), it.getString(2), it.optBoolean(3)) }
    }.getOrDefault(emptyList())

    private fun schreiben(liste: List<Teilen.Gesehen>, fam: String): String =
        JSONObject().put("familie", fam).put("liste", JSONArray(liste.map { JSONArray(listOf(it.kopie, it.gruppe, it.original, it.fremd)) })).toString()
}
