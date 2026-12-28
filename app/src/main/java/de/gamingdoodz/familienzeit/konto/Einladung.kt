package de.gamingdoodz.familienzeit.konto

import android.net.Uri
import org.json.JSONObject
import java.time.Instant

/** Eine Einladung des Erstellers: Code gilt einmal und 48 Stunden. */
data class Einladung(
    val id: String,
    val code: String,
    val rolle: Rolle,
    val bis: Instant,
    val benutztAm: Instant?,
    val benutztVon: String?,
) {
    val offen: Boolean get() = benutztAm == null && bis.isAfter(Instant.now())
    val link: String get() = EinladungsCode.link(code)
    val lesbar: String get() = EinladungsCode.lesbar(code)

    companion object {
        fun aus(j: JSONObject) = Einladung(
            id = j.getString("id"),
            code = j.optString("code"),
            rolle = Rolle.aus(j.optString("role")) ?: Rolle.ERWACHSENER,
            bis = zeit(j.optString("expires")) ?: Instant.now(),
            benutztAm = zeit(j.optString("used_at")),
            benutztVon = j.optString("used_by").ifBlank { null },
        )
    }
}

/** Was man vor dem Beitreten sieht: wer lädt in welche Familie ein. */
data class EinladungsVorschau(
    val familie: String,
    val von: String,
    val rolle: Rolle,
    val mitglieder: Int,
    val bis: Instant?,
    /** Der Ersteller muss den Beitritt danach noch bestätigen. */
    val bestaetigen: Boolean = false,
) {
    companion object {
        fun aus(j: JSONObject) = EinladungsVorschau(
            bestaetigen = j.optBoolean("bestaetigen"),
            familie = j.optString("familie"),
            von = j.optString("von"),
            rolle = Rolle.aus(j.optString("rolle")) ?: Rolle.ERWACHSENER,
            mitglieder = j.optInt("mitglieder"),
            bis = zeit(j.optString("bis")),
        )
    }
}

/** Code und Link: https://…/e/ABCD2345 öffnet die App (oder die Einladungsseite). */
object EinladungsCode {
    const val LAENGE = 8
    private val IM_LINK = Regex("/e/([A-Za-z0-9-]{8,9})")

    fun link(code: String) = "${Server.ADRESSE}/e/$code"
    fun lesbar(code: String) = if (code.length == LAENGE) code.take(4) + "-" + code.drop(4) else code

    /** Code aus einem eingefügten Text: Link, „ABCD-2345“ oder ganze Nachricht. */
    fun aus(text: String): String {
        IM_LINK.find(text)?.let { return Wiederherstellungscode.bereinigen(it.groupValues[1]).take(LAENGE) }
        // Ganze Nachricht ohne Link: den Code in der Form ABCD-2345 suchen
        if (text.trim().length > 9) {
            Regex("\\b[A-Z2-9]{4}-[A-Z2-9]{4}\\b").find(text)?.let { return Wiederherstellungscode.bereinigen(it.value) }
        }
        return Wiederherstellungscode.bereinigen(text).take(LAENGE)
    }

    /** Code aus einem geöffneten Link (App Link oder familienzeit://e/CODE), sonst null. */
    fun ausLink(uri: Uri?): String? {
        uri ?: return null
        val roh = when {
            uri.scheme == "familienzeit" && uri.host == "e" -> uri.pathSegments.firstOrNull()
            uri.scheme == "https" && uri.pathSegments.size >= 2 && uri.pathSegments[0] == "e" -> uri.pathSegments[1]
            else -> null
        } ?: return null
        return Wiederherstellungscode.bereinigen(roh).takeIf { it.length == LAENGE }
    }
}

/** PocketBase-Zeit „2026-12-15 19:00:00.000Z“ lesen. */
internal fun zeit(text: String?): Instant? =
    text?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it.replace(' ', 'T')) }.getOrNull() }
