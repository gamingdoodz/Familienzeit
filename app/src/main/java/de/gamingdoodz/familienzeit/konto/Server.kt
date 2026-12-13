package de.gamingdoodz.familienzeit.konto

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
    const val ADRESSE = "https://familienzeit.valdrakor.duckdns.org"

    suspend fun anfrage(
        methode: String,
        pfad: String,
        inhalt: JSONObject? = null,
        token: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val verbindung = try {
            (URL(ADRESSE + pfad).openConnection() as HttpURLConnection).apply {
                requestMethod = methode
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
            verbindung.disconnect()
        }
    }

    fun kodiert(wert: String): String = URLEncoder.encode(wert, "UTF-8")

    private fun fehlerText(status: Int, json: JSONObject): String {
        val text = json.optString("message")
        return when {
            status == 429 -> "Zu viele Versuche. Bitte gleich noch mal."
            status >= 500 -> "Der Server hat gerade ein Problem. Bitte später noch mal."
            // Eigene Texte vom Server sind deutsch, PocketBase-Standardtexte englisch.
            text.isNotBlank() && ENGLISCH.none { text.contains(it) } -> text
            status == 401 || status == 403 -> "Dafür fehlt dir die Berechtigung."
            status == 404 -> "Nicht gefunden."
            else -> "Das hat nicht geklappt."
        }
    }

    private val ENGLISCH = listOf(
        "Failed", "failed", "Something", "wasn't", "requested", "Missing", "missing", "Invalid", "invalid",
        "You ", "allowed", "Only ", "authorization", "token", "the ", "The ",
    )

    const val KEINE_VERBINDUNG = "Keine Verbindung zum Internet."
}
