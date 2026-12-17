package de.gamingdoodz.familienzeit.daten

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/**
 * Vorlage für einen häufigen Termin, z. B. Turnen oder Kita abholen. Gilt für die ganze Familie
 * (`templates` auf dem Server). Alles außer dem Titel ist freiwillig: ohne feste Uhrzeit bleibt beim
 * Übernehmen die Uhrzeit des Entwurfs, nur die Länge kommt aus der Vorlage.
 */
data class Vorlage(
    val id: String,
    val titel: String,
    /** Emoji. Leer = passendes Symbol zum Titel ([Vorlagen.symbolFuer]). */
    val symbol: String = "",
    /** Feste Anfangszeit, oder null. */
    val von: LocalTime? = null,
    val dauerMin: Int = 60,
    val ganztaegig: Boolean = false,
    val personen: List<String> = emptyList(),
    val bringt: String? = null,
    val holtAb: String? = null,
    val ort: String? = null,
    val notiz: String? = null,
    val wiederholung: Wiederholung? = null,
    val erinnerungen: List<Int> = listOf(Entwurf.ERINNERUNG_UHRZEIT),
    val sortierung: Int = 0,
    /** Kein gespeicherter Eintrag, sondern ein Vorschlag aus häufigen Terminen. */
    val vorschlag: Boolean = false,
) {
    /** Was im runden Bild steht. */
    val zeichen: String get() = symbol.ifBlank { Vorlagen.symbolFuer(titel) }

    /**
     * Vorlage auf einen Entwurf legen. Der Tag bleibt, alles andere kommt aus der Vorlage
     * (Personen und Ort nur, wenn die Vorlage welche hat).
     */
    fun aufTermin(t: Termin): Termin {
        var neu = t.copy(titel = titel)
        neu = if (ganztaegig) {
            Entwurf.ganztaegig(neu, true)
        } else {
            val start = von ?: neu.von ?: LocalTime.of(10, 0)
            Entwurf.laenge(Entwurf.beginnZeit(Entwurf.ganztaegig(neu, false, start), start), Duration.ofMinutes(dauerMin.coerceIn(5, 24 * 60).toLong()))
        }
        return neu.copy(
            personen = personen.ifEmpty { neu.personen },
            bringt = bringt ?: neu.bringt,
            holtAb = holtAb ?: neu.holtAb,
            ort = ort ?: neu.ort,
            notiz = notiz ?: neu.notiz,
            wiederholung = wiederholung,
            erinnerungen = erinnerungen,
        )
    }

    /** Als Termin am [tag] (zum Bearbeiten mit den Bausteinen des Termin-Formulars). */
    fun alsTermin(tag: LocalDate): Termin {
        val start = von ?: LocalTime.of(10, 0)
        val probe = Termin(id = "", titel = titel, beginn = tag, von = start, bis = start.plusHours(1))
        return aufTermin(probe)
    }

    companion object {
        /** Neue Vorlage aus einem Termin (Datum fällt weg, Uhrzeit bleibt auf Wunsch). */
        fun aus(t: Termin, id: String = "", symbol: String = "", mitUhrzeit: Boolean = true): Vorlage = Vorlage(
            id = id,
            titel = t.titel.trim(),
            symbol = symbol,
            von = if (mitUhrzeit) t.von else null,
            dauerMin = if (t.ganztaegig) 60 else Entwurf.dauer(t).toMinutes().toInt().coerceIn(5, 24 * 60),
            ganztaegig = t.ganztaegig,
            personen = t.personen,
            bringt = t.bringt,
            holtAb = t.holtAb,
            ort = t.ort?.trim()?.ifBlank { null },
            notiz = t.notiz?.trim()?.ifBlank { null },
            wiederholung = t.wiederholung,
            erinnerungen = t.erinnerungen,
        )
    }
}

/** Hilfen rund um Vorlagen: Vorschläge aus dem Kalender, passende Vorlage zu einem Titel, Symbole. */
object Vorlagen {
    /** Kleinbuchstaben ohne Satzzeichen und doppelte Leerzeichen, zum Vergleichen von Titeln. */
    fun schluessel(titel: String): String =
        titel.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    /**
     * Vorschläge: Titel, die mindestens zweimal im Kalender stehen (eine Serie zählt dreifach)
     * und noch keine Vorlage haben. Werte vom jüngsten dieser Termine. Häufigste zuerst.
     * Nicht dabei: Jährliches (Geburtstage, Jahrestage, auch übernommene, die als einzelne
     * ganztägige Termine je Jahr vorliegen) und Termine anderer Familien auf diesem Handy.
     */
    fun vorschlaege(termine: List<Termin>, vorlagen: List<Vorlage>, hoechstens: Int = 6): List<Vorlage> {
        val schon = vorlagen.map { schluessel(it.titel) }.toSet()
        return termine
            .filter {
                it.geburtstagVon == null && it.familie == null && !it.imPapierkorb && it.titel.isNotBlank() &&
                    it.wiederholung != Wiederholung.JAEHRLICH
            }
            .groupBy { schluessel(it.titel) }
            .filterKeys { it.isNotBlank() && it !in schon }
            .filterValues { liste -> !einmalImJahr(liste) }
            .map { (k, liste) -> Triple(k, liste.sumOf { if (it.wiederholung != null) 3L else 1L }, liste.maxBy { it.beginn }) }
            .filter { it.second >= 2 }
            .sortedWith(compareByDescending<Triple<String, Long, Termin>> { it.second }.thenBy { it.first })
            .take(hoechstens)
            .map { (k, _, t) -> Vorlage.aus(t, id = "vorschlag:$k").copy(wiederholung = null, vorschlag = true) }
    }

    /** Ganztägig und höchstens einmal pro Jahr: so sehen Geburtstage aus, die aus einem anderen Kalender übernommen wurden. */
    private fun einmalImJahr(liste: List<Termin>): Boolean =
        liste.all { it.ganztaegig && it.wiederholung == null } &&
            liste.groupBy { it.beginn.year }.values.all { it.size == 1 }

    /**
     * Passende Vorlage zu einem gesprochenen oder getippten Titel: gleicher Titel, sonst eine Vorlage,
     * deren Titel ganz im gesprochenen steckt (längste zuerst), sonst eine, die mit dem Gesprochenen beginnt.
     */
    fun passend(titel: String, vorlagen: List<Vorlage>): Vorlage? {
        val s = schluessel(titel)
        if (s.isBlank()) return null
        val mitSchluessel = vorlagen.map { schluessel(it.titel) to it }.filter { it.first.isNotBlank() }
        mitSchluessel.firstOrNull { it.first == s }?.let { return it.second }
        val woerter = " $s "
        mitSchluessel.filter { woerter.contains(" ${it.first} ") }.maxByOrNull { it.first.length }?.let { return it.second }
        if (s.length >= 3) mitSchluessel.filter { it.first.startsWith("$s ") }.minByOrNull { it.first.length }?.let { return it.second }
        return null
    }

    /** Emoji-Auswahl für Vorlagen (Familienalltag). */
    val SYMBOLE = listOf(
        "🤸", "⚽", "🏊", "🩰", "🥋", "🎾", "🏀", "🐴", "🚲", "🏃",
        "🎹", "🎸", "🎻", "🎤", "🎨", "📚", "🏫", "🧸", "🎒", "🚌",
        "🩺", "🦷", "💉", "👓", "💇", "🛒", "🍽️", "🎂", "🎉", "🎁",
        "👵", "👴", "🐶", "🏖️", "✈️", "⛪", "🧹", "🚗", "💼", "⭐",
    )

    private val stichwoerter = listOf(
        "zahnarzt" to "🦷", "kieferorthop" to "🦷", "impf" to "💉", "arzt" to "🩺", "praxis" to "🩺", "physio" to "🩺",
        "logo" to "🩺", "ergo" to "🩺", "optiker" to "👓", "brille" to "👓",
        "turn" to "🤸", "fußball" to "⚽", "fussball" to "⚽", "schwimm" to "🏊", "ballett" to "🩰", "tanz" to "🩰",
        "judo" to "🥋", "karate" to "🥋", "taekwondo" to "🥋", "kampfsport" to "🥋", "tennis" to "🎾",
        "basketball" to "🏀", "handball" to "🏀", "volleyball" to "🏀", "reit" to "🐴", "pferd" to "🐴",
        "fahrrad" to "🚲", "rad" to "🚲", "lauf" to "🏃", "training" to "🏃", "sport" to "🏃",
        "klavier" to "🎹", "keyboard" to "🎹", "musik" to "🎹", "gitarre" to "🎸", "geige" to "🎻", "cello" to "🎻",
        "chor" to "🎤", "singen" to "🎤", "mal" to "🎨", "kunst" to "🎨", "basteln" to "🎨",
        "nachhilfe" to "📚", "bücherei" to "📚", "bibliothek" to "📚", "hausaufgabe" to "📚", "lernen" to "📚",
        "elternabend" to "🏫", "schule" to "🏫", "elterngespräch" to "🏫", "kita" to "🧸", "kindergarten" to "🧸",
        "tagesmutter" to "🧸", "hort" to "🎒", "ausflug" to "🎒", "bus" to "🚌",
        "friseur" to "💇", "frisör" to "💇", "einkauf" to "🛒", "einkaufen" to "🛒", "markt" to "🛒",
        "essen" to "🍽️", "restaurant" to "🍽️", "geburtstag" to "🎂", "party" to "🎉", "feier" to "🎉", "fest" to "🎉",
        "oma" to "👵", "opa" to "👴", "hund" to "🐶", "tierarzt" to "🐶", "urlaub" to "🏖️", "ferien" to "🏖️",
        "flug" to "✈️", "kirche" to "⛪", "gottesdienst" to "⛪", "putzen" to "🧹", "auto" to "🚗", "werkstatt" to "🚗",
        "arbeit" to "💼", "dienst" to "💼",
        "reise" to "🧳", "weihnacht" to "🎄", "nikolaus" to "🎅", "ostern" to "🐣", "silvester" to "🎆",
        "zoo" to "🦁", "zirkus" to "🎪", "kino" to "🎬", "theater" to "🎭", "museum" to "🏛️", "laterne" to "🏮",
        "zelten" to "⛺", "camping" to "⛺", "übernachtung" to "🛏️", "einschulung" to "🎒", "zeugnis" to "📜",
    )

    /** Passendes Emoji zum Titel, sonst ein Stern. */
    fun symbolFuer(titel: String): String {
        val s = schluessel(titel)
        val woerter = s.split(' ')
        // Ganze Wörter zuerst ("rad" soll nicht in "Fahrradtour" vor "fahrrad" gewinnen)
        stichwoerter.firstOrNull { (k, _) -> woerter.any { it == k } }?.let { return it.second }
        stichwoerter.firstOrNull { (k, _) -> k.length >= 4 && s.contains(k) }?.let { return it.second }
        stichwoerter.firstOrNull { (k, _) -> woerter.any { it.startsWith(k) } }?.let { return it.second }
        return "⭐"
    }
}
