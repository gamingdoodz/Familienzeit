package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.FreieZeit
import de.gamingdoodz.familienzeit.daten.Kalenderdaten
import de.gamingdoodz.familienzeit.daten.Moeglichkeit
import de.gamingdoodz.familienzeit.daten.Person
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Umfrage
import de.gamingdoodz.familienzeit.daten.UmfrageAntwort
import de.gamingdoodz.familienzeit.daten.UmfrageGeheimnis
import de.gamingdoodz.familienzeit.daten.UmfrageInhalt
import de.gamingdoodz.familienzeit.daten.UmfragenQuelle
import de.gamingdoodz.familienzeit.daten.Zusage
import de.gamingdoodz.familienzeit.konto.ServerFehler
import de.gamingdoodz.familienzeit.ui.daten.Dateien
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.termin.Auftrag
import de.gamingdoodz.familienzeit.ui.termin.Freiraum
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.Umschalter
import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.doppelt
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Kachel im Blatt „Teilen“ und Titel der Seite zu einem Termin. */
const val WER_KOMMT_TITEL = "Wer kommt?"

/** Titel der Seite ohne Termin, der Kachel unter „Alle Funktionen“ und des Punkts in der Hilfe. */
const val ABSTIMMUNGEN_TITEL = "Abstimmungen"

/** Umfragen der angezeigten Familie, für die Zeile im Termin. */
val LocalUmfragen = compositionLocalOf<List<Umfrage>> { emptyList() }

private val tagMonat = DateTimeFormatter.ofPattern("d. MMMM", Zeitraum.DEUTSCH)

/** Öffnet die Seite „Wer kommt?“ von überall, beobachtet in App.kt. */
object WerKommt {
    /** [termin] leer = alle Abstimmungen. [tag]: Beginn des angetippten Vorkommens. */
    data class Stelle(val termin: String, val tag: LocalDate?)

    var auftrag by mutableStateOf<Stelle?>(null)

    fun oeffnen(t: Termin) {
        auftrag = Stelle(t.id, t.beginn)
    }

    fun oeffnenAbstimmungen() {
        auftrag = Stelle("", null)
    }

    /** Zum Termin (in den Einzelheiten): „4 kommen, 1 nicht“ oder „2 Abstimmungen“; null = noch nichts gefragt. */
    fun kurz(liste: List<Umfrage>, t: Termin): String? {
        if (t.familie != null || t.geburtstagVon != null) return null
        val meine = Umfrage.zumTermin(liste, t)
        if (meine.isEmpty()) return null
        val zusagen = meine.firstOrNull { it.inhalt.zusage }?.ergebnis()?.ifEmpty { null }
        val abstimmungen = meine.count { !it.inhalt.zusage }
        return listOfNotNull(
            zusagen,
            when (abstimmungen) {
                0 -> null
                1 -> "1 Abstimmung"
                else -> "$abstimmungen Abstimmungen"
            },
        ).joinToString(" · ").ifEmpty { "Noch keine Antworten" }
    }

    /** Nachricht zum Link: Frage, dann der Link. Kurz und ohne Umwege verständlich. */
    fun nachricht(u: Umfrage): String {
        val i = u.inhalt
        val link = UmfrageGeheimnis.adresse(u.geheimnis)
        if (!i.zusage) return listOf(i.frage, i.titel).filter { it.isNotEmpty() }.joinToString("\n") + "\nHier abstimmen, ohne App:\n$link"
        return listOf(i.titel, i.wann, i.ort).filter { it.isNotEmpty() }.joinToString("\n") + "\nKommst du? Hier antworten, ohne App:\n$link"
    }
}

private enum class Teil(val titel: String) { ZUSAGEN("Zusagen"), ABSTIMMEN("Abstimmen") }

/** Nachfrage vor etwas, das weg wäre. */
private class Rueckfrage(val titel: String, val text: String, val knopf: String, val onJa: suspend () -> Unit)

private const val ZUSAGE = "zusage"

/**
 * Zu- und Absagen und Abstimmungen zu [termin] (das angetippte Vorkommen), ohne Termin alle Abstimmungen.
 * Familie und Gäste (über den Link) stehen in einer Liste. [ich] = eigenes Konto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WerKommtBildschirm(
    quelle: UmfragenQuelle,
    daten: Kalenderdaten,
    ich: String?,
    meinName: String,
    darfSchreiben: Boolean,
    termin: Termin?,
    onZurueck: () -> Unit,
    onTermin: (Auftrag) -> Unit,
    onVerschieben: suspend (Termin) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val leiste = remember { SnackbarHostState() }
    var teil by rememberSaveable { mutableStateOf(if (termin == null) Teil.ABSTIMMEN else Teil.ZUSAGEN) }
    var neu by rememberSaveable { mutableStateOf(false) }
    var rueckfrage by remember { mutableStateOf<Rueckfrage?>(null) }
    // Aufgeklappte Abstimmung: null = noch nichts angetippt, "" = alle zu
    var auf by rememberSaveable { mutableStateOf<String?>(null) }
    var gaesteVon by remember { mutableStateOf<String?>(null) }
    // Eigene Antworten, die gerade zum Server gehen: gleich zeigen, nicht erst wenn er sie bestätigt
    val unterwegs = remember { mutableStateMapOf<String, UmfrageAntwort?>() }
    val sperre = remember { Mutex() }
    var arbeitet by remember { mutableStateOf(false) }

    suspend fun melden(e: Exception) {
        leiste.showSnackbar(
            when {
                e is ServerFehler && e.keineVerbindung -> "Dafür brauchst du Internet."
                else -> e.message ?: "Das hat nicht geklappt."
            },
        )
    }

    fun tun(block: suspend () -> Unit) {
        if (arbeitet) return
        arbeitet = true
        scope.launch {
            val fehler = try {
                sperre.withLock { block() }
                null
            } catch (e: ServerFehler) {
                e
            }
            arbeitet = false
            fehler?.let { melden(it) }
        }
    }

    // Beim Öffnen frisch holen; ohne Internet steht da, was zuletzt bekannt war
    LaunchedEffect(Unit) { if (!daten.beispiel) runCatching { quelle.laden() } }

    val ichPerson = daten.personen.firstOrNull { it.nutzer != null && it.nutzer == ich }
    val name = ichPerson?.name ?: meinName
    val alle = quelle.liste
    val meine = if (termin != null) Umfrage.zumTermin(alle, termin) else alle.filter { it.inhalt.event.isEmpty() || daten.termin(it.inhalt.event)?.imPapierkorb == false }

    fun eigene(u: Umfrage?, schluessel: String): UmfrageAntwort? =
        if (unterwegs.containsKey(schluessel)) unterwegs[schluessel]
        else if (u?.anonym == true) u.eigeneWahl?.let { UmfrageAntwort("", ich.orEmpty(), "", wahl = it) }
        else u?.antworten?.firstOrNull { !it.gast && it.user == ich }

    /** Umfrage, wie sie mit der eigenen Antwort aussieht, die noch unterwegs ist. */
    fun Umfrage.jetzt(schluessel: String): Umfrage =
        if (anonym || !unterwegs.containsKey(schluessel)) this
        else copy(antworten = antworten.filter { it.gast || it.user != ich } + listOfNotNull(unterwegs[schluessel]))

    val zusage = meine.firstOrNull { it.inhalt.zusage }
    val (beendete, laufende) = meine.filter { !it.inhalt.zusage }.partition { it.vorbei() }
    val abstimmungen = laufende + beendete
    // Gibt es nur eine, steht sie gleich offen da
    val offene = auf ?: abstimmungen.singleOrNull()?.id

    suspend fun zusageHolen(): Umfrage {
        val t = termin!!
        // Vielleicht hat gerade jemand anders schon gefragt
        quelle.laden()
        return Umfrage.zumTermin(quelle.liste, t).firstOrNull { it.inhalt.zusage }
            ?: quelle.anlegen(Umfrage.mitTermin(UmfrageInhalt(zusage = true, von = name), t), t.ende)
    }

    fun antworten(schluessel: String, antwort: UmfrageAntwort?, umfrage: suspend () -> Umfrage) {
        unterwegs[schluessel] = antwort
        scope.launch {
            var fehler: ServerFehler? = null
            sperre.withLock {
                // Inzwischen weitergetippt: nur das Letzte schicken
                if (!unterwegs.containsKey(schluessel) || unterwegs[schluessel] != antwort) return@withLock
                try {
                    quelle.antworten(umfrage(), antwort)
                } catch (e: ServerFehler) {
                    fehler = e
                }
                if (unterwegs[schluessel] == antwort) unterwegs.remove(schluessel)
            }
            fehler?.let { melden(it) }
        }
    }

    fun verschicken(umfrage: suspend () -> Umfrage) = tun {
        val u = umfrage()
        if (!u.aussen) quelle.aendern(u, aussen = true)
        Dateien.textTeilen(context, WerKommt.nachricht(u), titel = u.inhalt.titel.ifEmpty { u.inhalt.frage })
    }

    @Composable
    fun Mehr(u: Umfrage) = MehrMenue(
        u,
        onAussen = { tun { quelle.aendern(u, aussen = false) } },
        onZeigen = { tun { quelle.aendern(u, zeigen = !u.zeigen) } },
        onBeenden = { tun { quelle.aendern(u, beendet = !u.beendet) } },
        onGaeste = if (!u.inhalt.zusage && !u.anonym && u.antworten.any { it.gast }) ({ gaesteVon = u.id }) else null,
        onLoeschen = {
            rueckfrage = Rueckfrage(
                if (u.inhalt.zusage) "Alle Antworten löschen?" else "Abstimmung löschen?",
                "Alle Antworten sind dann weg und der Link gilt nicht mehr.", "Löschen",
            ) { quelle.loeschen(u) }
        },
    )

    fun antwortLoeschen(u: Umfrage, a: UmfrageAntwort) {
        rueckfrage = Rueckfrage("Antwort löschen?", "Die Antwort von ${a.name.ifEmpty { "diesem Gast" }} ist dann weg.", "Löschen") { quelle.antwortLoeschen(u, a) }
    }

    if (neu) {
        AbstimmungNeu(
            termin,
            beschaeftigt = arbeitet,
            leiste = leiste,
            onZurueck = { neu = false },
            onStart = { inhalt, zeigen ->
                tun {
                    val mit = inhalt.copy(von = name)
                    val u = quelle.anlegen(if (termin != null) Umfrage.mitTermin(mit, termin) else mit, termin?.ende ?: inhalt.schluss?.atZone(ZoneId.systemDefault())?.toLocalDate(), zeigen = zeigen)
                    auf = u.id
                    neu = false
                }
            },
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(leiste) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (termin == null) ABSTIMMUNGEN_TITEL else WER_KOMMT_TITEL,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(
            Modifier.padding(innen).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (daten.beispiel) {
                Leer("Erst eine Familie gründen", "Dann könnt ihr zusammen abstimmen und Gäste per Link fragen.")
                return@Column
            }
            if (termin != null) {
                Column(Modifier.padding(horizontal = 4.dp)) {
                    Text(termin.titel, style = MaterialTheme.typography.titleLarge)
                    Text(Umfrage.wann(termin), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Umschalter(Teil.entries, teil, { it.titel }, { teil = it })
            }
            if (teil == Teil.ZUSAGEN && termin != null) {
                Zweispaltig(
                    abstand = 14.dp,
                    auchQuer = true,
                    links = {
                        val offen = zusage?.vorbei() != true
                        if (offen && (zusage != null || darfSchreiben)) {
                            Kommst(eigene(zusage, ZUSAGE)) { wert, anzahl ->
                                val a = wert?.let { UmfrageAntwort("", ich.orEmpty(), name, it, anzahl) }
                                antworten(ZUSAGE, a) { zusage ?: zusageHolen() }
                            }
                        }
                        if (darfSchreiben) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                LinkKnopf(offen, arbeitet, Modifier.weight(1f)) { verschicken { zusage ?: zusageHolen() } }
                                zusage?.let { Mehr(it) }
                            }
                            Leise(
                                when {
                                    !offen -> "Beendet. Niemand kann mehr antworten."
                                    zusage?.aussen == true -> "Der Link gilt. Wer ihn hat, sieht nur diesen Termin und antwortet ohne App."
                                    else -> "Auch für Leute ohne App: Sie sehen nur diesen Termin."
                                },
                            )
                        }
                    },
                    rechts = {
                        val u = zusage?.jetzt(ZUSAGE)
                        if (u == null || u.antworten.isEmpty()) {
                            Leise("Noch keine Antworten.")
                        } else {
                            Antworten(u, daten, darfSchreiben) { antwortLoeschen(u, it) }
                        }
                    },
                )
            } else {
                if (abstimmungen.isEmpty()) {
                    Leer("Noch keine Abstimmung", if (darfSchreiben) "Frag die Familie oder Freunde: Welcher Tag passt, was gibt es zu essen, wohin geht es?" else "Hier siehst du, worüber deine Familie abstimmt.")
                }
                val karte: @Composable (Umfrage) -> Unit = { roh ->
                    val u = roh.jetzt(roh.id)
                    AbstimmungsKarte(
                        u,
                        daten,
                        aufgeklappt = roh.id == offene,
                        onKlappen = { auf = if (roh.id == offene) "" else roh.id },
                        ueber = if (termin == null) u.inhalt.titel else "",
                        meineWahl = eigene(roh, roh.id)?.wahl.orEmpty(),
                        onWahl = { wahl -> antworten(roh.id, if (wahl.isEmpty()) null else UmfrageAntwort("", ich.orEmpty(), name, wahl = wahl)) { roh } },
                    ) {
                        if (darfSchreiben) {
                            UebernehmenKnopf(u, daten, onTermin) { neuerTermin, m ->
                                rueckfrage = Rueckfrage(
                                    if (m.tag != null) "Termin verschieben?" else "Ort eintragen?",
                                    "„${neuerTermin.titel}“: ${m.text}. Die Abstimmung ist dann beendet.", "Übernehmen",
                                ) {
                                    onVerschieben(neuerTermin)
                                    quelle.aendern(roh, beendet = true)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                LinkKnopf(!u.vorbei(), arbeitet, Modifier.weight(1f)) { verschicken { roh } }
                                Mehr(roh)
                            }
                        }
                    }
                }
                val zwei = doppelt()
                val karten: @Composable (List<Umfrage>) -> Unit = { liste ->
                    if (zwei) {
                        liste.chunked(2).forEach { paar ->
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                paar.forEach { Box(Modifier.weight(1f)) { key(it.id) { karte(it) } } }
                                if (paar.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        liste.forEach { key(it.id) { karte(it) } }
                    }
                }
                karten(laufende)
                if (darfSchreiben) {
                    FilledTonalButton(onClick = { neu = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Symbole.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText("Neue Abstimmung", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (beendete.isNotEmpty()) {
                    Text("Beendet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() })
                    karten(beendete)
                }
            }
        }
    }

    rueckfrage?.let { r ->
        AlertDialog(
            onDismissRequest = { rueckfrage = null },
            title = { Text(r.titel) },
            text = { Text(r.text) },
            confirmButton = { TextButton(onClick = { rueckfrage = null; tun { r.onJa() } }) { KnopfText(r.knopf) } },
            dismissButton = { TextButton(onClick = { rueckfrage = null }) { KnopfText("Abbrechen") } },
        )
    }
    alle.firstOrNull { it.id == gaesteVon }?.let { u ->
        AlertDialog(
            onDismissRequest = { gaesteVon = null },
            title = { Text("Antworten von Gästen") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    u.antworten.filter { it.gast }.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(a.name.ifEmpty { "Ohne Namen" }, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { gaesteVon = null; antwortLoeschen(u, a) }) {
                                Icon(Symbole.Loeschen, contentDescription = "Antwort von ${a.name} löschen")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { gaesteVon = null }) { KnopfText("Fertig") } },
        )
    }
}

@Composable
internal fun UmfrageKarte(inhalt: @Composable ColumnScope.() -> Unit) {
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = inhalt)
    }
}

/** „Kommst du?“ für mich selbst, bei Ja auch mit wie vielen. Noch einmal antippen nimmt die Antwort zurück. */
@Composable
private fun Kommst(meine: UmfrageAntwort?, onAntwort: (Zusage?, Int) -> Unit) = UmfrageKarte {
    Text("Kommst du?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    val anzahl = meine?.anzahl ?: 1
    Umschalter<Zusage?>(Zusage.entries, meine?.zusage, { it!!.titel }, { onAntwort(if (it == meine?.zusage) null else it, 1) })
    if (meine?.zusage == Zusage.JA) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Wie viele seid ihr?", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            FilledTonalIconButton(onClick = { onAntwort(Zusage.JA, anzahl - 1) }, enabled = anzahl > 1, modifier = Modifier.size(48.dp)) {
                Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "Eine Person weniger" })
            }
            Text("$anzahl", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.width(48.dp))
            FilledTonalIconButton(
                onClick = { onAntwort(Zusage.JA, anzahl + 1) }, enabled = anzahl < UmfrageAntwort.HOECHSTENS_PERSONEN, modifier = Modifier.size(48.dp),
            ) { Icon(Symbole.Plus, contentDescription = "Eine Person mehr") }
        }
    }
}

@Composable
private fun LinkKnopf(offen: Boolean, arbeitet: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = offen && !arbeitet, modifier = modifier.heightIn(min = 52.dp)) {
        Icon(Symbole.Teilen, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        KnopfText("Link verschicken", style = MaterialTheme.typography.titleMedium)
    }
}

/** Alle Antworten, Familie und Gäste zusammen: erst wer kommt, dann vielleicht, dann nicht. */
@Composable
private fun Antworten(u: Umfrage, daten: Kalenderdaten, darfLoeschen: Boolean, onLoeschen: (UmfrageAntwort) -> Unit) = UmfrageKarte {
    Text(u.ergebnis(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    u.antworten.filter { it.zusage != null }.sortedBy { it.zusage }.forEach { a ->
        val person = daten.personen.firstOrNull { !a.gast && it.nutzer == a.user }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            PersonBild(person ?: gastPerson(a), groesse = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(person?.name ?: a.name.ifEmpty { "Ohne Namen" }, style = MaterialTheme.typography.bodyLarge)
                val unten = listOfNotNull(
                    when (a.zusage) {
                        Zusage.JA -> if (a.anzahl > 1) "Kommt, ${a.anzahl} Personen" else "Kommt"
                        Zusage.VIELLEICHT -> "Vielleicht"
                        else -> "Kommt nicht"
                    },
                    "Gast".takeIf { a.gast },
                    a.nachricht.takeIf { it.isNotEmpty() }?.let { "„$it“" },
                )
                Text(unten.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (a.gast && darfLoeschen) {
                IconButton(onClick = { onLoeschen(a) }) {
                    Icon(Symbole.Loeschen, contentDescription = "Antwort von ${a.name} löschen", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    val fehlen = daten.personen.filter { p -> p.nutzer != null && u.antworten.none { it.user == p.nutzer } }
    if (fehlen.isNotEmpty()) Leise("Noch offen: ${fehlen.joinToString(", ") { it.name }}")
}

/** Gäste haben kein Bild: Buchstabe in einer Farbe, die zum Namen passt. */
private fun gastPerson(a: UmfrageAntwort) = Person("gast", a.name.ifEmpty { "?" }, farbe = Math.floorMod(a.name.hashCode(), 8))

@Composable
private fun AbstimmungsKarte(
    u: Umfrage,
    daten: Kalenderdaten,
    aufgeklappt: Boolean,
    onKlappen: () -> Unit,
    ueber: String,
    meineWahl: Set<String>,
    onWahl: (Set<String>) -> Unit,
    unten: @Composable ColumnScope.() -> Unit,
) {
    val form = MaterialTheme.shapes.large
    Surface(shape = form, color = kartenFarbe(), modifier = Modifier.weicherSchatten(form, 3.dp).fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = if (aufgeklappt) "Zuklappen" else "Aufklappen", role = Role.Button, onClick = onKlappen)
                    .semantics { stateDescription = if (aufgeklappt) "aufgeklappt" else "zugeklappt" }
                    .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AbstimmungsKopf(u, aufgeklappt, ueber, abgestimmt = meineWahl.isNotEmpty() || u.gestimmt, Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                val drehung by animateFloatAsState(if (aufgeklappt) 90f else 0f, Bewegung.weich(), label = "Pfeil")
                Icon(Symbole.Weiter, contentDescription = null, modifier = Modifier.size(20.dp).rotate(drehung))
            }
            AnimatedVisibility(
                visible = aufgeklappt,
                enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Wahl(u, daten, meineWahl, onWahl)
                    unten()
                }
            }
        }
    }
}

/** Zugeklappt reicht ein Blick: Wie viele haben geantwortet, was liegt vorn, fehlt meine Stimme noch? */
@Composable
private fun AbstimmungsKopf(u: Umfrage, aufgeklappt: Boolean, ueber: String, abgestimmt: Boolean, modifier: Modifier) {
    val i = u.inhalt
    val offen = !u.vorbei()
    Column(modifier) {
        Text(i.frage, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        if (!aufgeklappt) {
            val zahl = if (u.anonym) u.stimmen else u.antworten.size
            Leise(
                listOfNotNull(
                    ueber.ifEmpty { null },
                    when (zahl) {
                        0 -> "Noch keine Stimme"
                        1 -> "1 Stimme"
                        else -> "$zahl Stimmen"
                    },
                    u.vorn()?.let { "Vorn: ${it.text.replace(" Uhr", "\u00A0Uhr")}" },
                ).joinToString(" · "),
            )
            if (offen) {
                Text(
                    if (abgestimmt) "Du hast abgestimmt" else "Deine Stimme fehlt noch",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (abgestimmt) FontWeight.Normal else FontWeight.Bold),
                    color = if (abgestimmt) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                )
            }
            return@Column
        }
        val stand = when {
            !offen -> "Beendet"
            i.schluss != null -> "Bis ${tagMonat.format(i.schluss.minusSeconds(1).atZone(ZoneId.systemDefault()))}"
            i.mehrere -> "Mehreres geht"
            else -> null
        }
        Leise(listOfNotNull(ueber.ifEmpty { null }, "Von ${i.von}".takeIf { i.von.isNotEmpty() }, "Anonym".takeIf { u.anonym }, stand).joinToString(" · "))
    }
}

/** Die Antworten zum Antippen, mit Zwischenstand. */
@Composable
private fun Wahl(u: Umfrage, daten: Kalenderdaten, meineWahl: Set<String>, onWahl: (Set<String>) -> Unit) {
    val i = u.inhalt
    val offen = !u.vorbei()
    val teilnehmer = u.antworten.size
    val verdeckt = u.anonym && teilnehmer < Umfrage.ANONYM_AB
    // Schein liegt auf einem anderen Handy: nur dort lässt sich die Stimme ändern
    val woanders = u.anonym && u.gestimmt && u.eigeneWahl == null
    i.moeglich.forEach { m ->
        val stimmen = u.stimmen(m)
        val an = m.id in meineWahl
        val namen = if (u.anonym) "" else stimmen.joinToString(", ") { a -> daten.personen.firstOrNull { !a.gast && it.nutzer == a.user }?.name ?: a.name }
        Surface(
            selected = an,
            onClick = { onWahl(if (i.mehrere) (if (an) meineWahl - m.id else meineWahl + m.id) else if (an) emptySet() else setOf(m.id)) },
            enabled = offen && !woanders,
            shape = MaterialTheme.shapes.medium,
            color = if (an) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth().semantics { role = if (i.mehrere) Role.Checkbox else Role.RadioButton },
        ) {
            Column(Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (an) {
                        Icon(Symbole.Haken, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(m.text.replace(" Uhr", "\u00A0Uhr"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    if (!verdeckt) Text("${stimmen.size}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                if (!verdeckt) Balken(if (teilnehmer == 0) 0f else stimmen.size / teilnehmer.toFloat())
                if (namen.isNotEmpty()) Text(namen, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (u.anonym) {
        val zahl = if (u.stimmen == 1) "1 Stimme" else "${u.stimmen} Stimmen"
        Leise(
            when {
                woanders -> "$zahl. Du hast auf einem anderen Gerät abgestimmt."
                verdeckt -> "$zahl. Das Ergebnis erscheint ab ${Umfrage.ANONYM_AB} Stimmen."
                else -> "$zahl. Niemand sieht, wer was gewählt hat."
            },
        )
    }
}

@Composable
private fun Balken(teil: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth(teil.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

/** Eine Antwort liegt vorn: gleich in den Termin übernehmen oder einen neuen Termin daraus machen. */
@Composable
private fun UebernehmenKnopf(u: Umfrage, daten: Kalenderdaten, onTermin: (Auftrag) -> Unit, onUebernehmen: (Termin, Moeglichkeit) -> Unit) {
    val m = u.vorn()?.takeIf { it.tag != null || it.istOrt } ?: return
    val event = u.inhalt.event
    val (titel, tun) = if (event.isEmpty()) {
        val tag = m.tag ?: return
        "Als Termin eintragen" to {
            val raum = m.zeit?.let { Freiraum(FreieZeit.Fenster(it, it.plusHours(2).takeIf { e -> e > it } ?: it.withHour(23).withMinute(59)), FreieZeit.Dauer.ZWEI, emptyList()) }
            onTermin(Auftrag(null, tag, freiraum = raum))
        }
    } else {
        // Serien verschiebt man im Termin selbst (nur dieser oder alle?)
        val t = daten.termin(event)?.takeIf { it.wiederholung == null } ?: return
        val neu = Umfrage.uebernehmen(t, m)
        if (neu == t) return
        (if (m.tag != null) "${tagMonat.format(m.tag)} nehmen" else "Diesen Ort nehmen") to { onUebernehmen(neu, m) }
    }
    FilledTonalButton(onClick = tun, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Icon(Symbole.Heute, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        KnopfText(titel, style = MaterialTheme.typography.titleMedium)
    }
}

/** Was man selten braucht: Link abschalten, Antworten für Gäste zeigen, beenden, löschen. */
@Composable
private fun MehrMenue(u: Umfrage, onAussen: () -> Unit, onZeigen: () -> Unit, onBeenden: () -> Unit, onGaeste: (() -> Unit)?, onLoeschen: () -> Unit) {
    var offen by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(onClick = { offen = true }, modifier = Modifier.size(52.dp)) { Icon(Symbole.Menue, contentDescription = "Mehr") }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }, shape = RoundedCornerShape(20.dp), containerColor = kartenFarbe()) {
            @Composable
            fun Punkt(symbol: ImageVector, titel: String, onClick: () -> Unit) = DropdownMenuItem(
                text = { KnopfText(titel, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start) },
                leadingIcon = { Icon(symbol, contentDescription = null) },
                onClick = { offen = false; onClick() },
            )
            if (u.aussen) Punkt(Symbole.Schloss, "Link abschalten", onAussen)
            // Haben Gäste schon geantwortet, wurde ihnen gesagt, dass es nur die Familie sieht
            if (u.zeigen) Punkt(Symbole.AugeZu, if (u.anonym) "Ergebnis verbergen" else "Antworten verbergen", onZeigen)
            else if (!u.gaesteDa) Punkt(Symbole.Familie, if (u.anonym) "Gäste sehen das Ergebnis" else "Gäste sehen Antworten", onZeigen)
            onGaeste?.let { Punkt(Symbole.Person, "Antworten von Gästen", it) }
            if (u.beendet) Punkt(Symbole.Zurueckholen, "Wieder öffnen", onBeenden) else Punkt(Symbole.Stopp, "Beenden", onBeenden)
            Punkt(Symbole.Loeschen, "Löschen", onLoeschen)
        }
    }
}

@Composable
internal fun Leise(text: String) {
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Leer(titel: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Symbole.Aufgaben, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(56.dp))
        Text(titel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
