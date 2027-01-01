package de.gamingdoodz.familienzeit.ui.essen

import de.gamingdoodz.familienzeit.ui.listen.oeffnen
import androidx.compose.foundation.lazy.LazyListScope
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.theme.AlertDialog
import de.gamingdoodz.familienzeit.ui.theme.ZweiListen
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.listen.hinspringen
import de.gamingdoodz.familienzeit.ui.listen.gesucht
import androidx.compose.foundation.lazy.rememberLazyListState
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import de.gamingdoodz.familienzeit.ui.listen.WochentagWahl
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import de.gamingdoodz.familienzeit.ui.listen.ListenKopf
import de.gamingdoodz.familienzeit.ui.listen.plusInLeiste
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Artikel
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Rezepte
import de.gamingdoodz.familienzeit.daten.Vorlieben
import de.gamingdoodz.familienzeit.daten.ZutatWahl
import de.gamingdoodz.familienzeit.daten.Essen
import de.gamingdoodz.familienzeit.daten.Gericht
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Mahlzeit
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate

private val WOCHENTAG = listOf("MO", "DI", "MI", "DO", "FR", "SA", "SO")
private val WOCHENTAG_LANG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")

/** Essensplan der Woche: was gibt es wann; Zutaten auswählen („Was fehlt noch?“) und auf die Einkaufsliste. */
@Composable
fun EssenBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    einkauf: Boolean = true,
    onZurEinkaufsliste: () -> Unit = {},
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()
    val heute = remember { LocalDate.now() }
    var montag by rememberSaveable { mutableStateOf(Aufgaben.wochenbeginn(heute)) }
    // Aus der Suche: erst die Woche des Gerichts aufschlagen
    val zielWoche = zeige?.let { id -> kalender.essen.firstOrNull { it.id == id } }?.let { Aufgaben.wochenbeginn(it.tag) }
    androidx.compose.runtime.LaunchedEffect(zeige) { if (zeige != null) { if (zielWoche != null) montag = zielWoche else onGezeigt() } }

    fun melden(text: String, aktion: String? = null, tun: (suspend () -> Unit)? = null) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            val r = leiste.showSnackbar(
                message = text,
                actionLabel = aktion,
                withDismissAction = aktion != null,
                duration = if (aktion != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) tun?.let { runCatching { it() } }
        }
    }

    fun versuchen(block: suspend () -> Unit) {
        scope.launch { runCatching { block() }.onFailure { melden(it.message ?: "Das hat nicht geklappt.") } }
    }

    EssenInhalt(
        gerichte = kalender.essen,
        montag = montag,
        heute = heute,
        darfSchreiben = darfSchreiben,
        leiste = leiste,
        onWoche = { haptik.tippen(); montag = it },
        onZurueck = onZurueck,
        zeige = zeige.takeIf { montag == zielWoche },
        onGezeigt = onGezeigt,
        offline = de.gamingdoodz.familienzeit.ui.kalender.offlineText(kalender),
        einkaufListe = if (einkauf) kalender.einkauf else emptyList(),
        vorhanden = kalender.zutatenVorhanden,
        vorlieben = kalender.essenVorlieben,
        onVorlieben = { kalender.vorliebenSetzen(it) },
        onSpeichern = { g, fertig -> haptik.fertig(); versuchen { fertig(kalender.gerichtSpeichern(g)) } },
        onLoeschen = { g ->
            haptik.deutlich()
            versuchen {
                val weg = kalender.gerichtLoeschen(g.id) ?: return@versuchen
                melden("„${Essen.titelOhneBild(weg)}“ gelöscht", "Rückgängig") { kalender.gerichtZurueck(weg) }
            }
        },
        onEinkaufen = if (!einkauf) null else { auswahl ->
            haptik.fertig()
            versuchen {
                val e = kalender.zutatenEinkaufen(auswahl)
                val neu = e.neu.size + e.wieder.size
                val drauf = auswahl.count { it.schonDrauf }
                melden(
                    when {
                        neu == 0 && drauf > 0 -> "Der Rest steht schon auf der Einkaufsliste"
                        neu == 0 -> "Alles da, nichts auf die Einkaufsliste"
                        neu == 1 -> "1 Zutat auf der Einkaufsliste"
                        else -> "$neu Zutaten auf der Einkaufsliste"
                    },
                    "Ansehen".takeIf { neu > 0 || drauf > 0 },
                ) { onZurEinkaufsliste() }
            }
        },
    )
}

/** Der sichtbare Teil, ohne Kalender (auch für die Bilder der App). */
@Composable
fun EssenInhalt(
    gerichte: List<Gericht>,
    montag: LocalDate,
    heute: LocalDate,
    darfSchreiben: Boolean,
    onWoche: (LocalDate) -> Unit,
    onZurueck: (() -> Unit)?,
    /** Speichern; der zweite Teil bekommt das gespeicherte Gericht (mit id) zurück. */
    onSpeichern: (Gericht, (Gericht) -> Unit) -> Unit,
    onLoeschen: (Gericht) -> Unit,
    /**
     * Null, wenn die Einkaufsliste ausgeschaltet ist: dann keine Einkaufen-Knöpfe.
     * Bekommt die Auswahl aus „Was fehlt noch?“ (angehakt = kommt auf die Liste).
     */
    onEinkaufen: ((List<ZutatWahl>) -> Unit)?,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
    /** Einkaufsliste: was offen draufsteht, wird in „Was fehlt noch?“ markiert. */
    einkaufListe: List<Artikel> = emptyList(),
    /** Schon als „hab ich“ abgewählte Zutaten („Gericht-id|Schlüssel“). */
    vorhanden: Set<String> = emptySet(),
    /** Nur für die Bilder: „Was fehlt noch?“ gleich offen. */
    auswahlStart: List<Gericht>? = null,
    vorlieben: Vorlieben = Vorlieben(),
    onVorlieben: (Vorlieben) -> Unit = {},
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
    /** Hinweis, solange die Verbindung fehlt. */
    offline: String? = null,
) {
    // Kochbuch einmal im Hintergrund laden, damit die Ideen beim ersten Öffnen nicht ruckeln
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Rezepte.kochbuch } }
    val woche = remember(gerichte, montag) { Essen.woche(gerichte, montag) }
    val alleDerWoche = woche.flatMap { it.second }
    val mitZutaten = alleDerWoche.filter { it.zutaten.isNotBlank() && it.tag >= heute }
    var bearbeiten by remember { mutableStateOf<Gericht?>(null) }
    // Gerichte, deren Zutaten gerade zur Auswahl stehen („Was fehlt noch?“). Nie direkt eintragen: erst auswählen.
    var auswahl by remember { mutableStateOf(auswahlStart) }
    // Plus in der Leiste: Gericht eintragen, in dieser Woche für heute, sonst für den ersten Tag der Woche
    plusInLeiste("Gericht eintragen", aktiv = darfSchreiben) {
        val tag = if (heute >= montag && heute < montag.plusDays(7)) heute else montag
        val schon = woche.firstOrNull { it.first == tag }?.second.orEmpty()
        bearbeiten = Gericht("", tag, if (schon.any { it.mahlzeit == Mahlzeit.ABEND }) Mahlzeit.MITTAG else Mahlzeit.ABEND, "")
    }

    Scaffold(
        containerColor = seitenGrund(),
        snackbarHost = { SnackbarHost(leiste) },
        topBar = { Kopf(montag, heute, onWoche, onZurueck, offline) },
    ) { innen ->
        // Diese Woche beginnt beim heutigen Tag, die vergangenen stehen schmal darüber
        val heuteNr = woche.indexOfFirst { it.first == heute }.coerceAtLeast(0)
        val rollen = androidx.compose.runtime.key(montag) { rememberLazyListState(initialFirstVisibleItemIndex = heuteNr.takeIf { !doppelt() } ?: 0) }
        val rechts = rememberLazyListState()
        // Foldable und Tablet quer: die ganze Woche auf einen Blick, links vier Tage, rechts drei und der Einkauf
        val zwei = doppelt()
        val hell = hinspringen(zeige, onGezeigt) { id ->
            val nr = woche.indexOfFirst { (_, g) -> g.any { it.id == id } }
            if (zwei && nr >= 4) rechts to nr - 4 else rollen to nr
        }
        val tage: LazyListScope.(List<Pair<LocalDate, List<Gericht>>>) -> Unit = { teil ->
            items(teil, key = { it.first.toString() }) { (tag, liste) ->
                TagKarte(
                    tag = tag,
                    heute = heute,
                    gerichte = liste,
                    darfSchreiben = darfSchreiben,
                    onNeu = { bearbeiten = Gericht("", tag, if (liste.any { it.mahlzeit == Mahlzeit.ABEND }) Mahlzeit.MITTAG else Mahlzeit.ABEND, "") },
                    hell = hell,
                    onGericht = { if (darfSchreiben) bearbeiten = it },
                    onEinkaufen = onEinkaufen?.let { { g: Gericht -> auswahl = listOf(g) } },
                )
            }
        }
        val einkaufen: LazyListScope.() -> Unit = {
            if (darfSchreiben && mitZutaten.isNotEmpty() && onEinkaufen != null) {
                item(key = "einkaufen") {
                    FilledTonalButton(
                        onClick = { auswahl = mitZutaten },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 6.dp),
                    ) {
                        Icon(Symbole.Einkauf, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        KnopfText(
                            if (montag == Aufgaben.wochenbeginn(heute)) "Zutaten der Woche einkaufen" else "Zutaten dieser Woche einkaufen",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        val raender = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf)
        if (zwei) {
            ZweiListen(rollen, rechts, raender, 10.dp, Modifier.padding(innen), links = { tage(woche.take(4)) }, rechts = { tage(woche.drop(4)); einkaufen() })
        } else {
            LazyColumn(
                state = rollen,
                contentPadding = raender,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(innen).fillMaxSize(),
            ) {
                tage(woche)
                einkaufen()
            }
        }
    }

    bearbeiten?.let { g ->
        GerichtBearbeiten(
            gericht = g,
            montag = montag,
            alle = gerichte,
            einkaufen = onEinkaufen != null,
            heute = heute,
            vorlieben = vorlieben,
            onVorlieben = onVorlieben,
            onSpeichern = { neu ->
                // Neues Gericht (oder neue Zutaten) für heute oder später: gleich fragen, was davon noch fehlt
                val fragen = onEinkaufen != null && darfSchreiben && neu.zutaten.isNotBlank() && neu.tag >= heute &&
                    (g.id.isBlank() || neu.zutaten != g.zutaten)
                onSpeichern(neu) { gespeichert -> if (fragen) auswahl = listOf(gespeichert) }
                bearbeiten = null
            },
            onLoeschen = if (g.id.isNotBlank()) ({ onLoeschen(g); bearbeiten = null }) else null,
            onAbbrechen = { bearbeiten = null },
        )
    }

    val e = onEinkaufen
    val fuer = auswahl
    if (e != null && fuer != null) {
        // Gerichte frisch aus der Liste nehmen (ein eben gespeichertes kommt erst mit dem nächsten Laden)
        val aktuell = fuer.map { f -> gerichte.firstOrNull { it.id == f.id } ?: f }
        ZutatenAuswahl(
            gerichte = aktuell,
            start = remember(fuer) { Essen.auswahl(aktuell, einkaufListe, vorhanden) },
            onFertig = { gewaehlt -> e(gewaehlt); auswahl = null },
            onAbbrechen = { auswahl = null },
        )
    }
}

/** Monat kurz: „Dez.“, kurze Namen bleiben ganz („Mai“, „Juni“, „März“). */
private fun kurz(tag: LocalDate): String = MONATE[tag.monthValue - 1].let { if (it.length > 4) it.take(3) + "." else it }

@Composable
private fun Kopf(montag: LocalDate, heute: LocalDate, onWoche: (LocalDate) -> Unit, onZurueck: (() -> Unit)?, offline: String?) {
    val sonntag = montag.plusDays(6)
    val diese = Aufgaben.wochenbeginn(heute)
    val zeitraum = if (montag.month == sonntag.month) {
        // Kurz („14.–20. Dez.“), damit die Zeile auf schmalen Handys mit großer Schrift nicht abgeschnitten wird
        "${montag.dayOfMonth}.–${sonntag.dayOfMonth}. ${kurz(montag)}"
    } else {
        "${montag.dayOfMonth}. ${kurz(montag)} – ${sonntag.dayOfMonth}. ${kurz(sonntag)}"
    }
    Column(Modifier.statusBarsPadding()) {
        // Ohne „Diese Woche“: neben den Symbolen oben rechts wäre die Zeile sonst zu lang. Weggeblättert zeigt „Heute“.
        ListenKopf(de.gamingdoodz.familienzeit.ui.kalender.Zeitraum.kwText(montag) + " · " + zeitraum, "Essensplan", onZurueck, offline)
        // Blättern wie im Kalender: „Vorige Woche“, „Nächste Woche“, weggeblättert „Heute“ in der Mitte
        de.gamingdoodz.familienzeit.ui.kalender.Blaettern(
            "Vorige Woche", "Nächste Woche", { r -> onWoche(montag.plusWeeks(r.toLong())) },
            kurzZurueck = "Vorige", kurzWeiter = "Nächste", onHeute = { onWoche(diese) }.takeIf { montag != diese },
        )
    }
}

/** Ein vergangener Tag: eine schmale Zeile, damit heute und die nächsten Tage den Platz haben. Antippen ändert oder trägt nach. */
@Composable
private fun VergangenerTag(tag: LocalDate, gerichte: List<Gericht>, darfSchreiben: Boolean, onNeu: () -> Unit, onGericht: (Gericht) -> Unit, hell: String?) {
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(kartenFarbe().copy(alpha = 0.6f), form)
            .then(if (gerichte.any { it.id == hell }) Modifier.border(2.dp, schema.primary, form) else Modifier)
            .padding(horizontal = 10.dp),
    ) {
        Text(
            WOCHENTAG[tag.dayOfWeek.value - 1] + " ${tag.dayOfMonth}.",
            style = MaterialTheme.typography.labelLarge,
            color = schema.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 60.dp).semantics { contentDescription = "${WOCHENTAG_LANG[tag.dayOfWeek.value - 1]}, ${tag.dayOfMonth}. ${MONATE[tag.monthValue - 1]}" },
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            if (gerichte.isEmpty()) {
                Text(
                    "Nichts eingetragen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (darfSchreiben) Modifier.clickable(role = Role.Button, onClickLabel = "Gericht eintragen") { onNeu() } else Modifier)
                        .heightIn(min = 48.dp).wrapContentHeight(),
                )
            }
            gerichte.forEach { g ->
                Text(
                    Essen.titelOhneBild(g),
                    style = MaterialTheme.typography.bodyLarge,
                    color = schema.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (darfSchreiben) Modifier.clickable(role = Role.Button, onClickLabel = "Ändern") { onGericht(g) } else Modifier)
                        .semantics { contentDescription = "${g.mahlzeit.text}: ${Essen.titelOhneBild(g)}" }
                        .heightIn(min = 48.dp).wrapContentHeight(),
                )
            }
        }
    }
}

/** Ein Tag: Datum links (heute farbig), rechts die Gerichte und „Was gibt es?“. */
@Composable
private fun TagKarte(
    tag: LocalDate,
    heute: LocalDate,
    gerichte: List<Gericht>,
    darfSchreiben: Boolean,
    onNeu: () -> Unit,
    onGericht: (Gericht) -> Unit,
    onEinkaufen: ((Gericht) -> Unit)?,
    /** Gerade gesuchtes Gericht (id): kurz umrandet. */
    hell: String? = null,
) {
    val schema = MaterialTheme.colorScheme
    val form = RoundedCornerShape(24.dp)
    val istHeute = tag == heute
    val vorbei = tag < heute
    if (vorbei) {
        VergangenerTag(tag, gerichte, darfSchreiben, onNeu, onGericht, hell)
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weicherSchatten(form, 4.dp)
            .background(kartenFarbe(), form)
            .then(if (istHeute) Modifier.border(2.dp, schema.primary.copy(alpha = 0.6f), form) else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 60.dp)
                .background(if (istHeute) schema.primary else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp, horizontal = 6.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = (if (istHeute) "Heute, " else "") + "${WOCHENTAG_LANG[tag.dayOfWeek.value - 1]}, ${tag.dayOfMonth}. ${MONATE[tag.monthValue - 1]}"
                },
        ) {
            Text(
                if (istHeute) "Heute" else WOCHENTAG[tag.dayOfWeek.value - 1],
                style = MaterialTheme.typography.labelLarge,
                color = if (istHeute) schema.onPrimary else schema.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                "${tag.dayOfMonth}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (istHeute) schema.onPrimary else schema.onSurface,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            gerichte.forEach { g -> GerichtZeile(g, darfSchreiben, { onGericht(g) }, onEinkaufen?.let { e -> { e(g) } }, hell = g.id == hell) }
            if (darfSchreiben) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = "Gericht eintragen") { onNeu() }
                        .padding(horizontal = 8.dp),
                ) {
                    Icon(Symbole.Plus, contentDescription = null, tint = schema.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (gerichte.isEmpty()) "Was gibt es?" else "Noch etwas",
                        style = MaterialTheme.typography.titleSmall,
                        color = schema.primary,
                    )
                }
            } else if (gerichte.isEmpty()) {
                Text(
                    "Noch nichts geplant",
                    style = MaterialTheme.typography.bodyLarge,
                    color = schema.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun GerichtZeile(g: Gericht, darfSchreiben: Boolean, onClick: () -> Unit, onEinkaufen: (() -> Unit)?, hell: Boolean = false) {
    val schema = MaterialTheme.colorScheme
    val n = Essen.anzahlZutaten(g)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(schema.secondaryContainer.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .gesucht(hell, RoundedCornerShape(16.dp))
            .heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .then(if (darfSchreiben) Modifier.oeffnen(onClick, "Bearbeiten", onClick) else Modifier)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${g.mahlzeit.text}: ${Essen.titelOhneBild(g)}" + if (n > 0) ", $n Zutaten" else ""
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Bildsymbol(Essen.bild(g), groesse = 28.dp, farbe = schema.tertiary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.mahlzeit.text, style = MaterialTheme.typography.labelMedium, color = schema.onSurfaceVariant, maxLines = 1)
                Text(
                    Essen.titelOhneBild(g),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (darfSchreiben && n > 0 && onEinkaufen != null) {
            IconButton(onClick = onEinkaufen) {
                Icon(Symbole.Einkauf, contentDescription = "Zutaten für ${Essen.titelOhneBild(g)} einkaufen", tint = schema.primary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Gericht eintragen oder ändern: Tag, Mahlzeit, was, Zutaten. Lieblingsgerichte füllen mit einem Tipp aus. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GerichtBearbeiten(
    gericht: Gericht,
    montag: LocalDate,
    alle: List<Gericht>,
    einkaufen: Boolean,
    heute: LocalDate,
    vorlieben: Vorlieben,
    onVorlieben: (Vorlieben) -> Unit,
    onSpeichern: (Gericht) -> Unit,
    onLoeschen: (() -> Unit)?,
    onAbbrechen: () -> Unit,
) {
    var titel by remember { mutableStateOf(gericht.titel) }
    var zutaten by remember { mutableStateOf(gericht.zutaten) }
    // Zutaten, die die App selbst eingesetzt hat: solange niemand sie ändert, passen sie sich dem Gericht an
    var vorgeschlagen by remember { mutableStateOf<String?>(null) }
    var mahlzeit by remember { mutableStateOf(gericht.mahlzeit) }
    var tag by remember { mutableStateOf(gericht.tag) }
    val neu = gericht.id.isBlank()
    val schonDa = remember(alle, montag) { Essen.woche(alle, montag).flatMap { it.second }.map { it.titel } }
    val lieblinge = remember(alle, schonDa) { Essen.lieblinge(alle, schonDa, 8) }
    var runde by remember { mutableStateOf(0) }
    var vorliebenOffen by remember { mutableStateOf(false) }
    // Gekocht in den letzten drei Wochen oder diese Woche geplant: kommt nicht als Idee
    val gekocht = remember(alle, schonDa) { schonDa + alle.filter { it.tag >= heute.minusDays(21) }.map { it.titel } + lieblinge.map { it.titel } }
    val ideen = remember(vorlieben, mahlzeit, gekocht, runde) {
        Rezepte.ideen(vorlieben, mahlzeit == Mahlzeit.FRUEH, gekocht, heute.toEpochDay(), runde)
    }

    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (neu) "Was gibt es?" else "Gericht ändern", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                WochentagWahl((0L until 7L).map { montag.plusDays(it) }.map { it.dayOfWeek }, tag.dayOfWeek.takeIf { tag >= montag && tag < montag.plusDays(7) }) { d ->
                    tag = (0L until 7L).map { montag.plusDays(it) }.first { it.dayOfWeek == d }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Mahlzeit.entries.forEach { m ->
                        FilterChip(selected = mahlzeit == m, onClick = { mahlzeit = m }, label = { KnopfText(m.text, maxLines = 1) }, leadingIcon = { Bildsymbol(m.bild, groesse = 18.dp) }, shape = CircleShape, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(
                    value = titel,
                    onValueChange = { neuTitel ->
                        titel = neuTitel.take(120)
                        // Schon mal gekocht? Zutaten von damals, sonst typische Zutaten („Lasagne“ → Lasagneplatten, Hack …)
                        if (zutaten.isBlank() || zutaten == vorgeschlagen) {
                            val v = Essen.zutatenVorschlag(alle, titel)
                            if (v.isNotBlank() || zutaten == vorgeschlagen) { zutaten = v; vorgeschlagen = v.ifBlank { null } }
                        }
                    },
                    label = { Text("Gericht") },
                    placeholder = { Text("z. B. Spaghetti Bolognese", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (titel.isBlank() && lieblinge.isNotEmpty()) {
                    Text("Schon mal gekocht", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        lieblinge.forEach { l ->
                            SuggestionChip(
                                onClick = {
                                    titel = l.titel
                                    val z = l.zutaten.ifBlank { Rezepte.zutaten(l.titel) }
                                    if (z.isNotBlank()) { zutaten = z; vorgeschlagen = z }
                                },
                                label = { KnopfText(l.titel, maxLines = 1) },
                                icon = { Bildsymbol(Essen.bild(Gericht("", tag, mahlzeit, l.titel)), groesse = 18.dp) },
                                shape = CircleShape,
                            )
                        }
                    }
                }
                if (titel.isBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ideen für euch", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).semantics { heading() })
                        TextButton(onClick = { runde++ }) { KnopfText("Andere", maxLines = 1) }
                    }
                    if (ideen.isEmpty()) {
                        Text("Keine Idee passt zu euren Vorlieben.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ideen.forEach { r ->
                            SuggestionChip(
                                onClick = { titel = r.name.take(120); zutaten = r.zutaten.take(1000); vorgeschlagen = zutaten },
                                label = { KnopfText(r.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Bildsymbol(Essen.bild(Gericht("", tag, mahlzeit, r.name)), groesse = 18.dp) },
                                shape = CircleShape,
                            )
                        }
                    }
                    TextButton(onClick = { vorliebenOffen = true }) {
                        Icon(Symbole.Einstellungen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        KnopfText(if (vorlieben.leer) "Vorlieben angeben" else "Vorlieben: " + vorliebenKurz(vorlieben), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedTextField(
                    value = zutaten,
                    onValueChange = { zutaten = it.take(1000); vorgeschlagen = null },
                    label = { Text("Zutaten (freiwillig)") },
                    placeholder = { Text("z. B. Nudeln, 500 g Hackfleisch, Tomaten") },
                    minLines = 2,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    when {
                        vorgeschlagen != null && einkaufen -> "Vorgeschlagen, gern anpassen. Nach dem Speichern wählst du, was noch fehlt."
                        vorgeschlagen != null -> "Vorgeschlagen, gern anpassen. Mit Komma trennen."
                        einkaufen -> "Mit Komma trennen. Nach dem Speichern wählst du, was noch fehlt."
                        else -> "Mit Komma trennen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSpeichern(gericht.copy(titel = titel.trim(), zutaten = zutaten.trim(), mahlzeit = mahlzeit, tag = tag)) },
                enabled = titel.isNotBlank(),
            ) { KnopfText("Speichern") }
        },
        dismissButton = {
            Row {
                if (onLoeschen != null) {
                    TextButton(onClick = onLoeschen, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        KnopfText("Löschen")
                    }
                }
                TextButton(onClick = onAbbrechen) { KnopfText("Abbrechen") }
            }
        },
    )
    if (vorliebenOffen) VorliebenDialog(vorlieben, onFertig = { onVorlieben(it); vorliebenOffen = false; runde = 0 })
}

/** „vegetarisch, schnell, ohne Fisch“ – kurz für den Knopf. */
private fun vorliebenKurz(v: Vorlieben): String = buildList {
    if (v.vegetarisch) add("vegetarisch")
    if (v.schnell) add("schnell")
    if (v.kinder) add("für Kinder")
    if (v.magNicht.isNotEmpty()) add("ohne " + Rezepte.MAG_NICHT.map { it.first }.filter { it in v.magNicht }.joinToString(", "))
}.joinToString(", ")

/** Vorlieben fürs Essen: vegetarisch, schnell, Kinder mögen's, was bei uns keiner mag. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VorliebenDialog(start: Vorlieben, onFertig: (Vorlieben) -> Unit) {
    var v by remember { mutableStateOf(start) }
    val haptik = rememberHaptik()
    AlertDialog(
        onDismissRequest = { onFertig(v) },
        title = { Text("Vorlieben", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Danach richten sich die Ideen.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = v.vegetarisch, onClick = { haptik.tippen(); v = v.copy(vegetarisch = !v.vegetarisch) }, label = { KnopfText("Vegetarisch", maxLines = 1) }, shape = CircleShape)
                    FilterChip(selected = v.schnell, onClick = { haptik.tippen(); v = v.copy(schnell = !v.schnell) }, label = { KnopfText("Schnell", maxLines = 1) }, shape = CircleShape)
                    FilterChip(selected = v.kinder, onClick = { haptik.tippen(); v = v.copy(kinder = !v.kinder) }, label = { KnopfText("Kinder mögen's", maxLines = 1) }, shape = CircleShape)
                }
                Text("Mag bei uns keiner", style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Rezepte.MAG_NICHT.forEach { (name, _) ->
                        val an = name in v.magNicht
                        FilterChip(
                            selected = an,
                            onClick = { haptik.tippen(); v = v.copy(magNicht = if (an) v.magNicht - name else v.magNicht + name) },
                            label = { KnopfText(name, maxLines = 1) },
                            shape = CircleShape,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onFertig(v) }) { KnopfText("Fertig") } },
    )
}
