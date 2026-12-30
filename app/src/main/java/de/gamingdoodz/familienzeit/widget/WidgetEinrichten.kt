package de.gamingdoodz.familienzeit.widget

import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.symbole.ZeichenBild
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import de.gamingdoodz.familienzeit.FamilienZeit
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.ui.theme.PersonFarben
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Einrichten eines Widgets: erscheint beim Ablegen auf dem Startbildschirm und später über
 * „Einstellungen“ (lange auf das Widget drücken). Kalender: Ansicht und für wen.
 */
class WidgetEinrichten : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val nr = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (nr == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        // Zurück ohne „Fertig“ behält das Widget mit der bisherigen Wahl (statt es wieder zu entfernen)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, nr))
        val app = application as FamilienZeit
        WidgetWahl.laden(this)
        val widget = Widgets.artVon(this, nr)?.widget?.invoke()
        val standard = (widget as? KalenderWidget)?.let { standardVon(it) } ?: Ansicht.WOCHE
        val art = when (widget) {
            is AufgabenWidget -> EinrichtArt.AUFGABEN
            is CountdownWidget -> EinrichtArt.COUNTDOWN
            is KnoepfeWidget -> EinrichtArt.KNOEPFE
            else -> EinrichtArt.KALENDER
        }
        enableEdgeToEdge()
        setContent {
            val dunkel = when (app.einstellungen.darstellung) {
                Darstellung.SYSTEM -> isSystemInDarkTheme()
                Darstellung.HELL -> false
                Darstellung.DUNKEL -> true
            }
            LaunchedEffect(dunkel) {
                val stil = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dunkel }
                enableEdgeToEdge(statusBarStyle = stil, navigationBarStyle = stil)
            }
            FamilienZeitTheme(dunkel = dunkel, design = app.einstellungen.design, hintergrundFarben = app.einstellungen.hintergrundFarben) {
                var geladen by remember { mutableStateOf(app.kalender.geladen) }
                LaunchedEffect(Unit) {
                    withTimeoutOrNull(5_000) { snapshotFlow { app.kalender.geladen }.first { it } }
                    geladen = true
                }
                val scope = rememberCoroutineScope()
                Einrichten(
                    art = art,
                    start = WidgetWahl.von(nr).let { if (art == EinrichtArt.KALENDER) it.copy(ansicht = it.ansicht ?: standard) else it },
                    personen = if (geladen && !app.kalender.daten.beispiel) app.kalender.daten.personen else emptyList(),
                    countdowns = if (geladen) {
                        WidgetCountdown.auswahl(app.kalender.daten, java.time.LocalDate.now(), app.einstellungen.geburtstagCountdown)
                    } else {
                        emptyList()
                    },
                    kacheln = remember {
                        val lage = Lage(app.konto.hatFamilie, app.konto.istErsteller, app.konto.darfSchreiben, app.einstellungen.funktionen, false)
                        KnoepfeWidget.WAEHLBAR.filter { it.geht(lage) && it !in app.einstellungen.gestaltung.versteckt }
                    },
                    onFertig = { wahl ->
                        WidgetWahl.setzen(this, nr, wahl.copy(versatz = 0))
                        scope.launch {
                            runCatching {
                                val id = GlanceAppWidgetManager(this@WidgetEinrichten).getGlanceIdBy(nr)
                                Widgets.neuZeichnen(this@WidgetEinrichten, id)
                            }
                            finish()
                        }
                    },
                )
            }
        }
    }

    private fun standardVon(w: KalenderWidget): Ansicht = when (w) {
        is HeuteWidget -> Ansicht.HEUTE
        is MonatWidget -> Ansicht.MONAT
        is TermineWidget -> Ansicht.TERMINE
        is FamilieWidget -> Ansicht.FAMILIE
        is PlanerWidget -> Ansicht.PLANER
        else -> Ansicht.WOCHE
    }
}

/** Was sich am Widget einstellen lässt. */
enum class EinrichtArt { KALENDER, AUFGABEN, COUNTDOWN, KNOEPFE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Einrichten(
    art: EinrichtArt = EinrichtArt.KALENDER,
    start: Wahl,
    personen: List<Person>,
    countdowns: List<WidgetCountdown> = emptyList(),
    kacheln: List<Kachel> = emptyList(),
    onFertig: (Wahl) -> Unit,
) {
    var wahl by remember { mutableStateOf(start) }
    val haptik = rememberHaptik()
    val ansicht = wahl.ansicht ?: Ansicht.WOCHE
    val mitPerson = when (art) {
        EinrichtArt.KALENDER -> ansicht.mitPerson
        EinrichtArt.AUFGABEN -> true
        EinrichtArt.COUNTDOWN, EinrichtArt.KNOEPFE -> false
    }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                Text("WIDGET", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(
                    when (art) {
                        EinrichtArt.KALENDER -> "Was soll es zeigen?"
                        EinrichtArt.AUFGABEN -> "Wessen Aufgaben?"
                        EinrichtArt.COUNTDOWN -> "Was soll es zählen?"
                        EinrichtArt.KNOEPFE -> "Welche Knöpfe?"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(16.dp))
                if (art == EinrichtArt.KALENDER) {
                    Ansicht.entries.forEach { a ->
                        WahlKarte(a.bild, a.titel, a.text, gewaehlt = a == ansicht) {
                            haptik.tippen()
                            wahl = wahl.copy(ansicht = a)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (art == EinrichtArt.KNOEPFE) {
                    val dabei = (wahl.kacheln ?: KnoepfeWidget.STANDARD).filter { it in kacheln }
                    Text(
                        "Sie stehen in der Reihenfolge da, in der du sie antippst.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    kacheln.forEach { k ->
                        val an = k in dabei
                        WahlKarte("", k.titel, "", gewaehlt = an, symbol = k.symbol, mehrere = true, platz = if (an) dabei.indexOf(k) + 1 else null) {
                            haptik.tippen()
                            wahl = wahl.copy(kacheln = if (an) dabei - k else (dabei + k).take(KnoepfeWidget.HOECHSTENS))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                if (art == EinrichtArt.COUNTDOWN) {
                    val bekannt = countdowns.any { it.schluessel == wahl.countdown }
                    WahlKarte("⏳", "Immer der nächste", "Deine Countdowns, sonst Geburtstage, Ferien und Feiertage", gewaehlt = !bekannt) {
                        haptik.tippen()
                        wahl = wahl.copy(countdown = null)
                    }
                    val gruppen = listOf(
                        "Mit Countdown" to countdowns.filter { it.quelle == CountdownQuelle.MARKIERT },
                        "Geburtstage, Ferien, Feiertage" to countdowns.filter { it.quelle != CountdownQuelle.MARKIERT && it.quelle != CountdownQuelle.TERMIN },
                        "Nächste Termine" to countdowns.filter { it.quelle == CountdownQuelle.TERMIN },
                    )
                    gruppen.filter { it.second.isNotEmpty() }.forEach { (ueberschrift, liste) ->
                        Spacer(Modifier.height(18.dp))
                        Text(ueberschrift, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(8.dp))
                        liste.forEach { c ->
                            WahlKarte(c.bild, c.titel, "${c.text} · ${c.datum}", gewaehlt = c.schluessel == wahl.countdown) {
                                haptik.tippen()
                                wahl = wahl.copy(countdown = c.schluessel)
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tipp: Im Termin „Tage bis dahin zählen“ einschalten, dann zählt er auch oben im Kalender.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (mitPerson && personen.isNotEmpty()) {
                    if (art == EinrichtArt.KALENDER) {
                        Spacer(Modifier.height(14.dp))
                        Text("Für wen?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        if (art == EinrichtArt.AUFGABEN) "Bei einer Person zeigt das Widget nur ihre Aufgaben und die für alle. Praktisch für das Handy oder Tablet der Kinder."
                        else "Bei einer Person zeigt das Widget nur ihre Termine und die für alle.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PersonWahl("👨‍👩‍👧", "Alle", null, gewaehlt = wahl.person == null) {
                            haptik.tippen()
                            wahl = wahl.copy(person = null)
                        }
                        personen.forEach { p ->
                            PersonWahl(p.zeichen, p.name, p.farbe, gewaehlt = wahl.person == p.id) {
                                haptik.tippen()
                                wahl = wahl.copy(person = p.id)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "Ändern geht jederzeit: lange auf das Widget drücken und „Einstellungen“ wählen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
            }
            Button(
                onClick = {
                    haptik.fertig()
                    onFertig(wahl)
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 56.dp),
            ) {
                KnopfText("Fertig", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WahlKarte(
    bild: String,
    titel: String,
    text: String,
    gewaehlt: Boolean,
    symbol: androidx.compose.ui.graphics.vector.ImageVector? = null,
    mehrere: Boolean = false,
    platz: Int? = null,
    onClick: () -> Unit,
) {
    val form = MaterialTheme.shapes.large
    val rand by animateColorAsState(if (gewaehlt) MaterialTheme.colorScheme.primary else Color.Transparent, label = "rand")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .weicherSchatten(form, 3.dp)
            .clip(form)
            .background(if (gewaehlt) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else kartenFarbe())
            .border(BorderStroke(2.dp, rand), form)
            .selectable(selected = gewaehlt, role = if (mehrere) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = if (mehrere) 8.dp else 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), MaterialTheme.shapes.medium),
        ) {
            if (symbol != null) Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            else Bildsymbol(bild, groesse = 26.dp, farbe = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (text.isNotBlank()) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (gewaehlt) {
            Spacer(Modifier.size(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(26.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            ) {
                if (platz != null) Text("$platz", fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                else Icon(Symbole.Haken, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun PersonWahl(zeichen: String, name: String, farbe: Int?, gewaehlt: Boolean, onClick: () -> Unit) {
    val dunkel = MaterialTheme.colorScheme.surface.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val personFarbe = farbe?.let { PersonFarben[it.mod(PersonFarben.size)].let { p -> if (dunkel) p.dunkel else p.hell } }
        ?: MaterialTheme.colorScheme.primary
    val form = CircleShape
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(form)
            .background(if (gewaehlt) personFarbe.copy(alpha = 0.22f) else kartenFarbe())
            .border(BorderStroke(2.dp, if (gewaehlt) personFarbe else MaterialTheme.colorScheme.outlineVariant), form)
            .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp).background(personFarbe.copy(alpha = 0.18f), CircleShape),
        ) {
            ZeichenBild(zeichen, groesse = 20.dp, farbe = personFarbe, schriftFaktor = 0.6f)
        }
        Spacer(Modifier.size(8.dp))
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = if (gewaehlt) FontWeight.Bold else FontWeight.Medium)
    }
}
