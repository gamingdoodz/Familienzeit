package de.gamingdoodz.familienzeit.widget

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import de.gamingdoodz.familienzeit.MainActivity
import de.gamingdoodz.familienzeit.R
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbole
import java.time.LocalDate

/** Runde Flächen: Formen als Bild, damit sie auch vor Android 12 rund sind. */
internal enum class Form(val bild: Int) {
    GROSS(R.drawable.widget_form_gross),
    KARTE(R.drawable.widget_form_karte),
    KLEIN(R.drawable.widget_form_klein),
    KREIS(R.drawable.widget_form_kreis),
}

internal fun GlanceModifier.flaeche(farbe: ColorProvider, form: Form): GlanceModifier =
    background(ImageProvider(form.bild), contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(farbe))

/** Wohin ein Tippen im Widget führt (immer in die App, an die passende Stelle). */
internal object Ziele {
    private fun app(context: Context, pfad: String): Intent =
        Intent(context, MainActivity::class.java)
            // Eigene Adresse je Ziel, damit Android die Tipp-Ziele nicht zusammenlegt.
            .setData(Uri.parse("familienzeit-widget://$pfad"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun kalender(context: Context): Action = kachel(context, de.gamingdoodz.familienzeit.ui.gestalten.Kachel.KALENDER)

    /** Eine Funktion der App öffnen, egal womit die App sonst beginnt. */
    fun kachel(context: Context, k: de.gamingdoodz.familienzeit.ui.gestalten.Kachel): Action = liste(context, k.name.lowercase())

    fun tag(context: Context, tag: LocalDate): Action =
        actionStartActivity(app(context, "tag/$tag").putExtra(MainActivity.TAG, tag.toString()))

    fun termin(context: Context, t: WidgetTermin): Action {
        return termin(context, t.id ?: return tag(context, t.tag), t.tag)
    }

    fun termin(context: Context, id: String, tag: LocalDate): Action = actionStartActivity(
        app(context, "termin/$id/$tag").putExtra(MainActivity.TERMIN, id).putExtra(MainActivity.TAG, tag.toString()),
    )

    fun neu(context: Context, tag: LocalDate): Action =
        actionStartActivity(app(context, "neu/$tag").putExtra(MainActivity.NEU, tag.toString()))

    const val EINKAUF = "einkauf"
    const val AUFGABEN = "aufgaben"

    /** Einkaufsliste oder Aufgaben in der App öffnen. */
    fun liste(context: Context, liste: String): Action =
        actionStartActivity(app(context, "liste/$liste").putExtra(MainActivity.LISTE, liste))

    /** Einstellungen dieses Widgets öffnen (z. B. „Welcher Countdown?“). */
    fun einrichten(context: Context, nr: Int): Action = actionStartActivity(
        Intent(context, WidgetEinrichten::class.java)
            .setData(Uri.parse("familienzeit-widget://einrichten/$nr"))
            .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, nr)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
    )

    fun countdown(context: Context, c: WidgetCountdown): Action {
        val id = c.terminId ?: return tag(context, c.tag)
        return actionStartActivity(
            app(context, "termin/$id/${c.tag}")
                .putExtra(MainActivity.TERMIN, id)
                .putExtra(MainActivity.TAG, c.tag.toString()),
        )
    }
}

/** Grundfläche eines Widgets, mit den runden Ecken des Startbildschirms. */
@Composable
internal fun WidgetRahmen(f: WidgetFarben, seitlich: Dp = 14.dp, oben: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    var m = GlanceModifier.fillMaxSize().appWidgetBackground().flaeche(f.hintergrund, Form.GROSS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) m = m.cornerRadius(android.R.dimen.system_app_widget_background_radius)
    Column(modifier = m.padding(horizontal = seitlich, vertical = oben), content = content)
}

/**
 * Kopf: kleine farbige Zeile oben, darunter groß das Datum, rechts der Plus-Knopf.
 * Passt sich der Größe an: niedrige Widgets (unter 150 dp) ohne kleine Zeile, schmale (unter 180 dp) ohne Plus,
 * unter 220 dp der kurze Titel ([titelKurz]), damit nichts abgeschnitten wird.
 */
@Composable
internal fun Kopf(
    oben: String,
    titel: String,
    f: WidgetFarben,
    klick: Action,
    plus: Action?,
    kompakt: Boolean,
    obenFarbe: ColorProvider? = null,
    rechts: (@Composable () -> Unit)? = null,
    plusText: String = "Neuer Termin",
    titelKurz: String? = null,
) {
    val g = LocalSize.current
    val niedrig = g.height < 150.dp
    val schmal = g.width < 180.dp
    val text = if (g.width < 220.dp && titelKurz != null) titelKurz else titel
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.defaultWeight().clickable(klick)) {
            if (oben.isNotBlank() && !niedrig && !schmal) {
                Text(
                    text = oben.uppercase(),
                    maxLines = 1,
                    style = TextStyle(color = obenFarbe ?: f.primaer, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
            }
            Text(
                text = text,
                maxLines = 1,
                style = TextStyle(color = f.text, fontSize = if (schmal) 15.sp else if (kompakt || niedrig) 17.sp else 21.sp, fontWeight = FontWeight.Bold),
            )
        }
        if (rechts != null) {
            Spacer(GlanceModifier.width(8.dp))
            rechts()
        }
        if (plus != null && !schmal) {
            Spacer(GlanceModifier.width(8.dp))
            PlusKnopf(f, plus, if (kompakt || niedrig) 38.dp else 46.dp, plusText)
        }
    }
}

@Composable
internal fun PlusKnopf(f: WidgetFarben, klick: Action, groesse: Dp, text: String = "Neuer Termin") {
    Box(
        modifier = GlanceModifier.size(groesse).flaeche(f.primaer, Form.KREIS).clickable(klick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.widget_plus),
            contentDescription = text,
            modifier = GlanceModifier.size(groesse / 2),
            colorFilter = ColorFilter.tint(f.aufPrimaer),
        )
    }
}

/** Kleines Schild für Feiertag, Ferien oder Beispielfamilie. */
@Composable
internal fun Schild(text: String, f: WidgetFarben) {
    Box(modifier = GlanceModifier.flaeche(f.schild, Form.KLEIN).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(
            text = text,
            maxLines = 1,
            style = TextStyle(color = f.aufSchild, fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
    }
}

/** Überschrift eines Tages in der Liste, z. B. "MORGEN · Feiertag". */
@Composable
internal fun Abschnitt(tag: WidgetTag, f: WidgetFarben, klick: Action) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp, bottom = 5.dp, start = 2.dp).clickable(klick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val schmal = LocalSize.current.width < 200.dp
        val titel = if (schmal) tag.kurzTitel else tag.titel
        Text(
            text = titel.uppercase(),
            maxLines = 1,
            style = TextStyle(color = if (tag.schulfrei) f.akzent else f.textLeise, fontSize = 12.sp, fontWeight = FontWeight.Bold),
        )
        tag.besonderes?.takeIf { !schmal }?.let {
            Text(
                text = "  ·  $it",
                maxLines = 1,
                style = TextStyle(color = f.akzent, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

/**
 * Schriftgröße für schmale Widgets: so weit unter [groesse], dass auch das längste Wort ganz in die Zeile passt
 * („Kinderarzt“ statt „Kinderar-zt“), höchstens bis 9 (reicht auch das nicht, bricht es eben um). [daneben]: was links und rechts vom Text schon belegt ist.
 */
@Composable
internal fun ganzeWoerter(text: String, groesse: Int, daneben: Dp): TextUnit {
    val masse = LocalContext.current.resources.displayMetrics
    val platz = (LocalSize.current.width - daneben).value * masse.density
    val stift = Paint().apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    return (groesse downTo 9).firstOrNull { sp ->
        stift.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), masse)
        text.split(' ', '-').all { stift.measureText(it) <= platz }
    }?.sp ?: (groesse - 2).sp
}

/** Ein Termin als Karte: Farbstreifen der Personen, Titel, Zeit und wer dabei ist. */
@Composable
internal fun TerminZeile(t: WidgetTermin, f: WidgetFarben, kompakt: Boolean, klick: Action) {
    val textFarbe = if (t.laeuft) f.aufKarteJetzt else f.text
    // Niedrig steht nur der Titel da, dann reicht eine flache Karte
    val niedrig = LocalSize.current.height < 150.dp
    val hoehe = if (niedrig) 20.dp else if (kompakt) 32.dp else 36.dp
    val rand = if (niedrig) 6.dp else 8.dp
    val breit = LocalSize.current.width >= 240.dp
    // Sehr schmal: ohne Farbstreifen (die Karte hat die Farbe schon), damit Wörter ganz bleiben
    val eng = LocalSize.current.width < 170.dp
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .flaeche(if (t.laeuft) f.karteJetzt else f.personFlaeche(t.farben.firstOrNull() ?: -1), Form.KARTE)
                .padding(start = if (eng) 8.dp else 8.dp, end = if (eng) 6.dp else 10.dp, top = rand, bottom = rand)
                .clickable(klick)
                .semantics { contentDescription = t.beschreibung },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!eng) {
                Farbstreifen(t.farben, f, hoehe)
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                // Lieber umbrechen als „…“: lange Titel und Zeiten bekommen eine zweite Zeile
                Text(
                    text = t.titel,
                    maxLines = 2,
                    style = TextStyle(color = textFarbe, fontSize = if (eng) ganzeWoerter(t.titel, 13, 42.dp) else if (kompakt) 14.sp else 15.sp, fontWeight = FontWeight.Medium),
                )
                // Niedrige Widgets: nur der Titel, sonst ist die Karte halb abgeschnitten
                if (LocalSize.current.height >= 150.dp) Text(
                    text = if (kompakt || t.wer.isBlank()) t.zeit else "${t.zeit}  ·  ${t.wer}",
                    maxLines = 2,
                    style = TextStyle(color = if (t.laeuft) f.aufKarteJetzt else f.textLeise, fontSize = if (kompakt) 12.sp else 13.sp),
                )
            }
            if (t.laeuft && !kompakt && breit) {
                Spacer(GlanceModifier.width(6.dp))
                Box(modifier = GlanceModifier.flaeche(f.primaer, Form.KLEIN).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = "Jetzt",
                        style = TextStyle(color = f.aufPrimaer, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}

/** Senkrechter Streifen in den Farben der Personen (mehrere Personen = Abschnitte). */
@Composable
private fun Farbstreifen(farben: List<Int>, f: WidgetFarben, hoehe: Dp) {
    val liste = farben.ifEmpty { listOf(-1) }.take(4)
    Column(modifier = GlanceModifier.width(5.dp).height(hoehe)) {
        liste.forEachIndexed { i, farbe ->
            if (i > 0) Spacer(GlanceModifier.height(2.dp))
            Box(modifier = GlanceModifier.width(5.dp).defaultWeight().flaeche(f.person(farbe), Form.KLEIN)) {}
        }
    }
}

/** Ansicht passt nicht in diese Größe: freundlich zum Größerziehen einladen statt alles zu quetschen. */
@Composable
internal fun ColumnScope.ZuKlein(bild: String, text: String, f: WidgetFarben, klick: Action) {
    Column(
        modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(klick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val g = LocalSize.current
        val klein = g.height < 150.dp || g.width < 150.dp
        if (g.height >= 120.dp) {
            WBild(bild, 26.dp, f.primaer)
            Spacer(GlanceModifier.height(4.dp))
        }
        Text(if (g.width < 150.dp) "Größer ziehen" else if (klein) "Zum Ansehen größer ziehen" else text, maxLines = 4, style = TextStyle(color = f.textLeise, fontSize = 13.sp, textAlign = androidx.glance.text.TextAlign.Center))
    }
}

/** Freundlicher Hinweis, wenn nichts ansteht. */
@Composable
internal fun LeerKarte(text: String, f: WidgetFarben, klick: Action) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Box(
            modifier = GlanceModifier.fillMaxWidth().flaeche(f.karte, Form.KARTE).padding(horizontal = 14.dp, vertical = 14.dp).clickable(klick),
        ) {
            Text(text = text, style = TextStyle(color = f.textLeise, fontSize = 14.sp))
        }
        Spacer(GlanceModifier.height(6.dp))
    }
}

/** Eine Zeile der Terminliste im Widget. */
internal sealed interface Eintrag {
    data class Tag(val tag: WidgetTag) : Eintrag
    data class Termin(val termin: WidgetTermin) : Eintrag
    data class Leer(val text: String, val tag: LocalDate?) : Eintrag
}

/**
 * Terminliste: auf dem Handy zum Scrollen. [scrollen] = false nur für die Bilder im Workflow
 * (dort lassen sich scrollbare Listen nicht zeichnen).
 */
@Composable
internal fun ColumnScope.Liste(eintraege: List<Eintrag>, f: WidgetFarben, kompakt: Boolean, scrollen: Boolean) {
    val context = LocalContext.current
    val zeile: @Composable (Eintrag) -> Unit = { e ->
        when (e) {
            is Eintrag.Tag -> Abschnitt(e.tag, f, Ziele.tag(context, e.tag.tag))
            is Eintrag.Termin -> TerminZeile(e.termin, f, kompakt, Ziele.termin(context, e.termin))
            is Eintrag.Leer -> LeerKarte(e.text, f, e.tag?.let { Ziele.tag(context, it) } ?: Ziele.kalender(context))
        }
    }
    val m = GlanceModifier.fillMaxWidth().defaultWeight()
    if (scrollen) {
        LazyColumn(modifier = m) { eintraege.forEach { e -> item { zeile(e) } } }
    } else {
        Column(modifier = m) { eintraege.take(8).forEach { zeile(it) } }
    }
}

/** Feine Linie zwischen zwei Zeilen: ruhiger als eine Karte um jede Sache. */
@Composable
internal fun Trennlinie(f: WidgetFarben) {
    Box(GlanceModifier.fillMaxWidth().height(1.dp).background(f.linie)) {}
}

/** Kleiner farbiger Punkt (Personen mit Terminen an einem Tag). */
@Composable
internal fun Punkt(farbe: ColorProvider, groesse: Dp = 6.dp) {
    Image(
        provider = ImageProvider(R.drawable.widget_form_kreis),
        contentDescription = null,
        modifier = GlanceModifier.size(groesse),
        colorFilter = ColorFilter.tint(farbe),
    )
}

/** Gezeichnetes Bild statt Emoji (oder ein Buchstabe), eingefärbt. */
@Composable
internal fun WBild(zeichen: String, groesse: Dp, farbe: ColorProvider, modifier: GlanceModifier = GlanceModifier) {
    if (Bildsymbole.istBild(zeichen)) {
        Image(
            ImageProvider(Bildsymbole.oderErsatz(zeichen)),
            contentDescription = null,
            modifier = modifier.size(groesse),
            colorFilter = ColorFilter.tint(farbe),
        )
    } else {
        Text(
            zeichen,
            maxLines = 1,
            modifier = modifier,
            style = TextStyle(color = farbe, fontSize = (groesse.value * 0.62f).sp, fontWeight = FontWeight.Bold, textAlign = androidx.glance.text.TextAlign.Center),
        )
    }
}
