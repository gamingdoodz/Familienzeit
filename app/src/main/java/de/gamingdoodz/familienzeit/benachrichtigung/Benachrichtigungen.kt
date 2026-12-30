package de.gamingdoodz.familienzeit.benachrichtigung

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.R
import de.gamingdoodz.familienzeit.daten.BesondereTage
import de.gamingdoodz.familienzeit.daten.Feiertage
import de.gamingdoodz.familienzeit.daten.Fristen
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Pinnwand
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Vorschau
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfragen
import de.gamingdoodz.familienzeit.daten.Wochenvorschau
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.konto.Beitritt
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.kalender.moechteBeitreten
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Benachrichtigungen ganz ohne Firebase und ohne ständig laufenden Dienst.
 *
 * - Erinnerungen und Morgenübersicht rechnet das Handy selbst aus. Es ist immer nur ein einziger Wecker
 *   gestellt (AlarmManager), nämlich auf den nächsten Zeitpunkt. Klingelt er, zeigt die App, was fällig ist,
 *   und stellt den nächsten. Nach Neustart, Update oder Zeitumstellung wird neu gestellt ([Wecker]).
 * - Hinweise über Änderungen anderer: Android fragt etwa alle 15 Minuten beim Server nach
 *   ([NachsehenArbeit], gebündelt mit anderen Apps, nur mit Internet). Der Abruf ist winzig, wenn nichts
 *   passiert ist. Bei "sparsam" höchstens stündlich, bei "pause" gar nicht.
 */
class Benachrichtigungen(
    private val context: Context,
    private val konto: Konto,
    private val einstellungen: Einstellungen,
    private val scope: CoroutineScope,
) {
    private val speicher = context.getSharedPreferences("benachrichtigungen", Context.MODE_PRIVATE)
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private var kalender: Kalender? = null
    /** Kalender weiterer Familien auf diesem Handy: ihre Erinnerungen und Hinweise kommen auch. */
    private var weitere: List<Kalender> = emptyList()
    private val alle: List<Kalender> get() = listOfNotNull(kalender) + weitere

    /** Wird einmal aufgerufen, sobald der Kalender da ist. Plant bei jeder Änderung neu. */
    fun start(k: Kalender, andere: List<Kalender> = emptyList()) {
        if (kalender != null) return
        kalender = k
        weitere = andere
        runCatching { kanaeleAnlegen() }
        for (q in alle) {
            q.neuDabei = { namen -> runCatching { neuDabeiZeigen(namen, q) } }
            q.umfragen.neues = { neu -> runCatching { umfragenZeigen(neu, q) } }
            q.konto.beitritteGeladen = { wer -> runCatching { beitritteZeigen(wer, q) } }
            q.konto.beitrittEntschieden = { dabei, familie -> runCatching { beitrittEntschieden(dabei, familie, q) } }
        }
        // Vorher holen, nicht erst im snapshotFlow (dort angelegte Zustände wären danach ungültig)
        val spiegel = (context.applicationContext as? de.gamingdoodz.familienzeit.FamilienZeit)?.spiegel
        scope.launch {
            snapshotFlow {
                Stand(
                    // Auch gesperrt oder noch nicht bestätigt weiter nachsehen
                    k.daten, k.geladen, k.zuletzt, konto.nutzerId, konto.familieId ?: konto.gesperrtIn ?: konto.wartetAuf,
                    einstellungen.erinnerungen, einstellungen.nurMeine, einstellungen.aenderungen,
                    einstellungen.morgen, einstellungen.morgenZeit,
                    spiegel?.an == true,
                    einstellungen.abend,
                    einstellungen.abendZeit,
                    einstellungen.geburtstage,
                    einstellungen.feste,
                    einstellungen.wochenvorschau,
                    einstellungen.wochenvorschauZeit,
                    andere.map { it.daten to (it.konto.familieId ?: it.konto.gesperrtIn ?: it.konto.wartetAuf) },
                    alle.map { it.zettel },
                    if (einstellungen.an(Funktion.INFOS)) (listOf(k) + andere).map { it.infos } else emptyList(),
                )
            }.collect { s ->
                if (!s.geladen) return@collect
                runCatching { aenderungenPruefen() }
                runCatching { fristenMerken() }
                runCatching { planen() }
                val irgendeine = s.familie != null || s.weitere.any { it.second != null }
                // Wer auf die Bestätigung wartet, erfährt sie auch bei geschlossener App
                val wartet = alle.any { it.konto.wartetAuf != null }
                runCatching { NachsehenArbeit.einrichten(context, wartet || irgendeine && (s.erinnerungen || s.aenderungen || s.morgen || s.spiegel || s.abend || s.woche)) }
            }
        }
    }

    private data class Stand(
        val daten: Kalenderdaten, val geladen: Boolean, val zuletzt: Instant?, val nutzer: String?, val familie: String?,
        val erinnerungen: Boolean, val nurMeine: Boolean, val aenderungen: Boolean, val morgen: Boolean, val morgenZeit: Int,
        /** Spiegelung in den Google Kalender: braucht das Nachsehen im Hintergrund auch. */
        val spiegel: Boolean = false,
        val abend: Boolean = false,
        val abendZeit: Int = 18 * 60,
        val geburtstage: Boolean = true,
        val feste: Boolean = true,
        val woche: Boolean = true,
        val wochenZeit: Int = 19 * 60,
        val weitere: List<Pair<Kalenderdaten, String?>> = emptyList(),
        val zettel: List<List<Zettel>> = emptyList(),
        val infos: List<List<Info>> = emptyList(),
    )

    /** Darf die App überhaupt Benachrichtigungen zeigen? */
    fun erlaubt(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    /** Die App wurde geöffnet: Hinweise über Änderungen sind gesehen. */
    fun gesehen() {
        speicher.edit().remove(OFFENE_AENDERUNGEN).apply()
        NotificationManagerCompat.from(context).cancel(ID_AENDERUNGEN)
    }

    // ---------------- Wecker ----------------

    private val daten: Kalenderdaten? get() = kalender?.let(::datenVon)

    /** Echte Termine einer Familie (keine Beispielfamilie, nur geladen und mit Familie). */
    private fun datenVon(k: Kalender): Kalenderdaten? {
        val d = echteDaten(k) ?: return null
        if (weitere.isEmpty()) return d
        // Geteilter Termin, dessen Original auch auf diesem Handy ist: nur aus der Familie des Originals melden
        return d.ohne(alle.filter { it !== k }.mapNotNull(::echteDaten).flatMapTo(HashSet()) { Teilen.kopienVon(it) })
    }

    private fun echteDaten(k: Kalender): Kalenderdaten? =
        k.takeIf { it.geladen && it.konto.familieId != null }?.daten?.takeIf { !it.beispiel }

    /** Filter "nur meine": Termine mit mir, die ich bringe oder abhole, oder die allen gehören. */
    private fun filter(d: Kalenderdaten, k: Konto = konto): (Termin) -> Boolean {
        if (!einstellungen.nurMeine) return { true }
        val ich = d.personen.firstOrNull { it.nutzer != null && it.nutzer == k.nutzerId }?.id ?: return { true }
        return { t -> t.personen.isEmpty() || ich in t.personen || t.bringt == ich || t.holtAb == ich }
    }

    /**
     * Welche Termine eine eigene Erinnerung bekommen. Müllabfuhr nicht, wenn der Abend-Hinweis an ist:
     * der sagt schon „Morgen Restmüll rausstellen“ (sonst käme es doppelt).
     */
    private fun erinnerFilter(d: Kalenderdaten, k: Konto = konto): (Termin) -> Boolean {
        val f = filter(d, k)
        return { t -> f(t) && !(einstellungen.abend && Muell.ist(t)) }
    }

    private fun erinnertBis(): Instant = Instant.ofEpochMilli(speicher.getLong(ERINNERT_BIS, 0L))

    /** Den einen Wecker auf den nächsten Zeitpunkt stellen. */
    fun planen() {
        // Auch wenn der Kalender noch lädt (z. B. direkt nach einem Update): Morgen- und Abend-Hinweis
        // brauchen keine Termine zum Planen. Sonst stünde bis zum nächsten Öffnen gar kein Wecker.
        if (kalender == null) return
        val jetzt = Instant.now()
        val kandidaten = mutableListOf<Instant>()
        if (einstellungen.erinnerungen) {
            for (k in alle) {
                val d = datenVon(k) ?: continue
                Erinnerungsplan.naechste(d, maxOf(jetzt, erinnertBis()), zone = zone, filter = erinnerFilter(d, k.konto))?.let(kandidaten::add)
            }
        }
        naechsterMorgen(jetzt)?.let(kandidaten::add)
        naechsterAbend(jetzt)?.let(kandidaten::add)
        naechsteWochenvorschau(jetzt)?.let(kandidaten::add)
        naechsterGeburtstag(jetzt)?.let(kandidaten::add)
        naechstesFest(jetzt)?.let(kandidaten::add)
        naechsteFrist(jetzt)?.let(kandidaten::add)
        schlummern().minOfOrNull { it.zeit }?.let(kandidaten::add)
        // Sicherheitshalber zweimal am Tag nachrechnen (z. B. wenn Erinnerungen weiter als 14 Tage voraus liegen)
        kandidaten += jetzt.plus(Duration.ofHours(12))
        weckerStellen(kandidaten.min())
    }

    private fun weckerStellen(zeit: Instant) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 0, Intent(context, Wecker::class.java).setAction(Wecker.KLINGELN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ms = zeit.toEpochMilli()
        val genau = Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()
        if (genau) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    /** Der Wecker hat geklingelt (oder Neustart): Fälliges zeigen, dann neu stellen. */
    suspend fun klingeln() {
        val k = kalender ?: return
        for (q in alle) withTimeoutOrNull(5_000) { snapshotFlow { q.geladen }.first { it } }
        val jetzt = Instant.now()
        val bis = jetzt.plusSeconds(30)
        if (alle.any { datenVon(it) != null }) {
            if (einstellungen.erinnerungen) {
                // Verpasstes (Handy war aus) bis 3 Stunden zurück nachholen, aber nichts doppelt
                val nach = maxOf(erinnertBis(), jetzt.minus(Duration.ofHours(3)))
                for (q in alle) {
                    val d = datenVon(q) ?: continue
                    Erinnerungsplan.zwischen(d, nach, bis, zone, erinnerFilter(d, q.konto))
                        .filter { Erinnerungsplan.beginn(it.termin, zone).plus(Duration.ofHours(1)).isAfter(jetzt) || it.termin.ganztaegig }
                        .forEach { erinnerungZeigen(it.termin, d, it.schluessel, q) }
                }
            }
            speicher.edit().putLong(ERINNERT_BIS, bis.toEpochMilli()).apply()

            // Später erinnern (Termin in der Familie suchen, zu der er gehört)
            val (faellig, rest) = schlummern().partition { !it.zeit.isAfter(bis) }
            for (s in faellig) {
                val q = alle.firstOrNull { datenVon(it)?.termin(s.termin) != null } ?: continue
                val d = datenVon(q) ?: continue
                val t = d.termin(s.termin)?.let { if (s.tag != null) it.vorkommenAm(s.tag) else it } ?: continue
                erinnerungZeigen(t, d, s.schluessel, q)
            }
            if (faellig.isNotEmpty()) schlummernSpeichern(rest)

            morgenPruefen(jetzt)
            runCatching { geburtstagPruefen(jetzt) }
            runCatching { festPruefen(jetzt) }
            datenVon(k)?.let { d -> runCatching { abendPruefen(d, jetzt) } }
            runCatching { wochenvorschauPruefen(jetzt) }
        }
        runCatching { fristenPruefen(jetzt) }
        planen()
    }

    // ---------------- Erinnerungen ----------------

    @SuppressLint("MissingPermission")
    private fun erinnerungZeigen(t: Termin, d: Kalenderdaten, schluessel: String, quelle: Kalender) {
        if (!erlaubt()) return
        if (Muell.ist(t)) return muellZeigen(t, d, quelle)
        val jetzt = Instant.now()
        val id = schluessel.hashCode()
        val zeilen = listOfNotNull(familieVon(quelle), Texte.personen(t, d), Texte.bringtHolt(t, d), t.ort, t.notiz)
        val farbe = d.personenVon(t).firstOrNull()?.let { PersonFarben[it.farbe.mod(PersonFarben.size)].hell.toArgb() }
        val b = NotificationCompat.Builder(context, KANAL_ERINNERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(t.titel.ifBlank { "Termin" })
            .setContentText(Texte.wann(t, jetzt, zone))
            .setStyle(NotificationCompat.BigTextStyle().bigText((listOf(Texte.wann(t, jetzt, zone)) + zeilen).joinToString("\n")))
            .setWhen(Erinnerungsplan.beginn(t, zone).toEpochMilli())
            .setShowWhen(!t.ganztaegig)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(oeffnen(t.id, t.beginn, id, quelle.konto.platz))
            .addAction(0, "In 10 Min. erinnern", aktion(Wecker.SCHLUMMERN, id, t, schluessel))
        farbe?.let { b.setColor(it) }
        t.ort?.let { ort ->
            val karte = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(ort)))
            b.addAction(0, "Karte", PendingIntent.getActivity(context, id + 1, karte, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    /** Müllabfuhr: eine Benachrichtigung für alle Tonnen des Tages, „Morgen Restmüll und Papier rausstellen“. */
    @SuppressLint("MissingPermission")
    private fun muellZeigen(t: Termin, d: Kalenderdaten, quelle: Kalender) {
        val tonnen = d.am(t.beginn).filter { Muell.ist(it) }.ifEmpty { listOf(t) }
        val heute = LocalDate.now(zone)
        val titel = Muell.rausstellen(tonnen.map { it.titel }).let { if (t.beginn == heute) it.replaceFirst("Morgen ", "Heute ") else it }
        val id = "muell|${t.beginn}|${quelle.konto.platz}".hashCode()
        val b = NotificationCompat.Builder(context, KANAL_ERINNERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(titel)
            .setContentText(listOfNotNull(familieVon(quelle), if (t.beginn == heute) "Die Abfuhr kommt heute" else "Die Abfuhr kommt morgen früh").joinToString(" · "))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(oeffnen(t.id, t.beginn, id, quelle.konto.platz))
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    private fun aktion(was: String, id: Int, t: Termin, schluessel: String): PendingIntent {
        val i = Intent(context, Wecker::class.java).setAction(was)
            .putExtra(Wecker.ID, id).putExtra(Wecker.TERMIN, t.id)
            .putExtra(Wecker.TAG, t.beginn.toString()).putExtra(Wecker.SCHLUESSEL, schluessel)
        return PendingIntent.getBroadcast(context, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Name der Familie, wenn der Termin aus einer anderen als der angezeigten kommt (sonst null). */
    private fun familieVon(q: Kalender): String? =
        q.takeIf { it !== kalender }?.konto?.familienName?.ifBlank { null }

    private fun oeffnen(termin: String?, tag: LocalDate?, code: Int, platz: Int? = null): PendingIntent {
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        platz?.let { i.putExtra(MainActivity.PLATZ, it) }
        termin?.let { i.putExtra(MainActivity.TERMIN, it) }
        tag?.let { i.putExtra(MainActivity.TAG, it.toString()) }
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private data class Schlummer(val termin: String, val tag: LocalDate?, val schluessel: String, val zeit: Instant)

    private fun schlummern(): List<Schlummer> = runCatching {
        val a = JSONArray(speicher.getString(SCHLUMMERN, "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Schlummer(o.getString("t"), o.optString("d").ifBlank { null }?.let(LocalDate::parse), o.getString("k"), Instant.ofEpochMilli(o.getLong("z")))
        }
    }.getOrDefault(emptyList())

    private fun schlummernSpeichern(liste: List<Schlummer>) {
        val a = JSONArray()
        liste.forEach { a.put(JSONObject().put("t", it.termin).put("d", it.tag?.toString().orEmpty()).put("k", it.schluessel).put("z", it.zeit.toEpochMilli())) }
        speicher.edit().putString(SCHLUMMERN, a.toString()).apply()
    }

    /** "In 10 Min. erinnern" getippt. */
    fun schlummern(id: Int, termin: String, tag: LocalDate?, schluessel: String) {
        NotificationManagerCompat.from(context).cancel(id)
        val neu = schlummern().filter { it.schluessel != schluessel } +
            Schlummer(termin, tag, schluessel, Instant.now().plus(Duration.ofMinutes(10)))
        schlummernSpeichern(neu)
        planen()
    }

    // ---------------- Morgenübersicht ----------------

    private fun naechsterMorgen(jetzt: Instant): Instant? {
        if (!einstellungen.morgen || alle.none { it.konto.familieId != null }) return null
        val heute = jetzt.atZone(zone).toLocalDate()
        val uhrzeit = java.time.LocalTime.of(einstellungen.morgenZeit / 60, einstellungen.morgenZeit % 60)
        val heuteZeit = heute.atTime(uhrzeit).atZone(zone).toInstant()
        val schonGezeigt = speicher.getString(MORGEN_GEZEIGT, null) == heute.toString()
        return if (!schonGezeigt && heuteZeit.isAfter(jetzt)) {
            heuteZeit
        } else {
            heute.plusDays(1).atTime(uhrzeit).atZone(zone).toInstant()
        }
    }

    private fun morgenPruefen(jetzt: Instant) {
        if (!einstellungen.morgen || alle.none { datenVon(it) != null }) return
        val heute = jetzt.atZone(zone).toLocalDate()
        if (speicher.getString(MORGEN_GEZEIGT, null) == heute.toString()) return
        val zeit = heute.atTime(einstellungen.morgenZeit / 60, einstellungen.morgenZeit % 60).atZone(zone).toInstant()
        // Nur rund um die gewählte Uhrzeit, nicht nachmittags nachholen
        if (jetzt.plusSeconds(30).isBefore(zeit) || jetzt.isAfter(zeit.plus(Duration.ofHours(3)))) return
        speicher.edit().putString(MORGEN_GEZEIGT, heute.toString()).apply()
        morgenZeigen(heute)
    }

    @SuppressLint("MissingPermission")
    private fun morgenZeigen(heute: LocalDate) {
        if (!erlaubt()) return
        // Aus allen Familien auf dem Handy (meist nur eine), nach Uhrzeit
        val quellen = alle.mapNotNull { q -> datenVon(q)?.let { q to it } }
        val termine = quellen.flatMap { (q, d) -> d.am(heute).filter(filter(d, q.konto)) }
            .sortedWith(compareBy({ !it.ganztaegig }, { it.von }))
        val geburtstage = quellen.flatMap { (_, d) -> d.personen }.distinctBy { it.name to it.geburtstag }
            .filter { p -> p.geburtstag?.let { it.month == heute.month && it.dayOfMonth == heute.dayOfMonth } == true }
        val zeilen = geburtstage.map { "${it.name} hat Geburtstag" + (it.geburtstag?.let { g -> " (${heute.year - g.year})" }.orEmpty()) } +
            termine.map { t -> (if (t.ganztaegig) "Ganztägig" else t.von!!.let { "%d:%02d".format(it.hour, it.minute) }) + "  " + t.titel }
        val titel = when (termine.size) {
            0 -> "Guten Morgen! Heute ist nichts eingetragen."
            1 -> "Guten Morgen! Heute steht 1 Termin an."
            else -> "Guten Morgen! Heute stehen ${termine.size} Termine an."
        }
        val stil = NotificationCompat.InboxStyle().setBigContentTitle(titel)
        zeilen.take(7).forEach { stil.addLine(it) }
        if (zeilen.size > 7) stil.setSummaryText("und ${zeilen.size - 7} weitere")
        val b = NotificationCompat.Builder(context, KANAL_MORGEN)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(titel)
            .setContentText(zeilen.firstOrNull() ?: "Schönen Tag!")
            .setStyle(stil)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(oeffnen(null, heute, ID_MORGEN))
        NotificationManagerCompat.from(context).notify(ID_MORGEN, b.build())
    }

    // ---------------- Geburtstag: Hinweis mit „Gruß senden“ ----------------

    /** Wer hat am [tag] Geburtstag? Aus allen Familien auf dem Handy, ohne mich selbst, jeder nur einmal. */
    private fun geburtstageAm(tag: LocalDate): List<Pair<de.gamingdoodz.familienzeit.daten.Person, Int?>> =
        alle.mapNotNull { q -> datenVon(q)?.let { q to it } }
            .flatMap { (q, d) -> d.personen.filter { p -> p.nutzer == null || p.nutzer != q.konto.nutzerId } }
            .filter { p -> p.geburtstagIm(tag.year) == tag && p.geburtstag?.let { tag.isAfter(it) } == true }
            .distinctBy { it.name.trim().lowercase() to it.geburtstag }
            .map { p -> p to p.geburtstag?.let { tag.year - it.year }?.takeIf { it in 1..120 } }

    private fun geburtstagZeit(tag: LocalDate): Instant =
        tag.atTime(GEBURTSTAG_STUNDE, 0).atZone(zone).toInstant()

    private fun naechsterGeburtstag(jetzt: Instant): Instant? {
        if (!einstellungen.geburtstage) return null
        val heute = jetzt.atZone(zone).toLocalDate()
        val schonGezeigt = speicher.getString(GEBURTSTAG_GEZEIGT, null) == heute.toString()
        if (!schonGezeigt && geburtstageAm(heute).isNotEmpty()) {
            // Handy war um 9 Uhr aus oder der Geburtstag kam erst später dazu: gleich nachholen
            maxOf(geburtstagZeit(heute), jetzt.plusSeconds(5))
                .takeIf { it.atZone(zone).hour < GEBURTSTAG_BIS }
                ?.let { return it }
        }
        val morgen = heute.plusDays(1)
        return if (geburtstageAm(morgen).isNotEmpty()) geburtstagZeit(morgen) else null
    }

    private fun geburtstagPruefen(jetzt: Instant) {
        if (!einstellungen.geburtstage) return
        val heute = jetzt.atZone(zone).toLocalDate()
        if (speicher.getString(GEBURTSTAG_GEZEIGT, null) == heute.toString()) return
        val stunde = jetzt.plusSeconds(30).atZone(zone).hour
        // Zwischen 9 und 20 Uhr (der ganze Tag ist Geburtstag, nachts niemanden wecken)
        if (stunde < GEBURTSTAG_STUNDE || stunde >= GEBURTSTAG_BIS) return
        val wer = geburtstageAm(heute)
        if (wer.isEmpty()) return
        speicher.edit().putString(GEBURTSTAG_GEZEIGT, heute.toString()).apply()
        wer.forEach { (p, alter) -> geburtstagZeigen(p.name, alter, p.farbe) }
    }

    @SuppressLint("MissingPermission")
    private fun geburtstagZeigen(name: String, alter: Int?, farbe: Int) {
        if (!erlaubt()) return
        val id = ID_GEBURTSTAG + (name.lowercase().hashCode() and 0xFFFF)
        val text = if (alter != null) "$name wird heute $alter. Schick doch einen Gruß!" else "Schick $name doch einen Gruß!"
        val karte = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.GRUSS_NAME, name)
            .putExtra(MainActivity.GRUSS_ALTER, alter ?: -1)
        val pi = PendingIntent.getActivity(context, id, karte, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(context, KANAL_GEBURTSTAG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle("$name hat heute Geburtstag")
            .setContentText(text)
            .setColor(PersonFarben[farbe.mod(PersonFarben.size)].hell.toArgb())
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Gruß senden", pi)
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    // ---------------- Fest: Hinweis mit „Gruß senden“ ----------------

    private fun festZeit(tag: LocalDate): Instant = tag.atTime(FEST_STUNDE, 0).atZone(zone).toInstant()

    private fun naechstesFest(jetzt: Instant): Instant? {
        // Wie beim Klingeln nur mit geladenen Terminen, sonst liefe der Wecker im Kreis
        if (!einstellungen.feste || alle.none { datenVon(it) != null }) return null
        val heute = jetzt.atZone(zone).toLocalDate()
        if (Anlass.festAm(heute, Feiertage::ostern) != null && speicher.getString(FEST_GEZEIGT, null) != heute.toString()) {
            // Handy war um 10 Uhr aus: gleich nachholen, aber nicht mehr am Abend
            maxOf(festZeit(heute), jetzt.plusSeconds(5))
                .takeIf { it.atZone(zone).hour < FEST_BIS }
                ?.let { return it }
        }
        val morgen = heute.plusDays(1)
        return if (Anlass.festAm(morgen, Feiertage::ostern) != null) festZeit(morgen) else null
    }

    private fun festPruefen(jetzt: Instant) {
        if (!einstellungen.feste) return
        val heute = jetzt.atZone(zone).toLocalDate()
        if (speicher.getString(FEST_GEZEIGT, null) == heute.toString()) return
        val stunde = jetzt.plusSeconds(30).atZone(zone).hour
        if (stunde < FEST_STUNDE || stunde >= FEST_BIS) return
        val fest = Anlass.festAm(heute, Feiertage::ostern) ?: return
        speicher.edit().putString(FEST_GEZEIGT, heute.toString()).apply()
        festZeigen(fest)
    }

    @SuppressLint("MissingPermission")
    private fun festZeigen(fest: Anlass) {
        if (!erlaubt()) return
        val karte = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.GRUSS_ANLASS, fest.name)
        val pi = PendingIntent.getActivity(context, ID_FEST, karte, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(context, KANAL_FESTE)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle("Heute ist ${if (fest == Anlass.WEIHNACHTEN) "Heiligabend" else fest.titel}")
            .setContentText("Schick doch einen Gruß, die Karten liegen bereit.")
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Gruß senden", pi)
        NotificationManagerCompat.from(context).notify(ID_FEST, b.build())
    }

    // ---------------- Fristen: TÜV, Ausweis, Verträge ----------------

    /** Familien, an deren Fristen dieses Handy erinnert: nur Erwachsene, Kinder können damit nichts anfangen. */
    private fun mitFristen(): List<Kalender> =
        if (!einstellungen.erinnerungen || !einstellungen.an(Funktion.INFOS)) emptyList()
        else alle.filter { it.geladen && it.konto.familieId != null && it.konto.darfSchreiben }

    private fun fristMerker(q: Kalender): Map<String, String> = runCatching {
        val o = JSONObject(speicher.getString(Familien.name(FRISTEN_GEMELDET, q.konto.platz), null) ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())

    private fun fristMerkerSpeichern(q: Kalender, merker: Map<String, String>) =
        speicher.edit().putString(Familien.name(FRISTEN_GEMELDET, q.konto.platz), JSONObject(merker).toString()).apply()

    /** Neue und geänderte Fristen vormerken. Ist eine erledigt oder verschoben, verschwindet ihre Benachrichtigung. */
    private fun fristenMerken() {
        val heute = LocalDate.now(zone)
        for (q in mitFristen()) {
            val alt = fristMerker(q)
            val neu = Fristen.merken(alt, q.infos, heute)
            if (neu == alt) continue
            fristMerkerSpeichern(q, neu)
            alt.keys.filter { alt[it] != neu[it] }.forEach { NotificationManagerCompat.from(context).cancel(it, ID_FRIST) }
        }
    }

    private fun naechsteFrist(jetzt: Instant): Instant? {
        val heute = jetzt.atZone(zone).toLocalDate()
        fun um(tag: LocalDate) = tag.atTime(FRIST_STUNDE, 0).atZone(zone).toInstant()
        return mitFristen().mapNotNull { q ->
            // Handy war um 9 Uhr aus: am selben Tag nachholen, abends erst am nächsten Morgen
            if (Fristen.faellig(fristMerker(q), q.infos, heute).isNotEmpty()) {
                maxOf(um(heute), jetzt.plusSeconds(5)).takeIf { it.atZone(zone).hour < FRIST_BIS } ?: um(heute.plusDays(1))
            } else {
                Fristen.naechsterTag(q.infos, heute)?.let(::um)
            }
        }.minOrNull()
    }

    private fun fristenPruefen(jetzt: Instant) {
        fristenMerken()
        val z = jetzt.plusSeconds(30).atZone(zone)
        if (z.hour < FRIST_STUNDE || z.hour >= FRIST_BIS) return
        val heute = z.toLocalDate()
        for (q in mitFristen()) {
            val merker = fristMerker(q)
            val faellig = Fristen.faellig(merker, q.infos, heute)
            if (faellig.isEmpty()) continue
            fristMerkerSpeichern(q, merker + faellig.associate { it.id to Fristen.gemerkt(it.frist!!, heute) })
            faellig.forEach { fristZeigen(it, heute, q) }
        }
    }

    @SuppressLint("MissingPermission")
    internal fun fristZeigen(i: Info, heute: LocalDate, q: Kalender) {
        val f = i.frist ?: return
        if (!erlaubt()) return
        val antippen = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.PLATZ, q.konto.platz)
            .putExtra(MainActivity.LISTE, MainActivity.LISTE_INFOS)
        val text = listOfNotNull(familieVon(q), "Frist am ${Fristen.datum(f.am)}").joinToString(" · ")
        val b = NotificationCompat.Builder(context, KANAL_FRISTEN)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle("${Infos.titelOhneBild(i)}: ${Fristen.rest(f.am, heute)}")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(text, i.notiz.trim()).filter { it.isNotBlank() }.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, i.id.hashCode(), antippen, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        NotificationManagerCompat.from(context).notify(i.id, ID_FRIST, b.build())
    }

    // ---------------- Abends: was morgen wichtig ist ----------------

    private fun abendZeit(tag: LocalDate): Instant =
        tag.atTime(einstellungen.abendZeit / 60, einstellungen.abendZeit % 60).atZone(zone).toInstant()

    private fun naechsterAbend(jetzt: Instant): Instant? {
        if (!einstellungen.abend || konto.familieId == null) return null
        val heute = jetzt.atZone(zone).toLocalDate()
        val schonGezeigt = speicher.getString(ABEND_GEZEIGT, null) == heute.toString()
        return if (!schonGezeigt && abendZeit(heute).isAfter(jetzt)) abendZeit(heute) else abendZeit(heute.plusDays(1))
    }

    private fun abendPruefen(d: Kalenderdaten, jetzt: Instant) {
        if (!einstellungen.abend || konto.familieId == null) return
        val heute = jetzt.atZone(zone).toLocalDate()
        if (speicher.getString(ABEND_GEZEIGT, null) == heute.toString()) return
        val zeit = abendZeit(heute)
        // Nur rund um die eingestellte Uhrzeit, nicht Stunden später nachholen
        if (jetzt.plusSeconds(30).isBefore(zeit) || jetzt.isAfter(zeit.plus(Duration.ofHours(3)))) return
        speicher.edit().putString(ABEND_GEZEIGT, heute.toString()).apply()
        abendZeigen(d, heute)
    }

    @SuppressLint("MissingPermission")
    private fun abendZeigen(d: Kalenderdaten, heute: LocalDate) {
        if (!erlaubt()) return
        val k = kalender ?: return
        val ich = d.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId }?.id
        // Ausgeschaltete Funktionen kommen im Hinweis nicht vor
        val aufgaben = if (einstellungen.an(Funktion.AUFGABEN)) k.aufgaben else emptyList()
        val essen = if (einstellungen.an(Funktion.ESSEN)) k.essen else emptyList()
        // Termine von morgen aus allen Familien auf dem Handy (z. B. Papiertonne), mit "nur meine"
        val morgen = heute.plusDays(1)
        val termine = alle.mapNotNull { q -> datenVon(q)?.let { q to it } }
            .flatMap { (q, dq) -> dq.am(morgen).filter(filter(dq, q.konto)) }
        val hinweise = Vorschau.hinweise(d.personen, aufgaben, k.haken, essen, heute, ich, termine, mitWochenvorschau = einstellungen.wochenvorschau)
        if (hinweise.isEmpty()) return
        val titel = Vorschau.titel(hinweise)
        val zeilen = hinweise.filter { it.text != titel }.map { it.zeile }
        val stil = NotificationCompat.InboxStyle().setBigContentTitle(titel)
        zeilen.take(7).forEach { stil.addLine(it) }
        if (zeilen.size > 7) stil.setSummaryText("und ${zeilen.size - 7} weitere")
        val b = NotificationCompat.Builder(context, KANAL_ABEND)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(titel)
            .setContentText(zeilen.firstOrNull() ?: hinweise.first().zeile)
            .setStyle(stil)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(oeffnen(null, heute.plusDays(1), ID_ABEND))
        NotificationManagerCompat.from(context).notify(ID_ABEND, b.build())
    }

    // ---------------- Sonntags: was nächste Woche ansteht ----------------

    private fun wochenvorschauZeit(tag: LocalDate): Instant =
        tag.atTime(einstellungen.wochenvorschauZeit / 60, einstellungen.wochenvorschauZeit % 60).atZone(zone).toInstant()

    private fun naechsteWochenvorschau(jetzt: Instant): Instant? {
        if (!einstellungen.wochenvorschau || konto.familieId == null) return null
        val heute = jetzt.atZone(zone).toLocalDate()
        val sonntag = heute.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val schonGezeigt = speicher.getString(WOCHE_GEZEIGT, null) == sonntag.toString()
        return wochenvorschauZeit(sonntag).takeIf { !schonGezeigt && it.isAfter(jetzt) } ?: wochenvorschauZeit(sonntag.plusWeeks(1))
    }

    private suspend fun wochenvorschauPruefen(jetzt: Instant) {
        if (!einstellungen.wochenvorschau || konto.familieId == null) return
        val heute = jetzt.atZone(zone).toLocalDate()
        if (heute.dayOfWeek != DayOfWeek.SUNDAY || speicher.getString(WOCHE_GEZEIGT, null) == heute.toString()) return
        val zeit = wochenvorschauZeit(heute)
        // Nur rund um die eingestellte Uhrzeit, nicht Stunden später nachholen
        if (jetzt.plusSeconds(30).isBefore(zeit) || jetzt.isAfter(zeit.plus(Duration.ofHours(3)))) return
        if (kalender?.let(::datenVon) == null) return
        speicher.edit().putString(WOCHE_GEZEIGT, heute.toString()).apply()
        wochenvorschauZeigen(heute)
    }

    /** Die Wochenvorschau für die Woche nach dem [sonntag] zeigen, wenn etwas ansteht. */
    @SuppressLint("MissingPermission")
    internal suspend fun wochenvorschauZeigen(sonntag: LocalDate) {
        if (!erlaubt()) return
        val k = kalender ?: return
        // Hat der Wecker die App gerade erst gestartet, kommen Feiertage und Ferien kurz nach den Terminen
        withTimeoutOrNull(2_000) { snapshotFlow { k.daten.besondere }.first { it !== BesondereTage.KEINE } }
        val d = datenVon(k) ?: return
        val ich = d.personen.firstOrNull { it.nutzer != null && it.nutzer == konto.nutzerId }?.id
        // Aus allen Familien auf dem Handy, mit „nur meine“; Geburtstage immer
        val quellen = alle.mapNotNull { q -> datenVon(q)?.let { it to filter(it, q.konto) } }
        val zeilen = Wochenvorschau.zeilen(
            sonntag,
            termineAm = { tag ->
                quellen.flatMap { (dq, f) -> dq.am(tag).filter { it.istGeburtstag || f(it) } }
                    .sortedWith(compareBy({ !it.ganztaegig }, { !it.istGeburtstag }, { it.von }))
            },
            besondere = d.besondere,
            aufgaben = if (einstellungen.an(Funktion.AUFGABEN)) k.aufgaben else emptyList(),
            haken = k.haken,
            personen = d.personen,
            essen = if (einstellungen.an(Funktion.ESSEN)) k.essen else emptyList(),
            ich = ich,
        )
        if (zeilen.isEmpty()) return
        val antippen = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.WOCHE, Wochenvorschau.montag(sonntag).toString())
        val b = NotificationCompat.Builder(context, KANAL_WOCHE)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setContentTitle(Wochenvorschau.titel(sonntag))
            .setContentText(zeilen.joinToString(" · "))
            // Fließtext statt InboxStyle: lange Zeilen brechen um, statt abgeschnitten zu werden
            .setStyle(NotificationCompat.BigTextStyle().bigText(zeilen.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, ID_WOCHE, antippen, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        NotificationManagerCompat.from(context).notify(ID_WOCHE, b.build())
    }

    // ---------------- Änderungen anderer ----------------

    /**
     * Neue, geänderte oder gelöschte Termine von anderen seit dem letzten Mal finden.
     * Zeitstempel kommen alle vom Server, die Uhr des Handys spielt keine Rolle.
     */
    fun aenderungenPruefen() {
        val sichtbar = kalender?.sichtbar == true
        for (q in alle) {
            aenderungenPruefen(q, sichtbar)
            zettelPruefen(q, sichtbar)
        }
    }

    private fun aenderungenPruefen(k: Kalender, sichtbar: Boolean) {
        val d = datenVon(k) ?: return
        val fam = k.konto.familieId ?: return
        val ich = k.konto.nutzerId
        // Merkpunkt je Familie (Hauptfamilie mit den alten Schlüsseln)
        val merkFamilie = Familien.name(MERK_FAMILIE, k.konto.platz)
        val merkpunkt = Familien.name(MERKPUNKT, k.konto.platz)
        if (speicher.getString(merkFamilie, null) != fam) {
            // Neue Familie: erst nach dem ersten Abgleich einen Merkpunkt setzen, nichts melden
            if (k.zuletzt == null) return
            speicher.edit().putString(merkFamilie, fam).putLong(merkpunkt, (alleGeaendert(d) ?: Instant.EPOCH).toEpochMilli()).apply()
            return
        }
        val merk = Instant.ofEpochMilli(speicher.getLong(merkpunkt, 0L))
        val alle = d.termine + d.papierkorb
        val neu = alle.filter { t -> t.geaendertAm?.isAfter(merk) == true && t.geaendertVon != null && t.geaendertVon != ich }
            .sortedBy { it.geaendertAm }
        val neuerMerk = alleGeaendert(d)?.let { maxOf(it, merk) } ?: merk
        speicher.edit().putLong(merkpunkt, neuerMerk.toEpochMilli()).apply()
        if (neu.isEmpty() || !einstellungen.aenderungen || sichtbar) return
        aenderungenZeigen(neu, d, k)
    }

    private fun alleGeaendert(d: Kalenderdaten): Instant? = (d.termine + d.papierkorb).mapNotNull { it.geaendertAm }.maxOrNull()

    private fun wer(t: Termin, d: Kalenderdaten, k: Konto): String =
        k.mitglieder.firstOrNull { it.id == t.geaendertVon }?.name?.ifBlank { null }
            ?: d.personen.firstOrNull { it.nutzer != null && it.nutzer == t.geaendertVon }?.name
            ?: k.bildschirme.firstOrNull { it.id == t.geaendertVon }?.let { "Bildschirm ${it.name}" }
            ?: "Jemand"

    private fun was(t: Termin): String = when {
        t.imPapierkorb -> "gelöscht"
        t.erstelltAm != null && t.geaendertAm != null && Duration.between(t.erstelltAm, t.geaendertAm).abs().seconds < 5 -> "eingetragen"
        else -> "geändert"
    }

    @SuppressLint("MissingPermission")
    private fun aenderungenZeigen(neu: List<Termin>, d: Kalenderdaten, q: Kalender) {
        val k = q.konto
        val fam = familieVon(q)?.let { "$it · " }.orEmpty()
        if (!erlaubt()) return
        val heute = LocalDate.now(zone)
        // Noch nicht angesehene Hinweise von vorher dazunehmen (eine Benachrichtigung, nicht viele)
        val alt = runCatching { JSONArray(speicher.getString(OFFENE_AENDERUNGEN, "[]")) }.getOrDefault(JSONArray())
        val zeilen = (0 until alt.length()).map { alt.getString(it) }.toMutableList()
        for (t in neu) {
            zeilen += fam + "${wer(t, d, k)}: ${t.titel} ${was(t)} · ${Texte.tag(t.beginn, heute)}" + (if (t.ganztaegig) "" else ", ${Texte.uhrzeit(t)}")
        }
        val behalten = zeilen.takeLast(20)
        speicher.edit().putString(OFFENE_AENDERUNGEN, JSONArray(behalten).toString()).apply()

        val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
        if (behalten.size == 1) {
            val t = neu.last()
            val text = fam + Texte.tagLang(t.beginn, heute).replaceFirstChar { it.uppercase() } +
                (if (t.ganztaegig) "" else ", ${Texte.uhrzeit(t)}")
            // „Papa hat Zahnarzt eingetragen“, darunter „Freitag, 19. Dez., 9:00 Uhr“
            b.setContentTitle("${wer(t, d, k)} hat ${t.titel.ifBlank { "einen Termin" }} ${was(t)}")
                .setContentText(text)
                .setContentIntent(oeffnen(t.id.takeIf { !t.imPapierkorb }, t.beginn, ID_AENDERUNGEN, k.platz))
        } else {
            val stil = NotificationCompat.InboxStyle().setBigContentTitle("${behalten.size} Änderungen im Kalender")
            behalten.takeLast(7).reversed().forEach { stil.addLine(it) }
            b.setContentTitle("${behalten.size} Änderungen im Kalender")
                .setContentText(behalten.last())
                .setStyle(stil)
                .setNumber(behalten.size)
                .setContentIntent(oeffnen(null, null, ID_AENDERUNGEN))
        }
        NotificationManagerCompat.from(context).notify(ID_AENDERUNGEN, b.build())
    }

    /** Neue Zettel an der Pinnwand von anderen seit dem letzten Mal. Geändertes meldet niemand. */
    private fun zettelPruefen(k: Kalender, sichtbar: Boolean) {
        val d = echteDaten(k) ?: return
        val fam = k.konto.familieId ?: return
        if (k.zuletzt == null) return
        val merkpunkt = Familien.name(MERK_ZETTEL, k.konto.platz)
        val neuester = k.zettel.mapNotNull { it.erstellt }.maxOrNull() ?: Instant.EPOCH
        val merk = speicher.getString(merkpunkt, null)?.split("|")?.takeIf { it.size == 2 && it[0] == fam }?.get(1)?.toLongOrNull()?.let(Instant::ofEpochMilli)
        val punkt = if (merk == null) neuester else maxOf(merk, neuester)
        if (punkt != merk) speicher.edit().putString(merkpunkt, "$fam|${punkt.toEpochMilli()}").apply()
        // Beim ersten Mal nur merken: was schon hängt, ist keine Neuigkeit
        if (merk == null || sichtbar || !einstellungen.aenderungen || !erlaubt()) return
        Pinnwand.neue(k.zettel, merk, k.konto.nutzerId, LocalDate.now(zone)).forEach { zettelZeigen(it, d, k) }
    }

    @SuppressLint("MissingPermission")
    private fun zettelZeigen(z: Zettel, d: Kalenderdaten, q: Kalender) {
        val wer = Pinnwand.name(z, d.personen) ?: q.konto.mitglieder.firstOrNull { it.id == z.von }?.name?.ifBlank { null }
        val titel = "Neuer Zettel" + (wer?.let { " von $it" } ?: "")
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.PLATZ, q.konto.platz)
            .putExtra(MainActivity.LISTE, MainActivity.LISTE_PINNWAND)
        val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentTitle(familieVon(q)?.let { "$it: $titel" } ?: titel)
            .setContentText(z.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(z.text))
            .setContentIntent(PendingIntent.getActivity(context, z.id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        NotificationManagerCompat.from(context).notify(z.id, ID_ZETTEL, b.build())
    }

    // ---------------- Kanäle ----------------

    /**
     * Jemand kann ab jetzt euren Kalender lesen (neues Mitglied oder Bildschirm). Das sagt die App immer, auch wenn Hinweise
     * auf Änderungen aus sind: So fällt auf, wenn jemand dabei ist, den niemand eingeladen hat.
     */
    @SuppressLint("MissingPermission")
    private fun neuDabeiZeigen(namen: List<String>, q: Kalender) {
        val andere = namen.distinct().filterNot { q.konto.selbstBestaetigt.remove(it) }
        if (andere.isEmpty() || !erlaubt()) return
        val wer = andere.joinToString(", ")
        val text = "Liest und nutzt jetzt euren Kalender. Unbekannt? Unter Einstellungen → Familie entfernen."
        val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentTitle(familieVon(q)?.let { "$it: $wer ist neu dabei" } ?: "$wer ist neu dabei")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(oeffnen(null, null, ID_NEU_DABEI))
        NotificationManagerCompat.from(context).notify(ID_NEU_DABEI, b.build())
    }

    /** Neue Antworten auf eigene Fragen und neue Abstimmungen der Familie, je Umfrage eine Benachrichtigung. */
    @SuppressLint("MissingPermission")
    private fun umfragenZeigen(neu: List<Umfragen.Neu>, q: Kalender) {
        if (!erlaubt() || !einstellungen.aenderungen || (q === kalender && q.sichtbar)) return
        for ((id, liste) in neu.groupBy { it.umfrage.id }) {
            val u = liste.first().umfrage
            val (titel, text) = Texte.umfrage(u, liste.mapNotNull { it.antwort }, q.daten)
            val i = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.PLATZ, q.konto.platz).putExtra(MainActivity.UMFRAGE, true)
                .putExtra(MainActivity.TERMIN, u.inhalt.event)
            (u.inhalt.tag ?: q.daten.termin(u.inhalt.event)?.beginn)?.let { i.putExtra(MainActivity.TAG, it.toString()) }
            val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
                .setSilent(einstellungen.istRuhezeit())
                .setSmallIcon(R.drawable.ic_benachrichtigung)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setAutoCancel(true)
                .setContentTitle(familieVon(q)?.let { "$it: $titel" } ?: titel)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(PendingIntent.getActivity(context, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            NotificationManagerCompat.from(context).notify(id, ID_UMFRAGE, b.build())
        }
    }

    /** Beim Ersteller: jemand hat eine Einladung eingelöst und wartet. Meldet jede Anfrage einmal, beantwortete verschwinden. */
    @SuppressLint("MissingPermission")
    private fun beitritteZeigen(wer: List<Beitritt>, q: Kalender) {
        val merker = Familien.name(BEITRITTE_GEMELDET, q.konto.platz)
        val gemeldet = speicher.getStringSet(merker, emptySet()).orEmpty()
        val jetzt = wer.map { it.id + it.seit }.toSet()
        if (jetzt == gemeldet) return
        val id = ID_BEITRITT + q.konto.platz
        if (wer.isEmpty()) NotificationManagerCompat.from(context).cancel(id)
        if (!erlaubt()) return // erst merken, wenn es wirklich gezeigt wurde
        speicher.edit().putStringSet(merker, jetzt).apply()
        if ((jetzt - gemeldet).isEmpty()) return
        val text = "Erst nach deiner Bestätigung ist der Kalender zu sehen. Antippen zum Bestätigen oder Ablehnen."
        val titel = moechteBeitreten(wer)
        val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentTitle(familieVon(q)?.let { "$it: $titel" } ?: titel)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(familieOeffnen(id, q.konto.platz))
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    /** Beim Eingeladenen: der Ersteller hat zugestimmt oder abgelehnt. */
    @SuppressLint("MissingPermission")
    private fun beitrittEntschieden(dabei: Boolean, familie: String, q: Kalender) {
        if (!erlaubt()) return
        val name = familie.ifBlank { "der Familie" }
        val text = if (dabei) "Deine Anfrage ist bestätigt. Antippen öffnet den Kalender." else "Frag am besten nach, wer dich eingeladen hat."
        val id = ID_BEITRITT + q.konto.platz
        val b = NotificationCompat.Builder(context, KANAL_AENDERUNG)
            .setSilent(einstellungen.istRuhezeit())
            .setSmallIcon(R.drawable.ic_benachrichtigung)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentTitle(if (dabei) "Du bist dabei: $name" else "Anfrage bei $name nicht bestätigt")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(oeffnen(null, null, id, q.konto.platz.takeIf { dabei }))
        NotificationManagerCompat.from(context).notify(id, b.build())
    }

    /** Antippen öffnet die Seite Familie. */
    private fun familieOeffnen(code: Int, platz: Int): PendingIntent {
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.PLATZ, platz)
            .putExtra(MainActivity.LISTE, MainActivity.LISTE_FAMILIE)
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun kanaeleAnlegen() {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(KANAL_ERINNERUNG, "Erinnerungen", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Erinnerungen an Termine, wie beim Termin eingestellt" },
                NotificationChannel(KANAL_AENDERUNG, "Änderungen in der Familie", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Wenn jemand einen Termin einträgt, ändert oder löscht oder beitreten möchte" },
                NotificationChannel(KANAL_MORGEN, "Morgenübersicht", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Morgens eine kurze Übersicht des Tages" },
                NotificationChannel(KANAL_ABEND, "Für morgen", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Abends kurz, was morgen ansteht: Termine, Geburtstage, Aufgaben, Essen" },
                NotificationChannel(KANAL_WOCHE, "Nächste Woche", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Sonntagabends kurz, was in der nächsten Woche ansteht" },
                NotificationChannel(KANAL_GEBURTSTAG, "Geburtstage", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Am Geburtstag morgens, mit Knopf „Gruß senden“" },
                NotificationChannel(KANAL_FRISTEN, "Fristen", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Rechtzeitig bevor etwas abläuft, zum Beispiel TÜV, Ausweis oder ein Vertrag" },
                NotificationChannel(KANAL_FESTE, "Grüße zu Festen", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "An Weihnachten, Ostern, Muttertag und anderen Festen, mit Knopf „Gruß senden“" },
            ),
        )
    }

    companion object {
        const val KANAL_ERINNERUNG = "erinnerungen"
        const val KANAL_AENDERUNG = "aenderungen"
        const val KANAL_MORGEN = "morgen"
        const val KANAL_ABEND = "abend"
        const val KANAL_WOCHE = "woche"
        const val KANAL_GEBURTSTAG = "geburtstage"
        const val KANAL_FESTE = "feste"
        const val KANAL_FRISTEN = "fristen"
        private const val ID_FRIST = 12
        private const val FRIST_STUNDE = 9
        private const val FRIST_BIS = 20
        /** Dazu kommt der Platz der Familie. */
        private const val FRISTEN_GEMELDET = "fristen_gemeldet"
        private const val ID_FEST = 9
        private const val FEST_STUNDE = 10
        private const val FEST_BIS = 18
        private const val FEST_GEZEIGT = "fest_gezeigt"
        private const val ID_GEBURTSTAG = 0x4000
        private const val GEBURTSTAG_STUNDE = 9
        private const val GEBURTSTAG_BIS = 20
        private const val GEBURTSTAG_GEZEIGT = "geburtstag_gezeigt"
        private const val ID_AENDERUNGEN = 2
        private const val ID_MORGEN = 3
        private const val ID_NEU_DABEI = 8
        private const val ID_ABEND = 4
        /** Dazu kommt der Platz der Familie. */
        private const val ID_BEITRITT = 0x3000
        private const val BEITRITTE_GEMELDET = "beitritte_gemeldet"
        internal const val ID_WOCHE = 10
        private const val ID_UMFRAGE = 11
        private const val ID_ZETTEL = 12
        private const val MERK_ZETTEL = "merk_zettel"
        private const val WOCHE_GEZEIGT = "woche_gezeigt"
        private const val ABEND_GEZEIGT = "abend_gezeigt"

        private const val ERINNERT_BIS = "erinnert_bis"
        private const val SCHLUMMERN = "schlummern"
        private const val MORGEN_GEZEIGT = "morgen_gezeigt"
        private const val MERKPUNKT = "merkpunkt"
        private const val MERK_FAMILIE = "merk_familie"
        private const val OFFENE_AENDERUNGEN = "offene_aenderungen"
    }
}
