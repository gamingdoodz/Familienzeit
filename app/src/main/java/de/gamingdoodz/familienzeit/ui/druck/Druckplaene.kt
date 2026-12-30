package de.gamingdoodz.familienzeit.ui.druck

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Mahlzeit
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.daten.namenListe
import de.gamingdoodz.familienzeit.ui.gruss.sternPfad
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Pläne zum Aufhängen: Aufgaben, Essen und Notfallnummern. Maße in Punkt auf A4 wie in Druckvorlagen.

private val datum = DateTimeFormatter.ofPattern("d. MMMM yyyy", Zeitraum.DEUTSCH)
private val GOLD = Color(0xFFE9A820)

/** „KW 1 · 4. bis 10. Januar 2027“ */
private fun wochenText(montag: LocalDate): String {
    val bis = montag.plusDays(6)
    val von = if (montag.month == bis.month) "${montag.dayOfMonth}." else tagMonat.format(montag)
    return "${Zeitraum.kwText(montag)} · $von bis ${datum.format(bis)}"
}

/** Kleine Zeile zur Überschrift, auf Bildern mit weißem Feld. [y] ist die Mitte. */
private fun DrawScope.unterzeile(d: Druck, text: String, mitte: Float, y: Float, farbe: Color) {
    val s = d.stift.satz(text, 9.5f, farbe, FontWeight.ExtraBold)
    if (d.auftrag.mitBild) feld(Rect(Offset(mitte - s.breite / 2 - 8f, y - 7.5f), Size(s.breite + 16f, 15f)), 7.5f)
    setzeMittig(s, mitte, y - s.hoehe / 2)
}

// ---------------- Aufgabenplan ----------------

/** Eine Aufgabe in der Woche. [tage]: wann sie dran ist; leer: irgendwann in der Woche. */
internal data class Planzeile(val titel: String, val sterne: Int, val tage: Set<LocalDate>)

/** Zeilen einer Person, mehrerer zusammen oder (ohne [leute]) für den, der Zeit hat. */
internal data class Plangruppe(val leute: List<String>, val zeilen: List<Planzeile>)

/**
 * Wer in der Woche ab [montag] was macht. Beim Abwechseln steht jeder nur an seinen Tagen, Erledigtes fällt weg.
 * [mitOffenen]: auch Aufgaben ohne Tag und liegen gebliebene (nur auf dem ersten Blatt, sonst stehen sie auf jedem).
 */
internal fun plangruppen(
    aufgaben: List<Aufgabe>, haken: List<Haken>, bekannt: Set<String>, personen: List<String>, montag: LocalDate, mitOffenen: Boolean = true,
): List<Plangruppe> {
    val tage = List(7) { montag.plusDays(it.toLong()) }
    val gruppen = linkedMapOf<List<String>, MutableList<Planzeile>>()
    aufgaben.sortedBy { Aufgaben.titelOhneBild(it).lowercase(Zeitraum.DEUTSCH) }.forEach { a ->
        val jeTag = tage.flatMap { tag -> Aufgaben.liste(listOf(a), haken, tag, personen = bekannt).heute.map { it.leute to tag } }
        val offen = if (!mitOffenen || a.wiederkehrend) emptyList() else {
            Aufgaben.liste(listOf(a), haken, montag, personen = bekannt).let { l -> l.ueberfaellig + l.irgendwann.filter { it.tag == null } }
        }
        jeTag.groupBy({ it.first }, { it.second }).forEach { (leute, wann) ->
            gruppen.getOrPut(leute) { mutableListOf() } += Planzeile(Aufgaben.titelOhneBild(a), a.sterne, wann.toSet())
        }
        offen.forEach { p -> gruppen.getOrPut(p.leute) { mutableListOf() } += Planzeile(Aufgaben.titelOhneBild(a), a.sterne, emptySet()) }
    }
    // Erst jede Person in ihrer Reihenfolge, dann gemeinsame, zuletzt die für alle
    return gruppen.filterKeys { l -> l.isEmpty() || l.any { it in personen } }
        .map { (leute, zeilen) -> Plangruppe(leute, zeilen) }
        .sortedWith(compareBy({ if (it.leute.isEmpty()) 2 else if (it.leute.size > 1) 1 else 0 }, { personen.indexOf(it.leute.firstOrNull()) }))
}

private class Reihe(val hoehe: Float, val malen: DrawScope.(Float) -> Unit)

/** Eine Zeile pro Aufgabe, ein Kästchen an jedem Tag, an dem sie dran ist. Auch für Kinder ohne Handy. */
internal fun DrawScope.aufgabenplan(d: Druck, montag: LocalDate, blatt: Size) {
    val stift = d.stift
    val akzent = d.auftrag.design.akzent(montag.plusDays(3))
    val oben = 80f
    val f = Flaeche(blatt, oben, if (d.auftrag.mitBild) 42f else RAND, montag.plusDays(3))
    grund(d, jahreszeitFuer(montag.plusDays(3).withDayOfMonth(1)), f)
    titel(d, "Unsere Aufgaben", blatt.width / 2, 8f, 50f, akzent, blatt.width * 0.5f)
    unterzeile(d, wochenText(montag), blatt.width / 2, 66f, akzent)

    val tabelle = Rect(RAND, oben, blatt.width - RAND, blatt.height - f.unten)
    val kopf = 24f
    val links = 224f
    val breit = (tabelle.width - links) / 7
    val tage = List(7) { montag.plusDays(it.toLong()) }
    fun x(i: Int) = tabelle.left + links + i * breit
    val platz = tabelle.height - kopf

    val leute = d.auftrag.personen.mapNotNull { d.daten.person(it) }
    val gruppen = if (d.auftrag.leer) emptyList() else {
        plangruppen(d.aufgaben, d.haken, d.daten.personen.map { it.id }.toSet(), d.auftrag.personen, montag, montag == d.auftrag.beginn(0))
    }
    // Wird es voll, werden die Zeilen niedriger. Unter 12 Punkt liest es niemand mehr
    val teile = gruppen.sumOf { it.zeilen.size } + gruppen.size * 0.8f
    val zeile = if (teile > 0f) (platz / teile).coerceIn(12f, 25f) else 25f

    fun ueberschrift(name: String, farbe: Color, hoch: Float) = Reihe(hoch) { y ->
        drawRect(farbe.zart(0.22f), Offset(tabelle.left, y), Size(tabelle.width, hoch))
        val s = stift.satz(name, (hoch * 0.62f).coerceAtMost(13f), farbe, FontWeight.ExtraBold, breite = tabelle.width - 20f, klein = 7f)
        setze(s, tabelle.left + 9f, y + (hoch - s.hoehe) / 2)
    }

    fun aufgabe(z: Planzeile?, farbe: Color, hoch: Float) = Reihe(hoch) { y ->
        val seite = (hoch * 0.62f).coerceAtMost(15f)
        fun kasten(mitte: Float) {
            val o = Offset(mitte - seite / 2, y + (hoch - seite) / 2)
            drawRoundRect(Color.White, o, Size(seite, seite), CornerRadius(3f))
            drawRoundRect(farbe, o, Size(seite, seite), CornerRadius(3f), style = Stroke(1.3f))
        }
        drawLine(akzent.copy(alpha = 0.25f), Offset(tabelle.left, y + hoch), Offset(tabelle.right, y + hoch), 0.5f)
        if (z == null) {
            repeat(7) { kasten(x(it) + breit / 2) }
            return@Reihe
        }
        val sterne = z.sterne * 9f
        val zweizeilig = hoch >= 21f
        val b = links - 18f - sterne
        val s = stift.satz(z.titel, (hoch * 0.58f).coerceAtMost(12.5f), TINTE, FontWeight.Bold, breite = b, klein = if (zweizeilig) 9.6f else 6.5f)
            .let { if (it.gekuerzt && zweizeilig) stift.satz(z.titel, 9.6f, TINTE, FontWeight.Bold, breite = b, zeilen = 2, klein = 7.6f, luft = 1.05f) else it }
        setze(s, tabelle.left + 9f, y + (hoch - s.hoehe) / 2)
        repeat(z.sterne) { drawPath(sternPfad(Offset(tabelle.left + links - 7f - it * 9f, y + hoch / 2), 4.4f), GOLD) }
        if (z.tage.isEmpty()) {
            // Ohne festen Tag: ein Kästchen für die ganze Woche
            val text = stift.satz("irgendwann in dieser Woche", (hoch * 0.45f).coerceAtMost(9f), LEISE, FontWeight.SemiBold)
            val b = seite + 6f + text.breite
            val start = tabelle.left + links + (tabelle.width - links - b) / 2
            drawRect(Color.White, Offset(tabelle.left + links + 1f, y + 0.8f), Size(tabelle.width - links - 1f, hoch - 1.6f))
            kasten(start + seite / 2)
            setze(text, start + seite + 6f, y + (hoch - text.hoehe) / 2)
        } else {
            tage.forEachIndexed { i, t -> if (t in z.tage) kasten(x(i) + breit / 2) }
        }
    }

    val reihen = buildList<Reihe> {
        gruppen.forEach { g ->
            val wer = g.leute.mapNotNull { d.daten.person(it) }
            val farbe = if (wer.size == 1) farbe(wer.first()) else farbe(null)
            add(ueberschrift(if (wer.isEmpty()) "Wer Zeit hat" else namenListe(wer.map { it.name }), farbe, zeile * 0.8f))
            g.zeilen.forEach { add(aufgabe(it, farbe, zeile)) }
        }
        val rest = platz - sumOf { it.hoehe.toDouble() }.toFloat()
        if (gruppen.isEmpty()) {
            // Leeres Blatt: gleich viele Zeilen für jeden
            val namen = if (leute.isEmpty()) List(3) { "" } else leute.map { if (d.auftrag.leer && !d.auftrag.mitNamen) "" else it.name }
            val je = ((platz / namen.size - 20f) / 25f).toInt().coerceIn(1, 8)
            val hoch = (platz / namen.size - 20f) / je
            namen.forEachIndexed { i, n ->
                add(ueberschrift(n, farbe(leute.getOrNull(i)), 20f))
                repeat(je) { add(aufgabe(null, farbe(leute.getOrNull(i)), hoch)) }
            }
        } else if (rest >= 45f) {
            val mehr = ((rest - 20f) / 25f).toInt()
            add(ueberschrift("Und noch", farbe(null), 20f))
            repeat(mehr) { add(aufgabe(null, farbe(null), (rest - 20f) / mehr)) }
        }
    }

    feld(tabelle, deckung = maxOf(0.95f, d.auftrag.design.deckung))
    clipPath(rund(tabelle)) {
        drawRect(akzent.zart(0.16f), tabelle.topLeft, Size(tabelle.width, kopf))
        tage.forEachIndexed { i, t ->
            if (d.frei(t) || t.dayOfWeek == DayOfWeek.SATURDAY) drawRect(akzent.copy(alpha = 0.06f), Offset(x(i), tabelle.top + kopf), Size(breit, platz))
            val s = stift.satz("${kurz(t.dayOfWeek)} ${t.dayOfMonth}.", 12f, if (d.frei(t)) ROT else akzent, FontWeight.ExtraBold)
            setzeMittig(s, x(i) + breit / 2, tabelle.top + (kopf - s.hoehe) / 2)
        }
        var y = tabelle.top + kopf
        for ((i, r) in reihen.withIndex()) {
            // Die letzte Zeile sagt, was nicht mehr passt
            val uebrig = tabelle.bottom - y
            if (r.hoehe > uebrig + 0.5f || i < reihen.lastIndex && r.hoehe * 2 > uebrig + 0.5f && reihen.drop(i).sumOf { it.hoehe.toDouble() } > uebrig + 0.5) {
                drawRect(Color.White, Offset(tabelle.left, y), Size(tabelle.width, uebrig))
                setze(stift.satz("+${reihen.size - i} weitere", 8f, LEISE, FontWeight.Bold), tabelle.left + 9f, y + 1f)
                break
            }
            r.malen(this, y)
            y += r.hoehe
        }
        for (i in 0..6) drawLine(akzent.copy(alpha = 0.3f), Offset(x(i), tabelle.top), Offset(x(i), tabelle.bottom), 0.6f)
        drawLine(akzent, Offset(tabelle.left, tabelle.top + kopf), Offset(tabelle.right, tabelle.top + kopf), 1.2f)
    }
    rahmen(tabelle, akzent, 1.5f)
    vordergrund(d.auftrag.design, f, tabelle)
}

// ---------------- Essensplan ----------------

/** Hochformat für den Kühlschrank: ein Tag pro Zeile, Spalten nur für Mahlzeiten, die geplant sind. */
internal fun DrawScope.essensplan(d: Druck, montag: LocalDate, blatt: Size) {
    val stift = d.stift
    val akzent = d.auftrag.design.akzent(montag.plusDays(3))
    val oben = if (d.auftrag.mitBild) 104f else 88f
    val f = Flaeche(blatt, oben, if (d.auftrag.mitBild) 62f else RAND, montag.plusDays(3))
    grund(d, jahreszeitFuer(montag.plusDays(3).withDayOfMonth(1)), f)
    titel(d, "Das gibt es zu essen", blatt.width / 2, oben - 88f, 54f, akzent, blatt.width * 0.56f)
    unterzeile(d, wochenText(montag), blatt.width / 2, oben - 22f, akzent)

    val woche = if (d.auftrag.leer) emptyMap() else Essen.woche(d.essen, montag).toMap()
    val spalten = when {
        d.auftrag.leer -> Mahlzeit.entries
        else -> Mahlzeit.entries.filter { m -> woche.values.any { tag -> tag.any { it.mahlzeit == m } } }.ifEmpty { listOf(Mahlzeit.MITTAG, Mahlzeit.ABEND) }
    }
    val tabelle = Rect(RAND, oben, blatt.width - RAND, blatt.height - f.unten)
    val kopf = 25f
    val links = 104f
    val breit = (tabelle.width - links) / spalten.size
    val hoch = (tabelle.height - kopf) / 7
    fun x(i: Int) = tabelle.left + links + i * breit
    fun y(i: Int) = tabelle.top + kopf + i * hoch
    feld(tabelle, deckung = maxOf(0.95f, d.auftrag.design.deckung))
    clipPath(rund(tabelle)) {
        drawRect(akzent.zart(0.16f), tabelle.topLeft, Size(tabelle.width, kopf))
        spalten.forEachIndexed { i, m ->
            val s = stift.satz(m.text, 13f, akzent, FontWeight.ExtraBold)
            setzeMittig(s, x(i) + breit / 2, tabelle.top + (kopf - s.hoehe) / 2)
        }
        repeat(7) { i ->
            val tag = montag.plusDays(i.toLong())
            val frei = d.frei(tag)
            val farbe = if (frei) ROT else akzent
            if (frei || tag.dayOfWeek == DayOfWeek.SATURDAY) drawRect(akzent.copy(alpha = 0.07f), Offset(tabelle.left, y(i)), Size(tabelle.width, hoch))
            val name = stift.satz(wochentag.format(tag), 14f, farbe, FontWeight.ExtraBold, breite = links - 14f, klein = 10f)
            val wann = stift.satz(tagMonat.format(tag), 9.5f, LEISE, FontWeight.Bold)
            val besonders = d.daten.besondereAm(tag)?.feiertag?.let { stift.satz(it, 8f, ROT, FontWeight.Bold, breite = links - 14f, zeilen = 2, klein = 6f, luft = 1.05f) }
            var ty = y(i) + (hoch - name.hoehe - wann.hoehe - (besonders?.hoehe ?: 0f)) / 2
            listOfNotNull(name, wann, besonders).forEach { setze(it, tabelle.left + 9f, ty); ty += it.hoehe }
            spalten.forEachIndexed { s, m ->
                val was = woche[tag].orEmpty().filter { it.mahlzeit == m }.joinToString("\n") { Essen.titelOhneBild(it) }
                if (was.isEmpty()) return@forEachIndexed
                val satz = stift.satz(was, if (spalten.size == 1) 19f else 14f, TINTE, FontWeight.Bold, breite = breit - 14f, zeilen = 4, klein = 8f, ausrichtung = TextAlign.Center, luft = 1.12f)
                setzeMittig(satz, x(s) + breit / 2, y(i) + (hoch - satz.hoehe) / 2)
            }
            if (i > 0) drawLine(akzent.copy(alpha = 0.45f), Offset(tabelle.left, y(i)), Offset(tabelle.right, y(i)), 0.8f)
        }
        drawLine(akzent, Offset(tabelle.left, y(0)), Offset(tabelle.right, y(0)), 1.2f)
        spalten.indices.forEach { drawLine(akzent.copy(alpha = if (it == 0) 1f else 0.45f), Offset(x(it), tabelle.top), Offset(x(it), tabelle.bottom), if (it == 0) 1.2f else 0.8f) }
    }
    rahmen(tabelle, akzent, 1.6f)
    vordergrund(d.auftrag.design, f, tabelle)
}

// ---------------- Notfallblatt ----------------

/** Notrufe groß, darunter die ausgewählten Nummern der Familie und Platz für weitere. Für Babysitter, Großeltern und Kinder. */
internal fun DrawScope.notfallblatt(d: Druck, tag: LocalDate, blatt: Size) {
    val stift = d.stift
    val akzent = d.auftrag.design.akzent(tag)
    val oben = if (d.auftrag.mitBild) 104f else 88f
    val f = Flaeche(blatt, oben, if (d.auftrag.mitBild) 62f else RAND, tag.withDayOfMonth(1))
    grund(d, jahreszeitFuer(tag.withDayOfMonth(1)), f)
    titel(d, "Wichtige Nummern", blatt.width / 2, oben - 88f, 54f, akzent, blatt.width * 0.56f)
    unterzeile(d, if (d.auftrag.leer) "Für den Notfall" else "Für den Notfall · Stand ${datum.format(tag)}", blatt.width / 2, oben - 22f, akzent)

    val ganz = Rect(RAND, oben, blatt.width - RAND, blatt.height - f.unten)
    // Notrufe
    val luecke = 8f
    val kachel = 82f
    val b = (ganz.width - 2 * luecke) / 3
    Infos.NOTRUFE.forEachIndexed { i, n ->
        val r = Rect(Offset(ganz.left + i * (b + luecke), ganz.top), Size(b, kachel))
        feld(r, 9f, 1f)
        clipPath(rund(r, 9f)) { drawRect(ROT.zart(if (i == 0) 0.16f else 0.07f), r.topLeft, r.size) }
        val nummer = stift.satz(n.nummer, 34f, ROT, FontWeight.ExtraBold, breite = b - 12f, klein = 20f, luft = 1.1f)
        val name = stift.satz(n.titel, 10f, TINTE, FontWeight.Bold, breite = b - 14f, zeilen = 2, klein = 7.5f, ausrichtung = TextAlign.Center, luft = 1.1f)
        val start = r.top + (kachel - nummer.hoehe - name.hoehe) / 2
        setzeMittig(nummer, r.center.x, start)
        setzeMittig(name, r.center.x, start + nummer.hoehe)
        rahmen(r, ROT, 1.6f, 9f)
    }

    val liste = Rect(ganz.left, ganz.top + kachel + luecke, ganz.right, ganz.bottom)
    feld(liste, 9f, maxOf(0.95f, d.auftrag.design.deckung))
    val innen = liste.width - 24f
    val linie = akzent.copy(alpha = 0.35f)

    /** Beschriftung und eine Linie zum Schreiben. */
    fun schreiben(text: String, y: Float, hoch: Float) {
        val s = stift.satz(text, 11f, akzent, FontWeight.ExtraBold)
        if (text.isNotEmpty()) setze(s, liste.left + 12f, y + hoch - 7f - s.hoehe * 0.82f)
        drawLine(akzent.copy(alpha = 0.6f), Offset(liste.left + 12f + if (text.isEmpty()) 0f else s.breite + 8f, y + hoch - 7f), Offset(liste.right - 12f, y + hoch - 7f), 0.8f)
    }
    // Wer den Notruf wählt, muss sagen können, wo er ist
    schreiben("Unsere Adresse", liste.top, 36f)
    var y = liste.top + 42f

    val infos = if (d.auftrag.leer) emptyList() else d.infos.filter { it.id in d.auftrag.nummern }
    val unten = liste.bottom - 6f
    var mass = 1f
    var bloecke = infos.map { eintrag(d, it, innen, mass) }
    while (y + bloecke.sumOf { it.hoehe.toDouble() } > unten && mass > 0.62f) {
        mass -= 0.06f
        bloecke = infos.map { eintrag(d, it, innen, mass) }
    }
    for ((i, r) in bloecke.withIndex()) {
        val rest = if (i < bloecke.lastIndex) 12f else 0f
        if (y + r.hoehe + rest > unten && y + bloecke.drop(i).sumOf { it.hoehe.toDouble() } > unten) {
            setze(stift.satz("+${bloecke.size - i} weitere", 8f, LEISE, FontWeight.Bold), liste.left + 12f, y + 1f)
            y = unten
            break
        }
        drawLine(linie, Offset(liste.left + 12f, y), Offset(liste.right - 12f, y), 0.6f)
        r.malen(this, y)
        y += r.hoehe
    }
    // Der Rest bleibt zum Dazuschreiben, ohne eigene Einträge mit Vorschlägen
    val vorschlaege = if (infos.isEmpty()) listOf("Handy Eltern", "Handy Eltern", "Oma und Opa", "Nachbarn", "Kinderarzt", "Hausarzt", "Zahnarzt", "Kita", "Schule") else emptyList()
    val zeilen = ((unten - y) / 34f).toInt()
    if (zeilen > 0) {
        val hoch = ((unten - y) / zeilen).coerceAtMost(40f)
        repeat(zeilen) { schreiben(vorschlaege.getOrElse(it) { "" }, y + it * hoch, hoch) }
    }
    rahmen(liste, akzent, 1.4f, 9f)
    vordergrund(d.auftrag.design, f, Rect(ganz.left, ganz.top, ganz.right, ganz.bottom))
}

private fun eintrag(d: Druck, info: Info, breite: Float, mass: Float): Reihe {
    val nummer = info.telefon.trim().takeIf { it.isNotEmpty() }?.let { d.stift.satz(it, 19f * mass, TINTE, FontWeight.ExtraBold, breite = breite * 0.52f, klein = 11f * mass) }
    val titel = d.stift.satz(
        Infos.titelOhneBild(info), 15f * mass, d.auftrag.design.akzent(d.auftrag.ab), FontWeight.ExtraBold,
        breite = breite - (nummer?.let { it.breite + 12f } ?: 0f), zeilen = 2, klein = 10f * mass, luft = 1.08f,
    )
    val text = info.notiz.trim().takeIf { it.isNotEmpty() && d.auftrag.mitNotizen }
    val notiz = text?.let { d.stift.satz(it, 10.5f * mass, LEISE, FontWeight.SemiBold, breite = breite, zeilen = 4) }
    val kopf = maxOf(titel.hoehe, nummer?.hoehe ?: 0f)
    val rand = 6f * mass
    return Reihe(kopf + (notiz?.hoehe ?: 0f) + 2 * rand) { y ->
        val x = RAND + 12f
        setze(titel, x, y + rand + (kopf - titel.hoehe) / 2)
        nummer?.let { setze(it, x + breite - it.breite, y + rand + (kopf - it.hoehe) / 2) }
        notiz?.let { setze(it, x, y + rand + kopf) }
    }
}
