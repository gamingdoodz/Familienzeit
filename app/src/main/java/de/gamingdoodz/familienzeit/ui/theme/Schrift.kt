package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.gamingdoodz.familienzeit.R

/**
 * Nunito: runde, freundliche Schrift mit klaren Ziffern (gut für Uhrzeiten, auch für Kinder und Oma).
 * Lizenz SIL OFL 1.1 (assets/lizenzen/nunito-OFL.txt), nur lateinische Zeichen eingebettet.
 */
val Nunito = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
)

// Etwas größer als Material-Standard, damit alles gut lesbar ist (auch für Oma).
// Große Überschriften kräftig und eng, Fließtext etwas luftiger.
private fun TextStyle.groesse(
    schrift: TextUnit,
    zeile: TextUnit,
    dicke: FontWeight? = fontWeight,
    abstand: TextUnit = 0.em,
) = copy(fontFamily = Nunito, fontSize = schrift, lineHeight = zeile, fontWeight = dicke, letterSpacing = abstand)

internal val FamilienSchrift = schrift(Nunito, Nunito)

/**
 * Fredoka (Design „Bunt“): rund und verspielt, Lizenz SIL OFL 1.1 (assets/lizenzen/fredoka-OFL.txt).
 * Fredoka geht nur bis Bold, ExtraBold zeigt darum Bold.
 */
val Fredoka = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
    Font(R.font.fredoka_bold, FontWeight.ExtraBold),
)

/** Inter (Design „Klar“): sachlich und sehr gut lesbar, Lizenz SIL OFL 1.1 (assets/lizenzen/inter-OFL.txt). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

internal val KinderSchrift = schrift(Fredoka, Fredoka)

// Inter läuft breiter als Nunito: Überschriften und Fließtext etwas kleiner, damit nichts umbricht oder abgeschnitten wird.
internal val KlareSchrift = schrift(Inter, Inter, koerper = 0.95f, titelFaktor = 0.88f)

private fun schrift(titel: FontFamily, text: FontFamily, koerper: Float = 1f, titelFaktor: Float = 1f): Typography = Typography().run {
    fun TextStyle.t(s: Int, z: Int, d: FontWeight, a: TextUnit = 0.em) =
        groesse((s * titelFaktor).sp, (z * titelFaktor).sp, d, a).copy(fontFamily = titel)
    fun TextStyle.k(s: Int, z: Int, d: FontWeight, a: TextUnit = 0.em) = groesse((s * koerper).sp, (z * koerper).sp, d, a).copy(fontFamily = text)
    copy(
        displayLarge = displayLarge.t(56, 64, FontWeight.ExtraBold, (-0.02).em),
        displayMedium = displayMedium.t(46, 54, FontWeight.ExtraBold, (-0.02).em),
        displaySmall = displaySmall.t(38, 46, FontWeight.ExtraBold, (-0.015).em),
        headlineLarge = headlineLarge.t(34, 42, FontWeight.ExtraBold, (-0.015).em),
        headlineMedium = headlineMedium.t(30, 38, FontWeight.ExtraBold, (-0.01).em),
        headlineSmall = headlineSmall.t(26, 34, FontWeight.Bold, (-0.005).em),
        titleLarge = titleLarge.t(24, 30, FontWeight.Bold),
        titleMedium = titleMedium.k(19, 26, FontWeight.Bold),
        titleSmall = titleSmall.k(17, 22, FontWeight.Bold),
        bodyLarge = bodyLarge.k(18, 26, FontWeight.Medium),
        bodyMedium = bodyMedium.k(16, 22, FontWeight.Medium),
        bodySmall = bodySmall.k(14, 20, FontWeight.Medium),
        labelLarge = labelLarge.k(16, 22, FontWeight.Bold),
        labelMedium = labelMedium.k(14, 18, FontWeight.SemiBold),
        labelSmall = labelSmall.k(13, 16, FontWeight.SemiBold, 0.01.em),
    )
}

/** Pacifico: geschwungene Schrift nur für die Überschriften der Grußkarten, Lizenz SIL OFL 1.1 (assets/lizenzen/pacifico-OFL.txt). */
val Pacifico = FontFamily(Font(R.font.pacifico, FontWeight.Normal))
