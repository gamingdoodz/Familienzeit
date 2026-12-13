package de.gamingdoodz.familienzeit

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
                FamilienZeitApp(einstellungen, konto)
            }
        }
    }
}
