package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.time.LocalDate

/**
 * Jahreszeiten: jede hat ein eigenes [Design], ein kleines Bild hinter den Karten und etwas, das sich
 * leise bewegt (Blüten, Seifenblasen, Blätter, Schnee, Feuerwerk; siehe ui/jahreszeit). Feste wie Weihnachten
 * gelten hier auch als Jahreszeit, wann sie dran sind, steht in [FESTE].
 */
enum class Jahreszeit(val titel: String) {
    FRUEHLING("Frühling"),
    SOMMER("Sommer"),
    HERBST("Herbst"),
    WINTER("Winter"),
    WEIHNACHTEN("Weihnachten"),
    SILVESTER("Silvester"),
    ;

    val design: Design get() = Design.entries.first { it.jahreszeit == this }

    companion object {
        /**
         * Feste gehen den Monaten vor, das erste passende gilt. Bewegliche Feste rechnen aus dem Jahr
         * (z. B. mit [de.gamingdoodz.familienzeit.daten.Feiertage.ostern]). Das Web kennt dieselben Tage (web/app.js, `jahreszeit`).
         */
        private val FESTE = listOf(
            // Danach bis zum Dreikönigstag noch einmal Weihnachten
            Fest(SILVESTER, von = { LocalDate.of(it, 12, 30) }, bis = { LocalDate.of(it + 1, 1, 1) }),
            Fest(WEIHNACHTEN, von = { LocalDate.of(it, 12, 1) }, bis = { LocalDate.of(it + 1, 1, 6) }),
        )

        /** Ein Fest, sonst ganze Monate wie beim Wetter. */
        fun am(tag: LocalDate): Jahreszeit = FESTE.firstOrNull { it.umfasst(tag) }?.jahreszeit ?: when (tag.monthValue) {
            3, 4, 5 -> FRUEHLING
            6, 7, 8 -> SOMMER
            9, 10, 11 -> HERBST
            else -> WINTER
        }
    }
}

/** Zeitraum eines Fests, [von] und [bis] einschließlich. Beide bekommen das Jahr, in dem es beginnt. */
private class Fest(val jahreszeit: Jahreszeit, val von: (Int) -> LocalDate, val bis: (Int) -> LocalDate) {
    /** Auch das Vorjahr prüfen: Manche Feste gehen über den Jahreswechsel. */
    fun umfasst(tag: LocalDate) = (tag.year - 1..tag.year).any { tag in von(it)..bis(it) }
}

/** Farben, Schrift und Formen der Jahreszeiten-Designs. */
internal object JahreszeitWerte {
    /** Frühling: Kirschblüten über zartem Grün. */
    val FRUEHLING = DesignWerte(
        hell = hell(
            primaer = Color(0xFFA62A62), primaerFlaeche = Color(0xFFFFD9E5), aufPrimaerFlaeche = Color(0xFF3E0020), umgekehrt = Color(0xFFFFA9C8),
            zweit = Color(0xFF4B6626), zweitFlaeche = Color(0xFFD6EDB2), aufZweitFlaeche = Color(0xFF131F00),
            dritt = Color(0xFF3D6A12), drittFlaeche = Color(0xFFCDEFA0), aufDrittFlaeche = Color(0xFF0E2000),
            grund = Color(0xFFF2F8E7), text = Color(0xFF1D2416), leise = Color(0xFF4A5540), rand = Color(0xFF75836A), randLeise = Color(0xFFD3E0C0), ton = Color(0xFFCBE0AE),
        ),
        dunkel = dunkel(
            primaer = Color(0xFFFFA9C8), aufPrimaer = Color(0xFF5C1135), primaerFlaeche = Color(0xFF7D2A4E), aufPrimaerFlaeche = Color(0xFFFFD9E5), umgekehrt = Color(0xFFA62A62),
            zweit = Color(0xFFBAD493), aufZweit = Color(0xFF25360A), zweitFlaeche = Color(0xFF394D1E), aufZweitFlaeche = Color(0xFFD6EDB2),
            dritt = Color(0xFFB2D886), aufDritt = Color(0xFF1E3600), drittFlaeche = Color(0xFF2F4F0F), aufDrittFlaeche = Color(0xFFCDEFA0),
            grund = Color(0xFF141A10), text = Color(0xFFE9F0E0), leise = Color(0xFFBFCBB2), rand = Color(0xFF8A977E), randLeise = Color(0xFF3A4531), ton = Color(0xFF4A5A3C),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(4),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFF4F7A1E), familieDunkel = Color(0xFFB2D886),
        schatten = Color(0xFF3A5A1C),
    )

    /** Sommer: Himmel, Meer und Sonnengelb. */
    val SOMMER = DesignWerte(
        hell = hell(
            primaer = Color(0xFF00608A), primaerFlaeche = Color(0xFFCBE9FA), aufPrimaerFlaeche = Color(0xFF001E2E), umgekehrt = Color(0xFF85D0F5),
            zweit = Color(0xFF6E5A00), zweitFlaeche = Color(0xFFFFE389), aufZweitFlaeche = Color(0xFF221B00),
            dritt = Color(0xFF944700), drittFlaeche = Color(0xFFFFDCC2), aufDrittFlaeche = Color(0xFF301400),
            grund = Color(0xFFE9F6FC), text = Color(0xFF14222A), leise = Color(0xFF42545E), rand = Color(0xFF6D808B), randLeise = Color(0xFFC6DDE8), ton = Color(0xFFB5DAEB),
        ),
        dunkel = dunkel(
            primaer = Color(0xFF85D0F5), aufPrimaer = Color(0xFF00344D), primaerFlaeche = Color(0xFF004D70), aufPrimaerFlaeche = Color(0xFFCBE9FA), umgekehrt = Color(0xFF00608A),
            zweit = Color(0xFFEAC94A), aufZweit = Color(0xFF3A2F00), zweitFlaeche = Color(0xFF544600), aufZweitFlaeche = Color(0xFFFFE389),
            dritt = Color(0xFFFFB77E), aufDritt = Color(0xFF4E2500), drittFlaeche = Color(0xFF6C3600), aufDrittFlaeche = Color(0xFFFFDCC2),
            grund = Color(0xFF0D1920), text = Color(0xFFE3EFF5), leise = Color(0xFFB5C6D0), rand = Color(0xFF80939E), randLeise = Color(0xFF31434D), ton = Color(0xFF3C5461),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(4),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFFB26A00), familieDunkel = Color(0xFFEAC94A),
        schatten = Color(0xFF0F4A66),
    )

    /** Herbst: Kürbis, Ocker und Moos. */
    val HERBST = DesignWerte(
        hell = hell(
            primaer = Color(0xFF8F450A), primaerFlaeche = Color(0xFFFFDBC2), aufPrimaerFlaeche = Color(0xFF311300), umgekehrt = Color(0xFFFFB688),
            zweit = Color(0xFF675F14), zweitFlaeche = Color(0xFFEFE394), aufZweitFlaeche = Color(0xFF1F1C00),
            dritt = Color(0xFF6D5200), drittFlaeche = Color(0xFFF9DF9B), aufDrittFlaeche = Color(0xFF231A00),
            grund = Color(0xFFF9EBD6), text = Color(0xFF2A1D10), leise = Color(0xFF594733), rand = Color(0xFF86735C), randLeise = Color(0xFFE3CEB0), ton = Color(0xFFE3C393),
        ),
        dunkel = dunkel(
            primaer = Color(0xFFFFB688), aufPrimaer = Color(0xFF4F2200), primaerFlaeche = Color(0xFF703200), aufPrimaerFlaeche = Color(0xFFFFDBC2), umgekehrt = Color(0xFF8F450A),
            zweit = Color(0xFFD3C772), aufZweit = Color(0xFF353100), zweitFlaeche = Color(0xFF4D4709), aufZweitFlaeche = Color(0xFFEFE394),
            dritt = Color(0xFFE3C36C), aufDritt = Color(0xFF3B2C00), drittFlaeche = Color(0xFF554100), aufDrittFlaeche = Color(0xFFF9DF9B),
            grund = Color(0xFF1B140C), text = Color(0xFFF4E9DB), leise = Color(0xFFD0BFA9), rand = Color(0xFF9A8873), randLeise = Color(0xFF463829), ton = Color(0xFF5A4732),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(2),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFF7A7014), familieDunkel = Color(0xFFD3C772),
        schatten = Color(0xFF6E4312),
    )

    /** Winter: Eis, klarer Himmel und ein Hauch Flieder. */
    val WINTER = DesignWerte(
        hell = hell(
            primaer = Color(0xFF27509B), primaerFlaeche = Color(0xFFD9E4FF), aufPrimaerFlaeche = Color(0xFF001A44), umgekehrt = Color(0xFFAFC7FF),
            zweit = Color(0xFF4F5D78), zweitFlaeche = Color(0xFFD5E2F8), aufZweitFlaeche = Color(0xFF0C1B32),
            dritt = Color(0xFF66489A), drittFlaeche = Color(0xFFECDCFF), aufDrittFlaeche = Color(0xFF230051),
            grund = Color(0xFFEDF3FB), text = Color(0xFF171E2A), leise = Color(0xFF465062), rand = Color(0xFF717C90), randLeise = Color(0xFFCEDAEA), ton = Color(0xFFC2D3EA),
        ),
        dunkel = dunkel(
            primaer = Color(0xFFAFC7FF), aufPrimaer = Color(0xFF0B2F6B), primaerFlaeche = Color(0xFF2A4781), aufPrimaerFlaeche = Color(0xFFD9E4FF), umgekehrt = Color(0xFF27509B),
            zweit = Color(0xFFBAC8E2), aufZweit = Color(0xFF24324A), zweitFlaeche = Color(0xFF3A4861), aufZweitFlaeche = Color(0xFFD5E2F8),
            dritt = Color(0xFFD3BBFF), aufDritt = Color(0xFF381B68), drittFlaeche = Color(0xFF4F3480), aufDrittFlaeche = Color(0xFFECDCFF),
            grund = Color(0xFF0F1521), text = Color(0xFFE6ECF7), leise = Color(0xFFB8C2D3), rand = Color(0xFF838D9F), randLeise = Color(0xFF333D4F), ton = Color(0xFF42506A),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(4),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFF4A6FA8), familieDunkel = Color(0xFFAFC7FF),
        schatten = Color(0xFF1F3A68),
    )

    /** Weihnachten: Rot, Tannengrün und warmes Licht. */
    val WEIHNACHTEN = DesignWerte(
        hell = hell(
            primaer = Color(0xFFA51C2A), primaerFlaeche = Color(0xFFFFDAD8), aufPrimaerFlaeche = Color(0xFF410006), umgekehrt = Color(0xFFFFB3AF),
            zweit = Color(0xFF2C6242), zweitFlaeche = Color(0xFFCDEBD3), aufZweitFlaeche = Color(0xFF00210F),
            dritt = Color(0xFF1E6539), drittFlaeche = Color(0xFFF9E2A6), aufDrittFlaeche = Color(0xFF251A00),
            grund = Color(0xFFFAF3E8), text = Color(0xFF251B17), leise = Color(0xFF55473F), rand = Color(0xFF82736A), randLeise = Color(0xFFE5D7C4), ton = Color(0xFFE3D0B2),
        ),
        dunkel = dunkel(
            primaer = Color(0xFFFFB3AF), aufPrimaer = Color(0xFF5F0912), primaerFlaeche = Color(0xFF82202A), aufPrimaerFlaeche = Color(0xFFFFDAD8), umgekehrt = Color(0xFFA51C2A),
            zweit = Color(0xFFA6D3B2), aufZweit = Color(0xFF0E371F), zweitFlaeche = Color(0xFF264E35), aufZweitFlaeche = Color(0xFFCDEBD3),
            dritt = Color(0xFFEFC867), aufDritt = Color(0xFF3E2E00), drittFlaeche = Color(0xFF5A4400), aufDrittFlaeche = Color(0xFFF9E2A6),
            grund = Color(0xFF101A14), text = Color(0xFFEFEBE2), leise = Color(0xFFC5C4B6), rand = Color(0xFF8F9384), randLeise = Color(0xFF35443A), ton = Color(0xFF43584A),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(4),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFF2F7A4B), familieDunkel = Color(0xFFA6D3B2),
        schatten = Color(0xFF5A3214),
    )

    /** Silvester: Nachtblau und Gold, hell auf Champagner. */
    val SILVESTER = DesignWerte(
        hell = hell(
            primaer = Color(0xFF24357D), primaerFlaeche = Color(0xFFDCE1FF), aufPrimaerFlaeche = Color(0xFF00104A), umgekehrt = Color(0xFFFFD777),
            zweit = Color(0xFF6E5600), zweitFlaeche = Color(0xFFFFE08A), aufZweitFlaeche = Color(0xFF231B00),
            dritt = Color(0xFF7A5900), drittFlaeche = Color(0xFFFBDF9A), aufDrittFlaeche = Color(0xFF261A00),
            grund = Color(0xFFFBF6E9), text = Color(0xFF1B1C2B), leise = Color(0xFF4A4A5C), rand = Color(0xFF777688), randLeise = Color(0xFFE4DAC0), ton = Color(0xFFE5D5A6),
        ),
        dunkel = dunkel(
            primaer = Color(0xFFFFD777), aufPrimaer = Color(0xFF3D2E00), primaerFlaeche = Color(0xFF5B4600), aufPrimaerFlaeche = Color(0xFFFFE9B0), umgekehrt = Color(0xFF24357D),
            zweit = Color(0xFFB9C3FF), aufZweit = Color(0xFF1B2A68), zweitFlaeche = Color(0xFF33417F), aufZweitFlaeche = Color(0xFFDCE1FF),
            dritt = Color(0xFFA5CFFF), aufDritt = Color(0xFF00325A), drittFlaeche = Color(0xFF1D4A78), aufDrittFlaeche = Color(0xFFD2E5FF),
            grund = Color(0xFF0B1026), text = Color(0xFFEBEDF9), leise = Color(0xFFBFC4DD), rand = Color(0xFF888EAB), randLeise = Color(0xFF343C62), ton = Color(0xFF414C80),
        ),
        schrift = FamilienSchrift, formen = FamilienFormen.runder(4),
        stil = TerminStil.KRAEFTIG,
        familieHell = Color(0xFF9A7200), familieDunkel = Color(0xFFFFD777),
        schatten = Color(0xFF2A2F5A),
    )

    /** Alles, was sich zwischen den Jahreszeiten nicht unterscheidet; Flächen entstehen aus [grund] und [ton]. */
    private fun hell(
        primaer: Color, primaerFlaeche: Color, aufPrimaerFlaeche: Color, umgekehrt: Color,
        zweit: Color, zweitFlaeche: Color, aufZweitFlaeche: Color,
        dritt: Color, drittFlaeche: Color, aufDrittFlaeche: Color,
        grund: Color, text: Color, leise: Color, rand: Color, randLeise: Color, ton: Color,
    ): ColorScheme = lightColorScheme(
        primary = primaer, onPrimary = Color.White,
        primaryContainer = primaerFlaeche, onPrimaryContainer = aufPrimaerFlaeche, inversePrimary = umgekehrt,
        secondary = zweit, onSecondary = Color.White,
        secondaryContainer = zweitFlaeche, onSecondaryContainer = aufZweitFlaeche,
        tertiary = dritt, onTertiary = Color.White,
        tertiaryContainer = drittFlaeche, onTertiaryContainer = aufDrittFlaeche,
        error = Color(0xFFBA1A1A), onError = Color.White,
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        background = grund, onBackground = text, surface = grund, onSurface = text,
        surfaceVariant = lerp(grund, ton, 0.6f), onSurfaceVariant = leise,
        inverseSurface = lerp(text, Color.White, 0.1f), inverseOnSurface = grund,
        outline = rand, outlineVariant = randLeise,
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = lerp(grund, ton, 0.35f), surfaceContainerHigh = lerp(grund, ton, 0.55f),
        surfaceContainerHighest = lerp(grund, ton, 0.75f),
    )

    private fun dunkel(
        primaer: Color, aufPrimaer: Color, primaerFlaeche: Color, aufPrimaerFlaeche: Color, umgekehrt: Color,
        zweit: Color, aufZweit: Color, zweitFlaeche: Color, aufZweitFlaeche: Color,
        dritt: Color, aufDritt: Color, drittFlaeche: Color, aufDrittFlaeche: Color,
        grund: Color, text: Color, leise: Color, rand: Color, randLeise: Color, ton: Color,
    ): ColorScheme = darkColorScheme(
        primary = primaer, onPrimary = aufPrimaer,
        primaryContainer = primaerFlaeche, onPrimaryContainer = aufPrimaerFlaeche, inversePrimary = umgekehrt,
        secondary = zweit, onSecondary = aufZweit,
        secondaryContainer = zweitFlaeche, onSecondaryContainer = aufZweitFlaeche,
        tertiary = dritt, onTertiary = aufDritt,
        tertiaryContainer = drittFlaeche, onTertiaryContainer = aufDrittFlaeche,
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        background = grund, onBackground = text, surface = grund, onSurface = text,
        surfaceVariant = lerp(grund, ton, 0.75f), onSurfaceVariant = leise,
        inverseSurface = text, inverseOnSurface = lerp(grund, ton, 0.4f),
        outline = rand, outlineVariant = randLeise,
        surfaceContainerLowest = lerp(grund, Color.Black, 0.3f), surfaceContainerLow = lerp(grund, ton, 0.12f),
        surfaceContainer = lerp(grund, ton, 0.22f), surfaceContainerHigh = lerp(grund, ton, 0.42f),
        surfaceContainerHighest = lerp(grund, ton, 0.62f),
    )
}
