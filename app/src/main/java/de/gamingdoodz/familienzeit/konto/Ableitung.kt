package de.gamingdoodz.familienzeit.konto

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Zugänge für weitere Familien. Jede weitere Familie hat auf dem Server ein eigenes, unsichtbares Gerätekonto
 * (so bleibt am Server alles beim Alten: ein Konto ist in höchstens einer Familie). Kennung und Passwort dieser
 * Konten werden aus dem Passwort des Hauptkontos abgeleitet. Darum holt der eine Wiederherstellungscode alle
 * Familien auf ein neues Handy, und die Löschseite im Web findet sie auch (gleiche Rechnung in server/pb_hooks/lib.js).
 */
object Ableitung {
    /** Höchstens so viele weitere Familien (Platz 1 bis 4). */
    const val GROESSTER_PLATZ = 4

    /** Kennung (8) und Passwort (16) für Platz [nr] (ab 1). HMAC-SHA256 über "familie-<nr>", Schlüssel = Hauptpasswort. */
    fun zugang(hauptPasswort: String, nr: Int): Pair<String, String> {
        require(nr >= 1)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hauptPasswort.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val roh = mac.doFinal("familie-$nr".toByteArray(Charsets.UTF_8))
        val z = Wiederherstellungscode.ZEICHEN
        val text = buildString { for (i in 0 until Wiederherstellungscode.LAENGE) append(z[(roh[i].toInt() and 0xff) % z.length]) }
        return text.take(8) to text.drop(8)
    }
}
