package de.gamingdoodz.familienzeit.ui.termin

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Sprachsatz
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Wiederholung
import java.time.LocalDate

/** Ausgangslage des Formulars: das Original (bei Serien die ganze Serie) und der Entwurf zum Bearbeiten. */
class Ausgangslage(val original: Termin?, val entwurf: Termin, val vorlageId: String? = null) {
    val neu: Boolean get() = original == null
    val serie: Boolean get() = original?.wiederholung != null
    /** Geburtstag: Änderungen gelten für alle Jahre (siehe [Geburtstage.alleJahre]). */
    val alleJahre: Boolean get() = original?.let(Geburtstage::alleJahre) == true
}

fun ausgangslage(kalender: Kalender, auftrag: Auftrag): Ausgangslage {
    val daten = kalender.daten
    val original = auftrag.id?.let { kalender.termin(it) }
    if (original == null) {
        // Gesprochen oder getippt: Satz verstehen (mit Vorlagen und Vorschlägen)
        auftrag.satz?.let { satz ->
            val r = Sprachsatz.verstehen(satz, daten.personen, daten.vorlagen + daten.vorschlaege)
            return Ausgangslage(null, r.termin, r.vorlage?.id)
        }
        val neu = Entwurf.neu(auftrag.tag)
        if (auftrag.geburtstag) return Ausgangslage(null, Entwurf.ganztaegig(neu, true).copy(wiederholung = Wiederholung.JAEHRLICH))
        auftrag.freiraum?.let { return Ausgangslage(null, FreieZeit.termin(neu, auftrag.tag, it.fenster, it.dauer, it.wer)) }
        val v = auftrag.vorlageId?.let { id -> daten.vorlage(id) ?: daten.vorschlaege.firstOrNull { it.id == id } }
        return Ausgangslage(null, v?.aufTermin(neu) ?: neu, v?.id)
    }
    val entwurf = if (original.wiederholung != null) original.vorkommenAm(auftrag.tag) ?: original else original
    return Ausgangslage(original, entwurf)
}

/** Speichert den Entwurf passend zum Auftrag. Gibt die Rückmeldung für den Kalender zurück. */
suspend fun speichern(kalender: Kalender, auftrag: Auftrag, vorlage: Ausgangslage, entwurf: Termin): Meldung {
    val personen = if (kalender.daten.beispiel) emptySet() else kalender.daten.personen.map { it.id }.toSet()
    val sauber = Entwurf.aufraeumen(entwurf, personen).let { if (auftrag.geburtstag && vorlage.neu) Geburtstage.eingetragen(it, LocalDate.now()) else it }
    val original = vorlage.original
    when {
        original == null -> kalender.terminSpeichern(sauber.copy(id = ""))
        original.wiederholung == null -> kalender.terminSpeichern(sauber.copy(id = original.id))
        auftrag.nurDieses -> {
            val (serie, einzel) = Entwurf.nurDieses(original, auftrag.tag, sauber)
            kalender.terminSpeichern(einzel)
            kalender.terminSpeichern(serie)
        }
        // Ab dem ersten Termin der Serie: die Serie selbst ändern
        !auftrag.tag.isAfter(original.beginn) -> {
            val reihe = if (vorlage.alleJahre) Geburtstage.reiheGeaendert(original, sauber) else sauber
            kalender.terminSpeichern(reihe.copy(id = original.id))
        }
        else -> {
            val (alt, neu) = Entwurf.abHier(original, auftrag.tag, sauber)
            kalender.terminSpeichern(neu)
            kalender.terminSpeichern(alt)
        }
    }
    val titel = "„${sauber.titel}“"
    return Meldung(if (original == null) "$titel ist eingetragen" else "$titel ist gespeichert")
}

/** Neuen Termin sofort eintragen (z. B. nach dem Sprechen), mit Rückgängig. */
suspend fun gleichEintragen(kalender: Kalender, entwurf: Termin): Meldung {
    val personen = if (kalender.daten.beispiel) emptySet() else kalender.daten.personen.map { it.id }.toSet()
    val neu = kalender.terminSpeichern(Entwurf.aufraeumen(entwurf, personen).copy(id = ""))
    return Meldung("„${neu.titel}“ ist eingetragen") { kalender.endgueltigLoeschen(neu.id) }
}

/** Löscht passend zum Auftrag (Papierkorb bzw. Serie kürzen) und bietet Rückgängig an. */
suspend fun loeschen(kalender: Kalender, auftrag: Auftrag, original: Termin): Meldung {
    val titel = "„${original.titel}“"
    return when {
        original.wiederholung == null || (!auftrag.nurDieses && !auftrag.tag.isAfter(original.beginn)) -> {
            kalender.inPapierkorb(original.id)
            Meldung("$titel liegt im Papierkorb") { kalender.ausPapierkorb(original.id) }
        }
        auftrag.nurDieses -> {
            kalender.terminSpeichern(original.copy(ausgelassen = original.ausgelassen + auftrag.tag))
            Meldung("Dieser Termin ist gelöscht") { kalender.terminSpeichern(original) }
        }
        else -> {
            kalender.terminSpeichern(original.copy(wiederholenBis = auftrag.tag.minusDays(1)))
            Meldung("$titel ab hier gelöscht") { kalender.terminSpeichern(original) }
        }
    }
}
