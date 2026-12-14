package de.gamingdoodz.familienzeit

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import de.gamingdoodz.familienzeit.ui.MitTippprotokoll
import de.gamingdoodz.familienzeit.ui.Tippprotokoll
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.lifecycleScope
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.daten.Spiegel
import de.gamingdoodz.familienzeit.konto.EinladungsCode
import de.gamingdoodz.familienzeit.ui.daten.Uebergabe
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val einstellungen = (application as FamilienZeit).einstellungen
        val konto = (application as FamilienZeit).konto
        Tippprotokoll.laden(this)
        // Gerätekonto still anlegen bzw. anmelden und Familie auffrischen (ohne Netz passiert nichts).
        lifecycleScope.launch { konto.start() }
        if (savedInstanceState == null) {
            einladungAus(intent)
            terminAus(intent)
            dateiAus(intent)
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
            FamilienZeitTheme(dunkel = dunkel, hintergrundFarben = einstellungen.hintergrundFarben) {
                // Samsung: der Dehn-Effekt am Listenende hört dort teils nicht auf, dann hält Compose die Liste
                // für „in Bewegung“ und schluckt jeden Tipp auf Knöpfe darin. Darum dort ohne diesen Effekt.
                val ohneDehnen = android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.foundation.LocalOverscrollFactory provides
                        if (ohneDehnen) null else androidx.compose.foundation.LocalOverscrollFactory.current,
                ) {
                    MitTippprotokoll { FamilienZeitApp(einstellungen, konto, (application as FamilienZeit).kalender) }
                }
            }
        }
    }

    // Fehlersuche: was beim Fenster ankommt (nur wenn eingeschaltet)
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val ergebnis = super.dispatchTouchEvent(ev)
        if (Tippprotokoll.an) Tippprotokoll.fenster(ev, ergebnis)
        return ergebnis
    }

    // Sichtbar: abgleichen und solange offen regelmäßig nachsehen
    override fun onStart() {
        super.onStart()
        (application as FamilienZeit).kalender.vordergrund()
        (application as FamilienZeit).benachrichtigungen.gesehen()
        // Einmal am Tag still sichern (nur auf dem Handy, kostet keinen Server)
        lifecycleScope.launch { runCatching { (application as FamilienZeit).sicherung.automatisch() } }
    }

    override fun onStop() {
        super.onStop()
        (application as FamilienZeit).kalender.hintergrund()
    }

    // App läuft schon und ein Einladungslink wird geöffnet
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        einladungAus(intent)
        terminAus(intent)
        dateiAus(intent)
    }

    // Kalenderdatei (.ics) mit FamilienZeit geöffnet oder an FamilienZeit geteilt: Termine übernehmen
    private fun dateiAus(intent: Intent?) {
        val uri = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" }
            Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, android.net.Uri::class.java)
            else -> null
        } ?: return
        Uebergabe.datei = uri
    }

    // Tippen auf eine Erinnerung, einen Hinweis oder das Widget: Termin bzw. Tag zeigen
    private fun terminAus(intent: Intent?) {
        // „In FamilienZeit öffnen“ bei einem gespiegelten Termin im Google Kalender
        if (intent?.action == CalendarContract.ACTION_HANDLE_CUSTOM_EVENT) {
            val beginn = intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0L)
            val tag = beginn.takeIf { it > 0 }?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
            val id = Spiegel.terminAus(intent.getStringExtra(CalendarContract.EXTRA_CUSTOM_APP_URI))
            if (id != null || tag != null) (application as FamilienZeit).kalender.oeffnen = id.orEmpty() to tag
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

    private fun einladungAus(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        EinladungsCode.ausLink(intent.data)?.let { (application as FamilienZeit).konto.offeneEinladung = it }
    }

    companion object {
        const val TERMIN = "termin"
        const val TAG = "tag"
        /** Neuer Termin an diesem Tag (Plus-Knopf im Widget). */
        const val NEU = "neu"
    }
}
