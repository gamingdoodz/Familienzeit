package de.gamingdoodz.familienzeit.konto

import android.content.Context
import org.json.JSONObject

/**
 * Der Familienschlüssel auf diesem Handy (Ende-zu-Ende-Verschlüsselung, Bausteine in [Verschluesselung]).
 *
 * Ablauf, jedes Mal nach dem Abgleich-Aufruf ([nachAbgleich], der Server schickt die Lage mit):
 * 1. Der öffentliche Schlüssel dieses Handys steht am Konto (daran sieht man auch: dieses Handy hat die neue App).
 * 2. Ist die Familie noch nicht verschlüsselt und haben alle die neue App, erzeugt das erste Handy (kein Kind) den
 *    Familienschlüssel. Danach verschlüsselt jedes Handy, was es noch lesbar beim Server findet.
 * 3. Wer den Schlüssel hat, packt ihn für jedes Handy der Familie ein, das noch keinen hat (neue Mitglieder, neue Handys),
 *    und legt eine Kopie an, die nur der eigene Wiederherstellungscode öffnet (für ein neues Handy).
 * 4. Wer ihn noch nicht hat, wartet: Daten werden dann weder geholt noch gesendet, bis jemand aus der Familie die App öffnet.
 */
class Tresor(context: Context, private val konto: Konto) {
    private val speicher = context.getSharedPreferences(Familien.name("tresor", konto.platz), Context.MODE_PRIVATE)

    enum class Stand {
        /** Familie noch nicht verschlüsselt (alte Apps in der Familie oder älterer Server). */
        OFFEN,
        /** Verschlüsselt, Schlüssel ist da. */
        BEREIT,
        /** Verschlüsselt, Schlüssel fehlt noch: warten, bis ihn jemand aus der Familie weitergibt. */
        WARTET,
    }

    data class Ergebnis(val stand: Stand, val allesNeuHolen: Boolean = false)

    /** Ist die Familie (laut letztem Abgleich) verschlüsselt? */
    fun verschluesselt(familie: String): Boolean = speicher.getString(ID + familie, "").orEmpty().isNotEmpty()

    /** Der Familienschlüssel, wenn er zur Kennung der Familie passt. */
    fun schluessel(familie: String): ByteArray? {
        val id = speicher.getString(ID + familie, "").orEmpty().ifEmpty { return null }
        val k = speicher.getString(SCHLUESSEL + familie, null)?.let(Verschluesselung::ausBase64) ?: return null
        return k.takeIf { Verschluesselung.schluesselId(it) == id }
    }

    fun stand(familie: String): Stand = when {
        !verschluesselt(familie) -> Stand.OFFEN
        schluessel(familie) != null -> Stand.BEREIT
        else -> Stand.WARTET
    }

    /** Schlüssel anderer Familien vergessen (Familie verlassen, entfernt, gewechselt). */
    fun nurBehalten(familie: String?) {
        val e = speicher.edit()
        for (k in speicher.all.keys) if ((k.startsWith(ID) || k.startsWith(SCHLUESSEL)) && familie?.let { k.endsWith(it) } != true) e.remove(k)
        e.apply()
    }

    /** Lage vom Server verarbeiten. [lage] null = älterer Server ohne Verschlüsselung. */
    suspend fun nachAbgleich(familie: String, lage: JSONObject?): Ergebnis {
        if (lage == null) return Ergebnis(stand(familie))
        val ich = konto.nutzerId ?: return Ergebnis(stand(familie))
        val (privat, oeffentlich) = konto.schluesselpaar()
        var pubDa = lage.optString("pub") == oeffentlich
        if (!pubDa) {
            pubDa = runCatching {
                konto.anfrage("PATCH", "/api/collections/users/records/$ich", JSONObject().put("pub", oeffentlich))
            }.isSuccess
        }

        var id = lage.optString("id")
        var neu = false
        if (id.isEmpty()) {
            if (lage.optBoolean("alle") && pubDa && konto.rolle != null && konto.rolle != Rolle.KIND) {
                val k = Verschluesselung.neuerSchluessel()
                val kid = Verschluesselung.schluesselId(k)
                val antwort = runCatching {
                    konto.anfrage("POST", "/api/familienzeit/tresor/start", JSONObject().put("id", kid))
                }.getOrNull()
                val gilt = antwort?.optString("id").orEmpty()
                if (gilt == kid) {
                    merken(familie, k)
                    neu = true // alles beim Server ist noch lesbar: einmal alles holen, dann verschlüsselt zurückschicken
                }
                id = gilt
            }
            if (id.isEmpty()) {
                speicher.edit().putString(ID + familie, "").apply()
                return Ergebnis(Stand.OFFEN)
            }
        }
        speicher.edit().putString(ID + familie, id).apply()

        val meine = lage.optJSONArray("meine")
        var k = schluessel(familie)
        if (k == null && meine != null) {
            val fp = Verschluesselung.fingerabdruck(oeffentlich)
            for (i in 0 until meine.length()) {
                val m = meine.optJSONObject(i) ?: continue
                val kandidat = when (m.optString("art")) {
                    "geraet" -> if (m.optString("fuer") == fp) Verschluesselung.auspacken(m.optString("inhalt"), privat, "$familie/$ich") else null
                    "code" -> if (m.optString("fuer") == id) codeSchluessel()?.let { Verschluesselung.mitCodeAuspacken(m.optString("inhalt"), it, "$familie/$ich/code") } else null
                    else -> null
                }
                if (kandidat != null && Verschluesselung.schluesselId(kandidat) == id) {
                    merken(familie, kandidat)
                    k = kandidat
                    break
                }
            }
        }
        if (k == null) return Ergebnis(Stand.WARTET)

        // Weitergeben an Handys der Familie, die noch keinen Schlüssel haben
        val fehlen = lage.optJSONArray("fehlen")
        if (fehlen != null) for (i in 0 until fehlen.length()) {
            val f = fehlen.optJSONObject(i) ?: continue
            val user = f.optString("user").ifEmpty { continue }
            val pub = f.optString("pub").ifEmpty { continue }
            runCatching {
                konto.anfrage(
                    "POST", "/api/collections/schluessel/records",
                    JSONObject().put("family", familie).put("user", user).put("art", "geraet")
                        .put("fuer", Verschluesselung.fingerabdruck(pub))
                        .put("inhalt", Verschluesselung.einpacken(k, pub, "$familie/$user")),
                )
            }
        }
        // Kopie für den Wiederherstellungscode
        val codeDa = meine != null && (0 until meine.length()).any { meine.optJSONObject(it)?.let { m -> m.optString("art") == "code" && m.optString("fuer") == id } == true }
        if (!codeDa) {
            codeSchluessel()?.let { csk ->
                runCatching {
                    konto.anfrage(
                        "POST", "/api/collections/schluessel/records",
                        JSONObject().put("family", familie).put("user", ich).put("art", "code").put("fuer", id)
                            .put("inhalt", Verschluesselung.mitCodeEinpacken(k, csk, "$familie/$ich/code")),
                    )
                }
            }
        }
        return Ergebnis(Stand.BEREIT, allesNeuHolen = neu)
    }

    private fun merken(familie: String, k: ByteArray) {
        speicher.edit()
            .putString(SCHLUESSEL + familie, Verschluesselung.base64(k))
            .putString(ID + familie, Verschluesselung.schluesselId(k))
            .commit()
    }

    /** Schlüssel aus dem Wiederherstellungscode (dauert etwas, darum gemerkt, gebunden an die Kennung). */
    private fun codeSchluessel(): ByteArray? {
        val (kennung, passwort) = konto.codeZugang() ?: return null
        speicher.getString(CODE + kennung, null)?.let(Verschluesselung::ausBase64)?.let { return it }
        val k = Verschluesselung.codeSchluessel(kennung, passwort)
        speicher.edit().putString(CODE + kennung, Verschluesselung.base64(k)).apply()
        return k
    }

    private companion object {
        const val ID = "id_"
        const val SCHLUESSEL = "k_"
        const val CODE = "code_"
    }
}
