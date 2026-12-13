package de.gamingdoodz.familienzeit.konto

import java.security.SecureRandom

/**
 * Gerätekonto ohne Anmeldung: Kennung (8 Zeichen) und Passwort (16 Zeichen) sind zufällig.
 * Zusammen ergeben sie den Wiederherstellungscode, z. B. ABCD-EFGH-JKLM-NPQR-STUV-WXYZ.
 * Zeichen ohne 0/O und 1/I, damit man sie gut abschreiben und vorlesen kann (wie bei Einladungen).
 */
object Wiederherstellungscode {
    const val ZEICHEN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val LAENGE = 24
    private const val KENNUNG = 8
    private val zufall = SecureRandom()

    fun zufaellig(anzahl: Int): String = buildString { repeat(anzahl) { append(ZEICHEN[zufall.nextInt(ZEICHEN.length)]) } }

    fun neueKennung() = zufaellig(KENNUNG)
    fun neuesPasswort() = zufaellig(LAENGE - KENNUNG)

    fun email(kennung: String) = kennung.lowercase() + "@geraet.invalid"

    /** Nur erlaubte Zeichen, groß, ohne Striche und Leerzeichen. */
    fun bereinigen(eingabe: String): String = eingabe.uppercase().filter { it in ZEICHEN }

    fun zusammensetzen(kennung: String, passwort: String) = kennung + passwort

    fun zerlegen(code: String): Pair<String, String>? {
        val sauber = bereinigen(code)
        if (sauber.length != LAENGE) return null
        return sauber.take(KENNUNG) to sauber.drop(KENNUNG)
    }

    /** Für die Anzeige in Vierergruppen. */
    fun lesbar(code: String) = code.chunked(4).joinToString("-")
}
