package de.gamingdoodz.familienzeit.daten

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Das Geheimnis eines Abo-Links (steht nur in seiner Adresse) und was daraus entsteht. Gleiche Rechnung in
 * server/pb_hooks/abogeheimnis.js:
 * - [kennung]: steht beim Server, daran erkennt er den Link. Zurückrechnen lässt sie sich nicht.
 * - Schlüssel: steht nirgends. Damit verschließt das Handy die Kopie der Termine ([verschliessen]). Der Server kann sie
 *   nur öffnen, während ein Kalender den Link gerade aufruft.
 */
object AboGeheimnis {
    private const val LAENGE = 40
    private const val ZEICHEN = "abcdefghijklmnopqrstuvwxyz0123456789"
    private const val NONCE = 12
    private val zufall = SecureRandom()

    fun neu(): String = buildString { repeat(LAENGE) { append(ZEICHEN[zufall.nextInt(ZEICHEN.length)]) } }

    /** Aus der Adresse https://…/abo/GEHEIMNIS.ics, sonst null. */
    fun ausAdresse(url: String): String? =
        url.substringAfter("/abo/", "").removeSuffix(".ics").takeIf { g -> g.length in 32..64 && g.all { it in ZEICHEN } }

    fun kennung(geheimnis: String): String = hex(sha256("FamilienZeit-Abo-Kennung:$geheimnis"))

    private fun schluessel(geheimnis: String): ByteArray = hex(sha256("FamilienZeit-Abo-Schluessel:$geheimnis")).take(32).toByteArray()

    /** AES-256-GCM, Base64(Nonce + Geheimtext): das Format, das PocketBase öffnen kann. */
    fun verschliessen(geheimnis: String, text: String): String {
        val nonce = ByteArray(NONCE).also(zufall::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(schluessel(geheimnis), "AES"), GCMParameterSpec(128, nonce))
        return Base64.getEncoder().encodeToString(nonce + c.doFinal(text.toByteArray(Charsets.UTF_8)))
    }

    /** Prüfwert der Kopie („hat sich etwas geändert?“). Mit dem Geheimnis gerechnet, damit er dem Server nichts verrät. */
    fun pruefwert(geheimnis: String, text: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(schluessel(geheimnis), "HmacSHA256"))
        return hex(mac.doFinal(text.toByteArray(Charsets.UTF_8))).take(32)
    }

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
