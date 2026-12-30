package de.gamingdoodz.familienzeit.ui.einstellungen

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.gamingdoodz.familienzeit.BuildConfig
import de.gamingdoodz.familienzeit.daten.Abo
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.konto.Tresor
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.KartenSpalten
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import kotlinx.coroutines.CancellationException

internal const val SICHERHEIT_TITEL = "Sicherheit und Datenschutz"

/** Wohin die Termine gespiegelt werden (Einstellungen → Andere Kalender). */
internal enum class SpiegelZiel {
    AUS,
    /** Google Kalender: Google kann mitlesen. */
    GOOGLE,
    /** Kalender ohne Konto, bleibt auf dem Handy. */
    HANDY,
    /** Kalender eines anderen Anbieters, oder auf diesem Handy nicht (mehr) zu erkennen. */
    ANDERER,
}

internal fun spiegelZiel(an: Boolean, ziel: Spiegel.Ziel?): SpiegelZiel = when {
    !an -> SpiegelZiel.AUS
    ziel == null -> SpiegelZiel.ANDERER
    ziel.google -> SpiegelZiel.GOOGLE
    ziel.lokal -> SpiegelZiel.HANDY
    else -> SpiegelZiel.ANDERER
}

/** Was die Sicherheit gerade ausmacht. Was sich nicht prüfen ließ, ist null und wird auch so angezeigt. */
internal data class SicherheitsLage(
    /** null = noch keine Familie. */
    val stand: Tresor.Stand?,
    /** Aus [Tresor.stufe]: erst ab 2 sind auch Personen, Fälligkeiten und wer etwas eingetragen hat verschlüsselt. */
    val stufe: Int = 1,
    val sperreFehlt: Boolean = false,
    val spiegel: SpiegelZiel = SpiegelZiel.AUS,
    /** Eigene Abo-Links. */
    val abos: List<Abo.Link>? = null,
    /** Abo-Links oder Bildschirme sind noch unterwegs. */
    val laedt: Boolean = false,
    /** Namen der verbundenen Bildschirme. */
    val bildschirme: List<String>? = null,
    /** So viele Links für Gäste gelten gerade („Wer kommt?“ und Abstimmungen der Familie). */
    val gaestelinks: Int = 0,
)

/** Wo man einen Punkt ändern kann. */
internal enum class SicherheitsWeg { ANDERE_KALENDER, FAMILIE, SPERRE }

/** Eine Zeile unter „Bei euch gerade“: [achtung] = hier kommt jemand an Lesbares, oder es fehlt ein Schutz. */
internal data class SicherheitsPunkt(val titel: String, val text: String, val achtung: Boolean, val weg: SicherheitsWeg? = null)

internal fun sicherheitsPunkte(lage: SicherheitsLage): List<SicherheitsPunkt> = buildList {
    add(
        when {
            lage.stand == null -> SicherheitsPunkt(
                "Noch keine Familie",
                "Sobald du eine Familie gründest oder beitrittst, startet die Verschlüsselung von selbst.",
                achtung = false,
            )
            lage.stand == Tresor.Stand.OFFEN -> SicherheitsPunkt(
                "Noch nicht verschlüsselt",
                "Im Moment kann der Server lesen, was ihr eintragt. Die Verschlüsselung startet von selbst, " +
                    "sobald alle in der Familie die neueste FamilienZeit geöffnet haben.",
                achtung = true,
            )
            lage.stand == Tresor.Stand.WARTET -> SicherheitsPunkt(
                "Verschlüsselt, Schlüssel kommt noch",
                "Dieses Gerät bekommt ihn, sobald jemand aus der Familie FamilienZeit öffnet.",
                achtung = false,
            )
            lage.stufe < 2 -> SicherheitsPunkt(
                "Das meiste ist verschlüsselt",
                "Der Rest folgt von selbst, etwa zwei Tage nachdem alle in der Familie die neueste FamilienZeit haben.",
                achtung = false,
            )
            else -> SicherheitsPunkt(
                "Eure Daten sind verschlüsselt",
                "Was ihr eintragt, liegt nur verschlüsselt auf dem Server. Den Schlüssel haben nur eure Geräte.",
                achtung = false,
            )
        },
    )
    if (lage.stand != null) add(aboPunkt(lage))
    if (lage.gaestelinks > 0) add(
        SicherheitsPunkt(
            if (lage.gaestelinks == 1) "1 Link für Gäste ist an" else "${lage.gaestelinks} Links für Gäste sind an",
            "Wer einen hat, sieht nur diesen einen Termin oder diese Abstimmung und kann antworten. Abschalten: „Wer kommt?“ im Termin oder unter „Alle Funktionen“ die Abstimmungen, dort auf „Mehr“.",
            achtung = true,
        ),
    )
    add(
        when (lage.spiegel) {
            SpiegelZiel.AUS -> SicherheitsPunkt(
                "Kein anderer Kalender",
                "Dieses Handy trägt eure Termine nirgends sonst ein.",
                achtung = false, weg = SicherheitsWeg.ANDERE_KALENDER,
            )
            SpiegelZiel.GOOGLE -> SicherheitsPunkt(
                "Termine stehen auch bei Google",
                "Dein Google Kalender ist eingeschaltet. Dort gilt unsere Verschlüsselung nicht, Google kann diese Termine lesen.",
                achtung = true, weg = SicherheitsWeg.ANDERE_KALENDER,
            )
            SpiegelZiel.HANDY -> SicherheitsPunkt(
                "Termine stehen auch im Handy-Kalender",
                "Sie bleiben auf diesem Handy. Andere Apps mit Kalender-Erlaubnis können sie dort aber lesen.",
                achtung = true, weg = SicherheitsWeg.ANDERE_KALENDER,
            )
            SpiegelZiel.ANDERER -> SicherheitsPunkt(
                "Termine stehen auch in einem anderen Kalender",
                "Dort gilt unsere Verschlüsselung nicht. Der Anbieter dieses Kalenders kann diese Termine lesen.",
                achtung = true, weg = SicherheitsWeg.ANDERE_KALENDER,
            )
        },
    )
    if (lage.stand != null) add(bildschirmPunkt(lage))
    add(
        if (lage.sperreFehlt) SicherheitsPunkt(
            "Keine Bildschirmsperre gefunden",
            "Wer dieses Handy in die Hand bekommt, kann euren Kalender lesen. Antippen und eine einrichten.",
            achtung = true, weg = SicherheitsWeg.SPERRE,
        ) else SicherheitsPunkt(
            "Bildschirmsperre ist an",
            "Ist dieses Handy weg, kommt niemand so einfach an euren Kalender.",
            achtung = false,
        ),
    )
}

private fun aboPunkt(lage: SicherheitsLage): SicherheitsPunkt {
    val weg = SicherheitsWeg.ANDERE_KALENDER
    val aktiv = lage.abos?.filter { !it.abgelaufen() }
    return when {
        aktiv == null && lage.laedt -> SicherheitsPunkt("Abo-Links", "Wird geprüft …", achtung = false, weg = weg)
        aktiv == null -> SicherheitsPunkt("Abo-Links", "Ließ sich gerade nicht prüfen. Dafür braucht es Internet.", achtung = false, weg = weg)
        aktiv.isEmpty() -> SicherheitsPunkt("Kein Abo-Link von dir", "Über einen Link von dir kann niemand mitlesen.", achtung = false, weg = weg)
        else -> SicherheitsPunkt(
            if (aktiv.size == 1) "1 Abo-Link ist an" else "${aktiv.size} Abo-Links sind an",
            buildString {
                append(if (aktiv.size == 1) "Wer ihn hat, kann die Termine darin ohne App lesen." else "Wer einen davon hat, kann die Termine darin ohne App lesen.")
                val ohneEnde = aktiv.count { it.bis == null }
                if (ohneEnde > 0) append(if (aktiv.size == 1) " Er gilt ohne Ende." else " $ohneEnde davon ohne Ende.")
                // Links von früher: ihre Kopie liegt bis zum Umstellen noch lesbar beim Server
                if (aktiv.any { !it.umgestellt }) append(" Ein älterer Link wird noch umgestellt, bis dahin kann der Server diese Termine lesen.")
                append(" Hier abschalten.")
            },
            achtung = true, weg = weg,
        )
    }
}

private fun bildschirmPunkt(lage: SicherheitsLage): SicherheitsPunkt {
    val weg = SicherheitsWeg.FAMILIE
    val namen = lage.bildschirme
    return when {
        namen == null && lage.laedt -> SicherheitsPunkt("PC und Wandbildschirm", "Wird geprüft …", achtung = false, weg = weg)
        namen == null -> SicherheitsPunkt("PC und Wandbildschirm", "Ließ sich gerade nicht prüfen. Dafür braucht es Internet.", achtung = false, weg = weg)
        namen.isEmpty() -> SicherheitsPunkt("Kein PC oder Wandbildschirm", "Gerade ist kein Browser mit eurer Familie verbunden.", achtung = false, weg = weg)
        else -> SicherheitsPunkt(
            if (namen.size == 1) "1 Bildschirm ist verbunden" else "${namen.size} Bildschirme sind verbunden",
            namen.joinToString(", ") { it.ifBlank { "Bildschirm" } } + ". Verschlüsselt wie auf dem Handy, aber wer davor sitzt, sieht euren Kalender.",
            achtung = true, weg = weg,
        )
    }
}

/**
 * Stand für die Startseite der Einstellungen. Nur, was ohne Internet bekannt ist: [aboAktiv] kommt vom letzten Abgleich
 * (null = noch keiner), Bildschirme stehen erst auf der Seite selbst.
 */
internal fun sicherheitKurz(stand: Tresor.Stand?, stufe: Int, sperreFehlt: Boolean, spiegel: SpiegelZiel, aboAktiv: Boolean?): String {
    val erst = when {
        stand == null -> "Wie FamilienZeit eure Daten schützt"
        stand == Tresor.Stand.OFFEN -> "Eure Daten sind noch nicht verschlüsselt"
        stand == Tresor.Stand.WARTET -> "Verschlüsselt, Schlüssel kommt noch"
        stufe < 2 -> "Das meiste ist verschlüsselt, der Rest folgt"
        else -> "Eure Daten sind verschlüsselt"
    }
    val offen = buildList {
        if (aboAktiv == true && stand != null) add("Abo-Link an")
        when (spiegel) {
            SpiegelZiel.AUS -> {}
            SpiegelZiel.GOOGLE -> add("Google Kalender an")
            SpiegelZiel.HANDY, SpiegelZiel.ANDERER -> add("Anderer Kalender an")
        }
        if (sperreFehlt) add("Bildschirmsperre fehlt")
    }
    return if (offen.isEmpty()) erst else erst + "\n" + offen.joinToString(" · ")
}

/** Wohin [spiegel] gerade schreibt, neu geprüft beim Zurückkommen. */
@Composable
internal fun spiegelZielJetzt(spiegel: Spiegel): SpiegelZiel {
    fun pruefen() = if (spiegel.an) spiegel.ziele().firstOrNull { it.id == spiegel.kalenderId } else null
    var ziel by remember(spiegel.an, spiegel.kalenderId) { mutableStateOf(pruefen()) }
    LifecycleResumeEffect(spiegel.an, spiegel.kalenderId) {
        ziel = pruefen()
        onPauseOrDispose { }
    }
    return spiegelZiel(spiegel.an, ziel)
}

/** Einstellungen → Sicherheit und Datenschutz: was gerade gilt (je nach Einstellungen), darunter wie es funktioniert. */
@Composable
internal fun SicherheitBildschirm(
    konto: Konto,
    kalender: Kalender,
    spiegel: Spiegel,
    onZurueck: () -> Unit,
    onAndereKalender: () -> Unit,
    onFamilie: () -> Unit,
) {
    val context = LocalContext.current
    var abos by remember { mutableStateOf<List<Abo.Link>?>(null) }
    var bildschirmeDa by remember { mutableStateOf(false) }
    var laedt by remember { mutableStateOf(konto.hatFamilie) }
    LaunchedEffect(konto.familieId) {
        if (konto.familieId == null) return@LaunchedEffect
        try {
            abos = Abo.laden(konto, kalender.tresor).also { l -> kalender.aboAktiv = l.any { !it.abgelaufen() } }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // steht dann als „nicht geprüft“ da
        }
        try {
            konto.mitgliederLaden()
            bildschirmeDa = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        laedt = false
    }
    @Suppress("UNUSED_VARIABLE") val neuZeichnen = kalender.zustand // Stand ändert sich mit dem Abgleich
    SicherheitInhalt(
        SicherheitsLage(
            stand = konto.familieId?.let { kalender.tresor.stand(it) },
            stufe = konto.familieId?.let { kalender.tresor.stufe(it) } ?: 1,
            sperreFehlt = sperreFehlt(),
            spiegel = spiegelZielJetzt(spiegel),
            abos = abos,
            laedt = laedt,
            bildschirme = if (bildschirmeDa) konto.bildschirme.map { it.name } else null,
            gaestelinks = kalender.umfragen.liste.count { it.aussen },
        ),
        onZurueck = onZurueck,
        onWeg = { weg ->
            when (weg) {
                SicherheitsWeg.ANDERE_KALENDER -> onAndereKalender()
                SicherheitsWeg.FAMILIE -> onFamilie()
                SicherheitsWeg.SPERRE -> sperreEinrichten(context)
            }
        },
    )
}

/**
 * Was verschlüsselt und was lesbar ist, muss zu daten/Geheimfelder.kt und zur Datenschutzerklärung
 * (server/pb_hooks/datenschutz.js) passen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SicherheitInhalt(lage: SicherheitsLage, onZurueck: () -> Unit, onWeg: (SicherheitsWeg) -> Unit) {
    val context = LocalContext.current
    val verschluesselt = lage.stand == Tresor.Stand.BEREIT || lage.stand == Tresor.Stand.WARTET
    val alles = verschluesselt && lage.stufe >= 2
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(SICHERHEIT_TITEL, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onClick = onZurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück") } },
            )
        },
    ) { innen ->
        Column(Modifier.padding(innen).fillMaxSize().verticalScroll(rememberScrollState())) {
            KartenSpalten {
                Gruppe {
                    Text(
                        "Bei euch gerade",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp).semantics { heading() },
                    )
                    sicherheitsPunkte(lage).forEach { p -> LageZeile(p, onWeg) }
                    Text(
                        "Gilt für dich und dieses Handy. Haben andere in der Familie einen Abo-Link oder Google an, steht das nur bei ihnen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                ErklaerKarte(Symbole.Schluessel, "So funktioniert die Verschlüsselung", null) {
                    Punkt("Auf dem Handy: Hier werden eure Daten verschlüsselt, bevor sie losgehen, und hier wieder lesbar gemacht.")
                    Punkt("Auf dem Server: Er gleicht euren Kalender zwischen euren Geräten ab, hat aber keinen Schlüssel dafür.")
                    Punkt("Im Browser und an der Wand: genauso wie auf dem Handy. Erst der Browser, den ihr selbst verbunden habt, macht sie lesbar.")
                    Punkt("Andere Familien sehen nichts von euch.")
                    Punkt("Zum Nachprüfen: Der Programmcode von App und Server ist auf GitHub öffentlich einsehbar.")
                }
                // Fristen und Löschen: server/pb_hooks/familie.pb.js (Aufräumen in der Nacht), Sicherung: server/aussensicherung
                ErklaerKarte(Symbole.Wolke, "Wo eure Daten liegen", null) {
                    Punkt("Auf euren Handys: eine Kopie, damit der Kalender auch ohne Internet geht.")
                    Punkt("Auf unserem eigenen Server in Frankfurt: damit alle in der Familie dasselbe sehen.")
                    Punkt("In Sicherungen, falls der Server ausfällt: 7 Tage auf dem Server, dazu 30 Tage eine zusätzlich verschlüsselte Kopie bei GitHub.")
                    Punkt("Keine Werbung, kein Tracking, keine Liste mit IP-Adressen.")
                }
                ErklaerKarte(Symbole.Loeschen, "Wie lange und was beim Löschen passiert", null) {
                    Punkt("Termine und Personen bleiben, bis ihr sie löscht. Gelöschte Termine liegen 30 Tage im Papierkorb.")
                    Punkt("Von selbst weg: Abgehaktes auf der Einkaufsliste nach 30 Tagen, Zettel an der Pinnwand nach höchstens zwei Wochen, Essensplan und Haken an Aufgaben nach gut einem Jahr.")
                    Punkt("Löschst du dein Konto, bleibt in der Familie, was du eingetragen hast. Hast du die Familie gegründet, wird sie mit allen Terminen gelöscht.")
                    Punkt("Gelöschtes verschwindet spätestens nach etwa 30 Tagen auch aus den Sicherungen.")
                }
                ErklaerKarte(
                    Symbole.Schloss,
                    if (verschluesselt) "Kann der Server nicht lesen" else "Kann der Server dann nicht mehr lesen",
                    "Verschlüsselt. Den Schlüssel haben nur eure Geräte.",
                ) {
                    Punkt("Termine: Titel, Zeit, Ort und Notiz")
                    Punkt("Was auf der Einkaufsliste, bei Aufgaben, im Essensplan, in den Infos, bei Fristen und an der Pinnwand steht")
                    Punkt("Personen: Name im Kalender, Geburtstag und Foto")
                    Punkt("Abstimmungen: Frage, Antworten, Namen und Nachrichten, auch von Gästen")
                    if (alles) SpaeterVerschluesselt()
                }
                if (!alles) {
                    ErklaerKarte(
                        Symbole.Schloss,
                        "Folgt etwas später",
                        "Startet von selbst, etwa zwei Tage nachdem alle in der Familie die neueste FamilienZeit haben.",
                    ) { SpaeterVerschluesselt() }
                }
                ErklaerKarte(Symbole.Info, "Kann der Server lesen", "Damit Einladungen und Abgleich funktionieren.") {
                    Punkt("Familienname, eure Kontonamen, wer dazugehört, wer beitreten möchte und wer gesperrt ist")
                    Punkt("Bundesland, Farben und wie lange ihr alte Termine behaltet")
                    Punkt("Namen eurer Geräte und wann sie zuletzt da waren")
                    Punkt("Wer einen Termin sehen darf, wenn ihr das einschränkt")
                    Punkt("Sterne, was erledigt ist und welches Kind etwas abgehakt hat, aber nicht, was es war")
                    Punkt("Dass es zu einem Termin eine Abstimmung gibt, wie viele geantwortet haben und wer von euch, aber nicht, was")
                    Punkt("Wann zuletzt etwas geändert wurde, aber nicht, was")
                }
                ErklaerKarte(Symbole.Link, "Ist ein Abo-Link weniger sicher?", null) {
                    Punkt("Ja, ein Stück: Wer den Link hat, kann diese Termine lesen. Gib ihn nur Menschen, denen du vertraust.")
                    Punkt("Auf dem Server liegen die Termine auch dafür verschlüsselt. Der Schlüssel steckt im Link, der Server speichert ihn nicht.")
                    Punkt("Holt ein Kalender die Termine ab, schließt der Server sie dafür kurz auf und vergisst sie gleich wieder.")
                    Punkt("Einkaufsliste, Aufgaben, Essensplan, Infos und Pinnwand sind nie dabei, eingeschränkte Termine auch nicht.")
                    Punkt("Jeder Link lässt sich befristen und einzeln abschalten.")
                }
                ErklaerKarte(Symbole.Aufgaben, "Links für Gäste", null) {
                    Punkt("Unter „Wer kommt?“ und bei Abstimmungen könnt ihr einen Link verschicken. Gäste antworten im Browser, ohne App und ohne in eure Familie zu kommen.")
                    Punkt("Sie sehen nur diesen einen Termin oder diese Abstimmung, sonst nichts von euch.")
                    Punkt("Der Schlüssel steckt im Link und kommt nie zum Server. Deshalb sieht auch die Vorschau im Chat nur „Wer kommt?“.")
                    Punkt("Der Link gilt, solange ihr wollt, höchstens bis einige Wochen nach dem Termin. Dann löscht der Server alles dazu.")
                    Punkt("Entfernt oder sperrt ihr jemanden, kennt die Person einen Link weiter, den sie schon hatte. Schaltet ihn dann ab.")
                }
                ErklaerKarte(Symbole.AugeZu, "Anonyme Abstimmungen", null) {
                    Punkt("Deine Stimme wird ohne Namen und ohne Konto gespeichert. Niemand in der Familie sieht, von wem sie ist, auch nicht, wer gefragt hat.")
                    Punkt("Damit niemand doppelt abstimmt, merkt sich der Server, wer von euch schon abgestimmt hat. Was gewählt wurde, kann er nicht lesen.")
                    Punkt("Das Ergebnis erscheint erst ab 3 Stimmen. Bei wenigen Stimmen, oder wenn alle dasselbe wählen, lässt es sich trotzdem erraten.")
                    Punkt("Gäste mit dem Link geben keinen Namen an. Mit mehreren Geräten könnten sie mehrmals abstimmen.")
                    Punkt("Eine Grenze bleibt: Wer den Server betreibt und zugleich in eurer Familie ist, könnte im Moment des Abstimmens technisch mitlesen.")
                }
                ErklaerKarte(Symbole.Familie, "Wer hineinkommt", null) {
                    Punkt("Nur mit Einladung. Sie gilt einmal und höchstens 48 Stunden.")
                    Punkt("Kommt jemand neu dazu, sagt euch die App Bescheid. Kennt ihr den Namen nicht, sperrt oder entfernt ihn unter Familie.")
                    Punkt("Eine Einladung allein reicht nicht: Wer die Familie gegründet hat, muss jeden Beitritt bestätigen. Vorher ist nichts zu sehen. Abschalten geht unter Familie.")
                    Punkt("Wer die Familie gegründet hat, kann jemanden sperren und später wieder entsperren.")
                    Punkt("Geht jemand, bekommt eure Familie von selbst einen neuen Schlüssel.")
                    Punkt("Handy verloren? Melde es unter „Konto und Geräte“ ab.")
                }
                ErklaerKarte(Symbole.Info, "Was niemand versprechen kann", null) {
                    Punkt("Wer ein entsperrtes Handy von euch in der Hand hat, sieht den Kalender.")
                    Punkt("Ganz unangreifbar ist kein Server. Wer an die gespeicherten Daten kommt, findet aber nur Verschlüsseltes und das, was der Server lesen kann.")
                }
            }
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${BuildConfig.SERVER.trimEnd('/')}/datenschutz")))
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).heightIn(min = 48.dp),
            ) { KnopfText("Datenschutzerklärung öffnen") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LageZeile(p: SicherheitsPunkt, onWeg: (SicherheitsWeg) -> Unit) {
    val haptik = rememberHaptik()
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(p.titel) },
        supportingContent = { Text(p.text) },
        leadingContent = { Kachel(if (p.achtung) Symbole.Warnung else Symbole.Haken, warnung = p.achtung) },
        trailingContent = p.weg?.let { { Icon(Symbole.Weiter, contentDescription = null) } },
        modifier = p.weg?.let { w -> Modifier.clickable(role = Role.Button) { haptik.tippen(); onWeg(w) } }
            ?: Modifier.semantics(mergeDescendants = true) {},
    )
}

/** Was erst mit Stufe 2 verschlüsselt ist (BUENDEL2 in daten/Geheimfelder.kt). */
@Composable
private fun SpaeterVerschluesselt() {
    Punkt("Welche Personen zu einem Termin oder einer Aufgabe gehören, wer bringt und wer abholt")
    Punkt("Wann etwas fällig, geplant oder erledigt ist und bis wann ein Zettel hängt")
    Punkt("Wer etwas eingetragen oder geändert hat")
}

@Composable
private fun ErklaerKarte(symbol: ImageVector, titel: String, text: String?, inhalt: @Composable ColumnScope.() -> Unit) {
    Gruppe {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
            Kachel(symbol)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        inhalt()
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun Punkt(text: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
