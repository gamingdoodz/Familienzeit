package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.theme.Nunito
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.sqrt

/** Was man drucken kann. [quer]: das Blatt liegt quer. */
enum class Druckvorlage(val titel: String, val quer: Boolean) {
    PLANER("Familienplaner", false),
    MONAT("Monat", true),
    WOCHE("Woche", true),
    AUFGABEN("Aufgabenplan", true),
    ESSEN("Essensplan", false),
    NOTFALL("Notfallblatt", false),
    JAHR("Jahreskalender", false),
    GEBURTSTAGE("Geburtstage", false),
    ;

    /** Jedes Blatt zeigt eine Woche. */
    val wochenweise: Boolean get() = this == WOCHE || this == AUFGABEN || this == ESSEN
}

/** Papiergröße im Hochformat, in Punkt (1/72 Zoll) wie im PDF. */
enum class Papier(val titel: String, val breite: Int, val hoehe: Int) {
    A4("A4", 595, 842),
    A3("A3", 842, 1191),
}

/**
 * Was gedruckt wird. [ab]: Tag, in dessen Monat, Woche oder Jahr der Ausdruck beginnt. [anzahl]: so viele Monate oder
 * Wochen, jede auf einem eigenen Blatt; der Jahreskalender hat immer Deckblatt und zwölf Monate.
 */
data class Druckauftrag(
    val vorlage: Druckvorlage,
    val ab: LocalDate,
    val anzahl: Int = 1,
    /** Spalten im Familienplaner; in den anderen Vorlagen bleiben Termine weg, die nur andere betreffen. */
    val personen: List<String>,
    val papier: Papier = Papier.A4,
    /** Ohne: leeres Blatt zum Ausfüllen mit der Hand, auch ohne Geburtstage, Essen und Aufgaben (Feiertage und Ferien stehen da). */
    val mitTerminen: Boolean = true,
    val mitPrivaten: Boolean = false,
    val design: Druckdesign = Druckdesign.JAHRESZEIT,
    val mitEssen: Boolean = true,
    val mitAufgaben: Boolean = true,
    /** Leerer Familienplaner: Namen über den Spalten, sonst schreibt man auch die selbst. */
    val mitNamen: Boolean = true,
    /** Welche wichtigen Infos auf das Notfallblatt kommen (ids). Was hier fehlt, wird nicht gedruckt. */
    val nummern: List<String> = emptyList(),
    val mitNotizen: Boolean = true,
) {
    val leer: Boolean get() = !mitTerminen
    val mitBild: Boolean get() = design != Druckdesign.SCHLICHT

    val seiten: Int
        get() = when (vorlage) {
            Druckvorlage.JAHR -> 13
            Druckvorlage.GEBURTSTAGE, Druckvorlage.NOTFALL -> 1
            else -> anzahl
        }

    /** Erster Tag dessen, was auf [seite] steht (beim Deckblatt der 1. Januar). */
    fun beginn(seite: Int): LocalDate = when (vorlage) {
        Druckvorlage.PLANER, Druckvorlage.MONAT -> ab.withDayOfMonth(1).plusMonths(seite.toLong())
        Druckvorlage.WOCHE, Druckvorlage.AUFGABEN, Druckvorlage.ESSEN -> Woche.beginn(ab).plusWeeks(seite.toLong())
        Druckvorlage.NOTFALL -> ab
        Druckvorlage.JAHR -> ab.withDayOfYear(1).plusMonths((seite - 1).coerceAtLeast(0).toLong())
        Druckvorlage.GEBURTSTAGE -> ab.withDayOfYear(1)
    }

    /** Blattgröße in Punkt, liegend oder stehend je nach Vorlage. */
    val breite: Int get() = if (vorlage.quer) papier.hoehe else papier.breite
    val hoehe: Int get() = if (vorlage.quer) papier.breite else papier.hoehe
}

/** Eigene Fotos für den Jahreskalender. Lädt immer nur das gerade gebrauchte, zwölf auf einmal wären zu viel Speicher. */
interface Druckfotos {
    val anzahl: Int
    fun laden(nr: Int): ImageBitmap?
}

/**
 * Alles für einen Ausdruck: gleiche Zeichnung für Vorschau, PDF und Drucker. Rechnet und zeichnet nur auf dem Handy.
 * Ein [Druck] gehört in einen einzigen Hintergrundablauf (der Textmesser verträgt keine zwei zugleich).
 */
class Druck(
    val auftrag: Druckauftrag,
    alle: Kalenderdaten,
    val aufgaben: List<Aufgabe> = emptyList(),
    val essen: List<Gericht> = emptyList(),
    val fotos: Druckfotos? = null,
    val haken: List<Haken> = emptyList(),
    val infos: List<Info> = emptyList(),
    messer: TextMeasurer,
) {
    val daten: Kalenderdaten = if (auftrag.mitPrivaten) alle else alle.ohnePrivate()
    val stift = Stift(messer)
    private val dabei = auftrag.personen.toSet()

    /** Termine am [tag], die auf das Blatt gehören. Wer keinen Kalender abwählt, bekommt alle. */
    fun am(tag: LocalDate): List<Termin> =
        if (auftrag.leer) emptyList()
        else daten.am(tag).filter { t -> t.personen.none { daten.person(it) != null } || t.personen.any { it in dabei } }

    /** Alle Geburtstage im [jahr], jeder einmal, nach Tag. */
    fun geburtstage(jahr: Int): Map<LocalDate, List<Termin>> =
        if (auftrag.leer) emptyMap()
        else Geburtstage.alle(daten, LocalDate.of(jahr, 1, 1)).filter { it.beginn.year == jahr }.groupBy { it.beginn }

    /**
     * Zeichnet [seite] auf die ganze Fläche. [breite] und [hoehe]: echte Blattgröße in Punkt. Auf größerem Papier wird die
     * Schrift etwas größer, und zugleich passt mehr hinein.
     */
    fun DrawScope.zeichnen(seite: Int, breite: Int = auftrag.breite, hoehe: Int = auftrag.hoehe) {
        val einheit = sqrt(min(breite, hoehe) / Papier.A4.breite.toFloat())
        val b = breite / einheit
        val h = hoehe / einheit
        val s = min(size.width / b, size.height / h)
        withTransform({ scale(s, s, Offset.Zero); clipRect(0f, 0f, b, h) }) {
            drawRect(Color.White, size = Size(b, h))
            val tag = auftrag.beginn(seite)
            val blatt = Size(b, h)
            when (auftrag.vorlage) {
                Druckvorlage.PLANER -> planer(this@Druck, tag, blatt)
                Druckvorlage.MONAT -> monat(this@Druck, tag, blatt)
                Druckvorlage.WOCHE -> woche(this@Druck, tag, blatt)
                Druckvorlage.AUFGABEN -> aufgabenplan(this@Druck, tag, blatt)
                Druckvorlage.ESSEN -> essensplan(this@Druck, tag, blatt)
                Druckvorlage.NOTFALL -> notfallblatt(this@Druck, tag, blatt)
                Druckvorlage.JAHR -> if (seite == 0) deckblatt(this@Druck, tag, blatt) else jahresblatt(this@Druck, tag, blatt)
                Druckvorlage.GEBURTSTAGE -> geburtstagsblatt(this@Druck, tag, blatt)
            }
        }
    }
}

/** Fertig gesetzter Text in Blatt-Einheiten. */
class Satz(private val layout: TextLayoutResult) {
    val breite: Float get() = layout.size.width / SCHARF
    val hoehe: Float get() = layout.size.height / SCHARF
    val zeilen: Int get() = layout.lineCount
    /** Es fehlt etwas (gekürzt mit „…“). */
    val gekuerzt: Boolean get() = layout.hasVisualOverflow

    fun DrawScope.setzen(x: Float, y: Float) =
        withTransform({ translate(x, y); scale(1f / SCHARF, 1f / SCHARF, Offset.Zero) }) { drawText(layout) }

    companion object {
        /** Text wird so viel größer gesetzt und verkleinert gezeichnet: sonst runden kleine Schriften jeden Buchstaben auf ganze Punkte. */
        const val SCHARF = 8f
    }
}

class Stift(private val messer: TextMeasurer) {
    /** Setzt [text]; passt er nicht in [zeilen] Zeilen, wird er kleiner bis [klein], erst dann gekürzt. */
    fun satz(
        text: AnnotatedString,
        groesse: Float,
        farbe: Color = TINTE,
        dicke: FontWeight = FontWeight.SemiBold,
        breite: Float = 2000f,
        zeilen: Int = 1,
        klein: Float = groesse,
        schrift: FontFamily = Nunito,
        ausrichtung: TextAlign = TextAlign.Start,
        /** Zeilenhöhe im Verhältnis zur Schrift. */
        luft: Float = 1.16f,
        /** Abstand zwischen den Buchstaben im Verhältnis zur Schrift. */
        sperrung: Float = 0f,
    ): Satz {
        var g = groesse
        while (true) {
            val layout = messer.measure(
                text,
                style = TextStyle(
                    color = farbe, fontFamily = schrift, fontWeight = dicke, fontSize = (g * Satz.SCHARF).sp,
                    lineHeight = (g * luft * Satz.SCHARF).sp, textAlign = ausrichtung, textMotion = TextMotion.Animated,
                    letterSpacing = (g * sperrung * Satz.SCHARF).sp,
                ),
                overflow = TextOverflow.Ellipsis,
                softWrap = zeilen > 1,
                maxLines = zeilen,
                constraints = Constraints(maxWidth = (breite * Satz.SCHARF).toInt().coerceAtLeast(1)),
                density = Density(1f, 1f),
            )
            if (!layout.hasVisualOverflow || g <= klein) return Satz(layout)
            g = maxOf(klein, g - 0.4f)
        }
    }

    fun satz(
        text: String, groesse: Float, farbe: Color = TINTE, dicke: FontWeight = FontWeight.SemiBold, breite: Float = 2000f, zeilen: Int = 1,
        klein: Float = groesse, schrift: FontFamily = Nunito, ausrichtung: TextAlign = TextAlign.Start, luft: Float = 1.16f, sperrung: Float = 0f,
    ): Satz = satz(AnnotatedString(text), groesse, farbe, dicke, breite, zeilen, klein, schrift, ausrichtung, luft, sperrung)
}

internal val TINTE = Color(0xFF26302E)
internal val LEISE = Color(0xFF66706D)
internal val ROT = Color(0xFFC62828)

/** Links oben bei [x], [y]. */
internal fun DrawScope.setze(s: Satz, x: Float, y: Float) = with(s) { setzen(x, y) }

/** Mittig um [x]. */
internal fun DrawScope.setzeMittig(s: Satz, x: Float, y: Float) = setze(s, x - s.breite / 2, y)

/** Uhrzeit kräftig in der Farbe der Person, dahinter der Titel. */
internal fun terminText(t: Termin, farbe: Color, mitEnde: Boolean = false): AnnotatedString = buildAnnotatedString {
    t.von?.let { von ->
        withStyle(SpanStyle(color = farbe, fontWeight = FontWeight.ExtraBold)) {
            append(kurzeZeit(von))
            if (mitEnde) t.bis?.let { append("–" + kurzeZeit(it)) }
        }
        append(" ")
    }
    // Neben der Torte genügt der Name, wenn das Alter nicht bekannt ist
    append(t.geburtstagName?.takeIf { t.alter == null } ?: t.titel)
}
