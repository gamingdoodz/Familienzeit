package de.gamingdoodz.familienzeit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Vorläufige Farben. Das endgültige Design kommt im Chat "Design und Navigation".
private val Hell = lightColorScheme(
    primary = Color(0xFF2E6B5E),
    secondary = Color(0xFF4F6360),
    tertiary = Color(0xFF8A5A2B),
)

private val Dunkel = darkColorScheme(
    primary = Color(0xFF8FD5C3),
    secondary = Color(0xFFB6CCC7),
    tertiary = Color(0xFFF2BC8A),
)

@Composable
fun FamilienZeitTheme(
    dunkel: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val farben = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dunkel) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dunkel -> Dunkel
        else -> Hell
    }
    MaterialTheme(colorScheme = farben, content = content)
}
