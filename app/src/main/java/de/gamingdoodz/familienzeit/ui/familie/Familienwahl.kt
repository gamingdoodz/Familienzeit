package de.gamingdoodz.familienzeit.ui.familie

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.konto.Familien
import de.gamingdoodz.familienzeit.konto.Rolle
import de.gamingdoodz.familienzeit.ui.konto.Bild
import de.gamingdoodz.familienzeit.ui.konto.FamilienBild
import de.gamingdoodz.familienzeit.ui.konto.KontoSymbole
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import de.gamingdoodz.familienzeit.ui.theme.rememberHaptik
import kotlinx.coroutines.delay

/**
 * Wechsel zwischen mehreren Familien auf einem Handy. Vor dem Neustart zeigt die App kurz einen ruhigen
 * Übergang mit dem Namen der Familie ([WechselSchleier]), damit der Neustart nicht wie ein Absturz wirkt.
 */
object Wechsel {
    /** Name der Familie, zu der gerade gewechselt wird (null = kein Wechsel). */
    var ziel by mutableStateOf<String?>(null)
        private set
    private var platz = 0
    private var termin: String? = null

    /** Zur Familie auf [nr] wechseln, danach auf Wunsch gleich einen Termin dort öffnen. */
    fun starten(familien: Familien, nr: Int, terminId: String? = null) {
        if (nr == familien.aktiv || ziel != null) return
        platz = nr
        termin = terminId
        ziel = familien.konto(nr).familienName.ifBlank { "Familie" }
    }

    internal fun ausfuehren(familien: Familien, activity: android.app.Activity?) {
        val extras = termin?.let { android.content.Intent().putExtra(de.gamingdoodz.familienzeit.MainActivity.TERMIN, it) }
        familien.wechseln(platz, extras = extras, activity = activity)
    }
}

/** Ganzer Bildschirm in ruhiger Farbe mit dem Namen der neuen Familie, danach startet die App neu. */
@Composable
fun WechselSchleier(familien: Familien) {
    val ziel = Wechsel.ziel
    val context = androidx.compose.ui.platform.LocalContext.current
    AnimatedVisibility(ziel != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .semantics { contentDescription = "Wechsle zu ${ziel.orEmpty()}" },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(ziel != null, enter = scaleIn(initialScale = 0.85f) + fadeIn()) {
                    FamilienBild()
                }
                Text(
                    ziel.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
    LaunchedEffect(ziel) {
        if (ziel == null) return@LaunchedEffect
        delay(450)
        Wechsel.ausfuehren(familien, context as? android.app.Activity)
    }
}

/** Zeile einer Familie: Bild mit Anfangsbuchstabe, Name, Rolle, Haken bei der angezeigten. */
@Composable
fun FamilienZeile(eintrag: Familien.Eintrag, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptik = rememberHaptik()
    val farben = MaterialTheme.colorScheme
    Surface(
        onClick = { haptik.tippen(); onClick() },
        color = if (eintrag.aktiv) farben.primaryContainer else farben.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (eintrag.aktiv) Modifier else Modifier.border(1.dp, farben.outlineVariant, MaterialTheme.shapes.large))
            .semantics(mergeDescendants = true) {
                contentDescription = eintrag.name + if (eintrag.aktiv) ", wird gerade angezeigt" else ", antippen zum Wechseln"
            },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Bild(eintrag.name.removePrefix("Familie ").ifBlank { eintrag.name }, "familie-${eintrag.platz}", 44.dp)
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(eintrag.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        eintrag.aktiv -> "Wird gerade angezeigt"
                        eintrag.rolle == Rolle.KIND -> "Als Kind · antippen zum Wechseln"
                        else -> "Antippen zum Wechseln"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (eintrag.aktiv) farben.onPrimaryContainer.copy(alpha = 0.8f) else farben.onSurfaceVariant,
                )
            }
            if (eintrag.aktiv) {
                Box(Modifier.size(32.dp).background(farben.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(KontoSymbole.Haken, contentDescription = null, tint = farben.onPrimary, modifier = Modifier.size(20.dp))
                }
            } else {
                Icon(KontoSymbole.Weiter, contentDescription = null, tint = farben.onSurfaceVariant)
            }
        }
    }
}

/** Karte „Weitere Familie“, z. B. die Familie von Freunden. */
@Composable
fun WeitereFamilieKarte(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val farben = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = farben.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, farben.outlineVariant, MaterialTheme.shapes.large)
            .semantics { this.role = Role.Button },
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(farben.tertiaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Symbole.PlusRund, contentDescription = null, tint = farben.onTertiaryContainer) }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Weitere Familie", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Zum Beispiel die Familie von Freunden. Du wechselst dann einfach zwischen euren Kalendern.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant,
                )
            }
        }
    }
}

/** Blatt zum Wechseln (oben im Kalender auf den Familiennamen tippen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilienBlatt(familien: Familien, onWeitere: () -> Unit, onSchliessen: () -> Unit) {
    val zustand = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onSchliessen, sheetState = zustand) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Deine Familien", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 6.dp))
            for (e in familien.liste()) {
                FamilienZeile(e, onClick = {
                    if (e.aktiv) onSchliessen() else Wechsel.starten(familien, e.platz)
                })
            }
            if (familien.weitereMoeglich) WeitereFamilieKarte(onClick = { onSchliessen(); onWeitere() })
        }
    }
}

/** Schalter: Termine der anderen Familien im Kalender mit zeigen (eigene Farbe, nur ansehen). */
@Composable
fun ZusammenSchalter(an: Boolean, onAendern: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptik = rememberHaptik()
    val farben = MaterialTheme.colorScheme
    Surface(
        onClick = { haptik.schalterMit(onAendern)(!an) },
        color = farben.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .border(1.dp, farben.outlineVariant, MaterialTheme.shapes.large)
            .semantics(mergeDescendants = true) { this.role = Role.Switch },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Alle zusammen im Kalender", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Termine der anderen Familien in eigener Farbe mit anzeigen. Ändern geht nur in ihrer Familie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(12.dp))
            androidx.compose.material3.Switch(checked = an, onCheckedChange = haptik.schalterMit(onAendern))
        }
    }
}
