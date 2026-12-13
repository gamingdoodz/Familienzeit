package de.gamingdoodz.familienzeit

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.lifecycleScope
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.konto.EinladungsCode
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val einstellungen = Einstellungen(applicationContext)
        val konto = (application as FamilienZeit).konto
        // Gerätekonto still anlegen bzw. anmelden und Familie auffrischen (ohne Netz passiert nichts).
        lifecycleScope.launch { konto.start() }
        if (savedInstanceState == null) einladungAus(intent)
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
                FamilienZeitApp(einstellungen, konto, (application as FamilienZeit).kalender)
            }
        }
    }

    // Sichtbar: abgleichen und solange offen regelmäßig nachsehen
    override fun onStart() {
        super.onStart()
        (application as FamilienZeit).kalender.vordergrund()
    }

    override fun onStop() {
        super.onStop()
        (application as FamilienZeit).kalender.hintergrund()
    }

    // App läuft schon und ein Einladungslink wird geöffnet
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        einladungAus(intent)
    }

    private fun einladungAus(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        EinladungsCode.ausLink(intent.data)?.let { (application as FamilienZeit).konto.offeneEinladung = it }
    }
}
