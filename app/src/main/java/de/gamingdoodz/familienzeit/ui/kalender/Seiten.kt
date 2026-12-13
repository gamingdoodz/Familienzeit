package de.gamingdoodz.familienzeit.ui.kalender

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.gamingdoodz.familienzeit.ui.symbole.Symbole
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

// Vorläufige Ansichten. Termine und Details kommen im Chat "Kalenderansichten".

private val PlatzFuerKnopf = 112.dp
private val tagLang = DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Zeitraum.DEUTSCH)

@Composable
private fun DatumsKreis(tag: Int, istHeute: Boolean, gedimmt: Boolean = false, groesse: Int = 44) {
    val farben = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(groesse.dp)
            .background(if (istHeute) farben.primary else Color.Transparent, CircleShape),
    ) {
        Text(
            text = tag.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = when {
                istHeute -> farben.onPrimary
                gedimmt -> farben.onSurfaceVariant.copy(alpha = 0.5f)
                else -> farben.onSurface
            },
        )
    }
}

@Composable
private fun LeerHinweis(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun TagSeite(tag: LocalDate, heute: LocalDate) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(tagLang.format(tag), style = MaterialTheme.typography.titleLarge)
        if (tag == heute) {
            Text("Heute", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(24.dp))
        LeerHinweis("Keine Termine an diesem Tag.")
    }
}

@Composable
fun WochenSeite(montag: LocalDate, heute: LocalDate) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = PlatzFuerKnopf),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items((0L..6L).map { montag.plusDays(it) }, key = { it.toEpochDay() }) { tag ->
            TagKarte(tag = tag, istHeute = tag == heute)
        }
    }
}

@Composable
private fun TagKarte(tag: LocalDate, istHeute: Boolean) {
    val farben = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (istHeute) farben.primaryContainer else farben.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = tag.dayOfWeek.getDisplayName(TextStyle.SHORT, Zeitraum.DEUTSCH).removeSuffix("."),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (istHeute) farben.primary else farben.onSurfaceVariant,
                )
                DatumsKreis(tag.dayOfMonth, istHeute)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                if (istHeute) {
                    Text("Heute", style = MaterialTheme.typography.labelLarge, color = farben.primary)
                }
                LeerHinweis("Keine Termine")
            }
        }
    }
}

@Composable
fun MonatsSeite(monat: YearMonth, heute: LocalDate) {
    val erster = monat.atDay(1)
    val start = Zeitraum.montag(erster)
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        repeat(6) { woche ->
            Row(Modifier.fillMaxWidth().height(56.dp)) {
                repeat(7) { spalte ->
                    val tag = start.plusDays((woche * 7 + spalte).toLong())
                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                        DatumsKreis(
                            tag = tag.dayOfMonth,
                            istHeute = tag == heute,
                            gedimmt = tag.month != monat.month,
                            groesse = 40,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ListenSeite() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Symbole.Liste,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("Noch keine Termine", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        LeerHinweis("Tippe auf „Neuer Termin“, um loszulegen.", Modifier)
    }
}
