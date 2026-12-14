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

internal val FamilienSchrift = Typography().run {
    copy(
        displayLarge = displayLarge.groesse(56.sp, 64.sp, FontWeight.ExtraBold, (-0.02).em),
        displayMedium = displayMedium.groesse(46.sp, 54.sp, FontWeight.ExtraBold, (-0.02).em),
        displaySmall = displaySmall.groesse(38.sp, 46.sp, FontWeight.ExtraBold, (-0.015).em),
        headlineLarge = headlineLarge.groesse(34.sp, 42.sp, FontWeight.ExtraBold, (-0.015).em),
        headlineMedium = headlineMedium.groesse(30.sp, 38.sp, FontWeight.ExtraBold, (-0.01).em),
        headlineSmall = headlineSmall.groesse(26.sp, 34.sp, FontWeight.Bold, (-0.005).em),
        titleLarge = titleLarge.groesse(24.sp, 30.sp, FontWeight.Bold),
        titleMedium = titleMedium.groesse(19.sp, 26.sp, FontWeight.Bold),
        titleSmall = titleSmall.groesse(17.sp, 22.sp, FontWeight.Bold),
        bodyLarge = bodyLarge.groesse(18.sp, 26.sp, FontWeight.Medium),
        bodyMedium = bodyMedium.groesse(16.sp, 22.sp, FontWeight.Medium),
        bodySmall = bodySmall.groesse(14.sp, 20.sp, FontWeight.Medium),
        labelLarge = labelLarge.groesse(16.sp, 22.sp, FontWeight.Bold),
        labelMedium = labelMedium.groesse(14.sp, 18.sp, FontWeight.SemiBold),
        labelSmall = labelSmall.groesse(13.sp, 16.sp, FontWeight.SemiBold, 0.01.em),
    )
}
