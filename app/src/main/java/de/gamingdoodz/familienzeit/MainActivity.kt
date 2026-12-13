package de.gamingdoodz.familienzeit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import de.gamingdoodz.familienzeit.einstellungen.Darstellung
import de.gamingdoodz.familienzeit.einstellungen.Einstellungen
import de.gamingdoodz.familienzeit.ui.navigation.FamilienZeitApp
import de.gamingdoodz.familienzeit.ui.theme.FamilienZeitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val einstellungen = Einstellungen(applicationContext)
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
                FamilienZeitApp(einstellungen)
            }
        }
    }
}
