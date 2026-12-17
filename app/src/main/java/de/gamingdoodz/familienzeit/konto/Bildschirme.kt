package de.gamingdoodz.familienzeit.konto

import android.net.Uri
import org.json.JSONObject

/**
 * Bildschirme verbinden: die Web-Oberfläche (https://…/web) auf PC, Tablet oder Wandbildschirm.
 *
 * Der Browser zeigt einen QR-Code mit https://…/k/CODE#FINGERABDRUCK. Das Handy (Erwachsene) fragt den Server, was
 * verbunden wird, prüft den Fingerabdruck des öffentlichen Schlüssels (steht nur im QR-Code, nie beim Server) und legt
 * das Bildschirm-Konto an (server/pb_hooks/bildschirm.pb.js). Den Familienschlüssel bekommt der Bildschirm danach wie
 * jedes neue Gerät beim nächsten Abgleich ([Tresor.nachAbgleich], „fehlen“). Trennen löscht das Konto, die Familie
 * wechselt dann den Schlüssel.
 */
object BildschirmCode {
    const val LAENGE = 8

    /** Code und Fingerabdruck aus "CODE", "ABCD-EFGH", "CODE#fp" oder einer ganzen URL. */
    fun aus(text: String?): Pair<String, String?>? {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return null
        val hex = Regex("^[0-9a-f]{16}$")
        var fp = t.substringAfter('#', "").lowercase().takeIf { hex.matches(it) }
        val vorne = t.substringBefore('#')
        val teile = when {
            vorne.contains("/k/") -> vorne.substringAfter("/k/").split('/')
            vorne.startsWith("familienzeit://k/") -> vorne.removePrefix("familienzeit://k/").split('/')
            else -> listOf(vorne)
        }
        if (fp == null) fp = teile.getOrNull(1)?.lowercase()?.takeIf { hex.matches(it) }
        val code = Wiederherstellungscode.bereinigen(teile[0])
        return if (code.length == LAENGE) code to fp else null
    }

    /** Aus einem geöffneten Link (App Link https://…/k/CODE#fp oder familienzeit://k/CODE), sonst null. */
    fun ausLink(uri: Uri?): String? {
        uri ?: return null
        val passt = (uri.scheme == "familienzeit" && uri.host == "k") ||
            (uri.scheme == "https" && uri.pathSegments.size >= 2 && uri.pathSegments[0] == "k")
        if (!passt) return null
        val (code, fp) = aus(uri.toString()) ?: return null
        return if (fp != null) "$code#$fp" else code
    }
}

/** Was der Server über den wartenden Bildschirm weiß. */
data class BildschirmInfo(val code: String, val geraet: String, val fingerabdruck: String)

suspend fun Konto.bildschirmInfo(code: String): BildschirmInfo {
    val j = anfrage("GET", "/api/familienzeit/bildschirm/info?code=${Server.kodiert(code)}")
    return BildschirmInfo(j.optString("code"), j.optString("geraet"), j.optString("fp"))
}

suspend fun Konto.bildschirmKoppeln(code: String, fingerabdruck: String?, name: String, nurAnsehen: Boolean) {
    val body = JSONObject().put("code", code).put("name", name.trim().take(40)).put("rolle", if (nurAnsehen) "kind" else "erwachsener")
    if (fingerabdruck != null) body.put("fp", fingerabdruck)
    anfrage("POST", "/api/familienzeit/bildschirm/koppeln", body)
    runCatching { mitgliederLaden() }
}

suspend fun Konto.bildschirmTrennen(b: Bildschirm) {
    anfrage("POST", "/api/familienzeit/bildschirm/trennen", JSONObject().put("user", b.id))
    bildschirme = bildschirme.filter { it.id != b.id }
}
