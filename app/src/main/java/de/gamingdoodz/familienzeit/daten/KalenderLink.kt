package de.gamingdoodz.familienzeit.daten

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Kalender-Link (iCal/ICS) einer anderen App einmal abholen: FamilyWall („iCal generieren“),
 * Cozi („Cozi-URL“), Apple iCloud („Öffentlicher Kalender“), Outlook („Kalender veröffentlichen“),
 * Google („Privatadresse im iCal-Format“). Geht direkt vom Handy zur anderen App, nicht über unseren Server.
 */
object KalenderLink {
    private val URL_IM_TEXT = Regex("(?:webcals?|https?)://[^\\s<>\"']+", RegexOption.IGNORE_CASE)
    private val KALENDERHAFT = Regex("webcal|\\.ics\\b|ical|calendar|kalender|cozi|familywall|/feed", RegexOption.IGNORE_CASE)

    /** Höchstens so groß darf der Kalender sein (sonst ist es kein Familienkalender). */
    private const val HOECHSTENS = 8 * 1024 * 1024

    /** Ersten Link aus einem Text, der nach Kalender aussieht (oder [jeder] Link). */
    fun finden(text: String, jeder: Boolean = false): String? =
        URL_IM_TEXT.findAll(text).map { it.value.trimEnd('.', ',', ')', ';', '>') }
            .firstOrNull { jeder || KALENDERHAFT.containsMatchIn(it) }

    /** webcal:// und http:// werden zu https://. Null, wenn es kein Link ist. */
    fun normalisieren(eingabe: String): String? {
        val t = eingabe.trim().trim('<', '>', '"', '\'')
        if (t.isEmpty() || t.any { it.isWhitespace() }) return finden(t, jeder = true)?.let(::normalisieren)
        val mitArt = if (!t.contains("://")) "https://$t" else t
        val url = when {
            mitArt.startsWith("webcals://", true) -> "https://" + mitArt.substring(10)
            mitArt.startsWith("webcal://", true) -> "https://" + mitArt.substring(9)
            mitArt.startsWith("http://", true) -> "https://" + mitArt.substring(7)
            mitArt.startsWith("https://", true) -> mitArt
            else -> return null
        }
        val host = runCatching { URL(url).host }.getOrNull() ?: return null
        return if (host.contains('.')) url else null
    }

    /** Fehler beim Abholen, mit einem Satz für die Familie. */
    class Fehler(val satz: String) : IOException(satz)

    /** Kalender abholen (blockiert, im Hintergrund aufrufen). Gibt den ICS-Text zurück. */
    fun laden(url: String): String {
        var adresse = normalisieren(url) ?: throw Fehler("Das ist kein Link. Er beginnt meist mit https:// oder webcal://.")
        repeat(5) {
            val v = try {
                (URL(adresse).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "text/calendar, text/plain;q=0.8, */*;q=0.5")
                    setRequestProperty("User-Agent", "FamilienZeit")
                }
            } catch (e: Exception) {
                throw Fehler("Der Link ließ sich nicht öffnen.")
            }
            try {
                val code = try {
                    v.responseCode
                } catch (e: IOException) {
                    throw Fehler("Keine Verbindung. Bist du online?")
                }
                when (code) {
                    in 300..399 -> {
                        val weiter = v.getHeaderField("Location") ?: throw Fehler("Der Link führt nirgendwohin.")
                        adresse = normalisieren(URL(URL(adresse), weiter).toString()) ?: throw Fehler("Der Link führt nirgendwohin.")
                        return@repeat
                    }
                    401, 403 -> throw Fehler("Der Link ist nicht freigegeben. Prüf in der anderen App, ob der Kalender geteilt ist.")
                    404, 410 -> throw Fehler("Den Kalender gibt es unter diesem Link nicht (mehr). Erzeug in der anderen App einen neuen Link.")
                    !in 200..299 -> throw Fehler("Die andere App antwortet gerade nicht ($code). Versuch es später noch einmal.")
                }
                val text = v.inputStream.use { ein ->
                    val puffer = java.io.ByteArrayOutputStream()
                    val stueck = ByteArray(16 * 1024)
                    while (true) {
                        val n = ein.read(stueck)
                        if (n < 0) break
                        puffer.write(stueck, 0, n)
                        if (puffer.size() > HOECHSTENS) throw Fehler("Der Kalender ist zu groß.")
                    }
                    puffer.toString(Charsets.UTF_8.name())
                }
                if (!Textliste.istKalender(text)) {
                    throw Fehler("Unter dem Link ist kein Kalender. Kopier den Link, den die App bei „iCal“ oder „Kalender teilen“ zeigt.")
                }
                return text
            } catch (e: Fehler) {
                throw e
            } catch (e: IOException) {
                throw Fehler("Die Verbindung ist abgebrochen. Versuch es noch einmal.")
            } finally {
                v.disconnect()
            }
        }
        throw Fehler("Der Link leitet zu oft weiter.")
    }
}
