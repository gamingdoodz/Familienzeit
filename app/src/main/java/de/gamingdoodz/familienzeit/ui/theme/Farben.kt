package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Ruhiges Petrol als Grundfarbe, warmes Orange als Akzent. Flächen leicht warm (wie Papier),
// Karten heben sich weiß davon ab (surfaceContainerLow ist deshalb hell auch Weiß).
internal val HellesSchema = lightColorScheme(
    primary = Color(0xFF1F6B5E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBCEFE2),
    onPrimaryContainer = Color(0xFF00201B),
    inversePrimary = Color(0xFF8AD5C4),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3EAE3),
    onSecondaryContainer = Color(0xFF06201B),
    tertiary = Color(0xFF8A5A2B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC0),
    onTertiaryContainer = Color(0xFF2E1500),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F6F2),
    onBackground = Color(0xFF1A1D1C),
    surface = Color(0xFFF7F6F2),
    onSurface = Color(0xFF1A1D1C),
    surfaceVariant = Color(0xFFE3E4DF),
    onSurfaceVariant = Color(0xFF474B49),
    inverseSurface = Color(0xFF2E3130),
    inverseOnSurface = Color(0xFFF1F0EC),
    outline = Color(0xFF767A77),
    outlineVariant = Color(0xFFCFCFC8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEDECE6),
    surfaceContainerHigh = Color(0xFFE7E6E0),
    surfaceContainerHighest = Color(0xFFE1E0DA),
)

internal val DunklesSchema = darkColorScheme(
    primary = Color(0xFF8AD5C4),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = Color(0xFFA6F2E0),
    inversePrimary = Color(0xFF1F6B5E),
    secondary = Color(0xFFB1CCC5),
    onSecondary = Color(0xFF1C3530),
    secondaryContainer = Color(0xFF334B46),
    onSecondaryContainer = Color(0xFFCCE8E1),
    tertiary = Color(0xFFF2BC8A),
    onTertiary = Color(0xFF4B2800),
    tertiaryContainer = Color(0xFF6B3F14),
    onTertiaryContainer = Color(0xFFFFDCC0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1413),
    onBackground = Color(0xFFDEE4E1),
    surface = Color(0xFF0E1413),
    onSurface = Color(0xFFDEE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    inverseSurface = Color(0xFFDEE4E1),
    inverseOnSurface = Color(0xFF2B3230),
    outline = Color(0xFF899390),
    outlineVariant = Color(0xFF3F4946),
    surfaceContainerLowest = Color(0xFF090E0D),
    surfaceContainerLow = Color(0xFF151C1B),
    surfaceContainer = Color(0xFF1A2221),
    surfaceContainerHigh = Color(0xFF222A29),
    surfaceContainerHighest = Color(0xFF2C3433),
)

/** Farben für Personen: kräftig im hellen, sanfter im dunklen Modus. */
data class PersonFarbe(val name: String, val hell: Color, val dunkel: Color)

val PersonFarben = listOf(
    PersonFarbe("Rot", Color(0xFFD32F2F), Color(0xFFFF8A80)),
    PersonFarbe("Orange", Color(0xFFE65100), Color(0xFFFFB74D)),
    PersonFarbe("Gelb", Color(0xFFB28704), Color(0xFFFFE082)),
    PersonFarbe("Grün", Color(0xFF2E7D32), Color(0xFFA5D6A7)),
    PersonFarbe("Türkis", Color(0xFF00838F), Color(0xFF80DEEA)),
    PersonFarbe("Blau", Color(0xFF1565C0), Color(0xFF90CAF9)),
    PersonFarbe("Lila", Color(0xFF6A1B9A), Color(0xFFCE93D8)),
    PersonFarbe("Pink", Color(0xFFC2185B), Color(0xFFF48FB1)),
    PersonFarbe("Braun", Color(0xFF6D4C41), Color(0xFFBCAAA4)),
    PersonFarbe("Grau", Color(0xFF546E7A), Color(0xFFB0BEC5)),
)
