package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.konto.Verschluesselung
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Antwort auf „Kommst du?“. */
enum class Zusage(val wert: String, val titel: String) {
    JA("ja", "Ja"), VIELLEICHT("vielleicht", "Vielleicht"), NEIN("nein", "Nein");

    companion object {
        fun aus(wert: String?): Zusage? = entries.firstOrNull { it.wert == wert }
    }
}

/**
 * Das Geheimnis eines Links https://…/u#GEHEIMNIS und was daraus entsteht. Der Teil hinter dem # geht nie an den Server.
 * Gleiche Rechnung in server/pb_hooks/web/umfrage.js, beide immer zusammen ändern:
 * - [kennung]: daran findet der Server die Umfrage. Zurückrechnen lässt sie sich nicht.
 * - [schluessel]: verschließt Frage und Antworten, steht nirgends beim Server.
 */
object UmfrageGeheimnis {
    private const val LAENGE = 32
    private const val ZEICHEN = "abcdefghijklmnopqrstuvwxyz0123456789"
    private val zufall = SecureRandom()

    fun neu(): String = buildString { repeat(LAENGE) { append(ZEICHEN[zufall.nextInt(ZEICHEN.length)]) } }
    fun kennung(geheimnis: String): String = sha("FamilienZeit-Umfrage-Kennung:$geheimnis").joinToString("") { "%02x".format(it) }
    fun schluessel(geheimnis: String): ByteArray = sha("FamilienZeit-Umfrage-Schluessel:$geheimnis")
    fun adresse(geheimnis: String): String = "https://${BuildConfig.WEB_HOST}/u#$geheimnis"
    fun gueltig(geheimnis: String): Boolean = geheimnis.length in 26..64 && geheimnis.all { it in ZEICHEN }

    private fun sha(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
}

/** Eine mögliche Antwort beim Abstimmen: Text, Ort ([istOrt]) oder Tag, auf Wunsch mit Uhrzeit. */
data class Moeglichkeit(val id: String, val text: String, val tag: LocalDate? = null, val zeit: LocalTime? = null, val istOrt: Boolean = false)

/** Was gefragt wird. Liegt beim Server nur verschlossen. [zusage]: „Kommst du?“, sonst eine Abstimmung über [moeglich]. */
data class UmfrageInhalt(
    val zusage: Boolean,
    val von: String,
    /** Termin, um den es geht: Titel, Zeit in Worten und Ort. Leer bei Abstimmungen ohne Termin. */
    val titel: String = "",
    val wann: String = "",
    val ort: String = "",
    val frage: String = "",
    val moeglich: List<Moeglichkeit> = emptyList(),
    val mehrere: Boolean = false,
    /** Niemand sieht, wer was gewählt hat (nur Abstimmungen), siehe [Umfrage.ANONYM_AB]. */
    val anonym: Boolean = false,
    /** Ab dann zählen keine neuen Antworten mehr. */
    val schluss: Instant? = null,
    /** Für den Kalendereintrag des Gastes: Zeitpunkt, bei [ganztaegig] der Tag. [ende] ganztägig = erster Tag danach. */
    val beginn: String = "",
    val ende: String = "",
    val ganztaegig: Boolean = false,
    val event: String = "",
    /** Bei Serien: welcher Termin der Serie gemeint ist. */
    val tag: LocalDate? = null,
) {
    fun text(): String = JSONObject()
        .put("art", if (zusage) "zusage" else "wahl").put("von", von).put("titel", titel).put("wann", wann).put("ort", ort)
        .put("frage", frage)
        .put("optionen", JSONArray(moeglich.map { m ->
            JSONObject().put("id", m.id).put("text", m.text).apply {
                m.tag?.let { put("tag", if (m.zeit != null) it.atTime(m.zeit).toString() else it.toString()) }
                if (m.istOrt) put("ort", true)
            }
        }))
        .put("mehrere", mehrere).put("anonym", anonym).put("schluss", schluss?.toString().orEmpty())
        .put("beginn", beginn).put("ende", ende).put("ganz", ganztaegig)
        .put("event", event).put("tag", tag?.toString().orEmpty())
        .toString()

    companion object {
        fun aus(text: String?): UmfrageInhalt? = runCatching {
            val j = JSONObject(text!!)
            val optionen = j.optJSONArray("optionen") ?: JSONArray()
            UmfrageInhalt(
                zusage = j.getString("art") == "zusage",
                von = kurz(j.optString("von"), 40),
                titel = kurz(j.optString("titel"), 200),
                wann = kurz(j.optString("wann"), 200),
                ort = kurz(j.optString("ort"), 300),
                frage = kurz(j.optString("frage"), 200),
                moeglich = (0 until optionen.length()).map { i ->
                    val o = optionen.getJSONObject(i)
                    val tag = o.optString("tag")
                    val zeit = runCatching { LocalDateTime.parse(tag) }.getOrNull()
                    Moeglichkeit(
                        o.getString("id"), kurz(o.getString("text"), 100),
                        zeit?.toLocalDate() ?: runCatching { LocalDate.parse(tag) }.getOrNull(), zeit?.toLocalTime(), o.optBoolean("ort"),
                    )
                },
                mehrere = j.optBoolean("mehrere"),
                anonym = j.optBoolean("anonym") && j.getString("art") != "zusage",
                schluss = Umwandlung.zeit(j.optString("schluss")),
                beginn = j.optString("beginn"),
                ende = j.optString("ende"),
                ganztaegig = j.optBoolean("ganz"),
                event = j.optString("event"),
                tag = runCatching { LocalDate.parse(j.optString("tag")) }.getOrNull(),
            )
        }.getOrNull()

        /** Steuer- und Richtungszeichen raus (Texte von Gästen könnten sonst die Anzeige verdrehen), dann kürzen. */
        fun kurz(text: String, laenge: Int): String =
            text.replace(Regex("[\\u0000-\\u001f\\u007f-\\u009f\\u200b-\\u200f\\u202a-\\u202e\\u2066-\\u2069]+"), " ").trim().take(laenge)
    }
}

/** Eine Antwort. [user] leer = Gast über den Link; welches Familienmitglied geantwortet hat, sagt der Server. */
data class UmfrageAntwort(
    val id: String,
    val user: String,
    val name: String,
    val zusage: Zusage? = null,
    val anzahl: Int = 1,
    val nachricht: String = "",
    val wahl: Set<String> = emptySet(),
    val geaendert: Instant? = null,
) {
    val gast: Boolean get() = user.isEmpty()

    fun text(): String = JSONObject().put("name", name).apply {
        zusage?.let { put("wert", it.wert) }
        if (zusage == Zusage.JA) put("anzahl", anzahl)
        if (nachricht.isNotEmpty()) put("nachricht", nachricht)
        if (zusage == null) put("wahl", JSONArray(wahl.toList()))
    }.toString()

    companion object {
        fun aus(id: String, user: String, geaendert: Instant?, text: String?): UmfrageAntwort? = runCatching {
            val j = JSONObject(text!!)
            val wahl = j.optJSONArray("wahl") ?: JSONArray()
            UmfrageAntwort(
                id, user, UmfrageInhalt.kurz(j.optString("name"), 40),
                Zusage.aus(j.optString("wert")), j.optInt("anzahl", 1).coerceIn(1, HOECHSTENS_PERSONEN),
                UmfrageInhalt.kurz(j.optString("nachricht"), 200), (0 until wahl.length()).map { wahl.optString(it) }.toSet(), geaendert,
            )
        }.getOrNull()

        const val HOECHSTENS_PERSONEN = 20
    }
}

/** Eine Umfrage der Familie: Zu- und Absagen oder eine Abstimmung, mit den Antworten, die zählen. */
data class Umfrage(
    val id: String,
    /** Konto, das sie angelegt hat. */
    val user: String,
    val geheimnis: String,
    val inhalt: UmfrageInhalt,
    /** Der Link gilt für Gäste. */
    val aussen: Boolean = false,
    /** Gäste sehen die Antworten der anderen. */
    val zeigen: Boolean = false,
    /** Von Hand beendet. */
    val beendet: Boolean = false,
    val antworten: List<UmfrageAntwort> = emptyList(),
    /** Verschlossen mit dem jetzigen Familienschlüssel (sonst nach einem Schlüsselwechsel neu verschließen). */
    val aktuell: Boolean = true,
    /** Nur anonym: so viele haben abgestimmt. [antworten] ist leer, solange es weniger als [ANONYM_AB] sind. */
    val stimmen: Int = 0,
    /** Nur anonym: Dieses Konto hat schon abgestimmt. */
    val gestimmt: Boolean = false,
    /** Nur anonym: was auf diesem Handy gewählt wurde. Der Server verrät es nicht. */
    val eigeneWahl: Set<String>? = null,
) {
    val anonym: Boolean get() = inhalt.anonym

    /** Hat schon jemand geantwortet, dem gesagt wurde, dass es nur die Familie sieht? */
    val gaesteDa: Boolean get() = if (anonym) stimmen > 0 else antworten.any { it.gast }

    fun vorbei(jetzt: Instant = Instant.now()): Boolean = beendet || inhalt.schluss?.let { !it.isAfter(jetzt) } == true

    fun kommen(): Int = antworten.filter { it.zusage == Zusage.JA }.sumOf { it.anzahl }
    fun anzahl(z: Zusage): Int = if (z == Zusage.JA) kommen() else antworten.count { it.zusage == z }

    /** „4 kommen, 1 vielleicht, 2 nicht“, ohne Antworten leer. */
    fun ergebnis(): String = listOfNotNull(
        kommen().takeIf { it > 0 }?.let { if (it == 1) "1 kommt" else "$it kommen" },
        anzahl(Zusage.VIELLEICHT).takeIf { it > 0 }?.let { "$it vielleicht" },
        anzahl(Zusage.NEIN).takeIf { it > 0 }?.let { if (kommen() > 0 || anzahl(Zusage.VIELLEICHT) > 0) "$it nicht" else if (it == 1) "1 kommt nicht" else "$it kommen nicht" },
    ).joinToString(", ")

    fun stimmen(m: Moeglichkeit): List<UmfrageAntwort> = antworten.filter { m.id in it.wahl }

    /** Die eine Möglichkeit mit den meisten Stimmen, null bei Gleichstand oder ohne Stimmen. */
    fun vorn(): Moeglichkeit? {
        val nach = inhalt.moeglich.groupBy { stimmen(it).size }
        val meiste = nach.keys.maxOrNull()?.takeIf { it > 0 } ?: return null
        return nach.getValue(meiste).singleOrNull()
    }

    companion object {
        const val HOECHSTENS_MOEGLICH = 12

        /** Anonyme Ergebnisse erst ab so vielen Stimmen (gleich in server/pb_hooks/umfrage.js und web/umfrage.js). */
        const val ANONYM_AB = 3
        private const val TAGE_DANACH = 30L
        private const val OHNE_TERMIN_TAGE = 180L

        fun aad(id: String, feld: String) = "umfragen/$id/$feld"

        /** Unverschlossenes gilt nicht: so kann der Server nichts unterschieben. */
        private fun auf(k: ByteArray, aad: String, wert: String): String? =
            if (Verschluesselung.istVerschluesselt(wert)) Verschluesselung.entschluesseln(k, aad, wert) else null

        /** Zu diesem (angetippten) Termin gehörend, bei Serien nur zum selben Tag. */
        fun zumTermin(liste: List<Umfrage>, t: Termin): List<Umfrage> =
            liste.filter { it.inhalt.event == t.id && (t.wiederholung == null || it.inhalt.tag == t.beginn) }

        /**
         * Wann der Server alles löscht: am Ersten eines Monats, frühestens 30 Tage nach dem Termin. So grob, damit der
         * Server daran den Tag des Termins nicht ablesen kann.
         */
        fun bis(ende: LocalDate?, heute: LocalDate): Instant {
            val letzter = maxOf(ende ?: heute.plusDays(OHNE_TERMIN_TAGE - TAGE_DANACH), heute).coerceAtMost(heute.plusDays(3_600))
            return letzter.plusDays(TAGE_DANACH).withDayOfMonth(1).plusMonths(1).atStartOfDay(ZoneOffset.UTC).toInstant()
        }

        private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)
        private val uhr = DateTimeFormatter.ofPattern("H:mm", Locale.GERMAN)

        /** „Samstag, 12. Juli, 15:00 Uhr“ */
        fun wann(tag: LocalDate, zeit: LocalTime?): String = tagLang.format(tag) + zeit?.let { ", ${uhr.format(it)} Uhr" }.orEmpty()

        fun wann(t: Termin): String = when {
            t.mehrtaegig -> "${wann(t.beginn, t.von)} bis ${wann(t.ende, t.bis)}"
            t.von != null && t.bis != null -> "${tagLang.format(t.beginn)}, ${uhr.format(t.von)} bis ${uhr.format(t.bis)} Uhr"
            else -> wann(t.beginn, t.von)
        }

        /** Titel, Zeit und Ort des Termins in die Umfrage übernehmen ([t] ist das angetippte Vorkommen). */
        fun mitTermin(i: UmfrageInhalt, t: Termin, zone: ZoneId = ZoneId.systemDefault()): UmfrageInhalt = i.copy(
            titel = UmfrageInhalt.kurz(t.titel, 200),
            wann = wann(t),
            ort = UmfrageInhalt.kurz(t.ort.orEmpty(), 300),
            beginn = t.von?.let { t.beginn.atTime(it).atZone(zone).toInstant().toString() } ?: t.beginn.toString(),
            ende = if (t.von == null) t.ende.plusDays(1).toString() else t.bis?.let { t.ende.atTime(it).atZone(zone).toInstant().toString() }.orEmpty(),
            ganztaegig = t.von == null,
            event = t.id,
            tag = if (t.wiederholung != null) t.beginn else null,
        )

        /** Termin auf die gewählte Möglichkeit legen: neuer Tag (Uhrzeit nur, wenn dabei) oder neuer Ort. */
        fun uebernehmen(t: Termin, m: Moeglichkeit): Termin {
            val tag = m.tag ?: return t.copy(ort = m.text)
            val tage = ChronoUnit.DAYS.between(t.beginn, t.ende)
            if (m.zeit == null) return t.copy(beginn = tag, ende = tag.plusDays(tage))
            val von = tag.atTime(m.zeit)
            val bis = if (t.von != null && t.bis != null) von.plus(java.time.Duration.between(t.beginn.atTime(t.von), t.ende.atTime(t.bis))) else null
            return t.copy(beginn = tag, ende = bis?.toLocalDate() ?: tag, von = m.zeit, bis = bis?.toLocalTime())
        }

        /**
         * Antwort des Servers lesen. [link] öffnet den mit dem Familienschlüssel verschlossenen Link. Was sich nicht
         * öffnen lässt oder zu einem anderen Termin gehört als behauptet, fällt weg, ebenso Antworten nach dem Schluss.
         * Eine anonyme Abstimmung, die der Server nicht als anonym führt, auch: dort stünden die Konten dabei.
         * [eigene]: Wahl auf diesem Handy bei anonymen Abstimmungen.
         */
        fun lesen(antwort: JSONObject, link: (id: String, wert: String) -> String?, aktuell: (id: String, wert: String) -> Boolean = { _, _ -> true }, eigene: (id: String) -> Set<String>? = { null }): List<Umfrage> {
            val liste = antwort.optJSONArray("umfragen") ?: return emptyList()
            return (0 until liste.length()).mapNotNull { liste.optJSONObject(it) }.mapNotNull { j ->
                val id = j.optString("id")
                val geheimnis = link(id, j.optString("link"))?.takeIf(UmfrageGeheimnis::gueltig) ?: return@mapNotNull null
                val k = UmfrageGeheimnis.schluessel(geheimnis)
                val inhalt = UmfrageInhalt.aus(auf(k, aad(id, "inhalt"), j.optString("inhalt"))) ?: return@mapNotNull null
                if (inhalt.event != j.optString("event") || inhalt.anonym != j.optBoolean("anonym")) return@mapNotNull null
                val antworten = j.optJSONArray("antworten") ?: JSONArray()
                Umfrage(
                    id, j.optString("user"), geheimnis, inhalt, j.optBoolean("aussen"), j.optBoolean("zeigen"), j.optBoolean("beendet"),
                    (0 until antworten.length()).mapNotNull { antworten.optJSONObject(it) }.mapNotNull { a ->
                        UmfrageAntwort.aus(
                            a.optString("id"), a.optString("user"), Umwandlung.zeit(a.optString("updated")),
                            auf(k, aad(id, "antwort"), a.optString("inhalt")),
                        )
                    }.map { a -> if (inhalt.anonym) a.copy(id = "", user = "", name = "", geaendert = null) else a }.filter { a -> inhalt.schluss == null || a.geaendert == null || a.geaendert.isBefore(inhalt.schluss) },
                    aktuell(id, j.optString("link")),
                    stimmen = j.optInt("stimmen"), gestimmt = j.optBoolean("gestimmt"), eigeneWahl = if (inhalt.anonym) eigene(id) else null,
                )
            }
        }
    }
}
