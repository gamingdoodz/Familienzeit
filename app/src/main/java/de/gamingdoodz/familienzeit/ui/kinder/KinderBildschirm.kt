package de.gamingdoodz.familienzeit.ui.kinder

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import de.gamingdoodz.familienzeit.ui.symbole.SternZahl
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Haken
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.ui.aufgaben.AufgabeZeile
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Bildwahl
import de.gamingdoodz.familienzeit.daten.Countdown
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Vorfreude
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.einstellungen.Funktion
import de.gamingdoodz.familienzeit.ui.kalender.PersonBild
import de.gamingdoodz.familienzeit.ui.kalender.PersonenStapel
import de.gamingdoodz.familienzeit.ui.kalender.TerminDetails
import de.gamingdoodz.familienzeit.ui.kalender.VorfreudeRing
import de.gamingdoodz.familienzeit.ui.kalender.Zeitraum
import de.gamingdoodz.familienzeit.ui.kalender.erscheinen
import de.gamingdoodz.familienzeit.ui.kalender.farbeVon
import de.gamingdoodz.familienzeit.ui.kalender.istVorbei
import de.gamingdoodz.familienzeit.ui.kalender.terminBeschreibung
import de.gamingdoodz.familienzeit.ui.kalender.uhrzeit
import de.gamingdoodz.familienzeit.ui.kalender.vorfreudeFarbe
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.versteck.Spass
import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.geheimTipp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val wochentag = DateTimeFormatter.ofPattern("EEEE", Zeitraum.DEUTSCH)
private val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)
private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Zeitraum.DEUTSCH)

/** Bis zu so vielen Nächten wird jede als Mond gezeigt, darüber als Zahl im Ring. */
private const val MONDE_MAX = 14

/**
 * Kinderansicht: Bilder statt Text, groß und ruhig. Heute, morgen und wie oft noch schlafen.
 * Gilt für eine gewählte Person oder alle. Antippen zeigt den Termin (nur ansehen).
 */
@Composable
fun KinderBildschirm(kalender: Kalender, einstellungen: Einstellungen, onZurueck: () -> Unit) {
    // Uhrzeit für "vorbei" und "jetzt", jede halbe Minute neu
    val jetzt by produceState(LocalTime.now().withSecond(0).withNano(0)) {
        while (true) {
            delay(30_000)
            value = LocalTime.now().withSecond(0).withNano(0)
        }
    }
    val heute = remember { LocalDate.now() }
    val haptik = rememberHaptik()
    val scope = rememberCoroutineScope()
    // Gemeinsamer Bildschirm: private Termine („Wer sieht das?“) nie zeigen
    val gemeinsam = remember(kalender.daten) { kalender.daten.ohnePrivate() }
    KinderInhalt(
        daten = gemeinsam,
        heute = heute,
        jetzt = jetzt,
        personId = einstellungen.kinderPerson,
        onPerson = einstellungen::setzeKinderPerson,
        geburtstage = einstellungen.geburtstagCountdown,
        onZurueck = onZurueck,
        aufgaben = if (einstellungen.an(Funktion.AUFGABEN)) kalender.aufgaben else emptyList(),
        haken = kalender.haken,
        onAbhaken = { p, an ->
            if (an) haptik.fertig() else haptik.schalter(false)
            scope.launch { runCatching { kalender.aufgabeAbhaken(p, an) } }
        },
    )
}

/** Inhalt ohne Kalender und Einstellungen (auch für die Bilder der App). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KinderInhalt(
    daten: Kalenderdaten,
    heute: LocalDate,
    jetzt: LocalTime,
    personId: String,
    onPerson: (String) -> Unit,
    geburtstage: Boolean,
    onZurueck: () -> Unit,
    aufgaben: List<Aufgabe> = emptyList(),
    haken: List<Haken> = emptyList(),
    onAbhaken: (Pflicht, Boolean) -> Unit = { _, _ -> },
    /** false = ohne Titelleiste (im Wandmodus, der hat oben Uhr und Umschalter). */
    kopfzeile: Boolean = true,
) {
    var offen by remember { mutableStateOf<Termin?>(null) }
    // Gewählte Person, solange es sie gibt; sonst alle
    val person = daten.person(personId)
    val fuer: (Termin) -> Boolean = { t -> person == null || t.personen.isEmpty() || person.id in t.personen }
    val schema = MaterialTheme.colorScheme
    val dunkel = schema.surface.luminance() < 0.5f
    val morgen = heute.plusDays(1)

    Scaffold(
        containerColor = schema.surface,
        topBar = {
            if (kopfzeile) TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") }
                },
                title = { Text("Kinderansicht", modifier = Modifier.semantics { heading() }) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innen ->
        // Sanfter, warmer Himmel oben
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to schema.tertiaryContainer.copy(alpha = if (dunkel) 0.25f else 0.55f),
                        0.45f to schema.surface,
                    ),
                ),
        ) {
            AnimatedContent(
                targetState = person?.id.orEmpty(),
                transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
                label = "Person",
                modifier = Modifier.fillMaxSize(),
            ) { _ ->
                val heuteListe = remember(daten, heute, person) { daten.am(heute).filter(fuer) }
                val morgenListe = remember(daten, morgen, person) { daten.am(morgen).filter(fuer) }
                val schlafen = remember(daten, heute, person, geburtstage) {
                    Countdown.kommende(daten, heute, person?.id, geburtstage).filter { it.tage >= 2 }.take(8)
                }
                // Breiter Bildschirm (Tablet quer, Wand): links heute und Aufgaben, rechts morgen und wie oft noch schlafen
                BoxWithConstraints(Modifier.fillMaxSize()) {
                // Breit (Tablet) oder quer (wenig Höhe, aber breit genug): zwei Spalten statt langer Liste
                val zweiSpalten = maxWidth >= 840.dp || (maxWidth >= 640.dp && maxHeight < 480.dp)
                val links: LazyListScope.() -> Unit = {
                    if (daten.personen.size > 1) {
                        item(key = "wer") {
                            PersonenAuswahl(daten.personen, person?.id, onPerson)
                        }
                    }
                    item(key = "kopf") { HeuteKopf(heute, jetzt, daten, person) }

                    item(key = "heute") { Ueberschrift(Symbole.Sonne, "Heute", null) }
                    if (heuteListe.isEmpty()) {
                        item(key = "heute-leer") { LeerKarte("🧸", "Heute steht nichts an. Zeit zum Spielen!") }
                    }
                    items(heuteListe.size, key = { "h" + heuteListe[it].id }) { i ->
                        val t = heuteListe[i]
                        val vorbei = istVorbei(t, heute, heute, jetzt)
                        val laeuft = !vorbei && !t.ganztaegig && t.beginn == heute && !t.von!!.isAfter(jetzt)
                        BildKarte(t, heute, daten, vorbei, laeuft, gross = true, onClick = { offen = t }, modifier = Modifier.erscheinen(i))
                    }

                    // Ämtchen für heute: groß zum Abhaken, mit Sternen der Woche
                    val ids = daten.personen.map { it.id }.toSet()
                    val liste = Aufgaben.liste(aufgaben, haken, heute, nur = person?.id, personen = ids)
                    val dran = liste.ueberfaellig + liste.heute
                    if (dran.isNotEmpty()) {
                        val sterne = Aufgaben.sterneDerWoche(haken, heute).let { m -> if (person != null) m[person.id] ?: 0 else m.values.sum() }
                        item(key = "aufgaben") {
                            Ueberschrift(Symbole.Haken, if (person != null) "Meine Aufgaben" else "Aufgaben", null, sterne)
                        }
                        items(dran.size, key = { "a" + dran[it].schluessel }) { i ->
                            val p = dran[i]
                            AufgabeZeile(
                                p = p,
                                personen = daten.personen,
                                heute = heute,
                                zeigePerson = person == null,
                                onAbhaken = { onAbhaken(p, it) },
                                onBearbeiten = null,
                                gross = true,
                                modifier = Modifier.erscheinen(i + 1),
                            )
                        }
                    }

                }
                val rechts: LazyListScope.() -> Unit = {
                    item(key = "morgen") { Ueberschrift(Symbole.Mond, "Morgen", Countdown.schlafenText(1)) }
                    if (morgenListe.isEmpty()) {
                        item(key = "morgen-leer") { LeerKarte("🎈", "Morgen ist noch frei.") }
                    }
                    items(morgenListe.size, key = { "m" + morgenListe[it].id }) { i ->
                        val t = morgenListe[i]
                        BildKarte(t, morgen, daten, vorbei = false, laeuft = false, gross = false, onClick = { offen = t }, modifier = Modifier.erscheinen(i + 2))
                    }

                    if (schlafen.isNotEmpty()) {
                        item(key = "schlafen") { Ueberschrift(Symbole.Sanduhr, "Wie oft noch schlafen?", null) }
                        items(schlafen.size, key = { "s" + schlafen[it].termin.id + schlafen[it].tag }) { i ->
                            val v = schlafen[i]
                            SchlafKarte(v, daten, onClick = { offen = v.termin }, modifier = Modifier.erscheinen(i + 4))
                        }
                    }
                }
                val polster = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innen.calculateTopPadding(),
                    bottom = innen.calculateBottomPadding() + 32.dp,
                )
                if (zweiSpalten) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = polster, verticalArrangement = Arrangement.spacedBy(12.dp)) { links() }
                        LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = polster, verticalArrangement = Arrangement.spacedBy(12.dp)) { rechts() }
                    }
                } else {
                    LazyColumn(contentPadding = polster, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        links()
                        rechts()
                    }
                }
                }
            }
        }
    }

    offen?.let { t -> TerminDetails(t, daten, onSchliessen = { offen = null }, onBearbeiten = null, seiten = false) }
}

// ---------------- Für wen ----------------

@Composable
private fun PersonenAuswahl(personen: List<Person>, gewaehlt: String?, onWahl: (String) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "alle") {
            Wahl(name = "Alle", an = gewaehlt == null, onClick = { onWahl("") }) { groesse ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(groesse)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                ) {
                    Icon(
                        Symbole.Familie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(groesse * 0.5f),
                    )
                }
            }
        }
        items(personen, key = { it.id }) { p ->
            Wahl(name = p.name, an = gewaehlt == p.id, onClick = { onWahl(p.id) }) { groesse ->
                PersonBild(p, groesse)
            }
        }
    }
}

@Composable
private fun Wahl(name: String, an: Boolean, onClick: () -> Unit, bild: @Composable (Dp) -> Unit) {
    val groesse by animateFloatAsState(if (an) 1.08f else 1f, Bewegung.weich(), label = "Größe")
    val grund by animateColorAsState(
        if (an) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        Bewegung.weich(),
        label = "Grund",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .widthIn(min = 72.dp)
            .background(grund, RoundedCornerShape(24.dp))
            .selectable(selected = an, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = if (name == "Alle") "Alle zeigen" else "Für $name" }
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Box(Modifier.scale(groesse)) { bild(56.dp) }
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (an) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 80.dp),
        )
    }
}

// ---------------- Kopf: welcher Tag ist heute ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeuteKopf(heute: LocalDate, jetzt: LocalTime, daten: Kalenderdaten, person: Person?) {
    val nacht = jetzt.hour >= 19 || jetzt.hour < 6
    val gruss = when (jetzt.hour) {
        in 5..10 -> "Guten Morgen"
        in 11..16 -> "Hallo"
        in 17..19 -> "Guten Abend"
        else -> "Gute Nacht"
    }.let { g -> if (person != null) "$g, ${person.name}!" else "$g!" }
    val besonders = daten.besondereAm(heute)
    val schema = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = schema.surfaceContainerLowest.copy(alpha = 0.85f),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Himmel(nacht, Modifier.size(84.dp))
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(gruss, style = MaterialTheme.typography.titleMedium, color = schema.onSurfaceVariant)
                Text(
                    "Heute ist ${wochentag.format(heute)}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(tagMonat.format(heute), style = MaterialTheme.typography.titleMedium, color = schema.onSurfaceVariant)
                val schilder = listOfNotNull(
                    besonders?.feiertag?.let { "🎉" to it },
                    besonders?.ferien?.let { "🏖️" to "Ferien!" },
                    if (besonders == null && heute.dayOfWeek.value >= 6) "🛝" to "Wochenende!" else null,
                )
                if (schilder.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    // Feiertag und Ferien am selben Tag („Neujahr“, „Ferien!“): passt es nicht nebeneinander, dann untereinander
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        schilder.forEach { (bild, s) ->
                            Surface(shape = CircleShape, color = schema.tertiaryContainer) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp)) {
                                Bildsymbol(bild, groesse = 18.dp, farbe = schema.onTertiaryContainer)
                                Text(
                                    s,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = schema.onTertiaryContainer,
                                    // Sehr große Schrift: lieber umbrechen als abschneiden („Wochenende!“)
                                    maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                                )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sonne mit sanft kreisenden Strahlen am Tag, Mond mit Sternen in der Nacht. Dreimal angetippt setzt die Sonne
 * kurz eine Sonnenbrille auf, beim Mond ziehen Sternschnuppen vorbei.
 */
@Composable
private fun Himmel(nacht: Boolean, modifier: Modifier = Modifier) {
    val drehen = rememberInfiniteTransition(label = "Himmel")
    val winkel by drehen.animateFloat(
        0f,
        360f,
        infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart),
        label = "Strahlen",
    )
    val sonne = Color(0xFFFFB300)
    val mond = Color(0xFFFFE082)
    val nachtGrund = Color(0xFF1E2A4A)
    val haptik = rememberHaptik()
    var cool by remember { mutableStateOf(false) }
    val brille by animateFloatAsState(if (cool) 1f else 0f, Bewegung.weich(600), label = "Sonnenbrille")
    LaunchedEffect(cool) {
        if (cool) {
            delay(6000)
            cool = false
        }
    }
    val tippen = Modifier.geheimTipp(3) {
        haptik.fertig()
        if (nacht) Versteck.zeigen(Spass.STERNSCHNUPPEN) else cool = true
    }
    Canvas(modifier.then(tippen).clearAndSetSemantics {}) {
        val r = size.minDimension / 2
        val mitte = center
        if (!nacht) {
            drawCircle(sonne.copy(alpha = 0.18f), r, mitte)
            rotate(winkel, mitte) {
                repeat(12) { i ->
                    val a = Math.toRadians(i * 30.0)
                    val innen = r * 0.62f
                    val aussen = r * (if (i % 2 == 0) 0.92f else 0.82f)
                    drawLine(
                        sonne,
                        Offset(mitte.x + innen * kotlin.math.cos(a).toFloat(), mitte.y + innen * kotlin.math.sin(a).toFloat()),
                        Offset(mitte.x + aussen * kotlin.math.cos(a).toFloat(), mitte.y + aussen * kotlin.math.sin(a).toFloat()),
                        strokeWidth = r * 0.09f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            drawCircle(sonne, r * 0.46f, mitte)
            if (brille > 0f) sonnenbrille(r, mitte, brille)
        } else {
            drawCircle(nachtGrund, r, mitte)
            // Mondsichel: heller Kreis, darüber ein versetzter Kreis in Himmelfarbe
            drawCircle(mond, r * 0.5f, Offset(mitte.x - r * 0.06f, mitte.y))
            drawCircle(nachtGrund, r * 0.44f, Offset(mitte.x + r * 0.2f, mitte.y - r * 0.14f))
            listOf(Offset(0.62f, 0.3f), Offset(0.7f, 0.66f), Offset(0.32f, 0.22f)).forEachIndexed { i, o ->
                val funkeln = 0.55f + 0.45f * kotlin.math.abs(kotlin.math.sin(Math.toRadians((winkel * 6 + i * 70).toDouble()))).toFloat()
                drawCircle(Color.White.copy(alpha = funkeln), r * 0.05f, Offset(size.width * o.x, size.height * o.y))
            }
        }
    }
}

/** Brille rutscht von oben auf die Sonne ([da] 0..1), dazu ein Lächeln. */
private fun DrawScope.sonnenbrille(r: Float, mitte: Offset, da: Float) {
    val dunkel = Color(0xFF3A2A12).copy(alpha = da)
    val y = mitte.y - r * 0.2f - (1f - da) * r * 0.5f
    val glas = Size(r * 0.32f, r * 0.24f)
    listOf(-0.37f, 0.05f).forEach { x ->
        drawRoundRect(dunkel, Offset(mitte.x + r * x, y), glas, CornerRadius(r * 0.1f))
        drawLine(
            Color.White.copy(alpha = 0.55f * da),
            Offset(mitte.x + r * (x + 0.08f), y + r * 0.14f), Offset(mitte.x + r * (x + 0.15f), y + r * 0.06f),
            r * 0.035f, StrokeCap.Round,
        )
    }
    drawLine(dunkel, Offset(mitte.x - r * 0.42f, y + r * 0.05f), Offset(mitte.x + r * 0.42f, y + r * 0.05f), r * 0.06f, StrokeCap.Round)
    drawArc(
        dunkel, 25f, 130f, false,
        Offset(mitte.x - r * 0.2f, mitte.y - r * 0.08f), Size(r * 0.4f, r * 0.36f),
        style = Stroke(r * 0.055f, cap = StrokeCap.Round),
    )
}

// ---------------- Abschnitte ----------------

@Composable
private fun Ueberschrift(symbol: androidx.compose.ui.graphics.vector.ImageVector, titel: String, extra: String?, sterne: Int = 0) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 12.dp, start = 4.dp).semantics(mergeDescendants = true) { heading() },
    ) {
        Icon(symbol, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Text(titel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (sterne > 0) {
            Spacer(Modifier.width(10.dp))
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                SternZahl(sterne, 18.dp, Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
        if (extra != null) {
            Spacer(Modifier.width(10.dp))
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    extra,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LeerKarte(bild: String, text: String) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Bildsymbol(bild, groesse = 44.dp, farbe = MaterialTheme.colorScheme.primary, modifier = Modifier.clearAndSetSemantics {})
            Spacer(Modifier.width(16.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------- Termin als Bild ----------------

@Composable
private fun BildKachel(bild: String, farbe: Color, groesse: Dp, fertig: Boolean = false) {
    // Zarte Fläche in der Personenfarbe, das Bild selbst kräftig in derselben Farbe
    val schema = MaterialTheme.colorScheme
    val dunkel = schema.surface.luminance() < 0.5f
    val grund = farbe.copy(alpha = if (dunkel) 0.24f else 0.18f).compositeOver(schema.surface)
    Box(Modifier.size(groesse)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(groesse)
                .background(grund, RoundedCornerShape(groesse * 0.3f)),
        ) {
            Bildsymbol(bild, groesse = groesse * 0.58f, farbe = farbe)
        }
        if (fertig) {
            // Schon vorbei: grüner Haken, wie abgehakt
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(groesse * 0.36f)
                    .background(Color(0xFF2E7D32), CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            ) {
                Icon(Symbole.Haken, contentDescription = null, tint = Color.White, modifier = Modifier.size(groesse * 0.24f))
            }
        }
    }
}

@Composable
private fun BildKarte(
    termin: Termin,
    tag: LocalDate,
    daten: Kalenderdaten,
    vorbei: Boolean,
    laeuft: Boolean,
    gross: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val personen = daten.personenVon(termin)
    val farbe = vorfreudeFarbe(termin, daten)
    val schema = MaterialTheme.colorScheme
    val beschreibung = terminBeschreibung(termin, tag, personen, vorbei) + if (laeuft) ", jetzt gerade" else ""
    // Was gerade läuft, atmet ganz leicht
    val atmen = rememberInfiniteTransition(label = "Jetzt")
    val rand by atmen.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "Rand")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = if (laeuft) farbe.copy(alpha = 0.14f).compositeOver(schema.surface) else schema.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (laeuft) Modifier.border(2.5.dp, farbe.copy(alpha = rand), RoundedCornerShape(28.dp)) else Modifier)
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(14.dp)
                .alpha(if (vorbei) de.gamingdoodz.familienzeit.ui.kalender.VORBEI_ALPHA else 1f),
        ) {
            BildKachel(Bildwahl.fuer(termin, daten.vorlagen), farbe, if (gross) 76.dp else 60.dp, fertig = vorbei)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    Bildwahl.titel(termin, daten),
                    style = if (gross) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        laeuft -> {
                            Surface(shape = CircleShape, color = farbe) {
                                Text(
                                    "Jetzt",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (farbe.luminance() > 0.5f) Color.Black else Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        termin.ganztaegig -> {
                            Text(
                                if (termin.mehrtaegig) "bis ${wochentag.format(termin.ende)}" else "Den ganzen Tag",
                                style = MaterialTheme.typography.titleSmall,
                                color = schema.onSurfaceVariant,
                            )
                        }
                        else -> {
                            Uhr(termin.von!!, farbe, Modifier.size(if (gross) 30.dp else 26.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                uhrzeit.format(termin.von) + " Uhr",
                                style = MaterialTheme.typography.titleSmall,
                                color = schema.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (personen.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                PersonenStapel(personen, groesse = if (gross) 40.dp else 34.dp, max = 3, rand = schema.surfaceContainerLow)
            }
        }
    }
}

/** Kleine Uhr mit Zeigern: so erkennen auch Kinder, die noch keine Zahlen lesen, die Zeit. */
@Composable
private fun Uhr(zeit: LocalTime, farbe: Color, modifier: Modifier = Modifier) {
    val ziffernblatt = MaterialTheme.colorScheme.surfaceContainerLowest
    val zeiger = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.clearAndSetSemantics {}) {
        val r = size.minDimension / 2
        drawCircle(ziffernblatt, r)
        drawCircle(farbe, r - 1.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
        repeat(4) { i ->
            val a = Math.toRadians(i * 90.0)
            drawCircle(
                farbe,
                r * 0.07f,
                Offset(center.x + r * 0.72f * kotlin.math.sin(a).toFloat(), center.y - r * 0.72f * kotlin.math.cos(a).toFloat()),
            )
        }
        fun hand(grad: Double, laenge: Float, breite: Float) {
            val a = Math.toRadians(grad)
            drawLine(
                zeiger,
                center,
                Offset(center.x + r * laenge * kotlin.math.sin(a).toFloat(), center.y - r * laenge * kotlin.math.cos(a).toFloat()),
                strokeWidth = breite,
                cap = StrokeCap.Round,
            )
        }
        hand((zeit.hour % 12 + zeit.minute / 60.0) * 30.0, 0.45f, r * 0.16f)
        hand(zeit.minute * 6.0, 0.68f, r * 0.11f)
        drawCircle(zeiger, r * 0.1f)
    }
}

// ---------------- Wie oft noch schlafen ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchlafKarte(v: Vorfreude, daten: Kalenderdaten, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val farbe = vorfreudeFarbe(v.termin, daten)
    val titel = Bildwahl.titel(v.termin, daten)
    val bild = Bildwahl.fuer(v.termin, daten.vorlagen)
    val beschreibung = "$titel, ${Countdown.schlafenSatz(v.tage)}, am ${tagLang.format(v.tag)}"
    val schema = MaterialTheme.colorScheme
    val textFarbe = if (schema.surface.luminance() > 0.5f) Color(farbe.red * 0.8f, farbe.green * 0.8f, farbe.blue * 0.8f) else farbe
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = schema.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = beschreibung
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (v.tage > MONDE_MAX) {
                    VorfreudeRing(bild, v.fortschritt, farbe, 64.dp, staerke = 5.dp)
                } else {
                    BildKachel(bild, farbe, 64.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(titel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(tagLang.format(v.tag), style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
                }
                if (v.tage > MONDE_MAX) {
                    // Viele Nächte: die Zahl groß
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${v.tage}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = textFarbe)
                        Text("× schlafen", style = MaterialTheme.typography.labelLarge, color = schema.onSurfaceVariant)
                    }
                }
            }
            if (v.tage <= MONDE_MAX) {
                // Jede Nacht ein Mond, zum Abzählen mit dem Finger
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    repeat(v.tage) { i -> Mondchen(farbe, i) }
                }
                Text(
                    Countdown.schlafenText(v.tage),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textFarbe,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun Mondchen(farbe: Color, index: Int) {
    val sichtbar = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(120L + index * 45L)
        sichtbar.animateTo(1f, Bewegung.weich(Bewegung.DAUER + 150))
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
                alpha = sichtbar.value
                scaleX = 0.6f + 0.4f * sichtbar.value
                scaleY = 0.6f + 0.4f * sichtbar.value
            }
            .background(farbe.copy(alpha = 0.16f), CircleShape),
    ) {
        Icon(Symbole.Mond, contentDescription = null, tint = farbe, modifier = Modifier.size(20.dp))
    }
}
