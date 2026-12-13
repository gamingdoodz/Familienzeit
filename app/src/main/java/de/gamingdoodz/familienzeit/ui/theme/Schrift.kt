package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

// Etwas größer als Material-Standard, damit alles gut lesbar ist (auch für Oma).
private fun TextStyle.groesse(schrift: TextUnit, zeile: TextUnit, dicke: FontWeight? = fontWeight) =
    copy(fontSize = schrift, lineHeight = zeile, fontWeight = dicke)

internal val FamilienSchrift = Typography().run {
    copy(
        displaySmall = displaySmall.groesse(38.sp, 46.sp),
        headlineLarge = headlineLarge.groesse(34.sp, 42.sp, FontWeight.SemiBold),
        headlineMedium = headlineMedium.groesse(30.sp, 38.sp, FontWeight.SemiBold),
        headlineSmall = headlineSmall.groesse(26.sp, 34.sp, FontWeight.SemiBold),
        titleLarge = titleLarge.groesse(24.sp, 30.sp, FontWeight.SemiBold),
        titleMedium = titleMedium.groesse(19.sp, 26.sp, FontWeight.SemiBold),
        titleSmall = titleSmall.groesse(17.sp, 22.sp, FontWeight.SemiBold),
        bodyLarge = bodyLarge.groesse(18.sp, 26.sp),
        bodyMedium = bodyMedium.groesse(16.sp, 22.sp),
        bodySmall = bodySmall.groesse(14.sp, 20.sp),
        labelLarge = labelLarge.groesse(16.sp, 22.sp, FontWeight.SemiBold),
        labelMedium = labelMedium.groesse(14.sp, 18.sp, FontWeight.Medium),
        labelSmall = labelSmall.groesse(13.sp, 16.sp, FontWeight.Medium),
    )
}
