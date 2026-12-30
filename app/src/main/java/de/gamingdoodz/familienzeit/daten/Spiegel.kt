package de.gamingdoodz.familienzeit.daten

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import de.gamingdoodz.familienzeit.konto.Konto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Spiegelt die Familientermine in einen Kalender des Handys, meist einen Google Kalender.
 *
 * Ganz ohne Google-Cloud-Projekt und ohne Anmeldung: FamilienZeit schreibt die Termine über Android
 * (CalendarContract) in den gewählten Kalender, Android gleicht ihn selbst mit dem Google-Konto ab.
 * Danach kennen Google Assistant, Gemini, Nest, Google TV, Android Auto und (über Google) Alexa die Termine.
 *
 * Nur in eine Richtung: Änderungen im Google Kalender werden beim nächsten Abgleich überschrieben.
 * Serien bleiben Serien (RRULE), Geburtstage werden jährliche Termine.
 * Eigene Einträge erkennt die App an CUSTOM_APP_PACKAGE/CUSTOM_APP_URI (Google Kalender zeigt dort
 * „In FamilienZeit öffnen“) und an der gemerkten Zuordnung Termin → Eintrag.
 */
class Spiegel(private val context: Context, private val konto: Konto, private val scope: CoroutineScope) {
    private val speicher = context.getSharedPreferences(de.gamingdoodz.familienzeit.konto.Familien.name("spiegel", konto.platz), Context.MODE_PRIVATE)
    private val sperre = Mutex()

    /** Ein Kalender auf dem Handy, in den geschrieben werden darf. */
    data class Ziel(
        val id: Long,
        val name: String,
        /** Google-Adresse oder Anbieter. */
        val konto: String,
        val farbe: Int,
        val google: Boolean,
        val haupt: Boolean,
        /** Nur auf diesem Handy (wird nirgends hin abgeglichen). */
        val lokal: Boolean,
        /** FamilienZeits eigener Kalender auf dem Handy (ohne Konto, siehe [eigenerKalender]). */
        val eigen: Boolean = false,
    )

    var an by mutableStateOf(speicher.getBoolean(AN, false))
        private set
    var kalenderId by mutableStateOf(speicher.getLong(KALENDER, -1L).takeIf { it >= 0 })
        private set
    var kalenderName by mutableStateOf(speicher.getString(KALENDER_NAME, null))
        private set
    /** Leer = die ganze Familie. */
    var personen by mutableStateOf(speicher.getStringSet(PERSONEN, emptySet())!!.toSet())
        private set
    var geburtstage by mutableStateOf(speicher.getBoolean(GEBURTSTAGE, true))
        private set

    /** Anzahl gespiegelter Einträge. */
    var anzahl by mutableStateOf(speicher.getInt(ANZAHL, 0))
        private set
    var zuletzt by mutableStateOf(speicher.getLong(ZULETZT, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli))
        private set
    var fehler by mutableStateOf<String?>(null)
        private set

    val erlaubt: Boolean
        get() = RECHTE.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    private var kalender: Kalender? = null
    private var letzterStand: Map<String, Int>? = null
    private var letzterLauf = 0L

    /** Einmal beim Start: bei jeder Änderung der Termine oder Einstellungen kurz warten, dann spiegeln. */
    fun start(k: Kalender) {
        if (kalender != null) return
        kalender = k
        scope.launch {
            snapshotFlow { Stand(k.daten, k.geladen, konto.familieId, an, kalenderId, personen, geburtstage) }
                .collectLatest { s ->
                    if (!s.geladen || !s.an || s.kalender == null) return@collectLatest
                    delay(2_000)
                    abgleichen(s.daten)
                }
        }
    }

    private data class Stand(
        val daten: Kalenderdaten, val geladen: Boolean, val familie: String?, val an: Boolean,
        val kalender: Long?, val personen: Set<String>, val geburtstage: Boolean,
    )

    /** Sofort spiegeln (z. B. nach dem Abgleich im Hintergrund). */
    suspend fun jetzt() {
        val k = kalender ?: return
        if (an && k.geladen) abgleichen(k.daten, immer = true)
    }

    // ---------------- Einstellungen ----------------

    /** Einschalten mit Kalender [ziel] (wechselt der Kalender, wird der alte vorher geleert). */
    suspend fun einschalten(ziel: Ziel) {
        val alt = kalenderId
        if (alt != null && alt != ziel.id) {
            leeren(alt)
            eigenenLoeschen(alt)
        }
        kalenderId = ziel.id
        kalenderName = ziel.name
        an = true
        speicher.edit().putBoolean(AN, true).putLong(KALENDER, ziel.id).putString(KALENDER_NAME, ziel.name).apply()
        letzterStand = null
        jetzt()
    }

    /** Ausschalten: alle gespiegelten Einträge wieder aus dem Kalender nehmen. */
    suspend fun ausschalten() {
        an = false
        speicher.edit().putBoolean(AN, false).apply()
        kalenderId?.let {
            leeren(it)
            eigenenLoeschen(it)
        }
    }

    /**
     * FamilienZeits eigener Kalender auf diesem Handy, wird bei Bedarf angelegt.
     *
     * Ohne Konto (ACCOUNT_TYPE_LOCAL): geht auch ohne Google, z. B. auf Jolla/Sailfish oder Handys ohne Play-Dienste.
     * Jede Android-Kalender-App auf dem Handy sieht ihn, abgeglichen wird er nirgends hin.
     * Pro Familie auf dem Handy einer (NAME = familienzeit_<Platz>).
     */
    suspend fun eigenerKalender(): Ziel? = withContext(Dispatchers.IO) {
        if (!erlaubt) return@withContext null
        runCatching {
            eigeneId() ?: run {
                val werte = ContentValues().apply {
                    put(CalendarContract.Calendars.ACCOUNT_NAME, EIGENES_KONTO)
                    put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
                    put(CalendarContract.Calendars.NAME, eigenerName())
                    put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, eigenerAnzeigename())
                    put(CalendarContract.Calendars.CALENDAR_COLOR, EIGENE_FARBE)
                    put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
                    put(CalendarContract.Calendars.OWNER_ACCOUNT, EIGENES_KONTO)
                    put(CalendarContract.Calendars.VISIBLE, 1)
                    put(CalendarContract.Calendars.SYNC_EVENTS, 1)
                    put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, ZoneId.systemDefault().id)
                }
                context.contentResolver.insert(alsKontoinhaber(CalendarContract.Calendars.CONTENT_URI), werte)?.let(ContentUris::parseId)
            }
        }.getOrNull()?.let { id ->
            Ziel(id, eigenerAnzeigename(), "Nur auf diesem Handy", EIGENE_FARBE, google = false, haupt = false, lokal = true, eigen = true)
        }
    }

    private fun eigenerName() = "familienzeit_${konto.platz}"

    private fun eigenerAnzeigename() =
        if (konto.platz == 0 || konto.familienName.isBlank()) "FamilienZeit" else "FamilienZeit · ${konto.familienName}"

    /** id des eigenen Kalenders dieser Familie, falls es ihn schon gibt. */
    private fun eigeneId(): Long? = context.contentResolver.query(
        CalendarContract.Calendars.CONTENT_URI,
        arrayOf(CalendarContract.Calendars._ID),
        "${CalendarContract.Calendars.ACCOUNT_TYPE} = ? AND ${CalendarContract.Calendars.ACCOUNT_NAME} = ? AND ${CalendarContract.Calendars.NAME} = ?",
        arrayOf(CalendarContract.ACCOUNT_TYPE_LOCAL, EIGENES_KONTO, eigenerName()),
        null,
    )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    /** Den eigenen Kalender ganz entfernen, wenn [id] er ist (fremde Kalender bleiben natürlich). */
    private suspend fun eigenenLoeschen(id: Long) = withContext(Dispatchers.IO) {
        runCatching {
            if (eigeneId() == id) {
                context.contentResolver.delete(alsKontoinhaber(ContentUris.withAppendedId(CalendarContract.Calendars.CONTENT_URI, id)), null, null)
            }
        }
    }

    /** Lokale Kalender darf nur „ihr Konto“ anlegen und löschen: so tritt die App auf. */
    private fun alsKontoinhaber(uri: android.net.Uri) = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, EIGENES_KONTO)
        .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    fun setzePersonen(ids: Set<String>) {
        personen = ids
        speicher.edit().putStringSet(PERSONEN, ids).apply()
    }

    fun setzeGeburtstage(wert: Boolean) {
        geburtstage = wert
        speicher.edit().putBoolean(GEBURTSTAGE, wert).apply()
    }

    /** Kalender, in die geschrieben werden darf: Google zuerst, Hauptkalender oben. */
    fun ziele(): List<Ziel> {
        if (!erlaubt) return emptyList()
        val liste = mutableListOf<Ziel>()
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
                    CalendarContract.Calendars.IS_PRIMARY,
                    CalendarContract.Calendars.NAME,
                ),
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}",
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1).orEmpty()
                    val kontoName = c.getString(2).orEmpty()
                    val typ = c.getString(3).orEmpty()
                    val google = typ == "com.google"
                    val lokal = typ == CalendarContract.ACCOUNT_TYPE_LOCAL
                    val intern = c.getString(7).orEmpty()
                    val eigen = lokal && kontoName == EIGENES_KONTO
                    // Eigene Kalender anderer Familien auf diesem Handy nicht anbieten
                    if (eigen && intern != eigenerName()) continue
                    liste += Ziel(
                        id = c.getLong(0),
                        name = name.ifBlank { kontoName.ifBlank { "Kalender" } },
                        konto = when {
                            lokal || kontoName.isBlank() -> "Nur auf diesem Handy"
                            typ.contains("samsung", true) || kontoName.contains("samsung", true) -> "Samsung"
                            else -> kontoName
                        },
                        farbe = c.getInt(4),
                        google = google,
                        haupt = (!c.isNull(6) && c.getInt(6) == 1) || (google && name == kontoName),
                        lokal = lokal,
                        eigen = eigen,
                    )
                }
            }
        }
        return liste.sortedWith(compareBy({ !it.google }, { it.lokal }, { it.konto.lowercase() }, { !it.haupt }, { it.name.lowercase() }))
    }

    // ---------------- Abgleich ----------------

    internal suspend fun abgleichen(daten: Kalenderdaten, immer: Boolean = false) = sperre.withLock {
        val ziel = kalenderId ?: return@withLock
        if (!an) return@withLock
        if (!erlaubt) {
            fehler = "FamilienZeit darf nicht mehr in deine Kalender schreiben."
            return@withLock
        }
        // Ohne Familie (oder nur Beispielfamilie) gibt es nichts zu spiegeln: alte Einträge kommen weg.
        val soll = if (daten.beispiel || konto.familieId == null) emptyMap() else eintraege(daten, personen, geburtstage)
        val stand = soll.mapValues { it.value.hashCode() }
        // Nichts geändert und vor Kurzem geprüft: nichts tun (die Ansichten laden oft neu)
        if (!immer && stand == letzterStand && System.currentTimeMillis() - letzterLauf < 60 * 60_000L) return@withLock
        try {
            withContext(Dispatchers.IO) { schreiben(ziel, soll) }
            letzterStand = stand
            letzterLauf = System.currentTimeMillis()
            anzahl = soll.size
            zuletzt = Instant.now()
            fehler = null
            speicher.edit().putInt(ANZAHL, anzahl).putLong(ZULETZT, zuletzt!!.toEpochMilli()).apply()
        } catch (e: SecurityException) {
            fehler = "FamilienZeit darf nicht mehr in deine Kalender schreiben."
        } catch (e: Exception) {
            fehler = "Das Eintragen in den Handy-Kalender hat nicht geklappt. Versuch es später noch einmal."
        }
    }

    /** Unterschiede schreiben: neue anlegen, geänderte ändern, weggefallene löschen. */
    private fun schreiben(ziel: Long, soll: Map<String, Eintrag>) {
        val cr = context.contentResolver
        val karte = zuordnung()
        val ist = vorhandene(ziel, karte)
        // Jede Operation mit dem Schlüssel, falls sie einen neuen Eintrag anlegt
        val ops = ArrayList<Pair<ContentProviderOperation, String?>>()
        val neueKarte = HashMap<String, Pair<Long, Int>>()
        // Weggefallene und doppelte Einträge löschen
        for ((schluessel, ids) in ist) {
            val behalten = if (schluessel in soll) ids.first() else null
            ids.filter { it != behalten }.forEach { ops += ContentProviderOperation.newDelete(eventUri(it)).build() to null }
        }
        for ((schluessel, e) in soll) {
            val id = ist[schluessel]?.first()
            val alt = karte[schluessel]
            val hash = e.hashCode()
            when {
                id == null -> ops += neu(ziel, schluessel, e)
                alt != null && alt.first == id && alt.second == hash -> neueKarte[schluessel] = id to hash
                // Aus Serie wird Einzeltermin oder umgekehrt: neu anlegen (Android mag den Wechsel nicht)
                alt != null && alt.first == id && alt.third != (e.regel != null) -> {
                    ops += ContentProviderOperation.newDelete(eventUri(id)).build() to null
                    ops += neu(ziel, schluessel, e)
                }
                else -> {
                    ops += ContentProviderOperation.newUpdate(eventUri(id)).withValues(werte(ziel, schluessel, e)).build() to null
                    neueKarte[schluessel] = id to hash
                }
            }
        }
        // In Häppchen schreiben; neue ids aus den Ergebnissen merken
        ops.chunked(100).forEach { teil ->
            val ergebnis = cr.applyBatch(CalendarContract.AUTHORITY, ArrayList(teil.map { it.first }))
            teil.forEachIndexed { i, (_, schluessel) ->
                if (schluessel != null) {
                    ergebnis[i].uri?.let { neueKarte[schluessel] = ContentUris.parseId(it) to soll.getValue(schluessel).hashCode() }
                }
            }
        }
        val j = JSONObject()
        for ((k, v) in neueKarte) {
            j.put(k, JSONObject().put("e", v.first).put("h", v.second).put("s", soll[k]?.regel != null))
        }
        speicher.edit().putString(KARTE, j.toString()).apply()
    }

    /** Alle Einträge dieser App aus dem Kalender [ziel] nehmen. */
    private suspend fun leeren(ziel: Long) = sperre.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val ist = vorhandene(ziel, zuordnung())
                val ops = ArrayList(ist.values.flatten().map { ContentProviderOperation.newDelete(eventUri(it)).build() })
                ops.chunked(100).forEach { context.contentResolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(it)) }
            }
            speicher.edit().remove(KARTE).putInt(ANZAHL, 0).apply()
        }
        anzahl = 0
        letzterStand = null
    }

    /** Gemerkte Zuordnung Schlüssel → (Eintrag-id, Prüfwert, ist Serie). */
    private fun zuordnung(): Map<String, Triple<Long, Int, Boolean>> {
        val j = runCatching { JSONObject(speicher.getString(KARTE, null) ?: "{}") }.getOrElse { JSONObject() }
        return j.keys().asSequence().associateWith { k ->
            val o = j.getJSONObject(k)
            Triple(o.getLong("e"), o.optInt("h"), o.optBoolean("s"))
        }
    }

    /** Einträge dieser App im Kalender: Schlüssel → ids (mehrere = doppelt). */
    private fun vorhandene(ziel: Long, karte: Map<String, Triple<Long, Int, Boolean>>): Map<String, List<Long>> {
        val nachId = karte.entries.associate { it.value.first to it.key }
        val ergebnis = LinkedHashMap<String, MutableList<Long>>()
        if (!erlaubt) return ergebnis
        val auswahl = "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.DELETED} = 0 AND " +
            "(${CalendarContract.Events.CUSTOM_APP_PACKAGE} = ?" +
            (if (nachId.isEmpty()) "" else " OR ${CalendarContract.Events._ID} IN (${nachId.keys.joinToString(",")})") + ")"
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            arrayOf(CalendarContract.Events._ID, CalendarContract.Events.CUSTOM_APP_URI),
            auswahl,
            arrayOf(ziel.toString(), context.packageName),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                // Einträge anderer Familien (weitere Familien auf diesem Handy) gehören nicht hierher
                val uri = c.getString(1)
                val eigen = uri?.takeIf { it.startsWith(URI) }?.let { schluesselAus(it, konto.platz) }
                if (uri != null && uri.startsWith(URI) && eigen == null) continue
                val schluessel = eigen ?: nachId[id] ?: continue
                ergebnis.getOrPut(schluessel) { mutableListOf() } += id
            }
        }
        return ergebnis
    }

    private fun neu(ziel: Long, schluessel: String, e: Eintrag): Pair<ContentProviderOperation, String?> =
        ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI).withValues(werte(ziel, schluessel, e)).build() to schluessel

    private fun eventUri(id: Long) = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)

    private fun werte(ziel: Long, schluessel: String, e: Eintrag) = ContentValues().apply {
        put(CalendarContract.Events.CALENDAR_ID, ziel)
        put(CalendarContract.Events.TITLE, e.titel)
        put(CalendarContract.Events.DTSTART, e.beginn)
        put(CalendarContract.Events.ALL_DAY, if (e.ganztags) 1 else 0)
        put(CalendarContract.Events.EVENT_TIMEZONE, e.zone)
        if (e.regel != null) {
            putNull(CalendarContract.Events.DTEND)
            put(CalendarContract.Events.DURATION, e.dauer)
            put(CalendarContract.Events.RRULE, e.regel)
            if (e.ausnahmen != null) put(CalendarContract.Events.EXDATE, e.ausnahmen) else putNull(CalendarContract.Events.EXDATE)
        } else {
            put(CalendarContract.Events.DTEND, e.ende)
            putNull(CalendarContract.Events.DURATION)
            putNull(CalendarContract.Events.RRULE)
            putNull(CalendarContract.Events.EXDATE)
        }
        put(CalendarContract.Events.EVENT_LOCATION, e.ort ?: "")
        put(CalendarContract.Events.DESCRIPTION, e.beschreibung)
        put(
            CalendarContract.Events.AVAILABILITY,
            if (e.frei) CalendarContract.Events.AVAILABILITY_FREE else CalendarContract.Events.AVAILABILITY_BUSY,
        )
        put(CalendarContract.Events.CUSTOM_APP_PACKAGE, context.packageName)
        put(CalendarContract.Events.CUSTOM_APP_URI, praefix(konto.platz) + schluessel)
    }

    /** Ein Eintrag, wie er im Handy-Kalender steht (Zeiten in Millisekunden). */
    data class Eintrag(
        val titel: String,
        val beginn: Long,
        /** Ende, nur ohne Wiederholung. */
        val ende: Long?,
        /** Dauer, nur bei Serien (z. B. "P3600S" oder "P1D"). */
        val dauer: String?,
        val ganztags: Boolean,
        val zone: String,
        val regel: String?,
        val ausnahmen: String?,
        val ort: String?,
        val beschreibung: String,
        val frei: Boolean,
    )

    companion object {
        val RECHTE = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

        /** Kennung in CUSTOM_APP_URI; Google Kalender öffnet damit den Termin in FamilienZeit. */
        const val URI = "familienzeit://termin/"

        private const val AN = "an"
        private const val KALENDER = "kalender"
        private const val KALENDER_NAME = "kalender_name"
        private const val PERSONEN = "personen"
        private const val GEBURTSTAGE = "geburtstage"
        private const val ANZAHL = "anzahl"
        private const val ZULETZT = "zuletzt"
        private const val KARTE = "karte"

        /** Kontoname des eigenen Kalenders (Typ ACCOUNT_TYPE_LOCAL). */
        const val EIGENES_KONTO = "FamilienZeit"
        private const val EIGENE_FARBE = 0xFF3F8F8B.toInt()

        private val UTC_ZEIT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

        /** Anfang der CUSTOM_APP_URI: Hauptfamilie wie bisher, weitere Familien mit „f<Platz>/“. */
        fun praefix(platz: Int): String = if (platz == 0) URI else "${URI}f$platz/"

        /** Schlüssel aus einer CUSTOM_APP_URI, nur wenn sie zur Familie auf [platz] gehört. */
        fun schluesselAus(uri: String, platz: Int): String? =
            uri.takeIf { it.startsWith(praefix(platz)) }?.removePrefix(praefix(platz))?.takeIf { it.isNotBlank() && '/' !in it }

        /** Platz der Familie aus einer CUSTOM_APP_URI (0 = Hauptfamilie). */
        fun platzAus(uri: String?): Int =
            uri?.takeIf { it.startsWith(URI + "f") }?.removePrefix(URI + "f")?.substringBefore('/')?.toIntOrNull() ?: 0

        /** Termin-id aus einer CUSTOM_APP_URI (Geburtstage öffnen nichts). */
        fun terminAus(uri: String?): String? =
            uri?.let { schluesselAus(it, platzAus(it)) }?.takeIf { !it.startsWith("geburtstag-") }

        /**
         * Was im Handy-Kalender stehen soll: Schlüssel (Termin-id bzw. "geburtstag-<Person>") → Eintrag.
         * [personen] leer = alle; sonst Termine dieser Personen (auch beim Bringen/Abholen) und Termine für alle.
         */
        fun eintraege(
            daten: Kalenderdaten,
            personen: Set<String>,
            geburtstage: Boolean,
            zone: ZoneId = ZoneId.systemDefault(),
        ): Map<String, Eintrag> {
            val m = LinkedHashMap<String, Eintrag>()
            val alle = daten.personen.size
            for (t in daten.termine) {
                if (t.geburtstagVon != null) continue
                // Private Termine („Wer sieht das?“) nicht nach Google: dort sehen sie geteilte Kalender, Alexa liest vor
                if (t.privat) continue
                if (personen.isNotEmpty() && t.personen.isNotEmpty() &&
                    t.personen.none { it in personen } && t.bringt !in personen && t.holtAb !in personen
                ) continue
                m[t.id] = eintrag(t, daten, alle, zone)
            }
            if (geburtstage) {
                for (p in daten.personen) {
                    val g = p.geburtstag ?: continue
                    if (personen.isNotEmpty() && p.id !in personen) continue
                    val beginn = g.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    // 29. Februar: in anderen Jahren am 28., wie in der App
                    val regel = if (g.monthValue == 2 && g.dayOfMonth == 29) "FREQ=YEARLY;BYMONTH=2;BYMONTHDAY=-1" else "FREQ=YEARLY"
                    m["geburtstag-${p.id}"] = Eintrag(
                        titel = "Geburtstag ${p.name}",
                        beginn = beginn,
                        ende = null,
                        dauer = "P1D",
                        ganztags = true,
                        zone = "UTC",
                        regel = regel,
                        ausnahmen = null,
                        ort = null,
                        beschreibung = "Geboren am ${g.dayOfMonth}.${g.monthValue}.${g.year}\n\nAus FamilienZeit",
                        frei = true,
                    )
                }
            }
            return m
        }

        private fun eintrag(t: Termin, daten: Kalenderdaten, alle: Int, zone: ZoneId): Eintrag {
            val namen = t.personen.mapNotNull { daten.person(it)?.name }
            // Wer dabei ist, steht mit im Titel ("Turnen (Lena)"), damit Assistant und Co. es mit vorlesen
            val titel = if (namen.isNotEmpty() && namen.size <= 3 && namen.size < alle) "${t.titel} (${namen.joinToString(", ")})" else t.titel
            val beschreibung = buildList {
                t.notiz?.let(::add)
                if (namen.isNotEmpty()) add("Für: " + namen.joinToString(", "))
                t.bringt?.let { daten.person(it)?.name }?.let { add("Bringt: $it") }
                t.holtAb?.let { daten.person(it)?.name }?.let { add("Holt ab: $it") }
                add("Aus FamilienZeit")
            }.joinToString("\n")
            val bisTag = maxOf(t.ende, t.beginn)
            val beginn: Long
            val ende: Long
            val tz: String
            if (t.ganztaegig) {
                // Ganztägig: Android erwartet 00:00 UTC
                tz = "UTC"
                beginn = t.beginn.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                ende = bisTag.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } else {
                tz = zone.id
                val s = t.beginn.atTime(t.von).atZone(zone)
                var e = bisTag.atTime(t.bis ?: t.von).atZone(zone)
                if (!e.isAfter(s) && t.bis == LocalTime.MIDNIGHT) e = e.plusDays(1)
                if (!e.isAfter(s)) e = s
                beginn = s.toInstant().toEpochMilli()
                ende = e.toInstant().toEpochMilli()
            }
            val regel = t.wiederholung?.let { w ->
                val r = StringBuilder("FREQ=")
                r.append(
                    when (w) {
                        Wiederholung.TAEGLICH -> "DAILY"
                        Wiederholung.WOECHENTLICH -> "WEEKLY"
                        Wiederholung.ZWEIWOECHENTLICH -> "WEEKLY;INTERVAL=2"
                        Wiederholung.MONATLICH -> "MONTHLY"
                        Wiederholung.JAEHRLICH -> "YEARLY"
                    },
                )
                t.wiederholenBis?.let { bis ->
                    val bisZeit = if (t.ganztaegig) bis.atTime(23, 59, 59).atZone(ZoneOffset.UTC) else bis.atTime(23, 59, 59).atZone(zone)
                    r.append(";UNTIL=").append(UTC_ZEIT.format(bisZeit))
                }
                r.toString()
            }
            val ausnahmen = if (regel == null || t.ausgelassen.isEmpty()) {
                null
            } else {
                t.ausgelassen.sorted().joinToString(",") { tag ->
                    UTC_ZEIT.format(if (t.ganztaegig) tag.atStartOfDay(ZoneOffset.UTC) else tag.atTime(t.von).atZone(zone))
                }
            }
            val dauer = if (regel == null) {
                null
            } else if (t.ganztaegig) {
                "P${(ende - beginn) / 86_400_000L}D"
            } else {
                "P${(ende - beginn) / 1000}S"
            }
            return Eintrag(
                titel = titel,
                beginn = beginn,
                ende = if (regel == null) ende else null,
                dauer = dauer,
                ganztags = t.ganztaegig,
                zone = tz,
                regel = regel,
                ausnahmen = ausnahmen,
                ort = t.ort,
                beschreibung = beschreibung,
                frei = t.ganztaegig,
            )
        }
    }
}
