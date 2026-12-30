package de.gamingdoodz.familienzeit

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.daten.Ics
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.konto.BildschirmCode
import de.gamingdoodz.familienzeit.konto.EinladungsCode
import de.gamingdoodz.familienzeit.ui.daten.Uebergabe
import de.gamingdoodz.familienzeit.ui.gruss.Anlass
import de.gamingdoodz.familienzeit.ui.gruss.Grusskarte
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import de.gamingdoodz.familienzeit.aktualisierung.NeueVersion
import de.gamingdoodz.familienzeit.aktualisierung.NeueVersionHinweis
import de.gamingdoodz.familienzeit.ui.kalender.WerKommt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    /** Neuere Version, an die gerade erinnert wird (als APK oder im Play Store). */
    private var neueVersion by androidx.compose.runtime.mutableStateOf<NeueVersion.Hinweis?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Erinnerung oder Hinweis aus einer anderen Familie auf diesem Handy: erst dorthin wechseln
        if (savedInstanceState == null && andereFamilie(intent)) return
        intent?.getStringExtra(HINWEIS)?.let { (application as FamilienZeit).konto.hinweis = it }
        val einstellungen = (application as FamilienZeit).einstellungen
        val konto = (application as FamilienZeit).konto
        // Gerätekonto still anlegen bzw. anmelden und Familie auffrischen (ohne Netz passiert nichts).
        lifecycleScope.launch { konto.start() }
        if (savedInstanceState == null) {
            einladungAus(intent)
            terminAus(intent)
            dateiAus(intent)
            grussAus(intent)
        }
        // Um Mitternacht das Design wechseln, auch wenn die App offen bleibt (Bildschirm an der Wand)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(60_000)
                    einstellungen.jahreszeitPruefen()
                }
            }
        }
        // Beim Öffnen und solange die App offen ist auf eine neuere Version hinweisen
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    NeueVersion.pruefen(this@MainActivity)?.let { neueVersion = it }
                    delay(NeueVersion.ABSTAND_MS)
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            val dunkel = when (einstellungen.darstellung) {
                Darstellung.SYSTEM -> isSystemInDarkTheme()
                Darstellung.HELL -> false
                Darstellung.DUNKEL -> true
            }
            // Statusleiste passend zur gewählten Darstellung (helle oder dunkle Symbole).
            DisposableEffect(dunkel) {
                val stil = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dunkel }
                enableEdgeToEdge(statusBarStyle = stil, navigationBarStyle = stil)
                onDispose { }
            }
            FamilienZeitTheme(dunkel = dunkel, design = einstellungen.design, hintergrundFarben = einstellungen.hintergrundFarben, mehrKontrast = einstellungen.mehrKontrast, schrift = einstellungen.schrift.faktor) {
                // Ohne Dehn-Effekt am Listenende: auf Samsung (und manch anderem Gerät) hört er teils nicht auf,
                // dann hält Compose die Liste für „in Bewegung“ und schluckt jeden Tipp auf Knöpfe darin.
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.foundation.LocalOverscrollFactory provides null,
                ) {
                    // Android und der Workflow „Tempo“ erfahren so, ab wann der Kalender wirklich da ist
                    androidx.activity.compose.ReportDrawnWhen { (application as FamilienZeit).kalender.geladen }
                    FamilienZeitApp(einstellungen, konto, (application as FamilienZeit).kalender)
                    neueVersion?.let { hinweis ->
                        NeueVersionHinweis(
                            hinweis.quelle,
                            onOeffnen = { NeueVersion.oeffnen(this@MainActivity, hinweis.quelle) },
                            onFertig = {
                                NeueVersion.gezeigt(this@MainActivity, hinweis)
                                neueVersion = null
                            },
                        )
                    }
                }
            }
        }
    }

    // Sichtbar: abgleichen und solange offen regelmäßig nachsehen
    override fun onStart() {
        super.onStart()
        (application as FamilienZeit).kalender.vordergrund()
        (application as FamilienZeit).einstellungen.jahreszeitPruefen()
        (application as FamilienZeit).tempo.pruefen()
        (application as FamilienZeit).benachrichtigungen.gesehen()
        // Weitere Familien: in der gemeinsamen Ansicht wie die eigene abgleichen, sonst höchstens alle 30 Minuten
        // still auffrischen (für Erinnerungen)
        val zusammen = (application as FamilienZeit).einstellungen.familienZusammen
        for (k in (application as FamilienZeit).weitere) {
            if (zusammen) {
                k.vordergrund()
                continue
            }
            val alt = k.zuletzt?.let { java.time.Duration.between(it, java.time.Instant.now()).toMinutes() >= 30 } ?: true
            if (alt) lifecycleScope.launch { runCatching { k.abgleichen() } }
        }
        // Einmal am Tag still sichern (nur auf dem Handy, kostet keinen Server)
        lifecycleScope.launch { runCatching { (application as FamilienZeit).sicherung.automatisch() } }
    }

    override fun onStop() {
        super.onStop()
        (application as FamilienZeit).kalender.hintergrund()
        (application as FamilienZeit).weitere.forEach { it.hintergrund() }
    }

    // App läuft schon und ein Einladungslink wird geöffnet
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (andereFamilie(intent)) return
        einladungAus(intent)
        terminAus(intent)
        dateiAus(intent)
        grussAus(intent)
    }

    // Kalenderdatei (.ics) mit FamilienZeit geöffnet oder an FamilienZeit geteilt: Termine übernehmen
    private fun dateiAus(intent: Intent?) {
        // Text geteilt (Liste aus Bring!, Notizen, WhatsApp … oder ein Kalender-Link)
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/plain") == true) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.take(100_000)
            if (!text.isNullOrBlank()) {
                Uebergabe.text = text
                return
            }
        }
        // „Zum Kalender hinzufügen“ aus einer anderen App, z. B. nach dem Scannen mit der Kamera: Vorschau zeigen
        if (intent?.action == Intent.ACTION_INSERT) {
            // Vor 1970 sind die Zeiten negativ (Geburtstage)
            fun zeit(feld: String) = if (intent.hasExtra(feld)) java.time.Instant.ofEpochMilli(intent.getLongExtra(feld, 0L)) else null
            val beginn = zeit(CalendarContract.EXTRA_EVENT_BEGIN_TIME) ?: java.time.Instant.now()
            Uebergabe.text = Ics.ausEinfuegen(
                titel = intent.getStringExtra(CalendarContract.Events.TITLE),
                ort = intent.getStringExtra(CalendarContract.Events.EVENT_LOCATION),
                notiz = intent.getStringExtra(CalendarContract.Events.DESCRIPTION),
                beginn = beginn,
                ende = zeit(CalendarContract.EXTRA_EVENT_END_TIME),
                ganztaegig = intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false),
                regel = intent.getStringExtra(CalendarContract.Events.RRULE),
            )
            return
        }
        // Bild geteilt (Einladung aus WhatsApp, Foto vom Elternbrief): Termine darin suchen
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
                ?.let { de.gamingdoodz.familienzeit.ui.foto.FotoUebergabe.bild = it }
            return
        }
        // Mehrere Kontakte geteilt, jeder als eigene Datei
        if (intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = androidx.core.content.IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java).orEmpty()
            Uebergabe.weitere = uris.drop(1).take(500)
            Uebergabe.datei = uris.firstOrNull()
            return
        }
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" }
            Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
            else -> null
        } ?: return
        Uebergabe.datei = uri
    }

    // Tippen auf eine Erinnerung, einen Hinweis oder das Widget: Termin bzw. Tag zeigen
    /** „Gruß senden“ in der Benachrichtigung zum Geburtstag oder zu einem Fest: gleich die Grußkarte öffnen. */
    private fun grussAus(intent: Intent?) {
        intent?.getStringExtra(GRUSS_ANLASS)?.let { name ->
            Anlass.entries.firstOrNull { it.name == name }?.let(Grusskarte::oeffnen)
            return
        }
        val name = intent?.getStringExtra(GRUSS_NAME)?.takeIf { it.isNotBlank() } ?: return
        val alter = intent.getIntExtra(GRUSS_ALTER, -1).takeIf { it > 0 }
        Grusskarte.oeffnen(name, alter)
    }

    private fun terminAus(intent: Intent?) {
        // „In FamilienZeit öffnen“ bei einem gespiegelten Termin im Google Kalender
        if (intent?.action == CalendarContract.ACTION_HANDLE_CUSTOM_EVENT) {
            val beginn = intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0L)
            val tag = beginn.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
            val id = Spiegel.terminAus(intent.getStringExtra(CalendarContract.EXTRA_CUSTOM_APP_URI))
            if (id != null || tag != null) (application as FamilienZeit).kalender.oeffnen = id.orEmpty() to tag
            return
        }
        // Einkaufsliste oder Aufgaben-Widget: die Liste öffnen
        intent?.getStringExtra(LISTE)?.let {
            (application as FamilienZeit).kalender.oeffneListe = it
            return
        }
        // Wochenvorschau: die ganze Woche zeigen
        intent?.getStringExtra(WOCHE)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let {
            (application as FamilienZeit).kalender.oeffneWoche = it
            return
        }
        // Neue Antwort oder neue Abstimmung
        if (intent?.hasExtra(UMFRAGE) == true) {
            WerKommt.auftrag = WerKommt.Stelle(
                intent.getStringExtra(TERMIN).orEmpty(), intent.getStringExtra(TAG)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            )
            return
        }
        val termin = intent?.getStringExtra(TERMIN)
        val tag = intent?.getStringExtra(TAG)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        // Plus-Knopf im Widget: gleich einen neuen Termin anlegen
        intent?.getStringExtra(NEU)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let {
            (application as FamilienZeit).kalender.neuAnlegen = it
            return
        }
        if (termin == null && tag == null) return
        (application as FamilienZeit).kalender.oeffnen = termin.orEmpty() to tag
    }

    /**
     * Gehört der Termin aus [intent] zu einer anderen Familie auf diesem Handy, dorthin wechseln (App startet neu)
     * und den Termin dort öffnen. Gibt true zurück, wenn gewechselt wird.
     */
    private fun andereFamilie(intent: Intent?): Boolean {
        intent ?: return false
        val familien = (application as FamilienZeit).familien
        val vomKalender = intent.action == CalendarContract.ACTION_HANDLE_CUSTOM_EVENT
        val uri = intent.getStringExtra(CalendarContract.EXTRA_CUSTOM_APP_URI)
        val platz = when {
            vomKalender -> Spiegel.platzAus(uri)
            intent.hasExtra(PLATZ) -> intent.getIntExtra(PLATZ, familien.aktiv)
            else -> return false
        }
        if (platz == familien.aktiv || platz !in familien.plaetze || !familien.konto(platz).hatFamilie) return false
        val weiter = Intent()
        if (vomKalender) {
            Spiegel.terminAus(uri)?.let { weiter.putExtra(TERMIN, it) }
            val beginn = intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0L)
            if (beginn > 0) {
                weiter.putExtra(TAG, java.time.Instant.ofEpochMilli(beginn).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())
            }
        } else {
            intent.getStringExtra(TERMIN)?.let { weiter.putExtra(TERMIN, it) }
            intent.getStringExtra(TAG)?.let { weiter.putExtra(TAG, it) }
            if (intent.hasExtra(UMFRAGE)) weiter.putExtra(UMFRAGE, true)
            intent.getStringExtra(LISTE)?.let { weiter.putExtra(LISTE, it) }
        }
        familien.wechseln(platz, extras = weiter, activity = this)
        return true
    }

    private fun einladungAus(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        EinladungsCode.ausLink(intent.data)?.let { (application as FamilienZeit).konto.offeneEinladung = it }
        BildschirmCode.ausLink(intent.data)?.let { (application as FamilienZeit).konto.offeneKopplung = it }
    }

    companion object {
        const val TERMIN = "termin"
        const val TAG = "tag"
        /** Woche mit diesem Tag zeigen (Wochenvorschau). */
        const val WOCHE = "woche"
        /** Neuer Termin an diesem Tag (Plus-Knopf im Widget). */
        const val NEU = "neu"
        /** Funktion öffnen: Name einer Kachel ("einkauf", "aufgaben" …), aus den Widgets. */
        const val LISTE = "liste"
        /** Mit [TERMIN] und [TAG]: „Wer kommt?“ zu diesem Termin öffnen, ohne sie alle Abstimmungen. */
        const val UMFRAGE = "umfrage"
        /** Wert für [LISTE]: die Seite Familie (jemand möchte beitreten). */
        const val LISTE_FAMILIE = "familie"
        /** Wert von [LISTE]: Pinnwand (neuer Zettel). */
        const val LISTE_PINNWAND = "pinnwand"
        /** Wert für [LISTE]: Wichtige Infos (Erinnerung an eine Frist). */
        const val LISTE_INFOS = "infos"
        /** Familie (Platz auf diesem Handy), zu der ein Termin aus einer Benachrichtigung gehört. */
        const val PLATZ = "platz"
        /** Nach dem Wechsel der Familie gesetzt. */
        const val GEWECHSELT = "gewechselt"
        /** Hinweis, den die App nach dem Wechsel zeigt (z. B. „Du bist nicht mehr in der Familie.“). */
        const val HINWEIS = "hinweis"
        /** Grußkarte für diese Person öffnen (Geburtstags-Benachrichtigung), dazu das Alter (-1 = unbekannt). */
        const val GRUSS_NAME = "gruss_name"
        const val GRUSS_ALTER = "gruss_alter"
        /** Grußkarte zu einem Fest öffnen (Name des Anlasses). */
        const val GRUSS_ANLASS = "gruss_anlass"
    }
}
