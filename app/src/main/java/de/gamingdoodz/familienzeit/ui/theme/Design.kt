package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Wie Termine gezeichnet werden: zarte Fläche mit Streifen, voll gefüllt, nur Streifen, kräftige Fläche. */
enum class TerminStil { SANFT, VOLL, LINIE, KRAEFTIG }

/**
 * Wählbare Designs der App. Sie unterscheiden sich in Farben, Schrift, Ecken, Schatten und darin,
 * wie kräftig Termine in der Personenfarbe erscheinen. Der Name wird gespeichert, also nie umbenennen.
 */
enum class Design(val titel: String, val text: String, val jahreszeit: Jahreszeit? = null) {
    SONNIG("Sonnig", "Fröhlich und warm"),
    RUHIG("Ruhig", "Sanftes Grün, wie bisher"),
    BUNT("Bunt", "Kräftig, für Kinder"),
    KLAR("Klar", "Schlicht und elegant"),
    FRUEHLING("Frühling", "Blüten und frisches Grün", Jahreszeit.FRUEHLING),
    SOMMER("Sommer", "Sonne und Meer", Jahreszeit.SOMMER),
    HERBST("Herbst", "Bunte Blätter", Jahreszeit.HERBST),
    WINTER("Winter", "Eis und Schnee", Jahreszeit.WINTER),
    GEBURTSTAG("Geburtstag", "Ballons, Torte, Geschenke", Jahreszeit.GEBURTSTAG),
    KARNEVAL("Karneval", "Konfetti und Luftschlangen", Jahreszeit.KARNEVAL),
    VALENTINSTAG("Valentinstag", "Herzen und Rosé", Jahreszeit.VALENTINSTAG),
    OSTERN("Ostern", "Bunte Eier und Hasen", Jahreszeit.OSTERN),
    HALLOWEEN("Halloween", "Kürbisse und Fledermäuse", Jahreszeit.HALLOWEEN),
    WEIHNACHTEN("Weihnachten", "Lichter und Tannengrün", Jahreszeit.WEIHNACHTEN),
    SILVESTER("Silvester", "Nachtblau, Gold, Feuerwerk", Jahreszeit.SILVESTER),
    ;

    val werte: DesignWerte get() = when (this) {
        SONNIG -> DesignWerte.SONNIG
        RUHIG -> DesignWerte.RUHIG
        BUNT -> DesignWerte.BUNT
        KLAR -> DesignWerte.KLAR
        FRUEHLING -> JahreszeitWerte.FRUEHLING
        SOMMER -> JahreszeitWerte.SOMMER
        HERBST -> JahreszeitWerte.HERBST
        WINTER -> JahreszeitWerte.WINTER
        GEBURTSTAG -> JahreszeitWerte.GEBURTSTAG
        KARNEVAL -> JahreszeitWerte.KARNEVAL
        VALENTINSTAG -> JahreszeitWerte.VALENTINSTAG
        OSTERN -> JahreszeitWerte.OSTERN
        HALLOWEEN -> JahreszeitWerte.HALLOWEEN
        WEIHNACHTEN -> JahreszeitWerte.WEIHNACHTEN
        SILVESTER -> JahreszeitWerte.SILVESTER
    }

    companion object {
        val STANDARD = SONNIG
        fun aus(name: String?): Design = entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

class DesignWerte(
    val hell: ColorScheme,
    val dunkel: ColorScheme,
    val schrift: Typography,
    val formen: Shapes,
    val stil: TerminStil,
    /** Farbe für Termine ohne Person (z. B. Müllabfuhr), hell und dunkel. */
    val familieHell: Color,
    val familieDunkel: Color,
    /** Schattenfarbe unter Karten; null = flach mit feinem Rand statt Schatten. */
    val schatten: Color?,
    /** Bunt: jeder Wochentag hat seine Farbe (Mo bis So), sonst null. */
    val tagFarben: List<Color>? = null,
) {
    fun schema(dunkel: Boolean) = if (dunkel) this.dunkel else hell
    fun familie(dunkel: Boolean) = if (dunkel) familieDunkel else familieHell

    companion object {
        val RUHIG = DesignWerte(
            hell = HellesSchema, dunkel = DunklesSchema,
            schrift = FamilienSchrift, formen = FamilienFormen,
            stil = TerminStil.SANFT,
            familieHell = Color(0xFF1F6B5E), familieDunkel = Color(0xFF8AD5C4),
            schatten = Color(0xFF1F3B35),
        )

        val SONNIG = DesignWerte(
            hell = lightColorScheme(
                primary = Color(0xFFB93A24), onPrimary = Color.White,
                primaryContainer = Color(0xFFFFDAD2), onPrimaryContainer = Color(0xFF3E0500),
                inversePrimary = Color(0xFFFF9B85),
                secondary = Color(0xFF7D5700), onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFDEA6), onSecondaryContainer = Color(0xFF271900),
                tertiary = Color(0xFF8F5300), onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFDDB3), onTertiaryContainer = Color(0xFF2E1800),
                error = Color(0xFFBA1A1A), onError = Color.White,
                errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
                background = Color(0xFFFFF3DF), onBackground = Color(0xFF2A1E16),
                surface = Color(0xFFFFF3DF), onSurface = Color(0xFF2A1E16),
                surfaceVariant = Color(0xFFF6E2C8), onSurfaceVariant = Color(0xFF5E4B3D),
                inverseSurface = Color(0xFF3B2F27), inverseOnSurface = Color(0xFFFFEEDD),
                outline = Color(0xFF8C7666), outlineVariant = Color(0xFFE8D2B6),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
                surfaceContainer = Color(0xFFFBE8CC), surfaceContainerHigh = Color(0xFFF7E1C1),
                surfaceContainerHighest = Color(0xFFF2D9B6),
            ),
            dunkel = darkColorScheme(
                primary = Color(0xFFFF9B85), onPrimary = Color(0xFF5A1405),
                primaryContainer = Color(0xFF7E2A18), onPrimaryContainer = Color(0xFFFFDAD2),
                inversePrimary = Color(0xFFB93A24),
                secondary = Color(0xFFF2C46B), onSecondary = Color(0xFF412D00),
                secondaryContainer = Color(0xFF5D4200), onSecondaryContainer = Color(0xFFFFDEA6),
                tertiary = Color(0xFFFFB95C), onTertiary = Color(0xFF4A2800),
                tertiaryContainer = Color(0xFF6A3C00), onTertiaryContainer = Color(0xFFFFDDB3),
                error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
                background = Color(0xFF1E1612), onBackground = Color(0xFFF6EBE2),
                surface = Color(0xFF1E1612), onSurface = Color(0xFFF6EBE2),
                surfaceVariant = Color(0xFF4A3B30), onSurfaceVariant = Color(0xFFD6C2B2),
                inverseSurface = Color(0xFFF6EBE2), inverseOnSurface = Color(0xFF362B24),
                outline = Color(0xFF9F8C7D), outlineVariant = Color(0xFF4A3B30),
                surfaceContainerLowest = Color(0xFF17100D), surfaceContainerLow = Color(0xFF261C17),
                surfaceContainer = Color(0xFF2B211B), surfaceContainerHigh = Color(0xFF352922),
                surfaceContainerHighest = Color(0xFF40322A),
            ),
            schrift = FamilienSchrift, formen = FamilienFormen.runder(2),
            stil = TerminStil.KRAEFTIG,
            familieHell = Color(0xFFB7791F), familieDunkel = Color(0xFFF2C46B),
            schatten = Color(0xFF8A4A12),
        )

        val BUNT = DesignWerte(
            hell = lightColorScheme(
                primary = Color(0xFF6C3CE0), onPrimary = Color.White,
                primaryContainer = Color(0xFFE6DCFF), onPrimaryContainer = Color(0xFF22005D),
                inversePrimary = Color(0xFFB79CFF),
                secondary = Color(0xFF5E5590), onSecondary = Color.White,
                secondaryContainer = Color(0xFFE5DEFF), onSecondaryContainer = Color(0xFF1A1249),
                tertiary = Color(0xFFB04A00), onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFDBC6), onTertiaryContainer = Color(0xFF331200),
                error = Color(0xFFBA1A1A), onError = Color.White,
                errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
                background = Color(0xFFFFF6E9), onBackground = Color(0xFF2B2340),
                surface = Color(0xFFFFF6E9), onSurface = Color(0xFF2B2340),
                surfaceVariant = Color(0xFFF3E6D6), onSurfaceVariant = Color(0xFF5E5470),
                inverseSurface = Color(0xFF3A3150), inverseOnSurface = Color(0xFFFFF0E0),
                outline = Color(0xFF7D7290), outlineVariant = Color(0xFFE3D5C2),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
                surfaceContainer = Color(0xFFFFEEDA), surfaceContainerHigh = Color(0xFFFFE7CC),
                surfaceContainerHighest = Color(0xFFFFE0BE),
            ),
            dunkel = darkColorScheme(
                primary = Color(0xFFB79CFF), onPrimary = Color(0xFF2A1260),
                primaryContainer = Color(0xFF4A3590), onPrimaryContainer = Color(0xFFE9DDFF),
                inversePrimary = Color(0xFF6C3CE0),
                secondary = Color(0xFFC8BFFF), onSecondary = Color(0xFF2F2565),
                secondaryContainer = Color(0xFF463C7D), onSecondaryContainer = Color(0xFFE5DEFF),
                tertiary = Color(0xFFFFB870), onTertiary = Color(0xFF4A2800),
                tertiaryContainer = Color(0xFF6A3C00), onTertiaryContainer = Color(0xFFFFDCBE),
                error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
                background = Color(0xFF1B1530), onBackground = Color(0xFFF3EEFF),
                surface = Color(0xFF1B1530), onSurface = Color(0xFFF3EEFF),
                surfaceVariant = Color(0xFF3B3352), onSurfaceVariant = Color(0xFFC9BFE0),
                inverseSurface = Color(0xFFF3EEFF), inverseOnSurface = Color(0xFF302848),
                outline = Color(0xFF9389AA), outlineVariant = Color(0xFF3B3352),
                surfaceContainerLowest = Color(0xFF140F25), surfaceContainerLow = Color(0xFF221B3B),
                surfaceContainer = Color(0xFF2A2245), surfaceContainerHigh = Color(0xFF332A52),
                surfaceContainerHighest = Color(0xFF3D335F),
            ),
            schrift = KinderSchrift, formen = FamilienFormen.runder(6),
            stil = TerminStil.VOLL,
            familieHell = Color(0xFF00838F), familieDunkel = Color(0xFF4DD0E1),
            schatten = Color(0xFF5A3C14),
            tagFarben = listOf(
                Color(0xFFFF6B6B), Color(0xFFFFB020), Color(0xFF22B573), Color(0xFF6C3CE0),
                Color(0xFF00A3D7), Color(0xFFFF7AB6), Color(0xFFFF8A3D),
            ),
        )

        val KLAR = DesignWerte(
            hell = lightColorScheme(
                primary = Color(0xFF2F5BEA), onPrimary = Color.White,
                primaryContainer = Color(0xFFE1E8FF), onPrimaryContainer = Color(0xFF001552),
                inversePrimary = Color(0xFF8EA8FF),
                secondary = Color(0xFF565E71), onSecondary = Color.White,
                secondaryContainer = Color(0xFFE2E5EE), onSecondaryContainer = Color(0xFF141B2C),
                tertiary = Color(0xFFA84B0C), onTertiary = Color.White,
                tertiaryContainer = Color(0xFFFFDBC8), onTertiaryContainer = Color(0xFF351000),
                error = Color(0xFFBA1A1A), onError = Color.White,
                errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
                background = Color.White, onBackground = Color(0xFF17181C),
                surface = Color.White, onSurface = Color(0xFF17181C),
                surfaceVariant = Color(0xFFEDEEF2), onSurfaceVariant = Color(0xFF5A5D66),
                inverseSurface = Color(0xFF2C2D32), inverseOnSurface = Color(0xFFF2F2F5),
                outline = Color(0xFF8A8D96), outlineVariant = Color(0xFFE3E4E8),
                surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
                surfaceContainer = Color(0xFFF4F4F7), surfaceContainerHigh = Color(0xFFEEEEF2),
                surfaceContainerHighest = Color(0xFFE8E8ED),
            ),
            dunkel = darkColorScheme(
                primary = Color(0xFF8EA8FF), onPrimary = Color(0xFF0B1A4D),
                primaryContainer = Color(0xFF22357A), onPrimaryContainer = Color(0xFFDCE2FF),
                inversePrimary = Color(0xFF2F5BEA),
                secondary = Color(0xFFBEC5DA), onSecondary = Color(0xFF283041),
                secondaryContainer = Color(0xFF3E4556), onSecondaryContainer = Color(0xFFDAE1F7),
                tertiary = Color(0xFFFFB68C), onTertiary = Color(0xFF512300),
                tertiaryContainer = Color(0xFF733500), onTertiaryContainer = Color(0xFFFFDBC8),
                error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
                background = Color(0xFF101114), onBackground = Color(0xFFEDEEF2),
                surface = Color(0xFF101114), onSurface = Color(0xFFEDEEF2),
                surfaceVariant = Color(0xFF2E3038), onSurfaceVariant = Color(0xFFB4B7C0),
                inverseSurface = Color(0xFFEDEEF2), inverseOnSurface = Color(0xFF2C2D32),
                outline = Color(0xFF8A8D96), outlineVariant = Color(0xFF2C2E35),
                surfaceContainerLowest = Color(0xFF0B0C0E), surfaceContainerLow = Color(0xFF16171B),
                surfaceContainer = Color(0xFF1A1B20), surfaceContainerHigh = Color(0xFF222329),
                surfaceContainerHighest = Color(0xFF2B2C33),
            ),
            schrift = KlareSchrift, formen = KlareFormen,
            stil = TerminStil.LINIE,
            familieHell = Color(0xFF5B6170), familieDunkel = Color(0xFFA3A8B5),
            schatten = null,
        )
    }
}

/** Das gerade gewählte Design (für Stellen, die mehr als Farben, Schrift und Formen brauchen). */
val LocalDesign = staticCompositionLocalOf { Design.STANDARD.werte }
