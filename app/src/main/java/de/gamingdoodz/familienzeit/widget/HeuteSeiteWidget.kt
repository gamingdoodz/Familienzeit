package de.gamingdoodz.familienzeit.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.heute.Baustein
import de.gamingdoodz.familienzeit.ui.heute.Bausteinart
import de.gamingdoodz.familienzeit.ui.heute.HeuteDaten
import de.gamingdoodz.familienzeit.ui.heute.Startseite
import de.gamingdoodz.familienzeit.ui.heute.Zeile
import java.time.format.DateTimeFormatter
import java.util.Locale

// ================================================================ „Heute“: die Startseite als Widget

/** Widget „Heute“: dieselben Bausteine wie auf der Seite „Heute“. Geändert wird es dort. */
class HeuteSeiteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(300.dp, 340.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        provideContent { HeuteSeiteInhalt(quelle.heuteDaten(), quelle.bausteine(), quelle.farben(), quelle.darfSchreiben(), quelle.darfAbhaken()) }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { HeuteSeiteInhalt(WidgetQuelle.beispielHeute(), Startseite.STANDARD.bausteine, WidgetFarben(Darstellung.SYSTEM)) }
    }
}

class HeuteSeiteEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = HeuteSeiteWidget()
}

private sealed interface Stueck {
    data class Titel(val b: Baustein, val kopf: String) : Stueck
    data class Eins(val b: Baustein, val z: Zeile, val linie: Boolean, val farbe: Int?) : Stueck
    data class Gruppe(val text: String) : Stueck
    data class Mehr(val b: Baustein, val n: Int) : Stueck
    data class Eigen(val text: String, val gross: Boolean) : Stueck
    data class Knoepfe(val kacheln: List<Kachel>) : Stueck
}

private val KURZ = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)

/** Bilder und der Monat im Kleinen bleiben auf der Seite, dafür gibt es das Widget „Monat“. */
private val NUR_SEITE = setOf(Bausteinart.BILD, Bausteinart.MONAT)

private fun stuecke(d: HeuteDaten, bausteine: List<Baustein>): List<Stueck> = buildList {
    Startseite.sichtbar(bausteine.filter { it.art !in NUR_SEITE }, d::leer).forEach { b ->
        when (b.art) {
            Bausteinart.UEBERSCHRIFT -> add(Stueck.Eigen(b.text, true))
            Bausteinart.TEXT -> add(Stueck.Eigen(b.text, false))
            Bausteinart.KNOEPFE -> add(Stueck.Knoepfe(b.kacheln))
            else -> {
                val i = d.inhalt(b) ?: return@forEach
                add(Stueck.Titel(b, i.kopf))
                var gruppe = ""
                i.zeilen.forEachIndexed { n, z ->
                    val neu = z.gruppe != gruppe
                    if (neu) {
                        gruppe = z.gruppe
                        add(Stueck.Gruppe(gruppe))
                    }
                    val farbe = z.personen.firstNotNullOfOrNull { d.daten.person(it)?.farbe } ?: (-1).takeIf { b.art == Bausteinart.TERMINE }
                    add(Stueck.Eins(b, z, linie = n > 0 && !neu, farbe = farbe))
                }
                if (i.mehr > 0) add(Stueck.Mehr(b, i.mehr))
            }
        }
    }
}

@Composable
fun HeuteSeiteInhalt(
    d: HeuteDaten,
    bausteine: List<Baustein>,
    f: WidgetFarben,
    darfSchreiben: Boolean = true,
    darfAbhaken: Boolean = true,
    scrollen: Boolean = true,
) {
    val context = LocalContext.current
    val breite = LocalSize.current.width
    val seite = Ziele.kachel(context, Kachel.HEUTE)
    WidgetRahmen(f) {
        Kopf(
            oben = WidgetInhalt.WOCHENTAG.format(d.heute),
            titel = if (breite < 260.dp) KURZ.format(d.heute) else WidgetInhalt.DATUM.format(d.heute),
            f = f,
            klick = seite,
            plus = if (darfSchreiben) Ziele.neu(context, d.heute) else null,
            kompakt = breite < 200.dp,
        )
        Spacer(GlanceModifier.height(4.dp))
        // Ganz niedrig zählt der Inhalt, nicht die Überschrift darüber
        val stuecke = stuecke(d, bausteine).let { l -> if (LocalSize.current.height < 150.dp) l.filter { it !is Stueck.Titel } else l }
        if (stuecke.isEmpty()) {
            Spacer(GlanceModifier.height(4.dp))
            LeerKarte(if (breite < 200.dp) "Heute ist nichts los" else "Heute ist nichts los. Tippe hier, um die Seite „Heute“ anzupassen.", f, seite)
        } else {
            ListenSpalte(stuecke, scrollen, hoechstens = 10) { StueckZeile(it, f, darfAbhaken) }
        }
    }
}

@Composable
private fun StueckZeile(s: Stueck, f: WidgetFarben, darfAbhaken: Boolean) {
    val context = LocalContext.current
    val eng = LocalSize.current.width / schrift(context) < 200.dp
    when (s) {
        is Stueck.Titel -> Row(
            modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp, bottom = 3.dp).clickable(Ziele.kachel(context, s.b.art.kachel ?: Kachel.HEUTE)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (LocalSize.current.width >= 150.dp) {
                SymbolBild(s.b.art.symbol, 18.dp, f.primaer)
                Spacer(GlanceModifier.width(6.dp))
            }
            Text(
                s.b.art.titel,
                maxLines = 2,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = f.primaer, fontSize = if (eng) 13.sp else 14.sp, fontWeight = FontWeight.Bold),
            )
            if (s.kopf.isNotBlank() && LocalSize.current.width >= 240.dp) Text(s.kopf, maxLines = 1, style = TextStyle(color = f.textLeise, fontSize = 13.sp))
        }
        is Stueck.Gruppe -> Text(
            s.text,
            maxLines = 1,
            modifier = GlanceModifier.fillMaxWidth().padding(top = 5.dp, bottom = 1.dp),
            style = TextStyle(color = f.textLeise, fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
        is Stueck.Mehr -> Text(
            "und ${s.n} mehr",
            maxLines = 1,
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(Ziele.kachel(context, s.b.art.kachel ?: Kachel.HEUTE)),
            style = TextStyle(color = f.textLeise, fontSize = 13.sp),
        )
        is Stueck.Eigen -> Text(
            s.text,
            maxLines = 6,
            modifier = GlanceModifier.fillMaxWidth().padding(top = if (s.gross) 12.dp else 8.dp, bottom = 2.dp).clickable(Ziele.kachel(context, Kachel.HEUTE)),
            style = TextStyle(color = f.text, fontSize = if (s.gross) 17.sp else 14.sp, fontWeight = if (s.gross) FontWeight.Bold else FontWeight.Normal),
        )
        is Stueck.Knoepfe -> Column(GlanceModifier.fillMaxWidth().padding(top = 8.dp)) {
            val spalten = spalten(context, LocalSize.current.width - 28.dp)
            s.kacheln.chunked(spalten).forEach { KnopfReihe(it, spalten, f, mitText = true) }
        }
        is Stueck.Eins -> InhaltZeile(s, f, eng, darfAbhaken)
    }
}

@Composable
private fun InhaltZeile(s: Stueck.Eins, f: WidgetFarben, eng: Boolean, darfAbhaken: Boolean) {
    val b = s.b
    val z = s.z
    val context = LocalContext.current
    val haken = z.haken?.takeIf { darfAbhaken || b.art != Bausteinart.EINKAUF }
    val klick: Action = when {
        haken != null && b.art == Bausteinart.EINKAUF ->
            actionRunCallback<EinkaufAbhaken>(actionParametersOf(EinkaufAbhaken.ID to haken, EinkaufAbhaken.ERLEDIGT to true))
        haken != null && b.art == Bausteinart.AUFGABEN ->
            actionRunCallback<AufgabeAbhaken>(actionParametersOf(AufgabeAbhaken.SCHLUESSEL to haken, AufgabeAbhaken.ERLEDIGT to true))
        z.termin != null && z.tag != null -> Ziele.termin(context, z.termin.id, z.tag)
        else -> Ziele.kachel(context, b.art.kachel ?: Kachel.HEUTE)
    }
    Column(GlanceModifier.fillMaxWidth()) {
        if (s.linie) Trennlinie(f)
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 6.dp).clickable(klick).semantics {
                contentDescription = listOf(z.vorn, z.titel, z.unten, z.rechts).filter { it.isNotBlank() }.joinToString(", ") + if (haken != null) ", tippen zum Abhaken" else ""
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (haken != null) {
                Abhaken(false, f.primaer, f, if (eng) 20.dp else 24.dp)
                Spacer(GlanceModifier.width(if (eng) 6.dp else 10.dp))
            } else if (s.farbe != null && !eng) {
                Punkt(f.person(s.farbe), 10.dp)
                Spacer(GlanceModifier.width(8.dp))
            }
            if (z.vorn.isNotBlank() && !eng) {
                Text(z.vorn, maxLines = 1, style = TextStyle(color = f.text, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.width(8.dp))
            }
            Column(GlanceModifier.defaultWeight()) {
                if (z.vorn.isNotBlank() && eng) Text(z.vorn, maxLines = 1, style = TextStyle(color = f.text, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                Text(z.titel, maxLines = 3, style = TextStyle(color = f.text, fontSize = if (eng) 13.sp else 15.sp, fontWeight = FontWeight.Medium))
                val unten = if (eng) listOf(z.unten, z.rechts).filter { it.isNotBlank() }.joinToString(" · ") else z.unten
                if (unten.isNotBlank()) Text(unten, maxLines = 3, style = TextStyle(color = f.textLeise, fontSize = if (eng) 12.sp else 13.sp))
            }
            if (z.rechts.isNotBlank() && !eng) {
                Spacer(GlanceModifier.width(8.dp))
                Text(z.rechts, maxLines = 2, style = TextStyle(color = f.textLeise, fontSize = 13.sp, textAlign = TextAlign.End))
            }
        }
    }
}

// ================================================================ „Knöpfe“: direkt zu den eigenen Funktionen

/** Widget „Knöpfe“: ein Tipp öffnet die gewählte Funktion. Welche, steht beim Einrichten. */
class KnoepfeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(300.dp, 110.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val quelle = WidgetQuelle.laden(context)
        WidgetWahl.laden(context)
        val nr = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val lage = quelle.lage()
            val versteckt = quelle.versteckt()
            KnoepfeInhalt((WidgetWahl.von(nr).kacheln ?: STANDARD).filter { it.geht(lage) && it !in versteckt }, quelle.farben(), nr)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { KnoepfeInhalt(STANDARD, WidgetFarben(Darstellung.SYSTEM)) }
    }

    companion object {
        const val HOECHSTENS = 12
        val STANDARD = listOf(Kachel.KALENDER, Kachel.EINKAUF, Kachel.AUFGABEN, Kachel.GEBURTSTAGE)

        /** Auch, was man schnell vom Startbildschirm aus braucht, obwohl es keine eigene Kachel hat. */
        val WAEHLBAR: List<Kachel> = Kachel.waehlbar + listOf(Kachel.SPRACHE, Kachel.FOTO)
    }
}

class KnoepfeEmpfaenger : KalenderEmpfaenger() {
    override val glanceAppWidget: GlanceAppWidget = KnoepfeWidget()
}

@Composable
fun KnoepfeInhalt(kacheln: List<Kachel>, f: WidgetFarben, nr: Int? = null, scrollen: Boolean = true) {
    val context = LocalContext.current
    val g = LocalSize.current
    val breite = g.width - 16.dp
    val hoehe = g.height - 8.dp
    WidgetRahmen(f, seitlich = 8.dp, oben = 4.dp) {
        if (kacheln.isEmpty()) {
            LeerKarte(if (g.width < 120.dp || g.height < 100.dp) "Wählen" else "Tippe hier und wähle deine Knöpfe.", f, nr?.let { Ziele.einrichten(context, it) } ?: Ziele.kalender(context))
            return@WidgetRahmen
        }
        // Mit Namen, wenn alle Knöpfe Platz haben, sonst nur die Symbole; reicht auch das nicht, scrollt es
        val mitNamen = spalten(context, breite).coerceAtMost(kacheln.size)
        val nurBild = (breite / 50.dp).toInt().coerceIn(1, minOf(6, kacheln.size))
        fun reihenBei(n: Int) = (kacheln.size + n - 1) / n
        val namenPassen = hoeheMitText(context) * reihenBei(mitNamen) <= hoehe
        val bilderPassen = 50.dp * reihenBei(nurBild) <= hoehe
        val mitText = namenPassen || !bilderPassen && hoehe >= hoeheMitText(context)
        val spalten = if (mitText) mitNamen else nurBild
        val reihen = kacheln.chunked(spalten)
        if (namenPassen || bilderPassen) {
            Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { reihen.forEach { KnopfReihe(it, spalten, f, mitText) } }
        } else {
            ListenSpalte(reihen, scrollen) { KnopfReihe(it, spalten, f, mitText) }
        }
    }
}

private fun schrift(context: Context) = context.resources.configuration.fontScale.coerceIn(1f, 2f)
private fun hoeheMitText(context: Context): Dp = 56.dp + 17.dp * schrift(context)

/** So viele Knöpfe passen nebeneinander, ohne dass ein Name bricht. */
private fun spalten(context: Context, breite: Dp): Int = (breite / (68.dp * schrift(context))).toInt().coerceIn(1, 6)

@Composable
private fun KnopfReihe(kacheln: List<Kachel>, spalten: Int, f: WidgetFarben, mitText: Boolean) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth()) {
        repeat(spalten) { n ->
            val k = kacheln.getOrNull(n)
            Column(
                modifier = GlanceModifier.defaultWeight().padding(vertical = 3.dp).let { m ->
                    if (k == null) m else m.clickable(Ziele.kachel(context, k)).semantics { contentDescription = k.titel }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (k != null) {
                    Box(GlanceModifier.size(44.dp).flaeche(f.karteJetzt, Form.KREIS), contentAlignment = Alignment.Center) { SymbolBild(k.symbol, 24.dp, f.aufKarteJetzt) }
                    if (mitText) {
                        Spacer(GlanceModifier.height(4.dp))
                        Text(k.kurz, maxLines = 1, style = TextStyle(color = f.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center))
                    }
                }
            }
        }
    }
}

// ================================================================ Symbole der App im Widget

/** Symbol der App als Bild: Widgets kennen nur fertige Zeichnungen, so passt es immer zur App. */
@Composable
internal fun SymbolBild(symbol: ImageVector, groesse: Dp, farbe: ColorProvider) {
    Image(ImageProvider(gemalt(symbol)), contentDescription = null, modifier = GlanceModifier.size(groesse), colorFilter = ColorFilter.tint(farbe))
}

private const val PIXEL = 72
private val gemalte = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

private fun gemalt(v: ImageVector): Bitmap = gemalte.getOrPut(v.name) {
    Bitmap.createBitmap(PIXEL, PIXEL, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        c.scale(PIXEL / v.viewportWidth, PIXEL / v.viewportHeight)
        val stift = Paint(Paint.ANTI_ALIAS_FLAG)
        v.root.forEach { teil ->
            if (teil is VectorPath) {
                stift.color = android.graphics.Color.argb((teil.fillAlpha * 255).toInt(), 0, 0, 0)
                c.drawPath(teil.pathData.toPath().asAndroidPath(), stift)
            }
        }
    }
}
