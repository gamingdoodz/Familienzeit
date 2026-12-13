package de.gamingdoodz.familienzeit.ui.termin

import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Termin

/** Ausgangslage des Formulars: das Original (bei Serien die ganze Serie) und der Entwurf zum Bearbeiten. */
class Vorlage(val original: Termin?, val entwurf: Termin) {
    val neu: Boolean get() = original == null
    val serie: Boolean get() = original?.wiederholung != null
}

fun vorlage(kalender: Kalender, auftrag: Auftrag): Vorlage {
    val original = auftrag.id?.let { kalender.termin(it) }
        ?: return Vorlage(null, Entwurf.neu(auftrag.tag))
    val entwurf = if (original.wiederholung != null) original.vorkommenAm(auftrag.tag) ?: original else original
    return Vorlage(original, entwurf)
}

/** Speichert den Entwurf passend zum Auftrag. Gibt die Rückmeldung für den Kalender zurück. */
suspend fun speichern(kalender: Kalender, auftrag: Auftrag, vorlage: Vorlage, entwurf: Termin): Meldung {
    val personen = if (kalender.daten.beispiel) emptySet() else kalender.daten.personen.map { it.id }.toSet()
    val sauber = Entwurf.aufraeumen(entwurf, personen)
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
        !auftrag.tag.isAfter(original.beginn) -> kalender.terminSpeichern(sauber.copy(id = original.id))
        else -> {
            val (alt, neu) = Entwurf.abHier(original, auftrag.tag, sauber)
            kalender.terminSpeichern(neu)
            kalender.terminSpeichern(alt)
        }
    }
    val titel = "„${sauber.titel}“"
    return Meldung(if (original == null) "$titel ist eingetragen" else "$titel ist gespeichert")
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
