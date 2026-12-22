package de.gamingdoodz.familienzeit.daten

/**
 * Zwei Personen zu einer machen (z. B. „Renate“ ohne Handy, vom Ersteller angelegt, und „Renate“ mit Handy,
 * die beim Beitreten automatisch entstand). Alles, was auf die wegfallende Person zeigt, zeigt danach auf
 * die bleibende: Termine (auch im Papierkorb), wer bringt/abholt, wer einen Termin nicht sieht, Vorlagen,
 * Aufgaben und Haken. Nichts geht verloren.
 */
object Zusammenlegen {

    /**
     * Welche bleibt: die mit Handy (das Konto ist mit ihr verknüpft, der Server sucht sie darüber).
     * Ohne Handy beide: [geoeffnet]. Mit Handy beide: null (erst das doppelte Mitglied entfernen).
     */
    fun wasBleibt(geoeffnet: Person, andere: Person): Pair<Person, Person>? = when {
        geoeffnet.nutzer != null && andere.nutzer != null -> null
        andere.nutzer != null -> andere to geoeffnet
        else -> geoeffnet to andere
    }

    /**
     * Darf dieses Handy ([ichId] = eigenes Konto) die beiden zusammenlegen? Haben beide kein Handy: ja (wie Löschen).
     * Hat eine ein Handy: nur auf deren eigenem Handy, sonst könnte jeder fremde Konten übernehmen.
     */
    fun darf(a: Person, b: Person, ichId: String?): Boolean {
        val (bleibt, _) = wasBleibt(a, b) ?: return false
        return bleibt.nutzer == null || (ichId != null && bleibt.nutzer == ichId)
    }

    /** Die bleibende Person bekommt, was ihr fehlt (Geburtstag, Symbol). Name und Farbe bleiben. */
    fun person(bleibt: Person, weg: Person): Person = bleibt.copy(
        geburtstag = bleibt.geburtstag ?: weg.geburtstag,
        symbol = bleibt.symbol.ifBlank { weg.symbol },
    )

    /** Personen-ids: [weg] wird [bleibt], ohne Doppelte (auch für Felder wie sicht_mit). */
    fun ids(ids: List<String>, weg: String, bleibt: String): List<String> =
        ids.map { if (it == weg) bleibt else it }.distinct()

    private fun liste(ids: List<String>, weg: String, bleibt: String): List<String> = ids(ids, weg, bleibt)

    private fun eine(id: String?, weg: String, bleibt: String): String? = if (id == weg) bleibt else id

    /** Geänderter Termin oder null, wenn er die Person nicht betrifft. */
    fun termin(t: Termin, weg: String, bleibt: String): Termin? {
        val neu = t.copy(
            personen = liste(t.personen, weg, bleibt),
            bringt = eine(t.bringt, weg, bleibt),
            holtAb = eine(t.holtAb, weg, bleibt),
            verborgenVor = liste(t.verborgenVor, weg, bleibt),
        )
        return neu.takeIf { it != t }
    }

    fun vorlage(v: Vorlage, weg: String, bleibt: String): Vorlage? {
        val neu = v.copy(personen = liste(v.personen, weg, bleibt), bringt = eine(v.bringt, weg, bleibt), holtAb = eine(v.holtAb, weg, bleibt))
        return neu.takeIf { it != v }
    }

    fun aufgabe(a: Aufgabe, weg: String, bleibt: String): Aufgabe? {
        val neu = a.copy(personen = liste(a.personen, weg, bleibt))
        return neu.takeIf { it != a }
    }

    /**
     * Haken der wegfallenden Person: welche umziehen (neu für die bleibende) und welche nur wegfallen,
     * weil die bleibende Person dieselbe Aufgabe am selben Tag schon abgehakt hat.
     */
    data class HakenPlan(val umziehen: List<Haken>, val wegfallen: List<Haken>)

    fun haken(alle: List<Haken>, weg: String, bleibt: String): HakenPlan {
        val schon = alle.filter { it.person == bleibt }.map { it.aufgabe to it.tag }.toMutableSet()
        val umziehen = mutableListOf<Haken>()
        val wegfallen = mutableListOf<Haken>()
        for (h in alle.filter { it.person == weg }) {
            if (schon.add(h.aufgabe to h.tag)) umziehen += h else wegfallen += h
        }
        return HakenPlan(umziehen, wegfallen)
    }
}
