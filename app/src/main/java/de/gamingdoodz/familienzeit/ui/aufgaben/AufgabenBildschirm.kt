package de.gamingdoodz.familienzeit.ui.aufgaben

import de.gamingdoodz.familienzeit.ui.versteck.Versteck
import de.gamingdoodz.familienzeit.ui.versteck.Spass
import androidx.compose.foundation.lazy.LazyListScope
import de.gamingdoodz.familienzeit.ui.jahreszeit.seitenGrund
import de.gamingdoodz.familienzeit.ui.theme.ZweiListen
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.listen.hinspringen
import de.gamingdoodz.familienzeit.ui.listen.gesucht
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.symbole.SternFarbe
import de.gamingdoodz.familienzeit.ui.symbole.Bildsymbol
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import de.gamingdoodz.familienzeit.ui.hilfe.Seitentipp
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.daten.Aufgabe
import de.gamingdoodz.familienzeit.daten.Aufgaben
import de.gamingdoodz.familienzeit.daten.Aufgabenliste
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Pflicht
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Aufgaben und Ämtchen der Familie: anlegen (Erwachsene), abhaken (alle, auch Kinder), Sterne der Woche. */
@Composable
fun AufgabenBildschirm(
    kalender: Kalender,
    darfSchreiben: Boolean,
    onZurueck: (() -> Unit)?,
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    val haptik = rememberHaptik()
    val heute = remember { LocalDate.now() }
    var nur by rememberSaveable { mutableStateOf<String?>(null) }
    // Der gesuchte Eintrag könnte durch die Personenwahl ausgeblendet sein: erst alle zeigen
    LaunchedEffect(zeige) { if (zeige != null) nur = null }
    val personen = kalender.daten.personen
    val ids = remember(personen) { personen.map { it.id }.toSet() }
    val liste = remember(kalender.aufgaben, kalender.haken, nur, ids) {
        Aufgaben.liste(kalender.aufgaben, kalender.haken, heute, nur = nur, personen = ids)
    }
    val sterne = remember(kalender.haken) { Aufgaben.sterneDerWoche(kalender.haken, heute) }

    fun melden(text: String, rueckgaengig: (suspend () -> Unit)? = null) {
        scope.launch {
            leiste.currentSnackbarData?.dismiss()
            val r = leiste.showSnackbar(
                message = text,
                actionLabel = if (rueckgaengig != null) "Rückgängig" else null,
                withDismissAction = rueckgaengig != null,
                duration = if (rueckgaengig != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) rueckgaengig?.let { runCatching { it() } }
        }
    }

    fun versuchen(block: suspend () -> Unit) {
        scope.launch { runCatching { block() }.onFailure { melden(it.message ?: "Das hat nicht geklappt.") } }
    }

    AufgabenInhalt(
        liste = liste,
        personen = personen,
        sterne = sterne,
        heute = heute,
        darfSchreiben = darfSchreiben,
        nur = nur,
        onNur = { nur = it },
        leiste = leiste,
        onZurueck = onZurueck,
        zeige = zeige.takeIf { nur == null },
        onGezeigt = onGezeigt,
        offline = de.gamingdoodz.familienzeit.ui.kalender.offlineText(kalender),
        onAbhaken = { p, an ->
            if (an) haptik.fertig() else haptik.schalter(false)
            // Die letzte für heute: kurz feiern
            val dran = liste.ueberfaellig + liste.heute
            val alles = an && dran.size >= 2 && dran.any { it.schluessel == p.schluessel } && dran.all { it.istErledigt || it.schluessel == p.schluessel }
            versuchen {
                kalender.aufgabeAbhaken(p, an)
                if (alles) Versteck.zeigen(Spass.KONFETTI)
                if (an && p.aufgabe.sterne > 0) {
                    val namen = Aufgaben.hakenFuerAlle(p, kalender.eigenePerson()).mapNotNull { id -> personen.firstOrNull { it.id == id }?.name }
                    val wer = de.gamingdoodz.familienzeit.daten.namenListe(namen).ifBlank { null }
                    melden("+${p.aufgabe.sterne} " + (if (p.aufgabe.sterne == 1) "Stern" else "Sterne") + (wer?.let { " für $it" } ?: "") + "!")
                }
            }
        },
        onSpeichern = { a ->
            haptik.fertig()
            versuchen { kalender.aufgabeSpeichern(a) }
        },
        onLoeschen = { a ->
            haptik.deutlich()
            versuchen {
                val weg = kalender.aufgabeLoeschen(a.id) ?: return@versuchen
                melden("„${Aufgaben.titelOhneBild(a)}“ gelöscht") { kalender.aufgabenZurueck(listOf(weg)) }
            }
        },
        onAufraeumen = {
            haptik.deutlich()
            versuchen {
                val weg = kalender.aufgabenAufraeumen()
                if (weg.isNotEmpty()) {
                    melden(if (weg.size == 1) "Eine Aufgabe weggeräumt" else "${weg.size} Aufgaben weggeräumt") { kalender.aufgabenZurueck(weg) }
                }
            }
        },
    )
}

/** Der sichtbare Teil, ohne Kalender (auch für die Bilder der App). */
@Composable
fun AufgabenInhalt(
    liste: Aufgabenliste,
    personen: List<Person>,
    sterne: Map<String, Int>,
    heute: LocalDate,
    darfSchreiben: Boolean,
    nur: String?,
    onNur: (String?) -> Unit,
    onZurueck: (() -> Unit)?,
    onAbhaken: (Pflicht, Boolean) -> Unit,
    onSpeichern: (Aufgabe) -> Unit,
    onLoeschen: (Aufgabe) -> Unit,
    onAufraeumen: () -> Unit,
    leiste: SnackbarHostState = remember { SnackbarHostState() },
    /** Aus der Suche: diesen Eintrag zeigen (id), danach [onGezeigt]. */
    zeige: String? = null,
    onGezeigt: () -> Unit = {},
    /** Hinweis, solange die Verbindung fehlt. */
    offline: String? = null,
) {
    var bearbeiten by remember { mutableStateOf<Aufgabe?>(null) }
    val haptik = rememberHaptik()
    val neu = { bearbeiten = Aufgabe(id = "", titel = "", personen = listOfNotNull(nur)) }
    val plusInDerLeiste = plusInLeiste("Neue Aufgabe", aktiv = darfSchreiben, onClick = neu)

    Scaffold(
        containerColor = seitenGrund(),
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                ListenKopf(
                    when (val offen = liste.offenHeute) {
                        0 -> if (liste.leer) "Noch nichts drauf" else "Heute alles erledigt"
                        1 -> "1 Sache ist heute dran"
                        else -> "$offen Sachen sind heute dran"
                    },
                    "Aufgaben",
                    onZurueck,
                    offline,
                    Seitentipp.AUFGABEN.takeIf { !liste.leer },
                )
                if (personen.size > 1 || sterne.isNotEmpty()) {
                    PersonenFilter(personen, sterne, nur, onNur)
                }
            }
        },
        floatingActionButton = {
            if (darfSchreiben && !plusInDerLeiste) {
                FloatingActionButton(
                    onClick = { haptik.tippen(); neu() },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(64.dp).weicherSchatten(CircleShape, 8.dp),
                ) { Icon(Symbole.PlusRund, contentDescription = "Neue Aufgabe", modifier = Modifier.size(30.dp)) }
            }
        },
    ) { innen ->
        AnimatedContent(
            targetState = liste.leer,
            transitionSpec = { fadeIn(Bewegung.weich()).togetherWith(fadeOut(Bewegung.weich(Bewegung.DAUER / 2))) },
            modifier = Modifier.padding(innen).fillMaxSize(),
            label = "Aufgaben",
        ) { leer ->
            if (leer) {
                Leer(darfSchreiben)
                return@AnimatedContent
            }
            val zeigePerson = nur == null && personen.size > 1
            val rollen = rememberLazyListState()
            val rechts = rememberLazyListState()
            // Foldable und Tablet quer: links, was jetzt dran ist, rechts der Rest
            val zwei = doppelt() && (liste.ueberfaellig.isNotEmpty() || liste.heute.isNotEmpty()) &&
                (liste.bald.isNotEmpty() || liste.irgendwann.isNotEmpty() || liste.erledigt.isNotEmpty())
            val hell = hinspringen(zeige, onGezeigt) { id ->
                // Gleiche Reihenfolge wie unten in den Listen; leere Abschnitte haben keine Überschrift
                fun ids(vararg teile: List<Pflicht>) = teile.filter { it.isNotEmpty() }.flatMap { zeilen -> listOf("kopf") + zeilen.map { it.aufgabe.id } }
                val geschafft = if (liste.heute.isNotEmpty() && liste.heute.all { it.istErledigt } && liste.ueberfaellig.isEmpty()) listOf("geschafft") else emptyList()
                val jetzt = geschafft + ids(liste.ueberfaellig, liste.heute)
                val spaeter = ids(liste.bald, liste.irgendwann, liste.erledigt)
                when {
                    !zwei -> rollen to (jetzt + spaeter).indexOf(id)
                    id in jetzt -> rollen to jetzt.indexOf(id)
                    else -> rechts to spaeter.indexOf(id)
                }
            }
            fun LazyListScope.abschnitt(key: String, bild: String, titel: String, zeilen: List<Pflicht>, ende: (@Composable () -> Unit)? = null) {
                    if (zeilen.isEmpty()) return
                    item(key = "k_$key") { Abschnitt(bild, titel, zeilen.size, ende, Modifier.animateItem()) }
                    items(zeilen, key = { "${key}_${it.schluessel}" }) { p ->
                        AufgabeZeile(
                            p = p,
                            personen = personen,
                            heute = heute,
                            zeigePerson = zeigePerson,
                            onAbhaken = { onAbhaken(p, it) },
                            onBearbeiten = if (darfSchreiben) ({ bearbeiten = p.aufgabe }) else null,
                            modifier = Modifier.animateItem().gesucht(p.aufgabe.id == hell, MaterialTheme.shapes.large),
                        )
                    }
                }
            val jetztTeil: LazyListScope.() -> Unit = {
                if (liste.heute.isNotEmpty() && liste.heute.all { it.istErledigt } && liste.ueberfaellig.isEmpty()) {
                    item(key = "geschafft") { Geschafft(Modifier.animateItem()) }
                }
                abschnitt("ueber", "⏰", "Überfällig", liste.ueberfaellig)
                abschnitt("heute", "☀️", "Heute", liste.heute)
            }
            val spaeterTeil: LazyListScope.() -> Unit = {
                abschnitt("bald", "📅", "Die nächsten Tage", liste.bald)
                abschnitt("irgendwann", "💭", "Irgendwann", liste.irgendwann)
                abschnitt("erledigt", "🎉", "Erledigt", liste.erledigt) {
                    if (darfSchreiben) TextButton(onClick = onAufraeumen) { KnopfText("Aufräumen") }
                }
            }
            val raender = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = de.gamingdoodz.familienzeit.ui.kalender.PlatzFuerKnopf)
            if (zwei) {
                ZweiListen(rollen, rechts, raender, 8.dp, links = jetztTeil, rechts = spaeterTeil)
            } else {
                LazyColumn(
                    state = rollen,
                    contentPadding = raender,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    jetztTeil()
                    spaeterTeil()
                }
            }
        }
    }

    bearbeiten?.let { a ->
        AufgabeBearbeiten(
            aufgabe = a,
            personen = personen,
            heute = heute,
            onSpeichern = { onSpeichern(it); bearbeiten = null },
            onLoeschen = if (a.id.isNotBlank()) ({ onLoeschen(a); bearbeiten = null }) else null,
            onAbbrechen = { bearbeiten = null },
        )
    }
}

/** Alle oder eine Person, mit den Sternen dieser Woche. */
@Composable
private fun PersonenFilter(personen: List<Person>, sterne: Map<String, Int>, nur: String?, onNur: (String?) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = "alle") { PersonWahl(null, "Alle", null, nur == null) { onNur(null) } }
        items(personen, key = { it.id }) { p ->
            PersonWahl(p, p.name, sterne[p.id], nur == p.id) { onNur(if (nur == p.id) null else p.id) }
        }
    }
}

@Composable
private fun Abschnitt(bild: String, titel: String, anzahl: Int, ende: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp)) {
        Bildsymbol(bild, groesse = 22.dp, farbe = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(
            titel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.width(8.dp))
        Text("$anzahl", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        ende?.invoke()
    }
}

@Composable
private fun Geschafft(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f), MaterialTheme.shapes.large)
            .padding(20.dp),
    ) {
        Icon(Symbole.Pokal, contentDescription = null, tint = SternFarbe, modifier = Modifier.size(48.dp))
        Text("Alles für heute geschafft!", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Leer(darfSchreiben: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Bildsymbol("🧹", groesse = 72.dp, farbe = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.size(12.dp))
        Text("Noch keine Aufgaben", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(
            if (darfSchreiben) {
                "Tipp auf Plus: zum Beispiel „Zimmer aufräumen“ jeden Tag für Lena, mit Sternen. Die Kinder haken selbst ab."
            } else {
                "Hier stehen deine Aufgaben. Hak ab, was du geschafft hast, und sammle Sterne!"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
