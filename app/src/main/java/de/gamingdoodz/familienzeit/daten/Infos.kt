package de.gamingdoodz.familienzeit.daten

import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import org.json.JSONObject

/** Eine wichtige Info der Familie (`infos` auf dem Server): Kinderarzt, Kita, WLAN, Notiz. */
data class Info(
    val id: String,
    val titel: String,
    /** Telefonnummer, wie eingetippt. Leer = keine. */
    val telefon: String = "",
    /** Freier Text: Adresse, Sprechzeiten, Kundennummer … */
    val notiz: String = "",
    /** Emoji, leer = nach Stichwort. */
    val symbol: String = "",
    /** Oben angeheftet. */
    val oben: Boolean = false,
    val von: String? = null,
    /** Läuft ab am …, mit Erinnerung vorher ([Fristen]). */
    val frist: Frist? = null,
)

/** Feste Nummer, die überall in Deutschland gilt. */
data class Notruf(val titel: String, val nummer: String, val bild: String)

/**
 * Regeln für die wichtigen Infos ohne Oberfläche: Sortierung, Symbol, Nummer zum Wählen.
 * Getestet in InfosTest.
 */
object Infos {
    /** Bundesweite Nummern, immer da und nicht änderbar. */
    val NOTRUFE = listOf(
        Notruf("Notruf (Feuerwehr, Rettung)", "112", "🚑"),
        Notruf("Polizei", "110", "🚓"),
        Notruf("Ärztlicher Bereitschaftsdienst", "116117", "🩺"),
    )

    /** Vorschläge für eine leere Liste. */
    val VORSCHLAEGE = listOf("Kinderarzt", "Kita", "Schule", "Hausarzt", "Zahnarzt", "Babysitter", "WLAN", "Krankenkasse")

    /** Angeheftete zuerst, dann nach Titel. */
    fun sortiert(liste: List<Info>): List<Info> =
        liste.sortedWith(compareByDescending<Info> { it.oben }.thenBy { Einkauf.schluessel(it.titel) })

    /** Suche in Titel, Telefon und Notiz (Groß/klein und Umlaute egal). */
    fun suchen(liste: List<Info>, frage: String): List<Info> {
        val woerter = frage.split(Regex("\\s+")).map(Einkauf::schluessel).filter { it.isNotBlank() }
        if (woerter.isEmpty()) return liste
        return liste.filter { i ->
            val text = Einkauf.schluessel(i.titel + " " + i.notiz) + " " + nurZiffern(i.telefon)
            woerter.all { it in text }
        }.sortedBy { i -> !Suche.amAnfang(woerter, listOf(NormalText(i.titel), NormalText(i.notiz), NormalText(nurZiffern(i.telefon)))) }
    }

    /** Nummer zum Wählen: nur Ziffern und ein führendes Plus. Leer, wenn keine Ziffern drin sind. */
    fun waehlbar(telefon: String): String {
        val t = telefon.trim()
        val ziffern = nurZiffern(t)
        if (ziffern.isEmpty()) return ""
        return if (t.startsWith("+")) "+$ziffern" else ziffern
    }

    private fun nurZiffern(t: String) = t.filter { it.isDigit() }

    /** Bild zur Info: gewähltes Symbol, Emoji im Titel, nach Stichwort, sonst eine Pinnnadel. */
    fun bild(i: Info): String = i.symbol.ifBlank { null } ?: Bildwahl.emoji(i.titel)?.takeIf { Bildsymbole.kennt(it) } ?: stichwort(i.titel + " " + i.notiz.take(40))

    fun titelOhneBild(i: Info): String = Bildwahl.ohneEmoji(i.titel).ifBlank { i.titel }

    private val STICHWOERTER = listOf(
        "kinderarzt" to "🩺", "zahnarzt" to "🦷", "kieferorth" to "🦷", "tierarzt" to "🐾", "arzt" to "🩺", "praxis" to "🩺",
        "klinik" to "🏥", "krankenhaus" to "🏥", "apotheke" to "💊", "hebamme" to "🤱", "kita" to "🧸", "kindergarten" to "🧸",
        "krippe" to "🧸", "tagesmutter" to "🧸", "hort" to "🏫", "schule" to "🏫", "lehrer" to "🏫", "babysitter" to "👧",
        "oma" to "👵", "opa" to "👴", "wlan" to "📶", "wifi" to "📶", "internet" to "📶", "kasse" to "💳", "versicherung" to "📄",
        "tuev" to "🚗", "hauptuntersuchung" to "🚗", "fuehrerschein" to "🚗", "ausweis" to "📄", "reisepass" to "📄", "vertrag" to "📄",
        "bank" to "🏦", "vermieter" to "🏠", "hausmeister" to "🔧", "handwerker" to "🔧", "notfall" to "🚨", "gift" to "☠️",
        "verein" to "⚽", "training" to "⚽", "musik" to "🎵", "taxi" to "🚕", "auto" to "🚗", "werkstatt" to "🔧",
        "muell" to "🗑️", "abfall" to "🗑️", "passwort" to "🔑", "schluessel" to "🔑", "nachbar" to "🏡", "geburtstag" to "🎂",
        "allergie" to "⚠️", "impf" to "💉", "blutgruppe" to "🩸", "groesse" to "📏", "schuh" to "👟", "kleid" to "👕",
    )

    private fun stichwort(text: String): String {
        val n = Einkauf.schluessel(text)
        return STICHWOERTER.firstOrNull { (k, _) -> n.contains(k) }?.second ?: "📌"
    }

    // ---------------- Server ↔ App ----------------

    fun info(j: JSONObject): Info = Info(
        id = j.getString("id"),
        titel = j.optString("title"),
        telefon = j.optString("phone"),
        notiz = j.optString("note"),
        symbol = j.optString("symbol"),
        oben = j.optBoolean("pinned"),
        von = j.optString("created_by").ifBlank { null },
        frist = Fristen.lesen(j.optString("frist")),
    )

    fun felder(i: Info): JSONObject = JSONObject()
        .put("title", i.titel.trim().take(120))
        .put("phone", i.telefon.trim().take(40))
        .put("note", i.notiz.trim().take(2000))
        .put("symbol", i.symbol.trim().take(16))
        .put("pinned", i.oben)
        .put("frist", Fristen.text(i.frist))
}
