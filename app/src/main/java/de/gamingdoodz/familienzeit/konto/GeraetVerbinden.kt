package de.gamingdoodz.familienzeit.konto

/**
 * Eine Person, mehrere Geräte (z. B. Handy und Tablet): Das zweite Gerät meldet sich mit demselben
 * Wiederherstellungscode an. Dann ist es dasselbe Konto, beide bleiben angemeldet, niemand steht doppelt in der Familie.
 *
 * Bequem per QR-Code: „Einstellungen → Konto und Geräte → Weiteres Gerät verbinden“ zeigt den Code als QR-Code,
 * das neue Gerät scannt ihn unter „Ich nutze FamilienZeit schon“. Absichtlich kein Link (https://…):
 * eine normale Kamera-App würde ihn sonst im Browser öffnen und den Code an eine Webseite schicken.
 */
object GeraetVerbinden {
    private const val VORSILBE = "FAMILIENZEIT-KONTO:"

    /** Inhalt des QR-Codes für [code] (lesbar oder ohne Striche). */
    fun qrText(code: String): String = VORSILBE + Wiederherstellungscode.bereinigen(code)

    /**
     * Wiederherstellungscode aus einem gescannten Text: unser QR-Code oder der nackte Code (24 Zeichen, auch mit Strichen).
     * Null für alles andere, z. B. eine Einladung.
     */
    fun codeAus(text: String): String? {
        val t = text.trim()
        val roh = if (t.startsWith(VORSILBE, ignoreCase = true)) t.substring(VORSILBE.length) else t
        // Nur Code-Zeichen, Striche und Leerzeichen: sonst ist es etwas anderes (Link, Satz …)
        if (roh.any { it != '-' && it != ' ' && it.uppercaseChar() !in Wiederherstellungscode.ZEICHEN }) return null
        val sauber = Wiederherstellungscode.bereinigen(roh)
        return sauber.takeIf { it.length == Wiederherstellungscode.LAENGE }
    }

    /** Gleicher Name, egal ob groß/klein oder mit Leerzeichen („ manfred“ = „Manfred“). Leere Namen zählen nie. */
    fun gleicherName(a: String, b: String): Boolean {
        fun n(s: String) = s.trim().replace(Regex("\\s+"), " ").lowercase()
        return n(a).isNotEmpty() && n(a) == n(b)
    }

    /** Andere Mitglieder mit demselben Namen wie [ich] (vielleicht dieselbe Person auf einem anderen Gerät). */
    fun namensgleiche(mitglieder: List<Mitglied>, ichId: String?, ich: String): List<Mitglied> =
        mitglieder.filter { it.id != ichId && gleicherName(it.name, ich) }
}
