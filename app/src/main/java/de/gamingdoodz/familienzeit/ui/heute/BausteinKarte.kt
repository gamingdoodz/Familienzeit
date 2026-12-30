package de.gamingdoodz.familienzeit.ui.heute

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.daten.Woche
import de.gamingdoodz.familienzeit.ui.kalender.farbenVon
import de.gamingdoodz.familienzeit.ui.kalender.terminBeschreibung
import de.gamingdoodz.familienzeit.ui.personen.bildLaden
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.AbhakKreis
import de.gamingdoodz.familienzeit.ui.theme.BegrenzteSchrift
import de.gamingdoodz.familienzeit.ui.theme.KnopfText
import de.gamingdoodz.familienzeit.ui.theme.kartenFarbe
import de.gamingdoodz.familienzeit.ui.theme.terminFarben
import de.gamingdoodz.familienzeit.ui.theme.weicherSchatten
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ein Baustein mit echten Daten. [ziele] null = nichts antippbar (Vorschau und beim Bearbeiten). */
@Composable
internal fun BausteinKarte(
    b: Baustein,
    d: HeuteDaten,
    ziele: HeuteZiele?,
    abgehakt: Set<String>,
    onAbhaken: (Zeile) -> Unit,
    halb: Boolean,
    modifier: Modifier = Modifier,
    /** Leere bleiben mit einem Hinweis stehen. */
    bearbeiten: Boolean = false,
) {
    val schema = MaterialTheme.colorScheme
    val typo = MaterialTheme.typography
    if (b.art == Bausteinart.UEBERSCHRIFT) {
        Text(
            b.text.ifBlank { "Überschrift" },
            style = when (b.groesse) { Groesse.KLEIN -> typo.titleMedium; Groesse.MITTEL -> typo.titleLarge; Groesse.GROSS -> typo.headlineMedium },
            fontWeight = FontWeight.Bold,
            color = schema.primary,
            modifier = modifier.padding(horizontal = if (bearbeiten) 14.dp else 4.dp, vertical = if (bearbeiten) 14.dp else 4.dp).semantics { heading() },
        )
        return
    }
    val form = MaterialTheme.shapes.extraLarge
    val auf: (() -> Unit)? = when {
        ziele == null -> null
        b.art == Bausteinart.MONAT -> ziele.onMonat
        b.art.kachel != null -> ({ ziele.onKachel(b.art.kachel) })
        else -> null
    }
    val karte = modifier.weicherSchatten(form, 4.dp).clip(form).background(kartenFarbe())
        .then(if (auf != null) Modifier.clickable(role = Role.Button, onClickLabel = "${b.art.kachel?.titel} öffnen", onClick = auf) else Modifier)
    if (b.art == Bausteinart.BILD) {
        Bild(b, karte)
        return
    }
    Column(karte.padding(horizontal = if (halb) 12.dp else 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (b.art == Bausteinart.TEXT) {
            Text(
                b.text.ifBlank { "Tippe auf „Ändern“ und schreib etwas hinein." },
                style = when (b.groesse) { Groesse.KLEIN -> typo.bodyLarge; Groesse.MITTEL -> typo.titleLarge; Groesse.GROSS -> typo.headlineMedium },
                color = if (b.text.isBlank()) schema.onSurfaceVariant else schema.onSurface,
            )
            return@Column
        }
        if (b.art == Bausteinart.KNOEPFE) {
            Knoepfe(b, ziele, halb)
            return@Column
        }
        val inhalt = remember(b, d) { d.inhalt(b) }
        val titel = when (b.art) {
            Bausteinart.MONAT -> MONATSNAME.format(d.heute)
            else -> b.art.titel
        }
        KartenKopf(b, titel, inhalt?.kopf.orEmpty(), halb)
        when {
            b.art == Bausteinart.MONAT -> MonatKlein(d)
            inhalt == null -> Text(
                if (bearbeiten) "Gerade leer. Solange fehlt dieser Baustein auf der Seite." else "Gerade ist hier nichts.",
                style = typo.bodyMedium, color = schema.onSurfaceVariant,
            )
            else -> {
                var gruppe = ""
                inhalt.zeilen.forEach { z ->
                    if (z.gruppe != gruppe) {
                        gruppe = z.gruppe
                        Text(gruppe, style = typo.labelLarge, color = schema.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                    when {
                        z.haken != null -> HakenZeile(z, z.haken in abgehakt, halb, ziele, onAbhaken)
                        b.art == Bausteinart.TERMINE -> TerminZeile(z, d, ziele)
                        else -> EinfacheZeile(z, d, gross = b.groesse == Groesse.KLEIN && !halb, ziele)
                    }
                }
                if (inhalt.mehr > 0) Text("und ${inhalt.mehr} mehr", style = typo.bodyMedium, color = schema.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun KartenKopf(b: Baustein, titel: String, rechts: String, halb: Boolean) {
    val schema = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(b.art.symbol, contentDescription = null, tint = schema.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        BegrenzteSchrift(1.5f) {
            KnopfText(
                titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = schema.primary, textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (rechts.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Text(rechts, style = if (halb) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Termin in den Farben der Person: „16:00 Turnen · Lena“. */
@Composable
private fun TerminZeile(z: Zeile, d: HeuteDaten, ziele: HeuteZiele?) {
    val t = z.termin ?: return
    val personen = d.daten.personenVon(t)
    val farben = terminFarben(farbenVon(t, personen).first())
    val form = MaterialTheme.shapes.medium
    val tag = z.tag ?: d.heute
    Text(
        buildAnnotatedString {
            if (z.vorn.isNotEmpty()) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(z.vorn); append("  ") }
            append(z.titel)
            if (personen.isNotEmpty()) withStyle(SpanStyle(color = farben.leise)) { append(" · " + personen.joinToString(", ") { it.name }) }
        },
        style = MaterialTheme.typography.bodyLarge.copy(hyphens = Hyphens.Auto),
        color = farben.text,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(form)
            .background(farben.flaeche)
            .then(if (ziele != null) Modifier.clickable(role = Role.Button) { ziele.onTermin(t, tag) } else Modifier)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics { contentDescription = terminBeschreibung(t, tag, personen, false) },
    )
}

@Composable
private fun HakenZeile(z: Zeile, erledigt: Boolean, halb: Boolean, ziele: HeuteZiele?, onAbhaken: (Zeile) -> Unit) {
    val schema = MaterialTheme.colorScheme
    val darf = ziele != null && (z.pflicht != null || ziele.onEinkauf != null)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (darf) Modifier.toggleable(erledigt, role = Role.Checkbox) { onAbhaken(z) } else Modifier)
            .heightIn(min = 40.dp),
    ) {
        AbhakKreis(erledigt, 24.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                z.titel,
                style = MaterialTheme.typography.bodyLarge.copy(hyphens = Hyphens.Auto),
                textDecoration = if (erledigt) TextDecoration.LineThrough else null,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (halb && z.rechts.isNotBlank()) Text(z.rechts, style = MaterialTheme.typography.bodySmall, color = schema.onSurfaceVariant)
        }
        if (!halb && z.rechts.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(z.rechts, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant)
        }
    }
}

@Composable
private fun EinfacheZeile(z: Zeile, d: HeuteDaten, gross: Boolean, ziele: HeuteZiele?) {
    val schema = MaterialTheme.colorScheme
    val punkt = z.termin?.let { farbenVon(it, d.daten.personenVon(it)).first() }
    val oeffnen = z.termin?.takeIf { ziele != null && it.geburtstagVon == null }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (oeffnen != null) Modifier.clickable(role = Role.Button) { ziele!!.onTermin(oeffnen, z.tag ?: d.heute) } else Modifier),
    ) {
        if (punkt != null) {
            Box(Modifier.size(12.dp).background(punkt, CircleShape))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                z.titel,
                style = (if (gross) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold, hyphens = Hyphens.Auto),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (z.unten.isNotBlank()) Text(z.unten, style = MaterialTheme.typography.bodyMedium, color = schema.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Knoepfe(b: Baustein, ziele: HeuteZiele?, halb: Boolean) {
    val schema = MaterialTheme.colorScheme
    if (b.kacheln.isEmpty()) {
        Text("Tippe auf „Ändern“ und such dir Funktionen aus.", style = MaterialTheme.typography.bodyLarge, color = schema.onSurfaceVariant)
        return
    }
    val spalten = if (halb) 2 else 4
    b.kacheln.chunked(spalten).forEach { reihe ->
        Row(Modifier.fillMaxWidth()) {
            reihe.forEach { k ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .then(if (ziele != null) Modifier.clickable(role = Role.Button) { ziele.onKachel(k) } else Modifier)
                        .semantics(mergeDescendants = true) { contentDescription = k.titel }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(48.dp).background(schema.secondaryContainer, CircleShape)) {
                        Icon(k.symbol, contentDescription = null, tint = schema.onSecondaryContainer, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    BegrenzteSchrift(1.2f) { KnopfText(k.kurz, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.clearAndSetSemantics {}) }
                }
            }
            // Eine einzelne Reihe steht mittig, eine zweite unter der ersten
            if (b.kacheln.size > spalten) repeat(spalten - reihe.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Der Monat im Kleinen: heute im Kreis, ein Punkt an Tagen mit Terminen. */
@Composable
private fun MonatKlein(d: HeuteDaten) {
    val schema = MaterialTheme.colorScheme
    val heute = d.heute
    val belegt = remember(d.daten, heute) {
        val erster = heute.withDayOfMonth(1)
        (0 until heute.lengthOfMonth()).map { erster.plusDays(it.toLong()) }.filter { d.daten.am(it).isNotEmpty() }.toSet()
    }
    val erster = heute.withDayOfMonth(1)
    val leer = (erster.dayOfWeek.value - Woche.start.value + 7) % 7
    val tage = List<LocalDate?>(leer) { null } + (0 until heute.lengthOfMonth()).map { erster.plusDays(it.toLong()) }
    BegrenzteSchrift(1.1f) {
        Column(Modifier.clearAndSetSemantics { contentDescription = "Monat, ${belegt.size} Tage mit Terminen" }) {
            tage.chunked(7).forEach { woche ->
                Row(Modifier.fillMaxWidth()) {
                    woche.forEach { tag ->
                        Column(Modifier.weight(1f).heightIn(min = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (tag != null) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp).background(if (tag == heute) schema.primary else kartenFarbe(), CircleShape)) {
                                    Text("${tag.dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = if (tag == heute) schema.onPrimary else schema.onSurface, maxLines = 1, softWrap = false)
                                }
                                if (tag in belegt) Box(Modifier.padding(top = 2.dp).size(5.dp).background(schema.primary, CircleShape))
                            }
                        }
                    }
                    repeat(7 - woche.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Bild(b: Baustein, modifier: Modifier) {
    val context = LocalContext.current
    val bild by produceState(Startbilder.imSpeicher(b.text), b.text) {
        if (value == null) value = withContext(Dispatchers.IO) { Startbilder.laden(context, b.text) }
    }
    val hoehe = when (b.groesse) { Groesse.KLEIN -> 120.dp; Groesse.MITTEL -> 190.dp; Groesse.GROSS -> 300.dp }
    Box(modifier.heightIn(min = hoehe), contentAlignment = Alignment.Center) {
        val x = bild
        if (x != null) {
            Image(x, contentDescription = "Dein Bild", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(hoehe))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                Icon(Symbole.Galerie, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                Text("Dein Foto", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Fotos der Startseite. Sie bleiben im eigenen Ordner der App und gehen nie an die Familie oder den Server. */
internal object Startbilder {
    private var letztes: Pair<String, ImageBitmap>? = null

    private fun ordner(context: Context) = File(context.filesDir, "startseite").apply { mkdirs() }

    fun imSpeicher(name: String): ImageBitmap? = letztes?.takeIf { it.first == name }?.second

    fun laden(context: Context, name: String): ImageBitmap? {
        if (name.isBlank()) return null
        return runCatching { BitmapFactory.decodeFile(File(ordner(context), name).path)?.asImageBitmap() }.getOrNull()?.also { letztes = name to it }
    }

    /** Kleiner Abzug des gewählten Fotos, null = ließ sich nicht öffnen. */
    fun speichern(context: Context, uri: Uri): String? = runCatching {
        val bild = bildLaden(context, uri, 1200) ?: return null
        val name = "bild_${System.currentTimeMillis()}.jpg"
        File(ordner(context), name).outputStream().use { bild.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        name
    }.getOrNull()

    /** Löscht Fotos, die auf der Seite nicht mehr vorkommen. */
    fun aufraeumen(context: Context, seite: Startseite) {
        val noch = seite.bausteine.filter { it.art == Bausteinart.BILD }.map { it.text }.toSet()
        runCatching { ordner(context).listFiles()?.filter { it.name !in noch }?.forEach { it.delete() } }
    }
}

private val MONATSNAME = DateTimeFormatter.ofPattern("MMMM", Locale.GERMANY)
