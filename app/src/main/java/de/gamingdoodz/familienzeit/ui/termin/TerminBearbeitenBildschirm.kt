package de.gamingdoodz.familienzeit.ui.termin

import de.gamingdoodz.familienzeit.ui.theme.Zweispaltig
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import java.time.LocalDate
import de.gamingdoodz.familienzeit.daten.Entwurf
import de.gamingdoodz.familienzeit.daten.Geburtstage
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Vorlage
import de.gamingdoodz.familienzeit.daten.Vorlagen
import de.gamingdoodz.familienzeit.ui.vorlagen.AlsVorlageDialog
import de.gamingdoodz.familienzeit.ui.vorlagen.VorlagenLeiste
import de.gamingdoodz.familienzeit.daten.Teilen
import de.gamingdoodz.familienzeit.daten.Termin
import de.gamingdoodz.familienzeit.daten.Ueberschneidungen
import de.gamingdoodz.familienzeit.daten.Umwandlung
import de.gamingdoodz.familienzeit.ui.gestalten.TerminFeld
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.kalender.karteOeffnen
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.Bewegung
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Termin anlegen oder bearbeiten: alles auf einer ruhigen Seite, Wichtiges oben. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminBearbeitenBildschirm(
    kalender: Kalender,
    auftrag: Auftrag,
    onFertig: (Meldung?) -> Unit,
    /** Termine vom Foto übernehmen (nur bei neuen Terminen angeboten). */
    onFoto: (() -> Unit)? = null,
    /** Termin als QR-Code scannen (nur bei neuen Terminen angeboten). */
    onQr: (() -> Unit)? = null,
    /** Termin sagen statt tippen (nur bei neuen Terminen angeboten). */
    onSprechen: (() -> Unit)? = null,
    /** Vorlagen anlegen, ändern und löschen. */
    onVorlagen: (() -> Unit)? = null,
    /** Unter „Anpassen“ ausgeblendete Zeilen. */
    felderAus: Set<TerminFeld> = emptySet(),
) {
    val lage = remember(auftrag) { ausgangslage(kalender, auftrag) }
    var entwurf by rememberSaveable(auftrag, stateSaver = TerminSaver) { mutableStateOf(lage.entwurf) }
    var fragen by remember { mutableStateOf<Frage?>(null) }
    var speichert by remember { mutableStateOf(false) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val daten = kalender.daten
    // Gesprochenes gilt als Eingabe: nicht ohne Nachfrage verwerfen
    val geaendert = entwurf != lage.entwurf || auftrag.satz != null
    var gewaehlt by rememberSaveable(auftrag) { mutableStateOf(lage.vorlageId) }
    var alsVorlage by remember { mutableStateOf(false) }
    val kannSpeichern = entwurf.titel.isNotBlank() && !speichert
    val ausser = setOfNotNull(lage.original?.id)
    val ueberschneidungen = remember(entwurf, daten) { Ueberschneidungen.finden(Entwurf.naechstesMal(entwurf, LocalDate.now()), daten, ausser) }
    // Neuer Termin, den es am selben Tag vielleicht schon gibt, hier oder in einer anderen eigenen Gruppe
    val app = context.applicationContext as? de.gamingdoodz.familienzeit.FamilienZeit
    val andere = if (lage.neu && app?.kalender === kalender) app.andereFamilien() else emptyList()
    val gleiche = remember(entwurf.titel, entwurf.beginn, entwurf.von, daten, andere) {
        if (lage.neu) Teilen.gleiche(entwurf, daten, andere) else emptyList()
    }
    // Der Text bleibt beim Zuklappen stehen
    var gleicheZuletzt by remember { mutableStateOf(gleiche) }
    if (gleiche.isNotEmpty()) gleicheZuletzt = gleiche
    // Geburtstag: die ganze Reihe ab dem Geburtsjahr
    val alleJahre = lage.alleJahre && !auftrag.nurDieses
    // Das Geburtsjahr hat ein eigenes Feld, gespeichert steht es in der Notiz
    val mitGeburtsjahr = auftrag.geburtstag || alleJahre
    var geburtsjahr by rememberSaveable(auftrag) { mutableStateOf(Geburtstage.jahrIn(lage.entwurf.notiz)?.toString().orEmpty()) }

    val abbrechen = { if (geaendert) fragen = Frage.VERWERFEN else onFertig(null) }
    BackHandler(onBack = abbrechen)

    val haptik = rememberHaptik()
    val speichernJetzt: () -> Unit = {
        if (kannSpeichern) {
            speichert = true
            scope.launch {
                try {
                    val meldung = speichern(kalender, auftrag, lage, entwurf)
                    haptik.fertig()
                    onFertig(meldung)
                } catch (e: Exception) {
                    fehler = e.message ?: "Speichern hat nicht geklappt."
                    speichert = false
                }
            }
        }
    }

    // Farbe der gewählten Personen zieht sanft durch den Kopf der Seite
    val personen = daten.personen.filter { it.id in entwurf.personen }
    val farben = farbenVon(personen)
    val kopfFarbe by animateColorAsState(farben.first(), Bewegung.weich(), label = "Kopffarbe")
    val schema = MaterialTheme.colorScheme

    Scaffold(
        containerColor = schema.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        modifier = Modifier.semantics { heading() },
                        text = when {
                            auftrag.geburtstag -> "Geburtstag"
                            lage.neu -> "Neuer Termin"
                            lage.serie && auftrag.nurDieses -> "Nur diesen Termin ändern"
                            alleJahre -> "Geburtstag bearbeiten"
                            lage.serie -> "Termin und folgende ändern"
                            else -> "Termin bearbeiten"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = abbrechen) { Icon(Symbole.Schliessen, contentDescription = "Schließen") }
                },
                actions = {
                    Button(
                        onClick = speichernJetzt,
                        enabled = kannSpeichern,
                        modifier = Modifier.padding(end = 12.dp),
                    ) {

                        KnopfText("Speichern", style = MaterialTheme.typography.titleSmall)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innen ->
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to kopfFarbe.copy(alpha = 0.16f),
                        0.35f to schema.surface,
                    ),
                ),
        ) {
            Column(
                Modifier
                    .padding(innen)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TitelFeld(entwurf.titel, farben, fokus = lage.neu && auftrag.satz == null && lage.vorlageId == null, hinweis = if (auftrag.geburtstag) "Wer hat Geburtstag?" else "Was steht an?", onAendern = { entwurf = entwurf.copy(titel = it) }, onFertig = {})

                if (lage.neu && !auftrag.geburtstag) {
                    // Vorlagen und häufige Termine: ein Tipp füllt alles aus, der Tag bleibt
                    val angebot = remember(daten) { daten.vorlagen + daten.vorschlaege }
                    val gibtEs = daten.vorlagen.any { Vorlagen.schluessel(it.titel) == Vorlagen.schluessel(entwurf.titel) }
                    VorlagenLeiste(
                        vorlagen = angebot,
                        personen = daten.personen,
                        gewaehlt = gewaehlt,
                        alsVorlageMoeglich = entwurf.titel.isNotBlank() && !gibtEs && !daten.beispiel,
                        onWahl = { v ->
                            entwurf = v.aufTermin(entwurf)
                            gewaehlt = v.id
                        },
                        onAlsVorlage = { alsVorlage = true },
                        onSprechen = onSprechen,
                        onVorlagen = onVorlagen,
                        onFoto = onFoto,
                        onQr = onQr,
                    )
                }

                if (daten.beispiel) {
                    HinweisKarte(
                        Symbole.Familie,
                        "Zum Ausprobieren: Personen werden erst gespeichert, wenn du eine Familie hast.",
                    )
                }

                Zweispaltig(abstand = 14.dp, links = {
                Abschnitt(Symbole.Familie, "Für wen?") {
                    PersonenWahl(
                        personen = daten.personen,
                        gewaehlt = entwurf.personen,
                        onAendern = { entwurf = entwurf.copy(personen = it) },
                    )
                }

                Abschnitt(Symbole.Uhr, "Wann?") {
                    WannTeil(entwurf, ohneWiederholung = true) { entwurf = it }
                    if (mitGeburtsjahr) {
                        OutlinedTextField(
                            value = geburtsjahr,
                            onValueChange = { neu ->
                                geburtsjahr = neu.filter { it.isDigit() }.take(4)
                                entwurf = entwurf.copy(notiz = Geburtstage.mitJahr(Geburtstage.ohneJahr(entwurf.notiz), geburtsjahr).ifEmpty { null })
                            },
                            label = { Text("Geburtsjahr") },
                            supportingText = { Text("Dann steht das Alter dabei") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (alleJahre && entwurf.wiederholung != null) {
                        Text(
                            "Gilt für alle Jahre ab ${entwurf.beginn.year}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = schema.onSurfaceVariant,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = ueberschneidungen.isNotEmpty(),
                    enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                    exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
                ) {
                    UeberschneidungsKarte(ueberschneidungen)
                }

                AnimatedVisibility(
                    visible = gleiche.isNotEmpty(),
                    enter = fadeIn(Bewegung.weich()) + expandVertically(Bewegung.weich()),
                    exit = fadeOut(Bewegung.weich()) + shrinkVertically(Bewegung.weich()),
                ) {
                    GleicheKarte(gleicheZuletzt)
                }

                }, rechts = {
                // Was man nur manchmal braucht: je eine Zeile mit dem, was gerade gilt
                // Ausgeblendetes zeigt sich trotzdem, wenn schon etwas darin steht
                var alleFelder by rememberSaveable { mutableStateOf(false) }
                val mitFahrt = daten.personen.isNotEmpty() && !auftrag.geburtstag
                val mitSicht = (kalender.sichtMoeglich && !daten.beispiel) || entwurf.privat
                val mitWiederholung = !(lage.serie && auftrag.nurDieses)
                val belegt = remember(auftrag) {
                    buildSet {
                        val e = lage.entwurf
                        if (e.wiederholung != null) add(TerminFeld.WIEDERHOLEN)
                        if (!e.ort.isNullOrBlank()) add(TerminFeld.ORT)
                        if (!(if (mitGeburtsjahr) Geburtstage.ohneJahr(e.notiz) else e.notiz).isNullOrBlank()) add(TerminFeld.NOTIZ)
                        if (fahrtKurz(e, daten.personen).isNotBlank()) add(TerminFeld.FAHRT)
                        if (e.privat) add(TerminFeld.SICHT)
                        if (e.countdown) add(TerminFeld.COUNTDOWN)
                    }
                }
                fun da(f: TerminFeld) = alleFelder || f !in felderAus || f in belegt
                MehrKarte {
                    if (mitWiederholung && da(TerminFeld.WIEDERHOLEN)) {
                        KlappZeile(Symbole.Wiederholen, "Wiederholen", wiederholungKurz(entwurf)) {
                            WiederholungsWahl(entwurf) { entwurf = it }
                        }
                    }
                    if (da(TerminFeld.ERINNERN)) KlappZeile(Symbole.Glocke, "Erinnern", erinnerungKurz(entwurf)) {
                        ErinnerungsWahl(entwurf) { entwurf = entwurf.copy(erinnerungen = it) }
                    }
                    if (da(TerminFeld.ORT)) KlappZeile(Symbole.Ort, "Ort", entwurf.ort.orEmpty()) {
                        OutlinedTextField(
                            value = entwurf.ort.orEmpty(),
                            onValueChange = { entwurf = entwurf.copy(ort = it.take(200)) },
                            placeholder = { Text("Ort oder Adresse") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                            trailingIcon = {
                                AnimatedVisibility(visible = !entwurf.ort.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                                    TextButton(onClick = { karteOeffnen(context, entwurf.ort.orEmpty().trim()) }) { KnopfText("Karte") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (da(TerminFeld.NOTIZ)) KlappZeile(Symbole.Notiz, "Notiz", (if (mitGeburtsjahr) Geburtstage.ohneJahr(entwurf.notiz) else entwurf.notiz).orEmpty().lineSequence().first()) {
                        OutlinedTextField(
                            value = if (mitGeburtsjahr) Geburtstage.ohneJahr(entwurf.notiz) else entwurf.notiz.orEmpty(),
                            onValueChange = {
                                val text = it.take(980)
                                entwurf = entwurf.copy(notiz = if (mitGeburtsjahr) Geburtstage.mitJahr(text, geburtsjahr) else text)
                            },
                            placeholder = { Text("Zum Beispiel: Turnbeutel mitnehmen") },
                            minLines = 2,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (mitFahrt && da(TerminFeld.FAHRT)) {
                        KlappZeile(Symbole.Auto, "Bringen und abholen", fahrtKurz(entwurf, daten.personen)) {
                            BringtHoltTeil(entwurf, daten.personen) { entwurf = it }
                        }
                    }
                    // Wer sieht das? (erst, wenn der Server verborgene Termine wirklich zurückhält)
                    if (mitSicht && da(TerminFeld.SICHT)) {
                        val ich = remember(daten) { kalender.eigenePerson() }
                        KlappZeile(Symbole.Schloss, "Wer sieht das?", sichtKurz(entwurf)) {
                            SichtWahl(entwurf, daten.personen.filter { it.id != ich }, mitMoeglich = kalender.sichtMitMoeglich) { entwurf = it }
                        }
                    }
                    if (da(TerminFeld.COUNTDOWN)) KlappZeile(Symbole.Sanduhr, "Countdown", if (entwurf.countdown) "An" else "Aus") {
                        CountdownWahl(entwurf, LocalDate.now()) { entwurf = entwurf.copy(countdown = it) }
                    }
                    val fehlt = TerminFeld.entries.any {
                        !da(it) && (it != TerminFeld.FAHRT || mitFahrt) && (it != TerminFeld.SICHT || mitSicht) && (it != TerminFeld.WIEDERHOLEN || mitWiederholung)
                    }
                    if (fehlt) {
                        TextButton(onClick = { alleFelder = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { KnopfText("Mehr anzeigen") }
                    }
                }
                })

                if (!lage.neu) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { fragen = Frage.LOESCHEN },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Icon(Symbole.Loeschen, contentDescription = null, tint = schema.error, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        KnopfText(
                            when {
                                lage.serie && auftrag.nurDieses -> "Nur diesen Termin löschen"
                                lage.serie && auftrag.tag.isAfter(lage.original!!.beginn) -> "Diesen und alle folgenden löschen"
                                alleJahre -> "Geburtstag löschen"
                                else -> "Termin löschen"
                            },
                            color = schema.error,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }
    }

    when (fragen) {
        Frage.VERWERFEN -> AlertDialog(
            onDismissRequest = { fragen = null },
            title = { Text(if (lage.neu) "Termin verwerfen?" else "Änderungen verwerfen?") },
            text = { Text("Was du eingegeben hast, geht verloren.") },
            confirmButton = { TextButton(onClick = { fragen = null; onFertig(null) }) { KnopfText("Verwerfen") } },
            dismissButton = { TextButton(onClick = { fragen = null }) { KnopfText("Weiter bearbeiten") } },
        )
        Frage.LOESCHEN -> AlertDialog(
            onDismissRequest = { fragen = null },
            icon = { Icon(Symbole.Loeschen, contentDescription = null) },
            title = { Text("„${lage.original?.titel}“ löschen?") },
            text = { Text("Du kannst es gleich danach rückgängig machen. Gelöschte Termine bleiben 30 Tage im Papierkorb.") },
            confirmButton = {
                TextButton(onClick = {
                    fragen = null
                    val original = lage.original ?: return@TextButton
                    haptik.deutlich()
                    scope.launch {
                        try {
                            onFertig(loeschen(kalender, auftrag, original))
                        } catch (e: Exception) {
                            fehler = e.message ?: "Löschen hat nicht geklappt."
                        }
                    }
                }) { KnopfText("Löschen", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { fragen = null }) { KnopfText("Abbrechen") } },
        )
        null -> {}
    }
    if (alsVorlage) {
        AlsVorlageDialog(entwurf, onWeg = { alsVorlage = false }) { symbol, mitUhrzeit ->
            alsVorlage = false
            val ids = daten.personen.map { it.id }.toSet()
            scope.launch {
                try {
                    val v = kalender.vorlageSpeichern(Vorlage.aus(Entwurf.aufraeumen(entwurf, ids), symbol = symbol, mitUhrzeit = mitUhrzeit))
                    gewaehlt = v.id
                } catch (e: Exception) {
                    fehler = e.message ?: "Die Vorlage ließ sich nicht speichern."
                }
            }
        }
    }
    fehler?.let {
        AlertDialog(
            onDismissRequest = { fehler = null },
            title = { Text("Das hat nicht geklappt") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { fehler = null }) { KnopfText("OK") } },
        )
    }
}

private enum class Frage { VERWERFEN, LOESCHEN }

/** Großes Titelfeld ohne Rahmen, mit Farbpunkt der gewählten Personen. */
@Composable
private fun TitelFeld(titel: String, farben: List<Color>, fokus: Boolean, hinweis: String, onAendern: (String) -> Unit, onFertig: () -> Unit) {
    val fokusAnfrage = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (fokus) runCatching { fokusAnfrage.requestFocus() } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        de.gamingdoodz.familienzeit.ui.kalender.FarbStreifen(farben, Modifier.height(48.dp), breite = 8.dp)
        TextField(
            value = titel,
            onValueChange = { onAendern(it.take(120)) },
            placeholder = { Text(hinweis, style = MaterialTheme.typography.headlineMedium) },
            textStyle = MaterialTheme.typography.headlineMedium,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f).focusRequester(fokusAnfrage),
        )
    }
}

/** Entwurf über Drehen und Neustart der App hinweg behalten (als Server-JSON). */
private val TerminSaver = androidx.compose.runtime.saveable.Saver<Termin, String>(
    save = { t ->
        Umwandlung.felder(t).put("id", t.id.ifBlank { "_neu_" }).toString()
    },
    restore = { s ->
        Umwandlung.termin(JSONObject(s))?.let { if (it.id == "_neu_") it.copy(id = "") else it }
    },
)
