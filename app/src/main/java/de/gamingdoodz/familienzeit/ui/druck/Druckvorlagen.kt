package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Muell
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.kalender.MonatsWoche
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.theme.Jahreszeit
import de.gamingdoodz.familienzeit.ui.theme.Pacifico
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// Maße in Punkt auf A4. Rundherum bleiben mindestens RAND frei von Text, viele Drucker erreichen den Blattrand nicht.

internal const val RAND = 22f
private val monatJahr = DateTimeFormatter.ofPattern("LLLL yyyy", Zeitraum.DEUTSCH)
private val monatName = DateTimeFormatter.ofPattern("LLLL", Zeitraum.DEUTSCH)
internal val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
private val zeit = DateTimeFormatter.ofPattern("H:mm", Zeitraum.DEUTSCH)
internal val wochentag = DateTimeFormatter.ofPattern("EEEE", Zeitraum.DEUTSCH)
private val FERIEN = Color(0xFFF7C46C)

internal fun kurzeZeit(t: LocalTime): String = zeit.format(t)

internal fun kurz(tag: DayOfWeek): String = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")[tag.value - 1]
internal fun farbe(p: Person?): Color = p?.let { PersonFarben[Math.floorMod(it.farbe, PersonFarben.size)].hell } ?: Color(0xFF4A635E)

private fun Druck.farben(t: Termin): List<Color> =
    Muell.tonneVon(t)?.let { listOf(Color(it.farbeHell)) } ?: daten.personenVon(t).map { farbe(it) }.ifEmpty { listOf(farbe(null)) }

/** Zart auf Weiß, ohne Durchsicht. */
internal fun Color.zart(kraft: Float): Color = copy(alpha = kraft).compositeOver(Color.White)

internal fun DrawScope.grund(d: Druck, j: Jahreszeit, f: Flaeche) = hintergrund(d.auftrag.design, f, j)

/** Überschrift im Stil des Designs, mittig bei [x], in der Höhe [hoch]. Auf Bildern mit hellem Schein, damit sie überall gut lesbar ist. */
internal fun DrawScope.titel(d: Druck, text: String, x: Float, y: Float, hoch: Float, farbe: Color, breite: Float) {
    val t = d.auftrag.design.titelstil(farbe)
    fun satz(f: Color) = d.stift.satz(
        if (t.gesperrt) text.uppercase(Zeitraum.DEUTSCH) else text, hoch * t.gross, f, t.dicke, breite = breite, klein = 12f, schrift = t.schrift,
        luft = if (t.schrift == Pacifico) 1.7f else 1.2f, sperrung = if (t.gesperrt) 0.2f else 0f,
    )
    val s = satz(t.farbe)
    if (t.schein != null) {
        val w = satz(t.schein)
        for (dx in -1..1) for (dy in -1..1) if (dx != 0 || dy != 0) setzeMittig(w, x + dx * 1.3f, y + (hoch - w.hoehe) / 2 + dy * 1.3f)
    }
    setzeMittig(s, x, y + (hoch - s.hoehe) / 2)
}

/** Weißes Feld mit runden Ecken, auf Bildern lässt es ganz leicht durchscheinen. */
internal fun DrawScope.feld(r: Rect, ecke: Float = 7f, deckung: Float = 0.93f) =
    drawRoundRect(Color.White.copy(alpha = deckung), r.topLeft, r.size, CornerRadius(ecke))

internal fun DrawScope.rahmen(r: Rect, farbe: Color, dick: Float = 1.2f, ecke: Float = 7f) =
    drawRoundRect(farbe, r.topLeft, r.size, CornerRadius(ecke), style = Stroke(dick))

internal fun rund(r: Rect, ecke: Float = 7f) = Path().apply { addRoundRect(RoundRect(r, CornerRadius(ecke))) }

/** Senkrechter Streifen in den Farben aller Beteiligten. */
private fun DrawScope.streifen(farben: List<Color>, x: Float, y: Float, b: Float, h: Float) =
    farben.forEachIndexed { i, f -> drawRect(f, Offset(x, y + h * i / farben.size), Size(b, h / farben.size)) }

internal fun Druck.frei(tag: LocalDate): Boolean = tag.dayOfWeek == DayOfWeek.SUNDAY || daten.besondereAm(tag)?.feiertag != null

/** „Weihnachtsferien“ am ersten sichtbaren Tag, sonst null. [von] ist der erste Tag des Blatts oder der Zeile. */
private fun Druck.ferienBeginn(tag: LocalDate, von: LocalDate): String? =
    daten.besondereAm(tag)?.ferien?.takeIf { tag == von || daten.besondereAm(tag.minusDays(1))?.ferien != it }

// ---------------- Familienplaner ----------------

/** Wie der gekaufte Wandkalender: eine Zeile pro Tag, eine Spalte pro Person, dazu eine für alle. */
internal fun DrawScope.planer(d: Druck, erster: LocalDate, blatt: Size) {
    val j = jahreszeitFuer(erster)
    val akzent = d.auftrag.design.akzent(erster)
    val stift = d.stift
    val bild = d.auftrag.mitBild
    val oben = if (bild) 92f else 66f
    val f = Flaeche(blatt, oben, if (bild) 62f else RAND, erster)
    grund(d, j, f)
    titel(d, monatJahr.format(erster), blatt.width / 2, 16f, oben - 22f, akzent, blatt.width * 0.56f)

    val tage = YearMonth.from(erster).lengthOfMonth()
    val tabelle = Rect(RAND, oben, blatt.width - RAND, blatt.height - if (bild) 62f else RAND)
    val kopf = 23f
    val zeile = (tabelle.height - kopf) / tage
    val datum = 62f
    val leute = d.auftrag.personen.mapNotNull { d.daten.person(it) }
    // Ohne Personen bekommt das leere Blatt vier Spalten für Namen von Hand
    val ohneNamen = d.auftrag.leer && (!d.auftrag.mitNamen || leute.isEmpty())
    val spalten: List<Person?> = (if (ohneNamen && leute.isEmpty()) List(4) { null } else leute) + null
    val breit = (tabelle.width - datum) / spalten.size
    fun spalteX(i: Int) = tabelle.left + datum + i * breit
    fun zeileY(i: Int) = tabelle.top + kopf + i * zeile
    val termine = List(tage) { d.am(erster.plusDays(it.toLong())) }

    feld(tabelle, deckung = d.auftrag.design.deckung)
    clipPath(rund(tabelle)) {
        // Namen
        drawRect(akzent.zart(0.14f), tabelle.topLeft, Size(datum, kopf))
        spalten.forEachIndexed { i, p ->
            drawRect(farbe(p).zart(0.2f), Offset(spalteX(i), tabelle.top), Size(breit, kopf))
            if (ohneNamen) return@forEachIndexed
            val name = stift.satz(p?.name ?: "Alle", 12f, farbe(p), FontWeight.ExtraBold, breite = breit - 6f, klein = 7f)
            setzeMittig(name, spalteX(i) + breit / 2, tabelle.top + (kopf - name.hoehe) / 2)
        }
        // Sonntage und Feiertage über die ganze Breite getönt, Samstage nur ganz leicht
        repeat(tage) { i ->
            val tag = erster.plusDays(i.toLong())
            val ton = if (d.frei(tag)) 0.13f else if (tag.dayOfWeek == DayOfWeek.SATURDAY) 0.05f else 0f
            if (ton > 0f) drawRect(akzent.copy(alpha = ton), Offset(tabelle.left, zeileY(i)), Size(tabelle.width, zeile))
            datumsZelle(d, tag, erster, Rect(tabelle.left, zeileY(i), tabelle.left + datum, zeileY(i) + zeile), akzent)
        }
        // Termine
        spalten.forEachIndexed { s, p ->
            val meine = termine.map { liste -> liste.filter { t -> if (p == null) t.personen.none { d.daten.person(it) != null } else p.id in t.personen } }
            mehrtaegige(meine, spalteX(s), breit, zeile, ::zeileY, farbe(p))
            meine.forEachIndexed { i, liste ->
                zelle(d, liste.filter { !it.mehrtaegig || i == 0 || it.beginn == erster.plusDays(i.toLong()) }, farbe(p), Rect(spalteX(s), zeileY(i), spalteX(s) + breit, zeileY(i) + zeile))
            }
        }
        for (i in 1 until tage) drawLine(akzent.copy(alpha = 0.28f), Offset(tabelle.left, zeileY(i)), Offset(tabelle.right, zeileY(i)), 0.45f)
        drawLine(akzent, Offset(tabelle.left, zeileY(0)), Offset(tabelle.right, zeileY(0)), 1.3f)
        spalten.indices.forEach { drawLine(akzent, Offset(spalteX(it), tabelle.top), Offset(spalteX(it), tabelle.bottom), 1.3f) }
    }
    rahmen(tabelle, akzent, 1.6f)
    vordergrund(d.auftrag.design, f, tabelle)
}

/** „Fr 1“, darunter klein Feiertag oder Ferien, montags die Kalenderwoche, rechts ein Streifen für die Ferien. */
private fun DrawScope.datumsZelle(d: Druck, tag: LocalDate, erster: LocalDate, r: Rect, akzent: Color) {
    val besonders = d.daten.besondereAm(tag)
    val farbe = if (d.frei(tag)) ROT else TINTE
    if (besonders?.ferien != null) drawRect(FERIEN, Offset(r.right - 3.5f, r.top), Size(3.5f, r.height))
    val klein = besonders?.feiertag ?: d.ferienBeginn(tag, erster)
    val name = d.stift.satz(kurz(tag.dayOfWeek), 9f, farbe, FontWeight.Bold)
    val zahl = d.stift.satz("${tag.dayOfMonth}", 13f, farbe, FontWeight.ExtraBold)
    val unten = klein?.let { d.stift.satz(it, 6f, if (besonders?.feiertag != null) ROT else LEISE, FontWeight.Bold, breite = r.width - 9f, klein = 4.4f, luft = 1.05f) }
    val y = r.top + (r.height - zahl.hoehe - (unten?.let { it.hoehe - 2.4f } ?: 0f)) / 2
    setze(name, r.left + 5f, y + zahl.hoehe * 0.8f - name.hoehe * 0.8f)
    setze(zahl, r.left + 37f - zahl.breite, y)
    unten?.let { setze(it, r.left + 5f, y + zahl.hoehe - 2.4f) }
    if (tag.dayOfWeek == Woche.start) {
        val kw = d.stift.satz(Zeitraum.kwText(tag), 5.6f, akzent, FontWeight.Bold)
        setze(kw, r.right - 5.5f - kw.breite, y + zahl.hoehe * 0.8f - kw.hoehe * 0.8f)
    }
}

/** Mehrtägiges: zarte Fläche über alle Tage und ein Pfeil nach unten, wie man es von Hand macht. */
private fun DrawScope.mehrtaegige(tage: List<List<Termin>>, x: Float, breit: Float, zeile: Float, y: (Int) -> Float, farbe: Color) {
    tage.flatMapIndexed { i, liste -> liste.filter { it.mehrtaegig }.map { it to i } }
        .groupBy({ (t, _) -> t.id to t.beginn }, { it.second }).values
        .sortedBy { it.first() }
        .forEachIndexed { nr, zeilen ->
            val von = zeilen.first()
            val bis = zeilen.last()
            drawRect(farbe.copy(alpha = 0.11f), Offset(x, y(von)), Size(breit, y(bis) + zeile - y(von)))
            // Zwei zur gleichen Zeit bekommen Pfeile nebeneinander
            val px = x + breit - 6f - (nr % 3) * 6f
            val ende = y(bis) + zeile - 3f
            val start = y(von) + if (zeilen.size > 1) zeile * 0.95f else zeile * 0.3f
            if (zeilen.size < 2) return@forEachIndexed
            drawLine(farbe, Offset(px, start), Offset(px, ende), 1.1f, StrokeCap.Round)
            drawLine(farbe, Offset(px - 2.6f, ende - 3.6f), Offset(px, ende), 1.1f, StrokeCap.Round)
            drawLine(farbe, Offset(px + 2.6f, ende - 3.6f), Offset(px, ende), 1.1f, StrokeCap.Round)
        }
}

/** Termine einer Zelle: einer darf mehrere Zeilen haben, mehrere bekommen je eine; was nicht passt, steht als „+2“ da. */
private fun DrawScope.zelle(d: Druck, liste: List<Termin>, farbe: Color, r: Rect) {
    if (liste.isEmpty()) return
    val innen = r.width - 7f
    val platz = r.height - 3f
    val luft = 1.1f
    fun groesse(zeilen: Int) = (platz / zeilen / luft).coerceAtMost(8f)
    // Kleiner als 5,5 Punkt liest niemand mehr
    val passen = (platz / (5.5f * luft)).toInt().coerceAtLeast(1)
    val zeigen = if (liste.size > passen) liste.take(passen) else liste
    val mehr = liste.size - zeigen.size
    val saetze = if (zeigen.size == 1) {
        val g = groesse(1)
        listOf(eintrag(d, zeigen[0], farbe, g, innen, (platz / (g * luft)).toInt().coerceAtLeast(1), 6.2f, luft))
    } else {
        val g = groesse(zeigen.size)
        zeigen.mapIndexed { i, t -> eintrag(d, t, farbe, g, innen - if (mehr > 0 && i == zeigen.lastIndex) 12f else 0f, 1, minOf(g, 5.5f), luft) }
    }
    var y = r.top + (r.height - saetze.sumOf { it.hoehe.toDouble() }.toFloat()) / 2
    saetze.forEachIndexed { i, s ->
        val t = zeigen[i]
        val torte = if (t.istGeburtstag) TORTE else 0f
        if (t.istGeburtstag) kleineTorte(r.left + 4f, y + s.hoehe / s.zeilen * 0.16f, TORTE - 2f)
        setze(s, r.left + 4f + torte, y)
        y += s.hoehe
    }
    if (mehr > 0) d.stift.satz("+$mehr", 6f, farbe, FontWeight.ExtraBold).let { setze(it, r.right - 3f - it.breite, y - it.hoehe) }
}

private const val TORTE = 9f

private fun eintrag(d: Druck, t: Termin, farbe: Color, g: Float, breite: Float, zeilen: Int, klein: Float, luft: Float): Satz {
    val f = Muell.tonneVon(t)?.let { Color(it.farbeHell) } ?: farbe
    val besonders = t.istGeburtstag || Muell.tonneVon(t) != null || t.mehrtaegig
    return d.stift.satz(
        terminText(t, f), g, if (besonders) f else TINTE, if (besonders) FontWeight.ExtraBold else FontWeight.SemiBold,
        breite = breite - if (t.istGeburtstag) TORTE else 0f, zeilen = zeilen, klein = klein, luft = luft,
    )
}

// ---------------- Monat ----------------

/** Der Monat für den Kühlschrank: quer, ein Kästchen pro Tag, Mehrtägiges als Balken. */
internal fun DrawScope.monat(d: Druck, erster: LocalDate, blatt: Size) {
    val j = jahreszeitFuer(erster)
    val akzent = d.auftrag.design.akzent(erster)
    val stift = d.stift
    val oben = 66f
    val leute = d.auftrag.personen.mapNotNull { d.daten.person(it) }
    val f = Flaeche(blatt, oben, if (d.auftrag.mitBild || leute.isNotEmpty() && !d.auftrag.leer) 42f else RAND, erster)
    grund(d, j, f)
    titel(d, monatJahr.format(erster), blatt.width / 2, 12f, oben - 16f, akzent, blatt.width * 0.5f)

    val kw = 20f
    val kopf = 17f
    val tabelle = Rect(RAND, oben, blatt.width - RAND, blatt.height - f.unten)
    val start = Woche.beginn(erster)
    val letzter = erster.plusMonths(1).minusDays(1)
    val wochen = generateSequence(start) { it.plusWeeks(1) }.takeWhile { it <= letzter }.toList()
    val breit = (tabelle.width - kw) / 7
    val hoch = (tabelle.height - kopf) / wochen.size
    fun x(i: Int) = tabelle.left + kw + i * breit
    fun y(i: Int) = tabelle.top + kopf + i * hoch

    feld(tabelle, deckung = d.auftrag.design.deckung)
    clipPath(rund(tabelle)) {
        drawRect(akzent.zart(0.16f), tabelle.topLeft, Size(tabelle.width, kopf))
        Woche.tage().forEachIndexed { i, t ->
            val s = stift.satz(wochentag.format(start.plusDays(i.toLong())), 9.5f, if (t == DayOfWeek.SUNDAY) ROT else akzent, FontWeight.ExtraBold)
            setzeMittig(s, x(i) + breit / 2, tabelle.top + (kopf - s.hoehe) / 2)
        }
        wochen.forEachIndexed { w, montag ->
            val tage = List(7) { montag.plusDays(it.toLong()) }
            val s = stift.satz("${Zeitraum.kw(montag)}", 8f, akzent, FontWeight.ExtraBold)
            setzeMittig(stift.satz("KW", 5.4f, akzent, FontWeight.Bold), tabelle.left + kw / 2, y(w) + 5f)
            setzeMittig(s, tabelle.left + kw / 2, y(w) + 10.5f)
            tage.forEachIndexed { i, tag ->
                val drin = tag.month == erster.month
                val feld = Offset(x(i), y(w))
                if (!drin) drawRect(Color(0xFFE9ECEB).copy(alpha = 0.75f), feld, Size(breit, hoch))
                else if (d.frei(tag)) drawRect(akzent.copy(alpha = 0.09f), feld, Size(breit, hoch))
                val farbe = if (!drin) LEISE.copy(alpha = 0.6f) else if (d.frei(tag)) ROT else TINTE
                val zahl = stift.satz("${tag.dayOfMonth}", if (drin) 13f else 10f, farbe, FontWeight.ExtraBold)
                setze(zahl, x(i) + 4f, y(w) + 1f)
                if (drin) d.daten.besondereAm(tag)?.feiertag?.let {
                    val f = stift.satz(it, 7f, ROT, FontWeight.Bold, breite = breit - zahl.breite - 11f, zeilen = 2, klein = 5.2f, luft = 1.05f)
                    setze(f, x(i) + 8f + zahl.breite, y(w) + 1f + (zahl.hoehe - f.hoehe) / 2)
                }
            }
            ferienBand(d, tage.map { it.takeIf { t -> t.month == erster.month } }, ::x, breit, y(w) + hoch - FERIEN_HOCH)
            wochenTermine(d, montag, tage.map { if (it.month == erster.month) d.am(it) else emptyList() }, ::x, breit, y(w) + 17.5f, y(w) + hoch - FERIEN_HOCH - 1f)
            if (w > 0) drawLine(akzent.copy(alpha = 0.55f), Offset(tabelle.left, y(w)), Offset(tabelle.right, y(w)), 0.8f)
        }
        drawLine(akzent, Offset(tabelle.left, y(0)), Offset(tabelle.right, y(0)), 1.2f)
        for (i in 0..6) drawLine(akzent.copy(alpha = 0.55f), Offset(x(i), tabelle.top), Offset(x(i), tabelle.bottom), 0.8f)
    }
    rahmen(tabelle, akzent, 1.6f)
    vordergrund(d.auftrag.design, f, tabelle)
    if (leute.isNotEmpty() && !d.auftrag.leer) legende(d, leute, blatt.width / 2, blatt.height - 31f, blatt.width - 2 * RAND)
}

private const val FERIEN_HOCH = 8.5f

/** Ferien als schmales Band unten in den Kästchen, mit Namen am Anfang. Tage außerhalb des Monats sind null. */
private fun DrawScope.ferienBand(d: Druck, tage: List<LocalDate?>, x: (Int) -> Float, breit: Float, y: Float) {
    var i = 0
    while (i < 7) {
        val name = tage[i]?.let { d.daten.besondereAm(it)?.ferien }
        if (name == null) { i++; continue }
        var bis = i
        while (bis < 6 && tage[bis + 1]?.let { d.daten.besondereAm(it)?.ferien } == name) bis++
        drawRect(FERIEN.zart(0.7f), Offset(x(i), y), Size((bis - i + 1) * breit, FERIEN_HOCH))
        val s = d.stift.satz(name, 6.4f, Color(0xFF6B4300), FontWeight.Bold, breite = (bis - i + 1) * breit - 8f, klein = 4.6f)
        setze(s, x(i) + 4f, y + (FERIEN_HOCH - s.hoehe) / 2)
        i = bis + 1
    }
}

private fun DrawScope.wochenTermine(d: Druck, montag: LocalDate, tage: List<List<Termin>>, x: (Int) -> Float, breit: Float, oben: Float, unten: Float) {
    val reihe = 11f
    val schrift = 7.6f
    val anzahl = ((unten - oben) / reihe).toInt().coerceAtLeast(1)
    fun innen(tageBreit: Int) = tageBreit * breit - 12f
    fun satz(t: Termin, tageBreit: Int, zeilen: Int) = d.farben(t).first().let { f ->
        d.stift.satz(
            terminText(t, f), schrift, TINTE, FontWeight.Bold, breite = innen(tageBreit) - if (t.istGeburtstag) TORTE else 0f,
            zeilen = zeilen, klein = if (zeilen == 1) 6.4f else schrift, luft = reihe / schrift * 0.88f,
        )
    }
    val woche = MonatsWoche.verteilen(montag, tage, anzahl) { t -> satz(t, 1, 3).zeilen }
    woche.stuecke.forEach { s ->
        val farben = d.farben(s.termin)
        val y = oben + s.reihe * reihe
        val r = Rect(x(s.spalte) + if (s.offenLinks) 0f else 2.5f, y + 0.6f, x(s.spalte + s.breite - 1) + breit - if (s.offenRechts) 0f else 2.5f, y + s.zeilen * reihe - 0.6f)
        clipPath(rund(r, 2.5f)) {
            drawRect(farben.first().zart(if (s.termin.mehrtaegig) 0.26f else 0.13f), r.topLeft, r.size)
            streifen(farben, r.left, r.top, 2.6f, r.height)
        }
        val satz = satz(s.termin, s.breite, s.zeilen)
        val torte = if (s.termin.istGeburtstag) TORTE else 0f
        if (torte > 0f) kleineTorte(r.left + 4.6f, r.top + 1.2f, TORTE - 1.6f)
        setze(satz, r.left + 5f + torte, r.top + (r.height - satz.hoehe) / 2)
    }
    woche.mehr.forEachIndexed { i, n ->
        if (n > 0) setze(d.stift.satz("+$n weitere", 6.6f, LEISE, FontWeight.Bold), x(i) + 5f, oben + (anzahl - 1) * reihe + 1.5f)
    }
}

/** Wer welche Farbe hat, mittig in einer Zeile. */
private fun DrawScope.legende(d: Druck, leute: List<Person>, mitte: Float, y: Float, breite: Float) {
    var g = 10f
    fun saetze() = leute.map { d.stift.satz(it.name, g, TINTE, FontWeight.Bold) }
    var s = saetze()
    while (s.sumOf { it.breite.toDouble() + 26 } > breite && g > 5f) { g -= 0.5f; s = saetze() }
    val gesamt = s.sumOf { it.breite.toDouble() + 26 }.toFloat() - 14f
    feld(Rect(mitte - gesamt / 2 - 10f, y - 2f, mitte + gesamt / 2 + 10f, y + 17f), 9.5f)
    var x = mitte - gesamt / 2
    s.forEachIndexed { i, satz ->
        drawCircle(farbe(leute[i]), 4f, Offset(x + 4f, y + 7.5f))
        setze(satz, x + 12f, y + 7.5f - satz.hoehe / 2)
        x += satz.breite + 26f
    }
}

// ---------------- Woche ----------------

/** Eine Woche in acht Feldern: sieben Tage und ein Feld für Aufgaben ohne Tag und Notizen. */
internal fun DrawScope.woche(d: Druck, montag: LocalDate, blatt: Size) {
    // Die Wochenmitte entscheidet, zu welchem Monat die Woche gehört
    val j = jahreszeitFuer(montag.plusDays(3).withDayOfMonth(1))
    val akzent = d.auftrag.design.akzent(montag.plusDays(3))
    val stift = d.stift
    val oben = 66f
    val f = Flaeche(blatt, oben, if (d.auftrag.mitBild) 34f else RAND, montag.plusDays(3))
    grund(d, j, f)
    val sonntag = montag.plusDays(6)
    val von = if (montag.month == sonntag.month) "${montag.dayOfMonth}." else tagMonat.format(montag)
    titel(d, "$von bis ${tagMonat.format(sonntag)} ${sonntag.year}", blatt.width / 2, 15f, oben - 20f, akzent, blatt.width * 0.5f)
    val kw = stift.satz(Zeitraum.kwText(montag), 9.5f, akzent, FontWeight.ExtraBold)
    // Über der Überschrift, die Ecken gehören dem Bild
    if (d.auftrag.mitBild) feld(Rect(Offset(blatt.width / 2 - kw.breite / 2 - 8f, 4f), Size(kw.breite + 16f, 14f)), 7f)
    setzeMittig(kw, blatt.width / 2, 11f - kw.hoehe / 2)

    val luecke = 8f
    val unten = blatt.height - f.unten
    val b = (blatt.width - 2 * RAND - 3 * luecke) / 4
    val h = (unten - oben - luecke) / 2
    val essen = if (d.auftrag.mitEssen && !d.auftrag.leer) Essen.woche(d.essen, montag).toMap() else emptyMap()
    val bekannt = d.daten.personen.map { it.id }.toSet()
    repeat(8) { i ->
        val r = Rect(Offset(RAND + (i % 4) * (b + luecke), oben + (i / 4) * (h + luecke)), Size(b, h))
        feld(r, 9f, maxOf(0.95f, d.auftrag.design.deckung))
        if (i < 7) {
            val tag = montag.plusDays(i.toLong())
            val pflichten = if (d.auftrag.mitAufgaben && !d.auftrag.leer) {
                Aufgaben.liste(d.aufgaben, d.haken, tag, personen = bekannt).heute
                    .filter { p -> p.leute.isEmpty() || p.leute.any { it in d.auftrag.personen } }
                    .map { p -> p.aufgabe.titel + p.leute.mapNotNull { d.daten.person(it)?.name }.let { if (it.isEmpty()) "" else " (${it.joinToString(", ")})" } }
            } else {
                emptyList()
            }
            tagesFeld(d, tag, montag, r, akzent, pflichten, essen[tag].orEmpty().map { it.mahlzeit.text to Essen.titelOhneBild(it) })
        } else {
            val offen = if (d.auftrag.mitAufgaben && !d.auftrag.leer) Aufgaben.liste(d.aufgaben, d.haken, montag, personen = bekannt).irgendwann.filter { it.tag == null }.map { it.aufgabe }.distinct() else emptyList()
            notizFeld(d, r, akzent, offen.map { it.titel })
        }
        rahmen(r, akzent, 1.2f, 9f)
    }
    vordergrund(d.auftrag.design, f, Rect(RAND, oben, blatt.width - RAND, unten))
}

private fun DrawScope.tagesFeld(d: Druck, tag: LocalDate, montag: LocalDate, r: Rect, akzent: Color, pflichten: List<String>, essen: List<Pair<String, String>>) {
    val stift = d.stift
    val kopf = 24f
    val frei = d.frei(tag)
    val farbe = if (frei) ROT else akzent
    val besonders = d.daten.besondereAm(tag)
    clipPath(rund(r, 9f)) { drawRect((if (besonders?.ferien != null) FERIEN.zart(0.45f) else akzent.zart(0.13f)), r.topLeft, Size(r.width, kopf)) }
    val name = stift.satz(wochentag.format(tag), 12f, farbe, FontWeight.ExtraBold)
    setze(name, r.left + 8f, r.top + (kopf - name.hoehe) / 2)
    val zahl = stift.satz("${tag.dayOfMonth}.", 14f, farbe, FontWeight.ExtraBold)
    setze(zahl, r.right - 8f - zahl.breite, r.top + (kopf - zahl.hoehe) / 2)
    (besonders?.feiertag ?: d.ferienBeginn(tag, montag))?.let {
        val platz = r.width - name.breite - zahl.breite - 26f
        val s = stift.satz(it, 7.4f, if (besonders?.feiertag != null) ROT else Color(0xFF6B4300), FontWeight.Bold, breite = platz, zeilen = 2, klein = 5f, ausrichtung = TextAlign.End, luft = 1.05f)
        setze(s, r.right - 13f - zahl.breite - s.breite, r.top + (kopf - s.hoehe) / 2)
    }

    // Essen steht immer ganz unten
    var unten = r.bottom - 5f
    if (d.auftrag.leer && d.auftrag.mitEssen) {
        val band = Rect(r.left + 5f, unten - 26f, r.right - 5f, unten)
        drawRoundRect(Color(0xFFFFF0D9), band.topLeft, band.size, CornerRadius(5f))
        setze(stift.satz("Essen", 7f, Color(0xFFA06A1C), FontWeight.ExtraBold), band.left + 5f, band.top + 4f)
    }
    if (essen.isNotEmpty()) {
        val zeilen = essen.map { (wann, was) -> stift.satz(if (essen.size > 1) "$wann: $was" else was, 8.4f, Color(0xFF6B4300), FontWeight.Bold, breite = r.width - 48f, zeilen = 2, klein = 7f) }
        val hoch = zeilen.sumOf { it.hoehe.toDouble() }.toFloat() + 6f
        val band = Rect(r.left + 5f, unten - hoch, r.right - 5f, unten)
        drawRoundRect(Color(0xFFFFF0D9), band.topLeft, band.size, CornerRadius(5f))
        setze(stift.satz("Essen", 7f, Color(0xFFA06A1C), FontWeight.ExtraBold), band.left + 5f, band.top + 4f)
        var y = band.top + 3f
        zeilen.forEach { setze(it, band.left + 31f, y); y += it.hoehe }
        unten = band.top - 3f
    }

    // Termine und Aufgaben: wird es eng, wird die Schrift kleiner, erst dann fällt etwas weg
    val termine = d.am(tag)
    var g = 9.6f
    var saetze: List<Pair<Termin?, Satz>>
    while (true) {
        saetze = termine.map { t ->
            val f = d.farben(t).first()
            val leute = d.daten.personenVon(t).takeIf { it.size < d.auftrag.personen.size || it.size == 1 }.orEmpty()
            val wer = if (t.istGeburtstag || leute.isEmpty()) "" else " · " + leute.joinToString(", ") { it.name }
            t to stift.satz(terminText(t.copy(titel = t.titel + wer), f, mitEnde = true), g, breite = r.width - 22f - if (t.istGeburtstag) TORTE + 2f else 0f, zeilen = 3)
        } + pflichten.map { null to stift.satz(it, g * 0.92f, LEISE, FontWeight.Bold, breite = r.width - 28f, zeilen = 2) }
        if (r.top + kopf + 5f + saetze.sumOf { it.second.hoehe.toDouble() + 3 } <= unten || g <= 6f) break
        g -= 0.4f
    }
    var y = r.top + kopf + 5f
    saetze.forEachIndexed { i, (t, s) ->
        if (y + s.hoehe > unten) {
            // Der Rest passt auch klein nicht mehr
            if (y + 7f <= unten + 3f) setze(stift.satz("+${saetze.size - i} weitere", 6.6f, LEISE, FontWeight.Bold), r.left + 14f, y - 1f)
            return
        }
        if (t != null) {
            clipPath(rund(Rect(r.left + 7f, y + 0.5f, r.left + 10f, y + s.hoehe - 0.5f), 1.5f)) { streifen(d.farben(t), r.left + 7f, y, 3f, s.hoehe) }
            if (t.istGeburtstag) kleineTorte(r.left + 14f, y + 1.4f, TORTE)
            setze(s, r.left + 14f + if (t.istGeburtstag) TORTE + 2f else 0f, y)
        } else {
            kaestchen(r.left + 7f, y + s.hoehe / s.zeilen / 2, 7f)
            setze(s, r.left + 19f, y)
        }
        y += s.hoehe + 3f
    }
}

/** Kästchen zum Abhaken mit dem Stift, [y] ist die Mitte. */
private fun DrawScope.kaestchen(x: Float, y: Float, b: Float) =
    drawRoundRect(LEISE, Offset(x, y - b / 2), Size(b, b), CornerRadius(1.6f), style = Stroke(0.9f))

private fun DrawScope.notizFeld(d: Druck, r: Rect, akzent: Color, aufgaben: List<String>) {
    val stift = d.stift
    clipPath(rund(r, 9f)) { drawRect(akzent.zart(0.13f), r.topLeft, Size(r.width, 24f)) }
    val titel = stift.satz(if (aufgaben.isEmpty()) "Notizen" else "Aufgaben und Notizen", 12f, akzent, FontWeight.ExtraBold, breite = r.width - 16f, klein = 8f)
    setze(titel, r.left + 8f, r.top + (24f - titel.hoehe) / 2)
    var y = r.top + 30f
    // Mindestens die Hälfte bleibt zum Schreiben frei
    for ((i, a) in aufgaben.withIndex()) {
        val s = stift.satz(a, 9f, TINTE, FontWeight.SemiBold, breite = r.width - 28f, zeilen = 2)
        if (y + s.hoehe > r.center.y + 10f) {
            setze(stift.satz("+${aufgaben.size - i} weitere", 6.6f, LEISE, FontWeight.Bold), r.left + 19f, y)
            y += 10f
            break
        }
        kaestchen(r.left + 7f, y + s.hoehe / s.zeilen / 2, 7f)
        setze(s, r.left + 19f, y)
        y += s.hoehe + 3f
    }
    y += 14f
    while (y < r.bottom - 6f) {
        drawLine(akzent.copy(alpha = 0.35f), Offset(r.left + 9f, y), Offset(r.right - 9f, y), 0.6f)
        y += 19f
    }
}

// ---------------- Jahreskalender ----------------

private fun DrawScope.jahresbild(d: Druck, monat: Int, feld: Rect) {
    val fotos = d.fotos
    // Deckblatt und Januar teilen sich das erste Foto; sind es weniger als zwölf, geht es wieder von vorn los
    val foto = if (fotos == null || fotos.anzahl == 0) null else fotos.laden((monat - 1).coerceAtLeast(0) % fotos.anzahl)
    if (foto != null) fotoFuellen(foto, feld) else monatsZeichnung(monat, feld)
}

internal fun DrawScope.deckblatt(d: Druck, jahr: LocalDate, blatt: Size) {
    val farbe = Color(0xFF1F6B5E)
    jahresbild(d, 0, Rect(Offset.Zero, blatt))
    val kasten = Rect(blatt.width * 0.14f, blatt.height * 0.66f, blatt.width * 0.86f, blatt.height * 0.9f)
    feld(kasten, 18f, 0.92f)
    setzeMittig(d.stift.satz("Unser Jahr", 34f, farbe, FontWeight.Normal, schrift = Pacifico, luft = 1.7f), blatt.width / 2, kasten.top + 4f)
    setzeMittig(d.stift.satz("${jahr.year}", 74f, Color(0xFFD9691E), FontWeight.ExtraBold, luft = 1.1f), blatt.width / 2, kasten.top + 52f)
    val namen = d.auftrag.personen.mapNotNull { d.daten.person(it)?.name }
    if (namen.isNotEmpty()) {
        val s = d.stift.satz(namen.joinToString(" · "), 15f, TINTE, FontWeight.Bold, breite = kasten.width - 30f, zeilen = 2, klein = 9f, ausrichtung = TextAlign.Center)
        setzeMittig(s, blatt.width / 2, kasten.top + 52f + 82f + (kasten.height - 134f - s.hoehe).coerceAtLeast(0f) / 2 - 3f)
    }
}

/** Oben das Bild, darunter der Monat mit Geburtstagen, Feiertagen und Ferien und viel Platz zum Schreiben. */
internal fun DrawScope.jahresblatt(d: Druck, erster: LocalDate, blatt: Size) {
    val design = d.auftrag.design
    val akzent = design.akzent(erster)
    val stift = d.stift
    val bild = blatt.width * 0.72f
    // „Jahreszeiten“ und „Schlicht“: Bild bis an den Rand. Sonst liegt es gerahmt auf dem Papier des Designs
    val gerahmt = design != Druckdesign.JAHRESZEIT && design != Druckdesign.SCHLICHT
    val f = Flaeche(blatt, bild * 0.24f, if (gerahmt) 46f else RAND, erster)
    if (gerahmt) {
        hintergrund(design, f, jahreszeitFuer(erster))
        val rahmen = Rect(RAND, RAND, blatt.width - RAND, bild)
        drawRoundRect(Color.White, rahmen.topLeft - Offset(5f, 5f), Size(rahmen.width + 10f, rahmen.height + 10f), CornerRadius(12f))
        clipPath(rund(rahmen, 9f)) { jahresbild(d, erster.monthValue, rahmen) }
    } else {
        jahresbild(d, erster.monthValue, Rect(0f, 0f, blatt.width, bild))
    }
    val stil = design.titelstil(akzent)
    val name = monatName.format(erster).let { if (stil.gesperrt) it.uppercase(Zeitraum.DEUTSCH) else it }
    val titel = stift.satz(name, if (stil.gesperrt) 25f else 34f, stil.farbe, stil.dicke, schrift = stil.schrift, luft = if (stil.schrift == Pacifico) 1.7f else 1.2f, sperrung = if (stil.gesperrt) 0.2f else 0f)
    setze(titel, RAND + 2f, bild + 24f - titel.hoehe / 2 + 1f)
    val jahr = stift.satz("${erster.year}", 22f, when (design) { Druckdesign.WELTALL -> Color.White; Druckdesign.MEER -> akzent; else -> LEISE }, FontWeight.Bold)
    setze(jahr, blatt.width - RAND - 2f - jahr.breite, bild + 24f - jahr.hoehe / 2)

    val start = Woche.beginn(erster)
    val letzter = erster.plusMonths(1).minusDays(1)
    val wochen = generateSequence(start) { it.plusWeeks(1) }.takeWhile { it <= letzter }.toList()
    val tabelle = Rect(RAND, bild + 50f, blatt.width - RAND, blatt.height - f.unten)
    val kopf = 16f
    val breit = tabelle.width / 7
    val hoch = (tabelle.height - kopf) / wochen.size
    val geburtstage = d.geburtstage(erster.year)
    fun x(i: Int) = tabelle.left + i * breit
    fun y(i: Int) = tabelle.top + kopf + i * hoch
    if (gerahmt) feld(tabelle, deckung = design.deckung)
    clipPath(rund(tabelle)) {
        drawRect(akzent.zart(0.15f), tabelle.topLeft, Size(tabelle.width, kopf))
        Woche.tage().forEachIndexed { i, t ->
            val s = stift.satz(kurz(t), 10f, if (t == DayOfWeek.SUNDAY) ROT else akzent, FontWeight.ExtraBold)
            setzeMittig(s, x(i) + breit / 2, tabelle.top + (kopf - s.hoehe) / 2)
        }
        wochen.forEachIndexed { w, montag ->
            val tage = List(7) { montag.plusDays(it.toLong()) }
            tage.forEachIndexed { i, tag ->
                if (tag.month != erster.month) return@forEachIndexed
                val frei = d.frei(tag)
                if (frei) drawRect(akzent.copy(alpha = 0.07f), Offset(x(i), y(w)), Size(breit, hoch))
                val zahl = stift.satz("${tag.dayOfMonth}", 15f, if (frei) ROT else TINTE, FontWeight.ExtraBold)
                setze(zahl, x(i) + 4f, y(w) + 1f)
                d.daten.besondereAm(tag)?.feiertag?.let {
                    val f = stift.satz(it, 6.6f, ROT, FontWeight.Bold, breite = breit - zahl.breite - 10f, zeilen = 2, klein = 5f, luft = 1.05f)
                    setze(f, x(i) + 7f + zahl.breite, y(w) + 1f + (zahl.hoehe - f.hoehe) / 2)
                }
                val feiern = geburtstage[tag].orEmpty()
                var gy = y(w) + zahl.hoehe + 1f
                val unten = y(w) + hoch - FERIEN_HOCH
                feiern.forEach { t ->
                    val s = stift.satz(terminText(t, TINTE), 7.4f, d.farben(t).first(), FontWeight.ExtraBold, breite = breit - 9f - TORTE, zeilen = if (feiern.size == 1) 2 else 1, klein = 5.4f, luft = 1.08f)
                    if (gy + s.hoehe > unten + 1f) return@forEach
                    kleineTorte(x(i) + 4f, gy + 0.6f, TORTE - 1.4f)
                    setze(s, x(i) + 4f + TORTE, gy)
                    gy += s.hoehe + 1f
                }
            }
            ferienBand(d, tage.map { it.takeIf { t -> t.month == erster.month } }, ::x, breit, y(w) + hoch - FERIEN_HOCH)
            if (w > 0) drawLine(akzent.copy(alpha = 0.4f), Offset(tabelle.left, y(w)), Offset(tabelle.right, y(w)), 0.7f)
        }
        for (i in 1..6) drawLine(akzent.copy(alpha = 0.4f), Offset(x(i), tabelle.top), Offset(x(i), tabelle.bottom), 0.7f)
    }
    rahmen(tabelle, akzent, 1.3f)
}

// ---------------- Geburtstage ----------------

/** Alle Geburtstage des Jahres auf einer Seite, nach Monaten, mit Platz für neue. */
internal fun DrawScope.geburtstagsblatt(d: Druck, jahr: LocalDate, blatt: Size) {
    // Bei den anderen Designs richtet sich das Bild nach dem Sommer, der ist am buntesten
    val sommer = jahr.withMonth(6)
    val akzent = if (d.auftrag.design == Druckdesign.JAHRESZEIT) akzent(Jahreszeit.GEBURTSTAG) else d.auftrag.design.akzent(sommer)
    val stift = d.stift
    val oben = if (d.auftrag.mitBild) 100f else 70f
    val f = Flaeche(blatt, if (d.auftrag.design == Druckdesign.JAHRESZEIT) 44f else oben, if (d.auftrag.mitBild) 72f else RAND, sommer)
    grund(d, Jahreszeit.GEBURTSTAG, f)
    titel(d, "Geburtstage ${jahr.year}", blatt.width / 2, oben - 66f, 56f, akzent, blatt.width * 0.56f)
    val alle = d.geburtstage(jahr.year)
    val luecke = 9f
    val unten = blatt.height - f.unten
    val b = (blatt.width - 2 * RAND - 2 * luecke) / 3
    // Zeilen so hoch, wie der vollste Monat sie braucht, damit nichts wegfällt
    val reihen = (0..3).map { r -> (1..3).maxOf { m -> alle.count { it.key.monthValue == r * 3 + m } }.coerceAtLeast(5) + 1.6f }
    val jeZeile = (unten - oben - 3 * luecke) / reihen.sum()
    var y = oben
    reihen.forEachIndexed { r, hoch ->
        repeat(3) { s ->
            val monat = r * 3 + s + 1
            val feld = Rect(Offset(RAND + s * (b + luecke), y), Size(b, hoch * jeZeile))
            geburtstagsMonat(d, jahr.withMonth(monat), alle.filterKeys { it.monthValue == monat }.toSortedMap().values.flatten(), feld, jeZeile)
        }
        y += hoch * jeZeile + luecke
    }
    vordergrund(d.auftrag.design, f, Rect(RAND, oben, blatt.width - RAND, unten))
}

private fun DrawScope.geburtstagsMonat(d: Druck, monat: LocalDate, liste: List<Termin>, r: Rect, zeile: Float) {
    val stift = d.stift
    val akzent = if (d.auftrag.design == Druckdesign.JAHRESZEIT || d.auftrag.design == Druckdesign.AQUARELL) d.auftrag.design.akzent(monat) else d.auftrag.design.akzent(monat.withMonth(6))
    val kopf = zeile * 1.35f
    feld(r, 8f, maxOf(0.95f, d.auftrag.design.deckung))
    clipPath(rund(r, 8f)) { drawRect(akzent.zart(0.17f), r.topLeft, Size(r.width, kopf)) }
    val titel = stift.satz(monatName.format(monat), (kopf * 0.58f).coerceIn(6f, 14f), akzent, FontWeight.ExtraBold)
    setze(titel, r.left + 9f, r.top + (kopf - titel.hoehe) / 2)
    var y = r.top + kopf
    val g = (zeile * 0.56f).coerceIn(4.5f, 10f)
    while (y + zeile <= r.bottom + 0.5f) {
        val t = liste.getOrNull(((y - r.top - kopf) / zeile + 0.5f).toInt())
        if (t != null) {
            val tag = stift.satz("${t.beginn.dayOfMonth}.", g, TINTE, FontWeight.ExtraBold)
            setze(tag, r.left + 9f + g * 1.7f - tag.breite, y + (zeile - tag.hoehe) / 2)
            val alter = t.alter?.let { stift.satz("wird $it", g * 0.9f, LEISE, FontWeight.Bold) }
            val name = t.geburtstagName ?: t.geburtstagVon?.let { d.daten.person(it)?.name } ?: t.titel
            val s = stift.satz(name, g, d.farben(t).first(), FontWeight.Bold, breite = r.width - 26f - g * 1.7f - (alter?.breite ?: 0f), klein = g * 0.7f)
            setze(s, r.left + 13f + g * 1.7f, y + (zeile - s.hoehe) / 2)
            alter?.let { setze(it, r.right - 9f - it.breite, y + (zeile - it.hoehe) / 2) }
        }
        if (y + zeile < r.bottom - 3f) drawLine(akzent.copy(alpha = 0.3f), Offset(r.left + 8f, y + zeile), Offset(r.right - 8f, y + zeile), 0.5f)
        y += zeile
    }
    rahmen(r, akzent, 1.1f, 8f)
}
