package de.gamingdoodz.familienzeit.ui.heute

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import de.gamingdoodz.familienzeit.daten.Kalender
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.Konto
import de.gamingdoodz.familienzeit.ui.gestalten.Kachel
import de.gamingdoodz.familienzeit.ui.gestalten.widgetAnlegen
import de.gamingdoodz.familienzeit.ui.hilfe.Lage
import de.gamingdoodz.familienzeit.widget.HeuteSeiteWidget
import de.gamingdoodz.familienzeit.widget.Widgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** [HeuteBildschirm] mit dem echten Kalender dieses Handys. */
@Composable
fun HeuteSeite(
    einstellungen: Einstellungen,
    kalender: Kalender,
    konto: Konto,
    lage: Lage,
    onZurueck: (() -> Unit)?,
    mitPin: (() -> Unit) -> Unit,
    onKachel: (Kachel) -> Unit,
    onMonat: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var jetzt by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            jetzt = LocalDateTime.now()
        }
    }
    val schreiben: (suspend () -> Unit) -> Unit = { tun ->
        scope.launch {
            try {
                tun()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Das hat nicht geklappt.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val gestaltung = einstellungen.gestaltung
    HeuteBildschirm(
        d = HeuteDaten(
            kalender.daten, kalender.einkauf, kalender.aufgaben, kalender.haken, kalender.essen, kalender.infos, kalender.umfragen.liste, kalender.zettel,
            ich = kalender.eigenePerson(), jetzt = jetzt,
        ),
        gespeichert = einstellungen.startseite,
        lage = lage,
        versteckt = gestaltung.versteckt,
        ziele = HeuteZiele(
            onKachel = onKachel,
            onMonat = onMonat,
            onTermin = { t, tag -> kalender.oeffnen = t.id to tag },
            onEinkauf = if (konto.darfAbhaken) ({ id, an -> schreiben { kalender.einkaufAbhaken(id, an) } }) else null,
            onAufgabe = { p, an -> schreiben { kalender.aufgabeAbhaken(p, an) } },
        ),
        onAendern = einstellungen::setzeStartseite,
        onZurueck = onZurueck,
        mitPin = mitPin,
        istStart = gestaltung.start(lage) == Kachel.HEUTE,
        onStart = { an ->
            if (an) {
                val (neu, weg) = gestaltung.beginnenMit(Kachel.HEUTE)
                einstellungen.setzeGestaltung(neu)
                weg
            } else {
                einstellungen.setzeGestaltung(gestaltung.heraus(Kachel.HEUTE))
                null
            }
        },
        offline = de.gamingdoodz.familienzeit.ui.kalender.offlineText(kalender),
        onWidget = if (lage.widget) ({ widgetAnlegen(context, Widgets.ALLE.first { it.klasse == HeuteSeiteWidget::class.java }) }) else null,
    )
}
