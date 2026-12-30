package de.gamingdoodz.familienzeit.daten

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Kalender auf dem Handy lesen (Google, Samsung, Outlook, Exchange … alles, was Android kennt).
 * Nur lesen, nie schreiben. Braucht die Erlaubnis READ_CALENDAR.
 */
class HandyKalender(private val context: Context) {
    enum class Art { NORMAL, FEIERTAGE, GEBURTSTAGE }

    data class Quelle(
        val id: Long,
        val name: String,
        /** Konto, z. B. die Google-Adresse oder "Samsung". */
        val konto: String,
        val farbe: Int,
        val anzahl: Int,
        val art: Art,
    )

    val erlaubt: Boolean
        get() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Alle Kalender auf dem Handy mit Anzahl Termine, leere zuletzt. */
    fun quellen(): List<Quelle> {
        if (!erlaubt) return emptyList()
        val anzahl = HashMap<Long, Int>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                arrayOf(CalendarContract.Events.CALENDAR_ID),
                "${CalendarContract.Events.DELETED} = 0 AND ${CalendarContract.Events.ORIGINAL_ID} IS NULL",
                null,
                null,
            )?.use { c -> while (c.moveToNext()) anzahl.merge(c.getLong(0), 1, Int::plus) }
        }
        val liste = mutableListOf<Quelle>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.ACCOUNT_TYPE,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.OWNER_ACCOUNT,
                ),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1).orEmpty()
                    val konto = c.getString(2).orEmpty()
                    val typ = c.getString(3).orEmpty()
                    val besitzer = c.getString(5).orEmpty()
                    val kennung = "$name $besitzer".lowercase()
                    val art = when {
                        "#holiday" in kennung || "feiertag" in kennung || "holiday" in kennung -> Art.FEIERTAGE
                        "#contacts" in kennung || "geburtstag" in kennung || "birthday" in kennung -> Art.GEBURTSTAGE
                        else -> Art.NORMAL
                    }
                    liste += Quelle(
                        id = id,
                        name = name.ifBlank { konto.ifBlank { "Kalender" } },
                        konto = kontoName(konto, typ),
                        farbe = c.getInt(4),
                        anzahl = anzahl[id] ?: 0,
                        art = art,
                    )
                }
            }
        }
        return liste.sortedWith(compareBy({ it.anzahl == 0 }, { it.art != Art.NORMAL }, { it.konto.lowercase() }, { it.name.lowercase() }))
    }

    /** Alle Termine der gewählten Kalender (Serien als Serie, mit Ausnahmen und Erinnerungen). */
    /** Termine der [kalender]. In [geburtstage] (Kontakte-Geburtstage) heißt ein Termin ohne „Geburtstag“ im Titel „Geburtstag Name“. */
    fun termine(kalender: Set<Long>, zone: ZoneId = ZoneId.systemDefault(), geburtstage: Set<Long> = emptySet()): List<FremderTermin> {
        if (!erlaubt || kalender.isEmpty()) return emptyList()
        val erinnerungen = erinnerungen()
        val ergebnis = mutableListOf<FremderTermin>()
        val felder = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.DURATION,
            CalendarContract.Events.ALL_DAY,
            CalendarContract.Events.RRULE,
            CalendarContract.Events.EXDATE,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.EVENT_TIMEZONE,
            CalendarContract.Events.STATUS,
            CalendarContract.Events.ORIGINAL_ID,
            CalendarContract.Events.ORIGINAL_INSTANCE_TIME,
            CalendarContract.Events.ORIGINAL_ALL_DAY,
            CalendarContract.Events.CALENDAR_ID,
        )
        val auswahl = "${CalendarContract.Events.DELETED} = 0 AND ${CalendarContract.Events.CALENDAR_ID} IN (" +
            kalender.joinToString(",") + ")"
        context.contentResolver.query(CalendarContract.Events.CONTENT_URI, felder, auswahl, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (c.isNull(2)) continue
                val ganztags = c.getInt(5) == 1
                val start = zeit(c.getLong(2), ganztags, zone)
                val ende = if (c.isNull(3)) null else zeit(c.getLong(3), ganztags, zone)
                val original = if (c.isNull(12)) null else c.getString(12)
                val ersetzt = if (original != null && !c.isNull(13)) zeit(c.getLong(13), c.getInt(14) == 1, zone) else null
                val ex = c.getString(7)
                ergebnis += FremderTermin(
                    uid = "android-" + (original ?: id.toString()),
                    titel = c.getString(1).orEmpty().let { t ->
                        if (c.getLong(15) in geburtstage && ganztags && Geburtstage.erkennen(t, null, start.tag) == null) Geburtstage.titel(t.trim()) else t
                    },
                    start = start,
                    ende = ende,
                    dauer = c.getString(4)?.let(Ics::dauer),
                    ort = c.getString(8),
                    notiz = c.getString(9),
                    regel = if (original == null) c.getString(6) else null,
                    ausnahmen = if (ex.isNullOrBlank()) emptyList() else ausnahmen(ex, zone),
                    ersetzt = ersetzt,
                    abgesagt = !c.isNull(11) && c.getInt(11) == CalendarContract.Events.STATUS_CANCELED,
                    alarme = erinnerungen[id].orEmpty().map { -it },
                )
            }
        }
        return ergebnis
    }

    /** Minuten vor Beginn je Termin (nur Benachrichtigungen, keine E-Mails). */
    private fun erinnerungen(): Map<Long, List<Int>> {
        val m = HashMap<Long, MutableList<Int>>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Reminders.CONTENT_URI,
                arrayOf(CalendarContract.Reminders.EVENT_ID, CalendarContract.Reminders.MINUTES, CalendarContract.Reminders.METHOD),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val minuten = c.getInt(1)
                    val art = c.getInt(2)
                    if (minuten < 0 || art == CalendarContract.Reminders.METHOD_EMAIL || art == CalendarContract.Reminders.METHOD_SMS) continue
                    m.getOrPut(c.getLong(0)) { mutableListOf() } += minuten
                }
            }
        }
        return m
    }

    /** EXDATE wie `20261225T070000Z,20270101T070000Z` oder `Europe/Berlin;20261225T080000`. */
    private fun ausnahmen(text: String, zone: ZoneId): List<FremdeZeit> =
        text.split('\n').flatMap { zeile ->
            val tzid = zeile.substringBefore(';', "").ifBlank { null }
            zeile.substringAfter(';').split(',').mapNotNull { w -> w.trim().ifBlank { null }?.let { Ics.zeitAus(it, tzid, zone) } }
        }

    private fun kontoName(konto: String, typ: String): String = when {
        typ == CalendarContract.ACCOUNT_TYPE_LOCAL || konto.isBlank() -> "Auf diesem Handy"
        typ.contains("samsung", true) || konto.contains("samsung", true) -> "Samsung"
        else -> konto
    }

    companion object {
        /**
         * Ganztägige Termine liegen bei Android auf 00:00 UTC. Manche Apps nehmen Mitternacht hier, das ist bei uns 22 oder
         * 23 Uhr am Vortag: spät am Abend zählt darum schon zum nächsten Tag.
         */
        internal fun zeit(ms: Long, ganztags: Boolean, zone: ZoneId): FremdeZeit {
            val i = Instant.ofEpochMilli(ms)
            return if (ganztags) FremdeZeit(i.plusSeconds(11 * 3600).atZone(ZoneOffset.UTC).toLocalDate()) else FremdeZeit.von(i.atZone(zone))
        }
    }
}
