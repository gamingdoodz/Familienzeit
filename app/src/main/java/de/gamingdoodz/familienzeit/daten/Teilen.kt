package de.gamingdoodz.familienzeit.daten

import org.json.JSONObject
import java.time.Duration
import java.time.Instant

/**
 * „Auch zeigen in“: Ein Termin erscheint zusätzlich in anderen eigenen Gruppen (Familien).
 *
 * Jede Gruppe hat ihren eigenen Schlüssel, darum bekommt die andere Gruppe eine Kopie als eigenen Termin. Das Original merkt
 * sich seine Kopien ([Termin.geteiltIn]), die Kopie sagt nur, dass sie eine ist ([Termin.kopie]): So erfährt die andere Gruppe
 * nichts über die Herkunft. Geändert wird immer das Original. Die Handys, die in beiden Gruppen sind, ziehen die Kopie nach
 * ([Gruppenabgleich]), egal wer das Original geändert hat.
 *
 * Sicherheit: Was in „geteilt“ steht, kann jedes Mitglied der Gruppe des Originals schreiben. Darum legt ein Handy eine Kopie
 * nur an, wenn man den Termin auf ihm selbst geteilt hat. Einzige Ausnahme: Teilt ein anderes Mitglied eine geteilte Serie auf
 * („nur diesen Termin“), dann höchstens so viele wie ausgelassene Tage ([HOECHSTENS_FREMD]). Und nie wird in der anderen
 * Gruppe ein Termin angefasst, der keine Kopie ist.
 *
 * Mit gehen Titel, Zeit, Ort, Notiz, Wiederholung, Erinnerungen und Countdown. Nicht: Personen, wer bringt und abholt.
 */
object Teilen {
    /** Eine Kopie, die dieses Handy in einer anderen Gruppe schon gesehen hat (damit sie nicht wiederkommt oder übrig bleibt). */
    data class Gesehen(
        val kopie: String,
        val gruppe: String,
        val original: String,
        /** Nicht auf diesem Handy geteilt, sondern beim Aufteilen einer geteilten Serie entstanden. */
        val fremd: Boolean = false,
    )

    data class Plan(
        /** Zu speichernde Kopien je Gruppe (Kennung der Familie). */
        val kopien: Map<String, List<Termin>>,
        val gesehen: List<Gesehen>,
    )

    // ---------------- Speichern im Feld „geteilt“ ----------------

    fun schreiben(t: Termin): String = when {
        t.kopie -> JSONObject().put("kopie", true).apply { if (t.kopieZurueckgezogen) put("weg", true) }.toString()
        t.geteiltIn.isNotEmpty() -> JSONObject().put("in", JSONObject().apply { t.geteiltIn.toSortedMap().forEach { (g, k) -> put(g, k) } }).toString()
        else -> ""
    }

    fun lesen(t: Termin, text: String): Termin {
        val j = text.takeIf { it.isNotBlank() }?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return t
        if (j.optBoolean("kopie")) return t.copy(kopie = true, kopieZurueckgezogen = j.optBoolean("weg"))
        val wo = j.optJSONObject("in") ?: return t
        return t.copy(geteiltIn = wo.keys().asSequence().associateWith { wo.optString(it) }.filterValues { it.isNotBlank() })
    }

    // ---------------- Nachziehen ----------------

    /** Die Kopie [k] auf den Stand des Originals [o] bringen. Personen usw. der anderen Gruppe bleiben. */
    private fun angleichen(o: Termin, k: Termin): Termin = k.copy(
        titel = o.titel, beginn = o.beginn, ende = o.ende, von = o.von, bis = o.bis, ort = o.ort, notiz = o.notiz,
        wiederholung = o.wiederholung, wiederholenBis = o.wiederholenBis, ausgelassen = o.ausgelassen,
        erinnerungen = o.erinnerungen, countdown = o.countdown,
        geloeschtAm = null, kopie = true, kopieZurueckgezogen = false,
    )

    private fun zurueckziehen(k: Termin, jetzt: Instant) = k.copy(geloeschtAm = jetzt, kopie = true, kopieZurueckgezogen = true)

    /**
     * Was in den anderen Gruppen zu tun ist.
     * - Original im Papierkorb, privat, nicht mehr geteilt oder verschwunden: Kopie in den Papierkorb, beim Zurückholen wieder da.
     * - Hat jemand aus der anderen Gruppe die Kopie dort entfernt, bleibt sie weg.
     * - Alte Termine, die die App von selbst aufräumt ([Aufraeumen]), betreffen nur die eigene Gruppe.
     *
     * [originale] sind alle Termine der einen Gruppe mit Papierkorb, [ziele] die anderen Gruppen auf diesem Handy, in denen man
     * schreiben darf. [neu]: Kennungen der Kopien, die man gerade auf diesem Handy angelegt hat. [nur]: nur dieser Termin. [unlesbar]: Termine, die da sind, aber gerade nicht lesbar.
     */
    fun plan(
        originale: List<Termin>,
        ziele: Map<String, Kalenderdaten>,
        gesehen: List<Gesehen>,
        neu: Set<String> = emptySet(),
        nur: String? = null,
        unlesbar: Set<String> = emptySet(),
        jetzt: Instant = Instant.now(),
    ): Plan {
        val nachId = originale.filter { !it.kopie }.associateBy { it.id }
        val kopien = linkedMapOf<String, MutableList<Termin>>()
        val merken = gesehen.associateByTo(LinkedHashMap()) { it.kopie }
        fun speichern(gruppe: String, k: Termin) { kopien.getOrPut(gruppe) { mutableListOf() } += k }

        for (o in nachId.values) {
            if (o.geteiltIn.isEmpty() || (nur != null && o.id != nur)) continue
            for ((gruppe, id) in o.geteiltIn) {
                val ziel = ziele[gruppe] ?: continue
                val bekannt = merken[id]
                // Verweist auf eine Kopie, die zu einem anderen Termin gehört: nicht anfassen
                if (bekannt != null && (bekannt.original != o.id || bekannt.gruppe != gruppe)) continue
                if (o.imPapierkorb && o.raeumen == Aufraeumen.AUTO) {
                    merken -= id
                    continue
                }
                val weg = o.imPapierkorb || o.privat
                val k = ziel.termin(id)
                if (k == null) {
                    // Schon einmal da gewesen: dort endgültig gelöscht
                    if (weg || bekannt != null) continue
                    val fremd = id !in neu
                    if (fremd && !ausSerie(o, gruppe, nachId, merken.values, jetzt)) continue
                    merken[id] = Gesehen(id, gruppe, o.id, fremd)
                    speichern(gruppe, angleichen(o, Termin(id = id, titel = o.titel, beginn = o.beginn)))
                } else if (!k.kopie) {
                    continue
                } else if (k.imPapierkorb) {
                    if (k.kopieZurueckgezogen && !weg) speichern(gruppe, angleichen(o, k))
                } else if (weg) {
                    speichern(gruppe, zurueckziehen(k, jetzt))
                } else {
                    angleichen(o, k).takeIf { it != k }?.let { speichern(gruppe, it) }
                }
                if (id !in merken) merken[id] = Gesehen(id, gruppe, o.id)
            }
        }

        for (g in gesehen) {
            if (nur != null && g.original != nur) continue
            val o = nachId[g.original]
            if (o != null && o.geteiltIn[g.gruppe] == g.kopie) continue
            if (o == null && g.original in unlesbar) continue
            val ziel = ziele[g.gruppe] ?: continue
            ziel.termin(g.kopie)?.takeIf { it.kopie && !it.imPapierkorb }?.let { speichern(g.gruppe, zurueckziehen(it, jetzt)) }
            merken -= g.kopie
        }
        return Plan(kopien, merken.values.toList())
    }

    /** Ist [o] frisch aus einer Serie herausgelöst, die schon in [gruppe] erscheint? Höchstens einer je ausgelassenem Tag oder Schnitt. */
    private fun ausSerie(o: Termin, gruppe: String, nachId: Map<String, Termin>, gesehen: Collection<Gesehen>, jetzt: Instant): Boolean {
        // Lange nicht geändert: ein neues Handy kennt die Kopie nur nicht mehr, sie wurde dort längst entfernt
        if (o.geaendertAm?.let { Duration.between(it, jetzt).toDays() >= PAPIERKORB_TAGE } == true) return false
        val hier = gesehen.filter { it.gruppe == gruppe }
        val schnitte = hier.filter { !it.fremd }.mapNotNull { nachId[it.original] }.filter { it.wiederholung != null }
            .sumOf { it.ausgelassen.size + if (it.wiederholenBis != null) 1 else 0 }
        return hier.count { it.fremd } < minOf(schnitte, HOECHSTENS_FREMD)
    }

    // ---------------- Nur einmal zeigen ----------------

    /** Kennungen aller Kopien, deren Original in [daten] liegt. */
    fun kopienVon(daten: Kalenderdaten): Set<String> =
        (daten.termine + daten.papierkorb).flatMapTo(HashSet()) { it.geteiltIn.values }

    /**
     * Steht ein geteilter Termin mehrfach auf diesem Handy, bleibt er in den anderen Familien weg: zuerst zählt die
     * angezeigte Familie, sonst das Original.
     */
    fun nurEinmal(eigene: Kalenderdaten, fremde: List<Gemeinsam.Fremd>): List<Gemeinsam.Fremd> {
        val eigeneKopien = eigene.termine.filter { it.kopie }.mapTo(HashSet()) { it.id }
        val kopien = kopienVon(eigene) + fremde.flatMap { kopienVon(it.daten) }
        if (kopien.isEmpty()) return fremde
        return fremde.map { f ->
            val weg = f.daten.termine.filter { t -> t.id in kopien || t.geteiltIn.values.any { it in eigeneKopien } }.mapTo(HashSet()) { it.id }
            f.copy(daten = f.daten.ohne(weg))
        }
    }

    // ---------------- Gleiche Termine ----------------

    /** Ein Termin am selben Tag, der vielleicht derselbe ist. [gruppe] ist der Name der anderen Gruppe, null = in dieser. */
    data class Gleicher(val termin: Termin, val gruppe: String? = null)

    /** Gibt es [t] vielleicht schon, hier oder in einer anderen Gruppe? Gleiche Regeln wie beim Import ([Uebernahme.vielleichtGleich]). */
    fun gleiche(t: Termin, eigene: Kalenderdaten, fremde: List<Gemeinsam.Fremd> = emptyList()): List<Gleicher> {
        if (t.titel.isBlank()) return emptyList()
        fun in_(d: Kalenderdaten) = if (d.beispiel) emptyList() else d.amRoh(t.beginn).filter { it.id != t.id && Uebernahme.vielleichtGleich(t, it) }
        return in_(eigene).map { Gleicher(it) } +
            nurEinmal(eigene, fremde).flatMap { f -> in_(f.daten).map { Gleicher(it, f.name.ifBlank { "Familie" }) } }
    }

    /** So lange liegt Gelöschtes im Papierkorb, mit etwas Abstand zu den 30 Tagen des Servers. */
    private const val PAPIERKORB_TAGE = 25L
    private const val HOECHSTENS_FREMD = 30
}
