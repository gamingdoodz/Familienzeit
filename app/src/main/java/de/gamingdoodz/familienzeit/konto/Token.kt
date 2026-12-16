package de.gamingdoodz.familienzeit.konto

import org.json.JSONObject
import java.util.Base64

/** Kleine Hilfe für den Token von PocketBase (JWT): Läuft er bald ab? */
object Token {
    /** Ablauf (Sekunden seit 1970) aus dem Token, oder null wenn er nicht lesbar ist. */
    fun ablauf(token: String): Long? = runCatching {
        val teil = token.split('.').getOrNull(1) ?: return null
        val json = String(Base64.getUrlDecoder().decode(teil.trimEnd('=')), Charsets.UTF_8)
        JSONObject(json).optLong("exp").takeIf { it > 0 }
    }.getOrNull()

    /** Noch mindestens einen Tag gültig? Sonst lieber neu anmelden, bevor er mitten im Abgleich abläuft. */
    fun gueltig(token: String, jetztSekunden: Long = System.currentTimeMillis() / 1000): Boolean {
        val exp = ablauf(token) ?: return false
        return exp - jetztSekunden > 24 * 3600
    }
}
