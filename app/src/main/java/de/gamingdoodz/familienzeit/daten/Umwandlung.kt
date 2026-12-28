package de.gamingdoodz.familienzeit.daten

import androidx.compose.ui.graphics.toArgb
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Umwandlung zwischen Server-Einträgen (JSON wie bei PocketBase) und dem Datenmodell der App.
 *
 * Zeiten: Termine mit Uhrzeit liegen auf dem Server als UTC-Zeitpunkt plus `time_zone`.
 * Ganztägige Termine: `start_at` = erster Tag 00:00 UTC, `end_at` = letzter Tag 00:00 UTC (einschließlich),
 * damit der Tag überall auf der Welt gleich bleibt.
 */
object Umwandlung {
    private val FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    fun zeit(text: String?): Instant? {
        if (text.isNullOrBlank()) return null
        return runCatching { Instant.parse(text.trim().replace(' ', 'T')) }.getOrNull()
    }

    fun text(zeit: Instant): String = FORMAT.format(zeit)

    private fun tagText(tag: LocalDate): String = text(tag.atStartOfDay(ZoneOffset.UTC).toInstant())
    private fun tag(text: String?): LocalDate? = zeit(text)?.atZone(ZoneOffset.UTC)?.toLocalDate()

    // ---------------- Termine ----------------

    fun termin(j: JSONObject): Termin? {
        val start = zeit(j.optString("start_at")) ?: return null
        val ende = zeit(j.optString("end_at")) ?: start
        val ganztags = j.optBoolean("all_day")
        // Termine mit Uhrzeit in der Zeitzone dieses Handys zeigen (time_zone bleibt für Wiederholungen gespeichert)
        val hier = ZoneId.systemDefault()
        val beginnTag: LocalDate
        val endeTag: LocalDate
        var von: LocalTime? = null
        var bis: LocalTime? = null
        if (ganztags) {
            beginnTag = start.atZone(ZoneOffset.UTC).toLocalDate()
            endeTag = ende.atZone(ZoneOffset.UTC).toLocalDate().let { if (it.isBefore(beginnTag)) beginnTag else it }
        } else {
            val s = start.atZone(hier)
            val e = maxOf(ende, start).atZone(hier)
            beginnTag = s.toLocalDate()
            von = s.toLocalTime().withSecond(0).withNano(0)
            bis = e.toLocalTime().withSecond(0).withNano(0)
            // endet um Mitternacht: zählt noch zum Vortag
            endeTag = if (e.isAfter(s)) e.minusNanos(1).toLocalDate() else beginnTag
        }
        return Termin(
            id = j.getString("id"),
            titel = j.optString("title"),
            beginn = beginnTag,
            ende = endeTag,
            von = von,
            bis = bis,
            personen = liste(j.optJSONArray("persons")),
            ort = j.optString("location").ifBlank { null },
            notiz = Geburtstage.gelesen(j.optString("note").ifBlank { null }, beginnTag, Wiederholung.aus(j.optString("repeat"))),
            bringt = j.optString("brings").ifBlank { null },
            holtAb = j.optString("picks_up").ifBlank { null },
            wiederholung = Wiederholung.aus(j.optString("repeat")),
            wiederholenBis = tag(j.optString("repeat_until")),
            ausgelassen = liste(j.optJSONArray("skip_dates")).mapNotNull { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }.toSet(),
            erinnerungen = zahlen(j.optJSONArray("reminders")),
            countdown = j.optBoolean("countdown"),
            geloeschtAm = zeit(j.optString("deleted_at")),
            erstelltVon = j.optString("created_by").ifBlank { null },
            erstelltAm = zeit(j.optString("created")),
            // Nur neu verschlüsselt (Umstellung): keine Änderung, über die jemand einen Hinweis bekommen soll
            geaendertVon = if (j.optBoolean("umgestellt")) null else j.optString("updated_by").ifBlank { null },
            geaendertAm = zeit(j.optString("updated")),
            sicht = Sicht.aus(j.optString("sicht")),
            verborgenVor = liste(j.optJSONArray("sicht_ohne")),
            nurFuer = liste(j.optJSONArray("sicht_mit")),
            raeumen = j.optString("raeumen"),
        ).let { Teilen.lesen(it, j.optString("geteilt")) }.let {
            when {
                it.sicht == Sicht.OHNE && it.verborgenVor.isEmpty() -> it.copy(sicht = Sicht.ALLE)
                it.sicht == Sicht.NUR_FUER && it.nurFuer.isEmpty() -> it.copy(sicht = Sicht.NUR_ICH)
                else -> it
            }
        }
    }

    /** Felder eines Termins, wie der Server sie erwartet (ohne id, family und Zeitstempel). */
    fun felder(t: Termin, zone: ZoneId = ZoneId.systemDefault()): JSONObject {
        val j = JSONObject()
        j.put("title", t.titel.take(120))
        if (t.ganztaegig) {
            j.put("all_day", true)
            j.put("start_at", tagText(t.beginn))
            j.put("end_at", tagText(if (t.ende.isBefore(t.beginn)) t.beginn else t.ende))
        } else {
            val von = t.von!!
            val s = t.beginn.atTime(von).atZone(zone)
            var e = t.ende.atTime(t.bis ?: von).atZone(zone)
            // bis Mitternacht: Ende am Folgetag 00:00
            if (!e.isAfter(s) && t.bis == LocalTime.MIDNIGHT) e = e.plusDays(1)
            j.put("all_day", false)
            j.put("start_at", text(s.toInstant()))
            j.put("end_at", text(if (e.isAfter(s)) e.toInstant() else s.toInstant()))
        }
        j.put("time_zone", zone.id)
        j.put("persons", JSONArray(t.personen))
        j.put("brings", t.bringt.orEmpty())
        j.put("picks_up", t.holtAb.orEmpty())
        j.put("location", t.ort.orEmpty().take(200))
        j.put("note", Geburtstage.geschrieben(t.notiz, t.beginn, t.wiederholung).orEmpty().take(1000))
        j.put("repeat", t.wiederholung?.wert.orEmpty())
        j.put("repeat_until", t.wiederholenBis?.let(::tagText).orEmpty())
        j.put("skip_dates", JSONArray(t.ausgelassen.sorted().map { it.toString() }))
        j.put("reminders", JSONArray(t.erinnerungen))
        j.put("countdown", t.countdown)
        j.put("deleted_at", t.geloeschtAm?.let(::text).orEmpty())
        j.put("sicht", t.sicht.wert)
        j.put("sicht_ohne", JSONArray(if (t.sicht == Sicht.OHNE) t.verborgenVor else emptyList()))
        j.put("sicht_mit", JSONArray(if (t.sicht == Sicht.NUR_FUER) t.nurFuer else emptyList()))
        j.put("geteilt", Teilen.schreiben(t))
        return j
    }

    // ---------------- Personen ----------------

    fun person(j: JSONObject): Person = Person(
        id = j.getString("id"),
        name = j.optString("name"),
        farbe = farbIndex(j.optString("color"), j.getString("id")),
        symbol = j.optString("symbol").trim(),
        geburtstag = tag(j.optString("birthday")),
        nutzer = j.optString("user").ifBlank { null },
        sortierung = j.optInt("sort"),
    )

    fun felder(p: Person): JSONObject = JSONObject()
        .put("name", p.name.take(40))
        .put("color", farbHex(p.farbe))
        .put("symbol", p.symbol.take(40))
        .put("birthday", p.geburtstag?.let(::tagText).orEmpty())
        .put("user", p.nutzer.orEmpty())
        .put("sort", p.sortierung)

    fun farbHex(index: Int): String {
        val argb = PersonFarben[Math.floorMod(index, PersonFarben.size)].hell.toArgb()
        return "#%06X".format(argb and 0xFFFFFF)
    }

    /** Nächste Farbe aus der Liste. Unbekannt oder leer: fest nach id, damit sie überall gleich ist. */
    fun farbIndex(hex: String?, id: String): Int {
        val wert = hex?.removePrefix("#")?.take(6)?.toIntOrNull(16)
            ?: return Math.floorMod(id.hashCode(), PersonFarben.size)
        fun abstand(i: Int): Int {
            val c = PersonFarben[i].hell.toArgb()
            val dr = ((c shr 16) and 255) - ((wert shr 16) and 255)
            val dg = ((c shr 8) and 255) - ((wert shr 8) and 255)
            val db = (c and 255) - (wert and 255)
            return dr * dr + dg * dg + db * db
        }
        return PersonFarben.indices.minBy(::abstand)
    }

    // ---------------- Vorlagen ----------------

    fun vorlage(j: JSONObject): Vorlage = Vorlage(
        id = j.getString("id"),
        titel = j.optString("title"),
        symbol = j.optString("symbol").trim(),
        von = j.optString("start_time").trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
        dauerMin = j.optInt("duration_min", 60).takeIf { it > 0 } ?: 60,
        ganztaegig = j.optBoolean("all_day"),
        personen = liste(j.optJSONArray("persons")),
        bringt = j.optString("brings").ifBlank { null },
        holtAb = j.optString("picks_up").ifBlank { null },
        ort = j.optString("location").ifBlank { null },
        notiz = j.optString("note").ifBlank { null },
        wiederholung = Wiederholung.aus(j.optString("repeat")),
        erinnerungen = zahlen(j.optJSONArray("reminders")),
        sortierung = j.optInt("sort"),
    )

    /** Felder einer Vorlage, wie der Server sie erwartet. Uhrzeit als "HH:mm" (ohne Zeitzone, gilt überall). */
    fun felder(v: Vorlage): JSONObject = JSONObject()
        .put("title", v.titel.take(120))
        .put("symbol", v.symbol.take(40))
        .put("start_time", v.von?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty())
        .put("duration_min", v.dauerMin.coerceIn(0, 100000))
        .put("all_day", v.ganztaegig)
        .put("persons", JSONArray(v.personen))
        .put("brings", v.bringt.orEmpty())
        .put("picks_up", v.holtAb.orEmpty())
        .put("location", v.ort.orEmpty().take(200))
        .put("note", v.notiz.orEmpty().take(1000))
        .put("repeat", v.wiederholung?.wert.orEmpty())
        .put("reminders", JSONArray(v.erinnerungen))
        .put("sort", v.sortierung)

    // ---------------- Hilfen ----------------

    private fun liste(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }

    private fun zahlen(a: JSONArray?): List<Int> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.opt(it)?.toString()?.toDoubleOrNull()?.toInt() }
}
