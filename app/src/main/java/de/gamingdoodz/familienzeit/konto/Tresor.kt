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
 * 5. Hat jemand die Familie verlassen (entfernt, selbst gegangen, Konto gelöscht), meldet der Server `wechsel`: das erste
 *    Handy (kein Kind) erzeugt einen neuen Familienschlüssel und gibt ihn an alle weiter. Alte Schlüssel bleiben auf dem
 *    Handy ([alteSchluessel]), bis alles mit dem neuen Schlüssel neu verschlüsselt ist.
 *
 * Dem Server vertraut das Handy dabei möglichst wenig: War die Familie einmal verschlüsselt, bleibt sie es, auch wenn der
 * Server etwas anderes meldet. Den Schlüssel bekommt nur, wer sichtbar in der Mitgliederliste steht, und kommt jemand dazu,
 * sagt die App es ([Ergebnis.neuDabei]).
 *
 * Ein gerade erzeugter Schlüssel wird vor der Anfrage beim Server zurückgelegt ([NEU]): geht die Antwort verloren,
 * obwohl der Server ihn übernommen hat, findet das Handy ihn beim nächsten Mal wieder.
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

    /** [neuDabei]: Namen, denen dieses Handy gerade zum ersten Mal den Schlüssel gegeben hat (neue Mitglieder, Bildschirme). */
    data class Ergebnis(val stand: Stand, val allesNeuHolen: Boolean = false, val neuDabei: List<String> = emptyList())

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

    /**
     * Stufe der Verschlüsselung laut Server: 2 = auch Personen, Fälligkeiten und wer eingetragen hat gehen verschlüsselt raus
     * (sobald alle in der Familie eine App haben, die das kann), sonst 1.
     */
    fun stufe(familie: String): Int = speicher.getInt(STUFE + familie, 1)

    /** Frühere Schlüssel der Familie (vor einem Schlüsselwechsel), neuester zuerst. Zum Lesen von noch nicht neu Verschlüsseltem. */
    fun alteSchluessel(familie: String): List<ByteArray> =
        speicher.getString(ALT + familie, "").orEmpty().split(",").filter { it.isNotEmpty() }.mapNotNull { runCatching { Verschluesselung.ausBase64(it) }.getOrNull() }

    // ---------------- Einzelne Texte (Abo-Links) ----------------

    /** Text mit dem Familienschlüssel verschließen. Noch unverschlüsselte Familie: lesbar, Schlüssel fehlt noch: null. */
    fun textVerschliessen(familie: String, aad: String, text: String): String? = when (stand(familie)) {
        Stand.OFFEN -> text
        Stand.BEREIT -> Verschluesselung.verschluesseln(schluessel(familie)!!, aad, text)
        Stand.WARTET -> null
    }

    /** Text öffnen, auch wenn er noch mit einem früheren Schlüssel der Familie verschlossen ist. null = geht nicht. */
    fun textOeffnen(familie: String, aad: String, wert: String): String? {
        if (!Verschluesselung.istVerschluesselt(wert)) return wert
        return (listOfNotNull(schluessel(familie)) + alteSchluessel(familie)).firstNotNullOfOrNull { Verschluesselung.entschluesseln(it, aad, wert) }
    }

    /** Ist der Text mit dem jetzigen Familienschlüssel verschlossen? */
    fun mitJetzigem(familie: String, aad: String, wert: String): Boolean =
        schluessel(familie)?.let { Verschluesselung.istVerschluesselt(wert) && Verschluesselung.entschluesseln(it, aad, wert) != null } == true

    /** Abo-Links von früher sind umgestellt (einmal je Familie, siehe AboKopie). */
    fun aboUmgestellt(familie: String): Boolean = speicher.getBoolean(ABO + familie, false)
    fun aboUmstellungFertig(familie: String) {
        if (!aboUmgestellt(familie)) speicher.edit().putBoolean(ABO + familie, true).apply()
    }

    /**
     * Schlüssel anderer Familien vergessen (Familie verlassen, entfernt, gewechselt). Wer gesperrt ist, behält den bisherigen:
     * Neues liest er nicht (die Familie hat dann einen anderen), aber nach dem Entsperren gehen seine Abo-Links weiter.
     */
    fun nurBehalten(familien: Collection<String>) {
        val e = speicher.edit()
        for (k in speicher.all.keys) {
            if (PRO_FAMILIE.any { k.startsWith(it) } && familien.none { k.endsWith(it) }) e.remove(k)
        }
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
        val erwachsen = konto.rolle != null && konto.rolle != Rolle.KIND
        // Zurückgelegter Schlüssel, den der Server übernommen hat (Antwort ging verloren)
        val zurueck = speicher.getString(NEU + familie, null)?.let { runCatching { Verschluesselung.ausBase64(it) }.getOrNull() }
        val bisher = speicher.getString(SCHLUESSEL + familie, null)?.let { runCatching { Verschluesselung.ausBase64(it) }.getOrNull() }
        if (zurueck != null && id.isNotEmpty() && Verschluesselung.schluesselId(zurueck) == id && bisher?.let(Verschluesselung::schluesselId) != id) {
            merken(familie, zurueck)
            neu = true
        }
        if (id.isEmpty()) {
            if (lage.optBoolean("alle") && pubDa && erwachsen) {
                // War die Familie schon verschlüsselt (z. B. alte Sicherung am Server zurückgespielt): gleicher Schlüssel weiter
                val k = bisher ?: Verschluesselung.neuerSchluessel()
                val kid = Verschluesselung.schluesselId(k)
                zuruecklegen(familie, k)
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
            if (id.isEmpty() && bisher != null) return Ergebnis(Stand.WARTET) // nie zurück zu lesbar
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

        // Jemand hat die Familie verlassen: neuen Schlüssel erzeugen (der Server löscht dabei alle eingepackten Schlüssel)
        if (lage.optBoolean("wechsel") && erwachsen) {
            val k2 = Verschluesselung.neuerSchluessel()
            val kid2 = Verschluesselung.schluesselId(k2)
            zuruecklegen(familie, k2)
            val gilt = runCatching {
                konto.anfrage("POST", "/api/familienzeit/tresor/wechsel", JSONObject().put("alt", id).put("neu", kid2))
            }.getOrNull()?.optString("id").orEmpty()
            if (gilt == kid2) merken(familie, k2)
            else if (gilt.isNotEmpty() && gilt != id) speicher.edit().putString(ID + familie, gilt).apply()
            // So oder so: die Lage hat sich geändert. Neu holen (Weitergabe an alle, alles neu verschlüsseln).
            if (gilt.isNotEmpty() && gilt != id) return Ergebnis(if (gilt == kid2) Stand.BEREIT else Stand.WARTET, allesNeuHolen = gilt == kid2)
        }

        // Stufe 2 beginnt: einmal alles holen, dann schicken die Handys das noch Lesbare verschlüsselt zurück
        if (lage.optInt("stufe", 1) > stufe(familie)) {
            speicher.edit().putInt(STUFE + familie, lage.optInt("stufe", 1)).commit()
            neu = true
        }

        // Weitergeben an Handys der Familie, die noch keinen Schlüssel haben
        val fehlen = lage.optJSONArray("fehlen")
        val neuDabei = mutableListOf<String>()
        // Wer beim letzten Mal schon dabei war (null = dieses Handy merkt es sich erst ab jetzt)
        val bekannt = speicher.getStringSet(BEKANNT + familie, null)
        fun name(user: String): String? =
            konto.mitglieder.firstOrNull { it.id == user }?.name ?: konto.bildschirme.firstOrNull { it.id == user }?.let { "Bildschirm ${it.name}" }
        if (fehlen != null) for (i in 0 until fehlen.length()) {
            val f = fehlen.optJSONObject(i) ?: continue
            val user = f.optString("user").ifEmpty { continue }
            val pub = f.optString("pub").ifEmpty { continue }
            // Nur an sichtbare Mitglieder: steht jemand auch nach dem Auffrischen nicht in der Liste, gibt es keinen Schlüssel
            if (user != ich && name(user) == null) runCatching { konto.mitgliederLaden() }
            if (user != ich && name(user) == null) continue
            runCatching {
                konto.anfrage(
                    "POST", "/api/collections/schluessel/records",
                    JSONObject().put("family", familie).put("user", user).put("art", "geraet")
                        .put("fuer", Verschluesselung.fingerabdruck(pub))
                        .put("inhalt", Verschluesselung.einpacken(k, pub, "$familie/$user")),
                )
            }.onSuccess { if (bekannt != null && user != ich && user !in bekannt) neuDabei += name(user)?.ifBlank { null } ?: "Jemand" }
        }
        val alleBekannt = (konto.mitglieder.map { it.id } + konto.bildschirme.map { it.id }).toSet()
        if (alleBekannt.isNotEmpty() && alleBekannt != bekannt) speicher.edit().putStringSet(BEKANNT + familie, alleBekannt).apply()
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
        return Ergebnis(Stand.BEREIT, allesNeuHolen = neu, neuDabei = neuDabei)
    }

    private fun merken(familie: String, k: ByteArray) {
        val e = speicher.edit()
        // Bisheriger Schlüssel wandert zu den alten (höchstens drei)
        val bisher = speicher.getString(SCHLUESSEL + familie, null)
        if (bisher != null && bisher != Verschluesselung.base64(k)) {
            val alte = (listOf(bisher) + speicher.getString(ALT + familie, "").orEmpty().split(",")).filter { it.isNotEmpty() }.distinct().take(3)
            e.putString(ALT + familie, alte.joinToString(","))
        }
        e.putString(SCHLUESSEL + familie, Verschluesselung.base64(k))
            .putString(ID + familie, Verschluesselung.schluesselId(k))
            .remove(NEU + familie)
            .commit()
    }

    private fun zuruecklegen(familie: String, k: ByteArray) {
        speicher.edit().putString(NEU + familie, Verschluesselung.base64(k)).commit()
    }

    /**
     * Schlüssel aus dem Wiederherstellungscode (dauert etwas, darum gemerkt, gebunden an den Code: nach einem neuen
     * Code entsteht ein neuer). Gilt der Code hier nicht mehr (anderswo erneuert), gibt es keinen.
     */
    private fun codeSchluessel(): ByteArray? {
        val (kennung, passwort) = konto.codeZugang() ?: return null
        val merk = CODE + kennung + "_" + Verschluesselung.schluesselId(passwort.toByteArray(Charsets.UTF_8))
        speicher.getString(merk, null)?.let(Verschluesselung::ausBase64)?.let { return it }
        val k = Verschluesselung.codeSchluessel(kennung, passwort)
        val e = speicher.edit()
        for (alt in speicher.all.keys) if (alt.startsWith(CODE)) e.remove(alt)
        e.putString(merk, Verschluesselung.base64(k)).apply()
        return k
    }

    private companion object {
        const val ID = "id_"
        const val SCHLUESSEL = "k_"
        const val CODE = "code_"
        const val ALT = "alt_"
        const val NEU = "neu_"
        const val STUFE = "stufe_"
        const val ABO = "abo_"
        const val BEKANNT = "bekannt_"
        val PRO_FAMILIE = listOf(ID, SCHLUESSEL, ALT, NEU, STUFE, ABO, BEKANNT)
    }
}
