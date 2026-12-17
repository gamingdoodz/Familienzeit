package de.gamingdoodz.familienzeit.konto

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Ende-zu-Ende-Verschlüsselung, nur Bausteine aus Android/Java (keine Zusatzbibliothek).
 *
 * - Jede Familie hat einen Familienschlüssel (256 Bit, AES-GCM). Ihn kennen nur die Handys der Familie.
 * - Felder werden einzeln verschlüsselt: `fz1:` + Base64(Nonce 12 Byte + Geheimtext mit Prüfsumme).
 *   Zusatzdaten (AAD) = Sammlung, Eintrag und Feld: der Server kann Geheimtexte nicht zwischen Einträgen vertauschen.
 * - Weitergabe an ein anderes Handy: ECDH P-256 mit Einmal-Schlüssel, daraus per HKDF der Schlüssel zum Einpacken.
 * - Wiederherstellung: zusätzlich eine Kopie, verschlossen mit einem Schlüssel aus dem Wiederherstellungscode (PBKDF2).
 * - Das Passwort fürs Anmelden am Server wird aus dem Code abgeleitet ([anmeldePasswort]), damit der Server
 *   den Code selbst nie zu sehen bekommt und daraus keinen Schlüssel rechnen kann.
 */
object Verschluesselung {
    const val PRAEFIX = "fz1:"
    private val DATEI_KOPF = byteArrayOf('F'.code.toByte(), 'Z'.code.toByte(), '1'.code.toByte(), 0)
    private const val NONCE = 12
    private const val TAG_BITS = 128
    private const val RUNDEN = 120_000
    private val zufall = SecureRandom()
    private val b64 = Base64.getEncoder().withoutPadding()
    private val b64auf = Base64.getDecoder()

    // ---------------- Familienschlüssel ----------------

    fun neuerSchluessel(): ByteArray = ByteArray(32).also(zufall::nextBytes)

    /** Kennung des Schlüssels (nicht geheim): die Handys erkennen daran, ob sie den richtigen haben. */
    fun schluesselId(k: ByteArray): String = hex(sha256("FamilienZeit-Schluessel-Id".toByteArray() + k)).take(16)

    fun istVerschluesselt(wert: String?): Boolean = wert != null && wert.startsWith(PRAEFIX)

    /** Text verschlüsseln. Leerer Text bleibt leer (der Server prüft Pflichtfelder sonst falsch). */
    fun verschluesseln(k: ByteArray, aad: String, text: String): String {
        if (text.isEmpty()) return ""
        return PRAEFIX + b64.encodeToString(gcm(k, aad.toByteArray(), text.toByteArray(Charsets.UTF_8)))
    }

    /** Text entschlüsseln. Unverschlüsseltes kommt unverändert zurück (ältere Einträge), Kaputtes als null. */
    fun entschluesseln(k: ByteArray, aad: String, wert: String): String? {
        if (!istVerschluesselt(wert)) return wert
        return runCatching {
            String(gcmAuf(k, aad.toByteArray(), b64auf.decode(wert.substring(PRAEFIX.length))), Charsets.UTF_8)
        }.getOrNull()
    }

    fun aad(coll: String, id: String, feld: String) = "$coll/$id/$feld"

    // ---------------- Dateien (Fotos) ----------------

    fun dateiVerschluesseln(k: ByteArray, aad: String, inhalt: ByteArray): ByteArray = DATEI_KOPF + gcm(k, aad.toByteArray(), inhalt)

    fun istVerschluesselteDatei(inhalt: ByteArray): Boolean =
        inhalt.size > DATEI_KOPF.size + NONCE && inhalt.copyOfRange(0, DATEI_KOPF.size).contentEquals(DATEI_KOPF)

    /** Unverschlüsselte Dateien kommen unverändert zurück, kaputte als null. */
    fun dateiEntschluesseln(k: ByteArray, aad: String, inhalt: ByteArray): ByteArray? {
        if (!istVerschluesselteDatei(inhalt)) return inhalt
        return runCatching { gcmAuf(k, aad.toByteArray(), inhalt.copyOfRange(DATEI_KOPF.size, inhalt.size)) }.getOrNull()
    }

    // ---------------- Schlüsselpaar des Handys ----------------

    /** Neues Schlüsselpaar: (privat PKCS#8, öffentlich X.509), beides Base64. */
    fun schluesselpaar(): Pair<String, String> {
        val g = KeyPairGenerator.getInstance("EC")
        g.initialize(ECGenParameterSpec("secp256r1"), zufall)
        val p = g.generateKeyPair()
        return b64.encodeToString(p.private.encoded) to b64.encodeToString(p.public.encoded)
    }

    /** Fingerabdruck eines öffentlichen Schlüssels (so prüft auch der Server, für wen eine Kopie gilt). */
    fun fingerabdruck(oeffentlich: String): String = hex(sha256(oeffentlich.toByteArray())).take(16)

    /** Familienschlüssel für ein Handy einpacken: „öffentlicher Einmal-Schlüssel.Geheimtext“. */
    fun einpacken(k: ByteArray, empfaenger: String, aad: String): String {
        val g = KeyPairGenerator.getInstance("EC")
        g.initialize(ECGenParameterSpec("secp256r1"), zufall)
        val einmal = g.generateKeyPair()
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(einmal.private)
        ka.doPhase(oeffentlicherSchluessel(empfaenger), true)
        val hk = hkdf(ka.generateSecret(), "FamilienZeit-Einpacken")
        return b64.encodeToString(einmal.public.encoded) + "." + b64.encodeToString(gcm(hk, aad.toByteArray(), k))
    }

    fun auspacken(inhalt: String, privat: String, aad: String): ByteArray? = runCatching {
        val (pub, geheim) = inhalt.split('.').let { it[0] to it[1] }
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(b64auf.decode(privat))))
        ka.doPhase(oeffentlicherSchluessel(pub), true)
        val hk = hkdf(ka.generateSecret(), "FamilienZeit-Einpacken")
        gcmAuf(hk, aad.toByteArray(), b64auf.decode(geheim)).takeIf { it.size == 32 }
    }.getOrNull()

    private fun oeffentlicherSchluessel(b: String) = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(b64auf.decode(b)))

    // ---------------- Wiederherstellungscode ----------------

    /** Schlüssel aus dem Wiederherstellungscode (Hauptkonto). Dauert absichtlich etwas (PBKDF2). */
    fun codeSchluessel(kennung: String, passwort: String): ByteArray {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passwort.toCharArray(), "FamilienZeit-Tresor:$kennung".toByteArray(), RUNDEN, 256)
        return f.generateSecret(spec).encoded
    }

    fun mitCodeEinpacken(k: ByteArray, codeSchluessel: ByteArray, aad: String): String = b64.encodeToString(gcm(codeSchluessel, aad.toByteArray(), k))

    fun mitCodeAuspacken(inhalt: String, codeSchluessel: ByteArray, aad: String): ByteArray? =
        runCatching { gcmAuf(codeSchluessel, aad.toByteArray(), b64auf.decode(inhalt)).takeIf { it.size == 32 } }.getOrNull()

    /**
     * Passwort fürs Anmelden am Server, abgeleitet aus dem Passwort im Wiederherstellungscode.
     * HMAC-SHA256 über "anmelden", je Byte ein Code-Zeichen (gleiche Rechnung in server/pb_hooks/lib.js).
     */
    fun anmeldePasswort(passwort: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passwort.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val roh = mac.doFinal("anmelden".toByteArray(Charsets.UTF_8))
        val z = Wiederherstellungscode.ZEICHEN
        return buildString { for (i in 0 until 16) append(z[(roh[i].toInt() and 0xff) % z.length]) }
    }

    // ---------------- intern ----------------

    private fun gcm(k: ByteArray, aad: ByteArray, klar: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE).also(zufall::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        c.updateAAD(aad)
        return nonce + c.doFinal(klar)
    }

    private fun gcmAuf(k: ByteArray, aad: ByteArray, daten: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(TAG_BITS, daten, 0, NONCE))
        c.updateAAD(aad)
        return c.doFinal(daten, NONCE, daten.size - NONCE)
    }

    private fun hkdf(geheim: ByteArray, info: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = mac.doFinal(geheim)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        return mac.doFinal(info.toByteArray() + byteArrayOf(1))
    }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b)
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun base64(b: ByteArray): String = b64.encodeToString(b)
    fun ausBase64(s: String): ByteArray? = runCatching { b64auf.decode(s) }.getOrNull()
}
