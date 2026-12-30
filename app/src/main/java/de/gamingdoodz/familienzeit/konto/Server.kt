package de.gamingdoodz.familienzeit.konto

import de.gamingdoodz.familienzeit.BuildConfig

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Fehler vom Server (Status und deutscher Text) oder fehlende Verbindung (status = 0). */
class ServerFehler(val status: Int, text: String) : Exception(text) {
    val keineVerbindung: Boolean get() = status == 0
}

/** Kleiner Zugang zum FamilienZeit-Server (PocketBase), ohne Zusatzbibliothek. */
object Server {
    /** Adresse des Servers. Tests können einen eigenen Server angeben (Systemeigenschaft familienzeit.server). */
    private val STANDARD: String = System.getProperty("familienzeit.server")?.trimEnd('/')?.ifBlank { null } ?: BuildConfig.SERVER
    val ADRESSE: String get() = umleitung ?: STANDARD

    /** Nur für Tests: andere Adresse, z. B. eine unerreichbare, um „offline“ zu prüfen. */
    @Volatile internal var umleitung: String? = null

    suspend fun anfrage(
        methode: String,
        pfad: String,
        inhalt: JSONObject? = null,
        token: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val verbindung = try {
            (URL(ADRESSE + pfad).openConnection() as HttpURLConnection).apply {
                methodeSetzen(this, methode)
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", token)
                if (inhalt != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(inhalt.toString().toByteArray()) }
                }
            }
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        }
        try {
            val status = verbindung.responseCode
            val text = (if (status in 200..299) verbindung.inputStream else verbindung.errorStream)
                ?.bufferedReader()?.use { it.readText() }
                .orEmpty()
            // Listen (z. B. Antwort von /api/batch) stehen unter "liste"
            val json = when {
                text.isBlank() -> JSONObject()
                text.trimStart().startsWith("[") -> runCatching { JSONObject().put("liste", JSONArray(text)) }.getOrElse { JSONObject() }
                else -> runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            }
            if (status !in 200..299) throw ServerFehler(status, fehlerText(status, json))
            json
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        } finally {
            // Nicht disconnect(): Die Verbindung bleibt so für den nächsten Aufruf offen (kein neuer TLS-Handschlag,
            // spart Akku am Handy und Rechenzeit am Server). Gelesene Antworten sind schon geschlossen.
            runCatching { verbindung.errorStream?.close() }
        }
    }

    /** Eine Datei als Formular hochladen (PATCH, z. B. Foto einer Person). Antwort ist der neue Eintrag. */
    suspend fun hochladen(
        pfad: String,
        feld: String,
        dateiname: String,
        mime: String,
        inhalt: ByteArray,
        token: String,
    ): JSONObject = withContext(Dispatchers.IO) {
        val grenze = "----FamilienZeit" + System.nanoTime()
        val verbindung = try {
            (URL(ADRESSE + pfad).openConnection() as HttpURLConnection).apply {
                methodeSetzen(this, "PATCH")
                connectTimeout = 10_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", token)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$grenze")
                outputStream.use { o ->
                    o.write("--$grenze\r\nContent-Disposition: form-data; name=\"$feld\"; filename=\"$dateiname\"\r\nContent-Type: $mime\r\n\r\n".toByteArray())
                    o.write(inhalt)
                    o.write("\r\n--$grenze--\r\n".toByteArray())
                }
            }
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        }
        try {
            val status = verbindung.responseCode
            val text = (if (status in 200..299) verbindung.inputStream else verbindung.errorStream)
                ?.bufferedReader()?.use { it.readText() }
                .orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (status !in 200..299) throw ServerFehler(status, fehlerText(status, json))
            json
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        } finally {
            // Nicht disconnect(): Die Verbindung bleibt so für den nächsten Aufruf offen (kein neuer TLS-Handschlag,
            // spart Akku am Handy und Rechenzeit am Server). Gelesene Antworten sind schon geschlossen.
            runCatching { verbindung.errorStream?.close() }
        }
    }

    /** Datei holen (z. B. Foto). Null, wenn es sie nicht mehr gibt. */
    suspend fun datei(pfad: String): ByteArray? = withContext(Dispatchers.IO) {
        val verbindung = try {
            (URL(ADRESSE + pfad).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 30_000
            }
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        }
        try {
            val status = verbindung.responseCode
            when {
                status in 200..299 -> verbindung.inputStream.use { it.readBytes() }
                status == 404 || status == 403 || status == 400 -> null
                else -> throw ServerFehler(status, fehlerText(status, JSONObject()))
            }
        } catch (e: IOException) {
            throw ServerFehler(0, KEINE_VERBINDUNG)
        } finally {
            // Nicht disconnect(): Die Verbindung bleibt so für den nächsten Aufruf offen (kein neuer TLS-Handschlag,
            // spart Akku am Handy und Rechenzeit am Server). Gelesene Antworten sind schon geschlossen.
            runCatching { verbindung.errorStream?.close() }
        }
    }

    /**
     * Android kann PATCH. Die Java-Fassung auf dem PC (Tests) kennt es nicht: dort wird die Methode direkt gesetzt.
     */
    private fun methodeSetzen(v: HttpURLConnection, methode: String) {
        try {
            v.requestMethod = methode
        } catch (e: java.net.ProtocolException) {
            val feld = HttpURLConnection::class.java.getDeclaredField("method")
            feld.isAccessible = true
            feld.set(v, methode)
        }
    }

    fun kodiert(wert: String): String = URLEncoder.encode(wert, "UTF-8")

    private fun fehlerText(status: Int, json: JSONObject): String {
        val text = json.optString("message")
        return when {
            status == 429 -> "Das waren zu viele Versuche. Warte kurz und versuch es noch einmal."
            status >= 500 -> "Das geht gerade nicht. Versuch es später noch einmal."
            // Eigene Texte vom Server sind deutsch, PocketBase-Standardtexte englisch.
            text.isNotBlank() && ENGLISCH.none { text.contains(it) } -> text
            status == 401 || status == 403 -> "Das darfst du in dieser Familie nicht."
            status == 404 -> "Nicht gefunden."
            else -> "Das hat nicht geklappt."
        }
    }

    private val ENGLISCH = listOf(
        "Failed", "failed", "Something", "wasn't", "requested", "Missing", "missing", "Invalid", "invalid",
        "You ", "allowed", "Only ", "authorization", "token", "the ", "The ",
    )

    const val KEINE_VERBINDUNG = "Kein Internet."
}
