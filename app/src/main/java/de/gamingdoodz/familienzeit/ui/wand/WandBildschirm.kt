package de.gamingdoodz.familienzeit.ui.wand

import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import de.gamingdoodz.familienzeit.daten.Info
import de.gamingdoodz.familienzeit.daten.Infos
import de.gamingdoodz.familienzeit.daten.Pinnwand
import de.gamingdoodz.familienzeit.daten.Zettel
import de.gamingdoodz.familienzeit.ui.pinnwand.PINNWAND_TITEL
import de.gamingdoodz.familienzeit.ui.pinnwand.ZettelKarte
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.kinder.KinderInhalt
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabeZeile
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetails
import de.gamingdoodz.familienzeit.ui.kalender.TerminKarte
import de.gamingdoodz.familienzeit.ui.kalender.TerminZeile
import de.gamingdoodz.familienzeit.ui.kalender.istVorbei
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private val WOCHENTAG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

/** Was die Wand zeigt: Überblick für alle oder die Kinderansicht. */
enum class WandArt(val titel: String) { FAMILIE("Familie"), KINDER("Kinder") }

/**
 * Wandmodus für ein Tablet oder einen großen Bildschirm an der Wand: große Uhr, heute mit Terminen, Aufgaben und Essen,
 * wichtige Infos, die nächsten Tage. Oben umschaltbar auf die Kinderansicht. Bildschirm bleibt an, nachts gedimmt.
 */
@Composable
fun WandBildschirm(kalender: Kalender, einstellungen: Einstellungen, onZurueck: () -> Unit) {
    val funktionen = einstellungen.funktionen
    val scope = rememberCoroutineScope()
    val haptik = rememberHaptik()
    val context = LocalContext.current
    // Bildschirm an lassen, solange der Wandmodus offen ist
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val jetzt by produceState(LocalDateTime.now()) {
        while (true) {
            delay(20_000)
            value = LocalDateTime.now()
        }
    }
    var art by rememberSaveable { mutableStateOf(WandArt.FAMILIE) }
    val abhaken: (Pflicht, Boolean) -> Unit = { p, an ->
        if (an) haptik.fertig() else haptik.schalter(false)
        scope.launch { runCatching { kalender.aufgabeAbhaken(p, an) } }
    }
    WandInhalt(
        daten = remember(kalender.daten) { kalender.daten.ohnePrivate() }, // private Termine nie an der Wand
        // Ausgeschaltete Funktionen zeigt die Wand nicht
        aufgaben = if (Funktion.AUFGABEN in funktionen) kalender.aufgaben else emptyList(),
        haken = kalender.haken,
        essen = if (Funktion.ESSEN in funktionen) kalender.essen else emptyList(),
        infos = if (Funktion.INFOS in funktionen) kalender.infos else emptyList(),
        zettel = kalender.zettel,
        jetzt = jetzt,
        onZurueck = onZurueck,
        onAbhaken = abhaken,
        onAnrufen = { nummer ->
            haptik.tippen()
            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$nummer"))) }
        },
        art = art,
        onArt = { haptik.tippen(); art = it },
        kinder = {
            KinderInhalt(
                daten = kalender.daten,
                heute = jetzt.toLocalDate(),
                jetzt = jetzt.toLocalTime().withSecond(0).withNano(0),
                personId = einstellungen.kinderPerson,
                onPerson = einstellungen::setzeKinderPerson,
                geburtstage = einstellungen.geburtstagCountdown,
                onZurueck = { art = WandArt.FAMILIE },
                aufgaben = if (Funktion.AUFGABEN in funktionen) kalender.aufgaben else emptyList(),
                haken = kalender.haken,
                onAbhaken = abhaken,
                kopfzeile = false,
            )
        },
    )
}

/** Inhalt ohne Kalender (auch für die Bilder der App). [kinder] = Kinderansicht zum Umschalten, null = kein Umschalter. */
@Composable
fun WandInhalt(
    daten: Kalenderdaten,
    aufgaben: List<Aufgabe>,
    haken: List<Haken>,
    essen: List<Gericht>,
    jetzt: LocalDateTime,
    onZurueck: () -> Unit,
    onAbhaken: (Pflicht, Boolean) -> Unit,
    infos: List<Info> = emptyList(),
    zettel: List<Zettel> = emptyList(),
    onAnrufen: (String) -> Unit = {},
    art: WandArt = WandArt.FAMILIE,
    onArt: (WandArt) -> Unit = {},
    kinder: (@Composable () -> Unit)? = null,
) {
    val heute = jetzt.toLocalDate()
    val uhr = jetzt.toLocalTime()
    var offen by remember { mutableStateOf<Pair<Termin, LocalDate>?>(null) }
    // Nachts (22 bis 6 Uhr) gedimmt, damit es im Flur nicht blendet
    val nacht = uhr.hour >= 22 || uhr.hour < 6
    val hell by animateFloatAsState(if (nacht) 0.45f else 1f, label = "Nacht")
    val schema = MaterialTheme.colorScheme
    val wichtig = remember(infos) { wichtigeInfos(infos) }
    val haengend = remember(zettel, heute) { Pinnwand.haengend(zettel, heute).take(4) }

    Box(Modifier.fillMaxSize().background(schema.surface)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().alpha(hell)) {
            // Große Bildschirme (Monitor, Fernseher): alles etwas größer, damit man es von weitem liest.
            // Kleine, flache (Handy quer): etwas kleiner, damit mehr draufpasst.
            val zoom = minOf(maxWidth.value / 1280f, maxHeight.value / 800f).coerceIn(0.85f, 1.6f)
                .let { if (maxWidth < 700.dp) 1f else it }
            val dichte = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(dichte.density * zoom, dichte.fontScale)) {
                val breite = maxWidth / zoom
                val hoehe = maxHeight / zoom
                val spalten = when {
                    breite >= 1100.dp -> 3
                    breite >= 700.dp -> 2
                    else -> 1
                }
                val uhrGroesse = (hoehe.value * 0.11f).coerceIn(56f, 96f).sp
                Column(Modifier.fillMaxSize()) {
                    Kopf(heute, uhr, uhrGroesse, onZurueck, if (kinder != null) art else null, onArt, schmal = spalten == 1)
                    Crossfade(targetState = if (kinder == null) WandArt.FAMILIE else art, label = "Wand", modifier = Modifier.weight(1f)) { a ->
                        if (a == WandArt.KINDER && kinder != null) {
                            Box(Modifier.fillMaxSize()) { kinder() }
                        } else {
                            val antippen: (Termin, LocalDate) -> Unit = { t, tag -> offen = t to tag }
                            val abstand = Arrangement.spacedBy(12.dp)
                                                        when (spalten) {
                                3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    LazyColumn(Modifier.weight(1.1f).fillMaxHeight(), contentPadding = LINKS, verticalArrangement = abstand) {
                                        heuteTermine(daten, essen, heute, uhr, antippen)
                                    }
                                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = MITTE, verticalArrangement = abstand) {
                                        aufgabenTeil(daten, aufgaben, haken, heute, onAbhaken, immer = true)
                                        zettelTeil(haengend, daten, heute)
                                        infosTeil(wichtig, onAnrufen)
                                    }
                                    LazyColumn(Modifier.weight(1.1f).fillMaxHeight(), contentPadding = RECHTS, verticalArrangement = abstand) {
                                        naechsteTage(daten, essen, heute, antippen)
                                    }
                                }
                                2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = LINKS, verticalArrangement = abstand) {
                                        heuteTermine(daten, essen, heute, uhr, antippen)
                                        zettelTeil(haengend, daten, heute)
                                        aufgabenTeil(daten, aufgaben, haken, heute, onAbhaken)
                                        infosTeil(wichtig, onAnrufen)
                                    }
                                    LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = RECHTS, verticalArrangement = abstand) {
                                        naechsteTage(daten, essen, heute, antippen)
                                    }
                                }
                                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = abstand) {
                                    heuteTermine(daten, essen, heute, uhr, antippen)
                                    zettelTeil(haengend, daten, heute)
                                    aufgabenTeil(daten, aufgaben, haken, heute, onAbhaken)
                                    naechsteTage(daten, essen, heute, antippen)
                                    infosTeil(wichtig, onAnrufen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    offen?.let { (t, _) -> TerminDetails(t, daten, onSchliessen = { offen = null }, onBearbeiten = null, seiten = false) }
}

private val LINKS = PaddingValues(start = 24.dp, top = 4.dp, bottom = 24.dp)
private val RECHTS = PaddingValues(end = 24.dp, top = 4.dp, bottom = 24.dp)
private val MITTE = PaddingValues(top = 4.dp, bottom = 24.dp)

/**
 * Infos für die Wand: angeheftete; ohne angeheftete die mit Telefonnummer (höchstens 4).
 * Notizen (z. B. WLAN-Passwort) zeigt die Wand bewusst nicht.
 */
internal fun wichtigeInfos(infos: List<Info>): List<Info> {
    val oben = infos.filter { it.oben }
    return Infos.sortiert(oben.ifEmpty { infos.filter { Infos.waehlbar(it.telefon).isNotEmpty() } }).take(6)
}

@Composable
private fun Kopf(
    heute: LocalDate,
    uhr: LocalTime,
    groesse: androidx.compose.ui.unit.TextUnit,
    onZurueck: () -> Unit,
    art: WandArt?,
    onArt: (WandArt) -> Unit,
    schmal: Boolean,
) {
    Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
                Text(
                    "%d:%02d".format(uhr.hour, uhr.minute),
                    fontSize = groesse,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = groesse * 1.05f,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    "${WOCHENTAG[heute.dayOfWeek.value - 1]}, ${heute.dayOfMonth}. ${MONATE[heute.monthValue - 1]} · " +
                        de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(heute),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (art != null && !schmal) {
                Umschalter(art, onArt)
                Spacer(Modifier.width(12.dp))
            }
            IconButton(onClick = onZurueck, modifier = Modifier.semantics { contentDescription = "Wandmodus beenden" }) {
                Icon(Symbole.Schliessen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (art != null && schmal) {
            Spacer(Modifier.height(8.dp))
            Umschalter(art, onArt)
        }
    }
}

/** Familie oder Kinder: zwei große, sichtbare Knöpfe statt Wischen. */
@Composable
private fun Umschalter(art: WandArt, onArt: (WandArt) -> Unit) {
    val pille = RoundedCornerShape(50)
    Row(
        Modifier
            .weicherSchatten(pille, 3.dp)
            .background(kartenFarbe(), pille)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        WandArt.entries.forEach { a ->
            val an = a == art
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .background(if (an) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, pille)
                    .selectable(selected = an, role = Role.Tab, onClick = { onArt(a) })
                    .padding(horizontal = 20.dp),
            ) {
                val farbe = if (an) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                Icon(if (a == WandArt.KINDER) Symbole.Kinder else Symbole.Familie, contentDescription = null, tint = farbe, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                // Zwei Knöpfe nebeneinander: Schrift wächst nur bis 130 %, sonst passt „Kinder“ nicht mehr
                BegrenzteSchrift { Text(a.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = farbe, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun Titel(bild: String, text: String, symbol: ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
        if (symbol != null) {
            Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        } else {
            Bildsymbol(bild, groesse = 28.dp, farbe = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
    }
}

private fun LazyListScope.heuteTermine(
    daten: Kalenderdaten,
    essen: List<Gericht>,
    heute: LocalDate,
    uhr: LocalTime,
    onTermin: (Termin, LocalDate) -> Unit,
) {
    val termine = daten.am(heute)
    val gerichte = essen.filter { it.tag == heute }.sortedBy { it.mahlzeit.ordinal }

    item(key = "h_titel") { Titel("☀️", "Heute") }
    daten.besondereAm(heute)?.let { b ->
        (b.feiertag ?: b.ferien)?.let { text ->
            item(key = "h_besonders") { Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary) }
        }
    }
    if (termine.isEmpty()) {
        item(key = "h_leer") { Leer("Heute ist nichts eingetragen.") }
    }
    termine.forEach { t ->
        item(key = "h_" + t.id) { TerminKarte(t, heute, daten, istVorbei(t, heute, heute, uhr), onClick = { onTermin(t, heute) }) }
    }
    if (gerichte.isNotEmpty()) {
        item(key = "h_essen") { EssenZeile(gerichte, gross = true) }
    }
}

private fun LazyListScope.aufgabenTeil(
    daten: Kalenderdaten,
    aufgaben: List<Aufgabe>,
    haken: List<Haken>,
    heute: LocalDate,
    onAbhaken: (Pflicht, Boolean) -> Unit,
    immer: Boolean = false,
) {
    val ids = daten.personen.map { it.id }.toSet()
    val liste = Aufgaben.liste(aufgaben, haken, heute, personen = ids)
    val dran = liste.ueberfaellig + liste.heute
    if (dran.isEmpty() && !immer) return
    item(key = "a_titel") { Titel("✅", "Aufgaben") }
    if (dran.isEmpty()) item(key = "a_leer") { Leer("Alles erledigt.") }
    dran.forEach { p ->
        item(key = "a_" + p.schluessel) {
            AufgabeZeile(p, daten.personen, heute, zeigePerson = true, onAbhaken = { onAbhaken(p, it) }, onBearbeiten = null)
        }
    }
}

/** Zettel von der Pinnwand, nur zum Lesen. */
private fun LazyListScope.zettelTeil(zettel: List<Zettel>, daten: Kalenderdaten, heute: LocalDate) {
    if (zettel.isEmpty()) return
    item(key = "z_titel") { Titel("", PINNWAND_TITEL, Symbole.Pin) }
    zettel.forEach { z -> item(key = "z_" + z.id) { ZettelKarte(z, daten.personen, heute, onClick = null) } }
}

/** Wichtige Nummern zum Antippen (öffnet die Telefon-App). */
private fun LazyListScope.infosTeil(infos: List<Info>, onAnrufen: (String) -> Unit) {
    if (infos.isEmpty()) return
    item(key = "i_titel") { Titel("📌", "Wichtig") }
    item(key = "i_liste") {
        val form = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .weicherSchatten(form, 3.dp)
                .background(kartenFarbe(), form)
                .padding(vertical = 6.dp),
        ) {
            infos.forEach { i ->
                val nummer = Infos.waehlbar(i.telefon)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .then(if (nummer.isNotEmpty()) Modifier.clickable(role = Role.Button) { onAnrufen(nummer) } else Modifier)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .semantics(mergeDescendants = true) {},
                ) {
                    Bildsymbol(Infos.bild(i), groesse = 28.dp, farbe = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        Infos.titelOhneBild(i),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (i.telefon.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(i.telefon, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.naechsteTage(daten: Kalenderdaten, essen: List<Gericht>, heute: LocalDate, onTermin: (Termin, LocalDate) -> Unit) {
    item(key = "n_titel") { Titel("📅", "Die nächsten Tage") }
    for (d in 1L..6L) {
        val tag = heute.plusDays(d)
        val termine = daten.am(tag)
        val gerichte = essen.filter { it.tag == tag }.sortedBy { it.mahlzeit.ordinal }
        item(key = "n_$tag") {
            val form = RoundedCornerShape(24.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .weicherSchatten(form, 3.dp)
                    .background(kartenFarbe(), form)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    (if (d == 1L) "Morgen · " else "") + "${WOCHENTAG[tag.dayOfWeek.value - 1]}, ${tag.dayOfMonth}.${tag.monthValue}.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                daten.besondereAm(tag)?.let { b ->
                    (b.feiertag ?: b.ferien)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary) }
                }
                if (termine.isEmpty() && gerichte.isEmpty()) {
                    Text("Frei", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                termine.forEach { t -> TerminZeile(t, tag, daten, vorbei = false, onClick = { onTermin(t, tag) }) }
                if (gerichte.isNotEmpty()) EssenZeile(gerichte, gross = false)
            }
        }
    }
}

@Composable
private fun EssenZeile(gerichte: List<Gericht>, gross: Boolean) {
    val text = gerichte.joinToString(" · ") { Essen.titelOhneBild(it) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = if (gross) 12.dp else 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Essen: $text" },
    ) {
        Bildsymbol(Essen.bild(gerichte.first()), groesse = if (gross) 30.dp else 24.dp, farbe = MaterialTheme.colorScheme.onSecondaryContainer)
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = if (gross) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Leer(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .background(kartenFarbe(), RoundedCornerShape(24.dp))
            .padding(20.dp),
    )
}
